"""Ресурси для мишей: нірка в полі (горбик землі з аркою-входом, як нора в хаті) і мишоловка. Можна перезапускати.
Пише textures/block/mouse_burrow.png, моделі, blockstates, предметну модель, loot table, рецепт, назви."""
import json
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
D = os.path.join(ROOT, 'src', 'main', 'resources', 'data', 'mythology_olenchik')


def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


# ------------------------------------------------------------------ текстура нірки: ряди 0..4 — розсипана земля (на землю перед входом),
# ряди 11..15 — арка (той самий малюнок, що в хатній норі, але обідок — земляний), ряди 5..10 — земля горбика
rnd = random.Random(5)
im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
SOIL = [(122, 88, 58), (106, 76, 50), (138, 102, 68), (94, 66, 44)]
for y in range(5, 11):
    for x in range(16):
        c = rnd.choice(SOIL)
        if rnd.random() < 0.08:
            c = (150, 140, 128)  # камінчик
        if rnd.random() < 0.06:
            c = (88, 110, 52)  # травинка
        im.putpixel((x, y), c + (255,))
# розсипана земля: грудочки
for (x, y) in [(3, 1), (4, 2), (6, 0), (7, 3), (9, 1), (10, 3), (12, 2), (5, 4), (8, 4), (11, 4), (6, 2), (9, 3)]:
    im.putpixel((x, y), rnd.choice(SOIL) + (255,))
# арка 8×5 (u 4..11, v 11..15)
RIM, D1, D2, D3 = (86, 60, 38), (42, 28, 18), (26, 17, 10), (8, 5, 4)
arch = ['..RRRR..',
        '.R1221R.',
        'R123321R',
        'R123321R',
        'R123321R']
for j, row in enumerate(arch):
    for i, ch in enumerate(row):
        c = {'R': RIM, '1': D1, '2': D2, '3': D3}.get(ch)
        if c:
            im.putpixel((4 + i, 11 + j), c + (255,))
im.save(os.path.join(A, 'textures', 'block', 'mouse_burrow.png'))

# ------------------------------------------------------------------ модель нірки (вхід — на північ)
burrow = {
    "parent": "minecraft:block/block",
    "render_type": "minecraft:cutout",
    "ambientocclusion": False,
    "textures": {"soil": "minecraft:block/rooted_dirt", "top": "minecraft:block/coarse_dirt", "hole": "mythology_olenchik:block/mouse_burrow",
                 "particle": "minecraft:block/rooted_dirt"},
    "elements": [
        {"from": [3, 0, 5], "to": [13, 3, 15], "faces": {
            "north": {"uv": [3, 13, 13, 16], "texture": "#soil"}, "south": {"uv": [3, 13, 13, 16], "texture": "#soil"},
            "east": {"uv": [1, 13, 11, 16], "texture": "#soil"}, "west": {"uv": [5, 13, 15, 16], "texture": "#soil"},
            "up": {"uv": [3, 5, 13, 15], "texture": "#top"}}},
        {"from": [4.5, 3, 6], "to": [11.5, 5, 13.5], "faces": {
            "north": {"uv": [4, 11, 11, 13], "texture": "#soil"}, "south": {"uv": [4, 11, 11, 13], "texture": "#soil"},
            "east": {"uv": [2, 11, 10, 13], "texture": "#soil"}, "west": {"uv": [6, 11, 14, 13], "texture": "#soil"},
            "up": {"uv": [4, 6, 11, 13], "texture": "#top"}}},
        # темна арка-вхід на передній стінці горбика
        {"from": [4, 0, 4.95], "to": [12, 5, 4.95], "shade": False, "faces": {"north": {"uv": [4, 11, 12, 16], "texture": "#hole"}}},
        # розсипана перед входом земля
        {"from": [2, 0.05, 0], "to": [14, 0.05, 5], "faces": {"up": {"uv": [2, 0, 14, 5], "texture": "#hole"}}},
    ]
}
w(os.path.join(A, 'models', 'block', 'mouse_burrow.json'), burrow)
ROT = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
w(os.path.join(A, 'blockstates', 'mouse_burrow.json'), {"variants": {
    'facing=%s,mice=%d' % (f, m): dict({"model": "mythology_olenchik:block/mouse_burrow"}, **({"y": r} if r else {})) for f, r in ROT.items() for m in range(4)}})


