"""
Генератор баб із хатинок на курячих ніжках (2× текстури, як у відьом млина). Чотири баби; кожна має два вигляди —
бабуся й відьма (одна геометрія, частини g_ видно лише в бабусі, w_ — лише у відьми).

  * src/.../client/model/HutWitchModel.java       — одна модель, чотири шари (геометрія кожної баби своя) + анімації
  * textures/entities/hut_witch_<v>_granny.png    — бабуся (256×256: 2 текселі на одиницю, UV 128×128)
  * textures/entities/hut_witch_<v>_witch.png     — відьма
  * textures/entities/hut_witch_<v>_eyes.png      — очі відьми, що світяться
  * blockbench/witch_preview.png                  — справжній рендер із текстурами (обидва вигляди)

0 — Горпина: низенька, пузата; бабуся в плахті й кептарі, відьма — руда, з ополоником і пласким капелюхом.
1 — Мотря: висока й кощава, довгий ніс; бабуся з ціпком, відьма — чорнокоса, з палицею-черепом і кривою капелюхою.
2 — Параска-травниця: бабуся з кошиком і в намисті; відьма — у моховому каптурі з грибами, сова-очі.
3 — Баба-Яга: найстаріша, зігнута в дугу, горбата; бабуся з ціпком, відьма — сива, з мітлою.

Щелепа (jaw) рухається, коли баба говорить (Talk.mouth); повіки (lid) — кліпання. Запуск:  python witch_gen.py
"""
import math
import os

import numpy as np
from PIL import Image

import hd
from hd import M, Pen, S, rgb

HERE = os.path.dirname(os.path.abspath(__file__))
WS = os.path.dirname(HERE)
JAVA = os.path.join(WS, 'src/main/java/net/mcreator/mythologyolenchik')
TEX = os.path.join(WS, 'src/main/resources/assets/mythology_olenchik/textures/entities')
TW, TH = 128, 128

# tw, td, th — тулуб; lh — ноги (і спідниця); hs, hh, hd — голова; hunch — згорбленість; arm — довжина руки
PARAMS = [
    dict(tw=6.6, td=5.2, th=7.0, lh=7.5, hs=6.4, hh=6.6, hd=6.0, hunch=0.12, arm=7.4),
    dict(tw=4.8, td=3.6, th=9.4, lh=10.5, hs=5.6, hh=7.0, hd=5.4, hunch=0.2, arm=9.6),
    dict(tw=5.4, td=4.2, th=8.0, lh=9.0, hs=6.0, hh=6.4, hd=5.6, hunch=0.3, arm=8.2),
    dict(tw=5.4, td=4.4, th=8.0, lh=8.0, hs=6.0, hh=6.6, hd=5.6, hunch=0.72, arm=8.2),
]
JAW = 1.6


