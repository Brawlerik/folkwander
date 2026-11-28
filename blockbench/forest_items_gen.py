"""Build the pixel-art resources for the hidden forests."""
import json
from pathlib import Path
from random import Random

from PIL import Image, ImageDraw

NS = 'mythology_olenchik'
RESOURCE = Path(__file__).resolve().parents[1] / 'src/main/resources'
ASSETS = RESOURCE / 'assets' / NS
DATA = RESOURCE / 'data' / NS


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def save(image, subfolder, name):
    path = ASSETS / 'textures' / subfolder / (name + '.png')
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def sprite(name, size, shapes, subfolder='item'):
    image = Image.new('RGBA', (size, size))
    draw = ImageDraw.Draw(image)
    for color, points in shapes:
        draw.polygon(points, fill=color)
    save(image, subfolder, name)


ICONS = {
    'forest_map': [
        ('#493328', [(0,5),(4,1),(8,2),(13,1),(15,4),(14,12),(10,15),(5,14),(1,15)]),
        ('#c6a776', [(1,5),(4,2),(8,3),(13,2),(14,4),(13,11),(10,14),(5,13),(2,14)]),
        ('#f0dfae', [(1,5),(4,2),(6,3),(5,12),(2,13)]),
        ('#e2cc95', [(8,3),(13,2),(13,8),(12,11),(10,13),(8,12)]),
        ('#6c7749', [(3,9),(5,7),(7,8),(8,6),(11,6),(11,7),(9,7),(8,9),(6,9),(5,8),(3,10)]),
        ('#a84733', [(10,9),(11,9),(11,10),(10,10)]),
        ('#8c764f', [(2,5),(3,4),(3,5),(2,6)]),
    ],
    'master_token': [
        ('#342d24', [(4,1),(10,1),(14,4),(14,10),(11,14),(5,15),(1,11),(1,5)]),
        ('#9d713f', [(4,2),(10,2),(13,5),(13,10),(10,13),(5,14),(2,10),(2,5)]),
        ('#ceab62', [(4,2),(9,2),(12,4),(5,4),(3,7),(3,9),(2,9),(2,5)]),
        ('#354533', [(5,4),(9,4),(11,6),(11,10),(8,12),(5,11),(4,9),(4,6)]),
        ('#93a860', [(7,5),(7,7),(9,7),(9,9),(8,9),(8,11),(7,11),(7,9),(5,9),(5,8),(6,7)]),
        ('#ede0a7', [(9,2),(10,2),(10,3),(9,3)]),
    ],
    'forest_gift': [
        ('#523527', [(4,1),(11,1),(11,4),(12,5),(14,8),(14,12),(11,15),(4,15),(1,12),(1,8),(4,5)]),
        ('#c19a66', [(5,2),(10,2),(9,5),(12,6),(13,9),(13,12),(11,14),(4,14),(2,12),(2,8),(5,5)]),
        ('#e2bc7c', [(5,6),(8,6),(8,9),(6,12),(3,12),(3,8)]),
        ('#976539', [(10,8),(12,8),(13,10),(13,12),(11,14),(7,14),(8,12),(10,11)]),
        ('#974631', [(4,4),(11,4),(11,5),(9,5),(10,7),(8,7),(8,5),(6,6),(4,6)]),
        ('#e6d38d', [(6,4),(8,4),(8,5),(6,5)]),
    ],
    'fern_flower': [
        ('#213d2c', [(0,12),(4,9),(6,10),(6,6),(5,3),(7,1),(8,0),(11,2),(13,1),(15,4),(13,7),(10,8),(8,10),(12,9),(15,12),(12,14),(8,13),(5,15),(4,13),(1,14)]),
        ('#537645', [(1,12),(4,10),(7,11),(8,7),(10,6),(9,11),(12,10),(14,12),(12,13),(8,12),(5,14),(5,12),(2,13)]),
        ('#a83739', [(6,3),(8,1),(10,3),(13,2),(14,4),(12,6),(9,7),(7,6)]),
        ('#ed6353', [(7,3),(8,2),(9,3),(8,5),(7,4)]),
        ('#ffd46c', [(10,4),(11,4),(11,5),(10,5)]),
    ],
    'wild_honey': [
        ('#443025', [(4,1),(11,1),(12,3),(11,6),(13,7),(14,10),(13,14),(11,15),(4,15),(2,13),(2,8),(4,6),(3,3)]),
        ('#b16c31', [(4,7),(11,7),(13,9),(12,13),(10,14),(4,14),(3,12),(3,8)]),
        ('#e3a12c', [(4,8),(11,8),(12,10),(11,12),(9,13),(5,13),(4,12)]),
        ('#f7ca58', [(4,8),(7,8),(7,10),(5,10),(5,12),(4,11)]),
        ('#92634b', [(4,2),(11,2),(11,4),(10,6),(5,6),(5,4),(4,4)]),
        ('#d6a77c', [(5,2),(10,2),(10,3),(5,3)]),
        ('#e1cc9b', [(3,5),(12,5),(12,6),(3,6)]),
    ],
    'healing_moss': [
        ('#314430', [(0,10),(2,6),(3,3),(7,4),(10,2),(13,4),(15,8),(14,13),(8,15),(3,14)]),
        ('#4e683a', [(1,10),(3,6),(4,4),(7,5),(10,3),(12,5),(14,9),(13,12),(8,14),(4,13)]),
        ('#7e9a4d', [(3,8),(5,5),(7,6),(10,4),(12,6),(11,9),(8,9),(6,11),(2,11)]),
        ('#afba62', [(4,8),(5,6),(6,7),(5,9)]),
        ('#b3c983', [(9,6),(10,5),(11,6),(10,7)]),
        ('#8b663c', [(4,12),(7,12),(8,13),(5,13)]),
    ],
    'forest_resin': [
        ('#562f23', [(6,0),(9,2),(10,5),(13,8),(14,11),(12,14),(8,15),(4,14),(2,11),(3,8),(5,5)]),
        ('#b6622b', [(6,2),(8,3),(9,6),(12,9),(13,11),(11,13),(8,14),(4,13),(3,11),(4,8),(6,5)]),
        ('#df8935', [(7,4),(9,8),(11,9),(11,11),(8,13),(5,12),(4,10),(5,8)]),
        ('#f8b454', [(7,5),(8,8),(7,9),(5,10),(5,9),(6,7)]),
        ('#f9d780', [(6,8),(7,7),(7,8),(6,9)]),
    ],
}

