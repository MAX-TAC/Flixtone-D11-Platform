# ТЗ для Codex: экран «Цветокоррекция» (21 параметр по 7 секторам)

Дата: 2026-12-02
Проект: TvSettingsPlus 8054 (`app/tvsettingsplus-mod/src/exact8054/`)
Устройство: FlixTone D11 8054, Android 13, armeabi-v7a

---

## 1. Задача

Добавить в мод-меню **отдельный экран «Цветокоррекция»** с 21 параметром:
7 цветовых секторов × 3 параметра (тон, насыщенность, яркость).

### Что уже есть в моде — НЕ дублировать

| Уже есть | Ключи |
|---|---|
| Цветовая температура (пресеты) | `picture_color_temperature` |
| RGB Gain (3 ползунка) | `tv_picture_color_tune_gain_red/green/blue` |
| RGB Offset (3 ползунка) | `tv_picture_color_tune_offset_red/green/blue` |
| Общий выключатель цветокоррекции | `tv_picture_color_tune_enable` |

**Эти 7 параметров уже реализованы.** Новый экран — **только 21 параметр по секторам**.

---

## 2. Полный список 21 параметра

Все ключи — `Settings.Global`, диапазон **0…100**, по умолчанию **50** (нейтраль).

### Сектор 1 — Красный (Red)
| Параметр | Ключ | Подпись в UI |
|---|---|---|
| Тон | `tv_picture_color_tune_hue_red` | Оттенок |
| Насыщенность | `tv_picture_color_tune_saturation_red` | Насыщенность |
| Яркость | `tv_picture_color_tune_brightness_red` | Яркость |

### Сектор 2 — Зелёный (Green)
| Параметр | Ключ | Подпись в UI |
|---|---|---|
| Тон | `tv_picture_color_tune_hue_green` | Оттенок |
| Насыщенность | `tv_picture_color_tune_saturation_green` | Насыщенность |
| Яркость | `tv_picture_color_tune_brightness_green` | Яркость |

### Сектор 3 — Синий (Blue)
| Параметр | Ключ | Подпись в UI |
|---|---|---|
| Тон | `tv_picture_color_tune_hue_blue` | Оттенок |
| Насыщенность | `tv_picture_color_tune_saturation_blue` | Насыщенность |
| Яркость | `tv_picture_color_tune_brightness_blue` | Яркость |

### Сектор 4 — Голубой (Cyan)
| Параметр | Ключ | Подпись в UI |
|---|---|---|
| Тон | `tv_picture_color_tune_hue_cvan` | Оттенок |
| Насыщенность | `tv_picture_color_tune_saturation_cvan` | Насыщенность |
| Яркость | `tv_picture_color_tune_brightness_cvan` | Яркость |

### Сектор 5 — Пурпурный (Magenta)
| Параметр | Ключ | Подпись в UI |
|---|---|---|
| Тон | `tv_picture_color_tune_hue_megenta` | Оттенок |
| Насыщенность | `tv_picture_color_tune_saturation_megenta` | Насыщенность |
| Яркость | `tv_picture_color_tune_brightness_megenta` | Яркость |

### Сектор 6 — Жёлтый (Yellow)
| Параметр | Ключ | Подпись в UI |
|---|---|---|
| Тон | `tv_picture_color_tune_hue_yellow` | Оттенок |
| Насыщенность | `tv_picture_color_tune_saturation_yellow` | Насыщенность |
| Яркость | `tv_picture_color_tune_brightness_yellow` | Яркость |

### Сектор 7 — Телесный (Flesh Tone)
| Параметр | Ключ | Подпись в UI |
|---|---|---|
| Тон | `tv_picture_color_tune_hue_flesh_tone` | Оттенок кожи |
| Насыщенность | `tv_picture_color_tune_saturation_flesh_tone` | Насыщенность кожи |
| Яркость | `tv_picture_color_tune_brightness_flesh_tone` | Яркость кожи |

---

## 3. ВАЖНО: имена ключей

Вендор использует **опечатки** в именах ключей:

| Вендорское имя | Что означает | Исправлять нельзя |
|---|---|---|
| `cvan` | Cyan (голубой) | ❌ ключ исторический |
| `megenta` | Magenta (пурпурный) | ❌ ключ исторический |

**Ключи писать ровно так, как указано** — иначе OEM-сервис не применит.

---

## 4. Требования к UI

### 4.1 Размещение

Страница **«Изображение»** → существующая группа **«Цвет и баланс белого»** → пункт
**«Цветокоррекция»** (переход на новый экран).

### 4.2 Экран «Цветокоррекция»

**21 параметр — это много для одного экрана.** Предлагается структура из 7 групп:

```
Цветокоррекция
  ┌─ Красный ─────────────────────┐
  │  Оттенок            [slider]   │
  │  Насыщенность       [slider]   │
  │  Яркость            [slider]   │
  ├─ Зелёный ──────────────────────┤
  │  ...                           │
  ├─ Синий ────────────────────────┤
  ├─ Голубой ──────────────────────┤
  ├─ Пурпурный ────────────────────┤
  ├─ Жёлтый ───────────────────────┤
  ├─ Телесный ─────────────────────┤
  └─ Сброс ──────────────────────────┘
```

### 4.3 Тип контрола

**SeekBarPreference** (слайдер) с:
- `min = 0`, `max = 100`
- `seekBarIncrement = 1`
- показ текущего значения (`showSeekBarValue = true`)
- шаг **1** (не 10, не 5 — пользователь должен видеть точное значение)

### 4.4 Значения по умолчанию

