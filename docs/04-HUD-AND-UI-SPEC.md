# 04 - HUD and UI specification

All coordinates are on a **1280x720 virtual canvas**. At 1280x720 with GUI scale
1 the canvas maps 1:1 to the framebuffer; at any other size the canvas is scaled
by `min(sw/1280, sh/720)` and centred, so every anchor below stays a fixed
fraction of the frame (`x/1280`, `y/720`).

Source labels: **brief** = stated in the written brief, **derived** = chosen here
from the reference frames in `docs/reference/frames/` and the notes in
`02-VIDEO-STUDY.md`.

## Fonts

| Use | Scale | Cap height at 1280x720 | Source |
|---|---:|---:|---|
| Body labels, kill feed, rows | 1.0 | 9 px | derived |
| Section labels, ammo reserve | 1.2 | 11 px | derived |
| Panel titles, team names | 1.4-1.6 | 13-14 px | derived |
| Big numbers (queue count, score) | 2.0-3.0 | 18-27 px | derived |
| Screen titles (MATCH FOUND, Round Won) | 3.2-11.0 | 29-99 px | measured: the round-end title is half the frame wide |

All text uses the vanilla bitmap font with a hard shadow, uppercase for
headings, sentence case for objective lines.

## Live HUD

| Element | Anchor | Geometry | Source |
|---|---|---|---|
| Team face strip, ALPHA | right edge at x=556, y=8 | 6 x 22 px faces, 3 px pad | derived |
| Team face strip, BRAVO | left edge at x=724, y=8 | 6 x 22 px faces | derived |
| Score tiles | x=568 and x=672, y=4 | 40 x 44 px, team colour top bar | derived |
| Round clock | centred x=640, y=12 | `m:ss`, scale 2.2, red under 15 s | brief: 3:00 `m:ss` |
| Alive counters | x=588 / x=692, y=52 | number + `ALIVE` | derived |
| Objective pill | x=24, y=28 | height 20, yellow icon, text at +25 | derived |
| Round banner | centred, y=150 | `TIME: 3:00` + `HOSTAGE RESCUE`, 280 px rule above/below | derived |
| Hearts | x=549, y=681 | 10 hearts, 8 px pitch, 9 px icons | brief: Minecraft hearts |
| Armour plates | x=633, y=681 | 10 plates, 7 px | brief: armour |
| Hotbar | x=549, y=698 | 182 x 22 px vanilla widget texture, 20 px slots | brief |
| Slot numbers | y=690, step 20 | 1-9, 50 % white | derived |
| Weapon name | right edge x=1256, y=636 | uppercase | derived |
| Magazine | right edge x=1256, y=650 | scale 2.0, red at 0 | derived |
| Reserve | right edge x=1256, y=674 | `/90`, scale 1.2, grey | derived |
| Kill feed | right edge x=1256, first row y=26 | 14 px row pitch, max 6, 220 px slide-in | derived |
| Crosshair | centre 640/360 | 4 arms, 3 px, 2 px gap | derived |
| Hit marker | centre | 4 corner ticks, red on headshot | derived |

The `TIME: 3:00` banner is drawn for the first 120 ticks of LIVE and is
suppressed while TAB is held and during ROUND_END.

## Queue / menu cards

| Element | Geometry | Source |
|---|---|---|
| Queue dim layer | full frame, `#B0000000` | derived |
| Queue panel | 640 x 330 at x=320, y=150, 4 px blue top rule | derived |
| Queue count | centred x=640, y=242, scale 3.0 | derived |
| Progress bar | x+80, y+170, width 480 x 10 px | derived |
| Command hints | x+80, y+200..282 | derived |
| Main menu panel | 470 x 520 at x=55, y=64 | derived |
| Main menu tabs | y=76, three 150 px tabs | brief: playlist tabs |
| Daily challenges | right panel at x=600, 250 x 98 | brief |
| Match found overlay | full dim `#E8101010`, title y=200, digit y=280 | brief: countdown |
| Map intro card | 900 x 420 at x=190, y=150, peels up from tick 45 | brief |
| Squad row | 6 faces per side, 54 px pitch, y+84 inside card | brief |
| Loadout rows | x=45, width 365, height 80, step 96, top 180 | derived |
| Class panels | x=465, width 240, heights 160/160/115 | derived |
| 3D operator | x=1020, y=600, scale 110 | brief |

