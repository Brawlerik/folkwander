"""Лісовий страж (відновлено зі старого ента; живе дерево-ент тепер будується з блоків — ForestEnt/EntRenderer): стовбур-тулуб із сутулими плечима, голова з рельєфним
обличчям у корі (брови-нарости, ніс-сучок, мохова борода), крона з трьох листяних шапок, руки-гілки з пальцями-сучками
й пучком листя, ноги-корені з пальцями, що розходяться по землі. Чотири породи: дуб, береза, темний дуб, ялина.
Текстури 2× (128×80 одиниць → 256×160 px) + маска очей для світіння. Можна запускати повторно.
  python ent_gen.py [preview.png]"""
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
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'GuardianModel.java')
TW, TH, S = 128, 80, 2

PARTS = [
    Part('hips', None, (0, 10, 0), cubes=[Cube(0, 0, -5, -3, -4, 10, 5, 8)]),
    Part('trunk', 'hips', (0, -2, 0), cubes=[Cube(36, 0, -5.5, -20, -4.5, 11, 20, 9)]),
    Part('chest', 'trunk', (0, -19, 0), (0.14, 0, 0), cubes=[Cube(76, 0, -4.5, -8, -4, 9, 8, 8, grow=0.3)]),
    Part('head', 'chest', (0, -7.5, -0.5), (-0.1, 0, 0), cubes=[Cube(0, 13, -4.5, -9, -4.5, 9, 9, 8)]),
    Part('brow', 'head', (0, -7.7, -4.5), (0.12, 0, 0), cubes=[Cube(76, 16, -4.5, -1, -0.7, 9, 2, 1)]),
    Part('nose', 'head', (0, -4.2, -4.6), (-0.15, 0, 0), cubes=[Cube(96, 16, -1, -1, -1.3, 2, 3, 1.5)]),
    Part('beard', 'head', (0, -0.8, -4.3), (0.12, 0, 0), cubes=[Cube(110, 0, -3, 0, -0.5, 6, 5, 1)]),
    Part('crown', 'head', (0, -8.5, 2.5), cubes=[Cube(0, 48, -8, -10, -8, 16, 10, 16)]),
    Part('crown_l', 'crown', (-6.5, -5, 3), (0.1, 0, -0.18), cubes=[Cube(64, 48, -5, -7, -5, 10, 7, 10)]),
    Part('crown_r', 'crown', (6, -7, -2.5), (-0.1, 0, 0.2), cubes=[Cube(64, 65, -4, -6, -4, 8, 6, 8)]),
    Part('bough', 'head', (2.5, -8, 1), (0.25, 0, 0.55), cubes=[Cube(110, 29, -0.75, -7, -0.75, 1.5, 7, 1.5)]),
]
for s in (1, -1):
    n = 'l' if s > 0 else 'r'
    mir = s < 0
    PARTS += [
        Part('arm_' + n, 'chest', (5.6 * s, -6, 0), (0.05, 0, -0.3 * s), cubes=[Cube(0, 30, -1.5, -1, -1.5, 3, 13, 3, mirror=mir)]),
        Part('twig_' + n, 'arm_' + n, (1.2 * s, 4, 0), (0, 0, -0.65 * s), cubes=[Cube(26, 30, 0 if s > 0 else -5, -0.5, -0.5, 5, 1, 1, mirror=mir)]),
        Part('tuft_' + n, 'twig_' + n, (4.6 * s, 0, 0), cubes=[Cube(96, 48, -2, -2.5, -2, 4, 4, 4, mirror=mir)]),
        Part('forearm_' + n, 'arm_' + n, (0, 11.5, 0), (-0.35, 0, 0.05 * s), cubes=[Cube(12, 30, -1.25, 0, -1.25, 2.5, 11, 2.5, mirror=mir)]),
        Part('finger_' + n + '1', 'forearm_' + n, (0, 10.5, -0.6), (-0.5, 0, 0.25 * s), cubes=[Cube(22, 30, -0.5, 0, -0.5, 1, 5, 1, mirror=mir)]),
        Part('finger_' + n + '2', 'forearm_' + n, (0.5 * s, 10.5, 0.4), (0.15, 0, 0.55 * s), cubes=[Cube(22, 30, -0.5, 0, -0.5, 1, 5, 1, mirror=mir)]),
        Part('finger_' + n + '3', 'forearm_' + n, (-0.5 * s, 10.5, 0.2), (0.3, 0, -0.3 * s), cubes=[Cube(22, 30, -0.5, 0, -0.5, 1, 4, 1, mirror=mir)]),
        Part('leg_' + n, None, (3 * s, 10, 0.3), cubes=[Cube(38, 29, -2.25, -1, -2.25, 4.5, 8, 4.5, mirror=mir)]),
        Part('shin_' + n, 'leg_' + n, (0, 7, 0), cubes=[Cube(56, 29, -1.75, 0, -1.75, 3.5, 7, 3.5, mirror=mir)]),
        Part('toe_' + n + 'f', 'shin_' + n, (0.2 * s, 6.2, -1.2), (-0.28, 0.15 * s, 0), cubes=[Cube(70, 29, -1, -1, -5, 2, 2, 5, mirror=mir)]),
        Part('toe_' + n + 'o', 'shin_' + n, (1.4 * s, 6.2, 0), (0, 0, 0.28 * s), cubes=[Cube(84, 29, 0 if s > 0 else -5, -1, -1, 5, 2, 2, mirror=mir)]),
        Part('toe_' + n + 'b', 'shin_' + n, (0, 6.2, 1.3), (0.3, -0.2 * s, 0), cubes=[Cube(98, 29, -1, -1, 0, 2, 2, 4, mirror=mir)]),
    ]

