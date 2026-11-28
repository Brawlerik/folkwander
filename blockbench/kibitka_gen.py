"""Велика кибитка: текстура для client/model/CoverModel (512x256). Запуск: python kibitka_gen.py

Розкладка (texOffs у CoverModel має збігатися):
  полотно  32x18x64 від (0,0);   ярус 24x4x64 від (0,84);   верх 14x2x64 від (0,154)
  поміст   28x2x74 від (200,0);  борт 1x4x72 від (200,80);  торці 28x4x1 від (350,80)
  заднє колесо 3x16x16 від (350,90); переднє 3x13x13 від (390,90); ліхтар 2x3x2 від (430,90)
  дрібне дерево (обручі, лава, осі, сходи, відро) — ділянка 108x78 від (404,0)
"""
import math
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(os.path.dirname(HERE), 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'textures', 'entities', 'kibitka_cover.png')


def hexc(s):
    s = s.lstrip('#')
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (255,)


CANVAS = [hexc('#d9cfb4'), hexc('#d3c8ab'), hexc('#ddd4bb'), hexc('#cfc3a4')]
PATCH = [hexc('#a8754a'), hexc('#7d8a5a'), hexc('#9a4a3a'), hexc('#5d6f8a')]
DARK = hexc('#241912')
WOOD = [hexc('#7a5434'), hexc('#714d2f'), hexc('#82603d'), hexc('#6a462a')]
WOOD_D = hexc('#3f2817')
GREEN = hexc('#3f6a3c')
RED = hexc('#9c2f24')
YELLOW = hexc('#d9a93a')
IRON = hexc('#2c2c30')


def put(im, x, y, c):
    if 0 <= x < im.width and 0 <= y < im.height:
        im.putpixel((x, y), c)


def weave(im, x0, y0, w, h, rnd, fold_along_x, fold=11, fold_off=5, k0=1.0):
    """Полотно: переплетення, складки між обручами (кожні fold пікселів)."""
    for x in range(w):
        for y in range(h):
            c = CANVAS[(x * 3 + y * 5 + (x ^ y)) % len(CANVAS)]
            k = (0.94 + rnd.random() * 0.1) * k0
            if (x + y) % 2 == 0:
                k -= 0.03
            f = ((x if fold_along_x else y) + fold_off) % fold
            if f in (0, fold - 1):
                k -= 0.11
            elif f == 1:
                k += 0.04
            put(im, x0 + x, y0 + y, shade(c, k))


def patch(im, x0, y0, w, h, rnd, n=3):
    for _ in range(n):
        if w < 8 or h < 6:
            return
        pw, ph = rnd.randrange(4, 7), rnd.randrange(3, 5)
        px, py = x0 + rnd.randrange(1, w - pw - 1), y0 + rnd.randrange(1, h - ph - 1)
        c = PATCH[rnd.randrange(len(PATCH))]
        for x in range(pw):
            for y in range(ph):
                put(im, px + x, py + y, shade(c, 0.88 + rnd.random() * 0.15))
        # шов навколо латки
        for x in range(-1, pw + 1):
            for y in (-1, ph):
                if (x + y) % 2 == 0:
                    put(im, px + x, py + y, hexc('#6b5a40'))
        for y in range(ph):
            for x in (-1, pw):
                if y % 2 == 0:
                    put(im, px + x, py + y, hexc('#6b5a40'))


def band(im, x0, y0, w):
    """Мальована смуга внизу полотна: червоне тло, жовтий зигзаг (3 рядки)."""
    for x in range(w):
        for y in range(3):
            put(im, x0 + x, y0 + y, shade(RED, 0.92 + 0.08 * ((x * 7) % 3) / 2))
        zy = (0, 1, 2, 1)[x % 4]
        put(im, x0 + x, y0 + zy, YELLOW)


def opening(im, x0, y0, w, h):
    """Отвір спереду/ззаду: темне нутро, напнутий шнуром край, мотузки."""
    cx = w / 2
    for x in range(w):
        for y in range(h):
            dx = (x + 0.5 - cx) / (w / 2 - 3)
            dy = (h - y - 0.5) / (h - 2.5)
            d = dx * dx + dy * dy
            if d < 1:
                put(im, x0 + x, y0 + y, shade(DARK, 0.85 + 0.25 * (y / h)))
            elif d < 1.35:
                put(im, x0 + x, y0 + y, shade(CANVAS[0], 0.7 if (x + y) % 3 else 0.6))


