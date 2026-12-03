# 12 - Test plan and results (2.0.0)

Build under test: `b4c-taxtixlemc2-2.0.0`, the assets the release page serves.
Environment: Linux, Temurin JDK 21, Minecraft 1.20.1, Fabric Loader 0.16.14,
four dedicated servers started by the pack's `start-all.sh`, two clients from the
optimized client pack on two X displays with Mesa llvmpipe (no GPU).

## Automated checks

| # | Check | Command | Result |
|---|---|---|---|
| 1 | Both source sets compile, tests run | `cd tacticalmc && ./gradlew build` | pass, `BUILD SUCCESSFUL` |
| 2 | Unit tests | `./gradlew test` | 21 tests, 0 failures |
| 3 | Both packs build from the jar | `python3 tools/build_packs.py --version 2.0.0 --jar build/libs/b4c-taxtixlemc2-2.0.0.jar` | pass, 4 archives + `SHA256SUMS.txt` |
| 4 | Released files match their digests | `sha256sum -c SHA256SUMS.txt` after downloading them again | 3/3 downloaded OK (the minimal client zip is published but not used by the replay) |
| 5 | Server pack boots every map | `./start-all.sh` | `B4C arenas: 1/4 ready and validated on level 'Chalet'`; `/health` lists all four |
| 6 | Clients load the published jar | jar digest in both client mod folders | `cc917fb60923...`, identical to the release asset |

The 21 tests cover the invariants the previous pass collapsed:

| Test | Invariant |
|---|---|
| `TicketSignerTest` | A ticket signs and verifies with one secret; a changed claim or token is rejected |
| `TeamTest` | The team used at seat time is the team named in the signed claim |
| `ArenaReservationsTest` | A reservation is taken when a map is dealt, blocks a second deal, and expires on its deal and live leases even when nothing reports free |
| `ClientMatchCacheTest` | The client cache applies a match frame, owns the ticket handoff, keeps it across a queue close, and drops it on a real disconnect |

## Native replay

Every match was started, played and finished through the in-game UI only:

- Multiplayer -> the B4C lobby -> FIND MATCH, or the deployment-map card cycled
  to an explicit map and then FIND MATCH;
- the attacker walked to the hostage, picked it up, carried it to the extraction
  and rescued it; the defender stayed in the world;
- the round ended with `HOSTAGE RESCUED`, and the match ended after two rounds.

### On the build the release serves (`675db994…`)

| Run | Card | Map played | Rounds | Match end |
|---|---|---|---|---|
| A | RANDOM | gta-5-galaxy-super-yacht | rescued, rescued | `2-0 (HOSTAGE RESCUED)`, match `f66940fc` |
| B | FRUTIGER AERO MALL | frutiger-aero-mall-1-1 | timeout, rescued, rescued | `2-1 (HOSTAGE RESCUED)` in the decider, match `67a43aba` |

Run B was queued on the MALL card (the chooser in `evidence/2.0.0/mall/` shows
MALL lit); round one ran out of clock while the attacker was still walking, and
the match went to a decider, which ended with the hostage carried out.

CHALET, SPAWN and YACHT chosen explicitly from the card were attempted on this
build and did not finish: chalet reached 1-1 (one rescue, one timeout) before the
session moved on, spawn dropped the attacker off its floating islands twice under
the automation, and the yacht card was never queued. They are not claimed.

### On the superseded build (`7bc76078…`)

| Run | Card | Map played | Round 1 | Round 2 | Match end |
|---|---|---|---|---|---|
| 1 | RANDOM | chalet | rescued | rescued | `2-0 (HOSTAGE RESCUED)`, match `d3933ea3` |
| 2 | CHALET | chalet | - | - | not proven: the kept bundle's log slice is a different, non-rescued match, so this run is dropped |
| 3 | FRUTIGER AERO MALL | mall | rescued | rescued | `2-0 (HOSTAGE RESCUED)`, match `78b95153` |
| 4 | FRUTIGER AERO SPAWN | spawn | rescued | rescued | `2-0 (HOSTAGE RESCUED)`, match `8ab299fd` |
| 5 | GTA 5 GALAXY SUPER YACHT | yacht | rescued | rescued | `2-0 (HOSTAGE RESCUED)`, match `1e626c1c` |

Those five directories live under `evidence/2.0.0/legacy-7bc76078/` and carry
that build's digests. The shipped build differs from it only in the lobby card,
one dead method and the wrong-port guard, so the gameplay shown there is the
gameplay the release carries.

### Defect found while replaying the shipped build

One live run went to `Round 1 live on chalet (0 attackers, 1 defenders)`: both
clients queued, the match started, and one client's ticket never reached an arena
(the port gate disconnected it after its eight-second grace, but the round had
already started with an empty attackers side). A match should not go live on a
seat that never arrived; the queue currently counts tickets, not seated players.

Logs, screenshots and the digest check per run are in `evidence/2.0.0/`.

## Queue labels

| State | What the lobby shows | How it was reached |
|---|---|---|
| Too few players | `WAITING FOR PLAYERS // 1 OF 2`, no countdown | one client queued, the second not yet |
| Every candidate map busy | `SERVER BUSY // WAITING FOR A FREE SERVER`, no countdown | unit test on this artifact; the live shot in `evidence/2.0.0/queue/` predates it (four maps need four matches with two clients) |
| Ready | `MATCH FORMING // STARTING` | both clients queued, a free map |

The coordinator still sends `startsIn`; the client no longer reads it, so no
surface can draw a countdown to a start that cannot happen.

## Not verified in this pass

- `rus` has no terrain, cannot be validated and is not offered anywhere; the
  rotation is four maps plus RANDOM.
- Killcam, podium camera and TAB board were implemented in the previous pass and
  are unchanged, but this replay did not compare them with the reference footage.
- There is no separate round-end card: ROUND_END holds the last live HUD frame for
  7 s and then opens the loadout screen. The reference video's round-won card is
  not implemented, so `round-end.png` is a live HUD frame, not a screen.
- Solo play was only used to reach the busy label, not played end to end.
- The GitHub workflow files still describe the 1.x layout: the token available
  here cannot modify `.github/workflows`, so they were left untouched.
