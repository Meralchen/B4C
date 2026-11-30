# 10 - Screenshot comparison

**No reference video frames exist in this repository**, so nothing here is a
side-by-side against ProfessorBiggy's video. The video was not reachable
(documented in `02-VIDEO-STUDY.md`). What *is* compared:

1. every captured frame against the written brief's screen list and the pixel
   tables in `04-HUD-AND-UI-SPEC.md`;
2. the 1280x720 capture set against the 1920x1080 capture set, to prove the HUD
   scales by fractions rather than by fixed pixels.

Both sets come from real client + real server runs; the log lines below are from
`evidence/logs/capture-1280.log` and `capture-1920.log`.

## Capture runs

| Run | Command flags | Frames | Client exit |
|---|---|---:|---:|
| 1280x720 | `-Dfpscraft.captureW=1280 -Dfpscraft.captureH=720` | 10/10 | **0** |
| 1920x1080 | `-Dfpscraft.captureW=1920 -Dfpscraft.captureH=1080` | 10/10 | **0** |

Server log for the 1280 run includes `MAP_INTRO: 11 bots placed on spawn pads`
and `/fps start request from Dev seats=12`.

## Frame-by-frame

| File | HUD phase at capture | Phase ticks | 1280 PNG | 1920 PNG | What to check |
|---|---|---:|---:|---:|---|
| `00-queue-real` | QUEUE | 567 / 615 | 240,717 B | 357,387 B | 0/12 counter, progress bar, command hints, arena behind |
| `01-main-menu` | menu screen | 0 | 51,558 B | 99,485 B | title, playlist tabs, five match rows, daily challenges, CHALET card |
| `02-hud-live` | LIVE | 17 / 15 | 394,794 B | 609 KB | team strip, 3:00 clock, 6/6 alive, objective, hearts, armour, hotbar, ammo |
| `03-match-found` | MATCH_FOUND | 9 / 8 | 131,113 B | 210,520 B | cyan title, countdown digit, two bars, map line |
| `04-map-intro` | MAP_INTRO | 33 / 32 | 121,894 B | 197,507 B | CHALET card, squad portraits, attackers/defenders bar |
| `04b-squad-intro` | MAP_INTRO | 55 / 54 | 436,677 B | 683,998 B | card peeling up, spawn pads and arena behind |
| `04c-squad-behind` | MAP_INTRO | 73 / 74 | 418,419 B | 712,420 B | card gone, hostage cabin and perimeter (squad off-frame) |
| `05-loadout-screen` | LOADOUT | 41 / 40 | 68,990 B | 126,769 B | five classes, weapon/gadget panels, 3D operator, 9 s countdown |
| `06-scoreboard` | LIVE + TAB | 27 / 26 | 238,486 B | 339,296 B | 12 rows, KDA, score, ping, dimmed frame |
| `07-round-end` | ROUND_END | 35 / 27 | 350,703 B | 552,675 B | ROUND WON, TEAM ELIMINATED, 1-0, round 1, HUD behind |

PNG byte counts for 1920 come from the same log (`frame=` lines); the exact
values are in `evidence/logs/capture-1920.log`.

## Composition against the brief

| Brief element | Frame | Verdict |
|---|---|---|
| Queue card with N/12, 6v6, mode | `00-queue-real` | present |
| Main menu with playlist tabs and daily challenges | `01-main-menu` | present |
| Match-found countdown between two bars | `03-match-found` | present; digit is `3`, bars are 420 px wide |
| Map intro card with map name and squads | `04-map-intro` | present, 6+6 portraits |
| Card peels back to show the squad pads | `04b`, `04c` | present; the bots themselves are outside the 04c camera angle |
| 10 s loadout, five classes, 3D operator | `05-loadout-screen` | present, countdown visible |
| Live HUD: team strip, timer, health/armour, ammo, kill feed | `02-hud-live` | present; no kill has happened yet, so the feed is empty |
| TAB board with name/KDA/score/ping | `06-scoreboard` | present, 6 rows per side |
| Round result over the live world | `07-round-end` | present, HUD still visible |
| Exact 1280x720 numbers | 1280 set | all frames are 1280x720 RGBA |
| 1920x1080 layout | 1920 set | all frames are 1920x1080 RGBA, uniform 1.5x layout |

## Scaling comparison

`evidence/comparisons/02-live-1280-vs-1920.png` and
`06-scoreboard-1280-vs-1920.png` put the 1280 frame next to the 1920 frame
downscaled to 1280. The HUD positions match: the team strip stays centred at the
top, the ammo block stays in the bottom-right corner, the scoreboard panel keeps
the same fraction of the frame. `evidence/contact-sheet-1280.png` and
`contact-sheet-1920.png` show all ten frames of each set.

## Known visual differences and gaps (not hidden)

* **No video comparison.** HUD offsets are derived from the brief's screen
  description; they are not measured from the video (see `02-VIDEO-STUDY.md`).
* `04c-squad-behind` is an arena establishing shot; the bots are not in frame at
  that orbit angle. Recorded in `DECISIONS.md`.
* `02-hud-live` shows the round banner (`TIME: 3:00`) over the cabin, as
  specified, and the ammo block reads `AK-47 31/90` (one round fired by the
  harness's aim step is not represented; the magazine value comes from the item
  stack at capture time).
* The kill feed is empty in `02` because no kill happened before the frame.
* The local player's skin is the offline default (`Dev`), so the loadout
  operator and the menu avatar are purple; this is a test-account artefact, not
  missing art.
* The 1280 queue frame was captured at night (the world clock before the match
  starts), while the match frames are day because `startMatch` sets time 1000 and
  clear weather. This is intentional and applies to both resolutions.

## Reproducing

See `tools/capture/README.md`. Two runs are required (one per resolution), and
the server must be restarted before each run. Both runs take about 90-150 s on
the software renderer; both end with `[CAPTURE] done` and exit status 0.
