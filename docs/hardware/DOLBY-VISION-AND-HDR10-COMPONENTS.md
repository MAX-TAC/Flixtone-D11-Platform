# Dolby Vision и HDR10 на FlixTone D11 (8054): что именно отсутствует

Дата: 2026-12-04
Устройство: FlixTone D11, `ro.rjpj.machine.id=8054`, MTK mt5873/mt5896 (Pentonic 700), Android 13 (SDK 33), ядро `5.15.189-android13-8-gd71834f686bd-dirty`
Метод: разбор образов прошивки (`super.img` → erofs vendor/system, ext4 `tvconfig`/`3rd_rw`), анализ строк 177 модулей ядра, сверка с системными дампами устройства от 2026-11-23 и логами Kodi от 2026-12-01. Устройство в этом раунде не подключалось — все выводы по образам и ранее снятым дампам.

Исследованы две прошивки, набор модулей ядра у них идентичен:

| Прошивка | Сборка | gitrev |
|---|---|---|
| RUIOS.8054.1.0.0 (установлена) | 2026-09-05 | `d71834f686bd…` |
| RUIOS.8054.1.0.2 (для сравнения) | 2026-10-15 | `a9576939dc4e…` |

---

## 1. Главный вывод

| Формат HDR | Статус в прошивке | Чего не хватает | Включается настройкой? |
|---|---|---|---|
| **HDR10** | **Поддерживается** (`hdr10=true`, тип 2 в `HdrCapabilities`) | ничего — тракт полный | — |
| **HLG** | Поддерживается (`hlg=true`, тип 3) | ничего | — |
| **Dolby Vision** | **Отключён лицензией** (`dv=false` в HWC) | лицензионный бит **0x76** в подписанном `hashkey.sign` (TEE) | **нет** |
| **HDR10+** | Код/конфиг есть, но Android не заявляет (`hdr10plus=false`, типа 4 нет) | лицензионный бит **0x2B** в `hashkey.sign` | нет |
| **HDR Vivid (CUVA)** | Поддерживается модулем `kdrv_hdrvivid.ko` | — | — |

Ключевая фраза: **Dolby Vision и HDR10+ не «сломаны» — их отключает лицензионная карта (раздел 8); HDR10/HLG при этом полноценно поддержаны.**

---

## 2. Dolby Vision: конкретно каких компонентов не хватает

### 2.1 Отсутствует один исполняемый компонент — модуль ядра `kdrv_dolby_vision.ko`

Доказательства (все проверяемы в образе vendor, sha256 образа `vendor_a` 1.0.0: `d6b6454e342fe5b0…`):

1. `/vendor/etc/init/init.insmod.rc`, строка 40 — модуль **указан в списке загрузки**:
   ```
   exec_background u:r:vendor_modprobe:s0 -- /vendor/bin/modprobe -d /vendor/lib/modules \
       i2c-mt5896.ko i2c-gpio.ko i2c-dev.ko mdrv-system.ko  kdrv_xc.ko xcker.ko  kdrv_alg.ko kdrv_dolby_vision.ko mtk_xcalg3pty.ko mdrv_ldm.ko kdrv_ldm_sys.ko mt5896_mailbox_mexico.ko \
       ...
   ```
2. В `/vendor/lib/modules/` — 177 файлов `.ko`; `kdrv_dolby_vision.ko` среди них **нет**. Есть: `kdrv_alg`, `kdrv_xc`, `kdrv_platform`, `kdrv_tch_vision`, `kdrv_hdrvivid`, `kdrv_mfc_sys`, `kdrv_ldm_sys`, `mtk_xcalg3pty`, `mik`.
3. В сгенерированном `/vendor/lib/modules/modules.load` (177 строк) `kdrv_dolby_vision.ko` **отсутствует**; в `modules.dep` записи о нём тоже нет.
4. На устройстве (прошлый раунд) `lsmod` модуль не показывал.
5. В `super.img` (2 225 078 272 байт) — **0 вхождений** строки `kdrv_dolby_vision`; в `boot_a.img` — тоже 0.
6. В прошивке **1.0.2** набор модулей побитово тот же (сравнение списков: 0 расхождений), модуля DV там тоже нет. Это не «потеряли в одной сборке», а решение вендора.

