# Reference match — what is 1:1, what is not, what is unverified

Target: the 9:01 reference video in this folder (`README.md`, 108 frames in
`video-frames/`). Every claim below names the frame it comes from.

## 1:1 now

| Element | Frame | Where |
|---|---|---|
| Title screen language: forest frame, B4C shield, splash line, big grey stone buttons, lower-case footer row, version line bottom-left | attachment + f0001 | `B4cTitleScreen` |
| MULTIPLAYER menu: oversized wordmark, tab row, five grey stone buttons, player card with head and bar top-right, status panel right, map card bottom-right, Back/Options pair | f0001 | `TacticalLobbyScreen`, `LobbyChrome` |
| MATCH FOUND over the dimmed menu, cyan type, progress bar with the 3-2-1 countdown in its middle | f0001 | `MatchCountdownScreen` |
| LOADOUT: Attack/Defend badge, "Rescue/Defend the hostage.", big LOADOUT title, five class rows, Primary/Secondary/Gadgets cards, operator model, READY | f0002, f0003, f0032, f0073 | `TacticalLoadoutScreen` |
| Map intro: map name, HOSTAGE RESCUE, ATTACKERS vs DEFENDERS, side, loader | f0072 | `TacticalLoadingScreen` |
| HUD: head strip both sides, score plates, clock, "5 vs 6" alive line, kill feed, hearts, hotbar, crosshair, hit marker | f0005, f0014, f0022 | `VideoHud` |
| TAB scoreboard: two team blocks, NAME / KDA / SCORE / PING, heads, round score | f0004, f0021, f0048 | `VideoTabBoardOverlay` |
| Killcam: letterbox, KILLCAM label, killer name, weapon, progress | f0006, f0015, f0103 | `CinematicOverlay`, `KillcamPlayback` |
| Round end: white mixed-case title and reason with hard shadow, world still visible behind a light dim | f0030 | `RoundEndCard` |
| FINAL KILL: one white all-caps line at the top centre, after the round card, only when the round ended by elimination, 2.2 s with a 0.3 s fade | f0031 (2:30) | `FinalKillBanner` |
| Winners stage: every player in a row with name labels | f0108 | `PodiumPresentation` |
| Sounds: match found, countdown, round start/end, kill, headshot, hit marker, hostage found/taken/lost, extraction | whole video | `sounds.json` |
| Operator console in the same language: cyan accent, grey stone buttons, lower-case footer, version line | — | `admin/console.html` |

## Deliberate deviations

| Reference | Ours | Why |
|---|---|---|
| Tabs PLAY / WEAPONS / CAREER / STORE | PLAY / MAPS / SERVER / HELP | WEAPONS needs the server's loadout packet, which only exists inside a match; CAREER needs a stats packet the client never receives; STORE needs an economy the mod does not have. A tab with nothing real behind it would be a dead button, so the four tabs that do have data keep the footage's geometry and type. |
| "Daily Challenges" panel with three fake goals | Live queue panel: squads, objective, maps, format, respawns, queue status | Same panel, real numbers. |
| "New Map: Subway" card | Next deployment map from the five installed maps | Same card, real rotation. |
| Five playlists (Deathmatch, Competitive, Practice Range, Custom Game) | Quick Match, Hostage Rescue, Deployment Map, Loadout, Options | Only hostage rescue exists; the other four are real actions. |
| Twitch overlay, cheat menu, third-party chat | Not copied | Stream furniture, not the game. |
| 1.13.2 resource-pack textures and font | The mod's own art and the vanilla 1.20.1 font | The mod runs on 1.20.1; the 1.13.2 pack is not shipped. |
| Weapon cards show painted silhouettes | Item models when the gun mod is present, drawn glyphs otherwise | No painted weapon art exists in the repo. |
| Round number and series score on the map intro (f0072) | Map, mode, both sides, your side | The loading screen has no match score packet; the score is on the HUD and TAB board. |

## Not verified

- **In-game look and feel, real round.** The client runs headless on Weston
  with Mesa llvmpipe over Wayland. Nine frames are in `docs/screenshots/`
  (title, lobby, MATCH FOUND, loadout, HUD, killcam, round end, FINAL KILL,
  VICTORY), six of them rendered in the live chalet world with match packets
  built by the capture harness. Three `real-match-*.png` frames come from a
  match the coordinator really dealt: lobby, MATCH FOUND and the loadout with
  the server's own class and weapon lists; that match played two rounds with
  bot fill and reached CELEBRATION. The six-seat podium camera and a live
  killcam frame are **not** verified. See `docs/screenshots/README.md`.
- **A full round from one human.** `minPlayersToStart = 1` starts a match with
  the empty side filled by bots. The vanilla death screen is replaced inside a
  match by an empty screen: the mixin logs
  `setScreen(DeathScreen) inMatchSession=true` and the tick replaces it with
  `MatchDeathScreen`, so the killcam can own the frame. `05c-death-live.png`
  is a real death from 2026-12-11 with no vanilla screen, and the killcam on
  that death (`06-killcam.png`) is real too: the client now records its own
  last six seconds, so a slime or fall death gets a replay without the
  server's player-kill replay. The death packet carries the killer's name, so
  the killcam names a bot or a mob ("Killed by: Slime"). `09-victory-stage.png` is the real CELEBRATION
  with six winners. The desktop set (1920x1080, GUI scale 2) in
  `docs/screenshots/1920/` is the same real match at 21:37 (one revision
  behind the 1280 set) and checked by
  `tools/check-screens.py`.

- **Two real Minecraft clients.** The two-player proof used the real lobby
  socket and the real game server: two queue joins formed a live round
  (Alice ATTACKERS, Bob DEFENDERS, chalet, port 25565) and the admin console
  showed it. No Minecraft client connected to that round.
- **The Windows launcher** (`start.bat`, `stop-all.bat`) was not run; there is
  no cmd.exe here.
- **The 1.13.2 title screen attachment** itself was not available as a file in
  this chat; the title screen follows the described elements (big grey buttons,
  lower-case row, version bottom-left) and the video's menu language.

## Version note

The mod was already on Minecraft 1.20.1 / Fabric when this task started:
`gradle.properties` (1.20.1, Yarn build.10, Loader 0.16.14, Fabric API 0.92.2),
`fabric.mod.json` (`~1.20.1`, Java 17), the mixin configs and the CGM 1.20.1
fork in `libs/`. Nothing had to be ported; the build and the 87 tests confirm
it still compiles and runs on that stack.
