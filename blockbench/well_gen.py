"""Журавель над криницею: з моделі zhuravel_rotor.json (її пише decor_gen) робить три окремі частини, які рендерер
складає сам — жердина з противагою гойдається, а мотузка з відром висить прямо донизу від кінця жердини (не
повертається разом із нею) і опускається в криницю, коли хтось набирає воду.

  zhuravel_pole.json   — жердина, противага, гачок (усе, крім мотузки й відра), у тих самих координатах;
  zhuravel_rope.json   — мотузка: стовпчик 2×16×2 пікселі по центру блока (рендерер розтягує по висоті);
  zhuravel_bucket.json — відро вдвічі більше (як усе на журавлі), верх по центру на висоті 16 пікселів.

Перезапускати можна скільки завгодно (після decor_gen теж). Запуск: python blockbench/well_gen.py
"""
import copy
import json
import os

HERE = os.path.dirname(os.path.abspath(__file__))
MODELS = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'mythology_olenchik', 'models', 'block')


def main():
    with open(os.path.join(MODELS, 'zhuravel_rotor.json'), encoding='utf-8') as f:
        src = json.load(f)
    els = src['elements']
    rope_src = bucket_src = None
    pole = []
    for e in els:
        fr, to = e['from'], e['to']
        tall = to[1] - fr[1]
        if tall > 20 and to[0] - fr[0] <= 1.01:
            rope_src = e
        elif fr[1] < -9:
            bucket_src = e
        else:
            pole.append(e)
    assert rope_src and bucket_src, 'не знайшов мотузку чи відро в zhuravel_rotor.json'

    def model(elements):
        m = {k: copy.deepcopy(v) for k, v in src.items() if k != 'elements'}
        m['elements'] = elements
        return m

    rope = copy.deepcopy(rope_src)
    rope['from'] = [7, 0, 7]
    rope['to'] = [9, 16, 9]
    bucket = copy.deepcopy(bucket_src)
    w = (bucket_src['to'][0] - bucket_src['from'][0]) * 2
    h = (bucket_src['to'][1] - bucket_src['from'][1]) * 2
    d = (bucket_src['to'][2] - bucket_src['from'][2]) * 2
    bucket['from'] = [8 - w / 2, 16 - h, 8 - d / 2]
    bucket['to'] = [8 + w / 2, 16, 8 + d / 2]
    # дужка відра — тонка планка над ним
    handle = copy.deepcopy(rope_src)
    handle['from'] = [8 - w / 2 + 1, 16, 7.5]
    handle['to'] = [8 + w / 2 - 1, 17, 8.5]
    out = {'zhuravel_pole.json': model(pole), 'zhuravel_rope.json': model([rope]), 'zhuravel_bucket.json': model([bucket, handle])}
    for name, m in out.items():
        with open(os.path.join(MODELS, name), 'w', encoding='utf-8') as f:
            json.dump(m, f, indent=2, ensure_ascii=False)
        print('written', name, len(m['elements']), 'elements')


if __name__ == '__main__':
    main()
