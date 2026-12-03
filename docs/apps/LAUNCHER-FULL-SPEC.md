# ПОЛНОЕ ТЗ: минималистичный лаунчер для проектора 8054

> Уточнение от 3 декабря 2026: полный профиль кнопок и приёмку первой прошивки задаёт [план v1](../tasks/FIRMWARE-V1-BUILD-PLAN-8054.md). Целевой вызов Recent Apps — длинное HOME; короткое MENU передаётся приложению. Переход выполняется после проверки системного глобального обработчика; прежняя схема двойного MENU и её пример ниже относятся к предыдущему варианту. Глобальные Settings/SOURCE, голосовой ввод и UI4K проверяются по новому плану. Это требование, а не отчёт о готовой реализации.

Дата: 2026-12-03
База: https://github.com/techgenius1/tvOS-Launcher (v2.3.0, Apache-2.0)
Цель: урезать, переделать под проектор, встроить первоначальную настройку, сохранить Recent Apps
Устройство: FlixTone D11 8054, MTK mt9660/mt5873, Android 13, armeabi-v7a, density 320, 1920×1080

---

# ЧАСТЬ 1. ОБЩЕЕ

## 1.1 Что делаем

Берём tvOS-Launcher (52 файла, 2.69 МБ Java), урезаем до минимума (~1.2 МБ),
переделываем под проектор, добавляем экран первоначальной настройки.

## 1.2 Целевые характеристики

| Параметр | Цель |
|---|---|
| Размер APK | **4-5 МБ** (сейчас 7.1 МБ) |
| Размер кода | **~1.2 МБ** (сейчас 2.69 МБ) |
| Потребление RAM | **< 100 МБ** в покое |
| CPU в покое | **< 1%** |
| Частота кадров | 60 FPS при навигации |
| Совместимость | armeabi-v7a, Android 13 (API 33) |
| Подпись | platform key (`c8a2e9bc…`) |

## 1.3 Что НЕ делаем

- Видео-обои (нагрузка на VDEC, нагрев)
- Динамические обои с параллаксом
- Эффект стекла / blur / градиенты
- ADB-сервер внутри лаунчера
- Деблоатер (CleanYourTV)
- Автообновления с GitHub
- Continue Watching (на первом этапе — под вопросом)
- Профили (один профиль)

---

# ЧАСТЬ 2. АРХИТЕКТУРА

## 2.1 Структура после урезания

```
tvOS-Launcher-Minimal
├── MainActivity.java              — главный экран
│     ├── Часы (варианты)
│     ├── Имя профиля
│     ├── Погода (текущая)
│     ├── Док с приложениями (внизу)
│     └── Кнопка «Все приложения»
├── AllAppsActivity.java           — все приложения (exported)
├── RecentAppsActivity.java        — недавние приложения (overlay)
├── HomeDashboard.java             — урезан: часы + погода
├── Weather.java                   — Open-Meteo
├── WeatherView.java               — отображение
├── WeatherIcons.java              — иконки погоды
├── SetupActivity.java             — ПЕРВЫЙ ЗАПУСК (4 шага)
├── SettingsActivity.java          — минимальные настройки
├── Inputs.java                    — только HDMI 1 и HDMI 2
├── I18n.java                      — локализация (все языки Android)
├── Model.java                     — модель данных
├── PowerService.java              — Accessibility (перехват кнопок)
├── BootReceiver.java              — автозапуск
├── Ui.java                        — UI-хелперы (без стекла)
├── Glyphs.java                    — иконки
└── WallpaperManager2.java         — управление обоями (новый)
```

## 2.2 Что удалить (полный список)