**50** = нейтраль. Кнопка «Сбросить цветокоррекцию» ставит все 21 в 50.

### 4.5 Отображение


- Заголовки групп — **названия цветов на русском**
- Для телесного — подчёркнуть важность («влияет на оттенок кожи»)
- Показывать **цветной индикатор** рядом с заголовком группы (если возможно)

---

## 5. Рекомендуемые подписи (русский)

| Сектор | Подпись группы |
|---|---|
| Red | **Красный** |
| Green | **Зелёный** |
| Blue | **Синий** |
| Cyan | **Голубой** |
| Magenta | **Пурпурный** |
| Yellow | **Жёлтый** |
| Flesh | **Телесный / Кожа** |

Параметры:
- `hue_*` → **Оттенок**
- `saturation_*` → **Насыщенность**
- `brightness_*` → **Яркость**

---

## 6. Технические требования

### 6.1 Механизм

**Только `Settings.Global`.** Все 21 ключ уже существуют и слушаются
OEM-сервисом `agent.tvmenusettingsservice`, который применяет их мгновенно
(`TV_MtkTvConfig.setConfigValue(..., isUpdate=3)`).

**Проверено:** все 21 ключ возвращают `return=0` — работают.

### 6.2 Код (пример для одного параметра)

```java
private static final String KEY_HUE_RED = "tv_picture_color_tune_hue_red";

SeekBarPreference hueRed = new SeekBarPreference(context);
hueRed.setKey(KEY_HUE_RED);
hueRed.setTitle("Оттенок");
hueRed.setMin(0);
hueRed.setMax(100);
hueRed.setSeekBarIncrement(1);
hueRed.setShowSeekBarValue(true);
hueRed.setDefaultValue(50);
```

### 6.3 Чтение/запись

```java
int value = Settings.Global.getInt(getContentResolver(), KEY, 50);
Settings.Global.putInt(getContentResolver(), KEY, newValue);
```

### 6.4 Сброс

```java
private void resetColorCorrection() {
    String[] keys = {
        "tv_picture_color_tune_hue_red", "tv_picture_color_tune_saturation_red", "tv_picture_color_tune_brightness_red",
        "tv_picture_color_tune_hue_green", "tv_picture_color_tune_saturation_green", "tv_picture_color_tune_brightness_green",
        "tv_picture_color_tune_hue_blue", "tv_picture_color_tune_saturation_blue", "tv_picture_color_tune_brightness_blue",
        "tv_picture_color_tune_hue_cvan", "tv_picture_color_tune_saturation_cvan", "tv_picture_color_tune_brightness_cvan",
        "tv_picture_color_tune_hue_megenta", "tv_picture_color_tune_saturation_megenta", "tv_picture_color_tune_brightness_megenta",
        "tv_picture_color_tune_hue_yellow", "tv_picture_color_tune_saturation_yellow", "tv_picture_color_tune_brightness_yellow",
        "tv_picture_color_tune_hue_flesh_tone", "tv_picture_color_tune_saturation_flesh_tone", "tv_picture_color_tune_brightness_flesh_tone"
    };
    for (String k : keys) {
        Settings.Global.putInt(getContentResolver(), k, 50);
    }
}
```

---

## 7. Что НЕ добавлять

| Не добавлять | Причина |
|---|---|
| `tv_picture_color_tune_gain_*` | **Уже есть** в моде |
| `tv_picture_color_tune_offset_*` | **Уже есть** в моде |
| `tv_picture_color_tune_enable` | **Уже есть** в моде |
| Цветовую температуру | **Уже есть** (пресеты) |

**Добавлять строго 21 параметр.**

---

## 8. Предупреждения для пользователя (в UI)

Рекомендуется добавить вверху экрана пояснение:

> Цветокоррекция по секторам. Значение 50 — нейтраль.
> 0 — минимум, 100 — максимум.
> Влияет на видеоконтент; интерфейс Android не затрагивает.

И для телесного сектора:

> Оттенок кожи. Небольшие изменения заметны сильнее, чем на других цветах —
> двигайте по 1–2 шага.

---

## 9. Проверка после реализации

1. Открыть экран — все 21 слайдер показывают текущее значение (по умолчанию 50)
2. Изменить один параметр — значение сохраняется после перезапуска экрана
3. Проверить в логе применение:
   ```
   adb logcat | grep tv_picture_color_tune
   ```
   Должно быть: `agent.tvmenusettingsservice: settingItemId = tv_picture_color_tune_hue_red`
   и `TV_MtkTvConfig: Leave setConfigValue, return value = 0`
4. Кнопка сброса — все 21 возвращаются в 50
5. Визуальная проверка: изменить `saturation_green` на 20 — трава должна стать менее насыщенной

---

## 10. Дополнительно: что даёт эта функция

**Цветокоррекция по секторам** — это то же, что 6-осевая калибровка в профессиональных
мониторах. Позволяет:

- убрать перенасыщенный красный, не трогая остальные цвета
- исправить «ядовитую» зелень
- выровнять оттенок кожи
- скорректировать уход цвета в тенях

**Обычно это платная функция** в телевизорах (входит в «профессиональные режимы»).
У нас она доступна бесплатно, но не выведена в UI.

---

## 11. Ссылки на документацию

| Документ | Содержание |
|---|---|
| `docs/apps/CODEX-TZ-PICTURE-SOUND-SWITCHES.md` | раздел 2A — полный список цветокоррекции, уже проверенный |
| `docs/hardware/HARDWARE-FEATURES-MAP.md` | карта функций |
| `docs/hardware/REMAINING-FUNCTIONS-TO-TEST.md` | оставшиеся задачи |
