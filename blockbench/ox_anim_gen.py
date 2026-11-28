"""Віл (беклог Ж 36–39): ієрархія частин під плавні пози — пастися, лягти/встати, пити, чухатися, загрожувати.
Текстура та сама (ox_gen.py, 128×64 UV, 2×). Скрипт переписує GEN-секцію OxModel.java і (з аргументом) малює превʼю поз.
Можна запускати повторно."""
import math
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import mobkit as M
from mobkit import Part, Cube

JAVA = os.path.join(os.path.dirname(HERE), 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'OxModel.java')
TEX = os.path.join(os.path.dirname(HERE), 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'textures', 'entities', 'ox.png')

PARTS = [
    Part('torso', None, (0, 9, 0), cubes=[Cube(0, 0, -5, -5, -9, 10, 10, 18), Cube(60, 0, -4, -8, -9, 8, 3, 6)]),
    Part('neck', 'torso', (0, -2, -8), cubes=[Cube(100, 0, -3, -4, -5, 6, 8, 4), Cube(30, 40, -1, 3, -6, 2, 6, 7)]),
    Part('head', 'neck', (0, -2, -4), (0.35, 0, 0), cubes=[Cube(0, 30, -3.5, -3, -7, 7, 8, 7), Cube(30, 30, -2.5, 1, -10, 5, 4, 3)]),
    Part('ear_r', 'head', (-3.5, -1, -3.5), cubes=[Cube(50, 30, -3, -1, -0.5, 3, 2, 1)]),
    Part('ear_l', 'head', (3.5, -1, -3.5), cubes=[Cube(50, 30, 0, -1, -0.5, 3, 2, 1, mirror=True)]),
]
for s in (1, -1):
    n = 'l' if s > 0 else 'r'
    PARTS += [Part('horn_' + n, 'head', (3.5 * s, -2.5, -4), cubes=[Cube(60, 12, 0 if s > 0 else -4, -1, -1, 4, 2, 2, mirror=s < 0)]),
              Part('horn_mid_' + n, 'horn_' + n, (3.2 * s, 0, 0), (-0.25, 0, 0.45 * s), cubes=[Cube(74, 12, -1, -5, -1, 2, 5, 2)]),
              Part('horn_tip_' + n, 'horn_mid_' + n, (0, -4.6, 0), (-0.2, 0, -0.9 * s), cubes=[Cube(84, 12, -1, -3, -1, 2, 3, 2)])]
PARTS += [
    Part('tail', 'torso', (0, -4, 9), (0.12, 0, 0), cubes=[Cube(82, 30, -0.5, 0, -0.5, 1, 9, 1)]),
    Part('tassel', 'tail', (0, 8, 0), cubes=[Cube(88, 30, -1, 0, -1, 2, 3, 2)]),
    Part('yoke', 'torso', (0, -7, -10.5), cubes=[Cube(0, 48, -9, -1, -1, 18, 2, 2), Cube(100, 14, -4.5, 0, -0.5, 1, 7, 1), Cube(100, 14, 3.5, 0, -0.5, 1, 7, 1),
                                                 Cube(110, 14, -1.5, -3, -1.5, 3, 2, 3)]),
]
for nm, x, z in (('leg_fl', 3, -6), ('leg_fr', -3, -6), ('leg_bl', 3, 7), ('leg_br', -3, 7)):
    PARTS.append(Part(nm, None, (x, 14, z), cubes=[Cube(64, 30, -2, 0, -2, 4, 10, 4, mirror=x < 0)]))


def lie_pose(w):
    """Лягає: спершу стає на передні коліна, потім опускає зад. Встає навпаки — спершу зад. Тут w 0..1 (на клієнті так само)."""
    def ss(t):
        t = max(0.0, min(1.0, t))
        return t * t * (3 - 2 * t)
    f, b = ss(w * 1.6), ss(w * 1.6 - 0.6)
    dropF, dropB = 8.2 * f, 8.0 * b
    p = {'torso:pos': (0, (dropF + dropB) / 2, 0), 'torso': ('+', math.atan2(dropF - dropB, 15), 0, 0)}
    for nm, front, side in (('leg_fl', 1, 1), ('leg_fr', 1, -1), ('leg_bl', 0, 1), ('leg_br', 0, -1)):
        k = f if front else b
        drop = dropF if front else dropB
        if front:
            p[nm] = (1.5 * k, 0, 0)
            p[nm + ':pos'] = (0, drop - 1.4 * k, 1.5 * k)
        else:
            p[nm] = (-1.45 * k, 0, -0.35 * side * k)
            p[nm + ':pos'] = (0.6 * side * k, drop - 1.5 * k, -1.5 * k)
    return p


