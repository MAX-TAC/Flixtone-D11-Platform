# Приёмка FlixTone Home на 8054

Все пункты ниже — план проверки. Наличие инструкции не означает выполненного теста.
Требуется подписанный `build/flixtone-home-8054.apk`; CI проверяет сертификат и подпись.

## 1. До установки

Сохранить текущий APK и выбранный HOME. В PowerShell указать точный serial из `adb devices`:

```powershell
$adb='C:\path\platform-tools\adb.exe'
$serial='IP:PORT'
$diag=Join-Path $env:TEMP ('launcher-8054-'+(Get-Date -Format yyyyMMdd-HHmmss))
New-Item -ItemType Directory -Force -Path $diag | Out-Null
& $adb -s $serial shell getprop ro.rjpj.machine.id
& $adb -s $serial shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME |
  Set-Content -LiteralPath "$diag\home-before.txt"
& $adb -s $serial shell dumpsys package com.techgenius.tvoslauncher | Set-Content -LiteralPath "$diag\package-before.txt"
& $adb -s $serial shell settings get secure enabled_accessibility_services | Set-Content -LiteralPath "$diag\accessibility-before.txt"
& $adb -s $serial shell getprop persist.rjpj.projector.mode | Set-Content -LiteralPath "$diag\projection-before.txt"
& $adb -s $serial shell pm path com.techgenius.tvoslauncher
# Скопировать полученный путь base.apk следующей командой:
& $adb -s $serial pull /data/app/EXACT_PATH/base.apk "$diag\launcher-before.apk"
```

Если установленный APK подписан другим ключом, `install -r` завершится `UPDATE_INCOMPATIBLE`.
В этом случае остановиться: автоматического удаления пакета и потери данных в скрипте нет.

## 2. Установка и ручная проверка

```powershell
& $adb -s $serial install -r .\build\flixtone-home-8054.apk
& $adb -s $serial shell am start -n com.techgenius.tvoslauncher/.MainActivity
```

Пройти только пультом:

1. Положение: до → выбрать карточку → сверить реальную ориентацию картинки и свойство → вернуть исходное положение.
2. Язык: русский/английский/одна третья системная локаль; проверить системный язык и возврат назад.
3. Сеть: открытая и WPA2-сеть, неверный пароль, отказ разрешения, выключенный Wi-Fi,
   системный fallback и возврат на тот же шаг, уже подключённый Ethernet.
4. Погода: нет Location provider → ручной город, отсутствует сеть → понятная ошибка,
   найденный город → подтверждение, пропуск → виджет отсутствует.
5. Завершение: перезапуск не показывает настройку; сброс настроек лаунчера требует подтверждения
   и повторно запускает четыре шага.
6. Все пять часов, имя и аватар, восемь приложений в доке, удаление из дока удержанием OK,
   установка и удаление приложения извне, свои обои с USB и после извлечения USB.
7. Три разных приложения (включая проигрыватель): двойной MENU открывает overlay;
   одиночный MENU остаётся доступен; удержание не открывает overlay; Назад возвращает в приложение.
8. Переключение сохраняет состояние задачи. Закрытие останавливает выбранное приложение,
   карточка не возвращается до нового запуска; HOME и системные компоненты не закрываются.
9. Только HDMI1/HW6 и HDMI2/HW7; реальная картинка с обоих входов.
10. В настройках выбирается другой HOME; после перезагрузки лаунчер не перехватывает его.

Accessibility уже могла быть включена ранее, но это нужно проверить для установленного APK.
При необходимости включить сервис через Android Accessibility Settings.

## 3. Измерения

После окончания анимаций/загрузки обоев и погоды снять:

```powershell
& $adb -s $serial shell dumpsys meminfo com.techgenius.tvoslauncher | Set-Content -LiteralPath "$diag\meminfo.txt"
& $adb -s $serial shell dumpsys cpuinfo | Set-Content -LiteralPath "$diag\cpuinfo.txt"
& $adb -s $serial shell dumpsys gfxinfo com.techgenius.tvoslauncher framestats | Set-Content -LiteralPath "$diag\gfxinfo.txt"
& $adb -s $serial logcat -d -t 2000 | Set-Content -LiteralPath "$diag\logcat.txt"
```

Цели ТЗ: PSS <100 MiB, CPU в покое <1%, навигация 60 FPS. Нужна серия наблюдений в покое
и после навигации. Один `dumpsys` CPU или успешная компиляция этого не подтверждают.
Сохранить fingerprint, SHA-256 APK, дату и исходный вывод. Серийники/MAC не публиковать.

## 4. Назначение HOME и откат

Только после успешного ручного запуска и проверки пульта выбрать HOME через настройки Android.
Командный эквивалент:

```powershell
& $adb -s $serial shell cmd package set-home-activity com.techgenius.tvoslauncher/.MainActivity
```

Откат HOME: подставить **сохранённый** компонент из `home-before.txt`:

```powershell
& $adb -s $serial shell cmd package set-home-activity ORIGINAL_PACKAGE/ORIGINAL_ACTIVITY
```

Откат APK при одинаковой подписи: `adb -s SERIAL install -r -d launcher-before.apk`.
Если Android запретит downgrade, остановиться и согласовать следующий шаг; `pm clear`,
удаление пакета, отключение стокового HOME и запись в системные разделы здесь не выполняются.