### 2.2 При этом весь остальной код и данные Dolby Vision в прошивке ЕСТЬ

| Компонент | Где | Что внутри |
|---|---|---|
| `mtk_xcalg3pty.ko` (848 064 Б) | `/vendor/lib/modules/` | собственно алгоритм Dolby: экспортирует **44** функции `MApi_DV_*` (`Init`, `Dm`, `Composer`, `Composer_Dm`, `Parser_ST2094`, `Get3dlut`, `Set3dlut`, `SetUiVal`, `UpdateAPOInfo`, `GetCapabilityInfo`, …), импортирует `KDrv_XC_RegisterDVInterface`. Строки: `DoVi_ParserSt2094`, `DoVi_Composer_Dm`, `[DolbyAlg]`, `DoVi_DmFrameDeCalculate` |
| `kdrv_xc.ko` (2 886 720 Б) | `/vendor/lib/modules/` | сторона дисплейного пайплайна; ждёт DV-интерфейс: проверки `Dolby Interface fpGetUiParam is NULL!!!`, `fpGetAPOInfo`, `fpSwCrc32` и т.д., вызовы `MApi_DV_*` |
| `mik.ko` (14 838 568 Б) | `/vendor/lib/modules/` | ioctl `MI_DEV_IOC_VIDEO_INNER_GET_DOLBY_VISION_INFO`, ошибки `get dolby vision info fail`, лог `HDR Dolby type:[%d]` |
| `libcodec2.MTK.so` (918 744 Б) | `/vendor/lib/` | 22 DV-декодера `sMtkC2Decoder_DVHE_*`/`DVAV_*`, вызовы `mi_video_GetDolbyVisionInfo`, `MsVdec_CheckSupportDolbyVision` |
| `/vendor/etc/media_codecs.xml` | | 22 записи `c2.mtk.dv*.decoder` (MIME `video/dolby-vision`), лимит 4096×2304 |
| DV-конфиги и LUT | `/vendor/tvconfig/bsp/common/HDR_BIN/` | `dolby_factory.cfg` — настоящий конфиг DV IQ: `IDK_Version = SOC_5.0`, `vsvdb_dm_version = 4.0`, `Tmax=300`, профили Dark/Bright/Vivid, `SupportsPrecisionRendering=1`; LUT `DolbyVivid/Bright/Dark.bcms` по 109 727 Б; `GMLUT…bcms` 29 664 Б; `dolby.bin` 14 208 Б; target-бины DV 1.4.2/1.5.1 (658 362 Б) и 1.6.1.1 (14 235 Б) |

**Важное уточнение (2026-12-04, по итогам этапов 2–3 исследования TCL V613 и повторного дизассемблирования).**
Прежняя формулировка «не хватает ровно одного модуля» **неверна**. Дизассемблирование `init_module` в `mtk_xcalg3pty.ko`
показало: модуль сам вызывает `DoVi_Init` и регистрирует DV-интерфейс через `KDrv_XC_RegisterDVInterface`;
аргумент «`MApi_DV_Init` никто не импортирует» несостоятелен — это внутренний вызов, а не kernel-export.
Отсутствие файла `kdrv_dolby_vision.ko` — факт, но не доказанная причина отказа: в прошивке TCL V613
этого имени тоже нет, а функциональный эквивалент реализован иначе. Истинная причина — лицензионный gate
(см. раздел 8): в подписанном `hashkey.sign` биты Dolby Vision (IP 0x76) и HDR10+ (IP 0x2B) равны 0.

### 2.3 Данные DV 5.0 (`DOLBY.bin`)

`/vendor/firmware/DOLBY.bin`, 18 944 Б,
sha256 `906234f43b55adbf430323b314fa6a375bb12b6d4482dcf98440bdc5f4521717`;
побайтово совпадает с `/vendor/tvconfig/bsp/common/HDR_BIN/5.0.0.0/DOLBY.bin`.

