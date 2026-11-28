# Звуки упиря й Вія: власний формантний синтез (як голос Господаря лісу), без чужих записів.
#   python grave_sounds_gen.py
# Вій мовить «під-ні-міть ме-ні по-ві-ки», упир шепоче «від-чи-ні», стукає в шибку, стогне.
import json
import os

import numpy as np

import forest_sounds_gen as F
from forest_sounds_gen import SR, adsr, bp, hp, lp, noise, norm, fade, reverb, formants, glottal, VOW, t_

ROOT = F.ROOT
rng = np.random.default_rng(4242)

# голосні + приголосні: (фонема, тривалість)
VOWELS = set('aoueiy')
BURST = {'p': (350, 1600), 't': (2600, 6500), 'k': (1400, 3200), 'd': (2200, 5200), 'ch': (1800, 5500)}


def speak(phones, f0_pts, scale=0.72, breath=0.06, whisper=False, oq=0.68, jitter=0.012):
    """phones: [(фонема, с)]; '-' — пауза. Повертає сигнал із плавними формантами й вибухами приголосних."""
    total = sum(d for _, d in phones)
    n = int(total * SR)
    f1, f2, f3 = np.zeros(n), np.zeros(n), np.zeros(n)
    amp = np.zeros(n)
    bursts = []
    fric = np.zeros(n)
    i = 0
    last = 'y'
    for ph, d in phones:
        k = int(d * SR)
        seg = slice(i, min(n, i + k))
        if ph in VOWELS:
            target, a = ph, 1.0
            last = ph
        elif ph in ('m', 'n'):
            target, a = 'm', 0.32
        elif ph == 'v':
            target, a = 'u', 0.45
            fric[seg] = 0.12
        elif ph == 'sh':
            target, a = last, 0.0
            fric[seg] = 0.5
        elif ph in BURST:
            target, a = last, 0.06 if ph in ('d',) else 0.0
            bursts.append((i + k - int(0.012 * SR), ph))
        else:
            target, a = last, 0.0
        fs = VOW[target]
        f1[seg], f2[seg], f3[seg] = fs[0] * scale, fs[1] * scale, fs[2] * scale
        amp[seg] = a
        i += k
    # згладити переходи (~35 мс)
    w = np.hanning(int(0.035 * SR))
    w /= w.sum()
    sm = lambda x: np.convolve(x, w, mode='same')
    f1, f2, f3, amp = sm(f1), sm(f2), sm(f3), sm(amp)
    f0 = np.interp(np.linspace(0, 1, n), [p[0] for p in f0_pts], [p[1] for p in f0_pts])
    src = noise(total)[:n] * 0.5 if whisper else glottal(f0, jitter=jitter, breath=breath, oq=oq)
    tracks = [(f1, 90 if not whisper else 160, 1.0), (f2, 120 if not whisper else 200, 0.6), (f3, 180, 0.3)]
    v = formants(src * amp, tracks)
    v += formants(noise(total)[:n] * fric, [(f2, 900, 0.5), (f3, 1200, 0.4)]) * (2.5 if whisper else 1)
    for at, ph in bursts:
        lo, hi = BURST[ph]
        b = bp(noise(0.03), lo, hi) * np.exp(-t_(0.03) / 0.008)
        v[at:at + len(b)] += b[:max(0, min(len(b), n - at))] * (0.5 if whisper else 0.35)
    return v


VIY = [('p', .07), ('i', .15), ('d', .05), ('n', .07), ('i', .15), ('m', .08), ('i', .3), ('t', .1), ('-', .32),
       ('m', .08), ('e', .22), ('n', .08), ('i', .22), ('-', .2),
       ('p', .07), ('o', .17), ('v', .08), ('i', .34), ('k', .09), ('y', .6)]


def viy_voice(kind):
    """«Підніміть мені повіки!» — дуже низько, з підземним гулом і храмовою луною."""
    stretch = [1.25, 1.45][kind]
    ph = [(p, d * stretch) for p, d in VIY]
    f0 = [(0, 56), (0.18, 64), (0.3, 50), (0.45, 54), (0.6, 47), (0.75, 60), (1, 40)] if kind == 0 else \
        [(0, 50), (0.2, 58), (0.35, 46), (0.55, 50), (0.72, 56), (1, 36)]
    out = speak(ph, f0, scale=0.68, breath=0.09, oq=0.75, jitter=0.02)
    out += speak(ph, [(p, f * 0.5) for p, f in f0], scale=0.66, breath=0.02, oq=0.85) * 0.45
    out += speak(ph, [(p, f * 1.012) for p, f in f0], scale=0.7, breath=0.05) * 0.4
    n = len(out)
    rough = 1 + 0.35 * np.sin(2 * np.pi * 31 * np.arange(n) / SR)
    rumble = lp(noise(n / SR)[:n], 90) * 0.6 * adsr(n, 0.4, n / SR, 0.8, 0.8)
    x = lp(out * rough, 2600) + rumble
    return norm(fade(reverb(x, 0.55, 3.8, 2200, 0.03), 0.02, 0.6))


