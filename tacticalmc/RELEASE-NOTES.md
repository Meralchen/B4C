# B4C TaxtixleMC __VERSION__

A 6v6 hostage-rescue FPS for Minecraft 1.20.1 / Fabric: one lobby, five
validated maps plus a RANDOM card, CGM weapons, killstreaks, best-of-three
hostage rounds, killcam and podium. Empty seats are filled with passive
server-side bot squadmates, so a two-client session still plays as six a side;
the human rescue decides the round.

**Played through the UI on the released jar.** Six sessions were driven with the
mouse and keyboard only — Multiplayer, the B4C Lobby button, the deployment
card, FIND MATCH and the game — with two real clients on their own displays.
Every session was won `2-0 (HOSTAGE RESCUED)`, with no `TIME EXPIRED` or
`TEAM ELIMINATED` round. The match ids, filtered server logs, chooser, carrying
HUD and round-end card are in `evidence/2.0.0/`:

| Card | Map dealt | Match |
|---|---|---|
| CHALET | chalet | `a2d2d103-7269-4afc-8137-00d086b1e8b1` |
| HOUSE | house | `71512441-37e1-4b99-861c-25c8fee7ffb5` |
| GALAXY SUPER YACHT | yacht | `cd87d3f4-910f-4f71-8fc3-79fbd86aaac6` |
| FRUTIGER AERO MALL | mall | `05497d84-4df2-46d5-98ba-51d68424b1ca` |
| FRUTIGER AERO SPAWN | spawn | `f44e6a78-06b1-4ba4-953f-3291740cc528` |
| RANDOM | mall | `1e644449-86a7-4af6-b170-5aac6d179601` |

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
2. Server: unzip, set `eula=true` in `eula.txt`, run `MEM=2G ./start.sh`.
   On Unix that starts the lobby on **25566** and one game server per map; the
   five worlds are already installed and each is validated on its own boot.
   `MEM` is per server, so five maps use about five times it. Use `MEM=8G` on a
   large host.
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
- Passive bot fill to a real 6v6; a dead human still counts as a seat, so a
  round cannot become 7v6.
- A working drone killstreak camera; the old drone entity, item, renderer and
  textures are gone, and `G` leaves the camera.
- Generated 21:9 cards for every map, a five-strip RANDOM collage, no dark card
  overlay, and muted non-clickable future-mode tabs instead of dead ends.
- The round-end card from the footage: two white mixed-case lines plus the
  scoreline, 30 ticks with the 1.5 s fade. The HUD draws its own hearts and
  crosshair.
- 37 unit tests, 0 failures; `tools/build_packs.py` regenerates the packs and
  refuses a release whose README, test plan or evidence README quotes a stale
  digest.

## Not claimed

- Bot squadmates hold a spawn; they never shoot, navigate or carry. Bot combat
  does not exist by design.
- Killcam, podium camera and TAB board are implemented but were not compared
  with the reference footage in this replay.
- Solo play was not played end to end, and the Windows launcher is one map.
- `rus.zip` has no terrain, cannot be validated and is not offered. The
  rotation is chalet, house, mall, spawn, yacht and RANDOM.
