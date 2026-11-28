# Храмові ікони 32x32 для HolyIconBlock: малюються кодом (лики, німби, складки, асист, написи), а не сіткою.
# Імпортує city_market_gen.py: paint(name) -> Image 32x32. Окремо: python blockbench/holy_icons32.py out.png — аркуш.
import random, sys
from PIL import Image, ImageDraw

GOLD = (212, 168, 70); GL = (246, 214, 120); GD = (156, 108, 40); GDD = (100, 64, 22)
SK = (210, 158, 106); SKD = (146, 94, 58); SKL = (240, 204, 156); LINE = (54, 32, 22); MOUTH = (172, 70, 52)
WH = (238, 234, 222); WHD = (184, 180, 168)
RED = (172, 42, 32); REDD = (104, 22, 20); REDL = (212, 84, 60)
BLU = (40, 66, 138); BLUD = (20, 30, 78); BLUL = (88, 122, 188)
GRN = (58, 112, 66); GRND = (26, 60, 36); GRNL = (108, 160, 100)
OCH = (200, 144, 58); OCHD = (134, 88, 34); OCHL = (232, 188, 96)
CHE = (118, 38, 46); CHED = (70, 20, 28); CHEL = (160, 68, 72)
BRN = (98, 60, 30); BRND = (56, 34, 18)
GRY = (210, 206, 196); GRYD = (148, 144, 136)
BLK = (28, 22, 22)
STEEL = (170, 176, 188); STEELD = (106, 112, 126)


class C:
    def __init__(s, bg=GOLD):
        s.im = Image.new('RGB', (32, 32), bg)
        s.d = ImageDraw.Draw(s.im)
        s.bg = bg
        if bg == GOLD:  # сусальне золото: дрібне мерехтіння
            for y in range(32):
                for x in range(32):
                    k = (x * 7 + y * 3) % 11
                    if k == 0:
                        s.p(x, y, GL)
                    elif k == 5 and (x + y) % 2:
                        s.p(x, y, (198, 154, 62))

    def p(s, x, y, c):
        if 0 <= x < 32 and 0 <= y < 32:
            s.im.putpixel((int(x), int(y)), c)

    def g(s, x, y):
        return s.im.getpixel((x, y)) if 0 <= x < 32 and 0 <= y < 32 else None

    def r(s, x0, y0, x1, y1, c):
        s.d.rectangle([x0, y0, x1, y1], fill=c)

    def e(s, x0, y0, x1, y1, c, outline=None):
        s.d.ellipse([x0, y0, x1, y1], fill=c, outline=outline)

    def poly(s, pts, c, outline=None):
        s.d.polygon(pts, fill=c, outline=outline)

    def line(s, pts, c, w=1):
        s.d.line(pts, fill=c, width=w)

    def rows(s, x, y, rows, pal):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != '.' and ch != ' ':
                    s.p(x + i, y + j, pal[ch])

    def folds(s, box, col, dk, lt=None, step=4, slope=1):
        """Складки: темні (і світлі) похилі лінії лише по пікселях кольору col."""
        x0, y0, x1, y1 = box
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if s.g(x, y) != col:
                    continue
                k = (x + y * slope) % step
                if k == 0:
                    s.p(x, y, dk)
                elif lt and k == step // 2 and (x * 3 + y) % 4 == 0:
                    s.p(x, y, lt)

    def outline(s, cols, c=LINE, box=(3, 3, 28, 28)):
        """Обвести контуром області заданих кольорів (там, де межують із тлом)."""
        x0, y0, x1, y1 = box
        src = s.im.copy()
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                v = src.getpixel((x, y))
                if v in cols:
                    continue
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if 0 <= x + dx < 32 and 0 <= y + dy < 32 and src.getpixel((x + dx, y + dy)) in cols and v in (s.bg, GL, (198, 154, 62)):
                        s.p(x, y, c)
                        break


# ---------------------------------------------------------------- деталі
GLYPH = {
    'I': ['#', '#', '#', '#', '#'], 'C': ['###', '#..', '#..', '#..', '###'], 'X': ['#.#', '#.#', '.#.', '#.#', '#.#'],
    'M': ['#...#', '##.##', '#.#.#', '#...#', '#...#'], 'P': ['##.', '#.#', '##.', '#..', '#..'], 'O': ['###', '#.#', '###', '#.#', '###'],
    'Y': ['#.#', '#.#', '.#.', '.#.', '.#.'], 'A': ['.#.', '#.#', '###', '#.#', '#.#'], 'N': ['#..#', '##.#', '#.##', '#..#', '#..#'],
    'K': ['#.#', '##.', '#..', '##.', '#.#'], 'L': ['#..', '#..', '#..', '#..', '###'], 'S': ['###', '#..', '###', '..#', '###'],
    'E': ['###', '#..', '##.', '#..', '###'], 'T': ['###', '.#.', '.#.', '.#.', '.#.'], 'H': ['#.#', '#.#', '###', '#.#', '#.#'],
}


