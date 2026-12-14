#!/usr/bin/env bash
# Reproducible build: aapt2 -> javac -> d8 -> zipalign -> apksigner.
# Version comes from version.json only; keys come from the environment or ~/.malafaty.
set -euo pipefail
ROOT=$(cd "$(dirname "$0")" && pwd)
SDK=${ANDROID_SDK:-$HOME/android/sdk}
BT=$SDK/android-14
AJ=$SDK/android-34/android.jar
JAVA_HOME=${JAVA_HOME:-/tmp/dl/jdk-17.0.21.1+2}
JAVAC=$JAVA_HOME/bin/javac
KEY=${SIGN_KEY:-$HOME/.malafaty/key.pem}
CERT=${SIGN_CERT:-$HOME/.malafaty/cert.pem}

VCODE=$(python3 -c "import json,sys;print(json.load(open('$ROOT/version.json'))['versionCode'])")
VNAME=$(python3 -c "import json,sys;print(json.load(open('$ROOT/version.json'))['versionName'])")
OUT=$ROOT/build
DIST=$ROOT/dist
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex" "$DIST"

echo "[1/6] aapt2 compile"
"$BT/aapt2" compile --dir "$ROOT/res" -o "$OUT/res.zip"
echo "[2/6] aapt2 link"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" --manifest "$ROOT/AndroidManifest.xml" \
  --java "$OUT/gen" --min-sdk-version 26 --target-sdk-version 34 \
  --version-code "$VCODE" --version-name "$VNAME" --no-version-vectors "$OUT/res.zip"
echo "[3/6] javac"
find "$ROOT/src" -name '*.java' > "$OUT/sources.txt"
find "$OUT/gen" -name '*.java' >> "$OUT/sources.txt"
"$JAVAC" -source 8 -target 8 -encoding UTF-8 -nowarn -Xlint:none -classpath "$AJ" -d "$OUT/classes" @"$OUT/sources.txt" 2>&1 | grep -v 'bootstrap class path' || true
if [ ! -d "$OUT/classes/com" ]; then echo "javac produced nothing"; exit 1; fi
echo "[4/6] d8"
"$BT/d8" --lib "$AJ" --min-api 26 --release --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
echo "[5/6] package + align"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q "$OUT/unsigned.apk" classes.dex)
"$BT/zipalign" -p -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
echo "[6/6] sign"
"$BT/apksigner" sign --key "$KEY" --cert "$CERT" --min-sdk-version 26 \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$DIST/Malafaty-$VNAME.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --print-certs "$DIST/Malafaty-$VNAME.apk" | head -4
echo "built $DIST/Malafaty-$VNAME.apk (versionCode $VCODE)"
