# Test plan and results

## Shipped build

`b4c-taxtixlemc2 2.0.0`, jar digest
`266afeb075331f22122a5487253f70da15e6f99c993a108df2867d9fba377bd0`.

`./gradlew test` runs 58 tests with 0 failures. They cover the queue ticket and
seat path, bot-fill plan, map deal, round-end card layout and fade window,
podium packet and row camera choice/fallback, and the client HUD state.

```
266afeb075331f22122a5487253f70da15e6f99c993a108df2867d9fba377bd0  b4c-taxtixlemc2-2.0.0.jar
5e4aa17ded44ea9bdfe074bc82db882362cea0d1f9c6dbded5285bc6f95b0df3  b4c-taxtixlemc2-2.0.0-client.zip
53e0e226aa92327ef1c1819cd0447ecf5a44e2956759603abaf40147b428f059  b4c-taxtixlemc2-2.0.0-client-optimized.zip
2020a67579bff215478f8933de2a1e9beee573bdc6c2b550063f65c7c1c98141  b4c-taxtixlemc2-2.0.0-server.zip
```

## Native replay on this digest

Two fresh optimized clients were started on separate displays. Every step was
the ordinary UI: title screen, Multiplayer, `127.0.0.1:25566`, B4C Lobby,
CHALET card and FIND MATCH. Nothing was sent to the server and no command,
teleport, RPC or admin action produced a seat, a rescue or a score.

| Card | Match | Result | Evidence |
|---|---|---|---|
| CHALET chooser | `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a` session | CHALET selected, five maps + RANDOM READY | `evidence/2.0.0/chalet/01-chooser.png` |
| CHALET intro | `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a` | clean `MAP_INTRO` operation brief | `evidence/2.0.0/chalet/02-intro.png` |
| CHALET live HUD | `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a` | live round with hand, hotbar, crosshair, timer and objective | `evidence/2.0.0/chalet/03-hud.png` |
| CHALET round end | `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a` | `ROUND WON / Hostage Rescued / 1-0`, full-frame cover | `evidence/2.0.0/chalet/04-round-end.png` |
| CHALET celebration | `07b435bd-b9e1-4ad0-8f40-6f73f1cc180a` | six winners in one row, side camera, no wall or ceiling | `evidence/2.0.0/chalet/05-celebration.png` |

The CHALET session finished **2-0 to `HOSTAGE RESCUED`**, never by the timer:
`07b435bd` at 19:28:30. The full server log is
`evidence/2.0.0/chalet/server.log`; the frame timings and digests are in
`evidence/2.0.0/chalet/artifact.txt`.

The celebration frame is not a fully clean podium shot: six winners are on the
server-authored row, but one losing-side bot is still visible behind it and
some winner name tags overlap. The built podium surface is also missing on this
map. Those are known presentation gaps, not hidden by the evidence.

## Not replayed on this digest

HOUSE, FRUTIGER AERO MALL, FRUTIGER AERO SPAWN, GTA 5 GALAXY SUPER YACHT and a
fresh RANDOM deal boot and are advertised by `/health`, but no 2-0 replay or
card frame is claimed for them on this jar. They are the remaining test gap.
Older evidence under `evidence/archive/` belongs to earlier digests and is not
evidence for this build.

## Resolved in this build

The shipped optimized client pack writes
`.minecraft/config/voicechat/voicechat-client.properties` with
`hide_icons=true`, so the voice status icon is absent from every captured card.
The ROUND_END cover uses `kit.dim` on the whole 1280x720 canvas; the earlier
small top-left panel was a canvas-size bug and is fixed in this jar. The card
title is centred with the real `TextRenderer` through `TacticalUiKit.textWidth`.
The podium camera now takes the server-authored row centre and half-width and
checks both row edges for occlusion, falling back to an overhead pose outside
the geometry.
