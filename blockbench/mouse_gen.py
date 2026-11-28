"""Польова миша: модель (частини → Java), пози для плавних переходів, текстура 2×, попередній перегляд.
Округле тільце з ширшим задом, гостра мордочка з рожевим носиком і вусами, великі круглі вуха з рожевим нутром,
блискучі чорні очі, передні лапки-«ручки» (вмивається, тримає зернятко), задні лапи з довгими ступнями, хвіст із трьох
ланок (гнеться хвилею). Можна перезапускати: перезаписує MouseModel.java (лише між маркерами GEN) і mouse.png.
  python mouse_gen.py [preview.png]
"""
import math
import os
import re
import sys

import mobkit as M

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'MouseModel.java')
TW, TH, S = 32, 32, 2
M.TW[0] = TW
P, C = M.Part, M.Cube

# земля — y=24, морда — до -z
PARTS = [
    P('body', None, (0, 21.6, 0.3), (0, 0, 0), [C(0, 0, -1.75, -1.75, -2.75, 3.5, 3.5, 5.5), C(0, 10, -2, -1.5, 0.25, 4, 3, 2.5)]),
    # очі — чорні бусинки, що трохи випирають з боків голови (ближче до мордочки, перед вухами)
    P('head', 'body', (0, -0.5, -2.6), (0.08, 0, 0), [C(18, 0, -1.25, -1.5, -2.2, 2.5, 2.5, 2.5), C(8, 24, 1.0, -1.0, -1.95, 0.5, 1, 1),
                                                      C(8, 24, -1.5, -1.0, -1.95, 0.5, 1, 1, True)]),
    P('snout', 'head', (0, -0.25, -2.0), (0.1, 0, 0), [C(18, 6, -0.75, -0.75, -1.5, 1.5, 1.5, 1.5), C(25, 6, -0.5, -0.5, -2.0, 1, 0.5, 0.5)]),
    P('whisk_l', 'snout', (0.7, 0, -1.1), (0, -0.45, 0.12), [C(20, 10, 0, -0.75, 0, 3, 1.5, 0)]),
    P('whisk_r', 'snout', (-0.7, 0, -1.1), (0, 0.45, -0.12), [C(20, 10, -3, -0.75, 0, 3, 1.5, 0, True)]),
    P('ear_l', 'head', (0.85, -1.3, -0.6), (-0.15, -0.35, 0.35), [C(14, 10, -0.5, -1.9, -0.25, 2, 2, 0.5)]),
    P('ear_r', 'head', (-0.85, -1.3, -0.6), (-0.15, 0.35, -0.35), [C(14, 10, -1.5, -1.9, -0.25, 2, 2, 0.5, True)]),
    P('arm_l', 'body', (0.95, 0.4, -1.9), (0, 0, 0), [C(26, 10, -0.5, 0, -0.5, 1, 2, 1)]),
    P('arm_r', 'body', (-0.95, 0.4, -1.9), (0, 0, 0), [C(26, 10, -0.5, 0, -0.5, 1, 2, 1, True)]),
    P('tail1', 'body', (0, 0.7, 2.7), (-0.42, 0, 0), [C(15, 16, -0.5, -0.5, 0, 1, 1, 2.5, False, -0.12)]),
    P('tail2', 'tail1', (0, 0, 2.35), (0.22, 0, 0), [C(23, 16, -0.5, -0.5, 0, 1, 1, 2.5, False, -0.22)]),
    P('tail3', 'tail2', (0, 0, 2.3), (0.2, 0, 0), [C(0, 21, -0.25, -0.25, 0, 0.5, 0.5, 2.5)]),
    # задні лапи — окремо від тулуба (лишаються на землі, коли миша стає стовпчиком)
    P('leg_l', None, (1.35, 22.0, 1.7), (0, 0, 0), [C(0, 16, -0.75, -0.5, -1, 1.5, 2, 2), C(8, 16, -0.5, 1.5, -1.8, 1, 0.5, 2)]),
    P('leg_r', None, (-1.35, 22.0, 1.7), (0, 0, 0), [C(0, 16, -0.75, -0.5, -1, 1.5, 2, 2, True), C(8, 16, -0.5, 1.5, -1.8, 1, 0.5, 2, True)]),
]
NAMES = [p.name for p in PARTS]
BASE = {p.name: p.rot for p in PARTS}

