"""Спільне для нових мобів (лелека, тур): опис частин моделі → Java LayerDefinition, таблиця поз для плавних переходів,
малювання текстур 2× (S текселів на одиницю моделі) і попередній перегляд із текстурою (painter's algorithm по текселях).

Осі — як у Minecraft-моделі: x праворуч моба (-x — його правий бік), y донизу, z назад (морда — до -z).
Обертання частини — rotationZYX(z, y, x), як у ModelPart.translateAndRotate.
"""
import math

from PIL import Image, ImageDraw


class Cube:
    def __init__(self, u, v, x, y, z, w, h, d, mirror=False, grow=0.0):
        self.u, self.v, self.x, self.y, self.z, self.w, self.h, self.d, self.mirror, self.grow = u, v, x, y, z, w, h, d, mirror, grow


class Part:
    def __init__(self, name, parent, pivot, rot=(0, 0, 0), cubes=()):
        self.name, self.parent, self.pivot, self.rot, self.cubes = name, parent, tuple(pivot), tuple(rot), list(cubes)


def fmt(v):
    if abs(v - round(v)) < 1e-6:
        return str(int(round(v)))
    return ('%.4f' % v).rstrip('0').rstrip('.') + 'F'


def java_layer(parts, tw, th):
    """Тіло createBodyLayer(): кожна частина — змінна p_<name>."""
    out = ['\t\tMeshDefinition mesh = new MeshDefinition();', '\t\tPartDefinition p_root = mesh.getRoot();']
    for p in parts:
        cl = 'CubeListBuilder.create()'
        for c in p.cubes:
            cl += '.texOffs(%d, %d)' % (c.u, c.v)
            cl += '.mirror(%s)' % ('true' if c.mirror else 'false')
            if c.grow:
                cl += '.addBox(%s, %s, %s, %s, %s, %s, new CubeDeformation(%s))' % (fmt(c.x), fmt(c.y), fmt(c.z), fmt(c.w), fmt(c.h), fmt(c.d), fmt(c.grow))
            else:
                cl += '.addBox(%s, %s, %s, %s, %s, %s)' % (fmt(c.x), fmt(c.y), fmt(c.z), fmt(c.w), fmt(c.h), fmt(c.d))
        px, py, pz = p.pivot
        rx, ry, rz = p.rot
        pose = 'PartPose.offsetAndRotation(%s, %s, %s, %s, %s, %s)' % (fmt(px), fmt(py), fmt(pz), fmt(rx), fmt(ry), fmt(rz))
        out.append('\t\tPartDefinition p_%s = p_%s.addOrReplaceChild("%s", %s, %s);' % (p.name, p.parent or 'root', p.name, cl, pose))
    out.append('\t\treturn LayerDefinition.create(mesh, %d, %d);' % (tw, th))
    return '\n'.join(out)


# ------------------------------------------------------------------ текстура

class Painter:
    def __init__(self, tw, th, S, seed=1):
        import random
        self.S = S
        self.img = Image.new('RGBA', (tw * S, th * S), (0, 0, 0, 0))
        self.rnd = random.Random(seed)
        self.noise = {}

    @staticmethod
    def mix(a, b, t):
        t = max(0.0, min(1.0, t))
        return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

    @staticmethod
    def mul(c, k):
        return tuple(max(0, min(255, int(v * k))) for v in c[:3])

    def faces(self, u, v, w, h, d):
        S = self.S
        u, v, w, h, d = u * S, v * S, int(round(w * S)), int(round(h * S)), int(round(d * S))
        # назви — сторони в моделі: right = -x (правий бік моба), left = +x, front = -z, back = +z
        return {'top': (u + d, v, w, d), 'bottom': (u + d + w, v, w, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, w, h),
                'left': (u + d + w, v + d, d, h), 'back': (u + 2 * d + w, v + d, w, h)}

    LIT = {'top': 1.05, 'front': 1.0, 'right': 0.95, 'left': 0.95, 'back': 0.97, 'bottom': 0.8}

    def box(self, u, v, w, h, d, fn, key='b', grain=0.04, lit=True):
        """fn(face, x, y, fw, fh) -> колір або None; x,y — у текселях грані."""
        for f, (x0, y0, fw, fh) in self.faces(u, v, w, h, d).items():
            for y in range(fh):
                for x in range(fw):
                    c = fn(f, x, y, fw, fh)
                    if not c:
                        continue
                    k = (key, f, x, y)
                    if k not in self.noise:
                        self.noise[k] = 1 + self.rnd.uniform(-grain, grain)
                    c = self.mul(c, self.noise[k] * (self.LIT[f] if lit else 1))
                    self.img.putpixel((x0 + x, y0 + y), c + (255,))

    def save(self, path):
        self.img.save(path)


