"""
Хатинки на курячих ніжках — усе згенероване:
  * client/model/HutModel{One,Two,Four,Boss}.java — ноги (одна / дві / чотири / довжелезні болотяні) з анімаціями;
    хату малює HutRenderer зі справжніх блоків;
  * hut/HutShapes.java — розміри шаблонів, де серце, драбина, димар, двері, клітинки ніг (для «твердих» ніг боса);
  * textures/entities/chicken_hut_<модель>_<колір>.png — пір'я, луска, пазурі;
  * textures/item/hut_<вид>.png — іконки предметів;
  * data/mythology_olenchik/structures/hut_<вид>_<стиль>.nbt — самі хати.
Запуск: python hut_gen.py
"""
import os
import sys
import math
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from elder_house_gen import IntList, save  # noqa: E402

WS = os.path.dirname(HERE)
JAVA = os.path.join(WS, 'src/main/java/net/mcreator/mythologyolenchik')
RES = os.path.join(WS, 'src/main/resources')
A = os.path.join(RES, 'assets/mythology_olenchik')

THIGH_A, SHIN_A, FOOT_A = -0.45, 0.9, -0.45
PAD_H = 3

# ================================================================ НОГИ
# H — висота ніг стоячи (пікселі моделі); hips — (x, z) стегон; t — товщина; T — довжина стегна
MODELS = {
    'one': dict(cls='HutModelOne', H=48, t=1.3, T=22, hips=[('mid', 0, 1)], phases=[], stride=0.3, amp=0.0, rise=2.0),
    'two': dict(cls='HutModelTwo', H=48, t=1.0, T=21, hips=[('right', -32, 1), ('left', 32, 1)], phases=[0, math.pi], stride=0.35, amp=0.65, rise=2.5),
    'four': dict(cls='HutModelFour', H=56, t=1.15, T=24, hips=[('fr', -48, -40), ('fl', 48, -40), ('br', -48, 40), ('bl', 48, 40)],
                 phases=[0, math.pi, math.pi, 0], stride=0.3, amp=0.5, rise=3.0),
    'boss': dict(cls='HutModelBoss', H=160, t=1.7, T=70, hips=[('right', -32, 1), ('left', 32, 1)], phases=[0, math.pi], stride=0.16, amp=0.45, rise=3.5),
}
KIND_MODEL = {'small': 'one', 'medium': 'two', 'large': 'four', 'boss': 'boss'}
KINDS = ['small', 'medium', 'large', 'boss']
COLORS = ['yellow', 'grey', 'black', 'rust']


def shin_len(m):
    return round((m['H'] - PAD_H - m['T'] * math.cos(THIGH_A)) / math.cos(THIGH_A + SHIN_A))


def leg_boxes(m):
    t = m['t']
    r = lambda v: max(1, round(v * t))
    T, S = m['T'], shin_len(m)
    return {
        'thigh': (r(12), T + 1, r(12), 'feather'),
        'shin': (r(6), S + 1, r(6), 'scale'),
        'pad': (r(6), PAD_H, r(6), 'scale'),
        'toe': (r(3), r(3), r(12), 'scale'),
        'toe_s': (r(3), r(3), r(10), 'scale'),
        'toe_b': (r(2), r(3), r(7), 'scale'),
        'claw': (r(2), r(2), r(3), 'claw'),
        'claw_s': (r(2), r(2), r(3), 'claw'),
        'spur': (r(2), r(2), r(4), 'claw'),
    }


def pack(boxes):
    """Шельфове пакування розгорток коробок у текстуру; повертає uv та розмір текстури."""
    items = sorted(boxes.items(), key=lambda kv: -(kv[1][2] + kv[1][1]))
    for tw in (64, 128, 256, 512):
        uv, x, y, row = {}, 0, 0, 0
        ok = True
        for name, (w, h, d, _) in items:
            bw, bh = 2 * d + 2 * w, d + h
            if bw > tw:
                ok = False
                break
            if x + bw > tw:
                x, y, row = 0, y + row, 0
            uv[name] = (x, y)
            x += bw
            row = max(row, bh)
        used = y + row
        if ok and used <= tw:
            th = 32
            while th < used:
                th *= 2
            return uv, tw, th
    raise RuntimeError('texture too big')


