# 02 - Video study

The reference footage was obtained (see `docs/reference/frames/README.md`): 9:01,
1920x1080, 30 fps. Every one of its 16,231 frames was extracted and scanned, and
the frames that matter are committed under `docs/reference/frames/`.

## What the footage is

A first-person 6v6 round on a chalet-style house map. One side attacks and has to
reach a hostage held inside; the other side defends. Rounds are short - the clock
in the frames reads `2:48`, `2:23`, `1:53`, `1:12`, `0:52`, `0:32`, `0:22` and
`0:14` - and the match runs to a score line of `2 - 0`.

## Timeline of UI states

| Time | State |
|---|---|
| 0:00 - 0:07 | Vanilla main menu, then joining the server |
| 0:08 | Loadout screen: `Attack` chip, `Rescue the hostage.`, `LOADOUT`, five classes, weapon panels, 3D operator |
| 0:20 onward | Live round: objective line top left, `Hostage` waypoint pin through walls |
| 2:20 | `FINAL KILL` banner on the last elimination of a round |
| 4:20 | `KILLCAM` band after the local player dies |
| 5:40 | Tab held: head-icon score strip and roster |
| 8:20 | `Round Won` with the subtitle `Enemies Eliminated` |

## HUD, as measured

1. **There is no permanent score bar.** The head/timer/score strip at the top of
   the screen appears while Tab is held and disappears when it is released. This
   corrects the first implementation, which drew the strip permanently.
2. **The Tab strip** puts six heads of the attacking side flush against the top
   edge, then the attacker score, the round clock, the defender score and six
   defender heads. Dead players' heads are darkened in place.
3. **The objective is top left**, not centred: a cyan `Attack` chip with a tick,
   then `Rescue the Hostage` in white beneath it. The loadout screen uses the same
   chip, larger, with `Rescue the hostage.` under it.
4. **Waypoints are drawn through walls**: a pin head, a stem and a label
   (`Hostage`), with the range to it. This is the waypoint-mod behaviour the
   player asked for; the mod itself could not be identified from pixels alone, so
   the mod draws its own equivalent.
5. **The hotbar and hearts are large.** The hotbar spans roughly 28% of the frame
   width, which is vanilla's 182 px bar at twice the usual UI size on a 1280-wide
   canvas. The first implementation drew it at 1x.
6. **No planks.** The hotbar holds a rifle, a pistol, two grenade stacks and
   ammunition; the barricade plank stacks the first implementation issued are not
   in the footage and were removed from the kit.
7. **Banners are plain white text with a hard shadow**: `FINAL KILL`,
   `Round Won` / `Enemies Eliminated`, `KILLCAM`.

## Mods visible in the footage

| Evidence | Mod |
|---|---|
| Distinct firearm models, magazines, ammo counters, scopes mounted on rifles, a purple-dyed gun | MrCrayfish's Gun Mod (Fabric port), see `docs/14-MODS-AND-CGM.md` |
| Labelled objective pin drawn through walls | a waypoint/minimap mod; the gamemode now draws its own pins so no specific mod is required |
| Bodies falling and staying as props after death | a ragdoll mod; `EMC's Ragdolls` is the 1.20.1 Fabric candidate |
| Large flat builds that look edited in bulk | WorldEdit (`WE`) is the usual tool for this; not confirmable from pixels |
| Head-icon Tab strip, class screen, banners | the gamemode's own HUD, not a stock mod |

## What still cannot be verified from the frames

* The exact GUI scale of the recording, so all sizes here are proportions, not
  guaranteed pixel-identical values.
* Which waypoint mod and which ragdoll mod are installed; only the behaviour is
  observable.
* The full class kit beyond the visible hotbar, and the exact CGM attachment on
  each class primary (the Sniper's scoped rifle is visible, its scope model is
  not readable at this distance).
