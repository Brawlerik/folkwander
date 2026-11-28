"""Відьомські знаки на деревах (Claude): сплетені з лози обереги, що висять на нитці на цвяшку в стовбурі.

Перезаписує textures/block/forest_mark_{0..3}.png і models/block/forest_mark_{0..3}.json (блок forest_mark лишається тим самим).
0 — колесо з шістьма спицями (тут ходить Господар; справжня стежка), 1 — перехрещені гілки (не звертай зі стежки),
2 — трилисник із вузлом (тут просять і лишають гостинець), 3 — кружало з перерізаною ниткою (стежка водить колом).
Можна перезапускати: python forest_charms_gen.py
"""
import json
import math
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
TWIG, TWIG_HI, TWIG_LO = (198, 168, 116), (228, 204, 156), (146, 112, 70)
EDGE = (34, 22, 12)
RED, RED_LO = (176, 34, 30), (112, 20, 18)
NAIL, STRING = (58, 58, 64), (196, 184, 160)


class Img:
    def __init__(self):
        self.im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        self.px = self.im.load()
        # угорі посередині: цвях (7,0) і нитка (8,0) — і модель бере кольори звідси, і в значку видно, на чому висить
        self.px[7, 0] = NAIL + (255,)
        self.px[8, 0] = STRING + (255,)

    def put(self, x, y, c):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < 16 and 1 <= y < 16:
            self.px[x, y] = c + (255,)

    def twig(self, pts):
        """Лозина: суцільна лінія, зверху світліша, знизу тінь."""
        done = set()
        for i in range(len(pts) - 1):
            (x0, y0), (x1, y1) = pts[i], pts[i + 1]
            n = max(1, int(max(abs(x1 - x0), abs(y1 - y0)) * 2))
            for k in range(n + 1):
                x, y = round(x0 + (x1 - x0) * k / n), round(y0 + (y1 - y0) * k / n)
                done.add((x, y))
        for (x, y) in done:
            self.put(x, y, TWIG)
        for (x, y) in done:
            if (x, y - 1) not in done:
                self.put(x, y, TWIG_HI if (x + y) % 3 else TWIG)
            if (x, y + 1) not in done and (x + 2 * y) % 4 == 0:
                self.put(x, y, TWIG_LO)

    def knot(self, x, y, big=False):
        self.put(x, y, RED)
        self.put(x + 1, y, RED_LO)
        if big:
            self.put(x, y + 1, RED_LO)
            self.put(x + 1, y + 1, RED)

    def circle(self, cx, cy, r, a0=0, a1=math.tau, steps=40):
        self.twig([(cx + math.cos(a0 + (a1 - a0) * i / steps) * r, cy + math.sin(a0 + (a1 - a0) * i / steps) * r) for i in range(steps + 1)])


def outline(m):
    """Темний обвід, щоб світла лоза читалася на будь-якій корі."""
    px = m.px
    solid = {(x, y) for x in range(16) for y in range(1, 16) if px[x, y][3]}
    for (x, y) in solid:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            q = (x + dx, y + dy)
            if 0 <= q[0] < 16 and 1 <= q[1] < 16 and q not in solid and not px[q][3]:
                px[q] = EDGE + (190,)
    return m


def wheel():
    m = Img()
    m.circle(7.5, 7.5, 5.5)
    for k in range(3):  # три лозини навхрест — шість спиць
        a = k * math.pi / 3 + math.pi / 2
        m.twig([(7.5 + math.cos(a) * 4.6, 7.5 + math.sin(a) * 4.6), (7.5 - math.cos(a) * 4.6, 7.5 - math.sin(a) * 4.6)])
    m.knot(7, 7, True)
    m.knot(7, 1)  # де прив'язано нитку
    m.put(8, 14, RED)
    m.put(7, 15, RED_LO)
    return m


def crossed():
    m = Img()
    m.twig([(3, 2), (12, 13)])
    m.twig([(12, 2), (3, 13)])
    for s in (-1, 1):  # сучки
        m.twig([(7.5 + s * 3, 5), (7.5 + s * 5, 3)])
        m.twig([(7.5 + s * 3.5, 10.5), (7.5 + s * 5.5, 11)])
    m.knot(7, 7, True)
    m.put(6, 9, RED)
    m.put(9, 9, RED_LO)
    m.put(7, 1, RED)
    return m


def trefoil():
    m = Img()
    for k in range(3):
        a = -math.pi / 2 + k * math.tau / 3
        m.circle(7.5 + math.cos(a) * 3.2, 7 + math.sin(a) * 3.2, 2.2, steps=24)
    m.twig([(7.5, 9), (8, 15)])
    m.knot(7, 6, True)
    m.put(7, 1, RED)
    m.put(8, 1, RED_LO)
    return m


def loop():
    m = Img()
    m.circle(7.5, 8, 5, a0=-1.2, a1=4.6)  # кружало з розривом угорі праворуч
    m.circle(7.5, 8, 2.5, a0=0.5, a1=5.6, steps=24)
    for (x, y) in [(3, 3), (4, 4), (5, 5), (10, 10), (11, 11), (12, 12), (12, 13)]:
        m.put(x, y, RED if (x + y) % 2 else RED_LO)  # перерізана нитка навскіс
    m.put(7, 2, RED)
    return m


def model(i):
    face = lambda uv: {'uv': uv, 'texture': '#charm'}
    nail = {'from': [7.5, 13.5, 15], 'to': [8.5, 14.5, 16],
            'faces': {d: face([7, 0, 8, 1]) for d in ('north', 'east', 'west', 'up', 'down')}}
    string = {'from': [7.75, 10.5, 15.25], 'to': [8.25, 13.75, 15.75],
              'faces': {d: face([8, 0, 9, 1]) for d in ('north', 'south', 'east', 'west')}}
    charm = {'from': [1.5, -2, 15], 'to': [14.5, 11, 15],
             'faces': {'north': face([1.5, 2.5, 14.5, 15.5]), 'south': face([14.5, 2.5, 1.5, 15.5])}}
    # зсув зображення: верх оберега (рядок 1..2) під ниткою, низ звисає під блоком
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False,
            'textures': {'charm': 'mythology_olenchik:block/forest_mark_%d' % i, 'particle': 'minecraft:block/spruce_planks'},
            'elements': [nail, string, charm]}


def run():
    for i, fn in enumerate((wheel, crossed, trefoil, loop)):
        img = outline(fn()).im
        img.save(os.path.join(ROOT, 'textures', 'block', 'forest_mark_%d.png' % i))
        with open(os.path.join(ROOT, 'models', 'block', 'forest_mark_%d.json' % i), 'w', encoding='utf-8') as f:
            json.dump(model(i), f, indent=1)
    sheet = Image.new('RGBA', (16 * 4 + 12, 16), (104, 80, 50, 255))
    for i in range(4):
        sheet.alpha_composite(Image.open(os.path.join(ROOT, 'textures', 'block', 'forest_mark_%d.png' % i)), (i * 20, 0))
    return sheet


if __name__ == '__main__':
    import sys
    s = run()
    if len(sys.argv) > 1:
        s.resize((s.width * 8, s.height * 8), Image.NEAREST).save(sys.argv[1])
    print('charms written')
