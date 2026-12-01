<p align="center"><img src="docs/logo.png" width="180" alt="B4C logo"></p>

# B4C (Boron carbide) — B4C TaxtixleMC

This repository holds both projects, each with its own source tree, its own
release line and its own packs. **B4C** is the project; **B4C TaxtixleMC** is
the current playable mod. The technical mod id stays `tacticalmc` and the
commands stay `/fps`, so existing worlds and configs keep working.

| | **B4C TaxtixleMC** (current) | **FPS Craft** (original) |
|---|---|---|
| Source | `tacticalmc/` | `mod/` |
| Release line | `tacticalmc-v*` | `v*` |
| Modpack tooling | `tacticalmc/tools/build_packs.py` | `tools/build_modpack.py` |
| Built by | `.github/workflows/tacticalmc-*.yml` | `.github/workflows/release.yml` |

Release tags stay `tacticalmc-v*` and the mod id stays `tacticalmc` for
continuity with existing downloads and configs; the project and display name are
B4C.

Both are 6v6 hostage-rescue FPS gamemodes where hits, damage, scores, timers, the
hostage and the round state are decided by the server and the client only renders
the HUD and sends input. **B4C TaxtixleMC** is the one to play: it is the rewrite that
adds the tactical HUD, the buy phase, GitHub-hosted maps and music, and a
release that builds itself.

## Download B4C TaxtixleMC

Every push to `main` bumps the patch version and publishes a release. Nothing is
attached by hand.

