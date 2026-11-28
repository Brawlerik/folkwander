"""Відьомські знаки, що висять на нитці з гілок і час від часу прокручуються (Claude).

Пише textures/block/hanging_charm_{0..3}.png (16x16), models/block/hanging_charm_{0..3}.json — об'ємні (кожен
піксель видавлено на 1 одиницю, як у предметів), models/block/hanging_charm_base.json (лише частинки),
textures/item/hanging_charm_{0..3}.png — значок з ниткою зверху. Модель малює CharmRenderer, крутячи її навколо нитки.
Знаки вигадані для мода (не відтворюють справжніх обрядових предметів):
0 — колесо з шістьма спицями й намистинами (тут ходить Господар; справжня стежка),
1 — хрест із гілок, обмотаний червоною ниткою, з китицею горобини (не звертай зі стежки),
2 — трилисник із лози з вузлом і солом'яною китицею (тут просять і лишають гостинець),
3 — обруч із розірваною павутиною ниток, пір'ям і кісточкою (стежка водить колом).
Можна перезапускати: python forest_hanging_gen.py [preview.png]
"""
import json
import math
import os
import sys

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
C = {
    'w': (150, 112, 70), 'W': (196, 160, 110), 'v': (96, 66, 38), 'x': (62, 40, 22),       # лоза: тіло, світло, тінь, темна кора
    'r': (178, 36, 30), 'R': (110, 18, 18), 'p': (226, 84, 62),                            # червона нитка
    's': (214, 184, 98), 'S': (246, 224, 150), 'o': (160, 128, 58),                        # солома
    'b': (232, 226, 204), 'B': (168, 160, 138),                                            # кістка
    'f': (226, 228, 230), 'F': (128, 132, 140), 'K': (58, 60, 68),                         # пір'я
    'a': (214, 140, 40), 'A': (150, 84, 20),                                               # бурштин
    'k': (40, 34, 30), 'e': (220, 54, 30), 'E': (140, 26, 16), 'g': (96, 116, 52),         # горобина з листком
    't': (204, 192, 166), 'T': (150, 138, 116),                                            # конопляна нитка
}