**Исправление прежнего утверждения:** файл **не** «целиком из `0x01`». Реальная структура — синтетические
серии одинаковых байт: `703×0x01, 124×0x02, 88×0x03, 70×0x04, …`, далее единичные `0x40, 0x80, 0xC0, 0xFF`
и хвост нулей (всего 1943 серии, встречаются все 256 значений). То есть это **не константная заливка**, но и
**не подтверждённый Dolby-payload** — по структуре это генерируемая заглушка. Тот же файл побайтово лежит
в прошивке TCL V613, то есть он не отличает наш проектор от телевизора с работающим DV.

> Уточнение к `DV-ROOT-CAUSE.md`: утверждение о заглушках «в HDR_BIN/1.4.2, 1.5.1, 1.6.1.1, 5.0.0.0»
> тоже неточно: неконстантная заливка только у `DOLBY.bin` (18 944 Б); файлы `1.4.2/dolby.bin` и `1.5.1/dolby.bin`
> (658 362 Б) и `1.6.1.1/dolby.bin` (14 235 Б) содержат иные данные.

### 2.4 Цепочка отказа (почему в плеерах зелёно-фиолетовая картинка)

```
нет kdrv_dolby_vision.ko
  → kdrv_xc не получает DV-интерфейс (fp* = NULL)
  → mik: ioctl GET_DOLBY_VISION_INFO не отдаёт профили
     (прямая проба под root: {"opened":true,"ioctl_rc":0,"supported_profiles":0})
  → C2 HAL не публикует DV-компоненты как доступные
  → MediaCodecList отбрасывает все 22 DV-кодека (DV: 0)
  → createByCodecName("c2.mtk.dvhe.*") → NAME_NOT_FOUND
  → Kodi: GetDolbyVisionCapabilities → MediaCodec: false
  → fallback на c2.mtk.hevc.decoder
  → Profile 5 (IPT) декодируется как обычный HEVC → зелёно-фиолетовая картинка
```

Записи `C2MtkComponentStore: emplace: [0x205]c2.mtk.dvhe.der.decoder … [0x212]…` в логе есть — HAL их регистрирует, но framework отбрасывает из-за отсутствия подтверждённой аппаратной поддержки.

### 2.5 Восстановление DV

Нужен **ровно один** модуль `kdrv_dolby_vision.ko`, собранный под:

- ядро `5.15.189-android13-8` (ядро устройства: `5.15.189-android13-8-gd71834f686bd-dirty`);
- vermagic совместимый с остальными MStar-модулями: `5.15.189-android13-8-g69b9487e62f3-dirty SMP preempt mod_unload modversions aarch64`;
- тот же чип (mt5896/mt5873, Pentonic 700).

Плюс лицензионное разрешение (см. раздел 8): подписанный `hashkey.sign` с битами DV/HDR10+.
Риски: `insmod -f` при несовпадении vermagic (повреждение памяти/краш), привязка лицензии к TEE/железу.
Практический вывод: **включить DV правкой XML/настройками невозможно**; донорский модуль сам по себе
проблему не решает — нужен ещё и действующий лицензионный бит, который проверяется в TEE.

---

## 3. HDR10: НЕ отсутствует

### 3.1 Что говорит сама система (снято с устройства)

`_diag/2026-11-23/dumpsys_surfaceflinger.txt:263`:

```
HWC Support: wideColorGamut=false hdr10plus=false hdr10=true hlg=true dv=false metadata=3
```

`_diag/2026-11-23/dumpsys_display.txt:26`:

```
hdrCapabilities HdrCapabilities{mSupportedHdrTypes=[2, 3], mMaxLuminance=500.0, mMaxAverageLuminance=500.0, mMinLuminance=0.0}
```

Типы Android `HdrCapabilities`: 1 = Dolby Vision, **2 = HDR10**, **3 = HLG**, 4 = HDR10+.
Kodi в логе 2026-12-01: `CAndroidUtils: Display supported HDR types: HDR10 HLG`.

Итог: на уровне дисплея **HDR10 и HLG включены**; `dv=false` (DV) и `hdr10plus=false` (HDR10+).

