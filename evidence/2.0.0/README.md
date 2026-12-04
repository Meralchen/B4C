# b4c-taxtixlemc2 2.0.0 native evidence

Frozen jar digest:
`71f1676751f343c3e674a970fe5920910f8e25ebcc86f87ad3c95b8e6b27fec6`.

`./gradlew test` runs **59 tests, 0 failures**, including the consecutive-round bot refill test. The worktree is otherwise clean.

```
71f1676751f343c3e674a970fe5920910f8e25ebcc86f87ad3c95b8e6b27fec6  b4c-taxtixlemc2-2.0.0.jar
211aff8a97535b1988f59e5839bdec5d791511c3872ecb9a9a8040a526e8d3f9  b4c-taxtixlemc2-2.0.0-client.zip
1ca9cafdf4b2df683d4e7382671b8c027a9f02ce2c518c5bac355cd86a8a88ce  b4c-taxtixlemc2-2.0.0-client-optimized.zip
c74dc425a06a93c55cb59e3a76fbeddedc1fde15d9c356821c6a1904dfd97b73  b4c-taxtixlemc2-2.0.0-server.zip
```

## CHALET, replayed on this digest

Two freshly unpacked optimized clients on separate displays used only the
ordinary UI: title screen, Multiplayer, `127.0.0.1:25566`, B4C Lobby, the CHALET
deployment card and FIND MATCH. No server command, RPC, admin action or
teleport produced a seat, rescue or score. The server was started from the
freshly unpacked server pack with its shipped `start.sh`.

Match `0e1478bf-7b28-438e-bbf1-661343b259ef` finished **2-0 to
`HOSTAGE RESCUED`**, never by the timer. The full server log is
[`chalet/server.log`](chalet/server.log).

| Frame | State |
|---|---|
| [`01-chooser.png`](chalet/01-chooser.png) | B4C Lobby, CHALET selected, five deployments plus RANDOM READY |
| [`03-hud.png`](chalet/03-hud.png) | live CHALET round: timer, team strip, extraction marker, crosshair, weapon and hotbar |
| [`05-celebration.png`](chalet/05-celebration.png) | six winners on the generated quartz stage, no losing-side body, readable separated name tags |

The intro card and a live round-end frame were not captured inside their short
windows in this run, so those two image files are deliberately absent. The
server log still records the `MAP_INTRO` and `ROUND_END` phases and both
rescues.

The fixed celebration is visible in `05-celebration.png`: the six winning seats
stand on the one-block quartz stage, the losing bots are gone, and the camera
frames the whole row. The stage, row and seat/respawn/discard path are produced
by the same code used by the live fill.

## Not replayed on this digest

HOUSE, FRUTIGER AERO MALL, FRUTIGER AERO SPAWN, GTA 5 GALAXY SUPER YACHT and a
fresh RANDOM deal boot and are advertised by `/health`, but no 2-0 card set is
claimed for them. During this run a HOUSE session was reached but the route did
not reach the hostage, and later sessions cancelled with one side unseated
(`9849dbdb`, `both sides must be seated to start`). No frame or match id is
invented for those maps.

Older archived captures belong to earlier digests and are not evidence for this
jar.
