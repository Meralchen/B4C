# 10 - Screenshot comparison

> **Status 2026-12-01 - these captures predate the HUD revision.** The images in
> `evidence/` were taken before the scoresheet moved to the Tab overlay, before
> the objective pins were added, before the hotbar was doubled in size and before
> the MrCrayfish's Gun Mod loadout existed. They still prove the capture pipeline
> (harness frame sync, exit code 0, exact frame sizes) and they still match the
> general composition, but they do not show the current HUD. The reference frames
> now sit in `docs/reference/frames/` and the measured differences are recorded in
> `docs/04` and `docs/02`; a fresh capture run is outstanding.
>

**No reference video frames exist in this repository**, so nothing here is a
side-by-side against ProfessorBiggy's video. The video was not reachable
(documented in `02-VIDEO-STUDY.md`). What *is* compared:

1. every captured frame against the written brief's screen list and the pixel
   tables in `04-HUD-AND-UI-SPEC.md`;
2. the 1280x720 capture set against the 1920x1080 capture set, to prove the HUD
   scales by fractions rather than by fixed pixels.

Both sets come from real client + real server runs on this machine; the numbers
below are copied from `evidence/logs/capture-1280.log` and `capture-1920.log`,
which carry the `frame=` line for every PNG.

## Capture runs

| Run | Flags | Frames | Client exit |
|---|---|---:|---:|
| 1280x720 | `-Dfpscraft.captureW=1280 -Dfpscraft.captureH=720` | 11/11 | **0** |
| 1920x1080 | `-Dfpscraft.captureW=1920 -Dfpscraft.captureH=1080` | 11/11 | **0** |
| natural round | as 1280 plus `-Dfpscraft.naturalRound=true` | 10/10 | **0** |

The natural round is a separate run in which the harness never sends
`/fps endround`: the round ran on the server clock and ended by itself with
`TIME EXPIRED 0-1` at 3602 ticks of LIVE (`evidence/logs/capture-natural.log`).
Bots are deliberately passive (they hold pads and the hostage, they do not
hunt), so a timeout is the expected natural ending; it proves the round clock,
the defender win condition and the ROUND_END transition without admin hooks.
Round 1 and then round 2 of the standard run are ended with the host hook, so
the 2-0 match end is reachable in one session; `08-match-end` is the result.

## Frame-by-frame

| File | HUD phase at capture | Phase ticks 1280 / 1920 | 1280 PNG | 1920 PNG | What to check |
|---|---|---:|---:|---:|---|
| `00-queue-real` | QUEUE | 401 / 419 | 345,857 B | 361,211 B | 0/12 counter, progress bar, command hints, arena behind |
| `01-main-menu` | menu screen | 0 | 51,558 B | 99,464 B | title, playlist tabs, five match rows, daily challenges, CHALET card |
| `03-match-found` | MATCH_FOUND | 6 / 8 | 279,035 B | 211,237 B | cyan title, countdown digit, two bars, map line |
| `04-map-intro` | MAP_INTRO | 32 / 32 | 126,112 B | 198,045 B | CHALET card, 12 squad portraits, attackers/defenders bar |
| `04b-squad-intro` | MAP_INTRO | 52 / 56 | 407,203 B | 756,714 B | card over the arena, barricades and pads behind |
| `04c-squad-behind` | MAP_INTRO | 72 / 74 | 432,154 B | 712,570 B | card gone, hostage cabin and perimeter (squad off-frame) |
| `05-loadout-screen` | LOADOUT | 40 / 40 | 68,932 B | 126,777 B | five classes, weapon/gadget panels, 3D operator, 9 s countdown |
| `02-hud-live` | LIVE | 4 / 14 | 396,023 B | 625,912 B | team strip, 3:00 clock, 6/6 alive, objective, hearts, armour, hotbar, ammo panel `30`/`90` |
| `06-scoreboard` | LIVE + TAB | 20 / 30 | 237,710 B | 381,171 B | 12 rows, KDA, score, ping, dimmed frame |
| `07-round-end` | ROUND_END | 24 / 31 | 351,275 B | 558,730 B | ROUND WON, TEAM ELIMINATED, 1-0, round 1, HUD behind |
| `08-match-end` | MATCH_END | 15 / 24 | 253,896 B | 395,059 B | VICTORY 2-0, winning squad listed, HUD hidden |

## Composition against the brief

| Brief element | Frame | Verdict |
|---|---|---|
| Queue card with N/12, 6v6, mode | `00-queue-real` | present |
| Main menu with playlist tabs and daily challenges | `01-main-menu` | present |
| Match-found countdown between two bars | `03-match-found` | present; digit is `3`, bars are 420 px wide |
| Map intro card with map name and squads | `04-map-intro` | present, 6+6 portraits from the live roster |
| Card peels back to show the arena | `04b`, `04c` | present; bots are on pads outside this camera angle |
| 10 s loadout, five classes, 3D operator | `05-loadout-screen` | present, countdown visible |
| Live HUD: team strip, timer, health/armour, ammo, kill feed | `02-hud-live` | present; no kill has happened yet, so the feed is empty |
| TAB board with name/KDA/score/ping | `06-scoreboard` | present, 6 rows per side |
| Round result over the live world | `07-round-end` | present, HUD still visible |
| Match result | `08-match-end` | present, VICTORY 2-0 |
| Exact 1280x720 numbers | 1280 set | all frames are 1280x720 RGBA |
| 1920x1080 layout | 1920 set | all frames are 1920x1080 RGBA, uniform 1.5x layout |

## Scaling comparison

`evidence/comparisons/02-live-1280-vs-1920.png` and
`06-scoreboard-1280-vs-1920.png` put the 1280 frame next to the 1920 frame
downscaled to 1280. The HUD positions match: the team strip stays centred at the
top, the ammo panel stays in the bottom-right corner, the scoreboard panel keeps
the same fraction of the frame. `evidence/contact-sheet-1280.png` and
`contact-sheet-1920.png` show all eleven frames of each set.

## Known visual differences and gaps (not hidden)

* **No video comparison.** HUD offsets are derived from the brief's screen
  description; they are not measured from the video (see `02-VIDEO-STUDY.md`).
* `04c-squad-behind` is an arena establishing shot; the bots stand on pads
  outside that orbit angle, and the `04-map-intro` beat shows them only as
  roster portraits. Recorded in `DECISIONS.md`.
* The kill feed is empty in `02` because no kill happened before the frame.
* `08-match-end` is reached after forcing round 2; round 1 is forced too in the
  standard run. The natural run (above) covers an unforced round end.
* The local player's skin is the offline default (`Dev`), so the loadout
  operator and menu avatar are purple; this is a test-account artefact, not
  missing art.
* The 1280 queue frame is captured at the world's night clock before the match
  starts; match frames are day because `startMatch` sets time 1000 and clear
  weather. Both resolutions behave the same.

## Reproducing

See `tools/capture/README.md`. Two runs are required (one per resolution), and
the server must be restarted before each run. Each run takes about 100-150 s on
the software renderer and ends with `[CAPTURE] done` and exit status 0.
