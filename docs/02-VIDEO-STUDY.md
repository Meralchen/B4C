# 02 - Video study

Status: **no video frames were obtained on this network.** This document records
exactly what was attempted, what the brief itself specifies, and the re-runnable
protocol that produces the reference frames on a machine that can reach YouTube.

## What was attempted

| Attempt | Command / path | Result |
|---|---|---|
| yt-dlp, default client | `yt-dlp -f "bv*+ba" <watch url>` | HTTP 403, "Sign in to confirm you're not a bot" |
| yt-dlp, player clients | `--extractor-args "youtube:player_client=web_safari,tv,mweb,ios,android"` | same bot gate on every client |
| Piped mirrors | `piped.video`, `pipedapi.kavin.rocks` streams | 502 / upstream blocked |
| Invidious mirrors | `yewtu.be`, `inv.nadeko.net` | connection refused / 403 |
| Cloud browser | full browser tab on the watch page | consent wall, then bot check; no media element |
| Direct CDN | `googlevideo.com` URLs resolved via mirrors | expired / 403 |

The runner has no residential egress and no signed-in browser profile, so the
gate cannot be passed from here. Every claim in this repo about the video is
therefore either (a) taken from the written brief, or (b) marked as derived in
`04-HUD-AND-UI-SPEC.md`. No frame in `docs/reference/frames/` is a video frame;
the directory contains the protocol and a README that says so.

## Re-runnable capture protocol

Prerequisites: `yt-dlp`, `ffmpeg`, network access to YouTube.

```bash
# 1. list formats and pick the highest progressive/AV1 pair
yt-dlp -F "https://www.youtube.com/watch?v=<id>"

# 2. download the best video+audio and merge
yt-dlp -f "bv*+ba/b" --merge-output-format mp4 \
       -o "docs/reference/frames/source.%(ext)s" \
       "https://www.youtube.com/watch?v=<id>"

# 3. verify duration and resolution before extracting anything
ffprobe -v error -show_entries format=duration:stream=width,height,r_frame_rate \
        -of default=nw=1 docs/reference/frames/source.mp4

# 4. extract one PNG per second, plus exact frames for the HUD beats
mkdir -p docs/reference/frames/video
ffmpeg -i docs/reference/frames/source.mp4 -vf fps=1 \
       docs/reference/frames/video/f_%04d.png

# 5. HUD measurement frames: queue, main menu, live, loadout, scoreboard, round end
for t in 0:03 0:12 0:38 1:05 1:44 2:20; do
  ffmpeg -ss "$t" -i docs/reference/frames/source.mp4 -frames:v 1 \
         "docs/reference/frames/video/hud_${t/:/_}.png"
done
```

Then measure with any pixel tool (`python3 -c` with Pillow, GIMP, or
`ffmpeg -vf cropdetect`):

* HUD anchor: distance of each element from the nearest framebuffer edge, in
  pixels, at the video's native resolution; normalise to 1280x720 by
  `x720 = x_video * 720 / height`.
* Colours: sample the centre of a solid fill, record `#RRGGBB`.
* Text: cap height in pixels (top of `T` to baseline), then font size =
  cap height / 0.72 for the Minecraft font.
* Numbers to read from the live HUD: round clock, both team scores, alive
  counters, magazine/reserve, kill-feed rows, scoreboard columns.

Store the measured table in `docs/reference/frames/measurements.md` and replace
the matching `source: derived` rows in `04-HUD-AND-UI-SPEC.md` with
`source: video @ <timestamp>`.

## What the brief fixes without the video

These numbers are adopted directly and are implemented as written:

* 6 v 6, best of three, 3:00 round clock, no respawn, hostage rescue.
* HUD elements named in the brief: queue card, main menu with daily challenges,
  match-found countdown, map intro with squad portraits, 10 s loadout with five
  classes and a 3D operator, live HUD (team strip, timer, health, armour, ammo,
  kill feed), TAB scoreboard, round-end banner, podium celebration.
* Screenshot set: `00-queue-real` … `07-round-end` (with `04b`/`04c` intro beats).
* 1280x720 is the measurement resolution; 1920x1080 must show the same layout.

Everything else (exact pixel offsets, palette hexes, font scales) is derived and
labelled as such in `04-HUD-AND-UI-SPEC.md`.
