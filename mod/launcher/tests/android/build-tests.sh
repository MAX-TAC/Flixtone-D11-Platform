#!/usr/bin/env bash
set -euo pipefail
module=$(cd "$(dirname "$0")/../.." && pwd)
out="$module/build/runtime-test"
mkdir -p "$out/classes" "$out/dex"
bt="$ANDROID_HOME/build-tools/36.0.0"
jar="$ANDROID_HOME/platforms/android-34/android.jar"
"$bt/aapt2" link -o "$out/linked.apk" -I "$jar" --manifest "$module/tests/android/AndroidManifest.xml" --min-sdk-version 23 --target-sdk-version 34
find "$module/tests/android/src" -name '*.java' -print > "$out/sources.txt"
javac -encoding UTF-8 --release 11 -classpath "$jar" -d "$out/classes" @"$out/sources.txt"
jar cf "$out/classes.jar" -C "$out/classes" .
"$bt/d8" --min-api 23 --lib "$jar" --output "$out/dex" "$out/classes.jar"
python3 - "$out" <<'PY'
import pathlib,zipfile,sys
p=pathlib.Path(sys.argv[1])
with zipfile.ZipFile(p/'linked.apk','a',compression=zipfile.ZIP_DEFLATED) as z:
    for dex in (p/'dex').glob('*.dex'):z.write(dex,dex.name)
PY
"$bt/zipalign" -f 4 "$out/linked.apk" "$out/aligned.apk"
"$bt/apksigner" sign --key "$STAGE1_PLATFORM_KEY" --cert "$STAGE1_PLATFORM_CERT" --out "$out/runtime-test.apk" "$out/aligned.apk"
