> **Superseded test record.** The 20f52f05 build below was replaced by the
> f7eb61de podium build on 2026-12-04. The current replay record is
> `evidence/2.0.0/README.md` (CHALET and RANDOM only); the map rows below
> are historical and are not evidence for the shipped jar; their six sets now live under `evidence/archive/20f52f05/`.

# 12 - Test plan and results (2.0.0)

Build under test: `b4c-taxtixlemc2-2.0.0`, the assets the release page serves:

```
20f52f05eb421fdf311a956830a3b1f88294e23ce471c941f26618329ee3289e  b4c-taxtixlemc2-2.0.0.jar
bb6bb13eb98568e1d00b311092dc7a4c9328ba65e2445c49b542ea9defb3ffd2  b4c-taxtixlemc2-2.0.0-client.zip
fe57c1eab6fa5fcda3b2b702087523a739a4054002f0b491be41887d1f93c19f  b4c-taxtixlemc2-2.0.0-client-optimized.zip
0dbd6ce9b6d2f9e0c6835cc2608241f62cffbfbca5e70561d61640e18a742bd2  b4c-taxtixlemc2-2.0.0-server.zip
1be4dff1013372391763f9b3135f6b1867bb4033301ac9af6e4eaa4a94e208e5  SHA256SUMS.txt
```

`tools/build_packs.py` writes the digest block and the test count into
`docs/generated/CLAIMS.md` from `SHA256SUMS.txt` and the last `./gradlew test`
results, and refuses a pack build when this document, the README or
`evidence/2.0.0/README.md` disagrees with it.

## Native replay on the served build

