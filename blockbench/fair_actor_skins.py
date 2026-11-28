"""Шкурки шести жителів ярмарку — у 2× щільності (2 текселі на одиницю моделі), як усі істоти мода.

Модель FairHostModel лишає UV у сітці 128×128 одиниць, картинка — 256×256 пікселів, і кожна грань малюється
попіксельно саме в цій роздільності (не збільшується з 1×): голова — тим самим художником облич, що й у селян
(skins_gen.paint_head: брови, вії, райдужки, ніс, вуса, борода), а одяг — тканина з плетивом, складки, вишивка
хрестиком, гудзики, шнури, торочки.

  0 ворожка      — квітчаста хустка з дукачами, чорна шаль із трояндами й торочками, вишита сорочка, вишнева спідниця;
  1 силач        — оселедець, вуса підковою, голий торс із м'язами, синій кушак, червоні шаровари, шкіряні наручі;
  2 наперсточник — капелюх, смугаста камізелька, червона хустинка, картаті штани, примружене око;
  3 господар колеса — червоний жупан зі шнурами-гусаркою й еполетами, сині штани з лампасом, високий капелюх;
  4 крамар оберегів — сива борода, зелений каптан, ремінь торби навскоси, бурштиновий оберіг;
  5 кондитерка   — білий очіпок із мереживом, вишита сорочка, фартух у борошні, жовта спідниця.

Перезапуск: python blockbench/fair_actor_skins.py        (пише textures/entities/fair_host_0..5.png)
            python blockbench/fair_actor_skins.py --preview  (лише blockbench/fair_hosts_2x_preview.png)
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hd  # noqa: E402
import skins_gen as sg  # noqa: E402
from skins_gen import C, mul, mix, box, Tex  # noqa: E402

S = 2
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'textures', 'entities')

RED, BLACK, GOLD, GOLD_D = C('#a8262a'), C('#1e1a1c'), C('#d8ad4f'), C('#9a7430')


def region(img, u0, v0, u1, v1, fn):
    """Прямокутник в одиницях UV; fn(x, y) отримує пікселі 2× від його кута."""
    for y in range(int(v0 * S), int(v1 * S)):
        for x in range(int(u0 * S), int(u1 * S)):
            c = fn(x - int(u0 * S), y - int(v0 * S))
            if c is not None:
                img.putpixel((x, y), c)


class Face:
    """Те, що потрібно художникові облич із skins_gen (paint_head)."""

    def __init__(self, key, skin, hair, iris, female=False, old=False, moustache=False, droop=False, beard=False, blush=False,
                 variant=0, married=False, bald=False):
        self.key = key
        self.t = Tex(key)
        self.skin, self.hair, self.iris = C(skin), C(hair), C(iris)
        self.female, self.old, self.child = female, old, False
        self.moustache, self.droop, self.beard = moustache, droop, beard
        self.stubble = False
        self.long = False
        self.bald = bald
        self.freckles = False
        self.blush = blush
        self.variant = variant
        self.married = married


def stitch(x, y, c1, c2, period=6):
    """Хрестиковий ромбик (ружа) 5×5 через кожні `period` пікселів — вишивка в 2×."""
    a, b = x % period, y % period
    d = abs(a - 2) + abs(b - 2)
    if a > 4 or b > 4:
        return None
    if d == 2:
        return c1
    if d == 0:
        return c2
    return None


def coins(x, y):
    """Ряд дукачів (кружечки 2×2 з відблиском)."""
    a = x % 3
    if a == 2:
        return None
    return mul(GOLD, 1.18) if (a, y % 2) == (0, 0) else GOLD if y % 2 == 0 or a == 1 else GOLD_D


def boot(t, f, x, y, fh, c, top):
    """Чобіт від рядка top: халява з відворотом, складки, підошва."""
    c = C(c)
    if f == 'top':
        return None
    if f == 'bottom':
        return mul(c, 0.55)
    if y == top:
        return mul(c, 1.25)
    if y >= fh - 2:
        return mul(c, 0.62 if y == fh - 1 else 0.8)
    k = 0.88 if (y - top) % 5 == 3 and x % 3 else 1.0
    return mul(t.leather(c, x, y, fh), k)


def sleeve(t, f, x, y, cloth, skin, band, cuff, c1, c2):
    """Біла сорочка: вишита смуга на плечі, манжет, кисть руки (2×: рукав 8×24 на грань)."""
    if f == 'bottom':
        return mul(skin, 0.9)
    if y >= 21 and f != 'top':
        return mul(skin, t.noise('hand', x, y, 0.02) * (0.9 if y == 21 else 1.0))
    if f == 'top':
        return t.linen(cloth, x, y)
    if band[0] <= y <= band[1]:
        s = stitch(x + 1, y - band[0], c1, c2)
        if s:
            return s
        if y in band:
            return c1
    if cuff[0] <= y <= cuff[1]:
        return c1 if (x + y) % 2 == 0 else c2
    if y in (cuff[0] - 1,) and x % 2:
        return mul(cloth, 0.86)  # зборка над манжетом
    return t.linen(cloth, x, y)


# ---------------------------------------------------------------- 0 ворожка
def fortune(img):
    P = Face('fair_fortune', '#b98463', '#1b1416', '#4e6b3a', female=True, variant=3, married=True)
    sg.paint_head(img, P)
    t = P.t
    shirt, cherry, skin = C('#ece3cf'), C('#6b1a2a'), P.skin

    def body(f, x, y, fw, fh):
        if f == 'top':
            return t.linen(shirt, x, y)
        if f == 'bottom':
            return mul(cherry, 0.7)
        if y >= 20:
            return t.wool(cherry, x, y)  # пояс спідниці
        if f == 'front':
            if 6 <= x <= 9 and y <= 16:  # вишита пазуха
                s = stitch(x - 5, y, RED, BLACK, 5)
                return s or (RED if x in (6, 9) else t.linen(shirt, x, y))
            if y in (9, 10, 11) and (x in (2, 4, 11, 13) and y != 10 or x in (3, 12)):
                return C('#c23a3f') if y == 10 else GOLD  # намисто й дукачі
        if f == 'back' and y >= 16:
            return mul(t.linen(shirt, x, y), 0.95)
        return t.linen(shirt, x, y)
    box(img, 16, 16, 8, 12, 4, body)
    box(img, 40, 16, 4, 12, 4, lambda f, x, y, fw, fh: sleeve(t, f, x, y, shirt, skin, (9, 15), (19, 20), RED, BLACK))
    box(img, 0, 16, 4, 12, 4, lambda f, x, y, fw, fh: boot(t, f, x, y, fh, '#3a2420', 16) if y >= 16 else t.wool(cherry, x, y))

    trim, ground = C('#8e1f2a'), C('#2b1631')

    def flowers(x, y, k=1.0):
        a, b = x % 10, y % 10
        # троянда 4×4 з серединкою, листочки навскіс, дрібний горошок
        if 3 <= a <= 6 and 3 <= b <= 6 and not (a in (3, 6) and b in (3, 6)):
            core = a in (4, 5) and b in (4, 5)
            return mul(C('#f07a5e') if core else C('#c23a3f') if (a + b) % 2 else C('#a82c36'), k)
        if (a, b) in ((1, 7), (2, 8), (7, 1), (8, 2)):
            return mul(C('#4f7a3a'), k)
        if (a, b) in ((2, 7), (7, 2)):
            return mul(C('#6e9a48'), k)
        if (a, b) == (9, 9):
            return mul(C('#d8ad4f'), k)
        return mul(t.wool(ground, x, y, 'gr'), k)

    def kerchief(f, x, y, fw, fh):
        if f == 'bottom':
            return None  # під підборіддям — шия
        if f == 'front':
            if y <= 1:
                return coins(x, y)  # дукачі над чолом
            if y <= 3:
                return t.wool(trim, x, y, 'tr')
            if (x <= 1 or x >= 14) and y <= 11:
                return flowers(x + 40, y)  # хустка обрамлює щоки
            return None  # обличчя відкрите
        if f == 'top':
            return flowers(x + 8, y)
        if y >= 14:
            return t.wool(trim, x, y, 'tr') if y == 14 else coins(x, y)
        if f in ('right', 'left') and (x >= 14 if f == 'right' else x <= 1):
            return t.wool(trim, x, y, 'tr')  # облямівка біля обличчя
        return flowers(x + (32 if f == 'back' else 0), y + 16)
    box(img, 64, 0, 8, 8, 8, kerchief, light=False)

    def knot(x, y):
        if y >= 20 and (y - 20) % 6 >= 3:  # кінчики кінців — торочки
            return GOLD if x % 2 == 0 else GOLD_D
        if y <= 9:
            return mul(flowers(x, y), 0.8 if (x + y) % 4 == 0 else 0.95)  # зборки вузла
        return flowers(x, y)
    region(img, 96, 0, 112, 16, knot)

    def shawl(x, y):
        if y >= 16:  # торочки
            return GOLD if x % 2 == 0 else (GOLD_D if y < 19 else None)
        if y == 15:
            return C('#b8323a')
        a, b = x % 9, y % 8
        if 3 <= a <= 5 and 2 <= b <= 4:
            return C('#f07a5e') if (a, b) == (4, 3) else C('#b8323a')
        if (a, b) in ((2, 5), (6, 5), (1, 4), (7, 4)):
            return C('#3f6b35')
        return t.wool(C('#17131a'), x, y, 'sh')
    region(img, 64, 24, 98, 34, shawl)

    def skirt(x, y):
        if y <= 10:
            return t.wool(cherry, x, y, 'sk')
        if 28 <= y <= 33:
            return stitch(x, y - 28, GOLD, BLACK, 6) or mul(cherry, 0.88)
        if y >= 37:
            return BLACK if y >= 38 else mul(cherry, 0.7)
        pleat = x % 6
        return t.wool(cherry, x, y, 'sk') if pleat not in (0, 5) else mul(cherry, 0.82 if pleat == 0 else 1.08)
    region(img, 64, 40, 94, 60, skirt)
    region(img, 112, 0, 116, 4, lambda x, y: mul(GOLD, 1.2) if (x, y) in ((2, 1), (3, 1), (2, 2)) else GOLD if 1 <= x <= 6 and 1 <= y <= 6 else GOLD_D)
    return P


# ---------------------------------------------------------------- 1 силач
def strongman(img):
    P = Face('fair_strong', '#c48a62', '#2a1d17', '#3f5b6b', moustache=True, droop=True, variant=1, bald=True)
    sg.paint_head(img, P)
    t, sk, hr = P.t, P.skin, P.hair

    # оселедець: голена голова, довгий чуб з тім'я через ліве вухо
    shaved = mix(sk, hr, 0.1)

    def chub(f, x, y, fw, fh):
        bx = x if f == 'right' else 15 - x
        ear = f in ('right', 'left') and 6 <= bx <= 8 and 6 <= y <= 10
        if f == 'top':
            return t.hair(hr, x, y) if 6 <= x <= 9 and y <= 11 else mul(shaved, 1.0 + 0.03 * ((x + y) % 2))
        if f == 'left' and (3 <= x <= 6 and y <= 13 or x == 2 and 5 <= y <= 13):
            return t.hair(hr, x, y)  # чуб через ліве вухо
        if f in ('right', 'left'):
            return None if ear or y >= 11 else mul(shaved, 0.97)
        if f == 'back':
            return t.hair(hr, x, y) if 6 <= x <= 9 and y <= 2 else mul(shaved, 0.95)
        if f == 'front':
            return mul(shaved, 0.99) if y <= 3 else None
        return None
    box(img, 0, 0, 8, 8, 8, chub)
    red, sash = C('#a3262b'), C('#2f5d8a')

    def skin_px(x, y, key):
        return mul(sk, t.noise(key, x // 2, y // 2, 0.02))

    def body(f, x, y, fw, fh):
        if f == 'top':
            return skin_px(x, y, 'tor')
        if f == 'bottom':
            return mul(red, 0.7)
        if y >= 19:  # кушак із кінцями зліва
            if f == 'front' and x in (12, 13) and y >= 21:
                return mul(sash, 0.85)
            return mul(t.wool(sash, x, y, 'sa'), 1.12 if y == 19 else 0.85 if y == 23 else 1.0)
        c = skin_px(x, y, 'tor')
        if f == 'front':
            m = min(x, 15 - x)
            if y == 6 and 2 <= m <= 6 or y == 7 and m in (2, 3):
                return mul(c, 0.82)  # під грудьми
            if 1 <= y <= 5 and 3 <= m <= 6:
                return mul(c, 1.05)  # груди
            if m == 7 and 2 <= y <= 18:
                return mul(c, 0.88)  # серединна лінія
            if 9 <= y <= 18 and m in (5, 6) and y % 3 == 0:
                return mul(c, 0.86)  # прес
            if 9 <= y <= 18 and m <= 1:
                return mul(c, 0.9)  # боки
        if f == 'back':
            if x in (7, 8) and y <= 17:
                return mul(c, 0.88)
            if 2 <= y <= 7 and min(x, 15 - x) in (2, 3):
                return mul(c, 0.92)  # лопатки
        return c
    box(img, 16, 16, 8, 12, 4, body)

    def arm(f, x, y, fw, fh):
        if f == 'bottom':
            return mul(sk, 0.85)
        if 15 <= y <= 20 and f != 'top':  # шкіряні наручі з ремінцем
            if y == 17:
                return C('#c9b07a') if x % 3 else C('#8a7448')
            return t.leather(C('#5b3a24'), x, y - 15, 6)
        c = skin_px(x, y, 'arm')
        if f == 'front' and 3 <= y <= 8 and 2 <= x <= 5:
            return mul(c, 1.07)  # біцепс
        if f in ('right', 'left') and y == 10:
            return mul(c, 0.9)
        return c
    box(img, 40, 16, 4, 12, 4, arm)

    def leg(f, x, y, fw, fh):
        if y >= 17:
            return boot(t, f, x, y, fh, '#7a2a20', 17)
        if f == 'top':
            return t.wool(red, x, y)
        fold = (x + y // 4) % 4 == 0 and y > 3
        return mul(t.wool(red, x, y, 'tr'), 0.86 if fold else 1.0 if y < 15 else 0.92)  # шаровари напуском
    box(img, 0, 16, 4, 12, 4, leg)
    return P


# ---------------------------------------------------------------- капелюх (наперсточник, господар колеса, крамар)
def hat(img, t, felt, band, tall=False):
    felt, band = C(felt), C(band)

    def brim(x, y):
        if y >= 20:
            return mul(t.wool(felt, x, y, 'br'), 0.78)
        m = min(x % 20, 19 - x % 20, y, 19 - y)
        return mul(t.wool(felt, x, y, 'br'), 0.86 if m == 0 else 1.0)
    region(img, 0, 80, 40, 91, brim)

    def crown(x, y):
        if y < 14:  # верх тулії з ледь помітною вм'ятиною
            return mul(t.wool(felt, x, y, 'cr'), 0.9 if 5 <= x % 14 <= 8 and 4 <= y <= 9 else 1.05)
        if y >= 18:
            return t.wool(band, x, y, 'bd') if y < 21 else mul(band, 0.8)  # стрічка
        return t.wool(felt, x, y, 'cr')
    region(img, 0, 96, 29, 107, crown)


# ---------------------------------------------------------------- 2 наперсточник
def shell_game(img):
    P = Face('fair_shell', '#c08b66', '#4a2c1c', '#5a4a2a', moustache=True, variant=4)
    sg.paint_head(img, P)
    t, sk = P.t, P.skin
    # праве око примружене (хитро): повіка опущена
    for x in range(10, 14):
        img.putpixel((16 + x, 16 + 6), mul(sk, 0.7))
        img.putpixel((16 + x, 16 + 7), mul(sk, 0.82) if x != 12 else mul(P.iris, 0.7))
    shirt, vest, stripe = C('#e7dfcc'), C('#2f3438'), C('#6f6a5c')

    def body(f, x, y, fw, fh):
        if f == 'top':
            return t.linen(shirt, x, y)
        if f == 'bottom':
            return mul(C('#5b5146'), 0.7)
        if y >= 21:  # пасок із пряжкою
            if f == 'front' and 6 <= x <= 9:
                return C('#e0c070') if x in (6, 9) or y in (21, 23) else C('#3a2a20')
            return t.leather(C('#3a2a20'), x, y - 21, 3)
        if f == 'front':
            if y <= 3 and 4 <= x <= 11:
                return C('#b3302c') if (x + y) % 2 else C('#d2483c')  # хустинка
            if y == 4 and x in (6, 9) or y == 5 and x in (7, 8):
                return C('#8a2420')  # вузлик
            if 6 <= x <= 9:
                if x in (7, 8):
                    return t.linen(shirt, x, y)
                if y % 4 == 1:
                    return C('#c9a24e')  # гудзики
                return mul(t.wool(vest, x, y), 0.85)
            if y >= 18 and x in (2, 3, 12, 13):
                return mul(vest, 0.7)  # кишені
        return t.wool(stripe if x % 3 == 0 else vest, x, y)
    box(img, 16, 16, 8, 12, 4, body)
    box(img, 40, 16, 4, 12, 4, lambda f, x, y, fw, fh: sleeve(t, f, x, y, shirt, sk, (99, 99), (19, 20), C('#5b5146'), C('#3a332c')))

    def leg(f, x, y, fw, fh):
        if y >= 19:
            return boot(t, f, x, y, fh, '#221b18', 19)
        check = (x // 3 + y // 3) % 2
        line = x % 6 == 0 or y % 6 == 0
        c = C('#7a6a55') if check else C('#5b4e40')
        return mul(t.wool(c, x, y), 0.85 if line else 1.0)
    box(img, 0, 16, 4, 12, 4, leg)
    hat(img, t, '#5a3c28', '#2a1d18')
    return P


# ---------------------------------------------------------------- 3 господар колеса
def wheel_host(img):
    P = Face('fair_wheel', '#c79373', '#1f1a19', '#2e4a63', moustache=True, variant=0)
    sg.paint_head(img, P)
    t, sk = P.t, P.skin
    coat, cord, pants = C('#8e1f26'), GOLD, C('#24305a')

    def body(f, x, y, fw, fh):
        if f == 'top':
            return t.wool(coat, x, y)
        if f == 'bottom':
            return mul(pants, 0.7)
        if y in (20, 21):
            return BLACK if not (f == 'front' and 6 <= x <= 9) else (mul(GOLD, 1.15) if y == 20 else GOLD_D)
        if f == 'front':
            if y <= 3 and 6 <= x <= 9:
                return C('#e8dfcb') if y < 3 else mul(C('#e8dfcb'), 0.85)  # комір сорочки
            if y in (5, 9, 13, 17) and 2 <= x <= 13:
                return mul(cord, 1.15) if x in (7, 8) else cord if y % 8 == 1 or x % 2 else GOLD_D  # шнури-гусарка
            if x in (7, 8) and y in (7, 11, 15):
                return mul(GOLD, 1.2)  # ґудзики
            if x in (7, 8):
                return mul(t.wool(coat, x, y), 0.8)
        if f == 'back' and y >= 14 and x in (7, 8):
            return mul(coat, 0.7)  # розріз
        return t.wool(coat, x, y)
    box(img, 16, 16, 8, 12, 4, body)

    def arm(f, x, y, fw, fh):
        if y >= 22 and f != 'top':
            return mul(sk, 0.95)
        if f == 'top':
            return GOLD if (x + y) % 2 == 0 else GOLD_D  # еполет
        if y <= 1:
            return GOLD_D if y == 1 or x % 2 else GOLD  # торочки еполета
        if y in (17, 18):
            return cord
        if y >= 19:
            return mul(t.wool(coat, x, y), 0.85)  # обшлаг
        return t.wool(coat, x, y)
    box(img, 40, 16, 4, 12, 4, arm)

    def leg(f, x, y, fw, fh):
        if y >= 16:
            return boot(t, f, x, y, fh, '#141214', 16)
        if f in ('right', 'left') and x in (3, 4):
            return GOLD if x == 3 else GOLD_D  # лампас
        return t.wool(pants, x, y)
    box(img, 0, 16, 4, 12, 4, leg)
    hat(img, t, '#23192b', '#8e1f26')
    return P


# ---------------------------------------------------------------- 4 крамар оберегів
def charm_seller(img):
    P = Face('fair_charm', '#b88763', '#6a5a4e', '#4b5a3a', moustache=True, beard=True, old=True, variant=3)
    P.hair = mix(P.hair, C('#c8c2b8'), 0.55)
    sg.paint_head(img, P)
    t, sk = P.t, P.skin
    caftan, strap = C('#2f5442'), C('#6b4428')

    def body(f, x, y, fw, fh):
        if f == 'top':
            return t.wool(caftan, x, y)
        if f == 'bottom':
            return mul(caftan, 0.7)
        if y in (18, 19):
            return C('#a8322c') if (x + y) % 2 else C('#7c1f1f')  # пояс-крайка
        if f == 'front':
            if 16 <= x + y <= 18:
                return t.leather(strap, x, y, 24) if x + y != 18 else mul(strap, 0.7)  # ремінь торби навскоси
            if x == 7 and y <= 17:
                return mul(caftan, 0.75)  # запах
            if x in (0, 15) or x in (6, 8) and y <= 17:
                return GOLD if y % 3 else GOLD_D  # облямівка
        if f == 'back' and 16 <= x + (15 - y) <= 18:
            return t.leather(strap, x, y, 24)
        return t.wool(caftan, x, y)
    box(img, 16, 16, 8, 12, 4, body)

    def arm(f, x, y, fw, fh):
        if y >= 22 and f != 'top':
            return mul(sk, 0.95)
        if y in (20, 21):
            return GOLD if x % 2 else mul(caftan, 1.15)
        return t.wool(caftan, x, y)
    box(img, 40, 16, 4, 12, 4, arm)

    def leg(f, x, y, fw, fh):
        if y >= 16:
            return boot(t, f, x, y, fh, '#4a2e1c', 16)
        if y <= 9:
            return mul(t.wool(caftan, x, y), 0.95 if y < 9 else 0.8)  # поли каптана
        return t.wool(C('#4a4038'), x, y)
    box(img, 0, 16, 4, 12, 4, leg)
    hat(img, t, '#3a3a33', '#6b4428')
    # оберіг: бурштин у мідній оправі
    region(img, 112, 0, 116, 4, lambda x, y: C('#f2b84a') if (x, y) in ((3, 2), (2, 3)) else C('#e09a2c') if 2 <= x <= 5 and 2 <= y <= 5 else C('#9c6a35'))
    return P


# ---------------------------------------------------------------- 5 кондитерка
def baker(img):
    P = Face('fair_baker', '#d4a07c', '#6a3f24', '#5a7d4a', female=True, blush=True, variant=0)
    sg.paint_head(img, P)
    t, sk = P.t, P.skin
    shirt, skirt_c, apron = C('#efe7d6'), C('#c9932e'), C('#f4efe4')

    def flour(c, x, y):
        return mix(c, C('#ffffff'), 0.55) if t.noise('fl', x, y, 1.0) > 1.72 else c

    def body(f, x, y, fw, fh):
        if f == 'top':
            return t.linen(shirt, x, y)
        if f == 'bottom':
            return mul(skirt_c, 0.7)
        if y in (20, 21):
            return RED if (x + y) % 2 else BLACK  # крайка
        if y >= 22:
            return t.wool(skirt_c, x, y)
        if f == 'front':
            if 4 <= x <= 11 and y >= 6:
                return flour(t.linen(apron, x, y), x, y)  # нагрудник фартуха
            if x in (4, 11) and y <= 5:
                return C('#d9cdb4')  # шлейки
            if y <= 2 and 6 <= x <= 9:
                return stitch(x - 6, y + 2, RED, C('#2c4f86'), 6) or RED
        if f == 'back':
            if x in (7, 8) and y <= 19:
                return t.hair(P.hair, x, y)  # коса
            if y in (19,) and x in (6, 9):
                return RED  # стрічка в косі
            if x in (4, 11) and y <= 5:
                return C('#d9cdb4')
        return t.linen(shirt, x, y)
    box(img, 16, 16, 8, 12, 4, body)
    box(img, 40, 16, 4, 12, 4, lambda f, x, y, fw, fh: flour(sleeve(t, f, x, y, shirt, sk, (2, 7), (18, 18), RED, C('#2c4f86')), x, y + 40))
    box(img, 0, 16, 4, 12, 4, lambda f, x, y, fw, fh: boot(t, f, x, y, fh, '#6b3a22', 18) if y >= 18 else t.wool(skirt_c, x, y))

    def skirt(x, y):
        if y <= 10:
            return t.wool(skirt_c, x, y, 'sk')
        if 12 <= x < 30:  # передня грань — фартух із мереживом унизу
            if y >= 36:
                return apron if (x + y) % 2 else (mul(apron, 0.8) if y < 39 else None)
            return flour(t.linen(apron, x, y), x, y)
        if 30 <= y <= 35:
            return stitch(x, y - 30, RED, BLACK, 6) or mul(skirt_c, 0.92)
        pleat = x % 6
        return t.wool(skirt_c, x, y, 'sk') if pleat not in (0, 5) else mul(skirt_c, 0.84 if pleat == 0 else 1.08)
    region(img, 64, 40, 94, 60, skirt)

    # очіпок: білий, мереживний край, червона стрічка
    def cap(x, y):
        if y >= 20:
            return apron if (x + y) % 2 else mul(apron, 0.8)
        if y in (18, 19):
            return RED if y == 18 else mul(RED, 0.8)
        if y < 18 and (x * 3 + y * 5) % 11 == 0:
            return mul(apron, 0.9)  # складочки
        return t.linen(apron, x, y)
    region(img, 32, 80, 68, 93, cap)
    return P


PAINTERS = [fortune, strongman, shell_game, wheel_host, charm_seller, baker]


def paint_host(role):
    img = Image.new('RGBA', (128 * S, 128 * S), (0, 0, 0, 0))
    PAINTERS[role](img)
    return img


# ---------------------------------------------------------------- прев'ю (наближено до FairHostModel)
def bones(role):
    m = hd.M()
    up = m.bone('upper', None, (0, 12, 0))
    body = m.bone('body', 'upper', (0, -12, 0))

    def cube(b, uv, o, s, inf=0.0):
        m.cube(b, 'c', *o, *s, None, inflate=inf)
        b['cubes'][-1]['uv'] = uv

    cube(body, (16, 16), (-4, 0, -2), (8, 12, 4))
    head = m.bone('head', 'upper', (0, -12, 0))
    cube(head, (0, 0), (-4, -8, -4), (8, 8, 8))
    cube(head, (24, 0), (-1, -4, -5), (2, 2, 1))
    if role == 0:
        cube(head, (64, 0), (-4, -8, -4), (8, 8, 8), 0.45)
        cube(head, (96, 0), (-1.5, -3.2, 4.3), (3, 2.5, 1.5))
        cube(body, (64, 24), (-5.5, -0.2, -2.6), (11, 4, 5.2))
        cube(body, (112, 0), (-0.7, 4.1, -2.9), (1.4, 2.2, 0.4))
    if role == 4:
        cube(body, (112, 0), (-0.7, 4.1, -2.9), (1.4, 2.2, 0.4))
    if 2 <= role <= 4:
        cube(head, (0, 80), (-5, -8.5, -5), (10, 1, 10))
        cube(head, (0, 96), (-3.6, -11.4, -3.6), (7.2, 3.4, 7.2))
    if role == 5:
        cube(head, (32, 80), (-4.5, -11, -4.5), (9, 3.5, 9))
    ra = m.bone('right_arm', 'upper', (-5, -10, 0), (-0.1, 0, 0.08))
    cube(ra, (40, 16), (-3, -2, -2), (4, 12, 4))
    la = m.bone('left_arm', 'upper', (5, -10, 0), (0.1, 0, -0.08))
    cube(la, (40, 16), (-1, -2, -2), (4, 12, 4))
    rl = m.bone('right_leg', None, (-1.9, 12, 0))
    cube(rl, (0, 16), (-2, 0, -2), (4, 12, 4))
    ll = m.bone('left_leg', None, (1.9, 12, 0))
    cube(ll, (0, 16), (-2, 0, -2), (4, 12, 4))
    if role in (0, 5):
        sk = m.bone('skirt', 'body', (0, 12, 0))
        cube(sk, (64, 40), (-4.5, -2, -3), (9, 14, 6))
    return m.B


def preview(path):
    names = ['Ворожка', 'Силач', 'Наперсточник', 'Господар колеса', 'Крамар оберегів', 'Кондитерка']
    cells = []
    for role in range(6):
        img = paint_host(role)
        a = hd.render(bones(role), img, yaw=-28, pitch=10, ppu=9)
        b = hd.render(bones(role), img, yaw=152, pitch=10, ppu=9)
        pair = Image.new('RGBA', (a.width + b.width + 6, max(a.height, b.height)), (0, 0, 0, 0))
        pair.alpha_composite(a, (0, pair.height - a.height))
        pair.alpha_composite(b, (a.width + 6, pair.height - b.height))
        cells.append((pair, names[role]))
    hd.sheet(cells, 3, 'Ярмаркові господарі — 2×').save(path)


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    preview(os.path.join(here, 'fair_hosts_2x_preview.png'))
    if '--preview' in sys.argv:
        return
    for role in range(6):
        paint_host(role).save(os.path.join(OUT, 'fair_host_%d.png' % role))
        print('written fair_host_%d.png' % role)


if __name__ == '__main__':
    main()
