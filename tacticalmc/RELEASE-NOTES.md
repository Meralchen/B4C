# B4C TaxtixleMC __VERSION__

A 6v6 hostage-rescue FPS for Minecraft 1.20.1 / Fabric: one lobby, five
validated maps plus a RANDOM card, CGM weapons, killstreaks, best-of-three
hostage rounds, killcam and podium. Empty seats are filled with active
player-model bots that navigate, fight, take damage and die, so a two-client
session still plays as a real six a side; the human rescue decides the round.

**Played through the UI on the released jar.** Six sessions were driven with the
mouse and keyboard only — Multiplayer, the B4C Lobby button, the deployment
card, FIND MATCH and the game — with two real clients on their own displays.
Every session was won `2-0 (HOSTAGE RESCUED)`, with no `TIME EXPIRED` or
`TEAM ELIMINATED` round. The match ids, filtered server logs, chooser, carrying
HUD, round-end card and celebration are in `evidence/2.0.0/`:

| Card | Map dealt | Match |
|---|---|---|
| CHALET | chalet | `af42be37-b898-4901-941e-ee5b2a4d6b3f` |
| HOUSE | house | `d3e54149-9494-4e24-8ff0-0be916fa4fde` |
| GTA 5 GALAXY SUPER YACHT | yacht | `5dd6f757-dc05-47ec-a8f1-b6baab64b256` |
| FRUTIGER AERO MALL | mall | `5267c27b-2d83-4a6f-87f7-40fe501566d1` |
| FRUTIGER AERO SPAWN | spawn | `8e0f07fc-a9b5-4693-88e4-4fc830842aa3` |
| RANDOM | chalet | `7b3e9c46-9a58-40f7-b2af-52bad773b984` |

## Start here

| Download | Use |
|---|---|
| `b4c-taxtixlemc2-__VERSION__-client.zip` | Prism/MultiMC instance, minimal: the mod and the four jars it needs. |
| `b4c-taxtixlemc2-__VERSION__-client-optimized.zip` | The same instance with the full FPS Craft client mod set (the ragdoll mod is left out). |
| `b4c-taxtixlemc2-__VERSION__-server.zip` | Prebuilt server: Fabric launcher, all shared mods, all five worlds, one copy of each archive, tuned properties and launch scripts. |
| `b4c-taxtixlemc2-__VERSION__.jar` | The mod alone, for an existing Fabric 1.20.1 instance. |
| `SHA256SUMS.txt` | Checksums of the jar and all three packs. |

1. Client: Prism → Add Instance → Import from zip, set Java 17+ (21
   recommended), launch.
2. Server: unzip, set `eula=true` in `eula.txt`, run `./start.sh`.
   On Unix that starts the lobby on **25566** and one game server per map with
   1G each (about 5G total); the five worlds are already installed and each is
   validated on its own boot. Use `MEM=2G ./start.sh` on a 16G host for more
   room per map.
3. Join `127.0.0.1:25566` — the lobby, not 25565. Pick RANDOM or a map, ready
   up, play.
4. `./stop-all.sh` stops the whole rotation. `B4C_SINGLE_MAP=1 ./start.sh`
   starts only the level in `server.properties`; `start.bat` is the one-map
   launcher on Windows (use Git Bash or WSL for the full rotation).

Fabric Loader 0.16.14, Minecraft 1.20.1, **Java 17 or newer**. The mod id is
`tacticalmc`, the command namespace is `/b4c`, and the display name is
**B4C TaxtixleMC 2**.

## What is in this build

- Five boot-validated maps plus RANDOM, dealt from the video-style lobby.
- Active player-model bot fill to a real 6v6; a dead human still counts as a seat, so a
  round cannot become 7v6.
- A working drone killstreak camera; the old drone entity, item, renderer and
  textures are gone, and `G` leaves the camera.
- Generated 21:9 cards for every map, a five-strip RANDOM collage, no dark card
  overlay, and muted non-clickable future-mode tabs instead of dead ends.
- The round-end card from the footage: two white mixed-case lines plus the
  scoreline, 30 ticks with the 1.5 s fade. The HUD draws its own hearts and
  crosshair.
- 43 unit tests, 0 failures; `tools/build_packs.py` regenerates the packs and
  refuses a release whose README, test plan or evidence README quotes a stale
  digest.

## Not claimed

- Bots fight and die in the six committed match logs; no separate synthetic
  bot-combat benchmark is claimed.
- Killcam, podium camera and TAB board are implemented but were not compared
  with the reference footage in this replay.
- Solo play was not played end to end, and the Windows launcher is one map.
- `rus.zip` has no terrain, cannot be validated and is not offered. The
  rotation is chalet, house, mall, spawn, yacht and RANDOM.
