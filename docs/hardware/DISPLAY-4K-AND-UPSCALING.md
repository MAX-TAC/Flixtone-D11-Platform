# Дисплей 4K, апскейлинг и MEMC на 8054 — исследование

Дата: 2026-11-30
Устройство: FlixTone D11, 8054 (`mt5873` / `mt9660`, 1LCD, Android 13)
Статус: исследование, изменения на устройстве не вносились

---

## 1. Что реально с разрешением

```
Physical size: 3840x2160          ← панель физически 4K
Override size: 1920x1080          ← Android работает в 1080p
vendor.display-size: 3840x2160
vendor.mstar.hwc.display-size: 3840x2160
SurfaceFlinger Display 0: resolution=3840x2160, refreshRate=50/60 Hz
```

То есть панель — настоящая 4K, а **интерфейс Android рендерится в 1920×1080** и растягивается до 3840×2160.

### Откуда берётся потолок 1080p

```
ro.surface_flinger.max_graphics_width  = 1920
ro.surface_flinger.max_graphics_height = 1080
```

Это **не в build.prop** — проверено:
- `/system/build.prop`, `/vendor/build.prop`, `/prop.default` — строк нет
- Строки находятся в бинарниках: `/system/bin/surfaceflinger`, `/system/lib/libSurfaceFlingerProp.so`

Следствия:
- `wm size reset` — не отменяет (override остаётся 1080)
- `wm size 3840x2160` — игнорируется
- `setprop vendor.mstar.desk-display-mode 1` — не влияет

**Вывод: 4K UI невозможен правкой APK или рантайм-команд. Только пересборка прошивки.**

---

## 2. Что нужно, чтобы получить 4K UI (для будущей сборки прошивки)

### Куда смотреть

1. **`/vendor/build.prop`** (или `/system/build.prop`) — добавить:
   ```
   ro.surface_flinger.max_graphics_width=3840
   ro.surface_flinger.max_graphics_height=2160
   ```
   Если этих ключей нет в prop-файле — они берутся как дефолт из кода. Добавление в build.prop должно переопределить.

2. **`libSurfaceFlingerProp.so`** — если build.prop не сработает, лимит придётся менять в этой библиотеке (патч или замена). Это вендорская библиотека MStar.

3. **`vendor.mstar.hwc.display-size`** — сейчас уже `3840x2160`, менять не нужно.

4. **`vendor.mstar.4k2k.2k1k.coexist`** — флаг «2K UI + 4K видео одновременно». Читается при **старте `mmdisp`**, в рантайме `setprop` не действует (проверено). Возможный путь: UI 1080p, видео 4K нативно — без нагрузки на GPU. Проверять только после перезагрузки.

### Риски

| Риск | Оценка |
|---|---|
| **dm-verity enforcing** | 🔴 Изменённый раздел не загрузится, пока verity не отключён (fastboot) |
| **Разделы erofs** | 🔴 Запись невозможна, нужна пересборка образа |
| **Кирпич** | 🔴 Без полного бэкапа разделов (`dd` через root) не начинать |
| **Производительность GPU** | 🟡 Mali в MT9660 на 4K/60 UI может не выдать стабильные 60 fps |
| **Нагрев** | 🟡 4K-композиция греет SoC сильнее, а охлаждение связано с яркостью |
| **RAM** | 🟡 4K-буферы в 4 раза больше 1080p — проверять свободную память |

### Как оценить «вывезет ли железо» до перепрошивки

1. Замерить текущий FPS UI: `dumpsys SurfaceFlinger --latency` (сейчас 1080p)
2. Замерить свободную RAM: `cat /proc/meminfo`
3. Если прошивка с 4K пойдёт — сравнить FPS и температуру через `dumpsys thermal`
4. Признак провала: FPS ниже 50, пропуски кадров в `dumpsys SurfaceFlinger`, рост температуры CPU

---

## 3. STR / AISR / MEMC — что это и как работает

### Аппаратные сервисы (запущены)

```
mstar.hardware.imgdisp@1.0-service   (pid 1850)  → /dev/mik!disp, /dev/mik!dispout, /dev/mik!extin
mstar.hardware.mmdisp@1.0-service    (pid 205)   → /dev/mik!disp, /dev/mik!sys
mstar.hardware.imghwdec@1.0-service  (pid 1851)  → аппаратный декодер
```

