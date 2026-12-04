<p align="center"><img src="docs/logo.png" width="180" alt="B4C logo"></p>

# B4C (Boron carbide) — B4C TaxtixleMC

**B4C TaxtixleMC 2.0.0** is the playable mod in this repository. The technical mod
id stays `tacticalmc`, the display name is **B4C TaxtixleMC 2**, the player
command namespace is `/b4c`, and the release line is `tacticalmc-v*`.

It is a 6v6 hostage-rescue FPS gamemode where hits, damage, scores, timers, the
hostage and the round state are decided by the server and the client only renders
the HUD and sends input: a hybrid queue in front of one matchmaking coordinator,
a video-style lobby, CGM weapons, UAV/drone/airstrike killstreaks,
best-of-three hostage rounds, killcam and podium. Empty seats are filled with
passive server-side bot squadmates, so a two-client test still plays as a real
six-a-side round; bots hold a spawn and never fight or carry the hostage. Five maps ship and all five are
boot-validated: chalet, the House, Frutiger Aero Mall, Frutiger Aero Spawn and
the GTA 5 Galaxy Super Yacht. The separately archived `rus.zip` is not shipped
because its region files contain no terrain.

## Download B4C TaxtixleMC

The 2.0.0 release is built from `tacticalmc/dist` (`tools/build_packs.py`) and
uploaded by hand from `tacticalmc/dist`.

| Asset | Use |
|---|---|
| [`b4c-taxtixlemc2-<v>-client.zip`](../../releases/latest) | **Client, minimal** - Prism/MultiMC instance. `Add Instance -> Import from zip`, sign in, play. Fabric API, MrCrayfish's Gun Mod, Framework, Forge Config API Port and the mod are inside. |
| [`b4c-taxtixlemc2-<v>-client-optimized.zip`](../../releases/latest) | **Client, full** - the same instance with **every mod from the original FPS Craft client**: Sodium, Iris, Sodium Extra, Simple Voice Chat, Better Combat, Emotecraft and the rest - 35 jars in all (the mod plus 34 mods; the ragdoll mod is left out, see the notes). |
| [`b4c-taxtixlemc2-<v>-server.zip`](../../releases/latest) | **Prebuilt server** - unzip, set `eula=true`, `./start.sh` (1G per map by default, about 5G total; `MEM=2G ./start.sh` on a 16G host). Fabric launcher, every jar (the mod plus the shared client/server mods), **all five worlds already unpacked, one copy of each map archive in `config/tacticalmc/content/maps/`**, tuned `server.properties` and the launch scripts. The arena check runs on boot: chalet, house, mall, spawn and yacht validate and are ready on their own worlds. The separately archived `rus.zip` is not shipped: its region files contain no terrain, so it can never pass the check. |
| `b4c-taxtixlemc2-<v>.jar` | The gamemode mod alone, for an existing Fabric 1.20.1 instance. |
| `SHA256SUMS.txt` | Checksums of the jar and all three packs. |

## Build digests

The release page serves these assets. `tools/build_packs.py` writes this block
to `docs/generated/CLAIMS.md` from `SHA256SUMS.txt` and refuses to build when the
documents below disagree with it.

```
bfb619b38ca9c2d320e370310e9bd41436ad1b4558de14c46df34773169b8d41  b4c-taxtixlemc2-2.0.0.jar
3e48b2a3979adb8c4934bf0fa8d4ff557081505c3249f9e6b2b7d71772cee124  b4c-taxtixlemc2-2.0.0-client.zip
c54a0a4c9c411464e47ddcc2597326203d8f17e2e28ffc1d45140b53bd46e374  b4c-taxtixlemc2-2.0.0-client-optimized.zip
4248d61590f7970ffd772cbe9435791116ed62302df16d636253491ab083ba99  b4c-taxtixlemc2-2.0.0-server.zip
9dd7ec41dedf7f2b5273db895ced9006261e49fde86ed51a5c85ee1b236462e2  SHA256SUMS.txt
```

**Five maps and the RANDOM card.** On Unix, `./start.sh` starts the whole
rotation with 1G per map (about 5G total; `MEM=2G ./start.sh` on a 16G host):
the lobby on **25566** and one game server per map (chalet
25565, yacht 25570, mall 25571, spawn 25572, house 25573). It writes the shared
ticket secret and the ready markers, and `/health` advertises all five maps.
`start-all.sh` is the same thing explicitly. Both clients connect to
`127.0.0.1:25566` — the lobby, not a game port. `B4C_SINGLE_MAP=1 ./start.sh`
and the Windows `start.bat` start only the map in `server.properties`; use Git
Bash or WSL there for the full rotation.

