# Reference frames from the source footage

These PNGs are frames of the gameplay video the gamemode recreates, supplied as a
album supplied by the project owner:
(album link removed)

| Property | Value |
|---|---|
| Duration | 9:01 |
| Video | 1920x1080, H.264, 30 fps, ~4.0 Mbit/s |
| Audio | AAC-LC stereo 44.1 kHz |

The earlier attempt to study this video only produced notes from the written
brief, because every YouTube/Piped front end was bot-gated. The shared album
served the file directly, so the frames here are real video frames rather than
reconstructions.

## How they were produced

`youtube-dl`-style tooling was not needed: the album's photo page exposes the
video stream. Download, then extract every frame at 30 fps with a scaled copy for
survey sheets:

```bash
# full-quality stream (281 MB) from the album's `=m37` variant
curl -L -A "Mozilla/5.0" "<album image url>=m37" -o video.mp4

# every frame, 320 px wide, for automated analysis (16,231 frames)
ffmpeg -i video.mp4 -vf "fps=30,scale=320:-1" -q:v 6 all/%05d.jpg

# one full-resolution frame at a time
ffmpeg -ss 8 -i video.mp4 -frames:v 1 frames/ref-00-loadout.png
```

Frame numbering in `all/` is 1-based (`00001.jpg` is t=0.00 s), so frame *n* is at
`(n - 1) / 30` seconds. The video was analysed frame by frame: the 16,231 scaled
frames were scanned to locate each UI state, then the exact full-resolution frame
was extracted and, for measuring, overlaid with a 40 px grid (200 px lines
labelled with their pixel coordinate).

## Committed frames

| File | Time | What it shows |
|---|---|---|
| `ref-00-loadout.png` | 0:08 | The `Attack` chip, `Rescue the hostage.`, the LOADOUT title, five stone class rows (Assault, Recon, Assassin, Sniper, Heavy), the Primary / Secondary / Gadgets panels and the 3D operator |
| `ref-01-tab-scoreboard.png` | 5:40 | The Tab overlay: both squads' heads flush to the top edge, team scores either side of the round clock, vanilla hearts and a 2x hotbar |
| `ref-02-final-kill.png` | 2:20 | The `FINAL KILL` banner and the `Hostage` waypoint pin drawn through a wall |
| `ref-03-gameplay.png` | 3:20 | Wall textures, interior lighting and the scale of the weapon model in first person |
| `ref-04-killcam.png` | 4:20 | The `KILLCAM` band over the killer's view |
| `ref-00-loadout-grid.png`, `ref-01-tab-scoreboard-grid.png` | — | The same frames with the 40 px measuring grid |
| `ref-05-lobby.png` | 0:01 | Custom MULTIPLAYER lobby: PLAY / WEAPONS / CAREER / STORE tabs, Quick Match / Deathmatch / Competitive / Practice Range / Custom Game, Daily Challenges, level badge and head |
| `ref-06-match-found.png` | 0:02 | MATCH FOUND banner with the 3-2-1 countdown over the lobby |
| `ref-07-chalet-intro.png` | 0:07 | CHALET / HOSTAGE intro card with ATTACKERS vs DEFENDERS |
| `ref-08-tab-roster.png` | 0:17 | Tab roster: NAME / KDA / SCORE / PING for both teams, strip still visible behind it |
| `ref-09-death-marker.png` | 0:35 | Skull + dead player name marker at the elimination spot |
| `ref-10-house-map.png` | 2:34 | HOUSE / HOSTAGE intro - the second map |
| `ref-11-drone.png` | 4:00 | `Drone unlocked!` killstreak banner with a kill feed |
| `ref-12-yacht-map.png` | 5:56 | YACHT / HOSTAGE intro - the third map |

All frames come from the same 1080p capture, so pixel coordinates in `docs/04`
are quoted at 1920x1080 and converted to the mod's 1280x720 virtual canvas by
multiplying by 2/3.