def text(c, x, y, word, col=REDD):
    """Напис кирилично-грецьким шрифтом 5 px заввишки з титлом над ним."""
    cx = x
    for ch in word:
        gl = GLYPH[ch]
        for j, row in enumerate(gl):
            for i, v in enumerate(row):
                if v == '#':
                    c.p(cx + i, y + j, col)
        cx += len(gl[0]) + 1
    if cx - x > 3:  # титло над скороченням
        for i in range(x + 1, cx - 2):
            c.p(i, y - 1, col)


def halo(c, cx, cy, r, cross=False):
    c.e(cx - r, cy - r, cx + r, cy + r, GL, outline=GDD)
    c.e(cx - r + 1, cy - r + 1, cx + r - 1, cy + r - 1, None, outline=GD)
    if cross:
        for (x0, y0, x1, y1) in ((cx - 1, cy - r + 1, cx + 1, cy - r + 3), (cx - r + 1, cy - 1, cx - r + 3, cy + 1), (cx + r - 3, cy - 1, cx + r - 1, cy + 1)):
            c.r(x0, y0, x1, y1, RED)
            c.line([(x0, y0), (x1, y0)], REDL)


FACE = [
    '.sllls.',
    'slllssd',
    'kksllkk',
    'wesnsew',
    'sssnssd',
    'slsNssd',
    'sllllsd',
    '.smmms.',
    '..sss..',
]
FACE_F = [  # жіночий: вужче підборіддя, м'якші брови
    '.sllls.',
    'slllssd',
    '.kslk.d',
    'wesnsew',
    'sssnssd',
    'slsNssd',
    '.slllsd',
    '..sms..',
    '...s...',
]


def face(c, cx, y, hair=BRN, beard=None, bcol=None, female=False, bald=False, long_hair=False, curly=False, veiled=False):
    """Лик: cx — середня колонка (ніс), y — верх чола. Борода: None, 'short', 'round', 'long', 'fork'."""
    hd = tuple(max(0, v - 34) for v in hair)
    if not veiled:
        if bald:
            c.e(cx - 4, y - 1, cx + 4, y + 6, hair)
            c.r(cx - 2, y - 1, cx + 2, y + 1, SKL)  # лисина
            c.p(cx, y - 1, hair)  # чубчик святителя
        else:
            c.e(cx - 4, y - 3, cx + 4, y + 6, hair)
            if curly:
                for i in range(-4, 5, 2):
                    c.p(cx + i, y - 2 + (i % 4 == 0), hd)
            else:
                c.line([(cx, y - 2), (cx, y - 1)], hd)  # проділ
        if long_hair:
            c.r(cx - 5, y + 2, cx - 4, y + 11, hair)
            c.r(cx + 4, y + 2, cx + 5, y + 11, hair)
            c.line([(cx - 5, y + 4), (cx - 5, y + 11)], hd)
            c.line([(cx + 5, y + 4), (cx + 5, y + 11)], hd)
    pal = {'s': SK, 'l': SKL, 'd': SKD, 'k': LINE, 'w': WH, 'e': BLK, 'n': SKL, 'N': SKD, 'm': MOUTH}
    c.rows(cx - 3, y, FACE_F if female else FACE, pal)
    if beard:
        b = bcol or hair
        bd = tuple(max(0, v - 36) for v in b)
        if beard == 'short':
            c.poly([(cx - 3, y + 5), (cx + 3, y + 5), (cx + 3, y + 8), (cx + 1, y + 10), (cx - 1, y + 10), (cx - 3, y + 8)], b)
        elif beard == 'round':
            c.e(cx - 4, y + 4, cx + 4, y + 11, b)
        elif beard == 'long':
            c.poly([(cx - 3, y + 5), (cx + 3, y + 5), (cx + 3, y + 9), (cx + 1, y + 14), (cx - 1, y + 14), (cx - 3, y + 9)], b)
        elif beard == 'fork':
            c.poly([(cx - 3, y + 5), (cx + 3, y + 5), (cx + 3, y + 8), (cx + 1, y + 11), (cx, y + 10), (cx - 1, y + 11), (cx - 3, y + 8)], b)
        for yy in range(y + 7, y + 15):
            for xx in range(cx - 4, cx + 5):
                if c.g(xx, yy) == b and (xx + yy) % 3 == 0:
                    c.p(xx, yy, bd)
        c.rows(cx - 1, y + 6, ['mmm'], pal)  # уста поверх бороди
        c.p(cx - 2, y + 5, b)
        c.p(cx + 2, y + 5, b)


