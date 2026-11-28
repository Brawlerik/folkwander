"""
Нові блоки й предмети селищ: покрівлі та стіни (очерет, ґонт, дерен, черепиця, саман, мазанка, розпис, піч),
паркани (жердяний, частокіл, кам'яний мур, ґражда), хатнє начиння, татарський і північний декор, сільський декор,
крила вітряка й журавель (рухомі), городні культури, музичні інструменти.

Пише: текстури (процедурні), blockstates, моделі, моделі предметів, loot tables, теги, рецепти, переклади
(+ language_map у .mcreator, якщо не передано --no-mcreator) і Java-реєстрацію decor/DecorBlocks.java.
Моделі задано коробками (пікселі, орієнтація «перед на північ»).
"""
import os
import sys
import json
import random
from collections import OrderedDict

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
WS = os.path.dirname(HERE)
RES = os.path.join(WS, 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'mythology_olenchik')
D = os.path.join(RES, 'data', 'mythology_olenchik')
MC = os.path.join(RES, 'data', 'minecraft', 'tags')
JAVA = os.path.join(WS, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'decor', 'DecorBlocks.java')
NS = 'mythology_olenchik'
TR = (0, 0, 0, 0)


def C(s, a=255):
    return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def jdump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (c[3],)


# ================================================================== текстури матеріалів
def new(c=TR):
    return Image.new('RGBA', (16, 16), c)


def noise(base, amp=0.1, seed=1):
    r = random.Random(seed)
    im = new()
    for x in range(16):
        for y in range(16):
            im.putpixel((x, y), shade(C(base), 1 + r.uniform(-amp, amp)))
    return im


def planks(base, seed=2, rows=4):
    r = random.Random(seed)
    im = noise(base, 0.06, seed)
    h = 16 // rows
    for row in range(rows):
        y = row * h
        for x in range(16):
            im.putpixel((x, y), shade(C(base), 0.62))
        cut = r.randrange(16)
        for yy in range(y, y + h):
            im.putpixel((cut, yy), shade(C(base), 0.7))
        for _ in range(3):
            im.putpixel((r.randrange(16), y + 1 + r.randrange(h - 1)), shade(C(base), 0.85))
    return im


def streaks(base, vertical=True, seed=3, amp=0.18):
    r = random.Random(seed)
    im = new()
    for a in range(16):
        k = 1 + r.uniform(-amp, amp)
        for b in range(16):
            kk = k * (1 + r.uniform(-0.05, 0.05))
            im.putpixel((a, b) if vertical else (b, a), shade(C(base), kk))
    return im


def thatch_tex(base, seed):
    im = streaks(base, True, seed, 0.22)
    for y in (5, 11):
        for x in range(16):
            im.putpixel((x, y), shade(C(base), 0.6))
    return im


def shingle():
    im = noise('#8a6440', 0.08, 11)
    for row in range(4):
        y = row * 4
        off = 2 if row % 2 else 0
        for x in range(16):
            im.putpixel((x, y + 3), shade(C('#8a6440'), 0.55))
        for x in range(off, 16, 4):
            for yy in range(y, y + 4):
                im.putpixel((x, yy), shade(C('#8a6440'), 0.68))
    return im


def tiles():
    base = C('#b4532e')
    im = new()
    for x in range(16):
        for y in range(16):
            ph = (x % 4)
            k = 1.08 - abs(ph - 1.5) * 0.12 - (0.25 if y % 4 == 3 else 0)
            im.putpixel((x, y), shade(base, k + random.Random(x * 31 + y).uniform(-0.04, 0.04)))
    return im


