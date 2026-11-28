"""Вій і його слуги (ігрова версія за Гоголем). Густина текстур 4 пкс на одиницю («32×32»).
Вій — на основі моделі GPT (той самий силует: присадкуватий, кам'яно-залізні плечі, земляний тулуб, мохуватий горб,
повіки до землі), але моторошніший: роззявлена щелепа з жовтими зубами, ребра крізь землю, іржаві шипи по хребту,
корені звисають із черева й потилиці, довгі пазурі до землі, залізне обличчя з іржавими «сльозами», а зсередини
повіки — живе м'ясо з жилами. Очі світяться окремим шаром (viy_eyes.png).
Слуги — один кістяк, деталі за роллю: гасильник (тичка з ковпачком), стирач крейди (пазурі), повертач (лапи, ріжки),
носій повік (горб, ріжки).
Перезаписує ViyModel.java (між // GEN BOSS і // GEN SERVANT), viy.png, viy_eyes.png, viy_servant_<kind>.png.
  python viy_gen.py [preview.png]
"""
import math
import os
import sys

from PIL import Image

import undeadkit as K

S = 4
B, X = K.Bone, K.Box


def hh(x, y, k):
    return K.h(x, y, k)


# ================================================================== Вій

def lid_bones(side, x, mirror):
    p = side + '_'
    return [
        B(side + '_lid', 'head', (x, -4, -7), (0, 0, 0), [X(-3, 0, -2, 6, 6, 3, 'lid', mirror=mirror), X(-3, 4, -3, 6, 1, 1, 'lid_rim', mirror=mirror)]),
        B(p + 'mid', side + '_lid', (0, 6, 0), (0, 0, 0), [X(-3, 0, -2, 6, 6, 3, 'lid', mirror=mirror), X(-3, 4, -3, 6, 1, 1, 'lid_rim', mirror=mirror)]),
        B(p + 'drop', p + 'mid', (0, 6, 0), (0, 0, 0), [X(-3, 0, -2, 6, 7, 3, 'lid', mirror=mirror), X(-3, 4, -3, 6, 2, 1, 'lid_rim', mirror=mirror)]),
        B(p + 'tip', p + 'drop', (0, 7, 0), (0, 0, 0), [X(-3, 0, -2, 6, 4, 3, 'lid', mirror=mirror), X(-2, 4, -2, 4, 3, 3, 'lid_tip', mirror=mirror),
                                                      X(-2, 6, -3, 4, 1, 1, 'lid_tip', mirror=mirror)]),
    ]


