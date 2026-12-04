# Evidence: b4c-taxtixlemc2 2.0.0

Every match below was played through the in-game screens only - Multiplayer, the
B4C lobby, the deployment-map card, FIND MATCH and the game itself. Nothing was
typed into a server console and no `/b4c` command was used to start, join or
finish a match. The `chalet-46645c14/` play was the full fresh-pack route: the
published server pack unpacked into an empty directory, `eula.txt` accepted as
its README says, started with `./start-all.sh`, and the published client pack
installed on both sides. The older sets below were played on already-installed
clients, and the mall match on `58bd223c` needed its map server restarted by
hand.

Every directory names the build it was captured on in `artifact.txt`.

## The build the release page serves: `46645c14…`

```
46645c140f5cd2c3fc6bb58a80997e0a99860aff3a3f1d992a1c226046a730b2  b4c-taxtixlemc2-2.0.0.jar
1d9659b0eb48f00977533515bb16edcd83bb20914f52b8b156e5414838d57a00  b4c-taxtixlemc2-2.0.0-client.zip
13c69bb05eb763421970393fa3a9694aad41fe3c88c2fd2fb94c561fff92bd7f  b4c-taxtixlemc2-2.0.0-client-optimized.zip
b2460b9ad493541eb2953e8cd3448c4174210b382fe318a24530a2ff01393d76  b4c-taxtixlemc2-2.0.0-server.zip
a09dc8717c27c5141c6580c6cdcad73d978259d8c287b031387ee9593ceb3296  SHA256SUMS.txt
```

This build changes the lobby's map dealing: the coordinator offers a map only
while its game port answers a connection, so a stopped game server is never
dealt, and the pack's `start-all.sh` now supervises every game server and
restarts one that stops. That is what makes a map survivable after its first
match instead of leaving a dead port advertised. The pack also ships
`stop-all.sh`, refuses a second `start-all.sh`, and warns when `MEM` (per server)
cannot fit the host; the server zip was rebuilt for those after the replay below,
with the same jar, worlds and mods.

- `chalet-46645c14/` - **the fresh-pack replay on the served build**: the
  published server pack unpacked into an empty directory, `eula.txt` accepted as
  its README says, started with `./start-all.sh`; the published optimized client
  pack's `mods/` installed into two client folders and both clients launched on
  their own X display. Both reached the lobby through Multiplayer, the card was
  cycled by hand to **CHALET - READY** (`chooser.png`), and the queue dealt
  chalet (match `edff302d`). The attacker carried the hostage out in round 1
  (22:40:19) and again in round 2 (22:42:19): `HOSTAGE RESCUED`, `2 - 0`.
  `hud-carrying.png` is the live HUD at 29 m from the pad, `match-end.png` the
  letterboxed `VICTORY 2 - 0` celebration captured from the running client,
  `match.log` both rescues with no `TIME EXPIRED` line, `artifact.txt` the
  digests of every asset captured on. The server pack was rebuilt after the run
  to fix its stop path; that rebuild changed nothing else, and the jar, client
  packs and maps were the same files.

- `mall-46645c14/` - the **FRUTIGER AERO MALL** card on the same fully published
  set: card cycled to **FRUTIGER AERO MALL - READY** (`chooser.png`), queue dealt
  mall (match `48e4111c`), the attacker carried the hostage out in round 1
  (23:15:54) and again in round 2 (23:17:48): `HOSTAGE RESCUED`, `2 - 0`, no
  `TIME EXPIRED` line. `hud-carrying.png` is the live HUD at 55 m from the pad,
  `match-end.png` the letterboxed `VICTORY 2 - 0` celebration, `match.log` the
  rescues and the match end, `artifact.txt` the digests of the published set.

The server pack was then rebuilt once more, to `b2460b9a…`, for one gameplay
defect: GTA 5 GALAXY SUPER YACHT's world spawned at `(0,-60,0)`, inside the rock
below its deck, so a player joining that map stood in stone and died of
suffocation before the round began. The world the pack ships
(`gta-5-galaxy-super-yacht/level.dat`, built from `maps/extracted/`) and the map
archive both now spawn on the extraction deck at `(-109,124,121)`, a spruce-plank
floor with two free blocks. Both sets below were captured on that repack, from a
fresh empty unpack of it and of the optimized client pack, and the joining player
stands on the deck.

- `spawn/` - the **FRUTIGER AERO SPAWN** card cycled to READY (`chooser.png`),
  match `c8216d6b`: both rounds rescued by the attacker (01:22:16 and 01:23:56),
  `HOSTAGE RESCUED` `2 - 0`, no `TIME EXPIRED` line. `hud-carrying.png` is the
  live objective HUD at 34 m from the pad, `match-end.png` the `VICTORY 2 - 0`
  frame.
