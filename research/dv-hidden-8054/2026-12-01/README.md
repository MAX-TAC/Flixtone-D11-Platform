# Повторение проверки DV и direct config

База — handoff80cee8d4322b3e40c84e41eb0e4e70dbce9afdbd. [Отчёт](../../../docs/hardware/DV-AND-HIDDEN-FEATURES-8054-REVIEW.md) содержит статусы фактов, реальные цепочки, адреса и ограничения. [evidence.json](evidence.json) — производные сведения, [verification.json](verification.json) — результат offline-проверок.

Из корня репозитория:

```text
python tools/audit_8054_dv_inputs.py
```

Ожидаются62HAL emplace/22DV,54XMLdecoders/22DV,нет required tunnel/secure у non-secureDV; Kodi MediaCodec:false/HEVC. В отдельном сохранённом [Supported components](live-hal-supported-components.txt) —23компонента/DV0. Утилита разбирает файлы и сама не обращается к устройству. Полный исходный live dump завершился exit0/End of dump; из публичного excerpt удалены только сведения об активном воспроизведении.

Для дополнительной сверки указать собственные локальные файлы:

```text
python tools/audit_8054_dv_inputs.py --original-xml ORIGINAL_MEDIA_CODECS.xml --performance-xml ORIGINAL_PERFORMANCE.xml --settings-apk SETTINGS_CANDIDATE.apk --hal-dump SAVED_HAL_DUMP.txt
```

Оригинальные XML/ELF извлекались только из сохранённого super8054: валидировались LPmetadata/checksums и границы разделов, затем dump.erofs --offset/--path/--cat. ELF32ARM не загружались и не выполнялись. SHA и имена разделов/файлов в evidence; для повторной трассировки в Ghidra/аналогичном инструменте использовать именно совпавшие библиотеки. Адреса функций в отчёте приведены без Thumb-бита; методика — ограниченный разбор экспортированных функций и PLTrelocations, не полный граф всего ELF.

APK проверялся по class_defs DEX, не совпадениям строк: в Settings2.40 определены MtkTvConfig/Base/TVNative/Wrapper в classes16.dex. Классы не выполнялись. Подсчёт полей TypeBase сверялся по smali TvServices и DEX самого кандидата.

Текущий [Java-helper](../../../tools/diagnostics/MtkTvConfigReadOnlyProbe.java) скомпилирован `javac --release 8`, но не интегрирован в APK. Передавать ему нужно ClassLoader настоящего приложения, не делать из него app_process-тест вместо APK-теста. Он не содержит setter, не создаёт DexClassLoader и не объявляет аппаратную поддержку по getter. Для native/HIDL нужна изоляция в отдельном private процессе того же UID.

[PowerShell-сборщик](../../../tools/diagnostics/collect-dv-readonly.ps1) проверен парсером и mock-ADB:17разрешённых команд с правильным serial; при недоступном устройстве завершение после get-state. Сам сборщик на устройстве не запускался. Отдельные штатные команды были выполнены с разрешения владельца: lshal debug дал полный Supported components,4native-хеша совпали с анализируемыми файлами. Скрипт не соединяется, не устанавливает APK, не перезапускает службы/устройство, не очищает логи и не пишет настройки. Его полный запуск — отдельный согласованный сеанс; вывод/дампы не загружаются в Git автоматически.

Собственный отражённый HwParcel-probe перед штатным dump завершился Killed/137 после первого компонента. Неполный вывод не используется как список; неудачный инструмент не публикуется. Его единственный временный DEX удалён, отсутствие проверено. APK/настройки/службы не менялись. Причина завершения137 неизвестна; это не объявлено дефектом прошивки.

AndroidX/exact CI не перезапускались: APK2.40/Projection Correction и код приложения не менялись. Наличие helper source/успешная компиляция не означает CFGR_OK на устройстве. Статус: STATIC_AND_LOG_REVIEW_WITH_AUTHORIZED_DEVICE_READS; vendor DV0 подтверждён, причина внутри vendor и APK-side CFGR_OK ещё не установлены.

## Продолжение до уровня драйвера

[driver-evidence.json](driver-evidence.json) содержит отдельный следующий этап:47байт
применённой VCUтаблицы, независимое совпадение со штатным codec_capability,6совпавших
дополнительных live-хешей, ARM64RELA-цепочку и данные исправленной сборки native-getter.
Эта таблица не запрещает DVHE/DVAV; аппаратное DV-декодирование из этого не следует.

[Декодер таблицы](../../../tools/decode_8054_vdec_capability.py) принимает только
сохранённые данные v0/type1, не обращается к устройству:

```text
python tools/decode_8054_vdec_capability.py --hex 0bc00004009740097400975011840097700948ffff0ffff0ffff0ffff0ffff0ffff0ffff0ffff060261513554550f0 --sysfs-file SAVED_CODEC_CAPABILITY.txt
```

Установлено, что первоначальный отказ способен сохраниться в MI/C2кэше. Стартовая
гонка возможна по originalinit, но не подтверждена текущими runtime-данными.
[Native-проверка](../../../tools/diagnostics/DV-PROFILE-READONLY.md) подготовлена,
CI46741912471/95b26e6 успешен;5hostmockсценариев сASan/UBSan, ARM32/ARM64ELF/SHAпроверены.
Первый артефакт46741535561 имел неправильный MI-envelope и не используется.
Ни один native-getter на устройстве не запускался: владелец отложил пробу до окончания фильма.

## Уточнение 2 декабря

Владелец сообщил rc0/mask0 исправленного native-getter; агент его не запускал.
Обновлённая оценка и варианты прошивки: [отчёт](../../../../docs/hardware/DV-ROOT-CAUSE-REVIEW-8054.md).
Полные статистики оригинального DOLBY.bin: [JSON](dolby-bin-independent-check.json).
Вывод о файле-заглушке опровергнут; причинная связь отсутствующего output-модуля с decoder-mask не доказана.
