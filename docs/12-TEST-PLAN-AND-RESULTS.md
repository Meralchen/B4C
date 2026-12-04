# Test plan and results

## Shipped build

`b4c-taxtixlemc2 2.0.0`, jar digest
`74d61e2e16678f2d24382725abf3e76a22e4f16fec73bfeee32239a4a615797c`.

`./gradlew test` runs 54 tests with 0 failures. This includes the podium orbit,
bot-fill plan, map-deal resolution, round-end title width, packet round-trips and
HUD timing.

```
74d61e2e16678f2d24382725abf3e76a22e4f16fec73bfeee32239a4a615797c  b4c-taxtixlemc2-2.0.0.jar
f95847fd14cb85139b3d3448f2f0dea570be0a8ef35d312f48c53ea7918894c1  b4c-taxtixlemc2-2.0.0-client.zip
6bd5870ecc3ef872fcccedd5b4a4e393b573b41903fdf61ac6510eae87be6008  b4c-taxtixlemc2-2.0.0-client-optimized.zip
56ccccd864f4dff5e73da1f266892d17331c9400a890cb69df70326e44969996  b4c-taxtixlemc2-2.0.0-server.zip
```

## Native replay on this digest

| Card | Match | Result | Evidence |
|---|---|---|---|

No card has a completed 2-0 replay on this digest. The native lobby connected
and queued for CHALET, but the second client never completed login.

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
