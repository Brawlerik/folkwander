"""Олень лісу (Claude, переробка GPT-шного): струнке тіло з глибокими грудьми й вищим задом, довга шия, велика голова з
вухами-лопухами, тонкі ноги з колінами (нижня частина згинається), гіллясті роги. Білий олень — худоба лісовика,
лісовий — рудо-бурий з білим «дзеркалом». Текстури 2× (128×64 одиниць → 256×128 px). Можна запускати повторно.
  python deer_gen.py [preview.png]"""
import math
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import mobkit as M
from mobkit import Part, Cube

ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'WhiteDeerModel.java')
TW, TH, S = 128, 64, 2

PARTS = [
    Part('body', None, (0, 8, 0), (-0.04, 0, 0), cubes=[Cube(0, 0, -3.5, -4, -8, 7, 8, 16)]),
    Part('chest', 'body', (0, 0, -7), cubes=[Cube(46, 0, -3.5, -3.6, -2.6, 7, 8, 3, grow=0.15)]),
    Part('rump', 'body', (0, -1, 6), cubes=[Cube(66, 0, -3.5, -3.6, -1, 7, 7, 4, grow=0.2)]),
    Part('neck', 'body', (0, -1.5, -8.5), (0.5, 0, 0), cubes=[Cube(88, 0, -2, -9, -2.6, 4, 10, 5)]),
    Part('ruff', 'neck', (0, -3, -2.4), cubes=[Cube(102, 15, -1.5, -2, -1, 3, 6, 2)]),
    Part('head', 'neck', (0, -8.6, -0.4), (-0.38, 0, 0), cubes=[Cube(106, 0, -2.5, -3.2, -3.2, 5, 5, 5),
                                                                Cube(46, 11, -1.5, -1.6, -7, 3, 3, 4, grow=0.05),
                                                                Cube(60, 11, -1, -1.1, -7.6, 2, 2, 1)]),
    Part('ear_r', 'head', (-2.1, -2.6, -0.4), (0, 0.25, 0.55), cubes=[Cube(66, 12, -4, -1, -0.5, 4, 2, 1)]),
    Part('ear_l', 'head', (2.1, -2.6, -0.4), (0, -0.25, -0.55), cubes=[Cube(66, 12, 0, -1, -0.5, 4, 2, 1, mirror=True)]),
    Part('tail', 'body', (0, -3.4, 8), (0.55, 0, 0), cubes=[Cube(76, 12, -1, 0, -0.3, 2, 3, 1)]),
]
# роги: стовбур-«бимс» назад і вбік, надочний відросток уперед, два відростки вгорі і розвилка на кінці
for s in (1, -1):
    n = 'l' if s > 0 else 'r'
    mir = s < 0
    PARTS += [
        Part('antler_' + n, 'head', (1.3 * s, -3, -0.6), (-0.28, 0, 0.42 * s), cubes=[Cube(90, 15, -0.5, -7, -0.5, 1, 7, 1, mirror=mir)]),
        Part('brow_' + n, 'antler_' + n, (0, -1.5, 0), (-1.25, 0, -0.1 * s), cubes=[Cube(94, 15, -0.5, -3, -0.5, 1, 3, 1, mirror=mir, grow=-0.05)]),
        Part('tine_' + n, 'antler_' + n, (0, -4.2, 0), (-0.9, 0, -0.25 * s), cubes=[Cube(98, 15, -0.5, -3, -0.5, 1, 3, 1, mirror=mir, grow=-0.05)]),
        Part('beam_' + n, 'antler_' + n, (0, -6.6, 0), (0.55, 0, 0.32 * s), cubes=[Cube(90, 24, -0.5, -5, -0.5, 1, 5, 1, mirror=mir, grow=-0.05)]),
        Part('fork_' + n, 'beam_' + n, (0, -3.6, 0), (-0.85, 0, -0.35 * s), cubes=[Cube(94, 24, -0.5, -3, -0.5, 1, 3, 1, mirror=mir, grow=-0.1)]),
        Part('crown_' + n, 'beam_' + n, (0, -4.6, 0), (0.2, 0, 0.5 * s), cubes=[Cube(98, 24, -0.5, -2.5, -0.5, 1, 3, 1, mirror=mir, grow=-0.15)]),
    ]
