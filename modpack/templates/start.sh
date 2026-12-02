#!/usr/bin/env bash
# FPS Craft server launcher. Requires Java 17 or newer (21 recommended).
#   MEM=8G ./start.sh        # heap size (default 4G)
# First run downloads the Fabric __MC__ server launcher into this folder.
set -euo pipefail
cd "$(dirname "$0")"
MEM="${MEM:-4G}"

cat <<'BANNER'
█▀▀▀▀█▄      ██     ▄█▀▀▀█▀             ▀▀▀▀█▀▀▀▀                   ▄    ██          ██            ██      ▄██     ▄█▀▀▀█▀
  █     █    ▄█ █   ▄█▀                       █      ▄▄▄▄▄  ▄▄    ▄▄▄▄█▄▄  ▄▄ ▄▄    ▄▄ ██    ▄▄▄▄    █▀█     █ █   ▄█▀
  █▄▄▄▄▀▀   ▄▀  █   ██                        █      ▀   █▄  ▀█▄ █▀  ██    ██  ▀█▄ █▀  ██  ▄█▀  ██   █ █▄   █▀ █   ██
  █    ▀█  █▀   █   ██            ▀▀▀▀        █      ▄▄▄▄██    ██▀   ██    ██    ██▀   ██  █▄▄▄▄▄█   █  █  █▀  █   ██
  █     █▀▀▀▀▀▀▀█▀▀ ▀█                        █     █▀   ██   ▄█▀█   ██    ██   ▄█▀█   ██  █▄        █  ▀█▄█   █   ▀█
  █▄▄▄▄█▀       █    ▀▀█▄▄▄█                  █     ▀█▄▄▀▀█ ▄█▀   █▄  █▄▄  ██ ▄█▀   █▄ ██   ▀█▄▄▄█   █   ██    █    ▀▀█▄▄▄█
BANNER
echo

JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/}java"
if ! command -v "$JAVA_BIN" >/dev/null 2>&1; then
  echo "FPS Craft needs Java 17 or newer, but '$JAVA_BIN' was not found." >&2
  echo "Install a JDK 17 (or 21) and set JAVA_HOME, or put java on PATH." >&2
  exit 1
fi
JAVA_MAJOR="$("$JAVA_BIN" -version 2>&1 | awk -F'"' '/version/ {print $2; exit}' | cut -d. -f1)"
if [ -z "${JAVA_MAJOR}" ] || [ "${JAVA_MAJOR}" -lt 17 ] 2>/dev/null; then
  echo "FPS Craft needs Java 17 or newer (found ${JAVA_MAJOR:-unknown})." >&2
  echo "Point JAVA_HOME at a JDK 17 or 21: JAVA_HOME=/path/to/jdk ./start.sh" >&2
  exit 1
fi

LAUNCHER=https://meta.fabricmc.net/v2/versions/loader/__MC__/__LOADER__/1.0.1/server/jar
if [ ! -f fabric-server-launch.jar ]; then
  echo "downloading Fabric __LOADER__ for Minecraft __MC__ ..."
  curl -fsSL -o fabric-server-launch.jar "$LAUNCHER"
fi
# Aikar's G1GC flags: short pauses, GC work spread across the cores.
exec "$JAVA_BIN" -Xms"$MEM" -Xmx"$MEM" \
  -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 \
  -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:+AlwaysPreTouch \
  -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M \
  -XX:G1ReservePercent=20 -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 \
  -XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 \
  -XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem \
  -XX:MaxTenuringThreshold=1 -Dusing.aikars.flags=https://mcflags.emc.gs \
  -jar fabric-server-launch.jar nogui
