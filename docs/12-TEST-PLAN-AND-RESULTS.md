# 12 - Test plan and results

Environment: Linux (2 vCPU, 3.9 GB RAM), Temurin JDK 21.0.13, Gradle 8.8,
Minecraft 1.20.1, Fabric Loader 0.16.14, Fabric API 0.92.2. Server on
`127.0.0.1:25565` (`online-mode=false`); client under Xvfb 1280x720 with Mesa
llvmpipe (no GPU). Every result below was produced on this machine; nothing is
copied from another run.

## Automated checks

| # | Check | Command | Result | Evidence |
|---|---|---|---|---|
| 1 | Clean build, both source sets | `cd mod && ./gradlew --no-daemon build` | pass, `BUILD SUCCESSFUL`, jar 1.0.0 | `mod/build/libs/fpscraft-1.0.0.jar` |
| 2 | Mixin refmaps resolve | inspect jar | pass: main `fpscraft-refmap.json`, client `client-fpscraft-refmap.json` with all 8 injections mapped | `unzip -p ... client-fpscraft-refmap.json` |
| 3 | Server boots with the mod | `java -Xms512M -Xmx1100M -jar fabric-server-launch.jar nogui` | pass, `Done (3.1s)!`, `fpscraft loaded` | `server/server.log` |
| 4 | `/fps solo` starts a 12-seat match | client harness sends it | pass: `/fps start request from Dev seats=12`, 11 bots placed | `server/server.log` (`MAP_INTRO: 11 bots placed`) |
| 5 | Ten-frame capture at 1280x720 | `-Dfpscraft.capture=true -Dfpscraft.captureW=1280 -Dfpscraft.captureH=720` | pass, 10/10 frames, exit code **0** | `evidence/captures/capture.log`, `.work/client.exit` |
| 6 | Ten-frame capture at 1920x1080 | same with `-Dfpscraft.captureW=1920 -Dfpscraft.captureH=1080` | pass, 10/10 frames, framebuffer 1920x1080 | `evidence/captures-1920/capture.log` |
| 7 | Every frame is the exact framebuffer size | `file evidence/captures*/*.png` | pass: 1280x720 and 1920x1080, no GUI-scaled upscale | see comparison doc |
| 8 | HUD anchors scale by fractions | visual comparison of 02/06 at both sizes | pass: 1.5x uniform scale, centred, no clipping of the HUD canvas | `evidence/comparisons/02-live-1280-vs-1920.png` |
| 9 | Round result reaches the client | `/fps endround alpha` | pass: ROUND WON, `TEAM ELIMINATED`, score 1-0, ROUND 1 | `07-round-end.png` |
| 10 | Vanilla HUD is replaced | live frames | pass: no vanilla hearts/hotbar/crosshair/XP outside the FPS canvas; vanilla status bars suppressed | `02-hud-live.png` |

## What the frames show

| Frame | Verified content |
|---|---|
| `00-queue-real` | QUEUE phase, N/12 counter, command hints, arena visible behind |
| `01-main-menu` | FPS menu with MULTIPLAYER / playlist tabs / daily challenges / new map |
| `02-hud-live` | LIVE: team strip 0-0, 6/6 alive, `TIME: 3:00`, objective pill, hearts, armour, hotbar, ammo 30/90, crosshair |
| `03-match-found` | MATCH FOUND overlay with countdown digit and two cyan bars |
| `04-map-intro` | CHALET card, 6+6 squad portraits, ATTACKERS/DEFENDERS bar |
| `04b-squad-intro` | card peeling up, arena and spawn pads behind |
| `04c-squad-behind` | card fully gone, arena establishing shot |
| `05-loadout-screen` | five classes, primary/secondary/gadget panels, 3D operator, 10 s countdown |
| `06-scoreboard` | TAB board: NAME/KDA/SCORE/PING for 12 players, dimmed frame |
| `07-round-end` | ROUND WON, TEAM ELIMINATED, 1-0, round number, HUD still visible |

## Negative and adversarial checks

These are required by the brief's server-authority rules. The code paths exist
and are listed here, but they were **not** exercised by an automated test in this
pass, because that needs two scripted clients or a unit harness around
`GunServer`; they are not claimed as verified:

| Behaviour | Implementation | Status |
|---|---|---|
| Friendly fire rejected | `GunServer.fire` returns before damage when `shooter.team == target.team`; a hit on a teammate plays no hit marker | not exercised |
| Dead shooter cannot fire | `GunServer.tickServer` skips `MatchPlayer.alive == false`; death also switches the player to spectator | not exercised |
| Client cannot assert a hit | There is no hit C2S packet; hits are raycast from the player's rotation on `Item#use` | by construction |
| Mid-round join spectates | `GameManager.onJoin` during LIVE/ROUND_END/MATCH_END/CELEBRATION → spectator + queue for next match | not exercised |
| Blocking stops bullets | Block raycast before entity raycast in `GunServer` | not exercised |
| Full best-of-three | Match end at 2 round wins, celebration, back to QUEUE | match end and celebration reached in the capture run (round 1 and round 2 ended by the host hook, 2-0); not played to a win by combat |

Manual verification protocol for the unexercised rows (needs two clients):

1. Start the server, run `/fps solo`; put one client on each team.
2. Attacker shoots a teammate: health must not change, shooter must not get a
   hit marker, victim must not get a hit sound.
3. Kill a player, then send right-click from the dead client: no shot particles,
   no damage.
4. Join a third client during LIVE: it must be spectator and see the arena.
5. Play two rounds; on the second win the match-end screen must show and the
   celebration must follow, then the queue must return.

## Second pass (after the review)

* `/fps stop` and `/fps arena` now require permission level 2; `/fps endround`
  requires level 2 **or** the player who started the current match (the capture
  harness is the host). A normal player can no longer end or stop a match.
* The HUD snapshot now carries the player's kept class, so the loadout screen
  opens on the class the server kept instead of always highlighting Assault.
* The ammo block is a dark panel in the bottom-right (`AK-47`, `30`, `/90`),
  readable on snow; it was previously bare text at the very edge of the frame.
* The capture harness grew a `-Dfpscraft.naturalRound=true` mode (no
  `/fps endround`) and `08-match-end`; both were exercised:
  `evidence/logs/capture-natural.log` shows `TIME EXPIRED 0-1 at 3602 ticks`,
  and `08-match-end` shows `VICTORY 2-0`.
* Both 11-frame sets were recaptured after these changes; client exit status 0
  for each (`evidence/captures/client.exit`, `evidence/logs/client-exit-1280.txt`,
  `client-exit-1920.txt`).
* The round banner now prints the live timer (`TIME: 2:58`) instead of a fixed
  `TIME: 3:00`; the captured `02` frame is at 3:00, so its pixels are unchanged.

Still not exercised automatically: friendly fire, dead-shooter shot, fake hit,
block occlusion, mid-round spectate and a two-human round. The manual protocol
above remains the way to close them.

## Limitations of this pass

* The reference video was not downloadable; no frame is compared against it
  (`02-VIDEO-STUDY.md`). HUD numbers are the brief's, with derived pixel offsets.
* The client ran on llvmpipe at ~3-8 fps. That is enough to render and capture
  the HUD correctly, and the frame guard makes captures timing-safe, but it is
  not a gameplay-performance measurement.
* The screenshots in this section show one player plus bots; the two-human
  session is recorded under "Native two-client session, 2.0.0" below.
* `04c` is an arena shot, not a squad close-up: the bots are out of frame from
  that orbit angle (recorded in `DECISIONS.md`).

## Native two-client session, 2.0.0 (2026-12-03)

Two native Fabric clients were launched from
`b4c-taxtixlemc2-2.0.0-client-optimized.zip` against the released
`b4c-taxtixlemc2-2.0.0-server.zip` started by its own `start-all.sh` (lobby
25566; chalet 25565, yacht 25570, mall 25571, spawn 25572). No command was typed
into either server: every step below came from the mod's UI, driven by a screen
reader that presses the same keys a player does.

* Main menu -> Multiplayer -> Proceed -> B4C Lobby -> FIND MATCH.
* RANDOM formed a match on the mall; the deployment card then selected chalet,
  spawn and yacht explicitly (CLICK TO CYCLE), and each formed a match on the
  selected map, so both the random rotation and an explicit pick work.
* Every arriving client was accepted by the game server
  (`Match <id> started from a queue ticket on <map>`). This needed two fixes:
  a server that also hosts the lobby validated tickets by the client's UUID
  instead of the signed claims (offline mode derives a different UUID), and the
  handoff compared the arena world id with level.dat's display name
  ("Frutiger Aero Mall" vs `frutiger-aero-mall-1-1`).