def build(v):
    P = PARAMS[v]
    tw, td, th, lh, hs, hh, hdp, hunch, arm = (P[k] for k in ('tw', 'td', 'th', 'lh', 'hs', 'hh', 'hd', 'hunch', 'arm'))
    m = M()
    bone, cube = m.bone, m.cube

    bone('witch', None, (0, 24, 0))
    lx = max(1.1, tw / 4)
    for side, sx in (('right', -1), ('left', 1)):
        leg = bone(f'{side}_leg', 'witch', (sx * lx, -lh, 0))
        cube(leg, 'leg', -0.9, 0, -0.9, 1.8, lh, 1.8, 'stocking')
        cube(leg, 'shoe', -1.2, lh - 1.6, -2.2, 2.4, 1.6, 3.2, 'shoe')
        toe = bone(f'w_toe_{side}', f'{side}_leg', (0, lh - 1.2, -2.2), (0.5, 0, 0), form='w')
        cube(toe, 'toe', -0.6, -0.4, -1.8, 1.2, 0.9, 1.9, 'shoe')

    skirt = bone('skirt', 'witch', (0, -lh, 0))
    cube(skirt, 'under', -tw / 2 - 0.6, -0.4, -td / 2 - 0.6, tw + 1.2, lh - 1.0, td + 1.2, 'under', tw_=True, deep=1.0)
    cube(skirt, 'skirt', -tw / 2 - 1.1, -0.8, -td / 2 - 1.1, tw + 2.2, lh - 2.2, td + 2.2, 'skirt', tw_=True, deep=2.0, folds=True)
    ap = bone('g_apron', 'skirt', (0, 0, 0), form='g')
    cube(ap, 'apron', -tw / 2 + 0.3, -0.6, -td / 2 - 1.35, tw - 0.6, lh - 2.8, 0.25, 'apron', hem=True)
    rg = bone('w_rags', 'skirt', (0, 0, 0), form='w')
    for i, x in enumerate((-tw / 2 + 0.2, -0.6, tw / 2 - 1.6)):
        cube(rg, f'rag{i}', x, lh - 3.4, -td / 2 - 1.3, 1.4, 2.4 + (i % 2), 0.2, 'rag', tw_=True, deep=1.2)

    body = bone('body', 'witch', (0, -lh, 0), (hunch, 0, 0))
    cube(body, 'torso', -tw / 2, -th, -td / 2, tw, th, td, 'torso', laces=True)
    cube(body, 'belt', -tw / 2, -1.6, -td / 2, tw, 1.2, td, 'belt', inflate=0.22)
    if v == 0:
        cube(body, 'belly', -tw / 2 + 0.8, -th + 3, -td / 2 - 1, tw - 1.6, 3.6, 1, 'torso')
    if v == 3:
        cube(body, 'hump', -tw / 2 + 0.8, -th, td / 2, tw - 1.6, th - 3, 2.2, 'torso')
    kp = bone('g_keptar', 'body', (0, 0, 0), form='g')
    if v in (0, 2):
        cube(kp, 'keptar', -tw / 2, -th + 0.4, -td / 2, tw, th - 1.8, td, 'keptar', inflate=0.32, trimmed=True)
    bd = bone('g_beads', 'body', (0, -th, -td / 2), form='g')
    cube(bd, 'beads', -tw / 2 + 0.6, 0.4, -0.5, tw - 1.2, 1.2, 0.6, 'beads', inflate=0.1)
    if v in (1, 3):
        sh = bone('g_shawl', 'body', (0, -th, 0), form='g')
        cube(sh, 'shawl', -tw / 2, -0.2, -td / 2, tw, 3.6, td, 'shawl', inflate=0.55, fringe=True)
    ws = bone('w_shawl', 'body', (0, -th, 0), form='w')
    cube(ws, 'shawl', -tw / 2, -0.3, -td / 2, tw, 3.2, td, 'shawl', inflate=0.5, tw_=True, deep=1.4)
    if v in (1, 3):
        ck = bone('w_cloak', 'body', (0, -th, td / 2 + (2.2 if v == 3 else 0.2)), (-hunch * 0.75, 0, 0), form='w')
        cube(ck, 'cloak', -tw / 2 - 1, 0, 0, tw + 2, th + lh - 2, 1, 'cloak', tw_=True, deep=2.4)
    if v == 2:
        hb = bone('w_herbs', 'body', (0, -1.2, -td / 2), form='w')
        cube(hb, 'herb_a', -tw / 2, 0, -1, 1.6, 4, 1, 'herb', tw_=True, deep=1.0)
        cube(hb, 'herb_b', tw / 2 - 1.6, 0, -1, 1.6, 3, 1, 'herb', tw_=True, deep=1.0)
        cube(hb, 'pouch', -0.9, -0.4, -1.4, 1.8, 2.0, 1.2, 'leather')

    # голова: верх із лицем, щелепа окремо (говорить), повіки (кліпає)
    head = bone('head', 'body', (0, -th, -0.8 if v == 3 else 0), (-hunch * 0.85, 0, 0))
    cube(head, 'head', -hs / 2, -hh, -hdp / 2, hs, hh - JAW, hdp, 'skin', face=True, mouth_up=True)
    jaw = bone('jaw', 'head', (0, -JAW, hdp * 0.3))
    cube(jaw, 'jaw', -hs / 2 + 0.35, 0.02, -hdp * 0.8 + 0.12, hs - 0.7, JAW, hdp * 0.8 - 0.2, 'skin', mouth_low=True)
    cube(jaw, 'chin', -0.8, 0.7, -hdp * 0.8 - 0.25, 1.6, 1.2, 0.8, 'skin', wart=v != 1)
    gk = bone('g_knot', 'jaw', (0, JAW, -hdp * 0.8 + 0.4), form='g')
    cube(gk, 'knot', -1, -0.2, -0.6, 2, 1, 1.4, 'kerchief')
    cube(gk, 'tail_a', -1.4, 0.6, -0.4, 1, 1.6, 0.4, 'kerchief')
    cube(gk, 'tail_b', 0.4, 0.6, -0.4, 1, 1.4, 0.4, 'kerchief')
    lid = bone('lid', 'head', (0, -hh + eye_y(v) - 0.7, -hdp / 2))
    for i, s in enumerate((-1, 1)):
        cx = s * hs * 0.21
        cube(lid, f'lid{i}', cx - 0.75, 0, -0.14, 1.5, 1.4, 0.12, 'skin', lash=True)

    gn = bone('g_nose', 'head', (0, -hh * 0.45, -hdp / 2), form='g')
    cube(gn, 'nose', -0.6, -0.8, -1.1, 1.2, 1.8, 1.1, 'skin')
    wn = bone('w_nose', 'head', (0, -hh * 0.47, -hdp / 2), (0.3, 0, 0), form='w')
    if v == 0:  # картопля з бородавкою
        cube(wn, 'nose', -1, -1, -2, 2, 2, 2, 'skin')
        cube(wn, 'wart', 0.4, -1.5, -1.8, 0.9, 0.9, 0.9, 'wart')
    elif v == 1:  # довжелезний
        cube(wn, 'nose', -0.55, -0.55, -5, 1.1, 1.1, 5, 'skin')
        cube(wn, 'tip', -0.5, 0.45, -5, 1, 1.1, 1, 'skin')
    elif v == 2:  # гострий, як у сови дзьоб
        cube(wn, 'nose', -0.6, -0.6, -3, 1.2, 1.2, 3, 'skin')
        cube(wn, 'hook', -0.45, 0.5, -3, 0.9, 1, 0.9, 'skin')
    else:  # гачкуватий, з крапелькою
        cube(wn, 'nose', -0.9, -1, -4, 1.8, 1.8, 4, 'skin')
        cube(wn, 'hook', -0.5, 0.7, -4, 1, 1.8, 1, 'skin')
        cube(wn, 'wart', -1.2, -0.4, -2.5, 0.7, 0.7, 0.7, 'wart')

    hair = bone('w_hair', 'head', (0, 0, 0), form='w')
    if v == 0:  # руді кужелі з боків
        for sx in (-1, 1):
            cube(hair, f'puff_{sx}', (-hs / 2 - 1.6) if sx < 0 else (hs / 2 - 0.4), -hh + 1, -hdp / 2 + 1, 2, 5, hdp - 1, 'hair', tw_=True, deep=1.2)
        cube(hair, 'back', -hs / 2, -hh + 1, hdp / 2 - 0.4, hs, hh + 1, 1.2, 'hair', tw_=True, deep=1.6)
    elif v == 1:  # довге чорне до пояса
        cube(hair, 'back', -hs / 2 - 0.3, -hh, hdp / 2 - 0.3, hs + 0.6, hh + 9, 1.2, 'hair', tw_=True, deep=2.4)
        for sx in (-1, 1):
            cube(hair, f'side_{sx}', (-hs / 2 - 1) if sx < 0 else hs / 2, -hh + 1, -1.4, 1, hh + 4, 2.6, 'hair', tw_=True, deep=2.0)
    elif v == 2:  # біле, кудлате, лізе з-під каптура
        for sx in (-1, 1):
            cube(hair, f'tuft_{sx}', (-hs / 2) if sx < 0 else (hs / 2 - 2), -hh, -hdp / 2 - 1, 2, 2, 1, 'hair')
            cube(hair, f'side_{sx}', (-hs / 2 - 2) if sx < 0 else (hs / 2 + 1), -3.4, -hdp / 2, 1, 4.4, 3, 'hair', tw_=True, deep=1.6)
    else:  # сиві пасма
        cube(hair, 'back', -hs / 2 - 0.3, -hh + 1, hdp / 2 - 0.3, hs + 0.6, hh + 6, 1.2, 'hair', tw_=True, deep=2.4)
        for sx in (-1, 1):
            x = (-hs / 2 - 1) if sx < 0 else hs / 2
            cube(hair, f'front_{sx}', x, -hh + 2, -hdp / 2 + 0.8, 1, hh + 4, 2, 'hair', tw_=True, deep=2.0)
            cube(hair, f'mid_{sx}', x, -hh + 2, 0.6, 1, hh + 2, 2, 'hair', tw_=True, deep=1.6)

    if v in (0, 1, 3):
        hat = bone('w_hat', 'head', (0, -hh + 0.8, 0), (-0.1, 0, 0.06 if v == 0 else 0), form='w')
        if v == 0:  # широка, приплюснута
            cube(hat, 'brim', -hs / 2 - 3.5, -0.8, -hs / 2 - 3.5, hs + 7, 0.8, hs + 7, 'hat')
            cube(hat, 'c1', -3.4, -3, -3.4, 6.8, 2.2, 6.8, 'hat')
            cube(hat, 'band', -3.55, -1.9, -3.55, 7.1, 1, 7.1, 'hatband')
            cube(hat, 'buckle', -0.9, -2.1, -3.8, 1.8, 1.4, 0.3, 'buckle')
            cube(hat, 'c2', -2.4, -5, -2.4, 4.8, 2, 4.8, 'hat')
            tip = bone('hat_tip', 'w_hat', (0, -5, 0), (0.1, 0, 0.35))
            cube(tip, 'tip', -1.5, -2, -1.5, 3, 2, 3, 'hat')
        elif v == 1:  # висока, крива
            cube(hat, 'brim', -5, -0.8, -5, 10, 0.8, 10, 'hat')
            cube(hat, 'c1', -3, -5, -3, 6, 4.2, 6, 'hat')
            cube(hat, 'band', -3.15, -2, -3.15, 6.3, 1, 6.3, 'hatband')
            cube(hat, 'c2', -2, -9, -2, 4, 4, 4, 'hat')
            t1 = bone('hat_tip', 'w_hat', (0, -9, 0), (-0.25, 0, -0.15))
            cube(t1, 'tip', -1.5, -4, -1.5, 3, 4, 3, 'hat')
            t2 = bone('hat_tip2', 'hat_tip', (0, -4, 0), (-0.35, 0, 0.1))
            cube(t2, 'tip', -1, -4, -1, 2, 4, 2, 'hat')
            t3 = bone('hat_tip3', 'hat_tip2', (0, -4, 0), (-0.5, 0, 0))
            cube(t3, 'tip', -0.5, -3, -0.5, 1, 3, 1, 'hat')
        else:  # із заломленим кінчиком і латками
            cube(hat, 'brim', -hs / 2 - 3, -0.8, -hs / 2 - 3, hs + 6, 0.8, hs + 6, 'hat')
            cube(hat, 'c1', -3, -4, -3, 6, 3.2, 6, 'hat')
            cube(hat, 'band', -3.15, -2, -3.15, 6.3, 1, 6.3, 'hatband')
            cube(hat, 'c2', -2, -7, -2, 4, 3, 4, 'hat')
            t1 = bone('hat_tip', 'w_hat', (0, -7, 0), (-0.5, 0, 0.2))
            cube(t1, 'tip', -1, -3, -1, 2, 3, 2, 'hat')
            t2 = bone('hat_tip2', 'hat_tip', (0, -3, 0), (-0.9, 0, 0))
            cube(t2, 'tip', -0.5, -3, -0.5, 1, 3, 1, 'hat')
    if v == 2:
        hood = bone('w_hood', 'head', (0, 0, 0), form='w')
        cube(hood, 'top', -hs / 2 - 1, -hh - 1, -hdp / 2 - 0.5, hs + 2, 1, hdp + 1, 'hood')
        for sx in (-1, 1):
            cube(hood, f'side_{sx}', (-hs / 2 - 1) if sx < 0 else hs / 2, -hh, -hdp / 2 - 0.5, 1, hh + 1, hdp + 1, 'hood', tw_=True, deep=1.2)
        cube(hood, 'back', -hs / 2, -hh, hdp / 2, hs, hh + 1, 1, 'hood')
        cube(hood, 'point', -1, -hh + 1, hdp / 2 + 1, 2, 2, 2, 'hood')
        cube(hood, 'cap_a', 0.5, -hh - 3, -1, 2, 1, 2, 'mushroom')
        cube(hood, 'stem_a', 1, -hh - 2, -0.5, 1, 1, 1, 'bone')
        cube(hood, 'cap_b', -3, -hh - 2, 1, 1.4, 1, 1.4, 'mushroom')
        cube(hood, 'cap_c', -hs / 2 - 2, -hh + 2, 0, 1, 1, 2, 'mushroom')
        cube(hood, 'moss', -hs / 2 - 1, -hh - 1.4, -hdp / 2 + 1, hs + 2, 0.4, 2, 'herb')
    # хустка бабусі: верх, чоло, боки, потилиця й ріжок
    kf = bone('g_kerchief', 'head', (0, 0, 0), form='g')
    cube(kf, 'top', -hs / 2, -hh - 0.8, -hdp / 2, hs, 1, hdp, 'kerchief', inflate=0.3)
    cube(kf, 'band', -hs / 2, -hh, -hdp / 2 - 0.45, hs, 1.1, 1, 'kerchief', inflate=0.1)
    for sx in (-1, 1):
        cube(kf, f'side_{sx}', (-hs / 2 - 0.9) if sx < 0 else hs / 2 - 0.1, -hh, -hdp / 2, 1, hh - 0.6, hdp, 'kerchief')
    cube(kf, 'back', -hs / 2, -hh, hdp / 2 - 0.1, hs, hh - 0.4, 1, 'kerchief')
    flap = bone('kerchief_flap', 'g_kerchief', (0, -1.2, hdp / 2 + 0.9), (0.35, 0, 0))
    cube(flap, 'flap', -2, -1, 0, 4, 3.4, 0.6, 'kerchief', fringe=True)

    for side, sx in (('right', -1), ('left', 1)):
        a = bone(f'{side}_arm', 'body', (sx * (tw / 2 + 0.9), -th + 1, 0), (-hunch * 0.6 - 0.15, 0, -sx * 0.08))
        cube(a, 'arm', -0.9, -1, -0.9, 1.8, arm, 1.8, 'sleeve', hand=True, hand_len=1.8, cuff='cuffm', cuff_at=arm - 3.4, cuff_h=0.8, fingers=True)
    arm_world = 0.4 * hunch - 0.15
    hand_h = lh + (th - 1) * math.cos(hunch) - (arm - 2) * math.cos(arm_world)
    L = max(4, round(hand_h))
    straight = (-arm_world, 0, 0)
    if v == 0:
        ld = bone('w_ladle', 'right_arm', (0, arm - 2, -0.5), (-1.2, 0, 0), form='w')
        cube(ld, 'stick', -0.5, -1, -0.5, 1, 8, 1, 'wood')
        cube(ld, 'bowl', -1.5, 7, -1.5, 3, 2, 3, 'wood_dark')
        sp = bone('g_spindle', 'left_arm', (0, arm - 2, -0.5), (-0.9, 0, 0), form='g')
        cube(sp, 'stick', -0.3, -2, -0.3, 0.6, 6, 0.6, 'wood')
        cube(sp, 'yarn', -0.8, 0.5, -0.8, 1.6, 2, 1.6, 'yarn')
    if v in (1, 3):
        cn = bone('g_cane', 'right_arm', (0, arm - 2, -0.5), straight, form='g')
        cube(cn, 'stick', -0.5, 0, -0.5, 1, L, 1, 'wood')
        cube(cn, 'handle', -0.5, -1, -0.5, 3, 1, 1, 'wood')
    if v == 1:
        st = bone('w_staff', 'right_arm', (0, arm - 2, -0.5), straight, form='w')
        cube(st, 'stick', -0.5, -10, -0.5, 1, L + 10, 1, 'wood_dark')
        cube(st, 'skull', -1.5, -13, -1.5, 3, 3, 3, 'bone', skull=True)
        cube(st, 'jaw', -1.2, -10.2, -1.6, 2.4, 0.8, 2, 'bone')
    if v == 2:
        bk = bone('g_basket', 'left_arm', (0, arm - 2, -0.5), straight, form='g')
        cube(bk, 'basket', -2, 1, -2, 4, 3, 4, 'basket')
        cube(bk, 'handle', -0.5, -1, -2, 1, 2, 4, 'basket')
        cube(bk, 'herbs', -1.6, 0.4, -1.6, 3.2, 0.8, 3.2, 'herb')
    if v == 3:
        br = bone('w_broom', 'right_arm', (0, arm - 2, -0.5), (straight[0] - 0.15, 0, 0), form='w')
        cube(br, 'stick', -0.5, -8, -0.5, 1, L + 3, 1, 'wood')
        cube(br, 'bind', -1, L - 5.6, -1, 2, 0.8, 2, 'rope')
        cube(br, 'bristles', -1.5, L - 5, -1.5, 3, 6, 3, 'straw', tw_=True, deep=1.4)
    return m.B


