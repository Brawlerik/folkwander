"""Генерує хатину мудрого старця для селищ:
src/main/resources/data/mythology_olenchik/structures/village/elder_house_<type>.nbt
Запуск: python elder_house_gen.py <client-extra.jar>  (з jar береться jigsaw-вхід кожного типу селища)."""
import gzip, struct, io, sys, os, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from nbtlib_mini import load, plain  # noqa: E402


# ---------------- NBT writer
class Byte(int): pass
class Flt(float): pass
class IntList(list): pass
class DblList(list): pass


def w_str(f, s):
    b = s.encode('utf-8')
    f.write(struct.pack('>H', len(b)))
    f.write(b)


def tid(v):
    if isinstance(v, (Byte, bool)): return 1
    if isinstance(v, int): return 3
    if isinstance(v, Flt): return 5
    if isinstance(v, float): return 6
    if isinstance(v, str): return 8
    if isinstance(v, dict): return 10
    if isinstance(v, list): return 9
    raise TypeError(v)


def w_tag(f, v):
    t = tid(v)
    if t == 1: f.write(struct.pack('>b', int(v)))
    elif t == 3: f.write(struct.pack('>i', v))
    elif t == 5: f.write(struct.pack('>f', v))
    elif t == 6: f.write(struct.pack('>d', v))
    elif t == 8: w_str(f, v)
    elif t == 10:
        for k, x in v.items():
            f.write(bytes([tid(x)]))
            w_str(f, k)
            w_tag(f, x)
        f.write(b'\0')
    elif t == 9:
        et = tid(v[0]) if v else (3 if isinstance(v, IntList) else 6 if isinstance(v, DblList) else 10)
        f.write(bytes([et]))
        f.write(struct.pack('>i', len(v)))
        for x in v:
            w_tag(f, x)


def save(path, root):
    f = io.BytesIO()
    f.write(b'\x0a')
    w_str(f, '')
    w_tag(f, root)
    open(path, 'wb').write(gzip.compress(f.getvalue()))


def read_entrance(jar, vtype):
    z = zipfile.ZipFile(jar)
    d = plain((10, load(z.read(f'data/minecraft/structures/village/{vtype}/houses/{vtype}_small_house_1.nbt'))))
    for b in d['blocks']:
        st = d['palette'][b['state']]
        if st['Name'] == 'minecraft:jigsaw' and b['nbt']['name'] == 'minecraft:building_entrance':
            return b['nbt']
    raise SystemExit('no entrance for ' + vtype)


# ---------------- хатина-мазанка
STYLES = {
    'plains':  dict(wall='minecraft:white_terracotta', post='minecraft:stripped_oak_log', floor='minecraft:spruce_planks', base='minecraft:cobblestone', wood='oak', bed='minecraft:red_bed'),
    'taiga':   dict(wall='minecraft:white_terracotta', post='minecraft:spruce_log', floor='minecraft:spruce_planks', base='minecraft:mossy_cobblestone', wood='spruce', bed='minecraft:brown_bed'),
    'snowy':   dict(wall='minecraft:white_terracotta', post='minecraft:stripped_spruce_log', floor='minecraft:spruce_planks', base='minecraft:cobblestone', wood='spruce', bed='minecraft:blue_bed'),
    'savanna': dict(wall='minecraft:white_terracotta', post='minecraft:stripped_acacia_log', floor='minecraft:acacia_planks', base='minecraft:cobblestone', wood='acacia', bed='minecraft:orange_bed'),
    'desert':  dict(wall='minecraft:smooth_sandstone', post='minecraft:cut_sandstone', floor='minecraft:birch_planks', base='minecraft:sandstone', wood='birch', bed='minecraft:yellow_bed'),
}
ROOF = 'minecraft:hay_block'
SX, SY, SZ = 9, 8, 9