def turf_top():
    """Дерен на даху згори: густа нерівна трава пасмами (не рівний «блок трави»), мох, польові квіточки."""
    r = random.Random(12)
    greens = ['#3f6624', '#4f7a2b', '#5d8c34', '#6b9b3c', '#7aa847']
    im = new()
    for x in range(16):
        for y in range(16):
            im.putpixel((x, y), shade(C(greens[1]), 1 + r.uniform(-0.12, 0.06)))
    # темні купини моху
    for _ in range(4):
        cx, cy = r.randrange(16), r.randrange(16)
        for dx in range(-1, 2):
            for dy in range(-1, 2):
                if r.random() < 0.7:
                    im.putpixel(((cx + dx) % 16, (cy + dy) % 16), shade(C('#35561f'), 1 + r.uniform(-0.1, 0.1)))
    # пасма трави — скісні штрихи різної зелені
    for _ in range(46):
        x, y = r.randrange(16), r.randrange(16)
        c = C(r.choice(greens[2:]))
        ln = 2 + r.randrange(3)
        dx = r.choice((-1, 1))
        for k in range(ln):
            im.putpixel(((x + (k * dx) // 2) % 16, (y - k) % 16), shade(c, 1 + r.uniform(-0.08, 0.1)))
    # квіточки: жовті, білі, сині
    for col in ('#e8d44a', '#f0eee4', '#7f8fe0', '#e8d44a', '#f0eee4'):
        x, y = r.randrange(1, 15), r.randrange(1, 15)
        im.putpixel((x, y), C(col))
    return im


def turf_side():
    """Край дернового даху: трава звисає нерівними пасмами, під нею шар дерну з корінцями, ще нижче — береста й дошка."""
    r = random.Random(14)
    im = noise('#4f3824', 0.1, 13)
    greens = ['#3f6624', '#4f7a2b', '#5d8c34', '#6b9b3c']
    for x in range(16):
        hang = 2 + r.randrange(3) + (r.randrange(3) if r.random() < 0.35 else 0)
        for y in range(hang):
            im.putpixel((x, y), shade(C(greens[min(3, y // 2 + r.randrange(2))]), 1 + r.uniform(-0.12, 0.08)))
    # корінці в дерні
    for _ in range(7):
        x, y = r.randrange(16), 5 + r.randrange(5)
        for k in range(2 + r.randrange(2)):
            if 0 <= y + k < 11:
                im.putpixel(((x + k * r.choice((-1, 0, 1))) % 16, y + k), C('#2f2216'))
    # береста під дерном (від протікання): світла, з чорними рисками
    for y in (11, 12, 13):
        for x in range(16):
            im.putpixel((x, y), shade(C('#e4dfd0'), 1 + r.uniform(-0.06, 0.04)))
    for _ in range(6):
        x, y = r.randrange(15), 11 + r.randrange(3)
        im.putpixel((x, y), C('#2a2622'))
        im.putpixel((x + 1, y), C('#4a453d'))
    # дошка покрівлі
    for y in (14, 15):
        for x in range(16):
            im.putpixel((x, y), shade(C('#5a3d24'), (0.8 if y == 15 else 1.0) + r.uniform(-0.06, 0.06)))
    return im


def turf_under():
    """Дерновий дах зісподу (видно з хати): тесані дошки, між ними смужки берести."""
    im = planks('#5a3d24', 46, 4)
    r = random.Random(47)
    for row in range(4):
        y = row * 4
        for x in range(16):
            if r.random() < 0.5:
                im.putpixel((x, y), shade(C('#d8d2c2'), 1 + r.uniform(-0.08, 0.04)))
    return im


def saman():
    im = noise('#a88758', 0.1, 15)
    r = random.Random(16)
    for y in (0, 7, 8, 15):
        for x in range(16):
            im.putpixel((x, y), C('#7a6040'))
    for x in (4, 12):
        for y in range(1, 7):
            im.putpixel((x, y), C('#7a6040'))
    for x in (0, 8):
        for y in range(9, 15):
            im.putpixel((x, y), C('#7a6040'))
    for _ in range(14):
        x, y = r.randrange(15), r.randrange(16)
        im.putpixel((x, y), C('#d9c27a'))
        im.putpixel((x + 1, y), C('#c9b06a'))
    return im


def mazanka(base='#ece7da', seed=17):
    im = noise(base, 0.05, seed)
    r = random.Random(seed)
    for _ in range(6):
        x, y = r.randrange(14), r.randrange(16)
        for k in range(3):
            im.putpixel((x + k, y), shade(C(base), 0.9))
    return im


def flower(im, cx, cy, petal, core='#e3b62b'):
    for dx, dy in ((0, -1), (1, 0), (0, 1), (-1, 0)):
        x, y = cx + dx, cy + dy
        if 0 <= x < 16 and 0 <= y < 16:
            im.putpixel((x, y), C(petal))
    im.putpixel((cx, cy), C(core))


def painted():
    im = mazanka('#efe9dc', 18)
    for x in range(16):
        im.putpixel((x, 14), C('#3a6fb0'))
        im.putpixel((x, 15), C('#c23a2a'))
    for (cx, cy, p) in ((4, 5, '#c23a2a'), (11, 8, '#2e6fb8'), (6, 11, '#d26a1e')):
        flower(im, cx, cy, p)
    for y in range(6, 12):
        im.putpixel((8, y), C('#3f7a3a'))
    im.putpixel((9, 7), C('#3f7a3a'))
    im.putpixel((7, 10), C('#3f7a3a'))
    return im


def pich_tex():
    im = mazanka('#f1ece0', 19)
    for x in range(16):
        if x % 4 in (0, 1):
            im.putpixel((x, 0), C('#2e5fa8'))
        if x % 4 in (2, 3):
            im.putpixel((x, 1), C('#2e5fa8'))
    flower(im, 4, 9, '#c23a2a')
    flower(im, 11, 9, '#2e5fa8')
    return im


def chelo():
    im = pich_tex()
    d = ImageDraw.Draw(im)
    d.rectangle((4, 7, 11, 15), fill=C('#1c1410'))
    d.rectangle((5, 6, 10, 6), fill=C('#1c1410'))
    for x in range(5, 11):
        im.putpixel((x, 14), C('#ff9a2a') if x % 2 else C('#d2521a'))
        im.putpixel((x, 13), C('#7a2a10'))
    return im


def fieldstone():
    r = random.Random(20)
    im = new(C('#6e675e'))
    for (x, y, w, h) in ((0, 0, 7, 5), (8, 0, 8, 6), (0, 6, 5, 5), (6, 7, 6, 4), (13, 7, 3, 5), (0, 12, 8, 4), (9, 12, 7, 4)):
        c = shade(C(r.choice(['#9a948a', '#8a847a', '#a8a090', '#867c6c'])), 1)
        for xx in range(x, min(16, x + w)):
            for yy in range(y, min(16, y + h)):
                edge = xx in (x, x + w - 1) or yy in (y, y + h - 1)
                im.putpixel((xx, yy), shade(c, (0.85 if edge else 1) + r.uniform(-0.05, 0.05)))
    return im


def palisade():
    im = new(C('#3a2c1e'))
    r = random.Random(21)
    for x0 in range(0, 16, 4):
        for x in range(x0, x0 + 3):
            for y in range(16):
                k = 1.05 if x == x0 + 1 else 0.88
                im.putpixel((x, y), shade(C('#8a6a48'), k + r.uniform(-0.06, 0.06)))
    return im


def pole():
    im = streaks('#9a8a74', False, 22, 0.1)
    for x in range(16):
        im.putpixel((x, 0), C('#6a5a44'))
        im.putpixel((x, 15), C('#6a5a44'))
    return im


def kilim(c1, c2, c3, seed):
    im = new(C(c1))
    for x in range(16):
        for y in range(16):
            dx, dy = abs(x - 7.5), abs(y - 7.5)
            if dx + dy < 4:
                im.putpixel((x, y), C(c3))
            elif 5 < dx + dy < 7:
                im.putpixel((x, y), C(c2))
            if x in (0, 15) or y in (0, 15):
                im.putpixel((x, y), C(c2))
            if (x in (1, 14) or y in (1, 14)) and (x + y) % 2 == 0:
                im.putpixel((x, y), C(c3))
    return im


def skrynia_tex():
    im = noise('#2f5a3a', 0.06, 23)
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 15, 1), fill=C('#5a3a20'))
    d.rectangle((0, 14, 15, 15), fill=C('#5a3a20'))
    flower(im, 4, 7, '#c23a2a')
    flower(im, 11, 7, '#e3b62b', '#c23a2a')
    for x in range(2, 14, 2):
        im.putpixel((x, 11), C('#e8d8a0'))
    im.putpixel((7, 4), C('#d0b050'))
    im.putpixel((8, 4), C('#d0b050'))
    return im


def icon_tex():
    im = new(C('#c9a43a'))
    d = ImageDraw.Draw(im)
    d.rectangle((1, 1, 14, 14), fill=C('#7a1e1e'))
    d.ellipse((4, 2, 11, 9), fill=C('#e8c24a'))
    d.ellipse((5, 3, 10, 8), fill=C('#d8a878'))
    d.rectangle((4, 9, 11, 14), fill=C('#2a3a7a'))
    d.rectangle((6, 9, 9, 14), fill=C('#8a2222'))
    return im


def sieve():
    im = new(TR)
    d = ImageDraw.Draw(im)
    d.ellipse((0, 0, 15, 15), fill=C('#b08a5a'))
    d.ellipse((2, 2, 13, 13), fill=C('#d8c8a0'))
    for x in range(3, 13, 2):
        for y in range(3, 13):
            im.putpixel((x, y), C('#a89068'))
    return im


def net():
    im = new(TR)
    for i in range(16):
        for j in range(0, 16, 4):
            im.putpixel((i, (j + i) % 16), C('#8a7a5a'))
            im.putpixel((i, (j - i) % 16), C('#8a7a5a'))
    return im


def fish_tex():
    im = new(TR)
    d = ImageDraw.Draw(im)
    for cx in (3, 8, 13):
        d.ellipse((cx - 2, 3, cx + 1, 12), fill=C('#a88a5a'))
        d.polygon([(cx - 2, 15), (cx, 12), (cx + 2, 15)], fill=C('#8a6a40'))
        im.putpixel((cx - 1, 4), C('#202020'))
        d.line((cx - 1, 0, cx - 1, 3), fill=C('#cfc4a0'))
    return im


def shield_tex():
    im = new(C('#5a4028'))
    d = ImageDraw.Draw(im)
    d.ellipse((0, 0, 15, 15), fill=C('#8a6a44'))
    d.pieslice((1, 1, 14, 14), 0, 90, fill=C('#a8302a'))
    d.pieslice((1, 1, 14, 14), 180, 270, fill=C('#a8302a'))
    d.pieslice((1, 1, 14, 14), 90, 180, fill=C('#e8e0c8'))
    d.pieslice((1, 1, 14, 14), 270, 360, fill=C('#e8e0c8'))
    d.ellipse((6, 6, 9, 9), fill=C('#7a7a80'))
    return im


def sail():
    im = noise('#ddd3b8', 0.05, 24)
    for x in range(0, 16, 4):
        for y in range(16):
            im.putpixel((x, y), C('#6a5034'))
    for y in range(0, 16, 4):
        for x in range(16):
            im.putpixel((x, y), C('#6a5034'))
    return im


def twigs():
    im = streaks('#6b5234', False, 25, 0.25)
    r = random.Random(26)
    for _ in range(20):
        im.putpixel((r.randrange(16), r.randrange(16)), C('#9a7a4e'))
    return im


def coal():
    r = random.Random(27)
    im = new()
    for x in range(16):
        for y in range(16):
            im.putpixel((x, y), C(r.choice(['#2a1a14', '#ff8a2a', '#c8401a', '#1a1210', '#ffb84a'])))
    return im


def water():
    return noise('#3a6ab0', 0.08, 28)


def signboard():
    """Дошка дороговказу: вибілена, з волокнами й темною облямівкою, щоб темні літери добре читалися."""
    r = random.Random(52)
    im = new()
    for x in range(16):
        for y in range(16):
            im.putpixel((x, y), shade(C('#e6dcc4'), 1 + r.uniform(-0.05, 0.04)))
    for y in (4, 9, 12):
        for x in range(16):
            if r.random() < 0.6:
                im.putpixel((x, y), shade(C('#cbbd9e'), 1 + r.uniform(-0.05, 0.05)))
    for x in range(16):
        for y in (0, 1, 14, 15):
            im.putpixel((x, y), shade(C('#5a3d24'), (0.85 if y in (0, 15) else 1.0) + r.uniform(-0.08, 0.08)))
    for _ in range(6):
        x, y = r.randrange(1, 15), r.randrange(2, 14)
        im.putpixel((x, y), C('#9a7a56'))
    return im


MATS = {
    'wood': planks('#a07a4c', 2), 'dwood': planks('#5e3d22', 3), 'bark': streaks('#4e3a28', True, 4, 0.2),
    'straw': thatch_tex('#d2b25a', 5), 'reed': thatch_tex('#a89a62', 6), 'white': mazanka(), 'blue': mazanka('#9cc2dc', 29),
    'clay': noise('#b0603a', 0.08, 7), 'clayd': noise('#6e3a20', 0.08, 8), 'glaze': noise('#3f7a4a', 0.08, 9),
    'copper': noise('#c27a46', 0.14, 10), 'iron': noise('#5c5c62', 0.08, 30), 'stone': noise('#8e8a82', 0.12, 31),
    'fstone': fieldstone(), 'cloth': noise('#efe8da', 0.03, 32), 'red': noise('#a82a2a', 0.06, 33), 'green': noise('#2e6a3a', 0.06, 34),
    'kilim': kilim('#8e1e1e', '#e3b62b', '#1f3f7a', 35), 'kilim2': kilim('#1f3f7a', '#e8dcc0', '#a82a2a', 36),
    'black': noise('#221c1c', 0.05, 37), 'gold': noise('#c9a43a', 0.1, 38), 'icon': icon_tex(), 'net': net(), 'fish': fish_tex(),
    'horn': streaks('#d8c9a4', False, 39, 0.1), 'shield': shield_tex(), 'hay': thatch_tex('#c9a640', 40), 'sail': sail(),
    'twigs': twigs(), 'coal': coal(), 'water': water(), 'shingle': shingle(), 'tile': tiles(), 'turf_top': turf_top(),
    'turf_side': turf_side(), 'turf_under': turf_under(), 'saman': saman(), 'painted': painted(), 'pich': pich_tex(), 'chelo': chelo(), 'palisade': palisade(),
    'pole': pole(), 'skrynia': skrynia_tex(), 'sieve': sieve(), 'leaves': noise('#3e6a2a', 0.2, 41), 'rope': noise('#a08860', 0.1, 42),
    'feather': noise('#f2f2ee', 0.03, 43), 'beak': noise('#d8501a', 0.05, 44), 'dirt': noise('#6b4a2e', 0.12, 45), 'signboard': signboard(),
}


def tex(name):
    name = name.rstrip('!')
    if name.startswith('@'):
        return NS + ':' + name[1:]
    return f'{NS}:block/decor/{name}'


# ================================================================== культури (стадії) і предмети
def crop_stage(kind, stage):
    im = new()
    d = ImageDraw.Draw(im)
    g = C('#4e8a2e')
    hgt = [5, 9, 12, 15][stage]
    for x in (3, 8, 12):
        d.line((x, 15, x, 15 - hgt), fill=g)
        for y in range(15 - hgt + 2, 15, 3):
            im.putpixel((x - 1 if y % 2 else x + 1, y), C('#6aa83e'))
    if stage == 3:
        top = 15 - hgt
        if kind == 'corn':
            for x in (3, 12):
                d.rectangle((x - 1, top + 4, x + 1, top + 8), fill=C('#e8c43a'))
                im.putpixel((x, top + 3), C('#c8a86a'))
        elif kind == 'sunflower':
            for x in (3, 12):
                d.ellipse((x - 2, top, x + 2, top + 4), fill=C('#f2c418'))
                im.putpixel((x, top + 2), C('#5a3a1a'))
        elif kind == 'poppy':
            for x in (3, 8, 12):
                d.ellipse((x - 1, top, x + 1, top + 2), fill=C('#d8201a'))
        elif kind == 'tobacco':
            for x in (3, 8, 12):
                d.rectangle((x - 2, top + 3, x + 2, top + 6), fill=C('#3e7a26'))
                im.putpixel((x, top), C('#e8a8c0'))
        elif kind == 'grape':
            for x in (3, 12):
                for (dx, dy) in ((0, 0), (1, 0), (0, 1), (1, 1), (0, 2)):
                    im.putpixel((x - 1 + dx, top + 5 + dy), C('#5a2a6e'))
        elif kind == 'hops':
            for x in (3, 8, 12):
                for y in (top + 3, top + 7):
                    im.putpixel((x - 1, y), C('#b8d870'))
                    im.putpixel((x - 1, y + 1), C('#a0c860'))
    return im


def item_tex(kind):
    im = new()
    d = ImageDraw.Draw(im)
    if kind == 'corn':
        d.ellipse((5, 2, 10, 13), fill=C('#e8c43a'))
        for y in range(3, 13, 2):
            d.line((6, y, 9, y), fill=C('#c8a020'))
        d.polygon([(4, 14), (6, 6), (7, 14)], fill=C('#7aa83e'))
    elif kind == 'sunflower':
        for (x, y) in ((4, 5), (7, 4), (10, 6), (5, 9), (9, 10), (7, 12)):
            d.ellipse((x, y, x + 2, y + 3), fill=C('#2a2420'))
            im.putpixel((x + 1, y + 1), C('#d8d0c0'))
    elif kind == 'poppy':
        d.ellipse((4, 6, 11, 13), fill=C('#9aa078'))
        d.rectangle((6, 4, 9, 6), fill=C('#7a8058'))
        for (x, y) in ((5, 14), (8, 14), (11, 13)):
            im.putpixel((x, y), C('#3a3a4a'))
    elif kind == 'tobacco':
        d.ellipse((3, 2, 12, 14), fill=C('#8a6a2a'))
        d.line((7, 2, 8, 14), fill=C('#5a4018'))
    elif kind == 'grape':
        for (x, y) in ((5, 4), (8, 4), (11, 4), (6, 7), (9, 7), (7, 10), (10, 10), (8, 13)):
            d.ellipse((x - 2, y - 2, x + 1, y + 1), fill=C('#5a2a6e'))
            im.putpixel((x - 1, y - 1), C('#9a6ab0'))
        d.line((8, 0, 8, 2), fill=C('#5a4018'))
    elif kind == 'hops':
        for (x, y) in ((4, 4), (9, 6), (6, 10)):
            d.ellipse((x, y, x + 4, y + 5), fill=C('#a8c860'))
            d.line((x + 1, y + 2, x + 3, y + 2), fill=C('#7a9a40'))
    elif kind == 'kobza':
        d.ellipse((3, 7, 12, 15), fill=C('#a8763c'))
        d.ellipse((6, 10, 8, 12), fill=C('#2a1a10'))
        d.rectangle((7, 0, 8, 8), fill=C('#5e3d22'))
        for x in (6, 9):
            d.line((x, 2, x, 13), fill=C('#e8e0c8'))
    elif kind == 'trembita':
        d.line((2, 13, 13, 2), fill=C('#a8763c'), width=2)
        d.ellipse((11, 0, 15, 4), fill=C('#5e3d22'))
        d.line((3, 11, 4, 12), fill=C('#e8e0c8'))
        d.line((7, 7, 8, 8), fill=C('#e8e0c8'))
    elif kind == 'skrypka':
        d.ellipse((4, 6, 10, 10), fill=C('#9a4a1e'))
        d.ellipse((4, 10, 11, 15), fill=C('#9a4a1e'))
        d.rectangle((7, 0, 7, 7), fill=C('#2a1a10'))
        d.line((12, 2, 3, 14), fill=C('#d8c8a0'))
    elif kind == 'lira':
        d.rectangle((3, 4, 12, 13), fill=C('#8a5a2a'))
        d.ellipse((4, 6, 9, 11), fill=C('#c8a060'))
        d.rectangle((12, 7, 15, 8), fill=C('#5e3d22'))
        d.rectangle((0, 7, 3, 8), fill=C('#5e3d22'))
    return im


# ================================================================== специфікація блоків
# kind: cube | stairs | slab | wall | fence | gate | decor | wall_decor | crop | skrynia | rotor | hive
# props: wood straw stone clay dirt cloth metal mud
B = []


# Прибрані за ТЗ 2026-11-27 (розділ VI): у грі їх замінено (decor/Retired.java перекидає старі збереження).
RETIRED = {'hrazhda_gate', 'ikona', 'hlechyk', 'makitra', 'horshchyky', 'sito', 'vyalena_ryba'}


def blk(id, en, uk, kind, props='wood', tool='axe', **kw):
    if id in RETIRED:
        return
    B.append(dict(id=id, en=en, uk=uk, kind=kind, props=props, tool=tool, **kw))


def roof(id, en, uk, mat, props, tool, top=None, recipe=None, n=0):
    blk(id, en, uk, 'cube', props, tool, mat=mat, top=top, recipe=recipe, tab='build')
    blk(id + '_stairs', en + ' Stairs', uk + ' (сходинки)', 'stairs', props, tool, base=id, mat=mat, top=top, tab='build',
        recipe=('shaped', ['X  ', 'XX ', 'XXX'], {'X': NS + ':' + id}, 4))
    blk(id + '_slab', en + ' Slab', uk + ' (плита)', 'slab', props, tool, base=id, mat=mat, top=top, tab='build',
        recipe=('shaped', ['XXX'], {'X': NS + ':' + id}, 6))


roof('reed_thatch', 'Reed Thatch', 'Очеретяна стріха', 'reed', 'straw', 'hoe', recipe=('shaped', ['XX', 'XX'], {'X': 'minecraft:sugar_cane'}, 2))
roof('shingles', 'Wooden Shingles', 'Ґонт', 'shingle', 'wood', 'axe', recipe=('shaped', ['XX', 'XX'], {'X': 'minecraft:spruce_slab'}, 4))
roof('turf_roof', 'Turf Roof', 'Дерновий дах', 'turf_side', 'dirt', 'shovel', top='turf_top',
     recipe=('shapeless', ['minecraft:grass_block', 'minecraft:dirt'], 2))
roof('clay_tiles', 'Clay Roof Tiles', 'Черепиця', 'tile', 'clay', 'pickaxe', recipe=('shaped', ['XX', 'XX'], {'X': 'minecraft:brick'}, 2))
blk('saman', 'Saman Brick', 'Саман', 'cube', 'mud', 'shovel', mat='saman', tab='build',
    recipe=('shapeless', ['minecraft:clay_ball', 'minecraft:clay_ball', 'minecraft:wheat', 'minecraft:dirt'], 2))
blk('mazanka', 'Clay-Daubed Wall', 'Мазанка', 'cube', 'mud', 'shovel', mat='white', tab='build',
    recipe=('shapeless', [NS + ':saman', 'minecraft:bone_meal'], 1))
blk('mazanka_blue', 'Blue Daubed Wall', 'Блакитна мазанка', 'cube', 'mud', 'shovel', mat='blue', tab='build',
    recipe=('shapeless', [NS + ':mazanka', 'minecraft:light_blue_dye'], 1))
blk('painted_wall', 'Painted Wall', 'Розписна стіна', 'cube', 'mud', 'shovel', mat='painted', tab='build',
    recipe=('shapeless', [NS + ':mazanka', 'minecraft:red_dye', 'minecraft:blue_dye'], 1))
blk('pich', 'Stove Brick', 'Піч', 'cube', 'mud', 'pickaxe', mat='pich', tab='build',
    recipe=('shapeless', [NS + ':mazanka', 'minecraft:bricks'], 2))
blk('pich_chelo', 'Stove Mouth', 'Чело печі', 'decor', 'mud', 'pickaxe', light=9, flags='SMOKE', tab='deco',
    boxes=[(0, 0, 0, 16, 16, 16, 'n=chelo,*=pich')], recipe=('shapeless', [NS + ':pich', 'minecraft:furnace'], 1), cube_like=True)
blk('fieldstone', 'Fieldstone', 'Плитняк', 'cube', 'stone', 'pickaxe', mat='fstone', tab='build',
    recipe=('shapeless', ['minecraft:cobblestone', 'minecraft:gravel'], 2))
blk('fieldstone_wall', 'Fieldstone Wall', 'Кам\'яний мур', 'wall', 'stone', 'pickaxe', mat='fstone', tab='build',
    recipe=('shaped', ['XXX', 'XXX'], {'X': NS + ':fieldstone'}, 6))
blk('palisade', 'Palisade', 'Частокіл', 'wall', 'wood', 'axe', mat='palisade', tab='build',
    recipe=('shaped', ['XXX', 'XXX'], {'X': 'minecraft:stick'}, 3))
blk('pole_fence', 'Pole Fence', 'Жердяний паркан', 'fence', 'wood', 'axe', mat='pole', tab='build',
    recipe=('shaped', ['XSX', 'XSX'], {'X': 'minecraft:stick', 'S': 'minecraft:birch_log'}, 4))
blk('pole_gate', 'Pole Gate', 'Жердяна брама', 'gate', 'wood', 'axe', mat='pole', tab='build',
    recipe=('shaped', ['SXS', 'SXS'], {'X': 'minecraft:stick', 'S': 'minecraft:birch_log'}, 1))
blk('hrazhda_gate', 'Hutsul Gate', 'Ворота ґражди', 'gate', 'wood', 'axe', mat='dwood', tab='build',
    recipe=('shaped', ['SXS', 'SXS'], {'X': 'minecraft:dark_oak_planks', 'S': 'minecraft:stick'}, 1))
blk('perelaz', 'Stile', 'Перелаз', 'decor', boxes=[(0, 0, 6, 2, 16, 10, 'bark'), (14, 0, 6, 16, 16, 10, 'bark'), (2, 6, 4, 14, 8, 12, 'wood'),
                                                   (2, 1, 7, 14, 3, 9, 'wood'), (2, 12, 7, 14, 14, 9, 'wood')], tab='deco',
    recipe=('shaped', ['S S', 'SPS', 'S S'], {'S': 'minecraft:stick', 'P': 'minecraft:oak_slab'}, 2))

# ----- хатнє начиння
blk('lava', 'Bench', 'Лава', 'decor', flags='SEAT', seat=0.45, tab='deco',
    boxes=[(0, 7, 4, 16, 9, 12, 'wood'), (1, 0, 5, 3, 7, 11, 'dwood'), (13, 0, 5, 15, 7, 11, 'dwood')],
    recipe=('shaped', ['PPP', 'S S'], {'P': 'minecraft:oak_slab', 'S': 'minecraft:stick'}, 2))
blk('stil', 'Table', 'Стіл', 'decor', tab='deco',
    boxes=[(0, 13, 0, 16, 15, 16, 'wood'), (0.5, 15, 0.5, 15.5, 15.3, 15.5, 'cloth'), (1, 0, 1, 3, 13, 3, 'dwood'), (13, 0, 1, 15, 13, 3, 'dwood'),
           (1, 0, 13, 3, 13, 15, 'dwood'), (13, 0, 13, 15, 13, 15, 'dwood')],
    recipe=('shaped', ['PPP', 'S S', 'S S'], {'P': 'minecraft:oak_planks', 'S': 'minecraft:stick'}, 1))
blk('mysnyk', 'Dish Shelf', 'Мисник', 'wall_decor', ws=(0, 2, 16, 16), tab='deco',
    boxes=[(0, 2, 15, 16, 16, 16, 'wood'), (0, 7, 11, 16, 8, 15, 'dwood'), (0, 13, 11, 16, 14, 15, 'dwood'), (2, 8, 13, 6, 12, 14, 'clay'),
           (7, 8, 13, 11, 12, 14, 'glaze'), (12, 8, 12, 15, 11, 14, 'clay'), (3, 2, 12, 6, 7, 15, 'clayd'), (9, 2, 13, 13, 5, 15, 'clay')],
    recipe=('shaped', ['SSS', 'PCP', 'SSS'], {'S': 'minecraft:oak_slab', 'P': 'minecraft:stick', 'C': 'minecraft:flower_pot'}, 1))
blk('ikona', 'Icon', 'Ікона', 'wall_decor', ws=(3, 3, 13, 15), tab='deco',
    boxes=[(4, 4, 15, 12, 14, 16, 'icon'), (3, 12, 14.5, 13, 13, 15.5, 'red'), (3, 6, 14.5, 4, 12, 15.5, 'cloth'), (12, 6, 14.5, 13, 12, 15.5, 'cloth')],
    recipe=('shaped', ['GGG', 'GPG', 'GGG'], {'G': 'minecraft:gold_nugget', 'P': 'minecraft:painting'}, 1))
blk('skrynia', 'Dowry Chest', 'Скриня', 'skrynia', tab='deco',
    boxes=[(1, 0, 3, 15, 9, 13, 'n=skrynia,*=dwood'), (0.5, 9, 2.5, 15.5, 11, 13.5, 'dwood'), (7, 6, 2.5, 9, 9, 3, 'gold'),
           (3, 0, 2.8, 4, 9, 13.2, 'iron'), (12, 0, 2.8, 13, 9, 13.2, 'iron')],
    recipe=('shaped', ['PPP', 'PCP', 'PPP'], {'P': 'minecraft:spruce_planks', 'C': 'minecraft:green_dye'}, 1))
blk('hlechyk', 'Clay Jug', 'Глечик', 'decor', 'clay', 'pickaxe', tab='deco',
    boxes=[(5, 0, 5, 11, 7, 11, 'clay'), (6, 7, 6, 10, 10, 10, 'clay'), (5.5, 10, 5.5, 10.5, 11, 10.5, 'clayd'), (11, 3, 7.5, 12, 8, 8.5, 'clay')],
    recipe=('shaped', ['C C', ' C '], {'C': 'minecraft:brick'}, 1))
blk('makitra', 'Makitra Bowl', 'Макітра', 'decor', 'clay', 'pickaxe', tab='deco',
    boxes=[(4, 0, 4, 12, 4, 12, 'clay'), (3, 4, 3, 13, 7, 13, 'glaze'), (5, 6.5, 5, 11, 6.8, 11, 'clayd')],
    recipe=('shaped', ['C C', 'CCC'], {'C': 'minecraft:brick'}, 1))
blk('horshchyky', 'Clay Pots', 'Горщики', 'decor', 'clay', 'pickaxe', tab='deco',
    boxes=[(1, 0, 2, 7, 6, 8, 'clay'), (1.5, 6, 2.5, 6.5, 7, 7.5, 'clayd'), (9, 0, 3, 15, 5, 9, 'clayd'), (5, 0, 9, 11, 8, 15, 'glaze'),
           (6, 8, 10, 10, 9, 14, 'clay')],
    recipe=('shapeless', ['minecraft:flower_pot', 'minecraft:flower_pot', 'minecraft:flower_pot'], 1))
blk('sito', 'Sieve', 'Сито', 'wall_decor', ws=(1, 1, 15, 15), tab='deco', boxes=[(1, 1, 15, 15, 15, 16, 'sieve')],
    recipe=('shaped', ['SSS', 'STS', 'SSS'], {'S': 'minecraft:stick', 'T': 'minecraft:string'}, 1))
blk('balia', 'Wash Tub', 'Балія', 'decor', tab='deco',
    boxes=[(1, 0, 1, 15, 1, 15, 'wood'), (1, 1, 1, 15, 8, 2, 'wood'), (1, 1, 14, 15, 8, 15, 'wood'), (1, 1, 2, 2, 8, 14, 'wood'),
           (14, 1, 2, 15, 8, 14, 'wood'), (2, 6, 2, 14, 6.5, 14, 'water'), (0.5, 3, 0.5, 15.5, 4, 15.5, 'iron')],
    recipe=('shaped', ['P P', 'PIP'], {'P': 'minecraft:oak_planks', 'I': 'minecraft:iron_nugget'}, 1))
blk('stupa_dereviana', 'Wooden Mortar', "Дерев'яна ступа", 'decor', tab='deco', shape=[(4, 0, 4, 12, 12, 12)],
    boxes=[(4, 0, 4, 12, 11, 12, 'bark'), (5, 11, 5, 11, 12, 11, 'dwood'), (7, 10, 7, 9, 22, 9, 'wood')],
    recipe=('shaped', ['S', 'L'], {'S': 'minecraft:stick', 'L': 'minecraft:oak_log'}, 1))
blk('koromyslo', 'Yoke', 'Коромисло', 'wall_decor', ws=(0, 2, 16, 13), tab='deco',
    boxes=[(0, 11, 14, 16, 12.5, 15.5, 'wood'), (1, 3, 13, 5, 8, 15.5, 'wood'), (11, 3, 13, 15, 8, 15.5, 'wood'), (2.5, 8, 14, 3.5, 11, 15, 'rope'),
           (12.5, 8, 14, 13.5, 11, 15, 'rope')],
    recipe=('shaped', ['SSS', 'B B'], {'S': 'minecraft:stick', 'B': 'minecraft:bucket'}, 1))
blk('pryadka', 'Spinning Wheel', 'Прядка', 'decor', tab='deco', shape=[(2, 0, 4, 14, 14, 12)],
    boxes=[(2, 2, 5, 14, 4, 11, 'wood'), (3, 0, 5, 4, 2, 6, 'dwood'), (12, 0, 5, 13, 2, 6, 'dwood'), (7, 0, 10, 8, 2, 11, 'dwood'),
           (4, 4, 7.5, 10, 5, 8.5, 'dwood'), (4, 12, 7.5, 10, 13, 8.5, 'dwood'), (3, 5, 7.5, 4, 12, 8.5, 'dwood'), (10, 5, 7.5, 11, 12, 8.5, 'dwood'),
           (6.5, 4, 7.6, 7.5, 13, 8.4, 'wood'), (12, 4, 7, 13, 16, 9, 'wood'), (11.5, 12, 6.5, 13.5, 15, 9.5, 'cloth')],
    recipe=('shaped', ['ST ', 'PSP'], {'S': 'minecraft:stick', 'T': 'minecraft:string', 'P': 'minecraft:oak_slab'}, 1))
blk('krosna', 'Loom Frame', 'Кросна', 'decor', tab='deco',
    boxes=[(0, 0, 1, 2, 16, 3, 'dwood'), (14, 0, 1, 16, 16, 3, 'dwood'), (0, 0, 13, 2, 12, 15, 'dwood'), (14, 0, 13, 16, 12, 15, 'dwood'),
           (2, 14, 1, 14, 16, 3, 'wood'), (2, 3, 1, 14, 5, 3, 'wood'), (2, 10, 13, 14, 12, 15, 'wood'), (0, 6, 3, 2, 8, 13, 'wood'),
           (14, 6, 3, 16, 8, 13, 'wood'), (2, 5, 1.8, 14, 14, 2.2, 'kilim2'), (2, 8, 2, 14, 8.5, 14, 'cloth'), (3, 7, 8, 13, 9, 10, 'wood')],
    recipe=('shaped', ['SSS', 'TTT', 'PPP'], {'S': 'minecraft:stick', 'T': 'minecraft:string', 'P': 'minecraft:oak_planks'}, 1))
blk('kolyska', 'Cradle', 'Колиска', 'decor', tab='deco',
    boxes=[(2, 2, 3, 14, 3, 13, 'wood'), (2, 3, 3, 14, 8, 4, 'wood'), (2, 3, 12, 14, 8, 13, 'wood'), (2, 3, 4, 3, 8, 12, 'wood'),
           (13, 3, 4, 14, 8, 12, 'wood'), (3, 6, 4, 13, 6.5, 12, 'cloth'), (3, 6.5, 9, 13, 7.5, 12, 'red'), (2, 0, 4, 14, 2, 5, 'dwood'),
           (2, 0, 11, 14, 2, 12, 'dwood')],
    recipe=('shaped', ['P P', 'PWP', 'S S'], {'P': 'minecraft:oak_planks', 'W': 'minecraft:white_wool', 'S': 'minecraft:stick'}, 1))
blk('vulyk', 'Log Hive', 'Вулик-дуплянка', 'hive', tab='deco', shape=[(3, 0, 3, 13, 16, 13)],
    boxes=[(3, 0, 3, 13, 14, 13, 'bark'), (2, 14, 2, 14, 16, 14, 'straw'), (4, 16, 4, 12, 17, 12, 'straw'), (7, 4, 2.5, 9, 6, 3, 'black'),
           (6, 3, 2, 10, 3.5, 3, 'wood')],
    recipe=('shaped', ['W', 'L', 'H'], {'W': 'minecraft:wheat', 'L': 'minecraft:oak_log', 'H': 'minecraft:honeycomb'}, 1))
blk('windmill_sails', 'Windmill Sails', 'Крила вітряка', 'rotor', rk=0, tab='deco', shape=[(5, 5, 4, 11, 11, 16)],
    boxes=[(6, 6, 6, 10, 10, 16, 'dwood'), (7, 7, 3, 9, 9, 6, 'dwood')],
    rotor=[(7, -16, 4, 9, 32, 5.5, 'dwood'), (-16, 7, 4, 32, 9, 5.5, 'dwood'), (6.5, 6.5, 3.5, 9.5, 9.5, 6, 'iron'),
           (9, 11, 4.5, 14, 32, 5, 'sail'), (11, 2, 4.5, 32, 7, 5, 'sail'), (2, -16, 4.5, 7, 5, 5, 'sail'), (-16, 9, 4.5, 5, 14, 5, 'sail')],
    recipe=('shaped', ['SWS', 'WPW', 'SWS'], {'S': 'minecraft:stick', 'W': 'minecraft:white_wool', 'P': 'minecraft:dark_oak_planks'}, 1))
blk('zhuravel', 'Well Sweep', 'Журавель', 'rotor', rk=1, tab='deco', shape=[(6, 0, 6, 10, 16, 10)],
    boxes=[(6, 0, 6, 10, 22, 10, 'bark'), (5, 22, 6, 7, 26, 10, 'bark'), (9, 22, 6, 11, 26, 10, 'bark'), (5, 23, 7.5, 11, 24, 8.5, 'iron')],
    rotor=[(7, 23, -16, 9, 25, 32, 'bark'), (6, 20, 25, 10, 23, 31, 'fstone'), (7.5, -8, -14, 8.5, 23, -13, 'pole'), (6, -11, -16, 10, -8, -11, 'wood'),
           (7.5, 25, -14, 8.5, 26, -13, 'iron')],
    recipe=('shaped', ['LLL', ' S ', ' L '], {'L': 'minecraft:oak_log', 'S': 'minecraft:stick'}, 1))

# ----- татарське
blk('kylym', 'Kilim Rug', 'Килим', 'decor', 'cloth', 'hoe', tab='deco', boxes=[(0, 0, 0, 16, 1, 16, 'kilim')],
    recipe=('shaped', ['RYB'], {'R': 'minecraft:red_carpet', 'Y': 'minecraft:yellow_carpet', 'B': 'minecraft:blue_carpet'}, 3))
blk('kylym_blue', 'Blue Kilim Rug', 'Синій килим', 'decor', 'cloth', 'hoe', tab='deco', boxes=[(0, 0, 0, 16, 1, 16, 'kilim2')],
    recipe=('shaped', ['BWR'], {'R': 'minecraft:red_carpet', 'W': 'minecraft:white_carpet', 'B': 'minecraft:blue_carpet'}, 3))
blk('mangal', 'Mangal Brazier', 'Мангал', 'decor', 'metal', 'pickaxe', light=11, flags='SMOKE|FLAME', tab='deco', shape=[(2, 0, 4, 14, 10, 12)],
    boxes=[(2, 6, 4, 14, 10, 12, 'iron'), (3, 9, 5, 13, 10.5, 11, 'coal'), (2, 0, 4, 3, 6, 5, 'iron'), (13, 0, 4, 14, 6, 5, 'iron'),
           (2, 0, 11, 3, 6, 12, 'iron'), (13, 0, 11, 14, 6, 12, 'iron'), (1, 11, 6, 15, 11.5, 6.5, 'iron'), (1, 11, 9.5, 15, 11.5, 10, 'iron')],
    recipe=('shaped', ['I I', 'ICI', 'I I'], {'I': 'minecraft:iron_ingot', 'C': 'minecraft:charcoal'}, 1))
blk('midnyi_posud', 'Copper Dishes', 'Мідний посуд', 'decor', 'metal', 'pickaxe', tab='deco',
    boxes=[(2, 0, 2, 14, 1, 14, 'copper'), (6, 1, 6, 10, 7, 10, 'copper'), (7, 7, 7, 9, 10, 9, 'copper'), (10, 4, 7.5, 13, 5, 8.5, 'copper'),
           (3, 1, 3, 6, 3, 6, 'copper'), (10, 1, 10, 13, 3, 13, 'copper')],
    recipe=('shaped', ['C C', ' C '], {'C': 'minecraft:copper_ingot'}, 1))
blk('sofra', 'Low Table', 'Софра', 'decor', tab='deco',
    boxes=[(0, 4, 0, 16, 6, 16, 'dwood'), (1, 6, 1, 15, 6.2, 15, 'copper'), (3, 0, 3, 5, 4, 5, 'dwood'), (11, 0, 3, 13, 4, 5, 'dwood'),
           (3, 0, 11, 5, 4, 13, 'dwood'), (11, 0, 11, 13, 4, 13, 'dwood')],
    recipe=('shaped', ['PPP', 'S S'], {'P': 'minecraft:dark_oak_slab', 'S': 'minecraft:stick'}, 1))
blk('minbar', 'Minbar', 'Мінбар', 'decor', tab='deco', flags='SEAT', seat=0.8,
    boxes=[(2, 0, 0, 14, 4, 16, 'dwood'), (2, 4, 4, 14, 8, 16, 'dwood'), (2, 8, 8, 14, 12, 16, 'dwood'), (2, 12, 9, 14, 12.5, 16, 'green'),
           (1, 0, 0, 2, 16, 16, 'dwood'), (14, 0, 0, 15, 16, 16, 'dwood'), (1, 16, 8, 15, 17, 16, 'green')],
    recipe=('shaped', ['  P', ' PP', 'PPP'], {'P': 'minecraft:dark_oak_planks'}, 1))
# ----- північне
blk('rih', 'Drinking Horns', 'Роги', 'wall_decor', ws=(2, 6, 14, 14), tab='deco',
    boxes=[(2, 10, 15, 14, 11, 16, 'dwood'), (3, 7, 12, 6, 9, 15, 'horn'), (4, 9, 13, 6, 12, 15, 'horn'), (10, 7, 12, 13, 9, 15, 'horn'),
           (10, 9, 13, 12, 12, 15, 'horn')],
    recipe=('shaped', ['B B', ' S '], {'B': 'minecraft:bone', 'S': 'minecraft:stick'}, 1))
blk('shchyt', 'Round Shield', 'Щит', 'wall_decor', ws=(1, 1, 15, 15), tab='deco',
    boxes=[(1, 1, 15, 15, 15, 16, 'shield'), (7, 7, 14, 9, 9, 15, 'iron')],
    recipe=('shaped', ['PRP', 'PIP', 'PRP'], {'P': 'minecraft:spruce_planks', 'R': 'minecraft:red_dye', 'I': 'minecraft:iron_ingot'}, 1))
blk('sani', 'Sled', 'Сани', 'decor', tab='deco',
    boxes=[(2, 0, 0, 3, 2, 16, 'dwood'), (13, 0, 0, 14, 2, 16, 'dwood'), (2, 2, -1, 3, 5, 1, 'dwood'), (13, 2, -1, 14, 5, 1, 'dwood'),
           (1, 3, 1, 15, 5, 15, 'wood'), (3, 2, 3, 4, 3, 4, 'dwood'), (12, 2, 12, 13, 3, 13, 'dwood'), (2, 5, 13, 14, 9, 15, 'wood'),
           (3, 5, 2, 13, 6, 12, 'red')],
    recipe=('shaped', ['S S', 'PPP', 'S S'], {'S': 'minecraft:stick', 'P': 'minecraft:spruce_slab'}, 1))
# ----- сільський декор
blk('leleche_hnizdo', 'Stork Nest', 'Лелече гніздо', 'decor', tab='deco', shape=[(1, 0, 1, 15, 4, 15)],
    boxes=[(1, 0, 1, 15, 4, 15, 'twigs'), (3, 3.5, 3, 13, 4, 13, 'straw'), (6, 4, 5, 10, 8, 12, 'feather'), (5.5, 4.5, 7, 6, 7.5, 13, 'black'),
           (10, 4.5, 7, 10.5, 7.5, 13, 'black'), (7, 7, 4, 9, 13, 6, 'feather'), (7, 12, 2, 9, 14, 5, 'feather'), (7.5, 12.5, -1, 8.5, 13.5, 2, 'beak')],
    recipe=('shaped', ['SFS', 'SSS'], {'S': 'minecraft:stick', 'F': 'minecraft:feather'}, 1))
blk('khrest', 'Roadside Cross', 'Придорожній хрест', 'decor', tab='deco', shape=[(6, 0, 6, 10, 16, 10)],
    boxes=[(7, 0, 7, 9, 31, 9, 'dwood'), (3, 22, 7, 13, 24, 9, 'dwood'), (5, 31, 6, 11, 32, 10, 'wood'), (11, 13, 6.8, 12, 22, 7.2, 'cloth'),
           (11, 13, 6.75, 12, 14, 7.25, 'red'), (5, 0, 5, 11, 2, 11, 'fstone')],
    recipe=('shaped', [' S ', 'SSS', ' S '], {'S': 'minecraft:dark_oak_log'}, 1))
blk('zolotyi_khrest', 'Golden Orthodox Cross', 'Золотий хрест', 'cross', 'gold', 'pickaxe', tab='deco',
    shape=[(6, 0, 6, 10, 16, 10), (2, 0, 7, 14, 16, 9)],
    boxes=[(6, 0, 6, 10, 3, 10, 'gold'), (7, 3, 7, 9, 31, 9, 'gold'),
           (5, 26, 7, 11, 28, 9, 'gold'), (2, 19, 7, 14, 21, 9, 'gold'),
           (4, 9, 7.25, 12, 11, 8.75, 'gold', (-22.5, 'z', (8, 10, 8))),
           (6.5, 30, 6.5, 9.5, 32, 9.5, 'gold')],
    recipe=('shaped', [' G ', 'GGG', ' G '], {'G': 'minecraft:gold_ingot'}, 1))
blk('sushylka', 'Drying Rack', 'Сушарка', 'decor', tab='deco',
    boxes=[(0, 0, 7, 2, 16, 9, 'bark'), (14, 0, 7, 16, 16, 9, 'bark'), (0, 14, 7.5, 16, 15, 8.5, 'pole'), (2, 6, 7.8, 14, 14, 8.2, 'fish')],
    shape=[(0, 0, 7, 16, 16, 9)],
    recipe=('shaped', ['SSS', 'S S'], {'S': 'minecraft:stick'}, 1))
blk('rybalska_sitka', 'Fishing Net', 'Рибальська сітка', 'wall_decor', 'cloth', 'hoe', ws=(0, 0, 16, 16), tab='deco',
    boxes=[(0, 0, 15.5, 16, 16, 15.6, 'net'), (0, 15, 15, 16, 16, 16, 'pole')],
    recipe=('shaped', ['TTT', 'TTT', 'TTT'], {'T': 'minecraft:string'}, 2))
blk('vyalena_ryba', 'Dried Fish', 'В\'ялена риба', 'wall_decor', ws=(0, 1, 16, 16), tab='deco',
    boxes=[(0, 15, 15, 16, 16, 16, 'rope'), (0, 1, 15.4, 16, 16, 15.6, 'fish')],
    recipe=('shaped', ['TTT', 'FFF'], {'T': 'minecraft:string', 'F': NS + ':taranya'}, 1))
blk('stih', 'Haystack', 'Стіг сіна', 'decor', 'straw', 'hoe', tab='deco', shape=[(1, 0, 1, 15, 16, 15)],
    boxes=[(1, 0, 1, 15, 14, 15, 'hay'), (3, 14, 3, 13, 20, 13, 'hay'), (5, 20, 5, 11, 24, 11, 'hay'), (7.5, 24, 7.5, 8.5, 30, 8.5, 'wood')],
    recipe=('shaped', ['H', 'H', 'S'], {'H': 'minecraft:hay_block', 'S': 'minecraft:stick'}, 1))
blk('kamiana_baba', 'Stone Idol', 'Кам\'яна баба', 'decor', 'stone', 'pickaxe', tab='deco', shape=[(4, 0, 5, 12, 16, 11)],
    boxes=[(3, 0, 4, 13, 2, 12, 'stone'), (4, 2, 5, 12, 20, 11, 'stone'), (5, 20, 5.5, 11, 27, 10.5, 'stone'), (5, 9, 4.5, 11, 10, 5, 'stone'),
           (6, 23, 5, 7, 24, 5.5, 'black'), (9, 23, 5, 10, 24, 5.5, 'black')],
    recipe=('shaped', ['S', 'S', 'S'], {'S': 'minecraft:stone'}, 1))

# ----- культури: (id, en, uk, food (n, sat) або None)
CROPS = [
    ('corn', 'Corn Cob', 'Качан кукурудзи', 'Corn', 'Кукурудза', (3, 0.5)),
    ('sunflower', 'Sunflower Seeds', 'Насіння соняшника', 'Sunflower', 'Соняшник', (1, 0.2)),
    ('poppy', 'Poppy Seeds', 'Мак', 'Poppy', 'Мак (рослина)', None),
    ('tobacco', 'Tobacco Leaf', 'Тютюн', 'Tobacco', 'Тютюн (рослина)', None),
    ('grape', 'Grapes', 'Виноград', 'Grapevine', 'Виноградна лоза', (2, 0.3)),
    ('hops', 'Hops', 'Хміль', 'Hops', 'Хміль (рослина)', None),
]
PRODUCE = {'corn': 'corn', 'sunflower': 'sunflower_seeds', 'poppy': 'poppy_seeds', 'tobacco': 'tobacco', 'grape': 'grapes', 'hops': 'hops'}
for cid, en, uk, cen, cuk, food in CROPS:
    blk(cid + '_crop', cen, cuk, 'crop', 'crop', 'hoe', crop=cid, item=PRODUCE[cid], item_en=en, item_uk=uk, food=food)

INSTRUMENTS = [
    ('kobza', 'Kobza', 'Кобза', 'NOTE_BLOCK_GUITAR', 6, ('shaped', [' S ', 'TPT', ' P '], {'S': 'minecraft:stick', 'T': 'minecraft:string', 'P': 'minecraft:oak_planks'})),
    ('trembita', 'Trembita', 'Трембіта', 'NOTE_BLOCK_DIDGERIDOO', 14, ('shaped', ['  S', ' S ', 'S  '], {'S': 'minecraft:spruce_log'})),
    ('skrypka', 'Violin', 'Скрипка', 'NOTE_BLOCK_FLUTE', 5, ('shaped', [' S ', 'TPT', ' P '], {'S': 'minecraft:stick', 'T': 'minecraft:string', 'P': 'minecraft:spruce_planks'})),
    ('lira', 'Hurdy-Gurdy', 'Ліра', 'NOTE_BLOCK_BANJO', 8, ('shaped', ['TTT', 'PSP', 'PPP'], {'S': 'minecraft:stick', 'T': 'minecraft:string', 'P': 'minecraft:birch_planks'})),
]

exec(open(os.path.join(HERE, 'decor_work.py'), encoding='utf-8').read(), globals())
exec(open(os.path.join(HERE, 'decor_food.py'), encoding='utf-8').read(), globals())
exec(open(os.path.join(HERE, 'decor_models.py'), encoding='utf-8').read(), globals())

# ================================================================== запис ресурсів
os.makedirs(os.path.join(A, 'textures', 'block', 'decor'), exist_ok=True)
for name, im in MATS.items():
    im.save(os.path.join(A, 'textures', 'block', 'decor', name.rstrip('!') + '.png'))

LANG = OrderedDict()
TAGS = {}  # tag path -> ids


def tag(path, id):
    TAGS.setdefault(path, []).append(NS + ':' + id)


def face_uv(f, a, b):
    """UV грані за розмірами коробки, у межах 0..16."""
    x0, y0, z0, x1, y1, z1 = a + b
    if f in ('north', 'south'):
        u0, u1, v0, v1 = x0, x1, 16 - y1, 16 - y0
    elif f in ('east', 'west'):
        u0, u1, v0, v1 = z0, z1, 16 - y1, 16 - y0
    else:
        u0, u1, v0, v1 = x0, x1, z0, z1

    def fit(lo, hi):
        w = min(16, max(0.1, hi - lo))
        lo = lo % 16
        if lo + w > 16:
            lo = 16 - w
        return round(lo, 3), round(lo + w, 3)
    u0, u1 = fit(u0, u1)
    v0, v1 = fit(v0, v1)
    return [u0, v0, u1, v1]


def parse_mat(m):
    if '=' not in m:
        return {'*': m}
    return dict(p.split('=') for p in m.split(','))


KEYS = {'n': 'north', 's': 'south', 'e': 'east', 'w': 'west', 'u': 'up', 'd': 'down'}


def element_model(boxes, render='cutout'):
    texs = OrderedDict()
    els = []
    for bx in boxes:
        x0, y0, z0, x1, y1, z1, m = bx[:7]
        mp = parse_mat(m)
        faces = {}
        for k, f in (('n', 'north'), ('s', 'south'), ('e', 'east'), ('w', 'west'), ('u', 'up'), ('d', 'down')):
            mat = mp.get(k, mp.get('*'))
            key = mat.rstrip('!').replace('@', 't_').replace('/', '_')
            texs[key] = tex(mat)
            uv = [0, 0, 16, 16] if mat.endswith('!') else face_uv(f, [x0, y0, z0], [x1, y1, z1])
            faces[f] = {'uv': uv, 'texture': '#' + key}
        e = {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': faces}
        if len(bx) > 7 and bx[7]:
            a, ax, o = bx[7]
            e['rotation'] = {'angle': a, 'axis': ax, 'origin': list(o)}
        els.append(e)
    first = next(iter(texs))
    texs['particle'] = texs[first]
    return {'parent': 'block/block', 'render_type': render, 'textures': texs, 'elements': els}


def model(name, obj):
    jdump(os.path.join(A, 'models', 'block', name + '.json'), obj)


def item_model(name, obj):
    jdump(os.path.join(A, 'models', 'item', name + '.json'), obj)


def bs(name, obj):
    jdump(os.path.join(A, 'blockstates', name + '.json'), obj)


def loot(name, obj=None):
    jdump(os.path.join(D, 'loot_tables', 'blocks', name + '.json'), obj or {
        'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': NS + ':' + name}],
                                              'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


def recipe(name, r):
    if not r:
        return
    count = r[-1] if isinstance(r[-1], int) else 1
    if r[0] == 'shaped':
        obj = {'type': 'minecraft:crafting_shaped', 'category': 'building', 'pattern': r[1],
               'key': {k: {'item': v} for k, v in r[2].items()}, 'result': {'item': NS + ':' + name, 'count': count}}
    else:
        obj = {'type': 'minecraft:crafting_shapeless', 'category': 'building', 'ingredients': [{'item': i} for i in r[1]],
               'result': {'item': NS + ':' + name, 'count': count}}
    jdump(os.path.join(D, 'recipes', name + '.json'), obj)


ROT = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def facing_variants(model_of, extra=None):
    v = OrderedDict()
    extra = extra or [('', None)]
    for f, y in ROT.items():
        for suffix, mname in extra:
            key = 'facing=' + f + suffix
            m = {'model': NS + ':block/' + (mname or model_of)}
            if y:
                m['y'] = y
            v[key] = m
    return {'variants': v}


def stairs_bs(n):
    v = OrderedDict()
    for f, y0 in (('east', 0), ('south', 90), ('west', 180), ('north', 270)):
        for half in ('bottom', 'top'):
            for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
                m = n + ('_inner' if 'inner' in shape else '_outer' if 'outer' in shape else '')
                y = y0
                if half == 'bottom' and shape in ('inner_left', 'outer_left'):
                    y = (y - 90) % 360
                if half == 'top' and shape in ('inner_right', 'outer_right'):
                    y = (y + 90) % 360
                e = {'model': NS + ':block/' + m}
                if half == 'top':
                    e['x'] = 180
                if y:
                    e['y'] = y
                if half == 'top' or y:
                    e['uvlock'] = True
                v[f'facing={f},half={half},shape={shape}'] = e
    return {'variants': v}


JAVA_BLOCKS = []  # (field, id, expr, tab)
JAVA_ITEMS = []  # (field, id, expr, tab)

PROPS = {
    'wood': 'Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava()',
    'straw': 'Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6F).sound(SoundType.GRASS).ignitedByLava()',
    'stone': 'Properties.of().mapColor(MapColor.STONE).strength(1.8F, 6.0F).sound(SoundType.STONE)',
    'clay': 'Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.8F).sound(SoundType.DECORATED_POT)',
    'dirt': 'Properties.of().mapColor(MapColor.GRASS).strength(0.7F).sound(SoundType.GRASS)',
    'cloth': 'Properties.of().mapColor(MapColor.COLOR_RED).strength(0.4F).sound(SoundType.WOOL).ignitedByLava()',
    'metal': 'Properties.of().mapColor(MapColor.METAL).strength(2.0F, 4.0F).sound(SoundType.COPPER)',
    'gold': 'Properties.of().mapColor(MapColor.GOLD).strength(3.0F, 6.0F).sound(SoundType.METAL)',
    'mud': 'Properties.of().mapColor(MapColor.SNOW).strength(1.2F, 3.0F).sound(SoundType.MUD_BRICKS)',
    'crop': 'Properties.copy(Blocks.WHEAT)',
}


def jf(id):
    return id.upper()


def jboxes(boxes):
    return 'new double[][]{' + ', '.join('{' + ', '.join(f'{float(v)}' for v in b[:6]) + '}' for b in boxes) + '}'


for b in B:
    i, k, mat = b['id'], b['kind'], b.get('mat')
    LANG['block.' + NS + '.' + i] = (b['en'], b['uk'])
    if b.get('tool'):
        tag('blocks/mineable/' + b['tool'], i)
    props = PROPS[b['props']]
    if b.get('light'):
        props += f'.lightLevel(s -> {b["light"]})'
    tab = b.get('tab', 'deco')
    has_item = True
    if k == 'cube':
        if b.get('top'):
            model(i, {'parent': 'block/cube_bottom_top', 'textures': {'top': tex(b['top']), 'bottom': tex('turf_under'), 'side': tex(mat)}})
        else:
            model(i, {'parent': 'block/cube_all', 'textures': {'all': tex(mat)}})
        bs(i, {'variants': {'': {'model': NS + ':block/' + i}}})
        item_model(i, {'parent': NS + ':block/' + i})
        loot(i)
        expr = f'new Block({props})'
    elif k == 'stairs':
        t = {'bottom': tex('turf_under') if b.get('top') else tex(mat), 'top': tex(b.get('top') or mat), 'side': tex(mat)}
        for suf, par in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')):
            model(i + suf, {'parent': 'block/' + par, 'textures': t})
        bs(i, stairs_bs(i))
        item_model(i, {'parent': NS + ':block/' + i})
        loot(i)
        tag('blocks/stairs', i)
        tag('items/stairs', i)
        expr = f'new StairBlock(() -> {jf(b["base"])}.defaultBlockState(), {props})'
    elif k == 'slab':
        t = {'bottom': tex('turf_under') if b.get('top') else tex(mat), 'top': tex(b.get('top') or mat), 'side': tex(mat)}
        model(i, {'parent': 'block/slab', 'textures': t})
        model(i + '_top', {'parent': 'block/slab_top', 'textures': t})
        bs(i, {'variants': {'type=bottom': {'model': NS + ':block/' + i}, 'type=top': {'model': NS + ':block/' + i + '_top'},
                            'type=double': {'model': NS + ':block/' + b['base']}}})
        item_model(i, {'parent': NS + ':block/' + i})
        loot(i, {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': NS + ':' + i, 'functions': [
            {'function': 'minecraft:set_count', 'count': 2, 'conditions': [{'condition': 'minecraft:block_state_property', 'block': NS + ':' + i,
                                                                            'properties': {'type': 'double'}}]},
            {'function': 'minecraft:explosion_decay'}]}]}]})
        tag('blocks/slabs', i)
        tag('items/slabs', i)
        expr = f'new SlabBlock({props})'
    elif k == 'wall':
        t = {'wall': tex(mat)}
        model(i + '_post', {'parent': 'block/template_wall_post', 'textures': t})
        model(i + '_side', {'parent': 'block/template_wall_side', 'textures': t})
        model(i + '_side_tall', {'parent': 'block/template_wall_side_tall', 'textures': t})
        model(i + '_inventory', {'parent': 'block/wall_inventory', 'textures': t})
        mp = [{'when': {'up': 'true'}, 'apply': {'model': NS + ':block/' + i + '_post'}}]
        for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
            for h, s in (('low', '_side'), ('tall', '_side_tall')):
                a = {'model': NS + ':block/' + i + s, 'uvlock': True}
                if y:
                    a['y'] = y
                mp.append({'when': {d: h}, 'apply': a})
        bs(i, {'multipart': mp})
        item_model(i, {'parent': NS + ':block/' + i + '_inventory'})
        loot(i)
        tag('blocks/walls', i)
        tag('items/walls', i)
        expr = f'new WallBlock({props}.forceSolidOn())'
    elif k == 'fence':
        t = {'texture': tex(mat)}
        model(i + '_post', {'parent': 'block/fence_post', 'textures': t})
        model(i + '_side', {'parent': 'block/fence_side', 'textures': t})
        model(i + '_inventory', {'parent': 'block/fence_inventory', 'textures': t})
        mp = [{'apply': {'model': NS + ':block/' + i + '_post'}}]
        for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
            a = {'model': NS + ':block/' + i + '_side', 'uvlock': True}
            if y:
                a['y'] = y
            mp.append({'when': {d: 'true'}, 'apply': a})
        bs(i, {'multipart': mp})
        item_model(i, {'parent': NS + ':block/' + i + '_inventory'})
        loot(i)
        tag('blocks/fences', i)
        tag('blocks/wooden_fences', i)
        tag('items/fences', i)
        tag('items/wooden_fences', i)
        expr = f'new FenceBlock({props}.forceSolidOn())'
    elif k == 'gate':
        t = {'texture': tex(mat)}
        for suf, par in (('', 'template_fence_gate'), ('_open', 'template_fence_gate_open'), ('_wall', 'template_fence_gate_wall'),
                         ('_wall_open', 'template_fence_gate_wall_open')):
            model(i + suf, {'parent': 'block/' + par, 'textures': t})
        v = OrderedDict()
        for f, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270)):
            for wall in ('false', 'true'):
                for op in ('false', 'true'):
                    m = i + ('_wall' if wall == 'true' else '') + ('_open' if op == 'true' else '')
                    e = {'model': NS + ':block/' + m, 'uvlock': True}
                    if y:
                        e['y'] = y
                    v[f'facing={f},in_wall={wall},open={op}'] = e
        bs(i, {'variants': v})
        item_model(i, {'parent': NS + ':block/' + i})
        loot(i)
        tag('blocks/fence_gates', i)
        tag('items/fence_gates', i)
        expr = f'new FenceGateBlock({props}.forceSolidOn(), WoodType.OAK)'
    elif k == 'work':
        sts = b['states']
        for n, boxes in enumerate(sts):
            model(i + ('' if n == 0 else f'_s{n}'), element_model(boxes))
        v = OrderedDict()
        for f, y in ROT.items():
            for n in range(8):
                m = {'model': NS + ':block/' + i + ('' if min(n, len(sts) - 1) == 0 else f'_s{min(n, len(sts) - 1)}')}
                if y:
                    m['y'] = y
                v[f'facing={f},stage={n}'] = m
        bs(i, {'variants': v})
        item_model(i, {'parent': NS + ':block/' + i})
        loot(i)
        flags = ' | '.join('DecorBlock.' + f for f in b['flags'].split('|')) if b.get('flags') else '0'
        shape = b.get('shape') or [bb[:6] for bb in b['boxes']]
        expr = f'new WorkBlock({props}.noOcclusion(), {flags}, {b.get("seat", 0)}, {jboxes(shape)})'
    elif k in ('decor', 'cross', 'hive', 'wall_decor', 'skrynia', 'rotor', 'mysnyk'):
        model(i, element_model(b['boxes'], 'solid' if b.get('cube_like') else 'cutout'))
        if k == 'cross':
            low = []
            for box in b['boxes']:
                x0,y0,z0,x1,y1,z1,mat = box[:7]
                rotation = ()
                if len(box)>7:
                    angle,axis,origin = box[7]
                    rotation = ((angle,axis,(origin[0],origin[1]-8,origin[2])),)
                low.append((x0,y0-8,z0,x1,y1-8,z1,mat)+rotation)
            model(i + '_low', element_model(low))
            bs(i, facing_variants(i, [(',low=false', i), (',low=true', i + '_low')]))
            item_model(i, {'parent': NS + ':block/' + i})
        elif k == 'rotor':
            model(i + '_rotor', element_model(b['rotor']))
            bs(i, facing_variants(i, [(',rotor=false', i), (',rotor=true', i + '_rotor')]))
            item_model(i, {'parent': NS + ':block/' + i + ('_rotor' if b['rk'] == 0 else '')})
        elif k == 'hive':
            bs(i, facing_variants(i, [(',honey=false', i), (',honey=true', i)]))
            item_model(i, {'parent': NS + ':block/' + i})
        else:
            bs(i, facing_variants(i))
            item_model(i, {'parent': NS + ':block/' + i})
        loot(i)
        flags = ' | '.join('DecorBlock.' + f for f in b['flags'].split('|')) if b.get('flags') else '0'
        shape = b.get('shape') or [bb[:6] for bb in b['boxes']]
        nprops = props + '.noOcclusion()'
        if k == 'cross':
            expr = f'new CrossBlock({nprops}, {jboxes(shape)})'
        elif k == 'decor':
            expr = f'new DecorBlock({nprops}, {flags}, {b.get("seat", 0)}, {jboxes(shape)})'
        elif k == 'hive':
            expr = f'new HiveBlock({nprops}, {flags}, 0, {jboxes(shape)})'
        elif k == 'rotor':
            expr = f'new RotorBlock({nprops}, {b["rk"]}, {jboxes(shape)})'
        elif k == 'skrynia':
            expr = f'new SkryniaBlock({nprops})'
        elif k == 'mysnyk':
            x0, y0, x1, y1 = b['ws']
            expr = f'new MysnykBlock({props}, {x0}, {y0}, {x1}, {y1})'
        else:
            x0, y0, x1, y1 = b['ws']
            expr = f'new DecorWallBlock({props}, {x0}, {y0}, {x1}, {y1})'
    elif k == 'crop':
        cid = b['crop']
        v = OrderedDict()
        for age in range(8):
            st = min(3, age // 2)
            v[f'age={age}'] = {'model': NS + ':block/' + i + '_stage' + str(st)}
        for st in range(4):
            crop_stage(cid, st).save(os.path.join(A, 'textures', 'block', 'decor', f'{i}_stage{st}.png'))
            model(i + '_stage' + str(st), {'parent': 'block/crop', 'render_type': 'cutout', 'textures': {'crop': tex(f'{i}_stage{st}')}})
        bs(i, {'variants': v})
        prod = b['item']
        loot(i, {'type': 'minecraft:block', 'pools': [
            {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': NS + ':' + prod}]},
            {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': NS + ':' + prod, 'functions': [
                {'function': 'minecraft:apply_bonus', 'enchantment': 'minecraft:fortune', 'formula': 'minecraft:binomial_with_bonus_count',
                 'parameters': {'extra': 2, 'probability': 0.5714286}}]}],
             'conditions': [{'condition': 'minecraft:block_state_property', 'block': NS + ':' + i, 'properties': {'age': '7'}}]}],
            'functions': [{'function': 'minecraft:explosion_decay'}]})
        tag('blocks/crops', i)
        expr = f'new DecorCropBlock({props}, () -> {jf(prod)})'
        has_item = False
        os.makedirs(os.path.join(A, 'textures', 'item'), exist_ok=True)
        item_tex(cid).save(os.path.join(A, 'textures', 'item', prod + '.png'))
        item_model(prod, {'parent': 'item/generated', 'textures': {'layer0': NS + ':item/' + prod}})
        LANG['item.' + NS + '.' + prod] = (b['item_en'], b['item_uk'])
        food = b.get('food')
        fp = f'.food(new FoodProperties.Builder().nutrition({food[0]}).saturationMod({food[1]}F){".fast()" if food[0] <= 1 else ""}.build())' if food else ''
        JAVA_ITEMS.append((jf(prod), prod, f'new ItemNameBlockItem({jf(i)}, new Item.Properties(){fp})', 'food' if food else 'ingr'))
        tag('items/villager_plantable_seeds', prod)
    else:
        raise ValueError(k)
    JAVA_BLOCKS.append((jf(i), i, expr))
    if has_item:
        JAVA_ITEMS.append((jf(i) + '_ITEM', i, f'new BlockItem({jf(i)}, new Item.Properties())', tab))
        recipe(i, b.get('recipe'))

