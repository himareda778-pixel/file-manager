#!/bin/bash
export LANG=C.UTF-8
export LC_ALL=C.UTF-8
set -e
export JAVA_HOME=/workspace/sdk/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
CP=$(cat /workspace/malafaty/test/cp2.txt)
javac -nowarn -encoding UTF-8 -d classes -cp "$CP:/workspace/malafaty/out/classes:/workspace/sdk/android-34/android.jar" src/com/ibrahim/malafaty/*.java
java -Xmx900m --add-opens java.base/java.io=ALL-UNNAMED --add-opens java.base/java.lang=ALL-UNNAMED -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 \
  -Dandroid_merged_assets=/workspace/malafaty/app/assets -Dandroid_assets_dir=/workspace/malafaty/app/assets \
  -Dmalafaty.assets=/workspace/malafaty/app/assets \
  -Dandroid_merged_resources=/workspace/malafaty/out/base.apk \
  -cp "$CP:classes:/workspace/malafaty/out/classes:/workspace/sdk/android-34/android.jar:/workspace/malafaty/app/assets" \
  org.junit.runner.JUnitCore "$@"