# ------------------------------------------------------------------ попередній перегляд

def _rz(a, v):
    c, s = math.cos(a), math.sin(a)
    return (v[0] * c - v[1] * s, v[0] * s + v[1] * c, v[2])


def _ry(a, v):
    c, s = math.cos(a), math.sin(a)
    return (v[0] * c + v[2] * s, v[1], -v[0] * s + v[2] * c)


def _rx(a, v):
    c, s = math.cos(a), math.sin(a)
    return (v[0], v[1] * c - v[2] * s, v[1] * s + v[2] * c)


def _apply(rot, v):
    rx, ry, rz = rot
    return _rz(rz, _ry(ry, _rx(rx, v)))


def world_fn(parts, pose):
    """Повертає функцію local->model для кожної частини. pose: name -> (rx, ry, rz) абсолютні кути або None; ('+', ...) — додати."""
    byname = {p.name: p for p in parts}
    cache = {}

    def chain(name):
        if name in cache:
            return cache[name]
        p = byname[name]
        rot = p.rot
        if name in pose:
            r = pose[name]
            if len(r) == 4 and r[0] == '+':
                rot = (rot[0] + r[1], rot[1] + r[2], rot[2] + r[3])
            elif len(r) == 3:
                rot = r
        piv = p.pivot
        if name + ':pos' in pose:
            d = pose[name + ':pos']
            piv = (piv[0] + d[0], piv[1] + d[1], piv[2] + d[2])
        par = chain(p.parent) if p.parent else (lambda v: v)

        def f(v, rot=rot, piv=piv, par=par):
            r = _apply(rot, v)
            return par((r[0] + piv[0], r[1] + piv[1], r[2] + piv[2]))
        cache[name] = f
        return f
    return chain


