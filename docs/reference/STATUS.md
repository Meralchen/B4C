# Reference match — what is 1:1, what is not, what is unverified

Target: the 9:01 reference video in this folder (`README.md`, 108 frames in
`video-frames/`). Every claim below names the frame it comes from.

## 1:1 now

| Element | Frame | Where |
|---|---|---|
| Title screen language: forest frame, B4C shield, splash line, big grey stone buttons, lower-case footer row, version line bottom-left | attachment + f0001 | `B4cTitleScreen` |
| MULTIPLAYER menu: oversized wordmark, tab row, five grey stone buttons, player card with head and bar top-right, status panel right, map card bottom-right, Back/Options pair | f0001 | `TacticalLobbyScreen`, `LobbyChrome` |
| CAREER panel: per-round rows (date, map, result, kills / deaths of that round) from `CareerS2CPacket` | f0001 (tabs) | `CareerLog`, `RoundController`, `TacticalLobbyScreen` |
| MATCH FOUND over the dimmed menu, cyan type, progress bar with the 3-2-1 countdown in its middle | f0001 | `MatchCountdownScreen` |
| LOADOUT: Attack/Defend badge, "Rescue/Defend the hostage.", big LOADOUT title, five class rows, Primary/Secondary/Gadgets cards, operator model, READY | f0002, f0003, f0032, f0073 | `TacticalLoadoutScreen` |
| Map intro: map name, HOSTAGE RESCUE, ATTACKERS vs DEFENDERS, side, loader | f0072 | `TacticalLoadingScreen` |
| HUD: head strip both sides, score plates, clock, "5 vs 6" alive line, kill feed, hearts, hotbar, crosshair, hit marker | f0005, f0014, f0022 | `VideoHud` |
| TAB scoreboard: two team blocks, NAME / KDA / SCORE / PING, heads, round score | f0004, f0021, f0048 | `VideoTabBoardOverlay` |
| Killcam: letterbox, KILLCAM label, killer name, weapon, progress; only the hearts line over the replay, no strip or clock even when the death ends the round | f0006, f0015, f0103 | `CinematicOverlay`, `KillcamPlayback`, `VideoHud` |
| Round end: white mixed-case title and reason with hard shadow, world still visible behind a light dim, playing after the replay | f0030 | `RoundEndCard` |
| FINAL KILL: one white all-caps line at the top centre, after the round card, only when the round ended by elimination, 2.2 s with a 0.3 s fade | f0031 (2:30) | `FinalKillBanner` |
| Winners stage: six winners in a one-block row facing front, framed chest-high (eye 1.05 blocks above the feet, 5.6 blocks from the row centre, 40° FOV), name labels scaled to 0.62 | f0108 | `PodiumPresentation`, `PodiumCamera`, `GameRendererMixin`, `BotRenderer`, `Arena.podiumSlot` |
| Sounds: match found, countdown, round start/end, kill, headshot, hit marker, hostage found/taken/lost, extraction | whole video | `sounds.json` |
| Operator console in the same language: cyan accent, grey stone buttons, lower-case footer, version line | — | `admin/console.html` |

## Deliberate deviations

| Reference | Ours | Why |
|---|---|---|
| Tabs PLAY / WEAPONS / CAREER / STORE (f0001) | Same four tabs, same geometry and type: CAREER shows the player's real last rounds from `CareerS2CPacket` (per-round kills / deaths), WEAPONS lists the five classes of the loadout, STORE says there are no cosmetics | The video never opens those three panels. The mod has no economy or cosmetic store, so STORE must say so; weapons and classes are listed, the real loadout opens inside a match (key L). |
| Winners on a terrace with six different skins, chat line (f0108) | Same camera framing and row, but the six winners use the mod's bot model (one Steve skin, arms at the sides) on the flat grass arena horizon; the letterbox band reads DEFEAT because the local side lost | The mod has no player skins or pose system for bots, and the arena is the flat chalet field. |
| "Daily Challenges" panel with three fake goals | Live queue panel: squads, objective, maps, format, respawns, queue status | Same panel, real numbers. |
| "New Map: Subway" card | Next deployment map from the five installed maps | Same card, real rotation. |
| Five playlists (Deathmatch, Competitive, Practice Range, Custom Game) | Quick Match, Hostage Rescue, Deployment Map, Loadout, Options | Only hostage rescue exists; the other four are real actions. |
| Twitch overlay, cheat menu, third-party chat | Not copied | Stream furniture, not the game. |
| 1.13.2 resource-pack textures and font | The mod's own art and the vanilla 1.20.1 font | The mod runs on 1.20.1; the 1.13.2 pack is not shipped. |
| Weapon cards show painted silhouettes | Item models when the gun mod is present, drawn glyphs otherwise | No painted weapon art exists in the repo. |
| Round number and series score on the map intro (f0072) | Map, mode, both sides, your side | The loading screen has no match score packet; the score is on the HUD and TAB board. |

## Not verified

- **In-game look and feel, real round.** The client runs headless on Weston
  with Mesa llvmpipe over Wayland. Both screenshot sets now come from one real
  match each on 2026-12-17, queued through the real coordinator and played on
  the local chalet server. 1280x720: match `648cebba-33b3-46a7-8ce9-7a7efcdbe5a9`
  (Player479, 15:00:06 to 15:04:46) — live title screen, lobby, MATCH FOUND,
  loadout, HUD, the death tick at 15:00:30, the killcam on that death
  ("Killed by: Froggers"), the round card at card age 10, FINAL KILL, the
  six-winner CELEBRATION with the DEFEAT band, and the CAREER tab with the
  two rounds the server recorded (0 / 0 and 0 / 1). 1920x1080: match
  `a9a974a4-594d-420f-9d10-b68a7f2efd46` (Player506, 14:38:08 to 14:42:49) —
  the same ten stages from that one match, including the round card after a
  replay that ended one tick into ROUND_END (card at card age 10,
  roundEndTicks 11). Both title screens are real frames
  of the start of those runs; the capture client's `run/options.txt` carries
  `onboardAccessibility:false` so the client opens the B4C title screen
  directly, as a returning install does (a fresh options file shows the
  vanilla onboarding first). The capture logs every stage and ends with
  `live capture complete`. See `docs/screenshots/README.md`.
- **A full round from one human.** `minPlayersToStart = 1` starts a match with
  the empty side filled by bots. The vanilla death screen is replaced inside a
  match by an empty screen: the mixin logs
  `setScreen(DeathScreen) inMatchSession=true` and the tick replaces it with
  `MatchDeathScreen`, so the killcam can own the frame. `05c-death-live.png`
  (15:00:30) is a real death with no vanilla screen. `06-killcam.png` is the
  replay on that death: the client records its own last six seconds, so a mob
  death gets a replay without the server's player-kill replay, and the death
  packet carries the killer's name ("Killed by: Froggers").
  `09-victory-stage.png` is the real CELEBRATION with six winners.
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
fork in `libs/`. Nothing had to be ported; the build and the 94 tests confirm
it still compiles and runs on that stack.
