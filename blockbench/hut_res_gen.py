"""Ресурси хатинок на курячих ніжках: блоки (серце, драбина, ноги), предмети, worldgen (звичайні хати в лісах
і рідкісна болотяна-бос у болотах), переклади."""
import os
import json
from collections import OrderedDict

HERE = os.path.dirname(os.path.abspath(__file__))
WS = os.path.dirname(HERE)
RES = os.path.join(WS, 'src/main/resources')
A = os.path.join(RES, 'assets/mythology_olenchik')
D = os.path.join(RES, 'data/mythology_olenchik')

KINDS = ['small', 'medium', 'large', 'boss']
DIRS = ('north', 'south', 'east', 'west')
TEMPLATES = ['hut_small_spruce', 'hut_small_birch', 'hut_medium_spruce', 'hut_medium_oak', 'hut_medium_birch',
             'hut_large_spruce', 'hut_large_oak']
WEIGHT = {'small': 3, 'medium': 4, 'large': 2}


def jdump(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(data, f, indent=2, ensure_ascii=False)


# серце виглядає як звичайна ялинова дошка підлоги
jdump(os.path.join(A, 'blockstates/hut_heart.json'),
      {'variants': {f'facing={d},kind={k}': {'model': 'minecraft:block/spruce_planks'} for d in DIRS for k in KINDS}})
jdump(os.path.join(A, 'models/item/hut_heart.json'), {'parent': 'minecraft:block/spruce_planks'})
ROT = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
# своя модель драбини з render_type cutout — інакше прозорі місця малюються чорним
jdump(os.path.join(A, 'models/block/hut_ladder.json'), {'parent': 'minecraft:block/ladder', 'render_type': 'minecraft:cutout'})
LM = 'mythology_olenchik:block/hut_ladder'
jdump(os.path.join(A, 'blockstates/hut_ladder.json'),
      {'variants': {f'facing={d}': ({'model': LM, 'y': ROT[d]} if ROT[d] else {'model': LM}) for d in DIRS}})
jdump(os.path.join(A, 'blockstates/hut_leg.json'), {'variants': {'': {'model': 'minecraft:block/barrier'}}})
for k in KINDS:
    jdump(os.path.join(A, f'models/item/hut_{k}.json'), {'parent': 'item/generated', 'textures': {'layer0': f'mythology_olenchik:item/hut_{k}'}})


def structure(name, biome_tag, pool, spacing, separation, salt, templates):
    jdump(os.path.join(D, f'worldgen/structure/{name}.json'), {
        'type': 'minecraft:jigsaw', 'biomes': f'#mythology_olenchik:{biome_tag}', 'step': 'surface_structures',
        'spawn_overrides': {}, 'terrain_adaptation': 'beard_thin', 'start_pool': f'mythology_olenchik:{pool}', 'size': 1,
        'start_height': {'absolute': 1}, 'project_start_to_heightmap': 'WORLD_SURFACE_WG', 'max_distance_from_center': 80,
        'use_expansion_hack': False})
    jdump(os.path.join(D, f'worldgen/template_pool/{pool}.json'), {
        'fallback': 'minecraft:empty', 'elements': [{'weight': w, 'element': {
            'element_type': 'minecraft:single_pool_element', 'location': f'mythology_olenchik:{t}',
            'projection': 'rigid', 'processors': 'minecraft:empty'}} for t, w in templates]})
    jdump(os.path.join(D, f'worldgen/structure_set/{name}.json'), {
        'structures': [{'structure': f'mythology_olenchik:{name}', 'weight': 1}],
        'placement': {'type': 'minecraft:random_spread', 'spacing': spacing, 'separation': separation, 'salt': salt,
                      # хати відьом — далеко від сіл
                      'exclusion_zone': {'other_set': 'mythology_olenchik:settlements', 'chunk_count': 9}}})


structure('chicken_hut', 'has_chicken_hut', 'chicken_hut', 40, 16, 918273645,
          [(t, WEIGHT[t.split('_')[1]]) for t in TEMPLATES])
jdump(os.path.join(D, 'tags/worldgen/biome/has_chicken_hut.json'), {
    'replace': False, 'values': ['#minecraft:is_taiga', 'minecraft:dark_forest', 'minecraft:old_growth_birch_forest', 'minecraft:birch_forest']})
# болотяна — рідкісна
structure('swamp_hut_boss', 'has_swamp_hut_boss', 'swamp_hut_boss', 80, 40, 527364819, [('hut_boss_swamp', 1)])
jdump(os.path.join(D, 'tags/worldgen/biome/has_swamp_hut_boss.json'), {
    'replace': False, 'values': ['minecraft:swamp', 'minecraft:mangrove_swamp']})

LANG = OrderedDict([
    ('block.mythology_olenchik.hut_heart', ('Hut on Chicken Legs (heart)', 'Серце хатинки на курячих ніжках')),
    ('block.mythology_olenchik.hut_ladder', ('Hut Ladder', 'Драбина хати')),
    ('block.mythology_olenchik.hut_leg', ('Hut Leg', 'Нога хати')),
    ('entity.mythology_olenchik.chicken_hut', ('Hut on Chicken Legs', 'Хатинка на курячих ніжках')),
    ('item.mythology_olenchik.hut_small', ('One-Legged Hut', 'Хатинка на одній нозі')),
    ('item.mythology_olenchik.hut_medium', ('Hut on Chicken Legs', 'Хатинка на курячих ніжках')),
    ('item.mythology_olenchik.hut_large', ('Big Four-Legged Hut', 'Велика хата на чотирьох ногах')),
    ('item.mythology_olenchik.hut_boss', ('Swamp Hut', 'Болотяна хата')),
    ('entity.mythology_olenchik.hut_witch', ('Hut Granny', 'Бабуся з хатинки')),
    ('item.mythology_olenchik.journal', ("Elder's Notebook", 'Записник старця')),
])


def merge_json(path, idx):
    data = json.load(open(path, encoding='utf-8'), object_pairs_hook=OrderedDict) if os.path.exists(path) else OrderedDict()
    data.pop('item.mythology_olenchik.hut_heart', None)
    for k, v in LANG.items():
        data[k] = v[idx]
    jdump(path, data)


merge_json(os.path.join(A, 'lang', 'en_us.json'), 0)
merge_json(os.path.join(A, 'lang', 'uk_ua.json'), 1)

ws = os.path.join(WS, 'mythology_olenchik.mcreator')
m = json.loads(open(ws, encoding='utf-8').read(), object_pairs_hook=OrderedDict)
for k, v in LANG.items():
    m['language_map'].setdefault('en_us', OrderedDict())[k] = v[0]
    m['language_map'].setdefault('uk_ua', OrderedDict())[k] = v[1]
with open(ws, 'w', encoding='utf-8') as f:
    json.dump(m, f, indent=2, ensure_ascii=False)
print('done')
