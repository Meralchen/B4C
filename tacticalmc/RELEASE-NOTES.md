# Tactical MC __VERSION__

A 6v6 tactical hostage-rescue FPS for Minecraft 1.20.1 / Fabric: hybrid lobby
queue in front of one server, terminal-style UI, CGM weapon integration,
UAV/drone/airstrike killstreaks, best-of-three hostage rounds, killcam and podium.

## Downloads

| File | Use |
|---|---|
| `tacticalmc-__VERSION__-client.zip` | Prism/MultiMC instance, minimal: the gamemode and the four jars it needs. |
| `tacticalmc-__VERSION__-client-optimized.zip` | Prism/MultiMC instance, full: the gamemode plus every mod from the original FPS Craft client (Sodium, Iris, Sodium Extra, Simple Voice Chat, ragdolls, Better Combat, Emotecraft, Noisium and the rest, 36 jars). |
| `tacticalmc-__VERSION__-server.zip` | Prebuilt dedicated server: Fabric launcher, the five jars, **all five maps already in `config/tacticalmc/content/maps/`**, tuned `server.properties`, `start.sh`/`start.bat`. |
| `tacticalmc-__VERSION__.jar` | The gamemode mod alone, for an existing Fabric 1.20.1 instance. |
| `SHA256SUMS.txt` | Checksums of the jar and all three packs. |

All packs are Fabric Loader 0.16.14 on Minecraft 1.20.1 and need **Java 21**
(the client instance has to run on a Java 21 runtime in Prism).

## First run

1. Client: Prism -> Add Instance -> Import from zip, pick the runtime, launch.
2. Server: unzip, set `eula=true` in `eula.txt`, then `MEM=8G ./start.sh`
   (Windows: `start.bat`). The console accepts `/fps start` for a quick match.
3. Bundled map: `/fps map install <archive>`, set `level-name=<map-id>` in
   `server.properties`, restart, `/fps start <map-id>`. `Chalet.rar` has to be
   re-zipped as `.zip` first - Java cannot unpack RAR.

## Notes

- The optimized client changes how some things feel (Better Combat melee,
  ragdoll deaths, voice chat); any jar can simply be removed from `mods/`.
- Music is client-side: `music/` is synced from the repository into
  `resourcepacks/TacticalMC-Music.zip` and plays in the background.
- Maps and music come from <https://github.com/Meralchen/fpscraft> - `maps/`
  and `music/`; see the README there for the commands.

## Verification

Every release is built by GitHub Actions: the jar and all three packs are
produced from this tag, the packs are opened and checked (jar counts, required
mods, bundled maps), and `SHA256SUMS.txt` covers the jar and each pack.
