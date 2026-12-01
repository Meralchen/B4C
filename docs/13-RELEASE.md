# FPS Craft 1.0.0 - release artifacts

Built 2026-12-01 06:49:32Z with Gradle wrapper, Java 21, Fabric Loader 0.16.14, Fabric API 0.92.2+1.20.1.

| artifact | bytes | SHA-256 | verified embedded jar |
|---|---:|---|---|
| `mod/build/libs/fpscraft-1.0.0.jar` | 299294 | `15f82a19956f81c1207b78051fb6d959fa463c070718aa65f3b14c0256063285` | - |
| `dist/fpscraft-server-1.0.0.zip` | 53859259 | `0a90bff304a2e79db7c05c296218457d8f4f7092f0a3304c889f1b5e2ff1dd9c` | yes |
| `dist/fpscraft-client-1.0.0-prism.zip` | 2390770 | `114a9337ef8bb6b8a1c38cb3181a860ccc92ae25bc77e18a8c36b688e5bd4ad8` | yes |

Every zip was re-opened after writing and the embedded `fpscraft-1.0.0.jar` was hashed: all values match the built jar (`15f82a19956f81c1207b78051fb6d959fa463c070718aa65f3b14c0256063285`).

The server archive is a first-run pack: it excludes `world/`, `eula.txt`, logs, `usercache.json`, `ops.json` and the ban lists. Accept the EULA on first start.

`dist/` is a build output and is gitignored; run `python3 tools/build_release.py` to reproduce these archives from the sources.
