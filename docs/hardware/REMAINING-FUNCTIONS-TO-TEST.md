# Что осталось проверить из доступных функций 8054

Дата: 2026-12-02
Источник: полный разбор классов констант `MtkTvConfigTypeBase` / `MtkTvConfigType`
из `TvServices.apk` (classes16.dex, 1721 строковая константа, из них 98 видео).

---

## 1. Закрыто окончательно (проверено, дальше не двигаемся)

| Функция | Причина закрытия | Доказательство |
|---|---|---|
| **Dolby Vision** | Нет модуля ядра `kdrv_dolby_vision.ko` | проба драйвера: `supported_profiles=0`; 0 вхождений в super.img |
| **4K UI** | Жёсткий лимит SF 1920×1080 в нативном коде + erofs ro + verity | `wm size` игнорируется |
| **4K UHD Upscaling** | `CFGR_NOT_SUPPORT` (-4) | `setConfigValue` вернул -1/-4 |
| **AI-функции (общие)** | Работает только AI-коррекция проекции + слабый AISR | полный поиск по 4 APK |
| **AI PQ** | Это пресет `picture_mode`, внутри только AISR | `HARDWARE-FEATURES-MAP.md` 5A–5B |
| **Light Sense** | Нет датчика освещённости | `dumpsys sensorservice` — только акселерометр/гироскоп |
| **Local Dimming** | 1LCD, одна лампа | `return=-1` |
| **Noise Reduction (общий)** | `return=-1` | не поддерживается |
| **Speakers L/R swap** | `return=-1` | не поддерживается |
| **3D** | Нет 3D-панели | 12 конфигов есть, но физически неприменимы |
| **Dolby (все, кроме декодера)** | Нет модуля + `DOLBY.bin` заглушка (0x01) | DV-ROOT-CAUSE.md |

---

## 2. Осталось проверить: через `MtkTvConfig` (нужен RPC, план на вечер)

Все эти функции **не имеют** ключа `tv_*` в `Settings.Global`, поэтому недоступны через
`settings put`. Только прямой вызов `MtkTvConfig.setConfigValue(cfgId, value)`.

### Приоритет 1 — могут дать реальный эффект на картинку

| Функция | Config ID | Что даёт |
|---|---|---|
| **Deblocking** | `g_video__vid_deblocking` | устранение блочности (YouTube 1080p) |
| **MPEG Art Reduction** | `g_fusion_picture__mpeg_art_reduction` | устранение MPEG-артефактов |
| **Super Resolution** | `g_video__vid_super_resolution` | **отдельно от AISR!** возможный настоящий апскейл |
| **Dynamic Range Expansion** | `g_video__vid_dynamic_range_expansion` | расширение динамического диапазона |
| **Gamut Mapping Mode** | `g_video__vid_gamut_mapping_mode` | маппинг цветового охвата |
| **Vibrant Color** | `g_video__vid_vibrant_color` | насыщенность |

### Приоритет 2 — тонкая настройка цвета

| Функция | Config ID | Что даёт |
|---|---|---|
| **PQ White Balance Correction** | `g_fusion_picture__pq_wb_cor_enable` + `_red/_green/_blue/_gain/_gain_type` | **новая находка** — калибровка белого (5 параметров) |
| Black Stretch | `g_video__vid_black_stretch` | растяжение чёрного |
| White Stretch | `g_video__vid_white_stretch` | растяжение белого |
| xvYCC | `g_video__vid_xvycc` | расширенный цветовой охват |
| WGC | `g_video__vid_wgc` | Wide Gamut Control |
| Tint | `g_fusion_picture__tint` | оттенок |
| Color | `g_fusion_picture__color` | общая насыщенность (fusion-путь) |
| Dynamic Contrast | `g_fusion_picture__dynamic_contrast` | динамический контраст |

### Приоритет 3 — режимы и обработка

