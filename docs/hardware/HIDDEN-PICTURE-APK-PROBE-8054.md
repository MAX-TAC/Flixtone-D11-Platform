# Deblocking: переход к проверке из APK

2 декабря 2026. Исходное задание: [e62dfa9](https://github.com/MAX-TAC/Flixtone-D11-Platform/blob/e62dfa9/docs/codex-handoff/CODEX-TZ-HIDDEN-FUNCTIONS-IN-MOD.md).
Все три указанных документа прочитаны. Подготовлена реализация одноразовой
пробы в TvSettingsPlus; **результат с проектора ещё не получен**.

Подробности реализации, последовательность, критерии допуска и восстановление:
[8054_HIDDEN_PICTURE_PROBE_242.md](https://github.com/MAX-TAC/Projector-Soft/blob/1b7687ed8ed5c0b955735890f939787c6a53c6fc/docs/8054_HIDDEN_PICTURE_PROBE_242.md).

## Что уточнено по точному OEM-коду

- `MtkTvConfig/Base`, `TVNative/Wrapper` уже определены в Settings classes16,
  HIDL-клиент IMtkDmCommon — в classes5. Используется ClassLoader приложения.
  Создавать второй SDK через DexClassLoader для этого APK не требуется.
- Context не принимается конструктором MtkTvConfig. Отказ app_process и наличие
  Context в APK не доказывают причину CANT_INIT; проверяем фактический результат.
- Формат packed min/max установлен по getMinValue/getMaxValue: low16 signed min,
  high16 signed max. 65536=0..1. Спекулятивного перебора2/3 нет.
- **Native isConfigEnabled возвращает0 при успехе**, а не Boolean1:
  это явно проверяет TVSettingConfig.isConfigEnabled(String)Z.
- RPC-init вызывается через getService(false)/mtk_hidl_rpc_init. Полный DMServer
  не запускается: его lifecycle включает также DTV_START/vold.
- Используется только PQ config `g_video__vid_deblocking`, не VDEC
  DisableDeblocking. В Global нет новой фиктивной настройки.

Отсутствие отдельного Java-setter при смене picture_mode не исключает внутреннее
применение параметра в native PQ-пресете. Экспорты также не доказывают видимый
эффект или аппаратную доступность. Ошибка-1 не приравнивается к NOT_SUPPORT-4.

## Границы пробы

Она не выполняется при boot, update или обычном открытии MainSettings. На
существующей диагностической странице есть отдельное действие с подтверждением.
Private service выполняется в :hidden_picture_probe с UID1000 и проверкой
8054/unlocked. Таймер20сек завершает только собственный клиент при зависании;
это не гарантирует отмену уже отправленной vendor-операции.

До записи сохраняются baseline и контекст. Исходный0 проверяется0→1→0,
исходный1 —1→0→1. Два rc0, readback и возврат нужны одновременно. При смене
источника нет replay в другой профиль. Журнал переживает процесс/обновление,
параллельная и автоматическая повторная пробы исключены. Для прерванного
состояния подготовлен отдельный возврат baseline с подтверждением: только
в исходном контексте, без повторения эксперимента. Это необходимо, поскольку
штатного Deblocking-редактора для ручного возврата нет.

**Deblocking-переключатель и остальные скрытые контролы ещё не добавлены.**
Порядок сохраняется: фактический APK rc0 → переключатель → визуальная проверка
YouTube1080p → следующие функции по одной. AISR/de_count/dark_detail/
local_contrast и рабочие пользовательские настройки не менялись.

## Состояние

Функциональный commit Projector-Soft7bc9760; тестовая коррекцияc63da1b и
контекстный возврат1b7687e. Финальные AndroidX и Exact успешно завершены. Native rc/get/readback и визуальный эффект: **NOT_RUN**.
На проекторе агент ничего не устанавливал/не запускал. Следующий аппаратный
шаг требует отдельного согласованного сеанса после просмотра фильма.

Отрицательный результат в частном диагностическом процессе не доказывает,
что тёплый SDK основного процесса также откажет: при CANT_INIT следует
разобрать регистрацию клиента/SELinux/процесс и native init по конкретному логу.
Не переносить зависающий native init в главный UI-поток автоматически.

## Итог программного этапа

Кандидат **2.42/versionCode242**, source1b7687ed8ed5c0b955735890f939787c6a53c6fc.
[Exact46933765600](https://github.com/MAX-TAC/Projector-Soft/actions/runs/46933765600) /
[APK artifact15637002668](https://github.com/MAX-TAC/Projector-Soft/actions/runs/46933765600/artifacts/15637002668).
SHA256 APK `514fea63ed6ea5f0d68e375c9998c475b51f271ffb67b0954c481367b4c71c31`.
AndroidX145/0/0/0,17XML; новые24JVM+7AndroidX. Source-safety, OEM, Windows/Linux
preflight, private-processManifest, подписьoriginal8054,15 неизменныхDEX/ресурсы
и ожидаемыйclasses13diff — PASS. Collector PowerShell проверен парсером и
двумя mock-сценариями без ADB. BUILT_UNTESTED; native/device NOT_RUN.

Промежуточныйc63/139tests artifact15634940919 не является финальным: в нём
ещё нет отдельного подтверждаемого возврата сохранённого baseline.
Следующий шаг — отдельно разрешённая установка/одна проба после фильма.
