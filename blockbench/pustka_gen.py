"""
Пустка — покинута хата в селищі (ту саму хатину, що й у старця, але давно занедбану).
Стіни зі щербинами, дах дірявий, дверей нема, вікна порожні, всюди пил і павутиння.
На холодній печі лежить старий личак — у ньому живе домовик-сирота.

Запуск: python pustka_gen.py <client-extra.jar>
Пише data/mythology_olenchik/structures/village/abandoned_hut_<type>.nbt
"""
import os
import sys
import random

from elder_house_gen import IntList, save, read_entrance, STYLES, SX, SY, SZ, HERE

CRACKED = {'minecraft:cobblestone': 'minecraft:mossy_cobblestone', 'minecraft:white_terracotta': 'minecraft:light_gray_terracotta',
           'minecraft:smooth_sandstone': 'minecraft:sandstone'}


def build(vtype, entrance):
    s = STYLES[vtype]
    wd = s['wood']
    rnd = random.Random('pustka-' + vtype)
    g = {}

    def put(x, y, z, name, **props):
        g[(x, y, z)] = (name, props)

    for x in range(SX):
        for y in range(SY):
            for z in range(SZ):
                put(x, y, z, 'minecraft:air')
    # фундамент і підлога: дошки подекуди прогнили (замість них земля)
    for x in range(1, 8):
        for z in range(1, 8):
            if x in (1, 7) or z in (1, 7):
                put(x, 0, z, 'minecraft:mossy_cobblestone' if rnd.random() < 0.5 else s['base'])
            else:
                put(x, 0, z, 'minecraft:coarse_dirt' if rnd.random() < 0.25 else s['floor'])
    # стіни зі щербинами
    for y in (1, 2, 3):
        for x in range(1, 8):
            for z in range(1, 8):
                if not (x in (1, 7) or z in (1, 7)):
                    continue
                corner = x in (1, 7) and z in (1, 7)
                if corner:
                    put(x, y, z, s['post'], **({'axis': 'y'} if 'log' in s['post'] else {}))
                elif y == 3 and rnd.random() < 0.3:
                    pass  # обвалилось
                else:
                    wall = s['wall']
                    if rnd.random() < 0.35:
                        wall = CRACKED.get(wall, wall)
                    put(x, y, z, wall)
    # стеля частково обвалена, дах із дірками (почорніла солома — темний дуб / павутина)
    for x in range(SX):
        for z in range(SZ):
            r = rnd.random()
            if x in (0, 8) or z in (0, 8):
                if r < 0.7:
                    put(x, 4, z, 'minecraft:hay_block', axis='y')
            elif r < 0.6:
                put(x, 4, z, f'minecraft:{wd}_planks' if r < 0.45 else 'minecraft:dark_oak_planks')
    for lvl, a, b in ((5, 1, 7), (6, 2, 6), (7, 3, 5)):
        for x in range(a, b + 1):
            for z in range(a, b + 1):
                if rnd.random() < 0.65:
                    put(x, lvl, z, 'minecraft:hay_block', axis='y')
    # димар уцілів (піч стоїть)
    put(2, 5, 6, 'minecraft:mossy_cobblestone')
    put(2, 6, 6, 'minecraft:cobblestone')
    put(2, 7, 6, 'minecraft:cobblestone_wall', up='true', north='none', south='none', east='none', west='none', waterlogged='false')
    # дверей нема — порожній проріз
    put(1, 1, 4, 'minecraft:air')
    put(1, 2, 4, 'minecraft:air')
    # вікна порожні, подекуди павутина
    for (x, z) in ((4, 1), (4, 7), (7, 3), (7, 5)):
        put(x, 2, z, 'minecraft:cobweb' if rnd.random() < 0.4 else 'minecraft:air')
    # холодна піч, а на ній — старий личак
    put(2, 1, 6, 'minecraft:furnace', facing='east', lit='false')
    put(2, 2, 6, 'mythology_olenchik:old_lapot', facing='east')
    put(2, 3, 6, 'minecraft:cobblestone')
    # рештки хатнього скарбу: перекинута лава, порожня скриня, розбиті горщики, павутиння, пил
    put(6, 1, 6, f'minecraft:{wd}_slab', type='bottom', waterlogged='false')
    put(4, 1, 6, f'minecraft:{wd}_stairs', facing='west', half='bottom', shape='straight', waterlogged='false')
    put(6, 1, 2, 'minecraft:barrel', facing='up', open='true')
    put(5, 1, 2, 'minecraft:flower_pot')
    put(3, 1, 2, 'minecraft:dead_bush')
    for (x, y, z) in ((2, 3, 2), (6, 3, 2), (6, 3, 6), (2, 3, 4), (5, 3, 5), (3, 3, 3)):
        put(x, y, z, 'minecraft:cobweb')
    for x in range(2, 7):
        for z in range(2, 7):
            if g[(x, 1, z)][0] == 'minecraft:air' and rnd.random() < 0.3:
                put(x, 1, z, 'mythology_olenchik:dust')
    # jigsaw-вхід
    jig = {k: str(v) for k, v in entrance.items()}
    jig['final_state'] = f'minecraft:{wd}_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]'
    put(0, 0, 4, 'minecraft:jigsaw', orientation='west_up')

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
        b = {'pos': IntList(pos), 'state': index[key]}
        if name == 'minecraft:jigsaw':
            b['nbt'] = jig
        elif name in ('minecraft:furnace', 'minecraft:barrel'):
            b['nbt'] = {'id': name}
        blocks.append(b)
    return {'size': IntList([SX, SY, SZ]), 'entities': [], 'blocks': blocks, 'palette': palette, 'DataVersion': 3465}


if __name__ == '__main__':
    jar = sys.argv[1]
    out = os.path.join(HERE, '..', 'src', 'main', 'resources', 'data', 'mythology_olenchik', 'structures', 'village')
    os.makedirs(out, exist_ok=True)
    for t in STYLES:
        save(os.path.join(out, f'abandoned_hut_{t}.nbt'), build(t, read_entrance(jar, t)))
        print('ok', t)
