"""
Генератор моделі Домовика.

Один опис (кістки, кубики, анімації, текстура) ->
  * src/.../client/model/DomovykModel.java       (модель для гри)
  * src/.../client/model/DomovykAnimations.java  (анімації для гри)
  * textures/entities/domovyk.png, domovyk_eyes.png
  * blockbench/domovyk.bbmodel                   (щоб відкрити й редагувати в Blockbench)
  * blockbench/preview_*.png                     (картинки для перевірки)

Запуск:  python domovyk_gen.py
"""
import base64, io, json, math, os, random, uuid

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WS = os.path.dirname(HERE)
JAVA = os.path.join(WS, 'src/main/java/net/mcreator/mythologyolenchik')
TEX = os.path.join(WS, 'src/main/resources/assets/mythology_olenchik/textures/entities')
TW, TH = 64, 32

# ---------------------------------------------------------------- модель
# Координати як у Java-моделях Minecraft: y вниз, земля на y=24, обличчя дивиться в -z.
# pivot — відносно батька; rot — радіани (поза спокою); cube: (u, v, x, y, z, w, h, d, inflate, mirror)
HUNCH = 0.35
BONES = [
    dict(name='domovyk', parent=None, pivot=(0, 24, 0), rot=(0, 0, 0), cubes=[]),
    dict(name='right_leg', parent='domovyk', pivot=(-1, -4, 0), rot=(0, 0, 0), cubes=[
        ('leg', 0, 22, -1, 0, -1, 2, 4, 2, 0.0, False),
        ('foot', 8, 22, -1, 3, -2, 2, 1, 3, 0.02, False)]),
    dict(name='left_leg', parent='domovyk', pivot=(1, -4, 0), rot=(0, 0, 0), cubes=[
        ('leg', 0, 22, -1, 0, -1, 2, 4, 2, 0.0, True),
        ('foot', 8, 22, -1, 3, -2, 2, 1, 3, 0.02, True)]),
    dict(name='body', parent='domovyk', pivot=(0, -4, 0), rot=(HUNCH, 0, 0), cubes=[
        ('torso', 14, 12, -3, -6, -2, 6, 6, 4, 0.0, False),
        ('belt', 34, 12, -3, -2, -2, 6, 1, 4, 0.45, False),
        ('hem', 34, 22, -3, -1, -2, 6, 2, 4, 0.3, False)]),
    dict(name='head', parent='body', pivot=(0, -6, 0), rot=(-HUNCH, 0, 0), cubes=[
        ('head', 0, 0, -3, -6, -3, 6, 6, 6, 0.0, False),
        ('hair', 24, 0, -3, -6, -3, 6, 6, 6, 0.5, False),
        ('brows', 48, 0, -3, -5, -4, 6, 1, 1, 0.0, False),
        ('nose', 48, 2, -1, -4, -4, 2, 2, 1, 0.0, False),
        ('hair_back', 48, 5, -3, 0, 2, 6, 3, 1, 0.0, False)]),
    dict(name='beard', parent='head', pivot=(0, -2, -3), rot=(0.12, 0, 0), cubes=[
        ('beard', 0, 12, -3, 0, -1.2, 6, 6, 1, 0.0, False)]),
    dict(name='right_arm', parent='body', pivot=(-4, -5, 0), rot=(-HUNCH, 0, 0.06), cubes=[
        ('arm', 54, 12, -1, -1, -1, 2, 7, 2, 0.0, False)]),
    dict(name='pipe', parent='right_arm', pivot=(0, 5.2, -1.4), rot=(-1.31, 0, 0), cubes=[
        ('pipe_bowl', 26, 22, -1, -1, -1, 2, 2, 2, 0.0, False),
        ('pipe_stem', 18, 22, -0.5, -0.5, -4, 1, 1, 3, 0.0, False)]),
    dict(name='broom', parent='right_arm', pivot=(0, 5.5, -0.5), rot=(0, 0.6, 1.5708), cubes=[
        ('broom_stick', 0, 28, -6, -0.5, -0.5, 8, 1, 1, 0.0, False),
        ('broom_head', 20, 28, 2, -1.5, -0.5, 4, 3, 1, 0.15, False)]),
    dict(name='left_arm', parent='body', pivot=(4, -5, 0), rot=(-HUNCH, 0, -0.06), cubes=[
        ('arm', 54, 12, -1, -1, -1, 2, 7, 2, 0.0, True)]),
]
BONE = {b['name']: b for b in BONES}


def face_rects(u, v, w, h, d):
    return {
        'up': (u + d, v, w, d), 'down': (u + d + w, v, w, d),
        'west': (u, v + d, d, h), 'north': (u + d, v + d, w, h),
        'east': (u + d + w, v + d, d, h), 'south': (u + 2 * d + w, v + d, w, h),
    }


# ---------------------------------------------------------------- текстура
rnd = random.Random(1907)
C = lambda s: tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
SKIN = [C('#7c5440'), C('#956650'), C('#a8775c'), C('#b98a6c'), C('#c79b7c')]
HAIR = [C('#5c5a55'), C('#7b7872'), C('#99958d'), C('#b5b1a8'), C('#cdc9bf'), C('#e1ddd3')]
LINEN = [C('#8f8670'), C('#a99f87'), C('#bdb39a'), C('#cdc4ab'), C('#dbd3bc')]
RED = [C('#5a1613'), C('#80231c'), C('#a0322a'), C('#b8443a')]
DARK = C('#271c17')
TROUS = [C('#2f2925'), C('#3b342f'), C('#48403a'), C('#544b43')]
BAST = [C('#6e5530'), C('#8a6c3c'), C('#a6864d'), C('#bf9f62')]
WOOD = [C('#33200f'), C('#4a2f18'), C('#623f21'), C('#7a522d')]
EYE = C('#d8a531')
EYE_GLOW = C('#ffd65c')
NONE = (0, 0, 0, 0)

tex = Image.new('RGBA', (TW, TH), NONE)
eyes = Image.new('RGBA', (TW, TH), NONE)
P = tex.load()


def noisy(pal, lo=1, hi=None, x=0, y=0):
    hi = len(pal) - 1 if hi is None else hi
    return pal[max(0, min(len(pal) - 1, rnd.randint(lo, hi)))]


def fill(rect, fn):
    x0, y0, w, h = rect
    for j in range(h):
        for i in range(w):
            c = fn(i, j, w, h)
            if c is not None:
                P[x0 + i, y0 + j] = c


def cube_rects(bone, cname):
    for c in BONE[bone]['cubes']:
        if c[0] == cname:
            return face_rects(c[1], c[2], c[6], c[7], c[8])


