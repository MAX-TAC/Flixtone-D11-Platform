# Dolby Vision и скрытые настройки 8054 — независимая проверка

1 декабря 2026. Исходное задание и логи: commit **80cee8d4322b3e40c84e41eb0e4e70dbce9afdbd**. Исследование: сохранённый original super8054, DEX/ELF, предоставленные логи, первичные исходники Android13 и разрешённое чтение работающего8054/API33. Установка APK, запуск видео, изменение настроек и перезапуски служб не выполнялись. Один разрешённый временный диагностический DEX был скопирован, неудачно запущен и удалён с проверкой отсутствия. Рабочие настройки не блокировались и не удалялись.

## Обновление 2 декабря

[Уточнение DV-ROOT-CAUSE](DV-ROOT-CAUSE-REVIEW-8054.md): владелец сообщил rc0/mask0 исправленного getter. Агент пробу не повторял. Полная независимая проверка original DOLBY.bin опровергает заполнение всего файла байтом01. Причина отказа и совместимость доноров ещё не закрыты. Более ранние NOT_RUN ниже относятся к состоянию предыдущего сеанса и собственным запускам агента.

## Результат

**Барьер локализован до framework: сам vendor HAL возвращает23 поддерживаемых компонента и ни одного DV.** Штатный `lshal debug` завершился успешно; его раздел Supported components строится из `mStore->listComponents()`. Это не обычный список зарегистрированных HIDL-служб. Значит, фильтрация только в MediaCodecList не объясняет отсутствие DV. Точная причина отказа внутри vendor — capability/init/подготовка Traits — ещё не доказана.

Фабрика `C2MtkFactory.createInterface` проверяет поддержку до создания интерфейса. Запись `C2MtkComponentStore: emplace` относится к внутренней регистрации кандидата; она не доказывает попадание в возвращённые `Traits`. Хеши четырёх исследованных клиентских/vendor-библиотек на устройстве совпали с original8054; статический разбор относится к установленным файлам.

Продолжение, раздел7: дополнительно совпали6хешей, применённая таблица VCU разрешает DVHE/DVAV и подтверждена штатным codec_capability. Прослежен путь запроса профилей до драйвера; выявлен механизм сохранения нулевого результата после начального отказа. Его фактическое срабатывание пока не доказано. Исправленная native-проба собрана/проверена, владелец отложил запуск до окончания фильма.

Два предложенных изменения XML — удаление optional tunneling и добавление выдуманных performance-значений — не обоснованы исходниками Android13 и не устраняют уже отсутствующие HAL Traits. HIDL1.1 сам по себе не требует замены на AIDL для DV. Следующий предмет исследования — vendor factory/capability/init; framework builder нужен далее, если DV появится в HAL, но останется невидим Android.

**Для MtkTvConfig причина «нет Android Context → dtvComRpcInit не сработал» не подтверждена.** Реальная проверенная цепочка этой прошивки — Java → JNI → HIDL `IMtkTvApiConfig/default`. Конструктор не принимает Context. В APK Settings2.40 уже есть собственные определения нужного SDK; создавать второй DexClassLoader первым шагом не нужно. Результат записи из APK ещё не измерялся.

Статусы: **STATIC_CONFIRMED** для указанных файлов, **LOG_CONFIRMED** для предоставленных логов и **DEVICE_READ_CONFIRMED** для списка HAL и четырёх хешей. Ни наличие кода, ни `CFGR_OK` не присваивают функции статус аппаратно работающей.

## 1. Проверка фактов задания

