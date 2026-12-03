# Evidence: b4c-taxtixlemc2 2.0.0

Every match below was played through the in-game screens only - Multiplayer, the
B4C lobby, the deployment card, FIND MATCH and the game itself. Nothing was typed
into a server console and no `/b4c` command was used to start, join or finish a
match. The server pack was unpacked into an empty directory, its `eula.txt`
accepted as the pack README says, and started with `./start-all.sh`.

Every directory names the build it was captured on in `artifact.txt`.

## The build the release page serves: `1a42e8b0…`

```
1a42e8b0535ec0713e99a594c605e70e1b98f4765d48177751dc1e328b34bed9  b4c-taxtixlemc2-2.0.0.jar
2c219a26bae423b96cf4e104a64c6c3a2b4acc298ea820a09ef5ee0eef2092f6  b4c-taxtixlemc2-2.0.0-client.zip
a428e590d8b4ce4a04a22e12e8967b215cb3604be3e5a9de435b46ac3fbdb849  b4c-taxtixlemc2-2.0.0-client-optimized.zip
10a9a0b791b53eb52e9552d1e2745ba01bb8c3b240701485e665d9db4f029084  b4c-taxtixlemc2-2.0.0-server.zip
```

- `final/` - the match played on this jar: RANDOM dealt Frutiger Aero Spawn,
  both rounds ran out of clock (match `127b2ba8-78ec-4423-8355-9d89d93b5071`,
  `0-2 (TIME EXPIRED)`), the podium ran its 23 seconds and the server closed the
  match. `spawn-hud.png` is the live round on spawn with the hostage marker 8 m
  away, `match.log` carries both seat lines, the podium and the close, and
  `lobby-after.png` is the untouched client on the B4C lobby, `NOT IN QUEUE`,
  `FIND MATCH`. The lobby row label no longer collides and no vanilla tutorial
  toast is drawn over the panel.
- `legacy-d1e4fcf6/` - the previous build's rescue match: the attacker carried
  the hostage out in both rounds (2-0, match `aa1f5daf`), with the live HUD at
  2:14, both rescues, the podium and the same clean lobby.
- `legacy-a6240988/` - the previous build's timeout match (`58be211d`, 0-2) with
  the `DEFEAT 0 - 2` podium frame and the same clean lobby afterwards.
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
