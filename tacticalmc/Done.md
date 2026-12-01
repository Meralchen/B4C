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
| 17 Loadout Screen | DONE | `LoadoutView` (pure state: the server's class ids, the selected class, row labels/index, wrap-around stepping, ready toggle and label, ready count with clamping, `M:SS` clock with a 15 s low-time flag, tolerant of null/empty/unknown input) and `TacticalLoadoutScreen` on `TacticalUiKit` (loadout title and round clock, the Attack/Defend chip and objective line, five 348x90 class rows at x=53 y=168 step 107 with hover/selection, Primary/Secondary/Gadgets panels at x=473 with item names resolved from the registry and raw ids for missing items, an operator card with a kit-drawn figure, name, side, class, ready bar and `READY`/`UNREADY` button, keys 1–5, up/down and R, ESC to close), with `TacticalClient` opening it once per round on `LOADOUT` and closing it when the round goes live |
| 18 Waypoints & Outlines | DONE | `WaypointMath` (world offset → camera space, perspective projection, the frame's vertical FOV recovered from its projection matrix (`fovFromProjection`, so sprint/aim multipliers are included), off-screen clamping that keeps the range, rounded block range, `m` text), `CameraProjection` (captures that FOV in `WorldRenderEvents.LAST`), `MatchPackets.waypoints` (the hostage or its carrier plus the extraction pad, side-filtered so defenders only see a found hostage, entity ids for moving markers and −1 for the static pad) sent by `MatchService` every 10 ticks during LIVE, and the client `WaypointOverlay` (10x8 pin head on an 11 px stem, label + range on a dark strip, through walls on the HUD, entity-lerped positions, only while the phase is LIVE, hidden with screens/HUD) with `HostageOutline` (a hostage-only box drawn through walls with the depth test off); `TacticalClient` forgets the markers the moment the phase leaves LIVE |
| 19 Tactical HUD | DONE | `HudState` (pure: six-row kill feed with 200-tick rows, streak banners raised by the local player's own kills at the 2/3/5 thresholds with a 60-tick life, an 8-tick hit marker with headshot/kill flags, the 120-tick `TIME: 3:00` round banner, `M:SS` clock and magazine/reserve text, all cleared when the phase leaves LIVE) and `TacticalHud` on `TacticalUiKit` (score strip with six skin faces per side from the scoreboard packet, 40x44 score tiles, 2.2x clock red under 15 s, alive counters, objective chip and line, opening banner, ten kit-drawn hearts at x=549 plus the armour plates, weapon name, 2x magazine red at zero and the reserve, 3 px/2 px crosshair, fading hit marker, team-coloured kill feed with headshot tag, streak banner and streak count), `InGameHudMixin` cancelling vanilla's crosshair and hearts, and `MatchService` sending `KillfeedS2CPacket` to every player on a death plus a `HitmarkerS2CPacket` to the shooter (kill variant with the last hit's headshot/damage/distance) |
| 20 TAB Scoreboard | DONE | `TabBoard` (pure: two sides from the scoreboard packet, score → kills → name ordering, six-row cap, local-player flag, `K/D` and score text, ping with a dash when absent, red above 120 ms) and `TabBoardOverlay` on `TacticalUiKit` (the HUD spec's 776 px panel at x=252, y=96: 32 px header with NAME/KDA/SCORE/PING, then for each side a 68 px card and six 38 px rows with 28 px skin faces, self highlight, dead dimming and a HOSTAGE tag for the carrier), shown while TAB is held with `PlayerListHudMixin` cancelling the vanilla list; `HudFaces` shares the skin-head drawing with the HUD, and the vanilla list/crosshair/hearts are only replaced while a tactical match is running |
| 21 Killcam & Podium | DONE | `KillcamPlayback` (pure: 120-tick playback of the killer's recorded frames at 20 TPS, position/pitch lerp and yaw on the shortest arc, exact-frame landing, clamping before/after the recording, progress, killer/victim/weapon labels, wire round trip) and `PodiumCamera` (pure: a 6-block, 4.2-high orbit around the podium with look-at yaw/pitch kept on target, 60 px letterbox bands opening and closing over 20 ticks, VICTORY/DEFEAT text), `Cinematics` (asks the server once per round when the local player is dead or spectating, plays the replay, runs the podium clock during CELEBRATION), `CinematicOverlay` (killcam letterbox with `KILLED BY`/weapon and progress; MATCH_END VICTORY/DEFEAT, scoreline and the winning line-up with 64 px faces; CELEBRATION bands with the result in the lower band) and `CameraMixin` (poses the camera at the killcam frame or the podium orbit at the tail of `Camera.update`, leaving the player untouched) |
| 22 Assets & Runbook | pending | — |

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

## Not verified yet

- Client rendering and any screen/HUD (`runClient` needs a display); renderers
  arrive in Tasks 12/13. `MatchCountdownScreen`, `TacticalUiKit` and
  `TacticalLoadingScreen` and `TacticalLobbyScreen` compile but were never
  drawn, the two client mixins were never applied at runtime, and the lobby is
  not reachable yet: nothing opens it or starts a queue until the client
  entrypoint in Task 16.
- Packet receivers: the four C2S handlers are registered (Task 16) and were
  exercised through the service directly, but no real client has ever sent one
  over a socket; the S2C side was built and round-tripped without a connection.
- `MatchState` is not ticked by anything yet: the round controller that owns it
  is Task 15, and no packet carries it until Task 16.
- Nothing builds an arena for a real match yet (the round controller is Task
  15), `breakBarricade` is not called by any bullet yet (Task 11), and no arena
  has been looked at: all block checks were server-side, never rendered.
- The procedural layout is shared by all three rotation ids until an authored
  map is written; `house` and `yacht` currently get the same Chalet geometry
  with their own name.
- The loadout screen is never drawn: `LoadoutView`'s rules are checked
  headlessly (Task 17) and the screen compiles, but no frame has rendered, the
  item names it resolves were never seen, and the operator card is a kit-drawn
  silhouette rather than the spec's 3D player model.
- No marker or outline has been rendered either: the projection, side filtering
  and packet contents are checked (Task 18), but the pin, its label and the
  hostage box are compiled only — their colours, size at other GUI scales and
  the depth-test-free line pass were never seen, and whether the lines survive
  the shared `LAST` buffer flush is unmeasured. The FOV capture reads the frame's
  projection only when a frame is drawn, and the markers disappear with the
  phase: both are unobserved in a running client.
- Neither cinematic has been seen: the killcam camera, the replay's labels and
  progress bar, the podium orbit, the 60 px bands, the MATCH_END line-up and the
  `CameraMixin` pose override were never applied by a running client, so how the
  camera behaves under view bobbing, third person or a spectator target is
  unmeasured. The podium is the local player's own position because no podium
  point reaches the client; it is correct only because the controller moves the
  winners there first. The killcam needs a recorded replay — a round with no
  accepted hit on the victim shows nothing and nothing tells the player why.
- The TAB panel is compiled but never drawn: its layout, 28 px faces, column
  alignment and the vanity of a 776 px panel at 720 high were never seen, and
  `PlayerListHudMixin` was never applied by a running client. The KDA column is
  a `K/D` because the round controller does not track assists (they are always
  zero in the packet), and the panel only appears while TAB is held and a
  scoreboard has arrived.
- The live HUD is compiled but never drawn: the score strip's face textures,
  the hearts, the ammo cluster, the feed and the banners were never seen at any
  GUI scale, and the two mixin cancellations, though resolved in the refmap,
  were never applied by a running client. The magazine depends on the CGM fork
  writing `AmmoCount` (verified server-side in Task 11) and the reserve appears
  only if the stack carries `Reserve`, so a gun without it shows no reserve.
- The kill feed and hit markers were sent only into the void: no client was
  connected, so the packets were built and round-tripped but never received or
  drawn. The banner tiers are derived from the feed's streak field, so a kill
  that unlocks two thresholds at once (not possible at 2/3/5) could only show the
  first.
- CGM reads its own datapack magazine sizes, which differ from the spec's numbers
  the kits carry (for example `cgm:assault_rifle` reloads 40, the AK-47 kit says
  30); no shot has been fired from a built kit, so the interaction between the
  two is unmeasured.
- The hostage has no client renderer: `tacticalmc:hostage` is a custom entity
  type and nothing registers a renderer yet, so it will not draw (a client
  tracking it has no model) until the assets arrive in Task 22; only its
  through-wall box outline is drawn (Task 18). All objective checks ran
  server-side.
- Nothing drives the objective in a real match yet — no round controller calls
  `beginRound`, `tick`, `onCarrierDeath` or `stop` (Task 15) — and the HUD
  messages (`Hostage found.`, `Hostage taken.`) are not shown anywhere.
- Killstreak balance is unplayed. The spec fixes the drone at three kills and
  +50; the UAV's two-kill and the airstrike's five-kill thresholds, their 20 s
  and eight-explosion effects, and the once-per-round rule for every streak are
  choices made here, not spec values.
- The `G` key now sends a drone control packet and the server deploys the drone
  when the streak is ready (Task 16), but there is no drone camera (Task 19) and
  no HUD shows the counter or the banners.
- The UAV exposes a per-side window (`uavActive`, `uavRemainingTicks`) but no
  contacts; drawing enemy positions from it is the HUD's job (Task 19), so no
  information is actually revealed yet.
- `HostageObjective` now takes the shared `MatchRoster` instead of its own nested
  `Roster` interface; behaviour is unchanged and the Task 12 checks still hold.
- The round controller records hits and deaths into the buffer and the server
  answers a `KillcamRequestC2SPacket` with the victim's replay (Task 16), but no
  client requests one and nothing plays it back (Task 21).
- `aiming` is `isUsingItem()` and `firing` is "a hit was reported this tick",
  because CGM reports neither aim nor misses to the server; a shot into a wall
  will not set the flag.
- The buffer is never trimmed by round boundary yet beyond `clear()`; the round
  controller must create or clear it when a round starts.
- A match can now be started with `/fps start`, ticked and pushed to clients,
  but none has been played: the harness players have no connection, so nothing
  crossed the network, no arena was rendered, and the `/fps` commands were only
  checked as a command tree, never run from a real player.
- The matchmaking hand-off still does not start a match by itself: the
  coordinator's `MATCH_FOUND` ticket only tells the client where to connect.
  `/fps start` is the only entry point, and the TAB/keybind inputs beyond the
  drone are Task 19's.
- Spectating relies on `changeGameMode`, which is skipped for players without a
  connection; a real client's death screen and camera are Task 21, and the podium
  teleport has no camera or letterbox until then.
- The lobby screen (Task 08) and the remaining screens and HUD; the client
  entrypoint opens only the loadout screen (Task 17), so nothing reaches the
  lobby yet.

## Build

```bash
cd tacticalmc
JAVA_HOME=/path/to/jdk-21 ./gradlew build      # jar in build/libs/
JAVA_HOME=/path/to/jdk-21 ./gradlew runServer  # dev server, needs libs/ jars for CGM
```

Server runs read `config/tacticalmc.json`; delete it to regenerate defaults.

## Next

Task 22: assets and runbook — the remaining models, textures and sounds, the
licence/notice pass, and the operator's setup and run guide.
