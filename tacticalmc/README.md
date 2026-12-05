# B4C TaxtixleMC v017 — build and run

The gamemode mod and its server tooling. Start with the repository
[`README.md`](../README.md) for what the game is, the download packs and the
operator console; this file is the short version for working on the code.

## Requirements

| Piece | Version |
|---|---|
| Minecraft | 1.20.1 (Yarn `1.20.1+build.10`) |
| Fabric Loader | 0.16.14 |
| Fabric API | 0.92.x for 1.20.1 |
| Java | 17 or newer to run, 21 recommended |

## Build and test

```bash
cd tacticalmc
./gradlew build                  # jar in build/libs
./gradlew test --rerun-tasks     # full suite, including the admin console
```

## Run a server

```bash
./gradlew runServer              # single-level developer server
```

The first run accepts the EULA (`run-server/eula.txt`) and starts the lobby on
**25566** with the local game server on **25565**. Open
`http://127.0.0.1:25566/admin` for the operator console.

For the full five-map rotation, use the repository's `./start.sh` (or
`start.bat` on Windows), which builds the pack, unpacks it under `.b4c-runtime`
and launches one game server per map plus the lobby.

## Admin console

`com.tacticalmc.admin` serves the page and its JSON API from the matchmaking
coordinator:

- `AdminPage` loads `assets/tacticalmc/admin/console.html` from the jar.
- `AdminApi` routes `/admin/api/*`: rounds, queue, bans, maps and arenas,
  server properties, matchmaking config, logs and JVM state.
- `AdminState` persists bans and round history in
  `config/tacticalmc/admin-state.json`.
- `ServerProperties` edits a whitelist of `server.properties` keys in place,
  preserving comments and every other key.

The API is loopback-only; it can rewrite server files and ban players.

## Map authoring

`/b4c` is the in-game operator tree (permission level 2):

```
/b4c arena classify <world> <archive-or-folder>
/b4c arena setspawn hostage|attackers|defenders|extraction
/b4c arena setworldborder [radius]
/b4c arena intro pos <1-32>
/b4c arena check [arena]
/b4c map install <archive>
```

The same points can be edited from the console's **Maps & Spawns** tab.

## Release

```bash
cd tacticalmc
./gradlew build
python3 tools/build_packs.py --jar build/libs/b4c-taxtixlemc2-0.17.0.jar --out dist
```

The pack builder writes `SHA256SUMS.txt` and, with the default doc check,
`docs/generated/CLAIMS.md`, and refuses a build whose digests do not match
`README.md`.
