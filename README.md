<p align="center"><img src="docs/logo.png" width="180" alt="B4C logo"></p>

# B4C TaxtixleMC v017

**B4C TaxtixleMC v017** is a 6v6 hostage-rescue FPS gamemode for Minecraft 1.20.1
on Fabric. Hits, damage, scores, timers, the hostage and the round state are
decided by the server; the client renders the HUD, the video-style lobby and the
input. Empty seats are filled with player-model bots, so a two-client test still
plays as a six-a-side round.

Five maps ship and are validated at boot: **chalet**, **House**, **Frutiger Aero
Mall**, **Frutiger Aero Spawn** and the **GTA 5 Galaxy Super Yacht**. The
rotation deals every map before repeating one, and the lobby only advertises a
map whose own boot check returned READY.

The technical mod id stays `tacticalmc`, the display name is
**B4C TaxtixleMC v017**, the player command namespace is `/b4c`, and releases are
tagged `tacticalmc-v*`.

## Reference video

The game flow and the menus follow a 9:01 reference video (Minecraft hostage
rescue, January 2023). The workspace had no copy, so it was fetched from the
shared album and cut into 108 stills, one every 5 seconds:

- [`docs/reference/README.md`](docs/reference/README.md) - the frame sheet, what
each frame shows, and where each element lives in the code.
- [`docs/reference/STATUS.md`](docs/reference/STATUS.md) - what is 1:1, what
deviates, and what could not be verified.
- [`docs/reference/side-by-side.png`](docs/reference/side-by-side.png) - the
reference menu next to our operator console.

![Reference frame and our console](docs/reference/side-by-side.png)

## Title screen and menus

The client replaces the vanilla title screen with the B4C one: forest frame,
shield, splash line, big grey stone buttons, a lower-case footer row and the
version line in the bottom-left corner. The lobby uses the same language: an
oversized MULTIPLAYER wordmark, a tab row, five stone buttons, a player card
with a live queue bar, a status panel and a map card. When a match is found the
menu stays on screen, dimmed, under a cyan MATCH FOUND line with a 3-2-1 bar.

At the end of a round the world stays visible behind a light dim: the result
card fades in, then a white FINAL KILL line takes the top of the frame when the
round was decided by elimination, as in the reference at 2:30.

## Operator console

Every dedicated server serves a local admin console on the lobby port:

```
http://127.0.0.1:25566/admin
```

It is a single page from the mod jar and needs no setup. It can:

- **Start a round** from the queue (RANDOM rotation or a chosen map) and
  **close** a running round, freeing its game server.
- Show **live rounds** with map, port and both teams, and the **round history**
  with map, duration, result and every player's team. History is written to
  `config/tacticalmc/admin-state.json` and survives a restart.
- Show the **queue** with each player's wait time and kick one player or clear
  the queue.
- **Ban or unban** a player by name or uuid. A ban is enforced at the queue
  door, and again on the game server when a match join is attempted.
- **Manage maps**: see boot readiness, live state and every arena issue; edit
  attacker/defender spawn points, hostage, extraction, center, border, radius
  and intro cameras; install a new map from the synced archives with
  `config/tacticalmc/content/maps`.
- **Edit server.properties** (whitelisted gameplay keys, comments preserved) and
  the matchmaking config in `config/tacticalmc.json`, with clamping and a clear
  "restart to apply" note.
- **Debug**: the newest server log tail, JVM heap and uptime, and the raw
  `/health` payload.

The console and its API are **loopback-only**: they can rewrite server files and
ban players, so they answer only on the machine running the server. The ticket
secret is never returned by the API.

The same data is available as JSON under `/admin/api`: `state`, `rounds/start`,
`rounds/end`, `queue/kick`, `queue/clear`, `bans`, `maps`, `maps/<id>/arena`,
`maps/install`, `server`, `server/properties`, `server/config`, `logs`, `debug`.
`GET /health` and the queue endpoints are unchanged.

## Download

The pack is built from this checkout by `tacticalmc/tools/build_packs.py`.

| Asset | Use |
|---|---|
| `b4c-taxtixlemc2-<v>-client.zip` | **Client, minimal** - Prism/MultiMC instance. `Add Instance -> Import from zip`, sign in, play. Fabric API, MrCrayfish's Gun Mod, Framework, Forge Config API Port and the mod are inside. |
| `b4c-taxtixlemc2-<v>-client-optimized.zip` | **Client, full** - the minimal instance plus every mod from the original FPS Craft client: Sodium, Iris, Sodium Extra, Simple Voice Chat, Better Combat, Emotecraft and the rest (34 mods; the ragdoll mod is left out). |
| `b4c-taxtixlemc2-<v>-server.zip` | **Prebuilt server** - unzip and run `./start.sh` (`start.bat` on Windows). Carries all five worlds, their arenas, the Fabric launcher, every shared mod, tuned `server.properties` and `stop-all.sh`/`stop-all.bat`. |
| `b4c-taxtixlemc2-<v>.jar` | The gamemode mod alone, for an existing Fabric 1.20.1 instance. |
| `SHA256SUMS.txt` | Checksums of the jar and all three packs. |

All packs are Fabric Loader 0.16.14 on Minecraft 1.20.1 and need **Java 17 or
newer** (21 recommended).

## Run the five-map lobby from this checkout

```bash
./start.sh
```

This builds the mod, assembles the server pack from `maps/`, unpacks it under
`.b4c-runtime` and launches the lobby plus one game server per map. On Windows,
`start.bat` brings up the same rotation and `stop-all.bat` stops it.

| Map | Game port |
|---|---|
| chalet | 25565 |
| gta-5-galaxy-super-yacht | 25570 |
| frutiger-aero-mall-1-1 | 25571 |
| frutiger-aero-spawn | 25572 |
| house | 25573 |

The lobby is **25566**: both clients connect there. `B4C_SINGLE_MAP=1` starts
only the map in `server.properties`; `./gradlew runServer` is the single-level
developer server.

## Build and test

```bash
cd tacticalmc
./gradlew build                # jar in build/libs
./gradlew test --rerun-tasks   # full suite
python3 tools/build_packs.py --jar build/libs/b4c-taxtixlemc2-0.17.0.jar --out dist
```

![Operator console](docs/admin-console.png)

## Build digests

The release page serves these assets. `tools/build_packs.py` writes this block
to `docs/generated/CLAIMS.md` from `SHA256SUMS.txt` and refuses to build when
`README.md` disagrees with it.

```
64fd14f71904f7eb8d3c7d952a71a5313b7ec8fd6cc8bfc229548e26b4d0f13e  b4c-taxtixlemc2-0.17.0.jar
b4839ab286499e23ee9f48a00a6a404692fbf32b4350f903564788953ca6cf55  b4c-taxtixlemc2-0.17.0-client.zip
307d7461640b517a87d4e8c874e40f6c56e28fa4785a29687815c440fde373bf  b4c-taxtixlemc2-0.17.0-client-optimized.zip
a533582274b25d4285c1cc655bc4e68445772e9b4c71ab2204c6f2df6543328e  b4c-taxtixlemc2-0.17.0-server.zip
450324bc75dcc82131628d8353bf7f0985591b4b0657c8c0282d44a46087fc07  SHA256SUMS.txt
```

## Licence

MIT. Third-party mod notices are in `tacticalmc/THIRD_PARTY_NOTICES.md`.
