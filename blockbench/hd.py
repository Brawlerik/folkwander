"""
Спільне для генераторів істот (mill_gen.py, witch_gen.py): кістки й кубики, розкладка box-UV, детальні текстури
(S текселів на одиницю моделі — Minecraft бере UV в одиницях, тож картинка вдвічі більша просто стає вдвічі
детальнішою; користувач обрав 2× — чіткий піксель-арт у дусі Minecraft, не «реалістично»), Java-шари для HierarchicalModel і справжній рендер із текстурами (z-буфер), щоб бачити, що вийшло.
"""
import math
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter

S = 2  # текселів на одиницю моделі (2× ваніли — обрано користувачем; 4× виглядало надто реалістично)


# ---------------------------------------------------------------- кістки
class M:
    def __init__(self):
        self.B = []

    def bone(self, name, parent, pivot, rot=(0, 0, 0), form=None):
        b = dict(name=name, parent=parent, pivot=tuple(float(v) for v in pivot), rot=tuple(float(v) for v in rot), form=form, cubes=[])
        self.B.append(b)
        return b

    def cube(self, b, name, x, y, z, w, h, d, mat, inflate=0.0, **flags):
        b['cubes'].append(dict(name=name, o=(x, y, z), s=(w, h, d), mat=mat, inflate=inflate, flags=flags))

    def get(self, name):
        for b in self.B:
            if b['name'] == name:
                return b
        raise KeyError(name)


def rgb(h):
    if isinstance(h, tuple):
        return h
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


# ---------------------------------------------------------------- UV
def pack(bones, TW, TH):
    """Box-UV кожного кубика в текстурі TW×TH одиниць (полицями, з проміжком в одиницю)."""
    items = []
    for b in bones:
        for c in b['cubes']:
            w, h, d = (int(math.ceil(s - 1e-6)) for s in c['s'])
            items.append((c, 2 * (d + w) + 1, d + h + 1))
    items.sort(key=lambda t: (-t[2], -t[1]))
    x = y = row = 0
    for c, w, h in items:
        if x + w > TW:
            x, y, row = 0, y + row, 0
        c['uv'] = (x, y)
        x += w
        row = max(row, h)
    assert y + row <= TH, 'текстура замала: %d > %d' % (y + row, TH)


def regions(c):
    """Грані кубика в одиницях (як рахує сам Minecraft: дробові розміри дають дробові UV)."""
    u, v = c['uv']
    w, h, d = c['s']
    return dict(top=(u + d, v, w, d), bottom=(u + d + w, v, w, d), west=(u, v + d, d, h), north=(u + d, v + d, w, h), east=(u + d + w, v + d, d, h),
                south=(u + 2 * d + w, v + d, w, h))


def px_rect(r):
    x0, y0 = int(round(r[0] * S)), int(round(r[1] * S))
    x1, y1 = int(round((r[0] + r[2]) * S)), int(round((r[1] + r[3]) * S))
    return x0, y0, x1 - x0, y1 - y0