def hair_px(i, j, w=0, h=0):
    # пасма: стовпці трохи різні, світлі зверху
    base = 2 + ((i * 7 + 3) % 3 == 0) - (j > 3 and rnd.random() < 0.3)
    return HAIR[max(0, min(5, base + rnd.choice([0, 0, 1, -1])))]


def skin_px(i, j, w=0, h=0):
    return SKIN[rnd.choice([1, 2, 2, 3, 3])]


# --- голова
r = cube_rects('head', 'head')
for f in ('up', 'down', 'west', 'east', 'south'):
    fill(r[f], skin_px)
for f in ('west', 'east'):
    x0, y0, w, h = r[f]
    for j in range(h):
        for i in range(w):
            front = (w - 1 - i) if f == 'west' else i  # 0 = біля обличчя
            if j >= 4 or (front <= 1 and j >= 2):
                P[x0 + i, y0 + j] = hair_px(i, j)
    # вухо
    ex = x0 + (2 if f == 'west' else w - 3)
    P[ex, y0 + 2] = SKIN[1]
    P[ex, y0 + 3] = SKIN[0]
fill(r['south'], hair_px)
face = [
    'sSSSSs',
    'dddddd',
    'sEssEs',
    'cbssbc',
    'hhhhhh',
    'hhhhhh',
]
x0, y0, w, h = r['north']
for j, row in enumerate(face):
    for i, ch in enumerate(row):
        c = {'s': SKIN[2], 'S': SKIN[3], 'd': SKIN[0], 'E': EYE, 'c': SKIN[1], 'b': SKIN[4], 'h': None}[ch]
        P[x0 + i, y0 + j] = c if c else hair_px(i, j)
        if ch == 'E':
            eyes.putpixel((x0 + i, y0 + j), EYE_GLOW)
# зморшки на лобі
P[x0 + 1, y0] = SKIN[1]; P[x0 + 4, y0] = SKIN[1]

# --- волосся (накладка): лисина зверху, довгі пасма з боків і ззаду, чуб спереду
r = cube_rects('head', 'hair')
x0, y0, w, h = r['up']
for j in range(h):
    for i in range(w):
        bald = 1 <= i <= 4 and 1 <= j <= 4 and not (i in (1, 4) and j in (1, 4))
        if not bald:
            P[x0 + i, y0 + j] = hair_px(i, j)
x0, y0, w, h = r['north']
for i in range(w):
    P[x0 + i, y0] = hair_px(i, 0)
for i in (0, 5):
    P[x0 + i, y0 + 1] = hair_px(i, 1)
    P[x0 + i, y0 + 2] = hair_px(i, 2)
for f in ('west', 'east'):
    x0, y0, w, h = r[f]
    for j in range(h):
        for i in range(w):
            front = (w - 1 - i) if f == 'west' else i
            if front >= 2 or j <= 1 or (front == 1 and j <= 3):
                if not (front == 3 and j in (2, 3)):  # вухо визирає з-під волосся
                    P[x0 + i, y0 + j] = hair_px(i, j)
fill(r['south'], hair_px)

# --- брови: кошлаті, сиві
r = cube_rects('head', 'brows')
fill(r['north'], lambda i, j, w, h: [HAIR[4], HAIR[5], HAIR[3], HAIR[3], HAIR[5], HAIR[4]][i])
for f in ('up', 'down', 'west', 'east', 'south'):
    fill(r[f], lambda i, j, w, h: HAIR[rnd.choice([2, 3, 4])])

# --- ніс: великий, червонуватий
r = cube_rects('head', 'nose')
fill(r['north'], lambda i, j, w, h: [[C('#b97d63'), C('#c98d70')], [C('#a46a52'), C('#b07459')]][j][i])
for f in ('up', 'west', 'east', 'south'):
    fill(r[f], lambda i, j, w, h: SKIN[2])
fill(r['down'], lambda i, j, w, h: SKIN[0])

# --- пасма на потилиці
r = cube_rects('head', 'hair_back')
for f in r:
    fill(r[f], lambda i, j, w, h: None if (j == h - 1 and i % 2 == 1 and f in ('south', 'north')) else hair_px(i, j))

# --- борода: вуса зверху, звужується донизу
r = cube_rects('beard', 'beard')
shape = [
    'mmmmmm',
    'mmhhmm',
    'hhhhhh',
    'hhhhhh',
    '.hhhh.',
    '..hh..',
]
for f in ('north', 'south'):
    x0, y0, w, h = r[f]
    for j, row in enumerate(shape):
        for i, ch in enumerate(row):
            if ch == '.':
                continue
            if ch == 'm':
                P[x0 + i, y0 + j] = HAIR[5] if (i + j) % 2 else HAIR[4]
            else:
                P[x0 + i, y0 + j] = HAIR[rnd.choice([2, 3, 3, 4]) - (1 if j >= 4 else 0)]
for f in ('west', 'east'):
    x0, y0, w, h = r[f]
    for j in range(h):
        if j < 4:
            P[x0, y0 + j] = HAIR[3]
fill(r['up'], lambda i, j, w, h: HAIR[4])
fill(r['down'], lambda i, j, w, h: HAIR[2] if 2 <= i <= 3 else None)

# --- сорочка
r = cube_rects('body', 'torso')
for f in r:
    fill(r[f], lambda i, j, w, h: LINEN[rnd.choice([1, 2, 2, 3, 3, 4])])
x0, y0, w, h = r['north']
for j in range(3):  # вишита пазуха
    P[x0 + 2, y0 + j] = RED[2] if j % 2 == 0 else RED[1]
    P[x0 + 3, y0 + j] = RED[1] if j % 2 == 0 else RED[3]
for i in range(w):  # комір
    P[x0 + i, y0] = RED[1] if i in (0, 5) else P[x0 + i, y0]
x0, y0, w, h = r['up']
for i in range(w):
    P[x0 + i, y0 + h - 1] = RED[1] if i % 2 else RED[2]  # комір згори
# складки ззаду
x0, y0, w, h = r['south']
for j in range(h):
    P[x0 + 2, y0 + j] = LINEN[1]

# --- пояс: червоний, тканий
r = cube_rects('body', 'belt')
for f in r:
    fill(r[f], lambda i, j, w, h: RED[rnd.choice([1, 2, 2])])
x0, y0, w, h = r['north']
P[x0 + 4, y0] = RED[3]  # вузол

# --- поділ сорочки з вишитою облямівкою
r = cube_rects('body', 'hem')
for f in r:
    fill(r[f], lambda i, j, w, h: LINEN[rnd.choice([1, 2, 3, 3])])
for f in ('north', 'south', 'west', 'east'):
    x0, y0, w, h = r[f]
    for i in range(w):
        P[x0 + i, y0 + h - 1] = RED[2] if i % 2 == 0 else LINEN[4]

