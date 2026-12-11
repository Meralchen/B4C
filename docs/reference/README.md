# Reference video — frame sheet

Source: the shared Google Photos album **"Melih B."** (one video, 9:01, January
2023), linked by Meralchen. The workspace had no video file, and `yt-dlp` cannot
read a Google Photos share page, so the original file was fetched from the
album's own media URL (`lh3.googleusercontent.com/...=dv`) and checked with
ffmpeg: **1920x1080, 30 fps, H.264, 9:01.09**.

The 108 stills in `video-frames/` are one frame every 5 seconds
(`f0001.jpg` = 0:00, `f0108.jpg` = 8:55), scaled down to 640x360 to keep the
checkout small (about 35 KB each, under 4 MB in total). Timestamps below
are `mm:ss` from the start of the video. The video file itself is not part of
the repository; the stills are the reference. The game is a Minecraft Java
hostage-rescue shooter with a custom menu, loadout, HUD and round loop; the
footage is the design target for B4C TaxtixleMC.

## What the footage shows, in order

| Frame | Time | What you see | UI / flow element |
|---|---|---|---|
| f0001 | 0:00 | Blurred dark forest behind a custom MULTIPLAYER menu | Title top-left, tabs PLAY/WEAPONS/CAREER/STORE, five grey stone buttons, Daily Challenges panel, map card, **MATCH FOUND** in cyan with a 3-2-1 bar |
| f0002 | 0:05 | LOADOUT, Attack side | "Attack" badge + "Rescue the hostage.", big LOADOUT title, five class buttons, Primary/Secondary/Gadgets cards, 3D operator |
| f0003 | 0:10 | LOADOUT, Assault picked | Selected class row, teammate heads on the class rows, weapon names under the silhouettes |
| f0004 | 0:15 | TAB scoreboard | Two team blocks, NAME / KDA / SCORE / PING, heads, 5v5 |
| f0005 | 0:20 | Snowy chalet, live round | Head strip, score plates, 2:55 clock, "5 vs 6" alive line, kill feed, hearts, armour, hotbar |
| f0006 | 0:25 | Killcam | Octagon scope, skull, victim name in red, KILLCAM label |
| f0007 | 0:30 | Snow roof | Ragdoll body, name tag, live HUD |
| f0008 | 0:35 | Pre-round stage | Two players on a podium-like stage, name tags |
| f0009 | 0:40 | Wooden house | Hostage marker, name tags, live HUD |
| f0010 | 0:45 | House interior | Player model with gun, name tag |
| f0011 | 0:50 | Stairs | Two players, name tags, HUD |
| f0012 | 0:55 | Corridor | Teammate outline (cyan), name tag |
| f0013 | 1:00 | Library room | Player, HUD |
| f0014 | 1:05 | House | "4 vs 4" alive line, kill feed |
| f0015 | 1:10 | Killcam | Interior replay, KILLCAM |
| f0016 | 1:15 | House | Red ragdoll, name tag |
| f0017 | 1:20 | Window | Large victim name overlay (killcam) |
| f0018 | 1:25 | Snow outside | Dead player, name tag |
| f0019 | 1:30 | Window | Player aiming, HUD |
| f0020 | 1:35 | Green-floor room | Red X marker (objective), HUD |
| f0021 | 1:40 | TAB scoreboard | 5v5, per-player score and ping |
| f0022 | 1:45 | Snow outside | "3 vs 2" alive line, "Hostage" tag |
| f0023 | 1:50 | Room | Hostage NPC with "!" marker |
| f0024 | 1:55 | Wooden interior | Player, HUD |
| f0025 | 2:00 | Snow | Teammate, HUD |
| f0026 | 2:05 | Interior | Player, HUD |
| f0027 | 2:10 | Snow street | Player on a roof, HUD |
| f0028 | 2:15 | Interior | CoolMatt22, HUD |
| f0029 | 2:20 | Corridor | Hostage marker, HUD |
| f0030 | 2:25 | Round end | **Round Lost** / **Team Eliminated**, white mixed-case type, no dim |
| f0031 | 2:30 | Round end | **FINAL KILL** banner over the last kill |
| f0032 | 2:35 | LOADOUT, Defend | "Defend" badge + "Defend the hostage.", Sniper picked |
| f0033 | 2:40 | LOADOUT, Defend | Sniper + machine pistol cards |
| f0034 | 2:45 | Live round | "! Defend the hostage." objective, 0:06, score 1 |
| f0035 | 2:50 | Stream overlay | Twitch frame around the game, follow goal |
| f0036 | 2:55 | Night map | Score 1 — 2:55 — 0 |
| f0037 | 3:00 | Night map | 1 — 2:50 — 0 |
| f0038 | 3:05 | Night courtyard | Red player, name tag |
| f0039 | 3:10 | Interior | Large "ObamaGaming" killcam name |
| f0040 | 3:15 | Interior | 0 — 2:35 — 1 |
| f0041 | 3:20 | Night exterior | Two name tags, HUD |
| f0042 | 3:25 | Interior | White flashbang wash |
| f0043 | 3:30 | Scope | "5 vs 5" alive line |
| f0044 | 3:35 | Corridor | 1 — 2:15 — 0 |
| f0045 | 3:40 | Interior | 1 — 2:10 — 0 |
| f0046 | 3:45 | Interior | Chat box, 1 — 2:05 — 1 |
| f0047 | 3:50 | Pool house | 1 — 2:00 — 1 |
| f0048 | 3:55 | TAB scoreboard | 1 — 1:55 — 0, team blocks |
| f0049 | 4:00 | Dark interior | "5 vs 4" alive line |
| f0050 | 4:05 | Interior | 0 — 1:45 — 1 |
| f0051 | 4:10 | Stream overlay | 1 — 1:50 — 0 |
| f0052 | 4:15 | Stream overlay | 1 — 1:45 — 0 |
| f0053 | 4:20 | Interior | 0 — 1:40 — 1 |
| f0054 | 4:25 | Killcam | 1 — 1:40 — 0 |
| f0055 | 4:30 | Flash particles | Player silhouette |
| f0056 | 4:35 | Mall interior | 0 — 1:25 — 1 |
| f0057 | 4:40 | Mall | 0 — 1:20 — 1 |
| f0058 | 4:45 | Mall | 0 — 1:15 — 1 |
| f0059 | 4:50 | Mall | "! Hostage found." alert |
| f0060 | 4:55 | Bedroom | Hostage on a bed, 1 — 1:05 — 0 |
| f0061 | 5:00 | Mall | "! Hostage taken." alert |
| f0062 | 5:05 | Pool house | 0 — 0:55 — 1 |
| f0063 | 5:10 | Interior | 0 — 0:50 — 1 |
| f0064 | 5:15 | Interior | 0 — 0:45 — 1 |
| f0065 | 5:20 | Mall | 0 — 0:40 — 1 |
| f0066 | 5:25 | Mall | "! Hostage taken." |
| f0067 | 5:30 | Night exterior | 1 — 0:25 — 0 |
| f0068 | 5:35 | Drone view | Overhead house, 0 — 0:20 — 1 |
| f0069 | 5:40 | Night | 0 — 0:20 — 1, kill feed |
| f0070 | 5:45 | Night | **FINAL KILL** banner |
| f0071 | 5:50 | Night | 1 — 0:15 — 1 |
| f0072 | 5:55 | Map intro | **YACHT / HOSTAGE**, ATTACKERS vs DEFENDERS, **ROUND 3**, 1-1 |
| f0073 | 6:00 | LOADOUT, Attack | Submachine gun, shotgun cards |
| f0074 | 6:05 | TAB scoreboard | 5v5, 1 — 3:01 — 1 |
| f0075 | 6:10 | Yacht deck | 1 — 3:01 — 1 |
| f0076 | 6:15 | Yacht pool | 1 — 2:56 — 1 |
| f0077 | 6:20 | Yacht interior | 1 — 2:51 — 1 |
| f0078 | 6:25 | Yacht interior | 1 — 2:46 — 1 |
| f0079 | 6:30 | Yacht lounge | 1 — 2:50 — 1 |
| f0080 | 6:35 | Yacht lounge | 1 — 2:45 — 1 |
| f0081 | 6:40 | Yacht lounge | 1 — 2:40 — 1 |
| f0082 | 6:45 | Yacht | 1 — 2:35 — 1 |
| f0083 | 6:50 | Pause menu | Back / Options... / Leave... over the blurred world |
| f0084 | 6:55 | Yacht corridor | 1 — 2:25 — 1 |
| f0085 | 7:00 | Ragdoll | "5 vs 4" alive line |
| f0086 | 7:05 | Yacht room | 1 — 2:15 — 1 |
| f0087 | 7:10 | Window | QuandaleDingle name tag |
| f0088 | 7:15 | Yacht lounge | 1 — 2:05 — 1 |
| f0089 | 7:20 | Killcam | 1 — 2:00 — 1 |
| f0090 | 7:25 | Yacht | 1 — 1:55 — 1 |
| f0091 | 7:30 | Yacht corridor | 1 — 1:45 — 1 |
| f0092 | 7:35 | Yacht | 1 — 1:40 — 1 |
| f0093 | 7:40 | Yacht | 1 — 1:35 — 1 |
| f0094 | 7:45 | Ragdoll | 1 — 1:30 — 1 |
| f0095 | 7:50 | Yacht | 1 — 1:25 — 1 |
| f0096 | 7:55 | Yacht | 1 — 1:20 — 1 |
| f0097 | 8:00 | Yacht | 1 — 1:15 — 1 |
| f0098 | 8:05 | Yacht | 1 — 1:10 — 1 |
| f0099 | 8:10 | Yacht | 1 — 1:05 — 1 |
| f0100 | 8:15 | Yacht | 1 — 1:00 — 1 |
| f0101 | 8:20 | Flash | 1 — 0:55 — 1 |
| f0102 | 8:25 | Yacht | 1 — 0:50 — 1 |
| f0103 | 8:30 | Killcam card | "Killed by: Faze_Nutsack" |
| f0104 | 8:35 | Yacht | 1 — 0:40 — 1 |
| f0105 | 8:40 | Yacht | 1 — 0:35 — 1 |
| f0106 | 8:45 | Yacht | 1 — 0:30 — 1 |
| f0107 | 8:50 | Yacht | 1 — 0:25 — 1 |
| f0108 | 8:55 | Winners stage | Five players in a row, name labels, "gg" in chat |

