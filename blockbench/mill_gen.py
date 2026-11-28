"""
Нечисть корчми «Млин» (водяний млин, що вночі встає на палі й обертається). Кожна істота — свій шар моделі й своя
детальна текстура (hd.py: 4 текселі на одиницю), свої персонажі за мотивами, не копія мультфільму.

  * src/.../client/model/MillGuestModel.java      — одна модель, шар на кожен вид, суглоби й анімації
  * textures/entities/mill_guest_<id>.png          — текстура виду (у відьми ще _1, _2 — три різні відьми)
  * blockbench/mill_preview.png (+ _poses, _witches) — справжній рендер із текстурами

Скелет спільний (ролі): all → body → head → jaw (щелепа відкривається), lid (повіки кліпають), руки з ліктями
(right_arm → right_fore → mug / dice), ноги з колінами (right_leg → right_shin), хвіст із трьох ланок, вуха, капелюх.
Яких ролей у виду немає — у Java стають порожніми частинами.

Види (порядок = MillGuestEntity):
 0 boots     — червоні високі чоботи, що ходять самі
 1 scarecrow — опудало на палі з горщиком-головою
 2 crow      — ворона
 3 witch     — відьма (три різні: текстура за id)
 4 broom     — три відьми на одній мітлі
 5 cyclops   — жовтий одноокий біс
 6 piglet    — маленький червоний біс-порося
 7 pig       — товстий рожевий біс у слинявчику
 8 black     — чорний довгов'язий біс
 9 shaggy    — кудлатий біс із баранячими рогами
10 host      — лисий корчмар із рудою бородою
11 dulia     — Дуля: голова-дуля, жовта свита
12 round     — круглий біс у червоних чоботях
13 shuler    — біс-наперсточник у картузі й жилетці

Запуск:  python mill_gen.py   (скрипт синхронний зі своїми виходами — можна переганяти)
"""
import json
import math
import os
from collections import OrderedDict

from PIL import Image

import hd
from hd import M, Pen, S, rgb

HERE = os.path.dirname(os.path.abspath(__file__))
WS = os.path.dirname(HERE)
JAVA = os.path.join(WS, 'src/main/java/net/mcreator/mythologyolenchik')
TEX = os.path.join(WS, 'src/main/resources/assets/mythology_olenchik/textures/entities')

KINDS = ['boots', 'scarecrow', 'crow', 'witch', 'broom', 'cyclops', 'piglet', 'pig', 'black', 'shaggy', 'host', 'dulia', 'round', 'shuler']
ROLES = ['all', 'body', 'head', 'jaw', 'right_arm', 'right_fore', 'left_arm', 'left_fore', 'right_leg', 'right_shin', 'left_leg', 'left_shin',
         'tail', 'tail2', 'tail3', 'ear_r', 'ear_l', 'lid', 'mug', 'dice', 'hat', 'extra', 'skirt']
for _i in range(3):
    ROLES += [f'w{_i}_root', f'w{_i}_head', f'w{_i}_rarm', f'w{_i}_larm', f'w{_i}_hat']

COMMON = dict(mug=('#7a5530', 'wood'), dice='#f4f0e4', claw='#2a2020')
BAND, FOAM, TOOTH, GOLD, MOUTH, TONGUE, LASH = '#4a4a50', '#f2ead2', '#f0ead8', '#e8b830', '#5a1418', '#c85060', '#1a1012'


# ================================================================ спільні шматки
def props(m, parent, y, z=-0.5):
    """Кухоль і кості в руці (кістки mug / dice на кінці передпліччя)."""
    mug = m.bone('mug', parent, (0, y, z))
    m.cube(mug, 'mug', -1.5, -1.0, -3.6, 3, 4, 3, 'mug', bands=True)
    m.cube(mug, 'handle', -0.5, -0.4, -0.9, 1, 2.6, 1.2, 'mug')
    dice = m.bone('dice', parent, (0, y, z))
    m.cube(dice, 'die', -1, 0.2, -2.4, 2, 2, 2, 'dice', pips=True)


def arm(m, side, parent, sx, sy, aw, ln, mat, hand='skin', fingers=0.0, cuff=None, claws=True, rot=(0, 0, 0)):
    """Рука з ліктем: плече → передпліччя → кисть (і довгі пальці)."""
    s = -1 if side == 'right' else 1
    up = m.bone(f'{side}_arm', parent, (sx, sy, 0), rot)
    ua = ln * 0.5
    x0 = -aw if s < 0 else 0
    m.cube(up, 'upper', x0, -1, -aw / 2, aw, ua + 1, aw, mat)
    fo = m.bone(f'{side}_fore', f'{side}_arm', (s * aw / 2, ua, 0))
    hl = 1.6
    fl = ln - ua - hl
    m.cube(fo, 'fore', -aw / 2 + 0.05, 0, -aw / 2 + 0.05, aw - 0.1, fl, aw - 0.1, mat)
    if cuff:
        m.cube(fo, 'cuff', -aw / 2 - 0.25, fl - 1.2, -aw / 2 - 0.25, aw + 0.5, 1.2, aw + 0.5, cuff)
    m.cube(fo, 'hand', -aw / 2 + 0.1, fl, -aw / 2 + 0.1, aw - 0.2, hl, aw - 0.2, hand)
    if fingers:
        m.cube(fo, 'fingers', -aw / 2 + 0.15, fl + hl, -aw / 2 + 0.15, aw - 0.3, fingers, aw * 0.55, hand, fingers=True, claws=claws)
    elif claws:
        m.cube(fo, 'claws', -aw / 2 + 0.15, fl + hl, -aw / 2 + 0.15, aw - 0.3, 0.6, aw * 0.5, 'claw', fingers=True)
    return up, fo, fl + hl


def leg(m, side, parent, lx, lh, lw, mat, foot='hoof', shin_mat=None, wide=0.0):
    """Нога з коліном: стегно → гомілка → ратиця / чобіт / черевик."""
    s = -1 if side == 'right' else 1
    th = m.bone(f'{side}_leg', parent, (s * lx, -lh, 0))
    m.cube(th, 'thigh', -lw / 2 - wide, -0.5, -lw / 2 - wide, lw + 2 * wide, lh * 0.5 + 0.5, lw + 2 * wide, mat)
    sh = m.bone(f'{side}_shin', f'{side}_leg', (0, lh * 0.5, 0))
    fh = 1.6
    m.cube(sh, 'shin', -lw / 2 + 0.2, 0, -lw / 2 + 0.2, lw - 0.4, lh * 0.5 - fh, lw - 0.4, shin_mat or mat)
    if foot == 'hoof':
        m.cube(sh, 'hoof', -lw / 2, lh * 0.5 - fh, -lw / 2 - 0.4, lw, fh, lw + 0.4, 'hoof')
    elif foot == 'boot':
        m.cube(sh, 'boot', -lw / 2 - 0.1, lh * 0.5 - fh - 1.4, -lw / 2 - 0.1, lw + 0.2, fh + 1.4, lw + 0.2, 'shoe')
        m.cube(sh, 'toe', -lw / 2 - 0.1, lh * 0.5 - fh * 0.8, -lw / 2 - 1.6, lw + 0.2, fh * 0.8, 1.5, 'shoe')
    elif foot == 'shoe':
        m.cube(sh, 'shoe', -lw / 2 - 0.1, lh * 0.5 - fh, -lw / 2 - 1.3, lw + 0.2, fh, lw + 1.4, 'shoe')
    return th, sh


def tail(m, parent, at, length, style, mat='fur', tip='tuft'):
    """Хвіст із трьох ланок (хвилею) і кінчик: стрілка, китиця або закрутка."""
    seg = length / 3
    rots = {'curl': [(0.5, 0, 0), (0, 0.9, 0), (0, 1.1, 0)], 'arrow': [(0.9, 0, 0), (-0.5, 0, 0), (-0.4, 0, 0)],
            'tuft': [(0.7, 0, 0), (-0.3, 0, 0), (-0.3, 0, 0)]}[style]
    prev = parent
    for i, name in enumerate(('tail', 'tail2', 'tail3')):
        b = m.bone(name, prev, at if i == 0 else (0, 0, seg), rots[i])
        th = 0.9 - 0.15 * i
        m.cube(b, 'seg', -th / 2, -th / 2, 0, th, th, seg + 0.2, mat)
        prev = name
    if style == 'arrow':
        tb = m.bone('tail_tip', prev, (0, 0, seg + 0.6), (0, 0.785, 0))
        m.cube(tb, 'arrow', -1.0, -0.3, -1.0, 2, 0.6, 2, tip)
    else:
        m.cube(m.get(prev), 'tuft', -1, -1, seg - 0.3, 2, 2, 2.2, tip)


def horns(m, head, hs, hh, style, ln, mat='horn', spread=0.35):
    for s, n in ((-1, 'r'), (1, 'l')):
        if style == 'nub':
            hb = m.bone(f'horn_{n}', head, (s * (hs / 2 - 1.3), -hh, -0.5), (0.2, 0, s * spread))
            m.cube(hb, 'horn', -0.6, -ln, -0.6, 1.2, ln, 1.2, mat)
        elif style == 'straight':
            hb = m.bone(f'horn_{n}', head, (s * (hs / 2 - 1.2), -hh + 0.5, -0.5), (0.3, 0, s * spread))
            m.cube(hb, 'horn', -0.8, -ln, -0.8, 1.6, ln, 1.6, mat)
            m.cube(hb, 'tip', -0.4, -ln - 1, -0.4, 0.8, 1, 0.8, mat)
        elif style == 'long':  # довгі, вигнуті назад
            hb = m.bone(f'horn_{n}', head, (s * (hs / 2 - 1.2), -hh + 0.5, 0), (-0.3, 0, s * spread))
            m.cube(hb, 'horn', -0.7, -ln * 0.55, -0.7, 1.4, ln * 0.55, 1.4, mat)
            h2 = m.bone(f'horn2_{n}', f'horn_{n}', (0, -ln * 0.55, 0), (-0.6, 0, -s * 0.2))
            m.cube(h2, 'tip', -0.45, -ln * 0.5, -0.45, 0.9, ln * 0.5, 0.9, mat)
        elif style == 'ram':  # баранячі: закручуються довкола вуха
            hb = m.bone(f'horn_{n}', head, (s * (hs / 2 - 0.5), -hh + 1, 0.5), (0, 0, s * 1.2))
            m.cube(hb, 'horn', -0.9, -ln, -0.9, 1.8, ln, 1.8, mat)
            h2 = m.bone(f'horn2_{n}', f'horn_{n}', (0, -ln, 0), (0, 0, s * 1.4))
            m.cube(h2, 'horn', -0.8, -ln, -0.8, 1.6, ln, 1.6, mat)
            h3 = m.bone(f'horn3_{n}', f'horn2_{n}', (0, -ln, 0), (0.4, 0, s * 1.3))
            m.cube(h3, 'tip', -0.6, -ln * 0.8, -0.6, 1.2, ln * 0.8, 1.2, mat)