# --- руки: рукав, вишитий манжет, кошлата кисть
r = cube_rects('right_arm', 'arm')
for f in ('north', 'south', 'west', 'east'):
    x0, y0, w, h = r[f]
    for j in range(h):
        for i in range(w):
            if j <= 3:
                P[x0 + i, y0 + j] = LINEN[rnd.choice([1, 2, 3, 3])]
            elif j == 4:
                P[x0 + i, y0 + j] = RED[2] if (i + (f == 'west')) % 2 == 0 else RED[1]
            elif j == 5:
                P[x0 + i, y0 + j] = HAIR[1] if (i + j) % 2 else SKIN[1]
            else:
                P[x0 + i, y0 + j] = SKIN[2] if i % 2 else SKIN[1]
fill(r['up'], lambda i, j, w, h: LINEN[2])
fill(r['down'], lambda i, j, w, h: SKIN[1])

# --- ноги: штани, онучі
r = cube_rects('right_leg', 'leg')
for f in ('north', 'south', 'west', 'east'):
    x0, y0, w, h = r[f]
    for j in range(h):
        for i in range(w):
            if j <= 1:
                P[x0 + i, y0 + j] = TROUS[rnd.choice([1, 2, 2, 3])]
            else:
                P[x0 + i, y0 + j] = BAST[1] if (i + j) % 2 == 0 else LINEN[2]  # онуча, перехрещена мотузком
fill(r['up'], lambda i, j, w, h: TROUS[2])
fill(r['down'], lambda i, j, w, h: LINEN[1])

# --- постоли (личаки)
r = cube_rects('right_leg', 'foot')
for f in r:
    fill(r[f], lambda i, j, w, h: BAST[1 + ((i + j) % 2) + (rnd.random() < 0.2)])

# --- люлька
r = cube_rects('pipe', 'pipe_stem')
for f in r:
    fill(r[f], lambda i, j, w, h: WOOD[2 + (i % 2)])
r = cube_rects('pipe', 'pipe_bowl')
for f in r:
    fill(r[f], lambda i, j, w, h: WOOD[1 + ((i + j) % 2)])
x0, y0, w, h = r['up']
P[x0, y0] = WOOD[0]; P[x0 + 1, y0] = C('#c85a1e'); P[x0, y0 + 1] = C('#e8902e'); P[x0 + 1, y0 + 1] = WOOD[0]
eyes.putpixel((x0 + 1, y0), C('#ff7a2a')); eyes.putpixel((x0, y0 + 1), C('#ffb040'))