| Файл | Размер | Причина |
|---|---|---|
| `LocalAdb.java` | 103 КБ | ADB не нужен |
| `AdbWifi.java` | 86 КБ | ADB не нужен |
| `AdminServer.java` | — | Админ-сервер не нужен |
| `Pairing.java` | — | Сопряжение ADB не нужно |
| `Perms.java` | — | Выдача разрешений не нужна |
| `CleanYourTv.java` | 151 КБ | Деблоатер не нужен |
| `AppUpdater.java` | 70 КБ | Автообновления не нужны |
| `UpdateFileProvider.java` | — | Для обновлений |
| `Scenes.java` | 110 КБ | Динамические обои |
| `SceneHome.java` | 172 КБ | Эффект глубины |
| `NotesCalendarWidgets.java` | 59 КБ | Виджет календаря |
| `News.java` | — | Виджет новостей |
| `CustomMedia.java` | 129 КБ | Continue Watching (пока удалить) |
| `MediaWatchService.java` | 59 КБ | Для Continue Watching |
| `WatchPopup.java` | 51 КБ | Для Continue Watching |
| `WatchCloud.java` | — | Для Continue Watching |
| `StremioCloud.java` | — | Интеграция Stremio |
| `NuvioCloud.java` | — | Интеграция Nuvio |
| `Search.java` | 51 КБ | Поиск (не проверен) |
| `SearchPanel.java` | 89 КБ | Поиск |
| `SearchOverlayActivity.java` | — | Поиск |
| `Suggestions.java` | — | Поиск |
| `NowInCinemas.java` | — | Трейлеры |
| `TrailerActivity.java` | — | Трейлеры |
| `PresentationActivity.java` | — | Презентации |
| `present/` (папка) | — | Презентации |
| `AirPlayGuard.java` | — | Защита AirPlay |
| `SleepReceiver.java` | — | Таймер сна |
| `Profiles.java` | — | Профили (один профиль) |
| `Repo.java` | — | Упростить до Model |
| `ControlPanelOverlay.java` | 116 КБ | Панель управления (упростить) |
| `ButtonMapper.java` | 51 КБ | Оставить базовое (см. §2.3) |

**Итого удаляется ~1.5 МБ.**

## 2.3 Что оставить и как изменить

| Файл | Действие |
|---|---|
| `MainActivity.java` (284 КБ) | Убрать вызовы удалённых компонентов, упростить |
| `HomeDashboard.java` (220 КБ) | Урезать до часов + погоды |
| `SetupActivity.java` (64 КБ) | **Переписать** — 4 шага |
| `SettingsActivity.java` (314 КБ) | **Переписать с нуля** (~30 КБ) |
| `PowerService.java` (79 КБ) | **Оставить** — перехват кнопок |
| `ButtonMapper.java` (51 КБ) | **Оставить** — настройка кнопок в меню |
| `ControlPanelOverlay.java` (116 КБ) | **Оставить**, но упростить (убрать стекло) |
| `RecentAppsOverlay.java` (65 КБ) | **Оставить** — Recent Apps (см. §5) |
| `Inputs.java` | **Переделать** — 2 HDMI |
| `Ui.java`, `Glyphs.java` | Оставить базу, убрать стекло |

---

# ЧАСТЬ 3. ЭКРАН ПЕРВОНАЧАЛЬНОЙ НАСТРОЙКИ

## 3.1 Общие требования

- Показывается **только один раз** при первом запуске
- Флаг: `setup_complete = true` в `SharedPreferences`
- Пропуск невозможен (кроме случаев, когда всё уже настроено)
- Навигация D-Pad: влево/вправо/вверх/вниз, OK — выбор
- Кнопка «Назад» на предыдущий шаг (кроме первого)
- Кнопка «Далее» — на следующий шаг
- Кнопка «Пропустить» — только для шага погоды

## 3.2 Шаг 1: Положение проектора

**Картинки (4 шт., 512×384, PNG с прозрачностью):**
```
res/drawable-nodpi/proj_desktop_front.png    — Настольный спереди
res/drawable-nodpi/proj_ceiling_front.png    — Потолочный спереди
res/drawable-nodpi/proj_desktop_rear.png     — Настольный сзади
res/drawable-nodpi/proj_ceiling_rear.png     — Потолочный сзади
```

**UI:**
- Заголовок: «Как установлен проектор?»
- Сетка 2×2 из карточек с картинками
- Подпись под каждой картинкой
- Выбранная карточка — подсвечена (рамка + подложка)

**Действие при выборе:**
- Сохранить выбор в настройки
- Применить к системе (см. §3.2.1)

## 3.2.1 Как применять положение проектора

**ВАЖНО:** нужно выяснить, какая настройка отвечает за положение в OEM.

