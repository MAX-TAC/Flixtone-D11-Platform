# Карта аппаратных функций проектора 8054

> **Независимая сверка 2026-12-01:** см. [DV и скрытые функции — проверка](DV-AND-HIDDEN-FEATURES-8054-REVIEW.md). Сохраняются исходные наблюдения ниже, но setter0 означает принятие вызова, не доказанный аппаратный эффект; -1=CANT_INIT, а NOT_SUPPORT=-4. Новый штатный live dump vendor HAL:23поддерживаемых компонента, DV0 — барьер уже до framework. Применённая VCUтаблица разрешает DVHE/DVAV,10native-хешей совпали с original. Прослежен запрос до V4L2 и найден возможный кэш начального отказа; его срабатывание не доказано. Native-проба собрана, запуск отложен владельцем из-за фильма. Удаление optional tunnel/добавление performance-данных не являются подтверждённым исправлением. Android colorMode0=NATIVE, color-transfer3 не PQ; прежние трактовки этих чисел ниже ошибочны.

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
| Акселерометр | `LSM6DDS3TR`, `android.sensor.accelerometer` | ✅ есть |
| Гироскоп | `LSM6DDS3TR`, `android.sensor.gyroscope` | ✅ есть |
| Game Rotation / Gravity / Linear Accel | AOSP-производные | ✅ есть |
| **Датчик освещённости (Light Sense)** | — | ❌ **ФИЗИЧЕСКИ ОТСУТСТВУЕТ** |
| Датчик приближения | — | ❌ нет |
| Температура CPU | thermal zone `mtk-thermal` | ✅ работает |
| Температура GPU | thermal zone `gpu-thermal` | ✅ |
| Температура APU | thermal zone `apu-thermal` | ✅ |
| **Температура LCD** | `TrdSystemManager.getTemperatureCtrl().getTemperatueLCD()` | 🟡 требует OEM-пути |
| **Температура LED** | то же, `getTemperatueLED()` | 🟡 требует OEM-пути |
| Ambient | то же, `getTemperatueAMB()` | ⬜ |
| Скорость вентилятора | `getFanSpeed()` | ⬜ |
| ToF (дальномер) | `getTofCtrl()` | ✅ есть на 8054, отсутствует на 8052 |

### Про Light Sense (проверено 2026-12-01 и уточнено 2026-12-02)

```
dumpsys sensorservice: только accelerometer, gyroscope, game_rotation, gravity, linear_acceleration
mAmbientLightSensor = Sensor{type: , name: , ...}   ← пустой
```

**НО 2026-12-02 найдено IIO-устройство:**
```
/sys/bus/iio/devices/iio:device1
  name       = mtk-als
  compatible = mediatek,als
  in_illuminance0_input = 0
  in_illuminance0_raw   = 0
  in_illuminance0_scale = 511
```

**Вывод: драйвер `mtk-als` есть, IIO-устройство зарегистрировано, но значения ВСЕГДА 0** —
физического датчика освещённости нет (аналогично DV: драйвер/интерфейс есть, железа нет).

`tv_picture_video_light_sense` принимает `return=0`, но применить нечего.
**Контрол в меню добавлять не нужно.**

### ToF — РАБОТАЕТ (проверено 2026-12-02)

```
ro.rjpj.support.toffunction = 1
init.svc.vendor.tof-hal-1-0 = running (pid 588)
/dev/stmvl53l1_ranging        (crw-rw-rw-, доступен без root)
/sys/bus/i2c/drivers/stmvl53l1
```

**Датчик: ST VL53L1** (лазерный дальномер, I2C_2 @ 0x29).

**ToF активно работает** — HAL постоянно получает данные:
```
tof_hal: Receive notify, type:0x10001, len:84
tof_hal: Receive notify, type:0x20002, len:12
tof_hal: Receive notify, type:0x70001, len=1028
```
(сообщения каждые ~1.5–3 секунды)

### Автофункции сейчас ВЫКЛЮЧЕНЫ (проверено 2026-12-02)

