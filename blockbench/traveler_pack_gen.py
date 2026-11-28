"""Pixel-painted cloth, leather, stitched seams and a rolled blanket for the traveler layer."""
from pathlib import Path
import json
from PIL import Image,ImageDraw

ROOT=Path(__file__).resolve().parent.parent
image=Image.new('RGBA',(64,64),(151,126,83,255))
d=ImageDraw.Draw(image)
# Alternating warp and weft; individually placed hems and fold lines below.
for y in range(64):
    for x in range(64):
        image.putpixel((x,y),((160,138,96,255) if (x+y)%4==0 else (143,119,78,255) if x%2==0 and y%2 else (151,126,83,255)))
for x in (0,4,12,16,23):
    d.line((x,4,x,12),fill='#685434')
    for y in (5,7,9,11):d.point((x+1,y),fill='#d2bd87')
for y in (4,12):
    d.line((0,y,23,y),fill='#725b38')
    for x in range(1,24,3):d.point((x,y+1),fill='#e0c998')
# Worn leather flap, pocket gussets, reinforcement and shoulder harness.
for box in ((26,0,53,8),(0,26,26,33),(26,12,49,19),(50,20,63,37)):
    d.rectangle(box,fill='#674b31')
    x0,y0,x1,y1=box
    d.line((x0,y0,x1,y0),fill='#a37a4c');d.line((x0,y1,x1,y1),fill='#3f3023')
    for x in range(x0+1,x1,3):d.point((x,y0+1),fill='#d0ad74')
    for y in range(y0+2,y1,3):d.point((x0+1,y),fill='#b08c58')
d.line((30,4,36,3,45,4),fill='#805b37');d.line((42,5,47,6),fill='#4d3928')
for x in (30,44):
    d.rectangle((x,13,x+3,16),outline='#c0a36b');d.point((x+1,14),fill='#3b3025')
# Indigo wool blanket, fine light stripes and two leather ties.
d.rectangle((0,40,31,48),fill='#405e69')
for y in (40,43,47):d.line((0,y,31,y),fill='#9daca1')
for x in range(2,31,4):d.line((x,41,x+1,46),fill='#547882')
for x in (6,23):d.rectangle((x,40,x+1,48),fill='#63492e');d.point((x,42),fill='#ccae79')
# Wood grain and a dark rim on the hanging cup.
d.rectangle((42,40,52,47),fill='#8c6540')
for x in (43,46,49,52):d.line((x,41,x,47),fill='#4e3c2b');d.line((x+1,41,x+1,47),fill='#b48a55')
d.line((42,43,52,43),fill='#40372c')
# Brass buckles with a darker center and a bright upper edge.
d.rectangle((54,44,61,49),fill='#a28a51');d.rectangle((55,45,60,48),fill='#4b3c26')
d.line((54,44,61,44),fill='#e1c47e');d.line((57,44,57,49),fill='#baa068')
out=ROOT/'src/main/resources/assets/mythology_olenchik/textures/entities/traveler_pack.png'
out.parent.mkdir(parents=True,exist_ok=True);image.save(out)
image.resize((512,512),Image.Resampling.NEAREST).save(ROOT/'blockbench/traveler_pack_atlas.png')
print('Generated traveler_pack.png (64 x 64).')
# Separate atlas for the soft tied sack: coarse linen, gathered folds and twisted rope.
sack=Image.new('RGBA',(64,64),'#af9870');p=ImageDraw.Draw(sack)
for y in range(64):
    for x in range(64):
        if x%3==0:p.point((x,y),fill='#a28a61')
        elif (x+y)%4==0:p.point((x,y),fill='#bea780')
for y0,y1,edges in ((6,11,(6,11,17,23,29)),(20,23,(5,10,16,21,26)),(30,33,(5,9,15,20,24)),(3,6,(35,39,43,46)),(11,13,(35,39,44,48))):
    for x in edges:
        p.line((x,y0,x-1,y1),fill='#89704b');p.line((x+1,y0,x,y1),fill='#ccb58c')
for y in (5,21,31):
    p.line((0,y,29,y),fill='#796242')
    for x in range(1,30,2):p.line((x,y,x,y+1),fill='#d9c49d')
for y in range(16):
    for x in range(50,64):p.point((x,y),fill=('#6b5133' if (x+y)%3 else '#c6a573'))
for y in range(16,39):
    for x in range(48,64):p.point((x,y),fill=('#795937' if (x-y)%3 else '#c3a06d'))
p.rectangle((0,40,12,47),fill='#805d38')
for x in (1,4,7,10):p.line((x,40,x,47),fill='#b89359')
p.rectangle((16,40,25,44),fill='#7a3c30')
for y in (40,43):p.line((16,y,25,y),fill='#dab992')
sack.save(out.with_name('traveler_sack.png'))
sack.resize((512,512),Image.Resampling.NEAREST).save(ROOT/'blockbench/traveler_sack_atlas.png')
print('Generated traveler_sack.png (64 x 64).')
for lang,name in (('uk_ua','Кінь подорожнього'),('en_us',"Traveler's Horse")):
    path=ROOT/'src/main/resources/assets/mythology_olenchik/lang'/f'{lang}.json'
    data=json.loads(path.read_text(encoding='utf-8'));data['entity.mythology_olenchik.traveler_horse']=name
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
