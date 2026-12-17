#!/usr/bin/env python3
"""Rebuild the client screenshots and compare them with the reference frames.

Usage:
    tools/capture-and-check.sh            # staged run (default)
    tools/capture-and-check.sh --live     # real match, needs a running server

The checks are dependency-free: PNGs are decoded with zlib, so the script runs
on the bare cloud VM. Side-by-side sheets are made when ffmpeg or Pillow is
present, and skipped with a note when neither is.
"""
import os
import struct
import subprocess
import sys
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SHOTS = os.path.join(ROOT, "docs", "screenshots")
FRAMES = os.path.join(ROOT, "docs", "reference", "video-frames")
SHEETS = os.path.join(SHOTS, "compare")

# screenshot -> (reference frame, what it shows)
PAIRS = {
    "01-title-screen": ("f0001.jpg", "title screen"),
    "02-lobby": ("f0001.jpg", "lobby"),
    "03-match-found": ("f0001.jpg", "match found"),
    "04-loadout": ("f0002.jpg", "loadout"),
    "05-hud": ("f0005.jpg", "in-match HUD"),
    "06-killcam": ("f0006.jpg", "killcam"),
    "07-round-end": ("f0030.jpg", "round end card"),
    "08-final-kill": ("f0031.jpg", "final kill banner"),
    "09-victory-stage": ("f0108.jpg", "winners stage"),
    "10-career": ("f0001.jpg", "career panel with real rounds"),
}
LIVE_PAIRS = {
    "04b-loadout-live": ("f0002.jpg", "loadout (real match)"),
    "05b-hud-live": ("f0005.jpg", "HUD (real match)"),
    "06b-killcam-live": ("f0006.jpg", "killcam (real match)"),
    "07b-round-end-live": ("f0030.jpg", "round end (real match)"),
    "08b-final-kill-live": ("f0031.jpg", "final kill (real match)"),
    "09b-victory-live": ("f0108.jpg", "winners stage (real match)"),
}
MIN_BYTES = 40_000