```
ro.rjpj.autofocus.move          = 1   (заводское «вкл»)
ro.rjpj.autofocus.poweron       = 1
persist.rjpj.autofocus.move     = 0   ← фактически ВЫКЛ
persist.rjpj.autofocus.poweron  = 0   ← фактически ВЫКЛ
persist.rjpj.autokeystone.move  = 0   ← ВЫКЛ
persist.rjpj.autokeystone.poweron = 0 ← ВЫКЛ
persist.rjpj.keystone.auto.vertical = 0
persist.rjpj.fourcorner.keystone_*  = 0 (8 значений, не настроены)
```

**Значит:** автофокус и авто-трапеция отключены настройками, хотя железо (ToF) поддерживает.
Включение:
```bash
setprop persist.rjpj.autofocus.move 1
setprop persist.rjpj.autofocus.poweron 1
setprop persist.rjpj.autokeystone.move 1
setprop persist.rjpj.autokeystone.poweron 1
```
(требует согласия владельца — возможно, отключено намеренно)

### Температуры (проверено 2026-12-02)

```
thermal_zone0 = mtk-thermal  = 51 °C   (CPU)
thermal_zone1 = apu-thermal  = не читается (Invalid argument)
thermal_zone2 = gpu-thermal  = не читается (Invalid argument)
cooling_device0 = cpufreq-cpu0, cur_state=0
```

**LED/LCD температуры в sysfs отсутствуют** — только через OEM SDK:
`com.trd.sdk.TrdSystemManager.getTemperatureCtrl().getTemperatueLED()/LCD()`

### Вентилятор

```
/sys/devices/platform/customer-fan/   — узел есть
/sys/class/commondev_class/trd_pwm/   — PWM через TRD
```
Прямых файлов чтения скорости нет — только через TRD-сервис.

### Важно: имена `getLedTem`/`getLcdTem` в коде KuSource **перепутаны вендором** — `getLedTem` читает LCD, `getLcdTem` читает LED.

---

## 5A. Режимы изображения (расшифровано 2026-12-01)

`picture_mode` → `g_video__picture_mode`. Расшифровка по логу `DataSeparaterUtil`:

| Значение | Режим |
|---|---|
| 0 | **User** (пользовательский) |
| 1 | Other |
| 2 | **Sport** |
| 3 | **Vivid** (яркий) |
| 4, 5, 6 | Other |
| 7 | **Standard** |
| 8 | Other |
| 9 | **Movie** (кино) |
| 10 | **Game** |
| 11 | **EnergySaving** (эко) |
| 12…20 | Other (включая AI_PQ) |

**Проверено:** все значения 0…20 принимаются (`return=0`), кроме того `picture_mode=16` был текущим по умолчанию.

**AI PQ** присутствует в enum (`PICTURE_MODE_AI_PQ` / `VIDEO_PICTUREMODE_AI_PQ`), но его числовое
значение в логе отображается как `Other` — точное значение требует отдельного определения
(кандидаты: 12…20). При включении AI-режима OEM читает `g_video__vid_aisr` — это единственная
AI-обработка изображения, которая реально есть.

---

## 5B. AI-функции: итоговый вывод (2026-12-01)

Полный поиск по `com.coolux.source`, `com.trd.framework`, `com.rjpj.tcorrection`:

| AI-функция | Где | Статус |
|---|---|---|
| **AI PQ** (режим изображения) | `PICTURE_MODE_AI_PQ` | 🟡 пресет есть, внутри только AISR |
| **AISR** (AI Super Resolution) | `g_video__vid_aisr`, `VIDEOINFO_TYPE_AISR_LEVEL` | ✅ работает, но эффект = лёгкое усиление контуров |
| **AI AQ** (звук) | `AUD_SOUND_MODE_AI_AQ`, `AUDIO_INFO_GET_TYPE_AIAQ_SUPPORT` | ⬜ не проверено на слух |
| **AI коррекция трапеции** | `persist.rjpj.autokeystone.*` | ✅ работает |
| **AI автофокус** | `persist.rjpj.autofocus.*` | ✅ работает |
| **AI обход препятствий** | `persist.rjpj.obstacle.avoidance` | ✅ работает |
| **AI авто-вертикаль** | `persist.rjpj.keystone.auto.vertical` | ✅ |
| IMAX Auto Detect | `tv_picture_video_imax_auto_detect` | ✅ принимается, AI не является |

**Вывод: тема AI закрыта.** Кроме коррекции проекции и слабого AISR — ничего нет.
Ни нейросетевого апскейла, ни AI-денойза, ни AI-MEMC на этом SoC не реализовано.
Названия «AI» в интерфейсе — маркетинг: внутри обычные адаптивные фильтры.