# ---------------------------------------------------------------- шум
def lowfreq(rnd, w, h, cell=6):
    """Плавний шум -1..1 розміром h×w."""
    gw, gh = max(2, w // cell + 2), max(2, h // cell + 2)
    g = np.array([[rnd.uniform(-1, 1) for _ in range(gw)] for _ in range(gh)], dtype=np.float32)
    im = Image.fromarray(((g + 1) * 127.5).astype(np.uint8)).resize((w + cell * 2, h + cell * 2), Image.BICUBIC)
    a = np.asarray(im, dtype=np.float32)[cell:cell + h, cell:cell + w] / 127.5 - 1
    return a


def fine(rnd, w, h):
    return np.array([[rnd.uniform(-1, 1) for _ in range(w)] for _ in range(h)], dtype=np.float32)


def clamp(a):
    return np.clip(a, 0, 255)


# ---------------------------------------------------------------- матеріали
def mat_of(pal, m):
    """Запис палітри: '#hex' або dict(base=, kind=, acc=, ...)."""
    e = pal.get(m, '#ff00ff')
    if isinstance(e, str):
        return dict(base=rgb(e), kind='plain')
    if isinstance(e, tuple):
        d = dict(base=rgb(e[0]), kind=e[1] if len(e) > 1 else 'plain')
        if len(e) > 2:
            d['acc'] = rgb(e[2])
        if len(e) > 3:
            d['acc2'] = rgb(e[3])
        return d
    d = dict(e)
    d['base'] = rgb(d['base'])
    for k in ('acc', 'acc2', 'tip'):
        if k in d:
            d[k] = rgb(d[k])
    return d


def paint_face(rnd, face, w, h, m, cube):
    """Одна грань w×h текселів: RGBA-масив."""
    base = np.array(m['base'], dtype=np.float32)
    kind = m['kind']
    side = face not in ('top', 'bottom')
    A = np.ones((h, w), dtype=np.float32)
    k = 1 + 0.07 * lowfreq(rnd, w, h) + 0.035 * fine(rnd, w, h)
    ys = (np.arange(h, dtype=np.float32)[:, None] + 0.5) / max(h, 1)
    xs = (np.arange(w, dtype=np.float32)[None, :] + 0.5) / max(w, 1)
    col = np.empty((h, w, 3), dtype=np.float32)
    col[:] = base
    acc = np.array(m.get('acc', m['base']), dtype=np.float32)
    acc2 = np.array(m.get('acc2', m.get('acc', m['base'])), dtype=np.float32)

    if kind in ('fur', 'hair', 'straw', 'shag'):
        # пасма: кожна смуга шириною 1–2 тексели має свій тон і довжину; кінчики світліші
        streak = np.zeros((h, w), dtype=np.float32)
        x = 0
        while x < w:
            sw = rnd.choice([1, 1, 2, 2, 3]) if kind != 'straw' else rnd.choice([1, 1, 2])
            tone = rnd.uniform(-0.16, 0.12) if kind != 'straw' else rnd.uniform(-0.2, 0.15)
            streak[:, x:x + sw] = tone
            # поперечна тінь між пасмами
            if x > 0:
                streak[:, x] -= 0.07
            x += sw
        wave = 0.05 * np.sin(ys * (9 if kind == 'hair' else 5) * math.pi + xs * 3) if side else 0
        k = k + streak + wave
        if side and kind in ('fur', 'shag', 'straw'):
            k = k + 0.12 * (ys < 0.18) * (kind == 'straw')
        if not side:
            # згори — вихори
            k = k + 0.08 * np.sin((xs * 7 + ys * 5) * math.pi)
        if 'tip' in m and side:
            tip = np.array(m['tip'], dtype=np.float32)
            t = np.clip((ys - 0.55) / 0.45, 0, 1)[..., None] if kind != 'straw' else np.clip((0.3 - ys) / 0.3, 0, 1)[..., None]
            col = col * (1 - t * 0.6) + tip * t * 0.6
    elif kind in ('cloth', 'patches', 'stripes', 'embroidery', 'polka', 'flowers', 'check', 'trim'):
        # полотно: ледь видне переплетення й складки (на бічних гранях — вертикальні)
        weave = ((np.arange(w)[None, :] + np.arange(h)[:, None]) % 2) * 0.03 - 0.015
        k = k + weave
        if side and w >= 6:
            folds = 0.06 * np.sin(xs * math.pi * max(1, w // 7) * 2 + rnd.uniform(0, 6))
            k = k + folds * (0.4 + 0.6 * ys)
        if kind == 'stripes' and side:
            per = m.get('per', 3) * S // 2 + 2
            mask = (np.arange(h)[:, None] % per) < max(1, per // 3)
            col = np.where(mask[..., None], acc, col)
        if kind == 'check':
            per = 3 * S // 2 + 2
            mx = (np.arange(w)[None, :] // per) % 2
            my = (np.arange(h)[:, None] // per) % 2
            col = col * (1 - 0.35 * ((mx + my) % 2)[..., None]) + acc * 0.35 * ((mx + my) % 2)[..., None]
        if kind == 'polka':
            per = 2 * S
            yy, xx = np.mgrid[0:h, 0:w]
            cx = (xx + (yy // per % 2) * per // 2) % per - per / 2
            cy = yy % per - per / 2
            dot = (cx * cx + cy * cy) <= (S * 0.45) ** 2
            col = np.where(dot[..., None], acc, col)
        if kind == 'flowers':
            for _ in range(max(1, w * h // (S * S * 5))):
                fx, fy = rnd.randrange(w), rnd.randrange(h)
                petal = acc if rnd.random() < 0.6 else acc2
                for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                    xx, yy = fx + dx, fy + dy
                    if 0 <= xx < w and 0 <= yy < h:
                        col[yy, xx] = (255, 230, 120) if (dx, dy) == (0, 0) else petal
        if kind == 'embroidery' and side:
            # вишивка хрестиком: смуга ромбів унизу (і на рукавах — на краю)
            band = int(S * 1.6)
            y0 = h - band - S // 2
            if y0 > 0:
                for yy in range(band):
                    for xx in range(w):
                        dxm = abs((xx % (band + 1)) - band // 2)
                        dym = abs(yy - band // 2)
                        if dxm + dym == band // 2 or (dxm + dym < band // 4 and (xx + yy) % 2 == 0):
                            col[y0 + yy, xx] = acc
                        elif dxm + dym == band // 2 - 1 and (xx + yy) % 2 == 0:
                            col[y0 + yy, xx] = acc2
        if kind == 'trim' and side:
            # оторочка по низу
            t0 = h - S
            col[t0:, :] = acc
            col[t0 - 1:t0, ::2] = acc2
        if kind == 'patches' and w >= 2 * S and h >= 2 * S:
            for _ in range(max(1, (w * h) // (S * S * 14))):
                pw, ph = rnd.randint(S + 2, max(S + 2, min(3 * S, w - 1))), rnd.randint(S + 2, max(S + 2, min(3 * S, h - 1)))
                if pw >= w or ph >= h:
                    continue
                x0, y0 = rnd.randint(0, w - pw), rnd.randint(0, h - ph)
                pc = base * rnd.choice([0.7, 1.25, 0.85]) * 0.6 + np.array(rnd.choice([(110, 100, 90), (80, 70, 60), (140, 120, 90)]), dtype=np.float32) * 0.4
                col[y0:y0 + ph, x0:x0 + pw] = pc
                # шов стібками
                for xx in range(x0, x0 + pw):
                    if (xx - x0) % 3 == 0:
                        col[y0, xx] = pc * 0.55
                        col[y0 + ph - 1, xx] = pc * 0.55
                for yy in range(y0, y0 + ph):
                    if (yy - y0) % 3 == 0:
                        col[yy, x0] = pc * 0.55
                        col[yy, x0 + pw - 1] = pc * 0.55
    elif kind == 'wood':
        grain = np.sin((xs * w * 0.9 + 2.5 * lowfreq(rnd, w, h, 4)) * 1.7) * 0.08
        k = k + grain
        if side and rnd.random() < 0.5 and w > 3 and h > 6:
            ky, kx = rnd.randrange(2, h - 2), rnd.randrange(1, w - 1)
            k[max(0, ky - 1):ky + 2, max(0, kx - 1):kx + 2] -= 0.2
    elif kind == 'leather':
        crease = np.zeros((h, w), dtype=np.float32)
        if side:
            for _ in range(max(1, h // (S * 2))):
                yy = rnd.randrange(h)
                crease[yy, :] -= 0.14
                if yy + 1 < h:
                    crease[yy + 1, :] += 0.07
        k = k + crease + 0.12 * (1 - ys) * side - 0.04
        # відблиск
        if side:
            k = k + 0.16 * np.exp(-((xs - 0.3) ** 2) / 0.01) * (0.3 + 0.7 * (1 - ys))
    elif kind == 'garmoshka':
        # чоботи гармошкою: поперечні складки
        per = int(S * 1.5)
        ph = (np.arange(h)[:, None] % per) / per
        k = k + 0.2 * np.sin(ph * 2 * math.pi) * side - 0.02
        k = k + 0.14 * np.exp(-((xs - 0.3) ** 2) / 0.012) * side
    elif kind == 'horn':
        rings = 0.08 * np.sin(ys * h * 1.6) * side
        tip = np.array(m.get('tip', (245, 240, 225)), dtype=np.float32)
        t = (1 - ys)[..., None] if side else 0.5
        col = col * (1 - t) + tip * t
        k = k + rings
    elif kind == 'hoof':
        k = k + 0.18 * np.exp(-((xs - 0.35) ** 2) / 0.015) * side + 0.1 * (1 - ys) * side
        if side and w >= S * 2:
            split = (np.abs(np.arange(w) - w / 2 + 0.5) < S * 0.3)[None, :] & (ys > 0.35)
            k = k - 0.35 * split
    elif kind == 'feather':
        per = max(3, S + 1)
        yy, xx = np.mgrid[0:h, 0:w]
        sc = ((yy + (xx // per % 2) * per // 2) % per) / per
        k = k + 0.14 * (sc < 0.25) - 0.08 * (sc > 0.8)
        col = col * (1 - 0.25 * (sc < 0.25)[..., None]) + np.array(m.get('acc', (60, 70, 110)), dtype=np.float32) * 0.25 * (sc < 0.25)[..., None]
    elif kind == 'clay':
        k = k + 0.1 * (1 - ys) * side + 0.15 * np.exp(-((xs - 0.3) ** 2) / 0.01) * side
        # потеки поливи
        if side:
            for _ in range(max(1, w // S)):
                xx = rnd.randrange(w)
                ln = rnd.randrange(h // 3, max(h // 3 + 1, h - 1))
                col[:ln, xx] = col[:ln, xx] * 0.6 + acc * 0.4
    elif kind == 'metal':
        k = k + 0.3 * np.exp(-((xs - 0.32) ** 2) / 0.008) * side + 0.15 * (1 - ys) * side - 0.05
    elif kind == 'skin':
        warm = np.array(m.get('acc', (220, 110, 100)), dtype=np.float32)
        blot = np.clip(lowfreq(rnd, w, h, 5), 0, 1)[..., None] * 0.12
        col = col * (1 - blot) + warm * blot
        k = k + 0.05 * (1 - ys) * side
    elif kind == 'weave':
        yy, xx = np.mgrid[0:h, 0:w]
        k = k + 0.14 * (((xx // 2) + (yy // 2)) % 2) - 0.07
    elif kind == 'dots':
        for _ in range(max(1, w * h // (S * S * 3))):
            fx, fy = rnd.randrange(w), rnd.randrange(h)
            col[max(0, fy - 1):fy + 2, max(0, fx - 1):fx + 2] = acc

    out = col * k[..., None]
    # запечена тінь: згори світліше, знизу темніше; рамка, щоб грані читалися
    if side:
        out = out * (1.06 - 0.16 * ys)[..., None]
    elif face == 'bottom':
        out = out * 0.82
    else:
        out = out * 1.04
    if w > 2 and h > 2:
        out[0, :] *= 0.93
        out[-1, :] *= 0.86
        out[:, 0] *= 0.92
        out[:, -1] *= 0.92
    rgba = np.concatenate([clamp(out), A[..., None] * 255], axis=-1)
    return rgba


def tatter(rnd, arr, deep=1.6):
    """Обдертий низ: зубчасто прозорий."""
    h, w = arr.shape[:2]
    x = 0
    while x < w:
        sw = rnd.randint(1, S)
        cut = int(rnd.choice([0, 0.4, 0.8, 1.2, deep]) * S)
        if cut > 0:
            arr[max(0, h - cut):, x:x + sw, 3] = 0
        x += sw


def texture(bones, pal, TW, TH, seed, extra=None):
    """Повна текстура; extra(px_img, cube, face, rect) — малює обличчя тощо поверх."""
    img = np.zeros((TH * S, TW * S, 4), dtype=np.float32)
    rnd = random.Random(seed)
    for b in bones:
        for c in b['cubes']:
            m = mat_of(pal, c['mat'])
            for face, r in regions(c).items():
                x0, y0, w, h = px_rect(r)
                if w <= 0 or h <= 0:
                    continue
                arr = paint_face(rnd, face, w, h, m, c)
                fl = c['flags']
                if fl.get('hand') and face not in ('top',):
                    sk = mat_of(pal, fl.get('hand_mat', 'skin'))
                    hh = int(round(fl.get('hand_len', 2) * S)) if face != 'bottom' else h
                    hand = paint_face(rnd, face, w, max(1, hh), dict(sk, kind='skin'), c)
                    arr[h - hh:, :, :] = hand[-hh:] if hh <= h else hand[:h]
                    if fl.get('claws') and face != 'bottom':
                        for xx in range(0, w, max(2, S - 1)):
                            arr[h - S // 2:, xx:xx + 1, :3] = (30, 25, 25)
                if fl.get('cuff') and face not in ('top', 'bottom'):
                    cm = mat_of(pal, fl['cuff'])
                    cy = int(round(fl.get('cuff_at', 0) * S))
                    ch = int(round(fl.get('cuff_h', 1) * S))
                    arr[cy:cy + ch, :, :3] = paint_face(rnd, face, w, ch, cm, c)[..., :3]
                if fl.get('tatter') and face not in ('top', 'bottom') and h > S * 2:
                    tatter(rnd, arr, fl.get('deep', 1.6))
                img[y0:y0 + h, x0:x0 + w] = arr
                if extra:
                    extra(img, c, face, (x0, y0, w, h), rnd)
    return Image.fromarray(img.astype(np.uint8), 'RGBA')


# ---------------------------------------------------------------- малюнки на гранях (у текселях)
class Pen:
    """Малює на грані: координати в одиницях моделі від лівого верхнього кута грані."""

    def __init__(self, img, rect):
        self.img, (self.x0, self.y0, self.w, self.h) = img, rect

    def _p(self, x, y):
        return int(round(self.x0 + x * S)), int(round(self.y0 + y * S))

    def put(self, x, y, c, a=255):
        X, Y = self._p(x, y)
        if self.x0 <= X < self.x0 + self.w and self.y0 <= Y < self.y0 + self.h:
            self.img[Y, X, :3] = rgb(c)
            self.img[Y, X, 3] = a

    def rect(self, x, y, w, h, c, a=255):
        X0, Y0 = self._p(x, y)
        X1, Y1 = self._p(x + w, y + h)
        X0, X1 = max(X0, self.x0), min(X1, self.x0 + self.w)
        Y0, Y1 = max(Y0, self.y0), min(Y1, self.y0 + self.h)
        if X1 > X0 and Y1 > Y0:
            self.img[Y0:Y1, X0:X1, :3] = rgb(c)
            self.img[Y0:Y1, X0:X1, 3] = a

    def tex(self, x, y, c):
        """Один тексель (x, y — у текселях від кута)."""
        X, Y = self.x0 + int(x), self.y0 + int(y)
        if self.x0 <= X < self.x0 + self.w and self.y0 <= Y < self.y0 + self.h:
            self.img[Y, X, :3] = rgb(c)
            self.img[Y, X, 3] = 255

    def ellipse(self, cx, cy, rx, ry, c, a=255):
        for Y in range(self.y0, self.y0 + self.h):
            for X in range(self.x0, self.x0 + self.w):
                u = (X + 0.5 - self.x0) / S - cx
                v = (Y + 0.5 - self.y0) / S - cy
                if (u / rx) ** 2 + (v / ry) ** 2 <= 1:
                    self.img[Y, X, :3] = rgb(c)
                    self.img[Y, X, 3] = a

    def shade(self, x, y, w, h, k):
        X0, Y0 = self._p(x, y)
        X1, Y1 = self._p(x + w, y + h)
        X0, X1 = max(X0, self.x0), min(X1, self.x0 + self.w)
        Y0, Y1 = max(Y0, self.y0), min(Y1, self.y0 + self.h)
        if X1 > X0 and Y1 > Y0:
            self.img[Y0:Y1, X0:X1, :3] = clamp(self.img[Y0:Y1, X0:X1, :3] * k)

    def line(self, x0, y0, x1, y1, c, width=1):
        n = int(max(abs(x1 - x0), abs(y1 - y0)) * S * 2) + 1
        for i in range(n + 1):
            t = i / n
            X, Y = self._p(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t)
            for dx in range(width):
                for dy in range(width):
                    if self.x0 <= X + dx < self.x0 + self.w and self.y0 <= Y + dy < self.y0 + self.h:
                        self.img[Y + dy, X + dx, :3] = rgb(c)
                        self.img[Y + dy, X + dx, 3] = 255

    def eye(self, cx, cy, r, iris, pupil=(18, 14, 14), white=(240, 236, 226), look=(0, 0), lid=None, glow=None):
        """Око піксель-артом: білок прямокутником, райдужка/зіниця цілими текселями, відблиск — один тексель;
        lid — колір верхньої повіки (насуплене)."""
        W = max(2, int(round(2 * r * S)))
        H = max(2, int(round(1.6 * r * S)))
        X0 = int(round(self.x0 + cx * S - W / 2))
        Y0 = int(round(self.y0 + cy * S - H / 2))

        def box(x, y, w, h, c):
            for Y in range(y, y + h):
                for X in range(x, x + w):
                    if self.x0 <= X < self.x0 + self.w and self.y0 <= Y < self.y0 + self.h:
                        self.img[Y, X, :3] = rgb(c)
                        self.img[Y, X, 3] = 255
                        if glow is not None and c is iris:
                            glow.img[Y, X, :3] = rgb(c)
                            glow.img[Y, X, 3] = 255

        box(X0, Y0, W, H, white)
        iw = max(1, int(round(W * 0.55)))
        ih = max(1, min(H, int(round(H * 0.75)) if H > 2 else H))
        ix = X0 + (W - iw) // 2 + int(round(look[0] * max(1, (W - iw) / 2)))
        iy = Y0 + (H - ih) // 2 + int(round(look[1] * max(0, (H - ih) / 2)))
        ix = min(max(ix, X0), X0 + W - iw)
        iy = min(max(iy, Y0), Y0 + H - ih)
        if iw >= 3 and ih >= 2:
            box(ix, iy, iw, ih, iris)
            pw, ph = max(1, iw - 2), max(1, ih - 1)
            box(ix + (iw - pw) // 2, iy + (ih - ph + 1) // 2, pw, ph, pupil)
            box(ix, iy, 1, 1, (255, 255, 255))
        else:  # маленьке око: райдужка й зіниця поруч
            box(ix, iy, iw, ih, pupil)
            if iw >= 2:
                box(ix, iy, 1, ih, iris)
        if lid:
            box(X0, Y0, W, max(1, H // 2 - (0 if H > 3 else 1)) if H > 2 else 1, lid)


# ---------------------------------------------------------------- Java
def f(x):
    s = ('%.4f' % x).rstrip('0').rstrip('.')
    if s in ('-0', ''):
        s = '0'
    return s + 'F'


def java_layer(idx, bones, TW, TH):
    lines = [f'\tpublic static LayerDefinition createBodyLayer{idx}() {{',
             '\t\tMeshDefinition mesh = new MeshDefinition();',
             '\t\tPartDefinition p_root = mesh.getRoot();']
    for b in bones:
        cb = 'CubeListBuilder.create()'
        for c in b['cubes']:
            u, vv = c['uv']
            x, y, z = c['o']
            w, h, d = c['s']
            dfm = f', new CubeDeformation({f(c["inflate"])})' if c['inflate'] else ''
            cb += f'.texOffs({u}, {vv}).addBox({f(x)}, {f(y)}, {f(z)}, {f(w)}, {f(h)}, {f(d)}{dfm})'
        px_, py_, pz_ = b['pivot']
        rx, ry, rz = b['rot']
        parent = 'p_root' if b['parent'] is None else 'p_' + b['parent']
        lines.append(f'\t\tPartDefinition p_{b["name"]} = {parent}.addOrReplaceChild("{b["name"]}", {cb},')
        lines.append(f'\t\t\t\tPartPose.offsetAndRotation({f(px_)}, {f(py_)}, {f(pz_)}, {f(rx)}, {f(ry)}, {f(rz)}));')
    lines.append(f'\t\treturn LayerDefinition.create(mesh, {TW}, {TH});')
    lines.append('\t}')
    return '\n'.join(lines)


# ---------------------------------------------------------------- рендер
def rot_matrix(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


NORMALS = dict(north=(0, 0, -1), south=(0, 0, 1), west=(-1, 0, 0), east=(1, 0, 0), top=(0, -1, 0), bottom=(0, 1, 0))


def face_corners(c):
    x, y, z = c['o']
    w, h, d = c['s']
    g = c['inflate']
    x0, y0, z0, x1, y1, z1 = x - g, y - g, z - g, x + w + g, y + h + g, z + d + g
    return dict(north=((x0, y0, z0), (x1, y0, z0), (x0, y1, z0)), south=((x1, y0, z1), (x0, y0, z1), (x1, y1, z1)),
                west=((x0, y0, z1), (x0, y0, z0), (x0, y1, z1)), east=((x1, y0, z0), (x1, y0, z1), (x1, y1, z0)),
                top=((x0, y0, z1), (x1, y0, z1), (x0, y0, z0)), bottom=((x0, y1, z1), (x1, y1, z1), (x0, y1, z0)))


def render(bones, img, yaw=-35, pitch=18, ppu=8, pose=None, hidden=None, glow=None, outline=True):
    """Ортографічний рендер моделі з текстурою. pose: {кістка: (drx, dry, drz) або dict(rot=, pos=)}; hidden: які кістки сховати."""
    pose = pose or {}
    hidden = hidden or set()
    tex = np.asarray(img.convert('RGBA'), dtype=np.float32)
    gl = np.asarray(glow.convert('RGBA'), dtype=np.float32) if glow is not None else None
    by = {b['name']: b for b in bones}
    mats = {}

    def world(name):
        if name in mats:
            return mats[name]
        b = by[name]
        extra = pose.get(name, (0, 0, 0))
        rot, dpos = (extra.get('rot', (0, 0, 0)), extra.get('pos', (0, 0, 0))) if isinstance(extra, dict) else (extra, (0, 0, 0))
        R = rot_matrix(b['rot'][0] + rot[0], b['rot'][1] + rot[1], b['rot'][2] + rot[2])
        T = np.array(b['pivot'], dtype=float) + np.array(dpos, dtype=float)
        if b['parent'] is None:
            M0 = (np.eye(3), np.zeros(3))
        else:
            M0 = world(b['parent'])
        mats[name] = (M0[0] @ R, M0[0] @ T + M0[1])
        return mats[name]

    def gone(name):
        while name is not None:
            if name in hidden:
                return True
            name = by[name]['parent']
        return False

    V = rot_matrix(math.radians(pitch), 0, 0) @ rot_matrix(0, math.radians(yaw), 0)
    L1 = np.array([0.35, -1.0, -0.6])
    L1 /= np.linalg.norm(L1)
    L2 = np.array([-0.5, -0.4, 0.8])
    L2 /= np.linalg.norm(L2)
    faces = []
    for b in bones:
        if gone(b['name']):
            continue
        R, T = world(b['name'])
        for c in b['cubes']:
            regs = regions(c)
            for fname, (p0, ps, pt) in face_corners(c).items():
                x0, y0, w, h = px_rect(regs[fname])
                if w <= 0 or h <= 0:
                    continue
                P = [V @ (R @ np.array(p) + T) * ppu for p in (p0, ps, pt)]
                es, et = P[1] - P[0], P[2] - P[0]
                n = R @ np.array(NORMALS[fname], dtype=float)
                light = 0.45 + 0.5 * max(0.0, float(n @ L1)) + 0.22 * max(0.0, float(n @ L2))
                faces.append((P[0], es, et, (x0, y0, w, h), min(1.08, light)))
    if not faces:
        return Image.new('RGBA', (8, 8))
    pts = []
    for P0, es, et, _, _ in faces:
        for q in (P0, P0 + es, P0 + et, P0 + es + et):
            pts.append(q)
    pts = np.array(pts)
    mnx, mny = pts[:, 0].min() - 4, pts[:, 1].min() - 4
    W = int(pts[:, 0].max() - mnx + 5)
    H = int(pts[:, 1].max() - mny + 5)
    zb = np.full((H, W), np.inf)
    out = np.zeros((H, W, 4), dtype=np.float32)
    for P0, es, et, (tx, ty, tw, th), light in faces:
        q = [P0, P0 + es, P0 + et, P0 + es + et]
        qx = [p[0] - mnx for p in q]
        qy = [p[1] - mny for p in q]
        X0, X1 = int(max(0, math.floor(min(qx)))), int(min(W - 1, math.ceil(max(qx))))
        Y0, Y1 = int(max(0, math.floor(min(qy)))), int(min(H - 1, math.ceil(max(qy))))
        det = es[0] * et[1] - es[1] * et[0]
        if abs(det) < 1e-6:
            continue
        yy, xx = np.mgrid[Y0:Y1 + 1, X0:X1 + 1]
        dx = xx + 0.5 - (P0[0] - mnx)
        dy = yy + 0.5 - (P0[1] - mny)
        s = (dx * et[1] - dy * et[0]) / det
        t = (es[0] * dy - es[1] * dx) / det
        m = (s >= 0) & (s < 1) & (t >= 0) & (t < 1)
        if not m.any():
            continue
        z = P0[2] + s * es[2] + t * et[2]
        col = np.clip((s * tw).astype(int), 0, tw - 1) + tx
        row = np.clip((t * th).astype(int), 0, th - 1) + ty
        texel = tex[row, col]
        m &= texel[..., 3] > 0
        sub = zb[Y0:Y1 + 1, X0:X1 + 1]
        m &= z < sub
        if not m.any():
            continue
        sub[m] = z[m]
        rgbv = texel[..., :3] * light
        if gl is not None:
            g = gl[row, col]
            ga = (g[..., 3:4] / 255)
            rgbv = rgbv * (1 - ga) + g[..., :3] * ga
        o = out[Y0:Y1 + 1, X0:X1 + 1]
        o[m, :3] = np.clip(rgbv[m], 0, 255)
        o[m, 3] = 255
    im = Image.fromarray(out.astype(np.uint8), 'RGBA')
    if outline:
        a = im.split()[3]
        edge = a.filter(ImageFilter.MaxFilter(3))
        ol = Image.new('RGBA', im.size, (14, 10, 18, 255))
        ol.putalpha(edge)
        ol.alpha_composite(im)
        im = ol
    return im


FONT_PATHS = ['C:/Windows/Fonts/segoeui.ttf', 'C:/Windows/Fonts/arial.ttf']


def font(size):
    for p in FONT_PATHS:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def sheet(cells, cols, title=None, cell_w=None, bg=((34, 28, 44), (18, 15, 24))):
    """cells: [(Image, підпис)] — у сітку з підписами, на тлі з тінню під ногами."""
    cw = cell_w or max(c[0].width for c in cells) + 40
    ch = max(c[0].height for c in cells) + 70
    rows = (len(cells) + cols - 1) // cols
    top = 60 if title else 10
    W, H = cw * cols, ch * rows + top
    grad = np.linspace(0, 1, H)[:, None, None]
    a, b = np.array(bg[0], dtype=float), np.array(bg[1], dtype=float)
    base = (a * (1 - grad) + b * grad) * np.ones((H, W, 3))
    out = Image.fromarray(base.astype(np.uint8)).convert('RGBA')
    dr = ImageDraw.Draw(out)
    if title:
        dr.text((20, 14), title, font=font(30), fill=(236, 220, 190, 255))
    ft = font(18)
    for i, (im, label) in enumerate(cells):
        cx, cy = (i % cols) * cw, top + (i // cols) * ch
        foot = cy + ch - 46
        sh = Image.new('RGBA', out.size, (0, 0, 0, 0))
        ImageDraw.Draw(sh).ellipse((cx + cw / 2 - im.width * 0.38, foot - 8, cx + cw / 2 + im.width * 0.38, foot + 8), fill=(0, 0, 0, 110))
        out.alpha_composite(sh.filter(ImageFilter.GaussianBlur(4)))
        out.alpha_composite(im, (int(cx + (cw - im.width) / 2), int(foot - im.height + 4)))
        tw = dr.textlength(label, font=ft)
        dr.text((cx + (cw - tw) / 2, foot + 14), label, font=ft, fill=(220, 210, 200, 255))
    return out
