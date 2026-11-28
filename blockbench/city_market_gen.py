# Міський ринок і храм: ящик для харчів (FoodCrateBlock), храмова ікона на 16 сюжетів (HolyIconBlock), позолочена
# статуя архангела на фонтан (FOUNTAIN_STATUE). Моделі, стани, луту, переклади, теги й текстури 16x16.
# Запуск: python blockbench/city_market_gen.py (з кореня робочого простору). Перезапуск безпечний.
import json, os, random, sys
from PIL import Image

W = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
A = os.path.join(W, 'src/main/resources/assets/mythology_olenchik')
D = os.path.join(W, 'src/main/resources/data')
NS = 'mythology_olenchik'
DEC = NS + ':block/decor/'
TEX = os.path.join(A, 'textures/block/decor')


def write(p, d):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(d, f, ensure_ascii=False, indent=2)
        f.write('\n')


def faces(box, tex, skip=()):
    x0, y0, z0, x1, y1, z1 = box
    uv = {
        'north': [16 - x1, 16 - y1, 16 - x0, 16 - y0], 'south': [x0, 16 - y1, x1, 16 - y0],
        'east': [16 - z1, 16 - y1, 16 - z0, 16 - y0], 'west': [z0, 16 - y1, z1, 16 - y0],
        'up': [x0, z0, x1, z1], 'down': [x0, 16 - z1, x1, 16 - z0],
    }
    out = {}
    for k, v in uv.items():
        if k in skip:
            continue
        v = [max(0, min(16, c)) for c in v]
        t = tex[k] if isinstance(tex, dict) and k in tex else tex if isinstance(tex, str) else tex['all']
        out[k] = {'uv': v, 'texture': '#' + t}
    return out


def el(box, tex, skip=(), rot=None):
    e = {'from': box[:3], 'to': box[3:], 'faces': faces(box, tex, skip)}
    if rot:
        e['rotation'] = rot
    return e


R = random.Random(20261122)


def j(c, a=6):
    if len(c) == 4:
        return tuple(max(0, min(255, int(v + R.randint(-a, a)))) for v in c[:3]) + (c[3],)
    return tuple(max(0, min(255, int(v + R.randint(-a, a)))) for v in c) + (255,)


def save(name, px):
    im = Image.new('RGBA', (16, 16))
    for (x, y), c in px.items():
        im.putpixel((x, y), c if len(c) == 4 else c + (255,))
    os.makedirs(TEX, exist_ok=True)
    im.save(os.path.join(TEX, name + '.png'))
    return im


# ================================================================== ікони
P = {
    '.': (204, 160, 64), ':': (176, 132, 48), 'o': (242, 208, 106), 'O': (146, 98, 34),
    's': (212, 160, 112), 'S': (162, 108, 72), 'e': (40, 26, 20), 'h': (94, 58, 30), 'd': (60, 36, 20),
    'w': (226, 222, 210), 'W': (238, 234, 220), 'g': (156, 152, 142), 'r': (170, 46, 34), 'R': (106, 26, 22),
    'b': (42, 66, 132), 'B': (24, 34, 78), 'c': (114, 152, 198), 'G': (58, 112, 66), 'q': (30, 66, 42),
    'y': (252, 216, 92), 'n': (122, 78, 40), 'k': (24, 20, 20), 'f': (228, 118, 32), 'F': (252, 208, 84),
    'v': (188, 194, 206), 'm': (108, 44, 80), 'p': (216, 142, 124), 'x': (140, 86, 44), 'l': (192, 142, 62),
    'z': (82, 62, 42), 't': (58, 140, 138), 'u': (124, 94, 58),
}