| Утверждение | Независимый результат | Граница доказательства |
|---|---|---|
| HAL зарегистрировал62 компонента, включая22DV | **LOG_CONFIRMED**: пересчитаны62 строки emplace,22 имён dvav/dvhe/dvav1 | Это внутренние записи, не ответ IComponentStore.listComponents |
| HAL действительно публикует DV | **Опровергнуто для текущего сеанса**: штатный dump Supported components содержит23компонента, DV0 | Полный dump завершён; это23компонента, включая encoder, а не23декодера. Точная причина исключения ещё не установлена |
| libcodec2.MTK содержит DVHE DEN/DER/DTR/STN/DTH/DTB/ST и secure | **STATIC_CONFIRMED**: определённые data-symbols и реальные функции/тела найдены | Не доказывает поддержку/разрешение каждого профиля на конкретном устройстве |
| vendor media_codecs.xml содержит22DV-блока/54декодера | **STATIC_CONFIRMED**: XML разобран; все22 имени есть в HAL-логе | Содержимое snapshot совпадает с original8054 после удаления завершающего перевода строки; не объявляется побайтовым совпадением GitHub-текста |
| Обычные DV-компоненты не требуют secure-playback | **STATIC_CONFIRMED** для22блоков | Secure-варианты остаются отдельными; не превращать их в non-secure |
| ALL76/REGULAR71, DV0 | **REPORTED** в задании/README; отдельного сырого вывода ListCodecs и исходника утилиты в handoff нет | Косвенно согласуется с Kodi MediaCodec:false; точные76/71 заново на устройстве не измерялись |
| findDecoderForFormat возвращает null | **REPORTED**, отдельного сырого вывода нет | Может следовать из отсутствия MIME; само по себе не определяет место отсева |
| createByCodecName(den) даёт NAME_NOT_FOUND | **REPORTED**, отдельного сырого вывода нет | В AOSP это возможно ещё при поиске имени в MediaCodecList, до обращения к фабрике HAL |
| Kodi Display:false/MediaCodec:false, затем HEVC | **LOG_CONFIRMED**: новый kodi.log21:56:54.512/21:56:54.713 | Подтверждает отказ стандартного DV-пути в этой попытке; не все возможные режимы всех плееров |
| Файлы имеют dvhe/dvcC и Profile5 | Приведённые байты0a дают profile5; новый Kodi-лог подтверждает dvhe/Main10 и3840×2160 | Сами четыре файла/RPU не приложены. Полная исправность всех потоков не доказана одним configuration box |
| mp4-парсер исправлен на VisualSampleEntry+78 | **STATIC_CONFIRMED**: прочитан текущий локальный `_tools/mp4_dv_probe.py`, исправление есть | Парсер в этой проверке на исходных четырёх видео не запускался |
| Плееры/Extractor полностью исключены | **Частично**: невидимый DV-MIME объясняет наблюдаемое поведение Kodi; его demux использует FFmpeg | Наличие строки MIME в библиотеке не проверяет runtime extractor. Неполадки демультиплексирования могут существовать отдельно, но это не ближайший барьер при MediaCodec:false |
| HIDL C2 версии1.1 | **STATIC_CONFIRMED + DEVICE_READ_CONFIRMED**: VINTF, interfaceChain и штатный dump1.1/default | Наличие HIDL-службы отдельно от списка её поддерживаемых кодеков |
| В performance.xml нет DV | **STATIC_CONFIRMED** по извлечённому original8054 | Это не условие допуска кодека в AOSP13 |
| variant-параметры пустые, OMX-служба пустая, нужных OMX-библиотек нет нигде | **REPORTED/PARTIAL** | Не заменять полным выводом из одного поиска `/vendor/lib`; системные/APEX/TV-ветви различаются. OMX не выбран обходным решением |
| MtkTvConfig существует, result-коды0/-1/-2/-3/-4/-5 | **STATIC_CONFIRMED** по MtkTvConfigBase | Константа -1 означает CANT_INIT, а не универсальное «железо не поддерживает» |
|2446 строковых констант | **Не совпало с проверенным SDK**:2492 public-поля в TypeBase:1103String+1389int; то же в classes16 Settings2.40 | Возможна другая runtime-копия SDK. Нужны путь/хеш/тип полей из той утилиты, а не спор о числе без идентификации класса |
| getConfigValue=1 после setter=-1 означает локальную запись | **Не доказано**: Java setter не сохраняет значение в Map/Preferences; getter вызывает JNI | В JNI getter возвращает out-value, отдельно от статуса native-get. Значение1 может быть старым/полученным из backend; это не подтверждение применения |
| Причина CANT_INIT — отсутствие Context | **Гипотеза, не установленный факт** | У конструктора Context нет; проверенный native-путь получает HIDL-службу default |
| Наш system-APK обязательно получит CFGR_OK | **NOT_RUN** | UID1000 не гарантирует support нужного config ID, доступность HIDL, ABI/namespace или правильный input-context |

Новые результаты не отменяют сообщения владельца о видимом эффекте уже работающих PQ/EQ. Проверяются точные новые заявления о DV и direct config. Производные результаты/хеши — [evidence.json](../../research/dv-hidden-8054/2026-12-01/evidence.json), повторяемый [аудит XML/логов/DEX](../../tools/audit_8054_dv_inputs.py).

## 2. Где действительно может исчезнуть DV

