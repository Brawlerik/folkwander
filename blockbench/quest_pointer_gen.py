from PIL import Image
A = 'src/main/resources/assets/mythology_olenchik/'
P = {'.': None, 'k': (40, 28, 20), 'w': (120, 80, 44), 'W': (160, 112, 64), 'g': (226, 184, 90), 'G': (255, 226, 140), 'r': (150, 40, 34)}
rows = [
 '..........kkk...',
 '.........kgGgk..',
 '........kgGrGgk.',
 '........kGrrrGk.',
 '........kgGrGgk.',
 '.........kgGgk..',
 '........kWkkk...',
 '.......kWwk.....',
 '......kWwk......',
 '.....kWwk.......',
 '....kWwk........',
 '...kWwk.........',
 '..kWwk..........',
 '.kWwk...........',
 '.kkk............',
 '................']
im = Image.new('RGBA', (16, 16))
for y, row in enumerate(rows):
    for x, c in enumerate(row):
        if P[c]: im.putpixel((x, y), P[c] + (255,))
im.save(A + 'textures/item/quest_pointer.png')
open(A + 'models/item/quest_pointer.json', 'w').write('{\n  "parent": "item/handheld",\n  "textures": {"layer0": "mythology_olenchik:item/quest_pointer"}\n}\n')
