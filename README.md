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
modpack/          the pack: committed mod jars + pins for the rest
dist/             release archives (built by tools/build_modpack.py)
```

## Downloads

Every release on the [Releases](../../releases) page is built by GitHub Actions
and already contains the mods - no launcher downloads.

| Asset | Use |
|---|---|
| `fpscraft-1.0.0-modpack.zip` | Prism/MultiMC instance: `Add instance -> Import from zip`. Client mods inside. |
| `fpscraft-1.0.0-server.zip` | Dedicated server: all server mods, `start.sh`/`start.bat`, tuned `server.properties`. |
| `fpscraft-1.0.0.mrpack` | Modrinth App / Prism / ATLauncher import. |
| `fpscraft-1.0.0.jar` | The gamemode mod on its own. |
| `mods.json` / `SHA256SUMS.txt` | Mod manifest with hashes, and checksums for every asset. |

The pack is 1.20.1 + Fabric Loader 0.16.14, needs **Java 21**, and holds **39
mods**: 36 in the client archive, 33 in the server archive. The mod jars are committed in
`modpack/mods/`; `modpack/pins.json` only adds the four that are not (Noisium,
C2ME, ServerCore, Async Locator). `tools/build_modpack.py` reads each jar's
`fabric.mod.json` to split client and server, so Sodium, Iris and the other
renderers never end up on a server.

The server side ships **C2ME** (chunk generation, loading and serialisation
across all CPU cores) together with ServerCore, Async Locator, Lithium,
FerriteCore, Krypton, ModernFix and Noisium, and `start.sh` runs Aikar's G1GC
flags. Details in `docs/15-MODPACK.md`.

MrCrayfish's Gun Mod 1.4.20 (GPL-3.0) **is included**, so the weapons the footage
shows - scopes, magazines, ammo counters - work out of the box. It stays a soft
dependency: if you remove it, FPS Craft falls back to its built-in hitscan guns.

## Quick start

**Java 21 is required** - the mod is compiled for it, so a stock Prism Java 17
runtime refuses to launch. Point `JAVA_HOME` at a JDK 21 for the server and pick
a Java 21 runtime for the instance.

1. **Server** - unzip `fpscraft-1.0.0-server.zip`, read `eula.txt` and set
   `eula=true`, then `MEM=8G ./start.sh` (or `start.bat`). The script checks
   your Java version and stops with a readable message if it is older than 21.
   Wait for `Done (Xs)!`.
2. **Client** - import `fpscraft-1.0.0-modpack.zip` into Prism Launcher /
   MultiMC (`Add instance -> Import from zip`), set the instance to a Java 21
   runtime, and launch.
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
python3 tools/build_modpack.py       # dist/: client zip, server zip, mrpack, mods.json
python3 tools/smoke_server.py dist/fpscraft-1.0.0-server.zip   # boot gate
git tag v1.0.0 && git push origin v1.0.0                       # Actions publishes the release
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