All three packs are Fabric Loader 0.16.14 on Minecraft 1.20.1 and need **Java 17
or newer** (21 recommended); the server launch scripts check for 17+.
The minimal client is the one to start with; the optimized client is for the
performance and visual mods the gamemode was built around. The server archive is
self-contained: the five worlds and their arena files ship inside it, so a
match on any of them starts from the in-game lobby with no network at all.
Chalet, house, mall, spawn and yacht are validated and ready on their own
worlds, and the lobby only offers maps a boot check validated.

## Screenshots

Captured in a real Fabric 1.20.1 client at 1024x768, all in the mod's Video UI.
The lobby, carrying HUD and round-end pictures are from the final native replay
on this build (RANDOM dealt MALL); the Tab and loadout pictures are from the
same live UI.

![Video lobby](docs/screenshots/video-lobby.png)

*The multiplayer lobby: Quick Match, the mode list, daily challenges and the
deployment-map card. The map strip offers a RANDOM card plus exactly the maps
this server validated on boot.*

![Video HUD](docs/screenshots/video-hud.png)

*The live HUD: permanent head-and-score strip, round clock, kill feed under the
right of the strip, the objective card, the custom ten-heart row and crosshair
drawn from the player's real health, and the vanilla hotbar intact underneath.
Unlocks like the drone appear as an icon plus one wordmark.*

![Video Tab board](docs/screenshots/video-tab.png)

*Hold Tab for the centered roster: a team-tinted rail with the side's mark
beside each half's six rows, heads in front of the names, and KDA / score / ping
in one table. The head strip stays visible above the panel.*

![Video loadout](docs/screenshots/video-loadout.png)

*The loadout: five class rows with the chosen one carrying the operator's head,
primary and secondary weapon lists with an item model beside every gun, both
gadgets with their counts (`Grenade x2`, `Stun Grenade x3`), and the READY
button.*

![Round Won card](docs/screenshots/video-victory.png)

*The round-end card from the final replay: `Round Won` / `Hostage Rescued` /
`2 — 0   //   Round 2` over the live match, captured inside the 30-tick
window. The end-of-match VICTORY/DEFEAT screen is a separate overlay and is not
pictured here.*

![Celebration](docs/screenshots/video-celebration.png)

*The celebration: 60 px letterbox bands open on the winning side, the result
and score sit in the top band, and the camera orbits the winning operator until
the queue comes back. Shown in third person, where the operator is in frame.*

![Loading screen](docs/screenshots/video-loading.png)

*A joined match starts on the forest loading screen: map, side, live match
address and a circular round loader in the bottom-left corner.*

## UI

The mod draws one interface, the one in the screenshots above: full-screen
menus, the head-and-score strip, the centered Tab roster with its team rail, the
class loadout and the forest loading screen with the round loader in the
bottom-left corner. There is no second skin, no settings screen and no key that
switches renderers.

## Play a map from the repository

The `maps/` and `music/` folders at the root of this repository are the content
folder for the mod: the server and the client read them at runtime, so a new map
is a file in this repository, not a new build.

```
/b4c setup new map                 # create config/tacticalmc/content/maps and show the workflow
/b4c arena classify <file/folder> <name>   # copy the world and create a draft arena
/b4c arena teleport <name>          # jump to the arena while authoring it
/b4c arena setspawn hostage|attackers|defenders|extraction
/b4c arena intro pos 1 / pos 2 ...  # record the smooth pre-round camera
/b4c arena setworldborder [radius]  # set the playable border around the operator
/b4c arena check [name]             # validate; without a name checks every arena
/b4c maps                            # the maps this server can deal
```

The server pack already contains all five map archives, so a fresh server can
install one immediately; the GitHub sync only fetches new files.

The server pack already has all five map archives in
`config/tacticalmc/content/maps/` and all five arena files in
`config/tacticalmc/arenas/`; it starts on `chalet`. Every shipped map passes the
boot validation on its own world: the check logs the exact point and reason for
anything it cannot stand or walk and refuses that map instead of marking it
ready. To play a different bundled
map, set `level-name=<map-id>` in `server.properties` and restart; the lobby
then deals that map when a group picks it on the deployment-map card. To add a new map, put its `.zip` or world folder in
`config/tacticalmc/content/maps/`, run `/b4c arena classify`, restart onto its
world, then set and check its points. The lobby never deals an un-checked
arena.