```mermaid
flowchart TD
  A[emplace: внутренние62кандидата] --> B[visitComponents / ComponentModule.init]
  B --> C[Фабрика createInterface и checkSupported]
  C --> D[Подготовленные Traits в listComponents]
  D --> E[Live HAL:23компонента, DV0]
  E --> J[Codec2Client cache]
  J --> F[Codec2InfoBuilder: интерфейс + выбранный XML + enabled]
  F --> G[MediaCodecList ALL]
  G --> H[REGULAR: исключить required secure/tunnel]
  H --> I[Выбор DV-профиля плеером]
```

### Подтверждённый код original8054

| Файл/адрес Thumb, без младшего бита | Реальный вызов/условие |
|---|---|
| vendor/lib/libcodec2store.so, listComponents0x8640 | Вызывает visitComponents0x8300; копирует подготовленный vector Traits |
| тот же, ComponentModule.init0x63ec | Загружает фабрику, создаёт интерфейс и запрашивает kind/domain. Есть реальные ветви `failed to create interface: %d` и `failed to query interface for kind and domain: %d` |
| vendor/lib/libcodec2.MTK.so, createInterface0x49eac | getTraitsById → checkSupported. При отказе ветвь0x49f82 пишет `id not supported`, возвращается raw14; интерфейс не создаётся |
| тот же, `_checkSupported_vidoeDec`0x4a1b4 | Существующее имя с опечаткой. Вызывает MsVdecCheckSupported0x777a8 → Wrapper_MsVdec_CheckSupported0xa79e8 |
| тот же, Wrapper0xa79e8 | Проверяет данные/маски поддержки, включая отдельные сохранённые значения для DV-профилей; возврат0 возможен до создания интерфейса |
| тот же, DV support wrappers0xa685c/0xa68c8 | Реальные вызовы mi_video_GetDolbyVisionInfo для профилей/уровней. Результат на текущем устройстве в новых логах не дан |

**Подтверждённая граница отказа:** vendor Supported components уже не содержит DV. **Ведущая гипотеза внутри этой границы:** DV-кандидаты не проходят создание интерфейса/проверку поддержки при подготовке Traits. Конкретная ветвь `checkSupported=false`, её профильный флаг и причина значения ещё не измерены. Ошибка init/модуля и ранее подготовленный vendor-кэш тоже требуют различения. Framework builder и его кэш не могут быть единственным объяснением отсутствующего DV в прямом vendor-списке.

В AOSP13 `Codec2Client::ListComponents` содержит process-static sList; MediaCodecList также кэшируется. Это следует учитывать при будущей проверке исправления. В текущем сеансе использован native debug самого store, а не framework cache. Перезапуски медиаслужб не выполнялись.

### Разрешённое чтение устройства и неудачная проба

Команда, давшая полный результат:

```text
adb -s DEVICE_SERIAL shell lshal debug android.hardware.media.c2@1.1::IComponentStore/default
```

Сохранён [Supported components без данных активного воспроизведения](../../research/dv-hidden-8054/2026-12-01/live-hal-supported-components.txt). Исходный локальный dump содержит завершающий `End of dump`, exit0; опубликованный excerpt намеренно не содержит active-component details. Через sha256sum сверены libcodec2.MTK.so, libcodec2store.so, libcom_mediatek_twoworlds_tv_jni.so и vendor.mediatek.api.mtktvapi@1.0-cwrapper.so; все4 совпали с анализируемыми ELF.

До штатного dump собственная проба через отражённый HwParcel прочитала interfaceChain, status0 и первый audio-компонент, затем завершилась `Killed`, exit137. **Это не успешный полный список и не доказательство ошибки прошивки.** Причина завершения не установлена; ограниченное чтение существующих logcat-тегов её не объяснило. Неудачный probe исключён из публикуемых инструментов и повторно не запускался. Его единственный временный DEX удалён после сверки SHA и проверен отсутствующим. После уточнения владельца о фильме выполнялись только штатное чтение списка, ограниченное чтение логов, четыре хеша и эта очистка; источники, окна, настройки и воспроизведение командами не менялись.

### Проверка гипотез из задания по Android13

