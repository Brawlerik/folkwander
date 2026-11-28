"""
Ресурси селищ: текстури (PIL), blockstates, моделі, рецепти, лут, теги, світогенерація, переклади.
Запуск: python settlement_gen.py [--no-mcreator] [--worldgen-only]
--no-mcreator — не чіпати mythology_olenchik.mcreator (якщо MCreator відкритий).
"""
import os
import sys
import json
import random
from collections import OrderedDict

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WS = os.path.dirname(HERE)
RES = os.path.join(WS, 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'mythology_olenchik')
D = os.path.join(RES, 'data', 'mythology_olenchik')
MC = os.path.join(RES, 'data', 'minecraft')
NS = 'mythology_olenchik'

C = lambda s: tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
T = (0, 0, 0, 0)
rnd = random.Random(31)



def worldgen():
    BIOMES = ['beach', 'mangrove_swamp', 'river', 'plains', 'sunflower_plains', 'forest', 'birch_forest', 'old_growth_birch_forest', 'dark_forest', 'swamp', 'flower_forest', 'cherry_grove',
              'taiga', 'old_growth_pine_taiga', 'old_growth_spruce_taiga', 'meadow', 'windswept_forest', 'windswept_hills', 'savanna', 'savanna_plateau',
              'windswept_savanna', 'desert', 'badlands', 'wooded_badlands', 'snowy_plains', 'snowy_taiga', 'ice_spikes']
    jdump(os.path.join(D, 'tags', 'worldgen', 'biome', 'has_settlement.json'), {'replace': False, 'values': ['minecraft:' + x for x in BIOMES]})
    jdump(os.path.join(D, 'worldgen', 'structure', 'settlement.json'), {
        'type': NS + ':settlement', 'biomes': '#' + NS + ':has_settlement', 'step': 'top_layer_modification', 'spawn_overrides': {}, 'terrain_adaptation': 'none'})
    jdump(os.path.join(D, 'worldgen', 'structure_set', 'settlements.json'), {
        'structures': [{'structure': NS + ':settlement', 'weight': 1}],
        'placement': {'type': 'minecraft:random_spread', 'spacing': 26, 'separation': 12, 'salt': 51732961}})
    # This override belongs to settlement generation, including --worldgen-only runs.
    import runpy
    runpy.run_path(os.path.join(HERE, 'village_fixes_gen.py'), run_name='__main__')


def new(fill=T):
    return Image.new('RGBA', (16, 16), fill)


def save_tex(img, name):
    os.makedirs(os.path.join(A, 'textures', 'block'), exist_ok=True)
    img.save(os.path.join(A, 'textures', 'block', name + '.png'))


def jdump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


if '--worldgen-only' in sys.argv:
    worldgen()
    sys.exit(0)


def b(name):
    return NS + ':block/' + name


# ---------------------------------------------------------------- текстури
# стріха: пучки соломи, що звисають рядами
STRAW = [C('#c9a54a'), C('#b8933c'), C('#d8b85c'), C('#a88232'), C('#e0c470')]
img = new()
for y in range(16):
    for x in range(16):
        img.putpixel((x, y), rnd.choice(STRAW))
for row in (3, 7, 11, 15):
    for x in range(16):
        if rnd.random() < 0.7:
            img.putpixel((x, row), C('#8a6a28'))
for x in range(0, 16, 2):
    y = rnd.randrange(16)
    img.putpixel((x, y), C('#f0d888'))
save_tex(img, 'thatch')

img = new()
for y in range(16):
    for x in range(16):
        img.putpixel((x, y), rnd.choice(STRAW))
for x in range(16):
    for y in range(16):
        if (x + y * 3) % 7 == 0:
            img.putpixel((x, y), C('#8a6a28'))
save_tex(img, 'thatch_top')

# тин: плетені лозини між кілками
img = new()
TW = [C('#6b4a2a'), C('#7d5a34'), C('#5a3c22')]
for y in range(16):
    for x in range(16):
        img.putpixel((x, y), rnd.choice(TW))
