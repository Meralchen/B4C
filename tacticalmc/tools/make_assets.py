#!/usr/bin/env python3
"""Regenerates every binary asset B4C TaxtixleMC ships.

The mod's sounds and textures are synthesised and drawn here rather than
downloaded, so the repository stays self-contained and the result is
reproducible: run this script and the committed files come back byte for byte.

Requirements: Python 3.10+, numpy, soundfile (with libsndfile's OGG/Vorbis
support) and Pillow.

    python3 tools/make_assets.py

Outputs, all under src/main/resources/assets/tacticalmc/:

    sounds/*.ogg          thirteen short cues, mono, 44.1 kHz Vorbis
    textures/item/drone_controller.png   16x16 hand-held remote
    textures/entity/drone.png            64x64 quadcopter skin

The JSON beside them (sounds.json, lang, models, particles) is authored by
hand and is not touched here.
"""

from __future__ import annotations

import math
import os

import numpy as np
import soundfile as sf
from PIL import Image

RATE = 44100
PEAK = 0.5
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..",
                    "src", "main", "resources", "assets", "tacticalmc")


def envelope(count: int, attack: float = 0.005, release: float = 0.12) -> np.ndarray:
    """Linear attack and release, long enough to avoid clicks on short cues."""
    index = np.arange(count, dtype=np.float64)
    rise = np.clip(index / max(attack * RATE, 1.0), 0.0, 1.0)
    fall = np.clip((count - index) / max(release * RATE, 1.0), 0.0, 1.0)
    return rise * fall


def tone(freq: float, duration: float, amplitude: float = 0.6,
         shape: str = "sine", attack: float = 0.005, release: float = 0.12,
         sweep_to: float | None = None) -> np.ndarray:
    count = max(int(RATE * duration), 1)
    freqs = (np.full(count, freq) if sweep_to is None
             else np.linspace(freq, sweep_to, count))
    phase = 2.0 * math.pi * np.cumsum(freqs) / RATE
    if shape == "square":
        wave = np.sign(np.sin(phase)) * 0.6
    elif shape == "triangle":
        wave = 2.0 * np.abs(2.0 * (phase / (2.0 * math.pi) - np.floor(phase / (2.0 * math.pi) + 0.5))) - 1.0
    elif shape == "saw":
        wave = 2.0 * (phase / (2.0 * math.pi) - np.floor(phase / (2.0 * math.pi) + 0.5))
    else:
        wave = np.sin(phase)
    return amplitude * wave * envelope(count, attack, release)


def noise(duration: float, amplitude: float = 0.5, decay: float = 8.0,
          seed: int = 7) -> np.ndarray:
    count = max(int(RATE * duration), 1)
    rng = np.random.default_rng(seed)
    spread = np.exp(-decay * np.arange(count) / count)
    return amplitude * rng.uniform(-1.0, 1.0, count) * spread * envelope(count, 0.002, 0.02)


def mix(parts: list[np.ndarray]) -> np.ndarray:
    """Sums layers of different lengths, padding the short ones with silence."""
    out = np.zeros(max(len(part) for part in parts))
    for part in parts:
        out[:len(part)] += part
    return out


def sequence(parts: list[np.ndarray], gap: float = 0.02) -> np.ndarray:
    silence = np.zeros(max(int(RATE * gap), 1))
    out = np.zeros(0)
    for index, part in enumerate(parts):
        if index:
            out = np.concatenate([out, silence])
        out = np.concatenate([out, part])
    return out


def pad(signal: np.ndarray, seconds: float) -> np.ndarray:
    wanted = int(RATE * seconds)
    if len(signal) >= wanted:
        return signal[:wanted]
    return np.concatenate([signal, np.zeros(wanted - len(signal))])


def normalise(signal: np.ndarray) -> np.ndarray:
    peak = float(np.max(np.abs(signal))) if len(signal) else 0.0
    if peak > 1.0e-6:
        signal = signal * (PEAK / peak)
    return np.clip(signal, -1.0, 1.0)


def cues() -> dict[str, np.ndarray]:
    """Every sound the registry names, keyed by its file name."""
    return {
        # The queue matched: a two-note rise that reads as an alert, not a fanfare.
        "match_found": sequence([tone(523.25, 0.16, 0.6), tone(783.99, 0.30, 0.6)]),
        # Three dry clicks before the map loads.
        "match_countdown": sequence([
            noise(0.05, 0.5, 40.0) + tone(1200.0, 0.05, 0.25, "square", release=0.02)
            for _ in range(3)
        ], gap=0.18),
        # Round live: a body thud under a rising sweep.
        "round_start": pad(normalise(mix([
            tone(110.0, 0.35, 0.7, "triangle"), tone(220.0, 0.70, 0.4, sweep_to=440.0)])), 0.85),
        # Round over: the same interval, falling.
        "round_end": pad(normalise(tone(440.0, 0.70, 0.5, sweep_to=220.0)), 0.85),
        # The hostage is found: a bright major arpeggio.
        "hostage_found": sequence([tone(f, 0.12, 0.5) for f in (523.25, 659.25, 783.99)]),
        # Picked up: two short, close notes.
        "hostage_taken": sequence([tone(659.25, 0.10, 0.5), tone(880.0, 0.14, 0.5)]),
        # Lost: a low, dull drop.
        "hostage_lost": pad(normalise(mix([
            tone(220.0, 0.18, 0.5, "square"), tone(160.0, 0.45, 0.6, "triangle")])), 0.55),
        # Hitmarker: the shortest possible tick, high and dry.
        "hitmarker": tone(1800.0, 0.07, 0.55, "square", release=0.03),
        # Headshot: the same tick, an octave up and with a harmonic.
        "headshot": pad(normalise(mix([
            tone(2400.0, 0.10, 0.5, release=0.04),
            tone(3600.0, 0.12, 0.3, release=0.05)])), 0.16),
        # Confirmed kill: two notes, closer together than a hitmarker.
        "kill": sequence([tone(700.0, 0.10, 0.5), tone(1050.0, 0.16, 0.5)]),
        # Flashbang: a noise burst that decays into a ringing tone.
        "flashbang": pad(normalise(mix([
            noise(1.4, 0.8, 6.0, seed=11), tone(3000.0, 1.4, 0.25, release=0.9)])), 1.5),
        # Drone rotor: exactly 160 cycles in one second, so looping is seamless.
        "drone_hum": drone_hum(),
        # Extraction: three rising notes with a shimmer on top.
        "extraction": pad(normalise(mix([
            sequence([tone(523.25, 0.14, 0.5), tone(659.25, 0.14, 0.5), tone(783.99, 0.30, 0.55)]),
            tone(1567.98, 0.60, 0.18, release=0.25)])), 0.75),
    }


