#!/usr/bin/env bash
set -euo pipefail

SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
BUILD_TOOLS="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
OUT_DIR="build"
PKG="com.aurigalim.smstofeishu"

rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR/compiled" "$OUT_DIR/gen" "$OUT_DIR/classes" "$OUT_DIR/dex"

"$BUILD_TOOLS/aapt2" compile --dir app/src/main/res -o "$OUT_DIR/compiled/res.zip"
"$BUILD_TOOLS/aapt2" link \
  -o "$OUT_DIR/resources.apk" \
  -I "$ANDROID_JAR" \
  --manifest app/src/main/AndroidManifest.xml \
  -R "$OUT_DIR/compiled/res.zip" \
  --java "$OUT_DIR/gen" \
  --min-sdk-version 23 \
  --target-sdk-version 34 \
  --version-code 1 \
  --version-name 1.0 \
  --auto-add-overlay

find app/src/main/java "$OUT_DIR/gen" -name '*.java' > "$OUT_DIR/sources.txt"
javac \
  -source 8 \
  -target 8 \
  -encoding UTF-8 \
  -classpath "$ANDROID_JAR" \
  -d "$OUT_DIR/classes" \
  @"$OUT_DIR/sources.txt"

"$BUILD_TOOLS/d8" \
  --lib "$ANDROID_JAR" \
  --output "$OUT_DIR/dex" \
  $(find "$OUT_DIR/classes" -name '*.class')

cp "$OUT_DIR/resources.apk" "$OUT_DIR/unsigned.apk"
cd "$OUT_DIR/dex"
zip -q -r "../unsigned.apk" classes.dex
cd - >/dev/null

"$BUILD_TOOLS/zipalign" -f 4 "$OUT_DIR/unsigned.apk" "$OUT_DIR/aligned.apk"

if [ ! -f debug.keystore ]; then
  keytool -genkeypair \
    -keystore debug.keystore \
    -storepass android \
    -keypass android \
    -alias androiddebugkey \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null
fi

"$BUILD_TOOLS/apksigner" sign \
  --ks debug.keystore \
  --ks-pass pass:android \
  --key-pass pass:android \
  --out "$OUT_DIR/sms-to-feishu.apk" \
  "$OUT_DIR/aligned.apk"

"$BUILD_TOOLS/apksigner" verify "$OUT_DIR/sms-to-feishu.apk"
echo "$OUT_DIR/sms-to-feishu.apk"
