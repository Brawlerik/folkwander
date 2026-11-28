# Синтезує власні звуки прихованих лісів (без чужих записів) і кодує їх у OGG Vorbis.
# Можна перезапускати: python forest_sounds_gen.py
import json, os, subprocess, tempfile
import numpy as np
from scipy import signal
from scipy.io import wavfile

SR = 44100
ROOT = 'E:/MCreatorWorkspaces/mythology_olenchik/src/main/resources/assets/mythology_olenchik'
OUT = ROOT + '/sounds/forest'
FFMPEG = 'D:/Projects/stickers-master/node_modules/ffmpeg-static/ffmpeg.exe'
rng = np.random.default_rng(1919)

# ---------------------------------------------------------------- основи

def t_(dur):
    return np.arange(int(dur * SR)) / SR

def noise(dur):
    return rng.standard_normal(int(dur * SR))

def pink(n):
    w = rng.standard_normal(n)
    b, a = [0.049922035, -0.095993537, 0.050612699, -0.004408786], [1, -2.494956002, 2.017265875, -0.522189400]
    return signal.lfilter(b, a, w) * 6

def bp(x, lo, hi, order=2):
    return signal.sosfilt(signal.butter(order, [lo, hi], 'bandpass', fs=SR, output='sos'), x)

def lp(x, f, order=2):
    return signal.sosfilt(signal.butter(order, f, 'lowpass', fs=SR, output='sos'), x)

def hp(x, f, order=2):
    return signal.sosfilt(signal.butter(order, f, 'highpass', fs=SR, output='sos'), x)

def pad(x, dur):
    n = int(dur * SR)
    return np.concatenate([x, np.zeros(max(0, n - len(x)))])[:max(n, len(x))]

def place(buf, x, at):
    i = int(at * SR)
    if i + len(x) > len(buf):
        buf = np.concatenate([buf, np.zeros(i + len(x) - len(buf))])
    buf[i:i + len(x)] += x
    return buf

def adsr(n, a, d, s=0.0, r=0.0, curve=2.0):
    """Обвідна: атака a с, спад d с до рівня s, далі s, наприкінці згасання r с."""
    e = np.full(n, s, dtype=float)
    na, nd, nr = int(a * SR), int(d * SR), int(r * SR)
    na = max(1, min(na, n))
    e[:na] = (np.arange(na) / na) ** 0.7
    nd = min(nd, n - na)
    if nd > 0:
        e[na:na + nd] = s + (1 - s) * (1 - np.arange(nd) / nd) ** curve
    if nr > 0 and s > 0:
        e[-nr:] *= (1 - np.arange(nr) / nr) ** 1.5
    return e

def reverb(x, wet=0.3, length=1.4, dark=3500, pre=0.012):
    """Лісова луна: розсіяний хвіст без чітких відбиттів, темніший за повітря."""
    n = int(length * SR)
    ir = rng.standard_normal(n) * np.exp(-np.arange(n) / SR * (6.9 / length))
    ir = lp(ir, dark)
    # ранні відбиття від стовбурів
    for k in range(9):
        i = int((0.008 + rng.random() * 0.07) * SR)
        ir[i] += (rng.random() - 0.5) * 2.2 * np.exp(-i / SR * 12)
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
    y = signal.fftconvolve(np.concatenate([x, np.zeros(n)]), ir)[:len(x) + n]
    dry = np.concatenate([np.zeros(int(pre * SR)), x, np.zeros(n)])[:len(y)]
    return dry * (1 - wet * 0.5) + y * wet

def distance(x, far):
    """far 0..1: що далі, то глухіше й тихіше в низах і верхах."""
    if far <= 0:
        return x
    return lp(hp(x, 60 + 120 * far), 9000 - 6500 * far)

def norm(x, peak=0.89):
    m = np.max(np.abs(x)) + 1e-9
    return x / m * peak

def trim(x, db=-58):
    a = np.abs(x)
    k = np.where(a > np.max(a) * 10 ** (db / 20))[0]
    return x[:k[-1] + int(0.03 * SR)] if len(k) else x


def fade(x, a=0.004, b=0.03):
    na, nb = int(a * SR), int(b * SR)
    x = x.copy()
    if na:
        x[:na] *= np.linspace(0, 1, na)
    if nb:
        x[-nb:] *= np.linspace(1, 0, nb)
    return x

