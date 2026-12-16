"""Membuat musik latar orisinal (ceria, lembut) untuk aplikasi: app/src/main/assets/music/loop.wav

Komposisi sendiri: 24 birama @100 BPM (~58 detik), tiga bagian A-B-A' dalam C mayor.
Instrumen disintesis (marimba, glockenspiel, bass pizzicato, pad, shaker, woodblock) + reverb.
Loop dibuat mulus (ekor reverb dilipat ke awal).

    pip install numpy scipy
    python tools/gen_music.py
"""
import os
import wave

import numpy as np
from scipy.signal import fftconvolve, butter, lfilter

SR = 32000
BPM = 100
BEAT = 60.0 / BPM
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "app", "src", "main", "assets", "music", "loop.wav")

NOTE = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def hz(name: str) -> float:
    n = NOTE[name[0]]
    octave = int(name[1:])
    midi = 12 * (octave + 1) + n
    return 440.0 * 2 ** ((midi - 69) / 12)


# ------------------------------------------------------------------ melodi
# (nada, jumlah ketuk); "R" = diam. Tiap birama berjumlah 4 ketuk.
A = [
    [("E5", .5), ("G5", .5), ("C6", 1), ("G5", .5), ("E5", .5), ("G5", 1)],
    [("D5", .5), ("G5", .5), ("B5", 1), ("G5", .5), ("D5", .5), ("G5", 1)],
    [("E5", .5), ("A5", .5), ("C6", 1), ("A5", .5), ("E5", .5), ("A5", 1)],
    [("F5", .5), ("A5", .5), ("C6", 1), ("A5", 1), ("G5", 1)],
    [("E5", .5), ("G5", .5), ("C6", .5), ("E6", .5), ("D6", 1), ("C6", 1)],
    [("B5", .5), ("D6", .5), ("B5", .5), ("G5", .5), ("A5", 1), ("B5", 1)],
    [("A5", 1), ("G5", .5), ("F5", .5), ("E5", 1), ("D5", 1)],
    [("D5", 1), ("G5", 1), ("B5", 1), ("D6", 1)],
]
B = [
    [("A5", 1), ("A5", .5), ("C6", .5), ("A5", 1), ("F5", 1)],
    [("G5", 1), ("G5", .5), ("C6", .5), ("G5", 1), ("E5", 1)],
    [("B5", 1), ("B5", .5), ("D6", .5), ("B5", 1), ("G5", 1)],
    [("C6", 1), ("B5", .5), ("A5", .5), ("E5", 2)],
    [("F5", .5), ("A5", .5), ("C6", .5), ("A5", .5), ("F6", 1), ("C6", 1)],
    [("E6", .5), ("C6", .5), ("G5", .5), ("E5", .5), ("C6", 2)],
    [("D6", 1), ("B5", 1), ("G5", 1), ("B5", 1)],
    [("C6", 3), ("R", 1)],
]
# akor tiap birama: (bass root, kuint, nada pad)
CH = {
    "C": ("C2", "G2", ["C4", "E4", "G4"]),
    "G": ("G1", "D2", ["B3", "D4", "G4"]),
    "Am": ("A1", "E2", ["A3", "C4", "E4"]),
    "F": ("F1", "C2", ["A3", "C4", "F4"]),
}
CHORDS_A = ["C", "G", "Am", "F", "C", "G", "F", "G"]
CHORDS_B = ["F", "C", "G", "Am", "F", "C", "G", "C"]

# ------------------------------------------------------------------ instrumen


def env_exp(n, rate):
    t = np.arange(n) / SR
    return np.exp(-t * rate)


def marimba(f, dur):
    n = int(SR * max(dur, .35))
    t = np.arange(n) / SR
    s = (np.sin(2 * np.pi * f * t) * np.exp(-t * 4.5)
         + .35 * np.sin(2 * np.pi * f * 3.97 * t) * np.exp(-t * 11)
         + .10 * np.sin(2 * np.pi * f * 9.2 * t) * np.exp(-t * 22))
    s *= np.minimum(1, t / .004)
    return s


def glock(f, dur):
    n = int(SR * 1.2)
    t = np.arange(n) / SR
    s = (np.sin(2 * np.pi * f * t) * np.exp(-t * 3.2)
         + .4 * np.sin(2 * np.pi * f * 2.76 * t) * np.exp(-t * 6)
         + .15 * np.sin(2 * np.pi * f * 5.4 * t) * np.exp(-t * 10))
    s *= np.minimum(1, t / .002)
    return s


def pluck_bass(f):
    n = int(SR * .55)
    t = np.arange(n) / SR
    s = np.sin(2 * np.pi * f * t) + .35 * np.sin(4 * np.pi * f * t) + .1 * np.sin(6 * np.pi * f * t)
    return s * np.exp(-t * 5.5) * np.minimum(1, t / .006)