## Scoreboard (TAB)

Full-frame dim `#C0000000`, then a 776 px panel at x=252, y=96. Header row 32 px,
team cards 68 px, six 38 px rows per side, 28 px faces. Columns: NAME, KDA,
SCORE, PING. Ping is red above 120 ms. Source: brief (columns), derived (metrics).

## Round end

Measured on the footage's own frame (2:27.5) and mapped onto the 1280x720
canvas: two centred lines, mixed case, white with the vanilla hard shadow - no
frame, no rule and no dim, the scene stays at full brightness. Title (`Round
Won`, `Round Lost`, or `Round Over` without a side) top y=272 at scale 12.5,
about half the frame wide; reason (`Hostage Rescued`, `Time Expired`, `Team
Eliminated`) top y=406 at scale 6. One quiet line carries the scoreline and
round number the brief asks for - `2 — 0   //   Round 2` at y=478, scale 2.6,
white at 90 %. The banner is on screen for 30 ticks, the footage's roughly 1.5 s:
fade in across the first 6 ticks, hold, and fade out across the last 6
(`RoundEndCard.VISIBLE_TICKS`,
`ENTRANCE_TICKS`, `EXIT_TICKS`); it does not move, and the rest of the 140-tick
ROUND_END runs with the live HUD alone. The 140-tick length has one owner,
`MatchPhase.ROUND_END`.

## Match end and celebration

Match end: `VICTORY`/`DEFEAT` at y=240, scoreline y=330, winning line-up of six
64 px faces at y=400. Celebration: 60 px letterbox bands, `VICTORY` in the lower
band, orbiting camera around the podium.

## Scaling check

| Resolution | GUI scale | Canvas scale | Expected |
|---|---:|---:|---|
| 1280x720 | 1 | 1.000 | pixel-identical to the table above |
| 1920x1080 | 1 | 1.500 | same fractions: e.g. hearts at x=823.5, y=1021.5 |

The reference frames used for the measurements are in `docs/reference/frames/`;
the shipped shots of the implemented UI are in `docs/screenshots/`.

## Measurements taken from the reference frames (2026-12-01 revision)

The frames in `docs/reference/frames/` are 1920x1080; the values below are
converted to the 1280x720 virtual canvas by multiplying by 2/3. They replace the
brief-derived offsets used by the first implementation.

| Element | Reference (1920x1080) | Canvas (1280x720) | Notes |
|---|---|---|---|
| Score strip, top edge | y = 8 | y = 4 | permanent in every live frame; Tab adds the roster |
| Head icon | ~34 px tall at 1280 scale | 34 | 6 per side, 2 px gap |
| Round clock | centred, `M:SS`, ~2.6x font | centre 640 | turns red under 15 s |
| Team scores | one tile either side of the clock | 30 px wide tiles | attacker left, defender right |
| Objective chip | x = 75, y = 55, 340x75 | x = 50, y = 36, 226x48 | cyan `Attack` + tick |
| Objective line | under the chip | y = 92 | `Rescue the hostage.` |
| LOADOUT title | x ~950, y ~40 | x = 633, y = 30 | 4x font |
| Class rows | x = 80, y = 270, 520x135, step 160 | x = 53, y = 168, 348x90, step 107 | five rows |
| Weapon panels | x = 710, w = 490 | x = 473, w = 327 | Primary, Secondary, Gadgets |
| Operator | x ~1500 | x = 1000 | 3D player, 120 units tall |
| Hotbar | 540 px wide, bottom edge y = 1075 | 364 px wide (2x vanilla), bottom y = 714 | hearts above, absorption right |
| Waypoint pin | label + range above a pin | 10x8 head, 11 px stem | drawn through walls |

Consequences for the implementation:

* the score strip is permanent; `ClientGameState.tabHeld` only adds the roster panel;
* the hotbar and hearts are drawn at 2x scale around the frame centre;
* the objective moved from a centred pill to the top-left chip;
* the kit issues no planks and the loadout screen no longer mentions them.
