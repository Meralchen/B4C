# Evidence: b4c-taxtixlemc2 2.0.0

Every match below was played through the in-game screens only - Multiplayer, the
B4C lobby, the deployment card, FIND MATCH and the game itself. Nothing was typed
into a server console and no `/b4c` command was used to start, join or finish a
match. The server pack was unpacked into an empty directory, its `eula.txt`
accepted as the pack README says, and started with `./start-all.sh`.

Every directory names the build it was captured on in `artifact.txt`.

## The build the release page serves: `a6240988…`

```
a62409883e3f964470b00b2ebde86d305aad3362718b69e54fbf946c4703b885  b4c-taxtixlemc2-2.0.0.jar
22bacbeab444087abb1a4309dce96a6963cabbbab93211a5d2b19a5060ee1767  b4c-taxtixlemc2-2.0.0-client.zip
e4a7582f0a2b5b734ce9ee648825adcea653839d713f2aa05357f4b443f1ef30  b4c-taxtixlemc2-2.0.0-client-optimized.zip
e5f275fdd0cf7834d6067be8b000bc4f7aad525aa8663e19a42c30aac0662034  b4c-taxtixlemc2-2.0.0-server.zip
```

- `final/` - the match played on this jar, RANDOM dealt the galaxy yacht, match
  `58be211d-934a-416c-954e-984fd3533013`, `0-2 (TIME EXPIRED)`. `finale.png` is
  the `DEFEAT 0 - 2` card while `MATCH_END -> CELEBRATION` ran its 23 seconds
  (17:30:56 to 17:31:19), and `lobby-after.png` is the screen the client showed
  twenty seconds later without being touched: the B4C lobby, `NOT IN QUEUE`,
  `FIND MATCH`. `match.log` carries both seat lines, the podium and the server
  closing the match. Before this build the same moment was Minecraft's
  "Connection Lost" wall.
- `random/` - the gameplay build `ce6f1095…`, RANDOM on the card, the galaxy yacht, match
  `a9db1055-02ca-41f2-b08f-19d6feba1e61`, **ended after round 3 by rescue**:
  round one rescued, round two ran out of clock, the decider rescued again.
  `hud.png` and `round-2-hud.png` are the live objective HUD in rounds one and
  two, `match.log` carries the seat lines (`1 attackers, 1 defenders` at every
  live), the rescues, and the 23-second `MATCH_END -> CELEBRATION` podium that
  runs before the queue. That build's celebration and round-end frames were
  duplicates of the two HUD frames, so they were removed rather than kept under
  a name they did not earn.
- `queue/` - the lobby while a second player is missing: `WAITING FOR PLAYERS
  // 1 OF 2` with `LEAVE QUEUE`, no countdown.

`legacy-675db994/mall/` is the mall match played on the previous build (2-1 in
the decider); its three frames are the same post-match screen, so only
`match.log` and the chooser carry information there.

## The superseded build: `7bc76078…`

`legacy-7bc76078/` is the complete five-map replay made on the previous build,
one directory per card (RANDOM, CHALET, MALL, SPAWN, YACHT), each **2-0 with both
rounds `HOSTAGE RESCUED`**. Those digests are:

```
7bc76078ebb62aedfe67a95d46b88e126f13445af184ebb3cbb56908a4439ef3  jar
33de3c7049e1dfeed832ea50f7e38d52fbf240d061e37f9badb91d0312117589  client
236a4017d7d11dde700f98b33bb5a5269fabf4ed5278491a5a287b268b131e52  client-optimized
c7962e0c8d7076368b3084b97aec466f5c9fc1f3322f84361bb00c850838e4d2  server
```

That build differs from the shipped one only in the lobby card and the dead-code
cleanup, so the gameplay shown there is the gameplay the release carries; the
shipped jar itself has its own two matches (above).

## Open

- The explicit CHALET, SPAWN and YACHT card runs did not finish on any build.
  CHALET reached 1-1 (one rescue, one timeout) before the session moved on; SPAWN
  killed the attacker twice by walking off its floating islands under the
  automation; the YACHT card was never queued because the card selection itself
  kept dropping clicks. None of that is mod evidence either way.
- One live run went to `Round 1 live on chalet (0 attackers, 1 defenders)`: two
  clients queued, the match started, one client's ticket never reached an arena
  and the round began with an empty attackers side. The port gate disconnected
  the late client after its eight-second grace, but the match had already started.
  That is a real defect and is written down in `docs/12-TEST-PLAN-AND-RESULTS.md`.
