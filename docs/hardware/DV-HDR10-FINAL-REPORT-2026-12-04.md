# Итоговый отчёт: Dolby Vision, HDR10+, HDR10 на FlixTone D11 (8054) — полное закрытие темы

Дата: 2026-12-04. Статус: **исследование завершено**, причина найдена и подтверждена на живом устройстве.
Документ сводит в одно место всё, что было выяснено за несколько раундов (включая работу Codex по прошивке
TCL V613 и проверку на самом проекторе), чтобы к теме можно было вернуться без перечитывания чатов.

---

## 0. Как читать этот отчёт

- Разделы 1–3 — краткий ответ и контекст.
- Разделы 4–8 — техническая суть: как устроен HDR-тракт, где стоит «замок» и почему он не открывается.
- Раздел 9 — про IMAX Enhanced.
- Раздел 10 — альтернативы (что можно сделать без лицензий) и Kodi.
- Раздел 11 — донорская прошивка TCL V613 и почему она не подходит.
- Раздел 12 — итоговые выводы и рекомендации.
- Разделы 13–16 — доказательства, артефакты, как воспроизвести, что осталось неизвестным.
- Раздел 17 — глоссарий по-простому.
- Раздел 18 — история изменений и исправления прежних ошибок.

---

## 1. Короткий ответ

| Формат | Работает? | Чего не хватает |
|---|---|---|
| **HDR10** | ✅ да | ничего, тракт полный |
| **HLG** | ✅ да | ничего |
| **HDR Vivid (CUVA)** | ✅ модуль `kdrv_hdrvivid.ko` загружен | — |
| **Dolby Vision** | ❌ нет | лицензионный бит **0x76** в подписанном `hashkey.sign` |
| **HDR10+** | ❌ нет | лицензионный бит **0x2B** в `hashkey.sign` |
| **IMAX Enhanced** | ❌ нет (пункты меню/тюнинг есть, лицензии нет) | лицензия IMAX + DTS:X IMAX; авто-детект выключен |

**Главное:** это не «не хватает библиотеки, которую можно скачать». Всё программное обеспечение на месте;
отсутствует **лицензионное разрешение**, записанное в подписанном файле `hashkey.sign` на разделе
`tvcertificate`. Оно выдаётся производителю чипа (MediaTek) по договору и проверяется в защищённой среде
(TEE). Бесплатной копии в природе нет; перенос из другой прошивки не сработает (подпись/привязка).

---

## 2. Устройство и прошивка (базовая линия)

| Параметр | Значение |
|---|---|
| Модель | FlixTone D11, machine id **8054**, «Projetor» |
| SoC | MediaTek **MT9660 / mt5873 / mt5896** (MStar mi3), AArch64 |
| Android | 13 (SDK 33), userdebug/test-keys, root (`su 0`) |
| Ядро | **5.15.189-android13-8-gd71834f686bd-dirty** |
| vermagic модулей | 5.15.189-android13-8-g69b9487e62f3-dirty SMP preempt mod_unload modversions aarch64 |
| Прошивка | **RUIOS.8054.1.0.0**, сборка 2026-09-05, gitrev `d71834f686bd…` |
| Вторая прошивка (для сравнения) | RUIOS.8054.1.0.2, сборка 2026-10-15, gitrev `a9576939dc4e…` |
| Модулей ядра в vendor | 177 (набор одинаков в 1.0.0 и 1.0.2; тела 142 из 177 различаются) |
| Экран | панель физически 3840×2160, Android UI работает как 1920×1080 (override) |
| ADB | по Wi-Fi `192.168.31.99:5555`, root есть |

---

## 3. Что именно было исследовано

1. Офлайн-разбор двух полных прошивок: `super.img` → разделы system/vendor/system_ext/product (erofs),
   `tvconfig` и `tvcertificate` (ext4), `tvservice` (ext4), `3rd_rw`, boot/vendor_boot/dtbo.
2. Разбор 177 модулей ядра: строки, символы, импорты/экспорты, релокации, ограниченный дизассемблер
   (Capstone) для `mik.ko`, `kdrv_alg.ko`, `kdrv_xc.ko`, `utpa2k.ko`, `mtk_vcu_vdec.ko`, `mtk-efuse.ko`,
   `mtk_xcalg3pty.ko`, `libcodec2.MTK.so`, `midaemon`, `libdrvIPAUTH.so`, `libhashkey_ca.so`.