# пози для перегляду (у грі — анімація в EntModel)
TREE = {'arm_l': ('+', -2.9, 0, -0.75), 'arm_r': ('+', -2.9, 0, 0.75), 'forearm_l': ('+', 0.5, 0, -0.2), 'forearm_r': ('+', 0.5, 0, 0.2),
        'leg_l': ('+', 0, 0, 0.12), 'leg_r': ('+', 0, 0, -0.12), 'head': ('+', 0.18, 0, 0), 'chest': ('+', -0.1, 0, 0)}
WALK = {'leg_l': ('+', -0.5, 0, 0), 'shin_l': ('+', 0.4, 0, 0), 'leg_r': ('+', 0.45, 0, 0), 'arm_l': ('+', 0.4, 0, 0), 'arm_r': ('+', -0.35, 0, 0),
        'trunk': ('+', 0, 0.08, 0.04)}
SLAM = {'arm_l': ('+', -2.3, 0, 0.1), 'arm_r': ('+', -2.3, 0, -0.1), 'forearm_l': ('+', -0.4, 0, 0), 'forearm_r': ('+', -0.4, 0, 0), 'chest': ('+', -0.25, 0, 0),
        'head': ('+', -0.2, 0, 0)}

# ------------------------------------------------------------------ текстури
WOODS = {
    'oak': dict(bark=(92, 70, 44), groove=(52, 38, 24), ridge=(122, 96, 62), inner=(176, 140, 88), moss=(86, 110, 48),
                leaf=(64, 104, 38), leaf_d=(40, 72, 26), leaf_l=(98, 140, 56), birch=False, needles=False),
    'birch': dict(bark=(214, 210, 198), groove=(40, 36, 32), ridge=(236, 234, 226), inner=(200, 176, 128), moss=(110, 128, 64),
                  leaf=(108, 146, 62), leaf_d=(78, 112, 44), leaf_l=(148, 182, 88), birch=True, needles=False),
    'dark_oak': dict(bark=(58, 42, 26), groove=(30, 22, 14), ridge=(84, 62, 38), inner=(120, 90, 54), moss=(70, 96, 40),
                     leaf=(44, 78, 30), leaf_d=(28, 52, 20), leaf_l=(70, 108, 44), birch=False, needles=False),
    'spruce': dict(bark=(70, 48, 30), groove=(40, 26, 16), ridge=(100, 70, 44), inner=(150, 110, 66), moss=(80, 104, 50),
                   leaf=(40, 72, 50), leaf_d=(26, 50, 36), leaf_l=(64, 100, 70), birch=False, needles=True),
}
GLOW = (190, 236, 120)


