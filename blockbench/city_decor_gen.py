# Міський вуличний декор: моделі, стани, луту, переклади й текстури 16x16 для блоків CityDecorBlocks.
# Запуск: python blockbench/city_decor_gen.py (з кореня робочого простору). Перезапуск безпечний: пише лише свої файли,
# у спільні json (lang, теги) лише додає відсутні ключі.
import json, os, sys, random
from PIL import Image

W = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(W, 'src/main/resources/assets/mythology_olenchik')
D = os.path.join(W, 'src/main/resources/data')
NS = 'mythology_olenchik'


def faces(box, tex, skip=()):
    x0, y0, z0, x1, y1, z1 = box
    uv = {
        'north': [16 - x1, 16 - y1, 16 - x0, 16 - y0], 'south': [x0, 16 - y1, x1, 16 - y0],
        'east': [16 - z1, 16 - y1, 16 - z0, 16 - y0], 'west': [z0, 16 - y1, z1, 16 - y0],
        'up': [x0, z0, x1, z1], 'down': [x0, 16 - z1, x1, 16 - z0],
    }
    return {k: {'uv': v, 'texture': '#' + (tex[k] if isinstance(tex, dict) and k in tex else tex if isinstance(tex, str) else tex['all'])}
            for k, v in uv.items() if k not in skip}


def el(box, tex, skip=(), rot=None):
    e = {'from': box[:3], 'to': box[3:], 'faces': faces(box, tex, skip)}
    if rot:
        e['rotation'] = rot
    return e


IRON = NS + ':block/decor/forged'
GLASS = NS + ':block/decor/lamp_glass'
MODELS = {
    'lamp_base': ({'i': IRON}, [
        el([4, 0, 4, 12, 3, 12], 'i'), el([5, 3, 5, 11, 5, 11], 'i'), el([7, 5, 7, 9, 16, 9], 'i'),
        el([6.5, 9, 6.5, 9.5, 10, 9.5], 'i')]),
    'lamp_post': ({'i': IRON}, [
        el([7, 0, 7, 9, 16, 9], 'i'), el([6.5, 14, 6.5, 9.5, 15, 9.5], 'i')]),
    'lamp_head': ({'i': IRON, 'g': GLASS}, [
        el([7, 0, 7, 9, 1, 9], 'i'), el([5, 1, 5, 11, 2, 11], 'i'),
        el([5.5, 2, 5.5, 10.5, 8, 10.5], {'all': 'g', 'up': 'i', 'down': 'i'}),
        el([4.5, 8, 4.5, 11.5, 9, 11.5], 'i'), el([5.5, 9, 5.5, 10.5, 10, 10.5], 'i'),
        el([6.5, 10, 6.5, 9.5, 11, 9.5], 'i'), el([7.5, 11, 7.5, 8.5, 13, 8.5], 'i')]),
    # перед — на півночі, стіна — на півдні (z = 16)
    'wall_lantern': ({'i': IRON, 'g': GLASS}, [
        el([6, 9, 15, 10, 15, 16], 'i'), el([7.5, 13, 6, 8.5, 14, 15], 'i'), el([7.5, 10, 12, 8.5, 13, 13], 'i'),
        el([7.5, 9, 7.5, 8.5, 13, 8.5], 'i'),
        el([5, 8, 5, 11, 9, 11], 'i'), el([6, 9, 6, 10, 10, 10], 'i'),
        el([5.5, 2, 5.5, 10.5, 8, 10.5], {'all': 'g', 'up': 'i', 'down': 'i'}), el([5, 1, 5, 11, 2, 11], 'i')]),
    'bollard': ({'s': 'minecraft:block/polished_andesite'}, [
        el([3.5, 0, 3.5, 12.5, 2, 12.5], 's'), el([4.5, 2, 4.5, 11.5, 9, 11.5], 's'), el([5.5, 9, 5.5, 10.5, 11, 10.5], 's')]),
    'stone_bench': ({'s': 'minecraft:block/smooth_stone', 'l': 'minecraft:block/stone_bricks'}, [
        el([0, 6, 3, 16, 8, 13], 's'), el([1, 0, 4, 4, 6, 12], 'l'), el([12, 0, 4, 15, 6, 12], 'l')]),
    # бордюр: тесаний камінь з боку тротуару (південь), перед — до проїзду; два камені з швом посередині
    'kerb': ({'s': 'minecraft:block/polished_andesite', 't': 'minecraft:block/smooth_stone'}, [
        el([0, 0, 13, 7.9, 3, 16], {'all': 's', 'up': 't'}), el([8.1, 0, 13, 16, 3, 16], {'all': 's', 'up': 't'})]),
}
NAMES = {
    'lamp_base': ('Lamp post base', 'Цоколь ліхтарного стовпа'),
    'lamp_post': ('Lamp post', 'Кований ліхтарний стовп'),
    'lamp_head': ('Street lamp', 'Вуличний ліхтар'),
    'wall_lantern': ('Wall lantern', 'Настінний ліхтар'),
    'bollard': ('Stone bollard', 'Відбійна тумба'),
    'stone_bench': ('Stone bench', 'Кам’яна лава'),
    'kerb': ('Kerbstone', 'Бордюрний камінь'),
}


