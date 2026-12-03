# Evidence: b4c-taxtixlemc2 2.0.0 played as shipped

Two published builds carry this evidence, and each file says which one it came
from in `artifact.txt`:

- the five-map replay in `random/`, `chalet/`, `mall/`, `spawn/` and `yacht/` was
  played on build `7bc76078…`, whose four digests are:

```
7bc76078ebb62aedfe67a95d46b88e126f13445af184ebb3cbb56908a4439ef3  b4c-taxtixlemc2-2.0.0.jar
33de3c7049e1dfeed832ea50f7e38d52fbf240d061e37f9badb91d0312117589  b4c-taxtixlemc2-2.0.0-client.zip
236a4017d7d11dde700f98b33bb5a5269fabf4ed5278491a5a287b268b131e52  b4c-taxtixlemc2-2.0.0-client-optimized.zip
c7962e0c8d7076368b3084b97aec466f5c9fc1f3322f84361bb00c850838e4d2  b4c-taxtixlemc2-2.0.0-server.zip
```

- the release page now serves build `cc917fb6…` (that build adds the dead-code
  cleanup, the card refresh and the eight-second wrong-port guard), whose
  digests are:

```
cc917fb60923ff6ebcd86f24b3a7d03b40b248970b39e8ab8456e36e7088935b  b4c-taxtixlemc2-2.0.0.jar
de2aff2850aff16f40ecf0baad4ed34c19e1b9f2f85607097d49fe6d7e0de497  b4c-taxtixlemc2-2.0.0-client.zip
0211841b820dceaf3f7368fcabfb135f3790d8329a4cfb1300afbf780566e76e  b4c-taxtixlemc2-2.0.0-client-optimized.zip
d54b9dc6a9cc13785e0bcd139b0bf0f25c366aa8d0b66ef9e38a7ffd76901424  b4c-taxtixlemc2-2.0.0-server.zip
```

`shipped-artifact/` is that build's own replay: the RANDOM card, dealt Frutiger
Aero Spawn, 2-0 by rescue, match `90c9041d`, with the jar in both client mod
folders and in the server hashing `cc917fb60923…` after the run.

In both cases the server pack was unpacked into an empty directory, its
`eula.txt` accepted as the pack's README says, and started with `./start-all.sh`
only. The optimized client pack was unpacked into its own empty directory and two
clients were started from **its** `mods/` folder.

Nothing was typed into a server console and no command was sent to a game server
during play. Every match below was started, played and finished through the
in-game screens: Multiplayer, the B4C lobby, the deployment-map card and FIND
MATCH. The only server-side action in the whole session was starting the pack.

## Which artifact each run was played on

Two published builds were played. `evidence/2.0.0/{random,chalet,mall,spawn,yacht}`
is the full five-map replay of build `7bc76078…` (two complete passes, the last of
them the five directories kept here). The same code minus dead-code cleanup, plus
the card-refresh line and the eight-second wrong-port guard, is build
`cc917fb6…`, which is what the release serves now; its own replay is in
`shipped-artifact/` (RANDOM card, dealt Frutiger Aero Spawn, 2-0 by rescue, match
`90c9041d`).

On `cc917fb6…` the explicit chalet, mall and spawn matches also completed 2-0
before a Cloud runner restart destroyed their `run/` logs; they are **not**
counted here because the logs are gone, only the RANDOM run above survived with
its screenshots.

On `cc917fb6…` the post-restart session never reached YACHT: the card was cycled
and queued on RANDOM, CHALET, MALL and SPAWN only. Whether yacht was missing from
the ready list or was simply not reached is **unresolved** - the card's dot strip
shows five positions, `cycleMap()` walks `ClientReadyMaps.ids()`, `/health` lists
yacht and its server logs `READY`, but the client never logged the parsed list.
The earlier build did reach yacht from the card (`queue/chooser-yacht.png`).

## What each directory holds

| Path | Map | Ended by |
| --- | --- | --- |
| `00-boot/` | all four game servers | coordinator `/health`, per-map boot verdicts |
| `random/` | RANDOM card, dealt CHALET | 2-0, both rounds HOSTAGE RESCUED (`d3933ea3`) |
| `chalet/` | CHALET chosen on the card | 2-0, both rounds HOSTAGE RESCUED (`4b726590`) |
| `mall/` | FRUTIGER AERO MALL chosen | 2-0, both rounds HOSTAGE RESCUED (`78b95153`) |
| `spawn/` | FRUTIGER AERO SPAWN chosen | 2-0, both rounds HOSTAGE RESCUED (`8ab299fd`) |
| `yacht/` | GTA 5 GALAXY SUPER YACHT chosen | 2-0, both rounds HOSTAGE RESCUED (`1e626c1c`) |
| `queue/` | lobby | both waiting labels, live |

Each map directory has:

- `match.log` – the ticket seat lines (`Seat <player>: ticket team X -> RoundController X`),
  the hostage `found` / `picked up` / `rescued` lines, every round end and the
  match end, sliced to that match only;
- `hud.png` – the live objective HUD while the hostage is carried;
- `round-end.png` – the live HUD at the tick the rescue landed. The client has no
  separate round-end screen, so ROUND_END is the frozen HUD plus the chat line;
  depending on timing the frame shows either `HOSTAGE RESCUED` or the new score;
- `celebration.png` – the frame right after `Match … ended`; the VICTORY card
  fades in a few seconds later, so some directories show the card and others the
  in-world score frame from the same moment;
- `chooser.png` – that map on the deployment-map card, with its `READY` label;
- `assets-checked.txt` – the digest check of the downloaded release files.

## Queue labels

`queue/too-few-players.png`: one player in the queue shows
`WAITING FOR PLAYERS // 1 OF 2`, with `LEAVE QUEUE` and no countdown.

`queue/server-busy.png`: every candidate map occupied shows
`SERVER BUSY // WAITING FOR A FREE SERVER`, again with no countdown. The map was
genuinely reserved by a live match (`/health` listed its match id in `busy`).
That shot comes from an earlier build of the same label code and is kept for the
wording only: the busy branch cannot be reached live on this artifact with two
clients, because four candidate maps need four simultaneous matches. On the
final artifact the branch is covered by `ClientMatchCacheTest.aBusyServerSaysBusy`
only, and that is called out as a limitation rather than a replay result.

`queue/chooser-*.png`: the deployment-map card on RANDOM, CHALET, MALL, SPAWN and
YACHT, each validated map showing `READY`. The card is cycled with the mouse
wheel; each map's own `chooser.png` is the frame the queue was started from.

## Open defects found by this replay

- Whether yacht was selectable on `cc917fb6…` is unresolved (previous section).
  The next step is one log line of `ClientReadyMaps.ids()` when the lobby opens,
  which settles it in a single run.
- RANDOM dealt the same map (spawn) three times in a row on `cc917fb6…`.

## What this does not prove

- The fifth archive (`rus`) has no terrain and is not selectable; four maps are
  the complete rotation.
- Killcam, podium camera angles and TAB-board parity with the reference footage
  are implemented but were not compared frame by frame here.
- There is no dedicated round-end presentation: the HUD holds the last live frame
  for the 7 s ROUND_END, then the loadout screen replaces it. The reference video
  shows a round-won card; that card is not implemented.
- Solo play (one player, `B4C_MIN_PLAYERS=1`) was only used for the busy label,
  not played end to end.
