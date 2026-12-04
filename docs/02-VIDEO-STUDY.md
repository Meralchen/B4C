# 02 - Video study

The reference footage was obtained (see `docs/reference/frames/README.md`): 9:01,
1920x1080, 30 fps. All 16,231 frames were extracted and scanned; the frames below
were re-extracted at the times quoted here.

## What the footage is

A produced 6v6 hostage-rescue session with a **custom multiplayer front end**, three
maps and a full match flow. It is far more than a HUD skin: the lobby is its own
screen with tabs, the map rotation covers Chalet, House and Yacht, and the round
carries killcam, death markers and killstreaks.

## Timeline (verified frame by frame)

| Time | Frame content |
|---|---|
| 0:00 | Vanilla main menu, then join |
| 0:01 | **Custom MULTIPLAYER lobby**: tabs `PLAY / WEAPONS / CAREER / STORE`; left column `Quick Match` (with the map thumbnail), `Deathmatch`, `Competitive`, `Practice Range`, `Custom Game`; right column `Daily Challenges` with progress bars (e.g. "Get 10 eliminations"), a `New Map: Subway` card; top right the level badge `1`, the player head and the username |
| 0:02 | The same lobby with a centred `MATCH FOUND` banner and a `3` countdown |
| 0:04 | `CHALET` / `HOSTAGE` map splash over the snowy chalet |
| 0:07 | Full intro card: `CHALET`, `HOSTAGE`, `ATTACKERS` (blue sword) `vs` `DEFENDERS` (red rook), `HOSTAGE`, `Quick Match` |
| 0:15 | Pre-round spawn: large nameplates over two players, `Eliminated` text, permanent strip already visible |
| 0:17 | **Tab held**: roster with `NAME / KDA / SCORE / PING` for both teams, heads, scores `0 - 0`; the top strip stays visible behind it |
| 0:25 | `KILLCAM` band over the killer's first-person view |
| 0:35 | Death marker in world space: a **skull icon + the dead player's name** (`QuandaleDingle`) and a number |
| 0:45 | Live round, permanent strip reading `2:33` |
| 1:51 | A `Hostage` **waypoint pin drawn through the wall**, the hostage held in the cabin, chat bottom left |
| 2:22 | Lootable corpse chest and a `Grenade` pickup prompt - dropped weapons/ammo on death |
| 2:34 | `HOUSE` / `HOSTAGE` intro at night - a second map |
| 4:00 | `Drone unlocked!` killstreak banner with a kill feed entry |
| 4:55 | A **ragdolled player body** collapsed against a bed |
| 5:56 | `YACHT` / `HOSTAGE` intro - a third map, a superyacht at sea |
| 7:39 | `Hostage` neon sign, an elimination, kill feed; round clock `1:44` |
| 8:50 | Yacht interior, round clock `0:33` |

## HUD, as measured

1. **The score strip is permanent.** Six heads per side flush to the top edge, the
   attacker score, the round clock and the defender score between them. It is on
   screen in every live frame (`0:15`, `0:45`, `1:51`, `2:22`, `4:00`, `7:39`,
   `8:50`) and it stays visible while the Tab roster is open (`0:17`).
   *Correction:* an earlier revision of this document claimed the strip only
   appeared while Tab was held. That was wrong, and the implementation was changed
   back to a permanent strip with Tab adding the roster.
2. **Tab adds the detailed roster**, not the strip: `NAME`, `KDA`, `SCORE`,
   `PING ms`, both teams in colour, heads beside the names.
3. **The objective is top left**: a cyan `Attack` chip with a tick and
   `Rescue the Hostage` under it. The loadout screen uses the same chip, larger.
4. **Waypoints are drawn through walls**: a pin, a label (`Hostage`) and a range.
5. **Death markers**: a skull and the dead player's name float at the elimination
   spot.
6. **The hotbar is large** (about 28% of the frame width) and holds a rifle, a
   pistol, two grenade stacks and ammunition - **no planks**.
7. **Banners** are plain white text with a hard shadow: `FINAL KILL`,
   `Round Won` / `Enemies Eliminated`, `KILLCAM`, `Drone unlocked!`.

## Match flow, as observed

Lobby -> `MATCH FOUND` 3-2-1 -> map splash (`CHALET` / `HOUSE` / `YACHT` /
`MALL` / `SPAWN`) ->
loadout -> live round (3:00 clock, `2:33` seen) -> round end -> killcam. Scores are
per team and persist across rounds (`0 - 1`, `1 - 1` visible).

## What this project implements, and what it does not

Implemented: loadout with five classes, best-of-three hostage loop, permanent head
strip, Tab roster, objective chip, native through-wall pins, kill feed, round
banners, killcam band, CGM-built loadouts, the custom heart row and crosshair,
and all five arena cards (chalet, house, mall, spawn, yacht) plus RANDOM.

**Implemented** (verified in a real client, see `evidence/`): the custom
`MULTIPLAYER` lobby with its `PLAY / WEAPONS / CAREER / STORE` tab row (only PLAY is
live; the other three are muted placeholders), `Quick Match` and the daily-challenge
panel; the `MATCHMAKING` screen (`6 v 6 - HOSTAGE RESCUE - BEST OF THREE`, `0/12`);
the loadout screen; best-of-three hostage rounds with passive bot fill to six a
side; score strip, Tab roster, objective chip, through-wall pins, kill feed, round
banners, killcam band, the fixed-anchor drone camera and CGM-built loadouts.

**Not implemented** (observed in the footage, listed so the gap is explicit):
`Deathmatch` / `Competitive` / `Practice Range` / `Custom Game` (muted
`COMING SOON` rows); a flyable drone (the camera rides a fixed anchor); the RPG
killstreak; a real ~6 s killcam *replay* (this project shows a band and a camera
cut, not a replayed track); dropped-weapon pickups; the skull death marker; and
ragdoll corpses. Ragdolls are not bundled and this mod does not draw them.

![Lobby, first launch](screenshots/video-lobby.png)
![Loadout, live on a dedicated server](screenshots/video-loadout.png)

## Mods visible in the footage

| Evidence | Mod |
|---|---|
| Firearm models, magazines, scopes, dyed guns, rocket launcher | MrCrayfish's Gun Mod (Fabric port) |
| Bodies collapsed as props | a ragdoll mod (`EMC's Ragdolls` is the confirmed 1.20.1 Fabric option; Physics Mod also has player ragdolls but only secondary sources cover 1.20.1) |
| Labelled objective pin through walls | a waypoint mod; this project draws its own pins instead |
| `WE`-style bulk builds | WorldEdit 1.20.1 Fabric |

## What cannot be confirmed from pixels

* The GUI scale of the recording, so sizes here are proportions.
* Which specific waypoint/ragdoll build is installed.
* Whether `playerAnimator` is present - it animates players, it does not ragdoll
  them, so the corpses in the frames must come from another mod.