def wood(im, x0, y0, w, h, rnd, along_x=True, plank=4, k0=1.0):
    """Дошки: волокна вздовж, темні шпари між дошками, сучки."""
    for x in range(w):
        for y in range(h):
            a, b = (x, y) if along_x else (y, x)
            c = WOOD[(a // 5 + b * 3 + (a * b) % 3) % len(WOOD)]
            k = (0.92 + rnd.random() * 0.12) * k0
            if b % plank == plank - 1:
                c, k = WOOD_D, 1.0
            put(im, x0 + x, y0 + y, shade(c, k))
    for _ in range(max(1, w * h // 160)):
        put(im, x0 + rnd.randrange(w), y0 + rnd.randrange(h), WOOD_D)


def painted(im, x0, y0, w, h, rnd):
    """Мальований борт: зелене тло, жовта лінія, червоні квіточки."""
    for x in range(w):
        for y in range(h):
            k = 0.9 + rnd.random() * 0.12
            c = GREEN
            if y == 0 or y == h - 1:
                c = shade(WOOD_D, 1.4)
            elif y == 1:
                c = YELLOW
            put(im, x0 + x, y0 + y, shade(c, k))
        if x % 9 == 4 and h >= 4:
            put(im, x0 + x, y0 + 2, RED)
            put(im, x0 + x - 1, y0 + 2, shade(RED, 0.8))
            put(im, x0 + x + 1, y0 + 2, shade(RED, 0.8))


def wheel_face(im, x0, y0, n):
    """Колесо: обід, вісім спиць, маточина; поміж спиць — прозоро."""
    c = (n - 1) / 2
    r = n / 2
    for x in range(n):
        for y in range(n):
            dx, dy = x - c, y - c
            d = math.hypot(dx, dy)
            col = None
            if r - 2.1 <= d < r:
                col = shade(WOOD_D, 1.25) if d > r - 1 else WOOD[2]
                if d > r - 0.9 and (x + y) % 3 == 0:
                    col = IRON  # залізна шина
            elif d < 1.9:
                col = shade(WOOD_D, 1.1) if d > 1 else IRON
            else:
                ang = math.atan2(dy, dx)
                for s in range(8):
                    a = s * math.pi / 4
                    off = abs(math.sin(ang - a)) * d
                    if off < 0.75 and math.cos(ang - a) > 0:
                        col = WOOD[s % 2]
            if col is not None:
                put(im, x0 + x, y0 + y, col)


def main():
    rnd = random.Random(23)
    im = Image.new('RGBA', (512, 256), (0, 0, 0, 0))

    # --- полотно 32x18x64 від (0,0)
    weave(im, 64, 0, 32, 64, rnd, False)              # верх (складки поперек довжини)
    weave(im, 96, 0, 32, 64, rnd, False, k0=0.7)      # низ (у тіні)
    for x0 in (0, 96):                                # боки 64x18
        weave(im, x0, 64, 64, 18, rnd, True)
        patch(im, x0, 64, 64, 14, rnd)
        band(im, x0, 64 + 14, 64)
        for x in range(64):
            put(im, x0 + x, 64 + 17, shade(CANVAS[3], 0.6))  # нижній край запорошений
    for x0 in (64, 160):                              # перед і зад 32x18
        weave(im, x0, 64, 32, 18, rnd, True, fold=99)
        opening(im, x0, 64, 32, 18)
        for x in range(32):
            put(im, x0 + x, 64 + 17, shade(RED, 0.9))

    # --- ярус 24x4x64 від (0,84)
    weave(im, 64, 84, 24, 64, rnd, False)
    weave(im, 88, 84, 24, 64, rnd, False, k0=0.7)
    patch(im, 64, 84, 24, 64, rnd, 2)
    for x0, w in ((0, 64), (64, 24), (88, 64), (152, 24)):
        weave(im, x0, 148, w, 4, rnd, w == 64)

    # --- верх 14x2x64 від (0,154)
    weave(im, 64, 154, 14, 64, rnd, False)
    weave(im, 78, 154, 14, 64, rnd, False, k0=0.7)
    for x0, w in ((0, 64), (64, 14), (78, 64), (142, 14)):
        weave(im, x0, 218, w, 2, rnd, w == 64)

    # --- поміст 28x2x74 від (200,0)
    wood(im, 274, 0, 28, 74, rnd, along_x=False)
    wood(im, 302, 0, 28, 74, rnd, along_x=False, k0=0.75)
    for x0, w in ((200, 74), (274, 28), (302, 74), (376, 28)):
        for x in range(w):
            for y in range(2):
                put(im, x0 + x, 74 + y, shade(RED, 0.85 + 0.1 * y))

    # --- борт 1x4x72 від (200,80): мальовані боки
    for x0, w in ((200, 72), (273, 72)):
        painted(im, x0, 152, w, 4, rnd)
    wood(im, 272, 80, 2, 72, rnd, along_x=False)
    for x0 in (272, 345):
        wood(im, x0, 152, 1, 4, rnd)

    # --- торці 28x4x1 від (350,80)
    wood(im, 351, 80, 56, 1, rnd)
    painted(im, 351, 81, 28, 4, rnd)
    painted(im, 380, 81, 28, 4, rnd)
    wood(im, 350, 81, 1, 4, rnd)
    wood(im, 379, 81, 1, 4, rnd)

    # --- колеса (лише бічні грані; торці прозорі, щоб колесо було круглим)
    wheel_face(im, 350, 106, 16)
    wheel_face(im, 369, 106, 16)
    wheel_face(im, 390, 103, 13)
    wheel_face(im, 406, 103, 13)

    # --- ліхтар 2x3x2 від (430,90)
    for x in range(8):
        for y in range(5):
            glow = 2 <= y <= 3 and x % 2 == 0
            put(im, 430 + x, 90 + y, hexc('#f2c45a') if glow else IRON)

    # --- дрібне дерево
    wood(im, 404, 0, 108, 78, rnd, plank=6)

    im.save(OUT)
    im.resize((1024, 512), Image.NEAREST).save(os.path.join(HERE, 'kibitka_preview.png'))
    print('kibitka ok')


if __name__ == '__main__':
    main()