# ------------------------------------------------------------------ мишоловка (передом — на північ; приманка спереду)
def el(a, b, tex, faces=('north', 'south', 'east', 'west', 'up', 'down')):
    out = {}
    for f in faces:
        if f in ('north', 'south'):
            uv = [a[0], 16 - b[1], b[0], 16 - a[1]]
        elif f in ('east', 'west'):
            uv = [a[2], 16 - b[1], b[2], 16 - a[1]]
        else:
            uv = [a[0], a[2], b[0], b[2]]
        out[f] = {"uv": uv, "texture": tex}
    return {"from": a, "to": b, "faces": out}


base = [el([5, 0, 2], [11, 1, 14], '#wood'), el([5, 1, 7.5], [11, 1.6, 8.5], '#iron'),
        el([5.6, 1, 8.2], [6.4, 1.8, 8.8], '#iron'), el([9.6, 1, 8.2], [10.4, 1.8, 8.8], '#iron'),  # пружини
        el([7, 1, 3], [9, 1.3, 5.5], '#iron')]  # язичок для приманки
armed = base + [el([5.5, 1, 8.5], [6, 1.4, 13.5], '#iron'), el([10, 1, 8.5], [10.5, 1.4, 13.5], '#iron'), el([5.5, 1, 13], [10.5, 1.4, 13.5], '#iron'),
                el([8, 1.3, 5.5], [8.4, 1.6, 12.8], '#iron'),  # сторожок
                el([7.2, 1.3, 3.2], [8.8, 2.4, 4.8], '#cheese')]
sprung = base + [el([5.5, 1, 2.5], [6, 1.4, 7.5], '#iron'), el([10, 1, 2.5], [10.5, 1.4, 7.5], '#iron'), el([5.5, 1, 2.5], [10.5, 1.4, 3], '#iron'),
                 el([8, 1.0, 8.5], [8.4, 1.3, 13], '#iron')]
for name, els in (('mousetrap', armed), ('mousetrap_sprung', sprung)):
    w(os.path.join(A, 'models', 'block', name + '.json'), {
        "parent": "minecraft:block/block", "render_type": "minecraft:cutout",
        "textures": {"wood": "mythology_olenchik:block/decor/wood", "iron": "mythology_olenchik:block/decor/iron", "cheese": "mythology_olenchik:block/decor/syr",
                     "particle": "mythology_olenchik:block/decor/wood"},
        "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, 3, 0], "scale": [0.9, 0.9, 0.9]},
                    "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
                    "fixed": {"rotation": [90, 0, 0], "translation": [0, 0, -2], "scale": [0.8, 0.8, 0.8]},
                    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.5, 0.5, 0.5]},
                    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.6, 0.6, 0.6]}},
        "elements": els})
w(os.path.join(A, 'blockstates', 'mousetrap.json'), {"variants": {
    'armed=%s,facing=%s' % ('true' if a else 'false', f): dict({"model": "mythology_olenchik:block/" + ('mousetrap' if a else 'mousetrap_sprung')}, **({"y": r} if r else {}))
    for f, r in ROT.items() for a in (True, False)}})
w(os.path.join(A, 'models', 'item', 'mousetrap.json'), {"parent": "mythology_olenchik:block/mousetrap"})
w(os.path.join(D, 'loot_tables', 'blocks', 'mousetrap.json'), {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "mythology_olenchik:mousetrap"}],
                                                                                              "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
w(os.path.join(D, 'recipes', 'mousetrap.json'), {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["N", "S"],
                                                  "key": {"N": {"item": "minecraft:iron_nugget"}, "S": {"tag": "minecraft:wooden_slabs"}},
                                                  "result": {"item": "mythology_olenchik:mousetrap", "count": 2}})

# ------------------------------------------------------------------ назви
for lang, names in (('uk_ua', {'block.mythology_olenchik.mouse_burrow': 'Мишача нірка', 'block.mythology_olenchik.mousetrap': 'Мишоловка'}),
                    ('en_us', {'block.mythology_olenchik.mouse_burrow': 'Mouse Burrow', 'block.mythology_olenchik.mousetrap': 'Mousetrap'})):
    p = os.path.join(A, 'lang', lang + '.json')
    with open(p, encoding='utf-8') as f:
        d = json.load(f)
    d.update(names)
    with open(p, 'w', encoding='utf-8') as f:
        json.dump(d, f, ensure_ascii=False, indent=2)
        f.write('\n')
print('mice assets ok')
