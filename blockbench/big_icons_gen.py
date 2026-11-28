# Великі ікони (картини Minecraft, по 32 px на блок): 1x2 — святий на повний зріст, 2x2 — багатофігурне свято.
# По 15 різних сюжетів на розмір, намальовано заново в big_icons_paint.py (не складені з малих ікон).
# Пише textures/painting/big_icon_<w>x<h>_<n>.png і текстуру предмета item/big_icon.png.
# Запуск: python blockbench/big_icons_gen.py
import os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import big_icons_paint as P

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'mythology_olenchik')

if __name__ == '__main__':
    pt = os.path.join(A, 'textures', 'painting')
    os.makedirs(pt, exist_ok=True)
    for f in os.listdir(pt):  # старі складні 2x1 і 2x3 більше не реєструються
        if f.startswith('big_icon_2x1_') or f.startswith('big_icon_2x3_'):
            os.remove(os.path.join(pt, f))
    for v in range(15):
        P.tall(v).save(os.path.join(pt, 'big_icon_1x2_%d.png' % (v + 1)))
        P.square(v).save(os.path.join(pt, 'big_icon_2x2_%d.png' % (v + 1)))
    P.tall(0).crop((0, 0, 32, 32)).save(os.path.join(A, 'textures', 'item', 'big_icon.png'))
    print(' / '.join(t for t, _ in P.TALL))
    print(' / '.join(t for t, _ in P.SQUARE))