def ears(m, head, hs, hh, style, mat='skin'):
    for s, n in ((-1, 'r'), (1, 'l')):
        if style == 'floppy':
            eb = m.bone(f'ear_{n}', head, (s * (hs / 2 - 0.5), -hh + 1, -0.5), (-0.5, 0, s * 0.9))
            m.cube(eb, 'ear', -1.2, -0.2, -1.6, 2.4, 0.6, 3, mat)
        elif style == 'pointy':
            eb = m.bone(f'ear_{n}', head, (s * hs / 2, -hh * 0.55, 0.5), (0, s * -0.3, s * 0.35))
            m.cube(eb, 'ear', 0 if s > 0 else -2.6, -0.8, -0.6, 2.6, 1.6, 0.6, mat)
            m.cube(eb, 'tip', 2.4 if s > 0 else -3.4, -0.4, -0.5, 1, 0.8, 0.5, mat)
        elif style == 'handle':  # вушка горщика
            eb = m.bone(f'ear_{n}', head, (s * hs / 2, -hh * 0.6, 0))
            m.cube(eb, 'handle', 0 if s > 0 else -1.2, -1.5, -0.6, 1.2, 3, 1.2, 'pot_rim')


def face_parts(m, head, P, hs, hh, hd_, jh, mat='skin'):
    """Голова: верх із обличчям, щелепа на завісі, повіки для кліпання."""
    m.cube(head, 'head', -hs / 2, -hh, -hd_ / 2, hs, hh - jh, hd_, mat, face=P['face'], mouth_up=bool(jh))
    if jh:
        jaw = m.bone('jaw', 'head', (0, -jh, hd_ * 0.3))
        m.cube(jaw, 'jaw', -hs / 2 + 0.4, 0.04, -hd_ * 0.8 + 0.15, hs - 0.8, jh, hd_ * 0.8 - 0.2, mat, mouth_low=True)
    eyes = P.get('eyes', [])
    if eyes:
        top = min(cy - r * 0.85 for (cx, cy, r) in eyes)
        lid = m.bone('lid', 'head', (0, -hh + top, -hd_ / 2))
        for i, (cx, cy, r) in enumerate(eyes):
            m.cube(lid, f'lid{i}', -hs / 2 + cx - r * 1.05, 0, -0.18, r * 2.1, (cy - top) + r * 0.85, 0.16, mat, lash=True)


# ================================================================ біси
DEVILS = {
    'cyclops': dict(lh=8, th=8, tw=8, td=6, hs=8, hh=8, hd=7, jh=2.6, aw=2.6, arm=10, lw=3.2, face='cyclops', eyes=[(4, 2.7, 1.7)],
                    horns=('straight', 2.2, 0.3), belly=True, tail=('tuft', 7), ears='pointy', iris='#3a9a3a', brow='#7a5a10'),
    'piglet': dict(lh=5, th=5, tw=6, td=5, hs=7, hh=6.5, hd=6, jh=1.6, aw=2, arm=5.5, lw=2.4, face='pig', eyes=[(2.0, 2.0, 0.75), (5.0, 2.0, 0.75)],
                   snout=(3.4, 2.2, 1.6), horns=('nub', 1.2, 0.35), ears='floppy', belly=True, tail=('curl', 5), iris='#4a2a1a', brow='#7a1e18'),
    'pig': dict(lh=6, th=9, tw=10, td=8, hs=8, hh=7, hd=7, jh=2.0, aw=3, arm=8, lw=3.6, face='pig', eyes=[(2.3, 2.1, 0.8), (5.7, 2.1, 0.8)],
                snout=(4.2, 3.0, 2.0), horns=('nub', 1.5, 0.35), ears='floppy', belly=True, bib=True, tail=('curl', 6), iris='#3a4a7a', brow='#b86070'),
    'black': dict(lh=12, th=8, tw=6, td=4, hs=6, hh=7, hd=6, jh=2.0, aw=2, arm=11, lw=2.5, face='black', eyes=[(1.8, 2.7, 0.85), (4.2, 2.7, 0.85)],
                  horns=('long', 5, 0.25), goatee=True, spikes=True, tail=('arrow', 11), ears='pointy', iris='#e83020', brow='#0a080c'),
    'shaggy': dict(lh=9, th=9, tw=8, td=6, hs=7, hh=7.5, hd=7, jh=2.5, aw=2.6, arm=10, lw=3.2, face='shaggy', eyes=[(2.0, 2.9, 0.8), (5.0, 2.9, 0.8)],
                   horns=('ram', 2.2, 0.0), shag=True, beard=True, tail=('tuft', 8), ears='pointy', iris='#e8c020', brow='#4a2e10'),
    'shuler': dict(lh=12, th=9, tw=6, td=4, hs=6, hh=7, hd=6, jh=1.8, aw=1.8, arm=12, lw=2.3, face='shuler', eyes=[(1.8, 3.0, 0.75), (4.2, 3.0, 0.75)],
                   horns=('nub', 3.0, 0.4), tail=('arrow', 10), ears='pointy', iris='#c8a020', brow='#1a0c0c', vest=True, kartuz=True, fingers=1.6),
}


def build_devil(m, k, P):
    lh, th, tw, td, hs, hh, hd_, jh, aw, ln, lw = (P[x] for x in ('lh', 'th', 'tw', 'td', 'hs', 'hh', 'hd', 'jh', 'aw', 'arm', 'lw'))
    vest = P.get('vest')
    m.bone('all', None, (0, 24, 0))
    body = m.bone('body', 'all', (0, -lh, 0))
    for side in ('right', 'left'):
        leg(m, side, 'all', max(1.2, tw / 4), lh, lw, 'trousers' if vest else 'fur')
    m.cube(body, 'torso', -tw / 2, -th, -td / 2, tw, th, td, 'shirt' if vest else 'fur')
    m.cube(body, 'hips', -tw / 2 + 0.3, -1.2, -td / 2 + 0.2, tw - 0.6, 1.8, td - 0.4, 'trousers' if vest else 'fur')
    if P.get('belly'):
        m.cube(body, 'belly', -tw / 2 + 1, -th + 2, -td / 2 - 1.2, tw - 2, th - 2.5, 1.2, 'belly')
    if P.get('bib'):
        m.cube(body, 'bib', -tw / 2 + 1.5, -th + 0.5, -td / 2 - 1.35, tw - 3, 5, 0.15, 'bib')
    if vest:
        m.cube(body, 'vest', -tw / 2 - 0.2, -th - 0.1, -td / 2 - 0.2, tw + 0.4, th - 1.2, td + 0.4, 'vest', vest=True)
        m.cube(body, 'tie', -0.6, -th + 0.2, -td / 2 - 0.45, 1.2, 1, 0.25, 'tie')
    if P.get('shag'):
        m.cube(body, 'shag', -tw / 2 - 0.5, -th - 0.3, -td / 2 - 0.5, tw + 1, th + 1.6, td + 1, 'shag', tatter=True, deep=1.2)
    if P.get('spikes'):
        for i in range(3):
            m.cube(body, f'spike{i}', -0.5, -th + 1 + i * 2.3, td / 2 - 0.2, 1, 1, 1.2, 'horn')
    for side, s in (('right', -1), ('left', 1)):
        arm(m, side, 'body', s * tw / 2, -th + 1.2, aw, ln, 'shirt' if vest else 'fur', fingers=P.get('fingers', 0.0), cuff='cuffw' if vest else None)
    props(m, 'right_fore', ln * 0.5)
    head = m.bone('head', 'body', (0, -th, 0))
    face_parts(m, head, P, hs, hh, hd_, jh)
    if P.get('snout'):
        sw, sh, sd = P['snout']
        m.cube(head, 'snout', -sw / 2, -jh - sh + 0.3, -hd_ / 2 - sd, sw, sh, sd, 'snout', snout=True)
    if P.get('goatee'):
        m.cube(m.get('jaw'), 'goatee', -0.8, jh - 0.2, -hd_ * 0.8 + 0.3, 1.6, 3, 1, 'shag', tatter=True, deep=0.8)
    if P.get('beard'):
        m.cube(m.get('jaw'), 'beard', -hs / 2 + 0.8, jh - 0.6, -hd_ * 0.8 + 0.1, hs - 1.6, 3.5, 1.6, 'shag', tatter=True, deep=1.4)
        m.cube(head, 'brow', -hs / 2 - 0.2, -hh + 1.4, -hd_ / 2 - 0.5, hs + 0.4, 0.9, 0.6, 'shag')
    if P.get('shag'):
        m.cube(head, 'mane', -hs / 2 - 0.4, -hh - 0.6, -hd_ / 2 + 1, hs + 0.8, 3, hd_ - 0.4, 'shag', tatter=True, deep=1.0)
    st, hl, sp = P['horns']
    horns(m, 'head', hs, hh, st, hl, spread=sp)
    if P.get('ears'):
        ears(m, 'head', hs, hh, P['ears'], 'ear' if P['ears'] == 'floppy' else 'skin')
    if P.get('kartuz'):
        hat = m.bone('hat', 'head', (0, -hh, 0), (-0.12, 0, 0.05))
        m.cube(hat, 'crown', -hs / 2 - 0.4, -2.2, -hd_ / 2 - 0.4, hs + 0.8, 2.4, hd_ + 0.8, 'cap')
        m.cube(hat, 'top', -hs / 2 - 0.8, -2.8, -hd_ / 2 - 0.6, hs + 1.6, 0.7, hd_ + 1.4, 'cap')
        m.cube(hat, 'visor', -hs / 2 + 0.3, -0.4, -hd_ / 2 - 2.4, hs - 0.6, 0.5, 2.2, 'visor')
        m.cube(hat, 'flower', hs / 2 - 0.4, -1.8, -hd_ / 2 - 0.2, 1.2, 1.2, 1.2, 'flower')
    st_, tl = P['tail']
    tail(m, 'body', (0, -1.5, td / 2), tl, st_, 'fur', 'arrowtip' if st_ == 'arrow' else 'tuft')


