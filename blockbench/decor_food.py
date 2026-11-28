"""
Виконується всередині decor_gen.py (exec) після decor_work.py: піксель-арт іконок продуктів, рецепти, рушник у трьох виглядах.
"""


# ================================================================== піксель-арт іконок
def polish(im, light=1.18, dark=0.78, edge=0.42):
    """Об'єм: світло зверху-ліворуч, тінь знизу-праворуч, темний контур."""
    w, h = im.size
    src = im.copy()

    def op(x, y):
        return 0 <= x < w and 0 <= y < h and src.getpixel((x, y))[3] > 0

    for x in range(w):
        for y in range(h):
            p = src.getpixel((x, y))
            if p[3] == 0:
                continue
            if not op(x - 1, y) or not op(x, y - 1):
                im.putpixel((x, y), shade(p, light))
            elif not op(x + 1, y) or not op(x, y + 1):
                im.putpixel((x, y), shade(p, dark))
    return outline(im, edge)


def canvas():
    im = new()
    return im, ImageDraw.Draw(im)


def bowl(d, im, rim='#7a4a26', body='#a8683a', glaze='#3f7a4a', y=8):
    d.ellipse((1, y - 1, 14, y + 3), fill=C(rim))
    d.polygon([(1, y + 1), (14, y + 1), (12, y + 6), (3, y + 6)], fill=C(body))
    d.rectangle((5, y + 6, 10, y + 7), fill=C(rim))
    for x in range(3, 13, 3):
        px(im, x, y + 3, glaze)
        px(im, x + 1, y + 3, glaze)


def surface(d, c, y=8, x0=2, x1=13):
    d.ellipse((x0, y - 1, x1, y + 2), fill=C(c))


def ic_boroshno():
    im, d = canvas()
    d.polygon([(4, 4), (11, 4), (14, 13), (13, 15), (2, 15), (1, 13)], fill=C('#e8dcc0'))
    d.polygon([(5, 1), (10, 1), (11, 4), (4, 4)], fill=C('#d8c8a0'))
    d.line([(4, 4), (11, 4)], fill=C('#8a6a3a'))
    d.line([(4, 5), (11, 5)], fill=C('#a8884a'))
    for y in range(7, 14, 2):
        px(im, 3, y, '#cbbd98')
    d.rectangle((5, 8, 10, 11), fill=C('#c83a2a'))
    d.rectangle((6, 9, 9, 10), fill=C('#e8dcc0'))
    px(im, 7, 9, '#c83a2a')
    for (x, y) in ((6, 0), (7, 0), (8, 0)):
        px(im, x, y, '#f4f0e6')
    return polish(im)


def ic_tertyi_mak():
    im, d = canvas()
    bowl(d, im)
    surface(d, '#5a5e72')
    r = random.Random(81)
    for _ in range(10):
        px(im, r.randint(4, 11), r.randint(7, 9), C(r.choice(['#3a3e4e', '#8a8ea0'])))
    d.line([(9, 1), (12, 8)], fill=C('#a07a4c'), width=2)
    return polish(im)


def ic_kutia():
    im, d = canvas()
    bowl(d, im, '#5a3418', '#8a5428', '#c9a43a')
    surface(d, '#d8b24a')
    r = random.Random(82)
    for _ in range(14):
        px(im, r.randint(3, 12), r.randint(7, 9), C(r.choice(['#3a3e4e', '#f0d070', '#b88a2a'])))
    d.line([(6, 7), (9, 7)], fill=C('#e89a1a'))
    px(im, 10, 6, '#f0b030')
    for (x, y) in ((7, 4), (8, 3), (9, 4), (8, 5)):
        px(im, x, y, '#e0c050')
    return polish(im)


def ic_borshch():
    im, d = canvas()
    bowl(d, im, '#6e3a20', '#b0603a', '#e8dcc0')
    surface(d, '#a8202a')
    for (x, y) in ((4, 8), (9, 7), (11, 8)):
        px(im, x, y, '#e07a2a')
    d.ellipse((6, 7, 9, 9), fill=C('#f6f0e2'))
    for (x, y) in ((5, 7), (10, 9), (12, 7), (3, 8)):
        px(im, x, y, '#3a8a2a')
    d.line([(10, 2), (12, 7)], fill=C('#c0c4c8'), width=1)
    d.ellipse((9, 1, 12, 3), fill=C('#d8dce0'))
    return polish(im)


def ic_kulish():
    im, d = canvas()
    d.ellipse((2, 4, 13, 8), fill=C('#6e3a20'))
    d.polygon([(2, 6), (13, 6), (14, 11), (11, 15), (4, 15), (1, 11)], fill=C('#b0603a'))
    d.line([(1, 10), (14, 10)], fill=C('#6e3a20'))
    d.ellipse((3, 4, 12, 7), fill=C('#e0b84a'))
    for (x, y) in ((5, 5), (9, 5), (7, 6)):
        px(im, x, y, '#f8f0e0')
    px(im, 6, 5, '#c8962a')
    for x in range(4, 12, 2):
        px(im, x, 12, '#8a4a28')
    return polish(im)


