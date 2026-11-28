# Генерує JSON біомів прихованих лісів і їхніх ознак. Можна перезапускати.
import json, os

ROOT = os.path.join(os.path.dirname(os.path.dirname(__file__)), 'src', 'main', 'resources', 'data')
NS = 'mythology_olenchik'

def w(path, obj):
    p = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write('\n')

def cf(name, typ, config):
    w(f'{NS}/worldgen/configured_feature/{name}.json', {'type': typ, 'config': config})

def pf(name, feature, placement):
    if name in {'ancient_oaks', 'fallen_logs', 'forest_rocks', 'hidden_forest_trees',
                'master_forest_trees', 'forest_huge_mushroom', 'forest_twisted_groves', 'forest_ent_groves'}:
        placement = placement[:-1] + [{'type': f'{NS}:not_in_site'}] + placement[-1:]
    w(f'{NS}/worldgen/placed_feature/{name}.json', {'feature': feature, 'placement': placement})

def tree_place(count, extra_chance=0.1):
    return [
        {'type': 'minecraft:count', 'count': {'type': 'minecraft:weighted_list', 'distribution': [
            {'data': count, 'weight': int(round((1 - extra_chance) * 10))}, {'data': count + 1, 'weight': int(round(extra_chance * 10))}]}},
        {'type': 'minecraft:in_square'},
        {'type': 'minecraft:surface_water_depth_filter', 'max_water_depth': 0},
        {'type': 'minecraft:heightmap', 'heightmap': 'OCEAN_FLOOR'},
        {'type': 'minecraft:biome'},
    ]

def rare(chance, heightmap='MOTION_BLOCKING_NO_LEAVES', count=None):
    p = [{'type': 'minecraft:rarity_filter', 'chance': chance}]
    if count:
        p.append({'type': 'minecraft:count', 'count': count})
    p += [{'type': 'minecraft:in_square'}, {'type': 'minecraft:heightmap', 'heightmap': heightmap}, {'type': 'minecraft:biome'}]
    return p

# ---------------------------------------------------------------- ознаки
cf('forest_trail', f'{NS}:forest_trail', {})
pf('forest_trails', f'{NS}:forest_trail', [])

cf('forest_sites', f'{NS}:forest_sites', {})
pf('forest_sites', f'{NS}:forest_sites', [])
w(f'{NS}/forge/biome_modifier/forest_sites.json', {
    'type': 'forge:add_features', 'biomes': '#minecraft:is_overworld',
    'features': f'{NS}:forest_sites', 'step': 'top_layer_modification',
})
w(f'{NS}/forge/biome_modifier/forest_trails.json', {
    'type': 'forge:add_features', 'biomes': '#minecraft:is_overworld',
    'features': f'{NS}:forest_trails', 'step': 'surface_structures',
})
cf('forest_forester', f'{NS}:forest_forester', {})
pf('forest_forester', f'{NS}:forest_forester',
   [{'type': 'minecraft:rarity_filter', 'chance': 112}, {'type': 'minecraft:biome'}])
w(f'{NS}/forge/biome_modifier/forest_forester.json', {
    'type': 'forge:add_features', 'biomes': '#minecraft:is_forest',
    'features': f'{NS}:forest_forester', 'step': 'top_layer_modification',
})

cf('twisted_grove', f'{NS}:twisted_grove', {})
pf('forest_twisted_groves', f'{NS}:twisted_grove', rare(1, 'OCEAN_FLOOR_WG', 2))
cf('ent_grove', f'{NS}:ent_grove', {})
pf('forest_ent_groves', f'{NS}:ent_grove', rare(4, 'OCEAN_FLOOR_WG'))

cf('ancient_oak', f'{NS}:ancient_oak', {})
pf('ancient_oaks', f'{NS}:ancient_oak', rare(3, 'OCEAN_FLOOR'))

cf('fallen_log', f'{NS}:fallen_log', {})
pf('fallen_logs', f'{NS}:fallen_log', rare(3, 'MOTION_BLOCKING_NO_LEAVES'))

