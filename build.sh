#!/usr/bin/env bash
# Build InvoiceGenerator.apk without Gradle.
# Needs a JDK and the Android SDK (platform android-34, build-tools 34.0.0).
# Set JAVA_HOME and ANDROID_SDK_ROOT, or put tools/jdk and tools/android-sdk
# next to this script. Signing uses your own keystore, never committed here:
#   KEYSTORE_PATH, KEYSTORE_PASS, KEY_PASS, KEY_ALIAS
set -euo pipefail
cd "$(dirname "$0")"

JAVA_HOME="${JAVA_HOME:-$PWD/tools/jdk}"
ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$PWD/tools/android-sdk}"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

ANDROID_JAR="$ANDROID_SDK_ROOT/platforms/android-34/android.jar"
BT="$ANDROID_SDK_ROOT/build-tools/34.0.0"
BUILD="$PWD/build"

rm -rf "$BUILD"
mkdir -p "$BUILD/compiled" "$BUILD/classes" "$BUILD/dex" "$BUILD/gen"

echo "== Compile resources =="
"$BT/aapt2" compile --dir res -o "$BUILD/compiled/res.zip"

echo "== Link APK =="
"$BT/aapt2" link \
  -o "$BUILD/unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --java "$BUILD/gen" \
  "$BUILD/compiled/res.zip"

echo "== Compile Java =="
find src "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -source 8 -target 8 -cp "$ANDROID_JAR" \
  -d "$BUILD/classes" @"$BUILD/sources.txt"

echo "== Make dex =="
find "$BUILD/classes" -name '*.class' > "$BUILD/classes.txt"
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" @"$BUILD/classes.txt"

echo "== Add dex to APK =="
cp "$BUILD/unsigned.apk" "$BUILD/with-dex.apk"
(cd "$BUILD/dex" && zip -q "$BUILD/with-dex.apk" classes.dex)

echo "== Align =="
"$BT/zipalign" -p -f 4 "$BUILD/with-dex.apk" "$BUILD/aligned.apk"

: "${KEYSTORE_PATH:?Set KEYSTORE_PATH to your keystore file}"
: "${KEYSTORE_PASS:?Set KEYSTORE_PASS}"
: "${KEY_PASS:?Set KEY_PASS}"
: "${KEY_ALIAS:?Set KEY_ALIAS}"

echo "== Sign =="
"$BT/apksigner" sign \
  --ks "$KEYSTORE_PATH" \
  --ks-pass "pass:$KEYSTORE_PASS" \
  --key-pass "pass:$KEY_PASS" \
  --ks-key-alias "$KEY_ALIAS" \
  --out InvoiceGenerator.apk \
  "$BUILD/aligned.apk"

echo "== Verify =="
"$BT/apksigner" verify --verbose InvoiceGenerator.apk
"$BT/aapt2" dump badging InvoiceGenerator.apk | sed -n "1,8p"
ls -lh InvoiceGenerator.apk
