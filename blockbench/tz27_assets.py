"""Ресурси до ТЗ 2026-11-27. Можна перезапускати.

Розділ VI: прибирає ресурси вилучених блоків (blockstates, моделі предметів, loot, рецепти, теги, мови),
мокрі сліди — варіант wet=true у лісових слідів (forest_tracks / giant_tracks).
"""
import json, os, glob
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '..', 'src', 'main', 'resources')
A = os.path.join(RES, 'assets', 'mythology_olenchik')
D = os.path.join(RES, 'data', 'mythology_olenchik')
NS = 'mythology_olenchik'

RETIRED = ['wall_lantern', 'bollard', 'ad_pillar', 'ad_pillar_top', 'hrazhda_gate', 'ikona', 'hlechyk', 'makitra', 'horshchyky',
           'sito', 'forest_mark', 'vyalena_ryba', 'drying_herbs', 'mokri_slidy', 'leaning_tools', 'field_stubble',
           'winnowing_basket', 'sheaf_stack']
# моделі блоків, які ще потрібні іншим (wall_lantern — кронштейн вуличного ліхтаря)
KEEP_BLOCK_MODELS = {'wall_lantern'}


def jdump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)
        f.write('\n')


def rm(path):
    if os.path.exists(path):
        os.remove(path)
        print('  - ' + os.path.relpath(path, RES))


def retire():
    for i in RETIRED:
        rm(os.path.join(A, 'blockstates', i + '.json'))
        rm(os.path.join(A, 'models', 'item', i + '.json'))
        rm(os.path.join(D, 'loot_tables', 'blocks', i + '.json'))
        rm(os.path.join(D, 'recipes', i + '.json'))
        if i not in KEEP_BLOCK_MODELS:
            for m in glob.glob(os.path.join(A, 'models', 'block', i + '.json')) + glob.glob(os.path.join(A, 'models', 'block', i + '_s*.json')):
                rm(m)
    # рецепти, що вимагають вилучених предметів
    for r in glob.glob(os.path.join(D, 'recipes', '*.json')):
        txt = open(r, encoding='utf-8').read()
        if any('"%s:%s"' % (NS, i) in txt for i in RETIRED):
            print('  ! рецепт згадує вилучене:', os.path.basename(r))
    # теги
    for t in glob.glob(os.path.join(RES, 'data', '*', 'tags', '**', '*.json'), recursive=True):
        data = json.load(open(t, encoding='utf-8'))
        vals = data.get('values', [])
        keep = [v for v in vals if not (isinstance(v, str) and v in ['%s:%s' % (NS, i) for i in RETIRED])]
        if len(keep) != len(vals):
            data['values'] = keep
            jdump(t, data)
            print('  tag', os.path.relpath(t, RES))
    # мови
    for lang in ('uk_ua', 'en_us'):
        p = os.path.join(A, 'lang', lang + '.json')
        data = json.load(open(p, encoding='utf-8'))
        n = len(data)
        for i in RETIRED:
            data.pop('block.%s.%s' % (NS, i), None)
            data.pop('item.%s.%s' % (NS, i), None)
        if len(data) != n:
            jdump(p, data)
            print('  lang', lang, n - len(data))


def wet_tracks():
    """Мокрий відбиток: той самий слід, темніший, з вологим полиском і краплинами води в заглибинах."""
    for kind in ('forest_tracks', 'giant_tracks'):
        src = Image.open(os.path.join(A, 'textures', 'block', kind + '.png')).convert('RGBA')
        out = Image.new('RGBA', src.size)
        w, h = src.size
        for y in range(h):
            for x in range(w):
                r, g, b, a = src.getpixel((x, y))
                if a == 0:
                    continue
                # темна вогка багнюка, трохи холодніша
                r2, g2, b2 = int(r * .62), int(g * .64), int(b * .72) + 6
                # полиск води у глибших (темніших) місцях
                lum = (r + g + b) / 3
                if lum < 70 and (x * 7 + y * 3) % 5 == 0:
                    r2, g2, b2 = 96, 104, 112
                out.putpixel((x, y), (min(255, r2), min(255, g2), min(255, b2), min(255, a + 30)))
        out.save(os.path.join(A, 'textures', 'block', kind + '_wet.png'))
        for left in (False, True):
            base = json.load(open(os.path.join(A, 'models', 'block', kind + ('_left' if left else '') + '.json'), encoding='utf-8'))
            base['textures']['print'] = '%s:block/%s_wet' % (NS, kind)
            jdump(os.path.join(A, 'models', 'block', kind + ('_left' if left else '') + '_wet.json'), base)
        bs = json.load(open(os.path.join(A, 'blockstates', kind + '.json'), encoding='utf-8'))
        variants = {}
        for key, v in bs['variants'].items():
            key = ','.join(p for p in key.split(',') if not p.startswith('wet='))
            dry = dict(v)
            dry['model'] = dry['model'].replace('_wet', '')
            wet = dict(dry)
            wet['model'] = dry['model'] + '_wet'
            variants[key + ',wet=false'] = dry
            variants[key + ',wet=true'] = wet
        jdump(os.path.join(A, 'blockstates', kind + '.json'), {'variants': variants})


if __name__ == '__main__':
    print('VI: вилучені блоки')
    retire()
    print('мокрі сліди')
    wet_tracks()
