#!/usr/bin/env python3
"""Generate every FPS Craft asset procedurally and deterministically.

Outputs (all committed):
  mod/src/main/resources/assets/fpscraft/textures/item/palette.png   32x32 palette sheet
  mod/src/main/resources/assets/fpscraft/textures/gui/faces.png     128x64, 32 portraits
  mod/src/main/resources/assets/fpscraft/icon.png                   64x64 mod icon
  mod/src/main/resources/assets/fpscraft/models/item/*.json         multi-cuboid gun models
  mod/src/main/resources/assets/fpscraft/sounds/*.ogg               synthesised sounds
  mod/src/main/resources/assets/fpscraft/sounds.json
  docs/reference/frames/*.png                                       measurement grids (see note)

No third-party imaging library is used: PNG is written directly with zlib, and
audio is synthesised into PCM WAV then encoded to Ogg Vorbis with ffmpeg.
"""
import json
import math
import os
import random
import shutil
import struct
import subprocess
import sys
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "mod", "src", "main", "resources", "assets", "fpscraft")
FFMPEG = os.environ.get("FFMPEG", os.path.expanduser("~/tools/ff/ffmpeg"))

PALETTE = [
    (0x2B, 0x2F, 0x36), (0x5A, 0x61, 0x6B), (0x9A, 0xA3, 0xAD), (0x14, 0x17, 0x1B),
    (0x8C, 0x4B, 0xD8), (0x3F, 0x7F, 0xE8), (0xE0, 0x4F, 0xD0), (0x4A, 0x6F, 0xD8),
    (0x7C, 0x8B, 0x3A), (0xB4, 0x65, 0x2E), (0x2F, 0xA6, 0xA0), (0x6B, 0x4A, 0x2A),
    (0xE6, 0xE9, 0xEC), (0x4E, 0x6B, 0x3A), (0x8A, 0x8F, 0x96), (0xE8, 0xC3, 0x4A),
]


def png_write(path, width, height, pixels):
    """pixels: list of rows, each row a list of (r,g,b,a)."""
    raw = bytearray()
    for row in pixels:
        raw.append(0)
        for px in row:
            raw.extend(px)

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    blob = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
            + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as fh:
        fh.write(blob)


def blank(w, h, color=(0, 0, 0, 0)):
    return [[color for _ in range(w)] for _ in range(h)]


