# Ресурси цвинтарних блоків: домовина (віко знімається), мокрі сліди, похилений хрест, розбита плита,
# родинний медальйон, яйце упиря + переклади. Блоки 16×16.
#   python grave_assets_gen.py
import json
import os

from PIL import Image

from undeadkit import ASSETS, h, mix, mul

MOD = 'mythology_olenchik'
BS, BM, IM, TB, TI = (os.path.join(ASSETS, p) for p in ('blockstates', 'models/block', 'models/item', 'textures/block/grave', 'textures/item'))
for d in (BS, BM, IM, TB, TI):
    os.makedirs(d, exist_ok=True)


def wj(path, obj):
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def tex(name, fn, size=16, folder=TB):
    im = Image.new('RGBA', (size, size))
    for y in range(size):
        for x in range(size):
            c = fn(x, y)
            im.putpixel((x, y), tuple(int(max(0, min(255, v))) for v in c) + ((255,) if len(c) == 3 else ()))
    im.save(os.path.join(folder, name + '.png'))


# ---------- текстури ----------
OAK = (92, 64, 42)


def coffin_wood(x, y):
    g = (h(x // 1, y // 5) - .5) * 18 + (8 if (x * 3 + y // 4) % 7 == 0 else 0)
    c = mul(OAK, 1 + g / 100)
    if x in (0, 15) or y in (0, 15):
        c = mul(c, .78)
    if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        c = (40, 36, 34)  # цвяхи
    return c


def coffin_lid(x, y):
    c = coffin_wood(x, y)
    if x in (7, 8):
        c = mul(c, 1.12)  # гребінь
    return c


def lining(x, y):
    base = (170, 160, 136)
    fold = 12 * ((x + y // 3) % 4 == 0) - 8 * (h(x, y, 5) > .8)
    c = tuple(v + fold for v in base)
    if (x + y) % 9 == 0 and h(x, y, 9) > .5:
        c = mix(c, (104, 92, 70), .4)  # плями
    return c


def tracks(x, y):
    # дві пари босих слідів, носки до y=0
    feet = [(4, 3), (11, 9)]
    for fx, fy in feet:
        dx, dy = x - fx, y - fy
        if (dx * dx) / 3.2 + (dy * dy) / 7.5 <= 1 and dy > -2:
            return mix((58, 44, 30), (38, 30, 22), h(x, y)) + (235,)
        for tx, ty in ((-1, -4), (0, -4), (1, -4), (2, -3)):
            if dx == tx and dy == ty:
                return (44, 34, 24, 230)
    if h(x, y, 31) > .93:
        return (70, 56, 40, 160)  # бризки
    return (0, 0, 0, 0)


def tomb(x, y):
    c = mul((128, 126, 120), .9 + h(x, y, 3) * .2)
    if h(x // 2, y // 2, 17) > .86:
        c = mix(c, (86, 104, 64), .55)  # мох
    if (x + 2 * y) % 13 == 0 and h(x, y, 41) > .4:
        c = mul(c, .65)  # тріщинки
    return c


def tomb_face(x, y):
    c = tomb(x, y)
    if 4 <= y <= 5 and 3 <= x <= 12 and x % 2 == 0:
        c = mul(c, .62)  # вибиті літери
    if 7 <= y <= 8 and 4 <= x <= 11 and x % 3 != 1:
        c = mul(c, .66)
    if y in (10,) and 6 <= x <= 9:
        c = mul(c, .7)
    return c


tex('coffin_wood', coffin_wood)
tex('coffin_lid', coffin_lid)
tex('coffin_lining', lining)
tex('mud_tracks', tracks)
tex('tomb_stone', tomb)
tex('tomb_face', tomb_face)


def medallion(x, y):
    cx, cy = 7.5, 8.5
    r = ((x - cx) ** 2 + (y - cy) ** 2) ** .5
    if y <= 2 and abs(x - 7.5) <= 1.6 and not (y == 1 and 7 <= x <= 8):
        return (150, 150, 140)  # вушко
    if 2 < y < 4 and 6 <= x <= 9:
        return (120, 98, 52)
    if r <= 6.2:
        if r > 5.2:
            return mix((176, 140, 64), (110, 84, 38), (x + y) / 30)
        # потемніле срібло з хрестиком і вишитим колом
        c = mix((150, 144, 126), (84, 80, 70), (x + y - 6) / 18)
        if (x in (7, 8) and 5 <= y <= 12) or (y in (8, 9) and 4 <= x <= 11):
            c = mul(c, .62)
        if abs(r - 3.8) < .5:
            c = mix(c, (134, 48, 40), .5)
        return c
    return (0, 0, 0, 0)


tex('rodynnyi_medalion', medallion, folder=TI)

# ---------- моделі ----------
G = MOD + ':block/grave/'


def el(fr, to, tex_all, faces=None, rot=None, uv=None):
    f = {}
    for side in faces or ('north', 'south', 'east', 'west', 'up', 'down'):
        t = tex_all if isinstance(tex_all, str) else tex_all.get(side, tex_all['*'])
        e = {'texture': t}
        if uv:
            e['uv'] = uv.get(side, [0, 0, 16, 16]) if isinstance(uv, dict) else uv
        f[side] = e
    d = {'from': fr, 'to': to, 'faces': f}
    if rot:
        d['rotation'] = rot
    return d


def coffin_part(head, opened):
    """Північна частина — узголів'я (торець z=0); ніжна — торець z=16. Узголів'я трохи ширше (форма труни)."""
    w0, w1 = (1.5, 14.5) if head else (2.5, 13.5)
    els = []
    end = (0, 1) if head else (15, 16)
    # дно
    els.append(el([w0, 0, 0], [w1, 1, 16], '#wood'))
    # бічні стінки
    els.append(el([w0, 1, 0], [w0 + 1, 9, 16], '#wood'))
    els.append(el([w1 - 1, 1, 0], [w1, 9, 16], '#wood'))
    # торець
    els.append(el([w0 + 1, 1, end[0]], [w1 - 1, 9, end[1]], '#wood'))
    # оббивка всередині
    els.append(el([w0 + 1, 1, 0 if not head else 1], [w1 - 1, 2, 15 if not head else 16], '#lining', faces=('up',)))
    if head:
        els.append(el([w0 + 2, 2, 1.5], [w1 - 2, 4, 5], '#lining'))  # подушечка
    if not opened:
        els.append(el([w0 - .5, 9, 0], [w1 + .5, 11, 16], '#lid'))
        els.append(el([7, 11, 0], [9, 12, 16], '#lid'))
        if head:
            els.append(el([7.5, 12, 3], [8.5, 12.5, 11], '#lid'))
            els.append(el([5.5, 12, 5], [10.5, 12.5, 6], '#lid'))
    else:
        # віко зсунуте й приставлене збоку (на схід), похило
        els.append(el([w1 + .2, 0, 0.5], [w1 + 2, 12, 15.5], '#lid', rot={'angle': -22.5, 'axis': 'z', 'origin': [w1, 0, 8]}))
    return {'parent': 'block/block', 'textures': {'particle': G + 'coffin_wood', 'wood': G + 'coffin_wood', 'lid': G + 'coffin_lid', 'lining': G + 'coffin_lining'}, 'elements': els}


ROT = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
variants = {}
for part in ('head', 'foot'):
    for op in (False, True):
        name = 'truna_%s%s' % (part, '_open' if op else '')
        wj(os.path.join(BM, name + '.json'), coffin_part(part == 'head', op))
        for f, r in ROT.items():
            v = {'model': MOD + ':block/' + name}
            if r:
                v['y'] = r
            variants['facing=%s,open=%s,part=%s' % (f, str(op).lower(), part)] = v
wj(os.path.join(BS, 'truna.json'), {'variants': variants})

# сліди
wj(os.path.join(BM, 'mokri_slidy.json'), {'parent': 'block/block', 'textures': {'particle': G + 'mud_tracks', 't': G + 'mud_tracks'},
                                          'elements': [el([0, .05, 0], [16, .25, 16], '#t', faces=('up',))]})
wj(os.path.join(BS, 'mokri_slidy.json'), {'variants': {'facing=%s' % f: ({'model': MOD + ':block/mokri_slidy', 'y': r} if r else {'model': MOD + ':block/mokri_slidy'}) for f, r in ROT.items()}})

# похилений хрест: стовп і перекладина, нахил 22.5° уперед (на північ), стріха-«дашок» над перехрестям
tilt = {'angle': -22.5, 'axis': 'x', 'origin': [8, 0, 8]}
cross = [el([7, 0, 7], [9, 15, 9], '#w', rot=tilt), el([4, 10, 7.2], [12, 11.6, 8.8], '#w', rot=tilt),
         el([6.5, 15, 6.5], [9.5, 15.6, 9.5], '#w', rot=tilt), el([6, 0, 6], [10, 1, 10], '#d')]
wj(os.path.join(BM, 'khrest_pokhylenyi.json'), {'parent': 'block/block', 'textures': {'particle': MOD + ':block/decor/dwood', 'w': MOD + ':block/decor/dwood', 'd': 'minecraft:block/coarse_dirt'}, 'elements': cross})
wj(os.path.join(BS, 'khrest_pokhylenyi.json'), {'variants': {'facing=%s' % f: ({'model': MOD + ':block/khrest_pokhylenyi', 'y': r} if r else {'model': MOD + ':block/khrest_pokhylenyi'}) for f, r in ROT.items()}})

# розбита плита: стоїть нижня половина з рваним краєм, верх лежить поруч
T = {'*': '#s', 'north': '#f'}
tomb_els = [el([2, 0, 6], [14, 5, 9], T), el([2, 5, 6], [6, 8, 9], T), el([6, 5, 6], [9, 6.5, 9], T), el([9, 5, 6], [12, 9, 9], T),
            el([12, 5, 6], [14, 7, 9], T),
            el([3, 0, 10], [12, 2.5, 15], {'*': '#s', 'up': '#f'}, rot={'angle': 22.5, 'axis': 'y', 'origin': [8, 0, 12]}),
            el([1, 0, 2], [4, 1.5, 4.5], '#s', rot={'angle': -22.5, 'axis': 'y', 'origin': [2, 0, 3]})]
wj(os.path.join(BM, 'nadhrobok_rozbytyi.json'), {'parent': 'block/block', 'textures': {'particle': G + 'tomb_stone', 's': G + 'tomb_stone', 'f': G + 'tomb_face'}, 'elements': tomb_els})
wj(os.path.join(BS, 'nadhrobok_rozbytyi.json'), {'variants': {'facing=%s' % f: ({'model': MOD + ':block/nadhrobok_rozbytyi', 'y': r} if r else {'model': MOD + ':block/nadhrobok_rozbytyi'}) for f, r in ROT.items()}})

# предмети
wj(os.path.join(IM, 'truna.json'), {'parent': MOD + ':block/truna_head', 'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, 0, 0], 'scale': [.55, .55, .55]}}})
for b in ('khrest_pokhylenyi', 'nadhrobok_rozbytyi'):
    wj(os.path.join(IM, b + '.json'), {'parent': MOD + ':block/' + b})
wj(os.path.join(IM, 'mokri_slidy.json'), {'parent': 'item/generated', 'textures': {'layer0': G + 'mud_tracks'}})
wj(os.path.join(IM, 'rodynnyi_medalion.json'), {'parent': 'item/generated', 'textures': {'layer0': MOD + ':item/rodynnyi_medalion'}})
wj(os.path.join(IM, 'upyr_spawn_egg.json'), {'parent': 'item/template_spawn_egg'})

# переклади
LANG = {
    'uk_ua': {
        'block.mythology_olenchik.truna': 'Домовина',
        'block.mythology_olenchik.mokri_slidy': 'Мокрі сліди',
        'block.mythology_olenchik.khrest_pokhylenyi': 'Похилений хрест',
        'block.mythology_olenchik.nadhrobok_rozbytyi': 'Розбитий надгробок',
        'item.mythology_olenchik.rodynnyi_medalion': 'Родинний медальйон',
        'item.mythology_olenchik.upyr_spawn_egg': 'Яйце виклику упиря',
        'entity.mythology_olenchik.upyr': 'Упир',
        'subtitles.mythology_olenchik.upyr.knock': 'Хтось стукає у шибку',
        'subtitles.mythology_olenchik.upyr.groan': 'Упир стогне',
        'subtitles.mythology_olenchik.upyr.whisper': 'Шепіт за вікном',
        'subtitles.mythology_olenchik.viy.voice': 'Вій: «Підніміть мені повіки!»',
        'subtitles.mythology_olenchik.viy.step': 'Важка хода',
        'subtitles.mythology_olenchik.viy.lids': 'Скрегочуть повіки',
        'subtitles.mythology_olenchik.viy.rumble': 'Гуде земля',
        'subtitles.mythology_olenchik.viy.call': 'Хтось кличе з темряви',
    },
    'en_us': {
        'block.mythology_olenchik.truna': 'Coffin',
        'block.mythology_olenchik.mokri_slidy': 'Wet Footprints',
        'block.mythology_olenchik.khrest_pokhylenyi': 'Leaning Cross',
        'block.mythology_olenchik.nadhrobok_rozbytyi': 'Broken Tombstone',
        'item.mythology_olenchik.rodynnyi_medalion': 'Family Medallion',
        'item.mythology_olenchik.upyr_spawn_egg': 'Upyr Spawn Egg',
        'entity.mythology_olenchik.upyr': 'Upyr',
        'subtitles.mythology_olenchik.upyr.knock': 'Knocking on the window',
        'subtitles.mythology_olenchik.upyr.groan': 'Upyr groans',
        'subtitles.mythology_olenchik.upyr.whisper': 'Whisper outside the window',
        'subtitles.mythology_olenchik.viy.voice': 'Viy: "Lift my eyelids!"',
        'subtitles.mythology_olenchik.viy.step': 'Heavy footsteps',
        'subtitles.mythology_olenchik.viy.lids': 'Eyelids grind',
        'subtitles.mythology_olenchik.viy.rumble': 'The ground rumbles',
        'subtitles.mythology_olenchik.viy.call': 'Someone calls from the dark',
    },
}
for code, add in LANG.items():
    p = os.path.join(ASSETS, 'lang', code + '.json')
    d = json.load(open(p, encoding='utf-8'))
    d.update(add)
    wj(p, d)
print('ok')
