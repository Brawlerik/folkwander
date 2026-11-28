"""Woven linen canvas, seams and thin roof/curtain geometry for the travelling fair."""
from pathlib import Path
import json
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / 'src/main/resources'
A = RES / 'assets/mythology_olenchik'
COLORS = {
    'white': (219, 207, 173), 'orange': (182, 104, 47), 'magenta': (148, 75, 105),
    'light_blue': (103, 147, 160), 'yellow': (198, 159, 66), 'lime': (130, 151, 66),
    'pink': (189, 128, 123), 'gray': (83, 79, 70), 'light_gray': (154, 147, 130),
    'cyan': (65, 121, 123), 'purple': (111, 77, 126), 'blue': (61, 86, 128),
    'brown': (112, 78, 49), 'green': (83, 112, 68), 'red': (153, 63, 46), 'black': (54, 51, 43),
}


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


# ------------------------------------------------------------------ форми полотна
# Скат: нижня поверхня в блоці даху йде від -6 px (на початку блока) до +10 px (у кінці), тобто стовп під дахом
# (верх рівно на межі блока, ширина 6..10 px) торкається ската ближнім краєм, а «шапочка» заповнює клин над ним.
# Усі вертикальні полотнища — по осі стовпів (7.3..8.7 px). У типовому напрямку (south) скат здіймається до +z.
FLAT, SLOPE, PANEL, PANEL_EXT, PANEL_TALL, PANEL_TALL_EXT, GABLE_CUT, GABLE_FILL, POST_CAP, GABLE_CUT_EXT = range(10)
FORMS = 10
T0, T1 = 7.3, 8.7


