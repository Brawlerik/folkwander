# Мальовані вивіски цехів 32x32 (дошка в текстурі — x 4..27, y 6..29, як у моделі sign_*): різьблена рамка
# з позолоченими кутами, поле кольору ремесла з волокнами дерева, знак ~16x16 з обведенням, світлом і тінню.
# Імпортує city_decor_gen.py: paint(kind) -> Image 32x32. Окремо: python blockbench/shop_signs32.py out.png — аркуш.
import math, random, sys
from PIL import Image, ImageDraw

INK = (34, 24, 18)
FIELD = {'bread': (226, 206, 158), 'boot': (140, 168, 140), 'mug': (146, 44, 38), 'bottle': (54, 90, 70), 'scissors': (64, 84, 136),
         'pot': (222, 200, 152), 'book': (104, 64, 104), 'anvil': (196, 122, 62)}
X0, Y0, X1, Y1 = 4, 6, 27, 29


class S:
    def __init__(s, field):
        s.im = Image.new('RGB', (32, 32), field)
        s.d = ImageDraw.Draw(s.im)
        s.field = field
        s.mark = set()  # пікселі знака (для обведення й світлотіні)

    def p(s, x, y, c, mark=True):
        if X0 + 3 <= x <= X1 - 3 and Y0 + 3 <= y <= Y1 - 3:
            s.im.putpixel((x, y), c)
            if mark:
                s.mark.add((x, y))

    def layer(s, draw):
        """Намалювати фігуру на окремому шарі й перенести як знак."""
        m = Image.new('L', (32, 32), 0)
        draw(ImageDraw.Draw(m))
        return [(x, y) for y in range(32) for x in range(32) if m.getpixel((x, y))]

    def fill(s, pts, c):
        for (x, y) in pts:
            s.p(x, y, c)

    def shade(s, pts, c, light=36, dark=40):
        """Залити з об'ємом: світлий верх і лівий край, тінь внизу й праворуч."""
        ps = set(pts)
        for (x, y) in pts:
            v = c
            if (x, y - 1) not in ps or (x - 1, y) not in ps and (x, y - 2) not in ps:
                v = tuple(min(255, k + light) for k in c)
            elif (x, y + 1) not in ps or (x + 1, y) not in ps:
                v = tuple(max(0, k - dark) for k in c)
            s.p(x, y, v)


def ell(x0, y0, x1, y1, w=None):
    return lambda d: d.ellipse([x0, y0, x1, y1], fill=None if w else 255, outline=255 if w else None, width=w or 1)


def poly(pts):
    return lambda d: d.polygon(pts, fill=255)


def rect(x0, y0, x1, y1):
    return lambda d: d.rectangle([x0, y0, x1, y1], fill=255)


def line(pts, w=1):
    return lambda d: d.line(pts, fill=255, width=w)


# ---------------------------------------------------------------- знаки
def bread(s):
    # крендель — знак пекарів: товстий джгут, дві петлі й перехрест, рум'яний, з сіллю
    pts = s.layer(lambda d: (d.ellipse([8, 11, 23, 25], outline=255, width=3), d.line([(11, 23), (19, 14)], fill=255, width=3),
                             d.line([(20, 23), (12, 14)], fill=255, width=3)))
    s.shade(pts, (190, 118, 52), 46, 50)
    for (x, y) in pts:
        if (x * 7 + y * 5) % 13 == 0:
            s.p(x, y, (246, 238, 220))


def boot(s):
    pts = s.layer(poly([(10, 10), (16, 10), (16, 20), (21, 21), (23, 23), (23, 25), (10, 25)]))
    s.shade(pts, (112, 66, 36))
    s.fill(s.layer(rect(10, 25, 23, 26)), (40, 28, 22))  # підошва
    s.fill(s.layer(rect(10, 24, 12, 26)), (60, 40, 26))  # каблук
    s.fill(s.layer(rect(9, 10, 17, 11)), (150, 96, 54))  # халява
    for y in range(13, 24, 2):  # шов
        s.p(15, y, (220, 196, 150))
    s.p(12, 15, (196, 170, 70)); s.p(12, 18, (196, 170, 70))  # застібки


def mug(s):
    body = s.layer(rect(10, 13, 19, 25))
    s.shade(body, (204, 152, 64))
    for y in (15, 23):  # обручі
        s.fill(s.layer(rect(10, y, 19, y)), (90, 64, 40))
    s.fill(s.layer(ell(18, 15, 23, 22, 2)), (176, 126, 52))  # вухо
    foam = s.layer(lambda d: (d.ellipse([9, 9, 13, 14], fill=255), d.ellipse([12, 8, 17, 13], fill=255), d.ellipse([16, 9, 20, 14], fill=255)))
    s.shade(foam, (238, 234, 222), 14, 30)
    s.p(14, 17, (240, 220, 150)); s.p(14, 18, (240, 220, 150))


def bottle(s):
    s.fill(s.layer(rect(14, 8, 17, 9)), (120, 86, 52))  # корок
    neck = s.layer(rect(14, 10, 17, 14))
    s.shade(neck, (140, 196, 186))
    body = s.layer(ell(9, 13, 22, 26))
    s.shade(body, (140, 196, 186), 30, 30)
    liquid = [(x, y) for (x, y) in body if y >= 19]
    s.shade(liquid, (176, 44, 60), 30, 40)
    for (x, y) in ((11, 16), (12, 15), (11, 17)):
        s.p(x, y, (240, 252, 250))  # полиск
    s.fill(s.layer(rect(13, 20, 18, 23)), (236, 226, 196))  # етикетка
    s.fill(s.layer(rect(14, 21, 17, 21)), (110, 60, 40))
    s.fill(s.layer(rect(14, 22, 16, 22)), (150, 120, 90))


