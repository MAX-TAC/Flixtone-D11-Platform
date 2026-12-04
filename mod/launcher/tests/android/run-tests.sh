#!/usr/bin/env bash
set -euo pipefail
if [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]]; then echo 'Refusing physical-device fixtures'; exit 1; fi
mkdir -p stage1-results
adb shell svc power stayon true
adb shell settings put system screen_off_timeout 1800000
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell settings put global device_provisioned 1
adb shell settings put secure user_setup_complete 1
adb shell settings put secure tv_user_setup_complete 1
adb shell wm size 1920x1080
adb shell wm density 320
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell pm disable-user --user 0 com.google.android.tvlauncher
adb install -r -t mod/launcher/build/runtime-test/runtime-test.apk
failed=0
cases='classic duo rounded tall settings-look settings-apps settings-advanced settings-permissions recents control welcome duo-ru recents-ru'
for flavor in baseline candidate; do
    if [[ "$flavor" == baseline ]]; then apk=.stage-work/baseline-build/tvos-stage1.apk; else apk=mod/launcher/build/candidate/tvos-stage1.apk; fi
    adb install -r "$apk"
    adb shell pm clear com.techgenius.tvoslauncher
    adb shell cmd package set-home-activity --user 0 com.techgenius.tvoslauncher/.MainActivity
    resolved=$(adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tr -d '\r')
    echo "$resolved" | tee "stage1-results/$flavor-home-resolution.txt"
    if ! grep -q 'com.techgenius.tvoslauncher/' <<< "$resolved"; then echo 'Wrong HOME fixture'; exit 1; fi
    for scenario in $cases; do
        name="$flavor-$scenario"
        adb shell input keyevent KEYCODE_WAKEUP
        adb logcat -c
        timeout 90 adb shell am instrument -w -e scenario "$scenario" -e flavor "$flavor" dev.projectorsoft.launcher.stage1test/.Stage1Runtime > "stage1-results/$name.txt" 2>&1 || true
        cat "stage1-results/$name.txt"
        adb pull "/sdcard/Android/data/com.techgenius.tvoslauncher/files/stage1-evidence/$name.json" "stage1-results/$name.json" || true
        adb pull "/sdcard/Android/data/com.techgenius.tvoslauncher/files/stage1-evidence/$name.png" "stage1-results/$name.png" || true
        adb pull "/sdcard/Android/data/com.techgenius.tvoslauncher/files/stage1-evidence/failure-$name.png" "stage1-results/failure-$name.png" 2>/dev/null || true
        adb logcat -b main -b system -b crash -d > "stage1-results/$name-logcat.txt"
        if ! grep -q 'passed=true' "stage1-results/$name.txt"; then failed=1; fi
    done
done
adb shell wm size > stage1-results/display.txt
adb shell wm density >> stage1-results/display.txt
python3 mod/launcher/tests/compare-layouts.py stage1-results || failed=1
exit "$failed"