def bones_for(m):
    bx = leg_boxes(m)
    uv, tw, th = pack(bx)
    T, S = m['T'], shin_len(m)
    bones = [dict(name='hut', parent=None, pivot=(0, 24, 0), rot=(0, 0, 0), cubes=[]),
             dict(name='body', parent='hut', pivot=(0, -m['H'], 0), rot=(0, 0, 0), cubes=[])]

    def cube(name, x, y, z, mirror):
        w, h, d, _ = bx[name]
        u, v = uv[name]
        return (u, v, x, y, z, w, h, d, mirror)

    for (p, hx, hz) in m['hips']:
        mir = hx > 0
        s = 1 if hx > 0 else -1
        tw_ = bx['thigh'][0]
        sw = bx['shin'][0]
        pw = bx['pad'][0]
        tl = bx['toe'][2]
        ts = bx['toe_s'][2]
        tt = bx['toe'][0]
        cl = bx['claw'][2]
        bones += [
            dict(name=f'{p}_leg', parent='body', pivot=(hx, 0, hz), rot=(THIGH_A, 0, 0), cubes=[cube('thigh', -tw_ / 2, -1, -tw_ / 2, mir)]),
            dict(name=f'{p}_shin', parent=f'{p}_leg', pivot=(0, T, 0), rot=(SHIN_A, 0, 0), cubes=[
                cube('shin', -sw / 2, -1, -sw / 2, mir), cube('spur', -bx['spur'][0] / 2, S * 0.7, sw / 2 - 0.5, mir)]),
            dict(name=f'{p}_foot', parent=f'{p}_shin', pivot=(0, S, 0), rot=(FOOT_A, 0, 0), cubes=[cube('pad', -pw / 2, 0, -pw / 2, mir)]),
            dict(name=f'{p}_toe_m', parent=f'{p}_foot', pivot=(0, tt / 2, -pw / 3), rot=(0, 0, 0), cubes=[
                cube('toe', -tt / 2, -tt / 2, -tl, mir), cube('claw', -bx['claw'][0] / 2, -tt / 6, -tl - cl, mir)]),
            dict(name=f'{p}_toe_o', parent=f'{p}_foot', pivot=(s * pw / 3, tt / 2, -pw / 4), rot=(0, -s * 0.55, 0), cubes=[
                cube('toe_s', -tt / 2, -tt / 2, -ts, mir), cube('claw_s', -bx['claw'][0] / 2, -tt / 6, -ts - cl, mir)]),
            dict(name=f'{p}_toe_i', parent=f'{p}_foot', pivot=(-s * pw / 3, tt / 2, -pw / 4), rot=(0, s * 0.55, 0), cubes=[
                cube('toe_s', -tt / 2, -tt / 2, -ts, mir), cube('claw_s', -bx['claw'][0] / 2, -tt / 6, -ts - cl, mir)]),
            dict(name=f'{p}_toe_b', parent=f'{p}_foot', pivot=(0, tt / 2, pw / 3), rot=(0.2, 0, 0), cubes=[
                cube('toe_b', -bx['toe_b'][0] / 2, -tt / 2, 0, mir)]),
        ]
    return bones, bx, uv, tw, th


def leg_cells(m):
    """Клітинки (x, y, z) відносно серця-на-землі, крізь які проходять ноги стоячи (локальні: +z — перед, y — від землі)."""
    H, T, S = m['H'], m['T'], shin_len(m)
    cells = set()
    for (p, hx, hz) in m['hips']:
        pts = []
        y0, z0 = 0.0, hz  # модельні: y донизу від стегна, z назад
        for seg_len, ang in ((T, THIGH_A), (S, THIGH_A + SHIN_A)):
            for i in range(0, int(seg_len) + 1, 3):
                pts.append((hx, y0 + i * math.cos(ang), z0 + i * math.sin(ang)))
            y0, z0 = y0 + seg_len * math.cos(ang), z0 + seg_len * math.sin(ang)
        for (x, y, z) in pts:
            up = (H - y) / 16.0
            cy = math.floor(up)
            if 0 <= cy < H // 16:
                cells.add((round(x / 16.0), cy, round(-z / 16.0)))
    return sorted(cells)


# ---------------------------------------------------------------- анімації
def k(t, x, y, z, i='smooth'):
    return (t, (x, y, z), i)


