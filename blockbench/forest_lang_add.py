"""Додає рядки до uk_ua.json і en_us.json: python forest_lang_add.py strings.json
strings.json: {"key": ["укр", "eng"], ...}"""
import json
import os
import sys

LANG = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'lang')
add = json.load(open(sys.argv[1], encoding='utf-8'))
for i, name in enumerate(('uk_ua.json', 'en_us.json')):
    p = os.path.join(LANG, name)
    data = json.load(open(p, encoding='utf-8'))
    for k, v in add.items():
        data[k] = v[i]
    with open(p, 'w', encoding='utf-8') as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write('\n')
print('added', len(add))
