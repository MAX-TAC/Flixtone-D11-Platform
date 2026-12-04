#!/usr/bin/env bash
set -euo pipefail
if [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]]; then
  echo 'Refusing to run destructive test fixtures on a physical device'; exit 1
fi
mkdir -p runtime-results
adb shell wm size 1920x1080
adb shell wm density 320
adb shell svc power stayon true
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell input keyevent 82
adb shell settings put global device_provisioned 1
adb shell settings put secure user_setup_complete 1
adb shell settings put secure tv_user_setup_complete 1
# AOSP's first-use immersive-mode lesson owns focus above an otherwise rendered app.
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell wm size > runtime-results/display.txt
adb shell wm density >> runtime-results/display.txt
original_home=$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tr -d '\r' | grep '/' | tail -1)
adb install -r candidate/flixtone-home-8054.apk
adb install -r -t candidate/launcher-runtime-tests.apk
adb shell cmd package set-home-activity --user 0 com.techgenius.tvoslauncher/.MainActivity
failed=0
for scenario in setup home open; do
  if [[ "$scenario" == open && "$original_home" == */* ]]; then
    if [[ "$original_home" == com.google.android.tvlauncher/* ]]; then adb shell pm enable --user 0 com.google.android.tvlauncher; fi
    adb shell cmd package set-home-activity --user 0 "$original_home"
  else
    # This Google TV system image resolves its priority=2 HOME even after set-home-activity.
    # Isolate our HOME only on this disposable AVD; restore Google TV for the Open cases.
    if [[ "$original_home" == com.google.android.tvlauncher/* ]]; then adb shell pm disable-user --user 0 com.google.android.tvlauncher; fi
    adb shell cmd package set-home-activity --user 0 com.techgenius.tvoslauncher/.MainActivity
    resolved=$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tr -d '\r')
    echo "$resolved" | tee "runtime-results/$scenario-selected-home.txt"
    if ! grep -q 'com.techgenius.tvoslauncher/' <<< "$resolved"; then echo 'FAIL: fixture did not select our HOME'; exit 1; fi
  fi
  for language in system en ru; do
    name="$scenario-$language"
    adb shell am force-stop com.techgenius.tvoslauncher
    # Explicit first launch clears Android's stopped-package state, as installer Open does.
    # An implicit HOME intent must not be used to unstop a force-stopped package.
    adb shell input keyevent KEYCODE_WAKEUP
    timeout 30 adb shell am start -W -n com.techgenius.tvoslauncher/.MainActivity > "runtime-results/$name-prime.txt"
    adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME > "runtime-results/$name-home-resolution.txt"
    adb logcat -c
    timeout 60 adb shell am instrument -w -e scenario "$scenario" -e locale "$language" dev.projectorsoft.launcher.runtime/.LauncherRuntimeTest > "runtime-results/$name.txt" 2>&1 || true
    cat "runtime-results/$name.txt"
    adb logcat -b main -b system -b crash -d > "runtime-results/$name-logcat.txt"
    adb shell dumpsys activity activities > "runtime-results/$name-activities.txt"
    adb exec-out screencap -p > "runtime-results/$name-after.png"
    if ! grep -q 'passed=true' "runtime-results/$name.txt"; then failed=1; fi
  done
done
adb pull /sdcard/Android/data/com.techgenius.tvoslauncher/files/screenshots runtime-results/ || true
adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p com.techgenius.tvoslauncher > runtime-results/launcher-resolution.txt
cat runtime-results/launcher-resolution.txt
if ! grep -q 'com.techgenius.tvoslauncher/' runtime-results/launcher-resolution.txt; then
  echo 'FAIL: no standard LAUNCHER activity'; failed=1
fi
exit "$failed"