def eye_y(v):
    """Висота очей від верху голови (одиниці)."""
    return PARAMS[v]['hh'] * 0.5


# ---------------------------------------------------------------- палітри
COMMON = dict(wood=('#8c6438', 'wood'), wood_dark=('#5a3c23', 'wood'), bone=('#e6dcc0', 'horn'), basket=('#b08a4a', 'weave'),
              straw=dict(base='#b08a4a', kind='straw', tip='#d8b870'), rope=('#a88a4a', 'weave'), leather=('#5a3a22', 'leather'),
              buckle=('#d0b040', 'metal'), wart='#5a6e3c', yarn=('#e8e0c8', 'weave'), mushroom=('#c83a2a', 'polka', '#f0e8d0'),
              herb=dict(base='#5a8c3c', kind='hair', tip='#8ab060'), shoe=('#2a1a12', 'leather'), stocking=('#3a2e28', 'cloth'))

GRANNY = [
    dict(skin=('#e8b89a', 'skin', '#e0907c'), kerchief=('#b0302a', 'flowers', '#f0d060', '#3a6a3a'), torso=('#ece6d6', 'embroidery', '#b02a20', '#202020'),
         sleeve=('#ece6d6', 'embroidery', '#b02a20', '#202020'), cuffm=('#b02a20', 'embroidery', '#202020', '#f0d060'), keptar=('#7a4a2a', 'trim', '#e8dcc0', '#b02a20'),
         skirt=('#2a4a7a', 'stripes', '#c8a040'), under=('#e8e2d0', 'cloth'), apron=('#e8e2d0', 'embroidery', '#b02a20', '#3a3a8a'),
         belt=('#b02a20', 'stripes', '#e0c040'), beads=('#c8302a', 'polka', '#f0d0a0'), hair=dict(base='#c8c4bc', kind='hair', tip='#ecebe6'),
         shawl=('#b0302a', 'flowers', '#f0d060'), shoe=('#4a2a18', 'leather')),
    dict(skin=('#e1beaa', 'skin', '#d89a8a'), kerchief=('#5a3c2d', 'flowers', '#d2b464', '#a03030'), torso=('#e6e0d0', 'embroidery', '#202020', '#a02020'),
         sleeve=('#e6e0d0', 'embroidery', '#202020', '#a02020'), cuffm=('#202020', 'embroidery', '#a02020', '#d2b464'), shawl=('#78787d', 'check', '#5a5a60'),
         skirt=('#5f5f64', 'stripes', '#3c3c41'), under=('#d8d2c2', 'cloth'), apron=('#c8beaa', 'trim', '#8a8070', '#e0d8c8'), belt=('#3c3c41', 'stripes', '#a02020'),
         beads=('#a8a090', 'polka', '#d8d0c0'), hair=dict(base='#bcbab4', kind='hair', tip='#e0dfda'), keptar=('#5a3c2d', 'cloth')),
    dict(skin=('#dcaa8c', 'skin', '#d48a70'), kerchief=('#e1be50', 'polka', '#c86428'), shawl=('#467838', 'flowers', '#e6d250', '#c83a3a'),
         torso=('#ece4d0', 'embroidery', '#2a6a2a', '#c83a2a'), sleeve=('#ece4d0', 'embroidery', '#2a6a2a', '#c83a2a'), cuffm=('#2a6a2a', 'embroidery', '#c83a2a', '#e6d250'),
         keptar=('#3a5a2a', 'trim', '#e0d8b0', '#c83a2a'), skirt=('#825a37', 'check', '#5a3a20'), under=('#ece4d0', 'cloth'),
         apron=('#f0e8d0', 'embroidery', '#2a6a2a', '#d0a030'), belt=('#2a6a2a', 'stripes', '#e6d250'), beads=('#d84030', 'polka', '#f0e0a0'),
         hair=dict(base='#d4d0c8', kind='hair', tip='#f0eee8')),
    dict(skin=('#d2a58c', 'skin', '#c8887a'), kerchief=('#231e23', 'embroidery', '#b4282d', '#e0c040'), shawl=('#6e4632', 'flowers', '#b4823c', '#c83a2a'),
         torso=('#e0dacc', 'embroidery', '#202020', '#b4282d'), sleeve=('#e0dacc', 'embroidery', '#202020', '#b4282d'), cuffm=('#202020', 'embroidery', '#b4282d', '#e0c040'),
         skirt=('#3c373c', 'stripes', '#28232a'), under=('#d0cabc', 'cloth'), apron=('#d8d0bc', 'embroidery', '#202020', '#b4282d'),
         belt=('#b4282d', 'stripes', '#202020'), beads=('#e0c040', 'polka', '#8a6a20'), hair=dict(base='#bebebe', kind='hair', tip='#e8e8e8'),
         keptar=('#3c373c', 'cloth')),
]
WITCH = [
    dict(skin=('#a8b48a', 'skin', '#8a9a6a'), hair=dict(base='#c0501e', kind='hair', tip='#e88a3a'), torso=('#5a2028', 'patches'),
         sleeve=('#5a2028', 'patches'), cuffm=('#3a1418', 'cloth'), skirt=('#642323', 'patches'), under=('#3a2a2a', 'stripes', '#6a2a2a'),
         rag=('#5a3a2a', 'patches'), belt=('#2a1a14', 'leather'), shawl=('#4a2a3a', 'patches'), hat=('#3a1a1a', 'patches'), hatband=('#c8a040', 'cloth'),
         stocking=('#3a2a2a', 'stripes', '#6a2a2a'), shoe=('#1e1414', 'leather')),
    dict(skin=('#b8c0a8', 'skin', '#9aa090'), hair=dict(base='#18161c', kind='hair', tip='#3a3448'), torso=('#1e2a24', 'patches'), sleeve=('#1e2a24', 'patches'),
         cuffm=('#141c18', 'cloth'), skirt=('#1a2420', 'patches'), under=('#2a2a30', 'stripes', '#4a2a5a'), rag=('#24302a', 'patches'), belt=('#141418', 'leather'),
         shawl=('#2a1e30', 'patches'), cloak=('#141c18', 'patches'), hat=('#141418', 'patches'), hatband=('#5a2a6a', 'cloth'),
         stocking=('#24202a', 'stripes', '#4a2a5a'), shoe=('#100c10', 'leather')),
    dict(skin=('#9a9a70', 'skin', '#7a8a50'), hair=dict(base='#e0ddd0', kind='hair', tip='#f8f6ee'), torso=('#504b2d', 'patches'), sleeve=('#504b2d', 'patches'),
         cuffm=('#3a3620', 'cloth'), skirt=('#46412a', 'patches'), under=('#3a3a24', 'stripes', '#5a6a2a'), rag=('#3e5a2c', 'patches'), belt=('#3a2a18', 'leather'),
         shawl=('#3e5a2c', 'patches'), hood=('#3e5a2c', 'patches'), stocking=('#3a3424', 'stripes', '#5a6a2a'), shoe=('#2a2014', 'leather')),
    dict(skin=('#a8a090', 'skin', '#8a8070'), hair=dict(base='#a8a8a8', kind='hair', tip='#dcdcdc'), torso=('#503273', 'patches'), sleeve=('#503273', 'patches'),
         cuffm=('#3a2454', 'cloth'), skirt=('#462d64', 'patches'), under=('#2d2832', 'stripes', '#5a2a5a'), rag=('#3a2a4a', 'patches'), belt=('#1c141c', 'leather'),
         shawl=('#2a2030', 'patches'), cloak=('#2a2030', 'patches'), hat=('#2a1e3a', 'patches'), hatband=('#6a2a6a', 'cloth'),
         stocking=('#2d2832', 'stripes', '#5a2a5a'), shoe=('#141014', 'leather')),
]
IRIS_G = [(110, 70, 30), (90, 110, 140), (70, 120, 60), (60, 50, 40)]
IRIS_W = [(240, 200, 40), (120, 230, 90), (250, 160, 40), (230, 60, 50)]
MOUTH, TONGUE, TOOTH = (46, 16, 20), (168, 70, 76), (232, 224, 196)