# ---------------------------------------------------------------- голос (формантний синтез)

def glottal(f0, jitter=0.01, shimmer=0.06, oq=0.62, breath=0.05):
    """Джерело голосу: імпульси Розенберга з рухомою висотою, дрижанням і подихом."""
    n = len(f0)
    drift = signal.sosfilt(signal.butter(1, 6, fs=SR, output='sos'), rng.standard_normal(n)) * jitter * 30
    ph = np.cumsum(f0 * (1 + drift) / SR) % 1.0
    tp, tn = oq * 0.66, oq * 0.34
    g = np.where(ph < tp, 0.5 * (1 - np.cos(np.pi * ph / tp)), np.where(ph < tp + tn, np.cos(np.pi * (ph - tp) / (2 * tn)), 0.0))
    amp = 1 + signal.sosfilt(signal.butter(1, 12, fs=SR, output='sos'), rng.standard_normal(n)) * shimmer * 20
    d = np.diff(g, prepend=0) * amp * SR / 200
    return d + rng.standard_normal(n) * breath * (0.4 + 0.6 * g)

def formants(src, tracks, blk=256):
    """Паралельні резонатори з рухомими формантами. tracks: [(F(t), BW, gain), ...]."""
    out = np.zeros(len(src))
    for F, bw, gain in tracks:
        zi = np.zeros(2)
        y = np.zeros(len(src))
        for i in range(0, len(src), blk):
            f = float(F[min(i, len(F) - 1)])
            r = np.exp(-np.pi * bw / SR)
            th = 2 * np.pi * f / SR
            a = [1, -2 * r * np.cos(th), r * r]
            b = [(1 - r) * np.sqrt(1 - 2 * r * np.cos(2 * th) + r * r)]
            yy, zi = signal.lfilter(b, a, src[i:i + blk], zi=zi)
            y[i:i + blk] = yy
        out += y * gain
    return out

VOW = {  # F1, F2, F3 (Гц) для дорослого чоловіка
    'a': (730, 1150, 2450), 'o': (520, 860, 2400), 'u': (330, 760, 2250), 'e': (520, 1750, 2500),
    'i': (300, 2150, 2850), 'y': (360, 1550, 2450), 'h': (600, 1400, 2500), 'm': (280, 1100, 2300),
}

def vowel_tracks(seq, n, scale=1.0):
    """seq: [(час 0..1, голосна)] → три рухомі форманти."""
    ts = np.array([s[0] for s in seq])
    tr = []
    for k, bw, gain in ((0, 90, 1.0), (1, 110, 0.55), (2, 170, 0.28)):
        vs = np.array([VOW[s[1]][k] for s in seq]) * scale
        tr.append((np.interp(np.linspace(0, 1, n), ts, vs), bw, gain))
    return tr

def voiced(dur, f0_pts, vow_seq, scale=1.0, breath=0.05, oq=0.62, jitter=0.01):
    n = int(dur * SR)
    f0 = np.interp(np.linspace(0, 1, n), [p[0] for p in f0_pts], [p[1] for p in f0_pts])
    return formants(glottal(f0, jitter=jitter, breath=breath, oq=oq), vowel_tracks(vow_seq, n, scale))

def aspiration(dur, vow='h', scale=1.0):
    n = int(dur * SR)
    return formants(noise(dur) * 0.6, vowel_tracks([(0, vow), (1, vow)], n, scale)) * adsr(n, 0.01, dur, 0)

# ---------------------------------------------------------------- звуки

