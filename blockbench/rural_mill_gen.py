"""Hand-drawn materials and block-native rural mill models. Run independently of a live Minecraft client."""
from pathlib import Path
import json, math, random
from PIL import Image, ImageDraw
ROOT=Path(__file__).resolve().parent.parent
ASSET=ROOT/'src/main/resources/assets/mythology_olenchik'
DATA=ROOT/'src/main/resources/data/mythology_olenchik'
TEX=ASSET/'textures/block/rural_mill'
TEX.mkdir(parents=True,exist_ok=True)

def write(path,data):
 path.parent.mkdir(parents=True,exist_ok=True);path.write_text(json.dumps(data,ensure_ascii=False,indent=2),encoding='utf-8')
def save(im,name): im.save(TEX/(name+'.png'))
def fabric(name,base):
 im=Image.new('RGBA',(32,32),base);d=ImageDraw.Draw(im)
 for x in range(0,32,2):
  d.line((x,0,x,31),fill=(base[0]-4,base[1]-4,base[2]-3,255))
 for y in range(1,32,2):
  for x in range(y%4,32,4):d.line((x,y,x+1,y),fill=(min(255,base[0]+7),min(255,base[1]+7),min(255,base[2]+6),255))
 for y in (2,29):
  d.line((0,y,31,y),fill=(106,84,57,255))
  for x in range(1,32,3):d.point((x,y+1),fill=(231,210,163,255))
 return im
save(fabric('canvas',(201,187,147,255)),'canvas')
im=fabric('sack',(196,175,131,255));d=ImageDraw.Draw(im)
for y in range(2,30,3):
 for x in (2,29):d.line((x,y,x,y+1),fill=(161,139,99,255))
for y in range(5,30,6):
 d.line((4,y,9,y-1),fill=(184,156,109,255));d.line((22,y-1,27,y),fill=(126,99,64,255))
d.line((16,24,16,8),fill=(147,122,78,255))
for y in (11,15,19):
 d.line((16,y+1,12,y-2),fill=(147,122,78,255));d.line((16,y+1,20,y-2),fill=(147,122,78,255))
save(im,'sack')
im=Image.new('RGBA',(32,32),(99,73,47,255));d=ImageDraw.Draw(im)
for x in (0,8,16,24):
 d.line((x,0,x,31),fill=(53,39,27,255));d.line((x+1,0,x+1,31),fill=(143,108,68,255))
 for xx in (x+3,x+5):d.line((xx,0,xx+(1 if xx%2 else -1),31),fill=(88,61,38,255))
for x,y in ((4,8),(21,23),(12,28)):
 d.ellipse((x-2,y-3,x+2,y+3),outline=(65,45,29,255));d.line((x,y-2,x,y+2),fill=(43,33,23,255))
for x in (3,27):
 for y in (3,28):d.rectangle((x,y,x+1,y+1),fill=(50,47,40,255));d.point((x,y),fill=(143,138,117,255))
save(im,'wood')
im=Image.new('RGBA',(32,32),(142,140,127,255));d=ImageDraw.Draw(im);r=random.Random(941)
for _ in range(100):
 x,y=r.randrange(32),r.randrange(32);c=r.choice([(153,150,138,255),(128,127,116,255),(169,166,150,255)])
 d.line((x,y,x+1,y),fill=c)
for y in (4,14,25):
 d.line((0,y,31,y+1),fill=(104,106,97,255));d.line((0,y+2,31,y+3),fill=(162,158,145,255))
save(im,'stone_side')
im=Image.new('RGBA',(32,32),(158,155,140,255));d=ImageDraw.Draw(im)
d.ellipse((1,1,30,30),outline=(106,107,97,255),width=2);d.ellipse((4,4,27,27),outline=(187,182,163,255))
for k in range(8):
 a=k*math.pi/4
 points=[]
 for rad in (5,10,14):
  t=a+.14*(rad-5);points.append((16+math.cos(t)*rad,16+math.sin(t)*rad))
 d.line(points,fill=(87,92,85,255),width=1)
 d.line([(x+1,y) for x,y in points],fill=(202,196,173,255))
