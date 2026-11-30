# FPS Craft 1.0.0 - release artifacts

Built 2026-11-30 23:02:03Z with Gradle wrapper, Java 21, Fabric Loader 0.16.14, Fabric API 0.92.2+1.20.1.

| artifact | bytes | SHA-256 | verified embedded jar |
|---|---:|---|---|
| `mod/build/libs/fpscraft-1.0.0.jar` | 286569 | `815e9034dd44636a78396f5f2af40692d9a779fbe17daa5d84a184e6ffefba3c` | - |
| `dist/fpscraft-server-1.0.0.zip` | 116865207 | `1fe1f9ad44d80d8536a341d14b640d9c40123b8d95c2caa055dd54197b537f98` | yes |
| `dist/fpscraft-client-1.0.0-prism.zip` | 2378743 | `fb29fdb982771278b47ba2ed907953ca70024446d897ffa94134a61e35d5ba5c` | yes |

Every zip was re-opened after writing and the embedded `fpscraft-1.0.0.jar` was hashed: all values match the built jar (`815e9034dd44636a78396f5f2af40692d9a779fbe17daa5d84a184e6ffefba3c`).

The server archive is a first-run pack: it excludes `world/`, `eula.txt`, logs, `usercache.json`, `ops.json` and the ban lists. Accept the EULA on first start.

`dist/` is a build output and is gitignored; run `python3 tools/build_release.py` to reproduce these archives from the sources.