# ================================================================ інші
def boot_legs(m, top, hx, shaft):
    for side, s in (('right', -1), ('left', 1)):
        lg = m.bone(f'{side}_leg', 'all', (s * hx, -top, 0))
        m.cube(lg, 'cuff', -2.2, -0.6, -2.2, 4.4, 2.2, 4.4, 'cuff', cuff_emb=True)
        m.cube(lg, 'shaft', -1.7, 1.6, -1.7, 3.4, shaft, 3.4, 'boot')
        m.cube(lg, 'tassel', s * 2.2 - 0.3, 0.6, -0.4, 0.6, 2.6, 0.8, 'tassel')
        sh = m.bone(f'{side}_shin', f'{side}_leg', (0, 1.6 + shaft, 0.3))
        m.cube(sh, 'ankle', -1.7, 0, -1.9, 3.4, 2.2, 3.4, 'bootf')
        m.cube(sh, 'foot', -1.6, 1.6, -4.6, 3.2, 2.2, 4.2, 'bootf')
        tb = m.bone(f'{side}_toe', f'{side}_shin', (0, 3.0, -4.4), (-0.5, 0, 0))
        m.cube(tb, 'toe', -1.2, -1.2, -1.8, 2.4, 1.6, 1.9, 'bootf')
        m.cube(sh, 'heel', -1.5, 3.4, 0.2, 3.0, 0.4, 1.4, 'sole', nails=True)
        m.cube(sh, 'sole', -1.7, 3.6, -4.8, 3.4, 0.4, 6.4, 'sole', nails=True)


def build_boots(m):
    m.bone('all', None, (0, 24, 0))
    m.bone('body', 'all', (0, -12, 0))
    boot_legs(m, 12.2, 2.2, 6.6)
    props(m, 'right_leg', 2)


def build_scarecrow(m):
    m.bone('all', None, (0, 24, 0))
    body = m.bone('body', 'all', (0, -13, 0))
    m.cube(body, 'pole', -0.6, -1, -0.6, 1.2, 14, 1.2, 'pole')
    m.cube(body, 'shirt', -4, -9, -2.2, 8, 9, 4.4, 'shirt', tatter=True, deep=1.0)
    m.cube(body, 'rope', -4.2, -2.6, -2.4, 8.4, 0.9, 4.8, 'rope')
    m.cube(body, 'straw_belt', -3.5, -1.8, -1.8, 7, 2.6, 3.6, 'straw', tatter=True)
    m.cube(body, 'patch_rag', 1, -7.5, -2.45, 2.4, 2.4, 0.3, 'rag')
    for side, s in (('right', -1), ('left', 1)):
        a = m.bone(f'{side}_arm', 'body', (s * 4, -8, 0), (0, 0, s * 0.12))
        m.cube(a, 'sleeve', -9 if s < 0 else 0, -1.3, -1.6, 9, 3.2, 3.2, 'shirt', tatter=True, deep=0.8)
        m.cube(a, 'stick', -12 if s < 0 else 9, -0.4, -0.5, 3, 1, 1, 'pole')
        fo = m.bone(f'{side}_fore', f'{side}_arm', (s * 10, 0.4, 0))
        m.cube(fo, 'straw_hand', -1.2, -0.6, -1.2, 2.4, 3.6, 2.4, 'straw', tatter=True)
        lg = m.bone(f'{side}_leg', 'body', (s * 1.6, 0.4, 0))
        m.cube(lg, 'trouser', -1.5, 0, -1.5, 3, 5.5, 3, 'trouser', tatter=True, deep=1.0)
        m.cube(lg, 'straw_foot', -1.0, 5.0, -1.0, 2, 2, 2, 'straw', tatter=True)
    props(m, 'right_fore', 2.5)
    head = m.bone('head', 'body', (0, -9, 0))
    m.cube(head, 'straw_neck', -2.5, -1.6, -2.5, 5, 2.4, 5, 'straw', tatter=True)
    m.cube(head, 'rag', -3.3, -0.9, -3.3, 6.6, 1.2, 6.6, 'rag')
    m.cube(head, 'pot', -3.6, -8.4, -3.6, 7.2, 7.2, 7.2, 'pot', face='pot')
    m.cube(head, 'rim', -4.1, -9.2, -4.1, 8.2, 1.0, 8.2, 'pot_rim')
    ears(m, 'head', 7.2, 9.2, 'handle')
    for s in (-1, 1):
        m.cube(head, f'tuft_{s}', -5.2 if s < 0 else 3.9, -3.4, -1, 1.3, 3.2, 2.2, 'straw', tatter=True)
    lid = m.bone('lid', 'head', (0, -6.7, -3.6))
    for i, cx in enumerate((-1.8, 1.8)):
        m.cube(lid, f'lid{i}', cx - 1.0, 0, -0.18, 2.0, 1.5, 0.16, 'pot', lash=True)


def build_crow(m):
    m.bone('all', None, (0, 24, 0))
    body = m.bone('body', 'all', (0, -3.2, 0), (-0.25, 0, 0))
    m.cube(body, 'breast', -1.8, -3.4, -3.0, 3.6, 3.6, 3.8, 'feather')
    m.cube(body, 'back', -1.6, -3.6, 0.6, 3.2, 3.0, 2.8, 'feather')
    for side, s in (('right', -1), ('left', 1)):
        lg = m.bone(f'{side}_leg', 'all', (s * 0.9, -3.2, 0.3))
        m.cube(lg, 'shank', -0.35, 0, -0.35, 0.7, 2.6, 0.7, 'beak')
        sh = m.bone(f'{side}_shin', f'{side}_leg', (0, 2.6, 0))
        m.cube(sh, 'toes', -0.9, 0.2, -1.6, 1.8, 0.4, 2.0, 'beak', claws_line=True)
        m.cube(sh, 'back_toe', -0.2, 0.2, 0.3, 0.4, 0.4, 1.0, 'beak')
        w = m.bone(f'{side}_arm', 'body', (s * 1.8, -3.0, -1.6), (0.15, 0, 0))
        m.cube(w, 'wing', -0.6 if s < 0 else -0.2, 0, -0.4, 0.8, 3.0, 4.6, 'wing')
        wt = m.bone(f'{side}_fore', f'{side}_arm', (0, 0.6, 4.0), (0.2, 0, 0))
        m.cube(wt, 'primaries', -0.6 if s < 0 else -0.2, -0.4, 0, 0.8, 2.2, 3.4, 'wingtip', tatter=True, deep=0.5)
    t = m.bone('tail', 'body', (0, -2.2, 3.2), (-0.35, 0, 0))
    m.cube(t, 'fan', -1.6, -0.3, 0, 3.2, 0.6, 4.2, 'wingtip')
    head = m.bone('head', 'body', (0, -3.0, -2.6), (0.25, 0, 0))
    m.cube(head, 'head', -1.5, -3.0, -1.6, 3, 3, 3.2, 'feather', face='crow')
    m.cube(head, 'beak', -0.6, -2.0, -3.6, 1.2, 0.9, 2.1, 'beak')
    jaw = m.bone('jaw', 'head', (0, -1.1, -1.4))
    m.cube(jaw, 'lower', -0.5, 0, -2.0, 1.0, 0.5, 1.9, 'beak')
    m.cube(head, 'crest', -0.5, -3.6, -0.6, 1, 0.6, 1.8, 'feather')
    props(m, 'head', -1)


