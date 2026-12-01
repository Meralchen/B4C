# 15 - The modpack

The client pack is built from `modpack/pins.json` by `tools/build_modpack.py`.
It ships two flavors of the same thing:

| Artifact | Import into |
|---|---|
| `dist/fpscraft-1.0.0.mrpack` | Modrinth App, Prism Launcher, ATLauncher (`Add instance -> Import`) |
| `dist/fpscraft-1.0.0-modpack-prism.zip` | Prism / MultiMC (`Add instance -> Import from zip`), all jars inside |

Both are 1.20.1 + Fabric Loader 0.16.14. Import, press play, then `/fpscraft join`.

## What is in it

| Mod | Version | Why |
|---|---|---|
| FPS Craft | 1.0.0 | the gamemode (bundled) |
| MrCrayfish's Gun Mod (Fabric port) | 1.4.20 | guns, magazines, scopes, rockets - the loadout screen and damage bridge use it when present (bundled) |
| Framework | 0.8.0 | CGM's hard dependency, pinned exactly by the port's `fabric.mod.json` |
| ForgeConfigAPIPort | 8.0.3 | second hard dependency of the port; CGM will not load without it |
| Fabric API | 0.92.12+1.20.1 | events, networking, rendering |
| EMC's Ragdolls | 1.0.2 | corpses collapse into ragdolls, as in the footage |

Every downloaded mod is pinned by **Modrinth version id** in `modpack/pins.json`;
the script resolves the real CDN URL, size and hashes at build time and re-checks
the SHA-512 against Modrinth's metadata before writing the index. Nothing is
hand-copied, so a rebuild either reproduces the same pack or fails loudly.

## Why two mods are bundled instead of downloaded

The Modrinth pack format can only list files that have a download URL.

* **CGM** has no published 1.20.1 Fabric jar anywhere - not on GitHub releases, not
  on Modrinth, not on CurseForge (the CurseForge "Unofficial" project is
  Forge/NeoForge only). It is built from source (`docs/14`) and placed in
  `overrides/mods/`.
* **FPS Craft** is this project's own jar.

If the CGM jar is absent, the script still produces a valid pack and warns; FPS
Craft then runs its own fallback gunplay instead of CGM weapons.

## Optional extras (not in the default profile)

Listed in `pins.json` with their Modrinth ids, for anyone who wants to match the
footage more closely:

| Mod | Note |
|---|---|
| Physics Mod 3.0.20 | block/cloth physics and its own ragdolls; heavy and changes arena physics, so it is off by default |
| Xaero's Minimap | map overlay and waypoints |
| Health Indicators 2.5.7 | floating health bars; needs Cloth Config + Mod Menu |

Do **not** install `playerAnimator` expecting ragdolls - it is an animation
library, and its author has marked it unmaintained.

## Building it

```
cd mod && ./gradlew build          # the mod jar the pack embeds
python3 tools/build_modpack.py     # dist/*.mrpack and dist/*-modpack-prism.zip
python3 tools/build_modpack.py --cgm /path/to/cgm.jar   # with a CGM jar you built
```

The first run downloads into `/tmp/fpscraft-modpack-cache`; later runs reuse it.
`modpack/libs/` holds the CGM jar and is gitignored - it is a third-party,
all-rights-reserved build and is never committed.

## What is not verified

The pack has not been launched in this environment - there is no GPU or display
here, so "imports and reaches the main menu" is untested. The mods are pinned to
their real 1.20.1 Fabric files with verified hashes, and CGM's own dependencies
(Framework 0.8.0, ForgeConfigAPIPort 8.0.3) match the port's manifest exactly,
which is the part that most often goes wrong with this port.
