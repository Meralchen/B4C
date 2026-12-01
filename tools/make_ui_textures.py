#!/usr/bin/env python3
"""Cut the menu art straight out of the reference footage.

The menus in the video sit on a defocused world render. The lobby backdrop is
the menu frame's own visible centre, blown up to fill the screen: the panels
cover the rest, so nothing has to be invented. The loadout frame has no clean
area of its own, so it uses the CHALET world frame the menu is rendered over,
defocused to match. Nothing here is drawn: no gradients, no blocky art.

The Quick Match card and the Subway new-map card are cropped pixel for pixel,
their captions included, so the menus show the footage's own artwork.

    python3 tools/make_ui_textures.py

Inputs   docs/reference/frames/ref-05-lobby.png        menu frame + lobby backdrop
         docs/reference/frames/ref-00-loadout.png      menu frame + loadout backdrop
         docs/reference/frames/ref-10-house-map.png    night map, fills the lobby
         docs/reference/frames/ref-07-chalet-intro.png day map, fills the loadout
Outputs  mod/src/main/resources/assets/fpscraft/textures/gui/lobby_bg.png   1280x720
         mod/src/main/resources/assets/fpscraft/textures/gui/loadout_bg.png 1280x720
         mod/src/main/resources/assets/fpscraft/textures/gui/quickmatch.png 495x165
         mod/src/main/resources/assets/fpscraft/textures/gui/subway.png     500x265
"""
from pathlib import Path

from PIL import Image, ImageEnhance, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
FRAMES = ROOT / "docs" / "reference" / "frames"
OUT = ROOT / "mod" / "src" / "main" / "resources" / "assets" / "fpscraft" / "textures" / "gui"

# # The backdrops are defocused, so they are resolved on a coarse grid first.
FILL_W, FILL_H = 240, 135


def row_profile(frame, rows, box, half=150):
    """Mean colour of each row of a clean vertical strip of the menu frame."""
    strip = frame.crop(box)
    profile = []
    for y in range(strip.height):
        r = g = b = 0
        for x in range(strip.width):
            p = strip.getpixel((x, y))
            r += p[0]
            g += p[1]
            b += p[2]
        profile.append((r / strip.width, g / strip.width, b / strip.width))
    smooth = []
    for i in range(len(profile)):
        lo, hi = max(0, i - half), min(len(profile), i + half + 1)
        smooth.append(tuple(sum(profile[j][c] for j in range(lo, hi)) / (hi - lo) for c in range(3)))
    return [smooth[min(len(smooth) - 1, round(i * (len(smooth) - 1) / (rows - 1)))] for i in range(rows)]


def grade(img, profile):
    """Match each row's brightness to the menu frame's own backdrop."""
    px = img.load()
    w, h = img.size
    for y in range(h):
        r = g = b = n = 0
        for x in range(0, w, 4):
            p = px[x, y]
            r += p[0]
            g += p[1]
            b += p[2]
            n += 1
        gains = [min(1.9, max(0.3, target / max(1.0, mean)))
                 for target, mean in zip(profile[y], (r / n, g / n, b / n))]
        for x in range(w):
            p = px[x, y]
            px[x, y] = (min(255, round(p[0] * gains[0])),
                        min(255, round(p[1] * gains[1])),
                        min(255, round(p[2] * gains[2])))
    return img


def save_backdrop(img, name):
    path = OUT / name
    img.save(path, optimize=True)
    print(f"{path.relative_to(ROOT)}  {img.size[0]}x{img.size[1]}  {path.stat().st_size} B")


def lobby_backdrop(frame):
    """The lounge's own backdrop: its one clean column, scaled to fill 16:9."""
    frame = frame.copy()
    # the mouse cursor was pointing at the middle of the clean column
    box = (1070, 515, 1130, 580)
    spot = frame.crop(box)
    for _ in range(3):
        spot = spot.filter(ImageFilter.MedianFilter(9))
    frame.paste(spot, box[:2])
    clean = frame.crop((620, 236, 1320, 996))
    scale = 1280 / clean.width
    big = clean.resize((1280, round(clean.height * scale)), Image.LANCZOS)
    top = (big.height - 720) // 2
    return big.crop((0, top, 1280, top + 720)).filter(ImageFilter.GaussianBlur(2))


def loadout_backdrop(frame):
    """The chalet world frame the loadout is drawn over, defocused."""
    frame = frame.crop((380, 0, 1920, 1080))  # slide the chalet off to one side
    small = frame.resize((FILL_W, FILL_H), Image.BOX)
    # erasing the burnt-in captions on a coarse grid keeps the sky and ridge line
    clean = small.filter(ImageFilter.MedianFilter(31)).filter(ImageFilter.GaussianBlur(5))
    return clean.resize((1280, 720), Image.LANCZOS).filter(ImageFilter.GaussianBlur(9))


def card(frame, box, name):
    img = frame.crop(box)
    path = OUT / name
    img.save(path, optimize=True)
    print(f"{path.relative_to(ROOT)}  {img.size[0]}x{img.size[1]}  {path.stat().st_size} B")


def load(name):
    return Image.open(FRAMES / name).convert("RGB")


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    lobby = load("ref-05-lobby.png")
    loadout = load("ref-00-loadout.png")
    chalet = load("ref-07-chalet-intro.png")

    # the lobby art is the menu frame's own pixels, so it needs no grading
    loadout_columns = row_profile(loadout, 720, (618, 0, 629, 1080))
    save_backdrop(lobby_backdrop(lobby), "lobby_bg.png")
    loadout_bg = grade(loadout_backdrop(chalet), loadout_columns)
    loadout_bg = ImageEnhance.Brightness(loadout_bg).enhance(1.15)
    loadout_bg = ImageEnhance.Contrast(loadout_bg).enhance(1.12)
    save_backdrop(loadout_bg, "loadout_bg.png")
    card(lobby, (100, 305, 595, 470), "quickmatch.png")
    card(lobby, (1350, 675, 1850, 940), "subway.png")


if __name__ == "__main__":
    main()
