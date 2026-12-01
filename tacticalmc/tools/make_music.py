#!/usr/bin/env python3
"""Writes the background music the client streams from the repository.

The tracks live beside the maps, in the repository's `music/` folder, and the
mod downloads them at runtime into a generated resource pack. They are generated
rather than licensed, so the repository stays self-contained; replace them with
real recordings by dropping `.ogg` files into `music/` instead.

    python3 tools/make_music.py

Requirements: numpy and soundfile (libsndfile with OGG/Vorbis). 44.1 kHz mono.
Both tracks are exact whole-second loops with every oscillator frequency a whole
number of cycles per loop, so looping them produces no click at the seam.
"""

from __future__ import annotations

import math
import os

import numpy as np
import soundfile as sf

RATE = 44100
ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
MUSIC = os.path.join(ROOT, "music")


def quantised(freq: float, loop_seconds: float) -> float:
    """The nearest frequency with a whole number of cycles in the loop."""
    cycles = max(1, round(freq * loop_seconds))
    return cycles / loop_seconds


def pad(freqs: list[float], seconds: float, amplitude: float, beat: float = 0.0) -> np.ndarray:
    count = int(RATE * seconds)
    time = np.arange(count) / RATE
    wave = np.zeros(count)
    for index, freq in enumerate(freqs):
        exact = quantised(freq, seconds)
        wave += (1.0 / (index + 1)) * np.sin(2.0 * math.pi * exact * time)
    wave /= sum(1.0 / (index + 1) for index in range(len(freqs)))
    if beat > 0.0:
        wave *= 0.7 + 0.3 * np.sin(2.0 * math.pi * quantised(beat, seconds) * time)
    return amplitude * wave


def pulse(freq: float, seconds: float, amplitude: float, period: float) -> np.ndarray:
    """A sub-bass throb: one sine, ducked once per period."""
    count = int(RATE * seconds)
    time = np.arange(count) / RATE
    exact = quantised(freq, seconds)
    wave = np.sin(2.0 * math.pi * exact * time)
    cycle = np.mod(time, period) / period
    envelope = np.exp(-6.0 * cycle)
    return amplitude * wave * envelope


def mix(parts: list[np.ndarray]) -> np.ndarray:
    length = max(len(part) for part in parts)
    out = np.zeros(length)
    for part in parts:
        out[: len(part)] += part
    return out


def normalise(signal: np.ndarray, peak: float) -> np.ndarray:
    highest = float(np.max(np.abs(signal)))
    return signal if highest < 1.0e-9 else np.clip(signal * (peak / highest), -1.0, 1.0)


def menu() -> tuple[str, np.ndarray]:
    """Twenty-four seconds of slow D minor: menu and match intro."""
    seconds = 24.0
    track = mix([
        pad([146.83, 174.61, 220.00], seconds, 0.55),          # D3 F3 A3
        pad([293.66, 349.23], seconds, 0.18, beat=1.0 / 6.0),  # D4 F4, breathing every 6 s
        pulse(73.42, seconds, 0.45, period=2.0),               # D2 throb, 12 cycles
    ])
    return "menu-01.ogg", normalise(track, 0.32)


def round_music() -> tuple[str, np.ndarray]:
    """Eighteen seconds of tension on A: the loadout clock."""
    seconds = 18.0
    track = mix([
        pad([110.00, 130.81, 164.81], seconds, 0.5),           # A2 C3 E3
        pulse(55.00, seconds, 0.55, period=1.5),               # A1, 12 cycles
        pad([440.00, 523.25], seconds, 0.12, beat=1.0 / 3.0),  # A4 C5 shimmer
    ])
    return "round-01.ogg", normalise(track, 0.30)


def main() -> None:
    os.makedirs(MUSIC, exist_ok=True)
    for name, signal in (menu(), round_music()):
        path = os.path.join(MUSIC, name)
        sf.write(path, signal.astype(np.float32), RATE, format="OGG", subtype="VORBIS")
        print(f"music   {name}  {len(signal) / RATE:.0f}s")


if __name__ == "__main__":
    main()
