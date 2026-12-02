FPS Craft __VERSION__ - dedicated server
========================================

Requires Java 17 or newer (21 recommended); start.sh and start.bat check this
and stop with a readable message instead of a Fabric mod-loading error.

Contents
  mods/                 every server jar, including the performance mods
  server.properties     flat arena world, 24 slots, view distance 10
  start.sh / start.bat  launches Fabric __LOADER__ for Minecraft __MC__
  mods.json             the mod list with versions, sides, licences and hashes

First run
  1. Review eula.txt and set eula=true (you must accept Mojang's EULA).
  2. MEM=8G ./start.sh        (Windows: start.bat)
  3. Wait for "Done", then in the console: /fps solo

Mods that use every core
  c2me-fabric     Concurrent Chunk Management Engine: chunk generation, loading
                  and serialisation run on a thread pool instead of the tick
                  thread. This is the multi-core mod.
  servercore      server-side micro-optimisations
  async-locator   structure search moved off the tick thread
  lithium         tick/AI/physics optimisations
  ferrite-core    lower memory use, more heap for ticking
  krypton         off-thread networking
  modernfix       parallel startup and world load
  noisium         faster worldgen noise

The start script uses Aikar's G1GC flags and a fixed heap (MEM, default 4G).
Give the JVM one core more than you expect to need; C2ME and Krypton use the
extra threads.
