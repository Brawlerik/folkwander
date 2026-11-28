"""
Скіни міщан — окремо від сільських (skins_gen.py): у місті не ходять у вінках, плахтах і постолах.
Лице, волосся, вуса й борода малюються тим самим skins_gen.paint_head (щоб SettlerFace і міміка працювали так само),
а одяг — свій, за станом:

  craft   — ремісники: сорочка з дрібною вишивкою коміра, шкіряний чи полотняний фартух, закасані рукави, сукняна шапка;
            жінки — шнурований корсет, проста спідниця, білий фартух, полотняний чепець;
  trade   — крамарі й шинкарі: жупан із рядом ґудзиків, смугастий пояс, сап'янці; жінки — суконна юпка з хутряною
            облямівкою, спідниця з галуном, очіпок, намисто;
  rich    — купці, золотарі, судді: кунтуш із золотим шитвом поверх жупана, хутряна шапка-кучма, литий пояс;
            жінки — парча, перли, оксамитовий очіпок із золотом;
  learned — писарі, лікарі, вчителі, поштарі: довгий чорний чи темний сурдут, білий виложистий комір, панчохи й черевики
            з пряжками; жінки — темна сукня з білим коміром, білий чепець;
  labor   — вантажники, прибиральники, ліхтарники, лазники: груба куртка-свитка з латками, мотузяний пояс, полотняна шапка;
            жінки — сіра спідниця, підтикана запаска, хустка.
Старі — темний довгий одяг (діди — у сурдуті, баби — сукня, очіпок і шаль), діти — міська куртка чи сукенка з фартушком.

Розкладка UV — та сама, що в SettlerModel (64×80 одиниць, 2 текселі на одиницю).
Імена: city_<стан>_<m|f>_<0..7>, city_<m|f>_old<0..7>, city_<m|f>_kid<0..7>.

Запуск:  python city_skins_gen.py            — усі скіни + прев'ю в %TMP%
         python city_skins_gen.py --preview  — лише прев'ю (у %TMP%), без запису в ресурси
"""
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import hd  # noqa: E402
import skins_gen as S  # noqa: E402
from skins_gen import C, mul, mix, lum, box, faces, CLEAR, LIGHT, TW, TH  # noqa: E402

OUT = S.OUT
GROUPS = ['craft', 'trade', 'rich', 'learned', 'labor']

# у місті люди з різних країв — шкіра й волосся з усіх наборів
SKIN_POOL = S.SKINS['default'] + S.SKINS['nord'][:4] + S.SKINS['tatar'][:2]
HAIR_POOL = S.HAIRS['default'] + S.HAIRS['nord'][:3] + ['#1e1612', '#2e2018']

GOLD, GOLD_D = C('#d8b040'), C('#a07a28')
WHITE = C('#f2eee6')
LINEN = C('#ece6d8')

COAT = {
    'trade': ['#2a3f73', '#5a1e24', '#2f5a3a', '#6a4a2a', '#3a2a4a', '#7a2a20', '#2a4a5a', '#4a4a52'],
    'rich': ['#8a1a24', '#1e3a7a', '#2a5a2a', '#5a1a5a', '#a06a1a', '#1e1e2a', '#7a3a1a', '#2a6a6a'],
    'learned': ['#1c1c22', '#24202a', '#2a2420', '#1e2430', '#202020', '#2a2a36', '#302420', '#1e2a26'],
    'labor': ['#6a5a48', '#5a5248', '#7a6a50', '#4a4238', '#6a4a36', '#585a50', '#7a5a3a', '#4e4a40'],
    'craft': ['#3a3a40', '#4a3a2a', '#2a2a30', '#5a4a3a', '#3a4030', '#40342c', '#2e3440', '#4a4036'],
}
# друга барва (підбій кунтуша, спідниця, жупан під кунтушем)
SECOND = ['#c8a050', '#e8d8b0', '#7a1a20', '#d8c8a0', '#2a3a6a', '#b0242a', '#e0c070', '#8a6a3a']
APRON = ['#7a4a2a', '#c8bca0', '#6a3e22', '#ece6d8', '#5a3a22', '#d8d0bc', '#8a5a32', '#b0a080']
SKIRT = {
    'craft': ['#3a4a6a', '#6a2a2a', '#4a5a3a', '#5a4a3a', '#2a3a4a', '#7a5a2a', '#4a2a3a', '#3a3a3a'],
    'trade': ['#7a1a24', '#1e3a6a', '#2a5a3a', '#5a2a5a', '#8a5a1a', '#2a2a3a', '#6a2a1a', '#1e4a5a'],
    'rich': ['#9a1a2a', '#22408a', '#2a6a3a', '#6a1e6a', '#b07a1a', '#1a1a24', '#8a3a1a', '#2a7070'],
    'learned': ['#24242a', '#3a4a62', '#4a3a2a', '#1e2430', '#5a4a5a', '#30303a', '#3a5048', '#5a3a30'],
    'labor': ['#6a6258', '#5a5248', '#7a6a58', '#4e4a42', '#6a5040', '#5a5c52', '#706050', '#504a44'],
}
SASH = [['#b02a2a', '#d8b040', '#2a4a8a'], ['#2a6a3a', '#d8b040', '#b02a2a'], ['#5a1a5a', '#e0c070', '#1e1e2a'],
        ['#1e3a7a', '#e8e0c8', '#b02a2a'], ['#8a1a24', '#2a2a2a', '#d8b040'], ['#2a6a6a', '#e0c070', '#5a1e24'],
        ['#a06a1a', '#1e1e2a', '#e8e0c8'], ['#3a2a4a', '#d8b040', '#2f5a3a']]


