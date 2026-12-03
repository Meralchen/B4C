# B4C TaxtixleMC — operator runbook

A 6v6 tactical hostage-rescue FPS for **Fabric 1.20.1**: a hybrid lobby queue
(HTTP/WebSocket coordinator in front of one Minecraft server), terminal-style
custom loading screens and HUD, a CGM weapon integration, killstreaks (UAV,
drone, airstrike), a best-of-three round loop with hostage extraction, a
killcam and a podium.

This file is everything an operator needs: build it, install it, configure it,
run a match and check the result. Every implementation detail and the exact
verification performed per task live in [`../docs/12-TEST-PLAN-AND-RESULTS.md`](../docs/12-TEST-PLAN-AND-RESULTS.md).

## 1. Requirements

| Piece | Version | Notes |
|---|---|---|
| Minecraft | 1.20.1 | Fabric, Yarn `1.20.1+build.10` |
| Fabric Loader | ≥ 0.16.14 | declared in `fabric.mod.json` |
| Fabric API | 0.92.x for 1.20.1 | required |
| Java to **run** | 17 or newer | the jar is compiled with `--release 17` |
| Java to **build** | **21** | Loom 1.11.8, and the prebuilt CGM jar it loads |
| MrCrayfish's Gun Mod (CGM fork, 1.4.20) | optional | see §2 |
| Gradle | the committed wrapper | do not install globally |

The Fabric mod id stays `tacticalmc` (the display name is B4C TaxtixleMC) and
the command namespace is `/b4c` (with `/fps` kept as a legacy alias), so existing worlds and configs keep working.
`fabric.mod.json` declares CGM only as `suggests`: without it the match still runs, weapons fall back to vanilla items,
and the crossed-out CGM parts of the loadout are skipped. Nothing in the mod is
compiled against CGM classes — items are resolved through `Registries.ITEM` and
their NBT.

## 2. Build

```bash
cd tacticalmc
export JAVA_HOME=/path/to/jdk-21
./gradlew clean build --no-daemon
```

Output: `build/libs/b4c-taxtixlemc2-<version>.jar` (sources jar alongside it), where
`<version>` is `mod_version` in `gradle.properties`.

The build is split-environment: `src/main` is common plus server,
`src/client` is client-only code (screens, overlays, mixins, renderers). The
client classes are shaded into the same jar and only load on a client because
`TacticalClient` is listed under the `client` entrypoint.

For development only, `libs/*.jar` holds the CGM fork as `modRuntimeOnly`: the
dev client gets it, and the release jar does not embed or require it.

## 3. Install on a server

1. Install Fabric Loader 0.16.14+ for 1.20.1 (`fabric-server-launch.jar`).
2. Put in `mods/`:
   - `b4c-taxtixlemc2-<version>.jar`
   - `fabric-api-0.92.12+1.20.1.jar`
   - `cgm-fabric-1.20.1-1.4.20.jar` (the fork) for real weapons, plus its
     `framework-0.8.0.jar` and `forgeconfigapiport-8.0.3.jar`

   The release's `b4c-taxtixlemc2-<version>-server.zip` already has all of these,
   together with every shared client/server mod (voice chat, Better
   Combat, sound physics and the rest); building it by hand means copying the
   jars from `modpack/mods/` whose `fabric.mod.json` is not `"client"`.
3. Accept the EULA (`eula.txt`).
4. For LAN testing, set `online-mode=false` in `server.properties`; the
   coordinator identifies players by the name and UUID the client sends.
5. Open **both** ports if the queue is used from outside the host:
   - `25565` — Minecraft (the match itself)
   - `25566` — matchmaking coordinator (TCP, HTTP and WebSocket)

Start it with a normal heap; a 12-player match runs in about 1 GB:

```bash
java -Xms512M -Xmx2G -jar fabric-server-launch.jar nogui
```

On startup the log prints one line from the mod:

```
B4C TaxtixleMC ready: matchmaking 127.0.0.1:25566, minimum 12 players
```

and, on a dedicated server only, the coordinator binds. If the port is taken the
log shows `Could not start the matchmaking coordinator on port 25566` and the
Minecraft server keeps running without a queue.

While a match runs the server pauses world saving (`ServerWorld.savingDisabled`),
so the round's damage never reaches the map files; the authored arena is restored
from its damage journal at the start of each round and again on match end. The
server can host one map per level: the queue only deals maps whose arena belongs
to the level it is running, and the boot check prints the rest as needing
`level-name=<world>` on their own server.

## 4. Configuration

`config/tacticalmc.json`, written with defaults on first start, read by both
sides. Edit it and restart; nothing reloads it at runtime.