def drone_hum() -> np.ndarray:
    count = RATE
    phase = 2.0 * math.pi * 160.0 * np.arange(count) / RATE
    hum = (0.55 * np.sin(phase) + 0.30 * np.sin(2.0 * phase) + 0.15 * np.sin(3.0 * phase))
    # 20 Hz blade beat, also a whole number of cycles in the loop.
    beat = 0.75 + 0.25 * np.sin(2.0 * math.pi * 20.0 * np.arange(count) / RATE)
    return normalise(0.6 * hum * beat)


def write_sounds() -> None:
    out = os.path.join(ROOT, "sounds")
    os.makedirs(out, exist_ok=True)
    for name, signal in cues().items():
        path = os.path.join(out, name + ".ogg")
        sf.write(path, normalise(signal).astype(np.float32), RATE, format="OGG", subtype="VORBIS")
        print("sound  ", os.path.relpath(path, ROOT), len(signal) / RATE)


def drone_controller_texture() -> None:
    os.makedirs(os.path.join(ROOT, "textures", "item"), exist_ok=True)
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    pixel = image.load()

    def fill(x0: int, y0: int, x1: int, y1: int, colour: tuple[int, int, int, int]) -> None:
        for y in range(y0, y1):
            for x in range(x0, x1):
                pixel[x, y] = colour

    body = (43, 47, 51, 255)
    edge = (24, 27, 30, 255)
    screen = (126, 200, 227, 255)
    screen_edge = (58, 120, 140, 255)
    stick = (200, 205, 210, 255)
    led = (228, 88, 72, 255)

    fill(2, 4, 14, 14, body)          # shell
    fill(2, 4, 14, 5, edge)           # top edge
    fill(5, 6, 11, 10, screen_edge)   # screen bezel
    fill(6, 7, 10, 9, screen)         # screen
    fill(4, 11, 7, 13, stick)         # left stick
    fill(9, 11, 12, 13, stick)        # right stick
    fill(12, 2, 13, 4, edge)          # antenna
    fill(12, 1, 13, 2, led)           # antenna tip
    fill(3, 12, 4, 13, edge)
    image.save(os.path.join(ROOT, "textures", "item", "drone_controller.png"))


def drone_texture() -> None:
    os.makedirs(os.path.join(ROOT, "textures", "entity"), exist_ok=True)
    image = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    pixel = image.load()

    def fill(x0: int, y0: int, x1: int, y1: int, colour: tuple[int, int, int, int]) -> None:
        for y in range(y0, y1):
            for x in range(x0, x1):
                pixel[x, y] = colour

    shell = (58, 63, 58, 255)
    shell_dark = (38, 42, 39, 255)
    shell_light = (86, 92, 84, 255)
    arm = (74, 78, 74, 255)
    blade = (26, 28, 27, 255)
    stripe = (196, 176, 96, 255)
    lens = (126, 200, 227, 255)

    # Body: 8x4x8 -> box UV occupies 32x12 at (0, 0).
    fill(0, 0, 32, 12, shell)
    fill(0, 0, 32, 3, shell_light)
    fill(0, 9, 32, 12, shell_dark)
    fill(14, 4, 18, 8, lens)          # forward camera lens
    fill(0, 3, 32, 4, shell_dark)     # panel line

    # Arms along X: 18x1x2 -> 40x3 at (0, 16).
    fill(0, 16, 40, 19, arm)
    fill(0, 16, 40, 17, shell_light)
    # Arms along Z: 2x1x18 -> 40x3 at (0, 24).
    fill(0, 24, 40, 27, arm)
    fill(0, 24, 40, 25, shell_light)

    # Rotors: 4x1x4 -> 16x5 at (40, 16), one cube per corner.
    fill(40, 16, 56, 21, blade)
    fill(40, 18, 56, 19, stripe)
    image.save(os.path.join(ROOT, "textures", "entity", "drone.png"))


def main() -> None:
    write_sounds()
    drone_controller_texture()
    drone_texture()
    print("texture textures/item/drone_controller.png 16x16")
    print("texture textures/entity/drone.png 64x64")


if __name__ == "__main__":
    main()