for iid, en, uk, snd, cd, r in INSTRUMENTS:
    item_tex(iid).save(os.path.join(A, 'textures', 'item', iid + '.png'))
    item_model(iid, {'parent': 'item/handheld', 'textures': {'layer0': NS + ':item/' + iid}})
    LANG['item.' + NS + '.' + iid] = (en, uk)
    JAVA_ITEMS.append((jf(iid), iid, f'new InstrumentItem(new Item.Properties(), () -> SoundEvents.{snd}, {cd})', 'tools'))
    recipe(iid, r + (1,))

emit_foods()
towel_models()

# теги (зливаємо з наявними)
for path, ids in TAGS.items():
    base = os.path.join(MC, path + '.json')
    data = json.load(open(base, encoding='utf-8')) if os.path.exists(base) else {'replace': False, 'values': []}
    for x in ids:
        if x not in data['values']:
            data['values'].append(x)
    jdump(base, data)

# ================================================================== Java
TABS = {'build': 'BUILDING_BLOCKS', 'deco': 'FUNCTIONAL_BLOCKS', 'food': 'FOOD_AND_DRINKS', 'ingr': 'INGREDIENTS', 'tools': 'TOOLS_AND_UTILITIES'}
L = []
L.append('package net.mcreator.mythologyolenchik.decor;\n')
for imp in ['net.minecraftforge.registries.RegisterEvent', 'net.minecraftforge.fml.common.Mod', 'net.minecraftforge.eventbus.api.SubscribeEvent',
            'net.minecraftforge.event.BuildCreativeModeTabContentsEvent', 'net.minecraft.world.level.material.MapColor',
            'net.minecraft.world.level.block.state.properties.WoodType', 'net.minecraft.world.level.block.state.BlockBehaviour.Properties',
            'net.minecraft.world.level.block.entity.BlockEntityType', 'net.minecraft.world.level.block.WallBlock', 'net.minecraft.world.level.block.StairBlock',
            'net.minecraft.world.level.block.SoundType', 'net.minecraft.world.level.block.SlabBlock', 'net.minecraft.world.level.block.FenceGateBlock',
            'net.minecraft.world.level.block.FenceBlock', 'net.minecraft.world.level.block.Blocks', 'net.minecraft.world.level.block.Block',
            'net.minecraft.world.item.ItemNameBlockItem', 'net.minecraft.world.item.Item', 'net.minecraft.world.item.CreativeModeTabs',
            'net.minecraft.world.item.BlockItem', 'net.minecraft.world.food.FoodProperties', 'net.minecraft.world.item.BowlFoodItem',
            'net.minecraft.world.effect.MobEffectInstance', 'net.minecraft.world.effect.MobEffects', 'net.minecraft.sounds.SoundEvents',
            'net.minecraft.resources.ResourceLocation', 'net.minecraft.core.registries.Registries']:
    L.append(f'import {imp};')
