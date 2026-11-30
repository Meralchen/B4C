# Arenas

Two ways to get an arena:

1. **Procedural (default).** `/fps start` or `/fps solo` builds the Chalet at
   `firstPlayer + (12, 0, 0)`, floor at the player's Y-1. `/fps arena` rebuilds
   it around you.
2. **Authored.** `/fps arena sample` writes
   `config/fpscraft/arenas/sample.json`; edit it to your map and run
   `/fps arena load <name>`.

## Authored arena format

```json
{
  "name": "CHALET",
  "mode": "HOSTAGE RESCUE",
  "center":     [0, 64, 0],
  "hostage":    [0, 65, 0],
  "extraction": [17, 65, 0],
  "podium":     [0, 65, 18],
  "extractionRadius": 3.5,
  "alphaSpawns": [[-5,65,11],[-3,65,11],[-1,65,11],[1,65,11],[3,65,11],[5,65,11]],
  "bravoSpawns": [[-5,65,-11],[-3,65,-11],[-1,65,-11],[1,65,-11],[3,65,-11],[5,65,-11]]
}
```

* `center` is used for the spectator camera and the celebration fallback.
* Spawns are feet positions. If a team has fewer than 6 spawns the list wraps.
* `extractionRadius` is in blocks (default 3.5).
* Points are absolute world coordinates; build the map first, then read the
  coordinates with F3 or `/execute positioned`.

## Importing a real 1.20.1 map

1. Stop the server and **back up `world/`**.
2. Copy the map folder into `world/` (or change `level-name` in
   `server.properties`).
3. Start the server once so 1.20.1 upgrades the region files.
4. Stand on the hostage spot and note coordinates, then fill in the JSON above.
5. `/fps arena load yourmap`, then `/fps start 12`.

A pre-1.20 map only opens after the server upgrades it, so never point the pack
at the source archive - copy, do not move.