def witch_body(m, pre, parent, at, P, mats):
    """Відьма: багатошарова обдерта спідниця, корсет зі шнурівкою, хустка, довгі пальці, гачкуватий ніс, капелюх.
    pre — префікс кісток відьми на мітлі (сидить, ноги вперед); без префікса — відьма, що ходить."""
    pl = (lambda n: pre + n) if pre else (lambda n: n)
    dr, hr, ht = mats
    lh, th, tw, td, hs, hh, hd_ = 9, 9, 5.4, 4, 6, 7, 6
    if pre:
        m.bone(pl('root'), parent, at)
        body = m.bone(pl('body'), pl('root'), (0, 0, 0), (0.12, 0, 0))
        for side, s in (('rleg', -1), ('lleg', 1)):
            lg = m.bone(pl(side), pl('root'), (s * 1.3, -0.5, -0.5), (-1.35, s * -0.15, 0))
            m.cube(lg, 'leg', -1, 0, -1, 2, 7, 2, 'stocking')
            m.cube(lg, 'shoe', -1.3, 6.5, -2.4, 2.6, 1.6, 3.4, 'shoe')
        m.cube(body, 'skirt', -tw / 2 - 1, -1.2, -td / 2 - 4, tw + 2, 2.4, td + 5, dr, tatter=True, deep=0.6)
    else:
        m.bone('all', None, (0, 24, 0))
        body = m.bone('body', 'all', (0, -lh, 0))
        for side in ('right', 'left'):
            leg(m, side, 'all', 1.3, lh, 2.0, 'stocking', foot='shoe')
        sk = m.bone('skirt', 'body', (0, 0, 0))
        m.cube(sk, 'under', -tw / 2 - 0.6, -0.5, -td / 2 - 0.6, tw + 1.2, lh - 1.5, td + 1.2, 'petticoat', tatter=True, deep=1.2)
        m.cube(sk, 'skirt', -tw / 2 - 1.1, -1.0, -td / 2 - 1.1, tw + 2.2, lh - 2.6, td + 2.2, dr, tatter=True, deep=2.2)
        m.cube(sk, 'apron', -tw / 2 + 0.4, -0.8, -td / 2 - 1.35, tw - 0.8, lh - 3.2, 0.2, 'apron', tatter=True, deep=1.0)
    m.cube(body, 'torso', -tw / 2, -th, -td / 2, tw, th, td, 'bodice', laces=True)
    m.cube(body, 'shawl', -tw / 2 - 0.5, -th - 0.3, -td / 2 - 0.5, tw + 1, 3.2, td + 1, 'shawl', tatter=True, deep=1.4)
    if pre:
        for side, s in (('rarm', -1), ('larm', 1)):
            a = m.bone(pl(side), pl('body'), (s * tw / 2, -th + 1.4, 0), (-1.1, 0, s * -0.15))
            m.cube(a, 'arm', -2 if s < 0 else 0, -1, -1, 2, 7.5, 2, dr)
            m.cube(a, 'hand', -1.9 if s < 0 else 0.1, 6.5, -0.9, 1.8, 2.2, 1.8, 'skin', fingers=True, claws=True)
    else:
        for side, s in (('right', -1), ('left', 1)):
            arm(m, side, 'body', s * tw / 2, -th + 1.4, 2.0, 9, dr, fingers=1.6, cuff='lace')
        props(m, 'right_fore', 4.5)
    hb = pl('head')
    head = m.bone(hb, pl('body'), (0, -th, 0), (-0.05, 0, 0))
    m.cube(head, 'head', -hs / 2, -hh, -hd_ / 2, hs, hh - 1.6, hd_, 'skin', face=P['face'], mouth_up=not pre)
    if not pre:
        jaw = m.bone('jaw', hb, (0, -1.6, hd_ * 0.3))
        m.cube(jaw, 'jaw', -hs / 2 + 0.4, 0.04, -hd_ * 0.8 + 0.15, hs - 0.8, 1.6, hd_ * 0.8 - 0.2, 'skin', mouth_low=True)
        m.cube(jaw, 'chin', -0.8, 0.8, -hd_ * 0.8 - 0.5, 1.6, 1.4, 1.2, 'skin', wart=True)
        lid = m.bone('lid', hb, (0, -hh + 2.3, -hd_ / 2))
        for i, cx in enumerate((1.6, 4.4)):
            m.cube(lid, f'lid{i}', -hs / 2 + cx - 0.9, 0, -0.18, 1.8, 1.6, 0.16, 'skin', lash=True)
    else:
        m.cube(head, 'chin', -0.8, -1.0, -hd_ / 2 - 0.5, 1.6, 1.4, 1.0, 'skin')
    nose = m.bone(pl('nose'), hb, (0, -hh * 0.45, -hd_ / 2), (0.3, 0, 0))
    m.cube(nose, 'nose', -0.6, -0.6, -3.4, 1.2, 1.2, 3.6, 'skin', wart=True)
    m.cube(nose, 'hook', -0.5, 0.4, -3.4, 1.0, 1.4, 0.9, 'skin')
    m.cube(head, 'hair_back', -hs / 2 - 0.5, -hh + 0.5, hd_ / 2 - 0.6, hs + 1, hh + (2 if pre else 6), 1.2, hr, tatter=True, deep=2.0)
    for s in (-1, 1):
        m.cube(head, f'hair_{s}', (-hs / 2 - 0.9) if s < 0 else hs / 2 - 0.1, -hh + 0.5, -hd_ / 2 + 1.5, 1, hh + (1 if pre else 3.5), hd_ - 1.4, hr,
               tatter=True, deep=1.6)
    hat = m.bone(pl('hat'), hb, (0, -hh + 0.4, 0), (-0.14, 0, 0.1 if not pre else -0.1))
    m.cube(hat, 'brim', -5.2, -0.8, -5.2, 10.4, 0.8, 10.4, ht)
    m.cube(hat, 'crown', -3.2, -4.6, -3.2, 6.4, 3.9, 6.4, ht)
    m.cube(hat, 'band', -3.35, -1.9, -3.35, 6.7, 1.0, 6.7, 'hatband')
    m.cube(hat, 'buckle', -0.9, -2.1, -3.6, 1.8, 1.4, 0.3, 'buckle')
    tip = m.bone(pl('hat_tip'), pl('hat'), (0, -4.5, 0.3), (-0.4, 0, 0.15))
    m.cube(tip, 'tip', -2.0, -3.4, -2.0, 4, 3.6, 4, ht)
    tip2 = m.bone(pl('hat_tip2'), pl('hat_tip'), (0, -3.3, 0.5), (-0.7, 0, 0.2))
    m.cube(tip2, 'tip2', -1.0, -2.8, -1.0, 2, 3, 2, ht)


def build_witch(m):
    witch_body(m, '', None, (0, 0, 0), dict(face='witch'), ('dress', 'hair', 'hat'))


def build_broom(m):
    m.bone('all', None, (0, 24, 0))
    m.bone('body', 'all', (0, -14, 0))
    stick = m.bone('extra', 'body', (0, 0, 0))
    m.cube(stick, 'stick', -0.6, -0.6, -19, 1.2, 1.2, 31, 'pole')
    m.cube(stick, 'knot', -0.8, -0.8, -19.5, 1.6, 1.6, 1.4, 'pole')
    m.cube(stick, 'bind', -1.6, -1.6, 11, 3.2, 3.2, 1.2, 'rope')
    m.cube(stick, 'twigs', -2.6, -2.6, 12, 5.2, 5.2, 8, 'twig', tatter=True, deep=1.0)
    m.cube(stick, 'twigs2', -3.2, -3.2, 15, 6.4, 6.4, 6, 'twig', tatter=True, deep=1.4)
    for i, z in enumerate((-11, -3, 5)):
        witch_body(m, f'w{i}_', 'extra', (0, -0.6, z), dict(face=f'witch{i}'), (f'dress{i}', f'hair{i}', f'hat{i}'))


def build_host(m):
    m.bone('all', None, (0, 24, 0))
    lh, th, tw, td = 10, 10, 9.5, 6
    body = m.bone('body', 'all', (0, -lh, 0))
    for side in ('right', 'left'):
        leg(m, side, 'all', 2.3, lh, 3.6, 'sharovary', foot='boot', shin_mat='shoe', wide=0.5)
    m.cube(body, 'torso', -tw / 2, -th, -td / 2, tw, th, td, 'shirt')
    m.cube(body, 'belly', -tw / 2 + 0.8, -th + 3, -td / 2 - 1.4, tw - 1.6, th - 3.5, 1.4, 'shirt')
    m.cube(body, 'apron', -tw / 2 + 1.0, -5.8, -td / 2 - 1.6, tw - 2.0, 10.5, 0.2, 'apron', apron=True)
    m.cube(body, 'sash', -tw / 2 - 0.15, -3.3, -td / 2 - 1.55, tw + 0.3, 1.6, td + 1.7, 'sash')
    m.cube(body, 'sash_end', tw / 2 - 2.0, -2.0, -td / 2 - 1.8, 1.4, 4.5, 0.3, 'sash', fringe=True)
    m.cube(body, 'towel', tw / 2 - 2.6, -th - 0.4, -td / 2 - 0.5, 2.4, 6.5, td + 1, 'towel', towel=True)
    for side, s in (('right', -1), ('left', 1)):
        arm(m, side, 'body', s * tw / 2, -th + 1.5, 3.0, 10, 'shirt', cuff='roll', claws=False)
        for c in m.get(f'{side}_fore')['cubes']:  # засукані рукави: передпліччя голе й волохате
            if c['name'] == 'fore':
                c['mat'] = 'arm_skin'
    props(m, 'right_fore', 5.0)
    head = m.bone('head', 'body', (0, -th, -0.5))
    m.cube(head, 'head', -4, -8, -4, 8, 8 - 2.4, 8, 'skin', face='host', mouth_up=True, bald=True)
    jaw = m.bone('jaw', 'head', (0, -2.4, 2.4))
    m.cube(jaw, 'jaw', -3.6, 0.04, -6.2, 7.2, 2.4, 6.2, 'skin', mouth_low=True)
    m.cube(jaw, 'beard', -4.2, -0.6, -6.9, 8.4, 6.5, 2.6, 'beard', tatter=True, deep=1.6)
    m.cube(jaw, 'beard_tip', -2.4, 5.6, -6.6, 4.8, 3, 1.8, 'beard', tatter=True, deep=1.4)
    for s in (-1, 1):
        m.cube(head, f'side_{s}', (-4.5) if s < 0 else 3.9, -4.6, -3.0, 0.6, 3.6, 4.6, 'beard', tatter=True, deep=0.8)
    must = m.bone('moustache', 'head', (0, -3.0, -4.2))
    m.cube(must, 'must', -4.2, -0.6, -0.9, 8.4, 1.3, 1.1, 'beard', tatter=True, deep=0.5)
    m.cube(head, 'nose', -1.1, -4.6, -5.1, 2.2, 2.2, 1.2, 'nose')
    m.cube(head, 'brows', -3.4, -6.3, -4.4, 6.8, 0.8, 0.5, 'beard', brows=True)
    lid = m.bone('lid', 'head', (0, -6.0, -4))
    for i, cx in enumerate((-1.9, 1.9)):
        m.cube(lid, f'lid{i}', cx - 1.0, 0, -0.18, 2.0, 1.6, 0.16, 'skin', lash=True)
    for s, n in ((-1, 'r'), (1, 'l')):
        hb = m.bone(f'horn_{n}', 'head', (s * 2.2, -8, -0.5), (0.2, 0, s * 0.3))
        m.cube(hb, 'nub', -0.5, -0.9, -0.5, 1, 1, 1, 'horn')
    tail(m, 'body', (0, -1.0, td / 2), 7, 'tuft', 'skin', 'beardtuft')


def build_dulia(m):
    """Дуля: голова — кулак, складений дулею. Пальці лежать рядками впоперек «обличчя», великий палець стирчить
    між вказівним і середнім уперед, як ніс; очиці над ним. Шия-зап'ястя обмотана хусткою, тіло — довга свита до землі."""
    m.bone('all', None, (0, 24, 0))
    body = m.bone('body', 'all', (0, -4, 0))
    for side in ('right', 'left'):
        leg(m, side, 'all', 1.2, 4, 2.0, 'trousers', foot='shoe')
    m.cube(body, 'robe', -3, -11, -2.4, 6, 4.2, 4.8, 'robe')
    m.cube(body, 'flare', -3.5, -7, -2.9, 7, 3.6, 5.8, 'robe', folds=True)
    m.cube(body, 'hem', -4, -3.5, -3.4, 8, 6.7, 6.8, 'robe', folds=True, tatter=True, deep=0.6)
    m.cube(body, 'scarf', -2.5, -12.4, -2.3, 5, 1.9, 4.6, 'scarf')
    m.cube(body, 'scarf_end', 0.6, -11.2, -2.75, 1.3, 4.6, 0.4, 'scarf', tatter=True, deep=0.6)
    m.cube(body, 'scarf_end2', -0.9, -11.0, -2.65, 1.2, 3.4, 0.4, 'scarf', tatter=True, deep=0.6)
    for side, s_ in (('right', -1), ('left', 1)):
        arm(m, side, 'body', s_ * 3, -10.2, 1.8, 7, 'robe', claws=False)
    props(m, 'right_fore', 3.5)
    head = m.bone('head', 'body', (0, -12, 0))
    m.cube(head, 'wrist', -1.9, -1.8, -1.9, 3.8, 2.2, 3.8, 'skin')
    m.cube(head, 'fist', -3.6, -8.6, -2.4, 7.2, 7.2, 5.6, 'skin', face='fist')
    m.cube(head, 'thenar', -4.5, -5.8, -2.6, 1.0, 3.6, 3.8, 'skin')  # подушечка великого пальця збоку
    widths = (6.6, 7.0, 6.6, 5.6)
    for i, w_ in enumerate(widths):
        y0 = -6.1 + i * 1.5
        m.cube(head, f'finger{i}', -3.5, y0, -4.2 + (0.2 if i == 3 else 0), w_, 1.45, 1.9, 'skin', knuckle=True)
    thumb = m.bone('jaw', 'head', (0.2, -4.6, -3.6), (-0.3, 0, 0))
    m.cube(thumb, 'thumb', -1.4, -1.3, -4.6, 2.8, 2.6, 5.0, 'skin', nail=True)
    lid = m.bone('lid', 'head', (0, -8.6 + 0.5, -2.4))
    for i, cx in enumerate((-1.7, 1.7)):
        m.cube(lid, f'lid{i}', cx - 1.0, 0, -0.18, 2.0, 1.6, 0.16, 'skin', lash=True)