for y in range(16):
    for x in range(16):
        band = (y // 2) % 2
        if ((x // 3) + band) % 2 == 0:
            img.putpixel((x, y), C('#8f6a40'))
        if y % 2 == 1 and rnd.random() < 0.3:
            img.putpixel((x, y), C('#4a3018'))
save_tex(img, 'wattle')

# дошка оголошень: дошки з папірцями
PL = [C('#8a6236'), C('#7a5630'), C('#96703e')]
img = new()
for y in range(16):
    for x in range(16):
        img.putpixel((x, y), rnd.choice(PL))
for y in (0, 5, 10, 15):
    for x in range(16):
        img.putpixel((x, y), C('#5a3c20'))
for (x0, y0, x1, y1, col) in ((2, 2, 7, 7, '#e8e0c8'), (9, 1, 14, 6, '#f0e8d0'), (3, 9, 8, 14, '#e0d4b0'), (10, 8, 14, 13, '#e8dcc0')):
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), C(col))
    for x in range(x0 + 1, x1 - 1):
        for y in range(y0 + 1, y1 - 1, 2):
            img.putpixel((x, y), C('#5c5448'))
    img.putpixel(((x0 + x1) // 2, y0), C('#a02828'))
save_tex(img, 'notice_board')
img = new()
for y in range(16):
    for x in range(16):
        img.putpixel((x, y), rnd.choice(PL))
for y in (0, 5, 10, 15):
    for x in range(16):
        img.putpixel((x, y), C('#5a3c20'))
save_tex(img, 'notice_board_back')

# ---------------------------------------------------------------- моделі й blockstates
BS = os.path.join(A, 'blockstates')
BM = os.path.join(A, 'models', 'block')
IM = os.path.join(A, 'models', 'item')

jdump(os.path.join(BM, 'thatch.json'), {'parent': 'minecraft:block/cube_column', 'textures': {'end': b('thatch_top'), 'side': b('thatch')}})
jdump(os.path.join(BS, 'thatch.json'), {'variants': {'': {'model': b('thatch')}}})

tex = {'bottom': b('thatch_top'), 'top': b('thatch_top'), 'side': b('thatch')}
for suf, parent in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')):
    jdump(os.path.join(BM, 'thatch_stairs' + suf + '.json'), {'parent': 'minecraft:block/' + parent, 'textures': tex})
variants = OrderedDict()
BASE = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
for facing, y0 in BASE.items():
    for half in ('bottom', 'top'):
        for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
            model = b('thatch_stairs' + ('' if shape == 'straight' else '_' + shape.split('_')[0]))
            y = y0
            if half == 'bottom':
                if shape in ('inner_left', 'outer_left'):
                    y -= 90
            else:
                if shape in ('inner_right', 'outer_right'):
                    y += 90
            v = {'model': model}
            if half == 'top':
                v['x'] = 180
            y %= 360
            if y:
                v['y'] = y
            if half == 'top' or y:
                v['uvlock'] = True
            variants['facing=%s,half=%s,shape=%s' % (facing, half, shape)] = v
jdump(os.path.join(BS, 'thatch_stairs.json'), {'variants': variants})

jdump(os.path.join(BM, 'thatch_slab.json'), {'parent': 'minecraft:block/slab', 'textures': tex})
jdump(os.path.join(BM, 'thatch_slab_top.json'), {'parent': 'minecraft:block/slab_top', 'textures': tex})
jdump(os.path.join(BS, 'thatch_slab.json'), {'variants': {
    'type=bottom': {'model': b('thatch_slab')}, 'type=top': {'model': b('thatch_slab_top')}, 'type=double': {'model': b('thatch')}}})

# тин
wt = {'texture': b('wattle')}
jdump(os.path.join(BM, 'wattle_fence_post.json'), {'parent': 'minecraft:block/fence_post', 'textures': wt})
jdump(os.path.join(BM, 'wattle_fence_side.json'), {'parent': 'minecraft:block/fence_side', 'textures': wt})
jdump(os.path.join(BM, 'wattle_fence_inventory.json'), {'parent': 'minecraft:block/fence_inventory', 'textures': wt})
mp = [{'apply': {'model': b('wattle_fence_post')}}]
for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
    a = {'model': b('wattle_fence_side'), 'uvlock': True}
    if y:
        a['y'] = y
    mp.append({'when': {d: 'true'}, 'apply': a})
jdump(os.path.join(BS, 'wattle_fence.json'), {'multipart': mp})

for suf, parent in (('', 'template_fence_gate'), ('_open', 'template_fence_gate_open'), ('_wall', 'template_fence_gate_wall'), ('_wall_open', 'template_fence_gate_wall_open')):
    jdump(os.path.join(BM, 'wattle_gate' + suf + '.json'), {'parent': 'minecraft:block/' + parent, 'textures': wt})
variants = OrderedDict()
for facing, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270)):
    for in_wall in ('false', 'true'):
        for opn in ('false', 'true'):
            suf = ('_wall' if in_wall == 'true' else '') + ('_open' if opn == 'true' else '')
            v = {'model': b('wattle_gate' + suf), 'uvlock': True}
            if y:
                v['y'] = y
            variants['facing=%s,in_wall=%s,open=%s' % (facing, in_wall, opn)] = v
jdump(os.path.join(BS, 'wattle_gate.json'), {'variants': variants})

# дошка оголошень: два стовпчики й дошка
post_side = {'texture': '#post'}
jdump(os.path.join(BM, 'notice_board.json'), {
    'parent': 'minecraft:block/block',
    'textures': {'front': b('notice_board'), 'back': b('notice_board_back'), 'post': 'minecraft:block/spruce_log', 'particle': b('notice_board_back')},
    'elements': [
        {'from': [1, 0, 7], 'to': [3, 16, 9], 'faces': {f: {'texture': '#post'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}},
        {'from': [13, 0, 7], 'to': [15, 16, 9], 'faces': {f: {'texture': '#post'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}},
        {'from': [0, 4, 6.5], 'to': [16, 15, 9.5], 'faces': {
            'north': {'uv': [0, 1, 16, 12], 'texture': '#front'},
            'south': {'uv': [0, 1, 16, 12], 'texture': '#back'},
            'east': {'uv': [0, 1, 3, 12], 'texture': '#back'},
            'west': {'uv': [0, 1, 3, 12], 'texture': '#back'},
            'up': {'uv': [0, 0, 16, 3], 'texture': '#back'},
            'down': {'uv': [0, 0, 16, 3], 'texture': '#back'}}},
        {'from': [0, 15, 6], 'to': [16, 16, 10], 'faces': {f: {'texture': '#post'} for f in ('north', 'south', 'east', 'west', 'up', 'down')}},
    ]})
jdump(os.path.join(BS, 'notice_board.json'), {'variants': {
    'facing=north': {'model': b('notice_board')}, 'facing=east': {'model': b('notice_board'), 'y': 90},
    'facing=south': {'model': b('notice_board'), 'y': 180}, 'facing=west': {'model': b('notice_board'), 'y': 270}}})

for name, model in (('thatch', 'thatch'), ('thatch_stairs', 'thatch_stairs'), ('thatch_slab', 'thatch_slab'), ('wattle_fence', 'wattle_fence_inventory'),
                    ('wattle_gate', 'wattle_gate'), ('notice_board', 'notice_board')):
    jdump(os.path.join(IM, name + '.json'), {'parent': b(model)})

# ---------------------------------------------------------------- лут і рецепти
LT = os.path.join(D, 'loot_tables', 'blocks')
for name in ('thatch', 'thatch_stairs', 'wattle_fence', 'wattle_gate', 'notice_board'):
    jdump(os.path.join(LT, name + '.json'), {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': NS + ':' + name}],
                                                                                 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
jdump(os.path.join(LT, 'thatch_slab.json'), {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': NS + ':thatch_slab', 'functions': [
    {'function': 'minecraft:set_count', 'count': 2, 'conditions': [{'condition': 'minecraft:block_state_property', 'block': NS + ':thatch_slab', 'properties': {'type': 'double'}}]},
    {'function': 'minecraft:explosion_decay'}]}]}]})

