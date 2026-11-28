"""Textured preview from the actual Java wayside builds exported by WaysideCheck.

Signs and bell use preview-only geometry because Minecraft renders them as block
entities. All other blocks use their actual resource models and textures.
"""
from pathlib import Path
import json
from PIL import Image, ImageDraw, ImageFont
import preview_rural_mills as render

ROOT = Path(__file__).resolve().parent.parent
FOLDER = Path('E:/MinecraftRuns/codex-plan2-check/preview')
original_applications = render.applications
font = ImageFont.truetype('C:/Windows/Fonts/arial.ttf', 18)


def box(low, high, texture):
    return {'from': low, 'to': high, 'faces': {
        face: {'texture': texture, 'uv': [0, 0, 16, 16]}
        for face in ('up', 'down', 'north', 'south', 'east', 'west')}}


def applications(row):
    if row['block'] == 'minecraft:spruce_wall_sign':
        key = 'preview:sign_' + '_'.join(map(str, row['pos']))
        atlas = Image.new('RGBA', (256, 128), (128, 91, 53, 255))
        draw = ImageDraw.Draw(atlas)
        for y in (1, 32, 64, 96, 126):
            draw.line((0, y, 255, y), fill=(102, 70, 40), width=2)
        for i, line in enumerate(row.get('text', [])):
            draw.text((128, 6 + 30 * i), line, font=font,
                      anchor='mt', fill=(25, 23, 19))
        render.IMAGES[key] = atlas
        element = box([0, 4, 14], [16, 12, 16], key)
        render.MODELS[key] = {'elements': [element]}
        return [{'model': key, 'y': {
            'north': 0, 'east': 90, 'south': 180, 'west': 270
        }[row['state']['facing']]}]
    if row['block'] == 'minecraft:bell':
        key = 'preview:bell'
        render.MODELS[key] = {'elements': [
            box([6, 10, 6], [10, 16, 10], 'minecraft:block/dark_oak_planks'),
            box([5, 4, 5], [11, 11, 11], 'minecraft:block/gold_block'),
            box([4, 2, 4], [12, 5, 12], 'minecraft:block/gold_block')]}
        return [{'model': key}]
    return original_applications(row)


render.applications = applications
out = Image.new('RGB', (1600, 1400))
for i, (name, caption) in enumerate((
    ('wayside_0', 'Капличка з дзвоном і вівтарем'),
    ('wayside_1', 'Ніша з іконою та лавами'),
    ('wayside_2', 'Придорожній хрест під дашком'),
    ('wayside_tatar', 'Кримськотатарський молитовний притулок'),
)):
    rows = json.loads((FOLDER / (name + '.json')).read_text(encoding='utf-8'))
    panel = render.render(rows, name, (800, 700), caption)
    out.paste(panel, ((i % 2) * 800, (i // 2) * 700))
out.save(ROOT / 'blockbench/waysides_preview.png')
print(ROOT / 'blockbench/waysides_preview.png')
