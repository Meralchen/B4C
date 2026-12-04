# Test plan and results

## Shipped build

`b4c-taxtixlemc2 2.0.0`, jar digest
`71f1676751f343c3e674a970fe5920910f8e25ebcc86f87ad3c95b8e6b27fec6`.

`./gradlew test` runs 59 tests with 0 failures. They cover the queue ticket and
seat path, bot-fill plan, map deal, round-end card layout and fade window,
podium packet and row camera choice/fallback, and the client HUD state.

```
71f1676751f343c3e674a970fe5920910f8e25ebcc86f87ad3c95b8e6b27fec6  b4c-taxtixlemc2-2.0.0.jar
211aff8a97535b1988f59e5839bdec5d791511c3872ecb9a9a8040a526e8d3f9  b4c-taxtixlemc2-2.0.0-client.zip
1ca9cafdf4b2df683d4e7382671b8c027a9f02ce2c518c5bac355cd86a8a88ce  b4c-taxtixlemc2-2.0.0-client-optimized.zip
c74dc425a06a93c55cb59e3a76fbeddedc1fde15d9c356821c6a1904dfd97b73  b4c-taxtixlemc2-2.0.0-server.zip
```

## Native replay on this digest

Two freshly unpacked optimized clients were started on separate displays. Every
step was the ordinary UI: title screen, Multiplayer, `127.0.0.1:25566`, B4C
Lobby, the CHALET deployment card and FIND MATCH. Nothing was sent to the server
and no command, teleport, RPC or admin action produced a seat, a rescue or a
score.

| Frame | Match | Result | Evidence |
|---|---|---|---|
| CHALET chooser | `0e1478bf-7b28-438e-bbf1-661343b259ef` session | CHALET selected, five maps + RANDOM READY | `evidence/2.0.0/chalet/01-chooser.png` |
| CHALET live HUD | `0e1478bf-7b28-438e-bbf1-661343b259ef` | live round with hand, hotbar, crosshair, timer and objective | `evidence/2.0.0/chalet/03-hud.png` |
| CHALET celebration | `0e1478bf-7b28-438e-bbf1-661343b259ef` | six winners on the quartz stage, no losing-side body | `evidence/2.0.0/chalet/05-celebration.png` |

The session finished **2-0 to `HOSTAGE RESCUED`** on
`0e1478bf-7b28-438e-bbf1-661343b259ef` at 19:58:12; the full server log is
`evidence/2.0.0/chalet/server.log`. The intro card and a live round-end frame
were not captured inside their short windows in this run, so no image is
claimed for them. A later CHALET attempt (`9849dbdb`) formed with only
PlayerOne seated and cancelled with `both sides must be seated to start`.

The celebration is now the fixed path: the losing bots are discarded before the
camera opens, the six winners stand on a generated one-block quartz stage, and
the row is wide enough that the name tags do not overlap. The frame visibly has
six winners and no seventh body.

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