BOSS = [
    B('body', None, (0, 12, 0), (0, 0, 0), [
        X(-11, -3, -5, 22, 10, 12, 'earth'),
        X(-12, -4, -6, 24, 3, 13, 'stone'),
        X(-10, 3, -6, 20, 3, 2, 'gut'),
        X(-8, 4, -7, 16, 3, 2, 'gut'),
        X(-2, 4, -8, 4, 3, 1, 'gut'),
        X(-10, -10, 2, 20, 9, 7, 'moss_stone'),
        X(-8, -11, 7, 16, 4, 3, 'moss_stone'),
        X(-9, -1, -5.5, 18, 1, 0.5, 'rib'),
        X(-8, 1, -5.5, 16, 1, 0.5, 'rib'),
        X(-1, -13, 3, 2, 3, 2, 'spike'),
        X(-1, -13.5, 6, 2, 3, 2, 'spike'),
        X(-5, -12, 4, 1.5, 2, 1.5, 'spike'),
        X(3.5, -12, 4, 1.5, 2, 1.5, 'spike'),
        X(-0.5, 7, -5, 1, 5, 1, 'tendril'),
        X(1.5, 6, -3, 1, 6, 1, 'tendril'),
        X(-11.5, 6, -2, 1, 5, 1, 'tendril'),
        X(10.5, 6, 0, 1, 6, 1, 'tendril'),
    ]),
    B('head', 'body', (0, -10, -3), (0, 0, 0), [
        X(-8, -6, -6, 16, 11, 10, 'iron'),
        X(-7, -7, -5, 14, 2, 8, 'iron_dark'),
        X(-8, -5, -7, 16, 2, 2, 'brow'),
        X(-7, 0, -7, 14, 4, 2, 'iron'),
        X(-3, -3, -8, 6, 6, 3, 'iron'),
        X(-2, -1, -9, 4, 3, 1, 'iron'),
        X(-6, -3, -7.2, 4, 3, 1, 'eye'),
        X(2, -3, -7.2, 4, 3, 1, 'eye'),
        X(-6, 2, -9, 3, 2, 1, 'iron_dark'),
        X(3, 2, -9, 3, 2, 1, 'iron_dark'),
        X(-5, 4, -8, 10, 1, 1, 'teeth'),
        X(-6, -10, -2, 1, 4, 1, 'nail'),
        X(5, -9.5, -1, 1, 3.5, 1, 'nail'),
        X(-1, -10.5, 0, 1, 4, 1, 'nail'),
        X(-7, -4, 4, 14, 10, 1, 'roots'),
    ]),
    B('jaw', 'head', (0, 4, -5), (0, 0, 0), [
        X(-7, 0, -3, 14, 3, 3, 'iron'),
        X(-5, -1.5, -3.2, 1, 1.5, 1, 'teeth'), X(-2, -1.5, -3.2, 1, 1.5, 1, 'teeth'),
        X(1, -1.5, -3.2, 1, 1.5, 1, 'teeth'), X(4, -1.5, -3.2, 1, 1.5, 1, 'teeth'),
        X(-6, 3, -2, 12, 3, 2, 'roots'),
    ]),
] + lid_bones('left', -4, False) + lid_bones('right', 4, True) + [
    B('left_arm', 'body', (-12, -5, 0), (0, 0, 0), [
        X(-6, -2, -5, 7, 4, 9, 'stone'), X(-5, 1, -4, 6, 7, 7, 'earth'), X(-6, 6, -5, 7, 6, 8, 'stone'), X(-6, 9, -6, 7, 4, 8, 'fist'),
        X(-6, 12, -6.5, 1.5, 5, 1.5, 'claw'), X(-4, 12, -6.5, 1.5, 5.5, 1.5, 'claw'), X(-2, 12, -6.5, 1.5, 5, 1.5, 'claw'),
        X(-6, 12, 0.5, 1.5, 4, 1.5, 'claw'),
    ]),
    B('right_arm', 'body', (12, -5, 0), (0, 0, 0), [
        X(-1, -2, -5, 7, 4, 9, 'stone', mirror=True), X(-1, 1, -4, 6, 7, 7, 'earth', mirror=True), X(-1, 6, -5, 7, 6, 8, 'stone', mirror=True),
        X(-1, 9, -6, 7, 4, 8, 'fist', mirror=True),
        X(4.5, 12, -6.5, 1.5, 5, 1.5, 'claw'), X(2.5, 12, -6.5, 1.5, 5.5, 1.5, 'claw'), X(0.5, 12, -6.5, 1.5, 5, 1.5, 'claw'),
        X(4.5, 12, 0.5, 1.5, 4, 1.5, 'claw'),
    ]),
    B('left_leg', 'body', (-6, 5, 1), (0, 0, 0), [
        X(-4, 0, -4, 8, 5, 8, 'earth'), X(-4, 4, -6, 8, 3, 10, 'stone'),
        X(-4, 5, -7.5, 2, 2, 2, 'claw'), X(-1, 5, -7.5, 2, 2, 2, 'claw'), X(2, 5, -7.5, 2, 2, 2, 'claw'),
    ]),
    B('right_leg', 'body', (6, 5, 1), (0, 0, 0), [
        X(-4, 0, -4, 8, 5, 8, 'earth', mirror=True), X(-4, 4, -6, 8, 3, 10, 'stone', mirror=True),
        X(-4, 5, -7.5, 2, 2, 2, 'claw'), X(-1, 5, -7.5, 2, 2, 2, 'claw'), X(2, 5, -7.5, 2, 2, 2, 'claw'),
    ]),
]