cf('hidden_forest_trees', 'minecraft:random_selector', {
    'features': [
        {'feature': 'minecraft:dark_oak_checked', 'chance': 0.22},
        {'feature': 'minecraft:fancy_oak_checked', 'chance': 0.2},
        {'feature': 'minecraft:birch_checked', 'chance': 0.16},
        {'feature': 'minecraft:spruce_checked', 'chance': 0.12},
        {'feature': 'minecraft:mega_spruce_checked', 'chance': 0.05},
    ],
    'default': 'minecraft:oak_checked'})
pf('hidden_forest_trees', f'{NS}:hidden_forest_trees', tree_place(13))

cf('master_forest_trees', 'minecraft:random_selector', {
    'features': [
        {'feature': 'minecraft:dark_oak_checked', 'chance': 0.38},
        {'feature': 'minecraft:fancy_oak_checked', 'chance': 0.22},
        {'feature': 'minecraft:mega_spruce_checked', 'chance': 0.14},
        {'feature': 'minecraft:mega_pine_checked', 'chance': 0.06},
    ],
    'default': 'minecraft:dark_oak_checked'})
pf('master_forest_trees', f'{NS}:master_forest_trees', tree_place(11))

pf('forest_ferns', 'minecraft:patch_large_fern', rare(2, 'MOTION_BLOCKING'))
pf('forest_berries', 'minecraft:patch_berry_bush', rare(10, 'WORLD_SURFACE_WG'))
pf('forest_huge_mushroom', 'minecraft:huge_brown_mushroom', rare(9, 'OCEAN_FLOOR'))
pf('forest_rocks', 'minecraft:forest_rock', rare(5, 'MOTION_BLOCKING'))
pf('master_moss', 'minecraft:moss_patch', rare(3, 'MOTION_BLOCKING_NO_LEAVES'))

cf('forest_podzol', 'minecraft:disk', {
    'state_provider': {'fallback': {'type': 'minecraft:simple_state_provider', 'state': {'Name': 'minecraft:podzol', 'Properties': {'snowy': 'false'}}}, 'rules': []},
    'target': {'type': 'minecraft:matching_blocks', 'blocks': ['minecraft:grass_block']},
    'radius': {'type': 'minecraft:uniform', 'value': {'min_inclusive': 2, 'max_inclusive': 4}},
    'half_height': 1})