def anims_for(m):
    P = [p for (p, _, _) in m['hips']]
    H, L = m['H'], m['rise']
    q = H / 48.0
    A = {}

    def legs(part, keys, only=None):
        return {f'{p}_{part}': {'rot': keys} for p in (only or P)}

    FOLD = {'leg': (-75, 0, 0), 'shin': (150, 0, 0), 'foot': (-70, 0, 0)}
    # --- підводиться
    b = {'body': {'pos': [k(0, 0, -H, 0), k(0.2 * L, 0, -H, 0), k(0.76 * L, 0, 2 * q, 0), k(0.88 * L, 0, -1 * q, 0), k(L, 0, 0, 0)],
                  'rot': [k(0, 0, 0, 0), k(0.36 * L, -6, 0, 0), k(0.6 * L, 4, 0, 5), k(0.76 * L, 0, 0, -4), k(0.88 * L, 0, 0, 2), k(L, 0, 0, 0)]}}
    for part, (x, y, z) in FOLD.items():
        for p in P:
            b[f'{p}_{part}'] = {'rot': [k(0, x, y, z), k(0.2 * L, x, y, z), k(0.76 * L, 0, 0, 0)]}
    for p in P:
        b[f'{p}_leg']['scale'] = [k(0, 0.01, 0.01, 0.01, 'linear'), k(0.2 * L, 1, 1, 1)]
    A['RISE'] = dict(length=L, bones=b)
    # --- сідає
    b = {'body': {'pos': [k(0, 0, 0, 0), k(0.12 * L, 0, 2 * q, 0), k(0.76 * L, 0, -H, 0), k(L, 0, -H, 0)],
                  'rot': [k(0, 0, 0, 0), k(0.24 * L, 4, 0, 0), k(0.56 * L, -3, 0, 3), k(0.76 * L, 0, 0, 0)]}}
    for part, (x, y, z) in FOLD.items():
        for p in P:
            b[f'{p}_{part}'] = {'rot': [k(0, 0, 0, 0), k(0.76 * L, x, y, z), k(L, x, y, z)]}
    for p in P:
        b[f'{p}_leg']['scale'] = [k(0, 1, 1, 1), k(0.76 * L, 1, 1, 1), k(0.92 * L, 0.01, 0.01, 0.01, 'linear'), k(L, 0.01, 0.01, 0.01)]
    A['SIT'] = dict(length=L, bones=b)
    # --- копняк першою ногою
    kp = P[0]
    b = {'body': {'rot': [k(0, 0, 0, 0), k(0.25, 8, 0, -4), k(0.4, -6, 0, 3), k(0.9, 0, 0, 0)], 'pos': [k(0, 0, 0, 0), k(0.25, 0, 3 * q, 0), k(0.9, 0, 0, 0)]},
         f'{kp}_leg': {'rot': [k(0, 0, 0, 0), k(0.25, 30, 0, 0), k(0.4, -85, 0, 0, 'linear'), k(0.6, -70, 0, 0), k(0.9, 0, 0, 0)]},
         f'{kp}_shin': {'rot': [k(0, 0, 0, 0), k(0.25, 40, 0, 0), k(0.4, -40, 0, 0, 'linear'), k(0.9, 0, 0, 0)]},
         f'{kp}_foot': {'rot': [k(0, 0, 0, 0), k(0.4, 40, 0, 0), k(0.6, 10, 0, 0), k(0.9, 0, 0, 0)]}}
    for p in P[1:]:
        b[f'{p}_leg'] = {'rot': [k(0, 0, 0, 0), k(0.4, 15, 0, 0), k(0.9, 0, 0, 0)]}
        b[f'{p}_shin'] = {'rot': [k(0, 0, 0, 0), k(0.4, -20, 0, 0), k(0.9, 0, 0, 0)]}
    A['KICK'] = dict(length=0.9, bones=b)
    # --- тупіт (у чотириногої — стає дибки передніми)
    if len(P) == 4:
        b = {'body': {'pos': [k(0, 0, 0, 0), k(0.35, 0, 10 * q, 0), k(0.65, 0, -6 * q, 0, 'linear'), k(1.0, 0, -2 * q, 0), k(1.4, 0, 0, 0)],
                      'rot': [k(0, 0, 0, 0), k(0.35, -14, 0, 0), k(0.65, 6, 0, 0, 'linear'), k(1.4, 0, 0, 0)]}}
        b.update(legs('leg', [k(0, 0, 0, 0), k(0.35, -60, 0, 0), k(0.65, 10, 0, 0, 'linear'), k(1.4, 0, 0, 0)], P[:2]))
        b.update(legs('shin', [k(0, 0, 0, 0), k(0.35, 80, 0, 0), k(0.65, -5, 0, 0, 'linear'), k(1.4, 0, 0, 0)], P[:2]))
        b.update(legs('leg', [k(0, 0, 0, 0), k(0.35, 20, 0, 0), k(0.65, -5, 0, 0), k(1.4, 0, 0, 0)], P[2:]))
        b.update(legs('shin', [k(0, 0, 0, 0), k(0.35, -25, 0, 0), k(0.65, 10, 0, 0), k(1.4, 0, 0, 0)], P[2:]))
    else:
        b = {'body': {'pos': [k(0, 0, 0, 0), k(0.35, 0, -8 * q, 0), k(0.6, 0, 10 * q, 0), k(0.7, 0, -4 * q, 0, 'linear'), k(1.0, 0, -2 * q, 0), k(1.4, 0, 0, 0)],
                      'rot': [k(0, 0, 0, 0), k(0.35, 6, 0, 0), k(0.6, -4, 0, 0), k(0.75, 2, 0, 0), k(1.4, 0, 0, 0)]}}
        b.update(legs('leg', [k(0, 0, 0, 0), k(0.35, -30, 0, 0), k(0.6, 10, 0, 0), k(0.7, -20, 0, 0), k(1.4, 0, 0, 0)]))
        b.update(legs('shin', [k(0, 0, 0, 0), k(0.35, 50, 0, 0), k(0.6, -10, 0, 0), k(0.7, 35, 0, 0), k(1.4, 0, 0, 0)]))
        b.update(legs('foot', [k(0, 0, 0, 0), k(0.35, -20, 0, 0), k(0.6, 15, 0, 0), k(0.7, -15, 0, 0), k(1.4, 0, 0, 0)]))
    A['STOMP'] = dict(length=1.4, bones=b)
    # --- стрибок (присів — відштовхнувся — підібрав ноги — гупнув)
    b = {'body': {'pos': [k(0, 0, 0, 0), k(0.4, 0, -0.25 * H, 0), k(0.5, 0, 0.1 * H, 0, 'linear'), k(1.1, 0, 0, 0), k(1.25, 0, -0.2 * H, 0), k(1.6, 0, 0, 0)],
                  'rot': [k(0, 0, 0, 0), k(0.4, 6, 0, 0), k(0.6, -8, 0, 0), k(1.1, 4, 0, 0), k(1.25, 3, 0, 0), k(1.6, 0, 0, 0)]}}
    b.update(legs('leg', [k(0, 0, 0, 0), k(0.4, -35, 0, 0), k(0.5, 10, 0, 0, 'linear'), k(0.75, -50, 0, 0), k(1.1, -10, 0, 0), k(1.25, -30, 0, 0), k(1.6, 0, 0, 0)]))
    b.update(legs('shin', [k(0, 0, 0, 0), k(0.4, 70, 0, 0), k(0.5, -10, 0, 0, 'linear'), k(0.75, 100, 0, 0), k(1.1, 10, 0, 0), k(1.25, 60, 0, 0), k(1.6, 0, 0, 0)]))
    b.update(legs('foot', [k(0, 0, 0, 0), k(0.4, -35, 0, 0), k(0.5, 0, 0, 0), k(0.75, -40, 0, 0), k(1.1, 0, 0, 0), k(1.25, -30, 0, 0), k(1.6, 0, 0, 0)]))
    A['LEAP'] = dict(length=1.6, bones=b)
    # --- скік (хата на одній нозі так і ходить)
    b = {'body': {'pos': [k(0, 0, 0, 0), k(0.2, 0, -0.2 * H, 0), k(0.3, 0, 0.05 * H, 0, 'linear'), k(0.6, 0, 0, 0), k(0.7, 0, -0.12 * H, 0), k(0.85, 0, 0, 0)],
                  'rot': [k(0, 0, 0, 0), k(0.2, 5, 0, 0), k(0.35, -6, 0, 0), k(0.6, 3, 0, 0), k(0.85, 0, 0, 0)]}}
    b.update(legs('leg', [k(0, 0, 0, 0), k(0.2, -30, 0, 0), k(0.3, 8, 0, 0, 'linear'), k(0.5, -25, 0, 0), k(0.7, -20, 0, 0), k(0.85, 0, 0, 0)]))
    b.update(legs('shin', [k(0, 0, 0, 0), k(0.2, 60, 0, 0), k(0.3, -8, 0, 0, 'linear'), k(0.5, 50, 0, 0), k(0.7, 40, 0, 0), k(0.85, 0, 0, 0)]))
    b.update(legs('foot', [k(0, 0, 0, 0), k(0.2, -30, 0, 0), k(0.3, 0, 0, 0), k(0.5, -25, 0, 0), k(0.7, -20, 0, 0), k(0.85, 0, 0, 0)]))
    A['HOP'] = dict(length=0.85, bones=b)
    # --- кидає зілля з дверей: відхилилась — хитнулась уперед
    A['TOSS'] = dict(length=0.9, bones={'body': {
        'rot': [k(0, 0, 0, 0), k(0.3, -8, 0, 0), k(0.45, 12, 0, 0, 'linear'), k(0.9, 0, 0, 0)],
        'pos': [k(0, 0, 0, 0), k(0.3, 0, 2 * q, 0), k(0.45, 0, -2 * q, 0), k(0.9, 0, 0, 0)]}})
    # --- переможена: спотикається й гепається на дупу, ноги вперед (тримає останній кадр)
    SPLAY = {'leg': (-80, 0, 0), 'shin': (20, 0, 0), 'foot': (30, 0, 0)}
    b = {'body': {'pos': [k(0, 0, 0, 0), k(0.6, 0, 2 * q, 0), k(1.0, 0, -H, 0, 'linear'), k(1.15, 0, -0.92 * H, 0), k(1.3, 0, -H, 0), k(3.0, 0, -H, 0)],
                  'rot': [k(0, 0, 0, 0), k(0.3, -8, 0, 6), k(0.6, 10, 0, -8), k(1.0, -14, 0, 0), k(1.15, -10, 0, 2), k(1.3, -14, 0, 0),
                          k(2.0, -14, 0, 3), k(2.5, -14, 0, 0), k(3.0, -14, 0, 0)]}}
    for part, (x, y, z) in SPLAY.items():
        for p in P:
            b[f'{p}_{part}'] = {'rot': [k(0, 0, 0, 0), k(0.3, 10, 0, 0), k(0.6, x * 0.5, 0, 0), k(1.0, x, y, z), k(3.0, x, y, z)]}
    A['FALL'] = dict(length=3.0, bones=b)
    # --- зводиться після падіння (з пози FALL — у звичайну)
    b = {'body': {'pos': [k(0, 0, -H, 0), k(0.6, 0, -H, 0), k(1.6, 0, 3 * q, 0), k(2.0, 0, -1 * q, 0), k(2.5, 0, 0, 0)],
                  'rot': [k(0, -14, 0, 0), k(0.6, 10, 0, 0), k(1.6, -3, 0, 4), k(2.0, 0, 0, -2), k(2.5, 0, 0, 0)]}}
    for part in ('leg', 'shin', 'foot'):
        sx, fx = SPLAY[part][0], FOLD[part][0]
        for p in P:
            b[f'{p}_{part}'] = {'rot': [k(0, sx, 0, 0), k(0.6, fx, 0, 0), k(1.6, 0, 0, 0), k(2.5, 0, 0, 0)]}
    A['GETUP'] = dict(length=2.5, bones=b)
    return A


