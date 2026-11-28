"""Чумацька мажа — більший, чотириколісний варіант гарби (farm_gen.py): драбинчасті полудрабки, дощане дно, колеса зі спицями
й залізною шиною (задні більші), купа солі, дишло з ярмом. Ті самі назви частин і розміри кузова, що й раніше (CartModel,
упряж, візник на передку — без змін). Пише текстуру chumak_cart.png (2×) і GEN-секцію CartModel.java. Можна запускати повторно.
  python cart_gen.py [preview.png]"""
import math
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import mobkit as M
from mobkit import Part, Cube

ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'CartModel.java')
TW, TH, S = 128, 128, 2

PARTS = [
    Part('floor', None, (0, 12, 0), cubes=[Cube(0, 0, -8, 0, -14, 16, 2, 28)]),
    Part('side_l', None, (8, 12, 0), cubes=[Cube(0, 30, -0.5, -6, -14, 1, 6, 28)]),
    Part('side_r', None, (-8, 12, 0), cubes=[Cube(0, 30, -0.5, -6, -14, 1, 6, 28, mirror=True)]),
    Part('front', None, (0, 12, -14), cubes=[Cube(88, 0, -8, -6, -0.5, 16, 6, 1)]),
    Part('back', None, (0, 12, 14), cubes=[Cube(88, 0, -8, -6, -0.5, 16, 6, 1)]),
    # вантаж: додому — сіль, в'язки риби, мішки спереду; у Крим — мішки з зерном і тюк шкур; мазниця з дьогтем — завжди
    Part('salt', None, (0, 12, 3.5), cubes=[Cube(60, 30, -6, -4, -10, 12, 4, 20), Cube(60, 30, -4, -6, -7, 8, 2, 14)]),
    Part('sacks', None, (0, 12, 0), cubes=[Cube(0, 96, -6.8, -4, -13.3, 5, 4, 7), Cube(0, 96, 1.6, -4.2, -13, 5, 4, 7)]),
    Part('sacks_back', None, (0, 12, 0), cubes=[Cube(0, 96, -6.6, -4, -5.6, 5, 4, 7), Cube(0, 96, 1.7, -4.1, -5.2, 5, 4, 7), Cube(0, 96, -2.6, -8, -9.5, 5, 4, 7)]),
    Part('bale', None, (0, 12, 0), cubes=[Cube(26, 96, -5.5, -4.5, 3, 10, 4.5, 6), Cube(26, 96, -4.5, -8.5, 4, 8, 4, 5)]),
    Part('fish', None, (0, 12, 0), cubes=[Cube(60, 96, 8.55, -5, -11, 0.5, 4, 10), Cube(60, 96, -9.05, -5, -11, 0.5, 4, 10, mirror=True),
                                          Cube(60, 96, 8.55, -5, 1, 0.5, 4, 10), Cube(60, 96, -9.05, -5, 1, 0.5, 4, 10, mirror=True)]),
    Part('barrel', None, (0, 14.2, 15.5), cubes=[Cube(84, 96, -2, 0.6, -1.5, 4, 5, 4), Cube(100, 96, -0.5, -0.4, 0, 1, 1.2, 1)]),
    Part('shaft', None, (0, 15, -14), cubes=[Cube(0, 64, -1, -1, -18, 2, 2, 18)]),
    Part('single_yoke', 'shaft', (0, 0, 0), cubes=[Cube(44, 64, -10, -2, -18, 20, 2, 2)]),
    Part('yoke_pair', 'shaft', (0, -1, -17), cubes=[Cube(44, 64, -17, -1, -1, 34, 2, 2)]),
    Part('bench', None, (0, 6, -11.5), cubes=[Cube(0, 0, -7.5, 0, -2, 15, 1.5, 4), Cube(0, 30, -6.5, 1.5, -1, 1, 4.5, 1), Cube(0, 30, 5.5, 1.5, -1, 1, 4.5, 1)]),
    Part('axle0', None, (0, 19, -9), cubes=[Cube(0, 86, -9, -1, -1, 18, 2, 2)]),
    Part('axle1', None, (0, 18, 9), cubes=[Cube(0, 86, -9, -1, -1, 18, 2, 2)]),
    # передні колеса менші, задні — більші, як у справжньої мажі
    Part('wheel0', None, (9, 19, -9), cubes=[Cube(88, 8, -1, -5, -5, 2, 10, 10), Cube(114, 8, -1, -1.5, -1.5, 3, 3, 3)]),
    Part('wheel1', None, (-9, 19, -9), cubes=[Cube(88, 8, -1, -5, -5, 2, 10, 10, mirror=True), Cube(114, 8, -2, -1.5, -1.5, 3, 3, 3, mirror=True)]),
    Part('wheel2', None, (9, 18, 9), cubes=[Cube(88, 70, -1, -6, -6, 2, 12, 12), Cube(114, 8, -1, -1.5, -1.5, 3, 3, 3)]),
    Part('wheel3', None, (-9, 18, 9), cubes=[Cube(88, 70, -1, -6, -6, 2, 12, 12, mirror=True), Cube(114, 8, -2, -1.5, -1.5, 3, 3, 3, mirror=True)]),
]

