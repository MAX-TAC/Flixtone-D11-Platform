# ТЗ для Codex: добавить переключатели и ползунки картинки/звука в кастомное меню

Дата: 2026-12-01
Устройство: FlixTone D11, 8054 (`mt5873`/`mt9660`, 1LCD, Android 13)
Проверено: все ключи ниже опрошены на живом устройстве через `setConfigValue` → `return value`.

---

## 0. Как читать этот документ

- `return=0` — железо принимает настройку (проверено на живом проекторе 2026-12-01).
- `return=-1` — НЕ поддерживается этой моделью, контрол добавлять НЕ нужно.
- Все ключи читаются/пишутся через **`Settings.Global`** (`settings put global <key> <value>`).
- Запись в `Settings.Global` автоматически доходит до железа через `agent.tvmenusettingsservice`
  → `TV_MtkTvConfig.setConfigValue`. Применяется мгновенно (`isUpdate=3`).
- **Важно:** значения `-1` не использовать — это «не поддерживается».

---

## 1. Важное различие: ДВЕ разные группы настроек

Пользователь спрашивал, являются ли `dark_detail`, `local_contrast`, `sharpness`, `de_counter`
теми же настройками, что яркость/контраст/гамма. **Ответ: нет, это разные блоки обработки.**

### Группа A — базовые уровни (глобальные, влияют на весь сигнал)

| Параметр | Ключ | Диапазон | Тип | Проверка |
|---|---|---|---|---|
| Яркость | `picture_brightness` | 0…100 | слайдер | работает (значение 50) |
| Контраст | `picture_contrast` | 0…100 | слайдер | работает (значение 50) |
| Резкость | `picture_sharpness` | 0…100 | слайдер | работает (значение 12) |
| Гамма | `picture_gamma` | 0…3 | список | работает (значение 2) |

### Группа B — адаптивная видео-обработка (отдельные блоки, влияют локально)

| Параметр | Ключ | Диапазон | Тип | Проверка |
|---|---|---|---|---|
| Детализация теней | `tv_picture_video_dark_detail` | 0…3 (принимает и 5) | список/слайдер | return=0 ✅ |
| Локальный контраст | `tv_picture_video_local_contrast_control` | 0…3 | список | return=0 ✅ |
| Подавление контуров (de-contour) | `tv_picture_video_de_counter` | 0…1 | переключатель | return=0 ✅ |
| Адаптивная яркость (luma) | `tv_picture_video_adaptive_luma_control` | 0…3 | список | return=0 ✅ |
| AISR (усиление контуров) | `tv_picture_video_aisr` | 0…3 | список | return=0 ✅, эффект слабый |
| Precision Detail | `tv_picture_video_precision_detail` | 0…1 | переключатель | return=0 ✅ |
| MaxVivid | `tv_picture_video_maxvivid` | 0…1 | переключатель | return=0 ✅ |
| Live Tone | `tv_picture_video_live_tone` | 0…1 | переключатель | return=0 ✅ |
| Flesh Tone | `tv_picture_video_flesh_tone` | 0…1 | переключатель | return=0 ✅ |
| DNR (шумодав) | `tv_picture_advance_video_dnr` | 0…3 | список | return=0 ✅ |
| MPEG NR | `tv_picture_advance_video_mpeg_nr` | 0…3 | список | return=0 ✅ |
| MEMC (генерация кадров) | `tv_picture_advance_video_mjc_effect` | 0…3 | список | return=0 ✅, эффект заметен |
| MEMC demo (split) | `tv_picture_video_mjc_demo_partition` | 0…100? | список | доставляется, split-screen не появлялся — требует проверки значений 25/50/75 |

### НЕ поддерживается — контролы НЕ добавлять

