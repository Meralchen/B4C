# 12 - Test plan and results (2.0.0)

Build under test: `b4c-taxtixlemc2-2.0.0`, the assets the release page serves:

```
bfb619b38ca9c2d320e370310e9bd41436ad1b4558de14c46df34773169b8d41  b4c-taxtixlemc2-2.0.0.jar
3e48b2a3979adb8c4934bf0fa8d4ff557081505c3249f9e6b2b7d71772cee124  b4c-taxtixlemc2-2.0.0-client.zip
c54a0a4c9c411464e47ddcc2597326203d8f17e2e28ffc1d45140b53bd46e374  b4c-taxtixlemc2-2.0.0-client-optimized.zip
6a203610d2824514767f22a4b7a65a184987a91d93c44f32489d91e4839a856f  b4c-taxtixlemc2-2.0.0-server.zip
0dd990da1d949eff52a89e520492c36ebaf4ae2b096e742cc27e2df6c7356c20  SHA256SUMS.txt
```

`tools/build_packs.py` writes the digest block and the test count into
`docs/generated/CLAIMS.md` from `SHA256SUMS.txt` and the last `./gradlew test`
results, and refuses a pack build when this document, the README or
`evidence/2.0.0/README.md` disagrees with it.

## Native replay on the served build

The published server pack was unpacked into an empty directory, `eula.txt`
accepted as its README says, and started with `./start.sh` as shipped (the
launcher's default 1G per map). That one command delegates to `start-all.sh`;
on a fresh install it brought up the lobby and all five game servers, and
`/health` listed all five maps. The
match replays below used the same launcher with `start-all.sh` explicitly. The optimized client pack's `mods/` (the final jar included) were
installed into two client folders and both clients launched on their own X
display (Mesa llvmpipe, no GPU). Both reached the lobby through Multiplayer and
the B4C Lobby button with the mouse; every queue was dealt through FIND MATCH.
Each attacker was driven with ordinary WASD, jump and the J interaction along
the arena coordinates the running world validated on boot; the mouse and the
in-game HUD were the only feedback. No server console, `/b4c` command, admin
call, RPC, teleport or arena edit was used.

Every round filled to six a side with passive server-side bot squadmates, so
the two-client replay shows the real 6v6 HUD and scoreboard. The bots never
shoot or carry; the human attacker makes the rescue.

| Map | Match | Rounds | Result |
|---|---|---|---|
| CHALET | `a2d2d103-7269-4afc-8137-00d086b1e8b1` | rescued at 09:42:47 and 09:43:36 | `2-0 (HOSTAGE RESCUED)` |
| HOUSE | `71512441-37e1-4b99-861c-25c8fee7ffb5` | rescued at 09:49:09 and 09:50:17 | `2-0 (HOSTAGE RESCUED)` |
| GALAXY SUPER YACHT | `cd87d3f4-910f-4f71-8fc3-79fbd86aaac6` | rescued at 10:44:30 and 10:45:26 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO MALL | `05497d84-4df2-46d5-98ba-51d68424b1ca` | rescued at 09:52:02 and 09:52:51 | `2-0 (HOSTAGE RESCUED)` |
| FRUTIGER AERO SPAWN | `f44e6a78-06b1-4ba4-953f-3291740cc528` | rescued at 10:26:40 and 10:27:42 | `2-0 (HOSTAGE RESCUED)` |
| RANDOM (dealt MALL) | `1e644449-86a7-4af6-b170-5aac6d179601` | rescued at 10:41:24 and 10:42:19 | `2-0 (HOSTAGE RESCUED)` |

None of the six `match.log` files contains `TIME EXPIRED` or `TEAM ELIMINATED`.
Each `match-end.png` is a live frame from the second rescue inside the 30-tick
round-end window: the two white mixed-case lines (`Round Won`,
`Hostage Rescued`) plus the small `2 — 0   //   Round 2` line, over the live HUD.
Each `hud-carrying.png` is the same session while the attacker carries the
hostage, with the six-a-side faces and the objective distance line. Each
`chooser.png` is the deployment card selected with the mouse; the RANDOM set
shows the RANDOM MAP card, and its log shows the coordinator dealing MALL.

## Automated checks

| # | Check | Command | Result |
|---|---|---|---|
| 1 | Both source sets compile, tests run | `cd tacticalmc && ./gradlew build` | pass, `BUILD SUCCESSFUL` |
| 2 | Unit tests | `./gradlew test --rerun-tasks` | 37 tests, 0 failures |
| 3 | Both packs build from the jar | `python3 tools/build_packs.py --version 2.0.0 --jar build/libs/b4c-taxtixlemc2-2.0.0.jar` | pass, 4 archives + `SHA256SUMS.txt`; the claims check passes |
| 4 | Released files match their digests | `sha256sum -c SHA256SUMS.txt` after downloading them again | all five assets match the release API digests |
| 5 | Server pack boots every map | `start-all.sh` | `/health` lists all five maps; each world passes its boot check |
| 6 | Clients load the published jar | jar digest in both client mod folders | `bfb619b3…` in both client mod folders |

The 37 tests cover the invariants earlier passes collapsed:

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
  above shows `Bot fill: 5 ALPHA squadmates (6v6)` in round 2 as well.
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
  replays prove. Bot behaviour is deliberately passive, so bot combat was not
  tested because it does not exist.
- The 1.x GitHub workflow files were removed; 2.0.0 is built and published from
  `tacticalmc/dist` with `tools/build_packs.py`.
- The card window is pinned by tests at 30 ticks; every `match-end.png` is a live
  frame captured inside that window, showing the card from the second rescue.
  The `ROUND LOST` and spectator variants share the same painter but were not
  captured.
- Earlier match logs and screenshots on superseded digests were removed with
  their directories instead of being relabelled; the sets above are the
  evidence for this release.