for name, art in ICONS.items():
    sprite(name, 16, art)
    write_json(ASSETS / 'models/item' / f'{name}.json',
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}})

face = Image.new('RGBA', (16, 16))
rng = Random(9417)
draw = ImageDraw.Draw(face)
bark = [(70,50,34), (84,60,40), (97,70,45), (111,80,52), (76,56,39)]
for x in range(16):
    ridge = rng.randrange(len(bark))
    for y in range(16):
        draw.point((x, y), fill=bark[(ridge + (rng.randrange(5) == 0)) % len(bark)])
draw.polygon([(2,7),(4,5),(6,5),(7,7),(5,9),(3,8)], fill='#30271e')
draw.polygon([(8,7),(11,5),(13,5),(14,7),(11,9),(9,8)], fill='#30271e')
draw.line([(7,8),(6,11),(8,10)], fill='#a27a4a')
draw.line([(5,13),(7,12),(10,12),(12,10)], fill='#3c2b20', width=1)
draw.point((5,7), fill='#a99957')
draw.point((11,7), fill='#a99957')
save(face, 'block', 'bark_face')

SIGIL_PIXELS = (
    [(8,4),(7,5),(8,5),(9,5),(6,6),(7,6),(8,6),(9,6),(10,6),(8,7),(8,8),(8,9),(8,10),(8,11)],
    [(7,4),(8,4),(6,5),(9,5),(6,6),(9,6),(7,7),(8,7),(7,8),(8,8),(6,9),(9,9),(6,10),(9,10),(7,11),(8,11)],
    [(5,5),(6,6),(7,7),(8,8),(9,7),(10,6),(11,5),(8,9),(8,10),(8,11)],
    [(5,8),(6,7),(7,6),(8,5),(9,6),(10,7),(11,8),(10,9),(9,10),(8,11),(7,10),(6,9),(8,8)],
)
sigils = Image.new('RGBA', (32, 8))
sigil_draw = ImageDraw.Draw(sigils)
for i, points in enumerate(SIGIL_PIXELS):
    plank = Image.new('RGBA', (16, 16))
    d = ImageDraw.Draw(plank)
    d.rectangle((0,0,15,15), fill='#7c5939')
    d.rectangle((1,1,14,14), fill='#a98455')
    for y in (3, 8, 12):
        d.line((1,y,14,y), fill='#986f49')
    for y in (2, 13):
        d.point((2, y), fill='#cfaf77')
        d.point((13, y), fill='#543e2c')
    d.line((1, 4, 1, 11), fill='#d1a963')
    for pt in points:
        ink = ('#5e3023', '#354b2d', '#594360', '#77501f')[i]
        d.point(pt, fill=ink)
        sigil_draw.point((pt[0] - 4 + 8 * i, pt[1] - 4), fill=ink)
    save(plank, 'block', f'forest_mark_{i}')
