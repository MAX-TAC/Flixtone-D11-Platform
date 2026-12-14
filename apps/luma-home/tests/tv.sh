#!/usr/bin/env bash
set -euo pipefail
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || exit 3
dir=apps/luma-home
pkg=com.projectorlauncher
mkdir -p evidence
trap 'adb exec-out screencap -p > evidence/last.png || true; adb shell dumpsys window windows > evidence/window.txt || true; adb logcat -d -b crash >evidence/crash.txt || true' EXIT
shot(){ sleep 0.7; adb exec-out screencap -p > "evidence/$1.png"; }
key(){ adb shell input keyevent "$1"; sleep 0.45; }
expect(){ for i in {1..20}; do
  f=$(adb shell dumpsys window windows | grep mCurrentFocus || true)
  if [[ "$f" == *"$1"* ]]; then echo "$f" | tee -a evidence/focus.txt; return; fi
  sleep 1
done; echo "Expected $1 saw $f"; return 1; }
ui(){ adb shell uiautomator dump /sdcard/view.xml >/dev/null; adb exec-out cat /sdcard/view.xml > "evidence/$1.xml"; grep -q "$2" "evidence/$1.xml"; }
adb shell wm size 1920x1080
adb shell wm density 320
adb shell settings put global device_provisioned 1
adb shell settings put secure user_setup_complete 1
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell input keyevent WAKEUP
adb shell wm dismiss-keyguard
adb install -r "$dir/build/LumaHome-0.2.apk"
for apk in "$RUNNER_TEMP"/fakes/*.apk; do adb install "$apk" >/dev/null; done
adb shell cmd package set-home-activity "$pkg/.MainActivity"
adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -p "$pkg"
expect "$pkg/.MainActivity"
sleep 2
shot setup
key DPAD_CENTER
shot language
key DPAD_CENTER
sleep 3
shot home
key DPAD_DOWN
key DPAD_DOWN
shot apps
key BACK
key DPAD_UP
key DPAD_CENTER
expect "$pkg/.SettingsActivity"
shot chooser
ui chooser "Настройки системы"
key DPAD_CENTER
shot launcher
ui launcher "Иконок в доке"
key DPAD_DOWN
key DPAD_CENTER
ui clock "Стиль"
for i in {1..5}; do key DPAD_CENTER; done
shot dot-preview
ui dot "Точечный"
key BACK
key BACK
key BACK
expect "$pkg/.MainActivity"
key BACK
shot dots
adb shell am start -W -a android.settings.SETTINGS
sleep 2
adb shell dumpsys window windows | grep mCurrentFocus > evidence/other.txt
! grep -q "$pkg/" evidence/other.txt
key HOME
expect "$pkg/.MainActivity"
adb reboot
timeout 150 adb wait-for-device
for i in {1..80}; do if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi; sleep 2; done
adb shell input keyevent WAKEUP
adb shell wm dismiss-keyguard
expect "$pkg/.MainActivity"
shot reboot
adb shell am start -W -a android.settings.SETTINGS
sleep 1
f=$(adb shell dumpsys window windows | grep mCurrentFocus)
echo "$f" >> evidence/other.txt
[[ "$f" != *"$pkg/"* && "$f" != *"null"* ]]
sleep 15
f2=$(adb shell dumpsys window windows | grep mCurrentFocus)
echo "$f2" >> evidence/other.txt
[[ "$f2" != *"$pkg/"* && "$f2" != *"null"* ]]
key HOME
expect "$pkg/.MainActivity"
shot returned
adb logcat -d -b crash > evidence/crash.txt
if grep -q "$pkg" evidence/crash.txt; then exit 1; fi
echo PASS > evidence/result.txt