| Гипотеза | Результат |
|---|---|
| Optional tunneled-playback скрывает всё | В `MediaCodecsXmlParser::addFeature` без value/required/optional получается feature-value0. Это supported, но не required. Не объясняет исчезновение из ALL; в обычном HEVC такая запись тоже есть |
| Отсутствие DV в performance-файле | Отдельный список производительности не является белым списком. Builder требует доступный интерфейс и codec-entry из основного XML. Уже имеется performance-point в DV-блоках; не придумывать измеренные fps |
| HIDL1.1 не умеет публиковать DV | HIDL listComponents передаёт vector Traits, MIME не ограничен транспортом. AOSP-клиент поддерживает1.0/1.1. Переход на AIDL не является доказанным исправлением этой проблемы |
| Нет media_codecs_c2.xml | В AOSP13 это дополнительный legacy-путь; затем разбирается обычный media_codecs.xml. Отсутствие отдельного c2-файла само по себе не причина |
| debug.stagefright.ccodec/disabled domain/media type/другой XML | Реальные дополнительные условия builder. Проверить выбранные файлы и свойства; не считать найденный vendor XML гарантированно единственным потреблённым. Общий режим, скрывающий все vendor HEVC, плохо согласуется с доступным c2.mtk.hevc.decoder |
| createByCodecName напрямую проверил HAL | Нет: AOSP MediaCodec сначала ищет MediaCodecInfo по имени и может вернуть NAME_NOT_FOUND до remote creation |

Для Profile5 ориентир — **DvheStn**, не универсальный DEN. В Kodi21.3 есть явное сопоставление Profile5→DolbyVisionProfileDvheStn. Даже после появления DV нужны advertised profile/level, configure/start и правильные цвета. `supportedColorModes=[0]` означает Android NATIVE, а не автоматическое доказательство «панель только SDR»; color-transfer3 не PQ (PQ=6). Эти прежние неточности карты сохраняют значение.

## 3. Конкретное решение по прошивке

**Подтверждённого функционального патча, включающего DV, пока нет.** Обещать его или менять две XML-строки только ради появления имени было бы подменой результата. В действующий образ/библиотеки изменения не вносились.

| Файл/область | Что делать в первом диагностическом варианте | Условие следующей правки |
|---|---|---|
| `/vendor/etc/media_codecs.xml`, DV-блоки | Сохранить22проверенных блока и secure-границы; не удалять optional tunnel | Менять enabled/domain/MIME только если в реально выбранном XML найден конкретный запрещающий override и интерфейс отдельно создаётся |
| `/vendor/etc/media_codecs_performance.xml` | Не добавлять придуманные DV-измерения | Дополнять только после настоящего perf-теста; это не исправление регистрации |
| `/vendor/etc/vintf/manifest.xml`, C2@1.1 | Сохранить действующий HIDLdefault | AIDL-миграция требует совместимого стека/сервиса, а не одной строки manifest; для текущего симптома оснований нет |
| `/vendor/lib/libcodec2store.so`,0x63ec/0x8300 | Live list уже получен:23/DV0. Теперь нужны существующие логи init/visit и причина исключения конкретного DV-модуля | Исправлять установленную причину init/capability/ABI. Не подменять checkSupported константой true |
| `/vendor/lib/libcodec2.MTK.so`,0x49ef0 и0xa79e8 | Проверить отказ и значения поддержки профилей; логи `Codec2Plugin`/`OMX_WRAPPER_MI3_C2MIX` | Нулевые/неинициализированные capability требуют проверки момента init и backend. Наличие функции не даёт оснований обходить проверку или менять ключи |
| framework native builder, AOSP Codec2InfoBuilder.cpp:527–551/598–626/670–680 | Если DV есть в прямых HIDL Traits, определить точную ветвь continue: interface, XML, disabled/media-type | В тестовой source-сборке добавить диагностический reason-log именно перед этой ветвью; исправлять условие только после подтверждения. Это исходная точка AOSP, не выдуманный offset закрытого MTK ELF |
| кэш списка | Framework-кэш не объясняет live HAL DV0; после исправления vendor проверить оба уровня | Перестроение/перезапуск — отдельный согласованный тест. Не перезапускать TimeService, TV-службы или весь медиастек автоматически |

Текущий результат выбрал первую ветвь: **DV Traits нет → исследовать подготовку списка/фабрику/backend в vendor**. Если Traits появятся, но интерфейс не создаётся — исследовать interface/backend; если оба есть — builder/XML/cache. Само наличие22DV-блоков не даёт безопасного функционального патча.

## 4. MtkTvConfig: установленная инициализация