# ноги: передні — плече і тонка цівка з копитом; задні — стегно й довга цівка, скакальний суглоб відведений назад
for n, x in (('fl', 1.9), ('fr', -1.9)):
    PARTS += [Part('leg_' + n, None, (x, 11, -6), cubes=[Cube(0, 24, -1.25, -1, -1.25, 2.5, 7, 2.5, mirror=x < 0)]),
              Part('shin_' + n, 'leg_' + n, (0, 6, 0), cubes=[Cube(10, 24, -0.75, 0, -0.75, 1.5, 6, 1.5, mirror=x < 0),
                                                              Cube(16, 24, -1, 6, -1.1, 2, 1, 2, mirror=x < 0)])]
for n, x in (('bl', 2.1), ('br', -2.1)):
    PARTS += [Part('leg_' + n, None, (x, 9.5, 6), cubes=[Cube(24, 24, -1.5, -1, -2, 3, 7, 4, mirror=x < 0)]),
              Part('shin_' + n, 'leg_' + n, (0, 5.6, 0.8), (0.32, 0, 0), cubes=[Cube(38, 24, -0.75, 0, -0.75, 1.5, 4, 1.5, mirror=x < 0)]),
              Part('cannon_' + n, 'shin_' + n, (0, 3.8, 0), (-0.32, 0, 0), cubes=[Cube(44, 24, -0.75, 0, -0.75, 1.5, 5.4, 1.5, mirror=x < 0),
                                                                                 Cube(16, 24, -1, 5.2, -1.1, 2, 1, 2, mirror=x < 0)])]

POSES = {
    'graze': {'neck': ('+', 1.2, 0, 0), 'head': ('+', 0.45, 0, 0), 'body': ('+', 0.06, 0, 0), 'ear_l': ('+', 0, 0, 0.3), 'ear_r': ('+', 0, 0, -0.3)},
    'alert': {'neck': ('+', -0.3, 0, 0), 'head': ('+', 0.1, 0, 0), 'ear_l': ('+', 0, -0.7, 0.35), 'ear_r': ('+', 0, 0.7, -0.35), 'tail': ('+', -0.9, 0, 0)},
}

# ------------------------------------------------------------------ текстури
COATS = {
    'white': dict(base=(236, 234, 226), dark=(206, 204, 196), belly=(246, 245, 240), dorsal=(222, 218, 208), muzzle=(196, 192, 186),
                  nose=(52, 46, 48), patch=(250, 250, 248), leg=(220, 218, 210), hoof=(70, 66, 64), ear_in=(226, 190, 186),
                  antler=(232, 224, 204), antler_d=(184, 172, 150), eye=(26, 22, 30), spots=False),
    'wild': dict(base=(150, 92, 54), dark=(112, 68, 40), belly=(214, 196, 168), dorsal=(98, 60, 36), muzzle=(176, 146, 112),
                 nose=(34, 28, 26), patch=(238, 230, 214), leg=(128, 82, 50), hoof=(40, 34, 30), ear_in=(196, 160, 132),
                 antler=(204, 186, 150), antler_d=(120, 96, 70), eye=(16, 12, 12), spots=True),
}


