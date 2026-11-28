"""Білий лелека: модель (частини → Java), пози для плавних переходів, текстури 2× (дорослий і пташеня), попередній перегляд.
python stork_gen.py [preview.png]
Можна перезапускати: перезаписує StorkModel.java (лише між маркерами GEN), stork.png, stork_chick.png.
"""
import math
import os
import re
import sys

from PIL import Image

import mobkit as M

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'StorkModel.java')
TW, TH, S = 64, 64, 2
M.TW[0] = TW
P, C = M.Part, M.Cube
PI = math.pi

# ------------------------------------------------------------------ геометрія (одиниці моделі; земля — y=24, морда — до -z)
PARTS = [
    P('body', None, (0, 12.5, 0), (-0.1, 0, 0), [C(0, 0, -2.5, -2.5, -4.5, 5, 5, 9)]),
    P('tail', 'body', (0, -1.2, 4.3), (0.22, 0, 0), [C(0, 14, -2, -0.5, 0, 4, 1, 3.5)]),
    P('neck1', 'body', (0, -1.5, -3.6), (0.32, 0, 0), [C(28, 0, -1, -4.5, -1, 2, 4.5, 2)]),
    P('neck2', 'neck1', (0, -4.2, 0), (-0.42, 0, 0), [C(36, 0, -1, -4, -1, 2, 4, 2)]),
    P('head', 'neck2', (0, -4, -0.2), (0.28, 0, 0), [C(0, 19, -1.5, -2.5, -2.5, 3, 2.5, 3.5)]),
    P('beak_up', 'head', (0, -1.25, -2.5), (0, 0, 0), [C(22, 19, -0.5, -0.5, -6, 1, 1, 6)]),
    P('beak_lo', 'head', (0, -0.25, -2.3), (0, 0, 0), [C(22, 27, -0.5, 0, -5.4, 1, 0.5, 5.4)]),
    P('twig', 'beak_up', (0, 0.3, -4.5), (0, 0.5, 0), [C(40, 14, -4, -0.5, -0.5, 8, 1, 1)]),
    P('prey', 'beak_up', (0, 0.4, -5.2), (0, 0, 0), [C(40, 18, -1, -0.5, -1, 2, 1.5, 2.5), C(50, 18, -0.25, 0, 1.4, 0.5, 0.5, 2.5)]),
    # ліве крило (+x); у спокої складене вздовж боку — поза SPREAD розгортає
    P('wing_l', 'body', (2.4, -2.1, -3.2), (-PI / 2, -PI / 2, 0), [C(0, 32, 0, -0.5, 0, 4.5, 1, 4.5)]),
    P('wing_l2', 'wing_l', (4.5, 0, 0), (0, 0, 0), [C(0, 42, 0, -0.5, 0, 6.5, 1, 4.5)]),
    P('wing_r', 'body', (-2.4, -2.1, -3.2), (-PI / 2, PI / 2, 0), [C(0, 32, -4.5, -0.5, 0, 4.5, 1, 4.5, True)]),
    P('wing_r2', 'wing_r', (-4.5, 0, 0), (0, 0, 0), [C(0, 42, -6.5, -0.5, 0, 6.5, 1, 4.5, True)]),
    # ноги: гомілка (оперена вгорі) → цівка → пальці
    P('leg_l', None, (1.2, 14.5, 0.6), (0, 0, 0), [C(44, 0, -0.5, 0, -0.5, 1, 4.5, 1)]),
    P('shin_l', 'leg_l', (0, 4.5, 0), (0, 0, 0), [C(48, 0, -0.5, 0, -0.5, 1, 5, 1)]),
    P('foot_l', 'shin_l', (0, 5, 0), (0, 0, 0), [C(44, 8, -1, -0.5, -2, 2, 0.5, 3)]),
    P('leg_r', None, (-1.2, 14.5, 0.6), (0, 0, 0), [C(44, 0, -0.5, 0, -0.5, 1, 4.5, 1, True)]),
    P('shin_r', 'leg_r', (0, 4.5, 0), (0, 0, 0), [C(48, 0, -0.5, 0, -0.5, 1, 5, 1, True)]),
    P('foot_r', 'shin_r', (0, 5, 0), (0, 0, 0), [C(44, 8, -1, -0.5, -2, 2, 0.5, 3, True)]),
]
NAMES = [p.name for p in PARTS]
BASE = {p.name: p.rot for p in PARTS}

