#!/usr/bin/env python3
"""Cross-checks the Java registry against the shipped resource tree.

Every id the mod registers must have its resource, and every resource must be
registered, so a typo in a sound id or a forgotten texture fails here instead of
showing up as a silent client warning.

    python3 tools/check_assets.py

Exit status is 0 only when every check passes.
"""

from __future__ import annotations

import json
import os
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RESOURCES = os.path.join(ROOT, "src", "main", "resources")
ASSETS = os.path.join(RESOURCES, "assets", "tacticalmc")
REGISTRY = os.path.join(ROOT, "src", "main", "java", "com", "tacticalmc", "registry",
                        "ModRegistries.java")

FAILURES = 0


def check(label: str, condition: bool) -> None:
    global FAILURES
    print(("PASS " if condition else "FAIL ") + label)
    if not condition:
        FAILURES += 1


def read_registry() -> tuple[list[str], list[str], list[str]]:
    source = open(REGISTRY, encoding="utf-8").read()
    sounds = re.findall(r"sound\(\"([a-z0-9_]+)\"\)", source)
    particles = re.findall(r"particle\(\"([a-z0-9_]+)\"\)", source)
    # music_1..8 are filled by the resource pack built from the GitHub folder, so
    # they ship no files of their own; everything else must have audio here.
    local = [name for name in sounds if not name.startswith("music_")]
    music = [name for name in sounds if name.startswith("music_")]
    return local, particles, music


def main() -> int:
    sounds, particles, music = read_registry()
    check("twelve local sounds registered", len(sounds) == 12)
    check("three particles registered", len(particles) == 3)
    check("eight streamed music slots registered", music == [f"music_{index}" for index in range(1, 9)])

    definitions = json.load(open(os.path.join(ASSETS, "sounds.json"), encoding="utf-8"))
    lang = json.load(open(os.path.join(ASSETS, "lang", "en_us.json"), encoding="utf-8"))
    check("sounds.json has an entry per registered sound",
          sorted(definitions) == sorted(sounds))
    for name in sounds:
        entry = definitions.get(name, {})
        check(f"{name}: file exists",
              os.path.isfile(os.path.join(ASSETS, "sounds", name + ".ogg")))
        check(f"{name}: points at its own file",
              entry.get("sounds") == [f"tacticalmc:{name}"])
        subtitle = entry.get("subtitle", "")
        check(f"{name}: subtitle is translated", subtitle in lang)
    check("no ogg without a registered sound",
          sorted(os.path.splitext(name)[0]
                 for name in os.listdir(os.path.join(ASSETS, "sounds"))) == sorted(sounds))

    for name in particles:
        path = os.path.join(ASSETS, "particles", name + ".json")
        check(f"particle {name}: definition exists", os.path.isfile(path))
        if os.path.isfile(path):
            check(f"particle {name}: names sprites",
                  len(json.load(open(path, encoding="utf-8")).get("textures", [])) > 0)
    check("no particle definition without a registered type",
          sorted(os.path.splitext(name)[0]
                 for name in os.listdir(os.path.join(ASSETS, "particles"))) == sorted(particles))

    for key in ("entity.tacticalmc.hostage", "key.tacticalmc.drone",
                "key.categories.tacticalmc"):
        check(f"lang has {key}", key in lang)

    print("ASSETS OK" if FAILURES == 0 else f"ASSETS FAILED: {FAILURES}")
    return 0 if FAILURES == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