| Параметр | Ключ | Ответ |
|---|---|---|
| 4K UHD Upscaling | `tv_picture_video_4k_uhd_upscaling` | **-1** ❌ |
| Noise Reduction (общий) | `tv_picture_video_noise_reduction` | **-1** ❌ |
| Speaker L/R swap | `sound_speaker_lr_swap` | **-1** ❌ |

---

## 2. Звук — что добавлять

Все ниже проверены, `return=0`.

### 2.1 Группа «Улучшение звука» (переключатели)

| Название в UI | Ключ | Тип |
|---|---|---|
| Dolby Atmos | `sound_advanced_dolby_atmos` | переключатель |
| Dolby Audio Processing | `sound_advanced_dolby_ap` | переключатель |
| Виртуальное окружение | `sound_advanced_surround_virtualizer` | переключатель |
| Выравнивание громкости | `sound_advanced_volume_leveler` | переключатель |
| Усиление диалогов | `sound_advanced_dialogue_enhancer` | переключатель |
| DTS Studio Sound | `sound_dts_studio_enable` | переключатель |
| DTS TruSurround | `sound_dts_trusurroundx` | переключатель |
| DTS TruVolume HD | `sound_dts_truvolumehd` | переключатель |
| DTS Dialog Clarity | `sound_dts_dialogClarity` | список 0…3 |
| DBX | `sound_dbx_enable` | переключатель |
| Усиление баса | `sound_bass_enhancement` | переключатель |
| Sonic Emotion | `sound_sonic_emotion` | переключатель |
| Absolute 3D Sound | `sound_absolute_3d_sound` | переключатель |
| Автогромкость | `sound_auto_volume_control` | переключатель |

### 2.2 Группа «Баланс и тембр» (слайдеры)

| Название | Ключ | Диапазон |
|---|---|---|
| Баланс L/R | `sound_balance` | −50…+50 (0 = центр) |
| Басы | `sound_bass` | 0…10 |
| Высокие | `sound_treble` | 0…10 |

### 2.3 Задержки (уже частично есть)

| Название | Ключ | Диапазон |
|---|---|---|
| Задержка динамиков | `sound_speaker_delay` | мс |
| Задержка SPDIF | `sound_spdif_delay` | мс |

---

## 2A. Цветовые тюнеры — полный список (28 параметров)

`tv_picture_color_tune_enable = 1` (включено). Это **поканальная цветокоррекция по 7 секторам**
плюс калибровка баланса белого. В текущем меню этого нет — только общая цветовая температура.

### 2A.1 По 7 цветам: тон, насыщенность, яркость (21 параметр)

Диапазон всех: **0…100**, по умолчанию 50.

| Сектор | Тон (hue) | Насыщенность | Яркость |
|---|---|---|---|
| Красный | `tv_picture_color_tune_hue_red` | `tv_picture_color_tune_saturation_red` | `tv_picture_color_tune_brightness_red` |
| Зелёный | `..._hue_green` | `..._saturation_green` | `..._brightness_green` |
| Синий | `..._hue_blue` | `..._saturation_blue` | `..._brightness_blue` |
| Голубой (cyan) | `..._hue_cvan` | `..._saturation_cvan` | `..._brightness_cvan` |
| Пурпурный | `..._hue_megenta` | `..._saturation_megenta` | `..._brightness_megenta` |
| Жёлтый | `..._hue_yellow` | `..._saturation_yellow` | `..._brightness_yellow` |
| Телесный | `..._hue_flesh_tone` | `..._saturation_flesh_tone` | `..._brightness_flesh_tone` |

> Внимание: вендор пишет `cvan` (вместо cyan) и `megenta` (вместо magenta) — это **имена ключей**,
> их нельзя «исправлять».

### 2A.2 Баланс белого: gain и offset (6 параметров)