# пози — абсолютні кути; 'name:pos' — зсув опорної точки
SITUP = {'body': (-1.05, 0, 0), 'body:pos': (0, -0.2, 1.3), 'head': (0.95, 0, 0), 'tail1': (0.7, 0, 0), 'tail2': (0.15, 0, 0),
         'leg_l': (-0.35, 0, 0), 'leg_r': (-0.35, 0, 0), 'leg_l:pos': (0, 0.2, 0.3), 'leg_r:pos': (0, 0.2, 0.3)}
POSES = {
    # 0 стовпчиком: стала на задні лапки, лапки притиснуті до грудей, оглядається
    'rear': dict(SITUP, arm_l=(0.85, 0, -0.15), arm_r=(0.85, 0, 0.15)),
    # 1 вмивається: сидить, лапки до мордочки (тре ними — у Java)
    'groom': dict(SITUP, body=(-0.85, 0, 0), head=(1.05, 0, 0), arm_l=(1.75, -0.25, -0.25), arm_r=(1.75, 0.25, 0.25), snout=(0.3, 0, 0)),
    # 2 їсть: сидить, тримає зернятко обома лапками біля рота
    'eat': dict(SITUP, body=(-0.8, 0, 0), head=(1.15, 0, 0), arm_l=(1.45, -0.2, -0.1), arm_r=(1.45, 0.2, 0.1), snout=(0.35, 0, 0)),
    # 3 нюхає землю: голова донизу, хвіст витягнутий
    'sniff': {'body': (0.12, 0, 0), 'head': (0.55, 0, 0), 'snout': (0.25, 0, 0), 'tail1': (-0.3, 0, 0)},
    # 4 завмерла: притиснулась до землі, вуха назад
    'freeze': {'body:pos': (0, 0.6, 0), 'body': (0.05, 0, 0), 'head': (-0.05, 0, 0), 'ear_l': (-0.55, -0.6, 0.15), 'ear_r': (-0.55, 0.6, -0.15),
               'arm_l': (-0.5, 0, 0), 'arm_r': (-0.5, 0, 0), 'tail1': (-0.5, 0, 0), 'tail2': (0.08, 0, 0), 'tail3': (0.0, 0, 0),
               'leg_l:pos': (0, 0.3, 0), 'leg_r:pos': (0, 0.3, 0), 'leg_l': (0.25, 0, 0), 'leg_r': (0.25, 0, 0)},
    # 5 пірнає в нору: голова й тулуб униз, носом уперед
    'dive': {'body': (0.6, 0, 0), 'body:pos': (0, 0.4, 0), 'head': (0.35, 0, 0), 'ear_l': (-0.6, -0.5, 0.1), 'ear_r': (-0.6, 0.5, -0.1),
             'arm_l': (-0.9, 0, 0), 'arm_r': (-0.9, 0, 0), 'tail1': (0.4, 0, 0)},
}
POSE_KEYS = list(POSES)

FUR = (122, 98, 76)
FUR_D = (92, 72, 56)
FUR_L = (150, 124, 98)
BELLY = (206, 192, 172)
PINK = (222, 156, 150)
PINK_D = (186, 120, 116)
EYE = (14, 10, 12)
STRIPE = None
COLLAR = None

# Окраси (справжні види): (файл, хутро, темніше, світліше, черевце, смуга по хребту, жовта пляма на грудях)
VARIANTS = [
    ('mouse', (118, 108, 96), (88, 80, 72), (142, 132, 118), (176, 168, 156), None, None),  # хатня миша — сіро-бура
    ('mouse_dark', (84, 80, 78), (62, 58, 58), (106, 102, 98), (150, 146, 140), None, None),  # хатня — темно-сіра
    ('mouse_wood', (128, 98, 68), (98, 74, 52), (154, 122, 88), (214, 208, 196), None, None),  # лісова (Apodemus sylvaticus)
    ('mouse_striped', (150, 108, 72), (122, 86, 56), (172, 130, 92), (202, 196, 186), (38, 30, 26), None),  # польова (A. agrarius) — чорна смуга
    ('mouse_yellownecked', (136, 98, 64), (104, 74, 48), (160, 122, 84), (228, 224, 214), None, (206, 164, 84)),  # жовтогорла (A. flavicollis)
    ('mouse_harvest', (178, 112, 58), (146, 88, 44), (198, 136, 78), (232, 226, 214), None, None),  # мишка-крихітка (Micromys minutus) — руда
]


