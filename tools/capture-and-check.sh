#!/usr/bin/env bash
# Rebuild the client screenshots and check them against the reference frames.
#
#   tools/capture-and-check.sh           # staged surfaces (title .. winners stage)
#   tools/capture-and-check.sh --live    # one real match; needs the server running
#
# The graphics stack is the headless Wayland one described in
# docs/screenshots/README.md: Weston (pixman) on a socket, Mesa llvmpipe as the
# GL driver, GLFW on Wayland. Nothing here needs a display or a GPU.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT/tacticalmc"

MODE="staged"
if [[ "${1:-}" == "--live" ]]; then
  MODE="live"
fi

export JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk-21.0.13.1+2}"
export PATH="$JAVA_HOME/bin:$PATH"
export X11="${X11:-$HOME/tools/x11}"

if [[ -f /tmp/glfwtest/env.sh ]]; then
  # shellcheck disable=SC1091
  . /tmp/glfwtest/env.sh
else
  echo "missing /tmp/glfwtest/env.sh; recreate it from docs/screenshots/README.md" >&2
  exit 2
fi
unset LD_PRELOAD

if ! pgrep -f 'weston --backend=headless' >/dev/null; then
  echo "starting headless weston"
  mkdir -p /tmp/xdg
  "$X11/usr/bin/weston" --backend=headless-backend.so --renderer=pixman \
    --width=1280 --height=720 --socket=wayland-1 >/tmp/weston.log 2>&1 &
  sleep 3
fi
export XDG_RUNTIME_DIR=/tmp/xdg
export WAYLAND_DISPLAY=wayland-1

rm -rf build/screenshots
mkdir -p build/screenshots
export JAVA_TOOL_OPTIONS="-Dtacticalmc.capture=true -Dtacticalmc.capture.live=${MODE/live/true} -Dtacticalmc.captureDir=$PWD/build/screenshots"
if [[ "$MODE" == "staged" ]]; then
  export JAVA_TOOL_OPTIONS="-Dtacticalmc.capture=true -Dtacticalmc.captureDir=$PWD/build/screenshots"
fi

echo "capture mode: $MODE"
./gradlew runClient > /tmp/capture-${MODE}.log 2>&1 || true

cp build/screenshots/*.png "$ROOT/docs/screenshots/" 2>/dev/null || true
if [[ "$MODE" == "live" ]]; then
  python3 "$ROOT/tools/check-screens.py" --live
else
  python3 "$ROOT/tools/check-screens.py"
fi
