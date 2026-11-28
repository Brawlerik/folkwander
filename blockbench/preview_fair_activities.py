"""Preview the exact fair game meshes and baked performer models without launching Minecraft."""
from pathlib import Path
import json, math
from PIL import Image, ImageDraw, ImageFont
import preview_traveler as actor_renderer

ROOT = Path(__file__).resolve().parent.parent
FOLDER = Path('E:/MinecraftRuns/terrain-caravan-fix')
ATLAS = Image.open(ROOT / 'src/main/resources/assets/mythology_olenchik/textures/block/fair_games.png').convert('RGBA')
FONT = ImageFont.truetype('C:/Windows/Fonts/arial.ttf', 23)


def render(faces, title, size=(850, 780)):
    def projection(p):
        return (p[0] - p[2]) * .866, (p[0] + p[2]) * .43 - p[1]
    points = [projection(p) for face in faces for p in face['vertices']]
    low = [min(p[i] for p in points) for i in range(2)]
    high = [max(p[i] for p in points) for i in range(2)]
    scale = min((size[0] - 100) / max(.01, high[0] - low[0]), (size[1] - 130) / max(.01, high[1] - low[1]))
    ox = size[0] / 2 - (low[0] + high[0]) * .5 * scale
    oy = 55 - low[1] * scale
    def screen(p):
        x, y = projection(p)
        return x * scale + ox, y * scale + oy
    image = Image.new('RGBA', size, '#c6d5d5')
    # Camera from +X/+Z. The common renderer and this preview use exactly the same vertices.
    faces = sorted(faces, key=lambda face: sum(p[0] + p[2] + .15 * p[1] for p in face['vertices']) / 4)
    for face in faces:
        p = face['vertices']
        u = [p[1][i] - p[0][i] for i in range(3)]
        v = [p[3][i] - p[0][i] for i in range(3)]
        normal = [u[1]*v[2]-u[2]*v[1], u[2]*v[0]-u[0]*v[2], u[0]*v[1]-u[1]*v[0]]
        length = math.sqrt(sum(x*x for x in normal))
        if length > .00001 and sum(normal) < -.00001 and face['alpha'] >= 1:
            continue
        shade = .8 if length < .00001 else .72 + .28 * max(0, normal[1] / length)
        rgb = [(face['color'] >> shift) & 255 for shift in (16, 8, 0)]
        tile = face['tile']; tx = (tile % 8)*16; ty = (tile // 8)*16
        layer = Image.new('RGBA', size)
        d = ImageDraw.Draw(layer)
        n = 10
        def at(a,b):
            return [p[0][i]*(1-a)*(1-b)+p[1][i]*a*(1-b)+p[2][i]*a*b+p[3][i]*(1-a)*b for i in range(3)]
        for x in range(n):
            for y in range(n):
                sample = ATLAS.getpixel((tx + min(15,int((x+.5)*16/n)), ty + min(15,int((y+.5)*16/n))))
                if sample[3]==0:continue
                color = tuple(int(sample[i]*rgb[i]/255*shade) for i in range(3)) + (int(face['alpha']*sample[3]),)
                d.polygon([screen(at(x/n,y/n)),screen(at((x+1)/n,y/n)),screen(at((x+1)/n,(y+1)/n)),screen(at(x/n,(y+1)/n))], fill=color)
        image = Image.alpha_composite(image, layer)
    ImageDraw.Draw(image).text((25,size[1]-50),title,font=FONT,fill='#263b3d')
    return image.convert('RGB')


titles = ('Скляна куля з видінням', 'Молот, шкала сили й дзвін', 'Три кухлі та горошина', 'Колесо з призовими секторами')
sheet = Image.new('RGB', (1700,1560))
for kind,title in enumerate(titles):
    faces = json.loads((FOLDER/f'fair_game_{kind}.json').read_text(encoding='utf-8'))
    sheet.paste(render(faces,title),((kind%2)*850,(kind//2)*780))
sheet.save(ROOT/'blockbench/fair_games_preview.png')
crystal = json.loads((FOLDER/'fair_game_0.json').read_text(encoding='utf-8'))
render([f for f in crystal if min(p[1] for p in f['vertices'])>1.07], 'Місце з пророцтва всередині кулі',(850,780)).save(ROOT/'blockbench/crystal_vision_preview.png')
actor_renderer.TEXTURES = ROOT/'src/main/resources/assets/mythology_olenchik/textures/entities'
actors = Image.new('RGB',(1800,1100),'#c6d5d5')
for role,title in enumerate(('Ворожка','Силач','Наперсточник','Колесо фортуни','Книжки й обереги','Кондитерка')):
    mesh = json.loads((FOLDER/f'fair_actor_{role}.json').read_text(encoding='utf-8'))
    actors.paste(actor_renderer.draw_mesh(mesh,size=(600,550),title=title),((role%3)*600,(role//3)*550))
actors.save(ROOT/'blockbench/fair_actors_preview.png')
print('Saved fair_games_preview.png, crystal_vision_preview.png, fair_actors_preview.png')
