# Client screenshots

Real Minecraft 1.20.1 client frames with the mod loaded, 1280x720, saved with
the game's own screenshot code (`ScreenshotRecorder`). No photo of a screen.

Regenerate and check them with:

```
tools/capture-and-check.sh          # the nine surface frames below
tools/capture-and-check.sh --live   # one real match, needs the server running
```

## The nine surfaces

Captured 2026-12-10, run started 08:41:53.

| File | Captured | Reference frame | What it shows |
|---|---|---|---|
| `01-title-screen.png` | 08:41:53 | f0001, 0:00 | B4C title screen: forest, shield, stone menu, footer |
| `02-lobby.png` | 08:41:55 | f0001, 0:00 | MULTIPLAYER lobby: tabs, stone stack, queue panel, map card |
| `03-match-found.png` | 08:41:56 | f0001, 0:00 | MATCH FOUND, big countdown digit inside the cyan bar |
| `04-loadout.png` | 08:42:07 | f0002 0:05, f0073 6:00 | LOADOUT: classes, guns, gadgets with counts, READY |
| `05-hud.png` | 08:42:08 | f0005 0:20, f0014 1:05 | HUD: head strip, score, clock, "4 vs 6", feed, hearts, objective |
| `06-killcam.png` | 08:42:09 | f0006 0:25, f0103 8:30 | Killcam: scope ring, skull, red victim name, "Killed by:" line |
| `07-round-end.png` | 08:42:10 | f0030 2:25 | "Round Lost" card, strip and feed stay on screen, no dim |
| `08-final-kill.png` | 08:42:14 | f0031 2:30 | FINAL KILL below the head strip |
| `09-victory-stage.png` | 08:42:18 | f0108 8:55 | CELEBRATION: letterbox bands and VICTORY over the world |

## Frames from a real match

Queue, ticket and seats came from the real coordinator; the match ran on the
local chalet server.

| File | Captured | Reference frame |
|---|---|---|
| `real-match-lobby.png` | 07:37:00 | f0001 0:00 |
| `real-match-match-found.png` | 07:37:02 | f0001 0:00 |
| `real-match-loadout.png` | 07:43:01 | f0002 0:05 |

That match (`43b32cdc…`) ran lobby, MATCH FOUND, two rounds with bot fill,
round end, FINAL KILL, MATCH_END and CELEBRATION, and closed the arena itself.
The loadout frame shows the server's own class and weapon lists.

## How the client runs without a GPU

The VM has no GPU and no X server. Ubuntu's Xvfb exposes GLX but returns **no
GLX framebuffer configs** (no DRI2 screen), so the client stops with
`GLFW error 65542/65545`. Xorg with the `dummy` driver has the same gap.

The working path is a headless Wayland compositor with Mesa's software
renderer:

1. `weston --backend=headless-backend.so --renderer=pixman --width=1280 --height=720 --socket=wayland-N`
   (Weston, its shell modules and libraries sit in `~/tools/x11`; a small
   `LD_PRELOAD` shim remaps the absolute module paths).
2. Mesa 24.0.5 `libEGL_mesa` + `swrast_dri` (llvmpipe), with
   `LIBGL_ALWAYS_SOFTWARE=1`, `LIBGL_DRIVERS_PATH` and
   `__EGL_VENDOR_LIBRARY_FILENAMES` pointing at that tree.
3. `./gradlew runClient` with `WAYLAND_DISPLAY`, `XDG_RUNTIME_DIR` and
   `-Dtacticalmc.capture=true -Dtacticalmc.captureDir=<dir>`.

GLFW 3.4 takes Wayland and creates a 3.2 core context on llvmpipe.
`WindowMixin` skips the window icon, which Wayland cannot set and which
otherwise aborts start-up. One Weston instance serves one client; start a new
socket for each run, or the next client hangs at GLFW init.

## What is staged

Title, lobby and MATCH FOUND are the plain screens of a normal client run. The
other six come after the client joined the live chalet world, but the match
packets (phase, score, rows, feed, killcam frames, winner row) are built
in-process by the harness: they prove the rendering, not a played round. The
`real-match-*` frames are the opposite: real packets, real round, no staging.

## Known gaps

- The real match produced no live killcam frame: the player was the last one
  alive on their side and the round ended on the same tick as the death.
- The celebration frame from that match was taken before `DeathScreenMixin`
  landed, so it showed the vanilla death screen. The mixin is in place; a
  fresh live run has not confirmed it yet.
- The staged celebration frame shows the VICTORY overlay only; the six-seat
  podium needs a real match end with that camera.
