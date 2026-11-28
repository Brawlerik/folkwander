"""Лісовик і всі, хто має його будову: лісовики трьох характерів, Господар усіх лісів, лісовик у подобі старого,
загублений селянин / мисливець / браконьєр (люди), моховик (маленький лісовий народ).
Модель (частини → Java), пози для плавних переходів, текстури 2× (S = 2 текселі на одиницю), шар очей, що світяться.
python lisovyk_gen.py [preview.png]
Можна перезапускати: перезаписує LisovykModel.java (лише між маркерами GEN) і текстури lisovyk_*.png.

За повір'ями: лісовик високий, кошлатий, борода й волосся — мох і лишай, шкіра — як кора; свита навиворіт
(хутром назовні), запнута лівою полою на праву, без пояса; очі світяться; тіні не має.
"""
import math
import os
import re
import sys

import mobkit as M

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
A = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mythology_olenchik')
JAVA = os.path.join(ROOT, 'src', 'main', 'java', 'net', 'mcreator', 'mythologyolenchik', 'client', 'model', 'LisovykModel.java')
TW, TH, S = 128, 128, 2
M.TW[0] = TW
P, C = M.Part, M.Cube
PI = math.pi

# ------------------------------------------------------------------ геометрія (земля — y=24, обличчя — до -z)
PARTS = [
    P('hips', None, (0, 11, 0), (0, 0, 0), [C(0, 0, -4.5, -2, -2.5, 9, 4, 5)]),
    P('body', 'hips', (0, -2, 0), (0.16, 0, 0), [C(0, 9, -4.5, -11, -2.5, 9, 11, 5)]),
    P('mantle', 'body', (0, -11, 0), (0, 0, 0), [C(32, 30, -5, -0.5, -3, 10, 3, 6)]),
    P('skirt', 'hips', (0, 0, 0), (0, 0, 0), [C(0, 25, -5, 0, -3, 10, 6, 6)]),
    P('head', 'body', (0, -11, -0.5), (-0.16, 0, 0), [C(32, 0, -4, -8, -4, 8, 8, 8)]),
    P('nose', 'head', (0, -3.5, -4), (0, 0, 0), [C(64, 0, -1, -1.5, -1.5, 2, 3, 1.5)]),
    P('brow', 'head', (0, -5.5, -4), (0, 0, 0), [C(64, 12, -3.5, -1, -1, 7, 1.5, 1)]),
    P('hair', 'head', (0, -8, 0), (0, 0, 0), [C(32, 16, -4.5, -0.5, -4.5, 9, 5, 9)]),
    P('mane', 'head', (0, -6, 4), (0.12, 0, 0), [C(72, 0, -4.5, 0, -1, 9, 10, 2)]),
    P('beard', 'head', (0, -1.5, -4), (0, 0, 0), [C(94, 0, -3.5, 0, -1.6, 7, 8, 2)]),
    P('beard_tip', 'beard', (0, 8, -0.6), (0, 0, 0), [C(112, 0, -2.5, 0, -1, 5, 6, 2)]),
    # гілочки на голові (у Господаря Java збільшує їх у корону)
    P('twig_l', 'head', (2.8, -8, -0.5), (0, 0, -0.45), [C(64, 6, -0.5, -4, -0.5, 1, 4, 1)]),
    P('twig_l2', 'twig_l', (0, -3.5, 0), (0.2, 0, 0.7), [C(68, 6, -0.5, -3, -0.5, 1, 3, 1, grow=-0.1)]),
    P('twig_r', 'head', (-2.8, -8, -0.5), (0, 0, 0.45), [C(64, 6, -0.5, -4, -0.5, 1, 4, 1, True)]),
    P('twig_r2', 'twig_r', (0, -3.5, 0), (0.2, 0, -0.7), [C(68, 6, -0.5, -3, -0.5, 1, 3, 1, True, grow=-0.1)]),
    # довгі руки — нижче колін
    P('arm_r', 'body', (-5.5, -9.5, 0), (0, 0, 0.08), [C(72, 12, -1.5, -1, -1.5, 3, 8, 3)]),
    P('forearm_r', 'arm_r', (0, 7, 0), (-0.12, 0, 0), [C(84, 12, -1.5, 0, -1.5, 3, 7, 3, grow=-0.05)]),
    P('hand_r', 'forearm_r', (0, 7, 0), (0, 0, 0), [C(96, 12, -1.5, 0, -1.5, 3, 2.5, 3), C(108, 12, -1.5, 2.5, -1.5, 3, 2, 3)]),
    P('staff', 'hand_r', (0, 1.5, 0), (0.1, 0, 0), [C(0, 40, -0.5, -12, -0.5, 1, 22, 1)]),
    P('arm_l', 'body', (5.5, -9.5, 0), (0, 0, -0.08), [C(72, 12, -1.5, -1, -1.5, 3, 8, 3, True)]),
    P('forearm_l', 'arm_l', (0, 7, 0), (-0.12, 0, 0), [C(84, 12, -1.5, 0, -1.5, 3, 7, 3, True, grow=-0.05)]),
    P('hand_l', 'forearm_l', (0, 7, 0), (0, 0, 0), [C(96, 12, -1.5, 0, -1.5, 3, 2.5, 3, True), C(108, 12, -1.5, 2.5, -1.5, 3, 2, 3, True)]),
    # ноги: стегно → гомілка → постіл
    P('leg_r', None, (-2.2, 11, 0), (0, 0, 0), [C(96, 24, -1.75, 0, -1.75, 3.5, 6, 3.5)]),
    P('shin_r', 'leg_r', (0, 6, 0), (0, 0, 0), [C(112, 24, -1.75, 0, -1.75, 3.5, 5.5, 3.5, grow=-0.05)]),
    P('foot_r', 'shin_r', (0, 5.5, 0), (0, 0, 0), [C(72, 24, -2, 0, -3, 4, 1.5, 5)]),
    P('leg_l', None, (2.2, 11, 0), (0, 0, 0), [C(96, 24, -1.75, 0, -1.75, 3.5, 6, 3.5, True)]),
    P('shin_l', 'leg_l', (0, 6, 0), (0, 0, 0), [C(112, 24, -1.75, 0, -1.75, 3.5, 5.5, 3.5, True, grow=-0.05)]),
    P('foot_l', 'shin_l', (0, 5.5, 0), (0, 0, 0), [C(72, 24, -2, 0, -3, 4, 1.5, 5, True)]),
]

