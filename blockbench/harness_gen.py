# Текстура кінської упряжі (128x64): шкіра зі стібками, латунь клешень і гаків, дерево ваги.
# Запуск: python blockbench/harness_gen.py  -> textures/entities/harness.png
import random, os
from PIL import Image

random.seed(7)
W, H = 128, 64
img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
px = img.load()

def leather(x, y):
    base = (78, 46, 24)
    n = random.randint(-9, 9)
    c = [max(0, min(255, v + n)) for v in base]
    if y % 6 == 0 and x % 2 == 0:  # стібки
        c = [150, 118, 76]
    return tuple(c) + (255,)

def brass(x, y):
    n = random.randint(-14, 14)
    c = (196 + n, 154 + n, 62 + n // 2)
    if (x + y) % 5 == 0:
        c = (236, 204, 110)
    return tuple(max(0, min(255, v)) for v in c) + (255,)

def wood(x, y):
    n = random.randint(-8, 8)
    g = 10 if (x // 3 + y) % 7 == 0 else 0
    c = (112 + n - g, 80 + n - g, 46 + n - g)
    return tuple(max(0, min(255, v)) for v in c) + (255,)

for y in range(H):
    for x in range(W):
        if y >= 50:
            px[x, y] = wood(x, y)
        elif 24 <= x < 32 and 40 <= y < 50:
            px[x, y] = brass(x, y)
        else:
            px[x, y] = leather(x, y)

root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
out = os.path.join(root, 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'textures', 'entities', 'harness.png')
img.save(out)
print('saved', out)