```text
MtkTvConfig.getInstance()
  → MtkTvConfigBase constructor (без Context)
setConfigValue(String,int)
  → setConfigValue(inputGroup=-1, cfgId, value, isUpdate=3)
  → TVNativeWrapper: is_emulator()
  → TVNative: System.loadLibrary(com_mediatek_twoworlds_tv_jni)
  → JNI setter0x566dc, вызов0x56726
  → a_mtktvapi_config_set_value0x3f584
  → getMtkTvApiConfigService0x3d740
  → vendor.mediatek.api.mtktvapi@1.0::IMtkTvApiConfig/default
```

В wrapper0x3f5bc проверяется полученный service pointer; при null ветвь0x3f5e0 возвращает -1. Статус -1 может вернуться и от самого сервера — число без лога/сервиса не локализует отказ. VINTF объявляет IMtkTvApiConfig/default.

JNI_OnLoad0x3e484 инициализирует Java/native helpers (`jni_class_util_init`, custom init, CI fields, debug). Обнаружены исключения для тестовых process-name android.jni.cts/com.android.test; не создавать probe с такими именами. **В проверенной клиентской setter-цепочке нет вызова dtvComRpcInit/nativeDtvComRpcInit.** Серверная реализация ниже HIDL этим разбором не покрыта: наличие RPC там не опровергается. Название из другой библиотеки/версии SDK нельзя считать обязательным init Java-клиента. Не вызывать неизвестную JNI/RPC-функцию с придуманной сигнатурой.

`TV_MtkTvConfig` — tag Java-клиента, а не доказательство доставки в сервер. Отсутствие записи может зависеть от PID/приоритета/буфера. На emulator-ветви wrapper способен вернуть0 без native setter; поэтому одной проверки result0 недостаточно даже для подтверждения native route.

В проверенном **кандидате Settings2.40**, SHA0d2719e7…904bca, реальные class_definitions MtkTvConfig/Base/TVNative/Wrapper находятся в classes16.dex. Проверка выполнена по class_defs DEX, не строковым совпадениям. Первым использовать **context.getClassLoader()**. Если нужна загрузка чужого APK, сначала установить отсутствие/несовместимость собственной копии, её ABI/namespace/версию; не создавать второй singleton/JNI-loader без необходимости. System UID не переносит автоматически SELinux-домен TvServices.

### План APK-проверки

1. В отдельном **private процессе того же Settings APK/UID**, не isolatedProcess, зафиксировать APK SHA/version/UID/битность и происхождение SDK. Не добавлять новый главный экран. Один сбой JNI не должен завершать обычное меню.
2. Запустить [MtkTvConfigReadOnlyProbe.java](../../tools/diagnostics/MtkTvConfigReadOnlyProbe.java) с загрузчиком APK, вне UI-потока. Он проверяет emulator-route и читает enabled/minmax/value девяти ключей; setter не вызывает. Из-за native/HIDL блокировок нужен внешний таймаут/наблюдение отдельного процесса, одного Future.cancel недостаточно.
3. Сверить реальный HIDL-сервис и сообщения JNI, а также библиотеку, загруженную в процесс. Не выдавать getter0 за поддержку. `getMinMaxConfigValue` — **упакованные min/max**, не отдельный минимум: нижние signed16 — min, верхние signed16 — max. Отрицательные raw оставлять как неподтверждённый результат, не придумывать диапазон.
4. Лишь после согласования аппаратной пробы: один выбранный ключ, известный video input/profile, допустимый диапазон, исходное значение и ручной возврат. Для записи из MOD сохранить ограничения `PictureStateTransaction`, не обходить UNKNOWN-контекст. Записать код setter, независимый readback/лог и наблюдаемый эффект; возврат проверить отдельно. Запись того же значения также может иметь побочное действие, не объявлять её read-only.
5. Не делать пакетного включения девяти функций. DI требует interlaced-контента, xvYCC — соответствующего цветового тракта; положительный setter не делает их полезными для любого1080p-видео. До результата не добавлять в обычное меню фиктивные переключатели.

Helper **скомпилирован Java8**, но не встроен в новый APK и не запускался на устройстве. Статус APK-side CFGR_OK — **NOT_RUN**, не «заблокировано навсегда».

