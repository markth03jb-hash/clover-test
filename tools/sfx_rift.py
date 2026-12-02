"""Self-made sounds for the Rift's hum (synthesised here, no samples): two seamless loops that play while you're in a
rift (client/RiftAtmosphere) - a low breathing drone with a faint glassy shimmer, and a darker, pulsing swell that joins
it while a room is sealed for a fight.
python3 tools/sfx_rift.py   (writes the .ogg files and adds their sounds.json entries; touches nothing else)"""
import json, os, subprocess, tempfile
import numpy as np
from scipy.io import wavfile
from scipy.signal import butter, lfilter

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/iron_spell_grimoire/sounds/sfx")
L = 12.0 + 1.5   # one and a half extra seconds, cross-faded into the start


def t(d): return np.arange(int(SR * d)) / SR
def bp(x, lo, hi, o=2): b, a = butter(o, [lo / (SR / 2), hi / (SR / 2)], "band"); return lfilter(b, a, x)
def lp(x, f, o=2): b, a = butter(o, f / (SR / 2)); return lfilter(b, a, x)
def tone(f, tt, ph=0.0): return np.sin(2 * np.pi * f * tt + ph)


def seamless(x, xf=1.5):
    n = int(xf * SR)
    head, body, tail = x[:n], x[n:-n], x[-n:]
    k = np.linspace(0, np.pi / 2, n)
    return np.concatenate([tail * np.cos(k) + head * np.sin(k), body])


def encode(name, x):
    x = x / (np.max(np.abs(x)) + 1e-9) * 0.8
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as fh: path = fh.name
    wavfile.write(path, SR, (x * 32767).astype(np.int16))
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", path, "-c:a", "libvorbis", "-q:a", "4", os.path.join(OUT, name + ".ogg")], check=True)
    os.remove(path)


def drone(seed):   # the rift breathing: two detuned low tones, a hollow wind, a glassy shimmer far above
    r = np.random.default_rng(seed); tt = t(L); n = len(tt)
    breath = 0.7 + 0.3 * np.sin(2 * np.pi * tt / 6.75)   # two breaths a loop (13.5 s / 6.75)
    low = (tone(55, tt) + 0.8 * tone(55.4, tt, 1.0) + 0.35 * tone(82.5, tt, 0.4)) * breath
    wind = bp(r.normal(0, 1, n), 120, 520) * (0.5 + 0.5 * np.sin(2 * np.pi * tt / 4.5 + 2.0) ** 2) * 0.55
    shimmer = (tone(1320, tt) * 0.5 + tone(1980.5, tt, 0.7) * 0.3) * (0.5 + 0.5 * np.sin(2 * np.pi * tt / 2.25)) * 0.05
    return seamless(lp(low, 300) * 0.9 + wind + shimmer)


def sealed(seed):   # a sealed room: a slow heavy pulse under a rising, growling cluster
    r = np.random.default_rng(seed); tt = t(L); n = len(tt)
    beat = np.zeros(n)
    for at in np.arange(0.0, L, 0.75):   # 80 a minute, evenly, so the loop keeps time
        m = tt >= at; k = tt[m] - at
        beat[m] += tone(46, k) * np.exp(-k * 9) * (1.0 if int(round(at / 0.75)) % 2 == 0 else 0.6)
    growl = (tone(73.4, tt) + tone(77.8, tt, 0.3) + tone(110, tt, 1.1) * 0.5) * (0.6 + 0.4 * np.sin(2 * np.pi * tt / 3.375))
    grit = bp(r.normal(0, 1, n), 200, 900) * 0.25 * (0.5 + 0.5 * np.sin(2 * np.pi * tt / 1.5) ** 2)
    return seamless(beat * 1.2 + lp(growl, 400) * 0.5 + grit)


LOOPS = {"rift_amb_drone": drone, "rift_amb_sealed": sealed}
sj = os.path.join(OUT, "..", "..", "sounds.json")
d = json.load(open(sj))
for name, fn in LOOPS.items():
    encode(name, fn(31 + len(name)))
    d["sfx." + name] = {"sounds": [{"name": "iron_spell_grimoire:sfx/" + name, "stream": False}]}
json.dump(d, open(sj, "w"), indent=2)
print("rift sounds written:", len(LOOPS))
