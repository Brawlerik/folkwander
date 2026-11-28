"""Значки старої мапи: 10 штук по 32×32 → textures/gui/old_map_icons.png (320×32).
Порядок = OldMap: VILLAGE, INN, POST, MILL, FAIR, FORESTER, FOREST, MASTER_FOREST, CITY, CAMP.
Малюємо заливками, потім один прохід чорнильного контуру — щоб усі значки були «з одного пера». Перезапускається.
"""
import math, os, sys
from PIL import Image, ImageDraw

S = 32
INK = (58, 38, 20, 255)
OUT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'textures', 'gui', 'old_map_icons.png')

WHITE = (238, 230, 208, 255); WHITE_SH = (204, 192, 166, 255)
STRAW = (214, 172, 92, 255); STRAW_SH = (170, 126, 58, 255); STRAW_HI = (238, 204, 128, 255)
LOG = (140, 92, 52, 255); LOG_SH = (104, 66, 36, 255); LOG_HI = (172, 120, 72, 255)
WIN = (92, 132, 164, 255); WIN_FR = (60, 80, 110, 255)
DOOR = (92, 58, 30, 255)
RED = (176, 44, 32, 255); RED_SH = (128, 30, 22, 255); RED_HI = (214, 84, 60, 255)
BLUE = (64, 96, 150, 255); BLUE_HI = (110, 146, 196, 255)
GOLD = (232, 184, 52, 255); GOLD_SH = (176, 128, 30, 255); GOLD_HI = (255, 230, 120, 255)
STONE = (168, 166, 156, 255); STONE_SH = (124, 122, 114, 255); STONE_HI = (198, 196, 186, 255)
LEAF = (78, 120, 56, 255); LEAF_SH = (52, 86, 40, 255); LEAF_HI = (118, 156, 74, 255)
DARK = (40, 70, 36, 255); DARK_SH = (26, 48, 26, 255); DARK_HI = (66, 104, 52, 255)
SPRUCE = (52, 92, 62, 255); SPRUCE_SH = (34, 64, 44, 255)
BARK = (98, 66, 38, 255)
PAPER = (240, 226, 190, 255); PAPER_SH = (206, 186, 142, 255)
FIRE = (242, 140, 40, 255); FIRE_HI = (255, 214, 90, 255)
CANVAS = (226, 214, 180, 255); CANVAS_SH = (184, 168, 130, 255)
GROUND = (150, 126, 82, 255)


class Icon:
    def __init__(self):
        self.im = Image.new('RGBA', (S, S), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.im)
        self.noink = set()

    def px(self, x, y, c):
        if 0 <= x < S and 0 <= y < S:
            self.im.putpixel((x, y), c)

    def rect(self, x0, y0, x1, y1, c):
        self.d.rectangle([x0, y0, x1, y1], fill=c)

    def poly(self, pts, c):
        self.d.polygon(pts, fill=c)

    def line(self, x0, y0, x1, y1, c, w=1):
        self.d.line([x0, y0, x1, y1], fill=c, width=w)

    def ell(self, x0, y0, x1, y1, c):
        self.d.ellipse([x0, y0, x1, y1], fill=c)

    def outline(self):
        a = self.im.copy()
        for y in range(S):
            for x in range(S):
                if a.getpixel((x, y))[3] != 0:
                    continue
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < S and 0 <= ny < S and a.getpixel((nx, ny))[3] != 0 and a.getpixel((nx, ny)) != INK:
                        self.im.putpixel((x, y), INK)
                        break
        return self.im


def hata(ic, x, y, w, h, roof_h, chimney=True):
    """Біла хата під солом'яною стріхою: (x, y) — лівий нижній кут стіни."""
    ic.rect(x, y - h, x + w, y, WHITE)
    ic.rect(x, y - h, x + 1, y, WHITE_SH)
    ic.line(x, y, x + w, y, (176, 150, 110, 255))  # призьба
    # вікно з синьою рамою
    wx = x + w // 2 + 1
    ic.rect(wx, y - h + 2, wx + 2, y - h + 4, WIN)
    ic.px(wx + 1, y - h + 2, WIN_FR); ic.px(wx + 1, y - h + 3, WIN_FR); ic.px(wx + 1, y - h + 4, WIN_FR)
    # двері
    ic.rect(x + 2, y - h + 2, x + 3, y - 1, DOOR)
    # стріха
    top = y - h - roof_h
    ic.poly([(x - 2, y - h), (x + w + 2, y - h), (x + w - 1, top), (x + 1, top)], STRAW)
    ic.line(x - 2, y - h, x + w + 2, y - h, STRAW_SH)
    for i in range(x, x + w + 1, 2):
        ic.px(i, y - h - 1, STRAW_SH)
    ic.line(x + 2, top, x + w - 2, top, STRAW_HI)
    if chimney:
        ic.rect(x + w - 3, top - 2, x + w - 2, top, WHITE_SH)


