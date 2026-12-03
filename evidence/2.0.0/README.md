# Evidence: b4c-taxtixlemc2 2.0.0

Every match below was played through the in-game screens only - Multiplayer, the
B4C lobby, the deployment card, FIND MATCH and the game itself. Nothing was typed
into a server console and no `/b4c` command was used to start, join or finish a
match. The server pack was unpacked into an empty directory, its `eula.txt`
accepted as the pack README says, and started with `./start-all.sh`.

Two builds appear here, and each directory names the one it was captured on in
`artifact.txt`.

## The build the release page serves: `675db994…`

```
675db994fed2b68a532798058c305eb220e0135b29d79afb4f9f5d362f7ecfbe  b4c-taxtixlemc2-2.0.0.jar
7f46eb5541ded0254fec1e871f842cf2fe02f53bb9d4c9e548e3eb0527a46d06  b4c-taxtixlemc2-2.0.0-client.zip
cd9cb56c10e2670705039055fa741deaa27b73c198fb6f2bfe0ee7b1e5b5c08d  b4c-taxtixlemc2-2.0.0-client-optimized.zip
e7e2d697ee571a076062dc71973568a061b5fa640234b8e5024af5777587988f  b4c-taxtixlemc2-2.0.0-server.zip
```

- `random/` - RANDOM on the card, dealt the galaxy yacht, **both rounds rescued**,
  2-0, match `f66940fc-d478-4a02-81e9-60770c98a4d2`, ended by objective.
- `mall/` - MALL chosen from the card, match `67a43aba-a2f0-4b6e-916f-9e7f8679475b`,
  **ended after round 3 by rescue** (round one ran out of clock while the attacker
  was still walking, rounds two and three both ended with the hostage carried out).
- `queue/` - the lobby while a second player is missing: `WAITING FOR PLAYERS
  // 1 OF 2` with `LEAVE QUEUE`, no countdown.

Not replayed on this build: CHALET, SPAWN and YACHT chosen explicitly from the
card. The attempts are described under "Open" below; they are not claimed here.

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

- The explicit CHALET, SPAWN and YACHT card runs on `675db994…` did not finish.
  CHALET reached 1-1 (one rescue, one timeout) before the session moved on; SPAWN
  killed the attacker twice by walking off its floating islands under the
  automation; the YACHT card was never queued because the card selection itself
  kept dropping clicks. None of that is mod evidence either way.
- One live run went to `Round 1 live on chalet (0 attackers, 1 defenders)`: two
  clients queued, the match started, one client's ticket never reached an arena
  and the round began with an empty attackers side. The port gate disconnected
  the late client after its eight-second grace, but the match had already started.
  That is a real defect and is written down in `docs/12-TEST-PLAN-AND-RESULTS.md`.
