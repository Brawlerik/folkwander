"""Сірий український віл: текстура 256×128 (2× до UV моделі 128×64) під OxModel, лут-таблиця, модель яйця виклику."""
import json
import math
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(os.path.dirname(HERE), 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'mythology_olenchik')
D = os.path.join(RES, 'data', 'mythology_olenchik')
rnd = random.Random(77)
S = 2  # 2 текселі на одиницю моделі (UV моделі лишається 128×64)
img = Image.new('RGBA', (128 * S, 64 * S), (0, 0, 0, 0))

# сіра українська (степова) порода: сріблясто-біла, перед і шия темніші (димчасті), «окуляри» навколо очей,
# чорна морда, чорні копита й китиця хвоста, довгі світлі ліроподібні роги з темними кінчиками
GREY = (206, 204, 196)
LIGHT = (226, 224, 216)
DARK = (122, 120, 116)
SMOKE = (92, 90, 88)
MUZZLE = (44, 40, 40)
HORN = (232, 222, 196)
HORN_TIP = (46, 40, 34)
HOOF = (36, 32, 30)
WOOD = (132, 92, 56)
WOOD_D = (94, 62, 36)
WHITE = (234, 230, 222)
HEAD = None  # біла голова (українська білоголова)
BELLY_WHITE = False  # білі мітки на череві (червона степова, білоголова)
RING = None  # світле кільце навколо морди (лебединська, карпатська бура)
DORSAL = None  # світла смуга вздовж хребта (карпатська бура)
TUFT = (30, 26, 24)

# Окраси справжніх українських порід: (файл, GREY, LIGHT, DARK, SMOKE, MUZZLE, HEAD, BELLY_WHITE, RING, DORSAL, TUFT)
COATS = [
    ('ox', GREY, LIGHT, DARK, SMOKE, MUZZLE, None, False, None, None, TUFT),  # сіра українська (подільська)
    ('ox_red', (152, 64, 40), (176, 88, 56), (116, 46, 30), (96, 38, 26), (150, 104, 92), None, True, None, None, (104, 40, 28)),  # червона степова
    ('ox_lebedyn', (132, 112, 94), (156, 136, 116), (92, 76, 64), (70, 58, 50), (40, 36, 36), None, False, (200, 192, 176), None, (40, 34, 30)),  # лебединська — бура
    ('ox_whitehead', (138, 56, 34), (160, 76, 48), (108, 42, 26), (90, 36, 24), (196, 150, 140), WHITE, True, None, None, WHITE),  # білоголова — червона
    ('ox_whitehead_black', (46, 42, 42), (64, 60, 58), (34, 32, 32), (28, 26, 26), (190, 146, 138), WHITE, True, None, None, WHITE),  # білоголова — чорна
    ('ox_carpathian', (120, 84, 56), (146, 108, 74), (86, 60, 42), (68, 48, 34), (42, 36, 34), None, False, (206, 190, 160), (176, 140, 98), (34, 28, 24)),  # карпатська бура
]


def use(i):
    global GREY, LIGHT, DARK, SMOKE, MUZZLE, HEAD, BELLY_WHITE, RING, DORSAL, TUFT, img, rnd
    _, GREY, LIGHT, DARK, SMOKE, MUZZLE, HEAD, BELLY_WHITE, RING, DORSAL, TUFT = COATS[i]
    img = Image.new('RGBA', (128 * S, 64 * S), (0, 0, 0, 0))
    rnd = random.Random(77 + i)
    NOISE.clear()


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def mul(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3])


NOISE = {}