---

## 5C. Аппаратные улучшатели, которые НЕ используются

Проверено по `return value` и наличию `Settings.Global`-ключа:

| Функция | Config ID | Ключ | Статус |
|---|---|---|---|
| **Deblocking** (устранение блочности) | `g_video__vid_deblocking` | **нет** | 🟡 аппаратно есть, недоступно |
| **MPEG Art Reduction** | `g_fusion_picture__mpeg_art_reduction` | **нет** | 🟡 аппаратно есть, недоступно |
| xvYCC (расширенный охват) | `g_video__vid_xvycc` | **нет** | 🟡 |
| WGC (Wide Gamut Control) | `g_video__vid_wgc` | **нет** | 🟡 |
| Gamut Mapping Mode | `g_video__vid_gamut_mapping_mode` | **нет** | 🟡 |
| Dynamic Range Expansion | `g_video__vid_dynamic_range_expansion` | **нет** | 🟡 |
| Vibrant Color | `g_video__vid_vibrant_color` | **нет** | 🟡 |
| Black/White Stretch | `g_video__vid_black_stretch` / `white_stretch` | **нет** | 🟡 |
| Di Edge / Di MA (деинтерлейсинг) | `g_video__vid_di_edge` / `di_ma` | **нет** | 🟡 |
| Auto Picture | `g_fusion_picture__auto_picture` | **нет** | 🟡 |
| Dynamic Contrast | `g_fusion_picture__dynamic_contrast` | **нет** | 🟡 |
| Macro Dimming | `g_fusion_picture__macro_dimming` | **нет** | 🟡 |

**Почему недоступны:** OEM-сервис `agent.tvmenusettingsservice` маппит только фиксированный список
`tv_*` → `g_*`. Прямая запись `g_video__*` игнорируется (проверено — лог `setConfigValue` не появляется).

**Как открыть:** вызвать `MtkTvConfig.setConfigValue(cfgId, value)` напрямую из системного APK (uid 1000).
Класс MediaTek TW SDK **отсутствует** в публичном `framework.jar` (проверено). Требуется поиск в
`com.mediatek.tv.service` или vendor-библиотеках.

**Приоритет для картинки:** deblocking и mpeg_art_reduction — именно они борются с артефактами
сжатия YouTube 1080p (блочность, «мыльность»). Это единственные оставшиеся функции с реальным
потенциалом улучшения.

---

## 5D. HDR и Dolby Vision (проверено 2026-12-01)

### HDR — панель заявляет, но режим один

```
hdrCapabilities: mSupportedHdrTypes=[2, 3]   (HDR10, HLG)
mMaxLuminance = 500.0 нит
supportedColorModes = [0]                     ← только SDR-режим
mIsHdrLayerPresent = false
```

**Противоречие:** панель сообщает поддержку HDR10/HLG, но доступен только один цветовой режим (SDR).

### Dolby Vision — РЕАЛЬНО реализован, не заглушка

**Служба работает:**
```
ServiceRecord{... com.mediatek.tv.service/com.mediatek.tv.agent.DolbyVisionService}
code:PROC_STATE_PERSISTENT
```

**DV-декодеры в системе (10 профилей):**
```
c2.mtk.dvav.per.decoder / .pen.decoder        — DV / AVC (профили 4, 5)
c2.mtk.dvhe.der.decoder / .den / .dtr         — DV / HEVC (профили 5, 7, 8)
+ .secure варианты каждого
```

**Что делает служба `DolbyVisionService`:**
- слушает `VIDEOINFO_NFY_TYPE_DOVI_CONTENT_TYPE_CHG` — смену типа DV-контента
- при входе в DV: `ACFG_MSG_ENTER_DOLBY_VISION`, при выходе: `ACFG_MSG_QUITE_DOLBY_VISION`
- показывает OSD-тост с логотипом `drawable/dolbyvisionplatform_white`
  (тот самый, что владелец видел в левом верхнем углу)
- переключает режимы: `APP_CFG_PIC_MODE_DOVI_BRIGHT/DARK/GAME/VIVID`
- управляет `CFG_VIDEO_DOVI_USER_SWITCH`, `APP_CFG_DOVI_USER_SWITCH_ON/OFF`