def pal_of(v, form):
    p = dict(COMMON)
    p.update(GRANNY[v])
    if form == 'w':
        p.update(WITCH[v])
    p.setdefault('hood', ('#3e5a2c', 'patches'))
    p.setdefault('cloak', ('#2a2030', 'patches'))
    p.setdefault('rag', ('#3a2a2a', 'patches'))
    p.setdefault('hat', ('#2a1e3a', 'patches'))
    p.setdefault('hatband', ('#6a2a6a', 'cloth'))
    return p


def blush(p, cx, cy, rx, ry, c, k=0.35):
    c = rgb(c)
    for Y in range(p.y0, p.y0 + p.h):
        for X in range(p.x0, p.x0 + p.w):
            u = (X + 0.5 - p.x0) / S - cx
            v = (Y + 0.5 - p.y0) / S - cy
            d = (u / rx) ** 2 + (v / ry) ** 2
            if d <= 1:
                a = k * (1 - d)
                p.img[Y, X, :3] = p.img[Y, X, :3] * (1 - a) + np.array(c) * a


def draw(img, glow, c, face, rect, rnd, v, form, pal):
    fl = c['flags']
    w, h, d = c['s']
    p = Pen(img, rect)
    g = Pen(glow, rect)
    skin = rgb(pal['skin'][0])
    dark = tuple(int(x * 0.62) for x in skin)
    mid = tuple(int(x * 0.8) for x in skin)
    if fl.get('face') and face == 'north':
        ey = eye_y(v) - 0.2
        ex = w * 0.21
        if form == 'g':
            ir = IRIS_G[v]
            for s in (-1, 1):
                x = w / 2 + s * ex
                p.eye(x, ey, 0.62, ir, look=(0.1 * -s, 0.1))
                # добрі зморшки-«гусячі лапки» й сиві брови дугою
                p.line(x + s * 0.9, ey - 0.1, x + s * 1.3, ey - 0.4, mid)
                p.line(x + s * 0.9, ey + 0.2, x + s * 1.3, ey + 0.4, mid)
                p.line(x - 0.7, ey - 0.95, x + 0.7, ey - 1.0 - 0.15 * s, (150, 140, 130))
                blush(p, x + s * 0.2, h - 1.1, 1.0, 0.65, (230, 110, 100), 0.5)
            # сиве волосся з-під хустки, на чолі — зморшки
            hair = rgb(pal['hair']['base'])
            p.rect(0, 0, w, 0.5, hair)
            for i in range(0, int(w * S), 3):
                p.tex(i, 1, hair)
            for i in range(2):
                p.line(1.6, 1.2 + i * 0.35, w - 1.6, 1.25 + i * 0.35, mid)
            # носогубні складки й верхня губа
            p.line(w / 2 - 1.2, h - 1.4, w / 2 - 1.4, h - 0.4, mid)
            p.line(w / 2 + 1.2, h - 1.4, w / 2 + 1.4, h - 0.4, mid)
            p.line(w / 2 - 1.0, h - 0.15, w / 2 + 1.0, h - 0.15, (170, 90, 86), width=1)
        else:
            ir = IRIS_W[v]
            for s in (-1, 1):
                x = w / 2 + s * ex
                blush(p, x, ey, 1.2, 0.9, (40, 30, 40), 0.3)  # запалі очниці
                p.eye(x, ey, 0.78, ir, pupil=(20, 10, 10), white=(236, 228, 170), look=(0.25 * -s, 0), glow=g)
                p.line(x - s * 1.0, ey - 1.3, x + s * 0.8, ey - 0.75, (40, 34, 40), width=2)  # насуплені брови
                p.line(x + s * 1.0, ey + 0.3, x + s * 1.4, ey + 0.9, dark)
            for i in range(3):
                p.line(1.0, 0.6 + i * 0.4, w - 1.0, 0.7 + i * 0.4, dark)
            blush(p, 1.0, h - 1.2, 0.9, 1.0, (40, 50, 30), 0.35)  # запалі щоки
            blush(p, w - 1.0, h - 1.2, 0.9, 1.0, (40, 50, 30), 0.35)
            p.ellipse(w / 2 + 1.6, h - 1.4, 0.28, 0.28, rgb(COMMON['wart']))
            p.line(w / 2 - 1.3, h - 0.15, w / 2 + 1.3, h - 0.15, (60, 30, 40), width=1)
    # рот: на голові — верхні зуби й піднебіння, на щелепі — язик, нижні зуби, губа
    if fl.get('mouth_up'):
        if face == 'bottom':
            p.rect(0, d * 0.3, w, d * 0.7, MOUTH)
        elif face == 'north':
            n = 5
            for i in range(n):
                x = w / 2 - 1.2 + i * 0.5
                if form == 'g' and i in (1, 3):
                    continue  # у бабусі зубів небагато
                fang = form == 'w' and i in (0, n - 1)
                p.rect(x + 0.05, h - (0.75 if fang else 0.4), 0.4, 0.75 if fang else 0.4, TOOTH)
    if fl.get('mouth_low'):
        if face == 'top':
            p.rect(0, 0, w, d, MOUTH)
            p.ellipse(w / 2, d * 0.55, w * 0.3, d * 0.3, TONGUE)
        elif face == 'north':
            p.line(w / 2 - 1.0, 0.25, w / 2 + 1.0, 0.25, (150, 80, 80) if form == 'g' else (70, 40, 50))
            if form == 'w':
                for x in (w / 2 - 0.9, w / 2 + 0.5):
                    p.rect(x, 0, 0.4, 0.55, TOOTH)
            p.line(1.0, h - 0.2, w - 1.0, h - 0.2, mid)
    if fl.get('wart') and face == 'north' and form == 'w':
        p.ellipse(w * 0.7, h * 0.5, 0.25, 0.25, rgb(COMMON['wart']))
    if fl.get('lash') and face == 'north':
        p.line(0, h - 0.15, w, h - 0.15, (40, 30, 30), width=1)
    if fl.get('laces') and face == 'north' and form == 'w':
        for i in range(4):
            y = 1.4 + i * 1.3
            p.line(w / 2 - 0.7, y, w / 2 + 0.7, y + 0.7, (190, 180, 150))
            p.line(w / 2 + 0.7, y, w / 2 - 0.7, y + 0.7, (190, 180, 150))
    if fl.get('laces') and face == 'north' and form == 'g':
        # пазуха сорочки: вишита манишка й розріз
        p.rect(w / 2 - 1.0, 0, 2.0, 2.6, rgb(pal['torso'][0]))
        for i in range(5):
            p.put(w / 2 - 0.8 + i * 0.4, 0.4, rgb(pal['torso'][2]))
            p.put(w / 2 - 0.8 + i * 0.4, 2.2, rgb(pal['torso'][2]))
        p.line(w / 2, 0, w / 2, 2.4, (120, 110, 100))
    if fl.get('hem') and face == 'north':
        # вишитий низ фартуха: ромби
        acc = rgb(pal['apron'][2]) if len(pal['apron']) > 2 else (160, 40, 30)
        for i in range(int(w / 0.8)):
            x = 0.4 + i * 0.8
            p.put(x, h - 1.2, acc)
            p.put(x - 0.25, h - 0.95, acc)
            p.put(x + 0.25, h - 0.95, acc)
            p.put(x, h - 0.7, acc)
    if fl.get('trimmed') and face in ('north', 'south'):
        # хутряна облямівка кептаря
        for y in np.arange(0, h, 0.5):
            p.put(0.1, y, (236, 226, 204))
            p.put(w - 0.4, y, (236, 226, 204))
        if face == 'north':
            p.rect(w / 2 - 0.9, 0, 1.8, h, (0, 0, 0), a=0)  # кептар розхристаний — посередині видно сорочку
    if fl.get('fringe') and face not in ('top', 'bottom'):
        X0, Y0, W_, H_ = rect
        for x in range(0, W_, 2):
            img[Y0 + max(0, H_ - 2):Y0 + H_, X0 + x, 3] = 0
    if fl.get('folds') and face not in ('top', 'bottom'):
        ww = d if face in ('west', 'east') else w
        for i in range(1, int(ww / 1.4) + 1):
            p.shade(i * 1.4 - 0.25, 0, 0.5, h, 0.86)
    if fl.get('fingers') and face not in ('top', 'bottom'):
        ww = d if face in ('west', 'east') else w
        X0, Y0, W_, H_ = rect
        hh_ = int(round(1.8 * S))
        for i in range(1, 3):
            x = int(round(i * ww / 3 * S))
            img[Y0 + H_ - hh_ // 2:Y0 + H_, X0 + max(0, x - 1):X0 + x, :3] *= 0.7
        if form == 'w':  # довгі темні нігті
            img[Y0 + H_ - 1:Y0 + H_, X0:X0 + W_, :3] = (40, 34, 30)
    if fl.get('skull') and face == 'north':
        p.ellipse(w * 0.3, h * 0.45, 0.35, 0.4, (30, 20, 20))
        p.ellipse(w * 0.7, h * 0.45, 0.35, 0.4, (30, 20, 20))
        g.ellipse(w * 0.3, h * 0.45, 0.2, 0.2, (120, 240, 90))
        g.ellipse(w * 0.7, h * 0.45, 0.2, 0.2, (120, 240, 90))


def texture(bones, v, form):
    pal = pal_of(v, form)
    for b in bones:
        for c in b['cubes']:
            fl = c['flags']
            fl['tatter'] = form == 'w' and fl.get('tw_', False)
    glow = np.zeros((TH * S, TW * S, 4), dtype=np.float32)
    extra = lambda img, c, face, rect, rnd: draw(img, glow, c, face, rect, rnd, v, form, pal)  # noqa: E731
    img = hd.texture(bones, pal, TW, TH, 50 + v * 13 + (7 if form == 'w' else 0), extra=extra)
    return img, Image.fromarray(glow.astype(np.uint8), 'RGBA')


# ---------------------------------------------------------------- Java
def path_of(bones, name):
    by = {b['name']: b for b in bones}
    p = []
    while name is not None:
        p.append(name)
        name = by[name]['parent']
    return list(reversed(p))


def java_paths(all_bones, form):
    rows = []
    for bones in all_bones:
        by = {b['name']: b for b in bones}
        ps = [path_of(bones, b['name']) for b in bones if b['form'] == form and (b['parent'] is None or by[b['parent']]['form'] != form)]
        rows.append('{' + ', '.join('{' + ', '.join(f'"{s}"' for s in p) + '}' for p in ps) + '}')
    return '{' + ', '.join(rows) + '}'


def java_model(all_bones):
    layers = '\n\n'.join(hd.java_layer(v, b, TW, TH) for v, b in enumerate(all_bones))
    return f'''package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HierarchicalModel;

import net.mcreator.mythologyolenchik.hut.HutWitchEntity;
import net.mcreator.mythologyolenchik.talk.Talk;

/** Відьми з хатинок (4 баби, кожна — бабуся / відьма). ЗГЕНЕРОВАНО скриптом blockbench/witch_gen.py — правте скрипт. */
public class HutWitchModel extends HierarchicalModel<HutWitchEntity> {{
	public static final ModelLayerLocation[] LAYERS = {{new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "hut_witch_0"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "hut_witch_1"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "hut_witch_2"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "hut_witch_3"), "main")}};
	private static final String[][][] WITCH_PARTS = {java_paths(all_bones, 'w')};
	private static final String[][][] GRANNY_PARTS = {java_paths(all_bones, 'g')};

	private final ModelPart root, witch, body, head, jaw, lid, skirt, rightArm, leftArm, rightLeg, leftLeg;
	private final ModelPart[] wParts, gParts;

	public HutWitchModel(ModelPart root, int variant) {{
		this.root = root;
		this.witch = root.getChild("witch");
		this.body = witch.getChild("body");
		this.head = body.getChild("head");
		this.jaw = head.getChild("jaw");
		this.lid = head.getChild("lid");
		this.skirt = witch.getChild("skirt");
		this.rightArm = body.getChild("right_arm");
		this.leftArm = body.getChild("left_arm");
		this.rightLeg = witch.getChild("right_leg");
		this.leftLeg = witch.getChild("left_leg");
		this.wParts = parts(root, WITCH_PARTS[variant]);
		this.gParts = parts(root, GRANNY_PARTS[variant]);
	}}

	private static ModelPart[] parts(ModelPart root, String[][] paths) {{
		ModelPart[] out = new ModelPart[paths.length];
		for (int i = 0; i < paths.length; i++) {{
			ModelPart p = root;
			for (String s : paths[i])
				p = p.getChild(s);
			out[i] = p;
		}}
		return out;
	}}

	@Override
	public ModelPart root() {{
		return root;
	}}

	@Override
	public void setupAnim(HutWitchEntity e, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {{
		root.getAllParts().forEach(ModelPart::resetPose);
		boolean w = e.isWitchForm();
		for (ModelPart p : wParts)
			p.visible = w;
		for (ModelPart p : gParts)
			p.visible = !w;
		head.yRot += netHeadYaw * Mth.DEG_TO_RAD * 0.8F;
		head.xRot += headPitch * Mth.DEG_TO_RAD * 0.5F;
		float sw = Mth.clamp(Mth.cos(limbSwing * 0.6662F) * 1.1F * limbSwingAmount, -0.5F, 0.5F); // крок під спідницею
		rightLeg.xRot += sw;
		leftLeg.xRot -= sw;
		rightArm.xRot -= sw * 0.4F;
		leftArm.xRot += sw * 0.4F;
		skirt.zRot += Mth.sin(limbSwing * 0.6662F) * 0.05F * limbSwingAmount;
		body.xRot += Mth.sin(age * 0.05F) * 0.02F; // дихає
		// кліпає: раз на кілька секунд, у кожної баби — свій ритм
		float bl = (age + e.getId() * 37) % 97F;
		lid.visible = bl < 3F;
		// говорить: щелепа за складами з субтитрів; мовчки — ледь жує губами
		float talk = Talk.mouth(e, age - e.tickCount);
		if (talk >= 0) {{
			jaw.xRot += talk * 0.42F;
			head.xRot -= talk * 0.05F;
			head.zRot += Mth.sin(age * 0.21F) * 0.04F;
		}} else
			jaw.xRot += Math.max(0F, Mth.sin(age * 0.09F)) * 0.04F;
		if (w) {{
			// відьма: руки-пазурі вперед, пальці ворушаться
			rightArm.xRot -= 0.35F + Mth.sin(age * 0.15F) * 0.08F;
			leftArm.xRot -= 0.55F + Mth.cos(age * 0.15F) * 0.1F;
			leftArm.zRot -= 0.15F;
			float laugh = e.laughAmount(age);
			if (laugh > 0) {{
				head.xRot -= (0.35F + Mth.sin(age * 1.6F) * 0.15F) * laugh;
				jaw.xRot += (0.35F + Mth.sin(age * 1.6F) * 0.2F) * laugh;
				body.zRot += Mth.sin(age * 1.2F) * 0.06F * laugh;
				leftArm.xRot -= 0.6F * laugh;
			}}
		}} else {{
			// бабуся: зрідка кивне сама до себе, руки складені
			head.zRot += Mth.sin(age * 0.031F) * 0.05F;
			rightArm.xRot -= 0.12F;
			leftArm.xRot -= 0.12F;
		}}
		float t = e.transformAmount(age);
		if (t > 0) {{
			// обертається вихором
			witch.yRot += t * t * Mth.TWO_PI * 2;
			witch.y -= Mth.sin(t * Mth.PI) * 3;
		}}
	}}

{layers}
}}
'''


# ---------------------------------------------------------------- перевірочна картинка
def preview(all_bones, imgs):
    cells = []
    names = ['Горпина', 'Мотря', 'Параска', 'Яга']
    for form in ('g', 'w'):
        for v, bones in enumerate(all_bones):
            other = 'w' if form == 'g' else 'g'
            hidden = {b['name'] for b in bones if b['form'] == other} | {'lid'}
            img = imgs[(v, form)]
            cells.append((hd.render(bones, img, yaw=-28, pitch=10, ppu=10, hidden=hidden), f'{names[v]} — {"бабуся" if form == "g" else "відьма"}'))
    return hd.sheet(cells, 4, 'Баби з хатинок на курячих ніжках — 2× текстури')


def portraits(all_bones, imgs):
    """Великі обличчя спереду — щоб роздивитися очі, рот, зморшки."""
    cells = []
    for form in ('g', 'w'):
        for v, bones in enumerate(all_bones):
            other = 'w' if form == 'g' else 'g'
            hidden = {b['name'] for b in bones if b['form'] == other} | {'lid'}
            im = hd.render(bones, imgs[(v, form)], yaw=-8, pitch=4, ppu=22, hidden=hidden)
            bb = im.getbbox()
            if bb:
                im = im.crop((bb[0], bb[1], bb[2], bb[1] + min(bb[3] - bb[1], 300 if form == 'g' else 460)))
            cells.append((im, ''))
    return hd.sheet(cells, 4, 'Обличчя: бабуся / відьма')


if __name__ == '__main__':
    os.makedirs(TEX, exist_ok=True)
    all_bones = []
    imgs = {}
    for v in range(4):
        bones = build(v)
        hd.pack(bones, TW, TH)
        all_bones.append(bones)
        for form in ('g', 'w'):
            img, eyes = texture(bones, v, form)
            imgs[(v, form)] = img
            img.save(os.path.join(TEX, f'hut_witch_{v}_{"granny" if form == "g" else "witch"}.png'))
            if form == 'w':
                eyes.save(os.path.join(TEX, f'hut_witch_{v}_eyes.png'))
        print(v, sum(len(b['cubes']) for b in bones), 'кубиків')
    open(os.path.join(JAVA, 'client/model/HutWitchModel.java'), 'w', encoding='utf-8').write(java_model(all_bones))
    preview(all_bones, imgs).convert('RGB').save(os.path.join(HERE, 'witch_preview.png'))
    portraits(all_bones, imgs).convert('RGB').save(os.path.join(HERE, 'witch_faces_preview.png'))
    print('done')
