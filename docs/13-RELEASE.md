# FPS Craft 1.0.0 - release artifacts

Built 2026-11-30 23:12:42Z with Gradle wrapper, Java 21, Fabric Loader 0.16.14, Fabric API 0.92.2+1.20.1.

| artifact | bytes | SHA-256 | verified embedded jar |
|---|---:|---|---|
| `mod/build/libs/fpscraft-1.0.0.jar` | 286597 | `44c6356dcc0dffd0aa87ad8cf8baf7a22466bcf3bb205b7ac163ac78f2ff482d` | - |
| `dist/fpscraft-server-1.0.0.zip` | 116865091 | `2d7836ff2748fbfcc05220ba5bb4d89638870c5de586fc9fac198af7d8c8d5da` | yes |
| `dist/fpscraft-client-1.0.0-prism.zip` | 2378774 | `8fd4e7376c1c6de2856b58473cf8b984f0ea2d0e82651a9c4b97c1dd79201ea3` | yes |

Every zip was re-opened after writing and the embedded `fpscraft-1.0.0.jar` was hashed: all values match the built jar (`44c6356dcc0dffd0aa87ad8cf8baf7a22466bcf3bb205b7ac163ac78f2ff482d`).

The server archive is a first-run pack: it excludes `world/`, `eula.txt`, logs, `usercache.json`, `ops.json` and the ban lists. Accept the EULA on first start.

`dist/` is a build output and is gitignored; run `python3 tools/build_release.py` to reproduce these archives from the sources.