**Источник логотипа:** `/system_ext/priv-app/TvServices/TvServices.apk`
→ `res/drawable/dolbyvisionplatform_white.png`

### Вывод по Dolby Vision

| Вопрос | Ответ |
|---|---|
| Это заглушка? | ❌ **Нет** — служба реальная, декодер реальный |
| DV-декодеры в системе? | ✅ Да, 10 профилей (`c2.mtk.dvav.*`, `c2.mtk.dvhe.*`) |
| Панель DV-capable? | ❌ Нет — colorMode только SDR |
| Тост в углу? | ✅ Реальный OSD `DolbyVisionService`, но **только для TV/HDMI-пути** |

**Итог:** DV реализован на уровне декодера, но воспроизведение через Android пока не работает.

---

## 5E. Практический тест DV через Android-плееры (2026-12-01, ночь)

Тестовый файл: `/storage/emulated/0/Download/mystery.box.dolby.vision.profile5.mp4` (361 МБ, MP4, DV Profile 5).

### Результаты

| Плеер | Декодер | Цвета | Тост DV |
|---|---|---|---|
| **Vimu** (`net.gtvbox.videoplayer`) | `c2.mtk.hevc.decoder` | ❌ зелёно-фиолетовые | ❌ нет |
| **Kodi 21.3** (`org.xbmc.kodi`, hardware accel вкл) | `c2.mtk.hevc.decoder` | ❌ зелёно-фиолетовые | ❌ нет |

**Лог идентичен в обоих случаях:**
```
CCodec: [c2.mtk.hevc.decoder] component state change from RUNNING to FLUSHING
CodecNameUnknown-MediaCodecVideoRenderer: onOutputFormatChanged:
  {width=3840, height=2160, frame-rate=59,
   color-standard=6 (BT2020), color-transfer=3 (ST2084/PQ),
   mime=video/raw}
```

**То есть:** оба плеера декодируют DV-поток обычным HEVC-декодером и отдают HDR10-метаданные,
но **цвета из IPT (Profile 5) не конвертируются** → зелёно-фиолетовый оттенок.

DV-декодер `c2.mtk.dvhe.den.decoder` **не был задействован ни разу**.

### Почему это происходит

1. **Плеер запрашивает MIME `video/hevc`, а не `video/dolby-vision`.** DV-декодеры
   зарегистрированы в `media_codecs.xml` именно под `video/dolby-vision`.
2. **Возможная причина — контейнер.** Если в MP4 нет DV-бокса (`dvcC` / `dvvC`),
   `MediaExtractor` отдаёт трек как обычный HEVC, и плеер физически не может узнать, что это DV.
   Проверку наличия `dvcC`/`dvvC` в файле выполнить не успели (проектор выключен).
3. **Тост не появляется — это ожидаемо**, а не признак поломки: `DolbyVisionService` слушает
   `TvInputManager`/`TvInputService` (TV-путь: HDMI/тюнер), а Android-приложения идут через
   `MediaCodec` напрямую. Для Android-пути тоста не будет даже при успешном DV.

### Две разные ветки DV

```
HDMI-вход  → TV Input → DolbyVisionService → тост + DV-обработка   (для внешних DV-плееров)
Android-приложение → MediaCodec (c2.mtk.dvhe.den) → SurfaceFlinger → панель   (без тоста)
```

Без тоста DV в Android-плеере **может работать** — судить нужно по цветам и по имени декодера в логе.

### Что проверить в следующий раз (нужен включённый проектор)

1. **Есть ли в файле DV-метаданные:**
   ```
   adb shell "grep -a -o -E 'dvcC|dvvC|dvh1|dvhe|dva1|dvav' /storage/emulated/0/Download/*.mp4 | sort | uniq -c"
   ```
   Если пусто — файл перепакован без DV, и ни один плеер его не распознает.
2. **Какой MIME видит `MediaExtractor`** — если `video/hevc`, DV-метаданных нет.
3. **Попробовать Just Player** (ExoPlayer с явной поддержкой DV) — он запрашивает `video/dolby-vision`.
4. **Попробовать DV-файл в MKV** (а не MP4) — в MKV DV-метаданные (`dvcC`/`dvvC`)
   сохраняются чаще; Kodi лучше работает с MKV.
