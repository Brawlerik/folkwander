"""Тур (беклог И 45–51): дикий бик, більший за вола. Бик темний (майже чорний) зі світлою смугою вздовж хребта, корова
руда, теля світле, світла морда, великі роги — убік, уперед і кінчиками вгору.
Ті самі назви частин, що й у вола (OxModel лягає/пасеться так само), плюс поза «бодатися».
Пише текстури tur_bull/tur_cow/tur_calf (2×), GEN-секцію TurModel.java, лут, модель яйця. Можна запускати повторно.
  python tur_gen.py [preview.png]"""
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
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'TurModel.java')
TW, TH, S = 128, 64, 2

PARTS = [
    Part('torso', None, (0, 8, 0), cubes=[Cube(0, 0, -5.5, -5.5, -10, 11, 11, 20), Cube(62, 0, -4.5, -9.5, -10, 9, 4, 8)]),
    Part('neck', 'torso', (0, -2, -9), cubes=[Cube(96, 0, -3.5, -4.5, -5, 7, 9, 5)]),
    Part('head', 'neck', (0, -2, -4.5), (0.45, 0, 0), cubes=[Cube(0, 32, -3.5, -3, -8, 7, 8, 8), Cube(30, 32, -2.5, 1.5, -11, 5, 4, 3)]),
    Part('ear_r', 'head', (-3.5, -1.5, -3), cubes=[Cube(46, 32, -3, -1, -0.5, 3, 2, 1)]),
    Part('ear_l', 'head', (3.5, -1.5, -3), cubes=[Cube(46, 32, 0, -1, -0.5, 3, 2, 1, mirror=True)]),
]
# роги тура: від голови вбік і трохи вгору, далі вперед-угору, кінчики — вгору й досередини
HORN_ROT = (lambda s: (0, 0.2 * s, -0.45 * s), lambda s: (-1.0, 0.25 * s, 0), lambda s: (0.3, 0, -0.5 * s))
for s in (1, -1):
    n = 'l' if s > 0 else 'r'
    PARTS += [Part('horn_' + n, 'head', (3.0 * s, -2.4, -5), HORN_ROT[0](s), cubes=[Cube(54, 32, 0 if s > 0 else -5, -1, -1, 5, 2, 2, mirror=s < 0)]),
              Part('horn_mid_' + n, 'horn_' + n, (4.6 * s, 0, 0), HORN_ROT[1](s), cubes=[Cube(68, 32, -1, -1, -6, 2, 2, 6, mirror=s < 0, grow=-0.08)]),
              Part('horn_tip_' + n, 'horn_mid_' + n, (0, 0, -5.6), HORN_ROT[2](s), cubes=[Cube(84, 32, -1, -3, -1, 2, 3, 2, mirror=s < 0, grow=-0.2)])]
PARTS += [
    Part('tail', 'torso', (0, -4.5, 10), (0.15, 0, 0), cubes=[Cube(54, 40, -0.5, 0, -0.5, 1, 10, 1)]),
    Part('tassel', 'tail', (0, 9, 0), cubes=[Cube(58, 40, -1, 0, -1, 2, 3, 2)]),
    Part('yoke', 'torso', (0, 0, 0), cubes=[]),
]
for nm, x, z in (('leg_fl', 3.2, -7), ('leg_fr', -3.2, -7), ('leg_bl', 3.2, 7.5), ('leg_br', -3.2, 7.5)):
    PARTS.append(Part(nm, None, (x, 13, z), cubes=[Cube(100, 32, -2, 0, -2, 4, 11, 4, mirror=x < 0)]))
LIE_DROP = 8.8

