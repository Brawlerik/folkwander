"""Чотири подоби лісовика за концептом (Claude): Пустун, Старий, Страж, Господар — кожна зі своєю геометрією,
ближчою до ванілі (прямі бруски, голова 8×8×8), і текстурою 2× (2 текселі на одиницю), намальованою попіксельно.

Скелет той самий, що в lisovyk_gen.py (ті самі назви й батьки частин), тож усі пози й процедурні рухи LisovykModel
працюють і тут; частини, яких подоба не має, лишаються порожніми.
Пише: client/model/LisovykSpirits.java, textures/entities/lisovyk_spirit_{prank,old,guard,master}.png і *_eyes.png.
Можна перезапускати: python lisovyk_spirits_gen.py [preview.png]
"""
import os
import sys
import zlib

import mobkit as M

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'LisovykSpirits.java')
TW, TH, S = 128, 128, 2
M.TW[0] = TW

# порядок і батьки — як у lisovyk_gen.py (LisovykModel.lookup шукає частини саме так)
SKELETON = [
    ('hips', None), ('body', 'hips'), ('mantle', 'body'), ('skirt', 'hips'), ('head', 'body'), ('nose', 'head'), ('brow', 'head'),
    ('hair', 'head'), ('mane', 'head'), ('beard', 'head'), ('beard_tip', 'beard'), ('twig_l', 'head'), ('twig_l2', 'twig_l'),
    ('twig_r', 'head'), ('twig_r2', 'twig_r'), ('arm_r', 'body'), ('forearm_r', 'arm_r'), ('hand_r', 'forearm_r'), ('staff', 'hand_r'),
    ('arm_l', 'body'), ('forearm_l', 'arm_l'), ('hand_l', 'forearm_l'), ('leg_r', None), ('shin_r', 'leg_r'), ('foot_r', 'shin_r'),
    ('leg_l', None), ('shin_l', 'leg_l'), ('foot_l', 'shin_l'), ('ear_l', 'head'), ('ear_r', 'head'), ('hump', 'body'), ('collar', 'body'),
    ('fringe', 'skirt'), ('pauldron_l', 'arm_l'), ('pauldron_r', 'arm_r'), ('snag', 'head'), ('fungus', 'body'), ('antler_l', 'head'),
    ('antler_l2', 'antler_l'), ('tine_l1', 'antler_l'), ('tine_l2', 'antler_l2'), ('tine_l3', 'antler_l2'), ('antler_r', 'head'),
    ('antler_r2', 'antler_r'), ('tine_r1', 'antler_r'), ('tine_r2', 'antler_r2'), ('tine_r3', 'antler_r2'), ('wreath', 'head'),
    ('cloak', 'body'), ('cap', 'head'),
]
FACES = {'top': 1, 'bottom': 2, 'right': 3, 'front': 4, 'left': 5, 'back': 6}


# ------------------------------------------------------------------ шум і кольори

def H(*a):
    h = 2166136261
    for v in a:
        h = ((h ^ (int(v) & 0xffffffff)) * 16777619) & 0xffffffff
    h ^= h >> 13
    h = (h * 1274126177) & 0xffffffff
    h ^= h >> 16
    return h / 0xffffffff


mix, mul = M.Painter.mix, M.Painter.mul


def key_of(s):
    return zlib.crc32(s.encode()) & 0xffff


# ------------------------------------------------------------------ матеріали: fn(face, x, y, fw, fh) -> колір | ('eye', колір) | None

