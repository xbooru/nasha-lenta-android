#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"; BUILD="$ROOT/build"; rm -rf "$BUILD"; mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex"
"$AAPT2" compile --dir "$ROOT/res" -o "$BUILD/compiled.zip"
"$AAPT2" link -o "$BUILD/base.apk" -I "$ANDROID_JAR" --manifest "$ROOT/AndroidManifest.xml" --java "$BUILD/gen" --min-sdk-version 26 --target-sdk-version 35 "$BUILD/compiled.zip"
find "$ROOT/src" "$BUILD/gen" -name '*.java' -print0 | xargs -0 "$JAVAC" -source 8 -target 8 -Xlint:-options -bootclasspath "$ANDROID_JAR" -d "$BUILD/classes"
"$D8" --lib "$ANDROID_JAR" --min-api 26 --output "$BUILD/dex" $(find "$BUILD/classes" -name '*.class')
python - "$BUILD/base.apk" "$BUILD/dex/classes.dex" <<'PY'
import sys, zipfile
with zipfile.ZipFile(sys.argv[1], 'a', zipfile.ZIP_DEFLATED) as z: z.write(sys.argv[2], 'classes.dex')
PY
"$ZIPALIGN" -f 4 "$BUILD/base.apk" "$BUILD/aligned.apk"
if [ ! -f "$BUILD/debug.keystore" ]; then "$KEYTOOL" -genkeypair -keystore "$BUILD/debug.keystore" -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Nasha Lenta, O=Nasha Lenta, C=RU"; fi
"$APKSIGNER" sign --ks "$BUILD/debug.keystore" --ks-pass pass:android --key-pass pass:android --ks-key-alias androiddebugkey --out "$ROOT/nasha-lenta.apk" "$BUILD/aligned.apk"
"$APKSIGNER" verify "$ROOT/nasha-lenta.apk"
echo "Built $ROOT/nasha-lenta.apk"