save(sigils, 'gui', 'forest_sigils')

write_json(ASSETS / 'models/block/bark_face.json', {
    'parent': 'minecraft:block/cube', 'textures': {
        'north': f'{NS}:block/bark_face', 'south': 'minecraft:block/oak_log', 'west': 'minecraft:block/oak_log',
        'east': 'minecraft:block/oak_log', 'up': 'minecraft:block/oak_log_top', 'down': 'minecraft:block/oak_log_top',
        'particle': 'minecraft:block/oak_log',
    },
})
rotations = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
write_json(ASSETS / 'blockstates/bark_face.json', {'variants': {
    f'facing={side}': {'model': f'{NS}:block/bark_face', 'y': y} for side, y in rotations.items()
}})
for i in range(4):
    faces = {k: {'texture': '#wood'} for k in ['south', 'west', 'east', 'up', 'down']}
    faces['north'] = {'texture': '#front'}
    write_json(ASSETS / 'models/block' / f'forest_mark_{i}.json', {
        'parent': 'minecraft:block/block',
        'textures': {'wood': 'minecraft:block/spruce_planks', 'front': f'{NS}:block/forest_mark_{i}', 'particle': '#wood'},
        'elements': [{'from': [2, 2, 13], 'to': [14, 14, 16], 'faces': faces}],
    })
write_json(ASSETS / 'blockstates/forest_mark.json', {'variants': {
    f'facing={side},symbol={i}': {'model': f'{NS}:block/forest_mark_{i}', 'y': angle}
    for side, angle in rotations.items() for i in range(4)
}})
for block, model, dropped in [('bark_face', 'bark_face', 'minecraft:oak_log'),
                              ('forest_mark', 'forest_mark_0', f'{NS}:forest_mark')]:
    write_json(ASSETS / 'models/item' / f'{block}.json', {'parent': f'{NS}:block/{model}'})
    write_json(DATA / 'loot_tables/blocks' / f'{block}.json', {'type': 'minecraft:block', 'pools': [{
        'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': dropped}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}],
    }]})

sprite('forest_blessing', 18, [
    ('#23382a', [(8,1),(11,2),(16,6),(16,11),(10,16),(7,16),(2,12),(1,7),(5,3)]),
    ('#5e7d42', [(8,2),(11,3),(15,7),(15,11),(10,15),(7,15),(3,11),(2,7),(6,4)]),
    ('#c3cc70', [(8,4),(10,4),(10,6),(12,7),(13,7),(11,9),(10,9),(10,13),(8,13),(8,9),(6,9),(4,7),(7,7)]),
    ('#eee9ad', [(8,5),(9,5),(9,7),(8,7)]),
], 'mob_effect')