Upgrading an existing server: the pack ships its worlds as files and never
overwrites one that is already on disk, so a world made by an older pack keeps
the spawn in its own `level.dat`. The world that changed in 2.0.0 is the yacht:
stop the server, delete `gta-5-galaxy-super-yacht/` next to `server.properties`
and put this pack's copy back (`unzip b4c-taxtixlemc2-2.0.0-server.zip
'gta-5-galaxy-super-yacht/*'`) - or, with the server running, install the archive
from the inbox with `/b4c map install gta-5-galaxy-super-yacht.zip` as an
operator. Deleting it alone does not help: Minecraft would generate an empty
world under that level name and the arena boot check rejects it. Fresh unpacks
of the pack need nothing, and the other maps are unchanged.

Music is client-side: the `music/` folder is downloaded into
`resourcepacks/B4C-TaxtixleMC-Music.zip` and played as background music, ducked for
the live round. Only `.ogg` files play; anything else is skipped with a log line.

## Releases

The 2.0.0 release is built and uploaded by hand; this repository has no GitHub
Actions release workflow. From the repository root:

```
cd tacticalmc
JAVA_HOME=/path/to/jdk21 ./gradlew build --rerun-tasks
cd .. && python3 tacticalmc/tools/build_packs.py
sha256sum tacticalmc/dist/*                  # paste into SHA256SUMS.txt and the release body
git tag tacticalmc-v2.0.0
```

Upload the jar, the two client packs, the server pack and `SHA256SUMS.txt` to
the release. The build script refuses to write the packs when the document
digests and the built files disagree.

## Build from source

```
cd tacticalmc
JAVA_HOME=/path/to/jdk21 ./gradlew build      # mod targets Java 17, the build needs JDK 21
python3 tacticalmc/tools/build_packs.py                  # two client packs + server pack in tacticalmc/dist
```

`tacticalmc/tools/build_packs.py` is offline: it takes the mod jar plus the
dependency jars from `tacticalmc/pack/mods/`, the worlds from `maps/` and the
launcher from `tacticalmc/pack/server/`. See `tacticalmc/README.md` for the code layout,
`docs/` for the build record and the original spec.

## Credits

This gamemode stands on other people's work. Every redistributed mod jar is
listed here with its author and licence; the full licence texts travel with the
jars in `tacticalmc/pack/mods/` and are repeated in `tacticalmc/THIRD_PARTY_NOTICES.md`.
The two music tracks are generated for this project.

### Inspiration

* **ProfessorBiggy - ["If Minecraft was a First Person Shooter"](https://www.youtube.com/watch?v=CL7SIfIFKe8)** (9:01): the lobby, the CHALET / HOUSE / YACHT hostage rotation the footage shows, the head strip, the Tab roster, the killcam band, the drone and the whole 6v6 match flow this project recreates. The reference frames under `docs/reference/frames/` come from that footage. The video credits its maps to **Building_Engine**, **Jumbo_Studio** and **Legogagarin**.

### Maps

The five shipped worlds in `maps/` are shared with credit to their makers.
Four are community builds; `House.zip` is a purpose-built 1.20.1 arena that ships
with the project. Extracted copies are committed under `maps/extracted/`.

| Map | In-game name | Creator(s) | Source |
|---|---|---|---|
| `House.zip` | House | **B4C project** | purpose-built arena, ships with this repository |
| `Chalet.zip` | Chalet | **Building_Engine** (terrain: **YummyMacaroon**), as *Alpine Chalet* | <https://www.planetminecraft.com/project/alpine-chalet-4615443/> |
| `FRUTIGER AERO MALL 1.1.zip` | Frutiger Aero Mall | **ManoJauum**, with credits to **Foxyisaway** and **BigBig.exe** | <https://www.planetminecraft.com/project/frutiger-aero-mall/> |
| `frutiger-aero-spawn.zip` | Frutiger Aero Spawn | **MarioKartWii** | <https://www.planetminecraft.com/project/frutiger-aero-spawn/> |
| `gta-5-galaxy-super-yacht.zip` | GTA 5 Galaxy Super Yacht | **Gerelion** | <https://www.planetminecraft.com/project/gta-5-galaxy-super-yacht/> |

Chalet's archive carries no author field. The credit above is inferred from the
inspiration video's map credits and the archive's May 2020 publication date and
icon, which match Building_Engine's *Alpine Chalet* page. A sixth archive, the
Post-Soviet Winter Neighborhood (`rus.zip`), is not shipped: its region files
contain no blocks, so no world can be built from it. It is not offered in the
lobby and is not one of the five playable maps.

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
