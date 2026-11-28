"""
Виконується всередині decor_gen.py (exec) перед записом ресурсів.
Робоче начиння: стадії (STAGE 0..7) зі своїми моделями, нові матеріали, продукти (їжа/напої) та вигляди рушника.
Коробки: (x0,y0,z0,x1,y1,z1,'мат'[,rot]) — rot = (кут, вісь, (ox,oy,oz)); 'мат!' — текстура на всю грань.
"""
import math

R = random.Random(777)


# ================================================================== допоміжне малювання
def px(im, x, y, c):
    if 0 <= x < im.width and 0 <= y < im.height:
        im.putpixel((x, y), c if isinstance(c, tuple) else C(c))


def speckle(base, dots, amp=0.08, seed=1, n=40):
    im = noise(base, amp, seed)
    r = random.Random(seed + 100)
    for _ in range(n):
        px(im, r.randrange(16), r.randrange(16), C(r.choice(dots)))
    return im


def outline(im, dark=0.45):
    """Темний контур навколо непрозорих пікселів (для вирізаних форм)."""
    out = im.copy()
    w, h = im.size
    for x in range(w):
        for y in range(h):
            if im.getpixel((x, y))[3] > 0:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                q = (x + dx, y + dy)
                if 0 <= q[0] < w and 0 <= q[1] < h and im.getpixel(q)[3] > 0:
                    out.putpixel((x, y), shade(im.getpixel(q), dark)[:3] + (255,))
                    break
    return out


def fish_one(body, belly, fin, dried=False):
    im = new()
    d = ImageDraw.Draw(im)
    d.ellipse((4, 3, 11, 13), fill=C(body))
    d.polygon([(5, 12), (10, 12), (12, 15), (3, 15)], fill=C(fin))
    d.polygon([(7, 1), (8, 1), (9, 4), (6, 4)], fill=C(body))
    for y in range(5, 12):
        px(im, 9, y, C(belly))
        px(im, 10, y, shade(C(belly), 0.9))
    for y in range(4, 12, 2):
        px(im, 6, y, shade(C(body), 1.2))
    px(im, 6, 4, '#101010')
    px(im, 7, 0, '#d8ccb0')
    if dried:
        for y in range(5, 12, 3):
            px(im, 7, y, shade(C(body), 0.75))
    return outline(im)


def wool_tex():
    im = noise('#eeeae2', 0.05, 61)
    r = random.Random(62)
    for _ in range(30):
        x, y = r.randrange(16), r.randrange(16)
        px(im, x, y, '#d8d2c6')
        px(im, (x + 1) % 16, y, '#fbfaf6')
    return im


def thread_tex():
    im = new()
    for x in range(0, 16, 2):
        for y in range(16):
            px(im, x, y, '#e8dcc0' if y % 5 else '#c8b890')
    return im


def bread_tex():
    im = noise('#b8742e', 0.08, 63)
    r = random.Random(64)
    for _ in range(14):
        x, y = r.randrange(16), r.randrange(16)
        px(im, x, y, '#e0a858')
    for x in range(16):
        px(im, x, 0, '#8a4e1c')
        if x % 4 == 1:
            for y in range(5, 8):
                px(im, x, y, '#e8c080')
    return im


def borshch_tex():
    im = noise('#9a1e26', 0.07, 65)
    r = random.Random(66)
    for _ in range(18):
        px(im, r.randrange(16), r.randrange(16), C(r.choice(['#e07a2a', '#c8402a', '#f0e6c8'])))
    for _ in range(8):
        px(im, r.randrange(16), r.randrange(16), C('#3a8a2a'))
    return im