# ---------------------------------------------------------------- текстури ніг
C = lambda s: tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
PALETTES = {
    'yellow': dict(f=['#3b2a1e', '#54402e', '#6e573f', '#8a7155', '#a68c6c'], s=['#8f6a1c', '#b38622', '#cfa232', '#e2bb4c'], c=['#141212', '#262222', '#3a3434']),
    'grey': dict(f=['#6b6762', '#8c8882', '#b0aca5', '#d0ccc4', '#e8e4dc'], s=['#5d5a55', '#77736c', '#918c84', '#aaa59c'], c=['#1a1818', '#2b2828', '#3d3939']),
    'black': dict(f=['#141418', '#1f1f26', '#2c2c36', '#3b3b48', '#4c4c5c'], s=['#1d1b1a', '#2c2927', '#3b3734', '#4d4844'], c=['#a89f88', '#c9c0a8', '#8a826e']),
    'rust': dict(f=['#4a1f12', '#6b2e1a', '#8c4022', '#a85530', '#c06c40'], s=['#6b2f1a', '#8a3f22', '#a6522c', '#bf6a3c'], c=['#141212', '#262222', '#3a3434']),
    'swamp': dict(f=['#1f2618', '#2d3822', '#3c4a2d', '#4d5d3a', '#5f714a'], s=['#3d4a33', '#4f5e40', '#62724f', '#75875f'], c=['#9a937e', '#b8b09a', '#d0c8b0']),
}