def paint(coat, seed):
    C = COATS[coat]
    pt = M.Painter(TW, TH, S, seed=seed)
    mix, mul = pt.mix, pt.mul
    noise = {}

    def hair(c, key, x, y, a=0.05):
        k = (key, x, (y + 2 * (x % 3)) // 3)
        if k not in noise:
            noise[k] = 1 + pt.rnd.uniform(-a, a)
        return mul(c, noise[k])

    def side_shade(c, f, x, y, fw, fh, belly_from=0.62):
        if f in ('left', 'right'):
            t = y / fh
            c = mix(c, C['belly'], max(0, t - belly_from) * 2.6)
            c = mix(c, C['dorsal'], max(0, 0.22 - t) * 2.2)
        elif f == 'top':
            mid = (fw - 1) / 2
            c = mix(c, C['dorsal'], max(0, 1 - abs(x - mid) / (fw * .22)) * .8)
        elif f == 'bottom':
            c = C['belly']
        return c

    def body(f, x, y, fw, fh):
        c = side_shade(C['base'], f, x, y, fw, fh)
        if C['spots'] and f in ('left', 'right') and 0.25 < y / fh < 0.6:
            # ледь помітні світлі цятки вздовж хребта, як у плямистого оленя
            if (x * 7 + y * 13) % 23 == 0:
                c = mix(c, C['patch'], 0.55)
        if f == 'back':
            c = mix(c, C['patch'], 0.8)
        return hair(c, 'b' + f, x, y)

    pt.box(0, 0, 7, 8, 16, body, 'body', 0.02)
    pt.box(46, 0, 7, 8, 3, lambda f, x, y, fw, fh: hair(mix(side_shade(C['base'], f, x, y, fw, fh, .55), C['dark'], .12 if f == 'front' else 0), 'c' + f, x, y),
           'chest', 0.02)

    def rump(f, x, y, fw, fh):
        c = side_shade(C['base'], f, x, y, fw, fh)
        if f == 'back':
            # біле «дзеркало» з темною облямівкою
            mid = (fw - 1) / 2
            d = abs(x - mid) / (fw / 2)
            c = C['patch'] if d < .78 and y > fh * .15 else mix(C['dark'], C['base'], .3)
        return hair(c, 'r' + f, x, y)

    pt.box(66, 0, 7, 7, 4, rump, 'rump', 0.02)

    def neck(f, x, y, fw, fh):
        c = C['base']
        if f == 'top':
            c = mix(c, C['dorsal'], .5)
        if f == 'front':
            # світла пляма на горлі
            c = mix(c, C['patch'], .7 if 0.15 < y / fh < 0.55 else .25)
        if f in ('left', 'right'):
            c = mix(c, C['dark'], .12)
        return hair(c, 'n' + f, x, y)

    pt.box(88, 0, 4, 10, 5, neck, 'neck', 0.02)
    pt.box(102, 15, 3, 6, 2, lambda f, x, y, fw, fh: hair(mix(C['base'], C['patch'], .45 + (y % 2) * .1), 'ruff', x, y, .08), 'ruff', 0.03)

    def skull(f, x, y, fw, fh):
        c = mix(C['base'], C['dark'], .1)
        if f == 'top':
            c = mix(c, C['dorsal'], .35)
        if f in ('left', 'right'):
            # око ближче до морди: велике темне з відблиском, світле кільце довкола; під ним слізна ямка
            ex = fw - 4 if f == 'right' else 2
            dx, dy = x - ex, y - 3
            if 0 <= dx <= 1 and 0 <= dy <= 1:
                if dy == 0 and dx == (1 if f == 'right' else 0):
                    return (238, 236, 230)
                return C['eye']
            if -1 <= dx <= 2 and -1 <= dy <= 2:
                return mix(c, C['patch'], .55)
            if (dx == (2 if f == 'right' else -1)) and dy == 3:
                return mix(c, C['dark'], .6)
        if f == 'front':
            c = mix(c, C['dark'], .15)
        return hair(c, 'sk' + f, x, y, .04)

    pt.box(106, 0, 5, 5, 5, skull, 'skull', 0.02)

    def snout(f, x, y, fw, fh):
        c = mix(C['base'], C['muzzle'], .25 + .6 * (x / fw if f == 'left' else 1 - x / fw if f == 'right' else .5))
        if f == 'top':
            c = mix(C['base'], C['muzzle'], y / fh)
        if f == 'bottom':
            c = C['patch']
        return hair(c, 'sn' + f, x, y, .03)

    pt.box(46, 11, 3, 3, 4, snout, 'snout', 0.02)

    def nose(f, x, y, fw, fh):
        c = C['nose']
        if f == 'front':
            if y >= fh - 1:
                return C['patch']  # світла губа
            if y >= 2:
                return mix(C['muzzle'], C['nose'], .35)
            if y == 1 and x in (0, fw - 1):
                return mul(c, .5)  # ніздрі
        if f in ('left', 'right') and y >= 2:
            return mix(C['muzzle'], C['nose'], .25)
        return c

    pt.box(60, 11, 2, 2, 1, nose, 'nose', 0.02)

    def ear(f, x, y, fw, fh):
        c = mix(C['base'], C['dark'], .1)
        if f == 'front':
            # вухо всередині світле з рожевим і густою білою опушкою по краю
            edge = y in (0, fh - 1) or x in (0, fw - 1)
            c = C['patch'] if edge else C['ear_in']
        if f in ('left', 'right', 'top') and x in (0,):
            c = mix(c, C['dark'], .4)
        return hair(c, 'e' + f, x, y, .04)

    pt.box(66, 12, 4, 2, 1, ear, 'ear', 0.02)

    def tail(f, x, y, fw, fh):
        if f in ('back', 'bottom'):
            return C['patch']
        return hair(C['dorsal'] if f in ('top', 'front') else C['base'], 't' + f, x, y)

    pt.box(76, 12, 2, 3, 1, tail, 'tail', 0.02)

    def antler(stage):
        def fn(f, x, y, fw, fh):
            t = y / max(1, fh - 1)
            if stage == 0:
                c = mix(C['antler'], C['antler_d'], t ** 1.5)  # до основи темніший, з «перлинами»
                if t > .75 and (x + y) % 2 == 0:
                    c = mul(c, .85)
            else:
                c = mix(mul(C['antler'], 1.04), C['antler'], t)
                if y == 0:
                    c = mix(c, (250, 248, 240), .5)
            return c
        return fn

    for (u, v, w, h, d), st in (((90, 15, 1, 7, 1), 0), ((94, 15, 1, 3, 1), 1), ((98, 15, 1, 3, 1), 1), ((90, 24, 1, 5, 1), 1),
                                ((94, 24, 1, 3, 1), 1), ((98, 24, 1, 3, 1), 1)):
        pt.box(u, v, w, h, d, antler(st), 'a%d%d' % (u, v), 0.01)

    def leg(dark_low):
        def fn(f, x, y, fw, fh):
            t = y / fh
            c = mix(C['base'], C['leg'], min(1, t * 1.2))
            if f in ('back', 'left' if True else 'x') and C['spots'] is False:
                pass
            if f == 'front' and dark_low:
                c = mix(c, C['dark'], .25 * t)
            if f == 'back' and not dark_low:
                c = mix(c, C['patch'], .3 * (1 - t))
            return hair(c, 'l' + f + str(dark_low), x, y)
        return fn

    pt.box(0, 24, 2.5, 7, 2.5, leg(False), 'upper', 0.02)
    pt.box(10, 24, 1.5, 6, 1.5, leg(True), 'shin', 0.02)
    pt.box(24, 24, 3, 7, 4, lambda f, x, y, fw, fh: hair(side_shade(C['base'], f, x, y, fw, fh, .7) if f != 'back'
                                                          else mix(C['patch'], C['base'], y / fh), 'th' + f, x, y), 'thigh', 0.02)
    pt.box(38, 24, 1.5, 4, 1.5, leg(True), 'hshin', 0.02)
    pt.box(44, 24, 1.5, 5.4, 1.5, leg(True), 'cannon', 0.02)

    def hoof(f, x, y, fw, fh):
        c = C['hoof']
        if f == 'front' and x == fw // 2:
            return mul(c, .6)  # розщеп копита
        return mul(c, 1.15) if f == 'top' else c

    pt.box(16, 24, 2, 1, 2, hoof, 'hoof', 0.02)
    return pt


def gen_java():
    out = ['\t// GEN-BEGIN (deer_gen.py)', '\tpublic static LayerDefinition layer() {', M.java_layer(PARTS, TW, TH), '\t}', '\t// GEN-END']
    s = open(JAVA, encoding='utf-8').read()
    s2 = re.sub(r'\t// GEN-BEGIN.*?// GEN-END', lambda m: '\n'.join(out), s, flags=re.S)
    open(JAVA, 'w', encoding='utf-8').write(s2)


def preview(path, texs):
    M.TW[0] = TW
    cells, labels = [], []
    for coat in ('white', 'wild'):
        for yaw in (-55, 40, 90):
            cells.append(M.render(PARTS, texs[coat], {}, yaw=yaw, pitch=12, scale=7, size=(340, 330), origin=(0.5, 0.9)))
            labels.append(coat)
    for n in POSES:
        cells.append(M.render(PARTS, texs['white'], POSES[n], yaw=-60, pitch=12, scale=7, size=(340, 330), origin=(0.5, 0.9)))
        labels.append(n)
    cells.append(M.render(PARTS, texs['wild'], {}, yaw=0, pitch=18, scale=7, size=(340, 330), origin=(0.5, 0.9),
                          hidden=tuple(p.name for p in PARTS if p.name.split('_')[0] in ('antler', 'brow', 'tine', 'beam', 'fork', 'crown'))))
    labels.append('doe front')
    M.sheet(cells, 3, path, labels)


if __name__ == '__main__':
    texs = {}
    for i, coat in enumerate(('white', 'wild')):
        pt = paint(coat, 70 + i)
        pt.save(os.path.join(A, 'textures', 'entities', 'white_deer.png' if coat == 'white' else 'woodland_deer.png'))
        texs[coat] = pt.img
    if os.path.exists(JAVA) and 'GEN-BEGIN' in open(JAVA, encoding='utf-8').read():
        gen_java()
    if len(sys.argv) > 1:
        preview(sys.argv[1], texs)
