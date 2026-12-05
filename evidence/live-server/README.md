# Fresh-pack server proof

Extracted `dist/b4c-taxtixlemc2-2.0.0-server.zip` into an empty directory and ran
`./start.sh` with no edits. The shipped `eula.txt` is `true`; all five maps
reported READY and the coordinator advertised them.

The queue check used the real HTTP queue API with two player identities, no
server commands:

```
curl -X POST -d '{"name":"Alice"}' http://127.0.0.1:25566/queue/join
curl -X POST -d '{"name":"Bob"}'   http://127.0.0.1:25566/queue/join
```

The second response was `match_found` for map `house`, game port `25573`, with
both Alice and Bob listed, so the match was dealt from a live map and the
coordinator marked it busy. Client rendering could not be exercised because no
X server in this image provides a working GLX visual/keyboard map; see the final
report for the exact failures.
