# Client screenshots

Real Minecraft 1.20.1 client frames with the mod loaded, saved with the game's
own screenshot code (`ScreenshotRecorder`). No photo of a screen.

Regenerate and check everything with:

```
tools/headless/setup.sh wayland-1      # shim + one Weston instance
tools/capture-and-check.sh             # staged surfaces, then the checker
tools/capture-and-check.sh --live      # one real match; needs the server running
python3 tools/check-screens.py         # 10 + 10 desktop frames, sizes, blank test
```

The checker reads `docs/screenshots/` and `docs/screenshots/1920/`, fails on a
missing file, a wrong size or a nearly blank frame, and writes side-by-side
sheets against the reference frames to `docs/screenshots/compare/`.

## 1280x720

Frames 02 to 10 come from real matches on 2026-12-17, queued through the real
coordinator and played on the local chalet server. Nothing is injected: the
client sends its own queue, loadout, ready and spawn-ready packets, and every
frame is a state the server really reached. `01-title-screen.png` is the plain
start screen of the staged capture (2026-12-11 20:18); the title screen did not
change since.

| File | Captured | Reference frame | What it shows |
|---|---|---|---|
| `01-title-screen.png` | 2026-12-11 20:18 | f0001, 0:00 | Title screen: forest, shield, stone menu, footer |
| `02-lobby.png` | 13:12 | f0001, 0:00 | MULTIPLAYER lobby: tabs, stone stack, queue panel, map card |
| `03-match-found.png` | 13:12 | f0001, 0:00 | MATCH FOUND, countdown digit inside the cyan bar |
| `04-loadout.png` | 13:12 | f0002 0:05, f0073 6:00 | LOADOUT: classes, guns, gadgets with counts, READY |
| `05-hud.png` | 13:13 | f0005 0:20, f0034 2:45 | HUD: strip, score, clock, "6 vs 6", feed, hearts, objective line |
| `06-killcam.png` | 13:13 | f0006 0:25, f0103 8:30 | Killcam on the local player's death by a Slime: client replay of the last six seconds, dark scope, skull, red victim name, "Killed by: Slime" |
| `07-round-end.png` | 13:03, match of the first run | f0030 2:25 | "Round Lost / Team Eliminated" after the killcam, head strip stays, no dim |
| `08-final-kill.png` | 13:13 | f0031 2:30 | FINAL KILL below the head strip |
| `09-victory-stage.png` | 13:17 | f0108 8:55 | CELEBRATION: six BRAVO winners on the stage, name labels, DEFEAT (our side lost) |
| `10-career.png` | 13:17 | f0001, 0:00 | Lobby CAREER tab after the match returned to the lobby: two finished rounds (12-17 chalet, L, 0/1) from `CareerS2CPacket` |

The 13:12 match (`cd9337b2`, Player333, 13:12 to 13:17) played two rounds and
ended 0-2 for the local side (round 1 TEAM ELIMINATED, round 2 TIME EXPIRED).
Two frames come from the runs around it:

- `07-round-end.png` is from the 13:03 match (Player325), where the local
  death ended the round: the killcam ran first and the card was still on
  screen at the capture tick. In the 13:12 match the death came ten seconds
  before ROUND_END; the card plays its 90 ticks right after the replay, so it
  was gone at the tick-130 capture (the frame shows the strip alone).
- `10-career.png` was taken after `[B4C] match over; returning to the lobby`:
  the client switched to the CAREER tab with the screen's own mouse handler,
  and the panel reads the list the server sent with `CareerS2CPacket`.

The round card shows **only** the title and the reason. The score line
"1 — 1 // Round 2" was removed after checking frame f0030: the footage has no
such line.

## 1920x1080

Captured 2026-12-17 in `docs/screenshots/1920/` with
`-Dtacticalmc.capture.width=1920 -Dtacticalmc.capture.height=1080
-Dtacticalmc.capture.guiScale=2`. `01-title-screen.png` is the plain start
screen of the staged capture (2026-12-11 20:16); the title screen did not
change since.

