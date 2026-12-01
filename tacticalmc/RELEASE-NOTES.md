# B4C TaxtixleMC __VERSION__

A 6v6 tactical hostage-rescue FPS for Minecraft 1.20.1 / Fabric: hybrid lobby
queue in front of one server, terminal-style UI, CGM weapon integration,
UAV/drone/airstrike killstreaks, best-of-three hostage rounds, killcam and podium.

## Downloads

| File | Use |
|---|---|
| `b4c-taxtixlemc-__VERSION__-client.zip` | Prism/MultiMC instance, minimal: the gamemode and the four jars it needs. |
| `b4c-taxtixlemc-__VERSION__-client-optimized.zip` | Prism/MultiMC instance, full: the gamemode plus every mod from the original FPS Craft client (Sodium, Iris, Sodium Extra, Simple Voice Chat, ragdolls, Better Combat, Emotecraft, Noisium and the rest, 36 jars). |
| `b4c-taxtixlemc-__VERSION__-server.zip` | Prebuilt dedicated server: Fabric launcher, the mod plus every shared client/server mod (so ragdolls, voice chat and Better Combat work), **all five maps already in `config/tacticalmc/content/maps/`**, tuned `server.properties`, `start.sh`/`start.bat`. |
| `b4c-taxtixlemc-__VERSION__.jar` | The gamemode mod alone, for an existing Fabric 1.20.1 instance. |
| `SHA256SUMS.txt` | Checksums of the jar and all three packs. |

All packs are Fabric Loader 0.16.14 on Minecraft 1.20.1 and need **Java 17 or
newer** (21 recommended); the server launch scripts check for 17+.

The display name is **B4C TaxtixleMC**. The Fabric mod id remains `tacticalmc`
and the commands remain `/fps`, so existing worlds and configs keep working.

## First run

1. Client: Prism -> Add Instance -> Import from zip, then set the instance's
   Java to 17 or newer in Settings -> Java and launch.
2. Server: unzip, set `eula=true` in `eula.txt`, then `MEM=8G ./start.sh`
   (Windows: `start.bat`). The console accepts `/fps start` for a quick match.
3. Bundled map: `/fps map install <archive>`, set `level-name=<map-id>` in
   `server.properties`, restart, `/fps start <map-id>`. All five bundled maps,
   including `Chalet.zip`, install directly; an uploaded `.rar` still has to be
   re-zipped as `.zip` because Java cannot unpack RAR.

## Notes

- The optimized client changes how some things feel (Better Combat melee,
  ragdoll deaths, voice chat); any jar can simply be removed from `mods/`.
- Music is client-side: `music/` is synced from the repository into
  `resourcepacks/B4C-TaxtixleMC-Music.zip` and plays in the background.
- Maps and music come from <https://github.com/Meralchen/B4C> - `maps/`
  and `music/`; see the README there for the commands.

## Verification

Every release is built by GitHub Actions: the jar and all three packs are
produced from this tag, the packs are opened and checked (exact jar counts, the
required and shared mods, the bundled maps), and `SHA256SUMS.txt` covers the jar
and each pack.

The server pack is booted and the bundled maps are installed from it offline as
part of the pre-release checks. The client was launched against a dedicated
server in a software-rendered Xvfb session and played a live CHALET match; that
run found and fixed two startup crashes (a private mod entrypoint constructor and
a missing mixin refmap) and its screenshots are embedded in the root README. The
hardware-GPU path and the killcam/podium overlays are still unverified; remove
any jar from the optimized client that misbehaves.
