FPS Craft __VERSION__ - client modpack
======================================

Requires Java 21 or newer. The mod is compiled for Java 21, so Prism's default
Java 17 for 1.20.1 will refuse to launch it: in Prism, Settings -> Java ->
Add/select a JDK 21 runtime for this instance.

Import this zip into Prism Launcher or MultiMC:
    Add instance -> Import from zip -> pick this file.

It is Minecraft __MC__ with Fabric Loader __LOADER__ and every client mod
already in .minecraft/mods - no downloads on first launch. mods.json next to
this file lists every mod, its version, side and licence.

Play:
  1. Start the server (fpscraft-__VERSION__-server.zip), accept eula.txt,
     run start.sh (Java 21 too).
  2. Launch this instance and press Quick Match, or connect to a server address.
  3. In the server console, /fps solo fills all twelve seats and starts a match;
     /fps start waits for real players instead.