POSES = {
    'graze': {'neck': ('+', 0.95, 0, 0), 'head': ('+', 0.45, 0, 0), 'neck:pos': (0, 3.6, -0.5), 'torso': ('+', 0.05, 0, 0), 'torso:pos': (0, 0.5, 0)},
    'drink': {'neck': ('+', 1.05, 0, 0), 'head': ('+', 0.55, 0, 0), 'neck:pos': (0, 4.2, -0.8), 'torso': ('+', 0.08, 0, 0), 'torso:pos': (0, 0.8, 0),
              'leg_fl': ('+', -0.18, 0, -0.08), 'leg_fr': ('+', -0.18, 0, 0.08)},
    'threat': {'neck': ('+', 0.5, 0, 0), 'head': ('+', 0.35, 0, 0), 'torso': ('+', 0.06, 0, 0), 'torso:pos': (0, 0.6, -0.3),
               'leg_fl': ('+', -0.3, 0, 0), 'leg_bl': ('+', 0.2, 0, 0), 'leg_br': ('+', 0.2, 0, 0), 'tail': ('+', -0.35, 0, 0)},
    'rub': {'torso': ('+', 0, 0.1, 0.12), 'torso:pos': (0.9, 0.3, 0), 'neck': ('+', 0.1, 0.25, 0), 'leg_fl': ('+', 0, 0, -0.12), 'leg_bl': ('+', 0, 0, -0.12)},
    'alert': {'neck': ('+', -0.35, 0, 0), 'head': ('+', -0.15, 0, 0), 'ear_l': ('+', 0, -0.5, -0.2), 'ear_r': ('+', 0, 0.5, 0.2), 'tail': ('+', -0.2, 0, 0)},
    # бодатися: голова до землі рогами вперед, зад упирається, передні ноги розставлені
    'clash': {'neck': ('+', 0.75, 0, 0), 'head': ('+', 0.75, 0, 0), 'neck:pos': (0, 2.2, -0.8), 'torso': ('+', 0.12, 0, 0), 'torso:pos': (0, 1.2, -0.6),
              'leg_fl': ('+', -0.45, 0, -0.1), 'leg_fr': ('+', -0.45, 0, 0.1), 'leg_bl': ('+', 0.45, 0, 0), 'leg_br': ('+', 0.45, 0, 0), 'tail': ('+', -0.5, 0, 0)},
}
NAMES = list(POSES)

# ------------------------------------------------------------------ текстури

COATS = {
    'bull': dict(base=(42, 33, 28), dark=(26, 21, 18), belly=(30, 24, 21), stripe=(196, 176, 140), head=(48, 36, 30), curl=(96, 72, 50),
                 muzzle=(200, 190, 172), leg=(30, 24, 21), stripe_w=0.3),
    'cow': dict(base=(150, 78, 40), dark=(104, 52, 28), belly=(128, 70, 40), stripe=(184, 122, 76), head=(126, 62, 32), curl=(160, 96, 56),
                muzzle=(206, 192, 170), leg=(92, 50, 30), stripe_w=0.14),
    # темно-бурий бик (не всі були чисто чорні) і темна корова (як чорна корова на печерних малюнках)
    'bull_brown': dict(base=(66, 44, 30), dark=(40, 28, 20), belly=(48, 34, 24), stripe=(200, 170, 124), head=(70, 48, 32), curl=(128, 92, 58),
                       muzzle=(204, 192, 172), leg=(40, 28, 20), stripe_w=0.28),
    'cow_dark': dict(base=(96, 52, 30), dark=(64, 34, 20), belly=(84, 48, 30), stripe=(170, 112, 70), head=(82, 44, 26), curl=(140, 86, 52),
                     muzzle=(204, 190, 168), leg=(56, 32, 20), stripe_w=0.16),
    'calf': dict(base=(182, 120, 70), dark=(150, 96, 56), belly=(196, 148, 104), stripe=None, head=(170, 108, 62), curl=(196, 138, 86),
                 muzzle=(214, 200, 180), leg=(150, 96, 58), stripe_w=0),
}
HORN, HORN_D, HORN_TIP = (226, 214, 186), (176, 162, 134), (40, 34, 28)
HOOF = (24, 20, 18)
EYE = (14, 10, 10)