def icon_paint():
    """Ікона Богородиці з дитям: золоте тло, німби, червоний мафорій, синій хітон. 28×36 → стиснуто в 32×32."""
    W, H = 28, 36
    im = Image.new('RGBA', (W, H), C('#c9a43a'))
    d = ImageDraw.Draw(im)
    r = random.Random(70)
    for _ in range(90):
        px(im, r.randrange(W), r.randrange(H), C(r.choice(['#e3c45a', '#b08a2a', '#d8b448'])))
    d.rectangle((0, 0, W - 1, H - 1), outline=C('#7a5a18'))
    d.rectangle((1, 1, W - 2, H - 2), outline=C('#e8d27a'))
    # німб Богородиці
    d.ellipse((6, 3, 21, 18), fill=C('#f0d870'), outline=C('#a88424'))
    # мафорій (червоний) — голова й плечі
    d.polygon([(8, 9), (14, 4), (20, 9), (25, 33), (3, 33)], fill=C('#8e2420'))
    d.line([(8, 9), (3, 33)], fill=C('#5e1410'))
    d.line([(20, 9), (25, 33)], fill=C('#5e1410'))
    # обличчя
    d.ellipse((11, 7, 17, 15), fill=C('#d8a878'))
    px(im, 12, 10, '#3a2010')
    px(im, 15, 10, '#3a2010')
    d.line([(13, 13), (14, 13)], fill=C('#9a5a40'))
    px(im, 13, 11, '#c08860')
    # синій хітон під мафорієм
    d.polygon([(11, 16), (17, 16), (19, 33), (9, 33)], fill=C('#24346e'))
    # зірки на мафорії
    for (x, y) in ((7, 14), (21, 14), (14, 5)):
        px(im, x, y, '#f0d870')
    # дитя на руці (ліворуч), з німбом
    d.ellipse((4, 15, 12, 23), fill=C('#f0d870'), outline=C('#a88424'))
    d.ellipse((6, 17, 10, 21), fill=C('#d8a878'))
    px(im, 7, 19, '#3a2010')
    px(im, 9, 19, '#3a2010')
    d.polygon([(5, 22), (12, 21), (13, 28), (6, 29)], fill=C('#d89a3a'))
    d.line([(6, 25), (12, 24)], fill=C('#a86a1a'))
    # рука Богородиці
    d.ellipse((11, 23, 15, 26), fill=C('#d8a878'))
    # складки
    for y in range(20, 33, 3):
        d.line([(18, y), (23, y + 2)], fill=C('#6e1a16'))
    # літери МР ѲV (точками)
    for (x, y) in ((3, 4), (4, 4), (23, 4), (24, 4)):
        px(im, x, y, '#6e1a16')
    return im.resize((32, 32), Image.NEAREST)


MATS.update({
    'grain': speckle('#d8b24a', ['#b88a2a', '#f0d070', '#c89a3a'], 0.08, 51, 50),
    'flour': speckle('#f2ece0', ['#e2d8c4', '#ffffff'], 0.03, 52, 30),
    'poppy': speckle('#3a3e4e', ['#20222e', '#5a6078', '#6a6e80'], 0.1, 53, 70),
    'poppypaste': speckle('#6a6e82', ['#4e5268', '#8a8ea0'], 0.05, 54, 25),
    'beet': speckle('#6e1a3a', ['#8e2a4e', '#4e0e26', '#c84a6a'], 0.08, 55, 40),
    'borshch': borshch_tex(),
    'kulish': speckle('#e0b84a', ['#f0d47a', '#c8962a', '#f8ecc8'], 0.06, 56, 40),
    'milk': noise('#f6f4ee', 0.02, 57),
    'syr': speckle('#f4f0e2', ['#e2dcc8', '#ffffff', '#d8d0b8'], 0.04, 58, 60),
    'ryazhanka': speckle('#c8925a', ['#a86a3a', '#e0b080', '#8a5028'], 0.06, 59, 40),
    'dirtywater': speckle('#5e5a42', ['#6e6a52', '#4e4a36', '#8a8670'], 0.06, 60, 30),
    'foam': speckle('#f0f4f6', ['#d8e4ea', '#ffffff'], 0.03, 67, 20),
    'wool': wool_tex(), 'thread': thread_tex(), 'bread': bread_tex(),
    'salt': speckle('#f4f4f6', ['#ffffff', '#d8dce0'], 0.03, 68, 30),
    'coffee': speckle('#3a2010', ['#5a3418', '#2a160a', '#c89a6a'], 0.05, 69, 15),
    'meat': speckle('#b8343a', ['#e88a8a', '#8a1e24', '#f0d0c0'], 0.08, 71, 35),
    'meatcooked': speckle('#7a3e1e', ['#a85a2a', '#4e2410', '#c8823e'], 0.08, 72, 35),
    'fishraw!': fish_one('#8a96a6', '#d8dce4', '#6a7686'),
    'fishdry!': fish_one('#a88a5a', '#d8c08a', '#7a5e38', True),
    'redglass': noise('#c8281e', 0.08, 73),
    'icon!': icon_paint(),
    'iron': speckle('#55565c', ['#6e7078', '#3e3f44'], 0.06, 30, 25),
})


