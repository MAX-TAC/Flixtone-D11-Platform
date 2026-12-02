# tvOS-Launcher для проектора 8054: анализ и сборка

Дата: 2026-12-02
Источник: https://github.com/techgenius1/tvOS-Launcher (v2.3.0, commit на момент клонирования)

---

## 1. Итог: СБОРКА УСПЕШНА

Проверено на нашей машине — APK собран и подписан платформенным ключом проекта:

```
build\tvos-home.apk — 7 181 961 байт
Подпись: platform key
  SHA-256: c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8
  DN: CN=Android, O=Android, C=US
```

**Это тот же ключ, которым подписан наш мод TVSettingsPlus** — значит APK можно
устанавливать как системное приложение (или обновлять системные пакеты).

---

## 2. Совместимость с 8054

| Параметр | tvOS-Launcher | Проектор 8054 | Вердикт |
|---|---|---|---|
| Язык | чистый Java, без нативных lib | armeabi-v7a (32-bit) | ✅ архитектурно независим |
| Сборка | javac + jar + d8, без Gradle | те же инструменты есть | ✅ |
| minSdk | 23 (Android 6.0) | Android 13 (API 33) | ✅ |
| targetSdk | 34 | API 33 | ✅ |
| Лицензия | Apache-2.0 | — | ✅ можно модифицировать |
| Размер | ~5.7 МБ (у нас 7.1 МБ с assets) | — | ✅ приемлемо |
| HOME intent | priority 1000, HOME + LEANBACK_HOME | нужен лаунчер | ✅ может заменить стоковый |
| Проекторы | есть режим «HY320 / Projector» для кнопок | пульт IR/RF | 🟡 надо проверить |

---

## 3. Что внутри

- **57 Java-файлов**, 2.7 МБ исходников, 314 классов после компиляции
- **Нет зависимостей**: ни Gradle, ни Kotlin, ни AndroidX
- **Русский язык** в списке локализаций
- **Разрешения**: `QUERY_ALL_PACKAGES`, `WRITE_SECURE_SETTINGS`, `SYSTEM_ALERT_WINDOW`,
  `MANAGE_EXTERNAL_STORAGE`, `DUMP`, `SET_VOLUME_KEY_LONG_PRESS_LISTENER`
- **Компоненты**:
  - `MainActivity` — HOME + LEANBACK_HOME
  - `PowerService` — Accessibility (кнопки пульта, Control Panel)
  - `MediaWatchService` — Notification Listener (Continue Watching)
  - `SetupActivity`, `SettingsActivity`, `SearchOverlayActivity`
  - `SleepReceiver`, `BootReceiver`, `AppUpdater`

## 4. Как собрано у нас

Адаптации к оригинальному `build.ps1`:

| Оригинал | У нас |
|---|---|
| `build-tools\34.0.0` | `build-tools\36.0.0` |
| `platforms\android-34` | `platforms\android-37.0` |
| JDK из `JAVA_HOME` | `C:\Program Files\Microsoft\jdk-21.0.13.102-hotspot` |
| подпись debug.keystore | **platform key** (`_analysis\keys\platform.pk8` + `.x509.pem`) |

**Важная деталь:** `javac` не принимает `@sources.txt` с путями, содержащими пробелы
(наш путь `Flixtone d11`). Решение — передавать файлы напрямую массивом аргументов,
без `@file`. Также нельзя использовать обратные слэши внутри `@file` (интерпретируются
как escape-последовательности).

Полный рабочий скрипт: `build-local.ps1` (в корне клона).

---

## 5. Что нужно доработать под проектор

### Обязательно

1. **Проверить на устройстве:**
   - density 320 при 1920×1080 — не будет ли UI слишком крупным/мелким
   - маппинг кнопок пульта (Home, Back, Menu, громкость)
   - запуск после перезагрузки (BootReceiver)

2. **Замена стокового лаунчера:**
   - `HOME` intent уже есть с priority 1000
   - но стоковый лаунчер (Android TV Home / наш FallbackHome) может перехватывать
   - варианты: `pm set-home-activity`, disable стокового, или доработка `HomeDestination`

3. **Интеграция с нашим модом настроек:**
   - tvOS-Launcher не должен конфликтовать с TvSettingsPlus
   - возможно, вызвать наши настройки проектора из его Control Panel

### Желательно

4. **Русская локализация** — проверить полноту (в списке есть `Russian`)
5. **Continue Watching** — интеграция Lampa/HDrezka (проект поддерживает Lampa)
6. **Кнопки проектора** — режим «HY320 / Projector» адаптировать под наш пульт
7. **Убрать лишнее** — встроенный деблоатер CleanYourTV, GitHub-обновления
   (нам не нужны, могут мешать)

### Риски

| Риск | Оценка |
|---|---|
| Пульт не мапится | средний — надо тестировать |
| Конфликт с OEM-лаунчером | низкий — priority 1000 |
| `QUERY_ALL_PACKAGES` на system-подписи | разрешение даётся автоматически |
| `WRITE_SECURE_SETTINGS` | нужно выдать через adb/pm grant |
| Density 320 | надо визуально проверить |

---

## 6. Следующие шаги

1. **Установить на проектор** (когда включится):
   ```
   adb install -r tvos-home.apk
   ```
   (подпись platform — должна пройти)
2. Проверить: запускается ли, как выглядит при 1920×1080/density 320
3. Проверить кнопки пульта
4. Если работает — настроить как домашний экран:
   ```
   adb shell cmd package set-home-activity com.techgenius.tvoslauncher/.MainActivity
   ```
5. Доработать (если нужно):
   - русские строки
   - кнопки под наш пульт
   - убрать CleanYourTV/автообновления
   - интеграция с нашими настройками

---

## 7. Файлы

| Путь | Что |
|---|---|
| `_repos/tvOS-Launcher/` | клон репозитория |
| `_repos/tvOS-Launcher/build-local.ps1` | адаптированный скрипт сборки |
| `_repos/tvOS-Launcher/build/tvos-home.apk` | собранный APK (подписан platform key) |
| `_analysis/keys/platform.pk8` | ключ подписи |
| `_analysis/keys/platform.x509.pem` | сертификат |
