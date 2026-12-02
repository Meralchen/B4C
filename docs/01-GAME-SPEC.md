# FPS Craft - game specification

A complete 6v6 hostage-rescue first-person shooter inside Minecraft 1.20.1,
Fabric. Best of three, no respawn, every hit decided by the server.

## Teams and match

| | |
|---|---|
| ALPHA | attackers, blue `#3FA9E8` |
| BRAVO | defenders, red `#E24B4B` |
| Team size | 6 v 6 (12 seats) |
| Match | best of three, first to 2 round wins |
| Respawn | none. Death = spectate the rest of the round |
| Round clock | 3:00, displayed `m:ss` |

## Server state machine

One authoritative machine in `GameManager`:

```
QUEUE ──12 players / queue timeout / ticket / /fps start──> MATCH_FOUND (60 t, 3 s)
MATCH_FOUND ──> MAP_INTRO (80 t, 4 s)
MAP_INTRO   ──> LOADOUT (200 t, 10 s; starts at 0 regardless)
LOADOUT     ──> LIVE (3600 t, 3:00)
LIVE        ──> ROUND_END (140 t, 7 s)      on elimination / rescue / timeout
ROUND_END   ──> LOADOUT                     next round
ROUND_END   ──> MATCH_END (120 t, 6 s)       when a side reaches 2
MATCH_END   ──> CELEBRATION (460 t, 23 s)
CELEBRATION ──> QUEUE
```

`/fps stop` returns to QUEUE from any phase. Joining during `LIVE`,
`ROUND_END`, `MATCH_END` or `CELEBRATION` puts the player in spectator mode,
looking at the arena, and they queue for the next match.

## Round flow

1. **QUEUE** - matchmaking card: N/12, 6v6, mode, command hints.
2. **MATCH_FOUND** - 3 s cyan overlay with a countdown digit between two bars.
3. **MAP_INTRO** - 4 s card: map name in orange, mode, ATTACKERS vs DEFENDERS
   bar, squad portraits; the card peels back at the end to show the squad
   standing on the spawn pads.
4. **LOADOUT** - 10 s; the screen opens for a player who is not ready yet.
   The player picks a class and the primary/secondary in its panels, and the
   round goes live when the clock runs out, or earlier once every team player is
   READY. A READY is kept for the whole match, so the class and guns carry into
   the next round (also after the side swap) without asking again; only a player
   who never readied, or joined late, sees the screen. For the first two seconds
   a ready player can press the loadout key (`L`) to reopen the screen, un-ready
   and change the pick before the round starts.
5. **LIVE** - spawns, kits, hostage, "TIME: 3:00" banner.
6. **ROUND_END** - 7 s result over the live world with the HUD still visible.
7. **MATCH_END** - 6 s VICTORY/DEFEAT over the winning line-up.
8. **CELEBRATION** - 23 s podium, dancing winners, orbiting camera, letterbox.

## Objective (hostage rescue, Chalet)

* The hostage is an invulnerable, silent, no-AI, glowing Villager named
  `Hostage` in the central oak cabin.
* The first attacker within 7 blocks triggers `Hostage found.` + a pickup sound.
* Right-click the hostage: `Hostage taken.`, the NPC is removed, the carrier
  glows for 2 minutes, the objective flips to `! Extract the hostage.`
  (defenders: `! Stop the extraction.`).
* Carrier dies: the hostage drops where they fell and can be picked up again.
* Carrier inside the 3.5-block lime circle on the east pad: `Hostage Rescued.`

Win conditions, checked every tick of LIVE:

| Condition | Winner | Reason string |
|---|---|---|
| all defenders dead | ALPHA | `TEAM ELIMINATED` |
| all attackers dead | BRAVO | `TEAM ELIMINATED` |
| both sides dead | BRAVO | `TEAM ELIMINATED` |
| hostage extracted | ALPHA | `HOSTAGE RESCUED` |
| clock reaches 0:00 | BRAVO | `TIME EXPIRED` |

## Classes

| Class | Primary | Secondary | Gadgets |
|---|---|---|---|
| Assault | AK-47 | Glock-18 | Frag x2, Stun x3 |
| Recon | M4A1 | Glock-18 | Frag x2, Stun x3 |
| Assassin | Vector | Glock-18 | Frag x2, Stun x3 |
| Sniper | AWP | Glock-18 | Frag x2, Stun x3 |
| Heavy | Heavy Rifle | SPAS-12 | Frag x2, Stun x3 |

Kits carry no building blocks: no planks, no barricades. The hotbar is the
primary, the secondary, the two gadget stacks and reserve ammo.

## Weapons

All hitscan, all server-authoritative, ammo on the item (NBT `Mag`/`Reserve`).

| Weapon | Damage | RPM | Mode | Mag/Res | Spread | Recoil | Range | Reload | Headshot |
|---|---:|---:|---|---|---|---:|---:|---:|---:|
| AK-47 | 26 | 600 | auto | 30/90 | 1.15 | 2.2 | 90 | 2.4 s | x2 |
| M4A1 | 22 | 750 | auto | 30/90 | 0.90 | 1.5 | 85 | 2.2 s | x2 |
| Vector | 16 | 1100 | auto | 25/100 | 1.60 | 1.0 | 55 | 1.9 s | x1.8 |
| Heavy Rifle | 34 | 500 | auto | 20/80 | 1.10 | 3.0 | 100 | 2.8 s | x2 |
| AWP | 110 | 45 | bolt | 5/25 | 0.05 | 6.0 | 200 | 3.6 s | x2.5 |
| SPAS-12 | 12 x 8 pellets | 90 | pump | 7/28 | 6.0 | 4.5 | 25 | 4.0 s | x1.5 |
| Glock-18 | 20 | 400 | semi | 17/51 | 1.50 | 1.6 | 50 | 1.6 s | x2 |

* Headshot: hit point above `target.y + height * 0.72`.
* No wall penetration: a block raycast clips the bullet before any entity test.
* Tracer particles every 4 blocks out to 60.
* Muzzle flash (flame + smoke) and a client-side camera kick.
* Hold right mouse for automatic fire; the server accumulates fractional RPM so
  750 and 1100 rpm are exact averages, not rounded to 20-tick cooldowns.

## Grenades

| Gadget | Fuse | Effect |
|---|---|---|
| Frag | 45 ticks | ~42 damage at the centre, linear falloff to 6 blocks, no block damage |
| Stun | 35 ticks | no damage; Blindness 3.5 s, Nausea 5 s, Slowness 2.5 s within 8 blocks |

## Killstreak, score, ping

* Kill: +100, KDA tracked per round and match.
* 3 kills in a round: `Drone unlocked.` +50 score. `G` deploys a forward camera
  anchor for 8 s, once per round.
* PING is red above 120 ms on the TAB board.

## Controls

| Input | Action |
|---|---|
| right mouse | fire (hold for auto) |
| shift | ADS, FOV x0.55 |
| R | reload |
| G | drone |
| TAB (held) | scoreboard |
| 1-9 / mouse wheel | hotbar |

## Arena

`/fps start` builds the procedural Chalet 12 blocks from the first player:
44x28 snow yard, stone-brick perimeter with a glass band, spruce roof, an 11x9
oak hostage cabin in the centre, blue spawn pads south, red north, a lime 3.5
block extraction pad east, a quartz podium south, and sea-lantern lighting.

`/fps arena` re-centres/rebuilds it. `/fps arena load <name>` imports an authored
arena from `config/fpscraft/arenas/<name>.json` (format in `07-ARENAS.md`).
