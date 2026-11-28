# Нові великі ікони (не складні з малих): 1x2 — святий на повний зріст (32x64), 2x2 — багатофігурне свято (64x64).
# По 15 сюжетів кожного розміру, малюються кодом тими самими засобами, що й holy_icons32 (лики, німби, складки,
# асист), але на більшому полотні. Імпортує big_icons_gen.py: tall(i) -> 32x64, square(i) -> 64x64.
# Окремо: python blockbench/big_icons_paint.py аркуш.png
import math, random, sys
from PIL import Image, ImageDraw

import holy_icons32 as H
from holy_icons32 import (GOLD, GL, GD, GDD, SK, SKD, SKL, LINE, WH, WHD, RED, REDD, REDL, BLU, BLUD, BLUL, GRN, GRND, GRNL, OCH, OCHD, OCHL,
                          CHE, CHED, CHEL, BRN, BRND, GRY, GRYD, BLK, STEEL, STEELD, halo, face, small, blessing, gospel)


class BC(H.C):
    """Полотно довільного розміру (H.C — лише 32x32)."""

    def __init__(s, w, h, bg=GOLD):
        s.W, s.H = w, h
        s.im = Image.new('RGB', (w, h), bg)
        s.d = ImageDraw.Draw(s.im)
        s.bg = bg
        if bg == GOLD:
            for y in range(h):
                for x in range(w):
                    k = (x * 7 + y * 3) % 11
                    if k == 0:
                        s.p(x, y, GL)
                    elif k == 5 and (x + y) % 2:
                        s.p(x, y, (198, 154, 62))

    def p(s, x, y, c):
        if 0 <= x < s.W and 0 <= y < s.H:
            s.im.putpixel((int(x), int(y)), c)

    def g(s, x, y):
        return s.im.getpixel((x, y)) if 0 <= x < s.W and 0 <= y < s.H else None

    def r(s, x0, y0, x1, y1, c):
        s.d.rectangle([min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1)], fill=c)

    def outline(s, cols, c=LINE, box=None):
        x0, y0, x1, y1 = box or (3, 3, s.W - 4, s.H - 4)
        src = s.im.copy()
        bgs = (s.bg, GL, (198, 154, 62))
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                v = src.getpixel((x, y))
                if v in cols or v not in bgs:
                    continue
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if 0 <= x + dx < s.W and 0 <= y + dy < s.H and src.getpixel((x + dx, y + dy)) in cols:
                        s.p(x, y, c)
                        break


# кирилиця для написів (поверх грецько-латинських знаків holy_icons32)
GLY = dict(H.GLYPH)
GLY.update({'Н': H.GLYPH['H'], 'И': ['#..#', '#..#', '#.##', '##.#', '#..#'], 'Г': ['###', '#..', '#..', '#..', '#..'], 'Д': ['.##.', '.#.#', '.#.#', '####', '#..#'],
            'В': ['##.', '#.#', '##.', '#.#', '##.'], 'Л': ['.##', '#.#', '#.#', '#.#', '#.#'], 'П': ['###', '#.#', '#.#', '#.#', '#.#'],
            'Р': H.GLYPH['P'], 'М': H.GLYPH['M'], 'К': H.GLYPH['K'], 'О': ['.#.', '#.#', '#.#', '#.#', '.#.'], 'А': H.GLYPH['A'], 'Е': H.GLYPH['E'], 'Т': H.GLYPH['T'],
            'С': H.GLYPH['C'], 'Х': H.GLYPH['X'], 'І': H.GLYPH['I'], 'Θ': ['.#.', '#.#', '###', '#.#', '.#.'], 'Ь': ['#..', '#..', '##.', '#.#', '##.']})


def text(c, word, y, x=None, col=REDD):
    w = sum(len(GLY[ch][0]) + 1 for ch in word) - 1
    x = (c.W - w) // 2 if x is None else x
    x0 = x
    for ch in word:
        gl = GLY[ch]
        for j, row in enumerate(gl):
            for i, v in enumerate(row):
                if v == '#':
                    c.p(x + i, y + j, col)
        x += len(gl[0]) + 1
    if w > 3:
        for i in range(x0 + 1, x0 + w - 1):
            c.p(i, y - 1, col)


def frame(c):
    W, Hh = c.W, c.H
    for i in range(W):
        c.p(i, 0, GL); c.p(i, Hh - 1, GDD)
        c.p(i, 1, GOLD if i % 3 else GD); c.p(i, Hh - 2, GD if i % 3 else GDD)
        if 2 <= i <= W - 3:
            c.p(i, 2, REDD); c.p(i, Hh - 3, REDD)
    for i in range(Hh):
        c.p(0, i, GL); c.p(W - 1, i, GDD)
        c.p(1, i, GOLD if i % 3 else GD); c.p(W - 2, i, GD if i % 3 else GDD)
        if 2 <= i <= Hh - 3:
            c.p(2, i, REDD); c.p(W - 3, i, REDD)


