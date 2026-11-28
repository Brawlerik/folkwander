"""Hand-pixelled fair performers, game materials, tools and Diegesis camera/control scenes."""
from pathlib import Path
import json, math
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / 'src/main/resources'
A = RES / 'assets/mythology_olenchik'


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def save(image, name):
    path = A / 'textures' / (name + '.png')
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


# Wood grain, hammered brass, iron, woven linen, clear glass, and the light in the orb.
atlas = Image.new('RGBA', (128, 128), (255, 255, 255, 255))
bases = [(131, 86, 49), (214, 175, 90), (122, 125, 125), (240, 229, 196), (212, 236, 249), (247, 255, 249)]
for tile, base in enumerate(bases):
    for y in range(16):
        for x in range(16):
            value = (7 if x % 4 == 0 else -3) if tile == 0 else (4 if (x + y) % 4 == 0 else -2)
            if tile == 3:
                value = 5 if x % 2 == 0 and y % 3 == 0 else -3
            if x in (0, 15) or y in (0, 15):
                value -= 12 if tile < 4 else 0
            atlas.putpixel((tile * 16 + x, y), tuple(max(0, min(255, c + value)) for c in base) + (255,))
# Minecraft glass: hard pixel borders and sparse diagonal highlights, with a genuinely empty centre.
for y in range(16):
    for x in range(16):
        atlas.putpixel((64+x,y),(0,0,0,0))
for i in range(16):
    for x,y in ((i,0),(i,15),(0,i),(15,i)):
        atlas.putpixel((64+x,y),(185,216,221,255))
for x,y in ((2,4),(3,3),(4,2),(3,6),(4,5),(5,4),(6,3),(9,12),(10,11),(11,10),(12,9)):
    atlas.putpixel((64+x,y),(220,239,242,255))
save(atlas, 'block/fair_games')

# A real three-dimensional iron hammer, including cheeks, ferrule and a wood handle.
hammer = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
hd = ImageDraw.Draw(hammer)
hd.rectangle((0, 0, 31, 15), fill='#9da4a6')
hd.rectangle((0, 0, 31, 1), fill='#dce2de')
hd.rectangle((0, 12, 31, 15), fill='#646d75')
hd.rectangle((0, 16, 31, 31), fill='#996c3d')
for x in (3, 10, 18, 26):
    hd.line((x, 17, x + 2, 31), fill='#69452e')
for x, y in ((5, 5), (15, 7), (24, 4), (9, 10)):
    hd.point((x, y), fill='#bcc6c8')
save(hammer, 'item/smith_hammer')
faces = {f: {'texture': '#metal', 'uv': [0, 0, 16, 8]} for f in ('up', 'down', 'north', 'south', 'east', 'west')}
handle_faces = {f: {'texture': '#metal', 'uv': [0, 8, 4, 16]} for f in faces}
write(A / 'models/item/smith_hammer.json', {
    'textures': {'metal': 'mythology_olenchik:item/smith_hammer', 'particle': '#metal'},
    'elements': [{'from': [7, 0, 7], 'to': [9, 14, 9], 'faces': handle_faces},
                 {'from': [2, 12, 5], 'to': [14, 17, 11], 'faces': faces},
                 {'from': [6.6, 10, 6.6], 'to': [9.4, 12, 9.4], 'faces': faces}],
    'display': {'thirdperson_righthand': {'rotation': [0, -90, 0], 'translation': [0, 2, 1], 'scale': [.85, .85, .85]},
                'firstperson_righthand': {'rotation': [0, -90, 25], 'translation': [1, 2, 0], 'scale': [.8, .8, .8]},
                'gui': {'rotation': [30, 225, 0], 'translation': [0, -1, 0], 'scale': [.85, .85, .85]}}})
write(RES / 'data/mythology_olenchik/recipes/smith_hammer.json', {
    'type': 'minecraft:crafting_shaped', 'pattern': ['III', ' SI', ' S '],
    'key': {'I': {'item': 'minecraft:iron_ingot'}, 'S': {'item': 'minecraft:stick'}},
    'result': {'item': 'mythology_olenchik:smith_hammer'}})
