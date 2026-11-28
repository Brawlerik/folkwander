"""Сторінки на землі (Claude): папір для екрана читання, начерки, блок і значки. Можна перезапускати.

Викликається з forest_redesign_assets.py (робота 'pages') або напряму: python forest_pages_art.py
"""
import math
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
TEX = os.path.join(ROOT, 'textures')
NAMES = ['torn', 'bark', 'letter', 'notebook', 'drawing', 'map']
SIZE = {'torn': (190, 226), 'bark': (214, 196), 'letter': (200, 218), 'notebook': (182, 232), 'drawing': (200, 232), 'map': (220, 212)}


def save(img, *path):
    p = os.path.join(*path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)
    print('wrote', os.path.relpath(p, ROOT))


def pixelize(img, k=2, colors=9):
    """Майнкрафтівський вигляд: подвійний тексель, мала палітра, без дрібного шуму; край — чіткий."""
    w, h = img.size
    small = img.resize((w // k, h // k), Image.BOX)
    alpha = small.getchannel('A').point(lambda a: 255 if a >= 128 else 0)
    rgb = small.convert('RGB').quantize(colors, method=Image.MEDIANCUT, dither=Image.Dither.NONE).convert('RGB')
    out = rgb.convert('RGBA')
    out.putalpha(alpha)
    return out.resize((w, h), Image.NEAREST)


def clamp(v):
    return max(0, min(255, int(v)))


def mix(a, b, t):
    return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


class Noise:
    """Плавний шум зі згладженої решітки (кілька октав)."""

    def __init__(self, seed, cell):
        self.r = random.Random(seed)
        self.cell = cell
        self.g = {}

    def _v(self, i, j):
        k = (i, j)
        if k not in self.g:
            self.g[k] = self.r.random()
        return self.g[k]

    def at(self, x, y):
        fx, fy = x / self.cell, y / self.cell
        i, j = math.floor(fx), math.floor(fy)
        tx, ty = fx - i, fy - j
        tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
        a = self._v(i, j) + (self._v(i + 1, j) - self._v(i, j)) * tx
        b = self._v(i, j + 1) + (self._v(i + 1, j + 1) - self._v(i, j + 1)) * tx
        return a + (b - a) * ty


def fbm(ns, x, y):
    return sum(n.at(x, y) * w for n, w in ns) / sum(w for _, w in ns)


# ================================================================ папір екрана
def paper(name):
    w, h = SIZE[name]
    seed = NAMES.index(name) * 97 + 11
    rnd = random.Random(seed)
    img = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    px = img.load()
    big = [(Noise(seed, 48), 3), (Noise(seed + 1, 17), 2), (Noise(seed + 2, 6), 1)]
    edge_n = Noise(seed + 5, 5)
    edge_n2 = Noise(seed + 6, 2)

    base = {'torn': (226, 212, 176), 'bark': (232, 226, 210), 'letter': (236, 224, 192), 'notebook': (232, 230, 216),
            'drawing': (218, 210, 190), 'map': (214, 186, 136)}[name]
    age = {'torn': (176, 148, 98), 'bark': (150, 128, 100), 'letter': (196, 168, 116), 'notebook': (200, 188, 150),
           'drawing': (170, 160, 140), 'map': (150, 104, 58)}[name]

    def inside(x, y):
        """Контур аркуша: рвані, скручені чи рівні краї."""
        if name == 'torn':
            right = w - 4 - edge_n.at(0, y) * 9 - edge_n2.at(0, y) * 3
            top = 2 + edge_n.at(x, 300) * 2
            return 3 <= x < right and top <= y < h - 3 - (6 if x > w * .6 and y > h - 22 and (x - w * .6) > (h - y) * 1.3 else 0)
        if name == 'bark':
            top = 6 + edge_n.at(x, 0) * 10 + edge_n2.at(x, 0) * 3
            bot = h - 6 - edge_n.at(x, 50) * 10 - edge_n2.at(x, 50) * 3
            left = 3 + edge_n.at(0, y + 80) * 6
            right = w - 3 - edge_n.at(0, y + 160) * 6
            return left <= x < right and top <= y < bot
        if name == 'map':
            # обгорілий правий нижній кут і порвані краї
            if (w - x) + (h - y) < 34 + edge_n.at(x, y) * 14:
                return False
            m = 2 + edge_n2.at(x + y, 0) * 4
            return m <= x < w - m and m <= y < h - m
        if name == 'notebook':
            return 0 <= x < w and 0 <= y < h
        m = 1
        return m <= x < w - m and m <= y < h - m

    mask = [[inside(x, y) for x in range(w)] for y in range(h)]

    def edge_dist(x, y, r=7):
        best = r
        for dy in range(-r, r + 1, 1):
            yy = y + dy
            for dx in range(-r, r + 1, 1):
                if abs(dx) + abs(dy) >= best:
                    continue
                xx = x + dx
                if xx < 0 or yy < 0 or xx >= w or yy >= h or not mask[yy][xx]:
                    best = abs(dx) + abs(dy)
        return best

    for y in range(h):
        for x in range(w):
            if not mask[y][x]:
                continue
            n = fbm(big, x, y)
            c = mix(base, age, max(0, n - .35) * .9)
            d = edge_dist(x, y)
            if d < 7:
                c = mix(c, age, (7 - d) / 7 * .75)
            if d <= 1:
                c = mix(c, (age[0] * .7, age[1] * .6, age[2] * .5), .6)
            f = rnd.random()
            if f < .05:
                c = mix(c, age, .35)
            elif f > .97:
                c = mix(c, (255, 252, 240), .3)
            px[x, y] = c + (255,)

    def dot(x, y, col, a=1.0):
        if 0 <= x < w and 0 <= y < h and mask[y][x]:
            px[x, y] = mix(px[x, y][:3], col, a) + (255,)

    if name == 'torn':
        # пляма від води/брудних пальців і залом
        for k in range(2):
            cx, cy, r = rnd.randint(30, w - 50), rnd.randint(40, h - 40), rnd.randint(14, 22)
            for y in range(cy - r - 2, cy + r + 3):
                for x in range(cx - r - 2, cx + r + 3):
                    d = math.hypot(x - cx, (y - cy) * 1.15)
                    if abs(d - r) < 1.3:
                        dot(x, y, age, .35)
                    elif d < r:
                        dot(x, y, age, .08)
        for x in range(w):
            y = int(h * .46 + math.sin(x * .05) * 2)
            dot(x, y, age, .25)
            dot(x, y + 1, (255, 250, 236), .25)
    if name == 'bark':
        # сочевички берези — темні поперечні рисочки, і темніша підкора на скручених краях
        for k in range(80):
            x0, y0 = rnd.randint(4, w - 20), rnd.randint(8, h - 10)
            ln = rnd.randint(4, 14)
            soft = 26 <= x0 <= w - 26 and 28 <= y0 <= h - 22  # під текстом — бліді, щоб не заважали читати
            col = (40, 34, 30) if rnd.random() < .7 else (110, 96, 84)
            for i in range(ln):
                for t in range(1 if ln < 9 else 2):
                    dot(x0 + i, y0 + t, col, (.75 if t == 0 else .45) * (.35 if soft else 1))
        for y in range(h):
            for x in range(w):
                if not mask[y][x]:
                    continue
                d = edge_dist(x, y, 9)
                if d < 9 and (y < 24 or y > h - 24):
                    px[x, y] = mix(px[x, y][:3], (176, 110, 66), (9 - d) / 9 * .8) + (255,)
        # рядки, видряпані вуглиною, лягатимуть по світлих смугах
    if name == 'letter':
        for yy in (h // 3, 2 * h // 3):
            for x in range(w):
                dot(x, yy - 1, (255, 248, 230), .35)
                dot(x, yy, age, .45)
                dot(x, yy + 1, age, .18)
        # сургучна печатка з дубовим листком
        cx, cy = w // 2, h - 16
        for y in range(cy - 11, cy + 12):
            for x in range(cx - 12, cx + 13):
                d = math.hypot(x - cx, y - cy) + edge_n2.at(x * 3, y * 3) * 2.2
                if d < 10.5:
                    rim = d > 7.5
                    c = (150, 26, 24) if rim else (128, 18, 20)
                    if x - cx + y - cy < -6 and d < 9.5:
                        c = (186, 54, 44)
                    px[x, y] = c + (255,)
        leaf = [(0, -5), (-1, -4), (1, -4), (-2, -3), (2, -3), (-1, -2), (0, -2), (1, -2), (-2, -1), (2, -1), (-1, 0), (0, 0), (1, 0),
                (-2, 1), (2, 1), (-1, 2), (0, 2), (1, 2), (0, 3), (0, 4), (0, 5)]
        for dx, dy in leaf:
            px[cx + dx, cy + dy] = (92, 10, 14, 255)
        for dy in range(-4, 5):
            px[cx, cy + dy] = (200, 70, 58, 255) if dy < 0 else (92, 10, 14, 255)
    if name == 'notebook':
        # лінійки, червоне поле і дірки від дроту записника
        for k in range(22):
            yy = 30 + 10 * k
            if yy >= h - 4:
                break
            for x in range(14, w - 3):
                if mask[yy][x]:
                    px[x, yy] = mix(px[x, yy][:3], (128, 152, 196), .55) + (255,)
        for y in range(2, h - 2):
            px[27, y] = mix(px[27, y][:3], (196, 92, 88), .6) + (255,)
        for k in range(0, h // 14):
            cy = 8 + k * 14
            for y in range(cy - 2, cy + 3):
                for x in range(4, 10):
                    if math.hypot(x - 6.5, y - cy) < 2.6:
                        px[x, y] = (0, 0, 0, 0)
                    elif math.hypot(x - 6.5, y - cy) < 3.4:
                        dot(x, y, age, .5)
        # правий край вирваний із записника
        for y in range(h):
            cut = w - 1 - int(edge_n.at(0, y) * 3)
            for x in range(cut, w):
                px[x, y] = (0, 0, 0, 0)
    if name == 'drawing':
        # смуги вуглини по краях — сліди пальців
        for k in range(6):
            x0, y0 = rnd.choice((rnd.randint(4, 30), rnd.randint(w - 34, w - 6))), rnd.randint(10, h - 10)
            for i in range(30):
                for t in range(-2, 3):
                    dot(x0 + int(i * .3) + t, y0 + i, (60, 56, 52), .07)
    if name == 'map':
        # хрест згинів і обвуглений край
        for x in range(w):
            dot(x, h // 2, age, .5)
            dot(x, h // 2 + 1, (240, 214, 164), .3)
        for y in range(h):
            dot(w // 2, y, age, .5)
            dot(w // 2 + 1, y, (240, 214, 164), .3)
        for y in range(h):
            for x in range(w):
                if not mask[y][x]:
                    continue
                if (w - x) + (h - y) < 48 + edge_n.at(x, y) * 14:
                    k = 1 - ((w - x) + (h - y) - 34) / 28
                    px[x, y] = mix(px[x, y][:3], (40, 22, 12), max(0, min(1, k))) + (255,)
    save(pixelize(img), TEX, 'screens', 'forest_page_%s.png' % name)


# ================================================================ начерки вуглиною / чорнилом
class Pen:
    """Вуглина по-майнкрафтівськи: малюємо в половинній роздільності цілими пікселями, потім збільшуємо вдвічі."""
    K = 2

    def __init__(self, w, h, col, seed):
        self.img = Image.new('RGBA', (w // self.K, h // self.K), (0, 0, 0, 0))
        self.px = self.img.load()
        self.w, self.h = w // self.K, h // self.K
        self.col = col
        self.r = random.Random(seed)

    def dab(self, x, y, a=.85, size=1):
        xx, yy = int(round(x / self.K)), int(round(y / self.K))
        if 0 <= xx < self.w and 0 <= yy < self.h:
            na = 235 if a >= .6 else 150
            if self.px[xx, yy][3] < na:
                self.px[xx, yy] = self.col + (na,)

    def line(self, x0, y0, x1, y1, a=.85, size=1, wobble=0):
        n = max(1, int(math.hypot(x1 - x0, y1 - y0) * 1.6))
        ox = oy = 0
        for i in range(n + 1):
            t = i / n
            ox += (self.r.random() - .5) * wobble
            oy += (self.r.random() - .5) * wobble
            ox *= .8
            oy *= .8
            self.dab(x0 + (x1 - x0) * t + ox, y0 + (y1 - y0) * t + oy, a, size)

    def poly(self, pts, a=.85, size=1, closed=False):
        for i in range(len(pts) - (0 if closed else 1)):
            x0, y0 = pts[i]
            x1, y1 = pts[(i + 1) % len(pts)]
            self.line(x0, y0, x1, y1, a, size)

    def circle(self, cx, cy, r, a=.85, size=1, start=0, end=math.tau, ry=None):
        ry = r if ry is None else ry
        steps = max(12, int(r * 5))
        pts = [(cx + math.cos(start + (end - start) * i / steps) * r, cy + math.sin(start + (end - start) * i / steps) * ry)
               for i in range(steps + 1)]
        self.poly(pts, a, size)

    def dots(self, pts, gap=4, a=.8):
        acc = 0
        for i in range(len(pts) - 1):
            x0, y0 = pts[i]
            x1, y1 = pts[i + 1]
            n = max(1, int(math.hypot(x1 - x0, y1 - y0)))
            for k in range(n):
                acc += 1
                if acc % gap < 2:
                    self.dab(x0 + (x1 - x0) * k / n, y0 + (y1 - y0) * k / n, a, 1)

    def scribble(self, x, y, w, a=.55):
        """Нерозбірливий підпис під малюнком — короткі риски, як «слова» в книжці Minecraft."""
        cx = x
        while cx < x + w:
            seg = self.r.randint(4, 9)
            self.line(cx, y, cx + seg, y, a)
            cx += seg + 4

    def save(self, name):
        save(self.img.resize((self.w * self.K, self.h * self.K), Image.NEAREST), TEX, 'screens', 'forest_sketch_%s.png' % name)


def bez(p0, p1, p2, n=16):
    return [((1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0], (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1])
            for t in (i / n for i in range(n + 1))]


def sketch_signs():
    p = Pen(160, 96, (36, 32, 30), 41)
    # 1) колесо з шістьма спицями
    cx, cy = 28, 38
    p.circle(cx, cy, 17, size=2)
    p.circle(cx, cy, 3)
    for k in range(6):
        a = k * math.pi / 3 + .2
        p.line(cx + math.cos(a) * 3, cy + math.sin(a) * 3, cx + math.cos(a) * 16, cy + math.sin(a) * 16)
    p.line(cx, cy - 18, cx, cy - 26, .6)  # мотузка, на якій висить
    p.scribble(10, 66, 36)
    # 2) перехрещені гілки з вузлом
    cx = 80
    p.line(cx - 15, cy - 16, cx + 15, cy + 16, size=2)
    p.line(cx + 15, cy - 16, cx - 15, cy + 16, size=2)
    for s in (-1, 1):
        for k in (6, 11):
            p.line(cx + s * k, cy - k * 1.05, cx + s * k + s * 5, cy - k * 1.05 - 4, .7)
    p.circle(cx, cy, 4, size=2)
    p.line(cx, cy - 18, cx, cy - 26, .6)
    p.scribble(62, 66, 36)
    # 3) трилисник із вузлом
    cx = 132
    for k in range(3):
        a = -math.pi / 2 + k * math.tau / 3
        p.circle(cx + math.cos(a) * 8, cy + math.sin(a) * 8, 7)
    p.circle(cx, cy, 2.5, size=2)
    p.line(cx, cy + 3, cx + 2, cy + 20, size=1)
    p.line(cx, cy - 16, cx, cy - 26, .6)
    p.scribble(114, 66, 36)
    p.line(6, 84, 154, 84, .25)
    p.save('signs')


def sketch_child():
    p = Pen(160, 96, (34, 30, 28), 77)
    # земля і хатинка
    p.poly([(4, 84), (40, 82), (80, 85), (120, 82), (156, 84)], .7)
    p.poly([(16, 82), (16, 62), (44, 62), (44, 82)], size=1)
    p.poly([(12, 63), (30, 48), (48, 63)], size=2)
    p.poly([(26, 82), (26, 72), (33, 72), (33, 82)], .7)
    p.poly([(35, 66), (41, 66), (41, 71), (35, 71)], closed=True, a=.7)
    # високий дід-пеньок, вищий за хату
    bx = 92
    p.poly([(bx - 9, 84), (bx - 8, 40), (bx - 6, 24), (bx, 18), (bx + 6, 24), (bx + 8, 40), (bx + 9, 84)], size=2)
    p.circle(bx - 3, 30, 1.5, size=2)
    p.circle(bx + 3, 30, 1.5, size=2)
    for k in range(3):  # борода з моху
        x = bx - 4 + k * 4
        p.line(x, 36, x + (k - 1) * 2, 54, .7)
    for s in (-1, 1):  # руки-гілки
        p.poly(bez((bx + s * 8, 44), (bx + s * 20, 40), (bx + s * 26, 28)), size=1)
        p.line(bx + s * 22, 34, bx + s * 28, 36, .7)
    p.poly([(bx - 10, 16), (bx - 6, 8), (bx - 2, 15), (bx + 2, 6), (bx + 6, 14), (bx + 10, 9), (bx + 10, 18)], .8)  # корона з гілок
    # ягоди в долоні і сонце
    for k in range(3):
        p.circle(bx + 27 + k * 2, 26 - (k % 2) * 2, 1.2)
    p.circle(140, 16, 7)
    for k in range(8):
        a = k * math.tau / 8
        p.line(140 + math.cos(a) * 9, 16 + math.sin(a) * 9, 140 + math.cos(a) * 13, 16 + math.sin(a) * 13, .7)
    # дерева
    for x in (60, 128):
        p.poly([(x - 6, 82), (x, 58), (x + 6, 82)], .8)
        p.line(x, 82, x, 86, .8)
    p.save('child')


def tree_mark(p, x, y, s=1.0, a=.75):
    p.poly([(x - 4 * s, y + 4 * s), (x, y - 5 * s), (x + 4 * s, y + 4 * s)], a)


def sketch_trail(name, loop):
    p = Pen(160, 96, (70, 40, 20), 120 + loop)
    rnd = random.Random(5 + loop)
    for k in range(26):
        x, y = rnd.randint(8, 152), rnd.randint(8, 88)
        if loop and math.hypot(x - 80, (y - 48) * 1.5) < 44:
            continue
        tree_mark(p, x, y, .9)
    if loop:
        # стежка, що завертає в кільце: та сама береза з ліхтарем тричі
        pts = [(8, 88), (30, 74), (48, 62)] + [(80 + math.cos(a) * 34, 48 + math.sin(a) * 22) for a in
                                                 [math.pi * .9 + i * math.tau / 30 for i in range(31)]]
        p.dots(pts, 4, .9)
        for a in (math.pi * 1.4, math.pi * 2.1, math.pi * 2.75):
            bx, by = 80 + math.cos(a) * 34, 48 + math.sin(a) * 22
            p.line(bx, by - 8, bx, by + 2, size=1)
            p.line(bx, by - 6, bx + 4, by - 8, .8)
            p.circle(bx + 4, by - 5, 1.6)
        p.col = (150, 30, 24)
        p.line(70, 40, 90, 56, size=2)
        p.line(90, 40, 70, 56, size=2)
        p.col = (70, 40, 20)
        p.scribble(100, 84, 50)
    else:
        pts = bez((8, 80), (60, 70), (78, 48)) + bez((78, 48), (100, 26), (150, 22))[1:]
        p.dots(pts, 4, .9)
        for i in range(60):  # озерце
            a = i * math.tau / 60
            r = 13 + math.sin(a * 3) * 2
            p.dab(40 + math.cos(a) * r, 30 + math.sin(a) * r * .6, .8)
        for k in range(4):
            p.line(32 + k * 4, 30, 36 + k * 4, 30, .4)
        p.col = (150, 30, 24)
        p.line(146, 16, 154, 26, size=2)
        p.line(154, 16, 146, 26, size=2)
        p.col = (70, 40, 20)
    # роза вітрів
    p.line(146, 60, 146, 80, .8)
    p.line(136, 70, 156, 70, .6)
    p.poly([(143, 64), (146, 58), (149, 64)], .9)
    p.save(name)


# ================================================================ блок на землі (16×16, вид згори) і значки
def ground(name):
    rnd = random.Random(NAMES.index(name) * 13 + 3)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    base = {'torn': (222, 208, 170), 'bark': (230, 224, 210), 'letter': (232, 220, 186), 'notebook': (228, 228, 214),
            'drawing': (214, 206, 186), 'map': (206, 176, 124)}[name]
    dark = {'torn': (168, 140, 92), 'bark': (150, 120, 92), 'letter': (186, 158, 110), 'notebook': (176, 170, 150),
            'drawing': (160, 150, 130), 'map': (140, 96, 52)}[name]
    rows = {'torn': (2, 13, 3, 13), 'bark': (4, 12, 1, 15), 'letter': (4, 12, 2, 14), 'notebook': (2, 14, 3, 12),
            'drawing': (2, 14, 2, 14), 'map': (2, 14, 1, 15)}[name]
    y0, y1, x0, x1 = rows
    for y in range(y0, y1):
        for x in range(x0, x1):
            if name == 'torn' and x >= x1 - 1 - (y * 7 % 3):
                continue
            if name == 'map' and x + y > 25:
                continue
            c = base
            if x in (x0, x1 - 1) or y in (y0, y1 - 1):
                c = mix(base, dark, .6)
            if rnd.random() < .12:
                c = mix(c, dark, .3)
            px[x, y] = c + (255,)
    ink = {'torn': (70, 52, 36), 'bark': (40, 34, 30), 'letter': (40, 46, 80), 'notebook': (70, 70, 110), 'drawing': (40, 36, 34),
           'map': (90, 52, 24)}[name]
    if name in ('torn', 'notebook'):
        for y in range(y0 + 2, y1 - 1, 2):
            for x in range(x0 + 1, x1 - 2):
                if rnd.random() < .7 and px[x, y][3]:
                    px[x, y] = mix(px[x, y][:3], ink, .55) + (255,)
        if name == 'notebook':
            for y in range(y0, y1):
                px[x0 + 1, y] = (190, 96, 90, 255)
    if name == 'bark':
        for k in range(9):
            x, y = rnd.randint(x0 + 1, x1 - 4), rnd.randint(y0 + 1, y1 - 2)
            for i in range(rnd.randint(2, 3)):
                px[x + i, y] = (46, 40, 36, 255)
        for x in range(x0, x1):
            px[x, y0] = (172, 110, 70, 255)
            px[x, y1 - 1] = (172, 110, 70, 255)
    if name == 'letter':
        for i in range(x1 - x0):
            y = y0 + int(i * (y1 - y0) / (x1 - x0) / 2)
            if px[x0 + i, y][3]:
                px[x0 + i, y] = mix(px[x0 + i, y][:3], dark, .5) + (255,)
            y = y0 + int((x1 - x0 - 1 - i) * (y1 - y0) / (x1 - x0) / 2)
            if px[x0 + i, y][3]:
                px[x0 + i, y] = mix(px[x0 + i, y][:3], dark, .5) + (255,)
        for (dx, dy) in ((0, 0), (1, 0), (0, 1), (1, 1), (-1, 0), (2, 1), (0, -1), (1, 2)):
            px[7 + dx, 8 + dy] = (150, 24, 24, 255)
        px[7, 8] = (190, 60, 50, 255)
    if name == 'drawing':
        for (x, y) in ((6, 4), (6, 5), (6, 6), (6, 7), (6, 8), (6, 9), (6, 10), (6, 11), (9, 4), (9, 5), (9, 6), (9, 7), (9, 8), (9, 9),
                       (9, 10), (9, 11), (7, 3), (8, 3), (7, 6), (8, 8), (5, 7), (4, 6), (10, 7), (11, 6), (5, 12), (10, 12)):
            px[x, y] = ink + (255,)
    if name == 'map':
        for (x, y) in ((3, 12), (4, 11), (6, 10), (7, 8), (8, 7), (10, 6), (11, 4)):
            px[x, y] = ink + (255,)
        for (x, y) in ((11, 3), (13, 3), (12, 4), (11, 5), (13, 5)):
            px[x, y] = (160, 30, 24, 255)
        px[8, 2] = px[7, 3] = px[9, 3] = (60, 90, 40, 255)
    save(img, TEX, 'block', 'forest_page_%s.png' % name)
    # значок предмета: той самий аркуш, трохи повернутий, з темним контуром
    icon = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    rot = img.rotate(-12 if NAMES.index(name) % 2 else 10, resample=Image.NEAREST, center=(7.5, 7.5))
    ip, rp = icon.load(), rot.load()
    for y in range(16):
        for x in range(16):
            if rp[x, y][3]:
                ip[x, y] = rp[x, y]
            elif any(0 <= x + dx < 16 and 0 <= y + dy < 16 and rp[x + dx, y + dy][3] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                ip[x, y] = mix(dark, (30, 20, 12), .5) + (255,)
    save(icon, TEX, 'item', 'forest_page_%s.png' % name)


def glow():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 255))
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5) / 7.5
            k = max(0, 1 - d) ** 1.6
            px[x, y] = (clamp(255 * k), clamp(240 * k), clamp(190 * k), 255)
    save(img, TEX, 'entities', 'tree_face_glow.png')


# ================================================================ моделі й стани блоку
def models():
    import json
    bm = os.path.join(ROOT, 'models', 'block')
    im = os.path.join(ROOT, 'models', 'item')
    shapes = {'torn': ([3, 0.02, 2], [13, 0.12, 14]), 'bark': ([1, 0.02, 3], [15, 0.4, 13]), 'letter': ([2, 0.02, 3], [14, 0.3, 13]),
              'notebook': ([3, 0.02, 2], [13, 0.12, 14]), 'drawing': ([2, 0.02, 2], [14, 0.12, 14]), 'map': ([1, 0.02, 2], [15, 0.12, 14])}
    for name in NAMES:
        frm, to = shapes[name]
        for tilt in (False, True):
            for weight in (False, True):
                el = [{'from': frm, 'to': to, 'shade': False,
                       'faces': {'up': {'uv': [frm[0], frm[2], to[0], to[2]], 'texture': '#page'},
                                 'down': {'uv': [frm[0], frm[2], to[0], to[2]], 'texture': '#page'}}}]
                if tilt:
                    el[0]['rotation'] = {'angle': 22.5, 'axis': 'y', 'origin': [8, 0, 8]}
                if weight:
                    # камінчик, що притискає аркуш від вітру
                    el.append({'from': [9, 0.1, 9], 'to': [12, 1.6, 11.5],
                               'faces': {f: {'uv': [2, 2, 5, 4], 'texture': '#stone'} for f in ('north', 'south', 'east', 'west', 'up')}})
                    el.append({'from': [9.5, 1.6, 9.5], 'to': [11.5, 2.2, 11],
                               'faces': {f: {'uv': [6, 6, 8, 7], 'texture': '#stone'} for f in ('north', 'south', 'east', 'west', 'up')}})
                mdl = {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'render_type': 'minecraft:cutout',
                       'textures': {'page': 'mythology_olenchik:block/forest_page_%s' % name, 'stone': 'minecraft:block/cobblestone',
                                    'particle': 'mythology_olenchik:block/forest_page_%s' % name},
                       'elements': el}
                fn = 'forest_page_%s%s%s.json' % (name, '_tilt' if tilt else '', '_weight' if weight else '')
                with open(os.path.join(bm, fn), 'w', encoding='utf-8') as f:
                    json.dump(mdl, f, indent=1)
    variants = {}
    for i, name in enumerate(NAMES):
        for tilt in (False, True):
            for weight in (False, True):
                for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
                    key = 'facing=%s,kind=%d,tilt=%s,weight=%s' % (d, i, str(tilt).lower(), str(weight).lower())
                    variants[key] = {'model': 'mythology_olenchik:block/forest_page_%s%s%s' % (name, '_tilt' if tilt else '',
                                                                                             '_weight' if weight else ''), 'y': y}
    with open(os.path.join(ROOT, 'blockstates', 'forest_page.json'), 'w', encoding='utf-8') as f:
        json.dump({'variants': variants}, f, indent=1)
    for name in NAMES:
        with open(os.path.join(im, 'forest_page_%s.json' % name), 'w', encoding='utf-8') as f:
            json.dump({'parent': 'item/generated', 'textures': {'layer0': 'mythology_olenchik:item/forest_page_%s' % name}}, f, indent=1)
    with open(os.path.join(im, 'forest_page.json'), 'w', encoding='utf-8') as f:
        json.dump({'parent': 'item/generated', 'textures': {'layer0': 'mythology_olenchik:item/forest_page_torn'},
                   'overrides': [{'predicate': {'custom_model_data': i + 1}, 'model': 'mythology_olenchik:item/forest_page_%s' % n}
                                 for i, n in enumerate(NAMES)]}, f, indent=1)
    print('models + blockstate written')


def run():
    for n in NAMES:
        paper(n)
        ground(n)
    sketch_signs()
    sketch_child()
    sketch_trail('lost', True)
    sketch_trail('trail', False)
    glow()
    models()


if __name__ == '__main__':
    run()


# ================================================================ сліди (вдавлені в землю відбитки)
def _print(mask_fn, seed, name, crumbs=7, deep=None):
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = img.load()
    m = [[mask_fn(x, y) for x in range(16)] for y in range(16)]
    inside = lambda x, y: 0 <= x < 16 and 0 <= y < 16 and m[y][x]
    for y in range(16):
        for x in range(16):
            if not m[y][x]:
                continue
            c = (78, 58, 40)
            if deep and deep(x, y):
                c = (60, 44, 30)
            if not inside(x, y - 1):
                c = (44, 32, 21)  # тінь під верхнім краєм вм'ятини
            elif not inside(x, y + 1):
                c = (118, 92, 62)  # освітлений нижній край
            if rnd.random() < .04:
                c = mix(c, (40, 28, 18), .35)
            px[x, y] = c + (255,)
    # вичавлена земля по краю й грудочки довкола
    for y in range(16):
        for x in range(16):
            if m[y][x]:
                continue
            near = sum(inside(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if near and rnd.random() < .08:
                px[x, y] = ((128, 100, 68) if rnd.random() < .6 else (92, 70, 48)) + (255,)
    for k in range(crumbs):
        x, y = rnd.randint(0, 15), rnd.randint(0, 15)
        if not px[x, y][3]:
            px[x, y] = ((112, 88, 60) if rnd.random() < .5 else (78, 60, 40)) + (255,)
    save(img, TEX, 'block', name + '.png')
    return img


def tracks():
    import json

    # Слід ноги моба: квадратний, як низ ноги в Minecraft. Лісовик у людській подобі ходить у личаках —
    # усередині відбитка видно плетіння (шашечки), п'ята трохи глибша.
    FOOT = ["................",
            "................",
            "................",
            "......#####.....",
            "......#####.....",
            "......#####.....",
            "......#####.....",
            "......#####.....",
            "......#####.....",
            "......#####.....",
            "......#####.....",
            "................",
            "................",
            "................",
            "................",
            "................"]

    def foot(x, y):
        return FOOT[y][x] == '#'

    _print(foot, 31, 'forest_tracks', deep=lambda x, y: y >= 9 or (x + y) % 2 == 0 and 4 <= y <= 7, crumbs=2)

    # Велетень: квадратна лапа-пень і три пальці-корені блоками.
    GIANT = ["................",
             "..##...##...##..",
             "..##...##...##..",
             "..##...##...##..",
             "..###..##..###..",
             "...##..##..##...",
             "...##########...",
             "..############..",
             "..############..",
             "..############..",
             "..############..",
             "..############..",
             "...##########...",
             "....########....",
             "................",
             "................"]

    def root_foot(x, y):
        return GIANT[y][x] == '#'

    _print(root_foot, 57, 'giant_tracks', crumbs=4, deep=lambda x, y: y >= 11 or y <= 2)
    bm = os.path.join(ROOT, 'models', 'block')
    for name in ('forest_tracks', 'giant_tracks'):
        for mirror in (False, True):
            u0, u1 = (16, 0) if mirror else (0, 16)
            mdl = {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'render_type': 'minecraft:cutout',
                   'textures': {'print': 'mythology_olenchik:block/' + name, 'particle': 'minecraft:block/mud'},
                   'elements': [{'from': [0, 0.03, 0], 'to': [16, 0.06, 16], 'shade': False,
                                 'faces': {'up': {'uv': [u0, 0, u1, 16], 'texture': '#print'}}}]}
            with open(os.path.join(bm, name + ('_left' if mirror else '') + '.json'), 'w', encoding='utf-8') as f:
                json.dump(mdl, f, indent=1)
        variants = {}
        for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
            for left in (False, True):
                variants['facing=%s,left=%s' % (d, str(left).lower())] = {
                    'model': 'mythology_olenchik:block/' + name + ('_left' if left else ''), 'y': y}
        with open(os.path.join(ROOT, 'blockstates', name + '.json'), 'w', encoding='utf-8') as f:
            json.dump({'variants': variants}, f, indent=1)
    print('tracks written')