def bust(c, cx, y, robe, mantle, wide=11, clavus=None, mantle_side=1):
    """Погруддя: хітон і гіматій (плащ через плече), складки й асист."""
    rd, rl = robe
    md, ml = mantle
    base, mb = rd[0], md[0]
    c.poly([(cx - 3, y), (cx + 3, y), (cx + wide - 1, y + 5), (cx + wide, 28), (cx - wide, 28), (cx - wide + 1, y + 5)], base)
    c.r(cx - 1, y - 1, cx + 1, y, SKD)  # шия
    c.poly([(cx - 2, y), (cx + 2, y), (cx, y + 2)], rd[1])  # виріз
    if clavus:
        c.line([(cx + 3 * mantle_side * -1, y + 1), (cx + 4 * -mantle_side, 28)], clavus, 2)
    s = mantle_side
    c.poly([(cx + s * 1, y + 1), (cx + s * (wide - 1), y + 5), (cx + s * wide, 28), (cx - s * 3, 28), (cx - s * 7, y + 10), (cx - s * 2, y + 4)], mb)
    c.folds((cx - wide, y, cx + wide, 28), base, rd[1], rl, 5, 1)
    c.folds((cx - wide, y, cx + wide, 28), mb, md[1], ml, 4, -1 * s)
    c.outline([base, rd[1], rl, mb, md[1], ml])


def blessing(c, x, y):
    c.rows(x, y, ['s.s.', 'sss.', 'ssss', 'dsss', '.dd.'], {'s': SK, 'd': SKD})
    c.p(x + 1, y + 1, SKD)


