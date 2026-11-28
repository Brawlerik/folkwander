"""
Ресурси для хатніх оберегів і квестових речей: текстури (PIL), моделі, blockstates, рецепти й переклади.
Запуск: python house_items_gen.py
"""
import os
import json
import random
from collections import OrderedDict

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
WS = os.path.dirname(HERE)
RES = os.path.join(WS, 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'mythology_olenchik')
D = os.path.join(RES, 'data', 'mythology_olenchik')
NS = 'mythology_olenchik'

C = lambda s: tuple(int(s[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
T = (0, 0, 0, 0)


def new():
    return Image.new('RGBA', (16, 16), T)


def save_tex(img, kind, name):
    os.makedirs(os.path.join(A, 'textures', kind), exist_ok=True)
    img.save(os.path.join(A, 'textures', kind, name + '.png'))


def jdump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


rnd = random.Random(7)

# ---------------------------------------------------------------- текстури
# журнал: шкіряна палітурка з червоною вишитою смугою
img = new()
LEATHER = [C('#4a2c18'), C('#5c3820'), C('#6e4428')]
for x in range(2, 14):
    for y in range(1, 15):
        img.putpixel((x, y), rnd.choice(LEATHER))
for y in range(1, 15):
    img.putpixel((2, y), C('#2e1a0e'))
    img.putpixel((13, y), C('#e8dcc0'))  # сторінки
for x in range(2, 14):
    img.putpixel((x, 1), C('#2e1a0e'))
    img.putpixel((x, 14), C('#2e1a0e'))
for x in range(4, 12):
    img.putpixel((x, 6), C('#a0322a'))
    img.putpixel((x, 8), C('#a0322a'))
for x in range(4, 12, 2):
    img.putpixel((x, 7), C('#d8ae3a'))
save_tex(img, 'item', 'journal')

# підкова (ріжками догори)
img = new()
IRON = [C('#6f6f6f'), C('#8e8e8e'), C('#b4b4b4')]
shape = set()
for y in range(3, 14):
    for x in range(3, 13):
        cx, cy = 7.5, 6.5
        dx, dy = x - cx, y - cy
        if y <= 7:
            if x in (3, 4, 11, 12):
                shape.add((x, y))
        else:
            r = (dx * dx + (dy * 1.2) ** 2) ** 0.5
            if 3.6 <= r <= 5.6:
                shape.add((x, y))
for (x, y) in shape:
    img.putpixel((x, y), IRON[1])
for (x, y) in shape:
    if (x - 1, y) not in shape or (x, y - 1) not in shape:
        img.putpixel((x, y), IRON[2])
    elif (x + 1, y) not in shape or (x, y + 1) not in shape:
        img.putpixel((x, y), IRON[0])
for (x, y) in ((3, 5), (12, 5), (4, 10), (11, 10), (7, 12)):
    if (x, y) in shape:
        img.putpixel((x, y), C('#2a2a2a'))  # дірки під цвяхи
save_tex(img, 'block', 'horseshoe')

# рушники: біле полотно, вишивка кольором, китиці внизу
TOWELS = OrderedDict([
    ('towel_red', ['#5a1613', '#a0322a', '#c8443a']),
    ('towel_black', ['#141110', '#2f2723', '#4a3d36']),
    ('towel_blue', ['#152a5a', '#2c519a', '#4a74c4']),
    ('towel_green', ['#173d1c', '#2f6e38', '#4a9a55']),
    ('towel_gold', ['#7a5a12', '#bf9322', '#e2bd4a']),
])
LINEN = [C('#e6dfcc'), C('#efe9d8'), C('#f6f1e4')]
for tid, pal in TOWELS.items():
    pal = [C(c) for c in pal]
    img = new()
    for x in range(4, 12):
        for y in range(0, 14):
            img.putpixel((x, y), rnd.choice(LINEN))
    # верхній кілочок
    for x in range(5, 11):
        img.putpixel((x, 0), C('#6e4428'))
    # вишивка: дві смуги з ромбами (на кінцях рушника)
    for band in (2, 9):
        for x in range(4, 12):
            img.putpixel((x, band), pal[1])
            img.putpixel((x, band + 3), pal[1])
        for (dx, dy) in ((7, 1), (8, 1), (6, 2), (9, 2), (7, 3), (8, 3)):
            img.putpixel((dx, band + dy - 0), pal[2] if dy == 2 else pal[0])
        img.putpixel((5, band + 2), pal[0])
        img.putpixel((10, band + 2), pal[0])
    # китиці
    for x in range(4, 12, 2):
        img.putpixel((x, 14), pal[1])
        img.putpixel((x, 15), pal[0])
    save_tex(img, 'block', tid)

# пучок зілля: папороть, кульбаба, волошка, перев'язані ниткою
img = new()
STEM = [C('#2f5a22'), C('#3d7a2c'), C('#4f9638')]
for i in range(9):
    x = 7 + (i % 3) - 1
    for y in range(8, 15):
        img.putpixel((x + (1 if y < 10 and i % 3 == 2 else 0) - (1 if y < 10 and i % 3 == 0 else 0), y), rnd.choice(STEM))
for (x, y) in ((4, 3), (5, 4), (5, 5), (6, 6), (4, 6), (6, 7), (5, 2), (3, 4), (6, 3)):
    img.putpixel((x, y), STEM[2])  # папороть
for (x, y) in ((9, 3), (10, 3), (9, 4), (10, 4), (11, 4), (10, 5)):
    img.putpixel((x, y), C('#f2c31a'))  # кульбаба
img.putpixel((10, 4), C('#d89b0e'))
for (x, y) in ((7, 1), (8, 1), (6, 2), (8, 2), (7, 3), (9, 2)):
    img.putpixel((x, y), C('#4a74e0'))  # волошка
img.putpixel((7, 2), C('#2a3a9a'))
for x in range(5, 10):
    img.putpixel((x, 11), C('#e8dcc0'))  # нитка
for y in range(6, 9):
    for x in range(6, 9):
        img.putpixel((x, y), rnd.choice(STEM))
save_tex(img, 'item', 'herb_bundle')

# личак (лико)
BAST = [C('#6e5530'), C('#8a6c3c'), C('#a6864d'), C('#bf9f62')]
img = new()
for x in range(16):
    for y in range(16):
        weave = ((x // 2) + (y // 2)) % 2
        img.putpixel((x, y), BAST[1 + weave] if (x + y) % 3 else BAST[0])
save_tex(img, 'block', 'old_lapot')
# іконка личака
img = new()
for y in range(6, 13):
    for x in range(2, 15):
        if y == 6 and x < 8:
            continue
        if (x - 2) ** 2 / 36 + (y - 10) ** 2 / 10 <= 1.6:
            img.putpixel((x, y), BAST[1 + ((x // 2 + y // 2) % 2)])
for x in range(3, 14):
    img.putpixel((x, 12), BAST[0])
for y in range(7, 11):
    img.putpixel((3, y), BAST[0])
save_tex(img, 'item', 'old_lapot')
# личак із домовиком: з личака визирає сива голівка з жовтими очима
img2 = img.copy()
for (x, y) in ((8, 5), (9, 5), (10, 5), (8, 6), (9, 6), (10, 6), (11, 6), (7, 6), (8, 7), (9, 7), (10, 7), (11, 7)):
    img2.putpixel((x, y), C('#cdc9bf'))
img2.putpixel((8, 6), C('#ffd65c'))
img2.putpixel((10, 6), C('#ffd65c'))
save_tex(img2, 'item', 'domovyk_lapot')

# ---------------------------------------------------------------- моделі й blockstates
WALL = {'facing=north': {}, 'facing=east': {'y': 90}, 'facing=south': {'y': 180}, 'facing=west': {'y': 270}}


def wall_state(name, model=None):
    model = model or f'{NS}:block/{name}'
    jdump(os.path.join(A, 'blockstates', name + '.json'), {'variants': {k: dict(model=model, **v) for k, v in WALL.items()}})


def flat_wall_model(name, x0, y0, x1, y1):
    tex = f'{NS}:block/{name}'
    jdump(os.path.join(A, 'models', 'block', name + '.json'), {
        'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': {'t': tex, 'particle': tex},
        'elements': [{'from': [x0, y0, 15.5], 'to': [x1, y1, 16],
                      'faces': {'north': {'uv': [x0, 16 - y1, x1, 16 - y0], 'texture': '#t'},
                                'south': {'uv': [x1, 16 - y1, x0, 16 - y0], 'texture': '#t'}}}]})


def gen_item(name, tex):
    jdump(os.path.join(A, 'models', 'item', name + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': tex}})


flat_wall_model('horseshoe', 3, 3, 13, 13)
wall_state('horseshoe')
gen_item('horseshoe', f'{NS}:block/horseshoe')
for tid in TOWELS:
    flat_wall_model(tid, 4, 0, 12, 16)
    wall_state(tid)
    gen_item(tid, f'{NS}:block/{tid}')

jdump(os.path.join(A, 'models', 'block', 'old_lapot.json'), {
    'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout',
    'textures': {'b': f'{NS}:block/old_lapot', 'particle': f'{NS}:block/old_lapot'},
    'elements': [
        {'from': [4, 0, 2], 'to': [12, 1, 14], 'faces': {d: {'texture': '#b'} for d in ('north', 'south', 'east', 'west', 'up', 'down')}},
        {'from': [4, 1, 2], 'to': [5, 4, 14], 'faces': {d: {'texture': '#b'} for d in ('north', 'south', 'east', 'west', 'up')}},
        {'from': [11, 1, 2], 'to': [12, 4, 14], 'faces': {d: {'texture': '#b'} for d in ('north', 'south', 'east', 'west', 'up')}},
        {'from': [5, 1, 2], 'to': [11, 4, 3], 'faces': {d: {'texture': '#b'} for d in ('north', 'south', 'up')}},
        {'from': [5, 1, 13], 'to': [11, 3, 14], 'faces': {d: {'texture': '#b'} for d in ('north', 'south', 'up')}},
        {'from': [5, 3, 3], 'to': [11, 4, 8], 'faces': {d: {'texture': '#b'} for d in ('north', 'south', 'east', 'west', 'up', 'down')}},
    ]})
wall_state('old_lapot')
gen_item('old_lapot', f'{NS}:item/old_lapot')
gen_item('domovyk_lapot', f'{NS}:item/domovyk_lapot')
gen_item('journal', f'{NS}:item/journal')
gen_item('herb_bundle', f'{NS}:item/herb_bundle')

# ---------------------------------------------------------------- рецепти
R = os.path.join(D, 'recipes')
jdump(os.path.join(R, 'journal.json'), {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
                                        'ingredients': [{'item': 'minecraft:book'}, {'item': 'minecraft:string'}],
                                        'result': {'item': f'{NS}:journal'}})
jdump(os.path.join(R, 'horseshoe.json'), {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': ['I I', 'I I', ' I '],
                                          'key': {'I': {'item': 'minecraft:iron_ingot'}}, 'result': {'item': f'{NS}:horseshoe'}})
DYES = {'towel_red': 'red_dye', 'towel_black': 'black_dye', 'towel_blue': 'blue_dye', 'towel_green': 'green_dye', 'towel_gold': 'yellow_dye'}
for tid, dye in DYES.items():
    jdump(os.path.join(R, tid + '.json'), {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
                                           'ingredients': [{'item': 'minecraft:white_wool'}, {'item': 'minecraft:white_wool'},
                                                           {'item': 'minecraft:string'}, {'item': 'minecraft:' + dye}],
                                           'result': {'item': f'{NS}:{tid}'}})
jdump(os.path.join(R, 'herb_bundle.json'), {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
                                            'ingredients': [{'item': 'minecraft:string'}, {'item': 'minecraft:fern'},
                                                            {'item': 'minecraft:dandelion'}, {'item': 'minecraft:cornflower'}],
                                            'result': {'item': f'{NS}:herb_bundle', 'count': 2}})

# ---------------------------------------------------------------- переклади
LANG = {
    'item.mythology_olenchik.journal': ('Household Journal', 'Хатній записник'),
    'block.mythology_olenchik.horseshoe': ('Horseshoe', 'Підкова'),
    'block.mythology_olenchik.towel_red': ('Red Embroidered Towel', 'Рушник з червоною вишивкою'),
    'block.mythology_olenchik.towel_black': ('Black Embroidered Towel', 'Рушник з чорною вишивкою'),
    'block.mythology_olenchik.towel_blue': ('Blue Embroidered Towel', 'Рушник із синьою вишивкою'),
    'block.mythology_olenchik.towel_green': ('Green Embroidered Towel', 'Рушник із зеленою вишивкою'),
    'block.mythology_olenchik.towel_gold': ('Golden Embroidered Towel', 'Рушник із золотою вишивкою'),
    'item.mythology_olenchik.herb_bundle': ('Herb Bundle', 'Пучок зілля'),
    'block.mythology_olenchik.old_lapot': ('Old Bast Shoe', 'Старий личак'),
    'item.mythology_olenchik.domovyk_lapot': ('Bast Shoe with a Domovyk', 'Личак із домовиком'),
    'entity.mythology_olenchik.thrown_house_item': ('Thrown Crockery', 'Кинутий горщик'),
}


def merge_json(path, lang_idx):
    data = json.load(open(path, encoding='utf-8'), object_pairs_hook=OrderedDict) if os.path.exists(path) else OrderedDict()
    for k, v in LANG.items():
        data[k] = v[lang_idx]
    jdump(path, data)


merge_json(os.path.join(A, 'lang', 'en_us.json'), 0)
merge_json(os.path.join(A, 'lang', 'uk_ua.json'), 1)

# робочий простір MCreator (щоб він не стер переклади при перегенерації)
ws = os.path.join(WS, 'mythology_olenchik.mcreator')
txt = open(ws, encoding='utf-8').read()
m = json.loads(txt, object_pairs_hook=OrderedDict)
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