# палітра GPT-Вія, притемнена й вологіша
SOIL = (56, 52, 36)
SOIL_D = (38, 36, 26)
SOIL_L = (74, 70, 50)
STONE = (88, 95, 84)
STONE_D = (58, 64, 57)
STONE_L = (112, 120, 108)
RUST = (104, 62, 36)
RUST_D = (72, 42, 26)
MOSS = (58, 76, 44)
MOSS_D = (40, 52, 34)
BONE = (178, 168, 136)
BONE_D = (128, 118, 92)
ROOT = (66, 50, 34)
ROOT_D = (42, 32, 22)
ROOT_L = (102, 82, 58)
FLESH = (96, 32, 32)
FLESH_D = (58, 18, 22)
VEIN = (140, 50, 52)
TOOTH = (196, 180, 128)


def soil(f, x, y, fw, fh, b):
    c = SOIL
    k = hh(x // 3, y // 3, 13)
    if k < 2:
        c = SOIL_D
    elif k > 10:
        c = SOIL_L
    if hh(x, y, 53) == 0:
        c = (118, 112, 98)  # камінчик
    # тріщини, з яких сочиться
    if f != 'top' and (x * 3 + y * 7 + b.w) % 41 == 0:
        c = (20, 18, 14)
    # черв'як
    if f in ('front', 'right', 'left') and (y + (x // 4) % 2) % 23 == 0 and hh(x // 8, y, 5) == 0:
        c = (126, 96, 92)
    if f == 'top' and hh(x // 4, y // 4, 5) == 0:
        c = MOSS_D
    return c


def stone(f, x, y, fw, fh, b):
    # кладка з тріснутих брил, іржа стікає донизу
    bx, by = (x + (y // 8 % 2) * 6) // 12, y // 8
    c = STONE if hh(bx, by, 5) else STONE_D
    if y % 8 == 0 or (x + (y // 8 % 2) * 6) % 12 == 0:
        c = (40, 44, 40)
    if hh(x // 2, y // 2, 19) == 0:
        c = STONE_L
    if f != 'top' and hh(x // 2, 0, 9) == 0 and hh(x // 2, y // 6, 3) != 0:
        c = K.mix(c, RUST, .55)  # руді патьоки
    if f == 'top' and hh(x // 3, y // 3, 6) == 0:
        c = MOSS
    return c


def moss_stone(f, x, y, fw, fh, b):
    c = stone(f, x, y, fw, fh, b)
    c = K.mix(c, (36, 44, 36), .5)
    if hh(x // 3, y // 2, 4) == 0 or f == 'top' and hh(x // 2, y // 2, 2) == 0:
        c = MOSS if hh(x, y, 3) else MOSS_D
    if f == 'back' and y > fh - 10 and hh(x // 2, 1, 3) == 0:
        c = MOSS_D  # мох звисає бородою
    return c


def gut(f, x, y, fw, fh, b):
    # кора-шкура черева з поперечними складками
    c = (78, 62, 40) if (y // 3) % 3 else (56, 42, 28)
    if hh(x // 2, y, 11) == 0:
        c = (98, 78, 52)
    return c


def rib(f, x, y, fw, fh, b):
    seg = (x // 10) % 2
    if x % 10 < 2:
        return (34, 30, 24)  # проміжки між ребрами
    return BONE if (y < fh // 2) ^ seg else BONE_D


def spike(f, x, y, fw, fh, b):
    t = y / max(1, fh)
    return K.mix(RUST, (44, 40, 36), t) if t > .2 else (140, 104, 70)


def tendril(f, x, y, fw, fh, b):
    if y % 7 == 3:
        return ROOT_L  # вузлик
    c = ROOT if x % 2 else ROOT_D
    if y > fh - 3:
        c = (150, 128, 100)  # тонкий блідий кінчик
    return c


def iron(f, x, y, fw, fh, b):
    c = (90, 96, 88) if hh(x // 3, y // 3, 7) else (76, 82, 74)
    if f == 'front':
        if (x % 12 in (2,) and y % 12 in (2,)):
            return STONE_L  # ніти
        if (x % 12 == 3 and y % 12 == 3):
            return (40, 42, 40)
        # іржаві «сльози» з-під повік
        if b.w == 16 and b.h == 11 and (abs(x - 15) < 2 or abs(x - 48) < 2) and y > 20 and hh(x, y // 3, 4):
            return RUST if y < 36 else RUST_D
        if hh(x, y, 37) == 0:
            return RUST
    if hh(x // 2, y // 2, 23) == 0:
        c = K.mix(c, RUST, .6)
    if f == 'top' and hh(x // 3, y // 3, 7) == 0:
        c = MOSS_D
    return c


def iron_dark(f, x, y, fw, fh, b):
    c = (54, 58, 54) if hh(x // 2, y // 2, 6) else (70, 52, 40)
    if f == 'front' and x % 8 == 3 and y == fh // 2:
        return STONE_L
    return c


def brow(f, x, y, fw, fh, b):
    c = (48, 52, 48)
    if f == 'front':
        if y in (0, fh - 1):
            return (32, 34, 32)
        if x % 10 == 4 and y == fh // 2:
            return (130, 134, 124)
        if hh(x, y, 9) == 0:
            return RUST_D
    return c


def eye(f, x, y, fw, fh, b):
    if f != 'front':
        return FLESH_D
    cx, cy = fw / 2 - .5, fh / 2 - .5
    r = ((x - cx) / (fw / 2)) ** 2 + ((y - cy) / (fh / 2)) ** 2
    if abs(x - cx) < 1.2 and abs(y - cy) < fh * .42:
        return (12, 6, 4)  # вузька зіниця
    if r < .55:
        return (232, 190, 64) if hh(x, y, 5) else (214, 150, 40)
    if r < 1.05:
        return (176, 40, 30) if (x + y) % 3 else (120, 22, 20)  # налиті кров'ю білки
    return FLESH_D


def eye_glow(f, x, y, fw, fh, b):
    if b.mat != 'eye' or f != 'front':
        return None
    c = eye(f, x, y, fw, fh, b)
    return None if c == FLESH_D else c


def teeth(f, x, y, fw, fh, b):
    if x % 4 == 3 and b.w > 2:
        return (30, 20, 18)
    return TOOTH if y < fh - 2 else (150, 130, 84)


def nail(f, x, y, fw, fh, b):
    return RUST if hh(x, y, 3) else RUST_D


def roots(f, x, y, fw, fh, b):
    lane = (x + int(2 * math.sin(y / 5.0 + x))) % 5
    c = ROOT_D if lane == 0 else ROOT_L if lane == 2 and hh(x, y // 3, 3) else ROOT
    if hh(x // 2, y // 2, 29) == 0:
        c = SOIL_D
    return c


def fist(f, x, y, fw, fh, b):
    c = stone(f, x, y, fw, fh, b)
    if f == 'front' and y > fh - 5:
        c = SOIL_D  # земля під кісточками
    return K.mul(c, .9)


def claw(f, x, y, fw, fh, b):
    t = y / max(1, fh)
    if f == 'bottom':
        return (30, 26, 22)
    return K.mix((40, 34, 28), (170, 156, 120), t * t) if f in ('front', 'right', 'left', 'back') else (52, 44, 36)


def lid(f, x, y, fw, fh, b):
    if f == 'back':
        # внутрішній бік повіки — живе м'ясо з жилами (видно, коли повіки підняті)
        c = FLESH if hh(x // 2, y // 2, 4) else FLESH_D
        if (x + int(3 * math.sin(y / 3.0))) % 9 == 0:
            c = VEIN
        if hh(x, y, 31) == 0:
            c = (170, 140, 110)  # слиз
        return c
    c = (94, 98, 88) if hh(x // 3, y // 2, 6) else (82, 86, 78)
    if x in (0, fw - 1) or y in (0,):
        c = (54, 58, 54)
    if f == 'front' and x % 8 == 3 and y % 8 == 3:
        return STONE_L  # ніти
    if f == 'front' and y > 4 and hh(x // 2, 0, 5) == 0 and hh(x, y // 4, 3):
        c = K.mix(c, RUST, .6)
    if hh(x // 2, y // 2, 41) == 0:
        c = SOIL  # налипла земля
    return c


def lid_rim(f, x, y, fw, fh, b):
    c = (52, 56, 52)
    if f == 'front' and x % 6 == 2:
        return (124, 128, 118)
    return c if hh(x, y, 4) else RUST_D


def lid_tip(f, x, y, fw, fh, b):
    c = lid(f, x, y, fw, fh, b)
    if f != 'back' and (y > fh * .45 or f == 'bottom'):
        c = K.mix(c, SOIL_D, .7)  # волочиться по землі
    return c


BOSS_MATS = dict(earth=soil, stone=stone, moss_stone=moss_stone, gut=gut, rib=rib, spike=spike, tendril=tendril, iron=iron,
                 iron_dark=iron_dark, brow=brow, eye=eye, teeth=teeth, nail=nail, roots=roots, fist=fist, claw=claw, lid=lid,
                 lid_rim=lid_rim, lid_tip=lid_tip)

# ================================================================== слуги

SERVANT = [
    B('body', None, (0, 13, 0), (0.38, 0, 0), [X(-4, -8, -2.5, 8, 9, 5, 'skin'), X(-4.5, -1, -3, 9, 4, 6, 'rag')]),
    B('hump', 'body', (0, -8, 1), (0, 0, 0), [X(-4.5, -2, -1.5, 9, 4, 5, 'rag')]),
    B('head', 'body', (0, -8, -1), (-0.3, 0, 0), [X(-3, -6, -4, 6, 6, 6, 'face'), X(-3.5, -6.5, -1, 7, 4, 3.5, 'hair')]),
    B('horn_l', 'head', (-2.5, -6, -2), (0, 0, -0.35), [X(-0.5, -3, -0.5, 1, 3, 1, 'horn')]),
    B('horn_r', 'head', (2.5, -6, -2), (0, 0, 0.35), [X(-0.5, -3, -0.5, 1, 3, 1, 'horn')]),
    B('arm_l', 'body', (-4.5, -7, 0), (0, 0, 0.1), [X(-1.5, 0, -1, 2, 9, 2, 'skin'), X(-2, 8.5, -1.5, 3, 2, 3, 'hand')]),
    B('arm_r', 'body', (4.5, -7, 0), (0, 0, -0.1), [X(-0.5, 0, -1, 2, 9, 2, 'skin', mirror=True), X(-1, 8.5, -1.5, 3, 2, 3, 'hand', mirror=True)]),
    B('claw_l', 'arm_l', (-0.5, 10.5, 0), (0, 0, 0), [X(-1.5, 0, -1.5, 3, 4, 0.5, 'claw'), X(-1.5, 0, 0, 3, 3, 0.5, 'claw')]),
    B('claw_r', 'arm_r', (0.5, 10.5, 0), (0, 0, 0), [X(-1.5, 0, -1.5, 3, 4, 0.5, 'claw'), X(-1.5, 0, 0, 3, 3, 0.5, 'claw')]),
    B('paw_l', 'arm_l', (-0.5, 8, 0), (0, 0, 0), [X(-2.5, 0, -2.5, 5, 4, 5, 'paw')]),
    B('paw_r', 'arm_r', (0.5, 8, 0), (0, 0, 0), [X(-2.5, 0, -2.5, 5, 4, 5, 'paw', mirror=True)]),
    B('snuff', 'arm_r', (0.5, 9.5, -2), (-0.2, 0, 0), [X(-0.5, -12, -0.5, 1, 15, 1, 'pole'), X(-1.5, -15, -1.5, 3, 3, 3, 'brass')]),
    B('leg_l', None, (-2, 14, 0.5), (0, 0, 0), [X(-1, 0, -1, 2, 9.5, 2, 'skin'), X(-1.5, 9, -2.5, 3, 1, 3.5, 'foot')]),
    B('leg_r', None, (2, 14, 0.5), (0, 0, 0), [X(-1, 0, -1, 2, 9.5, 2, 'skin', mirror=True), X(-1.5, 9, -2.5, 3, 1, 3.5, 'foot', mirror=True)]),
]

KINDS = {
    # гасильник: обвуглений, у кіптяві, очі-жаринки
    'snuffer': dict(skin=(50, 46, 46), skin_d=(30, 28, 30), skin_l=(78, 70, 64), rag=(72, 70, 68), rag_d=(44, 42, 42), eye=(240, 150, 50),
                    hair=(22, 20, 20), mark=(120, 60, 30)),
    # стирач крейди: блідий, як утопленик, у крейді
    'scraper': dict(skin=(150, 150, 138), skin_d=(108, 112, 106), skin_l=(186, 184, 170), rag=(96, 78, 58), rag_d=(66, 52, 40), eye=(170, 214, 220),
                    hair=(64, 62, 58), mark=(90, 110, 120)),
    # повертач: земляний, з мохом
    'turner': dict(skin=(92, 70, 52), skin_d=(62, 46, 34), skin_l=(122, 96, 70), rag=(58, 76, 44), rag_d=(40, 54, 32), eye=(220, 60, 40),
                   hair=(40, 32, 26), mark=(70, 90, 50)),
    # носій повік: кора й корені
    'bearer': dict(skin=(104, 80, 56), skin_d=(72, 54, 38), skin_l=(136, 108, 76), rag=(86, 66, 46), rag_d=(58, 44, 32), eye=(236, 206, 90),
                   hair=(52, 40, 30), mark=(120, 90, 60)),
}


def servant_mats(p):
    def skin(f, x, y, fw, fh, b):
        c = p['skin'] if hh(x // 2, y // 2, 9) else p['skin_d']
        if hh(x // 3, y // 3, 17) == 0:
            c = p['skin_l']
        # жили й ребра
        if (x + int(2 * math.sin(y / 4.0))) % 11 == 0:
            c = K.mix(p['skin_d'], (60, 20, 24), .3)
        if b.h >= 9 and f == 'front' and b.w == 8 and y % 6 == 2 and 4 < x < fw - 4:
            c = p['skin_l']  # ребра на грудях
        if hh(x, y, 61) == 0:
            c = p['mark']  # виразка/пляма
        return c

    def face(f, x, y, fw, fh, b):
        c = skin(f, x, y, fw, fh, b)
        if f != 'front':
            return c
        u, v = x / S, y / S  # у текселях моделі (6×6)
        for ex in (1.6, 4.4):  # запалі очниці і світні очі
            r = ((u - ex) / 1.05) ** 2 + ((v - 2.5) / .7) ** 2
            if r < .35:
                return p['eye'] if r > .08 else (255, 240, 200)
            if r < 1:
                return (20, 14, 14)
        if 1.9 < v < 2.0 + .3 and .4 < u < 5.6:
            return p['skin_d']  # насуплене чоло
        if 2.9 < v < 3.8 and 2.6 < u < 3.4:
            return (30, 22, 22)  # провалений ніс
        if 4.2 < v < 5.4 and 1.0 < u < 5.0:
            if v < 4.6 and int(x) % 3 != 0:
                return (210, 196, 150)  # частокіл зубів
            if v > 5.0 and int(x) % 3 == 1:
                return (190, 176, 130)
            return (26, 10, 12)  # паща
        return c

    def hair(f, x, y, fw, fh, b):
        if f == 'front' and y > 4:
            return None
        if f in ('left', 'right', 'back') and y > fh - 4 and hh(x // 2, 0, 3) == 0:
            return None  # пасма
        return p['hair'] if hh(x // 2, y, 4) else K.mul(p['hair'], 1.35)

    def rag(f, x, y, fw, fh, b):
        c = p['rag'] if (x // 3 + y // 4) % 3 else p['rag_d']
        if hh(x // 4, y // 4, 7) == 0:
            c = K.mul(c, .7)  # латка/діра
        if y >= fh - 4 and hh(x // 2, 0, 3) == 0 and f in ('front', 'back', 'left', 'right'):
            return None  # пошматований край
        return c

    def hand(f, x, y, fw, fh, b):
        c = p['skin_d'] if hh(x // 2, y // 2, 5) else p['skin']
        if f in ('front', 'bottom') and x % 4 == 0:
            return (40, 30, 28)  # між пальцями
        return c

    def foot(f, x, y, fw, fh, b):
        c = hand(f, x, y, fw, fh, b)
        if f == 'front' and x % 4 == 2 and y >= fh - 2:
            return (200, 186, 146)  # кігті
        return c

    def paw(f, x, y, fw, fh, b):
        c = p['skin_d'] if hh(x // 3, y // 3, 4) else p['skin']
        if f == 'front' and y > fh - 5 and x % 5 in (1, 2):
            return (206, 192, 150)  # великі кігті
        if f == 'front' and x % 5 == 0:
            return (34, 26, 24)
        return c

    def claw(f, x, y, fw, fh, b):
        c = K.mix((150, 146, 136), (236, 234, 228), y / max(1, fh))
        return (250, 250, 248) if hh(x, y, 4) == 0 else c  # крейда на пазурах

    def horn(f, x, y, fw, fh, b):
        c = K.mix((200, 186, 150), (90, 76, 56), y / max(1, fh))
        return K.mul(c, .85) if y % 3 == 0 else c

    def pole(f, x, y, fw, fh, b):
        return (92, 66, 40) if y % 9 else (58, 42, 26)

    def brass(f, x, y, fw, fh, b):
        c = (176, 142, 66) if hh(x, y, 4) else (124, 96, 42)
        if y > fh - 3:
            c = (40, 32, 26)  # кіптява
        return c

    return dict(skin=skin, face=face, hair=hair, rag=rag, hand=hand, foot=foot, paw=paw, claw=claw, horn=horn, pole=pole, brass=brass)


def main():
    out = os.path.join(K.ASSETS, 'textures', 'entities')
    model = os.path.join(K.JAVA_MODEL, 'ViyModel.java')
    tw = 256
    used = K.pack(BOSS, tw)
    th = (used + 15) // 16 * 16
    boss = K.paint(BOSS, tw, th, S, BOSS_MATS, seed=11)
    boss.save(os.path.join(out, 'viy.png'))
    glow = K.paint(BOSS, tw, th, S, {m: eye_glow for m in BOSS_MATS}, seed=11, grain=0)
    glow.save(os.path.join(out, 'viy_eyes.png'))
    K.splice(model, 'BOSS', K.layer_method('bossMesh', BOSS, tw, th))
    stw = 64
    sused = K.pack(SERVANT, stw)
    sth = (sused + 15) // 16 * 16
    imgs = {}
    for name, pal in KINDS.items():
        pt = K.paint(SERVANT, stw, sth, S, servant_mats(pal), seed=5)
        pt.save(os.path.join(out, 'viy_servant_' + name + '.png'))
        imgs[name] = pt.img
    K.splice(model, 'SERVANT', K.layer_method('servantMesh', SERVANT, stw, sth))
    if len(sys.argv) > 1:
        lifted = {}
        for s in ('left', 'right'):
            lifted.update({s + '_lid': (-1.49, 0, 0), s + '_mid': (-1.25, 0, 0), s + '_drop': (-1.66, 0, 0), s + '_tip': (-1.5, 0, 0)})
        lifted['jaw'] = (0.35, 0, 0)
        K.preview(BOSS, boss.img, tw, sys.argv[1], poses=(({}, 20), (lifted, 15), ({}, 140)), scale=7, size=(340, 360))
        base, ext = os.path.splitext(sys.argv[1])
        hidden = {'snuffer': ('claw', 'paw', 'horn', 'hump'), 'scraper': ('snuff', 'paw', 'horn', 'hump'),
                  'turner': ('snuff', 'claw', 'hump'), 'bearer': ('snuff', 'claw', 'paw')}
        sheets = []
        for name, img in imgs.items():
            bones = [b for b in SERVANT if not any(b.name.startswith(h) for h in hidden[name])]
            K.M.TW[0] = stw
            sheets.append(K.M.render(K.parts(bones), img, None, yaw=25, pitch=10, scale=10, size=(240, 320), origin=(0.5, 0.92)))
        K.M.sheet(sheets, len(sheets), base + '_servants' + ext)
    print('viy ok, uv rows', used, th, sused, sth)


if __name__ == '__main__':
    main()
