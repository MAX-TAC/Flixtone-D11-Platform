# Карта аппаратных функций проектора 8054

Дата: 2026-12-01
Устройство: FlixTone D11, 8054 (`ro.rjpj.machine.id=8054`), SoC `mt5873`/`mt9660`, 1LCD, Android 13, `userdebug`, SELinux Permissive

Легенда:
- ✅ **поддерживается** — железо ответило `return=0` на запись
- ❌ **не поддерживается** — `return=-1`
- 🟡 **принимается, но эффект не подтверждён** визуально/на слух
- ⬜ **не проверено**

Метод проверки: `settings put global <ключ> <значение>` → лог `TV_MtkTvConfig: Leave setConfigValue, return value = N`.

---

## 1. Дисплей

| Параметр | Значение | Статус |
|---|---|---|
| Физическая панель | 3840×2160 (4K) | ✅ подтверждено `wm size` |
| Рабочее разрешение Android | 1920×1080 (override) | ✅ `Override size: 1920x1080` |
| Потолок SurfaceFlinger | `max_graphics_width=1920`, `max_graphics_height=1080` | ❌ прошит в нативном коде SF, не в build.prop |
| Режимы панели | 3840×2160 @ 50 и 60 Hz | ✅ `dumpsys SurfaceFlinger` |
| HDR-типы | `[2, 3]` (HDR10, HLG) | ✅ `HdrCapabilities` |
| ALLM | поддержан | ✅ `allmSupported true` |
| Локальный димминг | нет (1LCD, одна лампа) | ✅ по конструкции |

### Попытки включить 4K UI

| Способ | Результат |
|---|---|
| `wm size reset` | ❌ override не снимается |
| `wm size 3840x2160` | ❌ игнорируется |
| `setprop vendor.mstar.desk-display-mode 1` | ❌ не влияет |
| `setprop vendor.mstar.4k2k.2k1k.coexist 1` | 🟡 принимается, но применяется только при старте `mmdisp`; без перезагрузки эффекта нет |
| Правка `/vendor/build.prop` | ❌ раздел erofs ro, `dm-verity=ENFORCING` |

**Вывод:** 4K UI возможен только пересборкой раздела + отключением verity. Подробности — `DISPLAY-4K-AND-UPSCALING.md`.

---

## 2. Обработка изображения (PQ)

### 2.1 Базовые уровни

| Параметр | Ключ | Диапазон | Статус | Текущее |
|---|---|---|---|---|
| Яркость | `picture_brightness` | 0…100 | ✅ | 50 |
| Контраст | `picture_contrast` | 0…100 | ✅ | 50 |
| Резкость | `picture_sharpness` | 0…100 | ✅ | 12 |
| Гамма | `picture_gamma` | 0…3 | ✅ | 2 |
| Цветовая температура | `picture_color_temperature` | 0…3 | ✅ | 0 |
| Подсветка | `picture_backlight` | 0…100 | ✅ | 50 |
| Film Maker Mode | `picture_film_maker_mode` | 0…1 | ⬜ | 0 |

### 2.2 Адаптивная видео-обработка

| Функция | Ключ | Диапазон | Статус | Эффект |
|---|---|---|---|---|
| **AISR** (усиление контуров) | `tv_picture_video_aisr` | 0…3 | ✅ | 🟡 слабый, «как резкость» |
| Детализация теней | `tv_picture_video_dark_detail` | 0…3 | ✅ | 🟡 заметен в тенях |
| Локальный контраст | `tv_picture_video_local_contrast_control` | 0…3 | ✅ | 🟡 заметен |
| Адаптивная яркость | `tv_picture_video_adaptive_luma_control` | 0…3 | ✅ | ⬜ |
| Подавление контуров | `tv_picture_video_de_counter` | 0…1 | ✅ | ⬜ |
| Precision Detail | `tv_picture_video_precision_detail` | 0…1 | ✅ | ⬜ |
| MaxVivid | `tv_picture_video_maxvivid` | 0…1 | ✅ | 🟡 слабый |
| Live Tone | `tv_picture_video_live_tone` | 0…1 | ✅ | ⬜ |
| Flesh Tone | `tv_picture_video_flesh_tone` | 0…1 | ✅ | ⬜ |
| HDR | `tv_picture_video_hdr` | 0…1 | ✅ | ⬜ |
| DNR | `tv_picture_advance_video_dnr` | 0…3 | ✅ | ⬜ |
| MPEG NR | `tv_picture_advance_video_mpeg_nr` | 0…3 | ✅ | ⬜ |
| **MEMC** | `tv_picture_advance_video_mjc_effect` | 0…3 | ✅ | ✅ заметен |
| MEMC demo | `tv_picture_video_mjc_demo_partition` | 0…100? | 🟡 | split-screen не появлялся |
| Film mode | `tv_picture_video_di_film_mode` | 0…1 | ✅ | ⬜ |
| Игровой режим | `tv_picture_video_game_mode` | 0…1 | ✅ | ⬜ |
| ALLM | `tv_picture_video_allm` | 0…1 | ✅ | ⬜ |
| **4K UHD Upscaling** | `tv_picture_video_4k_uhd_upscaling` | 0…1 | ❌ **-1** | — |
| Noise Reduction (общий) | `tv_picture_video_noise_reduction` | 0…1 | ❌ **-1** | — |
| Local Contrast (в fusion) | `tv_picture_video_local_contrast` | — | ⬜ | — |
| Global Dimming | `tv_picture_video_global_dimming` | — | ⬜ | — |

