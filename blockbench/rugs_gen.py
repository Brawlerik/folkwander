# Килими (блок rug): 12 узорів, кожен — дев'ять кусків «рамкою» (центр, край, кут, смуга, кінець, одинак), з яких
# предмет «Килим» складає килим 1x1..3x5. Текстури 16x16 (блоки — 16x16), моделі й blockstate.
# Узор малюється для всього полотна разом: край — облямівка з зубцями, поле — повторюваний мотив (ромб з гачками,
# восьмикутна зірка, дерево життя, смуги, шахівниця, зигзаг), кожен кусок — 16x16 вирізка з того самого полотна.
# Запуск: python blockbench/rugs_gen.py [аркуш.png]
import json, os, random, sys
from PIL import Image

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
PARTS = ['single', 'end', 'strip', 'corner', 'edge', 'center']
# які боки текстури мають облямівку (N, E, S, W) — у стані facing=north
BORDERS = {'single': 'NESW', 'end': 'NEW', 'strip': 'EW', 'corner': 'NW', 'edge': 'N', 'center': ''}

# (поле, облямівка, акцент, другий акцент, мотив)
PATTERNS = [
    ((150, 34, 34), (40, 30, 28), (236, 196, 80), (40, 90, 60), 'rhombus'),
    ((40, 34, 32), (150, 34, 34), (230, 214, 170), (200, 120, 40), 'star'),
    ((226, 210, 170), (120, 40, 30), (40, 80, 120), (170, 40, 40), 'tree'),
    ((60, 90, 70), (226, 204, 150), (170, 40, 40), (240, 230, 200), 'rhombus'),
    ((190, 120, 50), (60, 40, 30), (240, 220, 160), (130, 40, 30), 'zigzag'),
    ((44, 60, 110), (210, 180, 100), (226, 220, 200), (170, 40, 40), 'star'),
    ((120, 30, 50), (230, 210, 160), (40, 30, 30), (220, 150, 50), 'stripes'),
    ((230, 220, 196), (40, 34, 30), (150, 34, 34), (60, 90, 60), 'check'),
    ((90, 50, 40), (200, 160, 80), (230, 210, 170), (60, 100, 80), 'tree'),
    ((170, 60, 30), (50, 40, 34), (240, 200, 90), (60, 70, 120), 'zigzag'),
    ((60, 40, 70), (190, 150, 70), (230, 200, 120), (150, 50, 50), 'rhombus'),
    ((210, 190, 140), (90, 60, 40), (150, 40, 40), (40, 70, 110), 'stripes'),
]


def jit(c, rnd, n=7):
    k = rnd.randint(-n, n)
    return tuple(max(0, min(255, v + k)) for v in c) + (255,)


