# b4c-taxtixlemc2 2.0.0 — evidence from the published assets

Proof that the jars on the release page are the ones that were played. Every
file here was produced by starting the **published** server pack and the
**published** optimized client pack in fresh directories, with two clients on
two X displays, and touching nothing but the game's own screens.

Layout, one directory per chooser label:

```
random/    RANDOM (the coordinator dealt the map)
chalet/    CHALET chosen from the deployment card
mall/      FRUTIGER AERO MALL chosen from the deployment card
spawn/     FRUTIGER AERO SPAWN chosen from the deployment card
yacht/     GTA 5 GALAXY SUPER YACHT chosen from the deployment card
```

Each directory holds:

* `boot.txt` — the per-map boot verdict lines from the server that hosts it.
* `match.log` — the ticket/seat lines, round live, pickup, carry, rescue,
  round end and the match-end reason.
* `chooser.png` — the lobby with that label on the deployment card and the
  readiness line.
* `hud.png` — the live objective HUD on that map.
* `round-end.png` — the round-end board after the rescue.

The release digests these were played from are in the release body and in
`SHA256SUMS.txt` in the assets.
