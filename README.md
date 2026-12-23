<p align="center"><img src="logo.png" width="220" alt="STORM N64 Logo" /></p>
<h1 align="center">STORM N64</h1>

<img src="https://img.shields.io/badge/Platform-N64%20%7C%2064DD%20%7C%20iQue%20%7C%20Aleck%2064-00E5FF?style=flat-square" alt="Platforms" />
<img src="https://img.shields.io/badge/Core-mupen64plus--next%20%7C%20GLideN64-3B82F6?style=flat-square" alt="Core" />
<img src="https://img.shields.io/badge/Android-API%2026%2B%20%7C%20Kotlin%20Compose-10B981?style=flat-square" alt="Android" />
<img src="https://img.shields.io/badge/Desktop-Windows%20x64%20%7C%20Avalonia%20.NET-6366F1?style=flat-square" alt="Desktop" />
<img src="https://img.shields.io/badge/Graphics-Vulkan%201.1%20%7C%20ParaLLEl--RDP%20%7C%20FSR%203.1-F59E0B?style=flat-square" alt="Graphics" />
<img src="https://img.shields.io/badge/License-MPL--2.0-8B5CF6?style=flat-square" alt="License MPL-2.0" />

> Бесплатный кроссплатформенный эмулятор Nintendo 64, Nintendo 64DD, iQue Player и Aleck 64 для Android и Windows x64 с GLideN64, Angrylion RDP Plus, ParaLLEl-RDP и FSR 3.1.

