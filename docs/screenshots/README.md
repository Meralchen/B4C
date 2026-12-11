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

Captured 2026-12-11, run started 20:15. The HUD follows the footage at 2:45:
one small objective line under the head strip, no round banner in the live
frame, and the killcam draws its own dark scope over black bands with no in-match
HUD behind it.

| File | Captured | Reference frame | What it shows |
|---|---|---|---|
| `01-title-screen.png` | 15:13:35 | f0001, 0:00 | Title screen: forest, shield, stone menu, footer |
| `02-lobby.png` | 15:13:36 | f0001, 0:00 | MULTIPLAYER lobby: tabs, stone stack, queue panel, map card |
| `03-match-found.png` | 15:13:38 | f0001, 0:00 | MATCH FOUND, countdown digit inside the cyan bar |
| `04-loadout.png` | 15:13:42 | f0002 0:05, f0073 6:00 | LOADOUT: classes, guns, gadgets with counts, READY |
| `05-hud.png` | 20:15 | f0005 0:20, f0034 2:45 | HUD: strip, score, clock, "4 vs 6", feed, hearts, objective line |
| `06-killcam.png` | 20:39, real match | f0006 0:25, f0103 8:30 | Killcam: client replay of the last six seconds, dark scope, skull, red victim name, KILLCAM label |
| `07-round-end.png` | 15:13:45 | f0030 2:25 | "Round Lost / Team Eliminated" only, HUD stays, no dim |
| `08-final-kill.png` | 15:13:49 | f0031 2:30 | FINAL KILL below the head strip |
| `09-victory-stage.png` | 20:43, real match | f0108 8:55 | CELEBRATION: six winners on the stage, name labels, DEFEAT (our side lost) |

The round card now shows **only** the title and the reason. The score line
"1 — 1 // Round 2" was removed after checking frame f0030: the footage has no
such line.

## 1920x1080, GUI scale 2

Captured 2026-12-10 from 15:16:47, same nine surfaces, in
`docs/screenshots/1920/`. Frames 02 to 09 come from the real match on
2026-12-11 at 21:37 (before the round card, the winners camera and CAREER
changed), captured with
`-Dtacticalmc.capture.width=1920 -Dtacticalmc.capture.height=1080
-Dtacticalmc.capture.guiScale=2`; `01-title-screen.png` is the plain start
screen of the same client and shows no posed scene. The layout canvas is 1280x720 and is scaled up by
1.5; the frames show the same margins and no clipped text. The bitmap font is
scaled, so edges are blockier than at native size — that is the font, not a
layout fault.

## Real-match frames

The round from 2026-12-11, 20:39 came from the coordinator with bot fill and
ended 0-2. Three frames are from it:

- `05c-death-live.png`, 20:39:43: the death tick, no vanilla "You Died" screen.
- `06-killcam.png`, 21:25:32: the killcam that starts on that death. The slime
  has no server replay, so this is the client's own recording of the last six
  seconds; the scope, the label and the nearby figures come from that track.
  The server sends the killer's name with the death, so the line reads
  "Killed by: Slime" instead of a dash.
- `09-victory-stage.png`, 20:43:20: the CELEBRATION with the six BRAVO winners
  on the stage. Our side lost, so the band says DEFEAT.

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

- The 1920x1080 set is from 21:37, before the card, the winners camera and
  CAREER changed; only the 1280x720 set is current.
- No CAREER frame yet: the capture client hung after the match disconnect, so
  it never reached the lobby with history. `02-lobby.png` shows the empty
  panel.
- The winners camera is closer than before but still wider than the reference,
  which frames the six players chest-high.
- The capture client still lands on the world surface in some runs, even with
  the round-start teleport repeated one and three seconds into the round. The
  20:39 run started in the arena (the death was at y=-60), so the fix works
  sometimes; the cause on the client side is not found yet.