d.rectangle((13,13,18,18),fill=(62,62,54,255));d.rectangle((14,14,17,17),fill=(92,77,51,255))
save(im,'stone_top')
im=Image.new('RGBA',(32,32),(221,213,184,255));d=ImageDraw.Draw(im)
for y in range(2,32,4):
 for x in range((y//4)%2,32,5):d.line((x,y,x+1,y),fill=(241,234,207,255))
save(im,'flour')
im=Image.new('RGBA',(16,16),(69,69,61,255));d=ImageDraw.Draw(im)
for y in (1,14):d.line((0,y,15,y),fill=(124,124,108,255))
for p in ((2,4),(10,11),(12,3)):d.point(p,fill=(130,84,42,255))
save(im,'iron')
textures={k:'mythology_olenchik:block/rural_mill/'+k for k in ('wood','stone_side','stone_top','sack','canvas','flour','iron')}

def box(x0,y0,z0,x1,y1,z1,tex='wood',rot=None,up=None):
 e={'from':[x0,y0,z0],'to':[x1,y1,z1], 'faces':{f:{'texture':'#'+(up if f=='up' and up else tex),'uv':[0,0,16,16]} for f in ('north','south','east','west','up','down')}}
 if rot:e['rotation']={'origin':list(rot[2]),'axis':rot[1],'angle':rot[0],'rescale':False}
 return e

def model(name,elements):
 write(ASSET/'models/block'/f'{name}.json',{'ambientocclusion':True,'render_type':'cutout','textures':dict(textures,particle=textures['wood']),'elements':elements})
def disc(y0,y1,rot=0):
 return [box(2,y0,4,14,y1,12,'stone_side',(rot,'y',(8,9,8)) if rot else None,'stone_top'),box(4,y0,2,12,y1,14,'stone_side',(rot,'y',(8,9,8)) if rot else None,'stone_top')]
base=[box(1,0,1,15,2,15),box(2,2,2,4,4,14),box(12,2,2,14,4,14)]+disc(4,7)+[box(3,7,3,13,7.5,13,'iron'),box(7,2,7,9,32,9),box(5,1,0,11,2,4),box(6,2,-2,10,3,2)]
hopper=[box(4,16,3,5,24,13,'wood',(22.5,'z',(4,16,8))),box(11,16,3,12,24,13,'wood',(-22.5,'z',(12,16,8))),box(3,16,4,13,24,5,'wood',(-22.5,'x',(8,16,4))),box(3,16,11,13,24,12,'wood',(22.5,'x',(8,16,12))),box(4,16,4,12,17,12),box(6,14,6,10,16,10),box(1.5,22,1.5,14.5,23,2.5,'iron'),box(1.5,22,13.5,14.5,23,14.5,'iron')]
variants={}
angles=(0,0,22.5,45,-22.5,0,22.5,0)
for stage in range(8):
 e=base+disc(8,11,angles[stage])+hopper
 if 0<stage<7:e+=[box(3,21,3,13,21.3,13,'flour')]
 if stage==7:e+=[box(4,1,-2,12,2,2,'flour')]
 name=f'millstones_{stage}';model(name,e)
 for facing,rotation in (('north',0),('east',90),('south',180),('west',270)):
  variants[f'facing={facing},stage={stage}']={'model':'mythology_olenchik:block/'+name,'y':rotation}
write(ASSET/'blockstates/millstones.json',{'variants':variants})
variants={}
for fill in range(9):
 h=3+fill
 e=[box(4,0,4,12,1,12,'sack'),box(2,1,3,14,max(2,h-1),13,'sack'),box(3,1,2,13,max(2,h-1),14,'sack'),box(3,h-1,3,13,h,13,'sack'),box(5,h,5,11,h+1,11,'sack'),box(4,h+.7,4,12,h+1.2,12,'canvas')]
 if fill:e+=[box(5,h+1.21,5,11,h+1.3,11,'flour')]
 name=f'flour_sack_{fill}';model(name,e)
 for f,r in (('north',0),('east',90),('south',180),('west',270)):variants[f'facing={f},fill={fill}']={'model':'mythology_olenchik:block/'+name,'y':r}
write(ASSET/'blockstates/flour_sack.json',{'variants':variants})
# Four framed sails. Geometry stays block-native; the renderer supplies the continuous rotation.
sails=[]
def quarter(e,k):
 e=dict(e);a=e['from'];b=e['to'];points=[]
 for x in (a[0],b[0]):
  for y in (a[1],b[1]):
   for z in (a[2],b[2]):
    xx,yy=x-8,y-8
    for _ in range(k):xx,yy=-yy,xx
    points.append((xx+8,yy+8,z))
 e['from']=[min(v[i] for v in points) for i in range(3)];e['to']=[max(v[i] for v in points) for i in range(3)]
 return e
arm=[box(7,8,6,9,30,8),box(9,12,5.5,17,28,5.8,'canvas'),box(16,11,5,17,29,7)]
arm += [box(7,yy,5,17,yy+.7,7) for yy in (12,16,20,24,28)]
for q in range(4):sails.extend(quarter(e,q) for e in arm)
sails += [box(4.5,4.5,4.5,11.5,11.5,9),box(6,6,4,10,10,5,'iron')]
model('mill_sails_rotor',sails)
# Wheel rim, spokes, and paddles are distinct boards; both sides are visible.
wheel=[]
def tangent(cx,cy,length,width,z0,z1,a):
 while a>45:a-=90;length,width=width,length
 while a<-45:a+=90;length,width=width,length
 return box(cx-length/2,cy-width/2,z0,cx+length/2,cy+width/2,z1,'wood',(a,'z',(cx,cy,8)))
for k in range(16):
 a=k*22.5;rad=math.radians(a);x=8+21*math.cos(rad);y=8+21*math.sin(rad)
 for z in (3,12):wheel.append(tangent(x,y,8.5,1.8,z,z+1,a+90))
 wheel.append(tangent(x,y,7,1.4,4,12,a+90))
for a in (0,45,90,135):wheel.append(tangent(8,8,42,1.8,7,9,a))
wheel += [box(4,4,6,12,12,10),box(6,6,5.5,10,10,6,'iron')]
model('water_wheel_rotor',wheel)
for name in ('mill_sails','water_wheel'):
 model(name,[box(5,5,6,11,11,16),box(4,4,12,12,12,14,'iron')])
 v={}
 for f,r in (('north',0),('east',90),('south',180),('west',270)):
  for moving in (False,True):v[f'facing={f},rotor={str(moving).lower()}']={'model':'mythology_olenchik:block/'+name+('_rotor' if moving else ''),'y':r}
 write(ASSET/'blockstates'/f'{name}.json',{'variants':v})
for name,parent in (('millstones','millstones_0'),('flour_sack','flour_sack_8'),('mill_sails','mill_sails_rotor'),('water_wheel','water_wheel_rotor')):
 write(ASSET/'models/item'/f'{name}.json',{'parent':'mythology_olenchik:block/'+parent})
 write(DATA/'loot_tables/blocks'/f'{name}.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'mythology_olenchik:'+name}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
recipes={
 'millstones':([' S ','SIS','PPP'],{'S':{'item':'minecraft:stone'},'I':{'item':'minecraft:iron_ingot'},'P':{'tag':'minecraft:planks'}}),
 'flour_sack':([' S ','SWS',' S '],{'S':{'item':'minecraft:string'},'W':{'item':'minecraft:brown_wool'}}),
 'mill_sails':(['PWP',' S ','PWP'],{'P':{'tag':'minecraft:planks'},'W':{'item':'minecraft:white_wool'},'S':{'item':'minecraft:stick'}}),
 'water_wheel':(['PPP','SIS','PPP'],{'P':{'tag':'minecraft:planks'},'I':{'item':'minecraft:iron_ingot'},'S':{'item':'minecraft:stick'}})
}
for name,(pattern,key) in recipes.items():write(DATA/'recipes'/f'{name}.json',{'type':'minecraft:crafting_shaped','pattern':pattern,'key':key,'result':{'item':'mythology_olenchik:'+name}})
for lang,labels in {'uk_ua':{'millstones':'Млинові жорна','flour_sack':'Полотняний мішок для борошна','mill_sails':'Крила стовпового вітряка','water_wheel':'Водяне колесо'},'en_us':{'millstones':'Millstones','flour_sack':'Flour Sack','mill_sails':'Post Mill Sails','water_wheel':'Water Wheel'}}.items():
 path=ASSET/'lang'/f'{lang}.json';data=json.loads(path.read_text(encoding='utf-8'))
 data.update({'block.mythology_olenchik.'+k:v for k,v in labels.items()});write(path,data)
print('Rural mill: materials, working stones, sacks, framed sails and paddle wheel generated.')

entries=[]
for name,weight,lo,hi in [('minecraft:wheat',7,4,12),('mythology_olenchik:boroshno',4,1,4),('minecraft:bread',2,1,2),('minecraft:string',2,1,3)]:
 entries.append({'type':'minecraft:item','name':name,'weight':weight,'functions':[{'function':'minecraft:set_count','count':{'min':lo,'max':hi}}]})
write(DATA/'loot_tables/chests/mill_store.json',{'type':'minecraft:chest','pools':[{'rolls':{'min':3,'max':6},'entries':entries}]})
for tool,items in [('pickaxe',['millstones']),('axe',['mill_sails','water_wheel']),('hoe',['flour_sack'])]:
 path=ROOT/'src/main/resources/data/minecraft/tags/blocks/mineable'/f'{tool}.json'
 data=json.loads(path.read_text(encoding='utf-8')) if path.exists() else {'replace':False,'values':[]}
 for item in items:
  name='mythology_olenchik:'+item
  if name not in data['values']:data['values'].append(name)
 write(path,data)
