# B4C TaxtixleMC __VERSION__

A 6v6 tactical hostage-rescue FPS for Minecraft 1.20.1 / Fabric: hybrid queue in
front of one server, video-style UI, CGM weapons, UAV/drone/airstrike
killstreaks, best-of-three hostage rounds, killcam and podium.

**The hostage round is playable end to end.** Chalet's spawns, hostage and
extraction sit on the map's real floor (Y=120), and the boot check now validates
every point on every map: a point that is not standable or reachable is named
with its coordinates and reason, the arena is written back as not ready, and
the lobby refuses it. The hostage is taken with `J`, an empty-hand
right-click, or by walking into it, the HUD shows who is carrying it and the
live distance to extraction, and the server log records the find, pickup, carry
and rescue plus why the round and match ended. A two-round rescue was played
natively through the UI on the released pack with two real clients and no server
commands: the match ended 2-0 on the second rescue, before the clock, and the
players were returned to the lobby to queue again. The same clients later
rescued the hostage on chalet, house, mall, spawn and the yacht, so all five
shipped maps are playable end to end. The House is a distinct world with its
own courtyard, gate, hall, west wing, six attacker and six defender spawns and
its own deployment card, validated at boot like every other map. After the handoff was
hardened (the countdown keeps its own copy of the ticket until the arena has
it), a run on build `f3319834` matched two clients 1v1 through RANDOM and then
through each explicit chooser label -- FRUTIGER AERO MALL, CHALET and FRUTIGER
AERO SPAWN -- and every one of those matches ended 2-0 by hostage rescue, not by
the clock. Build `1a855c0c` then added the occupancy rules below and was replayed through
RANDOM (chalet, 2-0) and every explicit chooser label on the same assets:
CHALET 2-0, GTA 5 GALAXY SUPER YACHT 2-1, FRUTIGER AERO MALL 2-0 and FRUTIGER
AERO SPAWN 2-0, every match decided by a hostage rescue:
the log shows both seats filled for rounds 1 and 2, and the hostage was
rescued before the clock (`Round 1 ended: ALPHA won (HOSTAGE RESCUED)`). The fifth archive (`rus.zip`) is
not shipped: its region files contain no terrain.

**Five maps, one lobby.** `start.sh` hosts chalet alone, which leaves the RANDOM
deployment card with a single map. Run `start-all.sh` from the same folder for
the full rotation: one lobby on 25566 plus a server per map (chalet 25565, yacht
25570, mall 25571, spawn 25572, house 25573), with the shared ticket secret and
ready markers written for you. `start.sh` now says so on boot.

**Fixed: the mod no longer crashes at launch.** The block-journal mixin (the one
that puts an authored map back after a round) was reading the client's mixin
refmap, so in a real remapped game it could not find `World#setBlockState` and
the client *and* the dedicated server died before the main menu. The common and
client mixins now have their own configs and refmaps, so the target resolves on
both sides. Every release up to 1.0.29 carries the bug: if you downloaded 1.0.29
or older, replace the jar (or the whole pack).

**Your class stays between rounds.** The class and the two guns you pick are
kept for the whole match: ready up once and later rounds start straight away
without reopening the loadout. A player who never picked, or who joined late,
still gets the screen, and the round starts as soon as they are ready too. To
change the pick later, press `L` in the three-second window before a round starts:
the screen reopens with the current class selected.

**One copy of each map on the server.** The four map archives now live only in
`config/tacticalmc/content/maps/`, which is also the map-authoring inbox; the
duplicate `mods/B4C/maps/` archives are gone, so the server download is smaller
and there is nothing to keep in sync by hand.

| Download | Use |
|---|---|
| `b4c-taxtixlemc2-__VERSION__.jar` | The mod, for an existing Fabric 1.20.1 instance. |
| `b4c-taxtixlemc2-__VERSION__-client-optimized.zip` | Prism/MultiMC instance with every mod from the original FPS Craft client. |
| `b4c-taxtixlemc2-__VERSION__-client.zip` | Prism/MultiMC instance, minimal: the gamemode and the four jars it needs. |
| `b4c-taxtixlemc2-__VERSION__-server.zip` | Prebuilt dedicated server: Fabric launcher, all shared mods, all four worlds, one copy of each map archive, and arena files validated on boot (chalet, mall, spawn and yacht ready). |
| `SHA256SUMS.txt` | Checksums of the jar and all three packs. |

