# Афіші й оголошення 32x32 (модель poster_*: лице x 1..15, y 1..15 — у текстурі пікселі 2..29). Папір з плямами й
# надірваним краєм, цвяшки вгорі, заголовок кирилицею, малюнок посередині, рядки «тексту» внизу.
# Імпортує city_decor_gen.py: paint(kind) -> Image 32x32. Окремо: python blockbench/posters32.py out.png — аркуш.
import math, random, sys
from PIL import Image, ImageDraw

X0, Y0, X1, Y1 = 2, 2, 29, 29
INK = (40, 32, 28)

G = {
    'А': ['.#.', '#.#', '###', '#.#', '#.#'], 'В': ['##.', '#.#', '##.', '#.#', '##.'], 'Г': ['###', '#..', '#..', '#..', '#..'],
    'Е': ['###', '#..', '##.', '#..', '###'], 'З': ['##.', '..#', '.#.', '..#', '##.'], 'І': ['#', '#', '#', '#', '#'],
    'К': ['#..#', '#.#.', '##..', '#.#.', '#..#'], 'Л': ['.##', '#.#', '#.#', '#.#', '#.#'], 'М': ['#..#', '####', '#..#', '#..#', '#..#'],
    'О': ['.#.', '#.#', '#.#', '#.#', '.#.'], 'П': ['###', '#.#', '#.#', '#.#', '#.#'], 'Р': ['##.', '#.#', '##.', '#..', '#..'],
    'Т': ['###', '.#.', '.#.', '.#.', '.#.'], 'У': ['#.#', '#.#', '.##', '..#', '##.'], 'Х': ['#.#', '#.#', '.#.', '#.#', '#.#'],
    'Ц': ['#.#.', '#.#.', '#.#.', '#.#.', '####'], 'Ш': ['#.#.#', '#.#.#', '#.#.#', '#.#.#', '#####'], 'Я': ['.##', '#.#', '.##', '#.#', '#.#'],
    '1': ['.#', '##', '.#', '.#', '.#'], '0': ['###', '#.#', '#.#', '#.#', '###'], ' ': ['.', '.', '.', '.', '.'],
}


def width(word):
    return sum(len(G[ch][0]) + 1 for ch in word) - 1


class P:
    def __init__(s, paper, seed):
        s.rnd = random.Random(seed)
        s.im = Image.new('RGBA', (32, 32), paper + (255,))
        s.d = ImageDraw.Draw(s.im)
        s.paper = paper
        r = s.rnd
        # папір: волокна, плями, потемнілий край
        for y in range(32):
            for x in range(32):
                e = min(x - X0, X1 - x, y - Y0, Y1 - y)
                v = r.randint(-5, 5) + int(3 * math.sin(x * 1.7 + y * 0.6))
                if e <= 1:
                    v -= 22 - e * 8
                c = tuple(max(0, min(255, k + v)) for k in paper)
                s.im.putpixel((x, y), c + (255,))
        for _ in range(3):  # плями від дощу
            cx, cy, rr = r.randint(5, 26), r.randint(5, 26), r.randint(2, 4)
            for y in range(cy - rr, cy + rr + 1):
                for x in range(cx - rr, cx + rr + 1):
                    if (x - cx) ** 2 + (y - cy) ** 2 <= rr * rr and X0 <= x <= X1 and Y0 <= y <= Y1:
                        k = s.im.getpixel((x, y))
                        s.im.putpixel((x, y), (max(0, k[0] - 9), max(0, k[1] - 11), max(0, k[2] - 16), 255))

    def p(s, x, y, c):
        if X0 <= x <= X1 and Y0 <= y <= Y1:
            s.im.putpixel((x, y), (c + (255,)) if len(c) == 3 else c)

    def j(s, c, n=6):
        return tuple(max(0, min(255, k + s.rnd.randint(-n, n))) for k in c)

    def text(s, word, y, col, x=None):
        x = (32 - width(word)) // 2 if x is None else x
        for ch in word:
            gl = G[ch]
            for jj, row in enumerate(gl):
                for i, v in enumerate(row):
                    if v == '#':
                        s.p(x + i, y + jj, col)
            x += len(gl[0]) + 1

    def lines(s, rows, col=INK):
        for (y, x0, x1) in rows:
            x = x0
            while x < x1:
                w = s.rnd.randint(2, 4)
                for k in range(x, min(x1, x + w)):
                    s.p(k, y, s.j(col, 12))
                x += w + 1

    def bar(s, y0, y1, col, x0=X0 + 3, x1=X1 - 3):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                s.p(x, y, s.j(col, 5))

    def frame(s, col, inset=2):
        for k in range(X0 + inset, X1 - inset + 1):
            for (x, y) in ((k, Y0 + inset), (k, Y1 - inset), (X0 + inset, k), (X1 - inset, k)):
                s.p(x, y, s.j(col, 6))

    def shape(s, draw, col, light=30, dark=36):
        m = Image.new('L', (32, 32), 0)
        draw(ImageDraw.Draw(m))
        pts = {(x, y) for y in range(32) for x in range(32) if m.getpixel((x, y))}
        for (x, y) in pts:
            v = col
            if (x, y - 1) not in pts or (x - 1, y) not in pts:
                v = tuple(min(255, k + light) for k in col)
            elif (x, y + 1) not in pts or (x + 1, y) not in pts:
                v = tuple(max(0, k - dark) for k in col)
            s.p(x, y, s.j(v, 4))
        return pts

    def outline(s, pts, col=INK):
        for (x, y) in pts:
            for (nx, ny) in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if (nx, ny) not in pts:
                    s.p(nx, ny, col)

    def finish(s):
        # цвяшки вгорі й загнутий нижній куточок
        for x in (X0 + 2, X1 - 2):
            s.p(x, Y0 + 1, (60, 60, 66)); s.p(x, Y0 + 2, (130, 130, 140))
        for k in range(3):
            for i in range(3 - k):
                s.p(X1 - k, Y1 - i, tuple(max(0, v - 50) for v in s.paper))
        return s.im