Проверить на устройстве:
```bash
adb shell "settings list global | grep -iE 'orientation|flip|projection|keystone'"
adb shell "getprop | grep -iE 'orientation|flip|projection'"
```

**Кандидаты:**
- `persist.projector.orientation`
- `persist.rjpj.projector.position`
- `tv_picture_projection_mode`

**Ожидаемые значения:** 0=спереди, 1=сзади, 2=потолочный спереди, 3=потолочный сзади (или другой порядок — уточнить).

**Если настройка не найдена:** использовать OEM-приложение (вызвать его экран положения). Но лучше найти настройку.

## 3.3 Шаг 2: Язык

**Требование:** все языки из Android.

**Реализация:**
```java
LocaleList locales = LocaleList.getDefault();
// или
Locale[] available = Locale.getAvailableLocales();
```

**UI:**
- Список языков в две колонки (или скролл)
- Показывать название на родном языке + английском
- Выбранный — подсвечен
- По умолчанию — русский (или системный)

**Сохранение:**
```java
Settings.Global.putString(getContentResolver(), "system_locales", locale.toLanguageTag());
```

И/или через `I18n.setLocale()`.

## 3.4 Шаг 3: WiFi

**Требование:** подключение к WiFi.

**Реализация:**
- Проверить `WifiManager.isWifiEnabled()`
- Если не включён — включить
- Показать список сетей (`WifiManager.startScan()`)
- Выбор сети → ввод пароля (стандартная клавиатура)
- Подключение через `WifiManager.WifiConfiguration` или `ConnectivityManager.requestNetwork()`

**UI:**
- Список сетей с иконкой уровня сигнала
- Замок для защищённых
- Кнопка «Обновить»

**Альтернатива (проще):** открыть стандартные настройки WiFi:
```java
startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));
```
Но тогда пользователь выйдет из визарда — неудобно.

**Рекомендация:** свой список сетей.

## 3.5 Шаг 4: Местоположение (погода)

**Требование:** город для погоды из системы (`LocationManager`).

**Реализация:**
1. Запросить разрешение `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`
2. Получить координаты через `LocationManager.getLastKnownLocation()`
3. Определить город по координатам (геокодинг через `Geocoder` или Open-Meteo API)
4. Если не удалось — показать список городов для ручного выбора

**UI:**
- Заголовок: «Откуда показывать погоду?»
- Карточка «Определено автоматически: Москва» (если удалось)
- Кнопка «Выбрать другой город» → список
- Кнопка «Пропустить» → погода не показывается

**Сохранение:**
```java
SharedPreferences: weather_city, weather_lat, weather_lon
```

## 3.6 После настройки

- Сохранить `setup_complete = true`
- Открыть `MainActivity`
- Показать подсказку: «Настройка завершена. Добро пожаловать!»

---

# ЧАСТЬ 4. ГЛАВНЫЙ ЭКРАН

## 4.1 Структура

```
┌─────────────────────────────────────────────────────────┐
│  [Погода]                              [Настройки]        │
│                                                          │
│                    14:35                                 │
│                  Пятница, 3 декабря                     │
│                     Иван                                 │
│                                                          │
│  ┌──────────────────────────────────────────────────┐  │
│  │  [App1] [App2] [App3] [App4] [App5] [App6]       │  │
│  │                    Док                            │  │
│  └──────────────────────────────────────────────────┘  │
│                                                          │
│              [Все приложения]                            │
└─────────────────────────────────────────────────────────┘
```

## 4.2 Элементы

### 4.2.1 Часы

**Варианты (выбор в настройках):**
1. **Большие горизонтальные** — ЧЧ:ММ, 96sp, по центру
2. **Большие вертикальные** — ЧЧ над ММ, 72sp
3. **Компактные с датой** — ЧЧ:ММ + дата, 48sp, слева
4. **Тонкие** — ЧЧ:ММ, 96sp, light шрифт
5. **Жирные** — ЧЧ:ММ, 96sp, bold шрифт

**Требование:** показывать текущее время, обновлять каждую минуту.

### 4.2.2 Погода

- Иконка состояния (солнце/облако/дождь)
- Температура (`+5°`)
- Название города
- Опционально: прогноз на завтра

**Источник:** Open-Meteo API (без ключа).

### 4.2.3 Имя профиля