| Key | Default | Meaning |
|---|---|---|
| `matchmakingHost` | `127.0.0.1` | host clients connect to for the queue; the server binds here |
| `matchmakingPort` | `25566` | coordinator port (HTTP + WebSocket) |
| `minPlayersToStart` | `12` | players needed before the coordinator forms a match at once |
| `queueTimeoutSeconds` | `30` | when the queue never fills, the match starts anyway with everyone waiting (5–600 s); this is what lets a small group play |
| `publicHost` | `127.0.0.1` | address handed to clients for the match server itself |
| `gamePort` | `25565` | Minecraft port announced with `publicHost` |
| `cgm.*` | `cgm:pistol`, `cgm:rifle`, … | registry ids of the CGM items and attachments the loadout hands out |

A hand-edited file is normalised on load: blank hosts fall back to
`127.0.0.1`, ports are clamped to `1..65535`, `minPlayersToStart` to `1..12`,
and any `cgm.*` key set to null or blank is restored to its default. A broken
file logs a warning and runs on defaults rather than failing.

## 5. Arenas

Four authored maps ship preinstalled in the server pack: `chalet`,
`frutiger-aero-mall-1-1`, `frutiger-aero-spawn` and
`gta-5-galaxy-super-yacht`. The fifth archive, `rus`, is not shipped: its region
files contain no terrain. Each world is unpacked at the server root, and its
arena file lives at `config/tacticalmc/arenas/<id>.json` with hostage,
extraction, six spawns per side, a 96-block border and two intro camera poses.
All four are validated and ready on their own worlds, and the boot check refuses
any point it cannot stand or walk. The server starts on
`chalet`; change `level-name` in `server.properties` and restart to play another
world.

New maps go in `config/tacticalmc/content/maps/` as a `.zip` or world folder
(the same folder the GitHub sync writes into), then:

```
/b4c setup new map
/b4c arena classify <file-or-folder> <arena-name>
# set level-name=<arena-name>, restart, then:
/b4c arena teleport <arena-name>
/b4c arena setspawn hostage
/b4c arena setspawn attackers
/b4c arena setspawn defenders
/b4c arena setspawn extraction
/b4c arena intro pos 1
/b4c arena intro pos 2
/b4c arena setworldborder
/b4c arena check <arena-name>
/b4c start <arena-name>
```

`/b4c arena check` is mandatory: it writes `checked: true` only when every
required point, the border and at least two intro poses exist. `/b4c start`
refuses an unclassified or un-checked arena, and verifies the arena's world is
the currently loaded `level-name`.

## 6. Running a match

All commands need permission level 2 (op) and are server-side.

| Command | Effect |
|---|---|
| `/b4c help` | lists every command; bare `/b4c` shows the same |
| `/b4c start [map]` | starts the checked authored arena on `map` (default `chalet`), joins **everyone online**, and refuses un-ready maps |
| `/b4c stop` | ends the match, clears it, and returns players to where they were |
| `/b4c setup new map` | creates `config/tacticalmc/content/maps/` and prints the authoring workflow |
| `/b4c arena classify <file/folder> <name>` | copies the world and creates a draft arena |
| `/b4c arena teleport <name>` | teleports the operator to the arena |
| `/b4c arena setspawn hostage\|attackers\|defenders\|extraction` | records the point under the operator |
| `/b4c arena intro pos <n>` | records intro camera pose `n` (use 1, 2, …) |
| `/b4c arena setworldborder [radius]` | sets and saves the border around the operator |
| `/b4c arena check [name]` | validates one arena or every arena and marks it ready |
| `/b4c endround attackers` | force-finishes the live round for the attackers — the documented test hook |
| `/b4c endround defenders` | the same for the defenders |

The phase loop is `QUEUE → MATCH_FOUND → MAP_INTRO → LOADOUT → LIVE →
ROUND_END` and then either another `LOADOUT`/`LIVE` round or `MATCH_END →
CELEBRATION`. The match is best of three: attackers try to reach the hostage and
extract it, defenders hold. Timers and scores are in the HUD and on TAB.

What players see, in order:

- **Match found** — terminal-style panel with the map name, then the map intro.
- **Loadout** — a full-screen selector, drawn over the world with no HUD behind
  it; click a kit, then pick the primary and secondary in the weapon panels.
  The class and guns are kept for the whole match: after the first READY the
  screen does not open again and the round starts on the stored choice, while
  `L` reopens it during the three-second window before the next round if the pick
  needs to change. Every kit is a primary, a secondary, **2 frag** and
  **3 stun** grenades and reserve ammo: no building blocks. The server hands out
  the items, so a hand-typed command cannot smuggle a kit in.