def paint(wood, seed, eyes=False):
    C = WOODS[wood]
    pt = M.Painter(TW, TH, S, seed=seed)
    mix, mul = pt.mix, pt.mul
    rnd = pt.rnd
    cache = {}

    def grain(key, x, y, fw):
        """Кора: поздовжні борозни, що звиваються (у берези — поперечні сочевички)."""
        k = (key, x, y)
        if k in cache:
            return cache[k]
        if C['birch']:
            c = C['bark']
            band = (y * 7 + (x // 5) * 3) % 11
            if band == 0 and (x + y) % 6 < 4:
                c = C['groove']
            elif band == 1 and (x + y) % 6 < 2:
                c = mix(C['groove'], C['bark'], .5)
            elif rnd.random() < .05:
                c = mix(c, (180, 176, 168), .6)
        else:
            wob = math.sin(y * .45 + x * .3 + hash(key) % 7) * 1.2
            col = (x + wob) % 5
            c = C['groove'] if col < 1.1 else C['ridge'] if col > 3.6 else C['bark']
            if C['needles'] and (y + x // 3) % 4 == 0 and col > 1.1:
                c = mix(c, C['groove'], .45)  # лускатість ялини
            if rnd.random() < .06:
                c = mix(c, C['groove'], .4)
        cache[k] = c
        return c

    def bark(key, moss_low=0.0, moss_top=0.0):
        def fn(f, x, y, fw, fh):
            if f in ('top', 'bottom'):
                # зріз: світліша деревина з кільцями
                cx, cy = (fw - 1) / 2, (fh - 1) / 2
                r = math.hypot(x - cx, y - cy)
                c = mix(C['inner'], C['ridge'], .3) if int(r) % 3 else mix(C['inner'], C['groove'], .35)
                if f == 'top' and moss_top and rnd.random() < moss_top:
                    c = mix(C['moss'], (60, 80, 30), rnd.random() * .4)
                return c
            c = grain(key + f, x, y, fw)
            t = y / max(1, fh - 1)
            if moss_low and t > 1 - moss_low and rnd.random() < (t - (1 - moss_low)) / moss_low * .8:
                c = mix(C['moss'], c, .25)
            if moss_top and t < moss_top * .6 and rnd.random() < .5:
                c = mix(C['moss'], c, .3)
            return c
        return fn

    pt.box(0, 0, 10, 5, 8, bark('pelvis', moss_low=.4), 'pelvis', 0.03)

    def trunk(f, x, y, fw, fh):
        c = bark('trunk')(f, x, y, fw, fh)
        if f in ('front', 'top', 'bottom'):
            pass
        if f == 'front':
            # без дупел: лише наплив-сучок і мохова латка на грудях
            if (x - 14) ** 2 + (y - 18) ** 2 * 1.4 <= 5:
                return mix(C['ridge'], C['groove'], .25 if (x + y) % 3 else .55)
            if 4 <= x <= 9 and 26 <= y <= 33 and (x * 5 + y * 3) % 7 < 4:
                return mix(C['moss'], c, .35)
        if f == 'left' and 4 < y < 30 and (x * 3 + y) % 17 == 0:
            return C['moss']
        return c

    pt.box(36, 0, 11, 20, 9, trunk, 'trunk', 0.03)
    pt.box(76, 0, 9, 8, 8, bark('chest', moss_top=.5), 'chest', 0.03)

    def head(f, x, y, fw, fh):
        c = bark('head', moss_top=.35)(f, x, y, fw, fh)
        if f != 'front':
            return c if not eyes else None
        # обличчя (18×18 px): глибокі очниці з вогником, щілина рота, зморшки кори
        for e in (3, fw - 5):
            dx, dy = x - e, y - 6
            if -1 <= dx <= 2 and -1 <= dy <= 2:
                if 0 <= dx <= 1 and 0 <= dy <= 1:
                    if eyes:
                        return GLOW if dy == 0 else mul(GLOW, .75)
                    return (12, 9, 6) if dy == 1 else (34, 24, 14)
                if eyes:
                    return None
                return mix(C['groove'], (10, 8, 6), .65 if dy < 2 else .4)
        if eyes:
            return None
        # рот: кривий розлам кори, з темною глибиною
        mx = x - (fw - 1) / 2
        my = 13 + (1 if abs(mx) > 2.5 else 0) - (1 if abs(mx) < 1 else 0)
        if abs(mx) <= 5 and y == my:
            return (16, 10, 6)
        if abs(mx) <= 4 and y == my + 1 and x % 2 == 0:
            return C['groove']
        # зморшки на щоках і на лобі
        if (x in (1, fw - 2) and 8 <= y <= 13) or (y == 2 and 4 <= x <= fw - 5 and x % 3 == 0):
            return mix(C['groove'], c, .3)
        return c

    pt.box(0, 13, 9, 9, 8, head, 'head', 0.02)
    if not eyes:
        pt.box(76, 16, 9, 2, 1, bark('brow', moss_top=.8), 'brow', 0.03)
        pt.box(96, 16, 2, 3, 1.5, lambda f, x, y, fw, fh: mix(C['ridge'], C['inner'], .3) if f in ('front', 'bottom') else grain('nose', x, y, fw),
               'nose', 0.03)

        def beard(f, x, y, fw, fh):
            # моховий «борідник» із довшими пасмами посередині
            if f == 'back':
                return None
            longest = fh - abs(x - (fw - 1) / 2) * 1.2
            if y > longest:
                return None
            c = mix(C['moss'], (52, 70, 28), (y / fh) * .6)
            if (x + y * 3) % 5 == 0:
                c = mix(c, (140, 160, 90), .3)
            return c

        pt.box(110, 0, 6, 5, 1, beard, 'beard', 0.05)
        pt.box(0, 30, 3, 13, 3, bark('arm'), 'arm', 0.03)
        pt.box(12, 30, 2.5, 11, 2.5, bark('forearm'), 'forearm', 0.03)
        pt.box(22, 30, 1, 5, 1, lambda f, x, y, fw, fh: mix(C['ridge'], C['inner'], .4) if y >= fh - 2 else grain('finger', x, y, fw), 'finger', 0.03)
        pt.box(26, 30, 5, 1, 1, bark('twig'), 'twig', 0.03)
        pt.box(38, 29, 4.5, 8, 4.5, bark('thigh'), 'thigh', 0.03)
        pt.box(56, 29, 3.5, 7, 3.5, bark('shin', moss_low=.5), 'shin', 0.03)
        for (u, v, w, h, d) in ((70, 29, 2, 2, 5), (84, 29, 5, 2, 2), (98, 29, 2, 2, 4)):
            pt.box(u, v, w, h, d, bark('toe%d' % u, moss_top=.3), 'toe%d' % u, 0.03)
        pt.box(110, 29, 1.5, 7, 1.5, bark('bough'), 'bough', 0.03)

        def leaves(key, density=.82):
            def fn(f, x, y, fw, fh):
                # листя з просвітами: кластери темнішого й світлішого листу, на гранях — дірки (cutout)
                k = (key, f, x // 2, y // 2)
                if k not in cache:
                    cache[k] = rnd.random()
                r = cache[k]
                edge = x in (0, fw - 1) or y in (0, fh - 1)
                if r > density + (0.08 if edge else 0) - (0.12 if f == 'bottom' else 0):
                    return None
                c = C['leaf']
                if f == 'top':
                    c = mix(c, C['leaf_l'], .45)
                elif f == 'bottom':
                    c = mix(c, C['leaf_d'], .6)
                if C['needles']:
                    if (x + y * 2) % 4 == 0:
                        c = mix(c, C['leaf_d'], .5)
                else:
                    if r < .18:
                        c = mix(c, C['leaf_l'], .55)
                    elif r > .66:
                        c = mix(c, C['leaf_d'], .5)
                return c
            return fn

        pt.box(0, 48, 16, 10, 16, leaves('crown'), 'crown', 0.05)
        pt.box(64, 48, 10, 7, 10, leaves('cl'), 'crown_l', 0.05)
        pt.box(64, 65, 8, 6, 8, leaves('cr'), 'crown_r', 0.05)
        pt.box(96, 48, 4, 4, 4, leaves('tuft', .9), 'tuft', 0.05)
    return pt


def gen_java():
    out = ['\t// GEN-BEGIN (ent_gen.py)', '\tpublic static LayerDefinition layer() {', M.java_layer(PARTS, TW, TH), '\t}', '\t// GEN-END']
    s = open(JAVA, encoding='utf-8').read()
    s2 = re.sub(r'\t// GEN-BEGIN.*?// GEN-END', lambda m: '\n'.join(out), s, flags=re.S)
    open(JAVA, 'w', encoding='utf-8').write(s2)


def preview(path, texs):
    M.TW[0] = TW
    cells, labels = [], []
    kw = dict(pitch=10, scale=5.2, size=(330, 360), origin=(0.5, 0.95))
    for wood in ('oak', 'birch', 'dark_oak', 'spruce'):
        cells.append(M.render(PARTS, texs[wood], {}, yaw=-35, **kw))
        labels.append(wood)
    cells.append(M.render(PARTS, texs['oak'], TREE, yaw=-25, **kw))
    labels.append('tree pose')
    cells.append(M.render(PARTS, texs['spruce'], WALK, yaw=-70, **kw))
    labels.append('walk')
    cells.append(M.render(PARTS, texs['dark_oak'], SLAM, yaw=-40, **kw))
    labels.append('slam')
    cells.append(M.render(PARTS, texs['birch'], {}, yaw=0, **kw))
    labels.append('front')
    M.sheet(cells, 4, path, labels)


if __name__ == '__main__':
    texs = {}
    for i, wood in enumerate(WOODS):
        pt = paint(wood, 90 + i)
        pt.save(os.path.join(A, 'textures', 'entities', 'forest_guardian_%s.png' % wood))
        texs[wood] = pt.img
    paint('oak', 90, eyes=True).save(os.path.join(A, 'textures', 'entities', 'forest_guardian_eyes.png'))
    if os.path.exists(JAVA) and 'GEN-BEGIN' in open(JAVA, encoding='utf-8').read():
        gen_java()
    if len(sys.argv) > 1:
        preview(sys.argv[1], texs)