3. Сравнение с телевизионной прошивкой **TCL V613** (исследование Codex, ветка
   `research/tcl-t653t01-v560-hdr` репозитория `MAX-TAC/Everycom-Cinelux-Firmware`).
4. Разбор BTF ядра (`/sys/kernel/btf/mtk_efuse`) — точная структура hashkey-состояния.
5. Живая проверка на проекторе (2026-12-04, read-only): файловая система, процессы, dmesg, HWC caps,
   настройки Kodi.

---

## 4. Как устроен HDR-тракт на этой платформе

```
Файл/HDMI → декодер (mtk-vcodec-dec / mtk-vcu-vdec) → картинка и HDR-метаданные
          → MI/CFD (mik.ko, kdrv_alg.ko, kdrv_tch_vision.ko) → tone mapping на панель
          → HWC (hwcomposer.mt5873.so) → SurfaceFlinger/Android (HdrCapabilities)
```

Ключевые элементы:

| Элемент | Назначение |
|---|---|
| `mik.ko` | медиа-ядро MStar (mik!disp, mik!video, mik!audio…), HDR-типы 0..5 |
| `kdrv_alg.ko` | цветовой движок CFD: HDR10/HLG/TMO/HDR10+/HDR Vivid, 12-точечный TMO |
| `kdrv_tch_vision.ko` | кривые ST2084 (PQ) для tone mapping |
| `kdrv_hdrvivid.ko` | HDR Vivid (китайский стандарт CUVA) |
| `mtk_xcalg3pty.ko` | реализация Dolby Vision (алгоритм DoVi) |
| `utpa2k.ko` | аудио/заводские проверки, содержит общий hashkey-провайдер для звука |
| `mtk-efuse.ko` | eFuse + **hashkey**: отдаёт биты лицензий |
| `kdrv_xc.ko` | дисплейный XC-слой, сюда регистрируется DV-интерфейс |
| `hwcomposer.mt5873.so` | сообщает Android, какие HDR-типы поддерживаются |

---

## 5. Где стоит «замок»: hashkey и лицензионная карта

### 5.1 Цепочка загрузки лицензии

```
init.fusion.rc (on post-fs) → start midaemon
  /vendor/bin/midaemon.sh → /mnt/vendor/tvservice/bin/midaemon
    читает /vendor/tvcertificate/hashkey.sign
    → HASHKEY_Verify() (TEE, libhashkey_ca.so → TZCTL_TEE_HASHKEY_VERIFY)
    → MApi_IPAUTH_Init_by_bin() (libdrvIPAUTH.so)
    → write в /proc/efuse (E_K_IPAUTH_CMD_INIT_HASHKEY)
      → mtk-efuse.ko: _ipauth_cmd_init_hashkey()
```

### 5.2 Файл лицензии

| Параметр | Значение |
|---|---|
| Путь | `/vendor/tvcertificate/hashkey.sign` (раздел `/dev/block/mmcblk0p4`, ext4) |
| Размер | **306 байт** (= `K_HASHKEY_BIN_TOTAL_SIZE` = 0x132, проверяется и в userspace, и в ядре) |
| SHA256 | `222e03a83c539774b8791a30ff036fedd1e6941ad24e296496b6d981b5651500` |
| Копии | одинакова в 3 независимых бэкапах (`d11_bk`, `PRIVATE_FACTORY`, `flixtone_backup`) и на живом устройстве |
| Рядом | `hdcp_key.bin`, `hdcp2_key.bin`, per-device `tee/*` |

### 5.3 Структура в ядре (подтверждено дважды: дизассемблером и BTF устройства)

`Stru_K_HASHKEY_info`, размер **323 байта** (BTF с устройства, `/sys/kernel/btf/mtk_efuse`):

| Смещение | Поле | Смысл |
|---:|---|---|
| `+0x000` | `_au8_BinData` (306) | копия `hashkey.sign` |
| `+0x132` | `_u8_hashkey_init_result` | 2 — идёт инициализация, **1 — готово** |
| `+0x133` | `_au8_IpCtrl` (16) | **карта лицензий IP 0..127**, копируется из `bin[0x10..0x1F]` |

