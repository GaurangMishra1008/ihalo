#!/bin/bash
# Builds the helper app with the Android SDK build tools (no Gradle).
#   ./build.sh          your own build: package com.fireframe.helper, signed with sleep.keystore -> Sleep.apk
#   ./build.sh public   the shared build: package app.ihalo.helper, signed with the iHalo key -> iHalo-Helper.apk
# The home screen only takes the phone remote's keys from a helper signed with its own key, so the
# public helper goes with ihalo-home.apk (FireFrame-src/build-ihalo.sh) and your own with fireframe-custom.apk.
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export PATH="$JAVA_HOME/bin:$PATH"
SDK=$HOME/Library/Android/sdk
BT=$SDK/build-tools/35.0.0
JAR=$SDK/platforms/android-35/android.jar
if [ "${1:-}" = public ]; then
  PKG=app.ihalo.helper; OUT=iHalo-Helper.apk
  KS=${IHALO_KEYSTORE:-../FireFrame-src/ihalo.keystore}; PASS=${IHALO_KEYSTORE_PASS:-ihalo-release}; ALIAS=ihalo
else
  PKG=com.fireframe.helper; OUT=Sleep.apk; KS=sleep.keystore; PASS=sleepnow; ALIAS=sleep
fi
rm -rf build && mkdir -p build/res build/classes build/dex
"$BT/aapt2" compile --dir res -o build/res/res.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$JAR" --manifest AndroidManifest.xml build/res/res.zip --java build/gen \
  --rename-manifest-package "$PKG"
javac -source 8 -target 8 -cp build/gen -bootclasspath "$JAR" -d build/classes $(find src build/gen -name '*.java')
"$BT/d8" --min-api 22 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
[ -f "$KS" ] || { echo "Keystore $KS not found" >&2; exit 1; }
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$PASS" --ks-key-alias "$ALIAS" --out "$OUT" build/aligned.apk
"$BT/apksigner" verify "$OUT" && ls -l "$OUT"
