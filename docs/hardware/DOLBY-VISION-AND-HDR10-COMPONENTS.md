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
| **Dolby Vision** | **Вырезан** (`dv=false` в HWC) | модуль ядра `kdrv_dolby_vision.ko` + рабочий payload DV 5.0 | **нет** |
| **HDR10+** | Код/конфиг есть, но Android не заявляет (`hdr10plus=false`, типа 4 нет) | объявление/проброс на уровне HWC-дисплея | нет (проверять контентом) |
| **HDR Vivid (CUVA)** | Поддерживается модулем `kdrv_hdrvivid.ko` | — | — |

Ключевая фраза: **Dolby Vision не «сломан» — он вырезан производителем; HDR10 при этом полноценно поддержан.**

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

**Отсутствует ровно одно звено.** В `mtk_xcalg3pty.ko` определена (экспортируется) точка входа `MApi_DV_Init`, но **ни один модуль прошивки её не импортирует** — то есть нет того самого модуля-драйвера, который вызывает `MApi_DV_Init` и регистрирует DV-интерфейс в `kdrv_xc`. `KDrv_XC_RegisterDVInterface` в `kdrv_xc` определён и импортируется только самим `mtk_xcalg3pty`; после загрузки без `kdrv_dolby_vision.ko` указатели DV-интерфейса остаются `NULL`.

### 2.3 Данные DV 5.0 — заглушка

```
/vendor/firmware/DOLBY.bin          18 944 Б, все 18 944 байта = 0x01
sha256 = 906234f43b55adbf430323b314fa6a375bb12b6d4482dcf98440bdc5f4521717
```
Этот же файл побайтово лежит как `/vendor/tvconfig/bsp/common/HDR_BIN/5.0.0.0/DOLBY.bin`. То есть **payload актуальной ветки DV 5.0 (IDK SOC_5.0) заменён заглушкой**, тогда как конфиг, LUT и target-бины старых версий — настоящие.

> Уточнение к прежнему отчёту `DV-ROOT-CAUSE.md`: там сказано, что заглушки лежат «в HDR_BIN/1.4.2, 1.5.1, 1.6.1.1, 5.0.0.0». Проверка содержимого это не подтвердила: 0x01-заливка только у `DOLBY.bin` (18 944 Б); файлы `1.4.2/dolby.bin` и `1.5.1/dolby.bin` (658 362 Б) и `1.6.1.1/dolby.bin` (14 235 Б) содержат реальные данные.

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

Плюс, вероятно, не-заглушка `DOLBY.bin` 5.0 и лицензионные данные. Риски: `insmod -f` при несовпадении vermagic (повреждение памяти/краш), привязка лицензии к железу. Практический вывод: **включить DV правкой XML/настройками невозможно**, донорский модуль — единственный путь и он ненадёжен.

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
Для Dolby Vision — **ни одной пользовательской библиотеки** (весь алгоритм DV живёт в kernel-модуле `mtk_xcalg3pty.ko`). Не хватает **одного модуля ядра — `kdrv_dolby_vision.ko`**, плюс payload DV 5.0 (`DOLBY.bin`) заменён заглушкой. Больше в цепочке ничего не отсутствует.

**Почему конкретно не работает?**
Модуль-драйвер DV не загружается (его нет в прошивке) → в `kdrv_xc` не зарегистрирован DV-интерфейс (`fp* = NULL`) → `mik` не отдаёт DV-профили (`supported_profiles=0`) → framework отбрасывает 22 DV-кодека → плеер декодирует DV-поток обычным HEVC-декодером без DV-преобразования → зелёно-фиолетовая картинка (Profile 5 IPT).

**HDR10 тоже отсутствует?**
Нет. `hdr10=true`, `HdrCapabilities=[2,3]`, Kodi видит «HDR10 HLG», все компоненты (декодер, PQ-движок, TMO-кривые, таблицы, HDR-EDID, настройки) на месте и заполнены. HDR10 — открытый формат, отдельного лицензионного модуля у него нет.

**Компоненты HDR10 лежат там же, где DV?**
Физически — да, в том же дереве `/vendor/tvconfig/bsp/common/HDR*` и `/vendor/tvconfig/bsp/chip/pq`; но HDR10-часть рабочая, а у DV отсутствует исполняемый драйвер.

**HDR10+?**
Код и настройки в прошивке есть, но Android-дисплей не объявляет HDR10+ (`hdr10plus=false`, нет типа 4) — приложения видят только HDR10/HLG.

**Можно ли включить DV настройкой/правкой XML?**
Нет. Нужен совместимый `kdrv_dolby_vision.ko` (и, вероятно, незаглушённый DV 5.0 payload + лицензия). Единственный реалистичный вариант — донорская прошивка того же чипа/ядра, и он рискован (`insmod -f`).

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