* Hostage objective, from the server logs of the same run:

```
chalet    PlayerTwo picked up the hostage
          PlayerTwo is carrying the hostage (26 blocks from extraction)
          PlayerTwo is carrying the hostage (7 blocks from extraction)
          PlayerTwo rescued the hostage
          Round 1 ended: ALPHA won (HOSTAGE RESCUED)
          Match ... ended after round 2 (HOSTAGE RESCUED)
mall      PlayerTwo rescued the hostage
          Round 3 ended: ALPHA won (HOSTAGE RESCUED)
          Match ... ended after round 3 (HOSTAGE RESCUED)   [VICTORY 3-1]
spawn     PlayerTwo rescued the hostage
          Match ... ended after round 2 (HOSTAGE RESCUED)
yacht     PlayerTwo rescued the hostage
          Round 2 ended: ALPHA won (HOSTAGE RESCUED)
```

The yacht's deciding round was lost to the clock (the test driver walked into
the glass room instead of around it), so that match ended 1-2; the objective
itself completed there and the round was won by the rescue.

### Default single-server launch

The released server pack was also started the way a player starts it: unzip,
`eula=true`, `start.sh`, no `start-all.sh`, no hand-written config. The
coordinator generated a ticket secret, saved it to `config/tacticalmc.json`, and
two queue joins produced a `match_found` payload whose token verified with that
saved secret (`TICKET_ACCEPTED DEFENDERS chalet TicketTwo`). Before this pass the
secret lived only in memory, so the same server rejected its own tickets with
"that match ticket has expired".

### Two-client re-run on the handoff fix

Two clients from `b4c-taxtixlemc2-2.0.0-client-optimized.zip`, driven only
through the UI (title, Multiplayer, B4C Lobby, FIND MATCH), were matched 1v1 on
Frutiger Aero Mall from RANDOM. Both seats were filled for both rounds, and the
hostage was rescued before the clock:

    Round 1 live on frutiger-aero-mall-1-1 (1 attackers, 1 defenders)
    PlayerOne rescued the hostage
    Round 1 ended: ALPHA won (HOSTAGE RESCUED)
    Round 2 live on frutiger-aero-mall-1-1 (1 attackers, 1 defenders)

Both HUDs showed the scoreboard, the hostage and extraction markers and the
ATTACK / DEFEND objective lines. The build before this run seated the second
player as a spectator (`1 attackers, 0 defenders`), so this is the check that
the ticket a player is handed survives the jump from the lobby to the game
server.

### Build f3319834: RANDOM plus all four maps, 2-0 by rescue

The last defect this pass fixed was in the client handoff: the ticket the
countdown connects with could be dropped between the dealt match and the arena,
so a queued client sometimes joined the right server with no seat, no HUD and
no ticket. The countdown now keeps its own copy of the ticket and only clears it
after the server has been handed it.

Everything below was played on build `f3319834` (tag `28f96ea`), which was the
release at the time; the occupancy fix below replaced it with `1a855c0c`. It was
played, in
this order, by two native clients (X displays `:120` and `:121`) started from
`b4c-taxtixlemc2-2.0.0-client-optimized.zip` with the server stack from
`b4c-taxtixlemc2-2.0.0-server.zip` and `start-all.sh`. Every step was a mouse
click or a key press on the game's own screens; no server command was typed.

| Match | Chooser label | Round 1 | Round 2 | Match end |
| --- | --- | --- | --- | --- |
| `c06c198e` | RANDOM (dealt yacht) | pickup 08:55:01, rescue 08:55:13 | pickup 08:55:40, rescue 08:55:51 | 08:55:58, HOSTAGE RESCUED |
| `894279af` | FRUTIGER AERO MALL | pickup 08:59:37, rescue 08:59:58 | pickup 09:01:33, rescue 09:01:52 | 09:01:59, HOSTAGE RESCUED |
| `18bcd8c2` | CHALET | pickup 09:04:27, rescue 09:04:40 | pickup 09:05:04, rescue 09:05:16 | 09:05:23, HOSTAGE RESCUED |
| `d01c914d` | FRUTIGER AERO SPAWN | pickup 09:07:57, rescue 09:08:12 | pickup 09:08:40, rescue 09:08:55 | 09:09:02, HOSTAGE RESCUED |

