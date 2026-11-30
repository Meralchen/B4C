FPS CRAFT - server pack
=======================

1. Install Java 21 (Temurin or Microsoft OpenJDK).
2. Double-click start.bat (Windows) or run ./start.sh (Linux/macOS).
   On Windows, if the pack is on a network share, copy it to a local disk first:
   Minecraft and Java both behave badly on SMB/UNC paths.
3. Wait for "Done (Xs)!" in the console.
4. Launch the client pack and join 127.0.0.1.

The first person to join lands in the matchmaking queue. Then run:

  /fps solo     fill all 11 empty seats with bots and start immediately
  /fps start    build the chalet 12 blocks from you and start
  /fps arena    rebuild the procedural arena
  /fps arena load <name>   import config/fpscraft/arenas/<name>.json
  /fps arena sample        write an example arena file
  /fps class assault|recon|assassin|sniper|heavy
  /fps stop

Port 25565. To change it edit server.properties (server-port=...).