def write(p, obj):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def textures():
    r = random.Random(7)
    t = os.path.join(A, 'textures/block/decor')
    # коване залізо: майже чорне, з холодними відблисками й іржавими цятками
    im = Image.new('RGBA', (16, 16))
    for x in range(16):
        for y in range(16):
            v = 34 + r.randint(-5, 6) + (6 if (x + y) % 7 == 0 else 0)
            c = (v, v + 1, v + 4, 255)
            if r.random() < 0.04:
                c = (70, 44, 30, 255)
            if r.random() < 0.05:
                c = (v + 22, v + 24, v + 28, 255)
            im.putpixel((x, y), c)
    im.save(os.path.join(t, 'forged.png'))
    # скло ліхтаря: тепле світло, кована рамка по краю й хрестовина посередині
    im = Image.new('RGBA', (16, 16))
    for x in range(16):
        for y in range(16):
            if x in (0, 15) or y in (0, 15) or x == 8:
                v = 30 + r.randint(-4, 4)
                c = (v, v + 1, v + 4, 255)
            else:
                d = abs(x - 8) + abs(y - 9)
                c = (255, max(150, 225 - d * 6) + r.randint(-6, 6), max(60, 120 - d * 7) + r.randint(-8, 8), 255)
            im.putpixel((x, y), c)
    im.save(os.path.join(t, 'lamp_glass.png'))

DEC = NS + ':block/decor/'
SPRUCE = 'minecraft:block/spruce_planks'


def bunting():
    els = [el([0, 15, 7.75, 16, 15.5, 8.25], 'r')]
    for k, x in enumerate((0.5, 4.5, 8.5, 12.5)):
        t = 'f%d' % k
        els += [el([x, 13, 7.9, x + 3, 15, 8.1], t), el([x + 0.5, 11, 7.9, x + 2.5, 13, 8.1], t), el([x + 1, 9.5, 7.9, x + 2, 11, 8.1], t)]
    return ({'r': DEC + 'rope', 'f0': DEC + 'flag_red', 'f1': DEC + 'flag_yellow', 'f2': DEC + 'flag_blue', 'f3': DEC + 'flag_green'}, els)


def crate(fruit):
    return ({'c': DEC + 'crate', 'p': DEC + 'produce_' + fruit, 'w': SPRUCE}, [
        el([1, 0, 1, 15, 9, 15], {'all': 'c', 'up': 'w', 'down': 'w'}),
        el([2, 9, 2, 14, 11, 14], 'p')])


def awning(col):
    # полотно від стіни (південь) похило вниз до вулиці (північ), спереду — підзор
    rot = {'origin': [8, 15, 16], 'axis': 'x', 'angle': 22.5, 'rescale': True}
    return ({'a': DEC + 'awning_' + col}, [
        el([0, 14.5, 0, 16, 15, 16], 'a', rot=rot),
        el([0, 6, 0, 16, 9, 0.5], 'a')])


MODELS.update({
    'bunting': bunting(),
    'crate_apples': crate('apples'), 'crate_carrots': crate('carrots'), 'crate_cabbage': crate('cabbage'), 'crate_beets': crate('beets'),
    'sack': ({'s': DEC + 'sack'}, [el([3, 0, 3, 13, 10, 13], 's'), el([4, 10, 4, 12, 11, 12], 's'), el([6.5, 11, 6.5, 9.5, 13, 9.5], 's')]),
    # колесо воза на західному боці, над ним — дно воза з бортом
    'cart_wheel': ({'k': DEC + 'wheel', 'w': SPRUCE}, [
        el([0, 0, 1, 2, 14, 15], {'all': 'w', 'east': 'k', 'west': 'k'}), el([2, 6.5, 7, 16, 8, 9], 'w'), el([2, 14, 0, 16, 16, 16], 'w')]),
    # голоблі на два блоки (ставляться в лівий стовпчик воза): дві жердини від дна воза (південь) униз уперед, з поперечкою
    'cart_shafts': ({'w': 'minecraft:block/stripped_spruce_log'}, [
        el([10.5, 13.5, 0, 12, 15, 16], 'w', rot={'origin': [16, 14, 16], 'axis': 'x', 'angle': -22.5}),
        el([20, 13.5, 0, 21.5, 15, 16], 'w', rot={'origin': [16, 14, 16], 'axis': 'x', 'angle': -22.5}),
        el([10.5, 7, 2.5, 21.5, 8.5, 4], 'w')]),
    'awning_red': awning('red'), 'awning_blue': awning('blue'), 'awning_green': awning('green'), 'awning_yellow': awning('yellow'),
})
NAMES.update({
    'bunting': ('Bunting', 'Гірлянда прапорців'),
    'crate_apples': ('Crate of apples', 'Ящик яблук'), 'crate_carrots': ('Crate of carrots', 'Ящик моркви'),
    'crate_cabbage': ('Crate of cabbage', 'Ящик капусти'), 'crate_beets': ('Crate of beets', 'Ящик буряків'),
    'sack': ('Sack', 'Мішок'), 'cart_wheel': ('Cart wheel', 'Колесо воза'), 'cart_shafts': ('Cart shafts', 'Голоблі'),
    'awning_red': ('Red awning', 'Червона маркіза'), 'awning_blue': ('Blue awning', 'Синя маркіза'),
    'awning_green': ('Green awning', 'Зелена маркіза'), 'awning_yellow': ('Yellow awning', 'Жовта маркіза'),
})
AXE = {'crate_apples', 'crate_carrots', 'crate_cabbage', 'crate_beets', 'cart_wheel', 'cart_shafts'}


