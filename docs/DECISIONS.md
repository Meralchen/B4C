# Decisions and assumptions

This file records the choices that shape B4C TaxtixleMC 2.0.0. Statements here
describe the code in this repository, not an earlier prototype.

## Reference footage

The reference is ProfessorBiggy's *If Minecraft was a First Person Shooter*
(9:01). The Google Photos copy linked from the brief is the copy used for the
frame pass. The extracted frames and the measurement notes live under
`docs/reference/frames/`; `docs/04-HUD-AND-UI-SPEC.md` cites the frames it uses.

Earlier build notes recorded that the YouTube copy was blocked from the build
machine. That was true for the YouTube URL only; it is not a claim about the
Google Photos copy, and the frame pass above supersedes it.

## Match rules

| Topic | Decision | Why |
|---|---|---|
| Team size | 6 vs 6 | The mode is built around six-player squads. |
| Bot fill | Empty seats are filled with passive server-side bots until each side has six | A two-client test still exercises the real 6v6 scoreboard, spawns and alive counts. Bots are ordinary `ZombieEntity` instances with no AI, no gravity changes, silence, invulnerability and a team-coloured name; they hold a spawn and never shoot, pathfind, carry the hostage or die. A human rescue still decides the round. |
| Round win | `HOSTAGE RESCUED` ends the round for the attackers | The objective is the primary win condition. |
| Round clock | When time runs out the defenders win the round | A round needs a deterministic end even when neither side completes the rescue. |
| Match length | Best of three; the first side to two round wins takes the match | The result cards, score strip and podium all read the same score. |
| Draw | Defenders take a scoreless round | A fourth round would make the match longer than the reference flow. |
| Respawn | Eliminated players spectate until the next round | Round state is authoritative on the server; there is no mid-round respawn. |
| Match start | Both sides must be seated before `LIVE` | A one-sided match is cancelled instead of silently becoming a walkover. The bot fill happens when the round goes live, after the human seats are known. |

## Killstreaks and camera

| Topic | Decision | Why |
|---|---|---|
| UAV | Twenty seconds of enemy contacts for the deploying side | The HUD reads `uavActive(team)`; no extra information reaches the other side. |
| Drone | An invisible armour-stand anchor two blocks ahead of the owner for eight seconds | The server owns the timer and the one-per-round limit. The client receives a camera packet, rides the anchor and returns to the player when the timer ends or `G` is pressed again. The anchor is fixed; it is a camera, not a flyable vehicle. |
| Drone score | `+50` when the drone unlocks | The bonus belongs to the unlock, not to the deployment. |
| Airstrike | Eight explosions along the arena's long axis with damage falloff | Blocks are untouched; only living enemies of the deploying side take damage. |
| Killcam | The client camera moves to the killer for a short replay window | The server records the round's replay; the client only renders it. |
| Ragdolls | Not implemented | The ragdoll mod is deliberately not bundled; no code in this repository claims ragdoll corpses. |

## UI

| Topic | Decision | Why |
|---|---|---|
| Lobby | One full-screen Video UI: profile badge, Quick Match, four future playlist rows, daily challenges and a deployment-map card | It follows the reference's composition without inventing screens the build does not have. |
| Future playlists | Deathmatch, Competitive, Practice Range and Custom Game are drawn muted with `COMING SOON` and are not clickable | They are placeholders, not dead buttons that answer with an error. |
| Future tabs | WEAPONS, CAREER and STORE are drawn muted and are not clickable | Only PLAY is implemented in this build. |
| Map card | RANDOM plus the five boot-validated maps; click the card to cycle, or click a dot to jump | The card art belongs to each map; the yacht's long arena name is shortened only in the card title. |
| HUD strip | The head / score / clock strip is permanent in `LIVE` | The reference shows it in every live frame, including behind the Tab roster. |
| Tab | Holding Tab adds the detailed roster; it is not a separate screen | It must not pause input. |
| Hearts and crosshair | Drawn from the player's real health on the Video HUD | The vanilla HUD is cancelled during a match so the 1280x720 canvas stays consistent at other GUI scales. |
| Health display | A ten-heart row with half-heart and absorption states | It reads the same values as the vanilla health bar, not a decorative fixed row. |
| Map cards | One illustration per map, with only a thin fade behind the cycle hint | Earlier flat dark overlays made every card look empty. |

## Architecture

* **Server authority.** `RoundController` owns the round phase machine, roster,
  spawns, hit ledger, killcam buffer and win conditions. `MatchService` owns the
  match lifecycle and packet fan-out. The client sends input packets only; it
  never asserts a hit or a score.
* **Split source sets.** `src/main` and `src/client` keep dedicated servers from
  loading client classes. The client entrypoint registers screens, HUD and
  renderers only.
* **Fabric raw-buffer channels.** `PacketHandler` owns the S2C and C2S channel
  lists; both entrypoints register only those channels. Match state, objective,
  scoreboard, loadout, killfeed, hitmarker, killcam, drone camera, intro and
  close-loadout are S2C; select-loadout, ready, killcam request, drone control,
  match join and hostage pickup are C2S.
* **Ammo lives on the item stack.** `Mag`, `Reserve`, `NextShot` and `ReloadEnd`
  are written by the server and reach the HUD through vanilla item sync. Firing
  is vanilla right-click use, raycast on the server from the player's rotation.
* **One match per game server.** The lobby coordinator allocates a map server
  and signs a ticket; the game server starts the match from that ticket. This is
  why the server pack ships one world per map and `start-all.sh` starts one
  process per map.
* **Bots are not players.** They have no network connection and no participant
  record. `RoundController.stats()` adds their synthetic scoreboard rows and
  `aliveCount()` counts them, while player-only loops continue to see only real
  players. This keeps bot fill out of damage, hostage and packet code.

## Honest gaps

These are intentionally not implemented in 2.0.0 and are not claimed in the
README or the evidence:

* bots do not fight, navigate or play the objective;
* the drone camera cannot be flown; it is a fixed anchor with a player-look
  camera;
* the WEAPONS / CAREER / STORE tabs and the four non-Quick-Match playlists are
  placeholders;
* dropped-weapon pickups, ragdoll corpses and skull death markers from the
  reference are not present;
* the release is built and uploaded by hand with `tools/build_packs.py`; there
  is no GitHub Actions release workflow in this repository.

## Release and evidence

* The jar, three packs and `SHA256SUMS.txt` are built by
  `python3 tacticalmc/tools/build_packs.py`.
* The evidence under `evidence/2.0.0/` was captured in a real Fabric client by
  playing the lobby and the matches with mouse and keyboard. Server commands
  were not used to start, score or finish a round.
* A match is only cited as evidence when its server log, match id, round-end
  card and artifact agree. `docs/12-TEST-PLAN-AND-RESULTS.md` records the
  captures and the remaining limitations.