### 2.3 Цвет

| Функция | Ключ | Статус |
|---|---|---|
| Color Tuner (включение) | `tv_picture_color_tune_enable` | ✅ 1 |
| Тон/насыщенность/яркость по 7 цветам | `tv_picture_color_tune_*` | ✅ 21 параметр, 0…100 |
| RGB gain | `tv_picture_color_tune_gain_*` | ✅ 3 параметра, 0…100 |
| RGB offset | `tv_picture_color_tune_offset_*` | ✅ 3 параметра, 0…100 |
| Blue light | `tv_picture_video_low_bluelight` | ✅ 0 |

### Полный список цветового тюнера (28 параметров)

**По 7 секторам** (red, green, blue, cvan/cyan, megenta/magenta, yellow, flesh_tone):

| Параметр | Ключи | Диапазон |
|---|---|---|
| Тон | `tv_picture_color_tune_hue_<сектор>` | 0…100 (50 = нейтраль) |
| Насыщенность | `tv_picture_color_tune_saturation_<сектор>` | 0…100 |
| Яркость | `tv_picture_color_tune_brightness_<сектор>` | 0…100 |

**Баланс белого** (gain/offset R/G/B): 0…100, по умолчанию 50.

> Имена `cvan` и `megenta` — вендорские опечатки в идентификаторах, менять нельзя.

### Дополнительные функции картинки (проверено 2026-12-01)

| Функция | Ключ | Статус |
|---|---|---|
| Auto Color | `tv_picture_video_auto_color` | ✅ |
| APO (Automatic Playback Optimization) | `tv_picture_video_automatic_playback_optimization` | ✅ |
| Blue Stretch | `tv_picture_video_blue_stretch` | ✅ |
| Color Space | `tv_picture_video_color_space` | ✅ |
| IMAX Auto Detect | `tv_picture_video_imax_auto_detect` | ✅ |
| Light Sense | `tv_picture_video_light_sense` | ✅ |
| Low Blue Light | `tv_picture_video_low_bluelight` | ✅ |
| PC Mode | `tv_picture_video_pc_mode` | ✅ |
| HDMI RGB Range | `tv_picture_video_hdmi_rgb_range` | ✅ |
| Film Mode (DI) | `tv_picture_video_di_film_mode` | ✅ |
| **Local Dimming** | `tv_picture_video_local_dimming` | ❌ **-1** (1LCD) |
| DLG Mode | `tv_picture_video_dlg_mode` | ⬜ нет вызова OEM |

### Функции в APK без ключа Settings.Global

Присутствуют как config ID в `com.trd.framework`, но OEM не создал `tv_*`-ключ,
поэтому через `settings put` **не активируются** (проверено — прямая запись `g_video__*` игнорируется):

```
g_video__vid_deblocking              — устранение блочности (критично для 1080p YouTube)
g_video__vid_di_edge                 — деинтерлейсинг: кромки
g_video__vid_di_ma                   — деинтерлейсинг: motion adaptive
g_video__vid_xvycc                   — расширенный цветовой охват
g_video__vid_wgc                     — Wide Gamut Control
g_video__vid_gamut_mapping_mode      — маппинг охвата
g_video__vid_dynamic_range_expansion — расширение динамического диапазона
g_video__vid_vibrant_color           — насыщенный цвет
g_video__vid_black_stretch           — растяжение чёрного
g_video__vid_white_stretch           — растяжение белого
g_video__vid_luma                    — управление яркостью
g_video__vid_black_bar_detect        — детект чёрных полос
g_fusion_picture__auto_picture       — авто-режим
g_fusion_picture__dynamic_contrast   — динамический контраст
g_fusion_picture__mpeg_art_reduction — устранение MPEG-артефактов
g_fusion_picture__noise_reduction    — шумоподавление (fusion-путь)
g_fusion_picture__macro_dimming      — макро-димминг
g_fusion_picture__film_mode          — плёночный режим (fusion-путь)
```