5. **Проверить на HDMI** с внешним DV-плеером — это единственный путь, где тост появится точно.

### Вывод по состоянию на 2026-12-01

| Утверждение | Статус |
|---|---|
| DV-поддержка в системе есть | ✅ подтверждено |
| DV работает по HDMI/TV-пути | 🟡 не проверено (нет внешнего DV-плеера) |
| DV работает в Android-плеерах | ❌ не работает (оба плеера взяли HEVC) |
| Файлы корректные? | ✅ **ДА — проверено парсером MP4 (см. 5F)** |

---

## 5F. Анализ тестовых DV-файлов на ПК (2026-12-01, утро)

Инструмент: `_tools/mp4_dv_probe.py` (парсер MP4-боксов) + прямой поиск по бинарнику.

### Проверенные файлы

| Файл | Размер | `dvhe` | `dvcC` | Профиль |
|---|---|---|---|---|
| `mystery.box.dolby.vision.profile5.mp4` | 361 648 124 | ✅ | ✅ `01 00 0a 4d` | **5** |
| `01. Title_Dolby_Vision.mp4` | 9 447 112 | ✅ | ✅ `01 00 0a 35` | **5** |
| `02. 10%_Patch_50_C512_C128_Dolby_Vision.mp4` | 2 165 752 | ✅ | ✅ `01 00 0a 35` | **5** |
| `03. Color Bars BT2020 50%_Blue Filter_Dolby_Vision.mp4` | 10 320 426 | ✅ | ✅ `01 00 0a 35` | **5** |

**Raw-сканирование подтвердило:**
```
mystery.box:
  dvhe  count=1  ctx=647668650000000000000001...   (sample entry fourcc)
  dvcC  count=1  ctx=6476634301000a4d...           (DV config: ver 1.0, profile 5)
  hvcC  count=2                                    (HEVC config)
```

**Разбор `dvcC`:** байт `0x0A` = `0000 1010` → `dv_profile = 0000101 = 5`.
То есть **все четыре файла — корректные Dolby Vision Profile 5** с полными метаданными.

### Что это доказывает

**Гипотеза «файл испорчен ремуксом» ОПРОВЕРГНУТА.** Файлы официальные, с `dvhe` sample entry
и `dvcC` configuration box. Проблема **не в файлах**.

### Значит причина — на стороне платформы

**Финальная диагностика (2026-12-01, вечер) установила точную картину.**

### 5G. DV-декодеры недоступны через MediaCodecList — наблюдаемый барьер

Проверено на устройстве с помощью собственной утилиты (`app_process` + dex, читает `MediaCodecList`).

| Проверка | Результат |
|---|---|
| HAL регистрирует DV-компоненты | ✅ `C2MtkComponentStore: emplace: 0x201…0x21a` — 22 компонента |
| **Фактический vendor Supported components** | **Новая независимая проверка: штатный lshal debug1.1/default —23компонента, DV0, полный dump/exit0. emplace не означает публикацию Traits** |
| `libcodec2.MTK.so` содержит DV | ✅ `sMtkC2Decoder_DVHE_DEN/DER/DTR/STN/DTH/DTB/ST` + secure |
| `/vendor/etc/media_codecs.xml` | ✅ 22 DV-блока `type="video/dolby-vision"`, XML валиден (54 декодера) |
| `MediaCodecList.ALL_CODECS` | ❌ 76 кодеков, **DV: 0** |
| `MediaCodecList.REGULAR_CODECS` | ❌ 71 кодек, **DV: 0** |
| `findDecoderForFormat("video/dolby-vision")` | ❌ `null` и в ALL, и в REGULAR |
| `MediaCodec.createDecoderByType("video/dolby-vision")` | ❌ `IllegalArgumentException: NAME_NOT_FOUND (0xfffffffe)` |
| `MediaCodec.createByCodecName("c2.mtk.dvhe.den.decoder")` | ❌ `NAME_NOT_FOUND` |
| Kodi debug: `GetDolbyVisionCapabilities` | `Display: false, MediaCodec: false` |
| OMX-путь с DV (`/vendor/tvconfig/config/MM/media_codecs.xml`) | ⚠️ 27 вхождений `OMX.MS.DOLBY_VISION.*`, но OMX-библиотек MStar в `/vendor/lib` нет (только AOSP `libstagefright_softomx`) |
| OMX service | ✅ `android.hardware.media.omx@1.0-service` запущен, но пустой |

