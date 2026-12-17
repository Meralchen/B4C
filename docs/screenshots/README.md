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
sheets against the reference frames to `docs/screenshots/compare/`. The staged
surfaces from `tools/capture-and-check.sh` are only for local iteration; every
file in `docs/screenshots/` and `docs/screenshots/1920/` is a frame of a real
match.

## 1280x720

All eleven frames come from one real match on 2026-12-17: Player479, match
`648cebba-33b3-46a7-8ce9-7a7efcdbe5a9` on chalet, started at 15:00:06 from the
real queue coordinator and played on the local game server until 15:04:46.
Nothing is injected: the client sends its own queue, loadout, ready and
spawn-ready packets, and every frame is a state the server really reached.
`01-title-screen.png` was saved at the start of that same client run, when the
B4C title screen was on screen (`saved the real title screen of this run`).

| File | Captured | Reference frame | What it shows |
|---|---|---|---|
| `01-title-screen.png` | 14:59, before the queue | f0001, 0:00 | Start screen of the run: forest, B4C shield, TACTIXTLE MC, PLAY / OPTIONS / QUIT GAME, lower-case footer, version line |
| `02-lobby.png` | 15:00 | f0001, 0:00 | MULTIPLAYER lobby: tabs, stone stack, queue panel, map card |
| `03-match-found.png` | 15:00 | f0001, 0:00 | MATCH FOUND, countdown digit inside the cyan bar |
| `04-loadout.png` | 15:00 | f0002 0:05, f0073 6:00 | LOADOUT: classes, guns, gadgets with counts, READY |
| `05-hud.png` | 15:00 | f0005 0:20, f0034 2:45 | HUD: strip, "6 vs 6", clock, hostage marker 24 m and squadmates ahead, hearts, gun |
| `05c-death-live.png` | 15:00:30 | f0006 | Death tick in LIVE: damage flash, hostage prompt, hearts running out, no vanilla "You Died" screen |
| `06-killcam.png` | 15:00:31 | f0006 0:25, f0103 8:30 | Killcam on that death in LIVE: client replay of the last six seconds, scope, skull, red "Player479", "Killed by: Froggers", chat line |
| `07-round-end.png` | 15:00:41 | f0030 2:25 | "Round Lost / Team Eliminated" with the head strip and 0 — 1, captured at card age 10 ticks |
| `08-final-kill.png` | 15:00:52 | f0031 2:30 | FINAL KILL below the head strip, captured at ROUND_END tick 228 |
| `09-victory-stage.png` | 15:04 | f0108 8:55 | CELEBRATION: six BRAVO winners in a one-block row, name labels, DEFEAT (our side lost) |
| `10-career.png` | 15:04 | f0001, 0:00 | Lobby CAREER tab after the return: two round rows (12-17 chalet, L, 0 / 0 and 0 / 1) from `CareerS2CPacket` |

The match played two rounds and ended 0-2 for the local side (round 1 TEAM
ELIMINATED, round 2 TIME EXPIRED). In round 1 the local player found the
hostage at 15:00:30 and was slain by Froggers; the round ended eleven seconds
later, after the replay had finished in LIVE, so the round card played from
the first ROUND_END tick. Round 2 ran the full clock and ended at 15:04:04
with no local death. The server log holds exactly one `Player479 is down`
line (round 1), and the client log prints the same list the panel draws:

```
career entries from CareerS2CPacket: [Entry[date=2026-12-17, map=chalet, result=L, kills=0, deaths=0], Entry[date=2026-12-17, map=chalet, result=L, kills=0, deaths=1]]
```

The newest row is round 2 (0 / 0), the older row is round 1 (0 / 1). The
CAREER tab was opened with the screen's own mouse handler after the client
returned to the lobby (`[B4C] match over; returning to the lobby`).

The round card shows **only** the title and the reason. The score line
"1 — 1 // Round 2" was removed after checking frame f0030: the footage has no
such line.

## 1920x1080

Captured 2026-12-17 in `docs/screenshots/1920/` with
`-Dtacticalmc.capture.width=1920 -Dtacticalmc.capture.height=1080
-Dtacticalmc.capture.guiScale=2`. All ten frames come from one real match the
same day: Player506, match `a9a974a4-594d-420f-9d10-b68a7f2efd46` on chalet,
14:38:08 to 14:42:49. `01-title-screen.png` was saved at the start of that
same client run (`saved the real title screen of this run`).