L.append('')
L.append('/** ЗГЕНЕРОВАНО blockbench/decor_gen.py — не редагувати вручну. Нові блоки й предмети селищ. */')
L.append('@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)')
L.append('public final class DecorBlocks {')
L.append('\tpublic static Block ' + ', '.join(f for f, _, _ in JAVA_BLOCKS) + ';')
L.append('\tpublic static Item ' + ', '.join(f for f, _, _, _ in JAVA_ITEMS) + ';')
L.append('\tpublic static BlockEntityType<SkryniaBlockEntity> SKRYNIA_ENTITY;')
L.append('\tpublic static BlockEntityType<RotorBlockEntity> ROTOR_ENTITY;\n')
L.append('\tprivate DecorBlocks() {\n\t}\n')
L.append('\tprivate static ResourceLocation id(String p) {\n\t\treturn new ResourceLocation("mythology_olenchik", p);\n\t}\n')
L.append('\t@SubscribeEvent\n\tpublic static void register(RegisterEvent event) {')
L.append('\t\tevent.register(Registries.BLOCK, h -> {')
for f, i, e in JAVA_BLOCKS:
    L.append(f'\t\t\th.register(id("{i}"), {f} = {e});')
L.append('\t\t});')
L.append('\t\tevent.register(Registries.ITEM, h -> {')
for f, i, e, _ in JAVA_ITEMS:
    L.append(f'\t\t\th.register(id("{i}"), {f} = {e});')