def build(vtype, entrance):
    s = STYLES[vtype]
    wd = s['wood']
    g = {}

    def put(x, y, z, name, **props):
        g[(x, y, z)] = (name, props)

    for x in range(SX):
        for y in range(SY):
            for z in range(SZ):
                put(x, y, z, 'minecraft:air')
    # фундамент і підлога
    for x in range(1, 8):
        for z in range(1, 8):
            put(x, 0, z, s['base'] if (x in (1, 7) or z in (1, 7)) else s['floor'])
    # стіни, кути — стовпи
    for y in (1, 2, 3):
        for x in range(1, 8):
            for z in range(1, 8):
                if x in (1, 7) or z in (1, 7):
                    corner = x in (1, 7) and z in (1, 7)
                    if corner:
                        put(x, y, z, s['post'], **({'axis': 'y'} if 'log' in s['post'] else {}))
                    else:
                        put(x, y, z, s['wall'])
    # солом'яний дах-піраміда зі звисом, дерев'яна стеля
    for x in range(SX):
        for z in range(SZ):
            if x in (0, 8) or z in (0, 8):
                put(x, 4, z, ROOF, axis='y')
            else:
                put(x, 4, z, f'minecraft:{wd}_planks')
    for lvl, a, b in ((5, 1, 7), (6, 2, 6), (7, 3, 5)):
        for x in range(a, b + 1):
            for z in range(a, b + 1):
                put(x, lvl, z, ROOF, axis='y')
    # димар над піччю
    put(2, 5, 6, 'minecraft:cobblestone')
    put(2, 6, 6, 'minecraft:cobblestone')
    put(2, 7, 6, 'minecraft:cobblestone_wall', up='true', north='none', south='none', east='none', west='none', waterlogged='false')
    # вхід із заходу
    door = dict(hinge='right', powered='false', facing='east', open='false')
    put(1, 1, 4, f'minecraft:{wd}_door', half='lower', **door)
    put(1, 2, 4, f'minecraft:{wd}_door', half='upper', **door)
    put(0, 2, 3, 'minecraft:wall_torch', facing='west')
    # вікна
    for (x, z, ns) in ((4, 1, False), (4, 7, False), (7, 3, True), (7, 5, True)):
        put(x, 2, z, 'minecraft:glass_pane', north=str(ns).lower(), south=str(ns).lower(), east=str(not ns).lower(), west=str(not ns).lower(), waterlogged='false')
    # піч у кутку, ліжко, книги, кафедра, свічки, квіти, лава, килимок, лампа
    put(2, 1, 6, 'minecraft:furnace', facing='east', lit='false')
    put(2, 2, 6, 'minecraft:cobblestone')
    put(2, 3, 6, 'minecraft:cobblestone')
    put(6, 1, 5, s['bed'], part='foot', facing='south', occupied='false')
    put(6, 1, 6, s['bed'], part='head', facing='south', occupied='false')
    put(6, 1, 2, 'minecraft:bookshelf')
    put(5, 1, 2, 'minecraft:bookshelf')
    put(6, 2, 2, 'minecraft:bookshelf')
    put(5, 2, 2, 'minecraft:potted_cornflower')
    put(3, 1, 2, 'minecraft:lectern', facing='south', has_book='false', powered='false')
    put(2, 1, 2, 'minecraft:barrel', facing='up', open='false')
    put(2, 2, 2, 'minecraft:candle', candles='3', lit='true', waterlogged='false')
    put(4, 1, 6, f'minecraft:{wd}_stairs', facing='north', half='bottom', shape='straight', waterlogged='false')
    put(4, 1, 4, 'minecraft:red_carpet')
    put(5, 1, 4, 'minecraft:red_carpet')
    put(4, 3, 4, 'minecraft:lantern', hanging='true', waterlogged='false')
    # jigsaw-вхід (стає сходинкою)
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
        elif name in ('minecraft:furnace', 'minecraft:barrel', 'minecraft:lectern'):
            b['nbt'] = {'id': name}
        blocks.append(b)
    elder = {'pos': DblList([4.5, 1.0, 3.5]), 'blockPos': IntList([4, 1, 3]),
             'nbt': {'id': 'mythology_olenchik:elder', 'PersistenceRequired': Byte(1), 'FromVillage': Byte(1), 'Rotation': [Flt(-90.0), Flt(0.0)]}}
    return {'size': IntList([SX, SY, SZ]), 'entities': [elder], 'blocks': blocks, 'palette': palette, 'DataVersion': 3465}


if __name__ == '__main__':
    jar = sys.argv[1]
    out = os.path.join(HERE, '..', 'src', 'main', 'resources', 'data', 'mythology_olenchik', 'structures', 'village')
    os.makedirs(out, exist_ok=True)
    for t in STYLES:
        e = read_entrance(jar, t)
        save(os.path.join(out, f'elder_house_{t}.nbt'), build(t, e))
        print('ok', t, e['pool'], e['target'])