# ------------------------------------------------------------------ пози: абсолютні кути (частини, яких нема, — як у спокої);
# 'name:pos' — зсув опорної точки. Java змішує їх вагами, що плавно наростають і спадають.
SPREAD = {'wing_l': (0, 0, -0.08), 'wing_r': (0, 0, 0.08), 'wing_l2': (0, 0.06, -0.04), 'wing_r2': (0, -0.06, 0.04)}
POSES = {
    # 0 політ: шия витягнута вперед, ноги — назад, крила розгорнуті
    'fly': dict(SPREAD, body=(0, 0, 0), neck1=(1.22, 0, 0), neck2=(0.12, 0, 0), head=(-1.3, 0, 0), tail=(0.05, 0, 0),
                leg_l=(1.35, 0, 0), leg_r=(1.35, 0, 0), shin_l=(0.15, 0, 0), shin_r=(0.15, 0, 0), foot_l=(0.9, 0, 0), foot_r=(0.9, 0, 0)),
    # 1 шукає їжу: голова до землі, дзьоб униз
    # (тулуб низько нахилений, шия витягнута вперед-униз, дзьоб прямовисно — кінчик над самою травою)
    'forage': {'body': (0.58, 0, 0), 'neck1': (1.04, 0, 0), 'neck2': (0.2, 0, 0), 'head': (-0.2, 0, 0), 'tail': (-0.2, 0, 0)},
    # 2 чистить пір'я: шия вигнута до лівого крила, крило трохи підняте
    'preen': {'neck1': (0.05, 0.9, 0.25), 'neck2': (0.55, 1.05, 0), 'head': (0.95, 0.4, 0), 'wing_l': (-PI / 2 + 0.25, -PI / 2 + 0.25, 0.0)},
    # 3 на одній нозі: праву підібрано, шия втягнута, дзьоб на грудях
    'oneleg': {'leg_r': (-0.9, 0, 0), 'shin_r': (2.35, 0, 0), 'foot_r': (-0.5, 0, 0), 'leg_l': (0, 0, -0.06), 'body:pos': (0.35, 0, 0),
               'neck1': (-0.05, 0, 0), 'neck2': (0.05, 0, 0), 'head': (0.85, 0, 0), 'neck2:pos': (0, 1.4, 0)},
    # 4 клекоче: голова закинута на спину, дзьоб угору (нижня щелепа тремтить окремо)
    'clatter': {'neck1': (-0.3, 0, 0), 'neck2': (-0.95, 0, 0), 'head': (-0.95, 0, 0), 'tail': (-0.25, 0, 0), 'beak_lo': (0.3, 0, 0),
                'wing_l': (-PI / 2 + 0.15, -PI / 2, -0.25), 'wing_r': (-PI / 2 + 0.15, PI / 2, 0.25)},
    # 5 сидить (у гнізді): ноги складені під тулубом
    'sit': {'body:pos': (0, 7.2, 0), 'body': (0.0, 0, 0), 'leg_l:pos': (0, 7.2, 0), 'leg_r:pos': (0, 7.2, 0), 'leg_l': (-1.45, 0, 0), 'leg_r': (-1.45, 0, 0),
            'shin_l': (2.9, 0, 0), 'shin_r': (2.9, 0, 0), 'neck1': (0.1, 0, 0), 'neck2': (-0.1, 0, 0), 'head': (0.35, 0, 0)},
    # 6 пташеня просить їсти: шия вгору, дзьоб розкритий, крильця тріпочуть
    'beg': {'neck1': (-0.2, 0, 0), 'neck2': (-0.25, 0, 0), 'head': (-0.75, 0, 0), 'beak_lo': (0.42, 0, 0),
            'wing_l': (-PI / 2 + 0.4, -PI / 2 + 0.3, -0.35), 'wing_r': (-PI / 2 + 0.4, PI / 2 - 0.3, 0.35)},
    # 7 годує в гнізді / б'є дзьобом (нахил униз, коротший за пошук)
    'bow': {'body': (0.35, 0, 0), 'neck1': (1.2, 0, 0), 'neck2': (0.45, 0, 0), 'head': (0.35, 0, 0), 'beak_lo': (0.3, 0, 0)},
    # 8 стоїть і дивиться (шия витягнута, насторожено)
    'alert': {'neck1': (0.0, 0, 0), 'neck2': (-0.1, 0, 0), 'head': (0.12, 0, 0), 'body': (-0.2, 0, 0)},
}
POSE_KEYS = list(POSES)

