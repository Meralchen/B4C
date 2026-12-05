#!/usr/bin/env bash
# Build, install and launch the five-map lobby from this checkout.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk-21.0.13.1+2}"
[ -x "$JAVA_HOME/bin/java" ] || { echo "start.sh: set JAVA_HOME to a JDK 21" >&2; exit 1; }
export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"

cd "$ROOT/tacticalmc"
./gradlew build --console=plain
JAR="$(ls build/libs/b4c-taxtixlemc2-*.jar | head -1)"
rm -rf "$ROOT/.b4c-pack" "$ROOT/.b4c-runtime"
python3 tools/build_packs.py --jar "$JAR" --out "$ROOT/.b4c-pack" --skip-doc-check
mkdir -p "$ROOT/.b4c-runtime"
unzip -q "$ROOT/.b4c-pack/b4c-taxtixlemc2-2.0.0-server.zip" -d "$ROOT/.b4c-runtime"
cd "$ROOT/.b4c-runtime"
exec ./start.sh