def build_round(m):
    """Круглий біс: тіло-груша без шиї (голова — верх груші), здоровенний кривий фіолетовий ніс звисає на усмішку
    від вуха до вуха, великі очі в синіх тінях, вуха-лопухи з сережкою, ріжки, пасок, короткі ноги, руки-ниточки."""
    m.bone('all', None, (0, 24, 0))
    body = m.bone('body', 'all', (0, -5, 0))
    for side in ('right', 'left'):
        leg(m, side, 'all', 2.2, 5, 2.6, 'trousers', foot='boot', shin_mat='trousers')
    m.cube(body, 'hips', -5, -5, -4.5, 10, 5.4, 9, 'skin')
    m.cube(body, 'pants', -4.8, -1.2, -4.3, 9.6, 1.8, 8.6, 'trousers')
    m.cube(body, 'belt', -5.2, -2.2, -4.7, 10.4, 1.2, 9.4, 'belt')
    m.cube(body, 'buckle', -1.0, -2.5, -4.95, 2, 1.8, 0.3, 'buckle')
    m.cube(body, 'mid', -5, -9, -4.5, 10, 4.1, 9, 'skin', face='round_low')
    head = m.bone('head', 'body', (0, -9, 0))
    m.cube(head, 'upper', -4.5, -6, -4, 9, 6.1, 8, 'skin', face='round')
    m.cube(head, 'dome', -3.4, -7.6, -3, 6.8, 1.7, 6, 'skin')
    m.cube(head, 'tip', -1.8, -8.5, -1.8, 3.6, 1, 3.6, 'skin')
    jaw = m.bone('jaw', 'head', (0, 0.1, -2.2))
    m.cube(jaw, 'chin', -3.8, 0, -2.45, 7.6, 1.3, 0.5, 'skin', mouth_low=True)
    nose = m.bone('nose', 'head', (0.8, -3.0, -4.0), (0.6, 0.3, -0.2))
    m.cube(nose, 'bridge', -1.1, -1.1, -3.0, 2.2, 2.2, 3.2, 'nose')
    nt = m.bone('nose_tip', 'nose', (0, 0, -2.8), (0.7, 0, 0))
    m.cube(nt, 'bulb', -1.8, -1.0, -3.4, 3.6, 3.4, 3.6, 'nose', bumpy=True)
    lid = m.bone('lid', 'head', (0, -6 + 2.0 - 1.35 * 0.85, -4))
    for i, cx in enumerate((-1.9, 1.9)):
        m.cube(lid, f'lid{i}', cx - 1.45, 0, -0.18, 2.9, 2.4, 0.16, 'skin', lash=True)
    for s_, n in ((-1, 'r'), (1, 'l')):
        eb = m.bone(f'ear_{n}', 'head', (s_ * 4.3, -4, 0.4), (0, s_ * -0.35, s_ * -0.55))
        m.cube(eb, 'ear', 0 if s_ > 0 else -4.6, -3.2, -0.3, 4.6, 5.2, 0.6, 'ear')
        m.cube(eb, 'ear_tip', 3.8 if s_ > 0 else -5.2, -4.4, -0.25, 1.4, 1.4, 0.5, 'ear')
        hb = m.bone(f'horn_{n}', 'head', (s_ * 1.8, -7.4, -0.4), (0.15, 0, s_ * 0.35))
        m.cube(hb, 'horn', -0.5, -2.2, -0.5, 1, 2.2, 1, 'horn')
    m.cube(m.get('ear_l'), 'ring', 0.8, 1.6, -0.45, 1.2, 1.6, 0.9, 'gold', ring=True)
    for side, s_ in (('right', -1), ('left', 1)):
        arm(m, side, 'body', s_ * 5, -8.2, 1.3, 8, 'skin', fingers=1.4, claws=False)
    props(m, 'right_fore', 4.0)
    tail(m, 'body', (0, -2.5, 4.4), 9, 'arrow', 'skin', 'arrowtip')


# ================================================================ палітри
PAL = {
    'boots': dict(boot=dict(base='#a81c1a', kind='garmoshka'), bootf=('#b0201c', 'leather'), cuff=('#d8322a', 'embroidery', '#f0d040', '#204a8a'),
                  sole=('#2a1810', 'leather'), tassel=('#f0c030', 'fur')),
    'scarecrow': dict(pole=('#7a5a36', 'wood'), shirt=('#8a8a5a', 'patches'), rope=('#b89a5a', 'weave'), straw=dict(base='#d8b85a', kind='straw', tip='#f0dc90'),
                      pot=('#a85a32', 'clay', '#7a3a1a'), pot_rim=('#8a4626', 'clay', '#5a2a10'), rag=('#b02a20', 'polka', '#f0e0c0'),
                      trouser=('#4a5a7a', 'patches')),
    'crow': dict(feather=('#1e1c24', 'feather', '#3a4a7a'), wing=('#26242e', 'feather', '#4a3a6a'), wingtip=dict(base='#1a1820', kind='hair', tip='#3a3a50'),
                 beak=('#4a4640', 'horn', '#9a9688')),
    'witch': dict(skin=('#9aaa7a', 'skin', '#7a8a5a'), dress=('#2a2430', 'patches'), petticoat=('#4a3a3a', 'stripes', '#6a2a2a'), apron=('#5a4a3a', 'cloth'),
                  bodice=('#3a2030', 'cloth'), shawl=('#5a2a4a', 'flowers', '#c84a6a', '#e0c040'), lace=('#c8c0b0', 'trim', '#8a8070', '#e0d8c8'),
                  stocking=('#3a2a3a', 'stripes', '#7a2a2a'), shoe=('#141014', 'leather'), hair=dict(base='#9a9aa2', kind='hair', tip='#d0d0d8'),
                  hat=('#1c1a22', 'patches'), hatband=('#5a2a4a', 'cloth'), buckle=('#d0b040', 'metal')),
    'broom': dict(skin=('#9aaa7a', 'skin', '#7a8a5a'), pole=('#6a4a2a', 'wood'), rope=('#a88a4a', 'weave'), twig=dict(base='#8a6a3a', kind='straw', tip='#b89a5a'),
                  dress0=('#2a2430', 'patches'), dress1=('#3a1a1a', 'polka', '#8a6a3a'), dress2=('#1a2a2a', 'check', '#3a4a3a'),
                  hair0=dict(base='#9a9aa2', kind='hair', tip='#d0d0d8'), hair1=dict(base='#3a2a20', kind='hair', tip='#6a5040'),
                  hair2=dict(base='#c86a2a', kind='hair', tip='#e8a050'),
                  hat0=('#1c1a22', 'patches'), hat1=('#2a1a10', 'cloth'), hat2=('#1a1a2a', 'stripes', '#3a2a4a'),
                  bodice=('#3a2030', 'cloth'), shawl=('#5a2a4a', 'flowers', '#c84a6a', '#e0c040'), stocking=('#3a2a3a', 'stripes', '#7a2a2a'),
                  shoe=('#141014', 'leather'), hatband=('#5a2a4a', 'cloth'), buckle=('#d0b040', 'metal')),
    'cyclops': dict(fur=('#d8b42a', 'fur'), skin=('#e0be38', 'skin', '#d89a30'), belly=('#f0d878', 'skin', '#e8c060'), hoof=('#3a2a1a', 'hoof'),
                    horn=dict(base='#c8b890', kind='horn', tip='#f8f0dc'), tuft=('#a8801a', 'fur')),
    'piglet': dict(fur=('#b8322a', 'fur'), skin=('#c43a30', 'skin', '#e05a50'), belly=('#e07060', 'skin'), hoof=('#2a1a14', 'hoof'),
                   horn=dict(base='#d8ccb0', kind='horn', tip='#f8f0e0'), snout=('#e88078', 'skin', '#f0a098'), tuft=('#7a1e18', 'fur'),
                   ear=('#c43a30', 'skin', '#f08070')),
    'pig': dict(fur=('#e89aa0', 'fur'), skin=('#eca4aa', 'skin', '#f4b0b8'), belly=('#f6c8cc', 'skin'), hoof=('#4a2a2a', 'hoof'),
                horn=dict(base='#e0d8c8', kind='horn', tip='#fff8ec'), snout=('#f4b8bc', 'skin', '#f8c8cc'), tuft=('#c87078', 'fur'),
                ear=('#eca4aa', 'skin', '#f8c0c8'), bib=('#f0ece0', 'check', '#c84040')),
    'black': dict(fur=dict(base='#26222a', kind='fur', tip='#3a3440'), skin=('#2e2a32', 'skin', '#4a2a30'), hoof=('#0e0c10', 'hoof'),
                  horn=dict(base='#6a645a', kind='horn', tip='#d8d0c0'), arrowtip=('#3a2a30', 'leather'), shag=dict(base='#1a161c', kind='hair')),
    'shaggy': dict(fur=dict(base='#a87a32', kind='fur', tip='#d0a050'), skin=('#b08440', 'skin', '#c89060'), hoof=('#2a1e14', 'hoof'),
                   horn=dict(base='#a89878', kind='horn', tip='#f0e8d0'), shag=dict(base='#7a5422', kind='shag', tip='#b08040'), tuft=('#6a4a1e', 'fur')),
    'host': dict(skin=('#e4b494', 'skin', '#e08a7a'), arm_skin=dict(base='#e4b494', kind='fur', tip='#d8a080'), nose=('#e08a7a', 'skin', '#d06a6a'),
                 beard=dict(base='#c8501e', kind='hair', tip='#e8803a'), beardtuft=('#c8501e', 'fur'),
                 shirt=('#f0ece0', 'embroidery', '#c82a20', '#202020'), roll=('#e8e2d0', 'cloth'), apron=('#e8e2d0', 'cloth'), sash=('#b02a20', 'cloth'),
                 towel=('#f4f0e6', 'cloth'), sharovary=('#2a3a6a', 'cloth'), shoe=('#2a1a12', 'leather'), horn=dict(base='#d8c8a8', kind='horn', tip='#f8f0e0')),
    'dulia': dict(skin=('#e2ab8a', 'skin', '#d4806e'), robe=('#e8cc5a', 'cloth'), scarf=('#f2e09a', 'cloth'), shoe=('#4a2a1a', 'leather'),
                  trousers=('#7a6a3a', 'cloth')),
    'round': dict(skin=('#cf5c62', 'skin', '#e07a7a'), nose=('#8e4c8c', 'skin', '#b070a8'), ear=('#cf5c62', 'skin', '#ee9a9a'),
                  horn=dict(base='#e0d8c8', kind='horn', tip='#fff8ec'), belt=('#1c1618', 'leather'), buckle=('#c8b048', 'metal'),
                  trousers=('#2a2430', 'cloth'), shoe=('#5a3420', 'leather'), gold=('#e8b830', 'metal'), arrowtip=('#a03a44', 'leather')),
    'shuler': dict(fur=dict(base='#7a2030', kind='fur', tip='#9a3040'), skin=('#8a2838', 'skin', '#a83848'), hoof=('#1a1012', 'hoof'),
                   horn=dict(base='#5a4a40', kind='horn', tip='#d8c8b0'), shirt=('#e8e0cc', 'cloth'), vest=('#3a3a2a', 'check', '#5a4a2a'),
                   trousers=('#4a4a52', 'stripes', '#2a2a30'), cuffw=('#f0ead8', 'cloth'), tie=('#c02020', 'polka', '#f0e0c0'),
                   cap=('#2a2a34', 'cloth'), visor=('#141418', 'leather'), flower=('#d02020', 'plain'), arrowtip=('#5a1020', 'leather')),
}
WITCH_VARIANTS = [
    {},
    dict(skin=('#a8b08a', 'skin', '#8a9a6a'), dress=('#3a1a1a', 'polka', '#8a6a3a'), hair=dict(base='#3a2a20', kind='hair', tip='#6a5040'),
         hat=('#2a1a10', 'cloth'), shawl=('#3a4a2a', 'flowers', '#e0a030', '#c03030'), bodice=('#2a1a10', 'cloth')),
    dict(skin=('#b0a890', 'skin', '#9a8a70'), dress=('#1a2a2a', 'check', '#3a4a3a'), hair=dict(base='#c86a2a', kind='hair', tip='#e8a050'),
         hat=('#1a1a2a', 'stripes', '#3a2a4a'), shawl=('#2a2a5a', 'flowers', '#e0e0f0', '#e04060'), bodice=('#1a1a30', 'cloth')),
]


