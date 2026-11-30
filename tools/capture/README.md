# Headless capture harness

`CaptureHarness` is a dev-only driver inside the mod's client source set. It is
inert unless `-Dfpscraft.capture=true` is set.

## What it does

1. waits 40 ticks, shows the FPS main menu, connects to `127.0.0.1:<port>`;
2. captures the real queue screen (`00-queue-real`);
3. disconnects, captures the real main menu (`01-main-menu`), reconnects;
4. runs `/fps solo` (retrying until the server accepts it);
5. captures, in order: `03-match-found`, `04-map-intro`, `04b-squad-intro`,
   `04c-squad-behind`, `05-loadout-screen`, `02-hud-live`, `06-scoreboard`
   (TAB held), and `07-round-end` after `/fps endround alpha`;
6. writes one line per frame to `<dir>/capture.log`, then stops the game.

Screenshots are taken through `ScreenshotRecorder.saveScreenshot` and copied out
of `<gameDir>/screenshots/`. A capture is requested only after the HUD for the
new state has been rendered at least once (`HudRenderer.frames`), so a slow
software renderer cannot capture the previous phase.

## Flags

| Flag | Default | Meaning |
|---|---|---|
| `-Dfpscraft.capture` | `false` | enable the harness |
| `-Dfpscraft.captureDir` | `captures` | output directory (absolute recommended) |
| `-Dfpscraft.serverPort` | `25565` | server port on 127.0.0.1 |
| `-Dfpscraft.captureW` | `1280` | window/framebuffer width |
| `-Dfpscraft.captureH` | `720` | window/framebuffer height |

Exit codes: `0` success, `2` watchdog (6 min), `3` never connected, `4` match
never started.

## Frame contract

| File | State captured |
|---|---|
| `00-queue-real.png` | QUEUE card over the live arena |
| `01-main-menu.png` | FPS main menu screen |
| `02-hud-live.png` | LIVE, facing the hostage cabin |
| `03-match-found.png` | MATCH_FOUND countdown overlay |
| `04-map-intro.png` | CHALET card, squad portraits |
| `04b-squad-intro.png` | card peeling up, arena and squad pads behind |
| `04c-squad-behind.png` | card fully peeled, arena establishing shot |
| `05-loadout-screen.png` | LOADOUT screen with the 3D operator |
| `06-scoreboard.png` | TAB board over a dimmed frame |
| `07-round-end.png` | ROUND WON/LOST banner 24+ ticks in |

## Server precondition

The harness assumes a freshly started server in QUEUE. Run:

```bash
cd server && java -Xms512M -Xmx1100M -jar fabric-server-launch.jar nogui
```

before each capture run. The server keeps playing bot rounds after the client
quits, so a second run against the same server joins mid-match.

## Running headless on Linux without a GPU

The reference capture on this machine used:

* JDK 21 from `~/tools/jdk`;
* Xvfb 21.1.12 with a 1280x720x24 screen, reachable at `DISPLAY=:99`;
* Mesa 24 llvmpipe (`LIBGL_ALWAYS_SOFTWARE=1`, `MESA_LOADER_DRIVER_OVERRIDE=llvmpipe`,
  `LP_NUM_THREADS=1`), drivers from a locally unpacked sysroot;
* the vanilla client jar + Fabric loader libraries downloaded by
  `tools/launch_client.py --prepare-only`;
* mod jars copied into `<gameDir>/mods/`.

`tools/launch_client.py` builds the classpath from the version JSON and the
Fabric profile. Note the profile lists libraries as bare maven coordinates
(`group:artifact:version`) without a `downloads` block; the launcher resolves
those against the Fabric maven. Offline mode needs no account token; the 401
from authlib is expected and harmless.

A full run takes about 90-150 seconds on llvmpipe at 2 vCPU, mostly chunk
meshing and font atlasing. The frame guard (`HudRenderer.frames`) removes the
need for fixed sleeps.

## Evidence integrity

Every PNG in `evidence/` was produced by this harness from a live client and a
live server. `evidence/captures/capture.log` and
`evidence/captures-1920/capture.log` are the harness logs of the exact runs;
they record framebuffer size, HUD phase and phase ticks for each file.