def use(v):
    global FUR, FUR_D, FUR_L, BELLY, STRIPE, COLLAR
    _, FUR, FUR_D, FUR_L, BELLY, STRIPE, COLLAR = VARIANTS[v]


def paint():
    pt = M.Painter(TW, TH, S, seed=21)
    mix, mul = pt.mix, pt.mul

    def fur(x, y, base=FUR):
        h = (x * 37 + y * 61) % 23
        if h < 3:
            return mul(base, 0.86)
        if h > 20:
            return mul(base, 1.12)
        return base

    def body(f, x, y, fw, fh):
        if f == 'bottom':
            return fur(x, y, BELLY)
        if f == 'top':
            # темніша смужка вздовж хребта (у польової — чітка чорна)
            if STRIPE and abs(x - (fw - 1) / 2) < 0.6:
                return fur(x, y, STRIPE)
            return fur(x, y, FUR_D if abs(x - (fw - 1) / 2) < 1.2 else FUR)
        if f in ('right', 'left'):
            t = y / max(1, fh - 1)
            return fur(x, y, mix(FUR, BELLY, (t - 0.55) * 2.4) if t > 0.55 else FUR)
        if f == 'front':
            if COLLAR and y >= fh // 2:
                return fur(x, y, COLLAR)
            return fur(x, y, mix(FUR, BELLY, y / max(1, fh - 1)))
        return fur(x, y, mul(FUR, 0.94))

    pt.box(0, 0, 3.5, 3.5, 5.5, body, 'body', 0.03)
    pt.box(0, 10, 4, 3, 2.5, body, 'rump', 0.03)

    def head(f, x, y, fw, fh):
        if f in ('right', 'left'):
            # око — окрема бусинка (eye); тут лише темніша шерстка довкола неї
            ex = 1.5 if f == 'right' else fw - 2.5
            if abs(x - ex) <= 1.6 and 0 <= y <= 2 and not (abs(x - ex) > 1 and y == 0):
                return fur(x, y, mix(FUR_D, FUR, 0.4))
            if y >= fh - 1:
                return fur(x, y, mix(FUR, BELLY, 0.5))
            return fur(x, y)
        if f == 'bottom':
            return fur(x, y, COLLAR or BELLY)
        if f == 'top':
            if STRIPE and abs(x - (fw - 1) / 2) < 0.6 and y >= fh // 2:
                return fur(x, y, STRIPE)
            return fur(x, y, FUR_D if abs(x - (fw - 1) / 2) < 1 else FUR)
        return fur(x, y, FUR_L if f == 'front' else FUR)

    pt.box(18, 0, 2.5, 2.5, 2.5, head, 'head', 0.03)

    def eye(f, x, y, fw, fh):
        # блискуча чорна бусинка з одним відблиском угорі
        if f in ('right', 'left') and y == 0 and x == (0 if f == 'right' else fw - 1):
            return (176, 176, 184)
        if f in ('right', 'left') and y == 1:
            return (34, 26, 30)
        return EYE

    pt.box(8, 24, 0.5, 1, 1, eye, 'eye', 0.0, lit=False)

    def snout(f, x, y, fw, fh):
        if f == 'bottom':
            return fur(x, y, BELLY)
        if f in ('right', 'left') and y == fh - 1:
            return mix(FUR_L, BELLY, 0.5)
        return fur(x, y, FUR_L)

    pt.box(18, 6, 1.5, 1.5, 1.5, snout, 'snout', 0.03)
    pt.box(25, 6, 1, 0.5, 0.5, lambda f, x, y, fw, fh: (60, 34, 36) if f == 'front' and y == 0 and x in (0, 1) and False else (PINK if f != 'bottom' else PINK_D), 'nose', 0.02)

    def whisk(f, x, y, fw, fh):
        # дві тоненькі волосини, що розходяться (середній ряд прозорий), до кінця світлішають і рвуться
        if f not in ('front', 'back') or y >= 1:
            return None
        xx = x if f == 'front' else fw - 1 - x
        if xx == fw - 1 and y == 0:
            return None
        return (150, 136, 122) if xx < 2 else (184, 174, 160)

    pt.box(20, 10, 3, 1.5, 0, whisk, 'whisk', 0.0, lit=False)

    def ear(f, x, y, fw, fh):
        # кругле вухо: кут прозорий, нутро рожеве з темною облямівкою
        cx, cy = (fw - 1) / 2, (fh - 1) / 2 + 0.6
        if f in ('front', 'back'):
            r = math.hypot((x - cx) / (fw / 2), (y - cy) / (fh / 2 + 0.4))
            if r > 1.02:
                return None
            if f == 'front':
                return PINK_D if r > 0.78 else mix(PINK, PINK_D, r * 0.6)
            return FUR_D if r > 0.8 else FUR
        if f == 'top':
            return None
        return FUR_D

    pt.box(14, 10, 2, 2, 0.5, ear, 'ear', 0.03)

    def arm(f, x, y, fw, fh):
        if y >= fh - 1:
            return PINK  # пальчики
        return fur(x, y, BELLY if f in ('front', 'bottom') else FUR)

    pt.box(26, 10, 1, 2, 1, arm, 'arm', 0.03)

    def thigh(f, x, y, fw, fh):
        if f == 'bottom':
            return fur(x, y, BELLY)
        return fur(x, y, mix(FUR, BELLY, max(0, y / max(1, fh - 1) - 0.6) * 2) if f in ('right', 'left', 'front') else FUR)

    pt.box(0, 16, 1.5, 2, 2, thigh, 'thigh', 0.03)
    pt.box(8, 16, 1, 0.5, 2, lambda f, x, y, fw, fh: PINK_D if f == 'bottom' else (mix(PINK, (240, 200, 190), 0.3) if f == 'front' else PINK), 'foot', 0.02)

    def tail(f, x, y, fw, fh, k=0):
        # гола рожево-сіра шкірка з кільцями лусочок; до кінчика світліша
        c = mix((150, 118, 110), (206, 160, 152), k)
        if y % 2 == 0 and f in ('right', 'left', 'top', 'bottom'):
            c = mul(c, 0.9)
        return c

    pt.box(15, 16, 1, 1, 2.5, lambda *a: tail(*a, k=0.1), 't1', 0.02)
    pt.box(23, 16, 1, 1, 2.5, lambda *a: tail(*a, k=0.45), 't2', 0.02)
    pt.box(0, 21, 0.5, 0.5, 2.5, lambda *a: tail(*a, k=0.8), 't3', 0.02)
    return pt