chart = Image.new('RGBA', (128, 128))
d = ImageDraw.Draw(chart)
outline = [(0,10),(5,5),(12,5),(15,2),(104,2),(113,4),(122,4),(123,21),(122,88),(123,101),(115,106),
           (93,106),(89,107),(19,107),(13,104),(2,104),(1,83),(2,63),(0,48)]
d.polygon(outline, fill='#71583f')
d.polygon([(x + (2 if x < 62 else -2), y + (2 if y < 50 else -2)) for x, y in outline], fill='#e4cfac')
for y in range(6, 103):
    for x in range(4, 120):
        if chart.getpixel((x,y)) == (228,207,172,255) and rng.randrange(10) < 2:
            d.point((x,y), fill=rng.choice(['#d8bf99', '#eddbbf', '#dfc69f']))
for y in (11, 24, 53, 75, 89, 99):
    d.line([(3,y),(7,y),(8,y+1),(12,y+1)], fill='#947659')
    d.line([(109,y+2),(114,y+2),(115,y+1),(119,y+1)], fill='#a48767')
d.line([(10,91),(113,91)], fill='#ad8d63')
d.line([(62,10),(59,15),(62,14),(65,15),(62,10)], fill='#7b6848')
save(chart, 'gui', 'forest_map')

# Face, chest and hooves have their own UV islands in the deer model.
deer = Image.new('RGBA', (128, 128))
d = ImageDraw.Draw(deer)
for y in range(128):
    for x in range(128):
        v = rng.choice((-6, -3, 0, 0, 1, 3, 7))
        d.point((x,y), fill=(232+v, 225+v, 207+v, 255))
for bounds, color in [((102, 0, 118, 20), '#918574'), ((69, 89, 98, 99), '#c9bcad'),
                      ((86, 98, 101, 104), '#6f645b'), ((98, 55, 113, 61), '#c4a89c'),
                      ((79, 79, 91, 86), '#c6b6ac')]:
    d.rectangle(bounds, fill=color)
for x in (51, 78):
    d.rectangle((x, 62, x + 3, 65), fill='#563b36')
    d.point((x+1, 62), fill='#f5e9d4')
for x, y in [(14,31),(28,34),(43,38),(69,34),(84,34),(58,29),(27,39),(37,32)]:
    d.rectangle((x,y,x+2,y+1), fill='#f4ebd8')
save(deer, 'entities', 'white_deer')

