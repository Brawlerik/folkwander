"""Текстура хатнього вужа (HutSnakeModel): 64x64 = 2x від розгортки 32x32. Повторно запускати можна."""
import random
from PIL import Image
OUT = 'E:/MCreatorWorkspaces/mythology_olenchik/src/main/resources/assets/mythology_olenchik/textures/entities/hut_snake.png'
PREV = 'E:/MCreatorWorkspaces/mythology_olenchik/blockbench/snake_preview.png'
S = 2
img = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
px = img.load()
rnd = random.Random(7)

def rect(x0, y0, x1, y1, fn):
    for y in range(int(round(y0 * S)), int(round(y1 * S))):
        for x in range(int(round(x0 * S)), int(round(x1 * S))):
            if 0 <= x < 64 and 0 <= y < 64:
                px[x, y] = fn(x, y)

def scales(base, lift=10, spot=0.08):
    def f(x, y):
        r, g, b = base
        if ((x // 2) + (y // 2)) % 2 == 0:  # луска в шаховому порядку
            r, g, b = r + lift // 2, g + lift // 2, b + lift // 3
        n = rnd.randint(-5, 5)
        if rnd.random() < spot:
            n -= 14
        return (max(0, r + n), max(0, g + n), max(0, b + n), 255)
    return f

def belly(x, y):
    dark = ((x // 2) + (y // 2)) % 2 == 0 and rnd.random() < 0.8
    c = (34, 34, 32) if dark else (214, 206, 176)
    n = rnd.randint(-6, 6)
    return (c[0] + n if c[0] > 40 else c[0], c[1] + n if c[1] > 40 else c[1], c[2] + n if c[2] > 40 else c[2], 255)

def solid(c):
    return lambda x, y: (c[0] + rnd.randint(-4, 4), c[1] + rnd.randint(-4, 4), c[2] + rnd.randint(-4, 4), 255)

BACK = (40, 44, 36)

def box(u, v, w, h, d, top, bottom, west, north, east, south):
    rect(u + d, v, u + d + w, v + d, top)
    rect(u + d + w, v, u + d + 2 * w, v + d, bottom)
    rect(u, v + d, u + d, v + d + h, west)
    rect(u + d, v + d, u + d + w, v + d + h, north)
    rect(u + d + w, v + d, u + 2 * d + w, v + d + h, east)
    rect(u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h, south)

# голова: 3x2x4 на (0,0)
box(0, 0, 3, 2, 4, scales((34, 38, 30), 8, 0.03), solid((206, 198, 170)), scales((34, 38, 30), 8, 0.03), scales((30, 33, 27), 6, 0),
    scales((34, 38, 30), 8, 0.03), solid((30, 33, 27)))
# губа: нижній ряд боків світлий (білі губні щитки)
for (x0, x1) in ((0, 4), (7, 11)):
    rect(x0, 5.5, x1, 6, solid((200, 192, 164)))
# очі: на бічних гранях ближче до морди (west: правий край біля u+d=4; east: лівий край біля 7)
for ex in (2.5 * S, 7.0 * S):
    ex = int(ex)
    for dy in range(2):
        for dx in range(2):
            px[ex + dx, 8 + dy] = (12, 10, 8, 255)
    px[ex + (1 if ex < 10 else 0), 8] = (226, 196, 90, 255)  # золотавий відблиск
# язичок 1x0x2 на (14,0)
rect(14, 0, 20, 2, solid((70, 20, 26)))
# комірець 3.2x2.1x1 на (16,6): верх чорний півмісяць, боки — жовті «вушка»
YEL = (234, 200, 58)
box(16, 6, 3.2, 2.1, 1, solid((16, 16, 14)), solid((214, 206, 176)), solid(YEL), solid(YEL), solid(YEL), solid((16, 16, 14)))
rect(16, 7, 17, 7.6, solid((16, 16, 14)))  # чорна облямівка вгорі «вушок»
rect(20.2, 7, 21.2, 7.6, solid((16, 16, 14)))
# сегменти тіла
for (v, w, h) in ((12, 2.0, 1.8), (18, 1.8, 1.6), (23, 1.4, 1.3), (28, 1.0, 0.9)):
    d = 2.8
    sc = scales(BACK, 10, 0.1)
    box(0, v, w, h, d, sc, belly, sc, sc, sc, sc)
    rect(0, v + d + h - 0.5, d, v + d + h, belly)  # черевце трохи видно знизу боків
    rect(d + w, v + d + h - 0.5, 2 * d + w, v + d + h, belly)
img.save(OUT)
img.resize((512, 512), Image.NEAREST).save(PREV)
print('saved', OUT)
