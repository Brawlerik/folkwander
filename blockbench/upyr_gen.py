"""Упир: худий небіжчик у похоронній сорочці з вишивкою, щелепа підв'язана хусткою, довге злиплe волосся,
сіро-зелена шкіра з синцями, довгі жовті нігті, босі ноги в болоті. Очі — окремий світний шар.
Перезаписує UpyrModel.java (між // GEN LAYER і // END LAYER), upyr.png, upyr_eyes.png.
  python upyr_gen.py [preview.png]
"""
import os
import sys

from PIL import Image

import undeadkit as K

TW, TH, S = 64, 64, 4
D = S // 2  # множник для деталей, намальованих під 2×
B, X = K.Bone, K.Box

BONES = [
    B('body', None, (0, 12, 0), (0.2, 0, 0), [X(-4, -11, -2, 8, 11, 4, 'shirt'), X(-4, -3.5, -2, 8, 1, 4, 'belt', 0.3)]),
    B('hem', 'body', (0, 0, 0), (0, 0, 0), [X(-4.5, -1, -2.5, 9, 6, 5, 'hem')]),
    B('head', 'body', (0, -11, -0.5), (0.28, 0, 0), [X(-4, -8, -4, 8, 6.5, 8, 'skull'), X(-4.25, -8.25, -0.5, 8.5, 9.5, 4.75, 'hair'),
                                                      X(-1, -9, -1.5, 2, 1, 2, 'knot')]),
    B('jaw', 'head', (0, -1.5, -0.5), (0, 0, 0), [X(-3.5, 0, -3.5, 7, 2, 7, 'jaw')]),
    B('arm_l', 'body', (5, -10, 0), (0, 0, 0), [X(-1, -1, -1.5, 3, 7, 3, 'sleeve')]),
    B('fore_l', 'arm_l', (0.5, 6, 0), (0, 0, 0), [X(-1.25, 0, -1.25, 2.5, 6, 2.5, 'forearm'), X(-1.25, 6, -1.5, 2.5, 2.5, 2.75, 'hand')]),
    B('arm_r', 'body', (-5, -10, 0), (0, 0, 0), [X(-2, -1, -1.5, 3, 7, 3, 'sleeve', mirror=True)]),
    B('fore_r', 'arm_r', (-0.5, 6, 0), (0, 0, 0), [X(-1.25, 0, -1.25, 2.5, 6, 2.5, 'forearm', mirror=True), X(-1.25, 6, -1.5, 2.5, 2.5, 2.75, 'hand', mirror=True)]),
    B('leg_l', None, (2, 12, 0.5), (0, 0, 0), [X(-1.5, 0, -1.5, 3, 12, 3, 'leg')]),
    B('leg_r', None, (-2, 12, 0.5), (0, 0, 0), [X(-1.5, 0, -1.5, 3, 12, 3, 'leg', mirror=True)]),
]

SKIN = (146, 154, 138)
SKIN_D = (112, 122, 116)
BRUISE = (118, 104, 126)
LINEN = (196, 188, 166)
LINEN_D = (160, 150, 124)
STAIN = (138, 124, 92)
MUD = (78, 62, 44)
MUD_D = (56, 44, 32)
RED = (146, 46, 40)
BLACK = (40, 32, 30)
HAIR = (42, 36, 32)
HAIR_L = (64, 56, 48)
CLOTH = (214, 208, 190)
NAIL = (194, 182, 138)


def skin(x, y, base=SKIN):
    x, y = x // D, y // D
    k = K.h(x, y, 29)
    if k == 0:
        return BRUISE
    if k < 4:
        return K.mul(base, 0.9)
    if k > 26:
        return K.mul(base, 1.08)
    return base


