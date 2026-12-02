#!/usr/bin/env bash
# Runs this checkout's server with the same launcher the packs ship, so there is
# one implementation to fix. B4C_SERVER_HOME keeps it in this folder.
set -euo pipefail
B4C_SERVER_HOME="$(cd "$(dirname "$0")" && pwd)"
export B4C_SERVER_HOME
exec bash "$B4C_SERVER_HOME/../modpack/templates/start.sh"