pf('forest_podzol', f'{NS}:forest_podzol', [
    {'type': 'minecraft:rarity_filter', 'chance': 2}, {'type': 'minecraft:in_square'},
    {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'},
    {'type': 'minecraft:random_offset', 'xz_spread': 0, 'y_spread': -1},
    {'type': 'minecraft:biome'}])

# ---------------------------------------------------------------- біоми
# Підпослідовності списків ванільного темного лісу (порядок той самий — без циклів у сортуванні ознак).
ORES = ['ore_dirt', 'ore_gravel', 'ore_granite_upper', 'ore_granite_lower', 'ore_diorite_upper', 'ore_diorite_lower',
        'ore_andesite_upper', 'ore_andesite_lower', 'ore_tuff', 'ore_coal_upper', 'ore_coal_lower', 'ore_iron_upper',
        'ore_iron_middle', 'ore_iron_small', 'ore_gold', 'ore_gold_lower', 'ore_redstone', 'ore_redstone_lower',
        'ore_diamond', 'ore_diamond_large', 'ore_diamond_buried', 'ore_lapis', 'ore_lapis_buried', 'ore_copper',
        'underwater_magma', 'disk_sand', 'disk_clay', 'disk_gravel']
M = lambda xs: ['minecraft:' + x for x in xs]
O = lambda xs: [f'{NS}:' + x for x in xs]

def biome(name, master):
    veg_vanilla = ['glow_lichen'] + ([] if master else ['forest_flowers', 'flower_default']) + \
        ['patch_grass_forest', 'brown_mushroom_normal', 'red_mushroom_normal'] + ([] if master else ['patch_sugar_cane', 'patch_pumpkin'])
    veg_ours = ['forest_podzol', 'forest_ferns'] + (['master_moss', 'ancient_oaks', 'master_forest_trees'] if master else ['forest_berries', 'hidden_forest_trees']) + \
        ['forest_huge_mushroom', 'fallen_logs']
    features = [
        [],
        M(['lake_lava_underground', 'lake_lava_surface']),
        M(['amethyst_geode']) + O(['forest_rocks']),
        M(['monster_room', 'monster_room_deep']),
        [],
        [],
        M(ORES),
        [],
        M(['spring_water', 'spring_lava']),
        M(veg_vanilla) + O(['forest_twisted_groves', 'forest_ent_groves'] + veg_ours),
        M(['freeze_top_layer']),
    ]
    common_creatures = [
        {'type': 'minecraft:wolf', 'weight': 8, 'minCount': 2, 'maxCount': 4},
        {'type': 'minecraft:fox', 'weight': 8, 'minCount': 2, 'maxCount': 3},
        {'type': 'minecraft:rabbit', 'weight': 4, 'minCount': 2, 'maxCount': 3},
    ]
    monsters = [] if master else [
        {'type': 'minecraft:spider', 'weight': 100, 'minCount': 4, 'maxCount': 4},
        {'type': 'minecraft:zombie', 'weight': 95, 'minCount': 4, 'maxCount': 4},
        {'type': 'minecraft:zombie_villager', 'weight': 5, 'minCount': 1, 'maxCount': 1},
        {'type': 'minecraft:skeleton', 'weight': 100, 'minCount': 4, 'maxCount': 4},
        {'type': 'minecraft:creeper', 'weight': 100, 'minCount': 4, 'maxCount': 4},
        {'type': 'minecraft:slime', 'weight': 100, 'minCount': 4, 'maxCount': 4},
        {'type': 'minecraft:enderman', 'weight': 10, 'minCount': 1, 'maxCount': 4},
        {'type': 'minecraft:witch', 'weight': 5, 'minCount': 1, 'maxCount': 1},
    ]
    effects = {
        'fog_color': 0x809691 if master else 0xABB6A0,
        'sky_color': 0x7C8C94 if master else 0x8CA3B0,
        'water_color': 0x34514C if master else 0x3D5C5A,
        'water_fog_color': 0x16231F if master else 0x1E2E2C,
        'grass_color': 0x526548 if master else 0x758252,
        'foliage_color': 0x46604B if master else 0x5F7139,
        'mood_sound': {'sound': 'minecraft:ambient.cave', 'tick_delay': 6000, 'block_search_extent': 8, 'offset': 2.0},
        'ambient_sound': f'{NS}:forest.{"master" if master else "hidden"}.loop',
        'additions_sound': {'sound': f'{NS}:forest.{"master" if master else "hidden"}.additions', 'tick_chance': 0.004 if master else 0.0085},
    }
    if master:
        effects['particle'] = {'options': {'type': 'minecraft:white_ash'}, 'probability': 0.009}
        effects['music'] = {'sound': f'{NS}:forest.master.music', 'min_delay': 1200, 'max_delay': 3600, 'replace_current_music': True}
    w(f'{NS}/worldgen/biome/{name}.json', {
        'has_precipitation': True,
        'temperature': 0.6 if master else 0.65,
        'downfall': 0.9 if master else 0.8,
        'effects': effects,
        'spawners': {'monster': monsters, 'creature': common_creatures,
                     'ambient': [{'type': 'minecraft:bat', 'weight': 10, 'minCount': 8, 'maxCount': 8}],
                     'axolotls': [], 'underground_water_creature': [{'type': 'minecraft:glow_squid', 'weight': 10, 'minCount': 4, 'maxCount': 6}],
                     'water_creature': [], 'water_ambient': [], 'misc': []},
        'spawn_costs': {},
        'carvers': {'air': M(['cave', 'cave_extra_underground', 'canyon'])},
        'features': features,
    })

biome('hidden_forest', False)
biome('master_forest', True)

# ---------------------------------------------------------------- теги
w(f'minecraft/tags/worldgen/biome/is_forest.json', {'replace': False, 'values': [f'{NS}:hidden_forest', f'{NS}:master_forest']})
w(f'minecraft/tags/worldgen/biome/is_overworld.json', {'replace': False, 'values': [f'{NS}:hidden_forest', f'{NS}:master_forest']})
w(f'{NS}/tags/worldgen/biome/hidden_forests.json', {'replace': False, 'values': [f'{NS}:hidden_forest', f'{NS}:master_forest']})
print('ok')