def spruce(ic, x, y, h, c=SPRUCE, sh=SPRUCE_SH):
    """Ялинка: x — стовбур, y — низ."""
    ic.rect(x, y - 2, x, y, BARK)
    tiers = max(2, h // 4)
    for t in range(tiers):
        base = y - 2 - t * (h - 2) // tiers
        half = max(1, (tiers - t) * 2 + 1)
        top = base - (h - 2) // tiers - 2
        ic.poly([(x - half, base), (x + half, base), (x, top)], c)
        ic.line(x, base, x + half, base, sh)
        ic.line(x, top + 1, x + half, base, sh)


def oak(ic, cx, cy, r, c=LEAF, sh=LEAF_SH, hi=LEAF_HI, trunk=3):
    ic.rect(cx - 1 + (1 if r < 4 else 0), cy + r - 2, cx, cy + r + trunk, BARK)
    ic.ell(cx - r, cy - r, cx + r, cy + r, c)
    ic.ell(cx - r + 1, cy - r // 3, cx + r, cy + r, sh)
    ic.ell(cx - r + 1, cy - r, cx + r - 2, cy + r // 3, c)
    ic.ell(cx - r + 2, cy - r + 1, cx - r // 4, cy - r // 4, hi)


def village():
    ic = Icon()
    # одна хата — як на старих мапах: стіна, стріха, вікно й димок
    hata(ic, 7, 25, 17, 9, 9)
    return ic.outline()

def inn():
    ic = Icon()
    # пивний кухоль із піною
    ic.rect(7, 9, 21, 28, GOLD)
    ic.rect(7, 9, 9, 28, GOLD_HI)
    ic.rect(18, 9, 21, 28, GOLD_SH)
    for x in (11, 15):
        ic.line(x, 11, x, 26, GOLD_SH)
    ic.rect(6, 27, 22, 29, LOG_SH)          # дерев'яний обідок знизу
    ic.rect(6, 9, 22, 10, LOG_SH)
    # вушко
    ic.rect(22, 12, 27, 14, LOG); ic.rect(25, 14, 27, 23, LOG); ic.rect(22, 22, 27, 24, LOG)
    # піна шапкою, що стікає
    ic.ell(5, 3, 13, 10, WHITE); ic.ell(10, 2, 18, 9, WHITE); ic.ell(15, 4, 23, 10, WHITE)
    ic.rect(8, 9, 10, 13, WHITE); ic.px(9, 14, WHITE)
    ic.px(9, 4, (255, 255, 248, 255)); ic.px(13, 3, (255, 255, 248, 255))
    ic.px(19, 7, WHITE_SH); ic.px(16, 8, WHITE_SH)
    return ic.outline()

def post():
    ic = Icon()
    # лише лист: конверт зі сургучем
    ic.rect(2, 8, 29, 26, PAPER)
    ic.rect(2, 22, 29, 26, PAPER_SH)
    ic.poly([(2, 8), (29, 8), (15, 19)], (226, 208, 166, 255))
    ic.line(2, 8, 15, 19, PAPER_SH); ic.line(29, 8, 16, 19, PAPER_SH)
    ic.line(2, 26, 12, 18, PAPER_SH); ic.line(29, 26, 19, 18, PAPER_SH)
    ic.ell(11, 15, 19, 23, RED)
    ic.ell(13, 17, 17, 21, RED_SH)
    ic.px(14, 17, RED_HI); ic.px(13, 18, RED_HI)
    return ic.outline()

def mill():
    ic = Icon()
    # пагорбок
    ic.ell(4, 25, 28, 34, GROUND)
    # корпус вітряка: зруб, що звужується, на ньому шатровий дах
    ic.poly([(10, 27), (22, 27), (20, 13), (12, 13)], LOG)
    for y in range(15, 27, 2):
        ic.line(11, y, 21, y, LOG_SH)
    ic.poly([(10, 13), (22, 13), (16, 7)], STRAW)
    ic.line(16, 7, 22, 13, STRAW_SH)
    ic.rect(15, 21, 17, 26, DOOR)
    ic.line(16, 27, 16, 30, LOG_SH)  # сходи
    # крила — чотири ґратчасті лопаті навхрест: полотно на рамі збоку від махового вала
    hub = (16, 12)
    for ang in (40, 130, 220, 310):
        a = math.radians(ang)
        ux, uy = math.cos(a), math.sin(a)
        nx, ny = -uy, ux
        def P(k, o):
            return (round(hub[0] + ux * k + nx * o), round(hub[1] + uy * k + ny * o))
        ic.poly([P(4, 0), P(14, 0), P(14, 4), P(4, 4)], CANVAS)
        for k in (6, 8, 10, 12):
            ic.line(*P(k, 0), *P(k, 4), CANVAS_SH)
        ic.line(*P(4, 4), *P(14, 4), CANVAS_SH)
        ic.line(*P(0, 0), *P(15, 0), BARK)
    ic.rect(15, 11, 17, 13, GOLD_SH); ic.px(16, 12, GOLD)
    return ic.outline()


def tent(ic, x, y, w, h, c, c_hi, flag):
    ic.poly([(x, y), (x + w, y), (x + w // 2, y - h)], WHITE)
    for k in range(0, w + 1, 4):
        ic.poly([(x + k, y), (x + min(w, k + 2), y), (x + w // 2, y - h)], c)
    ic.poly([(x + w // 2 - 2, y), (x + w // 2 + 2, y), (x + w // 2, y - 5)], (70, 40, 24, 255))
    ic.line(x + w // 2, y - h, x + w // 2, y - h - 5, BARK)
    ic.poly([(x + w // 2 + 1, y - h - 5), (x + w // 2 + 5, y - h - 4), (x + w // 2 + 1, y - h - 3)], flag)


def fair():
    ic = Icon()
    tent(ic, 13, 22, 18, 13, BLUE, BLUE_HI, GOLD)
    tent(ic, 1, 28, 18, 15, RED, RED_HI, BLUE)
    # прилавок із гарбузами
    ic.rect(20, 25, 30, 28, LOG)
    ic.ell(21, 22, 24, 25, (226, 132, 40, 255)); ic.ell(25, 22, 28, 25, GOLD)
    return ic.outline()


def forester():
    ic = Icon()
    spruce(ic, 25, 30, 26)
    # зруб лісника
    ic.rect(2, 17, 19, 29, LOG)
    for y in range(18, 30, 2):
        ic.line(2, y, 19, y, LOG_SH)
    for y in range(17, 30, 2):
        ic.px(1, y, LOG_HI); ic.px(20, y, LOG_HI)  # виступи колод
    ic.poly([(0, 17), (21, 17), (10, 7)], (110, 74, 44, 255))
    ic.line(10, 7, 21, 17, LOG_SH)
    for i in range(3, 18, 3):
        ic.px(i, 15, LOG_HI)
    ic.rect(12, 22, 15, 29, DOOR)
    ic.rect(4, 20, 7, 23, (230, 190, 90, 255))
    # сокира в колоді
    ic.rect(4, 29, 9, 31, LOG_HI)
    ic.line(7, 26, 8, 29, BARK); ic.rect(5, 25, 7, 26, STONE_HI)
    return ic.outline()


def forest():
    ic = Icon()
    spruce(ic, 7, 28, 22, SPRUCE, SPRUCE_SH)
    spruce(ic, 25, 26, 20, (60, 104, 70, 255), SPRUCE_SH)
    oak(ic, 16, 15, 8)
    ic.rect(12, 29, 20, 30, LEAF_SH)
    return ic.outline()


def master_forest():
    ic = Icon()
    # пуща: густий гурт старих темних дерев, вищий і ширший за звичайний ліс
    spruce(ic, 4, 27, 20, DARK, DARK_SH)
    spruce(ic, 28, 27, 22, DARK, DARK_SH)
    oak(ic, 10, 12, 7, DARK, DARK_SH, DARK_HI, 5)
    oak(ic, 22, 11, 8, DARK, DARK_SH, DARK_HI, 6)
    oak(ic, 16, 16, 9, (48, 82, 42, 255), DARK_SH, DARK_HI, 6)
    ic.rect(4, 29, 28, 30, DARK_SH)
    return ic.outline()

def city():
    ic = Icon()
    # церква з банею позаду
    ic.rect(13, 6, 19, 16, WHITE)
    ic.ell(12, 1, 20, 9, GOLD); ic.ell(13, 4, 19, 9, GOLD_SH); ic.px(14, 3, GOLD_HI)
    ic.line(16, 0, 16, 1, GOLD)
    # мур
    ic.rect(4, 16, 28, 30, STONE)
    for y in range(18, 30, 3):
        for x in range(4 + (y % 2) * 2, 28, 4):
            ic.line(x, y, x + 2, y, STONE_SH)
    for x in range(5, 28, 3):
        ic.rect(x, 14, x + 1, 15, STONE)
    ic.rect(4, 29, 28, 30, STONE_SH)
    # вежі з червоними шатрами
    for tx in (1, 24):
        ic.rect(tx, 12, tx + 7, 30, STONE_HI)
        ic.rect(tx + 5, 12, tx + 7, 30, STONE_SH)
        ic.poly([(tx - 1, 12), (tx + 8, 12), (tx + 3, 3)], RED)
        ic.line(tx + 4, 4, tx + 8, 12, RED_SH)
        ic.rect(tx + 3, 17, tx + 4, 20, (40, 30, 24, 255))
    # брама
    ic.rect(13, 21, 19, 30, DOOR)
    ic.ell(13, 18, 19, 24, DOOR)
    ic.line(16, 20, 16, 30, (60, 36, 18, 255))
    ic.px(5, 2, BLUE); ic.px(6, 2, GOLD); ic.px(5, 3, BLUE); ic.px(6, 3, GOLD); ic.line(4, 2, 4, 5, BARK)
    return ic.outline()


def camp():
    ic = Icon()
    # чумацький віз під напнутою ряднинoю
    ic.poly([(3, 20), (22, 20), (20, 9), (5, 9)], CANVAS)
    ic.ell(3, 5, 22, 14, CANVAS)
    for x in (8, 13, 18):
        ic.line(x, 7, x, 20, CANVAS_SH)
    ic.rect(1, 20, 24, 23, LOG)
    ic.line(24, 22, 30, 25, LOG_SH)  # дишло
    for wx in (6, 19):
        ic.ell(wx - 4, 21, wx + 4, 29, LOG_SH)
        ic.ell(wx - 2, 23, wx + 2, 27, (0, 0, 0, 0))
        ic.line(wx - 3, 25, wx + 3, 25, LOG_SH); ic.line(wx, 22, wx, 28, LOG_SH)
    # вогнище
    ic.line(24, 31, 31, 28, BARK); ic.line(24, 28, 31, 31, BARK)
    ic.poly([(25, 29), (30, 29), (28, 21)], FIRE)
    ic.poly([(26, 29), (29, 29), (27, 24)], FIRE_HI)
    return ic.outline()


def aged(im):
    """Барви — як вицвіла акварель під чорнилом: ближче до сепії, менш насичені."""
    out = im.copy()
    for y in range(S):
        for x in range(S):
            r, g, b, a = im.getpixel((x, y))
            if a == 0 or (r, g, b, a) == INK:
                continue
            l = (r * 30 + g * 59 + b * 11) / 100
            sr, sg, sb = l * 1.07 + 8, l * .95 + 4, l * .74
            k = .42
            out.putpixel((x, y), (min(255, round(r * (1 - k) + sr * k)), min(255, round(g * (1 - k) + sg * k)), min(255, round(b * (1 - k) + sb * k)), a))
    return out


def main():
    icons = [aged(i) for i in (village(), inn(), post(), mill(), fair(), forester(), forest(), master_forest(), city(), camp())]
    sheet = Image.new('RGBA', (S * len(icons), S), (0, 0, 0, 0))
    for i, im in enumerate(icons):
        sheet.paste(im, (i * S, 0))
    sheet.save(OUT)
    if len(sys.argv) > 1:
        bg = Image.new('RGBA', sheet.size, (232, 214, 170, 255))
        bg.alpha_composite(sheet)
        bg.resize((sheet.width * 6, sheet.height * 6), Image.NEAREST).save(sys.argv[1])


if __name__ == '__main__':
    main()
