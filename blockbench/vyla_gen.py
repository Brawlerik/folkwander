"""Вила (зброя оборонців села від розбійників): іконка з icons_gen, модель у руці, рецепт, переклад. Запуск: python vyla_gen.py"""
import json
import os
import sys
from collections import OrderedDict

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import icons_gen as ig  # noqa: E402

ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
D = os.path.join(ROOT, 'src', 'main', 'resources', 'data', 'mythology_olenchik')
NS = 'mythology_olenchik'


def jdump(p, o):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8') as f:
        json.dump(o, f, ensure_ascii=False, indent=2)


def main():
    icon = ig.vyla()
    icon.save(os.path.join(ig.OUT, 'vyla.png'))
    icon.resize((128, 128), 0).save(os.path.join(HERE, 'vyla_preview.png'))
    jdump(os.path.join(A, 'models', 'item', 'vyla.json'), {'parent': 'minecraft:item/handheld', 'textures': {'layer0': NS + ':item/vyla'}})
    jdump(os.path.join(D, 'recipes', 'vyla.json'), {
        'type': 'minecraft:crafting_shaped', 'category': 'equipment', 'pattern': ['IiI', ' S ', ' S '],
        'key': {'I': {'item': 'minecraft:iron_nugget'}, 'i': {'item': 'minecraft:iron_ingot'}, 'S': {'item': 'minecraft:stick'}},
        'result': {'item': NS + ':vyla'}})
    lang = {'item.mythology_olenchik.vyla': ('Pitchfork', 'Вила')}
    for path, i in ((os.path.join(A, 'lang', 'en_us.json'), 0), (os.path.join(A, 'lang', 'uk_ua.json'), 1)):
        data = json.load(open(path, encoding='utf-8'), object_pairs_hook=OrderedDict)
        for k, v in lang.items():
            data[k] = v[i]
        jdump(path, data)
    print('vyla ok')


if __name__ == '__main__':
    main()
