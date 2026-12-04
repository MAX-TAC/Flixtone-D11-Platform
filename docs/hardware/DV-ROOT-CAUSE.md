# Dolby Vision на 8054: корневая причина найдена

Дата: 2026-12-02
Устройство: FlixTone D11, 8054, MTK mt5896/mt9660/mt5873, Android 13, ядро 5.15.189

---

## Результат

**Прошивка собрана БЕЗ модуля ядра Dolby Vision.**

В `/vendor/etc/init/init.insmod.rc` (строка 40) модуль указан в списке загрузки:

```
i2c-mt5896.ko i2c-gpio.ko i2c-dev.ko mdrv-system.ko kdrv_xc.ko xcker.ko
kdrv_alg.ko kdrv_dolby_vision.ko mtk_xcalg3pty.ko mdrv_ldm.ko kdrv_ldm_sys.ko
mt5896_mailbox_mexico.ko ...
```

Но файла `kdrv_dolby_vision.ko` **нет**:
- `/vendor/lib/modules/` — отсутствует (есть `kdrv_alg`, `kdrv_hdrvivid`, `kdrv_ldm_sys`, `kdrv_mfc_sys`, `kdrv_platform`, `kdrv_tch_vision`, `kdrv_xc`)
- `lsmod` — не загружен
- `super.img` (2 225 078 272 байт) — **0 вхождений строки `kdrv_dolby_vision`**
- остальные разделы прошивки — 0 вхождений

---

## Доказательства

### 1. Прямое чтение драйвера (инструмент Codex `dv-profile-readonly`)

Артефакт CI `15538406783`, коммит `95b26e6`, SHA256 проверен.

```
su 0 /data/local/tmp/dvprobe
{"opened":true,"ioctl_rc":0,"errno":0,"supported_profiles":0,
 "requested_profile":0,"supported_level":0,"reserved":0}
```

**`ioctl_rc = 0`** (запрос успешен), **`supported_profiles = 0`** (драйвер не сообщает ни одного DV-профиля).

По методике Codex: `rc0 + supported_profiles 0` = текущий getter драйвера не сообщает DV-профили.
Это **не** устаревший кэш C2 (тогда была бы ненулевая маска при HAL DV=0).

### 2. Отсутствие модуля

```
init.insmod.rc: kdrv_dolby_vision.ko   ← указан
/vendor/lib/modules/:                  ← файла нет
lsmod:                                 ← не загружен
super.img: 0 вхождений "kdrv_dolby_vision"
```

### 3. Что за 12 вхождений `dolby_vision` в super.img

| Смещение | Контекст | Что это |
|---|---|---|
| 896 541 930 | `kdrv_xc... xcker... kdrv_alg... dolby_vision... xcalg3pty... ldm... ldm_sys... mailbox_mexico` | строка `init.insmod.rc` |
| 1 273 737 240 | `hdr_enabled_formats`, `hdr`, `_dolby_vision`, `hdr10`, `hplus`, `hlg` | UI-список форматов HDR |
| 1 246 425 118 | `two_pane_dial`, `_dolby_vision`, `txn_buf`, `txtLoadListener` | ресурсы UI |
| 1 291 400 894 | `res/drawable/partner_dolby_vision_horizontal.png` | логотип в APK |
| остальные | служебные строки UI | ресурсы |

**Ни одного `.ko` или бинарника драйвера.**

### 4. Следствие в цепочке

```
нет kdrv_dolby_vision.ko
  → драйвер mik не знает DV
  → mi_video_GetDolbyVisionInfo возвращает supported_profiles=0
  → MsVdecGetHWCaps не сообщает DV
  → InitC2Environment не создаёт DV-компоненты как доступные
  → MediaCodecList: ALL_CODECS 76 / REGULAR_CODECS 71, DV: 0
  → createByCodecName("c2.mtk.dvhe.den.decoder") → NAME_NOT_FOUND
  → Kodi: GetDolbyVisionCapabilities Display: false, MediaCodec: false
  → при воспроизведении берётся c2.mtk.hevc.decoder
  → Profile 5 (IPT) без DV-обработки → зелёно-фиолетовая картинка
```

---

## Почему DV-кодеки есть в libcodec2.MTK.so, но не работают

`libcodec2.MTK.so` — **общая библиотека** для нескольких моделей MTK. В ней скомпилированы
DV-компоненты (`sMtkC2Decoder_DVHE_DEN/DER/DTR/STN/DTH/DTB/ST`, `dvav.*`, secure-варианты),
потому что сборка общая.

Но при инициализации HAL проверяет аппаратную поддержку через драйвер. Драйвер DV-профилей
не сообщает (`supported_profiles=0`), поэтому компоненты **регистрируются в store, но не
попадают в MediaCodecList** — framework их отбрасывает как неподдерживаемые.

Это объясняет кажущееся противоречие: `C2MtkComponentStore: emplace: [0x205]c2.mtk.dvhe.der.decoder`
есть, а `MediaCodecList` DV не отдаёт.

---

## Вывод

| Вопрос | Ответ |
|---|---|
| Файлы DV корректны? | ✅ Да, Profile 5 с `dvhe` + `dvcC` |
| Плееры виноваты? | ❌ Нет, проблема ниже |
| DV-кодеки в библиотеке? | ✅ Да, скомпилированы |
| DV-компоненты в HAL? | ✅ Регистрируются |
| **Драйвер ядра DV?** | ❌ **Модуль отсутствует в прошивке** |
| Можно ли включить настройкой? | ❌ Нет |
| Можно ли включить правкой XML? | ❌ Нет — нет драйвера |
| Что нужно? | **Модуль `kdrv_dolby_vision.ko`** |

---

## Что можно сделать

