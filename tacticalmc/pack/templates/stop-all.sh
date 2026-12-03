#!/usr/bin/env bash
# Stops every game server that start-all.sh started.
set -uo pipefail
cd "$(dirname "$0")"

stopped=0
for pid_file in logs/start-*.log.pid; do
  [ -f "$pid_file" ] || continue
  pid="$(cat "$pid_file" 2>/dev/null)"
  case "$pid" in ''|*[!0-9]*) rm -f "$pid_file"; continue;; esac
  # The supervisor leads its own process group, so the group kill also reaches
  # the Minecraft server it is running.
  if kill -TERM -"$pid" 2>/dev/null || kill -TERM "$pid" 2>/dev/null; then
    echo "stopped $(basename "$pid_file" .log.pid)"
    stopped=1
  fi
  rm -f "$pid_file"
done
rm -f logs/start-all.lock
[ "$stopped" = 1 ] || echo "nothing was running"