- `yacht/` - the **GTA 5 GALAXY SUPER YACHT** card cycled to READY
  (`chooser.png`), match `521d4c22`: both rounds rescued (01:27:02 and 01:27:36),
  `HOSTAGE RESCUED` `2 - 0`, no `TIME EXPIRED` line. `hud-carrying.png` is the
  live objective HUD at 14 m from the pad with the EXTRACTION marker, `match-end.png`
  the `VICTORY 2 - 0` frame from the celebration. Match `fcc766c9` on the same
  pack was the first 2-0 on it.

## The build before it: `58bd223c…`

```
58bd223cc422c9281d816aa1516796d9debf7e262ca16ff8ef8ee8960227a165  b4c-taxtixlemc2-2.0.0.jar
f62e4d42877fb56b05d30e3034d10b3abf6152acf217e499e179b6df64b5d37d  b4c-taxtixlemc2-2.0.0-client.zip
15ea511a017dc976521e2230d289137677f9227dc44b278d525e11c04f3f9e06  b4c-taxtixlemc2-2.0.0-client-optimized.zip
6ab3f078a4e3728de4e65562fffb27c495c70b954b55c47a0f35d0be1032ec38  b4c-taxtixlemc2-2.0.0-server.zip
```

It differs from `00b4d6b8` only in the client menu code. Both sets below were
captured on it.

- `chalet/` - **the first win by objective on the shipped line**: both clients on
  jar `58bd223c`, the deployment card cycled by hand to **CHALET - READY**
  (`chooser.png`, captured before FIND MATCH), the queue dealt chalet (match
  `679bc3b4`), and the attacker carried the hostage out in round 1 (21:37:51)
  and again in round 2 (21:39:44), so the match ended
  `HOSTAGE RESCUED`, `2 - 0`. `hud-carrying.png` is the live HUD at 36 m from
  the pad, `match-end.png` the letterboxed `VICTORY 2 - 0` podium, `match.log`
  both rescues with no `TIME EXPIRED` line, `artifact.txt` the digests of every
  asset captured on.
- `mall/` - the **FRUTIGER AERO MALL** card, same jar: card cycled to
  `FRUTIGER AERO MALL - READY` (`chooser.png`), queue dealt mall (match
  `f0519c56`), the attacker carried the hostage out in round 1 (22:05:21) and
  again in round 2 (22:07:39): `HOSTAGE RESCUED`, `2 - 0`, no `TIME EXPIRED`
  line. `hud-carrying.png` is the live HUD at 47 m from the pad, `match.log`
  the rescues and the match-end line. The podium was not captured in time, so
  `lobby-after.png` is the lobby the client returned to, not a round-end frame.
## The build before that: `00b4d6b8…`

```
00b4d6b824bda1332b1ddf10e033ff3f1d43057958b362eab0c6c81ddae36233  b4c-taxtixlemc2-2.0.0.jar
60ca9339f7444af0420d7c4a7137cdadc176850ff896d5ccc9356bf333e576df  b4c-taxtixlemc2-2.0.0-client.zip
429b9e006b1d7b39c5cffe97200f16369933971a9c24a7dedfbfdeaf37ce6921  b4c-taxtixlemc2-2.0.0-client-optimized.zip
a32e3a7e888789a7eb47cdcc109139d18f9d565fc8016aaaa66722a7f39c31c0  b4c-taxtixlemc2-2.0.0-server.zip
```

- `yacht-00b4d6b8/` - both clients on that jar, the deployment card cycled by
  hand to **GTA 5 GALAXY SUPER YACHT - READY** (`chooser.png`, captured before
  FIND MATCH), the queue dealt yacht (match `4bd84765`), and the attacker picked
  the hostage up and carried her (`hud-carrying.png`: `Carry the hostage to the
  extraction (21 m)`, clock 1:48; `match.log` carries the carry lines from 22 m
  out to 72 m). **Neither round was rescued**: round one and two both ended
  `BRAVO won (TIME EXPIRED)` and the match closed `0-2`. The driver carried her
  but never reached the extraction pad inside the hull.

## The single-skin build before it: `0197accc…`

```
0197accc6c382e6ec353934a7b9768e2485593707e1cd8fe5241e362dcfb5ca5  b4c-taxtixlemc2-2.0.0.jar
136a80421f4086b04afc16313f0021451b12fa46502fb10069345fd80cd87c48  b4c-taxtixlemc2-2.0.0-client.zip
65550df801c66c94eb1eccb2d6f5443c39ae0dd1ee9a1b47ff7573b80a1ab9fe  b4c-taxtixlemc2-2.0.0-client-optimized.zip
1ab42518ae6e722c852e3243a33138f99411c2b655bf1878d3c1447a4fce9b7a  b4c-taxtixlemc2-2.0.0-server.zip
```

- `single-skin/` - that jar in a client on display `:120`: the lobby renders its
  video skin with the deployment card on RANDOM MAP, no OPTIONS button and no
  skin chooser (`lobby.png`), booted from the jar whose digest is in
  `artifact.txt` (`client-boot.log`).

## The previous build: `dc6ad399…`