POSES = {
    'graze': {'neck': ('+', 0.95, 0, 0), 'head': ('+', 0.5, 0, 0), 'neck:pos': (0, 3.2, -0.5), 'torso': ('+', 0.05, 0, 0), 'torso:pos': (0, 0.5, 0)},
    'drink': {'neck': ('+', 1.05, 0, 0), 'head': ('+', 0.6, 0, 0), 'neck:pos': (0, 3.8, -0.8), 'torso': ('+', 0.08, 0, 0), 'torso:pos': (0, 0.8, 0),
              'leg_fl': ('+', -0.18, 0, -0.08), 'leg_fr': ('+', -0.18, 0, 0.08)},
    'threat': {'neck': ('+', 0.42, 0, 0), 'head': ('+', 0.3, 0, 0), 'torso': ('+', 0.05, 0, 0), 'torso:pos': (0, 0.5, -0.3),
               'leg_fl': ('+', -0.3, 0, 0), 'leg_bl': ('+', 0.18, 0, 0), 'leg_br': ('+', 0.18, 0, 0)},
    'rub': {'torso': ('+', 0, 0.1, 0.12), 'torso:pos': (0.9, 0.3, 0), 'neck': ('+', 0.1, 0.25, 0), 'leg_fl': ('+', 0, 0, -0.12), 'leg_bl': ('+', 0, 0, -0.12)},
    'alert': {'neck': ('+', -0.3, 0, 0), 'head': ('+', -0.12, 0, 0), 'ear_l': ('+', 0, -0.5, -0.2), 'ear_r': ('+', 0, 0.5, 0.2)},
}
NAMES = ['graze', 'drink', 'threat', 'rub', 'alert']


def flat(pose):
    rot, pos = [], []
    for p in PARTS:
        r = pose.get(p.name)
        if r is None:
            rot += [0, 0, 0]
        elif r[0] == '+':
            rot += list(r[1:])
        else:
            rot += [r[0] - p.rot[0], r[1] - p.rot[1], r[2] - p.rot[2]]
        pos += list(pose.get(p.name + ':pos', (0, 0, 0)))
    return rot, pos


def jarr(vals):
    return '{' + ', '.join(M.fmt(round(v, 4)) for v in vals) + '}'


def gen():
    out = ['\t// GEN-BEGIN (ox_anim_gen.py)']
    for i, n in enumerate(NAMES):
        out.append('\tpublic static final int %s = %d;' % (n.upper(), i))
    out.append('\tpublic static final int POSES = %d;' % len(NAMES))
    for i, p in enumerate(PARTS):
        out.append('\tstatic final int P_%s = %d;' % (p.name.upper(), i))
    rots, poss = zip(*(flat(POSES[n]) for n in NAMES))
    out.append('\tstatic final float[][] POSE_ROT = {' + ', '.join(jarr(r) for r in rots) + '};')
    out.append('\tstatic final float[][] POSE_POS = {' + ', '.join(jarr(p) for p in poss) + '};')
    out.append(M.java_lookup(PARTS))
    out.append('\tpublic static LayerDefinition createBodyLayer() {')
    out.append(M.java_layer(PARTS, 128, 64))
    out.append('\t}')
    out.append('\t// GEN-END')
    s = open(JAVA, encoding='utf-8').read()
    s2 = re.sub(r'\t// GEN-BEGIN.*?// GEN-END', lambda m: '\n'.join(out), s, flags=re.S)
    assert s2 != s or '// GEN-BEGIN' in s
    open(JAVA, 'w', encoding='utf-8').write(s2)


def preview(path):
    from PIL import Image
    M.TW[0] = 128
    tex = Image.open(TEX).convert('RGBA')
    hide = ('yoke',)
    cells, labels = [], []

    def add(pose, lab, yaw=-50):
        cells.append(M.render(PARTS, tex, pose, yaw=yaw, pitch=14, scale=7, size=(360, 300), origin=(0.5, 0.86), hidden=hide))
        labels.append(lab)
    add({}, 'stand')
    for n in NAMES:
        add(POSES[n], n)
    for w in (0.35, 0.6, 1.0):
        add(lie_pose(w), 'lie %.2f' % w)
    add(lie_pose(1.0), 'lie side', yaw=90)
    lp = lie_pose(1.0)
    lp['neck'] = ('+', 0.1, 0.45, 0)
    lp['head'] = ('+', 0.1, 0.35, 0.15)
    add(lp, 'lie rest')
    M.sheet(cells, 4, path, labels)


if __name__ == '__main__':
    gen()
    if len(sys.argv) > 1:
        preview(sys.argv[1])
