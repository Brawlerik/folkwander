"""
Іконки предметів (16×16): ручний піксель-арт з об'ємом (світло зверху-ліворуч, тінь, темний контур).
Перезаписує textures/item/*.png — запускати ОСТАННІМ після інших генераторів (decor_gen викликає його сам).
"""
import math
import os
import random

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(os.path.dirname(HERE), 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'textures', 'item')


def C(s, a=255):
    return tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (c[3],)


def new():
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    return im, ImageDraw.Draw(im)


def px(im, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        im.putpixel((x, y), C(c) if isinstance(c, str) else c)


def pts(im, lst, c):
    for x, y in lst:
        px(im, x, y, c)


def outline(im, dark=0.42):
    out = im.copy()
    for x in range(16):
        for y in range(16):
            if im.getpixel((x, y))[3] > 0:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, y + dy)
                if 0 <= q[0] < 16 and 0 <= q[1] < 16 and im.getpixel(q)[3] > 40:
                    out.putpixel((x, y), shade(im.getpixel(q), dark)[:3] + (255,))
                    break
    return out


def polish(im, light=1.17, dark=0.78, edge=0.42):
    src = im.copy()

    def op(x, y):
        return 0 <= x < 16 and 0 <= y < 16 and src.getpixel((x, y))[3] > 0

    for x in range(16):
        for y in range(16):
            p = src.getpixel((x, y))
            if p[3] == 0:
                continue
            if not op(x - 1, y) or not op(x, y - 1):
                im.putpixel((x, y), shade(p, light))
            elif not op(x + 1, y) or not op(x, y + 1):
                im.putpixel((x, y), shade(p, dark))
    return outline(im, edge)


def layer(*ims):
    base = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for i in ims:
        base.alpha_composite(i)
    return base


def diag(im, x0, y0, x1, y1, cols, w=2):
    """Товста діагональ з відтінками поперек (cols: світлий..темний)."""
    n = max(abs(x1 - x0), abs(y1 - y0))
    for i in range(n + 1):
        x = round(x0 + (x1 - x0) * i / n)
        y = round(y0 + (y1 - y0) * i / n)
        for k in range(w):
            px(im, x + k, y, cols[min(k, len(cols) - 1)])


ICONS = {}


def icon(f):
    ICONS[f.__name__] = f
    return f


# ------------------------------------------------------------------ знаряддя й побут
@icon
def aspen_stake():
    im, d = new()
    diag(im, 2, 14, 11, 5, ['#e8e0c4', '#c8bc98', '#9a8e6a'], 3)
    pts(im, [(12, 4), (13, 3), (12, 3), (13, 4), (14, 2)], '#f4eed8')
    pts(im, [(14, 1), (15, 1)], '#fffaf0')
    for k in (4, 7):
        x, y = 2 + k, 14 - k
        pts(im, [(x, y), (x + 1, y), (x + 2, y)], '#6a7a5a')
    pts(im, [(2, 13), (3, 13), (2, 14), (3, 14), (4, 14)], '#5a4a32')
    return polish(im)