def render(parts, tex, pose=None, yaw=35, pitch=22, scale=10, size=(420, 360), origin=(0.5, 0.78), hidden=(), bg=(0, 0, 0, 0)):
    pose = pose or {}
    chain = world_fn(parts, pose)
    quads = []
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    W, H = size
    ox, oy = W * origin[0], H * origin[1]

    def proj(v):
        # модель: y донизу, морда -z. Камера дивиться спереду-збоку: обертаємо навколо y, тоді нахил.
        x, y, z = v[0], v[1] - 24, v[2]
        x, z = x * cy - z * sy, x * sy + z * cy
        y, z = y * cp - z * sp, y * sp + z * cp
        return (ox - x * scale, oy + y * scale, z)

    tpx = tex.load()
    for p in parts:
        if p.name in hidden or any(h in hidden for h in ancestors(parts, p)):
            continue
        f = chain(p.name)
        for c in p.cubes:
            Sx = tex.width / TW[0]
            g = c.grow
            x0, y0, z0 = c.x - g, c.y - g, c.z - g
            x1, y1, z1 = c.x + c.w + g, c.y + c.h + g, c.z + c.d + g
            u, v = c.u * Sx, c.v * Sx
            w, h, d = int(round(c.w * Sx)), int(round(c.h * Sx)), int(round(c.d * Sx))
            for face, (fu, fv, fw, fh) in (('top', (u + d, v, w, d)), ('bottom', (u + d + w, v, w, d)), ('right', (u, v + d, d, h)), ('front', (u + d, v + d, w, h)),
                                           ('left', (u + d + w, v + d, d, h)), ('back', (u + 2 * d + w, v + d, w, h))):
                ff = face
                if c.mirror and face in ('right', 'left'):
                    ff = 'left' if face == 'right' else 'right'
                for j in range(fh):
                    for i in range(fw):
                        col = tpx[int(fu + i), int(fv + j)] if 0 <= fu + i < tex.width and 0 <= fv + j < tex.height else (0, 0, 0, 0)
                        if col[3] < 10:
                            continue
                        a0, a1 = i / max(fw, 1), (i + 1) / max(fw, 1)
                        b0, b1 = j / max(fh, 1), (j + 1) / max(fh, 1)
                        if c.mirror:
                            a0, a1 = 1 - a1, 1 - a0
                        corners = []
                        for (a, b) in ((a0, b0), (a1, b0), (a1, b1), (a0, b1)):
                            corners.append(facept(ff, a, b, x0, y0, z0, x1, y1, z1, c.mirror))
                        pts = [proj(f(q)) for q in corners]
                        zc = sum(q[2] for q in pts) / 4
                        quads.append((zc, [(q[0], q[1]) for q in pts], col, ff))
    quads.sort(key=lambda q: -q[0])
    im = Image.new('RGBA', size, bg)
    dr = ImageDraw.Draw(im)
    for zc, pts, col, ff in quads:
        dr.polygon(pts, fill=col[:3] + (255,))
    return im


def ancestors(parts, p):
    byname = {q.name: q for q in parts}
    out = []
    while p.parent:
        out.append(p.parent)
        p = byname[p.parent]
    return out


def facept(face, a, b, x0, y0, z0, x1, y1, z1, mirror):
    """a — уздовж ширини текстурної ділянки (0..1), b — уздовж висоти."""
    L = lambda s, t, k: s + (t - s) * k
    if face == 'front':
        return (L(x0, x1, a), L(y0, y1, b), z0)
    if face == 'back':
        return (L(x1, x0, a), L(y0, y1, b), z1)
    if face == 'right':
        return (x0, L(y0, y1, b), L(z1, z0, a))
    if face == 'left':
        return (x1, L(y0, y1, b), L(z0, z1, a))
    if face == 'top':
        return (L(x0, x1, a), y0, L(z1, z0, b))
    return (L(x0, x1, a), y1, L(z0, z1, b))


TW = [64]


def sheet(images, cols, path, label=None):
    w, h = images[0].size
    rows = (len(images) + cols - 1) // cols
    out = Image.new('RGBA', (w * cols, h * rows), (190, 205, 220, 255))
    for i, im in enumerate(images):
        out.alpha_composite(im, ((i % cols) * w, (i // cols) * h))
    if label:
        d = ImageDraw.Draw(out)
        for i, t in enumerate(label):
            d.text(((i % cols) * w + 6, (i // cols) * h + 4), t, fill=(20, 20, 30, 255))
    out.save(path)


def java_lookup(parts):
    """static ModelPart[] lookup(ModelPart root) — частини в тому ж порядку, що й у списку."""
    byname = {p.name: p for p in parts}

    def path(p):
        chain = []
        while p:
            chain.append(p.name)
            p = byname.get(p.parent) if p.parent else None
        return 'root' + ''.join('.getChild("%s")' % n for n in reversed(chain))
    body = '\n'.join('\t\t\t%s%s' % (path(p), ',' if i < len(parts) - 1 else '') for i, p in enumerate(parts))
    return '\tstatic ModelPart[] lookup(ModelPart root) {\n\t\treturn new ModelPart[] {\n' + body + '};\n\t}\n'
