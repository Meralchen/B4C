# Test plan and results

## Shipped build

`b4c-taxtixlemc2 2.0.0`, jar digest
`d218bcd1eb02b69e3994a0600dd0087febe107b0410069513ff5e2595ce4bfe0`.

`./gradlew test` runs 54 tests with 0 failures. This includes the podium orbit,
bot-fill plan, map-deal resolution, round-end title width, packet round-trips and
HUD timing.

## Native replay on this digest

| Card | Match | Result | Evidence |
|---|---|---|---|
| CHALET | `46f40577-6e21-469d-a6e6-fcd7aad95bdb` | 2–0, both `HOSTAGE RESCUED` | `evidence/2.0.0/chalet/` |

The CHALET set has a pre-queue chooser, the map-intro card, the carrying
objective HUD, the Round Won card and the third-person celebration. The match
log records both rescues and no timer or elimination end.

## Not yet replayed

HOUSE, GTA 5 GALAXY SUPER YACHT, FRUTIGER AERO MALL, FRUTIGER AERO SPAWN and a
fresh RANDOM deal have no frames or logs on this digest. The YACHT celebration
camera was occluded by the map interior; the HOUSE route did not finish its
second rescue. Older evidence is archived under `evidence/archive/` and is not
evidence for this jar.

## Open contracts

The three named contract tests are not yet direct path tests: the fill test
exercises `BotRoster.plan`, the random test exercises `MapDeal`, and the title
test uses a conservative glyph metric rather than the shipped font renderer.
The intro still shows the voice-chat status icon, and ROUND_END still leaves the
first-person hand/hotbar visible. These are tracked as the next code pass.