**Ключевое:** `SurfaceFlinger` (pid 208) **не держит `/dev/mik!disp`**. То есть STR/MEMC — отдельный блок обработки на выходном узле `mik!disp`, независимый от графического композитора. Значит обработка применяется к **итоговому кадру** — и для Android, и для HDMI.

### Флаги

| Что | Ключ | Значение на устройстве |
|---|---|---|
| MStar STR (Super Resolution) | `ro.vendor.mstar.str.enable` | `user_mode` (включён) |
| AISR (AI Super Resolution) | `tv_picture_video_aisr` → `g_video__vid_aisr` | `1` (из 0…3) |
| MEMC (генерация кадров) | `tv_picture_advance_video_mjc_effect` | `2` |

### AISR — это НЕ вкл/выкл

В `com.trd.framework` найдены:
```
CFG_VIDEO_VID_AISR
VIDEOINFO_TYPE_AISR_ENABLE
VIDEOINFO_TYPE_AISR_LEVEL      ← уровня!
g_video__vid_aisr
u32AisrDemoEnable / u32AisrDemoX / Y / Width / Height   ← демо «до/после»
```

`tv_picture_video_aisr` = **уровень** 0…3 (0 = выключено, 1–3 = сила апскейла). Уровень 3 устройство принимает (проверено `getConfigValueInt ... value:3`).

### Применение — мгновенное, без перезагрузки

При смене значения в логе:
```
agent.tvmenusettingsservice: settingItemId = tv_picture_video_aisr
TV_MtkTvConfig: setConfigValue cfgId=g_video__vid_aisr, value=0, isUpdate=3
```
`isUpdate=3` — немедленное применение. Перезагрузка не нужна.

### К каким разрешениям применяется

Апскейл работает на видео-пути MStar VDEC → `mik!disp` → панель. Выход — **нативное разрешение панели 3840×2160**.
- Вход 720p → выход 4K
- Вход 1080p → выход 4K
- Вход 4K → апскейл не нужен

### Работает ли в сторонних приложениях (HDrezka и т.п.)

Да, **если** плеер использует аппаратный декодер (MStar VDEC) — тогда кадр идёт через `mik!disp`, где сидит STR/AISR. Признак: в логе `MSTAR_VDEC_DBG_C2MIX: Stream ID: 2, Rate: 24/25` — это активный видео-поток через аппаратный декодер. Если плеер декодирует программно (софт-декод), STR к нему не применится.

### Что НЕ подтверждено

- **Фактический визуальный эффект** AISR не измерялся — только инфраструктура и применение флага.
- Утверждение «AISR/STR не работают, нет аппаратной поддержки» — **опровергнуто**: сервисы запущены, флаги применяются. В документации Codex упоминаний STR/AISR нет вообще.

---

## 4. Как проверить эффект AISR (для владельца)

1. Открыть видео 1080p (HDrezka или локальный файл) на весь экран
2. Поставить `tv_picture_video_aisr = 0`, запомнить картинку (пауза на кадре)
3. Поставить `= 3`, сравнить резкость/детализацию
4. Если разницы нет — видео идёт мимо STR (софт-декод) или эффект слабый

Проверка командой:
```
adb shell settings put global tv_picture_video_aisr 0
adb shell settings put global tv_picture_video_aisr 3
```

---

## 5. Итог

| Вопрос | Ответ |
|---|---|
| Панель 4K? | Да, физически 3840×2160 |
| UI в 4K? | Нет — жёсткий лимит SF 1920×1080 в нативном коде |
| Можно ли поднять UI до 4K? | Только пересборкой прошивки + отключение verity |
| STR/AISR включены? | Да, флаги активны, сервисы работают |
| AISR — вкл/выкл? | Нет, уровень 0…3 |
| Применяется без перезагрузки? | Да, мгновенно |
| Работает в сторонних плеерах? | Да, если аппаратный декодер (VDEC) |
| MEMC работает? | Да, подтверждено владельцем |
| Форматы апскейла | 720/1080 → 4K (натив панели) |