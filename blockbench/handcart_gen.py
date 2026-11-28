"""Двоколісний ручний візок (беклог Й 71–72): дощаний кузов із полудрабками, дві ручки-голоблі з перекладиною, колеса зі спицями.
Кузов і ручки нахиляються разом навколо осі (покинутий — ручками на землі; коли тягнуть — рівно). Пише textures/entities/handcart.png (2×),
GEN-секцію HandCartModel.java і піктограму предмета. Можна запускати повторно.
  python handcart_gen.py [preview.png]"""
import math
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import mobkit as M
from mobkit import Part, Cube
from PIL import Image

ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'HandCartModel.java')
TW, TH, S = 64, 64, 2
SHAFT_ROT = -0.45
PARK_TILT = 0.553  # ручки торкаються землі

PARTS = [
    Part('body', None, (0, 19, 0), cubes=[Cube(0, 0, -6, -2, -8, 12, 1, 16), Cube(0, 40, -7.5, -0.5, -0.5, 15, 1, 1)]),
    Part('side_l', 'body', (0, 0, 0), cubes=[Cube(0, 17, 5, -6, -8, 1, 4, 16)]),
    Part('side_r', 'body', (0, 0, 0), cubes=[Cube(0, 17, -6, -6, -8, 1, 4, 16, mirror=True)]),
    Part('board_f', 'body', (0, 0, 0), cubes=[Cube(36, 17, -5, -5, -8, 10, 3, 1)]),
    Part('board_b', 'body', (0, 0, 0), cubes=[Cube(36, 17, -5, -5, 7, 10, 3, 1)]),
    Part('shafts', 'body', (0, -1.5, -8), (SHAFT_ROT, 0, 0), cubes=[Cube(0, 44, 4.5, -0.5, -15, 1, 1, 15), Cube(0, 44, -5.5, -0.5, -15, 1, 1, 15, mirror=True),
                                                                Cube(36, 26, -5.5, -0.5, -16, 11, 1, 1)]),
    Part('wheel_l', None, (7, 19, 0), cubes=[Cube(36, 30, 0, -5, -5, 1, 10, 10), Cube(36, 52, 0.5, -1, -1, 1.5, 2, 2)]),
    Part('wheel_r', None, (-7, 19, 0), cubes=[Cube(36, 30, -1, -5, -5, 1, 10, 10, mirror=True), Cube(36, 52, -2, -1, -1, 1.5, 2, 2, mirror=True)]),
]

WOOD = (150, 112, 72)
WOOD_D = (104, 76, 48)
WOOD_L = (176, 138, 94)
IRON = (72, 72, 76)


