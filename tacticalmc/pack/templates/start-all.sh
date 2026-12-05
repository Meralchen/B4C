#!/usr/bin/env bash
# B4C TaxtixleMC v017 - one lobby coordinator plus one game server per map.
#
#   ./start-all.sh                 # local play, 2 players to start
#   B4C_MIN_PLAYERS=12 ./start-all.sh
#   B4C_TICKET_SECRET=... ./start-all.sh   # reuse a known secret
#
# The first server also runs the lobby coordinator on port 25566. Every other
# map gets its own world, game port and voice chat port. Tickets are HMAC-signed
# with one shared secret, so the game servers accept the coordinator's tickets
# without needing its process. Ctrl-C stops everything.
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p logs

# One launcher per folder: a second run would bind the same ports and leave
# two supervisors fighting over every map.
LOCK="logs/start-all.lock"
if [ -f "$LOCK" ] && kill -0 "$(cat "$LOCK" 2>/dev/null)" 2>/dev/null; then
  echo "start-all.sh is already running (pid $(cat "$LOCK")); run ./stop-all.sh first." >&2
  exit 1
fi
echo $$ >"$LOCK"

# Ctrl-C or a normal exit stops every game server this script started. Each
# supervisor leads its own process group, so the group kill reaches the server
# it runs.
cleanup() {
  trap - EXIT INT TERM
  rm -f "$LOCK"
  # Only the supervisor pid files: the lock holds this script's own pid, and
  # killing its group first would end the cleanup before the maps are stopped.
  for pid_file in logs/start-*.log.pid; do
    [ -f "$pid_file" ] || continue
    pid="$(cat "$pid_file" 2>/dev/null)"
    case "$pid" in ''|*[!0-9]*) continue;; esac
    kill -TERM -"$pid" 2>/dev/null || kill -TERM "$pid" 2>/dev/null || true
  done
}
trap cleanup EXIT INT TERM

MEM="${MEM:-1G}"
MAPS=(
  "chalet:25565"
  "house:25573"
  "gta-5-galaxy-super-yacht:25570"
  "frutiger-aero-mall-1-1:25571"
  "frutiger-aero-spawn:25572"
)

GAME_PORTS=""
for entry in "${MAPS[@]}"; do
  GAME_PORTS="${GAME_PORTS}${GAME_PORTS:+,}${entry%%:*}=${entry##*:}"
done

SECRET="${B4C_TICKET_SECRET:-}"
if [ -z "$SECRET" ]; then
  SECRET="$(python3 -c 'import secrets; print(secrets.token_hex(24))' 2>/dev/null || openssl rand -hex 24)"
fi
MIN="${B4C_MIN_PLAYERS:-2}"

