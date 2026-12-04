# b4c-taxtixlemc2 2.0.0 native evidence

Frozen jar digest:
`a68994cf7eb6e79a61df7dd254639d0e00c8c83436aa4f257671cdff099c032c`.

`./gradlew test` runs **64 tests, 0 failures**, including the consecutive-round bot refill test. The five CHALET frames below are the only card claimed for this digest.

```
a68994cf7eb6e79a61df7dd254639d0e00c8c83436aa4f257671cdff099c032c  b4c-taxtixlemc2-2.0.0.jar
57cab9f25aa8914fe9f760c516be45ea23cefa5962edb03363fde576680d0d3c  b4c-taxtixlemc2-2.0.0-client.zip
6c881e1211c35580ac9fc8448e59ba82a260c819b9658255d4e1ef6faed7901d  b4c-taxtixlemc2-2.0.0-client-optimized.zip
aba954ea17972c50ce9c6ddc71ef692bccd5e4bf17bf200c09b563b010491f4f  b4c-taxtixlemc2-2.0.0-server.zip
```

## CHALET, replayed on this digest

Two freshly unpacked optimized clients on separate displays used only the
ordinary UI: title screen, Multiplayer, `127.0.0.1:25566`, B4C Lobby, the CHALET
deployment card and FIND MATCH. No server command, RPC, admin action or
teleport produced a seat, rescue or score. The server was started from the
freshly unpacked server pack with its shipped `start.sh`.

Session `b8b1dd14-0a19-47a5-97b8-6a3abbfab339` finished **2-0 to
`HOSTAGE RESCUED`**, never by the timer. The intro frame comes from the next
CHALET session, `6c18e49a-9cbd-42bf-a19a-585f26885f44`, because the first
session's 4 s intro window closed before the capture finished. The full server log is
[`chalet/server.log`](chalet/server.log).

| Frame | State |
|---|---|
| [`01-chooser.png`](chalet/01-chooser.png) | B4C Lobby, CHALET selected, five deployments plus RANDOM READY |
| [`02-intro.png`](chalet/02-intro.png) | CHALET operation brief, session 6c18e49a |
| [`03-hud.png`](chalet/03-hud.png) | live CHALET round: timer, team strip, extraction marker, crosshair, weapon and hotbar |
| [`04-round-end.png`](chalet/04-round-end.png) | full-frame ROUND WON / Hostage Rescued card, 1-0 |
| [`05-celebration.png`](chalet/05-celebration.png) | six winners visible, no losing body, six readable names in the bottom band; two left seats stand on the adjoining snow shelf |

The celebration is visible in `05-celebration.png`: six winners are in frame,
the losing bots are gone, and the six names are readable. The two left seats
stand on the adjoining snow shelf rather than the quartz slab; the stage
footprint test passes but the built terrain does not visually cover those
seats. That geometry gap is recorded, not claimed as finished.

## Not replayed on this digest

HOUSE, FRUTIGER AERO MALL, FRUTIGER AERO SPAWN, GTA 5 GALAXY SUPER YACHT and a
fresh RANDOM deal boot and are advertised by `/health`, but no 2-0 card set is
claimed for them. On this digest CHALET is the only card replayed end to end. No frame or match
id is invented for HOUSE, MALL, SPAWN, YACHT or RANDOM.

Older archived captures belong to earlier digests and are not evidence for this
jar.