def whistle(kind):
    """Людський свист у хащах: чиста висота з легким подихом."""
    if kind == 0:   # «фіть — фі-ю»
        notes = [(0.0, 0.16, [(0, 1450), (1, 2250)]), (0.26, 0.55, [(0, 2350), (0.25, 2450), (1, 1500)])]
    elif kind == 1:  # довгий спадний «фі-ю-ю»
        notes = [(0.0, 0.95, [(0, 2650), (0.15, 2700), (0.7, 1500), (1, 1250)])]
    elif kind == 2:  # три короткі сигнали
        notes = [(0.0, 0.11, [(0, 2000), (1, 2150)]), (0.18, 0.11, [(0, 2000), (1, 2150)]), (0.40, 0.3, [(0, 2100), (0.4, 2400), (1, 2350)])]
    else:           # протяжний клич із переливом угору
        notes = [(0.0, 0.7, [(0, 1300), (0.5, 1350), (1, 2500)]), (0.82, 0.25, [(0, 2550), (1, 2300)])]
    buf = np.zeros(int(1.4 * SR))
    for at, dur, pts in notes:
        n = int(dur * SR)
        f = np.interp(np.linspace(0, 1, n), [p[0] for p in pts], [p[1] for p in pts])
        f *= 1 + 0.008 * np.sin(2 * np.pi * 5.5 * np.arange(n) / SR)
        ph = np.cumsum(f / SR) * 2 * np.pi
        e = adsr(n, 0.025, dur, 0.85, 0.06) if dur > 0.2 else adsr(n, 0.012, dur, 0.7, 0.03)
        x = (np.sin(ph) + 0.05 * np.sin(2 * ph)) * e
        br = bp(noise(dur), 1100, 3200) * e * 0.06
        buf = place(buf, x + br, at)
    return norm(distance(reverb(buf, 0.2, 1.2), 0.2))

def laugh(kind):
    """Регіт лісовика: «ха-ха-ха», придихи й старечий хрип."""
    if kind == 0:
        syl, f0a, f0b, vow, gap, dur = 7, 205, 135, 'a', 0.075, 0.13
    elif kind == 1:
        syl, f0a, f0b, vow, gap, dur = 6, 150, 110, 'o', 0.09, 0.15
    else:
        syl, f0a, f0b, vow, gap, dur = 9, 310, 240, 'e', 0.05, 0.1
    buf = np.zeros(int(2.4 * SR))
    at = 0.02
    for i in range(syl):
        k = i / max(1, syl - 1)
        f0 = f0a + (f0b - f0a) * k + rng.normal(0, 6)
        d = dur * (1 + 0.5 * k * (kind != 2)) * rng.uniform(0.9, 1.1)
        asp = aspiration(0.045, 'h') * 0.5
        v = voiced(d, [(0, f0 * 1.06), (0.3, f0), (1, f0 * 0.86)], [(0, 'h'), (0.25, vow), (1, vow)], breath=0.12, oq=0.55, jitter=0.02)
        v *= adsr(len(v), 0.012, d, 0.0, curve=1.3)
        loud = 1 - 0.45 * k
        buf = place(buf, asp * loud, at)
        buf = place(buf, v * loud, at + 0.03)
        at += 0.03 + d + gap * rng.uniform(0.8, 1.25)
    # видих наприкінці
    buf = place(buf, aspiration(0.35, 'h') * 0.25, at + 0.05)
    return norm(distance(reverb(lp(buf, 4200), 0.18, 1.1), 0.25))

def call(kind):
    """Далеке гукання: «Гей!», «Ау!», «Гей, сюди!»."""
    buf = np.zeros(int(2.6 * SR))
    if kind == 0:  # Гей!
        buf = place(buf, aspiration(0.07, 'h') * 0.6, 0)
        v = voiced(0.62, [(0, 240), (0.25, 290), (0.7, 270), (1, 200)], [(0, 'h'), (0.12, 'e'), (0.6, 'e'), (1, 'i')], breath=0.08)
        buf = place(buf, v * adsr(len(v), 0.03, 0.62, 0.8, 0.18), 0.05)
    elif kind == 1:  # Ау-у!
        v = voiced(0.32, [(0, 260), (1, 300)], [(0, 'a'), (1, 'a')], breath=0.07)
        buf = place(buf, v * adsr(len(v), 0.04, 0.3, 0.9, 0.05), 0)
        v = voiced(0.9, [(0, 300), (0.4, 310), (1, 250)], [(0, 'a'), (0.2, 'u'), (1, 'u')], breath=0.07)
        buf = place(buf, v * adsr(len(v), 0.03, 0.9, 0.85, 0.35), 0.3)
    else:  # Гей, сюди!
        buf = place(buf, aspiration(0.06, 'h') * 0.6, 0)
        v = voiced(0.38, [(0, 250), (0.4, 290), (1, 230)], [(0, 'h'), (0.15, 'e'), (1, 'i')], breath=0.08)
        buf = place(buf, v * adsr(len(v), 0.03, 0.38, 0.8, 0.1), 0.05)
        s = hp(noise(0.12), 3800) * adsr(int(0.12 * SR), 0.03, 0.12, 0.6, 0.03) * 0.35
        buf = place(buf, s, 0.62)
        v = voiced(0.26, [(0, 270), (1, 300)], [(0, 'i'), (0.4, 'u'), (1, 'u')], breath=0.07)
        buf = place(buf, v * adsr(len(v), 0.02, 0.26, 0.8, 0.05), 0.74)
        burst = lp(noise(0.012), 3000) * 0.4
        buf = place(buf, burst, 1.02)
        v = voiced(0.55, [(0, 320), (0.3, 330), (1, 240)], [(0, 'i'), (1, 'i')], breath=0.08)
        buf = place(buf, v * adsr(len(v), 0.02, 0.55, 0.85, 0.25), 1.035)
    return norm(distance(reverb(lp(buf, 3800), 0.3, 1.5), 0.5))