### 3.2 Компоненты HDR10 в прошивке — все на месте

| Слой | Компонент | Статус |
|---|---|---|
| Декодирование | `mtk-vcodec-dec.ko`, `mtk-vcu-vdec.ko`, `c2.mtk.hevc.decoder` (HEVC Main10, 4096×2304@60) | есть |
| Обработка HDR/PQ | `kdrv_alg.ko` (CFD: HDR10 TMO, 12-point TMO, HLG, ST2084, HDR10+ wrapper `KDrv_ALG_RegisterHDR10PLUSInterface`), `kdrv_tch_vision.ko` (кривые ST2084→OETF, EOETF), `mik.ko` (типы HDR `0:sdr 1:hdr10 2:dolby 3:tch 4:hlg 5:hdr10+`), `mtk_xcalg3pty.ko` | есть |
| Данные тонмаппинга | `/vendor/tvconfig/bsp/common/HDR/HDR.ini` — секции `[hdr10_level]`, `[hlg_level]`, `[tone_mapping]` (256-точечная TMO-кривая, `PanelMaxLum=3405`, `PanelGamma=22`), `[technicolor]`; `HDR_HW2.ini` | есть, заполнены |
| PQ-таблицы | `/vendor/tvconfig/bsp/chip/pq/`: `Main.bin` 963 380 Б, `Main_Ex.bin` 569 940 Б, `Main_TMO.bin` 16 212 Б, `TMO.bin` 3 796 Б, `Sub.bin` 214 868 Б | есть, заполнены |
| HDMI HDR | `/vendor/tvconfig/bsp/common/EDID_BIN/Mstar_EDID*_v2.1_4K_2K_3D_HDR*.bin`; `edid_cfg.ini`: `HDMI_EDID_File_2_1 = "Mstar_EDID*_v2.1_4K_2K_3D_HDR_freesync.bin"` | есть |
| Настройки/UI | `ConfigDefaultValue.ini`: `[PictureModeForHdr10ModeEnable] Enable=1`, секции `PictureModeHDR10`, `BacklightHDR10`, `ContrastHDR10`… | есть |

### 3.3 Почему для HDR10 не нужна отдельная «библиотека»

HDR10 — открытый формат (SMPTE ST 2086 + PQ ST 2084) без лицензионных отчислений, поэтому он реализован прямо в PQ-движке MTK: детект HDR-типа и тонмаппинг в `mik.ko`/`kdrv_alg.ko`, кривые — в `kdrv_tch_vision.ko`, таблицы — в `tvconfig`. Отдельного `.so`/`.ko`, как у Dolby Vision, в системе нет и не требуется. Поэтому «компоненты HDR10» действительно лежат в том же дереве `/vendor/tvconfig` (`HDR`, `HDR_BIN`, `pq`), что и DV, — но, в отличие от DV-драйвера, они на месте и заполнены рабочими данными.

### 3.4 HDR10+ — код есть, но Android его не заявляет

- HWC: `hdr10plus=false`; в `HdrCapabilities` нет типа 4 → приложения (Kodi, Vimu и т.д.) видят только HDR10/HLG.
- При этом в прошивке: `kdrv_alg.ko` содержит `KDrv_ALG_RegisterHDR10PLUSInterface`, `KDrv_ALG_HDR10PLUS_Wrapper_*`, `MHal_Cfd_HDR10Plus_Gen12PointTmo`, `u16LUT_luma_ada_weight_HDR10_plus`; `HDR.ini` содержит `Hdr10Plus_MovieMode`; `ConfigDefaultValue.ini` — `[PictureModeForHdr10PlusModeEnable] Enable=1`.
- Вывод: тракт HDR10+ в прошивке предусмотрен, но на уровне Android-дисплея не объявлен. На каком именно слое он отключён (HWC HAL / panel caps) — требует отдельного теста на устройстве с HDR10+ контентом.

---

## 4. Где физически лежат компоненты (карта)

