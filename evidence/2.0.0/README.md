# Evidence: b4c-taxtixlemc2 2.0.0 (266afeb0 build)

Frozen build: `266afeb075331f22122a5487253f70da15e6f99c993a108df2867d9fba377bd0`.

This build was tested with two fresh optimized clients through the ordinary UI
only: title screen, Multiplayer, `127.0.0.1:25566`, B4C Lobby, CHALET card,
FIND MATCH. No command was sent to the server and no RPC, teleport or admin
action was used to start, seat, rescue or finish a match.

The CHALET session finished **2-0 to `HOSTAGE RESCUED`**
(`07b435bd-b9e1-4ad0-8f40-6f73f1cc180a`). The full server log is
[`chalet/server.log`](chalet/server.log).

```
266afeb075331f22122a5487253f70da15e6f99c993a108df2867d9fba377bd0  b4c-taxtixlemc2-2.0.0.jar
5e4aa17ded44ea9bdfe074bc82db882362cea0d1f9c6dbded5285bc6f95b0df3  b4c-taxtixlemc2-2.0.0-client.zip
53e0e226aa92327ef1c1819cd0447ecf5a44e2956759603abaf40147b428f059  b4c-taxtixlemc2-2.0.0-client-optimized.zip
2020a67579bff215478f8933de2a1e9beee573bdc6c2b550063f65c7c1c98141  b4c-taxtixlemc2-2.0.0-server.zip
```

## CHALET card frames

| Frame | Match id | What it proves |
|---|---|---|
| [`01-chooser.png`](chalet/01-chooser.png) | `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a` session | B4C Lobby, CHALET selected, five maps plus RANDOM READY |
| [`02-intro.png`](chalet/02-intro.png) | `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a` | `MAP_INTRO` operation brief, no hand, hotbar, hearts or voice icon |
| [`03-hud.png`](chalet/03-hud.png) | `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a` | live round: timer, team strip, extraction marker, crosshair, weapon and hotbar |
| [`04-round-end.png`](chalet/04-round-end.png) | `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a` | `ROUND WON / Hostage Rescued / 1-0`, full-frame opaque cover, no HUD |
| [`05-celebration.png`](chalet/05-celebration.png) | `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a` | six winners in one row, side camera, safe chalet pose, no wall or ceiling |

The intro frame was captured during `MAP_INTRO`. The round-end and celebration
frames came from the same match, `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a`; the
celebration was captured six seconds into `CELEBRATION`. The detailed artifact
is [`chalet/artifact.txt`](chalet/artifact.txt).

The celebration frame is not a clean built-podium shot: six winners are on the
server-authored row, but one losing-side bot is still visible in the background
and some winner name tags overlap. This is the remaining presentation gap.

## Scope, stated exactly

HOUSE, FRUTIGER AERO MALL, FRUTIGER AERO SPAWN, GTA 5 GALAXY SUPER YACHT and a
fresh RANDOM deal were **not replayed to 2-0 on this digest**. They boot and are
advertised by `/health` (all five are in
[`chalet/server.log`](chalet/server.log)), but no frame or match id is claimed
for them here. Older archived frames are not evidence for this jar.
