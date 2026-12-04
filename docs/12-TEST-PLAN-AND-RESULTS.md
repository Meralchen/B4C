# 12 - Test plan and results (2.0.0)

Build under test: `b4c-taxtixlemc2-2.0.0`, the assets the release page serves:

```
aaeb386546d12828ae721a07a65e21f4da36be30c547ea5f01bec404249fad88  b4c-taxtixlemc2-2.0.0.jar
8ce3b7a2d193fa49fb05842bfa2465dd5a9a6ebaa715d7376cb2846b05a22f45  b4c-taxtixlemc2-2.0.0-client.zip
860654837209a6a57e388ee647e48f9860a1d990dae57c0f91071940687ed193  b4c-taxtixlemc2-2.0.0-client-optimized.zip
1d5d7a189a4cade6957da7cf89e54c95b4f9542b6c5b2f8e6891fd3bca9b1bb7  b4c-taxtixlemc2-2.0.0-server.zip
91f71a2a12a54147bf092c0fab38d36bf44d6ff54351bde94d3d567b8767280b  SHA256SUMS.txt
```

The jar is `aaeb3865…`. `tools/build_packs.py` writes the digest block and the
test count into `docs/generated/CLAIMS.md` from `SHA256SUMS.txt` and the last
`./gradlew test` results, and refuses a pack build when this document, the
README or `evidence/2.0.0/README.md` disagrees with it. This build makes map
dealing follow liveness: the coordinator advertises a map only while its game
port answers, and the pack's `start-all.sh` restarts a game server that stops.
Its menu code is one skin with no NATIVE renderers.

## Native replay on the served build

The published server pack was unpacked into an empty directory, `eula.txt`
accepted as its README says, and started with `MEM=1000M bash start-all.sh` as
shipped. The optimized client pack's `mods/` (the final jar included) were
installed into two client folders and both clients launched on their own X
display. Both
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
| CHALET | `ce6ce6f5-aa5e-4763-b028-be397f4cb30a` | rescued at 06:37:32 and 06:38:19 | `2-0 (HOSTAGE RESCUED)` |
| HOUSE | `db755c31-edb7-47c5-b0d8-697ff9369771` | rescued at 06:42:39 and 06:44:00 | `2-0 (HOSTAGE RESCUED)` |
| GTA 5 GALAXY SUPER YACHT | `e0fbfb3f-5cd7-4d52-b279-ab8fe6672197` | rescued at 06:50:05 and 06:50:51 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO MALL | `ced49185-dcaa-4e34-b464-ec2133573972` | rescued at 06:53:21 and 06:53:57 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO SPAWN | `9e60d63c-8131-40e5-b6a7-f9e6ed755586` | rescued at 06:58:28 and 06:59:05 | `2-0 (HOSTAGE RESCUED)` |
| RANDOM (dealt SPAWN) | `f296f183-67c3-44d9-bb36-b9065ecf3193` | rescued at 07:00:42 and 07:01:18 | `2-0 (HOSTAGE RESCUED)` |

None of the six `match.log` files contains `TIME EXPIRED` or `TEAM ELIMINATED`.
The round-end card in each `match-end.png` is the card this build renders on
every round end: the footage's two white mixed-case lines (`Round Won`,
`Hostage Rescued`) plus the small `2 — 0   //   Round 2` line the brief adds,
over the live HUD with no dim. Every capture shows the `2 — 0   //   Round 2`
card from the second rescue.

## Automated checks

| # | Check | Command | Result |
|---|---|---|---|
| 1 | Both source sets compile, tests run | `cd tacticalmc && ./gradlew build` | pass, `BUILD SUCCESSFUL` |
| 2 | Unit tests | `./gradlew test --rerun-tasks` | 35 tests, 0 failures |
| 3 | Both packs build from the jar | `python3 tools/build_packs.py --version 2.0.0 --jar build/libs/b4c-taxtixlemc2-2.0.0.jar` | pass, 4 archives + `SHA256SUMS.txt`; the claims check passes |
| 4 | Released files match their digests | `sha256sum -c SHA256SUMS.txt` after downloading them again | all five assets match the release API digests |
| 5 | Server pack boots every map | `./start-all.sh` | `/health` lists all five maps; each world passes its boot check |
| 6 | Clients load the published jar | jar digest in both client mod folders | `aaeb3865…` in both client mod folders |

The 35 tests cover the invariants earlier passes collapsed:

| Test | Invariant |
|---|---|
| `TicketSignerTest` | A ticket signs and verifies with one secret; a changed claim or token is rejected |
| `TeamTest` | The team used at seat time is the team named in the signed claim |
| `ArenaReservationsTest` | A reservation is taken when a map is dealt, blocks a second deal, and expires on its deal and live leases even when nothing reports free |
| `ClientMatchCacheTest` | The client cache applies a match frame, owns the ticket handoff, keeps it across a queue close, and drops it on a real disconnect |
| `MatchStateTest` | A side with nobody seated cannot go live (the LOADOUT gate refuses the step), the podium lasts 23 s, and a decided match walks `ROUND_END -> MATCH_END -> CELEBRATION -> QUEUE` |
| `RoundEndCardTest` | The round-won card renders the footage's two white mixed-case lines plus the brief's scoreline and round number; its layout constants match `docs/04-HUD-AND-UI-SPEC.md`; the 1.5 s fade-in/hold/fade-out window holds; `HudState` opens the card window on `ROUND_END` and closes it after; `MatchPhase.ROUND_END` owns the 140-tick length |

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
  rotation is five maps plus RANDOM: chalet, house, mall, spawn and yacht.
- Killcam, podium camera and TAB board were implemented in an earlier pass and
  are unchanged, but this replay did not compare them with the reference
  footage.
- Solo play was not played end to end; the two-player queue is what the six
  replays prove.
- The 1.x GitHub workflow files were removed; 2.0.0 is built and published from
  `tacticalmc/dist` with `tools/build_packs.py`.
- The card window is pinned by tests at 30 ticks; every `match-end.png` is the
  held end frame, but a frame-by-frame fade sequence was not recaptured on this
  build. The `ROUND LOST` and spectator variants share the same painter but were
  not captured.
- Earlier match logs and screenshots on superseded digests were removed with
  their directories instead of being relabelled; the sets above are the
  evidence for this release.