Функция проверки `mtk_hashkey_check_IP_2(ip)`:

- `ip >= 0x80` → `-11`;
- `_u8_hashkey_init_result != 1` → **`-10`** (не готово), результат 0;
- иначе бит: `IpCtrl[0xF − (ip >> 3)] & (1 << (ip & 7))`.

Обёртка `mtk_hashkey_check_IP` при ошибке возвращает 0 — то есть **-10 неотличим от «нет лицензии»**.

### 5.4 Карта лицензий нашего экземпляра

Байты по смещению 0x10 файла:

```
00 00 00 08 08 00 28 43 20 00 00 03 2a f8 00 00
```

Выставлены IP: `0x13 0x14 0x15 0x16 0x17 0x19 0x1b 0x1d 0x20 0x21 0x3d 0x40 0x41 0x46 0x4b 0x4d 0x5b 0x63`.

| IP | Назначение | Бит |
|---:|---|---|
| **0x76 (118)** | **Dolby Vision** | **0** |
| **0x2B (43)** | **HDR10+** | **0** |

Результат устойчив к трактовке порядка бит: оба «нужных» байта карты равны `0x00`.

### 5.5 Где проверяются биты

Дисплейный путь (HWC/Android):

```
hwcomposer.mt5873.so → MI_DISP_GetCaps (mik.ko)
  → MApi_XC_GetChipCaps(selector 0x20000) (utpa2k.ko)
  → MDrv_XC_HDR_GetCaps → MHal_XC_HDR_GetCaps
  → mtk_hashkey_check_IP_2(0x76 для DV / 0x2B для HDR10+)
```

Декодерный путь (DV):

```
mtk-vcu-vdec.ko: _VDEC_IPICheckKey → mtk_hashkey_check_IP(0x76) → vdec_wrap_init
```
Если проверка не прошла — DV-декодер не стартует (код возврата -0x13).

HDR10/HLG в этой таблице не проверяются (типы 1 и 4 просто пишут support=1) — поэтому работают.

---

## 6. Dolby Vision: что есть в прошивке и чего нет

### 6.1 Отсутствующий файл

`/vendor/lib/modules/kdrv_dolby_vision.ko` — **отсутствует**:

- указан в `/vendor/etc/init/init.insmod.rc` (стр. 40), но файла нет;
- в `modules.load` (177 строк) и `modules.dep` записи нет;
- в `super.img` — 0 вхождений строки `kdrv_dolby_vision`;
- в `boot_a.img` — 0 вхождений;
- в прошивке 1.0.2 — тоже нет (набор модулей идентичен).

**Важно:** это НЕ доказанная причина отказа. Функционально DV-интерфейс регистрирует сам
`mtk_xcalg3pty.ko` из `init_module` (вызывает `DoVi_Init` и `KDrv_XC_RegisterDVInterface`), а в прошивке
TCL V613 этого файла тоже нет. Прежний аргумент «`MApi_DV_Init` никто не импортирует» — неверный:
это внутренний вызов, а не kernel-export.

### 6.2 Что есть

| Компонент | Детали |
|---|---|
| `mtk_xcalg3pty.ko` | 848 064 Б, sha256 `6155a2a8…`; экспортирует `MApi_DV_*` (44 функции), `KDrv_XC_RegisterDVInterface` |
| `kdrv_xc.ko` | сторона дисплея, ждёт DV-интерфейс (`fpGetUiParam`, `fpGetAPOInfo` и т.д.) |
| `mik.ko` | ioctl `GET_DOLBY_VISION_INFO`, ошибки «get dolby vision info fail» |
| `libcodec2.MTK.so` | 22 DV-декодера (`sMtkC2Decoder_DVHE_*`, `DVAV_*`), `mi_video_GetDolbyVisionInfo` |
| `media_codecs.xml` | 22 записи `c2.mtk.dv*.decoder` (MIME `video/dolby-vision`), до 4096×2304 |
| tvconfig `HDR_BIN/` | реальный конфиг DV IQ (`IDK SOC_5.0`, DM 4.0, VSVDB2, Tmax=300), LUT `DolbyVivid/Bright/Dark.bcms` (109 727 Б), `dolby.bin` 14 208 Б, целевые бины 1.4.2/1.5.1 (658 362 Б), 1.6.1.1 (14 235 Б) |
| `/vendor/firmware/DOLBY.bin` | 18 944 Б, sha256 `906234f4…`; **синтетический рисунок** (703×`01`, 124×`02`, 88×`03`, … 1×`FF`, хвост нулей), побайтово тот же в TCL V613; валидность как DV-payload не доказана |