**Версия:** `1.3.18` | **GitHub:** [ReiKatari/STORM_N64](https://github.com/ReiKatari/STORM_N64) | **Релизы:** [GitHub Releases](https://github.com/ReiKatari/STORM_N64/releases/tag/1.3.18) | **STORM GAMES WORLD:** [Страница каталога](https://stormgamesworld.ru/programs?repo=STORM_N64) | **Конфиденциальность:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md) | **Лицензии:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)

## О проекте

**STORM N64** - бесплатный эмулятор с открытым исходным кодом (MPL-2.0, без рекламы, без платных подписок и без телеметрии) для **Nintendo 64**, **Nintendo 64DD**, **iQue Player** и **Aleck 64** на **Android 8.0+ (API 26+)** и **Windows 10/11 (x64)**.

Построен на базе `mupen64plus-next` с графическими плагинами `GLideN64`, `Angrylion RDP Plus` и `ParaLLEl-RDP`, интегрирован в единую архитектуру **STORM CORE** + **STORM COMPILER** (`alignas(64)`, runtime-выбор CPUID AVX2/SSSE3/SSE2, ARM64 NEON `vmaxvq_u32` и быстрые неатомарные счетчики `FastMemCache`).

## Технологический стек

- **Языки и рантаймы**: C11, C++17, Kotlin, C# (.NET)
- **Ядро и плагины**: mupen64plus-next (GPL-2.0 / LGPL), GLideN64 (GPL-2.0), Angrylion RDP Plus, ParaLLEl-RDP (CC0 / MIT), rcheevos (MIT)
- **Android UI**: Jetpack Compose, Material UI, Coil, AndroidX
- **Windows UI**: Avalonia UI, SkiaSharp
- **Графика и шейдеры**: Vulkan 1.1, OpenGL ES 3.0, librashader, AMD FidelityFX FSR 3.1
- **Звук**: Google Oboe (AAudio / OpenSL ES), двухступенчатая стереопанорама DSP
- **Оптимизации и сборка**: CMake, Ninja, MSVC x64, LLVM Clang, libadrenotools

## Поддерживаемые платформы и форматы

| Платформа | Форматы образов | BIOS / Примечания |
| --- | --- | --- |
| **Nintendo 64** | `.z64`, `.n64`, `.v64`, `.zip`, `.7z` | Expansion Pak 4/8 МБ, Controller Pak, Rumble Pak, Transfer Pak |
| **Nintendo 64DD** | `.ndd`, `.z64` | Дисковое расширение; опциональный IPL ROM в `bios/` |
| **iQue Player / Aleck 64** | `.z64`, `.zip` | Расширенная совместимость библиотеки N64 |

### Пакеты релиза `1.3.18`

| Платформа | Файл | Описание |
| --- | --- | --- |
| Android (arm64-v8a, armeabi-v7a, x86_64) | `STORM_N64_1.3.18.apk` | Подписанный установочный APK (Android 8.0+, API 26+) |
| Windows x64 (Установщик) | `STORM_N64_1.3.18_Setup.exe` | Подписанный установщик Windows 10/11 (x64) |
| Windows x64 (Portable) | `STORM_N64_1.3.18_Windows.zip` | Портативный архив с нативным ядром DLL |

## Ключевые возможности

- **mupen64plus-next и STORM COMPILER:** выбор рендереров GLideN64 / Angrylion / ParaLLEl-RDP, апскейлинг FSR 3.1, SIMD-оптимизации CPUID/NEON и флаги компоновщика Release (`/Gy`, `/OPT:REF`, `/OPT:ICF`, `--gc-sections`, выравнивание 16 КБ на Android).
- **Графика, драйверы и скины:** Vulkan 1.1 / GLES 3.0, шейдеры RetroArch `.slang`/`.slangp`, калибровка ТВ (`WrapPanel` на Windows), 3D-скины, безели и пользовательские драйверы Vulkan / Turnip (`libadrenotools`).
- **Звук:** низколатентный Oboe и двухступенчатая стереопанорама DSP с кэшированием коэффициентов по частоте дискретизации.
- **Игровой процесс:** быстрые сохранения и загрузка (слот 0, `F5`/`F8`), перемотка (Rewind), читы, поиск по памяти RAM, RetroAchievements и мультиплеер до 4 игроков.
- **Единое хранилище на Android:** все пользовательские данные автоматически организуются в `/storage/emulated/0/STORM N64/` с 13 стандартными подпапками (`bios`, `saves`, `states`, `cheats`, `covers`, `screenshots`, `shaders`, `bezels`, `roms`, `logs`, `settings`, `drivers`, `cache`) и безопасным резервным режимом Scoped Storage.
- **Полная унификация интерфейса на 12 языках:** темные модальные диалоги, адаптивные панели `FlowRow` и `WrapPanel` без горизонтальной прокрутки списков, отсутствие сокращений и автоматические проверки геометрии оверлея на 6 разрешениях.
- **Интеграция с каталогом и обновлениями:** встроенный просмотр совместимых игр и переводов, автоматическая проверка свежих версий с зеркал GitHub и `stormgamesworld.ru`.

## Инструкция по использованию и горячие клавиши

### Быстрый старт (Android и Windows)

1. Установите `STORM_N64_1.3.18.apk` (Android 8.0+) или `STORM_N64_1.3.18_Setup.exe` / распакуйте `STORM_N64_1.3.18_Windows.zip` (Windows 10/11 x64).
2. При первом запуске на Android разрешите доступ к хранилищу, чтобы приложение создало каталог `/storage/emulated/0/STORM N64/` (при отказе автоматически используется защищенное хранилище приложения).
3. Укажите папку с играми `.z64`, `.n64`, `.v64`, `.ndd`, `.zip` или `.7z` (либо поместите файлы в `/storage/emulated/0/STORM N64/roms/`).
4. Запустите игру из библиотеки, настройте шейдеры, 3D-скин или безел и используйте слоты быстрого сохранения.

### Горячие клавиши (Windows)

| Клавиша | Действие |
| --- | --- |
| `F1` | Меню паузы и настройки |
| `F5` | Быстрое сохранение (Quick Save, слот 0) |
| `F8` | Быстрая загрузка (Quick Load, слот 0) |
| `Tab` | Ускорение (Fast-Forward) |
| `Backspace` | Перемотка назад (Rewind) |
| `F11` | Полноэкранный режим |
| `Esc` | Закрытие диалогов и возврат в меню |

## Сборка из исходного кода

### Требования

- Android Studio / JDK 17, Android SDK (API 35+), Android NDK (r27+) и CMake 3.22+.
- Windows x64: Visual Studio 2022 Build Tools (MSVC x64), .NET 8/9 SDK, CMake 3.22+ и Ninja.

### Команды сборки

```powershell
# Android (щадящий фоновый режим Low-CPU)
.\gradlew.bat :app:assembleRelease --max-workers=2

# Windows x64 (нативное ядро + установщик, MSVC /MP2)
cmake -S core -B core/build_win -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build core/build_win --parallel 4
powershell -ExecutionPolicy Bypass -File windows/Build_Installer.ps1
```

## Благодарности и открытые проекты (Credits)

- **mupen64plus-next / mupen64plus:** разработчики mupen64plus и участники libretro (GPL-2.0 / LGPL).
- **GLideN64:** Sergey Lipskiy / gonetz и участники проекта (GPL-2.0).
- **Angrylion RDP Plus / ParaLLEl-RDP:** сообщество N64 / Hans-Kristian Arntzen (CC0 / MIT).
- **AMD FidelityFX Super Resolution 3.1 (FSR 3.1):** Advanced Micro Devices, Inc. (MIT).
- **Особая благодарность за тестирование:** `master1274` (4PDA - https://4pda.to/forum/index.php?showuser=5042804).
- **RetroAchievements (`rcheevos`):** Jamiras и участники сообщества RetroAchievements (https://github.com/RetroAchievements/rcheevos, MIT).
- **librashader:** Ronny Chan / SnowflakePowered (https://github.com/SnowflakePowered/librashader, MPL-2.0 / MIT) - многопроходной конвейер шейдеров RetroArch `.slang` / `.slangp`.
- **Google Oboe:** Google LLC (https://github.com/google/oboe, Apache-2.0) - низколатентный вывод звука AAudio / OpenSL ES на Android.
- **libadrenotools:** Billy Laws / bylaw и участники (https://github.com/bylaws/libadrenotools, BSD-2-Clause) - загрузка пользовательских драйверов Vulkan / Turnip на arm64-v8a.
- **WatermelonDS:** `SapphireRhodonite` и участники (дизайн-система интерфейса и вдохновение для эргономики Watermelon UI).
- **Avalonia UI и SkiaSharp:** Avalonia Team и Microsoft / Mono (MIT) - кроссплатформенный интерфейс и рендеринг Windows x64.
- **Jetpack Compose, AndroidX и Coil:** Google LLC и Coil Contributors (Apache-2.0) - декларативный UI Android и асинхронная загрузка обложек.
- **Libretro Thumbnails & slang-shaders:** сообщество libretro (MIT / GPL-3.0 / Public Domain) - обложки и шейдерные пресеты.

## Лицензия, конфиденциальность и информация о бесплатности

- **STORM N64** - это на **100% бесплатное приложение с открытым исходным кодом** под лицензией [MPL-2.0](LICENSE).
- В приложении **нет** рекламы, рекламных SDK, платных подписок, скрытых покупок и телеметрии.
- **Политика конфиденциальности:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md)
- **Сторонние лицензии и исходный код компонентов:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)
- **Официальная страница проекта:** [stormgamesworld.ru](https://stormgamesworld.ru/programs?repo=STORM_N64)
