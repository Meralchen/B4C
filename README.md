# FPS Craft - two Minecraft 1.20.1 / Fabric FPS projects

This repository holds both projects, each with its own source tree, its own
release line and its own packs:

| | **Tactical MC** (current) | **FPS Craft** (original) |
|---|---|---|
| Source | `tacticalmc/` | `mod/` |
| Release line | `tacticalmc-v*` | `v*` |
| Modpack tooling | `tacticalmc/tools/build_packs.py` | `tools/build_modpack.py` |
| Built by | `.github/workflows/tacticalmc-*.yml` | `.github/workflows/release.yml` |

Both are 6v6 hostage-rescue FPS gamemodes where hits, damage, scores, timers, the
hostage and the round state are decided by the server and the client only renders
the HUD and sends input. **Tactical MC** is the one to play: it is the rewrite that
adds the tactical HUD, the buy phase, GitHub-hosted maps and music, and a
release that builds itself.

## Download Tactical MC

Every push to `main` bumps the patch version and publishes a release. Nothing is
attached by hand.

| Asset | Use |
|---|---|
| [`tacticalmc-<v>-client.zip`](https://github.com/Meralchen/fpscraft/releases/latest) | **Client, minimal** - Prism/MultiMC instance. `Add Instance -> Import from zip`, sign in, play. Fabric API, MrCrayfish's Gun Mod, Framework, Forge Config API Port and the mod are inside. |
| [`tacticalmc-<v>-client-optimized.zip`](https://github.com/Meralchen/fpscraft/releases/latest) | **Client, full** - the same instance with **every mod from the original FPS Craft client**: Sodium, Iris, Sodium Extra, Simple Voice Chat, ragdolls, Better Combat, Emotecraft and the rest - 36 jars in all (the mod plus 35 mods). |
| [`tacticalmc-<v>-server.zip`](https://github.com/Meralchen/fpscraft/releases/latest) | **Prebuilt server** - unzip, set `eula=true`, `MEM=8G ./start.sh`. Fabric launcher, every jar (the mod plus the shared client/server mods), **all five maps already in `config/tacticalmc/content/maps/`**, tuned `server.properties` and the launch scripts. |
| `tacticalmc-<v>.jar` | The gamemode mod alone, for an existing Fabric 1.20.1 instance. |
| `SHA256SUMS.txt` | Checksums of the jar and all three packs. |

All three packs are Fabric Loader 0.16.14 on Minecraft 1.20.1 and need **Java 17
or newer** (21 recommended); the server launch scripts check for 17+.
The minimal client is the one to start with; the optimized client is for the
performance and visual mods the gamemode was built around. The server archive is
self-contained: the maps ship inside it, so `/fps map install <archive>` works
with no network at all.

## Play a map from the repository

The `maps/` and `music/` folders at the root of this repository are the content
folder for the mod: the server and the client read them at runtime, so a new map
is a file in this repository, not a new build.

```
/fps maps                         # synced archives, their sizes and arenas
/fps maps sync                     # pull maps/ from GitHub now
/fps map install <archive>         # unpack the map's world and build an arena on its spawn
/fps map install <x> <y> <z> <archive>   # same, for a world that records no spawn
/fps start <map-id>                # run the match on that arena
```

The server pack already contains the five map archives, so a fresh server can
install one immediately; the GitHub sync only fetches new files.

`/fps map install` unpacks the archive's world save into the server directory,
reads `level.dat` for the spawn, writes `config/tacticalmc/arenas/<map-id>.json`
and tells you the one thing left to do: set `level-name=<map-id>` in
`server.properties`, restart, then `/fps start <map-id>`. The generated arena is
the same JSON an authored map uses - edit the coordinates if you want a surveyed
layout rather than six-block rings around the spawn.

Music is client-side: the `music/` folder is downloaded into
`resourcepacks/TacticalMC-Music.zip` and played as background music, ducked for
the live round. Only `.ogg` files play (Minecraft cannot decode `.opus`), and the
`.opus` track in `music/` is skipped with a log line.

## Releases build themselves

```
push to main (tacticalmc/**, maps/**, music/**, packs)
  -> tacticalmc-auto-release.yml: build, bump mod_version, commit "Release tacticalmc-vX.Y.Z", tag, push
  -> tacticalmc-release.yml:      build the jar, both clients and the server pack, create the release, attach everything
```

`tacticalmc-v1.0.0` was made by hand; every version after it comes from that
chain. To release without a code change, run **Tactical MC auto release** from the
Actions tab.

## Build from source

```
cd tacticalmc
JAVA_HOME=/path/to/jdk21 ./gradlew build      # mod targets Java 17, the build needs JDK 21
python3 tools/build_packs.py                  # two client packs + server pack in tacticalmc/dist
```

`tools/build_packs.py` is offline: it takes the mod jar and the four dependency
jars from this repository. See `tacticalmc/README.md` for the code layout,
`tacticalmc/Done.md` for the build record and `docs/` for the original spec.

## Licensing

Tactical MC's code is in `tacticalmc/`; the gun mod, Fabric API and libraries in
the packs keep their own licences. The music folder contains generated royalty-free
tracks plus one recording that is not ours - check it before redistributing beyond
this repository.
