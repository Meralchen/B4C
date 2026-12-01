# The pack's mod jars

This folder **is** the modpack's source. Every `.jar` here is committed, and
`tools/build_modpack.py` packs it into the client archive, the server archive
and the `.mrpack` overrides - that is why the release needs no launcher-side
downloads.

Each jar's `fabric.mod.json` is read at build time for its mod id, version and
`environment`:

* `"environment": "client"` - client archive only (Sodium, Iris, ...);
* `"environment": "server"` - server archive only;
* `"*"` - both archives.

A jar here also wins over a `modpack/pins.json` entry for the same mod id, so a
pinned mod is never downloaded twice.

## Adding or updating a mod

1. Drop the 1.20.1 Fabric jar in this folder (and remove the old version).
2. `python3 tools/build_modpack.py`
3. `python3 tools/smoke_server.py dist/fpscraft-1.0.0-server.zip`

No list to edit: the builder discovers the jar. Commit the jar so CI ships it.
`modpack/libs/` is the gitignored equivalent, for jars you do not want in the
repository.

## Licences

`mods.json` in each release records the licence each jar declares.

* **MrCrayfish's Gun Mod** (`cgm-fabric-1.20.1-1.4.20.jar`) is GPL-3.0. It is the
  unmodified 1.20.1 Fabric port built from
  <https://github.com/FrostLeafKEE/MrCrayfishGunMod-Fabric-1.20.1>; the recipe is
  in `docs/14-MODS-AND-CGM.md`. Framework (LGPL-2.1) and ForgeConfigAPIPort
  (MPL-2.0) are here as its dependencies.
* Some builds declare no licence or All Rights Reserved (Simple Voice Chat).
  They are included at the repository owner's request for this private release;
  check a mod's terms before redistributing the archives publicly.