# ================================================================ обличчя та дрібниці (малюються поверх граней)
def blush(p, cx, cy, rx, ry, c, k=0.35):
    c = rgb(c)
    for Y in range(p.y0, p.y0 + p.h):
        for X in range(p.x0, p.x0 + p.w):
            u = (X + 0.5 - p.x0) / S - cx
            v = (Y + 0.5 - p.y0) / S - cy
            d = (u / rx) ** 2 + (v / ry) ** 2
            if d <= 1:
                a = k * (1 - d)
                p.img[Y, X, :3] = p.img[Y, X, :3] * (1 - a) + [a * cc for cc in c]


def brow(p, cx, cy, r, c, angry=0.5, width=2, mirror=False):
    s = -1 if mirror else 1
    p.line(cx - s * r * 1.3, cy - r * 1.25 - angry * r * 0.5, cx + s * r * 1.1, cy - r * 1.05 + angry * r * 0.5, c, width=width)


def eyes2(p, P, look=(0, 0), angry=0.5):
    (lx, ly, lr), (rx, ry, rr) = P['eyes']
    p.eye(lx, ly, lr, rgb(P['iris']), look=look)
    p.eye(rx, ry, rr, rgb(P['iris']), look=look)
    brow(p, lx, ly, lr, P['brow'], angry)
    brow(p, rx, ry, rr, P['brow'], angry, mirror=True)