# ------------------------------------------------------------------ частини окремих подоб (Java показує лише свої; текстура інших — прозора)
# щоб лісовики різнилися будовою, а не лише барвою: пустун — гострі вуха; старий — горб, хутряний комір і кошлата пола;
# охоронець — наплічники з кори й трутовиків, сучок-ріг; Господар — розлогі роги, вінок і довгий моховий плащ; моховик — шапка-гриб
EXTRA = [
    P('ear_l', 'head', (4, -4.5, 0.5), (0, -0.35, -0.35), [C(104, 90, 0, -1, -0.5, 4, 2, 1)]),
    P('ear_r', 'head', (-4, -4.5, 0.5), (0, 0.35, 0.35), [C(104, 90, -4, -1, -0.5, 4, 2, 1, True)]),
    P('hump', 'body', (0, -9, 2.2), (0.15, 0, 0), [C(40, 90, -4, -1, -1, 8, 7, 3)]),
    P('collar', 'body', (0, -11, 0), (0, 0, 0), [C(64, 90, -5.5, -1.5, -3.5, 11, 3, 7)]),
    P('fringe', 'skirt', (0, 5, 0), (0, 0, 0), [C(0, 100, -5.5, 0, -3.5, 11, 3, 7)]),
    P('pauldron_l', 'arm_l', (0.5, -1, 0), (0, 0, -0.2), [C(40, 100, -2, -2, -3, 5, 2.5, 6)]),
    P('pauldron_r', 'arm_r', (-0.5, -1, 0), (0, 0, 0.2), [C(40, 100, -3, -2, -3, 5, 2.5, 6, True)]),
    P('snag', 'head', (1.5, -7, -3.2), (-0.5, 0, 0.3), [C(116, 64, -0.75, -5, -0.75, 1.5, 5, 1.5)]),
    P('fungus', 'body', (4.4, -5, 0), (0, 0, 0), [C(64, 100, 0, -1, -1.5, 4, 1, 3)]),
    P('antler_l', 'head', (2.5, -7.5, -0.5), (-0.15, 0, 0.6), [C(88, 64, -0.75, -7, -0.75, 1.5, 7, 1.5)]),
    P('antler_l2', 'antler_l', (0, -6.5, 0), (0.1, 0, -0.45), [C(108, 64, -0.6, -6, -0.6, 1.2, 6, 1.2)]),
    P('tine_l1', 'antler_l', (0, -3, 0), (-0.9, 0, -0.35), [C(96, 64, -0.5, -4, -0.5, 1, 4, 1)]),
    P('tine_l2', 'antler_l2', (0, -2.5, 0), (-0.6, 0, -0.6), [C(102, 64, -0.5, -3, -0.5, 1, 3, 1)]),
    P('tine_l3', 'antler_l2', (0, -5.5, 0), (0.5, 0, 0.5), [C(102, 64, -0.5, -3, -0.5, 1, 3, 1)]),
    P('antler_r', 'head', (-2.5, -7.5, -0.5), (-0.15, 0, -0.6), [C(88, 64, -0.75, -7, -0.75, 1.5, 7, 1.5, True)]),
    P('antler_r2', 'antler_r', (0, -6.5, 0), (0.1, 0, 0.45), [C(108, 64, -0.6, -6, -0.6, 1.2, 6, 1.2, True)]),
    P('tine_r1', 'antler_r', (0, -3, 0), (-0.9, 0, 0.35), [C(96, 64, -0.5, -4, -0.5, 1, 4, 1, True)]),
    P('tine_r2', 'antler_r2', (0, -2.5, 0), (-0.6, 0, 0.6), [C(102, 64, -0.5, -3, -0.5, 1, 3, 1, True)]),
    P('tine_r3', 'antler_r2', (0, -5.5, 0), (0.5, 0, -0.5), [C(102, 64, -0.5, -3, -0.5, 1, 3, 1, True)]),
    P('wreath', 'head', (0, -6.5, 0), (0, 0, 0), [C(0, 84, -4.75, -1, -4.75, 9.5, 2, 9.5)]),
    P('cloak', 'body', (0, -10.5, 2.6), (0.12, 0, 0), [C(60, 64, -5.5, 0, 0, 11, 22, 1.5)]),
    P('cap', 'head', (0, -7.5, 0), (0, 0, 0), [C(0, 64, -6, -2.5, -6, 12, 2.5, 12), C(0, 110, -4, -4.5, -4, 8, 2, 8)]),
]
PARTS += EXTRA
EXTRA_FOR = {'prank': ('ear',), 'old': ('hump', 'collar', 'fringe'), 'guard': ('pauldron', 'snag', 'fungus'),
             'master': ('antler', 'tine', 'wreath', 'cloak'), 'mokhovyk': ('cap',)}
NAMES = [p.name for p in PARTS]
BASE = {p.name: p.rot for p in PARTS}

