"""Текстури переробки прихованих лісів (Claude). Можна перезапускати: малює все наново, 2 текселі на одиницю.

python forest_redesign_assets.py [назва ...]   — без аргументів малює все.
"""
import os
import random
import sys

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'textures')
ENT = os.path.join(ROOT, 'entities')
BLOCK = os.path.join(ROOT, 'block')
ITEM = os.path.join(ROOT, 'item')
GUI = os.path.join(ROOT, 'gui')


def save(img, *path):
    p = os.path.join(*path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)
    print('wrote', os.path.relpath(p, ROOT))


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def clamp(c):
    return tuple(max(0, min(255, int(v))) for v in c)


def shade(c, k):
    return clamp((c[0] * k, c[1] * k, c[2] * k) + tuple(c[3:]))


# ---------------------------------------------------------------- живе коріння
def roots():
    rnd = random.Random(7)
    img = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    px = img.load()
    dark = (52, 36, 25)
    mid = (88, 62, 41)
    light = (124, 92, 60)
    for y in range(32):
        for x in range(32):
            stripe = (x * 3 + (y // 5)) % 7
            c = mid if stripe < 3 else dark if stripe < 5 else light
            n = rnd.random()
            if n < .12:
                c = mix(c, (34, 24, 17), .6)
            elif n > .93:
                c = mix(c, (150, 120, 82), .5)
            px[x, y] = c + (255,)
    # мох і земля на нижніх частинах товстих відтинків
    for y in range(20, 26):
        for x in range(0, 24):
            if rnd.random() < .35:
                px[x, y] = (70, 86, 40, 255) if rnd.random() < .6 else (58, 44, 30, 255)
    # світліші торці (кільця) — верх і низ кубиків
    for (u, v, w, d) in ((0, 0, 2, 2), (0, 6, 3, 3), (12, 0, 1, 1)):
        for yy in range(v * 2, (v + d) * 2):
            for xx in range((u + d) * 2, (u + d + 2 * w) * 2):
                px[xx, yy] = (142, 110, 72, 255) if (xx + yy) % 3 else (110, 82, 52, 255)
    save(img, ENT, 'living_roots.png')


#@@PAGES@@

def pages():
    import forest_pages_art
    forest_pages_art.run()


JOBS = {'roots': roots, 'pages': pages}

if __name__ == '__main__':
    names = sys.argv[1:] or list(JOBS)
    for n in names:
        JOBS[n]()
