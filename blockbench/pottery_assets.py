"""Bake reusable, bevelled-square pottery meshes and pack resources for Forge 1.20.1."""
import argparse
import json
import re
from pathlib import Path
from random import Random
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources"
MOD = "mythology_olenchik"
ASSETS, DATA = RES / "assets" / MOD, RES / "data" / MOD
FORMS = ["plate", "makitra", "cup", "mug", "pot", "jug", "flask", "jar", "vase", "candleholder"]
UK = ["Тарілка", "Макітра", "Чаша", "Кухоль", "Горщик", "Глечик", "Сулія", "Корчага", "Ваза", "Свічник"]
EN = ["Plate", "Makitra", "Bowl", "Mug", "Pot", "Jug", "Flask", "Storage Jar", "Vase", "Candleholder"]
def corners(bevel):
    return [(-bevel, -1), (bevel, -1), (1, -bevel), (1, bevel),
            (bevel, 1), (-bevel, 1), (-1, bevel), (-1, -bevel)]

FORM_SOURCE = ROOT / "src/main/java/net/mcreator/mythologyolenchik/pottery/PotteryForm.java"
BEVEL = float(re.search(r"CORNER_BEVEL = ([0-9.]+)F", FORM_SOURCE.read_text(encoding="utf-8")).group(1))
CORNERS = corners(BEVEL)


def write(root, path, value):
    p = root / (path + ".json")
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def mesh(rings, perimeter=CORNERS):
    vertices = [[round(x * radius, 5), round(y, 5), round(z * radius, 5), t]
                for y, radius, t in rings for x, z in perimeter]
    faces = []
    for ring in range(len(rings) - 1):
        for c in range(8):
            a = ring * 8 + c
            b = ring * 8 + (c + 1) % 8
            faces.append([a, a + 8, b + 8, b])
    # Two quads close each eight-sided end without a zero-width ring.
    last = (len(rings) - 1) * 8
    for a, b, c, d in [(0, 1, 2, 3), (0, 3, 4, 7), (4, 5, 6, 7)]:
        faces.extend([[a, b, c, d], [last + d, last + c, last + b, last + a]])
    return {"vertices": vertices, "faces": faces}


