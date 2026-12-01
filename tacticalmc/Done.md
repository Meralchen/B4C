# Tactical MC — progress

Progress intro: what is built, what has been proven, and what comes next. The
project lives in `tacticalmc/` beside the existing `fpscraft` mod.

## Status

| Task | State | Delivered |
| --- | --- | --- |
| 01 Build & Project Setup | DONE | Loom 1.11.8 / Gradle 8.14, split source sets, Java 17 bytecode, Netty HTTP codec nested, optional `libs/` CGM dev runtime, metadata, mixin config, licences |
| 02 Core Configs & Registries | DONE | `config/tacticalmc.json` (port 25566, 1–12 minimum players, CGM 1.4.20 ids), `tacticalmc:hostage`, `tacticalmc:drone`, `tacticalmc:drone_controller`, 13 sounds, 4 particles, attributes, creative tab |
| 03 Network Layer | DONE | 10 S2C + 4 C2S `PacketByteBuf` packets, bounded codecs, server send helpers, channel registries, client send/receiver guards |
| 04 Hybrid Matchmaking Server | pending | — |
| 05 Matchmaking Client & Cache | pending | — |
| 06 `TacticalUiKit` | pending | — |
| 07 Loading Screen & Mixins | pending | — |
| 08 Multiplayer Lobby | pending | — |
| 09 Match State & Arenas | pending | — |
| 10 Arena Reset & Destructibles | pending | — |
| 11 Teams, Loadouts & CGM Bridge | pending | — |
| 12 Hostage Objective | pending | — |
| 13 Killstreaks | pending | — |
| 14 Killcam Buffer | pending | — |
| 15 Round Controller | pending | — |
| 16 Entrypoints & Events | pending | — |
| 17 Loadout Screen | pending | — |
| 18 Waypoints & Outlines | pending | — |
| 19 Tactical HUD | pending | — |
| 20 TAB Scoreboard | pending | — |
| 21 Killcam & Podium | pending | — |
| 22 Assets & Runbook | pending | — |

## Verified so far

- `./gradlew clean build` passes with and without the three CGM jars in `libs/`.
- Compiled classes are Java 17 (`major version: 61`); Gradle itself runs on JDK 21
  because Loom 1.11.8 is required by the prebuilt CGM fork.
- A dedicated Fabric 1.20.1 server loads the mod (47 mods, 0 errors), writes the
  default config, and both `tacticalmc:hostage` and `tacticalmc:drone` summon.
- `./gradlew runServer` with CGM reaches `Done` and `CGM registrations complete`.
- A seeded config (`minPlayersToStart: 1`, port `25570`) is honoured at boot.
- All 14 packets round-trip through `PacketByteBuf` with no field mismatch and no
  trailing bytes (temporary in-server harness, removed after the run).

## Not verified yet

- Client rendering and any screen/HUD (`runClient` needs a display); renderers
  arrive in Tasks 12/13, `TacticalUiKit` in Task 06.
- Packet receivers: channels are declared and validated, but the handlers are
  registered in Task 16 once the match and loadout managers exist.
- Pre-join matchmaking (Tasks 04/05) and the CGM bridge (Task 11).

## Build

```bash
cd tacticalmc
JAVA_HOME=/path/to/jdk-21 ./gradlew build      # jar in build/libs/
JAVA_HOME=/path/to/jdk-21 ./gradlew runServer  # dev server, needs libs/ jars for CGM
```

Server runs read `config/tacticalmc.json`; delete it to regenerate defaults.

## Next

Task 04: the Netty WebSocket/HTTP matchmaking coordinator on port 25566.