```
dc6ad3998691445302c5a1145efe17872b3505d373420212587a46746a9f7859  b4c-taxtixlemc2-2.0.0.jar
0938d1e905db6db65e6ff7c5383590b6778cbe5331e053121660df028954dd21  b4c-taxtixlemc2-2.0.0-client.zip
311db3c79a2abdd82fcb945b0a1736990b3474cc1f2fc449142c3c0bc949765b  b4c-taxtixlemc2-2.0.0-client-optimized.zip
3f194d8ff975211539968beefb87a55a81034f5af1adbddf5f54a06a905f0221  b4c-taxtixlemc2-2.0.0-server.zip
```

Its match evidence below still stands for the gameplay code, which the shipped
jar did not change; only the menu renderers were deleted.

- `final-rescue/` - the shipped jar's rescue: RANDOM dealt Frutiger Aero Spawn,
  the attacker carried the hostage out in rounds one and three (match
  `86e1dde0`, `2-1 (HOSTAGE RESCUED)` in the decider), the podium ran its 23
  seconds and the client returned to a clean lobby. `hud.png` is the live match
  HUD, `match.log` both rescues with timestamps, `lobby-after.png` the lobby.
- `final/` - RANDOM dealt the galaxy yacht, both rounds ran out of clock
  (`0-2 (TIME EXPIRED)`), the podium ran 23 seconds and the client returned to
  the lobby by itself. `hud.png` is the live objective HUD with the score strip
  and the `2:37` clock, `podium.png` is the letterboxed `DEFEAT 0 - 2` result
  card from the celebration, `match.log` carries both `1 attackers, 1 defenders`
  seat lines and the podium, and `lobby-after.png` is the untouched lobby.

## The explicit deployment-card campaign: `667d97e0…`

`667d97e0` is the build immediately before the LOADOUT seating gate; the shipped
jar differs from it only in that gate and its test. On it every card was chosen
by hand from the strip and dealt the map named on the card:

| Directory | Card | Match | What it shows |
|---|---|---|---|
| `cards-667d97e0/chalet/` | CHALET | `a1ca9f73` | chooser READY, live HUD, 0-2, lobby after |
| `cards-667d97e0/yacht/` | GTA 5 GALAXY SUPER YACHT | `2845c005` | chooser READY, hostage-carried HUD with the extraction 20 m away, 0-2 |
| `cards-667d97e0/mall/` | FRUTIGER AERO MALL | `baa50948` | chooser READY, live HUD, 0-2 |
| `cards-667d97e0/spawn/` | FRUTIGER AERO SPAWN | `76432b94` | chooser READY, the attacker fallen out of the world, 0-2 |
| `cards-667d97e0/random/` | RANDOM | `7ba250a6` | chooser with RANDOM lit; the match was cancelled by the seated gate (`0 attackers, 1 defenders`) |

None of these five ended by rescue; the automated driver could not reach the
hostage on chalet, mall or spawn, and on yacht it carried the hostage without
finding the extraction pad. They prove the card, the deal, the seat lines, the
podium and the return to the lobby, not the rescue.

## Rescue runs on earlier builds

- `legacy-d1e4fcf6/` - the rescue match: RANDOM dealt the yacht, the attacker
  carried the hostage out in both rounds (2-0, match `aa1f5daf`), `hud.png` with
  the hostage on the shoulder, both rescues in the log, the podium and the clean
  lobby. The shipped jar differs from this build only in the LOADOUT gate, the
  lobby row label and toast suppression.
- `legacy-a6240988/` - a timeout match (`58be211d`) with the `DEFEAT 0 - 2`
  podium frame and the same clean lobby.
- `random/` - `ce6f1095`, RANDOM dealt the yacht, match `a9db1055`: rescued,
  timeout, rescued, `2-1 (HOSTAGE RESCUED)` in the decider.
- `legacy-675db994/mall/` - the mall match from the build before the seated
  guard (2-1 in the decider, match `67a43aba`).
- `legacy-7bc76078/` - the complete five-card replay made on that build: RANDOM,
  CHALET, MALL, SPAWN and YACHT, each match 2-0; every directory's `match.log`
  records how each round ended. That build's digest block is in the directory's
  `README.md`.

## Open

- Rescued by hand from the card on the served jar `46645c14`: CHALET
  (`chalet-46645c14/`), FRUTIGER AERO MALL (`mall-46645c14/`), FRUTIGER AERO
  SPAWN (`spawn/`) and GTA 5 GALAXY SUPER YACHT (`yacht/`), each 2-0 with both
  rounds by objective. The first two ran on the server pack `5cb52320`; the last
  two on the repack `b2460b9a` that fixes the yacht world spawn.
- RANDOM: rescued on `dc6ad399…` (`final-rescue/`) and on `7bc76078`
  (`legacy-7bc76078/`); the explicit RANDOM card has not been replayed on the
  served line.
- The RANDOM run on `667d97e0` was cancelled by the seated gate because one
  dealt player never reached the arena; that is the guard behaving, and it is
  recorded rather than hidden.