def hair(c, x, y, key, a=0.05):
    """Шерсть: короткі мазки згори вниз (пасмо 1×3), дрібний шум."""
    k = (key, x, (y + 2 * (x % 2)) // 3)
    if k not in NOISE:
        NOISE[k] = 1 + rnd.uniform(-a, a)
    return mul(c, NOISE[k])


def faces(u, v, w, h, d):
    u, v, w, h, d = u * S, v * S, w * S, h * S, d * S
    return {'up': (u + d, v, w, d), 'down': (u + d + w, v, w, d), 'east': (u, v + d, d, h), 'north': (u + d, v + d, w, h),
            'west': (u + d + w, v + d, d, h), 'south': (u + 2 * d + w, v + d, w, h)}


LIT = {'up': 1.06, 'north': 1.0, 'east': 0.94, 'west': 0.94, 'south': 0.97, 'down': 0.78}


def box(u, v, w, h, d, fn, key='b'):
    """fn(face, x, y, fw, fh) -> колір; x,y у пікселях грані (2×)."""
    for f, (x0, y0, fw, fh) in faces(u, v, w, h, d).items():
        for y in range(fh):
            for x in range(fw):
                c = fn(f, x, y, fw, fh)
                if c:
                    img.putpixel((x0 + x, y0 + y), mul(hair(c, x, y, key + f), LIT[f]) + (255,))


def along(f, x, fw):
    """0 — спереду, 1 — ззаду (для бічних граней довгого тулуба)."""
    t = x / max(1, fw - 1)
    return t if f == 'west' else 1 - t


# тулуб: груди й плечі темні, далі — світлий, круп світлий; ребра, лопатка й маклаки легкою тінню; черево світле
def body(f, x, y, fw, fh):
    if f in ('east', 'west'):
        t = along(f, x, fw)
        c = mix(SMOKE, GREY, (t - 0.18) * 2.4)
        if 0.55 < t < 0.7 and y < fh * 0.75:
            c = mix(c, LIGHT, 0.35)  # опукле ребро світлом
        if 0.4 < t < 0.55 and 6 < y < fh - 6 and (y // 3) % 2 == 0:
            c = mul(c, 0.95)  # ребра
        if 0.82 < t < 0.95 and y < 6:
            c = mul(c, 0.9)  # маклак
        if 0.22 < t < 0.3 and 4 < y < 14:
            c = mul(c, 0.92)  # лопатка
        if y >= fh - 3:
            c = mix(c, LIGHT, 0.25)  # світле черево
        if BELLY_WHITE and 0.22 < t < 0.86:
            edge = fh - 2.5 - 2.2 * math.sin((t - 0.22) / 0.64 * math.pi) - 0.8 * math.sin(x * 0.9)
            if y >= edge:
                c = WHITE  # білі мітки на череві — плавною плямою
        return c
    if f == 'north':
        return mix(SMOKE, DARK, y / fh)
    if f == 'up':
        t = 1 - y / max(1, fh - 1)  # верхня грань: останній рядок прилягає до переду
        c = mix(SMOKE, GREY, (t - 0.18) * 2.4)
        if x in (fw // 2 - 1, fw // 2):
            c = DORSAL if DORSAL else mul(c, 0.92)  # хребет (у бурих — світла смуга)
        return c
    if f == 'down':
        return WHITE if BELLY_WHITE else LIGHT
    if 6 <= x <= fw - 7 and y < 6:
        return mul(GREY, 0.93)  # під хвостом
    return LIGHT if y > fh - 4 else GREY




def dewlap(f, x, y, fw, fh):
    c = mix(SMOKE, DARK, 0.3 + y / fh * 0.5)
    return mul(c, 0.88) if (x + y // 2) % 5 == 0 else c  # складки підгруддя




def head(f, x, y, fw, fh):
    c = HEAD if HEAD else mix(DARK, GREY, 0.35)
    if f == 'north':  # лоб і очі (14×16)
        m = min(x, fw - 1 - x)
        if y <= 1:
            return mul(c, 1.08)  # чубчик між рогами
        if y >= 12:
            return mix(c, MUZZLE, (y - 11) / 4)
        if 4 <= x <= fw - 5 and y >= 7 and x % 3 == 0:
            return mul(c, 0.92)  # кучерики на лобі
        return c
    if f in ('east', 'west'):
        t = along(f, x, fw)  # 0 — до морди
        # око збоку, ближче до морди (як у тура): темне яблуко 2×2 з відблиском у темних «окулярах» сірої породи
        ex = fw - 5 if f == 'east' else 3
        dx, dy = x - ex, y - 5
        if 0 <= dx <= 1 and 0 <= dy <= 1:
            if dy == 0 and dx == (1 if f == 'east' else 0):
                return (238, 232, 222)
            return (22, 18, 18)
        if -2 <= dx <= 3 and -2 <= dy <= 2 and abs(dx - 0.5) + abs(dy - 0.5) <= 4:
            return mix(SMOKE, GREY, 0.3) if HEAD else SMOKE  # «окуляри» (у білоголових — кольорові)
        if HEAD:
            return mul(c, 0.94) if y >= fh - 4 else c
        if y >= fh - 4:
            return mix(c, SMOKE, 0.5)  # щелепа
        return mix(c, DARK, 0.3 - t * 0.3)
    if f == 'up':
        return mul(c, 1.06)
    return mul(c, 0.92) if HEAD else mix(c, SMOKE, 0.5)




def muzzle(f, x, y, fw, fh):
    if f == 'north':
        if y in (2, 3) and x in (2, 3, 6, 7):
            return (14, 12, 12)  # ніздрі
        if y >= 6:
            return mul(MUZZLE, 0.85)
        return mul(MUZZLE, 1.15) if y == 0 else MUZZLE
    if RING and (f == 'up' or f in ('east', 'west') and y < 2):
        return RING  # світле кільце навколо морди
    if f == 'up':
        return mix(MUZZLE, HEAD or DARK, 0.3 + y / fh * 0.4)
    return MUZZLE if f != 'down' else mul(MUZZLE, 0.8)




def ear(f, x, y, fw, fh):
    if f == 'north':
        return (172, 136, 126) if 1 <= x <= fw - 2 and y >= 1 else DARK  # рожеве всередині, облямівка
    return mix(DARK, SMOKE, 0.4)




def horn(stage):
    """Роги: біля голови — кремові з річними кільцями, далі світліші, кінчики чорні."""
    def fn(f, x, y, fw, fh):
        if stage == 0:
            c = mix((206, 194, 168), HORN, x / fw)
            return mul(c, 0.92) if x % 3 == 0 else c
        if stage == 1:
            return mix(HORN, (242, 236, 218), 1 - y / fh)
        return HORN_TIP if y < fh * 0.4 else mix(HORN, HORN_TIP, 0.35)
    return fn




def leg(f, x, y, fw, fh):
    if f == 'down':
        return HOOF
    if f == 'up':
        return DARK
    if y >= fh - 3:
        return HOOF if y >= fh - 2 else mul(HOOF, 1.4)  # копито й вінчик
    if y >= fh - 7:
        return mix(DARK, SMOKE, (y - fh + 7) / 5)  # темні «панчохи»
    return mix(GREY, DARK, 0.15 + y / fh * 0.5)




def yoke(f, x, y, fw, fh):
    c = WOOD_D if x % 12 in (0, 1) and f in ('north', 'south', 'up') else WOOD
    if y == 0 and f != 'down':
        c = mul(c, 1.12)
    if (x * 7 + y * 3) % 11 == 0:
        c = mul(c, 0.88)  # волокна деревини
    return c




def tassel(f, x, y, fw, fh):
    if f == 'up':
        return (196, 160, 60)
    return (168, 36, 30) if x % 2 else (140, 26, 24)



def paint_all():
    box(0, 0, 10, 10, 18, body, 'body')
    box(60, 0, 8, 3, 6, lambda f, x, y, fw, fh: mix(SMOKE, DARK, y / fh * 0.6), 'hump')  # загривок
    box(100, 0, 6, 8, 4, lambda f, x, y, fw, fh: mix(SMOKE, DARK, 0.2 + y / fh * 0.3) if f != 'down' else DARK, 'neck')  # шия
    box(30, 40, 2, 6, 7, dewlap, 'dew')
    box(0, 30, 7, 8, 7, head, 'head')
    box(30, 30, 5, 4, 3, muzzle, 'muz')
    box(50, 30, 3, 2, 1, ear, 'ear')
    box(60, 12, 4, 2, 2, horn(0), 'h0')
    box(74, 12, 2, 5, 2, horn(1), 'h1')
    box(84, 12, 2, 3, 2, horn(2), 'h2')
    box(64, 30, 4, 10, 4, leg, 'leg')
    box(82, 30, 1, 9, 1, lambda f, x, y, fw, fh: mix(GREY, DARK, y / fh), 'tail')
    box(88, 30, 2, 3, 2, lambda f, x, y, fw, fh: TUFT if (x + y) % 3 else mul(TUFT, 1.25 if TUFT[0] < 200 else 0.9), 'tuft')  # китиця хвоста
    box(0, 48, 18, 2, 2, yoke, 'yoke')
    box(100, 14, 1, 7, 1, lambda f, x, y, fw, fh: WOOD_D if y % 4 else mul(WOOD_D, 0.8), 'pin')  # притики ярма
    box(110, 14, 3, 2, 3, tassel, 'tas')  # червона китиця на ярмі


os.makedirs(os.path.join(A, 'textures', 'entities'), exist_ok=True)
for ci in range(len(COATS)):
    use(ci)
    paint_all()
    img.save(os.path.join(A, 'textures', 'entities', COATS[ci][0] + '.png'))

os.makedirs(os.path.join(D, 'loot_tables', 'entities'), exist_ok=True)
smelt = [{'function': 'minecraft:furnace_smelt', 'conditions': [{'condition': 'minecraft:entity_properties', 'entity': 'this',
                                                                  'predicate': {'flags': {'is_on_fire': True}}}]}]
json.dump({'type': 'minecraft:entity', 'pools': [
    {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'minecraft:leather', 'functions': [
        {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 1, 'max': 3}},
        {'function': 'minecraft:looting_enchant', 'count': {'type': 'minecraft:uniform', 'min': 0, 'max': 1}}]}]},
    {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'minecraft:beef', 'functions': [
        {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': 2, 'max': 4}}] + smelt + [
        {'function': 'minecraft:looting_enchant', 'count': {'type': 'minecraft:uniform', 'min': 0, 'max': 1}}]}]}]},
    open(os.path.join(D, 'loot_tables', 'entities', 'ox.json'), 'w', encoding='utf-8'), indent=2)

json.dump({'parent': 'minecraft:item/template_spawn_egg'}, open(os.path.join(A, 'models', 'item', 'ox_spawn_egg.json'), 'w', encoding='utf-8'), indent=2)
print('ox texture ok')
