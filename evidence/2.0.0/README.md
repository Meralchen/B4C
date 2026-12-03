# Evidence: b4c-taxtixlemc2 2.0.0

Every match below was played through the in-game screens only - Multiplayer, the
B4C lobby, the deployment-map card, FIND MATCH and the game itself. Nothing was
typed into a server console and no `/b4c` command was used to start, join or
finish a match. The server pack was unpacked into an empty directory, its
`eula.txt` accepted as the pack README says, and started with `./start-all.sh`.

Every directory names the build it was captured on in `artifact.txt`.

## The build the release page serves: `60ea3fac…`

```
60ea3faca24780a57ad94a0c675868beed2996fa4c9b7fbaaee646cd7a990c13  b4c-taxtixlemc2-2.0.0.jar
b2b644e77a9c3c5323cc65426ea5641281e4722b583c7f8356fb93acd4fbb2d1  b4c-taxtixlemc2-2.0.0-client.zip
d2eb750f4aca0f6ff1689577bbd30d6aeeb7e2ffdbb8c4be636ac81a3e298932  b4c-taxtixlemc2-2.0.0-client-optimized.zip
f709456761a30e611cd4aa5973e5810a00cab58d71a6733436b0cdd3790ed6d6  b4c-taxtixlemc2-2.0.0-server.zip
```

- `final/` - RANDOM dealt Frutiger Aero Spawn, both rounds ran out of clock
  (match `b6a68af4-65e0-4f1f-971b-d4dcc41df2c0`, `0-2 (TIME EXPIRED)`), the
  podium ran 19:16:22-19:16:45, and the client returned to the lobby by itself:
  `lobby-after.png` is that untouched screen (`NOT IN QUEUE`, `FIND MATCH`, no
  colliding mode status and no tutorial toast). `match.log` carries both
  `1 attackers, 1 defenders` seat lines and the podium.

## The explicit deployment-card campaign: `667d97e0…`

`667d97e0` is the build immediately before the LOADOUT seating gate; the shipped
jar differs from it only in that gate and its test. On it every card was chosen
by hand from the strip and dealt the map named on the card:

| Directory | Card | Match | What it shows |
|---|---|---|---|
| `cards-667d97e0/chalet/` | CHALET | `a1ca9f73` | chooser READY, live HUD, 0-2, lobby after |
| `cards-667d97e0/yacht/` | GTA 5 GALAXY SUPER YACHT | `2845c005` | chooser READY, hostage-carried HUD with the extraction 20 m away, 0-2 |
| `cards-667d97e0/mall/` | FRUTIGER AERO MALL | `baa50948` | chooser READY, live HUD, 0-2 |
| `cards-667d97e0/spawn/` | FRUTIGER AERO SPAWN | `76432b94` | chooser READY, the attacker fallen out of the world, 0-2 |
| `cards-667d97e0/random/` | RANDOM | `7ba250a6` | chooser with RANDOM lit; the match was cancelled by the seated gate (`0 attackers, 1 defenders`) |

None of these five ended by rescue; the automated driver could not reach the
hostage on chalet, mall or spawn, and on yacht it carried the hostage without
finding the extraction pad. They prove the card, the deal, the seat lines, the
podium and the return to the lobby, not the rescue.

## Rescue runs on earlier builds

- `legacy-d1e4fcf6/` - the rescue match: RANDOM dealt the yacht, the attacker
  carried the hostage out in both rounds (2-0, match `aa1f5daf`), `hud.png` with
  the hostage on the shoulder, both rescues in the log, the podium and the clean
  lobby. The shipped jar differs from this build only in the LOADOUT gate, the
  lobby row label and toast suppression.
- `legacy-a6240988/` - a timeout match (`58be211d`) with the `DEFEAT 0 - 2`
  podium frame and the same clean lobby.
- `random/` - `ce6f1095`, RANDOM dealt the yacht, match `a9db1055`: rescued,
  timeout, rescued, `2-1 (HOSTAGE RESCUED)` in the decider.
- `legacy-675db994/mall/` - the mall match from the build before the seated
  guard (2-1 in the decider, match `67a43aba`).
- `legacy-7bc76078/` - the complete five-map replay made on that build: RANDOM,
  CHALET, MALL, SPAWN and YACHT, each 2-0 with both rounds `HOSTAGE RESCUED`.
  That build's digest block is in the directory's `README.md`.

## Open

- The explicit CHALET, MALL and SPAWN cards have never been rescued on any
  build; YACHT-explicit rescued only on `7bc76078`.
- The RANDOM run on `667d97e0` was cancelled by the seated gate because one
  dealt player never reached the arena; that is the guard behaving, and it is
  recorded rather than hidden.
