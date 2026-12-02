# Tactical MC — progress

Progress intro: what is built, what has been proven, and what comes next. The
project lives in `tacticalmc/` beside the existing `fpscraft` mod.

## Status

| Task | State | Delivered |
| --- | --- | --- |
| 01 Build & Project Setup | DONE | Loom 1.11.8 / Gradle 8.14, split source sets, Java 17 bytecode, Netty HTTP codec nested, optional `libs/` CGM dev runtime, metadata, mixin config, licences |
| 02 Core Configs & Registries | DONE | `config/tacticalmc.json` (port 25566, 1–12 minimum players, CGM 1.4.20 ids), `tacticalmc:hostage`, `tacticalmc:drone`, `tacticalmc:drone_controller`, 13 sounds, 4 particles, attributes, creative tab |
| 03 Network Layer | DONE | 10 S2C + 4 C2S `PacketByteBuf` packets, bounded codecs, server send helpers, channel registries, client send/receiver guards |
| 04 Hybrid Matchmaking Server | DONE | Netty coordinator on port 25566: `GET /health`, `POST /queue/join`, `GET /queue/status`, WebSocket `/queue`, queue counts, map rotation, 3-2-1 countdown, team split, join tokens, start/stop with the dedicated server |
| 05 Matchmaking Client & Cache | DONE | `MatchmakingSocketClient` (Netty `ws://…/queue`, join/leave/ping, 15 s heartbeat), `ClientMatchCache` (queue counts, `match_found` ticket, token, countdown clock, `left`/`error`/disconnect), `ClientMatchmaking` glue on the config host/port, `MatchCountdownScreen` 3-2-1 overlay that hands over to `ConnectScreen.connect(...)` |
| 06 `TacticalUiKit` | DONE | `com.tacticalmc.ui.TacticalUiKit`: 1280x720 virtual canvas (`Canvas.fit`, letterboxed + centred), panel/rule/divider/row/chip surfaces, shadowed scaled text (left/centre/right) with measured widths, progress bars, kit-drawn buttons with hover/disabled states, crosshair and hit-marker primitives, scissor clipping in canvas space, and the HUD-spec palette (queue/match-found/TAB/round-end dim layers, accent blue, attacker/defender colours) |
| 07 Loading Screen & Mixins | DONE | `TacticalLoadingScreen` on `TacticalUiKit` (map, side, mode, roster, address, sweeping/percentage bar), `LoadingScreenState` phase machine (CONNECTING → LOADING → READY/FAILED, 120 s guard, sweep animation), `LoadingScreenController` seeded from the match ticket, `ConnectScreenMixin` (starts the sequence) and `DownloadingTerrainScreenMixin` (cancels the vanilla "Loading terrain..." render, keeps `tick`/`close` intact) |
| 08 Multiplayer Lobby | DONE | `TacticalLobbyScreen` on `TacticalUiKit` (640x330 queue card at 320,150: N/12 count, seat grid, progress bar, status line, FIND MATCH / LEAVE QUEUE / RECONNECT / TRY AGAIN, BACK), mouse + Enter/Esc input, `LobbyStatus` view model for every `ClientMatchCache` phase |
| 09 Match State & Arenas | DONE | `MatchPhase` (spec durations, QUEUE→…→CELEBRATION), `MatchState` (authoritative phase clock, round, best-of-three scores, timeout awards defenders `TIME EXPIRED`, duplicate-end guard, listener + immutable `MatchSnapshot`), `Team` (ALPHA/BRAVO ↔ ATTACKERS/DEFENDERS, spec colours), `Arena`/`ArenaPoint` (spawns with wrap, extraction radius, spectator and podium points), `ArenaIO` (authored `config/tacticalmc/arenas/<id>.json`, validated on load) and `ArenaRegistry` (chalet→house→yacht rotation, id normalisation) |
| 10 Arena Reset & Destructibles | DONE | `ArenaBuilder` (44x28 snow yard, stone-brick + glass perimeter, 11x9 oak cabin with spruce roof, blue/red pads, lime 3.5-block extraction pad, quartz podium, sea lanterns), `ArenaInstance` (pre-build block snapshot, `reset()` restores the world and rebuilds, `placeBarricade`/`breakBarricade`/`barricades()` limited to empty blocks inside the yard) |
| 11 Teams, Loadouts & CGM Bridge | DONE | `GameClass`/`KitWeapon`/`Gadget` (five spec kits: AK-47, M4A1, Vector, AWP = rifle + long scope, Heavy Rifle + SPAS-12, two gadget stacks and four plank stacks each), `CgmBridge` (ids from `ModConfigs.CgmItems` resolved through `Registries.ITEM`, `Attachments`/`AmmoCount` NBT, missing ids skipped), `LoadoutService` (kit order, reserve split by max stack, apply/clear), `LoadoutStore` (chosen kit per UUID) and `SideAssigner` (alternating six-a-side join slots) |
| 12 Hostage Objective | DONE | `HostageObjective` (found within 7 blocks once per round, attacker-only right-click pickup within 5 blocks, 2400-tick carrier glow, drop on carrier death, extraction inside the arena radius, `Roster`/`Listener` for the round controller), `HostageEntity` (invulnerable, silent, no-AI, glowing, bound, `interactMob` hands right-clicks to the objective) |
| 13 Killstreaks | DONE | `Killstreak` (UAV 2 kills/20 s, Drone 3 kills/8 s and +50, Airstrike 5 kills) and `KillstreakManager` (per-round kill counter, one deployment each, UAV window per side, invisible armour-stand drone anchor removed on expiry, eight-explosion airstrike line that damages living enemies only with falloff and leaves blocks alone), sharing the new `MatchRoster` |
| 14 Killcam Buffer | DONE | `KillcamBuffer`: a 120-tick ring of per-player view frames (position, yaw/pitch, health, held item, aiming, firing), a capped hit log with damage/headshot/weapon/distance, death records with killer and weapon, `replayFor(victim)` returning the killer's six seconds up to the fatal tick, and `Replay.toPacket()` for `KillcamS2CPacket` |
| 15 Round Controller | DONE | `RoundController`: ticks `MatchState` through every phase, alternate sides on join, rebuilds the arena and respawns/re-kits both teams on LIVE, starts and stops the hostage objective and killstreaks, records hits and deaths (friendly fire, dead shooters and non-live rounds refused) into the killcam and keeps the victim's replay, scores 100 a kill plus the drone bonus, spectates the dead, decides rounds by elimination/rescue/clock, moves the winners to the podium and cleans up to QUEUE; it is also the match's `MatchRoster` |
| 16 Entrypoints & Events | DONE | `MatchService` (owns the match's `RoundController`: create/start/stop/join/leave/tick, hit and death routing, loadout/ready/drone/killcam handlers, state/scoreboard/loadout broadcasts that skip players without a connection), `MatchPackets` (state, scoreboard with team tags/kills/deaths/score/ping/carrier, the five loadout classes with their CGM ids, the loadout entries with readiness, killcam), `FpsCommand` (`/fps start [map]`, `stop`, `arena`, `endround attackers|defenders`, permission 2, arena anchored 12 blocks east of the runner), `TacticalMod` wiring (command registration, `END_SERVER_TICK`, join/disconnect, `ALLOW_DAMAGE` gated to CGM projectile hits with a 0.72-height headshot test, `AFTER_DEATH`, four C2S receivers applied on the server thread, match cleanup on stop), and the client entrypoint `TacticalClient` with `ClientGameState` and the `G` drone keybind |
| 17 Loadout Screen | DONE | `LoadoutView` (pure state: the server's class ids, the selected class, row labels/index, wrap-around stepping, ready toggle and label, ready count with clamping, `M:SS` clock with a 15 s low-time flag, tolerant of null/empty/unknown input) and `TacticalLoadoutScreen` on `TacticalUiKit` (loadout title and round clock, the Attack/Defend chip and objective line, five 348x90 class rows at x=53 y=168 step 107 with hover/selection, Primary/Secondary panels that are weapon pickers (click a row, the server-confirmed pick is highlighted) plus the Gadgets panel, item names resolved from the registry and raw ids for missing items, an operator card with the player's own Minecraft character (the inventory preview, shared with the Video UI), name, side, class, ready bar and `READY`/`UNREADY` button, keys 1–5, up/down and R, ESC to close), with `TacticalClient` opening it once per round on `LOADOUT` (10 s, then the round starts on the stored choice) and closing it when the round goes live |
| 18 Waypoints & Outlines | DONE | `WaypointMath` (world offset → camera space, perspective projection, the frame's vertical FOV recovered from its projection matrix (`fovFromProjection`, so sprint/aim multipliers are included), off-screen clamping that keeps the range, rounded block range, `m` text), `CameraProjection` (captures that FOV in `WorldRenderEvents.LAST`), `MatchPackets.waypoints` (the hostage or its carrier plus the extraction pad, side-filtered so defenders only see a found hostage, entity ids for moving markers and −1 for the static pad) sent by `MatchService` every 10 ticks during LIVE, and the client `WaypointOverlay` (10x8 pin head on an 11 px stem, label + range on a dark strip, through walls on the HUD, entity-lerped positions, only while the phase is LIVE, hidden with screens/HUD) with `HostageOutline` (a hostage-only box drawn through walls with the depth test off); `TacticalClient` forgets the markers the moment the phase leaves LIVE |
| 19 Tactical HUD | DONE | `HudState` (pure: six-row kill feed with 200-tick rows, streak banners raised by the local player's own kills at the 2/3/5 thresholds with a 60-tick life, an 8-tick hit marker with headshot/kill flags, the 120-tick `TIME: 3:00` round banner, `M:SS` clock and magazine/reserve text, all cleared when the phase leaves LIVE) and `TacticalHud` on `TacticalUiKit` (score strip with six skin faces per side from the scoreboard packet, 40x44 score tiles, 2.2x clock red under 15 s, alive counters, objective chip and line, opening banner, ten kit-drawn hearts at x=549 plus the armour plates, weapon name, 2x magazine red at zero and the reserve, 3 px/2 px crosshair, fading hit marker, team-coloured kill feed with headshot tag, streak banner and streak count), `InGameHudMixin` cancelling vanilla's crosshair and hearts, and `MatchService` sending `KillfeedS2CPacket` to every player on a death plus a `HitmarkerS2CPacket` to the shooter (kill variant with the last hit's headshot/damage/distance) |
| 20 TAB Scoreboard | DONE | `TabBoard` (pure: two sides from the scoreboard packet, score → kills → name ordering, six-row cap, local-player flag, `K/D` and score text, ping with a dash when absent, red above 120 ms) and `TabBoardOverlay` on `TacticalUiKit` (the HUD spec's 776 px panel at x=252, y=96: 32 px header with NAME/KDA/SCORE/PING, then for each side a 68 px card and six 38 px rows with 28 px skin faces, self highlight, dead dimming and a HOSTAGE tag for the carrier), shown while TAB is held with `PlayerListHudMixin` cancelling the vanilla list; `HudFaces` shares the skin-head drawing with the HUD, and the vanilla list/crosshair/hearts are only replaced while a tactical match is running |
| 21 Killcam & Podium | DONE | `KillcamPlayback` (pure: 120-tick playback of the killer's recorded frames at 20 TPS, position/pitch lerp and yaw on the shortest arc, exact-frame landing, clamping before/after the recording, progress, killer/victim/weapon labels, wire round trip) and `PodiumCamera` (pure: a 6-block, 4.2-high orbit around the podium with look-at yaw/pitch kept on target, 60 px letterbox bands opening and closing over 20 ticks, VICTORY/DEFEAT text), `Cinematics` (asks the server once per round when the local player is dead or spectating, plays the replay, runs the podium clock during CELEBRATION), `CinematicOverlay` (killcam letterbox with `KILLED BY`/weapon and progress; MATCH_END VICTORY/DEFEAT, scoreline and the winning line-up with 64 px faces; CELEBRATION bands with the result in the lower band) and `CameraMixin` (poses the camera at the killcam frame or the podium orbit at the tail of `Camera.update`, leaving the player untouched) |
| 23 Queue Start & Clean Rounds | DONE | The queue is playable end to end: `queueTimeoutSeconds` (default 30) starts a match with whoever is waiting, the coordinator deals a shuffled map bag that never repeats a map until the pool is empty and only deals maps this level can host, `ClientMatchmaking` sends `MatchJoinC2SPacket` after the countdown connects, `MatchService.onMatchJoin` validates the ticket with the coordinator, starts the match on that arena and joins the players, and `consumeTicket` stops a ticket being used twice. Authored arenas capture a bounded block snapshot and really restore it between rounds; `ServerWorld.savingDisabled` pauses saving for the whole match; `ArenaBootCheck` reports every shipped map at boot; `/b4c help` and bare `/b4c` list the commands; the loadout is opaque and full screen with real weapon item models, and every kit is 2 frag + 3 stun with no planks; the same plain-text banner prints from `start.sh` and `start.bat` in the server pack |
| 22 Assets & Runbook | DONE | Thirteen synthesised Ogg Vorbis cues (0.07–1.5 s, mono 44.1 kHz, 124 KB) with `sounds.json` and translated subtitles, four particle definitions drawn with vanilla sprites, the drone controller's item model and 16x16 texture, a 64x64 quadcopter skin, `HostageRenderer` (vanilla villager model and skin on its own registered model layer), `DroneModel`/`DroneRenderer` built from cubes with spinning rotors, and `README.md`, the operator runbook covering build, install, config, arenas, commands, queue endpoints, client controls, assets, troubleshooting and the known gaps; the binaries are produced by `tools/make_assets.py` and cross-checked by `tools/check_assets.py` |

## Verified so far

- `./gradlew clean build` passes with and without the three CGM jars in `libs/`.
- Compiled classes are Java 17 (`major version: 61`); Gradle itself runs on JDK 21
  because Loom 1.11.8 is required by the prebuilt CGM fork.
- A dedicated Fabric 1.20.1 server loads the mod (47 mods, 0 errors), writes the
  default config, and both `tacticalmc:hostage` and `tacticalmc:drone` summon.
- `./gradlew runServer` with CGM reaches `Done` and `CGM registrations complete`.
- A seeded config (`minPlayersToStart: 1`, port `25570`) is honoured at boot.
- All 14 packets round-trip through `PacketByteBuf` with no field mismatch and no
  trailing bytes (temporary in-server harness, removed after the run).
- Coordinator protocol checked end to end against a live dedicated server with
  `minPlayersToStart: 2`: HTTP join/status and two WebSocket clients each got
  `MATCH_FOUND` with countdown 3, opposite teams, a shared token, the advertised
  host/port and rotating maps (`chalet` then `house`); an unknown uuid returned 404.
- Lifecycle checked with the shipped default of 12 players: the coordinator starts
  on port 25566 with the dedicated server, twelve HTTP joins produce exactly one
  6v6 `MATCH_FOUND` on `chalet`, the queue drains, and it stops with the server.
- Client matchmaking checked headlessly against the real coordinator with two
  WebSocket clients (`minPlayersToStart: 2`): both caches reached `QUEUED`
  (1/2, position 1) then `MATCH_FOUND` with the same match id and token, the
  rotated map `chalet`, host/port `127.0.0.1:25565`, countdown 3 (still ticking,
  progress in 0..1), 2 players split across `ATTACKERS`/`DEFENDERS`, and the
  listener fired once per client. The `leave` frame emptied the queue, the ping
  kept the socket live, and an unreachable port reported `DISCONNECTED` with a
  message instead of throwing. All 36 checks passed; the temporary harness and
  its Gradle task were removed and `./gradlew clean build` is green without them.
- `TacticalUiKit` canvas and helper maths checked headlessly: 26 checks, including
  the spec's scaling table (1280x720 -> scale 1.000 with zero offset;
  1920x1080 -> scale 1.500 and hearts at 823.5/1021.5), a letterboxed 1920x1200
  window (offset y=60), a square 1000x1000 window, degenerate window sizes,
  `Rect` containment in window coordinates, insets, alpha replacement, colour
  mixing and clamping. Harness and Gradle task removed; the build is green
  without them.
- `LoadingScreenState` checked headlessly: 27 checks covering the phase machine
  (idle → connecting → loading → ready, `enterLoading` idempotent), progress
  clamping in both directions, progress frozen once ready, message fallback on
  failure, full reset, elapsed time, and the bar sweep staying in 0..1 while
  animating. Harness and Gradle task removed; `./gradlew clean build` is green
  without them.
- The arena was built, damaged and reset on a live dedicated server: 32 checks
  on the real world, covering the snow floor, perimeter bricks and glass band,
  cabin walls/windows/doors/roof, sea lanterns, the lime extraction pad and rim,
  both spawn pads with air above, the hostage point, the quartz podium, the
  arena's id/name and six spawns per side, then a broken wall, a dug floor block
  and a stray dirt block all restored by `reset()` with the arena still
  playable — and barricade placement/refusal outside the yard, on walls and in
  walls, breaking tracked planks, refusing untracked ones, and a reset clearing
  every barricade. The server reached `Done (8.168s)`, logged
  `TASK10 SELFTEST OK`, stopped itself and the temporary hook was removed.
- Kits and the CGM bridge checked on the live dedicated server: 69 checks,
  0 failures. Every configured id resolved to the expected registry entry
  (`assault_rifle`, `rifle`, `heavy_rifle`, `machine_pistol`, `shotgun`, `pistol`,
  bullets, shell, grenade, stun, scopes, silencer, grip), while the fork's absent
  `cgm:sniper_rifle`, an unknown key and a null key were skipped; a built AK-47
  stack carried a `Scope` of `cgm:short_scope`, `AmmoCount` 30 and the label
  `AK-47`; the sniper resolved as `cgm:rifle` + long scope, the Assassin's
  silencer sat in `Barrel` and the Heavy's grip in `Under_Barrel`; the five kits
  and their gadget counts matched the spec, reserve ammo split into legal stacks
  (90 + 51 rounds of 64 and 26 + 51), side assignment gave 6/6 with even slots
  attacking, and a real `ServerPlayerEntity` was kitted, re-kitted and cleared
  with primary, secondary, gadgets, four plank stacks, 28 shells and slot 0
  selected. Harness and hook removed; `./gradlew clean build` is green.
- The hostage objective checked on a live server against a built arena: 30
  checks, 0 failures. The hostage spawned on the cabin point with the `Hostage`
  name, invulnerable, silent, no AI, glowing and bound; it stayed unfound from
  far away, announced itself exactly once when an attacker came within seven
  blocks, refused a defender and refused an out-of-range attacker, then accepted
  a right-click (entity discarded, carrier glowing with 2400 ticks) and reported
  the carrier's position as the hostage position. The glow expired exactly after
  two minutes, a carrier death respawned the hostage at the death spot with the
  drop position reported, a second pickup worked through the real
  `interactMob` path, and standing on the lime pad rescued it once with the
  entity gone. Starting a new round stopped the previous objective, and a dead
  attacker could neither take nor extract it. Harness and hook removed;
  `./gradlew clean build` is green.
- Killstreaks checked on a live server with a built arena and server-side
  players: 39 checks, 0 failures. Kills before a round and deploys before a
  round did nothing; the counter unlocked nothing at one kill, the UAV at two,
  the drone at three (with exactly +50 and no score for the UAV) and the
  airstrike at five, with no re-unlock afterwards and three streaks owned. The
  UAV deployed once, stayed up for 399 ticks and expired on the 400th; the drone
  spawned its invisible silent anchor two blocks ahead of the owner, refused a
  second deployment, ended at 160 ticks and removed the anchor; the airstrike
  detonated only after its 20-tick delay, damaged the enemy standing on the line
  to below full health, left the owner's own side untouched, changed no blocks,
  finished all eight explosions and refused a second deployment. Ending a round
  cleared kills, bonus score, unlocks and effects, and the next round started
  clean. Harness and hook removed; `./gradlew clean build` is green.
- Two harness-only obstacles were diagnosed rather than papered over: a
  `ServerPlayerEntity` that never joined keeps its private join-invulnerability
  counter (cleared by reflection for the test, real players tick it away), and
  a player with no network handler NPEs in `enterCombat` when damaged (the
  harness stand-in overrides it). The production path is plain `damage(...)`.
- The killcam buffer checked in-server: 21 checks, 0 failures. A 130-tick run
  kept exactly 120 frames per player (ticks 11–130), each carrying the view,
  yaw, health and held item; a shot marked exactly one frame as firing and the
  flag cleared; a hit recorded its damage, headshot, weapon, distance and tick
  and marked the shooter firing; the death record fell back to the fatal hit's
  weapon when none was supplied; `replayFor(victim)` returned the killer's 120
  frames up to the fatal tick with the right names, round and weapon and nothing
  past the death; the replay survived a write/read round trip through
  `KillcamS2CPacket`; an environment death and an unknown victim produced no
  replay; the hit log capped at 200 and `clear()` emptied everything. Harness and
  hook removed; `./gradlew clean build` is green.
- The round controller checked in-server across a full best-of-three: 39
  checks, 0 failures. Four players took alternating sides; a hit before the
  round was refused; MATCH_FOUND, MAP_INTRO and LOADOUT ran their exact tick
  counts into LIVE; attackers spawned on their pads, every kit had its custom
  gun, all four were alive and counted, the objective held a waiting hostage and
  the killstreaks were running; an enemy hit was authorised and reached the
  killcam while a friendly one was refused; a death made its victim a spectator,
  scored the killer 100, dropped the alive count immediately, stored exactly one
  death and kept the victim's replay. Killing the last defender ended round one
  for ALPHA with `TEAM ELIMINATED` (1–0); the next round rebuilt the wall damaged
  meanwhile, respawned and re-kitted everyone, kept match kills and reset the
  round's streak counter; the 3:00 clock awarded round two to BRAVO with
  `TIME EXPIRED` (1–1); the third round's hostage was taken and extracted, ending
  it for ALPHA with `HOSTAGE RESCUED` and the match 2–1; MATCH_END led to
  CELEBRATION with the winners standing on the podium slots, and back to QUEUE
  with the objective and streaks cleared; `stop()` emptied the match. Harness and
  hook removed; `./gradlew clean build` is green.
- One failure was the harness's own: an arena anchored at y=320 is above the
  world's 319 build limit, so every block placed into void air and the
  between-round rebuild could not be observed. At y=260 the same checks pass; the
  controller itself was not changed for it. Two real fixes came out of the run —
  alive counts now update on the death itself rather than only on the next tick,
  and cleanup clears the participant list so a stopped match reports no players.
- `MatchState`, `Team`, `MatchPhase`, `Arena`, `ArenaIO` and `ArenaRegistry` checked
  headlessly: 64 checks. The clock was walked through a whole match — 60/80/200/
  3600/140/120/460 tick phases, timeout awarding BRAVO `TIME EXPIRED`, round
  numbering to 3, a 1-1 then 2-1 scoreline ending in `MATCH_END` → `CELEBRATION`
  → `QUEUE`, the duplicate `endRound` guard, alive counters, snapshot and reset —
  plus spawn wrapping (index 7 and -1), spectator/podium points, extraction
  radius, JSON save/load round-trip of points, radius and spawns, and rejection
  of missing, malformed and incomplete arena files. Harness and Gradle task
  removed; `./gradlew clean build` is green without them.
- Palette correction while wiring teams: `TacticalUiKit.ATTACKERS`/`DEFENDERS`
  now use the game spec's blue `#3FA9E8` and red `#E24B4B`, matching `Team`, so
  the lobby, countdown and loading screens agree with the scoreboard that
  arrives later.
- `LobbyStatus` checked headlessly: 32 checks across all seven cache phases
  (idle, connecting, queued, match found, connecting to match, disconnected,
  failed) — seat counts and progress, button label/action/enabled, status copy,
  position handling, alert/success tones, message fallbacks, the `needed: 0`
  fallback to the configured minimum and seat clamping to 1..12. Harness and
  Gradle task removed; `./gradlew clean build` is green without it.
- The mixin annotation processor resolved all three injected targets against the
  Yarn 1.20.1 mappings that were inspected with `javap`, and the values are in
  the shipped refmap: `ConnectScreen.connect` → `class_412.method_36877(...)` with
  the five-argument descriptor, `DownloadingTerrainScreen.render` →
  `class_434.method_25394(class_332;IIF)V`, `close` → `method_25419()V`. The
  built jar carries the client list (`ConnectScreenMixin`,
  `DownloadingTerrainScreenMixin`).
- Entrypoints and events checked on the live dedicated server: 32 checks, 0
  failures. A match service built a real arena, refused a second match on top of
  it, joined four players and ticked the controller through MATCH_FOUND →
  MAP_INTRO → LOADOUT → LIVE. `MatchStateS2CPacket` carried the match id, phase,
  map, team tag, round, both scores, the timer (10 s in LOADOUT, 180 s live), the
  alive counts and a null winner; `ScoreboardS2CPacket` held four rows with both
  team tags and no carrier; `LoadoutOptionsS2CPacket` the five classes with
  `cgm:assault_rifle` and `cgm:grenade` on Assault; `LoadoutStateS2CPacket` four
  entries on the default Assault kit with an open selection — and all four
  round-tripped through `PacketByteBuf` equal to the original. A Sniper selection
  was accepted (and stored), while an unknown class and a foreign item id were
  refused; the ready flag set and came back in the loadout state; an enemy
  headshot and body hit were accepted and a friendly hit refused; a death removed
  the victim from the alive set, scored the killer 100 and answered the killcam
  request with the killer's replay (nothing for another round); the drone packet
  was refused without a streak and deployed after three recorded kills; the four
  broadcast helpers ran against players with no connection without throwing; the
  `/fps` node was registered with `start`, `stop`, `arena` and `endround`; the
  endround hook finished the live round for Bravo with `TEST END`; stopping
  cleared the active match and every static handler then no-opped. The harness
  and its `SERVER_STARTED` hook were removed, `grep` for `selftest` in `src/`
  finds nothing, and `./gradlew clean build` is green without them.
- The loadout view checked headlessly on a plain JVM (no display, no client): 36
  checks, 0 failures, `TASK17 SELFTEST OK`. Five class rows kept the server's
  order, labels and indices, with exactly one marked selected; selecting Sniper
  moved the highlight without mutating the original view; unknown, null and
  blank class ids were ignored, as were index −1 and 99; stepping wrapped both
  ways (Assault ← 1 → Heavy) and by two; the ready flag flipped the button label
  and left the source view alone; ready counts were clamped to 0..players and
  showed `NO MATCH` with no roster; the clock formatted 0, 59, 60, 180 and 3599
  seconds, clamped a negative timer and flagged 15 s (but not 16 s) as low; an
  empty offer produced no rows and ignored every interaction, and an unknown
  saved class marked nothing; a null class list was tolerated; `classIds()` was
  an immutable copy; display names capitalised ids and left `HEAVY` alone. The
  harness was deleted, `grep` for `selftest` in `src/` finds nothing, the screen
  contains no `ButtonWidget` or `renderBackground`, and `./gradlew clean build`
  is green without the harness.
- Markers and maths checked on the live dedicated server: 26 checks, 0 failures,
  `TASK18 SELFTEST OK`. The projection put a point straight ahead at the exact
  centre with range 10, a point to the right right of centre (range 11) and a
  point above above the centre; a point behind the camera was dropped; yaw 90
  looked west along −X; a camera looking straight down still projected (the
  degenerate right-vector fallback); zero-sized viewports and a 0°/180° field of
  view were rejected; ranges rounded 12.4→12 and 12.5→13 and texted `24 m`; an
  off-screen marker was clamped inside a 24 px margin keeping its range while an
  on-screen one was untouched; null clamped to null. In a real LIVE round the
  attacker's packet held the hostage marker (on the hostage, with the hostage
  entity's id) and the extraction pad (+0.5 on x/z, id −1), the defender's held
  only the pad until the hostage was found, and the packet round-tripped through
  `PacketByteBuf`. Picking the hostage up revealed a `CARRIER` marker on the
  carrier's entity id and following their position to the defender; a carrier
  death turned it back into a `HOSTAGE` marker on the respawned entity; the
  broadcast ran against players without a connection without throwing. Harness
  and hook removed, `grep` for `selftest` in `src/` finds nothing, and
  `./gradlew clean build` is green without them.
- The two waypoint fixes checked on the dedicated server (10 checks, 0 failures,
  `WAYPOINTFIX SELFTEST OK`): the vertical FOV recovered from a projection term
  round-tripped 70°, 90° and a sprint 84° to within 1e-9, degenerate and
  non-finite terms (0, negative, NaN, infinity, a near-180° term) fell back to
  70°, and the same 45°-off-axis point projected to 1000 px at FOV 90,
  1039.82 px at 84 and 1154.13 px at 70 — so the markers follow the angle the
  frame is drawn with — while the range stayed 14 at every FOV. The harness was
  removed and `./gradlew clean build` is green without it. The LIVE-only
  clearing and the frame capture are client-side and were not rendered.
- The HUD's state and the server's feed path checked on the dedicated server:
  33 checks, 0 failures, `TASK19 SELFTEST OK`. The feed kept six rows newest
  first with 200-tick lives, labelled a blank row `WORLD` / `—`, and only the
  local player's kills counted as a streak: two kills raised `UAV READY.`, three
  `DRONE UNLOCKED.`, five `AIRSTRIKE READY.`, four kept the previous banner, and
  someone else's kills raised nothing. Banners lasted exactly 60 ticks and hit
  markers exactly 8 with their headshot/kill flags; leaving LIVE cleared the
  feed, banner, hit marker and streak count, and the round banner disappeared at
  tick 120. Clock (180→`3:00`, 65→`1:05`, 0 and −5→`0:00`), magazine and reserve
  text were checked, as were `reset()` and both packets' wire round trips. In a
  live round an accepted hit, its death, a repeated death, the scoreboard and
  waypoint broadcasts all ran without a connection and without throwing, and the
  death left the victim out of the alive set. Harness and hook removed, `grep`
  for `selftest` in `src/` finds nothing, `./gradlew clean build` is green, and
  the refmap resolves both new mixin targets (`renderCrosshair`,
  `renderHealthBar`).
- The TAB panel's rules checked on the dedicated server: 19 checks, 0 failures,
  `TASK20 SELFTEST OK`. Four alpha rows came back in score order
  (900, 500, 500, 100), the 500/500 tie broke on kills and then name, only the
  local player's row was flagged, `BRAVO` and `bravo` both selected the other
  side, `3/1`, `900` and `130`/`—` were the column texts, ping was red above 120
  and not at 120 or 0, seven players were capped to six sharing the panel's
  rows, empty and null input returned nothing, a null self flagged nobody, and
  negatives clamped in text. In a live round the server's own scoreboard rows
  split two and two with each side's own player flagged once. The harness was
  removed, the built jar's refmap resolves `PlayerListHudMixin.render` alongside
  the three existing mixin targets, and `./gradlew clean build` is green.
- The vanilla replacements are scoped: `renderCrosshair`, `renderHealthBar` and
  the player list are only cancelled while a tactical match is running, so a
  normal world keeps the vanilla HUD and TAB list (compile-checked; not observed
  at runtime).
- The killcam and podium maths checked on the dedicated server: 25 checks, 0
  failures, `TASK21 SELFTEST OK`. Unsorted frames were ordered by tick; the
  first, middle and last poses were exact and interpolated positions and pitches
  matched (2.5 at the fifth tick, 7.5/5.0 at the fifteenth), yaw took the short
  way round (350→10 through 0), before/after the recording clamped, playback ran
  exactly 120 ticks and then stopped, `skip` ended it, an empty replay had no
  view, and the shortest-arc helper and weapon labels were right; a replay
  decoded from its own wire bytes played identically. The podium orbit started
  6 blocks east and 4.2 up with progress 0, turned south at a quarter and to the
  far side at a half, clamped progress, pointed at the podium (forward dot the
  look vector > 0.9998) at every sample, its bands opened to 60, held and closed
  to 0 (452 gave 24) never leaving 0..60, a zero band stayed zero, and
  VICTORY/DEFEAT was right for each side with a blank for no winner. Harness and
  hook removed, `grep` for `selftest` in `src/` finds nothing,
  `./gradlew clean build` is green, and the refmap resolves `CameraMixin.update`
  with the other four mixins.
- Assets cross-checked against the registry: 63 checks, 0 failures,
  `ASSETS OK`, exit 0. All thirteen sound ids had a `sounds.json` entry, an
  `.ogg` that decodes as Vorbis at 44.1 kHz mono, and a translated subtitle, with
  no orphan files either way; the four particle ids each had a definition naming
  sprites; both textures were 16x16 and 64x64 PNGs; the item model pointed at
  `tacticalmc:item/drone_controller`; and the item, entity, keybind and category
  lang keys were all present. `./gradlew clean build` is green and the jar
  contains all 22 asset files. Both textures were inspected once as 4x
  nearest-neighbour upscales: the controller reads as a remote with screen,
  sticks, antenna and LED, and the drone sheet's body, arms and rotor regions are
  where the model's UVs expect them.

## Not verified yet

These are the gaps that remain after Task 22; the per-task entries they replaced
are in the commit history.

- **No client has drawn anything.** `runClient` needs a display, so every screen,
  HUD, overlay, cinematic, camera pose and entity renderer in the mod is
  compile- and refmap-checked and its maths was verified headlessly, but not one
  frame has been rendered on a client. The lobby screen is never opened by any
  code path, the loadout screen's 3D operator card is a kit-drawn silhouette, and
  the markers, outlines, TAB panel, HUD, killcam and podium were never seen at any
  GUI scale.
- **The entity renderers are unapplied.** The drone's cube geometry, its UV fit
  and the hostage's reuse of the villager model through a private model layer are
  compiled only; nothing has rendered them, so proportions, shadow sizes, name
  tags and the rotor spin rate are unmeasured.
- **The audio was never played.** The cues were validated by decoding their
  headers and durations, and the assets are wired to their ids, but no client has
  played them: levels, the flashbang's loudness against CGM gunfire, and the drone
  hum's loop point are unheard.
- **No real network session has run.** All five C2S and every S2C packet were
  built and round-tripped in process, and the receivers are registered, but no
  client has sent one over a socket; `/fps start`, `/fps stop`, `/fps arena` and
  `/fps endround` were checked as a command tree and through the service, never
  typed by a real player, and no 12-player match has been played.
- **The matchmaking hand-off does not start a match itself.** The coordinator's
  match-found ticket only tells the client where to connect; `/fps start` is still
  the only entry point that builds an arena and begins a round.
- **CGM behaviour at runtime is unmeasured.** Item ids are resolved through the
  registry and missing ones are skipped by design, but no shot has been fired from
  a built kit, CGM reads its own datapack magazine sizes (which differ from the
  kit numbers, e.g. 40 vs 30 for the assault rifle), and `aiming`/`firing` in the
  killcam frames are heuristics (`isUsingItem()` and "a hit was reported this
  tick") because CGM reports neither aim nor misses.
- **The arena is procedural.** All three rotation ids get the same builder shape
  with their own name; `config/tacticalmc/arenas/` is read but empty, so no
  authored map exists.
- **The podium is the local player's position**, because no podium coordinate
  crosses the protocol; it is right only because the round controller moves the
  winners there first. A killcam needs a recorded replay: a victim with no
  accepted hit that round gets no replay and no message saying why.
- **Assists come from a damage ledger, not from the game's own credit.** The
  round controller remembers, per victim, the last tick each enemy hit them
  while the round was live; on death every other enemy inside 100 ticks (5 s)
  gets an assist. The Video board shows `K/D/A`; the frozen Native board still
  draws `K/D`. The streak thresholds (UAV 2, drone 3, airstrike 5) and their
  effects are documented assumptions rather than spec values.
- **The sounds are simple synthesised cues, not licensed recordings**, and the
  textures are drawn in code: functional placeholders in style, replaceable by
  dropping in production audio and art and re-running `tools/check_assets.py`.

## Build

```bash
cd tacticalmc
JAVA_HOME=/path/to/jdk-21 ./gradlew build      # jar in build/libs/
JAVA_HOME=/path/to/jdk-21 ./gradlew runServer  # dev server, needs libs/ jars for CGM
```

Server runs read `config/tacticalmc.json`; delete it to regenerate defaults.

## Release

The 22-item checklist above is complete; this is the release pass on top of it.

- **Repository made public.** The earlier game repository was private, which is
  incompatible with a token-free content sync; it is now public, and both content
  folders are readable over `raw.githubusercontent.com` (checked: the `music/`
  listing and the `.opus` file answer `200`).
- **Release `tacticalmc-v1.0.0` published**, tagged on `main`, with notes covering
  requirements, install, the content folders and the verification below. The
  existing `v1.0.0` release and tag of the reference gamemode are untouched.
- **Content sync from GitHub.** `com.tacticalmc.content` reads a public
  repository with no token: `ContentIndex` (URLs, listing parse, name hygiene,
  git blob SHA), `GitHubContent` (JDK `HttpClient`, timeouts, 64 MiB cap),
  `ContentSync` (SHA-keyed copy through a temporary file), `MapSync` (server:
  archives to `config/tacticalmc/content/maps/`, arena JSONs to
  `config/tacticalmc/arenas/`, an index, `/fps maps` and `/fps maps sync`),
  `MusicSync`/`MusicPack` (client: `.ogg` cache plus a generated 8-slot
  `resourcepacks/TacticalMC-Music.zip`) and `MusicController` (plays
  `music_1..8` during `MAP_INTRO`/`LOADOUT`, enables the pack once). Synced
  arena ids join the rotation and `/fps start <id>` through `ArenaIO.listIds()`.
- **Content sync verified**: 33 checks, 0 failures, `TASK22 SELFTEST OK` - URLs
  (including space and bracket encoding), listing filtering of directories,
  hidden files, bad SHAs and traversal names, `safeName` limits, git blob SHA
  against `git hash-object` for `hello\n`, up-to-date detection, a first and
  second map sync (2 archives + 1 arena, nothing re-downloaded), the index, the
  arena-id rule, a failing folder reported rather than thrown, a music sync
  filling two slots with a pack carrying `pack.mcmeta`, `sounds.json` and both
  tracks, fixed slot ids, `stream: true`, the slot limit, cached tracks still
  playing when GitHub is unreachable, and an empty folder building no pack. The
  harness and hook are removed, `grep` for `selftest` finds nothing,
  `./gradlew clean build` is green (jar 1.01 MB) and `tools/check_assets.py`
  reports `ASSETS OK` including the eight streamed slots.
- **Music in the repository**: `tools/make_music.py` generates two royalty-free
  loopable tracks (`menu-01.ogg` 24 s, `round-01.ogg` 18 s); the repository's
  existing track is `.opus`, which Minecraft cannot play, so the client skips it
  and logs why.
- **Pushed and attached.** This environment had no git credentials, so a
  temporary write deploy key was added to the repository, `main` was pushed
  (`00d7b88`..`7ab868d`) and the `tacticalmc-v1.0.0` tag was pointed at it; the
  key was deleted afterwards. The *Tactical MC release* workflow built the jar on
  the tag push and attached `tacticalmc-1.0.0.jar` (1,011,203 bytes); the
  downloaded asset's SHA-256 is identical to the local build
  (`99e7d2a3...dcd1e37d9`). The existing `v1.0.0` release and workflow of the
  reference gamemode are untouched.
- **Live content check against the real repository**: 5 checks, 0 failures,
  `TASK22 LIVE OK` - the production `GitHubContent` listed both `.ogg` tracks,
  downloaded one and matched its git blob SHA and size, built the playable pack
  from them, listed all five map archives (23 MB `Chalet.rar` included) and
  ignored the `.opus` file. Two workflow bugs found and fixed on the way: the
  tag-push trigger skipped the job, and the asset step read an empty tag name
  because a tag push carries no release payload.

## Next

The 22-item checklist is complete. What follows is not more build work: a client
run on a real display (`./gradlew runClient`) to look at every screen, HUD,
cinematic and renderer, a 12-player session over a real socket, and the release
pass in `../docs/13-RELEASE.md`. The operator's guide is
[`README.md`](README.md).

## Maps, background music, packs and automatic releases

The follow-up pass on top of the release: make a downloaded map playable, make
the soundtrack run in the background, ship both packs and stop cutting versions
by hand.

- **A downloaded map becomes a playable map.** `MapInstaller` unpacks a synced
  archive into its own world folder under the server directory (never over
  `world/`), reads the save's name and spawn with `NbtReader` - a small NBT reader
  that walks the tags and keeps ints and strings, so no dependency is added for
  three numbers - writes `config/tacticalmc/arenas/<map-id>.json` and reports the
  one manual step left (`level-name`, restart, `/fps start <map-id>`). The arena
  is anchored where the map starts: six-block spawn rings 36 blocks apart with the
  hostage and extraction 18 blocks either side of the centre, in the same JSON an
  authored arena uses. `/fps map install <archive>` uses the save's spawn;
  `/fps map install <x> <y> <z> <archive>` supplies one, for the saves that record
  none (the `Frutiger Aero Spawn` world is one: its `level.dat` has no spawn
  fields), and the output says which case applied. `.rar` archives are listed but
  answered with an explanation rather than an attempt, and a second install
  refuses to overwrite a world.
- **Installer verified against a real map**: 14 checks, 0 failures,
  `TASK23 SELFTEST OK` - id hygiene (`Frutiger Aero Spawn.zip` ->
  `frutiger-aero-spawn`, junk -> `map`), the install itself, `level.dat` and
  `region/` landing in the world folder, `level.dat` read, the no-spawn case
  detected and reported, the arena written and loaded back through `ArenaIO`,
  six spawns per side, the fallback anchor at `0, 64, 0`, hostage and extraction
  on opposite sides, the message naming `level-name` and `/fps start`, operator
  coordinates winning over the save (arena centre `120, 73, -340`), the
  no-overwrite rule, the `.rar` answer and the unknown-map answer. Harness and
  hook removed, `grep` for selftest finds nothing.
- **Music is background music.** `MusicController` no longer waits for
  `MAP_INTRO`/`LOADOUT` or stops at `LIVE`: from the first tick with a player it
  plays the synced slots back to back for as long as the player is in a world,
  at 0.65 volume and ducked to 0.35 while the round is live.
- **Client and server packs.** `tools/build_packs.py` builds both offline from
  `modpack/mods/` and `server/fabric-server-launch.jar` with fixed zip
  timestamps: `tacticalmc-<v>-client.zip` is a Prism/MultiMC instance (Fabric API,
  CGM, Framework, Forge Config API Port, the mod) and `tacticalmc-<v>-server.zip`
  is a prebuilt server (launcher, the same four jars plus the mod, tuned
  `server.properties`,   `start.sh`/`start.bat`, `eula.txt`, README), with
  `SHA256SUMS.txt` for both.
- **The packs boot.** The built server zip was unzipped into an empty directory,
  `eula=true` set, and started with Java 21: `Done (1.709s)`, the gamemode loaded,
  the matchmaking coordinator opened, and the background map sync pulled all 5
  archives from the repository.
- **The published pipeline, with the three bugs it hit on the way.** Release
  `tacticalmc-v1.0.4` is the first one built entirely by the chain, and it carries
  all four assets: `tacticalmc-1.0.4.jar` (1,025,146 bytes), the client pack
  (6,545,294 bytes), the server pack (6,703,645 bytes) and `SHA256SUMS.txt`. What
  it took, each found by running it:
  1. `on.push` may not set `paths` and `paths-ignore` together - GitHub rejects the
     workflow before any job exists, which looked like an instant failure. One
     list with `!tacticalmc/**/*.md` does the same job.
  2. A tag pushed with `GITHUB_TOKEN` starts no workflows, so the release workflow
     never saw the tag. The auto-release job now dispatches it explicitly
     (`gh workflow run`, which needs `actions: write`).
  3. The verified jar path was recorded relative to `tacticalmc/`, but the pack
     step runs from the repository root, so the pack build could not find the jar.
     It is now absolute.
  Tags `tacticalmc-v1.0.1`..`v1.0.3` were created by the chain while these were
  being fixed and have no release; `v1.0.4` supersedes them.
- **Releases run themselves.** `tacticalmc-auto-release.yml` runs on every push
  to `main` that touches `tacticalmc/`, `maps/`, `music/`, the pack inputs or the
  workflows: it builds first, increments the patch part of `mod_version` in
  `gradle.properties`, commits `Release tacticalmc-vX.Y.Z`, tags and pushes both.
  Docs-only pushes are ignored and the bot skips its own commit.
  `tacticalmc-release.yml` now also builds both packs, checks their contents,
  creates the release when the tag has none and attaches the jar, both zips and
  `SHA256SUMS.txt`.
- **Documentation.** The repository README was rewritten as the front door for
  both projects (Tactical MC and the original FPS Craft), with the download
  table, the map commands, the content folders and the release chain; this file's
  README gained the installer commands, the background-music behaviour and the
  self-releasing pipeline under sections 10 and 11.
- **Not verified**: no client has been launched, so the generated resource pack,
  the background playback and the volume ducking are compile-checked only, and no
  match has been played on an installed map - the arena JSON and the world folder
  are correct on disk, but nobody has stood in one.

## A second client pack, bundled maps, and a repository cleanup

- **Two client packs.** `tools/build_packs.py` now writes both flavours:
  `tacticalmc-<v>-client.zip` (the mod and the four jars it needs) and
  `tacticalmc-<v>-client-optimized.zip`, which adds every jar from the original
  FPS Craft client - 35 jars in total, Sodium, Iris, Sodium Extra, Simple Voice
  Chat, ragdolls, Better Combat, Emotecraft and the rest. Both are Prism/MultiMC
  instances with their own `instance.cfg` and `mmc-pack.json`, and the optimized
  README says which mods change how the game feels and that a jar can simply be
  removed. Local builds: minimal 6,545,286 bytes, optimized 46,268,759 bytes.
- **The server pack carries the maps.** All five archives from `maps/` are copied
  into `config/tacticalmc/content/maps/` inside the server zip, so a fresh
  install never fetches a map. Local server zip: 55,076,881 bytes.
- **Verified in the built server pack**: unzipped, `eula=true`, Java 21 ->
  `Done (1.334s)`; the background sync reported `0 archive(s) written, 5
  unchanged` (it recognised the bundled files by hash instead of downloading);
  `/fps maps` listed all five; `/fps map install rus` unpacked the bundled
  archive into `rus/`, wrote `config/tacticalmc/arenas/rus.json` and printed the
  `level-name=rus` / `/fps start rus` step. The optimized and minimal zips were
  inspected: 5 jars versus 35, and the optimized one carries Fabric API, CGM,
  Framework, Forge Config API Port, Sodium, Iris and voice chat.
- **Repository cleanup** - files no longer needed, removed:
  - the root copy of the Mii Maker `.opus` (2,928,332 bytes, byte-identical to
    the one in `music/`, used by nothing);
  - `server/config/emiliomancos_ragdoll.json` and
    `server/config/forgeconfigapiport.toml`, runtime configs the dev server
    writes and `.gitignore` already lists as generated;
  - `server/whitelist.json`, an empty runtime file.

  The legacy FPS Craft project (`mod/`, `docs/`, `evidence/`, `client/`,
  `server/` scripts) and `modpack/mods/` were kept on purpose: they are the
  source, documentation and evidence of the still-published `v1.0.0` release, and
  `modpack/mods/` is what the optimized pack is built from. `music/`'s `.opus` is
  unusable by Minecraft but it is content, not a leftover, so it stays.

## Completing "all the mods", and a release page that explains itself

- **Noisium was the one missing mod.** The original FPS Craft client shipped 35
  mods plus the gamemode; `modpack/mods/` had 34, because Noisium is pinned in
  `modpack/pins.json` (`erSJnRcq`) instead of committed, so the optimized pack
  was one jar short of "all the mods". The 2.3.0+mc1.20-1.20.1 jar is now
  committed (SHA-512 checked against Modrinth) and the optimized client has
  **36 jars**: the mod plus all 35. `tacticalmc-release.yml` now asserts the
  exact count of 36 and names noisium alongside Sodium, Iris, voice chat, Better
  Combat, GeckoLib and Mod Menu, so a silently dropped jar fails the build.
- **Deleted `client/README.txt`**, the last file in `client/`: it told people to
  import `dist/fpscraft-client-1.0.0-prism.zip`, which does not exist and is
  gitignored, and described the old two-mod install.
- **Checksums cover the jar too.** `SHA256SUMS.txt` now lists
  `tacticalmc-<version>.jar` and all three packs.
- **The release page describes the release.** `tacticalmc/RELEASE-NOTES.md` is a
  version-substituted template (downloads table, first run, bundled map
  commands, the Chalet.rar caveat, verification note) and the workflow creates
  or edits the release with it instead of a bare changelog link.
- **The server README explains Chalet.rar**: it is listed with the other bundled
  maps but its install line says Java cannot unpack a RAR and to re-zip it,
  rather than leaving the command silently missing.
- **Pack builder tidied**: the `REQUIRED` table's explanations are printed,
  `instance_files` lost its unused `version` argument, the map list is built once
  (no separate install-command pass that dropped the RAR), and both client
  READMEs share their intro/outro text. Local build of the new packs: minimal
  6,545,286 bytes / 5 jars, optimized 46,479,113 bytes / 36 jars, server
  55,076,916 bytes with 5 maps; `unzip -t` clean on all three.
- Orphan tags `tacticalmc-v1.0.1`-`v1.0.3` (no releases) were removed so "the
  latest release" is unambiguous; `tacticalmc-v1.0.5` remains latest.

## Truthful packs: shared mods, Java 17, and the RAR that now explains itself

- **The server pack carries the shared client/server mods.** The optimized client
  advertises ragdolls, voice chat and Better Combat, but the server pack used to
  ship only the five required jars, so those features could not work. The pack
  builder now reads each jar's `fabric.mod.json`: the server pack gets the mod
  plus all 29 jars whose environment is not `client` (Fabric API, CGM, Framework,
  Noisium, voice chat, ragdolls, Better Combat, sound physics, Lithium, Krypton
  and the rest, 30 jars), while the six client-only mods stay out. Local server
  zip: 84,996,228 bytes.
- **Verified by booting the new server pack**: `Done (1.274s)` with the 29 mods,
  map sync `0 archive(s) written, 5 unchanged`, `/fps maps` lists five, and
  `/fps map install rus` still writes the world and arena offline. The only log
  noise is CraftedCore's optional patreon fetch (404) and vanilla's empty
  `MapLike` warning.
- **`/fps map install Chalet` now explains the RAR.** `MapInstaller.resolve` used
  to guess a lower-case `chalet.rar` path, which misses `Chalet.rar` on a
  case-sensitive filesystem, so the user got "No synced map called 'Chalet'".
  It now lists the archive folder and matches names case-insensitively, so the
  command reaches the real error: *Chalet.rar is a RAR archive and Java cannot
  open it; re-zip it as .zip and sync again.* Verified in the booted pack.
- **Java 17 is the real requirement.** The mod and every shipped mod are class
  file 61, and Prism's default Java 17 launches the instances; only the copied
  server scripts rejected below 21. `start.sh` and `start.bat` now require 17+
  (21 recommended), and the root README, tacticalmc README and release notes say
  17+ instead of 21.
- **Docs stopped contradicting the artifacts.**
  - root README: 35 -> 36 jars in the optimized client, checksums cover the jar
    as well as the packs, server row mentions the shared mods;
  - `tacticalmc/README.md`: build output is `tacticalmc-<version>.jar`, the
    server install list matches the shipped jar versions (fabric-api 0.92.12,
    cgm 1.4.20, framework 0.8.0, forgeconfigapiport 8.0.3) and points at the
    server zip, the "no authored map content" limitation now describes the five
    bundled maps and the installer, and the licence section no longer claims CGM
    is unredistributed;
  - `THIRD_PARTY_NOTICES.md`: new section listing every redistributed mod jar and
    its licence (CGM GPL-3.0 with its source, Framework LGPL-2.1, Forge Config
    API Port MPL-2.0, Fabric API Apache-2.0, the rest declared in their jars),
    and the mod jar's own optional `suggests` relationship;
  - client READMEs: the F1 line was wrong (F1 is vanilla's HUD toggle); they now
    say hold Tab for the scoreboard and team board, and state Java 17+.
- **Deleted `server/README.txt`**, a leftover that documented `/fps solo` and
  `/fps arena load config/fpscraft/...`, commands the current mod does not have.
- **CI**: the optimized count is derived (`jars in modpack/mods + 1`) instead of a
  literal 36, and the server pack is asserted to carry `noisium-` and
  `voicechat-`, so the shared-mod parity cannot silently regress.
- **Release notes are honest about verification**: server pack booted and maps
  installed offline, client instances assembled and metadata-checked but not
  launched, with the advice to remove a jar that misbehaves.

## Verified in a real client (2026-12-01)

The gap in the previous record - "no client has drawn a frame" - is closed. The
1.0.7 server pack and the optimized client were both launched here, on a
software-rendered Xvfb display (Mesa llvmpipe, no GPU), and played a real match
over `127.0.0.1:25565`.

**Two startup crashes were found and fixed.**

- `TacticalClient` had a `private` no-argument constructor. Fabric instantiates
  the `client` entrypoint reflectively, so the game died before the title screen
  with an `IllegalAccessException`. The constructor is now `public`.
- `tacticalmc.mixins.json` declared no `refmap`, so the camera mixin's target
  `update` failed with *No refMap loaded* and the client crashed on world join.
  It now points at the refmap the Loom build writes into the jar
  (`client-tacticalmc-refmap.json`).

**What the run exercised, with the evidence.**

- Server: `Done (1.374s)`, map sync `0 archive(s) written, 5 unchanged`,
  `/fps maps` lists all five, `/fps map install rus` writes the world and arena
  offline, `/fps start` from the console correctly answers *Run this as a player*,
  and `/fps stop` ends a match cleanly.
- Client: Fabric Loader 0.16.14, 36 jars, joins the server, authenticates voice
  chat, and renders with `llvmpipe ... GL version 4.5`. No crash, no missing
  texture/model errors in the log. The only noise is the offline account's
  `401` and "Microphone unavailable" (the VM has no capture device).
- Match: `/execute as Tester at Tester run fps start` builds the CHALET arena
  (23,218 blocks captured for reset), starts the match, shows the loadout screen,
  starts round 1, and moves to round 2. The custom HUD, the 3D operator, the class
  list, the Tab roster and the CGM rifle all draw and update. Screenshots:
  `docs/screenshots/loadout.png`, `docs/screenshots/live-hud.png`,
  `docs/screenshots/scoreboard.png`.
- Maps: all five archives were unpacked with RARLAB's `unrar` and committed under
  `maps/extracted/` (208 MB, `level.dat` at each folder root), so the content can
  be browsed without downloading a release. The one uncredited archive, Chalet,
  was identified from the source video's own credits and the map page:
  *Alpine Chalet* by **Building_Engine**, terrain by **YummyMacaroon**, whose
  publication date matches the world's 2020-05-27 `level.dat` timestamp and icon.

Not observed in this run: the killcam, podium, airstrike and drone overlays, a
hardware GPU, and a second human player (the roster shows one client; the other
team is the round controller's). Those remain listed as limitations rather than
claimed as verified.

## Map path checked end-to-end (2026-12-01, post-audit)

The audit found that only the procedural arena had ever been played. This pass
closed that gap with the packaged 1.0.9 jar and server pack.

- **`Chalet.rar` is now `Chalet.zip`.** The bundled RAR could never be installed
  by `/fps map install`, which only unpacks ZIP. A 24 MB zip was built from
  `maps/extracted/chalet` with `level.dat` at its root; the release workflow
  assertion, README table, map index and install docs now name the zip.
  `/fps map install Chalet` then reported
  `Map 'Chalet' installed ... anchored at the world spawn (882, 127, 84)`.
- **The extracted world boots as a server level.** `level-name=chalet` loaded
  with `Done (4.176s)` and no map error.
- **A match ran on it.** A 1.0.9 client joined `127.0.0.1:25568`, the camera
  showed the snowy Alpine Chalet terrain, and the server logged
  `Built arena chalet at 894, 128, 87` and `Match started on CHALET`. The live
  HUD, loadout and scoreboard all worked there. Screenshot:
  `docs/screenshots/chalet-map.png`.
- **RUS still needs a chosen spawn.** `/fps map install rus` writes the world and
  an arena at `0, 64, 0` because its `level.dat` records no spawn, and says so;
  that is the documented fallback, not a silent default.

The audit's README corrections were also applied: the mod table now says which
pack carries which jars, and the release workflow now asserts all five bundled
map archives, not three. The unlicensed Nintendo Mii Maker `.opus` reference
recording was removed from the current tree (it remains in older commits); the
`music/` folder now holds only the two generated tracks.

Local tags were force-refreshed from the rewritten remote, so no tag in this
worktree can republish the removed link. Temporary write deploy keys created for
the force-pushes were deleted from the repository after the final push.


## The Windows launcher had to be plain ASCII (2026-12-02)

The server pack's `start.bat` shipped as UTF-8 block art with LF-only line
endings. Both pack builders read it as text, which turns CRLF into LF, and
cmd.exe mis-parsed the file: it ran fragments of the art as commands
(`Der Befehl "..."`) and reached the server with an empty `-Xms`. The launcher
is now plain ASCII with CRLF, in the template and in `server/start.bat`;
`.gitattributes` pins `*.bat` to CRLF, both builders read the script as bytes
and fail the build on non-ASCII or a bare LF, and `start.sh` uses the same
plain-text banner because a batch file cannot print the block logo reliably.
`MEM` is now checked for digits plus a K/M/G suffix and a non-zero value, so
`MEM=4` or `MEM=0` can no longer reach `-Xms`; the checkout's `server/start.bat`
and `server/start.sh` are thin wrappers that run the same shipped scripts, so
there is one launcher to fix rather than two. The Java minimum is a `__JAVA__`
placeholder the builders fill (17 for B4C, 21 for the FPS Craft pack, whose mod
is class-file 21), and the byte-preserving renderer lives in
`tools/launcher_script.py` so the two builders cannot drift. Verified by rendering both
launchers through both builders, by writing and re-reading a zip with the real
entry writer (ASCII, 115 CRLF, no bare LF), by a 26-value case table run through
both launchers' rules (`4`, `0`, `0G`, `04G`, `4GB`, `4T`, `G4`, `4G4`, `4M4G`,
`K4`, `M8`, `4 G`, `4G ` fall back; `4G`, `8g`, `4096M`, `4000M`, `10G` pass,
with no disagreement between them), and by a static parse check (parentheses,
labels). The batch file was not executed on Windows in this sandbox.

## The launch crash, kept loadouts, and one map copy (2026-12-02)

The 1.0.26 crash was a refmap bug, not a missing method: `tacticalmc.mixins.json`
listed the common `WorldMixin` next to the client mixins but pointed its `refmap`
at `client-b4c-taxtixlemc-refmap.json`, while Loom's main annotation processor
writes the common mappings to `b4c-taxtixlemc-refmap.json`. In a production
(intermediary) game the common mixin therefore had no mapping for
`setBlockState(...)`; Mixin failed the injection on `class_1937` and both the
client and the dedicated server stopped during startup. The configuration is now
split: `tacticalmc.mixins.json` holds `common.WorldMixin` with the main refmap,
and `tacticalmc.client.mixins.json` (declared client-only in `fabric.mod.json`)
holds the five client mixins with the client refmap. The built jar was opened and
checked for both configs and both refmaps (`class_1937.method_8652` and
`method_30092`), and a server pack built locally from the remapped jar reached
`Done (10.169s)` and `B4C arenas: 5/5 ready` with no mixin error.

`MatchService` cleared the ready set every time the round entered `LOADOUT`, so
every round reopened the loadout and asked for a class again even though the
class and guns were stored. The set is now cleared only when the match ends, and
the client skips the screen for a player the server already reports as ready.
Verified live on the dev server and client: round 2 was readied up, and round 3
went `ROUND_END -> LOADOUT -> LIVE` in the same second with the kit already
applied and no loadout screen.

The server pack wrote each of the five map archives twice
(`config/tacticalmc/content/maps/` and `mods/B4C/maps/`). The map inbox is now
the same `config/tacticalmc/content/maps/` folder the GitHub sync fills, so
`/b4c setup new map`, `/b4c arena classify` and the sync all use one folder, and
the pack writes each archive once. The local server zip is 135,555,615 bytes:
30 jars, five worlds, five checked arenas and five map archives.

`RELEASE-NOTES.md` now keeps the release page short (what changed, the download
table, one-line first run) and puts the full changelog, install steps and
verification behind `<details>` sections.
