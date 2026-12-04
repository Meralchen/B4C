# 12 - Test plan and results (2.0.0)

Build under test: `b4c-taxtixlemc2-2.0.0`, the assets the release page serves:

```
b3bd7e8b291bebf2c82291185cb520f6a64119ef4bdf4c45dc28c3401055f776  b4c-taxtixlemc2-2.0.0.jar
ef6204d45a87a352a3c1e6b10caeb177487ededfda5f1a2ca51dfda7a2a2aaa5  b4c-taxtixlemc2-2.0.0-client.zip
9ef3a6011206c488287f12909ff5a12b1d4937f02f4bb192c7e6438c5848ddbc  b4c-taxtixlemc2-2.0.0-client-optimized.zip
31ba6d80bba658d2ea07b44a7bd812c61da7c8b0bf7e7a522e4ebfb24a64fa08  b4c-taxtixlemc2-2.0.0-server.zip
1349097c8f8875566183cb4d5f45b552df0dfef094faf774f538f8c0fa86f055  SHA256SUMS.txt
```

The jar is `b3bd7e8b…`. `tools/build_packs.py` writes the digest block and the
test count into `docs/generated/CLAIMS.md` from `SHA256SUMS.txt` and the last
`./gradlew test` results, and refuses a pack build when this document, the
README or `evidence/2.0.0/README.md` disagrees with it. This build makes map
dealing follow liveness: the coordinator advertises a map only while its game
port answers, and the pack's `start-all.sh` restarts a game server that stops.
Its menu code is one skin with no NATIVE renderers.

## Native replay on the served build

The published server pack was unpacked into an empty directory, `eula.txt`
accepted as its README says, and started with `MEM=1500M bash start-all.sh` as
shipped. The published optimized client pack's `mods/` were installed into two
empty client folders and both clients launched on their own X display. Both
reached the lobby through Multiplayer and the B4C Lobby button with the mouse;
every queue was dealt through FIND MATCH. The attacker walked with ordinary
WASD, jump and the J interaction, read its position from vanilla F3, and used the
arena coordinates the running world validated on boot. No server console, `/b4c`
command, admin call, RPC, teleport or arena edit was used.

Each row is a different match id the running server logged, and each map's set
in `evidence/2.0.0/` holds the READY chooser, the carrying HUD, the round-end
round-won card, the match log and the digests the session ran on.

| Map | Match | Rounds | Result |
|---|---|---|---|
| CHALET | `f66fd490-2bc2-4602-b663-315d0b069565` | rescued at 02:54:31 and 02:55:10 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO MALL | `6498b329-3438-48b7-a202-7ee8846bec8a` | rescued at 02:49:33 and 02:50:10 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO SPAWN | `8b0c1e7e-7919-48d2-abfe-1f7ae39dd48e` | rescued at 02:04:26 and 02:05:28 | `2-0 (HOSTAGE RESCUED)` |
| GTA 5 GALAXY SUPER YACHT | `4bb818c0-b801-4cfb-bc2b-f1cec780414b` | rescued at 02:01:11 and 02:01:45 | `2-0 (HOSTAGE RESCUED)` |
| RANDOM MATCH (dealt CHALET) | `867c508e-de80-4468-949f-e07a5a89330b` | rescued at 02:58:22 and 02:58:56 | `2-0 (HOSTAGE RESCUED)` |

None of the five `match.log` files contains `TIME EXPIRED`. The round-end card
in each `match-end.png` is the card this build renders on every round end:
`ROUND WON`, the reason `HOSTAGE RESCUED`, the scoreline and the round number,
over the dimmed live HUD. The yacht and spawn frames show a `1 - 0` round-one
card, the other three a `2 - 0` round-two card; every match also captured the
other round's card in the same session.

## Automated checks

| # | Check | Command | Result |
|---|---|---|---|
| 1 | Both source sets compile, tests run | `cd tacticalmc && ./gradlew build` | pass, `BUILD SUCCESSFUL` |
| 2 | Unit tests | `./gradlew test --rerun-tasks` | 33 tests, 0 failures |
| 3 | Both packs build from the jar | `python3 tools/build_packs.py --version 2.0.0 --jar build/libs/b4c-taxtixlemc2-2.0.0.jar` | pass, 4 archives + `SHA256SUMS.txt`; the claims check passes |
| 4 | Released files match their digests | `sha256sum -c SHA256SUMS.txt` after downloading them again | all five assets match the release API digests |
| 5 | Server pack boots every map | `./start-all.sh` | `/health` lists all four maps; each world passes its boot check |
| 6 | Clients load the published jar | jar digest in both client mod folders | `b3bd7e8b…` in both client mod folders |

The 33 tests cover the invariants earlier passes collapsed:

| Test | Invariant |
|---|---|
| `TicketSignerTest` | A ticket signs and verifies with one secret; a changed claim or token is rejected |
| `TeamTest` | The team used at seat time is the team named in the signed claim |
| `ArenaReservationsTest` | A reservation is taken when a map is dealt, blocks a second deal, and expires on its deal and live leases even when nothing reports free |
| `ClientMatchCacheTest` | The client cache applies a match frame, owns the ticket handoff, keeps it across a queue close, and drops it on a real disconnect |
| `MatchStateTest` | A side with nobody seated cannot go live (the LOADOUT gate refuses the step), the podium lasts 23 s, and a decided match walks `ROUND_END -> MATCH_END -> CELEBRATION -> QUEUE` |
| `RoundEndCardTest` | The round-won card renders its title, reason, scoreline, round number and dim over the HUD; its layout constants match `docs/04-HUD-AND-UI-SPEC.md`; the entrance/hold/exit timing holds; `HudState` opens the card window on `ROUND_END` and closes it after |

## Defects found live, and closed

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
- **The lobby's mode row collided** (`Deathmatch` ran into its status) and
  vanilla tutorial toasts drew over the panel; the row uses one short status and
  toasts are cleared while a B4C surface is up.
- **The lobby's ready-map poll logged every two seconds** with the RANDOM card's
  empty id; it logs once per change, with names.

## Queue labels

| State | What the lobby shows | How it was reached |
|---|---|---|
| Too few players | `WAITING FOR PLAYERS // 1 OF 2`, no countdown | one client queued, the second not yet |
| Every candidate map busy | `SERVER BUSY // WAITING FOR A FREE SERVER`, no countdown | unit test on this artifact |
| Ready | `MATCH FORMING // STARTING` | both clients queued, a free map |

## Not verified in this pass

- `rus` has no terrain, cannot be validated and is not offered anywhere; the
  rotation is four maps plus RANDOM, and no fifth playable map is claimed.
- Killcam, podium camera and TAB board were implemented in an earlier pass and
  are unchanged, but this replay did not compare them with the reference
  footage.
- Solo play was not played end to end; the two-player queue is what the five
  replays prove.
- The GitHub workflow files still describe the 1.x layout: the token available
  here cannot modify `.github/workflows`, so they were left untouched.
- Earlier match logs and screenshots on superseded digests were removed with
  their directories instead of being relabelled; the five sets above are the
  evidence for this release.