def pal(lst, v, k=1):
    return C(lst[(v * k) % len(lst)])


class CityPerson(S.Person):
    def __init__(self, group, female, variant, old=False, child=False):
        super().__init__('naddnipro', female, variant, old=old, child=child)
        self.group = 'old' if old else 'kid' if child else group
        g, v = self.group, variant
        sx = 'f' if female else 'm'
        self.key = ('city_%s_%s_%d' % (g, sx, v)) if g not in ('old', 'kid') else ('city_%s_%s%d' % (sx, g, v))
        self.r = random.Random(self.key)
        self.t = S.Tex(self.key + 'tex')
        gi = GROUPS.index(group) if group in GROUPS else 0
        self.skin = C(SKIN_POOL[(v * 5 + gi * 3 + (1 if female else 0)) % len(SKIN_POOL)])
        self.hair = C(HAIR_POOL[(v * 7 + gi * 2 + (3 if female else 0)) % len(HAIR_POOL)])
        if old:
            self.hair = C('#d0ccc4' if v % 3 else '#a8a49c') if v % 2 == 0 or female else mix(self.hair, C('#c8c4bc'), 0.65)
            self.skin = mul(self.skin, 0.95)
        self.iris = C(S.IRIS[(v * 3 + gi + (2 if female else 0)) % len(S.IRIS)])
        # міщани: без оселедців і довгого гуцульського волосся; вуса — у більшості, борода — у купців і старих
        self.chub = False
        self.long = False
        self.moustache = not female and not child and (v % 4 != 2 or old)
        self.beard = not female and not child and (old and v in (3, 5, 7) or g == 'rich' and v % 3 == 0 or g == 'trade' and v == 5)
        self.stubble = not female and not child and not self.beard and g == 'labor' and v % 2 == 0
        self.droop = not female and g in ('rich', 'trade') and v % 3 == 1
        self.bald = not female and old and v in (2, 6)
        self.freckles = child and v % 3 == 0 or female and v == 4
        self.married = female and not child and (v % 2 == 1 or old or g == 'rich' or g == 'learned' and v % 4 != 2)
        self.vest = 'city'  # шар поверх тулуба є майже в усіх (жилет, кунтуш, свитка, корсет, шаль)
        p = self.p
        p['shirt'] = mul(LINEN, [1.0, 0.98, 1.01, 0.97, 1.0, 0.99, 1.02, 0.96][v])
        p['emb'] = pal(['#b8262a', '#1e1e1e', '#2a4a8a', '#b8262a', '#5a2a6a', '#1e1e1e', '#2a6a3a', '#a02020'], v)
        p['emb2'] = pal(['#1e1e1e', '#b8262a', '#b8262a', '#2a4a8a', '#c8a040', '#a02020', '#1e1e1e', '#2a4a8a'], v)
        cg = g if g in COAT else ('learned' if old else 'trade')
        p['coat'] = pal(COAT[cg], v, 3 if old else 1)
        if g == 'kid':
            p['coat'] = pal(COAT['trade'] + COAT['craft'], v, 3)
        p['coat2'] = pal(SECOND, v + gi)
        p['trou'] = pal(COAT['craft'], v + 2) if g in ('craft', 'labor', 'kid') else mul(pal(COAT['learned'], v), 1.3) if g in ('learned', 'old') else pal(
            ['#2a2a30', '#5a3a2a', '#2a3a5a', '#3a2a22', '#e0d8c0', '#2a2a2a', '#4a2a2a', '#3a3a3a'], v)
        p['apron'] = pal(APRON, v)
        sk = SKIRT.get(g, SKIRT['learned'] if old else SKIRT['craft'])
        p['skirt'] = pal(sk, v, 3 if g == 'kid' else 1)
        p['skirt2'] = pal(SECOND, v + 3)
        p['sash'] = [C(c) for c in SASH[(v + gi) % len(SASH)]]
        p['boots'] = (C('#c8902a') if v % 3 == 0 else C('#9a2a24') if v % 3 == 1 else C('#2a1e18')) if g in ('trade', 'rich') else C('#1e1a18') if g in ('learned', 'old') else C(
            ['#3a2a1e', '#2a1e18', '#4a3424', '#5a3a22'][v % 4])
        p['hat'] = pal(['#1e1e22', '#3a2a22', '#2a2a2a', '#4a3a2a', '#22262e', '#1e1a18', '#3a3030', '#2a2420'], v)
        p['fur'] = pal(['#3a2a22', '#2a2222', '#5a4232', '#1e1a18', '#6a4e36', '#2a2420', '#4a3a2a', '#e0d8c8'], v)
        p['cap'] = pal(['#6a5a48', '#3a4a6a', '#5a3a2a', '#2a3a2a', '#7a2a2a', '#4a4a4a', '#6a5030', '#3a3a50'], v)
        self.apron = female and g in ('craft', 'labor', 'kid') or not female and g == 'craft'
        self.necklace = female and (g in ('trade', 'rich') or g == 'kid' and v % 2 == 0 or g == 'craft' and v % 3 == 0)
        self.rolled = g in ('craft', 'labor') and v % 2 == 0  # закасані рукави
        self.longcoat = not female and (g in ('learned', 'rich', 'old') or g == 'trade' and v % 2 == 0)
        self.shoes = g in ('learned', 'old') or female and g in ('rich', 'trade') or g == 'kid' and v % 2 == 1
        self.barefoot = False
        self.postoly = False
        self.long_shirt = False

    # ------------------------------------------------------------ шапки (для Java — так само в SettlerModel.townHats)
    def hats(self):
        """(brim, crown, cap) для чоловіків."""
        if self.female or self.child:
            return False, False, False
        g, st = self.group, self.variant % 4
        if g == 'rich':
            return False, False, st != 2
        if g == 'learned':
            return st in (0, 1), st in (0, 1), False
        if g == 'old':
            return st == 0, st == 0, st in (1, 3)
        return st in (0, 3), st in (0, 3), st == 1


