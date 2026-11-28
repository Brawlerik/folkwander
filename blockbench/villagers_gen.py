"""
Ресурси жителів селищ: текстури жителів (народ x стать x варіант), чумацького воза, предметів,
моделі предметів, рецепти, переклади (+ language_map у .mcreator, якщо не передано --no-mcreator).
UV-розкладка відповідає client/model/SettlerModel (64x80) і CartModel (128x96).
"""
import os
import sys
import json
import random
from collections import OrderedDict

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WS = os.path.dirname(HERE)
RES = os.path.join(WS, 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'mythology_olenchik')
D = os.path.join(RES, 'data', 'mythology_olenchik')
NS = 'mythology_olenchik'
T = (0, 0, 0, 0)


def C(s):
    return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def jdump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (c[3],)


def jitter(rnd, c, a=0.08):
    return shade(c, 1 + rnd.uniform(-a, a))


# ---------------------------------------------------------------- розкладка куба
def faces(u, v, w, h, d):
    """Повертає словник граней: name -> (x0, y0, ширина, висота)."""
    return {
        'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d),
        'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
        'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h),
    }


def fill_box(img, rnd, u, v, w, h, d, fn):
    """fn(face, x, y, fw, fh) -> колір або None (прозоро)."""
    for name, (x0, y0, fw, fh) in faces(u, v, w, h, d).items():
        for y in range(fh):
            for x in range(fw):
                c = fn(name, x, y, fw, fh)
                if c is not None:
                    img.putpixel((x0 + x, y0 + y), jitter(rnd, c, 0.05) if c[3] else c)


# ---------------------------------------------------------------- 2x: удвічі щільніша текстура
# Малюємо, як і раніше, у клітинках 64x80, а тоді кожну клітинку ділимо на 2x2 і додаємо фактуру за матеріалом:
# полотно — переплетення, вишивка — опуклі стібки, сукно — рубчик навскіс, крайка — ткані смужки, бриль — плетена
# солома, смушок — кучері, волосся — пасма, чоботи — відблиск шкіри. Лице (8..15, 8..15) лишаємо чітким: з нього
# SettlerFace читає очі, брови й рот.
HD_K = 2
HAT_BOXES = ((26, 48, 9, 1, 9), (40, 32, 6, 3, 6))
SHIRT_BOXES = ((16, 16, 8, 12, 4), (40, 16, 4, 12, 4))


def _in_boxes(x, y, boxes):
    for (u, v, w, h, d) in boxes:
        if u <= x < u + 2 * (w + d) and v <= y < v + h + d:
            return True
    return False


def _materials(p, skin, hair, culture):
    keys = [('shirt', 'linen'), ('emb', 'stitch'), ('emb2', 'stitch'), ('trou', 'wool'), ('vest', 'wool'), ('trim', 'wool'),
            ('skirt', 'wool'), ('skirt2', 'wool'), ('scarf', 'wool'), ('belt', 'belt'), ('fur', 'fur'), ('boots', 'leather'),
            ('hat', 'felt' if culture == 'tatar' else 'straw')]
    m = [(skin, 'skin'), (hair, 'hair')] + [(p[k], v) for k, v in keys if k in p]
    res = []
    for c, k in m:
        # схожі кольори (біле сукно поруч із білим полотном) — один матеріал, інакше рябіє
        if all(sum((a - b) ** 2 for a, b in zip(c[:3], o)) >= 35 ** 2 for o, _ in res):
            res.append((c[:3], k))
    return res


def _mat_of(c, mats):
    best, bk = 1e9, 'plain'
    for col, k in mats:
        d = sum((a - b) ** 2 for a, b in zip(c[:3], col))
        if d < best:
            best, bk = d, k
    return bk if best < 30 ** 2 else 'plain'