# Кожна ікона — 14×14 (поле всередині рамки). Символи — з палітри P; ' ' не трапляється.
ICONS = {
    # 0 Христос Вседержитель: хрещатий німб, червоний хітон, синій гіматій, благословляє правицею, Євангеліє в лівиці
    'pantocrator': [
        '....OOOOOO....',
        '...OoorrooO...',
        '..OorhhhhroO..',
        '..OohsssshoO..',
        '..OohessehoO..',
        '..OohsSSshoO..',
        '...OhddddhO...',
        '..rrrRddRbbb..',
        '.rssrrRRbbbbb.',
        '.rssrrRbyyyyb.',
        '.rrrrRRbyryyb.',
        'rrrrrRRbyyyybb',
        'rrrrRRbbbyybbB',
        'rrrRRbbbbbbbbB',
    ],
    # 1 Одигітрія: Богородиця в багряному мафорії з зірками, Дитя на лівій руці, золотий хітон Дитяти
    'hodegetria': [
        '.OOOOOO.......',
        'OoRRRRoO......',
        'ORRssssRO.OOO.',
        'ORyessesRO.oO.',
        'ORRsSSsRRoossO',
        'OORRsssRRosesO',
        '.RRRRRRRRolslO',
        'RRRRRRRRlllllO',
        'RRyRRRRllyllRR',
        'RRRRRRssllllRR',
        'RRRRRRRsllRRRR',
        'RRRRbbbRRRRRRR',
        'RRRbbbbbRRRRRR',
        'RRbbbbbbbRRRRR',
    ],
    # 2 Святий Миколай: сива борода, лиса голова, білий омофор із чорними хрестами, Євангеліє
    'nicholas': [
        '....OOOOOO....',
        '...OooooooO...',
        '..OoossssooO..',
        '..OowssssooO..',
        '..OowessewoO..',
        '..OowsSSswoO..',
        '...OwwwwwwO...',
        '..rrrwwwwrrr..',
        '.rrWWWwwWWWrr.',
        '.rrWkWWWWkWrr.',
        'rrrWWkWWkWWrrr',
        'rrrrWWkkWWyyrr',
        'rrrrrWkkWyryrr',
        'rrrrrWWWWyyyrr',
    ],
    # 3 Святий Юрій на білому коні списом б'є змія (червоне тло, як у волинських ікон)
    'george': [
        'rrrrrrrrrrrrrr',
        'rrrrOOOrrrrrrr',
        'rrrOosOrrrrrrv',
        'rrrrbsbrrrrrvr',
        'rrrrbbbrrrrvrr',
        'rWWrrbbrrrvrrr',
        'WWWWWrbbbvrrrr',
        'rWWWWWWWvWrrrr',
        'rrWWWWWvWWWrrr',
        'rrWrrWvrWrWrrr',
        'rrWrrvWrrrWrrr',
        'rrGvGGrrrrrGGr',
        'rqGGqGGGGGqGGr',
        'zzzzzzzzzzzzzz',
    ],
    # 4 Архангел Михаїл: крила, обладунок, меч угору, червоний плащ
    'michael': [
        'v...OOOOOO....',
        'v..OoohhooO...',
        'vc.OohsshoO.cc',
        'vcc.OessO..ccc',
        'vcc.OsSSO.cccc',
        'vccc.ssss.ccc.',
        'yccrrvvvvrrcc.',
        'srcrvvyyvvrc..',
        'srrvvvyyvvvr..',
        '.rrvvvvvvvvrr.',
        '..rrvbbbbvrr..',
        '..rrbbbbbbrr..',
        '..rrbbbbbbrr..',
        '..rrnn..nnrr..',
    ],
    # 5 Трійця: три ангели за столом, на столі — чаша, за ними — дерево, дім і гора
    'trinity': [
        '..G....:::....',
        '.GGG.OOO..:...',
        '.OOOOosOOOOO..',
        'OosOOOsOOOOsO.',
        'OssOcbbbOOssO.',
        'cbbcbbbbbcGGc.',
        'cbbbbbbbbbGGG.',
        'cbbBbbybbbGGGG',
        'WWWWWWyWWWWWWW',
        'WWWWWyyyWWWWWW',
        'nnnnnnnnnnnnnn',
        'nl.nnnnnnnn.ln',
        'nl.nl....ln.ln',
        'zzzzzzzzzzzzzz',
    ],
    # 6 Розп'яття: хрест із підніжком, тіло Христа, Богородиця й Іван обабіч, Голгофа з черепом
    'crucifixion': [
        '......nn......',
        '.....nnnn.....',
        '..nnnnnnnnnn..',
        '..nsssOssssn..',
        '.....sSs......',
        '.....sss......',
        'OO...sWs...OO.',
        'Os...nsn...sO.',
        'RR...nsn...GG.',
        'RRR..nsn..GGG.',
        'RRR.nnnnn.GGG.',
        'RRR..nnn..GGG.',
        'RRzzzzzzzzzGG.',
        'zzzzzwzzzzzzzz',
    ],
    # 7 Різдво: темна печера, ясла з Дитям, віл, Богородиця на червоному ложі, зірка з променем
    'nativity': [
        '.....y........',
        '......y.......',
        'zzzzzzyzzz.zzz',
        'zzzzkkykkzzzzz',
        'zzzkkkykkkzzzz',
        'zzkkOOkkkkkzzz',
        'zzkOoWWkgkkkzz',
        'zzknnnnkggkkzz',
        'zzkkkkkkkkkzzz',
        'zRRRRRRRRRRRzz',
        'zROoRRRRRRRRRz',
        'zRosRRbbbbbRRz',
        'zzRRRRRRRRRRzz',
        'zzzzzzzzzzzzzz',
    ],
    # 8 Воскресіння (Зішестя в ад): Христос у білому з сяйвом, ногами на розбитих брамах, підводить Адама
    'resurrection': [
        '.....cccc.....',
        '...cccOOccc...',
        '..ccOossOcc...',
        '..ccOesSOcc...',
        '..cccWWWWccc..',
        '.ccWWWWWWWccc.',
        'sccWWWWWWWWcc.',
        'sWWccWWWWWccs.',
        'rr.ccWWWWWcrr.',
        'rrr.ccWWWccrrr',
        'Rrr..cWWWc.rrR',
        'RRkkkkWkWkkkkR',
        'kknkkkkkkknkkk',
        'kkkkkvkkvkkkkk',
    ],
    # 9 Покрова: Богородиця з розпростертими руками тримає над людьми білий омофор
    'pokrova': [
        '......OO......',
        'WWWWWOooOWWWWW',
        'WgWWWRssRWWWgW',
        '..WWRsesRWW...',
        '...RRRRRRRR...',
        '..sRRRRRRRRs..',
        '....RRbbRR....',
        '....RRbbRR....',
        '....RbbbbR....',
        '.OO.RbbbbR.OO.',
        'OsoORbbbbROosO',
        'rrrrRRbbRRbbbb',
        'rrGrrRRRRbbcbb',
        'rrrrrrbbbbbbbb',
    ],
    # 10 Іван Хреститель: скуйовджене волосся, верблюжа шкура, зелений гіматій, сувій
    'baptist': [
        '...OOOOOOO....',
        '..OohhhhhoO...',
        '.OohhsssshhO..',
        '.OohhessehhO..',
        '.Oohhsssshho..',
        '..OhhhddhhhO..',
        '...hhdddhhh...',
        '..xxxxddxGGG..',
        '.xsxxxxxxGGGG.',
        '.xsWWWWWWGGGq.',
        'xxxWkWkWkGGGqq',
        'xxxWWWWWWGGGqq',
        'xxxxxxxxxGGqqq',
        'xxxxxxxxGGGqqq',
    ],
    # 11 Апостол Петро: сиві кучері й коротка борода, золоті ключі, жовтий гіматій поверх синього хітона
    'peter': [
        '....OOOOOO....',
        '...OowwwwoO...',
        '..OowsssswoO..',
        '..OowessewoO..',
        '..OowsSSswoO..',
        '...OwwwwwwO...',
        '..bbbbwwlll...',
        '.bbbbbblllll..',
        '.bsbbbllllll..',
        'bbsyybblllllll',
        'bbbyyybllllll.',
        'bbbbyybbllllll',
        'bbbbybbbllllll',
        'bbbbyybblllll.',
    ],
    # 12 Свята Варвара: корона, червоний мафорій, хрест мучениці в руці, вежа з трьома вікнами
    'barbara': [
        '....OyOyO.....',
        '...OyyyyyO....',
        '..OorrrrroO...',
        '..OrssssroO.gg',
        '..OressesrOggg',
        '..OrsSSsrOgkgg',
        '...rrssrr.gggg',
        '..rrrrrrrr.gkg',
        '.rrrrrrrrrgggg',
        '.rrsyrrrrrgkgg',
        'rrryyyrrrrgggg',
        'rrrrysrrrrgggg',
        'rrrrrrrrrrgggg',
        'rrrrrrrrrrgggg',
    ],
    # 13 Благовіщення: ліворуч архангел Гавриїл з крилом і жезлом, праворуч Богородиця, згори — промінь
    'annunciation': [
        'c...........yy',
        'cc........yy..',
        'ccOOO...yy....',
        'ccOsO..y..OOO.',
        'cc.s..y...OsO.',
        'cWWWs.....RRR.',
        'cWWWW....RsRR.',
        '.WWWWy...RRRRR',
        '.WWWWy..RRRbRR',
        '.WWWW.y.RRbbRR',
        '.WWWW.y.RRbbRR',
        '.WWWWW..RRbbbR',
        '.ss.ss..RRbbbR',
        'zzzzzzzzzzzzzz',
    ],
    # 14 Пророк Ілля: вогненна колісниця й коні на небі, Ілля в колісниці, внизу Єлисей ловить плащ
    'elijah': [
        'cccccccccccccc',
        'ccfFffcccOOccc',
        'cfFFFffccOsOcc',
        'fFrrFFffcxxxcc',
        'ffrrrFFffxxxfc',
        'cfrFrrFfnnnnnf',
        'ccffrrffnFnFnf',
        'cccfffccfnfnfc',
        'ccccccccccxccc',
        'cccccccccxxccc',
        'GGGGGGGGGxGGGG',
        'GqGGGGOOGGGGqG',
        'qqqGGOsOGGGqqq',
        'qqqqGbbbbGqqqq',
    ],
    # 15 Спас Нерукотворний: лик Христа на білому рушнику з червоною вишивкою
    'mandylion': [
        '..............',
        'WWWWWWWWWWWWWW',
        'WrWrWWWWWWrWrW',
        'WWWWOOOOOOWWWW',
        'WWWOohhhhoOWWW',
        'WWOohsssshoOWW',
        'WWOohessehoOWW',
        'WWOohsSSshoOWW',
        'WWWOhddddhOWWW',
        'WWWWOhddhOWWWW',
        'WWWWWWWWWWWWWW',
        'WrWrWWWWWWrWrW',
        'rWrWrWrWrWrWrW',
        'W.W.W.W.W.W.W.',
    ],
}
ORDER = ['pantocrator', 'hodegetria', 'nicholas', 'george', 'michael', 'trinity', 'crucifixion', 'nativity', 'resurrection', 'pokrova',
         'baptist', 'peter', 'barbara', 'annunciation', 'elijah', 'mandylion']