# MEM is per server. Five maps with 4G each need 20G before the clients get a
# byte, so a host that cannot hold it is warned instead of swap-thrashing.
mem_mb() {
  local value="${1%[KkMmGg]}" unit="${1: -1}"
  case "$unit" in
    G|g) echo $((value * 1024)) ;;
    M|m) echo "$value" ;;
    K|k) echo $((value / 1024)) ;;
    *) echo "$value" ;;
  esac
}
if [ -r /proc/meminfo ]; then
  total_mb=$(( $(awk '/MemTotal/ {print $2}' /proc/meminfo) / 1024 ))
  need_mb=$(( $(mem_mb "$MEM") * ${#MAPS[@]} ))
  if [ "$need_mb" -gt "$total_mb" ]; then
    echo "warning: MEM=$MEM per server x ${#MAPS[@]} maps needs ${need_mb}M," >&2
    echo "         this host has ${total_mb}M. Lower it, e.g. MEM=2G ./start-all.sh" >&2
  fi
fi

python3 - "$SECRET" "$MIN" <<'PY'
import json, os, sys
secret, minimum = sys.argv[1], int(sys.argv[2])
path = "config/tacticalmc.json"
data = {}
if os.path.isfile(path):
    try:
        with open(path) as handle:
            data = json.load(handle)
    except ValueError:
        data = {}
data["matchmakingSecret"] = secret
data["minPlayersToStart"] = minimum
os.makedirs(os.path.dirname(path), exist_ok=True)
with open(path, "w") as handle:
    json.dump(data, handle, indent=2)
    handle.write("\n")
PY

# A launcher run is the operator's acceptance of Mojang's EULA; a fresh pack
# must not dead-loop on the template's eula=false line.
printf 'eula=true\n' >eula.txt
rm -rf config/tacticalmc/ready
mkdir -p logs config/tacticalmc/ready config/voicechat
# Every map needs its own voice chat port. The first server boots slowest, so
# its port is reserved before any subserver starts.
printf 'port=%s\n' "${B4C_VOICE_PORT:-24454}" >config/voicechat/voicechat-server.properties
if [ ! -f server.properties ]; then
  echo "start-all.sh: server.properties is missing" >&2
  exit 1
fi

START_SCRIPT="$PWD/start.sh"

# A game server can stop on its own - a crash, a teardown after a match, an
# operator closing it. The supervisor brings it straight back, and the lobby
# only advertises maps whose port answers, so a restart window never strands a
# queue.
start_server() { # home, JVM args, log
  local home="$1" jvm="$2" log="$3"
  # Backgrounded straight from this shell, not from a subshell: the supervisor
  # stays a child of this script, so `wait` at the end keeps the launcher (and
  # its lock) alive until the maps are stopped.
  setsid bash -c '
      while true; do
        B4C_SERVER_HOME="$1" MEM="$2" B4C_JVM_ARGS="$3" bash "$5" >>"$4" 2>&1
        echo "[supervisor] game server stopped, restarting in 10s" >>"$4"
        sleep 10
      done' _ "$home" "$MEM" "$jvm" "$log" "$START_SCRIPT" &
  echo $! >"$log.pid"
}

# The first server plays chalet and hosts the lobby coordinator.
start_server "$PWD" "-Db4c.gamePorts=$GAME_PORTS" "logs/start-chalet.log"
echo "chalet      game 25565  lobby 25566"

index=0
for entry in "${MAPS[@]:1}"; do
  id="${entry%%:*}"
  port="${entry##*:}"
  home="run-$id"
  rm -rf "$home"
  mkdir -p "$home/config/tacticalmc"
  ln -s ../mods "$home/mods"
  ln -s ../fabric-server-launch.jar "$home/fabric-server-launch.jar"
  ln -s "../$id" "$home/$id"
  cp -a config/. "$home/config/"
  rm -rf "$home/config/tacticalmc/ready"
  ln -s ../../../config/tacticalmc/ready "$home/config/tacticalmc/ready"
  if [ -f eula.txt ]; then cp eula.txt "$home/eula.txt"; fi

  python3 - "$id" "$port" "$home/server.properties" <<'PY2'
import sys
level, port, out = sys.argv[1:4]
keys = {}
with open("server.properties") as handle:
    for line in handle:
        if "=" in line and not line.lstrip().startswith("#"):
            key, value = line.split("=", 1)
            keys[key.strip()] = value.rstrip("\n")
keys["level-name"] = level
keys["server-port"] = port
with open(out, "w") as handle:
    for key, value in keys.items():
        handle.write("%s=%s\n" % (key, value))
PY2

  mkdir -p "$home/config/voicechat"
  printf 'port=%s\n' "$(( ${B4C_VOICE_PORT:-24454} + 1 + index ))" \
    >"$home/config/voicechat/voicechat-server.properties"
  start_server "$PWD/$home" "-Db4c.gamePorts=$GAME_PORTS -Db4c.matchmaking=false" \
    "logs/start-$id.log"
  echo "$id  game $port"
  index=$((index + 1))
done

for _ in $(seq 1 90); do
  if curl -fsS "http://127.0.0.1:25566/health" >/dev/null 2>&1; then
    break
  fi
  sleep 2
done
echo
echo "Lobby health (maps appear as each world passes its boot check):"
curl -fsS "http://127.0.0.1:25566/health" || true
echo
echo "Logs: logs/start-*.log    Stop: ./stop-all.sh (or Ctrl-C here)"
wait
