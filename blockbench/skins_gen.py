"""
Скіни жителів, намальовані наново — одразу в 128×160 (2 текселі на одиницю моделі 64×80), а не розтягнуті зі старих.
Кожен житель свій: колір шкіри, волосся й очей, зачіска (чуб, оселедець, довге гуцульське, коса, вінок, хустка, очіпок),
вуса й борода, вишивка (свій мотив і кольори краю), намисто з дукачем, крайка чи кушак, керсетка / кептар / жилетка /
кожух, плахта / запаска / спідниця з фартухом, чоботи, постоли з онучами чи босі ноги в дітей. Світло й тінь —
у самій текстурі: верх світліший, низ і боки темніші, складки на шароварах і рукавах, пасма у волоссі.

Розкладка UV — як у SettlerModel (64×80 одиниць). Лице (8..15, 8..15) лишається «читким» для SettlerFace: очі —
рядок 3, білки — у клітинках 2 і 5 (точки вибірки), брови — рядок 2, рот — рядок 6 (див. analyse()).

Запуск:  python skins_gen.py            — усі 368 скінів + прев'ю blockbench/skins_preview.png
         python skins_gen.py --preview  — лише прев'ю (у тимчасову теку), без запису в ресурси
"""
import math
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hd  # noqa: E402  (рендер для прев'ю)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'textures', 'entities', 'settler')
S = 2
TW, TH = 64 * S, 80 * S


# ---------------------------------------------------------------- кольори
def C(h):
    if isinstance(h, tuple):
        return h if len(h) == 4 else h + (255,)
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def mul(c, k):
    return tuple(max(0, min(255, int(round(v * k)))) for v in c[:3]) + (c[3],)


def mix(a, b, t):
    return tuple(int(round(a[i] * (1 - t) + b[i] * t)) for i in range(3)) + (255,)


def lum(c):
    return 0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2]


CLEAR = (0, 0, 0, 0)


# ---------------------------------------------------------------- розкладка куба (у пікселях 2×)
def faces(u, v, w, h, d):
    u, v, w, h, d = u * S, v * S, w * S, h * S, d * S
    return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
            'left': (u + d + w, v + d, d, h), 'back': (u + d + w + d, v + d, w, h)}


LIGHT = {'top': 1.07, 'front': 1.0, 'right': 0.9, 'left': 0.9, 'back': 0.93, 'bottom': 0.74}


def box(img, u, v, w, h, d, fn, light=True, only=None):
    """fn(face, x, y, fw, fh) -> колір або None. Світло граней додається тут (як у старих скінах MC, але м'якше)."""
    for name, (x0, y0, fw, fh) in faces(u, v, w, h, d).items():
        if only and name not in only:
            continue
        for y in range(fh):
            for x in range(fw):
                c = fn(name, x, y, fw, fh)
                if c is None:
                    continue
                if c[3] and light:
                    c = mul(c, LIGHT[name])
                img.putpixel((x0 + x, y0 + y), c)