| Кандидат | Config ID подтверждён в exact SDK | Что ещё установить |
|---|---|---|
| Deblocking | g_video__vid_deblocking | диапазон, контекст, отличие от MPEG NR и эффект |
| MPEG Art Reduction | g_fusion_picture__mpeg_art_reduction | fusion-путь, контекст, диапазон |
| De-Contour | g_video__vid_de_contour | уже есть OEM mapping tv_picture_video_de_counter; не дублировать |
| DI Edge / DI MA | g_video__vid_di_edge / g_video__vid_di_ma | типы значений и применение на interlaced |
| Gamut Mapping | g_video__vid_gamut_mapping_mode | enum режимов и цветовой контекст, не Boolean по имени |
| xvYCC | g_video__vid_xvycc | поддержка входного формата/цветового тракта |
| Vibrant Color | g_video__vid_vibrant_color | enum/уровень, не предполагать0/1 |
| DRE | g_video__vid_dynamic_range_expansion | диапазон/контекст/эффект |

Неподдержка одного fusion-upscaling-key не доказывает отсутствие любого скалера. -1 также нельзя приравнивать к CFGR_NOT_SUPPORT(-4). Эти новые контролы не меняют существующие настройки изображения.

## 5. Интернет-источники и пределы поиска

Использованы точные первичные исходники **android-13.0.0_r1**, сохранены их SHA. Web-renderer не открывал часть Gitiles-ссылок; исходники успешно получены напрямую через официальный Gitiles `?format=TEXT`, без стороннего пересказа.