def textures2():
    r = random.Random(11)
    t = os.path.join(A, 'textures/block/decor')

    def j(c, a=8):
        return tuple(max(0, min(255, int(v + r.randint(-a, a)))) for v in c)

    def save(name, f):
        im = Image.new('RGBA', (16, 16))
        for x in range(16):
            for y in range(16):
                v = f(x, y)
                im.putpixel((x, y), v if len(v) == 4 else v + (255,))
        im.save(os.path.join(t, name + '.png'))

    save('rope', lambda x, y: j((150, 120, 80), 10) if (x + y) % 3 else j((110, 85, 55), 6))
    for n, c in (('red', (178, 40, 38)), ('yellow', (222, 180, 50)), ('blue', (48, 78, 168)), ('green', (58, 130, 62))):
        save('flag_' + n, lambda x, y, c=c: j(c, 6) if y % 5 else j(tuple(v - 25 for v in c), 4))
        # маркіза: смуги кольору й білого по 4 px
        save('awning_' + n, lambda x, y, c=c: j(c if (x // 4) % 2 == 0 else (232, 226, 210), 5))
    # ящик: дошки з темними щілинами
    save('crate', lambda x, y: j((70, 48, 30), 4) if y in (0, 5, 10, 15) or x in (0, 15) else j((158, 116, 72), 9))
    save('sack', lambda x, y: j((186, 160, 112), 10) if (x * 3 + y) % 4 else j((160, 136, 92), 6))

    def produce(base, dark, leaf=None, step=4):
        def f(x, y):
            cx = (x // step) * step + step / 2 - 0.5
            cy = (y // step) * step + step / 2 - 0.5
            d = abs(x - cx) + abs(y - cy)
            if leaf and d < 1:
                return j(leaf, 6)
            if d <= step / 2:
                return j(base, 10) if d < step / 2 - 0.5 else j(dark, 6)
            return j(dark, 8)
        return f
    save('produce_apples', produce((196, 40, 36), (110, 24, 20), (90, 140, 50)))
    save('produce_beets', produce((128, 30, 62), (70, 16, 36), (70, 120, 50)))
    save('produce_cabbage', produce((140, 196, 96), (78, 130, 56), None, 8))
    save('produce_carrots', lambda x, y: j((90, 150, 50), 8) if y % 6 == 0 else j((228, 120, 30), 10) if (x + y * 2) % 7 < 5 else j((180, 82, 20), 8))

    # колесо: обід, вісім шпиць, маточина; поза колом прозоро
    def wheel(x, y):
        dx, dy = x - 7.5, y - 7.5
        d = (dx * dx + dy * dy) ** 0.5
        if d > 7.6:
            return (0, 0, 0, 0)
        if d > 6.2:
            return j((72, 50, 30), 5)
        if d < 1.8:
            return j((40, 40, 44), 4)
        if abs(dx) < 0.8 or abs(dy) < 0.8 or abs(abs(dx) - abs(dy)) < 0.9:
            return j((112, 80, 48), 6)
        return (0, 0, 0, 0)
    save('wheel', wheel)


# ------------------------------------------------------------------ декор за довідником: стіни, двері, вулиця, ремесла
STONE = 'minecraft:block/stone_bricks'
ANDES = 'minecraft:block/polished_andesite'
DARK = 'minecraft:block/dark_oak_planks'
POSTERS = ['theatre', 'fair', 'wanted', 'lost_cat', 'guild', 'ship']
SIGNS = ['bread', 'boot', 'mug', 'bottle', 'scissors', 'pot', 'book', 'anvil']


def poster(k):
    return ({'p': DEC + 'poster_' + k}, [el([1, 1, 15.6, 15, 15, 16], 'p')])


def sign(k):
    # кований кронштейн від стіни (південь) і дощечка на двох ланцюжках, знаком ремесла на обидва боки вулиці
    # дошка більша (12×12 px), у різьбленій рамці, на двох кільцях; кронштейн із завитком
    return ({'i': IRON, 'b': DEC + 'sign_' + k, 'w': DARK}, [
        el([7.5, 14.5, 0.5, 8.5, 15.5, 16], 'i'), el([7.5, 9, 14.5, 8.5, 16, 16], 'i'),
        el([7.5, 11.5, 9, 8.5, 12.5, 15], 'i', rot={'origin': [8, 12, 15], 'axis': 'x', 'angle': -45}),
        el([7.5, 15.5, 0.5, 8.5, 16, 1.5], 'i'),
        el([7.75, 13, 3, 8.25, 14.5, 3.5], 'i'), el([7.75, 13, 12.5, 8.25, 14.5, 13], 'i'),
        el([7.6, 1, 2, 8.4, 13, 14], {'all': 'w', 'east': 'b', 'west': 'b'})])


MODELS.update({'poster_' + k: poster(k) for k in POSTERS})
MODELS.update({'sign_' + k: sign(k) for k in SIGNS})
MODELS.update({
    'drainpipe': ({'t': DEC + 'tin'}, [el([6, 0, 12, 10, 16, 16], 't'), el([5.5, 7, 11.5, 10.5, 8, 16], 't')]),
    # низ ринви: коліно від стіни на вулицю, вода — на тротуар
    'drainpipe_shoe': ({'t': DEC + 'tin'}, [el([6, 4, 12, 10, 16, 16], 't'), el([6, 1, 8, 10, 5, 16], 't')]),
    'window_grille': ({'g': DEC + 'grille'}, [el([0, 0, 14.5, 16, 16, 15.5], 'g')]),
    'wall_plaque': ({'b': DEC + 'brass'}, [el([4, 6, 15, 12, 11, 16], 'b')]),
    # дашок над дверима: ґонтовий скат у два шари з карнизною дошкою, бічні вітрові дошки, балка на стіні, дві
    # фігурні консолі з підкосами (усе під одним кутом, щоб шари лягали щільно)
    'door_canopy': ({'w': DEC + 'shingle', 'k': DARK, 'l': 'minecraft:block/stripped_dark_oak_log'}, [
        el([-1, 14.5, 2, 17, 15.5, 16], 'w', rot={'origin': [8, 15, 16], 'axis': 'x', 'angle': 22.5, 'rescale': True}),
        el([-1, 15.5, 6, 17, 16.25, 16], 'w', rot={'origin': [8, 15, 16], 'axis': 'x', 'angle': 22.5, 'rescale': True}),
        el([-1, 13.5, 2, 17, 14.5, 3], 'k', rot={'origin': [8, 15, 16], 'axis': 'x', 'angle': 22.5, 'rescale': True}),
        el([-1.5, 13, 2, -0.5, 15.5, 16], 'k', rot={'origin': [8, 15, 16], 'axis': 'x', 'angle': 22.5, 'rescale': True}),
        el([16.5, 13, 2, 17.5, 15.5, 16], 'k', rot={'origin': [8, 15, 16], 'axis': 'x', 'angle': 22.5, 'rescale': True}),
        el([-1, 13.5, 14.5, 17, 15.5, 16], 'l'),
        el([0.5, 6, 14, 2.5, 14, 16], 'l'), el([13.5, 6, 14, 15.5, 14, 16], 'l'),
        el([0.75, 6, 13.5, 2.25, 7, 14], 'l'), el([13.75, 6, 13.5, 15.25, 7, 14], 'l'),
        el([0.75, 8, 6, 2.25, 9.5, 16], 'k', rot={'origin': [1.5, 9, 16], 'axis': 'x', 'angle': 45}),
        el([13.75, 8, 6, 15.25, 9.5, 16], 'k', rot={'origin': [14.5, 9, 16], 'axis': 'x', 'angle': 45})]),
    'wall_niche': ({'s': STONE, 'a': ANDES, 'c': DEC + 'icon', 'v': 'minecraft:block/white_candle', 'f': DEC + 'flame'}, [
        el([3, 2, 12, 4.5, 14, 16], 's'), el([11.5, 2, 12, 13, 14, 16], 's'), el([3, 12.5, 12, 13, 14, 16], 's'),
        el([4, 14, 13, 12, 15, 16], 'a'), el([2.5, 1, 11, 13.5, 2.5, 16], 'a'),
        el([4.5, 2.5, 15.4, 11.5, 12.5, 15.6], 'c'),
        el([7.5, 2.5, 13, 8.5, 5.5, 14], 'v'), el([7.75, 5.5, 13.25, 8.25, 6.5, 13.75], 'f')]),
    'wall_fountain': ({'s': STONE, 'a': ANDES, 'w': DEC + 'water', 'i': IRON}, [
        el([2, 0, 8, 14, 6, 16], {'all': 's', 'up': 'a'}), el([3, 6, 14, 13, 16, 16], 's'), el([2.5, 15, 13, 13.5, 16, 16], 'a'),
        el([3, 5.6, 9, 13, 6.1, 14.5], 'w'), el([6.5, 10, 11.5, 9.5, 13, 14], 'i'), el([7.5, 6, 10.5, 8.5, 10.5, 11.5], 'w')]),
    'hitching_post': ({'w': 'minecraft:block/stripped_spruce_log', 'i': IRON}, [
        el([1, 0, 7, 3, 11, 9], 'w'), el([13, 0, 7, 15, 11, 9], 'w'), el([0, 9, 7.25, 16, 10.5, 8.75], 'w'),
        el([5, 6.5, 7.6, 6, 9, 8.4], 'i'), el([10, 6.5, 7.6, 11, 9, 8.4], 'i')]),
    'ad_pillar': ({'s': STONE, 'p': DEC + 'ad_collage'}, [el([2, 0, 2, 14, 2, 14], 's'), el([3, 2, 3, 13, 16, 13], 'p')]),
    'ad_pillar_top': ({'s': ANDES, 'p': DEC + 'ad_collage', 'i': IRON}, [
        el([3, 0, 3, 13, 8, 13], 'p'), el([2, 8, 2, 14, 10, 14], 's'), el([4, 10, 4, 12, 12, 12], 'i'), el([6, 12, 6, 10, 13, 10], 'i')]),
    'bird_cage': ({'w': DARK, 'g': DEC + 'cage'}, [
        el([4, 0, 4, 12, 1, 12], 'w'), el([4.5, 1, 4.5, 11.5, 9, 11.5], 'g'), el([5, 9, 5, 11, 10, 11], 'w'), el([7.5, 10, 7.5, 8.5, 11, 8.5], 'w')]),
    'bread_tray': ({'w': 'minecraft:block/spruce_planks', 'b': DEC + 'bread'}, [
        el([1, 0, 2, 15, 1.5, 14], 'w'), el([1, 1.5, 2, 15, 2.5, 3], 'w'), el([1, 1.5, 13, 15, 2.5, 14], 'w'),
        el([2, 1.5, 4, 7, 4.5, 8], 'b'), el([8.5, 1.5, 3.5, 14, 4, 7.5], 'b'), el([4, 1.5, 9, 10, 5, 13], 'b')]),
    'apothecary_jars': ({'j': DEC + 'jar', 'l': DARK}, [
        el([2, 0, 3, 6, 7, 7], 'j'), el([2.5, 7, 3.5, 5.5, 8, 6.5], 'l'),
        el([8, 0, 2, 13, 9, 7], 'j'), el([8.5, 9, 2.5, 12.5, 10, 6.5], 'l'),
        el([5, 0, 9, 10, 6, 14], 'j'), el([5.5, 6, 9.5, 9.5, 7, 13.5], 'l')]),
    'cloth_bolts': ({'r': 'minecraft:block/red_wool', 'b': 'minecraft:block/blue_wool', 'y': 'minecraft:block/yellow_wool'}, [
        el([0, 0, 2, 16, 4, 6], 'r'), el([0, 0, 8, 16, 4, 12], 'b'), el([0, 4, 5, 16, 8, 9], 'y')]),
    'shoe_rack': ({'w': 'minecraft:block/spruce_planks', 'l': DEC + 'leather'}, [
        el([1, 0, 3, 2, 3, 13], 'w'), el([14, 0, 3, 15, 3, 13], 'w'), el([1, 3, 3, 15, 4, 13], 'w'),
        el([2.5, 4, 4, 5, 8, 7], 'l'), el([2.5, 4, 7, 5, 5.5, 10], 'l'), el([6, 4, 4, 8.5, 8, 7], 'l'), el([6, 4, 7, 8.5, 5.5, 10], 'l'),
        el([10.5, 4, 5, 13, 7, 8], 'l'), el([10.5, 4, 8, 13, 5.5, 11], 'l')]),
    'stool': ({'w': 'minecraft:block/spruce_planks'}, [
        el([4, 6, 4, 12, 7.5, 12], 'w'), el([4.5, 0, 4.5, 6, 6, 6], 'w'), el([10, 0, 4.5, 11.5, 6, 6], 'w'),
        el([4.5, 0, 10, 6, 6, 11.5], 'w'), el([10, 0, 10, 11.5, 6, 11.5], 'w')]),
    'gutter_grate': ({'g': DEC + 'grate'}, [el([2, 0, 2, 14, 0.5, 14], 'g')]),
})
NAMES.update({'poster_theatre': ('Theatre poster', 'Афіша вертепу'), 'poster_fair': ('Fair poster', 'Оголошення про ярмарок'),
              'poster_wanted': ('Wanted poster', 'Розшукується'), 'poster_lost_cat': ('Lost cat notice', 'Пропав кіт'),
              'poster_guild': ('Guild notice', 'Оголошення цеху'), 'poster_ship': ('Caravan notice', 'Відправлення валки')})
NAMES.update({'sign_bread': ('Baker sign', 'Вивіска пекаря'), 'sign_boot': ('Shoemaker sign', 'Вивіска шевця'),
              'sign_mug': ('Tavern sign', 'Вивіска шинку'), 'sign_bottle': ('Apothecary sign', 'Вивіска аптеки'),
              'sign_scissors': ('Tailor sign', 'Вивіска кравця'), 'sign_pot': ('Potter sign', 'Вивіска гончаря'),
              'sign_book': ('Bookshop sign', 'Вивіска книгарні'), 'sign_anvil': ('Smith sign', 'Вивіска коваля')})
NAMES.update({
    'drainpipe': ('Drainpipe', 'Ринва'), 'drainpipe_shoe': ('Drainpipe outlet', 'Коліно ринви'),
    'window_grille': ('Window grille', 'Ґрати на вікно'), 'wall_plaque': ('Brass plaque', 'Мосяжна табличка'),
    'door_canopy': ('Door canopy', 'Дашок над дверима'), 'wall_niche': ('Wall niche with icon', 'Ніша з іконкою'),
    'wall_fountain': ('Wall fountain', 'Настінний фонтанчик'), 'hitching_post': ('Hitching post', 'Коновʼязь'),
    'ad_pillar': ('Advertising pillar', 'Тумба оголошень'), 'ad_pillar_top': ('Advertising pillar top', 'Верх тумби оголошень'),
    'bird_cage': ('Empty cage', 'Порожня клітка'), 'bread_tray': ('Bread tray', 'Лоток з хлібом'),
    'apothecary_jars': ('Apothecary jars', 'Аптечні слоїки'), 'cloth_bolts': ('Bolts of cloth', 'Сувої тканини'),
    'shoe_rack': ('Shoe rack', 'Полиця з чоботами'), 'stool': ('Stool', 'Ослінчик'), 'gutter_grate': ('Gutter grate', 'Решітка стоку'),
})
AXE |= {'sign_' + k for k in SIGNS} | {'hitching_post', 'bird_cage', 'bread_tray', 'shoe_rack', 'stool', 'door_canopy', 'cloth_bolts'}


def textures3():
    r = random.Random(23)
    t = os.path.join(A, 'textures/block/decor')
    T = (0, 0, 0, 0)

    def j(c, a=8):
        return tuple(max(0, min(255, int(v + r.randint(-a, a)))) for v in c[:3]) + ((c[3],) if len(c) == 4 else (255,))

    def save(name, f):
        im = Image.new('RGBA', (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), f(x, y))
        im.save(os.path.join(t, name + '.png'))

    def stamp(px, art, pal, ox, oy):
        for dy, row in enumerate(art):
            for dx, ch in enumerate(row):
                if ch != '.':
                    px[(ox + dx, oy + dy)] = pal[ch]

    def poster_tex(name, paper, art, pal, ox, oy, header=None, lines=(), border=None):
        px = {}
        for y in range(16):
            for x in range(16):
                px[(x, y)] = j(paper, 6)
        if border:
            for k in range(1, 15):
                for p in ((k, 1), (k, 14), (1, k), (14, k)):
                    px[p] = j(border, 5)
        if header:
            for x in range(2, 14):
                for y in (2, 3):
                    px[(x, y)] = j(header, 6)
        for (y, x0, x1, c) in lines:
            for x in range(x0, x1):
                if r.random() < 0.8:
                    px[(x, y)] = j(c, 10)
        stamp(px, art, pal, ox, oy)
        px[(14, 14)] = j(tuple(max(0, v - 40) for v in paper), 4)  # загнутий куточок
        save('poster_' + name, lambda x, y: px[(x, y)])

    INK = (40, 34, 30)
    poster_tex('theatre', (120, 30, 32), ['.WW..DD.', 'WWWWDDDD', 'WkWWDkDD', 'WWWWDDDD', 'WkkWDDkD', '.WW..DD.'],
               {'W': (236, 230, 210, 255), 'D': (30, 26, 28, 255), 'k': (120, 30, 32, 255)}, 4, 5, header=(226, 186, 60), border=(226, 186, 60),
               lines=[(12, 3, 13, (226, 186, 60))])
    poster_tex('fair', (232, 210, 150), ['..rrrr..', '.r.rr.r.', 'r..rr..r', 'rrrrrrrr', 'r..rr..r', '.r.rr.r.', '..rrrr..'],
               {'r': (170, 40, 34, 255)}, 4, 5, header=(170, 40, 34), lines=[(13, 3, 13, INK)])
    poster_tex('wanted', (214, 196, 150), ['..bbbb..', '.bssssb.', '.sksskS.', '.ssssss.', '..smms..', '...ss...', '.cccccc.'],
               {'b': (70, 46, 30, 255), 's': (200, 150, 110, 255), 'k': (30, 24, 20, 255), 'S': (30, 24, 20, 255), 'm': (110, 60, 50, 255), 'c': (80, 70, 60, 255)},
               4, 4, header=INK, lines=[(12, 3, 13, INK), (13, 5, 11, (150, 40, 30))])
    poster_tex('lost_cat', (238, 236, 228), ['k...k...', 'kk.kk...', 'kkkkk...', 'kgkgk..k', 'kkkkk..k', '.kkkkkkk', '.kkkkkk.', '.k.k.k..'],
               {'k': (26, 24, 26, 255), 'g': (200, 200, 60, 255)}, 4, 3, lines=[(12, 3, 13, INK), (13, 3, 10, INK)])
    poster_tex('guild', (226, 220, 200), ['...y....', '..yyy...', 'yyyyyyy.', '.yyyyy..', '.yy.yy..'],
               {'y': (220, 180, 50, 255)}, 4, 4, header=(50, 70, 140), lines=[(10, 3, 13, INK), (11, 3, 12, INK), (12, 3, 9, INK)])
    poster_tex('ship', (230, 222, 196), ['...w....', '...ww...', '...www..', '...wwww.', 'bbbbbbbb', '.bbbbbb.', 'BBBBBBBB', 'B.BB.BB.'],
               {'w': (248, 246, 236, 255), 'b': (110, 70, 40, 255), 'B': (50, 90, 160, 255)}, 4, 3, lines=[(13, 3, 13, INK)])
    # 32x32: мальовані афіші (posters32.py) поверх 16-піксельних вище
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import posters32
    for k in posters32.KINDS:
        posters32.paint(k).save(os.path.join(t, 'poster_' + k + '.png'))
    # дощечки вивісок: темна рамка, світле поле, знак ремесла 8×8 у полі (ребро дошки — x 3..12, y 4..13)
    ICONS = {
        'bread': (['........', '..bbbb..', '.bBbBbb.', 'bbbbbbbb', 'bBbbBbbb', 'bbbbbbbb', '.bbbbbb.', '........'], {'b': (196, 140, 70), 'B': (240, 210, 150)}),
        'boot': (['..bbb...', '..bbb...', '..bbb...', '..bbb...', '..bbbb..', '..bbbbbb', '..bbbbbb', '..kkkkkk'], {'b': (110, 66, 36), 'k': (40, 30, 24)}),
        'mug': (['.wwwww..', '.yyyyy..', '.yyyyyyy', '.yyyyy.y', '.yyyyy.y', '.yyyyyyy', '.yyyyy..', '.yyyyy..'], {'w': (250, 248, 240), 'y': (210, 160, 60)}),
        'bottle': (['...kk...', '...gg...', '...gg...', '..gggg..', '.gggggg.', '.grrrrg.', '.grrrrg.', '.gggggg.'], {'k': (110, 80, 50), 'g': (130, 190, 180), 'r': (170, 50, 60)}),
        'scissors': (['.i....i.', '..i..i..', '...ii...', '...ii...', '..o..o..', '.o.o.o.o', '.o.o.o.o', '..o..o..'], {'i': (190, 196, 204), 'o': (60, 60, 66)}),
        'pot': (['..rrrr..', '...rr...', '..rrrr..', '.rrRRrr.', 'rrrrrrrr', 'rrRRRRrr', '.rrrrrr.', '..rrrr..'], {'r': (176, 92, 56), 'R': (230, 200, 150)}),
        'book': (['........', '.rrrrrr.', '.rwwwwr.', '.rwkkwr.', '.rwwwwr.', '.rwkkwr.', '.rrrrrr.', '........'], {'r': (130, 40, 40), 'w': (240, 232, 210), 'k': (60, 50, 40)}),
        'anvil': (['........', 'kkkkkkk.', '.kkkkkkk', '...kkk..', '...kkk..', '..kkkkk.', '.kkkkkkk', '........'], {'k': (54, 56, 62)}),
    }
    # мальована дошка 12×12 (x 2..13, y 3..14): різьблена рамка з позолотою по кутах, поле свого кольору для кожного
    # ремесла, знак — з темним обведенням, світлом згори й тінню знизу (читається здалеку, як мальовані вивіски цехів)
    FIELD = {'bread': (232, 214, 170), 'boot': (150, 176, 150), 'mug': (150, 46, 40), 'bottle': (60, 96, 70), 'scissors': (70, 90, 140),
             'pot': (226, 206, 160), 'book': (110, 70, 110), 'anvil': (196, 120, 60)}
    for k, (art, pal) in ICONS.items():
        px = {}
        field = FIELD[k]
        for y in range(16):
            for x in range(16):
                if x in (2, 13) or y in (3, 14):
                    c = (64, 42, 24) if (x, y) not in ((2, 3), (13, 3), (2, 14), (13, 14)) else (214, 172, 70)
                    px[(x, y)] = j(c, 5)
                elif x in (3, 12) or y in (4, 13):
                    px[(x, y)] = j((176, 136, 60) if y == 4 or x == 3 else (120, 84, 36), 5)
                else:
                    px[(x, y)] = j(field, 6)
        ox, oy = 4, 5
        cells = {(ox + dx, oy + dy): ch for dy, row in enumerate(art) for dx, ch in enumerate(row) if ch != '.'}
        for (x, y), ch in cells.items():
            for nx, ny in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if (nx, ny) not in cells and 4 <= nx <= 11 and 5 <= ny <= 12:
                    px[(nx, ny)] = j((34, 24, 18), 3)
        for (x, y), ch in cells.items():
            c = pal[ch]
            if (x, y - 1) not in cells:
                c = tuple(min(255, v + 40) for v in c)
            elif (x, y + 1) not in cells:
                c = tuple(max(0, v - 40) for v in c)
            px[(x, y)] = j(c, 4)
        # 32x32: мальовані знаки ремесел (shop_signs32.py); 16-піксельна сітка вище лишилась як запас
        sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
        import shop_signs32
        shop_signs32.paint(k).save(os.path.join(t, 'sign_' + k + '.png'))
    save('tin', lambda x, y: j((128, 132, 136) if x % 4 else (100, 104, 108), 6))
    save('grille', lambda x, y: j((40, 40, 46), 4) if x % 4 == 1 or y in (1, 8, 14) else T)
    save('cage', lambda x, y: j((150, 120, 50), 6) if x % 3 == 0 or y in (0, 15) else T)
    save('grate', lambda x, y: j((44, 44, 50), 5) if x % 3 == 0 or y in (0, 15) or x in (0, 15) else (14, 14, 16, 255))
    save('brass', lambda x, y: j((70, 54, 26), 4) if x in (0, 15) or y in (0, 15) else j((40, 30, 16), 4) if y in (6, 9) and 3 <= x <= 12 else j((196, 158, 72), 10))
    save('shingle', lambda x, y: j((60, 44, 34), 4) if y % 4 == 3 else j((118, 84, 56), 10) if (x + (y // 4) * 2) % 5 else j((90, 64, 44), 6))

    def icon(x, y):
        d = (x - 8) ** 2 + (y - 5) ** 2
        if x in (0, 15) or y in (0, 15) or 3 < d < 8:
            return j((200, 160, 60), 6)  # позолочена рамка й німб
        if d <= 3:
            return j((210, 170, 130), 6)  # лик
        return j((150, 40, 40), 8) if y > 8 else j((60, 80, 140), 6)
    # стара синьо-червона ікона — замінена мальованою 32x32 (holy_icons32.py): Одигітрія
    import holy_icons32
    holy_icons32.paint('hodegetria').save(os.path.join(t, 'icon.png'))
    save('flame', lambda x, y: (255, 200 + r.randint(0, 40), 80, 255))
    save('water', lambda x, y: j((60, 110, 190), 12))
    save('bread', lambda x, y: j((236, 196, 130), 8) if (x * 5 + y * 3) % 7 == 0 else j((178, 112, 52), 10))
    save('jar', lambda x, y: j((190, 220, 214, 170), 6) if y < 3 else j((120, 60, 120, 230), 10) if y > 9 else j((150, 190, 180, 200), 8))
    save('leather', lambda x, y: j((104, 62, 34), 8) if y % 6 else j((70, 40, 22), 4))

    def collage(x, y):
        # тумба оголошень: смуги наклеєних афіш різних кольорів, по кілька рядків «тексту»
        band = (y // 4 + (x // 8) * 2) % 5
        base = [(226, 216, 186), (200, 70, 60), (230, 200, 90), (110, 140, 190), (238, 236, 228)][band]
        if y % 4 == 2 and 1 <= x % 8 <= 6:
            return j((50, 44, 40), 10)
        return j(base, 6)
    save('ad_collage', collage)


def main():
    textures()
    textures2()
    textures3()
    for name, (tex, els) in MODELS.items():
        first = next(iter(tex.values()))
        write(os.path.join(A, 'models/block', name + '.json'),
              {'parent': 'block/block', 'render_type': 'cutout', 'textures': dict(tex, particle=first), 'elements': els})
        write(os.path.join(A, 'models/item', name + '.json'), {'parent': NS + ':block/' + name})
        write(os.path.join(A, 'blockstates', name + '.json'), {'variants': {
            'facing=north': {'model': NS + ':block/' + name},
            'facing=east': {'model': NS + ':block/' + name, 'y': 90},
            'facing=south': {'model': NS + ':block/' + name, 'y': 180},
            'facing=west': {'model': NS + ':block/' + name, 'y': 270}}})
        write(os.path.join(D, NS, 'loot_tables/blocks', name + '.json'), {'type': 'minecraft:block', 'pools': [
            {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': NS + ':' + name}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    for lang, i in (('en_us', 0), ('uk_ua', 1)):
        p = os.path.join(A, 'lang', lang + '.json')
        d = json.load(open(p, encoding='utf-8'))
        for name, n in NAMES.items():
            d.setdefault('block.%s.%s' % (NS, name), n[i])
        write(p, d)
    for tool, names in (('pickaxe', [n for n in MODELS if n not in AXE]), ('axe', sorted(AXE))):
        p = os.path.join(D, 'minecraft/tags/blocks/mineable/%s.json' % tool)
        d = json.load(open(p, encoding='utf-8'))
        for name in names:
            if NS + ':' + name not in d['values']:
                d['values'].append(NS + ':' + name)
        write(p, d)
    print('ok', len(MODELS))


main()
