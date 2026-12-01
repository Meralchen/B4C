# 11 - Build and run

## Requirements

| Tool | Version used here | Notes |
|---|---|---|
| JDK | 21.0.13 (Temurin) | Gradle runs on 21, the jar targets 21 |
| Gradle | 8.8 via the committed wrapper | do not install globally |
| Minecraft | 1.20.1 | Fabric, Yarn `1.20.1+build.10` |
| Fabric Loader | 0.16.14 | 0.16.x is supported |
| Fabric API | 0.92.2+1.20.1 | included in both packs |

`GRADLE_USER_HOME` can point anywhere writable. On network shares, build from a
copy in a local temp directory (the release script does this automatically).

## Build the mod

```bash
cd mod
export JAVA_HOME=/path/to/jdk-21
export GRADLE_USER_HOME=$HOME/.gradle-home
./gradlew --no-daemon build
```

Output: `mod/build/libs/fpscraft-1.0.0.jar` plus a sources jar. The build is
split-environment: `src/main` (common + server) and `src/client` (client only).
The client mixins have their own refmap, `client-fpscraft-refmap.json`, declared
in `src/client/resources/fpscraft.client.mixins.json`; the server mixin uses
`fpscraft-refmap.json`.

## Server pack (`server/`)

1. Install Fabric Loader 0.16.14 for 1.20.1 (`fabric-server-launch.jar`).
2. `mods/` already contains `fpscraft-1.0.0.jar` and `fabric-api-0.92.2+1.20.1.jar`.
3. Accept the EULA (`eula.txt`), keep `online-mode=false` for LAN testing.
4. Start:

```bash
cd server
java -Xms512M -Xmx1100M -jar fabric-server-launch.jar nogui
```

`start.sh` and `start.bat` do the same. A healthy boot logs:

```
[main/INFO]: FPS Craft fpscraft loaded - 6v6 hostage rescue, server-authoritative.
[Server thread/INFO]: Done (2.5s)! For help, type "help"
```

The `No key map layers in MapLike[{}]` line is a vanilla flat-world warning and
is harmless.

### Operator commands

| Command | Effect |
|---|---|
| `/fps solo` | fill every empty seat with a bot and start a 12-seat match |
| `/fps start [seats]` | build the arena 12 blocks away and start |
| `/fps arena` | rebuild the procedural Chalet |
| `/fps arena load <name>` | import `config/fpscraft/arenas/<name>.json` |
| `/fps arena sample` | write an example arena file |
| `/fps endround <alpha\|bravo>` | testing hook: force the round result |
| `/fps stop` | return everyone to QUEUE |
| `/fps class <id>` | set the last class kept for the player |
| `/fps status` | state, round, players, phase ticks |

A match uses a fixed flat world; the arena is procedural and needs no downloads.

## Client pack (`client/`)

Copy the contents of `client/` into a `.minecraft` folder that already has
Fabric Loader 0.16.14 and Fabric API (the pack includes both mods). Launch the
1.20.1 Fabric profile.

## Automated capture

The headless capture harness is dev-only and documented in
`tools/capture/README.md`. Quick form:

```bash
java ... \
  -Dfpscraft.capture=true \
  -Dfpscraft.captureDir=/abs/path/evidence/captures \
  -Dfpscraft.serverPort=25565 \
  -Dfpscraft.captureW=1280 -Dfpscraft.captureH=720 \
  net.fabricmc.loader.impl.launch.knot.KnotClient
```

It connects, drives `/fps solo`, saves the ten frames, writes `capture.log`, and
exits 0. **Restart the Minecraft server before every capture run**: after a
round the server continues into round 2, and the harness expects QUEUE.

On this machine the client ran under Xvfb with Mesa llvmpipe (no GPU). The
working recipe (system packages unpacked into `~/sysroot`, X server with a
private `/usr/bin` mount) is described in `tools/capture/README.md`.

## Release archives

```bash
cd mod && ./gradlew --no-daemon build
python3 tools/build_modpack.py
python3 tools/smoke_server.py dist/fpscraft-1.0.0-server.zip
```

`tools/build_modpack.py` writes the client instance zip, the server zip, the
`.mrpack`, `mods.json` and `SHA256SUMS.txt`, re-opens every archive to check the
jars on each side and the embedded gamemode jar, and writes reproducible zips.
The smoke script boots the server archive once and must reach `Done (`. Pushing
a `v*` tag runs both in CI and publishes the release; see `docs/13-RELEASE.md`
and `docs/15-MODPACK.md`.