@icon
def broom():
    im, d = new()
    diag(im, 9, 6, 14, 1, ['#c8965a', '#8a5a2a'], 2)
    d.polygon([(1, 15), (0, 12), (6, 5), (10, 9), (4, 15)], fill=C('#d8b452'))
    for i in range(6):
        d.line([(1 + i, 14), (6 + i // 2, 6 + i // 2)], fill=C('#b08a32'))
    d.line([(5, 6), (9, 10)], fill=C('#a82a2a'), width=2)
    return polish(im)


@icon
def cart():
    im, d = new()
    d.rectangle((3, 4, 14, 8), fill=C('#9a6a3a'))
    d.line([(3, 6), (14, 6)], fill=C('#7a4e28'))
    d.rectangle((3, 3, 14, 3), fill=C('#b8844a'))
    d.ellipse((5, 1, 9, 4), fill=C('#ece4cc'))
    d.ellipse((9, 1, 13, 4), fill=C('#e2d8bc'))
    d.line([(0, 9), (4, 7)], fill=C('#7a4e28'), width=1)
    for cx in (5, 12):
        d.ellipse((cx - 3, 8, cx + 3, 14), fill=C('#5e3d22'))
        d.ellipse((cx - 2, 9, cx + 2, 13), fill=C('#9a6a3a'))
        d.line([(cx, 9), (cx, 13)], fill=C('#5e3d22'))
        d.line([(cx - 2, 11), (cx + 2, 11)], fill=C('#5e3d22'))
        px(im, cx, 11, '#3a2410')
    return polish(im)


@icon
def journal():
    im, d = new()
    d.rectangle((3, 1, 13, 14), fill=C('#6e3a1e'))
    d.rectangle((4, 2, 13, 13), fill=C('#8a4a26'))
    d.rectangle((13, 2, 14, 13), fill=C('#f0e6cc'))
    d.line([(4, 1), (4, 14)], fill=C('#4e2410'))
    d.rectangle((6, 5, 11, 7), fill=C('#c9a43a'))
    pts(im, [(7, 6), (9, 6)], '#a8302a')
    d.rectangle((6, 9, 11, 9), fill=C('#c9a43a'))
    d.rectangle((12, 7, 14, 8), fill=C('#c9a43a'))
    return polish(im)


@icon
def letter():
    im, d = new()
    d.rectangle((1, 3, 14, 12), fill=C('#efe6cc'))
    d.line([(1, 3), (7, 8), (8, 8), (14, 3)], fill=C('#c8b88a'))
    d.line([(1, 12), (6, 8)], fill=C('#d8ccaa'))
    d.line([(14, 12), (9, 8)], fill=C('#d8ccaa'))
    d.ellipse((6, 7, 9, 10), fill=C('#a8201a'))
    pts(im, [(7, 8)], '#d84a3a')
    return polish(im)


@icon
def old_plan():
    im, d = new()
    d.rectangle((1, 2, 14, 13), fill=C('#e2d2a4'))
    for (x, y) in ((1, 2), (14, 13), (14, 2), (1, 13), (2, 2), (1, 3)):
        px(im, x, y, (0, 0, 0, 0))
    r = random.Random(5)
    for _ in range(14):
        px(im, r.randint(2, 13), r.randint(3, 12), '#cbb882')
    pts(im, [(3, 11), (4, 10), (5, 10), (6, 9), (8, 8), (9, 7), (10, 6)], '#7a5a32')
    pts(im, [(3, 4), (4, 4), (4, 5), (5, 5)], '#4a7a3a')
    pts(im, [(6, 4), (7, 3), (7, 4)], '#4a7a3a')
    pts(im, [(11, 4), (13, 6), (12, 5), (11, 6), (13, 4)], '#a8201a')
    pts(im, [(9, 11), (10, 11), (11, 11), (12, 10)], '#3a6aa0')
    return polish(im)


@icon
def domovyk_notes():
    im, d = new()
    d.polygon([(2, 12), (11, 1), (14, 4), (5, 15)], fill=C('#efe2bc'))
    for i in range(4):
        d.line([(4 + i * 2, 11 - i), (8 + i * 2, 12 - i - 3)], fill=C('#6a5a3a'))
    d.ellipse((0, 11, 5, 16), fill=C('#d8c494'))
    d.ellipse((10, 0, 15, 5), fill=C('#d8c494'))
    pts(im, [(2, 13), (12, 2)], '#a89060')
    d.line([(6, 9), (9, 12)], fill=C('#a8201a'), width=2)
    return polish(im)


@icon
def lulka():
    im, d = new()
    d.line([(3, 9), (15, 1)], fill=C('#8a5a2a'), width=2)
    d.line([(4, 9), (15, 2)], fill=C('#5e3a1a'))
    d.rectangle((1, 7, 6, 14), fill=C('#5e3416'))
    d.rectangle((2, 8, 5, 13), fill=C('#7a4a22'))
    d.rectangle((1, 6, 6, 7), fill=C('#c9a43a'))
    pts(im, [(2, 7), (4, 7)], '#f0d870')
    pts(im, [(3, 10), (3, 11)], '#9a6a32')
    return polish(im)


@icon
def zapravlena():
    im = lulka()
    pts(im, [(2, 6), (3, 6), (4, 6), (5, 6)], '#5a3a1a')
    pts(im, [(3, 5), (4, 5)], '#ff8a2a')
    pts(im, [(2, 3), (3, 2), (4, 3), (3, 0), (2, 1)], '#d8d8d8')
    return im


@icon
def stupa():
    im, d = new()
    d.polygon([(3, 7), (13, 7), (12, 15), (4, 15)], fill=C('#7a5232'))
    for x in (5, 8, 11):
        d.line([(x, 8), (x, 14)], fill=C('#5e3d22'))
    d.rectangle((3, 10, 13, 10), fill=C('#5c5c62'))
    d.ellipse((3, 5, 13, 9), fill=C('#5e3d22'))
    d.ellipse((5, 6, 11, 8), fill=C('#3a2410'))
    diag(im, 7, 7, 12, 0, ['#c8965a', '#9a6a3a'], 2)
    return polish(im)


@icon
def salt():
    im, d = new()
    d.ellipse((2, 8, 13, 14), fill=C('#7a4a26'))
    d.ellipse((3, 8, 12, 11), fill=C('#5e3a1a'))
    d.polygon([(4, 9), (7, 3), (9, 3), (12, 9)], fill=C('#f4f4f6'))
    r = random.Random(7)
    for _ in range(8):
        px(im, r.randint(5, 10), r.randint(4, 9), '#d0d8e0')
    pts(im, [(7, 4), (6, 6)], '#ffffff')
    d.line([(3, 12), (12, 12)], fill=C('#c9a43a'))
    return polish(im)


@icon
def sour_milk():
    im, d = new()
    d.polygon([(2, 4), (13, 4), (12, 15), (3, 15)], fill=C('#9a9aa4'))
    d.rectangle((2, 7, 13, 7), fill=C('#6a6a74'))
    d.rectangle((2, 12, 13, 12), fill=C('#6a6a74'))
    d.ellipse((2, 2, 13, 6), fill=C('#5a5a64'))
    d.ellipse((3, 3, 12, 5), fill=C('#d8dcb8'))
    pts(im, [(5, 4), (9, 4), (7, 3)], '#a8b47a')
    d.arc((1, -2, 14, 8), 200, 340, fill=C('#4a4a52'))
    return polish(im)


@icon
def ritual_offering():
    im, d = new()
    d.ellipse((0, 9, 15, 15), fill=C('#b0603a'))
    d.ellipse((1, 9, 14, 13), fill=C('#e8dcc0'))
    d.ellipse((2, 6, 9, 12), fill=C('#b8742e'))
    d.ellipse((3, 7, 8, 10), fill=C('#d8984a'))
    pts(im, [(4, 8), (6, 9)], '#f0c070')
    d.ellipse((9, 8, 13, 12), fill=C('#c8282a'))
    px(im, 10, 9, '#f06a5a')
    px(im, 11, 7, '#4a7a2a')
    d.rectangle((6, 1, 7, 7), fill=C('#f2e6b4'))
    pts(im, [(6, 0), (7, 0)], '#ffb030')
    return polish(im)


# ------------------------------------------------------------------ посуд/їжа/рослини
@icon
def moldy_bread():
    im, d = new()
    d.ellipse((1, 4, 14, 13), fill=C('#9a6a2e'))
    d.ellipse((2, 4, 13, 10), fill=C('#b8803a'))
    for x in (4, 7, 10):
        d.line([(x, 5), (x + 2, 8)], fill=C('#d8a858'))
    r = random.Random(9)
    for _ in range(12):
        x, y = r.randint(2, 12), r.randint(5, 11)
        px(im, x, y, '#6a8a3a')
        px(im, x + 1, y, '#8aa84a')
    return polish(im)


@icon
def corn():
    im, d = new()
    d.polygon([(6, 1), (11, 1), (12, 10), (9, 14), (5, 10)], fill=C('#e8c030'))
    for y in range(2, 12, 2):
        for x in range(6, 12, 2):
            px(im, x, y, '#f8dc5a')
            px(im, x + 1, y + 1, '#c89a20')
    d.polygon([(3, 6), (6, 9), (8, 15), (4, 15)], fill=C('#5a9a3a'))
    d.polygon([(14, 5), (12, 10), (10, 15), (13, 14)], fill=C('#4a8a2a'))
    pts(im, [(8, 0), (9, 0), (7, 0)], '#c8a868')
    return polish(im)


@icon
def grapes():
    im, d = new()
    d.polygon([(8, 1), (14, 0), (13, 4), (9, 4)], fill=C('#4a8a2a'))
    d.line([(8, 1), (8, 4)], fill=C('#6a4a22'))
    for (x, y) in ((4, 4), (7, 4), (10, 4), (3, 7), (6, 7), (9, 7), (12, 7), (4, 10), (7, 10), (10, 10), (6, 13), (9, 13)):
        d.ellipse((x - 2 + 1, y, x + 2, y + 3), fill=C('#5a2a7a'))
        px(im, x, y + 1, '#9a6ac8')
    return polish(im)


@icon
def hops():
    im, d = new()
    d.line([(8, 0), (8, 3), (4, 6), (11, 7)], fill=C('#5a7a2a'))
    for (x, y) in ((1, 5), (9, 7), (5, 9)):
        lay, dd = new()
        dd.polygon([(x + 2, y), (x + 5, y + 2), (x + 5, y + 5), (x + 2, y + 7), (x, y + 5), (x, y + 2)], fill=C('#a8c84a'))
        for k in range(1, 7, 2):
            px(lay, x + 1, y + k, '#7a9a2a')
            px(lay, x + 3, y + k + 1, '#7a9a2a')
            px(lay, x + 2, y + k - 1, '#d8e87a')
        im.alpha_composite(polish(lay))
    d2 = ImageDraw.Draw(im)
    d2.polygon([(10, 0), (15, 1), (13, 5)], fill=C('#3e7a2a'))
    return outline(im)


@icon
def herb_bundle():
    im, d = new()
    for k, x in enumerate((4, 6, 8, 10, 12)):
        d.line([(x, 3 + k % 2), (7 + k // 3, 14)], fill=C(['#3d7a2c', '#2f5a22', '#4f9638'][k % 3]))
    pts(im, [(3, 2), (4, 1), (5, 2), (4, 3)], '#4a74e0')
    px(im, 4, 2, '#2a3a9a')
    pts(im, [(7, 1), (8, 0), (9, 1), (8, 2)], '#f8f8f0')
    px(im, 8, 1, '#f2c31a')
    pts(im, [(11, 2), (12, 1), (13, 2), (12, 3)], '#f2c31a')
    pts(im, [(6, 4), (10, 5), (5, 6), (11, 7)], '#6aa84a')
    d.line([(5, 10), (10, 10)], fill=C('#c8302a'), width=2)
    return polish(im)


@icon
def poppy_seeds():
    im, d = new()
    d.line([(7, 9), (6, 15)], fill=C('#7a8a5a'))
    d.ellipse((3, 2, 12, 10), fill=C('#a8b088'))
    d.rectangle((4, 1, 11, 2), fill=C('#7a7a5a'))
    for x in (5, 7, 9):
        px(im, x, 0, '#6a6a4a')
        d.line([(x + 1, 3), (x + 1, 8)], fill=C('#8a9268'))
    for (x, y) in ((10, 13), (12, 12), (11, 14), (13, 14), (9, 15), (12, 15)):
        px(im, x, y, '#3a3e4e')
    return polish(im)


@icon
def sunflower_seeds():
    # жменька з трьох насінин — у межах рамки, з відступами
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for (x, y) in ((3, 3), (9, 4), (5, 9)):
        lay, dd = new()
        dd.polygon([(x + 1, y), (x + 2, y + 1), (x + 2, y + 4), (x + 1, y + 5), (x, y + 4), (x, y + 1)], fill=C('#2a2620'))
        for k in range(1, 5):
            px(lay, x + 1, y + k, '#e8e0d0')
        im.alpha_composite(polish(lay))
    return im


@icon
def tobacco():
    im, d = new()
    d.polygon([(8, 0), (13, 4), (14, 9), (9, 15), (4, 11), (3, 5)], fill=C('#a8742e'))
    d.line([(8, 1), (9, 14)], fill=C('#d8a858'))
    for k in range(3, 13, 3):
        d.line([(8, k), (4, k + 2)], fill=C('#8a5a20'))
        d.line([(9, k), (13, k + 2)], fill=C('#8a5a20'))
    pts(im, [(5, 6), (11, 10)], '#6a4418')
    return polish(im)


@icon
def taranya():
    im, d = new()
    d.ellipse((2, 4, 13, 12), fill=C('#b8924e'))
    d.polygon([(12, 8), (15, 4), (15, 12)], fill=C('#8a6a32'))
    d.polygon([(5, 4), (9, 1), (10, 5)], fill=C('#9a7a3e'))
    d.polygon([(6, 11), (9, 14), (9, 11)], fill=C('#9a7a3e'))
    d.line([(3, 9), (12, 9)], fill=C('#e0c888'))
    d.line([(4, 10), (11, 10)], fill=C('#d8bc78'))
    for x in range(5, 12, 2):
        px(im, x, 6, '#9a7438')
        px(im, x + 1, 7, '#a8844a')
    pts(im, [(4, 6)], '#101010')
    pts(im, [(2, 7), (2, 8)], '#8a6a32')
    pts(im, [(0, 2), (1, 3), (2, 4)], '#d8ccb0')
    return polish(im)


@icon
def peretertyy():
    im, d = new()
    d.ellipse((1, 7, 14, 15), fill=C('#7a4a26'))
    d.ellipse((2, 7, 13, 11), fill=C('#5e3a1a'))
    d.ellipse((3, 6, 12, 10), fill=C('#8a7458'))
    r = random.Random(11)
    for _ in range(14):
        px(im, r.randint(4, 11), r.randint(6, 9), r.choice(['#6a5640', '#a89070', '#c8b090']))
    d.ellipse((8, 1, 14, 5), fill=C('#a83a2a'))
    d.rectangle((10, 4, 12, 7), fill=C('#e8dcc0'))
    pts(im, [(9, 2), (12, 2)], '#f0e8d8')
    return polish(im)


@icon
def wreath():
    im, d = new()
    d.ellipse((1, 1, 14, 12), outline=C('#3e7a2a'), width=3)
    cols = ['#c8282a', '#f2c31a', '#4a74e0', '#f8f8f0', '#c8282a', '#e86aa0', '#f2c31a', '#4a74e0']
    for k in range(8):
        a = k / 8 * math.tau
        x, y = round(7.5 + math.cos(a) * 5.5), round(6.5 + math.sin(a) * 4.8)
        pts(im, [(x, y), (x + 1, y), (x, y + 1)], cols[k])
        px(im, x, y, shade(C(cols[k]), 1.2))
    for x, c in ((5, '#c8282a'), (7, '#4a74e0'), (9, '#f2c31a'), (11, '#3e7a2a')):
        d.line([(x, 11), (x - 1 + (x % 3), 15)], fill=C(c))
    return polish(im)


# ------------------------------------------------------------------ взуття
def lapot_base(worn=False):
    im, d = new()
    d.polygon([(1, 10), (3, 7), (9, 7), (12, 5), (15, 7), (15, 12), (2, 14)], fill=C('#c8a868'))
    for x in range(2, 15, 2):
        d.line([(x, 8), (x + 1, 13)], fill=C('#9a7a42'))
    for y in (9, 11):
        d.line([(2, y), (15, y - 1)], fill=C('#a8884a'))
    d.line([(10, 6), (14, 3)], fill=C('#d8c8a0'))
    if worn:
        pts(im, [(6, 11), (7, 11), (6, 12), (11, 10), (12, 10)], (0, 0, 0, 0))
        pts(im, [(3, 13), (14, 11)], '#7a6038')
    return im


@icon
def old_lapot():
    return polish(lapot_base(True))


@icon
def domovyk_lapot():
    im = lapot_base()
    d = ImageDraw.Draw(im)
    d.ellipse((4, 1, 10, 8), fill=C('#8a6a4a'))
    d.polygon([(4, 5), (10, 5), (9, 10), (5, 10)], fill=C('#e8e2d4'))
    pts(im, [(5, 4), (8, 4)], '#101010')
    pts(im, [(6, 5), (7, 5)], '#c88a6a')
    d.polygon([(3, 2), (7, 0), (11, 2)], fill=C('#a8302a'))
    return polish(im)


# ------------------------------------------------------------------ музика
@icon
def kobza():
    im, d = new()
    d.ellipse((1, 6, 10, 15), fill=C('#c88a4a'))
    d.ellipse((3, 8, 8, 13), fill=C('#d8a060'))
    d.ellipse((4, 9, 7, 12), fill=C('#3a2410'))
    diag(im, 8, 7, 13, 2, ['#7a4a22', '#5e3416'], 2)
    d.rectangle((13, 0, 15, 2), fill=C('#5e3416'))
    pts(im, [(13, 1), (15, 0)], '#e8dcc0')
    for k in range(3):
        d.line([(4 + k, 13), (12 + k // 2, 3)], fill=C('#e8e8e8'))
    return polish(im)


@icon
def skrypka():
    im, d = new()
    d.ellipse((1, 6, 8, 11), fill=C('#a8501e'))
    d.ellipse((3, 9, 10, 15), fill=C('#a8501e'))
    d.rectangle((4, 9, 6, 10), fill=C('#a8501e'))
    pts(im, [(4, 8), (7, 12)], '#2a1408')
    diag(im, 7, 7, 12, 2, ['#2a1a10', '#1a1008'], 2)
    d.ellipse((12, 0, 15, 3), fill=C('#7a3a12'))
    d.line([(1, 2), (14, 13)], fill=C('#d8c8a0'))
    d.line([(0, 1), (1, 3)], fill=C('#5e3416'))
    return polish(im)


@icon
def lira():
    im, d = new()
    d.ellipse((1, 4, 12, 13), fill=C('#c89a5a'))
    d.rectangle((4, 6, 9, 11), fill=C('#8a5a2a'))
    for x in range(5, 9):
        px(im, x, 7, '#f0e6cc')
        px(im, x, 9, '#f0e6cc')
    d.rectangle((11, 7, 14, 9), fill=C('#8a5a2a'))
    d.line([(14, 8), (14, 13)], fill=C('#5c5c62'))
    d.line([(14, 13), (12, 14)], fill=C('#5c5c62'))
    pts(im, [(11, 14), (12, 15)], '#5e3416')
    d.ellipse((0, 7, 3, 10), fill=C('#5e3416'))
    return polish(im)


@icon
def trembita():
    im, d = new()
    for i in range(14):
        x, y = 1 + i, 14 - i
        w = 1 if i > 8 else 2 if i > 3 else 3
        for k in range(w):
            px(im, x + k, y, '#e8e2d0' if (i // 2) % 2 else '#c8b896')
            px(im, x, y - k, '#e8e2d0' if (i // 2) % 2 else '#c8b896')
    d.ellipse((0, 11, 5, 16), fill=C('#d8ccb0'))
    d.ellipse((1, 12, 3, 14), fill=C('#3a2410'))
    pts(im, [(14, 1), (15, 0)], '#5e3416')
    for i in (4, 8, 12):
        px(im, 1 + i, 14 - i, '#5a4a32')
    return polish(im)


# ------------------------------------------------------------------ хатинки на ніжках
def hut(roof, wall, legs=2, wide=6, moss=False, eye=False):
    im, d = new()
    cx = 8
    top = 2
    d.polygon([(cx - wide - 1, top + 5), (cx, top), (cx + wide + 1, top + 5)], fill=C(roof))
    d.rectangle((cx - wide, top + 5, cx + wide, top + 10), fill=C(wall))
    for y in range(top + 6, top + 11, 2):
        d.line([(cx - wide, y), (cx + wide, y)], fill=shade(C(wall), 0.8))
    d.rectangle((cx - 2, top + 6, cx + 1, top + 9), fill=C('#e8c060') if eye else C('#3a2410'))
    if eye:
        pts(im, [(cx - 1, top + 7), (cx, top + 8)], '#a8201a')
    xs = [cx - 3, cx + 2] if legs == 2 else [cx - 5, cx - 2, cx + 1, cx + 4]
    for x in xs:
        d.line([(x, top + 11), (x, 13)], fill=C('#d8a030'))
        pts(im, [(x - 1, 14), (x, 14), (x + 1, 14), (x - 2, 15), (x + 2, 15)], '#c88a20')
        px(im, x, 12, '#b07818')
    if moss:
        for (x, y) in ((cx - 4, top + 3), (cx + 3, top + 4), (cx, top + 1), (cx - 6, top + 5)):
            pts(im, [(x, y), (x + 1, y)], '#5a8a2a')
    return polish(im)


@icon
def hut_small():
    return hut('#c8a650', '#8a5a2e', 2, 4)


@icon
def hut_medium():
    return hut('#b8963e', '#7a4e28', 2, 5)


@icon
def hut_large():
    return hut('#a8863a', '#6e4424', 4, 7)


@icon
def hut_boss():
    return hut('#4a5a2a', '#3a2e22', 2, 6, moss=True, eye=True)


# ------------------------------------------------------------------ віл
@icon
def ox():
    im, d = new()
    d.polygon([(1, 2), (3, 4), (5, 4), (4, 6), (1, 4)], fill=C('#e8e0c8'))
    d.polygon([(14, 2), (12, 4), (10, 4), (11, 6), (14, 4)], fill=C('#e8e0c8'))
    pts(im, [(0, 1), (15, 1)], '#3a3028')
    d.ellipse((3, 4, 12, 13), fill=C('#b8b4aa'))
    d.rectangle((5, 10, 10, 15), fill=C('#c8c2b6'))
    d.rectangle((5, 12, 10, 15), fill=C('#4a3e3a'))
    pts(im, [(6, 13), (9, 13)], '#1a1414')
    pts(im, [(5, 7), (10, 7)], '#101010')
    pts(im, [(6, 7), (9, 7)], '#f0f0f0')
    d.rectangle((2, 5, 3, 7), fill=C('#9a968c'))
    d.rectangle((12, 5, 13, 7), fill=C('#9a968c'))
    d.line([(7, 4), (8, 4)], fill=C('#8a8478'))
    return polish(im)


# ------------------------------------------------------------------ ключ від кімнати в корчмі
@icon
def inn_key():
    im, d = new()
    # кільце-вушко
    d.ellipse((1, 1, 7, 7), outline=C('#8a8a92'), width=2)
    pts(im, [(2, 2), (3, 1)], '#d8d8e0')
    # стрижень по діагоналі
    for k in range(6, 14):
        px(im, k, k, '#9a9aa2')
        px(im, k + 1, k, '#6a6a72')
    pts(im, [(6, 6), (7, 7), (8, 8)], '#c8c8d0')
    # борідка
    d.rectangle((11, 13, 12, 15), fill=C('#8a8a92'))
    d.rectangle((13, 11, 15, 12), fill=C('#8a8a92'))
    px(im, 14, 13, '#7a7a82')
    # дерев'яна бирка з номером на мотузку
    d.line([(6, 4), (9, 3)], fill=C('#c8a868'))
    d.rectangle((9, 0, 15, 5), fill=C('#a8763a'))
    d.line([(9, 0), (15, 0)], fill=C('#c8945a'))
    pts(im, [(11, 2), (12, 1), (12, 2), (12, 3), (11, 4), (12, 4), (13, 4)], '#3a2210')
    return polish(im)


# ------------------------------------------------------------------ вила: кований триріг на ясеновому держаку
@icon
def vyla():
    im, d = new()
    # держак: потертий ясен, темніший донизу від рук
    diag(im, 0, 14, 7, 7, ['#d8b07a', '#a87a48', '#7a5430'], 2)
    pts(im, [(0, 14), (1, 14), (1, 13)], '#5e3e22')
    pts(im, [(3, 11), (4, 10)], '#c09060')
    # залізна втулка й поперечка (поперек держака)
    pts(im, [(8, 7), (9, 7), (8, 6)], '#55555e')
    pts(im, [(6, 4), (7, 5), (8, 6), (9, 7), (10, 8), (11, 9), (12, 10)], '#7a7a84')
    # три роги з проміжками, загострені й світлі на кінцях
    for (x, y, n) in ((6, 4, 4), (9, 7, 5), (12, 10, 3)):
        for k in range(1, n + 1):
            px(im, x + k, y - k, '#a4a4b0' if k < n else '#e4e4ee')
    return polish(im)



# ------------------------------------------------------------------ свячена вода: пляшечка з корком, на шийці стрічка, на склі хрестик
@icon
def svyachena_voda():
    im, d = new()
    # корок і шийка
    d.rectangle((7, 1, 8, 2), fill=C('#a87a48'))
    px(im, 7, 1, '#c89a62')
    d.rectangle((7, 3, 8, 5), fill=C('#cfe4ee', 200))
    # вишита стрічка на шийці
    pts(im, [(6, 4), (7, 4), (8, 4), (9, 4)], '#c8302a')
    pts(im, [(9, 5), (10, 6)], '#a8221e')
    # тіло пляшки: скло, вода світло-блакитна
    d.ellipse((3, 5, 12, 14), fill=C('#d8eef6', 210))
    d.ellipse((4, 7, 11, 14), fill=C('#7cc0e8', 235))
    d.line([(4, 9), (11, 9)], fill=C('#a8dcf6', 240))
    # блиск на склі
    pts(im, [(5, 7), (5, 8), (6, 6)], '#ffffff')
    # хрестик
    pts(im, [(8, 9), (8, 10), (8, 11), (8, 12), (7, 10), (9, 10)], '#f4d870')
    return polish(im, edge=0.5)


def main():
    os.makedirs(OUT, exist_ok=True)
    # старі іконки, які гравцеві подобались більше (віник, люлька, цвілий хліб, кисле молоко, перетертий гриб) — лишаються як були
    keep = os.path.join(HERE, 'old_icons')
    kept = {n[:-4] for n in os.listdir(keep)} if os.path.isdir(keep) else set()
    for n in kept:
        Image.open(os.path.join(keep, n + '.png')).save(os.path.join(OUT, n + '.png'))
    for name, f in ICONS.items():
        if name not in kept:
            f().save(os.path.join(OUT, name + '.png'))
    print('icons', len(ICONS))


if __name__ == '__main__':
    main()