def pad(freqs, dur):
    n = int(SR * (dur + .8))
    t = np.arange(n) / SR
    s = np.zeros(n)
    for f in freqs:
        for det in (-.0035, 0, .0035):
            ff = f * (1 + det)
            s += np.sin(2 * np.pi * ff * t) + .3 * np.sin(4 * np.pi * ff * t) + .1 * np.sin(6 * np.pi * ff * t)
    a = np.minimum(1, t / .5)
    r = np.clip((dur + .8 - t) / .8, 0, 1)
    return s * a * r / (len(freqs) * 3)


def shaker(accent):
    n = int(SR * .09)
    noise = np.random.default_rng(int(accent * 1000)).standard_normal(n)
    b, a = butter(2, 5000 / (SR / 2), btype="high")
    s = lfilter(b, a, noise)
    return s * np.exp(-np.arange(n) / SR * 45) * (.5 + accent)


def woodblock():
    n = int(SR * .07)
    t = np.arange(n) / SR
    return (np.sin(2 * np.pi * 880 * t) + .5 * np.sin(2 * np.pi * 1320 * t)) * np.exp(-t * 55)


def add(buf, start, sig, amp):
    i = int(start * SR)
    if i >= len(buf):
        return
    e = min(len(buf), i + len(sig))
    buf[i:e] += sig[: e - i] * amp


# ------------------------------------------------------------------ susun
def render():
    sections = [(A, CHORDS_A, "A"), (B, CHORDS_B, "B"), (A, CHORDS_A, "A2")]
    bars = sum(len(m) for m, _, _ in sections)
    total = bars * 4 * BEAT
    tail = 1.6
    buf = np.zeros(int((total + tail) * SR))
    rng = np.random.default_rng(7)

    bar_i = 0
    for melody, chords, tag in sections:
        for bi, notes in enumerate(melody):
            t0 = bar_i * 4 * BEAT
            root, fifth, padn = CH[chords[bi]]
            # bass: akar di ketuk 1, kuint di ketuk 3, kadang akar oktaf di akhir ketuk 4
            add(buf, t0, pluck_bass(hz(root)), .55)
            add(buf, t0 + 2 * BEAT, pluck_bass(hz(fifth)), .45)
            if bi % 2 == 1:
                add(buf, t0 + 3.5 * BEAT, pluck_bass(hz(root) * 2), .3)
            # pad
            add(buf, t0, pad([hz(p) for p in padn], 4 * BEAT), .5 if tag != "B" else .6)
            # perkusi
            for e in range(8):
                acc = .35 if e % 2 == 0 else 1.0
                if tag == "B" or tag == "A2" or e % 2 == 1:
                    add(buf, t0 + e * BEAT / 2, shaker(acc), .05)
            for wb in (1, 3):
                add(buf, t0 + wb * BEAT, woodblock(), .07)
            # melodi
            tt = t0
            for name, beats in notes:
                if name != "R":
                    f = hz(name)
                    jitter = rng.uniform(-.004, .004)  # sedikit "manusiawi"
                    add(buf, tt + jitter, marimba(f, beats * BEAT), .6)
                    if tag == "A2" or (tag == "B" and beats >= 1):
                        add(buf, tt + jitter, glock(f * 2, beats * BEAT), .17)
                tt += beats * BEAT
            # glockenspiel: kilau arpeggio pada bagian B
            if tag == "B":
                for k, p in enumerate(padn):
                    add(buf, t0 + (k * .5 + .25) * BEAT + 2 * BEAT, glock(hz(p) * 2, BEAT), .1)
            bar_i += 1

    # reverb
    ir_n = int(SR * 1.3)
    t = np.arange(ir_n) / SR
    ir = rng.standard_normal(ir_n) * np.exp(-t / .32)
    b, a = butter(2, 5500 / (SR / 2))
    ir = lfilter(b, a, ir)
    ir[0] = 0
    ir /= np.abs(ir).sum() * .12
    wet = fftconvolve(buf, ir)[: len(buf)]
    mix = buf * .85 + wet * .35

    # loop mulus: lipat ekor ke awal
    n = int(total * SR)
    out = mix[:n].copy()
    ex = mix[n:]
    out[: len(ex)] += ex

    # filter akhir: buang dengung rendah, tahan desis tinggi
    b, a = butter(2, 60 / (SR / 2), btype="high")
    out = lfilter(b, a, out)
    b, a = butter(2, 6500 / (SR / 2))
    out = lfilter(b, a, out)
    out = np.tanh(out * 1.1)
    out /= np.abs(out).max()
    return (out * 0.55 * 32767).astype(np.int16)


def main():
    pcm = render()
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with wave.open(OUT, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    print("ditulis", OUT, f"{len(pcm) / SR:.1f} detik", f"{os.path.getsize(OUT) / 1e6:.1f} MB")


main()
