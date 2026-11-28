"""Двері з замком і ключ: текстури (дубові дошки, ковані смуги, личинка, загратоване віконце), blockstate,
моделі, іконки, лут, рецепти, теги, переклади. Запуск: python lockdoor_gen.py (MCreator може бути відкритий — .mcreator не чіпає)."""
import json
import os
import random
import sys
from collections import OrderedDict

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import icons_gen as ig  # noqa: E402

ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
D = os.path.join(ROOT, 'src', 'main', 'resources', 'data')
NS = 'mythology_olenchik'


def jdump(p, o):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8') as f:
        json.dump(o, f, ensure_ascii=False, indent=2)


def C(s):
    return ig.C(s)


WOOD = ['#4c3320', '#553a24', '#47301e', '#5b3f27']
SEAM = '#2c1c10'
EDGE = '#3a2616'
IRON, IRON_L, IRON_D = '#5c5c64', '#8e8e98', '#303036'


def boards(im, rnd):
    for x in range(16):
        for y in range(16):
            c = C(WOOD[(x // 4 + (y * 7 + x * 3) // 11) % len(WOOD)])
            k = 0.92 + rnd.random() * 0.14
            im.putpixel((x, y), ig.shade(c, k))
    for x in (4, 8, 12):
        for y in range(16):
            im.putpixel((x, y), C(SEAM))
    for y in range(16):
        im.putpixel((0, y), C(EDGE))
        im.putpixel((15, y), C(EDGE))
    # сучки й волокна
    for _ in range(5):
        x, y = rnd.randrange(1, 15), rnd.randrange(16)
        if x not in (4, 8, 12):
            im.putpixel((x, y), ig.shade(C(WOOD[0]), 0.7))


def band(im, y0, y1):
    for y in range(y0, y1 + 1):
        for x in range(16):
            im.putpixel((x, y), C(IRON_L if y == y0 else IRON if y < y1 else IRON_D))
    for x in (2, 6, 10, 13):
        im.putpixel((x, y0 + (y1 - y0) // 2), C('#b4b4be'))


def bottom():
    rnd = random.Random(7)
    im = Image.new('RGBA', (16, 16))
    boards(im, rnd)
    band(im, 1, 2)
    band(im, 12, 13)
    # кована накладка замка з личинкою
    for x in range(10, 14):
        for y in range(4, 10):
            im.putpixel((x, y), C(IRON if (x + y) % 5 else IRON_D))
    for x in range(10, 14):
        im.putpixel((x, 4), C(IRON_L))
        im.putpixel((x, 9), C(IRON_D))
    for y in range(4, 10):
        im.putpixel((10, y), C(IRON_L))
    for p in ((11, 5), (12, 5), (11, 6), (12, 6)):
        im.putpixel(p, C('#101012'))
    for p in ((11, 7), (11, 8)):
        im.putpixel(p, C('#101012'))
    im.putpixel((13, 5), C('#b4b4be'))
    im.putpixel((13, 8), C('#b4b4be'))
    # кільце-ручка
    for p in ((6, 5), (7, 5), (5, 6), (8, 6), (5, 7), (8, 7), (6, 8), (7, 8)):
        im.putpixel(p, C(IRON_L if p[1] < 7 else IRON))
    im.putpixel((6, 4), C(IRON_D))
    im.putpixel((7, 4), C(IRON_D))
    return im


def top():
    rnd = random.Random(11)
    im = Image.new('RGBA', (16, 16))
    boards(im, rnd)
    band(im, 2, 3)
    band(im, 14, 15)
    # загратоване віконце: рамка, просвіт, ковані прути
    for x in range(4, 12):
        for y in range(6, 12):
            im.putpixel((x, y), C(EDGE))
    for x in range(5, 11):
        for y in range(7, 11):
            im.putpixel((x, y), (0, 0, 0, 0))
    for y in range(7, 11):
        im.putpixel((7, y), C(IRON))
        im.putpixel((9, y), C(IRON_D))
    for x in range(5, 11):
        im.putpixel((x, 8), C(IRON_L if x in (7, 9) else IRON))
    return im


def item_icon(b, t):
    """Іконка: двері в повний зріст, звужені до 9 пікселів, з об'ємом і контуром."""
    tall = Image.new('RGBA', (16, 32))
    tall.paste(t, (0, 0))
    tall.paste(b, (0, 16))
    small = tall.resize((8, 16), Image.NEAREST)
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    im.alpha_composite(small, (4, 0))
    # личинку й кільце після стиснення підмальовуємо, щоб читались
    ig.pts(im, [(9, 10), (9, 11)], '#101012')
    ig.pts(im, [(7, 11)], ig.C('#8e8e98'))
    return ig.polish(im)


def key_icon():
    im, d = ig.new()
    d.ellipse((1, 1, 7, 7), outline=ig.C('#8a8a92'), width=2)
    ig.pts(im, [(2, 2), (3, 1)], '#d8d8e0')
    ig.pts(im, [(4, 4)], '#00000000')
    for k in range(6, 14):
        ig.px(im, k, k, '#9a9aa2')
        ig.px(im, k + 1, k, '#6a6a72')
    ig.pts(im, [(6, 6), (7, 7), (8, 8)], '#c8c8d0')
    d.rectangle((11, 13, 12, 15), fill=ig.C('#8a8a92'))
    d.rectangle((13, 11, 15, 12), fill=ig.C('#8a8a92'))
    ig.px(im, 14, 13, '#7a7a82')
    ig.px(im, 11, 15, '#6a6a72')
    return ig.polish(im)


def main():
    tb = os.path.join(A, 'textures', 'block')
    ti = os.path.join(A, 'textures', 'item')
    os.makedirs(tb, exist_ok=True)
    os.makedirs(ti, exist_ok=True)
    b, t = bottom(), top()
    b.save(os.path.join(tb, 'lock_door_bottom.png'))
    t.save(os.path.join(tb, 'lock_door_top.png'))
    item_icon(b, t).save(os.path.join(ti, 'lock_door.png'))
    key_icon().save(os.path.join(ti, 'key.png'))

    # моделі: 8 ванільних заготовок дверей
    for half in ('bottom', 'top'):
        for hinge in ('left', 'right'):
            for op in ('', '_open'):
                name = f'door_{half}_{hinge}{op}'
                jdump(os.path.join(A, 'models', 'block', f'lock_{name}.json'),
                      {'parent': 'minecraft:block/' + name, 'render_type': 'minecraft:cutout',
                       'textures': {'bottom': NS + ':block/lock_door_bottom', 'top': NS + ':block/lock_door_top'}})
    variants = OrderedDict()
    base = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
    for facing, y0 in base.items():
        for half in ('lower', 'upper'):
            for hinge in ('left', 'right'):
                for op in ('false', 'true'):
                    h = 'bottom' if half == 'lower' else 'top'
                    model = f'{NS}:block/lock_door_{h}_{hinge}' + ('_open' if op == 'true' else '')
                    y = (y0 + ((90 if hinge == 'left' else 270) if op == 'true' else 0)) % 360
                    v = {'model': model}
                    if y:
                        v['y'] = y
                    variants[f'facing={facing},half={half},hinge={hinge},open={op}'] = v
    jdump(os.path.join(A, 'blockstates', 'lock_door.json'), {'variants': variants})
    jdump(os.path.join(A, 'models', 'item', 'lock_door.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': NS + ':item/lock_door'}})
    jdump(os.path.join(A, 'models', 'item', 'key.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': NS + ':item/key'}})

    # лут: двері падають із нижньої половини
    jdump(os.path.join(D, NS, 'loot_tables', 'blocks', 'lock_door.json'), {
        'type': 'minecraft:block',
        'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{'type': 'minecraft:item', 'name': NS + ':lock_door', 'conditions': [
            {'condition': 'minecraft:block_state_property', 'block': NS + ':lock_door', 'properties': {'half': 'lower'}}]}],
                   'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    # рецепти: дерев'яні двері + залізо = двері з замком; три самородки й залізо = заготовка ключа
    jdump(os.path.join(D, NS, 'recipes', 'lock_door.json'), {
        'type': 'minecraft:crafting_shaped', 'category': 'redstone', 'pattern': ['N', 'D', 'I'],
        'key': {'N': {'item': 'minecraft:iron_nugget'}, 'D': {'tag': 'minecraft:wooden_doors'}, 'I': {'item': 'minecraft:iron_ingot'}},
        'result': {'item': NS + ':lock_door'}})
    jdump(os.path.join(D, NS, 'recipes', 'key.json'), {
        'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'pattern': ['NN', 'N ', 'N '],
        'key': {'N': {'item': 'minecraft:iron_nugget'}}, 'result': {'item': NS + ':key', 'count': 2}})
    # теги: сокира рубає; у «двері» — щоб інші моди й ванільна логіка бачили двері (не «дерев'яні» — моби не відчиняють)
    for path in (('minecraft', 'tags', 'blocks', 'mineable', 'axe.json'), ('minecraft', 'tags', 'blocks', 'doors.json'), ('minecraft', 'tags', 'items', 'doors.json')):
        p = os.path.join(D, *path)
        data = json.load(open(p, encoding='utf-8')) if os.path.exists(p) else {'replace': False, 'values': []}
        if NS + ':lock_door' not in data['values']:
            data['values'].append(NS + ':lock_door')
        jdump(p, data)

    lang = {'block.mythology_olenchik.lock_door': ('Locked Door', 'Двері з замком'), 'item.mythology_olenchik.key': ('Key', 'Ключ'),
            'item.mythology_olenchik.inn_key': ('Inn Room Key', 'Ключ від кімнати')}
    for path, i in ((os.path.join(A, 'lang', 'en_us.json'), 0), (os.path.join(A, 'lang', 'uk_ua.json'), 1)):
        data = json.load(open(path, encoding='utf-8'), object_pairs_hook=OrderedDict) if os.path.exists(path) else OrderedDict()
        for k, v in lang.items():
            data[k] = v[i]
        jdump(path, data)
    # прев'ю для перевірки: двері в повний зріст ×8
    prev = Image.new('RGBA', (16 * 3 + 8, 32), (60, 90, 60, 255))
    prev.alpha_composite(t, (0, 0))
    prev.alpha_composite(b, (0, 16))
    prev.alpha_composite(item_icon(b, t), (24, 0))
    prev.alpha_composite(key_icon(), (40, 0))
    prev.resize((prev.width * 8, prev.height * 8), Image.NEAREST).save(os.path.join(HERE, 'lockdoor_preview.png'))
    print('lockdoor ok')


if __name__ == '__main__':
    main()