- **Live** — HUD with health, ammo, alive counts, round timer, killfeed,
  streak banners, teammate and objective markers; TAB shows the board.
- **Round end / match end** — round banner, then VICTORY/DEFEAT with the
  scoreline and the winning line-up, then the podium orbit in the letterboxed
  celebration.
- **Death** — a killcam replay of the killer's last six seconds, letterboxed.

## 7. Queue endpoints

The coordinator speaks plain HTTP/1.1 and upgrades to WebSocket at `/queue`:

| Endpoint | Method | Purpose |
|---|---|---|
| `/health` | GET | `status`, `queued`, `minPlayers`, `maxPlayers`, `port`, `host`, `gamePort` |
| `/queue/join` | POST | body `{"name":"...","uuid":"..."}` — queues one player and answers the queue state |
| `/queue/status?uuid=<uuid>` | GET | one player's queue state, `404` when they are not queued |
| `/queue` | WebSocket | the live queue and match-found stream (the client plumbing exists; see §8) |

Quick check from the host:

```bash
curl -s http://127.0.0.1:25566/health
```

`{"status":"ok","queued":0,"minPlayers":12,...}` means the coordinator is up and
the queue is empty.

## 8. Client install

1. Install Fabric Loader 0.16.14+ for 1.20.1.
2. Put the same three jars in `.minecraft/mods/` (B4C TaxtixleMC, Fabric API, and
   optionally the CGM fork).
3. Press **Multiplayer**, then the **B4C Lobby** button in the corner (it takes
   the window full screen) and **FIND MATCH**. The lobby queues through the
   coordinator, shows the wait and the seats, and when a match forms it counts
   down, connects to the game server and hands it the ticket. The server starts
   the match itself from that ticket, on the map the ticket names; the client
   never has to run a command. Leave the queue with the same button, or `ESC`.
   `config/tacticalmc.json` must agree on `matchmakingHost`/`matchmakingPort`
   and `publicHost`/`gamePort` on both sides.

Controls, on top of vanilla:

| Input | Action |
|---|---|
| `G` (rebindable, category *B4C TaxtixleMC*) | launch or recall the FPV drone when the streak is earned |
| `L` (rebindable, category *B4C TaxtixleMC*) | reopen the loadout during `LOADOUT`, even after READY, to change the class or guns |
| `TAB` | scoreboard, only during a match |
| mouse | loadout selection during `LOADOUT` |
| — | the killcam plays automatically on death; the celebration camera runs itself |

While no match is running, no HUD element, keybind effect or TAB override is
active: the client is vanilla apart from the mod being loaded.

## 9. Assets

Everything the mod ships is in the jar:

```
assets/tacticalmc/
  lang/en_us.json              item, entity, keybind and subtitle names
  sounds.json                  thirteen cues
  sounds/*.ogg                 mono 44.1 kHz Vorbis, 0.07–1.5 s, 124 KB total
  textures/item/drone_controller.png   16x16
  textures/entity/drone.png            64x64 quadcopter skin
  models/item/drone_controller.json
  particles/*.json             four particles, drawn with vanilla sprites
```

The binaries are generated, not downloaded, so the repository stays
self-contained and the output is reproducible:

```bash
python3 -m pip install --user soundfile pillow   # needs libsndfile with OGG
python3 tools/make_assets.py                     # rewrites the in-jar .ogg and .png files
python3 tools/make_music.py                      # rewrites the streamed tracks in ../music/
python3 tools/check_assets.py                    # every id has its file, and vice versa
```

`make_assets.py` synthesises each cue (tone/noise design documented per sound in
the script) and draws both textures pixel by pixel. `check_assets.py` cross-checks
the Java registry against the resource tree: every registered sound needs a
`sounds.json` entry, an `.ogg`, a subtitle and a lang line; every particle and
texture needs its file; and nothing may be left orphaned.

The hostage is drawn with the vanilla villager model and skin — a bound civilian
— and the drone with its own cubes and skin, registered through
`TacticalEntityRenderers`.

## 10. Content from GitHub

Maps and music are **content, not code**: they live in this repository and are
pulled at runtime, so a new map or track does not need a new jar.

```
music/*.ogg     the client's soundtrack
maps/*.zip      map archives the server downloads for the operator
maps/*.json     arena definitions the server installs and the controller can use
```

The repository has to be **public**: the sync sends no token. Both sides are
configured under `content` in `config/tacticalmc.json`:

| Key | Default | Meaning |
|---|---|---|
| `enabled` | `true` | turn every sync off |
| `owner` / `repo` | repository coordinates | where the folders live |
| `ref` | `main` | branch or tag to read |
| `musicPath` | `music` | folder of `.ogg` tracks |
| `mapsPath` | `maps` | folder of archives and arena JSONs |
| `syncMapsOnStart` | `true` | sync once, in the background, when a dedicated server starts |

**Server.** On start the server lists `mapsPath`, downloads archives whose git
blob SHA differs from the local copy into `config/tacticalmc/content/maps/`, and
copies arena definitions into `config/tacticalmc/arenas/`, where
`/b4c start <id>` and the map rotation pick them up. Progress is written to
`config/tacticalmc/content/maps/index.json`, and two commands drive it by hand:

```
/b4c maps        list the archives and arenas already on disk
/b4c maps sync   re-run the sync now (in the background, one line when it lands)
```

A downloaded archive is not yet a playable arena: it is a world save. Use the
map inbox under `config/tacticalmc/content/maps/` (the folder the sync and the
server pack already fill, and the one the mod creates):

```
/b4c setup new map
/b4c arena classify <file-or-folder> <arena-name>
```

`classify` resolves the file in `config/tacticalmc/content/maps/`, copies or unpacks its world to
the server root, reads `level.dat` for the spawn, and writes a draft arena at
`config/tacticalmc/arenas/<arena-name>.json`. It then tells you to set
`level-name=<arena-name>` and restart. In that world, record the gameplay points
and validate before starting:

```
/b4c arena teleport <arena-name>
/b4c arena setspawn hostage
/b4c arena setspawn attackers
/b4c arena setspawn defenders
/b4c arena setspawn extraction
/b4c arena intro pos 1
/b4c arena intro pos 2
/b4c arena setworldborder
/b4c arena check <arena-name>
```

`/b4c arena check` writes `checked: true` only when all required points, the
border and at least two intro poses exist. `/b4c start` refuses anything less.
All four bundled maps ship their worlds and arena files in the server pack, and
each passes the boot validation on its own world.
An uploaded `.rar` cannot be unpacked by Java: re-zip it as `.zip`.

Because downloads are keyed by blob SHA, a second run costs one listing request
and no bodies. A missing repository is logged and ignored: the installed worlds
still work.

**Client.** On the first tick with a connection the client lists `musicPath`,
downloads the changed `.ogg` files into `config/tacticalmc/content/music/`, then
builds `resourcepacks/B4C-TaxtixleMC-Music.zip` from them. The pack binds the eight
registered slots `music_1`..`music_8` to the tracks in sorted order and marks them
as streamed; the mod enables the pack once, reloads resources, and plays the
tracks as **continuous background music** for as long as the player is in a
world. When a track ends the next slot starts, and the volume drops from 0.65 to
0.35 once the round goes live so gunfire and footsteps sit on top. Slots are
stable ids, so re-syncing replaces the audio without changing what the mod plays.

Only **Ogg Vorbis** is playable by Minecraft. Anything else in the folder is
skipped, with a log line saying so; convert first:

```bash
ffmpeg -i track.opus -c:a libvorbis track.ogg
```

The repository's own tracks are generated by `tools/make_music.py` (see §9), so
they need no licence. Cached tracks keep playing when GitHub is unreachable, and
with nothing cached the mod simply stays silent.

## 11. Releasing

B4C TaxtixleMC has its own release line, separate from the reference mod in `mod/`,
and it releases itself:

```
push to main (tacticalmc/**, maps/**, music/**, modpack/mods/**, server launcher)
  -> tacticalmc-auto-release.yml   build; bump mod_version; commit "Release tacticalmc-vX.Y.Z";
                                   tag tacticalmc-vX.Y.Z; push main and the tag
  -> tacticalmc-release.yml        build the jar and all three packs; create the release if the
                                   tag has none; attach jar, packs and SHA256SUMS.txt
```

The bump is a patch increment of `mod_version` in `tacticalmc/gradle.properties`,
so the version in the source always matches the newest release. The auto-release
job skips its own commit (`Release tacticalmc-v...`) and fails before tagging
when the build fails. Docs-only pushes do not trigger it. To release without a
code change, run **B4C TaxtixleMC auto release** from the Actions tab.

- Tags are named `tacticalmc-v<version>`; the existing `v1.0.0` tag belongs to the
  reference gamemode and is untouched. `tacticalmc-v1.0.0` was cut by hand; every
  later version comes from the chain above.
- The release carries four downloads: `b4c-taxtixlemc2-<version>.jar`, two client
  instances (`-client.zip` minimal, `-client-optimized.zip` with every mod from
  the original FPS Craft client) and the prebuilt server `-server.zip`, plus
  `SHA256SUMS.txt`.