- Title screen at 14:38:00, lobby at 14:38:02, MATCH FOUND at 14:38:05,
  LOADOUT at 14:38:16, HUD at 14:38:19.
- Round 1: the local player was slain by Froggers at 14:38:38; the round ended
  by TEAM ELIMINATED at 14:38:44. The replay ended one tick into ROUND_END
  (cardDelay 1), so the round card follows it: `07-round-end.png` was captured
  at card age 10 ticks (roundEndTicks 11, 14:38:45). `08-final-kill.png` was
  captured at ROUND_END tick 229 (14:38:56). Round 2 ended by TIME EXPIRED at
  14:42:07; the CELEBRATION frame is from 14:42:27 and the CAREER frame from
  14:42:52.
- `06-killcam.png` is the replay on that round-1 death, in LIVE, with the same
  HUD rule as 1280 (hearts only during the replay).
- `10-career.png` shows the two round rows: 12-17 chalet, L, 0 / 0 and 0 / 1 —
  one death (round 1) and none in round 2. The client log prints
  `career entries from CareerS2CPacket: [..., kills=0, deaths=0], [..., kills=0, deaths=1]`.
- The 1920 folder holds the ten files the checker expects; `05c-death-live.png`
  exists only in the 1280 set.
- The layout canvas is 1280x720 and is scaled up by 1.5; the frames show the
  same margins and no clipped text. The bitmap font is scaled, so edges are
  blockier than at native size — that is the font, not a layout fault.

## Real-match frames

Two real matches on 2026-12-17 produced the two sets, one match per set:

- 15:00 (`Player479`, `648cebba-33b3-46a7-8ce9-7a7efcdbe5a9`): the complete
  1280x720 set, from the live title screen through the death in LIVE
  (`05c-death-live.png`), the killcam on that death ("Killed by: Froggers"),
  the round card, FINAL KILL, the six-winner CELEBRATION and the CAREER tab.
- 14:38 (`Player506`, `a9a974a4-594d-420f-9d10-b68a7f2efd46`): the complete
  1920x1080 set, from the live title screen through the round-1 death, its
  killcam ("Killed by: Froggers"), the round card after the replay, FINAL
  KILL, the CELEBRATION and the CAREER tab.

Earlier 2026-12-17 runs (Player325, Player333, Player961, Player848 from r10;
Player935, Player857, Player25, Player968, Player225 from r11) were used to
develop and verify the capture changes; none of their frames remain in
`docs/screenshots/`. The three older `real-match-*.png` frames
(2026-12-10 07:43 and 15:09) still show the real coordinator and game server
handing out a match; they are kept as the earlier proof of the queue path.

## Title screen capture

The live capture waits up to 120 s for `B4cTitleScreen` at the start of the
run and saves it when it is on screen (`saved the real title screen of this
run`); a timeout is logged as a WARN and the run continues. The capture
client's `run/options.txt` has `onboardAccessibility:false` so the client
opens the title screen directly, as a returning player's install does. With a
fresh options file the vanilla accessibility onboarding appears twice first;
that is why the earlier title frames were staged.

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
that follows, both with no "You Died" screen. During the replay `VideoHud`
draws only the hearts line: no head strip, clock or feed over "KILLCAM". That
also keeps a round-end death clean; when the replay ends in ROUND_END, the
strip and the round card follow (seen in the 1920 run, where the replay ended
one tick into ROUND_END and the card was captured at card age 10,
roundEndTicks 11).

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
`--idle-time=0`; the 14:38 and 15:00 live runs both went past the six-minute
mark, returned to the lobby and finished.

One Weston instance serves one client. Start a new socket for every run, or
the next client hangs while GLFW waits for a surface.

## Known gaps

- `09-victory-stage.png` in both sets shows the mod's own bot model (one Steve
  skin, arms at the sides) on the flat grass arena horizon; reference f0108
  shows six different skins on a terrace with the sea behind. The camera
  framing follows the reference: one-block row, eye 1.05 blocks above the
  feet, 5.6 blocks from the row centre, 40° FOV, labels at 0.62.
- `06-killcam.png` in the 1280 set has squadmates and slimes close to the
  death point, so their name tags overlap; the replay itself is unaltered.
- `01-title-screen.png` in both sets is a real frame of the start of the run;
  it needs `onboardAccessibility:false` in the capture client's `run/options.txt`
  (see above), otherwise the vanilla onboarding screen comes first.
- The 1920 set uses the 1280x720 layout canvas scaled by 1.5, so the bitmap
  font is blockier than at native size.
