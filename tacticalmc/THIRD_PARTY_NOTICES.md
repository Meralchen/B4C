# Third-party notices

B4C TaxtixleMC nests the library below inside its jar (`META-INF/jars/`).

## Netty codec-http 4.1.82.Final

- Project: Netty — <https://netty.io>
- Module: `io.netty:netty-codec-http:4.1.82.Final`
- Licence: Apache License 2.0 — the full text is shipped as
  `licenses/APACHE-2.0.txt` (also inside the built jar)
- Why it is bundled: the matchmaking coordinator and its client need the
  HTTP/WebSocket codec. Minecraft 1.20.1 already ships the rest of Netty
  4.1.82.Final (`netty-common`, `netty-buffer`, `netty-transport`,
  `netty-codec`, `netty-handler`), so only this module is added.

## Mod jars redistributed in the downloadable packs

The B4C TaxtixleMC jar does **not** embed these. The release archives
(`b4c-taxtixlemc2-<version>-client.zip`, `-client-optimized.zip` and `-server.zip`)
ship them as separate files in `mods/`, unmodified:

- **MrCrayfish's Gun Mod** (`cgm-fabric-1.20.1-1.4.20.jar`) - GPL-3.0. The 1.20.1
  Fabric fork built from
  <https://github.com/FrostLeafKEE/MrCrayfishGunMod-Fabric-1.20.1>; the recipe is
  in `tacticalmc/pack/mods/README.md`. Source for the shipped jar is that repository at
  the commit the fork was built from.
- **Framework** (`framework-0.8.0.jar`) - LGPL-2.1, from
  <https://github.com/MrCrayfish/Framework>.
- **Forge Config API Port** (`forgeconfigapiport-8.0.3.jar`) - MPL-2.0.
- **Fabric API** (`fabric-api-0.92.12+1.20.1.jar`) - Apache-2.0.
- The remaining FPS Craft client mods (Sodium, Iris, Simple Voice Chat, ragdolls,
  Better Combat, Emotecraft and the rest) each carry their own licence in their
  jar metadata; `mods.json` in the original FPS Craft release records it per mod.

B4C TaxtixleMC itself only declares CGM as an optional `suggests` dependency under
the mod id `cgm` and resolves its items through the registry, so the gamemode
runs without any of these jars - it just falls back to vanilla items.