# --- віник
r = cube_rects('broom', 'broom_stick')
for f in r:
    fill(r[f], lambda i, j, w, h: WOOD[2 + ((i // 2) % 2)])
r = cube_rects('broom', 'broom_head')
for f in r:
    # червона перев'язка — впоперек віника, там, де віхоть прив'язаний до держака (бік x-min):
    # на north/up/down це перший стовпчик, на south — останній, торець west — увесь
    def broom_px(i, j, w, h, f=f):
        band = f == 'west' or (f in ('north', 'up', 'down') and i == 0) or (f == 'south' and i == w - 1)
        return RED[2] if band else BAST[(1 + (j % 2 == 0) + (rnd.random() < 0.3)) % 4]
    fill(r[f], broom_px)


# ---------------------------------------------------------------- анімації
# Значення в градусах / пікселях / множниках, ДОДАЮТЬСЯ до пози спокою (як у Mojang KeyframeAnimations).
# канали: rot, pos, scale; кожен ключ: (час_с, (x, y, z), 'linear'|'smooth')
def k(t, x, y, z, i='smooth'):
    return (t, (x, y, z), i)


ANIMS = {
    # курить люльку: підносить до рота, затягується (голова назад), видихає
    'SMOKE': dict(length=4.0, loop=False, bones={
        'right_arm': {'rot': [k(0, 0, 0, 0), k(0.6, -112, -28, 8), k(1.3, -116, -28, 8), k(2.2, -116, -28, 8), k(2.6, -100, -24, 6), k(3.3, 0, 0, 0)]},
        'head': {'rot': [k(0, 0, 0, 0), k(0.6, 6, 0, 0), k(1.3, -14, 0, 0), k(2.2, -16, 0, 0), k(2.6, 8, 0, 0), k(3.0, 4, 0, 0), k(3.6, 0, 0, 0)]},
        'body': {'rot': [k(0, 0, 0, 0), k(1.3, -6, 0, 0), k(2.2, -7, 0, 0), k(2.6, 4, 0, 0), k(3.6, 0, 0, 0)]},
        'left_arm': {'rot': [k(0, 0, 0, 0), k(0.8, -25, 0, -8), k(3.0, -25, 0, -8), k(3.6, 0, 0, 0)]},
        'beard': {'rot': [k(0, 0, 0, 0), k(1.3, -10, 0, 0), k(2.6, 6, 0, 0), k(3.4, 0, 0, 0)]},
    }),
    # нишпорить у скрині: нахиляється, гребе руками навперемінку, озирається, жбурляє через плече
    'RUMMAGE': dict(length=2.0, loop=False, bones={
        'body': {'rot': [k(0, 0, 0, 0), k(0.25, 30, 0, 0), k(1.5, 30, 0, 0), k(1.7, 10, 0, 0), k(2.0, 0, 0, 0)]},
        'head': {'rot': [k(0, 0, 0, 0), k(0.25, -20, 0, 0), k(0.6, -20, 15, 0), k(0.9, -20, -15, 0), k(1.2, -20, 10, 0), k(1.5, -10, 0, 0), k(2.0, 0, 0, 0)]},
        'right_arm': {'rot': [k(0, 0, 0, 0), k(0.25, -80, 0, 0), k(0.45, -45, 0, 0), k(0.65, -85, 0, 0), k(0.85, -45, 0, 0), k(1.05, -85, 0, 0), k(1.25, -45, 0, 0),
                              k(1.5, -60, 0, 0), k(1.7, -170, 0, 15, 'linear'), k(2.0, 0, 0, 0)]},
        'left_arm': {'rot': [k(0, 0, 0, 0), k(0.25, -45, 0, 0), k(0.45, -85, 0, 0), k(0.65, -45, 0, 0), k(0.85, -85, 0, 0), k(1.05, -45, 0, 0), k(1.25, -85, 0, 0),
                             k(1.5, -50, 0, 0), k(2.0, 0, 0, 0)]},
        'right_leg': {'rot': [k(0, 0, 0, 0), k(0.25, -15, 0, 0), k(1.6, -15, 0, 0), k(2.0, 0, 0, 0)]},
        'left_leg': {'rot': [k(0, 0, 0, 0), k(0.25, 10, 0, 0), k(1.6, 10, 0, 0), k(2.0, 0, 0, 0)]},
        'beard': {'rot': [k(0, 0, 0, 0), k(0.25, -25, 0, 0), k(1.5, -25, 0, 0), k(2.0, 0, 0, 0)]},
    }),
    # жує: обидві руки біля рота, голова кивaє в такт
    'EAT': dict(length=1.6, loop=False, bones={
        'right_arm': {'rot': [k(0, 0, 0, 0), k(0.25, -100, -30, 0), k(1.3, -100, -30, 0), k(1.6, 0, 0, 0)]},
        'left_arm': {'rot': [k(0, 0, 0, 0), k(0.25, -100, 30, 0), k(1.3, -100, 30, 0), k(1.6, 0, 0, 0)]},
        'head': {'rot': [k(0, 0, 0, 0), k(0.3, 10, 0, 0), k(0.45, 2, 0, 0), k(0.6, 10, 0, 0), k(0.75, 2, 0, 0), k(0.9, 10, 0, 0), k(1.05, 2, 0, 0),
                         k(1.2, 10, 0, 0), k(1.6, 0, 0, 0)]},
        'beard': {'rot': [k(0, 0, 0, 0), k(0.3, -6, 0, 0), k(0.45, 4, 0, 0), k(0.6, -6, 0, 0), k(0.75, 4, 0, 0), k(0.9, -6, 0, 0), k(1.05, 4, 0, 0),
                          k(1.2, -6, 0, 0), k(1.6, 0, 0, 0)]},
    }),
    # зникає: крутиться дзиґою й стискається в ніщо (тримає останній кадр, доки не з'явиться в іншому місці)
    'TELEPORT_OUT': dict(length=0.45, loop=False, bones={
        'domovyk': {'rot': [k(0, 0, 0, 0, 'linear'), k(0.45, 0, 900, 0, 'linear')],
                    'scale': [k(0, 1, 1, 1), k(0.15, 1.15, 0.85, 1.15), k(0.45, 0, 0, 0)],
                    'pos': [k(0, 0, 0, 0), k(0.45, 0, 4, 0)]},
        'right_arm': {'rot': [k(0, 0, 0, 0), k(0.15, 0, 0, 80)]},
        'left_arm': {'rot': [k(0, 0, 0, 0), k(0.15, 0, 0, -80)]},
    }),
    # з'являється: розкручується з точки, трохи «пружинить»
    'TELEPORT_IN': dict(length=0.6, loop=False, bones={
        'domovyk': {'rot': [k(0, 0, -720, 0, 'linear'), k(0.45, 0, 0, 0)],
                    'scale': [k(0, 0, 0, 0), k(0.35, 1.15, 1.15, 1.15), k(0.45, 1.2, 0.85, 1.2), k(0.6, 1, 1, 1)],
                    'pos': [k(0, 0, 4, 0), k(0.35, 0, 0, 0)]},
        'right_arm': {'rot': [k(0, 0, 0, 80), k(0.45, 0, 0, 0)]},
        'left_arm': {'rot': [k(0, 0, 0, -80), k(0.45, 0, 0, 0)]},
        'beard': {'rot': [k(0, 0, 0, 0), k(0.35, -30, 0, 0), k(0.6, 0, 0, 0)]},
    }),
    # задуває вогник: набирає повітря, витягує шию й дме
    'BLOW': dict(length=1.2, loop=False, bones={
        'body': {'rot': [k(0, 0, 0, 0), k(0.35, -10, 0, 0), k(0.6, 20, 0, 0), k(0.9, 20, 0, 0), k(1.2, 0, 0, 0)]},
        'head': {'rot': [k(0, 0, 0, 0), k(0.35, -15, 0, 0), k(0.6, 5, 0, 0), k(0.9, 5, 0, 0), k(1.2, 0, 0, 0)],
                 'pos': [k(0, 0, 0, 0), k(0.6, 0, 0, -1), k(0.9, 0, 0, -1), k(1.2, 0, 0, 0)]},
        'right_arm': {'rot': [k(0, 0, 0, 0), k(0.35, 20, 0, 10), k(0.6, 40, 0, 20), k(0.9, 40, 0, 20), k(1.2, 0, 0, 0)]},
        'left_arm': {'rot': [k(0, 0, 0, 0), k(0.35, 20, 0, -10), k(0.6, 40, 0, -20), k(0.9, 40, 0, -20), k(1.2, 0, 0, 0)]},
        'beard': {'rot': [k(0, 0, 0, 0), k(0.6, -40, 0, 0), k(0.9, -35, 0, 0), k(1.2, 0, 0, 0)]},
    }),
    # штовхає / смикає (двері): замах і ривок обома руками, крок уперед
    'SHOVE': dict(length=0.9, loop=False, bones={
        'body': {'rot': [k(0, 0, 0, 0), k(0.2, -12, 0, 0), k(0.35, 25, 0, 0), k(0.6, 20, 0, 0), k(0.9, 0, 0, 0)]},
        'right_arm': {'rot': [k(0, 0, 0, 0), k(0.2, 30, 0, 0), k(0.35, -105, 0, 0, 'linear'), k(0.6, -90, 0, 0), k(0.9, 0, 0, 0)]},
        'left_arm': {'rot': [k(0, 0, 0, 0), k(0.2, 30, 0, 0), k(0.35, -105, 0, 0, 'linear'), k(0.6, -90, 0, 0), k(0.9, 0, 0, 0)]},
        'right_leg': {'rot': [k(0, 0, 0, 0), k(0.35, -30, 0, 0), k(0.9, 0, 0, 0)]},
        'left_leg': {'rot': [k(0, 0, 0, 0), k(0.35, 20, 0, 0), k(0.9, 0, 0, 0)]},
        'head': {'rot': [k(0, 0, 0, 0), k(0.35, -15, 0, 0), k(0.9, 0, 0, 0)]},
    }),
    # мете віником: обидві руки тримають держак, віник ходить з боку в бік, дід нахилився
    'SWEEP': dict(length=1.2, loop=True, bones={
        'body': {'rot': [k(0, 18, -8, 0), k(0.6, 18, 8, 0), k(1.2, 18, -8, 0)]},
        'head': {'rot': [k(0, -12, 6, 0), k(0.6, -12, -6, 0), k(1.2, -12, 6, 0)]},
        'right_arm': {'rot': [k(0, -40, 25, 0), k(0.6, -40, -25, 0), k(1.2, -40, 25, 0)]},
        'left_arm': {'rot': [k(0, -55, 30, -25), k(0.6, -55, -20, -25), k(1.2, -55, 30, -25)]},
        'broom': {'rot': [k(0, 0, 0, -25), k(0.6, 0, 0, 25), k(1.2, 0, 0, -25)]},
        'right_leg': {'rot': [k(0, -10, 0, 0), k(0.6, 5, 0, 0), k(1.2, -10, 0, 0)]},
        'left_leg': {'rot': [k(0, 5, 0, 0), k(0.6, -10, 0, 0), k(1.2, 5, 0, 0)]},
        'beard': {'rot': [k(0, -8, 0, 4), k(0.6, -8, 0, -4), k(1.2, -8, 0, 4)]},
    }),
    # ховає люльку за спину й бере віник (або навпаки): рука йде за спину, тоді вперед уже з іншим
    'SWAP': dict(length=0.8, loop=False, bones={
        'right_arm': {'rot': [k(0, 0, 0, 0), k(0.3, 70, 0, 25), k(0.4, 70, 0, 25), k(0.7, -30, 0, 0), k(0.8, 0, 0, 0)]},
        'body': {'rot': [k(0, 0, 0, 0), k(0.3, 0, -20, 0), k(0.4, 0, -20, 0), k(0.8, 0, 0, 0)]},
        'head': {'rot': [k(0, 0, 0, 0), k(0.3, 5, -25, 0), k(0.5, 5, -10, 0), k(0.8, 0, 0, 0)]},
    }),
    # сидить на долівці: ноги витягнуті вперед, руки на колінах, спокійно дихає й роззирається
    'SIT': dict(length=6.0, loop=True, bones={
        'domovyk': {'pos': [k(0, 0, -3.5, 0), k(6.0, 0, -3.5, 0)]},
        'right_leg': {'rot': [k(0, -85, 8, 0), k(6.0, -85, 8, 0)]},
        'left_leg': {'rot': [k(0, -85, -8, 0), k(6.0, -85, -8, 0)]},
        'body': {'rot': [k(0, -12, 0, 0), k(3.0, -9, 0, 0), k(6.0, -12, 0, 0)]},
        'right_arm': {'rot': [k(0, -30, 0, 10), k(6.0, -30, 0, 10)]},
        'left_arm': {'rot': [k(0, -30, 0, -10), k(6.0, -30, 0, -10)]},
        'head': {'rot': [k(0, 8, 0, 0), k(1.5, 8, 20, 0), k(3.0, 4, 0, 0), k(4.5, 8, -20, 0), k(6.0, 8, 0, 0)]},
    }),
    # дрімає сидячи: голова звісилась на груди, повільно кивaє, борода ворушиться від хропіння
    'DOZE': dict(length=4.0, loop=True, bones={
        'domovyk': {'pos': [k(0, 0, -3.5, 0), k(4.0, 0, -3.5, 0)]},
        'right_leg': {'rot': [k(0, -85, 8, 0), k(4.0, -85, 8, 0)]},
        'left_leg': {'rot': [k(0, -85, -8, 0), k(4.0, -85, -8, 0)]},
        'body': {'rot': [k(0, 5, 0, 0), k(2.0, 9, 0, 0), k(4.0, 5, 0, 0)]},
        'right_arm': {'rot': [k(0, -20, 0, 20), k(4.0, -20, 0, 20)]},
        'left_arm': {'rot': [k(0, -20, 0, -20), k(4.0, -20, 0, -20)]},
        'head': {'rot': [k(0, 25, 0, 6), k(2.0, 35, 0, 6), k(2.3, 22, 0, 6), k(4.0, 25, 0, 6)]},
        'beard': {'rot': [k(0, 0, 0, 0), k(2.0, -6, 0, 0), k(2.3, 4, 0, 0), k(4.0, 0, 0, 0)]},
    }),
    # говорить: жестикулює однією рукою, кивaє (зациклено, поки відкритий діалог)
    'TALK': dict(length=3.0, loop=True, bones={
        'left_arm': {'rot': [k(0, -10, 0, 0), k(0.5, -60, 15, -10), k(1.0, -40, 0, -5), k(1.5, -65, -10, -10), k(2.2, -15, 0, 0), k(3.0, -10, 0, 0)]},
        'head': {'rot': [k(0, 0, 0, 0), k(0.5, 6, 0, 4), k(1.0, -2, 0, 0), k(1.5, 6, 0, -4), k(2.2, 0, 0, 0), k(3.0, 0, 0, 0)]},
        'beard': {'rot': [k(0, 0, 0, 0), k(0.5, 5, 0, 0), k(1.0, -3, 0, 0), k(1.5, 5, 0, 0), k(3.0, 0, 0, 0)]},
    }),
}


import anims_extra
ANIMS.update(anims_extra.ACT)
ANIMS.update(anims_extra.EXTRA)


# ---------------------------------------------------------------- прев'ю (простий рендер, щоб побачити результат)
def rot_matrix(x, y, z):
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


def sample(keys, t):
    if t <= keys[0][0]:
        return np.array(keys[0][1], float)
    for a, b in zip(keys, keys[1:]):
        if a[0] <= t <= b[0]:
            f = (t - a[0]) / max(1e-6, b[0] - a[0])
            if b[2] == 'smooth':
                f = f * f * (3 - 2 * f)
            return np.array(a[1], float) * (1 - f) + np.array(b[1], float) * f
    return np.array(keys[-1][1], float)


def pose(anim=None, t=0.0):
    """Повертає {bone: (M 3x3, translation, scale)} у координатах моделі."""
    out = {}
    for b in BONES:
        rot = np.array(b['rot'], float)
        pos = np.array(b['pivot'], float)
        scl = np.ones(3)
        if anim:
            ch = ANIMS[anim]['bones'].get(b['name'], {})
            if 'rot' in ch:
                rot = rot + np.radians(sample(ch['rot'], t))
            if 'pos' in ch:
                pv = sample(ch['pos'], t)
                pos = pos + np.array([pv[0], -pv[1], pv[2]])
            if 'scale' in ch:
                scl = sample(ch['scale'], t)
        R = rot_matrix(*rot) @ np.diag(scl)
        if b['parent']:
            PM, PT = out[b['parent']]
            out[b['name']] = (PM @ R, PT + PM @ pos)
        else:
            out[b['name']] = (R, pos)
    return out


def render(anim=None, t=0.0, yaw=0.0, scale=14, size=(300, 340)):
    img = np.zeros((size[1], size[0], 4), np.uint8)
    img[..., :3] = (58, 62, 70)
    img[..., 3] = 255
    zbuf = np.full((size[1], size[0]), 1e9)
    tx = np.array(tex)
    Y = rot_matrix(0, yaw, 0)
    ps = pose(anim, t)
    for b in BONES:
        M, T = ps[b['name']]
        for (cname, u, v, x, y, z, w, h, d, infl, mirror) in b['cubes']:
            lo = np.array([x - infl, y - infl, z - infl]); hi = np.array([x + w + infl, y + h + infl, z + d + infl])
            rects = face_rects(u, v, w, h, d)
            if mirror:
                rects['west'], rects['east'] = rects['east'], rects['west']
            for fname, (fx, fy, fw, fh) in rects.items():
                for j in range(fh):
                    for i in range(fw):
                        col = tx[fy + j, fx + i]
                        if col[3] < 128:
                            continue
                        for su in (0.17, 0.5, 0.83):
                            for sv in (0.17, 0.5, 0.83):
                                a, c = (i + su) / fw, (j + sv) / fh
                                if mirror and fname in ('north', 'south', 'up', 'down'):
                                    a = 1 - a
                                X = lo[0] + (hi[0] - lo[0]) * a
                                Yy = lo[1] + (hi[1] - lo[1]) * c
                                Zf = lo[2] + (hi[2] - lo[2]) * a
                                if fname == 'north':
                                    p = (X, Yy, lo[2])
                                elif fname == 'south':
                                    p = (hi[0] - (hi[0] - lo[0]) * a, Yy, hi[2])
                                elif fname == 'west':
                                    p = (lo[0], Yy, hi[2] - (hi[2] - lo[2]) * a)
                                elif fname == 'east':
                                    p = (hi[0], Yy, Zf)
                                elif fname == 'up':
                                    p = (X, lo[1], hi[2] - (hi[2] - lo[2]) * c)
                                else:
                                    p = (X, hi[1], lo[2] + (hi[2] - lo[2]) * c)
                                wp = Y @ (T + M @ np.array(p))
                                sx = int(size[0] / 2 + wp[0] * scale)
                                sy = int(size[1] - 20 - (24 - wp[1]) * scale)
                                light = {'north': 1.0, 'south': 0.7, 'west': 0.8, 'east': 0.8, 'up': 1.05, 'down': 0.6}[fname]
                                for dy in range(-int(scale / 5), int(scale / 5) + 1):
                                    for dx in range(-int(scale / 5), int(scale / 5) + 1):
                                        px_, py_ = sx + dx, sy + dy
                                        if 0 <= px_ < size[0] and 0 <= py_ < size[1] and wp[2] < zbuf[py_, px_]:
                                            zbuf[py_, px_] = wp[2]
                                            img[py_, px_, :3] = np.clip(col[:3] * light, 0, 255)
    return Image.fromarray(img)


# ---------------------------------------------------------------- Java
def fj(v):
    s = ('%.4f' % v).rstrip('0').rstrip('.')
    if s in ('-0', ''):
        s = '0'
    return s + 'F'


def java_model():
    lines = []
    for b in BONES:
        parent = 'partdefinition' if b['parent'] is None else b['parent']
        cubes = ''
        for (cname, u, v, x, y, z, w, h, d, infl, mirror) in b['cubes']:
            cubes += '.texOffs(%d, %d)%s.addBox(%s, %s, %s, %s, %s, %s, new CubeDeformation(%s))%s' % (
                u, v, '.mirror()' if mirror else '', fj(x), fj(y), fj(z), fj(w), fj(h), fj(d), fj(infl), '.mirror(false)' if mirror else '')
        px, py, pz = b['pivot']
        rx, ry, rz = b['rot']
        lines.append('\t\tPartDefinition %s = %s.addOrReplaceChild("%s", CubeListBuilder.create()%s,\n\t\t\t\tPartPose.offsetAndRotation(%s, %s, %s, %s, %s, %s));' % (
            b['name'], parent, b['name'], cubes, fj(px), fj(py), fj(pz), fj(rx), fj(ry), fj(rz)))
    defs = '\n'.join(lines)
    return f'''package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HierarchicalModel;

import net.mcreator.mythologyolenchik.entity.DomovykEntity;

/**
 * Модель Домовика: згорблений сивий дід у вишитій сорочці, з поясом, у личаках, з люлькою.
 * ЗГЕНЕРОВАНО скриптом blockbench/domovyk_gen.py (там же domovyk.bbmodel для Blockbench).
 */
public class DomovykModel extends HierarchicalModel<DomovykEntity> {{
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "domovyk"), "main");

	private final ModelPart root;
	private final ModelPart body, head, beard, rightArm, leftArm, rightLeg, leftLeg, pipe, broom;

	public DomovykModel(ModelPart root) {{
		this.root = root;
		ModelPart domovyk = root.getChild("domovyk");
		this.body = domovyk.getChild("body");
		this.head = body.getChild("head");
		this.beard = head.getChild("beard");
		this.rightArm = body.getChild("right_arm");
		this.leftArm = body.getChild("left_arm");
		this.pipe = rightArm.getChild("pipe");
		this.broom = rightArm.getChild("broom");
		this.rightLeg = domovyk.getChild("right_leg");
		this.leftLeg = domovyk.getChild("left_leg");
	}}

	public static LayerDefinition createBodyLayer() {{
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();
{defs}
		return LayerDefinition.create(meshdefinition, {TW}, {TH});
	}}

	@Override
	public ModelPart root() {{
		return root;
	}}

	@Override
	public void setupAnim(DomovykEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {{
		this.root().getAllParts().forEach(ModelPart::resetPose);
		float deg = Mth.DEG_TO_RAD;
		// голова стежить за ціллю
		head.yRot += netHeadYaw * deg;
		head.xRot += headPitch * deg * 0.6F;
		// ходьба: дрібні старечі кроки, руки теліпаються, борода маяє
		float walk = limbSwing * 0.9F;
		float amount = Math.min(limbSwingAmount, 1.0F);
		rightLeg.xRot += Mth.cos(walk) * 1.2F * amount;
		leftLeg.xRot += Mth.cos(walk + Mth.PI) * 1.2F * amount;
		rightArm.xRot += Mth.cos(walk + Mth.PI) * 0.9F * amount;
		leftArm.xRot += Mth.cos(walk) * 0.9F * amount;
		body.y -= Math.abs(Mth.cos(walk)) * 0.6F * amount;
		body.zRot += Mth.cos(walk) * 0.06F * amount;
		beard.xRot -= amount * 0.45F;
		// дихання / погойдування бороди у спокої
		body.xRot += Mth.cos(ageInTicks * 0.07F) * 0.025F;
		beard.xRot += Mth.cos(ageInTicks * 0.09F) * 0.05F;
		beard.zRot += Mth.sin(ageInTicks * 0.05F) * 0.03F;
		rightArm.zRot += Mth.cos(ageInTicks * 0.08F) * 0.03F;
		leftArm.zRot -= Mth.cos(ageInTicks * 0.08F) * 0.03F;
		// люльку носить задобрений Домовик
		boolean hasPipe = entity.getQuestStage() == DomovykEntity.STAGE_APPEASED || entity.smokeState.isStarted();
		boolean broomInHand = entity.isHoldingBroom();
		this.animate(entity.swapState, DomovykAnimations.SWAP, ageInTicks);
		if (entity.swapState.isStarted() && entity.swapState.getAccumulatedTime() < 350L)
			broomInHand = !broomInHand; // першу половину помаху в руці ще те, що було
		pipe.visible = hasPipe && !broomInHand && !entity.isAngry();
		broom.visible = broomInHand || entity.isAngry(); // злий хапає віник як палицю
		if (entity.isSitting() || entity.isSeatedActivity() || entity.getActivity() == DomovykEntity.ACT_SLEEP) {{ // сидячи / лежачи не перебирає ногами
			rightLeg.xRot = 0;
			leftLeg.xRot = 0;
		}}

		this.animate(entity.talkState, DomovykAnimations.TALK, ageInTicks);
		this.animate(entity.smokeState, DomovykAnimations.SMOKE, ageInTicks);
		this.animate(entity.rummageState, DomovykAnimations.RUMMAGE, ageInTicks);
		this.animate(entity.eatState, DomovykAnimations.EAT, ageInTicks);
		this.animate(entity.blowState, DomovykAnimations.BLOW, ageInTicks);
		this.animate(entity.shoveState, DomovykAnimations.SHOVE, ageInTicks);
		this.animate(entity.teleportOutState, DomovykAnimations.TELEPORT_OUT, ageInTicks);
		this.animate(entity.teleportInState, DomovykAnimations.TELEPORT_IN, ageInTicks);
		this.animate(entity.sweepState, DomovykAnimations.SWEEP, ageInTicks);
		this.animate(entity.sitState, DomovykAnimations.SIT, ageInTicks);
		this.animate(entity.dozeState, DomovykAnimations.DOZE, ageInTicks);
		for (int i = 1; i < DomovykAnimations.ACTIVITY.length && i < entity.activityStates.length; i++)
			this.animate(entity.activityStates[i], DomovykAnimations.ACTIVITY[i], ageInTicks);
		for (int i = 0; i < DomovykAnimations.EXTRA.length; i++)
			this.animate(entity.extraState(i), DomovykAnimations.EXTRA[i], ageInTicks);
		// жива пластика й плавні переходи (рукописне, client/model/DomovykMotion.java)
		DomovykMotion.apply(entity, limbSwing, limbSwingAmount, ageInTicks, body, head, beard, rightArm, leftArm, rightLeg, leftLeg, pipe, broom);
	}}
}}
'''


def java_anims():
    target = {'rot': ('ROTATION', 'degreeVec'), 'pos': ('POSITION', 'posVec'), 'scale': ('SCALE', 'scaleVec')}
    blocks = []
    for name, a in ANIMS.items():
        chans = []
        for bone, ch in a['bones'].items():
            for kind, keys in ch.items():
                t, fn = target[kind]
                kf = ',\n\t\t\t\t\t'.join('new Keyframe(%s, KeyframeAnimations.%s(%s, %s, %s), AnimationChannel.Interpolations.%s)' % (
                    fj(tm), fn, fj(x), fj(y), fj(z), 'CATMULLROM' if i == 'smooth' else 'LINEAR') for (tm, (x, y, z), i) in keys)
                chans.append('\t\t\t.addAnimation("%s", new AnimationChannel(AnimationChannel.Targets.%s,\n\t\t\t\t\t%s))' % (bone, t, kf))
        blocks.append('\tpublic static final AnimationDefinition %s = AnimationDefinition.Builder.withLength(%s)%s\n%s\n\t\t\t.build();' % (
            name, fj(a['length']), '.looping()' if a['loop'] else '', '\n'.join(chans)))
    blocks.append('\t/** За індексом DomovykEntity.ACT_* (0 — нічого). */\n\tpublic static final AnimationDefinition[] ACTIVITY = {%s};' % ', '.join(
        'null' if n is None else n for n in anims_extra.ACTIVITY_ORDER))
    blocks.append('\t/** За порядком подій EV_LIGHT..EV_VANISH. */\n\tpublic static final AnimationDefinition[] EXTRA = {%s};' % ', '.join(anims_extra.EXTRA_ORDER))
    body = '\n\n'.join(blocks)
    return f'''package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.AnimationChannel;

/** Анімації Домовика. ЗГЕНЕРОВАНО скриптом blockbench/domovyk_gen.py. */
public class DomovykAnimations {{
{body}
}}
'''


# ---------------------------------------------------------------- Blockbench
def bb_model():
    # Blockbench (Modded Entity): y вгору, земля на 0, вісь x дзеркальна до Java.
    uid = lambda: str(uuid.uuid4())
    absolute = {}
    for b in BONES:
        p = np.array(b['pivot'], float)
        absolute[b['name']] = p if b['parent'] is None else absolute[b['parent']] + p
    elements, groups = [], {}
    for b in BONES:
        P_ = absolute[b['name']]
        g = dict(name=b['name'], origin=[-P_[0], 24 - P_[1], P_[2]],
                 rotation=[-math.degrees(b['rot'][0]), -math.degrees(b['rot'][1]), math.degrees(b['rot'][2])],
                 color=0, uuid=uid(), export=True, mirror_uv=False, isOpen=True, locked=False, visibility=True, autouv=0, children=[])
        groups[b['name']] = g
        for (cname, u, v, x, y, z, w, h, d, infl, mirror) in b['cubes']:
            ax, ay, az = P_[0] + x, P_[1] + y, P_[2] + z
            fr = face_rects(u, v, w, h, d)
            faces = {}
            for f, (fx, fy, fw, fh) in fr.items():
                bbf = {'west': 'east', 'east': 'west'}.get(f, f)
                faces[bbf] = dict(uv=[fx, fy, fx + fw, fy + fh], texture=0)
            e = dict(name=cname, box_uv=True, rescale=False, locked=False, render_order='default', allow_mirror_modeling=True,
                     **{'from': [-(ax + w), 24 - (ay + h), az]}, to=[-ax, 24 - ay, az + d], autouv=0, color=0, inflate=infl,
                     origin=[-P_[0], 24 - P_[1], P_[2]], uv_offset=[u, v], mirror_uv=mirror, faces=faces, type='cube', uuid=uid())
            elements.append(e)
            g['children'].append(e['uuid'])
    outliner = []
    for b in BONES:
        g = groups[b['name']]
        if b['parent'] is None:
            outliner.append(g)
        else:
            groups[b['parent']]['children'].append(g)
    buf = io.BytesIO(); tex.save(buf, 'PNG')
    src = 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()
    textures = [dict(path='', name='domovyk.png', folder='', namespace='', id='0', particle=False, render_mode='default', visible=True,
                     mode='bitmap', saved=True, uuid=uid(), source=src, width=TW, height=TH, uv_width=TW, uv_height=TH)]
    animations = []
    for name, a in ANIMS.items():
        animators = {}
        for bone, ch in a['bones'].items():
            kfs = []
            for kind, keys in ch.items():
                chan = {'rot': 'rotation', 'pos': 'position', 'scale': 'scale'}[kind]
                for (tm, (x, y, z), i) in keys:
                    if kind == 'rot':
                        x, y = -x, -y
                    elif kind == 'pos':
                        x = -x
                    kfs.append(dict(channel=chan, data_points=[dict(x=str(x), y=str(y), z=str(z))], uuid=uid(), time=tm, color=-1,
                                    interpolation='catmullrom' if i == 'smooth' else 'linear'))
            animators[groups[bone]['uuid']] = dict(name=bone, type='bone', keyframes=kfs)
        animations.append(dict(uuid=uid(), name='animation.domovyk.' + name.lower(), loop='loop' if a['loop'] else 'hold' if name == 'TELEPORT_OUT' else 'once',
                               override=False, length=a['length'], snapping=24, selected=False, anim_time_update='', blend_weight='',
                               start_delay='', loop_delay='', animators=animators))
    return dict(meta=dict(format_version='4.5', model_format='modded_entity', box_uv=True), name='domovyk', model_identifier='domovyk',
                modded_entity_version='Official 1.17+', modded_entity_flip_y=True, visible_box=[1, 1.2, 0.6],
                variable_placeholders='', variable_placeholder_buttons=[], timeline_setups=[], unhandled_root_fields={},
                resolution=dict(width=TW, height=TH), elements=elements, outliner=outliner, textures=textures, animations=animations)


if __name__ == '__main__':
    import sys
    os.makedirs(TEX, exist_ok=True)
    tex.save(os.path.join(TEX, 'domovyk.png'))
    eyes.save(os.path.join(TEX, 'domovyk_eyes.png'))
    # сорочки різних домовиків: вишивка й пояс іншим кольором (порядок як DomovykIdentity.SHIRTS)
    SHIRT_PALS = [RED,
                  [C('#141110'), C('#221c19'), C('#2f2723'), C('#3d332d')],
                  [C('#152a5a'), C('#1f3c7a'), C('#2c519a'), C('#3d66b0')],
                  [C('#173d1c'), C('#22552a'), C('#2f6e38'), C('#3f8648')],
                  [C('#7a5a12'), C('#9c7518'), C('#bf9322'), C('#d8ae3a')]]

    def remap(img, mapping):
        out = img.copy()
        px = out.load()
        for yy in range(out.size[1]):
            for xx in range(out.size[0]):
                c = px[xx, yy]
                if c in mapping:
                    px[xx, yy] = mapping[c]
        return out

    for n, pal in enumerate(SHIRT_PALS):
        remap(tex, {a: b for a, b in zip(RED, pal)}).save(os.path.join(TEX, 'domovyk_%d.png' % n))
    # злий: шкіра темна, попеляста, сорочка в сажі, вишивка тьмяно-багрова
    ANGRY_SKIN = [C('#3a2620'), C('#4a3028'), C('#583a30'), C('#664438'), C('#704c3e')]
    ANGRY_LINEN = [C('#3f3a33'), C('#4b453c'), C('#575046'), C('#625a4f'), C('#6c6457')]
    ANGRY_RED = [C('#3a0806'), C('#550c08'), C('#70120c'), C('#8a1a12')]
    amap = {}
    amap.update(zip(SKIN, ANGRY_SKIN))
    amap.update(zip(LINEN, ANGRY_LINEN))
    amap.update(zip(RED, ANGRY_RED))
    remap(tex, amap).save(os.path.join(TEX, 'domovyk_angry.png'))
    ae = eyes.copy()
    epx = ae.load()
    for yy in range(ae.size[1]):
        for xx in range(ae.size[0]):
            c = epx[xx, yy]
            if c[3]:
                epx[xx, yy] = (255, max(0, c[1] // 5), 0, 255)
    ae.save(os.path.join(TEX, 'domovyk_angry_eyes.png'))
    os.makedirs(os.path.join(JAVA, 'client/model'), exist_ok=True)
    open(os.path.join(JAVA, 'client/model/DomovykModel.java'), 'w', encoding='utf-8').write(java_model())
    open(os.path.join(JAVA, 'client/model/DomovykAnimations.java'), 'w', encoding='utf-8').write(java_anims())
    json.dump(bb_model(), open(os.path.join(HERE, 'domovyk.bbmodel'), 'w', encoding='utf-8'), indent=1)
    if '--preview' in sys.argv:
        out = sys.argv[sys.argv.index('--preview') + 1]
        shots = [(None, 0, 0), (None, 0, math.radians(35)), (None, 0, math.radians(90)), (None, 0, math.radians(180)),
                 ('SMOKE', 1.5, math.radians(35)), ('RUMMAGE', 0.65, math.radians(60)), ('EAT', 0.7, math.radians(30)),
                 ('BLOW', 0.75, math.radians(70)), ('SHOVE', 0.4, math.radians(70)), ('TELEPORT_OUT', 0.2, math.radians(30)),
                 ('TALK', 1.5, math.radians(25)), ('SWEEP', 0.0, math.radians(60)), ('SWEEP', 0.6, math.radians(20)),
                 ('SIT', 0.5, math.radians(60)), ('DOZE', 2.0, math.radians(40)), ('SWEEP', 0.3, math.radians(90)), ('SIT', 1.5, math.radians(0)),
                 ('WARM', 0.5, math.radians(40)), ('SLEEP', 1.0, math.radians(90)), ('WEAVE', 0.3, math.radians(40)),
                 ('PET', 0.4, math.radians(40)), ('SWIPE', 0.3, math.radians(40)), ('THROW', 0.35, math.radians(60)),
                 ('CAST', 0.6, math.radians(30)), ('CHOKE', 1.2, math.radians(50)), ('ROAR', 0.8, math.radians(40)),
                 ('TRANSFORM', 1.0, math.radians(40)), ('GUARD', 1.0, math.radians(20)), ('COMB', 0.4, math.radians(30))]
        tiles = [render(a, t, yw, size=(300, 340)) for a, t, yw in shots]
        sheet = Image.new("RGB", (300 * 6, 340 * 5))
        for n, im in enumerate(tiles):
            sheet.paste(im, ((n % 6) * 300, (n // 6) * 340))
        sheet.save(out)
        tex.resize((TW * 8, TH * 8), Image.NEAREST).save(out.replace('.png', '_tex.png'))
    print('done')
