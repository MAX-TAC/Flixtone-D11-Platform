# Задание для Codex: углублённое исследование DV и скрытых функций 8054

Дата: 2026-12-01
Устройство: FlixTone D11, 8054 (`rjpj.machine.id=8054`), MTK mt9660/mt5873, Android 13 (API 33), 1LCD, panel 3840x2160

---

## 0. Что от тебя требуется

1. **Перепроверить все факты ниже** — независимо, не доверяя им на слово.
2. **Усиленно искать в интернете** — как эта проблема решается на других MTK-устройствах.
3. **Найти механизм фильтрации DV в MediaCodecList** — почему компоненты есть в HAL, но не появляются в списке.
4. **Проверить доступность MtkTvConfig из приложения** (не из app_process) — будет ли `CFGR_OK`.
5. Дать конкретный план правок для сборки прошивки.

---

## 1. Проблема DV — полное описание

### 1.1 Симптом

При воспроизведении Dolby Vision Profile 5 файла в Android-плеерах (Vimu, Kodi 21.3):
- картинка **зелёно-фиолетовая**
- декодер выбирается `c2.mtk.hevc.decoder` вместо `c2.mtk.dvhe.*`
- тост «Dolby Vision» **не появляется** (это ожидаемо: `DolbyVisionService` работает через `TvInputManager`, то есть TV/HDMI-путь)

### 1.2 Файлы проверены и корректны

Проанализированы парсером MP4 (`_tools/mp4_dv_probe.py`, работает корректно после исправления VisualSampleEntry offset = 78 байт):

| Файл | `dvhe` | `dvcC` payload | Профиль |
|---|---|---|---|
| `mystery.box.dolby.vision.profile5.mp4` (361 МБ) | ✅ | `01 00 0a 4d` | 5 |
| `01. Title_Dolby_Vision.mp4` | ✅ | `01 00 0a 35` | 5 |
| `02. 10%_Patch_50_C512_C128_Dolby_Vision.mp4` | ✅ | `01 00 0a 35` | 5 |
| `03. Color Bars BT2020 50%_Blue Filter_Dolby_Vision.mp4` | ✅ | `01 00 0a 35` | 5 |

**Вывод:** файлы корректные, проблема не в них.

### 1.3 HAL регистрирует DV-компоненты

Перезапуск HAL (`setprop ctl.restart android-hardware-media-c2-hal-1-1`) даёт лог:

```
C2MtkComponentStore: emplace: [0x201]c2.mtk.dvav.per.decoder
C2MtkComponentStore: emplace: [0x202]c2.mtk.dvav.per.decoder.secure
C2MtkComponentStore: emplace: [0x203]c2.mtk.dvav.pen.decoder
C2MtkComponentStore: emplace: [0x204]c2.mtk.dvav.pen.decoder.secure
C2MtkComponentStore: emplace: [0x205]c2.mtk.dvhe.der.decoder
C2MtkComponentStore: emplace: [0x206]c2.mtk.dvhe.der.decoder.secure
C2MtkComponentStore: emplace: [0x207]c2.mtk.dvhe.den.decoder
C2MtkComponentStore: emplace: [0x208]c2.mtk.dvhe.den.decoder.secure
C2MtkComponentStore: emplace: [0x209]c2.mtk.dvhe.dtr.decoder
C2MtkComponentStore: emplace: [0x20a]c2.mtk.dvhe.dtr.decoder.secure
C2MtkComponentStore: emplace: [0x20b]c2.mtk.dvhe.stn.decoder
C2MtkComponentStore: emplace: [0x20c]c2.mtk.dvhe.stn.decoder.secure
C2MtkComponentStore: emplace: [0x20d]c2.mtk.dvhe.dth.decoder
C2MtkComponentStore: emplace: [0x20e]c2.mtk.dvhe.dth.decoder.secure
C2MtkComponentStore: emplace: [0x20f]c2.mtk.dvhe.dtb.decoder
C2MtkComponentStore: emplace: [0x210]c2.mtk.dvhe.dtb.decoder.secure
C2MtkComponentStore: emplace: [0x211]c2.mtk.dvhe.st.decoder
C2MtkComponentStore: emplace: [0x212]c2.mtk.dvhe.st.decoder.secure
C2MtkComponentStore: emplace: [0x213]c2.mtk.dvav.se.decoder
C2MtkComponentStore: emplace: [0x214]c2.mtk.dvav.se.decoder.secure
C2MtkComponentStore: emplace: [0x217]c2.mtk.shvc.decoder
C2MtkComponentStore: emplace: [0x218]c2.mtk.shvc.decoder.secure
C2MtkComponentStore: emplace: [0x219]c2.mtk.dvav1.10.decoder
C2MtkComponentStore: emplace: [0x21a]c2.mtk.dvav1.10.decoder.secure
```

