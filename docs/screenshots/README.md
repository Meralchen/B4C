# Client screenshots

Real Minecraft 1.20.1 client frames with the mod loaded, saved with the game's
own screenshot code (`ScreenshotRecorder`). No photo of a screen.

Regenerate and check everything with:

```
tools/headless/setup.sh wayland-1      # shim + one Weston instance
tools/capture-and-check.sh             # 1280x720, then the checker
tools/capture-and-check.sh --live      # one real match
python3 tools/check-screens.py         # 9 + 9 desktop frames, sizes, blank test
```

The checker reads `docs/screenshots/` and `docs/screenshots/1920/`, fails on a
missing file, a wrong size or a nearly blank frame, and writes side-by-side
sheets against the reference frames to `docs/screenshots/compare/`.

## 1280x720, GUI scale 1

Captured 2026-12-10, run started 15:13:35.

| File | Captured | Reference frame | What it shows |
|---|---|---|---|
| `01-title-screen.png` | 15:13:35 | f0001, 0:00 | Title screen: forest, shield, stone menu, footer |
| `02-lobby.png` | 15:13:36 | f0001, 0:00 | MULTIPLAYER lobby: tabs, stone stack, queue panel, map card |
| `03-match-found.png` | 15:13:38 | f0001, 0:00 | MATCH FOUND, countdown digit inside the cyan bar |
| `04-loadout.png` | 15:13:42 | f0002 0:05, f0073 6:00 | LOADOUT: classes, guns, gadgets with counts, READY |
| `05-hud.png` | 15:13:43 | f0005 0:20, f0014 1:05 | HUD: strip, score, clock, "4 vs 6", feed, hearts, objective |
| `06-killcam.png` | 15:13:44 | f0006 0:25, f0103 8:30 | Killcam: scope ring, skull, red victim name, "Killed by:" |
| `07-round-end.png` | 15:13:45 | f0030 2:25 | "Round Lost / Team Eliminated" only, HUD stays, no dim |
| `08-final-kill.png` | 15:13:49 | f0031 2:30 | FINAL KILL below the head strip |
| `09-victory-stage.png` | 15:13:52 | f0108 8:55 | CELEBRATION: letterbox bands and VICTORY |

The round card now shows **only** the title and the reason. The score line
"1 — 1 // Round 2" was removed after checking frame f0030: the footage has no
such line.

## 1920x1080, GUI scale 2

Captured 2026-12-10 from 15:16:47, same nine surfaces, in
`docs/screenshots/1920/`. The layout canvas is 1280x720 and is scaled up by
1.5; the frames show the same margins and no clipped text. The bitmap font is
scaled, so edges are blockier than at native size — that is the font, not a
layout fault.

## Frames from a real match

| File | Captured | Reference frame |
|---|---|---|
| `real-match-lobby.png` | 15:09:41 | f0001 0:00 |
| `real-match-match-found.png` | 15:09:43 | f0001 0:00 |

Queue, ticket, seat and map came from the real coordinator and the local chalet
server. `real-match-loadout.png` is older (07:43) and still valid.

## Death screen inside a match

The vanilla "You Died" screen must not appear. Two layers handle it now:

1. `DeathScreenMixin` cancels `MinecraftClient.setScreen(DeathScreen)` while a
   match session is active.
2. `TacticalClient` replaces any death screen that still appears with
   `MatchDeathScreen`, an empty screen that draws nothing. Clearing the screen
   alone does not work: the client puts the death screen back on the next tick.

The live log shows both layers firing:

```
[B4C] setScreen(DeathScreen) inMatchSession=true
[B4C] replaced the vanilla death screen inside a match
```

No frame yet shows a death **after** this fix: every death in the capture runs
happened during the loadout phase or as the last player of the round, before
the run reached the killcam stage.

## How the client runs without a GPU

The VM has no GPU and no X server. Ubuntu's Xvfb exposes GLX but returns no
GLX framebuffer configs (no DRI2 screen), so the client stops with
`GLFW error 65542`. Xorg with the `dummy` driver has the same gap.

The working path is a headless Wayland compositor with Mesa's software
renderer; `tools/headless/` holds the parts:

- `env.sh`: library paths, llvmpipe, Mesa's EGL vendor file and the path rules.
- `xkbshim.c`: preloaded shim that rewrites Weston's absolute `/usr/lib` paths
  to `~/tools/x11` and replaces the hard-coded `xkbcomp` call.
- `setup.sh`: builds the shim, starts one Weston instance on a socket.

One Weston instance serves one client. Start a new socket for every run, or the
next client hangs while GLFW waits for a surface.

## Known gaps

- No live killcam frame and no live six-seat podium frame yet. The capture runs
  hit deaths during LOADOUT or as the last player alive, and the client froze at
  GLFW start on several reruns.
- `05c-death-live.png` from an earlier run still shows the old death screen and
  is not part of this set.