| Путь | Что это | Статус для DV / HDR10 |
|---|---|---|
| `/vendor/lib/modules/` | драйверы обработки видео/дисплея | `kdrv_alg`, `kdrv_xc`, `kdrv_platform`, `kdrv_tch_vision`, `kdrv_hdrvivid`, `kdrv_mfc_sys`, `kdrv_ldm_sys`, `mtk_xcalg3pty`, `mik` — есть; **`kdrv_dolby_vision.ko` — нет** |
| `/vendor/etc/init/init.insmod.rc` | список загрузки модулей | DV-модуль вписан, файла нет (modprobe молча пропускает) |
| `/vendor/firmware/DOLBY.bin` | payload DV | 18 944 Б, заглушка `0x01` |
| `/vendor/lib/libcodec2.MTK.so` | C2-декодеры | 22 DV-компонента скомпилированы, но фильтруются |
| `/vendor/etc/media_codecs.xml` | декларация кодеков | 22 DV-записи есть |
| `/vendor/tvconfig/bsp/common/HDR/` | `HDR.ini` (HDR10/HLG/TMO), `DOLBY_FACTORY.cfg`, `DOLBY_USER.cfg` | HDR10 — рабочие данные; DV-конфиг — рабочий |
| `/vendor/tvconfig/bsp/common/HDR_BIN/` | DV-данные: `dolby*.bin`, `*.bcms` LUT, версии 1.4.2/1.5.1/1.6.1.1/5.0.0.0 | конфиги/LUT/старые бины — настоящие; `DOLBY.bin` 5.0 — заглушка |
| `/vendor/tvconfig/bsp/chip/pq/` | PQ/TMO-таблицы | заполнены |
| `/vendor/tvconfig/bsp/common/EDID_BIN/` | HDMI EDID (в т.ч. HDR) | есть |
| `/data/vendor/3rd_rw/dolby_vision_iq/dolby_user.cfg` | пользовательский DV-конфиг | каталог на разделе `3rd_rw` существует, файла нет (пусто) |

---

## 5. Как перепроверить (без перепрошивки)

```bash
adb shell dumpsys SurfaceFlinger | grep -a "HWC Support"
# ожидаем: wideColorGamut=false hdr10plus=false hdr10=true hlg=true dv=false metadata=3

adb shell dumpsys display | grep -a hdrCapabilities
# ожидаем: mSupportedHdrTypes=[2, 3]  (HDR10, HLG)

adb shell ls /vendor/lib/modules | grep -E "dolby|hdr"
# ожидаем: только kdrv_hdrvivid.ko; dolby — пусто

adb shell cat /proc/modules | grep -E "kdrv|dolby"
# ожидаем: kdrv_alg, kdrv_xc, kdrv_tch_vision, kdrv_hdrvivid, mtk_xcalg3pty; dolby — нет

adb shell "head -c 16 /vendor/firmware/DOLBY.bin | od -An -tx1"
# ожидаем: 01 01 01 01 01 01 01 01 01 01 01 01 01 01 01 01

adb shell "ls -l /vendor/tvconfig/bsp/common/HDR_BIN/"
# ожидаем: dolby.bin, DOLBY.bin, *.bcms, каталоги версий

su 0 /data/local/tmp/dvprobe
# ожидаем: {"opened":true,"ioctl_rc":0,"supported_profiles":0,...}
```

Проверка HDR10 на практике: включить HDR10-файл (HEVC Main10 + ST 2086) в Kodi и смотреть `adb logcat | grep -aiE "hdr|MI_CFD|HDR type"` — в строке `HDR Type Change` должен появиться тип `1` (hdr10). Для HDR10+ — файл с динамическими метаданными (тип `5`), оценить картинку и лог.

---

## 6. Ответы на поставленные вопросы

**Каких библиотек не хватает?**
Для Dolby Vision — **ни одной пользовательской библиотеки**: алгоритм DV есть в `mtk_xcalg3pty.ko`, интерфейс
регистрируется, DV-кодеки скомпилированы. Не хватает **лицензионного разрешения** — в подписанном
`hashkey.sign` (раздел `tvcertificate`) бит Dolby Vision (IP 0x76) равен 0 (раздел 8). Отсутствие файла
`kdrv_dolby_vision.ko` — отдельный факт, но не доказанная причина.

