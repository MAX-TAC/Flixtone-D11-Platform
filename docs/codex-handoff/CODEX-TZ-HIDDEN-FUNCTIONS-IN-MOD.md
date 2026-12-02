# ТЗ для Codex: включение Deblocking и скрытых функций через мод-меню

Дата: 2026-12-02
Проект: TvSettingsPlus 8054 (`app/tvsettingsplus-mod/src/exact8054/`)
Устройство: FlixTone D11 8054, MTK mt9660/mt5873, Android 13, armeabi-v7a

---

## 1. Задача

Добавить в мод-меню настройки картиночных функций, которые **не имеют ключа `Settings.Global`**
и поэтому недоступны через `settings put`:

- **Deblocking** — `g_video__vid_deblocking`
- MPEG Art Reduction — `g_fusion_picture__mpeg_art_reduction`
- Super Resolution — `g_video__vid_super_resolution`
- Dynamic Range Expansion — `g_video__vid_dynamic_range_expansion`
- Gamut Mapping — `g_video__vid_gamut_mapping_mode`
- Vibrant Color — `g_video__vid_vibrant_color`
- Black/White Stretch — `g_video__vid_black_stretch` / `_white_stretch`
- xvYCC / WGC — `g_video__vid_xvycc` / `_wgc`
- DI Edge / DI MA — `g_video__vid_di_edge` / `_di_ma`

**Приоритет №1 — Deblocking.** Остальные добавлять только после подтверждения, что механизм
работает (см. раздел 5, критерий приёмки).

---

## 2. Почему нельзя просто через `settings put`

Схема для обычных функций:

```
adb shell settings put global tv_picture_video_aisr 3
  → OEM-сервис com.mediatek.tv.service (ContentObserver) видит изменение
  → вызывает MtkTvConfig.setConfigValue("g_video__vid_aisr", 3)
  → нативный слой применяет (у сервиса есть Android Context)
```

Для скрытых функций **нет `tv_*` ключа** в маппинге OEM-сервиса, поэтому:
- `settings put global g_video__vid_deblocking 1` — сервис не слушает `g_*`
- `settings put global tv_picture_video_deblocking 1` — такого ключа нет
- Проверено: никакой реакции в логах

**Вывод:** нужен прямой вызов `MtkTvConfig` из процесса **с Android Context**.

---

## 3. Почему `app_process` не подходит (проверено)

Попытка вызвать из `app_process` от root:

```
HIDL IMtkDmCommon.mtk_hidl_rpc_init() -> 0        ✅ RPC поднят
MTKAPI: JNI_OnLoad OK                             ✅ библиотека загружена
MTKAPI: !!!!!!! BEGIN Do init!!!!!!               ⚠️ началась
(нет "END Do init")                               ❌ не завершилась
setConfigValue(...) -> -1 (CFGR_CANT_INIT)        ❌
```

**Причина:** нативная инициализация `libcom_mediatek_twoworlds_tv_jni.so` требует
Android Context — `app_process` его не имеет.

**Значит:** вызов должен быть из нашего APK (`TvSettingsPlus`), который запускается
как обычное приложение с uid system и platform-подписью.

---

## 4. Архитектура решения

### 4.1 Классы лежат внутри `TvServices.apk`

```
/system_ext/priv-app/TvServices/TvServices.apk
  classes.dex (1 695 444 байт) — содержит:
    com.mediatek.twoworlds.tv.MtkTvConfig
    com.mediatek.twoworlds.tv.MtkTvConfigBase
    com.mediatek.twoworlds.tv.common.MtkTvConfigType      (2446 строковых констант)
    com.mediatek.twoworlds.tv.common.MtkTvConfigTypeBase
    com.mediatek.tv.agent.DolbyVisionService
    vendor.mediatek.tv.mtkdmservice.V1_0.IMtkDmCommon     (HIDL клиент)
```

### 4.2 Загрузка через `DexClassLoader`

```java
String tvServicesApk = "/system_ext/priv-app/TvServices/TvServices.apk";
File codeCache = new File(context.getCodeCacheDir(), "tvservices");
codeCache.mkdirs();
DexClassLoader loader = new DexClassLoader(
    tvServicesApk,
    codeCache.getAbsolutePath(),
    null,
    ClassLoader.getSystemClassLoader()   // или context.getClassLoader()
);
```

### 4.3 Инициализация RPC (обязательно)

```java
// HIDL-сервис работает: init.svc.tv-mtkdmservice-hal-1-0 = running
Class<?> im = loader.loadClass(
    "vendor.mediatek.tv.mtkdmservice.V1_0.IMtkDmCommon");
Object svc = im.getMethod("getService").invoke(null);
if (svc != null) {
    im.getMethod("mtk_hidl_rpc_init").invoke(svc);   // -> 0 = успех
}
```