| Параметр | Ключ | Диапазон | По умолчанию |
|---|---|---|---|
| Усиление красного | `tv_picture_color_tune_gain_red` | 0…100 | 50 |
| Усиление зелёного | `tv_picture_color_tune_gain_green` | 0…100 | 50 |
| Усиление синего | `tv_picture_color_tune_gain_blue` | 0…100 | 50 |
| Смещение красного | `tv_picture_color_tune_offset_red` | 0…100 | 50 |
| Смещение зелёного | `tv_picture_color_tune_offset_green` | 0…100 | 50 |
| Смещение синего | `tv_picture_color_tune_offset_blue` | 0…100 | 50 |

### 2A.3 Что это даёт

- **Тон по секторам** — можно сдвинуть конкретный цвет (например, сделать кожу теплее, не трогая всё).
- **Насыщенность по секторам** — приглушить перенасыщенный красный, усилить зелёный.
- **Яркость по секторам** — вытянуть тёмные оттенки конкретного цвета.
- **Gain/offset** — классическая калибровка баланса белого (как в мониторах).

### 2A.4 Где разместить

Новая группа **«Цветокоррекция»** на странице «Изображение», после «Цвет и баланс белого»:

```
Цветокоррекция
  Включить                      → переключатель (color_tune_enable)
  Красный: тон                  → слайдер 0..100
  Красный: насыщенность         → слайдер 0..100
  Красный: яркость              → слайдер 0..100
  ... (то же для зелёного, синего, голубого, пурпурного, жёлтого, телесного)
  Усиление R / G / B            → 3 слайдера
  Смещение R / G / B            → 3 слайдера
```

Итого 28 контролов — много, поэтому лучше **вложенным экраном** «Цветокоррекция», а не одной простынёй.

---

## 2B. Дополнительные функции картинки (проверены 2026-12-01)

| Функция | Ключ | Ответ | Что делает |
|---|---|---|---|
| Auto Color | `tv_picture_video_auto_color` | ✅ 0 | Автоматическая подстройка цвета |
| **APO** (Automatic Playback Optimization) | `tv_picture_video_automatic_playback_optimization` | ✅ 0 | Авто-оптимизация под тип контента |
| Blue Stretch | `tv_picture_video_blue_stretch` | ✅ 0 | Растяжение синего канала |
| Color Space | `tv_picture_video_color_space` | ✅ 0 | Выбор цветового пространства |
| IMAX Auto Detect | `tv_picture_video_imax_auto_detect` | ✅ 0 | Автоопределение IMAX-контента |
| Light Sense | `tv_picture_video_light_sense` | ✅ 0 | Датчик освещённости |
| Low Blue Light | `tv_picture_video_low_bluelight` | ✅ 0 | Защита глаз (меньше синего) |
| PC Mode | `tv_picture_video_pc_mode` | ✅ 0 | Режим подключения к ПК |
| HDMI RGB Range | `tv_picture_video_hdmi_rgb_range` | ✅ 0 | Full/Limited RGB для HDMI |
| Film Mode (DI) | `tv_picture_video_di_film_mode` | ✅ 0 | Обработка плёночного материала (24p) |
| **Local Dimming** | `tv_picture_video_local_dimming` | ❌ **-1** | Не поддерживается (1LCD) |
| DLG Mode | `tv_picture_video_dlg_mode` | ⬜ нет вызова | Не слушается OEM-сервисом |

### Дополнительно: функции в APK, но БЕЗ ключа `tv_picture_*`

Эти config ID существуют в `com.trd.framework`, но OEM не создал для них `Settings.Global`-ключ,
поэтому **через `settings put` их не активировать** (проверено: прямая запись `g_video__*` игнорируется):