def auto_uv(face, f, t):
    """UV як у Minecraft за замовчуванням, але зсунуте в межі 0..16 (для частин, що виходять за блок)."""
    uv = {'down': [f[0], 16 - t[2], t[0], 16 - f[2]], 'up': [f[0], f[2], t[0], t[2]],
          'north': [16 - t[0], 16 - t[1], 16 - f[0], 16 - f[1]], 'south': [f[0], 16 - t[1], t[0], 16 - f[1]],
          'west': [f[2], 16 - t[1], t[2], 16 - f[1]], 'east': [16 - t[2], 16 - t[1], 16 - f[2], 16 - f[1]]}[face]
    for i in (0, 1):
        lo = min(uv[i], uv[i + 2])
        shift = -16 * (lo // 16) if lo < 0 or lo >= 16 else 0
        uv[i] += shift; uv[i + 2] += shift
        uv[i], uv[i + 2] = max(0, min(16, uv[i])), max(0, min(16, uv[i + 2]))
    return [round(v, 4) for v in uv]


ALL = ('up', 'down', 'north', 'south', 'east', 'west')


def box(f, t, tex='#cloth', rotation=None, uv=None, faces=ALL):
    e = {'from': [round(v, 4) for v in f], 'to': [round(v, 4) for v in t],
         'faces': {face: {'texture': tex, 'uv': uv or auto_uv(face, f, t)} for face in faces}}
    if rotation:
        e['rotation'] = rotation
    return e


def slope():
    return box([0, -6, 0], [16, -4.6, 22.6274], rotation={'origin': [8, -6, 0], 'axis': 'x', 'angle': -45}, uv=[0, 0, 16, 16])


def panel(tall=False, ext=False):
    out = [box([0, 0, T0], [16, 16, T1])]
    if tall:
        out.append(box([0, 16, T0], [16, 19, T1]))
    if ext:  # полотнище заходить на 6 px у сусідній блок — до самої жердини (у типовому напрямку — до -x)
        out.append(box([-6, 0, T0], [0, 19 if tall else 16, T1]))
    return out


SIDES = ('west', 'east')


def gable_strips(z0, z1, top, bottom=0):
    return [box([T0, bottom, z], [T1, top(z), z + 1], faces=SIDES) for z in range(z0, z1)]


def elements(form):
    if form == FLAT:
        return [box([0, 0, 0], [16, 1.4, 16], uv=[0, 0, 16, 16])]
    if form == SLOPE:
        return [slope()]
    if form in (PANEL, PANEL_EXT, PANEL_TALL, PANEL_TALL_EXT):
        return panel(form in (PANEL_TALL, PANEL_TALL_EXT), form in (PANEL_EXT, PANEL_TALL_EXT))
    if form in (GABLE_CUT, GABLE_CUT_EXT):
        # Верхній блок фронтону несе ВЕСЬ трикутник аж до ската (заходить у блок даху вище), тож трикутник того самого
        # кольору й полотна, що й стіна під ним. Сходинки по 1 px (верх на 1.4 px над низом ската) ховаються в товщині даху.
        top = lambda z: z + 11.4
        out = gable_strips(0, 5, top) + [box([T0, 0, 5], [T1, 16, 16], faces=SIDES)]
        out += gable_strips(5, 16, top, bottom=16)
        if form == GABLE_CUT_EXT:  # крайнє полотнище — ще 6 px до жердини, над її верхівкою
            out += gable_strips(-6, 0, top)
        return out
    if form == GABLE_FILL:  # колишній «скат із трикутником» — тепер трикутник належить стіні
        return [slope()]
    # скат над жердиною: дерев'яний клин на верхівці жердини (полотнище фронтону приходить від стіни)
    return [slope()] + [box([6, 0, z], [10, z - 5, z + 1], tex='#post') for z in range(6, 10)]


variants = {}
for name, base in COLORS.items():
    cloth = Image.new('RGB', (32, 32))
    for y in range(32):
        for x in range(32):
            # Regular warp/weft, folded hems and two rows of tiny stitches.
            light = (5 if x % 2 == 0 else -4) + (3 if y % 3 == 0 else 0)
            if x in (0, 1, 30, 31):
                light -= 16
            if x in (3, 28) and y % 4 in (0, 1):
                light += 31
            if y in (1, 30):
                light -= 9
            cloth.putpixel((x, y), tuple(max(0, min(255, c + light)) for c in base))
    target = A / f'textures/block/fair_canvas_{name}.png'
    target.parent.mkdir(parents=True, exist_ok=True)
    cloth.save(target)
    for form in range(FORMS):
        model = f'block/fair_canvas_{name}_{form}'
        textures = {'cloth': f'mythology_olenchik:block/fair_canvas_{name}', 'particle': '#cloth'}
        if form == POST_CAP:
            textures['post'] = 'minecraft:block/spruce_planks'
        write(A / f'models/{model}.json', {'ambientocclusion': False, 'textures': textures, 'elements': elements(form)})
        for facing, angle in (('south', 0), ('west', 90), ('north', 180), ('east', 270)):
            variants[f'color={name},facing={facing},form={form}'] = {'model': f'mythology_olenchik:{model}', 'y': angle}
write(A / 'blockstates/fair_canvas.json', {'variants': variants})
write(A / 'models/item/fair_canvas.json', {'parent': 'mythology_olenchik:block/fair_canvas_white_0'})
write(RES / 'data/mythology_olenchik/loot_tables/blocks/fair_canvas.json', {
    'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [
        {'type': 'minecraft:item', 'name': 'mythology_olenchik:fair_canvas'}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
write(RES / 'data/mythology_olenchik/recipes/fair_canvas.json', {
    'type': 'minecraft:crafting_shaped', 'pattern': ['WWW', 'S S'],
    'key': {'W': {'item': 'minecraft:white_wool'}, 'S': {'item': 'minecraft:stick'}},
    'result': {'item': 'mythology_olenchik:fair_canvas', 'count': 8}})
for language, label in (('uk_ua', 'Натягнуте ярмаркове полотно'), ('en_us', 'Stretched Fair Canvas')):
    path = A / f'lang/{language}.json'
    data = json.loads(path.read_text(encoding='utf-8'))
    data['block.mythology_olenchik.fair_canvas'] = label
    write(path, data)
print('Generated fair canvas: 16 woven fabrics, roofs, gables, post caps and curtains.')