All four servers wrote the same boot verdict for their own level
(`B4C arenas: 1/4 ready and validated on level '<map>'; 0 not validated on
another level`), and the coordinator reported the same four maps in `/health`:
chalet, gta-5-galaxy-super-yacht, frutiger-aero-mall-1-1, frutiger-aero-spawn.

The deployments are explicit: the chooser remembers the last label between
lobby visits, so the screenshot of the card before each queue (`final-rand.png`,
`final-mall-card.png`, `final-chalet-card2.png`, `final-spawn-card.png`) is the
proof of which label was picked. The yacht extraction moved from the far bow to
the fight deck at `[-109,124,121]`; both yacht rounds above were carried and
rescued there in about twelve seconds, where the old point produced two
`TIME EXPIRED` losses with the carrier forty blocks away.

Evidence files live in `.work/ship/evidence/final/` (one log per map with the
formed, live, pickup, rescue and match-end lines, plus the chooser and gameplay
screenshots). The worktree is clean; `.work/` is ignored scratch space.

### Build 1a855c0c: one match per server, and the replay on that build

The first audit of `f3319834` reproduced the failure the mission was about: with
one match already live, a second queue formed a second match on the same game
server, and the arriving player stood in that world with no seat, no HUD and no
way back until the other match ended. Three changes fix that:

* a game server reports the match it is playing (`POST /arena/busy` with the map
  and match id) and reports it free when the match stops, so the coordinator
  knows which ports are occupied (`/health` now shows `busy`);
* `formMatch` refuses a busy port, so a second group is dealt a free map or
  waits, instead of being sent into someone else's match;
* the client marks itself in-match only when match state arrives, and a ticket
  the arena never acknowledges leaves the arena with a message instead of
  standing there; a solo queue no longer starts a one-sided round.

Everything below was played on `1a855c0c` (the jar on the release page now),
from the published server pack through `start-all.sh` and the optimized client
pack, with two native clients on `:120` and `:121`. Every step was a click or a
key press on the game's own screens; no server command was typed.

| Match | Chooser label | Rounds | How it ended |
| --- | --- | --- | --- |
| `0a146c71` | RANDOM (dealt chalet) | 2 | 2-0, both rescues, ended 09:33:18 |
| `0a79f799` | CHALET | 2 | 2-0, both rescues, ended 09:57:24 |
| `e96ccb7d` | GTA 5 GALAXY SUPER YACHT | 3 | 2-1, rounds 2 and 3 rescued, ended 09:45:30 |
| `43958907` | FRUTIGER AERO MALL | 2 | 2-0, both rescues, ended 10:10:57 |
| `d75f74ea` | FRUTIGER AERO SPAWN | 2 | 2-0, both rescues, ended 10:05:56 |

The occupancy rules were exercised in the same session: while `0a146c71` was
live on chalet, `/health` reported `busy: ["0a146c71-..."]`, two further queue
joins were dealt `frutiger-aero-spawn` instead of the busy port, and chalet was
reported free again at 09:33:47 when the podium ended. Those two extra joins
were sent as POST /queue/join probes, not typed into the game; every match in
the table above was played through the UI. While a group waits on a busy map
the coordinator holds formation, so the lobby's countdown sits at zero until
the map frees; the queue is kept and the match starts then.

One honest rough edge: in the yacht's first round the carrier reached five
blocks from extraction and stopped there until the clock ran out, because the
marker follower walked into the yacht's rail. The next two rounds on the same
server were carried and rescued on the same extraction point, so the map works;
the stalled approach is the test driver, not the game, and a human can walk
around a rail.

Evidence: the chooser screenshots are `h-chalet-card.png`,
`h-mall-card3.png`, `h-spawn-card2.png`, `g-yacht-card2.png` and the RANDOM run's
`g-rand-pick.png`. `.work/ship/evidence/final2/` keeps the chalet, mall and
spawn arena logs from this session (the live, pickup, rescue and match-end
lines); the yacht log from the same session was lost when the stack was
restarted for the occupancy test, so the yacht match `e96ccb7d` is recorded here
from the live run rather than from a file. The earlier yacht run with the same
geometry is preserved in `.work/ship/evidence/` from build `f3319834`. The
worktree is clean and `.work/` is ignored scratch space.
