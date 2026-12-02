# B4C TaxtixleMC __VERSION__

A 6v6 tactical hostage-rescue FPS for Minecraft 1.20.1 / Fabric: hybrid lobby
queue in front of one server, terminal-style UI, CGM weapon integration,
UAV/drone/airstrike killstreaks, best-of-three hostage rounds, killcam and podium.

## This release: the queue plays, and the map stays clean

The queue was the part that did not work: the coordinator waited for all twelve
players and never started with fewer, and even when it did deal a match, nothing
told the game server about it. Now a queue that does not fill starts anyway after
`queueTimeoutSeconds` (30 s by default) with everyone waiting, the lobby counts
that wait down, the client hands the server its match ticket when it arrives, and
the server starts the match on the ticket's map itself. Maps are dealt from a
shuffled bag, so none repeats until all of them have been played, and a server
only deals the maps its level can host.

Rounds sit on a clean map. An authored arena now journals every block a match
changes and puts exactly those blocks back at the next round, while the world
stops saving for the whole match: bullet holes and dug tunnels vanish, the map on
disk never changes, and the boot log prints every shipped map with its ready
state.

Kits no longer carry building blocks, and every class has two frags and three
stuns. The loadout is a full-screen screen with a real weapon model in every row
and the gadget counts, the Multiplayer screen's B4C button takes the window full
screen, a fresh join starts from an empty HUD instead of the last match's, and
`/b4c help` (or bare `/b4c`) prints every command. The server launchers now open
with a plain-text banner: `start.bat` is ASCII with Windows line endings, so it
starts on any console code page instead of failing with garbled commands and an
empty `-Xms`. If you run 1.0.25 or older, download the server pack again - its
`start.bat` could not start the server at all.

A match really ends when its podium finishes: the server puts the map back,
resumes world saving and frees the slot, and the in-match HUD clears, instead of
leaving the last score and a frozen `0:01` on screen forever. The VICTORY/DEFEAT
screen and the celebration no longer have the score strip, clock and hotbar drawn
over them, a winner who died in the last round still reads VICTORY, and a queue
that starts without a full side no longer hands the round to the empty side the
moment it goes live: the round runs, the hostage can be rescued, and if the
clock runs out the side that was actually playing takes it.

Still one match at a time on one server, and one map per level: the other four
maps are set up and reported, but each needs its own `level-name` (or the
subserver setup) before a match can run there. Parties are not in yet.

## The Video UI

The client now carries two interface styles. Pick one in the B4C lobby
(OPTIONS) or press **F7** anywhere outside a menu; the choice is stored per
client in `config/tacticalmc-ui.json`.

- **If Minecraft was a FPS Game UI** (default) - the reference layout: head strip
  with flat score tiles and a large round clock, team-tinted kill feed and
  streak notices, the centered Tab roster with a team rail and K/D/A columns,
  the five-class loadout, the Quick Match lobby, the loading screen and a new
  UI settings screen that previews both styles.
- **Native UI** - the previous B4C interface, untouched: same strip, board and
  loadout, with skin faces that fall back to letters and `kills/deaths` in the
  roster.

The README carries a screenshot of every Video screen and of the Native HUD.
The roster and scoreboard values in those captures are sample data from a local
world, not a live match.

Fixed in that release: the Tab board's PING column showed `—` for a connected
player, because the server sent 0 both for "no such player" and for a real 0 ms
loopback ping. It now sends -1 for a missing player, so a live match shows the
measured ping.

Also in this release: the Tab roster's assists are real. The round controller
keeps a per-victim damage ledger and credits every enemy who hit the victim in
the last 5 seconds without landing the kill; the column used to be a hardcoded
0. Matches are still best of three: the first side to two round wins takes it.

The loadout opens on every round with a ten-second clock. Pick a class and the
primary and secondary in the weapon panels - the rows are pickers now, and the
highlighted row is the pick the server confirmed, so the guns you choose are the
guns you spawn with that round. Let the clock run out and the round starts on
your stored choice; press READY to start early, or press it again to wait for
the clock. The operator above the nameplate is your own Minecraft character,
drawn the way the inventory preview draws it and turning with the cursor,
instead of the block-built stand-in - on the Video loadout and on the Native
card alike. The Tab board was rebuilt around it: per-side headers with the live
round score and alive count, aligned K/D/A, score and ping columns, and a round
footer with the map and clock.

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

The display name is **B4C TaxtixleMC**. The Fabric mod id remains `tacticalmc`;
the player command namespace is `/b4c`, with `/fps` kept as a legacy alias.

## First run

1. Client: Prism -> Add Instance -> Import from zip, then set the instance's
   Java to 17 or newer in Settings -> Java and launch.
2. Server: unzip, set `eula=true` in `eula.txt`, then `MEM=8G ./start.sh`
   (Windows: `start.bat`). All five worlds and their checked arenas are already
   installed; the server starts on `chalet`, and `/b4c start chalet` starts a
   match.
3. Another bundled map: set `level-name=<map-id>` in `server.properties`,
   restart, then `/b4c start <map-id>`. For a new map, put its `.zip` or world
   folder in `mods/B4C/maps/`, run `/b4c arena classify`, restart onto its world,
   then use `/b4c arena setspawn`, `intro pos`, `setworldborder` and `check`.
   `/b4c start` refuses an un-checked arena.

## Notes

- The optimized client changes how some things feel (Better Combat melee,
  ragdoll deaths, voice chat); any jar can simply be removed from `mods/`.
- Music is client-side: `music/` is synced from the repository into
  `resourcepacks/B4C-TaxtixleMC-Music.zip` and plays in the background.
- Maps and music live in this repository - `maps/`
  and `music/`; see the README there for the commands.

## Verification

Every release is built by GitHub Actions: the jar and all three packs are
produced from this tag, the packs are opened and checked (exact jar counts, the
required and shared mods, the bundled maps), and `SHA256SUMS.txt` covers the jar
and each pack.

The server pack was booted with all five worlds and arenas: `/b4c arena check`
reported 5/5 READY, and `/b4c start` refused a deliberately incomplete draft
until every point, the border and two intro poses were supplied. The client
was launched against a dedicated server; the published 1.0.14 crash was traced
to a mixin refmap filename mismatch and is fixed in this release. The hardware-GPU
path and the killcam/podium overlays are still unverified; remove any jar from
the optimized client that misbehaves.