def scissors(s):
    blades = s.layer(lambda d: (d.line([(10, 9), (17, 19)], fill=255, width=2), d.line([(21, 9), (14, 19)], fill=255, width=2)))
    s.shade(blades, (196, 202, 212), 30, 60)
    s.p(15, 16, (60, 60, 66)); s.p(16, 16, (60, 60, 66))  # гвинт
    rings = s.layer(lambda d: (d.ellipse([9, 19, 15, 25], outline=255, width=2), d.ellipse([16, 19, 22, 25], outline=255, width=2)))
    s.shade(rings, (70, 70, 80), 30, 20)


def pot(s):
    # глечик: вузька шийка, пузо з поливою й орнаментом-хвилькою
    body = s.layer(lambda d: (d.ellipse([9, 14, 22, 26], fill=255), d.rectangle([13, 9, 18, 15], fill=255), d.rectangle([12, 8, 19, 9], fill=255)))
    s.shade(body, (180, 94, 54), 40, 46)
    for x in range(10, 22):
        y = 19 + (1 if (x // 2) % 2 else 0)
        s.p(x, y, (236, 210, 150))
        s.p(x, 22, (60, 90, 60) if x % 3 == 0 else (236, 210, 150))
    s.fill(s.layer(ell(19, 11, 24, 18, 2)), (160, 82, 46))  # вухо


def book(s):
    pages = s.layer(poly([(8, 13), (15, 12), (16, 13), (17, 12), (24, 13), (24, 24), (17, 23), (16, 24), (15, 23), (8, 24)]))
    s.shade(pages, (238, 230, 206), 12, 36)
    s.fill(s.layer(poly([(8, 24), (15, 23), (16, 25), (17, 23), (24, 24), (24, 25), (8, 25)])), (120, 40, 40))  # оправа
    for y in range(15, 23, 2):
        for x in range(10, 15):
            if (x + y) % 5:
                s.p(x, y, (70, 60, 50))
        for x in range(18, 23):
            if (x * 3 + y) % 5:
                s.p(x, y, (70, 60, 50))
    s.p(10, 15, (170, 40, 40)); s.p(11, 15, (170, 40, 40))  # кіновар буквиці
    s.fill(s.layer(rect(19, 10, 19, 13)), (190, 40, 50))  # закладка


def anvil(s):
    a = s.layer(poly([(7, 14), (22, 14), (24, 15), (22, 17), (19, 17), (18, 20), (21, 23), (21, 25), (10, 25), (10, 23), (13, 20), (12, 17), (9, 17)]))
    s.shade(a, (70, 72, 80), 50, 30)
    # молот навскіс над ковадлом
    s.fill(s.layer(line([(13, 10), (20, 13)], 1)), (130, 88, 48))
    h = s.layer(poly([(18, 10), (21, 9), (23, 11), (20, 13)]))
    s.shade(h, (120, 122, 130), 40, 30)
    for (x, y) in ((10, 12), (8, 11), (12, 10)):
        s.p(x, y, (252, 200, 80), False)  # іскри


def paint(k):
    rnd = random.Random(k)
    f = FIELD[k]
    s = S(f)
    # поле з волокнами дерева
    for y in range(32):
        for x in range(32):
            g = math.sin(y * 0.9 + math.sin(x * 0.35) * 1.4)
            v = int(g * 5) + rnd.randint(-3, 3)
            s.im.putpixel((x, y), tuple(max(0, min(255, c + v)) for c in f))
    globals()[k](s)
    # обведення знака
    for (x, y) in list(s.mark):
        for (nx, ny) in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
            if (nx, ny) not in s.mark:
                s.p(nx, ny, INK, False)
    # рамка: темна різьблена смуга 2 px, світла фаска всередині, позолочені кутики з завитком
    for y in range(Y0, Y1 + 1):
        for x in range(X0, X1 + 1):
            e = min(x - X0, X1 - x, y - Y0, Y1 - y)
            if e <= 1:
                c = (70, 44, 24) if e == 0 else ((96, 64, 34) if (x + y) % 3 else (54, 34, 18))
                s.im.putpixel((x, y), c)
            elif e == 2:
                s.im.putpixel((x, y), (196, 156, 72) if (y == Y0 + 2 or x == X0 + 2) else (126, 90, 40))
    for (cx, cy, dx, dy) in ((X0, Y0, 1, 1), (X1, Y0, -1, 1), (X0, Y1, 1, -1), (X1, Y1, -1, -1)):
        for (i, j) in ((0, 0), (1, 0), (0, 1), (1, 1), (2, 0), (0, 2), (3, 3), (2, 3), (3, 2)):
            s.im.putpixel((cx + dx * i, cy + dy * j), (236, 196, 90) if (i + j) % 2 == 0 else (176, 132, 50))
    # загальна зернистість
    im = s.im.convert('RGBA')
    for y in range(32):
        for x in range(32):
            r, g, b, a = im.getpixel((x, y))
            n = rnd.randint(-3, 3)
            im.putpixel((x, y), (max(0, min(255, r + n)), max(0, min(255, g + n)), max(0, min(255, b + n)), 255))
    return im


KINDS = ['bread', 'boot', 'mug', 'bottle', 'scissors', 'pot', 'book', 'anvil']

if __name__ == '__main__':
    sh = Image.new('RGBA', (4 * 168 + 8, 2 * 168 + 8), (60, 56, 52, 255))
    for i, k in enumerate(KINDS):
        sh.paste(paint(k).crop((X0, Y0, X1 + 1, Y1 + 1)).resize((160, 160), Image.NEAREST), (8 + (i % 4) * 168, 8 + (i // 4) * 168))
    sh.save(sys.argv[1])
