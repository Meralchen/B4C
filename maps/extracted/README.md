# Extracted maps

The archives in `maps/` are what the mod downloads and the server pack ships.
These are the same five worlds unpacked, so the maps can be browsed, diffed and
inspected on GitHub without a RAR/ZIP step and without a running server.

| Folder | Original archive | In-game name | Creator |
|---|---|---|---|
| `chalet/` | `maps/Chalet.rar` | Chalet | not recorded - open an issue if it is yours |
| `frutiger-aero-mall-1-1/` | `maps/FRUTIGER AERO MALL 1.1.zip` | Frutiger Aero Mall | ManoJauum (credits: Foxyisaway, BigBig.exe) |
| `frutiger-aero-spawn/` | `maps/frutiger-aero-spawn.zip` | Frutiger Aero Spawn | MarioKartWii |
| `gta-5-galaxy-super-yacht/` | `maps/gta-5-galaxy-super-yacht.zip` | GTA 5 Galaxy Super Yacht | Gerelion |
| `rus/` | `maps/rus.zip` | Post-Soviet Winter Neighborhood | yoj_i |

Every folder is a Minecraft world save: `level.dat` at the top, `region/`,
`DIM1/`, `DIM-1/` and so on inside. `session.lock`, `level.dat_old`, player data, stats and advancements were
removed when unpacking, so no player identifiers ship with the worlds; the map
itself (regions, dimensions, datapacks) is untouched.

## Sources

* Frutiger Aero Mall - <https://www.planetminecraft.com/project/frutiger-aero-mall/>
* Frutiger Aero Spawn - <https://www.planetminecraft.com/project/frutiger-aero-spawn/>
* GTA 5 Galaxy Super Yacht - <https://www.planetminecraft.com/project/gta-5-galaxy-super-yacht/>
* Post-Soviet Winter Neighborhood - <https://www.planetminecraft.com/project/post-soviet-winter-neighborhood/>
* Chalet - shared with this repository; the archive records no author.

## Using one

Copy a folder into the server directory under the map id the installer would
choose (`chalet`, `frutiger-aero-mall-1-1`, `frutiger-aero-spawn`,
`gta-5-galaxy-super-yacht`, `rus`), set `level-name=<map-id>` in
`server.properties` and restart, then write the arena with `/fps map install
<archive>` (which also unpacks the archive) or by hand. The archive route is the
supported one: it reads `level.dat` for the spawn and writes the arena JSON.
