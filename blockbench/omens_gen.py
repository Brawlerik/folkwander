"""Ресурси для «Чорної кішки» й «Вогняного гостя»: димарі (мазаний і цегляний), погашений ліхтар, свячений мак,
текстура перелесника (2×, 128×64 для моделі 64×32), переклади. Можна перезапускати.

python omens_gen.py [шлях_до_vanilla_assets]
"""
import json
import math
import os
import random
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(ROOT, "..", "src", "main", "resources")
A = os.path.join(RES, "assets", "mythology_olenchik")
D = os.path.join(RES, "data", "mythology_olenchik")
VANILLA = sys.argv[1] if len(sys.argv) > 1 else None


def wjson(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write("\n")


# ------------------------------------------------------------------ димарі

def face_uv(face, f, t):
    x0, y0, z0 = f
    x1, y1, z1 = t
    if face in ("up", "down"):
        return [x0, z0, x1, z1]
    if face in ("north", "south"):
        return [x0, 16 - y1, x1, 16 - y0]
    return [z0, 16 - y1, z1, 16 - y0]


def box(f, t, tex, top=None, bottom=None):
    faces = {}
    for face in ("north", "south", "east", "west", "up", "down"):
        tx = top if face == "up" and top else bottom if face == "down" and bottom else tex
        faces[face] = {"uv": face_uv(face, f, t), "texture": tx}
    return {"from": f, "to": t, "faces": faces}


def chimney(name, body, cap, soot, particle):
    els = [
        # шийка комина, у середині чорна від сажі
        box([2, 0, 2], [14, 7, 14], "#body", top="#soot"),
        # чотири стовпчики, між ними виходить дим
        box([2, 7, 2], [4, 10, 4], "#body"),
        box([12, 7, 2], [14, 10, 4], "#body"),
        box([2, 7, 12], [4, 10, 14], "#body"),
        box([12, 7, 12], [14, 10, 14], "#body"),
        # ковпак (дашок) — ширший за шийку
        box([1, 10, 1], [15, 13, 15], "#cap", bottom="#soot"),
        # гребінець на ковпаку
        box([5, 13, 5], [11, 14, 11], "#cap"),
    ]
    wjson(os.path.join(A, "models", "block", name + ".json"), {
        "parent": "block/block", "render_type": "cutout",
        "textures": {"body": body, "cap": cap, "soot": soot, "particle": particle},
        "elements": els,
    })
    variants = {}
    for i, fc in enumerate(("north", "east", "south", "west")):
        for lit in ("false", "true"):
            v = {"model": "mythology_olenchik:block/" + name}
            if i:
                v["y"] = 90 * i
            variants["facing=%s,lit=%s" % (fc, lit)] = v
    wjson(os.path.join(A, "blockstates", name + ".json"), {"variants": variants})
    wjson(os.path.join(A, "models", "item", name + ".json"), {"parent": "mythology_olenchik:block/" + name})
    loot(name, "mythology_olenchik:" + name)


def loot(name, item):
    wjson(os.path.join(D, "loot_tables", "blocks", name + ".json"), {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": item}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


chimney("dymar", "mythology_olenchik:block/decor/white", "mythology_olenchik:block/decor/clayd", "mythology_olenchik:block/decor/black",
        "mythology_olenchik:block/decor/white")
chimney("dymar_tsegla", "minecraft:block/bricks", "minecraft:block/smooth_stone", "mythology_olenchik:block/decor/black", "minecraft:block/bricks")

for name, key, mat in (("dymar", "pich", "mythology_olenchik:pich"), ("dymar_tsegla", "bricks", "minecraft:bricks")):
    wjson(os.path.join(D, "recipes", name + ".json"), {
        "type": "minecraft:crafting_shaped", "category": "building",
        "pattern": ["B B", "BBB"], "key": {"B": {"item": mat}},
        "result": {"item": "mythology_olenchik:" + name, "count": 2}})

# ------------------------------------------------------------------ погашений ліхтар

TEX_BLOCK = os.path.join(A, "textures", "block")
if VANILLA:
    src = Image.open(os.path.join(VANILLA, "assets", "minecraft", "textures", "block", "lantern.png")).convert("RGBA")
    fr = src.crop((0, 0, 16, 16))
    out = fr.copy()
    px = out.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            # жар (яскраве тепле) → темне закіптюжене скло
            if r > 150 and g > 90 and r >= g >= b and r - b > 50:
                k = (r + g) / 510
                v = int(34 + 26 * k)
                px[x, y] = (v + 6, v, v - 6, 255)
    # недогарок свічки й ґніт посередині (там, де стояв вогник)
    for y in range(3, 8):
        for x in range(1, 5):
            r, g, b, a = px[x, y]
            if a and r < 80:
                pass
    # центр скла 1..4 × 3..7: невеликий світлий недогарок унизу
    for x, y, c in ((2, 6, (128, 120, 104)), (3, 6, (112, 104, 90)), (2, 5, (24, 20, 18))):
        if px[x, y][3]:
            px[x, y] = c + (255,)
    out.save(os.path.join(TEX_BLOCK, "lantern_dark.png"))
for hang in (False, True):
    nm = "lampa_zgasla_hanging" if hang else "lampa_zgasla"
    wjson(os.path.join(A, "models", "block", nm + ".json"), {
        "parent": "minecraft:block/template_hanging_lantern" if hang else "minecraft:block/template_lantern",
        "render_type": "cutout", "textures": {"lantern": "mythology_olenchik:block/lantern_dark"}})
wjson(os.path.join(A, "blockstates", "lampa_zgasla.json"), {"variants": {
    "hanging=false": {"model": "mythology_olenchik:block/lampa_zgasla"},
    "hanging=true": {"model": "mythology_olenchik:block/lampa_zgasla_hanging"}}})
loot("lampa_zgasla", "minecraft:lantern")

# ------------------------------------------------------------------ свячений мак

TEX_ITEM = os.path.join(A, "textures", "item")
mak = Image.open(os.path.join(TEX_ITEM, "poppy_seeds.png")).convert("RGBA")
mp = mak.load()
# мак у вузлику з білої тканини, перев'язаний червоною ниткою, і золоті іскри освячення
bless = mak.copy()
bp = bless.load()
GOLD, PALE = (255, 214, 92, 255), (255, 244, 190, 255)
for x, y, c in ((12, 2, GOLD), (13, 1, PALE), (11, 1, GOLD), (13, 3, GOLD), (14, 2, GOLD), (2, 11, GOLD), (1, 12, PALE), (3, 12, GOLD), (2, 13, GOLD),
                (13, 12, PALE), (3, 3, PALE)):
    bp[x, y] = c
bless.save(os.path.join(TEX_ITEM, "svyachenyi_mak.png"))
wjson(os.path.join(A, "models", "item", "svyachenyi_mak.json"), {"parent": "item/generated", "textures": {"layer0": "mythology_olenchik:item/svyachenyi_mak"}})

# ------------------------------------------------------------------ перелесник (2×)

S = 2
TW, TH = 64, 32
img = Image.new("RGBA", (TW * S, TH * S), (0, 0, 0, 0))
P = img.load()
rnd = random.Random(7)


def fire(t, alpha=255):
    """t: 0 — біло-жовте серце, 1 — темно-червоний край."""
    stops = [(0.0, (255, 252, 226)), (0.2, (255, 236, 120)), (0.45, (255, 178, 46)), (0.7, (240, 98, 20)), (0.88, (190, 44, 12)), (1.0, (120, 20, 8))]
    t = max(0.0, min(1.0, t))
    for (a, ca), (b, cb) in zip(stops, stops[1:]):
        if t <= b:
            k = (t - a) / (b - a)
            return tuple(int(ca[i] + (cb[i] - ca[i]) * k) for i in range(3)) + (alpha,)
    return stops[-1][1] + (alpha,)


def paint_box(u, v, w, h, d, base, spread, alpha, edge=0.18):
    """Розкладка куба Minecraft: кожну грань малюємо окремо — серце світліше, край темніший, жилки жару."""
    faces = [(u + d, v, w, d), (u + d + w, v, w, d), (u, v + d, d, h), (u + d, v + d, w, h), (u + d + w, v + d, d, h), (u + d + w + d, v + d, w, h)]
    for fx, fy, fw, fh in faces:
        for py in range(fy * S, (fy + fh) * S):
            for px_ in range(fx * S, (fx + fw) * S):
                cx = ((px_ + 0.5) / S - fx) / fw - 0.5
                cy = ((py + 0.5) / S - fy) / fh - 0.5
                r = math.sqrt(cx * cx + cy * cy) * 2
                n = rnd.random()
                t = base + spread * r + edge * (n - 0.5)
                # жилки: темніші смужки, що біжать по діагоналі
                if math.sin((px_ * 1.3 + py * 0.9) * 0.9) > 0.86:
                    t += 0.16
                a = alpha if isinstance(alpha, int) else int(alpha[0] + (alpha[1] - alpha[0]) * min(1, r))
                P[px_, py] = fire(t, a)


paint_box(0, 0, 6, 6, 6, 0.0, 0.42, 255, 0.12)              # ядро
paint_box(0, 12, 8, 8, 8, 0.22, 0.4, (135, 40), 0.25)         # жар довкола (напівпрозорий)
paint_box(24, 0, 5, 5, 5, 0.22, 0.4, 235)                    # хвіст
paint_box(44, 0, 4, 4, 4, 0.42, 0.38, 225)
paint_box(32, 12, 3, 3, 3, 0.6, 0.3, 210)
paint_box(44, 12, 2, 2, 2, 0.78, 0.2, 190)
# язик полум'я: площина 4×6, обидва боки (u 32..40, v 20..26)
for side in (0, 4):
    ox, oy = (32 + side) * S, 20 * S
    W, H = 4 * S, 6 * S
    for y in range(H):
        k = y / (H - 1)                       # 0 — верх (кінчик), 1 — низ (основа)
        half = (0.15 + 0.85 * k ** 0.8) * W / 2
        wob = math.sin(y * 1.1 + side) * 0.6
        for x in range(W):
            dx = abs(x + 0.5 - W / 2 - wob)
            if dx <= half:
                t = 0.95 - 0.75 * k + 0.5 * dx / max(half, 0.5) * 0.4
                P[ox + x, oy + y] = fire(t, int(150 + 100 * k))
img.save(os.path.join(A, "textures", "entities", "perelesnyk.png"))
prev = img.resize((TW * S * 4, TH * S * 4), Image.NEAREST)
bg = Image.new("RGBA", prev.size, (24, 20, 30, 255))
bg.alpha_composite(prev)
bg.save(os.path.join(ROOT, "perelesnyk_tex_preview.png"))

# ------------------------------------------------------------------ переклади

LANG = {
    "uk_ua": {
        "block.mythology_olenchik.dymar": "Димар (мазаний)",
        "block.mythology_olenchik.dymar_tsegla": "Цегляний димар",
        "block.mythology_olenchik.lampa_zgasla": "Погашений ліхтар",
        "item.mythology_olenchik.svyachenyi_mak": "Свячений мак",
        "entity.mythology_olenchik.perelesnyk": "Перелесник",
    },
    "en_us": {
        "block.mythology_olenchik.dymar": "Plastered Chimney",
        "block.mythology_olenchik.dymar_tsegla": "Brick Chimney",
        "block.mythology_olenchik.lampa_zgasla": "Unlit Lantern",
        "item.mythology_olenchik.svyachenyi_mak": "Blessed Poppy Seeds",
        "entity.mythology_olenchik.perelesnyk": "Perelesnyk",
    },
}
for lang, kv in LANG.items():
    p = os.path.join(A, "lang", lang + ".json")
    with open(p, encoding="utf-8") as f:
        cur = json.load(f)
    cur.update(kv)
    wjson(p, cur)
print("ok")