def gospel(c, x, y, w=6, h=8, cover=RED):
    c.r(x, y, x + w - 1, y + h - 1, GOLD)
    c.r(x + 1, y + 1, x + w - 2, y + h - 2, cover)
    c.r(x + w // 2 - 1, y + h // 2 - 1, x + w // 2, y + h // 2, GL)  # середник
    for (i, k) in ((x + 1, y + 1), (x + w - 2, y + 1), (x + 1, y + h - 2), (x + w - 2, y + h - 2)):
        c.p(i, k, BLUL)  # самоцвіти
    c.line([(x + w - 1, y + 1), (x + w - 1, y + h - 1)], WHD)  # обріз сторінок
    c.line([(x, y), (x + w - 1, y)], GL)


def small(c, cx, y, robe, mantle, hair=BRN, nimb=True, wings=None, h=14, beard=False, female=False, veil=None, cross=False):
    """Мала постать на сцені: голова 4 px, німб, хітон і плащ, крила."""
    if wings:
        w, wd = wings
        c.poly([(cx, y + 4), (cx - 6, y - 1), (cx - 7, y + 3), (cx - 4, y + 10)], w)
        c.poly([(cx + 1, y + 4), (cx + 7, y - 1), (cx + 8, y + 3), (cx + 5, y + 10)], w)
        for i in range(4):
            c.p(cx - 5 + i, y + 1 + i * 2, wd)
            c.p(cx + 6 - i, y + 1 + i * 2, wd)
    if nimb:
        halo(c, cx, y + 1, 3, cross)
    if veil:
        c.e(cx - 2, y - 1, cx + 3, y + 5, veil)
    else:
        c.e(cx - 2, y - 1, cx + 3, y + 3, hair)
    c.rows(cx - 1, y + 1, ['slls', 'sess', 'ssdd' if not beard else 'hhhh'],
           {'s': SK, 'l': SKL, 'e': BLK, 'd': SKD, 'h': hair})
    rb, rd = robe
    mb, md = mantle
    c.poly([(cx - 1, y + 4), (cx + 2, y + 4), (cx + 4, y + h), (cx - 3, y + h)], rb)
    c.poly([(cx + 2, y + 4), (cx + 3, y + 5), (cx + 4, y + h - 3), (cx - 3, y + h - 2), (cx - 1, y + 7)], mb)
    c.folds((cx - 4, y + 4, cx + 5, y + h), rb, rd, None, 3, 1)
    c.folds((cx - 4, y + 4, cx + 5, y + h), mb, md, None, 3, -1)
    c.r(cx - 2, y + h + 1, cx - 1, y + h + 1, BLK)
    c.r(cx + 2, y + h + 1, cx + 3, y + h + 1, BLK)


def ground(c, y, col=GRN, dk=GRND, hills=True):
    for x in range(3, 29):
        top = y - (2 if hills and (x // 4) % 3 == 1 else 0) - (1 if hills and (x // 3) % 4 == 2 else 0)
        for yy in range(top, 29):
            c.p(x, yy, dk if (x + yy) % 4 == 0 or yy == top else col)


def frame(c):
    """Різьблена позолочена рамка 2 px і тонка червона облямівка поля (луза)."""
    for i in range(32):
        c.p(i, 0, GL); c.p(0, i, GL)
        c.p(i, 31, GDD); c.p(31, i, GDD)
        c.p(i, 1, GOLD if i % 3 else GD); c.p(1, i, GOLD if i % 3 else GD)
        c.p(i, 30, GD if i % 3 else GDD); c.p(30, i, GD if i % 3 else GDD)
        if 2 <= i <= 29:
            c.p(i, 2, REDD); c.p(2, i, REDD); c.p(i, 29, REDD); c.p(29, i, REDD)
    for (x, y) in ((0, 0), (31, 0), (0, 31), (31, 31)):
        c.p(x, y, GD)
    for (x, y) in ((1, 1), (30, 1), (1, 30), (30, 30)):
        c.p(x, y, GL)


# ---------------------------------------------------------------- сюжети
def pantocrator():
    c = C()
    halo(c, 15, 11, 8, True)
    bust(c, 15, 17, ((RED, REDD), REDL), ((BLU, BLUD), BLUL), clavus=GOLD)
    face(c, 15, 6, BRN, 'fork', long_hair=True)
    blessing(c, 6, 19)
    gospel(c, 19, 18, 7, 9)
    text(c, 4, 5, 'IC'); text(c, 23, 5, 'XC')
    return c


def hodegetria():
    c = C()
    halo(c, 13, 11, 8)
    # мафорій покриває голову й плечі, з-під нього — синій чепець
    c.poly([(13, 2), (20, 6), (22, 14), (26, 20), (27, 28), (1, 28), (2, 20), (5, 13), (7, 5)], CHE)
    c.e(8, 4, 18, 16, CHE)
    c.r(10, 6, 16, 7, BLU)
    face(c, 13, 7, female=True, veiled=True)
    c.folds((3, 14, 28, 28), CHE, CHED, CHEL, 4, -1)
    c.outline([CHE, CHED, CHEL])
    for (x, y) in ((13, 4), (7, 18), (22, 18)):  # три зірки дівства
        c.p(x, y, GL); c.p(x - 1, y, GOLD); c.p(x + 1, y, GOLD); c.p(x, y - 1, GOLD); c.p(x, y + 1, GOLD)
    c.r(8, 3, 18, 3, GOLD)  # кайма
    # Дитя на лівиці Матері
    halo(c, 21, 15, 3, True)
    c.e(19, 13, 23, 17, BRN)
    c.rows(20, 14, ['slls', 'sess', 'ssss'], {'s': SK, 'l': SKL, 'e': BLK})
    c.poly([(19, 18), (23, 18), (25, 26), (18, 26)], OCH)
    c.folds((17, 18, 26, 26), OCH, OCHD, OCHL, 3, 1)
    for (x, y) in ((20, 20), (22, 22), (21, 24)):
        c.p(x, y, GL)  # асист
    blessing(c, 17, 19)
    c.rows(10, 21, ['ssss', 'sssd', '.dd.'], {'s': SK, 'd': SKD})  # рука, що вказує на Дитя
    text(c, 3, 5, 'MP'); text(c, 22, 5, 'OY')
    return c


def nicholas():
    c = C()
    halo(c, 15, 11, 8)
    # фелонь у хрестах і білий омофор
    c.poly([(12, 17), (18, 17), (26, 22), (27, 28), (3, 28), (4, 22)], CHE)
    for y in range(20, 29, 3):
        for x in range(4 + (y % 2) * 2, 28, 4):
            if c.g(x, y) == CHE:
                c.p(x, y, GOLD); c.p(x - 1, y, GD); c.p(x + 1, y, GD); c.p(x, y - 1, GD)
    c.poly([(10, 17), (20, 17), (24, 21), (18, 22), (18, 28), (12, 28), (12, 22), (6, 21)], WH)
    for (x, y) in ((8, 20), (22, 20), (15, 24)):
        c.r(x - 1, y, x + 1, y, BLK); c.r(x, y - 1, x, y + 1, BLK)
    c.folds((4, 17, 27, 28), CHE, CHED, CHEL, 4, 1)
    c.outline([CHE, CHED, CHEL, WH, BLK, GOLD, GD])
    face(c, 15, 6, GRY, 'round', GRY, bald=True)
    blessing(c, 5, 22)
    gospel(c, 20, 21, 6, 7)
    # Христос і Богородиця в медальйонах (видіння Нікейського собору)
    for (x, col, cr) in ((5, BLU, True), (26, CHE, False)):
        c.e(x - 2, 4, x + 2, 8, GL, outline=GD)
        c.rows(x - 1, 5, ['hhh', 'shs' if not cr else 'sss', 'sss'], {'s': SK, 'h': col if not cr else BRN})
        c.p(x, 8, col)
    return c


def george():
    c = C(RED)  # новгородське червоне тло
    for x in range(3, 29):
        for y in range(3, 29):
            if (x * 5 + y * 3) % 13 == 0:
                c.p(x, y, REDL if (x + y) % 2 else REDD)
    ground(c, 25, (60, 52, 40), BLK, False)
    # змій
    c.poly([(3, 26), (8, 23), (12, 25), (9, 28), (3, 28)], GRN)
    c.e(4, 21, 9, 25, GRN)
    c.rows(4, 21, ['.ee..', 'e..rr'], {'e': GRND, 'r': RED})
    c.folds((3, 21, 12, 28), GRN, GRND, GRNL, 2, 1)
    # кінь білий, біжить ліворуч
    c.e(10, 14, 22, 20, WH)
    c.poly([(11, 15), (9, 10), (6, 10), (6, 12), (9, 14), (10, 17)], WH)  # шия й голова
    c.p(7, 11, BLK)
    for (x0, x1) in ((11, 9), (13, 13), (19, 20), (21, 24)):
        c.line([(x0, 19), (x1, 25)], WH, 1)
        c.p(x1, 25, BLK)
    c.line([(22, 15), (26, 19), (27, 23)], WHD, 1)  # хвіст
    c.line([(10, 10), (12, 13)], WHD)  # грива
    c.folds((6, 10, 24, 25), WH, WHD, None, 5, 1)
    c.outline([WH, WHD], BLK)
    # вершник: червоний плащ майорить, обладунок
    c.poly([(17, 7), (25, 5), (27, 9), (20, 12)], REDL)
    c.line([(18, 7), (25, 6)], REDD)
    c.r(15, 9, 18, 14, STEEL)
    c.folds((15, 9, 18, 14), STEEL, STEELD, None, 2, 1)
    c.line([(17, 14), (19, 17)], STEELD, 2)  # нога
    halo(c, 16, 6, 3)
    c.e(14, 4, 18, 8, BRN)
    c.rows(15, 5, ['sls', 'ses', 'sss'], {'s': SK, 'l': SKL, 'e': BLK})
    c.line([(20, 10), (5, 24)], OCHD)  # спис у пащу змія
    c.line([(20, 9), (5, 23)], OCHL)
    c.line([(21, 8), (23, 6)], WH)
    c.r(13, 10, 14, 13, RED)  # щит
    text(c, 4, 4, 'C')
    return c


def michael():
    c = C()
    # крила
    for s in (-1, 1):
        c.poly([(15, 14), (15 + s * 12, 4), (15 + s * 13, 12), (15 + s * 10, 26), (15 + s * 4, 22)], OCH)
        for i in range(6):
            c.line([(15 + s * (4 + i * 1.5), 14 + i), (15 + s * (6 + i * 1.5), 22 + i // 2)], OCHD)
        for i in range(5):
            c.p(15 + s * (7 + i), 7 + i, OCHL)
    c.outline([OCH, OCHD, OCHL])
    halo(c, 15, 10, 7)
    # обладунок, червоний плащ, меч угору
    c.poly([(12, 16), (18, 16), (23, 21), (24, 28), (6, 28), (7, 21)], STEEL)
    for y in range(18, 29, 2):
        for x in range(7, 24, 2):
            if c.g(x, y) == STEEL:
                c.p(x + (y // 2) % 2, y, STEELD)
    c.poly([(18, 16), (23, 20), (26, 28), (17, 28), (19, 22)], RED)
    c.folds((16, 16, 27, 28), RED, REDD, REDL, 3, -1)
    c.r(11, 21, 19, 22, GOLD)  # пояс
    c.outline([STEEL, STEELD, RED, REDD, REDL, GOLD])
    face(c, 15, 6, OCHD, None, curly=True)
    c.line([(11, 6), (19, 6)], WH)  # торока
    c.p(10, 7, WH); c.p(20, 7, WH)
    # меч у правиці, сфера в лівиці
    c.line([(6, 22), (6, 6)], WH)
    c.line([(7, 22), (7, 7)], STEELD)
    c.r(4, 22, 9, 22, GOLD)
    c.r(5, 23, 8, 25, SK)
    c.e(21, 21, 25, 25, BLUL, outline=GD)
    c.p(23, 23, GL)
    text(c, 23, 4, 'M')
    return c


def trinity():
    c = C()
    # тло: палата ліворуч, дуб Мамврійський посередині, гора праворуч
    c.r(3, 4, 7, 15, OCHL); c.r(4, 3, 6, 3, OCHL); c.r(4, 6, 6, 9, OCHD)
    c.e(12, 2, 19, 8, GRN); c.line([(15, 8), (15, 11)], BRND)
    c.poly([(23, 15), (26, 4), (28, 6), (28, 15)], OCHD)
    # стіл із чашею
    c.r(5, 21, 26, 23, WH); c.line([(5, 21), (26, 21)], GL); c.r(6, 24, 25, 28, OCHL)
    c.r(9, 25, 12, 27, BLK); c.r(19, 25, 22, 27, BLK)
    c.e(14, 18, 17, 21, GOLD, outline=GD)
    for (cx, robe, mantle) in ((7, (BLU, BLUD), (OCH, OCHD)), (15, (CHE, CHED), (BLU, BLUD)), (23, (BLU, BLUD), (GRN, GRND))):
        small(c, cx, 9, robe, mantle, OCHD, wings=(OCHL, OCHD), h=11)
        c.line([(cx + 3, 9), (cx + 4, 20)], GD)  # жезл мандрівника
    return c


def crucifixion():
    c = C()
    ground(c, 25, OCHD, BRND)
    c.e(14, 25, 17, 28, BLK); c.p(15, 27, WH)  # печера Голгофи з черепом Адама
    c.r(14, 3, 17, 25, BRN); c.r(5, 8, 26, 10, BRN)
    c.line([(15, 3), (15, 25)], BRND); c.line([(5, 9), (26, 9)], BRND)
    c.r(12, 4, 19, 5, WH); c.line([(13, 4), (18, 4)], REDD)  # титло
    c.r(11, 23, 20, 23, BRND)  # підніжок навскіс
    c.p(11, 22, BRND); c.p(20, 24, BRND)
    # Розп'ятий: руки по раменах, тіло, препоясання
    halo(c, 15, 9, 3, True)
    c.r(6, 9, 25, 9, SKL); c.r(7, 10, 24, 10, SK)
    c.e(13, 6, 17, 10, BRN)
    c.rows(14, 7, ['sls', 'sds', 'hhh'], {'s': SK, 'l': SKL, 'd': SKD, 'h': BRN})
    c.poly([(13, 11), (18, 11), (17, 17), (14, 17)], SK)
    c.line([(15, 12), (15, 16)], SKD)
    c.r(13, 17, 18, 19, WH); c.p(18, 20, WH)
    c.r(14, 20, 15, 23, SK); c.r(16, 20, 17, 23, SKD)
    # Мати й Іван
    small(c, 7, 14, (BLU, BLUD), (CHE, CHED), veil=CHE, h=11)
    small(c, 24, 14, (BLU, BLUD), (GRN, GRND), OCHD, h=11)
    text(c, 4, 4, 'IC'); text(c, 22, 4, 'XC')
    return c


def nativity():
    c = C()
    # гори й чорна печера
    c.poly([(3, 28), (3, 14), (9, 6), (15, 10), (21, 5), (28, 13), (28, 28)], OCHL)
    for i in range(3, 29, 3):
        c.line([(i, 28), (i + 4, 12)], OCH)
    c.poly([(3, 14), (9, 6), (15, 10), (21, 5), (28, 13)], None, OCHD)
    c.e(8, 13, 23, 27, BLK)
    # промінь зорі з неба
    c.e(10, -6, 21, 4, BLU)
    c.line([(15, 4), (15, 14)], GL)
    c.p(15, 14, WH)
    # ясла з Дитям, віл і осел
    c.r(12, 15, 19, 18, WH); c.r(12, 18, 19, 19, GRYD)
    c.rows(13, 15, ['ss', 'ss'], {'s': SK}); c.line([(15, 16), (18, 16)], WHD)
    c.e(16, 12, 19, 15, BRN); c.p(17, 13, BLK)
    c.e(11, 12, 14, 15, GRYD); c.p(12, 13, BLK); c.p(11, 11, GRYD)
    # Мати на червоному ложі
    c.poly([(5, 21), (24, 19), (26, 23), (6, 26)], RED)
    c.folds((5, 19, 26, 26), RED, REDD, REDL, 4, 1)
    c.poly([(9, 21), (22, 19), (22, 23), (10, 24)], CHE)
    c.folds((9, 19, 22, 24), CHE, CHED, CHEL, 3, -1)
    halo(c, 8, 20, 3)
    c.e(6, 18, 10, 22, CHE)
    c.rows(7, 19, ['sls', 'ses', 'sss'], {'s': SK, 'l': SKL, 'e': BLK})
    c.outline([RED, REDD, REDL, CHE, CHED, CHEL], LINE, (3, 17, 28, 28))
    return c


def resurrection():
    c = C()
    # слава (мандорла) і Христос у білих ризах з асистом
    c.e(8, 3, 23, 24, BLUL); c.e(10, 5, 21, 22, BLU); c.e(12, 7, 19, 20, BLUD)
    for i in range(0, 360, 30):
        import math
        x = 15.5 + 7 * math.cos(math.radians(i)); y = 13.5 + 9.5 * math.sin(math.radians(i))
        c.p(round(x), round(y), GL)
    halo(c, 15, 7, 3, True)
    c.e(13, 5, 17, 9, BRN)
    c.rows(14, 6, ['sls', 'ses', 'hhh'], {'s': SK, 'l': SKL, 'e': BLK, 'h': BRN})
    c.poly([(13, 10), (18, 10), (20, 22), (11, 22)], WH)
    c.line([(12, 21), (16, 11)], GL); c.line([(19, 21), (17, 12)], GL)
    c.folds((11, 10, 20, 22), WH, WHD, None, 3, 1)
    c.line([(13, 11), (8, 15)], WH, 2); c.line([(18, 11), (23, 15)], WH, 2)
    # Адам і Єва з гробів
    c.r(3, 22, 9, 25, GRYD); c.r(22, 22, 28, 25, GRYD)
    small(c, 6, 13, (BLU, BLUD), (RED, REDD), GRY, h=9, beard=True)
    small(c, 25, 13, (BLU, BLUD), (RED, REDD), veil=RED, h=9)
    # вибиті ворота пекла хрестом над чорною безоднею
    c.r(3, 25, 28, 28, BLK)
    c.line([(9, 25), (21, 28)], BRN, 2); c.line([(21, 25), (9, 28)], BRN, 2)
    for x in (11, 15, 19):
        c.p(x, 27, GRY)
    return c


def pokrova():
    c = C()
    # храм із золотими банями
    c.r(5, 18, 26, 26, WH); c.r(5, 26, 26, 28, GRYD)
    for x in (8, 15, 22):
        c.r(x, 13, x + 2, 18, WH); c.e(x - 1, 9, x + 3, 14, GOLD, outline=GD); c.p(x + 1, 8, GD); c.p(x + 1, 7, GD)
    for x in range(7, 26, 3):
        c.r(x, 20, x, 23, BLUD)
    # Богородиця в орант, над нею червоний покров, що тримають ангели
    c.poly([(3, 7), (8, 3), (23, 3), (28, 7), (26, 10), (5, 10)], RED)
    c.folds((3, 3, 28, 10), RED, REDD, REDL, 5, 1)
    c.outline([RED, REDD, REDL])
    halo(c, 15, 10, 3)
    c.poly([(13, 12), (18, 12), (21, 24), (10, 24)], CHE)
    c.e(13, 8, 18, 14, CHE)
    c.rows(14, 10, ['sls', 'ses', 'sss'], {'s': SK, 'l': SKL, 'e': BLK})
    c.folds((10, 12, 21, 24), CHE, CHED, CHEL, 4, 1)
    c.line([(12, 14), (9, 9)], CHE, 2); c.line([(19, 14), (22, 9)], CHE, 2)  # руки в молитві
    c.p(9, 8, SK); c.p(22, 8, SK)
    c.r(8, 24, 23, 25, WH)  # хмара
    c.outline([CHE, CHED, CHEL, WH, SK], LINE, (3, 8, 28, 26))
    text(c, 3, 13, 'MP'); text(c, 24, 13, 'OY')
    return c


def baptist():
    c = C()
    halo(c, 15, 10, 7)
    # крила ангела пустелі
    for s in (-1, 1):
        c.poly([(15 + s * 3, 17), (15 + s * 13, 6), (15 + s * 13, 18), (15 + s * 8, 28)], OCHD)
        for i in range(4):
            c.line([(15 + s * (6 + i * 2), 12 + i), (15 + s * (6 + i), 26)], BRND)
    bust(c, 15, 16, ((GRN, GRND), GRNL), ((BRN, BRND), OCHD), wide=9)
    face(c, 15, 6, BRND, 'long', BRND, long_hair=True)
    # свиток і хрест-посох
    c.r(4, 19, 9, 27, WH); c.line([(4, 19), (9, 19)], WHD)
    for y in range(21, 27, 2):
        c.line([(5, y), (8, y)], BLK)
    c.line([(23, 4), (23, 27)], BRND); c.line([(21, 7), (25, 7)], BRND)
    text(c, 3, 4, 'I')
    return c


def peter():
    c = C()
    halo(c, 15, 11, 8)
    bust(c, 15, 17, ((BLU, BLUD), BLUL), ((OCH, OCHD), OCHL), mantle_side=-1)
    face(c, 15, 6, GRY, 'short', GRY, curly=True)
    # ключі й сувій
    for (x, y) in ((19, 19), (21, 21)):
        c.e(x, y, x + 3, y + 3, None, outline=GOLD)
        c.line([(x + 2, y + 3), (x + 5, y + 8)], GOLD)
        c.p(x + 5, y + 7, GD); c.p(x + 4, y + 8, GD)
    c.r(6, 20, 9, 27, WH); c.r(6, 20, 9, 20, WHD); c.r(6, 27, 9, 27, WHD)
    text(c, 3, 4, 'P')
    return c


def barbara():
    c = C()
    halo(c, 15, 10, 8)
    # вежа з трьома вікнами (Трійця)
    c.r(22, 9, 27, 25, WH); c.r(21, 8, 28, 9, GRYD)
    for x in (23, 25):
        c.r(x, 12, x, 14, BLK)
    c.r(24, 16, 24, 18, BLK)
    bust(c, 15, 17, ((GRN, GRND), GRNL), ((RED, REDD), REDL), wide=10)
    c.e(11, 2, 19, 12, OCHD)  # волосся
    face(c, 15, 6, OCHD, female=True)
    c.r(10, 16, 11, 22, OCHD); c.r(19, 16, 20, 22, OCHD)
    # вінець мучениці
    c.r(11, 3, 19, 4, GOLD)
    for x in (11, 13, 15, 17, 19):
        c.p(x, 2, GL)
    c.p(13, 3, RED); c.p(17, 3, BLUL); c.p(15, 3, GL)
    # хрест у правиці
    c.line([(8, 16), (8, 25)], GOLD); c.line([(6, 18), (10, 18)], GOLD)
    c.rows(7, 22, ['sss', 'sds'], {'s': SK, 'd': SKD})
    return c


def annunciation():
    c = C()
    # палати й небо з променем
    c.r(18, 6, 27, 24, OCHL); c.r(17, 5, 28, 6, CHE); c.r(20, 9, 25, 14, OCHD)
    c.r(3, 6, 6, 24, GRNL); c.r(3, 5, 7, 5, GRND)
    c.e(11, -5, 20, 3, BLU)
    c.line([(15, 3), (22, 10)], GL)
    c.p(22, 10, WH)
    ground(c, 25, GRN, GRND, False)
    # Гавриїл ступає, крила, жезл
    small(c, 9, 9, (BLU, BLUD), (OCH, OCHD), OCHD, wings=(OCHL, OCHD), h=14)
    c.line([(12, 10), (14, 24)], GD)
    c.line([(6, 14), (5, 12)], SK)  # благословляє
    # Діва сидить, червона пряжа
    c.r(18, 18, 25, 20, GOLD)  # сідалище
    small(c, 22, 9, (BLU, BLUD), (CHE, CHED), veil=CHE, h=13)
    c.line([(19, 15), (17, 19)], RED)
    c.p(17, 20, REDL)
    return c


def elijah():
    c = C()
    c.poly([(3, 28), (3, 18), (9, 14), (14, 20), (20, 15), (28, 19), (28, 28)], OCHL)
    for i in range(3, 29, 3):
        c.line([(i, 28), (i + 3, 18)], OCH)
    # вогненна сфера з кіньми й колісницею
    c.e(9, 2, 28, 18, RED)
    c.e(11, 4, 26, 16, REDL)
    for i in range(12, 26, 2):
        c.p(i, 4 + (i % 4), (252, 196, 72))
    c.poly([(19, 7), (25, 6), (25, 9), (19, 10)], RED)  # коні
    c.poly([(14, 8), (19, 8), (17, 11), (12, 11)], RED)
    for (x, y) in ((25, 6), (19, 8)):
        c.p(x, y - 1, REDD)
    c.e(13, 11, 18, 14, GOLD, outline=GDD)  # колісниця
    c.p(15, 12, GDD)
    small(c, 15, 3, (CHE, CHED), (BRN, BRND), GRY, h=7, beard=True)
    c.line([(15, 13), (8, 19)], BRN, 2)  # милоть падає Єлисею
    small(c, 6, 15, (BLU, BLUD), (GRN, GRND), BRN, h=9)
    text(c, 3, 4, 'I')
    return c


def mandylion():
    c = C()
    # убрус: біле полотно з червоною вишивкою і китицями, вузли вгорі
    c.r(3, 6, 28, 27, WH)
    for y in (8, 25):
        for x in range(3, 29):
            c.p(x, y, RED if x % 3 else REDD)
    for x in range(3, 29, 2):
        c.p(x, 28, WHD)
    c.folds((3, 6, 28, 27), WH, WHD, None, 6, 0)
    c.e(2, 3, 5, 7, WH, outline=WHD); c.e(26, 3, 29, 7, WH, outline=WHD)
    # великий лик: хрещатий німб, без шиї
    halo(c, 15, 15, 9, True)
    c.e(10, 7, 20, 21, BRN)
    c.r(10, 13, 10, 21, BRN); c.r(20, 13, 20, 21, BRN)
    face(c, 15, 10, BRN, 'fork', long_hair=False)
    text(c, 4, 10, 'IC'); text(c, 23, 10, 'XC')
    return c


ORDER = ['pantocrator', 'hodegetria', 'nicholas', 'george', 'michael', 'trinity', 'crucifixion', 'nativity', 'resurrection', 'pokrova',
         'baptist', 'peter', 'barbara', 'annunciation', 'elijah', 'mandylion']


def paint(name, seed=0):
    c = globals()[name]()
    frame(c)
    # легка зернистість темпери
    rnd = random.Random(hash(name) & 0xffff ^ seed)
    im = c.im.convert('RGBA')
    for y in range(32):
        for x in range(32):
            r, g, b, a = im.getpixel((x, y))
            k = rnd.randint(-5, 5)
            im.putpixel((x, y), (max(0, min(255, r + k)), max(0, min(255, g + k)), max(0, min(255, b + k)), 255))
    return im


def sheet(path):
    s = Image.new('RGBA', (4 * 32 * 5 + 5 * 8, 4 * 32 * 5 + 5 * 8), (60, 56, 52, 255))
    for k, n in enumerate(ORDER):
        s.paste(paint(n).resize((160, 160), Image.NEAREST), (8 + (k % 4) * 168, 8 + (k // 4) * 168))
    s.save(path)


if __name__ == '__main__':
    sheet(sys.argv[1])