- Вводится при первой настройке (из `SetupActivity`)
- Отображается под часами
- Можно изменить в настройках

### 4.2.4 Док с приложениями

- Горизонтальный список приложений
- 6-8 приложений
- Прокрутка D-Pad влево/вправо
- Фокус — подсветка
- Enter — запуск

### 4.2.5 Кнопка «Все приложения»

- Открывает `AllAppsActivity`
- Или модальное окно

## 4.3 Навигация

- D-Pad: влево/вправо по доку
- Вверх: к часам/погоде
- Вниз: к доку
- OK: выбор/запуск
- HOME: возврат на главный экран
- MENU (двойное): Recent Apps (см. §5)

---

# ЧАСТЬ 5. RECENT APPS (меню запущенных приложений)

## 5.1 Требование

**Меню запущенных приложений должно:**
- Открываться по **двойному MENU** из **любого приложения**
- Показывать список запущенных приложений
- Позволять **переключаться** между ними
- Позволять **закрывать** их

## 5.2 Что уже есть

**`RecentAppsOverlay.java` (65 КБ)** — уже реализован в tvOS.

**`PowerService.java` (79 КБ)** — Accessibility-сервис, перехватывает кнопки.

**Проверено на устройстве:**
```
enabled_accessibility_services = com.techgenius.tvoslauncher/.PowerService
accessibility_enabled = 1
```

**PowerService уже включён и работает.**

## 5.3 Как реализовать

### 5.3.1 Перехват кнопки

`PowerService` (AccessibilityService):
```java
@Override
protected boolean onKeyEvent(KeyEvent event) {
    if (event.getKeyCode() == KeyEvent.KEYCODE_MENU && event.getAction() == ACTION_UP) {
        long now = System.currentTimeMillis();
        if (now - lastMenuPress < 500) {  // двойное нажатие
            openRecentApps();
            return true;
        }
        lastMenuPress = now;
    }
    return super.onKeyEvent(event);
}
```

### 5.3.2 Открытие overlay

```java
private void openRecentApps() {
    Intent intent = new Intent(this, RecentAppsActivity.class);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                    Intent.FLAG_ACTIVITY_CLEAR_TOP |
                    Intent.FLAG_ACTIVITY_NO_ANIMATION);
    startActivity(intent);
}
```

`RecentAppsActivity`:
```xml
<activity
    android:name=".RecentAppsActivity"
    android:exported="true"
    android:launchMode="singleInstance"
    android:theme="@android:style/Theme.Translucent.NoTitleBar.Fullscreen"
    android:excludeFromRecents="true"
    android:screenOrientation="landscape" />
```

### 5.3.3 Список приложений

```java
ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
List<ActivityManager.AppTask> tasks = am.getAppTasks();
// или
List<ActivityManager.RunningAppProcessInfo> processes = am.getRunningAppProcesses();
```

**Проблема:** `getRunningAppProcesses()` возвращает только свой процесс на Android 5+.
**Решение:** использовать `ActivityManager.getRecentTasks()` (требует `REAL_GET_TASKS`) или
`UsageStatsManager` (требует `PACKAGE_USAGE_STATS`).

**tvOS использует:** `UsageStatsManager` + `MediaSessionManager`.

### 5.3.4 Переключение

При выборе приложения:
```java
Intent intent = getPackageManager().getLaunchIntentForPackage(packageName);
intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
startActivity(intent);
```

### 5.3.5 Закрытие

```java
ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
am.killBackgroundProcesses(packageName);
```
Или `am.forceStopPackage()` (требует системных прав — у нас uid system).

---

# ЧАСТЬ 6. НАСТРОЙКИ (МИНИМАЛЬНЫЕ)

## 6.1 Структура

```
Настройки
├── Внешний вид
│     ├── Обои (встроенные / свои)
│     ├── Вид часов (5 вариантов)
│     └── Показывать погоду (вкл/выкл)
├── Профиль
│     ├── Имя
│     └── Аватар
├── Погода
│     └── Город
├── Лаунчер
│     └── Лаунчер по умолчанию (выбор)
├── Кнопки
│     └── Настройка кнопок пульта (из ButtonMapper)
├── Язык
└── Сброс
      └── Сбросить настройки лаунчера
```

