#!/usr/bin/env bash
set -euo pipefail
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]] || exit 3
# Use a virtual USB remote on the disposable TV AVD. Its Generic.kl maps
# Linux 158 to Android BACK and 172 to HOME. Exercise the input filter directly.
hold(){
  local scan=158
  if [[ "$1" == HOME ]]; then scan=172; fi
  adb shell -T uinput - <<EVENTS
{"id":1,"command":"register","name":"Luma Test Remote","vid":6353,"pid":797,"bus":"usb","configuration":[{"type":100,"data":[1]},{"type":101,"data":[28,103,105,106,108,158,172]}]}
{"id":1,"command":"delay","duration":1300}
{"id":1,"command":"inject","events":[1,$scan,1,0,0,0]}
{"id":1,"command":"delay","duration":850}
{"id":1,"command":"inject","events":[1,$scan,0,0,0,0]}
{"id":1,"command":"delay","duration":600}
EVENTS
  sleep 1
}
dir=apps/luma-home
pkg=com.projectorlauncher
mkdir -p evidence
trap 'adb exec-out screencap -p > evidence/last.png || true; adb shell dumpsys window > evidence/window.txt || true; adb logcat -d -b crash >evidence/crash.txt || true' EXIT
shot(){ sleep 0.7; adb exec-out screencap -p > "evidence/$1.png"; }
key(){ adb shell input keyevent "$1"; sleep 0.45; }
expect(){ for i in {1..20}; do
  f=$(adb shell dumpsys window | grep mCurrentFocus || true)
  short=$(echo "$f" | sed "s@com.projectorlauncher/com.projectorlauncher\.@com.projectorlauncher/.@g")
  if [[ "$short" == *"$1"* ]]; then echo "$f" | tee -a evidence/focus.txt; return; fi
  sleep 1
done; echo "Expected $1 saw $f"; return 1; }
ui(){ adb shell uiautomator dump /sdcard/view.xml >/dev/null; adb exec-out cat /sdcard/view.xml > "evidence/$1.xml"; grep -q "$2" "evidence/$1.xml"; }
adb shell wm size 1920x1080
adb shell wm density 320
adb shell settings put global device_provisioned 1
adb shell settings put secure user_setup_complete 1
adb shell settings put secure tv_user_setup_complete 1
adb shell svc power stayon true
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell input keyevent WAKEUP
adb shell wm dismiss-keyguard
adb install --no-incremental -r "$dir/build/LumaHome-0.3.apk"
for apk in "$RUNNER_TEMP"/fakes/*.apk; do adb install --no-incremental "$apk" >/dev/null; done
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -p "$pkg" | tee evidence/resolve.txt
# Only on the disposable Google TV AVD after the qemu guard. The system image
# gives the preinstalled TV Home precedence even after set-home-activity.
adb shell cmd package set-home-activity --user 0 "$pkg/.MainActivity"
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tee evidence/home-before.txt
if adb shell pm path com.google.android.tvlauncher | grep -q package:; then
    adb shell pm disable-user --user 0 com.google.android.tvlauncher
fi
adb shell cmd package set-home-activity --user 0 "$pkg/.MainActivity"
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tee evidence/home-after.txt
adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER -p "$pkg"
expect "$pkg/.MainActivity"
sleep 2
shot setup
key DPAD_CENTER
shot language
key DPAD_CENTER
shot wifi
key DPAD_DOWN
key DPAD_CENTER
shot city
key DPAD_DOWN
key DPAD_DOWN
key DPAD_CENTER
sleep 3
shot home
key DPAD_DOWN
key DPAD_DOWN
shot apps
key BACK
key MENU
expect "$pkg/.SettingsActivity"
shot launcher
ui launcher "Иконок в доке"
! grep -q 'Кнопки пульта\|Недавние приложения\|Настройки системы' evidence/launcher.xml
key DPAD_DOWN
key DPAD_CENTER
ui clock "Стиль"
for i in {1..5}; do key DPAD_CENTER; done
shot dot-preview
ui dot "Точечный"
key BACK
key BACK
expect "$pkg/.MainActivity"
shot dots
adb shell am instrument -w dev.lumatest.forecast/.ForecastFixture
adb shell am start -W -n "$pkg/.MainActivity"
expect "$pkg/.MainActivity"
key DPAD_UP
key DPAD_LEFT
key DPAD_CENTER
expect "$pkg/.WeatherActivity"
shot weather-fullscreen
key BACK
expect "$pkg/.MainActivity"
key BACK
key MENU
key DPAD_DOWN
key DPAD_DOWN
key DPAD_CENTER
ui weather-settings "Показывать погоду"
key DPAD_CENTER
ui weather-off "Выключено"
key DPAD_CENTER
ui weather-on "Включено"
key DPAD_DOWN
key DPAD_DOWN
ui ip-focus "Определить по IP"
shot weather-settings
key BACK
key BACK
expect "$pkg/.MainActivity"
adb shell pm grant "$pkg" android.permission.READ_MEDIA_IMAGES
mkdir -p "$RUNNER_TEMP/gallery"
cp apps/luma-home/assets/wallpaper.jpg "$RUNNER_TEMP/gallery/luma.jpg"
adb shell mkdir -p /sdcard/Pictures
adb push "$RUNNER_TEMP/gallery/luma.jpg" /sdcard/Pictures/luma.jpg
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Pictures/luma.jpg
sleep 2
key MENU
key DPAD_CENTER
key DPAD_DOWN
key DPAD_CENTER
expect "$pkg/.WallpaperPickerActivity"
shot gallery
ui gallery "luma.jpg"
key DPAD_CENTER
expect "$pkg/.SettingsActivity"
key BACK
key BACK
expect "$pkg/.MainActivity"
adb shell am start -W -a android.settings.SETTINGS
sleep 2
adb shell dumpsys window | grep mCurrentFocus > evidence/other.txt
if grep -q "$pkg/" evidence/other.txt; then exit 1; fi
key HOME
expect "$pkg/.MainActivity"
adb reboot
timeout 150 adb wait-for-device
for i in {1..80}; do if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi; sleep 2; done
adb shell input keyevent WAKEUP
adb shell wm dismiss-keyguard
expect "$pkg/.MainActivity"
sleep 3
shot reboot
adb shell am start -W -a android.settings.SETTINGS
sleep 1
f=$(adb shell dumpsys window | grep mCurrentFocus)
echo "$f" >> evidence/other.txt
[[ "$f" != *"$pkg/"* && "$f" != *"null"* ]]
sleep 15
f2=$(adb shell dumpsys window | grep mCurrentFocus)
echo "$f2" >> evidence/other.txt
[[ "$f2" != *"$pkg/"* && "$f2" != *"null"* ]]
[[ "$f" == *"com.android.tv.settings/"* && "$f2" == *"com.android.tv.settings/"* ]]
key HOME
expect "$pkg/.MainActivity"
shot returned
adb logcat -d -b crash > evidence/crash.txt
if grep -q "$pkg" evidence/crash.txt; then exit 1; fi
adb shell settings put secure enabled_accessibility_services com.projectorlauncher/com.projectorlauncher.PowerService
adb shell settings put secure accessibility_enabled 1
sleep 5
adb shell dumpsys accessibility > evidence/accessibility.txt
grep -q 'Bound services:.*Luma Home' evidence/accessibility.txt
adb shell am start -W -n dev.lumatest.demo10/android.app.Activity
sleep 1
adb shell am start -W -n dev.lumatest.demo11/android.app.Activity
sleep 1
adb shell grep -E ' (158|172) ' /system/usr/keylayout/Generic.kl || true
adb shell dumpsys input > evidence/input.txt
hold BACK
sleep 2
adb shell dumpsys window | grep mCurrentFocus | tee evidence/longback.txt
# A normal BACK would pop the top task. A second hold must bring it back.
hold BACK
adb shell dumpsys window | grep mCurrentFocus | tee evidence/back-again.txt
hold BACK
adb shell dumpsys window | grep mCurrentFocus | tee evidence/back-third.txt
key HOME
expect "$pkg/.MainActivity"
sleep 2
hold HOME
sleep 2
shot longhome
adb shell dumpsys window | grep mCurrentFocus | tee evidence/longhome.txt
adb logcat -d -s PL ActivityTaskManager AndroidRuntime InputReader EventHub Uinput > evidence/gesture.txt
tail -n 26 evidence/gesture.txt
grep -q 'RecentsActivity' evidence/longhome.txt
key DPAD_CENTER
expect "dev.lumatest.demo10/"
grep -q 'dev.lumatest.demo10/' evidence/longback.txt
grep -q 'dev.lumatest.demo11/' evidence/back-again.txt
grep -q 'dev.lumatest.demo10/' evidence/back-third.txt
key HOME
expect "$pkg/.MainActivity"
key DPAD_UP
for i in {1..3}; do key DPAD_RIGHT; done
key DPAD_CENTER
expect "com.android.tv.settings/"
shot system-settings
key HOME
expect "$pkg/.MainActivity"
adb logcat -d -b crash >evidence/crash.txt
if grep -q "$pkg" evidence/crash.txt; then exit 1; fi
echo PASS > evidence/result.txt

