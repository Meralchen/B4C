# B4C TaxtixleMC 2.0.0

A 6v6 hostage-rescue FPS for Minecraft 1.20.1 / Fabric: one lobby, five map
deployments plus a RANDOM card, CGM weapons, killstreaks, best-of-three hostage
rounds, killcam and a six-seat podium. Empty seats are filled with active
player-model bots, so a two-client session still plays as a real six a side;
the human rescue decides the round.

**Played through the UI on this exact jar.** Two freshly unpacked optimized
clients on separate displays used only the mouse and keyboard: title screen,
Multiplayer, `127.0.0.1:25566`, B4C Lobby, the deployment card, FIND MATCH and
the game. The deferred-start gate held the first signed side and started only
when the second side seated; no session on this digest cancelled for a missing
seat. CHALET was won **2-0 to HOSTAGE RESCUED**, never by the timer.

| Card | Status on this digest |
|---|---|
| CHALET | replayed 2-0, five frames in `evidence/2.0.0/chalet/` (match `b8b1dd14-0a19-47a5-97b8-6a3abbfab339`; intro session `6c18e49a-9cbd-42bf-a19a-585f26885f44`) |
| HOUSE, FRUTIGER AERO MALL, FRUTIGER AERO SPAWN, GTA 5 GALAXY SUPER YACHT, RANDOM | hosted and advertised when their process validates; **no 2-0 card is claimed for them in this release** |

## Start here

| Download | Use |
|---|---|
| `b4c-taxtixlemc2-2.0.0-client.zip` | Prism/MultiMC instance, minimal: the mod and the four jars it needs. |
| `b4c-taxtixlemc2-2.0.0-client-optimized.zip` | The same instance with the full FPS Craft client mod set (the ragdoll mod is left out). |
| `b4c-taxtixlemc2-2.0.0-server.zip` | Prebuilt server: Fabric launcher, all shared mods, all five worlds, one copy of each archive, tuned properties and launch scripts. |
| `b4c-taxtixlemc2-2.0.0.jar` | The mod alone, for an existing Fabric 1.20.1 instance. |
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

- Five map deployments plus RANDOM, dealt through the video-style lobby; the
  chooser resolves every explicit live card to one agreed map and falls back to
  one shuffled deal when the cards disagree.
- Deferred match start: the first signed ticket seats its player and waits, and
  the second signed side starts the match. One unseated side cannot cancel a
  live session.
- Active player-model bot fill to a real 6v6; a dead human still counts as a
  seat, so a round cannot become 7v6.
- The round-end card owns the full ROUND_END phase, full-frame, with the two
  mixed-case lines and scoreline from the footage.
- The celebration discards the losing bodies before the camera opens, stages
  six winners and draws all six winner names in the bottom band because world
  name tags occlude on a six-wide row. Two left seats still stand on the
  adjoining CHALET snow shelf rather than the quartz slab; that geometry gap is
  recorded, not hidden.
- One perspective lifecycle owner; the losing/spectator camera orbits the
  authored podium row. The intro card and ROUND_END are full-frame and clean.
- 64 unit tests, 0 failures; `tools/build_packs.py` regenerates the packs and
  refuses a release whose README, test plan or evidence README quotes a stale
  digest.

## Not claimed

- Only CHALET has a complete five-frame native card on this digest. HOUSE,
  MALL, SPAWN, YACHT and RANDOM boot and are offered by the lobby but were not
  replayed 2-0 on this jar.
- Bots fight and die in the committed CHALET log; no separate synthetic
  bot-combat benchmark is claimed.
- Killcam and the TAB board are implemented but were not compared frame by
  frame with the reference footage in this replay.
- Solo play was not played end to end, and the Windows launcher is one map.
- `rus.zip` has no terrain, cannot be validated and is not offered.
