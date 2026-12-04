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

## The build the release page serves: `1103c5c2…`

```
1103c5c2691738d10a8a2290339430447af9c04dbc5891f3d3703b47dd762f79  b4c-taxtixlemc2-2.0.0.jar
d90d4f192ab939b6c8328bd70be63746e9dbfa290722d7b92316b26e5671a1b2  b4c-taxtixlemc2-2.0.0-client.zip
e85dc732befbf99788d86b2e223848fd4e767da7e9477c711d76483a4d59ef36  b4c-taxtixlemc2-2.0.0-client-optimized.zip
9f10bc88fa24fcb4235ec0ca9c580e6c0de75b3a8a795dcd054708777e0db955  b4c-taxtixlemc2-2.0.0-server.zip
bb2b34bc24e5abc56f2f0d35a364757a0703b325111e3b29c3a34c9357936793  SHA256SUMS.txt
```

`docs/generated/CLAIMS.md` is generated from `SHA256SUMS.txt`; the block above is
the same numbers. Every `artifact.txt` in the sets below repeats it.

## Four maps plus RANDOM, won by HOSTAGE RESCUED, on this build

Each directory holds `chooser.png` (the card selected by hand, READY or, for the
RANDOM card, its own SURPRISE ME label), `hud-carrying.png` (the live objective
HUD while the attacker carries the hostage), `match-end.png` (the round-end
round-won card with title, reason and scoreline), `match.log` (the running
server's lines for that match id) and `artifact.txt` (the digests above).

| Set | Card dealt | Match | Rounds | Round-end card |
|---|---|---|---|---|
| `chalet/` | CHALET - READY | `0cbbf0a8-d378-4b3e-a8a7-6540b9d423a0` | rescued at 04:33:48 and 04:34:35, `2-0` | `Round Won` / `Hostage Rescued` / `1 — 0   //   Round 1` |
| `mall/` | FRUTIGER AERO MALL - READY | `08e61f05-625f-4929-b86f-eed229ebce2b` | rescued at 04:37:59 and 04:38:40, `2-0` | `Round Won` / `Hostage Rescued` / `1 — 0   //   Round 1` |
| `spawn/` | FRUTIGER AERO SPAWN - READY | `3362536d-9b69-4dbf-ad35-63a5f3bb0dab` | rescued at 04:40:04 and 04:40:52, `2-0` | `Round Won` / `Hostage Rescued` / `1 — 0   //   Round 1` |
| `yacht/` | GTA 5 GALAXY SUPER YACHT - READY | `d09d4aec-9c35-4e07-8c20-accb38d92779` | rescued at 04:35:55 and 04:36:34, `2-0` | `Round Won` / `Hostage Rescued` / `1 — 0   //   Round 1` |
| `random/` | RANDOM MAP (dealt MALL) | `02e4207e-29c7-41cd-8096-7dd2195b9314` | rescued at 04:42:25 and 04:43:09, `2-0` | `Round Won` / `Hostage Rescued` / `2 — 0   //   Round 2` |

### The banner window, captured live

`card-window/` holds one more match, `15e838f3-f1d6-47da-afdf-8caea59d729d` on
CHALET, recorded with 30 frames about 0.3 s apart while the attacker made the
last approach. `fade-in.png` shows the banner partly faded, `held.png` the full
card (`1 — 0   //   Round 1`), `fade-out.png` the banner fading and `gone.png`
the same view one frame later with no banner - the 30-tick window the unit tests
pin, now also seen on screen.

No `match.log` contains `TIME EXPIRED`, and every one names a match id the
server logged. The attacker was driven with ordinary WASD, jump and the J
interaction only; the routes come from the running worlds' own arena data
(`maps/arenas/`, which ships in the pack and was validated on boot), and the
position after each burst was read from vanilla F3. No server command, admin
call, RPC, teleport or arena edit was used to ease a walk.

## Why the older sets are gone

Earlier evidence directories were captured on superseded digests and several of
their matches ended on the round timer. Keeping them beside a release page that
serves the current build would label old screenshots with a digest they were not
captured on, so they were removed rather than relabelled. The five sets above are
the evidence for this release; everything in them ran on the files the release
page serves.
