# FlixTone Home 8054

Минимальная адаптация [tvOS-Launcher](https://github.com/techgenius1/tvOS-Launcher)
по [LAUNCHER-FULL-SPEC.md](../../docs/apps/LAUNCHER-FULL-SPEC.md).
База исходников: `14973fcb38f709ff99b7925e1c7df5f33fb8ce27`, Apache-2.0.
Сохраняются package `com.techgenius.tvoslauncher` и имя `.PowerService`, чтобы
не менять существующую запись Accessibility при совместимом обновлении APK.

## Состав

- Главный экран: пять вариантов часов, дата, один профиль, текущая погода, док до 8 приложений.
- «Все приложения»: TV и обычные Android-приложения; удержание OK меняет состав дока.
- Настройка: положение проектора → системный язык → сеть → город и имя профиля.
- Recent Apps: Accessibility overlay, двойной MENU, переключение задач, закрытие с системным разрешением.
- Статические обои: шесть исходных JPG 3840×2160 и пользовательское изображение через Android picker.
- Настройки: внешний вид, профиль, город, HOME, кнопки, язык, сброс.
- HDMI: только точные входы HW6 и HW7.

ADB, сервер, обновления, деблоатер, динамические сцены, видео, Continue Watching,
поиск, презентации и несколько профилей в APK не входят. Встроенных библиотек `.so` нет.
`Glyphs` и `WeatherIcons` сохранены из upstream; логика истории Recent Apps адаптирована.
Крупные экраны и сервис кнопок переписаны, чтобы не сохранять зависимости удалённых компонентов.

## Сборка

Требуются PowerShell 7, JDK 21, Android SDK platform 33 или новее и build-tools 36.0.0.
Зависимостей Gradle/Maven/AndroidX нет. Пример сборки без подписи:

```powershell
./build-local.ps1 -AndroidSdk C:\Android\Sdk -JavaHome 'C:\Program Files\Microsoft\jdk-21.0.13.102-hotspot' -Unsigned
./test-local.ps1 -JavaHome 'C:\Program Files\Microsoft\jdk-21.0.13.102-hotspot'
```

Для подписи передать **внешние** файлы ключа и сертификата:

```powershell
./build-local.ps1 -AndroidSdk C:\Android\Sdk -JavaHome 'C:\Program Files\Microsoft\jdk-21.0.13.102-hotspot' `
  -PlatformKey C:\private\platform.pk8 -PlatformCertificate C:\private\platform.x509.pem
```

Скрипт проверяет SHA-256 сертификата
`c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8`,
подпись APK, zipalign и предел 5 MiB. Неподписанный файл имеет суффикс `-unsigned`.
Локальные ключи не включаются в Git. Сертификат проекта совпадает с публичным
AOSP platform test certificate: это проверено сравнением SHA-256 DER-сертификатов.
CI получает соответствующий публичный тестовый ключ из официального AOSP mirror,
commit `045a3d6a3e359633a14853a5a5e1e4f2a11cbdae`, во временный каталог runner;
ключ не включается в artifact. Сборка не подключается к проектору.

## Android 13 и системные разрешения

| Операция | Реализация и ограничение |
|---|---|
| Язык системы | AOSP `IActivityManager.updatePersistentConfiguration`, `CHANGE_CONFIGURATION`; при отказе меняется язык только лаунчера и показывается сообщение |
| Языки | Список локалей из системных Android assets, затем Java locale fallback; собственные подписи RU/EN, для остальных языков английский fallback |
| Wi-Fi | Свой список сетей, runtime-разрешения, `addNetworkPrivileged`, `NETWORK_SETTINGS`; при отказе или Enterprise/WEP открываются системные настройки с возвратом в тот же шаг |
| Пропуск сети | Только если уже есть Wi-Fi/Ethernet; проверяется подключение, доступ в интернет не является условием завершения |
| Погода | Координаты Android `LocationManager`, подтверждение определённого города; ручной поиск Open-Meteo; пропуск отключает погоду |
| Recent Apps | Задачи с `REAL_GET_TASKS` + сохранённая история Accessibility + UsageStats. История не доказывает наличие процесса в RAM; это указано на экране |
| Закрытие | `forceStopPackage`, только при `FORCE_STOP_PACKAGES`; HOME/IME/SystemUI защищены; неуспешная операция не удаляет карточку |
| HOME | Android HOME role/system chooser. Shell-команда из процесса APK не повышает права |
| Двойной MENU | Первый короткий MENU передаётся приложению, второй перехватывается, окно 500 мс; удержание и отменённые события исключены |

Platform-подпись не означает `android.uid.system`. Shared UID не добавлен: это нарушило бы
совместимость обновления уже установленного пакета. Наличие signature-разрешений и доступность
vendor API проверяются на самом 8054. Accessibility включается пользователем, настройки других
сервисов не перезаписываются. BootReceiver запускает HOME только когда выбран этот лаунчер.

## Положение проектора

`STATIC_CONFIRMED`: OEM KuSource `com.coolux.source`, versionCode 41/versionName 5.3:
`ProjectModelActivity.enterClick` и `ImageUtils.setProjectorModeDirectValue`.

| Карточка | OEM значение |
|---|---:|
| Настольный спереди | 0 |
| Потолочный спереди | 3 |
| Настольный сзади | 1 |
| Потолочный сзади | 2 |

Маршрут: explicit service `mediatek.factorymenu.ui/mediatek.tvsetting.factory.ui.ApiService`,
extra `projector_mode_value`. Чтение: `persist.rjpj.projector.mode`.
Код ограничен machine id 8054; запись предполагаемых ключей из ТЗ не используется.
Успех readback подтверждает состояние свойства; оптический эффект требует проверки владельцем.
Предусмотрен переход в OEM-экран, если API не доступен. Шаг не завершится с неизвестным режимом.

## Проверка на проекторе

Статус аппаратных функций, RAM, CPU и FPS: **не проверено** до протокола с новым APK.
Порядок установки, снимок состояния и откат: [DEVICE-TEST.md](DEVICE-TEST.md).
