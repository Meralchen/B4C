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

## The build this evidence was captured on: `bfb619b3…`

```
bfb619b38ca9c2d320e370310e9bd41436ad1b4558de14c46df34773169b8d41  b4c-taxtixlemc2-2.0.0.jar
3e48b2a3979adb8c4934bf0fa8d4ff557081505c3249f9e6b2b7d71772cee124  b4c-taxtixlemc2-2.0.0-client.zip
c54a0a4c9c411464e47ddcc2597326203d8f17e2e28ffc1d45140b53bd46e374  b4c-taxtixlemc2-2.0.0-client-optimized.zip
f90e4a6d6b42accf4f03f75068aa5aeae88437a678e10eb6820f4352057826f4  b4c-taxtixlemc2-2.0.0-server.zip
f6c3bcf4a116f8363dcd83bef757cd824fe699b631774803882d34eb28075695  SHA256SUMS.txt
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
| `chalet/` | CHALET - READY | `a2d2d103-7269-4afc-8137-00d086b1e8b1` | rescued at 09:42:47 and 09:43:36, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `house/` | HOUSE - READY | `71512441-37e1-4b99-861c-25c8fee7ffb5` | rescued at 09:49:09 and 09:50:17, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `yacht/` | GALAXY SUPER YACHT - READY | `cd87d3f4-910f-4f71-8fc3-79fbd86aaac6` | rescued at 10:44:30 and 10:45:26, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `mall/` | FRUTIGER AERO MALL - READY | `05497d84-4df2-46d5-98ba-51d68424b1ca` | rescued at 09:52:02 and 09:52:51, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `spawn/` | FRUTIGER AERO SPAWN - READY | `f44e6a78-06b1-4ba4-953f-3291740cc528` | rescued at 10:26:40 and 10:27:42, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `random/` | RANDOM MAP (dealt MALL) - SURPRISE ME | `1e644449-86a7-4af6-b170-5aac6d179601` | rescued at 10:41:24 and 10:42:19, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |

No `match.log` contains `TIME EXPIRED` or `TEAM ELIMINATED`; every one names a
match id the server logged and ends after round 2 on `HOSTAGE RESCUED`. PlayerOne
held the attacker seat in all six sets and PlayerTwo the defender seat. Every
round filled to six a side with passive server-side bot squadmates, so the HUD
shows six faces per team; the bots hold spawn and never shoot or carry. The
attacker was driven with ordinary WASD, jump and the J interaction only; the
routes come from the running worlds' own arena data (`maps/arenas/`, which ships
in the pack and was validated on boot). No server command, admin call, RPC,
teleport or arena edit was used to ease a walk.

## Why the older sets and the banner capture are gone

Earlier evidence directories were captured on superseded digests and several of
their matches ended on the round timer. Keeping them beside a release page that
serves the current build would label old screenshots with a digest they were not
captured on, so they were removed rather than relabelled. `card-window/` was
removed for the same reason: its frames were captured on a superseded build.
Every current `match-end.png` is the end frame of the same 30-tick window, and
`RoundEndCardTest` still pins the 1.5 s fade-in/hold/fade-out timing and the
`MatchPhase.ROUND_END` 140-tick length.