R = os.path.join(D, 'recipes')


def shaped(name, pattern, key, count=1):
    jdump(os.path.join(R, name + '.json'), {'type': 'minecraft:crafting_shaped', 'category': 'building', 'pattern': pattern,
                                             'key': {k: ({'tag': v[1:]} if v.startswith('#') else {'item': v}) for k, v in key.items()},
                                             'result': {'item': NS + ':' + name, 'count': count}})


shaped('thatch', ['WW', 'WW'], {'W': 'minecraft:wheat'}, 2)
shaped('thatch_stairs', ['T  ', 'TT ', 'TTT'], {'T': NS + ':thatch'}, 4)
shaped('thatch_slab', ['TTT'], {'T': NS + ':thatch'}, 6)
shaped('wattle_fence', ['SSS', 'SSS'], {'S': 'minecraft:stick'}, 3)
shaped('wattle_gate', ['SWS', 'SWS'], {'S': 'minecraft:stick', 'W': NS + ':wattle_fence'}, 1)
shaped('notice_board', ['PPP', 'PXP', ' S '], {'P': '#minecraft:planks', 'X': 'minecraft:paper', 'S': 'minecraft:stick'}, 1)


# ---------------------------------------------------------------- теги
def tag(path, values, replace=False):
    old = []
    if os.path.exists(path) and not replace:
        old = json.load(open(path, encoding='utf-8')).get('values', [])
    vals = list(old)
    for v in values:
        if v not in vals:
            vals.append(v)
    jdump(path, {'replace': replace, 'values': vals})