def tex_name(m):
    return m[:-1] if m.endswith('!') else m


# ================================================================== стадії
def find(i):
    for b in B:
        if b['id'] == i:
            return b
    raise KeyError(i)


def W(i, states, **kw):
    b = find(i)
    b['kind'] = 'work'
    b['states'] = states
    b['boxes'] = states[0]
    b.update(kw)


def ring(x0, z0, x1, z1, y0, y1, t, m):
    """Обруч / стінки посудини з порожниною всередині (4 коробки)."""
    return [(x0, y0, z0, x1, y1, z0 + t, m), (x0, y0, z1 - t, x1, y1, z1, m), (x0, y0, z0 + t, x0 + t, y1, z1 - t, m),
            (x1 - t, y0, z0 + t, x1, y1, z1 - t, m)]


def rot(boxes, angle, axis, origin):
    return [b[:7] + ((angle, axis, origin),) for b in boxes]


T = ['@block/towel_red', '@block/towel_black', '@block/towel_blue', '@block/towel_green', '@block/towel_gold']

# ----- стіл
STIL = [(0, 13, 0, 16, 15, 16, 'wood'), (1, 11, 1, 15, 13, 2, 'dwood'), (1, 11, 14, 15, 13, 15, 'dwood'), (1, 11, 2, 2, 13, 14, 'dwood'),
        (14, 11, 2, 15, 13, 14, 'dwood'), (1, 0, 1, 3, 11, 3, 'dwood'), (13, 0, 1, 15, 11, 3, 'dwood'), (1, 0, 13, 3, 11, 15, 'dwood'),
        (13, 0, 13, 15, 11, 15, 'dwood'), (3, 2, 1.5, 13, 3, 2.5, 'dwood'), (3, 2, 13.5, 13, 3, 14.5, 'dwood')]


def runner(t):
    return [(5.5, 15, 0, 10.5, 15.2, 16, t), (5.5, 10, -0.2, 10.5, 15.2, 0, t), (5.5, 10, 16, 10.5, 15.2, 16.2, t)]


KOROVAI = [(5, 15.2, 5, 11, 17.5, 11, 'bread'), (6, 17.5, 6, 10, 18.5, 10, 'bread'), (7, 18.5, 7, 9, 19, 9, 'bread'),
           (11.5, 15.2, 11.5, 13.5, 16.2, 13.5, 'clay'), (11.8, 16.2, 11.8, 13.2, 16.4, 13.2, 'salt')]
OBID = [(0.5, 15, 0.5, 15.5, 15.2, 15.5, 'cloth'), (2, 15.2, 3, 6, 18, 7, 'clay'), (2.5, 18, 3.5, 5.5, 18.8, 6.5, 'clayd'),
        (8, 15.2, 8, 13, 16.6, 13, 'glaze'), (8.5, 16.4, 8.5, 12.5, 16.7, 12.5, 'borshch'), (9.5, 16.7, 5.5, 10.5, 17, 9.5, 'wood'),
        (2.5, 15.2, 10, 6, 16.5, 13.5, 'bread'), (11, 15.2, 2, 14, 15.6, 5, 'glaze')]