```
g_video__vid_deblocking            — устранение блочности (важно для YouTube 1080p!)
g_video__vid_di_edge               — деинтерлейсинг: кромки
g_video__vid_di_ma                 — деинтерлейсинг: motion adaptive
g_video__vid_xvycc                 — расширенный цветовой охват xvYCC
g_video__vid_wgc                   — Wide Gamut Control
g_video__vid_gamut_mapping_mode    — маппинг охвата
g_video__vid_dynamic_range_expansion — расширение динамического диапазона
g_video__vid_vibrant_color         — насыщенный цвет
g_video__vid_black_stretch         — растяжение чёрного
g_video__vid_white_stretch         — растяжение белого
g_video__vid_luma                  — управление яркостью (luma)
g_video__vid_black_bar_detect      — детект чёрных полос
g_fusion_picture__auto_picture     — авто-режим картинки
g_fusion_picture__dynamic_contrast — динамический контраст
g_fusion_picture__mpeg_art_reduction — устранение MPEG-артефактов
g_fusion_picture__noise_reduction  — шумоподавление (fusion-путь)
g_fusion_picture__macro_dimming    — макро-димминг
g_fusion_picture__film_mode        — плёночный режим (fusion-путь)
```

**Как их активировать:** только прямым вызовом `MtkTvConfig.setConfigValue(cfgId, value)`
из системного приложения (uid 1000). `MtkTvConfig` — MediaTek TW SDK, лежит в
`/system/framework/` или в пакете `com.mediatek.tv.service`, не в публичном `framework.jar`.
Это отдельная задача — требует проверки доступности класса из нашего APK.

---

## 2C. Скрытые функции через MtkTvConfig (проверено 2026-12-01)

> **Уточнение независимой проверки:** [полный разбор](../hardware/DV-AND-HIDDEN-FEATURES-8054-REVIEW.md). Конструктор не принимает Context, в проверенной JNI-цепочке используется HIDL IMtkTvApiConfig/default. Отсутствие Context не установлено как причина -1. Settings2.40 уже содержит определения SDK в classes16.dex; первым проверять его загрузчик, не создавать второй DexClassLoader. Проверка записи из APK ещё NOT_RUN.

### Что найдено

Класс `com.mediatek.twoworlds.tv.MtkTvConfig` **физически лежит внутри APK**
`/system_ext/priv-app/TvServices/TvServices.apk` (и `com.trd.framework.apk`), а не в `framework.jar`.

API (проверено рефлексией на живом устройстве):
```java
MtkTvConfig cfg = MtkTvConfig.getInstance();          // static
int r = cfg.setConfigValue(String cfgId, int value);   // cfgId — СТРОКА
int v = cfg.getConfigValue(String cfgId);
int packed = cfg.getMinMaxConfigValue(String cfgId); // min/max упакованы в signed16-половины
int en = cfg.isConfigEnabled(String cfgId);
```

Config ID в `com.mediatek.twoworlds.tv.common.MtkTvConfigType` — строки. В независимо проверенном exact8054 SDK у TypeBase **1103String+1389int**, всего2492поля; приведённое ранее число2446 требует идентификации runtime-копии класса. Примеры ID:
```
CFG_VIDEO_VID_DEBLOCKING        = "g_video__vid_deblocking"
CFG_VIDEO_DE_CONTOUR            = "g_video__vid_de_contour"
CFG_VIDEO_VID_DI_EDGE           = "g_video__vid_di_edge"
CFG_VIDEO_VID_DI_MA             = "g_video__vid_di_ma"
CFG_VIDEO_VID_GAMUT_MAPPING_MODE = "g_video__vid_gamut_mapping_mode"
CFG_VIDEO_VID_XVYCC             = "g_video__vid_xvycc"
CFG_VIDEO_VIBRANT_COLOR         = "g_video__vid_vibrant_color"
```

### Коды результата `setConfigValue`

| Код | Константа | Значение |
|---|---|---|
| 0 | `CFGR_OK` | успех |
| -1 | `CFGR_CANT_INIT` | **не удалось инициализироваться** (наш случай в app_process) |
| -2 | `CFGR_NOT_INIT` | не инициализирован |
| -3 | `CFGR_INV_ARG` | неверный аргумент |
| -4 | `CFGR_NOT_SUPPORT` | не поддерживается |
| -5 | `CFGR_REC_NOT_FOUND` | запись не найдена |

