#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

cat <<'BANNER'
█▀▀▀▀█▄      ██     ▄█▀▀▀█▀             ▀▀▀▀█▀▀▀▀                   ▄    ██          ██            ██      ▄██     ▄█▀▀▀█▀
  █     █    ▄█ █   ▄█▀                       █      ▄▄▄▄▄  ▄▄    ▄▄▄▄█▄▄  ▄▄ ▄▄    ▄▄ ██    ▄▄▄▄    █▀█     █ █   ▄█▀
  █▄▄▄▄▀▀   ▄▀  █   ██                        █      ▀   █▄  ▀█▄ █▀  ██    ██  ▀█▄ █▀  ██  ▄█▀  ██   █ █▄   █▀ █   ██
  █    ▀█  █▀   █   ██            ▀▀▀▀        █      ▄▄▄▄██    ██▀   ██    ██    ██▀   ██  █▄▄▄▄▄█   █  █  █▀  █   ██
  █     █▀▀▀▀▀▀▀█▀▀ ▀█                        █     █▀   ██   ▄█▀█   ██    ██   ▄█▀█   ██  █▄        █  ▀█▄█   █   ▀█
  █▄▄▄▄█▀       █    ▀▀█▄▄▄█                  █     ▀█▄▄▀▀█ ▄█▀   █▄  █▄▄  ██ ▄█▀   █▄ ██   ▀█▄▄▄█   █   ██    █    ▀▀█▄▄▄█
BANNER
echo
if ! command -v java >/dev/null 2>&1; then
  echo "[FPS Craft] Java 21 was not found on PATH." >&2
  exit 1
fi
if [ ! -f fabric-server-launch.jar ]; then
  echo "[FPS Craft] fabric-server-launch.jar is missing. Unzip the pack completely." >&2
  exit 1
fi
echo "[FPS Craft] Starting server on port 25565 ..."
exec java -Xms1G -Xmx2G -XX:+UseG1GC -jar fabric-server-launch.jar nogui