for name in ('fair_medal', 'seer_charm'):
    icon = Image.new('RGBA', (32, 32), (0, 0, 0, 0)); d = ImageDraw.Draw(icon)
    if name == 'fair_medal':
        d.polygon([(7, 1), (14, 1), (17, 13), (11, 17)], fill='#9b3e43')
        d.polygon([(18, 1), (25, 1), (21, 17), (15, 13)], fill='#e5cda1')
        d.ellipse((7, 11, 25, 29), fill='#7c582b', outline='#513b28', width=1)
        d.ellipse((8, 12, 24, 28), fill='#d7ae56', outline='#f5d884', width=2)
        d.polygon([(16, 14), (18, 18), (22, 19), (19, 22), (20, 26), (16, 24), (12, 26), (13, 22), (10, 19), (14, 18)], fill='#f8dfa0')
    else:
        d.arc((7, 1, 25, 22), 180, 360, fill='#b7a580', width=2)
        d.polygon([(16, 8), (25, 17), (21, 29), (11, 29), (7, 17)], fill='#443659', outline='#d9c388')
        d.polygon([(16, 11), (22, 18), (19, 26), (13, 26), (10, 18)], fill='#9278bd')
        d.polygon([(16, 11), (16, 23), (10, 18)], fill='#c9b8df')
        d.point((18, 16), fill='white')
    save(icon, 'item/' + name)
    write(A / f'models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'mythology_olenchik:item/' + name}})

# Шкурки жителів ярмарку — попіксельно, з тінями, вишивкою й волоссям (fair_actor_skins.py).
from fair_actor_skins import paint_host
for role in range(6):
    save(paint_host(role), f'entities/fair_host_{role}')

# Diegesis uses the physical renderer for the scene; its nodes provide precise part picking and a real camera rig.
for kind, name in enumerate(('fair_fortune', 'fair_strongman', 'fair_cups', 'fair_wheel')):
    camera = {'position': [8, 31, -30], 'target': [8, 18, 8], 'fov': 48, 'transition': .7}
    if kind == 0:
        camera['glances'] = [{'id': 'crystal', 'position': [8, 24, -4], 'target': [8, 20.8, 8], 'fov': 43, 'time': 1.3, 'back_zone': 0, 'hint': False}]
    if kind == 1:
        camera.update(position=[25, 45, -55], target=[8, 29, 8], fov=50)
    elif kind == 3:
        camera.update(position=[8, 31, -45], target=[8, 25, 8])
    # Кнопок нема: гру оплачують у розмові з володарем шатра, а в сцені клацають по самому молоту чи кухлю.
    nodes = []
    if kind == 1:
        # молот: ручка на (11, 2.4, 4.5) пікселів сцени; хитається від лежачого (до z=-11) до стоячого (до y=18)
        nodes.append({'id': 'hammer', 'pos': [11, 2, 4.5], 'collider': {'from': [-5, 0, -16], 'to': [5, 17, 5]}})
    if kind == 2:
        for i in range(3):
            nodes.append({'id': 'cup' + str(i), 'pos': [13 - i * 5, 17.5, 8], 'collider': {'from': [-2, -2, -2], 'to': [2, 3, 2]}})
    write(A / f'diegesis/scenes/{name}.json', {'camera': camera, 'idle_visible': False,
          'interface': {'inventory_panel': False, 'hide_hud': True, 'hide_chat': True}, 'nodes': nodes})

# Animated blocks use the BER; a modest wood base supplies particles and the creative-item icon.
write(A / 'blockstates/fair_attraction.json', {'variants': {'': {'model': 'mythology_olenchik:block/fair_attraction'}}})
write(A / 'models/block/fair_attraction.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': 'minecraft:block/spruce_planks'}})
write(A / 'models/item/fair_attraction.json', {'parent': 'mythology_olenchik:block/fair_attraction'})
write(RES / 'data/mythology_olenchik/loot_tables/blocks/fair_attraction.json', {'type': 'minecraft:block', 'pools': []})
labels = {
    'entity.mythology_olenchik.fortune_teller': ('Ворожка', 'Fortune Teller'),
    'entity.mythology_olenchik.fair_host': ('Господар ярмаркового шатра', 'Fair Pavilion Host'),
    'block.mythology_olenchik.fair_attraction': ('Ярмарковий атракціон', 'Fair Attraction'),
    'item.mythology_olenchik.smith_hammer': ('Ковальський молот', 'Smithing Hammer'),
    'item.mythology_olenchik.fair_medal': ('Ярмаркова медаль', 'Fair Medal'),
    'item.mythology_olenchik.seer_charm': ('Оберіг ясновидиці', "Seer's Charm"),
}
for language, index in (('uk_ua', 0), ('en_us', 1)):
    path = A / f'lang/{language}.json'; data = json.loads(path.read_text(encoding='utf-8'))
    data.update({key: value[index] for key, value in labels.items()}); write(path, data)
toml = RES / 'META-INF/mods.toml'
text = toml.read_text(encoding='utf-8')
if 'modId="diegesis"' not in text:
    toml.write_text(text + '\n[[dependencies.mythology_olenchik]]\n    modId="diegesis"\n    mandatory=true\n    versionRange="[1.0.0-beta.11,)"\n    ordering="AFTER"\n    side="BOTH"\n', encoding='utf-8')
print('Generated fair actors, hammer, rewards, game atlas and four Diegesis scenes.')
