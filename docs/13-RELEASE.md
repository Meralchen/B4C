# FPS Craft 1.0.0 - release artifacts

Built 2026-12-01 07:16:32Z with Gradle wrapper, Java 21, Fabric Loader 0.16.14, Fabric API 0.92.2+1.20.1.

| artifact | bytes | SHA-256 | verified embedded jar |
|---|---:|---|---|
| `mod/build/libs/fpscraft-1.0.0.jar` | 299339 | `09b3070f55a760d610c058f6397a2db0a034780c6631976f0027a97de0568620` | - |
| `dist/fpscraft-server-1.0.0.zip` | 53859314 | `ecd8a9c215f569648920122396ab9160a7d735438ee8d47ad4c40f82658aedff` | yes |
| `dist/fpscraft-client-1.0.0-prism.zip` | 2390825 | `9f583c58cc6a9604fb3f84a12346dbdcbc9649806e465c7d92b1e1b65183c026` | yes |

Every zip was re-opened after writing and the embedded `fpscraft-1.0.0.jar` was hashed: all values match the built jar (`09b3070f55a760d610c058f6397a2db0a034780c6631976f0027a97de0568620`).

The server archive is a first-run pack: it excludes `world/`, `eula.txt`, logs, `usercache.json`, `ops.json` and the ban lists. Accept the EULA on first start.

`dist/` is a build output and is gitignored; run `python3 tools/build_release.py` to reproduce these archives from the sources.