### 4.4 Вызов настройки

```java
Class<?> typeCls = loader.loadClass(
    "com.mediatek.twoworlds.tv.common.MtkTvConfigType");
String cfgId = (String) typeCls.getField("CFG_VIDEO_VID_DEBLOCKING").get(null);
// -> "g_video__vid_deblocking"

Class<?> cfgCls = loader.loadClass("com.mediatek.twoworlds.tv.MtkTvConfig");
Object cfg = cfgCls.getMethod("getInstance").invoke(null);

int rc = (int) cfgCls.getMethod("setConfigValue", String.class, int.class)
                   .invoke(cfg, cfgId, value);
int current = (int) cfgCls.getMethod("getConfigValue", String.class)
                         .invoke(cfg, cfgId);
int minMax  = (int) cfgCls.getMethod("getMinMaxConfigValue", String.class)
                         .invoke(cfg, cfgId);
int enabled = (int) cfgCls.getMethod("isConfigEnabled", String.class)
                         .invoke(cfg, cfgId);
```

---

## 5. Коды результата (расшифровка)

```
CFGR_OK            =  0    ✅ применить удалось
CFGR_NO_ACTION     =  1    настройка уже была такой
CFGR_CANT_INIT     = -1    ❌ RPC/native не инициализированы (наш app_process)
CFGR_NOT_INIT      = -2    ❌ не инициализировано
CFGR_INV_ARG       = -3    ❌ неверный аргумент
CFGR_NOT_SUPPORT   = -4    ❌ не поддерживается железом
CFGR_REC_NOT_FOUND = -5    ❌ запись не найдена
```

### Критерий приёмки

**Добавлять UI-переключатель ТОЛЬКО если `rc == 0`.**

Если `rc == -1` даже из APK — значит нужен другой путь (см. раздел 8).
Если `rc == -4` — функция не поддерживается, контрол не добавлять.

---

## 6. Проверка на нашем устройстве (обязательно)

Перед реализацией UI — выполнить пробу из APK:

```java
// Порядок строго такой:
// 1) DexClassLoader
// 2) IMtkDmCommon.getService().mtk_hidl_rpc_init()
// 3) MtkTvConfig.getInstance()
// 4) getMinMaxConfigValue(cfgId) — узнать допустимый диапазон
// 5) setConfigValue(cfgId, 1)
// 6) getConfigValue(cfgId) — прочитать обратно
// 7) повторить для value=0
```

**Записать в лог:**
```
DEBLOCKING rpc_init=0 minmax=... set1=... get1=... set0=... get0=... enabled=...
```

**Ожидаемый результат при успехе:** `set1=0`, `get1=1`, `set0=0`, `get0=0`.

### Про `getMinMaxConfigValue`

Возвращает **упакованное** значение. Для deblocking в `app_process` вернуло `65536`
(вероятно `0x00010000`). Нужно разобрать формат:
- верхние 16 бит = max
- нижние 16 бит = min
или наоборот — **уточнить экспериментально** (попробовать значения 0, 1, 2, 3 и смотреть `rc`).

**Не ставить наугад** — если `rc == -3` (`CFGR_INV_ARG`), значит значение вне диапазона.

---

## 7. Требования к UI

### Группа «Скрытые функции» (экспериментальная)

Разместить на странице «Изображение», в конце, с пометкой «Экспериментально»:

```
Обработка изображения
  ...
  ── Экспериментально ──
  Deblocking              → переключатель (0/1)
  MPEG Art Reduction      → переключатель
  Super Resolution        → СПИСОК (уровни, уточнить диапазон)
  Динамический диапазон   → переключатель
  Гамма-маппинг           → список
  Vibrant Color           → переключатель
```

### Требования

1. **Каждый контрол показывает состояние**: `работает` / `недоступно`.
2. Если `rc == -1` — контрол **disabled** с подписью «Требуется инициализация».
3. Если `rc == -4` — контрол не показывать.
4. Значение по умолчанию читать через `getConfigValue`.
5. При изменении — писать через `setConfigValue`, показывать toast с кодом при ошибке.

### Важно

- **Не дублировать** существующие настройки: `de_count`, `dark_detail`, `local_contrast` уже есть
  через `Settings.Global` — их не трогать.
- **AISR** уже есть — отдельно не добавлять.
- **Deblocking** — новый, добавлять первым.

---

## 8. Если из APK тоже вернётся -1

Тогда проверить по порядку:

1. **`mtk_hidl_rpc_init` вернул 0?** Если нет — HIDL-сервис недоступен приложению
   (SELinux/service permission). Проверить логи `dm_hidl_server`.