## The loop the footage proves

1. Menu → **Quick Match** → **MATCH FOUND** with a 3-2-1 bar.
2. **LOADOUT** for the side the server gave you (Attack or Defend), with five
   classes, one primary, one secondary and two gadgets.
3. **Map intro**: map name, mode, ATTACKERS vs DEFENDERS, round number and the
   series score.
4. **Live round**: head strip, score, clock, alive line, kill feed, hostage
   alerts, hearts, hotbar, name tags, teammate outlines.
5. **Killcam** on death, **TAB** scoreboard at any time.
6. **Round Lost / Round Won** with the reason, then **FINAL KILL**, then the
   next loadout.
7. After the last round, a **winners stage** with every player in a row.

## Where each element lives in the mod

| Footage element | Code |
|---|---|
| MULTIPLAYER menu, tabs, stone stack, map card | `ui/screen/TacticalLobbyScreen.java`, `ui/screen/LobbyChrome.java` |
| Title screen, lower-case footer, version line | `ui/screen/B4cTitleScreen.java` |
| MATCH FOUND 3-2-1 bar | `matchmaking/MatchCountdownScreen.java` |
| LOADOUT | `ui/screen/TacticalLoadoutScreen.java` |
| Map intro | `ui/loading/TacticalLoadingScreen.java`, `client/hud/Cinematics.java` |
| HUD strip, score, clock, alive line, feed, hearts | `client/hud/VideoHud.java` |
| TAB scoreboard | `client/hud/VideoTabBoardOverlay.java` |
| Killcam | `client/hud/CinematicOverlay.java`, `hud/KillcamPlayback.java` |
| Round end + FINAL KILL | `hud/RoundEndCard.java`, `match/RoundController.java` |
| Winners stage | `client/hud/PodiumPresentation.java`, `match/PodiumStageBuilder.java` |
| Operator console in the same language | `assets/tacticalmc/admin/console.html` |