names = {
    'uk_ua': ['Берестяна карта', 'Знак Господаря', 'Лісовий дарунок', 'Цвіт папороті', 'Дикий мед',
              'Цілющий мох', 'Лісова смола', "Дубова кора з обличчям", 'Лісовий знак',
              'Лісове благословення', 'Лісовик', 'Білий олень', 'До Головного лісу',
              'Стежки пливуть', 'Карта мовчить', 'Знайомі стежки'],
    'en_us': ['Birchbark Map', "Master's Token", 'Forest Gift', 'Fern Blossom', 'Wild Honey', 'Healing Moss',
              'Forest Resin', 'Oak Bark Face', 'Trail Mark', 'Forest Blessing', 'Lisovyk', 'White Deer',
              'To the Master Forest', 'Trails are shifting', 'The map is silent', 'Known trails'],
}
keys = [f'item.{NS}.{item}' for item in ICONS] + [f'block.{NS}.bark_face', f'block.{NS}.forest_mark',
        f'effect.{NS}.forest_blessing', f'entity.{NS}.lisovyk', f'entity.{NS}.white_deer'] + [
    f'forest.{NS}.map.{mode}' for mode in ('bearing', 'wavering', 'silent', 'trails')
]
crafters = {
    'uk_ua': ['Левко Різьбяр', 'Остап Бондар', 'Ганна Гончарка', 'Семен Пасічник', 'Марина Ткаля', 'Уляна Травниця'],
    'en_us': ['Levko the Carver', 'Ostap the Cooper', 'Hanna the Potter', 'Semen the Beekeeper',
              'Maryna the Weaver', 'Uliana the Herbalist'],
}
for locale, words in names.items():
    path = ASSETS / 'lang' / f'{locale}.json'
    before = path.read_text(encoding='utf-8-sig')
    extra = dict(zip(keys, words))
    extra.update({f'forest.{NS}.crafter.{i}': name for i, name in enumerate(crafters[locale])})
    if locale == 'uk_ua':
        labels = ['Старий ліс', 'Межа Пущі', 'Кошик', 'Золото розсипалося листям.', 'Ліс оцінив обачність.']
    else:
        labels = ['Old Forest', 'Inner Woods', 'Basket', 'The gold crumbled into leaves.', 'The forest respects your caution.']
    for key, value in zip(('sign.entrance', 'sign.guard', 'basket', 'basket_illusion', 'basket_observed'), labels):
        extra[f'forest.{NS}.{key}'] = value
    if locale == 'uk_ua':
        lines = [
            'Лісничий радить знайти Господаря лісів. Тримай берестяну карту: поза лісами вона покаже напрямок до Пущі. У Пущі знайди сторожа на межі внутрішніх володінь.',
            'Сторож послав тебе до різьбяра за знаком Господаря. Село майстрів сховане між кільцями стежок. Карта тепер показує шлях до села.',
            'Здобудь прихильність лісовика в будь-якому прихованому лісі: лиши дари, врятуй звіра або зроби послугу. Принеси подарунок лісовика різьбяреві.',
            'Покажи знак Господаря сторожеві й пройди крізь прадавню браму до серця Пущі.',
            'Ти в серці Пущі. Поговори з Господарем лісів.',
        ]
        quest_title, giver = 'Господар лісів', 'Лісничий'
        forest_message = 'Якщо хочеш дізнатися, хто стежить за тобою між деревами, пошукай у звичайному лісі хату лісничого.'
        village_closed, master_closed = 'Сторож має відкрити тобі шлях до села.', 'Господар приймає гостей зі знаком.'
        map_voice = 'Карта мовчить про цей голос…'
    else:
        lines = [
            'The forester sent you to find the Master of the Forests. Hold the birchbark map to find the Master Forest, then seek the Warden at the edge of the inner woods.',
            'The Warden sent you to the carver for the Master’s Token. The craftsfolk live between the rings of trails. The map can now show the way to their village.',
            'Befriend a lisovyk in any hidden forest. Leave offerings, rescue an animal, or offer help. Bring the lisovyk’s gift to the carver.',
            'Show the Master’s Token to the Warden and pass through the ancient gate into the heart of the forest.',
            'You reached the heart of the forest. Speak with the Master.',
        ]
        quest_title, giver = 'Master of the Forests', 'Forester'
        forest_message = 'Something is watching from between the trees. A forester in an ordinary forest might know why.'
        village_closed, master_closed = 'The Warden must show you the way to the village.', 'The Master receives guests who bear his token.'
        map_voice = 'The map is silent about this voice…'
    extra.update({f'quest.{NS}.forest_master.title': quest_title, f'quest.{NS}.forest_master.giver': giver,
                  f'forest.{NS}.forester_hint': forest_message, f'forest.{NS}.crafter.closed': village_closed,
                  f'forest.{NS}.master.closed': master_closed, f'forest.{NS}.map.voice': map_voice})
    extra.update({f'quest.{NS}.forest_master.step.{i}': line for i, line in enumerate(lines)})
    extra = {key: value for key, value in extra.items() if key not in json.loads(before)}
    if extra:
        source = before.rstrip()[:-1].rstrip()
        addition = json.dumps(extra, ensure_ascii=False, indent=2)[1:].lstrip('\n')
        path.write_text(source + ',\n' + addition + '\n', encoding='utf-8')

print('Forest resource pack generated.')
