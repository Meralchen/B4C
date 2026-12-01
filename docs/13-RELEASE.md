# 13 - Releases

Releases are cut by GitHub Actions, not by hand. Pushing a tag runs
`.github/workflows/release.yml`, which builds the mod, builds every pack
archive, boots the server archive once, and only then publishes a GitHub Release
with the files in `dist/`.

The pack requires **Java 21**: the gamemode jar is compiled for it. The release
notes, the README inside each archive and `start.sh`/`start.bat` all say so, and
the start scripts stop on an older JVM with a readable message.

```bash
git tag v1.0.0
git push origin v1.0.0
```

The same workflow can be dispatched manually with a version input; it rebuilds
and re-uploads the assets of that tag.

## Assets

| Asset | Contents |
|---|---|
| `fpscraft-<v>-modpack.zip` | Prism/MultiMC instance with every client mod inside |
| `fpscraft-<v>-server.zip` | Dedicated server with every server mod + start scripts |
| `fpscraft-<v>.mrpack` | Modrinth pack format |
| `fpscraft-<v>.jar` | The gamemode mod |
| `mods.json` | Mod manifest: side, version, size, SHA-512, URL |
| `SHA256SUMS.txt` | Checksums of all artifacts |
| `RELEASE-NOTES.md` | The release body |

The exact file list, versions and hashes are in `mods.json`, which is generated
from the same resolved downloads that are packed into the archives - it cannot
drift from what shipped.

## Release gate

`tools/smoke_server.py` unzips the server archive into a temp folder, accepts
the EULA, fetches the Fabric launcher, boots the server on a throwaway port and
fails the job unless the log reaches `Done (`. That is what proves C2ME,
ServerCore, Lithium, ModernFix and the rest actually start together.

Local equivalent:

```bash
python3 tools/build_modpack.py
python3 tools/smoke_server.py dist/fpscraft-1.0.0-server.zip
```

`dist/` is gitignored; it is build output, never a source of truth. Hashes are
reported by the build and attached to the release as `SHA256SUMS.txt`.
