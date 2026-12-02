# Скрытые функции картинки 8054: план проверки (Deblocking и др.)

Дата: 2026-12-02
Статус: исследование по APK/дексу завершено, живая проверка отложена до включения проектора

---

## 1. Что установлено по коду

### 1.1 MtkTvConfig требует RPC-инициализации

Цепочка вызовов (из `com.mediatek.tv.service`, dex-дамп):

```
DMServer.dtvComRpcInit()          // строка "dtvComRpcInit start"
  → new DMServer$2(...).start()   // поток
  → IMtkDmCommon.mtk_hidl_rpc_init()   // HIDL: vendor.mediatek.tv.mtkdmservice@1.0
  → vold_do_cb("DTV_START", null, null)
  → while(true) Thread.sleep(6000000)
```

**Ключевой вызов — `IMtkDmCommon.mtk_hidl_rpc_init()`.**

HIDL-сервис работает: `init.svc.tv-mtkdmservice-hal-1-0 = running` (pid 558 на момент проверки).

Без этого вызова `MtkTvConfig.setConfigValue()` возвращает `-1 = CFGR_CANT_INIT`.

### 1.2 Коды результата

| Код | Константа | Значение |
|---|---|---|
| 0 | `CFGR_OK` | успех |
| -1 | `CFGR_CANT_INIT` | не удалось инициализироваться (RPC не поднят) |
| -2 | `CFGR_NOT_INIT` | не инициализирован |
| -3 | `CFGR_INV_ARG` | неверный аргумент |
| -4 | `CFGR_NOT_SUPPORT` | не поддерживается |
| -5 | `CFGR_REC_NOT_FOUND` | запись не найдена |
| 1 | `CFGR_NO_ACTION` | без действия |

### 1.3 Где искать HIDL-класс

`IMtkDmCommon` **не определён** в dex TvServices (только ссылка). Класс должен быть в HIDL-jar:

```
/vendor/framework/vendor.mediatek.tv.mtkdmservice@1.0-java.jar
```

Проверить при включённом проекторе:
```bash
adb shell "su 0 ls -la /vendor/framework/ | grep -i mtkdm"
adb shell "su 0 ls /system_ext/framework/ | grep -i mtkdm"
```

### 1.4 Deblocking не выведен в OEM-приложение

Поиск по `deblock`, `mpeg_art`, `art_reduction`:
- `com.trd.framework` — 1 вхождение (только константа)
- `com.mediatek.tv.service` — 1 вхождение (константа)
- `com.coolux.source` — **0 вхождений**

**Пояснение по «11 APK»:** строка `g_video__vid_deblocking` найдена в 11 APK
(`com.android.tv.settings`, `com.trd.framework`, `com.mediatek.tv.service`,
`mediatek.factorymenu.ui` и др.). **Но это не признак использования функции:**
константа определена в классе-справочнике
`Lcom/mediatek/twoworlds/tv/common/MtkTvConfigTypeBase;` (2446 полей), который
попадает в dex каждого приложения, зависящего от MediaTek TV SDK.

**Вывод:** deblocking **не используется ни в одном UI**. Доступен только через
`MtkTvConfig.setConfigValue("g_video__vid_deblocking", N)`.

### 1.5 Уточнение по MtkTvAipq — НЕ новая функция

В `com.mediatek.tv.service` есть классы:

```
Lcom/mediatek/twoworlds/aipq/MtkTvAipq;
Lcom/mediatek/twoworlds/aipq/MtkTvAipqBase;
Lcom/mediatek/twoworlds/aipq/clientwrapper/MtkTvAipqProxy;
```

**НО это не отдельная AI-обработка.** Проверка документации показала:

```
research/apk-inventory/settings_keys_map.csv:
"PICTURE_MODE_AI_PQ","autofocus;tvservice;tvsetsplus","3"
"picture_mode_aipq","tvsetsplus","1"
"picture_mode_aipq_ref_entries","tvsetsplus","16"
```