def ic_varenyky():
    im = new()
    for (cx, cy) in ((8, 4), (4, 10), (11, 11)):
        lay, d = canvas()
        d.pieslice((cx - 4, cy - 3, cx + 4, cy + 5), 180, 360, fill=C('#f2e6c4'))
        d.line([(cx - 4, cy + 1), (cx + 4, cy + 1)], fill=C('#d8c494'))
        for k in range(-3, 4, 2):
            px(lay, cx + k, cy + 1, '#c8b07a')
        px(lay, cx - 1, cy - 1, '#fffaf0')
        lay = polish(lay)
        im.alpha_composite(lay)
    lay, d = canvas()
    d.ellipse((6, 11, 9, 13), fill=C('#fbf8f0'))
    im.alpha_composite(polish(lay, edge=0.7))
    px(im, 7, 11, '#3a8a2a')
    return im


def ic_makivnyk():
    im, d = canvas()
    d.ellipse((1, 2, 14, 15), fill=C('#a8642a'))
    d.ellipse((2, 3, 13, 14), fill=C('#2e3040'))
    d.ellipse((3, 4, 12, 13), fill=C('#ecd09a'))
    d.ellipse((4, 5, 11, 12), fill=C('#2e3040'))
    d.ellipse((5, 6, 10, 11), fill=C('#ecd09a'))
    d.ellipse((6, 7, 9, 10), fill=C('#2e3040'))
    px(im, 7, 8, '#ecd09a')
    for (x, y) in ((4, 3), (10, 3), (13, 8)):
        px(im, x, y, '#d8984a')
    return polish(im)


def ic_shashlyk():
    im, d = canvas()
    d.line([(1, 15), (15, 1)], fill=C('#8a8a90'))
    px(im, 1, 15, '#5a3a20')
    px(im, 2, 14, '#5a3a20')
    for k, c in enumerate(['#7a3e1e', '#e8e0c8', '#8a4a22', '#e8e0c8', '#6e3418']):
        cx, cy = 4 + k * 2, 11 - k * 2
        if c == '#e8e0c8':
            d.ellipse((cx - 1, cy - 1, cx + 1, cy + 1), fill=C(c))
        else:
            d.rectangle((cx - 2, cy - 2, cx + 1, cy + 1), fill=C(c))
            px(im, cx - 1, cy - 1, '#a85a2a')
    return polish(im)


def bottle(d, im, liquid, top=None, cork='#8a6a3a'):
    d.rectangle((6, 1, 9, 3), fill=C(cork))
    d.rectangle((6, 4, 9, 6), fill=C('#cfe6ee', 200))
    d.ellipse((2, 6, 13, 15), fill=C('#cfe6ee', 200))
    d.ellipse((3, 8, 12, 14), fill=C(liquid))
    if top:
        d.line([(4, 9), (11, 9)], fill=C(top))
    px(im, 4, 8, '#ffffff')
    px(im, 4, 9, '#ffffff')


def ic_kava():
    im, d = canvas()
    bottle(d, im, '#3a2010', '#c89a6a')
    return polish(im)


def ic_medovukha():
    im, d = canvas()
    bottle(d, im, '#d8901a', '#f8d070', '#5e3d22')
    d.rectangle((5, 10, 10, 12), fill=C('#e8dcc0'))
    px(im, 7, 11, '#c9a43a')
    px(im, 8, 11, '#c9a43a')
    return polish(im)


def ic_ryazhanka():
    im, d = canvas()
    bottle(d, im, '#e8c8a0', '#a86a3a')
    return polish(im)


def ic_syr():
    im, d = canvas()
    d.polygon([(0, 12), (15, 12), (13, 15), (2, 15)], fill=C('#c8302a'))
    d.line([(1, 13), (14, 13)], fill=C('#f0e8d8'))
    d.ellipse((2, 5, 13, 13), fill=C('#f6f2e4'))
    r = random.Random(83)
    for _ in range(12):
        px(im, r.randint(4, 11), r.randint(6, 11), C(r.choice(['#e2dcc8', '#ffffff', '#d8d0b8'])))
    return polish(im)


food('boroshno', 'Flour', 'Борошно', 'new Item(new Item.Properties())', ic_boroshno, 'ingr')
food('tertyi_mak', 'Ground Poppy Seeds', 'Тертий мак', 'new Item(new Item.Properties())', ic_tertyi_mak, 'ingr')
food('kutia', 'Kutia', 'Кутя', f'new BowlFoodItem(new Item.Properties().stacksTo(1).food({FP(8, 0.8)}))', ic_kutia,
     recipe=('shapeless', ['minecraft:wheat', NS + ':tertyi_mak', 'minecraft:honey_bottle', 'minecraft:bowl']))
food('borshch', 'Borshch', 'Борщ', f'new BowlFoodItem(new Item.Properties().stacksTo(1).food({FP(10, 1.0, EFF("REGENERATION", 100))}))', ic_borshch)
food('kulish', 'Kulish', 'Куліш', f'new BowlFoodItem(new Item.Properties().stacksTo(1).food({FP(9, 0.9)}))', ic_kulish)
food('varenyky', 'Varenyky', 'Вареники', f'new Item(new Item.Properties().food({FP(8, 0.8)}))', ic_varenyky,
     recipe=('shapeless', [NS + ':boroshno', NS + ':syr', 'minecraft:egg'], 2))