### 1.4 Библиотека содержит DV

```
strings /vendor/lib/libcodec2.MTK.so | grep DVHE
  sMtkC2Decoder_DVHE_DER
  sMtkC2Decoder_DVHE_DEN
  sMtkC2Decoder_DVHE_DTR
  sMtkC2Decoder_DVHE_STN
  sMtkC2Decoder_DVHE_DTH
  sMtkC2Decoder_DVHE_DTB
  sMtkC2Decoder_DVHE_ST
  + SECURE варианты
  MEDIA_MIMETYPE_VIDEO_DOLBY_VISION
```

### 1.5 XML описывает DV

`/vendor/etc/media_codecs.xml`: 22 DV-блока `type="video/dolby-vision"`, XML валиден (проверено `xml.etree`), 54 декодера всего.

Пример блока:
```xml
<MediaCodec name="c2.mtk.dvhe.den.decoder" type="video/dolby-vision" >
    <Limit name="concurrent-instances" max="3" />
    <Quirk name="requires-allocate-on-input-ports" />
    <Quirk name="requires-allocate-on-output-ports" />
    <Limit name="size" min="64x64" max="4096x2304" />
    <Limit name="alignment" value="1x1" />
    <Limit name="block-size" value="16x16" />
    <Limit name="blocks-per-second" min="1" max="2088960" />
    <Feature name="adaptive-playback" />
    <Feature name="tunneled-playback" />
    <Limit name="performance-point-3840x2160" value="60" />
</MediaCodec>
```
**(secure-playback required только у `.secure` вариантов)**

### 1.6 НО: MediaCodecList их не отдаёт

Собственная утилита (`_tools/ListCodecs.java`, запуск через `app_process`):

```
=== ALL_CODECS ===
total codecs: 76
DV codecs found: 0
=== REGULAR_CODECS ===
total codecs: 71
DV codecs found: 0
=== findDecoderForFormat video/dolby-vision 3840x2160 ===
REGULAR found: null
ALL found: null
```

Попытка создать кодек напрямую:

```
createDecoderByType("video/dolby-vision")
  → FAIL: IllegalArgumentException: Failed to initialize video/dolby-vision,
          error 0xfffffffe (NAME_NOT_FOUND)

createByCodecName("c2.mtk.dvhe.den.decoder")
  → FAIL: NAME_NOT_FOUND
```

Kodi 21.3 (debug log):
```
CAndroidUtils::GetDolbyVisionCapabilities Display: false, MediaCodec: false
CDVDVideoCodecAndroidMediaCodec::Open Testing codec: c2.mtk.adpcmima.decoder
... (9 кодеков, DV нет)
CDVDVideoCodecAndroidMediaCodec::Open Using codec: c2.mtk.hevc.decoder
```

**Полный список кодеков, которые видит Kodi (отсутствуют все DV):**
```
c2.mtk.adpcmima, adpcmms, adts, av1, avc, avs, avs2, h263, hevc,
mjpeg, mpeg, mpeg2, mpeg4, vc1, vp8, vp9, wmv3
c2.android.*, OMX.google.*
```

### 1.7 Что уже проверено и исключено

