# Pack mods

This folder **is** the modpack source. Every `.jar` here is committed, and
`tacticalmc/tools/build_packs.py` packs it into the client archive, the optimized
client archive and the server archive, then re-opens each archive to check the
sides and the embedded jar hash. A jar here also wins over a
`tacticalmc/pack/pins.json` entry for the same mod id, so a jar you drop in is
the one that ships.

The build also renders the loader, the launcher scripts and the READMEs from
`tacticalmc/pack/templates/`, so those are edited there rather than in `dist/`.

Build:

```bash
cd tacticalmc
python3 tools/build_packs.py --version 2.0.0 --jar build/libs/b4c-taxtixlemc2-2.0.0.jar
```

`tacticalmc/pack/server/` holds the game servers' `server.properties`, EULA and
world archives; `tacticalmc/pack/templates/` holds the pack README and the
launcher scripts. Nothing here is downloaded at build time.
