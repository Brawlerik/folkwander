"""Render blocks recorded from actual Java builders, including a cutaway of the church."""
from pathlib import Path
import json
from PIL import Image
from preview_rural_mills import render

ROOT=Path(__file__).resolve().parent.parent
FOLDER=Path('E:/MinecraftRuns/codex-plan2-check/preview')
def rows(name):
    return json.loads((FOLDER/(name+'.json')).read_text())

def show_floor(blocks):
    # The recorder's default terrain is flat grass; unchanged ground is implicit in its JSON.
    blocks=[b for b in blocks if b['pos'][1]>=0]
    occupied={tuple(b['pos']) for b in blocks}
    for x in range(min(b['pos'][0] for b in blocks),max(b['pos'][0] for b in blocks)+1):
        for z in range(min(b['pos'][2] for b in blocks),max(b['pos'][2] for b in blocks)+1):
            if (x,0,z) not in occupied:
                blocks.append({'pos':[x,0,z],'block':'minecraft:grass_block','state':{}})
    return [dict(b,pos=[b['pos'][0],b['pos'][1]+1,b['pos'][2]]) for b in blocks]

church=rows('church_naddnipro')
interior=[b for b in church if b['pos'][2]<19 and b['pos'][1]<=5 and
          (b['pos'][1]==0 or b['pos'][0]>3 and b['pos'][2]>3)]
cemetery=[b for b in church if b['pos'][2]>=19]
panels=[(church,'Собор і церковне подвір’я'),(interior,'Іконостас, престол і нава — розріз'),
        (cemetery,'Цвинтар: алея й окремі могили'),
        (rows('yard_naddnipro'),'Хата й господарський двір'),
        (rows('yard_polissia_garden'),'Поліська хата з городом'),
        (rows('church_hutsul'),'Гуцульська хрестова церква'),
        (rows('square_naddnipro'),'Майдан і ринок — вільні проходи'),
        (rows('church_podillia'),'Подільський храм із дзвіницею')]
sheet=Image.new('RGB',(1800,2400),(198,216,220))
for i,(blocks,title) in enumerate(panels):
    sheet.paste(render(show_floor(blocks),'village',(900,600),title),(i%2*900,i//2*600))
sheet.save(ROOT/'blockbench/village_details_preview.png')
print('Saved village_details_preview.png from recorded Java blocks.')
