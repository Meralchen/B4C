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
cc1cab0fc988705d56c8a995aca6c19d8e036a3ab2de5e6e8e3b456c2c298e70  b4c-taxtixlemc2-2.0.0.jar
d3a4cd438933f5743cce18baf2137f571dbd537c88e34832241a52f933982038  b4c-taxtixlemc2-2.0.0-client.zip
a569cefa9272ee80c2302092cb417cd3aa3c4941a199ad42c57ffc9782c3f074  b4c-taxtixlemc2-2.0.0-client-optimized.zip
3646856326b96f29e6c9a8e721b29c523a52d354ffff628b820158ffe609172d  b4c-taxtixlemc2-2.0.0-server.zip
9ab16c4701b4e8e50034d371a9123aa998a1d6ea8ad8afa2a3659b64248196ca  SHA256SUMS.txt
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
| `chalet/` | CHALET - READY | `f3b2989f-6ca3-48f4-a534-5f55fb256d42` | rescued at 04:11:54 and 04:12:33, `2-0` | `Round Won` / `Hostage Rescued` / `1 — 0   //   Round 1` |
| `mall/` | FRUTIGER AERO MALL - READY | `c74b849b-8004-420a-8111-9f4b766f6e5a` | rescued at 04:07:01 and 04:08:02, `2-0` | `Round Won` / `Hostage Rescued` / `1 — 0   //   Round 1` |
| `spawn/` | FRUTIGER AERO SPAWN - READY | `689b436a-3282-4dcc-b8b0-04dcd4e655c6` | rescued at 04:09:39 and 04:10:20, `2-0` | `Round Won` / `Hostage Rescued` / `1 — 0   //   Round 1` |
| `yacht/` | GTA 5 GALAXY SUPER YACHT - READY | `a685cdfd-bd09-4e7d-9d99-4d94ea3bc4c8` | rescued at 04:03:54 and 04:04:58, `2-0` | `Round Won` / `Hostage Rescued` / `1 — 0   //   Round 1` |
| `random/` | RANDOM MAP (dealt MALL) | `0d68073b-b8d6-40fe-9e8e-a354f08a09b5` | rescued at 04:14:16 and 04:14:58, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |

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