Fabric Loader 0.16.14, Minecraft 1.20.1, **Java 17 or newer** (21 recommended).
The mod id is `tacticalmc`, the command namespace `/b4c` (the old `/fps` prefix is
alias), and the display name is **B4C TaxtixleMC**.

<details>
<summary><b>What changed in __VERSION__</b> (click to expand)</summary>

### An arena is ready only when it is walkable

The boot check no longer trusts a complete-looking arena. In the loaded level it
checks every spawn, the hostage and the extraction with real collision shapes,
confirms they sit inside the world border, and proves a walking route from the
attackers' spawn to the hostage and from the hostage to the extraction. A
failure is logged with the exact point and the reason, and the arena is written
back as not ready so the lobby refuses it. An arena in another level is
reported as not checked instead of being marked ready; switching `level-name`
and booting that level validates it.

The chalet points are now authored on the map's walkable floor at Y=120:
attackers start on the upper terrace, the hostage stands on the open middle
terrace, and the extraction is at the south end. The extraction circle also needs the carrier on
its floor now: a carrier above it or behind a wall no longer rescues.

The hostage is taken with **J**, by right-clicking it with an empty hand, or by
walking into it: a gun in the hand intercepts right-click for aiming and other
mods own some keys, so reaching the hostage always takes it. The server log now
records the find, the pickup, the carry (every five seconds with the distance
to extraction) and the rescue, and the round and match logs carry the reason
they ended.

After the podium the server disconnects every player and the client clears the
finished match from the lobby, so a new Quick Match opens a fresh connection
from the same client; before, players were left in the finished world and the
lobby sat on `MATCH FOUND // JOINING THE SERVER` forever.

### The launch crash

`tacticalmc.mixins.json` listed both the common `WorldMixin` and the five client
mixins, but its `refmap` pointed at `client-b4c-taxtixlemc2-refmap.json`. The
main annotation processor writes the common mappings to
`b4c-taxtixlemc2-refmap.json`, so in a production (intermediary) game the common
mixin had no mapping for `setBlockState(BlockPos, BlockState, int)`; Mixin
failed the injection and the game stopped with `Critical injection failure`.
Development runs use named mappings and never noticed.

The config is now split: `tacticalmc.mixins.json` carries `common.WorldMixin`
with the main refmap, and the client-only
`tacticalmc.client.mixins.json` carries the camera, connect, loading-terrain,
HUD and Tab-list mixins with the client refmap. The built jar was checked for
both configs and both refmaps, with the `WorldMixin` target mapped to
`class_1937.method_8652`/`method_30092`, and the released server pack was
started from the remapped jar.

### The class and guns are kept, and can still be changed

`MatchService` used to clear the ready set every time the round entered
`LOADOUT`, so every round reopened the loadout and asked for a class again. The
set is now cleared only when the match ends: the first READY applies to the
whole match, later rounds start immediately on the stored class and guns (also
after the sides swap), and only a player who never readied or joined late sees
the screen. The client also skips opening the screen for a player the server
already reports as ready, so it cannot flash up for one tick. A ready player is
not locked in: `L` (rebindable) reopens the loadout during LOADOUT and sends an
un-ready, and the server holds the early start for three seconds so the screen is
usable; the changed class and guns apply to that round.

### A spawn could be inside a wall

The floor probe read an unloaded chunk as air, so an authored spawn against a
wall was accepted and the player suffocated about 27 s into the round. Spawn
teleports now load the chunk before probing the floor, look above the authored
spot when snow or decoration buries it, treat snow layers and grass as
passable, and keep a cleared-spawn fallback for hand-authored maps. With the
chalet points authored on the interior floor at Y=120 the probe returns the
authored spot and the fallback does not run.

### The ragdoll mod is not shipped

EMC's Ragdolls turns a player death into its own `Give Up` bleed-out: the round
sits with a downed player who cannot respawn until the bleed-out ends, and the
kill reaches the match late or not at all. It is left out of the optimized
client and the server pack; the match's own killcam, death screen and podium
take over. The other cosmetic mods still travel with the optimized client, and
any of them can be removed from `mods/` the same way.

### A round cannot leave you on the loadout

The loadout clock always runs out, and the server now also tells every client to
close the loadout the tick `LOADOUT` becomes `LIVE`: a slow frame or a screen
opened from a stale snapshot can no longer leave a player standing blind while
the round is running. Spawn and respawn teleports look for the nearest floor
under the authored point, so a spot authored above the map's floor no longer
drops a player into the void; spectator and podium cameras keep their authored
height.

### One map copy, one inbox

