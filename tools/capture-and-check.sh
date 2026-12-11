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

# The Wayland/llvmpipe environment lives in the repo, so a fresh VM needs no
# hand-made /tmp file.
# shellcheck disable=SC1091
. "$ROOT/tools/headless/env.sh"
unset LD_PRELOAD

# One Weston per client run on its own socket: a socket that already served a
# client makes GLFW hang on the next start. setup.sh starts it with the path
# shim loaded; weston without the shim cannot find its own libraries.
SOCKET="wayland-capture"
bash "$ROOT/tools/headless/setup.sh" "$SOCKET"
export XDG_RUNTIME_DIR=/tmp/xdg
export WAYLAND_DISPLAY="$SOCKET"

rm -rf build/screenshots
mkdir -p build/screenshots
export JAVA_TOOL_OPTIONS="-Dtacticalmc.capture=true -Dtacticalmc.capture.live=${MODE/live/true} -Dtacticalmc.captureDir=$PWD/build/screenshots"
if [[ "$MODE" == "staged" ]]; then
  export JAVA_TOOL_OPTIONS="-Dtacticalmc.capture=true -Dtacticalmc.captureDir=$PWD/build/screenshots"
fi
# The desktop set: 1920x1080 at GUI scale 2.
if [[ -n "${CAPTURE_W:-}" ]]; then
  export JAVA_TOOL_OPTIONS="$JAVA_TOOL_OPTIONS -Dtacticalmc.capture.width=$CAPTURE_W -Dtacticalmc.capture.height=${CAPTURE_H:-1080} -Dtacticalmc.capture.guiScale=${CAPTURE_GUI:-2}"
fi

echo "capture mode: $MODE"
./gradlew runClient > /tmp/capture-${MODE}.log 2>&1 || true

cp build/screenshots/*.png "$ROOT/docs/screenshots/" 2>/dev/null || true
if [[ "$MODE" == "live" ]]; then
  python3 "$ROOT/tools/check-screens.py" --live
else
  python3 "$ROOT/tools/check-screens.py"
fi
