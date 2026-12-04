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

## The build this evidence was captured on: `aaeb3865…`

```
aaeb386546d12828ae721a07a65e21f4da36be30c547ea5f01bec404249fad88  b4c-taxtixlemc2-2.0.0.jar
8ce3b7a2d193fa49fb05842bfa2465dd5a9a6ebaa715d7376cb2846b05a22f45  b4c-taxtixlemc2-2.0.0-client.zip
860654837209a6a57e388ee647e48f9860a1d990dae57c0f91071940687ed193  b4c-taxtixlemc2-2.0.0-client-optimized.zip
1d5d7a189a4cade6957da7cf89e54c95b4f9542b6c5b2f8e6891fd3bca9b1bb7  b4c-taxtixlemc2-2.0.0-server.zip
91f71a2a12a54147bf092c0fab38d36bf44d6ff54351bde94d3d567b8767280b  SHA256SUMS.txt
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
| `chalet/` | CHALET - READY | `ce6ce6f5-aa5e-4763-b028-be397f4cb30a` | rescued at 06:37:32 and 06:38:19, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `house/` | HOUSE - READY | `db755c31-edb7-47c5-b0d8-697ff9369771` | rescued at 06:42:39 and 06:44:00, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `yacht/` | GTA 5 GALAXY SUPER YACHT - READY | `e0fbfb3f-5cd7-4d52-b279-ab8fe6672197` | rescued at 06:50:05 and 06:50:51, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `mall/` | FRUTIGER AERO MALL - READY | `ced49185-dcaa-4e34-b464-ec2133573972` | rescued at 06:53:21 and 06:53:57, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `spawn/` | FRUTIGER AERO SPAWN - READY | `9e60d63c-8131-40e5-b6a7-f9e6ed755586` | rescued at 06:58:28 and 06:59:05, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |
| `random/` | RANDOM MAP (dealt FRUTIGER AERO SPAWN) - SURPRISE ME | `f296f183-67c3-44d9-bb36-b9065ecf3193` | rescued at 07:00:42 and 07:01:18, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |

No `match.log` contains `TIME EXPIRED` or `TEAM ELIMINATED`; every one names a
match id the server logged and ends after round 2 on `HOSTAGE RESCUED`. In the
mall set PlayerTwo held the attacker seat and was driven on its own display; in
the other five PlayerOne attacked. The attacker was driven with ordinary WASD,
jump and the J interaction only; the routes come from the running worlds' own
arena data (`maps/arenas/`, which ships in the pack and was validated on boot),
and the position after each burst was read from vanilla F3. No server command,
admin call, RPC, teleport or arena edit was used to ease a walk.

## Why the older sets and the banner capture are gone

Earlier evidence directories were captured on superseded digests and several of
their matches ended on the round timer. Keeping them beside a release page that
serves the current build would label old screenshots with a digest they were not
captured on, so they were removed rather than relabelled. `card-window/` was
removed for the same reason: its frames were captured on a superseded build.
Every current `match-end.png` is the end frame of the same 30-tick window, and
`RoundEndCardTest` still pins the 1.5 s fade-in/hold/fade-out timing and the
`MatchPhase.ROUND_END` 140-tick length.