| Функция | Config ID | Что даёт |
|---|---|---|
| Screen Mode | `g_video__screen_mode` | режим экрана |
| MJC Mode | `g_video__vid_mjc_mode` | режим MEMC |
| MJC Func | `g_video__vid_mjc_func` | функция MEMC |
| DI Edge | `g_video__vid_di_edge` | деинтерлейсинг: кромки |
| DI MA | `g_video__vid_di_ma` | деинтерлейсинг: motion adaptive |
| VRR Switch | `g_video__vid_vrr_switch` | переменная частота |
| HDR Game Mode | `g_video__vid_hdr_game_mode_switch` | игровой HDR |
| Game Mode with MEMC | `g_video__vid_game_mode_with_memc_switch` | игра + MEMC |
| Macro Dimming | `g_fusion_picture__macro_dimming` | макро-димминг |
| Auto Picture | `g_fusion_picture__auto_picture` | авто-режим картинки |
| Film Mode (fusion) | `g_fusion_picture__film_mode` | плёночный режим |
| Black Bar Detect | `g_video__vid_black_bar_detect` | детект чёрных полос |
| PQ Demo | `g_video__vid_pq_demo` | демо-режим PQ |
| REC Quality | `g_video__vid_rec_quality` | качество записи (?) |

### Приоритет 4 — калибровка

| Функция | Config ID |
|---|---|
| CLR Gain R/G/B | `g_video__clr_gain_r/g/b` |
| CLR Offset R/G/B | `g_video__clr_offset_r/g/b` |
| CLR Temp | `g_video__clr_temp` |

---

## 3. Осталось проверить: через `Settings.Global` (без RPC, можно сейчас)

| Функция | Ключ | Что проверить |
|---|---|---|
| **Цветокоррекция** | `tv_picture_color_tune_*` (28 параметров) | визуальный эффект, диапазоны, артефакты |
| **Режимы изображения** | `picture_mode` 0…20 | сравнить пресеты, выбрать лучший |
| **Адаптивная яркость** | `tv_picture_video_adaptive_luma_control` | не проверено визуально |
| **DI Film Mode** | `tv_picture_video_di_film_mode` | эффект на 24p |
| **Все остальные `tv_picture_video_*`** | 54 ключа | по одному, визуально |

**Важно:** большинство `tv_picture_video_*` проверены только на «принимается» (`return=0`),
но **визуальный эффект не оценён**. Реально проверены: AISR, dark_detail, local_contrast,
de_counter, precision_detail, maxvivid, live_tone, dnr, mpeg_nr, de_counter.

Не проверены визуально: `adaptive_luma_control`, `di_film_mode`, `blue_stretch`,
`auto_color`, `apo`, `flesh_tone`, `low_bluelight`, `imax_auto_detect`, `hdr`.

---

## 4. Осталось проверить: аппаратное (без MtkTvConfig)

| Функция | Как проверить |
|---|---|
| **HDMI-вход** | сравнить обработку картинки с Android-видео |
| **Температуры LED/LCD** | через OEM SDK `TrdSystemManager.getTemperatureCtrl()` |
| **ToF** | работает ли на 8054 (автофокус/обход препятствий) |
| **Скорость вентилятора** | `getFanSpeed()` — только чтение |
| **Автофокус/трапеция** | уже работают, проверить крайние случаи |

---

## 5. Что недоступно физически

| Функция | Причина |
|---|---|
| 3D (12 конфигов) | нет 3D-панели |
| Local/Global Dimming | 1LCD, одна лампа |
| Light Sense | нет датчика |
| Dolby Vision/Atmos | нет модуля, данные-заглушки |
| 4K UI | лимит SF + verity |

---

## 6. Порядок проверки

1. **Вечером:** проверить RPC (`HiddenCfg` dex) — работает ли `MtkTvConfig` из root.
2. Если работает — по порядку:
   - Deblocking → визуальная оценка на YouTube 1080p
   - Super Resolution → возможно, настоящий апскейл
   - MPEG Art Reduction
   - Dynamic Range Expansion, Gamut Mapping, Vibrant Color
   - PQ White Balance Correction
3. Параллельно (через Settings, без RPC):
   - Цветокоррекция (28 параметров)
   - Режимы изображения
   - Оставшиеся `tv_picture_video_*`

---

## 7. Инструменты

| Файл | Назначение |
|---|---|
| `_tmp_codeclist/HiddenCfg.java` → `hidden.dex` | вызов MtkTvConfig с RPC init |
| `_tmp_codeclist/tvservice.dex` | dex из TvServices.apk (классы MtkTvConfig) |
| `_diag/all_video_cfgs.txt` | все 98 CFG_VIDEO_* |
| `_diag/fusion_picture_cfgs.txt` | все 53 g_fusion_picture__* |
| `_diag/fusion_sound_cfgs.txt` | все 26 g_fusion_sound__* |
