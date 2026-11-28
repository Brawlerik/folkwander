"""Господарство (беклог І 52–59): декор двору — корито (koryto) і дерев'яний плуг (plug); модель гарби (двоколісний
господарський віз, яким воли возять снопи) і дишла плуга для упряжки FarmTeamEntity; текстура farm_wagon.png (2×).
Можна запускати повторно.  python farm_gen.py [preview.png]"""
import json
import math
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import mobkit as M
from mobkit import Part, Cube

ROOT = os.path.dirname(HERE)
RES = os.path.join(ROOT, 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'mythology_olenchik')
D = os.path.join(RES, 'data', 'mythology_olenchik')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'FarmWagonModel.java')
TW, TH, S = 128, 96, 2

# ------------------------------------------------------------------ декор: корито й плуг (коробки в пікселях, перед — північ)

KORYTO = [
    ((1, 0, 4, 15, 2, 12), 'dwood'),   # дно (видовбана колода)
    ((1, 2, 4, 15, 6, 5), 'dwood'),    # стінки
    ((1, 2, 11, 15, 6, 12), 'dwood'),
    ((1, 2, 5, 2, 6, 11), 'dwood'),    # торці
    ((14, 2, 5, 15, 6, 11), 'dwood'),
    ((2, 2, 5, 14, 4.5, 11), 'water'),  # вода
    ((3, 0, 3, 5, 1, 13), 'wood'),     # підкладки
    ((11, 0, 3, 13, 1, 13), 'wood'),
]
PLUG = [
    ((7, 6, 0, 9, 8, 13), 'wood'),       # гряділь (довга балка)
    ((7, 1, 9, 9, 6, 11), 'wood'),       # стояк
    ((6, 0, 7, 10, 1, 13), 'iron'),      # леміш
    ((7.5, 1.5, 3, 8.5, 6, 4), 'iron'),  # ніж (чересло)
    ((5, 1, 12, 6, 14, 13), 'wood'),     # чепіги
    ((10, 1, 12, 11, 14, 13), 'wood'),
    ((5, 12, 12, 11, 13, 13), 'wood'),   # поперечка
    ((6.5, 4, 0, 9.5, 7, 1), 'iron'),    # гак для ланцюга
]


def element(box, tex):
    x0, y0, z0, x1, y1, z1 = box
    fs = {}
    for f in ('north', 'south', 'east', 'west', 'up', 'down'):
        if f in ('north', 'south'):
            uv = [x0, 16 - y1, x1, 16 - y0]
        elif f in ('east', 'west'):
            uv = [z0, 16 - y1, z1, 16 - y0]
        else:
            uv = [x0, z0, x1, z1]
        fs[f] = {'uv': uv, 'texture': '#' + tex}
    return {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': fs}


def decor(name, boxes):
    texs = sorted({t for _, t in boxes})
    model = {'parent': 'block/block', 'render_type': 'cutout',
             'textures': dict({t: 'mythology_olenchik:block/decor/' + ('dirtywater' if t == 'water' else t) for t in texs}, particle='mythology_olenchik:block/decor/wood'),
             'elements': [element(b, t) for b, t in boxes]}
    with open(os.path.join(A, 'models', 'block', name + '.json'), 'w') as f:
        json.dump(model, f, indent=2)
    bs = {'variants': {}}
    for facing, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        v = {'model': 'mythology_olenchik:block/' + name}
        if y:
            v['y'] = y
        bs['variants']['facing=' + facing] = v
    with open(os.path.join(A, 'blockstates', name + '.json'), 'w') as f:
        json.dump(bs, f, indent=2)
    with open(os.path.join(A, 'models', 'item', name + '.json'), 'w') as f:
        json.dump({'parent': 'mythology_olenchik:block/' + name}, f, indent=2)
    loot = {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'mythology_olenchik:' + name}],
                                                  'conditions': [{'condition': 'minecraft:survives_explosion'}]}]}
    with open(os.path.join(D, 'loot_tables', 'blocks', name + '.json'), 'w') as f:
        json.dump(loot, f, indent=2)
    # Java: коробки для форми
    return '{' + ', '.join('{' + ', '.join('%.1f' % v for v in b) + '}' for b, _ in boxes) + '}'


# ------------------------------------------------------------------ гарба

PARTS = [
    Part('bed', None, (0, 15, 0), cubes=[Cube(0, 0, -7, -1, -10, 14, 2, 20)]),
    Part('rail_l', 'bed', (0, 0, 0), cubes=[Cube(0, 24, 6, -5, -10, 1, 4, 20)]),
    Part('rail_r', 'bed', (0, 0, 0), cubes=[Cube(0, 24, -7, -5, -10, 1, 4, 20, mirror=True)]),
    Part('board_f', 'bed', (0, 0, 0), cubes=[Cube(0, 50, -6, -4, -10, 12, 3, 1)]),
    Part('board_b', 'bed', (0, 0, 0), cubes=[Cube(28, 50, -6, -4, 9, 12, 3, 1)]),
    Part('axle', None, (0, 17, 0), cubes=[Cube(70, 0, -9, -1, -1, 18, 2, 2)]),
    Part('wheel_l', None, (8.5, 17, 0), cubes=[Cube(70, 8, -1, -7, -7, 2, 14, 14), Cube(104, 8, -1, -1.5, -1.5, 3, 3, 3)]),
    Part('wheel_r', None, (-8.5, 17, 0), cubes=[Cube(70, 8, -1, -7, -7, 2, 14, 14, mirror=True), Cube(104, 8, -2, -1.5, -1.5, 3, 3, 3, mirror=True)]),
    Part('pole', None, (0, 15.5, -10), (-0.1, 0, 0), cubes=[Cube(60, 40, -0.5, -0.5, -24, 1, 1, 24)]),
    Part('ppole', None, (0, 17, 0), (-0.22, 0, 0), cubes=[Cube(60, 40, -0.5, -0.5, -24, 1, 1, 24)]),
    # ручний віз: дві ручки-оглоблі з поперечкою на кінці — тягнути руками
    Part('handles', None, (0, 15, -10), (-0.15, 0, 0), cubes=[Cube(60, 66, -5.5, -0.5, -18, 1, 1, 18), Cube(60, 66, 4.5, -0.5, -18, 1, 1, 18, mirror=True),
                                                              Cube(0, 58, -4.5, -0.5, -17, 9, 1, 1)]),
]