L.append('\t\t});')
L.append('\t\tevent.register(Registries.BLOCK_ENTITY_TYPE, h -> {')
L.append('\t\t\th.register(id("skrynia"), SKRYNIA_ENTITY = BlockEntityType.Builder.of(SkryniaBlockEntity::new, SKRYNIA, MYSNYK).build(null));')
L.append('\t\t\th.register(id("rotor"), ROTOR_ENTITY = BlockEntityType.Builder.of(RotorBlockEntity::new, WINDMILL_SAILS, ZHURAVEL).build(null));')
L.append('\t\t});')
L.append('\t}\n')
L.append('\t@SubscribeEvent\n\tpublic static void tabs(BuildCreativeModeTabContentsEvent event) {')
for key, tabname in TABS.items():
    items = [f for f, _, _, t in JAVA_ITEMS if t == key]
    if items:
        L.append(f'\t\tif (event.getTabKey() == CreativeModeTabs.{tabname}) {{')
        for f in items:
            L.append(f'\t\t\tevent.accept({f});')
        L.append('\t\t}')
L.append('\t}')
L.append('}')
with open(JAVA, 'w', encoding='utf-8') as f:
    f.write('\n'.join(L) + '\n')


# ================================================================== переклади
def merge_json(path, idx):
    data = json.load(open(path, encoding='utf-8'), object_pairs_hook=OrderedDict) if os.path.exists(path) else OrderedDict()
    for k, v in LANG.items():
        data[k] = v[idx]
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
print('blocks', len(JAVA_BLOCKS), 'items', len(JAVA_ITEMS))

# іконки предметів перемальовано вручну — накласти їх останніми
import runpy as _rp
_rp.run_path(__import__('os').path.join(__import__('os').path.dirname(__import__('os').path.abspath(__file__)), 'icons_gen.py'), run_name='__main__')

# Rural mill machinery owns its models, hand-drawn textures, recipes, and tool tags.
_rp.run_path(os.path.join(HERE, 'rural_mill_gen.py'), run_name='__main__')
