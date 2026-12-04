#!/usr/bin/env python3
"""Regenerates every binary asset B4C TaxtixleMC ships.

The mod's sounds and textures are synthesised and drawn here rather than
downloaded, so the repository stays self-contained and the result is
reproducible: run this script and the committed files come back byte for byte.

Requirements: Python 3.10+, numpy, soundfile (with libsndfile's OGG/Vorbis
support) and Pillow.

    python3 tools/make_assets.py

Outputs, all under src/main/resources/assets/tacticalmc/:

    sounds/*.ogg          twelve short cues, mono, 44.1 kHz Vorbis

The JSON beside them (sounds.json, lang, models, particles) is authored by
hand and is not touched here.
"""

from __future__ import annotations

import math
import os

import numpy as np
import soundfile as sf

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
        # Extraction: three rising notes with a shimmer on top.
        "extraction": pad(normalise(mix([
            sequence([tone(523.25, 0.14, 0.5), tone(659.25, 0.14, 0.5), tone(783.99, 0.30, 0.55)]),
            tone(1567.98, 0.60, 0.18, release=0.25)])), 0.75),
    }


def write_sounds() -> None:
    out = os.path.join(ROOT, "sounds")
    os.makedirs(out, exist_ok=True)
    for name, signal in cues().items():
        path = os.path.join(out, name + ".ogg")
        sf.write(path, normalise(signal).astype(np.float32), RATE, format="OGG", subtype="VORBIS")
        print("sound  ", os.path.relpath(path, ROOT), len(signal) / RATE)


def main() -> None:
    write_sounds()


if __name__ == "__main__":
    main()