GOLD, GOLDD = (226, 186, 60), (150, 110, 30)


def theatre():
    # вертеп: двоповерхова скринька з дашком і восьмипроменевою зіркою над ним, по боках завіси
    s = P((128, 30, 34), 'theatre')
    s.frame(GOLD, 1)
    s.text('ВЕРТЕП', 4, GOLD)
    for k in range(8):  # зірка
        a = k * math.pi / 4
        for t in range(1, 4 if k % 2 == 0 else 3):
            s.p(16 + round(math.cos(a) * t), 12 + round(math.sin(a) * t), (250, 222, 110))
    s.p(16, 12, (255, 246, 200))
    box = s.shape(lambda d: (d.polygon([(10, 18), (16, 15), (22, 18)], fill=255), d.rectangle([10, 18, 22, 25], fill=255)), (196, 140, 70))
    s.outline(box)
    for (y0, y1) in ((19, 21), (23, 24)):  # дві сцени-віконця з лялечками
        for y in range(y0, y1 + 1):
            for x in range(12, 21):
                s.p(x, y, (40, 26, 30))
    for x in (14, 18):
        s.p(x, y0 - 3, (230, 200, 170)); s.p(x, 20, (230, 200, 170)); s.p(x, 21, (60, 90, 150))
    s.p(16, 23, (230, 200, 170)); s.p(16, 24, (170, 40, 40))
    s.lines([(27, 7, 25)], (236, 216, 150))
    return s.finish()


def fair():
    # ярмарок: глечик з петриківськими квітами, обабіч — колоски
    s = P((234, 214, 160), 'fair')
    s.bar(4, 10, (170, 40, 34), X0 + 1, X1 - 1)
    s.text('ТОРГ', 5, (246, 230, 190))
    pot = s.shape(lambda d: (d.ellipse([11, 17, 21, 26], fill=255), d.rectangle([14, 14, 18, 18], fill=255), d.rectangle([13, 13, 19, 14], fill=255)), (180, 94, 54))
    s.outline(pot)
    for x in range(12, 21):
        s.p(x, 21, (236, 210, 150))
    for (fx, fy, c) in ((13, 12, (200, 40, 40)), (19, 11, (230, 150, 30)), (16, 10, (200, 40, 40))):
        s.p(fx, fy + 1, (60, 120, 50)); s.p(fx, fy + 2, (60, 120, 50))
        for (dx, dy) in ((0, 0), (1, 0), (-1, 0), (0, -1), (0, 1)):
            s.p(fx + dx, fy + dy, c)
        s.p(fx, fy, (250, 220, 90))
    for bx in (7, 25):  # колоски
        for y in range(15, 26):
            s.p(bx, y, (170, 130, 50))
        for y in range(15, 21, 2):
            s.p(bx - 1, y, (220, 180, 70)); s.p(bx + 1, y + 1, (220, 180, 70))
    s.lines([(27, 6, 26)])
    return s.finish()