def leg_texture(bx, uv, tw, th, pal):
    F, S, K = [C(c) for c in pal['f']], [C(c) for c in pal['s']], [C(c) for c in pal['c']]
    img = Image.new('RGBA', (tw, th), (0, 0, 0, 0))
    P = img.load()
    for name, (w, h, d, kind) in bx.items():
        u, v = uv[name]
        for (x0, y0, ww, hh) in ((u, v + d, 2 * d + 2 * w, h), (u + d, v, 2 * w, d)):
            for x in range(x0, x0 + ww):
                for y in range(y0, y0 + hh):
                    i, j = x - x0, y - y0
                    if kind == 'feather':
                        P[x, y] = F[max(0, min(4, 3 - (j * 3) // max(1, hh) + (1 if (i + 2 * (j // 3)) % 4 == 0 else 0) - (1 if j % 3 == 2 else 0)))]
                    elif kind == 'scale':
                        P[x, y] = S[0] if j % 3 == 2 else (S[3] if (i + j) % 5 == 0 else S[1 + ((i + j // 3) % 3 == 0)])
                    else:
                        P[x, y] = K[(i + j) % 3]
    return img


# ---------------------------------------------------------------- Java
def fj(v):
    s = ('%.4f' % float(v)).rstrip('0').rstrip('.')
    if '.' not in s:
        s += '.0'
    return s + 'F'


def java_model(key, m):
    bones, bx, uv, tw, th = bones_for(m)
    lines = []
    for b in bones:
        parent = 'partdefinition' if b['parent'] is None else b['parent']
        cubes = ''
        for (u, v, x, y, z, w, h, d, mirror) in b['cubes']:
            cubes += '.texOffs(%d, %d)%s.addBox(%s, %s, %s, %s, %s, %s)%s' % (
                u, v, '.mirror()' if mirror else '', fj(x), fj(y), fj(z), fj(w), fj(h), fj(d), '.mirror(false)' if mirror else '')
        px, py, pz = b['pivot']
        rx, ry, rz = b['rot']
        lines.append('\t\tPartDefinition %s = %s.addOrReplaceChild("%s", CubeListBuilder.create()%s,\n\t\t\t\tPartPose.offsetAndRotation(%s, %s, %s, %s, %s, %s));' % (
            b['name'], parent, b['name'], cubes, fj(px), fj(py), fj(pz), fj(rx), fj(ry), fj(rz)))
    target = {'rot': ('ROTATION', 'degreeVec'), 'pos': ('POSITION', 'posVec'), 'scale': ('SCALE', 'scaleVec')}
    anim_src = []
    for name, a in anims_for(m).items():
        chans = []
        for bone, ch in a['bones'].items():
            for kind, keys in ch.items():
                t, fn = target[kind]
                kf = ',\n\t\t\t\t\t'.join('new Keyframe(%s, KeyframeAnimations.%s(%s, %s, %s), AnimationChannel.Interpolations.%s)' % (
                    fj(tm), fn, fj(x), fj(y), fj(z), 'CATMULLROM' if i == 'smooth' else 'LINEAR') for (tm, (x, y, z), i) in keys)
                chans.append('\t\t\t.addAnimation("%s", new AnimationChannel(AnimationChannel.Targets.%s,\n\t\t\t\t\t%s))' % (bone, t, kf))
        anim_src.append('\tpublic static final AnimationDefinition %s = AnimationDefinition.Builder.withLength(%s)\n%s\n\t\t\t.build();' % (name, fj(a['length']), '\n'.join(chans)))
    prefixes = ', '.join('"%s"' % p for (p, _, _) in m['hips'])
    phases = ', '.join(fj(p) for p in m['phases'])
    cls = m['cls']
    nl = '\n'
    return f'''package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.AnimationChannel;

/** Ноги хатинки ({key}). ЗГЕНЕРОВАНО скриптом blockbench/hut_gen.py — правте скрипт. */
public class {cls} extends HutModelBase {{
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "chicken_hut_{key}"), "main");
	public static final float LEG_HEIGHT = {fj(m['H'])};

	public {cls}(ModelPart root) {{
		super(root, new String[] {{{prefixes}}}, new float[] {{{phases}}}, {fj(m['stride'])}, {fj(m['amp'])});
	}}

	public static LayerDefinition createBodyLayer() {{
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();
{nl.join(lines)}
		return LayerDefinition.create(meshdefinition, {tw}, {th});
	}}

{nl.join(anim_src)}

	public static final Anims ANIMS = new Anims(RISE, SIT, KICK, STOMP, LEAP, HOP, TOSS, FALL, GETUP);

	@Override
	protected Anims anims() {{
		return ANIMS;
	}}
}}
'''


# ================================================================ ХАТИ
STYLES = {
    'spruce': dict(wall='spruce_log', corner='dark_oak_log', sill='stripped_spruce_log', planks='spruce_planks', roof='dark_oak_stairs', ridge='dark_oak_slab',
                   fence='spruce_fence', door='spruce_door', shutter='spruce_trapdoor', chimney='cobblestone', stair='spruce_stairs', plate='spruce_pressure_plate',
                   carpet='red_carpet', fire='campfire', lantern='lantern', pots=['potted_red_tulip', 'potted_fern', 'potted_poppy']),
    'birch': dict(wall='birch_log', corner='spruce_log', sill='stripped_birch_log', planks='birch_planks', roof='spruce_stairs', ridge='spruce_slab',
                  fence='birch_fence', door='birch_door', shutter='spruce_trapdoor', chimney='bricks', stair='birch_stairs', plate='birch_pressure_plate',
                  carpet='yellow_carpet', fire='campfire', lantern='lantern', pots=['potted_cornflower', 'potted_dandelion', 'potted_azure_bluet']),
    'oak': dict(wall='oak_log', corner='dark_oak_log', sill='stripped_oak_log', planks='oak_planks', roof='spruce_stairs', ridge='spruce_slab',
                fence='oak_fence', door='oak_door', shutter='dark_oak_trapdoor', chimney='stone_bricks', stair='oak_stairs', plate='oak_pressure_plate',
                carpet='green_carpet', fire='campfire', lantern='lantern', pots=['potted_orange_tulip', 'potted_oxeye_daisy', 'potted_fern']),
    'swamp': dict(wall='mangrove_log', corner='dark_oak_log', sill='stripped_mangrove_log', planks='dark_oak_planks', roof='dark_oak_stairs', ridge='mangrove_slab',
                  fence='mangrove_fence', door='mangrove_door', shutter='mangrove_trapdoor', chimney='mossy_cobblestone', stair='dark_oak_stairs',
                  plate='dark_oak_pressure_plate', carpet='moss_carpet', fire='soul_campfire', lantern='soul_lantern',
                  pots=['potted_dead_bush', 'potted_red_mushroom', 'potted_brown_mushroom']),
}
# W — ширина зрубу, D — глибина, h — висота стін
SHAPES = {'small': (5, 5, 3), 'medium': (7, 7, 3), 'large': (9, 9, 4), 'boss': (7, 7, 4)}
TEMPLATES = {'small': ['spruce', 'birch'], 'medium': ['spruce', 'oak', 'birch'], 'large': ['spruce', 'oak'], 'boss': ['swamp']}
BE_BLOCKS = {'furnace', 'barrel', 'smoker', 'brewing_stand', 'campfire', 'soul_campfire', 'lectern'}


def build(kind, style):
    W, D, h = SHAPES[kind]
    s = STYLES[style]
    rnd = random.Random(KINDS.index(kind) * 100 + list(STYLES).index(style))
    X, Z = W + 2, D + 1
    kc = (W + 1) // 2  # верхній шар даху (гребінь) — x = kc
    ridge_y = h + 1 + kc
    cx, hz = 1 + W // 2, (D - 1) // 2
    g = {}

    def put(x, y, z, name, **props):
        if ':' not in name:
            name = 'minecraft:' + name
        g[(x, y, z)] = (name, {kk: str(v).lower() if isinstance(v, bool) else str(v) for kk, v in props.items()})

    def fence(x, y, z, **c):
        put(x, y, z, s['fence'], north=c.get('n', False), south=c.get('s', False), east=c.get('e', False), west=c.get('w', False), waterlogged=False)

    # ---- підлога: обв'язка з колод, усередині дошки; ґанок
    for x in range(1, W + 1):
        for z in range(D):
            edge_x, edge_z = x in (1, W), z in (0, D - 1)
            if edge_x and edge_z:
                put(x, 0, z, s['corner'], axis='y')
            elif edge_z:
                put(x, 0, z, s['sill'], axis='x')
            elif edge_x:
                put(x, 0, z, s['sill'], axis='z')
            else:
                put(x, 0, z, s['planks'])
    p0, p1 = max(1, cx - 2), min(W, cx + 2)
    for x in range(p0, p1 + 1):
        if x in (p0, p1):
            put(x, 0, D, s['sill'], axis='z')
        else:
            put(x, 0, D, s['planks'])
    put(cx, 0, hz, 'mythology_olenchik:hut_heart', facing='south', kind=kind)
    # ---- зруб
    for y in range(1, h + 1):
        log = s['sill'] if y == 1 else s['wall']
        for x in range(1, W + 1):
            for z in range(D):
                if x in (1, W) and z in (0, D - 1):
                    put(x, y, z, s['corner'], axis='y')
                elif z in (0, D - 1):
                    put(x, y, z, log, axis='x')
                elif x in (1, W):
                    put(x, y, z, log, axis='z')
    for z in range(D):  # верхні вінці, на них лягає дах
        put(1, h + 1, z, s['wall'], axis='z')
        put(W, h + 1, z, s['wall'], axis='z')
    for x in range(2, W):
        put(x, h + 1, 0, s['planks'])
        put(x, h + 1, D - 1, s['planks'])
    # ---- двері, підкова над ними зсередини
    put(cx, 1, D - 1, s['door'], half='lower', facing='north', hinge='left', open=False, powered=False)
    put(cx, 2, D - 1, s['door'], half='upper', facing='north', hinge='left', open=False, powered=False)
    put(cx, 3, D - 2, 'mythology_olenchik:horseshoe', facing='north')
    # ---- вікна з віконницями
    wz = [hz] if D <= 7 else [2, D - 3]
    wy = [2] if h <= 3 else [2, 3]
    for z in wz:
        for y in wy:
            for x, outside, face in ((1, 0, 'west'), (W, W + 1, 'east')):
                put(x, y, z, 'glass_pane', north=True, south=True, east=False, west=False, waterlogged=False)
                for dz in (-1, 1):
                    put(outside, y, z + dz, s['shutter'], facing=face, half='bottom', open=True, powered=False, waterlogged=False)
    for y in wy:
        put(cx, y, 0, 'glass_pane', north=False, south=False, east=True, west=True, waterlogged=False)
        if W >= 7:
            for x in (cx - 2, cx + 2):
                put(x, y, D - 1, 'glass_pane', north=False, south=False, east=True, west=True, waterlogged=False)
    # ---- двосхилий дах, гребінь уздовж z, звис над ґанком
    for kk in range(kc):
        y = h + 1 + kk
        for z in range(Z):
            put(kk, y, z, s['roof'], facing='east', half='bottom', shape='straight', waterlogged=False)
            put(X - 1 - kk, y, z, s['roof'], facing='west', half='bottom', shape='straight', waterlogged=False)
        if kk >= 1:
            for x in range(kk + 1, X - 1 - kk):
                put(x, y, 0, s['planks'])
                put(x, y, D - 1, s['planks'])
    for z in range(Z):
        put(kc, ridge_y, z, s['ridge'], type='bottom', waterlogged=False)
    put(cx, h + 2, D - 1, 'glass_pane', north=False, south=False, east=True, west=True, waterlogged=False)  # віконце у фронтоні
    put(cx, h + 2, 0, 'glass_pane', north=False, south=False, east=True, west=True, waterlogged=False)
    # ---- ґанок: стовпчики, поруччя, квіти, ліхтар
    for x in (p0, p1):
        top = h + min(x, X - 1 - x)
        for y in range(1, top + 1):
            fence(x, y, D, w=(y == 1 and x == p1 and x - 1 != cx), e=(y == 1 and x == p0 and x + 1 != cx))
    for x in range(p0 + 1, p1):
        if x != cx:
            fence(x, 1, D, e=x + 1 != cx, w=x - 1 != cx)
            put(x, 2, D, rnd.choice(s['pots']))
    put(cx, ridge_y - 1, D, s['lantern'], hanging=True, waterlogged=False)
    # ---- піч у кутку з комином крізь дах
    put(2, 1, 1, 'furnace', facing='south', lit=False)
    for y in range(2, ridge_y + 2):
        put(2, y, 1, s['chimney'])
    put(2, ridge_y + 2, 1, s['fire'], facing='south', lit=True, signal_fire=False, waterlogged=False)
    # ---- усередині
    put(cx, 1, hz, s['carpet'])
    put(cx, ridge_y - 1, hz, s['lantern'], hanging=True, waterlogged=False)
    put(W - 1, 1, 1, 'barrel', facing='up', open=False)
    put(W - 1, 2, 1, 'candle', candles=3, lit=False, waterlogged=False)
    for z in range(2 if D <= 5 else 3, D - 1):  # лава вздовж лівої стіни
        put(2, 1, z, s['stair'], facing='west', half='bottom', shape='straight', waterlogged=False)
    if kind == 'boss':
        put(W - 1, 1, D - 2, 'water_cauldron', level=3)
    else:
        put(W - 1, 1, D - 2, 'cauldron')
    put(cx + 1 if W > 5 else cx, 3 if h <= 3 else 4, 1, 'mythology_olenchik:towel_black' if style == 'swamp' else 'mythology_olenchik:towel_red', facing='south')
    put(W - 1, h, D - 2, 'cobweb')
    put(2, h, D - 2, 'cobweb')
    if W >= 7:  # стіл, полиця з книгами, верстак / варильна стійка
        put(W - 2, 1, hz, s['fence'], north=False, south=False, east=False, west=False, waterlogged=False)
        put(W - 2, 2, hz, s['plate'], powered=False)
        put(W - 1, 1, hz, s['stair'], facing='east', half='bottom', shape='straight', waterlogged=False)
        if kind == 'boss':
            put(W - 2, 1, 1, 'brewing_stand', has_bottle_0=True, has_bottle_1=False, has_bottle_2=True)
        else:
            put(W - 2, 1, 1, 'crafting_table')
        put(cx, 1, 1, 'bookshelf')
        put(cx, 2, 1, rnd.choice(s['pots']))
    if W >= 9:
        put(W - 1, 1, D - 3, 'loom', facing='west')
        put(cx + 1, 1, 1, 'smoker', facing='south', lit=False)
        put(cx - 1, 1, 1, 'bookshelf')
        put(cx - 1, 2, 1, 'bookshelf')
        put(W - 2, 1, hz + 2, s['fence'], north=False, south=False, east=False, west=False, waterlogged=False)
        put(W - 2, 2, hz + 2, s['plate'], powered=False)
        for x in range(2, W):  # балка-сволок
            put(x, h + 1, hz, s['sill'], axis='x')
    if kind == 'boss':  # болотяна: лози по стінах, павутиння
        for _ in range(18):
            side = rnd.choice(['w', 'e'])
            y = rnd.randint(1, h)
            z = rnd.randint(0, D - 1)
            pos = (0, y, z) if side == 'w' else (X - 1, y, z)
            if pos in g:
                continue
            put(*pos, 'vine', north=False, south=False, east=side == 'w', west=side == 'e', up=False)
        for (x, z) in ((cx - 1, hz + 1), (cx + 1, hz - 1), (3, 2)):
            put(x, h, z, 'cobweb')

    # ---- в коробку
    SY = max(p[1] for p in g) + 1
    for x in range(X):
        for y in range(SY):
            for z in range(Z):
                g.setdefault((x, y, z), ('minecraft:air', {}))
    palette, index, blocks = [], {}, []
    for pos in sorted(g, key=lambda p: (p[1], p[2], p[0])):
        name, props = g[pos]
        key = (name, tuple(sorted(props.items())))
        if key not in index:
            index[key] = len(palette)
            e = {'Name': name}
            if props:
                e['Properties'] = dict(props)
            palette.append(e)
        bl = {'pos': IntList(pos), 'state': index[key]}
        if name.split(':')[1] in BE_BLOCKS:
            bl['nbt'] = {'id': name}
        blocks.append(bl)
    nbt = {'size': IntList([X, SY, Z]), 'entities': [], 'blocks': blocks, 'palette': palette, 'DataVersion': 3465}
    meta = dict(size=(X, SY, Z), heart=(cx, hz), ladder=(0, D + 1 - hz), chimney=(2 - cx, ridge_y + 2, 1 - hz), door=(0, 1, D - hz))
    return nbt, meta


# ---------------------------------------------------------------- іконки предметів
def icon(kind):
    pal = PALETTES['swamp' if kind == 'boss' else 'yellow']
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    P = img.load()
    wood, dark, roof, win = C('#7a5a3a'), C('#4f3a26'), C('#3b2a1e'), C('#e8c860')
    if kind == 'boss':
        wood, dark, roof, win = C('#5a4636'), C('#3a2c22'), C('#2a3324'), C('#7fe0d0')
    top, bottom = {'small': (3, 9), 'medium': (2, 8), 'large': (2, 9), 'boss': (0, 6)}[kind]
    x0, x1 = {'small': (5, 10), 'medium': (4, 11), 'large': (2, 13), 'boss': (4, 11)}[kind]
    for y in range(top + 3, bottom + 1):
        for x in range(x0, x1 + 1):
            P[x, y] = dark if (y - top) % 2 == 0 else wood
    mid = (x0 + x1) // 2
    for i in range(4):
        for x in range(mid - i - 1, mid + i + 2):
            if 0 <= x < 16:
                P[x, top + i] = roof
    P[mid, bottom - 1] = C('#2a1a10')
    P[mid, bottom - 2] = C('#2a1a10')
    if x1 - x0 >= 6:
        P[x0 + 1, top + 5] = win
        P[x1 - 1, top + 5] = win
    sc, cl = C(pal['s'][2]), C(pal['c'][1])
    legs = {'small': [mid], 'medium': [x0 + 1, x1 - 1], 'large': [x0, x0 + 3, x1 - 3, x1], 'boss': [x0 + 1, x1 - 1]}[kind]
    for lx in legs:
        for y in range(bottom + 1, 15):
            P[lx, y] = sc
        P[max(0, lx - 1), 15] = cl
        P[min(15, lx + 1), 15] = cl
    return img


if __name__ == '__main__':
    tdir = os.path.join(A, 'textures/entities')
    os.makedirs(tdir, exist_ok=True)
    for key, m in MODELS.items():
        bones, bx, uv, tw, th = bones_for(m)
        for col in (['swamp'] if key == 'boss' else COLORS):
            leg_texture(bx, uv, tw, th, PALETTES[col]).save(os.path.join(tdir, f'chicken_hut_{key}_{col}.png'))
        open(os.path.join(JAVA, f'client/model/{m["cls"]}.java'), 'w', encoding='utf-8').write(java_model(key, m))
    for old in ('client/model/HutModel.java', 'client/model/HutAnimations.java'):
        if os.path.exists(os.path.join(JAVA, old)):
            os.remove(os.path.join(JAVA, old))
    old_tex = os.path.join(tdir, 'chicken_hut_legs.png')
    if os.path.exists(old_tex):
        os.remove(old_tex)
    idir = os.path.join(A, 'textures/item')
    os.makedirs(idir, exist_ok=True)
    for kind in KINDS:
        icon(kind).save(os.path.join(idir, f'hut_{kind}.png'))

    sdir = os.path.join(RES, 'data/mythology_olenchik/structures')
    old = os.path.join(sdir, 'chicken_hut.nbt')
    if os.path.exists(old):
        os.remove(old)
    metas = {}
    for kind in KINDS:
        for style in TEMPLATES[kind]:
            nbt, meta = build(kind, style)
            save(os.path.join(sdir, f'hut_{kind}_{style}.nbt'), nbt)
            if kind in metas:
                assert metas[kind] == meta, (kind, style)
            metas[kind] = meta

    def arr(vals):
        return '{' + ', '.join('{' + ', '.join(str(int(v)) for v in t) + '}' for t in vals) + '}'

    cells = [leg_cells(MODELS[KIND_MODEL[kd]]) for kd in KINDS]
    cells_src = '{' + ', '.join('{' + ', '.join('{%d, %d, %d}' % c for c in cl) + '}' for cl in cells) + '}'
    templates = '{' + ', '.join('{' + ', '.join('"hut_%s_%s"' % (kd, st) for st in TEMPLATES[kd]) + '}' for kd in KINDS) + '}'
    src = f'''package net.mcreator.mythologyolenchik.hut;

/**
 * Геометрія хат за видом (індекс = HutKind.ordinal(): small, medium, large, boss). ЗГЕНЕРОВАНО скриптом blockbench/hut_gen.py.
 * Усі координати «локальні»: відносно серця хати, двері дивляться на +z.
 */
public final class HutShapes {{
	/** Шаблони структур (mythology_olenchik:...) — стилі одного виду мають однакову форму. */
	public static final String[][] TEMPLATES = {templates};
	/** Розмір шаблону x, y, z. */
	public static final int[][] SIZE = {arr(metas[kd]['size'] for kd in KINDS)};
	/** Де в шаблоні серце (x, z; y = 0). */
	public static final int[][] HEART = {arr(metas[kd]['heart'] for kd in KINDS)};
	/** Драбина з ґанку: x, z відносно серця. */
	public static final int[][] LADDER = {arr(metas[kd]['ladder'] for kd in KINDS)};
	/** Верх комина (звідки летять вогняні кулі). */
	public static final int[][] CHIMNEY = {arr(metas[kd]['chimney'] for kd in KINDS)};
	/** Поріг дверей на ґанку (звідки летить зілля). */
	public static final int[][] DOOR = {arr(metas[kd]['door'] for kd in KINDS)};
	/** Висота ніг стоячи, пікселі моделі (16 = блок). */
	public static final int[] LEG_HEIGHT = {{{', '.join(str(MODELS[KIND_MODEL[kd]]['H']) for kd in KINDS)}}};
	/** Тривалість підйому / присідання, тіки. */
	public static final int[] RISE_TICKS = {{{', '.join(str(round(MODELS[KIND_MODEL[kd]]['rise'] * 20)) for kd in KINDS)}}};
	/** Клітинки, крізь які проходять ноги стоячи (x, y від землі, z). */
	public static final int[][][] LEG_CELLS = {cells_src};

	private HutShapes() {{
	}}
}}
'''
    open(os.path.join(JAVA, 'hut/HutShapes.java'), 'w', encoding='utf-8').write(src)
    print('done', {kd: metas[kd]['size'] for kd in KINDS}, 'boss cells', len(cells[3]))

# іконки предметів перемальовано вручну — накласти їх останніми
import runpy as _rp
_rp.run_path(__import__('os').path.join(__import__('os').path.dirname(__import__('os').path.abspath(__file__)), 'icons_gen.py'), run_name='__main__')
