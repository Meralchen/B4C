# Reference frames

**This directory contains no video frames.** The source video could not be
downloaded from this network: YouTube returned its bot gate for every yt-dlp
client, and the Piped/Invidious mirrors and the cloud browser were blocked too.
The full attempt log and the re-runnable download/extract/measure protocol are in
`docs/02-VIDEO-STUDY.md`.

What belongs here once the video is reachable:

```
source.mp4              original download (git-ignored, large)
video/f_0001.png ...    one frame per second
video/hud_*.png         exact HUD beats used for measurement
measurements.md         pixel table, with timestamps
```

Until then, the authoritative visual evidence is the live capture set in
`evidence/captures/` (1280x720) and `evidence/captures-1920/` (1920x1080), and the
HUD numbers in `docs/04-HUD-AND-UI-SPEC.md` are labelled `brief` or `derived`
accordingly. No comparison against video frames is claimed anywhere in this
repository.
