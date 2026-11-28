"""Перегляд шатра ярмарку з тієї ж геометрії, що й FairPavilions.pieces (без запуску гри): від входу й ззаду."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import preview_rural_mills as blocks

ROOT = Path(__file__).resolve().parent.parent
DYES = ['white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black']
FLAT, SLOPE, PANEL, PANEL_EXT, PANEL_TALL, PANEL_TALL_EXT, GABLE_CUT, GABLE_FILL, POST_CAP, GABLE_CUT_EXT = range(10)
TURN = {'south': 'north', 'north': 'south', 'east': 'west', 'west': 'east'}


def roof(z):
    return 4 + min(z + 1, 8 - z)


def slope(z):
    return 'south' if z <= 3 else 'north'


def pieces(role, back_view=False):
    rows = {}
    def put(x, y, z, block, state=None):
        state = dict(state or {})
        if back_view:  # повернути все шатро на 180°, щоб камера дивилася ззаду
            x, z = 7 - x, 7 - z
            if 'facing' in state and state['facing'] in TURN:
                state['facing'] = TURN[state['facing']]
        rows[(x, y, z)] = {'pos': [x + 1, y, z + 2], 'block': block, 'state': state}
    dye = DYES[[10, 14, 11, 4, 9, 1][role]]
    cloth = lambda c, form, facing: ('mythology_olenchik:fair_canvas', {'color': c, 'form': str(form), 'facing': facing})
    for x in (0, 7):
        for z in (0, 7):
            for y in range(1, 5):
                put(x, y, z, 'minecraft:spruce_fence')
    for x in range(8):
        for z in range(-1, 9):
            side = x in (0, 7)
            form = POST_CAP if side and z in (0, 7) else SLOPE
            put(x, roof(z), z, *cloth('white' if x % 3 == 2 else dye, form, slope(z)))
    for x in range(1, 7):
        for y in range(1, roof(7)):
            if x in (3, 4) and y <= 2:
                continue
            top, end = y == roof(7) - 1, x in (1, 6)
            form = (PANEL_TALL_EXT if top else PANEL_EXT) if end else PANEL_TALL if top else PANEL
            put(x, y, 7, *cloth('white' if x % 3 == 2 else dye, form, 'north' if x == 6 else 'south'))
    for x in (0, 7):
        for z in range(1, 7):
            for y in range(1, roof(z)):
                c = 'white' if z % 3 == 2 else dye
                if y == roof(z) - 1:
                    put(x, y, z, *cloth(c, GABLE_CUT_EXT if z in (1, 6) else GABLE_CUT, slope(z)))
                elif z in (1, 6):
                    put(x, y, z, *cloth(c, PANEL_EXT, 'west' if z == 1 else 'east'))
                else:
                    put(x, y, z, *cloth(c, PANEL, 'west'))
    for x in (1, 6):
        put(x, 1, 0, 'minecraft:barrel', {'facing': 'up'})
        put(x, 2, 0, 'minecraft:lantern', {'hanging': 'false'})
    carpet = 'minecraft:' + ('purple' if role == 0 else 'red' if role == 1 else 'blue') + '_carpet'
    for x in range(2, 6):
        for z in range(0, 6):
            put(x, 1, z, carpet)
    if role == 1:
        put(1, 1, 3, 'minecraft:hay_block', {'axis': 'y'})
    return list(rows.values())


def render(rows, size=(850, 750), ss=2):
    """Попіксельний рендер із буфером глибини: кожен піксель екрана бере свій тексел (як у грі), тож шви, стібки й
    переплетення однакові на даху й на стінах. Глибина — уздовж погляду (x - y + z), тінь — за справжньою нормаллю."""
    import math
    import numpy as np
    polys = blocks.scene(rows, False)
    uvp = [blocks.projected(p) for _, pts, *_ in polys for p in pts]
    lo = [min(p[i] for p in uvp) for i in range(2)]; hi = [max(p[i] for p in uvp) for i in range(2)]
    W, H = size[0] * ss, size[1] * ss
    scale = min((size[0] - 90) / (hi[0] - lo[0]), (size[1] - 115) / (hi[1] - lo[1])) * ss
    ox = (W - (hi[0] + lo[0]) * scale) / 2; oy = 55 * ss - lo[1] * scale
    def project(p):
        u, v = blocks.projected(p); return ox + u * scale, oy + v * scale
    im = Image.new('RGB', (W, H), (198, 216, 220))
    ImageDraw.Draw(im).polygon([project(p) for p in ((-1, 1, 0), (15, 1, 0), (15, 1, 13), (-1, 1, 13))], fill=(101, 127, 76))
    color = np.asarray(im).astype(np.float32).copy()
    depth = np.full((H, W), np.inf, dtype=np.float32)
    cache = {}
    for _, pts, uv, tex, name in polys:
        if tex is None:
            continue
        key = id(tex)
        if key not in cache:
            cache[key] = np.asarray(tex.convert('RGBA')).astype(np.float32)
        texels = cache[key]; th, tw = texels.shape[:2]
        p0, p1, p3 = (np.array(pts[i], dtype=np.float64) for i in (0, 1, 3))
        e1, e2 = p1 - p0, p3 - p0
        n = np.cross(e1, e2); ln = np.linalg.norm(n)
        if ln < 1e-9:
            continue
        n /= ln
        light = n[0] ** 2 * .72 + n[1] ** 2 * 1 + n[2] ** 2 * .84
        s0, s1, s3 = (np.array(project(q)) for q in (p0, p1, p3))
        m = np.array([s1 - s0, s3 - s0]).T
        if abs(np.linalg.det(m)) < 1e-6:
            continue  # грань ребром до камери
        inv = np.linalg.inv(m)
        corners = [s0, s1, s3, s1 + s3 - s0]
        x0 = max(0, int(min(c[0] for c in corners))); x1 = min(W - 1, int(max(c[0] for c in corners)) + 1)
        y0 = max(0, int(min(c[1] for c in corners))); y1 = min(H - 1, int(max(c[1] for c in corners)) + 1)
        if x1 < x0 or y1 < y0:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
        dx, dy = gx - s0[0], gy - s0[1]
        fa = inv[0, 0] * dx + inv[0, 1] * dy; fb = inv[1, 0] * dx + inv[1, 1] * dy
        eps = 1e-4
        inside = (fa >= -eps) & (fa <= 1 + eps) & (fb >= -eps) & (fb <= 1 + eps)
        if not inside.any():
            continue
        pa, pb = np.clip(fa, 0, 1), np.clip(fb, 0, 1)
        d0 = p0[0] - p0[1] + p0[2]; d = d0 + pa * (e1[0] - e1[1] + e1[2]) + pb * (e2[0] - e2[1] + e2[2])
        u = uv[0] + (uv[2] - uv[0]) * pa; v = uv[1] + (uv[3] - uv[1]) * pb
        tx = np.clip((u / 16 * tw).astype(int), 0, tw - 1); ty = np.clip((v / 16 * th).astype(int), 0, th - 1)
        c = texels[ty, tx]
        sub = depth[y0:y1 + 1, x0:x1 + 1]
        ok = inside & (c[..., 3] >= 32) & (d < sub)
        if not ok.any():
            continue
        sub[ok] = d[ok]
        color[y0:y1 + 1, x0:x1 + 1][ok] = c[..., :3][ok] * light
    out = Image.fromarray(np.clip(color, 0, 255).astype(np.uint8))
    return out.resize(size, Image.LANCZOS) if ss != 1 else out


if __name__ == '__main__':
    font = ImageFont.truetype('C:/Windows/Fonts/arial.ttf', 26)
    shots = [(0, False, 'Ворожка — від входу'), (0, True, 'Ворожка — ззаду'),
             (0, True, 'Кут: жердина, фронтон, скат (крупно)'), (1, False, 'Силач — від входу')]
    sheet = Image.new('RGB', (1700, 1500), (198, 216, 220))
    for i, (role, back, title) in enumerate(shots):
        if i == 2:  # крупний план лівого кута ззаду
            big = render(pieces(role, back), size=(2400, 2100))
            im = big.crop((190, 160, 1290, 1130)).resize((850, 750))
        else:
            im = render(pieces(role, back))
        d = ImageDraw.Draw(im)
        d.rectangle((0, 690, 850, 750), fill=(198, 216, 220))
        d.text((20, 705), title, fill=(30, 40, 40), font=font)
        sheet.paste(im, ((i % 2) * 850, (i // 2) * 750))
    sheet.save(ROOT / 'blockbench/fair_tents_preview.png')
    print('Saved fair_tents_preview.png')
