"""Ресурси корчми при шляху: модель ключа й переклади (іконку малює icons_gen.py)."""
import json
import os
from collections import OrderedDict

HERE = os.path.dirname(os.path.abspath(__file__))
A = os.path.join(os.path.dirname(HERE), 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
NS = 'mythology_olenchik'


def jdump(p, o):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8') as f:
        json.dump(o, f, ensure_ascii=False, indent=2)


jdump(os.path.join(A, 'models', 'item', 'inn_key.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': NS + ':item/inn_key'}})
LANG = {'item.mythology_olenchik.inn_key': ('Inn Room Key', 'Ключ від кімнати')}
for path, i in ((os.path.join(A, 'lang', 'en_us.json'), 0), (os.path.join(A, 'lang', 'uk_ua.json'), 1)):
    data = json.load(open(path, encoding='utf-8'), object_pairs_hook=OrderedDict) if os.path.exists(path) else OrderedDict()
    for k, v in LANG.items():
        data[k] = v[i]
    jdump(path, data)
print('inn ok')
