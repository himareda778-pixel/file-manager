#!/bin/bash
set -e
# Paths can be overridden from the environment.
ROOT=${PROJECT_ROOT:-$(cd "$(dirname "$0")" && pwd)}
SDK=${SDK_DIR:-/workspace/sdk}
BT=${BUILD_TOOLS:-$SDK/android-14}
PLAT=${PLATFORM_JAR:-$SDK/android-34/android.jar}
J=${JAVA_BIN:-${JAVA_HOME:+$JAVA_HOME/bin}}
[ -z "$J" ] && J=$SDK/jdk-17.0.21.1+2/bin
APP=$ROOT/app
OUT=$ROOT/out
KS=${KEYSTORE:-$ROOT/keys/malafaty.jks}
KS_PASS=${KEYSTORE_PASS:-$(cat $ROOT/keys/pass.txt 2>/dev/null)}
rm -rf $OUT
mkdir -p $OUT/classes $OUT/dex $OUT/gen
# every Activity class must be declared, otherwise it crashes when opened
for f in $APP/src/com/ibrahim/malafaty/*Activity.java; do
  name=$(basename "$f" .java)
  if ! grep -q "android:name=\".$name\"" $APP/AndroidManifest.xml; then
    echo "MISSING FROM MANIFEST: $name"
    exit 1
  fi
done
mkdir -p $OUT/gen/com/ibrahim/malafaty
cat > $OUT/gen/com/ibrahim/malafaty/BuildInfo.java <<EOF
package com.ibrahim.malafaty;
/** Written by build.sh: the version this package was built as. */
public final class BuildInfo {
    public static final String VERSION = "${VNAME:-1.0.0}";
    public static final int CODE = ${VCODE:-1};
}
EOF
$BT/aapt2 compile --dir $APP/res -o $OUT/res.zip
$BT/aapt2 link -o $OUT/base.apk -I $PLAT --manifest $APP/AndroidManifest.xml $OUT/res.zip -A $APP/assets \
  --java $OUT/gen --min-sdk-version 26 --target-sdk-version 34 \
  --version-code ${VCODE:-1} --version-name ${VNAME:-1.0.0}
$J/javac -source 8 -target 8 -nowarn -encoding UTF-8 -bootclasspath $PLAT \
  -classpath $PLAT:$BT/core-lambda-stubs.jar -d $OUT/classes \
  $(find $OUT/gen -name '*.java') $(find $APP/src -name '*.java')
$BT/d8 --lib $PLAT --min-api 26 --output $OUT/dex $(find $OUT/classes -name '*.class')
cp $OUT/base.apk $OUT/unsigned.apk
(cd $OUT/dex && zip -q $OUT/unsigned.apk classes.dex)
$BT/zipalign -f 4 $OUT/unsigned.apk $OUT/aligned.apk
$BT/apksigner sign --ks $KS --ks-pass pass:$KS_PASS --key-pass pass:$KS_PASS \
  --out $ROOT/malafaty-${VNAME:-1.0.0}.apk $OUT/aligned.apk
echo "BUILD OK: $ROOT/malafaty-${VNAME:-1.0.0}.apk"
ls -l $ROOT/malafaty-${VNAME:-1.0.0}.apk