def linen(x, y, fh=None):
    x, y = x // D, y // D
    k = K.h(x, y, 31)
    c = LINEN
    if k < 3:
        c = LINEN_D
    if K.h(x // 2, y // 3, 17) == 0:
        c = STAIN
    return c


def mat_shirt(f, x, y, fw, fh, b):
    # комір і пазуха з червоно-чорною вишивкою; плями землі
    if f == 'front':
        if y < 2 * D and 3 * D <= x < fw - 3 * D:
            return BLACK if (x // D + y // D) % 2 else RED
        if abs(x - fw // 2 + 0.5) < D and y < 9 * D:
            return RED if (y // D) % 3 else BLACK
        if y < 2:
            return linen(x, y)
    if f == 'top':
        if abs(x - fw / 2 + 0.5) < 2.2 and y < fh - 1:
            return SKIN_D
    if f in ('right', 'left') and y > fh - 6 and K.h(x, y, 5) == 0:
        return MUD
    return linen(x, y)


def mat_hem(f, x, y, fw, fh, b):
    if f == 'bottom':
        return MUD_D
    if y >= fh - 2 * D:
        # нижній край — вишитий, але в болоті
        return MUD if K.h(x // D, y // D, 3) else RED
    if y >= fh - 4 * D:
        return K.mix(linen(x, y), MUD, 0.55 + 0.1 * (K.h(x, y, 4)))
    if y >= fh - 6 * D and K.h(x // D, y // D, 4) == 0:
        return MUD
    if f == 'front' and abs(x - fw // 2) < 1:
        return LINEN_D
    return linen(x, y)


def mat_belt(f, x, y, fw, fh, b):
    # крайка — тканий пояс: червоне з чорними ромбиками
    return BLACK if (x // D + y // D) % 4 == 0 else RED if f != 'bottom' else K.mul(RED, 0.8)


def mat_skull(f, x, y, fw, fh, b):
    if f == 'front':
        return face(x, y, fw, fh)
    if f in ('right', 'left'):
        # хустка, що тримає щелепу, іде через скроні
        mid = fw // 2
        if abs(x - mid) <= 2:
            return K.mul(CLOTH, 0.88) if abs(x - mid) == 2 or K.h(x, y, 9) == 0 else CLOTH
        back = x < fw // 2 - 2 if f == 'left' else x > fw // 2 + 2
        if y < 6 or back:
            return HAIR_L if K.h(x // 2, y // 3, 5) == 0 else HAIR
        if y < 9 and K.h(x, 0, 3) == 0:
            return HAIR
        return skin(x, y, SKIN_D if y > fh - 6 else SKIN)
    if f == 'top':
        if abs(x - fw // 2) <= 2:
            return CLOTH
        return HAIR if K.h(x // 2, y // 2, 5) else HAIR_L
    if f == 'back':
        return HAIR if K.h(x // 2, y // 3, 6) else HAIR_L
    if f == 'bottom':
        return mouth_roof(x, y, fw, fh)
    return SKIN_D


def mouth_roof(x, y, fw, fh):
    """Низ черепа = піднебіння; видно, лише коли щелепа відвисає. Передній край (у нижньої грані це y=0) — верхні зуби."""
    if x < 3 or x >= fw - 3:
        return SKIN_D
    if y < 2:
        if 10 <= x <= fw - 11:
            return (212, 200, 156) if x % 3 else (150, 128, 100)
        return (88, 50, 56)
    return (54, 26, 32) if K.h(x, y, 5) else (70, 34, 40)


EYES = ((6, 12), (19, 25))  # стовпці очниць на гранi 32 текселі


def face(x, y, fw, fh):
    """Обличчя 32×26: пасма над чолом, важкі надбрівні дуги, запалі очниці з червоними зіницями, тонкий ніс, впалі щоки,
    стягнуті сині губи; синець на вилиці, тріщинки шкіри."""
    # пасма волосся: нерівна чілка, по боках звисає до вилиць
    fringe = 3 + (K.h(x // 2, 1, 5) % 3)
    if y < fringe:
        return HAIR if K.h(x // 2, y, 4) else HAIR_L
    if (x < 3 or x >= fw - 3) and y < 16 - (K.h(x, 3, 3)):
        return HAIR
    c = skin(x, y)
    # надбрівні дуги — темна тінь над очима
    for x0, x1 in EYES:
        if x0 - 1 <= x <= x1 and y == 8:
            return K.mix(SKIN_D, (60, 52, 58), 0.45)
        if x0 <= x < x1 and 9 <= y <= 14:
            cx, cy = (x0 + x1 - 1) / 2, 11.5
            r = ((x - cx) / 3.2) ** 2 + ((y - cy) / 2.6) ** 2
            if r < 0.28:
                return (28, 20, 24)  # зіниця (світиться окремим шаром)
            if r < 0.75:
                return (46, 36, 44)
            if r < 1.2:
                return K.mix(SKIN_D, BRUISE, 0.65)
            return K.mix(c, BRUISE, 0.3)
    # ніс: вузький, з тінню праворуч і ніздрями
    if 15 <= x <= 16 and 11 <= y <= 18:
        return K.mul(SKIN, 1.08) if x == 15 else SKIN_D
    if y == 19 and x in (14, 17):
        return (40, 32, 36)
    if y == 19 and 15 <= x <= 16:
        return SKIN_D
    # впалі щоки
    if y >= 15 and (5 <= x <= 8 or 23 <= x <= 26):
        c = K.mix(c, SKIN_D, 0.55)
    # синець на лівій вилиці
    if 21 <= x <= 25 and 15 <= y <= 17 and K.h(x, y, 3):
        c = K.mix(c, BRUISE, 0.55)
    # лише верхня губа: синюшна смужка над лінією рота (нижня губа — на щелепі)
    if y == fh - 1 and 10 <= x <= fw - 11:
        return (96, 88, 116)
    if y == fh - 2 and 11 <= x <= fw - 12:
        return K.mix(c, (110, 100, 124), 0.5)
    # тріщинки
    if K.h(x, y, 97) == 0:
        return K.mul(c, 0.78)
    return c


def mat_hair(f, x, y, fw, fh, b):
    if f == 'front':
        return None if y > 3 else HAIR
    if f == 'bottom':
        return HAIR
    # злиплі пасма з просвітами
    if y > fh - 4 and K.h(x, 0, 3) == 0:
        return None
    return HAIR_L if K.h(x, y // 4, 5) == 0 else HAIR


def mat_knot(f, x, y, fw, fh, b):
    return CLOTH if (x + y) % 3 else K.mul(CLOTH, 0.85)


def mat_jaw(f, x, y, fw, fh, b):
    if f == 'front':
        # нижня губа одразу під верхньою, далі підборіддя під хусткою
        if y == 0 and 6 <= x <= fw - 7:
            return (88, 80, 108)
        if y == 1 and 7 <= x <= fw - 8:
            return K.mix(SKIN_D, (110, 100, 124), 0.4)
        if y >= fh - 3:
            return CLOTH if abs(x - fw // 2) <= 5 else SKIN_D
        return skin(x, y, SKIN_D)
    if f == 'bottom':
        return CLOTH if abs(x - fw // 2) <= 3 * D else SKIN_D
    if f in ('right', 'left'):
        if abs(x - fw // 2) <= 2:
            return CLOTH
        return SKIN_D
    if f == 'top':
        # усередині рота: нижні зуби по передньому краю (y=fh-1 — до обличчя), темне горло
        if x < 2 or x >= fw - 2:
            return SKIN_D
        if y >= fh - 2:
            return (206, 194, 150) if x % 3 else (140, 120, 94)
        if y >= fh - 6 and 6 <= x <= fw - 7:
            return (120, 60, 66)  # язик
        return (44, 20, 26)
    return SKIN_D


def mat_sleeve(f, x, y, fw, fh, b):
    if y >= fh - 2 * D:
        return RED if (x // D + y // D) % 2 else BLACK
    return linen(x + 7, y)


def mat_forearm(f, x, y, fw, fh, b):
    if f in ('front', 'top') and K.h(x, y, 9) == 0:
        return BRUISE
    if f == 'front' and x == fw // 2 and y % 3 == 0:
        return K.mix(SKIN_D, BRUISE, 0.6)
    return skin(x, y)


def mat_hand(f, x, y, fw, fh, b):
    if f == 'bottom':
        return NAIL if (x // D) % 2 == 0 else K.mul(NAIL, 0.8)
    if f == 'front':
        if y >= fh - 2 * D:
            return NAIL if (x // D) % 2 == 0 else K.mul(NAIL, 0.75)
        return SKIN_D if (x // D) % 2 else SKIN
    return skin(x, y, SKIN_D)


def mat_leg(f, x, y, fw, fh, b):
    if f == 'bottom':
        return MUD_D
    if y >= fh - 3 * D:
        return MUD if K.h(x // D, y // D, 3) else MUD_D
    if y >= fh - 7 * D:
        if K.h(x, y, 3) == 0:
            return MUD
        return K.mix(LINEN_D, MUD, 0.5)
    return linen(x + 3, y + 1)


MATS = dict(shirt=mat_shirt, hem=mat_hem, belt=mat_belt, skull=mat_skull, hair=mat_hair, knot=mat_knot, jaw=mat_jaw,
            sleeve=mat_sleeve, forearm=mat_forearm, hand=mat_hand, leg=mat_leg)


def eyes_layer(tex_size, bones):
    im = Image.new('RGBA', tex_size, (0, 0, 0, 0))
    skull = [b for b in bones if b.name == 'head'][0].boxes[0]
    pt = K.M.Painter(TW, TH, S)
    x0, y0, fw, fh = pt.faces(skull.u, skull.v, skull.w, skull.h, skull.d)['front']
    for xa, xb in EYES:
        cx = (xa + xb - 1) / 2
        for dy in range(fh):
            for dx in range(fw):
                r = ((dx - cx) / 3.2) ** 2 + ((dy - 11.5) / 2.6) ** 2
                if r < 0.28:
                    im.putpixel((x0 + dx, y0 + dy), (255, 70, 44, 255) if r < 0.1 else (200, 36, 28, 255))
    return im


def main():
    used = K.pack(BONES, TW)
    assert used <= TH, used
    pt = K.paint(BONES, TW, TH, S, MATS, seed=31)
    out = os.path.join(K.ASSETS, 'textures', 'entities')
    pt.save(os.path.join(out, 'upyr.png'))
    eyes_layer(pt.img.size, BONES).save(os.path.join(out, 'upyr_eyes.png'))
    K.splice(os.path.join(K.JAVA_MODEL, 'UpyrModel.java'), 'LAYER', K.layer_method('createBodyLayer', BONES, TW, TH))
    if len(sys.argv) > 1:
        K.preview(BONES, pt.img, TW, sys.argv[1], poses=(({}, 30), ({}, 150), ({'arm_l': (-1.3, 0, 0), 'arm_r': (-1.3, 0, 0), 'jaw': (0.5, 0, 0)}, -40)))
    print('upyr ok, uv rows', used)


if __name__ == '__main__':
    main()
