# Third-party notices

Tactical MC nests the library below inside its jar (`META-INF/jars/`).

## Netty codec-http 4.1.82.Final

- Project: Netty — <https://netty.io>
- Module: `io.netty:netty-codec-http:4.1.82.Final`
- Licence: Apache License 2.0 — the full text is shipped as
  `licenses/APACHE-2.0.txt` (also inside the built jar)
- Why it is bundled: the matchmaking coordinator and its client need the
  HTTP/WebSocket codec. Minecraft 1.20.1 already ships the rest of Netty
  4.1.82.Final (`netty-common`, `netty-buffer`, `netty-transport`,
  `netty-codec`, `netty-handler`), so only this module is added.

MrCrayfish's Gun Mod is **not** redistributed by Tactical MC. It is an optional
runtime dependency declared as `suggests` under the mod id `cgm`, and
`CgmWeaponBridge` looks its items up through the registry at runtime.
