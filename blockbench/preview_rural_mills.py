"""Offline textured preview of the actual Java-built mill blocks (no Minecraft launch)."""
from pathlib import Path
import json,math,io,zipfile,copy
from PIL import Image,ImageDraw,ImageFont
import preview_models as pm
ROOT=Path(__file__).resolve().parent.parent
ASSETS=ROOT/'src/main/resources/assets'
JAR=Path('E:/MinecraftRuns/mcreator-gradle/caches/forge_gradle/minecraft_repo/versions/1.20.1/client-extra.jar')
Z=zipfile.ZipFile(JAR)
MODELS={};IMAGES={}
def split(name):return name.split(':',1) if ':' in name else ('minecraft',name)
def read(name,kind):
 ns,p=split(name);file=ASSETS/ns/kind/(p+'.json')
 if file.exists():return json.loads(file.read_text(encoding='utf-8'))
 try:return json.loads(Z.read(f'assets/{ns}/{kind}/{p}.json'))
 except KeyError:return {}
def model(name):
 if name in MODELS:return MODELS[name]
 data=read(name,'models')
 if 'parent' in data:
  parent=copy.deepcopy(model(data['parent']));parent.update({k:v for k,v in data.items() if k!='textures'});parent['textures']=dict(parent.get('textures',{}),**data.get('textures',{}));data=parent
 MODELS[name]=data;return data

def texture(ref,textures):
 for _ in range(10):
  if not ref.startswith('#'):break
  ref=textures.get(ref[1:],'')
 if not ref:return None
 if ref not in IMAGES:
  ns,p=split(ref);path=ASSETS/ns/'textures'/(p+'.png')
  try:IMAGES[ref]=Image.open(path if path.exists() else io.BytesIO(Z.read(f'assets/{ns}/textures/{p}.png'))).convert('RGBA')
  except (KeyError,FileNotFoundError):IMAGES[ref]=Image.new('RGBA',(16,16),(125,105,73,255))
 return IMAGES[ref]

def condition(when,state):
 if not when:return True
 if 'OR' in when:return any(condition(w,state) for w in when['OR'])
 if 'AND' in when:return all(condition(w,state) for w in when['AND'])
 return all(state.get(k,'false') in str(v).split('|') for k,v in when.items())

def applications(row):
 block,state=row['block'],dict(row['state'])
 if block in ('mythology_olenchik:mill_sails','mythology_olenchik:water_wheel'):state['rotor']='true'
 data=read(block,'blockstates');out=[]
 for key,value in data.get('variants',{}).items():
  when=dict(part.split('=',1) for part in key.split(',') if '=' in part)
  if condition(when,state):out.append(value[0] if isinstance(value,list) else value);break
 for p in data.get('multipart',[]):
  if condition(p.get('when',{}),state):out.append(p['apply'][0] if isinstance(p['apply'],list) else p['apply'])
 if not out:out=[{'model':split(block)[0]+':block/'+split(block)[1]}]
 return out

def scene(rows,turn=False):
 polys=[]
 for row in rows:
  bx,by,bz=row['pos'];block=row['block']
  if by<0:continue
  rotor=block in ('mythology_olenchik:mill_sails','mythology_olenchik:water_wheel')
  for app in applications(row):
   m=model(app['model'])
   if not m.get('elements'):
    m=model('minecraft:block/spruce_planks')
   for e in m.get('elements',[]):
    for name,face in e.get('faces',{}).items():
     if name not in pm.FACES:continue
     pts=[]
     for point in pm.FACES[name](e['from'],e['to']):
      p=pm.rotp(point,e.get('rotation'))
      if rotor:
       size=3 if block=='mythology_olenchik:mill_sails' else 2
       p=tuple((v-8)*size+8 for v in p)
      if app.get('x'):p=pm.rotp(p,{'angle':app['x'],'axis':'x','origin':[8,8,8]})
      if app.get('y'):p=pm.rotp(p,{'angle':-app['y'],'axis':'y','origin':[8,8,8]})
      pts.append((bx+p[0]/16,by+p[1]/16,bz+p[2]/16))
     if turn:pts=[(p[2],p[1],13-p[0]) for p in pts]
     a,b,c=pts[0],pts[1],pts[3];u=[b[i]-a[i] for i in range(3)];v=[c[i]-a[i] for i in range(3)]
     normal=(-(u[1]*v[2]-u[2]*v[1]),-(u[2]*v[0]-u[0]*v[2]),-(u[0]*v[1]-u[1]*v[0]))
     if -normal[0]+normal[1]-normal[2]<=0:continue
     if max(p[1] for p in pts)<1 and block!='mythology_olenchik:water_wheel':continue
     depth=sum(p[0]+p[2]-.05*p[1] for p in pts)/4
     polys.append((depth,pts,face.get('uv',[0,0,16,16]),texture(face.get('texture',''),m.get('textures',{})),name))
 return sorted(polys,key=lambda p:-p[0])