def paint():
    pt = M.Painter(TW, TH, S, seed=71)
    mul = pt.mul

    def floor(f, x, y, fw, fh):
        if f in ('top', 'bottom'):
            if x % 6 == 5:
                return WOOD_D  # шви між дошками
            if (x * 7 + y // 9) % 31 == 0:
                return mul(WOOD_D, 1.1)  # сучок
            return mul(WOOD, 1.0 + 0.05 * math.sin(y * 0.45 + x))
        return WOOD_L if y == 0 else mul(WOOD, 0.9)

    pt.box(0, 0, 12, 1, 16, floor, 'floor', 0.05)

    def side(f, x, y, fw, fh):
        # полудрабок: верхня й нижня жердини, стоячі щаблі, між ними — прозоро
        if f in ('right', 'left') and fw > 4:
            if y < 2:
                return WOOD_L
            if y >= fh - 2:
                return WOOD
            if x % 7 in (0, 1):
                return mul(WOOD, 0.94)
            return None
        return WOOD_L if f == 'top' else WOOD

    pt.box(0, 17, 1, 4, 16, side, 'side', 0.06)

    def board(f, x, y, fw, fh):
        if f in ('front', 'back'):
            return WOOD_L if y == 0 else (WOOD_D if x % 7 == 6 else WOOD)
        return WOOD

    pt.box(36, 17, 10, 3, 1, board, 'board', 0.05)
    pt.box(0, 40, 15, 1, 1, lambda f, x, y, fw, fh: WOOD_D, 'axle', 0.05)
    # голоблі: вичовгані долонями кінці світліші
    pt.box(0, 44, 1, 1, 15, lambda f, x, y, fw, fh: (WOOD_L if (f in ('right', 'left', 'top', 'bottom') and (x < 5 if f in ('right', 'left') else y < 5)) else WOOD) if (x + y) % 7 else WOOD_D, 'shaft', 0.06)
    pt.box(36, 26, 11, 1, 1, lambda f, x, y, fw, fh: WOOD_L if (x + y) % 6 else WOOD, 'bar', 0.05)

    def wheel(f, x, y, fw, fh):
        if f != 'left':
            return None  # лише зовнішній диск
        cx, cy = (fw - 1) / 2, (fh - 1) / 2
        dx, dy = x - cx, y - cy
        r = math.hypot(dx, dy)
        R = fw / 2
        if r > R - 0.75:
            return None
        if r > R - 2.6:
            return IRON if r > R - 1.3 else WOOD_D  # обід і шина
        if r < 2.6:
            return WOOD_D if r > 1.6 else IRON  # маточина
        a = math.atan2(dy, dx)
        for k in range(6):
            sa = k * math.pi / 3
            if abs(math.sin(a - sa)) * r < 1.0 and math.cos(a - sa) > 0:
                return WOOD  # спиці
        return None

    pt.box(36, 30, 1, 10, 10, wheel, 'wheel', 0.05)
    pt.box(36, 52, 1.5, 2, 2, lambda f, x, y, fw, fh: IRON if f == 'left' else WOOD_D, 'hub', 0.05)
    pt.save(os.path.join(A, 'textures', 'entities', 'handcart.png'))
    return pt.img


def icon():
    """Піктограма предмета 16×16: візок збоку — полудрабок, ручка вперед-угору, колесо зі спицями й шиною."""
    G = ["................",
         "................",
         "................",
         "...ooooooooooooo",
         "...oLLLLLLLLLLLo",
         "...oW.W.WW.W.WWo",
         "...oW.W.WW.W.WWo",
         "o..oLLLLLLLLLLLo",
         "oHooWWWWWWWWWWWo",
         ".oHHWWWWWWWWWWWo",
         "..ooDDDDDDDDDDDo",
         "...ooooooooooooo",
         "................",
         "................",
         "................",
         "................"]
    # кругле колесо поверх кузова: шина, обід, чотири спиці, маточина
    WHL = ["..iii..",
           ".iDsDi.",
           "iD.s.Di",
           "isshssi",
           "iD.s.Di",
           ".iDsDi.",
           "..iii.."]
    C = {'o': (58, 40, 24), 'L': WOOD_L, 'W': WOOD, 'D': WOOD_D, 'H': WOOD_L, 'i': IRON, 's': WOOD, 'h': (40, 40, 44)}
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(G):
        for x, ch in enumerate(row):
            if ch in C:
                im.putpixel((x, y), C[ch] + (255,))
    for y, row in enumerate(WHL):
        for x, ch in enumerate(row):
            if ch in C:
                im.putpixel((7 + x, 9 + y), C[ch] + (255,))
    im.save(os.path.join(A, 'textures', 'item', 'handcart.png'))


def gen_java():
    body = M.java_layer(PARTS, TW, TH)
    s = open(JAVA, encoding='utf-8').read()
    s = re.sub(r'\t// GEN-BEGIN.*?// GEN-END', lambda m: '\t// GEN-BEGIN (handcart_gen.py)\n\tpublic static LayerDefinition createBodyLayer() {\n' + body + '\n\t}\n\t// GEN-END', s, flags=re.S)
    open(JAVA, 'w', encoding='utf-8').write(s)


if __name__ == '__main__':
    img = paint()
    icon()
    if os.path.exists(JAVA):
        gen_java()
    if len(sys.argv) > 1:
        M.TW[0] = TW
        pulled = {}
        parked = {'body': (PARK_TILT, 0, 0)}
        cells = [M.render(PARTS, img, p, yaw=y, pitch=18, scale=10, size=(380, 300), origin=(0.5, 0.8)) for p, y in ((pulled, -40), (pulled, -90), (parked, -40), (parked, -90))]
        M.sheet(cells, 2, sys.argv[1], ['тягнуть 3/4', 'тягнуть збоку', 'стоїть 3/4', 'стоїть збоку'])
    print('handcart ok')