WOOD = (138, 104, 70)
WOOD_D = (98, 72, 46)
WOOD_L = (164, 128, 88)
IRON = (70, 70, 74)


def paint():
    pt = M.Painter(TW, TH, S, seed=31)

    def plank(f, x, y, fw, fh):
        # дошки вздовж довгої осі; темні шви, сучки
        c = WOOD
        if f in ('top', 'bottom'):
            if x % 6 == 5:
                return WOOD_D
            if (x * 7 + y // 9) % 23 == 0:
                return pt.mul(WOOD_D, 1.1)
            return pt.mul(c, 1.0 + 0.05 * math.sin(y * 0.5 + x))
        if y == 0:
            return WOOD_L
        return pt.mul(c, 0.92)

    pt.box(0, 0, 14, 2, 20, plank, 'bed', 0.05)

    def rail(f, x, y, fw, fh):
        if f in ('right', 'left'):
            # драбина: дві жердини й щаблі
            if y < 2 or y >= fh - 2 or x % 8 in (0, 1):
                return WOOD_L if y < 2 else WOOD
            return None
        return WOOD

    pt.box(0, 24, 1, 4, 20, rail, 'rail', 0.06)
    pt.box(0, 50, 12, 3, 1, lambda f, x, y, fw, fh: WOOD_D if y == fh - 1 else WOOD, 'bf', 0.05)
    pt.box(28, 50, 12, 3, 1, lambda f, x, y, fw, fh: WOOD_D if y == fh - 1 else WOOD, 'bb', 0.05)
    pt.box(70, 0, 18, 2, 2, lambda f, x, y, fw, fh: WOOD_D, 'axle', 0.05)

    def wheel(f, x, y, fw, fh):
        if f != 'left':
            return None  # лише один диск (зовнішня грань), інакше видно два кола
        cx, cy = (fw - 1) / 2, (fh - 1) / 2
        dx, dy = x - cx, y - cy
        r = math.hypot(dx, dy)
        R = fw / 2
        if r > R - 0.75:  # рівне коло без зубців
            return None
        if r > R - 3.2:
            return IRON if r > R - 1.3 else WOOD_D  # обід з залізною шиною
        if r < 3.2:
            return WOOD_D if r > 2 else IRON  # маточина
        a = math.atan2(dy, dx)
        for k in range(6):
            sa = k * math.pi / 3
            if abs(math.sin(a - sa)) * r < 1.1 and math.cos(a - sa) > 0:
                return WOOD  # спиці
        return None

    pt.box(70, 8, 2, 14, 14, wheel, 'wheel', 0.05)

    def hub(f, x, y, fw, fh):
        # маточина: виступає назовні, залізний ковпак з чекою
        if f == 'left':
            return (40, 40, 44) if 2 <= x <= 3 and 2 <= y <= 3 else IRON
        return WOOD_D if (x + y) % 4 else pt.mul(WOOD_D, 0.85)

    pt.box(104, 8, 3, 3, 3, hub, 'hub', 0.05)
    pt.box(60, 40, 1, 1, 24, lambda f, x, y, fw, fh: WOOD if (x + y) % 9 else WOOD_D, 'pole', 0.06)
    pt.box(60, 66, 1, 1, 18, lambda f, x, y, fw, fh: WOOD_L if (f in ('right', 'left', 'top') and x < 8) else (WOOD if (x + y) % 7 else WOOD_D), 'hdl', 0.06)
    # поперечка ручок, витерта долонями посередині
    pt.box(0, 58, 9, 1, 1, lambda f, x, y, fw, fh: WOOD_L if 4 <= x < fw - 4 else WOOD, 'grip', 0.05)
    pt.save(os.path.join(A, 'textures', 'entities', 'farm_wagon.png'))
    return pt.img


def gen_java():
    if not os.path.exists(JAVA):
        return
    out = ['\t// GEN-BEGIN (farm_gen.py)', '\tpublic static LayerDefinition createBodyLayer() {', M.java_layer(PARTS, TW, TH), '\t}', '\t// GEN-END']
    s = open(JAVA, encoding='utf-8').read()
    s2 = re.sub(r'\t// GEN-BEGIN.*?// GEN-END', lambda m: '\n'.join(out), s, flags=re.S)
    open(JAVA, 'w', encoding='utf-8').write(s2)


if __name__ == '__main__':
    print('koryto', decor('koryto', KORYTO))
    print('plug', decor('plug', PLUG))
    img = paint()
    gen_java()
    if len(sys.argv) > 1:
        M.TW[0] = TW
        cells = [M.render(PARTS, img, {}, yaw=y, pitch=20, scale=9, size=(380, 300), origin=(0.5, 0.85), hidden=('ppole', 'pole')) for y in (-40, 30, 90)]
        M.sheet(cells, 3, sys.argv[1], ['3/4', 'перед', 'бік'])
