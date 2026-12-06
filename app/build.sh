#!/usr/bin/env bash
# Manual Android build (no Gradle): aapt2 + javac + d8 + zipalign + apksigner
set -euo pipefail
cd "$(dirname "$0")"

SDK="C:/work/fusionplay/toolchain/android-sdk"
BT="$SDK/build-tools/35.0.0"
JAR="$SDK/platforms/android-36/android.jar"
JAVA_BIN="/c/work/fusionplay/toolchain/java/bin"
APKSIGNER_JAR="$BT/lib/apksigner.jar"

# Fixed release key: the same key must be used for every build so the APK can
# upgrade in place. The keystore is intentionally NOT stored in the public repo.
KEYSTORE="ai-toilet.keystore"
if [ ! -f "$KEYSTORE" ]; then
  echo "ERROR: missing $KEYSTORE." >&2
  echo "Restore the fixed signing key before building; never generate a new one." >&2
  exit 1
fi

mkdir -p build/classes build/dex
rm -rf build/classes/* build/dex/*
rm -f build/res.zip build/app-unsigned.apk build/app-aligned.apk build/app-debug.apk

echo "[1/6] compile resources"
"$BT/aapt2.exe" compile --dir res -o build/res.zip

echo "[2/6] link resources/manifest"
"$BT/aapt2.exe" link -o build/app-unsigned.apk -I "$JAR" \
  --manifest AndroidManifest.xml \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 3 --version-name 1.2 \
  build/res.zip

echo "[3/6] javac"
SOURCES=$(find src -name '*.java')
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -classpath "$JAR" -d build/classes $SOURCES

echo "[4/6] d8"
"$BT/d8.bat" --lib "$JAR" --min-api 26 --output build/dex build/classes/com/selfop/tmc/*.class

echo "[5/6] package + align"
cp build/dex/classes.dex build/classes.dex
(cd build && /c/work/fusionplay/toolchain/bin/python3 -I -c \
  "import zipfile; z=zipfile.ZipFile('app-unsigned.apk','a',zipfile.ZIP_DEFLATED); z.write('classes.dex','classes.dex'); z.close()")
"$BT/zipalign.exe" -f 4 build/app-unsigned.apk build/app-aligned.apk

echo "[6/6] sign"
java -jar "$APKSIGNER_JAR" sign --ks "$KEYSTORE" --ks-pass pass:android \
  --key-pass pass:android --out build/app-debug.apk build/app-aligned.apk

ls -l build/app-debug.apk
echo "OK: $(pwd)/build/app-debug.apk"
