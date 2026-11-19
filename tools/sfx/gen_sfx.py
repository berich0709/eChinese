# -*- coding: utf-8 -*-
"""
合成界面音效（体感规范：五种短音效，合计 ≤ 30KB）。纯标准库，无需音频工具。
用法：python3 tools/sfx/gen_sfx.py  → androidApp/src/main/res/raw/sfx_*.wav
音色：正弦 + 少量二次谐波，快起慢收的包络；答对上行大三度、答错下行小二度（不刺耳）。
"""
import math, struct, wave, os

RATE = 11025
OUT = os.path.join(os.path.dirname(__file__), "../../androidApp/src/main/res/raw")

def note(freq, dur, vol=0.5, attack=0.006, harm=0.25):
    n = int(RATE * dur); out = []
    for i in range(n):
        t = i / RATE
        env = min(1.0, t / attack) * math.exp(-4.5 * t / dur)
        v = math.sin(2 * math.pi * freq * t) + harm * math.sin(4 * math.pi * freq * t)
        out.append(vol * env * v / (1 + harm))
    return out

def seq(*parts, gap=0.0):
    out = []
    for p in parts:
        out += p + [0.0] * int(RATE * gap)
    return out

def mix_at(base, add, at):
    start = int(RATE * at)
    base += [0.0] * max(0, start + len(add) - len(base))
    for i, v in enumerate(add):
        base[start + i] += v
    return base

def write(name, samples):
    path = os.path.join(OUT, f"sfx_{name}.wav")
    with wave.open(path, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s)) * 30000)) for s in samples))
    return os.path.getsize(path)

E5, GS5, B5, CS6, E6, A5, F5 = 659.25, 830.61, 987.77, 1108.73, 1318.5, 880.0, 698.46
sizes = {
    "tap": write("tap", note(1400, 0.035, vol=0.35, attack=0.002, harm=0.1)),
    "correct": write("correct", mix_at(note(E5, 0.12, 0.45), note(GS5 * 1.5, 0.2, 0.45), 0.07)),
    "wrong": write("wrong", seq(note(311.1, 0.11, 0.4, harm=0.4), note(293.7, 0.15, 0.4, harm=0.4))),
    "combo": write("combo", seq(note(B5, 0.07, 0.4), note(CS6, 0.07, 0.4), note(E6, 0.14, 0.45))),
    "complete": write("complete", mix_at(mix_at(mix_at(note(E5, 0.18, 0.4), note(GS5, 0.18, 0.4), 0.1), note(B5, 0.18, 0.4), 0.2), note(E6, 0.32, 0.45), 0.3)),
}
print(sizes, "total", sum(sizes.values()))
