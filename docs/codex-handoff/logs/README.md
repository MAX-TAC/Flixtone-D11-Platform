# Логи для задания Codex

| Файл | Что это |
|---|---|
| `c2hal-emplace.log` | Регистрация компонентов Codec2 HAL после перезапуска `android-hardware-media-c2-hal-1-1`. Видно, что DV-компоненты `0x201…0x21a` **регистрируются**. |
| `kodi.log` | Полный debug-лог Kodi 21.3 при попытке воспроизведения DV Profile 5. Ключевая строка: `CAndroidUtils::GetDolbyVisionCapabilities Display: false, MediaCodec: false`. Список `Testing codec:` показывает отсутствие DV. |
| `vendor-etc-media_codecs.xml` | Снимок `/vendor/etc/media_codecs.xml` с устройства — 22 DV-блока `type="video/dolby-vision"`. |

## Как собрано

```bash
# 1. Перезапуск HAL
adb shell "su 0 setprop ctl.restart android-hardware-media-c2-hal-1-1"
adb logcat -d -b all > c2hal-init.log

# 2. Проверка MediaCodecList (собственная утилита)
adb push listcodecs.dex /data/local/tmp/
adb shell "CLASSPATH=/data/local/tmp/listcodecs.dex app_process /system/bin ListCodecs"

# 3. Kodi debug
# Настройки → Система → Логирование → Включить отладочный лог
# Запуск DV-файла
adb pull /storage/emulated/0/Android/data/org.xbmc.kodi/files/.kodi/temp/kodi.log
```

## Ключевые выводы

1. **HAL**: 62 компонента зарегистрировано, среди них 22 DV (`0x201…0x21a`).
2. **MediaCodecList**: 76 кодеков (ALL) / 71 (REGULAR), **DV: 0**.
3. **Kodi**: `MediaCodec: false`, выбирает `c2.mtk.hevc.decoder`.
4. **createByCodecName** для любого DV-компонента → `NAME_NOT_FOUND`.

Противоречие: HAL видит DV, framework — нет. Именно его нужно объяснить.