| Asset | Use |
|---|---|
| [`b4c-taxtixlemc-<v>-client.zip`](https://github.com/Meralchen/B4C/releases/latest) | **Client, minimal** - Prism/MultiMC instance. `Add Instance -> Import from zip`, sign in, play. Fabric API, MrCrayfish's Gun Mod, Framework, Forge Config API Port and the mod are inside. |
| [`b4c-taxtixlemc-<v>-client-optimized.zip`](https://github.com/Meralchen/B4C/releases/latest) | **Client, full** - the same instance with **every mod from the original FPS Craft client**: Sodium, Iris, Sodium Extra, Simple Voice Chat, ragdolls, Better Combat, Emotecraft and the rest - 36 jars in all (the mod plus 35 mods). |
| [`b4c-taxtixlemc-<v>-server.zip`](https://github.com/Meralchen/B4C/releases/latest) | **Prebuilt server** - unzip, set `eula=true`, `MEM=8G ./start.sh`. Fabric launcher, every jar (the mod plus the shared client/server mods), **all five maps already in `config/tacticalmc/content/maps/`**, tuned `server.properties` and the launch scripts. |
| `b4c-taxtixlemc-<v>.jar` | The gamemode mod alone, for an existing Fabric 1.20.1 instance. |
| `SHA256SUMS.txt` | Checksums of the jar and all three packs. |

All three packs are Fabric Loader 0.16.14 on Minecraft 1.20.1 and need **Java 17
or newer** (21 recommended); the server launch scripts check for 17+.
The minimal client is the one to start with; the optimized client is for the
performance and visual mods the gamemode was built around. The server archive is
self-contained: the maps ship inside it, so `/fps map install <archive>` works
with no network at all.

## Screenshots

Captured in a real Fabric 1.20.1 client at 1280x720, connected to a dedicated
server and playing a live match (software renderer, 2026-12-01).

![Loadout screen](docs/screenshots/loadout.png)

*Pick a class on the buy screen; the 3D operator, the five classes and the
primary/secondary/gadget slots are all drawn by the mod.*

![Live HUD](docs/screenshots/live-hud.png)

*Live round on CHALET: permanent head strip, round clock, objective, custom hotbar
and the CGM rifle with its ammo counter.*

![Scoreboard](docs/screenshots/scoreboard.png)

*Hold Tab for the roster: both teams, KDA, score and ping, over the live frame.*

![Live round on the extracted Alpine Chalet world](docs/screenshots/chalet-map.png)

*The extracted Alpine Chalet world (`maps/extracted/chalet`) loaded by the server as
`level-name=chalet`, not the procedural arena: snow, pines and the chalet itself,
with the same live HUD on top.*

## Play a map from the repository

The `maps/` and `music/` folders at the root of this repository are the content
folder for the mod: the server and the client read them at runtime, so a new map
is a file in this repository, not a new build.

```
/fps maps                         # synced archives, their sizes and arenas
/fps maps sync                     # pull maps/ from GitHub now
/fps map install <archive>         # unpack the map's world and build an arena on its spawn
/fps map install <x> <y> <z> <archive>   # same, for a world that records no spawn
/fps start <map-id>                # run the match on that arena
```

The server pack already contains the five map archives, so a fresh server can
install one immediately; the GitHub sync only fetches new files.

`/fps map install` unpacks the archive's world save into the server directory,
reads `level.dat` for the spawn, writes `config/tacticalmc/arenas/<map-id>.json`
and tells you the one thing left to do: set `level-name=<map-id>` in
`server.properties`, restart, then `/fps start <map-id>`. The generated arena is
the same JSON an authored map uses - edit the coordinates if you want a surveyed
layout rather than six-block rings around the spawn.

Music is client-side: the `music/` folder is downloaded into
`resourcepacks/B4C-TaxtixleMC-Music.zip` and played as background music, ducked for
the live round. Only `.ogg` files play; anything else is skipped with a log line.

## Releases build themselves

```
push to main (tacticalmc/**, maps/**, music/**, packs)
  -> tacticalmc-auto-release.yml: build, bump mod_version, commit "Release tacticalmc-vX.Y.Z", tag, push
  -> tacticalmc-release.yml:      build the jar, both clients and the server pack, create the release, attach everything
```

`tacticalmc-v1.0.0` was made by hand; every version after it comes from that
chain. To release without a code change, run **B4C TaxtixleMC auto release** from the
Actions tab.

## Build from source

```
cd tacticalmc
JAVA_HOME=/path/to/jdk21 ./gradlew build      # mod targets Java 17, the build needs JDK 21
python3 tools/build_packs.py                  # two client packs + server pack in tacticalmc/dist
```

`tools/build_packs.py` is offline: it takes the mod jar and the four dependency
jars from this repository. See `tacticalmc/README.md` for the code layout,
`tacticalmc/Done.md` for the build record and `docs/` for the original spec.

## Credits

This gamemode stands on other people's work. Every redistributed mod jar is
listed here with its author and licence; the full licence texts travel with the
jars in `modpack/mods/` and are repeated in `tacticalmc/THIRD_PARTY_NOTICES.md`.
The two music tracks are generated for this project.

### Inspiration

* **ProfessorBiggy - ["If Minecraft was a First Person Shooter"](https://www.youtube.com/watch?v=CL7SIfIFKe8)** (9:01): the lobby, the CHALET / HOUSE / YACHT hostage rotation, the head strip, the Tab roster, the killcam band, the drone and the whole 6v6 match flow this project recreates. The reference frames under `docs/reference/frames/` come from that footage. The video credits its maps to **Building_Engine**, **Jumbo_Studio** and **Legogagarin**.
* The original **FPS Craft** gamemode in `mod/` is the first implementation of the same brief; **B4C TaxtixleMC** in `tacticalmc/` is the rewrite, both built for this repository by **Meralchen**.

### Maps

The five maps in `maps/` are community builds, shared here with credit to their makers. Extracted copies are committed under `maps/extracted/`.

| Map | In-game name | Creator(s) | Source |
|---|---|---|---|
| `Chalet.zip` | Chalet | **Building_Engine** (terrain: **YummyMacaroon**), as *Alpine Chalet* | <https://www.planetminecraft.com/project/alpine-chalet-4615443/> |
| `FRUTIGER AERO MALL 1.1.zip` | Frutiger Aero Mall | **ManoJauum**, with credits to **Foxyisaway** and **BigBig.exe** | <https://www.planetminecraft.com/project/frutiger-aero-mall/> |
| `frutiger-aero-spawn.zip` | Frutiger Aero Spawn | **MarioKartWii** | <https://www.planetminecraft.com/project/frutiger-aero-spawn/> |
| `gta-5-galaxy-super-yacht.zip` | GTA 5 Galaxy Super Yacht | **Gerelion** | <https://www.planetminecraft.com/project/gta-5-galaxy-super-yacht/> |
| `rus.zip` | Post-Soviet Winter Neighborhood | **yoj_i** | <https://www.planetminecraft.com/project/post-soviet-winter-neighborhood/> |

Chalet's archive carries no author field. The credit above is inferred from the
inspiration video's map credits and the archive's May 2020 publication date and
icon, which match Building_Engine's *Alpine Chalet* page. RUS records no world
spawn, so its install falls back to an arena anchored at `0, 64, 0` and says so;
choose a spawn in the generated arena JSON if that point is not where you want
the match to start.

### Mods in the packs

B4C TaxtixleMC itself is optional-dependency on CGM: the guns fall back to vanilla
items when it is absent. The **optimized** client ships all 35 of these; the
**minimal** client ships only Fabric API, CGM, Framework and Forge Config API
Port; the **server** pack carries the server-side subset (no Sodium, Iris,
Sodium Extra or other client-only jars).

| Mod | Author(s) | Licence | Source |
|---|---|---|---|
| Chunky | pop4959 | GPLv3 | <https://github.com/pop4959/Chunky> |
| ImmediatelyFast | RK_01 | LGPL-3.0-or-later | <https://github.com/RaphiMC/ImmediatelyFast> |
| Presence Footsteps | Hurricaaane (Ha3), Sollace | MIT | <https://github.com/Sollace/Presence-Footsteps> |
| AppleSkin | squeek502 | Unlicense | <https://github.com/squeek502/AppleSkin> |
| Architectury | shedaniel | LGPL-3 | <https://github.com/architectury/architectury-api> |
| Better Combat | Daedelus | GPL-3.0 | <https://github.com/ZsoltMolnarrr/BetterCombat> |
| MrCrayfish's Gun Mod | MrCrayfish | GPL-3.0 | <https://github.com/MrCrayfish/MrCrayfishGunMod> |
| Cloth Config v11 | shedaniel | GNU LGPLv3 | <https://github.com/shedaniel/ClothConfig> |
| CraftedCore | To_Craft | LGPL-3.0 | <https://github.com/ToCraft/craftedcore> |
| Crawl on Demand | TheCraftyCoder | CC0-1.0 |  |
| EMC's Ragdolls | emiliomanco | ARR |  |
| Emotecraft | KosmX | CC-BY-4.0 License | <https://kosmx.gitbook.io/emotecraft/> |
| EntityCulling | tr7zw | tr7zw Protective License | <https://github.com/tr7zw/EntityCulling> |
| Fabric API | FabricMC | Apache-2.0 | <https://github.com/FabricMC/fabric> |
| Fabric Language Kotlin | FabricMC | Apache-2.0 | <https://github.com/FabricMC/fabric-language-kotlin> |
| FerriteCore | malte0811 | MIT | <https://www.curseforge.com/minecraft/mc-mods/ferritecore-fabric> |
| Forge Config API Port | Fuzs | MPL-2.0 | <https://github.com/Fuzss/forgeconfigapiport> |
| Framework | MrCrayfish | LGPLv2.1 | <https://github.com/MrCrayfish/Framework> |
| GeckoLib 4 | Gecko, Eliot, AzureDoom, DerToaster, Tslat, Witixin | MIT | <https://github.com/bernie-g/geckolib> |
| Iris | coderbot, IMS212, Justsnoopy30, FoundationGames | LGPL-3.0-only | <https://github.com/IrisShaders/Iris.git> |
| Kirin UI | Sollace | MIT | <https://github.com/MineLittlePony/Kirin> |
| Krypton | tuxed | LGPL-3.0 |  |
| Lithium | JellySquid, 2No2Name | LGPL-3.0-only | <https://github.com/CaffeineMC/lithium-fabric> |
| Memory Leak Fix | FX - PR0CESS | LGPL-2.1-only | <https://github.com/fxmorin/memoryleakfix> |
| ModernFix | embeddedt | LGPL-3.0 | <https://github.com/embeddedt/ModernFix> |
| Mod Menu | Prospector, haykam821, TerraformersMC | MIT | <https://github.com/TerraformersMC/ModMenu> |
| Noisium | Steveplays28 | LGPL-3.0 | <https://github.com/Steveplays28/noisium> |
| NotEnoughAnimations | tr7zw | tr7zw Protective License | <https://github.com/tr7zw/NotEnoughAnimations> |
| Player Animator | KosmX | MIT | <https://github.com/KosmX/fabricPlayerAnimation> |
| SkinShifter | To_Craft | Apache-2.0 | <https://github.com/ToCraft/SkinShifter> |
| Sodium Extra | FlashyReese | LGPLv3 | <https://github.com/FlashyReese/sodium-extra-fabric> |
| Sodium | JellySquid (jellysquid3) | Polyform-Shield-1.0.0 | <https://github.com/CaffeineMC/sodium-fabric> |
| Sound Physics Remastered | Sonic Ether, vlad2305m, Max Henkel, Saint | GPL | <https://github.com/henkelmax/sound-physics-remastered> |
| Simple Voice Chat | Max Henkel | All Rights Reserved | <https://github.com/henkelmax/simple-voice-chat> |
| YetAnotherConfigLib | isXander | LGPL-3.0-or-later | <https://github.com/isXander/YetAnotherConfigLib> |

MrCrayfish's Gun Mod is **MrCrayfish's** mod (GPL-3.0). The 1.20.1 Fabric build
in the packs is the community Fabric port by **FrostLeafKEE**
(<https://github.com/FrostLeafKEE/MrCrayfishGunMod-Fabric-1.20.1>), merged into
**VulpesStella**'s `fabric-1.20.1` branch
(<https://github.com/VulpesStella/MrCrayfishGunMod/tree/fabric-1.20.1>).

### The platform

Minecraft 1.20.1 and its assets belong to Mojang / Microsoft. **Fabric Loader**,
**Fabric API** and **Fabric Loom** are the FabricMC project (Apache-2.0).
GeckoLib, Player Animator, Kirin and the other libraries keep the licences listed
in the table above. The `music/menu-01.ogg` and `music/round-01.ogg` tracks are
generated for this project and licensed with it.

## Licensing

B4C TaxtixleMC's code is in `tacticalmc/`; the gun mod, Fabric API and libraries in
the packs keep their own licences. The two music tracks in `music/` are generated
for this project.
