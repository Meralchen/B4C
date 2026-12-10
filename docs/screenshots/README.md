# Client screenshots

Nine frames from the real Minecraft 1.20.1 client with the mod loaded, captured
at 1280x720 on 2026-12-10 with the game's own screenshot code
(`ScreenshotRecorder`). No photo of a screen, no mock-up.

| File | Captured | Reference frame | What it shows |
|---|---|---|---|
| `01-title-screen.png` | 07:08:33 | f0001, 0:00 | B4C title screen: forest, shield, splash line, stone menu, footer |
| `02-lobby.png` | 07:08:35 | f0001, 0:00 | MULTIPLAYER lobby: wordmark, tabs, stone stack, player card, map card |
| `03-match-found.png` | 07:08:36 | f0001, 0:00 | MATCH FOUND overlay with countdown bar over the dimmed lobby |
| `04-loadout.png` | 07:08:40 | f0002 0:05, f0073 6:00 | LOADOUT: Attack badge, five classes, primary/secondary/gadgets, READY |
| `05-hud.png` | 07:08:42 | f0005 0:20, f0014 1:05 | Live HUD: head strip, score plates, clock, "4 vs 6", kill feed, hearts, objective card |
| `06-killcam.png` | 07:08:42 | f0006 0:25, f0103 8:30 | Killcam bands, KILLCAM label, "KILLED BY FAZE_NUTSACK", weapon line, progress |
| `07-round-end.png` | 07:08:44 | f0030 2:25 | "Round Lost" / "Team Eliminated" over the world behind the light dim |
| `08-final-kill.png` | 07:08:48 | f0031 2:30 | FINAL KILL line at the top centre, after the card cleared |
| `09-victory-stage.png` | 07:08:51 | f0108 8:55 | CELEBRATION: letterbox bands and VICTORY over the world |

## How they were made

The VM has no GPU and no X server. Xvfb from the Ubuntu packages exposes GLX
but **no GLX framebuffer configs**, because its build has no DRI2 screen
support, so the client stopped with `GLFW error 65542/65545`. Xorg with the
`dummy` driver starts and loads the AIGLX swrast provider, but still reports no
fbconfigs for the same reason.

The working path is a headless Wayland compositor with Mesa's software
renderer:

1. `weston --backend=headless-backend.so --renderer=pixman --width=1280 --height=720 --socket=wayland-1`
   (Weston and its libraries extracted under `~/tools/x11`, no root needed).
2. Mesa 24.0.5 `libEGL_mesa` + `swrast_dri` (llvmpipe) from the Ubuntu noble
   packages, with `LIBGL_ALWAYS_SOFTWARE=1`, `LIBGL_DRIVERS_PATH` and
   `__EGL_VENDOR_LIBRARY_FILENAMES` pointing at that tree.
3. `./gradlew runClient` with `WAYLAND_DISPLAY=wayland-1`, `XDG_RUNTIME_DIR`
   and `-Dtacticalmc.capture=true -Dtacticalmc.captureDir=<dir>`.

GLFW 3.4 (shipped by LWJGL 3.3.2) picks Wayland and creates a 3.2 core context
on llvmpipe. `WindowMixin` skips the window icon on Wayland, which GLFW cannot
set and which otherwise aborts start-up.

`CaptureHarness` (client source set, dev-only, inactive without the system
property) walks the surfaces and saves each frame.

## What is staged

The title screen, lobby and MATCH FOUND are the plain screens of a normal run.
The other six were taken in the **live chalet world on the local server** the
client joined, but the match packets were built in-process by the harness: it
sets the phase, score, scoreboard rows, kill feed, killcam frames and podium
row itself. No live round was played for these frames, and the world around
them is the chalet level's spawn field, not an authored arena view.