food('makivnyk', 'Poppy Seed Roll', 'Маківник', f'new Item(new Item.Properties().food({FP(7, 0.7)}))', ic_makivnyk,
     recipe=('shapeless', [NS + ':boroshno', NS + ':tertyi_mak', 'minecraft:sugar', 'minecraft:egg']))
food('shashlyk', 'Shashlyk', 'Шашлик', f'new Item(new Item.Properties().food({FP(9, 0.9, ".meat()")}))', ic_shashlyk)
food('syr', 'Farmer Cheese', 'Домашній сир', f'new Item(new Item.Properties().food({FP(4, 0.6)}))', ic_syr)
food('kava', 'Coffee', 'Кава', f'new DrinkItem(new Item.Properties().food({FP(1, 0.1, ".alwaysEat()" + EFF("DIG_SPEED", 2400) + EFF("MOVEMENT_SPEED", 1200))}))', ic_kava)
food('medovukha', 'Mead', 'Медовуха',
     f'new DrinkItem(new Item.Properties().food({FP(2, 0.2, ".alwaysEat()" + EFF("DAMAGE_BOOST", 1200) + EFF("CONFUSION", 160, 0, 0.4))}))', ic_medovukha)
food('ryazhanka', 'Ryazhanka', 'Ряжанка', f'new DrinkItem(new Item.Properties().food({FP(6, 0.8, EFF("REGENERATION", 100))}))', ic_ryazhanka)


def emit_foods():
    for i, en, uk, expr, draw, tab, rcp in FOODS:
        draw().save(os.path.join(A, 'textures', 'item', i + '.png'))
        item_model(i, {'parent': 'item/generated', 'textures': {'layer0': NS + ':item/' + i}})
        LANG['item.' + NS + '.' + i] = (en, uk)
        JAVA_ITEMS.append((jf(i), i, expr, tab))
        if rcp:
            recipe(i, rcp if isinstance(rcp[-1], int) else rcp + (1,))
    # борошно → хліб (піч, коптильня, вогнище)
    for t, n, tm in (('smelting', 'bread_from_boroshno', 200), ('smoking', 'bread_from_boroshno_smoking', 100),
                     ('campfire_cooking', 'bread_from_boroshno_campfire', 600)):
        jdump(os.path.join(D, 'recipes', n + '.json'), {'type': 'minecraft:' + t, 'category': 'food', 'ingredient': {'item': NS + ':boroshno'},
                                                        'result': 'minecraft:bread', 'experience': 0.35, 'cookingtime': tm})


# ================================================================== рушник: три вигляди
def towel_models():
    for t in T:
        name = t.split('/')[-1]
        tx = NS + ':block/' + name
        hang = {'from': [4, 0, 15.5], 'to': [12, 16, 16], 'faces': {'north': {'uv': [4, 0, 12, 16], 'texture': '#t'},
                                                                    'south': {'uv': [12, 0, 4, 16], 'texture': '#t'}}}

        def el(f, to, uv, rotate=None):
            e = {'from': f, 'to': to, 'faces': {k: {'uv': uv, 'texture': '#t'} for k in ('north', 'south', 'east', 'west', 'up', 'down')}}
            if rotate:
                e['rotation'] = rotate
            return e

        # 1: перекинутий через кілок — верхня смуга й два кінці
        drape = [el([1, 13, 15], [15, 15, 16], [4, 0, 12, 2]), el([1, 2, 15.2], [5, 13, 15.8], [4, 3, 12, 16]),
                 el([11, 2, 15.2], [15, 13, 15.8], [4, 3, 12, 16]), el([7, 15, 15], [9, 16, 16], [5, 0, 7, 1])]
        # 2: зав'язаний вузлом
        knot = [el([5, 6, 15.3], [11, 16, 15.9], [4, 0, 12, 10]), el([5.5, 9, 14.6], [10.5, 11.5, 15.4], [4, 6, 12, 8]),
                el([4.5, 0, 15.2], [7.5, 9, 15.8], [4, 7, 8, 16], {'angle': 22.5, 'axis': 'z', 'origin': [7, 9, 15.5]}),
                el([8.5, 0, 15.2], [11.5, 9, 15.8], [8, 7, 12, 16], {'angle': -22.5, 'axis': 'z', 'origin': [9, 9, 15.5]})]
        for suf, els in (('', [hang]), ('_drape', drape), ('_knot', knot)):
            model(name + suf, {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': {'t': tx, 'particle': tx},
                               'elements': els})
        v = OrderedDict()
        for f, y in ROT.items():
            for st, suf in ((0, ''), (1, '_drape'), (2, '_knot')):
                m = {'model': NS + ':block/' + name + suf}
                if y:
                    m['y'] = y
                v[f'facing={f},style={st}'] = m
        bs(name, {'variants': v})
