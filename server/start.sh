#!/usr/bin/env bash
# Runs this checkout's server with the same launcher the packs ship, so there is
# one implementation to fix. B4C_SERVER_HOME keeps it in this folder.
set -euo pipefail
B4C_SERVER_HOME="$(cd "$(dirname "$0")" && pwd)"
export B4C_SERVER_HOME
if [ ! -f "$B4C_SERVER_HOME/../modpack/templates/start.sh" ]; then
  echo "[FPS Craft] This launcher needs the repository next to it. Use the server pack or ./gradlew runServer." >&2
  exit 1
fi
exec bash "$B4C_SERVER_HOME/../modpack/templates/start.sh"