def wanted():
    # розшук: портрет вусатого розбійника в шапці в рамочці, під ним — нагорода червоним
    s = P((216, 198, 152), 'wanted')
    s.text('РОЗШУК', 4, INK)
    s.bar(10, 22, (196, 176, 132), 9, 22)
    s.frame((90, 70, 50), 0)
    face = s.shape(lambda d: d.ellipse([12, 13, 19, 21], fill=255), (206, 154, 112), 20, 30)
    s.outline(face, (70, 46, 30))
    hat = s.shape(lambda d: (d.rectangle([11, 10, 20, 13], fill=255),), (60, 40, 30), 20, 10)
    for x in range(10, 22):
        s.p(x, 13, (40, 28, 22))
    s.p(14, 16, INK); s.p(17, 16, INK)  # очі
    for x in range(13, 19):  # вуса
        s.p(x, 18 + (1 if x in (13, 18) else 0), (60, 40, 28))
    for x in range(12, 20):  # плечі
        s.p(x, 22, (110, 60, 40))
    s.text('100', 24, (160, 34, 30))
    s.lines([(29 - 1, 8, 24)])
    return s.finish()


def lost_cat():
    # пропав кіт: чорний кіт сидить, жовті очі, хвіст гачком
    s = P((238, 236, 228), 'lost_cat')
    s.text('ПРОПАВ', 4, INK)
    cat = s.shape(lambda d: (d.ellipse([11, 17, 20, 26], fill=255), d.ellipse([12, 11, 19, 18], fill=255),
                             d.polygon([(12, 13), (12, 9), (15, 12)], fill=255), d.polygon([(19, 13), (19, 9), (16, 12)], fill=255),
                             d.line([(20, 25), (23, 24), (24, 20), (23, 18)], fill=255, width=2)), (34, 30, 34), 22, 10)
    for (x, y) in ((14, 14), (17, 14)):
        s.p(x, y, (230, 210, 60))
    s.p(15, 16, (200, 120, 140))  # носик
    s.text('КІТ', 26, INK, 5)
    s.lines([(28, 18, 27)])
    return s.finish()


def guild():
    # оголошення цеху: синя смуга, герб — щит з ключем і молотом навхрест
    s = P((228, 222, 202), 'guild')
    s.bar(4, 10, (50, 70, 140))
    s.text('ЦЕХ', 5, (240, 226, 170))
    sh = s.shape(lambda d: d.polygon([(10, 12), (22, 12), (22, 19), (16, 25), (10, 19)], fill=255), (196, 156, 60), 30, 40)
    s.outline(sh, (90, 60, 20))
    for k in range(9):  # ключ
        s.p(12 + k, 14 + k * 8 // 9, (90, 70, 40))
    s.p(12, 13, (90, 70, 40)); s.p(13, 13, (90, 70, 40)); s.p(12, 15, (90, 70, 40))
    for k in range(8):  # молот
        s.p(20 - k, 14 + k, (70, 50, 34))
    for (x, y) in ((19, 13), (20, 13), (21, 14), (21, 15)):
        s.p(x, y, (120, 122, 130))
    s.lines([(27, 6, 26), (28, 8, 22)])
    return s.finish()


def ship():
    # відправлення валки: чумацький віз з полотняною будою, попереду віл
    s = P((232, 224, 198), 'ship')
    s.text('ВАЛКА', 4, INK)
    cover = s.shape(lambda d: d.chord([12, 10, 26, 22], 180, 360, fill=255), (240, 236, 222), 10, 30)
    s.outline(cover, (110, 100, 80))
    bed = s.shape(lambda d: d.rectangle([12, 16, 26, 18], fill=255), (130, 84, 46), 20, 30)
    for (wx, wy) in ((15, 21), (23, 21)):
        wheel = s.shape(lambda d, wx=wx, wy=wy: d.ellipse([wx - 2, wy - 2, wx + 2, wy + 2], outline=255, width=1), (70, 48, 30), 0, 0)
        s.p(wx, wy, (70, 48, 30))
    ox = s.shape(lambda d: (d.rectangle([4, 16, 10, 19], fill=255), d.rectangle([3, 14, 5, 17], fill=255)), (150, 120, 96), 20, 30)
    s.outline(ox, (70, 50, 40))
    for x in (5, 9):
        s.p(x, 20, (70, 50, 40)); s.p(x, 21, (70, 50, 40))
    s.p(2 + 1, 13, (236, 230, 210)); s.p(6, 13, (236, 230, 210))  # роги
    for x in range(10, 13):
        s.p(x, 17, (90, 60, 34))  # дишло
    s.lines([(26, 6, 26), (28, 6, 18)])
    return s.finish()


KINDS = {'theatre': theatre, 'fair': fair, 'wanted': wanted, 'lost_cat': lost_cat, 'guild': guild, 'ship': ship}


def paint(k):
    return KINDS[k]()


if __name__ == '__main__':
    sh = Image.new('RGBA', (3 * 168 + 8, 2 * 168 + 8), (60, 56, 52, 255))
    for i, k in enumerate(KINDS):
        sh.paste(paint(k).resize((160, 160), Image.NEAREST), (8 + (i % 3) * 168, 8 + (i // 3) * 168))
    sh.save(sys.argv[1])