**Почему конкретно не работает?**
Лицензионный gate: `mik`/`kdrv_xc` запрашивают `mtk_hashkey_check_IP_2(0x76)` → бит 0 → DV-возможности
обнуляются; DV-декодер не проходит `_VDEC_IPICheckKey(0x76)` и не стартует → `supported_profiles=0` →
framework отбрасывает 22 DV-кодека → плеер декодирует DV-поток обычным HEVC-декодером без DV-преобразования
→ зелёно-фиолетовая картинка (Profile 5 IPT).

**HDR10 тоже отсутствует?**
Нет. `hdr10=true`, `HdrCapabilities=[2,3]`, Kodi видит «HDR10 HLG», все компоненты (декодер, PQ-движок, TMO-кривые, таблицы, HDR-EDID, настройки) на месте и заполнены. В цепочке HDR10/HLG hashkey не проверяется — поэтому работает.

**Компоненты HDR10 лежат там же, где DV?**
Физически — да, в том же дереве `/vendor/tvconfig/bsp/common/HDR*` и `/vendor/tvconfig/bsp/chip/pq`; HDR10-часть рабочая, а DV/HDR10+ упираются в лицензионные биты 0x76/0x2B.

**HDR10+?**
Код и настройки есть, но Android-дисплей не объявляет HDR10+ (`hdr10plus=false`): display-gate использует `mtk_hashkey_check_IP_2(0x2B)`, а бит 0x2B в `hashkey.sign` равен 0.

**Можно ли включить DV настройкой/правкой XML?**
Нет. Нужен действующий лицензионный бит 0x76 в подписанном `hashkey.sign` (проверяется в TEE) — это не модуль
и не XML. Донорская прошивка не переносит лицензию: подпись/привязка не совпадут.

---

## 7. Артефакты и источники

- Репозиторий: `docs/hardware/DV-ROOT-CAUSE.md` (предыдущий root-cause), `docs/hardware/HARDWARE-FEATURES-MAP.md`.
- Образы: `FlixTone_8054_Backup/super.img`, `flixtone_backup/partitions/*`, распакованные vendor 1.0.0/1.0.2, `tvconfig_a/b.img` (ext4), `3rd_rw.img`.
- Системные дампы: `_diag/2026-11-23/dumpsys_display.txt` (стр. 26), `_diag/2026-11-23/dumpsys_surfaceflinger.txt` (стр. 263), `_diag/media_codecs.xml`.
- Логи Kodi: `_diag/c2list.log` (строки 442–455 — emplace DV-компонентов; 2199 — «Display supported HDR types: HDR10 HLG»).
- Инструмент проверки DV: `_diag/dvprobe/dv-profile-readonly-arm32` (запуск под root).
- Контрольные суммы ключевых модулей (vendor 1.0.0):

| Модуль | Размер | sha256 |
|---|---|---|
| `kdrv_alg.ko` | 2 735 448 | `2c7368137749ec406de1e318c5cada32f32eeb547901ddd535e3dbe6d1c57997` |
| `kdrv_xc.ko` | 2 886 720 | `d9a541e0e6df04a184c8cdeed2a7e10457c70f881824b1ebdf149272e5c4ef02` |
| `kdrv_tch_vision.ko` | 162 960 | `4d20dfa5efbde6aca9a8ce4f20734d7aeb50fae9a45bb2f072cec17b0ed0535a` |
| `kdrv_hdrvivid.ko` | 49 712 | `4a98443725061eb12aeb81bcbf2fdcd228479372fe7d5104ca21ab7c4dc2884e` |
| `mtk_xcalg3pty.ko` | 848 064 | `6155a2a8580f31e689239417a26d0cfdd3503b3fce52bedaed2157b7e5473d3d` |
| `mik.ko` | 14 838 568 | `2d647518829c5f0706d995793c22d1a88043323ef64f3a775ef7256e32a9fd00` |
| `/vendor/firmware/DOLBY.bin` | 18 944 | `906234f43b55adbf430323b314fa6a375bb12b6d4482dcf98440bdc5f4521717` |

