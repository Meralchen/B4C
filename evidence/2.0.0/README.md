# Evidence: b4c-taxtixlemc2 2.0.0

Every match below was played through the in-game screens only: Multiplayer, the
B4C lobby, the deployment-map card, FIND MATCH and the game itself. Nothing was
typed into a server console, and no `/b4c` command, admin call, RPC, teleport or
arena edit was used to start, join, ease or finish a round.

The sessions ran on the files this release uploads. The server pack was unpacked
into an empty directory, `eula.txt` accepted as the pack's README says, and
started with `./start.sh` exactly as shipped (the launcher's 1G per map
default). It brought up the lobby and all five game servers; `/health` listed
all five maps. The optimized client pack's `mods/` (the final jar included) were
unpacked into two fresh client folders; both clients launched on their own X
display (Mesa llvmpipe, no GPU) and joined `127.0.0.1:25566` through Multiplayer,
the B4C Lobby button and the lobby itself, with the mouse.

## The build this evidence was captured on: `20f52f05…`

```
20f52f05eb421fdf311a956830a3b1f88294e23ce471c941f26618329ee3289e  b4c-taxtixlemc2-2.0.0.jar
bb6bb13eb98568e1d00b311092dc7a4c9328ba65e2445c49b542ea9defb3ffd2  b4c-taxtixlemc2-2.0.0-client.zip
fe57c1eab6fa5fcda3b2b702087523a739a4054002f0b491be41887d1f93c19f  b4c-taxtixlemc2-2.0.0-client-optimized.zip
0dbd6ce9b6d2f9e0c6835cc2608241f62cffbfbca5e70561d61640e18a742bd2  b4c-taxtixlemc2-2.0.0-server.zip
```

Every `artifact.txt` below repeats that block with its match id;
`docs/generated/CLAIMS.md` is generated from the same `SHA256SUMS.txt`.

## Five maps plus RANDOM, all won by HOSTAGE RESCUED

Each directory holds the frames that were actually in front of the camera,
plus the log and digest block:

- `chooser.png` — the deployment card selected by hand (the RANDOM set shows
  the RANDOM MAP card and SURPRISE ME label);
- `intro.png` — the map-intro card during `MAP_INTRO`, where the capture caught
  the four-second window;
- `hud.png` — the live objective HUD while the attacker carries the hostage;
- `round-end.png` — the round-won card, where the 1.5-second window was caught;
- `victory.png` and `celebration.png` — the match-end card and the podium;
- `match.log` — the running server's lines for that match id;
- `artifact.txt` — the digest block and match id above.

A frame that missed its window was deleted rather than kept under a name it did
not show. The server logs remain the proof of every rescue and every `2-0`;
the screenshots show the UI that was actually reached.

| Set | Card dealt | Match | Rounds | Match result |
|---|---|---|---|---|
| `chalet/` | CHALET — READY | `af42be37-b898-4901-941e-ee5b2a4d6b3f` | rescued at 13:07:02 and 13:07:39 | `2-0 (HOSTAGE RESCUED)` |
| `house/` | HOUSE — READY | `d3e54149-9494-4e24-8ff0-0be916fa4fde` | rescued at 13:38:14 and 13:39:43 | `2-0 (HOSTAGE RESCUED)` |
| `yacht/` | GTA 5 GALAXY SUPER YACHT — READY | `5dd6f757-dc05-47ec-a8f1-b6baab64b256` | rescued at 13:26:28 and 13:27:06 | `2-0 (HOSTAGE RESCUED)` |
| `mall/` | FRUTIGER AERO MALL — READY | `5267c27b-2d83-4a6f-87f7-40fe501566d1` | rescued at 13:28:49 and 13:29:28 | `2-0 (HOSTAGE RESCUED)` |
| `spawn/` | FRUTIGER AERO SPAWN — READY | `8e0f07fc-a9b5-4693-88e4-4fc830842aa3` | rescued at 13:31:12 and 13:31:56 | `2-0 (HOSTAGE RESCUED)` |
| `random/` | CHALET — READY (recorded session); the separate `chooser.png` shows the RANDOM MAP / SURPRISE ME card | `7b3e9c46-9a58-40f7-b2af-52bad773b984` | rescued at 13:33:32 and 13:34:11 | `2-0 (HOSTAGE RESCUED)` |

No `match.log` contains `TIME EXPIRED` or `TEAM ELIMINATED`; each log names the
match id in this table and ends after two `HOSTAGE RESCUED` rounds. PlayerOne
held the attacker seat in all six sets and PlayerTwo the defender seat. Every
round filled to six a side with **active** player-model bots: the server's
`Bot fill: 5 … (6v6)` line is in the logs, and those bots navigate, fight, take
damage and die (`BotEntity … died` appears in the same logs). They contest the
hostage; they are not inert placeholders. The attacker was driven with ordinary
WASD, jump and the J interaction only; the mouse and the in-game HUD were the
only feedback. The walking routes were learned from the running world's own
arena points (`config/tacticalmc/arenas/`).

## What each frame shows

The retained intro cards are the specified 900×420 card: map name, `HOSTAGE
RESCUE`, the attacker/defender briefing and the round progress during the
four-second `MAP_INTRO`. The HUD frames show the six attacker heads, `0` / timer
/ `0`, the six defender heads, the map name / `HOSTAGE RESCUE` / `ATTACK`
objective card, the health row and the live distance to extraction. The chalet
round-end frame is the `Round Won` card: `Hostage Rescued` and `2 — 0 // Round
2` over the live match. The victory frames are the separate `VICTORY 2 — 0`
match-end cards; the celebration frames open the top and bottom 60 px letterbox
bands for the podium. Where a directory has no intro or round-end image, the
window was missed and no substitute was published.

## Earlier sets

Earlier evidence directories were captured on superseded digests and several of
their matches ended on the round timer. They were removed rather than
relabelled, because a screenshot captioned with a digest it was not captured on
is exactly the kind of evidence this release must not carry.
