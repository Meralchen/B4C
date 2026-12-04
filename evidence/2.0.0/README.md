# Evidence: b4c-taxtixlemc2 2.0.0

Every match below was played through the in-game screens only: Multiplayer, the
B4C lobby, the deployment-map card, FIND MATCH and the game itself. Nothing was
typed into a server console and no `/b4c` command was used to start, join or
finish a match.

The sessions ran on the files this release uploads. The server pack was unpacked
into an empty directory, `eula.txt` accepted as the pack's README says, and
started with `MEM=1000M bash start-all.sh` exactly as shipped; it served all five
arena ports and `/health` listed all five maps. The optimized client pack's
`mods/` (the final jar included) were installed into two client folders; both
clients launched on their own X display (Mesa llvmpipe, no GPU) and joined
`127.0.0.1:25566` through Multiplayer, the B4C Lobby button and the lobby itself,
with the mouse.

## The build this evidence was captured on: `e8c18ec3…`

```
e8c18ec3c5f330f8d0a63d6c6011f9ebf4b17987fe5764094e206fcf31421617  b4c-taxtixlemc2-2.0.0.jar
be89c952fdd38180abf47271624599f3bfaedba322c6dba4433221b4bfad0858  b4c-taxtixlemc2-2.0.0-client.zip
316bec8513eca3585819a5b3bbc2e3044738f1c2bce49e69d0bf7721ac2f8b7d  b4c-taxtixlemc2-2.0.0-client-optimized.zip
099b330cd865de310d380cd4780fc1b82003a17c48c7bd5bca22c9fb9f698881  b4c-taxtixlemc2-2.0.0-server.zip
8ec31d51fe3bf3d3c94504174d2679fb6ffbf688b9d7f35ea6600cfe2e3c6b27  SHA256SUMS.txt
```

`docs/generated/CLAIMS.md` is generated from `SHA256SUMS.txt`; the block above is
the same numbers. Every `artifact.txt` in the sets below repeats it.

## Five maps plus RANDOM, won by HOSTAGE RESCUED, on this build

Each directory holds `chooser.png` (the card selected by hand with its READY or,
for the RANDOM card, SURPRISE ME label), `hud-carrying.png` (the live objective
HUD while the attacker carries the hostage), `match-end.png` (the round-end
round-won card with title, reason and scoreline), `match.log` (the running
server's lines for that match id) and `artifact.txt` (the digests above).

| Set | Card dealt | Match | Rounds | Round-end card |
|---|---|---|---|---|
| `chalet/` | CHALET - READY | `150bed23-b7f8-4257-8bee-e3b993dc8a00` | rescued at 08:47:42 and 08:48:23, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `house/` | HOUSE - READY | `68cd6bfb-7435-47a6-ae5a-a018686b2aae` | rescued at 08:36:02 and 08:37:16, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `yacht/` | GTA 5 GALAXY SUPER YACHT - READY | `6823dd3d-1627-42cb-8328-79fd3b5f03dc` | rescued at 08:38:49 and 08:39:28, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `mall/` | FRUTIGER AERO MALL - READY | `b34aa277-6e7f-4cfb-a3be-acd341107d48` | rescued at 08:41:12 and 08:41:55, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `spawn/` | FRUTIGER AERO SPAWN - READY | `0fec47bf-ae89-4b58-8fbe-14454c3ffd5a` | rescued at 08:43:24 and 08:44:07, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `random/` | RANDOM MAP (dealt GTA 5 GALAXY SUPER YACHT) - SURPRISE ME | `cb12c159-5630-4331-9c75-782f2be7a2d0` | rescued at 08:45:35 and 08:46:13, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |

No `match.log` contains `TIME EXPIRED` or `TEAM ELIMINATED`; every one names a
match id the server logged and ends after round 2 on `HOSTAGE RESCUED`. PlayerOne held the attacker seat in all six sets and PlayerTwo the defender
seat. The attacker was driven with ordinary WASD, jump and the J interaction
only; the routes come from the running worlds' own arena data (`maps/arenas/`,
which ships in the pack and was validated on boot). No server command, admin
call, RPC, teleport or arena edit was used to ease a walk.

## Why the older sets and the banner capture are gone

Earlier evidence directories were captured on superseded digests and several of
their matches ended on the round timer. Keeping them beside a release page that
serves the current build would label old screenshots with a digest they were not
captured on, so they were removed rather than relabelled. `card-window/` was
removed for the same reason: its frames were captured on a superseded build.
Every current `match-end.png` is the end frame of the same 30-tick window, and
`RoundEndCardTest` still pins the 1.5 s fade-in/hold/fade-out timing and the
`MatchPhase.ROUND_END` 140-tick length.
