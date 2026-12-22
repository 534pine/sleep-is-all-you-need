#!/usr/bin/env bash
# Build While You Slept (大睡哨兵) without Gradle/Android Studio.
# Requires: JDK 17+, Android SDK with platforms;android-34 and build-tools;34.0.0
# Usage: ./build.sh           -> build/while-you-slept.apk (signed)
#        ./build.sh --test    -> run desktop logic self-check only
set -euo pipefail
cd "$(dirname "$0")"

if [ "${1:-}" = "--test" ]; then
  mkdir -p build/test-classes
  javac -encoding UTF-8 -d build/test-classes \
    src/com/pine/sleepfirst/Vendors.java \
    src/com/pine/sleepfirst/Logic.java \
    test/com/pine/sleepfirst/LogicTest.java
  java -cp build/test-classes com.pine.sleepfirst.LogicTest
  exit 0
fi

ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
BUILD_TOOLS="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
for p in "$BUILD_TOOLS/aapt2" "$ANDROID_JAR"; do
  [ -e "$p" ] || { echo "Missing $p — install SDK components first (see README)."; exit 1; }
done

rm -rf build/gen build/classes build/dex build/res.zip build/unsigned.apk build/aligned.apk
mkdir -p build/gen build/classes build/dex

echo "==> Compiling resources"
"$BUILD_TOOLS/aapt2" compile --dir res -o build/res.zip
"$BUILD_TOOLS/aapt2" link -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --java build/gen \
  build/res.zip

echo "==> Compiling Java"
find src build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -nowarn \
  -bootclasspath "$ANDROID_JAR" \
  -d build/classes @build/sources.txt

echo "==> Dexing"
"$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --min-api 26 \
  --output build/dex $(find build/classes -name '*.class')

echo "==> Packaging"
cd build/dex && zip -q ../unsigned.apk classes.dex && cd ../..
"$BUILD_TOOLS/zipalign" -f 4 build/unsigned.apk build/aligned.apk

# Signing key lives outside the repo. Override with KEYSTORE / KEYSTORE_PASS.
KEYSTORE="${KEYSTORE:-$HOME/.while-you-slept/release.keystore}"
# No default password in the repo. Set KEYSTORE_PASS, or let the first build
# generate a random one and store it next to the keystore (chmod 600).
PASS_FILE="$(dirname "$KEYSTORE")/keystore-pass.txt"
if [ -z "${KEYSTORE_PASS:-}" ] && [ -f "$PASS_FILE" ]; then
  KEYSTORE_PASS="$(cat "$PASS_FILE")"
fi
if [ ! -f "$KEYSTORE" ]; then
  if [ -z "${KEYSTORE_PASS:-}" ]; then
    KEYSTORE_PASS="$(head -c 24 /dev/urandom | base64 | tr -d '/+=' | head -c 24)"
    mkdir -p "$(dirname "$KEYSTORE")"
    printf '%s' "$KEYSTORE_PASS" > "$PASS_FILE"
    chmod 600 "$PASS_FILE"
    echo "==> Generated a random keystore password, saved to $PASS_FILE (back it up)"
  fi
  echo "==> Generating signing keystore at $KEYSTORE (keep it private, back it up)"
  mkdir -p "$(dirname "$KEYSTORE")"
  keytool -genkeypair -keystore "$KEYSTORE" -alias release \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" \
    -dname "CN=While You Slept, O=Pine, C=CN" >/dev/null
fi

[ -n "${KEYSTORE_PASS:-}" ] || { echo "Set KEYSTORE_PASS to sign with the existing keystore."; exit 1; }
echo "==> Signing"
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" --ks-pass "pass:$KEYSTORE_PASS" --key-pass "pass:$KEYSTORE_PASS" \
  --out build/while-you-slept.apk build/aligned.apk
"$BUILD_TOOLS/apksigner" verify build/while-you-slept.apk

echo "OK: build/while-you-slept.apk"
ls -lh build/while-you-slept.apk