| Версия | Статус |
|---|---|
| Файлы испорчены | ❌ опровергнуто (dvhe + dvcC) |
| Плееры не запрашивают DV | ❌ опровергнуто (Kodi проверяет capability) |
| DV secure-only | ❌ опровергнуто (у обычных DV нет `secure-playback required`) |
| Extractor не знает `dvhe` | ❌ опровергнуто (MTK MP4 extractor содержит `MEDIA_MIMETYPE_VIDEO_DOLBY_VISION`, `dolbyRead()`) |
| `ro.media.xml_variant.codecs` | проверить: **пуст** |
| variant XML файлы | **отсутствуют** |
| `media_codecs_performance.xml` содержит DV | **нет** (0 вхождений) |
| `media_codecs_c2.xml` | **отсутствует** |
| C2 HAL тип | HIDL 1.1 (`android.hardware.media.c2@1.1-mediatek`) |
| OMX-путь с DV | конфиг `/vendor/tvconfig/config/MM/media_codecs.xml` содержит `OMX.MS.DOLBY_VISION.*` (27 вхождений), но **OMX-библиотек MStar в `/vendor/lib` нет** — только AOSP `libstagefright_softomx` |
| `vendor.media.omx` service | запущен (pid 752), но пустой |

### 1.8 Похожие случаи в интернете