# ---------------------------------------------------------------- тулуб
def paint_body(img, P):
    t, p, g, v = P.t, P.p, P.group, P.variant
    shirt, coat = p['shirt'], p['coat']
    belt_top = 16

    def buttons(x, y, col):
        return x in (7, 8) and y % 3 == 1 and 3 <= y <= 15 and col

    def fn(f, x, y, fw, fh):
        if f == 'top':
            return t.linen(shirt, x, y) if g in ('craft', 'labor') else t.wool(coat, x, y)
        if f == 'bottom':
            return mul(t.wool(coat if P.longcoat or P.female else p['trou'], x, y), 0.85)
        m = min(x, fw - 1 - x)
        if P.female:
            return woman_body(f, x, y, fw, fh, m)
        if g == 'kid':
            # хлопчик: куртка з ґудзиками, з-під неї — сорочка, штани нижче пояса
            if y >= belt_top + 2:
                return t.wool(p['trou'], x, y)
            if f == 'front' and y <= 1 and 5 <= x <= 10:
                return WHITE
            if f == 'front' and x in (7, 8):
                return GOLD if y % 4 == 2 else mul(coat, 0.8)
            return t.wool(coat, x, y)
        # пояс
        if belt_top <= y < belt_top + 4 and g not in ('learned', 'old'):
            if g in ('trade', 'rich'):
                sh = p['sash']
                c = sh[(y - belt_top) % 3] if (y - belt_top) in (1, 2) else sh[0]
                if g == 'rich' and (x + y) % 4 == 0:
                    c = GOLD
                if f == 'front' and x in (11, 12) and y == belt_top + 3:
                    return mul(sh[1], 0.9)
                return c
            if g == 'labor':
                return mul(C('#a08a60'), 1.1 if (x + y) % 3 == 0 else 0.92)  # мотузка
            # шкіряний пасок із пряжкою
            if f == 'front' and x in (7, 8) and y in (belt_top + 1, belt_top + 2):
                return C('#c8b070')
            return mul(C('#3a2618'), 1.0 if y in (belt_top + 1, belt_top + 2) else 0.8)
        if g == 'craft':
            # сорочка, фартух від грудей, лямки
            if f == 'front' and y >= 5 and 2 <= x <= 13 and not (belt_top <= y < belt_top + 4):
                ap = p['apron']
                if x in (2, 13):
                    return mul(ap, 0.85)
                if y == 5:
                    return mul(ap, 1.1)
                if y >= belt_top + 4 and x % 5 == 0:
                    return mul(ap, 0.9)
                return t.leather(ap, x, y, fh) if lum(ap) < 140 else t.linen(ap, x, y, 'ap')
            if f == 'front' and y < 5 and x in (3, 12):
                return mul(p['apron'], 0.9)  # лямки
            if f == 'back' and y < belt_top and (x == y // 2 + 2 or x == fw - 3 - y // 2):
                return mul(p['apron'], 0.9)
            if y >= belt_top + 4:
                return t.wool(p['trou'], x, y)
            if f == 'front' and y in (0, 1) and 5 <= x <= 10:
                return p['emb'] if (x + y) % 2 == 0 else p['emb2']
            return t.linen(shirt, x, y)
        if g == 'labor':
            if y >= belt_top + 4:
                return t.wool(p['trou'], x, y)
            c = t.linen(mul(shirt, 0.93), x, y)
            if f == 'front' and y <= 3 and 6 <= x <= 9:
                return mul(shirt, 0.8)  # розхристаний комір
            return c
        # жупан / сурдут: суцільний, ряд ґудзиків, стоячий комір
        c = t.wool(coat, x, y)
        if f == 'front':
            if g == 'learned' or g == 'old':
                if y <= 1 and 4 <= x <= 11:
                    return WHITE  # виложистий комір
                if 2 <= y <= 5 and x in (6, 7, 8, 9) and g == 'learned' and v % 2 == 0:
                    return mul(WHITE, 0.96 if y < 5 else 0.9)  # брижі / «беффхен»
                b = buttons(x, y, mul(coat, 1.6) if g == 'learned' else C('#7a6a50'))
                if b:
                    return b
                if x in (7, 8) and y > 15:
                    return mul(coat, 0.75)
            else:
                if y <= 1 and 5 <= x <= 10:
                    return mul(p['coat2'], 1.0)  # комір жупана
                b = buttons(x, y, GOLD if g == 'rich' or v % 2 else C('#c0c0c0'))
                if b:
                    return b
                if x in (6, 9) and 3 <= y < belt_top and g == 'rich':
                    return GOLD_D  # шитво уздовж застібки
        if f in ('left', 'right') and y >= belt_top + 4:
            return mul(c, 0.92)
        return c

    def woman_body(f, x, y, fw, fh, m):
        sk = p['skirt']
        if y >= belt_top + 2:
            return t.wool(sk, x, y)
        if g in ('craft', 'labor', 'kid'):
            # біла сорочка, зверху — корсет (на шарі), декольте прикрите
            c = t.linen(shirt, x, y)
            if f == 'front' and y in (0, 1) and 4 <= x <= 11:
                return mul(p['emb'], 1) if (x + y) % 3 == 0 else c
            if P.necklace and f == 'front' and y == 3 + (1 if m >= 5 else 0) and m >= 2 and x % 2 == 0:
                return C(['#c8202a', '#e0303a'][x % 2])
            if belt_top <= y < belt_top + 2:
                return mul(p['coat2'], 0.9)
            return c
        if g == 'rich':
            # парча: золотий візерунок по барвистому полю, перли
            c = t.wool(sk, x, y)
            if (x * 2 + y) % 8 == 0 and (x // 4 + y // 4) % 2 == 0:
                c = mix(c, GOLD, 0.55)
            if f == 'front':
                if y <= 1 and 3 <= x <= 12:
                    return WHITE if x % 2 else C('#e8e0d0')  # мереживо
                if y in (3, 4) and m >= 2 and (x + y) % 2 == 0:
                    return C('#f4f0ea')  # перли
                if y == 6 and x in (7, 8):
                    return GOLD
            if belt_top <= y < belt_top + 2:
                return GOLD if x % 2 else GOLD_D
            return c
        if g == 'learned' or g == 'old':
            c = t.wool(sk, x, y)
            if f == 'front' and y <= 3 and 2 <= x <= 13 and (y <= 1 or m >= 3):
                return WHITE  # великий білий комір
            if f == 'front' and x in (7, 8) and y % 3 == 1 and y > 3:
                return mul(sk, 1.5)
            return c
        # trade: юпка поверх сорочки — на шарі; тут сорочка і намисто
        c = t.linen(shirt, x, y)
        if f == 'front' and P.necklace:
            for i, (yy, span) in enumerate(((2, 4), (3, 5), (4, 5))):
                if y == yy + (1 if m >= span else 0) and m >= 2 and (x + i) % 2 == 0:
                    return C(['#c8202a', '#e0303a', '#a8141e'][i])
            if v % 2 == 1 and y in (6, 7) and x in (7, 8):
                return GOLD if y == 6 else GOLD_D
        return c

    box(img, 16, 16, 8, 12, 4, fn)


def paint_arms(img, P):
    t, p, sk, g, v = P.t, P.p, P.skin, P.group, P.variant

    def hand(f, x, y):
        if f == 'front' and y >= 21 and x % 2 == 1:
            return mul(sk, 0.9)
        if y == 23:
            return mul(sk, 0.92)
        return mul(sk, t.noise('hand', x // 2, y, 0.02))

    def sleeve():
        if P.female:
            if g in ('trade',):
                return p['coat'], 'wool'
            if g == 'rich':
                return p['skirt'], 'brocade'
            if g in ('learned', 'old'):
                return p['skirt'], 'wool'
            return p['shirt'], 'linen'
        if g in ('craft',):
            return p['shirt'], 'linen'
        if g == 'labor':
            return p['coat'], 'wool'
        return p['coat'], 'wool'

    def fn(f, x, y, fw, fh):
        if f == 'bottom':
            return mul(sk, 0.85)
        if y >= 20:
            return hand(f, x, y)
        base, kind = sleeve()
        if P.rolled and y >= 11:
            if y in (11, 12):
                return mul(t.linen(p['shirt'], x, y), 0.95)  # закачаний рукав
            return mul(sk, t.noise('arm', x // 2, y // 2, 0.02))
        if f == 'top':
            return t.linen(base, x, y) if kind == 'linen' else t.wool(base, x, y)
        # манжети
        if 17 <= y <= 19:
            if g == 'rich' and not P.female:
                return t.fur(p['fur'], x, y) if v % 2 == 0 else GOLD if y == 18 else mul(p['coat2'], 1)
            if g in ('learned', 'old') or P.female and g == 'rich':
                return WHITE if y >= 18 else mul(WHITE, 0.9)
            if P.female and g == 'trade':
                return t.fur(p['fur'], x, y)
            if g in ('trade',):
                return mul(p['coat2'], 1.0 if y != 17 else 0.85)
        if kind == 'linen':
            c = t.linen(base, x, y)
            if y in (15, 16) and x % 2 == 0 or y in (10, 11) and x % 4 == 1:
                c = mul(c, 0.88)
            if not P.female and 2 <= y <= 3 and g == 'craft':
                return p['emb'] if x % 2 == 0 else c  # смужка на плечі
            return c
        c = t.wool(base, x, y)
        if kind == 'brocade' and ((x * 2 + y) % 6 == 0):
            c = mix(c, GOLD, 0.5)
        if P.female and g == 'rich' and y <= 6:
            c = mul(c, 1.08 if (x + y) % 3 else 0.9)  # буфи
        if g == 'labor' and not P.female and 8 <= y <= 11 and 2 <= x <= 5 and v % 3 == 0:
            return mul(p['coat'], 0.75)  # латка на лікті
        if f in ('right', 'left') and x in (0, 7):
            c = mul(c, 0.94)
        return c

    box(img, 40, 16, 4, 12, 4, fn)


def paint_legs(img, P):
    t, p, sk, g, v = P.t, P.p, P.skin, P.group, P.variant

    def boot(f, x, y, fh):
        b = p['boots']
        if y == fh - 1:
            return mul(b, 0.55)
        if y == fh - 2 and f == 'front':
            return mul(b, 0.8)
        if y == 16:
            return mul(b, 1.18)
        if f == 'front' and x in (2, 3) and y in (17, 18, 19):
            return mul(b, 1.25)
        return t.leather(b, x, y - 16, 8)

    def shoe(f, x, y, fh):
        b = C('#1e1a18') if not P.female or g in ('learned', 'old') else p['boots']
        if y >= 21:
            if f == 'front' and y == 21 and x in (3, 4):
                return C('#d8c070') if not P.female else mul(b, 1.3)  # пряжка
            return mul(b, 0.6 if y == fh - 1 else 1.0)
        stock = WHITE if g == 'learned' and v % 2 == 0 or P.female and g == 'rich' else C('#5a5a60') if not P.female else C('#d8d0c0')
        return t.linen(stock, x, y, 'st')

    def fn(f, x, y, fw, fh):
        if f == 'top':
            return t.wool(p['trou'], x, y)
        if f == 'bottom':
            return mul(p['boots'], 0.5)
        if P.shoes and y >= 14:
            return shoe(f, x, y, fh)
        if not P.shoes and y >= 16:
            return boot(f, x, y, fh)
        if P.female:
            return mul(t.linen(p['shirt'], x, y), 0.92)  # спідня сорочка
        if g == 'craft' and f == 'front' and y < 10:
            ap = p['apron']
            return t.leather(ap, x, y, 12) if lum(ap) < 140 else t.linen(ap, x, y, 'ap')  # фартух до колін
        if P.longcoat:
            # під полами — штани до колін, у вчених — панчохи нижче
            if g == 'learned' and y >= 10:
                return t.linen(WHITE if v % 2 == 0 else C('#5a5a60'), x, y, 'st')
            return t.wool(p['trou'], x, y)
        c = t.wool(p['trou'], x, y)
        if x % 4 == 1 and y < 14:
            c = mul(c, 0.9)
        if g == 'labor' and f == 'front' and 7 <= y <= 10 and 2 <= x <= 5 and v % 2 == 1:
            return mul(p['coat'], 0.85)  # латка на коліні
        if g in ('trade', 'rich') and f in ('right', 'left') and x in (3, 4) and v % 2 == 1:
            return GOLD_D  # лампас
        return c

    box(img, 0, 16, 4, 12, 4, fn)


def paint_coat(img, P):
    """Шар поверх тулуба (inflate .3): жилет, кунтуш, свитка, корсет, юпка, шаль."""
    t, p, g, v = P.t, P.p, P.group, P.variant
    kind = None
    if P.female:
        kind = {'craft': 'corset', 'labor': 'corset' if v % 2 else None, 'trade': 'jupka', 'rich': 'corset_gold' if v % 2 else None,
                'learned': None, 'old': 'shawl', 'kid': 'corset' if v % 2 == 0 else None}[g]
    else:
        kind = {'craft': 'zhylet' if v % 3 == 1 else None, 'labor': 'svyta' if v % 3 != 2 else None, 'trade': 'kuntush' if v % 2 == 1 else None,
                'rich': 'kuntush', 'learned': None, 'old': None, 'kid': None}[g]
    if kind is None:
        box(img, 16, 32, 8, 12, 4, lambda *a: CLEAR, light=False)
        return
    coat2 = p['coat2'] if g != 'rich' else mul(p['coat'], 1.25)

    def fn(f, x, y, fw, fh):
        if f in ('top', 'bottom'):
            return None
        m = min(x, fw - 1 - x)
        if kind == 'shawl':
            # шаль на плечах: трикутником на спину, кінці зав'язані спереду
            sh = mul(p['coat2'], 0.7) if lum(p['coat2']) > 150 else p['coat2']
            if f == 'back' and y <= 14 - abs(x - 7.5):
                return t.wool(sh, x, y) if y < 13 - abs(x - 7.5) else C('#e8e0d0')
            if f in ('left', 'right') and y <= 7:
                return t.wool(sh, x, y)
            if f == 'front' and (y <= 2 and m <= 4 or y <= 8 and m <= 2 - (y // 5) or y in (7, 8) and 6 <= x <= 9):
                return t.wool(sh, x, y)
            return None
        if kind in ('corset', 'corset_gold'):
            if y < 6 or y > 17:
                return None
            cc = p['coat'] if kind == 'corset' else mix(p['skirt'], C('#1e1e22'), 0.3)
            if f == 'front':
                if 6 <= x <= 9:
                    # шнурівка навхрест
                    return (WHITE if kind == 'corset' else GOLD) if (x + y) % 3 == 0 else None if 7 <= x <= 8 else mul(cc, 0.8)
                if y == 6:
                    return mul(cc, 1.15) if kind == 'corset' else GOLD
            if f in ('left', 'right') and y < 8:
                return None
            c = t.wool(cc, x, y)
            if kind == 'corset_gold' and (x + y) % 5 == 0:
                return GOLD_D
            return c
        if kind == 'jupka':
            # юпка: приталена куртка до стегон, хутряна облямівка застібки й поділу
            if f == 'front' and x in (7, 8) and y > 2:
                return t.fur(p['fur'], x, y)
            if y >= 20:
                return t.fur(p['fur'], x, y)
            if f == 'front' and y <= 4 and 5 <= x <= 10:
                return None  # виріз — видно намисто
            if 16 <= y <= 17:
                return mul(p['coat'], 0.8)
            return t.wool(p['coat'], x, y)
        if kind == 'kuntush':
            # кунтуш: відкритий спереду (видно жупан і пояс), відкидні рукави — по краях полотнища
            if f == 'front' and 4 < x < 11:
                return None
            if f == 'front' and x in (4, 11):
                return GOLD if g == 'rich' else mul(coat2, 1.2)
            if f == 'front' and y <= 3 and x in (3, 12):
                return t.fur(p['fur'], x, y) if g == 'rich' else mul(coat2, 1.1)
            if f in ('left', 'right') and y < 2:
                return None
            if 16 <= y <= 19:
                return None  # пояс поверх
            c = t.wool(coat2 if g != 'rich' else mix(p['coat2'], p['coat'], 0.35), x, y)
            if g == 'rich' and (x * 3 + y) % 9 == 0:
                c = mix(c, GOLD, 0.5)
            return c
        if kind == 'zhylet':
            if y > 15:
                return None
            if f == 'front':
                if 6 < x < 9:
                    return None
                if x in (6, 9):
                    return mul(p['coat'], 1.3)
                if x == 5 and y % 4 == 1:
                    return C('#b8a070')
            if f in ('left', 'right') and y < 3:
                return None
            return t.wool(p['coat'], x, y)
        if kind == 'svyta':
            # коротка груба свита: запах навскіс, латки
            if f == 'front' and abs(x - (8 - y // 6)) <= 0 and y < 16:
                return mul(p['coat'], 0.7)
            if 16 <= y <= 19:
                return None
            if f == 'back' and 4 <= x <= 7 and 6 <= y <= 9 and v % 2 == 0:
                return mul(p['coat'], 1.25)  # латка
            if f in ('left', 'right') and y < 2:
                return None
            return t.wool(p['coat'], x, y)
        return None

    box(img, 16, 32, 8, 12, 4, fn)


def paint_skirt(img, P):
    """Спідниця (0,48) 8×11×5. У чоловіків — поли довгого жупана / сурдута (якщо в моделі увімкнено)."""
    t, p, g, v = P.t, P.p, P.group, P.variant

    def fn(f, x, y, fw, fh):
        if f == 'top':
            return None
        if f == 'bottom':
            return mul(p['skirt'] if P.female else p['coat'], 0.6)
        if not P.female:
            c = t.wool(p['coat'], x, y)
            if f == 'front' and x in (7, 8):
                return mul(p['coat'], 0.7)  # розріз піл
            if f == 'front' and x in (6, 9) and g == 'rich':
                return GOLD_D
            if y >= fh - 2:
                return mul(p['coat'], 0.85) if g != 'rich' else t.fur(p['fur'], x, y)
            if x % 5 == 0:
                c = mul(c, 0.9)
            return c
        sk = p['skirt']
        hem = y >= fh - 3
        if P.apron and f == 'front' and 3 <= x <= 12:
            ap = C('#f0ebe0') if g != 'labor' else mul(C('#d8d0bc'), 0.95)
            if g == 'craft' and v % 2 == 1 and x % 3 == 0:
                return mul(p['emb'], 0.9)  # смугастий фартух
            if x in (3, 12):
                return mul(ap, 0.9)
            if y >= fh - 3 and (x + y) % 2 == 0 and g != 'labor':
                return C('#e0d8c8')  # мереживний край
            return t.linen(ap, x, y, 'ap')
        if g == 'rich':
            c = t.wool(sk, x, y)
            if (x * 2 + y) % 8 == 0 and (x // 4 + y // 4) % 2 == 0:
                c = mix(c, GOLD, 0.5)
            if hem:
                return GOLD if y == fh - 2 else GOLD_D
            return c
        if g == 'trade' and hem:
            return p['skirt2'] if y != fh - 2 else GOLD
        if g == 'labor' and y >= fh - 4 and f == 'front' and x % 4 == 1:
            return mul(sk, 0.8)
        if hem and g in ('craft', 'kid'):
            return mul(sk, 0.75) if y == fh - 2 else sk
        c = t.wool(sk, x, y)
        if x % 4 == 0:
            c = mul(c, 0.9)
        return c

    box(img, 0, 48, 8, 11, 5, fn)


def paint_hats(img, P):
    t, p, g, v = P.t, P.p, P.group, P.variant
    felt = p['hat']

    def brim(f, x, y, fw, fh):
        if f in ('top', 'bottom'):
            return mul(t.wool(felt, x, y), 0.8 if f == 'bottom' else 1.0)
        return mul(felt, 0.85)

    box(img, 26, 48, 9, 1, 9, brim)

    def crown(f, x, y, fw, fh):
        if f == 'top':
            return t.wool(felt, x, y)
        if y in (3, 4):
            # стрічка: у вчених — чорна, у крамарів — барвиста чи хутро
            return mul(felt, 0.6) if g in ('learned', 'old') else t.fur(p['fur'], x, y) if v % 2 else p['emb']
        return t.wool(felt, x, y)

    box(img, 40, 32, 6, 3, 6, crown)

    def cap(f, x, y, fw, fh):
        if g == 'rich' or g == 'old' and v % 2:
            # кучма: хутряний околиш, оксамитовий верх (у заможних — із золотим ґудзиком)
            if f == 'top':
                return GOLD if g == 'rich' and x in (7, 8) and y in (7, 8) else t.wool(p['coat2'] if g == 'rich' else C('#3a2a22'), x, y)
            if f == 'bottom':
                return mul(p['fur'], 0.6)
            return t.fur(p['fur'], x, y)
        # сукняна шапка / полотняний ковпак
        c = p['cap']
        if f == 'top':
            return t.wool(c, x, y)
        if f == 'bottom':
            return mul(c, 0.6)
        if y >= 4:
            return mul(c, 0.8)  # закочений край
        return t.wool(c, x, y)

    box(img, 0, 64, 8, 3, 8, cap)


def paint_hair_overlay(img, P):
    """Шар над головою: чепець, очіпок, хустка, коса зі стрічкою. Чоловіки — без шару."""
    t, hr, p, g, v = P.t, P.hair, P.p, P.group, P.variant
    ribbon = [C('#b02a2a'), C('#2a4a8a'), C('#2a6a3a'), C('#5a1a5a'), C('#c89030')][v % 5]

    def fn(f, x, y, fw, fh):
        if not P.female:
            return None
        if P.married:
            if g == 'rich':
                # оксамитовий очіпок із золотим шитвом і перлинами по краю
                vel = mix(p['skirt'], C('#1e1e22'), 0.25)
                if f == 'front':
                    return None if y >= 4 else C('#f4f0ea') if y == 3 and x % 2 == 0 else GOLD if y == 3 else t.wool(vel, x, y)
                if f in ('left', 'right'):
                    return t.wool(vel, x, y) if y < 12 else None
                c = t.wool(vel, x, y)
                return mix(c, GOLD, 0.6) if (x + y) % 5 == 0 else c
            if g == 'labor' or g == 'old' and v % 2:
                # хустка, зав'язана на потилиці
                sc = mul(p['skirt2'], 0.9) if g == 'labor' else C('#3a3030')
                if f == 'front':
                    return None if y >= 3 else t.linen(sc, x, y)
                if f in ('left', 'right'):
                    return t.linen(sc, x, y) if y < 10 else None
                if f == 'back':
                    return t.linen(sc, x, y) if y < 12 or 6 <= x <= 9 and y < 16 else None
                return t.linen(sc, x, y)
            # білий чепець із мереживною облямівкою
            w = WHITE if g != 'trade' else mix(WHITE, p['coat'], 0.08)
            if f == 'front':
                if y >= 4:
                    return None
                return C('#e0d8c8') if y == 3 and x % 2 == 0 else t.linen(w, x, y)
            if f in ('left', 'right'):
                return t.linen(w, x, y) if y < 12 else C('#e0d8c8') if y == 12 and x % 2 == 0 else None
            if f == 'back':
                return mul(t.linen(w, x, y), 0.95) if y < 13 else None
            return t.linen(w, x, y)
        # дівчина: стрічка навколо голови, коса позаду зі стрічкою
        if f == 'front':
            return ribbon if y == 1 else None
        if f in ('left', 'right'):
            return ribbon if y == 1 else None
        if f == 'back':
            if y == 1:
                return ribbon
            if 6 <= x <= 9 and y >= 2:
                if y >= 14:
                    return ribbon if y < 15 else mul(hr, 0.9)
                return mul(hr, 1.15 if (x + y) % 4 < 2 else 0.85)
            return None
        if f == 'top':
            return None
        return None

    box(img, 32, 0, 8, 8, 8, fn)


def paint(P):
    img = Image.new('RGBA', (TW, TH), CLEAR)
    S.paint_head(img, P)
    paint_hair_overlay(img, P)
    paint_body(img, P)
    paint_arms(img, P)
    paint_legs(img, P)
    paint_coat(img, P)
    paint_skirt(img, P)
    paint_hats(img, P)
    return img


# ---------------------------------------------------------------- прев'ю
def bones(P):
    m = hd.M()
    up = m.bone('upper', None, (0, 12, 0))
    body = m.bone('body', 'upper', (0, -12, 0))

    def cube(b, uv, o, s, inf=0.0):
        m.cube(b, 'c', *o, *s, None, inflate=inf)
        b['cubes'][-1]['uv'] = uv

    cube(body, (16, 16), (-4, 0, -2), (8, 12, 4))
    cube(body, (16, 32), (-4, 0, -2), (8, 12, 4), 0.3)
    head = m.bone('head', 'upper', (0, -12, 0))
    cube(head, (0, 0), (-4, -8, -4), (8, 8, 8))
    cube(head, (24, 0), (-1, -4, -5), (2, 2, 1))
    cube(head, (32, 0), (-4, -8, -4), (8, 8, 8), 0.4)
    brim, crown, capv = P.hats()
    if brim:
        cube(head, (26, 48), (-4.5, -8.6, -4.5), (9, 1, 9), 0.6)
    if crown:
        cube(head, (40, 32), (-3, -11.5, -3), (6, 3, 6), 0.5)
    if capv:
        cube(head, (0, 64), (-4, -10, -4), (8, 3, 8), 0.7)
    ra = m.bone('right_arm', 'upper', (-5, -10, 0), (-0.1, 0, 0.08))
    cube(ra, (40, 16), (-3, -2, -2), (4, 12, 4))
    la = m.bone('left_arm', 'upper', (5, -10, 0), (0.1, 0, -0.08))
    cube(la, (40, 16), (-1, -2, -2), (4, 12, 4))
    rl = m.bone('right_leg', None, (-1.9, 12, 0))
    cube(rl, (0, 16), (-2, 0, -2), (4, 12, 4))
    ll = m.bone('left_leg', None, (1.9, 12, 0))
    cube(ll, (0, 16), (-2, 0, -2), (4, 12, 4))
    if P.female or P.longcoat:
        sk = m.bone('skirt', None, (0, 12, 0))
        cube(sk, (0, 48), (-4, -2, -2.5), (8, 11, 5), 0.35)
    return m.B


def preview(people, path, title):
    cells = []
    for P in people:
        a = hd.render(bones(P), P.img, yaw=-28, pitch=10, ppu=7)
        b = hd.render(bones(P), P.img, yaw=152, pitch=10, ppu=7)
        pair = Image.new('RGBA', (a.width + b.width + 6, max(a.height, b.height)), (0, 0, 0, 0))
        pair.alpha_composite(a, (0, pair.height - a.height))
        pair.alpha_composite(b, (a.width + 6, pair.height - b.height))
        cells.append((pair, P.key.replace('city_', '')))
    hd.sheet(cells, 8, title).save(path)


def people():
    out = []
    for g in GROUPS:
        for female in (False, True):
            for v in range(8):
                out.append(CityPerson(g, female, v))
    for female in (False, True):
        for v in range(8):
            out.append(CityPerson('trade', female, v, old=True))
            out.append(CityPerson(GROUPS[v % len(GROUPS)], female, v, child=True))
    return out


def main():
    only_preview = '--preview' in sys.argv
    ps = people()
    bad = []
    for P in ps:
        P.img = paint(P)
        ok, eye, brows, mouth = S.analyse(P.img)
        if not ok or eye != 3 or not brows or mouth != 6:
            bad.append((P.key, ok, eye, brows, mouth))
        if not only_preview:
            P.img.save(os.path.join(OUT, P.key + '.png'))
    print('міщанських скінів:', len(ps), '; лиця з відхиленнями:', len(bad))
    for b in bad[:20]:
        print('  ', b)
    tmp = os.environ.get('TMP', os.path.dirname(os.path.abspath(__file__)))
    men = [P for P in ps if P.group in GROUPS and not P.female]
    women = [P for P in ps if P.group in GROUPS and P.female]
    preview(men[0:24], os.path.join(tmp, 'city_skins_men_a.png'), 'Міщани: ремісники, крамарі, заможні')
    preview(men[24:40], os.path.join(tmp, 'city_skins_men_b.png'), 'Міщани: вчені й урядники, робітний люд')
    preview(women[0:24], os.path.join(tmp, 'city_skins_women_a.png'), 'Міщанки: ремісниці, крамарки, заможні')
    preview(women[24:40], os.path.join(tmp, 'city_skins_women_b.png'), 'Міщанки: вчені, робітниці')
    preview([P for P in ps if P.group in ('old', 'kid')], os.path.join(tmp, 'city_skins_old_kids.png'), 'Міські старі й діти')


if __name__ == '__main__':
    main()