W('stil', [STIL] + [STIL + runner(t) for t in T] + [STIL + runner(T[0]) + KOROVAI, STIL + OBID], shape=[(0, 0, 0, 16, 15, 16)])

# ----- ступа
STUPA = [(3, 0, 3, 13, 2, 13, 'bark'), (4, 2, 4, 12, 10, 12, 'bark'), (3.8, 6, 3.8, 12.2, 7, 12.2, 'iron'), (5, 10, 5, 11, 10.5, 11, 'dwood')] + \
        ring(4, 4, 12, 12, 10, 12, 1, 'wood') + [(3.8, 2.5, 3.8, 12.2, 3.2, 12.2, 'iron')]
UP = [(6.5, 12.5, 6.5, 9.5, 16, 9.5, 'wood'), (7.25, 16, 7.25, 8.75, 29, 8.75, 'wood'), (7, 29, 7, 9, 30.5, 9, 'dwood')]
DOWN = [(6.5, 10.5, 6.5, 9.5, 14, 9.5, 'wood'), (7.25, 14, 7.25, 8.75, 27, 8.75, 'wood'), (7, 27, 7, 9, 28.5, 9, 'dwood')]
GRAIN = [(5, 10.5, 5, 11, 11.3, 11, 'grain')]
FLOUR = [(5, 10.5, 5, 11, 11.6, 11, 'flour'), (6, 11.6, 6, 10, 12.2, 10, 'flour')]
W('stupa_dereviana', [STUPA + UP, STUPA + GRAIN + UP, STUPA + GRAIN + DOWN, STUPA + FLOUR + rot(UP, -22.5, 'x', (8, 12, 8))],
  shape=[(3, 0, 3, 13, 12, 13)])

# ----- макітра з макогоном
MAK = [(5, 0, 5, 11, 1, 11, 'clayd'), (4, 1, 4, 12, 3, 12, 'clay'), (3, 3, 3, 13, 6, 13, 'clay'), (2.9, 4, 2.9, 13.1, 4.6, 13.1, 'clayd'),
       (3.5, 5, 3.5, 12.5, 6, 12.5, 'glaze')] + ring(2.5, 2.5, 13.5, 13.5, 6, 8, 1, 'glaze') + [(2.4, 7.5, 2.4, 13.6, 8.1, 13.6, 'clayd')]
for wb in ring(2.4, 2.4, 13.6, 13.6, 7.5, 8.1, 1, 'clayd'):
    pass
MAK = MAK[:-1] + ring(2.4, 2.4, 13.6, 13.6, 7.6, 8.2, 1.1, 'clayd')
MAKOHIN = [(7.25, 5.5, 7.25, 8.75, 20, 8.75, 'wood'), (6.9, 5.5, 6.9, 9.1, 7.5, 9.1, 'dwood')]
POP = [(3.5, 6, 3.5, 12.5, 6.6, 12.5, 'poppy')]
PASTE = [(3.5, 6, 3.5, 12.5, 6.9, 12.5, 'poppypaste')]
W('makitra', [MAK + rot(MAKOHIN, 22.5, 'z', (8, 6, 8)), MAK + POP + rot(MAKOHIN, 22.5, 'z', (8, 6, 8)), MAK + POP + rot(MAKOHIN, -22.5, 'x', (8, 6, 8)),
              MAK + PASTE + rot(MAKOHIN, -22.5, 'z', (8, 6, 8))], shape=[(2.5, 0, 2.5, 13.5, 8, 13.5)])