2. **Приложение имеет platform-подпись?** `dumpsys package <pkg> | grep signatures`.
   Наш TvSettingsPlus подписан platform key — должно быть достаточно.
3. **`Context` передан?** `MtkTvConfig.getInstance()` не принимает Context, но `TVNative`
   может инициализироваться лениво при первом вызове — проверить, что приложение не в
   `directBoot` состоянии.
4. **Попробовать вызвать `dtvComRpcInit` напрямую** через `DMServer` (класс в TvServices):
   ```java
   Class<?> dmCls = loader.loadClass("com.mediatek.dm.DMServer");
   // DMServer — сервис, требует Context; сложнее
   ```
5. **Проверить альтернативный путь** — RPC-обёртка `libmediatek_tv_rpcwrapper.so`:
   ```
   c_scc_vid_set_deblocking / c_scc_vid_get_deblocking
   ```
   Это нативные функции, доступные через JNI. Возможно, есть Java-обёртка
   в `com.mediatek.twoworlds.tv` (искать методы с `scc` в имени).

---

## 9. Что известно про сам механизм

### Deblocking — не заглушка

```
libmediatek_tv_rpcwrapper.so:
  c_scc_vid_set_deblocking
  c_scc_vid_get_deblocking
  x_scc_vid_set_deblocking
  x_scc_vid_get_deblocking

libcodec2.MTK.so:
  Wrapper_MsVdec_DisableDeblocking
  mi_video_DisableDeblocking

libmi3.so:
  mi_video_DisableDeblocking
```

- `set_deblocking` — PQ-настройка (пост-фильтр блочности от сжатия)
- `DisableDeblocking` — отключение встроенного in-loop фильтра VDEC

**Функция реально реализована**, в отличие от DV (где нет модуля ядра).

### Не входит ни в один пресет

Проверено: при смене `picture_mode` 0…19 вызывается **только** `g_video__picture_mode`.
Никакие другие `g_video__*` не применяются. То есть deblocking не включается ни одним
режимом изображения и не имеет UI в OEM.

### Не выведена в OEM UI

Поиск по APK: `g_video__vid_deblocking` встречается как **константа** в
`MtkTvConfigTypeBase` (класс-справочник 2446 полей), который копируется в каждый APK,
зависящий от MediaTek TV SDK. Это **не признак использования**.

---

## 10. Ограничения и риски

| Риск | Оценка |
|---|---|
| RPC не инициализируется из APK | средний — проверить пробой |
| `DexClassLoader` не загрузит классы (зависимости) | низкий — все классы в одном dex |
| Android 13 ограничивает `DexClassLoader` на system app | низкий — system app разрешено |
| Значение вне диапазона → `CFGR_INV_ARG` | низкий — уточнить через `getMinMax` |
| Эффект deblocking слабый/незаметный | средний — визуальная проверка |
| Конфликт с существующими настройками | низкий — отдельные config ID |

---

## 11. Порядок работ

1. **Проба (обязательно):** добавить в TvSettingsPlus одноразовый вызов при старте,
   записать результат в logcat. Собрать APK, установить, посмотреть лог.
2. **Если `rc == 0`:** добавить переключатель Deblocking в меню.
3. **Визуальная проверка:** YouTube 1080p, сравнить `0` и `1`.
4. **Если эффект есть:** добавить остальные функции по одной.
5. **Если `rc != 0`:** перейти к разделу 8.

---

## 12. Полезные пути

```
APK с классами:  /system_ext/priv-app/TvServices/TvServices.apk
HIDL-сервис:     vendor.mediatek.tv.mtkdmservice@1.0
JNI-библиотека:  /vendor/lib/libcom_mediatek_twoworlds_tv_jni.so
RPC-обёртка:     /vendor/lib/libmediatek_tv_rpcwrapper.so
Драйвер:         /dev/mik!video (только root)
```

### Проверка HIDL-сервиса

```bash
adb shell "getprop init.svc.tv-mtkdmservice-hal-1-0"   # running
```

### Проверка, что классы на месте

```bash
adb shell "unzip -l /system_ext/priv-app/TvServices/TvServices.apk | grep classes.dex"
```

---

## 13. Ссылки на документацию проекта

| Документ | Содержание |
|---|---|
| `docs/hardware/HIDDEN-PICTURE-FUNCTIONS-PLAN.md` | RPC-механизм, разбор байткода DMServer |
| `docs/hardware/REMAINING-FUNCTIONS-TO-TEST.md` | полный список непроверенных функций |
| `docs/apps/CODEX-TZ-PICTURE-SOUND-SWITCHES.md` раздел 2C | API MtkTvConfig, коды CFGR |
| `docs/hardware/HARDWARE-FEATURES-MAP.md` раздел 5C | функции без ключа Settings.Global |
