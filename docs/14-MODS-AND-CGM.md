# 14 - MrCrayfish's Gun Mod, waypoints, ragdolls and the rest

The footage does not use the gamemode's own guns. It uses **MrCrayfish's Gun Mod**
(CGM): the weapon models, the mounted scopes, the magazines and the ammo counters
in the frames are that mod's, and the "Sniper" class in the loadout carries a
**Rifle with a scope fitted**, not a separate sniper item.

## The Fabric port

CGM is a Forge mod; the 1.20.1 Fabric port is **`CGM-Unofficial`**
(<https://github.com/FrostLeafKEE/MrCrayfishGunMod-Fabric-1.20.1>), mod id `cgm`,
version 1.4.20 for Minecraft 1.20.1, using official Mojang mappings.

| Requirement | Version |
|---|---|
| Fabric Loader | 0.16.14 (the pack's pin; the jar loads on it) |
| Fabric API | 0.92.5+1.20.1 |
| Framework (Fabric) | 0.8.0 - `framework-fabric-1.20.1-0.8.0-signed.jar` from the Framework GitHub release |
| Forge Config API Port | 8.0.3 - `ForgeConfigAPIPort-v8.0.3-1.20.1-Fabric.jar` |

**No ready-built jar is published upstream.** The port's repositories have no
GitHub releases, there is no Modrinth file, and the CurseForge listing carries
Forge/NeoForge builds. This project therefore carries a built copy at
**`modpack/mods/cgm-fabric-1.20.1-1.4.20.jar`** - uploaded by the repository
owner and packed into every client and server archive. CGM is GPL-3.0, so that
redistribution is allowed with its source available at the links above.

The recipe used to build it, for provenance:

```bash
git clone https://github.com/FrostLeafKEE/MrCrayfishGunMod-Fabric-1.20.1
cd MrCrayfishGunMod-Fabric-1.20.1
mkdir libs   # the build reads flatDir jars, not a maven
#   libs/framework-0.8.0.jar          (Framework GitHub release v1.20.1-0.8.0)
#   libs/forgeconfigapiport-8.0.3.jar (Modrinth ohNO6lps 8.0.3 fabric)
JAVA_HOME=<jdk17+> ./gradlew build
# -> build/libs/CGM-Unofficial-1.4.20+Fabric+1.20.1.jar
```

CGM is GPL-3.0 and Framework is LGPL-2.1; both are shipped unmodified. The mod
is still a *soft* dependency: with `cgm` absent, the built-in hitscan guns are
used and nothing else changes.

## How the gamemode builds weapons

`CgmLoadout` builds each class primary the way the Gun Workbench would, by writing
the attachment stacks into the gun's NBT:

```text
{ AmmoCount: <int>, Attachments: { Scope: {id:"cgm:long_scope", Count:1b}, ... } }
DisplayName: '{"text":"Sniper Rifle"}'
```

The attachment slot keys are CGM's own: `Scope`, `Barrel`, `Stock`, `Under_Barrel`.
The magazine is filled from the mod's datapack value (`data/cgm/guns/<gun>.json`,
field `general.maxAmmo`) so a datapack change to CGM is picked up automatically.

| Class | Primary (constructed) | Attachments | Ammo |
|---|---|---|---|
| Assault | `cgm:assault_rifle` | Short Scope, Tactical Stock | `cgm:basic_bullet` |
| Recon | `cgm:rifle` | Medium Scope, Light Stock | `cgm:advanced_bullet` |
| Sniper | `cgm:rifle` -> labelled **Sniper Rifle** | Long Scope, Weighted Stock | `cgm:advanced_bullet` |
| Assassin | `cgm:machine_pistol` | Silencer | `cgm:basic_bullet` |
| Heavy | `cgm:heavy_rifle` | Specialised Grip | `cgm:advanced_bullet` |
| Secondary (all but Heavy) | `cgm:pistol` | - | `cgm:basic_bullet` |
| Secondary (Heavy) | `cgm:shotgun` | - | `cgm:shell` |

The kit also carries two stacks of 64 reserve rounds for the primary and 32 for
the secondary. **There are no oak planks**: the footage's hotbar holds weapons,
grenades and ammunition, and the first implementation's barricade plank stacks
were wrong.

## Scoring with CGM bullets

CGM fires real projectiles on the logical server and sets the shooter as the
damage source's attacker, so a hit can be attributed without trusting the client.
`CgmCompat` listens to Fabric's `ServerLivingEntityEvents.ALLOW_DAMAGE` and routes
every CGM bullet that lands on a match entity through `GameManager.applyHit` with
**CGM's own damage amount**, then cancels the mod's damage so the hit is applied
exactly once. That keeps one rule set:

* friendly fire is refused and the shooter is told so;
* a dead or spectating shooter cannot score;
* every elimination reaches the same kill feed, score and round logic as the
  built-in guns.

## The other mods in the footage

| Behaviour seen | Recommended 1.20.1 Fabric mod | Status |
|---|---|---|
| Labelled objective pin drawn through walls | none required - the gamemode draws its own `Hostage` and `Extraction` pins | implemented natively |
| Minimap waypoints for the squad | Xaero's Minimap, or JourneyMap (both have 1.20.1 Fabric builds) | optional, not required |
| Bodies ragdoll and stay as props | EMC's Ragdolls (1.20.1 Fabric, client+server); Saro's Player Ragdoll is a less certain alternative | optional, not bundled |
| Bulk map building (`WE`) | WorldEdit 7.2.15 (Fabric 1.20.1) or Axiom | optional, map authoring only |

Because the waypoint pins and the Tab strip are part of this mod, a server with
only Fabric API plus this mod already shows the objective markers the footage
shows; the minimap and ragdoll mods are there to match the rest of the look.

## Verification status

* The gamemode **compiles and builds** with the CGM path present (soft dependency,
  no compile-time CGM classes, so the build never needs the CGM jar).
* The shipped pack **boots with the real CGM install**: 1.20.1 Fabric server,
  CGM 1.4.20 + Framework 0.8.0 + ForgeConfigAPIPort 8.0.3 + GeckoLib + Player
  Animator, reaches `Done` and logs CGM's registration. The in-game checks
  below were run against an earlier build of the same port, not this exact jar.
  The manual check is:
  1. build CGM as above and put `cgm`, `framework` and `forgeconfigapiport` in
     `mods/` on the server and the client;
  2. `/fps solo`, pick Sniper, confirm the held item is named `Sniper Rifle` and
     has a scope fitted (Z opens the attachment screen with the Long Scope);
  3. shoot a bot: the kill feed must show the shot name, and a shot at a teammate
     must be refused with `Friendly fire blocked`;
  4. without `cgm` installed, confirm the built-in guns still work.
* Screenshots under `evidence/` were taken **before** this HUD revision and do not
  show the new Tab strip, waypoint pins or 2x hotbar.

## Fork identity check (2026-12-01)

Two repository URLs carry the same Fabric port, and both were checked:

* `FrostLeafKEE/MrCrayfishGunMod-Fabric-1.20.1` (standalone repo, 1,279 commits);
* `VulpesStella/MrCrayfishGunMod` branch `fabric-1.20.1` (head `4a284c5`, the merge
  of FrostLeafKEE's port as PR #36, last moved 2026-09-26).

They are one port, not two, and **neither publishes a jar** (both have empty
GitHub releases). The branch manifest pins `framework: 0.8.0` exactly, so
Framework 0.7.15 does *not* satisfy it - use 0.8.0.

There is **no `cgm:sniper` item**. The gun ids are `pistol`, `shotgun`, `rifle`,
`grenade_launcher`, `bazooka`, `mini_gun`, `assault_rifle`, `machine_pistol`,
`heavy_rifle`, and the attachments are `short_scope`, `medium_scope`,
`long_scope`, `silencer`, `light_stock`, `tactical_stock`, `weighted_stock`,
`light_grip`, `specialised_grip`. A "sniper rifle" is therefore built, not looked
up: `rifle` + `long_scope` (labelled `Sniper Rifle` by this mod) or
`heavy_rifle` + `long_scope`. A registry lookup for `cgm:sniper` returns air.

## Building the port (verified 2026-12-01)

The port now builds and boots. These are the steps that actually worked, in order:

1. `git clone -b fabric-1.20.1 --depth 1 https://github.com/VulpesStella/MrCrayfishGunMod`
   (FrostLeafKEE's repo is the same codebase; either works). `chmod +x gradlew` first -
   the clone has no exec bit.
2. The build resolves two mods from `libs/` via `flatDir`, with **exact filenames**:
   * `libs/framework-0.8.0.jar` <- `framework-fabric-1.20.1-0.8.0-signed.jar`
     (GitHub release asset for tag `v1.20.1-0.8.0`);
   * `libs/forgeconfigapiport-8.0.3.jar` <- `ForgeConfigAPIPort-v8.0.3-1.20.1-Fabric.jar`
     (Modrinth).
3. Framework nests `core-3.6.6`, `toml-3.6.6`, `javassist-3.29.2-GA` and
   `reflections-0.10.2` as jar-in-jar; Loom dev does not load them, so extract
   them from Framework's `META-INF/jars/` into `libs/nested/`.
4. Drop the optional third-party adapters. `build.gradle` lists CurseForge-only
   compat jars (`backpacked`, `travelersbackpack`, `sophisticatedbackpacks`,
   `sophisticatedcore`, `jei`, `cmdcam`, plus Cardinal Components) as
   `modCompileOnly files(...)`; without them Gradle fails during configuration with
   `Failed to compute checksum ... NoSuchFileException`. Remove those `files(...)`
   blocks and exclude the matching sources (`compat/BackpackHelper`,
   `SophisticatedHelper`, `TravelersBackpackHelper`, `CMDCamHelper`, `jei/**`),
   replacing their three `findAmmo` call sites in `Gun.java`. They are optional
   inventory/JEI/camera integrations - no gameplay is lost.
5. `JAVA_HOME=<jdk21> GRADLE_USER_HOME=<home> ./gradlew --no-daemon build` ->
   `build/libs/CGM-Unofficial-1.4.20+Fabric+1.20.1.jar`.

Result: a dedicated 1.20.1 server with fpscraft, CGM, Framework 0.8.0,
ForgeConfigAPIPort 8.0.3 and EMC's Ragdolls loads **53 mods** and reaches
`Done (3.098s)`, logging `cgm 1.4.20+Fabric+1.20.1`, `framework 0.8.0` and
`CGM registrations complete`. In the pack, any jar dropped into
`modpack/mods/` is bundled automatically - no flag needed.