## 6.2 Выбор лаунчера по умолчанию

**Требование владельца:** пользователь может выбрать свой лаунчер.

**Реализация:**
```java
Intent homeIntent = new Intent(Intent.ACTION_MAIN);
homeIntent.addCategory(Intent.CATEGORY_HOME);
List<ResolveInfo> launchers = getPackageManager()
    .queryIntentActivities(homeIntent, 0);
// Показать список с иконками и названиями
```

**Переключение:**
```java
// Требует системных прав или ADB
Runtime.getRuntime().exec(new String[]{
    "cmd", "package", "set-home-activity", componentName.flattenToString()
});
```

**Альтернатива:** открыть системный диалог выбора:
```java
Intent intent = new Intent(Settings.ACTION_HOME_SETTINGS);
startActivity(intent);
```

---

# ЧАСТЬ 7. ИСТОЧНИКИ СИГНАЛА

## 7.1 Требование

Только **2 HDMI**: HDMI 1 и HDMI 2.

## 7.2 Реализация

**Известно:**
```
ro.rjpj.hdmi.port.count = 2
ro.rjpj.hdmi.ports = HW6:HDMI1,HW7:HDMI2
tv_input регистрирует 4 логических (HW5–HW8), физических 2
```

**Фильтр:**
```java
TvInputManager tvInputManager = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
List<TvInputInfo> inputs = tvInputManager.getTvInputList();
for (TvInputInfo input : inputs) {
    String id = input.getId();
    if (id.contains("HW6") || id.contains("HW7")) {
        // показать
    }
}
```

**Или через OEM-настройку:**
```java
// com.mediatek.tvinput
```

---

# ЧАСТЬ 8. ЧАСЫ

## 8.1 Варианты (5 шт.)

| № | Название | Описание |
|---|---|---|
| 1 | Большие горизонтальные | ЧЧ:ММ, 96sp, центр |
| 2 | Большие вертикальные | ЧЧ над ММ, 72sp, центр |
| 3 | Компактные с датой | ЧЧ:ММ + дата, 48sp, слева |
| 4 | Тонкие | ЧЧ:ММ, 96sp, light |
| 5 | Жирные | ЧЧ:ММ, 96sp, bold |

## 8.2 Реализация

```java
// В настройках выбор
SharedPreferences: clock_style = 0..4

// В MainActivity
switch (clockStyle) {
    case 0: setupBigHorizontalClock(); break;
    case 1: setupBigVerticalClock(); break;
    ...
}
```

---

# ЧАСТЬ 9. ОБОИ

## 9.1 Требование

- Встроенные картинки (6 шт., 4K, уже получены)
- Свои картинки из памяти
- **Без** видео и динамики

## 9.2 Встроенные обои

```
assets/wallpapers/fon_gradient_fioletovyj_1329269_3840x2160.jpg
assets/wallpapers/gory_vershin_tuman_134301_3840x2160.jpg
assets/wallpapers/grani_struktura_teni_834441_3840x2160.jpg
assets/wallpapers/linii_polosy_poverhnost_182043_3840x2160.jpg
assets/wallpapers/ostrov_skaly_reka_1333315_3840x2160.jpg
assets/wallpapers/ozero_derevia_gory_1345936_3840x2160.jpg
```

## 9.3 Свои обои

```java
Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
intent.setType("image/*");
startActivityForResult(intent, REQUEST_PICK_WALLPAPER);
```

## 9.4 Применение

```java
ImageView wallpaper = findViewById(R.id.wallpaper);
Glide / Picasso / свой загрузчик
// Или:
Bitmap bmp = BitmapFactory.decodeStream(inputStream);
wallpaper.setImageBitmap(bmp);
```

---

# ЧАСТЬ 10. СТИЛЬ

## 10.1 Тёмная тема (как OEM TV Settings)

| Элемент | Цвет |
|---|---|
| Фон | `#FF1A1A1A` |
| Карточка | `#FF292929` |
| Карточка (фокус) | `#FF3D3D3D` |
| Текст основной | `#FFFFFFFF` |
| Текст вторичный | `#FFB3B3B3` |
| Акцент | `#FF4285F4` (синий) |
| Рамка фокуса | `#FFFFFFFF`, 2dp |