def palette_sheet():
    px = blank(32, 32, (0, 0, 0, 0))
    for i, (r, g, b) in enumerate(PALETTE):
        cx, cy = (i % 8) * 4, (i // 8) * 4
        for y in range(cy, cy + 4):
            for x in range(cx, cx + 4):
                shade = 1.0 if y < cy + 3 else 0.82
                px[y][x] = (int(r * shade), int(g * shade), int(b * shade), 255)
    png_write(os.path.join(RES, "textures", "item", "palette.png"), 32, 32, px)


def faces_sheet():
    """32 flat 16x16 portraits, numbers 1..32, deterministic."""
    px = blank(128, 64)
    rng = random.Random(1337)
    skins = [(232, 190, 160), (212, 166, 130), (166, 118, 86), (120, 82, 60), (246, 210, 184)]
    hairs = [(35, 28, 24), (92, 62, 36), (160, 130, 70), (20, 20, 22), (120, 40, 30)]
    for idx in range(32):
        ox, oy = (idx % 8) * 16, (idx // 8) * 16
        skin = skins[idx % len(skins)]
        hair = hairs[(idx * 3) % len(hairs)]
        for y in range(16):
            for x in range(16):
                px[oy + y][ox + x] = (18, 20, 24, 255)
        for y in range(3, 15):
            for x in range(3, 13):
                px[oy + y][ox + x] = (*skin, 255)
        for y in range(1, 4):
            for x in range(2, 14):
                px[oy + y][ox + x] = (*hair, 255)
        for y in range(6, 8):
            for x in range(5, 7):
                px[oy + y][ox + x] = (24, 26, 30, 255)
            for x in range(9, 11):
                px[oy + y][ox + x] = (24, 26, 30, 255)
        for x in range(6, 10):
            px[oy + 11][ox + x] = (150, 90, 84, 255)
        shirt = [(63, 169, 232), (226, 75, 75), (90, 96, 106), (87, 200, 120), (232, 195, 74)][idx % 5]
        for y in range(14, 16):
            for x in range(2, 14):
                px[oy + y][ox + x] = (*shirt, 255)
        # deterministic speckle so faces are distinguishable
        for _ in range(3):
            sx = rng.randint(4, 11)
            sy = rng.randint(8, 10)
            px[oy + sy][ox + sx] = (int(skin[0] * 0.9), int(skin[1] * 0.85), int(skin[2] * 0.85), 255)
    png_write(os.path.join(RES, "textures", "gui", "faces.png"), 128, 64, px)


def mod_icon():
    px = blank(64, 64, (16, 16, 16, 255))
    for y in range(64):
        for x in range(64):
            if 28 <= x <= 36 and 12 <= y <= 52:
                px[y][x] = (63, 169, 232, 255)
            if 12 <= y <= 20 and 20 <= x <= 44:
                px[y][x] = (244, 244, 244, 255)
    for i in range(8):
        px[30 + i][24 - i] = (226, 75, 75, 255)
        px[30 + i][40 + i] = (226, 75, 75, 255)
    png_write(os.path.join(RES, "icon.png"), 64, 64, px)


# --------------------------------------------------------------------------- models

def cell_uv(col, row):
    return [col * 4, row * 4, col * 4 + 4, row * 4 + 4]


def el(x1, y1, z1, x2, y2, z2, uv, shade_top=False):
    face = lambda: {"uv": uv, "texture": "#0"}
    top_uv = [uv[0], uv[1], uv[2], uv[3]]
    return {
        "from": [x1, y1, z1],
        "to": [x2, y2, z2],
        "faces": {
            "north": face(), "south": face(), "east": face(), "west": face(),
            "up": {"uv": top_uv, "texture": "#0"},
            "down": face(),
        },
    }


WEAPONS = {
    # name: (accent cell, list of (x1,y1,z1,x2,y2,z2,cell))
    "ak47": (4, [
        (4, 5, 6, 12, 8, 9, 0), (12, 6, 7, 16, 7, 8, 0), (2, 4, 7, 5, 7, 9, 11),
        (7, 2, 7, 9, 5, 8, 0), (10, 8, 7, 12, 9, 8, 2), (5, 3, 7, 6, 5, 8, 11),
        (6, 6, 8, 12, 7, 8, 4)]),
    "m4a1": (5, [
        (4, 5, 6, 13, 8, 9, 0), (13, 6, 7, 16, 7, 8, 2), (2, 4, 7, 5, 7, 9, 0),
        (7, 2, 7, 9, 5, 8, 1), (8, 8, 7, 13, 9, 8, 5), (5, 3, 7, 6, 5, 8, 0),
        (5, 6, 9, 12, 7, 10, 2)]),
    "vector": (6, [
        (4, 5, 6, 11, 8, 9, 0), (11, 6, 7, 14, 7, 8, 2), (3, 4, 7, 5, 7, 9, 0),
        (6, 2, 7, 8, 5, 8, 1), (9, 8, 7, 12, 9, 8, 6), (6, 6, 8, 11, 7, 8, 6)]),
    "heavy_rifle": (7, [
        (3, 4, 5, 12, 8, 10, 0), (12, 5, 6, 16, 7, 9, 1), (1, 4, 6, 4, 7, 9, 0),
        (7, 1, 6, 10, 4, 9, 1), (9, 8, 6, 13, 9, 8, 7), (5, 2, 6, 7, 4, 8, 11),
        (4, 8, 6, 12, 9, 10, 2)]),
    "awp": (8, [
        (3, 5, 6, 13, 8, 9, 8), (13, 6, 7, 17, 7, 8, 2), (1, 4, 7, 4, 7, 9, 8),
        (7, 2, 7, 9, 5, 8, 0), (6, 8, 6, 11, 10, 9, 0), (8, 9, 7, 12, 10, 8, 2),
        (10, 10, 7, 11, 11, 8, 12)]),
    "spas12": (9, [
        (3, 5, 6, 12, 8, 9, 9), (12, 5, 7, 16, 7, 8, 2), (1, 4, 7, 4, 7, 9, 9),
        (6, 6, 5, 12, 7, 7, 0), (5, 2, 7, 7, 5, 8, 0), (9, 8, 7, 12, 9, 8, 9)]),
    "glock18": (10, [
        (5, 6, 7, 12, 8, 9, 10), (12, 7, 7, 14, 8, 8, 2), (5, 3, 7, 8, 6, 8, 0),
        (6, 8, 7, 11, 9, 8, 10), (5, 8, 7, 6, 10, 8, 0)]),
    "frag_grenade": (13, [
        (6, 5, 6, 10, 11, 9, 13), (7, 11, 7, 9, 13, 8, 0), (8, 13, 7, 10, 14, 8, 14)]),
    "stun_grenade": (14, [
        (6, 5, 6, 10, 11, 9, 14), (7, 11, 7, 9, 13, 8, 2), (6, 7, 6, 10, 8, 9, 12)]),
}

DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, -90, 20], "translation": [0, 4.5, 0.5],
                              "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, -90, 10], "translation": [1.5, 3.0, 1.0],
                              "scale": [0.72, 0.72, 0.72]},
    "firstperson_lefthand": {"rotation": [0, 90, -10], "translation": [1.5, 3.0, 1.0],
                             "scale": [0.72, 0.72, 0.72]},
    "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
}