def modal(freqs, decays, amps, dur):
    t = t_(dur)
    return sum(a * np.sin(2 * np.pi * f * t + rng.random() * 6) * np.exp(-t / d) for f, d, a in zip(freqs, decays, amps))

def twig(kind):
    """Тріск сухої гілки під чиєюсь ногою."""
    buf = np.zeros(int(0.9 * SR))
    base = [1.0, 1.25, 0.85, 1.12][kind]
    main = modal([880 * base, 1730 * base, 2650 * base, 3900 * base, 5200 * base], [0.02, 0.014, 0.01, 0.007, 0.005], [0.6, 0.8, 0.6, 0.4, 0.25], 0.12)
    click = hp(noise(0.004), 1500) * np.linspace(1, 0, int(0.004 * SR))
    buf = place(buf, main + pad(click * 1.5, 0.12), 0.0)
    for i in range(2 + kind % 3):
        at = 0.02 + rng.random() * 0.12
        f = rng.uniform(1200, 3500)
        c = modal([f, f * 1.7, f * 2.6], [0.008, 0.005, 0.003], [0.4, 0.3, 0.2], 0.05) * rng.uniform(0.25, 0.6)
        buf = place(buf, c, at)
    thud = np.sin(2 * np.pi * 120 * t_(0.08)) * np.exp(-t_(0.08) / 0.02) * 0.3
    buf = place(buf, thud, 0.0)
    leaves = bp(noise(0.25), 1500, 7000) * adsr(int(0.25 * SR), 0.01, 0.25, 0) * 0.12
    buf = place(buf, leaves, 0.03)
    return norm(distance(reverb(buf, 0.1, 0.8), 0.15))

def step_thump(heavy=1.0):
    t = t_(0.5)
    f = 62 * heavy ** -0.3 * np.exp(-t * 3) + 38
    body = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / 0.13) * heavy
    crunch = bp(noise(0.5), 250, 1800) * np.exp(-t / 0.06) * 0.35
    twigs = bp(noise(0.5), 1800, 5000) * np.exp(-t / 0.03) * 0.08
    return body + crunch + twigs

def steps(kind):
    """Далекі важкі кроки великої істоти."""
    buf = np.zeros(int(4.2 * SR))
    gaps = [(0.0, 0.78, 0.8, 0.84), (0.0, 0.9, 0.95, 0.9, 0.95), (0.0, 0.62, 0.64)][kind]
    at = 0.0
    for i, g in enumerate(gaps):
        at += g
        buf = place(buf, step_thump(1.0 + 0.15 * (i % 2)) * (0.75 + 0.25 * (i / len(gaps))), at)
    return norm(distance(reverb(lp(buf, 2500), 0.18, 1.2, 2000), 0.4))

def rustle(kind):
    """Хтось продирається крізь кущі."""
    dur = [0.9, 1.3, 0.7][kind]
    n = int(dur * SR)
    grains = np.zeros(n)
    rate = [140, 110, 190][kind]
    for _ in range(int(rate * dur)):
        i = rng.integers(0, n - 800)
        L = rng.integers(200, 800)
        grains[i:i + L] += rng.standard_normal(L) * np.hanning(L) * rng.uniform(0.2, 1.0)
    sw = np.sin(np.linspace(0, np.pi, n)) ** 0.8 * (1 + 0.4 * np.sin(np.linspace(0, 9, n) + kind))
    x = bp(grains, 900, 7500) * sw + lp(noise(dur), 600) * sw * 0.15
    return norm(fade(distance(reverb(x, 0.12, 0.8), 0.2), 0.02, 0.1))

