# 12 - Test plan and results (2.0.0)

Build under test: `b4c-taxtixlemc2-2.0.0`, the assets the release page serves:

```
1103c5c2691738d10a8a2290339430447af9c04dbc5891f3d3703b47dd762f79  b4c-taxtixlemc2-2.0.0.jar
d90d4f192ab939b6c8328bd70be63746e9dbfa290722d7b92316b26e5671a1b2  b4c-taxtixlemc2-2.0.0-client.zip
e85dc732befbf99788d86b2e223848fd4e767da7e9477c711d76483a4d59ef36  b4c-taxtixlemc2-2.0.0-client-optimized.zip
9f10bc88fa24fcb4235ec0ca9c580e6c0de75b3a8a795dcd054708777e0db955  b4c-taxtixlemc2-2.0.0-server.zip
bb2b34bc24e5abc56f2f0d35a364757a0703b325111e3b29c3a34c9357936793  SHA256SUMS.txt
```

The jar is `1103c5c2…`. `tools/build_packs.py` writes the digest block and the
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
| CHALET | `0cbbf0a8-d378-4b3e-a8a7-6540b9d423a0` | rescued at 04:33:48 and 04:34:35 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO MALL | `08e61f05-625f-4929-b86f-eed229ebce2b` | rescued at 04:37:59 and 04:38:40 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO SPAWN | `3362536d-9b69-4dbf-ad35-63a5f3bb0dab` | rescued at 04:40:04 and 04:40:52 | `2-0 (HOSTAGE RESCUED)` |
| GTA 5 GALAXY SUPER YACHT | `d09d4aec-9c35-4e07-8c20-accb38d92779` | rescued at 04:35:55 and 04:36:34 | `2-0 (HOSTAGE RESCUED)` |
| RANDOM MATCH (dealt MALL) | `02e4207e-29c7-41cd-8096-7dd2195b9314` | rescued at 04:42:25 and 04:43:09 | `2-0 (HOSTAGE RESCUED)` |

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
| 2 | Unit tests | `./gradlew test --rerun-tasks` | 35 tests, 0 failures |
| 3 | Both packs build from the jar | `python3 tools/build_packs.py --version 2.0.0 --jar build/libs/b4c-taxtixlemc2-2.0.0.jar` | pass, 4 archives + `SHA256SUMS.txt`; the claims check passes |
| 4 | Released files match their digests | `sha256sum -c SHA256SUMS.txt` after downloading them again | all five assets match the release API digests |
| 5 | Server pack boots every map | `./start-all.sh` | `/health` lists all four maps; each world passes its boot check |
| 6 | Clients load the published jar | jar digest in both client mod folders | `1103c5c2…` in both client mod folders |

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
  rotation is four maps plus RANDOM, and no fifth playable map is claimed.
- Killcam, podium camera and TAB board were implemented in an earlier pass and
  are unchanged, but this replay did not compare them with the reference
  footage.
- Solo play was not played end to end; the two-player queue is what the five
  replays prove.
- The 1.x GitHub workflow files were removed; 2.0.0 is built and published from
  `tacticalmc/dist` with `tools/build_packs.py`.
- The card window is pinned by tests at 30 ticks and was also captured live:
  `evidence/2.0.0/card-window/` holds a partly faded frame, the held card, a
  fading frame and the empty view after it from match
  `15e838f3-f1d6-47da-afdf-8caea59d729d`. The `ROUND LOST` and spectator
  variants share the same painter but were not captured.
- Earlier match logs and screenshots on superseded digests were removed with
  their directories instead of being relabelled; the sets above are the
  evidence for this release.
