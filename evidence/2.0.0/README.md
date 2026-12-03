# Evidence: b4c-taxtixlemc2 2.0.0

Every match below was played through the in-game screens only - Multiplayer, the
B4C lobby, the deployment card, FIND MATCH and the game itself. Nothing was typed
into a server console and no `/b4c` command was used to start, join or finish a
match. The server pack was unpacked into an empty directory, its `eula.txt`
accepted as the pack README says, and started with `./start-all.sh`.

Every directory names the build it was captured on in `artifact.txt`.

## The build the release page serves: `d1e4fcf6…`

```
d1e4fcf622fe70e74c785d1ba0b645d81c2369860b58c27c3ccf6a765ef9a694  b4c-taxtixlemc2-2.0.0.jar
cb3904fab27ef7ffefeb0e084e5d0df542138b2b57f69b184dbb81675f2e1d75  b4c-taxtixlemc2-2.0.0-client.zip
0a307365ab95c8fbaf9cb988e20f626e9c395dbbae19a1731cd032c797912056  b4c-taxtixlemc2-2.0.0-client-optimized.zip
552ba47bea2da22d61321a3d31352464471c217215ef2df4ecb33b65a1d243e3  b4c-taxtixlemc2-2.0.0-server.zip
```

- `final/` - the match played on this jar: RANDOM dealt the galaxy yacht, the
  attacker carried the hostage out in both rounds (15 s and 97 s after pickup),
  match `aa1f5daf-26c6-4935-9272-a6b3a6d8a67f` ended `2-0 (HOSTAGE RESCUED)`.
  `hud.png` is the live HUD at 2:14 with the hostage on the shoulder,
  `match.log` carries both seat lines, both rescues, the 23-second
  `MATCH_END -> CELEBRATION` (17:50:10 to 17:50:33) and the server closing the
  match, and `lobby-after.png` is the screen the client showed by itself twenty
  seconds later: the B4C lobby, `NOT IN QUEUE`, `FIND MATCH`.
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
