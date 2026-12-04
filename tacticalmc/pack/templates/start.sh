#!/usr/bin/env bash
# FPS Craft server launcher. Requires Java __JAVA__ or newer.
#   ./start.sh               # five-map rotation; 1G heap per server by default
#   MEM=2G ./start.sh        # more heap per map on a 16G host
#   B4C_SINGLE_MAP=1 ./start.sh   # one map from server.properties
# First run downloads the Fabric __MC__ server launcher into this folder.
set -euo pipefail

# The obvious command must bring up the whole game, not a single map the
# lobby cannot deal. start-all.sh sets B4C_SERVER_HOME for each child server,
# so those keep using this file as the one-map launcher.
if [ -z "${B4C_SERVER_HOME:-}" ] && [ "${B4C_SINGLE_MAP:-0}" != "1" ] && [ -f "$(dirname "$0")/start-all.sh" ]; then
  exec bash "$(dirname "$0")/start-all.sh" "$@"
fi

cd "${B4C_SERVER_HOME:-$(dirname "$0")}"
MEM="${MEM:-4G}"
# Same rule as start.bat: digits plus K/M/G, never zero, or the server would
# start with an invalid -Xms.
if ! [[ "$MEM" =~ ^[1-9][0-9]*[KkMmGg]$ ]]; then
  echo "[FPS Craft] MEM=$MEM is not a Java size like 2G; using 2G." >&2
  MEM=2G
fi

cat <<'BANNER'
==================================================================
  FPS Craft  -  dedicated server
==================================================================
BANNER
echo "This child server hosts the one map in server.properties; start-all.sh"
echo "runs one of these per map behind the lobby. Run ./start.sh for the rotation."
echo

JAVA_BIN="${JAVA_HOME:+$JAVA_HOME/bin/}java"
if ! command -v "$JAVA_BIN" >/dev/null 2>&1; then
  echo "FPS Craft needs Java __JAVA__ or newer, but '$JAVA_BIN' was not found." >&2
  echo "Install a JDK __JAVA__ or newer and set JAVA_HOME, or put java on PATH." >&2
  exit 1
fi
JAVA_MAJOR="$("$JAVA_BIN" -version 2>&1 | awk -F'"' '/version/ {print $2; exit}' | cut -d. -f1)"
if [ -z "${JAVA_MAJOR}" ] || [ "${JAVA_MAJOR}" -lt __JAVA__ ] 2>/dev/null; then
  echo "FPS Craft needs Java __JAVA__ or newer (found ${JAVA_MAJOR:-unknown})." >&2
  echo "Point JAVA_HOME at a newer JDK and try again." >&2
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
  ${B4C_JVM_ARGS:-} \
  -jar fabric-server-launch.jar nogui
