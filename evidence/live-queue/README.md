# Live two-player queue check

Both clients ran the modded Fabric 1.20.1 client against the dev server
(`minPlayersToStart = 2`). Alice joined at 23:26:21 and Bob at 23:26:21 from the
real B4C lobby; each client log records its own queue join.

The screenshots are the actual framebuffer of each client after both joined.
Both show `2 / 12` beside Quick Match and `IN QUEUE` in the header:

- `alice-lobby-2-of-12.png`
- `bob-lobby-2-of-12.png`

The server had no validated map for its current level, so the queue correctly
reported `SERVER BUSY`; this check covers the count, not match formation.