# ----- горщики (великий — для варива)
POT = [(5.5, 0, 9.5, 10.5, 1, 14.5, 'clayd'), (4.5, 1, 8.5, 11.5, 6, 15.5, 'clay'), (4.4, 3.5, 8.4, 11.6, 4.2, 15.6, 'clayd'),
       (5, 6, 9, 11, 7.5, 15, 'clay'), (6.5, 7.5, 10.5, 9.5, 7.7, 13.5, 'clayd')] + ring(5.5, 9.5, 10.5, 14.5, 7.5, 9, 1, 'clay')
SMALL = [(1, 0, 1, 6, 4.5, 6, 'clay'), (1.5, 4.5, 1.5, 5.5, 5.2, 5.5, 'clayd'), (10, 0, 1.5, 15, 5, 6.5, 'glaze'), (10.5, 5, 2, 14.5, 5.6, 6, 'clay'),
         (12, 0, 9, 15.5, 3.5, 13, 'clayd'), (12.3, 3.5, 9.3, 15.2, 4, 12.7, 'clay')]


def fill(m, y=8.3):
    return [(6.5, 7.7, 10.5, 9.5, y, 13.5, m)]


LID = [(5.2, 9, 9.2, 10.8, 9.6, 14.8, 'clayd'), (7.5, 9.6, 11.5, 8.5, 10.3, 12.5, 'clay')]
CHUNKS = [(6.8, 8.3, 10.8, 7.8, 8.9, 11.8, 'beet'), (8.2, 8.3, 12, 9.2, 8.8, 13, 'beet')]
W('horshchyky', [POT + SMALL, POT + SMALL + fill('beet', 8.0) + CHUNKS, POT + SMALL + fill('borshch', 8.5), POT + SMALL + fill('borshch', 8.5) + LID,
                 POT + SMALL + fill('grain', 8.0), POT + SMALL + fill('kulish', 8.5), POT + SMALL + fill('kulish', 8.5) + LID],
  shape=[(1, 0, 1, 15.5, 9, 15.5)])

# ----- глечик
JUG = [(5.5, 0, 5.5, 10.5, 1, 10.5, 'clayd'), (4.5, 1, 4.5, 11.5, 7, 11.5, 'clay'), (4.4, 4, 4.4, 11.6, 5, 11.6, 'glaze'),
       (5, 7, 5, 11, 8.5, 11, 'clay'), (6.5, 8.5, 6.5, 9.5, 11.5, 9.5, 'clayd')] + ring(6, 6, 10, 10, 8.5, 11, 0.8, 'clay') + \
      ring(5.5, 5.5, 10.5, 10.5, 11, 12, 0.7, 'clayd') + [(11.5, 5, 7.5, 12.5, 10, 8.5, 'clay'), (10.5, 9.5, 7.5, 12, 10.5, 8.5, 'clay')]
W('hlechyk', [JUG, JUG + [(6.2, 8.5, 6.2, 9.8, 11.6, 9.8, 'milk')],
              JUG + [(5.3, 11, 5.3, 10.7, 12.4, 10.7, 'cloth'), (5.2, 10.3, 5.2, 10.8, 10.8, 10.8, 'rope')],
              JUG + [(6.2, 8.5, 6.2, 9.8, 11.9, 9.8, 'ryazhanka')]], shape=[(4.5, 0, 4.5, 12.5, 12, 11.5)])

# ----- балія
TUB = [(1, 0, 1, 15, 1, 15, 'wood')] + ring(1, 1, 15, 15, 1, 8, 1, 'wood') + ring(0.6, 0.6, 15.4, 15.4, 2, 3, 0.5, 'iron') + \
      ring(0.6, 0.6, 15.4, 15.4, 6, 7, 0.5, 'iron') + [(0, 6.5, 6, 1, 9, 10, 'wood'), (15, 6.5, 6, 16, 9, 10, 'wood')]