# ------------------------------------------------------------------ пози: абсолютні кути частин; 'name:pos' — зсув опорної точки
POSES = {
    # визирає з-за стовбура: тіло хилиться вбік, голова висовується, ліва рука тримається за кору
    'peek': {'body': (0.2, 0.35, -0.42), 'head': (-0.1, 0.25, 0.3), 'arm_l': (-1.75, -0.35, -0.2), 'forearm_l': (-0.5, 0, 0), 'arm_r': (0.1, 0, 0.25),
             'hips:pos': (1.2, 0.6, 0), 'leg_l': (-0.15, 0, -0.12), 'leg_r': (0.2, 0, 0.15)},
    # ховається: присів, голова в плечі
    'hide': {'hips:pos': (0, 4.0, 0.5), 'body': (0.55, 0, 0), 'head': (0.1, 0, 0), 'leg_r': (-1.05, 0.1, 0), 'leg_l': (-1.05, -0.1, 0),
             'shin_r': (1.6, 0, 0), 'shin_l': (1.6, 0, 0), 'foot_r': (-0.55, 0, 0), 'foot_l': (-0.55, 0, 0),
             'arm_r': (-0.5, 0, 0.2), 'arm_l': (-0.5, 0, -0.2), 'forearm_r': (-0.9, 0, 0), 'forearm_l': (-0.9, 0, 0)},
    # регоче: голова закинута, руки на череві
    'laugh': {'body': (-0.12, 0, 0), 'head': (-0.6, 0, 0), 'arm_r': (-0.45, 0, 0.12), 'arm_l': (-0.45, 0, -0.12), 'forearm_r': (-1.25, -0.7, 0),
              'forearm_l': (-1.25, 0.7, 0), 'beard': (-0.3, 0, 0)},
    # «повертайся!»: права рука витягнута вперед, долоня догори, погляд суворий
    'warn': {'body': (0.05, 0, 0), 'head': (0.05, 0, 0), 'brow': (0.25, 0, 0), 'arm_r': (-1.75, 0.15, 0.05), 'forearm_r': (-0.35, 0, 0), 'hand_r': (-0.6, 0, 0)},
    # показує дорогу: рука вказує вбік-уперед
    'point': {'body': (0.1, -0.25, 0), 'head': (-0.05, -0.35, 0), 'arm_r': (-1.45, 0.55, 0), 'forearm_r': (-0.1, 0, 0)},
    # нависає велетнем: руки розкинуті, подався вперед
    'loom': {'body': (0.42, 0, 0), 'head': (-0.4, 0, 0), 'brow': (0.3, 0, 0), 'arm_r': (-1.0, 0, 0.95), 'arm_l': (-1.0, 0, -0.95), 'forearm_r': (-0.6, 0, 0),
             'forearm_l': (-0.6, 0, 0), 'mane': (0.45, 0, 0), 'leg_r': (-0.25, 0, 0.1), 'leg_l': (0.3, 0, -0.1)},
    # сидить на пні: стегна вперед, руки на колінах
    'sit': {'hips:pos': (0, 5.2, 1.2), 'body': (0.3, 0, 0), 'leg_r': (-1.45, 0.12, 0), 'leg_l': (-1.45, -0.12, 0), 'shin_r': (1.45, 0, 0), 'shin_l': (1.45, 0, 0),
            'arm_r': (-0.85, 0, 0.1), 'arm_l': (-0.85, 0, -0.1), 'forearm_r': (-0.35, 0, 0), 'forearm_l': (-0.35, 0, 0), 'head': (-0.1, 0, 0)},
    # мовчки дивиться: голова схилена, руки нерухомо звисають
    'stare': {'body': (0.24, 0, 0), 'head': (0.05, 0, 0.22), 'arm_r': (0.05, 0, 0.02), 'arm_l': (0.05, 0, -0.02)},
    # замах ціпком
    'swing': {'body': (0.0, 0.45, 0), 'head': (-0.1, -0.35, 0), 'arm_r': (-2.75, 0.2, 0.2), 'forearm_r': (-0.4, 0, 0), 'arm_l': (-0.4, 0, -0.3),
              'leg_r': (0.3, 0, 0), 'leg_l': (-0.35, 0, 0)},
    # простягає дар обома руками
    'offer': {'body': (0.2, 0, 0), 'head': (0.15, 0, 0), 'arm_r': (-1.05, -0.25, 0), 'arm_l': (-1.05, 0.25, 0), 'forearm_r': (-0.45, 0, 0),
              'forearm_l': (-0.45, 0, 0), 'hand_r': (-0.4, 0, 0), 'hand_l': (-0.4, 0, 0)},
    # дивний звір: на чотирьох, голова вперед
    'beast': {'hips:pos': (0, 5.5, 2.5), 'hips': (0.25, 0, 0), 'body': (1.3, 0, 0), 'head': (-1.25, 0, 0), 'mane': (-0.6, 0, 0), 'beard': (-0.4, 0, 0),
              'arm_r': (-1.3, 0, 0.12), 'arm_l': (-1.3, 0, -0.12), 'forearm_r': (-0.25, 0, 0), 'forearm_l': (-0.25, 0, 0), 'hand_r': (-0.2, 0, 0), 'hand_l': (-0.2, 0, 0),
              'leg_r': (-0.75, 0, 0), 'leg_l': (-0.75, 0, 0), 'shin_r': (1.1, 0, 0), 'shin_l': (1.1, 0, 0), 'foot_r': (-0.2, 0, 0), 'foot_l': (-0.2, 0, 0)},
    # біжить пригнувшись між деревами
    'run': {'body': (0.6, 0, 0), 'head': (-0.5, 0, 0), 'mane': (0.3, 0, 0), 'arm_r': (0.2, 0, 0.25), 'arm_l': (0.2, 0, -0.25)},
    # кланяється (зібрання, вітання Господаря)
    'bow': {'body': (0.85, 0, 0), 'head': (0.35, 0, 0), 'arm_r': (-0.35, 0, 0.05), 'arm_l': (-0.35, 0, -0.05), 'forearm_r': (-0.2, 0, 0), 'forearm_l': (-0.2, 0, 0)},
    # заблукалий: обхопив себе руками, роззирається
    'lost': {'body': (0.12, 0, 0), 'head': (-0.15, 0, 0), 'arm_r': (-0.8, -0.3, 0.05), 'arm_l': (-0.8, 0.3, -0.05), 'forearm_r': (-1.3, -0.9, 0),
             'forearm_l': (-1.3, 0.9, 0)},
    # рубає (дроворуб) / замах сокирою — обидві руки вгорі
    'chop': {'body': (0.15, 0.3, 0), 'arm_r': (-2.6, 0.3, 0.2), 'arm_l': (-2.5, -0.1, -0.15), 'forearm_r': (-0.3, 0, 0), 'forearm_l': (-0.5, 0, 0)},
}
POSE_KEYS = list(POSES)