### Вывод

**В опубликованном `MediaCodecList` нет DV-компонентов; новый прямой список vendor HAL также не содержит DV.** Граница локализована до framework, точная причина внутри vendor ещё не установлена. При этом:
- HAL их регистрирует,
- библиотека их содержит,
- XML их описывает.

**Обычный Android MediaCodec-маршрут не предоставляет DV-декодер в проверенном состоянии.** Это объясняет поведение Kodi; полная исправность всех файлов/всех путей плееров из этого не следует.

**Точная причина внутри vendor не установлена.** Проверенный путь: подготовка Traits / ComponentModule.init → createInterface → checkSupported → DV capability. Конкретный отказной флаг ещё не прочитан. Optional tunnel и отсутствие performance-записи не объясняют vendor DV0; framework-фильтр не может быть единственной причиной.

### Что нужно для включения DV из Android (для сборки прошивки)

| Вариант | Сложность | Суть |
|---|---|---|
| **1. Найти причину vendor Traits DV0** | диагностическая | Live23/DV0 уже получен; теперь capability/init/module и factory checkSupported, не повтор emplace |
| **2. Сверить потреблённые XML и framework-кэш после появления DV в HAL** | последующая диагностическая | Optional tunnel не required, отсутствие performance-записи не белый список; не добавлять придуманные измерения |
| **3. Исправление конкретного отказа фабрики/builder** | определяется результатом | Только после локализации; принудительное добавление имени в список не гарантирует работающий декодер |
| **4. Активировать OMX-путь** | высокая | Нужны OMX-библиотеки MStar, которых нет; только конфиг |

**Приоритет:** вариант1, затем установленное исправление; вариант2 при необходимости после появления DV в vendor HAL. Четыре live-хеша библиотек совпали с original8054. Ни vendor XML, ни закрытые библиотеки этим уточнением не изменялись. Полная цепочка, адреса и ограничения — в [отчёте сверки](DV-AND-HIDDEN-FEATURES-8054-REVIEW.md).

**Проверка после обоснованного исправления:** DV появляется в Supported components HAL, затем в ALL/REGULAR с нужным профилем; только затем согласованный configure/start и проверка цветов/эффекта. Одного имени в ListCodecs недостаточно.

### 5H. Ранее предложенные версии (устарели)

1. MTK extractor содержит поддержку DV, но строки в библиотеке не проверяют результат разбора конкретного файла. При MediaCodec:false первичный барьер уже ниже выбора плеера; extractor не выбран ближайшим направлением повторного теста.
2. ~~Плееры не запрашивают DV~~ — **опровергнуто**: Kodi корректно проверяет `GetDolbyVisionCapabilities`, но получает `MediaCodec: false`, то есть декодера нет в списке.

### Как различить (устарело — вопрос закрыт)

```bash
# 1. Знает ли Android про MIME video/dolby-vision в extractor
strings /system/lib/libstagefright.so | grep -i "dolby-vision"

# 2. Что отдаёт extractor при открытии файла (при воспроизведении)
adb shell dumpsys media.extractor

# 3. Есть ли DV-декодер в MediaCodecList
adb shell dumpsys media.codec   # может отсутствовать, тогда через тест-приложение
```

### Дополнительная гипотеза владельца: зависимость от пресета экрана

Связь DV-обработки с DOVI-пресетами можно проверять после доступности правильного
декодера/профиля. Она пока не объясняет отсутствие MIME в MediaCodecList.
Слепой перебор picture_mode12…20 не назначается; сначала локализовать C2-барьер.

### Следующий шаг

1. Сохранить версии/хеши и полные существующие C2 init/visit-логи.
2. Использовать уже полученный штатный HAL dump23/DV0; собственный HwParcel-probe завершился137 и исключён из публикуемых инструментов.
3. Локально проследить заполнение DV capability в vendor wrapper и подготовку Traits; новые интерфейсы/перезапуски — отдельно согласовать.
4. Только после локализации назначить изменение конкретного условия/конфига; новые испытания плееров после этого.
5. Не считать MIME extractor однозначным выбором «платформа или плеер» при недоступном DV-декодере.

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