Frames 02 to 05, 08 and 09 come from the 13:32 match (`e6819634`, Player848,
0-2). `06-killcam.png` is from the 13:18 match (Player961): the death by a
Slime came during a live round, so the scope is clean with no head strip
behind it. `07-round-end.png` and `10-career.png` are from the 13:32 match,
where the death ended round 1, so the card came after the replay and the
career list holds the two rounds. The layout canvas is 1280x720 and is scaled
up by 1.5; the frames show the same margins and no clipped text. The bitmap
font is scaled, so edges are blockier than at native size — that is the font,
not a layout fault.

## Real-match frames

Four real matches on 2026-12-17 produced the two sets:

- 13:03 (`Player325`): killcam on the last death of the round, the
  post-killcam round card and FINAL KILL. `07-round-end.png` comes from it.
- 13:12 (`Player333`, `cd9337b2`): the death at 13:13:02 by a Slime,
  `05c-death-live.png` at the death tick with no vanilla "You Died" screen,
  `06-killcam.png` on that death (the client's own six seconds, "Killed by:
  Slime"), the 0-2 match end with CELEBRATION (`09-victory-stage.png`) and the
  return to the lobby with `10-career.png`.
- 13:18 (`Player961`): the clean 1920 killcam (`06-killcam.png`).
- 13:32 (`Player848`, `e6819634`): the rest of the 1920 set, including the
  round card after the replay and the CAREER tab.

The three older `real-match-*.png` frames (2026-12-10 07:43 and 15:09) still
show the real coordinator and game server handing out a match; they are kept
as the earlier proof of the queue path.

## Death screen inside a match

The vanilla "You Died" screen must not appear. Two layers handle it:

1. `DeathScreenMixin` cancels `MinecraftClient.setScreen(DeathScreen)` while a
   match session is active.
2. `TacticalClient` replaces any death screen that still appears with
   `MatchDeathScreen`, an empty screen that draws nothing. Clearing the screen
   alone does not work: the client puts the death screen back on the next tick.

The 2026-12-17 logs show both layers firing on a real death:

```
[B4C] setScreen(DeathScreen) inMatchSession=true
[B4C] replaced the vanilla death screen inside a match
```

`05c-death-live.png` is that death tick and `06-killcam.png` is the replay
that follows, both with no "You Died" screen.

## How the client runs without a GPU

The VM has no GPU and no X server. Ubuntu's Xvfb exposes GLX but returns no
GLX framebuffer configs (no DRI2 screen), so the client stops with
`GLFW error 65542`. Xorg with the `dummy` driver has the same gap.

The working path is a headless Wayland compositor with Mesa's software
renderer; `tools/headless/` holds the parts:

- `env.sh`: library paths, llvmpipe, Mesa's EGL vendor file and the path rules.
- `xkbshim.c`: preloaded shim that rewrites Weston's absolute `/usr/lib` paths
  to `~/tools/x11` and replaces the hard-coded `xkbcomp` call.
- `setup.sh`: builds the shim, starts one Weston instance on a socket with
  `--idle-time=0`, and checks the socket.

**The Weston idle timer was the freeze.** Weston fades the screen to black
after 300 seconds without input. A headless run never sends input, so five
minutes in the screen went inactive and the compositor stopped sending frame
callbacks; the next `glfwSwapBuffers` on the render thread waited for one and
blocked forever. The stack showed the render thread RUNNABLE in
`glfwSwapBuffers` while the mod threads were idle. `setup.sh` now passes
`--idle-time=0`; the 13:02 and 13:32 live runs both went past the six-minute
mark, returned to the lobby (`[B4C] match over; returning to the lobby`) and
finished.

One Weston instance serves one client. Start a new socket for every run, or
the next client hangs while GLFW waits for a surface.

## Known gaps

- `01-title-screen.png` in both sets is the staged start screen, not a frame
  of a match; the title screen has not changed since it was captured.
- The winners camera is closer than before but still wider than the reference,
  which frames the six players chest-high.
- `07-round-end.png` at 1280 is from the 13:03 match, not the 13:12 match the
  other 1280 frames come from; see the note above.
- The CAREER rows show the player's running match kills and deaths at the end
  of each round, so the two rows of one match read the same (0 / 1).