**Как активировать:** только прямым вызовом `MtkTvConfig.setConfigValue(cfgId, value)`
из системного приложения (uid 1000). Класс MediaTek TW SDK, лежит не в публичном `framework.jar`
(проверено — в framework.jar его нет). Требует отдельного исследования доступности из нашего APK.

### 2.4 Режимы и пресеты

| Параметр | Ключ | Статус |
|---|---|---|
| Picture Mode | `g_video__picture_mode` / `key_picture_mode_*` | ⬜ (пресеты Кино/Спорт/Игра/…) |
| Screen Mode | `g_video__screen_mode` | ⬜ |
| Формат кадра | `g_fusion_picture__pictrue_format` | ✅ используется в меню |

---

## 3. Звук

### 3.1 Улучшение звука (все ✅ return=0)

| Функция | Ключ | Текущее |
|---|---|---|
| Dolby Atmos | `sound_advanced_dolby_atmos` | 0 |
| Dolby Audio Processing | `sound_advanced_dolby_ap` | 0 |
| Виртуальное окружение | `sound_advanced_surround_virtualizer` | 0 |
| Выравнивание громкости | `sound_advanced_volume_leveler` | 0 |
| Усиление диалогов | `sound_advanced_dialogue_enhancer` | 0 |
| DTS Studio Sound | `sound_dts_studio_enable` | 0 |
| DTS TruSurround X | `sound_dts_trusurroundx` | 0 |
| DTS TruVolume HD | `sound_dts_truvolumehd` | 0 |
| DTS Dialog Clarity | `sound_dts_dialogClarity` | 0 |
| DBX | `sound_dbx_enable` | 0 |
| Усиление баса | `sound_bass_enhancement` | 0 |
| Sonic Emotion | `sound_sonic_emotion` | 0 |
| Absolute 3D Sound | `sound_absolute_3d_sound` | 0 |
| Автогромкость | `sound_auto_volume_control` | 0 |
| Режим звука | `sound_advanced_sound_mode` | 8 |

### 3.2 Баланс и тембр

| Параметр | Ключ | Диапазон | Статус | Текущее |
|---|---|---|---|---|
| Баланс L/R | `sound_balance` | −50…+50 | ✅ | 0 |
| Басы | `sound_bass` | 0…10 | ✅ | 5 |
| Высокие | `sound_treble` | 0…10 | ✅ | 0 |
| L/R swap | `sound_speaker_lr_swap` | 0…1 | ❌ **-1** | — |

### 3.3 Задержки и выход

| Параметр | Ключ | Статус | Текущее |
|---|---|---|---|
| Задержка динамиков | `sound_speaker_delay` | ✅ | 0 |
| Задержка SPDIF | `sound_spdif_delay` | ✅ | 0 |
| Цифровой выход | `sound_digital_output` | ✅ | 7 |
| Downmix | `sound_downmixmode` | ✅ | 11 |
| DTS DRC | `sound_dts_drc` | ✅ | 1 |
| DTS Limiter | `sound_dts_limiter` | ✅ | 0 |

### 3.4 Эквалайзер

| Параметр | Реализация |
|---|---|
| Наш эквалайзер | `android.media.audiofx.Equalizer`, **глобальная сессия 0** — работает на любом выходе (BT, HDMI, динамики) |
| Заводской эквалайзер | `g_fusion_sound__equalizer_*` (5 полос) — только DSP, по Bluetooth не работает |

**Важно:** наш эквалайзер и заводской — разные механизмы. Наш не требует OEM-пути.

### 3.5 HDMI ARC / eARC

| Параметр | Статус |
|---|---|
| ARC (`hdmi_arc_control_enabled`) | ✅ 1 |
| eARC включение/выключение | ❌ параметра не существует (только информационные `g_audio__earc_info_*`) |
| Профили ARC | AC3, E_AC3, DTS, DTS_HD, маски 0x0001…0x063f (макс 5.1) |

---

## 4. Проектор (механика и свет)

| Функция | Ключ / путь | Статус |
|---|---|---|
| Яркость источника света | `BrightUtils.setBrightModel` (через OEM) | ✅ |
| Режим источника света | `persist.bright.model` (не писать напрямую!) | ✅ |
| Автофокус при включении | `persist.rjpj.autofocus.poweron` | ✅ |
| Автофокус при перемещении | `persist.rjpj.autofocus.move` | ✅ |
| Автокоррекция трапеции | `persist.rjpj.autokeystone.move` / `.poweron` | ✅ |
| 8 углов трапеции | `persist.rjpj.fourcorner.keystone_*` + `persist.display.keystone_*` | ✅ |
| Сброс трапеции | `KeystoneUtil.resetKeystone()` через DexClassLoader | ✅ работает (2.27+) |
| Обход препятствий | `persist.rjpj.obstacle.avoidance` | ✅ |
| Выравнивание экрана | `persist.rjpj.screen.alignment` | ✅ |
| Авто-вертикаль | `persist.rjpj.keystone.auto.vertical` | ✅ |
| Цифровой зум | OEM `DigitalZoomActivity` | ✅ |
| Вертикальная/горизонтальная коррекция | OEM `HVKeystoneActivity` | ✅ |
| **Вентилятор / охлаждение** | `BrightUtils` — связан с яркостью | ⚠️ **не писать напрямую** |

