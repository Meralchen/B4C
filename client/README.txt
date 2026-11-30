FPS CRAFT - client pack
=======================

Two ways to install:

A) Prism Launcher / MultiMC (recommended)
   1. In Prism: Add Instance -> Import from zip -> pick
      dist/fpscraft-client-1.0.0-prism.zip
   2. Start the instance. Prism downloads Minecraft 1.20.1 and Fabric Loader
      0.16.14 itself; the two mods are already in .minecraft/mods.
   3. Join 127.0.0.1 once the server prints "Done (Xs)!".

B) Any Fabric 1.20.1 installation
   1. Install Fabric Loader 0.16.14 for Minecraft 1.20.1.
   2. Copy everything in mods/ into .minecraft/mods/:
        fpscraft-1.0.0.jar
        fabric-api-0.92.2+1.20.1.jar
   3. Launch, then Multiplayer -> the FPS Craft menu -> Quick Match
      (or join 127.0.0.1 directly).

Controls
  right mouse      fire (hold for automatic weapons)
  shift            aim down sights (FOV x0.55)
  R                reload
  G                deploy drone (after a 3 kill streak, once per round)
  TAB (held)       scoreboard
  1-9 / wheel      hotbar (primary, secondary, grenades, 4 x 64 oak planks)

Requirements: Java 21, Minecraft 1.20.1, Fabric Loader 0.16.x.