def icon_tex(name):
    # 32x32: лики, складки, асист і написи малює holy_icons32.py
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import holy_icons32
    im = holy_icons32.paint(name)
    os.makedirs(TEX, exist_ok=True)
    im.save(os.path.join(TEX, 'holy_icon_' + name + '.png'))
    return im


def icon_models():
    base = {'parent': 'block/block', 'render_type': 'cutout', 'textures': {'particle': '#i'},
            'elements': [
                # дошка ікони на весь блок: лице (з різьбленою рамкою в текстурі) — на північ, тил — до стіни
                {'from': [0, 0, 14.5], 'to': [16, 16, 16], 'faces': {
                    'north': {'uv': [0, 0, 16, 16], 'texture': '#i'}, 'south': {'uv': [0, 0, 16, 16], 'texture': '#k'},
                    'east': {'uv': [0, 0, 1.5, 16], 'texture': '#i'}, 'west': {'uv': [0, 0, 1.5, 16], 'texture': '#i'},
                    'up': {'uv': [0, 0, 16, 1.5], 'texture': '#i'}, 'down': {'uv': [0, 14.5, 16, 16], 'texture': '#i'}}},
            ]}
    base['textures']['k'] = 'minecraft:block/dark_oak_planks'
    write(os.path.join(A, 'models/block/holy_icon_base.json'), base)
    variants = {}
    for i, name in enumerate(ORDER):
        m = NS + ':block/holy_icon_' + name
        write(os.path.join(A, 'models/block', 'holy_icon_' + name + '.json'),
              {'parent': NS + ':block/holy_icon_base', 'textures': {'i': DEC + 'holy_icon_' + name, 'particle': DEC + 'holy_icon_' + name}})
        for f, yr in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
            v = {'model': m}
            if yr:
                v['y'] = yr
            variants['facing=%s,variant=%d' % (f, i)] = v
    write(os.path.join(A, 'blockstates/holy_icon.json'), {'variants': variants})
    write(os.path.join(A, 'models/item/holy_icon.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': DEC + 'holy_icon_pantocrator'}})


