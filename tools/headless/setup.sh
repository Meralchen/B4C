#!/usr/bin/env bash
# Build the path shim and start one headless Weston instance.
#
#   tools/headless/setup.sh [socket-name]
#
# One Weston instance serves one client. Start a new socket for every run, or
# the next client hangs while GLFW waits for a surface.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SOCKET="${1:-wayland-1}"
SHIM="$HOME/tools/headless/xkbshim.so"

mkdir -p "$HOME/tools/headless" /tmp/xdg
if [[ ! -f "$SHIM" || "$ROOT/tools/headless/xkbshim.c" -nt "$SHIM" ]]; then
  echo "building $SHIM"
  cc -shared -fPIC -O2 -o "$SHIM" "$ROOT/tools/headless/xkbshim.c" -ldl
fi

# shellcheck disable=SC1091
. "$ROOT/tools/headless/env.sh"
export WAYLAND_DISPLAY="$SOCKET"

if pgrep -f "socket=$SOCKET" >/dev/null; then
  echo "weston already listens on $SOCKET"
else
  rm -f "/tmp/xdg/$SOCKET" "/tmp/xdg/$SOCKET.lock"
  # --idle-time=0: Weston fades the screen to black after 5 idle minutes and
  # stops sending frame callbacks; the next glfwSwapBuffers then blocks
  # forever. Nothing here ever sends input, so the idle timer must be off.
  setsid nohup "$X11/usr/bin/weston" --backend=headless-backend.so --renderer=pixman \
    --idle-time=0 \
    --width="${WESTON_W:-1280}" --height="${WESTON_H:-720}" --socket="$SOCKET" \
    >"/tmp/weston-$SOCKET.log" 2>&1 &
  for _ in $(seq 1 20); do
    [[ -S "/tmp/xdg/$SOCKET" ]] && break
    sleep 0.5
  done
fi

if [[ ! -S "/tmp/xdg/$SOCKET" ]]; then
  echo "weston did not start; see /tmp/weston-$SOCKET.log" >&2
  exit 1
fi
echo "wayland socket: /tmp/xdg/$SOCKET"