---

## 5. Датчики и телеметрия

| Датчик | Путь | Статус |
|---|---|---|
| Температура CPU | thermal zone `mtk-thermal` | ✅ работает |
| Температура GPU | thermal zone `gpu-thermal` | ✅ |
| Температура APU | thermal zone `apu-thermal` | ✅ |
| **Температура LCD** | `com.trd.sdk.TrdSystemManager.getTemperatureCtrl().getTemperatueLCD()` | 🟡 требует OEM-пути |
| **Температура LED** | то же, `getTemperatueLED()` | 🟡 требует OEM-пути |
| Ambient | то же, `getTemperatueAMB()` | ⬜ |
| Скорость вентилятора | `getFanSpeed()` | ⬜ |
| ToF (дальномер) | `getTofCtrl()` | ✅ есть на 8054, отсутствует на 8052 |
| Датчик освещённости | `g_video__vid_light_sense_switch` | ⬜ |

**Важно:** имена `getLedTem`/`getLcdTem` в коде KuSource **перепутаны вендором** — `getLedTem` читает LCD, `getLcdTem` читает LED.

---

## 6. Источники и входы

| Функция | Статус |
|---|---|
| HDMI 1 (`HW6`), HDMI 2 (`HW7`) | ✅ физически 2 порта |
| `tv_input` регистрирует 4 логических (HW5–HW8) | ✅ но физических 2 |
| Автопереключение HDMI | `persist.rjpj.hdmiplug.autoplay` ✅ |
| EDID версия | `tv_input_hdmi_edid_version` 0…3 ✅ |
| HDMI-CEC | `hdmi_control_enabled` ✅ |
| CEC авто-пробуждение | `hdmi_control_auto_wakeup_enabled` ✅ |
| CEC авто-выключение | `projectorsoft_cec_auto_off_8054` ✅ |
| ARC | `hdmi_arc_control_enabled` ✅ |
| Выбор аудиовыхода | ❌ `setPreferredDevicesForStrategy` возвращает false |
| Дублирование на динамики | ❌ то же |
| Miracast / AirPlay | ✅ есть `NormalCastActivity`, но владелец отказался |

---

## 7. Что уже проверено визуально/на слух

| Функция | Проверено | Результат |
|---|---|---|
| MEMC (`mjc_effect`) | владельцем | ✅ заметно |
| AISR 0→3 | 2026-12-01, 3 теста | 🟡 слабое усиление резкости |
| Пакет PQ-настроек | 2026-12-01 | 🟡 изменения в тенях/контрасте/резкости |
| 4K UHD upscaling | `return=-1` | ❌ не поддерживается |
| Сброс трапеции | владельцем | ✅ работает |
| Автокоррекция | владельцем | ✅ работает |
| Выбор источника при включении | владельцем | ✅ сохраняется |
| Эквалайзер (наш) | владельцем | ✅ работает |
| HDMI без сигнала неактивен | владельцем | ✅ |
| Android TV открывает лаунчер | владельцем | ✅ |

---

## 8. Что осталось проверить

1. **Demo MEMC** со значениями 25/50/75 — возможно, split-screen заработает и даст объективное «до/после».
2. **Picture Mode пресеты** — сравнить с ручной настройкой.
3. **Звуковые улучшения** — включить по одному и проверить на слух (Dolby Atmos, DTS, DBX).
4. **Цветовые тюнеры** (28 параметров) — возможно, тонкая настройка цвета.
5. **HDMI-вход** — сравнить обработку с Android-видео.
6. **Датчики** LED/LCD через OEM-путь — температуры.
7. **ToF** — работает ли на 8054 (для автофокуса/обхода препятствий).

---

## 9. Ключевые технические ограничения

| Ограничение | Следствие |
|---|---|
| 4K-апскейлера нет | «дорисовки» 1080→4K не будет |
| `screencap` не видит STR/AISR | эффект проверяется только глазами |
| Настройки применяются через `Settings.Global` | писать `g_video__*` напрямую бесполезно |
| Яркость и охлаждение — одна система | нельзя писать PWM/вентилятор напрямую |
| Разделы erofs + verity | 4K UI только пересборкой прошивки |
| `persist.trd.source_id` | пишется только через `setprop`, не SystemProperties |
