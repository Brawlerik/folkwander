"""Render the actual baked Java meshes exported by TravelerCheck (no game client)."""
from pathlib import Path
import json,math
from PIL import Image,ImageDraw,ImageFont

ROOT=Path(__file__).resolve().parent.parent
FOLDER=Path('E:/MinecraftRuns/codex-plan2-check/preview')
TEXTURES=ROOT/'src/main/resources/assets/mythology_olenchik/textures/entities'
def draw_mesh(mesh,back=False,size=(580,820),title=''):
    faces=[]
    for face in mesh:
        points=[[-p[0] if back else p[0],p[1],-p[2] if back else p[2],*p[3:]] for p in face['points']]
        if 'normal' in face:
            n=face['normal'];normal=(-n[0],n[1],-n[2]) if back else n
        else:
            a,b,c=points[0],points[1],points[3]
            u=[b[i]-a[i] for i in range(3)];v=[c[i]-a[i] for i in range(3)]
            normal=[u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0]]
        if -normal[0]+normal[1]-normal[2]<=0:continue
        faces.append((sum(p[0]+p[2]-.05*p[1] for p in points)/4,points,face['texture'],normal))
    def projection(p):return (p[0]-p[2])*math.cos(math.pi/6),-(p[0]+p[2])*.5-p[1]
    coords=[projection(p) for _,pts,_,_ in faces for p in pts]
    low=[min(p[i] for p in coords) for i in range(2)];high=[max(p[i] for p in coords) for i in range(2)]
    scale=min((size[0]-60)/(high[0]-low[0]),(size[1]-115)/(high[1]-low[1]))
    ox=(size[0]-(low[0]+high[0])*scale)/2;oy=40-low[1]*scale
    def project(p):x,y=projection(p);return ox+x*scale,oy+y*scale
    image=Image.new('RGB',size,'#c6d5d5');draw=ImageDraw.Draw(image);cache={}
    for _,points,path,normal in sorted(faces,reverse=True,key=lambda f:f[0]):
        if path not in cache:cache[path]=Image.open(TEXTURES/path).convert('RGBA')
        tex=cache[path];shade=.75+.22*max(0,normal[1])-.09*max(0,normal[0])
        def at(a,b):return [points[0][i]*(1-a)*(1-b)+points[1][i]*a*(1-b)+points[2][i]*a*b+points[3][i]*(1-a)*b for i in range(5)]
        n=16
        for a in range(n):
            for b in range(n):
                sample=at((a+.5)/n,(b+.5)/n)
                color=tex.getpixel((min(tex.width-1,max(0,int(sample[3]*tex.width))),min(tex.height-1,max(0,int(sample[4]*tex.height)))))
                if color[3]<32:continue
                corners=[project(at(a/n,b/n)),project(at((a+1)/n,b/n)),project(at((a+1)/n,(b+1)/n)),project(at(a/n,(b+1)/n))]
                draw.polygon(corners,fill=tuple(int(c*shade) for c in color[:3]))
    font=ImageFont.truetype('C:/Windows/Fonts/arial.ttf',23)
    draw.text((20,size[1]-46),title,font=font,fill='#263b3d')
    return image

if __name__=='__main__':
    traveler=json.loads((FOLDER/'traveler_mesh.json').read_text(encoding='utf-8'))
    sack_person=json.loads((FOLDER/'traveler_sack_mesh.json').read_text(encoding='utf-8'))
    sack=json.loads((FOLDER/'sack_mesh.json').read_text(encoding='utf-8'))
    sheet=Image.new('RGB',(1800,820),'#c6d5d5')
    sheet.paste(draw_mesh(sack_person,size=(500,820),title='Мішок — спереду'),(0,0))
    sheet.paste(draw_mesh(sack_person,True,(500,820),'Зав’язаний мішок'),(500,0))
    sheet.paste(draw_mesh(traveler,True,(500,820),'Рюкзак — окремий варіант'),(1000,0))
    sheet.paste(draw_mesh(sack,True,(300,440),'Мішок із речами'),(1500,0))
    atlas=Image.open(TEXTURES/'traveler_sack.png').convert('RGB').resize((256,256),Image.Resampling.NEAREST)
    sheet.paste(atlas,(1520,470))
    ImageDraw.Draw(sheet).text((1520,750),'Атлас 64 × 64',font=ImageFont.truetype('C:/Windows/Fonts/arial.ttf',21),fill='#263b3d')
    sheet.save(ROOT/'blockbench/traveler_preview.png')
    print('Saved traveler_preview.png from baked Java model vertices.')
