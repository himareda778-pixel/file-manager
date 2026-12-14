#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
JAVA_HOME=${JAVA_HOME:-/tmp/dl/jdk-17.0.21.1+2}
OUT=$ROOT/build/tests
rm -rf "$OUT"; mkdir -p "$OUT"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -d "$OUT" $(find "$ROOT/src/com/hima/files/core" -name '*.java') $(find "$ROOT/tests/java" -name '*.java')
"$JAVA_HOME/bin/java" -cp "$OUT" CoreTests