class Art:
    def __init__(self):
        self.m = {}

    def put(self, x, y, k):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < 16 and 0 <= y < 16:
            self.m[(x, y)] = k

    def line(self, pts, k='w'):
        cells = []
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            n = max(1, int(max(abs(x1 - x0), abs(y1 - y0)) * 2))
            for i in range(n + 1):
                c = (round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n))
                if c not in cells:
                    cells.append(c)
        for c in cells:
            self.put(*c, k)
        return cells

    def twig(self, pts):
        """Лозина з об'ємом: верхній край світліший, нижній у тіні, подекуди темний сучок."""
        cells = self.line(pts, 'w')
        cs = set(cells)
        for i, (x, y) in enumerate(cells):
            if (x, y - 1) not in cs:
                self.put(x, y, 'W' if (x * 3 + y) % 4 else 'w')
            elif (x, y + 1) not in cs:
                self.put(x, y, 'v')
            if (x * 7 + y * 5) % 11 == 0:
                self.put(x, y, 'x')
        return cells

    def ring(self, cx, cy, r, gap=None):
        pts = []
        for i in range(73):
            a = i * math.tau / 72
            if gap and gap[0] <= a <= gap[1]:
                if pts:
                    self.twig(pts)
                pts = []
                continue
            pts.append((cx + math.cos(a) * r, cy + math.sin(a) * r))
        if pts:
            self.twig(pts)

    def wrap(self, cells):
        """Обмотка червоною ниткою: смужки світла й тіні поперемінно."""
        for i, c in enumerate(cells):
            self.put(*c, 'r' if i % 2 == 0 else 'R')

    def dangle(self, x, y0, y1, bead):
        for y in range(y0, y1):
            self.put(x, y, 't' if y % 2 else 'T')
        for dy, row in enumerate(bead):
            for dx, k in enumerate(row):
                if k != '.':
                    self.put(x - len(row) // 2 + dx, y1 + dy, k)

    def stamp(self, x, y, rows):
        for dy, row in enumerate(rows):
            for dx, k in enumerate(row):
                if k != '.':
                    self.put(x + dx, y + dy, k)


FEATHER = ['.f.', 'fFf', 'fFf', 'fKf', '.F.', '.F.']
BEAD_A = ['aA', 'Aa']
BEAD_R = ['r', 'R']


def wheel():
    a = Art()
    cx, cy, r = 7.5, 6.5, 5.6
    for k in range(6):
        ang = k * math.pi / 3 + math.pi / 6
        a.line([(cx + math.cos(ang) * 1.2, cy + math.sin(ang) * 1.2), (cx + math.cos(ang) * (r - .6), cy + math.sin(ang) * (r - .6))], 'v')
    a.ring(cx, cy, r)
    a.stamp(7, 6, ['pr', 'Rr'])               # вузол-маточина
    a.stamp(7, 0, ['tT'])                     # петля, на якій висить
    a.dangle(4, 12, 13, BEAD_A)
    a.dangle(11, 12, 13, BEAD_A)
    a.dangle(7, 13, 14, BEAD_R)
    a.put(8, 13, 'T')
    a.put(8, 14, 'R')
    return a


def crossed():
    a = Art()
    c1 = a.twig([(2, 1), (7.5, 6.5), (13, 12)])
    c2 = a.twig([(13, 1), (7.5, 6.5), (2, 12)])
    # сучки-розвилки на кінцях
    a.line([(4, 3), (4, 1)], 'v')
    a.line([(11, 3), (11, 1)], 'v')
    a.line([(3, 10), (1, 10)], 'v')
    a.line([(12, 10), (14, 10)], 'v')
    # обмотка хрестом посередині
    a.stamp(6, 5, ['rpr', 'RrR', 'rRr'])
    a.put(7, 0, 't')
    a.put(7, 1, 'T')
    a.put(7, 2, 't')
    a.put(7, 3, 'r')
    # китиця горобини під хрестом, з листком
    a.dangle(7, 10, 12, ['.g..', 'eEe.', 'EeEe', '.eE.'])
    return a


def trefoil():
    a = Art()
    a.ring(7.5, 3.6, 2.6)
    a.ring(4.4, 7.6, 2.6)
    a.ring(10.6, 7.6, 2.6)
    a.stamp(6, 5, ['rpR', 'RrR', 'rRr'])        # вузол, де три петлі сходяться
    a.put(7, 0, 't')
    # солом'яна китиця, перев'язана ниткою
    a.stamp(5, 9, ['..SS..', '.sSSo.', '.rRrR.', 'sSsSso', 'sSoSs.', 'SsSoSs', 'o.s.oS'])
    return a


def hoop():
    a = Art()
    cx, cy, r = 7.5, 6, 5.8
    a.ring(cx, cy, r, gap=(.95, 1.35))      # обруч надламаний унизу праворуч
    # павутина з ниток: промені, з яких один розірваний
    for k, ang in enumerate((0, 1.05, 2.1, 3.15, 4.2, 5.25)):
        end = .55 if k == 1 else .93
        a.line([(cx + math.cos(ang) * 1.5, cy + math.sin(ang) * 1.5), (cx + math.cos(ang) * r * end, cy + math.sin(ang) * r * end)], 'T')
    for ang0 in (0, 2.1, 4.2):
        a.line([(cx + math.cos(ang0) * 3, cy + math.sin(ang0) * 3), (cx + math.cos(ang0 + 1.05) * 3, cy + math.sin(ang0 + 1.05) * 3)], 'R')
    a.stamp(6, 5, ['bB', 'Bb'])                # кісточка-намистина в осерді
    a.put(7, 0, 'T')
    a.stamp(11, 9, ['T', 't'])                 # обірваний кінчик
    a.dangle(4, 11, 12, FEATHER[:4])
    a.dangle(10, 12, 13, ['b', 'B', 'b'])
    return a


DESIGNS = [wheel, crossed, trefoil, hoop]


def image(art):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for (x, y), k in art.m.items():
        im.putpixel((x, y), C[k] + (255,))
    return im


def face(u0, v0, u1, v1):
    return {'uv': [u0, v0, u1, v1], 'texture': '#charm'}


def model(art):
    """Кожен рядок пікселів — смуги-бруски завтовшки 1; верхній ряд текстури — на висоті 13, нитка йде до 16."""
    els = [{'from': [7.75, 12.5, 7.75], 'to': [8.25, 16, 8.25],
            'faces': {d: face(7, 0, 8, 1) for d in ('north', 'south', 'east', 'west')}}]
    for y in range(16):
        x = 0
        while x < 16:
            if (x, y) not in art.m:
                x += 1
                continue
            x1 = x
            while x1 + 1 < 16 and (x1 + 1, y) in art.m:
                x1 += 1
            top = 13 - y
            els.append({'from': [x, top - 1, 7.5], 'to': [x1 + 1, top, 8.5], 'faces': {
                'north': face(x1 + 1, y, x, y + 1), 'south': face(x, y, x1 + 1, y + 1),
                'west': face(x, y, x + 1, y + 1), 'east': face(x1, y, x1 + 1, y + 1),
                'up': face(x, y, x1 + 1, y + 1), 'down': face(x, y, x1 + 1, y + 1)}})
            x = x1 + 1
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False,
            'textures': {'charm': '', 'particle': ''}, 'elements': els}


def run(preview=None):
    sheet = Image.new('RGBA', (4 * 20, 24), (60, 70, 50, 255))
    for i, d in enumerate(DESIGNS):
        art = d()
        tex = 'mythology_olenchik:block/hanging_charm_%d' % i
        image(art).save(os.path.join(ROOT, 'textures', 'block', 'hanging_charm_%d.png' % i))
        m = model(art)
        m['textures'] = {'charm': tex, 'particle': tex}
        with open(os.path.join(ROOT, 'models', 'block', 'hanging_charm_%d.json' % i), 'w', encoding='utf-8') as f:
            json.dump(m, f, indent=1)
        icon = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        body = image(art).resize((13, 13), Image.NEAREST)
        icon.alpha_composite(body, (2, 3))
        for y in range(0, 4):
            icon.putpixel((8, y), C['t' if y % 2 else 'T'] + (255,))
        icon.save(os.path.join(ROOT, 'textures', 'item', 'hanging_charm_%d.png' % i))
        sheet.alpha_composite(image(art), (i * 20 + 2, 6))
    with open(os.path.join(ROOT, 'models', 'block', 'hanging_charm_base.json'), 'w', encoding='utf-8') as f:
        json.dump({'textures': {'particle': 'mythology_olenchik:block/hanging_charm_0'}, 'elements': []}, f, indent=1)
    with open(os.path.join(ROOT, 'models', 'item', 'hanging_charm.json'), 'w', encoding='utf-8') as f:
        json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': 'mythology_olenchik:item/hanging_charm_0'}}, f, indent=1)
    with open(os.path.join(ROOT, 'blockstates', 'hanging_charm.json'), 'w', encoding='utf-8') as f:
        json.dump({'variants': {'symbol=%d' % i: {'model': 'mythology_olenchik:block/hanging_charm_base'} for i in range(4)}}, f, indent=1)
    if preview:
        sheet.resize((sheet.width * 8, sheet.height * 8), Image.NEAREST).save(preview)
    print('ok')


if __name__ == '__main__':
    run(sys.argv[1] if len(sys.argv) > 1 else None)
