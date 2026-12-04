# Проверка на живом проекторе: hashkey-лицензия и HDR/DV (2026-12-04)

Сессия 18:19–18:30 MSK. Проектор доступен по ADB (Wi-Fi): `192.168.31.99:5555`, root (`su 0` работает).
Прошивка: `RUIOS.8054.1.0.0`, gitrev `d71834f686bd…`, сборка 2026-09-05 — та же, что в офлайн-разборе.
Все действия — только чтение; на устройстве ничего не менялось.

Доказательства сохранены локально: `_tmp_hdr/device_20261204/` (`dmesg.txt`, `key_facts.txt`,
`dv_messages.txt`), BTF — `_tmp_hdr/btf_mtk_efuse`.

---

## 1. Лицензионный файл и его провижининг — подтверждено

| Проверка | Результат |
|---|---|
| `/vendor/tvcertificate/hashkey.sign` | **306 байт**, sha256 `222e03a83c539774b8791a30ff036fedd1e6941ad24e296496b6d981b5651500` — **совпадает** с разобранным офлайн-образом |
| Раздел `tvcertificate` | `/dev/block/mmcblk0p4` → `/vendor/tvcertificate`, ext4 (rw) |
| `midaemon` | работает, PID **176**, маркер в `/proc/boottime`: `MI daemon prcoess start` на **11.084 s**; 9 потоков |
| `mtk_efuse` | модуль загружен (`lsmod`: refcount 5; пользователи `dtv_driver`, `mtk_vcu_venc/vdec`, `kdrv_alg`, `utpa2k`) |
| `/proc/efuse` | существует, `-rw-rw---- root system` |

То есть на устройстве лежит ровно тот лицензионный файл, который разбирался статически, и сервис,
который его загружает, запущен.

## 2. Структура hashkey в ядре подтверждена BTF устройства

С `su 0` выгружен `/sys/kernel/btf/mtk_efuse` (7056 Б, совпадает с секцией `.BTF` модуля) и разобран.
Тип `Stru_K_HASHKEY_info`, размер **323**:

| Смещение | Поле | Размер/смысл |
|---:|---|---|
| `+0x000` | `_au8_BinData` | 306 Б — копия `hashkey.sign` |
| `+0x132` | `_u8_hashkey_init_result` | 1 Б — результат инициализации (`2` в процессе, `1` — готово) |
| `+0x133` | `_au8_IpCtrl` | 16 Б — карта лицензий IP 0..127 |

Это **побитово совпало** с офлайн-дизассемблированием `mtk-efuse.ko` (раздел 8 основного отчёта):
смещения 0x132/0x133 и копирование `bin[0x10..0x1F]` → `_au8_IpCtrl`.
Дополнительно BTF содержит имена `_b_hashkey_init_by_internal`, `_u8_hashkey_init_result`,
`mtk_hashkey_wait_init_done` — т.е. механизм инициализации «изнутри» ядра/через bin заложен вендором.

## 3. Текущее состояние HDR на устройстве — подтверждено

```
HWC Support: wideColorGamut=false hdr10plus=false hdr10=true hlg=true dv=false metadata=3
DisplayDeviceInfo: hdrCapabilities HdrCapabilities{mSupportedHdrTypes=[2, 3], mMaxLuminance=500.0, ...}
```

Тип 2 = HDR10, 3 = HLG — работают; Dolby Vision и HDR10+ не объявлены. Совпадает с дампами от 2026-11-23;
прошивка не менялась.

## 4. Runtime-ошибки DV-тракта на загрузке (dmesg, 29.5 s)

```
[29.548274] [_MTGVDO_EnableDolbyGlobalDimming]Err: Enable Dolby global dimming failed!!
[29.548487] [Error] [KDrv_XC_Debug_GetDVVersion,33727]dolby capability not obtained yet
[29.548504] [DV] MApi_DV_SetDarkDetailMode: DoVi_SetDarkDetailMode Fail!
[29.548581] [_MTGVDO_EnableDolbyDarkDetail]Err: Enable Dolby dark detail failed!!
```

Это важное живое подтверждение: **софт DV-тракта в системе есть и пытается инициализировать DV-функции
(Dolby Global Dimming, Dark Detail, запрос версии DV)**, но получает «dolby capability not obtained yet»
и падает. То есть блокировка находится на уровне лицензии/возможностей, а не «нет библиотеки».

Побочно, по аудио: `_MI_AUDIO_SetDolbyDrcMode ... fail` и
`Unknown IP Security=ADV_NONE or ADVFUNC=DAP_EN not supported` — продвинутые лицензируемые аудио-функции
(Dolby DAP и др.) на этом экземпляре тоже не разрешены. Это та же картина «лицензируемые IP не включены».

## 5. Что не удалось измерить и почему

Прямой runtime-опрос битов `0x76` (DV) и `0x2B` (HDR10+) на устройстве **без сборки пробника невозможен**:

- `kptr_restrict=2`: `/proc/kallsyms` и `/sys/module/mtk_efuse/sections/*` отдают нули → адрес
  `s_st_K_HASHKEY_info` недоступен;
- `/proc/kcore` отсутствует;
- чтение `/proc/176/mem` (память `midaemon`) запрещено ядром/политикой (I/O error);
- вывод `midaemon` идёт на `/dev/ttyS0`; в `dmesg`/`logcat` его нет; debug-флаг efuse не включён
  (для этого нужна запись в `/proc/efuse` и перезагрузка — не делалось, чтобы не менять состояние).

Поэтому статус TEE-верификации файла напрямую не измерен. Но это **не меняет вывод**:
- файл на месте, размер 306 совпадает с ожидаемым (`K_HASHKEY_BIN_TOTAL_SIZE`);
- в его карте `_au8_IpCtrl` биты DV (0x76) и HDR10+ (0x2B) равны 0;
- если бы TEE-верификация не прошла, `_u8_hashkey_init_result ≠ 1` и результат тот же — DV/HDR10+ выключены.

## 6. Вывод

Проверка на живом проекторе подтверждает офлайн-вывод: **Dolby Vision и HDR10+ не лицензированы
для этого экземпляра** (в подписанной карте `hashkey.sign` нет битов 0x76 и 0x2B), при этом HDR10/HLG
работают, а DV-софт присутствует и падает именно на «dolby capability not obtained yet».
Прошивка/донор это не исправят; нужен действующий лицензионный бит, проверяемый в TEE.

## 7. Если нужен окончательный runtime-ответ

Два варианта (оба требуют действий, поэтому не выполнялись без запроса):

1. **Пробник (рекомендую):** собрать маленький ARM-бинарник (как ранее `dvprobe` через CI), который
   загружает `/mnt/vendor/tvservice/glibc/libdrvIPAUTH.so` и вызывает
   `MApi_IPAUTH_CheckHashkey(bit)` для 0x76/0x2B — это read-запрос через `/proc/efuse`
   (`E_K_IPAUTH_CMD_CHECK_HASHKEY`), без изменения состояния. Даст точные 0/1.
2. **Debug-флаг efuse + перезагрузка:** включить kernel debug и прочитать в `dmesg` строки
   `mtk_hashkey_check_IP_2(u8Ip:…) => i_rtn/ucResult`, которые вызываются при инициализации HWC
   и DV-декодера. Это меняет debug-флаг в памяти ядра (сбрасывается ребутом), поэтому — только по согласию.
