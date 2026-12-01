# FPS Craft 1.0.0

A complete, playable 6v6 hostage-rescue FPS gamemode for **Minecraft 1.20.1 /
Fabric**, built as a single mod with a ready-to-run server pack and a Prism
client pack. Hits, damage, scores, timers, the hostage and the round state are
all decided by the server; the client only renders the HUD and sends input.

```
server/           Fabric server pack (mod + Fabric API + launch scripts)
client/           Prism/MultiMC client pack (mod + Fabric API)
mod/              the mod source (src/main + src/client, Gradle wrapper)
tools/            asset generator, launcher, release builder, capture docs
docs/             spec, decisions, HUD spec, test plan, screenshot comparison
evidence/         live captures at 1280x720 and 1920x1080, logs, hashes
dist/             release archives (built by tools/build_release.py)
```

## Modpack

`dist/fpscraft-1.0.0.mrpack` (Modrinth/Prism/ATLauncher) and
`dist/fpscraft-1.0.0-modpack-prism.zip` are built by `tools/build_modpack.py` from
`modpack/pins.json`: 1.20.1, Fabric Loader 0.16.14, Fabric API, Framework 0.8.0,
ForgeConfigAPIPort 8.0.3, EMC's Ragdolls, plus this mod and the CGM Fabric port
bundled in `overrides/`. See `docs/15-MODPACK.md`.

## Quick start

1. **Server** - unzip `dist/fpscraft-server-1.0.0.zip`, accept `eula.txt`, run
   `start.sh` (or `start.bat`). Wait for `Done (Xs)!`.
2. **Client** - import `dist/fpscraft-client-1.0.0-prism.zip` into Prism
   Launcher / MultiMC, or copy `client/mods/*.jar` into any Fabric 1.20.1
   profile with Fabric Loader 0.16.14.
3. Join `127.0.0.1`. The custom main menu opens; **Quick Match** queues you.
4. In the server console or as an operator, `/fps solo` fills the 12 seats with
   bots and starts the match, or `/fps start` waits for real players.

Controls: right mouse fires (hold for automatic), shift aims, R reloads, G
deploys the drone, TAB holds the scoreboard, 1-5 picks a class in the loadout.

## What is implemented

* 6v6, best of three, 3:00 rounds, no respawn, hostage rescue on a procedural
  Chalet: 44x28 snow yard, glass perimeter, oak hostage cabin, spawn pads,
  extraction pad, podium.
* Five classes, seven hitscan weapons with exact damage/RPM/spread/reload/
  headshot multipliers, frag and stun grenades, barricade planks.
* Server-authoritative raycasts (block ray first, entity second), kill feed,
  KDA/score/ping TAB board, killstreak drone (+50), killcam, spectator on join.
* Full custom UI: main menu, queue card, match-found countdown, map intro with
  squad portraits, loadout screen with a 3D operator, live HUD, TAB board,
  round result, victory/defeat and the podium celebration with an orbit camera.
* Everything on a 1280x720 virtual canvas scaled by framebuffer fractions, so
  the same layout holds at 1920x1080.

## Evidence

Real captures from the client and server on this machine (not mock-ups):

* `evidence/contact-sheet-1280.png` - all eleven 1280x720 frames, including
  match end.
* `evidence/contact-sheet-1920.png` - the same eleven at 1920x1080.
* `evidence/comparisons/` - 1280 vs 1920 side-by-sides.
* `evidence/logs/` - harness logs with the phase and phase tick of every frame,
  plus the server boot log.
* `evidence/SHA256SUMS` - hashes of every evidence PNG.

Both capture clients exited with status **0**, and a separate natural-round run
(no admin round hook) ended on its own clock with `TIME EXPIRED 0-1`. See
`docs/10-SCREENSHOT-COMPARISON.md` for the frame-by-frame table and
`docs/12-TEST-PLAN-AND-RESULTS.md` for what was and was not tested.

## Build and release

```bash
cd mod && JAVA_HOME=/path/to/jdk21 ./gradlew --no-daemon build
python3 tools/build_release.py       # clean rebuild, archives, hashes
```

`dist/` is a gitignored build output; the script recreates both archives and
re-verifies the embedded jar. Hashes and sizes: `docs/13-RELEASE.md`.
Build/run details:
`docs/11-BUILD-AND-RUN.md`. Automated screenshot harness:
`tools/capture/README.md`.

## Known limitations

* **The reference video could not be downloaded** from this network (YouTube
  bot gate on every client). No frame is compared against the video; HUD pixel
  offsets are derived from the written brief and labelled as such. See
  `docs/02-VIDEO-STUDY.md` for the protocol to finish the comparison.
* Friendly fire, dead-shooter rejection, fake-hit rejection, mid-round spectate
  and a full best-of-three are implemented but were **not** exercised by an
  automated test in this pass; the manual protocol is in
  `docs/12-TEST-PLAN-AND-RESULTS.md`.
* `04c-squad-behind` is an arena establishing shot; the bots are outside that
  camera angle.
* Bots are deliberately passive: they fill seats, hold pads and can carry or
  extract the hostage, but they do not hunt or shoot. `/fps solo` is therefore a
  practice mode; contested 6v6 rounds need human players.
* The screenshots were rendered by Mesa llvmpipe (no GPU) at ~3-8 fps; that is
  sufficient for HUD evidence but is not a performance measurement.

## Docs

| File | Contents |
|---|---|
| `docs/01-GAME-SPEC.md` | rules, state machine, weapons, classes, arena |
| `docs/02-VIDEO-STUDY.md` | video attempt log + re-runnable measurement protocol |
| `docs/04-HUD-AND-UI-SPEC.md` | every HUD coordinate, source-labelled |
| `docs/07-ARENAS.md` | authored arena JSON format |
| `docs/10-SCREENSHOT-COMPARISON.md` | captured frames vs brief, 1280 vs 1920 |
| `docs/11-BUILD-AND-RUN.md` | toolchain, server/client setup, capture flags |
| `docs/12-TEST-PLAN-AND-RESULTS.md` | checks run, gaps, manual protocol |
| `docs/13-RELEASE.md` | current artifact hashes and sizes |
| `docs/DECISIONS.md` | every default chosen, with the reason |

## Optional mods (recommended set)

The gamemode runs on Fabric API alone, but the footage it recreates is built on
[MrCrayfish's Gun Mod](https://github.com/FrostLeafKEE/MrCrayfishGunMod-Fabric-1.20.1)
(Fabric port). Install `cgm` plus `framework` and `forgeconfigapiport` on the
server and every client to get the constructed loadouts (Rifle + Long Scope =
Sniper Rifle) and CGM bullet scoring; without them the built-in hitscan guns are
used and everything else behaves the same. See `docs/14-MODS-AND-CGM.md` for the
pinned versions, the build steps (no ready-made jar exists) and the optional
waypoint, ragdoll and WorldEdit companions.
