"""Свячена вода (виганяти неспокійну душу, Ghosts): іконка з icons_gen, модель, переклад. Без рецепта — святить піп. Запуск: python svyachena_voda_gen.py"""
import json
import os
import sys
from collections import OrderedDict

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import icons_gen as ig  # noqa: E402

ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
NS = 'mythology_olenchik'


def jdump(p, o):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8') as f:
        json.dump(o, f, ensure_ascii=False, indent=2)


def main():
    icon = ig.svyachena_voda()
    icon.save(os.path.join(ig.OUT, 'svyachena_voda.png'))
    icon.resize((128, 128), 0).save(os.path.join(HERE, 'svyachena_voda_preview.png'))
    jdump(os.path.join(A, 'models', 'item', 'svyachena_voda.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': NS + ':item/svyachena_voda'}})
    lang = {'item.mythology_olenchik.svyachena_voda': ('Holy Water', 'Свячена вода')}
    for path, i in ((os.path.join(A, 'lang', 'en_us.json'), 0), (os.path.join(A, 'lang', 'uk_ua.json'), 1)):
        data = json.load(open(path, encoding='utf-8'), object_pairs_hook=OrderedDict)
        for k, v in lang.items():
            data[k] = v[i]
        jdump(path, data)
    print('svyachena_voda ok')


if __name__ == '__main__':
    main()
