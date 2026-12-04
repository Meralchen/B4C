# Evidence: b4c-taxtixlemc2 2.0.0 podium build

Captured on `f7eb61de2e9825f9882995a73a0a3edd718a4978f22abc84c872b8b5b30d25f9`.

This pass fixes the celebration presentation: the winner is switched to third
person, the first-person hand and gameplay HUD are removed, and the winning
humans and bots are placed on the arena podium. The following sets were
recaptured natively on that build, with the card selected through the lobby and
both clients queueing with FIND MATCH:

| Set | Card | Match | Frames |
|---|---|---|---|
| `chalet/` | CHALET | `498871ae-5b13-4614-bc6e-ac901ebdab81` | chooser, intro, carrying HUD, round-end, celebration |
| `random/` | RANDOM (dealt YACHT) | `f51dbbb5-4fe5-4438-86d8-aa3b12138061` | chooser, intro, carrying HUD, round-end, celebration |

Both matches ended `2-0 (HOSTAGE RESCUED)`; neither log contains
`TIME EXPIRED` or `TEAM ELIMINATED`. The celebration frames show the
third-person podium line-up with no first-person weapon or gameplay HUD.

The other four map sets under `evidence/2.0.0/` were captured on the previous
`20f52f05` build and are not evidence for this jar. They are deliberately not
copied here; this build has not yet been replayed on those four cards.