### Ключевая находка: Dolby-данные в прошивке — заглушка

```
/vendor/firmware/DOLBY.bin (18 944 байт):
00000000: 0101 0101 0101 0101 0101 0101 0101 0101  ................
00000010: 0101 0101 0101 0101 0101 0101 0101 0101
```

**Весь файл заполнен байтами `0x01`** — это не данные Dolby Vision, а заглушка.
Такая же картина с `dolby.bin` в `HDR_BIN/1.4.2`, `1.5.1`, `1.6.1.1`, `5.0.0.0`.

**Вывод: вендор сознательно вырезал DV**, оставив пустые заглушки, чтобы код не падал
при обращении к файлам. Это не ошибка сборки и не забытый модуль — это намеренное решение
(вероятнее всего, лицензионное: Dolby Vision требует выплат за каждое устройство).

### Версии для совместимости

```
Ядро (/proc/version):
  5.15.189-android13-8-gd71834f686bd-dirty

Vermagic модулей MStar (kdrv_alg, kdrv_hdrvivid):
  5.15.189-android13-8-g69b9487e62f3-dirty SMP preempt mod_unload modversions aarch64

Чип: MT5896 = Pentonic 700 = MT9618/MT9205
```

### Вариант A: найти модуль

Нужен `kdrv_dolby_vision.ko`, собранный под:
- ядро **5.15.189-android13-8** (та же ветка)
- чип **mt5896 / Pentonic 700**
- vermagic желательно тот же (`...g69b9487e62f3...`)

**Где искать:** прошивки телевизоров на **Pentonic 700** — Hisense U7Q/U8K, Panasonic Z8BA,
TCL C845 (все на MT5896/MT9618). На этих TV Dolby Vision работает, значит модуль в их прошивках есть.

**Риски:**
- vermagic mismatch → модуль не загрузится (или `insmod -f`, что опасно: повреждение памяти/краш)
- даже с модулем нужны **настоящие** Dolby-данные (`DOLBY.bin` не заглушка) и, вероятно,
  лицензионный сертификат устройства
- без сертификата модуль может отказаться инициализировать DV-тракт

### Вариант B: принять как есть

Вендор вырезал DV. Причины — лицензия/регион/удешевление.
Тогда DV через Android-плееры невозможен, остаются:
- SDR/HDR10 контент (работает)
- AISR/MEMC/STR (работают, слабо)
- Скрытые функции через MtkTvConfig (Deblocking и др.) — отдельная задача

### Вариант C: проверить другие разделы

Проверено: 0 вхождений `kdrv_dolby_vision` во всех разделах, включая `super.img` (2.2 ГБ).
Модуль не лежит нигде.

---

## Что это значит для дальнейших планов

1. **DV закрыт** — причина найдена, исправление требует модуля, которого нет.
2. **Deblocking / MPEG Art Reduction** — остаются единственными доступными улучшателями,
   но требуют вызова `MtkTvConfig` из приложения с TV-контекстом.
3. **4K UI** — отдельная задача, требует пересборки прошивки.
4. **STR/AISR/MEMC** — работают, эффект слабый, но это не изменится.

---

## Инструменты

| Файл | Назначение |
|---|---|
| `tools/diagnostics/dv_profile_readonly.c` | Чтение DV-профилей из драйвера (Codex) |
| `tools/diagnostics/collect-dv-readonly.ps1` | Скрипт сбора (Codex) |
| `_diag/dvprobe/` | Собранный артефакт ARM32/ARM64 |

Запуск:
```
adb push dv-profile-readonly-arm32 /data/local/tmp/dvprobe
adb shell chmod 755 /data/local/tmp/dvprobe
adb shell su 0 /data/local/tmp/dvprobe
```

**Требуется root** (`/dev/mik!video` — `crw-rw---- system:system`).

---

## Уточнения и продолжение (2026-12-04)

- Новый сводный отчёт по DV и HDR10: [DOLBY-VISION-AND-HDR10-COMPONENTS.md](DOLBY-VISION-AND-HDR10-COMPONENTS.md).
- **Исправление (вечер 2026-12-04).** Корневая причина уточнена: DV/HDR10+ отключает **лицензионная карта**. В разделе `tvcertificate` лежит `hashkey.sign` (306 Б, sha256 `222e03a8…`); ядро (`mtk-efuse.ko`) требует ровно 306 Б, хранит ready-байт и 16-байтовую карту лицензий из `bin[0x10..0x1F]`; в нашей карте бит Dolby Vision (IP **0x76**) и HDR10+ (IP **0x2B**) равны **0**. Подробности — в разделе 8 отчёта [DOLBY-VISION-AND-HDR10-COMPONENTS.md](DOLBY-VISION-AND-HDR10-COMPONENTS.md).
- По `DOLBY.bin`: утверждение «сплошная 0x01-заливка» **неверно** — 703 байта `0x01`, далее серии `124×02, 88×03, …` и хвост нулей (синтетический рисунок, вероятная генерируемая заглушка); файл побайтово тот же в прошивке TCL V613.
- Прежний аргумент «`MApi_DV_Init` никто не импортирует» **несостоятелен**: это внутренний вызов, а `init_module` `mtk_xcalg3pty` сам регистрирует DV-интерфейс через `KDrv_XC_RegisterDVInterface`. Отсутствие `kdrv_dolby_vision.ko` — факт, но не доказанная причина; в TCL этого модуля тоже нет.
- HDR10 **не** затронут: `HWC Support: ... hdr10=true hlg=true dv=false hdr10plus=false`, `HdrCapabilities=[2,3]`; весь тракт HDR10 (kdrv_alg/mik/tch_vision + tvconfig/HDR + pq) на месте.