### 6.3 Почему DV-ошибка выглядит как зелёно-фиолетовая картинка

1. нет лицензионного бита 0x76 → HWC не объявляет DV, декодер не стартует;
2. framework отбрасывает 22 DV-кодека (`MediaCodecList`: DV = 0);
3. плеер берёт обычный `c2.mtk.hevc.decoder`;
4. DV Profile 5 — это IPT-цветовое пространство; без DV-преобразования цвета превращаются
   в зелёно-фиолетовые.

---

## 7. HDR10+: что есть и чего нет

| Слой | Состояние |
|---|---|
| Код tone mapping | `kdrv_alg.ko`: `KDrv_ALG_RegisterHDR10PLUSInterface`, `KDrv_ALG_HDR10PLUS_Wrapper_*`, `MHal_Cfd_HDR10Plus_Gen12PointTmo`, `u16LUT_luma_ada_weight_HDR10_plus` — есть |
| Конфиг | `HDR.ini`: `Hdr10Plus_MovieMode`; `ConfigDefaultValue.ini`: `PictureModeForHdr10PlusModeEnable Enable=1` (общий конфиг платформы) |
| Дисплейный gate | `mtk_hashkey_check_IP_2(0x2B)` → **бит 0** → тип 4 не объявляется |
| Android | `HdrCapabilities=[2,3]`, `hdr10plus=false` |
| Producer метаданных ST 2094-40 | **не установлен** (Codex не нашёл, кто заполняет интерфейс +8/+16) — открытый вопрос |

**Практически:** HDR10+ обратно совместим с HDR10. Файлы с HDR10+ играются как HDR10; теряется только
динамическая подстройка яркости по сценам. Нелегальных «файлов» для включения нет.

---

## 8. Что показала живая проверка (2026-12-04)

Проектор по ADB, root, **только чтение**; состояние не менялось.

| Проверка | Результат |
|---|---|
| `hashkey.sign` | 306 Б, sha256 совпадает с офлайн-образом |
| `midaemon` | работает, PID 176, маркер `MI daemon prcoess start` 11.084 s |
| `mtk_efuse` | загружен (refcount 5) |
| BTF | подтвердил структуру 323 Б (`+0x000/+0x132/+0x133`) |
| `HWC Support` | `hdr10plus=false hdr10=true hlg=true dv=false` |
| `HdrCapabilities` | `[2, 3]` (HDR10, HLG) |
| dmesg DV | `KDrv_XC_Debug_GetDVVersion: dolby capability not obtained yet`; `Enable Dolby global dimming failed`; `DoVi_SetDarkDetailMode Fail`; `Enable Dolby dark detail failed` |
| аудио | `_MI_AUDIO_SetDolbyDrcMode fail`; `Unknown IP Security=ADV_NONE or ADVFUNC=DAP_EN not supported` — часть платных аудио-IP тоже не включена |

Вывод: DV-софт в системе **есть и пытается инициализироваться**, но упирается в capability/лицензию.
Прямой опрос битов 0x76/0x2B без пробника невозможен: `kptr_restrict=2`, `/proc/kcore` нет,
`/proc/<pid>/mem` закрыт, вывод `midaemon` идёт на ttyS0.

---

## 9. IMAX Enhanced — что это и как у нас

### 9.1 Что это такое

**IMAX Enhanced** — это не формат видео. Это **сертификационная программа IMAX и DTS** для бытовой техники
и контента. Она даёт три вещи:

1. **Режим картинки IMAX** — специально настроенный пресет (цвет, контраст, яркость) под фильмы IMAX.
2. **Звук DTS:X IMAX Enhanced** — расширенный звуковой формат DTS для таких фильмов.
3. **Расширенное соотношение сторон** — часть фильмов IMAX Enhanced имеет кадр выше обычного (ближе к 1.90:1),
   и телевизор/проектор умеет это корректно показывать.

То есть для пользователя это «ещё один режим картинки/звука + автоматическое распознавание
IMAX-контента». Никакого нового кодека видео там нет.