def projected(p):x,y,z=p;return ((x-z)*math.cos(math.pi/6),-(x+z)*.5-y)
def render(rows,kind,size=(850,800),caption=None):
 polys=scene(rows,kind=='water');uv=[projected(p) for _,pts,*_ in polys for p in pts]
 lo=[min(p[i] for p in uv) for i in range(2)];hi=[max(p[i] for p in uv) for i in range(2)]
 scale=min((size[0]-90)/(hi[0]-lo[0]),(size[1]-115)/(hi[1]-lo[1]));ox=(size[0]-(hi[0]+lo[0])*scale)/2;oy=55-lo[1]*scale
 def project(p):u,v=projected(p);return ox+u*scale,oy+v*scale
 im=Image.new('RGB',size,(198,216,220));d=ImageDraw.Draw(im)
 view=lambda p:(p[2],p[1],13-p[0]) if kind=='water' else p
 ground=[project(view(p)) for p in ((-1,1,0),(15,1,0),(15,1,13),(-1,1,13))];d.polygon(ground,fill=(101,127,76))
 if kind=='water':d.polygon([project(view(p)) for p in ((15,0,0),(19,0,0),(19,0,12),(15,0,12))],fill=(78,137,157))
 for _,pts,uv,tex,name in polys:
  if tex is None:continue
  n=8;light={'up':1,'north':.82,'west':.72,'east':.8,'south':.84}.get(name,.8)
  def at(a,b):return tuple(pts[0][i]*(1-a)*(1-b)+pts[1][i]*a*(1-b)+pts[2][i]*a*b+pts[3][i]*(1-a)*b for i in range(3))
  for a in range(n):
   for b in range(n):
    u=uv[0]+(uv[2]-uv[0])*(a+.5)/n;v=uv[1]+(uv[3]-uv[1])*(b+.5)/n
    color=tex.getpixel((max(0,min(tex.width-1,int(u/16*tex.width))),max(0,min(tex.height-1,int(v/16*tex.height)))))
    if color[3]<32:continue
    d.polygon([project(at(a/n,b/n)),project(at((a+1)/n,b/n)),project(at((a+1)/n,(b+1)/n)),project(at(a/n,(b+1)/n))],fill=tuple(int(c*light) for c in color[:3]))
 font=ImageFont.truetype('C:/Windows/Fonts/arial.ttf',23)
 d.text((24,size[1]-48),caption or {'wind':'Стовповий вітряк','tower':'Шатровий млин','gallery':'Вітряк із галереєю','water':'Водяний млин на березі'}.get(kind,kind),font=font,fill=(36,42,31))
 return im
if __name__=='__main__':
 folder=Path('E:/MinecraftRuns/codex-plan2-check/preview');out=Image.new('RGB',(1700,800))
 for i,kind in enumerate(('wind','water')):out.paste(render(json.loads((folder/(kind+'.json')).read_text()),kind),(850*i,0))
 out.save(ROOT/'blockbench/rural_mills_preview.png')
 # Fit the detail previews to their true bounds, so sails and the hopper are never cropped.
 original=pm.load_model
 def fit(name):
  m=copy.deepcopy(original(name));points=[p for e in m.get('elements',[]) for p in (e['from'],e['to'])]
  low=[min(p[i] for p in points) for i in range(3)];high=[max(p[i] for p in points) for i in range(3)];s=min(1,17/max(high[i]-low[i] for i in range(3)))
  def change(p):return [(p[0]-(low[0]+high[0])/2)*s+8,(p[1]-low[1])*s,(p[2]-(low[2]+high[2])/2)*s+8]
  for e in m.get('elements',[]):
   e['from']=change(e['from']);e['to']=change(e['to'])
   if e.get('rotation'):e['rotation']['origin']=change(e['rotation']['origin'])
  return m
 pm.load_model=fit
 sheet=Image.new('RGBA',(4*330,350),(189,200,200,255))
 for i,name in enumerate(('millstones_3','flour_sack_8','mill_sails_rotor','water_wheel_rotor')):sheet.alpha_composite(pm.render('mythology_olenchik:block/'+name,330),(i*330,0))
 sheet.save(ROOT/'blockbench/rural_mill_parts.png')
 print('Mill previews saved.')
