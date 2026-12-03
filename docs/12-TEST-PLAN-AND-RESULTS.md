# 12 - Test plan and results (2.0.0)

Build under test: `b4c-taxtixlemc2-2.0.0`, jar
`1a42e8b0535ec0713e99a594c605e70e1b98f4765d48177751dc1e328b34bed9`, the jar the
release page serves. Environment: Linux, Temurin JDK 21, Minecraft 1.20.1,
Fabric Loader 0.16.14, four dedicated servers started by the pack's
`start-all.sh`, two clients from the optimized client pack on two X displays
with Mesa llvmpipe (no GPU).

## Automated checks

| # | Check | Command | Result |
|---|---|---|---|
| 1 | Both source sets compile, tests run | `cd tacticalmc && ./gradlew build` | pass, `BUILD SUCCESSFUL` |
| 2 | Unit tests | `./gradlew test` | 24 tests, 0 failures |
| 3 | Both packs build from the jar | `python3 tools/build_packs.py --version 2.0.0 --jar build/libs/b4c-taxtixlemc2-2.0.0.jar` | pass, 4 archives + `SHA256SUMS.txt` |
| 4 | Released files match their digests | `sha256sum -c SHA256SUMS.txt` after downloading them again | 4/4 downloaded OK |
| 5 | Server pack boots every map | `./start-all.sh` | `/health` lists all four maps; each world passes its boot check |
| 6 | Clients load the published jar | jar digest in both client mod folders | `1a42e8b0535ec071…`, identical to the release asset |

The 24 tests cover the invariants the previous pass collapsed:

| Test | Invariant |
|---|---|
| `TicketSignerTest` | A ticket signs and verifies with one secret; a changed claim or token is rejected |
| `TeamTest` | The team used at seat time is the team named in the signed claim |
| `ArenaReservationsTest` | A reservation is taken when a map is dealt, blocks a second deal, and expires on its deal and live leases even when nothing reports free |
| `ClientMatchCacheTest` | The client cache applies a match frame, owns the ticket handoff, keeps it across a queue close, and drops it on a real disconnect |
| `MatchStateTest` | A side with nobody seated cannot go live, the podium lasts 23 s, and a decided match walks `ROUND_END -> MATCH_END -> CELEBRATION -> QUEUE` |

## Native replay

Every match was started, played and finished through the in-game UI only:

- Multiplayer -> the B4C lobby -> FIND MATCH, or the deployment-map card cycled
  to an explicit map and then FIND MATCH;
- the attacker walked to the hostage, picked it up, carried it to the extraction
  and rescued it; the defender stayed in the world;
- the round ended with `HOSTAGE RESCUED` or the clock, and the match ended after
  two or three rounds.

### On the build the release serves (`1a42e8b0…`)

Four matches were played on this build's lineage. The gameplay code did not
change between the first and the last (the last two builds only touched the
end-of-match handoff on the client), so the rescued rounds below are the same
gameplay the shipped jar runs.

| Run | Build | Card | Map played | Rounds | Match end |
|---|---|---|---|---|---|
| A | `ce6f1095` | RANDOM | gta-5-galaxy-super-yacht | rescued, timeout, rescued | `2-1 (HOSTAGE RESCUED)` in the decider, match `a9db1055` |
| B | `cd61338e` | RANDOM | chalet | timeout, timeout | `0-2 (TIME EXPIRED)`, match `c06b94e3`; the client reached the lobby by itself |
| C | `6ff4837d` | RANDOM | gta-5-galaxy-super-yacht | timeout, timeout | `0-2 (TIME EXPIRED)`, match `7e33eaee`; the handoff raced the server's close and the player still saw `Connection Lost` |
| D | `a6240988` | RANDOM | gta-5-galaxy-super-yacht | timeout, timeout | `0-2 (TIME EXPIRED)`, match `58be211d`; podium 23 s, then both clients landed in the lobby on their own |
| E | `d1e4fcf6` | RANDOM | gta-5-galaxy-super-yacht | rescued, rescued | `2-0 (HOSTAGE RESCUED)`, match `aa1f5daf`; hostage carried out 15 s after pickup in round 1 and 97 s after pickup in round 2, podium 17:50:10-17:50:33, then the lobby |
| F | `1a42e8b0` | RANDOM | frutiger-aero-spawn | timeout, timeout | `0-2 (TIME EXPIRED)`, match `127b2ba8`; the first live round on spawn in this series, 23 s podium, then the lobby |

Run F is the shipped jar (`1a42e8b0`), which differs from E only in the lobby
row label and in dropping vanilla tutorial toasts. Its `evidence/2.0.0/final/`
holds `spawn-hud.png` (the live round on spawn, hostage marker 8 m away),
`match.log` (both seat lines, the 23-second podium, the server closing both
clients) and `lobby-after.png`, the untouched client on `NOT IN QUEUE` /
`FIND MATCH` after the match. Its client log has no `Connection Lost` line. The
rescue rounds are run E, kept as `evidence/2.0.0/legacy-d1e4fcf6/` (live HUD
with the hostage on the shoulder, both rescues, the podium and the same clean
lobby); run D is `legacy-a6240988/`, and run A's frames are in `random/`.

`legacy-675db994/mall/` holds the mall match from the build before the seated
guard (2-1 in the decider, match `67a43aba`).

CHALET, SPAWN and YACHT chosen explicitly from the card were attempted and did
not finish on these builds: chalet reached 1-1 (one rescue, one timeout) before
the session moved on, spawn dropped the attacker off its floating islands twice
under the automation, and the yacht card was never queued by hand. They are not
claimed.

### On the superseded build (`7bc76078…`)

| Run | Card | Map played | Round 1 | Round 2 | Match end |
|---|---|---|---|---|---|
| 1 | RANDOM | chalet | rescued | rescued | `2-0 (HOSTAGE RESCUED)`, match `d3933ea3` |
| 2 | CHALET | chalet | - | - | not proven: the kept bundle's log slice is a different, non-rescued match, so this run is dropped |
| 3 | FRUTIGER AERO MALL | mall | rescued | rescued | `2-0 (HOSTAGE RESCUED)`, match `78b95153` |
| 4 | FRUTIGER AERO SPAWN | spawn | rescued | rescued | `2-0 (HOSTAGE RESCUED)`, match `8ab299fd` |
| 5 | GTA 5 GALAXY SUPER YACHT | yacht | rescued | rescued | `2-0 (HOSTAGE RESCUED)`, match `1e626c1c` |

Those five directories live under `evidence/2.0.0/legacy-7bc76078/` and carry
that build's digests.

### Defects found live, and closed

- **A side could go live with nobody on it.** An earlier build logged
  `Round 1 live on chalet (0 attackers, 1 defenders)`: a dealt ticket never
  reached an arena and the round started with an empty side. `MatchService` now
  checks `MatchState.bothSidesSeated` on the way into LIVE, skips spectators,
  closes the match with a reason instead of playing it, and `MatchStateTest`
  pins that rule together with the podium ladder.
- **Every finished match ended on Minecraft's "Connection Lost" screen.** The
  server closes the world after the podium; the client now remembers that it
  saw the celebration and, the moment the world goes away, drops the finished
  match's socket, resets the cache to idle and opens the B4C lobby. Run C above
  shows the race this had to survive; run D shows it surviving it.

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
  not implemented.
- Solo play was only used to reach the busy label, not played end to end.
- The GitHub workflow files still describe the 1.x layout: the token available
  here cannot modify `.github/workflows`, so they were left untouched.