### 9.2 Что есть в нашей прошивке

| Компонент | Наличие |
|---|---|
| PQ-пресеты IMAX | в `tvconfig/bsp/common/PQ_general/Color.ini` и `OsdMapping.ini` есть слоты: режим картинки **15 = IMAX**, **HDR10/HDR10+ PIC_MODE_IMAX = 21** |
| UI в TV-настройках | `com.android.tv.settings` содержит строки **«IMAX Enhanced»**, «IMAX Auto Detected», ключи `IMAX_AUTO_DETECT_SWITCH`, `IMAX_STATUS`, `IMAX_COND_CHG` |
| Middleware | `trdmiddle.apk`: `imax_auto_detect_switch` |
| Текущая настройка | `tv_picture_video_imax_auto_detect=0` — **авто-детект выключен** |
| Аудио-лицензия | `utpa2k.ko`: «Hash Key Check DTSX IMAX Enhanced Fail, no DTSX IMAX Enhanced license!!»; флаг `g_bSupportDTSXIMAXEnhaned` |
| Видео-capability | `kdrv_xc`/XC: `MHal_XC_IsSupportIMAXEnhanced`, `E_XC_SUPPORT_IMAX_ENHANCED` |

### 9.3 Итог по IMAX

Функция **заготовлена в прошивке** (тюнинг, меню, авто-детект), но **лицензии IMAX Enhanced у устройства,
похоже, нет**: аудио-проверка прямо пишет «no DTSX IMAX Enhanced license», авто-детект выключен,
а сертификация IMAX — отдельный платный договор. Практически: пункт может быть виден/скрыт в меню,
но настоящий IMAX-режим с распознаванием контента и DTS:X IMAX работать не будет.
Это та же история, что DV/HDR10+: софт есть, разрешения нет.

---

## 10. Альтернативы без лицензий (что реально работает)

Это законные открытые проекты; они **не включают DV на проекторе**, а пересчитывают картинку в HDR10 —
то есть дают нормальный просмотр DV-файлов.

| Инструмент | Что делает |
|---|---|
| **libdovi** (внутри Kodi) | открытая реализация разбора DV-метаданных (RPU); в Kodi 21 включает режим совместимости |
| **dovi_tool** (quietvoid) | конвертация DV Profile 5/7 → Profile 8.1 (HDR10), работа с RPU |
| **mpv + libplacebo** | программный плеер: DV reshaping + **HDR10+ динамические метаданные** → tone mapping → вывод HDR10 по HDMI |
| **hdr10plus_tool** | извлечение/вставка HDR10+ метаданных в файлы |

### Kodi на нашем проекторе

- Установлен **Kodi 21.3** (armeabi-v7a), в `libkodi.so` есть libdovi:
  строки `dovi_convert_rpu_with_mode`, `Dolby Vision compatibility mode enabled`, `Profile 5 RPU`.
- В настройках: `videoplayer.convertdovi = false` — **режим совместимости выключен**.
- Включить: **Настройки → Плеер → Видео → «Совместимость с Dolby Vision»**.
- После включения DV-файлы (Profile 5/8) должны играться как HDR10 с нормальными цветами.

Ограничения:
- DRM-контент (Netflix, онлайн-кинотеатры) так не переделать;
- Profile 7 (два слоя) может требовать отдельной конвертации `dovi_tool`;
- HDR10+ на самом проекторе не появится — только как HDR10 (или через mpv на ПК с динамическим tone mapping).

---

## 11. Донорская прошивка TCL V613

| Параметр | TCL V613 | Наш 8054 |
|---|---|---|
| Android | 14 (SDK 34) | 13 (SDK 33) |
| Ядро | 5.15.180-android14-11 | 5.15.189-android13-8 |
| `module_layout` CRC | `b82e8f7b` | `bc2f56fa` |
| DV API | `KDrv_XC_ALG_3PTY_DOVI_*` + `mtktv-public-if.ko` | `KDrv_XC_RegisterDVInterface` |
| Стек | `mtk_xcalg`, `mtk-pq`, `mediatek-drm-tv`, `audio-ipauth.ko`, раздельные MI HAL | `utpa2k`, `midaemon`, `mtk-efuse` hashkey |