# ================================================================== ящик для харчів
def crate_tex():
    px = {}
    for y in range(16):
        for x in range(16):
            seam = y in (0, 5, 10, 15)
            px[(x, y)] = j((72, 50, 30), 4) if seam or x in (0, 15) else j((164, 120, 74), 9) if (x * 3 + y) % 11 else j((132, 94, 56), 5)
    save('food_crate_side', px)
    px = {}
    for y in range(16):
        for x in range(16):
            # дно з соломи під крамом
            px[(x, y)] = j((206, 176, 92), 12) if (x + y * 3) % 4 else j((160, 128, 60), 8)
    save('food_crate_straw', px)


def crate_model():
    t = {'c': DEC + 'food_crate_side', 's': DEC + 'food_crate_straw', 'w': 'minecraft:block/spruce_planks', 'd': 'minecraft:block/stripped_spruce_log'}
    els = [
        el([1, 0, 1, 15, 6, 15], {'all': 'c', 'up': 's', 'down': 'w'}),           # дно з фальшивим дном на 6 px
        el([1, 6, 1, 15, 9, 2], {'all': 'c', 'up': 'w'}),                          # борти
        el([1, 6, 14, 15, 9, 15], {'all': 'c', 'up': 'w'}),
        el([1, 6, 2, 2, 9, 14], {'all': 'c', 'up': 'w'}),
        el([14, 6, 2, 15, 9, 14], {'all': 'c', 'up': 'w'}),
        el([0.5, 0, 0.5, 2.5, 9.5, 2.5], 'd'), el([13.5, 0, 0.5, 15.5, 9.5, 2.5], 'd'),  # кутові стійки
        el([0.5, 0, 13.5, 2.5, 9.5, 15.5], 'd'), el([13.5, 0, 13.5, 15.5, 9.5, 15.5], 'd'),
        el([5, 6.5, 0.5, 11, 7.5, 1], 'd'), el([5, 6.5, 15, 11, 7.5, 15.5], 'd'),          # ручки-прорізи
    ]
    write(os.path.join(A, 'models/block/food_crate.json'), {'parent': 'block/block', 'render_type': 'cutout', 'textures': dict(t, particle=t['c']), 'elements': els,
                                                         'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, 1.5, 0], 'scale': [0.7, 0.7, 0.7]}}})
    write(os.path.join(A, 'models/item/food_crate.json'), {'parent': NS + ':block/food_crate'})
    # стан goods (що наповнить місто) на вигляд не впливає: multipart лише за facing
    write(os.path.join(A, 'blockstates/food_crate.json'), {'multipart': [
        {'when': {'facing': d}, 'apply': {'model': NS + ':block/food_crate', **({'y': r} if r else {})}}
        for d, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270))]})