def creak(kind):
    """Скрип старого стовбура: тертя-прилипання, що збуджує дерев'яні резонанси."""
    dur = [1.6, 2.3, 1.2][kind]
    n = int(dur * SR)
    tt = np.linspace(0, 1, n)
    rate = np.interp(tt, [0, 0.3, 0.6, 1], [[14, 45, 32, 18], [9, 22, 55, 25], [30, 60, 40, 20]][kind])
    rate *= 1 + 0.12 * signal.sosfilt(signal.butter(1, 4, fs=SR, output='sos'), rng.standard_normal(n)) * 20
    ph = np.cumsum(rate / SR)
    pulses = np.zeros(n)
    idx = np.where(np.diff(np.floor(ph)) > 0)[0]
    pulses[idx] = rng.uniform(0.6, 1.0, len(idx))
    exc = signal.lfilter([1], [1, -0.6], pulses) + rng.standard_normal(n) * 0.01
    body = sum(g * bp(exc, f * 0.94, f * 1.06, 2) for f, g in ((260, 1.0), (610, 0.8), (1120, 0.55), (1850, 0.35), (2900, 0.2)))
    groan = lp(np.sign(np.sin(2 * np.pi * ph)) * 0.1, 400)
    env = np.sin(np.pi * tt) ** 0.6
    return norm(fade(distance(reverb((body + groan) * env, 0.2, 1.3, 3000), 0.25), 0.02, 0.1))

def master_voice(kind):
    """Низький голос Господаря: не слова, а гомін, яким ліс говорить сам із собою."""
    dur = [4.2, 3.4][kind]
    n = int(dur * SR)
    f0 = [[(0, 62), (0.3, 70), (0.55, 58), (0.8, 66), (1, 52)], [(0, 74), (0.4, 64), (0.7, 70), (1, 55)]][kind]
    vows = [[(0, 'm'), (0.12, 'o'), (0.35, 'u'), (0.5, 'a'), (0.7, 'o'), (0.85, 'u'), (1, 'm')], [(0, 'h'), (0.15, 'a'), (0.4, 'o'), (0.65, 'y'), (0.85, 'u'), (1, 'm')]][kind]
    out = np.zeros(n)
    for det, g in ((1.0, 1.0), (0.985, 0.55), (1.018, 0.5)):
        v = voiced(dur, [(p, f * det) for p, f in f0], vows, scale=0.78, breath=0.1, oq=0.7, jitter=0.015)
        out += v * g
    sub = voiced(dur, [(p, f * 0.5) for p, f in f0], vows, scale=0.7, breath=0.02, oq=0.8) * 0.4
    env = adsr(n, 0.6, dur, 0.9, 1.2)
    x = lp(out + sub, 2200) * env
    return norm(fade(reverb(x, 0.45, 2.6, 1800), 0.05, 0.4))

def growl(kind):
    """Гарчання звіра з хащів (вовк на стежці)."""
    dur = [1.4, 2.0][kind]
    n = int(dur * SR)
    fry = np.interp(np.linspace(0, 1, n), [0, 0.3, 0.7, 1], [38, 52, 46, 34])
    src = glottal(fry, jitter=0.06, shimmer=0.2, oq=0.4, breath=0.4)
    x = formants(src, [(np.full(n, 420.0), 160, 1.0), (np.full(n, 1050.0), 220, 0.5), (np.full(n, 2300.0), 300, 0.2)])
    x = x * adsr(n, 0.15, dur, 0.9, 0.4) * (1 + 0.3 * np.sin(np.linspace(0, 7, n)))
    return norm(fade(distance(reverb(x, 0.12, 0.8), 0.15)))

def hush():
    """Ліс затих: вдих повітря назад і глухий удар тиші."""
    dur = 1.6
    n = int(dur * SR)
    swell = bp(noise(dur), 300, 3000) * np.linspace(0, 1, n) ** 3 * 0.5
    swell[int(1.1 * SR):] *= np.linspace(1, 0, n - int(1.1 * SR)) ** 6
    sub = np.zeros(n)
    tt = t_(0.5)
    sub = place(sub, np.sin(2 * np.pi * 44 * tt) * np.exp(-tt / 0.18), 1.08)
    return norm(fade(reverb(swell + sub[:n], 0.4, 2.0, 1500)))

