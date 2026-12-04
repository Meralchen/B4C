# 12 - Test plan and results (2.0.0)

Build under test: `b4c-taxtixlemc2-2.0.0`, jar
`46645c140f5cd2c3fc6bb58a80997e0a99860aff3a3f1d992a1c226046a730b2`, the jar the
release page serves. This build makes map dealing follow liveness: the
coordinator advertises a map only while its game port answers, and the pack's
`start-all.sh` restarts a game server that stops. Its menu code is still one
skin with no dead renderers.

The fresh-pack replay on this jar: the published server pack unpacked into an
empty directory, `eula.txt` accepted as its README says, started with
`./start-all.sh`; the published optimized client pack's `mods/` installed into
two client folders, both clients on their own X display, the lobby reached
through Multiplayer only. **CHALET** was dealt from the card (match `edff302d`)
and won by HOSTAGE RESCUED `2-0`, rescues at 22:40:19 and 22:42:19, the
letterboxed `VICTORY 2 - 0` captured from the running client; evidence
`chalet-46645c14/`. On the rebuilt pack the same route then won **FRUTIGER AERO
MALL** (match `48e4111c`, rescues 23:15:54 and 23:17:48, `VICTORY 2 - 0` frame);
evidence `mall-46645c14/`.

That replay also found the yacht unplayable on foot: joining GTA 5 GALAXY SUPER
YACHT put the player inside the rock under its deck (world spawn `(0,-60,0)`)
and killed them before the round started. The world the pack ships
(`gta-5-galaxy-super-yacht/level.dat`, built from `maps/extracted/`) and the map
archive both now spawn on the extraction deck at `(-109,124,121)`. The packs were
rebuilt and every asset re-uploaded as server pack `b2460b9a…` plus
`SHA256SUMS.txt` `a09dc871…` (jar and client packs unchanged). On that repack,
from fresh unpacks of it and of the optimized client pack, **FRUTIGER AERO
SPAWN** (match `c8216d6b`, rescues 01:22:16 and 01:23:56) and **GTA 5 GALAXY
SUPER YACHT** (match `521d4c22`, rescues 01:27:02 and 01:27:36; match `fcc766c9`
the first 2-0 on it) were both won `2-0` with no `TIME EXPIRED` round; evidence
`spawn/` and `yacht/`.

The pack was also fixed for the way players actually run it: `stop-all.sh` stops
the process group of every supervised server (the old line
`kill $(cat logs/start-*.pid)` killed the supervisor and left the game server
running), a lock refuses a second `start-all.sh` in the same folder, and a
pre-flight warns when `MEM` - which is per server, so four maps need about four
times it - cannot fit the host's RAM. On Windows the four-map lobby needs Git
Bash or WSL; `start.bat` plays the one map in `server.properties` and the README
now says so.

Earlier on `58bd223c`, the same path won **CHALET** (match `679bc3b4`) and
**FRUTIGER AERO MALL** (match `f0519c56`), each `2-0`; evidence `chalet/` and
`mall/`. On `00b4d6b8` (same gameplay code) the yacht card was carried but ended
`0-2 (TIME EXPIRED)` (evidence `yacht-00b4d6b8/`).
Environment: Linux, Temurin JDK 21, Minecraft 1.20.1,
Fabric Loader 0.16.14, four dedicated servers started by the pack's
`start-all.sh`, two clients from the optimized client pack on two X displays
with Mesa llvmpipe (no GPU).

## Automated checks

| # | Check | Command | Result |
|---|---|---|---|
| 1 | Both source sets compile, tests run | `cd tacticalmc && ./gradlew build` | pass, `BUILD SUCCESSFUL` |
| 2 | Unit tests | `./gradlew test --rerun-tasks` | 28 tests, 0 failures |
| 3 | Both packs build from the jar | `python3 tools/build_packs.py --version 2.0.0 --jar build/libs/b4c-taxtixlemc2-2.0.0.jar` | pass, 4 archives + `SHA256SUMS.txt` |
| 4 | Released files match their digests | `sha256sum -c SHA256SUMS.txt` after downloading them again | all five assets match the release API digests; the four payloads in `SHA256SUMS.txt` match it |
| 5 | Server pack boots every map | `./start-all.sh` | `/health` lists all four maps; each world passes its boot check |
| 6 | Clients load the published jar | jar digest in both client mod folders | `46645c14…` in both client mod folders for the fresh-pack replay above |