The server pack wrote each of the four archives into both
`config/tacticalmc/content/maps/` and `mods/B4C/maps/`. The mod's map inbox is
now `config/tacticalmc/content/maps/` - the folder the GitHub sync already fills
and `/b4c maps` lists - and the pack writes each archive there exactly once.
`/b4c arena classify`, `/b4c setup new map` and the README all point at the same
folder, so an archive downloaded by the sync can be classified without copying
it anywhere.

### Release notes

This page is short by default: the changelog, install steps and verification
live in the expandable sections below.

</details>

<details>
<summary><b>Install and first run</b> (click to expand)</summary>

1. Client: Prism -> Add Instance -> Import from zip, then set the instance's
   Java to 17 or newer in Settings -> Java and launch.
2. Server: unzip, set `eula=true` in `eula.txt`, then `MEM=8G ./start.sh`
   (Windows: `start.bat`). All four worlds and their arena files are already
   installed; chalet, mall, spawn and yacht are validated and ready. The server starts on `chalet`. Join,
and as a player queue chalet in the B4C Lobby (the command needs a player's
world).
3. Another bundled map: set `level-name=<map-id>` in `server.properties`,
   restart, then queue `<map-id>` in the B4C Lobby.
4. A new map: put its `.zip` or world folder in
   `config/tacticalmc/content/maps/`, run `/b4c arena classify`, restart onto
   its world, then use `/b4c arena setspawn`, `intro pos`, `setworldborder` and
   `check`. The lobby refuses an un-checked arena.

Notes:

- The optimized client changes how some things feel (Better Combat melee,
  voice chat); any jar can simply be removed from `mods/`. The repository's
  `tacticalmc/pack/optional/` folder holds the ragdoll mod if you want to add it back.
- Music is client-side: `music/` is synced into
  `resourcepacks/B4C-TaxtixleMC-Music.zip` and plays in the background.
- Maps and music live in this repository - `maps/` and `music/`.

</details>

<details>
<summary><b>Earlier changes (1.0.29 and before)</b> (click to expand)</summary>

- **Queue that plays:** a queue that does not fill starts after
  `queueTimeoutSeconds` (30 s by default), maps are dealt from a shuffled bag
  that never repeats until the pool is empty, and a server only deals the maps
  its level can host.
- **Clean maps:** an authored arena journals every block a match changes and
  puts exactly those blocks back at the next round while the world stops saving
  for the whole match; the map on disk never changes.
- **Rounds and results:** best-of-three, a real podium finish that restores the
  map and frees the slot, VICTORY/DEFEAT and celebration screens without the
  score strip, clock or hotbar over them, and a winner who died in the last
  round still reads VICTORY.
- **Kits and loadout:** no building blocks, two frags and three stuns, a
  full-screen loadout with real weapon models, and primary/secondary weapon
  pickers whose highlight is the pick the server confirmed.
- **Two interfaces:** the reference **Video UI** (default) and the previous
  **Native UI**, switched in OPTIONS or with **F7**, stored in
  `config/tacticalmc-ui.json` (removed in 2.0.0: the mod ships the Video UI
  only).
- **Assists and ping:** the Tab roster's assists are real (5-second damage
  ledger), and PING distinguishes "no such player" (-1) from a real 0 ms ping.
- **Launchers:** `start.bat` is plain ASCII with Windows line endings and both
  launchers require a `MEM` value with a K/M/G suffix; the server pack's
  `start.sh`/`start.bat` accept Java 17 or newer.

</details>

<details>
<summary><b>Verification</b> (click to expand)</summary>

Every release is built by GitHub Actions: the jar and all three packs are
produced from the tag, the packs are opened and checked (exact jar counts, the
required and shared mods, one map archive per map), and `SHA256SUMS.txt` covers
the jar and each pack.

For this release the remapped jar was checked for both mixin configs and both
refmaps, and the built server pack was started from it to confirm the mixin
applies and the server reaches `Done`. The client pack was also launched as a
real 1.20.1 Fabric client: it reached the main menu, the B4C lobby found a solo
match through the queue with no server command, the round ran from the loadout
to `LIVE` and finished, and the player survived on the chalet surface. All four
worlds ship, and an arena is marked ready only when its loaded level validates
its points and walking routes; the server validates the level it starts on, so
each map validates on its own boot. All five maps have since been played
natively, hostage rescued on each. Each level still exposes one
playable arena. The
hardware-GPU path, the hostage rescue with defenders, and the killcam/podium
overlays remain unverified; remove any jar from the optimized client that
misbehaves.

</details>
