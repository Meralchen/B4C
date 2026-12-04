# Evidence: b4c-taxtixlemc2 2.0.0

Every match below was played through the in-game screens only: Multiplayer, the
B4C lobby, the deployment-map card, FIND MATCH and the game itself. Nothing was
typed into a server console and no `/b4c` command was used to start, join or
finish a match.

The sessions ran on the assets the release page serves. The server pack was
downloaded from the release, its digest checked with `sha256sum`, unpacked into
an empty directory, `eula.txt` accepted as the pack's README says, and started
with `MEM=1500M bash start-all.sh` exactly as shipped. The optimized client pack
was downloaded from the same release, its digest checked, and its `mods/`
installed into two empty client folders; both clients launched on their own X
display (Mesa llvmpipe, no GPU) and joined `127.0.0.1:25566` through
Multiplayer, the B4C Lobby button and the lobby itself, with the mouse.

## The build the release page serves: `b3bd7e8b…`

```
b3bd7e8b291bebf2c82291185cb520f6a64119ef4bdf4c45dc28c3401055f776  b4c-taxtixlemc2-2.0.0.jar
ef6204d45a87a352a3c1e6b10caeb177487ededfda5f1a2ca51dfda7a2a2aaa5  b4c-taxtixlemc2-2.0.0-client.zip
9ef3a6011206c488287f12909ff5a12b1d4937f02f4bb192c7e6438c5848ddbc  b4c-taxtixlemc2-2.0.0-client-optimized.zip
31ba6d80bba658d2ea07b44a7bd812c61da7c8b0bf7e7a522e4ebfb24a64fa08  b4c-taxtixlemc2-2.0.0-server.zip
1349097c8f8875566183cb4d5f45b552df0dfef094faf774f538f8c0fa86f055  SHA256SUMS.txt
```

`docs/generated/CLAIMS.md` is generated from `SHA256SUMS.txt`; the block above is
the same numbers. Every `artifact.txt` in the five sets repeats it.

## Five maps, won by HOSTAGE RESCUED, on this build

Each directory holds `chooser.png` (the card selected by hand, READY or, for the
RANDOM card, its own SURPRISE ME label), `hud-carrying.png` (the live objective
HUD while the attacker carries the hostage), `match-end.png` (the round-end
round-won card with title, reason and scoreline), `match.log` (the running
server's lines for that match id) and `artifact.txt` (the digests above).

| Set | Card dealt | Match | Rounds | Round-end card |
|---|---|---|---|---|
| `chalet/` | CHALET - READY | `f66fd490-2bc2-4602-b663-315d0b069565` | rescued at 02:54:31 and 02:55:10, `2-0` | `ROUND WON` / `HOSTAGE RESCUED` / `2 - 0` / `ROUND 2` |
| `mall/` | FRUTIGER AERO MALL - READY | `6498b329-3438-48b7-a202-7ee8846bec8a` | rescued at 02:49:33 and 02:50:10, `2-0` | `ROUND WON` / `HOSTAGE RESCUED` / `2 - 0` / `ROUND 2` |
| `spawn/` | FRUTIGER AERO SPAWN - READY | `8b0c1e7e-7919-48d2-abfe-1f7ae39dd48e` | rescued at 02:04:26 and 02:05:28, `2-0` | `ROUND WON` / `HOSTAGE RESCUED` / `1 - 0` / `ROUND 1` |
| `yacht/` | GTA 5 GALAXY SUPER YACHT - READY | `4bb818c0-b801-4cfb-bc2b-f1cec780414b` | rescued at 02:01:11 and 02:01:45, `2-0` | `ROUND WON` / `HOSTAGE RESCUED` / `1 - 0` / `ROUND 1` |
| `random/` | RANDOM MAP (dealt CHALET) | `867c508e-de80-4468-949f-e07a5a89330b` | rescued at 02:58:22 and 02:58:56, `2-0` | `ROUND WON` / `HOSTAGE RESCUED` / `2 - 0` / `ROUND 2` |

No `match.log` contains `TIME EXPIRED`, and every one names a match id the
server logged. The attacker was driven with ordinary WASD, jump and the J
interaction only; the routes come from the running worlds' own arena data
(`maps/arenas/`, which ships in the pack and was validated on boot), and the
position after each burst was read from vanilla F3. No server command, admin
call, RPC, teleport or arena edit was used to ease a walk.

## Why the older sets are gone

Earlier evidence directories were captured on superseded digests (`46645c14`,
`58bd223c`, `b2460b9a`, `dc6ad399`, `667d97e0`) and several of their matches ended
on the round timer. Keeping them beside a release page that serves `b3bd7e8b…`
would label old screenshots with a digest they were not captured on, so they were
removed rather than relabelled. The five sets above are the evidence for this
release; everything in them ran on the files the release page serves.
