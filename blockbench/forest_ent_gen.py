"""Generate model textures and the vanilla-looking blocks used by ent disguises."""
import json
from pathlib import Path
from random import Random
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources'
NS = 'mythology_olenchik'
ASSETS = ROOT / 'assets' / NS
DATA = ROOT / 'data'

def save(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')

log_variants = {}
leaf_variants = {}
species = ('oak', 'birch', 'dark_oak')
for i, name in enumerate(species):
    trunk = f'ent_trunk_{name}'
    crown = f'ent_crown_{name}'
    for axis, rotate in {'y': {}, 'x': {'x': 90, 'y': 90}, 'z': {'x': 90}}.items():
        log_variants[f'axis={axis},wood={i}'] = {'model': f'{NS}:block/{trunk}', **rotate}
    leaf_variants[f'wood={i}'] = {'model': f'{NS}:block/{crown}'}
    save(ASSETS / f'models/block/{trunk}.json', {
        'parent': 'minecraft:block/cube_column',
        'textures': {'side': f'minecraft:block/{name}_log', 'end': f'minecraft:block/{name}_log_top'},
    })
    save(ASSETS / f'models/block/{crown}.json', {
        'parent': 'minecraft:block/leaves', 'render_type': 'minecraft:cutout_mipped',
        'textures': {'all': f'minecraft:block/{name}_leaves'},
    })

save(ASSETS / 'blockstates/ent_trunk.json', {'variants': log_variants})
save(ASSETS / 'blockstates/ent_crown.json', {'variants': leaf_variants})
for tag_file, kind in [('mineable/axe', 'ent_trunk'), ('logs', 'ent_trunk'), ('leaves', 'ent_crown')]:
    path = DATA / f'minecraft/tags/blocks/{tag_file}.json'
    values = json.loads(path.read_text(encoding='utf-8')) if path.exists() else {'replace': False, 'values': []}
    if f'{NS}:{kind}' not in values['values']:
        values['values'].append(f'{NS}:{kind}')
        save(path, values)

palettes = [
    [(90,64,40), (110,77,45), (125,90,53), (68,47,35), (145,107,64)],
    [(171,156,132), (201,186,158), (217,202,174), (88,76,65), (228,213,192)],
    [(62,45,29), (77,53,34), (97,69,44), (44,34,25), (121,85,51)],
]
out = ASSETS / 'textures/entities'
out.mkdir(parents=True, exist_ok=True)
for i, name in enumerate(species):
    rng = Random(301187 + i)
    tex = Image.new('RGBA', (256, 256))
    draw = ImageDraw.Draw(tex)
    palette = palettes[i]
    for x in range(256):
        grain = rng.choices(range(5), (6, 6, 2, 1, 1))[0]
        for y in range(256):
            drift = (x // 4 + y // 13 + (y // 38) % 3) % 9
            color = palette[grain]
            if drift in (0, 1):
                color = palette[3 if drift == 0 and i != 1 else 2]
            shift = rng.randrange(-5, 6)
            draw.point((x, y), fill=tuple(max(0, min(255, c + shift)) for c in color))
    for _ in range(35 if i == 1 else 21):
        x, y = rng.randrange(250), rng.randrange(253)
        draw.line((x, y, x + rng.randint(2, 11), y), fill=palette[3], width=rng.choice((1, 2, 3)))
    for bounds in [(185, 83, 238, 105), (101, 10, 124, 43), (13, 100, 43, 125)]:
        x0, y0, x1, y1 = bounds
        for x in range(x0, x1 + 1, 2):
            for y in range(y0, y1 + 1, 2):
                if rng.randrange(7) < 4:
                    color = rng.choice(('#555d34', '#78874b', '#687643', '#3c4f31'))
                    draw.rectangle((x, y, x + 1, y + 1), fill=color)
    draw.polygon([(22,158),(26,157),(29,159),(28,164),(23,164)], fill='#19180f')
    draw.polygon([(31,159),(35,157),(39,158),(38,164),(32,164)], fill='#19180f')
    draw.line([(24,169),(26,168),(30,169),(35,167),(37,168)], fill=palette[3], width=2)
    draw.rectangle((25,160,28,162), fill='#9cba52')
    draw.rectangle((33,160,36,162), fill='#9cba52')
    tex.save(out / f'forest_ent_{name}.png')

glow = Image.new('RGBA', (256, 256))
eyes = ImageDraw.Draw(glow)
for x in (25, 33):
    eyes.rectangle((x, 160, x + 3, 162), fill='#9db957')
    eyes.line((x + 1, 161, x + 2, 161), fill='#e4ed9c')
glow.save(out / 'forest_ent_eyes.png')

for language, items in {
    'uk_ua': ('Ент', 'Пагін позначає справжню стежку. Шукай парну мітку далі.',
              'Мітка підтверджує шлях. Повернись до неї, якщо стежка пропаде.',
              'На роздоріжжі довіряй гілці з такими знаками.',
              'Якщо дорога повертає до тих самих дерев, звір цей знак із берестяною картою.'),
    'en_us': ('Ent', 'The sprout marks a true trail. Look for its matching mark ahead.',
              'This mark anchors the trail. Return to it if the path vanishes.',
              'At a fork, trust the trail marked like this one.',
              'If the trail brings you back to the same trees, check this mark against the birchbark map.'),
}.items():
    file = ASSETS / f'lang/{language}.json'
    original = file.read_text(encoding='utf-8')
    content = json.loads(original)
    additions = {f'entity.{NS}.forest_ent': items[0], **{f'forest.{NS}.mark.{i}': line for i, line in enumerate(items[1:])}}
    missing = {key: value for key, value in additions.items() if key not in content}
    if missing:
        prefix = original.rstrip()[:-1].rstrip()
        file.write_text(prefix + ',\n' + json.dumps(missing, ensure_ascii=False, indent=2)[2:] + '\n', encoding='utf-8')