def png_size(path):
    with open(path, "rb") as handle:
        head = handle.read(24)
    if head[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    return struct.unpack(">II", head[16:24])


def decode_png(path):
    """Decode an 8-bit RGB/RGBA non-interlaced PNG; returns (w, h, rows)."""
    data = open(path, "rb").read()
    pos = 8
    width = height = depth = colour = None
    idat = bytearray()
    while pos < len(data):
        length, kind = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if kind == b"IHDR":
            width, height, depth, colour = struct.unpack(">IIBB", body[:10])
        elif kind == b"IDAT":
            idat += body
        elif kind == b"IEND":
            break
    channels = {0: 1, 2: 3, 4: 2, 6: 4}.get(colour)
    if depth != 8 or channels is None:
        return None
    raw = zlib.decompress(bytes(idat))
    stride = width * channels
    rows = []
    previous = bytearray(stride)
    offset = 0
    for _ in range(height):
        filter_type = raw[offset]
        offset += 1
        line = bytearray(raw[offset:offset + stride])
        offset += stride
        for index in range(stride):
            left = line[index - channels] if index >= channels else 0
            up = previous[index]
            corner = previous[index - channels] if index >= channels else 0
            if filter_type == 1:
                line[index] = (line[index] + left) & 0xFF
            elif filter_type == 2:
                line[index] = (line[index] + up) & 0xFF
            elif filter_type == 3:
                line[index] = (line[index] + ((left + up) >> 1)) & 0xFF
            elif filter_type == 4:
                estimate = left + up - corner
                pa, pb, pc = abs(estimate - left), abs(estimate - up), abs(estimate - corner)
                nearest = left if pa <= pb and pa <= pc else (up if pb <= pc else corner)
                line[index] = (line[index] + nearest) & 0xFF
        rows.append(bytes(line))
        previous = line
    return width, height, channels, rows


def variance(path):
    """Grey-level variance over a sample of the frame; a blank frame is near 0."""
    decoded = decode_png(path)
    if decoded is None:
        return None
    width, height, channels, rows = decoded
    values = []
    for y in range(0, height, 7):
        row = rows[y]
        for x in range(0, width, 7):
            base = x * channels
            values.append((row[base] + row[base + 1] + row[base + 2]) / 3.0
                          if channels >= 3 else row[base])
    if not values:
        return None
    mean = sum(values) / len(values)
    return sum((value - mean) ** 2 for value in values) / len(values)


def sheet(name, frame):
    """Side-by-side sheet, sized 2 x 640 x 360; needs ffmpeg or Pillow."""
    shot = os.path.join(SHOTS, name + ".png")
    ref = os.path.join(FRAMES, frame)
    if not (os.path.exists(shot) and os.path.exists(ref)):
        return None
    os.makedirs(SHEETS, exist_ok=True)
    out = os.path.join(SHEETS, name + "-vs-" + frame.replace(".jpg", ".png"))
    if subprocess.run(["which", "ffmpeg"], capture_output=True).returncode == 0:
        subprocess.run(
            ["ffmpeg", "-v", "error", "-y", "-i", shot, "-i", ref,
             "-filter_complex", "[0:v]scale=640:360[a];[1:v]scale=640:360[b];[a][b]hstack",
             out], check=True)
        return out
    try:
        from PIL import Image
    except ImportError:
        return None
    with Image.open(shot) as left, Image.open(ref) as right:
        canvas = Image.new("RGB", (1280, 360))
        canvas.paste(left.convert("RGB").resize((640, 360)), (0, 0))
        canvas.paste(right.convert("RGB").resize((640, 360)), (640, 0))
        canvas.save(out)
    return out


def check_1920():
    """The desktop run: same surfaces, 1920x1080 at GUI scale 2."""
    folder = os.path.join(SHOTS, "1920")
    if not os.path.isdir(folder):
        return []
    rows = []
    failures = []
    for name in sorted(os.listdir(folder)):
        if not name.endswith(".png"):
            continue
        path = os.path.join(folder, name)
        size = png_size(path)
        if size != (1920, 1080):
            failures.append(f"1920/{name}: size {size}, expected (1920, 1080)")
        spread = variance(path)
        if spread is not None and spread < 20:
            failures.append(f"1920/{name}: nearly blank (variance {spread:.1f})")
        rows.append((f"1920/{name[:-4]}", "desktop run", "-", size, spread, None))
    return rows, failures


def main():
    live = "--live" in sys.argv
    pairs = dict(PAIRS)
    if live:
        pairs.update(LIVE_PAIRS)
    failures = []
    rows = []
    for name, (frame, label) in pairs.items():
        shot = os.path.join(SHOTS, name + ".png")
        if not os.path.exists(shot):
            failures.append(f"{name}: missing")
            continue
        size = png_size(shot)
        if size != (1280, 720):
            failures.append(f"{name}: size {size}, expected (1280, 720)")
        if os.path.getsize(shot) < MIN_BYTES:
            failures.append(f"{name}: file too small ({os.path.getsize(shot)} bytes)")
        spread = variance(shot)
        if spread is not None and spread < 20:
            failures.append(f"{name}: nearly blank (variance {spread:.1f})")
        rows.append((name, label, frame, size, spread, sheet(name, frame)))
    print(f"{'screenshot':22} {'shows':25} {'frame':10} {'size':10} variance")
    for name, label, frame, size, spread, _ in rows:
        print(f"{name:22} {label:25} {frame:10} {str(size):10} "
              f"{'n/a' if spread is None else f'{spread:.1f}'}")
    desktop = check_1920()
    if desktop:
        rows.extend(desktop[0])
        failures.extend(desktop[1])
    made = [row[5] for row in rows if row[5]]
    if made:
        print(f"\nside-by-side sheets: {SHEETS} ({len(made)} files)")
    else:
        print("\nno side-by-side sheets: install ffmpeg or Pillow")
    if failures:
        print("\nFAIL")
        for line in failures:
            print("  " + line)
        return 1
    print(f"\nOK: {len(rows)} screenshots match the expected size and are not blank")
    return 0


if __name__ == "__main__":
    sys.exit(main())