W('balia', [TUB, TUB + [(2, 1, 2, 14, 6, 14, 'water')],
            TUB + [(2, 1, 2, 14, 6, 14, 'dirtywater'), (3, 6, 4, 6, 6.3, 7, 'foam'), (9, 6, 9, 12, 6.3, 11, 'foam'), (5, 6, 10, 7, 6.2, 12, 'foam')]],
  shape=[(0, 0, 0, 16, 9, 16)])

# ----- прядка
WC = (7, 8.5, 8)
RIM = [(4.5, 12, 7.5, 9.5, 13, 8.5, 'wood'), (4.5, 4, 7.5, 9.5, 5, 8.5, 'wood'), (2.5, 6, 7.5, 3.5, 11, 8.5, 'wood'), (10.5, 6, 7.5, 11.5, 11, 8.5, 'wood')]
SPOKES = [(6.6, 5, 7.7, 7.4, 12, 8.3, 'dwood'), (3.5, 8.1, 7.7, 10.5, 8.9, 8.3, 'dwood')]
FRAME = [(2, 2, 5, 14, 4, 11, 'wood'), (3, 0, 5, 4, 2, 6, 'dwood'), (12, 0, 5, 13, 2, 6, 'dwood'), (7, 0, 10, 8, 2, 11, 'dwood'),
         (6.5, 4, 6, 7.5, 9, 7, 'dwood'), (6.5, 4, 9, 7.5, 9, 10, 'dwood'), (6.25, 7.75, 6.9, 7.75, 9.25, 9.1, 'dwood'), (5, 0.5, 2, 9, 1, 5, 'wood'),
         (12, 4, 7.5, 13, 16, 8.5, 'wood')]


def wheel(a):
    if a == 0:
        return RIM + rot(RIM, 45, 'z', WC) + SPOKES
    return rot(RIM, 22.5, 'z', WC) + rot(RIM, -22.5, 'z', WC) + rot(SPOKES, 22.5, 'z', WC)


TUFT = [(11, 11, 7, 14, 15.5, 9, 'wool')]
SMALLTUFT = [(11.3, 12, 7.3, 13.7, 15, 8.7, 'wool'), (9.5, 9, 7.9, 12, 9.3, 8.1, 'thread')]
W('pryadka', [FRAME + wheel(0), FRAME + wheel(0) + TUFT, FRAME + wheel(0) + SMALLTUFT, FRAME + wheel(1) + SMALLTUFT], shape=[(2, 0, 4, 14, 14, 12)])

# ----- кросна
LOOM = [(0, 0, 1, 2, 16, 3, 'dwood'), (14, 0, 1, 16, 16, 3, 'dwood'), (0, 0, 13, 2, 12, 15, 'dwood'), (14, 0, 13, 16, 12, 15, 'dwood'),
        (2, 14, 1, 14, 16, 3, 'wood'), (2, 3, 1, 14, 5, 3, 'wood'), (2, 10, 13, 14, 12, 15, 'wood'), (0, 6, 3, 2, 8, 13, 'wood'),
        (14, 6, 3, 16, 8, 13, 'wood'), (2, 8, 2, 14, 8.5, 14, 'thread'), (2, 5, 1.9, 14, 14, 2.1, 'thread'), (0.5, 12, 7, 1.5, 13, 8, 'dwood')]


def batten(z):
    return [(2, 7, z, 14, 9, z + 1.5, 'wood'), (2, 9, z + 0.5, 14, 13, z + 1, 'thread')]


def woven(h, m):
    return [(2, 5, 1.8, 14, 5 + h, 2.2, m)]


W('krosna', [LOOM + batten(8)] + [LOOM + woven(h, 'kilim') + batten(z) for h, z in ((2, 6), (5, 4.5), (9, 3))] +
  [LOOM + woven(h, 'kilim2') + batten(z) for h, z in ((2, 6), (5, 4.5), (9, 3))])