def heartbeat():
    buf = np.zeros(int(2.0 * SR))
    tt = t_(0.25)
    beat = lambda f, a: np.sin(2 * np.pi * f * tt) * np.exp(-tt / 0.06) * a
    for at in (0.0, 0.92):
        buf = place(buf, beat(52, 1.0), at)
        buf = place(buf, beat(64, 0.7), at + 0.16)
    return norm(lp(buf, 300))

# ---------------------------------------------------------------- фони (стерео, безшовні)

def loop(dur, master):
    n = int(dur * SR)
    out = []
    for ch in range(2):
        tt = np.arange(n) / SR
        gust = 0.55 + 0.25 * np.sin(2 * np.pi * tt / dur * 3 + ch) + 0.2 * np.sin(2 * np.pi * tt / dur * 7 + 1.3 * ch)
        wind = lp(pink(n), 900 if master else 1600) * gust
        leaves = lp(bp(rng.standard_normal(n), 1800, 6000), 4500) * (gust - 0.4).clip(0) ** 2 * (0.03 if master else 0.06)
        x = wind * (0.5 if master else 0.7) + leaves
        if master:
            drone = sum(np.sin(2 * np.pi * f * tt + ch * 0.7) * a for f, a in ((41.2 * 2 / 2, 0.06), (61.7, 0.035), (82.4, 0.02)))
            x += drone * (0.7 + 0.3 * np.sin(2 * np.pi * tt / dur * 2))
        out.append(x)
    x = np.stack(out, 1)
    # безшовність: кінець плавно перетікає в початок
    m = int(2.0 * SR)
    w = np.linspace(0, 1, m)[:, None]
    x[:m] = x[:m] * w + x[-m:] * (1 - w)
    x = x[:-m]
    return x / (np.max(np.abs(x)) + 1e-9) * 0.5

def music():
    """«Присутність»: повільні низькі акорди, хорова імла й дерев'яні відгомони. Тихо."""
    dur = 78.0
    n = int(dur * SR)
    tt = np.arange(n) / SR
    chords = [(36.71, 55.0, 73.42, 87.31), (34.65, 51.91, 69.3, 82.41), (32.7, 49.0, 65.41, 87.31), (36.71, 55.0, 73.42, 98.0)]
    L = np.zeros(n)
    R = np.zeros(n)
    seg = dur / len(chords)
    for i, ch in enumerate(chords):
        a, b = int(i * seg * SR), int(min(dur, (i + 1) * seg + 4) * SR)
        m = b - a
        env = np.sin(np.linspace(0, np.pi, m)) ** 1.5
        for j, f in enumerate(ch):
            for det, pan in ((1.0, 0.5), (1.004, 0.2), (0.996, 0.8)):
                s = np.sin(2 * np.pi * f * 2 * det * tt[a:b] + j) + 0.3 * np.sin(2 * np.pi * f * 4 * det * tt[a:b])
                L[a:b] += s * env * (1 - pan) * 0.12 / (1 + j * 0.4)
                R[a:b] += s * env * pan * 0.12 / (1 + j * 0.4)
    # хорова імла: «а-а-о»
    for start, d, f in ((14, 12, 110), (40, 14, 98), (60, 10, 116.5)):
        v = voiced(d, [(0, f), (1, f * 0.985)], [(0, 'a'), (0.5, 'o'), (1, 'u')], breath=0.15, oq=0.7, jitter=0.004)
        v = lp(v, 2500) * adsr(len(v), d * 0.4, d, 0.0, curve=1.0) * np.sin(np.linspace(0, np.pi, len(v)))
        v = v / (np.max(np.abs(v)) + 1e-9) * 0.18
        i = int(start * SR)
        L[i:i + len(v)] += v[:n - i] * 0.6
        R[i:i + len(v)] += v[:n - i]
    # дерев'яні відгомони — рідкісні низькі удари, як стукіт по дуплу
    for at in (8, 23, 31, 47, 66):
        k = modal([196, 311, 466], [0.4, 0.25, 0.15], [0.5, 0.3, 0.15], 1.5) * 0.25
        i = int(at * SR)
        L[i:i + len(k)] += k[:n - i] * 0.8
        R[i:i + len(k)] += k[:n - i] * 0.5
    x = np.stack([L, R], 1)
    x = np.stack([reverb(x[:, 0], 0.5, 4.0, 2500)[:n], reverb(x[:, 1], 0.5, 4.0, 2500)[:n]], 1)
    fadeN = int(6 * SR)
    x[:fadeN] *= np.linspace(0, 1, fadeN)[:, None]
    x[-fadeN:] *= np.linspace(1, 0, fadeN)[:, None]
    return x / (np.max(np.abs(x)) + 1e-9) * 0.55

