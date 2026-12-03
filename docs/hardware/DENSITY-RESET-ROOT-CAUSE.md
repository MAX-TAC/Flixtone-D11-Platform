# Density сбрасывается после перезагрузки 8054: причина и решение

> Уточнение от 3 декабря 2026: этот отчёт описывает прежний профиль Android1920×1080/density320. Для первого кандидата с отрисовкой3840×2160 целевая логическая density —640 при сохранении масштаба. Старое принудительное возвращение320 нельзя автоматически переносить в4K. Актуальная миграция и приёмка описаны в [плане v1](../tasks/FIRMWARE-V1-BUILD-PLAN-8054.md); выводы ниже сохраняются как история конкретного сбоя.

Дата: 2026-12-02
Проблема: после перезагрузки интерфейс становится огромным (density 640 вместо 320)

---

## Корневая причина: приложение `com.android.toofifi`

```
12-02 19:21:00.674  2880 I ClientApplication: checkAndResetDensity() wm density reset
12-02 19:21:00.686  1249 I ClientApplication: checkAndResetDensity() wm density reset
```

Приложение **`com.android.toofifi`** при загрузке вызывает `wm density reset`, который **стирает**
`display_density_forced` из secure settings. После этого DisplayManager применяет
`DensityMapping` по физическому разрешению 3840×2160 → **density 640**.

### Что это за приложение

```
package: com.android.toofifi
APK:     /system/app/FTAirplayWireless/FTAirplayWireless.apk
version: V3.3.4.1_20837_20260709
flags:   [ SYSTEM ]
receiver: com.android.toofifi/.receiver.BootCompletedReceiver
          priority 9999, BOOT_COMPLETED
class:   ClientApplication.checkAndResetDensity()
```

Это **AirPlay / Wireless Display** приложение (FTAirplayWireless). Пользователь от
AirPlay/Miracast отказался ранее — приложение не нужно.

**Проверено:** только это приложение содержит `checkAndResetDensity`
(поиск по всем APK в `_apks`).

---

## Вторая причина: неправильный ключ settings

`display_density_forced` — это **SECURE** setting, а не global.

```
settings list secure: display_density_forced=    ← правильное место
settings list global: display_density_forced=320 ← ошибка (писалось ранее)
```

Запись в `global` **не работала** — система читает из `secure`.

---

## Решение

```bash
# 1. Отключить виновника (AirPlay/Miracast не используются)
adb shell "su 0 pm disable-user --user 0 com.android.toofifi"

# 2. Записать density в правильное место (SECURE, не global!)
adb shell "settings put secure display_density_forced 320"
adb shell "settings delete global display_density_forced"   # убрать мусор

# 3. Проверить
adb shell "wm density"                                   # должно быть 320
adb shell "settings get secure display_density_forced"   # должно быть 320
```

### Выполнено 2026-12-02

```
Package com.android.toofifi new state: disabled-user
wm density → Physical density: 320
settings get secure display_density_forced → 320
process com.android.toofifi → не запущен
```

Отключение сохраняется в `/data/system/users/0/package-restrictions.xml`
(проверено: `pm list packages -d` содержит `com.android.toofifi`).

---

## Почему это работало не всегда

1. Ранее писалось в `global` — система не читала.
2. `wm density reset` (вручную или от toofifi) **удаляет** ключ из secure.
3. После удаления — DisplayManager снова применяет DensityMapping → 640.

Теперь toofifi отключён — `wm density reset` при загрузке не вызывается.

---

## Проверка после перезагрузки — ПРОЙДЕНА

Перезагрузка выполнена 2026-12-02, проверено через 109 секунд uptime:

```
wm density:                    Physical density: 320   ✅
secure display_density_forced: 320                     ✅
global display_density_forced: null                    ✅
pm list packages -d:           com.android.toofifi      ✅
процесс toofifi:               отсутствует             ✅
checkAndResetDensity в логах:  НЕ вызывался            ✅
```

**Проблема решена окончательно.** Density не сбрасывается после перезагрузки.

---

## Проверка после следующей перезагрузки (если понадобится)

```bash
adb shell "wm density"
adb shell "settings get secure display_density_forced"
adb shell "pm list packages -d | grep toofifi"
```

Ожидается: `320`, `320`, `com.android.toofifi`.
Если density снова 640 — значит остался другой виновник, проверить:
```bash
adb logcat -d | grep -i "checkAndResetDensity\|wm density"
```

---

## Дополнительная страховка (если понадобится)

Если после отключения toofifi density всё равно сбрасывается, добавить в наш мод
`TvSettingsPlus` (или отдельный APK) `BootReceiver`:

```java
// на BOOT_COMPLETED
if (Settings.Secure.getInt(getContentResolver(), "display_density_forced", 0) != 320) {
    Settings.Secure.putInt(getContentResolver(), "display_density_forced", 320);
}
```

Но пока не требуется — toofifi был единственным виновником.

---

## Связанные факты

| Факт | Значение |
|---|---|
| Физическое разрешение | 3840×2160 |
| Override size | 1920×1080 |
| `ro.sf.lcd_density` | 320 (правильно) |
| `vendor.mtk.sf.lcd.density` | 320 (правильно) |
| DensityMapping для 3840×2160 | 640 (почему и происходит сброс) |
| Нужная density | **320** |