The 28 tests cover the invariants the previous pass collapsed:

| Test | Invariant |
|---|---|
| `TicketSignerTest` | A ticket signs and verifies with one secret; a changed claim or token is rejected |
| `TeamTest` | The team used at seat time is the team named in the signed claim |
| `ArenaReservationsTest` | A reservation is taken when a map is dealt, blocks a second deal, and expires on its deal and live leases even when nothing reports free |
| `ClientMatchCacheTest` | The client cache applies a match frame, owns the ticket handoff, keeps it across a queue close, and drops it on a real disconnect |
| `MatchStateTest` | A side with nobody seated cannot go live (the LOADOUT gate refuses the step), the podium lasts 23 s, and a decided match walks `ROUND_END -> MATCH_END -> CELEBRATION -> QUEUE` |

## Native replay

Every match was started and played through the in-game UI only: Multiplayer ->
the B4C lobby -> the deployment-map card -> FIND MATCH. Nothing was typed into
a server console and no `/b4c` command was used to start, join or finish a
match.

### Earlier runs on `dc6ad399…` (gameplay code unchanged)

| Run | Card | Map dealt | Rounds | Match end |
|---|---|---|---|---|
| G | RANDOM | gta-5-galaxy-super-yacht | timeout, timeout | `0-2 (TIME EXPIRED)`, match `13a951c6-f72d-4e09-8ad8-752619bdb877`; the letterboxed `DEFEAT 0 - 2` podium at 19:41:11, then the lobby |
| H | RANDOM | frutiger-aero-spawn | rescued, timeout, rescued | `2-1 (HOSTAGE RESCUED)` in the decider, match `86e1dde0`; rescues at 19:56:48 and 20:02:14, podium 20:02:27-20:02:50, then the lobby |

`evidence/2.0.0/final/` holds run G's live HUD, the letterboxed result card from
the celebration, the match log slice and the untouched lobby the client showed
after the match. Run H is the shipped jar's rescue: `evidence/2.0.0/final-rescue/`
has the in-match HUD, both rescue lines with their timestamps, the 23-second
podium and the clean lobby afterwards.

### Explicit deployment-card campaign (`667d97e0…`)

`667d97e0` is the build immediately before the LOADOUT gate; the only difference
between it and the shipped jar is that gate plus its test. On it, every card was
chosen by hand from the deployment-map strip and dealt that map:

| Card chosen | Map dealt | Match | Result |
|---|---|---|---|
| CHALET | chalet | `a1ca9f73` | 0-2, both rounds expired |
| GTA 5 GALAXY SUPER YACHT | yacht | `2845c005` | 0-2, both rounds expired |
| FRUTIGER AERO MALL | mall | `baa50948` | 0-2, both rounds expired |
| FRUTIGER AERO SPAWN | spawn | `76432b94` | 0-2; the attacker fell out of the world in round 1 |
| RANDOM | gta-5-galaxy-super-yacht | `7ba250a6` | match cancelled by the seated gate: 0 attackers, 1 defender |

Those runs are `evidence/2.0.0/cards-667d97e0/`, one directory per card with the
readiness-labelled chooser, the live HUD where one was captured, the match log
and the lobby after the match.

The cancelled RANDOM run is the guard working: a dealt ticket never reached the
arena, the gate refused to start the round with an empty side, and both clients
were closed with `Match cancelled: both sides must be seated to start.`

### Hostage rescues

The rescue loop - walk to the hostage, pick it up, carry it to the extraction -
was played to a `2-0 (HOSTAGE RESCUED)` match on `d1e4fcf6`, the build that
differs from the shipped one only in the lobby row label and toast suppression:
match `aa1f5daf`, both rounds rescued (15 s and 97 s after pickup), kept as
`evidence/2.0.0/legacy-d1e4fcf6/`. An earlier build (`ce6f1095`) also rescued a
decider 2-1 (`a9db1055`), kept in `evidence/2.0.0/random/`.

