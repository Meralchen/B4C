# Evidence: b4c-taxtixlemc2 2.0.0 played as shipped

Everything here was produced from the files the release page serves, downloaded
again after the release was uploaded, and checked against the published
`SHA256SUMS.txt`:

```
7bc76078ebb62aedfe67a95d46b88e126f13445af184ebb3cbb56908a4439ef3  b4c-taxtixlemc2-2.0.0.jar
33de3c7049e1dfeed832ea50f7e38d52fbf240d061e37f9badb91d0312117589  b4c-taxtixlemc2-2.0.0-client.zip
236a4017d7d11dde700f98b33bb5a5269fabf4ed5278491a5a287b268b131e52  b4c-taxtixlemc2-2.0.0-client-optimized.zip
c7962e0c8d7076368b3084b97aec466f5c9fc1f3322f84361bb00c850838e4d2  b4c-taxtixlemc2-2.0.0-server.zip
```

The server pack was unpacked into an empty directory, its `eula.txt` accepted as
the pack's README says, and started with `./start-all.sh` only. The optimized
client pack was unpacked into its own empty directory and two clients were
started from **its** `mods/` folder; the jar those clients loaded is
`7bc76078ebb6...`, the same digest as the published jar (checked after the run).

Nothing was typed into a server console and no command was sent to a game server
during play. Every match below was started, played and finished through the
in-game screens: Multiplayer, the B4C lobby, the deployment-map card and FIND
MATCH. The only server-side action in the whole session was starting the pack.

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
- `round-end.png` – the live HUD captured the second the rescue landed, still
  showing `HOSTAGE RESCUED` and the score; the client has no separate round-end
  screen, so ROUND_END is the frozen HUD plus the announced reason;
- `celebration.png` – the match-end VICTORY screen;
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