# ---------------------------------------------------------------- запис

def save(name, x):
    os.makedirs(OUT, exist_ok=True)
    x = np.asarray(x, dtype=np.float64)
    pcm = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as f:
        tmp = f.name
    wavfile.write(tmp, SR, pcm)
    subprocess.run([FFMPEG, '-y', '-loglevel', 'error', '-i', tmp, '-c:a', 'libvorbis', '-q:a', '5', f'{OUT}/{name}.ogg'], check=True)
    os.remove(tmp)

def main():
    global SETS
    SETS = {
        'whistle': [whistle(k) for k in range(4)],
        'laugh': [laugh(k) for k in range(3)],
        'call': [call(k) for k in range(3)],
        'twig': [twig(k) for k in range(4)],
        'steps': [steps(k) for k in range(3)],
        'rustle': [rustle(k) for k in range(3)],
        'creak': [creak(k) for k in range(3)],
        'master_voice': [master_voice(k) for k in range(2)],
        'growl': [growl(k) for k in range(2)],
        'hush': [hush()],
        'heartbeat': [heartbeat()],
    }
    for name, xs in SETS.items():
        for i, x in enumerate(xs):
            save(f'{name}{i + 1}', fade(trim(x)))
    save('hidden_loop', loop(24.0, False))
    save('master_loop', loop(28.0, True))
    save('master_music', music())

    def S(name, i, **kw):
        d = {'name': f'mythology_olenchik:forest/{name}{i}'}
        d.update(kw)
        return d

    def event(name, sub=None, **kw):
        e = {'sounds': [S(name, i + 1, **kw) for i in range(len(SETS[name]))]}
        if sub:
            e['subtitle'] = f'subtitles.mythology_olenchik.forest.{sub}'
        return e

    sounds = {
        'forest.whistle': event('whistle', 'whistle', attenuation_distance=48),
        'forest.laugh': event('laugh', 'laugh', attenuation_distance=48),
        'forest.call': event('call', 'call', attenuation_distance=64),
        'forest.twig': event('twig', 'twig'),
        'forest.steps': event('steps', 'steps', attenuation_distance=40),
        'forest.rustle': event('rustle', 'rustle'),
        'forest.creak': event('creak', 'creak', attenuation_distance=32),
        'forest.master_voice': event('master_voice', 'master_voice', attenuation_distance=96),
        'forest.growl': event('growl', 'growl'),
        'forest.hush': event('hush', 'hush'),
        'forest.heartbeat': event('heartbeat', 'heartbeat'),
        'forest.hidden.loop': {'sounds': [{'name': 'mythology_olenchik:forest/hidden_loop', 'stream': True, 'volume': 0.55}]},
        'forest.master.loop': {'sounds': [{'name': 'mythology_olenchik:forest/master_loop', 'stream': True, 'volume': 0.6}]},
        'forest.master.music': {'sounds': [{'name': 'mythology_olenchik:forest/master_music', 'stream': True, 'volume': 0.5}]},
        'forest.hidden.additions': {'sounds':
            [S('twig', i + 1, volume=0.45) for i in range(4)] +
            [S('rustle', i + 1, volume=0.35) for i in range(3)] +
            [S('whistle', i + 1, volume=0.18, weight=1) for i in range(4)] +
            [S('steps', 1, volume=0.22)] + [S('laugh', 1, volume=0.12)]},
        'forest.master.additions': {'sounds':
            [S('creak', i + 1, volume=0.5, weight=2) for i in range(3)] +
            [S('twig', i + 1, volume=0.2) for i in range(2)] +
            [S('steps', 2, volume=0.16)]},
    }
    path = ROOT + '/sounds.json'
    old = {}
    if os.path.exists(path):
        old = json.load(open(path, encoding='utf-8'))
    old.update(sounds)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(old, f, ensure_ascii=False, indent=2)
        f.write('\n')
    print('ok', sum(len(v) for v in SETS.values()) + 3, 'файлів')


if __name__ == '__main__':
    main()