Оговорка: в этом раунде устройство не подключалось; HDR10 подтверждён системными дампами (HWC/HdrCapabilities) и наличием полного тракта в образах, но реальное воспроизведение HDR10/HDR10+ не тестировалось — шаги проверки в разделе 5.

---

## 8. Обновление 2026-12-04: причина — лицензионная карта hashkey.sign

Продолжение исследования (этап 3 ветки `research/tcl-t653t01-v560-hdr` + собственный статический разбор)
закрывает цепочку до данных. Отдельный разбор с методикой и оговорками:
`ОТЧЁТ_DV_HDR_продолжение_2026-12-04.md` в рабочей папке проекта.

### 8.1 Где живёт лицензия

- `tvcertificate` — отдельный ext4-раздел (`fstab.mt9660`: `/dev/block/by-name/tvcertificate → /vendor/tvcertificate`).
- В нём `hashkey.sign` — **306 байт**, sha256 `222e03a8…b5651500`; побайтово одинаков в трёх бэкапах
  (`d11_bk`, `PRIVATE_FACTORY`, `flixtone_backup`), рядом `hdcp_key.bin`/`hdcp2_key.bin` и per-device `tee/*`.
- `init.fusion.rc` (post-fs) запускает `midaemon` → `/mnt/vendor/tvservice/bin/midaemon` читает
  `/vendor/tvcertificate/hashkey.sign` → `HASHKEY_Verify()` (TEE) → `MApi_IPAUTH_Init_by_bin()` из
  `libdrvIPAUTH.so` → `proc write()` в `/proc/efuse` (команда `E_K_IPAUTH_CMD_INIT_HASHKEY`).

### 8.2 Что делает ядро (`mtk-efuse.ko`)

- `_ipauth_cmd_init_hashkey` требует размер **0x132 = 306** (совпадает с файлом), копирует bin в
  `s_st_K_HASHKEY_info`; во время инициализации ready = 2, в конце ready = 1.
- Структура 323 байта: `+0x000..0x131` — копия bin, `+0x132` — ready, `+0x133..0x142` — карта лицензий
  16 байт, куда копируются **bin[0x10..0x1F]**.
- `mtk_hashkey_check_IP_2(ip)`: ip ≥ 0x80 → -11; ready ≠ 1 → **-10**; иначе бит
  `bitmap[0x133 + (0xF − (ip>>3))] & (1 << (ip & 7))`. Обёртка `mtk_hashkey_check_IP` скрывает ошибку нулём.

### 8.3 Карта лицензий нашего экземпляра

16 байт `hashkey.sign[0x10..0x1F]` = `00 00 00 08 08 00 28 43 20 00 00 03 2a f8 00 00`.

Выставлены IP `0x13 0x14 0x15 0x16 0x17 0x19 0x1b 0x1d 0x20 0x21 0x3d 0x40 0x41 0x46 0x4b 0x4d 0x5b 0x63`.

| IP | Назначение | Бит |
|---:|---|---|
| **0x76 (118)** | **Dolby Vision** | **0** |
| **0x2B (43)** | **HDR10+** | **0** |

Результат не зависит от трактовки порядка байт/бит: оба соответствующих байта карты — `0x00`.
Следствие: display-gate (`HWC`/`MI_DISP_GetCaps`) не объявляет DV/HDR10+, а DV-декодер не проходит
`_VDEC_IPICheckKey(0x76)` в `mtk-vcu-vdec.ko`. HDR10/HLG hashkey не используют — поэтому работают.

Остаётся одна runtime-проверка: успел ли `midaemon` выполнить TEE-верификацию (лог `hashkey to kernel => OK`
против `Verify bin file failed` / `hashkey is not ready`). Если верификация не прошла — ready остаётся 2
и результат тот же (`-10`). Команды проверки — в разделе 8.5.

### 8.4 Что это меняет в прежних выводах

1. «Не хватает модуля `kdrv_dolby_vision.ko`» — **неполно/неверно** как причина: интерфейс DV регистрируется
   из `init_module` `mtk_xcalg3pty`, а в TCL V613 этого модуля тоже нет; барьер — лицензионный бит.
