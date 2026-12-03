# Extracted maps

The archives in `maps/` are what the mod downloads and the server pack ships.
These are the same four worlds unpacked, so the maps can be browsed, diffed and
inspected on GitHub without a RAR/ZIP step and without a running server.

| Folder | Original archive | In-game name | Creator |
|---|---|---|---|
| `chalet/` | `maps/Chalet.zip` | Chalet (Alpine Chalet) | Building_Engine (terrain: YummyMacaroon) |
| `frutiger-aero-mall-1-1/` | `maps/FRUTIGER AERO MALL 1.1.zip` | Frutiger Aero Mall | ManoJauum (credits: Foxyisaway, BigBig.exe) |
| `frutiger-aero-spawn/` | `maps/frutiger-aero-spawn.zip` | Frutiger Aero Spawn | MarioKartWii |
| `gta-5-galaxy-super-yacht/` | `maps/gta-5-galaxy-super-yacht.zip` | GTA 5 Galaxy Super Yacht | Gerelion |

Every folder is a Minecraft world save: `level.dat` at the top, `region/`,
`DIM1/`, `DIM-1/` and so on inside. `session.lock`, `level.dat_old`, player data, stats and advancements were
removed when unpacking, so no player identifiers ship with the worlds; the map
itself (regions, dimensions, datapacks) is untouched.

The fifth source archive, the Post-Soviet Winter Neighborhood (`rus.zip`), is
not shipped and not extracted: every chunk in its region files is air, so no
playable world can be built from it.

## Sources

* Frutiger Aero Mall - <https://www.planetminecraft.com/project/frutiger-aero-mall/>
* Frutiger Aero Spawn - <https://www.planetminecraft.com/project/frutiger-aero-spawn/>
* GTA 5 Galaxy Super Yacht - <https://www.planetminecraft.com/project/gta-5-galaxy-super-yacht/>
* Chalet - <https://www.planetminecraft.com/project/alpine-chalet-4615443/> (Building_Engine; terrain by YummyMacaroon). The archive's `level.dat` was last saved on 2020-05-27, the day the map was published, and its icon is the snow path shown on that page.

## Using one

Copy a folder into the server directory under the map id the installer would
choose (`chalet`, `frutiger-aero-mall-1-1`, `frutiger-aero-spawn`,
`gta-5-galaxy-super-yacht`), set `level-name=<map-id>` in
`server.properties` and restart, then install the archive with `/b4c map install
<archive>` (which also unpacks the archive) or by hand. The archive route is the
supported one: it reads `level.dat` for the spawn and writes the arena JSON.
