#!/usr/bin/env bash
set -euo pipefail
if [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]]; then
  echo 'Refusing to run destructive test fixtures on a physical device'; exit 1
fi
mkdir -p runtime-results
adb shell wm size 1920x1080
adb shell wm density 320
adb shell input keyevent 82
original_home=$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tr -d '\r' | grep '/' | tail -1)
adb install -r candidate/flixtone-home-8054.apk
adb install -r -t candidate/launcher-runtime-tests.apk
adb shell cmd package set-home-activity --user 0 com.techgenius.tvoslauncher/.MainActivity
failed=0
for scenario in setup home open; do
  if [[ "$scenario" == open && "$original_home" == */* ]]; then
    adb shell cmd package set-home-activity --user 0 "$original_home"
  else
    adb shell cmd package set-home-activity --user 0 com.techgenius.tvoslauncher/.MainActivity
  fi
  for language in system en ru; do
    name="$scenario-$language"
    adb shell am force-stop com.techgenius.tvoslauncher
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