- [Pastebin с Kodi-логом](https://pastebin.com/vSnPhMqP#3) — на другом MTK `c2.mtk.dvhe.dtr.decoder` **виден**. Значит проблема специфична для нашей прошивки.
- [ARM patch: Enable Codec2 AIDL HAL](https://gitlab.arm.com/arm-reference-solutions/device-profile/-/commit/2087139ed72706af0bf1851517a844e7fafe29ef.patch) — `c2.android.av1.decoder` отсутствовал в MediaCodecList, решалось AIDL HAL + размещением XML.
- [Changelog прошивки](https://raw.githubusercontent.com/Meow-prjkt/changelog/refs/heads/main/changelog.md#1) — `ro.media.xml_variant.codecs` для выбора variant XML.
- [Kodi forum: DV not working](https://forum.kodi.tv/printthread.php?tid=374979) — Kodi выбирает неверный DV-кодек (профиль не передаётся).

### 1.9 Гипотезы, которые нужно проверить

1. `MediaCodecList`/`Codec2InfoBuilder` фильтрует DV из-за `<Feature name="tunneled-playback" />`.
2. Фильтрация из-за отсутствия DV в `media_codecs_performance.xml`.
3. MTK-патч в `framework.jar` (`MediaCodecList`) или в `libmediaplayerservice.so`.
4. HIDL C2 1.1 имеет ограничение на список компонентов.
5. `libcodec2.MTK.so` при `getComponentNameList` отдаёт отфильтрованный список (хотя `emplace` показывает все).

---

## 2. Проблема скрытых функций (Deblocking и др.)

### 2.1 Что найдено

Класс `com.mediatek.twoworlds.tv.MtkTvConfig` **лежит внутри** `/system_ext/priv-app/TvServices/TvServices.apk` (и `com.trd.framework.apk`), не в framework.jar.

API (проверено рефлексией):
```java
MtkTvConfig cfg = MtkTvConfig.getInstance();           // static synchronized
int r = cfg.setConfigValue(String cfgId, int value);   // cfgId — строка!
int v = cfg.getConfigValue(String cfgId);
int minMax = cfg.getMinMaxConfigValue(String cfgId);
int en = cfg.isConfigEnabled(String cfgId);
```

Константы `com.mediatek.twoworlds.tv.common.MtkTvConfigType` — **2446 строковых полей**:
```
CFG_VIDEO_VID_DEBLOCKING         = "g_video__vid_deblocking"
CFG_VIDEO_DE_CONTOUR             = "g_video__vid_de_contour"
CFG_VIDEO_VID_DI_EDGE            = "g_video__vid_di_edge"
CFG_VIDEO_VID_DI_MA              = "g_video__vid_di_ma"
CFG_VIDEO_VID_GAMUT_MAPPING_MODE = "g_video__vid_gamut_mapping_mode"
CFG_VIDEO_VID_XVYCC              = "g_video__vid_xvycc"
CFG_VIDEO_VIBRANT_COLOR          = "g_video__vid_vibrant_color"
```

### 2.2 Коды результата

```
CFGR_OK            =  0
CFGR_CANT_INIT     = -1   ← наш результат
CFGR_NOT_INIT      = -2
CFGR_INV_ARG       = -3
CFGR_NOT_SUPPORT   = -4
CFGR_REC_NOT_FOUND = -5
CFGR_NO_ACTION     =  1
```

### 2.3 Наш результат в app_process

```
cfg CFG_VIDEO_VID_DEBLOCKING = g_video__vid_deblocking
getInstance() -> com.mediatek.twoworlds.tv.MtkTvConfig@...
setConfigValue("g_video__vid_deblocking", 1) -> -1   (CFGR_CANT_INIT)
getConfigValue("g_video__vid_deblocking") -> 1       (локально записалось)
```

В логе `TV_MtkTvConfig` **нет** записи о вызове — то есть до сервиса не дошло.

### 2.4 Причина

```
libcom_mediatek_twoworlds_tv_jni.so
dtvComRpcInit / nativeDtvComRpcInit
```

RPC-клиент к TV-сервису не поднимается в процессе `app_process` (нет Android Context / сервисной инициализации). Нужен вызов из приложения с uid system.

### 2.5 Что нужно проверить

1. Возвращает ли `setConfigValue` код `0` при вызове из нашего APK (`TvSettingsPlus`, uid system) через `DexClassLoader`.
2. Если да — какие из функций реально поддерживаются.
3. Какие значения и диапазоны корректны (через `getMinMaxConfigValue`).

---

## 3. Список функций для исследования

| Функция | Config ID | Ключ Settings.Global | Статус |
|---|---|---|---|
| **Deblocking** | `g_video__vid_deblocking` | нет | `CANT_INIT` из app_process |
| **MPEG Art Reduction** | `g_fusion_picture__mpeg_art_reduction` | нет | не проверено |
| DI Edge | `g_video__vid_di_edge` | нет | не проверено |
| DI MA | `g_video__vid_di_ma` | нет | не проверено |
| Gamut Mapping | `g_video__vid_gamut_mapping_mode` | нет | не проверено |
| xvYCC | `g_video__vid_xvycc` | нет | не проверено |
| Vibrant Color | `g_video__vid_vibrant_color` | нет | не проверено |
| DRE (Dynamic Range Expansion) | `g_video__vid_dynamic_range_expansion` | нет | не проверено |
| 4K UHD Upscaling | `g_fusion_picture__4k_uhd_upscaling` | `tv_picture_video_4k_uhd_upscaling` | `CFGR_NOT_SUPPORT` (-4) через Settings |
| Local Dimming | `g_video__vid_local_dimming` | `tv_picture_video_local_dimming` | `-1` через Settings |

**Важно:** через `Settings.Global` (`tv_*` ключи) работает только список OEM-маппинга. Всё остальное — только через `MtkTvConfig.setConfigValue` напрямую.

---

## 4. Что искать в интернете

1. `MediaCodecList` фильтрует vendor C2 компоненты — известные баги и решения (особенно HIDL 1.1 vs AIDL).
2. Как на MTK TV-устройствах включают Dolby Vision для Android-приложений (не HDMI-путь).
3. `media_codecs_performance.xml` — обязателен ли для появления компонента в MediaCodecList.
4. `<Feature name="tunneled-playback">` — влияет ли на видимость компонента в REGULAR_CODECS.
5. `C2MtkComponentStore` `getComponentNameList` — фильтрация по конфигу.
6. `MtkTvConfig` `CFGR_CANT_INIT` — как инициализировать RPC (`dtvComRpcInit`) из приложения.
7. Примеры вызова `MtkTvConfig.setConfigValue` из стороннего APK на MTK TV.
8. Deblocking / MPEG Art Reduction на MTK — как включают.

---

## 5. Материалы для изучения

| Файл | Содержание |
|---|---|
| `docs/hardware/HARDWARE-FEATURES-MAP.md` | Полная карта, разделы 5D–5H про DV |
| `docs/hardware/DISPLAY-4K-AND-UPSCALING.md` | 4K, апскейлинг, STR/AISR |
| `docs/apps/CODEX-TZ-PICTURE-SOUND-SWITCHES.md` | Раздел 2C — MtkTvConfig API |
| `docs/codex-handoff/logs/` | Логи HAL и тестов |
| `_tools/mp4_dv_probe.py` | Парсер DV-файлов |
| `_tools/ListCodecs.java` + `TryDvCodec.java` | Утилиты проверки MediaCodecList |

---

## 6. Формат ответа

1. Подтверждение/опровержение каждого факта из раздела 1.
2. Найденные в интернете материалы со ссылками.
3. Гипотеза о причине фильтрации DV + как проверить.
4. Конкретные правки для сборки прошивки (файл, строка, что изменить).
5. План проверки MtkTvConfig из APK.
6. Риски.
