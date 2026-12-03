# Evidence: b4c-taxtixlemc2 2.0.0 played as shipped

Everything here was produced from the files the release page serves, downloaded
again after the release was uploaded, and checked against the published
`SHA256SUMS.txt`:

```
882c94b01ea60549dc52fb7470bc1efd7e5069a78e8c0c6a165279cc7e81dbc4  b4c-taxtixlemc2-2.0.0.jar
9b48444f3a9e04c50a1947bc24fe064a51a3c5de136319e69f00e410ab645122  b4c-taxtixlemc2-2.0.0-client.zip
ca24d3c524815b265ff06e5f092675ce4a745b8f60702416d52528ca526bf8d7  b4c-taxtixlemc2-2.0.0-client-optimized.zip
53986b5eb8327239a04e23ea99d17e38c414fe00fa119fcb3da9579f7c23f5a1  b4c-taxtixlemc2-2.0.0-server.zip
```

The server pack was unpacked into an empty directory, its `eula.txt` accepted as
the pack's README says, and started with `./start-all.sh` only. The optimized
client pack was unpacked into its own empty directory and two clients were
started from **its** `mods/` folder; the jar those clients loaded is
`882c94b01ea6...`, the same digest as the published jar (checked after the run).

Nothing was typed into a server console and no command was sent to a game server
during play. Every match below was started, played and finished through the
in-game screens: Multiplayer, the B4C lobby, the deployment-map card and FIND
MATCH. The only server-side action in the whole session was starting the pack.

## What each directory holds

| Path | Map | Ended by |
| --- | --- | --- |
| `00-boot/` | all four game servers | coordinator `/health`, per-map boot verdicts |
| `random/` | RANDOM card, dealt CHALET | 2-0, both rounds HOSTAGE RESCUED |
| `chalet/` | CHALET chosen on the card | 2-0, both rounds HOSTAGE RESCUED |
| `mall/` | FRUTIGER AERO MALL chosen | 2-0, both rounds HOSTAGE RESCUED |
| `spawn/` | FRUTIGER AERO SPAWN chosen | 2-0, both rounds HOSTAGE RESCUED |
| `yacht/` | GTA 5 GALAXY SUPER YACHT chosen | 2-0, both rounds HOSTAGE RESCUED |
| `queue/` | lobby | both waiting labels, live |

Each map directory has:

- `match.log` – the ticket seat lines (`Seat <player>: ticket team X -> RoundController X`),
  the hostage `found` / `picked up` / `rescued` lines, every round end and the
  match end, sliced to that match only;
- `hud.png` – the live objective HUD while the hostage is carried;
- `round-end.png` – the round-end screen, captured the second the rescue landed;
- `celebration.png` – the match-end VICTORY screen;
- `chooser.png` – that map on the deployment-map card, with its `READY` label;
- `assets-checked.txt` – the digest check of the downloaded release files.

## Queue labels

`queue/too-few-players.png`: one player in the queue shows
`WAITING FOR PLAYERS // 1 OF 2`, with `LEAVE QUEUE` and no countdown.

`queue/server-busy.png`: every candidate map occupied shows
`SERVER BUSY // WAITING FOR A FREE SERVER`, again with no countdown. The map was
genuinely reserved by a live match (`/health` listed its match id in `busy`).
This shot was taken with the coordinator started as
`B4C_MIN_PLAYERS=1 ./start-all.sh` so that a single third client could reach the
busy branch; the shipped default is 2 players, and the same branch is covered by
`LobbyStatus`'s unit tests.

`queue/chooser-*.png`: the deployment-map card cycling through RANDOM, CHALET,
YACHT, MALL and SPAWN, each validated map showing `READY`.

## What this does not prove

- The fifth archive (`rus`) has no terrain and is not selectable; four maps are
  the complete rotation.
- Killcam, podium camera angles and TAB-board parity with the reference footage
  are implemented but were not compared frame by frame here.
- Solo play (one player, `B4C_MIN_PLAYERS=1`) was only used for the busy label,
  not played end to end.