# ------------------------------------------------------------------ подоби (текстури)
LOOKS = {
    # сердитий старий: кора сіро-бура, борода — сивий лишай, кожух навиворіт
    'old': dict(spirit=True, skin=(112, 94, 76), skin_d=(78, 64, 52), hair=(150, 156, 132), hair_d=(104, 112, 92), beard=(164, 168, 144), beard_len=2,
                coat=(170, 158, 132), coat_d=(132, 120, 98), fur=True, shirt=None, pants=(84, 78, 64), shoe=(168, 138, 88), moss=(96, 116, 64), eyes='green'),
    # пустун: молодший, мох зелений, борода коротка руда
    'prank': dict(spirit=True, skin=(130, 108, 70), skin_d=(96, 78, 50), hair=(92, 124, 56), hair_d=(64, 92, 40), beard=(150, 96, 52), beard_len=1,
                  coat=(104, 98, 62), coat_d=(78, 74, 46), fur=False, shirt=None, pants=(92, 80, 56), shoe=(172, 142, 92), moss=(110, 140, 60), eyes='amber'),
    # мовчазний охоронець: темна кора, довга темна борода
    'guard': dict(spirit=True, skin=(76, 64, 54), skin_d=(52, 44, 38), hair=(60, 84, 50), hair_d=(40, 58, 34), beard=(92, 100, 82), beard_len=2,
                  coat=(66, 60, 48), coat_d=(46, 42, 34), fur=True, shirt=None, pants=(58, 52, 42), shoe=(126, 104, 70), moss=(70, 98, 52), eyes='pale'),
    # Господар усіх лісів: дубова кора, срібна борода до пояса, мохова мантія з папороттю, гілляста корона
    'master': dict(spirit=True, skin=(106, 86, 64), skin_d=(70, 56, 42), hair=(206, 212, 192), hair_d=(160, 168, 148), beard=(222, 226, 210), beard_len=3,
                   coat=(66, 100, 50), coat_d=(44, 72, 36), fur=False, shirt=None, pants=(70, 60, 46), shoe=(96, 78, 56), moss=(84, 124, 58), eyes='gold', cloak=True),
    # лісовик у подобі старого: людське обличчя, біла борода, сіра свита — запнута лівою полою, без пояса
    'oldman': dict(spirit=False, disguise=True, skin=(206, 164, 136), skin_d=(170, 128, 104), hair=(222, 220, 210), hair_d=(184, 182, 172), beard=(232, 230, 222),
                   beard_len=2, coat=(128, 120, 106), coat_d=(98, 92, 80), fur=False, shirt=(222, 216, 200), pants=(92, 86, 74), shoe=(176, 146, 96),
                   moss=None, eyes='dim'),
    # загублений селянин (і дроворуб): вишита сорочка, червоний пояс, вуса
    'peasant': dict(spirit=False, skin=(212, 162, 128), skin_d=(176, 128, 98), hair=(92, 64, 40), hair_d=(66, 44, 28), beard=None, moustache=(92, 64, 40), beard_len=0,
                    coat=(140, 104, 68), coat_d=(108, 78, 50), fur=False, shirt=(232, 226, 210), pants=(56, 64, 96), shoe=(176, 146, 96), belt=(176, 40, 36),
                    moss=None, eyes=None),
    # мисливець: зелено-бура свита, коротка борода
    'hunter': dict(spirit=False, skin=(200, 152, 118), skin_d=(164, 120, 92), hair=(70, 52, 36), hair_d=(50, 36, 24), beard=(78, 58, 40), beard_len=0,
                   coat=(86, 96, 58), coat_d=(64, 72, 42), fur=False, shirt=(214, 206, 186), pants=(78, 66, 50), shoe=(92, 66, 44), belt=(90, 60, 36),
                   moss=None, eyes=None),
    # браконьєр: темна свита, чорна борода
    'poacher': dict(spirit=False, skin=(190, 142, 110), skin_d=(152, 110, 84), hair=(36, 30, 26), hair_d=(24, 20, 18), beard=(40, 34, 30), beard_len=1,
                    coat=(60, 56, 54), coat_d=(42, 40, 38), fur=False, shirt=(176, 168, 150), pants=(50, 46, 42), shoe=(70, 52, 38), belt=(70, 50, 34),
                    moss=None, eyes=None),
    # моховик: мох, шапка-гриб, жовті очі
    'mokhovyk': dict(spirit=True, skin=(96, 122, 62), skin_d=(68, 90, 44), hair=(154, 86, 52), hair_d=(118, 62, 38), beard=(110, 138, 70), beard_len=1,
                     coat=(104, 82, 58), coat_d=(78, 60, 42), fur=False, shirt=None, pants=(84, 70, 50), shoe=(112, 90, 60), moss=(120, 150, 70), eyes='yellow', cap=True),
}
EYES = {'green': (196, 240, 120), 'amber': (250, 196, 86), 'pale': (186, 232, 222), 'gold': (255, 222, 130), 'dim': (150, 200, 120), 'yellow': (240, 232, 90)}