def viy_step(kind):
    t = t_(1.4)
    f = 48 * np.exp(-t * 2.5) + 26
    body = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / 0.3)
    stone = bp(noise(1.4), 180, 1400) * np.exp(-t / 0.09) * 0.5
    dust = bp(noise(1.4), 2500, 7000) * np.exp(-t / 0.4) * 0.05 * (kind + 1)
    return norm(fade(reverb(body + stone + dust, 0.45, 2.8, 1800)))


def viy_lids():
    """Важкі повіки: скрегіт, наче залізо по каменю, повільний."""
    d = 3.2
    n = int(d * SR)
    grind = bp(noise(d), 120, 900) * (0.6 + 0.4 * np.sin(2 * np.pi * 7 * np.arange(n) / SR) ** 2)
    creak_f = 70 + 25 * np.sin(np.linspace(0, 3, n))
    creak = np.sign(np.sin(2 * np.pi * np.cumsum(creak_f) / SR)) * 0.15
    x = lp(grind + creak, 1800) * adsr(n, 0.5, d, 0.85, 0.6)
    return norm(fade(reverb(x, 0.5, 3.0, 1600)))


def viy_rumble():
    d = 5.0
    n = int(d * SR)
    x = lp(noise(d), 70) * 3 + lp(noise(d), 200) * 0.4
    x *= adsr(n, 1.2, d, 0.9, 1.6)
    return norm(fade(x, 0.3, 0.6))


def viy_call(kind):
    """Голос із темряви: «Хо-мо... хо-ди...» — тонко, наче дівоча, з луною."""
    ph = [('sh', .12), ('o', .32), ('m', .1), ('o', .55), ('-', .35), ('sh', .1), ('o', .25), ('d', .06), ('y', .5)]
    if kind == 1:
        ph = [('sh', .1), ('o', .3), ('m', .1), ('o', .7)]
    f0 = [(0, 230), (0.3, 260), (0.6, 210), (1, 180)]
    x = speak(ph, f0, scale=1.18, breath=0.2, oq=0.55)
    return norm(fade(reverb(hp(x, 140), 0.6, 3.2, 3000, 0.05), 0.02, 0.5))


def upyr_knock(kind):
    t = t_(0.35)
    glass = sum(np.sin(2 * np.pi * f * t) * np.exp(-t / dd) for f, dd in ((1240 + kind * 40, 0.05), (2710, 0.03), (3900, 0.02)))
    wood = bp(noise(0.35), 180, 900) * np.exp(-t / 0.025)
    return norm(fade(reverb(glass * 0.4 + wood, 0.2, 0.6, 4000)), 0.7)


def upyr_groan(kind):
    d = [1.6, 2.1][kind]
    n = int(d * SR)
    f0 = [(0, 92), (0.4, 84), (1, 70)] if kind == 0 else [(0, 80), (0.5, 96), (1, 66)]
    ph = [('m', .2 * d), ('o', .5 * d), ('u', .3 * d)] if kind == 0 else [('h', .1 * d), ('a', .4 * d), ('y', .5 * d)]
    ph = [(p if p != 'h' else 'sh', dd) for p, dd in ph]
    x = speak(ph, f0, scale=0.8, breath=0.25, oq=0.7, jitter=0.03)
    return norm(fade(lp(x, 2400) * adsr(len(x), 0.2, d, 0.8, 0.5), 0.02, 0.2))


def upyr_whisper(kind):
    ph = [('v', .1), ('i', .2), ('d', .06), ('ch', .1), ('y', .18), ('n', .08), ('i', .45)] if kind == 0 else \
        [('sh', .1), ('e', .2), ('-', .1), ('ch', .08), ('e', .5)]
    x = speak(ph, [(0, 100), (1, 90)], scale=0.92, whisper=True)
    return norm(fade(reverb(hp(x, 300), 0.25, 1.0, 5000), 0.01, 0.2), 0.8)


def main():
    sets = {
        'viy': {'voice': [viy_voice(k) for k in range(2)], 'step': [viy_step(k) for k in range(2)], 'lids': [viy_lids()],
                'rumble': [viy_rumble()], 'call': [viy_call(k) for k in range(2)]},
        'upyr': {'knock': [upyr_knock(k) for k in range(3)], 'groan': [upyr_groan(k) for k in range(2)], 'whisper': [upyr_whisper(k) for k in range(2)]},
    }
    path = ROOT + '/sounds.json'
    js = json.load(open(path, encoding='utf-8'))
    for folder, groups in sets.items():
        F.OUT = ROOT + '/sounds/' + folder
        for name, clips in groups.items():
            entries = []
            for i, x in enumerate(clips):
                F.save('%s%d' % (name, i + 1), x)
                e = {'name': 'mythology_olenchik:%s/%s%d' % (folder, name, i + 1)}
                if folder == 'viy':
                    e['attenuation_distance'] = 64
                entries.append(e)
            js['%s.%s' % (folder, name)] = {'sounds': entries, 'subtitle': 'subtitles.mythology_olenchik.%s.%s' % (folder, name)}
    json.dump(js, open(path, 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
    print('ok')


if __name__ == '__main__':
    main()