# ================================================================== статуя архангела на фонтан
def statue_tex():
    px = {}
    for y in range(16):
        for x in range(16):
            # позолочена бронза: золото з патиною в заглибинах
            v = (x * 7 + y * 13) % 17
            px[(x, y)] = j((70, 120, 96), 8) if v == 0 else j((150, 108, 40), 6) if v < 4 else j((214, 170, 70), 10)
    save('statue_gilt', px)


def statue_model():
    g = 'g'
    wing = DEC + 'statue_gilt'
    els = [
        el([4, 0, 4, 12, 1.5, 12], 'p'), el([4.5, 1.5, 4.5, 11.5, 2.5, 11.5], 'p'),         # плінт
        el([5.5, 2.5, 6, 10.5, 11, 10], g),                                                    # хітон до колін
        el([5, 2.5, 5.5, 7.5, 5, 10.5], g), el([8.5, 2.5, 5.5, 11, 5, 10.5], g),             # ноги в поножах
        el([5.5, 11, 6, 10.5, 18, 10], g),                                                     # торс у лорічці
        el([5, 10.5, 5.5, 11, 11.5, 10.5], g),                                                 # пояс
        el([4, 16, 6, 5.5, 18.5, 10], g), el([10.5, 16, 6, 12, 18.5, 10], g),               # наплічники
        el([3.5, 10, 6.5, 5, 16.5, 9.5], g),                                                   # ліва рука вниз
        el([1.5, 7, 3.5, 6, 14, 5], g),                                                        # щит
        el([11, 16.5, 7, 12.5, 23, 8.5], g),                                                   # права рука вгору
        el([10, 22.5, 6.75, 13.5, 23.25, 8.75], g),                                            # хрестовина меча
        el([11.25, 23.25, 7.25, 12.25, 31.5, 8.25], 'v'),                                      # клинок
        el([7, 18, 7, 9, 19, 9], g), el([6.25, 19, 6.25, 9.75, 23, 9.75], g),                 # шия й голова
        el([6, 22.5, 6, 10, 23.5, 10], g),                                                     # кучері
        el([5, 18, 9.75, 11, 24, 10.25], g),                                                   # німб за головою
        el([5, 3, 10, 11, 18, 11], g),                                                         # плащ
        el([0, 9, 10.5, 6, 26, 11.5], g, rot={'origin': [6, 17, 11], 'axis': 'y', 'angle': -22.5}),   # крила
        el([10, 9, 10.5, 16, 26, 11.5], g, rot={'origin': [10, 17, 11], 'axis': 'y', 'angle': 22.5}),
    ]
    t = {'g': wing, 'p': 'minecraft:block/polished_andesite', 'v': 'minecraft:block/iron_block'}
    write(os.path.join(A, 'models/block/fountain_statue.json'), {'parent': 'block/block', 'textures': dict(t, particle=wing), 'elements': els,
                                                              'display': {'gui': {'rotation': [30, 200, 0], 'translation': [0, -3, 0], 'scale': [0.45, 0.45, 0.45]}}})
    write(os.path.join(A, 'models/item/fountain_statue.json'), {'parent': NS + ':block/fountain_statue'})
    write(os.path.join(A, 'blockstates/fountain_statue.json'), {'variants': {
        'facing=north': {'model': NS + ':block/fountain_statue'}, 'facing=east': {'model': NS + ':block/fountain_statue', 'y': 90},
        'facing=south': {'model': NS + ':block/fountain_statue', 'y': 180}, 'facing=west': {'model': NS + ':block/fountain_statue', 'y': 270}}})