# ------------------------------------------------------------------ текстура
WHITE = (238, 236, 228)
SHADE = (204, 202, 196)
BLACK = (30, 28, 30)
BLACK2 = (52, 50, 54)
RED = (206, 58, 40)
RED_D = (158, 38, 28)
EYE = (20, 16, 16)
SKIN = (40, 34, 34)


def paint(chick=False):
    pt = M.Painter(TW, TH, S, seed=11 if not chick else 12)
    mix, mul = pt.mix, pt.mul
    W = (226, 224, 218) if chick else WHITE
    beak = (60, 54, 52) if chick else RED
    beak_d = (36, 32, 32) if chick else RED_D
    leg_c = (196, 170, 150) if chick else (214, 92, 70)

    def feathers(f, x, y, fw, fh, base=W):
        # м'які пасма пір'я: кожен третій ряд — ледь темніша смужка
        c = base
        if (y + (x // 3) % 2) % 4 == 0:
            c = mul(c, 0.94)
        if f == 'bottom':
            c = mul(c, 0.92)
        return c

    def body(f, x, y, fw, fh):
        c = feathers(f, x, y, fw, fh)
        if f in ('right', 'left') and y > fh * 0.7:
            c = mix(c, SHADE, 0.5)
        if chick:
            return mul(c, 0.97 + 0.03 * ((x * 7 + y * 3) % 3))
        return c

    pt.box(0, 0, 5, 5, 9, body, 'body', 0.025)

    def tail(f, x, y, fw, fh):
        c = feathers(f, x, y, fw, fh)
        if f == 'top' and y < 2:
            c = mul(c, 0.92)
        return c

    pt.box(0, 14, 4, 1, 3.5, tail, 'tail', 0.03)

    def neck(f, x, y, fw, fh):
        c = W
        if not chick and f == 'front' and y % 3 == 1:
            c = mul(c, 0.95)  # пір'я на волі шиї (довше, звисає)
        return c

    pt.box(28, 0, 2, 4.5, 2, neck, 'n1', 0.03)
    pt.box(36, 0, 2, 4, 2, neck, 'n2', 0.03)

    def head(f, x, y, fw, fh):
        c = W
        if f in ('right', 'left'):
            # око: чорне, з темною голою шкірою навколо (у лелеки — ледь червоний ободок)
            ex = fw - 3 if f == 'right' else 2  # ближче до дзьоба (на 'right' перед — праворуч)
            if abs(x - ex) <= 0 and y == 1:
                return EYE
            if abs(x - ex) <= 1 and abs(y - 1) <= 1:
                return (54, 40, 40) if not chick else (70, 66, 64)
        if f == 'front' and y >= fh - 2:
            return mul(beak_d, 1.1)
        return c

    pt.box(0, 19, 3, 2.5, 3.5, head, 'head', 0.02)

    def beak_fn(lower):
        def fn(f, x, y, fw, fh):
            if f == 'front':
                return beak_d
            # до кінчика світліше; по боках — темний розріз рота
            if f in ('right', 'left'):
                t = x / max(1, fw - 1)
                t = t if f == 'left' else 1 - t
                c = mix(beak, mul(beak, 1.18), t)
                return mul(c, 0.8) if (y == fh - 1 and not lower) else c
            if f == 'top':
                return mix(mul(beak, 1.12), beak, y / max(1, fh - 1))
            return mul(beak, 0.85)
        return fn

    pt.box(22, 19, 1, 1, 6, beak_fn(False), 'bu', 0.02)
    pt.box(22, 27, 1, 0.5, 5.4, beak_fn(True), 'bl', 0.02)

    # крила: кроючі білі, махові (задній край) — чорні з сизим відблиском; на нижній стороні махові теж чорні
    def wing_in(f, x, y, fw, fh):
        if chick:
            return mul(W, 0.93) if f in ('top', 'bottom') and y >= fh * 0.6 else W
        if f in ('top', 'bottom'):
            t = (fh - 1 - y) / max(1, fh - 1) if f == 'top' else y / max(1, fh - 1)  # 0 — передній край
            if t > 0.5:
                c = BLACK if (x + int(t * 10)) % 3 else BLACK2
                return c
            if t > 0.38:
                return mix(W, SHADE, 0.6)
            return feathers(f, x, y, fw, fh)
        if f in ('right', 'left'):
            t = x / max(1, fw - 1)
            t = t if f == 'left' else 1 - t
            return BLACK if t > 0.5 else W
        return W if f == 'front' else BLACK

    def wing_out(f, x, y, fw, fh):
        if chick:
            return mul(W, 0.9) if f in ('top', 'bottom') and y >= fh * 0.6 else W
        if f in ('top', 'bottom'):
            t = (fh - 1 - y) / max(1, fh - 1) if f == 'top' else y / max(1, fh - 1)
            # «пальці» махових на кінці крила: щілини між перами
            if x >= fw - 3 and t > 0.25 and (y % 3 == 2):
                return None
            if t < 0.22 and x < fw * 0.35:
                return feathers(f, x, y, fw, fh)
            c = BLACK if (x // 2 + y) % 4 else BLACK2
            return c
        if f == 'front':
            return mix(W, BLACK, x / max(1, fw - 1) * 1.4)
        return BLACK

    pt.box(0, 32, 4.5, 1, 4.5, wing_in, 'wi', 0.03)
    pt.box(0, 42, 6.5, 1, 4.5, wing_out, 'wo', 0.04)

    def leg(upper):
        def fn(f, x, y, fw, fh):
            if upper and y < 3:
                return mix(W, SHADE, y / 3)  # оперена гомілка
            if upper and y < 4:
                return mul(leg_c, 0.9)
            c = leg_c
            if y % 3 == 0:
                c = mul(c, 0.9)  # лусочки
            return c
        return fn

    pt.box(40, 14, 8, 1, 1, lambda f, x, y, fw, fh: (112, 84, 52) if (x // 3 + y) % 2 else (92, 66, 40), 'twig', 0.05)
    pt.box(40, 18, 2, 1.5, 2.5, lambda f, x, y, fw, fh: (20, 18, 18) if f == 'front' and y == 0 and x in (0, 3) else (118, 104, 92), 'prey', 0.06)
    pt.box(50, 18, 0.5, 0.5, 2.5, lambda f, x, y, fw, fh: (196, 150, 150), 'ptail', 0.02)
    pt.box(44, 0, 1, 4.5, 1, leg(True), 'lu', 0.02)
    pt.box(48, 0, 1, 5, 1, leg(False), 'll', 0.02)
    pt.box(44, 8, 2, 0.5, 3, lambda f, x, y, fw, fh: mul(leg_c, 0.92) if f != 'top' or x in (0, 3) or y < 2 else leg_c, 'ft', 0.02)
    return pt


# ------------------------------------------------------------------ Java

def java_poses():
    rows, pos_rows = [], []
    for k in POSE_KEYS:
        rot = []
        pos = []
        for p in PARTS:
            r = POSES[k].get(p.name)
            b = BASE[p.name]
            rot += [r[i] - b[i] if r else 0.0 for i in range(3)]
            d = POSES[k].get(p.name + ':pos')
            pos += list(d) if d else [0.0, 0.0, 0.0]
        rows.append('\t\t\t{' + ', '.join(M.fmt(v) if v else '0' for v in rot) + '}')
        pos_rows.append('\t\t\t{' + ', '.join(M.fmt(v) if v else '0' for v in pos) + '}')
    keys = '\n'.join('\tpublic static final int %s = %d;' % (k.upper(), i) for i, k in enumerate(POSE_KEYS))
    names = ', '.join('"%s"' % n for n in NAMES)
    return ('%s\n\tpublic static final int POSES = %d;\n\tstatic final String[] PART_NAMES = {%s};\n'
            '\t/** Різниця кожної пози від спокою: [поза][частина*3 + вісь]. */\n\tstatic final float[][] POSE_ROT = {\n%s};\n'
            '\tstatic final float[][] POSE_POS = {\n%s};\n') % (keys, len(POSE_KEYS), names, ',\n'.join(rows), ',\n'.join(pos_rows))


def write_java():
    s = open(JAVA, encoding='utf-8').read()
    gen = '\t// GEN-BEGIN (stork_gen.py)\n' + java_poses() + '\n' + M.java_lookup(PARTS) + '\n\tpublic static LayerDefinition createBodyLayer() {\n' + M.java_layer(PARTS, TW, TH) + '\n\t}\n\t// GEN-END\n'
    s2 = re.sub(r'\t// GEN-BEGIN.*?// GEN-END\n', lambda m: gen, s, flags=re.S)
    open(JAVA, 'w', encoding='utf-8').write(s2)


def pose_dict(k, w=1.0, extra=None):
    out = {}
    for name, v in POSES[k].items():
        if name.endswith(':pos'):
            out[name] = tuple(x * w for x in v)
        else:
            b = BASE[name]
            out[name] = tuple(b[i] + (v[i] - b[i]) * w for i in range(3))
    if extra:
        out.update(extra)
    return out


if __name__ == '__main__':
    os.makedirs(os.path.join(A, 'textures', 'entities'), exist_ok=True)
    adult = paint(False)
    adult.save(os.path.join(A, 'textures', 'entities', 'stork.png'))
    chick = paint(True)
    chick.save(os.path.join(A, 'textures', 'entities', 'stork_chick.png'))
    if os.path.exists(JAVA):
        write_java()
    if len(sys.argv) > 1:
        tex = adult.img
        flap = lambda a: {'wing_l': (0, 0, a), 'wing_r': (0, 0, -a), 'wing_l2': (0, 0.06, a * 0.6), 'wing_r2': (0, -0.06, -a * 0.6)}
        shots = [({}, 35, 'стоїть'), ({}, -60, 'збоку'), (pose_dict('forage'), 50, 'шукає їжу'), (pose_dict('preen'), 30, 'чистить пір\'я'),
                 (pose_dict('oneleg'), 40, 'на одній нозі'), (pose_dict('clatter'), 60, 'клекоче'), (pose_dict('sit'), 35, 'сидить'),
                 (pose_dict('fly'), 30, 'планерує'), (pose_dict('fly', extra=flap(0.75)), 160, 'мах униз'), (pose_dict('fly', extra=flap(-0.7)), 20, 'мах угору'),
                 (pose_dict('bow'), 40, 'годує'), (pose_dict('alert'), -40, 'насторожі')]
        ims = [M.render(PARTS, tex, pose=p, yaw=y, pitch=(32 if 'мах' in t or t == 'планерує' else 18), scale=11, size=(380, 340), origin=(0.5, 0.86 if 'мах' not in t and t != 'планерує' else 0.7))
               for p, y, t in shots]
        M.sheet(ims, 4, sys.argv[1], [t for _, _, t in shots])
        ch = [M.render(PARTS, chick.img, pose=p, yaw=y, scale=11, size=(380, 340), origin=(0.5, 0.86)) for p, y in ((pose_dict('sit'), 35), (pose_dict('sit', extra=pose_dict('beg')), 50))]
        M.sheet(ch, 2, sys.argv[1].replace('.png', '_chick.png'))
    print('stork ok')