- `tacticalmc/tools/build_packs.py` builds all three packs offline from
  `modpack/mods/`, `server/fabric-server-launch.jar` and `maps/`. The server
  pack carries every shared client/server mod and the four worlds, the four arena files (each validated on its own boot) and one copy of each map
  archive in `config/tacticalmc/content/maps/`, so a fresh server starts on
  `chalet` with no GitHub fetch; the sync only adds new files. Re-run it
  locally with `python3 tacticalmc/tools/build_packs.py` from the repository root
  after a build; `--version` and `--jar` override what it picks up.
- The release page itself is generated from `tacticalmc/RELEASE-NOTES.md` (with
  `__VERSION__` filled in), so the downloads table, first-run steps and
  bundled-map commands are on the page people land on.

Cutting one by hand is still possible, and produces the same assets:

```bash
git checkout main
git tag tacticalmc-v1.0.99
git push origin tacticalmc-v1.0.99
# the release workflow creates the release and attaches the jar and all three packs
```

## 12. Troubleshooting

| Symptom | Cause and fix |
|---|---|
| `Could not start the matchmaking coordinator on port 25566` | port in use; stop the other process or change `matchmakingPort` on both sides |
| Queue joins but a match never starts | fewer than `minPlayersToStart`; the coordinator starts anyway once `queueTimeoutSeconds` has passed, so check that value and the coordinator log |
| `/b4c start` says *Run this as a player* | it needs a player as the anchor, not the console |
| *Could not build the arena here* | not enough space or the anchor is over the void; move somewhere flat |
| No weapons in the loadout | CGM is missing or its ids differ; check `cgm.*` in the config against `Registries.ITEM` |
| No gun sounds or a missing-model error for a CGM item | the CGM fork is a different version; B4C TaxtixleMC only references ids and skips what is absent |
| Sounds are silent but subtitles appear | `sounds/*.ogg` missing from the jar; rebuild, or re-run `tools/make_assets.py` |
| No killcam on death | the server had no accepted hit on the victim that round, so there is no replay to send |
| `404 ... (is the repository public?)` in the log | the content repository is private or `content.repo` is wrong; the sync sends no token |
| No music plays | the `music/` folder has no `.ogg` files (`.opus` is not playable), or the generated pack is disabled in Options -> Resource Packs |
| Camera stuck in a cinematic | leave the match (`/b4c stop`); both cinematics end with their phase |

## 13. Known limitations

These are honest gaps, recorded in full in
[`../docs/12-TEST-PLAN-AND-RESULTS.md`](../docs/12-TEST-PLAN-AND-RESULTS.md):

- **Rendering was checked in software, not on a GPU.** The client now launches,
  joins a dedicated server and plays full matches under Xvfb with Mesa llvmpipe:
  the loadout, the live HUD, the Tab roster, the VICTORY screen and the podium
  celebration were captured and are embedded in the root README
  (`docs/screenshots/`). That run also found and fixed two startup crashes (the
  private `TacticalClient` entrypoint constructor and the missing mixin refmap).
  What remains unverified visually is the hardware-GPU path and the rarer
  overlays (killcam, airstrike), which the same session did not trigger.
- **CGM is optional inside the mod and unverified at runtime.** Item ids are
  resolved through the registry by design, so a different CGM build degrades
  instead of crashing. The mod jar does not embed CGM; the downloadable client
  and server packs do ship the unmodified GPL-3.0 fork (see
  [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)).
- **One world is loaded at a time.** All four worlds and their arena files
  ship in the server pack, but Minecraft's `level-name` selects the active world;
  switching maps needs `level-name=<id>` plus a restart. The lobby carousel lists
  all four and scrolls, but it does not hot-swap the server world.
- **The podium is the local player's position**, because the protocol carries no
  podium coordinate; the round controller moves the winners there first.
- **Streak thresholds** (UAV 2, drone 3, airstrike 5) are documented assumptions.
- **The sounds are synthesised placeholders in style**, not licensed recordings:
  they are intentionally simple cues, and swapping in real audio means replacing
  the `.ogg` files and re-running `tools/check_assets.py`.

## 14. Licence

MIT, see [`LICENSE`](LICENSE). Bundled third-party code is listed in
[`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md): Netty `codec-http` (Apache
2.0, shipped as `licenses/APACHE-2.0.txt`) is inside the jar, and the
redistributed mod jars - MrCrayfish's Gun Mod (GPL-3.0), Framework (LGPL-2.1),
Forge Config API Port (MPL-2.0) and the FPS Craft client mods - are listed there
too. The mod jar itself embeds none of them.