# ----- колиска
CRADLE = [(2, 0, 4, 14, 2, 5, 'dwood'), (2, 0, 11, 14, 2, 12, 'dwood'), (2, 2, 3, 14, 3, 13, 'wood')] + ring(2, 3, 14, 13, 3, 8, 1, 'wood') + \
         [(2, 8, 3, 3, 11, 13, 'wood'), (13, 8, 3, 14, 10, 13, 'wood'), (2, 11, 7, 3, 12, 9, 'dwood'), (3, 3, 4, 13, 6, 12, 'cloth'),
          (3, 6, 4, 5.5, 7.5, 12, 'cloth'), (6, 6, 4, 13, 7, 12, 'red'), (6, 6.4, 7.5, 13, 7.1, 8.5, 'gold')]
W('kolyska', [CRADLE, rot(CRADLE, 22.5, 'z', (8, 0, 8)), rot(CRADLE, -22.5, 'z', (8, 0, 8))], shape=[(2, 0, 3, 14, 11, 13)])

# ----- сушарка
RACK = [(0, 0, 7, 2, 16, 9, 'bark'), (14, 0, 7, 16, 16, 9, 'bark'), (0, 14, 7.5, 16, 15, 8.5, 'pole'), (-0.5, 0, 6, 2.5, 1, 10, 'bark'),
        (13.5, 0, 6, 16.5, 1, 10, 'bark')]


def fishes(n, m):
    out = []
    for k in range(n):
        x = 2.5 + k * 4
        out += [(x, 6, 7.9, x + 4, 14, 8.1, m), (x + 1.8, 13.5, 7.85, x + 2.2, 14.5, 8.15, 'rope')]
    return out


W('sushylka', [RACK] + [RACK + fishes(n, 'fishraw!') for n in (1, 2, 3)] + [RACK + fishes(n, 'fishdry!') for n in (1, 2, 3)],
  shape=[(0, 0, 7, 16, 16, 9)])

# ----- мангал
MANG = [(2, 6, 4, 14, 10, 12, 'iron'), (3, 9, 5, 13, 10.3, 11, 'coal'), (2, 0, 4, 3, 6, 5, 'iron'), (13, 0, 4, 14, 6, 5, 'iron'),
        (2, 0, 11, 3, 6, 12, 'iron'), (13, 0, 11, 14, 6, 12, 'iron'), (2.5, 2, 4.5, 13.5, 2.5, 11.5, 'iron')]


def skewers(m):
    out = []
    for z in (5.5, 7.75, 10):
        out.append((1, 11, z, 15, 11.4, z + 0.4, 'iron'))
        if m:
            for x in (3.5, 6.5, 9.5):
                out.append((x, 10.4, z - 0.8, x + 2.2, 12.2, z + 1.2, m))
    return out


W('mangal', [MANG + skewers(None), MANG + skewers('meat'), MANG + skewers('meatcooked')])

# ----- мідний посуд (джезва, філіжанки)
POSUD = [(2, 0, 2, 14, 1, 14, 'copper'), (6, 1, 6, 10, 6, 10, 'copper'), (6.5, 6, 6.5, 9.5, 7, 9.5, 'copper'), (10, 4, 7.5, 13.5, 5, 8.5, 'copper'),
         (3, 1, 3, 6, 3, 6, 'copper'), (10, 1, 10, 13, 3, 13, 'copper'), (3.5, 2.8, 3.5, 5.5, 3.02, 5.5, 'black'),
         (10.5, 2.8, 10.5, 12.5, 3.02, 12.5, 'black')]
CUPS = [(3.5, 2.8, 3.5, 5.5, 3.1, 5.5, 'coffee'), (10.5, 2.8, 10.5, 12.5, 3.1, 12.5, 'coffee')]
W('midnyi_posud', [POSUD, POSUD + [(6.8, 7, 6.8, 9.2, 7.3, 9.2, 'coffee')], POSUD + CUPS])