def ground(c, y, col=GRN, dk=GRND, hills=True):
    for x in range(3, c.W - 3):
        top = y - (2 if hills and (x // 5) % 3 == 1 else 0) - (1 if hills and (x // 3) % 4 == 2 else 0)
        for yy in range(top, c.H - 3):
            c.p(x, yy, dk if (x + yy) % 4 == 0 or yy == top else col)


def hills(c, y, col=OCHL, dk=OCH, edge=OCHD, peaks=((0, 0), (0.3, -10), (0.55, -4), (0.8, -12), (1, 0))):
    pts = [(3 + (c.W - 7) * fx, y + dy) for (fx, dy) in peaks]
    c.poly([(3, c.H - 4)] + pts + [(c.W - 4, c.H - 4)], col)
    for i in range(3, c.W - 3, 4):
        c.line([(i, c.H - 4), (i + 5, y - 8)], dk)
    c.poly(pts, None, edge)
    # верх гір над лінією — повернути тло (лінії складок вилізли)
    for x in range(3, c.W - 3):
        top = None
        for k in range(len(pts) - 1):
            (ax, ay), (bx, by) = pts[k], pts[k + 1]
            if ax <= x <= bx:
                top = ay + (by - ay) * (x - ax) / max(1, bx - ax)
        for yy in range(3, int(top or 0)):
            if c.g(x, yy) == dk:
                c.p(x, yy, c.bg)


def star(c, x, y, col=GL, dim=GOLD):
    c.p(x, y, col)
    for (dx, dy) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        c.p(x + dx, y + dy, dim)


def stand(c, cx, top, bottom, robe, mantle, hair=BRN, beard=None, bcol=None, female=False, veil=None, bald=False, long_hair=False, curly=False,
          wide=7, side=1, nimb=True, cross=False, belt=None, hem=None):
    """Постать на повний зріст: німб, лик (7x9), шия, хітон до п'ят, плащ навскіс, ступні. top — верх чола."""
    if nimb:
        halo(c, cx, top + 4, 7, cross)
    rb, rd, rl = robe
    mb, md, ml = mantle
    sh = top + 10
    if veil:  # мафорій покриває голову й плечі, спадає до колін
        c.e(cx - 5, top - 3, cx + 5, top + 10, veil)
    # хітон
    c.poly([(cx - 4, sh), (cx + 4, sh), (cx + wide - 1, sh + 4), (cx + wide + 1, bottom), (cx - wide - 1, bottom), (cx - wide + 1, sh + 4)], rb)
    if hem:
        c.line([(cx - wide - 1, bottom - 1), (cx + wide + 1, bottom - 1)], hem)
    # плащ навскіс від плеча до стегна
    s = side
    c.poly([(cx + s * 2, sh), (cx + s * (wide - 1), sh + 4), (cx + s * (wide + 1), bottom - 6), (cx - s * (wide), bottom - 10),
            (cx - s * (wide - 1), sh + 12), (cx - s * 1, sh + 6)], mb)
    if veil:
        c.poly([(cx - 6, top + 6), (cx + 6, top + 6), (cx + wide + 1, sh + 14), (cx - wide - 1, sh + 14)], veil)
    c.folds((cx - wide - 2, sh, cx + wide + 2, bottom), rb, rd, rl, 4, 1)
    c.folds((cx - wide - 2, sh, cx + wide + 2, bottom), mb, md, ml, 3, -s)
    if veil:
        c.folds((cx - wide - 2, top, cx + wide + 2, sh + 14), veil, tuple(max(0, v - 40) for v in veil), None, 4, -1)
    if belt:
        c.line([(cx - wide + 1, sh + 13), (cx + wide - 1, sh + 13)], belt)
    c.r(cx - 1, sh - 1, cx + 1, sh, SKD)  # шия
    face(c, cx, top, hair, beard, bcol, female=female, bald=bald, long_hair=long_hair, curly=curly, veiled=bool(veil))
    # ступні
    c.r(cx - 3, bottom + 1, cx - 1, bottom + 1, BRND)
    c.r(cx + 1, bottom + 1, cx + 3, bottom + 1, BRND)
    cols = [rb, rd, rl, mb, md, ml] + ([veil, tuple(max(0, v - 40) for v in veil)] if veil else [])
    c.outline(cols)


def hand(c, x, y):
    c.rows(x, y, ['ss', 'sd'], {'s': SK, 'd': SKD})


def scroll(c, x, y, h=10):
    c.r(x, y, x + 3, y + h, WH)
    c.line([(x, y), (x + 3, y)], WHD); c.line([(x, y + h), (x + 3, y + h)], WHD)
    for k in range(y + 2, y + h - 1, 2):
        c.line([(x + 1, k), (x + 2, k)], BLK)


def wings(c, cx, y, span=13, col=OCH, dk=OCHD, lt=OCHL, down=26):
    for s in (-1, 1):
        c.poly([(cx + s * 3, y + 6), (cx + s * span, y - 4), (cx + s * (span + 1), y + 6), (cx + s * (span - 3), y + down), (cx + s * 4, y + down - 6)], col)
        for i in range(7):
            c.line([(cx + s * (4 + i * 1.4), y + 6 + i * 2), (cx + s * (6 + i * 1.4), y + 14 + i * 2)], dk)
        for i in range(6):
            c.p(cx + s * (6 + i), y - 1 + i, lt)
    c.outline([col, dk, lt])


def crown(c, cx, y, w=5):
    c.r(cx - w, y, cx + w, y + 1, GOLD)
    for x in range(cx - w, cx + w + 1, 2):
        c.p(x, y - 1, GL)
    c.p(cx, y, RED); c.p(cx - 3, y, BLUL); c.p(cx + 3, y, GRNL)


def tall_ground(c, col=GRN, dk=GRND):
    ground(c, 57, col, dk, False)


# ================================================================ 1x2: святі на повний зріст (32x64)
def t_nicholas():
    c = BC(32, 64)
    tall_ground(c, OCHD, BRND)
    stand(c, 16, 12, 56, (WH, WHD, None), (CHE, CHED, CHEL), GRY, 'round', GRY, bald=True, side=1)
    # омофор з чорними хрестами
    c.poly([(11, 22), (21, 22), (23, 26), (18, 27), (18, 50), (14, 50), (14, 27), (9, 26)], WH)
    for (x, y) in ((11, 24), (21, 24), (16, 33), (16, 44)):
        c.r(x - 1, y, x + 1, y, BLK); c.r(x, y - 1, x, y + 1, BLK)
    gospel(c, 17, 30, 7, 9)
    blessing(c, 8, 26)
    text(c, 'МИК', 3)
    return c


def t_george():
    c = BC(32, 64, RED)
    for x in range(3, 29):
        for y in range(3, 61):
            if (x * 5 + y * 3) % 13 == 0:
                c.p(x, y, REDL if (x + y) % 2 else REDD)
    tall_ground(c, (60, 52, 40), BLK)
    stand(c, 15, 12, 56, (STEEL, STEELD, None), (RED, REDD, REDL), BRN, curly=True, side=-1, belt=GOLD)
    for y in range(24, 45, 2):  # луска обладунку
        for x in range(9, 22, 2):
            if c.g(x, y) == STEEL:
                c.p(x + (y // 2) % 2, y, STEELD)
    c.line([(24, 6), (24, 58)], OCHD); c.line([(25, 6), (25, 58)], OCHL)  # спис
    c.poly([(23, 6), (24, 2), (26, 6)], STEEL)
    hand(c, 23, 28)
    c.e(4, 30, 11, 40, CHE, outline=GOLD); c.p(7, 35, GL)  # щит
    c.bg = RED
    text(c, 'ГЕО', 3, col=GL)
    return c


def t_michael():
    c = BC(32, 64)
    tall_ground(c)
    wings(c, 16, 14, 14, down=32)
    stand(c, 16, 12, 56, (STEEL, STEELD, None), (RED, REDD, REDL), OCHD, curly=True, belt=GOLD)
    c.line([(11, 12), (21, 12)], WH)  # торока
    c.line([(6, 28), (6, 6)], WH); c.line([(7, 28), (7, 7)], STEELD); c.r(4, 28, 9, 28, GOLD)  # меч
    hand(c, 5, 29)
    c.e(20, 30, 25, 35, BLUL, outline=GD); c.p(22, 32, GL)  # сфера
    text(c, 'МИХ', 3)
    return c


def t_gabriel():
    c = BC(32, 64)
    tall_ground(c)
    wings(c, 16, 14, 14, GRNL, GRND, (170, 210, 160), 32)
    stand(c, 16, 12, 56, (WH, WHD, None), (BLU, BLUD, BLUL), OCHD, curly=True, side=-1)
    c.line([(11, 12), (21, 12)], RED)
    c.line([(23, 6), (23, 50)], GD)  # жезл вісника з лілією
    c.p(23, 5, WH); c.p(22, 6, WH); c.p(24, 6, WH)
    hand(c, 22, 30)
    c.e(6, 29, 11, 34, WH, outline=GD); text(c, 'IC', 30, 7, BLU)  # дзеркальце
    text(c, 'ГАВ', 3)
    return c


def t_baptist():
    c = BC(32, 64)
    tall_ground(c, OCHL, OCH)
    stand(c, 16, 12, 56, ((110, 80, 46), BRND, None), (GRN, GRND, GRNL), BRND, 'long', BRND, long_hair=True, side=1)
    scroll(c, 6, 28, 16)
    c.line([(24, 8), (24, 56)], BRND); c.line([(22, 11), (26, 11)], BRND)  # хрест-посох
    hand(c, 23, 30)
    # сокира при корені дерева
    c.line([(7, 50), (7, 57)], BRN); c.r(5, 55, 9, 57, GRN); c.line([(8, 49), (10, 53)], STEELD)
    text(c, 'IOAH', 3)
    return c


def t_peter():
    c = BC(32, 64)
    tall_ground(c)
    stand(c, 16, 12, 56, (BLU, BLUD, BLUL), (OCH, OCHD, OCHL), GRY, 'short', GRY, curly=True, side=-1)
    for (x, y) in ((19, 30), (21, 33)):  # ключі
        c.e(x, y, x + 3, y + 3, None, outline=GOLD)
        c.line([(x + 2, y + 3), (x + 5, y + 10)], GOLD)
        c.p(x + 5, y + 9, GD); c.p(x + 4, y + 10, GD)
    scroll(c, 7, 30, 12)
    text(c, 'ПЕТ', 3)
    return c


def t_paul():
    c = BC(32, 64)
    tall_ground(c)
    stand(c, 16, 12, 56, (BLU, BLUD, BLUL), (CHE, CHED, CHEL), BRND, 'long', BRND, bald=True, side=1)
    gospel(c, 7, 29, 7, 9, GRN)
    c.line([(23, 30), (23, 52)], WH); c.line([(24, 30), (24, 52)], STEELD); c.r(21, 30, 26, 30, GOLD)  # меч
    hand(c, 22, 31)
    text(c, 'ПАВ', 3)
    return c


def t_barbara():
    c = BC(32, 64)
    tall_ground(c)
    c.e(11, 7, 21, 24, OCHD)  # коси
    stand(c, 16, 12, 56, (GRN, GRND, GRNL), (RED, REDD, REDL), OCHD, female=True, side=1, hem=GOLD)
    crown(c, 16, 8)
    c.e(7, 30, 12, 34, GOLD, outline=GD); c.r(9, 34, 10, 37, GOLD); c.r(8, 37, 11, 37, GD)  # чаша
    c.line([(23, 28), (23, 40)], GOLD); c.line([(21, 31), (25, 31)], GOLD)  # хрест
    hand(c, 22, 38)
    text(c, 'ВАР', 3)
    return c


def t_paraskeva():
    c = BC(32, 64)
    tall_ground(c, OCHD, BRND)
    stand(c, 16, 12, 56, (BLU, BLUD, BLUL), (RED, REDD, REDL), BRN, female=True, veil=RED, side=-1)
    c.line([(9, 26), (9, 38)], GOLD); c.line([(7, 29), (11, 29)], GOLD)
    hand(c, 8, 37)
    scroll(c, 21, 30, 12)
    text(c, 'ПАР', 3)
    return c


def t_panteleimon():
    c = BC(32, 64)
    tall_ground(c)
    stand(c, 16, 12, 56, (GRN, GRND, GRNL), (CHE, CHED, CHEL), BRN, curly=True, side=1)
    c.r(19, 32, 25, 37, OCHD); c.r(19, 32, 25, 33, GOLD); c.line([(22, 30), (22, 32)], GD)  # скринька з ліками
    c.line([(7, 26), (11, 32)], GD); c.e(5, 24, 8, 27, GOLD)  # ложечка
    hand(c, 10, 31)
    text(c, 'ПАН', 3)
    return c


def t_dmitry():
    c = BC(32, 64)
    tall_ground(c, (60, 52, 40), BLK)
    stand(c, 16, 12, 56, (STEEL, STEELD, None), (BLU, BLUD, BLUL), BRN, curly=True, side=1, belt=GOLD)
    for y in range(24, 45, 2):
        for x in range(9, 22, 2):
            if c.g(x, y) == STEEL:
                c.p(x + (y // 2) % 2, y, STEELD)
    c.line([(7, 8), (7, 58)], OCHD); c.poly([(6, 8), (7, 4), (8, 8)], STEEL)  # спис
    hand(c, 6, 30)
    c.e(20, 30, 27, 40, RED, outline=GOLD); c.r(23, 33, 24, 37, GL)  # щит
    text(c, 'ДИМ', 3)
    return c


def t_olga():
    c = BC(32, 64)
    tall_ground(c)
    stand(c, 16, 12, 56, (CHE, CHED, CHEL), (GRN, GRND, GRNL), BRN, female=True, veil=WH, side=-1, hem=GOLD)
    crown(c, 16, 8)
    for y in range(26, 56, 4):  # оторочка корзна
        c.p(9, y, GOLD); c.p(23, y, GOLD)
    c.line([(23, 26), (23, 44)], GOLD); c.line([(21, 30), (25, 30)], GOLD); c.line([(21, 38), (25, 40)], GOLD)
    hand(c, 22, 42)
    text(c, 'ОЛЬГ', 3)
    return c


def t_volodymyr():
    c = BC(32, 64)
    tall_ground(c)
    stand(c, 16, 12, 56, (RED, REDD, REDL), (GRN, GRND, GRNL), GRY, 'long', GRY, side=1, hem=GOLD)
    # княжа шапка з хутром
    c.e(11, 6, 21, 12, CHE); c.r(10, 10, 22, 12, BRN); c.p(16, 5, GL)
    for y in range(26, 56, 4):
        c.p(9, y, GOLD); c.p(23, y, GOLD)
    c.line([(8, 26), (8, 46)], GOLD); c.line([(6, 30), (10, 30)], GOLD)
    hand(c, 7, 40)
    # модель храму на долоні
    c.r(19, 34, 25, 39, WH); c.e(20, 30, 24, 34, GOLD, outline=GD); c.p(22, 29, GD)
    text(c, 'ВЛД', 3)
    return c


def t_elijah():
    c = BC(32, 64)
    hills(c, 52)
    stand(c, 16, 12, 56, (CHE, CHED, CHEL), ((96, 76, 50), BRND, OCHD), GRY, 'long', GRY, long_hair=True, side=-1)
    scroll(c, 21, 30, 14)
    # ворон з хлібом над скелею
    c.e(5, 26, 9, 29, BLK); c.p(4, 27, BLK); c.p(10, 27, OCHL)
    text(c, 'ИЛ', 3)
    return c


def t_orans():
    c = BC(32, 64)
    tall_ground(c, BLU, BLUD)
    stand(c, 16, 12, 56, (BLU, BLUD, BLUL), (CHE, CHED, CHEL), BRN, female=True, veil=CHE, side=1)
    # руки підняті в молитві
    c.line([(10, 24), (5, 16)], CHE, 3); c.line([(22, 24), (27, 16)], CHE, 3)
    hand(c, 4, 14); hand(c, 26, 14)
    for (x, y) in ((16, 9), (10, 22), (22, 22)):
        star(c, x, y)
    # Дитя в медальйоні на грудях (Знамення)
    c.e(12, 27, 20, 35, GL, outline=GD)
    c.e(14, 28, 18, 32, BRN); c.rows(15, 29, ['sls', 'ses', 'sss'], {'s': SK, 'l': SKL, 'e': BLK}); c.r(14, 32, 18, 34, OCH)
    text(c, 'MP', 3, 4); text(c, 'ΘY', 3, 21)
    return c


TALL = [('Святий Миколай', t_nicholas), ('Святий Юрій', t_george), ('Архангел Михаїл', t_michael), ('Архангел Гавриїл', t_gabriel),
        ('Іван Хреститель', t_baptist), ('Апостол Петро', t_peter), ('Апостол Павло', t_paul), ('Свята Варвара', t_barbara),
        ('Свята Параскева', t_paraskeva), ('Святий Пантелеймон', t_panteleimon), ('Святий Дмитро', t_dmitry), ('Свята Ольга', t_olga),
        ('Святий Володимир', t_volodymyr), ('Пророк Ілля', t_elijah), ('Богородиця Знамення', t_orans)]


# ================================================================ 2x2: свята (64x64)
def sq_deesis():
    c = BC(64, 64)
    # Христос на престолі посередині, обабіч — Мати й Предтеча в моленні
    c.r(22, 30, 41, 58, OCHL); c.r(21, 29, 42, 30, GD); c.r(24, 33, 39, 56, CHE)
    stand(c, 32, 14, 56, (CHE, CHED, CHEL), (BLU, BLUD, BLUL), BRN, 'fork', long_hair=True, cross=True, wide=9)
    gospel(c, 34, 34, 8, 10)
    blessing(c, 24, 30)
    stand(c, 12, 22, 58, (BLU, BLUD, BLUL), (CHE, CHED, CHEL), BRN, female=True, veil=CHE, side=1, wide=6)
    stand(c, 52, 22, 58, ((110, 80, 46), BRND, None), (GRN, GRND, GRNL), BRND, 'long', BRND, long_hair=True, side=-1, wide=6)
    hand(c, 18, 36); hand(c, 44, 36)
    text(c, 'IC', 4, 22); text(c, 'XC', 4, 37)
    return c


def sq_pokrova():
    c = BC(64, 64)
    c.r(8, 38, 55, 58, WH); c.r(8, 58, 55, 60, GRYD)
    for x in (12, 29, 46):
        c.r(x, 28, x + 5, 38, WH); c.e(x - 2, 20, x + 7, 30, GOLD, outline=GD); c.r(x + 2, 16, x + 3, 20, GD); c.line([(x + 1, 17), (x + 4, 17)], GD)
    for x in range(11, 54, 4):
        c.r(x, 42, x + 1, 48, BLUD)
    c.poly([(5, 10), (14, 4), (50, 4), (59, 10), (55, 15), (9, 15)], RED)
    c.folds((5, 4, 59, 15), RED, REDD, REDL, 5, 1)
    c.outline([RED, REDD, REDL])
    for s in (-1, 1):  # ангели тримають покров
        small(c, 32 + s * 24, 6, (BLU, BLUD), (OCH, OCHD), OCHD, wings=(OCHL, OCHD), h=8)
    stand(c, 32, 17, 46, (BLU, BLUD, BLUL), (CHE, CHED, CHEL), BRN, female=True, veil=CHE, wide=6)
    c.line([(27, 28), (22, 20)], CHE, 3); c.line([(37, 28), (42, 20)], CHE, 3)
    hand(c, 21, 18); hand(c, 42, 18)
    c.r(18, 47, 46, 49, WH)  # хмара
    for (x, col) in ((12, (BLU, BLUD)), (20, (GRN, GRND)), (44, (RED, REDD)), (52, (OCH, OCHD))):
        small(c, x, 45, col, (BRN, BRND), GRY, h=10, beard=True)
    text(c, 'MP', 4, 4); text(c, 'ΘY', 4, 52)
    return c


def sq_trinity():
    c = BC(64, 64)
    c.r(5, 8, 15, 32, OCHL); c.r(4, 6, 16, 8, CHE); c.r(7, 12, 13, 20, OCHD)
    c.e(24, 3, 40, 16, GRN); c.folds((24, 3, 40, 16), GRN, GRND, GRNL, 3, 1); c.r(31, 16, 32, 24, BRND)
    c.poly([(47, 32), (53, 6), (58, 10), (58, 32)], OCHD)
    c.r(8, 44, 55, 48, WH); c.line([(8, 44), (55, 44)], GL); c.r(10, 49, 53, 58, OCHL)
    for x in (18, 30, 42):
        c.r(x, 51, x + 4, 56, BLK)
    c.e(28, 37, 35, 44, GOLD, outline=GD); c.e(30, 38, 33, 40, RED)
    for (cx, robe, mantle) in ((13, (BLU, BLUD, BLUL), (OCH, OCHD, OCHL)), (32, (CHE, CHED, CHEL), (BLU, BLUD, BLUL)), (51, (BLU, BLUD, BLUL), (GRN, GRND, GRNL))):
        wings(c, cx, 18, 11, OCHL, OCHD, (250, 226, 150), 20)
        stand(c, cx, 16, 43, robe, mantle, OCHD, curly=True, wide=6)
        c.line([(cx + 5, 16), (cx + 7, 42)], GD)
    return c


def sq_nativity():
    c = BC(64, 64)
    hills(c, 30, peaks=((0, 6), (0.2, -16), (0.45, -6), (0.7, -20), (1, 2)))
    c.e(18, 24, 46, 56, BLK)
    c.e(22, -12, 42, 6, BLU); c.line([(32, 6), (32, 30)], GL); star(c, 32, 30, WH, GL)
    c.r(26, 32, 38, 37, WH); c.r(26, 37, 38, 39, GRYD)
    c.rows(28, 32, ['ss', 'ss'], {'s': SK}); c.line([(30, 33), (36, 33)], WHD)
    c.e(35, 26, 41, 31, BRN); c.p(37, 28, BLK)
    c.e(23, 26, 29, 31, GRYD); c.p(25, 28, BLK); c.p(23, 25, GRYD)
    c.poly([(8, 46), (48, 42), (52, 50), (10, 54)], RED)
    c.folds((8, 42, 52, 54), RED, REDD, REDL, 4, 1)
    c.poly([(16, 45), (44, 41), (44, 49), (18, 51)], CHE)
    c.folds((16, 41, 44, 51), CHE, CHED, CHEL, 3, -1)
    halo(c, 14, 43, 4); c.e(11, 40, 17, 46, CHE); c.rows(12, 41, ['sls', 'ses', 'sss'], {'s': SK, 'l': SKL, 'e': BLK})
    c.outline([RED, REDD, REDL, CHE, CHED, CHEL], LINE, (3, 38, 60, 60))
    # пастух і ангели
    small(c, 52, 34, (GRN, GRND), (BRN, BRND), GRY, h=12, beard=True, nimb=False)
    small(c, 9, 12, (BLU, BLUD), (OCH, OCHD), OCHD, wings=(OCHL, OCHD), h=9)
    small(c, 54, 12, (CHE, CHED), (BLU, BLUD), OCHD, wings=(OCHL, OCHD), h=9)
    return c


def sq_baptism():
    c = BC(64, 64)
    c.poly([(3, 60), (3, 20), (14, 14), (22, 60)], OCHL); c.poly([(60, 60), (60, 18), (48, 12), (42, 60)], OCHL)
    for k in range(5):
        c.line([(4 + k * 3, 60), (8 + k * 3, 20)], OCH); c.line([(58 - k * 3, 60), (54 - k * 3, 20)], OCH)
    c.poly([(22, 60), (24, 26), (40, 26), (42, 60)], BLU)
    for y in range(28, 60, 3):
        c.line([(24, y), (40, y)], BLUL if y % 2 else BLUD)
    c.e(24, -8, 40, 6, BLUD); c.line([(32, 6), (32, 14)], GL)
    c.poly([(30, 12), (32, 10), (34, 12), (32, 15)], WH)  # голуб
    halo(c, 32, 22, 4, True); c.e(29, 18, 35, 24, BRN); c.rows(31, 20, ['sls', 'ses', 'hhh'], {'s': SK, 'l': SKL, 'e': BLK, 'h': BRN})
    c.poly([(29, 25), (35, 25), (36, 44), (28, 44)], SK); c.line([(32, 27), (32, 42)], SKD)
    c.r(29, 44, 35, 46, WH)
    stand(c, 13, 24, 56, ((110, 80, 46), BRND, None), (GRN, GRND, GRNL), BRND, 'long', BRND, long_hair=True, side=1, wide=5)
    c.line([(18, 30), (27, 22)], SK, 2)  # рука на голову
    for (x, col) in ((48, (BLU, BLUD)), (55, (CHE, CHED))):
        small(c, x, 22, col, (OCH, OCHD), OCHD, wings=(OCHL, OCHD), h=12)
    return c


def sq_annunciation():
    c = BC(64, 64)
    c.r(36, 10, 58, 50, OCHL); c.r(34, 8, 60, 10, CHE); c.r(40, 16, 54, 28, OCHD); c.r(44, 10, 50, 6, CHE)
    c.r(4, 12, 12, 50, GRNL); c.r(3, 10, 13, 12, GRND)
    c.e(22, -10, 40, 6, BLU); c.line([(31, 6), (44, 22)], GL); c.p(44, 22, WH)
    ground(c, 54, GRN, GRND, False)
    wings(c, 20, 16, 12, OCHL, OCHD, (250, 226, 150), 22)
    stand(c, 20, 14, 52, (BLU, BLUD, BLUL), (OCH, OCHD, OCHL), OCHD, curly=True, side=1, wide=6)
    c.line([(26, 16), (28, 50)], GD)
    c.line([(14, 28), (10, 22)], SK, 2)
    c.r(38, 40, 54, 44, GOLD)
    stand(c, 46, 20, 52, (BLU, BLUD, BLUL), (CHE, CHED, CHEL), BRN, female=True, veil=CHE, side=-1, wide=6)
    c.line([(40, 34), (37, 42)], RED); c.p(36, 43, REDL)
    return c


def sq_resurrection():
    c = BC(64, 64)
    c.e(14, 4, 50, 50, BLUL); c.e(17, 7, 47, 47, BLU); c.e(20, 10, 44, 44, BLUD)
    for i in range(0, 360, 20):
        c.p(round(32 + 14 * math.cos(math.radians(i))), round(27 + 19 * math.sin(math.radians(i))), GL)
    stand(c, 32, 12, 46, (WH, WHD, None), (WH, WHD, None), BRN, 'fork', long_hair=True, cross=True, wide=7)
    for k in range(4):
        c.line([(27 + k, 24), (24 + k * 2, 44)], GL)
    c.line([(26, 25), (16, 34)], WH, 3); c.line([(38, 25), (48, 34)], WH, 3)
    hand(c, 14, 34); hand(c, 48, 34)
    c.r(4, 44, 16, 50, GRYD); c.r(48, 44, 60, 50, GRYD)
    stand(c, 10, 26, 44, (BLU, BLUD, BLUL), (RED, REDD, REDL), GRY, 'long', GRY, wide=5)
    stand(c, 54, 26, 44, (BLU, BLUD, BLUL), (RED, REDD, REDL), BRN, female=True, veil=RED, wide=5)
    c.r(3, 50, 60, 60, BLK)
    c.line([(16, 50), (48, 60)], BRN, 3); c.line([(48, 50), (16, 60)], BRN, 3)
    for x in (20, 30, 40, 26, 36):
        c.p(x, 56 + x % 3, GRY)
    text(c, 'IC', 4, 4); text(c, 'XC', 4, 52)
    return c


def sq_ascension():
    c = BC(64, 64)
    hills(c, 50, GRNL, GRN, GRND, ((0, 4), (0.3, -4), (0.6, 0), (1, -3)))
    c.e(20, 3, 44, 30, BLUL); c.e(22, 5, 42, 28, BLU)
    stand(c, 32, 9, 26, (OCH, OCHD, OCHL), (OCH, OCHD, OCHL), BRN, 'fork', long_hair=True, cross=True, wide=5)
    for s in (-1, 1):
        small(c, 32 + s * 16, 14, (WH, WHD), (BLU, BLUD), OCHD, wings=(OCHL, OCHD), h=10)
    # Мати й апостоли внизу
    stand(c, 32, 32, 55, (BLU, BLUD, BLUL), (CHE, CHED, CHEL), BRN, female=True, veil=CHE, wide=5)
    for (x, col, hair) in ((10, (GRN, GRND), GRY), (18, (RED, REDD), BRN), (46, (BLU, BLUD), OCHD), (54, (OCH, OCHD), GRY)):
        small(c, x, 38, col, (BRN, BRND), hair, h=16, beard=True)
    return c


def sq_transfiguration():
    c = BC(64, 64)
    hills(c, 30, OCHL, OCH, OCHD, ((0, 10), (0.15, -4), (0.5, -18), (0.85, -4), (1, 10)))
    c.e(20, 2, 44, 26, BLUL); c.e(23, 5, 41, 23, BLU)
    for k in range(6):
        a = math.radians(30 + k * 24)
        c.line([(32, 14), (32 + 24 * math.cos(a), 14 + 24 * math.sin(a))], GL)
    stand(c, 32, 6, 22, (WH, WHD, None), (WH, WHD, None), BRN, 'fork', long_hair=True, cross=True, wide=4)
    small(c, 11, 8, (GRN, GRND), (CHE, CHED), GRY, h=12, beard=True)
    small(c, 53, 8, (CHE, CHED), (BRN, BRND), GRY, h=12, beard=True)
    for (x, y, col) in ((14, 44, (BLU, BLUD)), (32, 48, (GRN, GRND)), (50, 44, (RED, REDD))):
        small(c, x, y, col, (OCH, OCHD), GRY if x != 32 else BRN, h=8, beard=x != 32)
    return c


def sq_george():
    c = BC(64, 64, RED)
    for x in range(3, 61):
        for y in range(3, 61):
            if (x * 5 + y * 3) % 13 == 0:
                c.p(x, y, REDL if (x + y) % 2 else REDD)
    ground(c, 52, (60, 52, 40), BLK, False)
    c.poly([(4, 54), (14, 46), (24, 52), (18, 58), (4, 58)], GRN); c.e(6, 40, 16, 48, GRN)
    c.rows(7, 41, ['.ee...', 'e...rr', 'ee..rr'], {'e': GRND, 'r': RED})
    c.line([(22, 54), (30, 58), (36, 56)], GRN, 2)
    c.folds((4, 40, 36, 58), GRN, GRND, GRNL, 2, 1)
    c.e(20, 26, 46, 40, WH)
    c.poly([(22, 28), (16, 16), (10, 16), (10, 20), (16, 26), (20, 34)], WH)
    c.p(12, 18, BLK)
    for (x0, x1) in ((22, 16), (26, 26), (38, 40), (42, 48)):
        c.line([(x0, 38), (x1, 52)], WH, 2); c.r(x1 - 1, 52, x1 + 1, 53, BLK)
    c.line([(44, 28), (52, 36), (54, 46)], WHD, 2)
    c.line([(18, 16), (22, 24)], WHD)
    c.folds((10, 16, 48, 52), WH, WHD, None, 5, 1)
    c.outline([WH, WHD], BLK)
    c.poly([(34, 12), (52, 8), (56, 16), (40, 22)], REDL); c.line([(36, 13), (52, 10)], REDD)
    c.r(30, 16, 37, 28, STEEL); c.folds((30, 16, 37, 28), STEEL, STEELD, None, 2, 1)
    c.line([(34, 28), (38, 34)], STEELD, 3)
    halo(c, 33, 11, 5)
    c.e(30, 7, 36, 13, BRN); c.rows(31, 9, ['sls', 'ses', 'sss'], {'s': SK, 'l': SKL, 'e': BLK})
    c.line([(40, 18), (10, 46)], OCHD, 2); c.line([(40, 17), (10, 45)], OCHL)
    c.line([(41, 16), (45, 12)], WH)
    c.r(26, 18, 29, 26, RED)
    # царівна біля міста
    c.r(50, 30, 60, 52, WH); c.r(49, 28, 61, 30, GRYD); c.e(52, 24, 58, 30, GOLD)
    small(c, 54, 34, (CHE, CHED), (BLU, BLUD), veil=CHE, h=12, nimb=False)
    c.bg = RED
    text(c, 'ГЕО', 4, 4, GL)
    return c


def sq_archangels():
    c = BC(64, 64)
    ground(c, 56, GRN, GRND, False)
    for (cx, robe, mantle) in ((16, (STEEL, STEELD, None), (RED, REDD, REDL)), (48, (WH, WHD, None), (BLU, BLUD, BLUL))):
        wings(c, cx, 14, 13, OCH, OCHD, OCHL, 30)
        stand(c, cx, 12, 54, robe, mantle, OCHD, curly=True, wide=7, side=1 if cx < 32 else -1)
        c.line([(cx - 5, 12), (cx + 5, 12)], WH)
    # медальйон з Еммануїлом, який вони тримають
    c.e(22, 20, 42, 40, GL, outline=GD); c.e(24, 22, 40, 38, BLU)
    halo(c, 32, 29, 6, True)
    c.e(29, 25, 35, 31, OCHD); c.rows(30, 27, ['sls', 'ses', 'sss'], {'s': SK, 'l': SKL, 'e': BLK})
    c.poly([(28, 32), (36, 32), (38, 38), (26, 38)], OCH)
    hand(c, 21, 30); hand(c, 41, 30)
    text(c, 'МИХ', 4, 5); text(c, 'ГАВ', 4, 46)
    return c


def sq_supper():
    c = BC(64, 64)
    c.r(4, 8, 60, 26, OCHL); c.r(4, 6, 60, 8, CHE)
    for x in (10, 30, 50):
        c.r(x, 10, x + 4, 24, OCHD)
    # півкруглий стіл, обабіч апостоли
    c.e(8, 30, 56, 52, WH); c.r(8, 41, 56, 52, OCHL); c.line([(8, 41), (56, 41)], WHD)
    c.e(28, 33, 36, 38, GOLD, outline=GD)
    for (x, y) in ((18, 36), (44, 36), (24, 39), (40, 39)):
        c.e(x, y, x + 3, y + 2, OCHD)
    stand(c, 32, 14, 32, (CHE, CHED, CHEL), (BLU, BLUD, BLUL), BRN, 'fork', long_hair=True, cross=True, wide=6)
    xs = [8, 14, 20, 44, 50, 56]
    cols = [(BLU, BLUD), (GRN, GRND), (RED, REDD), (OCH, OCHD), (CHE, CHED), (GRN, GRND)]
    for x, col in zip(xs, cols):
        small(c, x, 22, col, (BRN, BRND), GRY if x % 4 else BRN, h=9, beard=True)
    small(c, 26, 26, (GRN, GRND), (RED, REDD), BRN, h=6)  # Іван припав до грудей
    return c


def sq_crucifixion():
    c = BC(64, 64)
    hills(c, 52, OCHD, BRND, BLK, ((0, 0), (0.5, -6), (1, 0)))
    c.e(28, 50, 36, 58, BLK); c.r(31, 55, 33, 56, WH)
    c.r(30, 4, 33, 52, BRN); c.r(10, 14, 53, 17, BRN)
    c.line([(31, 4), (31, 52)], BRND); c.line([(10, 15), (53, 15)], BRND)
    c.r(24, 6, 39, 9, WH); text(c, 'IC', 7, 27, REDD)
    c.line([(24, 44), (39, 48)], BRND, 2)
    halo(c, 31, 17, 5, True)
    c.r(12, 15, 51, 16, SKL); c.r(14, 17, 49, 17, SK)
    c.e(28, 12, 34, 18, BRN); c.rows(30, 14, ['sls', 'sds', 'hhh'], {'s': SK, 'l': SKL, 'd': SKD, 'h': BRN})
    c.poly([(27, 19), (36, 19), (35, 32), (28, 32)], SK); c.line([(31, 21), (31, 30)], SKD)
    c.r(27, 32, 36, 36, WH); c.p(37, 37, WH)
    c.r(28, 37, 30, 45, SK); c.r(32, 37, 34, 45, SKD)
    stand(c, 13, 26, 54, (BLU, BLUD, BLUL), (CHE, CHED, CHEL), BRN, female=True, veil=CHE, side=1, wide=6)
    stand(c, 51, 26, 54, (BLU, BLUD, BLUL), (GRN, GRND, GRNL), OCHD, curly=True, side=-1, wide=6)
    c.e(4, 4, 10, 10, RED); c.e(54, 4, 60, 10, WH)  # сонце й місяць
    return c


def sq_dormition():
    c = BC(64, 64)
    c.r(4, 8, 14, 40, OCHL); c.r(50, 8, 60, 40, OCHL); c.r(3, 6, 15, 8, CHE); c.r(49, 6, 61, 8, CHE)
    # Христос з душею Матері (сповитою) у славі
    c.e(22, 4, 42, 40, BLUL); c.e(24, 6, 40, 38, BLU)
    stand(c, 32, 9, 36, (OCH, OCHD, OCHL), (OCH, OCHD, OCHL), BRN, 'fork', long_hair=True, cross=True, wide=5)
    c.r(36, 22, 42, 25, WH); c.e(41, 21, 44, 24, SK)
    # ложе з Матір'ю
    c.r(8, 44, 56, 50, CHE); c.r(10, 50, 54, 56, OCHL)
    for x in range(10, 54, 6):
        c.r(x, 51, x + 2, 55, OCHD)
    c.poly([(12, 40), (52, 40), (52, 45), (12, 45)], CHE)
    c.folds((12, 40, 52, 45), CHE, CHED, CHEL, 3, 1)
    halo(c, 12, 40, 4); c.e(9, 37, 15, 43, CHE); c.rows(10, 39, ['sls', 'ses', 'sss'], {'s': SK, 'l': SKL, 'e': BLK})
    for (x, col) in ((6, (BLU, BLUD)), (14, (GRN, GRND)), (50, (RED, REDD)), (58, (OCH, OCHD))):
        small(c, x, 24, col, (BRN, BRND), GRY, h=12, beard=True)
    c.r(29, 56, 35, 58, GOLD)  # свічник
    c.p(32, 55, (252, 200, 80))
    return c


def sq_entry():
    c = BC(64, 64)
    hills(c, 40, OCHL, OCH, OCHD, ((0, 0), (0.25, -16), (0.5, -2), (1, 6)))
    # місто з брамою праворуч
    c.r(44, 18, 60, 56, WH); c.r(43, 16, 61, 18, GRYD); c.r(48, 40, 55, 56, BLK)
    for x in (46, 52, 58):
        c.r(x, 22, x + 1, 26, BLUD)
    c.e(46, 8, 54, 16, GOLD, outline=GD)
    # пальма
    c.r(34, 14, 35, 44, BRN)
    for k in range(-3, 4):
        c.line([(35, 14), (35 + k * 4, 10 + abs(k) * 2)], GRN, 2)
    ground(c, 56, OCHD, BRND, False)
    # Христос на осляті
    c.e(14, 40, 32, 50, GRY); c.poly([(30, 42), (36, 34), (38, 38), (33, 46)], GRY); c.p(36, 36, BLK)
    c.line([(36, 34), (35, 31)], GRY); c.line([(37, 34), (38, 31)], GRY)
    for x in (16, 20, 27, 30):
        c.line([(x, 49), (x, 56)], GRYD, 2)
    c.outline([GRY, GRYD], BLK)
    stand(c, 22, 18, 42, (CHE, CHED, CHEL), (BLU, BLUD, BLUL), BRN, 'fork', long_hair=True, cross=True, wide=5)
    small(c, 8, 34, (GRN, GRND), (OCH, OCHD), GRY, h=18, beard=True)
    small(c, 42, 38, (RED, REDD), (WH, WHD), BRN, h=12, nimb=False)  # стелить одяг
    c.r(36, 54, 46, 55, RED)
    return c


SQUARE = [('Деісус', sq_deesis), ('Покрова', sq_pokrova), ('Трійця', sq_trinity), ('Різдво', sq_nativity), ('Хрещення', sq_baptism),
          ('Благовіщення', sq_annunciation), ('Воскресіння', sq_resurrection), ('Вознесіння', sq_ascension), ('Преображення', sq_transfiguration),
          ('Юрій Змієборець', sq_george), ('Собор архангелів', sq_archangels), ('Тайна вечеря', sq_supper), ("Розп'яття", sq_crucifixion),
          ('Успіння', sq_dormition), ('Вхід у Єрусалим', sq_entry)]


def finish(c, seed):
    frame(c)
    rnd = random.Random(seed)
    im = c.im.convert('RGBA')
    for y in range(c.H):
        for x in range(c.W):
            r, g, b, a = im.getpixel((x, y))
            k = rnd.randint(-5, 5)
            im.putpixel((x, y), (max(0, min(255, r + k)), max(0, min(255, g + k)), max(0, min(255, b + k)), 255))
    return im


def tall(i):
    return finish(TALL[i][1](), 100 + i)


def square(i):
    return finish(SQUARE[i][1](), 200 + i)


if __name__ == '__main__':
    sc = 4
    sh = Image.new('RGBA', (8 + 15 * (32 * sc + 8), 8 + 64 * sc + 8 + 3 * (64 * sc + 8)), (60, 56, 52, 255))
    for i in range(15):
        sh.paste(tall(i).resize((32 * sc, 64 * sc), Image.NEAREST), (8 + i * (32 * sc + 8), 8))
    for i in range(15):
        sh.paste(square(i).resize((64 * sc, 64 * sc), Image.NEAREST), (8 + (i % 5) * (64 * sc + 8), 16 + 64 * sc + (i // 5) * (64 * sc + 8)))
    sh.save(sys.argv[1])
