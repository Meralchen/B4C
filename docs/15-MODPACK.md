# 15 - The modpack and releases

The pack is built by `tools/build_modpack.py` from the jars committed in
`modpack/mods/` plus four Modrinth pins in `modpack/pins.json`, and published by
`.github/workflows/release.yml`. Everything you download already contains the
mod jars - there is no first-launch downloading.

**Java 21 is required.** The gamemode jar is compiled for it (`"java": ">=21"`),
so Prism's default Java 17 for 1.20.1 and a distro's `java` on PATH will both
fail to launch. The READMEs inside the archives say so, and `start.sh` /
`start.bat` check the version and stop with a readable message instead of a
Fabric dependency stack.

## What a release contains

| Asset | What it is |
|---|---|
| `fpscraft-<v>-modpack.zip` | Prism/MultiMC instance. `Add instance -> Import from zip`. All client mods in `.minecraft/mods`. |
| `fpscraft-<v>-server.zip` | Dedicated server: shared + server-only mods in `mods/`, tuned `server.properties`, `start.sh`/`start.bat`. |
| `fpscraft-<v>.mrpack` | Modrinth pack format for the Modrinth App, Prism and ATLauncher. |
| `fpscraft-<v>.jar` | The gamemode mod on its own. |
| `mods.json` | Every mod, its side, version, size, licence, SHA-512 and source URL. |
| `SHA256SUMS.txt` | Checksums of all of the above. |
| `RELEASE-NOTES.md` | The release body: mod table, install steps, server tuning. |

## Mods in the pack

39 mods: 36 in the client archive, 33 in the server archive.

* **Gamemode:** FPS Craft.
* **Weapons:** MrCrayfish's Gun Mod 1.4.20 with Framework 0.8.0 and
  ForgeConfigAPIPort 8.0.3 (GPL-3.0 / LGPL-2.1 / MPL-2.0).
* **Gameplay and audio:** EMC's Ragdolls, Emotecraft, Better Combat, AppleSkin,
  Sound Physics Remastered, Simple Voice Chat, Not Enough Animations, Crawl on
  Demand, Skin Shifter, Entity Culling.
* **Client rendering:** Sodium, Sodium Extra, Iris, ImmediatelyFast, Presence
  Footsteps, Mod Menu - never in the server archive.
* **Performance, both sides:** Lithium, FerriteCore, Krypton, ModernFix,
  Noisium, Memory Leak Fix, Chunky.
* **Performance, server only:** C2ME, ServerCore, Async Locator.
* **Libraries:** Fabric API, Fabric Language Kotlin, GeckoLib, Player Animator,
  Kirin, CraftedCore, Architectury, Cloth Config, YetAnotherConfigLib.

The authoritative list is `mods.json` in every release: id, display name,
version, side, licence, size, SHA-512 and source for all 39, generated from the
same jars that are packed. `RELEASE-NOTES.md` prints it as a table. Two details
worth knowing:

* ImmediatelyFast's filename says `1.20.4`, but its own `fabric.mod.json`
  declares `minecraft: ">=1.20 <=1.20.4"` - the author ships one build for the
  whole 1.20.x range. Its rendering path is still unverified here (see below).
* C2ME is the "use every core" mod: vanilla generates and serialises chunks on
  the server thread, so a twelve-player match spends most of its tick budget on
  chunk work. C2ME moves that to a pool, and `start.sh` adds Aikar's G1GC flags
  (`-XX:+ParallelRefProcEnabled`, tuned G1 sizes) with a fixed heap
  (`MEM=8G ./start.sh`).

## Where the jars come from

* `modpack/mods/` is the primary source. Every jar there is committed, and the
  builder reads its `fabric.mod.json` to get the mod id, version and
  `environment`. That is also how the client/server split happens: a jar with
  `"environment": "client"` (Sodium, Iris, ImmediatelyFast, ...) is never packed
  into the server archive, and `"server"` never into the client archive.
* `modpack/pins.json` holds only the four mods that are not in the repository:
  Noisium, C2ME, ServerCore and Async Locator, plus a `framework` fallback. Each
  pin carries its mod id, so a committed jar for the same mod makes the builder
  skip the download before it starts.