def draw_face(img, c, face, rect, rnd, kind, pal, P):
    fl = c['flags']
    w, h, d = c['s']
    p = Pen(img, rect)
    X0, Y0, W_, H_ = rect
    f = fl.get('face')
    if f and face == 'north':
        if f == 'cyclops':
            cx, cy, r = P['eyes'][0]
            blush(p, cx, cy, r * 1.6, r * 1.35, (120, 80, 10), 0.4)
            p.eye(cx, cy, r, rgb(P['iris']), look=(0.2, 0.1))
            p.line(cx - r * 1.5, cy - r * 1.1, cx + r * 1.5, cy - r * 1.1, P['brow'], width=3)
            p.line(cx - r * 1.2, cy - r * 1.35, cx + r * 1.2, cy - r * 1.35, P['brow'], width=2)
            for i in range(2):  # зморшки на лобі
                p.line(2.0, 0.25 + i * 0.3, w - 2.0, 0.25 + i * 0.3, '#b08a20')
            p.ellipse(w / 2 - 0.6, h - 1.1, 0.25, 0.3, (60, 30, 10))
            p.ellipse(w / 2 + 0.6, h - 1.1, 0.25, 0.3, (60, 30, 10))
        elif f == 'pig':
            eyes2(p, P, look=(0.1, 0), angry=0.2)
            blush(p, 1.0, h - 1.2, 1.0, 0.7, (240, 90, 100), 0.5)
            blush(p, w - 1.0, h - 1.2, 1.0, 0.7, (240, 90, 100), 0.5)
        elif f == 'black':
            eyes2(p, P, look=(-0.2, 0.1), angry=1.0)
            p.ellipse(w / 2 - 0.5, h - 1.0, 0.2, 0.25, (10, 8, 10))
            p.ellipse(w / 2 + 0.5, h - 1.0, 0.2, 0.25, (10, 8, 10))
            p.line(0.8, 0.6, 1.8, 1.0, (60, 50, 66))  # шрам
        elif f == 'shaggy':
            for (x, y, r) in P['eyes']:  # козячі очі: жовті з поперечною зіницею
                p.ellipse(x, y, r, r * 0.8, rgb(P['iris']))
                p.rect(x - r * 0.75, y - r * 0.18, r * 1.5, r * 0.36, (16, 12, 8))
                p.put(x - r * 0.4, y - r * 0.45, (255, 255, 230))
            p.ellipse(w / 2 - 0.6, h - 1.0, 0.3, 0.25, (30, 18, 8))
            p.ellipse(w / 2 + 0.6, h - 1.0, 0.3, 0.25, (30, 18, 8))
        elif f == 'shuler':
            eyes2(p, P, look=(0.35, 0), angry=0.1)
            for (x, y, r) in P['eyes']:  # хитро примружені
                p.rect(x - r * 1.05, y - r * 0.9, r * 2.1, r * 0.45, pal['skin'][0])
                p.line(x - r, y - r * 0.45, x + r, y - r * 0.45, (40, 10, 14))
            # тонкі вуса, закручені догори
            for s in (-1, 1):
                x0 = w / 2 + s * 0.2
                p.line(x0, h - 0.5, w / 2 + s * 2.2, h - 0.85, (20, 10, 10))
                p.line(w / 2 + s * 2.2, h - 0.85, w / 2 + s * 2.45, h - 1.35, (20, 10, 10))
            p.ellipse(w / 2, h - 1.25, 0.4, 0.3, (100, 24, 36))
        elif f == 'host':
            for x in (2.1, 5.9):
                p.eye(x, 3.05, 0.75, (70, 110, 160), look=(0, 0.1))
            blush(p, 1.2, 4.4, 1.1, 0.8, (230, 100, 90), 0.55)
            blush(p, 6.8, 4.4, 1.1, 0.8, (230, 100, 90), 0.55)
            for i in range(2):
                p.line(2.2, 0.8 + i * 0.4, 5.8, 0.8 + i * 0.4, (200, 140, 120))
        elif f == 'fist':
            # над рядками пальців — очиці під кущистими бровами, складки шкіри
            for x in (1.9, 5.3):
                p.eye(x, 1.3, 0.95, (110, 70, 30), look=(0.3, 0.4))
            brow(p, 1.9, 1.3, 0.95, (150, 90, 60), 0.6)
            brow(p, 5.3, 1.3, 0.95, (150, 90, 60), 0.6, mirror=True)
        elif f == 'round':
            # великі очі в темно-синіх «тінях», насуплені брови, рот-усмішка від вуха до вуха (під носом)
            for x, s_ in ((2.6, 1), (6.4, -1)):
                p.ellipse(x, 2.1, 1.95, 1.65, (40, 50, 140))
                p.eye(x, 2.15, 1.35, (60, 40, 20), look=(0.4 * s_, 0.2))
                p.line(x - 1.7 * s_, 0.35, x + 1.3 * s_, 0.85, (90, 24, 30), width=2)
            p.rect(0.6, 4.6, 7.8, 1.1, (60, 10, 16))
            p.rect(0.2, 4.0, 0.7, 0.8, (60, 10, 16))
            p.rect(8.1, 4.0, 0.7, 0.8, (60, 10, 16))
            for i in range(8):
                p.rect(1.0 + i * 0.9, 4.65, 0.7, 0.6, (246, 236, 190))
        elif f == 'round_low':
            # нижня губа усмішки й ямочки
            p.line(0.6, 0.2, w - 0.6, 0.2, (120, 30, 40))
            p.put(0.9, 0.0, (120, 30, 40))
            p.put(w - 0.9, 0.0, (120, 30, 40))
        elif f == 'pot':
            # вирізане зле обличчя: темні прорізи з жаром усередині
            for x, s in ((1.8, 1), (5.4, -1)):
                p.ellipse(x, 2.4, 1.0, 0.7, (30, 12, 6))
                p.ellipse(x, 2.5, 0.55, 0.4, (240, 170, 40))
                p.line(x - 1.1 * s, 1.2, x + 0.9 * s, 1.8, (40, 16, 8), width=2)
            for i in range(9):
                x = 1.0 + i * 0.6
                p.rect(x, 4.4, 0.6, 1.4, (30, 12, 6))
                p.rect(x + 0.1, 4.6 + (0.5 if i % 2 else 0), 0.35, 0.5, (230, 220, 190))
            for _ in range(5):  # тріщини
                x0, y0 = rnd.uniform(0.5, w - 0.5), rnd.uniform(0.3, h - 0.5)
                p.line(x0, y0, x0 + rnd.uniform(-1, 1), y0 + rnd.uniform(0.3, 1.2), (90, 40, 20))
        elif f.startswith('witch'):
            ir = {'witch1': (120, 220, 80), 'witch2': (230, 120, 40)}.get(f, (240, 220, 40))
            for x in (1.6, 4.4):
                p.eye(x, 3.2, 0.8, ir, look=(0.2, 0))
            brow(p, 1.6, 3.2, 0.8, (60, 50, 60), 0.9)
            brow(p, 4.4, 3.2, 0.8, (60, 50, 60), 0.9, mirror=True)
            for i in range(3):  # зморшки
                p.line(1.0, 0.7 + i * 0.4, w - 1.0, 0.8 + i * 0.4, (90, 100, 70))
            p.line(0.4, 3.6, 0.8, 4.4, (90, 100, 70))
            p.line(w - 0.4, 3.6, w - 0.8, 4.4, (90, 100, 70))
            p.ellipse(4.9, 4.7, 0.3, 0.3, (110, 90, 60))  # бородавка
    if f == 'crow' and face in ('west', 'east'):
        p.eye(d * 0.35 if face == 'west' else d * 0.65, 1.1, 0.55, (230, 200, 40))
    # рот: верхні зуби на голові, піднебіння знизу; на щелепі — язик і нижні зуби
    if fl.get('mouth_up'):
        if face == 'bottom':  # рядки грані знизу йдуть від задньої стінки до передньої
            p.rect(0, d * 0.3, w, d * 0.7, MOUTH)
            p.shade(0, d * 0.3, w, d * 0.3, 0.6)
        elif face == 'north':
            n = max(3, int(w / 0.9))
            fangs = kind in ('black', 'cyclops', 'shaggy', 'shuler')
            for i in range(n):
                x = 0.5 + i * (w - 1.0) / n
                fang = fangs and i in (0, n - 1)
                col = GOLD if kind == 'shuler' and i == 1 else TOOTH
                p.rect(x + 0.05, h - (0.75 if fang else 0.45), (w - 1.0) / n - 0.1, 0.75 if fang else 0.45, col)
    if fl.get('mouth_low'):
        if face == 'top':
            p.rect(0, 0, w, d, MOUTH)
            p.ellipse(w / 2, d * 0.55, w * 0.32, d * 0.3, TONGUE)
        elif face == 'north' and kind != 'host':
            n = max(3, int(w / 1.0))
            for i in range(n):
                x = 0.5 + i * (w - 1.0) / n
                if i % 2 == 0 or kind in ('cyclops', 'black'):
                    p.rect(x + 0.05, 0, (w - 1.0) / n - 0.15, 0.4, TOOTH)
    if fl.get('lash') and face == 'north':
        p.line(0, h - 0.15, w, h - 0.15, LASH, width=2)
        for i in range(int(w / 0.5)):
            p.put(i * 0.5 + 0.2, h - 0.4, LASH)
    if fl.get('snout') and face == 'north':
        p.ellipse(w * 0.3, h * 0.5, w * 0.12, h * 0.25, (90, 30, 40))
        p.ellipse(w * 0.7, h * 0.5, w * 0.12, h * 0.25, (90, 30, 40))
        p.line(0.3, h * 0.12, w - 0.3, h * 0.12, (255, 240, 240))
    if fl.get('bands'):
        if face in ('top',):
            p.rect(0.2, 0.2, w - 0.4, d - 0.4, FOAM)
            for _ in range(6):
                p.ellipse(rnd.uniform(0.4, w - 0.4), rnd.uniform(0.4, d - 0.4), 0.25, 0.25, (255, 252, 240))
        elif face != 'bottom':
            p.rect(0, h * 0.12, 10, 0.5, BAND)
            p.rect(0, h * 0.72, 10, 0.5, BAND)
            p.rect(0, 0, 10, 0.5, FOAM)  # піна через край
    if fl.get('pips'):
        n = {'north': 1, 'south': 6, 'west': 2, 'east': 5, 'top': 3, 'bottom': 4}[face]
        ww = d if face in ('west', 'east') else w
        hh_ = d if face in ('top', 'bottom') else h
        spots = {1: [(.5, .5)], 2: [(.25, .25), (.75, .75)], 3: [(.25, .25), (.5, .5), (.75, .75)], 4: [(.25, .25), (.75, .25), (.25, .75), (.75, .75)],
                 5: [(.25, .25), (.75, .25), (.5, .5), (.25, .75), (.75, .75)], 6: [(.25, .2), (.75, .2), (.25, .5), (.75, .5), (.25, .8), (.75, .8)]}[n]
        for (u, v) in spots:
            p.ellipse(u * ww, v * hh_, 0.2, 0.2, (180, 20, 20) if n == 1 else (20, 20, 20))
    if fl.get('fingers') and face not in ('top', 'bottom'):
        ww = d if face in ('west', 'east') else w
        n = 4 if ww >= 1.4 else 2
        for i in range(1, n):  # щілини між пальцями — прозорі
            x = int(round(i * ww / n * S))
            img[Y0 + int(H_ * 0.3):Y0 + H_, X0 + max(0, x - 1):X0 + x, 3] = 0
        if fl.get('claws'):
            img[Y0 + max(0, H_ - 2):Y0 + H_, X0:X0 + W_, :3] = rgb(COMMON['claw'])
    if fl.get('nails') and face == 'bottom':
        for i in range(int(w * 2)):
            for j in range(int(d * 2)):
                if (i + j) % 3 == 0:
                    p.put(i * 0.5 + 0.25, j * 0.5 + 0.25, (170, 170, 175))
    if fl.get('claws_line') and face == 'north':
        p.line(0, h - 0.1, w, h - 0.1, (20, 20, 20))
    if fl.get('vest') and face == 'north':
        # жилетка розстебнута: сорочка посередині, ґудзики, ланцюжок годинника з кишеньки
        p.rect(w / 2 - 0.9, 0, 1.8, h, pal['shirt'][0])
        p.line(w / 2 - 0.9, 0, w / 2 - 0.9, h, (30, 30, 20))
        p.line(w / 2 + 0.9, 0, w / 2 + 0.9, h, (30, 30, 20))
        for i in range(4):
            p.ellipse(w / 2 + 1.3, 1.5 + i * 1.5, 0.2, 0.2, (220, 200, 120))
        p.rect(0.5, h - 2.6, 1.6, 0.35, (30, 30, 20))  # кишенька
        for i in range(12):
            t = i / 11
            p.put(1.3 + t * (w / 2 - 2.2), h - 2.4 + math.sin(t * math.pi) * 1.0, (240, 200, 60))
    if fl.get('laces') and face == 'north':
        for i in range(5):
            y = 1.8 + i * 1.3
            p.line(w / 2 - 0.8, y, w / 2 + 0.8, y + 0.8, (200, 190, 160))
            p.line(w / 2 + 0.8, y, w / 2 - 0.8, y + 0.8, (200, 190, 160))
    if fl.get('apron') and face == 'north':
        p.rect(w * 0.25, h * 0.5, w * 0.5, h * 0.22, (210, 200, 180))
        p.line(w * 0.25, h * 0.5, w * 0.75, h * 0.5, (150, 140, 120))
        for _ in range(5):  # плями від пива й борщу
            blush(p, rnd.uniform(0.5, w - 0.5), rnd.uniform(1, h - 1), rnd.uniform(0.4, 0.9), rnd.uniform(0.3, 0.6), (150, 90, 50), 0.35)
    if fl.get('towel') and face != 'top' and face != 'bottom':
        ww = d if face in ('west', 'east') else w
        for y in (h - 1.4, h - 0.8):
            for i in range(int(ww / 0.6) + 1):
                p.rect(i * 0.6, y, 0.3, 0.3, (200, 30, 30))
        p.line(0, h - 1.7, ww, h - 1.7, (200, 30, 30))
    if fl.get('fringe') and face == 'north':
        for x in range(0, W_, 2):
            img[Y0 + max(0, H_ - 3):Y0 + H_, X0 + x, 3] = 0
    if fl.get('knuckle') and face == 'north':
        # зігнутий палець спереду: суглоб посередині, нігтик на кінці, тінь знизу
        p.line(0, h - 0.1, w, h - 0.1, (176, 106, 88))
        p.line(0, 0.05, w, 0.05, (240, 196, 172))
        for dx in (-0.3, 0, 0.3):
            p.line(w * 0.45 + dx, h * 0.25, w * 0.45 + dx, h * 0.7, (190, 120, 100))
        p.rect(w - 1.1, h * 0.2, 0.8, h * 0.6, (246, 210, 196))
        p.line(w - 1.2, h * 0.2, w - 1.2, h * 0.8, (190, 120, 100))
    if fl.get('nail'):
        if face == 'north':  # подушечка пальця з нігтем зверху
            p.rect(0.3, 0, w - 0.6, h * 0.45, (248, 214, 200))
            p.line(0.3, h * 0.45, w - 0.3, h * 0.45, (190, 120, 100))
        elif face == 'top':
            p.rect(0.4, 0.1, w - 0.8, 1.3, (248, 214, 200))
            p.line(0.4, 1.4, w - 0.4, 1.4, (190, 120, 100))
        elif face in ('west', 'east'):
            for xx in (d * 0.35, d * 0.65):
                p.line(xx, h * 0.3, xx, h * 0.7, (190, 120, 100))
    if fl.get('folds') and face not in ('top', 'bottom'):
        ww = d if face in ('west', 'east') else w
        for i in range(1, int(ww / 1.2) + 1):
            p.shade(i * 1.2 - 0.25, 0, 0.5, h, 0.84)
    if fl.get('bumpy'):
        ww = d if face in ('west', 'east') else w
        hh_ = d if face in ('top', 'bottom') else h
        for _ in range(4):
            p.put(rnd.uniform(0.3, ww - 0.3), rnd.uniform(0.3, hh_ - 0.3), (120, 60, 116))
    if fl.get('ring') and face not in ('top', 'bottom'):
        ww = d if face in ('west', 'east') else w
        p.rect(0.5, 0.5, ww - 1.0, h - 1.0, (0, 0, 0), a=0)
    if fl.get('wart') and face == 'east':
        p.ellipse(d * 0.5, h * 0.4, 0.22, 0.22, (110, 100, 60))
    if fl.get('bald') and face == 'top':
        blush(p, w * 0.35, d * 0.35, w * 0.25, d * 0.2, (255, 240, 225), 0.6)
    if fl.get('brows') and face == 'north':
        img[Y0:Y0 + H_, X0 + W_ // 2 - 3:X0 + W_ // 2 + 3, 3] = 0
    if fl.get('cuff_emb') and face == 'top':
        img[Y0 + 3:Y0 + H_ - 3, X0 + 3:X0 + W_ - 3, :3] = (30, 10, 10)  # халява порожня всередині


# ================================================================ Java
# шаблон класу моделі (анімації) — у сусідньому файлі, плейсхолдери %...% підставляє java_model
JAVA_TMPL = open(os.path.join(HERE, 'mill_guest_model.java.tmpl'), encoding='utf-8').read()


def paths_of(bones):
    by = {b['name']: b for b in bones}

    def path(n):
        out = []
        while n is not None:
            out.append(n)
            n = by[n]['parent']
        return '/'.join(reversed(out))

    return [('"' + path(r) + '"') if r in by else 'null' for r in ROLES]


def java_model(all_bones, sizes, extra=''):
    layers = '\n\n'.join(hd.java_layer(i, b, *sizes[i]) for i, b in enumerate(all_bones)) + extra
    locs = ',\n\t\t\t'.join(f'new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_{k}"), "main")' for k in KINDS)
    paths = ',\n'.join('\t\t{' + ', '.join(paths_of(b)) + '}' for b in all_bones)
    idx = '\n'.join(f'\tstatic final int {r.upper()} = {i};' for i, r in enumerate(ROLES))
    roles = ', '.join(f'"{r}"' for r in ROLES)
    return (JAVA_TMPL.replace('%LOCS%', locs).replace('%ROLES%', roles).replace('%PATHS%', paths).replace('%IDX%', idx).replace('%NROLES%', str(len(ROLES)))
            .replace('%LAYERS%', layers))


# ================================================================ збірка
BUILDERS = dict(boots=build_boots, scarecrow=build_scarecrow, crow=build_crow, witch=build_witch, broom=build_broom, host=build_host, dulia=build_dulia,
                round=build_round)


def build(k):
    m = M()
    if k in DEVILS:
        build_devil(m, k, DEVILS[k])
    else:
        BUILDERS[k](m)
    return m.B


def make_texture(k, bones, TW, TH, pal_over=None, seed_add=0):
    pal = dict(COMMON)
    pal.update(PAL[k])
    if pal_over:
        pal.update(pal_over)
    P = DEVILS.get(k, {})
    extra = lambda img, c, face, rect, rnd: draw_face(img, c, face, rect, rnd, k, pal, P)  # noqa: E731
    return hd.texture(bones, pal, TW, TH, KINDS.index(k) * 31 + 7 + seed_add, extra=extra)


def pack_any(bones):
    for TW, TH in ((128, 128), (128, 192), (192, 192), (256, 256)):
        try:
            hd.pack(bones, TW, TH)
            return TW, TH
        except AssertionError:
            continue
    raise SystemExit('не влазить')


# пози для рендера (додаткові кути до спокою)
POSES = {
    'dance': {'all': dict(pos=(0, 3, 0)), 'right_leg': (-1.4, 0, 0), 'left_leg': (-0.9, 0, 0), 'left_shin': (1.6, 0, 0), 'right_arm': (-1.45, -0.6, 0),
              'left_arm': (-1.45, 0.6, 0), 'right_fore': (-0.3, -1.3, 0), 'left_fore': (-0.3, 1.3, 0), 'jaw': (0.3, 0, 0)},
    'drink': {'right_arm': (-1.75, 0.25, 0), 'right_fore': (-1.6, 0, 0), 'head': (-0.45, 0, 0), 'jaw': (0.25, 0, 0)},
    'laugh': {'body': (-0.25, 0, 0), 'head': (-0.35, 0, 0), 'jaw': (0.55, 0, 0), 'left_arm': (-0.9, 0, 0), 'left_fore': (-1.4, 0.6, 0),
              'right_arm': (-0.8, 0, 0), 'right_fore': (-0.6, 0, 0)},
    'shuffle': {'body': (0.35, 0, 0), 'head': (0.35, 0, 0), 'right_arm': (-1.1, -0.4, 0), 'left_arm': (-1.1, 0.5, 0), 'right_fore': (-0.55, 0, 0),
                'left_fore': (-0.55, 0, 0)},
}

if __name__ == '__main__':
    os.makedirs(TEX, exist_ok=True)
    all_bones, sizes, imgs = [], [], {}
    for k in KINDS:
        bones = build(k)
        TW, TH = pack_any(bones)
        all_bones.append(bones)
        sizes.append((TW, TH))
        img = make_texture(k, bones, TW, TH)
        imgs[k] = img
        img.save(os.path.join(TEX, f'mill_guest_{k}.png'))
        if k == 'witch':
            for v in (1, 2):
                make_texture(k, bones, TW, TH, WITCH_VARIANTS[v], v * 101).save(os.path.join(TEX, f'mill_guest_witch_{v}.png'))
        print(k, TW, TH, sum(len(b['cubes']) for b in bones), 'кубиків')
    # наперстки: три дерев'яні ковпачки й кулька (шар createBodyLayer14 = MillGuestModel.THIMBLE)
    tm = M()
    cup = tm.bone('cup', None, (0, 24, 0))
    tm.cube(cup, 'cup', -1.8, -4.4, -1.8, 3.6, 4.0, 3.6, 'cupw')
    tm.cube(cup, 'rim', -2.2, -0.6, -2.2, 4.4, 0.6, 4.4, 'cupw')
    tm.cube(cup, 'knob', -0.7, -5.2, -0.7, 1.4, 0.8, 1.4, 'cupd')
    ball = tm.bone('ball', None, (0, 24, 0))
    tm.cube(ball, 'ball', -0.8, -1.6, -0.8, 1.6, 1.6, 1.6, 'ballm')
    hd.pack(tm.B, 32, 32)
    hd.texture(tm.B, dict(cupw=('#8a5a32', 'wood'), cupd=('#5a3a20', 'wood'), ballm=('#c8302a', 'plain')), 32, 32, 5).save(
        os.path.join(TEX, 'mill_thimble.png'))
    extra = '\n\n' + hd.java_layer(14, tm.B, 32, 32)
    open(os.path.join(JAVA, 'client/model/MillGuestModel.java'), 'w', encoding='utf-8').write(java_model(all_bones, sizes, extra))

    # ---- рендер: усі в спокої + кілька дій + три відьми
    cells = []
    for k, bones in zip(KINDS, all_bones):
        cells.append((hd.render(bones, imgs[k], yaw=-30, pitch=12, ppu=9, hidden={'mug', 'dice', 'lid'}), k))
    hd.sheet(cells, 7, 'Нечисть корчми «Млин» — нові моделі й текстури').convert('RGB').save(os.path.join(HERE, 'mill_preview.png'))
    acts = []
    for k, pose in (('cyclops', 'dance'), ('host', 'drink'), ('black', 'laugh'), ('shuler', 'shuffle'), ('pig', 'drink'), ('shaggy', 'dance'),
                    ('witch', 'laugh'), ('dulia', 'dance')):
        bones = all_bones[KINDS.index(k)]
        hide = {'dice', 'lid'} | (set() if pose == 'drink' else {'mug'})
        acts.append((hd.render(bones, imgs[k], yaw=-35, pitch=10, ppu=9, hidden=hide, pose=POSES[pose]), f'{k} — {pose}'))
    hd.sheet(acts, 4, 'Пози: гопак, кухоль, регіт, наперстки').convert('RGB').save(os.path.join(HERE, 'mill_poses_preview.png'))
    wb = all_bones[KINDS.index('witch')]
    wv = []
    for v in range(3):
        im = imgs['witch'] if v == 0 else Image.open(os.path.join(TEX, f'mill_guest_witch_{v}.png'))
        wv.append((hd.render(wb, im, yaw=-30, pitch=12, ppu=10, hidden={'mug', 'dice', 'lid'}), f'відьма {v + 1}'))
    hd.sheet(wv, 3, 'Три відьми млина').convert('RGB').save(os.path.join(HERE, 'mill_witches_preview.png'))

    NAMES = [('Walking Boots', 'Чоботи'), ('Scarecrow', 'Опудало'), ('Crow', 'Ворона'), ('Witch', 'Відьма'), ('Witches on a Broom', 'Відьми на мітлі'),
             ('One-Eyed Devil', 'Одноокий біс'), ('Piglet Devil', 'Біс-порося'), ('Pig Devil', 'Свинячий біс'), ('Black Devil', 'Чорний біс'),
             ('Shaggy Devil', 'Кудлатий біс'), ('Mill Innkeeper', 'Корчмар'), ('Dulia', 'Дуля'), ('Round Devil', 'Круглий біс'),
             ('Thimble Rigger', 'Шулер-наперсточник')]
    LANG = {'entity.mythology_olenchik.mill_guest': ('Mill Tavern Guest', 'Гість корчми «Млин»'), 'entity.mythology_olenchik.mill': ('Rising Mill', 'Млин')}
    for i, n in enumerate(NAMES):
        LANG[f'entity.mythology_olenchik.mill_guest.{i}'] = n
    A = os.path.join(WS, 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'lang')
    for fn, i in (('en_us.json', 0), ('uk_ua.json', 1)):
        p = os.path.join(A, fn)
        data = json.load(open(p, encoding='utf-8'), object_pairs_hook=OrderedDict) if os.path.exists(p) else OrderedDict()
        for kk, v in LANG.items():
            data[kk] = v[i]
        with open(p, 'w', encoding='utf-8') as f:
            json.dump(data, f, ensure_ascii=False, indent=2)
    print('done', len(KINDS))