def java_poses():
    rows, pos_rows = [], []
    for k in POSE_KEYS:
        rot, pos = [], []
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
    gen = '\t// GEN-BEGIN (mouse_gen.py)\n' + java_poses() + '\n' + M.java_lookup(PARTS) + '\n\tpublic static LayerDefinition createBodyLayer() {\n' + M.java_layer(PARTS, TW, TH) + '\n\t}\n\t// GEN-END\n'
    if '// GEN-BEGIN' not in s:
        print('немає GEN-маркерів у MouseModel.java — Java не оновлено')
        return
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
    for v in range(len(VARIANTS)):
        use(v)
        pv = paint()
        pv.save(os.path.join(A, 'textures', 'entities', VARIANTS[v][0] + '.png'))
        if v == 0:
            pt = pv
    if len(sys.argv) > 2:
        # картка окрасів
        ims, names = [], []
        for v in range(len(VARIANTS)):
            use(v)
            tex = paint().img
            ims.append(M.render(PARTS, tex, pose={}, yaw=35, pitch=24, scale=34, size=(380, 300), origin=(0.5, 0.8)))
            names.append(VARIANTS[v][0])
        M.sheet(ims, 3, sys.argv[2], names)
    if os.path.exists(JAVA):
        write_java()
    if len(sys.argv) > 1:
        tex = pt.img
        shots = [({}, 35, 'стоїть'), ({}, -90, 'збоку'), ({}, 160, 'ззаду'), (pose_dict('rear'), 40, 'стовпчиком'),
                 (pose_dict('groom'), 30, 'вмивається'), (pose_dict('eat'), 60, 'їсть'), (pose_dict('sniff'), 40, 'нюхає'),
                 (pose_dict('freeze'), 30, 'завмерла'), (pose_dict('dive'), -60, 'пірнає')]
        ims = [M.render(PARTS, tex, pose=p, yaw=y, pitch=18, scale=30, size=(380, 300), origin=(0.5, 0.8)) for p, y, t in shots]
        M.sheet(ims, 3, sys.argv[1], [t for _, _, t in shots])
    print('mouse ok')