### Проверка в app_process дала `CFGR_CANT_INIT`

```
cfg CFG_VIDEO_VID_DEBLOCKING = g_video__vid_deblocking
getInstance() -> MtkTvConfig@...
setConfigValue("g_video__vid_deblocking", 1) -> -1   (CFGR_CANT_INIT)
getConfigValue("g_video__vid_deblocking") -> 1       (readback; применение setter не доказано)
```

**Причина пока не локализована.** В exact8054 setter обращается через JNI к
`a_mtktvapi_config_set_value` → `getMtkTvApiConfigService` → HIDLdefault.
Недоступный service pointer действительно может дать -1; такой же код может
вернуть сервер. В просмотренной цепочке нет `dtvComRpcInit`. Отсутствие Context,
ABI/namespace, UID/SELinux и другая копия SDK — проверяемые условия, а не готовый диагноз.

### Что это значит для реализации

Наш APK `TvSettingsPlus` (system UID) — кандидат для отдельной проверки;
его UID не гарантирует поддержку конкретного config ID или доступность сервиса.

**План реализации в моде:**
1. Прочитать состояние из APK через `context.getClassLoader()`; проверить реальный native route, ABI и происхождение SDK.
2. Использовать [диагностический helper без setter](../../tools/diagnostics/MtkTvConfigReadOnlyProbe.java), отдельный private процесс и внешнее ограничение времени. Не вызывать неизвестные init-функции.
3. После согласования одной аппаратной пробы записать только проверенный ключ/диапазон/контекст; сохранить исходное значение и путь возврата.
4. `0` означает принятие вызова, не подтверждённый эффект. Emulator-wrapper тоже может вернуть0 без native setter. Проверять readback, JNI/HIDL-лог, эффект и возврат отдельно; не добавлять фиктивные контролы.

### Функции-кандидаты (config ID есть в SDK, применение ещё не подтверждено)

| Функция | Config ID | Что даёт |
|---|---|---|
| **Deblocking** | `g_video__vid_deblocking` | устранение блочности — главный артефакт YouTube 1080p |
| **MPEG Art Reduction** | `g_fusion_picture__mpeg_art_reduction` | устранение MPEG-артефактов |
| De-Contour | `g_video__vid_de_contour` | (уже есть `tv_picture_video_de_counter`) |
| DI Edge | `g_video__vid_di_edge` | деинтерлейсинг: кромки |
| DI MA | `g_video__vid_di_ma` | деинтерлейсинг: motion adaptive |
| Gamut Mapping | `g_video__vid_gamut_mapping_mode` | маппинг охвата |
| xvYCC | `g_video__vid_xvycc` | расширенный цветовой охват |
| Vibrant Color | `g_video__vid_vibrant_color` | насыщенный цвет |
| Dynamic Range Expansion | `g_video__vid_dynamic_range_expansion` | расширение диапазона |

### Требование к Codex

Добавить в мод **экспериментальную группу «Скрытые функции»** с этими переключателями,
но **обязательно с проверкой кода результата** и понятным статусом:
- «вызов принят» — при `setConfigValue=0` и подтверждённом native route; аппаратный эффект проверяется отдельно
- ⚠️ «недоступно» — если `CANT_INIT`/`NOT_SUPPORT`

Не добавлять, пока не подтверждено, что вызов из APK возвращает `0`.

---

## 3. Куда разместить в меню

### Страница «Изображение»

Существующие группы: «Обработка изображения», «Цвет и баланс белого», «Видеопоток (не влияет на Android)».

Добавить в **«Обработка изображения»**:

```
Обработка изображения
  MEMC                          → переход (уже есть)
  HDR                           → переключатель (уже есть)
  Живой тон (Live Tone)         → переключатель (уже есть)
  AISR                          → СПИСОК 0..3 (сейчас переключатель!)  ← ИЗМЕНИТЬ
  Precision Detail              → переключатель                        ← ДОБАВИТЬ
  Детализация теней             → СПИСОК 0..3                          ← ДОБАВИТЬ
  Локальный контраст            → СПИСОК 0..3                          ← ДОБАВИТЬ
  Подавление контуров           → переключатель                        ← ДОБАВИТЬ
  MaxVivid                      → переключатель                        ← ДОБАВИТЬ
  Шумоподавление (DNR)          → СПИСОК 0..3                          ← ДОБАВИТЬ
  Шумоподавление MPEG           → СПИСОК 0..3                          ← ДОБАВИТЬ
```

В группу **«Видеопоток»** (или отдельную «Базовые»):

```
  Яркость                       → слайдер 0..100 (picture_brightness)
  Контраст                      → слайдер 0..100 (picture_contrast)
  Резкость                      → слайдер 0..100 (picture_sharpness)
  Гамма                         → список 0..3     (picture_gamma)
```

### Страница «Звук»

Добавить группу **«Улучшение звука»** (после «Обработка звука»):

```
Улучшение звука
  Dolby Atmos                   → переключатель
  Dolby Audio Processing        → переключатель
  Виртуальное окружение         → переключатель
  Выравнивание громкости        → переключатель
  Усиление диалогов             → переключатель
  DTS Studio Sound              → переключатель
  DTS TruSurround               → переключатель
  DTS TruVolume HD              → переключатель
  DTS Dialog Clarity            → СПИСОК 0..3
  DBX                           → переключатель
  Усиление баса                 → переключатель
  Sonic Emotion                 → переключатель
  Absolute 3D Sound             → переключатель
```

И группу **«Баланс и тембр»**:

```
Баланс и тембр
  Баланс                        → слайдер −50..+50
  Басы                          → слайдер 0..10
  Высокие                       → слайдер 0..10
```

---

## 4. Требования к реализации

1. **Только `Settings.Global`** — не создавать новых SharedPreferences. Все ключи уже существуют
   и слушаются OEM-сервисом `agent.tvmenusettingsservice`, который применяет их мгновенно.
2. **Не добавлять контролы для `return=-1`** (см. раздел 1).
3. **AISR — изменить с переключателя на список 0…3**, потому что это уровень, а не вкл/выкл.
4. **MEMC (`mjc_effect`) — список 0…3**, уже встречается как «Игровой режим»; проверить, не дублируется.
5. Все подписи — на русском, как в существующем меню.
6. Порядок — как в разделах 3.1/3.2, чтобы логика была: базовые → адаптивные → шум/детали.
7. **Не трогать** `g_video__*` напрямую — только через `Settings.Global`-ключи (`tv_picture_*`),
   иначе OEM-сервис не применит.

---

## 5. Что подтверждено на устройстве (доказательства)

```
2026-12-01 00:34  TV_MtkTvConfig: setConfigValue cfgId=g_video__vid_dark_detail, value=1,
                  Leave setConfigValue, return value = 0
2026-12-01 00:21  TV_MtkTvConfig: setConfigValue cfgId=g_video__vid_aisr, value=3,
                  Leave setConfigValue, return value = 0
2026-12-01 00:21  TV_MtkTvConfig: setConfigValue cfgId=g_fusion_picture__4k_uhd_upscaling, value=1,
                  Leave setConfigValue, return value = -1        ← не поддерживается
```

Полная карта: `docs/hardware/HARDWARE-FEATURES-MAP.md`.

---

## 6. Ограничения, которые важно знать

- **Настоящего 4K-апскейлера нет** — `4k_uhd_upscaling` возвращает `-1`. Не обещать в UI «4K».
- AISR даёт только лёгкое усиление контуров (проверено визуально).
- Скриншот (`screencap`) не показывает эффект STR/AISR — он снимает кадр до обработки `imgdisp`.
- `sound_speaker_lr_swap` — `-1`, контрол не добавлять.