def paint(name, eyes_only=False):
    L = LOOKS[name]
    pt = M.Painter(TW, TH, S, seed=sum(ord(ch) * (i + 1) for i, ch in enumerate(name)))
    mix, mul = pt.mix, pt.mul
    rnd = pt.rnd
    noise = {}
    spirit = L['spirit']

    def n(key, a=0.08):
        if key not in noise:
            noise[key] = 1 + rnd.uniform(-a, a)
        return noise[key]

    def strands(c, key, x, y, a=0.1, step=3):
        # пасма волосся / хутра: вертикальні смужки по 1 текселю, кожна своєї довжини
        return mul(c, n((key, x, (y + (x * 7) % step) // step), a))

    def bark(c, cd, key, x, y):
        # кора: поздовжні тріщини, що зміщуються
        crack = (x * 5 + (y // 4) * 3) % 7 == 0
        if crack:
            return mul(cd, n((key, 'c', x, y), 0.05))
        return mul(c, n((key, x, y // 2), 0.07))

    eye = EYES.get(L.get('eyes'))

    if eyes_only:
        pt.img.paste((0, 0, 0, 0), (0, 0, pt.img.width, pt.img.height))

        def eyefn(f, x, y, fw, fh):
            if f != 'front' or not eye:
                return None
            if y in (10, 11) and x in (4, 5, 10, 11):
                k = 1.0 if y == 10 else 0.75
                if L.get('eyes') == 'dim':
                    k *= 0.55
                return mul(eye, k)
            return None
        pt.box(32, 0, 8, 8, 8, eyefn, 'eyes', 0.0, lit=False)
        return pt

    skin, skin_d = L['skin'], L['skin_d']

    # ---------------- голова
    def head(f, x, y, fw, fh):
        c = bark(skin, skin_d, 'hd' + f, x, y) if spirit else mul(skin, n(('hd', f, x, y), 0.03))
        if f == 'front':
            # очі (рядки 10–11), над ними тінь
            if y in (10, 11) and x in (3, 4, 5, 6, 9, 10, 11, 12):
                inner = x in (4, 5, 10, 11)
                if spirit:
                    return (eye if inner and y == 10 else mul(eye, 0.7)) if inner else mul(skin_d, 0.6)
                if inner:
                    if L.get('disguise'):
                        return (210, 230, 190) if y == 10 else (70, 90, 60)
                    return (240, 238, 230) if (x in (4, 11)) else (52, 40, 30)
                return mix(skin, skin_d, 0.4)
            if y == 9 and 3 <= x <= 12 and x not in (7, 8):
                return mul(skin_d, 0.85)
            # щоки й рот
            if not spirit and y in (13, 14) and 5 <= x <= 10:
                return mix(skin, (200, 110, 100), 0.25)
            if spirit and y >= 12:
                return mul(skin_d, 0.9)
        if f in ('left', 'right') and y in (9, 10, 11) and x in (7, 8):
            return mul(skin_d, 0.9)  # вухо
        return c

    pt.box(32, 0, 8, 8, 8, head, 'head', 0.02)

    def nose(f, x, y, fw, fh):
        c = bark(skin, skin_d, 'ns', x, y) if spirit else mul(skin, n(('ns', f, x, y), 0.03))
        if f == 'front' and y == fh - 1:
            return mul(c, 0.82)
        if f == 'bottom':
            return mul(skin_d, 0.7)
        return mix(c, (190, 110, 90), 0.12) if not spirit else c

    pt.box(64, 0, 2, 3, 1.5, nose, 'nose', 0.02)

    hair, hair_d = L['hair'], L['hair_d']

    def brow(f, x, y, fw, fh):
        if f == 'bottom':
            return mul(hair_d, 0.8)
        if f == 'front' and y == fh - 1 and x % 3 == 1 and spirit:
            return None  # кошлаті брови звисають
        if not spirit and f == 'front' and (x in (6, 7)):
            return None  # над переніссям
        return strands(hair if f == 'top' else mix(hair, hair_d, 0.3), 'br', x, y, 0.12, 2)

    pt.box(64, 12, 7, 1.5, 1, brow, 'brow', 0.02)

    def hairfn(f, x, y, fw, fh):
        c = strands(mix(hair, hair_d, 0.25 if f != 'top' else 0), 'hr' + f, x, y, 0.12)
        if L.get('cap'):  # шапка-гриб моховика
            cap = (L['hair'][0], L['hair'][1], L['hair'][2])
            if f == 'top':
                spot = ((x * 3 + y * 5) % 11 == 0)
                return (236, 222, 196) if spot else mul(cap, n(('cap', x, y), 0.05))
            if y < 3:
                return mul(cap, 0.85 if y == 2 else 1)
            return None
        if f == 'top':
            return c
        if f == 'front':
            # чубчик: рвана лінія, нижче — прозоро (видно лоб і очі)
            edge = 3 + (1 if (x * 7) % 5 < 2 else 0) + (1 if spirit and x % 4 == 0 else 0)
            return c if y < edge else None
        if f in ('left', 'right'):
            # бічні пасма: спереду коротше, ззаду до низу
            fx = x / fw if f == 'left' else 1 - x / fw  # 0 — біля обличчя
            lim = 3 + fx * 8
            return c if y < lim else None
        if f == 'back':
            return c
        return None

    pt.box(32, 16, 9, 5, 9, hairfn, 'hair', 0.02)

    def mane(f, x, y, fw, fh):
        if L.get('cap') or f == 'bottom':
            return None
        long = L['beard_len'] >= 2 or spirit
        lim = fh - (0 if long else 8) - ((x * 5) % 3)
        if y >= lim:
            return None
        c = strands(mix(hair, hair_d, 0.2 + 0.4 * y / fh), 'mn' + f, x, y, 0.13)
        if spirit and L.get('moss') and (x * 3 + y) % 9 == 0:
            c = mix(c, L['moss'], 0.6)
        return c

    pt.box(72, 0, 9, 10, 2, mane, 'mane', 0.02)

    beard = L.get('beard')
    bl = L['beard_len']

    def beardfn(f, x, y, fw, fh):
        if f == 'top' or (f == 'bottom' and bl < 2):
            return None
        if not beard:
            # вуса селянина: два пасма під носом
            if L.get('moustache') and f == 'front' and y in (0, 1) and x not in (6, 7):
                if y == 1 and (x < 2 or x > 11):
                    return None
                return strands(L['moustache'], 'mu', x, y, 0.1, 2)
            return None
        lim = {0: 5, 1: 10, 2: 16, 3: 16}[bl] - ((x * 7) % 3)
        if y >= lim:
            return None
        if f == 'front' and y < 2 and 5 <= x <= 8 and not spirit:
            return mix(skin, (180, 90, 80), 0.3)  # губи
        c = strands(mix(beard, mul(beard, 0.75), y / 16), 'bd' + f, x, y, 0.12)
        if spirit and L.get('moss') and (x + y * 3) % 7 == 0:
            c = mix(c, L['moss'], 0.5)
        return c

    pt.box(94, 0, 7, 8, 2, beardfn, 'beard', 0.02)

    def beardtip(f, x, y, fw, fh):
        if bl < 2 or not beard or f == 'top' or (f == 'bottom' and bl < 3):
            return None
        lim = (fh if bl >= 3 else 6) - ((x * 5) % 3)
        if y >= lim:
            return None
        c = strands(mul(beard, 0.82 - 0.1 * y / fh), 'bt' + f, x, y, 0.12)
        if spirit and L.get('moss') and (x * 2 + y) % 6 == 0:
            c = mix(c, L['moss'], 0.55)
        return c

    pt.box(112, 0, 5, 6, 2, beardtip, 'btip', 0.02)

    def twig(f, x, y, fw, fh):
        if not spirit:
            return None
        c = bark((96, 76, 56), (60, 46, 34), 'tw', x, y)
        if name == 'master' and y < 2:
            return mix(c, (110, 150, 70), 0.6)  # бруньки й листя на кінцях корони
        return c

    pt.box(64, 6, 1, 4, 1, twig, 'twig', 0.02)
    pt.box(68, 6, 1, 3, 1, twig, 'twig2', 0.02)

    coat, coat_d = L['coat'], L['coat_d']
    shirt, belt = L.get('shirt'), L.get('belt')

    def coatcol(key, x, y):
        if L['fur']:
            # кожух навиворіт: хутро назовні, кошлаті пасма
            return strands(coat, key, x, y, 0.13)
        return mul(coat, n((key, x // 2, y // 3), 0.05))

    # ---------------- тулуб і таз
    def torso(f, x, y, fw, fh):
        c = coatcol('t' + f, x, y)
        if f == 'front':
            # поли: ліва зверху на праву (лісовик і його подоби), у людей — права на ліву, видно сорочку
            if shirt and not L.get('disguise'):
                if 7 <= x <= 10 and y < 12:
                    c = mul(shirt, n(('sh', x, y), 0.03))
                    if x in (8, 9) and y % 3 == 1:
                        c = (176, 40, 40)  # вишивка
                if x == 11:
                    c = mul(coat_d, 0.9)
            else:
                # ліва пола (праворуч на зображенні) лягає зверху; шов іде з лівого плеча вниз-праворуч
                seam = 11 - y // 5
                if x == seam:
                    c = mul(coat_d, 0.85)
                elif x > seam:
                    c = mul(c, 1.05)
            if L['fur'] and spirit:
                # шви навиворіт — грубі смужки шкіри
                if y in (0, 1) and x % 4 == 2:
                    c = mul(coat_d, 0.9)
        if f in ('left', 'right') and L['fur'] and (y + x) % 9 == 0:
            c = mul(c, 0.9)
        if L.get('cloak') and f in ('back', 'left', 'right'):
            c = mix(c, L['moss'], 0.35 if (x + y) % 5 else 0.6)
        return c

    pt.box(0, 9, 9, 11, 5, torso, 'torso', 0.02)

    def pelvis(f, x, y, fw, fh):
        if belt and y in (0, 1, 2) and f != 'bottom':
            return mul(belt, n(('bl', x), 0.06))  # пояс — є лише в людей
        if f == 'bottom':
            return L['pants']
        return coatcol('p' + f, x, y)

    pt.box(0, 0, 9, 4, 5, pelvis, 'pelvis', 0.02)

    def skirt(f, x, y, fw, fh):
        if f in ('top', 'bottom'):
            return None
        rag = fh - 1 - ((x * 5) % 3 if (L['fur'] or spirit) else 0)
        if y > rag:
            return None
        c = coatcol('s' + f, x, y)
        if f == 'front' and not (shirt and not L.get('disguise')):
            if x == 11 - (y // 5) % 2:
                c = mul(coat_d, 0.85)
        if f == 'front' and shirt and not L.get('disguise') and x == 11:
            c = mul(coat_d, 0.9)
        if L.get('cloak'):
            # мантія з папороттю внизу
            if y > fh - 5 and (x + y) % 3 == 0:
                c = mix((70, 120, 50), c, 0.3)
            else:
                c = mix(c, L['moss'], 0.35)
        return c

    pt.box(0, 25, 10, 6, 6, skirt, 'skirt', 0.02)

    def mantle(f, x, y, fw, fh):
        moss = L.get('moss')
        if not moss:
            if f == 'top':
                return coatcol('mt', x, y)
            return None if y > 1 else coatcol('mt' + f, x, y)
        # мох на плечах — рваний край, звисає нерівно
        if f == 'bottom':
            return None
        if f != 'top' and y > 2 + (x * 7) % 4:
            return None
        c = mul(mix(moss, (60, 80, 40), ((x * 3 + y) % 5) / 10), n(('mo', f, x, y), 0.1))
        if (x * 5 + y * 3) % 13 == 0:
            c = (150, 70, 50) if name != 'master' else (200, 196, 160)  # ягідка / квітка лишаю
        return c

    pt.box(32, 30, 10, 3, 6, mantle, 'mantle', 0.02)

    # ---------------- руки
    def arm(f, x, y, fw, fh):
        if f == 'top':
            return coatcol('at', x, y)
        c = coatcol('a' + f, x, y)
        if L.get('cloak'):
            c = mix(c, L['moss'], 0.25)
        return c

    pt.box(72, 12, 3, 8, 3, arm, 'arm', 0.02)

    def forearm(f, x, y, fw, fh):
        if y >= fh - 2:
            # закачаний рукав (у людей — сорочка) або кора зап'ястя
            if shirt and not spirit:
                return mul(shirt, 0.95)
            return bark(skin, skin_d, 'wr', x, y)
        c = coatcol('fa' + f, x, y)
        if L['fur'] and y == fh - 3:
            c = mul(c, 0.85)
        return c

    pt.box(84, 12, 3, 7, 3, forearm, 'forearm', 0.02)

    def hand(f, x, y, fw, fh):
        if spirit:
            return bark(skin, skin_d, 'hn', x, y)
        return mul(skin, n(('hn', f, x, y), 0.03))

    pt.box(96, 12, 3, 2.5, 3, hand, 'hand', 0.02)

    def fingers(f, x, y, fw, fh):
        if f == 'top':
            return None
        if spirit:
            # пальці-сучки: смужки з прогалинами
            if f in ('front', 'back') and x % 2 == 1:
                return None
            if f in ('left', 'right') and x % 3 == 1:
                return None
            c = bark(skin, skin_d, 'fg', x, y)
            return mul(c, 0.8) if y == fh - 1 else c
        if f in ('front', 'back') and x % 2 == 1 and y == fh - 1:
            return None
        return mul(skin, 0.95 if y < fh - 1 else 0.85)

    pt.box(108, 12, 3, 2, 3, fingers, 'fingers', 0.02)

    def staff(f, x, y, fw, fh):
        c = bark((104, 82, 58), (66, 50, 36), 'st', x, y)
        if y < 3:
            return mix(c, (80, 110, 56), 0.5)  # мох на верхівці
        if y % 9 == 4:
            return mul(c, 0.8)  # сучок
        return c

    pt.box(0, 40, 1, 22, 1, staff, 'staff', 0.02)

    # ---------------- ноги
    pants = L['pants']

    def thigh(f, x, y, fw, fh):
        if L['fur'] and y < 4:
            return coatcol('th' + f, x, y)  # поли кожуха
        return mul(pants, n(('pn', f, x, y // 2), 0.05))

    pt.box(96, 24, 3.5, 6, 3.5, thigh, 'thigh', 0.02)

    def shin(f, x, y, fw, fh):
        # онучі, обмотані волоками постолів
        c = mul(mix(pants, (190, 180, 160), 0.45), n(('on', x, y), 0.04))
        if (y + x // 2) % 4 == 0:
            c = mul(L['shoe'], 0.8)
        if spirit and y > fh - 3:
            c = bark(skin, skin_d, 'ft', x, y)  # корені замість п'ят
        return c

    pt.box(112, 24, 3.5, 5.5, 3.5, shin, 'shin', 0.02)

    def foot(f, x, y, fw, fh):
        shoe = L['shoe']
        # постоли / личаки: плетення в клітинку
        if f == 'top':
            return mul(shoe, 0.88 if (x + y) % 2 else 1.04)
        if f == 'bottom':
            return mul(shoe, 0.7)
        return mul(shoe, 0.9 if (x // 1 + y) % 2 else 1.0)

    pt.box(72, 24, 4, 1.5, 5, foot, 'foot', 0.02)

    # ---------------- частини окремих подоб
    show = EXTRA_FOR.get(name, ())

    def only(kind, fn):
        return lambda f, x, y, fw, fh: fn(f, x, y, fw, fh) if kind in show else None

    def ear(f, x, y, fw, fh):
        c = bark(skin, skin_d, 'ear' + f, x, y)
        if f in ('front', 'back') and x >= fw - 2:
            return mix(c, hair, 0.6)  # кошлатий кінчик
        if f == 'bottom':
            return mul(skin_d, 0.8)
        return c

    pt.box(104, 90, 4, 2, 1, only('ear', ear), 'ear', 0.02)

    def fur(f, x, y, fw, fh, key, ragged=False):
        if f == 'top':
            return strands(coat, key + 't', x, y, 0.12)
        if f == 'bottom':
            return mul(coat_d, 0.8)
        if ragged and y >= fh - 2 and (x * 5 + 1) % 3 != 0:
            return None
        c = strands(mix(coat, coat_d, 0.15 + 0.5 * y / max(1, fh)), key + f, x, y, 0.15, 2)
        if L.get('moss') and (x * 7 + y * 3) % 13 == 0:
            c = mix(c, L['moss'], 0.5)
        return c

    pt.box(40, 90, 8, 7, 3, only('hump', lambda f, x, y, fw, fh: fur(f, x, y, fw, fh, 'hm')), 'hump', 0.02)
    pt.box(64, 90, 11, 3, 7, only('collar', lambda f, x, y, fw, fh: None if f == 'bottom' else fur(f, x, y, fw, fh, 'cl', True)), 'collar', 0.02)
    pt.box(0, 100, 11, 3, 7, only('fringe', lambda f, x, y, fw, fh: None if f in ('top', 'bottom') else fur(f, x, y, fw, fh, 'fr', True)), 'fringe', 0.02)

    shelf, shelf_l = (172, 136, 92), (226, 212, 184)

    def pauldron(f, x, y, fw, fh):
        c = bark(skin, skin_d, 'pd' + f, x, y)
        if f == 'top':
            if L.get('moss') and (x * 3 + y * 5) % 4 == 0:
                return mix(c, L['moss'], 0.7)
            return c
        if f == 'bottom':
            return mul(skin_d, 0.7)
        if y == fh - 1:
            return mix(shelf, shelf_l, 0.5) if x % 3 else shelf  # край трутовика
        return c

    pt.box(40, 100, 5, 2.5, 6, only('pauldron', pauldron), 'pauldron', 0.02)
    pt.box(116, 64, 1.5, 5, 1.5, only('snag', lambda f, x, y, fw, fh: mix(bark((96, 76, 56), (60, 46, 34), 'sn', x, y), (60, 46, 34), 0.3 if y < 2 else 0)), 'snag', 0.02)

    def fungus(f, x, y, fw, fh):
        if f == 'bottom':
            return mul(shelf_l, n(('fg', x, y), 0.04))
        if f == 'top':
            ring = (min(y, fh - 1 - y) + x // 3) % 2
            return mul(shelf, 0.9 if ring else 1.05)
        return mix(shelf, shelf_l, 0.4)

    pt.box(64, 100, 4, 1, 3, only('fungus', fungus), 'fungus', 0.02)

    bone, bone_d = (222, 208, 178), (150, 128, 96)

    def antler(f, x, y, fw, fh, base):
        t = y / max(1, fh - 1)  # 0 — кінчик (верх), 1 — основа
        c = mix(bone, bone_d, (t * 0.8 if base else t * 0.4))
        c = mul(c, n(('an', f, x, y // 2), 0.05))
        if base and y >= fh - 2 and L.get('moss'):
            return mix(c, L['moss'], 0.65)  # мох біля основи
        if f == 'top':
            return mul(bone, 1.05)
        return c

    pt.box(88, 64, 1.5, 7, 1.5, only('antler', lambda f, x, y, fw, fh: antler(f, x, y, fw, fh, True)), 'antler', 0.02)
    pt.box(108, 64, 1.2, 6, 1.2, only('antler', lambda f, x, y, fw, fh: antler(f, x, y, fw, fh, False)), 'antler2', 0.02)
    pt.box(96, 64, 1, 4, 1, only('tine', lambda f, x, y, fw, fh: antler(f, x, y, fw, fh, False)), 'tine', 0.02)
    pt.box(102, 64, 1, 3, 1, only('tine', lambda f, x, y, fw, fh: antler(f, x, y, fw, fh, False)), 'tine2', 0.02)

    leaf, leaf_d, leaf_l = (70, 112, 44), (44, 78, 30), (112, 152, 64)

    def wreath(f, x, y, fw, fh):
        if f == 'bottom':
            return None
        if f == 'top':
            # вінок — кільце, середина порожня (видно волосся)
            if 3 <= x < fw - 3 and 3 <= y < fh - 3:
                return None
            if (x * 7 + y * 3) % 17 == 0:
                return (176, 46, 40)  # ягоди калини
            return mix(leaf, leaf_l if (x + y) % 3 == 0 else leaf_d, 0.5)
        if (x * 5 + y) % 11 == 0:
            return (176, 46, 40)
        if y == fh - 1 and x % 2:
            return None
        return mix(leaf, leaf_l if (x * 3 + y) % 4 == 0 else leaf_d, 0.45)

    pt.box(0, 84, 9.5, 2, 9.5, only('wreath', wreath), 'wreath', 0.02)

    def cloak(f, x, y, fw, fh):
        if f == 'top':
            return mul(coat_d, 0.9)
        if y >= fh - 3 and (x * 7 + 3) % 4 < (y - (fh - 4)):
            return None  # рваний поділ
        c = mix(coat, coat_d, 0.2 + 0.45 * y / fh)
        c = mul(c, n(('ck', f, x // 2, y // 3), 0.07))
        if f == 'back':
            # листя папороті: перисті «ялинки» від центральних жилок
            for cx in (5, 11, 17):
                dx = abs(x - cx)
                if dx == 0 and 6 < y < fh - 6:
                    return mix(c, leaf_l, 0.55)
                if 0 < dx <= 3 and 6 < y < fh - 6 and (y + dx) % 3 == 0:
                    return mix(c, leaf_l, 0.4)
            if (x * 11 + y * 7) % 23 == 0:
                return mix(c, (196, 200, 170), 0.5)  # лишай
        return c

    pt.box(60, 64, 11, 22, 1.5, only('cloak', cloak), 'cloak', 0.02)

    def cap(f, x, y, fw, fh):
        capc = L['hair']
        if f == 'top':
            cx, cy = x - fw / 2 + 0.5, y - fh / 2 + 0.5
            if (x * 3 + y * 5) % 11 == 0 and cx * cx + cy * cy < 120:
                return (236, 222, 196)  # білі цятки
            return mul(capc, n(('cp', x // 2, y // 2), 0.05) * (1.08 - (cx * cx + cy * cy) / 400))
        if f == 'bottom':
            # пластинки під шапкою: промені від ніжки
            cx, cy = x - fw / 2 + 0.5, y - fh / 2 + 0.5
            if cx * cx + cy * cy < 10:
                return None
            ang = math.atan2(cy, cx)
            return mul((214, 192, 158), 0.85 if int(ang * 7) % 2 else 1)
        return mul(capc, 0.82 if y == fh - 1 else 0.95)

    pt.box(0, 64, 12, 2.5, 12, only('cap', cap), 'cap', 0.02)
    pt.box(0, 110, 8, 2, 8, only('cap', lambda f, x, y, fw, fh: None if f == 'bottom' else cap('top' if f == 'top' else f, x, y, fw, fh)), 'capdome', 0.02)
    return pt


# ------------------------------------------------------------------ Java

def java_poses():
    rows, pos_rows = [], []
    for k in POSE_KEYS:
        rot, pos = [], []
        for p in PARTS:
            r = POSES[k].get(p.name)
            b = BASE[p.name]
            rot += [r[i] - b[i] if r else 0.0 for i in range(3)]
            d = POSES[k].get(p.name + ':pos')
            pos += list(d) if d else [0.0, 0.0, 0.0]
        rows.append('\t\t\t{' + ', '.join(M.fmt(round(v, 4)) if v else '0' for v in rot) + '}')
        pos_rows.append('\t\t\t{' + ', '.join(M.fmt(round(v, 4)) if v else '0' for v in pos) + '}')
    keys = '\n'.join('\tpublic static final int %s = %d;' % (k.upper(), i) for i, k in enumerate(POSE_KEYS))
    names = ', '.join('"%s"' % n for n in NAMES)
    consts = '\n'.join('\tstatic final int %s = %d;' % ('P_' + n.upper(), i) for i, n in enumerate(NAMES))
    looks = '\n'.join('\tpublic static final int LOOK_%s = %d;' % (k.upper(), i) for i, k in enumerate(LOOKS))
    lnames = ', '.join('"%s"' % k for k in LOOKS)
    return ('%s\n\tpublic static final int POSES = %d;\n%s\n%s\n\tpublic static final String[] LOOK_NAMES = {%s};\n\tstatic final String[] PART_NAMES = {%s};\n'
            '\t/** Різниця кожної пози від спокою: [поза][частина*3 + вісь]. */\n\tstatic final float[][] POSE_ROT = {\n%s};\n'
            '\tstatic final float[][] POSE_POS = {\n%s};\n') % (keys, len(POSE_KEYS), consts, looks, lnames, names, ',\n'.join(rows), ',\n'.join(pos_rows))


def write_java():
    s = open(JAVA, encoding='utf-8').read()
    gen = '\t// GEN-BEGIN (lisovyk_gen.py)\n' + java_poses() + '\n' + M.java_lookup(PARTS) + '\n\tpublic static LayerDefinition createBodyLayer() {\n' + M.java_layer(PARTS, TW, TH) + '\n\t}\n\t// GEN-END\n'
    s2 = re.sub(r'\t// GEN-BEGIN.*?// GEN-END\n', lambda m: gen, s, flags=re.S)
    open(JAVA, 'w', encoding='utf-8').write(s2)


def pose_dict(k, w=1.0, extra=None):
    out = {}
    if k:
        for name, v in POSES[k].items():
            if name.endswith(':pos'):
                out[name] = tuple(x * w for x in v)
            else:
                b = BASE[name]
                out[name] = tuple(b[i] + (v[i] - b[i]) * w for i in range(3))
    if extra:
        out.update(extra)
    return out


if __name__ == '__main__':
    T = os.path.join(A, 'textures', 'entities')
    os.makedirs(T, exist_ok=True)
    imgs = {}
    for k in LOOKS:
        pt = paint(k)
        pt.save(os.path.join(T, 'lisovyk_%s.png' % k))
        imgs[k] = pt.img
        if LOOKS[k].get('eyes'):
            paint(k, eyes_only=True).save(os.path.join(T, 'lisovyk_%s_eyes.png' % k))
    if os.path.exists(JAVA):
        write_java()
    if len(sys.argv) > 1:
        hide_sp = ('staff', 'twig_l', 'twig_r')
        cells, labels = [], []
        for k in LOOKS:
            hid = ('staff',) + (() if LOOKS[k]['spirit'] and k not in ('mokhovyk', 'master') else ('twig_l', 'twig_r'))
            cells.append(M.render(PARTS, imgs[k], {}, yaw=25, pitch=10, scale=8, size=(300, 380), origin=(0.5, 0.9), hidden=hid))
            labels.append(k)
        M.sheet(cells, 5, sys.argv[1], labels)
        cells, labels = [], []
        for pk in POSE_KEYS:
            hid = () if pk == 'swing' else ('staff',)
            cells.append(M.render(PARTS, imgs['old'], pose_dict(pk), yaw=-35, pitch=10, scale=8, size=(300, 380), origin=(0.5, 0.9), hidden=hid))
            labels.append(pk)
        M.sheet(cells, 5, sys.argv[1].replace('.png', '_poses.png'), labels)
        cells = [M.render(PARTS, imgs['master'], {}, yaw=y, pitch=8, scale=8, size=(300, 380), origin=(0.5, 0.9), hidden=('staff', 'twig_l', 'twig_r')) for y in (0, 60, 150)]
        cells.append(M.render(PARTS, imgs['oldman'], {}, yaw=0, pitch=5, scale=8, size=(300, 380), origin=(0.5, 0.9), hidden=('staff', 'twig_l', 'twig_r')))
        M.sheet(cells, 4, sys.argv[1].replace('.png', '_master.png'), ['master', 'master', 'master back', 'oldman front'])
    print('lisovyk ok')
