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
