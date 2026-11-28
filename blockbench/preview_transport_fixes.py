"""Inspect real Java meshes and fair construction exported by TransportWorldCheck."""
from pathlib import Path
import json, zipfile
from PIL import Image, ImageDraw, ImageFont
import preview_traveler as mesh
import preview_rural_mills as blocks

ROOT = Path(__file__).resolve().parent.parent
FOLDER = Path('E:/MinecraftRuns/terrain-caravan-fix')
JAR = Path('E:/MinecraftRuns/mcreator-gradle/caches/forge_gradle/minecraft_repo/versions/1.20.1/client-extra.jar')
with zipfile.ZipFile(JAR) as jar:
    (FOLDER / 'horse.png').write_bytes(jar.read('assets/minecraft/textures/entity/horse/horse_brown.png'))
(FOLDER / 'harness.png').write_bytes((mesh.TEXTURES / 'harness.png').read_bytes())
mesh.TEXTURES = FOLDER
horse = json.loads((FOLDER / 'horse_harness.json').read_text(encoding='utf-8'))
image = mesh.draw_mesh(horse, size=(1000, 850), title='Кінь звичайного розміру · тонка збруя та посторонки')
image.save(ROOT / 'blockbench/harness_fixes_preview.png')
fair = json.loads((FOLDER / 'fair_terraces.json').read_text(encoding='utf-8'))
# The fixture's sample terrain is a slope; use the real placed ground and structures.
preview = blocks.render(fair, 'fair', (1500, 1050), 'Ярмарок: різні рівні шатрів, відкриті проходи')
preview.save(ROOT / 'blockbench/fair_terraces_preview.png')
print('Saved harness_fixes_preview.png and fair_terraces_preview.png')