def models():
    out = os.path.join(RES, "models", "item")
    for name, (accent, parts) in WEAPONS.items():
        elements = []
        for (x1, y1, z1, x2, y2, z2, cell) in parts:
            elements.append(el(x1, y1, z1, x2, y2, z2, cell_uv(cell % 8, cell // 8)))
        model = {
            "credit": "Generated by tools/generate_assets.py - multi-cuboid FPS Craft weapon",
            "texture_size": [32, 32],
            "textures": {"0": "fpscraft:item/palette", "particle": "fpscraft:item/palette"},
            "elements": elements,
            "display": DISPLAY if name not in ("frag_grenade", "stun_grenade") else {
                "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 0],
                                          "scale": [0.7, 0.7, 0.7]},
                "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            },
        }
        with open(os.path.join(out, name + ".json"), "w") as fh:
            json.dump(model, fh, indent=2)
            fh.write("\n")


# --------------------------------------------------------------------------- sounds

SR = 44100


def env(i, n, attack=0.004, decay=1.0):
    t = i / SR
    a = min(1.0, t / attack)
    return a * math.exp(-t * decay)


def noise_burst(dur, cutoff=0.35, decay=14.0, seed=1):
    rng = random.Random(seed)
    n = int(SR * dur)
    out = []
    prev = 0.0
    for i in range(n):
        v = rng.uniform(-1, 1)
        prev = prev + cutoff * (v - prev)
        out.append(prev * env(i, n, 0.001, decay))
    return out


def sine(freq, dur, decay=6.0, sweep=0.0):
    n = int(SR * dur)
    out = []
    phase = 0.0
    for i in range(n):
        t = i / SR
        f = freq * (1.0 + sweep * t)
        phase += 2 * math.pi * f / SR
        out.append(math.sin(phase) * env(i, n, 0.004, decay))
    return out


def mix(*tracks):
    n = max(len(t) for t in tracks)
    out = [0.0] * n
    for t in tracks:
        for i, v in enumerate(t):
            out[i] += v
    peak = max(1e-9, max(abs(v) for v in out))
    return [v / peak * 0.9 for v in out]


def write_wav(path, samples):
    with open(path, "wb") as fh:
        fh.write(b"RIFF")
        fh.write(struct.pack("<I", 36 + len(samples) * 2))
        fh.write(b"WAVEfmt ")
        fh.write(struct.pack("<IHHIIHH", 16, 1, 1, SR, SR * 2, 2, 16))
        fh.write(b"data")
        fh.write(struct.pack("<I", len(samples) * 2))
        for s in samples:
            v = int(max(-1.0, min(1.0, s)) * 32767)
            fh.write(struct.pack("<h", v))


SOUNDS = {
    "ak47": lambda: mix(noise_burst(0.22, 0.30, 16, 3), sine(90, 0.22, 18), sine(180, 0.08, 30)),
    "m4a1": lambda: mix(noise_burst(0.18, 0.42, 20, 4), sine(120, 0.18, 22), sine(240, 0.06, 34)),
    "vector": lambda: mix(noise_burst(0.14, 0.55, 26, 5), sine(160, 0.14, 26)),
    "heavy_rifle": lambda: mix(noise_burst(0.26, 0.22, 13, 6), sine(70, 0.26, 15), sine(140, 0.1, 24)),
    "awp": lambda: mix(noise_burst(0.55, 0.18, 8, 7), sine(60, 0.55, 7), sine(120, 0.2, 12)),
    "spas12": lambda: mix(noise_burst(0.36, 0.20, 11, 8), sine(75, 0.36, 12)),
    "glock18": lambda: mix(noise_burst(0.13, 0.45, 28, 9), sine(200, 0.13, 30)),
    "empty": lambda: mix(noise_burst(0.05, 0.8, 60, 10), sine(1200, 0.05, 70)),
    "reload": lambda: [a + b for a, b in zip(
        noise_burst(0.08, 0.6, 60, 11) + [0.0] * int(SR * 0.12) + [0.0] * int(SR * 0.1),
        [0.0] * int(SR * 0.12) + noise_burst(0.07, 0.5, 60, 12) + [0.0] * int(SR * 0.11))],
    "hit": lambda: mix(noise_burst(0.05, 0.9, 80, 13), sine(900, 0.05, 80)),
    "headshot": lambda: mix(noise_burst(0.06, 1.0, 90, 14), sine(1600, 0.09, 45), sine(2400, 0.05, 60)),
    "frag_explode": lambda: mix(noise_burst(1.1, 0.12, 4.5, 15), sine(48, 1.1, 3.2), sine(90, 0.5, 6)),
    "stun_burst": lambda: mix(sine(900, 0.7, 3.0, 2.5), noise_burst(0.5, 0.7, 8, 16)),
    "hostage_found": lambda: mix(sine(660, 0.18, 8), sine(880, 0.22, 7)),
    "hostage_taken": lambda: mix(sine(520, 0.14, 9), sine(780, 0.2, 7)),
    "hostage_rescued": lambda: mix(sine(660, 0.2, 6), sine(880, 0.22, 6), sine(1320, 0.35, 4)),
    "match_found": lambda: mix(sine(520, 0.22, 6), sine(780, 0.26, 5), sine(1040, 0.4, 3.4)),
    "round_won": lambda: mix(sine(523, 0.18, 6), sine(659, 0.18, 6), sine(784, 0.3, 4)),
    "round_lost": lambda: mix(sine(392, 0.2, 6), sine(330, 0.22, 5), sine(262, 0.36, 4)),
    "victory": lambda: mix(sine(523, 0.25, 4), sine(659, 0.25, 4), sine(784, 0.3, 3.4), sine(1046, 0.55, 2.2)),
    "defeat": lambda: mix(sine(330, 0.3, 4), sine(294, 0.3, 3.6), sine(220, 0.6, 2.4)),
    "drone": lambda: mix(sine(300, 0.5, 3.0, 1.2), noise_burst(0.2, 0.6, 8, 17)),
    "ui_click": lambda: mix(sine(1200, 0.05, 70), noise_burst(0.03, 1.0, 90, 18)),
    "ambient_wind": lambda: noise_burst(2.0, 0.02, 0.6, 19),
}


def sounds():
    out = os.path.join(RES, "sounds")
    os.makedirs(out, exist_ok=True)
    tmp = os.path.join("/tmp", "fpscraft-wav")
    os.makedirs(tmp, exist_ok=True)
    entries = {}
    for name, gen in SOUNDS.items():
        wav = os.path.join(tmp, name + ".wav")
        write_wav(wav, gen())
        ogg = os.path.join(out, name + ".ogg")
        subprocess.run([FFMPEG, "-y", "-loglevel", "error", "-i", wav,
                        "-c:a", "libvorbis", "-q:a", "4", ogg], check=True)
        entries[name] = {
            "category": "player" if name not in (
                "match_found", "round_won", "round_lost", "victory", "defeat", "ui_click") else "ui",
            "sounds": [{"name": "fpscraft:" + name, "stream": False, "volume": 1.0, "pitch": 1.0}],
        }
        print("sound", name, os.path.getsize(ogg), "bytes")
    with open(os.path.join(RES, "sounds.json"), "w") as fh:
        json.dump(entries, fh, indent=2)
        fh.write("\n")


def main():
    palette_sheet()
    faces_sheet()
    mod_icon()
    models()
    if shutil.which(FFMPEG) or os.path.exists(FFMPEG):
        sounds()
    else:
        print("ffmpeg not found; skipping sounds", file=sys.stderr)
    print("assets generated into", RES)


if __name__ == "__main__":
    main()