def paint(coat, seed):
    C = COATS[coat]
    pt = M.Painter(TW, TH, S, seed=seed)
    mix, mul = pt.mix, pt.mul
    noise = {}

    def hair(c, key, x, y, a=0.07):
        # шерсть: вертикальні пасма 1×3 текселі, трохи нерівні
        k = (key, x, (y + 2 * (x % 2)) // 3)
        if k not in noise:
            noise[k] = 1 + pt.rnd.uniform(-a, a)
        return mul(c, noise[k])

    def stripe(c, x, fw):
        if not C['stripe']:
            return c
        mid = (fw - 1) / 2
        d = abs(x - mid) / max(1, fw * C['stripe_w'])
        return mix(c, C['stripe'], max(0, 1 - d) ** 1.4)

    def body(f, x, y, fw, fh):
        c = C['base']
        if f == 'top':
            c = stripe(c, x, fw)
        elif f in ('left', 'right'):
            t = y / fh
            c = mix(c, C['belly'], max(0, t - 0.55) * 1.6)
            # перед (лопатки) — трохи темніший, як у справжніх турів
            fx = x / fw if f == 'right' else 1 - x / fw
            c = mix(c, C['dark'], max(0, 0.35 - fx) * 1.2)
        elif f == 'bottom':
            c = C['belly']
        elif f == 'front':
            c = mix(c, C['dark'], 0.35)
        elif f == 'back':
            c = mix(c, C['dark'], 0.15)
        return hair(c, 'b' + f, x, y)

    pt.box(0, 0, 11, 11, 20, body, 'body', 0.02)

    def hump(f, x, y, fw, fh):
        c = mix(C['base'], C['dark'], 0.25)
        if f == 'top':
            c = stripe(c, x, fw)
        if f in ('left', 'right') and C['stripe']:
            c = mix(c, C['stripe'], 0.12 * (1 - y / fh))
        return hair(c, 'h' + f, x, y)

    pt.box(62, 0, 9, 4, 8, hump, 'hump', 0.02)

    def neck(f, x, y, fw, fh):
        c = mix(C['base'], C['dark'], 0.4)
        if f == 'top':
            c = stripe(c, x, fw)
        if f == 'bottom':
            c = mix(c, C['belly'], 0.3)
        return hair(c, 'n' + f, x, y)

    pt.box(96, 0, 7, 9, 5, neck, 'neck', 0.02)

    def head(f, x, y, fw, fh):
        c = C['head']
        if f == 'top':
            # кучерявий чубчик між рогами
            c = mix(c, C['curl'], 0.55) if (x + y) % 3 != 0 else mix(c, C['curl'], 0.25)
        if f == 'front':
            # лоб: кучері вгорі, нижче — гладкий ніс
            t = y / fh
            c = mix(C['curl'], C['head'], min(1, t * 1.6)) if (x * 3 + y) % 4 else mix(C['curl'], C['head'], min(1, t * 1.3))
        if f in ('left', 'right'):
            # око — ближче до морди (у правої грані перед — праворуч, у лівої — ліворуч): темне яблуко 2×2 із відблиском
            # і світлішою обвідкою, щоб було видно й на темному бику
            ex = fw - 5 if f == 'right' else 3
            dx, dy = x - ex, y - 5
            if 0 <= dx <= 1 and 0 <= dy <= 1:
                if dy == 0 and dx == (1 if f == 'right' else 0):
                    return (236, 230, 220)
                return EYE
            if -1 <= dx <= 2 and -1 <= dy <= 2:
                return mix(c, C['muzzle'], 0.4 if coat == 'bull' else 0.28)
        return hair(c, 'hd' + f, x, y, 0.05)

    pt.box(0, 32, 7, 8, 8, head, 'head', 0.02)

    def muzzle(f, x, y, fw, fh):
        c = C['muzzle']
        if f == 'front':
            # темний ніс із двома ніздрями, нижче — світла губа
            if 1 <= y <= 3 and 2 <= x <= fw - 3:
                c = (70, 58, 54)
                if (x == 2 or x == fw - 3) and y == 2:
                    return (22, 18, 18)
        if f == 'top':
            c = mix(C['head'], C['muzzle'], y / fh)
        return hair(c, 'm' + f, x, y, 0.03)

    pt.box(30, 32, 5, 4, 3, muzzle, 'muzzle', 0.02)

    def ear(f, x, y, fw, fh):
        c = C['head']
        if f == 'front':
            c = mix(c, (210, 170, 150), 0.35)
        return hair(c, 'e' + f, x, y, 0.04)

    pt.box(46, 32, 3, 2, 1, ear, 'ear', 0.02)

    def horn(stage):
        def fn(f, x, y, fw, fh):
            if stage == 0:
                # від голови світлішає; основа рифлена
                c = mix(HORN_D, HORN, x / max(1, fw - 1) if f in ('top', 'bottom', 'front', 'back') else 0.5)
                if x % 3 == 0:
                    c = mul(c, 0.93)
            elif stage == 1:
                c = HORN if y % 4 else mul(HORN, 0.95)
            else:
                t = 1 - y / max(1, fh - 1) if f != 'top' else 1
                c = mix(HORN, HORN_TIP, t ** 0.8)
            return c
        return fn

    pt.box(54, 32, 5, 2, 2, horn(0), 'h0', 0.02)
    pt.box(68, 32, 2, 2, 6, horn(1), 'h1', 0.02)
    pt.box(84, 32, 2, 3, 2, horn(2), 'h2', 0.02)

    def tail(f, x, y, fw, fh):
        return hair(mix(C['base'], C['dark'], 0.3), 't', x, y)

    pt.box(54, 40, 1, 10, 1, tail, 'tail', 0.02)
    pt.box(58, 40, 2, 3, 2, lambda f, x, y, fw, fh: hair(C['dark'] if coat != 'calf' else C['dark'], 'ts', x, y, 0.12), 'tassel', 0.02)

    def leg(f, x, y, fw, fh):
        t = y / fh
        c = mix(mix(C['base'], C['dark'], 0.3), C['leg'], min(1, t * 1.4))
        if y >= fh - 2:
            return HOOF if f != 'top' else c
        if f == 'bottom':
            return HOOF
        return hair(c, 'l' + f, x, y)

    pt.box(100, 32, 4, 11, 4, leg, 'leg', 0.02)
    return pt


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


def gen_java():
    out = ['\t// GEN-BEGIN (tur_gen.py)']
    for i, n in enumerate(NAMES):
        out.append('\tpublic static final int %s = %d;' % (n.upper(), i))
    out.append('\tpublic static final int POSES = %d;' % len(NAMES))
    out.append('\tstatic final float LIE_DROP = %sF;' % LIE_DROP)
    rots, poss = zip(*(flat(POSES[n]) for n in NAMES))
    out.append('\tstatic final float[][] POSE_ROT = {' + ', '.join(jarr(r) for r in rots) + '};')
    out.append('\tstatic final float[][] POSE_POS = {' + ', '.join(jarr(p) for p in poss) + '};')
    out.append('\tpublic static LayerDefinition createBodyLayer() {')
    out.append(M.java_layer(PARTS, TW, TH))
    out.append('\t}')
    out.append('\t// GEN-END')
    s = open(JAVA, encoding='utf-8').read()
    s2 = re.sub(r'\t// GEN-BEGIN.*?// GEN-END', lambda m: '\n'.join(out), s, flags=re.S)
    open(JAVA, 'w', encoding='utf-8').write(s2)


def resources():
    loot = {"type": "minecraft:entity", "pools": [
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:leather", "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 4}},
            {"function": "minecraft:looting_enchant", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]}]},
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:beef", "functions": [
            {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 3, "max": 6}},
            {"function": "minecraft:furnace_smelt", "conditions": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"flags": {"is_on_fire": True}}}]},
            {"function": "minecraft:looting_enchant", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]}]}]}
    with open(os.path.join(D, 'loot_tables', 'entities', 'tur.json'), 'w') as f:
        json.dump(loot, f, indent=2)
    with open(os.path.join(A, 'models', 'item', 'tur_spawn_egg.json'), 'w') as f:
        f.write('{\n  "parent": "minecraft:item/template_spawn_egg"\n}\n')
    bm = {"type": "forge:add_spawns", "biomes": ["minecraft:plains", "minecraft:meadow", "minecraft:forest", "minecraft:birch_forest", "minecraft:river",
                                                  "minecraft:flower_forest", "minecraft:sunflower_plains"],
          "spawners": {"type": "mythology_olenchik:tur", "weight": 1, "minCount": 3, "maxCount": 6}}
    with open(os.path.join(D, 'forge', 'biome_modifier', 'tur_spawns.json'), 'w') as f:
        json.dump(bm, f, indent=2)