def hd2(img, p, skin, hair, culture):
    W, H = img.size
    out = img.resize((W * HD_K, H * HD_K), Image.NEAREST)
    src, dst = img.load(), out.load()
    mats = _materials(p, skin, hair, culture)
    rnd = random.Random(W * 7 + sum(skin[:3]) + sum(hair[:3]))
    M = [[None] * W for _ in range(H)]
    for y in range(H):
        for x in range(W):
            c = src[x, y]
            if c[3] == 0:
                continue
            k = _mat_of(c, mats)
            if k in ('felt', 'straw') and not _in_boxes(x, y, HAT_BOXES):
                k = 'wool'
            if k == 'stitch' and not _in_boxes(x, y, SHIRT_BOXES):
                k = 'wool'  # вишивка — лише на сорочці; плахта, запаска, пояс того ж кольору — тканина
            M[y][x] = k
    CLOTH = ('wool', 'leather', 'belt', 'fur', 'felt', 'straw')
    face = lambda x, y: 8 <= x < 16 and 8 <= y < 16
    for y in range(H):
        for x in range(W):
            c, k = src[x, y], M[y][x]
            if k is None:
                continue
            fc = face(x, y)
            if fc and k not in ('hair',):
                continue
            # сусіди: різний матеріал — край одягу, кладемо тінь
            def other(dx, dy):
                xx, yy = x + dx, y + dy
                if not (0 <= xx < W and 0 <= yy < H):
                    return False
                o = M[yy][xx]
                return o is not None and o != k
            edge = k in CLOTH and not fc
            for j in range(2):
                for i in range(2):
                    X, Y = x * 2 + i, y * 2 + j
                    f = 1.0
                    if k == 'linen':
                        f = 1.02 if (X + Y) % 2 else 0.985
                        if X % 6 == 0:
                            f *= 0.955  # складки полотна
                    elif k == 'stitch':
                        f = (1.15, 0.72, 0.72, 1.0)[j * 2 + i]  # хрестик-стібок
                    elif k == 'wool':
                        f = 0.88 if (X + Y) % 4 == 0 else 1.03
                    elif k == 'belt':
                        f = 1.12 if Y % 2 else 0.88
                    elif k == 'straw':
                        horiz = ((X // 2) + (Y // 2)) % 2
                        f = (0.84 if (Y if horiz else X) % 2 else 1.1)
                    elif k == 'felt':
                        f = 1 + rnd.uniform(-0.04, 0.04)
                    elif k == 'fur':
                        f = (1.25, 0.95, 0.95, 0.74)[j * 2 + i]
                    elif k == 'hair':
                        f = 0.84 if (X + (Y // 3)) % 2 else 1.08
                        if fc and i == 1 and j == 1:
                            f = 1.0  # цю клітинку читає SettlerFace (брови)
                    elif k == 'leather':
                        f = (1.14, 1.0, 1.0, 0.9)[j * 2 + i]
                    if edge and ((i == 1 and other(1, 0)) or (i == 0 and other(-1, 0)) or (j == 1 and other(0, 1)) or (j == 0 and other(0, -1))):
                        f *= 0.8
                    if f != 1.0:
                        dst[X, Y] = shade(c, f)
    return out


# ---------------------------------------------------------------- народи
# shirt, embroidery, trousers, belt, vest, vest_trim, skirt, skirt2, scarf, hat, fur, boots
P = {
    'naddnipro': [dict(shirt='#efeadf', emb='#b8262a', emb2='#1e1e1e', trou='#2f4f8f', belt='#c0262e', vest='#2a3a6a', trim='#d9b44a',
                       skirt='#a8242a', skirt2='#2f6a3a', scarf='#c8343a', hat='#2b2b2b', fur='#3a3030', boots='#5a2a1a'),
                  dict(shirt='#f2ece0', emb='#202020', emb2='#c03030', trou='#8a2a2a', belt='#2a5a9a', vest='#4a2a1a', trim='#c8a040',
                       skirt='#2a3a7a', skirt2='#b03030', scarf='#e8d070', hat='#3a3a3a', fur='#2a2626', boots='#3a2416')],
    'polissia': [dict(shirt='#ece6d8', emb='#c02a2a', emb2='#c02a2a', trou='#d8d0c0', belt='#b02a2a', vest='#7a6a58', trim='#c8bca0',
                      skirt='#e6e0d0', skirt2='#b83030', scarf='#f0ece0', hat='#8a7a60', fur='#5a4a3a', boots='#8a6a40'),
                 dict(shirt='#e8e2d2', emb='#2a2a2a', emb2='#b02a2a', trou='#9a9080', belt='#2a2a2a', vest='#5a4e40', trim='#a89a80',
                      skirt='#8a2a2a', skirt2='#e8e0cc', scarf='#c83a3a', hat='#6a5a44', fur='#4a3c30', boots='#7a5a34')],
    'hutsul': [dict(shirt='#efe8da', emb='#d87a20', emb2='#2a6a3a', trou='#b02828', belt='#c03030', vest='#7a4a22', trim='#e0a030',
                    skirt='#c84a20', skirt2='#2a2a2a', scarf='#d04a2a', hat='#1e1e1e', fur='#2a2222', boots='#3a2a1a'),
               dict(shirt='#f0eadc', emb='#2a7a4a', emb2='#d0a020', trou='#e6e0d0', belt='#2a6a3a', vest='#6a3c1c', trim='#c84a2a',
                    skirt='#e09030', skirt2='#7a2a2a', scarf='#2a6a8a', hat='#2a2a2a', fur='#2a2222', boots='#2a1e14')],
    'podillia': [dict(shirt='#f0ebe0', emb='#1a1a1a', emb2='#9a2020', trou='#3a3a3a', belt='#8a2020', vest='#1e1e22', trim='#9a2020',
                      skirt='#1e1e22', skirt2='#8a2020', scarf='#9a2020', hat='#262626', fur='#222', boots='#2a1a12'),
                 dict(shirt='#efeadf', emb='#5a2a6a', emb2='#202020', trou='#5a4a3a', belt='#5a2a6a', vest='#3a2a2a', trim='#c0a050',
                      skirt='#3a2a4a', skirt2='#c0a050', scarf='#e0d8c0', hat='#3a3030', fur='#2a2424', boots='#3a2416')],
    'step': [dict(shirt='#eee6d6', emb='#c0302a', emb2='#2a4a8a', trou='#c03a2a', belt='#2a4a9a', vest='#2a4a8a', trim='#e0c050',
                  skirt='#d0a030', skirt2='#a02a2a', scarf='#e0c040', hat='#d0b070', fur='#4a3a2a', boots='#6a3a1a'),
             dict(shirt='#ebe2d0', emb='#2a2a2a', emb2='#c03a2a', trou='#2a4a8a', belt='#c03a2a', vest='#6a2a1a', trim='#d0a040',
                  skirt='#3a6a3a', skirt2='#d0a030', scarf='#a02a3a', hat='#c8a868', fur='#3a2e24', boots='#5a3018')],
    'tatar': [dict(shirt='#efe8d8', emb='#c8a030', emb2='#8a1a2a', trou='#26262e', belt='#c8a030', vest='#5a1a2a', trim='#d8b040',
                   skirt='#8a1a3a', skirt2='#d8b040', scarf='#f2eee4', hat='#1e1e1e', fur='#1e1e1e', boots='#4a2a14'),
              dict(shirt='#ece4d2', emb='#2a6a7a', emb2='#c8a030', trou='#3a2a22', belt='#2a6a7a', vest='#1e3a4a', trim='#c8a030',
                   skirt='#4a2a6a', skirt2='#c8a030', scarf='#c83030', hat='#9a1a1a', fur='#2a2222', boots='#3a2010')],
    'nord': [dict(shirt='#d8d0c0', emb='#3a5a8a', emb2='#c03030', trou='#5a5048', belt='#3a2a1a', vest='#7a6248', trim='#e8e0d0',
                  skirt='#3a5a8a', skirt2='#e0d8c8', scarf='#e8e0d0', hat='#6a5440', fur='#d8d0c4', boots='#4a3626'),
             dict(shirt='#d0c8b8', emb='#8a2a2a', emb2='#e0d8c8', trou='#4a4a50', belt='#2a2a2a', vest='#5a4a3a', trim='#c8c0b0',
                  skirt='#7a2a2a', skirt2='#e0d8c8', scarf='#c8c0b0', hat='#4a3c30', fur='#bab0a4', boots='#3a2a1e')],
}
P['podunavya'] = [dict(shirt='#f2eee4', emb='#1f4f9a', emb2='#1e1e1e', trou='#1f2f5a', belt='#1f4f9a', vest='#2a3a5a', trim='#e8e0c8',
                         skirt='#1f4f9a', skirt2='#e8e0c8', scarf='#3a6ab0', hat='#3a3a3a', fur='#2a2a2a', boots='#2a1e14'),
                    dict(shirt='#ece6da', emb='#2a6a8a', emb2='#c03030', trou='#4a4a52', belt='#c03030', vest='#4a3a2a', trim='#c8b070',
                         skirt='#2a6a8a', skirt2='#c03030', scarf='#e8e0d0', hat='#c8b070', fur='#3a3026', boots='#3a2a1a')]
SKIN = {'nord': ['#e8c4a8', '#dcb498'], 'tatar': ['#c8946c', '#b88660']}
HAIR = {'nord': ['#d8c078', '#a07848'], 'tatar': ['#1e1612', '#2e2018'], 'hutsul': ['#2a1e16', '#4a3020']}


def settler(culture, female, variant, old=False, child=False, keep=None):
    rnd = random.Random('%s%d%d' % (culture, female, variant))
    p = {k: C(v if len(v) == 7 else '#' + ''.join(ch * 2 for ch in v[1:])) for k, v in P[culture][variant % 2].items()}
    skin = C(SKIN.get(culture, ['#e0b08c', '#d4a07c'])[variant % 2])
    hair = C(HAIR.get(culture, ['#4a3020', '#2a1e16'] if variant else ['#6a4628', '#3a2818'])[(variant % 2) if not female else 1 - (variant % 2)])
    if variant >= 2:
        shades = ['#76543a', '#30231c', '#a04f2a', '#4d382a', '#796a57', '#5f5145']
        if culture == 'nord':
            shades = ['#c7ac62', '#785334', '#a85b37', '#b7955b', '#d0b98b', '#8c7c65']
        elif culture == 'tatar':
            shades = ['#35251d', '#201914', '#5d3928', '#39291e', '#73665a', '#29231f']
        hair = C(shades[variant - 2])
        skin = shade(skin, [1.04, .97, 1.02, .99, 1.05, .96][variant - 2])
        for key in ('shirt', 'vest', 'skirt', 'hat'):
            p[key] = shade(p[key], [1.02,.92,1.06,.97,1.01,.94][variant-2])
    if old:
        hair = C('#c8c4bc' if female else '#b4b0a8')
        skin = shade(skin, 0.93)
    img = Image.new('RGBA', (64, 80), T)

    # голова
    def head(f, x, y, w, h):
        if f == 'top':
            return hair
        if f == 'back':
            return hair if y < (7 if female else 5) else skin
        if f in ('left', 'right'):
            return hair if y < 2 or (f == 'right' and x < 3 or f == 'left' and x > 4) and y < 5 else skin
        if f == 'front':
            if y == 0 or (y == 1 and (x < 2 or x > 5)):
                return hair
            if y == 3 and x in (1, 2, 5, 6):
                return C('#f4f0e8') if x in (1, 6) else C('#3a2a1a') if culture != 'nord' else C('#3a6aa0')
            if y == 2 and x in (1, 2, 5, 6) and not female:
                return shade(hair, 0.8)
            if not female and y == 5 and 1 <= x <= 6:
                return shade(hair, 0.85)  # вуса
            if not female and y == 6 and x in (1, 6) and culture != 'tatar':
                return shade(hair, 0.85)
            if female and y == 6 and x in (3, 4):
                return C('#b85a5a')
            if y == 6 and x in (3, 4):
                return shade(skin, 0.8)
            return skin
        return skin

    # New faces keep the established UV and the two old skins unchanged.
    def rich_head(f, x, y, w, h):
        iris = C(['#6a4b30', '#437291', '#597347', '#352b25', '#788b79', '#4c6585'][max(0,variant-2)])
        if f == 'top':
            return skin if not female and not child and variant == 6 and 2 <= x <= 5 and 1 <= y <= 5 else hair
        if f == 'back':
            return hair if y < (7 if female else 5) else skin
        if f in ('left','right'):
            if y < 2 or (x < 2 if f == 'right' else x > 5) and y < 5:
                return hair
            if x in (3,4) and y in (4,5):
                return shade(skin,.91)
            return skin
        if f != 'front':
            return skin
        if y == 0 or y == 1 and (x < 2 or x > 5):
            return hair
        if y == 2 and x in ((2,5) if variant in (2,6) else (1,2,5,6)):
            return shade(hair,.82)
        if y == 3 and x in (1,2,5,6):
            return C('#f0e8d7') if x in (1,6) else iris
        if y == 4 and x in (3,4):
            return shade(skin,.88)
        if variant == 4 and (x,y) in ((1,4),(6,4),(2,5),(5,5)):
            return C('#a56b47')
        if not child and not female and variant in (3,7):
            if y == 5 and 1 <= x <= 6 or y >= 6 and 1 <= x <= 6 and not (y == 6 and x in (3,4)):
                return hair if (x+y)%3 else shade(hair,1.18)
        if not child and not female and variant == 5 and y == 7 and 2 <= x <= 5:
            return shade(skin,.7)
        if y == 6 and x in (3,4):
            return C('#ae6961') if female or child else shade(skin,.68)
        if old and (x,y) in ((0,4),(7,4),(1,7),(6,7)):
            return shade(skin,.77)
        if variant in (2,5) and y == 5 and x in (1,6):
            return C('#d79278') if culture != 'tatar' else C('#ba805f')
        return skin

    if variant >= 2 or child:
        head = rich_head
    fill_box(img, rnd, 0, 0, 8, 8, 8, head)
    fill_box(img, rnd, 24, 0, 2, 2, 1, lambda f, x, y, w, h: shade(skin, 0.95))

    # волосся / хустка / вінок (накладка)
    def overlay(f, x, y, w, h):
        if female:
            scarf = p['scarf']
            married = not child and (variant in (1,3,5,7) or culture in ('tatar', 'nord'))
            if married:  # хустка, очіпок
                if f == 'top':
                    return scarf if (x + y) % 5 else shade(scarf, 0.8)
                if f == 'front':
                    return scarf if y < 2 else None
                if f in ('left', 'right'):
                    return scarf if y < 7 else None
                if f == 'back':
                    return scarf if y < 8 else None
                return None
            # дівчина: коса й вінок зі стрічками
            if f == 'front' and y == 0:
                return [C('#d83030'), C('#f0d040'), C('#3a8a3a'), C('#f0f0f0')][x % 4]
            if f in ('left', 'right') and y == 0:
                return [C('#d83030'), C('#f0d040'), C('#3a8a3a'), C('#f0f0f0')][(x + 1) % 4]
            if f == 'back':
                if y == 0:
                    return C('#d83030')
                return hair if 3 <= x <= 4 else (C('#d83030') if y > 5 and x in (2, 5) else None)
            return None
        # чоловік: оселедець у козака-степовика, решта — коротка стрижка
        if culture == 'step' and variant in (0,4) and f == 'top':
            return hair if 3 <= x <= 4 and y < 5 else None
        if f == 'top':
            return None
        return None

    fill_box(img, rnd, 32, 0, 8, 8, 8, overlay)

    # тулуб: сорочка з вишивкою, пояс
    belt_y = 8
    dark_shirt = culture == 'nord'

    def body(f, x, y, w, h):
        shirt = p['shirt']
        if f in ('top', 'bottom'):
            return shirt
        if y in (belt_y, belt_y + 1):
            return p['belt'] if (x + y) % 3 else shade(p['belt'], 0.75)
        if f == 'front':
            if y == 0 and 2 <= x <= 5:
                return p['emb']
            if y < 5 and x in (3, 4):  # пазуха з вишивкою
                return p['emb'] if (y % 2 == 0) == (x == 3) else p['emb2']
            if female and y == 7:
                return p['emb']
        if y > belt_y + 1:
            return p['skirt'] if female else p['trou'] if culture != 'tatar' else shirt
        return shirt

    fill_box(img, rnd, 16, 16, 8, 12, 4, body)

    # руки: широкі рукави з вишивкою, кисті
    def arm(f, x, y, w, h):
        if y >= 10 or f == 'bottom':
            return skin
        if f == 'top':
            return p['shirt'] if not dark_shirt else p['vest']
        if y in (2, 3) or y == 9:
            return p['emb'] if (x + y) % 2 == 0 else p['emb2']
        return p['shirt']

    fill_box(img, rnd, 40, 16, 4, 12, 4, arm)

    # ноги: шаровари, чоботи
    def leg(f, x, y, w, h):
        if y >= 8 or f == 'bottom':
            return p['boots'] if f != 'bottom' else shade(p['boots'], 0.7)
        if female:
            return p['shirt']
        return p['trou'] if (x * 3 + y) % 7 else shade(p['trou'], 0.85)

    fill_box(img, rnd, 0, 16, 4, 12, 4, leg)

    # керсетка / кептар / камізелька / кожух (накладка)
    def coat(f, x, y, w, h):
        if culture == 'nord':  # кожух з хутряною облямівкою
            if f == 'front' and 3 <= x <= 4 and y < 8:
                return p['fur']
            if y >= 11:
                return p['fur']
            return p['vest'] if f != 'bottom' else None
        if y > 7:
            return None
        if f in ('top', 'bottom'):
            return None
        if f == 'front':
            if 2 < x < 5:
                return None
            if x in (2, 5):
                return p['trim']
        if f in ('left', 'right') and y < 1:
            return None
        if culture == 'hutsul' and (x + y) % 4 == 0:
            return p['trim']
        return p['vest']

    fill_box(img, rnd, 16, 32, 8, 12, 4, coat)

    # спідниця / плахта / запаска (у чоловіка — ряса священника)
    def skirt(f, x, y, w, h):
        if not female:
            return C('#1a1a1e') if f != 'top' else None
        if f == 'top':
            return None
        if culture in ('naddnipro', 'step'):  # плахта в клітинку
            return p['skirt'] if ((x // 2) + (y // 2)) % 2 else p['skirt2']
        if culture == 'hutsul':  # смугаста запаска
            return [p['skirt'], p['skirt2'], p['emb'], p['skirt']][x % 4]
        if culture == 'polissia':
            return p['skirt2'] if y in (7, 9) else p['skirt']
        if y >= h - 2:
            return p['skirt2']
        return p['skirt']

    fill_box(img, rnd, 0, 48, 8, 11, 5, skirt)

    hat = p['hat']
    # бриль / крисаня (криси)
    fill_box(img, rnd, 26, 48, 9, 1, 9, lambda f, x, y, w, h: hat if f != 'top' or not (2 < x < 6 and 2 < y < 6) else shade(hat, 0.85))
    # тулія; у кримських татар — фес/калпак, у гуцулів — стрічка
    def crown(f, x, y, w, h):
        if f in ('left', 'right', 'front', 'back') and y == 2 and culture == 'hutsul':
            return C('#d83030') if x % 2 else C('#f0d040')
        if f in ('left', 'right', 'front', 'back') and y == 2 and culture != 'tatar':
            return C('#1a1a1a')
        return hat

    fill_box(img, rnd, 40, 32, 6, 3, 6, crown)
    # смушева шапка
    fill_box(img, rnd, 0, 64, 8, 3, 8, lambda f, x, y, w, h: p['fur'] if (x * 7 + y * 3) % 5 else shade(p['fur'], 1.35))

    out = os.path.join(A, 'textures', 'entities', 'settler')
    os.makedirs(out, exist_ok=True)
    if keep is not None:
        # готова (виправлена вручну) текстура: лише доводимо до 2x, якщо ще не доведена
        img = Image.open(keep).convert('RGBA')
        if img.size != (64, 80):
            return
    img = hd2(img, p, skin, hair, culture)
    img.save(os.path.join(out, '%s_%s_%s.png' % (culture, 'f' if female else 'm', ('old' if variant < 2 else 'old'+str(variant)) if old else ('kid'+str(variant) if child else str(variant)))))


for culture in P:
    for female in (False, True):
        for variant in range(8):
            settler(culture, female, variant)
            if variant >= 2:
                settler(culture, female, variant, True)
            kid = os.path.join(A,'textures','entities','settler',f'{culture}_{"f" if female else "m"}_kid{variant}.png')
            if variant >= 2 or not os.path.exists(kid):
                settler(culture, female, variant, child=True)
            else:
                settler(culture, female, variant, child=True, keep=kid)
        settler(culture, female, 1, True)

if '--faces-only' in sys.argv:
    print('Eight face variants per culture and sex, children and older residents generated.')
    sys.exit(0)

# ---------------------------------------------------------------- віз
rnd = random.Random(7)
cart = Image.new('RGBA', (128, 96), T)
WOOD = [C('#8a6236'), C('#7a5630'), C('#94693a'), C('#6e4c2a')]
for y in range(96):
    for x in range(128):
        c = WOOD[(y // 3 + (x // 11)) % 4]
        if y % 6 == 0:
            c = shade(c, 0.75)
        cart.putpixel((x, y), jitter(rnd, c, 0.06))
# колеса: обід, спиці, маточина
for name, (x0, y0, fw, fh) in faces(88, 8, 2, 10, 10).items():
    for y in range(fh):
        for x in range(fw):
            if name in ('right', 'left') and fw == 10:
                cx, cy = x - 4.5, y - 4.5
                r = (cx * cx + cy * cy) ** 0.5
                if r > 5.2:
                    c = T
                elif r > 3.8:
                    c = C('#3a2a1a')
                elif r < 1.3:
                    c = C('#2a2a2a')
                elif abs(cx) < 0.6 or abs(cy) < 0.6 or abs(abs(cx) - abs(cy)) < 0.6:
                    c = C('#6a4a28')
                else:
                    c = T
            else:
                c = C('#3a2a1a')
            cart.putpixel((x0 + x, y0 + y), c if c[3] == 0 else jitter(rnd, c, 0.05))
# сіль
for y in range(30, 54):
    for x in range(60, 124):
        cart.putpixel((x, y), jitter(rnd, rnd.choice([C('#f4f2ee'), C('#e8e4dc'), C('#dedad2'), C('#fbfaf6')]), 0.03))
# ярмо темніше
for y in range(64, 68):
    for x in range(44, 88):
        cart.putpixel((x, y), jitter(rnd, C('#4a3220'), 0.05))
cart.save(os.path.join(A, 'textures', 'entities', 'chumak_cart.png'))

# ---------------------------------------------------------------- предмети
ITEMS = os.path.join(A, 'textures', 'item')
os.makedirs(ITEMS, exist_ok=True)


def icon(name, rows, pal):
    img = Image.new('RGBA', (16, 16), T)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.':
                img.putpixel((x, y), C(pal[ch]))
    img.save(os.path.join(ITEMS, name + '.png'))


icon('salt', [
    '................',
    '................',
    '.......ww.......',
    '......wwww......',
    '.....wwswww.....',
    '....wwwwwsww....',
    '...wwswwwwwww...',
    '..bbbbbbbbbbbb..',
    '..bccccccccccb..',
    '..bcrcrcrcrcrb..',
    '..bccccccccccb..',
    '...bccccccccb...',
    '...bccccccccb...',
    '....bbbbbbbb....',
    '................',
    '................'], {'w': '#f4f2ee', 's': '#d8d4cc', 'b': '#6a4a2a', 'c': '#b89a6a', 'r': '#a02a2a'})
icon('taranya', [
    '................',
    '.............k..',
    '............kk..',
    '...........kk...',
    '.........sggk...',
    '.......sggggg...',
    '.....sgggyygg...',
    '...sgggyyyygs...',
    '..ggggyyyyggs...',
    '.ogggyyyyggs....',
    'tegggyyggss.....',
    'tggggggss.......',
    '.tgssss.........',
    '..t.............',
    '................',
    '................'], {'s': '#7a6a40', 'g': '#a8925a', 'y': '#c8b070', 'o': '#2a2a2a', 'e': '#e8e0c0', 't': '#6a5a34', 'k': '#2a2a2a'})
icon('aspen_stake', [
    '................',
    '............ww..',
    '...........wpw..',
    '..........wpw...',
    '.........wpw....',
    '........wpw.....',
    '.......wpw......',
    '......wpw.......',
    '.....wpw........',
    '....wpw.........',
    '...rpw..........',
    '..rrr...........',
    '.rrr............',
    '.dr.............',
    '.d..............',
    '................'], {'w': '#e8e4d0', 'p': '#c8c0a0', 'r': '#7a6a50', 'd': '#9a9070'})
icon('wreath', [
    '................',
    '.....gyrgbg.....',
    '...grgggggyrg...',
    '..ygg.....ggbg..',
    '..gg.......grg..',
    '.rg.........gy..',
    '.gg.........gg..',
    '.bg.........rg..',
    '.gy.........gg..',
    '..gr.......gb...',
    '..ggb.....yg....',
    '...ggrgygrg..t..',
    '.....ggbgg..tt..',
    '...........tt.t.',
    '..........t..t..',
    '................'], {'g': '#3a8a3a', 'y': '#f0d040', 'r': '#d83030', 'b': '#4a6ad8', 't': '#d83030'})
icon('letter', [
    '................',
    '................',
    '................',
    '.pppppppppppppp.',
    '.pfpppppppppfpp.',
    '.ppfpppppppfppp.',
    '.pppfpppppfpppp.',
    '.ppppfpppfppppp.',
    '.pppppfrrpppppp.',
    '.ppppppRRpppppp.',
    '.pppppppppppppp.',
    '.pllllllllpppp..',
    '.pppppppppppppp.',
    '.dddddddddddddd.',
    '................',
    '................'], {'p': '#ece2c4', 'f': '#c8b890', 'r': '#c02a2a', 'R': '#8a1a1a', 'l': '#8a7a5a', 'd': '#b8a880'})
icon('old_plan', [
    '................',
    '..bb........bb..',
    '.bppbbbbbbbbppb.',
    '.bpppppppppppbp.',
    '..ppfpppppfppp..',
    '..pppp..pppppp..',
    '..pp.pppp.pppp..',
    '..ppppppppp.pp..',
    '..ppp.pppppxpp..',
    '..pppp.ppppppp..',
    '..pppppp.ppfpp..',
    '..ppfppppppppp..',
    '.bpppppppppppbp.',
    '.bppbbbbbbbbppb.',
    '..bb........bb..',
    '................'], {'b': '#8a6a40', 'p': '#d8c898', 'f': '#a89a6a', 'x': '#c02020'})
icon('cart', [
    '................',
    '................',
    '................',
    '.....ssssss.....',
    '...sssswssss....',
    '..bbbbbbbbbbbb..',
    '..bwwwwwwwwwwb..',
    '..bwwwwwwwwwwbhh',
    '..bbbbbbbbbbbb.h',
    '...kk......kk...',
    '..kokk....kokk..',
    '..kkok....kkok..',
    '...kk......kk...',
    '................',
    '................',
    '................'], {'s': '#f0eee8', 'w': '#94693a', 'b': '#6a4a2a', 'h': '#5a3a20', 'k': '#3a2a1a', 'o': '#7a5a30'})
icon('ox', [
    '................',
    '.hh..........hh.',
    '..hh........hh..',
    '...hbbbbbbbbh...',
    '..yyyyyyyyyyyy..',
    '..yybbbbbbbbyy..',
    '....bwbbbbwb....',
    '....bbbbbbbb....',
    '....bbbwwbbb....',
    '.....bbbbbb.....',
    '.....bppppb.....',
    '.....pnppnp.....',
    '......pppp......',
    '................',
    '................',
    '................'], {'h': '#e8e0c8', 'b': '#8a6a50', 'w': '#2a1e16', 'y': '#5a3a20', 'p': '#c89a8a', 'n': '#3a2a2a'})

MODELS = os.path.join(A, 'models', 'item')
for n in ('salt', 'taranya', 'wreath', 'letter', 'old_plan', 'cart', 'ox'):
    jdump(os.path.join(MODELS, n + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': NS + ':item/' + n}})
jdump(os.path.join(MODELS, 'aspen_stake.json'), {'parent': 'minecraft:item/handheld', 'textures': {'layer0': NS + ':item/aspen_stake'}})

# ---------------------------------------------------------------- рецепти
R = os.path.join(D, 'recipes')
jdump(os.path.join(R, 'aspen_stake.json'), {
    'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'pattern': ['  P', ' S ', 'S  '],
    'key': {'P': {'item': 'minecraft:birch_planks'}, 'S': {'item': 'minecraft:stick'}}, 'result': {'item': NS + ':aspen_stake'}})
jdump(os.path.join(R, 'wreath.json'), {
    'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': ['FPF', 'P P', 'FWF'],
    'key': {'F': {'tag': 'minecraft:small_flowers'}, 'P': {'item': 'minecraft:wheat'}, 'W': {'item': 'minecraft:red_wool'}},
    'result': {'item': NS + ':wreath'}})
jdump(os.path.join(R, 'cart.json'), {
    'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': ['P P', 'PCP', 'WSW'],
    'key': {'P': {'tag': 'minecraft:planks'}, 'C': {'item': 'minecraft:chest'}, 'S': {'item': 'minecraft:stick'}, 'W': {'item': 'minecraft:oak_log'}},
    'result': {'item': NS + ':cart'}})
jdump(os.path.join(R, 'taranya.json'), {
    'type': 'minecraft:crafting_shapeless', 'category': 'misc',
    'ingredients': [{'item': 'minecraft:cod'}, {'item': NS + ':salt'}], 'result': {'item': NS + ':taranya'}})
jdump(os.path.join(R, 'taranya_salmon.json'), {
    'type': 'minecraft:crafting_shapeless', 'category': 'misc',
    'ingredients': [{'item': 'minecraft:salmon'}, {'item': NS + ':salt'}], 'result': {'item': NS + ':taranya'}})

# ---------------------------------------------------------------- переклади
LANG = {
    'entity.mythology_olenchik.settler': ('Settler', 'Житель'),
    'entity.mythology_olenchik.chumak_cart': ('Chumak Cart', 'Чумацький віз'),
    'entity.mythology_olenchik.seat': ('Seat', 'Сидіння'),
    'item.mythology_olenchik.salt': ('Salt', 'Сіль'),
    'item.mythology_olenchik.taranya': ('Taranya', 'Тараня'),
    'item.mythology_olenchik.aspen_stake': ('Aspen Stake', 'Осиковий кілок'),
    'item.mythology_olenchik.wreath': ('Wreath', 'Вінок'),
    'item.mythology_olenchik.letter': ('Letter', 'Лист'),
    'item.mythology_olenchik.old_plan': ('Old Plan', 'Старий план'),
    'item.mythology_olenchik.cart': ('Chumak Cart', 'Чумацький віз'),
    'item.mythology_olenchik.ox': ('Ox', 'Віл'),
    'entity.mythology_olenchik.ox': ('Ox', 'Віл'),
    'item.mythology_olenchik.ox_spawn_egg': ('Ox Spawn Egg', 'Яйце виклику вола'),
}


def merge_json(path, lang_idx):
    data = json.load(open(path, encoding='utf-8'), object_pairs_hook=OrderedDict) if os.path.exists(path) else OrderedDict()
    for k, v in LANG.items():
        data[k] = v[lang_idx]
    jdump(path, data)


merge_json(os.path.join(A, 'lang', 'en_us.json'), 0)
merge_json(os.path.join(A, 'lang', 'uk_ua.json'), 1)

if '--no-mcreator' not in sys.argv:
    ws = os.path.join(WS, 'mythology_olenchik.mcreator')
    m = json.loads(open(ws, encoding='utf-8').read(), object_pairs_hook=OrderedDict)
    lm = m['language_map']
    for k, v in LANG.items():
        lm.setdefault('en_us', OrderedDict())[k] = v[0]
        lm.setdefault('uk_ua', OrderedDict())[k] = v[1]
    with open(ws, 'w', encoding='utf-8') as f:
        json.dump(m, f, indent=2, ensure_ascii=False)
print('done')

# іконки предметів перемальовано вручну — накласти їх останніми
import runpy as _rp
_rp.run_path(__import__('os').path.join(__import__('os').path.dirname(__import__('os').path.abspath(__file__)), 'icons_gen.py'), run_name='__main__')

# Traveler equipment is rendered as a separate layer and owns its atlas.
_rp.run_path(os.path.join(HERE, 'traveler_pack_gen.py'), run_name='__main__')
