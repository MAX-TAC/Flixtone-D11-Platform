#!/usr/bin/env bash
set -euo pipefail
bt="$ANDROID_HOME/build-tools/36.0.0"
mkdir -p "$RUNNER_TEMP/fakes"
for n in {10..22}; do
  cat > "$RUNNER_TEMP/AndroidManifest.xml" <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="dev.lumatest.demo$n">
<uses-sdk android:minSdkVersion="24" android:targetSdkVersion="33"/>
<application android:hasCode="false" android:label="TV Demo $n" android:icon="@android:drawable/ic_media_play">
<activity android:name="android.app.Activity" android:exported="true">
<intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LEANBACK_LAUNCHER"/></intent-filter>
</activity></application></manifest>
XML
  "$bt/aapt2" link -I "$ANDROID_HOME/platforms/android-34/android.jar" --manifest "$RUNNER_TEMP/AndroidManifest.xml" -o "$RUNNER_TEMP/fakes/$n.apk"
  "$bt/apksigner" sign --key "$RUNNER_TEMP/platform.pk8" --cert "$RUNNER_TEMP/platform.x509.pem" "$RUNNER_TEMP/fakes/$n.apk"
done
mkdir -p "$RUNNER_TEMP/forecast-classes" "$RUNNER_TEMP/forecast-dex"
cat > "$RUNNER_TEMP/forecast-manifest.xml" <<XML
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="dev.lumatest.forecast"><uses-sdk android:minSdkVersion="24" android:targetSdkVersion="33"/><application/><instrumentation android:name=".ForecastFixture" android:targetPackage="com.projectorlauncher"/></manifest>
XML
javac --release 11 -cp "$ANDROID_HOME/platforms/android-34/android.jar" -d "$RUNNER_TEMP/forecast-classes" apps/luma-home/tests/ForecastFixture.java
jar cf "$RUNNER_TEMP/forecast.jar" -C "$RUNNER_TEMP/forecast-classes" .
java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --min-api 24 --output "$RUNNER_TEMP/forecast-dex" "$RUNNER_TEMP/forecast.jar"
"$bt/aapt2" link -I "$ANDROID_HOME/platforms/android-34/android.jar" --manifest "$RUNNER_TEMP/forecast-manifest.xml" -o "$RUNNER_TEMP/fakes/forecast.apk"
python3 - "$RUNNER_TEMP/fakes/forecast.apk" "$RUNNER_TEMP/forecast-dex/classes.dex" <<'PY'
import sys,zipfile
with zipfile.ZipFile(sys.argv[1],'a') as z:z.write(sys.argv[2],'classes.dex')
PY
"$bt/apksigner" sign --key "$RUNNER_TEMP/platform.pk8" --cert "$RUNNER_TEMP/platform.x509.pem" "$RUNNER_TEMP/fakes/forecast.apk"
