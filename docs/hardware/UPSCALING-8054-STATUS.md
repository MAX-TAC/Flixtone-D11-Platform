# Апскейлинг 8054 — подтверждённое состояние

Срез: 1 декабря2026. Цель — улучшение1080p→2160p в общем видеотракте проектора с управлением из Изображения, независимо от выбранного плеера. Отдельный mpv или браузер не является конечным решением.

**Результат:** найден настоящий код обычного MediaTek Super Resolution и открытые GPU-алгоритмы, пригодные для оценки переноса. Качественная реконструкция и системная FSR-обработка на8054 **не подтверждены**. Приложение/прошивка в этом исследовании не изменялись.

## Что проверено

Уровень этого раздела — `STATIC_CONFIRMED`, кроме отдельно обозначенных тестов и наблюдений владельца. Адреса и SHA — в [сводке доказательств](../../research/upscaling-8054/2026-12-01/evidence-summary.json).

| Участок | Подтверждение | Граница вывода |
|---|---|---|
| Обычный SR | В сохранённом Linux backend ключ `g_video__vid_super_resolution`→ID0xd4c; два реальных вызова `c_scc_vid_set_super_resolution` из config update | Этот backend из октябрьской копии; идентичность установленному ещё не проверена |
| Условие SR | `a_feature_is_app_super_resolution_support` читает `APP_SUPER_RESOLUTION_SUPPORT`; отрицательный gate обходит setter и возвращает успех | Успех API не доказывает применение |
| Нижний SR8054 | `_MTGVDO_SetSuperResolutionLevel`→source remapping→`MI_DISP_SetPictureParam`; `_MI_DISP_SetSuperResolution` переводит четыре нижних уровня0…3 в grule0x4c…0x4f и вызывает загрузчик | Нижние уровни не заменяют реальный диапазон верхнего API; эффект ещё не измерен |
| Контекст | Remapping читает текущий display input и тип внешнего источника | Нельзя предполагать единое значение для всех входов/режимов |
| ABI общего видеопути | В7vendorELF найдены mmdisp Flip/Wait/Detile/буферы/release timeline | Это ещё не точка подключения произвольного shader |
| Нерабочий Capture | `MS_HIDL_Video_Capture` —6байт Thumb: `mov.w r0,#-1; bx lr` | Не обобщать на отдельный HWC captureScreen/MI_CAP путь |
| SharpView | Реальные EASU+RCAS на GLSL ES3/WebGL2; RCAS можно обойти, сохранив увеличение | Текущий код работает с видео браузера, не со всеми Android-приложениями |

`BUILD_TESTED` только в ограниченном смысле программных проверок:9локальных проверок сохранённых SR/evidence/config артефактов и32исходных Node-теста SharpView geometry/layout/perf прошли. Это **не** Android-порт, не компиляция shader на Mali и не аппаратный эффект.

Наблюдения владельца без присвоения нового `DEVICE_VERIFIED` этому набору артефактов: AISR0↔3 на YouTube1080p давал слабое sharpening-подобное изменение; MEMC заметен; матрица4K со слов владельца. Размер Android UI и разрешение видеоплоскости/панели учитывать раздельно. Нового аппаратного протокола с raw-данными в этом этапе нет.

## Уточнения прежнего документа

Это errata к [DISPLAY-4K-AND-UPSCALING.md](DISPLAY-4K-AND-UPSCALING.md), а не молчаливое переписывание прежних результатов.

- Отказ `g_fusion_picture__4k_uhd_upscaling` не исключает другой SR-key, базовый scaler или программную GPU-обработку.
- В exactSDK `CFGR_CANT_INIT=-1`, `CFGR_NOT_SUPPORT=-4`. Любой ответ-1 нельзя автоматически переводить как физическое отсутствие блока.
- `setConfigValue=0` и запись Global не равны аппаратному применению.
- Назначение `ro.vendor.mstar.str.enable` не установлено по потребителю; STR/user_mode не засчитан как доказательство Super Resolution.
- НетFD у SurfaceFlinger→нет доказанного порядка всех видеоплоскостей. Аппаратная обработка может не попасть в screencap; отсутствие разницы скриншотов не опровергает видимый эффект.
- Наличие SR grule не доказывает нейросеть или восстановление текстур. Если результат окажется обычным контурным улучшением, так его и классифицировать.

## Варианты реализации

Следующая таблица — `ASSUMPTION` о пригодности переноса на8054; наличие исходников/описания технологии подтверждено первичными источниками.

| Вариант | Возможность | Основной пробел |
|---|---|---|
| Штатный MediaTek SR | Управление существующим backend из MainSettings | Текущий gate/диапазон/контекст/эффект |
| [FSR1](https://gpuopen.com/fidelityfx-superresolution/), [SharpView](https://github.com/skateddu/sharpview-fsr-video-upscaler/tree/e5e7b56755d123c076ce1c6eb0605721f0027c48) | Первый открытый кандидат: EASU, необязательный RCAS | Получение/возврат исходного кадра общего тракта,2160p,цвета/скорость |
| [SGSR1](https://github.com/SnapdragonGameStudios/snapdragon-gsr/blob/main/sgsr/v1/README.md) | Один GPU-pass, одна входная texture | Оптимизация Adreno не гарантирует скорость Mali |
| [NVIDIA Image Scaling SDK](https://github.com/NVIDIAGameWorks/NVIDIAImageScaling) | Открытый пространственный compute-scaler, HDRрежимы | Порт/compute-стоимость на G52; не путать с SHIELD AI |
| Донорский фирменный AI | Искать только конкретный совместимый комплект | Совпадение MT9660 или APK не доказывает совместимость SKU/ABI/драйвера/сопроцессора |
| [Lossless Scaling](https://store.steampowered.com/app/993090/Lossless_Scaling/?l=english) | Идея общей обработки полезна | Официальный продукт Windows/DX11; готового AndroidLS1SDK не найдено. LinuxLSFG — генерация кадров |

Sony XR Clear Image и SHIELD AI существуют, но совместимых переносимых стеков для8054 не получено. [Sony](https://sony.mediaroom.com/2024-09-05-Cinema-is-Coming-Home-Sony-Electronics-Introduces-Two-New-4K-HDR-Laser-BRAVIA-R-Projectors-with-XR-Processor), [NVIDIA](https://nvidia.custhelp.com/app/answers/detail/a_id/4886).

## Что не реализовано

- Нет готового системного FSR/SGSR/NIS на8054 и нового переключателя без backend.
- Нет подтверждения нейросетевого восстановления1080p→4K в текущей прошивке.
- Нет измерения GPU-апскейла2160p на Mali-G52, сохранения HDR/DV и охвата всех способов вывода.
- Нет Android-порта SharpView. Его browser pipeline использует исходную RGBA8 текстуру, пропускает DRM; это нельзя прямо вставить в HDR-видеотракт.
- Подготовленный mpv A/B/C проверяет обычные bilinear/spline36/lanczos внутри одного плеера. Он сохранён как дополнительный инструмент, не обязательный этап и не конечное решение.

Следующие ограниченные действия и критерии — в [плане реализации](../tasks/UPSCALER-IMPLEMENTATION-PLAN.md).
