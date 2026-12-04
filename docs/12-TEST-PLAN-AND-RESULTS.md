# 12 - Test plan and results (2.0.0)

Build under test: `b4c-taxtixlemc2-2.0.0`, the assets the release page serves:

```
cc1cab0fc988705d56c8a995aca6c19d8e036a3ab2de5e6e8e3b456c2c298e70  b4c-taxtixlemc2-2.0.0.jar
d3a4cd438933f5743cce18baf2137f571dbd537c88e34832241a52f933982038  b4c-taxtixlemc2-2.0.0-client.zip
a569cefa9272ee80c2302092cb417cd3aa3c4941a199ad42c57ffc9782c3f074  b4c-taxtixlemc2-2.0.0-client-optimized.zip
3646856326b96f29e6c9a8e721b29c523a52d354ffff628b820158ffe609172d  b4c-taxtixlemc2-2.0.0-server.zip
9ab16c4701b4e8e50034d371a9123aa998a1d6ea8ad8afa2a3659b64248196ca  SHA256SUMS.txt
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
| CHALET | `f3b2989f-6ca3-48f4-a534-5f55fb256d42` | rescued at 04:11:54 and 04:12:33 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO MALL | `c74b849b-8004-420a-8111-9f4b766f6e5a` | rescued at 04:07:01 and 04:08:02 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO SPAWN | `689b436a-3282-4dcc-b8b0-04dcd4e655c6` | rescued at 04:09:39 and 04:10:20 | `2-0 (HOSTAGE RESCUED)` |
| GTA 5 GALAXY SUPER YACHT | `a685cdfd-bd09-4e7d-9d99-4d94ea3bc4c8` | rescued at 04:03:54 and 04:04:58 | `2-0 (HOSTAGE RESCUED)` |
| RANDOM MATCH (dealt MALL) | `0d68073b-b8d6-40fe-9e8e-a354f08a09b5` | rescued at 04:14:16 and 04:14:58 | `2-0 (HOSTAGE RESCUED)` |

None of the five `match.log` files contains `TIME EXPIRED`. The round-end card
in each `match-end.png` is the card this build renders on every round end: the
footage's two white mixed-case lines (`Round Won`, `Hostage Rescued`) plus the
small `2 — 0   //   Round 2` line the brief adds, over the live HUD with no dim.
The four explicit-card frames show a `Round Won` `1 — 0   //   Round 1` card and
the RANDOM match its `2 — 0   //   Round 2` card.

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
| `RoundEndCardTest` | The round-won card renders the footage's two white mixed-case lines plus the brief's scoreline and round number; its layout constants match `docs/04-HUD-AND-UI-SPEC.md`; the fade-in/hold/fade-out timing holds; `HudState` opens the card window on `ROUND_END` and closes it after; `MatchPhase.ROUND_END` owns the 140-tick length |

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