# ----- софра
SOFRA = [(0, 4, 0, 16, 6, 16, 'dwood'), (1, 6, 1, 15, 6.2, 15, 'copper'), (3, 0, 3, 5, 4, 5, 'dwood'), (11, 0, 3, 13, 4, 5, 'dwood'),
         (3, 0, 11, 5, 4, 13, 'dwood'), (11, 0, 11, 13, 4, 13, 'dwood')]
W('sofra', [SOFRA, SOFRA + [(3, 6.2, 3, 8, 7, 8, 'bread'), (8.5, 6.2, 8.5, 13, 6.8, 13, 'bread'), (9, 6.2, 3, 13, 7.5, 7, 'glaze')],
            SOFRA + [(7, 6.2, 7, 9.5, 10, 9.5, 'copper'), (3, 6.2, 3, 5, 7.5, 5, 'copper'), (3.3, 7.3, 3.3, 4.7, 7.5, 4.7, 'coffee'),
                     (11, 6.2, 11, 13, 7.5, 13, 'copper'), (11.3, 7.3, 11.3, 12.7, 7.5, 12.7, 'coffee')]])

# ----- стіг
W('stih', [[(1, 0, 1, 15, 14, 15, 'hay'), (3, 14, 3, 13, 20, 13, 'hay'), (5, 20, 5, 11, 24, 11, 'hay'), (7.5, 24, 7.5, 8.5, 30, 8.5, 'wood')],
           [(1, 0, 1, 15, 11, 15, 'hay'), (3, 11, 3, 13, 16, 13, 'hay'), (5, 16, 5, 11, 18, 11, 'hay'), (7.5, 18, 7.5, 8.5, 25, 8.5, 'wood')],
           [(2, 0, 2, 14, 8, 14, 'hay'), (4, 8, 4, 12, 11, 12, 'hay'), (7.5, 11, 7.5, 8.5, 18, 8.5, 'wood')]], shape=[(1, 0, 1, 15, 16, 15)])

# ----- ікона в кіоті з рушником і лампадкою
b = find('ikona')
b['boxes'] = [(3.5, 3.5, 15, 12.5, 14.5, 16, 'dwood'), (3.5, 13.5, 14.4, 12.5, 14.5, 15, 'gold'), (3.5, 3.5, 14.4, 12.5, 4.5, 15, 'gold'),
              (3.5, 4.5, 14.4, 4.5, 13.5, 15, 'gold'), (11.5, 4.5, 14.4, 12.5, 13.5, 15, 'gold'), (4.5, 4.5, 14.8, 11.5, 13.5, 15, 'icon!'),
              (2, 14, 13.8, 14, 15, 15.5, '@block/towel_red'), (2, 6, 13.8, 3, 14, 14.3, '@block/towel_red'),
              (13, 6, 13.8, 14, 14, 14.3, '@block/towel_red'), (7.3, 1, 12.6, 8.7, 2.6, 14, 'redglass'), (7.9, 2.6, 13.2, 8.1, 3.5, 13.4, 'iron')]
b['ws'] = (2, 1, 14, 15)
# мисник — сховище
find('mysnyk')['kind'] = 'mysnyk'
# перелаз: середина низька — можна переступити
find('perelaz')['shape'] = [(0, 0, 6, 2, 16, 10), (14, 0, 6, 16, 16, 10), (2, 6, 4, 14, 8, 12)]
# сани — сидіння
find('sani').update(flags='SEAT', seat=0.35)

# ================================================================== продукти
# (id, en, uk, вираз Java, малюнок)
FOODS = []


def food(i, en, uk, expr, draw, tab='food', recipe=None):
    FOODS.append((i, en, uk, expr, draw, tab, recipe))


def FP(n, s, extra=''):
    return f'new FoodProperties.Builder().nutrition({n}).saturationMod({s}F){extra}.build()'


def EFF(e, t, a=0, p=1.0):
    return f'.effect(() -> new MobEffectInstance(MobEffects.{e}, {t}, {a}), {p}F)'