def motif(kind, x, y):
    """Колір поля в точці тайла (0..15): 0 — поле, 1 — акцент, 2 — другий акцент."""
    dx, dy = abs(x - 7.5), abs(y - 7.5)
    if kind == 'rhombus':
        d = dx + dy
        if d <= 2:
            return 2
        if 4 <= d <= 5:
            return 1
        if d >= 6.5 and (dx < 1 or dy < 1) and d <= 8:  # гачки
            return 1
        return 0
    if kind == 'star':
        if dx <= 1 and dy <= 5 or dy <= 1 and dx <= 5 or abs(dx - dy) <= 1 and dx <= 4:
            return 1
        if dx + dy <= 1.5:
            return 2
        return 0
    # мотиви симетричні до повороту на 90° — у кутах і на краях (повернуті шматки) поле не перекидається набік
    if kind == 'tree':  # квітка-розета з чотирма пелюстками й листками навскіс
        if dx + dy <= 1:
            return 2
        if (dx <= 1 and 2 <= dy <= 4) or (dy <= 1 and 2 <= dx <= 4):
            return 1
        if abs(dx - dy) < 0.6 and 3 <= dx <= 5:
            return 2
        return 0
    if kind == 'stripes':  # клітка-плахта
        gx, gy = x % 8 in (3, 4), y % 8 in (3, 4)
        return 2 if gx and gy else 1 if gx or gy else 0
    if kind == 'check':
        if (x // 4 + y // 4) % 2 == 0:
            return 1 if (x % 4 in (1, 2) and y % 4 in (1, 2)) else 0
        return 0
    if kind == 'zigzag':  # ромбова сітка з крапкою в кожному ромбі
        if (x + y) % 8 == 7 or (x - y) % 8 == 0:
            return 1
        if (x + y) % 8 == 3 and (x - y) % 8 == 4:
            return 2
        return 0
    return 0


def tile(pi, part):
    field, border, acc, acc2, kind = PATTERNS[pi]
    rnd = random.Random(pi * 31 + PARTS.index(part))
    cols = [field, acc, acc2]
    im = Image.new('RGBA', (16, 16))
    sides = BORDERS[part]
    for y in range(16):
        for x in range(16):
            e = {'N': y, 'S': 15 - y, 'W': x, 'E': 15 - x}
            dist = min([e[s] for s in sides], default=99)
            if dist == 0:
                c = tuple(max(0, v - 30) for v in border)  # рубець
            elif dist <= 3:
                # облямівка із зубцями — трикутники акценту вздовж краю
                along = x if min((e[s], s) for s in sides)[1] in 'NS' else y
                tooth = abs((along % 4) - 1.5)
                c = acc if dist == 2 and tooth < 1 else border
            elif dist == 4:
                c = acc
            else:
                c = cols[motif(kind, x, y)]
            im.putpixel((x, y), jit(c, rnd, 6))
    return im


def main():
    t = os.path.join(A, 'textures', 'block', 'rug')
    m = os.path.join(A, 'models', 'block', 'rug')
    os.makedirs(t, exist_ok=True)
    os.makedirs(m, exist_ok=True)
    variants = {}
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    for pi in range(len(PATTERNS)):
        for k, part in enumerate(PARTS):
            name = '%d_%s' % (pi, part)
            tile(pi, part).save(os.path.join(t, name + '.png'))
            tex = 'mythology_olenchik:block/rug/' + name
            model = {'parent': 'block/block', 'textures': {'rug': tex, 'particle': tex}, 'elements': [{'from': [0, 0, 0], 'to': [16, 1, 16], 'faces': {
                'up': {'uv': [0, 0, 16, 16], 'texture': '#rug'}, 'down': {'uv': [0, 0, 16, 16], 'texture': '#rug', 'cullface': 'down'},
                'north': {'uv': [0, 15, 16, 16], 'texture': '#rug'}, 'south': {'uv': [0, 15, 16, 16], 'texture': '#rug'},
                'east': {'uv': [0, 15, 16, 16], 'texture': '#rug'}, 'west': {'uv': [0, 15, 16, 16], 'texture': '#rug'}}}]}
            json.dump(model, open(os.path.join(m, name + '.json'), 'w'), indent=1)
            for f, r in rot.items():
                v = {'model': 'mythology_olenchik:block/rug/' + name}
                if r:
                    v['y'] = r
                variants['facing=%s,part=%d,pattern=%d' % (f, k, pi)] = v
    json.dump({'variants': variants}, open(os.path.join(A, 'blockstates', 'rug.json'), 'w'), indent=1)
    tile(0, 'single').save(os.path.join(A, 'textures', 'item', 'rug.png'))
    json.dump({'parent': 'item/generated', 'textures': {'layer0': 'mythology_olenchik:item/rug'}}, open(os.path.join(A, 'models', 'item', 'rug.json'), 'w'), indent=1)
    if len(sys.argv) > 1:  # аркуш: кожен узор складено в килим 3x5
        sh = Image.new('RGBA', (8 + 6 * (48 * 2 + 8), 8 + 2 * (80 * 2 + 8)), (60, 56, 52, 255))
        for pi in range(len(PATTERNS)):
            rug = Image.new('RGBA', (48, 80))
            for i in range(3):
                for j in range(5):
                    b = set()
                    if j == 0: b.add('N')
                    if j == 4: b.add('S')
                    if i == 0: b.add('W')
                    if i == 2: b.add('E')
                    part, r = pick(b)
                    rug.paste(tile(pi, part).rotate(-r, expand=False), (i * 16, j * 16))
            sh.paste(rug.resize((96, 160), Image.NEAREST), (8 + (pi % 6) * 104, 8 + (pi // 6) * 168))
        sh.save(sys.argv[1])


def pick(b):
    """Те саме, що RugBlocks.shape у Java: боки з облямівкою -> (кусок, поворот за годинниковою)."""
    order = 'NESW'
    for part in PARTS:
        base = BORDERS[part]
        for r in range(4):
            got = {order[(order.index(s) + r) % 4] for s in base}
            if got == b:
                return part, r * 90
    return 'center', 0


if __name__ == '__main__':
    main()