* Every downloaded file is resolved to its real CDN URL, size and hashes at
  build time and its SHA-1 and SHA-512 are verified against Modrinth's metadata
  (Framework against the GitHub release asset it was published as).

Hashes, sides and licences for all 39 mods are written to `mods.json`, which is
generated from the same files that are packed - it cannot drift from the release
- and a copy sits in the server archive root, the client instance folder and the
`.mrpack`.

## How a release is cut

```bash
git tag v1.0.0
git push origin v1.0.0
```

`.github/workflows/release.yml` then, on `ubuntu-latest`:

1. builds the mod with the committed Gradle wrapper on JDK 21;
2. runs `tools/build_modpack.py --version <tag>`, which writes the archives and
   re-opens each one to confirm every jar is present on the side it belongs to,
   that client-only jars are absent from the server zip, that `mods.json` is
   inside both, and that the embedded gamemode jar matches the Gradle output;
3. runs `tools/smoke_server.py` on the server zip - unzip into a temp folder,
   accept the EULA, fetch the Fabric launcher, boot, and fail the release unless
   the log reaches `Done (`;
4. publishes a GitHub Release with every file in `dist/`.

The workflow can also be started by hand (`workflow_dispatch`) with a version
input, which republishes that tag.

## Licences

`mods.json` records the licence declared by each jar. CGM is GPL-3.0 (its source
is the public Fabric port linked in `docs/14-MODS-AND-CGM.md`), Framework is
LGPL-2.1, ForgeConfigAPIPort is MPL-2.0. Some uploaded builds do not declare a
permissive licence (Simple Voice Chat is All Rights Reserved); they are bundled
at the repository owner's request for this private release. Check a mod's
licence before redistributing the archives publicly.

## Building locally

```bash
cd mod && ./gradlew --no-daemon build
python3 tools/build_modpack.py                 # dist/*.zip, *.mrpack, mods.json, SHA256SUMS.txt
python3 tools/smoke_server.py dist/fpscraft-1.0.0-server.zip
```

The first run downloads the four pinned mods into
`/tmp/fpscraft-modpack-cache` (override with `FPCRAFT_CACHE`); later runs reuse
it. Nothing else is downloaded - the other 35 jars are in the repository.

## What has been verified

* The built server archive boots to `Done (1.474s)` with all 33 server jars
  (`Loading 134 mods` including nested libraries), CGM and its dependencies
  included; only two benign log errors (CraftedCore's Patreon list fetch, the
  vanilla flat-world `No key layers` warning).
* The client archive's 35 jars (the ragdoll mod is not shipped) all resolve and load together under Fabric
  1.20.1 in this sandbox. A rendered match with this exact set was not
  re-captured here: the sandbox lost its X server and Mesa packages when it was
  restored, so the client stops at GLFW init. The gamemode itself was played
  end-to-end earlier (queue, lobby, match found, map intro, loadout, live HUD,
  scoreboard, round end) from a client pack built the same way.
* Both archives are re-opened at build time; every mod jar is present on its
  side (and client-only jars are absent from the server zip), `mods.json` is
  inside both, and the embedded `fpscraft-<v>.jar` matches the jar Gradle built.
* Archives are byte-reproducible: every entry is written with a fixed timestamp,
  so the same jars and the same Python/zlib build give the same zip. CI's
  digests matched a local rebuild of the published release exactly.
* `start.sh`'s Java check was exercised locally on JDK 21. The Windows launcher
  is plain ASCII with CRLF line endings, and the pack build now reads it as
  bytes and refuses anything else, so cmd.exe cannot mis-parse it. (The
  1.0.24/1.0.25 packs shipped an LF-only, UTF-8 `start.bat` and failed with
  garbled `Der Befehl ...` errors and an empty `-Xms`.) The checkout's
  `server/start.bat` and `server/start.sh` are wrappers around the same two
  scripts, so there is one implementation to fix; the Java minimum is a
  placeholder the builders fill (17 for B4C, 21 for this pack). The batch file
  itself still was not executed in this sandbox.

Not verified here: launching through Prism/MultiMC itself, a rendered match with
the uploaded renderer mods (Sodium/Iris) on software GL, and running Windows
`start.bat` (its bytes are checked by the build, but it was not executed).