Вывод: **как донор `.ko` не подходит** (ABI/CRC/API), **как источник лицензии — тоже**
(`hashkey.sign` подписан и проверяется в TEE). Полезен только как справочник архитектуры.

---

## 12. Итоговые выводы и рекомендации

1. **DV и HDR10+ на этом проекторе включить нельзя легально.** Не хватает не файлов, а лицензионных битов
   в подписанном ключе; бесплатно их не получить.
2. **Обход не рассматривается**: это взлом платной функции (нарушение лицензии/закона), плюс риск
   «кирпича» и всё равно нет гарантии, что заработает (нет `kdrv_dolby_vision.ko`, DV-payload сомнителен).
3. **HDR10/HLG работают** — это основной режим для HDR-контента.
4. **HDR10+ контент смотреть можно** — он играется как HDR10 (обратная совместимость).
5. **DV-файлы можно смотреть нормально** через Kodi 21.3 с включённой «совместимостью с Dolby Vision»
   (libdovi пересчитает в HDR10) или через `dovi_tool`/mpv на ПК.
6. **IMAX Enhanced** — сертификация IMAX+DTS, у нас не лицензирована; пункты в прошивке есть, но
   фактически не работает.
7. **Дальнейшие действия:** не искать лицензию/донора, не лезть в `tvcertificate`/AVB; при желании —
   проверить качество HDR10 и работу конвертации DV в Kodi. Если нужен настоящий DV — только другое
   устройство с DV-лицензией.
8. **Что осталось неизменным:** прошивка и настройки устройства не модифицировались.

---

## 13. Доказательства и контрольные суммы

### 13.1 Модули (vendor 1.0.0)

| Модуль | Размер | sha256 |
|---|---|---|
| `kdrv_alg.ko` | 2 735 448 | `2c7368137749ec406de1e318c5cada32f32eeb547901ddd535e3dbe6d1c57997` |
| `kdrv_xc.ko` | 2 886 720 | `d9a541e0e6df04a184c8cdeed2a7e10457c70f881824b1ebdf149272e5c4ef02` |
| `kdrv_tch_vision.ko` | 162 960 | `4d20dfa5efbde6aca9a8ce4f20734d7aeb50fae9a45bb2f072cec17b0ed0535a` |
| `kdrv_hdrvivid.ko` | 49 712 | `4a98443725061eb12aeb81bcbf2fdcd228479372fe7d5104ca21ab7c4dc2884e` |
| `mtk_xcalg3pty.ko` | 848 064 | `6155a2a8580f31e689239417a26d0cfdd3503b3fce52bedaed2157b7e5473d3d` |
| `mik.ko` | 14 838 568 | `2d647518829c5f0706d995793c22d1a88043323ef64f3a775ef7256e32a9fd00` |
| `kdrv_mfc_sys.ko` | 2 057 368 | `edd8ea269aca9e98ebe795507289ba59d43efcddb09c9ea6703196615075f89a` |
| `kdrv_ldm_sys.ko` | 311 920 | `88135106ee810159d3f833568baa7e532c3d1620b4ec0b37c5b44bebf9e17026` |
| `utpa2k.ko` | 27 975 816 | `fe0c9385f296c9743a43cd164d00bf75ba771cb9d83fc432ce3357f14e3265db` |
| `mtk-vcu-vdec.ko` | — | `13f393e572f68e51750a294e4b060edf5850f86472bfd15a272c8e7e7e8d33d7` |
| `mtk-efuse.ko` | 113 696 | (см. локальный образ; совпадает в 1.0.0/1.0.2) |
| `libcodec2.MTK.so` | 918 744 | (vendor/lib) |

### 13.2 Файлы

| Файл | Размер | sha256 |
|---|---|---|
| `/vendor/firmware/DOLBY.bin` | 18 944 | `906234f43b55adbf430323b314fa6a375bb12b6d4482dcf98440bdc5f4521717` |
| `/vendor/tvcertificate/hashkey.sign` | 306 | `222e03a83c539774b8791a30ff036fedd1e6941ad24e296496b6d981b5651500` |

### 13.3 Дампы с устройства (2026-12-04)

- `HWC Support: wideColorGamut=false hdr10plus=false hdr10=true hlg=true dv=false metadata=3`
- `HdrCapabilities{mSupportedHdrTypes=[2, 3], …}`
- dmesg: см. раздел 8.