NAMES = {'food_crate': ('Food crate', 'Ящик для харчів'), 'holy_icon': ('Church icon', 'Храмова ікона'),
         'fountain_statue': ('Gilded archangel statue', 'Позолочена статуя архангела')}


def common():
    for name in NAMES:
        write(os.path.join(D, NS, 'loot_tables/blocks', name + '.json'), {'type': 'minecraft:block', 'pools': [
            {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': NS + ':' + name}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    for lang, i in (('en_us', 0), ('uk_ua', 1)):
        p = os.path.join(A, 'lang', lang + '.json')
        d = json.load(open(p, encoding='utf-8'))
        for name, n in NAMES.items():
            d.setdefault('block.%s.%s' % (NS, name), n[i])
        write(p, d)
    for tool, names in (('pickaxe', ['fountain_statue']), ('axe', ['food_crate', 'holy_icon'])):
        p = os.path.join(D, 'minecraft/tags/blocks/mineable/%s.json' % tool)
        d = json.load(open(p, encoding='utf-8'))
        for name in names:
            if NS + ':' + name not in d['values']:
                d['values'].append(NS + ':' + name)
        write(p, d)


def preview(path):
    ims = [Image.open(os.path.join(TEX, 'holy_icon_' + n + '.png')) for n in ORDER]
    sheet = Image.new('RGBA', (4 * 16 * 8 + 5 * 8, 4 * 16 * 8 + 5 * 8), (60, 56, 52, 255))
    for k, im in enumerate(ims):
        big = im.resize((128, 128), Image.NEAREST)
        sheet.paste(big, (8 + (k % 4) * 136, 8 + (k // 4) * 136))
    sheet.save(path)


def main():
    for n in ORDER:
        icon_tex(n)
    icon_models()
    crate_tex()
    crate_model()
    statue_tex()
    statue_model()
    common()
    if len(sys.argv) > 1:
        preview(sys.argv[1])
    print('ok')


main()