## 10.2 Требования

- **Без стекла** (никакого blur)
- **Без градиентов** на кнопках
- Плоские карточки, закругление 8-12 dp
- Фокус: подсветка фона + рамка
- Анимации: минимальные (150-200 мс)

## 10.3 Шрифты

- Roboto (системный)
- Размеры: заголовки 24-32sp, текст 16-20sp, часы 48-96sp

---

# ЧАСТЬ 11. ПЛАН РАБОТ

## Этап 1: Урезание (1 день)

1. Удалить 30+ файлов
2. Убрать вызовы из `MainActivity`, `SettingsActivity`
3. Собрать, проверить компиляцию
4. Установить, проверить запуск

**Критерий:** APK < 5 МБ, лаунчер запускается.

## Этап 2: Первоначальная настройка (2 дня)

1. Переписать `SetupActivity` — 4 шага
2. Положение проектора (4 картинки)
3. Язык (все из Android)
4. WiFi (список сетей)
5. Местоположение (LocationManager)

**Критерий:** визард проходит все 4 шага, настройки сохраняются.

## Этап 3: Главный экран (2 дня)

1. Часы — 5 вариантов
2. Погода (Open-Meteo)
3. Имя профиля
4. Док с приложениями
5. Кнопка «Все приложения»

**Критерий:** главный экран работает, часы идут, погода загружается.

## Этап 4: Recent Apps (1 день)

1. Сохранить `RecentAppsOverlay`
2. Перехват двойного MENU через `PowerService`
3. Список приложений
4. Переключение
5. Закрытие

**Критерий:** двойное MENU открывает меню из любого приложения.

## Этап 5: Настройки (1 день)

1. Минимальный `SettingsActivity`
2. Выбор обоев
3. Выбор часов
4. Выбор лаунчера по умолчанию
5. Сброс

**Критерий:** все настройки работают и сохраняются.

## Этап 6: Стиль и полировка (1 день)

1. Убрать стекло
2. Тёмная тема
3. Анимации
4. Проверка на density 320

**Критерий:** стиль совпадает с мод-меню.

## Этап 7: Интеграция (1 день)

1. Подписать platform key
2. Установить
3. Назначить HOME
4. Проверить после перезагрузки

**Критерий:** лаунчер работает как домашний экран.

---

# ЧАСТЬ 12. РИСКИ

| Риск | Оценка | Митигация |
|---|---|---|
| Удаление нужного компонента | средний | Проверять ссылки |
| Recent Apps не работает через PowerService | средний | Тестировать на устройстве |
| WiFi-визард требует разрешений | средний | Запрашивать при первом запуске |
| Положение проектора не применяется | высокий | Найти OEM-настройку |
| Density 320 — крупные элементы | средний | Тестировать визуально |
| `zxlauncher` нельзя отключить | низкий | platform key + pm disable |
| Языки не переключаются | средний | Проверить `system_locales` |

---

# ЧАСТЬ 13. ЧТО НУЖНО УТОЧНИТЬ

| № | Вопрос | Как выяснить |
|---|---|---|
| 1 | Какая OEM-настройка отвечает за положение проектора? | `settings list global \| grep -i orient` |
| 2 | Как zxlauncher обрабатывает двойное MENU? | Logcat при нажатии |
| 3 | Какие приложения в доке по умолчанию? | Решить после сборки |
| 4 | Нужны ли профили (несколько пользователей)? | Владелец: один профиль |
| 5 | Нужен ли Continue Watching? | Владелец: посмотреть визуально |

---

# ЧАСТЬ 14. ССЫЛКИ

| Документ | Содержание |
|---|---|
| `docs/apps/LAUNCHER-MINIMAL-PLAN.md` | Исходный план, аудит компонентов |
| `docs/apps/TVOS-LAUNCHER-ANALYSIS.md` | Анализ и сборка лаунчера |
| `_repos/tvOS-Launcher/` | Исходники |
| `_repos/tvOS-Launcher/build-local.ps1` | Скрипт сборки |
| `_repos/tvOS-Launcher/res/drawable-nodpi/proj_*.png` | Картинки положений |
| `_repos/tvOS-Launcher/assets/wallpapers/*.jpg` | Обои |
