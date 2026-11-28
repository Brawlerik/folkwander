"""Піксель-арт предметів: ступа, люлька, набита люлька, кисле молоко, цвілий хліб, варіанти пилу.
Запуск: python items_gen.py <client-extra.jar> [--preview out.png]"""
import sys, os, io, zipfile, random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'textures')
T = (0, 0, 0, 0)


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def from_rows(rows, pal):
    img = Image.new('RGBA', (16, 16), T)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.':
                img.putpixel((x, y), pal[ch])
    return img


# ---------------- ступа: кам'яна чаша з дерев'яним товкачем
STUPA = [
    "................",
    "..........ww....",
    ".........wWw....",
    "........wWw.....",
    ".......wWw......",
    "......wWw.......",
    "..kkkwWwkkkkk...",
    ".kLLLwwLLLLLLk..",
    ".kSdddddddddSk..",
    ".kLSSSSSSSSSLk..",
    "..kLSSsSSSSLk...",
    "..kLSSSSSsSLk...",
    "...kLSSSSSLk....",
    "...kkLLLLLkk....",
    "...kSSSSSSSk....",
    "....kkkkkkk.....",
]
STUPA_PAL = {'k': hexc('2b2b2b'), 'L': hexc('c9c9c9'), 'S': hexc('8f8f8f'), 's': hexc('6e6e6e'), 'd': hexc('3d3d3d'),
             'w': hexc('5a3a1c'), 'W': hexc('a8743e')}

# ---------------- люлька: довгий вигнутий цибух, чашечка з латунним обідком
PIPE = [
    "................",
    "...............k",
    "..............kW",
    ".............kWk",
    "............kWk.",
    "...........kWk..",
    "..........kWk...",
    ".........kWk....",
    "........kwk.....",
    ".kyyyk.kwk......",
    ".kbBBk.kwk......",
    ".kBBbkkwk.......",
    ".kBbBBwwk.......",
    "..kBBBwk........",
    "...kkkk.........",
    "................",
]
PIPE_PAL = {'k': hexc('1e1209'), 'W': hexc('9b6a3a'), 'w': hexc('6b4422'), 'B': hexc('7a4a24'), 'b': hexc('5c3517'),
            'y': hexc('d9b44a')}

# набита: у чашечці синій грибний порошок і тоненький димок
PACKED = [
    "...s............",
    "..s.s..........k",
    "...s..........kW",
    "..s..........kWk",
    "...s........kWk.",
    "....s......kWk..",
    "..........kWk...",
    ".........kWk....",
    "..p.Pp..kwk.....",
    ".kPpPPk.kwk.....",
    ".kbBBk.kwk......",
    ".kBBbkkwk.......",
    ".kBbBBwwk.......",
    "..kBBBwk........",
    "...kkkk.........",
    "................",
]
PACKED_PAL = dict(PIPE_PAL, p=hexc('2a3fa8'), P=hexc('6b80e0'), s=hexc('d8d8d8', 170))


def recolor_milk(img):
    """Молоко -> скисле: жовтувато-зелене, з грудочками."""
    out = img.copy()
    rnd = random.Random(7)
    for y in range(16):
        for x in range(16):
            r, g, b, a = img.getpixel((x, y))
            if a and y <= 5 and r > 200 and g > 200 and b > 200:  # біле молоко зверху
                v = (r + g + b) / 3 / 255
                c = (int(205 * v), int(212 * v), int(150 * v), a)
                if rnd.random() < 0.18:
                    c = (int(170 * v), int(178 * v), int(110 * v), a)
                out.putpixel((x, y), c)
    return out


def mold_bread(img):
    """Хліб -> цвілий: зеленувато-сірі плями цвілі."""
    out = img.copy()
    rnd = random.Random(3)
    spots = [(4, 9), (9, 7), (11, 10), (6, 11), (12, 6), (7, 8)]
    for y in range(16):
        for x in range(16):
            r, g, b, a = img.getpixel((x, y))
            if not a or r + g + b < 120:
                continue
            near = min((x - sx) ** 2 + (y - sy) ** 2 for sx, sy in spots)
            if near <= 1 or (near <= 2 and rnd.random() < 0.6):
                c = (98, 128, 74, a) if rnd.random() < 0.6 else (150, 170, 120, a)
                out.putpixel((x, y), c)
            else:  # трохи сіріший, черствий
                out.putpixel((x, y), (int(r * 0.85 + 20), int(g * 0.85 + 18), int(b * 0.85 + 14), a))
    return out


def dust_variant(seed, density, clumps):
    """Пил: прозорий шар, сірі пилинки, купки й волосинки."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16), T)
    base = [(150, 140, 125), (125, 117, 104), (172, 164, 150), (105, 98, 88)]
    for y in range(16):
        for x in range(16):
            if rnd.random() < density:
                c = rnd.choice(base)
                img.putpixel((x, y), c + (rnd.randint(110, 190),))
    for _ in range(clumps):
        cx, cy = rnd.randint(1, 14), rnd.randint(1, 14)
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                if rnd.random() < 0.75 and 0 <= cx + dx < 16 and 0 <= cy + dy < 16:
                    img.putpixel((cx + dx, cy + dy), rnd.choice(base[:3]) + (rnd.randint(190, 235),))
    # волосинка / ниточка
    if seed % 2 == 0:
        x, y = rnd.randint(2, 6), rnd.randint(3, 12)
        for i in range(rnd.randint(4, 7)):
            img.putpixel((min(15, x + i), max(0, min(15, y + (i // 2) * rnd.choice((-1, 1))))), (90, 84, 76, 220))
    return img


def main():
    jar = sys.argv[1]
    z = zipfile.ZipFile(jar)
    van = lambda p: Image.open(io.BytesIO(z.read('assets/minecraft/textures/' + p))).convert('RGBA')
    out = {
        'item/stupa.png': from_rows(STUPA, STUPA_PAL),
        'item/lulka.png': from_rows(PIPE, PIPE_PAL),
        'item/zapravlena.png': from_rows(PACKED, PACKED_PAL),
        'item/sour_milk.png': recolor_milk(van('item/milk_bucket.png')),
        'item/moldy_bread.png': mold_bread(van('item/bread.png')),
        'block/dust_1.png': dust_variant(1, 0.20, 2),
        'block/dust_2.png': dust_variant(2, 0.28, 4),
        'block/dust_3.png': dust_variant(3, 0.12, 5),
        'block/dust_4.png': dust_variant(4, 0.34, 1),
    }
    for p, img in out.items():
        img.save(os.path.join(RES, p))
    if '--preview' in sys.argv:
        prev = Image.new('RGBA', (len(out) * 170, 160), (60, 60, 60, 255))
        for i, img in enumerate(out.values()):
            r = img.resize((160, 160), Image.NEAREST)
            prev.paste(r, (i * 170, 0), r)
        prev.save(sys.argv[sys.argv.index('--preview') + 1])
    print('ok', len(out))


if __name__ == '__main__':
    main()