def lie(w):
    def ss(t):
        t = max(0.0, min(1.0, t))
        return t * t * (3 - 2 * t)
    f, b = ss(w * 1.6), ss(w * 1.6 - 0.6)
    dF, dB = (LIE_DROP + 0.1) * f, (LIE_DROP - 0.1) * b
    return {'torso:pos': (0, (dF + dB) / 2, 0), 'torso': ('+', math.atan2(dF - dB, 15), 0, 0),
            'leg_fl': (1.5 * f, 0, 0), 'leg_fr': (1.5 * f, 0, 0), 'leg_fl:pos': (0, dF - 1.4 * f, 1.5 * f), 'leg_fr:pos': (0, dF - 1.4 * f, 1.5 * f),
            'leg_bl': (-1.45 * b, 0, -0.35 * b), 'leg_br': (-1.45 * b, 0, 0.35 * b), 'leg_bl:pos': (0.6 * b, dB - 1.5 * b, -1.5 * b),
            'leg_br:pos': (-0.6 * b, dB - 1.5 * b, -1.5 * b)}


def preview(path, texs):
    M.TW[0] = TW
    cells, labels = [], []
    from PIL import Image
    for coat in ('bull', 'cow'):
        for yaw in (-50, 40, 90):
            cells.append(M.render(PARTS, texs[coat], {}, yaw=yaw, pitch=12, scale=6.5, size=(360, 300), origin=(0.5, 0.86)))
            labels.append(coat)
    hid = ('horn_l', 'horn_r')
    cells.append(M.render(PARTS, texs['calf'], {}, yaw=-50, pitch=12, scale=6.5, size=(360, 300), origin=(0.5, 0.86), hidden=hid))
    labels.append('calf')
    for n in NAMES:
        cells.append(M.render(PARTS, texs['bull' if n in ('clash', 'threat') else 'cow'], POSES[n], yaw=-55, pitch=12, scale=6.5, size=(360, 300), origin=(0.5, 0.86)))
        labels.append(n)
    cells.append(M.render(PARTS, texs['cow'], lie(1.0), yaw=-50, pitch=12, scale=6.5, size=(360, 300), origin=(0.5, 0.86)))
    labels.append('lie')
    cells.append(M.render(PARTS, texs['bull'], {}, yaw=0, pitch=20, scale=6.5, size=(360, 300), origin=(0.5, 0.86)))
    labels.append('front')
    M.sheet(cells, 4, path, labels)


if __name__ == '__main__':
    texs = {}
    for i, coat in enumerate(('bull', 'cow', 'calf', 'bull_brown', 'cow_dark')):
        pt = paint(coat, 40 + i)
        p = os.path.join(A, 'textures', 'entities', 'tur_%s.png' % coat)
        pt.save(p)
        texs[coat] = pt.img
    if os.path.exists(JAVA):
        gen_java()
    resources()
    if len(sys.argv) > 1:
        preview(sys.argv[1], texs)
