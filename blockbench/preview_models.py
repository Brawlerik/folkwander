"""Ізометричний попередній перегляд блок-моделей (painter's algorithm). python preview_models.py out.png model1 model2 ..."""
import json
import math
import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(os.path.dirname(HERE), 'src', 'main', 'resources', 'assets')
CACHE = {}


def load_model(name):
    ns, p = name.split(':') if ':' in name else ('minecraft', name)
    path = os.path.join(A, ns, 'models', p + '.json')
    if not os.path.exists(path):
        return {}
    m = json.load(open(path, encoding='utf-8'))
    if 'parent' in m and 'elements' not in m:
        par = load_model(m['parent'])
        t = dict(par.get('textures', {}))
        t.update(m.get('textures', {}))
        par = dict(par)
        par['textures'] = t
        return par
    return m


def tex(ref, textures):
    while ref.startswith('#'):
        ref = textures.get(ref[1:], '')
    if not ref:
        return None
    ns, p = ref.split(':') if ':' in ref else ('minecraft', ref)
    path = os.path.join(A, ns, 'textures', p + '.png')
    if path not in CACHE:
        CACHE[path] = Image.open(path).convert('RGBA') if os.path.exists(path) else None
    return CACHE[path]


def rotp(p, r):
    if not r:
        return p
    a = math.radians(r['angle'])
    o = r['origin']
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    c, s = math.cos(a), math.sin(a)
    if r['axis'] == 'x':
        y, z = y * c - z * s, y * s + z * c
    elif r['axis'] == 'y':
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def proj(p, S, ox, oy):
    # дивимось з північного заходу згори (видно north, west, up)
    x, y, z = p
    u = (x - z) * math.cos(math.radians(30))
    v = -(x + z) * 0.5 - y
    return (ox + u * S, oy + v * S)


FACES = {
    'up': lambda f, t: [(f[0], t[1], f[2]), (t[0], t[1], f[2]), (t[0], t[1], t[2]), (f[0], t[1], t[2])],
    'north': lambda f, t: [(t[0], t[1], f[2]), (f[0], t[1], f[2]), (f[0], f[1], f[2]), (t[0], f[1], f[2])],
    'west': lambda f, t: [(f[0], t[1], f[2]), (f[0], t[1], t[2]), (f[0], f[1], t[2]), (f[0], f[1], f[2])],
    'south': lambda f, t: [(f[0], t[1], t[2]), (t[0], t[1], t[2]), (t[0], f[1], t[2]), (f[0], f[1], t[2])],
    'east': lambda f, t: [(t[0], t[1], t[2]), (t[0], t[1], f[2]), (t[0], f[1], f[2]), (t[0], f[1], t[2])],
}
LIGHT = {'up': 1.0, 'north': 0.8, 'west': 0.62, 'south': 0.8, 'east': 0.62}
VIEW = (1, -1.2, 1)  # напрям погляду (до камери: -x, +y, -z)


def render(name, size=220, yrot=0):
    m = load_model(name)
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    S = size / 34
    ox, oy = size / 2, size * 0.86
    polys = []
    for e in m.get('elements', []):
        f, t, r = e['from'], e['to'], e.get('rotation')
        for fn, face in e.get('faces', {}).items():
            if fn not in FACES or fn == 'down':
                continue
            corners = [rotp(p, r) for p in FACES[fn](f, t)]
            if yrot:
                corners = [rotp(p, {'angle': yrot, 'axis': 'y', 'origin': [8, 8, 8]}) for p in corners]
            # нормаль
            a, b, c = corners[0], corners[1], corners[3]
            n = ((b[1] - a[1]) * (c[2] - a[2]) - (b[2] - a[2]) * (c[1] - a[1]), (b[2] - a[2]) * (c[0] - a[0]) - (b[0] - a[0]) * (c[2] - a[2]),
                 (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]))
            if n[0] * -VIEW[0] + n[1] * -VIEW[1] + n[2] * -VIEW[2] > 0:
                pass
            im = tex(face.get('texture', ''), m.get('textures', {}))
            depth = sum(p[0] + p[2] - p[1] * 0.01 for p in corners) / 4
            polys.append((depth, fn, corners, face.get('uv', [0, 0, 16, 16]), im))
    polys.sort(key=lambda q: -q[0])
    for depth, fn, corners, uv, im in polys:
        N = 8
        for i in range(N):
            for j in range(N):
                def at(a, b):
                    p0 = [corners[0][k] + (corners[1][k] - corners[0][k]) * a for k in range(3)]
                    p3 = [corners[3][k] + (corners[2][k] - corners[3][k]) * a for k in range(3)]
                    return [p0[k] + (p3[k] - p0[k]) * b for k in range(3)]

                q = [proj(at(i / N, j / N), S, ox, oy), proj(at((i + 1) / N, j / N), S, ox, oy), proj(at((i + 1) / N, (j + 1) / N), S, ox, oy),
                     proj(at(i / N, (j + 1) / N), S, ox, oy)]
                col = (255, 0, 255, 255)
                if im is not None:
                    u = uv[0] + (uv[2] - uv[0]) * (i + 0.5) / N
                    v = uv[1] + (uv[3] - uv[1]) * (j + 0.5) / N
                    w, h = im.size
                    col = im.getpixel((min(w - 1, max(0, int(u / 16 * w))), min(h - 1, max(0, int(v / 16 * h) % h))))
                if col[3] < 20:
                    continue
                k = LIGHT[fn]
                col = (int(col[0] * k), int(col[1] * k), int(col[2] * k), 255)
                d.polygon(q, fill=col)
    return img


if __name__ == '__main__':
    out = sys.argv[1]
    names = sys.argv[2:]
    cols = min(6, len(names))
    rows = (len(names) + cols - 1) // cols
    sheet = Image.new('RGBA', (cols * 220, rows * 236), (150, 160, 170, 255))
    d = ImageDraw.Draw(sheet)
    for k, n in enumerate(names):
        x, y = (k % cols) * 220, (k // cols) * 236
        sheet.alpha_composite(render(n), (x, y))
        d.text((x + 4, y + 222), n.split('/')[-1], fill=(0, 0, 0, 255))
    sheet.save(out)