def moss(P, drip=0, key='m', front=None, under=False):
    """Мох: зверху купинки, з боків пасма донизу; drip — на скільки текселів пасма звисають нерівно."""
    base, dark, light = P
    k0 = key_of(key)

    def fn(f, x, y, fw, fh):
        fi = FACES[f]
        if f == 'bottom':
            return mul(dark, 0.7) if under else None
        if f == 'top':
            r, t = H(k0, 1, x // 2, y // 2), H(k0, 2, x, y)
            c = light if r > 0.8 else dark if r < 0.22 else base
            return mul(c, 0.9 + 0.18 * t)
        if front is not None and f == 'front' and not front(x, y, fw, fh):
            return None
        if drip:
            # пасмо — 1–2 текселі завширшки; довжина своя
            strand = x // (1 + int(H(k0, 9, fi, x // 2) > 0.6))
            ln = fh - int(round(drip * H(k0, 4, fi, strand)))
            if y >= ln:
                return None
        col = H(k0, 3, fi, x)
        c = light if col > 0.86 else dark if col < 0.2 else base
        k = 1.04 - 0.28 * (y / max(1, fh)) + 0.12 * (H(k0, 5, fi, x, y // 2) - 0.5)
        if y < 2:
            c = mix(c, light, 0.35)
        if H(k0, 6, fi, x, y) > 0.94:
            c = mix(c, (176, 170, 120), 0.5)  # лишайник
        return mul(c, k)
    return fn


def fur(P, drip=0, key='f'):
    base, dark, light = P
    k0 = key_of(key)

    def fn(f, x, y, fw, fh):
        fi = FACES[f]
        if f == 'bottom':
            return None if drip else mul(dark, 0.8)
        if f == 'top':
            return mul(mix(base, light, H(k0, 1, x // 2, y // 2) * 0.6), 0.95 + 0.1 * H(k0, 2, x, y))
        if drip:
            ln = fh - int(round(drip * H(k0, 4, fi, x // 2)))
            if y >= ln:
                return None
        col = H(k0, 3, fi, x)
        c = mix(base, dark if col < 0.4 else light, abs(col - 0.5) * 1.2)
        if (x + y // 3) % 4 == 0:
            c = mul(c, 0.88)
        return mul(c, 1.02 - 0.18 * y / max(1, fh))
    return fn


def bark(P, key='b'):
    base, dark, light = P
    k0 = key_of(key)

    def fn(f, x, y, fw, fh):
        fi = FACES[f]
        if f in ('top', 'bottom'):
            cx, cy = x - fw / 2 + 0.5, y - fh / 2 + 0.5
            ring = int((cx * cx + cy * cy) ** 0.5) % 3 == 0
            return mul(mix(light, base, 0.4) if f == 'top' else dark, 0.9 if ring else 1)
        col = H(k0, 1, fi, x)
        crack = H(k0, 2, fi, x, y // 3) > 0.84 or col < 0.12
        c = dark if crack else mix(base, light, 0.35) if col > 0.82 else base
        return mul(c, 0.92 + 0.14 * H(k0, 3, fi, x, y // 2))
    return fn


def cloth(P, key='c', hem=2, ragged=0, folds=5, emblem=None):
    base, dark, light = P
    k0 = key_of(key)

    def fn(f, x, y, fw, fh):
        fi = FACES[f]
        if f in ('top', 'bottom'):
            return None if ragged and f == 'bottom' else mul(dark, 0.85)
        if ragged and y >= fh - int(round(ragged * H(k0, 4, fi, x // 2))):
            return None
        if emblem and f == 'front':
            e = emblem(x, y, fw, fh)
            if e:
                return e
        c = base
        if folds and (x + int(H(k0, 7, fi) * 5)) % folds == 0:
            c = mix(base, dark, 0.55)
        if y >= fh - hem:
            c = mix(c, dark, 0.6)
        return mul(c, 0.94 + 0.1 * H(k0, 3, fi, x // 2, y // 2))
    return fn


def beard(P, key='bd', taper=0.0, ragged=2):
    """Борода пасмами; taper — наскільки звужується донизу (клином)."""
    base, dark, light = P
    k0 = key_of(key)

    def fn(f, x, y, fw, fh):
        fi = FACES[f]
        if f in ('top', 'bottom'):
            return None
        t = y / max(1, fh - 1)
        if taper and f in ('front', 'back'):
            half = fw / 2 * (1 - taper * t ** 1.2)
            if abs(x + 0.5 - fw / 2) > half + 0.25:
                return None
        if ragged and y >= fh - ragged and H(k0, 4, fi, x) > 0.45:
            return None
        col = H(k0, 1, fi, x)
        c = light if col > 0.75 else dark if col < 0.25 else base
        if (x * 3 + y // 2) % 7 == 0:
            c = mix(c, dark, 0.4)
        return mul(c, 1.03 - 0.16 * t)
    return fn


def wood(P, key='w'):
    base, dark, light = P
    k0 = key_of(key)

    def fn(f, x, y, fw, fh):
        if f == 'top':
            return light
        if f == 'bottom':
            return dark
        c = dark if H(k0, FACES[f], x, y // 2) > 0.8 else base
        if f in ('front', 'left') and x == 0:
            c = mix(c, light, 0.5)
        return c
    return fn


def mushroom(key='mu'):
    cap, cap_d, spot, gill = (156, 74, 44), (112, 50, 30), (232, 212, 182), (218, 196, 158)
    k0 = key_of(key)

    def fn(f, x, y, fw, fh):
        if f == 'top':
            if H(k0, 1, x // 2, y // 2) > 0.8 and (x + y) % 2 == 0:
                return spot
            cx, cy = x - fw / 2 + 0.5, y - fh / 2 + 0.5
            return mul(cap, 1.08 - (cx * cx + cy * cy) / (fw * fw + fh * fh) * 0.6)
        if f == 'bottom':
            return mul(gill, 0.9 if x % 2 else 1.0)
        return cap_d if y == fh - 1 else mix(cap, cap_d, 0.4)
    return fn


def face(P, eyes, key='fc', socket=None, glow=(252, 222, 112)):
    """Обличчя-кора: очні западини темні, очі світяться. eyes — [(x, y)] верхніх лівих текселів очей 2×2 на передній грані."""
    base, dark, light = P
    k0 = key_of(key)
    sock = socket or mul(dark, 0.55)
    pix = {}
    for ex, ey in eyes:
        pix[(ex, ey)] = glow
        pix[(ex + 1, ey)] = mul(glow, 0.9)
        pix[(ex, ey + 1)] = mul(glow, 0.78)
        pix[(ex + 1, ey + 1)] = mul(glow, 0.7)
    hood = bark(P, key)

    def fn(f, x, y, fw, fh):
        if f != 'front':
            return hood(f, x, y, fw, fh)
        if (x, y) in pix:
            return ('eye', pix[(x, y)])
        for ex, ey in eyes:
            if ex - 1 <= x <= ex + 2 and ey - 1 <= y <= ey + 2:
                return sock
        ey0 = eyes[0][1]
        if y < ey0 - 1:
            return mul(mix(base, dark, 0.45), 0.9 + 0.1 * H(k0, 1, x, y))  # тінь під каптуром
        c = hood(f, x, y, fw, fh)
        return mul(c, 0.95 if y > ey0 + 3 else 1.0)
    return fn


def boot(P=((86, 60, 38), (58, 40, 26), (112, 82, 54)), key='bt'):
    base, dark, light = P

    def fn(f, x, y, fw, fh):
        if f == 'bottom':
            return mul(dark, 0.7)
        if f == 'top':
            return base
        if y == fh - 1:
            return dark
        return mul(base, 0.95 + 0.1 * H(key_of(key), FACES[f], x, y))
    return fn


def two(top_fn, bot_fn, split):
    """Дві смуги на боках бруска: зверху одне, від рядка split — інше (рукав і манжет, холоша й чобіт)."""
    def fn(f, x, y, fw, fh):
        if f == 'top':
            return top_fn(f, x, y, fw, fh)
        if f == 'bottom':
            return bot_fn(f, x, y, fw, fh)
        return bot_fn(f, x, y, fw, fh) if y >= split else top_fn(f, x, y, fw, fh)
    return fn


def emblem_tree(color, dark):
    """Знак дерева на поділі Господаря: стовбур і три пари гілок навскіс угору."""
    def fn(x, y, fw, fh):
        cx = fw // 2
        top, bottom = 3, fh - 5
        if top <= y <= bottom and x in (cx - 1, cx):
            return color if x == cx - 1 else mul(color, 0.85)
        for by in (6, 11, 16):
            for k in range(1, 6):
                yy = by - k + (1 if k > 3 else 0)
                if y == yy and x in (cx - 1 - k, cx + k):
                    return color
                if y == yy + 1 and x in (cx - 1 - k, cx + k) and k < 5:
                    return mul(color, 0.8)
        if bottom < y <= bottom + 2 and abs(x + 0.5 - cx) < 3 + (y - bottom):
            return mul(color, 0.85)  # коріння
        if top - 2 <= y < top and x in (cx - 2, cx - 1, cx, cx + 1):
            return color  # верхівка
        return None
    return fn


# ------------------------------------------------------------------ палітри (з концепту)

MOSS = ((98, 118, 46), (64, 84, 30), (134, 156, 64))
MOSS_D = ((84, 104, 40), (54, 72, 28), (118, 138, 56))
BARK = ((104, 78, 54), (70, 52, 36), (132, 102, 70))
BARK_D = ((86, 64, 46), (56, 42, 30), (112, 86, 60))
FACE_C = ((98, 76, 54), (64, 48, 34), (124, 98, 70))
BEARD = ((198, 178, 142), (158, 138, 106), (222, 206, 172))
BEARD_G = ((176, 168, 140), (136, 128, 102), (204, 198, 172))
FUR = ((204, 184, 146), (164, 142, 108), (228, 212, 178))
WOOD = ((110, 82, 54), (74, 54, 36), (142, 110, 74))
ROBE_OLD = ((80, 76, 46), (56, 52, 32), (100, 96, 60))
ROBE_M = ((50, 66, 44), (34, 46, 30), (68, 88, 58))
COAT_P = ((82, 92, 44), (58, 66, 30), (108, 118, 58))
PANTS = ((58, 50, 38), (40, 34, 26), (74, 64, 48))
SKIN = ((112, 86, 60), (78, 60, 42), (138, 108, 76))
EMBLEM = (200, 174, 124)


# ------------------------------------------------------------------ геометрія подоб: {частина: (опора, кут, [(x, y, z, w, h, d, матеріал)])}

def mirror(parts, src, dst):
    piv, rot, cubes = parts[src]
    parts[dst] = ((-piv[0], piv[1], piv[2]), (rot[0], -rot[1], -rot[2]), [(-x - w, y, z, w, h, d, m) for (x, y, z, w, h, d, m) in cubes])


def limbs(parts, side, arm, fore, hand, leg, shin, foot):
    """Права рука/нога задано; ліві — дзеркально."""
    for n, v in (('arm_r', arm), ('forearm_r', fore), ('hand_r', hand), ('leg_r', leg), ('shin_r', shin), ('foot_r', foot)):
        parts[n] = v
    for a, b in (('arm_r', 'arm_l'), ('forearm_r', 'forearm_l'), ('hand_r', 'hand_l'), ('leg_r', 'leg_l'), ('shin_r', 'shin_l'), ('foot_r', 'foot_l')):
        mirror(parts, a, b)


def hem_band(P, color, key, rows=(5, 3), ragged=2):
    """Поділ свити: тканина зі складками, внизу вишита смуга зигзагом, край пошарпаний."""
    base_fn = cloth(P, key, hem=2, ragged=ragged, folds=5)
    top, bot = rows

    def fn(f, x, y, fw, fh):
        c = base_fn(f, x, y, fw, fh)
        if c is None or f in ('top', 'bottom'):
            return c
        r = fh - top
        if r <= y < fh - bot:
            zig = (x // 2 + (y - r)) % 3 == 0
            return color if zig else mul(color, 0.7)
        if y == r - 1 or y == fh - bot:
            return mul(color, 0.82)
        return c
    return fn


def robe_legs(p, hip, thigh, shin, depth, half_w, robe, band, key, extra_thigh=(), extra_shin=()):
    """Нижня частина свити розрізана на дві поли, що йдуть за стегном і гомілкою: коли сідає — поли лягають на коліна
    й звисають з колін, коли йде — розходяться, як справжній одяг, а не стирчать дошкою крізь ноги."""
    hx = hip[0]
    t_cubes = [(-half_w - hx, 0, -depth / 2, half_w, thigh, depth, robe)] + list(extra_thigh)
    s_cubes = [(-half_w - hx, -0.25, -depth / 2, half_w, shin + 0.25, depth, band)] + list(extra_shin)
    return t_cubes, s_cubes


def hair_mask(seed, top=3, spread=2, sides=0):
    """Яке пасмо падає на чоло: нерівна чілка, а з боків (sides) — довші пасма, що обрамлюють обличчя."""
    def m(x, y, fw, fh):
        if sides and (x < sides or x >= fw - sides):
            return True
        return y < top + int(H(seed, x // 2) * spread)
    return m


def old():
    """Старий: згорблений дід. Лиса маківка з мохом-пушком, довгі сиві пасма з боків і ззаду, кошлаті брови, ніс-гудзь."""
    p = {}
    p['hips'] = ((0, 12, 0), (0, 0, 0), [])
    p['body'] = ((0, 0, 0), (0, 0, 0), [(-4, -12, -2.5, 8, 12, 5, cloth(ROBE_OLD, 'ob', hem=0))])
    p['skirt'] = ((0, 0, 0), (0, 0, 0), [(-4.5, -0.5, -3, 9, 3, 6, cloth(ROBE_OLD, 'os', hem=1, folds=4))])
    p['collar'] = ((0, -12, 0), (0, 0, 0), [(-5.5, -1, -3.5, 11, 5, 7, fur(FUR, 5, 'oc'))])
    p['hump'] = ((0, -11.5, 2.6), (0.08, 0, 0), [(-5, 0, 0, 10, 12, 1.5, fur(FUR, 6, 'oh'))])
    p['head'] = ((0, -12, -0.5), (0, 0, 0), [(-4, -8, -4, 8, 8, 8, face(FACE_C, [(3, 9), (11, 9)], 'of')),
                                            (-3.5, -8.75, -3.5, 7, 0.75, 7, bark(FACE_C, 'osk'))])
    p['hair'] = ((0, -8, 0), (0, 0, 0), [
        (-4.6, 0.5, -1.25, 1.1, 6.5, 4.75, beard(BEARD_G, 'ohl', ragged=3)),     # сиві пасма над вухами
        (3.5, 0.5, -1.25, 1.1, 6.5, 4.75, beard(BEARD_G, 'ohr', ragged=3)),
        (-4.6, 0.25, 3.3, 9.2, 7, 1.4, beard(BEARD_G, 'ohb', ragged=3)),        # потилиця
        (-2.5, -0.5, -1.5, 5, 0.5, 5, moss(MOSS, 0, 'otp')),                     # пушок мохом на лисині
        (-4.4, -0.4, 0.5, 2, 1.4, 3.5, beard(BEARD_G, 'otl', ragged=0)),
        (2.4, -0.4, 0, 2, 1.4, 4, beard(BEARD_G, 'otr', ragged=0))])
    p['mane'] = ((0, -1, 4.6), (0.12, 0, 0), [(-3.5, 0, -0.5, 7, 8, 1.2, beard(BEARD_G, 'omn', taper=0.3))])
    p['nose'] = ((0, -3.5, -4), (0, 0, 0), [(-1, -1, -1.5, 2, 3, 1.5, bark(mul_p(FACE_C, 1.08), 'on')), (-1.5, 1, -1.75, 3, 1.25, 1.75, bark(FACE_C, 'on2'))])
    p['brow'] = ((0, -5.5, -4), (0.15, 0, 0), [(-4.25, -0.75, -1, 3.75, 1.5, 1.5, beard(BEARD, 'obr', ragged=1)),
                                               (0.5, -0.75, -1, 3.75, 1.5, 1.5, beard(BEARD, 'obr2', ragged=1))])
    p['beard'] = ((0, -1.5, -4), (0, 0, 0), [(-3.5, 0, -1, 7, 8, 1.5, beard(BEARD, 'obd', taper=0.25)),
                                            (-4, -0.75, -1.6, 3.25, 1.25, 1, beard(BEARD, 'oms', ragged=0)),     # вуса
                                            (0.75, -0.75, -1.6, 3.25, 1.25, 1, beard(BEARD, 'oms2', ragged=0))])
    p['beard_tip'] = ((0, 7.5, -0.25), (0, 0, 0), [(-2.5, 0, -0.75, 5, 5, 1.25, beard(BEARD, 'obt', taper=0.8, ragged=1))])
    sleeve, cuff = cloth(ROBE_OLD, 'oslv', hem=0, folds=0), fur(FUR, 0, 'ocf')
    robe = cloth(ROBE_OLD, 'olg', hem=0, folds=4)
    band = hem_band(ROBE_OLD, (170, 60, 44), 'osh')
    thigh, shin = robe_legs(p, (-2, 12, 0), 6, 4.5, 6, 4.5, robe, band, 'o')
    limbs(p, 1,
          ((-5, -10, 0), (0, 0, 0.06), [(-3, -2, -2, 4, 6, 4, sleeve)]),
          ((-1, 4, 0), (-0.1, 0, 0), [(-2, 0, -2, 4, 4, 4, sleeve), (-2.5, 3, -2.5, 5, 2, 5, cuff)]),
          ((0, 5, 0), (0, 0, 0), [(-1.5, 0, -1.5, 3, 2.5, 3, bark(SKIN, 'ohd'))]),
          ((-2, 12, 0), (0, 0, 0), thigh),
          ((0, 6, 0), (0, 0, 0), shin),
          ((0, 4.5, 0), (0, 0, 0), [(-2, 0, -3, 4, 1.5, 5, boot())]))
    # рогач-ціпок: прямий держак, зверху три зубці
    w = wood(WOOD, 'ost')
    p['staff'] = ((0, 1.5, 0), (0, 0, 0), [(-0.5, -17, -0.5, 1, 28, 1, w), (-2.5, -18, -0.5, 5, 1, 1, w), (-2.5, -22, -0.5, 1, 4, 1, w),
                                         (1.5, -23, -0.5, 1, 5, 1, w), (-0.5, -21, -0.5, 1, 3, 1, w)])
    return p


def prank():
    """Пустун: звичайного зросту, худий і вертлявий. Скуйовджена чуприна з листя й моху, чуб стирчить уперед, гострі вуха,
    замість бороди — куций клинець."""
    p = {}
    leafy = ((92, 126, 48), (58, 88, 30), (140, 170, 70))
    p['hips'] = ((0, 12, 0), (0, 0, 0), [])
    p['body'] = ((0, 0, 0), (0, 0, 0), [(-3.5, -11, -2, 7, 11, 4, cloth(COAT_P, 'pb', hem=0, folds=4))])
    p['skirt'] = ((0, 0, 0), (0, 0, 0), [(-4, -0.5, -2.5, 8, 4, 5, moss(MOSS, 3, 'ps'))])
    p['mantle'] = ((0, -11, 0), (0, 0, 0), [(-4.5, -1, -3, 9, 4.5, 6, moss(MOSS, 4, 'pm', front=lambda x, y, fw, fh: x < 4 or x >= fw - 4 or y < 2))])
    p['head'] = ((0, -11, -0.3), (0, 0, 0), [(-4, -8, -4, 8, 8, 8, face(FACE_C, [(3, 9), (11, 9)], 'pf')),
                                            (-3, 0, -3.5, 6, 0.75, 6, bark(FACE_C, 'pjw'))])          # загострене підборіддя
    p['hair'] = ((0, -8, 0), (0, 0, 0), [
        (-4.5, -1, -4.5, 9, 2.5, 9, moss(leafy, 4, 'ph', front=hair_mask(9, 2, 2))),
        (-3.5, -3, -3, 3.5, 2, 3.5, moss(leafy, 0, 'pt1')),             # вихри
        (0.5, -3.75, -2, 3, 2.75, 3, moss(leafy, 0, 'pt2')),
        (-2, -2.5, 1, 4.5, 1.5, 3.5, moss(MOSS, 0, 'pt3')),
        (-4.75, 1.5, -3, 1, 3.5, 3, moss(leafy, 3, 'pt4')),             # пасма на скронях
        (3.75, 1.5, -2, 1, 4, 3, moss(leafy, 3, 'pt5'))])
    p['cap'] = ((0.5, -9.5, -3.5), (0.55, 0, 0.15), [(-1.5, -0.5, -3.5, 3, 1, 4, moss(leafy, 0, 'pcl'))])   # чуб уперед
    p['mane'] = ((0, -6, 4.2), (0.15, 0, 0), [(-4, 0, -0.5, 8, 5, 1.5, moss(leafy, 4, 'pmn'))])
    p['ear_l'] = ((4, -4.5, 0), (0, -0.3, -0.35), [(0, -1, -0.5, 2, 2, 1, bark(FACE_C, 'pel')), (2, -2, -0.5, 1.5, 1.5, 1, bark(FACE_C, 'pet'))])
    mirror(p, 'ear_l', 'ear_r')
    p['nose'] = ((0, -3.5, -4), (0, 0, 0), [(-1, -1, -1.5, 2, 2.5, 1.5, bark(mul_p(FACE_C, 1.06), 'pn'))])
    p['brow'] = ((0, -5.5, -4), (-0.1, 0, 0), [(-3.75, -0.5, -0.5, 3, 1, 1, bark(FACE_C, 'pbl')), (0.75, -0.5, -0.5, 3, 1, 1, bark(FACE_C, 'pbr'))])
    p['beard'] = ((0, 0, -4), (0, 0, 0), [(-1.5, 0, -1, 3, 3.5, 1.5, beard(BEARD, 'pbd', taper=0.6))])
    w = wood(WOOD, 'ptw')
    p['twig_l'] = ((2.5, -10.5, 0), (0, 0, -0.3), [(-0.5, -4, -0.5, 1, 4, 1, w), (0.5, -3, -0.5, 1.5, 1, 1, w)])
    p['twig_l2'] = ((0, -3.5, 0), (0, 0, 0.75), [(-0.5, -2.5, -0.5, 1, 2.5, 1, w)])
    mirror(p, 'twig_l', 'twig_r')
    mirror(p, 'twig_l2', 'twig_r2')
    sleeve, cuff = cloth(COAT_P, 'pslv', hem=0, folds=0), fur(FUR, 0, 'pcf')
    limbs(p, 1,
          ((-5, -9.5, 0), (0, 0, 0.08), [(-2, -1.5, -1.75, 3.5, 5.5, 3.5, sleeve)]),
          ((-0.25, 4, 0), (-0.1, 0, 0), [(-1.75, 0, -1.75, 3.5, 4, 3.5, sleeve), (-2.25, 3, -2.25, 4.5, 1.5, 4.5, cuff)]),
          ((0, 4.5, 0), (0, 0, 0), [(-1.5, 0, -1.5, 3, 2.5, 3, bark(SKIN, 'phd'))]),
          ((-1.75, 12, 0), (0, 0, 0), [(-1.75, 0, -1.75, 3.5, 6, 3.5, cloth(PANTS, 'plg', hem=0, folds=0))]),
          ((0, 6, 0), (0, 0, 0), [(-1.75, 0, -1.75, 3.5, 4.5, 3.5, two(cloth(PANTS, 'psh', hem=0, folds=0), boot(), 5))]),
          ((0, 4.5, 0), (0, 0, 0), [(-2, 0, -3, 4, 1.5, 5, boot())]))
    return p


def guard():
    """Страж: кремезний, наче обрубок дуба. Замість волосся — мохова шапка з обламаними сучками й трутовиками,
    важке надбрівʼя корою."""
    p = {}
    trunk = bark(BARK, 'gb')
    p['hips'] = ((0, 12, 0), (0, 0, 0), [])
    p['body'] = ((0, 0, 0), (0, 0, 0), [(-5, -13, -3, 10, 13, 6, trunk)])
    p['skirt'] = ((0, 0, 0), (0, 0, 0), [(-5.5, 0, -3.5, 11, 3.5, 7, moss(MOSS, 4, 'gs'))])
    p['mantle'] = ((0, -13, 0), (0, 0, 0), [(-6, -1, -3.5, 12, 7, 7, moss(MOSS, 7, 'gm', front=lambda x, y, fw, fh: x < 6 or x >= fw - 6 or y < 2))])
    p['head'] = ((0, -13, -0.5), (0, 0, 0), [(-4.5, -9, -4.5, 9, 9, 9, face(BARK_D, [(4, 10), (12, 10)], 'gf')),
                                            (-3.5, -9.75, -3.5, 7, 0.75, 7, bark(BARK_D, 'gsk'))])
    p['hair'] = ((0, -9, 0), (0, 0, 0), [
        (-4.75, -1, -4.75, 9.5, 2, 9.5, moss(MOSS, 4, 'gh', front=hair_mask(11, 1, 2))),
        (-3.5, -2.25, -2.5, 4.5, 1.25, 5, moss(MOSS, 0, 'gh2')),
        (1.25, -1.75, -1, 3, 0.75, 4.5, moss(MOSS, 0, 'gh3')),
        (-5, 1, 0, 1, 4, 4.5, moss(MOSS, 3, 'gh4')),
        (4, 1, -1.5, 1, 3, 5, moss(MOSS, 3, 'gh5'))])
    stub = bark(BARK_D, 'gtw')
    p['twig_l'] = ((2.5, -10.5, 1), (0.2, 0, -0.5), [(-0.75, -3, -0.75, 1.5, 3, 1.5, stub)])
    p['twig_l2'] = ((0, -2.5, 0), (0, 0, 0.7), [(-0.5, -1.5, -0.5, 1, 1.5, 1, stub)])
    p['twig_r'] = ((-2, -10, -1), (-0.15, 0, 0.35), [(-0.75, -2, -0.75, 1.5, 2, 1.5, stub)])
    p['twig_r2'] = ((0, -1.5, 0), (0, 0, -0.6), [(-0.5, -1, -0.5, 1, 1, 1, stub)])
    p['nose'] = ((0, -4.5, -4.5), (0, 0, 0), [(-1, -1, -1.5, 2, 3.5, 1.5, bark(BARK_D, 'gn'))])
    p['brow'] = ((0, -6.5, -4.5), (0, 0, 0), [(-4.5, -0.75, -1, 9, 1.5, 1.5, bark(BARK_D, 'gbr'))])
    p['beard'] = ((0, -2, -4.5), (0, 0, 0), [(-3.5, 0, -1, 7, 9, 1.5, beard(BEARD_G, 'gbd', taper=0.25))])
    p['beard_tip'] = ((0, 8.5, -0.25), (0, 0, 0), [(-2.5, 0, -0.75, 5, 4.5, 1.25, beard(BEARD_G, 'gbt', taper=0.8, ragged=1))])
    mush = mushroom('gmu')
    p['snag'] = ((4.5, -6, -1), (0, 0, 0), [(0, -1, -2, 3.5, 1, 4, mush), (0, 2, 0.5, 2.5, 1, 3, mush)])
    p['fungus'] = ((5, -5, 0), (0, 0, 0), [(0, -1, -2, 3, 1, 3.5, mush), (0, 2.5, 0.5, 2, 1, 2.5, mush)])
    p['wreath'] = ((-2.5, -11, -1.5), (0, 0, 0), [(-1.5, -1, -1.5, 3, 1, 3, mush), (-0.5, 0, -0.5, 1, 1, 1, bark(((216, 200, 170), (180, 164, 134), (232, 220, 196)), 'gst'))])
    arm, hand = bark(BARK, 'ga'), bark(BARK_D, 'gha')
    limbs(p, 1,
          ((-6.5, -11, 0), (0, 0, 0.05), [(-2.5, -2, -2.5, 5, 7, 5, arm)]),
          ((0, 5, 0), (-0.08, 0, 0), [(-2.5, 0, -2.5, 5, 7, 5, arm)]),
          ((0, 7, 0), (0, 0, 0), [(-2.75, 0, -2.75, 5.5, 3, 5.5, hand)]),
          ((-2.5, 12, 0), (0, 0, 0), [(-2.5, 0, -2.5, 5, 6, 5, bark(BARK, 'gl'))]),
          ((0, 6, 0), (0, 0, 0), [(-2.5, 0, -2.5, 5, 4.5, 5, bark(BARK, 'gsh'))]),
          ((0, 4.5, 0), (0, 0, 0), [(-2.75, 0, -3.5, 5.5, 1.5, 6.5, bark(BARK_D, 'gft'))]))
    # мохові наплічники з трутовиками
    p['pauldron_r'] = ((0, -2, 0), (0, 0, 0), [(-3.5, -1.5, -3, 6, 4.5, 6, moss(MOSS, 4, 'gpr')), (-5, 0, -1.5, 2, 1, 3.5, mush)])
    p['pauldron_l'] = ((0, -2, 0), (0, 0, 0), [(-2.5, -1.5, -3, 6, 4.5, 6, moss(MOSS, 4, 'gpl')), (0, -2.5, -1, 3, 1, 3, mush)])
    return p


def master():
    """Господар: високий, у довгій зеленій свиті з вишитим поділом і моховим плащем. Довге волосся на прямий проділ
    обрамлює обличчя й спадає на груди та спину, на голові вінок із листя з ягодами, роги."""
    p = {}
    robe = cloth(ROBE_M, 'mr', hem=0, folds=6)
    p['hips'] = ((0, 10, 0), (0, 0, 0), [])
    p['body'] = ((0, 0, 0), (0, 0, 0), [(-4.5, -14, -2.5, 9, 14, 5, robe)])
    p['skirt'] = ((0, 0, 0), (0, 0, 0), [(-5, -0.5, -3, 10, 3, 6, hem_band(ROBE_M, EMBLEM, 'msk', rows=(2, 1), ragged=0))])  # пояс
    p['cloak'] = ((0, -13.5, 2.6), (0.06, 0, 0), [(-7.5, 0, 0, 15, 26, 2, moss(MOSS_D, 6, 'mck'))])
    p['collar'] = ((0, -14, 0), (0, 0, 0), [(-7, -1.5, -3.5, 14, 10, 7, moss(MOSS, 6, 'mcl', front=lambda x, y, fw, fh: x < 8 or x >= fw - 8 or y < 3))])
    skin = ((150, 132, 104), (104, 90, 68), (178, 160, 128))
    p['head'] = ((0, -14, -0.5), (0, 0, 0), [(-4, -8, -4, 8, 8, 8, face(skin, [(3, 9), (11, 9)], 'mf')),
                                            (-3.5, -8.75, -3.5, 7, 0.75, 7, bark(skin, 'msk2'))])
    hair = ((92, 112, 52), (58, 76, 32), (130, 150, 70))
    p['hair'] = ((0, -8, 0), (0, 0, 0), [
        (-4.5, -1, -4.5, 4.3, 1.5, 9, moss(hair, 2, 'mhl')),            # проділ: дві половини, між ними видно маківку
        (0.2, -1, -4.5, 4.3, 1.5, 9, moss(hair, 2, 'mhr')),
        (-4.7, 0.5, -4.3, 1.2, 10, 1.6, moss(hair, 4, 'mll')),           # тонкі пасма обабіч обличчя, що лягають на груди
        (3.5, 0.5, -4.3, 1.2, 10, 1.6, moss(hair, 4, 'mlr')),
        (-4.6, 0.5, 0.5, 1, 6, 4, moss(hair, 4, 'msl2')),                 # за вухами
        (3.6, 0.5, 0.5, 1, 6, 4, moss(hair, 4, 'msr2'))])
    p['mane'] = ((0, -6.5, 4.4), (0.1, 0, 0), [(-4.6, 0, -0.5, 9.2, 15, 1.5, moss(hair, 5, 'mmn'))])
    berry = lambda f, x, y, fw, fh: (196, 40, 36) if (x * 5 + y * 3) % 7 == 0 and f != 'bottom' else moss(((70, 120, 48), (44, 86, 30), (104, 156, 66)), 1, 'mwl')(f, x, y, fw, fh)
    p['wreath'] = ((0, -8.6, 0), (0, 0, 0), [(-4.9, -1, -4.9, 9.8, 1.75, 1.25, berry), (-4.9, -1, 3.65, 9.8, 1.75, 1.25, berry),
                                           (-4.9, -1, -3.65, 1.25, 1.75, 7.3, berry), (3.65, -1, -3.65, 1.25, 1.75, 7.3, berry)])
    p['nose'] = ((0, -3.5, -4), (0, 0, 0), [(-1, -1, -1.5, 2, 3, 1.5, bark(skin, 'mn'))])
    p['brow'] = ((0, -5.25, -4), (0.1, 0, 0), [(-3.75, -0.5, -0.75, 3.25, 1, 1, beard(BEARD, 'mbr', ragged=0)),
                                              (0.5, -0.5, -0.75, 3.25, 1, 1, beard(BEARD, 'mbr2', ragged=0))])
    p['beard'] = ((0, -1.5, -4), (0, 0, 0), [(-3.5, 0, -1, 7, 10, 1.5, beard(BEARD, 'mbd', taper=0.2)),
                                            (-3.75, -0.75, -1.6, 3, 1.25, 1, beard(BEARD, 'mms', ragged=0)),
                                            (0.75, -0.75, -1.6, 3, 1.25, 1, beard(BEARD, 'mms2', ragged=0))])
    p['beard_tip'] = ((0, 9.5, -0.25), (0, 0, 0), [(-2.5, 0, -0.75, 5, 6, 1.25, beard(BEARD, 'mbt', taper=0.85, ragged=1))])
    w = wood(WOOD, 'man')
    p['antler_l'] = ((2.5, -9.5, -0.5), (-0.15, 0, 0.6), [(-0.75, -8, -0.75, 1.5, 8, 1.5, w)])
    p['antler_l2'] = ((0, -7.5, 0), (0.1, 0, -0.45), [(-0.5, -7, -0.5, 1, 7, 1, w), (0.5, -4.5, -0.5, 2.5, 1, 1, w)])
    p['tine_l1'] = ((0, -3.5, 0), (-0.9, 0, -0.35), [(-0.5, -5, -0.5, 1, 5, 1, w)])
    p['tine_l2'] = ((0, -2.5, 0), (-0.6, 0, -0.6), [(-0.5, -4, -0.5, 1, 4, 1, w)])
    p['tine_l3'] = ((0, -6, 0), (0.5, 0, 0.5), [(-0.5, -4, -0.5, 1, 4, 1, w)])
    for a, b in (('antler_l', 'antler_r'), ('antler_l2', 'antler_r2'), ('tine_l1', 'tine_r1'), ('tine_l2', 'tine_r2'), ('tine_l3', 'tine_r3')):
        mirror(p, a, b)
    # пасма моху, що звисають із рогів (уздовж гілки)
    strand = moss(MOSS, 3, 'mst')
    p['antler_l'][2].append((0.75, -6, -0.5, 1, 4, 1, strand))
    p['antler_r'][2].append((-1.75, -6, -0.5, 1, 4, 1, strand))
    sleeve = moss(MOSS_D, 3, 'msl')
    robe_l = cloth(ROBE_M, 'ml', hem=0, folds=6)
    band = hem_band(ROBE_M, EMBLEM, 'msh')
    fr = moss(MOSS_D, 4, 'mfr')
    thigh, shin = robe_legs(p, (-2.2, 10, 0), 7, 5.5, 6, 5, robe_l, band, 'm',
                            extra_thigh=[(-4.3, -0.5, -3.5, 1.5, 7.5, 7, fr)], extra_shin=[(-4.3, -0.25, -3.5, 1.5, 5.5, 7, fr)])
    limbs(p, 1,
          ((-6, -12, 0), (0, 0, 0.05), [(-2.25, -2, -2.25, 4.5, 7, 4.5, sleeve)]),
          ((0, 5, 0), (-0.08, 0, 0), [(-2.25, 0, -2.25, 4.5, 7, 4.5, moss(MOSS_D, 4, 'msf'))]),
          ((0, 6.5, 0), (0, 0, 0), [(-1.5, 0, -1.5, 3, 2.5, 3, bark(BARK, 'mhd'))]),
          ((-2.2, 10, 0), (0, 0, 0), thigh),
          ((0, 7, 0), (0, 0, 0), shin),
          ((0, 5.5, 0), (0, 0, 0), [(-2.25, 0, -3, 4.5, 1.5, 5, bark(BARK_D, 'mft'))]))
    return p


def mul_p(P, k):
    return tuple(mul(c, k) for c in P)


VARIANTS = {'prank': prank, 'old': old, 'guard': guard, 'master': master}


# ------------------------------------------------------------------ розкладка UV, малювання, Java

def build(name):
    spec = VARIANTS[name]()
    cubes = []
    for part, _ in SKELETON:
        for c in spec.get(part, (None, None, []))[2]:
            cubes.append((part, c))
    # полиці: найвищі розгортки першими; позиції кратні 2 текселям (u, v — цілі одиниці)
    order = sorted(range(len(cubes)), key=lambda i: -(cubes[i][1][5] + cubes[i][1][4]))
    uv = {}
    x = y = shelf = 0
    for i in order:
        c = cubes[i][1]
        w, h = int(round(2 * (c[3] + c[5]) * S)), int(round((c[5] + c[4]) * S))
        w += w % 2
        h += h % 2
        if x + w > TW * S:
            x, y, shelf = 0, y + shelf, 0
        uv[i] = (x // S, y // S)
        x += w + 2
        shelf = max(shelf, h + 2)
    if y + shelf > TH * S:
        raise SystemExit('%s: текстура не вміщається (%d)' % (name, y + shelf))
    pt = M.Painter(TW, TH, S, seed=key_of(name))
    eyes = []
    parts = []
    by_part = {}
    for i, (part, c) in enumerate(cubes):
        u, v = uv[i]
        X, Y, Z, w, h, d, fn = c
        by_part.setdefault(part, []).append(M.Cube(u, v, X, Y, Z, w, h, d))
        for f, (x0, y0, fw, fh) in pt.faces(u, v, w, h, d).items():
            for yy in range(fh):
                for xx in range(fw):
                    col = fn(f, xx, yy, fw, fh)
                    if not col:
                        continue
                    if col[0] == 'eye':
                        col = col[1]
                        eyes.append(((x0 + xx, y0 + yy), col))
                    pt.img.putpixel((x0 + xx, y0 + yy), tuple(col) + (255,))
    for part, parent in SKELETON:
        piv, rot, _ = spec.get(part, ((0, 0, 0), (0, 0, 0), []))
        parts.append(M.Part(part, parent, piv, rot, by_part.get(part, [])))
    eye_img = M.Painter(TW, TH, S).img
    for (px, py), col in eyes:
        eye_img.putpixel((px, py), tuple(col) + (255,))
    return parts, pt.img, eye_img


def write_java(layers):
    out = ['package net.mcreator.mythologyolenchik.client.model;', '',
           'import net.minecraft.client.model.geom.ModelLayerLocation;', 'import net.minecraft.client.model.geom.PartPose;',
           'import net.minecraft.client.model.geom.builders.CubeDeformation;', 'import net.minecraft.client.model.geom.builders.CubeListBuilder;',
           'import net.minecraft.client.model.geom.builders.LayerDefinition;', 'import net.minecraft.client.model.geom.builders.MeshDefinition;',
           'import net.minecraft.client.model.geom.builders.PartDefinition;', 'import net.minecraft.resources.ResourceLocation;', '',
           '/** Згенеровано blockbench/lisovyk_spirits_gen.py — не правити руками. Чотири подоби лісовика зі скелетом LisovykModel. */',
           '@SuppressWarnings("unused")', 'public final class LisovykSpirits {', '\tprivate LisovykSpirits() {', '\t}', '']
    for name in VARIANTS:
        out.append('\tpublic static final ModelLayerLocation %s = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "lisovyk"), "%s");'
                   % (name.upper(), name))
    out.append('')
    for name, parts in layers.items():
        out.append('\tpublic static LayerDefinition %s() {' % name)
        out.append(M.java_layer(parts, TW, TH))
        out.append('\t}')
        out.append('')
    out.append('}')
    open(JAVA, 'w', encoding='utf-8').write('\n'.join(out) + '\n')


if __name__ == '__main__':
    T = os.path.join(A, 'textures', 'entities')
    layers, cells, labels = {}, [], []
    for name in VARIANTS:
        parts, img, eyes = build(name)
        img.save(os.path.join(T, 'lisovyk_spirit_%s.png' % name))
        eyes.save(os.path.join(T, 'lisovyk_spirit_%s_eyes.png' % name))
        layers[name] = parts
        if len(sys.argv) > 1:
            for yaw in (-30, 150):
                cells.append(M.render(parts, img, {}, yaw=yaw, pitch=8, scale=7, size=(320, 420), origin=(0.5, 0.92)))
                labels.append(name + (' back' if yaw > 90 else ''))
    write_java(layers)
    if len(sys.argv) > 1:
        M.sheet(cells, 4, sys.argv[1], labels)
    print('spirits ok')