2. «`DOLBY.bin` целиком из `0x01`» — **неверно**: 703 байта `0x01`, далее серии `124×02, 88×03 …` и хвост нулей;
   это не константная заливка, но и не подтверждённый payload (вероятнее генерируемая заглушка),
   и он побайтово тот же в TCL.
3. HDR10+ не «не заявлен по недосмотру»: его отключает тот же лицензионный механизм (бит 0x2B).

### 8.5 Проверка на устройстве (только чтение)

```bash
adb shell su 0 ls -l /vendor/tvcertificate/hashkey.sign        # ожидаем 306 байт
adb shell logcat -b all -d | grep -aiE "mi_daemon|HASHKEY|IPAUTH"
adb shell su 0 dmesg | grep -aiE "K\]\[EFUSE|K\]\[HASHKEY|IPAUTH"
adb shell dumpsys SurfaceFlinger | grep -a "HWC Support"       # hdr10=true hlg=true dv=false hdr10plus=false
```

### 8.6 Донор TCL V613

Как источник `.ko` — **не подходит**: Android 14 / ядро 5.15.180, `module_layout` CRC `b82e8f7b`
против нашего `bc2f56fa`, другой callback API (`KDrv_XC_ALG_3PTY_DOVI_*`/`mtktv-public-if`) и другой
userspace лицензий (`audio-ipauth`). Как источник лицензии — **тоже нет**: `hashkey.sign` подписан и
проверяется в TEE; перенос = обход лицензирования и провал проверки. Практически значимый шаг — проверка логов
на нашем экземпляре (8.5), а не поиск другой прошивки.

---

## 9. Проверка на живом проекторе (2026-12-04, ADB по Wi-Fi, только чтение)

Подробный лог: [DEVICE-CHECK-2026-12-04.md](DEVICE-CHECK-2026-12-04.md).

- Прошивка RUIOS.8054.1.0.0, gitrev d71834f… — та же, что в разборе.
- /vendor/tvcertificate/hashkey.sign: **306 байт**, sha256 222e03a8… — совпадает с офлайн-образом;
  раздел 	vcertificate = /dev/block/mmcblk0p4 (ext4, rw).
- midaemon работает (PID 176, маркер запуска 11.084 s), mtk_efuse загружен (refcount 5).
- **BTF устройства** (/sys/kernel/btf/mtk_efuse, 7056 Б) подтвердил структуру ядра:
  Stru_K_HASHKEY_info 323 байта: +0x000 _au8_BinData (306), +0x132 _u8_hashkey_init_result,
  +0x133 _au8_IpCtrl (16) — побитовое совпадение с дизассемблированием.
- HWC Support: hdr10plus=false hdr10=true hlg=true dv=false, HdrCapabilities=[2,3] — как и раньше.
- В dmesg (29.5 с) DV-тракт реально пытается инициализироваться и падает:
  KDrv_XC_Debug_GetDVVersion: dolby capability not obtained yet,
  Enable Dolby global dimming failed, DoVi_SetDarkDetailMode Fail, Enable Dolby dark detail failed.
  Это подтверждает: код DV есть, блокировка — на уровне capability/лицензии.
- Аудио: Unknown IP Security=ADV_NONE or ADVFUNC=DAP_EN not supported — продвинутые лицензируемые
  аудио-IP на экземпляре тоже не разрешены (общая картина «licensed IP не включены»).
- Runtime-опрос битов 0x76/0x2B напрямую невозможен: kptr_restrict=2, /proc/kcore нет,
  /proc/<pid>/mem закрыт, вывод midaemon уходит на ttyS0. Для точного ответа нужен пробник
  (call MApi_IPAUTH_CheckHashkey(0x76/0x2B) из libdrvIPAUTH.so) — read-запрос через /proc/efuse,
  либо включение efuse-debug + перезагрузка. Оба варианта не выполнялись без согласия.
- Вывод не изменился: **DV и HDR10+ не лицензированы** (биты 0x76/0x2B = 0); HDR10/HLG работают;
  прошивка/донор этого не исправят.