TB = os.path.join(MC, 'tags', 'blocks')
TI = os.path.join(MC, 'tags', 'items')
for kind, names in (('stairs', ['thatch_stairs']), ('slabs', ['thatch_slab']), ('fences', ['wattle_fence']), ('wooden_fences', ['wattle_fence']),
                    ('fence_gates', ['wattle_gate'])):
    tag(os.path.join(TB, kind + '.json'), [NS + ':' + n for n in names])
    tag(os.path.join(TI, kind + '.json'), [NS + ':' + n for n in names])
tag(os.path.join(TB, 'mineable', 'axe.json'), [NS + ':wattle_fence', NS + ':wattle_gate', NS + ':notice_board'])
tag(os.path.join(TB, 'mineable', 'hoe.json'), [NS + ':thatch', NS + ':thatch_stairs', NS + ':thatch_slab'])

# ---------------------------------------------------------------- світогенерація
worldgen()
# ванільні селища — геть. Окремий вбудований датапак (settlement/BuiltinPack.java), бо MCreator при збірці
# стирає data/minecraft/tags/worldgen/biome, яких не знає.
BP = os.path.join(RES, 'olenchik_data')
jdump(os.path.join(BP, 'pack.mcmeta'), {'pack': {'pack_format': 15, 'description': 'Mythology Olenchik: no vanilla villages'}})
for v in ('plains', 'desert', 'savanna', 'snowy', 'taiga'):
    jdump(os.path.join(BP, 'data', 'minecraft', 'tags', 'worldgen', 'biome', 'has_structure', 'village_' + v + '.json'), {'replace': True, 'values': []})

# ---------------------------------------------------------------- переклади
LANG = {
    'block.mythology_olenchik.thatch': ('Thatch', 'Солом\'яна стріха'),
    'block.mythology_olenchik.thatch_stairs': ('Thatch Stairs', 'Сходинки зі стріхи'),
    'block.mythology_olenchik.thatch_slab': ('Thatch Slab', 'Плита зі стріхи'),
    'block.mythology_olenchik.wattle_fence': ('Wattle Fence', 'Тин'),
    'block.mythology_olenchik.wattle_gate': ('Wattle Gate', 'Хвіртка в тину'),
    'block.mythology_olenchik.notice_board': ('Notice Board', 'Дошка оголошень'),
}


def merge_json(path, lang_idx):
    data = json.load(open(path, encoding='utf-8'), object_pairs_hook=OrderedDict) if os.path.exists(path) else OrderedDict()
    for k, v in LANG.items():
        data[k] = v[lang_idx]
    jdump(path, data)


merge_json(os.path.join(A, 'lang', 'en_us.json'), 0)
merge_json(os.path.join(A, 'lang', 'uk_ua.json'), 1)

if '--no-mcreator' not in sys.argv:
    ws = os.path.join(WS, 'mythology_olenchik.mcreator')
    m = json.loads(open(ws, encoding='utf-8').read(), object_pairs_hook=OrderedDict)
    lm = m['language_map']
    for k, v in LANG.items():
        lm.setdefault('en_us', OrderedDict())[k] = v[0]
        lm.setdefault('uk_ua', OrderedDict())[k] = v[1]
    with open(ws, 'w', encoding='utf-8') as f:
        json.dump(m, f, indent=2, ensure_ascii=False)
print('done')

# іконки предметів перемальовано вручну — накласти їх останніми
import runpy as _rp
_rp.run_path(__import__('os').path.join(__import__('os').path.dirname(__import__('os').path.abspath(__file__)), 'icons_gen.py'), run_name='__main__')

# Тонке полотно ярмаркових шатрів — окремий відтворюваний генератор.
_rp.run_path(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'fair_canvas_gen.py'), run_name='__main__')

_rp.run_path(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'fair_activities_gen.py'), run_name='__main__')