The published server pack was unpacked into an empty directory, `eula.txt`
accepted as its README says, and started with `./start.sh` as shipped (the
launcher's default 1G per map). That one command brought up the lobby and all
five game servers, and `/health` listed all five maps. The optimized client
pack's `mods/` (the final jar included) were unpacked into two fresh client
folders and both clients launched on their own X display (Mesa llvmpipe, no
GPU). Both reached the lobby through Multiplayer and the B4C Lobby button with
the mouse; every queue was dealt through FIND MATCH. Each attacker was driven
with ordinary WASD, jump and the J interaction; the mouse and the in-game HUD
were the only feedback. No server console, `/b4c` command, admin call, RPC,
teleport or arena edit was used.

Every round filled to six a side with active player-model bots. They navigate
the arena, fight, take damage and die; the server logs show `Bot fill: 5 …
(6v6)` and `BotEntity … died` in the same matches. They contest the hostage
rather than holding a spawn.

| Map | Match | Rounds | Result |
|---|---|---|---|
| CHALET | `af42be37-b898-4901-941e-ee5b2a4d6b3f` | rescued at 13:07:02 and 13:07:39 | `2-0 (HOSTAGE RESCUED)` |
| HOUSE | `d3e54149-9494-4e24-8ff0-0be916fa4fde` | rescued at 13:38:14 and 13:39:43 | `2-0 (HOSTAGE RESCUED)` |
| GTA 5 GALAXY SUPER YACHT | `5dd6f757-dc05-47ec-a8f1-b6baab64b256` | rescued at 13:26:28 and 13:27:06 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO MALL | `5267c27b-2d83-4a6f-87f7-40fe501566d1` | rescued at 13:28:49 and 13:29:28 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO SPAWN | `8e0f07fc-a9b5-4693-88e4-4fc830842aa3` | rescued at 13:31:12 and 13:31:56 | `2-0 (HOSTAGE RESCUED)` |
| RANDOM (dealt CHALET) | `64e5e920-bdfe-4594-9f1c-65592b1680a0` | rescued at 14:44:48 and 14:45:32 | `2-0 (HOSTAGE RESCUED)` |

None of the six `match.log` files contains `TIME EXPIRED` or `TEAM ELIMINATED`.
Where a set caught the 30-tick window, `round-end.png` is the two white
mixed-case lines (`Round Won`, `Hostage Rescued`) plus the small `2 — 0   //
Round 2` line over the live HUD. Each `hud.png` is the same session while the
attacker carries the hostage, with the six-a-side faces and the objective
distance line. Each `intro.png` is the map-intro card during `MAP_INTRO`; each
`chooser.png` is the deployment card selected with the mouse. `random/chooser.png` shows the RANDOM MAP / SURPRISE ME card, and the recorded
session's log shows that ticket being dealt CHALET and won 2-0 by rescue.
A frame that missed its window was removed instead of being captioned wrongly.
Each set also carries its `match.log` and `artifact.txt` with the digest and
match id, and its `victory.png` and `celebration.png` where captured.

## Automated checks

| # | Check | Command | Result |
|---|---|---|---|
| 1 | Both source sets compile, tests run | `cd tacticalmc && ./gradlew build` | pass, `BUILD SUCCESSFUL` |
| 2 | Unit tests | `./gradlew test --rerun-tasks` | 43 tests, 0 failures |
| 3 | Both packs build from the jar | `python3 tools/build_packs.py --version 2.0.0 --jar build/libs/b4c-taxtixlemc2-2.0.0.jar` | pass, 4 archives + `SHA256SUMS.txt`; the claims check passes |
| 4 | Released files match their digests | `sha256sum -c SHA256SUMS.txt` after downloading them again | all five assets match the release API digests |
| 5 | Server pack boots every map | `start-all.sh` | `/health` lists all five maps; each world passes its boot check |
| 6 | Clients load the published jar | jar digest in both client mod folders | `20f52f05…` in both client mod folders |

The 43 tests cover the invariants earlier passes collapsed:

| Test | Invariant |
|---|---|
| `TicketSignerTest` | A ticket signs and verifies with one secret; a changed claim or token is rejected |
| `TeamTest` | The team used at seat time is the team named in the signed claim |
| `ArenaReservationsTest` | A reservation is taken when a map is dealt, blocks a second deal, and expires on its deal and live leases even when nothing reports free |
| `ClientMatchCacheTest` | The client cache applies a match frame, owns the ticket handoff, keeps it across a queue close, and drops it on a real disconnect |
| `MatchStateTest` | A side with nobody seated cannot go live (the LOADOUT gate refuses the step), the podium lasts 23 s, and a decided match walks `ROUND_END -> MATCH_END -> CELEBRATION -> QUEUE` |
| `RoundEndCardTest` | The round-won card renders the footage's two white mixed-case lines plus the brief's scoreline and round number; its layout constants match `docs/04-HUD-AND-UI-SPEC.md`; the 1.5 s fade-in/hold/fade-out window holds; `HudState` opens the card window on `ROUND_END` and closes it after; `MatchPhase.ROUND_END` owns the 140-tick length |
| `DronePacketTest` | The drone camera packet round-trips its entity id and the client only holds a live camera target after ENTER, dropping it on EXIT |

## Defects found live, and closed

- **A 7v6 round.** Bot fill counted spectators as empty seats, so a dead human
  left the server adding a sixth bot to a side that already had six. It now
  counts every player whose team is that side, alive or spectating; the log
  above shows `Bot fill: 5 ALPHA combatants (6v6)` and `Bot fill: 5 BRAVO combatants (6v6)`.
- **A side could go live with nobody on it.** An earlier build logged
  `Round 1 live on chalet (0 attackers, 1 defenders)`. The check moved into the
  match state itself: `MatchState` asks `SideGate` before leaving LOADOUT, and
  `MatchService` both supplies that gate and closes a match whose briefing ran
  out with an empty side. `MatchStateTest` pins the refusal.
- **Every finished match ended on Minecraft's "Connection Lost" screen.** The
  client now takes itself back to the lobby when the world closes after the
  podium; verified on every match above.
- **The yacht's world spawn was buried.** Joining GTA 5 GALAXY SUPER YACHT
  spawned the player at `(0,-60,0)`, inside the rock below the deck, and they
  suffocated before the round. The world the pack ships now spawns on the
  extraction deck at `(-109,124,121)`, and the replay above starts standing on
  the deck.
- **The drone killstreak did nothing.** The armor-stand anchor had no client
  camera. It now sends `DroneCameraS2CPacket` ENTER/EXIT, the client sets and
  clears the camera entity, and `G` exits early; the old drone entity, item,
  renderer and textures were deleted with it. `DronePacketTest` pins the packet.
- **The lobby's mode row collided** (`Deathmatch` ran into its status) and
  vanilla tutorial toasts drew over the panel; the row uses one short status and
  toasts are cleared while a B4C surface is up.
- **Every deployment card reused the chalet art.** Each card now selects its own
  generated 21:9 art, with RANDOM keeping the five-strip collage; the dark
  overlay that hid the art was removed. Future-mode tabs are muted and
  non-clickable instead of dead-ending in an error.
- **The HUD hid vanilla hearts and the crosshair but drew neither.** `VideoHud`
  draws the ten-heart row from health, absorption and half-heart state and the
  four-arm crosshair; the six HUD captures show both.

## Queue labels

| State | What the lobby shows | How it was reached |
|---|---|---|
| Too few players | `WAITING FOR PLAYERS // 1 OF 2`, no countdown | one client queued, the second not yet |
| Every candidate map busy | `SERVER BUSY // WAITING FOR A FREE SERVER`, no countdown | unit test on this artifact |
| Ready | `MATCH FORMING // STARTING` | both clients queued, a free map |

## Not verified in this pass

- `rus` has no terrain, cannot be validated and is not offered anywhere; the
  rotation is five maps plus RANDOM: chalet, house, mall, spawn and yacht.
- Killcam, podium camera and TAB board were implemented in an earlier pass and
  are unchanged, but this replay did not compare them with the reference
  footage.
- Solo play was not played end to end; the two-player queue is what the six
  replays prove. Bot combat is active in those matches and visible in their
  logs (bot deaths and damage); no separate synthetic combat test is claimed.
- The 1.x GitHub workflow files were removed; 2.0.0 is built and published from
  `tacticalmc/dist` with `tools/build_packs.py`.
- The round-end window is pinned by tests at 30 ticks. Where a set's capture
  caught it, `round-end.png` is a live frame showing the card from the second
  rescue; sets where the shot missed the window have no substitute frame.
  The `ROUND LOST` and spectator variants share the same painter but were not
  captured.
- Earlier match logs and screenshots on superseded digests were removed with
  their directories instead of being relabelled; the sets above are the
  evidence for this release.
