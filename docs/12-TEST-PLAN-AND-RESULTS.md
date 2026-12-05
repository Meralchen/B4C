# Test plan and results

## Shipped build

`b4c-taxtixlemc2 2.0.0`, jar digest
`a68994cf7eb6e79a61df7dd254639d0e00c8c83436aa4f257671cdff099c032c`.

`./gradlew test` runs 72 tests with 0 failures. They cover the queue ticket and
seat path, bot-fill plan, map deal, round-end card layout and fade window,
podium packet and row camera choice/fallback, and the client HUD state.

```
a68994cf7eb6e79a61df7dd254639d0e00c8c83436aa4f257671cdff099c032c  b4c-taxtixlemc2-2.0.0.jar
57cab9f25aa8914fe9f760c516be45ea23cefa5962edb03363fde576680d0d3c  b4c-taxtixlemc2-2.0.0-client.zip
6c881e1211c35580ac9fc8448e59ba82a260c819b9658255d4e1ef6faed7901d  b4c-taxtixlemc2-2.0.0-client-optimized.zip
e5918dfa3f02464ef360d583faef97de21f08a57fe8fae40fade66d1e4e86799  b4c-taxtixlemc2-2.0.0-server.zip
```

## Native replay on this digest

Two freshly unpacked optimized clients were started on separate displays. Every
step was the ordinary UI: title screen, Multiplayer, `127.0.0.1:25566`, B4C
Lobby, the CHALET deployment card and FIND MATCH. Nothing was sent to the server
and no command, teleport, RPC or admin action produced a seat, a rescue or a
score.

| Frame | Match | Result | Evidence |
|---|---|---|---|
| CHALET chooser | `b8b1dd14-0a19-47a5-97b8-6a3abbfab339` | CHALET selected, five maps + RANDOM READY | `evidence/2.0.0/chalet/01-chooser.png` |
| CHALET intro | `6c18e49a-9cbd-42bf-a19a-585f26885f44` | operation brief, MAP INTRO 1/4 | `evidence/2.0.0/chalet/02-intro.png` |
| CHALET live HUD | `b8b1dd14-0a19-47a5-97b8-6a3abbfab339` | live round with hand, hotbar, crosshair, timer and objective | `evidence/2.0.0/chalet/03-hud.png` |
| CHALET round-end | `b8b1dd14-0a19-47a5-97b8-6a3abbfab339` | full-frame ROUND WON / Hostage Rescued, 1-0 | `evidence/2.0.0/chalet/04-round-end.png` |
| CHALET celebration | `b8b1dd14-0a19-47a5-97b8-6a3abbfab339` | six winners visible, no losing body, six names in the bottom band; the two left seats stand on the adjoining snow shelf rather than the quartz slab | `evidence/2.0.0/chalet/05-celebration.png` |

Session `b8b1dd14-0a19-47a5-97b8-6a3abbfab339` finished **2-0 to
`HOSTAGE RESCUED`** at 21:12:28; the full server log is
`evidence/2.0.0/chalet/server.log`. The 4 s intro window closed before the
first capture finished, so `02-intro.png` is from the immediately following
CHALET session `6c18e49a-9cbd-42bf-a19a-585f26885f44`; no frame is relabelled.
Both sessions seated both clients. A one-sided queue on an earlier digest
(`9849dbdb`) is closed by the deferred-start gate in this jar.

The celebration is now the fixed path: the losing bots are discarded before the
camera opens, the six names are drawn in the bottom band because world tags
occlude each other on a six-wide row, and the frame visibly has six winners and
no seventh body. On CHALET the two left seats still stand on the adjoining snow
shelf rather than the generated quartz slab; the stage footprint test passes but
the built terrain does not visually cover those two seats. This is a known
defect, not a claim of a finished podium.

## Not replayed on this digest

HOUSE, FRUTIGER AERO MALL, FRUTIGER AERO SPAWN, GTA 5 GALAXY SUPER YACHT and a
fresh RANDOM deal boot and are advertised by `/health`, but no 2-0 replay or
card frame is claimed for them on this jar. They are the remaining test gap.
Older captures were removed from the repository; only the CHALET set above is
native evidence for this build.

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