On the explicit-card campaign the automated driver could not reach the hostage
on chalet, mall or spawn (indoor and floating geometry), and on yacht it carried
the hostage but did not find the extraction pad inside the hull; those runs ended
on the clock. Those automated runs are the reason the driver was rebuilt
closed-loop; on the shipped line the rescue loop has been driven on every
explicit card - CHALET, MALL, SPAWN and YACHT, 2-0 each - so the loop itself is
proven on foot (see `evidence/2.0.0/README.md`).

### Defects found live, and closed

- **A side could go live with nobody on it.** An earlier build logged
  `Round 1 live on chalet (0 attackers, 1 defenders)`. The check moved into the
  match state itself: `MatchState` asks `SideGate` before leaving LOADOUT, and
  `MatchService` both supplies that gate and closes a match whose briefing ran
  out with an empty side. `MatchStateTest` pins the refusal.
- **Every finished match ended on Minecraft's "Connection Lost" screen.** The
  client now takes itself back to the lobby when the world closes after the
  podium; verified on `1a42e8b0` and again on the shipped jar.
- **The yacht's world spawn was buried.** Joining GTA 5 GALAXY SUPER YACHT
  spawned the player at `(0,-60,0)`, inside the rock below the deck, and they
  suffocated before the round (`log`: `PlayerOne suffocated in a wall`). The
  archive only feeds the in-game map importer, so the fix has to live in the
  world the pack ships (`maps/extracted/gta-5-galaxy-super-yacht/level.dat`);
  both copies now spawn on the extraction deck at `(-109,124,121)`, and the
  repack `b2460b9a…` carries it. Both replays on it start standing on the deck.
- **The lobby's mode row collided** (`Deathmatch` ran into its status) and
  vanilla tutorial toasts drew over the panel; the row uses one short status and
  toasts are cleared while a B4C surface is up.
- **The lobby's ready-map poll logged every two seconds** with the RANDOM card's
  empty id; it logs once per change, with names.

Logs, screenshots and the digest check per run are in `evidence/2.0.0/`.

## Queue labels

| State | What the lobby shows | How it was reached |
|---|---|---|
| Too few players | `WAITING FOR PLAYERS // 1 OF 2`, no countdown | one client queued, the second not yet |
| Every candidate map busy | `SERVER BUSY // WAITING FOR A FREE SERVER`, no countdown | unit test on this artifact; the live shot in `evidence/2.0.0/queue/` predates it |
| Ready | `MATCH FORMING // STARTING` | both clients queued, a free map |

## Not verified in this pass

- `rus` has no terrain, cannot be validated and is not offered anywhere; the
  rotation is four maps plus RANDOM, and no fifth playable map is claimed.
- RANDOM has not been replayed on the served jar; the four explicit cards have
  (2-0 each, `evidence/2.0.0/README.md`).
- Killcam, podium camera and TAB board were implemented in the previous pass and
  are unchanged, but this replay did not compare them with the reference footage.
- There is no separate round-end card: ROUND_END holds the last live HUD frame for
  7 s and then opens the loadout screen. The reference video's round-won card is
  not implemented.
- Solo play was only used to reach the busy label, not played end to end.
- The build ships one UI skin: the NATIVE menu renderers, their paired helpers
  and constants, the settings screen and the OPTIONS button are gone, so nothing
  on screen offers a skin choice.
- CHALET, FRUTIGER AERO MALL, FRUTIGER AERO SPAWN and GTA 5 GALAXY SUPER YACHT
  have each been rescued on the served jar `46645c14` from freshly unpacked packs
  (2-0 each, both rounds by objective); chalet and mall ran on server pack
  `5cb52320`, spawn and yacht on the spawn-fix repack `b2460b9a`. The explicit
  RANDOM card has not been replayed on the served line; its earlier win
  (`final-rescue/`) is on `dc6ad399…`, whose gameplay code is identical.
- The mall match on `58bd223c` needed the map server restarted by hand because
  that build did not supervise game servers; `46645c14` fixes exactly that, and
  its fresh-pack run kept all four maps advertised through the lobby.
- A second client on this host can lose its independent display after heavy use
  (both X displays start returning the same framebuffer); restarting the
  displays and clients restores them. This is test-host behaviour, not mod
  behaviour.
- The GitHub workflow files still describe the 1.x layout: the token available
  here cannot modify `.github/workflows`, so they were left untouched.