---

## 14. Артефакты и где всё лежит

### 14.1 Рабочая папка проекта (`C:\Users\a804483\Documents\deepseek-harness\Flixtone d11`)

| Путь | Содержимое |
|---|---|
| `FlixTone_8054_Backup/super.img` | полный super 1.0.0 (2 225 078 272 Б) |
| `flixtone_backup/partitions/*` | разделы устройства (super, tvconfig, tvcertificate, tvservice, 3rd_rw…) |
| `d11_bk/` | ещё один бэкап (в т.ч. `tvcertificate.img`, `tvconfig_a.img`) |
| `_tmp_hdr/vendor/vendor_a/` | распакованный vendor 1.0.0 (erofs) |
| `_tmp_hdr/vendor_dump/vendor_a/` | распакованный vendor 1.0.2 |
| `_tmp_hdr/tvconfig_hdr/` | HDR-конфиги и DV LUT/бины из `tvconfig` |
| `_tmp_hdr/tvcert/` | `hashkey.sign`, `hdcp_key.bin`, `hdcp2_key.bin` |
| `_tmp_hdr/tvservice/` | `midaemon`, `libdrvIPAUTH.so`, `libhashkey_ca.so` |
| `_tmp_hdr/btf_mtk_efuse` | BTF модуля `mtk-efuse` с устройства |
| `_tmp_hdr/device_20261204/` | `dmesg.txt`, `key_facts.txt`, `dv_messages.txt` |
| `_tmp_hdr/armdis.py`, `dis_efuse.py`, `scan.py`, `img_hashkey_scan.py` и др. | скрипты разбора |
| `_diag/` | старые дампы: `dumpsys_display.txt`, `dumpsys_surfaceflinger.txt`, `media_codecs.xml`, `c2list.log`, `dvprobe/` |
| `_cmp/` | сравнение 1.0.0/1.0.2: деревья файлов, tsv, `erofs.py`, `ext4_*` |

### 14.2 GitHub

- **Основной отчёт:** https://github.com/MAX-TAC/Flixtone-D11-Platform/blob/main/docs/hardware/DOLBY-VISION-AND-HDR10-COMPONENTS.md
- **Продолжение/разбор Codex и донора:** https://github.com/MAX-TAC/Flixtone-D11-Platform/blob/main/docs/hardware/DV-HDR-CONTINUATION-AND-TCL-DONOR-REVIEW.md
- **Проверка на устройстве:** https://github.com/MAX-TAC/Flixtone-D11-Platform/blob/main/docs/hardware/DEVICE-CHECK-2026-12-04.md
- **Исследование TCL (Codex):** https://github.com/MAX-TAC/Everycom-Cinelux-Firmware/blob/research/tcl-t653t01-v560-hdr/research/TCL_T653T01_V613/STAGE3_HDR_CAPABILITY_GATES.md
- Ветка Codex: `research/tcl-t653t01-v560-hdr`, HEAD `7f0478db`; там же `reports/stage3/GATE_CHAIN_AUDIT.json`, `STAGE3_EVIDENCE.zip`.

---

## 15. Как воспроизвести

### 15.1 Офлайн

1. Распаковать `super.img` (lp/erofs) → vendor/system; для erofs использовать `dump.erofs`/`extract.erofs`
   (под Windows запускать вне песочницы, Cygwin требует именованных каналов).
2. `tvconfig`/`tvcertificate` — ext4; читать Python-библиотекой `_pylibs/ext4`.
3. Строки/символы/релокации модулей: `elf_static.py` (из ветки Codex) + Capstone 5.0.7;
   дизассемблер AArch64/ARM32 — `_tmp_hdr/armdis.py`, `_tmp_hdr/dis_efuse.py`.
4. BTF: `adb shell su 0 cat /sys/kernel/btf/mtk_efuse > /data/local/tmp/x`, `adb pull`, затем парсер
   (split BTF: `BASE_CNT=0x1f470`, `BASE_STR=0x22e8cf`).

### 15.2 На устройстве (только чтение)