- [Codec2InfoBuilder](https://android.googlesource.com/platform/frameworks/av/+/android-13.0.0_r1/media/codec2/sfplugin/Codec2InfoBuilder.cpp): условия интерфейса/XML/enabled и построение MIME.
- [MediaCodecsXmlParser](https://android.googlesource.com/platform/frameworks/av/+/android-13.0.0_r1/media/libstagefright/xmlparser/MediaCodecsXmlParser.cpp): feature defaults, variant/performance parsing.
- [HIDL ComponentStore](https://android.googlesource.com/platform/frameworks/av/+/android-13.0.0_r1/media/codec2/hidl/1.0/utils/ComponentStore.cpp): передача Traits без DV-specific транспорта; native debug выводит Supported components из того же mStore->listComponents().
- [Codec2Client](https://android.googlesource.com/platform/frameworks/av/+/android-13.0.0_r1/media/codec2/hidl/client/client.cpp): поддержка HIDL и process-static кэш.
- [MediaCodec.cpp](https://android.googlesource.com/platform/frameworks/av/+/android-13.0.0_r1/media/libstagefright/MediaCodec.cpp): lookup имени/NAME_NOT_FOUND до создания.
- [Kodi21.3 decoder](https://github.com/xbmc/xbmc/blob/21.3-Omega/xbmc/cores/VideoPlayer/DVDCodecs/Video/DVDVideoCodecAndroidMediaCodec.cpp), [capabilities](https://github.com/xbmc/xbmc/blob/21.3-Omega/xbmc/windowing/android/AndroidUtils.cpp): REGULAR/DV-profile и отдельный FFmpeg demux; повторно исходники не переписывались.
- [Android CodecProfileLevel](https://developer.android.com/reference/android/media/MediaCodecInfo.CodecProfileLevel): имена DV-профилей/уровней.
- [Первичный bug-report Jellyfin на другом MTK](https://github.com/jellyfin/jellyfin-androidtv/issues/1271): реальный лог HIDL mtktvapi_config/getConfigValue/setConfigValue с result0. Это другая модель и не готовый пример init для8054.

Поиск проведён по всем направлениям задания: C2-list/filters, HIDL/AIDL, performance/tunnel, MTK factory, MtkTvConfig/CFGR/init и config-ID функций. Верифицированного публичного стороннего APK-примера, гарантирующего инициализацию именно нашего SDK, **не найдено**. Найденный индексированный snippet MtkTvConfig.setConfigValue не заменяет сборку/контракт; его полное содержимое не удалось получить.

[Предоставленный Pastebin](https://pastebin.com/raw/vSnPhMqP) независимо прочитан: Sony BRAVIA4KAE1, AndroidTV12/API31, строка2025-12-11 18:19:26.328 `Mediacodec decoder: c2.mtk.dvhe.dtr.decoder`. Это подтверждает перечисление DV-кодека на другом MTK-устройстве, но не успешное воспроизведение, совпадение MT9660 или совместимость донорских библиотек. SHA полученного текста — e760e4f5015b347739e208e51d7a12cfcc5b37524785d88ce8f9bdd0a52cb2ce. ARM-patch URL вернул пустое тело0байт; содержимое/применимость патча не проверены и рецептом не объявляются.

## 6. Следующий ограниченный сеанс и риски

[collect-dv-readonly.ps1](../../tools/diagnostics/collect-dv-readonly.ps1) подготовлен для **отдельно согласованного** сбора. Он не подключает/не устанавливает/не перезапускает ничего, не очищает logcat и не пишет Settings/permissions/appops/properties. Сохраняет на компьютере выбранные свойства, lshal, package/media dumps, hashes и отфильтрованный logcat. Скрипт не выполнялся на проекторе. Отчёт содержит данные устройства; не публиковать автоматически.

Прямой список vendor уже получен штатным `lshal debug`; повторять собственный HwParcel-probe не требуется. **Обычный lshal без debug** подтверждает только регистрацию служб. Следующий шаг на компьютере — проследить источники и момент заполнения DV capability в Wrapper_MsVdec_CheckSupported, затем сопоставить с уже имеющимися visit/init/`id not supported` логами. Создание интерфейса/декодера, получение новых стартовых логов через перезапуск или APK-side getter/setter — отдельные согласованные проверки после просмотра фильма. Не возобновлять по кругу тесты плееров до устранения отсутствующего DV-MIME.

Риски конкретны: ложное объявление DV без создания/configure/правильного цвета; изменение secure/tunnel-контракта; ABI/linker namespace при чужом SDK; кэш из другого сеанса; блокировка/сбой native probe; потеря исходного PQ-контекста при setter. Никаких изменений ключей, AVB, калибровок, PWM/I2C, thermal-служб и аппаратных переключений этим отчётом не предписывается.

## 7. Продолжение: запрос профилей прослежен до драйвера

### Подтверждённая цепочка exact8054

```text
InitC2Environment0x4a4d4
 → Wrapper_OMX_Init0xa63b4: MI_SYS_Init; MI_VIDEO_Init
 → MsVdecGetHWCaps0x77724
 → Wrapper_MsVdec_GetCodecCapability0xa7b04
 → Wrapper_MsVdec_GetDolbyVisionSupportProfile0xa685c
 → libmi3.so mi_video_GetDolbyVisionInfo0x5cbb8
 → ioctl_wrapper0x37d78: MI-envelope16bytes + payload20bytes
 → /dev/mik!video, command0xc01415ab
 → mik.ko _MI_DEV_VIDEO_DoIoctl0x326ac / branch0x33750
 → mi_video_GetDolbyVisionInfo0x1ed194
 → MI_VDEC_GetDolbyVisionInfo0x22a860
 → _MI_VDEC_GetDolbyVisionTable0x21e760
 → _MI_VDEC_QueryCodecMaxLevels0x22bbe0
 → STI_OPEN / VIDIOC_ENUM_FRAMEINTERVALS0xc034564b
 → mtk-vcodec-dec.ko vidioc_enum_frameintervals0x56e0
 → vdec_if_get_param / mtk-vcu-vdec.ko vdec_rm_get_caps_framerate0x2ec34
 → get_cap_group0x2e908 / vdec_cap_get_group_index0x29770
 → таблица VCU из Device Tree
```

Вызовы ARM32 проверены по PLT, ARM64 kernel-module — по RELA, а не случайным DEX/ELF-строкам. Шесть дополнительных live SHA совпали с original: libmi3.so, mik.ko, mtk-vcodec-dec.ko, mtk-vcu-vdec.ko, mtk-vcu.ko и mtk-sti_wrapper.ko. Суммарно совпали10исследованных live native-файлов; kdrv_xc в эти10не включён.

### Что фактически разрешает конфигурация платы

Применённый `/sys/firmware/devicetree/base/vcu/vdec_cap_table` прочитан обычным od:47байт, точное совпадение с overlay97 original8054. `ro.boot.dtbo_idx` включает97. Битовый формат восстановлен из `init_vdec_capability0x29328`; версия0/type1,7групп,16codec-ID, карта начинается с bit308. Штатный файл `/sys/bus/platform/devices/1c570000.vcu/mtk_dbg/codec_capability` прочитан **после проверки его show-handler0x30a0**: только get_group/config/scnprintf, без register writes/reset. Его значения совпали с декодированием47байт.

| Format | IPI codec ID | Capability codec ID | Применённая группа |
|---|---:|---:|---:|
| DVHE |18|0|0|
| DVAV |19|1|6|
| AV10 |22|14|0|

Группы0/6 действительны; признак «нет поддержки» в `vdec_cap_get_group_index` — nibble15, показанный sysfs как255. **Таблица платы не запрещает DVHE/DVAV.** В массиве video_formats есть DVHE/DVAV; ветка `vdec_wrap_check_key` для IPI18/19 переводит их в codec20, который в проверенной `_VDEC_CheckKey` возвращает1 без отдельной hash/efuse-пробы. Это не разрешение обходить ключи: никакие ключи не читались/не менялись, и весь лицензированный DV-тракт этой веткой не проверяется.

Наличие таблицы и RPU-функций **не доказывает аппаратное DV-воспроизведение**: ещё не получен текущий MI profile-mask, не создан DV-interface и не проверен выходной цветовой тракт. [Декодер сохранённой таблицы](../../tools/decode_8054_vdec_capability.py) не записывает её на устройство. [Дополнительные доказательства](../../research/dv-hidden-8054/2026-12-01/driver-evidence.json).

### Два места, где начальный отказ может сохраниться

1. В `Wrapper_MsVdec_GetCodecCapability` общий MI_VIDEO_GetCaps может завершиться успешно, а отдельный запрос DV — неудачно. При DV-отказе ветвь0xa7b60→0xa7bfc всё равно возвращает общий success1, не выставляя DV-флаги в BSS0x118308…0x118313. Успешная строка MsVdecGetHWCaps поэтому не доказывает успешный DV-запрос. В `Wrapper_OMX_Init` результат MI_VIDEO_Init также не проверяется перед возвратом1.
2. В mik `_gVdecDolbyVisionMappingTable` начинается с sentinel14. `_MI_VDEC_GetDolbyVisionTable` вычисляет её только пока первый элемент14; неудачный запрос уровней способен дать0, после чего первый элемент становится0 и последующие getter используют пустой кэш. Это подтверждённая особенность обработки ошибок; **что именно случилось на этом устройстве при boot, ещё не установлено**.

Гипотеза начального отказа имеет конкретное основание в init: original `/vendor/etc/init/init.insmod.rc:37–41` запускает MI/VCU/codec-модули через exec_background, а C2 service относится к class hal. Отсутствие явного readiness-барьера допускает гонку, но само по себе её не доказывает. В имеющемся кольце logcat нужных startup-сообщений уже нет; прочитанный dmesg также не дал строки, устанавливающей этот отказ. Перезагрузка/перезапуск для получения стартовых логов не выполнялись.

### Отдельная неопределённость выходного DV

В original init.insmod.rc упомянут kdrv_dolby_vision.ko, но такого файла в полном сохранённом vendor-listing нет. Это требует отдельного выяснения, а не объявления всего DV-тракта отсутствующим: возможны другая реализация/загрузка.

В сохранённом kdrv_xc.ko `KHal_XC_SupportDolbyHDR0x8f9ec` возвращает1 без аппаратной проверки. Wrapper `KDrv_XC_DV_Wrapper_GetDolbyCapabilityInfo0x7f3f8` требует зарегистрированный callback и возвращает false, если его нет. Эти функции дополнительно показывают, почему одного API-ответа «поддерживается» недостаточно. Неустановленное состояние callback не объявляется причиной C2 DV0: это отдельный вопрос вывода изображения.

### Подготовленная проверка, ожидающая разрешения

В [описании инструмента](../../tools/diagnostics/DV-PROFILE-READONLY.md) зафиксированы ABI, единственный getter, риски, результаты и варианты продолжения. Исправленная сборка **95b26e6 / CI46741912471 / artifact15538406783** прошла5mock-сценариев с ASan/UBSan и Android NDK ARM32/ARM64; ZIPSHA980b3e9821fa422ebe3989c8108c6e1bf69ec5cbff967d9c64e236763de4bb07 проверен после скачивания, ELF/внутренние SHA подтверждены.

Первый исходник c417230 ошибочно передавал payload напрямую; дальнейшая проверка ioctl_wrapper выявила обязательную16-байтную envelope. Исправление95b26e6 включает отдельную проверку внешнего ABI. **Первый артефакт46741535561 не использовать. Ни первая, ни исправленная native-проба на проекторе не запускались.**

Владелец ответил «Пока не запускать — фильм идёт». Это отложенный аппаратный шаг, не разрешение по истечении времени. Пока идёт просмотр, продолжается только локальная работа; результат MI profile-mask остаётся NOT_RUN.

## APK-проба скрытой обработки, 2 декабря

Подготовлена [одноразовая Deblocking-проба и явное восстановление](HIDDEN-PICTURE-APK-PROBE-8054.md) в Settings2.42:145тестов/ExactPASS. Это новый программный этап после read-onlyhelper; фактический APKnative rc ещё NOT_RUN.