def vessel(profile, depth, seat=None):
    height, *radii = profile
    outer = []
    for i in range(11):
        t = i / 10
        q = min(4, i // 2)
        radius = radii[q] + (radii[q + 1] - radii[q]) * (t * 5 - q)
        outer.append([height * t, radius, t])
    wall = min(.58, radii[-1] * .23)
    interior = []
    for i in range(9):
        t = (10 - i) / 10
        fraction = i / 8
        mouth = radii[-1] - wall
        radius = min(outer[10 - i][1] - wall, mouth * (1 - (.9 - .5 * depth) * fraction))
        if seat is None:
            interior.append([height * t, radius, t])
        else:
            interior.append([height + (seat - height) * fraction, mouth - .08 * fraction, t])
    return mesh(outer + interior)


def cuboid(lo, hi):
    x, y, z = lo
    u, v, w = hi
    return {
        "vertices": [[a, b, c, t] for b, t in [(y, 0), (v, 1)]
                     for a, c in [(x, z), (u, z), (u, w), (x, w)]],
        "faces": [[0, 4, 5, 1], [1, 5, 6, 2], [2, 6, 7, 3], [3, 7, 4, 0],
                  [0, 1, 2, 3], [7, 6, 5, 4]],
    }


def texture(path, base, variation, fired=False, wood=False):
    dest = ASSETS / "textures" / "pottery" / (path + ".png")
    dest.parent.mkdir(parents=True, exist_ok=True)
    image = Image.new("RGB", (32, 32))
    rng = Random(280 + variation)
    for y in range(32):
        for x in range(32):
            stripe = -9 if y in (3, 28, 29) else 6 if y in (4, 27) else 0
            grain = rng.choice([-7, -4, -2, 0, 0, 2, 4, 7])
            if fired and 8 <= y < 13 and variation % 4 in (0, 1, 3):
                stripe += 16 if (x + (y - 8) * 2) % 8 < 3 else -21
            if wood:
                stripe = -16 if x in (0, 1, 16, 17, 30, 31) else (x // 4 % 2) * 6
                grain += 5 if (y // 7 + x // 2) % 3 == 0 else 0
            image.putpixel((x, y), tuple(max(0, min(255, c + grain + stripe)) for c in base))
    image.save(dest)


def book_art():
    folder = ASSETS / "textures/pottery"
    cover = Image.open(folder / "book_leather.png").copy()
    d = ImageDraw.Draw(cover)
    d.rectangle((2, 2, 29, 29), outline="#6d412e")
    d.rectangle((4, 4, 27, 27), outline="#a8754c")
    d.rectangle((6, 6, 25, 25), outline="#73402d")
    for x in (2, 28):
        for y in (2, 28):
            d.rectangle((x, y, x + 1, y + 1), fill="#c39253")
    # Clay body, broad shoulder and narrow spout in one stamped icon.
    jug = [
        "    ###    ", "   #####   ", "    ###    ", "    ###    ",
        "   #####   ", "  #######  ", " ######### ", "###########",
        "###########", " ######### ", "  #######  ", "   #####   ",
    ]
    for y, row in enumerate(jug, 9):
        for x, mark in enumerate(row, 10):
            if mark == "#":
                d.point((x, y), fill="#c58e58" if x < 17 else "#ae6b42")
    d.line((10, 23, 20, 23), fill="#996441")
    cover.save(folder / "book_cover.png")

    pages = Image.open(folder / "book_paper.png").copy()
    d = ImageDraw.Draw(pages)
    d.rectangle((2, 2, 29, 29), outline="#ba9762")
    ink = "#a2754d"
    d.line((15, 3, 15, 28), fill="#c7a66f")
    d.polygon([(6, 8), (12, 8), (13, 10), (12, 14), (6, 14), (5, 10)], outline=ink)
    d.line((5, 9, 13, 9), fill=ink)
    d.polygon([(21, 6), (23, 6), (23, 9), (26, 12), (26, 16), (19, 16), (19, 12), (21, 9)], outline=ink)
    for x, y, n in [(5, 19, 7), (5, 22, 6), (5, 25, 5), (18, 20, 8), (18, 23, 6), (18, 26, 8)]:
        d.line((x, y, x + n, y), fill="#c8a573")
    pages.save(folder / "book_sketches.png")

    item = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(item)
    d.polygon([(3, 4), (11, 1), (14, 4), (13, 12), (5, 15), (2, 12)], fill="#422920")
    d.polygon([(4, 5), (11, 2), (13, 4), (12, 10), (5, 13), (3, 11)], fill="#875037")
    d.line([(5, 13), (12, 10), (12, 12), (5, 14)], fill="#ebcc90")
    d.line([(4, 5), (4, 11), (5, 13)], fill="#a87049")
    d.point((8, 5), fill="#d39b58")
    d.line((8, 6, 8, 7), fill="#d39b58")
    d.rectangle((7, 8, 9, 9), fill="#d39b58")
    d.point((12, 8), fill="#dab56e")
    dest = ASSETS / "textures/item/pottery_book.png"
    dest.parent.mkdir(parents=True, exist_ok=True)
    item.save(dest)


def profiles():
    source = (ROOT / "src/main/java/net/mcreator/mythologyolenchik/pottery/PotteryForm.java").read_text()
    read = lambda line: [float(x.strip().rstrip("F")) for x in line.split(",")]
    blank = read(re.search(r"BLANK = \{(.*?)\}", source).group(1))
    return blank, {id: read(re.search(r"^    " + id.upper() + r"\((.*?)\)", source, re.M).group(1))
                   for id in FORMS}


def wheel_layout():
    source = (ROOT / "src/main/java/net/mcreator/mythologyolenchik/pottery/PotteryLayout.java").read_text()
    return {name: float(value) for name, value in re.findall(r"float ([A-Z_]+) = ([0-9.]+)F;", source)}


def verify(reference, target, blank):
    """One shared set of vertices and faces through every finishing pose."""
    assert reference["faces"] == target["faces"]
    assert len(reference["vertices"]) == len(target["vertices"])
    assert all(len(set(face)) == 4 for face in target["faces"])
    assert all(min(abs(p[0]), abs(p[2])) > 0 for p in target["vertices"])
    def radius(values, t):
        k = min(4, int(t * 5))
        return values[k + 1] + (values[k + 2] - values[k + 1]) * (t * 5 - k)
    measured = [x * .97 for x in blank]
    for step in range(21):
        p = step / 20
        vertices = []
        for (x, y, z, t), final in zip(reference["vertices"], target["vertices"]):
            width = radius(measured, t) / radius(blank, t)
            base = [x * width, y * measured[0] / blank[0], z * width]
            f = max(0, min(1, (p - t * .53) / .47))
            blend = f * f * (3 - 2 * f)
            vertices.append([a * (1 - fraction) + b * fraction
                             for a, b, fraction in zip(base, final, [blend, p, blend])])
        for ring in range(9):
            for i in range(8):
                outer = vertices[(10 - ring) * 8 + i]
                inner = vertices[(11 + ring) * 8 + i]
                assert abs(outer[0]) > abs(inner[0]) and abs(outer[2]) > abs(inner[2])
        if step == 20:
            assert vertices == [vertex[:3] for vertex in target["vertices"]]


def write_vessel_meshes(blank, forms, reference):
    source = (ROOT / "src/main/java/net/mcreator/mythologyolenchik/pottery/PotteryForm.java").read_text(encoding="utf-8")
    seat = float(re.search(r"CANDLE_SEAT_Y = ([0-9.]+)F", source).group(1))
    depths = [.48, .85, .82, .79, .78, .76, .65, .80, .68, .15]
    for form, depth in zip(FORMS, depths):
        mesh_data = vessel(forms[form], depth, seat if form == "candleholder" else None)
        verify(reference, mesh_data, blank)
        write(ASSETS, "pottery/" + form, mesh_data)
    spout = {"vertices": [], "faces": []}
    for lo, hi in [
        ((2.15, 9.52, -.72), (3.65, 10.02, .72)),
        ((2.15, 10.02, -.94), (3.67, 10.62, -.56)),
        ((2.15, 10.02, .56), (3.67, 10.62, .94)),
    ]:
        shape = cuboid(lo, hi)
        offset = len(spout["vertices"])
        spout["vertices"].extend(shape["vertices"])
        spout["faces"].extend([[i + offset for i in face] for face in shape["faces"]])
    write(ASSETS, "pottery/jug_spout", spout)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--pilot", action="store_true")
    parser.add_argument("--vessels-only", action="store_true")
    args = parser.parse_args()
    blank, forms = profiles()
    reference = vessel(blank, .76)
    jug = vessel(forms["jug"], .79)
    verify(reference, jug, blank)
    print("Jug pilot passed: shared faces, open lip, exact endpoint through 21 sampled poses.")
    if args.pilot:
        return
    if args.vessels_only:
        write(ASSETS, "pottery/blank", reference)
        write_vessel_meshes(blank, forms, reference)
        return
    write(ASSETS, "pottery/blank", reference)
    layout = wheel_layout()
    work_y = layout["WORK_Y"]
    axis_x, axis_z = layout["WHEEL_X"], layout["WHEEL_Z"]
    disk = mesh([(11, 3.72, 0), (11.5, 4.46, .22), (12.6, 4.46, .72), (work_y, 4.37, 1)], corners(.66))
    max_radius = max((x*x+z*z)**.5 for x, y, z, t in disk["vertices"])
    assert max_radius <= min(axis_x, 16 - axis_x, axis_z, 16 - axis_z)
    write(ASSETS, "pottery/disk", disk)
    write(ASSETS, "pottery/book_base", cuboid((-3.6, 0, -2.8), (3.6, .25, 2.8)))
    write(ASSETS, "pottery/book_pages", cuboid((-3.44, .25, -2.61), (3.43, 1.04, 2.61)))
    write(ASSETS, "pottery/book_cover", cuboid((0, 0, -2.8), (7.2, .24, 2.8)))
    write(ASSETS, "pottery/book_clasp", cuboid((6.3, .24, -.72), (7.1, .34, .72)))
    write(ASSETS, "pottery/book_spine", cuboid((-3.78, .02, -2.81), (-3.45, 1.12, 2.81)))
    write(ASSETS, "pottery/book_leaf", cuboid((.19, -.06, -2.55), (6.91, 0, 2.55)))
    texture("book_leather", (104, 58, 36), 1)
    texture("book_paper", (232, 204, 148), 2)
    texture("book_metal", (177, 132, 67), 3)
    book_art()
    Image.new("RGB", (1, 1), (255, 255, 255)).save(ASSETS / "textures/pottery/guide.png")
    texture("wheel", (112, 74, 43), 0, wood=True)
    texture("wet", (134, 121, 102), 0)
    colors = [(177, 104, 61), (148, 85, 54), (173, 107, 66), (151, 92, 64), (157, 87, 51),
              (170, 100, 55), (143, 84, 53), (152, 88, 54), (167, 92, 60), (173, 102, 59)]
    transforms = {
        "gui": {"rotation": [23, 36, 0], "translation": [0, 1.8, 0], "scale": [.78, .78, .78]},
        "ground": {"translation": [0, 2, 0], "scale": [.47, .47, .47]},
        "fixed": {"translation": [0, 1, -1], "scale": [.75, .75, .75]},
        "firstperson_righthand": {"rotation": [4, 145, 0], "translation": [3, 4, 1], "scale": [.56, .56, .56]},
        "firstperson_lefthand": {"rotation": [4, 145, 0], "translation": [3, 4, 1], "scale": [.56, .56, .56]},
        "thirdperson_righthand": {"translation": [0, 3, 1], "scale": [.42, .42, .42]},
        "thirdperson_lefthand": {"translation": [0, 3, 1], "scale": [.42, .42, .42]},
    }
    item_model = {"parent": "builtin/entity", "textures": {"particle": "minecraft:block/terracotta"}, "display": transforms}
    write(ASSETS, "models/item/pottery_vessel", item_model)
    write_vessel_meshes(blank, forms, reference)
    for i, form in enumerate(FORMS):
        texture(form, colors[i], i, fired=True)
        for stage in ("raw", "ceramic"):
            write(ASSETS, f"models/item/{stage}_{form}", {"parent": MOD + ":item/pottery_vessel"})
        write(DATA, f"recipes/firing_{form}", {"type": MOD + ":pottery_firing", "category": "misc", "ingredient": {"item": MOD + ":raw_" + form},
            "result": MOD + ":ceramic_" + form, "experience": .22, "cookingtime": 160})
    elements = [
        ([1.75, 0, 1], [4.75, 1.5, 15], "end"), ([11.25, 0, 1], [14.25, 1.5, 15], "end"),
        ([2, 1.5, 2], [4.5, 8.5, 4.75], "end"), ([11.5, 1.5, 2], [14, 8.5, 4.75], "end"),
        ([2, 1.5, 11], [4.5, 6.5, 13.75], "end"), ([11.5, 1.5, 11], [14, 6.5, 13.75], "end"),
        ([4.5, 4.75, 10], [11.5, 6.5, 13.25], "side"),
        ([6.2, 1.5, 8.7], [9.8, 11, 12.3], "end"),
        ([2.75, 6.5, 2], [13.25, 8.5, 4.65], "end"),
        ([2, 8.5, .65], [14, layout["BOOK_Y"], 5.6], "side"),
        ([2, layout["BOOK_Y"], .65], [14, 10.875, 1], "end"),
        ([4.75, 1.5, 3.75], [7, 2.5, 9.5], "side"),
    ]

    def block_element(lo, hi, grain):
        assert all(0 <= lower < upper <= 16 for lower, upper in zip(lo, hi))
        x, y, z = lo
        u, v, w = hi
        faces = {
            "north": [16 - u, 16 - v, 16 - x, 16 - y],
            "east": [16 - w, 16 - v, 16 - z, 16 - y],
            "south": [x, 16 - v, u, 16 - y],
            "west": [z, 16 - v, w, 16 - y],
            "up": [x, z, u, w],
            "down": [x, 16 - w, u, 16 - z],
        }
        return {"from": lo, "to": hi, "faces": {side: {"texture": "#" + grain, "uv": uv} for side, uv in faces.items()}}

    base_elements = [block_element(lo, hi, grain) for lo, hi, grain in elements]
    textures = {"particle": "minecraft:block/stripped_spruce_log", "side": "minecraft:block/spruce_planks",
                "end": "minecraft:block/stripped_spruce_log"}
    write(ASSETS, "models/block/pottery_wheel", {"textures": textures, "elements": base_elements})
    wheel_item = base_elements + [block_element([axis_x - 4.46, 11, axis_z - 4.46], [axis_x + 4.46, work_y, axis_z + 4.46], "side")]
    write(ASSETS, "models/item/pottery_wheel", {"parent": "minecraft:block/block", "textures": textures, "elements": wheel_item})
    write(ASSETS, "blockstates/pottery_wheel", {"variants": {f"facing={d}": {"model": MOD + ":block/pottery_wheel", "y": y}
          for d, y in zip(("north", "east", "south", "west"), (0, 90, 180, 270))}})
    write(ASSETS, "models/block/pottery_vessel", {"textures": {"particle": "minecraft:block/terracotta"}})
    write(ASSETS, "blockstates/pottery_vessel", {"variants": {"": {"model": MOD + ":block/pottery_vessel"}}})
    write(ASSETS, "models/item/pottery_book", {"parent": "minecraft:item/generated", "textures": {"layer0": MOD + ":item/pottery_book"}})
    write(DATA, "recipes/pottery_book", {"type": "minecraft:crafting_shapeless", "ingredients": [
        {"item": "minecraft:book"}, {"item": "minecraft:clay_ball"}], "result": {"item": MOD + ":pottery_book"}})
    write(DATA, "recipes/pottery_wheel", {"type": "minecraft:crafting_shaped", "pattern": ["SSS", " P ", "P P"],
        "key": {"S": {"tag": "minecraft:wooden_slabs"}, "P": {"tag": "minecraft:planks"}}, "result": {"item": MOD + ":pottery_wheel"}})
    write(DATA, "loot_tables/blocks/pottery_wheel", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": MOD + ":pottery_wheel"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    write(ASSETS, "diegesis/scenes/pottery_wheel", {
        "camera": {"position": [8, 31, -23], "target": [8, 11, 8], "fov": 46, "transition": .62,
                   "neighbors": {"enabled": False}},
        "idle_visible": False,
        "interface": {"inventory_panel": False, "hide_hud": True, "hide_chat": True, "hide_player": True,
                      "highlight_color": "#00FFFFFF"},
        "clear_view": {"entities": False, "particles": False, "radius": 12, "soft": 7, "blocks": True},
        "nodes": [
            {"id": "clay", "pos": [axis_x, work_y, axis_z],
             "collider": {"from": [-6.1, -.3, -6.1], "to": [6.1, 8.95, 6.1]}, "strokes": True},
            {"id": "book", "pos": [layout["BOOK_X"], layout["BOOK_Y"], layout["BOOK_Z"]],
             "collider": {"from": [-3.25, -.15, -2.5], "to": [3.25, 1.55, 2.5]}}
        ]
    })
    labels = {
        "need_clay": ("Потрібна кулька глини.", "You need a clay ball."),
        "clay_cost": ("Потрібна 1 кулька глини", "Uses 1 clay ball"),
        "unfired": ("Потребує випалу в печі", "Fire in a furnace"),
        "book": ("Зразки гончаря", "Potter’s Patterns"),
        "free": ("Вільне ліплення", "Free shaping"),
        "browse": ("Клацни по книзі на поличці або натисни B", "Click the book on the shelf or press B"),
        "select": ("Обери зразок або вільне ліплення.", "Choose a pattern or shape freely."),
        "read": ("Праворуч — силует, ліворуч — випалена модель", "Silhouette on the right, fired model on the left"),
        "start": ("Обрати", "Choose"),
        "close": ("Закрити", "Close"),
        "other": ("На крузі робота іншого гончаря", "Another potter’s work is on the wheel"),
        "npc_busy": ("Гончар працює за цим кругом.", "The potter is using this wheel."),
        "shape": ("Тягни вбік для ширини, вгору чи вниз для висоти", "Drag sideways for width, up or down for height"),
        "pattern_help": ("Книга — зразки · G — контур", "Book — patterns · G — outline"),
        "free_help": ("ЛКМ — ліпити · книга — зразки", "Drag to shape · click the book for patterns"),
        "guided_help": ("ЛКМ — ліпити · G — контур", "Drag to shape · G toggles the outline"),
        "plate_help": ("Нижні зони — ніжка · верхні — край · G — контур", "Work the lower bands for the foot and upper bands for the rim · G outline"),
        "target_score": ("%s — схожість %s%%", "%s — %s%% match"),
        "free_score": ("Найбільше схоже на %s — %s%%", "Closest to %s — %s%%"),
        "finish": ("Завершити ліплення", "Finish shaping"),
        "threshold": ("Потрібно щонайменше %s%%", "At least %s%% required"),
        "scores": ("Усі форми", "All matches"),
        "choice": ("Обери, на який виріб довести глину", "Choose which piece to finish"),
        "smooth": ("Натискай E, щоб довести форму · %s/5", "Press E to smooth the vessel · %s/5"),
        "collect": ("Натисни E, щоб забрати сирий виріб", "Press E to collect the unfired piece"),
        "reclaim": ("R — забрати глину зі станка", "R — reclaim clay from the wheel"),
    }
    grades = [("Груба робота", "Rough work"), ("Звичайна робота", "Ordinary work"),
              ("Добротна робота", "Fine work"), ("Майстерна робота", "Masterwork")]
    for lang, names, idx in [("uk_ua", UK, 0), ("en_us", EN, 1)]:
        path = ASSETS / "lang" / (lang + ".json")
        strings = json.loads(path.read_text(encoding="utf-8-sig"))
        strings[f"block.{MOD}.pottery_wheel"] = ["Гончарний круг", "Pottery Wheel"][idx]
        strings[f"block.{MOD}.pottery_vessel"] = ["Керамічний виріб", "Ceramic Vessel"][idx]
        strings[f"item.{MOD}.pottery_book"] = labels["book"][idx]
        for form, name in zip(FORMS, names):
            strings[f"item.{MOD}.raw_{form}"] = name
            strings[f"item.{MOD}.ceramic_{form}"] = name
        strings.update({f"pottery.{MOD}.{key}": value[idx] for key, value in labels.items()})
        strings.update({f"pottery.{MOD}.quality.{i}": value[idx] for i, value in enumerate(grades)})
        write(ASSETS, "lang/" + lang, strings)


if __name__ == "__main__":
    main()