# ---------------------------------------------------------------- фактури тканин
class Tex:
    def __init__(self, seed):
        self.r = random.Random(seed)
        self.n = {}

    def noise(self, key, x, y, a=0.05):
        k = (key, x, y)
        if k not in self.n:
            self.n[k] = 1 + self.r.uniform(-a, a)
        return self.n[k]

    def linen(self, c, x, y, key='l'):
        # полотно: дрібне переплетення й ледь помітні нерівності нитки
        k = (1.025 if (x + y) % 2 == 0 else 0.975) * self.noise(key, x // 2, y // 3, 0.025)
        return mul(c, k)

    def wool(self, c, x, y, key='w'):
        # сукно: рубчик навскіс
        k = 1.04 if (x + y) % 4 == 0 else 0.97 if (x + y) % 4 == 2 else 1.0
        return mul(c, k * self.noise(key, x // 2, y // 2, 0.03))

    def fur(self, c, x, y, key='f'):
        # смушок: кучерики
        k = 1.25 if (x * 3 + y * 5) % 7 == 0 else 0.82 if (x * 5 + y * 3) % 6 == 0 else 1.0
        return mul(c, k * self.noise(key, x, y, 0.06))

    def straw(self, c, x, y):
        # солом'яне плетіння
        k = 1.1 if (x // 2 + y) % 2 == 0 else 0.9
        return mul(c, k * (0.93 if y % 3 == 0 else 1.0))

    def leather(self, c, x, y, fh):
        k = 1.12 if y in (1, 2) else 0.85 if y >= fh - 1 else 1.0
        return mul(c, k * self.noise('le', x, y // 2, 0.03))

    def hair(self, c, x, y, key='h'):
        # пасма: темніші й світліші смужки вздовж росту
        k = 1.12 if (x * 7 + y // 3) % 5 == 0 else 0.88 if (x * 3 + y // 2) % 4 == 0 else 1.0
        return mul(c, k * self.noise(key, x, y // 3, 0.04))


# ---------------------------------------------------------------- вишивка: мотиви 4–8 px
MOTIFS = {
    # ромб (ружа) — Наддніпрянщина
    'romb': ['..x..', '.xox.', 'xo.ox', '.xox.', '..x..'],
    # хрестик — Полісся
    'cross': ['.x.', 'xxx', '.x.'],
    # «кривулька» (хвиля) — Поділля
    'wave': ['x...', '.x.x', '..x.'],
    # «баранячі ріжки» — Гуцульщина
    'horns': ['x.x.x', 'xx.xx', '.xox.'],
    # «дубове листя»
    'oak': ['.xx.', 'xoox', '.xx.', '..x.'],
    # зірка — Подунав'я / Північ
    'star': ['x.x', '.o.', 'x.x'],
}
CULT_MOTIF = {'naddnipro': ['romb', 'oak'], 'polissia': ['cross', 'romb'], 'hutsul': ['horns', 'romb'], 'podillia': ['wave', 'romb'],
              'step': ['oak', 'romb'], 'tatar': ['star', 'wave'], 'nord': ['star', 'cross'], 'podunavya': ['star', 'wave']}


def motif_px(name, x, y):
    m = MOTIFS[name]
    h, w = len(m), len(m[0])
    ch = m[y % h][x % w]
    return ch


# ---------------------------------------------------------------- народи: вбрання
# emb/emb2 — нитки вишивки; shirt — полотно; trou — шаровари/штани; belt — крайка/кушак; vest — керсетка/кептар;
# trim — облямівка; skirt/skirt2 — плахта, запаска; scarf — хустка; boots — чоботи
DRESS = {
    'naddnipro': [dict(shirt='#efeadf', emb='#b8262a', emb2='#1e1e1e', trou='#2f4f8f', belt='#c0262e', vest='#2a3a6a', trim='#d9b44a', skirt='#a8242a',
                       skirt2='#2f6a3a', scarf='#c8343a', hat='#e2c27a', felt='#2b2b2b', fur='#2c2626', boots='#7a2420'),
                  dict(shirt='#f2ece0', emb='#202020', emb2='#c03030', trou='#7a2a2a', belt='#2a5a9a', vest='#4a2a1a', trim='#c8a040', skirt='#2a3a7a',
                       skirt2='#b03030', scarf='#e8d070', hat='#d8b670', felt='#3a3a3a', fur='#3a3230', boots='#2a1e18')],
    'polissia': [dict(shirt='#ece6d8', emb='#c02a2a', emb2='#c02a2a', trou='#dcd4c4', belt='#b02a2a', vest='#7a6a58', trim='#c8bca0', skirt='#e6e0d0',
                      skirt2='#b83030', scarf='#f0ece0', hat='#d4b672', felt='#8a7a60', fur='#5a4a3a', boots='#9a7a4a'),
                 dict(shirt='#e8e2d2', emb='#2a2a2a', emb2='#b02a2a', trou='#9a9080', belt='#2a2a2a', vest='#5a4e40', trim='#a89a80', skirt='#8a2a2a',
                      skirt2='#e8e0cc', scarf='#c83a3a', hat='#c8aa68', felt='#6a5a44', fur='#4a3c30', boots='#8a6a3a')],
    'hutsul': [dict(shirt='#efe8da', emb='#d87a20', emb2='#2a6a3a', trou='#b02828', belt='#c03030', vest='#e2c79a', trim='#c83030', skirt='#c84a20',
                    skirt2='#2a2a2a', scarf='#d04a2a', hat='#1e1e1e', felt='#1e1e1e', fur='#2a2222', boots='#5a3a22'),
               dict(shirt='#f0eadc', emb='#2a7a4a', emb2='#d0a020', trou='#e6e0d0', belt='#2a6a3a', vest='#d6b888', trim='#2a7a4a', skirt='#e09030',
                    skirt2='#7a2a2a', scarf='#2a6a8a', hat='#2a2a2a', felt='#2a2a2a', fur='#2a2222', boots='#4a3020')],
    'podillia': [dict(shirt='#f0ebe0', emb='#1a1a1a', emb2='#9a2020', trou='#3a3a3a', belt='#8a2020', vest='#1e1e22', trim='#9a2020', skirt='#1e1e22',
                      skirt2='#8a2020', scarf='#9a2020', hat='#dcc07a', felt='#262626', fur='#222222', boots='#2a1a12'),
                 dict(shirt='#efeadf', emb='#5a2a6a', emb2='#202020', trou='#5a4a3a', belt='#5a2a6a', vest='#3a2a2a', trim='#c0a050', skirt='#3a2a4a',
                      skirt2='#c0a050', scarf='#e0d8c0', hat='#d2b46e', felt='#3a3030', fur='#2a2424', boots='#6a2a1e')],
    'step': [dict(shirt='#eee6d6', emb='#c0302a', emb2='#2a4a8a', trou='#c03a2a', belt='#2a4a9a', vest='#2a4a8a', trim='#e0c050', skirt='#d0a030',
                  skirt2='#a02a2a', scarf='#e0c040', hat='#e0c27a', felt='#3a3028', fur='#4a3a2a', boots='#9a5a1a'),
             dict(shirt='#ebe2d0', emb='#2a2a2a', emb2='#c03a2a', trou='#2a4a8a', belt='#c03a2a', vest='#6a2a1a', trim='#d0a040', skirt='#3a6a3a',
                  skirt2='#d0a030', scarf='#a02a3a', hat='#d8b870', felt='#2a2622', fur='#3a2e24', boots='#7a2a1a')],
    'tatar': [dict(shirt='#efe8d8', emb='#c8a030', emb2='#8a1a2a', trou='#26262e', belt='#c8a030', vest='#5a1a2a', trim='#d8b040', skirt='#8a1a3a',
                   skirt2='#d8b040', scarf='#f2eee4', hat='#8a1a24', felt='#1e1e1e', fur='#1e1e1e', boots='#4a2a14'),
              dict(shirt='#ece4d2', emb='#2a6a7a', emb2='#c8a030', trou='#3a2a22', belt='#2a6a7a', vest='#1e3a4a', trim='#c8a030', skirt='#4a2a6a',
                   skirt2='#c8a030', scarf='#c83030', hat='#2a1e2a', felt='#2a1e2a', fur='#2a2222', boots='#3a2010')],
    'nord': [dict(shirt='#d8d0c0', emb='#3a5a8a', emb2='#c03030', trou='#5a5048', belt='#3a2a1a', vest='#7a6248', trim='#e8e0d0', skirt='#3a5a8a',
                  skirt2='#e0d8c8', scarf='#e8e0d0', hat='#6a5440', felt='#6a5440', fur='#d8d0c4', boots='#4a3626'),
             dict(shirt='#d0c8b8', emb='#8a2a2a', emb2='#e0d8c8', trou='#4a4a50', belt='#2a2a2a', vest='#5a4a3a', trim='#c8c0b0', skirt='#7a2a2a',
                  skirt2='#e0d8c8', scarf='#c8c0b0', hat='#4a3c30', felt='#4a3c30', fur='#bab0a4', boots='#3a2a1e')],
    'podunavya': [dict(shirt='#f2eee4', emb='#1f4f9a', emb2='#1e1e1e', trou='#1f2f5a', belt='#1f4f9a', vest='#2a3a5a', trim='#e8e0c8', skirt='#1f4f9a',
                       skirt2='#e8e0c8', scarf='#3a6ab0', hat='#d8bc78', felt='#3a3a3a', fur='#2a2a2a', boots='#2a1e14'),
                  dict(shirt='#ece6da', emb='#2a6a8a', emb2='#c03030', trou='#4a4a52', belt='#c03030', vest='#4a3a2a', trim='#c8b070', skirt='#2a6a8a',
                       skirt2='#c03030', scarf='#e8e0d0', hat='#c8b070', felt='#3a3a3a', fur='#3a3026', boots='#3a2a1a')],
}
SKINS = {'default': ['#e8bc98', '#dfae88', '#d6a27c', '#eac6a6', '#cf9a74', '#e2b490', '#d9a984', '#c99470'],
         'nord': ['#f0d0b8', '#e8c4a8', '#ecc8ac', '#dcb498', '#f2d6c0', '#e4bea2', '#ead0b8', '#dab096'],
         'tatar': ['#c8946c', '#b88660', '#c08a64', '#d09c74', '#ad7c58', '#c4906a', '#b98a64', '#a87652']}
HAIRS = {'default': ['#4a3020', '#2a1e16', '#6a4628', '#3a2818', '#7a5432', '#231812', '#8a6238', '#5a3a22'],
         'nord': ['#d8c078', '#c7ac62', '#a07848', '#e0cc90', '#b89058', '#8a6a40', '#d0b070', '#9a7a50'],
         'tatar': ['#1e1612', '#2e2018', '#35251d', '#201914', '#3a2a1e', '#16100c', '#2a1e16', '#40301e'],
         'hutsul': ['#2a1e16', '#4a3020', '#1e1612', '#3a2818', '#231812', '#5a3a22', '#2e2018', '#4a3426']}
IRIS = ['#5a3a22', '#3d6a8c', '#5a7040', '#2e2420', '#6f8a7a', '#47607e', '#7a5a30', '#3a4a5a']


def pick(d, culture):
    return d.get(culture, d['default'])


# ---------------------------------------------------------------- житель
class Person:
    def __init__(self, culture, female, variant, old=False, child=False):
        self.culture, self.female, self.variant, self.old, self.child = culture, female, variant, old, child
        self.key = '%s_%s_%s' % (culture, 'f' if female else 'm', ('old' if variant < 2 else 'old%d' % variant) if old else ('kid%d' % variant) if child else str(variant))
        r = random.Random(self.key)
        self.r = r
        self.t = Tex(self.key + 'tex')
        base = DRESS[culture][variant % 2]
        self.p = {k: C(v) for k, v in base.items()}
        # у кожного варіанта — трохи інший відтінок одягу (не всі в однакових шароварах)
        tint = [1.0, 1.0, 1.06, 0.92, 1.03, 0.95, 1.08, 0.9][variant]
        for k in ('trou', 'vest', 'skirt', 'scarf', 'belt'):
            self.p[k] = mul(self.p[k], tint)
        alt = [None, None, '#4a4238', '#2e4a36', None, '#5a3424', '#3a3e4a', None][variant]
        if alt and not female:
            self.p['trou'] = C(alt)
        belts = ['#b02a2a', '#2a4a8a', '#2a6a3a', '#c89030', '#6a2a6a', '#a03020', '#1e1e1e', '#2a6a7a']
        if variant in (3, 5, 6):
            self.p['belt'] = C(belts[(variant * 3 + len(culture)) % len(belts)])
        if variant >= 4:  # інша пара кольорів вишивки
            self.p['emb'], self.p['emb2'] = self.p['emb2'], self.p['emb']
            if lum(self.p['emb']) > 200:
                self.p['emb'] = C('#b02828')
        skins = pick(SKINS, culture)
        self.skin = C(skins[(variant * 3 + (1 if female else 0)) % len(skins)])
        hairs = pick(HAIRS, culture)
        self.hair = C(hairs[(variant * 5 + (3 if female else 0)) % len(hairs)])
        if old:
            self.hair = C('#d0ccc4' if variant % 3 else '#a8a49c') if variant % 2 == 0 or female else mix(self.hair, C('#c8c4bc'), 0.65)
            self.skin = mul(self.skin, 0.95)
        self.iris = C(IRIS[(variant * 7 + (2 if female else 0) + (1 if culture == 'nord' else 0)) % len(IRIS)])
        if culture == 'nord' and variant % 3 != 2:
            self.iris = C(['#4a7aa8', '#6a8aa0', '#5a7a6a'][variant % 3])
        self.motif = CULT_MOTIF[culture][variant % 2 if variant < 4 else (variant + 1) % 2]
        self.married = female and not child and (variant % 2 == 1 or culture in ('tatar', 'nord') or old)
        # зачіска / обличчя
        v = variant
        self.moustache = (not female and not child) and (old or v not in (2,)) and culture != 'nord' or (not female and not child and culture == 'nord' and v % 3 == 0)
        self.beard = not female and not child and (culture == 'nord' and v % 2 == 0 or old and v in (3, 5, 7) or culture == 'tatar' and old)
        self.stubble = not female and not child and not self.beard and v in (5,)
        self.droop = culture in ('step', 'naddnipro', 'podillia') and v % 3 == 0  # козацькі вуса підковою
        self.chub = not female and not child and culture in ('step', 'naddnipro') and v in (0, 4) and not old  # оселедець
        self.long = not female and culture == 'hutsul' and not child  # гуцули — довге волосся до плечей
        self.bald = not female and old and v in (2, 6)
        self.freckles = (child or not female and v == 6) and culture in ('polissia', 'nord', 'naddnipro') or female and v == 4
        self.blush = female or child
        self.vest = self._vest()
        self.sash = not female and not child and (culture in ('step', 'naddnipro', 'tatar') or v % 3 == 0)
        self.necklace = female and culture not in ('nord',) and (not child or v % 2 == 0)
        self.apron = female and not child and (v in (2, 3, 6) or culture == 'podillia')
        self.barefoot = child and v % 3 != 1
        self.postoly = culture in ('hutsul', 'polissia') and not self.barefoot and (v % 2 == 0 or culture == 'polissia' and old)
        self.long_shirt = child and not female and v % 2 == 0  # малі хлопці — у довгій сорочці, без штанів

    def _vest(self):
        c, f, v = self.culture, self.female, self.variant
        if c == 'nord':
            return 'kozhukh'
        if c == 'hutsul':
            return 'keptar' if v % 4 != 3 else None
        if self.child:
            return None if v % 3 else 'zhylet'
        if f:
            return 'kersetka' if v % 4 != 2 else None
        return 'zhylet' if v % 3 == 1 else 'svyta' if v % 3 == 2 and c in ('polissia', 'podillia') else None


# ---------------------------------------------------------------- голова
def paint_head(img, P):
    t, sk, hr = P.t, P.skin, P.hair
    brow = mul(hr, 0.62) if lum(hr) * 0.62 < lum(sk) * 0.7 else mul(sk, 0.52)
    if P.old and not P.female:
        brow = mul(C('#b4b0a8'), 0.5)
    lash = C('#2a1c16')
    white = C('#f2ece2')
    lip = C('#c26a62') if P.female else C('#b47a6a') if P.child else mix(sk, C('#a0403a'), 0.6 if P.beard else 0.45)
    if P.female and P.variant in (3, 6):
        lip = C('#b8504c')
    shadow = mul(sk, 0.86)

    def skinpx(x, y):
        return t.noise('sk', x // 2, y // 2, 0.018) and mul(sk, t.noise('sk', x // 2, y // 2, 0.018))

    def hairpx(x, y):
        return t.hair(hr, x, y)

    def front(x, y):
        # 16×16; дзеркальні пари: x ↔ 15−x
        m = min(x, 15 - x)
        # волосся над чолом
        if P.bald:
            if y <= 1:
                return mul(sk, 0.97)
            if y <= 3 and m <= 1:
                return hairpx(x, y)
        elif P.female:
            # проділ посередині, пасма вниз скронями
            if y <= 1 or y == 2 and (m <= 4 or x in (7, 8) and False) or y == 3 and m <= 2 or y <= 6 and m == 0:
                return hairpx(x, y)
        else:
            fringe = P.variant % 3
            if y <= 1 or y == 2 and (m <= 2 or fringe == 1 and m >= 4 and x % 3 == 0) or y == 3 and m <= 1 or y <= 7 and m == 0 and not P.child:
                return hairpx(x, y)
            if fringe == 2 and y == 2 and 3 <= x <= 9:
                return hairpx(x, y)  # чуб набік
        # зморшки на чолі в старих
        if P.old and y == 3 and 4 <= x <= 11 and x % 3 != 0:
            return mul(sk, 0.85)
        # брови (рядок 5; точки вибірки — x=3 і x=13)
        thick = not P.female and P.variant % 2 == 0
        if y == 5 and (2 <= x <= 5 or 10 <= x <= 13):
            if P.female and m == 2:
                return mix(brow, sk, 0.25)
            return brow
        if y == 4 and thick and (3 <= x <= 4 or 11 <= x <= 12):
            return mix(brow, sk, 0.35)
        # очі: рядок 6 — вії й верхня повіка, рядок 7 — білок, райдужка (x=3 / x=12), білки в точках вибірки (5 і 11)
        if y == 6 and (2 <= x <= 5 or 10 <= x <= 13):
            if x in (3, 12):
                return mul(P.iris, 0.55)
            return lash if not P.old else mul(sk, 0.62)
        if y == 6 and P.female and x in (1, 14):
            return lash  # стрілочка вій
        if y == 7 and (2 <= x <= 5 or 10 <= x <= 13):
            if x in (3, 12):
                return P.iris
            return white
        if y == 8 and (2 <= x <= 5 or 10 <= x <= 13):
            return mul(sk, 0.9) if P.old or m in (2,) else mul(sk, 0.96)
        if P.old and y == 7 and m == 1:
            return mul(sk, 0.82)  # «гусячі лапки»
        # ніс: тінь під ним (сам ніс — окремий кубик спереду)
        if y == 12 and 6 <= x <= 9 and not P.moustache:
            return mul(sk, 0.84)
        if 8 <= y <= 11 and x in (6, 9):
            return mul(sk, 0.93)
        # рум'янець, ластовиння
        if P.blush and y in (9, 10) and 2 <= m <= 4:
            return mix(sk, C('#e07a6a'), 0.28 if y == 9 else 0.18)
        if P.freckles and y in (9, 10) and (x in (3, 5, 11, 13) and y == 9 or x in (4, 12) and y == 10):
            return mul(sk, 0.82)
        # вуса
        if P.moustache:
            mc = hr if not P.old else mix(hr, C('#e8e4dc'), 0.2)
            if y == 11 and 4 <= x <= 11:
                return t.hair(mc, x, y, 'mo')
            if y == 12 and (3 <= x <= 5 or 10 <= x <= 12):
                return t.hair(mc, x, y, 'mo')
            if P.droop and y in (13, 14) and x in (3, 4, 11, 12):
                return t.hair(mc, x, y, 'mo')
            if not P.droop and y == 12 and 6 <= x <= 9:
                return mul(mc, 0.9)
        # рот (рядок 13; вибірка x=7 і x=9)
        if y == 13 and 6 <= x <= 9:
            return lip if 6 < x < 9 or P.female else mul(lip, 0.92)
        if y == 13 and x in (5, 10) and not (P.moustache and P.droop):
            return mul(sk, 0.86)
        if y == 14 and 6 <= x <= 9 and not P.beard:
            return mul(sk, 0.93)
        # борода / щетина
        if P.beard and (y >= 14 or y >= 12 and m <= 3 or y == 13 and m <= 5):
            bc = t.hair(hr if not P.old else mix(hr, C('#ece8e0'), 0.3), x, y, 'be')
            return mul(bc, 0.82) if y == 15 else bc
        if P.stubble and y >= 12 and (m <= 4 or y >= 14):
            return mix(sk, hr, 0.18 if (x + y) % 2 else 0.1)
        # вилиці й щелепа
        if m == 0 and y >= 8:
            return mul(sk, 0.9)
        if y == 15:
            return mul(sk, 0.93)
        return mul(sk, t.noise('sk', x // 2, y // 2, 0.018))

    def side(f, x, y):
        # 16×16 бічна грань: x=0 — від потилиці (для right) / від обличчя (для left) — дзеркалимо, щоб вухо було по центру
        back_x = x if f == 'right' else 15 - x  # 0 — потилиця, 15 — обличчя
        if P.bald:
            if y <= 4:
                return mul(sk, 0.97)
            if y <= 9 and back_x <= 9:
                return hairpx(x, y)
        else:
            top = 4 if P.female else 3
            if y <= top or back_x <= (13 if P.female else 8) and y <= (15 if P.female else 9) or P.long and back_x <= 11:
                return hairpx(x, y)
            if not P.female and back_x >= 13 and y <= 8 and not P.child:
                return hairpx(x, y)  # бакенбарди
        # вухо
        if 6 <= back_x <= 8 and 6 <= y <= 10:
            return mul(sk, 0.82) if back_x == 7 and 7 <= y <= 9 else mul(sk, 0.94)
        if P.beard and y >= 11 and back_x >= 9:
            return t.hair(hr, x, y, 'be')
        return mul(sk, 0.97 * t.noise('sk', x // 2, y // 2, 0.02))

    def back(x, y):
        if P.bald:
            return hairpx(x, y) if 6 <= y <= 11 else mul(sk, 0.97) if y < 6 else mul(sk, 0.94)
        if P.female or P.long or y <= 10:
            return hairpx(x, y)
        if y == 11:
            return hairpx(x, y) if x % 2 else mul(sk, 0.9)
        return mul(sk, 0.92)

    def top(x, y):
        if P.bald:
            m = min(x, 15 - x, y, 15 - y)
            return hairpx(x, y) if m <= 1 else mul(sk, 1.0)
        if P.female and x in (7, 8) and not P.married:
            return mul(sk, 0.9)  # проділ
        return hairpx(x, y)

    def fn(f, x, y, fw, fh):
        if f == 'front':
            return front(x, y)
        if f in ('right', 'left'):
            return side(f, x, y)
        if f == 'back':
            return back(x, y)
        if f == 'top':
            return top(x, y)
        return mul(sk, 0.85)

    box(img, 0, 0, 8, 8, 8, fn)
    # ніс
    box(img, 24, 0, 2, 2, 1, lambda f, x, y, fw, fh: mul(sk, 1.02 if f == 'front' and y < 2 else 0.9 if f == 'front' else 0.95) if f != 'bottom' else mul(sk, 0.7))


def paint_hair_overlay(img, P):
    """Шар над головою (inflate .4): хустка, очіпок, вінок, коса, оселедець, гуцульське довге волосся."""
    t, hr, p = P.t, P.hair, P.p
    flowers = [C('#d83030'), C('#f0d040'), C('#f4f0e8'), C('#3a8acf'), C('#e87a2a')]
    leaf = C('#3a7a32')
    ribbon = [C('#d83030'), C('#f0c030'), C('#3a8a3a'), C('#2a5ab0'), C('#f0f0f0')]

    def scarf_px(x, y, key):
        sc = p['scarf']
        # хустка з квітами по темному/яскравому полю
        if (x + 2 * y) % 9 == 0 and (x * 3 + y) % 2 == 0:
            return mul(flowers[(x + y) % len(flowers)], 0.95) if lum(sc) < 150 else mul(sc, 0.75)
        return t.linen(sc, x, y, key)

    def fn(f, x, y, fw, fh):
        if P.female:
            if P.married:
                if P.culture == 'tatar':
                    # біле покривало (марама) з вишитим краєм
                    if f == 'front':
                        return None if y >= 4 else (mul(p['emb'], 1) if y == 3 and x % 2 == 0 else t.linen(p['scarf'], x, y))
                    if f in ('left', 'right', 'back'):
                        return t.linen(p['scarf'], x, y) if y < 15 else mul(p['emb'], 1)
                    return t.linen(p['scarf'], x, y)
                if P.culture == 'nord' or P.variant % 4 == 3 or P.old and P.variant % 2 == 0:
                    # очіпок + намітка: білий, щільно, лоб відкритий
                    sc = C('#f0ebe0') if P.old or P.culture == 'nord' else p['scarf']
                    if f == 'front':
                        return None if y >= 4 else (mul(p['emb'], 0.95) if y == 3 else t.linen(sc, x, y))
                    if f in ('left', 'right'):
                        return t.linen(sc, x, y) if y < 13 else None
                    if f == 'back':
                        return t.linen(sc, x, y)
                    return t.linen(sc, x, y)
                # хустка, зав'язана під бородою (вузол позаду — кінці звисають)
                if f == 'front':
                    if y < 3 or y < 15 and (x <= 1 or x >= 14):
                        return scarf_px(x, y, 'sc')
                    if y == 3 and 1 < x < 14:
                        return mul(p['scarf'], 0.8)
                    return None
                if f in ('left', 'right'):
                    return scarf_px(x, y, 'sc') if y < 16 else None
                if f == 'back':
                    return scarf_px(x, y, 'sc')
                return scarf_px(x, y, 'sc')
            # дівчина: вінок із квітів і стрічки, коса позаду
            if f == 'front':
                if y in (0, 1):
                    return flowers[(x // 2 + y) % len(flowers)] if (x + y) % 3 else leaf
                return None
            if f in ('left', 'right'):
                if y in (0, 1):
                    return flowers[(x // 2 + 1 + y) % len(flowers)] if (x + y) % 3 else leaf
                return None
            if f == 'back':
                if y in (0, 1):
                    return leaf if x % 3 else flowers[x % len(flowers)]
                # коса — посередині, плетена; стрічки звисають обабіч
                if 6 <= x <= 9 and y >= 2:
                    k = 1.15 if (x + y) % 4 < 2 else 0.85
                    return mul(hr, k) if y < 15 else ribbon[0]
                if x in (4, 11) and y >= 4:
                    return ribbon[(y // 4 + (0 if x == 4 else 2)) % len(ribbon)]
                return None
            if f == 'top':
                if (x in (0, 15) or y in (0, 15)) and (x + y) % 2 == 0:
                    return flowers[(x + y) % len(flowers)]
                return None
            return None
        # чоловіки
        if P.chub and f == 'top':
            # оселедець: довге пасмо з тім'я, решта голови голена (тому на голові — шкіра)
            return t.hair(hr, x, y) if 6 <= x <= 9 and y <= 9 else None
        if P.chub and f in ('left', 'right'):
            back_x = x if f == 'right' else 15 - x
            return t.hair(hr, x, y) if back_x >= 6 and y <= 1 + (back_x - 6) and y <= 9 else None
        if P.long and f in ('left', 'right', 'back'):
            back_x = x if f == 'right' else 15 - x if f == 'left' else 0
            return t.hair(hr, x, y) if y >= 12 and (f == 'back' or back_x <= 10) else None
        if not P.bald and not P.chub and f == 'top' and P.variant % 4 == 1:
            # кучері, що вибиваються з-під шапки
            return t.hair(hr, x, y) if (x * 3 + y * 5) % 4 == 0 else None
        return None

    box(img, 32, 0, 8, 8, 8, fn)
    if P.chub:
        # голене тім'я під оселедцем: на самій голові — шкіра замість волосся
        x0, y0, fw, fh = faces(0, 0, 8, 8, 8)['top']
        for y in range(fh):
            for x in range(fw):
                img.putpixel((x0 + x, y0 + y), mul(P.skin, 0.97 * LIGHT['top']))
        for f in ('right', 'left', 'back'):
            x0, y0, fw, fh = faces(0, 0, 8, 8, 8)[f]
            for y in range(min(fh, 7)):
                for x in range(fw):
                    img.putpixel((x0 + x, y0 + y), mix(P.skin, P.hair, 0.12 if (x + y) % 2 else 0.04))


# ---------------------------------------------------------------- тулуб
def paint_body(img, P):
    t, p = P.t, P.p
    shirt, emb, emb2 = p['shirt'], p['emb'], p['emb2']
    belt_top = 16  # рядки 16..19 — пояс

    def belt_px(x, y, f):
        if P.sash:
            # кушак: широкий, складки навскіс, кінці звисають спереду збоку
            k = 1.12 if (x + y) % 5 == 0 else 0.86 if (x + y * 2) % 5 == 0 else 1.0
            return mul(p['belt'], k)
        # крайка: ткані смужки й ромбики
        if y in (belt_top, belt_top + 3):
            return mul(p['belt'], 0.7)
        if (x + (y - belt_top)) % 4 == 0:
            return p['trim'] if lum(p['trim']) > 120 else C('#e8d8b0')
        return p['belt']

    def low_px(x, y, f):
        # нижче пояса: штани / спідниця / довга сорочка
        if P.female:
            return t.wool(p['skirt'], x, y)
        if P.long_shirt:
            return t.linen(shirt, x, y)
        if P.culture == 'tatar':
            return t.wool(p['trou'], x, y)
        return t.wool(p['trou'], x, y)

    def fn(f, x, y, fw, fh):
        if f == 'top':
            return t.linen(shirt, x, y)
        if f == 'bottom':
            return mul(low_px(x, y, f), 0.9)
        if belt_top <= y < belt_top + 4 and not P.long_shirt:
            if P.sash and f == 'front' and x in (11, 12) and y == belt_top + 3:
                return mul(p['belt'], 0.8)
            return belt_px(x, y, f)
        if P.long_shirt and belt_top + 1 <= y < belt_top + 3:
            return mul(p['belt'], 0.95)  # тоненький поясок
        if y >= belt_top + 4:
            return low_px(x, y, f)
        c = t.linen(shirt, x, y)
        # складки сорочки над поясом
        if y in (belt_top - 1, belt_top - 2) and x % 3 == 0:
            c = mul(c, 0.9)
        if f == 'front':
            m = min(x, 15 - x)
            # комір-стійка з вишивкою
            if y in (0, 1) and 4 <= x <= 11:
                return emb if (x + y) % 2 == 0 else emb2
            # пазуха: вишита смуга посередині (у жінок — ширша, на всі груди)
            if P.female:
                if 2 <= y <= 9 and 3 <= x <= 12:
                    ch = motif_px(P.motif, x - 3, y - 2)
                    if ch == 'x':
                        return emb
                    if ch == 'o':
                        return emb2
            else:
                if 2 <= y <= 11 and x in (6, 7, 8, 9):
                    ch = motif_px(P.motif, x - 6, y - 2)
                    if x in (7, 8) and y <= 4:
                        return mul(shirt, 0.8)  # розріз пазухи
                    if ch in ('x', 'o'):
                        return emb if ch == 'x' else emb2
                if y == 2 and x in (6, 9) and P.variant % 2 == 0:
                    return C('#c02828')  # червона зав'язка
            # намисто: два-три разки коралів дугою, посередині — дукач
            if P.necklace:
                for i, (yy, span) in enumerate(((2, 4), (3, 5), (4, 5))[: 2 if P.child else 3]):
                    arc = yy + (1 if m >= span else 0)
                    if y == arc and m >= 2 and (x + i) % 2 == 0:
                        return C(['#c8202a', '#e0303a', '#a8141e'][i]) if not (P.culture == 'tatar') else C('#d8b040')
                if not P.child and P.variant % 2 == 1 and y in (6, 7) and x in (7, 8):
                    return C('#e0c050') if y == 6 else C('#b89030')  # дукач
            # тінь під грудьми й складки
            if not P.female and y in (12, 13) and x in (4, 11):
                return mul(c, 0.92)
        if f == 'back' and y in (0, 1) and 4 <= x <= 11:
            return mul(emb, 0.95) if x % 2 == 0 else c
        return c

    box(img, 16, 16, 8, 12, 4, fn)


def paint_arms(img, P):
    t, p, sk = P.t, P.p, P.skin
    shirt, emb, emb2 = p['shirt'], p['emb'], p['emb2']
    sleeve_dark = P.culture == 'nord' and not P.female

    def fn(f, x, y, fw, fh):
        base = p['vest'] if sleeve_dark else shirt
        if f == 'bottom':
            return mul(sk, 0.85)
        if y >= 20:
            # кисть: пальці, тінь між ними
            if f == 'front' and y >= 21 and x % 2 == 1:
                return mul(sk, 0.9)
            if y == 23:
                return mul(sk, 0.92)
            return mul(sk, t.noise('hand', x // 2, y, 0.02))
        if f == 'top':
            if not sleeve_dark and 2 <= x <= 5 and 2 <= y <= 5:
                return emb if (x + y) % 2 == 0 else emb2
            return t.linen(base, x, y)
        # плечики: широка вишита смуга
        if not sleeve_dark and 2 <= y <= 7:
            ch = motif_px(P.motif, x + (y // 5), y - 2)
            if y in (2, 7):
                return mul(emb, 0.95)
            if ch == 'x':
                return emb
            if ch == 'o':
                return emb2
        # чохла (манжет) з вишивкою
        if 17 <= y <= 19:
            if sleeve_dark:
                return t.fur(p['fur'], x, y)
            return emb if y == 18 else (emb2 if x % 2 == 0 else t.linen(shirt, x, y)) if y in (17, 19) else t.linen(shirt, x, y)
        c = t.linen(base, x, y) if not sleeve_dark else t.wool(base, x, y)
        # широкий рукав: зібрані складки біля зап'ястя й ліктя
        if y in (15, 16) and x % 2 == 0 or y in (10, 11) and x % 4 == 1:
            c = mul(c, 0.88)
        if f in ('right', 'left') and x in (0, 7):
            c = mul(c, 0.94)
        return c

    box(img, 40, 16, 4, 12, 4, fn)


def paint_legs(img, P):
    t, p, sk = P.t, P.p, P.skin

    def boot(f, x, y, fh):
        b = p['boots']
        if P.female and P.culture in ('naddnipro', 'step', 'podillia') and not P.old:
            b = C('#a8282a') if P.variant % 2 == 0 else C('#c8902a')  # червоні чи жовті сап'янові чобітки
        if y == fh - 1:
            return mul(b, 0.55)  # підошва
        if y == fh - 2 and f == 'front':
            return mul(b, 0.8)
        if y == 16 and not P.postoly:
            return mul(b, 1.18)  # халява
        if f == 'front' and x in (2, 3) and y in (17, 18, 19):
            return mul(b, 1.25)  # відблиск шкіри
        return t.leather(b, x, y - 16, 8)

    def postoly(f, x, y, fh):
        # постоли зі шкіри, онучі білі, перехрещені волоками
        if y >= 21:
            return mul(C('#8a5a32'), 1.1 if y == 21 else 0.85 if y == 23 else 1.0)
        onucha = C('#e6dfd0')
        if (x + y) % 6 in (0, 1) or (x - y) % 6 in (0, 1):
            return C('#3a2a1e')  # волоки навхрест
        return t.linen(onucha, x, y, 'on')

    def fn(f, x, y, fw, fh):
        if f == 'top':
            return t.wool(p['trou'], x, y)
        if f == 'bottom':
            return mul(sk, 0.75) if P.barefoot else mul(p['boots'], 0.5)
        if P.barefoot and y >= 18:
            if y >= 22 and f == 'front' and x % 2 == 0:
                return mul(sk, 0.86)  # пальці
            return mul(sk, 0.98 if y < 22 else 0.94)
        if P.postoly and y >= 12:
            return postoly(f, x, y, fh)
        if not P.barefoot and not P.postoly and y >= 16:
            return boot(f, x, y, fh)
        # вище взуття
        if P.female or P.long_shirt:
            if P.long_shirt and y < 14:
                return t.linen(p['shirt'], x, y)
            return mul(t.linen(p['shirt'], x, y), 0.92)  # нижня сорочка / підтичка
        c = t.wool(p['trou'], x, y)
        # шаровари: широкі, глибокі складки вздовж і «напуск» над чобітьми
        if x % 4 == 1 and y < 14:
            c = mul(c, 0.84)
        if x % 4 == 3 and y < 14:
            c = mul(c, 1.06)
        if y in (14, 15):
            c = mul(c, 0.9 if x % 2 else 1.04)
        if P.culture == 'hutsul' and P.variant % 2 == 0 and f in ('right', 'left') and x in (3, 4):
            return mul(p['emb'], 1)  # лампаси на гачах
        return c

    box(img, 0, 16, 4, 12, 4, fn)


def paint_coat(img, P):
    """Керсетка / кептар / жилетка / свита / кожух — шар поверх тулуба (inflate .3)."""
    t, p, kind = P.t, P.p, P.vest
    if kind is None:
        box(img, 16, 32, 8, 12, 4, lambda *a: CLEAR, light=False)
        return
    vest, trim = p['vest'], p['trim']

    def fn(f, x, y, fw, fh):
        if f in ('top', 'bottom'):
            return None if kind != 'kozhukh' else t.fur(p['fur'], x, y)
        if kind in ('kozhukh', 'svyta'):
            # кожух / свита — до стегон, запах спереду, хутряна облямівка в кожуха
            if y >= 22:
                return t.fur(p['fur'], x, y) if kind == 'kozhukh' else mul(vest, 0.85)
            if f == 'front' and x in (7, 8):
                return t.fur(p['fur'], x, y) if kind == 'kozhukh' else mul(vest, 0.8)
            if f == 'front' and x in (6, 9) and y % 5 == 2 and kind == 'svyta':
                return C('#c8a050')
            if 16 <= y <= 19:
                return mul(p['belt'], 0.95)
            return t.wool(vest, x, y)
        if y > 15:
            return None
        if f == 'front':
            if 5 < x < 10:
                return None  # спереду відкрита — видно вишиту пазуху
            if x in (5, 10):
                return trim
            if kind == 'kersetka' and x in (4, 11) and y % 4 == 1:
                return C('#e0c050')  # ґудзики
            if kind == 'keptar':
                # кептар: кожушок з аплікацією — червоні й зелені «китички», чорне хутро по краю
                if x in (4, 11) or y >= 14:
                    return t.fur(C('#2a2222'), x, y)
                if (x * 2 + y) % 6 == 0:
                    return p['emb']
                if (x + y * 3) % 7 == 0:
                    return C('#2a7a3a')
                return t.leather(vest, x, y, 16)
        if f in ('left', 'right') and y < 2:
            return None  # пройма для рукава
        if kind == 'keptar':
            if y >= 14:
                return t.fur(C('#2a2222'), x, y)
            return p['emb'] if (x * 2 + y) % 7 == 0 else t.leather(vest, x, y, 16)
        if kind == 'kersetka' and f == 'back' and y >= 11:
            # фалди позаду
            return mul(vest, 0.82 if x % 2 else 1.08)
        c = t.wool(vest, x, y)
        if y == 15:
            c = trim if kind == 'kersetka' else mul(vest, 0.85)
        return c

    box(img, 16, 32, 8, 12, 4, fn)


def paint_skirt(img, P):
    """Спідниця (0,48) 8×11×5; поли skirt_front/back беруть ту саму текстуру з (0,50) — нижній поділ збігається."""
    t, p = P.t, P.p

    def fn(f, x, y, fw, fh):
        if f == 'top':
            return None
        if f == 'bottom':
            return mul(p['skirt'], 0.6)
        if not P.female:
            # ряса священника: чорна, складки
            return mul(C('#1c1a1e'), 1.12 if x % 4 == 0 else 0.92 if x % 4 == 2 else 1.0)
        hem = y >= fh - 3
        c1, c2 = p['skirt'], p['skirt2']
        # фартух спереду (запаска / попередниця)
        if P.apron and f == 'front' and 2 <= x <= 13:
            ap = C('#f0ebe0') if P.culture != 'podillia' else C('#1e1e22')
            if y >= fh - 5 and y <= fh - 2:
                ch = motif_px(P.motif, x, y)
                if ch == 'x':
                    return p['emb']
                if ch == 'o':
                    return p['emb2']
            if x in (2, 13):
                return mul(ap, 0.9)
            return t.linen(ap, x, y, 'ap')
        if P.culture in ('naddnipro', 'step'):
            # плахта: великі клітини, між ними — тонкі смужки
            cx, cy = x % 5, y % 5
            if cx == 0 or cy == 0:
                return mul(C('#1e1a1a'), 1.1)
            base = mix(c1 if ((x // 5) + (y // 5)) % 2 else c2, C('#2a1a1a'), 0.25)
            if abs(cx - 2.5) + abs(cy - 2.5) <= 1.0:
                return mix(p['trim'], base, 0.3)  # ромбик посеред клітинки
            return t.wool(base, x, y)
        if P.culture == 'hutsul':
            # запаска: густі вертикальні смуги, металізована нитка
            k = x % 6
            col = c1 if k in (0, 1, 2) else c2 if k == 3 else p['emb'] if k == 4 else C('#e0c060')
            return t.wool(col, x, y)
        if P.culture == 'polissia':
            if y in (fh - 6, fh - 4):
                return c2
            return t.linen(c1, x, y)
        if hem:
            if y == fh - 2 and x % 2 == 0:
                return p['emb']
            return c2
        c = t.wool(c1, x, y)
        if x % 4 == 0:
            c = mul(c, 0.9)  # зборки
        return c

    box(img, 0, 48, 8, 11, 5, fn)


def paint_hats(img, P):
    t, p = P.t, P.p
    straw = P.culture in ('naddnipro', 'step', 'podillia', 'polissia', 'podunavya')
    brim_c = p['hat'] if straw else p['felt']
    if P.culture == 'tatar':
        brim_c = p['felt']

    def brim(f, x, y, fw, fh):
        if f in ('top', 'bottom'):
            # центр (під тулією) — темніше; плетіння по колу
            cx, cy = x - 8.5, y - 8.5
            r = math.hypot(cx, cy)
            c = t.straw(brim_c, int(r * 2), int(math.atan2(cy, cx) * 6)) if straw else t.wool(brim_c, x, y)
            return mul(c, 0.8 if f == 'bottom' else 1.0)
        return mul(brim_c, 0.85)

    box(img, 26, 48, 9, 1, 9, brim)

    def crown(f, x, y, fw, fh):
        if P.culture == 'tatar':
            # фес / калпак: оксамит із золотим шитвом
            if f == 'top':
                return C('#d8b040') if (x in (5, 6) and y in (5, 6)) else mul(p['hat'], 1.05)
            if y >= fh - 2:
                return C('#d8b040') if x % 2 == 0 else mul(C('#d8b040'), 0.8)
            return t.wool(p['hat'], x, y)
        if f == 'top':
            return t.straw(brim_c, x, y) if straw else t.wool(brim_c, x, y)
        if y in (3, 4):
            if P.culture == 'hutsul':
                # крисаня: різнобарвний пасок і мосяжні ґудзики
                return [C('#d83030'), C('#f0d040'), C('#2a8a4a'), C('#3a6ac0')][x // 2 % 4] if (x + y) % 3 else C('#e0c060')
            return C('#1e1a18') if straw else C('#8a2a2a')
        return t.straw(brim_c, x, y) if straw else t.wool(brim_c, x, y)

    box(img, 40, 32, 6, 3, 6, crown)

    def cap(f, x, y, fw, fh):
        # смушева шапка (кучма); у козака — червоний шлик-верх
        fur = p['fur'] if P.culture != 'nord' else C('#6a5848')
        if f == 'top':
            if P.culture in ('step', 'naddnipro') and P.variant % 2 == 0:
                return t.wool(C('#b0242a'), x, y)
            return t.fur(fur, x, y)
        if f == 'bottom':
            return mul(fur, 0.6)
        return t.fur(fur, x, y)

    box(img, 0, 64, 8, 3, 8, cap)


def paint(P):
    img = Image.new('RGBA', (TW, TH), CLEAR)
    paint_head(img, P)
    paint_hair_overlay(img, P)
    paint_body(img, P)
    paint_arms(img, P)
    paint_legs(img, P)
    paint_coat(img, P)
    paint_skirt(img, P)
    paint_hats(img, P)
    return img


# ---------------------------------------------------------------- перевірка лиця (як SettlerFace.analyse)
def analyse(img):
    k = img.width // 64

    def rgb(x, y):
        return img.getpixel((x * k + k // 2, y * k + k // 2))

    def white(c):
        lo, hi = min(c[:3]), max(c[:3])
        return lo if c[3] > 128 and lo >= 160 and hi - lo < 60 else 0

    def red(c):
        return c[0] - (c[1] + c[2]) / 2

    eye, best = 3, 0
    for r in range(1, 6):
        for a in (1, 2):
            b = 7 - a
            wa, wb = white(rgb(8 + a, 8 + r)), white(rgb(8 + b, 8 + r))
            if wa > 0 and wb > 0 and wa + wb > best:
                best, eye = wa + wb, r
    skin = rgb(11, 8 + eye)
    ls = lum(skin)
    b1, b2, mid = rgb(9, 8 + eye - 1), rgb(14, 8 + eye - 1), rgb(11, 8 + eye - 1)
    brows = lum(b1) < ls * 0.78 and lum(b2) < ls * 0.78 and abs(lum(mid) - ls) < ls * 0.18
    mouth, br = min(7, eye + 3), 12
    for r in range(eye + 2, 8):
        d = (red(rgb(11, 8 + r)) + red(rgb(12, 8 + r))) / 2 - red(skin)
        if d > br:
            br, mouth = d, r
    return best > 0, eye, brows, mouth


# ---------------------------------------------------------------- прев'ю (рендер моделі)
def bones(P):
    m = hd.M()
    up = m.bone('upper', None, (0, 12, 0))
    body = m.bone('body', 'upper', (0, -12, 0))

    def cube(b, uv, o, s, inf=0.0):
        m.cube(b, 'c', *o, *s, None, inflate=inf)
        b['cubes'][-1]['uv'] = uv

    cube(body, (16, 16), (-4, 0, -2), (8, 12, 4))
    if P.vest:
        cube(body, (16, 32), (-4, 0, -2), (8, 12, 4), 0.3)
    head = m.bone('head', 'upper', (0, -12, 0))
    cube(head, (0, 0), (-4, -8, -4), (8, 8, 8))
    cube(head, (24, 0), (-1, -4, -5), (2, 2, 1))
    cube(head, (32, 0), (-4, -8, -4), (8, 8, 8), 0.4)
    hat = not P.female and not P.child
    style = P.variant % 4
    if hat and P.variant >= 2:
        brim = style == 0 or style == 1 and P.culture == 'hutsul'
        crown = brim or P.culture == 'tatar' and style != 2
        capv = not brim and not crown and style != 2
    elif hat:
        brim = P.culture == 'hutsul' or P.variant == 0 and P.culture not in ('tatar', 'nord')
        crown = brim or P.culture == 'tatar'
        capv = not crown and not brim and P.culture != 'tatar'
    else:
        brim = crown = capv = False
    if brim:
        cube(head, (26, 48), (-4.5, -8.6, -4.5), (9, 1, 9), 0.6)
    if crown:
        cube(head, (40, 32), (-3, -11.5, -3), (6, 3, 6), 0.5)
    if capv:
        cube(head, (0, 64), (-4, -10, -4), (8, 3, 8), 0.7)
    ra = m.bone('right_arm', 'upper', (-5, -10, 0), (-0.1, 0, 0.08))
    cube(ra, (40, 16), (-3, -2, -2), (4, 12, 4))
    la = m.bone('left_arm', 'upper', (5, -10, 0), (0.1, 0, -0.08))
    cube(la, (40, 16), (-1, -2, -2), (4, 12, 4))
    rl = m.bone('right_leg', None, (-1.9, 12, 0))
    cube(rl, (0, 16), (-2, 0, -2), (4, 12, 4))
    ll = m.bone('left_leg', None, (1.9, 12, 0))
    cube(ll, (0, 16), (-2, 0, -2), (4, 12, 4))
    if P.female:
        sk = m.bone('skirt', None, (0, 12, 0))
        cube(sk, (0, 48), (-4, -2, -2.5), (8, 11, 5), 0.35)
    return m.B


def preview(people, path, title):
    cells = []
    for P in people:
        img = P.img
        a = hd.render(bones(P), img, yaw=-28, pitch=10, ppu=7)
        b = hd.render(bones(P), img, yaw=152, pitch=10, ppu=7)
        pair = Image.new('RGBA', (a.width + b.width + 6, max(a.height, b.height)), (0, 0, 0, 0))
        pair.alpha_composite(a, (0, pair.height - a.height))
        pair.alpha_composite(b, (a.width + 6, pair.height - b.height))
        cells.append((pair, P.key))
    hd.sheet(cells, 6, title).save(path)


CULTURES = list(DRESS)


def everyone():
    for c in CULTURES:
        for female in (False, True):
            for v in range(8):
                yield Person(c, female, v)
                yield Person(c, female, v, child=True)
                if v >= 2:
                    yield Person(c, female, v, old=True)
            yield Person(c, female, 1, old=True) if False else None


def main():
    only_preview = '--preview' in sys.argv
    people = []
    bad = []
    for c in CULTURES:
        for female in (False, True):
            for v in range(8):
                for kw in ({}, {'child': True}) + (({'old': True},) if v >= 2 else ()):
                    people.append(Person(c, female, v, **kw))
            people.append(Person(c, female, 0, old=True))  # «old» (варіанти 0–1)
    for P in people:
        P.img = paint(P)
        ok, eye, brows, mouth = analyse(P.img)
        if not ok or eye != 3 or not brows or mouth != 6:
            bad.append((P.key, ok, eye, brows, mouth))
        if not only_preview:
            os.makedirs(OUT, exist_ok=True)
            P.img.save(os.path.join(OUT, P.key + '.png'))
    print('скінів:', len(people), '; лиця з відхиленнями:', len(bad))
    for b in bad[:20]:
        print('  ', b)
    tmp = os.environ.get('TMP', os.path.dirname(os.path.abspath(__file__)))
    pick_ = [P for P in people if P.culture in ('naddnipro', 'hutsul') and not P.child][:24]
    preview(pick_, os.path.join(tmp, 'skins_preview_a.png'), 'Наддніпрянщина й Гуцульщина')
    pick2 = [P for P in people if P.culture in ('polissia', 'tatar', 'nord', 'step') and (P.variant in (0, 3, 5)) and not P.old][:24]
    preview(pick2, os.path.join(tmp, 'skins_preview_b.png'), 'Полісся, Крим, Північ, Степ — дорослі й діти')
    olds = [P for P in people if P.old and P.culture in ('podillia', 'podunavya')][:12] + [P for P in people if P.child and P.culture == 'podillia'][:12]
    preview(olds, os.path.join(tmp, 'skins_preview_c.png'), 'Поділля й Подунав\'я — старі й діти')


if __name__ == '__main__':
    main()