`MtkTvAipq` — это реализация **уже исследованного пресета** `AI_PQ` из `picture_mode`.
Он не добавляет новой AI-обработки: при включении OEM-режима AI PQ читается только
`g_video__vid_aisr` (см. `HARDWARE-FEATURES-MAP.md` раздел 5A–5B).

**Тема AI закрыта ранее и повторно не открывается.** Никакой новой функции за `MtkTvAipq` нет.

---

## 2. Инструмент для проверки

Собран `HiddenCfg.java` (dex) — выполняет три шага:

1. Пытается вызвать `IMtkDmCommon.getService().mtk_hidl_rpc_init()`
2. Читает строковый config ID из `MtkTvConfigType`
3. Вызывает `MtkTvConfig.setConfigValue(cfgId, value)` и печатает код результата

### Запуск (когда проектор включён)

```bash
adb push tvservice.dex /data/local/tmp/
adb push hidden.dex /data/local/tmp/
adb shell "su 0 sh -c 'CLASSPATH=/data/local/tmp/tvservice.dex:/data/local/tmp/hidden.dex:/vendor/framework/vendor.mediatek.tv.mtkdmservice@1.0-java.jar app_process /system/bin HiddenCfg CFG_VIDEO_VID_DEBLOCKING 1'"
```

### Что считаем успехом

```
RESULT: OK (CFGR_OK)
```
и `getConfigValue` возвращает `1`.

### Что считаем отказом

```
RESULT: NOT APPLIED CFGR_CANT_INIT
```
— значит RPC не поднялся, нужен другой путь (вызов из APK с Context).

---

## 3. Функции для проверки

| Функция | Config ID | Ожидаемый эффект |
|---|---|---|
| **Deblocking** | `g_video__vid_deblocking` | устранение блочности на сжатом видео |
| **MPEG Art Reduction** | `g_fusion_picture__mpeg_art_reduction` | устранение MPEG-артефактов |
| DI Edge | `g_video__vid_di_edge` | деинтерлейсинг: кромки |
| DI MA | `g_video__vid_di_ma` | деинтерлейсинг: motion adaptive |
| Gamut Mapping | `g_video__vid_gamut_mapping_mode` | маппинг цветового охвата |
| xvYCC | `g_video__vid_xvycc` | расширенный цветовой охват |
| Vibrant Color | `g_video__vid_vibrant_color` | насыщенность |
| DRE | `g_video__vid_dynamic_range_expansion` | расширение динамического диапазона |

### Порядок проверки

1. `CFG_VIDEO_VID_DEBLOCKING` = 1 → код `0`?
2. Если да — визуальная проверка на YouTube 1080p (сравнить с `0`)
3. Затем MPEG Art Reduction
4. Затем остальные

### Важно про диапазоны

Перед установкой значений смотреть `getMinMaxConfigValue(cfgId)` — оно возвращает
упакованный min/max. Не ставить наугад.

---

## 4. Что НЕ проверено и требует проектора

- Существует ли `/vendor/framework/vendor.mediatek.tv.mtkdmservice@1.0-java.jar`
- Загружается ли `IMtkDmCommon` из app_process
- Поднимается ли RPC от root
- Возвращает ли `setConfigValue` код `0`
- Реальный визуальный эффект Deblocking

---

## 5. Если RPC из app_process не поднимется

Варианты:

1. **Вызов из APK** (uid system, с Context) — `DexClassLoader` + `MtkTvConfig`.
2. **Через DMServer** — запустить его как сервис в нашем процессе (сложно).
3. **Через OEM-приложение** — если в KuSource есть точка входа для config (не нашли).
4. **Через `/dev/mik!video` ioctl** — как Codex делал для DV, но для deblocking нужен
   другой ioctl, неизвестный.

---

## 6. Связанные документы

| Документ | Содержание |
|---|---|
| `docs/apps/CODEX-TZ-PICTURE-SOUND-SWITCHES.md` раздел 2C | API MtkTvConfig, коды, список функций |
| `docs/hardware/HARDWARE-FEATURES-MAP.md` раздел 5C | функции без ключа Settings.Global |
| `docs/hardware/DV-ROOT-CAUSE.md` | DV закрыт (нет модуля ядра) |
