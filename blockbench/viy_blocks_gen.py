"""Ассети блоків історії Вія: письмовий стіл, поворотне дзеркало, ворот заслони (з ланцюгом і без). Текстури 16×16.
  python viy_blocks_gen.py
"""
import json
import os

from PIL import Image

from undeadkit import ASSETS, h

MOD = 'mythology_olenchik'
BS, BM, IM, TB = (os.path.join(ASSETS, p) for p in ('blockstates', 'models/block', 'models/item', 'textures/block/grave'))
ROT = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def wj(path, obj):
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def tex(name, fn):
    im = Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), tuple(int(max(0, min(255, v))) for v in fn(x, y)) + (255,))
    im.save(os.path.join(TB, name + '.png'))


def mirror_glass(x, y):
    if x in (0, 15) or y in (0, 15):
        return (120, 96, 54)
    if x in (1, 14) or y in (1, 14):
        return (176, 142, 70)
    base = 150 + 40 * ((x + 16 - y) % 9 < 2) - (y * 2)
    c = (base - 10, base, base + 14)
    if h(x, y, 19) == 0:
        c = (96, 98, 104)  # темна пляма амальгами
    return c


def paper(x, y):
    if y in (3, 6, 9, 12) and 2 <= x <= 13 and h(x, y, 4):
        return (70, 60, 52)
    return (222, 210, 180) if (x + y) % 7 else (206, 194, 162)


tex('mirror_glass', mirror_glass)
tex('desk_paper', paper)


def el(fr, to, t, faces=None, rot=None):
    f = {s: {'texture': t} for s in (faces or ('north', 'south', 'east', 'west', 'up', 'down'))}
    d = {'from': fr, 'to': to, 'faces': f}
    if rot:
        d['rotation'] = rot
    return d


G = MOD + ':block/grave/'
# стіл: стільниця, тумба з шухлядами, ніжки, аркуші й чорнильниця
desk = [el([0, 13, 0], [16, 15, 16], '#top'), el([1, 0, 1], [7, 13, 15], '#wood'), el([13, 0, 1], [15, 13, 3], '#wood'),
        el([13, 0, 13], [15, 13, 15], '#wood'), el([1.5, 9, 0.6], [6.5, 12, 1], '#drawer', faces=('north',)),
        el([1.5, 5, 0.6], [6.5, 8, 1], '#drawer', faces=('north',)), el([1.5, 1, 0.6], [6.5, 4, 1], '#drawer', faces=('north',)),
        el([6, 15, 4], [12, 15.2, 11], '#paper', rot={'angle': 22.5, 'axis': 'y', 'origin': [9, 15, 8]}),
        el([2, 15, 9], [4, 17, 11], '#ink'), el([3, 17, 10], [3.3, 21, 10.3], '#quill', rot={'angle': 22.5, 'axis': 'z', 'origin': [3, 17, 10]})]
wj(os.path.join(BM, 'pysmovyi_stil.json'), {'parent': 'block/block', 'textures': {
    'particle': 'minecraft:block/dark_oak_planks', 'top': 'minecraft:block/stripped_dark_oak_log', 'wood': 'minecraft:block/dark_oak_planks',
    'drawer': 'minecraft:block/spruce_planks', 'paper': G + 'desk_paper', 'ink': 'minecraft:block/black_concrete', 'quill': 'minecraft:block/white_wool'},
    'elements': desk})

# дзеркало: підставка, вісь, рама навскіс (45°), скло з одного боку
tilt = {'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]}
mirror = [el([3, 0, 3], [13, 2, 13], '#base'), el([7, 2, 7], [9, 4, 9], '#iron'),
          el([1, 4, 7], [15, 16, 8], {'n': '#glass'}['n'], faces=('north',), rot=tilt),
          el([1, 4, 8], [15, 16, 9], '#frame', rot=tilt), el([0.5, 3.5, 7], [15.5, 4, 9], '#frame', rot=tilt)]
wj(os.path.join(BM, 'obertove_dzerkalo.json'), {'parent': 'block/block', 'textures': {
    'particle': G + 'mirror_glass', 'glass': G + 'mirror_glass', 'frame': 'minecraft:block/spruce_planks', 'base': 'minecraft:block/polished_deepslate',
    'iron': 'minecraft:block/iron_block'}, 'elements': mirror})


def winch(repaired):
    e = [el([1, 0, 3], [3, 14, 13], '#post'), el([13, 0, 3], [15, 14, 13], '#post'), el([0, 0, 2], [16, 2, 14], '#post'),
         el([3, 6, 5], [13, 12, 11], '#drum'), el([15, 8, 7], [16, 10, 9], '#iron'), el([15.5, 4, 7.5], [16.5, 14, 8.5], '#iron')]
    if repaired:
        e += [el([4, 5.8, 4.8], [12, 12.2, 11.2], '#chain', faces=('north', 'south', 'up')), el([7.5, 12, 7.5], [8.5, 16, 8.5], '#chain')]
    else:
        e += [el([6, 0, 1], [10, 1, 4], '#chain', faces=('up',))]
    return {'parent': 'block/block', 'textures': {'particle': 'minecraft:block/iron_block', 'post': 'minecraft:block/dark_oak_log',
            'drum': 'minecraft:block/stripped_spruce_log', 'iron': 'minecraft:block/iron_block', 'chain': 'minecraft:block/chain'}, 'elements': e}


wj(os.path.join(BM, 'vorit_zaslony.json'), winch(False))
wj(os.path.join(BM, 'vorit_zaslony_repaired.json'), winch(True))


def var(model, r):
    v = {'model': MOD + ':block/' + model}
    if r:
        v['y'] = r
    return v


wj(os.path.join(BS, 'pysmovyi_stil.json'), {'variants': {'facing=' + f: var('pysmovyi_stil', r) for f, r in ROT.items()}})
wj(os.path.join(BS, 'obertove_dzerkalo.json'), {'variants': {'facing=' + f: var('obertove_dzerkalo', r) for f, r in ROT.items()}})
wj(os.path.join(BS, 'vorit_zaslony.json'), {'variants': {'facing=%s,repaired=%s' % (f, str(rp).lower()): var('vorit_zaslony' + ('_repaired' if rp else ''), r)
                                                        for f, r in ROT.items() for rp in (False, True)}})
for b in ('pysmovyi_stil', 'obertove_dzerkalo', 'vorit_zaslony'):
    wj(os.path.join(IM, b + '.json'), {'parent': MOD + ':block/' + b})

LANG = {'uk_ua': {'block.mythology_olenchik.pysmovyi_stil': 'Письмовий стіл', 'block.mythology_olenchik.obertove_dzerkalo': 'Поворотне дзеркало',
                  'block.mythology_olenchik.vorit_zaslony': 'Ворот заслони'},
        'en_us': {'block.mythology_olenchik.pysmovyi_stil': 'Writing Desk', 'block.mythology_olenchik.obertove_dzerkalo': 'Turning Mirror',
                  'block.mythology_olenchik.vorit_zaslony': 'Shutter Winch'}}
for code, add in LANG.items():
    p = os.path.join(ASSETS, 'lang', code + '.json')
    d = json.load(open(p, encoding='utf-8'))
    d.update(add)
    wj(p, d)
print('ok')
