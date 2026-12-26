#!/bin/bash
set -e
for cls in SmokeTest FlowTest DialogTest Api33Test ShotTest VisualTest; do
  echo "=== $cls"
  ./run.sh com.ibrahim.malafaty.$cls 2>&1 | grep -E "^OK|Tests run|^[0-9]+\)" | head -3
done