WOOD = (138, 104, 70)
WOOD_D = (98, 72, 46)
WOOD_L = (164, 128, 88)
IRON = (70, 70, 74)
SALT = (226, 224, 216)


def paint():
    pt = M.Painter(TW, TH, S, seed=57)

    def floor(f, x, y, fw, fh):
        if f in ('top', 'bottom'):
            if x % 8 == 7:
                return WOOD_D  # шви між дошками
            if (x * 5 + y // 11) % 29 == 0:
                return pt.mul(WOOD_D, 1.1)  # сучок
            return pt.mul(WOOD, 1.0 + 0.05 * math.sin(y * 0.4 + x))
        return WOOD_L if y == 0 else pt.mul(WOOD, 0.92)

    pt.box(0, 0, 16, 2, 28, floor, 'floor', 0.05)

    def ladder(f, x, y, fw, fh):
        """Полудрабок: дві жердини (верхня й нижня) і щаблі; між ними — прозоро."""
        if f in ('right', 'left', 'front', 'back') and fw > 4:
            if y < 2:
                return WOOD_L
            if y >= fh - 2:
                return WOOD
            if x % 9 in (0, 1):
                return pt.mul(WOOD, 0.95)
            return None
        return WOOD_L if f == 'top' else WOOD

    pt.box(0, 30, 1, 6, 28, ladder, 'side', 0.06)
    pt.box(88, 0, 16, 6, 1, ladder, 'end', 0.06)

    def salt(f, x, y, fw, fh):
        # сіль у купі: білясто-сіра, з блискітками й сірими грудками
        h = (x * 73 + y * 151) % 97
        if h < 6:
            return (250, 250, 246)
        if h < 14:
            return (196, 194, 188)
        return pt.mul(SALT, 0.97 + 0.03 * math.sin(x * 1.3 + y * 0.7))

    pt.box(60, 30, 12, 4, 20, salt, 'salt', 0.04)
    def sack(f, x, y, fw, fh):
        # полотняний мішок, перев'язаний шворкою, з латкою
        c = (196, 176, 136)
        if f in ('front', 'back') and fw > 6:
            if abs(x - fw // 2) <= 0 and y < 3:
                return (120, 96, 62)  # зав'язка
        if f in ('right', 'left') and x == fw // 3:
            c = (170, 150, 112)  # шов
        if f == 'top' and 3 <= x <= 5 and 4 <= y <= 7:
            c = (178, 160, 120)  # латка
        if (x * 7 + y * 3) % 5 == 0:
            c = pt.mul(c, 0.94)  # переплетення полотна
        return c

    pt.box(0, 96, 5, 4, 7, sack, 'sack', 0.05)

    def bale(f, x, y, fw, fh):
        # тюк шкур (вовною назовні), перехоплений мотузками
        if f in ('top', 'right', 'left', 'front', 'back') and (x % 7 == 3 if f in ('top', 'front', 'back') else x % 6 == 2):
            return (150, 120, 80)  # мотузка
        h = (x * 37 + y * 11) % 13
        base = (122, 92, 62) if y < fh // 2 or f == 'top' else (98, 72, 48)
        return pt.mul(base, 0.9 if h < 3 else 1.06 if h > 10 else 1.0)

    pt.box(26, 96, 10, 4.5, 6, bale, 'bale', 0.05)

    def fish(f, x, y, fw, fh):
        # в'язка таранi на мотузку: зверху шворка, нижче — сріблясто-золотаві рибини головами вгору
        if f not in ('right', 'left'):
            return None
        if y == 0:
            return (120, 96, 62)
        k = x % 4
        if k == 3:
            return None
        if y >= fh - 1 and k != 1:
            return None  # хвостик
        c = (190, 168, 112) if k == 1 else (160, 136, 88)
        if y == 1:
            c = (96, 80, 58)  # голова
        if y == 2 and k == 0:
            c = (40, 30, 24)  # око
        return c

    pt.box(60, 96, 0.5, 4, 10, fish, 'fish', 0.0)

    def barrel(f, x, y, fw, fh):
        # мазниця: діжечка з дьогтем, залізні обручі, чорні патьоки
        if f in ('top', 'bottom'):
            return (34, 26, 20) if f == 'top' and 2 <= x <= fw - 3 and 2 <= y <= fh - 3 else (112, 82, 52)
        if y in (1, fh - 2):
            return IRON
        c = (110, 80, 50) if x % 3 else (92, 66, 40)
        if y < 4 and (x * 5) % 7 == 1:
            c = (36, 28, 22)  # дьоготь стік
        return c

    pt.box(84, 96, 4, 5, 4, barrel, 'barrel', 0.05)
    pt.box(100, 96, 1, 1.2, 1, lambda f, x, y, fw, fh: (150, 120, 80), 'rope', 0.02)
    pt.box(0, 64, 2, 2, 18, lambda f, x, y, fw, fh: WOOD if (x + y) % 9 else WOOD_D, 'shaft', 0.06)

    def yoke(f, x, y, fw, fh):
        return WOOD_D if (x // 6) % 5 == 0 else pt.mul(WOOD_D, 1.15)

    pt.box(44, 64, 34, 2, 2, yoke, 'yoke', 0.05)
    pt.box(0, 86, 18, 2, 2, lambda f, x, y, fw, fh: WOOD_D, 'axle', 0.05)

    def wheel(f, x, y, fw, fh):
        if f != 'left':
            return None  # лише один диск (зовнішня грань), інакше видно два кола
        cx, cy = (fw - 1) / 2, (fh - 1) / 2
        dx, dy = x - cx, y - cy
        r = math.hypot(dx, dy)
        R = fw / 2
        if r > R - 0.75:  # рівне коло без зубців
            return None
        if r > R - 3.2:
            return IRON if r > R - 1.3 else WOOD_D  # обід, залізна шина
        if r < 3.2:
            return WOOD_D if r > 2 else IRON  # маточина
        a = math.atan2(dy, dx)
        n = 8 if fw >= 24 else 6
        for k in range(n):
            sa = k * 2 * math.pi / n
            if abs(math.sin(a - sa)) * r < 1.1 and math.cos(a - sa) > 0:
                return WOOD  # спиці
        return None

    pt.box(88, 8, 2, 10, 10, wheel, 'wf', 0.05)
    pt.box(88, 70, 2, 12, 12, wheel, 'wb', 0.05)

    def hub(f, x, y, fw, fh):
        # маточина: виступає назовні, залізний ковпак з чекою
        if f == 'left':
            return (40, 40, 44) if 2 <= x <= 3 and 2 <= y <= 3 else IRON
        return WOOD_D if (x + y) % 4 else pt.mul(WOOD_D, 0.85)

    pt.box(114, 8, 3, 3, 3, hub, 'hub', 0.05)
    pt.save(os.path.join(A, 'textures', 'entities', 'chumak_cart.png'))
    return pt.img


def gen_java():
    body = M.java_layer(PARTS, TW, TH)
    out = ['\t// GEN-BEGIN (cart_gen.py)', '\tpublic static LayerDefinition createBodyLayer() {', body, '\t}', '\t// GEN-END']
    s = open(JAVA, encoding='utf-8').read()
    if '// GEN-BEGIN' not in s:
        # перший запуск: замінити рукописний createBodyLayer генерованим
        s = re.sub(r'\tpublic static LayerDefinition createBodyLayer\(\) \{.*?\n\t\}\n', '\t// GEN-BEGIN\n\t// GEN-END\n', s, count=1, flags=re.S)
    s = re.sub(r'\t// GEN-BEGIN.*?// GEN-END', lambda m: '\n'.join(out), s, flags=re.S)
    if 'import net.minecraft.client.model.geom.builders.CubeDeformation;' not in s:
        s = s.replace('import net.minecraft.client.model.geom.builders.CubeListBuilder;',
                      'import net.minecraft.client.model.geom.builders.CubeListBuilder;\nimport net.minecraft.client.model.geom.builders.CubeDeformation;')
    open(JAVA, 'w', encoding='utf-8').write(s)


if __name__ == '__main__':
    img = paint()
    gen_java()
    if len(sys.argv) > 1:
        M.TW[0] = TW
        cells = [M.render(PARTS, img, {}, yaw=y, pitch=20, scale=6, size=(420, 320), origin=(0.5, 0.82), hidden=('single_yoke',)) for y in (-40, 30, 90)]
        M.sheet(cells, 3, sys.argv[1], ['3/4', 'перед', 'бік'])