```bash
adb connect 192.168.31.99:5555
adb shell su 0 sha256sum /vendor/tvcertificate/hashkey.sign
adb shell su 0 ls -l /vendor/tvcertificate/
adb shell logcat -b all -d | grep -aiE "mi_daemon|HASHKEY|IPAUTH"
adb shell su 0 dmesg | grep -aiE "dolby|DoVi|dvversion|global dimming|dark detail"
adb shell dumpsys SurfaceFlinger | grep -a "HWC Support"
adb shell dumpsys display | grep -a hdrCapabilities
adb shell getprop | grep -iE "hdr|dolby"
adb shell settings get global tv_picture_video_imax_auto_detect
```

Kodi: настройка `videoplayer.convertdovi` в
`/sdcard/Android/data/org.xbmc.kodi/files/.kodi/userdata/guisettings.xml`.

---

## 16. Что осталось неизвестным (границы исследования)

1. Не измерен результат TEE-верификации `hashkey.sign` на конкретном экземпляре (нужен пробник или
   efuse-debug + перезагрузка). Но это не влияет на вывод: биты 0x76/0x2B в файле равны 0.
2. Не установлена точная роль `kdrv_dolby_vision.ko` (файла нет; в TCL его тоже нет).
3. Не доказана валидность `DOLBY.bin` как DV-payload (похоже на генерируемую заглушку).
4. Не найден producer метаданных HDR10+ (ST 2094-40) — возможно, он есть в другой части стека;
   для Android-пути это уже не важно из-за gate 0x2B.
5. Не проверялось, может ли вендор выдать лицензию отдельно (это вопрос к Ruijiang/MediaTek, не к прошивке).
6. Не измерялись реальные нитсы панели и качество HDR10 tone mapping (отдельная тема калибровки).

---

## 17. Глоссарий (по-простому)

- **HDR10** — базовый HDR: яркость/цвета заданы один раз для всего фильма. Бесплатный стандарт.
- **HLG** — HDR для телевещания; тоже бесплатный.
- **HDR10+** — HDR10 с «подсказками» для каждой сцены (динамические метаданные). Формально без отчислений,
  но требует сертификации; в чипе включается отдельным битом.
- **Dolby Vision** — платный HDR-формат Dolby: свои метаданные и 12-битная обработка; лицензия на устройство.
- **IMAX Enhanced** — сертификация IMAX+DTS: режим картинки + звук DTS:X IMAX + расширенный кадр.
- **hashkey** — подписанный «ключ лицензий» устройства, который ядро читает при загрузке.
- **TEE** — защищённая часть чипа, где проверяется подпись ключа.
- **libdovi / dovi_tool** — открытые инструменты разбора DV-метаданных и конвертации в HDR10.
- **BTF** — служебное описание структур ядра; по нему мы сверили строение hashkey-структуры.

---

## 18. История изменений и исправления

- 2026-12-01…02: первые попытки объяснить DV (MIME, secure-only, кэш плеера) — **закрыты как неверные**.
- 2026-12-02: root-cause «нет `kdrv_dolby_vision.ko`» + «DOLBY.bin — заглушка 0x01» — **частично неверно**
  (см. ниже).
- 2026-12-04 (Codex, TCL V613): исправлено — DV-интерфейс регистрируется из `init_module`;
  `DOLBY.bin` не сплошная 0x01; модуль `kdrv_dolby_vision.ko` не обязателен; ABI TCL несовместим.
- 2026-12-04 (наше продолжение): найдена цепочка `midaemon → hashkey.sign → TEE → /proc/efuse`;
  разобрана структура ядра, карта лицензий, биты 0x76/0x2B = 0; проверено на устройстве; найден libdovi
  в Kodi; описан IMAX Enhanced.
- **Исправления прежних ошибок:**
  1. «`DOLBY.bin` целиком из 0x01» — **неверно**: 703 байта 0x01, далее серии (синтетический рисунок).
  2. «Не хватает ровно модуля `kdrv_dolby_vision.ko`» — **неполно**: причина — лицензионный gate;
     модуля нет и в TCL.
  3. «`MApi_DV_Init` никто не импортирует» — **несостоятельно**: внутренний вызов, не kernel-export.
  4. «Все 177 `.ko` побитово одинаковы» — **неверно**: 142 из 177 отличаются.

---

*Документ подготовлен по результатам офлайн-разбора прошивок, исследования Codex (TCL V613) и живой
проверки проектора. Ключи/TEE не извлекались, устройство не модифицировалось, лицензии не обходились.*
