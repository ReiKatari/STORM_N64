// Copyright (c) 2026 STORM TEAM. All rights reserved.

// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).



using System.Globalization;



namespace StormN64.Core.Localization;



public sealed record N64LanguageInfo(string Code, string NativeName, string EnglishName);



/// <summary>

/// Complete 12-language localization dictionary for STORM N64 1.3.13

/// Enforces 100% key parity across all 12 languages, full words, and zero em-dashes.

/// </summary>

public static class N64Loc

{

    public const string AppVersion = "1.3.19";



    public static event Action<string>? LanguageChanged;



    public static readonly IReadOnlyList<N64LanguageInfo> SupportedLanguages =

    [

        new("ru", "Русский", "Russian"),

        new("en", "English", "English"),

        new("de", "Deutsch", "German"),

        new("fr", "Français", "French"),

        new("es", "Español", "Spanish"),

        new("it", "Italiano", "Italian"),

        new("pt", "Português", "Portuguese"),

        new("ja", "日本語", "Japanese"),

        new("zh", "简体中文", "Chinese"),

        new("ko", "한국어", "Korean"),

        new("hi", "हिन्दी", "Hindi"),

        new("id", "Bahasa Indonesia", "Indonesian")

    ];



    private static string s_currentLanguage = DetectInitialLanguage();



    public static string CurrentLanguage

    {

        get => s_currentLanguage;

        set

        {

            if (SupportedLanguages.Any(l => string.Equals(l.Code, value, StringComparison.OrdinalIgnoreCase)))

            {

                string next = value.ToLowerInvariant();

                if (!string.Equals(s_currentLanguage, next, StringComparison.OrdinalIgnoreCase))

                {

                    s_currentLanguage = next;

                    LanguageChanged?.Invoke(next);

                }

            }

        }

    }



    public static string T(string key) => Get(key);



    public static string Format(string key, params object[] args)

    {

        string fmt = T(key);

        try { return string.Format(CultureInfo.CurrentCulture, fmt, args); }

        catch { return fmt; }

    }



    public static string LocalizeRegion(string? region) => (region ?? string.Empty).Trim().ToUpperInvariant() switch

    {

        "USA" or "US" or "U" => "USA",

        "EUROPE" or "EUR" or "EU" or "E" => "EUR",

        "JAPAN" or "JPN" or "JP" or "J" => "JPN",

        "RUSSIA" or "RUS" or "RU" or "R" => "RUS",

        "KOREA" or "KOR" or "KR" => "KOR",

        "BRAZIL" or "BRA" or "BR" => "BRA",

        "CHINA" or "CHN" or "CN" => "CHN",

        "GERMANY" or "GER" or "DE" => "GER",

        "FRANCE" or "FRA" or "FR" => "FRA",

        "ITALY" or "ITA" or "IT" => "ITA",

        "SPAIN" or "SPA" or "ES" => "SPA",

        "AUSTRALIA" or "AUS" or "AU" => "AUS",

        "TAIWAN" or "TWN" or "TW" => "TWN",

        "WORLD" or "WW" or "WLD" or "W" => "WW",

        _ => string.IsNullOrWhiteSpace(region) ? "WW" : region.Trim().ToUpperInvariant()

    };



    public static string FormatGamesCount(int count)

    {

        int n = Math.Abs(count);

        int rem100 = n % 100;

        int rem10 = n % 10;

        return s_currentLanguage switch

        {

            "ru" => (rem100 is >= 11 and <= 19)

                ? $"{count} игр"

                : rem10 == 1 ? $"{count} игра" : (rem10 is >= 2 and <= 4 ? $"{count} игры" : $"{count} игр"),

            "de" => count == 1 ? $"{count} Spiel" : $"{count} Spiele",

            "fr" => count == 1 ? $"{count} jeu" : $"{count} jeux",

            "es" => count == 1 ? $"{count} juego" : $"{count} juegos",

            "it" => count == 1 ? $"{count} gioco" : $"{count} giochi",

            "pt" => count == 1 ? $"{count} jogo" : $"{count} jogos",

            "ja" => $"{count} 本のゲーム",

            "zh" => $"{count} 款游戏",

            "ko" => $"{count}개 게임",

            "hi" => $"{count} गेम",

            "id" => $"{count} game",

            _ => count == 1 ? $"{count} game" : $"{count} games",

        };

    }



    public static string Get(string key, string? lang = null)

    {

        string target = lang?.ToLowerInvariant() ?? s_currentLanguage;

        if (s_translations.TryGetValue(target, out var dict) && dict.TryGetValue(key, out var val)) return val;

        if (s_translations.TryGetValue("en", out var en) && en.TryGetValue(key, out var enVal)) return enVal;

        if (s_translations.TryGetValue("ru", out var ru) && ru.TryGetValue(key, out var ruVal)) return ruVal;

        return key;

    }



    private static string DetectInitialLanguage()

    {

        string two = CultureInfo.CurrentUICulture.TwoLetterISOLanguageName.ToLowerInvariant();

        return SupportedLanguages.Any(l => l.Code == two) ? two : "en";

    }



    private static readonly Dictionary<string, Dictionary<string, string>> s_translations = new(StringComparer.OrdinalIgnoreCase)

    {

        ["ru"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "Горячие клавиши геймпада (XInput)",
            ["KeySlotPrevLabel"] = "Предыдущий слот",
            ["KeySlotNextLabel"] = "Следующий слот",
            ["KeyVolUpLabel"] = "Громкость +",
            ["KeyVolDownLabel"] = "Громкость -",
            ["SetPressGamepadWait"] = "Нажмите кнопку/стик...",
            ["SetResetGamepadHotkeysBtn"] = "Сбросить клавиши геймпада",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Эмулятор Nintendo 64, Nintendo 64DD, Nintendo iQue Player и Seta Aleck 64",

            ["MenuFile"] = "Файл",

            ["MenuEmulation"] = "Эмуляция",

            ["MenuSkins"] = "Корпусы и оверлеи",

            ["MenuSettings"] = "Настройки",

            ["MenuHelp"] = "Справка",

            ["MenuOpenRom"] = "Открыть образ игры...",

            ["MenuScanFolder"] = "Добавить папку с играми...",

            ["MenuRescanLibrary"] = "Пересканировать библиотеку",

            ["MenuExit"] = "Выход",

            ["MenuResume"] = "Продолжить",

            ["MenuPause"] = "Пауза",

            ["MenuReset"] = "Перезапуск консоли",

            ["MenuQuickSave"] = "Быстрое сохранение",

            ["MenuQuickLoad"] = "Быстрая загрузка",

            ["MenuCheckUpdates"] = "Проверить обновления...",

            ["MenuAbout"] = "О программе STORM N64",

            ["LaunchGame"] = "Запустить игру",

            ["ActionClose"] = "Закрыть",

            ["ActionCancel"] = "Отмена",

            ["TrayReady"] = "Готов к запуску",

            ["TrayOpenWindow"] = "Открыть главное окно",

            ["TrayContinue"] = "Продолжить игру",

            ["TrayPause"] = "Пауза эмуляции",

            ["TraySettings"] = "Настройки",

            ["TrayExit"] = "Выход",

            ["SettingsSavedMsg"] = "Конфигурация сохранена",

            ["SearchLibraryPlaceholder"] = "Поиск игр в библиотеке...",

            ["SearchSettingsPlaceholder"] = "Поиск настроек...",

            ["SaveSettingsBtn"] = "Сохранить настройки",

            ["TabCoreOpt"] = "Система и BIOS",

            ["TabVideo"] = "Видео и графика",

            ["TabCoversBadges"] = "Библиотека и обложки",

            ["TabMultiplayer"] = "Периферия (4P / Rumble / 64DD)",

            ["TabAudio"] = "Звуковые настройки",

            ["TabSkins"] = "3D-корпусы и оверлеи",

            ["TabInput"] = "Управление и геймпады",

            ["TabRA"] = "Достижения RetroAchievements",

            ["TabThemes"] = "Основные",

            ["SecCoversTitle"] = "Источники обложек (выкл. по умолчанию)",

            ["SecBadgesTitle"] = "Бейджи на карточках игр",

            ["OptLibretroCovers"] = "Обложки Libretro (индекс N64 / 64DD)",

            ["OptRaCovers"] = "Бейджи RetroAchievements (по хешу ROM)",

            ["OptPlatformBadge"] = "Показывать бейдж платформы (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "Показывать бейдж региона (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "Показывать аппаратные бейджи (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "Показывать бейдж RetroAchievements (кубок)",

            ["BtnClearCoverCache"] = "Очистить кэш обложек",

            ["BtnFetchCoversNow"] = "Загрузить обложки",

            ["OptProfileTitle"] = "Режим производительности",

            ["OptLite"] = "Лёгкий (Старые ПК / энергосбережение)",

            ["OptBalanced"] = "Сбалансированный (Рекомендуется)",

            ["OptPerformance"] = "Производительность (Современные ПК)",

            ["OptAccuracy"] = "Максимальная точность (Высокая нагрузка)",

            ["MpSectionTitle"] = "Контроллеры N64, Controller Pak, Rumble и 64DD",

            ["MpDisconnected"] = "Отключено",

            ["MpModeLoopback"] = "Локальный Loopback (1 ПК)",

            ["MpBtnConnect"] = "Запустить / Подключиться",

            ["MpBtnDisconnect"] = "Отключиться",

            ["MpBtnScanLan"] = "Найти комнаты в LAN / Wi-Fi",

            ["RaCenterTitle"] = "ЦЕНТР ДОСТИЖЕНИЙ RETROACHIEVEMENTS",

            ["RaTestConn"] = "Проверить соединение",

            ["RaRefreshProfile"] = "Обновить профиль и очки",

            ["RaSyncQueue"] = "Синхронизировать очередь",

            ["RaAccountSettings"] = "Аккаунт и вход",

            ["RaOpenWeb"] = "Открыть на RetroAchievements.org",

            ["RaFilterAll"] = "Все",

            ["RaFilterUnlocked"] = "Полученные",

            ["RaFilterLocked"] = "Закрытые",

            ["RaFilterMissable"] = "Пропускаемые",

            ["RaFilterLeaderboards"] = "Лидеры",

            ["PauseBadge"] = "ПАУЗА",

            ["PauseTabSlots"] = "Сохранения (10)",

            ["PauseTabSkins"] = "Корпус и оверлей",

            ["PauseTabVideo"] = "Графика и мощь",

            ["PauseTabAudio"] = "Аудиомикшер",

            ["PauseTabLink"] = "Сеть / Link",

            ["PauseTabSensors"] = "Сенсоры и ядро",

            ["PauseTabRam"] = "Поиск в RAM",

            ["PauseExitLib"] = "Выйти в библиотеку",

            ["UpdateCheckingTitle"] = "Проверка обновлений...",

            ["UpdateCheckingSubtitle"] = "Опрашиваем GitHub Releases API (ReiKatari/STORM_N64) и зеркало STORM GAMES WORLD...",

            ["UpdateAvailableTitle"] = "Доступно обновление",

            ["UpdateCurrentLabel"] = "Текущая",

            ["UpdateNewLabel"] = "Новая",

            ["UpdateWhatsNewLabel"] = "Что нового:",

            ["UpdateNowBtn"] = "Обновить",

            ["UpdateRemindLaterBtn"] = "Напомнить позже",

            ["UpdateSkipVersionBtn"] = "Пропустить версию",

            ["UpdateOpenPageBtn"] = "Открыть страницу релиза",

            ["UpdatePreparing"] = "Подготовка загрузки...",

            ["UpdateUpToDateTitle"] = "Актуальная версия",

            ["UpdateUpToDateMsg"] = "Вы используете самую свежую версию STORM N64 {0} (источник: {1}).",

            ["UpdateErrorTitle"] = "Ошибка проверки обновлений",

            ["UpdateErrorDefault"] = "Не удалось получить информацию об обновлениях.",

            ["UpdateErrorDownload"] = "Не удалось скачать или проверить целостность файла обновления.",

            ["UpdateRetryBtn"] = "Повторить",

            ["UpdateOkBtn"] = "ОК",

            ["UpdateSizeMbFmt"] = "{0:F1} МБ",

            ["UpdateSpeedMbFmt"] = "{0:F1} МБ/с",

            ["RomFoldersTitle"] = "Папки с играми (библиотека ROM)",

            ["RomFoldersDesc"] = "По умолчанию также сканируется встроенная папка roms и стандартные каталоги.",

            ["BtnAddFolder"] = "Папка ROM",

            ["BtnRemoveFolder"] = "Удалить",

            ["RomFoldersEmpty"] = "Пользовательские папки с ROM ещё не добавлены.",

            ["BtnBrowse"] = "Обзор",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "Пресет качества FSR:",

            ["FsrQuality0"] = "Нативное сглаживание (100%)",

            ["FsrQuality1"] = "Супер качество (80%)",

            ["FsrQuality2"] = "Качество (67%)",

            ["FsrQuality3"] = "Баланс (59%)",

            ["FsrQuality4"] = "Производительность (50%)",

            ["FsrQuality5"] = "Ультра производительность (33%)",

            ["FsrSharpnessLabel"] = "Резкость FSR RCAS:",

            ["Depth3dSection"] = "Глубина 3D, эффекты и цвет",

            ["Depth3dModeLabel"] = "Режим 3D-глубины:",

            ["Depth3dMode0"] = "Отключён",

            ["Depth3dMode1"] = "3D-параллакс (окно в глубину)",

            ["Depth3dMode2"] = "Стереоскопический 3D-анаглиф (красный / голубой)",

            ["Depth3dMode3"] = "Стереоскопический 3D горизонтальная стереопара (XR / VR)",

            ["Depth3dStrengthLabel"] = "Интенсивность 3D-глубины:",

            ["FrameGenToggle"] = "Генерация кадров (60 -> 120 FPS)",

            ["FrameGenNote"] = "Необязательная интерполяция между кадрами для экранов 120 Гц (+~16.7 мс задержки ввода). Совместимо с RetroAchievements Hardcore.",

            ["GpuRendererLabel"] = "Графический рендерер:",

            ["GpuMinReqLabel"] = "Минимум: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "Каталог",

            ["NavLibrary"] = "Библиотека",

            ["NavFavorites"] = "Избранное",

            ["NavRecent"] = "Недавние",

            ["NavSkins"] = "Корпусы 3D",

            ["NavAchievements"] = "Достижения",

            ["NavSettings"] = "Настройки",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "Официальный каталог игр и переводов Nintendo 64 / 64DD / iQue / Aleck 64",

            ["CatalogSearchPlaceholder"] = "Поиск игр и переводов в каталоге...",

            ["CatalogRefreshBtn"] = "Обновить",

            ["CatalogFolderLabel"] = "Папка загрузки:",

            ["CatalogRegionAll"] = "Все регионы",
            ["CatalogSourceInstalled"] = "Установленные",
            ["CatalogSourceOtherTeams"] = "Другие команды",
            ["HudRewindSpeedFmt"] = "Перемотка ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "ПЕРЕМОТКА",
            ["HudFfSpeedTitle"] = "СКОРОСТЬ",
            ["HudFfMaxLabel"] = "МАКС",
            ["HudRewindEmpty"] = "Нет кадров для перемотки",
            ["CatalogFilterAll"] = "Все",

            ["CatalogFilterTranslations"] = "Переводы",

            ["CatalogFilterUpdatesFmt"] = "Обновления ({0})",

            ["CatalogDownloadBtn"] = "Скачать",

            ["CatalogUpdateFmt"] = "Обновить ({0} -> {1})",

            ["CatalogUpdateBtn"] = "Обновить",

            ["CatalogTranslateBtn"] = "Скачать перевод (RUS)",

            ["CatalogInstalledBadge"] = "Установлена",

            ["CatalogUpdateTooltip"] = "Все сохранения (.sav), слоты состояний, .raprog, читы и избранное будут автоматически перенесены, а старый файл удален.",

            ["CatalogCancelBtn"] = "Отмена",

            ["CatalogEmptyMsg"] = "Игры не найдены. Обновите или смените фильтр.",

            ["CatalogLoadingMsg"] = "Загрузка каталога STORM GAMES WORLD...",

            ["CatalogDownloadingFmt"] = "Загрузка: {0}",

            ["CatalogDoneMsgFmt"] = "Готово: {0}",

            ["BtnUpdateFromSgw"] = "Обновить с STORM GAMES WORLD",

            ["BadgeUpdatePrefix"] = "ОБН",

            ["UpdateSourceLabel"] = "Источник скачивания",

            ["DefaultUpdateSourceSetting"] = "Источник обновлений по умолчанию:",

            ["AutoCheckGameUpdatesSetting"] = "Фоновая проверка обновлений игр и переводов (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "Сохранения (.sav), состояния, читы и избранное переносятся автоматически.",

            ["CatalogMetaTitle"] = "Название игры:",

            ["CatalogMetaRegion"] = "Регион:",

            ["CatalogMetaVersion"] = "Версия:",

            ["CatalogMetaCodeName"] = "Кодовое имя:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "Переводчик:",

            ["CatalogMetaTranslationVersion"] = "Версия перевода:",

            ["CatalogMetaSize"] = "Размер:",

            ["CatalogNotesShow"] = "Показать примечания перевода",

            ["CatalogNotesHide"] = "Скрыть примечания перевода",

            ["CatalogHttp404Error"] = "Файл отсутствует или временно недоступен на сервере (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "Доступно обновлений игр на STORM GAMES WORLD: {0}",

            ["CatalogBannerOpenUpdates"] = "Открыть",

            ["CatalogReasonRusAvailable"] = "Доступен русский перевод",

            ["CatalogReasonTransUpdate"] = "Доступно обновление перевода",

            ["CatalogReasonNewVersion"] = "Доступна новая версия ROM",

            ["CatalogTransTypeTextAndTextures"] = "Текст и текстуры",

            ["CatalogTransTypeTextOnly"] = "Только текст",

            ["CatalogTransTypeTextAndVoice"] = "Текст и озвучка",

            ["CatalogTransTypeFull"] = "Полный перевод",

            ["CatalogTransTypeVoice"] = "Озвучка",

            ["CatalogTransTypeSubtitles"] = "Субтитры",

            ["FsrInterlockLiteBanner"] = "Профиль «Лёгкий (Старые ПК)» - AMD FSR 3 и генерация кадров (60 -> 120 FPS) заблокированы",

            ["FsrInterlockSwitchBalancedBtn"] = "Переключить на «Сбалансированный»",

            ["FsrInterlockShaderBanner"] = "Активен пользовательский шейдер (.slangp: {0}) - встроенный AMD FSR отключён",

            ["FsrInterlockResetShaderBtn"] = "Сбросить шейдер (.slangp)",

            ["FsrInterlockActiveFsr1"] = "Активно: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "Активно: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "Генерация кадров 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "Для настройки резкости и пресетов выберите фильтр AMD FSR 1 или AMD FSR 3",

            ["FsrInterlockRequiresFsrHint"] = "Доступно только при выборе AMD FSR 1 или AMD FSR 3",

            ["FsrInterlockControlsShaderDisabled"] = "Отключено: активен пользовательский шейдер (.slangp)",

            ["FsrInterlockFrameGenLockReason"] = "Заблокировано в профиле «Лёгкий (Старые ПК)». Переключитесь на «Сбалансированный», чтобы включить 60 -> 120 FPS.",

            ["FsrInterlockFsr3LockHint"] = "AMD FSR 3 заблокирован в профиле «Лёгкий (Старые ПК)» (используйте Bilinear или AMD FSR 1).",

            ["FsrInterlockFsr3RejectedMsg"] = "AMD FSR 3 недоступен в профиле «Лёгкий (Старые ПК)» - сброшено на Bilinear.",

            ["FsrInterlockLockedTag"] = "Заблокировано",

            ["ModFilterAll"] = "Все моды",

            ["SystemLcdFilterLabel"] = "LCD-фильтр системы:",

            ["UpscalingAlgorithmLabel"] = "Алгоритм апскейлинга:",

            ["FilterNearest"] = "Нет (Nearest)",

            ["FilterBilinear"] = "Линейная",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "LCD-субпиксели",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "Scanlines",

            ["FilterSharpBilinear"] = "Чёткий билинейный",

            ["UnitMb"] = "МБ",

            ["UnitKb"] = "КБ",

            ["UnitBytes"] = "байт",

            ["UnitMs"] = "мс",

            ["UnitHz"] = "Гц",

            ["UnitKhz"] = "кГц",

            ["UnitFrames"] = "кадра",

            ["UnitPts"] = "очков",

            ["CommonError"] = "Ошибка",

            ["SizeMbFmt"] = "{0:0.1} МБ",

            ["SizeKbFmt"] = "{0:0} КБ",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} МБ",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "Готов",

            ["StatusAudioDsp"] = "48000 Гц Hermite DSP",

            ["StatusCoresReady"] = "Единое ядро STORM N64 готово",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} мс",

            ["UiConfigSaved"] = "Конфигурация сохранена",

            ["UiSelectOrDropRom"] = "Выберите игру в библиотеке или перетащите ROM-файл в окно",

            ["UiLaunchFailedFmt"] = "Не удалось запустить {0}",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3} очков)",

            ["UiUnsupportedFileFmt"] = "Неподдерживаемый или поврежденный файл: {0}",

            ["MainCoresVersionFmt"] = "Единое ядро STORM N64 | Версия storm_n64_core: {0}",

            ["AboutOpenSourceDesc"] = "100% бесплатное ПО с открытым исходным кодом (MPL-2.0): без рекламы, подписок и телеметрии.",

            ["PrivacyPolicyLink"] = "Политика конфиденциальности",

            ["ThirdPartyLicensesLink"] = "Сторонние лицензии",

            ["DialogRomFilterName"] = "Образы Nintendo 64 / 64DD / iQue / Aleck 64 / Arcade",

            ["BentoHardwareHeader"] = "АКТИВНЫЕ ЯДРА И КОРПУСЫ 3D",

            ["BentoCoreNotLoaded"] = "Ядро не загружено",

            ["BentoCoresPrefix"] = "Ядра:",

            ["SetSecStormCoreCompiler"] = "STORM CORE и STORM COMPILER",

            ["SetEnableStormCompiler"] = "Включить STORM COMPILER (ускорение VR4300/RDP + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "Режим STORM COMPILER:",

            ["StormCompilerModeBalanced"] = "Сбалансированный",

            ["StormCompilerModePerformance"] = "Производительность",

            ["StormCompilerModeMaximum"] = "Максимум (Рек.)",

            ["StormCompilerOffLabel"] = "Выключено (Scalar)",

            ["BentoCompilerPrefix"] = "Компилятор:",

            ["SetSecPerformanceTiming"] = "Производительность, тайминги и перемотка",

            ["SetSecCoreBios"] = "Регион консоли и диски 64DD",

            ["BentoConfigureSkinsBtn"] = "Настроить 3D-корпусы и оверлеи",

            ["HeroViewFullCoverTip"] = "Нажмите для просмотра обложки во весь экран",

            ["HeroEmptyTitle"] = "Выберите игру из библиотеки или перетащите ROM",

            ["HeroDesc"] = "Поддержка Nintendo 64, Nintendo 64DD, Nintendo iQue Player и Seta Aleck 64, 3D-скинов и патчей IPS/UPS/BPS.",

            ["HeroLaunchGame"] = "Запустить игру",

            ["HeroGameDetails"] = "Свойства игры",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - Готов к запуску",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 кГц Hermite",

            ["HeroDropTip"] = "Перетащите любой .z64, .n64, .v64, .ndd, .wad, .u3, .zip или .7z файл в окно или выберите папку с играми.",

            ["HeroMetaFmt"] = "Код: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "Запусков: {0} | Нажмите на обложку для увеличения во весь экран.",

            ["HeroPlaysNoCoverFmt"] = "Запусков: {0} | Откройте свойства игры для настройки читов и сохранений.",

            ["FilterAll"] = "Все игры",

            ["FilterFavorites"] = "Избранное",

            ["FilterWithAchievements"] = "С достижениями",

            ["ViewTable"] = "Таблица",

            ["ViewGrid"] = "Сетка",

            ["PickRomFolderTitle"] = "Выберите папку с играми Nintendo 64 / 64DD / iQue / Aleck 64",

            ["FolderAddedFmt"] = "Папка добавлена: {0}",

            ["ColPlatform"] = "ПЛАТФОРМА",

            ["ColGameTitle"] = "НАЗВАНИЕ ИГРЫ",

            ["ColRegion"] = "РЕГИОН",

            ["ColCode"] = "КОД",

            ["ColSize"] = "РАЗМЕР",

            ["ColPlays"] = "ЗАПУСКОВ",

            ["ColLastPlayed"] = "ДАТА ЗАПУСКА",

            ["InspectorTitle"] = "ИНСПЕКТОР КАРТРИДЖА",

            ["InspectorSelectGame"] = "Выберите игру",

            ["InspectorQuickSlots"] = "БЫСТРЫЕ СЛОТЫ СОХРАНЕНИЯ (1..4)",

            ["InspectorSystemProfile"] = "ПРОФИЛЬ СИСТЕМЫ",

            ["InspectorActiveCore"] = "Активное ядро:",

            ["InspectorSkin"] = "3D-корпус:",

            ["InspectorOverlay"] = "Оверлей:",

            ["InspectorBtnProps"] = "Свойства",

            ["InspectorBtnCheats"] = "Читы",

            ["InspectorBtnSaves"] = "Сохранения",

            ["InspectorSelectInList"] = "Выберите игру в списке",

            ["SlotEmptyWord"] = "Пусто",

            ["SlotNumberFmt"] = "Слот {0}",

            ["SlotEmptyLabel"] = "Пустой слот",

            ["CmdSearchHint"] = "Введите команду или название игры...",

            ["CmdEscHint"] = "ESC для закрытия",

            ["CmdLaunchTitle"] = "Запустить выбранную игру",

            ["CmdLaunchSub"] = "Запустить выбранный образ Nintendo 64 / 64DD / iQue / Aleck 64 немедленно",

            ["CmdSkinsTitle"] = "Корпусы 3D и оверлеи",

            ["CmdSkinsSub"] = "40 уникальных 3D-скинов для всех 4 платформ N64",

            ["CmdSettingsTitle"] = "Открыть настройки",

            ["CmdSettingsSub"] = "Единое ядро STORM N64, видеофильтры, аудиомикшер и ввод",

            ["CmdRescanTitle"] = "Пересканировать папки игр",

            ["CmdRescanSub"] = "Поиск файлов .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z",

            ["CmdCheckUpdatesTitle"] = "Проверить обновления",

            ["CmdCheckUpdatesSub"] = "Двухзеркальная проверка GitHub и STORM GAMES WORLD",

            ["CoverAutoLoading"] = "Загрузка обложки из Libretro Thumbnails...",

            ["CoverAutoDisabled"] = "Автозагрузка обложек отключена. Нажмите «Загрузить обложку».",

            ["CoverDownloadBtn"] = "Загрузить обложку",

            ["CoverRefreshBtn"] = "Обновить обложку",

            ["CoverSearching"] = "Поиск обложки...",

            ["CoverNotFoundLibretro"] = "Обложка не найдена в базе Libretro Thumbnails.",

            ["DropImportTitle"] = "ОТПУСТИТЕ ФАЙЛЫ ДЛЯ ЗАПУСКА И ИМПОРТА",

            ["DropImportSub"] = "Поддерживаются .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z и папки с играми",

            ["RomDetailsTabInfo"] = "Сведения о картридже",

            ["RomDetailsTabSaves"] = "Сохранения (10 слотов)",

            ["RomFieldTitle"] = "Название игры:",

            ["RomFieldFile"] = "Файл:",

            ["RomFieldExtension"] = "Расширение:",

            ["RomFieldPlatform"] = "Платформа:",

            ["RomFieldHeader"] = "Заголовок ROM:",

            ["RomFieldCode"] = "Код игры:",

            ["RomFieldRegion"] = "Регион:",

            ["RomFieldSize"] = "Размер:",

            ["RomFieldRaHash"] = "Хеш RetroAchievements:",

            ["RomFieldSavSave"] = "Картриджное сохранение (.sav):",

            ["RomFieldSavSize"] = "Размер .sav:",

            ["RomSavNotCreated"] = "Еще не создано",

            ["CheatsHardcoreLocked"] = "Режим Hardcore RetroAchievements активен: читы заблокированы.",

            ["CheatsNoneAdded"] = "Читы еще не добавлены.",

            ["CheatNamePlaceholder"] = "Название чита",

            ["CheatCodePlaceholder"] = "Код (GameShark, ActionReplay или GameGenie)",

            ["BtnAddCheatCode"] = "Добавить чит-код",
            ["BtnAddToCheatCode"] = "Добавить к коду",
            ["FilterAllPlatforms"] = "Все платформы",

            ["BootInitCore"] = "Инициализация ядра и 3D-корпуса...",

            ["BootCoreSkipHintFmt"] = "Ядро: {0} | 60 Гц | Нажмите для пропуска",

            ["SkinNoneUpper"] = "БЕЗ КОРПУСА",

            ["SkinNoneLabel"] = "Без корпуса",

            ["HudSkinBtn"] = "Корпус 3D",

            ["HudOverlayBtn"] = "Оверлей кнопок",

            ["HudRewindBtn"] = "Перемотка",

            ["HudFastForwardFmt"] = "Ускорение ({0:0.#}x)",

            ["HudFullscreenBtn"] = "Полный экран (F11)",

            ["HudSaveStateBtn"] = "Сохранить (F5)",

            ["HudLoadStateBtn"] = "Загрузить (F8)",

            ["HudScreenshotBtn"] = "Снимок экрана (F12)",

            ["HudPauseBtn"] = "Пауза (Esc)",

            ["HudExitBtn"] = "Выход",

            ["HudRumbleSuffix"] = " | Вибрация",

            ["HudRewindDone"] = "Перемотка назад выполнена",

            ["HudScreenshotSavedFmt"] = "Снимок экрана сохранен: {0}",

            ["HudScreenshotErrFmt"] = "Ошибка снимка экрана: {0}",

            ["PauseEscResume"] = "ESC - Продолжить",

            ["PauseBtnResume"] = "Продолжить",

            ["PauseBtnRewind"] = "Перемотка назад",

            ["PauseBtnReset"] = "Перезапуск",

            ["PauseBtnExitLib"] = "Выйти в библиотеку",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS ХАРДКОР",

            ["PauseSaveBtn"] = "Сохранить",

            ["PauseLoadBtn"] = "Загрузить",

            ["PauseActivePlatFmt"] = "Активная платформа: {0}",

            ["PausePatchesTitle"] = "Патчи ROM",

            ["PauseApplyPatchBtn"] = "Применить патч IPS/UPS/BPS...",

            ["PausePickPatchTitle"] = "Выберите файл патча (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "Менеджер читов",

            ["RamTapNewSearch"] = "Нажмите 'Новый поиск' для создания снимка оперативной памяти",

            ["RamBtnNewSearch"] = "Новый поиск",

            ["RamRegionLabel"] = "Область памяти:",

            ["RamSizeLabel"] = "Размер значения:",

            ["Ram8Bit"] = "8 бит (1 байт)",

            ["Ram16Bit"] = "16 бит (2 байта)",

            ["Ram32Bit"] = "32 бита (4 байта)",

            ["RamSearchValueHint"] = "Значение поиска",

            ["RamWriteValueHint"] = "Значение записи",

            ["RamSnapshotFmt"] = "Снимок создан: {0} адресов",

            ["RamEq"] = "Равно",

            ["RamGt"] = "Больше",

            ["RamLt"] = "Меньше",

            ["RamInc"] = "Увеличилось",

            ["RamDec"] = "Уменьшилось",

            ["RamHitRowFmt"] = "{0}  |  Текущее: {1} (0x{2:X})",

            ["RamBtnWrite"] = "Записать",

            ["RamWroteFmt"] = "Записано {0} по адресу {1}",

            ["RamMatchesFmt"] = "Найдено совпадений: {0}",

            ["CoreConsoleReset"] = "Консоль перезапущена",

            ["CoreSlowdownHardcoreBlocked"] = "Замедление времени отключено в режиме Hardcore RetroAchievements",

            ["CoreStepHardcoreBlocked"] = "Покадровый шаг отключен в режиме Hardcore RetroAchievements",

            ["CorePatchHardcoreBlocked"] = "Применение мягких патчей во время игры отключено в режиме Hardcore",

            ["CorePatchAppliedFmt"] = "Применен патч: {0}",

            ["CoreStateSavedFmt"] = "Состояние сохранено в слот {0}",

            ["CoreStateLoadedFmt"] = "Состояние загружено из слота {0}",

            ["CoreLoadHardcoreBlocked"] = "Загрузка состояний отключена в режиме Hardcore RetroAchievements",

            ["CoreRewindHardcoreBlocked"] = "Перемотка времени отключена в режиме Hardcore RetroAchievements",

            ["CoreLinkTimeoutFmt"] = "Тайм-аут связи: {0}:{1}",

            ["CoreLinkActiveFmt"] = "Связь активна: {0}",

            ["CoreLinkErrorFmt"] = "Ошибка связи ({0}): {1}",

            ["CoreLinkDisconnected"] = "Связь отключена",

            ["CoreRamHardcoreBlocked"] = "Поиск в памяти (RAM Finder) отключен в режиме Hardcore RetroAchievements",

            ["CoreWriteRamHardcoreBlocked"] = "Запись в память отключена в режиме Hardcore RetroAchievements",

            ["CoreHardcoreActivated"] = "Hardcore активирован: консоль перезапущена, читы и загрузка состояний отключены",

            ["CoreSwitchedCasual"] = "Переключено в режим Casual (без сброса эмуляции)",

            ["CoreAchFallbackFmt"] = "Достижение #{0}",

            ["CoreChallengeFallbackFmt"] = "Испытание #{0}",

            ["CoreLbFallbackFmt"] = "Таблица лидеров #{0}",

            ["CheatDefaultName"] = "Чит",

            ["GpuBackendAuto"] = "Авто (Vulkan -> OpenGL/ANGLE -> Программный, мин. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "Программный Skia CPU (для GPU нужен OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (мин. OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements: войдите в Настройках -> RetroAchievements",

            ["RaUiConnecting"] = "Подключение к retroachievements.org...",

            ["RaUiRefreshFailed"] = "Не удалось обновить профиль",

            ["RaUiTestingServer"] = "Проверка сервера RetroAchievements...",

            ["RaUiSyncingQueue"] = "Синхронизация офлайн-очереди...",

            ["RaUiSyncedQueueFmt"] = "Отправлено: {0} | В очереди: {1}",

            ["RaUiLibraryGamesHeader"] = "ИГРЫ БИБЛИОТЕКИ - НАЖМИТЕ ДЛЯ ПРОСМОТРА ДОСТИЖЕНИЙ И ЛИДЕРБОРДОВ",

            ["RaUiNoGames"] = "В библиотеке пока нет игр.",

            ["RaUiPendingHash"] = "Ожидает хэша",

            ["RaUiInspectBtn"] = "Открыть ->",

            ["RaUiConnectedFmt"] = "Подключен: {0}",

            ["RaUiNotConnected"] = "Не подключен (Настройки -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "Хардкор: {0} очков  |  Обычный: {1} очков  |  Ранг: #{2}  |  Очередь: {3}",

            ["RaUiPointsZero"] = "Очки: 0 очков",

            ["RaUiModeHardcoreLong"] = "Режим: Hardcore (загрузка состояний, перемотка, читы, поиск RAM, разгон и замедление отключены)",

            ["RaUiModeCasualLong"] = "Режим: Casual (стандартный)",

            ["RaUiSignInFirst"] = "Сначала войдите в аккаунт RetroAchievements в Настройках.",

            ["RaUiLoadingForGameFmt"] = "Загрузка достижений для {0}...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4} очков) | Таблиц лидеров: {5}",

            ["RaUiNoSetHashFmt"] = "Официальный набор RetroAchievements для {0} (хэш {1}) не найден.",

            ["RaUiSelectedHeader"] = "ДОСТИЖЕНИЯ И ТАБЛИЦЫ ЛИДЕРОВ ВЫБРАННОЙ ИГРЫ",

            ["RaUiSelectAnyHint"] = "Выберите любую игру ниже или запустите её, чтобы увидеть трофеи Hardcore/Casual, пропускаемые достижения и таблицы лидеров.",

            ["RaUiNoLeaderboards"] = "Для этой игры таблицы лидеров отсутствуют.",

            ["RaUiMissableTag"] = " [МОЖНО ПРОПУСТИТЬ]",

            ["RaUiChallengeTag"] = " [УСЛОВИЕ АКТИВНО]",

            ["RaBadgeLocked"] = "ЗАКРЫТО",

            ["RaBadgeHardcore"] = "ХАРДКОР",

            ["RaBadgeCasual"] = "ОБЫЧНЫЙ",

            ["RaBannerHardcore"] = "RetroAchievements - Хардкор",

            ["RaBannerCasual"] = "RetroAchievements - Обычный",

            ["RaTrophyUnlockedFmt"] = "ТРОФЕЙ ПОЛУЧЕН [{0}] (+{1} очков)",

            ["RaChallengeManyFmt"] = "Условие активно ({0}): {1}",

            ["RaChallengeSingleFmt"] = "Условие активно: {0}",

            ["RaLbBannerFmt"] = "Таблица лидеров: {0}",

            ["RaLbSubmittedFmt"] = "Результат отправлен: {0} ({1})",

            ["RaLbCanceledFmt"] = "Попытка отменена: {0}",

            ["RaSvcLoggedOut"] = "Вы вышли из аккаунта RetroAchievements.",

            ["RaSvcCredsReq"] = "Введите имя пользователя и пароль RetroAchievements.",

            ["RaSvcConnectedFmt"] = "Подключен: {0} | Хардкор: {1} очков | Обычный: {2} очков",

            ["RaSvcLoginError"] = "Ошибка входа",

            ["RaSvcInvalidCreds"] = "Неверные учетные данные",

            ["RaSvcNetErrFmt"] = "Ошибка сети RA: {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} мс) - {1} | Хардкор: {2} | Обычный: {3}",

            ["RaSvcTokenRejectedFmt"] = "Токен отклонён ({0} мс)",

            ["RaSvcReachableFmt"] = "Сервер доступен ({0} мс) - Войдите для отслеживания трофеев",

            ["RaSvcErrFmt"] = "Ошибка: {0}",

            ["RaSvcProfileUpdatedFmt"] = "Профиль обновлен: {0} ({1} очков)",

            ["RaSvcGameFallbackFmt"] = "Игра #{0}",

            ["RaSvcInsufficientData"] = "Недостаточно данных для сессии RetroAchievements.",

            ["RaSvcHashNotFoundFmt"] = "Игра с хэшем {0} не найдена в базе RetroAchievements.",

            ["RaSvcRecognizedFmt"] = "Игра распознана ({0}), ожидание ответа сервера RA.",

            ["RaSvcCheckErrFmt"] = "Ошибка проверки игры RA: {0}",

            ["SgwMissingDownloadUrl"] = "Отсутствует ссылка загрузки",

            ["SgwHtmlInsteadOfRom"] = "Сервер вернул HTML вместо бинарного ROM",

            ["SgwExtractingArchive"] = "Распаковка архива...",

            ["SgwArchiveNoValidRom"] = "Архив не содержит корректного ROM N64 / 64DD / iQue / Aleck 64",

            ["SgwStagedVerifyFailed"] = "Проверка загруженного файла ROM не пройдена",

            ["SgwUnsafeDestName"] = "Небезопасное имя целевого файла",

            ["SgwMigratingSaves"] = "Перенос сохранений...",

            ["SgwFinalVerifyFailed"] = "Финальная проверка ROM не пройдена",

            ["SgwInspectFailed"] = "Не удалось проверить загруженный ROM",

            ["SgwUnexpectedRespFmt"] = "Неожиданный тип ответа: {0}",

            ["SgwDownloadingShort"] = "Загрузка...",

            ["StudioTitle"] = "СТУДИЯ 3D-КОРПУСОВ И ОВЕРЛЕЕВ ПО СИСТЕМАМ",

            ["StudioSubtitle"] = "Настройте 3D-корпус, рамку оверлея, кнопки и видеофильтр отдельно для всех 4 платформ N64.",

            ["StudioPickSkinFmt"] = "ВЫБОР 3D-КОРПУСА ДЛЯ {0}",

            ["StudioSkinDimmingLong"] = "Ночное затемнение 3D-корпуса (снижает яркость пластика и LED)",

            ["StudioOverlayProfileFmt"] = "НЕЗАВИСИМЫЙ ПРОФИЛЬ ОВЕРЛЕЯ И КНОПОК ДЛЯ {0}",

            ["StudioOverlayLayoutLabel"] = "Макет рамки оверлея:",

            ["StudioBtnStyleLabel"] = "Стиль кнопок оверлея:",

            ["StudioOverlayOpacityLabel"] = "Прозрачность оверлея:",

            ["StudioOverlayScaleLabel"] = "Масштаб панели кнопок:",

            ["StudioShowButtonsChk"] = "Показывать панель интерактивных кнопок",

            ["StudioShowShouldersChk"] = "Показывать кнопки платформы (L / R / 64DD / Монета)",

            ["StudioSeparateABChk"] = "Раздельные кнопки A и B (без наложения)",

            ["StudioAbSpacingLabel"] = "Расстояние между кнопками A и B (%):",

            ["StudioOverlayPreviewHdr"] = "ПРЕДПРОСМОТР ОВЕРЛЕЯ",

            ["StudioScreenShaderHdrFmt"] = "РАЗМЕР, РАСПОЛОЖЕНИЕ ЭКРАНА И ШЕЙДЕР RETROARCH ДЛЯ {0}",

            ["StudioPresetInsideSkin"] = "Внутри 3D-корпуса",

            ["StudioPresetMaxAspect"] = "Максимум (пропорции)",

            ["StudioPresetFullscreen"] = "Во весь экран (100%)",

            ["StudioPresetPixelPerfect"] = "Пиксель-в-пиксель",

            ["StudioAutoHideSkinFs"] = "Автоматически скрывать 3D-корпус в полноэкранном режиме",

            ["StudioCustomRectChk"] = "Включить пользовательский размер и позицию экрана",

            ["StudioScreenW"] = "Ширина экрана (%):",

            ["StudioScreenH"] = "Высота экрана (%):",

            ["StudioScreenPosX"] = "Позиция X (центр %):",

            ["StudioScreenPosY"] = "Позиция Y (центр %):",

            ["StudioScreenRotLabel"] = "Поворот экрана:",

            ["StudioDeg0"] = "0 градусов",

            ["StudioDeg90"] = "90 градусов",

            ["StudioDeg180"] = "180 градусов",

            ["StudioDeg270"] = "270 градусов",

            ["StudioShaderOffBuiltin"] = "Отключен (Встроенный)",

            ["StudioShaderLabel"] = "Шейдер RetroArch (.slangp):",

            ["StudioResetGeoBtn"] = "Сбросить геометрию экрана",

            ["SetSearchNotFoundFmt"] = "По запросу '{0}' ничего не найдено.",

            ["SetCpuCoresInfoFmt"] = "Потоков CPU: {0} | 64-бит ОС: {1} | Рекомендуется: {2}",

            ["SetHwAuto"] = "Автоопределение",

            ["SetSkipBios"] = "Пропускать заставку BIOS при запуске",

            ["SetRewindBlocked"] = "Включить перемотку времени назад (заблокировано в Hardcore)",

            ["SetRewindEnable"] = "Перемотка назад",

            ["SetRunAheadLabel"] = "Упреждающие кадры (Run-Ahead):",

            ["SetRewindBufLabel"] = "Буфер перемотки назад:",

            ["SetFastForwardLabel"] = "Скорость ускорения (Fast-Forward):",
            ["SetRewindSpeedLabel"] = "Скорость перемотки назад:",
            ["GamepadP1Label"] = "Игрок 1",
            ["GamepadP2Label"] = "Игрок 2",
            ["GamepadSwapPlayers"] = "Поменять Игрок 1 / Игрок 2",
            ["GamepadConnectedFmt"] = "Подключён (Контроллер #{0})",
            ["GamepadDisconnected"] = "Не подключён",

            ["SetSecBiosFiles"] = "Файлы BIOS 64DD / Aleck 64",

            ["SetSecVidScale"] = "Увеличение разрешения (1x..4x), апскейлинг и производительность",

            ["SetVidInternalScale"] = "Внутреннее разрешение:",

            ["SetScale1xLong"] = "1x Нативное (320x240)",

            ["SetScale1xShort"] = "1x Нативное",

            ["SetUpscalerNearestDesc"] = "Nearest (Без сглаживания)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (Сглаживание диагоналей)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (Классический пиксель-арт)",

            ["SetUpscalerMmpxDesc"] = "MMPX Sharp (Четкие контуры)",

            ["SetUpscalerLcdDesc"] = "LCD Subpixel HD (Субпиксельная сетка HD)",

            ["SetUpscalerCrtDesc"] = "CRT Scanlines HD (ЭЛТ-развертка HD)",

            ["SetCpuOverclockHardcore"] = "Разгон процессора (Hardcore 100%):",

            ["SetCpuOverclockLabel"] = "Частота ЦП (Overclock):",

            ["SetFrameSkipLabel"] = "Пропуск кадров:",

            ["SetFrameSkip0"] = "Выключено (0)",

            ["SetFrameSkip1"] = "1 кадр",

            ["SetFrameSkip2"] = "2 кадра",

            ["SetFrameSkip3"] = "3 кадра",

            ["SetFrameSkip4"] = "4 кадра",

            ["SetSecVidColor"] = "Цветокоррекция и соотношение сторон N64",

            ["SetColorModesLabel"] = "Режим цветокоррекции:",

            ["SetColorOff"] = "Отключена (Сырой RGB)",

            ["SetColorCurves"] = "Точные кривые (Correct Curves)",

            ["SetColorModBal"] = "Современный баланс (Modern Balanced)",

            ["SetColorModBoost"] = "Современный яркий",

            ["SetColorReduce"] = "Пониженный контраст",

            ["SetColorLow"] = "Низкий контраст (Low Contrast)",

            ["SetColorModAcc"] = "Современный точный (Modern Accurate)",

            ["SetVideoFilterLabel"] = "Фильтрация текстур:",

            ["SetAspectModeLabel"] = "Масштабирование экрана:",

            ["SetAspectKeep"] = "Вписать с сохранением пропорций",

            ["SetAspectInt"] = "Целочисленное (Pixel-Perfect)",

            ["SetAspectStretch"] = "Растянуть на область экрана",

            ["SetGhostingCheck"] = "Инерционность матрицы LCD (Ghosting):",

            ["SetBoot3dCheck"] = "Показывать 3D-заставку (STORM) при запуске игры",

            ["SetDownloadingCovers"] = "Скачивание недостающих обложек...",

            ["SetCoverCacheClearedFmt"] = "Кэш обложек очищен (удалено файлов: {0})",

            ["MpUiStatusFmt"] = "Статус: {0}",

            ["MpUiActiveLineFmt"] = "Режим: {0} | Игроков: {1} | Порт: {2} | Пинг: {3} мс",

            ["MpUiBannerDesc"] = "Настройка 4 портов контроллеров, Rumble Pak / Memory Pak, 64DD и аркадных жетонов Aleck 64.",

            ["MpUiLinkModeLabel"] = "Режим связи:",

            ["MpUiRoomNameLabel"] = "Название комнаты:",

            ["MpUiPortLabel"] = "Порт (Data / TCP):",

            ["MpUiConnectingFmt"] = "Подключение: {0}...",

            ["MpUiStartedFmt"] = "Связь запущена: {0}",

            ["MpUiStartHint"] = "Сначала запустите игру или проверьте IP/порт хоста",

            ["MpUiScanningLan"] = "Сканирование локальной сети (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "Найдено комнат в LAN: {0}",

            ["MpUiNoRooms"] = "Активные комнаты LAN не найдены",

            ["MpUiJoinArrow"] = "Войти ->",

            ["AudSecDsp"] = "Аудиотракт 48000 Гц, фильтр высоких частот и 6-канальный микшер",

            ["AudHpLabel"] = "Фильтр высоких частот (High-Pass):",

            ["AudHpOff"] = "Отключен",

            ["AudHpAcc"] = "Аппаратно точный (Accurate)",

            ["AudHpDc"] = "Удаление постоянной составляющей (Remove DC)",

            ["AudInterpLabel"] = "Интерполяция звука:",

            ["AudInterpNear"] = "Ближайшая (Nearest)",

            ["AudInterpLin"] = "Линейная (Linear)",

            ["AudInterpHerm"] = "Кубическая Эрмита (Hermite High Quality)",

            ["AudDrcLabel"] = "Динамическая синхронизация частоты (Dynamic Rate Control)",

            ["AudMuteLabel"] = "Выключить звук (Mute)",

            ["AudMasterVolLabel"] = "Общая громкость:",

            ["AudCh1"] = "Канал 1: Основной поток AI (PCM L/R)",

            ["AudCh2"] = "Канал 2: Голосовой синтез RSP",

            ["AudCh3"] = "Канал 3: Музыка и эффекты (SFX)",

            ["AudCh4"] = "Канал 4: Динамика и окружение",

            ["AudCh5"] = "Канал 5: Буфер DMA и сэмплы",

            ["AudCh6"] = "Канал 6: Реверберация и саб-бас",

            ["AudUiSoundsLabel"] = "Тактильные звуки интерфейса STORM",
            ["AudStereoPanoramaTitle"] = "Стереопанорама",
            ["AudStereoPanoramaOff"] = "Выключено",
            ["AudStereoPanoramaLevelFmt"] = "Уровень {0} / 12",
            ["TvCalTitle"] = "Настройка телевизора",
            ["TvCalDesc"] = "Аналоговый белый снежок и коллекция классических ТВ-таблиц",
            ["TvCalOpenBtn"] = "Открыть экран настройки",
            ["TvCalBgToggle"] = "Включить фоном в эмуляторе",
            ["TvCalHudHint"] = "Влево/Вправо - таблица | Enter/Пробел - скрыть меню | Esc - выход",
            ["TvModeOff"] = "Выключено",
            ["TvModeWhiteSnow"] = "Белый снежок",
            ["TvModeUeit"] = "УЭИТ-0167",
            ["TvModeTit0249"] = "ТИТ-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "Полосы EBU",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "RCA Индеец",

            ["SetSecSkins"] = "Независимые 3D-корпусы и оверлеи по системам",

            ["SetSkinDimLabel"] = "Ночное затемнение 3D-корпуса",

            ["SetOpenStudioBtn"] = "Открыть студию 3D-корпусов с предпросмотром",

            ["SetSecKeyboard"] = "Назначение клавиш клавиатуры (нажмите значок клавиши для переназначения)",

            ["KeyUpLabel"] = "Крестовина: Вверх",

            ["KeyDownLabel"] = "Крестовина: Вниз",

            ["KeyLeftLabel"] = "Крестовина: Влево",

            ["KeyRightLabel"] = "Крестовина: Вправо",

            ["KeyALabel"] = "Кнопка A",

            ["KeyBLabel"] = "Кнопка B",

            ["KeyStartLabel"] = "Кнопка Start",

            ["KeySelectLabel"] = "Кнопка Select",

            ["KeyFfLabel"] = "Ускорение (Fast-Forward)",

            ["KeyRewindLabel"] = "Перемотка назад (Rewind)",

            ["SetPressKeyWait"] = "Нажмите клавишу...",

            ["SetSecXinput"] = "Геймпад XInput и сенсоры картриджа",

            ["SetXinputStatusLabel"] = "Статус XInput:",

            ["SetXinputActive"] = "Драйвер XInput активен (подключите геймпад Xbox / совместимый)",

            ["SetXinputUnavail"] = "XInput недоступен",

            ["SetXinputRumble"] = "Передавать вибрацию картриджа (Rumble) на геймпад XInput",

            ["SetRtcSync"] = "Использовать системное время ПК для часов реального времени (RTC)",

            ["SetTiltXLabel"] = "Наклон датчика Tilt X:",

            ["SetGyroZLabel"] = "Ось гироскопа Gyro Z:",

            ["SetSecRaAccount"] = "Аккаунт RetroAchievements (Статус и очки)",

            ["SetRaNotLinked"] = "Аккаунт RetroAchievements не подключен",

            ["SetRaRankWord"] = "Рейтинг:",

            ["SetRaLoginDesc"] = "Введите логин и пароль RetroAchievements для синхронизации очков и трофеев",

            ["SetRaUserLabel"] = "Логин (Username):",

            ["SetRaPassLabel"] = "Пароль (не сохраняется):",

            ["SetRaPassHint"] = "Введите пароль RetroAchievements",

            ["SetRaBtnSignIn"] = "Войти в RetroAchievements",

            ["SetRaAuthorizing"] = "Авторизация на retroachievements.org...",

            ["SetRaBtnSignOut"] = "Выйти из аккаунта",

            ["SetRaHardcoreLong"] = "Режим Hardcore (запрещает загрузку состояний, перемотку, читы, RAM Finder, разгон и замедление)",

            ["SetRaConfirmTitleMsg"] = "Переход из Casual в Hardcore во время игры выполнит полный перезапуск консоли и отключит читы, загрузку состояний, перемотку, RAM Finder и разгон.",

            ["SetBtnConfirmRestart"] = "Подтвердить и перезапустить",

            ["SetRaRichPres"] = "Rich Presence статус активности (в Hardcore активен всегда)",

            ["SetRaEnableChk"] = "Включить RetroAchievements",

            ["SetRaEncoreChk"] = "Режим Encore (повторное срабатывание трофеев)",

            ["SetRaUnofficialChk"] = "Неофициальные достижения",

            ["SetRaNotifPopupsChk"] = "Всплывающие уведомления в игре",

            ["SetRaLbEvalChk"] = "Таблицы лидеров (в Hardcore активны всегда)",

            ["SetRaLbPopupsChk"] = "Показывать уведомления таблиц лидеров (OSD)",

            ["SetRaChallengeIndChk"] = "Индикаторы прогресса и испытаний",

            ["SetSecThemes9"] = "Тема оформления",

            ["SetSecAccents13"] = "Акцентный цвет темы",

            ["SetAccentByTheme"] = "Цвет темы",

            ["SetSecFonts10"] = "Шрифты интерфейса (10 пресетов)",

            ["SetSecLangUpdater"] = "Язык интерфейса и автообновление (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "Язык приложения:",

            ["SetAutoCheckUpdatesChk"] = "Автопроверка обновлений",

            ["SetBtnCheckUpdatesNow"] = "Проверить обновления",

            ["SetSecAboutOpenSource"] = "О программе и благодарности",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - 100% бесплатное ПО с открытым исходным кодом (MPL-2.0): без рекламы, без платных подписок и без телеметрии.",

            ["SetGithubSourceBtn"] = "Исходный код на GitHub",

            ["AboutCreditsBody"] = "Ядро эмуляции и плагины: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\nГрафика и технологии: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "Галерея шейдеров и фильтров",

            ["ShaderCatAll"] = "Все",

            ["ShaderCatBuiltin"] = "Встроенные",

            ["ShaderCatFeatured"] = "Рекомендуемые",

            ["ShaderCatHandheld"] = "Матричные (LCD)",

            ["ShaderCatCrt"] = "ЭЛТ",

            ["ShaderCatPixel"] = "Пиксель-арт",

            ["ShaderCatUpscale"] = "Апскейл",

            ["ShaderCatAnalog"] = "Аналоговые",

            ["ShaderCatCustom"] = "Пользовательские",

            ["ShaderPreviewOriginal"] = "Оригинал",

            ["ShaderPreviewAfter"] = "Предпросмотр",

            ["ShaderPreviewSplit"] = "Раздельно",

            ["ShaderPreviewModeAfter"] = "После",

            ["ShaderPreviewModeBefore"] = "До",

            ["ShaderSearchHint"] = "Поиск шейдеров...",

            ["ShaderGalleryEmpty"] = "Шейдеры не найдены",

            ["BtnApply"] = "Применить",

            ["UpdateModalMoveToBackground"] = "В фоновый режим",

            ["StatsExportJson"] = "Экспорт JSON",

            ["StatsExportCsv"] = "Экспорт CSV",

            ["StatsExportedFmt"] = "Статистика экспортирована: {0}",

            ["AboutCreditsTitle"] = "Благодарности и открытые компоненты",

            ["AudMuteFfLabel"] = "Глушение звука при перемотке",

            ["CheatValidationEmpty"] = "Введите название чита и код.",

            ["CmdCycleThemeSub"] = "Переключить следующую из 9 тем оформления (STORM)",

            ["CmdCycleThemeTitle"] = "Сменить тему оформления",

            ["CommonDisabled"] = "Отключено",

            ["CommonEnabled"] = "Включено",

            ["DropImportSubAll"] = "Поддерживаются .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z и папки с играми",

            ["HudAudioMuted"] = "Звук отключен",

            ["HudAudioUnmuted"] = "Звук включен",

            ["HudExitFullscreenBanner"] = "Выйти из полноэкранного режима (F11)",

            ["HudFpsOverlayOff"] = "Оверлей FPS скрыт",

            ["HudFpsOverlayOn"] = "Оверлей FPS включен",

            ["HudShakeBtn"] = "Встряска",

            ["HudSlotSelectedFmt"] = "Выбран слот сохранения {0}",

            ["HudVolumeFmt"] = "Громкость: {0}%",

            ["KeyPowerLabel"] = "Кнопка питания (Power)",

            ["SetSkinEnable3d"] = "Показывать 3D-корпус консоли (по умолчанию выключен)",

            ["StudioShowTurboChk"] = "Показывать экранные кнопки Турбо (TA / TB)",

            ["KeyTurboALabel"] = "Турбо A (автоогонь)",

            ["KeyTurboBLabel"] = "Турбо B (автоогонь)",

            ["SetTurboRateLabel"] = "Частота турбо-нажатий:",
            ["SetAnalogDeadzoneLabel"] = "Мёртвая зона стиков:",

            ["SetXinputXyTurbo"] = "Кнопки геймпада X / Y работают как Турбо A / Турбо B",

            ["SetRightStickSection"] = "Правый аналоговый стик геймпада",

            ["SetRsLeft"] = "Правый стик влево:",

            ["SetRsRight"] = "Правый стик вправо:",

            ["SetRsUp"] = "Правый стик вверх:",

            ["SetRsDown"] = "Правый стик вниз:",

            ["RsActNone"] = "Отключено",

            ["BezelSectionTitle"] = "Безели и боковые рамки экрана (автоподстройка)",

            ["BezelThemeLabel"] = "Стиль безела:",

            ["StudioPickBezelFmt"] = "Безел для {0} (боковые арты в горизонтали / банеры в вертикали)",

            ["BezelImportPngBtn"] = "Импорт PNG-безеля...",

            ["BezelDimmingSlider"] = "Яркость безела:",

            ["BezelStyleNone"] = "Без безела",

            ["BezelStyleHardwareArt"] = "Арт консоли",

            ["BezelStyleCartridge"] = "Картридж Ретро",

            ["BezelStyleSuperBorder"] = "Студийная рамка",

            ["BezelStyleCyberArcade"] = "Кибер Аркада",

            ["BezelStyleMuseumDark"] = "Тёмный металл",

            ["BezelStyleRetroMagazine"] = "Ретро 90-х",

            ["BezelStyleCustom"] = "Свой PNG-безел",

            ["StudioImportShaderBtn"] = "Импорт шейдера (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "Палитра команд (Ctrl+K)",

            ["MenuTools"] = "Инструменты",

            ["RomDetailsRaAccountRow"] = "Аккаунт:",

            ["RomDetailsRaLoadBtn"] = "Загрузить достижения",

            ["RomDetailsRaModeRow"] = "Режим:",

            ["RomDetailsRaNoSessionHint"] = "Нажмите «Загрузить достижения», чтобы посмотреть список достижений и прогресс по этой игре.",

            ["RomDetailsRaOpenHubBtn"] = "Открыть центр достижений",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} достижений ({2}/{3} очков)",

            ["RomDetailsTabAchievements"] = "Достижения",

            ["SetCloseToTrayChk"] = "Сворачивать в системный трей при закрытии окна",

            ["SetResetKeysDefaultBtn"] = "Сбросить клавиши по умолчанию",

            ["SetShowFpsOverlayChk"] = "Показывать оверлей FPS и времени кадра (F3)",

            ["StatusAudioMuted"] = "Звук отключен",

            ["StatusGpuAuto"] = "GPU: Авто",

            ["StatusGpuDeviceLabel"] = "Графический процессор",

            ["ThemeSubCyberpunk"] = "Неоновый Найт-Сити: желтый и розовый",

            ["ThemeSubDark"] = "Графитовый кибер-стиль и циан",

            ["ThemeSubDay"] = "Контрастный светлый и океанский синий",

            ["ThemeSubElemental"] = "Матричный изумруд и кибер-лес",

            ["ThemeSubFantasy"] = "Королевское золото и ночная синева",

            ["ThemeSubMidnight"] = "Темный аметист и неоновый фиолет",

            ["ThemeSubNight"] = "Чистый черный OLED и циан",

            ["ThemeSubStorm"] = "Плазма полярного сияния и маджента",

            ["ThemeSubWh40k"] = "Имперская готика, золото и титан",

            ["UpdateSourceAsk"] = "Спрашивать каждый раз",

            ["ViewToggleLabel"] = "Вид",

            ["NavNetplay"] = "Периферия",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "ОБНАРУЖЕННЫЕ КОМНАТЫ В ЛОКАЛЬНОЙ СЕТИ",

            ["SetUpdateMirrorStatusFmt"] = "Текущая версия: {0}. Зеркала: GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "Обычный (Softcore)",

            ["RaMetricHardcore2x"] = "Хардкор (2x очки)",

            ["MpTabSubtitle"] = "4 контроллера, Rumble / Memory Pak, 64DD и жетоны Aleck 64",

            ["SetScale2xLong"] = "2x Нативное (640x480)",

            ["SetScale3xLong"] = "3x Нативное (960x720)",

            ["SetScale4xLong"] = "4x Нативное (1280x960)",

            ["RendererApiInfoFormat"] = "API устройства: Vulkan {0} (минимум 1.0) | OpenGL: {1} (минимум 2.0)",

            ["RendererOpenGlDesc"] = "Максимальная совместимость со старыми ГПУ и драйверами (мин. OpenGL 3.0)",

            ["RendererVulkanDesc"] = "Основной быстрый графический конвейер с безопасным откатом на OpenGL (мин. Vulkan 1.0)",

            ["OptLiteDesc"] = "Минимальная нагрузка: отключает тяжёлые шейдеры, FSR 3 и генерацию кадров на слабых ПК",

            ["OptBalancedDesc"] = "Оптимальный баланс скорости 60 FPS, перемотки (16 МБ) и чёткой графики LCD",

            ["OptPerformanceDesc"] = "Максимальная отзывчивость (Run-Ahead 1 кадр) и полный GPU-апскейлинг для мощных ПК",

            ["OptAccuracyDesc"] = "Аудиоинтерполяция Hermite и расширенный буфер перемотки 24 МБ для максимальной точности",

            ["StormCompilerModeBalancedDesc"] = "Сбалансированная эмуляция VR4300 и RDP без пропуска кадров и спекулятивных задержек",

            ["StormCompilerModePerformanceDesc"] = "Оптимизированный конвейер RDP/RSP и ускорение геометрии с низким откликом",

            ["StormCompilerModeMaximumDesc"] = "Полный конвейер STORM COMPILER: FastMem + SIMD SSE2/NEON + дельта-строки и оптимизация простоев",

            ["StormCompilerModeAuto"] = "Авто (Адаптивный)",

            ["StormCompilerModeAutoDesc"] = "Автоматически выбирает оптимальный профиль STORM COMPILER под ПК и игру",

            ["StormCompilerModeCompatibility"] = "Совместимость (Надёжный)",

            ["StormCompilerModeCompatibilityDesc"] = "Безопасное скалярное выполнение без пропусков простоев",

            ["StormCompilerModeUltra"] = "Ультра (STORM COMPILER Макс)",

            ["StormCompilerModeUltraDesc"] = "Максимальный конвейер STORM COMPILER: FastMem + SIMD SSE2 + XOR-оптимизация",

            ["FilterNearestDesc"] = "Чёткие пиксели без сглаживания и размытия",

            ["FilterBilinearDesc"] = "Плавное линейное сглаживание пикселей",

            ["FilterLcdGridDesc"] = "Классическая матрица и пиксельная сетка дисплея",

            ["FilterRgbSubpixelDesc"] = "Реалистичная RGB-структура субпикселей цветного LCD-экрана",

            ["FilterXbrzLiteDesc"] = "Лёгкое сглаживание диагональных контуров пиксель-арта",

            ["FilterCrtScanlinesDesc"] = "Эффект горизонтальных строк ЭЛТ-монитора",

            ["FilterSharpBilinearDesc"] = "Чёткое билинейное масштабирование без размытия с целочисленной привязкой",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (пространственный апскейлинг EASU + RCAS)",

            ["FilterFsr3Desc"] = "AMD FSR 3 с временным сглаживанием кадров, YCoCg и резким RCAS",

            ["FsrQuality0Desc"] = "Полное 100% нативное разрешение с темпоральным сглаживанием без понижения масштаба",

            ["FsrQuality1Desc"] = "Внутренний масштаб 80% (1.25x) - рекомендуемое качество и чёткость",

            ["FsrQuality2Desc"] = "Внутренний масштаб 67% (1.50x) - высокая чёткость при умеренной нагрузке на ГПУ",

            ["FsrQuality3Desc"] = "Внутренний масштаб 59% (1.70x) - баланс резкости и стабильного фреймпейсинга",

            ["FsrQuality4Desc"] = "Внутренний масштаб 50% (2.00x) - повышенный FPS для средних видеокарт",

            ["FsrQuality5Desc"] = "Внутренний масштаб 33% (3.00x) - максимальная скорость на слабых ГПУ",

            ["Depth3dMode0Desc"] = "Стандартный 2D-вывод без эффекта объёмной глубины",

            ["Depth3dMode1Desc"] = "Параллакс слоёв переднего и заднего плана по датчикам и углу обзора",

            ["Depth3dMode2Desc"] = "Красно-голубое стереоскопическое 3D для анаглифных очков",

            ["Depth3dMode3Desc"] = "Горизонтальная стереопара (Side-by-Side) для XR/VR шлемов и AR-очков",

            ["SetAspectKeepDesc"] = "Сохраняет оригинальные пропорции экрана консоли без искажений",

            ["SetAspectIntDesc"] = "Строго целочисленное масштабирование (1x, 2x, 3x...) для идеальной геометрии пикселей",

            ["SetAspectStretchDesc"] = "Растягивает изображение на всю доступную область экрана",

            ["FilterRusTranslations"] = "Переводы",

            ["AboutDiagnosticsCopyBtn"] = "Скопировать диагностику GPU и системы",

            ["AboutDiagnosticsCopied"] = "Диагностика скопирована в буфер обмена",

            ["SetShowTouchTitle"] = "Сенсорное управление на экране",

            ["SetHideTouchGamepadTitle"] = "Скрывать сенсор при подключении геймпада",

            ["SetFfModeLabel"] = "Режим ускорения",

            ["FfModeToggle"] = "Переключатель (вкл/выкл нажатием)",

            ["FfModeHold"] = "Удержание (ускорение пока нажата)",

            ["KeyOpenMenu"] = "Вызов меню",

            ["KeyHoldFastForward"] = "Ускорение (удержание)",

            ["KeyToggleTouch"] = "Переключить сенсорное управление",

            ["KeyLockScreenView"] = "Закрепить вид экрана",

            ["SetScreenViewLock"] = "Закрепление вида экрана",

            ["StatsTabOverview"] = "Обзор",

            ["StatsTabAnalytics"] = "Аналитика",

            ["StatsTabByGame"] = "По играм",

            ["StatsSummaryFmt"] = "Игры: {0} | Запущено: {1} | Избранное: {2} | Общее время: {3} ч {4} мин",

            ["StatsPlatformRowFmt"] = "{0}: {1} игр ({2} мин)",

            ["NavStats"] = "Статистика",

            ["FilterRecentPlayed"] = "Недавние",

            ["FilterUnplayed"] = "Незапущенные",

            ["FilterHasSaves"] = "С сохранениями",

            ["UpdateHideBackground"] = "Скрыть в фон",

            ["StatsExportDoneFmt"] = "Статистика сохранена: {0}",

            ["StatsTotalGames"] = "Всего игр",

            ["StatsTotalTime"] = "Последний запуск",

            ["StatsTotalLaunches"] = "Запусков",

            ["StatsFavorites"] = "Избранные",

            ["StatsMostPlayed"] = "Самая запускаемая игра",

            ["ShaderPreviewBefore"] = "ДО (Оригинал)",

            ["ShaderApplyBtn"] = "Применить шейдер",

            ["SetBiosFds"] = "BIOS 64DD IPL (IPL.n64):",

            ["SetNesPalLabel"] = "Цветовой профиль Nintendo 64:",

            ["SetNesRegionLabel"] = "Регион и частота N64:",

            ["RegionAuto"] = "Автоопределение",

            ["SetRemoveSpriteLimit"] = "Убрать лимит 8 спрайтов на строку (меньше мерцания)",

            ["SetOverscanCrop"] = "Обрезать края оверскана по бокам",

            ["SetShowTranslateBtnChk"] = "Показывать кнопку перевода экрана (по умолчанию скрыта)",

            ["HudFdsFlipBtn"] = "Сторона A/B",

            ["HudFdsFlipDone"] = "Сторона диска 64DD переключена",

            ["HudFdsEjectBtn"] = "Вставить/Извлечь",

            ["HudFdsEjectDone"] = "Состояние диска 64DD переключено",

            ["HudInsertCoinBtn"] = "Жетон",

            ["HudInsertCoinDone"] = "Жетон брошен в автомат",

            ["HudTranslateBtn"] = "Перевод",

            ["HudTranslateReady"] = "Экранный перевод готов",

            ["KeyMicLabel"] = "Голосовой модуль VRU",

            ["MpFourScoreLabel"] = "Адаптер Four Score (4 игрока):",

            ["MpFourScoreAuto"] = "Авто",

            ["MpFourScoreOn"] = "Включен (4 игрока)",

            ["MpFourScoreOff"] = "Отключен (2 игрока)",

            ["MpZapperLabel"] = "Слот 1 Controller Pak:",

            ["MpZapperAuto"] = "Автоопределение",

            ["MpZapperPort2"] = "Rumble Pak",

            ["MpZapperOff"] = "Отключен",

            ["MpFdsAutoInsert"] = "Автоматически подключать диск 64DD при запуске",

            ["MpStatusStandard"] = "Стандартные контроллеры (2 игрока)",

            ["MpStatusFourScore"] = "Активен адаптер Four Score (4 игрока)",

            ["MpStatusZapper"] = "Активен Rumble Pak",

            ["SetSkinNesLabel"] = "3D-корпус для Nintendo 64:",

            ["SetSkinFamicomLabel"] = "3D-корпус для Nintendo 64DD:",

            ["SetSkinFdsLabel"] = "3D-корпус для Nintendo iQue Player:",

            ["SetSkinDendyLabel"] = "3D-корпус для Seta Aleck 64:",

            ["SetSkinVsLabel"] = "3D-корпус для Seta Aleck 64:",

            ["SetSkinPc10Label"] = "3D-корпус для Aleck 64:",

            ["SetSkinNmLabel"] = "3D-корпус для iQue Player:",

            ["StormCompilerModeLowLatency"] = "Низкая задержка (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "Минимальная задержка ввода с опережением кадров и быстрой синхронизацией RDP",

            ["Np4HubTitle"] = "Мультиплеер (4 режима)",

            ["Np4ModeLocal"] = "Локальная",

            ["Np4ModeLan"] = "Сеть LAN",

            ["Np4ModeInternet"] = "Интернет (SGW)",

            ["Np4ModeLocalNet"] = "Линк-туннель",

            ["Np4LocalDesc"] = "Игра на одном устройстве с контроллерами P1/P2+ и локальной периферией.",

            ["Np4LanDesc"] = "Создайте или найдите комнату в локальной сети по UDP или IP:Порт.",

            ["Np4InternetDesc"] = "Создайте или войдите по коду комнаты через релей-сервер SGW.",

            ["Np4LocalNetDesc"] = "Туннелирование локального линк-канала через интернет по коду комнаты SGW.",

            ["Np4RoomCodeLabel"] = "Код комнаты",

            ["Np4RoomNameLabel"] = "Название комнаты",

            ["Np4PlayerNameLabel"] = "Имя игрока",

            ["Np4HostIpLabel"] = "IP хоста",

            ["Np4PortLabel"] = "Порт",

            ["Np4BtnStartLocal"] = "Включить локальную игру",

            ["Np4BtnHostLan"] = "Создать LAN",

            ["Np4BtnJoinLan"] = "Войти по IP",

            ["Np4BtnScanLan"] = "Найти LAN",

            ["Np4BtnCreateRoom"] = "Создать комнату",

            ["Np4BtnJoinRoom"] = "Войти по коду",

            ["Np4BtnListRooms"] = "Список комнат",

            ["Np4BtnDisconnect"] = "Отключиться",

            ["Np4StatusIdle"] = "Не подключено",

            ["Np4StatusActiveFmt"] = "Активно: P{0} ({1}P, {2} мс)",

            ["Np4RoomsEmpty"] = "Активные комнаты не найдены.",

            ["Np4LanRoomsHeader"] = "Найденные комнаты LAN",

            ["Np4SgwRoomsHeader"] = "Интернет-комнаты SGW",

            ["Np4RoomCreatedFmt"] = "Комната создана: {0}",

            ["Np4RoomJoinedFmt"] = "Вход в комнату {0} (P{1})",

            ["Np4ErrorFmt"] = "Ошибка релея: {0}",

            ["Np4PacketsFmt"] = "Отправлено {0} / Получено {1}",

            ["Np4LocalStarted"] = "Локальный мультиплеер активен",

            ["SetSkinActiveLabel"] = "3D-скин консоли:",

            ["SetN64RegionLabel"] = "Видеорегион N64:",

            ["SetN64RdpLabel"] = "Графический режим STORM CORE:",

            ["SetN64CpuLabel"] = "Режим ядра CPU:",

            ["SetN64ExpPak"] = "Память RDRAM (Expansion Pak):",

            ["SetN64RspLabel"] = "Аудиоплагин RSP:",

            ["SetN64Ram4Mb"] = "4 МБ (Стандарт)",

            ["SetN64Ram8Mb"] = "8 МБ (Expansion Pak)",

            ["SetN64FbEmulation"] = "Эмуляция буфера кадра (Framebuffer Emulation)",

            ["SetN64CopyColorLabel"] = "Копирование цвета в RDRAM:",

            ["SetN64CopyColorOff"] = "Откл.",

            ["SetN64CopyColorSync"] = "Синхронно",

            ["SetN64CopyColorAsync"] = "Асинхронно",

            ["SetN64HwLighting"] = "Аппаратное освещение (Hardware Lighting)",

            ["SetN64NativeResLabel"] = "Множитель разрешения:",

            ["SetN64NativeResOff"] = "Откл.",

            ["SetN64CountPerOpLabel"] = "CountPerOp (тактовый делитель):",

            ["LeftHandedMode"] = "Режим левши",

            ["SetBios64ddIpl"] = "BIOS 64DD IPL (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "BIOS Aleck 64 (aleck64.zip):",

            ["HudDdFlipBtn"] = "Перевернуть диск 64DD",

            ["HudDdFlipDone"] = "Сторона диска 64DD переключена",

            ["HudDdEjectBtn"] = "Извлечь / вставить 64DD",

            ["HudDdEjectDone"] = "Диск 64DD переключен",

            ["SetDreamRegionLabel"] = "Регион Dreamcast:",

            ["SetDreamCable"] = "Тип видеокабеля:",

            ["SetDreamWidescreen"] = "Широкоэкранный режим 16:9",

            ["SetDreamPerPixel"] = "Попиксельная прозрачность",

            ["SetDreamVmuPip"] = "Показывать экран VMU поверх игры",

            ["SetBiosDcDir"] = "Папка BIOS Dreamcast:",

            ["SetBiosVmu"] = "BIOS VMU (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "Сменить диск",

            ["HudDiscNextDone"] = "Выбран следующий диск",

            ["SettingsWindowTitle"] = "Настройки",
            ["SettingsRestoreDefaultsBtn"] = "По умолчанию",
            ["ActionOk"] = "ОК",
            ["RestoreDefaultsConfirmMsg"] = "Настройки сброшены к значениям по умолчанию",
            ["ViewModeGrid"] = "Сетка",
            ["ViewModeList"] = "Список",
            ["PlatformAllOption"] = "Все платформы",
            ["SortByTitle"] = "По названию",
            ["SortByRecent"] = "Недавно играли",
            ["SortByMostPlayed"] = "Часто запускаемые",
            ["SortBySize"] = "По размеру",
            ["StatusBarCustomize"] = "Настройка панели состояния",
            ["StatusBarShowSpeed"] = "Скорость (%)",
            ["StatusBarShowFps"] = "Кадры в секунду (FPS)",
            ["StatusBarShowFrametime"] = "Время кадра (мс)",
            ["StatusBarShowRam"] = "Память (МБ)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} мс",
            ["StatusBarRamFmt"] = "{0} МБ",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Гц)",
            ["RegionPal50"] = "PAL (50 Гц)",
            ["SetN64RdpPerf"] = "STORM CORE (Производительность)",
            ["SetN64RdpAccurate"] = "STORM CORE (Потактовая точность)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (Быстрый)",
            ["SetN64RspLle"] = "LLE (Потактовая точность)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "Кэширующий интерпретатор",
            ["SetCpuPureInterp"] = "Чистый интерпретатор",
            ["PakPortFmt"] = "Controller Pak (Порт {0}):",
            ["PakNone"] = "Нет",
            ["PakMemPak"] = "Memory Pak",
            ["PakRumble"] = "Rumble Pak",
            ["PakTransfer"] = "Transfer Pak",
            ["SkinN64Charcoal"] = "N64 Антрацитовый серый",
            ["SkinN64FuntasticGrape"] = "Funtastic Виноградный фиолетовый",
            ["SkinN64FuntasticIce"] = "Funtastic Ледяной синий",
            ["SkinN64FuntasticJungle"] = "Funtastic Джунгли зелёный",
            ["SkinN64FuntasticFire"] = "Funtastic Огненно-оранжевый",
            ["SkinN64FuntasticWatermelon"] = "Funtastic Арбузный красный",
            ["SkinN64FuntasticSmoke"] = "Funtastic Дымчатый чёрный",
            ["SkinN64PikachuBlue"] = "Pikachu N64 Синий",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD Графитовый привод",
            ["SkinN64DdRandnetBlue"] = "64DD Синий Randnet",
            ["SkinN64DdDevAmber"] = "64DD Девкит Янтарь",
            ["SkinN64DdFzeroRed"] = "64DD F-Zero Кармин",
            ["SkinN64DdMarioArtist"] = "64DD Мастерская Mario Artist",
            ["SkinN64DdBrushedTitanium"] = "64DD Матовый титан",
            ["SkinN64DdGoldEdition"] = "64DD Чемпионское золото",
            ["SkinN64DdTransparentCrystal"] = "64DD Прозрачный кристалл",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue Классический сланец",
            ["SkinIqueGlacierWhite"] = "iQue Ледниковый белый",
            ["SkinIqueJadeEmerald"] = "iQue Нефритовый изумруд",
            ["SkinIqueCrimsonDragon"] = "iQue Алый дракон",
            ["SkinIqueCobaltBlue"] = "iQue Кобальтовый синий",
            ["SkinIqueCarbonPro"] = "iQue Карбон Pro",
            ["SkinIqueGoldEdition"] = "iQue Золотое издание",
            ["SkinIqueTransparentCrystal"] = "iQue Прозрачный кристалл",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 Аркадный красный",
            ["SkinAleck64CyberNavy"] = "Aleck 64 Кибер-синий",
            ["SkinAleck64NeoSteel"] = "Aleck 64 Нео-сталь",
            ["SkinAleck64AmberCrt"] = "Aleck 64 Янтарный CRT",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 Изумрудный кабинет",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 Полночный чёрный",
            ["SkinAleck64GoldEdition"] = "Aleck 64 Золотое издание",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 Кристальный кабинет",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "ОБЛАКО",
            ["BtnDelete"] = "Удалить",
            ["ConfirmDeleteTitle"] = "Удалить игру с диска?",
            ["ConfirmDeleteMsgFmt"] = "Файл \"{1}\" ({0}) будет безвозвратно удален с диска. Ваши сохранения останутся нетронутыми.",
            ["CtxDeleteGame"] = "Удалить игру...",
            ["CtxOpenFolder"] = "Открыть папку с файлом",
            ["ErrDeleteCloudBlocked"] = "Игры из облачного каталога STORM GAMES WORLD нельзя удалять с диска.",
            ["OptSgwDirectPlay"] = "Прямой запуск игр из каталога STORM GAMES WORLD (без ручной загрузки)",
            ["SgwStreamLaunchingTitle"] = "Загрузка игры из STORM GAMES WORLD...",
            ["ToastGameDeletedFmt"] = "Игра удалена с диска: {0}",
            ["RemovableDrivesLabel"] = "Съемные накопители (USB / microSD):",
        },

        ["en"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "Gamepad Hotkeys (XInput)",
            ["KeySlotPrevLabel"] = "Previous Slot",
            ["KeySlotNextLabel"] = "Next Slot",
            ["KeyVolUpLabel"] = "Volume Up",
            ["KeyVolDownLabel"] = "Volume Down",
            ["SetPressGamepadWait"] = "Press button/stick...",
            ["SetResetGamepadHotkeysBtn"] = "Reset Gamepad Hotkeys",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Nintendo 64, Nintendo 64DD, Nintendo iQue Player and Seta Aleck 64 Emulator",

            ["MenuFile"] = "File",

            ["MenuEmulation"] = "Emulation",

            ["MenuSkins"] = "Skins and Overlays",

            ["MenuSettings"] = "Settings",

            ["MenuHelp"] = "Help",

            ["MenuOpenRom"] = "Open Game ROM...",

            ["MenuScanFolder"] = "Add Games Folder...",

            ["MenuRescanLibrary"] = "Rescan Library",

            ["MenuExit"] = "Exit",

            ["MenuResume"] = "Resume",

            ["MenuPause"] = "Pause",

            ["MenuReset"] = "Reset Console",

            ["MenuQuickSave"] = "Quick Save",

            ["MenuQuickLoad"] = "Quick Load",

            ["MenuCheckUpdates"] = "Check for Updates...",

            ["MenuAbout"] = "About STORM N64",

            ["LaunchGame"] = "Launch Game",

            ["ActionClose"] = "Close",

            ["ActionCancel"] = "Cancel",

            ["TrayReady"] = "Ready",

            ["TrayOpenWindow"] = "Open Main Window",

            ["TrayContinue"] = "Resume Game",

            ["TrayPause"] = "Pause Emulation",

            ["TraySettings"] = "Settings",

            ["TrayExit"] = "Exit",

            ["SettingsSavedMsg"] = "Configuration saved",

            ["SearchLibraryPlaceholder"] = "Search games in library...",

            ["SearchSettingsPlaceholder"] = "Search settings...",

            ["SaveSettingsBtn"] = "Save Settings",

            ["TabCoreOpt"] = "System",

            ["TabVideo"] = "Video",

            ["TabCoversBadges"] = "Library & Covers",

            ["TabMultiplayer"] = "Peripherals (4P / Rumble / 64DD)",

            ["TabAudio"] = "Audio",

            ["TabSkins"] = "3D Skins & Overlays",

            ["TabInput"] = "Input",

            ["TabRA"] = "RetroAchievements",

            ["TabThemes"] = "General",

            ["SecCoversTitle"] = "Cover Art Sources (Off by Default)",

            ["SecBadgesTitle"] = "Game Card Badges",

            ["OptLibretroCovers"] = "Show Libretro BoxArt Covers (N64 / 64DD index)",

            ["OptRaCovers"] = "RetroAchievements Badges (by ROM hash)",

            ["OptPlatformBadge"] = "Show Platform Badge (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "Show Region Badge (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "Show Hardware Badges (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "Show RetroAchievements Trophy Badge",

            ["BtnClearCoverCache"] = "Clear Cover Cache",

            ["BtnFetchCoversNow"] = "Fetch Missing Covers Now",

            ["OptProfileTitle"] = "Performance mode",

            ["OptLite"] = "Lite (Old PCs / Power Saving)",

            ["OptBalanced"] = "Balanced (Recommended)",

            ["OptPerformance"] = "Performance (Modern PCs)",

            ["OptAccuracy"] = "High Accuracy (Cycle Accurate)",

            ["MpSectionTitle"] = "N64 Peripherals & Co-Op: 4P Controllers, Rumble & 64DD",

            ["MpDisconnected"] = "Disconnected",

            ["MpModeLoopback"] = "Local Loopback Link (Same PC)",

            ["MpBtnConnect"] = "Start / Connect",

            ["MpBtnDisconnect"] = "Disconnect",

            ["MpBtnScanLan"] = "Scan LAN / Wi-Fi Rooms",

            ["RaCenterTitle"] = "RETROACHIEVEMENTS HUB",

            ["RaTestConn"] = "Test Connection",

            ["RaRefreshProfile"] = "Refresh Profile & Points",

            ["RaSyncQueue"] = "Sync Offline Queue",

            ["RaAccountSettings"] = "Account & Login",

            ["RaOpenWeb"] = "Open on RetroAchievements.org",

            ["RaFilterAll"] = "All",

            ["RaFilterUnlocked"] = "Unlocked",

            ["RaFilterLocked"] = "Locked",

            ["RaFilterMissable"] = "Missable",

            ["RaFilterLeaderboards"] = "Leaderboards",

            ["PauseBadge"] = "PAUSED",

            ["PauseTabSlots"] = "Save Slots (10)",

            ["PauseTabSkins"] = "Skin & Overlay",

            ["PauseTabVideo"] = "Video & Power",

            ["PauseTabAudio"] = "Audio Mixer",

            ["PauseTabLink"] = "Multiplayer / Link",

            ["PauseTabSensors"] = "Sensors & Core",

            ["PauseTabRam"] = "RAM Finder",

            ["PauseExitLib"] = "Exit to Library",

            ["UpdateCheckingTitle"] = "Checking for updates...",

            ["UpdateCheckingSubtitle"] = "Querying GitHub Releases API (ReiKatari/STORM_N64) and STORM GAMES WORLD mirror...",

            ["UpdateAvailableTitle"] = "Update Available",

            ["UpdateCurrentLabel"] = "Current",

            ["UpdateNewLabel"] = "New",

            ["UpdateWhatsNewLabel"] = "What's new:",

            ["UpdateNowBtn"] = "Update Now",

            ["UpdateRemindLaterBtn"] = "Remind Later",

            ["UpdateSkipVersionBtn"] = "Skip Version",

            ["UpdateOpenPageBtn"] = "Open Release Page",

            ["UpdatePreparing"] = "Preparing download...",

            ["UpdateUpToDateTitle"] = "Up to Date",

            ["UpdateUpToDateMsg"] = "You are running the latest version STORM N64 {0} (source: {1}).",

            ["UpdateErrorTitle"] = "Update Check Failed",

            ["UpdateErrorDefault"] = "Could not retrieve update information.",

            ["UpdateErrorDownload"] = "Failed to download or verify the update package.",

            ["UpdateRetryBtn"] = "Retry",

            ["UpdateOkBtn"] = "OK",

            ["UpdateSizeMbFmt"] = "{0:F1} MB",

            ["UpdateSpeedMbFmt"] = "{0:F1} MB/s",

            ["RomFoldersTitle"] = "ROM Folders (Game Library)",

            ["RomFoldersDesc"] = "The built-in roms folder and standard directories are also scanned automatically.",

            ["BtnAddFolder"] = "ROM Folder",

            ["BtnRemoveFolder"] = "Remove",

            ["RomFoldersEmpty"] = "No custom ROM folders added yet.",

            ["BtnBrowse"] = "Browse",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "FSR quality preset:",

            ["FsrQuality0"] = "Native AA (100%)",

            ["FsrQuality1"] = "Super Quality (80%)",

            ["FsrQuality2"] = "Quality (67%)",

            ["FsrQuality3"] = "Balanced (59%)",

            ["FsrQuality4"] = "Performance (50%)",

            ["FsrQuality5"] = "Ultra Performance (33%)",

            ["FsrSharpnessLabel"] = "FSR RCAS sharpness:",

            ["Depth3dSection"] = "3D Depth, Effects and Color",

            ["Depth3dModeLabel"] = "3D depth mode:",

            ["Depth3dMode0"] = "Off",

            ["Depth3dMode1"] = "3D parallax (window depth)",

            ["Depth3dMode2"] = "Stereoscopic 3D anaglyph (red / cyan)",

            ["Depth3dMode3"] = "Stereoscopic 3D side-by-side (XR / VR glasses)",

            ["Depth3dStrengthLabel"] = "3D depth intensity:",

            ["FrameGenToggle"] = "Frame Generation (60 -> 120 FPS)",

            ["FrameGenNote"] = "Optional midpoint interpolation for 120 Hz displays (+~16.7 ms input latency). RetroAchievements Hardcore compatible.",

            ["GpuRendererLabel"] = "Renderer:",

            ["GpuMinReqLabel"] = "Minimum: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "Catalog",

            ["NavLibrary"] = "Library",

            ["NavFavorites"] = "Favorites",

            ["NavRecent"] = "Recent",

            ["NavSkins"] = "3D Skins",

            ["NavAchievements"] = "Achievements",

            ["NavSettings"] = "Settings",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "Official Nintendo 64 / 64DD / iQue / Aleck 64 games and translations catalog",

            ["CatalogSearchPlaceholder"] = "Search games and translations in catalog...",

            ["CatalogRefreshBtn"] = "Refresh",

            ["CatalogFolderLabel"] = "Download folder:",

            ["CatalogRegionAll"] = "All regions",
            ["CatalogSourceInstalled"] = "Installed",
            ["CatalogSourceOtherTeams"] = "Other teams",
            ["HudRewindSpeedFmt"] = "Rewind ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "REWIND",
            ["HudFfSpeedTitle"] = "SPEED",
            ["HudFfMaxLabel"] = "MAX",
            ["HudRewindEmpty"] = "No frames available to rewind",
            ["CatalogFilterAll"] = "All",

            ["CatalogFilterTranslations"] = "Translations",

            ["CatalogFilterUpdatesFmt"] = "Updates ({0})",

            ["CatalogDownloadBtn"] = "Download",

            ["CatalogUpdateFmt"] = "Update ({0} -> {1})",

            ["CatalogUpdateBtn"] = "Update",

            ["CatalogTranslateBtn"] = "Download Translation (RUS)",

            ["CatalogInstalledBadge"] = "Installed",

            ["CatalogUpdateTooltip"] = "All saves (.sav), save states, .raprog, cheats, and favorites are migrated automatically and the old file is removed.",

            ["CatalogCancelBtn"] = "Cancel",

            ["CatalogEmptyMsg"] = "No games found. Click Refresh or adjust the filter.",

            ["CatalogLoadingMsg"] = "Loading STORM GAMES WORLD catalog...",

            ["CatalogDownloadingFmt"] = "Downloading: {0}",

            ["CatalogDoneMsgFmt"] = "Completed: {0}",

            ["BtnUpdateFromSgw"] = "Update from STORM GAMES WORLD",

            ["BadgeUpdatePrefix"] = "UPD",

            ["UpdateSourceLabel"] = "Download source",

            ["DefaultUpdateSourceSetting"] = "Default update source:",

            ["AutoCheckGameUpdatesSetting"] = "Background check for game and translation updates (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "Saves (.sav), save states, cheats, and favorites are migrated automatically.",

            ["CatalogMetaTitle"] = "Game title:",

            ["CatalogMetaRegion"] = "Region:",

            ["CatalogMetaVersion"] = "Version:",

            ["CatalogMetaCodeName"] = "Code name:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "Translator:",

            ["CatalogMetaTranslationVersion"] = "Translation version:",

            ["CatalogMetaSize"] = "File size:",

            ["CatalogNotesShow"] = "Show translation notes",

            ["CatalogNotesHide"] = "Hide translation notes",

            ["CatalogHttp404Error"] = "File is missing or temporarily unavailable on server (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "{0} game updates available on STORM GAMES WORLD",

            ["CatalogBannerOpenUpdates"] = "Review",

            ["CatalogReasonRusAvailable"] = "Russian translation available",

            ["CatalogReasonTransUpdate"] = "Translation update available",

            ["CatalogReasonNewVersion"] = "Newer ROM version available",

            ["CatalogTransTypeTextAndTextures"] = "Text & Textures",

            ["CatalogTransTypeTextOnly"] = "Text Only",

            ["CatalogTransTypeTextAndVoice"] = "Text & Voice",

            ["CatalogTransTypeFull"] = "Full",

            ["CatalogTransTypeVoice"] = "Voice",

            ["CatalogTransTypeSubtitles"] = "Subtitles",

            ["FsrInterlockLiteBanner"] = "Lite (Old PCs) profile active - AMD FSR 3 and Frame Generation (60 -> 120 FPS) are locked",

            ["FsrInterlockSwitchBalancedBtn"] = "Switch to Balanced",

            ["FsrInterlockShaderBanner"] = "Custom shader active (.slangp: {0}) - built-in AMD FSR is disabled",

            ["FsrInterlockResetShaderBtn"] = "Reset shader (.slangp)",

            ["FsrInterlockActiveFsr1"] = "Active: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "Active: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "Frame Generation 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "Select AMD FSR 1 or AMD FSR 3 filter to configure sharpness and quality presets",

            ["FsrInterlockRequiresFsrHint"] = "Available only when AMD FSR 1 or AMD FSR 3 is selected",

            ["FsrInterlockControlsShaderDisabled"] = "Disabled: custom .slangp shader override is active",

            ["FsrInterlockFrameGenLockReason"] = "Locked in Lite (Old PCs) profile. Switch to Balanced to enable 60 -> 120 FPS.",

            ["FsrInterlockFsr3LockHint"] = "AMD FSR 3 is locked in Lite (Old PCs) profile (use Bilinear or AMD FSR 1).",

            ["FsrInterlockFsr3RejectedMsg"] = "AMD FSR 3 is unavailable in Lite (Old PCs) profile - reverted to Bilinear.",

            ["FsrInterlockLockedTag"] = "Locked",

            ["ModFilterAll"] = "All Mods",

            ["SystemLcdFilterLabel"] = "System LCD Filter:",

            ["UpscalingAlgorithmLabel"] = "Upscaling Algorithm:",

            ["FilterNearest"] = "None (Nearest)",

            ["FilterBilinear"] = "Linear",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "LCD Subpixels",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "Scanlines",

            ["FilterSharpBilinear"] = "Sharp Bilinear",

            ["UnitMb"] = "MB",

            ["UnitKb"] = "KB",

            ["UnitBytes"] = "bytes",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "frames",

            ["UnitPts"] = "pts",

            ["CommonError"] = "Error",

            ["SizeMbFmt"] = "{0:0.1} MB",

            ["SizeKbFmt"] = "{0:0} KB",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} MB",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "Ready",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "Unified STORM N64 core ready",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "Configuration saved",

            ["UiSelectOrDropRom"] = "Select a game from the library or drop a ROM file into the window",

            ["UiLaunchFailedFmt"] = "Failed to launch {0}",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3} pts)",

            ["UiUnsupportedFileFmt"] = "Unsupported or corrupted file: {0}",

            ["MainCoresVersionFmt"] = "Unified STORM N64 Core | storm_n64_core version: {0}",

            ["AboutOpenSourceDesc"] = "100% free open-source software (MPL-2.0): no ads, subscriptions, or telemetry.",

            ["PrivacyPolicyLink"] = "Privacy Policy",

            ["ThirdPartyLicensesLink"] = "Third-Party Licenses",

            ["DialogRomFilterName"] = "Nintendo 64 / 64DD / iQue / Aleck 64 ROMs",

            ["BentoHardwareHeader"] = "ACTIVE CORES & 3D SKINS",

            ["BentoCoreNotLoaded"] = "Core not loaded",

            ["BentoCoresPrefix"] = "Cores:",

            ["SetSecStormCoreCompiler"] = "STORM CORE & STORM COMPILER",

            ["SetEnableStormCompiler"] = "Enable STORM COMPILER (VR4300/RDP Acceleration + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "STORM COMPILER Mode:",

            ["StormCompilerModeBalanced"] = "Balanced",

            ["StormCompilerModePerformance"] = "Performance",

            ["StormCompilerModeMaximum"] = "Maximum (Rec.)",

            ["StormCompilerOffLabel"] = "Off (Scalar)",

            ["BentoCompilerPrefix"] = "Compiler:",

            ["SetSecPerformanceTiming"] = "Performance, Timing & Rewind",

            ["SetSecCoreBios"] = "Console Region & 64DD Disks",

            ["BentoConfigureSkinsBtn"] = "Configure 3D skins & overlays",

            ["HeroViewFullCoverTip"] = "Click to view full-screen cover",

            ["HeroEmptyTitle"] = "Select a game from your library or drop a ROM",

            ["HeroDesc"] = "Supports Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64, 3D skins, and IPS/UPS/BPS patches.",

            ["HeroLaunchGame"] = "Launch Game",

            ["HeroGameDetails"] = "Game Details",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - Ready to launch",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = "Drop any .z64, .n64, .v64, .ndd, .wad, .u3, .zip, or .7z file into the window, or pick a game folder.",

            ["HeroMetaFmt"] = "Code: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "Launches: {0} | Click the cover to zoom full screen.",

            ["HeroPlaysNoCoverFmt"] = "Launches: {0} | Open Game Details to configure cheats and saves.",

            ["FilterAll"] = "All games",

            ["FilterFavorites"] = "Favorites",

            ["FilterWithAchievements"] = "With Achievements",

            ["ViewTable"] = "Table",

            ["ViewGrid"] = "Grid",

            ["PickRomFolderTitle"] = "Select Nintendo 64 / 64DD / iQue / Aleck 64 games folder",

            ["FolderAddedFmt"] = "Folder added: {0}",

            ["ColPlatform"] = "PLATFORM",

            ["ColGameTitle"] = "GAME TITLE",

            ["ColRegion"] = "REGION",

            ["ColCode"] = "CODE",

            ["ColSize"] = "SIZE",

            ["ColPlays"] = "PLAYS",

            ["ColLastPlayed"] = "LAST PLAYED",

            ["InspectorTitle"] = "CARTRIDGE INSPECTOR",

            ["InspectorSelectGame"] = "Select a game",

            ["InspectorQuickSlots"] = "QUICK SAVE SLOTS (1..4)",

            ["InspectorSystemProfile"] = "SYSTEM PROFILE",

            ["InspectorActiveCore"] = "Active core:",

            ["InspectorSkin"] = "3D skin:",

            ["InspectorOverlay"] = "Overlay:",

            ["InspectorBtnProps"] = "Properties",

            ["InspectorBtnCheats"] = "Cheats",

            ["InspectorBtnSaves"] = "Saves",

            ["InspectorSelectInList"] = "Select a game from the list",

            ["SlotEmptyWord"] = "Empty",

            ["SlotNumberFmt"] = "Slot {0}",

            ["SlotEmptyLabel"] = "Empty slot",

            ["CmdSearchHint"] = "Enter a command or game title...",

            ["CmdEscHint"] = "ESC to close",

            ["CmdLaunchTitle"] = "Launch selected game",

            ["CmdLaunchSub"] = "Launch active Nintendo 64 / 64DD / iQue / Aleck 64 ROM immediately",

            ["CmdSkinsTitle"] = "3D skins & overlays",

            ["CmdSkinsSub"] = "40 unique 3D console skins across all 4 N64 platforms",

            ["CmdSettingsTitle"] = "Open Settings",

            ["CmdSettingsSub"] = "Unified STORM N64 core, video filters, audio mixer & input",

            ["CmdRescanTitle"] = "Rescan game folders",

            ["CmdRescanSub"] = "Search for .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z files",

            ["CmdCheckUpdatesTitle"] = "Check for Updates",

            ["CmdCheckUpdatesSub"] = "Dual-mirror check on GitHub & STORM GAMES WORLD",

            ["CoverAutoLoading"] = "Loading cover from Libretro Thumbnails...",

            ["CoverAutoDisabled"] = "Auto cover download is disabled. Click 'Download Cover'.",

            ["CoverDownloadBtn"] = "Download Cover",

            ["CoverRefreshBtn"] = "Refresh Cover",

            ["CoverSearching"] = "Searching cover...",

            ["CoverNotFoundLibretro"] = "Cover not found in Libretro Thumbnails.",

            ["DropImportTitle"] = "DROP FILES TO LAUNCH & IMPORT",

            ["DropImportSub"] = "Supports .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z, and game folders",

            ["RomDetailsTabInfo"] = "Cartridge Info",

            ["RomDetailsTabSaves"] = "Saves (10 Slots)",

            ["RomFieldTitle"] = "Game Title:",

            ["RomFieldFile"] = "File:",

            ["RomFieldExtension"] = "Extension:",

            ["RomFieldPlatform"] = "Platform:",

            ["RomFieldHeader"] = "ROM Header:",

            ["RomFieldCode"] = "Game Code:",

            ["RomFieldRegion"] = "Region:",

            ["RomFieldSize"] = "Size:",

            ["RomFieldRaHash"] = "RetroAchievements Hash:",

            ["RomFieldSavSave"] = "Battery save (.sav):",

            ["RomFieldSavSize"] = ".sav size:",

            ["RomSavNotCreated"] = "Not created yet",

            ["CheatsHardcoreLocked"] = "RetroAchievements Hardcore mode active: cheats are locked.",

            ["CheatsNoneAdded"] = "No cheats added yet.",

            ["CheatNamePlaceholder"] = "Cheat Name",

            ["CheatCodePlaceholder"] = "Code (GameShark, ActionReplay or GameGenie)",

            ["BtnAddCheatCode"] = "Add Cheat Code",
            ["BtnAddToCheatCode"] = "Add to code",
            ["FilterAllPlatforms"] = "All Platforms",

            ["BootInitCore"] = "Initializing core and 3D skin...",

            ["BootCoreSkipHintFmt"] = "Core: {0} | 60 Hz | Click to skip",

            ["SkinNoneUpper"] = "NO SKIN",

            ["SkinNoneLabel"] = "No Skin",

            ["HudSkinBtn"] = "3D Skin",

            ["HudOverlayBtn"] = "Button Overlay",

            ["HudRewindBtn"] = "Rewind",

            ["HudFastForwardFmt"] = "Fast-Forward ({0:0.#}x)",

            ["HudFullscreenBtn"] = "Fullscreen (F11)",

            ["HudSaveStateBtn"] = "Save State (F5)",

            ["HudLoadStateBtn"] = "Load State (F8)",

            ["HudScreenshotBtn"] = "Screenshot (F12)",

            ["HudPauseBtn"] = "Pause (Esc)",

            ["HudExitBtn"] = "Exit",

            ["HudRumbleSuffix"] = " | Rumble",

            ["HudRewindDone"] = "Rewound frames",

            ["HudScreenshotSavedFmt"] = "Screenshot saved: {0}",

            ["HudScreenshotErrFmt"] = "Screenshot error: {0}",

            ["PauseEscResume"] = "ESC - Resume",

            ["PauseBtnResume"] = "Resume",

            ["PauseBtnRewind"] = "Rewind",

            ["PauseBtnReset"] = "Reset Console",

            ["PauseBtnExitLib"] = "Exit to Library",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS HARDCORE",

            ["PauseSaveBtn"] = "Save",

            ["PauseLoadBtn"] = "Load",

            ["PauseActivePlatFmt"] = "Active platform: {0}",

            ["PausePatchesTitle"] = "ROM Patches",

            ["PauseApplyPatchBtn"] = "Apply IPS/UPS/BPS Patch...",

            ["PausePickPatchTitle"] = "Select patch file (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "Cheat Manager",

            ["RamTapNewSearch"] = "Click 'New Search' to take a RAM snapshot",

            ["RamBtnNewSearch"] = "New Search",

            ["RamRegionLabel"] = "Memory Region:",

            ["RamSizeLabel"] = "Value Size:",

            ["Ram8Bit"] = "8-bit (1 byte)",

            ["Ram16Bit"] = "16-bit (2 bytes)",

            ["Ram32Bit"] = "32-bit (4 bytes)",

            ["RamSearchValueHint"] = "Search value",

            ["RamWriteValueHint"] = "Write value",

            ["RamSnapshotFmt"] = "Snapshot created: {0} addresses",

            ["RamEq"] = "Equal",

            ["RamGt"] = "Greater",

            ["RamLt"] = "Less",

            ["RamInc"] = "Increased",

            ["RamDec"] = "Decreased",

            ["RamHitRowFmt"] = "{0}  |  Current: {1} (0x{2:X})",

            ["RamBtnWrite"] = "Write",

            ["RamWroteFmt"] = "Wrote {0} to {1}",

            ["RamMatchesFmt"] = "Matches found: {0}",

            ["CoreConsoleReset"] = "Console reset",

            ["CoreSlowdownHardcoreBlocked"] = "Slowdown is disabled in RetroAchievements Hardcore mode",

            ["CoreStepHardcoreBlocked"] = "Frame-stepping is disabled in RetroAchievements Hardcore mode",

            ["CorePatchHardcoreBlocked"] = "Applying soft patches mid-game is disabled in Hardcore mode",

            ["CorePatchAppliedFmt"] = "Patch applied: {0}",

            ["CoreStateSavedFmt"] = "State saved to slot {0}",

            ["CoreStateLoadedFmt"] = "State loaded from slot {0}",

            ["CoreLoadHardcoreBlocked"] = "Save state loading is disabled in RetroAchievements Hardcore mode",

            ["CoreRewindHardcoreBlocked"] = "Rewind is disabled in RetroAchievements Hardcore mode",

            ["CoreLinkTimeoutFmt"] = "Link timeout: {0}:{1}",

            ["CoreLinkActiveFmt"] = "Link active: {0}",

            ["CoreLinkErrorFmt"] = "Link error ({0}): {1}",

            ["CoreLinkDisconnected"] = "Link disconnected",

            ["CoreRamHardcoreBlocked"] = "RAM Finder is disabled in RetroAchievements Hardcore mode",

            ["CoreWriteRamHardcoreBlocked"] = "Writing to memory is disabled in RetroAchievements Hardcore mode",

            ["CoreHardcoreActivated"] = "Hardcore enabled: console reset, cheats and state loading disabled",

            ["CoreSwitchedCasual"] = "Switched to Casual mode (no reset)",

            ["CoreAchFallbackFmt"] = "Achievement #{0}",

            ["CoreChallengeFallbackFmt"] = "Challenge #{0}",

            ["CoreLbFallbackFmt"] = "Leaderboard #{0}",

            ["CheatDefaultName"] = "Cheat",

            ["GpuBackendAuto"] = "Auto (Vulkan -> OpenGL/ANGLE -> Software, min. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "Software Skia CPU (min. OpenGL 3.0 / Vulkan 1.0 for GPU)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (min. OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements: sign in via Settings -> RetroAchievements",

            ["RaUiConnecting"] = "Connecting to retroachievements.org...",

            ["RaUiRefreshFailed"] = "Profile refresh failed",

            ["RaUiTestingServer"] = "Testing RetroAchievements server...",

            ["RaUiSyncingQueue"] = "Syncing offline queue...",

            ["RaUiSyncedQueueFmt"] = "Synced: {0} | Pending: {1}",

            ["RaUiLibraryGamesHeader"] = "LIBRARY GAMES - CLICK TO INSPECT ACHIEVEMENTS & LEADERBOARDS",

            ["RaUiNoGames"] = "No games in library yet.",

            ["RaUiPendingHash"] = "Pending hash",

            ["RaUiInspectBtn"] = "Inspect ->",

            ["RaUiConnectedFmt"] = "Connected: {0}",

            ["RaUiNotConnected"] = "Not connected (Settings -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "Hardcore: {0} pts  |  Casual: {1} pts  |  Rank: #{2}  |  Queue: {3}",

            ["RaUiPointsZero"] = "Points: 0 pts",

            ["RaUiModeHardcoreLong"] = "Mode: Hardcore (save state load, rewind, cheats, RAM finder, overclock & slowdown disabled)",

            ["RaUiModeCasualLong"] = "Mode: Casual (standard)",

            ["RaUiSignInFirst"] = "Sign in to RetroAchievements first in Settings.",

            ["RaUiLoadingForGameFmt"] = "Loading achievements for {0}...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4} pts) | {5} leaderboards",

            ["RaUiNoSetHashFmt"] = "No official RetroAchievements set found for {0} (hash {1}).",

            ["RaUiSelectedHeader"] = "SELECTED GAME ACHIEVEMENTS & LEADERBOARDS",

            ["RaUiSelectAnyHint"] = "Select any game below or launch it to inspect Hardcore/Casual trophies, missable flags, and leaderboards.",

            ["RaUiNoLeaderboards"] = "No leaderboards available for this game.",

            ["RaUiMissableTag"] = " [MISSABLE]",

            ["RaUiChallengeTag"] = " [CHALLENGE ACTIVE]",

            ["RaBadgeLocked"] = "LOCKED",

            ["RaBadgeHardcore"] = "HARDCORE",

            ["RaBadgeCasual"] = "CASUAL",

            ["RaBannerHardcore"] = "RetroAchievements - Hardcore",

            ["RaBannerCasual"] = "RetroAchievements - Casual",

            ["RaTrophyUnlockedFmt"] = "TROPHY UNLOCKED [{0}] (+{1} pts)",

            ["RaChallengeManyFmt"] = "Challenge Active ({0}): {1}",

            ["RaChallengeSingleFmt"] = "Challenge Active: {0}",

            ["RaLbBannerFmt"] = "Leaderboard: {0}",

            ["RaLbSubmittedFmt"] = "Leaderboard Submitted: {0} ({1})",

            ["RaLbCanceledFmt"] = "Leaderboard Canceled: {0}",

            ["RaSvcLoggedOut"] = "Signed out of RetroAchievements.",

            ["RaSvcCredsReq"] = "Enter RetroAchievements username and password.",

            ["RaSvcConnectedFmt"] = "Connected: {0} | Hardcore: {1} pts | Casual: {2} pts",

            ["RaSvcLoginError"] = "Login failed",

            ["RaSvcInvalidCreds"] = "Invalid credentials",

            ["RaSvcNetErrFmt"] = "RA network error: {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} ms) - {1} | Hardcore: {2} | Casual: {3}",

            ["RaSvcTokenRejectedFmt"] = "Token rejected ({0} ms)",

            ["RaSvcReachableFmt"] = "Server reachable ({0} ms) - Sign in to track trophies",

            ["RaSvcErrFmt"] = "Error: {0}",

            ["RaSvcProfileUpdatedFmt"] = "Profile updated: {0} ({1} pts)",

            ["RaSvcGameFallbackFmt"] = "Game #{0}",

            ["RaSvcInsufficientData"] = "Insufficient data for RetroAchievements session.",

            ["RaSvcHashNotFoundFmt"] = "Game with hash {0} was not found in RetroAchievements.",

            ["RaSvcRecognizedFmt"] = "Game recognized ({0}), waiting for RA server.",

            ["RaSvcCheckErrFmt"] = "RA game check error: {0}",

            ["SgwMissingDownloadUrl"] = "Missing download URL",

            ["SgwHtmlInsteadOfRom"] = "Server returned HTML instead of ROM binary",

            ["SgwExtractingArchive"] = "Extracting archive...",

            ["SgwArchiveNoValidRom"] = "Archive does not contain a valid N64 / 64DD / iQue / Aleck 64 ROM",

            ["SgwStagedVerifyFailed"] = "Staged ROM payload verification failed",

            ["SgwUnsafeDestName"] = "Unsafe destination filename",

            ["SgwMigratingSaves"] = "Migrating saves...",

            ["SgwFinalVerifyFailed"] = "Final ROM verification failed",

            ["SgwInspectFailed"] = "Failed to inspect downloaded ROM",

            ["SgwUnexpectedRespFmt"] = "Unexpected response type: {0}",

            ["SgwDownloadingShort"] = "Downloading...",

            ["StudioTitle"] = "PER-SYSTEM 3D SKIN & OVERLAY STUDIO",

            ["StudioSubtitle"] = "Customize the 3D console skin, bezel frame, buttons and video filter independently for all 4 N64 platforms.",

            ["StudioPickSkinFmt"] = "3D SKIN SELECTION FOR {0}",

            ["StudioSkinDimmingLong"] = "3D skin night dimming (reduces shell & LED brightness)",

            ["StudioOverlayProfileFmt"] = "INDEPENDENT OVERLAY & BUTTON PROFILE FOR {0}",

            ["StudioOverlayLayoutLabel"] = "Overlay layout:",

            ["StudioBtnStyleLabel"] = "Overlay button style:",

            ["StudioOverlayOpacityLabel"] = "Overlay opacity:",

            ["StudioOverlayScaleLabel"] = "Button panel scale:",

            ["StudioShowButtonsChk"] = "Show interactive button panel",

            ["StudioShowShouldersChk"] = "Show platform action buttons (L / R / 64DD / Coin)",

            ["StudioSeparateABChk"] = "Separate A and B buttons (no overlap)",

            ["StudioAbSpacingLabel"] = "A / B button spacing (%):",

            ["StudioOverlayPreviewHdr"] = "OVERLAY PREVIEW",

            ["StudioScreenShaderHdrFmt"] = "SCREEN SIZE, POSITION & RETROARCH SHADER FOR {0}",

            ["StudioPresetInsideSkin"] = "Inside 3D Skin",

            ["StudioPresetMaxAspect"] = "Maximum (Aspect Fit)",

            ["StudioPresetFullscreen"] = "Fullscreen (100%)",

            ["StudioPresetPixelPerfect"] = "Pixel-Perfect",

            ["StudioAutoHideSkinFs"] = "Auto-hide 3D skin in fullscreen",

            ["StudioCustomRectChk"] = "Enable custom screen size and position",

            ["StudioScreenW"] = "Screen width (%):",

            ["StudioScreenH"] = "Screen height (%):",

            ["StudioScreenPosX"] = "Position X (center %):",

            ["StudioScreenPosY"] = "Position Y (center %):",

            ["StudioScreenRotLabel"] = "Screen rotation:",

            ["StudioDeg0"] = "0 degrees",

            ["StudioDeg90"] = "90 degrees",

            ["StudioDeg180"] = "180 degrees",

            ["StudioDeg270"] = "270 degrees",

            ["StudioShaderOffBuiltin"] = "Disabled (Built-in)",

            ["StudioShaderLabel"] = "RetroArch Shader (.slangp):",

            ["StudioResetGeoBtn"] = "Reset Screen Geometry",

            ["SetSearchNotFoundFmt"] = "No results found for '{0}'.",

            ["SetCpuCoresInfoFmt"] = "CPU Cores: {0} | 64-bit OS: {1} | Recommended: {2}",

            ["SetHwAuto"] = "Auto-detect",

            ["SetSkipBios"] = "Skip BIOS intro on launch",

            ["SetRewindBlocked"] = "Enable time rewind (locked in Hardcore)",

            ["SetRewindEnable"] = "Rewind",

            ["SetRunAheadLabel"] = "Input Run-Ahead frames:",

            ["SetRewindBufLabel"] = "Rewind buffer size:",

            ["SetFastForwardLabel"] = "Fast-Forward speed:",
            ["SetRewindSpeedLabel"] = "Rewind speed:",
            ["GamepadP1Label"] = "Player 1",
            ["GamepadP2Label"] = "Player 2",
            ["GamepadSwapPlayers"] = "Swap Player 1 / Player 2",
            ["GamepadConnectedFmt"] = "Connected (Controller #{0})",
            ["GamepadDisconnected"] = "Disconnected",

            ["SetSecBiosFiles"] = "64DD / Aleck 64 BIOS Files",

            ["SetSecVidScale"] = "Internal scale (1x..4x), upscaling & performance",

            ["SetVidInternalScale"] = "Internal resolution:",

            ["SetScale1xLong"] = "1x native (320x240)",

            ["SetScale1xShort"] = "1x Native",

            ["SetUpscalerNearestDesc"] = "Nearest (Sharp pixels)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (Diagonal smoothing)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (Classic pixel-art)",

            ["SetUpscalerMmpxDesc"] = "MMPX Sharp (Crisp edges)",

            ["SetUpscalerLcdDesc"] = "LCD Subpixel HD (Subpixel grid HD)",

            ["SetUpscalerCrtDesc"] = "CRT Scanlines HD (CRT scan HD)",

            ["SetCpuOverclockHardcore"] = "CPU Overclock (Hardcore 100%):",

            ["SetCpuOverclockLabel"] = "CPU frequency (Overclock):",

            ["SetFrameSkipLabel"] = "Frameskip:",

            ["SetFrameSkip0"] = "Off (0)",

            ["SetFrameSkip1"] = "1 frame",

            ["SetFrameSkip2"] = "2 frames",

            ["SetFrameSkip3"] = "3 frames",

            ["SetFrameSkip4"] = "4 frames",

            ["SetSecVidColor"] = "Color Correction & N64 Aspect",

            ["SetColorModesLabel"] = "Color correction mode:",

            ["SetColorOff"] = "Disabled (Raw RGB)",

            ["SetColorCurves"] = "Correct Curves",

            ["SetColorModBal"] = "Modern Balanced",

            ["SetColorModBoost"] = "Modern Boost",

            ["SetColorReduce"] = "Reduce Contrast",

            ["SetColorLow"] = "Low Contrast",

            ["SetColorModAcc"] = "Modern Accurate",

            ["SetVideoFilterLabel"] = "Filter:",

            ["SetAspectModeLabel"] = "Screen aspect scaling:",

            ["SetAspectKeep"] = "Keep aspect ratio",

            ["SetAspectInt"] = "Integer (Pixel-Perfect)",

            ["SetAspectStretch"] = "Stretch to viewport",

            ["SetGhostingCheck"] = "LCD matrix ghosting:",

            ["SetBoot3dCheck"] = "Show STORM 3D BOOT SPLASH on game launch",

            ["SetDownloadingCovers"] = "Downloading missing covers...",

            ["SetCoverCacheClearedFmt"] = "Cover cache cleared ({0} files)",

            ["MpUiStatusFmt"] = "Status: {0}",

            ["MpUiActiveLineFmt"] = "Mode: {0} | Players: {1} | Port: {2} | Ping: {3} ms",

            ["MpUiBannerDesc"] = "Configure 4-player controllers, Rumble / Memory Pak, 64DD disk drive, and Aleck 64 coin slots.",

            ["MpUiLinkModeLabel"] = "Link Mode:",

            ["MpUiRoomNameLabel"] = "Room Name:",

            ["MpUiPortLabel"] = "Port (Data / TCP):",

            ["MpUiConnectingFmt"] = "Connecting: {0}...",

            ["MpUiStartedFmt"] = "Link started: {0}",

            ["MpUiStartHint"] = "Start a game first or verify host IP/port",

            ["MpUiScanningLan"] = "Scanning local network (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "Found {0} LAN room(s)",

            ["MpUiNoRooms"] = "No active LAN rooms found",

            ["MpUiJoinArrow"] = "Join ->",

            ["AudSecDsp"] = "48000 Hz audio DSP, high-pass filter & 6-channel mixer",

            ["AudHpLabel"] = "High-Pass Filter:",

            ["AudHpOff"] = "Disabled",

            ["AudHpAcc"] = "Accurate",

            ["AudHpDc"] = "Remove DC Offset",

            ["AudInterpLabel"] = "Audio interpolation:",

            ["AudInterpNear"] = "Nearest",

            ["AudInterpLin"] = "Linear",

            ["AudInterpHerm"] = "Cubic Hermite (High Quality)",

            ["AudDrcLabel"] = "Dynamic Rate Control (DRC)",

            ["AudMuteLabel"] = "Mute Audio",

            ["AudMasterVolLabel"] = "Master volume:",

            ["AudCh1"] = "Channel 1: Main AI Stream (PCM L/R)",

            ["AudCh2"] = "Channel 2: RSP Voice Synthesis",

            ["AudCh3"] = "Channel 3: Music & Sound Effects",

            ["AudCh4"] = "Channel 4: Ambient & Dynamics",

            ["AudCh5"] = "Channel 5: DMA Sample Buffer",

            ["AudCh6"] = "Channel 6: Reverb & Sub-Bass",

            ["AudUiSoundsLabel"] = "STORM UI tactile sounds",
            ["AudStereoPanoramaTitle"] = "Stereo Panorama",
            ["AudStereoPanoramaOff"] = "Off",
            ["AudStereoPanoramaLevelFmt"] = "Level {0} / 12",
            ["TvCalTitle"] = "TV Calibration",
            ["TvCalDesc"] = "Analog CRT white snow and classic broadcast TV test cards",
            ["TvCalOpenBtn"] = "Open Calibration Viewer",
            ["TvCalBgToggle"] = "Enable as emulator background",
            ["TvCalHudHint"] = "Left/Right - pattern | Enter/Space - toggle HUD | Esc - exit",
            ["TvModeOff"] = "Off",
            ["TvModeWhiteSnow"] = "White Snow",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "EBU Color Bars",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "RCA Indian Head",

            ["SetSecSkins"] = "Per-system 3D skins & overlays",

            ["SetSkinDimLabel"] = "3D skin night dimming",

            ["SetOpenStudioBtn"] = "Open 3D Skin Studio with Live Preview",

            ["SetSecKeyboard"] = "Keyboard bindings (click a key badge to rebind)",

            ["KeyUpLabel"] = "D-Pad: Up",

            ["KeyDownLabel"] = "D-Pad: Down",

            ["KeyLeftLabel"] = "D-Pad: Left",

            ["KeyRightLabel"] = "D-Pad: Right",

            ["KeyALabel"] = "Button A",

            ["KeyBLabel"] = "Button B",

            ["KeyStartLabel"] = "Start Button",

            ["KeySelectLabel"] = "Select Button",

            ["KeyFfLabel"] = "Fast-Forward",

            ["KeyRewindLabel"] = "Rewind",

            ["SetPressKeyWait"] = "Press any key...",

            ["SetSecXinput"] = "XInput gamepad & cartridge sensors",

            ["SetXinputStatusLabel"] = "XInput status:",

            ["SetXinputActive"] = "XInput driver active (connect Xbox / compatible controller)",

            ["SetXinputUnavail"] = "XInput unavailable",

            ["SetXinputRumble"] = "Forward cartridge Rumble to XInput controller",

            ["SetRtcSync"] = "Use PC system clock for cartridge Real-Time Clock (RTC)",

            ["SetTiltXLabel"] = "Tilt X sensor:",

            ["SetGyroZLabel"] = "Gyro Z Axis:",

            ["SetSecRaAccount"] = "RetroAchievements Account (Status & Points)",

            ["SetRaNotLinked"] = "RetroAchievements account not connected",

            ["SetRaRankWord"] = "Rank:",

            ["SetRaLoginDesc"] = "Enter RetroAchievements username & password to sync trophies and points",

            ["SetRaUserLabel"] = "Username:",

            ["SetRaPassLabel"] = "Password (not stored):",

            ["SetRaPassHint"] = "Enter RetroAchievements password",

            ["SetRaBtnSignIn"] = "Sign in to RetroAchievements",

            ["SetRaAuthorizing"] = "Authenticating at retroachievements.org...",

            ["SetRaBtnSignOut"] = "Sign Out",

            ["SetRaHardcoreLong"] = "Hardcore Mode (disables save state load, rewind, cheats, RAM Finder, overclock & slowdown)",

            ["SetRaConfirmTitleMsg"] = "Switching from Casual to Hardcore mid-game will perform a full console reset and disable cheats, state loading, rewind, RAM Finder & overclock.",

            ["SetBtnConfirmRestart"] = "Confirm & Restart",

            ["SetRaRichPres"] = "Rich Presence activity status (always on in Hardcore)",

            ["SetRaEnableChk"] = "Enable RetroAchievements",

            ["SetRaEncoreChk"] = "Encore Mode (re-trigger unlocked trophies)",

            ["SetRaUnofficialChk"] = "Unofficial Achievements",

            ["SetRaNotifPopupsChk"] = "In-Game Unlock Notifications",

            ["SetRaLbEvalChk"] = "Leaderboards Evaluation (always on in Hardcore)",

            ["SetRaLbPopupsChk"] = "Show Leaderboard Popups (OSD)",

            ["SetRaChallengeIndChk"] = "Progress & Challenge Indicators",

            ["SetSecThemes9"] = "Theme",

            ["SetSecAccents13"] = "Accent color",

            ["SetAccentByTheme"] = "Theme default",

            ["SetSecFonts10"] = "Interface Fonts (10 presets)",

            ["SetSecLangUpdater"] = "Interface Language & Auto-Update (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "App language:",

            ["SetAutoCheckUpdatesChk"] = "Automatic update check",

            ["SetBtnCheckUpdatesNow"] = "Check for updates now",

            ["SetSecAboutOpenSource"] = "About and credits",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - 100% free open-source software (MPL-2.0): no ads, paid subscriptions, or telemetry.",

            ["SetGithubSourceBtn"] = "Source Code on GitHub",

            ["AboutCreditsBody"] = "Emulation core & plugins: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\nArtwork & tech: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "Shader & Filter Gallery",

            ["ShaderCatAll"] = "All",

            ["ShaderCatBuiltin"] = "Built-in",

            ["ShaderCatFeatured"] = "Featured",

            ["ShaderCatHandheld"] = "Matrix (LCD)",

            ["ShaderCatCrt"] = "CRT",

            ["ShaderCatPixel"] = "Pixel Art",

            ["ShaderCatUpscale"] = "Upscale",

            ["ShaderCatAnalog"] = "Analog",

            ["ShaderCatCustom"] = "Custom",

            ["ShaderPreviewOriginal"] = "Original",

            ["ShaderPreviewAfter"] = "Preview",

            ["ShaderPreviewSplit"] = "Split",

            ["ShaderPreviewModeAfter"] = "After",

            ["ShaderPreviewModeBefore"] = "Before",

            ["ShaderSearchHint"] = "Search shaders...",

            ["ShaderGalleryEmpty"] = "No matching shaders",

            ["BtnApply"] = "Apply",

            ["UpdateModalMoveToBackground"] = "Move to background",

            ["StatsExportJson"] = "Export JSON",

            ["StatsExportCsv"] = "Export CSV",

            ["StatsExportedFmt"] = "Statistics exported: {0}",

            ["AboutCreditsTitle"] = "Credits & Open-Source Attributions",

            ["AudMuteFfLabel"] = "Mute on fast forward",

            ["CheatValidationEmpty"] = "Enter both a cheat name and a cheat code.",

            ["CmdCycleThemeSub"] = "Switch to the next of the 9 STORM THEMES",

            ["CmdCycleThemeTitle"] = "Cycle theme",

            ["CommonDisabled"] = "Disabled",

            ["CommonEnabled"] = "Enabled",

            ["DropImportSubAll"] = "Supports .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z, and game folders",

            ["HudAudioMuted"] = "Audio muted",

            ["HudAudioUnmuted"] = "Audio unmuted",

            ["HudExitFullscreenBanner"] = "Exit Fullscreen (F11)",

            ["HudFpsOverlayOff"] = "FPS overlay hidden",

            ["HudFpsOverlayOn"] = "FPS overlay shown",

            ["HudShakeBtn"] = "Shake",

            ["HudSlotSelectedFmt"] = "Save slot {0} selected",

            ["HudVolumeFmt"] = "Volume: {0}%",

            ["KeyPowerLabel"] = "Power Button",

            ["SetSkinEnable3d"] = "Show 3D console shell (off by default)",

            ["StudioShowTurboChk"] = "Show on-screen Turbo buttons (TA / TB)",

            ["KeyTurboALabel"] = "Turbo A (autofire)",

            ["KeyTurboBLabel"] = "Turbo B (autofire)",

            ["SetTurboRateLabel"] = "Turbo fire rate:",
            ["SetAnalogDeadzoneLabel"] = "Analog stick deadzone:",

            ["SetXinputXyTurbo"] = "Use gamepad X / Y buttons as Turbo A / Turbo B",

            ["SetRightStickSection"] = "Right Analog Stick Mapping",

            ["SetRsLeft"] = "Right Stick Left:",

            ["SetRsRight"] = "Right Stick Right:",

            ["SetRsUp"] = "Right Stick Up:",

            ["SetRsDown"] = "Right Stick Down:",

            ["RsActNone"] = "Disabled",

            ["BezelSectionTitle"] = "Screen Bezels & Side Art (Auto-Adapting)",

            ["BezelThemeLabel"] = "Bezel style:",

            ["StudioPickBezelFmt"] = "{0} Bezel (Landscape side art / Portrait banners)",

            ["BezelImportPngBtn"] = "Import PNG Bezel...",

            ["BezelDimmingSlider"] = "Bezel brightness:",

            ["BezelStyleNone"] = "None",

            ["BezelStyleHardwareArt"] = "Hardware Art",

            ["BezelStyleCartridge"] = "Cartridge Art",

            ["BezelStyleSuperBorder"] = "Studio Frame",

            ["BezelStyleCyberArcade"] = "Cyber Arcade",

            ["BezelStyleMuseumDark"] = "Museum Dark",

            ["BezelStyleRetroMagazine"] = "Retro 90s",

            ["BezelStyleCustom"] = "Custom PNG Bezel",

            ["StudioImportShaderBtn"] = "Import Shader (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "Command Palette (Ctrl+K)",

            ["MenuTools"] = "Tools",

            ["RomDetailsRaAccountRow"] = "Account:",

            ["RomDetailsRaLoadBtn"] = "Load Achievements",

            ["RomDetailsRaModeRow"] = "Mode:",

            ["RomDetailsRaNoSessionHint"] = "Click \"Load Achievements\" to view the achievement list and progress for this game.",

            ["RomDetailsRaOpenHubBtn"] = "Open Achievements Hub",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} achievements ({2}/{3} points)",

            ["RomDetailsTabAchievements"] = "Achievements",

            ["SetCloseToTrayChk"] = "Minimize to system tray when closing window",

            ["SetResetKeysDefaultBtn"] = "Reset Keys to Default",

            ["SetShowFpsOverlayChk"] = "Show FPS and frame time overlay (F3)",

            ["StatusAudioMuted"] = "Audio muted",

            ["StatusGpuAuto"] = "GPU: Auto",

            ["StatusGpuDeviceLabel"] = "Graphics device",

            ["ThemeSubCyberpunk"] = "Neon Night City: Yellow & Hot Pink",

            ["ThemeSubDark"] = "Slate Cyber & Cyan",

            ["ThemeSubDay"] = "High-Contrast Light & Ocean Blue",

            ["ThemeSubElemental"] = "Matrix Emerald & Forest Cyber",

            ["ThemeSubFantasy"] = "Royal Gold & Deep Midnight Blue",

            ["ThemeSubMidnight"] = "Dark Amethyst & Neon Violet",

            ["ThemeSubNight"] = "Pure Black OLED & Electric Cyan",

            ["ThemeSubStorm"] = "Aurora Plasma & Electric Magenta",

            ["ThemeSubWh40k"] = "Imperial Gothic Gold & Dark Titanium",

            ["UpdateSourceAsk"] = "Ask every time",

            ["ViewToggleLabel"] = "View",

            ["NavNetplay"] = "Peripherals",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "DISCOVERED LAN ROOMS",

            ["SetUpdateMirrorStatusFmt"] = "Current version: {0}. Mirrors: GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "Softcore",

            ["RaMetricHardcore2x"] = "Hardcore (2x pts)",

            ["MpTabSubtitle"] = "4P Controllers, Rumble / Memory Pak, 64DD Disk and Aleck 64 Coins",

            ["SetScale2xLong"] = "2x native (640x480)",

            ["SetScale3xLong"] = "3x native (960x720)",

            ["SetScale4xLong"] = "4x native (1280x960)",

            ["RendererApiInfoFormat"] = "Device API: Vulkan {0} (min 1.1) | OpenGL: {1} (min 3.0)",

            ["RendererOpenGlDesc"] = "Maximum compatibility with older GPUs and legacy drivers (min OpenGL 3.0)",

            ["RendererVulkanDesc"] = "Default high-speed low-overhead GPU pipeline with automatic OpenGL fallback (min Vulkan 1.0)",

            ["OptLiteDesc"] = "Minimal RAM & CPU load: disables heavy shaders, FSR 3, and frame generation for old PCs",

            ["OptBalancedDesc"] = "Optimal balance of 60 FPS speed, rewind buffer (16 MB), and clean LCD visuals",

            ["OptPerformanceDesc"] = "Maximum throughput with 1-frame Run-Ahead and full GPU upscaling on modern PCs",

            ["OptAccuracyDesc"] = "Hermite audio interpolation and expanded 24 MB rewind buffer for maximum fidelity",

            ["StormCompilerModeBalancedDesc"] = "Balanced VR4300/RDP execution with smooth frame pacing and zero artifacts",

            ["StormCompilerModePerformanceDesc"] = "Fast RDP/RSP pipeline + geometry optimization for maximum framerate on any device",

            ["StormCompilerModeMaximumDesc"] = "Full STORM COMPILER pipeline: FastMem + SIMD SSE2/NEON + XOR dirty-row & idle optimization",

            ["StormCompilerModeAuto"] = "Auto (Adaptive)",

            ["StormCompilerModeAutoDesc"] = "Automatically selects the optimal STORM COMPILER profile for this PC and game",

            ["StormCompilerModeCompatibility"] = "Compatibility (Safe)",

            ["StormCompilerModeCompatibilityDesc"] = "Safe scalar execution without idle-loop skipping",

            ["StormCompilerModeUltra"] = "Ultra (STORM COMPILER Max)",

            ["StormCompilerModeUltraDesc"] = "Maximum STORM COMPILER pipeline: FastMem + SIMD SSE2 + XOR optimization",

            ["FilterNearestDesc"] = "Raw unsmoothed pixel grid without interpolation",

            ["FilterBilinearDesc"] = "Smooth hardware linear texture filtering",

            ["FilterLcdGridDesc"] = "Classic dot-matrix and pixel grid overlay",

            ["FilterRgbSubpixelDesc"] = "Authentic RGB subpixel triad layout of backlit color LCDs",

            ["FilterXbrzLiteDesc"] = "Lightweight diagonal edge-smoothing shader for pixel art",

            ["FilterCrtScanlinesDesc"] = "Retro CRT horizontal scanline mask and phosphor glow",

            ["FilterSharpBilinearDesc"] = "Crisp integer-aware bilinear scaling with minimal blur",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (12-tap EASU + RCAS sharpening)",

            ["FilterFsr3Desc"] = "AMD FSR 3 temporal accumulation with YCoCg variance clipping and RCAS",

            ["FsrQuality0Desc"] = "Full 100% native resolution temporal anti-aliasing with zero downscale",

            ["FsrQuality1Desc"] = "80% internal scale (1.25x) - recommended crisp fidelity with smooth performance",

            ["FsrQuality2Desc"] = "67% internal scale (1.50x) with high visual sharpness and balanced GPU load",

            ["FsrQuality3Desc"] = "59% internal scale (1.70x) balancing sharpness and frame pacing",

            ["FsrQuality4Desc"] = "50% internal scale (2.00x) for higher FPS on mid-range GPUs",

            ["FsrQuality5Desc"] = "33% internal scale (3.00x) for maximum framerate on low-end GPUs",

            ["Depth3dMode0Desc"] = "Standard 2D image output without depth parallax",

            ["Depth3dMode1Desc"] = "Dynamic parallax separation of foreground and background layers",

            ["Depth3dMode2Desc"] = "Red/cyan stereoscopic 3D separation for classic 3D glasses",

            ["Depth3dMode3Desc"] = "Half side-by-side stereo pair for XR/VR headsets and AR glasses",

            ["SetAspectKeepDesc"] = "Preserves original console screen aspect ratio without distortion",

            ["SetAspectIntDesc"] = "Strict integer pixel scaling (1x, 2x, 3x...) for zero shimmer and razor-sharp pixels",

            ["SetAspectStretchDesc"] = "Stretches the game image to fill the entire display viewport",

            ["FilterRusTranslations"] = "Translated",

            ["AboutDiagnosticsCopyBtn"] = "Copy GPU & System Diagnostics",

            ["AboutDiagnosticsCopied"] = "Diagnostics copied to clipboard",

            ["SetShowTouchTitle"] = "On-screen touch controls",

            ["SetHideTouchGamepadTitle"] = "Hide touch controls when gamepad is connected",

            ["SetFfModeLabel"] = "Fast-forward mode",

            ["FfModeToggle"] = "Toggle (Press once on/off)",

            ["FfModeHold"] = "Hold (Accelerate while pressed)",

            ["KeyOpenMenu"] = "Open Pause Menu",

            ["KeyHoldFastForward"] = "Fast Forward (Hold)",

            ["KeyToggleTouch"] = "Toggle Touch Controls",

            ["KeyLockScreenView"] = "Toggle Screen View Lock",

            ["SetScreenViewLock"] = "Lock Screen View",

            ["StatsTabOverview"] = "Overview",

            ["StatsTabAnalytics"] = "Analytics",

            ["StatsTabByGame"] = "By Game",

            ["StatsSummaryFmt"] = "Games: {0} | Played: {1} | Favorites: {2} | Total Play Time: {3}h {4}m",

            ["StatsPlatformRowFmt"] = "{0}: {1} games ({2} min)",

            ["NavStats"] = "Statistics",

            ["FilterRecentPlayed"] = "Recently Played",

            ["FilterUnplayed"] = "Unplayed",

            ["FilterHasSaves"] = "Has Saves",

            ["UpdateHideBackground"] = "Hide to background",

            ["StatsExportDoneFmt"] = "Stats exported: {0}",

            ["StatsTotalGames"] = "Total Games",

            ["StatsTotalTime"] = "Last Played",

            ["StatsTotalLaunches"] = "Launches",

            ["StatsFavorites"] = "Favorites",

            ["StatsMostPlayed"] = "Most Played Game",

            ["ShaderPreviewBefore"] = "BEFORE (Raw)",

            ["ShaderApplyBtn"] = "Apply Shader",

            ["SetBiosFds"] = "64DD IPL BIOS (IPL.n64):",

            ["SetNesPalLabel"] = "Nintendo 64 Color Profile:",

            ["SetNesRegionLabel"] = "N64 Region & Timing:",

            ["RegionAuto"] = "Auto-detect",

            ["SetRemoveSpriteLimit"] = "Remove 8-sprite per scanline limit (reduce flicker)",

            ["SetOverscanCrop"] = "Crop Overscan edges",

            ["SetShowTranslateBtnChk"] = "Show Screen Translate button (hidden by default)",

            ["HudFdsFlipBtn"] = "Flip Disk",

            ["HudFdsFlipDone"] = "64DD disk side toggled",

            ["HudFdsEjectBtn"] = "Eject / Insert",

            ["HudFdsEjectDone"] = "64DD disk eject/insert toggled",

            ["HudInsertCoinBtn"] = "Insert Coin",

            ["HudInsertCoinDone"] = "Coin inserted",

            ["HudTranslateBtn"] = "Translate",

            ["HudTranslateReady"] = "Screen translate ready",

            ["KeyMicLabel"] = "Voice Recognition Unit (VRU)",

            ["MpFourScoreLabel"] = "Four Score (4-Player):",

            ["MpFourScoreAuto"] = "Auto",

            ["MpFourScoreOn"] = "Enabled (4 Players)",

            ["MpFourScoreOff"] = "Disabled (2 Players)",

            ["MpZapperLabel"] = "Port 1 Controller Pak:",

            ["MpZapperAuto"] = "Auto-detect",

            ["MpZapperPort2"] = "Rumble Pak",

            ["MpZapperOff"] = "Disabled",

            ["MpFdsAutoInsert"] = "Auto-attach 64DD disk on boot",

            ["MpStatusStandard"] = "Standard Controllers (2 Players)",

            ["MpStatusFourScore"] = "Four Score Active (4 Players)",

            ["MpStatusZapper"] = "Rumble Pak Active",

            ["SetSkinNesLabel"] = "Nintendo 64 3D skin:",

            ["SetSkinFamicomLabel"] = "Nintendo 64DD 3D skin:",

            ["SetSkinFdsLabel"] = "iQue Player 3D skin:",

            ["SetSkinDendyLabel"] = "Seta Aleck 64 3D skin:",

            ["SetSkinVsLabel"] = "Seta Aleck 64 3D skin:",

            ["SetSkinPc10Label"] = "Aleck 64 3D skin:",

            ["SetSkinNmLabel"] = "iQue Player 3D skin:",

            ["StormCompilerModeLowLatency"] = "Low-Latency (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "Minimal input lag using predictive run-ahead and fast RDP sync",

            ["Np4HubTitle"] = "4-Mode Multiplayer",

            ["Np4ModeLocal"] = "Local",

            ["Np4ModeLan"] = "LAN",

            ["Np4ModeInternet"] = "Internet (SGW)",

            ["Np4ModeLocalNet"] = "Local over Net",

            ["Np4LocalDesc"] = "Play on one device with P1/P2+ controllers and local peripherals.",

            ["Np4LanDesc"] = "Host or join a room on local Wi-Fi / Ethernet via UDP scan or IP:Port.",

            ["Np4InternetDesc"] = "Create or join a 6-char room code via the SGW relay.",

            ["Np4LocalNetDesc"] = "Tunnel local link packets over the Internet using an SGW room code.",

            ["Np4RoomCodeLabel"] = "Room Code",

            ["Np4RoomNameLabel"] = "Room Name",

            ["Np4PlayerNameLabel"] = "Player Name",

            ["Np4HostIpLabel"] = "Host IP",

            ["Np4PortLabel"] = "Port",

            ["Np4BtnStartLocal"] = "Enable Local Co-Op",

            ["Np4BtnHostLan"] = "Host LAN",

            ["Np4BtnJoinLan"] = "Join IP",

            ["Np4BtnScanLan"] = "Scan LAN",

            ["Np4BtnCreateRoom"] = "Create Room",

            ["Np4BtnJoinRoom"] = "Join Code",

            ["Np4BtnListRooms"] = "Refresh Rooms",

            ["Np4BtnDisconnect"] = "Disconnect",

            ["Np4StatusIdle"] = "Not connected",

            ["Np4StatusActiveFmt"] = "Active: P{0} ({1}P, {2} ms)",

            ["Np4RoomsEmpty"] = "No active rooms found.",

            ["Np4LanRoomsHeader"] = "Discovered LAN Rooms",

            ["Np4SgwRoomsHeader"] = "SGW Internet Rooms",

            ["Np4RoomCreatedFmt"] = "Room created: {0}",

            ["Np4RoomJoinedFmt"] = "Joined room {0} (P{1})",

            ["Np4ErrorFmt"] = "Relay error: {0}",

            ["Np4PacketsFmt"] = "TX {0} / RX {1}",

            ["Np4LocalStarted"] = "Local multiplayer active",

            ["SetSkinActiveLabel"] = "3D Console Skin:",

            ["SetN64RegionLabel"] = "N64 Video Region:",

            ["SetN64RdpLabel"] = "STORM CORE Graphics Mode:",

            ["SetN64CpuLabel"] = "CPU Core Mode:",

            ["SetN64ExpPak"] = "RDRAM Memory (Expansion Pak):",

            ["SetN64RspLabel"] = "RSP Audio Plugin:",

            ["SetN64Ram4Mb"] = "4 MB (Standard)",

            ["SetN64Ram8Mb"] = "8 MB (Expansion Pak)",

            ["SetN64FbEmulation"] = "Framebuffer Emulation",

            ["SetN64CopyColorLabel"] = "Copy Color to RDRAM:",

            ["SetN64CopyColorOff"] = "Off",

            ["SetN64CopyColorSync"] = "Sync",

            ["SetN64CopyColorAsync"] = "Async",

            ["SetN64HwLighting"] = "Hardware Lighting",

            ["SetN64NativeResLabel"] = "Native Res Factor:",

            ["SetN64NativeResOff"] = "Off",

            ["SetN64CountPerOpLabel"] = "CountPerOp:",

            ["LeftHandedMode"] = "Left-Handed Mode",

            ["SetBios64ddIpl"] = "64DD IPL BIOS (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "Aleck 64 BIOS (aleck64.zip):",

            ["HudDdFlipBtn"] = "Flip 64DD Side",

            ["HudDdFlipDone"] = "64DD disk side flipped",

            ["HudDdEjectBtn"] = "Eject / Insert 64DD",

            ["HudDdEjectDone"] = "64DD disk toggled",

            ["SetDreamRegionLabel"] = "Dreamcast Region:",

            ["SetDreamCable"] = "Video Cable Mode:",

            ["SetDreamWidescreen"] = "16:9 Widescreen Hack",

            ["SetDreamPerPixel"] = "Per-Pixel Alpha Sorting",

            ["SetDreamVmuPip"] = "Show Live VMU LCD Overlay",

            ["SetBiosDcDir"] = "Dreamcast BIOS Folder:",

            ["SetBiosVmu"] = "VMU BIOS (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "Swap Next Disc",

            ["HudDiscNextDone"] = "Swapped to next disc",

            ["SettingsWindowTitle"] = "Settings",
            ["SettingsRestoreDefaultsBtn"] = "Restore Defaults",
            ["ActionOk"] = "OK",
            ["RestoreDefaultsConfirmMsg"] = "Settings restored to defaults",
            ["ViewModeGrid"] = "Grid",
            ["ViewModeList"] = "List",
            ["PlatformAllOption"] = "All Platforms",
            ["SortByTitle"] = "By Title",
            ["SortByRecent"] = "Recently Played",
            ["SortByMostPlayed"] = "Most Played",
            ["SortBySize"] = "By Size",
            ["StatusBarCustomize"] = "Status Bar Telemetry",
            ["StatusBarShowSpeed"] = "Speed (%)",
            ["StatusBarShowFps"] = "Frame Rate (FPS)",
            ["StatusBarShowFrametime"] = "Frame Time (ms)",
            ["StatusBarShowRam"] = "Memory (MB)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} ms",
            ["StatusBarRamFmt"] = "{0} MB",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (Performance)",
            ["SetN64RdpAccurate"] = "STORM CORE (Cycle-Accurate)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (Fast)",
            ["SetN64RspLle"] = "LLE (Cycle-Accurate)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "Cached Interpreter",
            ["SetCpuPureInterp"] = "Pure Interpreter",
            ["PakPortFmt"] = "Controller Pak (Port {0}):",
            ["PakNone"] = "None",
            ["PakMemPak"] = "Memory Pak",
            ["PakRumble"] = "Rumble Pak",
            ["PakTransfer"] = "Transfer Pak",
            ["SkinN64Charcoal"] = "N64 Charcoal Grey",
            ["SkinN64FuntasticGrape"] = "Funtastic Grape Purple",
            ["SkinN64FuntasticIce"] = "Funtastic Ice Blue",
            ["SkinN64FuntasticJungle"] = "Funtastic Jungle Green",
            ["SkinN64FuntasticFire"] = "Funtastic Fire Orange",
            ["SkinN64FuntasticWatermelon"] = "Funtastic Watermelon Red",
            ["SkinN64FuntasticSmoke"] = "Funtastic Smoke Black",
            ["SkinN64PikachuBlue"] = "Pikachu N64 Blue",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD Charcoal Drive",
            ["SkinN64DdRandnetBlue"] = "64DD Randnet Blue",
            ["SkinN64DdDevAmber"] = "64DD Development Amber",
            ["SkinN64DdFzeroRed"] = "64DD F-Zero Crimson",
            ["SkinN64DdMarioArtist"] = "64DD Mario Artist Studio",
            ["SkinN64DdBrushedTitanium"] = "64DD Brushed Titanium",
            ["SkinN64DdGoldEdition"] = "64DD Championship Gold",
            ["SkinN64DdTransparentCrystal"] = "64DD Transparent Crystal",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue Classic Slate",
            ["SkinIqueGlacierWhite"] = "iQue Glacier White",
            ["SkinIqueJadeEmerald"] = "iQue Jade Emerald",
            ["SkinIqueCrimsonDragon"] = "iQue Crimson Dragon",
            ["SkinIqueCobaltBlue"] = "iQue Cobalt Blue",
            ["SkinIqueCarbonPro"] = "iQue Carbon Pro",
            ["SkinIqueGoldEdition"] = "iQue Golden Edition",
            ["SkinIqueTransparentCrystal"] = "iQue Transparent Crystal",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 Arcade Red",
            ["SkinAleck64CyberNavy"] = "Aleck 64 Cyber Navy",
            ["SkinAleck64NeoSteel"] = "Aleck 64 Neo Steel",
            ["SkinAleck64AmberCrt"] = "Aleck 64 Amber CRT",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 Emerald Cabinet",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 Midnight Black",
            ["SkinAleck64GoldEdition"] = "Aleck 64 Gold Edition",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 Crystal Cabinet",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "CLOUD",
            ["BtnDelete"] = "Delete",
            ["ConfirmDeleteTitle"] = "Delete game from disk?",
            ["ConfirmDeleteMsgFmt"] = "File \"{1}\" ({0}) will be permanently deleted from disk. Your save files will remain untouched.",
            ["CtxDeleteGame"] = "Delete Game...",
            ["CtxOpenFolder"] = "Open Containing Folder",
            ["ErrDeleteCloudBlocked"] = "Cloud games from STORM GAMES WORLD cannot be deleted from disk.",
            ["OptSgwDirectPlay"] = "Direct launch games from STORM GAMES WORLD catalog (without manual download)",
            ["SgwStreamLaunchingTitle"] = "Loading game from STORM GAMES WORLD...",
            ["ToastGameDeletedFmt"] = "Game deleted from disk: {0}",
            ["RemovableDrivesLabel"] = "Removable drives (USB / microSD):",
        },

        ["de"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "Gamepad-Hotkeys (XInput)",
            ["KeySlotPrevLabel"] = "Vorheriger Slot",
            ["KeySlotNextLabel"] = "Naechster Slot",
            ["KeyVolUpLabel"] = "Lauter",
            ["KeyVolDownLabel"] = "Leiser",
            ["SetPressGamepadWait"] = "Taste/Stick druecken...",
            ["SetResetGamepadHotkeysBtn"] = "Gamepad-Hotkeys zuruecksetzen",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Emulator für Nintendo 64, Nintendo 64DD, Nintendo iQue Player und Seta Aleck 64",

            ["MenuFile"] = "Datei",

            ["MenuEmulation"] = "Emulation",

            ["MenuSkins"] = "Skins und Overlays",

            ["MenuSettings"] = "Einstellungen",

            ["MenuHelp"] = "Hilfe",

            ["MenuOpenRom"] = "Spiel-ROM öffnen...",

            ["MenuScanFolder"] = "Spieleordner hinzufügen...",

            ["MenuRescanLibrary"] = "Bibliothek neu scannen",

            ["MenuExit"] = "Beenden",

            ["MenuResume"] = "Fortsetzen",

            ["MenuPause"] = "Pausieren",

            ["MenuReset"] = "Konsole neu starten",

            ["MenuQuickSave"] = "Schnellspeichern",

            ["MenuQuickLoad"] = "Schnellladen",

            ["MenuCheckUpdates"] = "Nach Updates suchen...",

            ["MenuAbout"] = "Über STORM N64",

            ["LaunchGame"] = "Spiel starten",

            ["ActionClose"] = "Schließen",

            ["ActionCancel"] = "Abbrechen",

            ["TrayReady"] = "Bereit",

            ["TrayOpenWindow"] = "Hauptfenster öffnen",

            ["TrayContinue"] = "Spiel fortsetzen",

            ["TrayPause"] = "Emulation pausieren",

            ["TraySettings"] = "Einstellungen",

            ["TrayExit"] = "Beenden",

            ["SettingsSavedMsg"] = "Konfiguration gespeichert",

            ["SearchLibraryPlaceholder"] = "Spiele in Bibliothek suchen...",

            ["SearchSettingsPlaceholder"] = "Einstellungen durchsuchen...",

            ["SaveSettingsBtn"] = "Einstellungen speichern",

            ["TabCoreOpt"] = "System",

            ["TabVideo"] = "Grafik",

            ["TabCoversBadges"] = "Bibliothek & Cover",

            ["TabMultiplayer"] = "Zubehor (4P / Rumble Pak / 64DD)",

            ["TabAudio"] = "Audio",

            ["TabSkins"] = "3D-Skins & Overlays",

            ["TabInput"] = "Steuerung",

            ["TabRA"] = "RetroAchievements",

            ["TabThemes"] = "Allgemein",

            ["SecCoversTitle"] = "Cover-Quellen (Standard: Aus)",

            ["SecBadgesTitle"] = "Karten-Badges",

            ["OptLibretroCovers"] = "Libretro BoxArt-Cover anzeigen (N64 / 64DD)",

            ["OptRaCovers"] = "RetroAchievements-Abzeichen (per ROM-Hash)",

            ["OptPlatformBadge"] = "Plattform-Abzeichen anzeigen (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "Regions-Badge anzeigen (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "Hardware-Badges anzeigen (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "RetroAchievements-Trophäen-Badge anzeigen",

            ["BtnClearCoverCache"] = "Cover-Cache leeren",

            ["BtnFetchCoversNow"] = "Fehlende Cover jetzt laden",

            ["OptProfileTitle"] = "Leistungsmodus",

            ["OptLite"] = "Lite (Alte PCs / Energiesparen)",

            ["OptBalanced"] = "Ausgewogen (Empfohlen)",

            ["OptPerformance"] = "Leistung (Moderne PCs)",

            ["OptAccuracy"] = "Hohe Genauigkeit (Zyklusgenau)",

            ["MpSectionTitle"] = "N64-Zubehor & Koop: 4P Controllers, Rumble Pak & 64DD",

            ["MpDisconnected"] = "Getrennt",

            ["MpModeLoopback"] = "Lokaler Loopback-Link",

            ["MpBtnConnect"] = "Starten / Verbinden",

            ["MpBtnDisconnect"] = "Trennen",

            ["MpBtnScanLan"] = "LAN / WLAN-Räume suchen",

            ["RaCenterTitle"] = "RETROACHIEVEMENTS-ZENTRALE",

            ["RaTestConn"] = "Verbindung testen",

            ["RaRefreshProfile"] = "Profil & Punkte aktualisieren",

            ["RaSyncQueue"] = "Offline-Warteschlange synchronisieren",

            ["RaAccountSettings"] = "Konto & Anmeldung",

            ["RaOpenWeb"] = "Auf RetroAchievements.org öffnen",

            ["RaFilterAll"] = "Alle",

            ["RaFilterUnlocked"] = "Freigeschaltet",

            ["RaFilterLocked"] = "Gesperrt",

            ["RaFilterMissable"] = "Verpassbar",

            ["RaFilterLeaderboards"] = "Bestenlisten",

            ["PauseBadge"] = "PAUSIERT",

            ["PauseTabSlots"] = "Spielstände (10)",

            ["PauseTabSkins"] = "3D-Skins & Overlays",

            ["PauseTabVideo"] = "Grafik & Leistung",

            ["PauseTabAudio"] = "Audio-Mixer",

            ["PauseTabLink"] = "Netzwerk / Link",

            ["PauseTabSensors"] = "Sensoren & Kern",

            ["PauseTabRam"] = "RAM-Suche",

            ["PauseExitLib"] = "Zur Bibliothek",

            ["UpdateCheckingTitle"] = "Suche nach Updates...",

            ["UpdateCheckingSubtitle"] = "Frage GitHub Releases API (ReiKatari/STORM_N64) und STORM GAMES WORLD ab...",

            ["UpdateAvailableTitle"] = "Update verfügbar",

            ["UpdateCurrentLabel"] = "Aktuell",

            ["UpdateNewLabel"] = "Neu",

            ["UpdateWhatsNewLabel"] = "Was ist neu:",

            ["UpdateNowBtn"] = "Jetzt aktualisieren",

            ["UpdateRemindLaterBtn"] = "Später erinnern",

            ["UpdateSkipVersionBtn"] = "Version überspringen",

            ["UpdateOpenPageBtn"] = "Release-Seite öffnen",

            ["UpdatePreparing"] = "Download wird vorbereitet...",

            ["UpdateUpToDateTitle"] = "Aktuelle Version",

            ["UpdateUpToDateMsg"] = "Sie verwenden bereits die neueste Version STORM N64 {0} (Quelle: {1}).",

            ["UpdateErrorTitle"] = "Update-Prüfung fehlgeschlagen",

            ["UpdateErrorDefault"] = "Update-Informationen konnten nicht abgerufen werden.",

            ["UpdateErrorDownload"] = "Update-Datei konnte nicht heruntergeladen oder geprüft werden.",

            ["UpdateRetryBtn"] = "Wiederholen",

            ["UpdateOkBtn"] = "OK",

            ["UpdateSizeMbFmt"] = "{0:F1} MB",

            ["UpdateSpeedMbFmt"] = "{0:F1} MB/s",

            ["RomFoldersTitle"] = "ROM-Ordner (Spielebibliothek)",

            ["RomFoldersDesc"] = "Der integrierte roms-Ordner und Standardverzeichnisse werden ebenfalls automatisch gescannt.",

            ["BtnAddFolder"] = "ROM-Ordner",

            ["BtnRemoveFolder"] = "Entfernen",

            ["RomFoldersEmpty"] = "Noch keine eigenen ROM-Ordner hinzugefügt.",

            ["BtnBrowse"] = "Durchsuchen",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "FSR-Qualitätsvorlage:",

            ["FsrQuality0"] = "Natives AA (100%)",

            ["FsrQuality1"] = "Super-Qualität (80%)",

            ["FsrQuality2"] = "Qualität (67%)",

            ["FsrQuality3"] = "Ausgewogen (59%)",

            ["FsrQuality4"] = "Leistung (50%)",

            ["FsrQuality5"] = "Ultra-Leistung (33%)",

            ["FsrSharpnessLabel"] = "FSR RCAS-Schärfe:",

            ["Depth3dSection"] = "3D-Tiefe, Effekte und Farbe",

            ["Depth3dModeLabel"] = "3D-Tiefenmodus:",

            ["Depth3dMode0"] = "Aus",

            ["Depth3dMode1"] = "3D-Parallaxe (Fenstertiefe)",

            ["Depth3dMode2"] = "Stereoskopisches 3D-Anaglyph (Rot / Cyan)",

            ["Depth3dMode3"] = "Stereoskopisches 3D Side-by-Side (XR / VR)",

            ["Depth3dStrengthLabel"] = "Intensität der 3D-Tiefe:",

            ["FrameGenToggle"] = "Frame-Generierung (60 -> 120 FPS)",

            ["FrameGenNote"] = "Optionale Zwischenbild-Interpolation für 120-Hz-Displays (+~16.7 ms Eingabeverzögerung). Mit RetroAchievements Hardcore kompatibel.",

            ["GpuRendererLabel"] = "Renderer:",

            ["GpuMinReqLabel"] = "Minimum: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "Katalog",

            ["NavLibrary"] = "Bibliothek",

            ["NavFavorites"] = "Favoriten",

            ["NavRecent"] = "Zuletzt",

            ["NavSkins"] = "3D-Skins",

            ["NavAchievements"] = "Erfolge",

            ["NavSettings"] = "Einstellungen",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "Offizieller Spiele- und Ubersetzungskatalog fur Nintendo 64 / 64DD / iQue / Aleck 64",

            ["CatalogSearchPlaceholder"] = "Spiele und Übersetzungen im Katalog suchen...",

            ["CatalogRefreshBtn"] = "Aktualisieren",

            ["CatalogFolderLabel"] = "Download-Ordner:",

            ["CatalogRegionAll"] = "Alle Regionen",
            ["CatalogSourceInstalled"] = "Installiert",
            ["CatalogSourceOtherTeams"] = "Andere Teams",
            ["HudRewindSpeedFmt"] = "Zurückspulen ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "RÜCKLAUF",
            ["HudFfSpeedTitle"] = "TEMPO",
            ["HudFfMaxLabel"] = "MAX",
            ["HudRewindEmpty"] = "Keine Frames zum Zurückspulen",
            ["CatalogFilterAll"] = "Alle",

            ["CatalogFilterTranslations"] = "Übersetzungen",

            ["CatalogFilterUpdatesFmt"] = "Aktualisierungen ({0})",

            ["CatalogDownloadBtn"] = "Herunterladen",

            ["CatalogUpdateFmt"] = "Aktualisieren ({0} -> {1})",

            ["CatalogUpdateBtn"] = "Aktualisieren",

            ["CatalogTranslateBtn"] = "Übersetzung laden (RUS)",

            ["CatalogInstalledBadge"] = "Installiert",

            ["CatalogUpdateTooltip"] = "Alle Spielstände (.sav), Speicherstände, .raprog, Cheats und Favoriten werden automatisch übertragen und die alte Datei entfernt.",

            ["CatalogCancelBtn"] = "Abbrechen",

            ["CatalogEmptyMsg"] = "Keine Spiele gefunden. Aktualisieren oder Filter ändern.",

            ["CatalogLoadingMsg"] = "Lade STORM GAMES WORLD Katalog...",

            ["CatalogDownloadingFmt"] = "Lade herunter: {0}",

            ["CatalogDoneMsgFmt"] = "Fertig: {0}",

            ["BtnUpdateFromSgw"] = "Von STORM GAMES WORLD aktualisieren",

            ["BadgeUpdatePrefix"] = "AKT",

            ["UpdateSourceLabel"] = "Download-Quelle",

            ["DefaultUpdateSourceSetting"] = "Standard-Update-Quelle:",

            ["AutoCheckGameUpdatesSetting"] = "Hintergrundprüfung auf Spiel- und Übersetzungsupdates (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "Spielstände (.sav), Speicherstände, Cheats und Favoriten werden automatisch übertragen.",

            ["CatalogMetaTitle"] = "Spieltitel:",

            ["CatalogMetaRegion"] = "Region:",

            ["CatalogMetaVersion"] = "Version:",

            ["CatalogMetaCodeName"] = "Codename:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "Übersetzer:",

            ["CatalogMetaTranslationVersion"] = "Übersetzungsversion:",

            ["CatalogMetaSize"] = "Dateigröße:",

            ["CatalogNotesShow"] = "Übersetzungshinweise anzeigen",

            ["CatalogNotesHide"] = "Übersetzungshinweise ausblenden",

            ["CatalogHttp404Error"] = "Datei auf dem Server fehlt oder ist vorübergehend nicht verfügbar (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "{0} Spiel-Updates auf STORM GAMES WORLD verfügbar",

            ["CatalogBannerOpenUpdates"] = "Ansehen",

            ["CatalogReasonRusAvailable"] = "Russische Übersetzung verfügbar",

            ["CatalogReasonTransUpdate"] = "Übersetzungs-Update verfügbar",

            ["CatalogReasonNewVersion"] = "Neuere ROM-Version verfügbar",

            ["CatalogTransTypeTextAndTextures"] = "Text & Texturen",

            ["CatalogTransTypeTextOnly"] = "Nur Text",

            ["CatalogTransTypeTextAndVoice"] = "Text & Sprachausgabe",

            ["CatalogTransTypeFull"] = "Vollständige Übersetzung",

            ["CatalogTransTypeVoice"] = "Sprachausgabe",

            ["CatalogTransTypeSubtitles"] = "Untertitel",

            ["FsrInterlockLiteBanner"] = "Lite-Profil (Alte PCs) aktiv - AMD FSR 3 und Frame-Generierung (60 -> 120 FPS) sind gesperrt",

            ["FsrInterlockSwitchBalancedBtn"] = "Zu Ausgewogen wechseln",

            ["FsrInterlockShaderBanner"] = "Benutzerdefinierter Shader aktiv (.slangp: {0}) - integriertes AMD FSR ist deaktiviert",

            ["FsrInterlockResetShaderBtn"] = "Shader zurücksetzen (.slangp)",

            ["FsrInterlockActiveFsr1"] = "Aktiv: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "Aktiv: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "Frame-Generierung 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "Wählen Sie den Filter AMD FSR 1 oder AMD FSR 3, um Schärfe und Presets einzustellen",

            ["FsrInterlockRequiresFsrHint"] = "Nur verfügbar, wenn AMD FSR 1 oder AMD FSR 3 ausgewählt ist",

            ["FsrInterlockControlsShaderDisabled"] = "Deaktiviert: benutzerdefinierter .slangp-Shader ist aktiv",

            ["FsrInterlockFrameGenLockReason"] = "Im Lite-Profil (Alte PCs) gesperrt. Zu Ausgewogen wechseln, um 60 -> 120 FPS zu aktivieren.",

            ["FsrInterlockFsr3LockHint"] = "AMD FSR 3 ist im Lite-Profil (Alte PCs) gesperrt (Bilinear oder AMD FSR 1 verwenden).",

            ["FsrInterlockFsr3RejectedMsg"] = "AMD FSR 3 ist im Lite-Profil (Alte PCs) nicht verfügbar - auf Bilinear zurückgesetzt.",

            ["FsrInterlockLockedTag"] = "Gesperrt",

            ["ModFilterAll"] = "Alle Mods",

            ["SystemLcdFilterLabel"] = "System-LCD-Filter:",

            ["UpscalingAlgorithmLabel"] = "Upscaling-Algorithmus:",

            ["FilterNearest"] = "Keine (Nearest)",

            ["FilterBilinear"] = "Linear",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "LCD-Subpixel",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "Scanlines",

            ["FilterSharpBilinear"] = "Scharf-Bilinear",

            ["UnitMb"] = "MB",

            ["UnitKb"] = "KB",

            ["UnitBytes"] = "Bytes",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "Frames",

            ["UnitPts"] = "Punkte",

            ["CommonError"] = "Fehler",

            ["SizeMbFmt"] = "{0:0.1} MB",

            ["SizeKbFmt"] = "{0:0} KB",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} MB",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "Bereit",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "Einheitlicher STORM N64-Kern bereit",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "Konfiguration gespeichert",

            ["UiSelectOrDropRom"] = "Wählen Sie ein Spiel aus oder ziehen Sie eine ROM-Datei in das Fenster",

            ["UiLaunchFailedFmt"] = "Start fehlgeschlagen: {0}",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3} Pkt.)",

            ["UiUnsupportedFileFmt"] = "Nicht unterstützte oder beschädigte Datei: {0}",

            ["MainCoresVersionFmt"] = "Einheitlicher STORM N64-Kern | storm_n64_core Version: {0}",

            ["AboutOpenSourceDesc"] = "100% kostenlose Open-Source-Software (MPL-2.0): keine Werbung, Abos oder Telemetrie.",

            ["PrivacyPolicyLink"] = "Datenschutzerklärung",

            ["ThirdPartyLicensesLink"] = "Lizenzen von Drittanbietern",

            ["DialogRomFilterName"] = "Nintendo 64 / 64DD / iQue / Aleck 64 ROMs",

            ["BentoHardwareHeader"] = "AKTIVE KERNE & 3D-SKINS",

            ["BentoCoreNotLoaded"] = "Kern nicht geladen",

            ["BentoCoresPrefix"] = "Kerne:",

            ["SetSecStormCoreCompiler"] = "STORM CORE & STORM COMPILER",

            ["SetEnableStormCompiler"] = "STORM COMPILER aktivieren (VR4300/RDP-Beschleunigung + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "STORM COMPILER-Modus:",

            ["StormCompilerModeBalanced"] = "Ausgewogen",

            ["StormCompilerModePerformance"] = "Leistung",

            ["StormCompilerModeMaximum"] = "Maximum (Empf.)",

            ["StormCompilerOffLabel"] = "Aus (Scalar)",

            ["BentoCompilerPrefix"] = "Compiler:",

            ["SetSecPerformanceTiming"] = "Leistung, Timing & Rucklauf",

            ["SetSecCoreBios"] = "Konsolenregion & 64DD",

            ["BentoConfigureSkinsBtn"] = "3D-Skins & Overlays anpassen",

            ["HeroViewFullCoverTip"] = "Zum Vergrößern des Covers klicken",

            ["HeroEmptyTitle"] = "Spiel aus der Bibliothek wählen oder ROM hierher ziehen",

            ["HeroDesc"] = "Unterstützt Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64, 3D-Skins und IPS/UPS/BPS-Patches.",

            ["HeroLaunchGame"] = "Spiel starten",

            ["HeroGameDetails"] = "Spieldetails",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - Startbereit",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = "Ziehen Sie eine .z64-, .n64-, .v64-, .ndd-, .wad-, .u3-, .zip- oder .7z-Datei hierher oder wahlen Sie einen Ordner.",

            ["HeroMetaFmt"] = "Code: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "Starts: {0} | Klicken Sie auf das Cover zum Vergrößern.",

            ["HeroPlaysNoCoverFmt"] = "Starts: {0} | Öffnen Sie Spieldetails für Cheats und Spielstände.",

            ["FilterAll"] = "Alle Spiele",

            ["FilterFavorites"] = "Favoriten",

            ["FilterWithAchievements"] = "Mit Erfolgen",

            ["ViewTable"] = "Tabelle",

            ["ViewGrid"] = "Raster",

            ["PickRomFolderTitle"] = "Nintendo 64 / 64DD / iQue / Aleck 64 Spieleordner wahlen",

            ["FolderAddedFmt"] = "Ordner hinzugefügt: {0}",

            ["ColPlatform"] = "PLATTFORM",

            ["ColGameTitle"] = "SPIELTITEL",

            ["ColRegion"] = "REGION",

            ["ColCode"] = "CODE",

            ["ColSize"] = "GRÖSSE",

            ["ColPlays"] = "STARTS",

            ["ColLastPlayed"] = "ZULETZT GESPIELT",

            ["InspectorTitle"] = "MODUL-INSPEKTOR",

            ["InspectorSelectGame"] = "Spiel auswählen",

            ["InspectorQuickSlots"] = "SCHNELLSPEICHERPLÄTZE (1..4)",

            ["InspectorSystemProfile"] = "SYSTEMPROFIL",

            ["InspectorActiveCore"] = "Aktiver Kern:",

            ["InspectorSkin"] = "3D-Skin:",

            ["InspectorOverlay"] = "Overlay:",

            ["InspectorBtnProps"] = "Eigenschaften",

            ["InspectorBtnCheats"] = "Cheats",

            ["InspectorBtnSaves"] = "Spielstände",

            ["InspectorSelectInList"] = "Spiel aus der Liste wählen",

            ["SlotEmptyWord"] = "Leer",

            ["SlotNumberFmt"] = "Platz {0}",

            ["SlotEmptyLabel"] = "Leerer Speicherplatz",

            ["CmdSearchHint"] = "Befehl oder Spieltitel eingeben...",

            ["CmdEscHint"] = "ESC zum Schließen",

            ["CmdLaunchTitle"] = "Ausgewähltes Spiel starten",

            ["CmdLaunchSub"] = "Ausgewahltes Nintendo 64 / 64DD / iQue / Aleck 64-ROM sofort starten",

            ["CmdSkinsTitle"] = "3D-Skins & Overlays",

            ["CmdSkinsSub"] = "70 einzigartige 3D-Skins und Tasten fur alle 4 N64-Plattformen",

            ["CmdSettingsTitle"] = "Einstellungen öffnen",

            ["CmdSettingsSub"] = "Einheitlicher STORM N64-Kern, Videofilter, Audiomixer & Eingabe",

            ["CmdRescanTitle"] = "Spieleordner neu scannen",

            ["CmdRescanSub"] = "Suche nach .z64-, .n64-, .v64-, .ndd-, .wad-, .u3-, .zip-, .7z-Dateien",

            ["CmdCheckUpdatesTitle"] = "Nach Updates suchen",

            ["CmdCheckUpdatesSub"] = "Spiegelprüfung über GitHub & STORM GAMES WORLD",

            ["CoverAutoLoading"] = "Cover wird von Libretro Thumbnails geladen...",

            ["CoverAutoDisabled"] = "Auto-Cover-Download deaktiviert. Klicken Sie auf 'Cover laden'.",

            ["CoverDownloadBtn"] = "Cover laden",

            ["CoverRefreshBtn"] = "Cover aktualisieren",

            ["CoverSearching"] = "Cover wird gesucht...",

            ["CoverNotFoundLibretro"] = "Cover nicht in Libretro Thumbnails gefunden.",

            ["DropImportTitle"] = "DATEIEN ZUM STARTEN & IMPORTIEREN LOSLASSEN",

            ["DropImportSub"] = "Unterstutzt .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z und Ordner",

            ["RomDetailsTabInfo"] = "Modulinformationen",

            ["RomDetailsTabSaves"] = "Spielstände (10 Plätze)",

            ["RomFieldTitle"] = "Spieltitel:",

            ["RomFieldFile"] = "Datei:",

            ["RomFieldExtension"] = "Erweiterung:",

            ["RomFieldPlatform"] = "Plattform:",

            ["RomFieldHeader"] = "ROM-Header:",

            ["RomFieldCode"] = "Spielcode:",

            ["RomFieldRegion"] = "Region:",

            ["RomFieldSize"] = "Größe:",

            ["RomFieldRaHash"] = "RetroAchievements-Hash:",

            ["RomFieldSavSave"] = "Batteriespeicher (.sav):",

            ["RomFieldSavSize"] = ".sav-Größe:",

            ["RomSavNotCreated"] = "Noch nicht erstellt",

            ["CheatsHardcoreLocked"] = "RetroAchievements-Hardcore-Modus aktiv: Cheats gesperrt.",

            ["CheatsNoneAdded"] = "Noch keine Cheats hinzugefügt.",

            ["CheatNamePlaceholder"] = "Cheat-Name",

            ["CheatCodePlaceholder"] = "Code (GameShark, ActionReplay oder GameGenie)",

            ["BtnAddCheatCode"] = "Cheat-Code hinzufügen",
            ["BtnAddToCheatCode"] = "Zum Code hinzufügen",
            ["FilterAllPlatforms"] = "Alle Plattformen",

            ["BootInitCore"] = "Kern und 3D-Skin werden initialisiert...",

            ["BootCoreSkipHintFmt"] = "Kern: {0} | 60 Hz | Zum Überspringen klicken",

            ["SkinNoneUpper"] = "OHNE SKIN",

            ["SkinNoneLabel"] = "Ohne Skin",

            ["HudSkinBtn"] = "3D-Skin",

            ["HudOverlayBtn"] = "Tasten-Overlay",

            ["HudRewindBtn"] = "Zurückspulen",

            ["HudFastForwardFmt"] = "Vorspulen ({0:0.#}x)",

            ["HudFullscreenBtn"] = "Vollbild (F11)",

            ["HudSaveStateBtn"] = "Speichern (F5)",

            ["HudLoadStateBtn"] = "Laden (F8)",

            ["HudScreenshotBtn"] = "Bildschirmfoto (F12)",

            ["HudPauseBtn"] = "Pause (Esc)",

            ["HudExitBtn"] = "Beenden",

            ["HudRumbleSuffix"] = " | Vibration",

            ["HudRewindDone"] = "Zurückgespult",

            ["HudScreenshotSavedFmt"] = "Screenshot gespeichert: {0}",

            ["HudScreenshotErrFmt"] = "Screenshot-Fehler: {0}",

            ["PauseEscResume"] = "ESC - Fortsetzen",

            ["PauseBtnResume"] = "Fortsetzen",

            ["PauseBtnRewind"] = "Zurückspulen",

            ["PauseBtnReset"] = "Konsole neu starten",

            ["PauseBtnExitLib"] = "Zur Bibliothek",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS HARDCORE",

            ["PauseSaveBtn"] = "Speichern",

            ["PauseLoadBtn"] = "Laden",

            ["PauseActivePlatFmt"] = "Aktive Plattform: {0}",

            ["PausePatchesTitle"] = "ROM-Patches",

            ["PauseApplyPatchBtn"] = "IPS/UPS/BPS-Patch anwenden...",

            ["PausePickPatchTitle"] = "Patch-Datei wählen (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "Cheat-Manager",

            ["RamTapNewSearch"] = "Klicken Sie auf 'Neue Suche' für einen RAM-Snapshot",

            ["RamBtnNewSearch"] = "Neue Suche",

            ["RamRegionLabel"] = "Speicherbereich:",

            ["RamSizeLabel"] = "Wertgröße:",

            ["Ram8Bit"] = "8-Bit (1 Byte)",

            ["Ram16Bit"] = "16-Bit (2 Bytes)",

            ["Ram32Bit"] = "32-Bit (4 Bytes)",

            ["RamSearchValueHint"] = "Suchwert",

            ["RamWriteValueHint"] = "Schreibwert",

            ["RamSnapshotFmt"] = "Snapshot erstellt: {0} Adressen",

            ["RamEq"] = "Gleich",

            ["RamGt"] = "Größer",

            ["RamLt"] = "Kleiner",

            ["RamInc"] = "Gestiegen",

            ["RamDec"] = "Gesunken",

            ["RamHitRowFmt"] = "{0}  |  Aktuell: {1} (0x{2:X})",

            ["RamBtnWrite"] = "Schreiben",

            ["RamWroteFmt"] = "{0} an Adresse {1} geschrieben",

            ["RamMatchesFmt"] = "Treffer gefunden: {0}",

            ["CoreConsoleReset"] = "Konsole zurückgesetzt",

            ["CoreSlowdownHardcoreBlocked"] = "Verlangsamung ist im Hardcore-Modus deaktiviert",

            ["CoreStepHardcoreBlocked"] = "Einzelbildschritt ist im Hardcore-Modus deaktiviert",

            ["CorePatchHardcoreBlocked"] = "Soft-Patches im Spiel sind im Hardcore-Modus deaktiviert",

            ["CorePatchAppliedFmt"] = "Patch angewendet: {0}",

            ["CoreStateSavedFmt"] = "Zustand in Platz {0} gespeichert",

            ["CoreStateLoadedFmt"] = "Zustand aus Platz {0} geladen",

            ["CoreLoadHardcoreBlocked"] = "Laden von Spielständen ist im Hardcore-Modus deaktiviert",

            ["CoreRewindHardcoreBlocked"] = "Zurückspulen ist im Hardcore-Modus deaktiviert",

            ["CoreLinkTimeoutFmt"] = "Link-Zeitüberschreitung: {0}:{1}",

            ["CoreLinkActiveFmt"] = "Link aktiv: {0}",

            ["CoreLinkErrorFmt"] = "Link-Fehler ({0}): {1}",

            ["CoreLinkDisconnected"] = "Link getrennt",

            ["CoreRamHardcoreBlocked"] = "RAM-Suche ist im Hardcore-Modus deaktiviert",

            ["CoreWriteRamHardcoreBlocked"] = "Schreiben in den Speicher ist im Hardcore-Modus deaktiviert",

            ["CoreHardcoreActivated"] = "Hardcore aktiviert: Konsole zurückgesetzt, Cheats & Laden gesperrt",

            ["CoreSwitchedCasual"] = "In Casual-Modus gewechselt (ohne Neustart)",

            ["CoreAchFallbackFmt"] = "Erfolg #{0}",

            ["CoreChallengeFallbackFmt"] = "Herausforderung #{0}",

            ["CoreLbFallbackFmt"] = "Bestenliste #{0}",

            ["CheatDefaultName"] = "Cheat",

            ["GpuBackendAuto"] = "Auto (Vulkan -> OpenGL/ANGLE -> Software, min. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "Software Skia CPU (min. OpenGL 3.0 / Vulkan 1.0 für GPU)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (min. OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements: über Einstellungen -> RetroAchievements anmelden",

            ["RaUiConnecting"] = "Verbindung zu retroachievements.org...",

            ["RaUiRefreshFailed"] = "Profilaktualisierung fehlgeschlagen",

            ["RaUiTestingServer"] = "RetroAchievements-Server wird geprüft...",

            ["RaUiSyncingQueue"] = "Offline-Warteschlange wird synchronisiert...",

            ["RaUiSyncedQueueFmt"] = "Synchronisiert: {0} | Ausstehend: {1}",

            ["RaUiLibraryGamesHeader"] = "BIBLIOTHEKSSPIELE - KLICKEN FÜR ERFOLGE & BESTENLISTEN",

            ["RaUiNoGames"] = "Noch keine Spiele in der Bibliothek.",

            ["RaUiPendingHash"] = "Hash ausstehend",

            ["RaUiInspectBtn"] = "Ansehen ->",

            ["RaUiConnectedFmt"] = "Verbunden: {0}",

            ["RaUiNotConnected"] = "Nicht verbunden (Einstellungen -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "Hardcore: {0} Pkt.  |  Casual: {1} Pkt.  |  Rang: #{2}  |  Warteschlange: {3}",

            ["RaUiPointsZero"] = "Punkte: 0",

            ["RaUiModeHardcoreLong"] = "Modus: Hardcore (Spielstand laden, Zurückspulen, Cheats, RAM-Suche & Übertakten deaktiviert)",

            ["RaUiModeCasualLong"] = "Modus: Casual (Standard)",

            ["RaUiSignInFirst"] = "Bitte zuerst in den Einstellungen bei RetroAchievements anmelden.",

            ["RaUiLoadingForGameFmt"] = "Erfolge für {0} werden geladen...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4} Pkt.) | {5} Bestenlisten",

            ["RaUiNoSetHashFmt"] = "Kein offizielles RetroAchievements-Set für {0} gefunden (Hash {1}).",

            ["RaUiSelectedHeader"] = "ERFOLGE & BESTENLISTEN DES GEWÄHLTEN SPIELS",

            ["RaUiSelectAnyHint"] = "Wählen Sie ein Spiel oder starten Sie es, um Erfolge, verpassbare Ziele und Bestenlisten anzuzeigen.",

            ["RaUiNoLeaderboards"] = "Für dieses Spiel sind keine Bestenlisten verfügbar.",

            ["RaUiMissableTag"] = " [VERPASSBAR]",

            ["RaUiChallengeTag"] = " [HERAUSFORDERUNG AKTIV]",

            ["RaBadgeLocked"] = "GESPERRT",

            ["RaBadgeHardcore"] = "HARDCORE",

            ["RaBadgeCasual"] = "CASUAL",

            ["RaBannerHardcore"] = "RetroAchievements - Hardcore",

            ["RaBannerCasual"] = "RetroAchievements - Casual",

            ["RaTrophyUnlockedFmt"] = "ERFOLG FREIGESCHALTET [{0}] (+{1} Pkt.)",

            ["RaChallengeManyFmt"] = "Herausforderung aktiv ({0}): {1}",

            ["RaChallengeSingleFmt"] = "Herausforderung aktiv: {0}",

            ["RaLbBannerFmt"] = "Bestenliste: {0}",

            ["RaLbSubmittedFmt"] = "Bestenliste gesendet: {0} ({1})",

            ["RaLbCanceledFmt"] = "Bestenliste abgebrochen: {0}",

            ["RaSvcLoggedOut"] = "Von RetroAchievements abgemeldet.",

            ["RaSvcCredsReq"] = "Bitte RetroAchievements-Benutzername und Passwort eingeben.",

            ["RaSvcConnectedFmt"] = "Verbunden: {0} | Hardcore: {1} Pkt. | Casual: {2} Pkt.",

            ["RaSvcLoginError"] = "Anmeldefehler",

            ["RaSvcInvalidCreds"] = "Ungültige Anmeldedaten",

            ["RaSvcNetErrFmt"] = "RA-Netzwerkfehler: {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} ms) - {1} | Hardcore: {2} | Casual: {3}",

            ["RaSvcTokenRejectedFmt"] = "Token abgelehnt ({0} ms)",

            ["RaSvcReachableFmt"] = "Server erreichbar ({0} ms) - Für Erfolge anmelden",

            ["RaSvcErrFmt"] = "Fehler: {0}",

            ["RaSvcProfileUpdatedFmt"] = "Profil aktualisiert: {0} ({1} Pkt.)",

            ["RaSvcGameFallbackFmt"] = "Spiel #{0}",

            ["RaSvcInsufficientData"] = "Unzureichende Daten für RetroAchievements-Sitzung.",

            ["RaSvcHashNotFoundFmt"] = "Spiel mit Hash {0} nicht bei RetroAchievements gefunden.",

            ["RaSvcRecognizedFmt"] = "Spiel erkannt ({0}), warte auf RA-Server.",

            ["RaSvcCheckErrFmt"] = "RA-Spielprüfungsfehler: {0}",

            ["SgwMissingDownloadUrl"] = "Download-URL fehlt",

            ["SgwHtmlInsteadOfRom"] = "Server hat HTML statt ROM zurückgegeben",

            ["SgwExtractingArchive"] = "Archiv wird entpackt...",

            ["SgwArchiveNoValidRom"] = "Archiv enthalt kein gultiges N64 / 64DD / iQue / Aleck 64-ROM",

            ["SgwStagedVerifyFailed"] = "Überprüfung der heruntergeladenen ROM fehlgeschlagen",

            ["SgwUnsafeDestName"] = "Unsicherer Zieldateiname",

            ["SgwMigratingSaves"] = "Spielstände werden übertragen...",

            ["SgwFinalVerifyFailed"] = "Abschließende ROM-Prüfung fehlgeschlagen",

            ["SgwInspectFailed"] = "Heruntergeladene ROM konnte nicht geprüft werden",

            ["SgwUnexpectedRespFmt"] = "Unerwarteter Antworttyp: {0}",

            ["SgwDownloadingShort"] = "Wird heruntergeladen...",

            ["StudioTitle"] = "SYSTEM-STUDIO FÜR 3D-SKINS & OVERLAYS",

            ["StudioSubtitle"] = "Konfigurieren Sie 3D-Skin, Overlay, Tastenstil und Shader individuell fur alle 4 N64-Plattformen.",

            ["StudioPickSkinFmt"] = "3D-SKIN-AUSWAHL FÜR {0}",

            ["StudioSkinDimmingLong"] = "Nachtabdunklung des 3D-Skins (reduziert Gehäuse- & LED-Helligkeit)",

            ["StudioOverlayProfileFmt"] = "EIGEN64 OVERLAY- & TASTENPROFIL FÜR {0}",

            ["StudioOverlayLayoutLabel"] = "Overlay-Layout:",

            ["StudioBtnStyleLabel"] = "Tastenstil:",

            ["StudioOverlayOpacityLabel"] = "Overlay-Deckkraft:",

            ["StudioOverlayScaleLabel"] = "Tastenfeld-Skalierung:",

            ["StudioShowButtonsChk"] = "Interaktives Tastenfeld anzeigen",

            ["StudioShowShouldersChk"] = "Plattform-Aktionstasten anzeigen (64DD / Mikro / Munze)",

            ["StudioSeparateABChk"] = "Getrennte A- und B-Tasten",

            ["StudioAbSpacingLabel"] = "Abstand A / B (%):",

            ["StudioOverlayPreviewHdr"] = "OVERLAY-VORSCHAU",

            ["StudioScreenShaderHdrFmt"] = "BILDSCHIRMGRÖSSE, POSITION & SHADER FÜR {0}",

            ["StudioPresetInsideSkin"] = "Im 3D-Skin",

            ["StudioPresetMaxAspect"] = "Maximal (Seitenverhältnis)",

            ["StudioPresetFullscreen"] = "Vollbild (100%)",

            ["StudioPresetPixelPerfect"] = "Pixelgenau",

            ["StudioAutoHideSkinFs"] = "3D-Skin im Vollbild ausblenden",

            ["StudioCustomRectChk"] = "Eigene Bildschirmgröße/-position aktivieren",

            ["StudioScreenW"] = "Bildschirmbreite (%):",

            ["StudioScreenH"] = "Bildschirmhöhe (%):",

            ["StudioScreenPosX"] = "X-Position (Mitte %):",

            ["StudioScreenPosY"] = "Y-Position (Mitte %):",

            ["StudioScreenRotLabel"] = "Bildschirmdrehung:",

            ["StudioDeg0"] = "0 Grad",

            ["StudioDeg90"] = "90 Grad",

            ["StudioDeg180"] = "180 Grad",

            ["StudioDeg270"] = "270 Grad",

            ["StudioShaderOffBuiltin"] = "Deaktiviert (Integriert)",

            ["StudioShaderLabel"] = "RetroArch-Shader (.slangp):",

            ["StudioResetGeoBtn"] = "Bildschirmgeometrie zurücksetzen",

            ["SetSearchNotFoundFmt"] = "Keine Ergebnisse für '{0}'.",

            ["SetCpuCoresInfoFmt"] = "CPU-Kerne: {0} | 64-Bit-OS: {1} | Empfohlen: {2}",

            ["SetHwAuto"] = "Automatisch",

            ["SetSkipBios"] = "BIOS-Intro beim Start überspringen",

            ["SetRewindBlocked"] = "Zurückspulen aktivieren (im Hardcore gesperrt)",

            ["SetRewindEnable"] = "Rückspulen",

            ["SetRunAheadLabel"] = "Eingabe-Run-Ahead (Frames):",

            ["SetRewindBufLabel"] = "Rückspul-Puffergröße:",

            ["SetFastForwardLabel"] = "Vorspul-Geschwindigkeit:",
            ["SetRewindSpeedLabel"] = "Rückspul-Geschwindigkeit:",
            ["GamepadP1Label"] = "Spieler 1",
            ["GamepadP2Label"] = "Spieler 2",
            ["GamepadSwapPlayers"] = "Spieler 1 / Spieler 2 tauschen",
            ["GamepadConnectedFmt"] = "Verbunden (Controller #{0})",
            ["GamepadDisconnected"] = "Getrennt",

            ["SetSecBiosFiles"] = "64DD BIOS-Dateien (optional)",

            ["SetSecVidScale"] = "Interne Auflösung (1x..4x), Skalierung & Leistung",

            ["SetVidInternalScale"] = "Interne Auflösung:",

            ["SetScale1xLong"] = "1x Nativ (320x240)",

            ["SetScale1xShort"] = "1x Nativ",

            ["SetUpscalerNearestDesc"] = "Nearest (Ohne Glättung)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (Diagonale Glättung)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (Klassischer Pixel-Art)",

            ["SetUpscalerMmpxDesc"] = "MMPX Sharp (Scharfe Konturen)",

            ["SetUpscalerLcdDesc"] = "LCD Subpixel HD (Subpixel-Gitter HD)",

            ["SetUpscalerCrtDesc"] = "CRT Scanlines HD (Röhrenlinien HD)",

            ["SetCpuOverclockHardcore"] = "CPU-Übertaktung (Hardcore 100%):",

            ["SetCpuOverclockLabel"] = "CPU-Frequenz (Übertaktung):",

            ["SetFrameSkipLabel"] = "Bildübersprung:",

            ["SetFrameSkip0"] = "Aus (0)",

            ["SetFrameSkip1"] = "1 Frame",

            ["SetFrameSkip2"] = "2 Frames",

            ["SetFrameSkip3"] = "3 Frames",

            ["SetFrameSkip4"] = "4 Frames",

            ["SetSecVidColor"] = "Farbkorrektur, N64-Paletten & Overscan",

            ["SetColorModesLabel"] = "Farbkorrekturmodus:",

            ["SetColorOff"] = "Deaktiviert (Roh-RGB)",

            ["SetColorCurves"] = "Präzise Kurven (Correct Curves)",

            ["SetColorModBal"] = "Modern Ausgewogen (Balanced)",

            ["SetColorModBoost"] = "Modern Kräftig",

            ["SetColorReduce"] = "Kontrast reduzieren",

            ["SetColorLow"] = "Geringer Kontrast",

            ["SetColorModAcc"] = "Modern Präzise (Modern Accurate)",

            ["SetVideoFilterLabel"] = "Filter:",

            ["SetAspectModeLabel"] = "Bildschirm-Seitenverhältnis:",

            ["SetAspectKeep"] = "Seitenverhältnis beibehalten",

            ["SetAspectInt"] = "Ganzzahlig (Pixelgenau)",

            ["SetAspectStretch"] = "Auf Bildbereich strecken",

            ["SetGhostingCheck"] = "LCD-Geisterbilder (Ghosting):",

            ["SetBoot3dCheck"] = "3D-Startanimation beim Start zeigen (STORM)",

            ["SetDownloadingCovers"] = "Fehlende Cover werden heruntergeladen...",

            ["SetCoverCacheClearedFmt"] = "Cover-Cache geleert ({0} Dateien)",

            ["MpUiStatusFmt"] = "Status: {0}",

            ["MpUiActiveLineFmt"] = "Modus: {0} | Spieler: {1} | Port: {2} | Ping: {3} ms",

            ["MpUiBannerDesc"] = "Konfiguriert 4-Spieler Four Score, Port-2 Rumble Pak, automatischen 64DD-Wechsel und Munzeinwurf.",

            ["MpUiLinkModeLabel"] = "Link-Modus:",

            ["MpUiRoomNameLabel"] = "Raumname:",

            ["MpUiPortLabel"] = "Port (Daten / TCP):",

            ["MpUiConnectingFmt"] = "Verbinden: {0}...",

            ["MpUiStartedFmt"] = "Link gestartet: {0}",

            ["MpUiStartHint"] = "Spiel zuerst starten oder Host-IP/Port prüfen",

            ["MpUiScanningLan"] = "Lokales Netzwerk wird gescannt (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "{0} LAN-Räume gefunden",

            ["MpUiNoRooms"] = "Keine aktiven LAN-Räume gefunden",

            ["MpUiJoinArrow"] = "Beitreten ->",

            ["AudSecDsp"] = "48000-Hz-Audiopfad, Hochpassfilter & 6-Kanal-Mischer",

            ["AudHpLabel"] = "Hochpassfilter (High-Pass):",

            ["AudHpOff"] = "Deaktiviert",

            ["AudHpAcc"] = "Präzise (Accurate)",

            ["AudHpDc"] = "Gleichanteil entfernen (Remove DC)",

            ["AudInterpLabel"] = "Audio-Interpolation:",

            ["AudInterpNear"] = "Nächster Nachbar (Nearest)",

            ["AudInterpLin"] = "Linear",

            ["AudInterpHerm"] = "Kubisch Hermite (Hohe Qualität)",

            ["AudDrcLabel"] = "Dynamische Ratenkontrolle (DRC)",

            ["AudMuteLabel"] = "Stummschalten (Mute)",

            ["AudMasterVolLabel"] = "Gesamtlautstärke:",

            ["AudCh1"] = "Kanal 1: AI Hauptstream (PCM L/R)",

            ["AudCh2"] = "Kanal 2: RSP Sprachsynthese",

            ["AudCh3"] = "Kanal 3: Musik & Effekte",

            ["AudCh4"] = "Kanal 4: Dynamik & Raumklang",

            ["AudCh5"] = "Kanal 5: DMA Sample-Puffer",

            ["AudCh6"] = "Kanal 6: Hall & Sub-Bass",

            ["AudUiSoundsLabel"] = "Taktile STORM-UI-Töne",
            ["AudStereoPanoramaTitle"] = "Stereopanorama",
            ["AudStereoPanoramaOff"] = "Aus",
            ["AudStereoPanoramaLevelFmt"] = "Stufe {0} / 12",
            ["TvCalTitle"] = "TV-Kalibrierung",
            ["TvCalDesc"] = "Analoges CRT-Bildrauschen und klassische Fernsehtestbilder",
            ["TvCalOpenBtn"] = "Kalibrierungsansicht oeffnen",
            ["TvCalBgToggle"] = "Als Emulator-Hintergrund aktivieren",
            ["TvCalHudHint"] = "Links/Rechts - Testbild | Enter/Leertaste - HUD | Esc - beenden",
            ["TvModeOff"] = "Aus",
            ["TvModeWhiteSnow"] = "Weisses Rauschen",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "EBU-Farbbalken",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "RCA Testbild",

            ["SetSecSkins"] = "System-spezifische 3D-Skins & Overlays",

            ["SetSkinDimLabel"] = "Nachtabdunklung des 3D-Skins",

            ["SetOpenStudioBtn"] = "3D-Skin-Studio mit Vorschau öffnen",

            ["SetSecKeyboard"] = "Tastaturbelegung (zum Ändern Taste anklicken)",

            ["KeyUpLabel"] = "Steuerkreuz: Hoch",

            ["KeyDownLabel"] = "Steuerkreuz: Runter",

            ["KeyLeftLabel"] = "Steuerkreuz: Links",

            ["KeyRightLabel"] = "Steuerkreuz: Rechts",

            ["KeyALabel"] = "Taste A",

            ["KeyBLabel"] = "Taste B",

            ["KeyStartLabel"] = "Start-Taste",

            ["KeySelectLabel"] = "Select-Taste",

            ["KeyFfLabel"] = "Vorspulen (Fast-Forward)",

            ["KeyRewindLabel"] = "Zurückspulen (Rewind)",

            ["SetPressKeyWait"] = "Taste drücken...",

            ["SetSecXinput"] = "XInput-Gamepad & Modulsensoren",

            ["SetXinputStatusLabel"] = "XInput-Status:",

            ["SetXinputActive"] = "XInput-Treiber aktiv (Xbox- / kompatibles Gamepad verbinden)",

            ["SetXinputUnavail"] = "XInput nicht verfügbar",

            ["SetXinputRumble"] = "Modul-Vibration (Rumble) an XInput-Gamepad senden",

            ["SetRtcSync"] = "PC-Systemzeit für Moduluhr (RTC) verwenden",

            ["SetTiltXLabel"] = "Neigungssensor Tilt X:",

            ["SetGyroZLabel"] = "Gyro-Z-Achse:",

            ["SetSecRaAccount"] = "RetroAchievements-Konto (Status & Punkte)",

            ["SetRaNotLinked"] = "RetroAchievements-Konto nicht verbunden",

            ["SetRaRankWord"] = "Rang:",

            ["SetRaLoginDesc"] = "RetroAchievements-Login eingeben, um Erfolge zu synchronisieren",

            ["SetRaUserLabel"] = "Benutzername:",

            ["SetRaPassLabel"] = "Passwort (nicht gespeichert):",

            ["SetRaPassHint"] = "RetroAchievements-Passwort eingeben",

            ["SetRaBtnSignIn"] = "Bei RetroAchievements anmelden",

            ["SetRaAuthorizing"] = "Anmeldung bei retroachievements.org...",

            ["SetRaBtnSignOut"] = "Abmelden",

            ["SetRaHardcoreLong"] = "Hardcore-Modus (sperrt Laden, Zurückspulen, Cheats, RAM-Suche, Übertaktung & Zeitlupe)",

            ["SetRaConfirmTitleMsg"] = "Wechsel von Casual zu Hardcore im Spiel startet die Konsole neu und deaktiviert Cheats, Laden, Zurückspulen, RAM-Suche & Übertakten.",

            ["SetBtnConfirmRestart"] = "Bestätigen & neu starten",

            ["SetRaRichPres"] = "Rich Presence Aktivitätsstatus (im Hardcore immer aktiv)",

            ["SetRaEnableChk"] = "RetroAchievements aktivieren",

            ["SetRaEncoreChk"] = "Encore-Modus (freigeschaltete Erfolge erneut auslösen)",

            ["SetRaUnofficialChk"] = "Inoffizielle Erfolge",

            ["SetRaNotifPopupsChk"] = "Spielbenachrichtigungen",

            ["SetRaLbEvalChk"] = "Bestenlisten-Auswertung (im Hardcore immer aktiv)",

            ["SetRaLbPopupsChk"] = "Bestenlisten-Einblendungen anzeigen",

            ["SetRaChallengeIndChk"] = "Fortschritts- & Herausforderungsanzeigen",

            ["SetSecThemes9"] = "Design",

            ["SetSecAccents13"] = "Akzentfarbe",

            ["SetAccentByTheme"] = "Design-Standard",

            ["SetSecFonts10"] = "Schriftarten (10 Voreinstellungen)",

            ["SetSecLangUpdater"] = "Sprache & Auto-Update (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "App-Sprache:",

            ["SetAutoCheckUpdatesChk"] = "Nach Updates suchen",

            ["SetBtnCheckUpdatesNow"] = "Jetzt nach Updates suchen",

            ["SetSecAboutOpenSource"] = "Über die App und Danksagungen",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - 100% kostenlose Open-Source-Software (MPL-2.0): keine Werbung, Abos oder Telemetrie.",

            ["SetGithubSourceBtn"] = "Quellcode auf GitHub",

            ["AboutCreditsBody"] = "Emulationskern & Plugins: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\nGrafik & Technik: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "Shader- & Filter-Galerie",

            ["ShaderCatAll"] = "Alle",

            ["ShaderCatBuiltin"] = "Integriert",

            ["ShaderCatFeatured"] = "Empfohlen",

            ["ShaderCatHandheld"] = "Matrix (LCD)",

            ["ShaderCatCrt"] = "CRT",

            ["ShaderCatPixel"] = "Pixel-Art",

            ["ShaderCatUpscale"] = "Skalierung",

            ["ShaderCatAnalog"] = "Analog",

            ["ShaderCatCustom"] = "Benutzerdefiniert",

            ["ShaderPreviewOriginal"] = "Original",

            ["ShaderPreviewAfter"] = "Vorschau",

            ["ShaderPreviewSplit"] = "Geteilt",

            ["ShaderPreviewModeAfter"] = "Nachher",

            ["ShaderPreviewModeBefore"] = "Vorher",

            ["ShaderSearchHint"] = "Shader suchen...",

            ["ShaderGalleryEmpty"] = "Keine passenden Shader",

            ["BtnApply"] = "Anwenden",

            ["UpdateModalMoveToBackground"] = "In den Hintergrund",

            ["StatsExportJson"] = "JSON exportieren",

            ["StatsExportCsv"] = "CSV exportieren",

            ["StatsExportedFmt"] = "Statistik exportiert: {0}",

            ["AboutCreditsTitle"] = "Danksagungen und Open-Source-Komponenten",

            ["AudMuteFfLabel"] = "Ton beim Schnellvorlauf stummschalten",

            ["CheatValidationEmpty"] = "Geben Sie einen Cheat-Namen und einen Code ein.",

            ["CmdCycleThemeSub"] = "Zur nächsten der 9 STORM-THEMEN wechseln",

            ["CmdCycleThemeTitle"] = "Design durchschalten",

            ["CommonDisabled"] = "Deaktiviert",

            ["CommonEnabled"] = "Aktiviert",

            ["DropImportSubAll"] = "Unterstutzt .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z und Ordner",

            ["HudAudioMuted"] = "Ton stummgeschaltet",

            ["HudAudioUnmuted"] = "Ton aktiviert",

            ["HudExitFullscreenBanner"] = "Vollbild beenden (F11)",

            ["HudFpsOverlayOff"] = "FPS-Overlay ausgeblendet",

            ["HudFpsOverlayOn"] = "FPS-Overlay eingeblendet",

            ["HudShakeBtn"] = "Schütteln",

            ["HudSlotSelectedFmt"] = "Speicherplatz {0} ausgewählt",

            ["HudVolumeFmt"] = "Lautstärke: {0}%",

            ["KeyPowerLabel"] = "Netzschalter",

            ["SetSkinEnable3d"] = "3D-Konsolengehäuse anzeigen (standardmäßig aus)",

            ["StudioShowTurboChk"] = "Bildschirm-Turbotasten (TA / TB) anzeigen",

            ["KeyTurboALabel"] = "Turbo A (Dauerfeuer)",

            ["KeyTurboBLabel"] = "Turbo B (Dauerfeuer)",

            ["SetTurboRateLabel"] = "Turbo-Feuerrate:",
            ["SetAnalogDeadzoneLabel"] = "Analogstick-Totzone:",

            ["SetXinputXyTurbo"] = "Gamepad-Tasten X / Y als Turbo A / Turbo B nutzen",

            ["SetRightStickSection"] = "Rechter Analog-Stick Belegung",

            ["SetRsLeft"] = "Rechter Stick Links:",

            ["SetRsRight"] = "Rechter Stick Rechts:",

            ["SetRsUp"] = "Rechter Stick Oben:",

            ["SetRsDown"] = "Rechter Stick Unten:",

            ["RsActNone"] = "Deaktiviert",

            ["BezelSectionTitle"] = "Bildschirm-Bezels & Seitenkunst (Auto-Anpassung)",

            ["BezelThemeLabel"] = "Bezel-Stil:",

            ["StudioPickBezelFmt"] = "{0} Bezel (Quer-/Hochformat automatisch)",

            ["BezelImportPngBtn"] = "PNG-Bezel importieren...",

            ["BezelDimmingSlider"] = "Bezel-Helligkeit:",

            ["BezelStyleNone"] = "Kein Bezel",

            ["BezelStyleHardwareArt"] = "Hardware-Kunst",

            ["BezelStyleCartridge"] = "Modul-Retro",

            ["BezelStyleSuperBorder"] = "Studio-Rahmen",

            ["BezelStyleCyberArcade"] = "Cyber Arcade",

            ["BezelStyleMuseumDark"] = "Dunkles Metall",

            ["BezelStyleRetroMagazine"] = "Retro 90er",

            ["BezelStyleCustom"] = "Eigenes PNG",

            ["StudioImportShaderBtn"] = "Shader importieren (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "Befehlspalette (Strg+K)",

            ["MenuTools"] = "Werkzeuge",

            ["RomDetailsRaAccountRow"] = "Konto:",

            ["RomDetailsRaLoadBtn"] = "Erfolge laden",

            ["RomDetailsRaModeRow"] = "Modus:",

            ["RomDetailsRaNoSessionHint"] = "Klicken Sie auf \"Erfolge laden\", um die Erfolgsliste und den Fortschritt für dieses Spiel anzuzeigen.",

            ["RomDetailsRaOpenHubBtn"] = "Erfolgszentrale öffnen",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} Erfolge ({2}/{3} Punkte)",

            ["RomDetailsTabAchievements"] = "Erfolge",

            ["SetCloseToTrayChk"] = "Beim Schließen des Fensters in das Infofeld minimieren",

            ["SetResetKeysDefaultBtn"] = "Tasten auf Standard zurücksetzen",

            ["SetShowFpsOverlayChk"] = "FPS- und Frame-Zeit-Overlay anzeigen (F3)",

            ["StatusAudioMuted"] = "Ton stumm",

            ["StatusGpuAuto"] = "GPU: Auto",

            ["StatusGpuDeviceLabel"] = "Grafikeinheit",

            ["ThemeSubCyberpunk"] = "Neon Night City: Gelb & Pink",

            ["ThemeSubDark"] = "Schiefergrau Cyber & Cyan",

            ["ThemeSubDay"] = "Kontrastreiches Hell & Ozeanblau",

            ["ThemeSubElemental"] = "Matrix-Smaragd & Wald-Cyber",

            ["ThemeSubFantasy"] = "Königsgold & tiefes Mitternachtsblau",

            ["ThemeSubMidnight"] = "Dunkler Amethyst & Neon-Violett",

            ["ThemeSubNight"] = "Reines Schwarz OLED & Cyan",

            ["ThemeSubStorm"] = "Aurora-Plasma & elektrisches Magenta",

            ["ThemeSubWh40k"] = "Imperiales Gotik-Gold & Titan",

            ["UpdateSourceAsk"] = "Jedes Mal fragen",

            ["ViewToggleLabel"] = "Ansicht",

            ["NavNetplay"] = "Zubehor",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "GEFUNDENE LAN-RÄUME",

            ["SetUpdateMirrorStatusFmt"] = "Aktuelle Version: {0}. Spiegel: GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "Softcore",

            ["RaMetricHardcore2x"] = "Hardcore (2x Pkt.)",

            ["MpTabSubtitle"] = "4P Controllers, Rumble Pak, 64DD Disk und Munzen",

            ["SetScale2xLong"] = "2x Nativ (640x480)",

            ["SetScale3xLong"] = "3x Nativ (960x720)",

            ["SetScale4xLong"] = "4x Nativ (1280x960)",

            ["RendererApiInfoFormat"] = "Geräte-API: Vulkan {0} (min. 1.0) | OpenGL: {1} (min. 2.0)",

            ["RendererOpenGlDesc"] = "Maximale Kompatibilität mit älteren GPUs und Treibern (min. OpenGL 3.0)",

            ["RendererVulkanDesc"] = "Standard-Hochleistungs-Pipeline mit automatischem OpenGL-Fallback (min. Vulkan 1.0)",

            ["OptLiteDesc"] = "Minimale Last: deaktiviert schwere Shader, FSR 3 und Frame-Gen auf älteren PCs",

            ["OptBalancedDesc"] = "Optimale Balance aus 60 FPS, Rewind-Puffer (16 MB) und klarem LCD-Bild",

            ["OptPerformanceDesc"] = "Maximaler Durchsatz mit 1-Frame Run-Ahead und vollem GPU-Upscaling",

            ["OptAccuracyDesc"] = "Hermite-Audiointerpolation und erweiterter 24-MB-Rewind-Puffer für höchste Genauigkeit",

            ["StormCompilerModeBalancedDesc"] = "Ausgewogene VR4300/RDP-Ausführung mit ruhigem Frame-Pacing ohne Artefakte",

            ["StormCompilerModePerformanceDesc"] = "Schnelle RDP/RSP-Pipeline für maximale Bildrate auf jedem Gerät",

            ["StormCompilerModeMaximumDesc"] = "Volle STORM COMPILER-Pipeline: FastMem + SIMD + XOR-Delta-Zeilen & Idle-Optimierung",

            ["StormCompilerModeAuto"] = "Auto (Adaptiv)",

            ["StormCompilerModeAutoDesc"] = "Wählt automatisch das optimale STORM COMPILER Profil für PC und Spiel",

            ["StormCompilerModeCompatibility"] = "Kompatibilität (Sicher)",

            ["StormCompilerModeCompatibilityDesc"] = "Sichere skalare Ausführung ohne Idle-Loop-Überspringen",

            ["StormCompilerModeUltra"] = "Ultra (STORM COMPILER Max)",

            ["StormCompilerModeUltraDesc"] = "Maximaler STORM COMPILER Durchsatz: FastMem + SIMD SSE2 + XOR-Optimierung",

            ["FilterNearestDesc"] = "Scharfe Pixel ohne Interpolation",

            ["FilterBilinearDesc"] = "Weiche lineare Texturfilterung",

            ["FilterLcdGridDesc"] = "Klassisches Punktmatrix- und Pixelraster",

            ["FilterRgbSubpixelDesc"] = "Authentisches RGB-Subpixel-Layout für Farb-LCDs",

            ["FilterXbrzLiteDesc"] = "Leichte Kantenglättung für Pixel-Art",

            ["FilterCrtScanlinesDesc"] = "Retro-CRT-Scanlines und Phosphorglühen",

            ["FilterSharpBilinearDesc"] = "Scharfe bilineare Skalierung ohne Unschärfe",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (EASU + RCAS Schärfung)",

            ["FilterFsr3Desc"] = "AMD FSR 3 Temporale Akkumulation mit YCoCg & RCAS",

            ["FsrQuality0Desc"] = "Volle 100% native Auflösung mit temporalem Anti-Aliasing ohne Skalierung",

            ["FsrQuality1Desc"] = "80% interne Skalierung (1.25x) - empfohlene Schärfe bei flüssiger Leistung",

            ["FsrQuality2Desc"] = "67% interne Skalierung (1.50x) mit hoher Bildschärfe und ausgewogener GPU-Last",

            ["FsrQuality3Desc"] = "59% interne Skalierung (1.70x) für ausgewogene Schärfe und Bildrate",

            ["FsrQuality4Desc"] = "50% interne Skalierung (2.00x) für höhere FPS auf Mittelklasse-GPUs",

            ["FsrQuality5Desc"] = "33% interne Skalierung (3.00x) für maximale FPS auf schwächeren GPUs",

            ["Depth3dMode0Desc"] = "Standard-2D-Ausgabe ohne Tiefenparallaxe",

            ["Depth3dMode1Desc"] = "Dynamische Parallaxe zwischen Vorder- und Hintergrundebenen",

            ["Depth3dMode2Desc"] = "Rot/Cyan-Stereoskopie-3D für klassische 3D-Brillen",

            ["Depth3dMode3Desc"] = "Side-by-Side-Stereopaar für XR/VR-Headsets und AR-Brillen",

            ["SetAspectKeepDesc"] = "Bewahrt das originale Seitenverhältnis der Konsole ohne Verzerrung",

            ["SetAspectIntDesc"] = "Strikte ganzzahlige Skalierung für messerscharfe Pixel",

            ["SetAspectStretchDesc"] = "Streckt das Spielbild auf den gesamten Bildschirm",

            ["FilterRusTranslations"] = "Übersetzt",

            ["AboutDiagnosticsCopyBtn"] = "GPU- & Systemdiagnose kopieren",

            ["AboutDiagnosticsCopied"] = "Diagnose in die Zwischenablage kopiert",

            ["SetShowTouchTitle"] = "Touchscreen-Steuerung",

            ["SetHideTouchGamepadTitle"] = "Touch-Steuerung bei verbundenem Gamepad ausblenden",

            ["SetFfModeLabel"] = "Vorspul-Modus",

            ["FfModeToggle"] = "Umschalten (Ein/Aus per Druck)",

            ["FfModeHold"] = "Halten (Beschleunigen solange gedruckt)",

            ["KeyOpenMenu"] = "Pausenmenu offnen",

            ["KeyHoldFastForward"] = "Vorspulen (Halten)",

            ["KeyToggleTouch"] = "Touch-Steuerung umschalten",

            ["KeyLockScreenView"] = "Ansichtssperre umschalten",

            ["SetScreenViewLock"] = "Bildschirmansicht sperren",

            ["StatsTabOverview"] = "Ubersicht",

            ["StatsTabAnalytics"] = "Analysen",

            ["StatsTabByGame"] = "Nach Spiel",

            ["StatsSummaryFmt"] = "Spiele: {0} | Gespielt: {1} | Favoriten: {2} | Spielzeit: {3} Std. {4} Min.",

            ["StatsPlatformRowFmt"] = "{0}: {1} Spiele ({2} Min.)",

            ["NavStats"] = "Statistik",

            ["FilterRecentPlayed"] = "Zuletzt gespielt",

            ["FilterUnplayed"] = "Ungespielt",

            ["FilterHasSaves"] = "Mit Spielstanden",

            ["UpdateHideBackground"] = "Im Hintergrund",

            ["StatsExportDoneFmt"] = "Statistik exportiert: {0}",

            ["StatsTotalGames"] = "Spiele gesamt",

            ["StatsTotalTime"] = "Zuletzt gespielt",

            ["StatsTotalLaunches"] = "Starts",

            ["StatsFavorites"] = "Favoriten",

            ["StatsMostPlayed"] = "Meistgespielt",

            ["ShaderPreviewBefore"] = "VORHER",

            ["ShaderApplyBtn"] = "Shader anwenden",

            ["SetBiosFds"] = "Nintendo 64DD BIOS (IPL.n64):",

            ["SetNesPalLabel"] = "Nintendo 64 Farbprofil:",

            ["SetNesRegionLabel"] = "N64-Region & Timing:",

            ["RegionAuto"] = "Automatisch",

            ["SetRemoveSpriteLimit"] = "8-Sprite-Limit pro Zeile entfernen (weniger Flimmern)",

            ["SetOverscanCrop"] = "Overscan-Rander beschneiden",

            ["SetShowTranslateBtnChk"] = "Bildschirmubersetzungs-Taste anzeigen (standardmassig aus)",

            ["HudFdsFlipBtn"] = "Disk wenden",

            ["HudFdsFlipDone"] = "64DD-Diskseite gewechselt",

            ["HudFdsEjectBtn"] = "Auswerfen",

            ["HudFdsEjectDone"] = "64DD-Laufwerk umgeschaltet",

            ["HudInsertCoinBtn"] = "Munze einwerfen",

            ["HudInsertCoinDone"] = "Munze eingeworfen",

            ["HudTranslateBtn"] = "Ubersetzen",

            ["HudTranslateReady"] = "Bildschirmubersetzung bereit",

            ["KeyMicLabel"] = "Mikrofon (VRU)",

            ["MpFourScoreLabel"] = "Four Score (4 Spieler):",

            ["MpFourScoreAuto"] = "Automatisch",

            ["MpFourScoreOn"] = "Aktiviert (4 Spieler)",

            ["MpFourScoreOff"] = "Deaktiviert (2 Spieler)",

            ["MpZapperLabel"] = "Rumble Pak:",

            ["MpZapperAuto"] = "Auto",

            ["MpZapperPort2"] = "Port 2 Rumble Pak",

            ["MpZapperOff"] = "Deaktiviert",

            ["MpFdsAutoInsert"] = "64DD Seite A beim Start automatisch einlegen",

            ["MpStatusStandard"] = "Standard-Controller (2 Spieler)",

            ["MpStatusFourScore"] = "Four Score aktiv (4 Spieler)",

            ["MpStatusZapper"] = "Rumble Pak aktiv (Port 2)",

            ["SetSkinNesLabel"] = "N64 3D-Skin:",

            ["SetSkinFamicomLabel"] = "Nintendo 64DD 3D-Skin:",

            ["SetSkinFdsLabel"] = "Nintendo iQue Player 3D-Skin:",

            ["SetSkinDendyLabel"] = "Seta Aleck 64 3D-Skin:",

            ["SetSkinVsLabel"] = "Seta Aleck 64 3D-Skin:",

            ["SetSkinPc10Label"] = "Seta Aleck 64 3D-Skin:",

            ["SetSkinNmLabel"] = "N64 3D-Skin:",

            ["StormCompilerModeLowLatency"] = "Niedrige Latenz (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "Minimale Eingabeverzögerung durch Run-Ahead und schnelle RDP-Synchronisation",

            ["Np4HubTitle"] = "Mehrspieler (4 Modi)",

            ["Np4ModeLocal"] = "Lokal",

            ["Np4ModeLan"] = "LAN-Netz",

            ["Np4ModeInternet"] = "Internet (SGW)",

            ["Np4ModeLocalNet"] = "Link-Tunnel",

            ["Np4LocalDesc"] = "Spiele auf einem Geraet mit P1/P2+ Controllern und lokalem Zubehoer.",

            ["Np4LanDesc"] = "Erstelle oder betritt einen Raum im lokalen WLAN / LAN per UDP oder IP:Port.",

            ["Np4InternetDesc"] = "Erstelle oder nutze einen Raumcode ueber das SGW Relay.",

            ["Np4LocalNetDesc"] = "Tunnele lokale Link-Pakete per SGW-Raumcode ueber das Internet.",

            ["Np4RoomCodeLabel"] = "Raumcode",

            ["Np4RoomNameLabel"] = "Raumname",

            ["Np4PlayerNameLabel"] = "Spielername",

            ["Np4HostIpLabel"] = "Host-IP",

            ["Np4PortLabel"] = "Port",

            ["Np4BtnStartLocal"] = "Lokales Koop aktivieren",

            ["Np4BtnHostLan"] = "LAN hosten",

            ["Np4BtnJoinLan"] = "IP beitreten",

            ["Np4BtnScanLan"] = "LAN scannen",

            ["Np4BtnCreateRoom"] = "Raum erstellen",

            ["Np4BtnJoinRoom"] = "Per Code beitreten",

            ["Np4BtnListRooms"] = "Raeume laden",

            ["Np4BtnDisconnect"] = "Trennen",

            ["Np4StatusIdle"] = "Nicht verbunden",

            ["Np4StatusActiveFmt"] = "Aktiv: P{0} ({1}P, {2} ms)",

            ["Np4RoomsEmpty"] = "Keine aktiven Raeume gefunden.",

            ["Np4LanRoomsHeader"] = "Gefundene LAN-Raeume",

            ["Np4SgwRoomsHeader"] = "SGW-Internet-Raeume",

            ["Np4RoomCreatedFmt"] = "Raum erstellt: {0}",

            ["Np4RoomJoinedFmt"] = "Raum {0} beigetreten (P{1})",

            ["Np4ErrorFmt"] = "Relay-Fehler: {0}",

            ["Np4PacketsFmt"] = "TX {0} / RX {1}",

            ["Np4LocalStarted"] = "Lokaler Mehrspieler aktiv",

            ["SetSkinActiveLabel"] = "3D-Konsolendesign:",

            ["SetN64RegionLabel"] = "N64-Videoregion:",

            ["SetN64RdpLabel"] = "STORM CORE Grafikmodus:",

            ["SetN64CpuLabel"] = "CPU-Kernmodus:",

            ["SetN64ExpPak"] = "RDRAM-Speicher (Expansion Pak):",

            ["SetN64RspLabel"] = "RSP-Audio-Plugin:",

            ["SetN64Ram4Mb"] = "4 MB (Standard)",

            ["SetN64Ram8Mb"] = "8 MB (Expansion Pak)",

            ["SetN64FbEmulation"] = "Framebuffer-Emulation",

            ["SetN64CopyColorLabel"] = "Farbpuffer nach RDRAM kopieren:",

            ["SetN64CopyColorOff"] = "Aus",

            ["SetN64CopyColorSync"] = "Synchron",

            ["SetN64CopyColorAsync"] = "Asynchron",

            ["SetN64HwLighting"] = "Hardware-Beleuchtung (Hardware Lighting)",

            ["SetN64NativeResLabel"] = "Auflösungsfaktor:",

            ["SetN64NativeResOff"] = "Aus",

            ["SetN64CountPerOpLabel"] = "CountPerOp:",

            ["LeftHandedMode"] = "Linkshänder-Modus",

            ["SetBios64ddIpl"] = "64DD IPL BIOS (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "Aleck 64 BIOS (aleck64.zip):",

            ["HudDdFlipBtn"] = "64DD-Seite wenden",

            ["HudDdFlipDone"] = "64DD-Diskettenseite gewechselt",

            ["HudDdEjectBtn"] = "64DD auswerfen / einlegen",

            ["HudDdEjectDone"] = "64DD-Diskette umgeschaltet",

            ["SetDreamRegionLabel"] = "Dreamcast-Region:",

            ["SetDreamCable"] = "Videokabel-Modus:",

            ["SetDreamWidescreen"] = "16:9-Breitbild-Hack",

            ["SetDreamPerPixel"] = "Pixelgenaue Alpha-Sortierung",

            ["SetDreamVmuPip"] = "Live-VMU-LCD-Overlay anzeigen",

            ["SetBiosDcDir"] = "Dreamcast-BIOS-Ordner:",

            ["SetBiosVmu"] = "VMU BIOS (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "Nächste Disc einlegen",

            ["HudDiscNextDone"] = "Zur nachsten Disc gewechselt",

            ["SettingsWindowTitle"] = "Einstellungen",
            ["SettingsRestoreDefaultsBtn"] = "Standardwerte",
            ["ActionOk"] = "OK",
            ["RestoreDefaultsConfirmMsg"] = "Standardeinstellungen wiederhergestellt",
            ["ViewModeGrid"] = "Raster",
            ["ViewModeList"] = "Liste",
            ["PlatformAllOption"] = "Alle Plattformen",
            ["SortByTitle"] = "Nach Titel",
            ["SortByRecent"] = "Zuletzt gespielt",
            ["SortByMostPlayed"] = "Am häufigsten",
            ["SortBySize"] = "Nach Größe",
            ["StatusBarCustomize"] = "Statusleiste anpassen",
            ["StatusBarShowSpeed"] = "Geschwindigkeit (%)",
            ["StatusBarShowFps"] = "Bildrate (FPS)",
            ["StatusBarShowFrametime"] = "Framezeit (ms)",
            ["StatusBarShowRam"] = "Speicher (MB)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} ms",
            ["StatusBarRamFmt"] = "{0} MB",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (Leistung)",
            ["SetN64RdpAccurate"] = "STORM CORE (Zyklusgenau)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (Schnell)",
            ["SetN64RspLle"] = "LLE (Zyklusgenau)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "Zwischengespeicherter Interpreter",
            ["SetCpuPureInterp"] = "Reiner Interpreter",
            ["PakPortFmt"] = "Controller Pak (Port {0}):",
            ["PakNone"] = "Keine",
            ["PakMemPak"] = "Memory Pak",
            ["PakRumble"] = "Port 2 Rumble Pak",
            ["PakTransfer"] = "Transfer Pak",
            ["SkinN64Charcoal"] = "N64 Anthrazitgrau",
            ["SkinN64FuntasticGrape"] = "Funtastic Traubenviolett",
            ["SkinN64FuntasticIce"] = "Funtastic Eisblau",
            ["SkinN64FuntasticJungle"] = "Funtastic Dschungelgrün",
            ["SkinN64FuntasticFire"] = "Funtastic Feuerorange",
            ["SkinN64FuntasticWatermelon"] = "Funtastic Wassermelonenrot",
            ["SkinN64FuntasticSmoke"] = "Funtastic Rauchschwarz",
            ["SkinN64PikachuBlue"] = "Pikachu N64 Blau",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD Anthrazit-Laufwerk",
            ["SkinN64DdRandnetBlue"] = "64DD Randnet-Blau",
            ["SkinN64DdDevAmber"] = "64DD Entwickler-Bernstein",
            ["SkinN64DdFzeroRed"] = "64DD F-Zero Karmesin",
            ["SkinN64DdMarioArtist"] = "64DD Mario Artist Studio",
            ["SkinN64DdBrushedTitanium"] = "64DD Gebürstetes Titan",
            ["SkinN64DdGoldEdition"] = "64DD Meisterschafts-Gold",
            ["SkinN64DdTransparentCrystal"] = "64DD Kristallklar",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue Klassisches Schiefergrau",
            ["SkinIqueGlacierWhite"] = "iQue Gletscherweiß",
            ["SkinIqueJadeEmerald"] = "iQue Jade-Smaragd",
            ["SkinIqueCrimsonDragon"] = "iQue Purpurdrache",
            ["SkinIqueCobaltBlue"] = "iQue Kobaltblau",
            ["SkinIqueCarbonPro"] = "iQue Carbon Pro",
            ["SkinIqueGoldEdition"] = "iQue Gold-Edition",
            ["SkinIqueTransparentCrystal"] = "iQue Kristallklar",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 Arcade-Rot",
            ["SkinAleck64CyberNavy"] = "Aleck 64 Cyber-Marineblau",
            ["SkinAleck64NeoSteel"] = "Aleck 64 Neo-Stahl",
            ["SkinAleck64AmberCrt"] = "Aleck 64 Bernstein-CRT",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 Smaragd-Kabinett",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 Mitternachtsschwarz",
            ["SkinAleck64GoldEdition"] = "Aleck 64 Gold-Edition",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 Kristall-Kabinett",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "CLOUD",
            ["BtnDelete"] = "Löschen",
            ["ConfirmDeleteTitle"] = "Spiel von der Festplatte löschen?",
            ["ConfirmDeleteMsgFmt"] = "Die Datei \"{1}\" ({0}) wird dauerhaft von der Festplatte gelöscht. Deine Spielstände bleiben erhalten.",
            ["CtxDeleteGame"] = "Spiel löschen...",
            ["CtxOpenFolder"] = "Ordner öffnen",
            ["ErrDeleteCloudBlocked"] = "Cloud-Spiele aus STORM GAMES WORLD können nicht von der Festplatte gelöscht werden.",
            ["OptSgwDirectPlay"] = "Direktstart von Spielen aus STORM GAMES WORLD (ohne manuellen Download)",
            ["SgwStreamLaunchingTitle"] = "Spiel wird aus STORM GAMES WORLD geladen...",
            ["ToastGameDeletedFmt"] = "Spiel gelöscht: {0}",
            ["RemovableDrivesLabel"] = "Wechseldatenträger (USB / microSD):",
        },

        ["fr"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "Raccourcis manette (XInput)",
            ["KeySlotPrevLabel"] = "Emplacement precedent",
            ["KeySlotNextLabel"] = "Emplacement suivant",
            ["KeyVolUpLabel"] = "Augmenter le volume",
            ["KeyVolDownLabel"] = "Baisser le volume",
            ["SetPressGamepadWait"] = "Appuyez sur bouton/stick...",
            ["SetResetGamepadHotkeysBtn"] = "Reinitialiser raccourcis manette",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Émulateur Nintendo 64, Nintendo 64DD, Nintendo iQue Player et Seta Aleck 64",

            ["MenuFile"] = "Fichier",

            ["MenuEmulation"] = "Émulation",

            ["MenuSkins"] = "Skins et Overlays",

            ["MenuSettings"] = "Paramètres",

            ["MenuHelp"] = "Aide",

            ["MenuOpenRom"] = "Ouvrir une ROM...",

            ["MenuScanFolder"] = "Ajouter un dossier de jeux...",

            ["MenuRescanLibrary"] = "Réanalyser la bibliothèque",

            ["MenuExit"] = "Quitter",

            ["MenuResume"] = "Reprendre",

            ["MenuPause"] = "Pause (Esc)",

            ["MenuReset"] = "Réinitialiser la console",

            ["MenuQuickSave"] = "Sauvegarde rapide",

            ["MenuQuickLoad"] = "Chargement rapide",

            ["MenuCheckUpdates"] = "Vérifier les mises à jour...",

            ["MenuAbout"] = "À propos de STORM N64",

            ["LaunchGame"] = "Lancer le jeu",

            ["ActionClose"] = "Fermer",

            ["ActionCancel"] = "Annuler",

            ["TrayReady"] = "Prêt",

            ["TrayOpenWindow"] = "Ouvrir la fenêtre principale",

            ["TrayContinue"] = "Reprendre le jeu",

            ["TrayPause"] = "Mettre en pause",

            ["TraySettings"] = "Paramètres",

            ["TrayExit"] = "Quitter",

            ["SettingsSavedMsg"] = "Configuration enregistrée",

            ["SearchLibraryPlaceholder"] = "Rechercher des jeux...",

            ["SearchSettingsPlaceholder"] = "Rechercher dans les paramètres...",

            ["SaveSettingsBtn"] = "Enregistrer",

            ["TabCoreOpt"] = "Système",

            ["TabVideo"] = "Vidéo",

            ["TabCoversBadges"] = "Bibliotheque et pochettes",

            ["TabMultiplayer"] = "Peripheriques (4P / Rumble Pak / 64DD)",

            ["TabAudio"] = "Audio",

            ["TabSkins"] = "Skins 3D et Overlays",

            ["TabInput"] = "Entrée",

            ["TabRA"] = "RetroAchievements",

            ["TabThemes"] = "Général",

            ["SecCoversTitle"] = "Sources de jaquettes (Désactivé par défaut)",

            ["SecBadgesTitle"] = "Badges des cartes",

            ["OptLibretroCovers"] = "Afficher les jaquettes Libretro (index N64 / 64DD)",

            ["OptRaCovers"] = "Badges RetroAchievements (par hachage ROM)",

            ["OptPlatformBadge"] = "Afficher le badge plateforme (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "Afficher le badge région (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "Afficher les badges matériel (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "Afficher le badge trophée RetroAchievements",

            ["BtnClearCoverCache"] = "Vider le cache des jaquettes",

            ["BtnFetchCoversNow"] = "Télécharger les jaquettes manquantes",

            ["OptProfileTitle"] = "Mode de performance",

            ["OptLite"] = "Léger (Anciens PC / Économie)",

            ["OptBalanced"] = "Équilibré (Recommandé)",

            ["OptPerformance"] = "Performance (PC modernes)",

            ["OptAccuracy"] = "Haute précision (Précision cyclique)",

            ["MpSectionTitle"] = "Peripheriques N64 & Coop: 4P Controllers, Rumble Pak & 64DD",

            ["MpDisconnected"] = "Déconnecté",

            ["MpModeLoopback"] = "Lien local Loopback",

            ["MpBtnConnect"] = "Démarrer / Connecter",

            ["MpBtnDisconnect"] = "Déconnecter",

            ["MpBtnScanLan"] = "Scanner les salles LAN / Wi-Fi",

            ["RaCenterTitle"] = "CENTRE RETROACHIEVEMENTS",

            ["RaTestConn"] = "Tester la connexion",

            ["RaRefreshProfile"] = "Actualiser profil et points",

            ["RaSyncQueue"] = "Synchroniser la file hors ligne",

            ["RaAccountSettings"] = "Compte et connexion",

            ["RaOpenWeb"] = "Ouvrir sur RetroAchievements.org",

            ["RaFilterAll"] = "Tous",

            ["RaFilterUnlocked"] = "Débloqués",

            ["RaFilterLocked"] = "Verrouillés",

            ["RaFilterMissable"] = "Manquables",

            ["RaFilterLeaderboards"] = "Classements",

            ["PauseBadge"] = "EN PAUSE",

            ["PauseTabSlots"] = "Sauvegardes (10)",

            ["PauseTabSkins"] = "Skin et Overlay",

            ["PauseTabVideo"] = "Vidéo et puissance",

            ["PauseTabAudio"] = "Mixeur audio",

            ["PauseTabLink"] = "Réseau / Link",

            ["PauseTabSensors"] = "Capteurs et coeur",

            ["PauseTabRam"] = "Chercheur RAM",

            ["PauseExitLib"] = "Quitter vers la bibliothèque",

            ["UpdateCheckingTitle"] = "Recherche de mises à jour...",

            ["UpdateCheckingSubtitle"] = "Interrogation de GitHub Releases API (ReiKatari/STORM_N64) et du miroir STORM GAMES WORLD...",

            ["UpdateAvailableTitle"] = "Mise à jour disponible",

            ["UpdateCurrentLabel"] = "Actuelle",

            ["UpdateNewLabel"] = "Nouvelle",

            ["UpdateWhatsNewLabel"] = "Nouveautés :",

            ["UpdateNowBtn"] = "Mettre à jour maintenant",

            ["UpdateRemindLaterBtn"] = "Rappeler plus tard",

            ["UpdateSkipVersionBtn"] = "Ignorer la version",

            ["UpdateOpenPageBtn"] = "Ouvrir la page de version",

            ["UpdatePreparing"] = "Préparation du téléchargement...",

            ["UpdateUpToDateTitle"] = "Application à jour",

            ["UpdateUpToDateMsg"] = "Vous utilisez la dernière version STORM N64 {0} (source : {1}).",

            ["UpdateErrorTitle"] = "Échec de la vérification",

            ["UpdateErrorDefault"] = "Impossible de récupérer les informations de mise à jour.",

            ["UpdateErrorDownload"] = "Échec du téléchargement ou de la vérification du fichier.",

            ["UpdateRetryBtn"] = "Réessayer",

            ["UpdateOkBtn"] = "OK",

            ["UpdateSizeMbFmt"] = "{0:F1} Mo",

            ["UpdateSpeedMbFmt"] = "{0:F1} Mo/s",

            ["RomFoldersTitle"] = "Dossiers de ROM (Bibliothèque)",

            ["RomFoldersDesc"] = "Le dossier roms intégré et les répertoires standard sont également analysés automatiquement.",

            ["BtnAddFolder"] = "Dossier ROM",

            ["BtnRemoveFolder"] = "Supprimer",

            ["RomFoldersEmpty"] = "Aucun dossier de ROM personnalisé ajouté.",

            ["BtnBrowse"] = "Parcourir",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "Préréglage de qualité FSR :",

            ["FsrQuality0"] = "AA Natif (100%)",

            ["FsrQuality1"] = "Super Qualité (80%)",

            ["FsrQuality2"] = "Qualité (67%)",

            ["FsrQuality3"] = "Équilibré (59%)",

            ["FsrQuality4"] = "Performances (50%)",

            ["FsrQuality5"] = "Ultra Performances (33%)",

            ["FsrSharpnessLabel"] = "Netteté FSR RCAS:",

            ["Depth3dSection"] = "Profondeur 3D, effets et couleurs",

            ["Depth3dModeLabel"] = "Mode de profondeur 3D :",

            ["Depth3dMode0"] = "Désactivé",

            ["Depth3dMode1"] = "Parallaxe 3D (fenêtre de profondeur)",

            ["Depth3dMode2"] = "Anaglyphe 3D stéréoscopique (rouge / cyan)",

            ["Depth3dMode3"] = "3D stéréoscopique côte à côte (XR / VR)",

            ["Depth3dStrengthLabel"] = "Intensité de la profondeur 3D :",

            ["FrameGenToggle"] = "Génération d'images (60 -> 120 FPS)",

            ["FrameGenNote"] = "Interpolation intermédiaire optionnelle pour écrans 120 Hz (+~16.7 ms de latence d'entrée). Compatible RetroAchievements Hardcore.",

            ["GpuRendererLabel"] = "Moteur de rendu:",

            ["GpuMinReqLabel"] = "Minimum : OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "Catalogue",

            ["NavLibrary"] = "Bibliothèque",

            ["NavFavorites"] = "Favoris",

            ["NavRecent"] = "Récents",

            ["NavSkins"] = "Coques 3D",

            ["NavAchievements"] = "Succès",

            ["NavSettings"] = "Paramètres",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "Catalogue officiel de jeux et traductions Nintendo 64 / 64DD / iQue / Aleck 64",

            ["CatalogSearchPlaceholder"] = "Rechercher des jeux et traductions...",

            ["CatalogRefreshBtn"] = "Actualiser",

            ["CatalogFolderLabel"] = "Dossier de téléchargement :",

            ["CatalogRegionAll"] = "Toutes régions",
            ["CatalogSourceInstalled"] = "Installés",
            ["CatalogSourceOtherTeams"] = "Autres équipes",
            ["HudRewindSpeedFmt"] = "Rembobiner ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "RETOUR",
            ["HudFfSpeedTitle"] = "VITESSE",
            ["HudFfMaxLabel"] = "MAX",
            ["HudRewindEmpty"] = "Aucune image à rembobiner",
            ["CatalogFilterAll"] = "Tout",

            ["CatalogFilterTranslations"] = "Traductions",

            ["CatalogFilterUpdatesFmt"] = "Mises à jour ({0})",

            ["CatalogDownloadBtn"] = "Télécharger",

            ["CatalogUpdateFmt"] = "Mettre à jour ({0} -> {1})",

            ["CatalogUpdateBtn"] = "Mettre à jour",

            ["CatalogTranslateBtn"] = "Télécharger traduction (RUS)",

            ["CatalogInstalledBadge"] = "Installé",

            ["CatalogUpdateTooltip"] = "Toutes les sauvegardes (.sav), états, .raprog, codes et favoris sont migrés automatiquement et l ancien fichier est supprimé.",

            ["CatalogCancelBtn"] = "Annuler",

            ["CatalogEmptyMsg"] = "Aucun jeu trouvé. Cliquez sur Actualiser ou modifiez le filtre.",

            ["CatalogLoadingMsg"] = "Chargement du catalogue STORM GAMES WORLD...",

            ["CatalogDownloadingFmt"] = "Téléchargement : {0}",

            ["CatalogDoneMsgFmt"] = "Terminé : {0}",

            ["BtnUpdateFromSgw"] = "Mettre à jour depuis STORM GAMES WORLD",

            ["BadgeUpdatePrefix"] = "MAJ",

            ["UpdateSourceLabel"] = "Source de téléchargement",

            ["DefaultUpdateSourceSetting"] = "Source de mise à jour par défaut :",

            ["AutoCheckGameUpdatesSetting"] = "Vérification en arrière-plan des mises à jour de jeux et traductions (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "Les sauvegardes (.sav), états, codes et favoris sont migrés automatiquement.",

            ["CatalogMetaTitle"] = "Titre du jeu:",

            ["CatalogMetaRegion"] = "Région:",

            ["CatalogMetaVersion"] = "Version :",

            ["CatalogMetaCodeName"] = "Nom de code:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "Traducteur:",

            ["CatalogMetaTranslationVersion"] = "Version de traduction:",

            ["CatalogMetaSize"] = "Taille:",

            ["CatalogNotesShow"] = "Afficher les notes de traduction",

            ["CatalogNotesHide"] = "Masquer les notes de traduction",

            ["CatalogHttp404Error"] = "Fichier manquant ou temporairement indisponible sur le serveur (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "{0} mises à jour de jeux disponibles sur STORM GAMES WORLD",

            ["CatalogBannerOpenUpdates"] = "Ouvrir",

            ["CatalogReasonRusAvailable"] = "Traduction russe disponible",

            ["CatalogReasonTransUpdate"] = "Mise à jour de traduction disponible",

            ["CatalogReasonNewVersion"] = "Nouvelle version ROM disponible",

            ["CatalogTransTypeTextAndTextures"] = "Texte et textures",

            ["CatalogTransTypeTextOnly"] = "Texte uniquement",

            ["CatalogTransTypeTextAndVoice"] = "Texte et doublage",

            ["CatalogTransTypeFull"] = "Traduction complète",

            ["CatalogTransTypeVoice"] = "Doublage",

            ["CatalogTransTypeSubtitles"] = "Sous-titres",

            ["FsrInterlockLiteBanner"] = "Profil Léger (Anciens PC) actif - AMD FSR 3 et la génération d'images (60 -> 120 FPS) sont verrouillés",

            ["FsrInterlockSwitchBalancedBtn"] = "Passer en Équilibré",

            ["FsrInterlockShaderBanner"] = "Shader personnalisé actif (.slangp : {0}) - AMD FSR intégré est désactivé",

            ["FsrInterlockResetShaderBtn"] = "Réinitialiser le shader (.slangp)",

            ["FsrInterlockActiveFsr1"] = "Actif : AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "Actif : AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "Génération d'images 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "Sélectionnez le filtre AMD FSR 1 ou AMD FSR 3 pour régler la netteté et les préréglages",

            ["FsrInterlockRequiresFsrHint"] = "Disponible uniquement avec AMD FSR 1 ou AMD FSR 3 sélectionné",

            ["FsrInterlockControlsShaderDisabled"] = "Désactivé : un shader personnalisé (.slangp) est actif",

            ["FsrInterlockFrameGenLockReason"] = "Verrouillé dans le profil Léger (Anciens PC). Passez en Équilibré pour activer 60 -> 120 FPS.",

            ["FsrInterlockFsr3LockHint"] = "AMD FSR 3 est verrouillé dans le profil Léger (utilisez Bilinear ou AMD FSR 1).",

            ["FsrInterlockFsr3RejectedMsg"] = "AMD FSR 3 est indisponible dans le profil Léger - rétabli sur Bilinear.",

            ["FsrInterlockLockedTag"] = "Verrouillé",

            ["ModFilterAll"] = "Tous les mods",

            ["SystemLcdFilterLabel"] = "Filtre LCD système :",

            ["UpscalingAlgorithmLabel"] = "Algorithme de mise à l'échelle :",

            ["FilterNearest"] = "Aucun (Nearest)",

            ["FilterBilinear"] = "Linéaire",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "Sous-pixels LCD",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "Scanlines",

            ["FilterSharpBilinear"] = "Bilinéaire net",

            ["UnitMb"] = "Mo",

            ["UnitKb"] = "Ko",

            ["UnitBytes"] = "octets",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "images",

            ["UnitPts"] = "pts",

            ["CommonError"] = "Erreur",

            ["SizeMbFmt"] = "{0:0.1} Mo",

            ["SizeKbFmt"] = "{0:0} Ko",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} Mo",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "Prêt",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "Cœur unifié STORM N64 prêt",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "Configuration enregistrée",

            ["UiSelectOrDropRom"] = "Sélectionnez un jeu ou déposez un fichier ROM dans la fenêtre",

            ["UiLaunchFailedFmt"] = "Échec du lancement de {0}",

            ["UiRaSummaryFmt"] = "RetroAchievements : {0} ({1}/{2} | {3} pts)",

            ["UiUnsupportedFileFmt"] = "Fichier non pris en charge ou corrompu : {0}",

            ["MainCoresVersionFmt"] = "Cœur unifié STORM N64 | Version storm_n64_core : {0}",

            ["AboutOpenSourceDesc"] = "Logiciel 100% gratuit et open source (MPL-2.0) : sans pub, abonnement ni télémétrie.",

            ["PrivacyPolicyLink"] = "Politique de confidentialité",

            ["ThirdPartyLicensesLink"] = "Licences tierces",

            ["DialogRomFilterName"] = "ROMs Nintendo 64 / 64DD / iQue / Aleck 64",

            ["BentoHardwareHeader"] = "CŒURS ACTIFS & HABILLAGES 3D",

            ["BentoCoreNotLoaded"] = "Cœur non chargé",

            ["BentoCoresPrefix"] = "Cœurs :",

            ["SetSecStormCoreCompiler"] = "STORM CORE et STORM COMPILER",

            ["SetEnableStormCompiler"] = "Activer STORM COMPILER (Accélération VR4300/RDP + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "Mode STORM COMPILER:",

            ["StormCompilerModeBalanced"] = "Equilibre",

            ["StormCompilerModePerformance"] = "Performances",

            ["StormCompilerModeMaximum"] = "Maximum (Rec.)",

            ["StormCompilerOffLabel"] = "Désactivé (Scalaire)",

            ["BentoCompilerPrefix"] = "Compilateur:",

            ["SetSecPerformanceTiming"] = "Performance, timing et rembobinage",

            ["SetSecCoreBios"] = "Region & Disques 64DD",

            ["BentoConfigureSkinsBtn"] = "Configurer habillages 3D & calques",

            ["HeroViewFullCoverTip"] = "Cliquer pour afficher la jaquette en plein écran",

            ["HeroEmptyTitle"] = "Sélectionnez un jeu ou glissez une ROM",

            ["HeroDesc"] = "Prend en charge Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64, skins 3D et patchs IPS/UPS/BPS.",

            ["HeroLaunchGame"] = "Lancer le jeu",

            ["HeroGameDetails"] = "Propriétés du jeu",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - Prêt à lancer",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = "Deposez un fichier .z64, .n64, .v64, .ndd, .wad, .u3, .zip ou .7z ici ou choisissez un dossier.",

            ["HeroMetaFmt"] = "Code : {0} | {1} | CRC32 : {2}",

            ["HeroPlaysWithCoverFmt"] = "Lancements : {0} | Cliquez sur la jaquette pour zoomer.",

            ["HeroPlaysNoCoverFmt"] = "Lancements : {0} | Ouvrez les propriétés pour gérer codes et sauvegardes.",

            ["FilterAll"] = "Tous les jeux",

            ["FilterFavorites"] = "Favoris",

            ["FilterWithAchievements"] = "Avec succès",

            ["ViewTable"] = "Tableau",

            ["ViewGrid"] = "Grille",

            ["PickRomFolderTitle"] = "Choisir le dossier de jeux Nintendo 64 / 64DD / iQue / Aleck 64",

            ["FolderAddedFmt"] = "Dossier ajouté : {0}",

            ["ColPlatform"] = "PLATEFORME",

            ["ColGameTitle"] = "TITRE DU JEU",

            ["ColRegion"] = "RÉGION",

            ["ColCode"] = "CODE",

            ["ColSize"] = "TAILLE",

            ["ColPlays"] = "LANCEMENTS",

            ["ColLastPlayed"] = "DERNIER LANCEMENT",

            ["InspectorTitle"] = "INSPECTEUR DE CARTOUCHE",

            ["InspectorSelectGame"] = "Sélectionner un jeu",

            ["InspectorQuickSlots"] = "EMPLACEMENTS RAPIDES (1..4)",

            ["InspectorSystemProfile"] = "PROFIL SYSTÈME",

            ["InspectorActiveCore"] = "Cœur actif :",

            ["InspectorSkin"] = "Habillage 3D :",

            ["InspectorOverlay"] = "Calque :",

            ["InspectorBtnProps"] = "Propriétés",

            ["InspectorBtnCheats"] = "Codes",

            ["InspectorBtnSaves"] = "Sauvegardes",

            ["InspectorSelectInList"] = "Sélectionnez un jeu dans la liste",

            ["SlotEmptyWord"] = "Vide",

            ["SlotNumberFmt"] = "Emplacement {0}",

            ["SlotEmptyLabel"] = "Emplacement vide",

            ["CmdSearchHint"] = "Saisissez une commande ou un jeu...",

            ["CmdEscHint"] = "ESC pour fermer",

            ["CmdLaunchTitle"] = "Lancer le jeu sélectionné",

            ["CmdLaunchSub"] = "Lancer la ROM Nintendo 64 / 64DD / iQue / Aleck 64 active immediatement",

            ["CmdSkinsTitle"] = "Habillages 3D & calques",

            ["CmdSkinsSub"] = "70 skins 3D uniques et boutons pour les 7 plateformes N64",

            ["CmdSettingsTitle"] = "Ouvrir les paramètres",

            ["CmdSettingsSub"] = "Cœur unifié STORM N64, filtres vidéo, mixeur audio & entrées",

            ["CmdRescanTitle"] = "Réanalyser les dossiers de jeux",

            ["CmdRescanSub"] = "Rechercher les fichiers .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z",

            ["CmdCheckUpdatesTitle"] = "Vérifier les mises à jour",

            ["CmdCheckUpdatesSub"] = "Vérification double miroir GitHub et STORM GAMES WORLD",

            ["CoverAutoLoading"] = "Chargement depuis Libretro Thumbnails...",

            ["CoverAutoDisabled"] = "Téléchargement auto désactivé. Cliquez sur « Télécharger ».",

            ["CoverDownloadBtn"] = "Télécharger la jaquette",

            ["CoverRefreshBtn"] = "Actualiser la jaquette",

            ["CoverSearching"] = "Recherche de la jaquette...",

            ["CoverNotFoundLibretro"] = "Jaquette introuvable dans Libretro Thumbnails.",

            ["DropImportTitle"] = "DÉPOSEZ LES FICHIERS POUR LANCER & IMPORTER",

            ["DropImportSub"] = "Prend en charge .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z et dossiers",

            ["RomDetailsTabInfo"] = "Infos cartouche",

            ["RomDetailsTabSaves"] = "Sauvegardes (10 empl.)",

            ["RomFieldTitle"] = "Titre du jeu :",

            ["RomFieldFile"] = "Fichier :",

            ["RomFieldExtension"] = "Extension :",

            ["RomFieldPlatform"] = "Plateforme :",

            ["RomFieldHeader"] = "En-tête ROM :",

            ["RomFieldCode"] = "Code jeu :",

            ["RomFieldRegion"] = "Région :",

            ["RomFieldSize"] = "Taille :",

            ["RomFieldRaHash"] = "Empreinte RetroAchievements :",

            ["RomFieldSavSave"] = "Sauvegarde cartouche (.sav) :",

            ["RomFieldSavSize"] = "Taille .sav :",

            ["RomSavNotCreated"] = "Pas encore créé",

            ["CheatsHardcoreLocked"] = "Mode Hardcore RetroAchievements actif : codes bloqués.",

            ["CheatsNoneAdded"] = "Aucun code ajouté.",

            ["CheatNamePlaceholder"] = "Nom du code",

            ["CheatCodePlaceholder"] = "Code (GameShark, ActionReplay ou GameGenie)",

            ["BtnAddCheatCode"] = "Ajouter un code",
            ["BtnAddToCheatCode"] = "Ajouter au code",
            ["FilterAllPlatforms"] = "Toutes les plateformes",

            ["BootInitCore"] = "Initialisation du cœur et habillage 3D...",

            ["BootCoreSkipHintFmt"] = "Coeur : {0} | 60 Hz | Cliquer pour passer",

            ["SkinNoneUpper"] = "SANS HABILLAGE",

            ["SkinNoneLabel"] = "Sans habillage",

            ["HudSkinBtn"] = "Habillage 3D",

            ["HudOverlayBtn"] = "Calque boutons",

            ["HudRewindBtn"] = "Rembobiner",

            ["HudFastForwardFmt"] = "Avance rapide ({0:0.#}x)",

            ["HudFullscreenBtn"] = "Plein écran (F11)",

            ["HudSaveStateBtn"] = "Sauvegarder (F5)",

            ["HudLoadStateBtn"] = "Charger (F8)",

            ["HudScreenshotBtn"] = "Capture (F12)",

            ["HudPauseBtn"] = "Pause (Échap)",

            ["HudExitBtn"] = "Quitter",

            ["HudRumbleSuffix"] = " | Vibration",

            ["HudRewindDone"] = "Rembobinage effectué",

            ["HudScreenshotSavedFmt"] = "Capture enregistrée : {0}",

            ["HudScreenshotErrFmt"] = "Erreur de capture : {0}",

            ["PauseEscResume"] = "ESC - Reprendre",

            ["PauseBtnResume"] = "Reprendre",

            ["PauseBtnRewind"] = "Rembobiner",

            ["PauseBtnReset"] = "Réinitialiser",

            ["PauseBtnExitLib"] = "Quitter vers la bibliothèque",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS HARDCORE",

            ["PauseSaveBtn"] = "Sauvegarder",

            ["PauseLoadBtn"] = "Charger",

            ["PauseActivePlatFmt"] = "Plateforme active : {0}",

            ["PausePatchesTitle"] = "Patchs ROM",

            ["PauseApplyPatchBtn"] = "Appliquer un patch IPS/UPS/BPS...",

            ["PausePickPatchTitle"] = "Choisir un fichier patch (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "Gestionnaire de codes",

            ["RamTapNewSearch"] = "Cliquez sur « Nouvelle recherche » pour capturer la RAM",

            ["RamBtnNewSearch"] = "Nouvelle recherche",

            ["RamRegionLabel"] = "Zone mémoire :",

            ["RamSizeLabel"] = "Taille valeur :",

            ["Ram8Bit"] = "8 bits (1 octet)",

            ["Ram16Bit"] = "16 bits (2 octets)",

            ["Ram32Bit"] = "32 bits (4 octets)",

            ["RamSearchValueHint"] = "Valeur recherchée",

            ["RamWriteValueHint"] = "Valeur à écrire",

            ["RamSnapshotFmt"] = "Capture créée : {0} adresses",

            ["RamEq"] = "Égal",

            ["RamGt"] = "Supérieur",

            ["RamLt"] = "Inférieur",

            ["RamInc"] = "Augmenté",

            ["RamDec"] = "Diminué",

            ["RamHitRowFmt"] = "{0}  |  Actuel : {1} (0x{2:X})",

            ["RamBtnWrite"] = "Écrire",

            ["RamWroteFmt"] = "{0} écrit à l'adresse {1}",

            ["RamMatchesFmt"] = "Correspondances : {0}",

            ["CoreConsoleReset"] = "Console réinitialisée",

            ["CoreSlowdownHardcoreBlocked"] = "Ralenti désactivé en mode Hardcore",

            ["CoreStepHardcoreBlocked"] = "Avance image par image désactivée en Hardcore",

            ["CorePatchHardcoreBlocked"] = "Application de patchs en jeu désactivée en Hardcore",

            ["CorePatchAppliedFmt"] = "Patch appliqué : {0}",

            ["CoreStateSavedFmt"] = "État sauvegardé dans l'emplacement {0}",

            ["CoreStateLoadedFmt"] = "État chargé depuis l'emplacement {0}",

            ["CoreLoadHardcoreBlocked"] = "Chargement d'états désactivé en Hardcore",

            ["CoreRewindHardcoreBlocked"] = "Rembobinage désactivé en Hardcore",

            ["CoreLinkTimeoutFmt"] = "Délai dépassé : {0}:{1}",

            ["CoreLinkActiveFmt"] = "Liaison active : {0}",

            ["CoreLinkErrorFmt"] = "Erreur liaison ({0}) : {1}",

            ["CoreLinkDisconnected"] = "Liaison déconnectée",

            ["CoreRamHardcoreBlocked"] = "Recherche RAM désactivée en Hardcore",

            ["CoreWriteRamHardcoreBlocked"] = "Écriture mémoire désactivée en Hardcore",

            ["CoreHardcoreActivated"] = "Mode Hardcore activé : console réinitialisée, codes et chargement bloqués",

            ["CoreSwitchedCasual"] = "Basculé en mode Détente (sans réinitialisation)",

            ["CoreAchFallbackFmt"] = "Succès #{0}",

            ["CoreChallengeFallbackFmt"] = "Défi #{0}",

            ["CoreLbFallbackFmt"] = "Classement #{0}",

            ["CheatDefaultName"] = "Code",

            ["GpuBackendAuto"] = "Auto (Vulkan -> OpenGL/ANGLE -> Logiciel, min. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "Skia CPU logiciel (min. OpenGL 3.0 / Vulkan 1.0 pour GPU)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (min. OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements : connectez-vous dans Paramètres -> RetroAchievements",

            ["RaUiConnecting"] = "Connexion à retroachievements.org...",

            ["RaUiRefreshFailed"] = "Échec d'actualisation du profil",

            ["RaUiTestingServer"] = "Test du serveur RetroAchievements...",

            ["RaUiSyncingQueue"] = "Synchronisation de la file hors ligne...",

            ["RaUiSyncedQueueFmt"] = "Synchronisé : {0} | En attente : {1}",

            ["RaUiLibraryGamesHeader"] = "JEUX DE LA BIBLIOTHÈQUE - CLIQUER POUR VOIR LES SUCCÈS",

            ["RaUiNoGames"] = "Aucun jeu dans la bibliothèque.",

            ["RaUiPendingHash"] = "Empreinte en attente",

            ["RaUiInspectBtn"] = "Voir ->",

            ["RaUiConnectedFmt"] = "Connecté : {0}",

            ["RaUiNotConnected"] = "Non connecté (Paramètres -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "Hardcore : {0} pts  |  Détente : {1} pts  |  Rang : #{2}  |  File : {3}",

            ["RaUiPointsZero"] = "Points : 0 pts",

            ["RaUiModeHardcoreLong"] = "Mode : Hardcore (chargement, rembobinage, codes, RAM, overclock & ralenti désactivés)",

            ["RaUiModeCasualLong"] = "Mode : Détente (standard)",

            ["RaUiSignInFirst"] = "Connectez-vous d'abord à RetroAchievements dans les Paramètres.",

            ["RaUiLoadingForGameFmt"] = "Chargement des succès pour {0}...",

            ["RaUiGameLoadedFmt"] = "{0} : {1}/{2} ({3}/{4} pts) | {5} classements",

            ["RaUiNoSetHashFmt"] = "Aucun jeu RetroAchievements officiel trouvé pour {0} ({1}).",

            ["RaUiSelectedHeader"] = "SUCCÈS & CLASSEMENTS DU JEU SÉLECTIONNÉ",

            ["RaUiSelectAnyHint"] = "Sélectionnez ou lancez un jeu pour voir les succès Hardcore/Détente et classements.",

            ["RaUiNoLeaderboards"] = "Aucun classement disponible pour ce jeu.",

            ["RaUiMissableTag"] = " [MANQUABLE]",

            ["RaUiChallengeTag"] = " [DÉFI ACTIF]",

            ["RaBadgeLocked"] = "VERROUILLÉ",

            ["RaBadgeHardcore"] = "HARDCORE",

            ["RaBadgeCasual"] = "DÉTENTE",

            ["RaBannerHardcore"] = "RetroAchievements - Hardcore",

            ["RaBannerCasual"] = "RetroAchievements - Détente",

            ["RaTrophyUnlockedFmt"] = "TROPHÉE DÉBLOQUÉ [{0}] (+{1} pts)",

            ["RaChallengeManyFmt"] = "Défi actif ({0}) : {1}",

            ["RaChallengeSingleFmt"] = "Défi actif : {0}",

            ["RaLbBannerFmt"] = "Classement : {0}",

            ["RaLbSubmittedFmt"] = "Score envoyé : {0} ({1})",

            ["RaLbCanceledFmt"] = "Classement annulé : {0}",

            ["RaSvcLoggedOut"] = "Déconnecté de RetroAchievements.",

            ["RaSvcCredsReq"] = "Saisissez vos identifiants RetroAchievements.",

            ["RaSvcConnectedFmt"] = "Connecté : {0} | Hardcore : {1} pts | Détente : {2} pts",

            ["RaSvcLoginError"] = "Échec de connexion",

            ["RaSvcInvalidCreds"] = "Identifiants invalides",

            ["RaSvcNetErrFmt"] = "Erreur réseau RA : {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} ms) - {1} | Hardcore : {2} | Détente : {3}",

            ["RaSvcTokenRejectedFmt"] = "Jeton refusé ({0} ms)",

            ["RaSvcReachableFmt"] = "Serveur joignable ({0} ms) - Connectez-vous pour suivre les succès",

            ["RaSvcErrFmt"] = "Erreur : {0}",

            ["RaSvcProfileUpdatedFmt"] = "Profil mis à jour : {0} ({1} pts)",

            ["RaSvcGameFallbackFmt"] = "Jeu #{0}",

            ["RaSvcInsufficientData"] = "Données insuffisantes pour la session RetroAchievements.",

            ["RaSvcHashNotFoundFmt"] = "Jeu avec empreinte {0} introuvable dans RetroAchievements.",

            ["RaSvcRecognizedFmt"] = "Jeu reconnu ({0}), en attente du serveur RA.",

            ["RaSvcCheckErrFmt"] = "Erreur vérification RA : {0}",

            ["SgwMissingDownloadUrl"] = "URL de téléchargement manquante",

            ["SgwHtmlInsteadOfRom"] = "Le serveur a renvoyé du HTML au lieu d'une ROM",

            ["SgwExtractingArchive"] = "Extraction de l'archive...",

            ["SgwArchiveNoValidRom"] = "L archive ne contient pas de ROM N64 / 64DD / iQue / Aleck 64 valide",

            ["SgwStagedVerifyFailed"] = "Échec de vérification de la ROM téléchargée",

            ["SgwUnsafeDestName"] = "Nom de fichier de destination non sécurisé",

            ["SgwMigratingSaves"] = "Migration des sauvegardes...",

            ["SgwFinalVerifyFailed"] = "Échec de vérification finale de la ROM",

            ["SgwInspectFailed"] = "Impossible d'inspecter la ROM téléchargée",

            ["SgwUnexpectedRespFmt"] = "Type de réponse inattendu : {0}",

            ["SgwDownloadingShort"] = "Téléchargement...",

            ["StudioTitle"] = "STUDIO D'HABILLAGES 3D & CALQUES PAR SYSTÈME",

            ["StudioSubtitle"] = "Configurez le skin 3D, la bordure, les boutons et le shader independamment pour les 7 plateformes N64.",

            ["StudioPickSkinFmt"] = "CHOIX D'HABILLAGE 3D POUR {0}",

            ["StudioSkinDimmingLong"] = "Atténuation nocturne de l'habillage 3D",

            ["StudioOverlayProfileFmt"] = "PROFIL CALQUE & BOUTONS INDÉPENDANT POUR {0}",

            ["StudioOverlayLayoutLabel"] = "Disposition du calque :",

            ["StudioBtnStyleLabel"] = "Style des boutons :",

            ["StudioOverlayOpacityLabel"] = "Opacité du calque :",

            ["StudioOverlayScaleLabel"] = "Échelle des boutons :",

            ["StudioShowButtonsChk"] = "Afficher les boutons interactifs",

            ["StudioShowShouldersChk"] = "Afficher les boutons plateforme (64DD / Micro / Jeton)",

            ["StudioSeparateABChk"] = "Boutons A et B séparés",

            ["StudioAbSpacingLabel"] = "Espacement A / B (%) :",

            ["StudioOverlayPreviewHdr"] = "APERÇU DU CALQUE",

            ["StudioScreenShaderHdrFmt"] = "TAILLE, POSITION & SHADER RETROARCH POUR {0}",

            ["StudioPresetInsideSkin"] = "Dans l'habillage 3D",

            ["StudioPresetMaxAspect"] = "Maximum (Proportions)",

            ["StudioPresetFullscreen"] = "Plein écran (100%)",

            ["StudioPresetPixelPerfect"] = "Pixel-Perfect",

            ["StudioAutoHideSkinFs"] = "Masquer l'habillage 3D en plein écran",

            ["StudioCustomRectChk"] = "Activer taille et position personnalisées",

            ["StudioScreenW"] = "Largeur écran (%) :",

            ["StudioScreenH"] = "Hauteur écran (%) :",

            ["StudioScreenPosX"] = "Position X (centre %) :",

            ["StudioScreenPosY"] = "Position Y (centre %) :",

            ["StudioScreenRotLabel"] = "Rotation écran :",

            ["StudioDeg0"] = "0 degré",

            ["StudioDeg90"] = "90 degrés",

            ["StudioDeg180"] = "180 degrés",

            ["StudioDeg270"] = "270 degrés",

            ["StudioShaderOffBuiltin"] = "Désactivé (Intégré)",

            ["StudioShaderLabel"] = "Shader RetroArch (.slangp) :",

            ["StudioResetGeoBtn"] = "Réinitialiser la géométrie",

            ["SetSearchNotFoundFmt"] = "Aucun résultat pour « {0} ».",

            ["SetCpuCoresInfoFmt"] = "Cœurs CPU : {0} | OS 64 bits : {1} | Recommandé : {2}",

            ["SetHwAuto"] = "Détection auto",

            ["SetSkipBios"] = "Ignorer l'intro BIOS au lancement",

            ["SetRewindBlocked"] = "Activer le rembobinage (bloqué en Hardcore)",

            ["SetRewindEnable"] = "Rembobiner",

            ["SetRunAheadLabel"] = "Images d'avance (Run-Ahead) :",

            ["SetRewindBufLabel"] = "Taille du tampon de rembobinage :",

            ["SetFastForwardLabel"] = "Vitesse d'avance rapide :",
            ["SetRewindSpeedLabel"] = "Vitesse de rembobinage :",
            ["GamepadP1Label"] = "Joueur 1",
            ["GamepadP2Label"] = "Joueur 2",
            ["GamepadSwapPlayers"] = "Inverser Joueur 1 / Joueur 2",
            ["GamepadConnectedFmt"] = "Connectée (Manette #{0})",
            ["GamepadDisconnected"] = "Déconnectée",

            ["SetSecBiosFiles"] = "Fichiers BIOS 64DD (optionnel)",

            ["SetSecVidScale"] = "Résolution interne (1x..4x), mise à l'échelle et performances",

            ["SetVidInternalScale"] = "Résolution interne:",

            ["SetScale1xLong"] = "1x Natif (320x240)",

            ["SetScale1xShort"] = "1x Natif",

            ["SetUpscalerNearestDesc"] = "Nearest (Pixels nets)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (Lissage diagonal)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (Pixel-art classique)",

            ["SetUpscalerMmpxDesc"] = "MMPX Sharp (Contours nets)",

            ["SetUpscalerLcdDesc"] = "Sous-pixels LCD HD (Grille HD)",

            ["SetUpscalerCrtDesc"] = "CRT Scanlines HD (Lignes CRT HD)",

            ["SetCpuOverclockHardcore"] = "Overclock CPU (Hardcore 100%) :",

            ["SetCpuOverclockLabel"] = "Fréquence CPU (Overclock):",

            ["SetFrameSkipLabel"] = "Saut d\\'images:",

            ["SetFrameSkip0"] = "Désactivé (0)",

            ["SetFrameSkip1"] = "1 image",

            ["SetFrameSkip2"] = "2 images",

            ["SetFrameSkip3"] = "3 images",

            ["SetFrameSkip4"] = "4 images",

            ["SetSecVidColor"] = "Correction couleur, palettes N64 et overscan",

            ["SetColorModesLabel"] = "Mode de correction couleur :",

            ["SetColorOff"] = "Désactivée (RVB brut)",

            ["SetColorCurves"] = "Courbes précises (Correct Curves)",

            ["SetColorModBal"] = "Équilibre moderne (Balanced)",

            ["SetColorModBoost"] = "Dynamique moderne (Modern Boost)",

            ["SetColorReduce"] = "Contraste réduit",

            ["SetColorLow"] = "Faible contraste",

            ["SetColorModAcc"] = "Précision moderne (Modern Accurate)",

            ["SetVideoFilterLabel"] = "Filtre:",

            ["SetAspectModeLabel"] = "Mise à l'échelle de l'écran :",

            ["SetAspectKeep"] = "Conserver les proportions",

            ["SetAspectInt"] = "Entier (Pixel-Perfect)",

            ["SetAspectStretch"] = "Étirer sur la fenêtre",

            ["SetGhostingCheck"] = "Rémanence matrice LCD :",

            ["SetBoot3dCheck"] = "Afficher l'animation 3D au lancement (STORM)",

            ["SetDownloadingCovers"] = "Téléchargement des jaquettes manquantes...",

            ["SetCoverCacheClearedFmt"] = "Cache des jaquettes vidé ({0} fichiers)",

            ["MpUiStatusFmt"] = "État : {0}",

            ["MpUiActiveLineFmt"] = "Mode : {0} | Joueurs : {1} | Port : {2} | Ping : {3} ms",

            ["MpUiBannerDesc"] = "Configure Four Score 4 joueurs, pistolet Rumble Pak Port 2, insertion auto 64DD et monnayeur.",

            ["MpUiLinkModeLabel"] = "Mode de liaison :",

            ["MpUiRoomNameLabel"] = "Nom du salon :",

            ["MpUiPortLabel"] = "Port (Données / TCP) :",

            ["MpUiConnectingFmt"] = "Connexion : {0}...",

            ["MpUiStartedFmt"] = "Liaison démarrée : {0}",

            ["MpUiStartHint"] = "Lancez d'abord un jeu ou vérifiez l'IP/le port",

            ["MpUiScanningLan"] = "Analyse du réseau local (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "{0} salon(s) LAN trouvé(s)",

            ["MpUiNoRooms"] = "Aucun salon LAN actif trouvé",

            ["MpUiJoinArrow"] = "Rejoindre ->",

            ["AudSecDsp"] = "Audio 48000 Hz, filtre passe-haut & mixeur 6 canaux",

            ["AudHpLabel"] = "Filtre passe-haut :",

            ["AudHpOff"] = "Désactivé",

            ["AudHpAcc"] = "Précis (Accurate)",

            ["AudHpDc"] = "Supprimer composante continue",

            ["AudInterpLabel"] = "Interpolation audio :",

            ["AudInterpNear"] = "Plus proche (Nearest)",

            ["AudInterpLin"] = "Linéaire (Linear)",

            ["AudInterpHerm"] = "Hermite cubique (Haute qualité)",

            ["AudDrcLabel"] = "Contrôle dynamique du débit (DRC)",

            ["AudMuteLabel"] = "Muet (Mute)",

            ["AudMasterVolLabel"] = "Volume principal :",

            ["AudCh1"] = "Canal 1 : Flux AI principal (PCM G/D)",

            ["AudCh2"] = "Canal 2 : Synthèse vocale RSP",

            ["AudCh3"] = "Canal 3 : Musique et effets",

            ["AudCh4"] = "Canal 4 : Ambiance et dynamique",

            ["AudCh5"] = "Canal 5 : Tampon d'échantillons DMA",

            ["AudCh6"] = "Canal 6 : Réverbération et sub-basses",

            ["AudUiSoundsLabel"] = "Sons tactiles d'interface STORM",
            ["AudStereoPanoramaTitle"] = "Panorama stereo",
            ["AudStereoPanoramaOff"] = "Desactive",
            ["AudStereoPanoramaLevelFmt"] = "Niveau {0} / 12",
            ["TvCalTitle"] = "Calibration TV",
            ["TvCalDesc"] = "Neige blanche analogique CRT et mires de television classiques",
            ["TvCalOpenBtn"] = "Ouvrir la mire TV",
            ["TvCalBgToggle"] = "Activer en arriere-plan",
            ["TvCalHudHint"] = "Gauche/Droite - mire | Entree/Espace - HUD | Esc - quitter",
            ["TvModeOff"] = "Desactive",
            ["TvModeWhiteSnow"] = "Neige blanche",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "Barres EBU",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "Mire RCA Indian Head",

            ["SetSecSkins"] = "Habillages 3D & calques par système",

            ["SetSkinDimLabel"] = "Atténuation nocturne de l'habillage 3D",

            ["SetOpenStudioBtn"] = "Ouvrir le studio d'habillages 3D",

            ["SetSecKeyboard"] = "Raccourcis clavier (cliquez pour réassigner)",

            ["KeyUpLabel"] = "Croix : Haut",

            ["KeyDownLabel"] = "Croix : Bas",

            ["KeyLeftLabel"] = "Croix : Gauche",

            ["KeyRightLabel"] = "Croix : Droite",

            ["KeyALabel"] = "Bouton A",

            ["KeyBLabel"] = "Bouton B",

            ["KeyStartLabel"] = "Bouton Start",

            ["KeySelectLabel"] = "Bouton Select",

            ["KeyFfLabel"] = "Avance rapide",

            ["KeyRewindLabel"] = "Rembobinage",

            ["SetPressKeyWait"] = "Appuyez sur une touche...",

            ["SetSecXinput"] = "Manette XInput & capteurs cartouche",

            ["SetXinputStatusLabel"] = "État XInput :",

            ["SetXinputActive"] = "Pilote XInput actif (connectez une manette Xbox / compatible)",

            ["SetXinputUnavail"] = "XInput indisponible",

            ["SetXinputRumble"] = "Transmettre les vibrations cartouche à la manette XInput",

            ["SetRtcSync"] = "Utiliser l'horloge PC pour le RTC",

            ["SetTiltXLabel"] = "Capteur d'inclinaison Tilt X :",

            ["SetGyroZLabel"] = "Axe Gyro Z :",

            ["SetSecRaAccount"] = "Compte RetroAchievements (État & Points)",

            ["SetRaNotLinked"] = "Compte RetroAchievements non connecté",

            ["SetRaRankWord"] = "Rang :",

            ["SetRaLoginDesc"] = "Entrez vos identifiants RetroAchievements pour synchroniser les succès",

            ["SetRaUserLabel"] = "Nom d'utilisateur :",

            ["SetRaPassLabel"] = "Mot de passe (non enregistré) :",

            ["SetRaPassHint"] = "Entrez votre mot de passe RetroAchievements",

            ["SetRaBtnSignIn"] = "Se connecter à RetroAchievements",

            ["SetRaAuthorizing"] = "Authentification sur retroachievements.org...",

            ["SetRaBtnSignOut"] = "Se déconnecter",

            ["SetRaHardcoreLong"] = "Mode Hardcore (désactive chargement, rembobinage, codes, RAM, overclock & ralenti)",

            ["SetRaConfirmTitleMsg"] = "Passer de Détente à Hardcore en jeu réinitialisera la console et désactivera codes, chargement, rembobinage, RAM et overclock.",

            ["SetBtnConfirmRestart"] = "Confirmer & redémarrer",

            ["SetRaRichPres"] = "Statut d'activité Rich Presence (toujours actif en Hardcore)",

            ["SetRaEnableChk"] = "Activer RetroAchievements",

            ["SetRaEncoreChk"] = "Mode Encore (redéclencher les succès débloqués)",

            ["SetRaUnofficialChk"] = "Succès non officiels",

            ["SetRaNotifPopupsChk"] = "Notifications en jeu",

            ["SetRaLbEvalChk"] = "Évaluation classements (toujours active en Hardcore)",

            ["SetRaLbPopupsChk"] = "Afficher les notifications de classement",

            ["SetRaChallengeIndChk"] = "Indicateurs de progression & défis",

            ["SetSecThemes9"] = "Thème",

            ["SetSecAccents13"] = "Couleur d\\'accentuation",

            ["SetAccentByTheme"] = "Couleur du thème",

            ["SetSecFonts10"] = "Polices d'interface (10 préréglages)",

            ["SetSecLangUpdater"] = "Langue & mise à jour auto (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "Langue de l\\'application:",

            ["SetAutoCheckUpdatesChk"] = "Rechercher les mises à jour",

            ["SetBtnCheckUpdatesNow"] = "Rechercher les mises à jour",

            ["SetSecAboutOpenSource"] = "À propos et crédits",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - Logiciel 100% gratuit open source (MPL-2.0) : sans pub, abonnement ni télémétrie.",

            ["SetGithubSourceBtn"] = "Code source sur GitHub",

            ["AboutCreditsBody"] = "Moteur et plugins : Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\nGraphismes & tech : Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "Galerie de shaders et filtres",

            ["ShaderCatAll"] = "Tous",

            ["ShaderCatBuiltin"] = "Intégrés",

            ["ShaderCatFeatured"] = "Sélection",

            ["ShaderCatHandheld"] = "Matrice (LCD)",

            ["ShaderCatCrt"] = "CRT",

            ["ShaderCatPixel"] = "Pixel Art",

            ["ShaderCatUpscale"] = "Mise à l'échelle",

            ["ShaderCatAnalog"] = "Analogique",

            ["ShaderCatCustom"] = "Personnalisés",

            ["ShaderPreviewOriginal"] = "Original",

            ["ShaderPreviewAfter"] = "Aperçu",

            ["ShaderPreviewSplit"] = "Divisé",

            ["ShaderPreviewModeAfter"] = "Après",

            ["ShaderPreviewModeBefore"] = "Avant",

            ["ShaderSearchHint"] = "Rechercher des shaders...",

            ["ShaderGalleryEmpty"] = "Aucun shader trouvé",

            ["BtnApply"] = "Appliquer",

            ["UpdateModalMoveToBackground"] = "En arrière-plan",

            ["StatsExportJson"] = "Exporter JSON",

            ["StatsExportCsv"] = "Exporter CSV",

            ["StatsExportedFmt"] = "Statistiques exportées : {0}",

            ["AboutCreditsTitle"] = "Crédits et composants open source",

            ["AudMuteFfLabel"] = "Couper le son en avance rapide",

            ["CheatValidationEmpty"] = "Saisissez un nom de code de triche et un code.",

            ["CmdCycleThemeSub"] = "Passer au suivant parmi les 9 thèmes (STORM)",

            ["CmdCycleThemeTitle"] = "Changer de thème",

            ["CommonDisabled"] = "Désactivé",

            ["CommonEnabled"] = "Activé",

            ["DropImportSubAll"] = "Prend en charge .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z et dossiers",

            ["HudAudioMuted"] = "Son coupé",

            ["HudAudioUnmuted"] = "Son rétabli",

            ["HudExitFullscreenBanner"] = "Quitter le plein écran (F11)",

            ["HudFpsOverlayOff"] = "Superposition FPS masquée",

            ["HudFpsOverlayOn"] = "Superposition FPS affichée",

            ["HudShakeBtn"] = "Secouer",

            ["HudSlotSelectedFmt"] = "Emplacement de sauvegarde {0} sélectionné",

            ["HudVolumeFmt"] = "Volume : {0}%",

            ["KeyPowerLabel"] = "Bouton Power",

            ["SetSkinEnable3d"] = "Afficher la coque 3D de console (désactivée par défaut)",

            ["StudioShowTurboChk"] = "Afficher les boutons Turbo à l'écran (TA / TB)",

            ["KeyTurboALabel"] = "Turbo A (tir continu)",

            ["KeyTurboBLabel"] = "Turbo B (tir continu)",

            ["SetTurboRateLabel"] = "Cadence Turbo :",
            ["SetAnalogDeadzoneLabel"] = "Zone morte des sticks :",

            ["SetXinputXyTurbo"] = "Utiliser les boutons X / Y de la manette en Turbo A / B",

            ["SetRightStickSection"] = "Stick analogique droit de la manette",

            ["SetRsLeft"] = "Stick droit Gauche :",

            ["SetRsRight"] = "Stick droit Droite :",

            ["SetRsUp"] = "Stick droit Haut :",

            ["SetRsDown"] = "Stick droit Bas :",

            ["RsActNone"] = "Désactivé",

            ["BezelSectionTitle"] = "Bordures Bezel & Décors (Auto-Adaptation)",

            ["BezelThemeLabel"] = "Style de bezel :",

            ["StudioPickBezelFmt"] = "Bezel {0} (Paysage / Portrait automatique)",

            ["BezelImportPngBtn"] = "Importer Bezel PNG...",

            ["BezelDimmingSlider"] = "Luminosité du bezel :",

            ["BezelStyleNone"] = "Aucun",

            ["BezelStyleHardwareArt"] = "Art Matériel",

            ["BezelStyleCartridge"] = "Cartouche Rétro",

            ["BezelStyleSuperBorder"] = "Cadre Studio",

            ["BezelStyleCyberArcade"] = "Cyber Arcade",

            ["BezelStyleMuseumDark"] = "Métal Sombre",

            ["BezelStyleRetroMagazine"] = "Rétro 90s",

            ["BezelStyleCustom"] = "PNG Personnalisé",

            ["StudioImportShaderBtn"] = "Importer Shader (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "Palette de commandes (Ctrl+K)",

            ["MenuTools"] = "Outils",

            ["RomDetailsRaAccountRow"] = "Compte :",

            ["RomDetailsRaLoadBtn"] = "Charger les succès",

            ["RomDetailsRaModeRow"] = "Mode :",

            ["RomDetailsRaNoSessionHint"] = "Cliquez sur « Charger les succès » pour afficher la liste des succès et votre progression.",

            ["RomDetailsRaOpenHubBtn"] = "Ouvrir le centre des succès",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence :",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} succès ({2}/{3} points)",

            ["RomDetailsTabAchievements"] = "Succès",

            ["SetCloseToTrayChk"] = "Réduire dans la zone de notification à la fermeture",

            ["SetResetKeysDefaultBtn"] = "Réinitialiser les touches par défaut",

            ["SetShowFpsOverlayChk"] = "Afficher la superposition FPS et temps d'image (F3)",

            ["StatusAudioMuted"] = "Son coupé",

            ["StatusGpuAuto"] = "GPU : Auto",

            ["StatusGpuDeviceLabel"] = "Processeur graphique",

            ["ThemeSubCyberpunk"] = "Night City néon : jaune et rose vif",

            ["ThemeSubDark"] = "Ardoise cyber et cyan",

            ["ThemeSubDay"] = "Clair contrasté et bleu océan",

            ["ThemeSubElemental"] = "Émeraude matricielle et forêt cyber",

            ["ThemeSubFantasy"] = "Or royal et bleu nuit profond",

            ["ThemeSubMidnight"] = "Améthyste sombre et violet néon",

            ["ThemeSubNight"] = "Noir pur OLED et cyan électrique",

            ["ThemeSubStorm"] = "Plasma aurore et magenta électrique",

            ["ThemeSubWh40k"] = "Or gothique impérial et titane sombre",

            ["UpdateSourceAsk"] = "Demander à chaque fois",

            ["ViewToggleLabel"] = "Vue",

            ["NavNetplay"] = "Peripheriques",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "SALLES LAN DÉTECTÉES",

            ["SetUpdateMirrorStatusFmt"] = "Version actuelle : {0}. Miroirs : GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "Softcore",

            ["RaMetricHardcore2x"] = "Hardcore (2x pts)",

            ["MpTabSubtitle"] = "4P Controllers, Pistolet Rumble Pak, Disque 64DD et Jetons",

            ["SetScale2xLong"] = "2x Natif (640x480)",

            ["SetScale3xLong"] = "3x Natif (960x720)",

            ["SetScale4xLong"] = "4x Natif (1280x960)",

            ["RendererApiInfoFormat"] = "API appareil : Vulkan {0} (min. 1.0) | OpenGL : {1} (min. 2.0)",

            ["RendererOpenGlDesc"] = "Compatibilité maximale avec les anciens GPU et pilotes (min. OpenGL 3.0)",

            ["RendererVulkanDesc"] = "Pipeline GPU rapide par défaut avec repli automatique sur OpenGL (min. Vulkan 1.0)",

            ["OptLiteDesc"] = "Charge minimale : désactive les shaders lourds, FSR 3 et la génération de trames",

            ["OptBalancedDesc"] = "Équilibre optimal entre 60 FPS, rembobinage (16 Mo) et rendu LCD net",

            ["OptPerformanceDesc"] = "Débit maximal avec Run-Ahead 1 image et mise à l'échelle GPU complète",

            ["OptAccuracyDesc"] = "Interpolation audio Hermite et tampon de rembobinage étendu de 24 Mo",

            ["StormCompilerModeBalancedDesc"] = "Exécution VR4300/RDP équilibrée avec fluidité constante et zéro artefact",

            ["StormCompilerModePerformanceDesc"] = "Pipeline RDP/RSP rapide pour une fréquence d'images maximale",

            ["StormCompilerModeMaximumDesc"] = "Pipeline STORM COMPILER complet : FastMem + SIMD + lignes delta XOR et optimisation",

            ["StormCompilerModeAuto"] = "Auto (Adaptatif)",

            ["StormCompilerModeAutoDesc"] = "Sélectionne automatiquement le profil STORM COMPILER optimal pour ce PC et ce jeu",

            ["StormCompilerModeCompatibility"] = "Compatibilité (Fiable)",

            ["StormCompilerModeCompatibilityDesc"] = "Exécution scalaire sûre sans saut de boucle d'attente",

            ["StormCompilerModeUltra"] = "Ultra (STORM COMPILER Max)",

            ["StormCompilerModeUltraDesc"] = "Pipeline STORM COMPILER maximal : FastMem + SIMD SSE2 + optimisation XOR",

            ["FilterNearestDesc"] = "Pixels nets sans interpolation",

            ["FilterBilinearDesc"] = "Filtrage linéaire doux",

            ["FilterLcdGridDesc"] = "Grille matricielle et pixels classiques",

            ["FilterRgbSubpixelDesc"] = "Disposition RGB authentique des sous-pixels LCD couleur",

            ["FilterXbrzLiteDesc"] = "Lissage léger des contours diagonaux",

            ["FilterCrtScanlinesDesc"] = "Lignes de balayage CRT rétro",

            ["FilterSharpBilinearDesc"] = "Mise à l'échelle bilinéaire nette sans flou",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (EASU + RCAS)",

            ["FilterFsr3Desc"] = "AMD FSR 3 accumulation temporelle avec YCoCg et RCAS",

            ["FsrQuality0Desc"] = "Résolution native 100% complète avec anticrénelage temporel sans réduction",

            ["FsrQuality1Desc"] = "Échelle interne 80% (1.25x) - netteté supérieure recommandée",

            ["FsrQuality2Desc"] = "Échelle interne 67% (1.50x) avec haute netteté et charge GPU équilibrée",

            ["FsrQuality3Desc"] = "Échelle interne 59% (1.70x) équilibrant netteté et fluidité",

            ["FsrQuality4Desc"] = "Échelle interne 50% (2.00x) pour plus de FPS sur GPU milieu de gamme",

            ["FsrQuality5Desc"] = "Échelle interne 33% (3.00x) pour un FPS maximal sur appareils modestes",

            ["Depth3dMode0Desc"] = "Sortie 2D standard sans parallaxe de profondeur",

            ["Depth3dMode1Desc"] = "Séparation dynamique des couches de profondeur",

            ["Depth3dMode2Desc"] = "Séparation 3D stéréoscopique rouge/cyan pour lunettes 3D",

            ["Depth3dMode3Desc"] = "Paire stéréo côte à côte pour casques XR/VR et lunettes AR",

            ["SetAspectKeepDesc"] = "Conserve le ratio original de l'écran de la console sans déformation",

            ["SetAspectIntDesc"] = "Mise à l'échelle entière stricte pour des pixels parfaitement nets",

            ["SetAspectStretchDesc"] = "Étire l'image du jeu sur tout l'écran",

            ["FilterRusTranslations"] = "Traduits",

            ["AboutDiagnosticsCopyBtn"] = "Copier le diagnostic GPU et système",

            ["AboutDiagnosticsCopied"] = "Diagnostic copié dans le presse-papiers",

            ["SetShowTouchTitle"] = "Commandes tactiles a l'ecran",

            ["SetHideTouchGamepadTitle"] = "Masquer le tactile quand une manette est connectee",

            ["SetFfModeLabel"] = "Mode d'avance rapide",

            ["FfModeToggle"] = "Basculer (marche/arret par pression)",

            ["FfModeHold"] = "Maintenir (accelerer tant que maintenu)",

            ["KeyOpenMenu"] = "Ouvrir le menu pause",

            ["KeyHoldFastForward"] = "Avance rapide (Maintien)",

            ["KeyToggleTouch"] = "Basculer commandes tactiles",

            ["KeyLockScreenView"] = "Verrouiller / deverrouiller la vue",

            ["SetScreenViewLock"] = "Verrouiller la vue d'ecran",

            ["StatsTabOverview"] = "Apercu",

            ["StatsTabAnalytics"] = "Analytique",

            ["StatsTabByGame"] = "Par jeu",

            ["StatsSummaryFmt"] = "Jeux: {0} | Joues: {1} | Favoris: {2} | Temps total: {3}h {4}m",

            ["StatsPlatformRowFmt"] = "{0}: {1} jeux ({2} min)",

            ["NavStats"] = "Statistiques",

            ["FilterRecentPlayed"] = "Recents",

            ["FilterUnplayed"] = "Non joues",

            ["FilterHasSaves"] = "Avec sauvegardes",

            ["UpdateHideBackground"] = "En arrière-plan",

            ["StatsExportDoneFmt"] = "Statistiques exportées: {0}",

            ["StatsTotalGames"] = "Total de jeux",

            ["StatsTotalTime"] = "Dernière session",

            ["StatsTotalLaunches"] = "Lancements",

            ["StatsFavorites"] = "Favoris",

            ["StatsMostPlayed"] = "Jeu le plus lancé",

            ["ShaderPreviewBefore"] = "AVANT",

            ["ShaderApplyBtn"] = "Appliquer le shader",

            ["SetBiosFds"] = "BIOS Nintendo 64DD (IPL.n64) :",

            ["SetNesPalLabel"] = "Profil couleur Nintendo 64 :",

            ["SetNesRegionLabel"] = "Region et cadence N64 :",

            ["RegionAuto"] = "Auto",

            ["SetRemoveSpriteLimit"] = "Supprimer la limite de 8 sprites par ligne (moins de scintillement)",

            ["SetOverscanCrop"] = "Rogner les bords Overscan",

            ["SetShowTranslateBtnChk"] = "Afficher le bouton Traduction ecran (masque par defaut)",

            ["HudFdsFlipBtn"] = "Face A/B",

            ["HudFdsFlipDone"] = "Face du disque 64DD changee",

            ["HudFdsEjectBtn"] = "Ejecter / Inserer",

            ["HudFdsEjectDone"] = "Lecteur 64DD bascule",

            ["HudInsertCoinBtn"] = "Inserer Jeton",

            ["HudInsertCoinDone"] = "Jeton insere",

            ["HudTranslateBtn"] = "Traduire",

            ["HudTranslateReady"] = "Traduction ecran prete",

            ["KeyMicLabel"] = "Microphone (VRU)",

            ["MpFourScoreLabel"] = "Four Score (4 joueurs) :",

            ["MpFourScoreAuto"] = "Auto",

            ["MpFourScoreOn"] = "Active (4 joueurs)",

            ["MpFourScoreOff"] = "Desactive (2 joueurs)",

            ["MpZapperLabel"] = "Pistolet Rumble Pak :",

            ["MpZapperAuto"] = "Auto",

            ["MpZapperPort2"] = "Port 2 Rumble Pak",

            ["MpZapperOff"] = "Desactive",

            ["MpFdsAutoInsert"] = "Inserer automatiquement la face A 64DD au demarrage",

            ["MpStatusStandard"] = "Manettes standard (2 joueurs)",

            ["MpStatusFourScore"] = "Four Score actif (4 joueurs)",

            ["MpStatusZapper"] = "Pistolet Rumble Pak actif (Port 2)",

            ["SetSkinNesLabel"] = "Skin 3D N64 :",

            ["SetSkinFamicomLabel"] = "Skin 3D Nintendo 64DD :",

            ["SetSkinFdsLabel"] = "Skin 3D Nintendo iQue Player :",

            ["SetSkinDendyLabel"] = "Skin 3D Seta Aleck 64 :",

            ["SetSkinVsLabel"] = "Skin 3D Seta Aleck 64 :",

            ["SetSkinPc10Label"] = "Skin 3D Seta Aleck 64 :",

            ["SetSkinNmLabel"] = "Skin 3D N64 :",

            ["StormCompilerModeLowLatency"] = "Basse latence (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "Latence d'entrée minimale via run-ahead et synchronisation RDP rapide",

            ["Np4HubTitle"] = "Multijoueur (4 modes)",

            ["Np4ModeLocal"] = "Local",

            ["Np4ModeLan"] = "Reseau LAN",

            ["Np4ModeInternet"] = "Internet (SGW)",

            ["Np4ModeLocalNet"] = "Lien sur Internet",

            ["Np4LocalDesc"] = "Jouez sur un appareil avec manettes P1/P2+ et peripheriques locaux.",

            ["Np4LanDesc"] = "Creez ou rejoignez une salle sur Wi-Fi / Ethernet local par UDP ou IP:Port.",

            ["Np4InternetDesc"] = "Creez ou rejoignez un code de salle via le relais SGW.",

            ["Np4LocalNetDesc"] = "Tunnellisez les paquets de lien local sur Internet via un code SGW.",

            ["Np4RoomCodeLabel"] = "Code de salle",

            ["Np4RoomNameLabel"] = "Nom de salle",

            ["Np4PlayerNameLabel"] = "Nom du joueur",

            ["Np4HostIpLabel"] = "IP hote",

            ["Np4PortLabel"] = "Port",

            ["Np4BtnStartLocal"] = "Activer Coop Locale",

            ["Np4BtnHostLan"] = "Heberger LAN",

            ["Np4BtnJoinLan"] = "Rejoindre IP",

            ["Np4BtnScanLan"] = "Scanner LAN",

            ["Np4BtnCreateRoom"] = "Creer Salle",

            ["Np4BtnJoinRoom"] = "Rejoindre Code",

            ["Np4BtnListRooms"] = "Actualiser Salles",

            ["Np4BtnDisconnect"] = "Deconnecter",

            ["Np4StatusIdle"] = "Deconnecte",

            ["Np4StatusActiveFmt"] = "Actif : P{0} ({1}P, {2} ms)",

            ["Np4RoomsEmpty"] = "Aucune salle active trouvee.",

            ["Np4LanRoomsHeader"] = "Salles LAN detectees",

            ["Np4SgwRoomsHeader"] = "Salles Internet SGW",

            ["Np4RoomCreatedFmt"] = "Salle creee : {0}",

            ["Np4RoomJoinedFmt"] = "Salle {0} rejointe (P{1})",

            ["Np4ErrorFmt"] = "Erreur relais : {0}",

            ["Np4PacketsFmt"] = "TX {0} / RX {1}",

            ["Np4LocalStarted"] = "Multijoueur local actif",

            ["SetSkinActiveLabel"] = "Habillage 3D console:",

            ["SetN64RegionLabel"] = "Région vidéo N64:",

            ["SetN64RdpLabel"] = "Mode graphique STORM CORE :",

            ["SetN64CpuLabel"] = "Mode du coeur CPU:",

            ["SetN64ExpPak"] = "Mémoire RDRAM (Expansion Pak) :",

            ["SetN64RspLabel"] = "Plugin audio RSP :",

            ["SetN64Ram4Mb"] = "4 Mo (Standard)",

            ["SetN64Ram8Mb"] = "8 Mo (Expansion Pak)",

            ["SetN64FbEmulation"] = "Émulation du tampon d'image (Framebuffer)",

            ["SetN64CopyColorLabel"] = "Copie couleur vers RDRAM :",

            ["SetN64CopyColorOff"] = "Désactivé",

            ["SetN64CopyColorSync"] = "Synchrone",

            ["SetN64CopyColorAsync"] = "Asynchrone",

            ["SetN64HwLighting"] = "Éclairage matériel (Hardware Lighting)",

            ["SetN64NativeResLabel"] = "Facteur de résolution native :",

            ["SetN64NativeResOff"] = "Désactivé",

            ["SetN64CountPerOpLabel"] = "CountPerOp :",

            ["LeftHandedMode"] = "Mode gaucher",

            ["SetBios64ddIpl"] = "BIOS IPL 64DD (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "BIOS Aleck 64 (aleck64.zip):",

            ["HudDdFlipBtn"] = "Retourner le disque 64DD",

            ["HudDdFlipDone"] = "Face du disque 64DD retournée",

            ["HudDdEjectBtn"] = "Éjecter / Insérer 64DD",

            ["HudDdEjectDone"] = "Disque 64DD basculé",

            ["SetDreamRegionLabel"] = "Région Dreamcast:",

            ["SetDreamCable"] = "Mode câble vidéo:",

            ["SetDreamWidescreen"] = "Correctif écran large 16:9",

            ["SetDreamPerPixel"] = "Tri alpha par pixel",

            ["SetDreamVmuPip"] = "Afficher la superposition LCD VMU",

            ["SetBiosDcDir"] = "Dossier BIOS Dreamcast:",

            ["SetBiosVmu"] = "BIOS VMU (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "Changer de disque",

            ["HudDiscNextDone"] = "Disque suivant insere",

            ["SettingsWindowTitle"] = "Paramètres",
            ["SettingsRestoreDefaultsBtn"] = "Par défaut",
            ["ActionOk"] = "OK",
            ["RestoreDefaultsConfirmMsg"] = "Paramètres par défaut restaurés",
            ["ViewModeGrid"] = "Grille",
            ["ViewModeList"] = "Liste",
            ["PlatformAllOption"] = "Toutes les plateformes",
            ["SortByTitle"] = "Par titre",
            ["SortByRecent"] = "Joués récemment",
            ["SortByMostPlayed"] = "Plus joués",
            ["SortBySize"] = "Par taille",
            ["StatusBarCustomize"] = "Barre d'état",
            ["StatusBarShowSpeed"] = "Vitesse (%)",
            ["StatusBarShowFps"] = "Images/s (FPS)",
            ["StatusBarShowFrametime"] = "Temps d'image (ms)",
            ["StatusBarShowRam"] = "Mémoire (Mo)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} ms",
            ["StatusBarRamFmt"] = "{0} Mo",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (Performance)",
            ["SetN64RdpAccurate"] = "STORM CORE (Précision par cycle)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (Rapide)",
            ["SetN64RspLle"] = "LLE (Précision par cycle)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "Interpréteur avec cache",
            ["SetCpuPureInterp"] = "Interpréteur pur",
            ["PakPortFmt"] = "Controller Pak (Port {0}) :",
            ["PakNone"] = "Aucun",
            ["PakMemPak"] = "Memory Pak",
            ["PakRumble"] = "Port 2 Rumble Pak",
            ["PakTransfer"] = "Transfer Pak",
            ["SkinN64Charcoal"] = "N64 Gris anthracite",
            ["SkinN64FuntasticGrape"] = "Funtastic Violet raisin",
            ["SkinN64FuntasticIce"] = "Funtastic Bleu glace",
            ["SkinN64FuntasticJungle"] = "Funtastic Vert jungle",
            ["SkinN64FuntasticFire"] = "Funtastic Orange feu",
            ["SkinN64FuntasticWatermelon"] = "Funtastic Rouge pastèque",
            ["SkinN64FuntasticSmoke"] = "Funtastic Noir fumé",
            ["SkinN64PikachuBlue"] = "Pikachu N64 Bleu",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD Lecteur anthracite",
            ["SkinN64DdRandnetBlue"] = "64DD Bleu Randnet",
            ["SkinN64DdDevAmber"] = "64DD Ambre développeur",
            ["SkinN64DdFzeroRed"] = "64DD F-Zero Cramoisi",
            ["SkinN64DdMarioArtist"] = "64DD Studio Mario Artist",
            ["SkinN64DdBrushedTitanium"] = "64DD Titane brossé",
            ["SkinN64DdGoldEdition"] = "64DD Or championnat",
            ["SkinN64DdTransparentCrystal"] = "64DD Cristal transparent",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue Ardoise classique",
            ["SkinIqueGlacierWhite"] = "iQue Blanc glacier",
            ["SkinIqueJadeEmerald"] = "iQue Émeraude jade",
            ["SkinIqueCrimsonDragon"] = "iQue Dragon cramoisi",
            ["SkinIqueCobaltBlue"] = "iQue Bleu cobalt",
            ["SkinIqueCarbonPro"] = "iQue Carbone Pro",
            ["SkinIqueGoldEdition"] = "iQue Édition dorée",
            ["SkinIqueTransparentCrystal"] = "iQue Cristal transparent",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 Rouge arcade",
            ["SkinAleck64CyberNavy"] = "Aleck 64 Bleu marine cyber",
            ["SkinAleck64NeoSteel"] = "Aleck 64 Acier néo",
            ["SkinAleck64AmberCrt"] = "Aleck 64 CRT ambre",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 Borne émeraude",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 Noir minuit",
            ["SkinAleck64GoldEdition"] = "Aleck 64 Édition or",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 Borne cristal",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "CLOUD",
            ["BtnDelete"] = "Supprimer",
            ["ConfirmDeleteTitle"] = "Supprimer le jeu du disque ?",
            ["ConfirmDeleteMsgFmt"] = "Le fichier \"{1}\" ({0}) sera définitivement supprimé du disque. Vos sauvegardes resteront intactes.",
            ["CtxDeleteGame"] = "Supprimer le jeu...",
            ["CtxOpenFolder"] = "Ouvrir le dossier",
            ["ErrDeleteCloudBlocked"] = "Les jeux cloud de STORM GAMES WORLD ne peuvent pas être supprimés du disque.",
            ["OptSgwDirectPlay"] = "Lancement direct des jeux du catalogue STORM GAMES WORLD (sans téléchargement manuel)",
            ["SgwStreamLaunchingTitle"] = "Chargement du jeu depuis STORM GAMES WORLD...",
            ["ToastGameDeletedFmt"] = "Jeu supprimé du disque : {0}",
            ["RemovableDrivesLabel"] = "Lecteurs amovibles (USB / microSD) :",
        },

        ["es"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "Atajos de mando (XInput)",
            ["KeySlotPrevLabel"] = "Ranura anterior",
            ["KeySlotNextLabel"] = "Ranura siguiente",
            ["KeyVolUpLabel"] = "Subir volumen",
            ["KeyVolDownLabel"] = "Bajar volumen",
            ["SetPressGamepadWait"] = "Pulsa boton/stick...",
            ["SetResetGamepadHotkeysBtn"] = "Restablecer atajos del mando",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Emulador de Nintendo 64, Nintendo 64DD, Nintendo iQue Player y Seta Aleck 64",

            ["MenuFile"] = "Archivo",

            ["MenuEmulation"] = "Emulación",

            ["MenuSkins"] = "Carcasas y Overlays",

            ["MenuSettings"] = "Ajustes",

            ["MenuHelp"] = "Ayuda",

            ["MenuOpenRom"] = "Abrir ROM de juego...",

            ["MenuScanFolder"] = "Añadir carpeta de juegos...",

            ["MenuRescanLibrary"] = "Reescanear biblioteca",

            ["MenuExit"] = "Salir",

            ["MenuResume"] = "Reanudar",

            ["MenuPause"] = "Pausa",

            ["MenuReset"] = "Reiniciar consola",

            ["MenuQuickSave"] = "Guardado rápido",

            ["MenuQuickLoad"] = "Carga rápida",

            ["MenuCheckUpdates"] = "Buscar actualizaciones...",

            ["MenuAbout"] = "Acerca de STORM N64",

            ["LaunchGame"] = "Iniciar juego",

            ["ActionClose"] = "Cerrar",

            ["ActionCancel"] = "Cancelar",

            ["TrayReady"] = "Listo",

            ["TrayOpenWindow"] = "Abrir ventana principal",

            ["TrayContinue"] = "Reanudar juego",

            ["TrayPause"] = "Pausar emulación",

            ["TraySettings"] = "Ajustes",

            ["TrayExit"] = "Salir",

            ["SettingsSavedMsg"] = "Configuración guardada",

            ["SearchLibraryPlaceholder"] = "Buscar juegos en la biblioteca...",

            ["SearchSettingsPlaceholder"] = "Buscar ajustes...",

            ["SaveSettingsBtn"] = "Guardar ajustes",

            ["TabCoreOpt"] = "Sistema",

            ["TabVideo"] = "Vídeo",

            ["TabCoversBadges"] = "Biblioteca y caratulas",

            ["TabMultiplayer"] = "Perifericos (4P / Rumble Pak / 64DD)",

            ["TabAudio"] = "Audio",

            ["TabSkins"] = "Carcasas 3D y Overlays",

            ["TabInput"] = "Entrada",

            ["TabRA"] = "RetroAchievements",

            ["TabThemes"] = "General",

            ["SecCoversTitle"] = "Fuentes de portadas (Apagado por defecto)",

            ["SecBadgesTitle"] = "Insignias de tarjeta",

            ["OptLibretroCovers"] = "Mostrar caratulas Libretro (indice N64 / 64DD)",

            ["OptRaCovers"] = "Insignias de RetroAchievements (por hash de ROM)",

            ["OptPlatformBadge"] = "Mostrar insignia de plataforma (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "Mostrar insignia de región (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "Mostrar insignias de hardware (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "Mostrar insignia trofeo RetroAchievements",

            ["BtnClearCoverCache"] = "Borrar caché de portadas",

            ["BtnFetchCoversNow"] = "Descargar portadas faltantes",

            ["OptProfileTitle"] = "Modo de rendimiento",

            ["OptLite"] = "Ligero (PC antiguos / Ahorro)",

            ["OptBalanced"] = "Equilibrado (Recomendado)",

            ["OptPerformance"] = "Rendimiento (PC modernos)",

            ["OptAccuracy"] = "Alta precisión (Exactitud de ciclo)",

            ["MpSectionTitle"] = "Perifericos N64 y Coop: 4P Controllers, Rumble Pak y 64DD",

            ["MpDisconnected"] = "Desconectado",

            ["MpModeLoopback"] = "Enlace local Loopback",

            ["MpBtnConnect"] = "Iniciar / Conectar",

            ["MpBtnDisconnect"] = "Desconectar",

            ["MpBtnScanLan"] = "Buscar salas LAN / Wi-Fi",

            ["RaCenterTitle"] = "CENTRO RETROACHIEVEMENTS",

            ["RaTestConn"] = "Probar conexión",

            ["RaRefreshProfile"] = "Actualizar perfil y puntos",

            ["RaSyncQueue"] = "Sincronizar cola sin conexión",

            ["RaAccountSettings"] = "Cuenta e inicio",

            ["RaOpenWeb"] = "Abrir en RetroAchievements.org",

            ["RaFilterAll"] = "Todos",

            ["RaFilterUnlocked"] = "Desbloqueados",

            ["RaFilterLocked"] = "Bloqueados",

            ["RaFilterMissable"] = "Perdibles",

            ["RaFilterLeaderboards"] = "Marcadores",

            ["PauseBadge"] = "PAUSADO",

            ["PauseTabSlots"] = "Ranuras (10)",

            ["PauseTabSkins"] = "Carcasa y Overlay",

            ["PauseTabVideo"] = "Video y potencia",

            ["PauseTabAudio"] = "Mezclador audio",

            ["PauseTabLink"] = "Red / Link",

            ["PauseTabSensors"] = "Sensores y núcleo",

            ["PauseTabRam"] = "Buscador RAM",

            ["PauseExitLib"] = "Salir a la biblioteca",

            ["UpdateCheckingTitle"] = "Buscando actualizaciones...",

            ["UpdateCheckingSubtitle"] = "Consultando GitHub Releases API (ReiKatari/STORM_N64) y el espejo STORM GAMES WORLD...",

            ["UpdateAvailableTitle"] = "Actualización disponible",

            ["UpdateCurrentLabel"] = "Actual",

            ["UpdateNewLabel"] = "Nueva",

            ["UpdateWhatsNewLabel"] = "Novedades:",

            ["UpdateNowBtn"] = "Actualizar ahora",

            ["UpdateRemindLaterBtn"] = "Recordar más tarde",

            ["UpdateSkipVersionBtn"] = "Omitir versión",

            ["UpdateOpenPageBtn"] = "Abrir página del lanzamiento",

            ["UpdatePreparing"] = "Preparando descarga...",

            ["UpdateUpToDateTitle"] = "Versión actualizada",

            ["UpdateUpToDateMsg"] = "Ya tienes la última versión STORM N64 {0} (fuente: {1}).",

            ["UpdateErrorTitle"] = "Error al buscar actualizaciones",

            ["UpdateErrorDefault"] = "No se pudo obtener la información de actualizaciones.",

            ["UpdateErrorDownload"] = "No se pudo descargar o verificar el archivo de actualización.",

            ["UpdateRetryBtn"] = "Reintentar",

            ["UpdateOkBtn"] = "Aceptar",

            ["UpdateSizeMbFmt"] = "{0:F1} MB",

            ["UpdateSpeedMbFmt"] = "{0:F1} MB/s",

            ["RomFoldersTitle"] = "Carpetas de ROMs (Biblioteca)",

            ["RomFoldersDesc"] = "La carpeta roms integrada y los directorios estándar también se escanean automáticamente.",

            ["BtnAddFolder"] = "Carpeta ROM",

            ["BtnRemoveFolder"] = "Eliminar",

            ["RomFoldersEmpty"] = "Aún no se han añadido carpetas de ROMs personalizadas.",

            ["BtnBrowse"] = "Examinar",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "Preajuste de calidad FSR:",

            ["FsrQuality0"] = "AA Nativo (100%)",

            ["FsrQuality1"] = "Súper Calidad (80%)",

            ["FsrQuality2"] = "Calidad (67%)",

            ["FsrQuality3"] = "Equilibrado (59%)",

            ["FsrQuality4"] = "Rendimiento (50%)",

            ["FsrQuality5"] = "Ultra Rendimiento (33%)",

            ["FsrSharpnessLabel"] = "Nitidez FSR RCAS:",

            ["Depth3dSection"] = "Profundidad 3D, efectos y color",

            ["Depth3dModeLabel"] = "Modo de profundidad 3D:",

            ["Depth3dMode0"] = "Desactivado",

            ["Depth3dMode1"] = "Paralaje 3D (profundidad de ventana)",

            ["Depth3dMode2"] = "Anaglifo 3D estereoscópico (rojo / cian)",

            ["Depth3dMode3"] = "3D estereoscópico lado a lado (XR / VR)",

            ["Depth3dStrengthLabel"] = "Intensidad de profundidad 3D:",

            ["FrameGenToggle"] = "Generación de fotogramas (60 -> 120 FPS)",

            ["FrameGenNote"] = "Interpolación opcional de punto medio para pantallas de 120 Hz (+~16.7 ms de latencia de entrada). Compatible con RetroAchievements Hardcore.",

            ["GpuRendererLabel"] = "Renderizador:",

            ["GpuMinReqLabel"] = "Mínimo: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "Catálogo",

            ["NavLibrary"] = "Biblioteca",

            ["NavFavorites"] = "Favoritos",

            ["NavRecent"] = "Recientes",

            ["NavSkins"] = "Carcasas 3D",

            ["NavAchievements"] = "Logros",

            ["NavSettings"] = "Ajustes",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "Catalogo oficial de juegos y traducciones de Nintendo 64 / 64DD / iQue / Aleck 64",

            ["CatalogSearchPlaceholder"] = "Buscar juegos y traducciones en el catálogo...",

            ["CatalogRefreshBtn"] = "Actualizar",

            ["CatalogFolderLabel"] = "Carpeta de descarga:",

            ["CatalogRegionAll"] = "Todas las regiones",
            ["CatalogSourceInstalled"] = "Instalados",
            ["CatalogSourceOtherTeams"] = "Otros equipos",
            ["HudRewindSpeedFmt"] = "Rebobinar ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "REBOBINAR",
            ["HudFfSpeedTitle"] = "VELOCIDAD",
            ["HudFfMaxLabel"] = "MÁX",
            ["HudRewindEmpty"] = "No hay fotogramas para rebobinar",
            ["CatalogFilterAll"] = "Todo",

            ["CatalogFilterTranslations"] = "Traducciones",

            ["CatalogFilterUpdatesFmt"] = "Actualizaciones ({0})",

            ["CatalogDownloadBtn"] = "Descargar",

            ["CatalogUpdateFmt"] = "Actualizar ({0} -> {1})",

            ["CatalogUpdateBtn"] = "Actualizar",

            ["CatalogTranslateBtn"] = "Descargar traducción (RUS)",

            ["CatalogInstalledBadge"] = "Instalado",

            ["CatalogUpdateTooltip"] = "Todas las partidas (.sav), estados, .raprog, trucos y favoritos se migran automáticamente y se elimina el archivo anterior.",

            ["CatalogCancelBtn"] = "Cancelar",

            ["CatalogEmptyMsg"] = "No se encontraron juegos. Pulsa Actualizar o cambia el filtro.",

            ["CatalogLoadingMsg"] = "Cargando catálogo STORM GAMES WORLD...",

            ["CatalogDownloadingFmt"] = "Descargando: {0}",

            ["CatalogDoneMsgFmt"] = "Listo: {0}",

            ["BtnUpdateFromSgw"] = "Actualizar desde STORM GAMES WORLD",

            ["BadgeUpdatePrefix"] = "ACT",

            ["UpdateSourceLabel"] = "Fuente de descarga",

            ["DefaultUpdateSourceSetting"] = "Fuente de actualización predeterminada:",

            ["AutoCheckGameUpdatesSetting"] = "Comprobación en segundo plano de actualizaciones de juegos y traducciones (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "Las partidas (.sav), estados, trucos y favoritos se migran automáticamente.",

            ["CatalogMetaTitle"] = "Nombre del juego:",

            ["CatalogMetaRegion"] = "Región:",

            ["CatalogMetaVersion"] = "Versión:",

            ["CatalogMetaCodeName"] = "Nombre en clave:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "Traductor:",

            ["CatalogMetaTranslationVersion"] = "Versión de traducción:",

            ["CatalogMetaSize"] = "Tamaño:",

            ["CatalogNotesShow"] = "Mostrar notas de traducción",

            ["CatalogNotesHide"] = "Ocultar notas de traducción",

            ["CatalogHttp404Error"] = "El archivo falta o no está disponible temporalmente en el servidor (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "{0} actualizaciones de juegos disponibles en STORM GAMES WORLD",

            ["CatalogBannerOpenUpdates"] = "Revisar",

            ["CatalogReasonRusAvailable"] = "Traducción al ruso disponible",

            ["CatalogReasonTransUpdate"] = "Actualización de traducción disponible",

            ["CatalogReasonNewVersion"] = "Nueva versión de ROM disponible",

            ["CatalogTransTypeTextAndTextures"] = "Texto y texturas",

            ["CatalogTransTypeTextOnly"] = "Solo texto",

            ["CatalogTransTypeTextAndVoice"] = "Texto y voces",

            ["CatalogTransTypeFull"] = "Traducción completa",

            ["CatalogTransTypeVoice"] = "Voces",

            ["CatalogTransTypeSubtitles"] = "Subtítulos",

            ["FsrInterlockLiteBanner"] = "Perfil Ligero (PC antiguos) activo - AMD FSR 3 y Generación de fotogramas (60 -> 120 FPS) bloqueados",

            ["FsrInterlockSwitchBalancedBtn"] = "Cambiar a Equilibrado",

            ["FsrInterlockShaderBanner"] = "Shader personalizado activo (.slangp: {0}) - AMD FSR integrado desactivado",

            ["FsrInterlockResetShaderBtn"] = "Restablecer shader (.slangp)",

            ["FsrInterlockActiveFsr1"] = "Activo: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "Activo: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "Generación de fotogramas 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "Seleccione el filtro AMD FSR 1 o AMD FSR 3 para ajustar nitidez y preajustes",

            ["FsrInterlockRequiresFsrHint"] = "Disponible solo al seleccionar AMD FSR 1 o AMD FSR 3",

            ["FsrInterlockControlsShaderDisabled"] = "Desactivado: hay un shader personalizado (.slangp) activo",

            ["FsrInterlockFrameGenLockReason"] = "Bloqueado en el perfil Ligero (PC antiguos). Cambia a Equilibrado para activar 60 -> 120 FPS.",

            ["FsrInterlockFsr3LockHint"] = "AMD FSR 3 está bloqueado en el perfil Ligero (usa Bilinear o AMD FSR 1).",

            ["FsrInterlockFsr3RejectedMsg"] = "AMD FSR 3 no está disponible en el perfil Ligero - revertido a Bilinear.",

            ["FsrInterlockLockedTag"] = "Bloqueado",

            ["ModFilterAll"] = "Todos los mods",

            ["SystemLcdFilterLabel"] = "Filtro LCD del sistema:",

            ["UpscalingAlgorithmLabel"] = "Algoritmo de escalado:",

            ["FilterNearest"] = "Ninguno (Nearest)",

            ["FilterBilinear"] = "Lineal",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "Subpíxeles LCD",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "Scanlines",

            ["FilterSharpBilinear"] = "Bilineal nítido",

            ["UnitMb"] = "MB",

            ["UnitKb"] = "KB",

            ["UnitBytes"] = "bytes",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "cuadros",

            ["UnitPts"] = "pts",

            ["CommonError"] = "Error",

            ["SizeMbFmt"] = "{0:0.1} MB",

            ["SizeKbFmt"] = "{0:0} KB",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} MB",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "Listo",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "Núcleo unificado STORM N64 listo",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "Configuración guardada",

            ["UiSelectOrDropRom"] = "Selecciona un juego o arrastra un archivo ROM a la ventana",

            ["UiLaunchFailedFmt"] = "No se pudo iniciar {0}",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3} pts)",

            ["UiUnsupportedFileFmt"] = "Archivo no compatible o dañado: {0}",

            ["MainCoresVersionFmt"] = "Núcleo unificado STORM N64 | Versión storm_n64_core: {0}",

            ["AboutOpenSourceDesc"] = "Software 100% gratuito y de código abierto (MPL-2.0): sin anuncios, suscripciones ni telemetría.",

            ["PrivacyPolicyLink"] = "Política de privacidad",

            ["ThirdPartyLicensesLink"] = "Licencias de terceros",

            ["DialogRomFilterName"] = "ROMs de Nintendo 64 / 64DD / iQue / Aleck 64",

            ["BentoHardwareHeader"] = "NÚCLEOS ACTIVOS Y CARCASAS 3D",

            ["BentoCoreNotLoaded"] = "Núcleo no cargado",

            ["BentoCoresPrefix"] = "Núcleos:",

            ["SetSecStormCoreCompiler"] = "STORM CORE y STORM COMPILER",

            ["SetEnableStormCompiler"] = "Activar STORM COMPILER (Aceleración VR4300/RDP + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "Modo STORM COMPILER:",

            ["StormCompilerModeBalanced"] = "Equilibrado",

            ["StormCompilerModePerformance"] = "Rendimiento",

            ["StormCompilerModeMaximum"] = "Maximo (Rec.)",

            ["StormCompilerOffLabel"] = "Desact. (Scalar)",

            ["BentoCompilerPrefix"] = "Compilador:",

            ["SetSecPerformanceTiming"] = "Rendimiento, tiempos y rebobinado",

            ["SetSecCoreBios"] = "Region y Discos 64DD",

            ["BentoConfigureSkinsBtn"] = "Configurar carcasas 3D y botones",

            ["HeroViewFullCoverTip"] = "Clic para ver la carátula a pantalla completa",

            ["HeroEmptyTitle"] = "Elige un juego de tu biblioteca o arrastra una ROM",

            ["HeroDesc"] = "Compatible con Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64, skins 3D y parches IPS/UPS/BPS.",

            ["HeroLaunchGame"] = "Iniciar juego",

            ["HeroGameDetails"] = "Detalles del juego",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - Listo para iniciar",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = "Arrastra un archivo .z64, .n64, .v64, .ndd, .wad, .u3, .zip o .7z aqui o elige una carpeta.",

            ["HeroMetaFmt"] = "Código: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "Partidas: {0} | Haz clic en la carátula para ampliar.",

            ["HeroPlaysNoCoverFmt"] = "Partidas: {0} | Abre detalles para configurar trucos y partidas.",

            ["FilterAll"] = "Todos los juegos",

            ["FilterFavorites"] = "Favoritos",

            ["FilterWithAchievements"] = "Con logros",

            ["ViewTable"] = "Tabla",

            ["ViewGrid"] = "Cuadrícula",

            ["PickRomFolderTitle"] = "Seleccionar carpeta de juegos Nintendo 64 / 64DD / iQue / Aleck 64",

            ["FolderAddedFmt"] = "Carpeta añadida: {0}",

            ["ColPlatform"] = "PLATAFORMA",

            ["ColGameTitle"] = "TÍTULO DEL JUEGO",

            ["ColRegion"] = "REGIÓN",

            ["ColCode"] = "CÓDIGO",

            ["ColSize"] = "TAMAÑO",

            ["ColPlays"] = "PARTIDAS",

            ["ColLastPlayed"] = "ÚLTIMA PARTIDA",

            ["InspectorTitle"] = "INSPECTOR DE CARTUCHO",

            ["InspectorSelectGame"] = "Selecciona un juego",

            ["InspectorQuickSlots"] = "RANURAS RÁPIDAS (1..4)",

            ["InspectorSystemProfile"] = "PERFIL DEL SISTEMA",

            ["InspectorActiveCore"] = "Núcleo activo:",

            ["InspectorSkin"] = "Carcasa 3D:",

            ["InspectorOverlay"] = "Superposición:",

            ["InspectorBtnProps"] = "Propiedades",

            ["InspectorBtnCheats"] = "Trucos",

            ["InspectorBtnSaves"] = "Partidas",

            ["InspectorSelectInList"] = "Elige un juego de la lista",

            ["SlotEmptyWord"] = "Vacío",

            ["SlotNumberFmt"] = "Ranura {0}",

            ["SlotEmptyLabel"] = "Ranura vacía",

            ["CmdSearchHint"] = "Escribe un comando o nombre de juego...",

            ["CmdEscHint"] = "ESC para cerrar",

            ["CmdLaunchTitle"] = "Iniciar juego seleccionado",

            ["CmdLaunchSub"] = "Iniciar la ROM Nintendo 64 / 64DD / iQue / Aleck 64 activa de inmediato",

            ["CmdSkinsTitle"] = "Carcasas 3D y botones",

            ["CmdSkinsSub"] = "70 skins 3D unicos y botones para las 7 plataformas N64",

            ["CmdSettingsTitle"] = "Abrir ajustes",

            ["CmdSettingsSub"] = "Núcleo unificado STORM N64, filtros de vídeo, audio y entrada",

            ["CmdRescanTitle"] = "Volver a escanear carpetas",

            ["CmdRescanSub"] = "Buscar archivos .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z",

            ["CmdCheckUpdatesTitle"] = "Buscar actualizaciones",

            ["CmdCheckUpdatesSub"] = "Comprobación en GitHub y STORM GAMES WORLD",

            ["CoverAutoLoading"] = "Cargando carátula desde Libretro Thumbnails...",

            ["CoverAutoDisabled"] = "Descarga automática desactivada. Pulsa «Descargar carátula».",

            ["CoverDownloadBtn"] = "Descargar carátula",

            ["CoverRefreshBtn"] = "Actualizar carátula",

            ["CoverSearching"] = "Buscando carátula...",

            ["CoverNotFoundLibretro"] = "Carátula no encontrada en Libretro Thumbnails.",

            ["DropImportTitle"] = "SUELTA LOS ARCHIVOS PARA INICIAR E IMPORTAR",

            ["DropImportSub"] = "Compatible con .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z y carpetas",

            ["RomDetailsTabInfo"] = "Info del cartucho",

            ["RomDetailsTabSaves"] = "Partidas (10 ranuras)",

            ["RomFieldTitle"] = "Título del juego:",

            ["RomFieldFile"] = "Archivo:",

            ["RomFieldExtension"] = "Extensión:",

            ["RomFieldPlatform"] = "Plataforma:",

            ["RomFieldHeader"] = "Cabecera ROM:",

            ["RomFieldCode"] = "Código del juego:",

            ["RomFieldRegion"] = "Región:",

            ["RomFieldSize"] = "Tamaño:",

            ["RomFieldRaHash"] = "Hash de RetroAchievements:",

            ["RomFieldSavSave"] = "Guardado en cartucho (.sav):",

            ["RomFieldSavSize"] = "Tamaño de .sav:",

            ["RomSavNotCreated"] = "Aún no creado",

            ["CheatsHardcoreLocked"] = "Modo Extremo RetroAchievements activo: trucos bloqueados.",

            ["CheatsNoneAdded"] = "Aún no hay trucos añadidos.",

            ["CheatNamePlaceholder"] = "Nombre del truco",

            ["CheatCodePlaceholder"] = "Código (GameShark, ActionReplay o GameGenie)",

            ["BtnAddCheatCode"] = "Añadir código",
            ["BtnAddToCheatCode"] = "Añadir al código",
            ["FilterAllPlatforms"] = "Todas las plataformas",

            ["BootInitCore"] = "Inicializando núcleo y carcasa 3D...",

            ["BootCoreSkipHintFmt"] = "Núcleo: {0} | 60 Hz | Clic para omitir",

            ["SkinNoneUpper"] = "SIN CARCASA",

            ["SkinNoneLabel"] = "Sin carcasa",

            ["HudSkinBtn"] = "Carcasa 3D",

            ["HudOverlayBtn"] = "Botones en pantalla",

            ["HudRewindBtn"] = "Rebobinar",

            ["HudFastForwardFmt"] = "Avance rápido ({0:0.#}x)",

            ["HudFullscreenBtn"] = "Pantalla completa (F11)",

            ["HudSaveStateBtn"] = "Guardar (F5)",

            ["HudLoadStateBtn"] = "Cargar (F8)",

            ["HudScreenshotBtn"] = "Captura (F12)",

            ["HudPauseBtn"] = "Pausa (Esc)",

            ["HudExitBtn"] = "Salir",

            ["HudRumbleSuffix"] = " | Vibración",

            ["HudRewindDone"] = "Rebobinado completado",

            ["HudScreenshotSavedFmt"] = "Captura guardada: {0}",

            ["HudScreenshotErrFmt"] = "Error de captura: {0}",

            ["PauseEscResume"] = "ESC - Reanudar",

            ["PauseBtnResume"] = "Reanudar",

            ["PauseBtnRewind"] = "Rebobinar",

            ["PauseBtnReset"] = "Reiniciar",

            ["PauseBtnExitLib"] = "Salir a la biblioteca",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS HARDCORE",

            ["PauseSaveBtn"] = "Guardar",

            ["PauseLoadBtn"] = "Cargar",

            ["PauseActivePlatFmt"] = "Plataforma activa: {0}",

            ["PausePatchesTitle"] = "Parches ROM",

            ["PauseApplyPatchBtn"] = "Aplicar parche IPS/UPS/BPS...",

            ["PausePickPatchTitle"] = "Selecciona un parche (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "Gestor de trucos",

            ["RamTapNewSearch"] = "Pulsa 'Nueva búsqueda' para capturar la RAM",

            ["RamBtnNewSearch"] = "Nueva búsqueda",

            ["RamRegionLabel"] = "Región de memoria:",

            ["RamSizeLabel"] = "Tamaño del valor:",

            ["Ram8Bit"] = "8 bits (1 byte)",

            ["Ram16Bit"] = "16 bits (2 bytes)",

            ["Ram32Bit"] = "32 bits (4 bytes)",

            ["RamSearchValueHint"] = "Valor a buscar",

            ["RamWriteValueHint"] = "Valor a escribir",

            ["RamSnapshotFmt"] = "Captura creada: {0} direcciones",

            ["RamEq"] = "Igual",

            ["RamGt"] = "Mayor",

            ["RamLt"] = "Menor",

            ["RamInc"] = "Aumentó",

            ["RamDec"] = "Disminuyó",

            ["RamHitRowFmt"] = "{0}  |  Actual: {1} (0x{2:X})",

            ["RamBtnWrite"] = "Escribir",

            ["RamWroteFmt"] = "Escrito {0} en {1}",

            ["RamMatchesFmt"] = "Coincidencias: {0}",

            ["CoreConsoleReset"] = "Consola reiniciada",

            ["CoreSlowdownHardcoreBlocked"] = "Cámara lenta desactivada en modo Extremo",

            ["CoreStepHardcoreBlocked"] = "Avance por cuadro desactivado en Extremo",

            ["CorePatchHardcoreBlocked"] = "Aplicar parches en partida desactivado en Extremo",

            ["CorePatchAppliedFmt"] = "Parche aplicado: {0}",

            ["CoreStateSavedFmt"] = "Estado guardado en la ranura {0}",

            ["CoreStateLoadedFmt"] = "Estado cargado de la ranura {0}",

            ["CoreLoadHardcoreBlocked"] = "Cargar estados desactivado en Extremo",

            ["CoreRewindHardcoreBlocked"] = "Rebobinado desactivado en Extremo",

            ["CoreLinkTimeoutFmt"] = "Tiempo agotado: {0}:{1}",

            ["CoreLinkActiveFmt"] = "Enlace activo: {0}",

            ["CoreLinkErrorFmt"] = "Error enlace ({0}): {1}",

            ["CoreLinkDisconnected"] = "Enlace desconectado",

            ["CoreRamHardcoreBlocked"] = "Buscador RAM desactivado en Extremo",

            ["CoreWriteRamHardcoreBlocked"] = "Escritura en memoria desactivada en Extremo",

            ["CoreHardcoreActivated"] = "Extremo activado: consola reiniciada, trucos y carga desactivados",

            ["CoreSwitchedCasual"] = "Cambiado a modo Casual (sin reinicio)",

            ["CoreAchFallbackFmt"] = "Logro #{0}",

            ["CoreChallengeFallbackFmt"] = "Desafío #{0}",

            ["CoreLbFallbackFmt"] = "Clasificación #{0}",

            ["CheatDefaultName"] = "Truco",

            ["GpuBackendAuto"] = "Auto (Vulkan -> OpenGL/ANGLE -> Software, mín. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "Skia CPU por software (mín. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (mín. OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements: inicia sesión en Ajustes -> RetroAchievements",

            ["RaUiConnecting"] = "Conectando a retroachievements.org...",

            ["RaUiRefreshFailed"] = "Error al actualizar perfil",

            ["RaUiTestingServer"] = "Probando servidor RetroAchievements...",

            ["RaUiSyncingQueue"] = "Sincronizando cola sin conexión...",

            ["RaUiSyncedQueueFmt"] = "Sincronizado: {0} | Pendiente: {1}",

            ["RaUiLibraryGamesHeader"] = "JUEGOS DE BIBLIOTECA - PULSA PARA VER LOGROS Y CLASIFICACION64",

            ["RaUiNoGames"] = "Aún no hay juegos en la biblioteca.",

            ["RaUiPendingHash"] = "Hash pendiente",

            ["RaUiInspectBtn"] = "Ver ->",

            ["RaUiConnectedFmt"] = "Conectado: {0}",

            ["RaUiNotConnected"] = "No conectado (Ajustes -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "Extremo: {0} pts  |  Casual: {1} pts  |  Rango: #{2}  |  Cola: {3}",

            ["RaUiPointsZero"] = "Puntos: 0 pts",

            ["RaUiModeHardcoreLong"] = "Modo: Extremo (carga de estado, rebobinado, trucos, RAM y overclock desactivados)",

            ["RaUiModeCasualLong"] = "Modo: Casual (estándar)",

            ["RaUiSignInFirst"] = "Inicia sesión en RetroAchievements primero en Ajustes.",

            ["RaUiLoadingForGameFmt"] = "Cargando logros de {0}...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4} pts) | {5} clasificaciones",

            ["RaUiNoSetHashFmt"] = "No se encontró un set oficial de RetroAchievements para {0} (hash {1}).",

            ["RaUiSelectedHeader"] = "LOGROS Y CLASIFICACION64 DEL JUEGO SELECCIONADO",

            ["RaUiSelectAnyHint"] = "Selecciona o inicia cualquier juego para ver logros, trofeos perdibles y clasificaciones.",

            ["RaUiNoLeaderboards"] = "No hay clasificaciones disponibles para este juego.",

            ["RaUiMissableTag"] = " [PERDIBLE]",

            ["RaUiChallengeTag"] = " [DESAFÍO ACTIVO]",

            ["RaBadgeLocked"] = "BLOQUEADO",

            ["RaBadgeHardcore"] = "EXTREMO",

            ["RaBadgeCasual"] = "CASUAL",

            ["RaBannerHardcore"] = "RetroAchievements - Extremo",

            ["RaBannerCasual"] = "RetroAchievements - Casual",

            ["RaTrophyUnlockedFmt"] = "TROFEO DESBLOQUEADO [{0}] (+{1} pts)",

            ["RaChallengeManyFmt"] = "Desafío activo ({0}): {1}",

            ["RaChallengeSingleFmt"] = "Desafío activo: {0}",

            ["RaLbBannerFmt"] = "Clasificación: {0}",

            ["RaLbSubmittedFmt"] = "Marca enviada: {0} ({1})",

            ["RaLbCanceledFmt"] = "Clasificación cancelada: {0}",

            ["RaSvcLoggedOut"] = "Sesión cerrada en RetroAchievements.",

            ["RaSvcCredsReq"] = "Introduce tu usuario y contraseña de RetroAchievements.",

            ["RaSvcConnectedFmt"] = "Conectado: {0} | Extremo: {1} pts | Casual: {2} pts",

            ["RaSvcLoginError"] = "Error de inicio de sesión",

            ["RaSvcInvalidCreds"] = "Credenciales no válidas",

            ["RaSvcNetErrFmt"] = "Error de red RA: {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} ms) - {1} | Extremo: {2} | Casual: {3}",

            ["RaSvcTokenRejectedFmt"] = "Token rechazado ({0} ms)",

            ["RaSvcReachableFmt"] = "Servidor accesible ({0} ms) - Inicia sesión para ver logros",

            ["RaSvcErrFmt"] = "Error: {0}",

            ["RaSvcProfileUpdatedFmt"] = "Perfil actualizado: {0} ({1} pts)",

            ["RaSvcGameFallbackFmt"] = "Juego #{0}",

            ["RaSvcInsufficientData"] = "Datos insuficientes para la sesión de RetroAchievements.",

            ["RaSvcHashNotFoundFmt"] = "Juego con hash {0} no encontrado en RetroAchievements.",

            ["RaSvcRecognizedFmt"] = "Juego reconocido ({0}), esperando al servidor RA.",

            ["RaSvcCheckErrFmt"] = "Error al verificar juego RA: {0}",

            ["SgwMissingDownloadUrl"] = "Falta la URL de descarga",

            ["SgwHtmlInsteadOfRom"] = "El servidor devolvió HTML en lugar de una ROM",

            ["SgwExtractingArchive"] = "Extrayendo archivo...",

            ["SgwArchiveNoValidRom"] = "El archivo no contiene una ROM N64 / 64DD / iQue / Aleck 64 valida",

            ["SgwStagedVerifyFailed"] = "Error al verificar la ROM descargada",

            ["SgwUnsafeDestName"] = "Nombre de archivo de destino no seguro",

            ["SgwMigratingSaves"] = "Migrando partidas...",

            ["SgwFinalVerifyFailed"] = "Error en la verificación final de la ROM",

            ["SgwInspectFailed"] = "Error al inspeccionar la ROM descargada",

            ["SgwUnexpectedRespFmt"] = "Tipo de respuesta inesperado: {0}",

            ["SgwDownloadingShort"] = "Descargando...",

            ["StudioTitle"] = "ESTUDIO DE CARCASAS 3D Y BOTON64 POR SISTEMA",

            ["StudioSubtitle"] = "Configura el skin 3D, superposicion, botones y shader para las 7 plataformas N64.",

            ["StudioPickSkinFmt"] = "SELECCIÓN DE CARCASA 3D PARA {0}",

            ["StudioSkinDimmingLong"] = "Atenuación nocturna de carcasa 3D",

            ["StudioOverlayProfileFmt"] = "PERFIL DE BOTON64 Y CALCO INDEPENDIENTE PARA {0}",

            ["StudioOverlayLayoutLabel"] = "Diseño del calco:",

            ["StudioBtnStyleLabel"] = "Estilo de botones:",

            ["StudioOverlayOpacityLabel"] = "Opacidad:",

            ["StudioOverlayScaleLabel"] = "Escala de botones:",

            ["StudioShowButtonsChk"] = "Mostrar panel de botones interactivos",

            ["StudioShowShouldersChk"] = "Mostrar botones de plataforma (64DD / Mic / Moneda)",

            ["StudioSeparateABChk"] = "Botones A y B separados",

            ["StudioAbSpacingLabel"] = "Separación A y B (%):",

            ["StudioOverlayPreviewHdr"] = "VISTA PREVIA",

            ["StudioScreenShaderHdrFmt"] = "TAMAÑO, POSICIÓN Y SHADER RETROARCH PARA {0}",

            ["StudioPresetInsideSkin"] = "Dentro de carcasa 3D",

            ["StudioPresetMaxAspect"] = "Máximo (Proporción)",

            ["StudioPresetFullscreen"] = "Pantalla completa (100%)",

            ["StudioPresetPixelPerfect"] = "Píxel perfecto",

            ["StudioAutoHideSkinFs"] = "Ocultar carcasa 3D en pantalla completa",

            ["StudioCustomRectChk"] = "Activar tamaño y posición personalizados",

            ["StudioScreenW"] = "Ancho de pantalla (%):",

            ["StudioScreenH"] = "Alto de pantalla (%):",

            ["StudioScreenPosX"] = "Posición X (centro %):",

            ["StudioScreenPosY"] = "Posición Y (centro %):",

            ["StudioScreenRotLabel"] = "Rotación de pantalla:",

            ["StudioDeg0"] = "0 grados",

            ["StudioDeg90"] = "90 grados",

            ["StudioDeg180"] = "180 grados",

            ["StudioDeg270"] = "270 grados",

            ["StudioShaderOffBuiltin"] = "Desactivado (Integrado)",

            ["StudioShaderLabel"] = "Shader RetroArch (.slangp):",

            ["StudioResetGeoBtn"] = "Restablecer geometría",

            ["SetSearchNotFoundFmt"] = "No se encontraron resultados para '{0}'.",

            ["SetCpuCoresInfoFmt"] = "Núcleos CPU: {0} | SO 64 bits: {1} | Recomendado: {2}",

            ["SetHwAuto"] = "Detección automática",

            ["SetSkipBios"] = "Omitir intro de BIOS al iniciar",

            ["SetRewindBlocked"] = "Activar rebobinado (bloqueado en Extremo)",

            ["SetRewindEnable"] = "Rebobinar",

            ["SetRunAheadLabel"] = "Cuadros Run-Ahead:",

            ["SetRewindBufLabel"] = "Búfer de rebobinado:",

            ["SetFastForwardLabel"] = "Velocidad de avance rápido:",
            ["SetRewindSpeedLabel"] = "Velocidad de rebobinado:",
            ["GamepadP1Label"] = "Jugador 1",
            ["GamepadP2Label"] = "Jugador 2",
            ["GamepadSwapPlayers"] = "Intercambiar Jugador 1 / Jugador 2",
            ["GamepadConnectedFmt"] = "Conectado (Mando #{0})",
            ["GamepadDisconnected"] = "Desconectado",

            ["SetSecBiosFiles"] = "Archivos BIOS 64DD (opcional)",

            ["SetSecVidScale"] = "Escala interna (1x..4x), reescalado y rendimiento",

            ["SetVidInternalScale"] = "Resolución interna:",

            ["SetScale1xLong"] = "1x Nativo (320x240)",

            ["SetScale1xShort"] = "1x Nativo",

            ["SetUpscalerNearestDesc"] = "Nearest (Sin suavizado)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (Suavizado diagonal)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (Pixel-art clásico)",

            ["SetUpscalerMmpxDesc"] = "MMPX Sharp (Bordes nítidos)",

            ["SetUpscalerLcdDesc"] = "LCD Subpixel HD (Rejilla HD)",

            ["SetUpscalerCrtDesc"] = "CRT Scanlines HD (Líneas CRT HD)",

            ["SetCpuOverclockHardcore"] = "Overclock CPU (Extremo 100%):",

            ["SetCpuOverclockLabel"] = "Frecuencia de CPU (Overclock):",

            ["SetFrameSkipLabel"] = "Salto de fotogramas:",

            ["SetFrameSkip0"] = "Desactivado (0)",

            ["SetFrameSkip1"] = "1 cuadro",

            ["SetFrameSkip2"] = "2 cuadros",

            ["SetFrameSkip3"] = "3 cuadros",

            ["SetFrameSkip4"] = "4 cuadros",

            ["SetSecVidColor"] = "Correccion de color, paletas N64 y overscan",

            ["SetColorModesLabel"] = "Modo de correccion de color:",

            ["SetColorOff"] = "Desactivada (RGB sin procesar)",

            ["SetColorCurves"] = "Curvas precisas (Correct Curves)",

            ["SetColorModBal"] = "Equilibrado moderno (Balanced)",

            ["SetColorModBoost"] = "Impulso moderno (Modern Boost)",

            ["SetColorReduce"] = "Contraste reducido",

            ["SetColorLow"] = "Bajo contraste",

            ["SetColorModAcc"] = "Preciso moderno (Modern Accurate)",

            ["SetVideoFilterLabel"] = "Filtro:",

            ["SetAspectModeLabel"] = "Escala de relación de aspecto:",

            ["SetAspectKeep"] = "Mantener relación de aspecto",

            ["SetAspectInt"] = "Entero (Píxel perfecto)",

            ["SetAspectStretch"] = "Estirar al área visible",

            ["SetGhostingCheck"] = "Efecto fantasma LCD:",

            ["SetBoot3dCheck"] = "Mostrar intro 3D al iniciar juego (STORM)",

            ["SetDownloadingCovers"] = "Descargando carátulas faltantes...",

            ["SetCoverCacheClearedFmt"] = "Caché de carátulas vaciada ({0} archivos)",

            ["MpUiStatusFmt"] = "Estado: {0}",

            ["MpUiActiveLineFmt"] = "Modo: {0} | Jugadores: {1} | Puerto: {2} | Ping: {3} ms",

            ["MpUiBannerDesc"] = "Configura Four Score de 4 jugadores, pistola Rumble Pak Puerto 2, auto-insercion 64DD y monedas.",

            ["MpUiLinkModeLabel"] = "Modo de enlace:",

            ["MpUiRoomNameLabel"] = "Nombre de sala:",

            ["MpUiPortLabel"] = "Puerto (Datos / TCP):",

            ["MpUiConnectingFmt"] = "Conectando: {0}...",

            ["MpUiStartedFmt"] = "Enlace iniciado: {0}",

            ["MpUiStartHint"] = "Inicia un juego primero o verifica IP y puerto",

            ["MpUiScanningLan"] = "Escaneando red local (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "{0} sala(s) LAN encontrada(s)",

            ["MpUiNoRooms"] = "No se encontraron salas LAN activas",

            ["MpUiJoinArrow"] = "Unirse ->",

            ["AudSecDsp"] = "Audio 48000 Hz, filtro paso alto y mezclador 6 canales",

            ["AudHpLabel"] = "Filtro paso alto:",

            ["AudHpOff"] = "Desactivado",

            ["AudHpAcc"] = "Preciso (Accurate)",

            ["AudHpDc"] = "Eliminar desplazamiento DC",

            ["AudInterpLabel"] = "Interpolación de audio:",

            ["AudInterpNear"] = "Más cercano (Nearest)",

            ["AudInterpLin"] = "Lineal (Linear)",

            ["AudInterpHerm"] = "Cúbica de Hermite (Alta calidad)",

            ["AudDrcLabel"] = "Control dinámico de tasa (DRC)",

            ["AudMuteLabel"] = "Silenciar audio",

            ["AudMasterVolLabel"] = "Volumen maestro:",

            ["AudCh1"] = "Canal 1: Flujo AI principal (PCM I/D)",

            ["AudCh2"] = "Canal 2: Síntesis RSP",

            ["AudCh3"] = "Canal 3: Música y efectos",

            ["AudCh4"] = "Canal 4: Ambiente y dinámica",

            ["AudCh5"] = "Canal 5: Búfer de muestras DMA",

            ["AudCh6"] = "Canal 6: Reverberación y subgraves",

            ["AudUiSoundsLabel"] = "Sonidos táctiles de interfaz STORM",
            ["AudStereoPanoramaTitle"] = "Panorama estereo",
            ["AudStereoPanoramaOff"] = "Desactivado",
            ["AudStereoPanoramaLevelFmt"] = "Nivel {0} / 12",
            ["TvCalTitle"] = "Calibracion de TV",
            ["TvCalDesc"] = "Nieve blanca analogica CRT y cartas de ajuste clasicas",
            ["TvCalOpenBtn"] = "Abrir visor de calibracion",
            ["TvCalBgToggle"] = "Activar como fondo del emulador",
            ["TvCalHudHint"] = "Izquierda/Derecha - carta | Enter/Espacio - HUD | Esc - salir",
            ["TvModeOff"] = "Desactivado",
            ["TvModeWhiteSnow"] = "Nieve blanca",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "Barras EBU",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "Carta de ajuste RCA",

            ["SetSecSkins"] = "Carcasas 3D y botones por sistema",

            ["SetSkinDimLabel"] = "Atenuación nocturna de carcasa 3D",

            ["SetOpenStudioBtn"] = "Abrir estudio de carcasas 3D con vista previa",

            ["SetSecKeyboard"] = "Asignación de teclado (pulsa una tecla)",

            ["KeyUpLabel"] = "Cruceta: Arriba",

            ["KeyDownLabel"] = "Cruceta: Abajo",

            ["KeyLeftLabel"] = "Cruceta: Izquierda",

            ["KeyRightLabel"] = "Cruceta: Derecha",

            ["KeyALabel"] = "Botón A",

            ["KeyBLabel"] = "Botón B",

            ["KeyStartLabel"] = "Botón Start",

            ["KeySelectLabel"] = "Botón Select",

            ["KeyFfLabel"] = "Avance rápido",

            ["KeyRewindLabel"] = "Rebobinado",

            ["SetPressKeyWait"] = "Pulsa una tecla...",

            ["SetSecXinput"] = "Mando XInput y sensores de cartucho",

            ["SetXinputStatusLabel"] = "Estado XInput:",

            ["SetXinputActive"] = "Controlador XInput activo (conecta mando Xbox / compatible)",

            ["SetXinputUnavail"] = "XInput no disponible",

            ["SetXinputRumble"] = "Enviar vibración del cartucho al mando XInput",

            ["SetRtcSync"] = "Usar hora del PC para el reloj RTC",

            ["SetTiltXLabel"] = "Sensor de inclinación Tilt X:",

            ["SetGyroZLabel"] = "Eje Gyro Z:",

            ["SetSecRaAccount"] = "Cuenta RetroAchievements (Estado y Puntos)",

            ["SetRaNotLinked"] = "Cuenta RetroAchievements no conectada",

            ["SetRaRankWord"] = "Rango:",

            ["SetRaLoginDesc"] = "Introduce usuario y contraseña de RetroAchievements para sincronizar",

            ["SetRaUserLabel"] = "Usuario:",

            ["SetRaPassLabel"] = "Contraseña (no se guarda):",

            ["SetRaPassHint"] = "Introduce contraseña de RetroAchievements",

            ["SetRaBtnSignIn"] = "Iniciar sesión en RetroAchievements",

            ["SetRaAuthorizing"] = "Autenticando en retroachievements.org...",

            ["SetRaBtnSignOut"] = "Cerrar sesión",

            ["SetRaHardcoreLong"] = "Modo Extremo (desactiva carga de estados, rebobinado, trucos, RAM y overclock)",

            ["SetRaConfirmTitleMsg"] = "Cambiar a modo Extremo durante la partida reiniciará la consola y desactivará trucos, carga, rebobinado, RAM y overclock.",

            ["SetBtnConfirmRestart"] = "Confirmar y reiniciar",

            ["SetRaRichPres"] = "Estado Rich Presence (siempre activo en Extremo)",

            ["SetRaEnableChk"] = "Activar RetroAchievements",

            ["SetRaEncoreChk"] = "Modo Encore (reactivar logros ya desbloqueados)",

            ["SetRaUnofficialChk"] = "Logros no oficiales",

            ["SetRaNotifPopupsChk"] = "Notificaciones en partida",

            ["SetRaLbEvalChk"] = "Evaluación de clasificaciones (siempre en Extremo)",

            ["SetRaLbPopupsChk"] = "Mostrar avisos de clasificación",

            ["SetRaChallengeIndChk"] = "Indicadores de progreso y desafíos",

            ["SetSecThemes9"] = "Tema",

            ["SetSecAccents13"] = "Color de acento",

            ["SetAccentByTheme"] = "Predeterminado del tema",

            ["SetSecFonts10"] = "Fuentes de interfaz (10 opciones)",

            ["SetSecLangUpdater"] = "Idioma y actualización auto (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "Idioma de la aplicación:",

            ["SetAutoCheckUpdatesChk"] = "Buscar actualizaciones",

            ["SetBtnCheckUpdatesNow"] = "Buscar actualizaciones ahora",

            ["SetSecAboutOpenSource"] = "Acerca de y créditos",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - Software 100% gratuito de código abierto (MPL-2.0): sin anuncios, suscripciones ni telemetría.",

            ["SetGithubSourceBtn"] = "Código fuente en GitHub",

            ["AboutCreditsBody"] = "Núcleo y plugins: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\nGráficos y tecnología: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "Galería de shaders y filtros",

            ["ShaderCatAll"] = "Todos",

            ["ShaderCatBuiltin"] = "Integrados",

            ["ShaderCatFeatured"] = "Destacados",

            ["ShaderCatHandheld"] = "Matriz (LCD)",

            ["ShaderCatCrt"] = "CRT",

            ["ShaderCatPixel"] = "Pixel Art",

            ["ShaderCatUpscale"] = "Reescalado",

            ["ShaderCatAnalog"] = "Analógico",

            ["ShaderCatCustom"] = "Personalizados",

            ["ShaderPreviewOriginal"] = "Original",

            ["ShaderPreviewAfter"] = "Vista previa",

            ["ShaderPreviewSplit"] = "Dividido",

            ["ShaderPreviewModeAfter"] = "Después",

            ["ShaderPreviewModeBefore"] = "Antes",

            ["ShaderSearchHint"] = "Buscar shaders...",

            ["ShaderGalleryEmpty"] = "Sin shaders coincidentes",

            ["BtnApply"] = "Aplicar",

            ["UpdateModalMoveToBackground"] = "En segundo plano",

            ["StatsExportJson"] = "Exportar JSON",

            ["StatsExportCsv"] = "Exportar CSV",

            ["StatsExportedFmt"] = "Estadísticas exportadas: {0}",

            ["AboutCreditsTitle"] = "Créditos y componentes de código abierto",

            ["AudMuteFfLabel"] = "Silenciar en avance rápido",

            ["CheatValidationEmpty"] = "Introduce el nombre y el código del truco.",

            ["CmdCycleThemeSub"] = "Cambiar al siguiente de los 9 temas (STORM)",

            ["CmdCycleThemeTitle"] = "Cambiar tema",

            ["CommonDisabled"] = "Desactivado",

            ["CommonEnabled"] = "Activado",

            ["DropImportSubAll"] = "Compatible con .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z y carpetas",

            ["HudAudioMuted"] = "Audio silenciado",

            ["HudAudioUnmuted"] = "Audio reactivado",

            ["HudExitFullscreenBanner"] = "Salir de pantalla completa (F11)",

            ["HudFpsOverlayOff"] = "Superposición de FPS oculta",

            ["HudFpsOverlayOn"] = "Superposición de FPS visible",

            ["HudShakeBtn"] = "Agitar",

            ["HudSlotSelectedFmt"] = "Ranura de guardado {0} seleccionada",

            ["HudVolumeFmt"] = "Volumen: {0}%",

            ["KeyPowerLabel"] = "Boton Power",

            ["SetSkinEnable3d"] = "Mostrar carcasa 3D de consola (desactivada por defecto)",

            ["StudioShowTurboChk"] = "Mostrar botones Turbo en pantalla (TA / TB)",

            ["KeyTurboALabel"] = "Turbo A (autodisparo)",

            ["KeyTurboBLabel"] = "Turbo B (autodisparo)",

            ["SetTurboRateLabel"] = "Frecuencia Turbo:",
            ["SetAnalogDeadzoneLabel"] = "Zona muerta de sticks:",

            ["SetXinputXyTurbo"] = "Usar botones X / Y del mando como Turbo A / Turbo B",

            ["SetRightStickSection"] = "Asignación del stick analógico derecho",

            ["SetRsLeft"] = "Stick derecho Izquierda:",

            ["SetRsRight"] = "Stick derecho Derecha:",

            ["SetRsUp"] = "Stick derecho Arriba:",

            ["SetRsDown"] = "Stick derecho Abajo:",

            ["RsActNone"] = "Desactivado",

            ["BezelSectionTitle"] = "Marcos Bezel y Arte Lateral (Auto-Adaptable)",

            ["BezelThemeLabel"] = "Estilo de bezel:",

            ["StudioPickBezelFmt"] = "Bezel {0} (Horizontal / Vertical automático)",

            ["BezelImportPngBtn"] = "Importar Bezel PNG...",

            ["BezelDimmingSlider"] = "Brillo del marco:",

            ["BezelStyleNone"] = "Ninguno",

            ["BezelStyleHardwareArt"] = "Arte Hardware",

            ["BezelStyleCartridge"] = "Cartucho Retro",

            ["BezelStyleSuperBorder"] = "Marco Estudio",

            ["BezelStyleCyberArcade"] = "Ciber Arcade",

            ["BezelStyleMuseumDark"] = "Metal Oscuro",

            ["BezelStyleRetroMagazine"] = "Retro 90s",

            ["BezelStyleCustom"] = "PNG Personalizado",

            ["StudioImportShaderBtn"] = "Importar Shader (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "Paleta de comandos (Ctrl+K)",

            ["MenuTools"] = "Herramientas",

            ["RomDetailsRaAccountRow"] = "Cuenta:",

            ["RomDetailsRaLoadBtn"] = "Cargar logros",

            ["RomDetailsRaModeRow"] = "Modo:",

            ["RomDetailsRaNoSessionHint"] = "Pulsa \"Cargar logros\" para ver la lista de logros y el progreso de este juego.",

            ["RomDetailsRaOpenHubBtn"] = "Abrir centro de logros",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} logros ({2}/{3} puntos)",

            ["RomDetailsTabAchievements"] = "Logros",

            ["SetCloseToTrayChk"] = "Minimizar a la bandeja del sistema al cerrar la ventana",

            ["SetResetKeysDefaultBtn"] = "Restablecer teclas predeterminadas",

            ["SetShowFpsOverlayChk"] = "Mostrar superposición de FPS y tiempo de cuadro (F3)",

            ["StatusAudioMuted"] = "Sin sonido",

            ["StatusGpuAuto"] = "GPU: Auto",

            ["StatusGpuDeviceLabel"] = "Procesador gráfico",

            ["ThemeSubCyberpunk"] = "Night City neón: amarillo y rosa",

            ["ThemeSubDark"] = "Pizarra ciber y cian",

            ["ThemeSubDay"] = "Claro de alto contraste y azul océano",

            ["ThemeSubElemental"] = "Esmeralda matriz y bosque ciber",

            ["ThemeSubFantasy"] = "Oro real y azul medianoche",

            ["ThemeSubMidnight"] = "Amatista oscura y violeta neón",

            ["ThemeSubNight"] = "Negro puro OLED y cian eléctrico",

            ["ThemeSubStorm"] = "Plasma aurora y magenta eléctrico",

            ["ThemeSubWh40k"] = "Oro gótico imperial y titanio oscuro",

            ["UpdateSourceAsk"] = "Preguntar siempre",

            ["ViewToggleLabel"] = "Vista",

            ["NavNetplay"] = "Perifericos",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "SALAS LAN DETECTADAS",

            ["SetUpdateMirrorStatusFmt"] = "Versión actual: {0}. Espejos: GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "Softcore",

            ["RaMetricHardcore2x"] = "Hardcore (2x pts)",

            ["MpTabSubtitle"] = "4P Controllers, Pistola Rumble Pak, Disco 64DD y Monedas",

            ["SetScale2xLong"] = "2x Nativo (640x480)",

            ["SetScale3xLong"] = "3x Nativo (960x720)",

            ["SetScale4xLong"] = "4x Nativo (1280x960)",

            ["RendererApiInfoFormat"] = "API del dispositivo: Vulkan {0} (mín. 1.1) | OpenGL: {1} (mín. 3.0)",

            ["RendererOpenGlDesc"] = "Máxima compatibilidad con GPUs antiguas y controladores (mín. OpenGL 3.0)",

            ["RendererVulkanDesc"] = "Canal GPU rápido predeterminado con respaldo automático a OpenGL (mín. Vulkan 1.0)",

            ["OptLiteDesc"] = "Carga mínima: desactiva shaders pesados, FSR 3 y generación de fotogramas",

            ["OptBalancedDesc"] = "Equilibrio óptimo entre 60 FPS, rebobinado (16 MB) y gráficos LCD nítidos",

            ["OptPerformanceDesc"] = "Máximo rendimiento con Run-Ahead de 1 fotograma y escalado GPU completo",

            ["OptAccuracyDesc"] = "Interpolación de audio Hermite y búfer de rebobinado de 24 MB para máxima precisión",

            ["StormCompilerModeBalancedDesc"] = "Ejecución VR4300/RDP equilibrada con ritmo fluido y sin artefactos",

            ["StormCompilerModePerformanceDesc"] = "Pipeline RDP/RSP rápido para máximo rendimiento en cualquier dispositivo",

            ["StormCompilerModeMaximumDesc"] = "Pipeline STORM COMPILER completo: FastMem + SIMD + líneas delta XOR y optimización",

            ["StormCompilerModeAuto"] = "Auto (Adaptativo)",

            ["StormCompilerModeAutoDesc"] = "Selecciona automáticamente el perfil STORM COMPILER óptimo para este PC y juego",

            ["StormCompilerModeCompatibility"] = "Compatibilidad (Seguro)",

            ["StormCompilerModeCompatibilityDesc"] = "Ejecución escalar segura sin omisión de bucles inactivos",

            ["StormCompilerModeUltra"] = "Ultra (STORM COMPILER Max)",

            ["StormCompilerModeUltraDesc"] = "Flujo máximo STORM COMPILER: FastMem + SIMD SSE2 + optimización XOR",

            ["FilterNearestDesc"] = "Píxeles nítidos sin interpolación",

            ["FilterBilinearDesc"] = "Suavizado lineal de textura",

            ["FilterLcdGridDesc"] = "Matriz de puntos y cuadrícula de píxeles clásica",

            ["FilterRgbSubpixelDesc"] = "Disposición RGB auténtica de subpíxeles LCD",

            ["FilterXbrzLiteDesc"] = "Suavizado ligero de bordes diagonales",

            ["FilterCrtScanlinesDesc"] = "Líneas de barrido CRT retro",

            ["FilterSharpBilinearDesc"] = "Escalado bilineal nítido sin desenfoque",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (EASU + RCAS)",

            ["FilterFsr3Desc"] = "AMD FSR 3 acumulación temporal con YCoCg y RCAS",

            ["FsrQuality0Desc"] = "Antialiasing temporal a resolución nativa completa (100%) sin reescalado",

            ["FsrQuality1Desc"] = "Escala interna 80% (1.25x) - nitidez superior recomendada",

            ["FsrQuality2Desc"] = "Escala interna 67% (1.50x) con alta nitidez visual y carga GPU equilibrada",

            ["FsrQuality3Desc"] = "Escala interna 59% (1.70x) que equilibra nitidez y fluidez",

            ["FsrQuality4Desc"] = "Escala interna 50% (2.00x) para mayor FPS en GPU de gama media",

            ["FsrQuality5Desc"] = "Escala interna 33% (3.00x) para máximo FPS en dispositivos modestos",

            ["Depth3dMode0Desc"] = "Salida 2D estándar sin paralaje de profundidad",

            ["Depth3dMode1Desc"] = "Separación dinámica de capas de profundidad",

            ["Depth3dMode2Desc"] = "Separación 3D estereoscópica rojo/cian para gafas 3D",

            ["Depth3dMode3Desc"] = "Par estéreo lado a lado para visores XR/VR y gafas AR",

            ["SetAspectKeepDesc"] = "Conserva la relación de aspecto original de la consola sin distorsión",

            ["SetAspectIntDesc"] = "Escalado entero estricto para píxeles totalmente nítidos",

            ["SetAspectStretchDesc"] = "Estira la imagen del juego para llenar toda la pantalla",

            ["FilterRusTranslations"] = "Traducidos",

            ["AboutDiagnosticsCopyBtn"] = "Copiar diagnóstico de GPU y sistema",

            ["AboutDiagnosticsCopied"] = "Diagnóstico copiado al portapapeles",

            ["SetShowTouchTitle"] = "Controles tactiles en pantalla",

            ["SetHideTouchGamepadTitle"] = "Ocultar controles tactiles al conectar un mando",

            ["SetFfModeLabel"] = "Modo de avance rapido",

            ["FfModeToggle"] = "Alternar (activar/desactivar al pulsar)",

            ["FfModeHold"] = "Mantener (acelerar mientras se pulsa)",

            ["KeyOpenMenu"] = "Abrir menu de pausa",

            ["KeyHoldFastForward"] = "Avance rapido (Mantener)",

            ["KeyToggleTouch"] = "Alternar controles tactiles",

            ["KeyLockScreenView"] = "Alternar bloqueo de vista",

            ["SetScreenViewLock"] = "Bloquear vista de pantalla",

            ["StatsTabOverview"] = "Resumen",

            ["StatsTabAnalytics"] = "Analitica",

            ["StatsTabByGame"] = "Por juego",

            ["StatsSummaryFmt"] = "Juegos: {0} | Jugados: {1} | Favoritos: {2} | Tiempo total: {3}h {4}m",

            ["StatsPlatformRowFmt"] = "{0}: {1} juegos ({2} min)",

            ["NavStats"] = "Estadisticas",

            ["FilterRecentPlayed"] = "Recientes",

            ["FilterUnplayed"] = "Sin jugar",

            ["FilterHasSaves"] = "Con partidas",

            ["UpdateHideBackground"] = "En segundo plano",

            ["StatsExportDoneFmt"] = "Estadísticas exportadas: {0}",

            ["StatsTotalGames"] = "Total de juegos",

            ["StatsTotalTime"] = "Última sesión",

            ["StatsTotalLaunches"] = "Inicios",

            ["StatsFavorites"] = "Favoritos",

            ["StatsMostPlayed"] = "Juego más jugado",

            ["ShaderPreviewBefore"] = "ANTES",

            ["ShaderApplyBtn"] = "Aplicar shader",

            ["SetBiosFds"] = "BIOS Nintendo 64DD (IPL.n64):",

            ["SetNesPalLabel"] = "Perfil de color Nintendo 64:",

            ["SetNesRegionLabel"] = "Region y frecuencia N64:",

            ["RegionAuto"] = "Automatico",

            ["SetRemoveSpriteLimit"] = "Quitar limite de 8 sprites por linea (menos parpadeo)",

            ["SetOverscanCrop"] = "Recortar bordes Overscan",

            ["SetShowTranslateBtnChk"] = "Mostrar boton de traduccion en pantalla (oculto por defecto)",

            ["HudFdsFlipBtn"] = "Girar Disco",

            ["HudFdsFlipDone"] = "Cara del disco 64DD cambiada",

            ["HudFdsEjectBtn"] = "Expulsar / Insertar",

            ["HudFdsEjectDone"] = "Bandeja 64DD alternada",

            ["HudInsertCoinBtn"] = "Insertar Moneda",

            ["HudInsertCoinDone"] = "Moneda insertada",

            ["HudTranslateBtn"] = "Traducir",

            ["HudTranslateReady"] = "Traduccion de pantalla lista",

            ["KeyMicLabel"] = "Microfono (VRU)",

            ["MpFourScoreLabel"] = "Four Score (4 jugadores):",

            ["MpFourScoreAuto"] = "Automático",

            ["MpFourScoreOn"] = "Activado (4 jugadores)",

            ["MpFourScoreOff"] = "Desactivado (2 jugadores)",

            ["MpZapperLabel"] = "Pistola Rumble Pak:",

            ["MpZapperAuto"] = "Auto",

            ["MpZapperPort2"] = "Puerto 2 Rumble Pak",

            ["MpZapperOff"] = "Desactivado",

            ["MpFdsAutoInsert"] = "Insertar automaticamente cara A 64DD al iniciar",

            ["MpStatusStandard"] = "Mandos estandar (2 jugadores)",

            ["MpStatusFourScore"] = "Four Score activo (4 jugadores)",

            ["MpStatusZapper"] = "Pistola Rumble Pak activa (Puerto 2)",

            ["SetSkinNesLabel"] = "Skin 3D N64:",

            ["SetSkinFamicomLabel"] = "Skin 3D de Nintendo 64DD:",

            ["SetSkinFdsLabel"] = "Skin 3D de Nintendo iQue Player:",

            ["SetSkinDendyLabel"] = "Skin 3D de Seta Aleck 64:",

            ["SetSkinVsLabel"] = "Skin 3D de Seta Aleck 64:",

            ["SetSkinPc10Label"] = "Skin 3D Seta Aleck 64:",

            ["SetSkinNmLabel"] = "Skin 3D N64:",

            ["StormCompilerModeLowLatency"] = "Baja latencia (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "Latencia mínima de entrada con run-ahead y sincronización RDP rápida",

            ["Np4HubTitle"] = "Multijugador (4 modos)",

            ["Np4ModeLocal"] = "Local",

            ["Np4ModeLan"] = "Red LAN",

            ["Np4ModeInternet"] = "Internet (SGW)",

            ["Np4ModeLocalNet"] = "Enlace por Red",

            ["Np4LocalDesc"] = "Juega en un dispositivo con mandos P1/P2+ y perifericos locales.",

            ["Np4LanDesc"] = "Crea o unete a una sala en Wi-Fi / Ethernet local por UDP o IP:Puerto.",

            ["Np4InternetDesc"] = "Crea o unete con codigo de sala mediante el servidor SGW.",

            ["Np4LocalNetDesc"] = "Tuneliza paquetes de enlace local por Internet con un codigo de sala SGW.",

            ["Np4RoomCodeLabel"] = "Codigo de sala",

            ["Np4RoomNameLabel"] = "Nombre de sala",

            ["Np4PlayerNameLabel"] = "Nombre jugador",

            ["Np4HostIpLabel"] = "IP del host",

            ["Np4PortLabel"] = "Puerto",

            ["Np4BtnStartLocal"] = "Activar Cooperativo Local",

            ["Np4BtnHostLan"] = "Crear LAN",

            ["Np4BtnJoinLan"] = "Unirse por IP",

            ["Np4BtnScanLan"] = "Buscar LAN",

            ["Np4BtnCreateRoom"] = "Crear Sala",

            ["Np4BtnJoinRoom"] = "Unirse con Codigo",

            ["Np4BtnListRooms"] = "Actualizar Salas",

            ["Np4BtnDisconnect"] = "Desconectar",

            ["Np4StatusIdle"] = "Desconectado",

            ["Np4StatusActiveFmt"] = "Activo: P{0} ({1}P, {2} ms)",

            ["Np4RoomsEmpty"] = "No se encontraron salas activas.",

            ["Np4LanRoomsHeader"] = "Salas LAN detectadas",

            ["Np4SgwRoomsHeader"] = "Salas Internet SGW",

            ["Np4RoomCreatedFmt"] = "Sala creada: {0}",

            ["Np4RoomJoinedFmt"] = "Unido a sala {0} (P{1})",

            ["Np4ErrorFmt"] = "Error de relay: {0}",

            ["Np4PacketsFmt"] = "TX {0} / RX {1}",

            ["Np4LocalStarted"] = "Multijugador local activo",

            ["SetSkinActiveLabel"] = "Carcasa 3D de consola:",

            ["SetN64RegionLabel"] = "Región de vídeo N64:",

            ["SetN64RdpLabel"] = "Modo gráfico STORM CORE:",

            ["SetN64CpuLabel"] = "Modo de núcleo CPU:",

            ["SetN64ExpPak"] = "Memoria RDRAM (Expansion Pak):",

            ["SetN64RspLabel"] = "Plugin de audio RSP:",

            ["SetN64Ram4Mb"] = "4 MB (Estándar)",

            ["SetN64Ram8Mb"] = "8 MB (Expansion Pak)",

            ["SetN64FbEmulation"] = "Emulación de framebuffer",

            ["SetN64CopyColorLabel"] = "Copiar color a RDRAM:",

            ["SetN64CopyColorOff"] = "Desactivado",

            ["SetN64CopyColorSync"] = "Síncrono",

            ["SetN64CopyColorAsync"] = "Asíncrono",

            ["SetN64HwLighting"] = "Iluminación por hardware",

            ["SetN64NativeResLabel"] = "Factor de resolución nativa:",

            ["SetN64NativeResOff"] = "Desactivado",

            ["SetN64CountPerOpLabel"] = "CountPerOp:",

            ["LeftHandedMode"] = "Modo para zurdos",

            ["SetBios64ddIpl"] = "BIOS IPL 64DD (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "BIOS Aleck 64 (aleck64.zip):",

            ["HudDdFlipBtn"] = "Voltear cara 64DD",

            ["HudDdFlipDone"] = "Cara del disco 64DD volteada",

            ["HudDdEjectBtn"] = "Expulsar / Insertar 64DD",

            ["HudDdEjectDone"] = "Disco 64DD alternado",

            ["SetDreamRegionLabel"] = "Región Dreamcast:",

            ["SetDreamCable"] = "Modo de cable de vídeo:",

            ["SetDreamWidescreen"] = "Parche panorámico 16:9",

            ["SetDreamPerPixel"] = "Ordenación alfa por píxel",

            ["SetDreamVmuPip"] = "Mostrar pantalla LCD VMU en vivo",

            ["SetBiosDcDir"] = "Carpeta BIOS Dreamcast:",

            ["SetBiosVmu"] = "BIOS VMU (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "Cambiar al siguiente disco",

            ["HudDiscNextDone"] = "Cambiado al siguiente disco",

            ["SettingsWindowTitle"] = "Ajustes",
            ["SettingsRestoreDefaultsBtn"] = "Restablecer",
            ["ActionOk"] = "Aceptar",
            ["RestoreDefaultsConfirmMsg"] = "Ajustes restablecidos por defecto",
            ["ViewModeGrid"] = "Cuadrícula",
            ["ViewModeList"] = "Lista",
            ["PlatformAllOption"] = "Todas las plataformas",
            ["SortByTitle"] = "Por título",
            ["SortByRecent"] = "Jugados recientemente",
            ["SortByMostPlayed"] = "Más jugados",
            ["SortBySize"] = "Por tamaño",
            ["StatusBarCustomize"] = "Barra de estado",
            ["StatusBarShowSpeed"] = "Velocidad (%)",
            ["StatusBarShowFps"] = "Fotogramas (FPS)",
            ["StatusBarShowFrametime"] = "Tiempo de cuadro (ms)",
            ["StatusBarShowRam"] = "Memoria (MB)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} ms",
            ["StatusBarRamFmt"] = "{0} MB",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (Rendimiento)",
            ["SetN64RdpAccurate"] = "STORM CORE (Precisión por ciclo)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (Rápido)",
            ["SetN64RspLle"] = "LLE (Precisión por ciclo)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "Intérprete con caché",
            ["SetCpuPureInterp"] = "Intérprete puro",
            ["PakPortFmt"] = "Controller Pak (Puerto {0}):",
            ["PakNone"] = "Ninguno",
            ["PakMemPak"] = "Memory Pak",
            ["PakRumble"] = "Puerto 2 Rumble Pak",
            ["PakTransfer"] = "Transfer Pak",
            ["SkinN64Charcoal"] = "N64 Gris carbón",
            ["SkinN64FuntasticGrape"] = "Funtastic Púrpura uva",
            ["SkinN64FuntasticIce"] = "Funtastic Azul hielo",
            ["SkinN64FuntasticJungle"] = "Funtastic Verde jungla",
            ["SkinN64FuntasticFire"] = "Funtastic Naranja fuego",
            ["SkinN64FuntasticWatermelon"] = "Funtastic Rojo sandía",
            ["SkinN64FuntasticSmoke"] = "Funtastic Negro ahumado",
            ["SkinN64PikachuBlue"] = "Pikachu N64 Azul",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD Unidad carbón",
            ["SkinN64DdRandnetBlue"] = "64DD Azul Randnet",
            ["SkinN64DdDevAmber"] = "64DD Ámbar de desarrollo",
            ["SkinN64DdFzeroRed"] = "64DD F-Zero Carmesí",
            ["SkinN64DdMarioArtist"] = "64DD Estudio Mario Artist",
            ["SkinN64DdBrushedTitanium"] = "64DD Titanio cepillado",
            ["SkinN64DdGoldEdition"] = "64DD Oro campeonato",
            ["SkinN64DdTransparentCrystal"] = "64DD Cristal transparente",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue Pizarra clásico",
            ["SkinIqueGlacierWhite"] = "iQue Blanco glaciar",
            ["SkinIqueJadeEmerald"] = "iQue Esmeralda jade",
            ["SkinIqueCrimsonDragon"] = "iQue Dragón carmesí",
            ["SkinIqueCobaltBlue"] = "iQue Azul cobalto",
            ["SkinIqueCarbonPro"] = "iQue Carbono Pro",
            ["SkinIqueGoldEdition"] = "iQue Edición dorada",
            ["SkinIqueTransparentCrystal"] = "iQue Cristal transparente",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 Rojo arcade",
            ["SkinAleck64CyberNavy"] = "Aleck 64 Azul marino cibernético",
            ["SkinAleck64NeoSteel"] = "Aleck 64 Acero neo",
            ["SkinAleck64AmberCrt"] = "Aleck 64 CRT ámbar",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 Mueble esmeralda",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 Negro medianoche",
            ["SkinAleck64GoldEdition"] = "Aleck 64 Edición oro",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 Mueble cristal",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "NUBE",
            ["BtnDelete"] = "Eliminar",
            ["ConfirmDeleteTitle"] = "¿Eliminar el juego del disco?",
            ["ConfirmDeleteMsgFmt"] = "El archivo \"{1}\" ({0}) se eliminará permanentemente del disco. Tus partidas guardadas permanecerán intactas.",
            ["CtxDeleteGame"] = "Eliminar juego...",
            ["CtxOpenFolder"] = "Abrir carpeta contenedora",
            ["ErrDeleteCloudBlocked"] = "Los juegos en la nube de STORM GAMES WORLD no se pueden eliminar del disco.",
            ["OptSgwDirectPlay"] = "Inicio directo de juegos de STORM GAMES WORLD (sin descarga manual)",
            ["SgwStreamLaunchingTitle"] = "Cargando juego desde STORM GAMES WORLD...",
            ["ToastGameDeletedFmt"] = "Juego eliminado del disco: {0}",
            ["RemovableDrivesLabel"] = "Unidades extraíbles (USB / microSD):",
        },

        ["it"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "Tasti rapidi gamepad (XInput)",
            ["KeySlotPrevLabel"] = "Slot precedente",
            ["KeySlotNextLabel"] = "Slot successivo",
            ["KeyVolUpLabel"] = "Alza volume",
            ["KeyVolDownLabel"] = "Abbassa volume",
            ["SetPressGamepadWait"] = "Premi pulsante/stick...",
            ["SetResetGamepadHotkeysBtn"] = "Ripristina tasti gamepad",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Emulatore per Nintendo 64, Nintendo 64DD, Nintendo iQue Player e Seta Aleck 64",

            ["MenuFile"] = "File",

            ["MenuEmulation"] = "Emulazione",

            ["MenuSkins"] = "Skin e Overlay",

            ["MenuSettings"] = "Impostazioni",

            ["MenuHelp"] = "Aiuto",

            ["MenuOpenRom"] = "Apri ROM di gioco...",

            ["MenuScanFolder"] = "Aggiungi cartella giochi...",

            ["MenuRescanLibrary"] = "Scansiona libreria",

            ["MenuExit"] = "Esci",

            ["MenuResume"] = "Riprendi",

            ["MenuPause"] = "Pausa",

            ["MenuReset"] = "Riavvia console",

            ["MenuQuickSave"] = "Salvataggio rapido",

            ["MenuQuickLoad"] = "Caricamento rapido",

            ["MenuCheckUpdates"] = "Controlla aggiornamenti...",

            ["MenuAbout"] = "Informazioni su STORM N64",

            ["LaunchGame"] = "Avvia gioco",

            ["ActionClose"] = "Chiudi",

            ["ActionCancel"] = "Annulla",

            ["TrayReady"] = "Pronto",

            ["TrayOpenWindow"] = "Apri finestra principale",

            ["TrayContinue"] = "Riprendi gioco",

            ["TrayPause"] = "Metti in pausa",

            ["TraySettings"] = "Impostazioni",

            ["TrayExit"] = "Esci",

            ["SettingsSavedMsg"] = "Configurazione salvata",

            ["SearchLibraryPlaceholder"] = "Cerca giochi nella libreria...",

            ["SearchSettingsPlaceholder"] = "Cerca nelle impostazioni...",

            ["SaveSettingsBtn"] = "Salva impostazioni",

            ["TabCoreOpt"] = "Sistema",

            ["TabVideo"] = "Video",

            ["TabCoversBadges"] = "Libreria e copertine",

            ["TabMultiplayer"] = "Periferiche (4P / Rumble Pak / 64DD)",

            ["TabAudio"] = "Audio",

            ["TabSkins"] = "Skin 3D e Overlay",

            ["TabInput"] = "Comandi",

            ["TabRA"] = "RetroAchievements",

            ["TabThemes"] = "Generale",

            ["SecCoversTitle"] = "Fonti copertine (Spento di default)",

            ["SecBadgesTitle"] = "Badge schede",

            ["OptLibretroCovers"] = "Mostra copertine Libretro (indice N64 / 64DD)",

            ["OptRaCovers"] = "Badge RetroAchievements (per hash ROM)",

            ["OptPlatformBadge"] = "Mostra badge piattaforma (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "Mostra badge regione (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "Mostra badge hardware (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "Mostra badge trofeo RetroAchievements",

            ["BtnClearCoverCache"] = "Svuota cache copertine",

            ["BtnFetchCoversNow"] = "Scarica copertine mancanti",

            ["OptProfileTitle"] = "Modalità prestazioni",

            ["OptLite"] = "Leggero (PC datati / Risparmio)",

            ["OptBalanced"] = "Bilanciato (Consigliato)",

            ["OptPerformance"] = "Prestazioni (PC moderni)",

            ["OptAccuracy"] = "Alta precisione (Accuratezza cicli)",

            ["MpSectionTitle"] = "Periferiche N64 e Coop: 4P Controllers, Rumble Pak e 64DD",

            ["MpDisconnected"] = "Disconnesso",

            ["MpModeLoopback"] = "Link locale Loopback",

            ["MpBtnConnect"] = "Avvia / Connetti",

            ["MpBtnDisconnect"] = "Disconnetti",

            ["MpBtnScanLan"] = "Cerca stanze LAN / Wi-Fi",

            ["RaCenterTitle"] = "CENTRO RETROACHIEVEMENTS",

            ["RaTestConn"] = "Testa connessione",

            ["RaRefreshProfile"] = "Aggiorna profilo e punti",

            ["RaSyncQueue"] = "Sincronizza coda offline",

            ["RaAccountSettings"] = "Account e accesso",

            ["RaOpenWeb"] = "Apri su RetroAchievements.org",

            ["RaFilterAll"] = "Tutti",

            ["RaFilterUnlocked"] = "Sbloccati",

            ["RaFilterLocked"] = "Bloccati",

            ["RaFilterMissable"] = "Mancabili",

            ["RaFilterLeaderboards"] = "Classifiche",

            ["PauseBadge"] = "IN PAUSA",

            ["PauseTabSlots"] = "Salvataggi (10)",

            ["PauseTabSkins"] = "Skin e Overlay",

            ["PauseTabVideo"] = "Video e potenza",

            ["PauseTabAudio"] = "Mixer audio",

            ["PauseTabLink"] = "Rete / Link",

            ["PauseTabSensors"] = "Sensori e core",

            ["PauseTabRam"] = "Ricerca RAM",

            ["PauseExitLib"] = "Esci alla libreria",

            ["UpdateCheckingTitle"] = "Controllo aggiornamenti...",

            ["UpdateCheckingSubtitle"] = "Interrogazione di GitHub Releases API (ReiKatari/STORM_N64) e mirror STORM GAMES WORLD...",

            ["UpdateAvailableTitle"] = "Aggiornamento disponibile",

            ["UpdateCurrentLabel"] = "Attuale",

            ["UpdateNewLabel"] = "Nuova",

            ["UpdateWhatsNewLabel"] = "Novità:",

            ["UpdateNowBtn"] = "Aggiorna ora",

            ["UpdateRemindLaterBtn"] = "Ricorda più tardi",

            ["UpdateSkipVersionBtn"] = "Salta versione",

            ["UpdateOpenPageBtn"] = "Apri pagina rilascio",

            ["UpdatePreparing"] = "Preparazione download...",

            ["UpdateUpToDateTitle"] = "Versione aggiornata",

            ["UpdateUpToDateMsg"] = "Stai usando l'ultima versione STORM N64 {0} (fonte: {1}).",

            ["UpdateErrorTitle"] = "Errore controllo aggiornamenti",

            ["UpdateErrorDefault"] = "Impossibile ottenere le informazioni sugli aggiornamenti.",

            ["UpdateErrorDownload"] = "Impossibile scaricare o verificare il pacchetto di aggiornamento.",

            ["UpdateRetryBtn"] = "Riprova",

            ["UpdateOkBtn"] = "OK",

            ["UpdateSizeMbFmt"] = "{0:F1} MB",

            ["UpdateSpeedMbFmt"] = "{0:F1} MB/s",

            ["RomFoldersTitle"] = "Cartelle ROM (Libreria giochi)",

            ["RomFoldersDesc"] = "Anche la cartella roms integrata e le directory standard vengono scansionate automaticamente.",

            ["BtnAddFolder"] = "Cartella ROM",

            ["BtnRemoveFolder"] = "Rimuovi",

            ["RomFoldersEmpty"] = "Nessuna cartella ROM personalizzata aggiunta.",

            ["BtnBrowse"] = "Sfoglia",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "Preimpostazione qualità FSR:",

            ["FsrQuality0"] = "AA Nativo (100%)",

            ["FsrQuality1"] = "Super Qualità (80%)",

            ["FsrQuality2"] = "Qualità (67%)",

            ["FsrQuality3"] = "Bilanciato (59%)",

            ["FsrQuality4"] = "Prestazioni (50%)",

            ["FsrQuality5"] = "Ultra Prestazioni (33%)",

            ["FsrSharpnessLabel"] = "Nitidezza FSR RCAS:",

            ["Depth3dSection"] = "Profondità 3D, effetti e colore",

            ["Depth3dModeLabel"] = "Modalità profondità 3D:",

            ["Depth3dMode0"] = "Disattivato",

            ["Depth3dMode1"] = "Parallasse 3D (profondità finestra)",

            ["Depth3dMode2"] = "Anaglifo 3D stereoscopico (rosso / ciano)",

            ["Depth3dMode3"] = "3D stereoscopico fianco a fianco (XR / VR)",

            ["Depth3dStrengthLabel"] = "Intensità profondità 3D:",

            ["FrameGenToggle"] = "Generazione fotogrammi (60 -> 120 FPS)",

            ["FrameGenNote"] = "Interpolazione opzionale intermedia per schermi a 120 Hz (+~16.7 ms di latenza di input). Compatibile con RetroAchievements Hardcore.",

            ["GpuRendererLabel"] = "Renderer:",

            ["GpuMinReqLabel"] = "Minimo: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "Catalogo",

            ["NavLibrary"] = "Libreria",

            ["NavFavorites"] = "Preferiti",

            ["NavRecent"] = "Recenti",

            ["NavSkins"] = "Scocche 3D",

            ["NavAchievements"] = "Obiettivi",

            ["NavSettings"] = "Impostazioni",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "Catalogo ufficiale di giochi e traduzioni per Nintendo 64 / 64DD / iQue / Aleck 64",

            ["CatalogSearchPlaceholder"] = "Cerca giochi e traduzioni nel catalogo...",

            ["CatalogRefreshBtn"] = "Aggiorna",

            ["CatalogFolderLabel"] = "Cartella download:",

            ["CatalogRegionAll"] = "Tutte le regioni",
            ["CatalogSourceInstalled"] = "Installati",
            ["CatalogSourceOtherTeams"] = "Altri team",
            ["HudRewindSpeedFmt"] = "Riavvolgi ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "RIAVVOLGI",
            ["HudFfSpeedTitle"] = "VELOCITÀ",
            ["HudFfMaxLabel"] = "MAX",
            ["HudRewindEmpty"] = "Nessun fotogramma da riavvolgere",
            ["CatalogFilterAll"] = "Tutti",

            ["CatalogFilterTranslations"] = "Traduzioni",

            ["CatalogFilterUpdatesFmt"] = "Aggiornamenti ({0})",

            ["CatalogDownloadBtn"] = "Scarica",

            ["CatalogUpdateFmt"] = "Aggiorna ({0} -> {1})",

            ["CatalogUpdateBtn"] = "Aggiorna",

            ["CatalogTranslateBtn"] = "Scarica traduzione (RUS)",

            ["CatalogInstalledBadge"] = "Installato",

            ["CatalogUpdateTooltip"] = "Tutti i salvataggi (.sav), stati, .raprog, trucchi e preferiti vengono migrati automaticamente e il vecchio file viene rimosso.",

            ["CatalogCancelBtn"] = "Annulla",

            ["CatalogEmptyMsg"] = "Nessun gioco trovato. Premi Aggiorna o modifica il filtro.",

            ["CatalogLoadingMsg"] = "Caricamento catalogo STORM GAMES WORLD...",

            ["CatalogDownloadingFmt"] = "Download: {0}",

            ["CatalogDoneMsgFmt"] = "Completato: {0}",

            ["BtnUpdateFromSgw"] = "Aggiorna da STORM GAMES WORLD",

            ["BadgeUpdatePrefix"] = "AGG",

            ["UpdateSourceLabel"] = "Fonte di download",

            ["DefaultUpdateSourceSetting"] = "Fonte aggiornamenti predefinita:",

            ["AutoCheckGameUpdatesSetting"] = "Controllo in background aggiornamenti giochi e traduzioni (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "Salvataggi (.sav), stati, trucchi e preferiti vengono migrati automaticamente.",

            ["CatalogMetaTitle"] = "Titolo del gioco:",

            ["CatalogMetaRegion"] = "Regione:",

            ["CatalogMetaVersion"] = "Versione:",

            ["CatalogMetaCodeName"] = "Nome in codice:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "Traduttore:",

            ["CatalogMetaTranslationVersion"] = "Versione traduzione:",

            ["CatalogMetaSize"] = "Dimensione:",

            ["CatalogNotesShow"] = "Mostra note di traduzione",

            ["CatalogNotesHide"] = "Nascondi note di traduzione",

            ["CatalogHttp404Error"] = "File mancante o temporaneamente non disponibile sul server (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "{0} aggiornamenti giochi disponibili su STORM GAMES WORLD",

            ["CatalogBannerOpenUpdates"] = "Apri",

            ["CatalogReasonRusAvailable"] = "Traduzione russa disponibile",

            ["CatalogReasonTransUpdate"] = "Aggiornamento traduzione disponibile",

            ["CatalogReasonNewVersion"] = "Nuova versione ROM disponibile",

            ["CatalogTransTypeTextAndTextures"] = "Testo e texture",

            ["CatalogTransTypeTextOnly"] = "Solo testo",

            ["CatalogTransTypeTextAndVoice"] = "Testo e doppiaggio",

            ["CatalogTransTypeFull"] = "Traduzione completa",

            ["CatalogTransTypeVoice"] = "Doppiaggio",

            ["CatalogTransTypeSubtitles"] = "Sottotitoli",

            ["FsrInterlockLiteBanner"] = "Profilo Lite (PC datati) attivo - AMD FSR 3 e Generazione fotogrammi (60 -> 120 FPS) bloccati",

            ["FsrInterlockSwitchBalancedBtn"] = "Passa a Bilanciato",

            ["FsrInterlockShaderBanner"] = "Shader personalizzato attivo (.slangp: {0}) - AMD FSR integrato disattivato",

            ["FsrInterlockResetShaderBtn"] = "Ripristina shader (.slangp)",

            ["FsrInterlockActiveFsr1"] = "Attivo: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "Attivo: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "Generazione fotogrammi 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "Seleziona il filtro AMD FSR 1 o AMD FSR 3 per regolare nitidezza e preset",

            ["FsrInterlockRequiresFsrHint"] = "Disponibile solo selezionando AMD FSR 1 o AMD FSR 3",

            ["FsrInterlockControlsShaderDisabled"] = "Disattivato: è attivo uno shader personalizzato (.slangp)",

            ["FsrInterlockFrameGenLockReason"] = "Bloccato nel profilo Lite (PC datati). Passa a Bilanciato per attivare 60 -> 120 FPS.",

            ["FsrInterlockFsr3LockHint"] = "AMD FSR 3 è bloccato nel profilo Lite (usa Bilinear o AMD FSR 1).",

            ["FsrInterlockFsr3RejectedMsg"] = "AMD FSR 3 non disponibile nel profilo Lite - ripristinato su Bilinear.",

            ["FsrInterlockLockedTag"] = "Bloccato",

            ["ModFilterAll"] = "Tutti i mod",

            ["SystemLcdFilterLabel"] = "Filtro LCD di sistema:",

            ["UpscalingAlgorithmLabel"] = "Algoritmo upscaling:",

            ["FilterNearest"] = "Nessuno (Nearest)",

            ["FilterBilinear"] = "Lineare",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "Subpixel LCD",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "Scanlines",

            ["FilterSharpBilinear"] = "Bilineare nitido",

            ["UnitMb"] = "MB",

            ["UnitKb"] = "KB",

            ["UnitBytes"] = "byte",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "fotogrammi",

            ["UnitPts"] = "punti",

            ["CommonError"] = "Errore",

            ["SizeMbFmt"] = "{0:0.1} MB",

            ["SizeKbFmt"] = "{0:0} KB",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} MB",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "Pronto",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "Core unificato STORM N64 pronto",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "Configurazione salvata",

            ["UiSelectOrDropRom"] = "Seleziona un gioco o trascina una ROM nella finestra",

            ["UiLaunchFailedFmt"] = "Impossibile avviare {0}",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3} pti)",

            ["UiUnsupportedFileFmt"] = "File non supportato o danneggiato: {0}",

            ["MainCoresVersionFmt"] = "Core unificato STORM N64 | Versione storm_n64_core: {0}",

            ["AboutOpenSourceDesc"] = "Software 100% gratuito e open source (MPL-2.0): senza pubblicità, abbonamenti o telemetria.",

            ["PrivacyPolicyLink"] = "Informativa sulla privacy",

            ["ThirdPartyLicensesLink"] = "Licenze di terze parti",

            ["DialogRomFilterName"] = "ROM Nintendo 64 / 64DD / iQue / Aleck 64",

            ["BentoHardwareHeader"] = "CORE ATTIVI & SKIN 3D",

            ["BentoCoreNotLoaded"] = "Core non caricato",

            ["BentoCoresPrefix"] = "Core:",

            ["SetSecStormCoreCompiler"] = "STORM CORE e STORM COMPILER",

            ["SetEnableStormCompiler"] = "Attiva STORM COMPILER (Accelerazione VR4300/RDP + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "Modalita STORM COMPILER:",

            ["StormCompilerModeBalanced"] = "Bilanciata",

            ["StormCompilerModePerformance"] = "Prestazioni",

            ["StormCompilerModeMaximum"] = "Massimo (Cons.)",

            ["StormCompilerOffLabel"] = "Off (Scalar)",

            ["BentoCompilerPrefix"] = "Compilatore:",

            ["SetSecPerformanceTiming"] = "Prestazioni, tempi e riavvolgimento",

            ["SetSecCoreBios"] = "Regione e Dischi 64DD",

            ["BentoConfigureSkinsBtn"] = "Configura skin 3D e overlay",

            ["HeroViewFullCoverTip"] = "Fai clic per vedere la copertina a schermo intero",

            ["HeroEmptyTitle"] = "Seleziona un gioco dalla libreria o trascina una ROM",

            ["HeroDesc"] = "Supporta Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64, skin 3D e patch IPS/UPS/BPS.",

            ["HeroLaunchGame"] = "Avvia gioco",

            ["HeroGameDetails"] = "Dettagli gioco",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - Pronto all'avvio",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = "Trascina un file .z64, .n64, .v64, .ndd, .wad, .u3, .zip o .7z nella finestra o scegli una cartella.",

            ["HeroMetaFmt"] = "Codice: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "Avvii: {0} | Fai clic sulla copertina per ingrandire.",

            ["HeroPlaysNoCoverFmt"] = "Avvii: {0} | Apri i dettagli per trucchi e salvataggi.",

            ["FilterAll"] = "Tutti i giochi",

            ["FilterFavorites"] = "Preferiti",

            ["FilterWithAchievements"] = "Con obiettivi",

            ["ViewTable"] = "Tabella",

            ["ViewGrid"] = "Griglia",

            ["PickRomFolderTitle"] = "Seleziona cartella giochi Nintendo 64 / 64DD / iQue / Aleck 64",

            ["FolderAddedFmt"] = "Cartella aggiunta: {0}",

            ["ColPlatform"] = "PIATTAFORMA",

            ["ColGameTitle"] = "TITOLO GIOCO",

            ["ColRegion"] = "REGIONE",

            ["ColCode"] = "CODICE",

            ["ColSize"] = "DIMENSIONE",

            ["ColPlays"] = "AVVII",

            ["ColLastPlayed"] = "ULTIMA PARTITA",

            ["InspectorTitle"] = "ISPETTORE CARTUCCIA",

            ["InspectorSelectGame"] = "Seleziona un gioco",

            ["InspectorQuickSlots"] = "SLOT RAPIDI (1..4)",

            ["InspectorSystemProfile"] = "PROFILO DI SISTEMA",

            ["InspectorActiveCore"] = "Core attivo:",

            ["InspectorSkin"] = "Skin 3D:",

            ["InspectorOverlay"] = "Overlay:",

            ["InspectorBtnProps"] = "Proprietà",

            ["InspectorBtnCheats"] = "Trucchi",

            ["InspectorBtnSaves"] = "Salvataggi",

            ["InspectorSelectInList"] = "Seleziona un gioco nella lista",

            ["SlotEmptyWord"] = "Vuoto",

            ["SlotNumberFmt"] = "Espaço {0}",

            ["SlotEmptyLabel"] = "Slot vuoto",

            ["CmdSearchHint"] = "Inserisci comando o titolo gioco...",

            ["CmdEscHint"] = "ESC per chiudere",

            ["CmdLaunchTitle"] = "Avvia il gioco selezionato",

            ["CmdLaunchSub"] = "Avvia subito la ROM Nintendo 64 / 64DD / iQue / Aleck 64 attiva",

            ["CmdSkinsTitle"] = "Skin 3D e overlay",

            ["CmdSkinsSub"] = "70 skin 3D uniche e pulsanti per tutte le 7 piattaforme N64",

            ["CmdSettingsTitle"] = "Apri impostazioni",

            ["CmdSettingsSub"] = "Core unificato STORM N64, filtri video, mixer audio e input",

            ["CmdRescanTitle"] = "Riscansiona cartelle giochi",

            ["CmdRescanSub"] = "Cerca file .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z",

            ["CmdCheckUpdatesTitle"] = "Verifica aggiornamenti",

            ["CmdCheckUpdatesSub"] = "Controllo su GitHub e STORM GAMES WORLD",

            ["CoverAutoLoading"] = "Caricamento copertina da Libretro Thumbnails...",

            ["CoverAutoDisabled"] = "Download automatico disabilitato. Premi «Scarica copertina».",

            ["CoverDownloadBtn"] = "Scarica copertina",

            ["CoverRefreshBtn"] = "Aggiorna copertina",

            ["CoverSearching"] = "Ricerca copertina...",

            ["CoverNotFoundLibretro"] = "Copertina non trovata in Libretro Thumbnails.",

            ["DropImportTitle"] = "RILASCIA I FILE PER AVVIARE E IMPORTARE",

            ["DropImportSub"] = "Supporta .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z e cartelle",

            ["RomDetailsTabInfo"] = "Info cartuccia",

            ["RomDetailsTabSaves"] = "Salvataggi (10 slot)",

            ["RomFieldTitle"] = "Titolo gioco:",

            ["RomFieldFile"] = "File:",

            ["RomFieldExtension"] = "Estensione:",

            ["RomFieldPlatform"] = "Piattaforma:",

            ["RomFieldHeader"] = "Intestazione ROM:",

            ["RomFieldCode"] = "Codice gioco:",

            ["RomFieldRegion"] = "Regione:",

            ["RomFieldSize"] = "Dimensione:",

            ["RomFieldRaHash"] = "Hash RetroAchievements:",

            ["RomFieldSavSave"] = "Salvataggio su cartuccia (.sav):",

            ["RomFieldSavSize"] = "Dimensione .sav:",

            ["RomSavNotCreated"] = "Non ancora creato",

            ["CheatsHardcoreLocked"] = "Modalità Hardcore RetroAchievements attiva: trucchi bloccati.",

            ["CheatsNoneAdded"] = "Nessun trucco aggiunto.",

            ["CheatNamePlaceholder"] = "Nome trucco",

            ["CheatCodePlaceholder"] = "Codice (GameShark, ActionReplay o GameGenie)",

            ["BtnAddCheatCode"] = "Aggiungi trucco",
            ["BtnAddToCheatCode"] = "Aggiungi al codice",
            ["FilterAllPlatforms"] = "Tutte le piattaforme",

            ["BootInitCore"] = "Inizializzazione core e skin 3D...",

            ["BootCoreSkipHintFmt"] = "Core: {0} | 60 Hz | Clicca per saltare",

            ["SkinNoneUpper"] = "SENZA SKIN",

            ["SkinNoneLabel"] = "Senza skin",

            ["HudSkinBtn"] = "Skin 3D",

            ["HudOverlayBtn"] = "Overlay tasti",

            ["HudRewindBtn"] = "Riavvolgi",

            ["HudFastForwardFmt"] = "Avanzamento ({0:0.#}x)",

            ["HudFullscreenBtn"] = "Schermo intero (F11)",

            ["HudSaveStateBtn"] = "Salva stato (F5)",

            ["HudLoadStateBtn"] = "Carica stato (F8)",

            ["HudScreenshotBtn"] = "Cattura schermo (F12)",

            ["HudPauseBtn"] = "Pausa (Esc)",

            ["HudExitBtn"] = "Esci",

            ["HudRumbleSuffix"] = " | Vibrazione",

            ["HudRewindDone"] = "Riavvolgimento eseguito",

            ["HudScreenshotSavedFmt"] = "Screenshot salvato: {0}",

            ["HudScreenshotErrFmt"] = "Errore screenshot: {0}",

            ["PauseEscResume"] = "ESC - Riprendi",

            ["PauseBtnResume"] = "Riprendi",

            ["PauseBtnRewind"] = "Riavvolgi",

            ["PauseBtnReset"] = "Riavvia",

            ["PauseBtnExitLib"] = "Torna alla libreria",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS HARDCORE",

            ["PauseSaveBtn"] = "Salva",

            ["PauseLoadBtn"] = "Carica",

            ["PauseActivePlatFmt"] = "Piattaforma attiva: {0}",

            ["PausePatchesTitle"] = "Patch ROM",

            ["PauseApplyPatchBtn"] = "Applica patch IPS/UPS/BPS...",

            ["PausePickPatchTitle"] = "Seleziona file patch (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "Gestore trucchi",

            ["RamTapNewSearch"] = "Premi 'Nuova ricerca' per acquisire la RAM",

            ["RamBtnNewSearch"] = "Nuova ricerca",

            ["RamRegionLabel"] = "Regione memoria:",

            ["RamSizeLabel"] = "Dimensione valore:",

            ["Ram8Bit"] = "8 bit (1 byte)",

            ["Ram16Bit"] = "16 bit (2 byte)",

            ["Ram32Bit"] = "32 bit (4 byte)",

            ["RamSearchValueHint"] = "Valore da cercare",

            ["RamWriteValueHint"] = "Valore da scrivere",

            ["RamSnapshotFmt"] = "Snapshot creato: {0} indirizzi",

            ["RamEq"] = "Uguale",

            ["RamGt"] = "Maggiore",

            ["RamLt"] = "Minore",

            ["RamInc"] = "Aumentato",

            ["RamDec"] = "Diminuito",

            ["RamHitRowFmt"] = "{0}  |  Attuale: {1} (0x{2:X})",

            ["RamBtnWrite"] = "Scrivi",

            ["RamWroteFmt"] = "Scritto {0} in {1}",

            ["RamMatchesFmt"] = "Corrispondenze: {0}",

            ["CoreConsoleReset"] = "Console riavviata",

            ["CoreSlowdownHardcoreBlocked"] = "Rallentamento disabilitato in modalità Hardcore",

            ["CoreStepHardcoreBlocked"] = "Avanzamento fotogramma disabilitato in Hardcore",

            ["CorePatchHardcoreBlocked"] = "Patch durante il gioco disabilitate in Hardcore",

            ["CorePatchAppliedFmt"] = "Patch applicata: {0}",

            ["CoreStateSavedFmt"] = "Stato salvato nello slot {0}",

            ["CoreStateLoadedFmt"] = "Stato caricato dallo slot {0}",

            ["CoreLoadHardcoreBlocked"] = "Caricamento stati disabilitato in Hardcore",

            ["CoreRewindHardcoreBlocked"] = "Riavvolgimento disabilitato in Hardcore",

            ["CoreLinkTimeoutFmt"] = "Timeout collegamento: {0}:{1}",

            ["CoreLinkActiveFmt"] = "Link attivo: {0}",

            ["CoreLinkErrorFmt"] = "Errore link ({0}): {1}",

            ["CoreLinkDisconnected"] = "Link disconnesso",

            ["CoreRamHardcoreBlocked"] = "Ricerca RAM disabilitata in Hardcore",

            ["CoreWriteRamHardcoreBlocked"] = "Scrittura memoria disabilitata in Hardcore",

            ["CoreHardcoreActivated"] = "Hardcore attivo: console riavviata, trucchi e caricamento bloccati",

            ["CoreSwitchedCasual"] = "Passato a modalità Casuale (senza riavvio)",

            ["CoreAchFallbackFmt"] = "Trofeo #{0}",

            ["CoreChallengeFallbackFmt"] = "Sfida #{0}",

            ["CoreLbFallbackFmt"] = "Classifica #{0}",

            ["CheatDefaultName"] = "Trucco",

            ["GpuBackendAuto"] = "Auto (Vulkan -> OpenGL/ANGLE -> Software, min. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "Skia CPU software (min. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (min. OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements: accedi da Impostazioni -> RetroAchievements",

            ["RaUiConnecting"] = "Connessione a retroachievements.org...",

            ["RaUiRefreshFailed"] = "Aggiornamento profilo non riuscito",

            ["RaUiTestingServer"] = "Test server RetroAchievements...",

            ["RaUiSyncingQueue"] = "Sincronizzazione coda offline...",

            ["RaUiSyncedQueueFmt"] = "Sincronizzati: {0} | In sospeso: {1}",

            ["RaUiLibraryGamesHeader"] = "GIOCHI LIBRERIA - CLICCA PER VEDERE TROFEI E CLASSIFICHE",

            ["RaUiNoGames"] = "Nessun gioco nella libreria.",

            ["RaUiPendingHash"] = "Hash in sospeso",

            ["RaUiInspectBtn"] = "Ispeziona ->",

            ["RaUiConnectedFmt"] = "Connesso: {0}",

            ["RaUiNotConnected"] = "Non connesso (Impostazioni -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "Hardcore: {0} pti  |  Casuale: {1} pti  |  Grado: #{2}  |  Coda: {3}",

            ["RaUiPointsZero"] = "Punti: 0",

            ["RaUiModeHardcoreLong"] = "Modalità: Hardcore (caricamento stato, riavvolgimento, trucchi, RAM e overclock disabilitati)",

            ["RaUiModeCasualLong"] = "Modalità: Casuale (standard)",

            ["RaUiSignInFirst"] = "Accedi prima a RetroAchievements nelle Impostazioni.",

            ["RaUiLoadingForGameFmt"] = "Caricamento trofei per {0}...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4} pti) | {5} classifiche",

            ["RaUiNoSetHashFmt"] = "Nessun set RetroAchievements ufficiale trovato per {0} (hash {1}).",

            ["RaUiSelectedHeader"] = "TROFEI E CLASSIFICHE DEL GIOCO SELEZIONATO",

            ["RaUiSelectAnyHint"] = "Seleziona o avvia un gioco per vedere trofei Hardcore/Casuali, mancabili e classifiche.",

            ["RaUiNoLeaderboards"] = "Nessuna classifica disponibile per questo gioco.",

            ["RaUiMissableTag"] = " [MANCABILE]",

            ["RaUiChallengeTag"] = " [SFIDA ATTIVA]",

            ["RaBadgeLocked"] = "BLOCCATO",

            ["RaBadgeHardcore"] = "HARDCORE",

            ["RaBadgeCasual"] = "CASUALE",

            ["RaBannerHardcore"] = "RetroAchievements - Hardcore",

            ["RaBannerCasual"] = "RetroAchievements - Casuale",

            ["RaTrophyUnlockedFmt"] = "TROFEO SBLOCCATO [{0}] (+{1} pti)",

            ["RaChallengeManyFmt"] = "Sfida attiva ({0}): {1}",

            ["RaChallengeSingleFmt"] = "Sfida attiva: {0}",

            ["RaLbBannerFmt"] = "Classifica: {0}",

            ["RaLbSubmittedFmt"] = "Punteggio inviato: {0} ({1})",

            ["RaLbCanceledFmt"] = "Classifica annullata: {0}",

            ["RaSvcLoggedOut"] = "Disconnesso da RetroAchievements.",

            ["RaSvcCredsReq"] = "Inserisci nome utente e password RetroAchievements.",

            ["RaSvcConnectedFmt"] = "Connesso: {0} | Hardcore: {1} pti | Casuale: {2} pti",

            ["RaSvcLoginError"] = "Errore di accesso",

            ["RaSvcInvalidCreds"] = "Credenziali non valide",

            ["RaSvcNetErrFmt"] = "Errore di rete RA: {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} ms) - {1} | Hardcore: {2} | Casuale: {3}",

            ["RaSvcTokenRejectedFmt"] = "Token rifiutato ({0} ms)",

            ["RaSvcReachableFmt"] = "Server raggiungibile ({0} ms) - Accedi per i trofei",

            ["RaSvcErrFmt"] = "Errore: {0}",

            ["RaSvcProfileUpdatedFmt"] = "Profilo aggiornato: {0} ({1} pti)",

            ["RaSvcGameFallbackFmt"] = "Gioco #{0}",

            ["RaSvcInsufficientData"] = "Dati insufficienti per la sessione RetroAchievements.",

            ["RaSvcHashNotFoundFmt"] = "Gioco con hash {0} non trovato in RetroAchievements.",

            ["RaSvcRecognizedFmt"] = "Gioco riconosciuto ({0}), attesa server RA.",

            ["RaSvcCheckErrFmt"] = "Errore verifica gioco RA: {0}",

            ["SgwMissingDownloadUrl"] = "URL di download mancante",

            ["SgwHtmlInsteadOfRom"] = "Il server ha restituito HTML invece di una ROM",

            ["SgwExtractingArchive"] = "Estrazione archivio...",

            ["SgwArchiveNoValidRom"] = "L archivio non contiene una ROM N64 / 64DD / iQue / Aleck 64 valida",

            ["SgwStagedVerifyFailed"] = "Verifica della ROM scaricata non riuscita",

            ["SgwUnsafeDestName"] = "Nome file di destinazione non sicuro",

            ["SgwMigratingSaves"] = "Migrazione salvataggi...",

            ["SgwFinalVerifyFailed"] = "Verifica finale della ROM non riuscita",

            ["SgwInspectFailed"] = "Impossibile analizzare la ROM scaricata",

            ["SgwUnexpectedRespFmt"] = "Tipo di risposta imprevisto: {0}",

            ["SgwDownloadingShort"] = "Scaricamento...",

            ["StudioTitle"] = "STUDIO SKIN 3D E OVERLAY PER SISTEMA",

            ["StudioSubtitle"] = "Configura skin 3D, overlay, pulsanti e shader separatamente per tutte le 7 piattaforme N64.",

            ["StudioPickSkinFmt"] = "SELEZIONE SKIN 3D PER {0}",

            ["StudioSkinDimmingLong"] = "Attenuazione notturna skin 3D",

            ["StudioOverlayProfileFmt"] = "PROFILO OVERLAY E TASTI INDIPENDENTE PER {0}",

            ["StudioOverlayLayoutLabel"] = "Layout overlay:",

            ["StudioBtnStyleLabel"] = "Stile tasti:",

            ["StudioOverlayOpacityLabel"] = "Opacità overlay:",

            ["StudioOverlayScaleLabel"] = "Scala pannello tasti:",

            ["StudioShowButtonsChk"] = "Mostra pannello tasti interattivi",

            ["StudioShowShouldersChk"] = "Mostra pulsanti piattaforma (64DD / Mic / Gettone)",

            ["StudioSeparateABChk"] = "Tasti A e B separati",

            ["StudioAbSpacingLabel"] = "Spaziatura tasti A / B (%):",

            ["StudioOverlayPreviewHdr"] = "ANTEPRIMA OVERLAY",

            ["StudioScreenShaderHdrFmt"] = "DIMENSIONI, POSIZIONE E SHADER RETROARCH PER {0}",

            ["StudioPresetInsideSkin"] = "Dentro skin 3D",

            ["StudioPresetMaxAspect"] = "Massimo (Proporzioni)",

            ["StudioPresetFullscreen"] = "Schermo intero (100%)",

            ["StudioPresetPixelPerfect"] = "Pixel-Perfect",

            ["StudioAutoHideSkinFs"] = "Nascondi skin 3D a schermo intero",

            ["StudioCustomRectChk"] = "Attiva dimensione e posizione personalizzata",

            ["StudioScreenW"] = "Larghezza schermo (%):",

            ["StudioScreenH"] = "Altezza schermo (%):",

            ["StudioScreenPosX"] = "Posizione X (centro %):",

            ["StudioScreenPosY"] = "Posizione Y (centro %):",

            ["StudioScreenRotLabel"] = "Rotazione schermo:",

            ["StudioDeg0"] = "0 gradi",

            ["StudioDeg90"] = "90 gradi",

            ["StudioDeg180"] = "180 gradi",

            ["StudioDeg270"] = "270 gradi",

            ["StudioShaderOffBuiltin"] = "Disattivato (Integrato)",

            ["StudioShaderLabel"] = "Shader RetroArch (.slangp):",

            ["StudioResetGeoBtn"] = "Ripristina geometria",

            ["SetSearchNotFoundFmt"] = "Nessun risultato per '{0}'.",

            ["SetCpuCoresInfoFmt"] = "Core CPU: {0} | OS 64 bit: {1} | Consigliato: {2}",

            ["SetHwAuto"] = "Rilevamento automatico",

            ["SetSkipBios"] = "Salta intro BIOS all'avvio",

            ["SetRewindBlocked"] = "Attiva riavvolgimento (bloccato in Hardcore)",

            ["SetRewindEnable"] = "Riavvolgi",

            ["SetRunAheadLabel"] = "Fotogrammi Run-Ahead:",

            ["SetRewindBufLabel"] = "Buffer riavvolgimento:",

            ["SetFastForwardLabel"] = "Velocità avanzamento rapido:",
            ["SetRewindSpeedLabel"] = "Velocità riavvolgimento:",
            ["GamepadP1Label"] = "Giocatore 1",
            ["GamepadP2Label"] = "Giocatore 2",
            ["GamepadSwapPlayers"] = "Scambia Giocatore 1 / Giocatore 2",
            ["GamepadConnectedFmt"] = "Connesso (Controller #{0})",
            ["GamepadDisconnected"] = "Disconnesso",

            ["SetSecBiosFiles"] = "File BIOS 64DD (opzionale)",

            ["SetSecVidScale"] = "Risoluzione interna (1x..4x), upscaling e prestazioni",

            ["SetVidInternalScale"] = "Risoluzione interna:",

            ["SetScale1xLong"] = "1x Nativo (320x240)",

            ["SetScale1xShort"] = "Nativa 1x",

            ["SetUpscalerNearestDesc"] = "Nearest (Senza filtro)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (Smussatura diagonali)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (Pixel-art classico)",

            ["SetUpscalerMmpxDesc"] = "MMPX Sharp (Contorni nitidi)",

            ["SetUpscalerLcdDesc"] = "LCD Subpixel HD (Griglia HD)",

            ["SetUpscalerCrtDesc"] = "CRT Scanlines HD (Linee CRT HD)",

            ["SetCpuOverclockHardcore"] = "Overclock CPU (Hardcore 100%):",

            ["SetCpuOverclockLabel"] = "Frequenza CPU (Overclock):",

            ["SetFrameSkipLabel"] = "Salto fotogrammi:",

            ["SetFrameSkip0"] = "Spento (0)",

            ["SetFrameSkip1"] = "1 fotogramma",

            ["SetFrameSkip2"] = "2 fotogrammi",

            ["SetFrameSkip3"] = "3 fotogrammi",

            ["SetFrameSkip4"] = "4 fotogrammi",

            ["SetSecVidColor"] = "Correzione colore, palette N64 e overscan",

            ["SetColorModesLabel"] = "Modalita correzione colore:",

            ["SetColorOff"] = "Disattivata (RGB grezzo)",

            ["SetColorCurves"] = "Curve precise (Correct Curves)",

            ["SetColorModBal"] = "Bilanciato moderno (Balanced)",

            ["SetColorModBoost"] = "Vivido moderno (Modern Boost)",

            ["SetColorReduce"] = "Contrasto ridotto",

            ["SetColorLow"] = "Basso contrasto",

            ["SetColorModAcc"] = "Accurato moderno (Modern Accurate)",

            ["SetVideoFilterLabel"] = "Filtri:",

            ["SetAspectModeLabel"] = "Ridimensionamento schermo:",

            ["SetAspectKeep"] = "Mantieni proporzioni",

            ["SetAspectInt"] = "Intero (Pixel-Perfect)",

            ["SetAspectStretch"] = "Adatta all'intera area",

            ["SetGhostingCheck"] = "Scia matrice LCD (Ghosting):",

            ["SetBoot3dCheck"] = "Mostra animazione 3D all'avvio (STORM)",

            ["SetDownloadingCovers"] = "Download copertine mancanti...",

            ["SetCoverCacheClearedFmt"] = "Cache copertine svuotata ({0} file)",

            ["MpUiStatusFmt"] = "Stato: {0}",

            ["MpUiActiveLineFmt"] = "Modalità: {0} | Giocatori: {1} | Porta: {2} | Ping: {3} ms",

            ["MpUiBannerDesc"] = "Configura Four Score 4 giocatori, pistola Rumble Pak Porta 2, inserimento auto 64DD e gettoni.",

            ["MpUiLinkModeLabel"] = "Modalità link:",

            ["MpUiRoomNameLabel"] = "Nome stanza:",

            ["MpUiPortLabel"] = "Porta (Dati / TCP):",

            ["MpUiConnectingFmt"] = "Connessione: {0}...",

            ["MpUiStartedFmt"] = "Link avviato: {0}",

            ["MpUiStartHint"] = "Avvia prima un gioco o verifica IP/porta",

            ["MpUiScanningLan"] = "Scansione rete locale (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "Trovate {0} stanze LAN",

            ["MpUiNoRooms"] = "Nessuna stanza LAN attiva trovata",

            ["MpUiJoinArrow"] = "Entra ->",

            ["AudSecDsp"] = "Audio 48000 Hz, filtro passa-alto e mixer 6 canali",

            ["AudHpLabel"] = "Filtro passa-alto:",

            ["AudHpOff"] = "Disattivato",

            ["AudHpAcc"] = "Accurato (Accurate)",

            ["AudHpDc"] = "Rimuovi offset DC",

            ["AudInterpLabel"] = "Interpolazione audio:",

            ["AudInterpNear"] = "Più vicino (Nearest)",

            ["AudInterpLin"] = "Lineare (Linear)",

            ["AudInterpHerm"] = "Cubica Hermite (Alta qualità)",

            ["AudDrcLabel"] = "Controllo dinamico frequenza (DRC)",

            ["AudMuteLabel"] = "Disattiva audio (Muto)",

            ["AudMasterVolLabel"] = "Volume principale:",

            ["AudCh1"] = "Canale 1: Flusso AI principale (PCM S/D)",

            ["AudCh2"] = "Canale 2: Sintesi RSP",

            ["AudCh3"] = "Canale 3: Musica ed effetti",

            ["AudCh4"] = "Canale 4: Ambiente e dinamica",

            ["AudCh5"] = "Canale 5: Buffer campioni DMA",

            ["AudCh6"] = "Canale 6: Riverbero e sub-bassi",

            ["AudUiSoundsLabel"] = "Suoni tattili interfaccia STORM",
            ["AudStereoPanoramaTitle"] = "Panorama stereo",
            ["AudStereoPanoramaOff"] = "Disattivato",
            ["AudStereoPanoramaLevelFmt"] = "Livello {0} / 12",
            ["TvCalTitle"] = "Calibrazione TV",
            ["TvCalDesc"] = "Neve bianca analogica CRT e monoscopi televisivi classici",
            ["TvCalOpenBtn"] = "Apri schermata calibrazione",
            ["TvCalBgToggle"] = "Attiva come sfondo emulatore",
            ["TvCalHudHint"] = "Sinistra/Destra - monoscopio | Invio/Spazio - HUD | Esc - esci",
            ["TvModeOff"] = "Disattivato",
            ["TvModeWhiteSnow"] = "Neve bianca",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "Barre EBU",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "Monoscopio RCA",

            ["SetSecSkins"] = "Skin 3D e overlay per sistema",

            ["SetSkinDimLabel"] = "Attenuazione notturna skin 3D",

            ["SetOpenStudioBtn"] = "Apri studio skin 3D con anteprima",

            ["SetSecKeyboard"] = "Assegnazione tasti tastiera (clicca per cambiare)",

            ["KeyUpLabel"] = "D-Pad: Su",

            ["KeyDownLabel"] = "D-Pad: Giù",

            ["KeyLeftLabel"] = "D-Pad: Sinistra",

            ["KeyRightLabel"] = "D-Pad: Destra",

            ["KeyALabel"] = "Pulsante A",

            ["KeyBLabel"] = "Pulsante B",

            ["KeyStartLabel"] = "Pulsante Start",

            ["KeySelectLabel"] = "Pulsante Select",

            ["KeyFfLabel"] = "Avanzamento rapido",

            ["KeyRewindLabel"] = "Riavvolgimento",

            ["SetPressKeyWait"] = "Premi un tasto...",

            ["SetSecXinput"] = "Gamepad XInput e sensori cartuccia",

            ["SetXinputStatusLabel"] = "Stato XInput:",

            ["SetXinputActive"] = "Driver XInput attivo (collega controller Xbox / compatibile)",

            ["SetXinputUnavail"] = "XInput non disponibile",

            ["SetXinputRumble"] = "Invia vibrazione cartuccia al controller XInput",

            ["SetRtcSync"] = "Usa orologio di sistema PC per RTC",

            ["SetTiltXLabel"] = "Sensore inclinazione Tilt X:",

            ["SetGyroZLabel"] = "Asse Gyro Z:",

            ["SetSecRaAccount"] = "Account RetroAchievements (Stato e Punti)",

            ["SetRaNotLinked"] = "Account RetroAchievements non connesso",

            ["SetRaRankWord"] = "Grado:",

            ["SetRaLoginDesc"] = "Inserisci credenziali RetroAchievements per sincronizzare trofei e punti",

            ["SetRaUserLabel"] = "Nome utente:",

            ["SetRaPassLabel"] = "Password (non salvata):",

            ["SetRaPassHint"] = "Inserisci password RetroAchievements",

            ["SetRaBtnSignIn"] = "Accedi a RetroAchievements",

            ["SetRaAuthorizing"] = "Autenticazione su retroachievements.org...",

            ["SetRaBtnSignOut"] = "Disconnetti",

            ["SetRaHardcoreLong"] = "Modalità Hardcore (disabilita caricamento stato, riavvolgimento, trucchi, RAM e overclock)",

            ["SetRaConfirmTitleMsg"] = "Passare a Hardcore a gioco avviato riavvierà la console e disabiliterà trucchi, caricamento, riavvolgimento, RAM e overclock.",

            ["SetBtnConfirmRestart"] = "Conferma e riavvia",

            ["SetRaRichPres"] = "Stato attività Rich Presence (sempre attivo in Hardcore)",

            ["SetRaEnableChk"] = "Attiva RetroAchievements",

            ["SetRaEncoreChk"] = "Modalità Encore (riattiva trofei già sbloccati)",

            ["SetRaUnofficialChk"] = "Trofei non ufficiali",

            ["SetRaNotifPopupsChk"] = "Notifiche di sblocco in gioco",

            ["SetRaLbEvalChk"] = "Valutazione classifiche (sempre attiva in Hardcore)",

            ["SetRaLbPopupsChk"] = "Mostra avvisi classifiche",

            ["SetRaChallengeIndChk"] = "Indicatori di progresso e sfide",

            ["SetSecThemes9"] = "Tema",

            ["SetSecAccents13"] = "Colore di accento",

            ["SetAccentByTheme"] = "Predefinito del tema",

            ["SetSecFonts10"] = "Caratteri interfaccia (10 preset)",

            ["SetSecLangUpdater"] = "Lingua e aggiornamento auto (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "Lingua dell\\'applicazione:",

            ["SetAutoCheckUpdatesChk"] = "Cerca aggiornamenti",

            ["SetBtnCheckUpdatesNow"] = "Verifica aggiornamenti ora",

            ["SetSecAboutOpenSource"] = "Informazioni e riconoscimenti",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - Software 100% gratuito open source (MPL-2.0): senza pubblicità, abbonamenti o telemetria.",

            ["SetGithubSourceBtn"] = "Codice sorgente su GitHub",

            ["AboutCreditsBody"] = "Core e plugin: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\nGrafica e tecnologie: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "Galleria shader e filtri",

            ["ShaderCatAll"] = "Tutti",

            ["ShaderCatBuiltin"] = "Integrati",

            ["ShaderCatFeatured"] = "Consigliati",

            ["ShaderCatHandheld"] = "Matrice (LCD)",

            ["ShaderCatCrt"] = "CRT",

            ["ShaderCatPixel"] = "Pixel Art",

            ["ShaderCatUpscale"] = "Upscaling",

            ["ShaderCatAnalog"] = "Analogici",

            ["ShaderCatCustom"] = "Personalizzati",

            ["ShaderPreviewOriginal"] = "Originale",

            ["ShaderPreviewAfter"] = "Anteprima",

            ["ShaderPreviewSplit"] = "Diviso",

            ["ShaderPreviewModeAfter"] = "Dopo",

            ["ShaderPreviewModeBefore"] = "Prima",

            ["ShaderSearchHint"] = "Cerca shader...",

            ["ShaderGalleryEmpty"] = "Nessuno shader trovato",

            ["BtnApply"] = "Applica",

            ["UpdateModalMoveToBackground"] = "In background",

            ["StatsExportJson"] = "Esporta JSON",

            ["StatsExportCsv"] = "Esporta CSV",

            ["StatsExportedFmt"] = "Statistiche esportate: {0}",

            ["AboutCreditsTitle"] = "Crediti e componenti open source",

            ["AudMuteFfLabel"] = "Disattiva audio durante l\\'avanzamento rapido",

            ["CheatValidationEmpty"] = "Inserisci sia il nome che il codice del trucco.",

            ["CmdCycleThemeSub"] = "Passa al prossimo dei 9 temi (STORM)",

            ["CmdCycleThemeTitle"] = "Cambia tema",

            ["CommonDisabled"] = "Disabilitato",

            ["CommonEnabled"] = "Abilitato",

            ["DropImportSubAll"] = "Supporta .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z e cartelle",

            ["HudAudioMuted"] = "Audio disattivato",

            ["HudAudioUnmuted"] = "Audio riattivato",

            ["HudExitFullscreenBanner"] = "Esci da schermo intero (F11)",

            ["HudFpsOverlayOff"] = "Overlay FPS nascosto",

            ["HudFpsOverlayOn"] = "Overlay FPS visibile",

            ["HudShakeBtn"] = "Scuoti",

            ["HudSlotSelectedFmt"] = "Slot di salvataggio {0} selezionato",

            ["HudVolumeFmt"] = "Volume: {0}%",

            ["KeyPowerLabel"] = "Pulsante Power",

            ["SetSkinEnable3d"] = "Mostra scocca 3D console (disattivata di default)",

            ["StudioShowTurboChk"] = "Mostra pulsanti Turbo su schermo (TA / TB)",

            ["KeyTurboALabel"] = "Turbo A (fuoco automatico)",

            ["KeyTurboBLabel"] = "Turbo B (fuoco automatico)",

            ["SetTurboRateLabel"] = "Frequenza Turbo:",
            ["SetAnalogDeadzoneLabel"] = "Zona morta stick:",

            ["SetXinputXyTurbo"] = "Usa i pulsanti X / Y del gamepad come Turbo A / B",

            ["SetRightStickSection"] = "Mappatura stick analogico destro",

            ["SetRsLeft"] = "Stick destro Sinistra:",

            ["SetRsRight"] = "Stick destro Destra:",

            ["SetRsUp"] = "Stick destro Su:",

            ["SetRsDown"] = "Stick destro Giù:",

            ["RsActNone"] = "Disattivato",

            ["BezelSectionTitle"] = "Cornici Bezel e Grafiche Laterali (Auto)",

            ["BezelThemeLabel"] = "Stile bezel:",

            ["StudioPickBezelFmt"] = "Bezel {0} (Adattamento automatico)",

            ["BezelImportPngBtn"] = "Importa Bezel PNG...",

            ["BezelDimmingSlider"] = "Luminosità bezel:",

            ["BezelStyleNone"] = "Nessuno",

            ["BezelStyleHardwareArt"] = "Arte Hardware",

            ["BezelStyleCartridge"] = "Cartuccia Retro",

            ["BezelStyleSuperBorder"] = "Cornice Studio",

            ["BezelStyleCyberArcade"] = "Cyber Arcade",

            ["BezelStyleMuseumDark"] = "Metallo Scuro",

            ["BezelStyleRetroMagazine"] = "Retro 90s",

            ["BezelStyleCustom"] = "PNG Personalizzato",

            ["StudioImportShaderBtn"] = "Importa Shader (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "Palette dei comandi (Ctrl+K)",

            ["MenuTools"] = "Strumenti",

            ["RomDetailsRaAccountRow"] = "Account:",

            ["RomDetailsRaLoadBtn"] = "Carica obiettivi",

            ["RomDetailsRaModeRow"] = "Modalità:",

            ["RomDetailsRaNoSessionHint"] = "Fai clic su \"Carica obiettivi\" per visualizzare l'elenco degli obiettivi e i progressi per questo gioco.",

            ["RomDetailsRaOpenHubBtn"] = "Apri centro obiettivi",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} obiettivi ({2}/{3} punti)",

            ["RomDetailsTabAchievements"] = "Obiettivi",

            ["SetCloseToTrayChk"] = "Riduci a icona nell'area di notifica alla chiusura",

            ["SetResetKeysDefaultBtn"] = "Ripristina tasti predefiniti",

            ["SetShowFpsOverlayChk"] = "Mostra overlay FPS e tempo fotogramma (F3)",

            ["StatusAudioMuted"] = "Audio muto",

            ["StatusGpuAuto"] = "GPU: Auto",

            ["StatusGpuDeviceLabel"] = "Dispositivo grafico",

            ["ThemeSubCyberpunk"] = "Night City neon: giallo e rosa acceso",

            ["ThemeSubDark"] = "Ardesia cyber e ciano",

            ["ThemeSubDay"] = "Chiaro ad alto contrasto e blu oceano",

            ["ThemeSubElemental"] = "Smeraldo matrice e foresta cyber",

            ["ThemeSubFantasy"] = "Oro reale e blu notte profondo",

            ["ThemeSubMidnight"] = "Ametista scura e viola neon",

            ["ThemeSubNight"] = "Nero puro OLED e ciano elettrico",

            ["ThemeSubStorm"] = "Plasma aurora e magenta elettrico",

            ["ThemeSubWh40k"] = "Oro gotico imperiale e titanio scuro",

            ["UpdateSourceAsk"] = "Chiedi ogni volta",

            ["ViewToggleLabel"] = "Vista",

            ["NavNetplay"] = "Periferiche",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "STANZE LAN RILEVATE",

            ["SetUpdateMirrorStatusFmt"] = "Versione attuale: {0}. Mirror: GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "Softcore",

            ["RaMetricHardcore2x"] = "Hardcore (2x pt)",

            ["MpTabSubtitle"] = "4P Controllers, Pistola Rumble Pak, Disco 64DD e Gettoni",

            ["SetScale2xLong"] = "2x Nativo (640x480)",

            ["SetScale3xLong"] = "3x Nativo (960x720)",

            ["SetScale4xLong"] = "4x Nativo (1280x960)",

            ["RendererApiInfoFormat"] = "API dispositivo: Vulkan {0} (min 1.1) | OpenGL: {1} (min 3.0)",

            ["RendererOpenGlDesc"] = "Massima compatibilità con GPU meno recenti e driver (min OpenGL 3.0)",

            ["RendererVulkanDesc"] = "Pipeline GPU ad alta velocità predefinita con fallback automatico su OpenGL (min Vulkan 1.0)",

            ["OptLiteDesc"] = "Carico minimo: disattiva shader pesanti, FSR 3 e generazione fotogrammi",

            ["OptBalancedDesc"] = "Equilibrio ottimale tra 60 FPS, riavvolgimento (16 MB) e resa LCD nitida",

            ["OptPerformanceDesc"] = "Massime prestazioni con Run-Ahead di 1 fotogramma e upscaling GPU completo",

            ["OptAccuracyDesc"] = "Interpolazione audio Hermite e buffer di riavvolgimento da 24 MB per la massima fedeltà",

            ["StormCompilerModeBalancedDesc"] = "Esecuzione VR4300/RDP bilanciata con frame pacing fluido e zero artefatti",

            ["StormCompilerModePerformanceDesc"] = "Pipeline RDP/RSP veloce per il massimo framerate su qualsiasi dispositivo",

            ["StormCompilerModeMaximumDesc"] = "Pipeline STORM COMPILER completa: FastMem + SIMD + righe delta XOR e ottimizzazione",

            ["StormCompilerModeAuto"] = "Auto (Adattivo)",

            ["StormCompilerModeAutoDesc"] = "Seleziona automaticamente il profilo STORM COMPILER ottimale per questo PC e gioco",

            ["StormCompilerModeCompatibility"] = "Compatibilità (Sicuro)",

            ["StormCompilerModeCompatibilityDesc"] = "Esecuzione scalare sicura senza salto dei cicli di attesa",

            ["StormCompilerModeUltra"] = "Ultra (STORM COMPILER Max)",

            ["StormCompilerModeUltraDesc"] = "Pipeline STORM COMPILER massima: FastMem + SIMD SSE2 + ottimizzazione XOR",

            ["FilterNearestDesc"] = "Pixel nitidi senza interpolazione",

            ["FilterBilinearDesc"] = "Filtraggio lineare morbido",

            ["FilterLcdGridDesc"] = "Matrice di punti e griglia pixel classica",

            ["FilterRgbSubpixelDesc"] = "Layout RGB autentico dei subpixel LCD a colori",

            ["FilterXbrzLiteDesc"] = "Leggero smoothing dei bordi diagonali",

            ["FilterCrtScanlinesDesc"] = "Linee di scansione CRT retrò",

            ["FilterSharpBilinearDesc"] = "Scaling bilineare nitido senza sfocatura",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (EASU + RCAS)",

            ["FilterFsr3Desc"] = "AMD FSR 3 accumulo temporale con YCoCg e RCAS",

            ["FsrQuality0Desc"] = "Antialiasing temporale a risoluzione nativa completa (100%) senza riduzione",

            ["FsrQuality1Desc"] = "Scala interna 80% (1.25x) - nitidezza superiore consigliata",

            ["FsrQuality2Desc"] = "Scala interna 67% (1.50x) con alta nitidezza e carico GPU bilanciato",

            ["FsrQuality3Desc"] = "Scala interna 59% (1.70x) per bilanciare nitidezza e fluidità",

            ["FsrQuality4Desc"] = "Scala interna 50% (2.00x) per FPS più alti su GPU di fascia media",

            ["FsrQuality5Desc"] = "Scala interna 33% (3.00x) per il massimo FPS su dispositivi modesti",

            ["Depth3dMode0Desc"] = "Output 2D standard senza parallasse di profondità",

            ["Depth3dMode1Desc"] = "Separazione dinamica dei livelli di profondità",

            ["Depth3dMode2Desc"] = "Separazione 3D stereoscopica rosso/ciano per occhiali 3D",

            ["Depth3dMode3Desc"] = "Coppia stereo affiancata per visori XR/VR e occhiali AR",

            ["SetAspectKeepDesc"] = "Mantiene le proporzioni originali della console senza distorsioni",

            ["SetAspectIntDesc"] = "Scalatura intera rigorosa per pixel perfettamente nitidi",

            ["SetAspectStretchDesc"] = "Adatta l'immagine di gioco all'intero schermo",

            ["FilterRusTranslations"] = "Tradotti",

            ["AboutDiagnosticsCopyBtn"] = "Copia diagnostica GPU e sistema",

            ["AboutDiagnosticsCopied"] = "Diagnostica copiata negli appunti",

            ["SetShowTouchTitle"] = "Controlli touch su schermo",

            ["SetHideTouchGamepadTitle"] = "Nascondi controlli touch quando un gamepad e connesso",

            ["SetFfModeLabel"] = "Modalita avanzamento rapido",

            ["FfModeToggle"] = "Alterna (attiva/disattiva con un tocco)",

            ["FfModeHold"] = "Tieni premuto (accelera finche tenuto)",

            ["KeyOpenMenu"] = "Apri menu pausa",

            ["KeyHoldFastForward"] = "Avanzamento rapido (Tieni)",

            ["KeyToggleTouch"] = "Attiva/disattiva touch",

            ["KeyLockScreenView"] = "Attiva/disattiva blocco vista",

            ["SetScreenViewLock"] = "Blocca vista schermo",

            ["StatsTabOverview"] = "Panoramica",

            ["StatsTabAnalytics"] = "Statistiche",

            ["StatsTabByGame"] = "Per gioco",

            ["StatsSummaryFmt"] = "Giochi: {0} | Giocati: {1} | Preferiti: {2} | Tempo totale: {3}h {4}m",

            ["StatsPlatformRowFmt"] = "{0}: {1} giochi ({2} min)",

            ["NavStats"] = "Statistiche",

            ["FilterRecentPlayed"] = "Recenti",

            ["FilterUnplayed"] = "Mai giocati",

            ["FilterHasSaves"] = "Con salvataggi",

            ["UpdateHideBackground"] = "In background",

            ["StatsExportDoneFmt"] = "Statistiche esportate: {0}",

            ["StatsTotalGames"] = "Giochi totali",

            ["StatsTotalTime"] = "Ultima partita",

            ["StatsTotalLaunches"] = "Avvii",

            ["StatsFavorites"] = "Preferiti",

            ["StatsMostPlayed"] = "Più giocato",

            ["ShaderPreviewBefore"] = "PRIMA",

            ["ShaderApplyBtn"] = "Applica shader",

            ["SetBiosFds"] = "BIOS Nintendo 64DD (IPL.n64):",

            ["SetNesPalLabel"] = "Profilo colore Nintendo 64:",

            ["SetNesRegionLabel"] = "Regione e timing N64:",

            ["RegionAuto"] = "Automatico",

            ["SetRemoveSpriteLimit"] = "Rimuovi limite 8 sprite per linea (meno sfarfallio)",

            ["SetOverscanCrop"] = "Ritaglia bordi Overscan",

            ["SetShowTranslateBtnChk"] = "Mostra pulsante traduzione schermo (nascosto di default)",

            ["HudFdsFlipBtn"] = "Gira Disco",

            ["HudFdsFlipDone"] = "Lato disco 64DD cambiato",

            ["HudFdsEjectBtn"] = "Espelli / Inserisci",

            ["HudFdsEjectDone"] = "Lettore 64DD commutato",

            ["HudInsertCoinBtn"] = "Inserisci Gettone",

            ["HudInsertCoinDone"] = "Gettone inserito",

            ["HudTranslateBtn"] = "Traduci",

            ["HudTranslateReady"] = "Traduzione schermo pronta",

            ["KeyMicLabel"] = "Microfono (VRU)",

            ["MpFourScoreLabel"] = "Four Score (4 giocatori):",

            ["MpFourScoreAuto"] = "Automatico",

            ["MpFourScoreOn"] = "Attivo (4 giocatori)",

            ["MpFourScoreOff"] = "Disattivo (2 giocatori)",

            ["MpZapperLabel"] = "Pistola Rumble Pak:",

            ["MpZapperAuto"] = "Auto",

            ["MpZapperPort2"] = "Porta 2 Rumble Pak",

            ["MpZapperOff"] = "Disattivo",

            ["MpFdsAutoInsert"] = "Inserisci automaticamente lato A 64DD all avvio",

            ["MpStatusStandard"] = "Controller standard (2 giocatori)",

            ["MpStatusFourScore"] = "Four Score attivo (4 giocatori)",

            ["MpStatusZapper"] = "Pistola Rumble Pak attiva (Porta 2)",

            ["SetSkinNesLabel"] = "Skin 3D N64:",

            ["SetSkinFamicomLabel"] = "Skin 3D Nintendo 64DD:",

            ["SetSkinFdsLabel"] = "Skin 3D Nintendo iQue Player:",

            ["SetSkinDendyLabel"] = "Skin 3D Seta Aleck 64:",

            ["SetSkinVsLabel"] = "Skin 3D Seta Aleck 64:",

            ["SetSkinPc10Label"] = "Skin 3D Seta Aleck 64:",

            ["SetSkinNmLabel"] = "Skin 3D N64:",

            ["StormCompilerModeLowLatency"] = "Bassa latenza (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "Latenza minima con run-ahead e sincronizzazione RDP rapida",

            ["Np4HubTitle"] = "Multigiocatore (4 modalita)",

            ["Np4ModeLocal"] = "Locale",

            ["Np4ModeLan"] = "Rete LAN",

            ["Np4ModeInternet"] = "Internet (SGW)",

            ["Np4ModeLocalNet"] = "Link su Internet",

            ["Np4LocalDesc"] = "Gioca su un dispositivo con controller P1/P2+ e periferiche locali.",

            ["Np4LanDesc"] = "Crea o entra in una stanza su Wi-Fi / Ethernet locale via UDP o IP:Porta.",

            ["Np4InternetDesc"] = "Crea o entra con codice stanza tramite il relay SGW.",

            ["Np4LocalNetDesc"] = "Inoltra i pacchetti link locali via Internet con un codice stanza SGW.",

            ["Np4RoomCodeLabel"] = "Codice stanza",

            ["Np4RoomNameLabel"] = "Nome stanza",

            ["Np4PlayerNameLabel"] = "Nome giocatore",

            ["Np4HostIpLabel"] = "IP host",

            ["Np4PortLabel"] = "Porta",

            ["Np4BtnStartLocal"] = "Attiva Co-op Locale",

            ["Np4BtnHostLan"] = "Ospita LAN",

            ["Np4BtnJoinLan"] = "Unisciti via IP",

            ["Np4BtnScanLan"] = "Cerca LAN",

            ["Np4BtnCreateRoom"] = "Crea Stanza",

            ["Np4BtnJoinRoom"] = "Entra con Codice",

            ["Np4BtnListRooms"] = "Aggiorna Stanze",

            ["Np4BtnDisconnect"] = "Disconnetti",

            ["Np4StatusIdle"] = "Non connesso",

            ["Np4StatusActiveFmt"] = "Attivo: P{0} ({1}P, {2} ms)",

            ["Np4RoomsEmpty"] = "Nessuna stanza attiva trovata.",

            ["Np4LanRoomsHeader"] = "Stanze LAN trovate",

            ["Np4SgwRoomsHeader"] = "Stanze Internet SGW",

            ["Np4RoomCreatedFmt"] = "Stanza creata: {0}",

            ["Np4RoomJoinedFmt"] = "Entrato nella stanza {0} (P{1})",

            ["Np4ErrorFmt"] = "Errore relay: {0}",

            ["Np4PacketsFmt"] = "TX {0} / RX {1}",

            ["Np4LocalStarted"] = "Multigiocatore locale attivo",

            ["SetSkinActiveLabel"] = "Skin 3D console:",

            ["SetN64RegionLabel"] = "Regione video N64:",

            ["SetN64RdpLabel"] = "Modalità grafica STORM CORE:",

            ["SetN64CpuLabel"] = "Modalità core CPU:",

            ["SetN64ExpPak"] = "Memoria RDRAM (Expansion Pak):",

            ["SetN64RspLabel"] = "Plugin audio RSP:",

            ["SetN64Ram4Mb"] = "4 MB (Standard)",

            ["SetN64Ram8Mb"] = "8 MB (Expansion Pak)",

            ["SetN64FbEmulation"] = "Emulazione framebuffer",

            ["SetN64CopyColorLabel"] = "Copia colore su RDRAM:",

            ["SetN64CopyColorOff"] = "Disattivato",

            ["SetN64CopyColorSync"] = "Sincrono",

            ["SetN64CopyColorAsync"] = "Asincrono",

            ["SetN64HwLighting"] = "Illuminazione hardware",

            ["SetN64NativeResLabel"] = "Fattore risoluzione nativa:",

            ["SetN64NativeResOff"] = "Disattivato",

            ["SetN64CountPerOpLabel"] = "CountPerOp:",

            ["LeftHandedMode"] = "Modalità mancini",

            ["SetBios64ddIpl"] = "BIOS IPL 64DD (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "BIOS Aleck 64 (aleck64.zip):",

            ["HudDdFlipBtn"] = "Capovolgi lato 64DD",

            ["HudDdFlipDone"] = "Lato disco 64DD capovolto",

            ["HudDdEjectBtn"] = "Espelli / Inserisci 64DD",

            ["HudDdEjectDone"] = "Disco 64DD commutato",

            ["SetDreamRegionLabel"] = "Regione Dreamcast:",

            ["SetDreamCable"] = "Modalità cavo video:",

            ["SetDreamWidescreen"] = "Hack widescreen 16:9",

            ["SetDreamPerPixel"] = "Ordinamento alfa per pixel",

            ["SetDreamVmuPip"] = "Mostra overlay LCD VMU dal vivo",

            ["SetBiosDcDir"] = "Cartella BIOS Dreamcast:",

            ["SetBiosVmu"] = "BIOS VMU (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "Cambia disco successivo",

            ["HudDiscNextDone"] = "Passato al disco successivo",

            ["SettingsWindowTitle"] = "Impostazioni",
            ["SettingsRestoreDefaultsBtn"] = "Predefiniti",
            ["ActionOk"] = "OK",
            ["RestoreDefaultsConfirmMsg"] = "Impostazioni predefinite ripristinate",
            ["ViewModeGrid"] = "Griglia",
            ["ViewModeList"] = "Elenco",
            ["PlatformAllOption"] = "Tutte le piattaforme",
            ["SortByTitle"] = "Per titolo",
            ["SortByRecent"] = "Giocati di recente",
            ["SortByMostPlayed"] = "Più giocati",
            ["SortBySize"] = "Per dimensione",
            ["StatusBarCustomize"] = "Barra di stato",
            ["StatusBarShowSpeed"] = "Velocità (%)",
            ["StatusBarShowFps"] = "Fotogrammi (FPS)",
            ["StatusBarShowFrametime"] = "Tempo fotogramma (ms)",
            ["StatusBarShowRam"] = "Memoria (MB)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} ms",
            ["StatusBarRamFmt"] = "{0} MB",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (Prestazioni)",
            ["SetN64RdpAccurate"] = "STORM CORE (Precisione per ciclo)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (Veloce)",
            ["SetN64RspLle"] = "LLE (Precisione per ciclo)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "Interprete con cache",
            ["SetCpuPureInterp"] = "Interprete puro",
            ["PakPortFmt"] = "Controller Pak (Porta {0}):",
            ["PakNone"] = "Nessuno",
            ["PakMemPak"] = "Memory Pak",
            ["PakRumble"] = "Porta 2 Rumble Pak",
            ["PakTransfer"] = "Transfer Pak",
            ["SkinN64Charcoal"] = "N64 Grigio antracite",
            ["SkinN64FuntasticGrape"] = "Funtastic Viola uva",
            ["SkinN64FuntasticIce"] = "Funtastic Blu ghiaccio",
            ["SkinN64FuntasticJungle"] = "Funtastic Verde giungla",
            ["SkinN64FuntasticFire"] = "Funtastic Arancio fuoco",
            ["SkinN64FuntasticWatermelon"] = "Funtastic Rosso anguria",
            ["SkinN64FuntasticSmoke"] = "Funtastic Nero fumo",
            ["SkinN64PikachuBlue"] = "Pikachu N64 Blu",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD Unità antracite",
            ["SkinN64DdRandnetBlue"] = "64DD Blu Randnet",
            ["SkinN64DdDevAmber"] = "64DD Ambra sviluppo",
            ["SkinN64DdFzeroRed"] = "64DD F-Zero Cremisi",
            ["SkinN64DdMarioArtist"] = "64DD Studio Mario Artist",
            ["SkinN64DdBrushedTitanium"] = "64DD Titanio spazzolato",
            ["SkinN64DdGoldEdition"] = "64DD Oro campionato",
            ["SkinN64DdTransparentCrystal"] = "64DD Cristallo trasparente",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue Ardesia classico",
            ["SkinIqueGlacierWhite"] = "iQue Bianco ghiacciaio",
            ["SkinIqueJadeEmerald"] = "iQue Giada smeraldo",
            ["SkinIqueCrimsonDragon"] = "iQue Drago cremisi",
            ["SkinIqueCobaltBlue"] = "iQue Blu cobalto",
            ["SkinIqueCarbonPro"] = "iQue Carbonio Pro",
            ["SkinIqueGoldEdition"] = "iQue Edizione oro",
            ["SkinIqueTransparentCrystal"] = "iQue Cristallo trasparente",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 Rosso arcade",
            ["SkinAleck64CyberNavy"] = "Aleck 64 Blu marino cyber",
            ["SkinAleck64NeoSteel"] = "Aleck 64 Acciaio neo",
            ["SkinAleck64AmberCrt"] = "Aleck 64 CRT ambra",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 Cabina smeraldo",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 Nero mezzanotte",
            ["SkinAleck64GoldEdition"] = "Aleck 64 Edizione oro",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 Cabina cristallo",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "CLOUD",
            ["BtnDelete"] = "Elimina",
            ["ConfirmDeleteTitle"] = "Eliminare il gioco dal disco?",
            ["ConfirmDeleteMsgFmt"] = "Il file \"{1}\" ({0}) verrà eliminato definitivamente dal disco. I salvataggi resteranno intatti.",
            ["CtxDeleteGame"] = "Elimina gioco...",
            ["CtxOpenFolder"] = "Apri cartella",
            ["ErrDeleteCloudBlocked"] = "I giochi cloud di STORM GAMES WORLD non possono essere eliminati dal disco.",
            ["OptSgwDirectPlay"] = "Avvio diretto dei giochi dal catalogo STORM GAMES WORLD (senza download manuale)",
            ["SgwStreamLaunchingTitle"] = "Caricamento gioco da STORM GAMES WORLD...",
            ["ToastGameDeletedFmt"] = "Gioco eliminato dal disco: {0}",
            ["RemovableDrivesLabel"] = "Unità rimovibili (USB / microSD):",
        },

        ["pt"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "Atalhos do controle (XInput)",
            ["KeySlotPrevLabel"] = "Slot anterior",
            ["KeySlotNextLabel"] = "Proximo slot",
            ["KeyVolUpLabel"] = "Aumentar volume",
            ["KeyVolDownLabel"] = "Diminuir volume",
            ["SetPressGamepadWait"] = "Pressione botao/stick...",
            ["SetResetGamepadHotkeysBtn"] = "Redefinir atalhos do controle",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Emulador de Nintendo 64, Nintendo 64DD, Nintendo iQue Player e Seta Aleck 64",

            ["MenuFile"] = "Arquivo",

            ["MenuEmulation"] = "Emulação",

            ["MenuSkins"] = "Skins e Overlays",

            ["MenuSettings"] = "Configurações",

            ["MenuHelp"] = "Ajuda",

            ["MenuOpenRom"] = "Abrir ROM do jogo...",

            ["MenuScanFolder"] = "Adicionar pasta de jogos...",

            ["MenuRescanLibrary"] = "Reescanear biblioteca",

            ["MenuExit"] = "Sair",

            ["MenuResume"] = "Continuar",

            ["MenuPause"] = "Pausar",

            ["MenuReset"] = "Reiniciar console",

            ["MenuQuickSave"] = "Salvamento rápido",

            ["MenuQuickLoad"] = "Carregamento rápido",

            ["MenuCheckUpdates"] = "Verificar atualizações...",

            ["MenuAbout"] = "Sobre o STORM N64",

            ["LaunchGame"] = "Iniciar jogo",

            ["ActionClose"] = "Fechar",

            ["ActionCancel"] = "Cancelar",

            ["TrayReady"] = "Pronto",

            ["TrayOpenWindow"] = "Abrir janela principal",

            ["TrayContinue"] = "Continuar jogo",

            ["TrayPause"] = "Pausar emulação",

            ["TraySettings"] = "Configurações",

            ["TrayExit"] = "Sair",

            ["SettingsSavedMsg"] = "Configuração salva",

            ["SearchLibraryPlaceholder"] = "Buscar jogos na biblioteca...",

            ["SearchSettingsPlaceholder"] = "Pesquisar configurações...",

            ["SaveSettingsBtn"] = "Salvar configurações",

            ["TabCoreOpt"] = "Sistema",

            ["TabVideo"] = "Vídeo",

            ["TabCoversBadges"] = "Biblioteca e capas",

            ["TabMultiplayer"] = "Perifericos (4P / Rumble Pak / 64DD)",

            ["TabAudio"] = "Áudio",

            ["TabSkins"] = "Skins 3D e Overlays",

            ["TabInput"] = "Entrada",

            ["TabRA"] = "RetroAchievements",

            ["TabThemes"] = "Geral",

            ["SecCoversTitle"] = "Fontes de capas (Desligado por padrão)",

            ["SecBadgesTitle"] = "Emblemas dos cards",

            ["OptLibretroCovers"] = "Mostrar capas Libretro (indice N64 / 64DD)",

            ["OptRaCovers"] = "Insígnias do RetroAchievements (por hash da ROM)",

            ["OptPlatformBadge"] = "Mostrar selo da plataforma (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "Mostrar emblema de região (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "Mostrar emblemas de hardware (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "Mostrar emblema troféu RetroAchievements",

            ["BtnClearCoverCache"] = "Limpar cache de capas",

            ["BtnFetchCoversNow"] = "Baixar capas ausentes agora",

            ["OptProfileTitle"] = "Modo de desempenho",

            ["OptLite"] = "Leve (PCs antigos / Economia)",

            ["OptBalanced"] = "Equilibrado (Recomendado)",

            ["OptPerformance"] = "Desempenho (PCs modernos)",

            ["OptAccuracy"] = "Alta precisão (Precisão máxima)",

            ["MpSectionTitle"] = "Perifericos N64 e Coop: 4P Controllers, Rumble Pak e 64DD",

            ["MpDisconnected"] = "Desconectado",

            ["MpModeLoopback"] = "Link local Loopback",

            ["MpBtnConnect"] = "Iniciar / Conectar",

            ["MpBtnDisconnect"] = "Desconectar",

            ["MpBtnScanLan"] = "Buscar salas LAN / Wi-Fi",

            ["RaCenterTitle"] = "CENTRAL RETROACHIEVEMENTS",

            ["RaTestConn"] = "Testar conexão",

            ["RaRefreshProfile"] = "Atualizar perfil e pontos",

            ["RaSyncQueue"] = "Sincronizar fila offline",

            ["RaAccountSettings"] = "Conta e login",

            ["RaOpenWeb"] = "Abrir no RetroAchievements.org",

            ["RaFilterAll"] = "Todos",

            ["RaFilterUnlocked"] = "Desbloqueados",

            ["RaFilterLocked"] = "Bloqueados",

            ["RaFilterMissable"] = "Perdíveis",

            ["RaFilterLeaderboards"] = "Placares",

            ["PauseBadge"] = "PAUSADO",

            ["PauseTabSlots"] = "Slots (10)",

            ["PauseTabSkins"] = "Skin e Overlay",

            ["PauseTabVideo"] = "Vídeo e desempenho",

            ["PauseTabAudio"] = "Mixer de áudio",

            ["PauseTabLink"] = "Rede / Link",

            ["PauseTabSensors"] = "Sensores e núcleo",

            ["PauseTabRam"] = "Busca RAM",

            ["PauseExitLib"] = "Sair para biblioteca",

            ["UpdateCheckingTitle"] = "Verificando atualizações...",

            ["UpdateCheckingSubtitle"] = "Consultando GitHub Releases API (ReiKatari/STORM_N64) e espelho STORM GAMES WORLD...",

            ["UpdateAvailableTitle"] = "Atualização disponível",

            ["UpdateCurrentLabel"] = "Atual",

            ["UpdateNewLabel"] = "Nova",

            ["UpdateWhatsNewLabel"] = "Novidades:",

            ["UpdateNowBtn"] = "Atualizar agora",

            ["UpdateRemindLaterBtn"] = "Lembrar depois",

            ["UpdateSkipVersionBtn"] = "Pular versão",

            ["UpdateOpenPageBtn"] = "Abrir página da versão",

            ["UpdatePreparing"] = "Preparando download...",

            ["UpdateUpToDateTitle"] = "Versão atualizada",

            ["UpdateUpToDateMsg"] = "Você está usando a versão mais recente STORM N64 {0} (fonte: {1}).",

            ["UpdateErrorTitle"] = "Erro ao verificar atualizações",

            ["UpdateErrorDefault"] = "Não foi possível obter informações sobre atualizações.",

            ["UpdateErrorDownload"] = "Falha ao baixar ou verificar o pacote de atualização.",

            ["UpdateRetryBtn"] = "Tentar novamente",

            ["UpdateOkBtn"] = "OK",

            ["UpdateSizeMbFmt"] = "{0:F1} MB",

            ["UpdateSpeedMbFmt"] = "{0:F1} MB/s",

            ["RomFoldersTitle"] = "Pastas de ROMs (Biblioteca)",

            ["RomFoldersDesc"] = "A pasta roms integrada e os diretórios padrão também são verificados automaticamente.",

            ["BtnAddFolder"] = "Pasta ROM",

            ["BtnRemoveFolder"] = "Remover",

            ["RomFoldersEmpty"] = "Nenhuma pasta de ROMs personalizada adicionada.",

            ["BtnBrowse"] = "Procurar",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "Predefinição de qualidade FSR:",

            ["FsrQuality0"] = "AA Nativo (100%)",

            ["FsrQuality1"] = "Super Qualidade (80%)",

            ["FsrQuality2"] = "Qualidade (67%)",

            ["FsrQuality3"] = "Equilibrado (59%)",

            ["FsrQuality4"] = "Desempenho (50%)",

            ["FsrQuality5"] = "Ultra Desempenho (33%)",

            ["FsrSharpnessLabel"] = "Nitidez FSR RCAS:",

            ["Depth3dSection"] = "Profundidade 3D, efeitos e cor",

            ["Depth3dModeLabel"] = "Modo de profundidade 3D:",

            ["Depth3dMode0"] = "Desativado",

            ["Depth3dMode1"] = "Paralaxe 3D (profundidade de janela)",

            ["Depth3dMode2"] = "Anáglifo 3D estereoscópico (vermelho / ciano)",

            ["Depth3dMode3"] = "3D estereoscópico lado a lado (XR / VR)",

            ["Depth3dStrengthLabel"] = "Intensidade da profundidade 3D:",

            ["FrameGenToggle"] = "Geração de quadros (60 -> 120 FPS)",

            ["FrameGenNote"] = "Interpolação opcional de ponto médio para telas de 120 Hz (+~16.7 ms de latência de entrada). Compatível com RetroAchievements Hardcore.",

            ["GpuRendererLabel"] = "Renderizador:",

            ["GpuMinReqLabel"] = "Mínimo: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "Catálogo",

            ["NavLibrary"] = "Biblioteca",

            ["NavFavorites"] = "Favoritos",

            ["NavRecent"] = "Recentes",

            ["NavSkins"] = "Capas 3D",

            ["NavAchievements"] = "Conquistas",

            ["NavSettings"] = "Ajustes",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "Catalogo oficial de jogos e traducoes de Nintendo 64 / 64DD / iQue / Aleck 64",

            ["CatalogSearchPlaceholder"] = "Pesquisar jogos e traduções no catálogo...",

            ["CatalogRefreshBtn"] = "Atualizar",

            ["CatalogFolderLabel"] = "Pasta de download:",

            ["CatalogRegionAll"] = "Todas regiões",
            ["CatalogSourceInstalled"] = "Instalados",
            ["CatalogSourceOtherTeams"] = "Outras equipes",
            ["HudRewindSpeedFmt"] = "Retroceder ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "RETROCEDER",
            ["HudFfSpeedTitle"] = "VELOCIDADE",
            ["HudFfMaxLabel"] = "MÁX",
            ["HudRewindEmpty"] = "Sem quadros para retroceder",
            ["CatalogFilterAll"] = "Todos",

            ["CatalogFilterTranslations"] = "Traduções",

            ["CatalogFilterUpdatesFmt"] = "Atualizações ({0})",

            ["CatalogDownloadBtn"] = "Baixar",

            ["CatalogUpdateFmt"] = "Atualizar ({0} -> {1})",

            ["CatalogUpdateBtn"] = "Atualizar",

            ["CatalogTranslateBtn"] = "Baixar tradução (RUS)",

            ["CatalogInstalledBadge"] = "Instalado",

            ["CatalogUpdateTooltip"] = "Todos os saves (.sav), estados, .raprog, cheats e favoritos são migrados automaticamente e o arquivo antigo é removido.",

            ["CatalogCancelBtn"] = "Cancelar",

            ["CatalogEmptyMsg"] = "Nenhum jogo encontrado. Clique em Atualizar ou ajuste o filtro.",

            ["CatalogLoadingMsg"] = "Carregando catálogo STORM GAMES WORLD...",

            ["CatalogDownloadingFmt"] = "Baixando: {0}",

            ["CatalogDoneMsgFmt"] = "Concluído: {0}",

            ["BtnUpdateFromSgw"] = "Atualizar do STORM GAMES WORLD",

            ["BadgeUpdatePrefix"] = "ATU",

            ["UpdateSourceLabel"] = "Fonte de download",

            ["DefaultUpdateSourceSetting"] = "Fonte de atualização padrão:",

            ["AutoCheckGameUpdatesSetting"] = "Verificação em segundo plano de atualizações de jogos e traduções (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "Saves (.sav), estados, cheats e favoritos são migrados automaticamente.",

            ["CatalogMetaTitle"] = "Nome do jogo:",

            ["CatalogMetaRegion"] = "Região:",

            ["CatalogMetaVersion"] = "Versão:",

            ["CatalogMetaCodeName"] = "Codinome:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "Tradutor:",

            ["CatalogMetaTranslationVersion"] = "Versão da tradução:",

            ["CatalogMetaSize"] = "Tamanho:",

            ["CatalogNotesShow"] = "Mostrar notas de tradução",

            ["CatalogNotesHide"] = "Ocultar notas de tradução",

            ["CatalogHttp404Error"] = "Arquivo ausente ou temporariamente indisponível no servidor (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "{0} atualizações de jogos disponíveis no STORM GAMES WORLD",

            ["CatalogBannerOpenUpdates"] = "Ver",

            ["CatalogReasonRusAvailable"] = "Tradução em russo disponível",

            ["CatalogReasonTransUpdate"] = "Atualização de tradução disponível",

            ["CatalogReasonNewVersion"] = "Nova versão de ROM disponível",

            ["CatalogTransTypeTextAndTextures"] = "Texto e texturas",

            ["CatalogTransTypeTextOnly"] = "Apenas texto",

            ["CatalogTransTypeTextAndVoice"] = "Texto e dublagem",

            ["CatalogTransTypeFull"] = "Tradução completa",

            ["CatalogTransTypeVoice"] = "Dublagem",

            ["CatalogTransTypeSubtitles"] = "Legendas",

            ["FsrInterlockLiteBanner"] = "Perfil Leve (PCs antigos) ativo - AMD FSR 3 e Geração de quadros (60 -> 120 FPS) bloqueados",

            ["FsrInterlockSwitchBalancedBtn"] = "Mudar para Equilibrado",

            ["FsrInterlockShaderBanner"] = "Shader personalizado ativo (.slangp: {0}) - AMD FSR integrado desativado",

            ["FsrInterlockResetShaderBtn"] = "Redefinir shader (.slangp)",

            ["FsrInterlockActiveFsr1"] = "Ativo: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "Ativo: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "Geração de quadros 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "Selecione o filtro AMD FSR 1 ou AMD FSR 3 para ajustar nitidez e predefinições",

            ["FsrInterlockRequiresFsrHint"] = "Disponível apenas ao selecionar AMD FSR 1 ou AMD FSR 3",

            ["FsrInterlockControlsShaderDisabled"] = "Desativado: há um shader personalizado (.slangp) ativo",

            ["FsrInterlockFrameGenLockReason"] = "Bloqueado no perfil Leve (PCs antigos). Mude para Equilibrado para ativar 60 -> 120 FPS.",

            ["FsrInterlockFsr3LockHint"] = "AMD FSR 3 está bloqueado no perfil Leve (use Bilinear ou AMD FSR 1).",

            ["FsrInterlockFsr3RejectedMsg"] = "AMD FSR 3 indisponível no perfil Leve - revertido para Bilinear.",

            ["FsrInterlockLockedTag"] = "Bloqueado",

            ["ModFilterAll"] = "Todos os mods",

            ["SystemLcdFilterLabel"] = "Filtro LCD do sistema:",

            ["UpscalingAlgorithmLabel"] = "Algoritmo de escala:",

            ["FilterNearest"] = "Nenhum (Nearest)",

            ["FilterBilinear"] = "Linear",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "Subpixels LCD",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "Scanlines",

            ["FilterSharpBilinear"] = "Bilinear nítido",

            ["UnitMb"] = "MB",

            ["UnitKb"] = "KB",

            ["UnitBytes"] = "bytes",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "quadros",

            ["UnitPts"] = "pts",

            ["CommonError"] = "Erro",

            ["SizeMbFmt"] = "{0:0.1} MB",

            ["SizeKbFmt"] = "{0:0} KB",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} MB",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "Pronto",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "Núcleo unificado STORM N64 pronto",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "Configuração salva",

            ["UiSelectOrDropRom"] = "Selecione um jogo ou solte uma ROM na janela",

            ["UiLaunchFailedFmt"] = "Falha ao iniciar {0}",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3} pts)",

            ["UiUnsupportedFileFmt"] = "Arquivo incompatível ou corrompido: {0}",

            ["MainCoresVersionFmt"] = "Núcleo unificado STORM N64 | Versão storm_n64_core: {0}",

            ["AboutOpenSourceDesc"] = "Software 100% gratuito e de código aberto (MPL-2.0): sem anúncios, assinaturas ou telemetria.",

            ["PrivacyPolicyLink"] = "Política de Privacidade",

            ["ThirdPartyLicensesLink"] = "Licenças de terceiros",

            ["DialogRomFilterName"] = "ROMs Nintendo 64 / 64DD / iQue / Aleck 64",

            ["BentoHardwareHeader"] = "NÚCLEOS ATIVOS E SKINS 3D",

            ["BentoCoreNotLoaded"] = "Núcleo não carregado",

            ["BentoCoresPrefix"] = "Núcleos:",

            ["SetSecStormCoreCompiler"] = "STORM CORE e STORM COMPILER",

            ["SetEnableStormCompiler"] = "Ativar STORM COMPILER (Aceleração VR4300/RDP + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "Modo STORM COMPILER:",

            ["StormCompilerModeBalanced"] = "Equilibrado",

            ["StormCompilerModePerformance"] = "Desempenho",

            ["StormCompilerModeMaximum"] = "Maximo (Rec.)",

            ["StormCompilerOffLabel"] = "Desl. (Scalar)",

            ["BentoCompilerPrefix"] = "Compilador:",

            ["SetSecPerformanceTiming"] = "Desempenho, tempo e retrocesso",

            ["SetSecCoreBios"] = "Regiao e Discos 64DD",

            ["BentoConfigureSkinsBtn"] = "Configurar skins 3D e sobreposições",

            ["HeroViewFullCoverTip"] = "Clique para ver a capa em tela cheia",

            ["HeroEmptyTitle"] = "Escolha um jogo da biblioteca ou arraste uma ROM",

            ["HeroDesc"] = "Suporta Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64, skins 3D e patches IPS/UPS/BPS.",

            ["HeroLaunchGame"] = "Iniciar jogo",

            ["HeroGameDetails"] = "Detalhes do jogo",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - Pronto para iniciar",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = "Arraste um arquivo .z64, .n64, .v64, .ndd, .wad, .u3, .zip ou .7z ou escolha uma pasta.",

            ["HeroMetaFmt"] = "Código: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "Execuções: {0} | Clique na capa para ampliar.",

            ["HeroPlaysNoCoverFmt"] = "Execuções: {0} | Abra os detalhes para configurar trapaças e saves.",

            ["FilterAll"] = "Todos os jogos",

            ["FilterFavorites"] = "Favoritos",

            ["FilterWithAchievements"] = "Com conquistas",

            ["ViewTable"] = "Tabela",

            ["ViewGrid"] = "Grade",

            ["PickRomFolderTitle"] = "Selecionar pasta de jogos Nintendo 64 / 64DD / iQue / Aleck 64",

            ["FolderAddedFmt"] = "Pasta adicionada: {0}",

            ["ColPlatform"] = "PLATAFORMA",

            ["ColGameTitle"] = "TÍTULO DO JOGO",

            ["ColRegion"] = "REGIÃO",

            ["ColCode"] = "CÓDIGO",

            ["ColSize"] = "TAMANHO",

            ["ColPlays"] = "EXECUÇÕES",

            ["ColLastPlayed"] = "ÚLTIMA VEZ",

            ["InspectorTitle"] = "INSPETOR DE CARTUCHO",

            ["InspectorSelectGame"] = "Selecione um jogo",

            ["InspectorQuickSlots"] = "ESPAÇOS RÁPIDOS (1..4)",

            ["InspectorSystemProfile"] = "PERFIL DO SISTEMA",

            ["InspectorActiveCore"] = "Núcleo ativo:",

            ["InspectorSkin"] = "Skin 3D:",

            ["InspectorOverlay"] = "Sobreposição:",

            ["InspectorBtnProps"] = "Propriedades",

            ["InspectorBtnCheats"] = "Trapaças",

            ["InspectorBtnSaves"] = "Gravações",

            ["InspectorSelectInList"] = "Selecione um jogo na lista",

            ["SlotEmptyWord"] = "Vazio",

            ["SlotNumberFmt"] = "Espaço {0}",

            ["SlotEmptyLabel"] = "Espaço vazio",

            ["CmdSearchHint"] = "Digite um comando ou nome do jogo...",

            ["CmdEscHint"] = "ESC para fechar",

            ["CmdLaunchTitle"] = "Iniciar jogo selecionado",

            ["CmdLaunchSub"] = "Iniciar a ROM Nintendo 64 / 64DD / iQue / Aleck 64 ativa imediatamente",

            ["CmdSkinsTitle"] = "Skins 3D e sobreposições",

            ["CmdSkinsSub"] = "70 skins 3D unicas e botoes para todas as 7 plataformas N64",

            ["CmdSettingsTitle"] = "Abrir configurações",

            ["CmdSettingsSub"] = "Núcleo unificado STORM N64, filtros de vídeo, áudio e entrada",

            ["CmdRescanTitle"] = "Reescanear pastas de jogos",

            ["CmdRescanSub"] = "Procurar arquivos .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z",

            ["CmdCheckUpdatesTitle"] = "Verificar atualizações",

            ["CmdCheckUpdatesSub"] = "Verificação dupla no GitHub e STORM GAMES WORLD",

            ["CoverAutoLoading"] = "Carregando capa de Libretro Thumbnails...",

            ["CoverAutoDisabled"] = "Download automático desativado. Clique em «Baixar capa».",

            ["CoverDownloadBtn"] = "Baixar capa",

            ["CoverRefreshBtn"] = "Atualizar capa",

            ["CoverSearching"] = "Buscando capa...",

            ["CoverNotFoundLibretro"] = "Capa não encontrada em Libretro Thumbnails.",

            ["DropImportTitle"] = "SOLTE OS ARQUIVOS PARA INICIAR E IMPORTAR",

            ["DropImportSub"] = "Suporta .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z e pastas",

            ["RomDetailsTabInfo"] = "Info do cartucho",

            ["RomDetailsTabSaves"] = "Gravações (10 espaços)",

            ["RomFieldTitle"] = "Título do jogo:",

            ["RomFieldFile"] = "Arquivo:",

            ["RomFieldExtension"] = "Extensão:",

            ["RomFieldPlatform"] = "Plataforma:",

            ["RomFieldHeader"] = "Cabeçalho ROM:",

            ["RomFieldCode"] = "Código do jogo:",

            ["RomFieldRegion"] = "Região:",

            ["RomFieldSize"] = "Tamanho:",

            ["RomFieldRaHash"] = "Hash RetroAchievements:",

            ["RomFieldSavSave"] = "Gravação do cartucho (.sav):",

            ["RomFieldSavSize"] = "Tamanho .sav:",

            ["RomSavNotCreated"] = "Ainda não criado",

            ["CheatsHardcoreLocked"] = "Modo Hardcore RetroAchievements ativo: trapaças bloqueadas.",

            ["CheatsNoneAdded"] = "Nenhuma trapaça adicionada.",

            ["CheatNamePlaceholder"] = "Nome da trapaça",

            ["CheatCodePlaceholder"] = "Código (GameShark, ActionReplay ou GameGenie)",

            ["BtnAddCheatCode"] = "Adicionar código",
            ["BtnAddToCheatCode"] = "Adicionar ao código",
            ["FilterAllPlatforms"] = "Todas as plataformas",

            ["BootInitCore"] = "Inicializando núcleo e skin 3D...",

            ["BootCoreSkipHintFmt"] = "Núcleo: {0} | 60 Hz | Clique para pular",

            ["SkinNoneUpper"] = "SEM SKIN",

            ["SkinNoneLabel"] = "Sem skin",

            ["HudSkinBtn"] = "Skin 3D",

            ["HudOverlayBtn"] = "Botões na tela",

            ["HudRewindBtn"] = "Retroceder",

            ["HudFastForwardFmt"] = "Avanço rápido ({0:0.#}x)",

            ["HudFullscreenBtn"] = "Tela cheia (F11)",

            ["HudSaveStateBtn"] = "Salvar (F5)",

            ["HudLoadStateBtn"] = "Carregar (F8)",

            ["HudScreenshotBtn"] = "Captura de tela (F12)",

            ["HudPauseBtn"] = "Pausa (Esc)",

            ["HudExitBtn"] = "Sair",

            ["HudRumbleSuffix"] = " | Vibração",

            ["HudRewindDone"] = "Retrocesso concluído",

            ["HudScreenshotSavedFmt"] = "Captura salva: {0}",

            ["HudScreenshotErrFmt"] = "Erro na captura: {0}",

            ["PauseEscResume"] = "ESC - Continuar",

            ["PauseBtnResume"] = "Continuar",

            ["PauseBtnRewind"] = "Retroceder",

            ["PauseBtnReset"] = "Reiniciar",

            ["PauseBtnExitLib"] = "Sair para a biblioteca",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS HARDCORE",

            ["PauseSaveBtn"] = "Salvar",

            ["PauseLoadBtn"] = "Carregar",

            ["PauseActivePlatFmt"] = "Plataforma ativa: {0}",

            ["PausePatchesTitle"] = "Patches ROM",

            ["PauseApplyPatchBtn"] = "Aplicar patch IPS/UPS/BPS...",

            ["PausePickPatchTitle"] = "Selecione o arquivo de patch (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "Gerenciador de trapaças",

            ["RamTapNewSearch"] = "Clique em 'Nova busca' para capturar a RAM",

            ["RamBtnNewSearch"] = "Nova busca",

            ["RamRegionLabel"] = "Região de memória:",

            ["RamSizeLabel"] = "Tamanho do valor:",

            ["Ram8Bit"] = "8 bits (1 byte)",

            ["Ram16Bit"] = "16 bits (2 bytes)",

            ["Ram32Bit"] = "32 bits (4 bytes)",

            ["RamSearchValueHint"] = "Valor de busca",

            ["RamWriteValueHint"] = "Valor a gravar",

            ["RamSnapshotFmt"] = "Captura criada: {0} endereços",

            ["RamEq"] = "Igual",

            ["RamGt"] = "Maior",

            ["RamLt"] = "Menor",

            ["RamInc"] = "Aumentou",

            ["RamDec"] = "Diminuiu",

            ["RamHitRowFmt"] = "{0}  |  Atual: {1} (0x{2:X})",

            ["RamBtnWrite"] = "Gravar",

            ["RamWroteFmt"] = "Gravado {0} em {1}",

            ["RamMatchesFmt"] = "Correspondências: {0}",

            ["CoreConsoleReset"] = "Console reiniciado",

            ["CoreSlowdownHardcoreBlocked"] = "Câmera lenta desativada no modo Hardcore",

            ["CoreStepHardcoreBlocked"] = "Avanço quadro a quadro desativado em Hardcore",

            ["CorePatchHardcoreBlocked"] = "Aplicar patches em jogo desativado no modo Hardcore",

            ["CorePatchAppliedFmt"] = "Patch aplicado: {0}",

            ["CoreStateSavedFmt"] = "Estado salvo no espaço {0}",

            ["CoreStateLoadedFmt"] = "Estado carregado do espaço {0}",

            ["CoreLoadHardcoreBlocked"] = "Carregamento de estados desativado em Hardcore",

            ["CoreRewindHardcoreBlocked"] = "Retrocesso desativado em Hardcore",

            ["CoreLinkTimeoutFmt"] = "Tempo esgotado: {0}:{1}",

            ["CoreLinkActiveFmt"] = "Link ativo: {0}",

            ["CoreLinkErrorFmt"] = "Erro de link ({0}): {1}",

            ["CoreLinkDisconnected"] = "Link desconectado",

            ["CoreRamHardcoreBlocked"] = "Busca na RAM desativada em Hardcore",

            ["CoreWriteRamHardcoreBlocked"] = "Gravação na memória desativada em Hardcore",

            ["CoreHardcoreActivated"] = "Hardcore ativado: console reiniciado, trapaças e carga desativados",

            ["CoreSwitchedCasual"] = "Alternado para modo Casual (sem reinício)",

            ["CoreAchFallbackFmt"] = "Conquista #{0}",

            ["CoreChallengeFallbackFmt"] = "Desafio #{0}",

            ["CoreLbFallbackFmt"] = "Classificação #{0}",

            ["CheatDefaultName"] = "Trapaça",

            ["GpuBackendAuto"] = "Auto (Vulkan -> OpenGL/ANGLE -> Software, mín. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "Skia CPU por software (mín. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (mín. OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements: entre em Configurações -> RetroAchievements",

            ["RaUiConnecting"] = "Conectando a retroachievements.org...",

            ["RaUiRefreshFailed"] = "Falha ao atualizar perfil",

            ["RaUiTestingServer"] = "Testando servidor RetroAchievements...",

            ["RaUiSyncingQueue"] = "Sincronizando fila offline...",

            ["RaUiSyncedQueueFmt"] = "Sincronizado: {0} | Pendente: {1}",

            ["RaUiLibraryGamesHeader"] = "JOGOS DA BIBLIOTECA - CLIQUE PARA VER CONQUISTAS E PLACARES",

            ["RaUiNoGames"] = "Nenhum jogo na biblioteca ainda.",

            ["RaUiPendingHash"] = "Hash pendente",

            ["RaUiInspectBtn"] = "Ver ->",

            ["RaUiConnectedFmt"] = "Conectado: {0}",

            ["RaUiNotConnected"] = "Não conectado (Configurações -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "Hardcore: {0} pts  |  Casual: {1} pts  |  Posição: #{2}  |  Fila: {3}",

            ["RaUiPointsZero"] = "Pontos: 0 pts",

            ["RaUiModeHardcoreLong"] = "Modo: Hardcore (carga de estado, retrocesso, trapaças, RAM e overclock desativados)",

            ["RaUiModeCasualLong"] = "Modo: Casual (padrão)",

            ["RaUiSignInFirst"] = "Entre no RetroAchievements primeiro nas Configurações.",

            ["RaUiLoadingForGameFmt"] = "Carregando conquistas de {0}...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4} pts) | {5} placares",

            ["RaUiNoSetHashFmt"] = "Nenhum conjunto oficial encontrado para {0} (hash {1}).",

            ["RaUiSelectedHeader"] = "CONQUISTAS E PLACARES DO JOGO SELECIONADO",

            ["RaUiSelectAnyHint"] = "Selecione ou inicie um jogo para ver conquistas Hardcore/Casual e placares.",

            ["RaUiNoLeaderboards"] = "Nenhum placar disponível para este jogo.",

            ["RaUiMissableTag"] = " [PERDÍVEL]",

            ["RaUiChallengeTag"] = " [DESAFIO ATIVO]",

            ["RaBadgeLocked"] = "BLOQUEADO",

            ["RaBadgeHardcore"] = "HARDCORE",

            ["RaBadgeCasual"] = "CASUAL",

            ["RaBannerHardcore"] = "RetroAchievements - Hardcore",

            ["RaBannerCasual"] = "RetroAchievements - Casual",

            ["RaTrophyUnlockedFmt"] = "TROFÉU DESBLOQUEADO [{0}] (+{1} pts)",

            ["RaChallengeManyFmt"] = "Desafio ativo ({0}): {1}",

            ["RaChallengeSingleFmt"] = "Desafio ativo: {0}",

            ["RaLbBannerFmt"] = "Placar: {0}",

            ["RaLbSubmittedFmt"] = "Pontuação enviada: {0} ({1})",

            ["RaLbCanceledFmt"] = "Placar cancelado: {0}",

            ["RaSvcLoggedOut"] = "Desconectado do RetroAchievements.",

            ["RaSvcCredsReq"] = "Informe usuário e senha do RetroAchievements.",

            ["RaSvcConnectedFmt"] = "Conectado: {0} | Hardcore: {1} pts | Casual: {2} pts",

            ["RaSvcLoginError"] = "Erro de login",

            ["RaSvcInvalidCreds"] = "Credenciais inválidas",

            ["RaSvcNetErrFmt"] = "Erro de rede RA: {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} ms) - {1} | Hardcore: {2} | Casual: {3}",

            ["RaSvcTokenRejectedFmt"] = "Token rejeitado ({0} ms)",

            ["RaSvcReachableFmt"] = "Servidor acessível ({0} ms) - Entre para registrar conquistas",

            ["RaSvcErrFmt"] = "Erro: {0}",

            ["RaSvcProfileUpdatedFmt"] = "Perfil atualizado: {0} ({1} pts)",

            ["RaSvcGameFallbackFmt"] = "Jogo #{0}",

            ["RaSvcInsufficientData"] = "Dados insuficientes para a sessão RetroAchievements.",

            ["RaSvcHashNotFoundFmt"] = "Jogo com hash {0} não encontrado no RetroAchievements.",

            ["RaSvcRecognizedFmt"] = "Jogo reconhecido ({0}), aguardando servidor RA.",

            ["RaSvcCheckErrFmt"] = "Erro ao verificar jogo RA: {0}",

            ["SgwMissingDownloadUrl"] = "URL de download ausente",

            ["SgwHtmlInsteadOfRom"] = "O servidor retornou HTML em vez de ROM",

            ["SgwExtractingArchive"] = "Extraindo arquivo...",

            ["SgwArchiveNoValidRom"] = "O arquivo nao contem uma ROM N64 / 64DD / iQue / Aleck 64 valida",

            ["SgwStagedVerifyFailed"] = "Falha na verificação da ROM baixada",

            ["SgwUnsafeDestName"] = "Nome de arquivo de destino inseguro",

            ["SgwMigratingSaves"] = "Migrando gravações...",

            ["SgwFinalVerifyFailed"] = "Falha na verificação final da ROM",

            ["SgwInspectFailed"] = "Falha ao inspecionar ROM baixada",

            ["SgwUnexpectedRespFmt"] = "Tipo de resposta inesperado: {0}",

            ["SgwDownloadingShort"] = "Baixando...",

            ["StudioTitle"] = "ESTÚDIO DE SKINS 3D E SOBREPOSIÇÕES POR SISTEMA",

            ["StudioSubtitle"] = "Configure skin 3D, overlay, botoes e shader para todas as 7 plataformas N64.",

            ["StudioPickSkinFmt"] = "SELEÇÃO DE SKIN 3D PARA {0}",

            ["StudioSkinDimmingLong"] = "Escurecimento noturno da skin 3D",

            ["StudioOverlayProfileFmt"] = "PERFIL INDEPENDENTE DE BOTÕES PARA {0}",

            ["StudioOverlayLayoutLabel"] = "Layout da sobreposição:",

            ["StudioBtnStyleLabel"] = "Estilo dos botões:",

            ["StudioOverlayOpacityLabel"] = "Opacidade:",

            ["StudioOverlayScaleLabel"] = "Escala dos botões:",

            ["StudioShowButtonsChk"] = "Mostrar painel de botões interativos",

            ["StudioShowShouldersChk"] = "Mostrar botoes da plataforma (64DD / Mic / Ficha)",

            ["StudioSeparateABChk"] = "Botões A e B separados",

            ["StudioAbSpacingLabel"] = "Espaçamento A / B (%):",

            ["StudioOverlayPreviewHdr"] = "PRÉ-VISUALIZAÇÃO",

            ["StudioScreenShaderHdrFmt"] = "TAMANHO, POSIÇÃO E SHADER RETROARCH PARA {0}",

            ["StudioPresetInsideSkin"] = "Dentro da skin 3D",

            ["StudioPresetMaxAspect"] = "Máximo (Proporção)",

            ["StudioPresetFullscreen"] = "Tela cheia (100%)",

            ["StudioPresetPixelPerfect"] = "Pixel a pixel",

            ["StudioAutoHideSkinFs"] = "Ocultar skin 3D em tela cheia",

            ["StudioCustomRectChk"] = "Ativar tamanho e posição personalizados",

            ["StudioScreenW"] = "Largura da tela (%):",

            ["StudioScreenH"] = "Altura da tela (%):",

            ["StudioScreenPosX"] = "Posição X (centro %):",

            ["StudioScreenPosY"] = "Posição Y (centro %):",

            ["StudioScreenRotLabel"] = "Rotação da tela:",

            ["StudioDeg0"] = "0 graus",

            ["StudioDeg90"] = "90 graus",

            ["StudioDeg180"] = "180 graus",

            ["StudioDeg270"] = "270 graus",

            ["StudioShaderOffBuiltin"] = "Desativado (Integrado)",

            ["StudioShaderLabel"] = "Shader RetroArch (.slangp):",

            ["StudioResetGeoBtn"] = "Redefinir geometria",

            ["SetSearchNotFoundFmt"] = "Nenhum resultado para '{0}'.",

            ["SetCpuCoresInfoFmt"] = "Núcleos CPU: {0} | SO 64 bits: {1} | Recomendado: {2}",

            ["SetHwAuto"] = "Detecção automática",

            ["SetSkipBios"] = "Pular intro da BIOS ao iniciar",

            ["SetRewindBlocked"] = "Ativar retrocesso (bloqueado em Hardcore)",

            ["SetRewindEnable"] = "Rebobinar",

            ["SetRunAheadLabel"] = "Quadros Run-Ahead:",

            ["SetRewindBufLabel"] = "Buffer de retrocesso:",

            ["SetFastForwardLabel"] = "Velocidade de avanço rápido:",
            ["SetRewindSpeedLabel"] = "Velocidade de retrocesso:",
            ["GamepadP1Label"] = "Jogador 1",
            ["GamepadP2Label"] = "Jogador 2",
            ["GamepadSwapPlayers"] = "Trocar Jogador 1 / Jogador 2",
            ["GamepadConnectedFmt"] = "Conectado (Controle #{0})",
            ["GamepadDisconnected"] = "Desconectado",

            ["SetSecBiosFiles"] = "Arquivos BIOS 64DD (opcional)",

            ["SetSecVidScale"] = "Escala interna (1x..4x), upscaling e desempenho",

            ["SetVidInternalScale"] = "Resolução interna:",

            ["SetScale1xLong"] = "1x Nativo (320x240)",

            ["SetScale1xShort"] = "1x Nativo",

            ["SetUpscalerNearestDesc"] = "Nearest (Pixels nítidos)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (Suavização diagonal)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (Pixel-art clássico)",

            ["SetUpscalerMmpxDesc"] = "MMPX Sharp (Bordas nítidas)",

            ["SetUpscalerLcdDesc"] = "LCD Subpixel HD (Grade HD)",

            ["SetUpscalerCrtDesc"] = "CRT Scanlines HD (Linhas CRT HD)",

            ["SetCpuOverclockHardcore"] = "Overclock CPU (Hardcore 100%):",

            ["SetCpuOverclockLabel"] = "Frequência da CPU (Overclock):",

            ["SetFrameSkipLabel"] = "Pulo de quadros:",

            ["SetFrameSkip0"] = "Desativado (0)",

            ["SetFrameSkip1"] = "1 quadro",

            ["SetFrameSkip2"] = "2 quadros",

            ["SetFrameSkip3"] = "3 quadros",

            ["SetFrameSkip4"] = "4 quadros",

            ["SetSecVidColor"] = "Correcao de cor, paletas N64 e overscan",

            ["SetColorModesLabel"] = "Modo de correcao de cor:",

            ["SetColorOff"] = "Desativada (RGB bruto)",

            ["SetColorCurves"] = "Curvas precisas (Correct Curves)",

            ["SetColorModBal"] = "Equilibrado moderno (Balanced)",

            ["SetColorModBoost"] = "Impulso moderno (Modern Boost)",

            ["SetColorReduce"] = "Contraste reduzido",

            ["SetColorLow"] = "Baixo contraste",

            ["SetColorModAcc"] = "Preciso moderno (Modern Accurate)",

            ["SetVideoFilterLabel"] = "Filtro:",

            ["SetAspectModeLabel"] = "Escala de proporção da tela:",

            ["SetAspectKeep"] = "Manter proporção",

            ["SetAspectInt"] = "Inteiro (Pixel a pixel)",

            ["SetAspectStretch"] = "Esticar na tela",

            ["SetGhostingCheck"] = "Rastro da matriz LCD:",

            ["SetBoot3dCheck"] = "Mostrar abertura 3D ao iniciar (STORM)",

            ["SetDownloadingCovers"] = "Baixando capas ausentes...",

            ["SetCoverCacheClearedFmt"] = "Cache de capas limpo ({0} arquivos)",

            ["MpUiStatusFmt"] = "Status: {0}",

            ["MpUiActiveLineFmt"] = "Modo: {0} | Jogadores: {1} | Porta: {2} | Ping: {3} ms",

            ["MpUiBannerDesc"] = "Configura Four Score 4 jogadores, pistola Rumble Pak Porta 2, auto-insercao 64DD e fichas.",

            ["MpUiLinkModeLabel"] = "Modo de link:",

            ["MpUiRoomNameLabel"] = "Nome da sala:",

            ["MpUiPortLabel"] = "Porta (Dados / TCP):",

            ["MpUiConnectingFmt"] = "Conectando: {0}...",

            ["MpUiStartedFmt"] = "Link iniciado: {0}",

            ["MpUiStartHint"] = "Inicie um jogo primeiro ou verifique IP/porta",

            ["MpUiScanningLan"] = "Procurando na rede local (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "{0} sala(s) LAN encontrada(s)",

            ["MpUiNoRooms"] = "Nenhuma sala LAN ativa encontrada",

            ["MpUiJoinArrow"] = "Entrar ->",

            ["AudSecDsp"] = "Áudio 48000 Hz, filtro passa-alta e mixer 6 canais",

            ["AudHpLabel"] = "Filtro passa-alta:",

            ["AudHpOff"] = "Desativado",

            ["AudHpAcc"] = "Preciso (Accurate)",

            ["AudHpDc"] = "Remover componente DC",

            ["AudInterpLabel"] = "Interpolação de áudio:",

            ["AudInterpNear"] = "Mais próximo (Nearest)",

            ["AudInterpLin"] = "Linear",

            ["AudInterpHerm"] = "Cúbica Hermite (Alta qualidade)",

            ["AudDrcLabel"] = "Controle dinâmico de taxa (DRC)",

            ["AudMuteLabel"] = "Sem áudio (Mudo)",

            ["AudMasterVolLabel"] = "Volume principal:",

            ["AudCh1"] = "Canal 1: Fluxo AI principal (PCM E/D)",

            ["AudCh2"] = "Canal 2: Síntese RSP",

            ["AudCh3"] = "Canal 3: Música e efeitos",

            ["AudCh4"] = "Canal 4: Ambiente e dinâmica",

            ["AudCh5"] = "Canal 5: Buffer de amostras DMA",

            ["AudCh6"] = "Canal 6: Reverberação e subgraves",

            ["AudUiSoundsLabel"] = "Sons táteis da interface STORM",
            ["AudStereoPanoramaTitle"] = "Panorama estereo",
            ["AudStereoPanoramaOff"] = "Desligado",
            ["AudStereoPanoramaLevelFmt"] = "Nivel {0} / 12",
            ["TvCalTitle"] = "Calibracao de TV",
            ["TvCalDesc"] = "Chuvisco branco analogico CRT e padroes classicos de TV",
            ["TvCalOpenBtn"] = "Abrir tela de calibracao",
            ["TvCalBgToggle"] = "Ativar como fundo do emulador",
            ["TvCalHudHint"] = "Esquerda/Direita - padrao | Enter/Espaco - HUD | Esc - sair",
            ["TvModeOff"] = "Desligado",
            ["TvModeWhiteSnow"] = "Chuvisco branco",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "Barras EBU",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "Padrão de teste RCA",

            ["SetSecSkins"] = "Skins 3D e sobreposições por sistema",

            ["SetSkinDimLabel"] = "Escurecimento noturno da skin 3D",

            ["SetOpenStudioBtn"] = "Abrir estúdio de skins 3D com prévia",

            ["SetSecKeyboard"] = "Mapeamento de teclado (clique para alterar)",

            ["KeyUpLabel"] = "Direcional: Cima",

            ["KeyDownLabel"] = "Direcional: Baixo",

            ["KeyLeftLabel"] = "Direcional: Esquerda",

            ["KeyRightLabel"] = "Direcional: Direita",

            ["KeyALabel"] = "Botão A",

            ["KeyBLabel"] = "Botão B",

            ["KeyStartLabel"] = "Botão Start",

            ["KeySelectLabel"] = "Botão Select",

            ["KeyFfLabel"] = "Avanço rápido",

            ["KeyRewindLabel"] = "Retrocesso",

            ["SetPressKeyWait"] = "Pressione uma tecla...",

            ["SetSecXinput"] = "Controle XInput e sensores do cartucho",

            ["SetXinputStatusLabel"] = "Status XInput:",

            ["SetXinputActive"] = "Driver XInput ativo (conecte controle Xbox / compatível)",

            ["SetXinputUnavail"] = "XInput indisponível",

            ["SetXinputRumble"] = "Enviar vibração do cartucho ao controle XInput",

            ["SetRtcSync"] = "Usar relógio do PC para o RTC",

            ["SetTiltXLabel"] = "Sensor de inclinação Tilt X:",

            ["SetGyroZLabel"] = "Eixo Gyro Z:",

            ["SetSecRaAccount"] = "Conta RetroAchievements (Status e Pontos)",

            ["SetRaNotLinked"] = "Conta RetroAchievements não conectada",

            ["SetRaRankWord"] = "Posição:",

            ["SetRaLoginDesc"] = "Informe usuário e senha RetroAchievements para sincronizar conquistas",

            ["SetRaUserLabel"] = "Usuário:",

            ["SetRaPassLabel"] = "Senha (não salva):",

            ["SetRaPassHint"] = "Digite a senha do RetroAchievements",

            ["SetRaBtnSignIn"] = "Entrar no RetroAchievements",

            ["SetRaAuthorizing"] = "Autenticando em retroachievements.org...",

            ["SetRaBtnSignOut"] = "Sair da conta",

            ["SetRaHardcoreLong"] = "Modo Hardcore (desativa carga de estados, retrocesso, trapaças, RAM e overclock)",

            ["SetRaConfirmTitleMsg"] = "Mudar para Hardcore durante o jogo reiniciará o console e desativará trapaças, carga, retrocesso, RAM e overclock.",

            ["SetBtnConfirmRestart"] = "Confirmar e reiniciar",

            ["SetRaRichPres"] = "Status Rich Presence (sempre ativo em Hardcore)",

            ["SetRaEnableChk"] = "Ativar RetroAchievements",

            ["SetRaEncoreChk"] = "Modo Encore (reativar conquistas desbloqueadas)",

            ["SetRaUnofficialChk"] = "Conquistas não oficiais",

            ["SetRaNotifPopupsChk"] = "Notificações no jogo",

            ["SetRaLbEvalChk"] = "Avaliação de placares (sempre ativa em Hardcore)",

            ["SetRaLbPopupsChk"] = "Mostrar notificações de placar",

            ["SetRaChallengeIndChk"] = "Indicadores de progresso e desafios",

            ["SetSecThemes9"] = "Tema",

            ["SetSecAccents13"] = "Cor de destaque",

            ["SetAccentByTheme"] = "Padrão do tema",

            ["SetSecFonts10"] = "Fontes da interface (10 opções)",

            ["SetSecLangUpdater"] = "Idioma e atualização auto (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "Idioma do aplicativo:",

            ["SetAutoCheckUpdatesChk"] = "Verificar atualizações",

            ["SetBtnCheckUpdatesNow"] = "Verificar atualizações agora",

            ["SetSecAboutOpenSource"] = "Sobre e créditos",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - Software 100% gratuito de código aberto (MPL-2.0): sem anúncios, assinaturas ou telemetria.",

            ["SetGithubSourceBtn"] = "Código-fonte no GitHub",

            ["AboutCreditsBody"] = "Núcleo e plugins: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\nGráficos e tecnologia: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "Galeria de shaders e filtros",

            ["ShaderCatAll"] = "Todos",

            ["ShaderCatBuiltin"] = "Integrados",

            ["ShaderCatFeatured"] = "Destaques",

            ["ShaderCatHandheld"] = "Matriz (LCD)",

            ["ShaderCatCrt"] = "CRT",

            ["ShaderCatPixel"] = "Pixel Art",

            ["ShaderCatUpscale"] = "Upscaling",

            ["ShaderCatAnalog"] = "Analógicos",

            ["ShaderCatCustom"] = "Personalizados",

            ["ShaderPreviewOriginal"] = "Original",

            ["ShaderPreviewAfter"] = "Prévia",

            ["ShaderPreviewSplit"] = "Dividido",

            ["ShaderPreviewModeAfter"] = "Depois",

            ["ShaderPreviewModeBefore"] = "Antes",

            ["ShaderSearchHint"] = "Buscar shaders...",

            ["ShaderGalleryEmpty"] = "Nenhum shader encontrado",

            ["BtnApply"] = "Aplicar",

            ["UpdateModalMoveToBackground"] = "Em segundo plano",

            ["StatsExportJson"] = "Exportar JSON",

            ["StatsExportCsv"] = "Exportar CSV",

            ["StatsExportedFmt"] = "Estatísticas exportadas: {0}",

            ["AboutCreditsTitle"] = "Créditos e componentes de código aberto",

            ["AudMuteFfLabel"] = "Silenciar no avanço rápido",

            ["CheatValidationEmpty"] = "Informe o nome e o código da trapaça.",

            ["CmdCycleThemeSub"] = "Alternar para o próximo dos 9 temas (STORM)",

            ["CmdCycleThemeTitle"] = "Alternar tema",

            ["CommonDisabled"] = "Desativado",

            ["CommonEnabled"] = "Ativado",

            ["DropImportSubAll"] = "Suporta .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z e pastas",

            ["HudAudioMuted"] = "Áudio silenciado",

            ["HudAudioUnmuted"] = "Áudio ativado",

            ["HudExitFullscreenBanner"] = "Sair da tela cheia (F11)",

            ["HudFpsOverlayOff"] = "Sobreposição de FPS oculta",

            ["HudFpsOverlayOn"] = "Sobreposição de FPS visível",

            ["HudShakeBtn"] = "Agitar",

            ["HudSlotSelectedFmt"] = "Slot de salvamento {0} selecionado",

            ["HudVolumeFmt"] = "Volume: {0}%",

            ["KeyPowerLabel"] = "Botao Power",

            ["SetSkinEnable3d"] = "Exibir carcaça 3D do console (desativada por padrão)",

            ["StudioShowTurboChk"] = "Exibir botões Turbo na tela (TA / TB)",

            ["KeyTurboALabel"] = "Turbo A (disparo contínuo)",

            ["KeyTurboBLabel"] = "Turbo B (disparo contínuo)",

            ["SetTurboRateLabel"] = "Taxa do Turbo:",
            ["SetAnalogDeadzoneLabel"] = "Zona morta dos analogicos:",

            ["SetXinputXyTurbo"] = "Usar botões X / Y do controle como Turbo A / Turbo B",

            ["SetRightStickSection"] = "Mapeamento do analógico direito",

            ["SetRsLeft"] = "Analógico direito Esquerda:",

            ["SetRsRight"] = "Analógico direito Direita:",

            ["SetRsUp"] = "Analógico direito Cima:",

            ["SetRsDown"] = "Analógico direito Baixo:",

            ["RsActNone"] = "Desativado",

            ["BezelSectionTitle"] = "Molduras Bezel e Arte Lateral (Auto)",

            ["BezelThemeLabel"] = "Estilo do bezel:",

            ["StudioPickBezelFmt"] = "Bezel {0} (Adaptação automática)",

            ["BezelImportPngBtn"] = "Importar Bezel PNG...",

            ["BezelDimmingSlider"] = "Brilho do bezel:",

            ["BezelStyleNone"] = "Nenhum",

            ["BezelStyleHardwareArt"] = "Arte Hardware",

            ["BezelStyleCartridge"] = "Cartucho Retro",

            ["BezelStyleSuperBorder"] = "Borda Estúdio",

            ["BezelStyleCyberArcade"] = "Cyber Arcade",

            ["BezelStyleMuseumDark"] = "Metal Escuro",

            ["BezelStyleRetroMagazine"] = "Retrô 90s",

            ["BezelStyleCustom"] = "PNG Personalizado",

            ["StudioImportShaderBtn"] = "Importar Shader (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "Paleta de comandos (Ctrl+K)",

            ["MenuTools"] = "Ferramentas",

            ["RomDetailsRaAccountRow"] = "Conta:",

            ["RomDetailsRaLoadBtn"] = "Carregar conquistas",

            ["RomDetailsRaModeRow"] = "Modo:",

            ["RomDetailsRaNoSessionHint"] = "Clique em \"Carregar conquistas\" para ver a lista de conquistas e o progresso deste jogo.",

            ["RomDetailsRaOpenHubBtn"] = "Abrir central de conquistas",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} conquistas ({2}/{3} pontos)",

            ["RomDetailsTabAchievements"] = "Conquistas",

            ["SetCloseToTrayChk"] = "Minimizar para a bandeja do sistema ao fechar a janela",

            ["SetResetKeysDefaultBtn"] = "Redefinir teclas para o padrão",

            ["SetShowFpsOverlayChk"] = "Mostrar sobreposição de FPS e tempo de quadro (F3)",

            ["StatusAudioMuted"] = "Sem áudio",

            ["StatusGpuAuto"] = "GPU: Auto",

            ["StatusGpuDeviceLabel"] = "Dispositivo gráfico",

            ["ThemeSubCyberpunk"] = "Night City neon: amarelo e rosa choque",

            ["ThemeSubDark"] = "Ardósia cyber e ciano",

            ["ThemeSubDay"] = "Claro de alto contraste e azul oceano",

            ["ThemeSubElemental"] = "Esmeralda matrix e floresta cyber",

            ["ThemeSubFantasy"] = "Ouro real e azul meia-noite",

            ["ThemeSubMidnight"] = "Ametista escura e violeta neon",

            ["ThemeSubNight"] = "Preto puro OLED e ciano elétrico",

            ["ThemeSubStorm"] = "Plasma aurora e magenta elétrico",

            ["ThemeSubWh40k"] = "Ouro gótico imperial e titânio escuro",

            ["UpdateSourceAsk"] = "Perguntar sempre",

            ["ViewToggleLabel"] = "Visão",

            ["NavNetplay"] = "Perifericos",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "SALAS LAN ENCONTRADAS",

            ["SetUpdateMirrorStatusFmt"] = "Versão atual: {0}. Espelhos: GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "Softcore",

            ["RaMetricHardcore2x"] = "Hardcore (2x pts)",

            ["MpTabSubtitle"] = "4P Controllers, Pistola Rumble Pak, Disco 64DD e Fichas",

            ["SetScale2xLong"] = "2x Nativo (640x480)",

            ["SetScale3xLong"] = "3x Nativo (960x720)",

            ["SetScale4xLong"] = "4x Nativo (1280x960)",

            ["RendererApiInfoFormat"] = "API do dispositivo: Vulkan {0} (mín. 1.1) | OpenGL: {1} (mín. 3.0)",

            ["RendererOpenGlDesc"] = "Máxima compatibilidade com GPUs antigas e drivers (mín. OpenGL 3.0)",

            ["RendererVulkanDesc"] = "Pipeline GPU rápido padrão com fallback automático para OpenGL (mín. Vulkan 1.0)",

            ["OptLiteDesc"] = "Carga mínima: desativa shaders pesados, FSR 3 e geração de quadros",

            ["OptBalancedDesc"] = "Equilíbrio ideal entre 60 FPS, retrocesso (16 MB) e gráficos LCD nítidos",

            ["OptPerformanceDesc"] = "Desempenho máximo com Run-Ahead de 1 quadro e upscaling GPU completo",

            ["OptAccuracyDesc"] = "Interpolação de áudio Hermite e buffer de retrocesso de 24 MB para máxima precisão",

            ["StormCompilerModeBalancedDesc"] = "Execução VR4300/RDP equilibrada com fluidez constante e zero artefatos",

            ["StormCompilerModePerformanceDesc"] = "Pipeline RDP/RSP rápido para taxa de quadros máxima",

            ["StormCompilerModeMaximumDesc"] = "Pipeline STORM COMPILER completo: FastMem + SIMD + linhas delta XOR e otimização",

            ["StormCompilerModeAuto"] = "Auto (Adaptativo)",

            ["StormCompilerModeAutoDesc"] = "Seleciona automaticamente o perfil STORM COMPILER ideal para este PC e jogo",

            ["StormCompilerModeCompatibility"] = "Compatibilidade (Seguro)",

            ["StormCompilerModeCompatibilityDesc"] = "Execução escalar segura sem pular ciclos de espera",

            ["StormCompilerModeUltra"] = "Ultra (STORM COMPILER Max)",

            ["StormCompilerModeUltraDesc"] = "Pipeline máximo STORM COMPILER: FastMem + SIMD SSE2 + otimização XOR",

            ["FilterNearestDesc"] = "Pixels nítidos sem interpolação",

            ["FilterBilinearDesc"] = "Filtragem linear suave",

            ["FilterLcdGridDesc"] = "Matriz de pontos e grade de pixels clássica",

            ["FilterRgbSubpixelDesc"] = "Layout RGB autêntico de subpixels LCD coloridos",

            ["FilterXbrzLiteDesc"] = "Suavização leve de bordas diagonais",

            ["FilterCrtScanlinesDesc"] = "Linhas de varredura CRT retrô",

            ["FilterSharpBilinearDesc"] = "Escala bilinear nítida sem desfoque",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (EASU + RCAS)",

            ["FilterFsr3Desc"] = "AMD FSR 3 acumulação temporal com YCoCg e RCAS",

            ["FsrQuality0Desc"] = "Antialiasing temporal em resolução nativa completa (100%) sem redução",

            ["FsrQuality1Desc"] = "Escala interna 80% (1.25x) - nitidez superior recomendada",

            ["FsrQuality2Desc"] = "Escala interna 67% (1.50x) com alta nitidez e carga GPU equilibrada",

            ["FsrQuality3Desc"] = "Escala interna 59% (1.70x) equilibrando nitidez e fluidez",

            ["FsrQuality4Desc"] = "Escala interna 50% (2.00x) para maior FPS em GPUs intermediárias",

            ["FsrQuality5Desc"] = "Escala interna 33% (3.00x) para FPS máximo em hardware modesto",

            ["Depth3dMode0Desc"] = "Saída 2D padrão sem paralaxe de profundidade",

            ["Depth3dMode1Desc"] = "Separação dinâmica das camadas de profundidade",

            ["Depth3dMode2Desc"] = "Separação 3D estereoscópica vermelho/ciano para óculos 3D",

            ["Depth3dMode3Desc"] = "Par estéreo lado a lado para headsets XR/VR e óculos AR",

            ["SetAspectKeepDesc"] = "Preserva a proporção original do console sem distorção",

            ["SetAspectIntDesc"] = "Escala inteira estrita para pixels perfeitamente nítidos",

            ["SetAspectStretchDesc"] = "Estica a imagem do jogo para preencher toda a tela",

            ["FilterRusTranslations"] = "Traduzidos",

            ["AboutDiagnosticsCopyBtn"] = "Copiar diagnóstico de GPU e sistema",

            ["AboutDiagnosticsCopied"] = "Diagnóstico copiado para a área de transferência",

            ["SetShowTouchTitle"] = "Controles de toque na tela",

            ["SetHideTouchGamepadTitle"] = "Ocultar toque ao conectar um controle",

            ["SetFfModeLabel"] = "Modo de avanco rapido",

            ["FfModeToggle"] = "Alternar (ligar/desligar com um toque)",

            ["FfModeHold"] = "Segurar (acelerar enquanto pressionado)",

            ["KeyOpenMenu"] = "Abrir menu de pausa",

            ["KeyHoldFastForward"] = "Avanco rapido (Segurar)",

            ["KeyToggleTouch"] = "Alternar controles de toque",

            ["KeyLockScreenView"] = "Alternar fixacao da tela",

            ["SetScreenViewLock"] = "Fixar visao da tela",

            ["StatsTabOverview"] = "Visao Geral",

            ["StatsTabAnalytics"] = "Analises",

            ["StatsTabByGame"] = "Por jogo",

            ["StatsSummaryFmt"] = "Jogos: {0} | Jogados: {1} | Favoritos: {2} | Tempo total: {3}h {4}m",

            ["StatsPlatformRowFmt"] = "{0}: {1} jogos ({2} min)",

            ["NavStats"] = "Estatisticas",

            ["FilterRecentPlayed"] = "Recentes",

            ["FilterUnplayed"] = "Nao jogados",

            ["FilterHasSaves"] = "Com saves",

            ["UpdateHideBackground"] = "Em segundo plano",

            ["StatsExportDoneFmt"] = "Estatísticas exportadas: {0}",

            ["StatsTotalGames"] = "Total de jogos",

            ["StatsTotalTime"] = "Última sessão",

            ["StatsTotalLaunches"] = "Execuções",

            ["StatsFavorites"] = "Favoritos",

            ["StatsMostPlayed"] = "Mais jogado",

            ["ShaderPreviewBefore"] = "ANTES",

            ["ShaderApplyBtn"] = "Aplicar shader",

            ["SetBiosFds"] = "BIOS Nintendo 64DD (IPL.n64):",

            ["SetNesPalLabel"] = "Perfil de cor Nintendo 64:",

            ["SetNesRegionLabel"] = "Regiao e frequencia N64:",

            ["RegionAuto"] = "Automatico",

            ["SetRemoveSpriteLimit"] = "Remover limite de 8 sprites por linha (menos tremido)",

            ["SetOverscanCrop"] = "Cortar bordas Overscan",

            ["SetShowTranslateBtnChk"] = "Mostrar botao de traducao na tela (oculto por padrao)",

            ["HudFdsFlipBtn"] = "Virar Disco",

            ["HudFdsFlipDone"] = "Lado do disco 64DD alternado",

            ["HudFdsEjectBtn"] = "Ejetar / Inserir",

            ["HudFdsEjectDone"] = "Leitor 64DD alternado",

            ["HudInsertCoinBtn"] = "Inserir Ficha",

            ["HudInsertCoinDone"] = "Ficha inserida",

            ["HudTranslateBtn"] = "Traduzir",

            ["HudTranslateReady"] = "Traducao de tela pronta",

            ["KeyMicLabel"] = "Microfone (VRU)",

            ["MpFourScoreLabel"] = "Four Score (4 jogadores):",

            ["MpFourScoreAuto"] = "Automático",

            ["MpFourScoreOn"] = "Ativado (4 jogadores)",

            ["MpFourScoreOff"] = "Desativado (2 jogadores)",

            ["MpZapperLabel"] = "Pistola Rumble Pak:",

            ["MpZapperAuto"] = "Auto",

            ["MpZapperPort2"] = "Porta 2 Rumble Pak",

            ["MpZapperOff"] = "Desativado",

            ["MpFdsAutoInsert"] = "Inserir automaticamente lado A 64DD ao iniciar",

            ["MpStatusStandard"] = "Controles padrao (2 jogadores)",

            ["MpStatusFourScore"] = "Four Score ativo (4 jogadores)",

            ["MpStatusZapper"] = "Pistola Rumble Pak ativa (Porta 2)",

            ["SetSkinNesLabel"] = "Skin 3D N64:",

            ["SetSkinFamicomLabel"] = "Skin 3D Nintendo 64DD:",

            ["SetSkinFdsLabel"] = "Skin 3D Nintendo iQue Player:",

            ["SetSkinDendyLabel"] = "Skin 3D Seta Aleck 64:",

            ["SetSkinVsLabel"] = "Skin 3D Seta Aleck 64:",

            ["SetSkinPc10Label"] = "Skin 3D Seta Aleck 64:",

            ["SetSkinNmLabel"] = "Skin 3D N64:",

            ["StormCompilerModeLowLatency"] = "Baixa latencia (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "Latência mínima com run-ahead e sincronização RDP rápida",

            ["Np4HubTitle"] = "Multijogador (4 modos)",

            ["Np4ModeLocal"] = "Local",

            ["Np4ModeLan"] = "Rede LAN",

            ["Np4ModeInternet"] = "Internet (SGW)",

            ["Np4ModeLocalNet"] = "Tunel de Link",

            ["Np4LocalDesc"] = "Jogue em um dispositivo com controles P1/P2+ e perifericos locais.",

            ["Np4LanDesc"] = "Crie ou entre em uma sala na rede Wi-Fi / Ethernet via UDP ou IP:Porta.",

            ["Np4InternetDesc"] = "Crie ou entre com codigo de sala pelo servidor relay SGW.",

            ["Np4LocalNetDesc"] = "Tunele pacotes de link local pela Internet usando um codigo de sala SGW.",

            ["Np4RoomCodeLabel"] = "Codigo da sala",

            ["Np4RoomNameLabel"] = "Nome da sala",

            ["Np4PlayerNameLabel"] = "Nome do jogador",

            ["Np4HostIpLabel"] = "IP do host",

            ["Np4PortLabel"] = "Porta",

            ["Np4BtnStartLocal"] = "Ativar Coop Local",

            ["Np4BtnHostLan"] = "Criar LAN",

            ["Np4BtnJoinLan"] = "Entrar por IP",

            ["Np4BtnScanLan"] = "Buscar LAN",

            ["Np4BtnCreateRoom"] = "Criar Sala",

            ["Np4BtnJoinRoom"] = "Entrar com Codigo",

            ["Np4BtnListRooms"] = "Atualizar Salas",

            ["Np4BtnDisconnect"] = "Desconectar",

            ["Np4StatusIdle"] = "Desconectado",

            ["Np4StatusActiveFmt"] = "Ativo: P{0} ({1}P, {2} ms)",

            ["Np4RoomsEmpty"] = "Nenhuma sala ativa encontrada.",

            ["Np4LanRoomsHeader"] = "Salas LAN encontradas",

            ["Np4SgwRoomsHeader"] = "Salas Internet SGW",

            ["Np4RoomCreatedFmt"] = "Sala criada: {0}",

            ["Np4RoomJoinedFmt"] = "Entrou na sala {0} (P{1})",

            ["Np4ErrorFmt"] = "Erro de relay: {0}",

            ["Np4PacketsFmt"] = "TX {0} / RX {1}",

            ["Np4LocalStarted"] = "Multijogador local ativo",

            ["SetSkinActiveLabel"] = "Skin 3D do console:",

            ["SetN64RegionLabel"] = "Região de vídeo N64:",

            ["SetN64RdpLabel"] = "Modo gráfico STORM CORE:",

            ["SetN64CpuLabel"] = "Modo do núcleo CPU:",

            ["SetN64ExpPak"] = "Memória RDRAM (Expansion Pak):",

            ["SetN64RspLabel"] = "Plugin de áudio RSP:",

            ["SetN64Ram4Mb"] = "4 MB (Padrão)",

            ["SetN64Ram8Mb"] = "8 MB (Expansion Pak)",

            ["SetN64FbEmulation"] = "Emulação de framebuffer",

            ["SetN64CopyColorLabel"] = "Copiar cor para RDRAM:",

            ["SetN64CopyColorOff"] = "Desativado",

            ["SetN64CopyColorSync"] = "Síncrono",

            ["SetN64CopyColorAsync"] = "Assíncrono",

            ["SetN64HwLighting"] = "Iluminação por hardware",

            ["SetN64NativeResLabel"] = "Fator de resolução nativa:",

            ["SetN64NativeResOff"] = "Desativado",

            ["SetN64CountPerOpLabel"] = "CountPerOp:",

            ["LeftHandedMode"] = "Modo canhoto",

            ["SetBios64ddIpl"] = "BIOS IPL 64DD (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "BIOS Aleck 64 (aleck64.zip):",

            ["HudDdFlipBtn"] = "Virar lado do 64DD",

            ["HudDdFlipDone"] = "Lado do disco 64DD alternado",

            ["HudDdEjectBtn"] = "Ejetar / Inserir 64DD",

            ["HudDdEjectDone"] = "Disco 64DD alternado",

            ["SetDreamRegionLabel"] = "Região Dreamcast:",

            ["SetDreamCable"] = "Modo de cabo de vídeo:",

            ["SetDreamWidescreen"] = "Hack widescreen 16:9",

            ["SetDreamPerPixel"] = "Ordenação alfa por pixel",

            ["SetDreamVmuPip"] = "Mostrar overlay LCD do VMU ao vivo",

            ["SetBiosDcDir"] = "Pasta BIOS Dreamcast:",

            ["SetBiosVmu"] = "BIOS VMU (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "Trocar próximo disco",

            ["HudDiscNextDone"] = "Trocado para o proximo disco",

            ["SettingsWindowTitle"] = "Configurações",
            ["SettingsRestoreDefaultsBtn"] = "Padrões",
            ["ActionOk"] = "OK",
            ["RestoreDefaultsConfirmMsg"] = "Configurações padrão restauradas",
            ["ViewModeGrid"] = "Grade",
            ["ViewModeList"] = "Lista",
            ["PlatformAllOption"] = "Todas as plataformas",
            ["SortByTitle"] = "Por título",
            ["SortByRecent"] = "Jogados recentemente",
            ["SortByMostPlayed"] = "Mais jogados",
            ["SortBySize"] = "Por tamanho",
            ["StatusBarCustomize"] = "Barra de status",
            ["StatusBarShowSpeed"] = "Velocidade (%)",
            ["StatusBarShowFps"] = "Quadros (FPS)",
            ["StatusBarShowFrametime"] = "Tempo de quadro (ms)",
            ["StatusBarShowRam"] = "Memória (MB)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} ms",
            ["StatusBarRamFmt"] = "{0} MB",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (Desempenho)",
            ["SetN64RdpAccurate"] = "STORM CORE (Precisão por ciclo)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (Rápido)",
            ["SetN64RspLle"] = "LLE (Precisão por ciclo)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "Interpretador com cache",
            ["SetCpuPureInterp"] = "Interpretador puro",
            ["PakPortFmt"] = "Controller Pak (Porta {0}):",
            ["PakNone"] = "Nenhum",
            ["PakMemPak"] = "Memory Pak",
            ["PakRumble"] = "Porta 2 Rumble Pak",
            ["PakTransfer"] = "Transfer Pak",
            ["SkinN64Charcoal"] = "N64 Cinza carvão",
            ["SkinN64FuntasticGrape"] = "Funtastic Roxo uva",
            ["SkinN64FuntasticIce"] = "Funtastic Azul gelo",
            ["SkinN64FuntasticJungle"] = "Funtastic Verde selva",
            ["SkinN64FuntasticFire"] = "Funtastic Laranja fogo",
            ["SkinN64FuntasticWatermelon"] = "Funtastic Vermelho melancia",
            ["SkinN64FuntasticSmoke"] = "Funtastic Preto fumê",
            ["SkinN64PikachuBlue"] = "Pikachu N64 Azul",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD Unidade grafite",
            ["SkinN64DdRandnetBlue"] = "64DD Azul Randnet",
            ["SkinN64DdDevAmber"] = "64DD Âmbar desenvolvimento",
            ["SkinN64DdFzeroRed"] = "64DD F-Zero Carmesim",
            ["SkinN64DdMarioArtist"] = "64DD Estúdio Mario Artist",
            ["SkinN64DdBrushedTitanium"] = "64DD Titânio escovado",
            ["SkinN64DdGoldEdition"] = "64DD Ouro campeonato",
            ["SkinN64DdTransparentCrystal"] = "64DD Cristal transparente",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue Ardósia clássico",
            ["SkinIqueGlacierWhite"] = "iQue Branco geleira",
            ["SkinIqueJadeEmerald"] = "iQue Esmeralda jade",
            ["SkinIqueCrimsonDragon"] = "iQue Dragão carmesim",
            ["SkinIqueCobaltBlue"] = "iQue Azul cobalto",
            ["SkinIqueCarbonPro"] = "iQue Carbono Pro",
            ["SkinIqueGoldEdition"] = "iQue Edição dourada",
            ["SkinIqueTransparentCrystal"] = "iQue Cristal transparente",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 Vermelho arcade",
            ["SkinAleck64CyberNavy"] = "Aleck 64 Azul marinho cyber",
            ["SkinAleck64NeoSteel"] = "Aleck 64 Aço neo",
            ["SkinAleck64AmberCrt"] = "Aleck 64 CRT âmbar",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 Gabinete esmeralda",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 Preto meia-noite",
            ["SkinAleck64GoldEdition"] = "Aleck 64 Edição ouro",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 Gabinete cristal",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "NUVEM",
            ["BtnDelete"] = "Excluir",
            ["ConfirmDeleteTitle"] = "Excluir jogo do disco?",
            ["ConfirmDeleteMsgFmt"] = "O arquivo \"{1}\" ({0}) será excluído permanentemente do disco. Seus saves permanecerão intactos.",
            ["CtxDeleteGame"] = "Excluir jogo...",
            ["CtxOpenFolder"] = "Abrir pasta do arquivo",
            ["ErrDeleteCloudBlocked"] = "Jogos na nuvem do STORM GAMES WORLD não podem ser excluídos do disco.",
            ["OptSgwDirectPlay"] = "Iniciar jogos diretamente do catálogo STORM GAMES WORLD (sem download manual)",
            ["SgwStreamLaunchingTitle"] = "Carregando jogo do STORM GAMES WORLD...",
            ["ToastGameDeletedFmt"] = "Jogo excluído do disco: {0}",
            ["RemovableDrivesLabel"] = "Unidades removíveis (USB / microSD):",
        },

        ["ja"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "ゲームパッドホットキー (XInput)",
            ["KeySlotPrevLabel"] = "前のスロット",
            ["KeySlotNextLabel"] = "次のスロット",
            ["KeyVolUpLabel"] = "音量を上げる",
            ["KeyVolDownLabel"] = "音量を下げる",
            ["SetPressGamepadWait"] = "ボタン/スティックを入力...",
            ["SetResetGamepadHotkeysBtn"] = "ゲームパッド設定をリセット",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Nintendo 64 / Nintendo 64DD / Nintendo iQue Player / Seta Aleck 64 エミュレータ",

            ["MenuFile"] = "ファイル",

            ["MenuEmulation"] = "エミュレーション",

            ["MenuSkins"] = "スキンとオーバーレイ",

            ["MenuSettings"] = "設定",

            ["MenuHelp"] = "ヘルプ",

            ["MenuOpenRom"] = "ゲームROMを開く...",

            ["MenuScanFolder"] = "ゲームフォルダを追加...",

            ["MenuRescanLibrary"] = "ライブラリを再スキャン",

            ["MenuExit"] = "終了",

            ["MenuResume"] = "再開",

            ["MenuPause"] = "一時停止",

            ["MenuReset"] = "コンソールをリセット",

            ["MenuQuickSave"] = "クイックセーブ",

            ["MenuQuickLoad"] = "クイックロード",

            ["MenuCheckUpdates"] = "アップデートを確認...",

            ["MenuAbout"] = "STORM N64 について",

            ["LaunchGame"] = "ゲームを起動",

            ["ActionClose"] = "閉じる",

            ["ActionCancel"] = "キャンセル",

            ["TrayReady"] = "準備完了",

            ["TrayOpenWindow"] = "メインウィンドウを開く",

            ["TrayContinue"] = "ゲームを再開",

            ["TrayPause"] = "エミュレーションを一時停止",

            ["TraySettings"] = "設定",

            ["TrayExit"] = "終了",

            ["SettingsSavedMsg"] = "設定を保存しました",

            ["SearchLibraryPlaceholder"] = "ライブラリ内のゲームを検索...",

            ["SearchSettingsPlaceholder"] = "設定を検索...",

            ["SaveSettingsBtn"] = "設定を保存",

            ["TabCoreOpt"] = "システム",

            ["TabVideo"] = "画面",

            ["TabCoversBadges"] = "ライブラリとカバー",

            ["TabMultiplayer"] = "周辺機器 (4P / 光線銃 / 64DD)",

            ["TabAudio"] = "音声",

            ["TabSkins"] = "3Dスキン・オーバーレイ",

            ["TabInput"] = "操作",

            ["TabRA"] = "RetroAchievements",

            ["TabThemes"] = "全般",

            ["SecCoversTitle"] = "カバーアート設定（初期値OFF）",

            ["SecBadgesTitle"] = "カードバッジ設定",

            ["OptLibretroCovers"] = "Libretro カバー画像を表示 (N64 / FC / 64DD)",

            ["OptRaCovers"] = "RetroAchievementsバッジ (ROMハッシュ別)",

            ["OptPlatformBadge"] = "プラットフォームバッジを表示 (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "リージョンバッジを表示 (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "ハードウェアバッジを表示 (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "RetroAchievements トロフィーバッジを表示",

            ["BtnClearCoverCache"] = "カバーキャッシュを削除",

            ["BtnFetchCoversNow"] = "不足しているカバーを取得",

            ["OptProfileTitle"] = "パフォーマンスモード",

            ["OptLite"] = "軽量 (旧型PC・省電力)",

            ["OptBalanced"] = "バランス（推奨）",

            ["OptPerformance"] = "パフォーマンス（最新PC）",

            ["OptAccuracy"] = "高精度（サイクル正確）",

            ["MpSectionTitle"] = "N64 周辺機器・協力プレイ: 4人タップ / 光線銃 / 64DD",

            ["MpDisconnected"] = "未接続",

            ["MpModeLoopback"] = "ローカルループバック通信",

            ["MpBtnConnect"] = "開始 / 接続",

            ["MpBtnDisconnect"] = "切断",

            ["MpBtnScanLan"] = "LAN / Wi-Fi ルームを検索",

            ["RaCenterTitle"] = "RETROACHIEVEMENTS ハブ",

            ["RaTestConn"] = "接続テスト",

            ["RaRefreshProfile"] = "プロフィール更新",

            ["RaSyncQueue"] = "オフラインキュー同期",

            ["RaAccountSettings"] = "アカウントとログイン",

            ["RaOpenWeb"] = "RetroAchievements.org で開く",

            ["RaFilterAll"] = "すべて",

            ["RaFilterUnlocked"] = "解除済み",

            ["RaFilterLocked"] = "未解除",

            ["RaFilterMissable"] = "見逃し注意",

            ["RaFilterLeaderboards"] = "ランキング",

            ["PauseBadge"] = "一時停止",

            ["PauseTabSlots"] = "セーブ枠 (10)",

            ["PauseTabSkins"] = "スキン・オーバーレイ",

            ["PauseTabVideo"] = "映像と性能",

            ["PauseTabAudio"] = "オーディオミキサー",

            ["PauseTabLink"] = "通信 / Link",

            ["PauseTabSensors"] = "センサーとコア",

            ["PauseTabRam"] = "RAM検索",

            ["PauseExitLib"] = "ライブラリへ戻る",

            ["UpdateCheckingTitle"] = "アップデートを確認中...",

            ["UpdateCheckingSubtitle"] = "GitHub Releases API (ReiKatari/STORM_N64) と STORM GAMES WORLD ミラーを確認しています...",

            ["UpdateAvailableTitle"] = "アップデートが利用可能",

            ["UpdateCurrentLabel"] = "現在",

            ["UpdateNewLabel"] = "最新",

            ["UpdateWhatsNewLabel"] = "更新内容:",

            ["UpdateNowBtn"] = "今すぐ更新",

            ["UpdateRemindLaterBtn"] = "後で通知",

            ["UpdateSkipVersionBtn"] = "このバージョンをスキップ",

            ["UpdateOpenPageBtn"] = "リリースページを開く",

            ["UpdatePreparing"] = "ダウンロードを準備中...",

            ["UpdateUpToDateTitle"] = "最新バージョンです",

            ["UpdateUpToDateMsg"] = "最新の STORM N64 {0} を使用しています (取得元: {1})。",

            ["UpdateErrorTitle"] = "アップデート確認エラー",

            ["UpdateErrorDefault"] = "アップデート情報を取得できませんでした。",

            ["UpdateErrorDownload"] = "アップデートファイルのダウンロードまたは検証に失敗しました。",

            ["UpdateRetryBtn"] = "再試行",

            ["UpdateOkBtn"] = "OK",

            ["UpdateSizeMbFmt"] = "{0:F1} MB",

            ["UpdateSpeedMbFmt"] = "{0:F1} MB/s",

            ["RomFoldersTitle"] = "ROMフォルダ (ゲームライブラリ)",

            ["RomFoldersDesc"] = "内蔵のromsフォルダおよび標準ディレクトリも自動的にスキャンされます。",

            ["BtnAddFolder"] = "ROMフォルダ",

            ["BtnRemoveFolder"] = "削除",

            ["RomFoldersEmpty"] = "カスタムROMフォルダはまだ追加されていません。",

            ["BtnBrowse"] = "参照",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "FSR 品質プリセット:",

            ["FsrQuality0"] = "ネイティブAA (100%)",

            ["FsrQuality1"] = "スーパー品質 (80%)",

            ["FsrQuality2"] = "品質 (67%)",

            ["FsrQuality3"] = "バランス (59%)",

            ["FsrQuality4"] = "パフォーマンス (50%)",

            ["FsrQuality5"] = "ウルトラパフォーマンス (33%)",

            ["FsrSharpnessLabel"] = "FSR RCAS シャープネス:",

            ["Depth3dSection"] = "3D 深度、エフェクト、色",

            ["Depth3dModeLabel"] = "3D 深度モード:",

            ["Depth3dMode0"] = "オフ",

            ["Depth3dMode1"] = "3D パララックス (ウィンドウ深度)",

            ["Depth3dMode2"] = "立体視 3D アナグリフ (赤 / シアン)",

            ["Depth3dMode3"] = "立体視 3D サイドバイサイド (XR / VR)",

            ["Depth3dStrengthLabel"] = "3D 深度の強さ:",

            ["FrameGenToggle"] = "フレーム生成 (60 -> 120 FPS)",

            ["FrameGenNote"] = "120 Hz ディスプレイ向けの任意の中間フレーム補間 (+約 16.7 ms の入力遅延)。RetroAchievements Hardcore 対応。",

            ["GpuRendererLabel"] = "レンダラー:",

            ["GpuMinReqLabel"] = "最小要件: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "カタログ",

            ["NavLibrary"] = "ライブラリ",

            ["NavFavorites"] = "お気に入り",

            ["NavRecent"] = "最近",

            ["NavSkins"] = "3Dスキン",

            ["NavAchievements"] = "実績",

            ["NavSettings"] = "設定",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "公式 Nintendo 64 / 64DD / iQue / Aleck 64 ゲームと翻訳カタログ",

            ["CatalogSearchPlaceholder"] = "カタログからゲームや翻訳を検索...",

            ["CatalogRefreshBtn"] = "更新",

            ["CatalogFolderLabel"] = "保存フォルダ:",

            ["CatalogRegionAll"] = "すべての地域",
            ["CatalogSourceInstalled"] = "インストール済み",
            ["CatalogSourceOtherTeams"] = "他のチーム",
            ["HudRewindSpeedFmt"] = "巻き戻し ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "巻き戻し",
            ["HudFfSpeedTitle"] = "速度",
            ["HudFfMaxLabel"] = "MAX",
            ["HudRewindEmpty"] = "巻き戻せるフレームがありません",
            ["CatalogFilterAll"] = "すべて",

            ["CatalogFilterTranslations"] = "翻訳",

            ["CatalogFilterUpdatesFmt"] = "アップデート ({0})",

            ["CatalogDownloadBtn"] = "ダウンロード",

            ["CatalogUpdateFmt"] = "更新 ({0} -> {1})",

            ["CatalogUpdateBtn"] = "更新",

            ["CatalogTranslateBtn"] = "翻訳をダウンロード (RUS)",

            ["CatalogInstalledBadge"] = "インストール済み",

            ["CatalogUpdateTooltip"] = "セーブデータ (.sav)、ステート、.raprog、チート、お気に入りはすべて自動移行され、古いファイルは削除されます。",

            ["CatalogCancelBtn"] = "キャンセル",

            ["CatalogEmptyMsg"] = "ゲームが見つかりません。更新を押すかフィルターを変更してください。",

            ["CatalogLoadingMsg"] = "STORM GAMES WORLD カタログを読み込み中...",

            ["CatalogDownloadingFmt"] = "ダウンロード中: {0}",

            ["CatalogDoneMsgFmt"] = "完了: {0}",

            ["BtnUpdateFromSgw"] = "STORM GAMES WORLD から更新",

            ["BadgeUpdatePrefix"] = "更新",

            ["UpdateSourceLabel"] = "ダウンロード元",

            ["DefaultUpdateSourceSetting"] = "既定のアップデート取得元:",

            ["AutoCheckGameUpdatesSetting"] = "ゲームと翻訳のアップデートをバックグラウンドで確認 (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "セーブ (.sav)、ステート、チート、お気に入りは自動的に移行されます。",

            ["CatalogMetaTitle"] = "ゲームタイトル:",

            ["CatalogMetaRegion"] = "リージョン:",

            ["CatalogMetaVersion"] = "バージョン:",

            ["CatalogMetaCodeName"] = "コードネーム:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "翻訳者:",

            ["CatalogMetaTranslationVersion"] = "翻訳バージョン:",

            ["CatalogMetaSize"] = "サイズ:",

            ["CatalogNotesShow"] = "翻訳メモを表示",

            ["CatalogNotesHide"] = "翻訳メモを隠す",

            ["CatalogHttp404Error"] = "サーバーにファイルが存在しないか一時的に利用できません (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "STORM GAMES WORLD で {0} 件のゲーム更新があります",

            ["CatalogBannerOpenUpdates"] = "確認",

            ["CatalogReasonRusAvailable"] = "ロシア語翻訳が利用可能",

            ["CatalogReasonTransUpdate"] = "翻訳アップデートが利用可能",

            ["CatalogReasonNewVersion"] = "新しい ROM バージョンが利用可能",

            ["CatalogTransTypeTextAndTextures"] = "テキストとテクスチャ",

            ["CatalogTransTypeTextOnly"] = "テキストのみ",

            ["CatalogTransTypeTextAndVoice"] = "テキストと音声",

            ["CatalogTransTypeFull"] = "完全翻訳",

            ["CatalogTransTypeVoice"] = "音声",

            ["CatalogTransTypeSubtitles"] = "字幕",

            ["FsrInterlockLiteBanner"] = "ライト (旧型 PC) プロファイル有効 - AMD FSR 3 とフレーム生成 (60 -> 120 FPS) はロックされています",

            ["FsrInterlockSwitchBalancedBtn"] = "「バランス」に切り替える",

            ["FsrInterlockShaderBanner"] = "カスタムシェーダー有効 (.slangp: {0}) - 内蔵 AMD FSR は無効です",

            ["FsrInterlockResetShaderBtn"] = "シェーダーをリセット (.slangp)",

            ["FsrInterlockActiveFsr1"] = "有効: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "有効: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "フレーム生成 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "シャープネスや品質プリセットを調整するには AMD FSR 1 または AMD FSR 3 を選択してください",

            ["FsrInterlockRequiresFsrHint"] = "AMD FSR 1 または AMD FSR 3 選択時のみ利用可能",

            ["FsrInterlockControlsShaderDisabled"] = "無効: カスタムシェーダー (.slangp) が有効です",

            ["FsrInterlockFrameGenLockReason"] = "ライト (旧型 PC) プロファイルでロックされています。60 -> 120 FPS を有効にするには「バランス」に切り替えてください。",

            ["FsrInterlockFsr3LockHint"] = "ライトプロファイルでは AMD FSR 3 はロックされています (Bilinear または AMD FSR 1 を使用してください)。",

            ["FsrInterlockFsr3RejectedMsg"] = "ライトプロファイルでは AMD FSR 3 を選択できないため Bilinear に戻しました。",

            ["FsrInterlockLockedTag"] = "ロック",

            ["ModFilterAll"] = "すべてのモッド",

            ["SystemLcdFilterLabel"] = "システムLCDフィルター:",

            ["UpscalingAlgorithmLabel"] = "アップスケール方式:",

            ["FilterNearest"] = "なし (Nearest)",

            ["FilterBilinear"] = "リニア",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "LCD サブピクセル",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "スキャンライン",

            ["FilterSharpBilinear"] = "シャープバイリニア",

            ["UnitMb"] = "MB",

            ["UnitKb"] = "KB",

            ["UnitBytes"] = "バイト",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "フレーム",

            ["UnitPts"] = "分",

            ["CommonError"] = "エラー",

            ["SizeMbFmt"] = "{0:0.1} MB",

            ["SizeKbFmt"] = "{0:0} KB",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} MB",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "準備完了",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "統合 STORM N64 コア準備完了",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "設定を保存しました",

            ["UiSelectOrDropRom"] = "ライブラリからゲームを選ぶか ROM をウィンドウにドロップしてください",

            ["UiLaunchFailedFmt"] = "{0} を起動できませんでした",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3} pt)",

            ["UiUnsupportedFileFmt"] = "未対応または破損したファイル: {0}",

            ["MainCoresVersionFmt"] = "統合 STORM N64 コア | storm_n64_core バージョン: {0}",

            ["AboutOpenSourceDesc"] = "100% 無料のオープンソースソフトウェア (MPL-2.0): 広告・課金・テレメトリ一切なし。",

            ["PrivacyPolicyLink"] = "プライバシーポリシー",

            ["ThirdPartyLicensesLink"] = "サードパーティライセンス",

            ["DialogRomFilterName"] = "Nintendo 64 / 64DD / iQue / Aleck 64 ROM",

            ["BentoHardwareHeader"] = "アクティブコア & 3D スキン",

            ["BentoCoreNotLoaded"] = "コア未読み込み",

            ["BentoCoresPrefix"] = "コア:",

            ["SetSecStormCoreCompiler"] = "STORM CORE & STORM COMPILER",

            ["SetEnableStormCompiler"] = "STORM COMPILER を有効化 (VR4300/RDP 高速化 + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "STORM COMPILER モード:",

            ["StormCompilerModeBalanced"] = "バランス",

            ["StormCompilerModePerformance"] = "パフォーマンス",

            ["StormCompilerModeMaximum"] = "最大 (推奨)",

            ["StormCompilerOffLabel"] = "オフ (Scalar)",

            ["BentoCompilerPrefix"] = "コンパイラ:",

            ["SetSecPerformanceTiming"] = "パフォーマンス・タイミング・巻き戻し",

            ["SetSecCoreBios"] = "リージョンと 64DD ディスク",

            ["BentoConfigureSkinsBtn"] = "3D スキンとオーバーレイを設定",

            ["HeroViewFullCoverTip"] = "クリックしてカバーを全画面表示",

            ["HeroEmptyTitle"] = "ライブラリから選択するか ROM をドロップしてください",

            ["HeroDesc"] = "Nintendo 64、Nintendo 64DD、Nintendo iQue Player、Seta Aleck 64、3Dスキン、IPS/UPS/BPSパッチに対応。",

            ["HeroLaunchGame"] = "ゲームを起動",

            ["HeroGameDetails"] = "ゲームのプロパティ",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - 起動準備完了",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = ".z64 / .n64 / .v64 / .ndd / .wad / .u3 / .zip / .7z ファイルをドロップ、またはフォルダを選択してください。",

            ["HeroMetaFmt"] = "コード: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "起動回数: {0} | カバーをクリックして拡大表示。",

            ["HeroPlaysNoCoverFmt"] = "起動回数: {0} | チートやセーブの設定はゲームのプロパティから行えます。",

            ["FilterAll"] = "すべてのゲーム",

            ["FilterFavorites"] = "お気に入り",

            ["FilterWithAchievements"] = "実績あり",

            ["ViewTable"] = "テーブル",

            ["ViewGrid"] = "グリッド",

            ["PickRomFolderTitle"] = "Nintendo 64 / 64DD / iQue / Aleck 64 フォルダを選択",

            ["FolderAddedFmt"] = "フォルダを追加しました: {0}",

            ["ColPlatform"] = "プラットフォーム",

            ["ColGameTitle"] = "ゲームタイトル",

            ["ColRegion"] = "地域",

            ["ColCode"] = "コード",

            ["ColSize"] = "サイズ",

            ["ColPlays"] = "起動回数",

            ["ColLastPlayed"] = "最終プレイ",

            ["InspectorTitle"] = "カートリッジ情報",

            ["InspectorSelectGame"] = "ゲームを選択",

            ["InspectorQuickSlots"] = "クイックセーブスロット (1..4)",

            ["InspectorSystemProfile"] = "システムプロファイル",

            ["InspectorActiveCore"] = "アクティブコア:",

            ["InspectorSkin"] = "3D スキン:",

            ["InspectorOverlay"] = "オーバーレイ:",

            ["InspectorBtnProps"] = "プロパティ",

            ["InspectorBtnCheats"] = "チート",

            ["InspectorBtnSaves"] = "セーブ",

            ["InspectorSelectInList"] = "リストからゲームを選択",

            ["SlotEmptyWord"] = "空",

            ["SlotNumberFmt"] = "スロット {0}",

            ["SlotEmptyLabel"] = "空きスロット",

            ["CmdSearchHint"] = "コマンドまたはゲーム名を入力...",

            ["CmdEscHint"] = "ESC で閉じる",

            ["CmdLaunchTitle"] = "選択したゲームを起動",

            ["CmdLaunchSub"] = "選択中の N64 / 64DD / iQue / Aleck 64 ROM をすぐ起動",

            ["CmdSkinsTitle"] = "3D スキンとオーバーレイ",

            ["CmdSkinsSub"] = "7機種すべての70種類の3Dスキンとボタン設定",

            ["CmdSettingsTitle"] = "設定を開く",

            ["CmdSettingsSub"] = "統合 STORM N64 コア、映像フィルタ、オーディオと入力",

            ["CmdRescanTitle"] = "ゲームフォルダを再スキャン",

            ["CmdRescanSub"] = ".z64 / .n64 / .v64 / .ndd / .wad / .u3 / .zip / .7z を検索",

            ["CmdCheckUpdatesTitle"] = "アップデートを確認",

            ["CmdCheckUpdatesSub"] = "GitHub と STORM GAMES WORLD のデュアルミラー確認",

            ["CoverAutoLoading"] = "Libretro Thumbnails からカバーを読み込み中...",

            ["CoverAutoDisabled"] = "カバー自動取得は無効です。「カバーを取得」を押してください。",

            ["CoverDownloadBtn"] = "カバーを取得",

            ["CoverRefreshBtn"] = "カバーを更新",

            ["CoverSearching"] = "カバーを検索中...",

            ["CoverNotFoundLibretro"] = "Libretro Thumbnails にカバーが見つかりませんでした。",

            ["DropImportTitle"] = "ファイルをドロップして起動・インポート",

            ["DropImportSub"] = ".z64 / .n64 / .v64 / .ndd / .wad / .u3 / .zip / .7z およびフォルダ対応",

            ["RomDetailsTabInfo"] = "カートリッジ情報",

            ["RomDetailsTabSaves"] = "セーブ (10 スロット)",

            ["RomFieldTitle"] = "ゲーム名:",

            ["RomFieldFile"] = "ファイル:",

            ["RomFieldExtension"] = "拡張子:",

            ["RomFieldPlatform"] = "プラットフォーム:",

            ["RomFieldHeader"] = "ROM ヘッダ:",

            ["RomFieldCode"] = "ゲームコード:",

            ["RomFieldRegion"] = "地域:",

            ["RomFieldSize"] = "サイズ:",

            ["RomFieldRaHash"] = "RetroAchievements ハッシュ:",

            ["RomFieldSavSave"] = "バッテリーセーブ (.sav):",

            ["RomFieldSavSize"] = ".sav サイズ:",

            ["RomSavNotCreated"] = "未作成",

            ["CheatsHardcoreLocked"] = "RetroAchievements ハードコア有効: チートは無効です。",

            ["CheatsNoneAdded"] = "チートはまだ追加されていません。",

            ["CheatNamePlaceholder"] = "チート名",

            ["CheatCodePlaceholder"] = "コード (GameShark / ActionReplay / GameGenie)",

            ["BtnAddCheatCode"] = "チートを追加",
            ["BtnAddToCheatCode"] = "コードに追加",
            ["FilterAllPlatforms"] = "すべてのプラットフォーム",

            ["BootInitCore"] = "コアと 3D スキンを初期化中...",

            ["BootCoreSkipHintFmt"] = "コア: {0} | 60 Hz | クリックでスキップ",

            ["SkinNoneUpper"] = "スキンなし",

            ["SkinNoneLabel"] = "スキンなし",

            ["HudSkinBtn"] = "3D スキン",

            ["HudOverlayBtn"] = "ボタン表示",

            ["HudRewindBtn"] = "巻き戻し",

            ["HudFastForwardFmt"] = "早送り ({0:0.#}x)",

            ["HudFullscreenBtn"] = "全画面 (F11)",

            ["HudSaveStateBtn"] = "セーブ (F5)",

            ["HudLoadStateBtn"] = "ロード (F8)",

            ["HudScreenshotBtn"] = "スクリーンショット (F12)",

            ["HudPauseBtn"] = "ポーズ (Esc)",

            ["HudExitBtn"] = "終了",

            ["HudRumbleSuffix"] = " | 振動",

            ["HudRewindDone"] = "巻き戻しました",

            ["HudScreenshotSavedFmt"] = "スクリーンショット保存: {0}",

            ["HudScreenshotErrFmt"] = "スクリーンショットエラー: {0}",

            ["PauseEscResume"] = "ESC - 再開",

            ["PauseBtnResume"] = "再開",

            ["PauseBtnRewind"] = "巻き戻し",

            ["PauseBtnReset"] = "リセット",

            ["PauseBtnExitLib"] = "ライブラリへ戻る",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS ハードコア",

            ["PauseSaveBtn"] = "保存",

            ["PauseLoadBtn"] = "読込",

            ["PauseActivePlatFmt"] = "現在のプラットフォーム: {0}",

            ["PausePatchesTitle"] = "ROM パッチ",

            ["PauseApplyPatchBtn"] = "IPS/UPS/BPS パッチを適用...",

            ["PausePickPatchTitle"] = "パッチファイルを選択 (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "チート管理",

            ["RamTapNewSearch"] = "「新規検索」を押してメモリをスナップショットします",

            ["RamBtnNewSearch"] = "新規検索",

            ["RamRegionLabel"] = "メモリ領域:",

            ["RamSizeLabel"] = "値サイズ:",

            ["Ram8Bit"] = "8ビット (1バイト)",

            ["Ram16Bit"] = "16ビット (2バイト)",

            ["Ram32Bit"] = "32ビット (4バイト)",

            ["RamSearchValueHint"] = "検索値",

            ["RamWriteValueHint"] = "書込値",

            ["RamSnapshotFmt"] = "スナップショット作成: {0} アドレス",

            ["RamEq"] = "等しい",

            ["RamGt"] = "より大きい",

            ["RamLt"] = "より小さい",

            ["RamInc"] = "増加",

            ["RamDec"] = "減少",

            ["RamHitRowFmt"] = "{0}  |  現在値: {1} (0x{2:X})",

            ["RamBtnWrite"] = "書込",

            ["RamWroteFmt"] = "{1} に {0} を書き込みました",

            ["RamMatchesFmt"] = "一致件数: {0}",

            ["CoreConsoleReset"] = "コンソールをリセットしました",

            ["CoreSlowdownHardcoreBlocked"] = "ハードコアモードではスロー再生は無効です",

            ["CoreStepHardcoreBlocked"] = "ハードコアモードではコマ送りは無効です",

            ["CorePatchHardcoreBlocked"] = "ハードコアモードではプレイ中のパッチ適用は無効です",

            ["CorePatchAppliedFmt"] = "パッチ適用: {0}",

            ["CoreStateSavedFmt"] = "スロット {0} に保存しました",

            ["CoreStateLoadedFmt"] = "スロット {0} から読み込みました",

            ["CoreLoadHardcoreBlocked"] = "ハードコアモードではステートロードは無効です",

            ["CoreRewindHardcoreBlocked"] = "ハードコアモードでは巻き戻しは無効です",

            ["CoreLinkTimeoutFmt"] = "通信タイムアウト: {0}:{1}",

            ["CoreLinkActiveFmt"] = "通信接続中: {0}",

            ["CoreLinkErrorFmt"] = "通信エラー ({0}): {1}",

            ["CoreLinkDisconnected"] = "通信切断",

            ["CoreRamHardcoreBlocked"] = "ハードコアモードではメモリ検索は無効です",

            ["CoreWriteRamHardcoreBlocked"] = "ハードコアモードではメモリ書き込みは無効です",

            ["CoreHardcoreActivated"] = "ハードコア有効化: 本体をリセットしチートとロードを無効化しました",

            ["CoreSwitchedCasual"] = "カジュアルモードに切り替えました (リセットなし)",

            ["CoreAchFallbackFmt"] = "実績 #{0}",

            ["CoreChallengeFallbackFmt"] = "チャレンジ #{0}",

            ["CoreLbFallbackFmt"] = "ランキング #{0}",

            ["CheatDefaultName"] = "チート",

            ["GpuBackendAuto"] = "自動 (Vulkan -> OpenGL/ANGLE -> Software, 最小 OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "ソフトウェア Skia CPU (GPU には OpenGL 3.0 / Vulkan 1.0 が必要)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (最小 OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements: 設定 -> RetroAchievements からログインしてください",

            ["RaUiConnecting"] = "retroachievements.org に接続中...",

            ["RaUiRefreshFailed"] = "プロフィール更新に失敗",

            ["RaUiTestingServer"] = "RetroAchievements サーバーを確認中...",

            ["RaUiSyncingQueue"] = "オフラインキューを同期中...",

            ["RaUiSyncedQueueFmt"] = "送信済み: {0} | 待機中: {1}",

            ["RaUiLibraryGamesHeader"] = "ライブラリゲーム - クリックして実績とランキングを表示",

            ["RaUiNoGames"] = "ライブラリにまだゲームがありません。",

            ["RaUiPendingHash"] = "ハッシュ計算待ち",

            ["RaUiInspectBtn"] = "詳細 ->",

            ["RaUiConnectedFmt"] = "接続済み: {0}",

            ["RaUiNotConnected"] = "未接続 (設定 -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "ハードコア: {0} pts  |  カジュアル: {1} pts  |  順位: #{2}  |  待機: {3}",

            ["RaUiPointsZero"] = "ポイント: 0 pts",

            ["RaUiModeHardcoreLong"] = "モード: ハードコア (ロード、巻き戻し、チート、RAM検索、オーバークロック無効)",

            ["RaUiModeCasualLong"] = "モード: カジュアル (通常)",

            ["RaUiSignInFirst"] = "先に設定画面から RetroAchievements にログインしてください。",

            ["RaUiLoadingForGameFmt"] = "{0} の実績を読み込み中...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4} pts) | ランキング {5}",

            ["RaUiNoSetHashFmt"] = "{0} (ハッシュ {1}) の公式 RetroAchievements セットが見つかりません。",

            ["RaUiSelectedHeader"] = "選択したゲームの実績とランキング",

            ["RaUiSelectAnyHint"] = "下のゲームを選択または起動して実績やランキングを確認します。",

            ["RaUiNoLeaderboards"] = "このゲームにランキングはありません。",

            ["RaUiMissableTag"] = " [取り逃しあり]",

            ["RaUiChallengeTag"] = " [チャレンジ中]",

            ["RaBadgeLocked"] = "未解除",

            ["RaBadgeHardcore"] = "ハードコア",

            ["RaBadgeCasual"] = "カジュアル",

            ["RaBannerHardcore"] = "RetroAchievements - ハードコア",

            ["RaBannerCasual"] = "RetroAchievements - カジュアル",

            ["RaTrophyUnlockedFmt"] = "実績解除 [{0}] (+{1} pts)",

            ["RaChallengeManyFmt"] = "チャレンジ中 ({0}): {1}",

            ["RaChallengeSingleFmt"] = "チャレンジ中: {0}",

            ["RaLbBannerFmt"] = "ランキング: {0}",

            ["RaLbSubmittedFmt"] = "ランキング送信: {0} ({1})",

            ["RaLbCanceledFmt"] = "ランキング中断: {0}",

            ["RaSvcLoggedOut"] = "RetroAchievements からログアウトしました。",

            ["RaSvcCredsReq"] = "RetroAchievements のユーザー名とパスワードを入力してください。",

            ["RaSvcConnectedFmt"] = "接続済み: {0} | ハードコア: {1} pts | カジュアル: {2} pts",

            ["RaSvcLoginError"] = "ログインエラー",

            ["RaSvcInvalidCreds"] = "認証情報が無効です",

            ["RaSvcNetErrFmt"] = "RA ネットワークエラー: {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} ms) - {1} | ハードコア: {2} | カジュアル: {3}",

            ["RaSvcTokenRejectedFmt"] = "トークンが拒否されました ({0} ms)",

            ["RaSvcReachableFmt"] = "サーバー応答 ({0} ms) - ログインして実績を追跡",

            ["RaSvcErrFmt"] = "エラー: {0}",

            ["RaSvcProfileUpdatedFmt"] = "プロフィール更新: {0} ({1} pts)",

            ["RaSvcGameFallbackFmt"] = "ゲーム #{0}",

            ["RaSvcInsufficientData"] = "RetroAchievements セッションのデータが不足しています。",

            ["RaSvcHashNotFoundFmt"] = "ハッシュ {0} のゲームが RetroAchievements に見つかりません。",

            ["RaSvcRecognizedFmt"] = "ゲームを認識 ({0})、RA サーバー応答待ち。",

            ["RaSvcCheckErrFmt"] = "RA ゲーム確認エラー: {0}",

            ["SgwMissingDownloadUrl"] = "ダウンロード URL がありません",

            ["SgwHtmlInsteadOfRom"] = "サーバーが ROM ではなく HTML を返しました",

            ["SgwExtractingArchive"] = "アーカイブを展開中...",

            ["SgwArchiveNoValidRom"] = "アーカイブ内に有効な N64 / 64DD ROM が見つかりません",

            ["SgwStagedVerifyFailed"] = "ダウンロードした ROM の検証に失敗",

            ["SgwUnsafeDestName"] = "安全でないファイル名",

            ["SgwMigratingSaves"] = "セーブデータを移行中...",

            ["SgwFinalVerifyFailed"] = "最終 ROM 検証に失敗しました",

            ["SgwInspectFailed"] = "ダウンロードした ROM の解析に失敗",

            ["SgwUnexpectedRespFmt"] = "予期しないレスポンス形式: {0}",

            ["SgwDownloadingShort"] = "ダウンロード中...",

            ["StudioTitle"] = "機種別 3D スキン＆オーバーレイスタジオ",

            ["StudioSubtitle"] = "7つの N64 プラットフォームごとに 3D スキン、オーバーレイ、シェーダーを個別設定できます。",

            ["StudioPickSkinFmt"] = "{0} 用 3D スキン選択",

            ["StudioSkinDimmingLong"] = "3D スキン夜間減光 (本体と LED の輝度を下げます)",

            ["StudioOverlayProfileFmt"] = "{0} 独立オーバーレイ＆ボタン設定",

            ["StudioOverlayLayoutLabel"] = "オーバーレイ配置:",

            ["StudioBtnStyleLabel"] = "ボタンスタイル:",

            ["StudioOverlayOpacityLabel"] = "オーバーレイ透明度:",

            ["StudioOverlayScaleLabel"] = "ボタンパネル倍率:",

            ["StudioShowButtonsChk"] = "画面上のボタンを表示",

            ["StudioShowShouldersChk"] = "機種別アクションボタンを表示 (64DD / マイク / コイン)",

            ["StudioSeparateABChk"] = "A と B ボタンを分離表示",

            ["StudioAbSpacingLabel"] = "A / B ボタン間隔 (%):",

            ["StudioOverlayPreviewHdr"] = "オーバーレイプレビュー",

            ["StudioScreenShaderHdrFmt"] = "{0} 画面サイズ・位置・RetroArch シェーダー",

            ["StudioPresetInsideSkin"] = "3D スキン内",

            ["StudioPresetMaxAspect"] = "最大 (アスペクト維持)",

            ["StudioPresetFullscreen"] = "全画面 (100%)",

            ["StudioPresetPixelPerfect"] = "ドットバイドット",

            ["StudioAutoHideSkinFs"] = "全画面時に 3D スキンを自動で隠す",

            ["StudioCustomRectChk"] = "カスタム画面サイズ・位置を有効化",

            ["StudioScreenW"] = "画面幅 (%):",

            ["StudioScreenH"] = "画面高 (%):",

            ["StudioScreenPosX"] = "X 位置 (中央 %):",

            ["StudioScreenPosY"] = "Y 位置 (中央 %):",

            ["StudioScreenRotLabel"] = "画面回転:",

            ["StudioDeg0"] = "0 度",

            ["StudioDeg90"] = "90 度",

            ["StudioDeg180"] = "180 度",

            ["StudioDeg270"] = "270 度",

            ["StudioShaderOffBuiltin"] = "無効 (内蔵)",

            ["StudioShaderLabel"] = "RetroArch シェーダー (.slangp):",

            ["StudioResetGeoBtn"] = "画面ジオメトリをリセット",

            ["SetSearchNotFoundFmt"] = "'{0}' に一致する項目がありません。",

            ["SetCpuCoresInfoFmt"] = "CPU スレッド: {0} | 64bit OS: {1} | 推奨: {2}",

            ["SetHwAuto"] = "自動検出",

            ["SetSkipBios"] = "起動時に BIOS ロゴをスキップ",

            ["SetRewindBlocked"] = "巻き戻しを有効化 (ハードコアではロック)",

            ["SetRewindEnable"] = "巻き戻し",

            ["SetRunAheadLabel"] = "先行フレーム (Run-Ahead):",

            ["SetRewindBufLabel"] = "巻き戻しバッファ容量:",

            ["SetFastForwardLabel"] = "早送り倍率:",
            ["SetRewindSpeedLabel"] = "巻き戻し速度:",
            ["GamepadP1Label"] = "プレイヤー 1",
            ["GamepadP2Label"] = "プレイヤー 2",
            ["GamepadSwapPlayers"] = "プレイヤー 1 / 2 を入替",
            ["GamepadConnectedFmt"] = "接続済み (コントローラー #{0})",
            ["GamepadDisconnected"] = "未接続",

            ["SetSecBiosFiles"] = "64DD BIOS ファイル (任意)",

            ["SetSecVidScale"] = "内部解像度 (1x..4x)・アップスケールとパフォーマンス",

            ["SetVidInternalScale"] = "内部解像度:",

            ["SetScale1xLong"] = "1x ネイティブ (320x240)",

            ["SetScale1xShort"] = "1x ネイティブ",

            ["SetUpscalerNearestDesc"] = "Nearest (補間なし)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (斜め輪郭補間)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (クラシック補正)",

            ["SetUpscalerMmpxDesc"] = "MMPX Sharp (輪郭くっきり)",

            ["SetUpscalerLcdDesc"] = "LCD サブピクセル HD",

            ["SetUpscalerCrtDesc"] = "CRT スキャンライン HD",

            ["SetCpuOverclockHardcore"] = "CPU オーバークロック (ハードコア 100%):",

            ["SetCpuOverclockLabel"] = "CPU周波数 (オーバークロック):",

            ["SetFrameSkipLabel"] = "フレームスキップ:",

            ["SetFrameSkip0"] = "オフ (0)",

            ["SetFrameSkip1"] = "1 フレーム",

            ["SetFrameSkip2"] = "2 フレーム",

            ["SetFrameSkip3"] = "3 フレーム",

            ["SetFrameSkip4"] = "4 フレーム",

            ["SetSecVidColor"] = "色補正・N64パレット・オーバースキャン",

            ["SetColorModesLabel"] = "色補正モード:",

            ["SetColorOff"] = "無効 (Raw RGB)",

            ["SetColorCurves"] = "正確カーブ (Correct Curves)",

            ["SetColorModBal"] = "モダンバランス (Modern Balanced)",

            ["SetColorModBoost"] = "モダンブースト (Modern Boost)",

            ["SetColorReduce"] = "低コントラスト",

            ["SetColorLow"] = "弱コントラスト",

            ["SetColorModAcc"] = "モダン正確 (Modern Accurate)",

            ["SetVideoFilterLabel"] = "フィルター:",

            ["SetAspectModeLabel"] = "画面スケーリング:",

            ["SetAspectKeep"] = "アスペクト比を維持",

            ["SetAspectInt"] = "整数倍 (ドットバイドット)",

            ["SetAspectStretch"] = "表示領域全体に引き伸ばす",

            ["SetGhostingCheck"] = "LCD 残像シミュレーション:",

            ["SetBoot3dCheck"] = "起動時に 3D STORM スプラッシュを表示",

            ["SetDownloadingCovers"] = "不足しているカバーを取得中...",

            ["SetCoverCacheClearedFmt"] = "カバーキャッシュを削除しました ({0} 件)",

            ["MpUiStatusFmt"] = "状態: {0}",

            ["MpUiActiveLineFmt"] = "モード: {0} | プレイヤー: {1} | ポート: {2} | Ping: {3} ms",

            ["MpUiBannerDesc"] = "4人用アダプタ、ポート2光線銃、64DD自動挿入、アーケードコインを設定します。",

            ["MpUiLinkModeLabel"] = "通信モード:",

            ["MpUiRoomNameLabel"] = "ルーム名:",

            ["MpUiPortLabel"] = "ポート (Data / TCP):",

            ["MpUiConnectingFmt"] = "接続中: {0}...",

            ["MpUiStartedFmt"] = "通信を開始しました: {0}",

            ["MpUiStartHint"] = "先にゲームを起動するかホストの IP/ポートを確認してください",

            ["MpUiScanningLan"] = "ローカルネットワークを検索中 (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "LAN ルームが {0} 件見つかりました",

            ["MpUiNoRooms"] = "有効な LAN ルームが見つかりません",

            ["MpUiJoinArrow"] = "参加 ->",

            ["AudSecDsp"] = "48000 Hz オーディオ、ハイパスフィルタ & 6ch ミキサー",

            ["AudHpLabel"] = "ハイパスフィルター:",

            ["AudHpOff"] = "無効",

            ["AudHpAcc"] = "高精度 (Accurate)",

            ["AudHpDc"] = "DC オフセット除去",

            ["AudInterpLabel"] = "音声補間:",

            ["AudInterpNear"] = "ニアレスト",

            ["AudInterpLin"] = "リニア補間",

            ["AudInterpHerm"] = "3次エルミート補間 (高音質)",

            ["AudDrcLabel"] = "動的レート制御 (DRC)",

            ["AudMuteLabel"] = "ミュート",

            ["AudMasterVolLabel"] = "マスター音量:",

            ["AudCh1"] = "CH1: メイン AI ストリーム (PCM L/R)",

            ["AudCh2"] = "CH2: RSP 音声合成",

            ["AudCh3"] = "CH3: BGM・効果音",

            ["AudCh4"] = "CH4: アンビエント・ダイナミクス",

            ["AudCh5"] = "CH5: DMA サンプルバッファ",

            ["AudCh6"] = "CH6: リバーブ・サブベース",

            ["AudUiSoundsLabel"] = "STORM UI タッチ効果音",
            ["AudStereoPanoramaTitle"] = "ステレオパノラマ",
            ["AudStereoPanoramaOff"] = "オフ",
            ["AudStereoPanoramaLevelFmt"] = "レベル {0} / 12",
            ["TvCalTitle"] = "テレビ調整",
            ["TvCalDesc"] = "アナログCRT砂嵐ノイズとクラシックTVテストパターン集",
            ["TvCalOpenBtn"] = "調整画面を開く",
            ["TvCalBgToggle"] = "エミュレータ背景として有効化",
            ["TvCalHudHint"] = "左右 - パターン切替 | Enter/Space - HUD | Esc - 終了",
            ["TvModeOff"] = "オフ",
            ["TvModeWhiteSnow"] = "ホワイトスノー",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "EBU カラーバー",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "RCA インディアンヘッド",

            ["SetSecSkins"] = "機種別の 3D スキンとオーバーレイ",

            ["SetSkinDimLabel"] = "3D スキン夜間減光",

            ["SetOpenStudioBtn"] = "プレビュー付き 3D スキンスタジオを開く",

            ["SetSecKeyboard"] = "キーボード設定 (キーを押して変更)",

            ["KeyUpLabel"] = "十字キー: 上",

            ["KeyDownLabel"] = "十字キー: 下",

            ["KeyLeftLabel"] = "十字キー: 左",

            ["KeyRightLabel"] = "十字キー: 右",

            ["KeyALabel"] = "A ボタン",

            ["KeyBLabel"] = "B ボタン",

            ["KeyStartLabel"] = "Start ボタン",

            ["KeySelectLabel"] = "Select ボタン",

            ["KeyFfLabel"] = "早送り",

            ["KeyRewindLabel"] = "巻き戻し",

            ["SetPressKeyWait"] = "キーを押してください...",

            ["SetSecXinput"] = "XInput ゲームパッドとカートリッジセンサー",

            ["SetXinputStatusLabel"] = "XInput 状態:",

            ["SetXinputActive"] = "XInput ドライバー有効 (Xbox 互換コントローラー対応)",

            ["SetXinputUnavail"] = "XInput 利用不可",

            ["SetXinputRumble"] = "カートリッジの振動を XInput コントローラーへ転送",

            ["SetRtcSync"] = "PC の時刻をカートリッジの時計 (RTC) に使用",

            ["SetTiltXLabel"] = "傾きセンサー Tilt X:",

            ["SetGyroZLabel"] = "ジャイロ Z 軸:",

            ["SetSecRaAccount"] = "RetroAchievements アカウント (状態とスコア)",

            ["SetRaNotLinked"] = "RetroAchievements アカウント未連携",

            ["SetRaRankWord"] = "順位:",

            ["SetRaLoginDesc"] = "RetroAchievements のユーザー名とパスワードを入力して実績を同期",

            ["SetRaUserLabel"] = "ユーザー名:",

            ["SetRaPassLabel"] = "パスワード (保存されません):",

            ["SetRaPassHint"] = "RetroAchievements のパスワードを入力",

            ["SetRaBtnSignIn"] = "RetroAchievements にログイン",

            ["SetRaAuthorizing"] = "retroachievements.org で認証中...",

            ["SetRaBtnSignOut"] = "ログアウト",

            ["SetRaHardcoreLong"] = "ハードコアモード (ステートロード・巻き戻し・チート・RAM検索・オーバークロック禁止)",

            ["SetRaConfirmTitleMsg"] = "プレイ中にハードコアへ切り替えると本体がリセットされ、チートやステートロード等がすべて無効になります。",

            ["SetBtnConfirmRestart"] = "確認して再起動",

            ["SetRaRichPres"] = "Rich Presence 活動表示 (ハードコアでは常時オン)",

            ["SetRaEnableChk"] = "RetroAchievements を有効化",

            ["SetRaEncoreChk"] = "アンコールモード (解除済み実績を再トリガー)",

            ["SetRaUnofficialChk"] = "非公式実績",

            ["SetRaNotifPopupsChk"] = "ゲーム内解除通知",

            ["SetRaLbEvalChk"] = "ランキング計測 (ハードコアでは常時オン)",

            ["SetRaLbPopupsChk"] = "ランキング通知を表示",

            ["SetRaChallengeIndChk"] = "進捗・チャレンジ表示",

            ["SetSecThemes9"] = "テーマ",

            ["SetSecAccents13"] = "アクセントカラー",

            ["SetAccentByTheme"] = "テーマのデフォルト",

            ["SetSecFonts10"] = "UI フォント (10 プリセット)",

            ["SetSecLangUpdater"] = "表示言語と自動更新 (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "アプリ言語:",

            ["SetAutoCheckUpdatesChk"] = "アップデートを確認",

            ["SetBtnCheckUpdatesNow"] = "今すぐアップデートを確認",

            ["SetSecAboutOpenSource"] = "アプリ情報とクレジット",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - 100% 無料オープンソース (MPL-2.0): 広告・課金・テレメトリ一切なし。",

            ["SetGithubSourceBtn"] = "GitHub のソースコード",

            ["AboutCreditsBody"] = "エミュレーションコア・プラグイン: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\nアートワーク・技術: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "シェーダー＆フィルターギャラリー",

            ["ShaderCatAll"] = "すべて",

            ["ShaderCatBuiltin"] = "内蔵",

            ["ShaderCatFeatured"] = "おすすめ",

            ["ShaderCatHandheld"] = "マトリクス (LCD)",

            ["ShaderCatCrt"] = "CRT",

            ["ShaderCatPixel"] = "ピクセル",

            ["ShaderCatUpscale"] = "アップスケール",

            ["ShaderCatAnalog"] = "アナログ",

            ["ShaderCatCustom"] = "カスタム",

            ["ShaderPreviewOriginal"] = "オリジナル",

            ["ShaderPreviewAfter"] = "プレビュー",

            ["ShaderPreviewSplit"] = "分割",

            ["ShaderPreviewModeAfter"] = "適用後",

            ["ShaderPreviewModeBefore"] = "適用前",

            ["ShaderSearchHint"] = "シェーダーを検索...",

            ["ShaderGalleryEmpty"] = "該当するシェーダーがありません",

            ["BtnApply"] = "適用",

            ["UpdateModalMoveToBackground"] = "バックグラウンドへ移動",

            ["StatsExportJson"] = "JSONエクスポート",

            ["StatsExportCsv"] = "CSVエクスポート",

            ["StatsExportedFmt"] = "統計をエクスポートしました: {0}",

            ["AboutCreditsTitle"] = "クレジットとオープンソース謝辞",

            ["AudMuteFfLabel"] = "早送り時にミュート",

            ["CheatValidationEmpty"] = "チート名とコードの両方を入力してください。",

            ["CmdCycleThemeSub"] = "9 種類の STORM THEME を順番に切り替え",

            ["CmdCycleThemeTitle"] = "テーマを切り替え",

            ["CommonDisabled"] = "無効",

            ["CommonEnabled"] = "有効",

            ["DropImportSubAll"] = ".z64 / .n64 / .v64 / .ndd / .wad / .u3 / .zip / .7z およびフォルダ対応",

            ["HudAudioMuted"] = "ミュートにしました",

            ["HudAudioUnmuted"] = "ミュートを解除しました",

            ["HudExitFullscreenBanner"] = "全画面表示を終了 (F11)",

            ["HudFpsOverlayOff"] = "FPS オーバーレイを非表示にしました",

            ["HudFpsOverlayOn"] = "FPS オーバーレイを表示しました",

            ["HudShakeBtn"] = "シェイク",

            ["HudSlotSelectedFmt"] = "セーブスロット {0} を選択しました",

            ["HudVolumeFmt"] = "音量: {0}%",

            ["KeyPowerLabel"] = "電源ボタン",

            ["SetSkinEnable3d"] = "3D本体シェルを表示 (初期設定はオフ)",

            ["StudioShowTurboChk"] = "画面上のターボボタン (TA / TB) を表示",

            ["KeyTurboALabel"] = "ターボ A (連射)",

            ["KeyTurboBLabel"] = "ターボ B (連射)",

            ["SetTurboRateLabel"] = "ターボ連射速度:",
            ["SetAnalogDeadzoneLabel"] = "アナログデッドゾーン:",

            ["SetXinputXyTurbo"] = "ゲームパッドの X / Y をターボ A / B として使用",

            ["SetRightStickSection"] = "右アナログスティック割り当て",

            ["SetRsLeft"] = "右スティック 左:",

            ["SetRsRight"] = "右スティック 右:",

            ["SetRsUp"] = "右スティック 上:",

            ["SetRsDown"] = "右スティック 下:",

            ["RsActNone"] = "無効",

            ["BezelSectionTitle"] = "ベゼル & サイドアート (縦横自動調整)",

            ["BezelThemeLabel"] = "ベゼルスタイル:",

            ["StudioPickBezelFmt"] = "{0} ベゼル (横/縦自動対応)",

            ["BezelImportPngBtn"] = "PNG ベゼル読込...",

            ["BezelDimmingSlider"] = "ベゼル明るさ:",

            ["BezelStyleNone"] = "なし",

            ["BezelStyleHardwareArt"] = "ハードウェアアート",

            ["BezelStyleCartridge"] = "カートリッジ",

            ["BezelStyleSuperBorder"] = "スタジオフレーム",

            ["BezelStyleCyberArcade"] = "サイバーアーケード",

            ["BezelStyleMuseumDark"] = "ダークメタル",

            ["BezelStyleRetroMagazine"] = "レトロ90s",

            ["BezelStyleCustom"] = "カスタム PNG",

            ["StudioImportShaderBtn"] = "シェーダー読込 (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "コマンドパレット (Ctrl+K)",

            ["MenuTools"] = "ツール",

            ["RomDetailsRaAccountRow"] = "アカウント:",

            ["RomDetailsRaLoadBtn"] = "実績を読み込む",

            ["RomDetailsRaModeRow"] = "モード:",

            ["RomDetailsRaNoSessionHint"] = "「実績を読み込む」をクリックすると、このゲームの実績一覧と進捗を確認できます。",

            ["RomDetailsRaOpenHubBtn"] = "実績ハブを開く",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} 実績 ({2}/{3} ポイント)",

            ["RomDetailsTabAchievements"] = "実績",

            ["SetCloseToTrayChk"] = "ウィンドウを閉じるときにシステムトレイへ最小化する",

            ["SetResetKeysDefaultBtn"] = "キー設定を初期値に戻す",

            ["SetShowFpsOverlayChk"] = "FPS とフレーム時間のオーバーレイを表示 (F3)",

            ["StatusAudioMuted"] = "ミュート",

            ["StatusGpuAuto"] = "GPU: 自動",

            ["StatusGpuDeviceLabel"] = "グラフィックスデバイス",

            ["ThemeSubCyberpunk"] = "ネオンナイトシティ: イエロー＆ピンク",

            ["ThemeSubDark"] = "スレートサイバー＆シアン",

            ["ThemeSubDay"] = "高コントラストライト＆オーシャンブルー",

            ["ThemeSubElemental"] = "マトリックスエメラルド＆フォレスト",

            ["ThemeSubFantasy"] = "ロイヤルゴールド＆ミッドナイトブルー",

            ["ThemeSubMidnight"] = "ダークアメジスト＆ネオンバイオレット",

            ["ThemeSubNight"] = "ピュアブラック OLED＆シアン",

            ["ThemeSubStorm"] = "オーロラプラズマ＆マゼンタ",

            ["ThemeSubWh40k"] = "インペリアルゴシックゴールド＆チタン",

            ["UpdateSourceAsk"] = "毎回確認する",

            ["ViewToggleLabel"] = "表示",

            ["NavNetplay"] = "周辺機器",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "検出された LAN ルーム",

            ["SetUpdateMirrorStatusFmt"] = "現在のバージョン: {0}。ミラー: GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "ソフトコア",

            ["RaMetricHardcore2x"] = "ハードコア (2倍ポイント)",

            ["MpTabSubtitle"] = "4人プレイ・光線銃ザッパー・64DDディスク・コイン",

            ["SetScale2xLong"] = "2x ネイティブ (640x480)",

            ["SetScale3xLong"] = "3x ネイティブ (960x720)",

            ["SetScale4xLong"] = "4x ネイティブ (1280x960)",

            ["RendererApiInfoFormat"] = "デバイス API: Vulkan {0} (最小 1.1) | OpenGL: {1} (最小 3.0)",

            ["RendererOpenGlDesc"] = "旧型GPUおよびドライバーとの高い互換性 (最小 OpenGL 3.0)",

            ["RendererVulkanDesc"] = "高速・低オーバーヘッドの標準パイプライン（OpenGL自動フォールバック付、最小 Vulkan 1.0）",

            ["OptLiteDesc"] = "負荷最小化：重いシェーダー、FSR 3、フレーム生成を無効化",

            ["OptBalancedDesc"] = "60 FPS の速度、巻き戻し(16 MB)、鮮明なLCD表示の最適バランス",

            ["OptPerformanceDesc"] = "1フレーム Run-Ahead とフルGPUアップスケーリングによる最高スループット",

            ["OptAccuracyDesc"] = "Hermite 音声補間と 24 MB 拡張巻き戻しバッファによる高精度動作",

            ["StormCompilerModeBalancedDesc"] = "フレームドロップなしで安定した VR4300/RDP バランス実行",

            ["StormCompilerModePerformanceDesc"] = "高速 RDP/RSP パイプラインで高いフレームレートを実現",

            ["StormCompilerModeMaximumDesc"] = "フル STORM COMPILER パイプライン：FastMem + SIMD + XOR 差分行・アイドル最適化",

            ["StormCompilerModeAuto"] = "自動 (適応型)",

            ["StormCompilerModeAutoDesc"] = "このPCとゲームに最適な STORM COMPILER プロファイルを自動選択します",

            ["StormCompilerModeCompatibility"] = "互換性 (安全)",

            ["StormCompilerModeCompatibilityDesc"] = "待機ループスキップを行わない安全なスカラー実行",

            ["StormCompilerModeUltra"] = "ウルトラ (STORM COMPILER 最大)",

            ["StormCompilerModeUltraDesc"] = "最大の STORM COMPILER パイプライン: FastMem + SIMD SSE2 + XOR最適化",

            ["FilterNearestDesc"] = "補間なしのくっきりしたドット表示",

            ["FilterBilinearDesc"] = "滑らかなリニアテクスチャ補間",

            ["FilterLcdGridDesc"] = "クラシックなドットマトリクスとピクセルグリッド",

            ["FilterRgbSubpixelDesc"] = "カラーLCD特有のRGBサブピクセル配列を再現",

            ["FilterXbrzLiteDesc"] = "ドット絵向けの軽量な斜め輪郭スムージング",

            ["FilterCrtScanlinesDesc"] = "レトロなCRT走査線と蛍光体表現",

            ["FilterSharpBilinearDesc"] = "にじみの少ない整数認識バイリニアスケーリング",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (EASU + RCAS 先鋭化)",

            ["FilterFsr3Desc"] = "AMD FSR 3 時間的蓄積 (YCoCg + RCAS)",

            ["FsrQuality0Desc"] = "ダウンスケールなしの100%ネイティブ解像度テンポラルAA",

            ["FsrQuality1Desc"] = "内部スケール80% (1.25x) - 推奨の高精細と滑らかさ",

            ["FsrQuality2Desc"] = "内部スケール67% (1.50x) で高精細とGPU負荷を両立",

            ["FsrQuality3Desc"] = "内部スケール59% (1.70x) で鮮明さとフレーム安定性を両立",

            ["FsrQuality4Desc"] = "内部スケール50% (2.00x) でミドルレンジGPUのFPSを向上",

            ["FsrQuality5Desc"] = "内部スケール33% (3.00x) で軽量GPU向けの最高FPSを実現",

            ["Depth3dMode0Desc"] = "深度パララックスなしの標準2D出力",

            ["Depth3dMode1Desc"] = "前景と背景レイヤーの動的な奥行きパララックス表現",

            ["Depth3dMode2Desc"] = "クラシックな赤/青メガネ向けのステレオ3D表示",

            ["Depth3dMode3Desc"] = "XR/VR ヘッドセット・AR グラス向けサイドバイサイド方式",

            ["SetAspectKeepDesc"] = "家庭用ゲーム機本来の画面比率を歪みなく維持します",

            ["SetAspectIntDesc"] = "整数倍スケーリングにより滲みのないシャープなドット表示",

            ["SetAspectStretchDesc"] = "ゲーム画面をディスプレイ全体に合わせて引き伸ばします",

            ["FilterRusTranslations"] = "翻訳版",

            ["AboutDiagnosticsCopyBtn"] = "GPU・システム診断をコピー",

            ["AboutDiagnosticsCopied"] = "診断情報をクリップボードにコピーしました",

            ["SetShowTouchTitle"] = "画面タッチ操作",

            ["SetHideTouchGamepadTitle"] = "ゲームパッド接続時にタッチ操作を隠す",

            ["SetFfModeLabel"] = "早送りモード",

            ["FfModeToggle"] = "切り替え (押すたびにオン/オフ)",

            ["FfModeHold"] = "ホールド (押している間だけ早送り)",

            ["KeyOpenMenu"] = "メニューを開く",

            ["KeyHoldFastForward"] = "早送り (ホールド)",

            ["KeyToggleTouch"] = "タッチ操作の切り替え",

            ["KeyLockScreenView"] = "画面表示ロック切替",

            ["SetScreenViewLock"] = "画面表示を固定",

            ["StatsTabOverview"] = "概要",

            ["StatsTabAnalytics"] = "分析",

            ["StatsTabByGame"] = "ゲーム別",

            ["StatsSummaryFmt"] = "ゲーム数: {0} | プレイ済み: {1} | お気に入り: {2} | 合計時間: {3}時間{4}分",

            ["StatsPlatformRowFmt"] = "{0}: {1}本 ({2}分)",

            ["NavStats"] = "統計",

            ["FilterRecentPlayed"] = "最近プレイ",

            ["FilterUnplayed"] = "未プレイ",

            ["FilterHasSaves"] = "セーブあり",

            ["UpdateHideBackground"] = "バックグラウンドへ",

            ["StatsExportDoneFmt"] = "統計を保存しました: {0}",

            ["StatsTotalGames"] = "ゲーム総数",

            ["StatsTotalTime"] = "最終プレイ",

            ["StatsTotalLaunches"] = "起動回数",

            ["StatsFavorites"] = "お気に入り",

            ["StatsMostPlayed"] = "最多プレイ",

            ["ShaderPreviewBefore"] = "適用前",

            ["ShaderApplyBtn"] = "シェーダーを適用",

            ["SetBiosFds"] = "ディスクシステム BIOS (IPL.n64):",

            ["SetNesPalLabel"] = "Nintendo 64 カラープロファイル:",

            ["SetNesRegionLabel"] = "N64 リージョン / タイミング:",

            ["RegionAuto"] = "自動検出",

            ["SetRemoveSpriteLimit"] = "スプライト表示制限を解除 (チラつき軽減)",

            ["SetOverscanCrop"] = "オーバースキャン端をトリミング",

            ["SetShowTranslateBtnChk"] = "画面翻訳ボタンを表示 (デフォルトで非表示)",

            ["HudFdsFlipBtn"] = "ディスク反転",

            ["HudFdsFlipDone"] = "64DD ディスクの面を切り替えました",

            ["HudFdsEjectBtn"] = "イジェクト / 挿入",

            ["HudFdsEjectDone"] = "64DD ディスクを出し入れしました",

            ["HudInsertCoinBtn"] = "コイン投入",

            ["HudInsertCoinDone"] = "コインを投入しました",

            ["HudTranslateBtn"] = "翻訳",

            ["HudTranslateReady"] = "画面翻訳の準備完了",

            ["KeyMicLabel"] = "マイク (VRU)",

            ["MpFourScoreLabel"] = "4人用アダプタ (Four Score):",

            ["MpFourScoreAuto"] = "自動",

            ["MpFourScoreOn"] = "有効 (4人プレイ)",

            ["MpFourScoreOff"] = "無効 (2人プレイ)",

            ["MpZapperLabel"] = "光線銃ザッパー:",

            ["MpZapperAuto"] = "自動",

            ["MpZapperPort2"] = "ポート2 ザッパー",

            ["MpZapperOff"] = "無効",

            ["MpFdsAutoInsert"] = "起動時に 64DD の A 面を自動セット",

            ["MpStatusStandard"] = "標準コントローラ (2人)",

            ["MpStatusFourScore"] = "4人用アダプタ有効 (4人)",

            ["MpStatusZapper"] = "光線銃ザッパー有効 (ポート2)",

            ["SetSkinNesLabel"] = "N64 3Dスキン:",

            ["SetSkinFamicomLabel"] = "Nintendo 64DD 3Dスキン:",

            ["SetSkinFdsLabel"] = "Nintendo iQue Player 3Dスキン:",

            ["SetSkinDendyLabel"] = "Seta Aleck 64 3Dスキン:",

            ["SetSkinVsLabel"] = "Seta Aleck 64 3Dスキン:",

            ["SetSkinPc10Label"] = "Seta Aleck 64 3Dスキン:",

            ["SetSkinNmLabel"] = "N64 3Dスキン:",

            ["StormCompilerModeLowLatency"] = "低遅延 (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "Run-Ahead と高速 RDP 同期による最小入力遅延",

            ["Np4HubTitle"] = "マルチプレイ (4モード)",

            ["Np4ModeLocal"] = "ローカル",

            ["Np4ModeLan"] = "LAN通信",

            ["Np4ModeInternet"] = "ネット (SGW)",

            ["Np4ModeLocalNet"] = "ネット経由リンク",

            ["Np4LocalDesc"] = "1台の端末でP1/P2+コントローラとローカル周辺機器を使って対戦します。",

            ["Np4LanDesc"] = "ローカルWi-Fi / LANでUDP検索またはIP:ポート指定で部屋を作成・参加します。",

            ["Np4InternetDesc"] = "SGWリレー経由でルームコードを作成または参加します。",

            ["Np4LocalNetDesc"] = "SGWルームコードを使ってローカル通信パケットをインターネット経由で中継します。",

            ["Np4RoomCodeLabel"] = "ルームコード",

            ["Np4RoomNameLabel"] = "ルーム名",

            ["Np4PlayerNameLabel"] = "プレイヤー名",

            ["Np4HostIpLabel"] = "ホストIP",

            ["Np4PortLabel"] = "ポート",

            ["Np4BtnStartLocal"] = "ローカル協力プレイを開始",

            ["Np4BtnHostLan"] = "LAN作成",

            ["Np4BtnJoinLan"] = "IP接続",

            ["Np4BtnScanLan"] = "LAN検索",

            ["Np4BtnCreateRoom"] = "部屋を作成",

            ["Np4BtnJoinRoom"] = "コード参加",

            ["Np4BtnListRooms"] = "部屋一覧更新",

            ["Np4BtnDisconnect"] = "切断",

            ["Np4StatusIdle"] = "未接続",

            ["Np4StatusActiveFmt"] = "接続中: P{0} ({1}人, {2} ms)",

            ["Np4RoomsEmpty"] = "有効なルームが見つかりません。",

            ["Np4LanRoomsHeader"] = "検出されたLANルーム",

            ["Np4SgwRoomsHeader"] = "SGWインターネットルーム",

            ["Np4RoomCreatedFmt"] = "ルーム作成完了: {0}",

            ["Np4RoomJoinedFmt"] = "ルーム {0} に参加 (P{1})",

            ["Np4ErrorFmt"] = "リレーエラー: {0}",

            ["Np4PacketsFmt"] = "送信 {0} / 受信 {1}",

            ["Np4LocalStarted"] = "ローカルマルチプレイ有効",

            ["SetSkinActiveLabel"] = "3D コンソールスキン:",

            ["SetN64RegionLabel"] = "N64 ビデオリージョン:",

            ["SetN64RdpLabel"] = "STORM CORE グラフィックスモード:",

            ["SetN64CpuLabel"] = "CPU コアモード:",

            ["SetN64ExpPak"] = "RDRAM メモリ (Expansion Pak):",

            ["SetN64RspLabel"] = "RSP オーディオプラグイン:",

            ["SetN64Ram4Mb"] = "4 MB (標準)",

            ["SetN64Ram8Mb"] = "8 MB (メモリー拡張パック)",

            ["SetN64FbEmulation"] = "フレームバッファエミュレーション",

            ["SetN64CopyColorLabel"] = "RDRAM へのカラーコピー:",

            ["SetN64CopyColorOff"] = "オフ",

            ["SetN64CopyColorSync"] = "同期",

            ["SetN64CopyColorAsync"] = "非同期",

            ["SetN64HwLighting"] = "ハードウェアライティング",

            ["SetN64NativeResLabel"] = "ネイティブ解像度倍率 (Native Res Factor):",

            ["SetN64NativeResOff"] = "オフ",

            ["SetN64CountPerOpLabel"] = "CountPerOp:",

            ["LeftHandedMode"] = "左利きモード",

            ["SetBios64ddIpl"] = "64DD IPL BIOS (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "Aleck 64 BIOS (aleck64.zip):",

            ["HudDdFlipBtn"] = "64DD ディスク面を反転",

            ["HudDdFlipDone"] = "64DD ディスクの面を切り替えました",

            ["HudDdEjectBtn"] = "64DD 取り出し / 挿入",

            ["HudDdEjectDone"] = "64DD ディスクを切り替えました",

            ["SetDreamRegionLabel"] = "Dreamcast リージョン:",

            ["SetDreamCable"] = "ビデオケーブルモード:",

            ["SetDreamWidescreen"] = "16:9 ワイドスクリーンハック",

            ["SetDreamPerPixel"] = "ピクセル単位アルファソート",

            ["SetDreamVmuPip"] = "ライブ VMU LCD オーバーレイを表示",

            ["SetBiosDcDir"] = "Dreamcast BIOS フォルダ:",

            ["SetBiosVmu"] = "VMU BIOS (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "次のディスクへ交換",

            ["HudDiscNextDone"] = "次のディスクへ切り替えました",

            ["SettingsWindowTitle"] = "設定",
            ["SettingsRestoreDefaultsBtn"] = "既定に戻す",
            ["ActionOk"] = "OK",
            ["RestoreDefaultsConfirmMsg"] = "設定を初期値に戻しました",
            ["ViewModeGrid"] = "グリッド",
            ["ViewModeList"] = "リスト",
            ["PlatformAllOption"] = "すべてのプラットフォーム",
            ["SortByTitle"] = "タイトル順",
            ["SortByRecent"] = "最近プレイ",
            ["SortByMostPlayed"] = "プレイ回数順",
            ["SortBySize"] = "サイズ順",
            ["StatusBarCustomize"] = "ステータスバー設定",
            ["StatusBarShowSpeed"] = "速度 (%)",
            ["StatusBarShowFps"] = "フレームレート (FPS)",
            ["StatusBarShowFrametime"] = "フレーム時間 (ms)",
            ["StatusBarShowRam"] = "メモリ (MB)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} ms",
            ["StatusBarRamFmt"] = "{0} MB",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (パフォーマンス)",
            ["SetN64RdpAccurate"] = "STORM CORE (サイクル精度)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (高速)",
            ["SetN64RspLle"] = "LLE (サイクル精度)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "キャッシュ付きインタプリタ",
            ["SetCpuPureInterp"] = "純粋インタプリタ",
            ["PakPortFmt"] = "コントローラパック (ポート {0}):",
            ["PakNone"] = "なし",
            ["PakMemPak"] = "メモリパック",
            ["PakRumble"] = "振動パック",
            ["PakTransfer"] = "64GBパック",
            ["SkinN64Charcoal"] = "N64 チャコールグレー",
            ["SkinN64FuntasticGrape"] = "クリアパープル",
            ["SkinN64FuntasticIce"] = "クリアブルー",
            ["SkinN64FuntasticJungle"] = "クリアグリーン",
            ["SkinN64FuntasticFire"] = "クリアオレンジ",
            ["SkinN64FuntasticWatermelon"] = "クリアレッド",
            ["SkinN64FuntasticSmoke"] = "クリアブラック",
            ["SkinN64PikachuBlue"] = "ピカチュウ N64 ブルー",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD チャコールドライブ",
            ["SkinN64DdRandnetBlue"] = "64DD ランドネットブルー",
            ["SkinN64DdDevAmber"] = "64DD 開発機アンバー",
            ["SkinN64DdFzeroRed"] = "64DD F-ZERO クリムゾン",
            ["SkinN64DdMarioArtist"] = "64DD マリオアーティスト スタジオ",
            ["SkinN64DdBrushedTitanium"] = "64DD ブラッシュドチタン",
            ["SkinN64DdGoldEdition"] = "64DD チャンピオンシップゴールド",
            ["SkinN64DdTransparentCrystal"] = "64DD トランスペアレントクリスタル",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue クラシックスレート",
            ["SkinIqueGlacierWhite"] = "iQue グレイシャーホワイト",
            ["SkinIqueJadeEmerald"] = "iQue ジェイドエメラルド",
            ["SkinIqueCrimsonDragon"] = "iQue クリムゾンドラゴン",
            ["SkinIqueCobaltBlue"] = "iQue コバルトブルー",
            ["SkinIqueCarbonPro"] = "iQue カーボン Pro",
            ["SkinIqueGoldEdition"] = "iQue ゴールドエディション",
            ["SkinIqueTransparentCrystal"] = "iQue トランスペアレントクリスタル",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 アーケードレッド",
            ["SkinAleck64CyberNavy"] = "Aleck 64 サイバーネイビー",
            ["SkinAleck64NeoSteel"] = "Aleck 64 ネオスチール",
            ["SkinAleck64AmberCrt"] = "Aleck 64 アンバー CRT",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 エメラルド筐体",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 ミッドナイトブラック",
            ["SkinAleck64GoldEdition"] = "Aleck 64 ゴールドエディション",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 クリスタル筐体",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "クラウド",
            ["BtnDelete"] = "削除",
            ["ConfirmDeleteTitle"] = "ディスクからゲームを削除しますか?",
            ["ConfirmDeleteMsgFmt"] = "ファイル \"{1}\" ({0}) はディスクから完全に削除されます。セーブデータは保持されます。",
            ["CtxDeleteGame"] = "ゲームを削除...",
            ["CtxOpenFolder"] = "フォルダーを開く",
            ["ErrDeleteCloudBlocked"] = "STORM GAMES WORLDのクラウドゲームはディスクから削除できません。",
            ["OptSgwDirectPlay"] = "STORM GAMES WORLDカタログからゲームを直接起動 (手動ダウンロード不要)",
            ["SgwStreamLaunchingTitle"] = "STORM GAMES WORLDからゲームを読み込み中...",
            ["ToastGameDeletedFmt"] = "ゲームを削除しました: {0}",
            ["RemovableDrivesLabel"] = "リムーバブルドライブ (USB / microSD):",
        },

        ["zh"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "手柄快捷键 (XInput)",
            ["KeySlotPrevLabel"] = "上一个槽位",
            ["KeySlotNextLabel"] = "下一个槽位",
            ["KeyVolUpLabel"] = "增大音量",
            ["KeyVolDownLabel"] = "减小音量",
            ["SetPressGamepadWait"] = "请按手柄按键/摇杆...",
            ["SetResetGamepadHotkeysBtn"] = "重置手柄快捷键",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Nintendo 64 / Nintendo 64DD / Nintendo iQue Player / Seta Aleck 64 模拟器",

            ["MenuFile"] = "文件",

            ["MenuEmulation"] = "模拟",

            ["MenuSkins"] = "机身与按键皮肤",

            ["MenuSettings"] = "设置",

            ["MenuHelp"] = "帮助",

            ["MenuOpenRom"] = "打开游戏 ROM...",

            ["MenuScanFolder"] = "添加游戏文件夹...",

            ["MenuRescanLibrary"] = "重新扫描游戏库",

            ["MenuExit"] = "退出",

            ["MenuResume"] = "继续游戏",

            ["MenuPause"] = "暂停",

            ["MenuReset"] = "重启主机",

            ["MenuQuickSave"] = "快速存档",

            ["MenuQuickLoad"] = "快速读档",

            ["MenuCheckUpdates"] = "检查更新...",

            ["MenuAbout"] = "关于 STORM N64",

            ["LaunchGame"] = "启动游戏",

            ["ActionClose"] = "关闭",

            ["ActionCancel"] = "取消",

            ["TrayReady"] = "准备就绪",

            ["TrayOpenWindow"] = "打开主窗口",

            ["TrayContinue"] = "继续游戏",

            ["TrayPause"] = "暂停模拟",

            ["TraySettings"] = "设置",

            ["TrayExit"] = "退出",

            ["SettingsSavedMsg"] = "配置已保存",

            ["SearchLibraryPlaceholder"] = "搜索游戏库...",

            ["SearchSettingsPlaceholder"] = "搜索设置...",

            ["SaveSettingsBtn"] = "保存设置",

            ["TabCoreOpt"] = "系统",

            ["TabVideo"] = "视频",

            ["TabCoversBadges"] = "游戏库与封面",

            ["TabMultiplayer"] = "外设 (4P / 光枪 / 磁碟机)",

            ["TabAudio"] = "音频",

            ["TabSkins"] = "3D 机身与按键",

            ["TabInput"] = "输入",

            ["TabRA"] = "RetroAchievements 成就",

            ["TabThemes"] = "通用",

            ["SecCoversTitle"] = "封面来源（默认关闭）",

            ["SecBadgesTitle"] = "游戏卡片角标",

            ["OptLibretroCovers"] = "显示 Libretro 封面图 (N64 / FC / 64DD 索引)",

            ["OptRaCovers"] = "RetroAchievements 徽章 (按 ROM 哈希)",

            ["OptPlatformBadge"] = "显示平台徽标 (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "显示地区角标 (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "显示硬件角标 (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "显示 RetroAchievements 奖杯角标",

            ["BtnClearCoverCache"] = "清除封面缓存",

            ["BtnFetchCoversNow"] = "立即下载缺失封面",

            ["OptProfileTitle"] = "性能模式",

            ["OptLite"] = "轻量模式（老旧电脑/省电）",

            ["OptBalanced"] = "均衡模式（推荐）",

            ["OptPerformance"] = "高性能模式（现代电脑）",

            ["OptAccuracy"] = "高精度模式（周期精确）",

            ["MpSectionTitle"] = "N64 外设与多人: 四人适配器 / 光枪 / 磁碟机",

            ["MpDisconnected"] = "未连接",

            ["MpModeLoopback"] = "本地环回联机（单机）",

            ["MpBtnConnect"] = "启动 / 连接",

            ["MpBtnDisconnect"] = "断开连接",

            ["MpBtnScanLan"] = "扫描局域网房间",

            ["RaCenterTitle"] = "RETROACHIEVEMENTS 成就中心",

            ["RaTestConn"] = "测试连接",

            ["RaRefreshProfile"] = "刷新资料与积分",

            ["RaSyncQueue"] = "同步离线队列",

            ["RaAccountSettings"] = "账号与登录",

            ["RaOpenWeb"] = "在 RetroAchievements.org 打开",

            ["RaFilterAll"] = "全部",

            ["RaFilterUnlocked"] = "已解锁",

            ["RaFilterLocked"] = "未解锁",

            ["RaFilterMissable"] = "易错过",

            ["RaFilterLeaderboards"] = "排行榜",

            ["PauseBadge"] = "已暂停",

            ["PauseTabSlots"] = "存档槽位 (10)",

            ["PauseTabSkins"] = "机身与按键",

            ["PauseTabVideo"] = "画面与性能",

            ["PauseTabAudio"] = "音频混音器",

            ["PauseTabLink"] = "联机 / Link",

            ["PauseTabSensors"] = "传感器与核心",

            ["PauseTabRam"] = "内存搜索",

            ["PauseExitLib"] = "退出到游戏库",

            ["UpdateCheckingTitle"] = "正在检查更新...",

            ["UpdateCheckingSubtitle"] = "正在查询 GitHub Releases API (ReiKatari/STORM_N64) 与 STORM GAMES WORLD 镜像...",

            ["UpdateAvailableTitle"] = "发现新版本",

            ["UpdateCurrentLabel"] = "当前",

            ["UpdateNewLabel"] = "新版",

            ["UpdateWhatsNewLabel"] = "更新内容:",

            ["UpdateNowBtn"] = "立即更新",

            ["UpdateRemindLaterBtn"] = "稍后提醒",

            ["UpdateSkipVersionBtn"] = "跳过此版本",

            ["UpdateOpenPageBtn"] = "打开发布页面",

            ["UpdatePreparing"] = "正在准备下载...",

            ["UpdateUpToDateTitle"] = "已是最新版本",

            ["UpdateUpToDateMsg"] = "当前已是最新版本 STORM N64 {0} (来源: {1})。",

            ["UpdateErrorTitle"] = "检查更新失败",

            ["UpdateErrorDefault"] = "无法获取更新信息。",

            ["UpdateErrorDownload"] = "无法下载或校验更新安装包。",

            ["UpdateRetryBtn"] = "重试",

            ["UpdateOkBtn"] = "确定",

            ["UpdateSizeMbFmt"] = "{0:F1} MB",

            ["UpdateSpeedMbFmt"] = "{0:F1} MB/s",

            ["RomFoldersTitle"] = "ROM 文件夹 (游戏库)",

            ["RomFoldersDesc"] = "内置 roms 文件夹和标准目录也会自动扫描。",

            ["BtnAddFolder"] = "ROM文件夹",

            ["BtnRemoveFolder"] = "移除",

            ["RomFoldersEmpty"] = "尚未添加自定义 ROM 文件夹。",

            ["BtnBrowse"] = "浏览",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "FSR 质量预设:",

            ["FsrQuality0"] = "原生抗锯齿 (100%)",

            ["FsrQuality1"] = "超高画质 (80%)",

            ["FsrQuality2"] = "画质 (67%)",

            ["FsrQuality3"] = "平衡 (59%)",

            ["FsrQuality4"] = "性能 (50%)",

            ["FsrQuality5"] = "极致性能 (33%)",

            ["FsrSharpnessLabel"] = "FSR RCAS 锐度:",

            ["Depth3dSection"] = "3D 景深、特效与色彩",

            ["Depth3dModeLabel"] = "3D 景深模式:",

            ["Depth3dMode0"] = "关闭",

            ["Depth3dMode1"] = "3D 视差 (窗口景深)",

            ["Depth3dMode2"] = "立体 3D 红青互补 (红 / 青)",

            ["Depth3dMode3"] = "立体 3D 左右分屏 (XR / VR)",

            ["Depth3dStrengthLabel"] = "3D 景深强度:",

            ["FrameGenToggle"] = "帧生成 (60 -> 120 FPS)",

            ["FrameGenNote"] = "面向 120 Hz 屏幕的可选中间帧插值 (增加约 16.7 ms 输入延迟)。完全兼容 RetroAchievements Hardcore。",

            ["GpuRendererLabel"] = "渲染器:",

            ["GpuMinReqLabel"] = "最低要求: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "游戏目录",

            ["NavLibrary"] = "游戏库",

            ["NavFavorites"] = "收藏夹",

            ["NavRecent"] = "最近游玩",

            ["NavSkins"] = "3D外壳",

            ["NavAchievements"] = "成就",

            ["NavSettings"] = "设置",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "官方 N64 / 64DD / iQue / Aleck 64 游戏与汉化目录",

            ["CatalogSearchPlaceholder"] = "在目录中搜索游戏与汉化...",

            ["CatalogRefreshBtn"] = "刷新",

            ["CatalogFolderLabel"] = "下载目录:",

            ["CatalogRegionAll"] = "所有地区",
            ["CatalogSourceInstalled"] = "已安装",
            ["CatalogSourceOtherTeams"] = "其他汉化组",
            ["HudRewindSpeedFmt"] = "倒带 ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "倒带速度",
            ["HudFfSpeedTitle"] = "倍速",
            ["HudFfMaxLabel"] = "极速",
            ["HudRewindEmpty"] = "暂无可倒带帧",
            ["CatalogFilterAll"] = "全部",

            ["CatalogFilterTranslations"] = "汉化翻译",

            ["CatalogFilterUpdatesFmt"] = "可用更新 ({0})",

            ["CatalogDownloadBtn"] = "下载",

            ["CatalogUpdateFmt"] = "更新 ({0} -> {1})",

            ["CatalogUpdateBtn"] = "更新",

            ["CatalogTranslateBtn"] = "下载翻译 (RUS)",

            ["CatalogInstalledBadge"] = "已安装",

            ["CatalogUpdateTooltip"] = "所有存档 (.sav)、即时存档、.raprog、金手指和收藏夹将自动迁移，并安全删除旧文件。",

            ["CatalogCancelBtn"] = "取消",

            ["CatalogEmptyMsg"] = "未找到游戏。请点击刷新或更改筛选条件。",

            ["CatalogLoadingMsg"] = "正在加载 STORM GAMES WORLD 目录...",

            ["CatalogDownloadingFmt"] = "正在下载: {0}",

            ["CatalogDoneMsgFmt"] = "完成: {0}",

            ["BtnUpdateFromSgw"] = "从 STORM GAMES WORLD 更新",

            ["BadgeUpdatePrefix"] = "更新",

            ["UpdateSourceLabel"] = "下载来源",

            ["DefaultUpdateSourceSetting"] = "默认更新来源:",

            ["AutoCheckGameUpdatesSetting"] = "后台检查游戏与翻译更新 (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "存档 (.sav)、即时存档、金手指与收藏夹将自动迁移。",

            ["CatalogMetaTitle"] = "游戏名称:",

            ["CatalogMetaRegion"] = "地区:",

            ["CatalogMetaVersion"] = "版本:",

            ["CatalogMetaCodeName"] = "代号:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "汉化组:",

            ["CatalogMetaTranslationVersion"] = "汉化版本:",

            ["CatalogMetaSize"] = "文件大小:",

            ["CatalogNotesShow"] = "显示汉化说明",

            ["CatalogNotesHide"] = "隐藏汉化说明",

            ["CatalogHttp404Error"] = "服务器上的文件缺失或暂时不可用 (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "STORM GAMES WORLD 有 {0} 个游戏更新可用",

            ["CatalogBannerOpenUpdates"] = "查看",

            ["CatalogReasonRusAvailable"] = "有可用的俄语汉化版本",

            ["CatalogReasonTransUpdate"] = "有可用的汉化更新",

            ["CatalogReasonNewVersion"] = "有可用的新版 ROM",

            ["CatalogTransTypeTextAndTextures"] = "文本与贴图",

            ["CatalogTransTypeTextOnly"] = "仅文本",

            ["CatalogTransTypeTextAndVoice"] = "文本与配音",

            ["CatalogTransTypeFull"] = "完整汉化",

            ["CatalogTransTypeVoice"] = "配音",

            ["CatalogTransTypeSubtitles"] = "字幕",

            ["FsrInterlockLiteBanner"] = "已启用轻量（老旧电脑）配置文件 - AMD FSR 3 与帧生成 (60 -> 120 FPS) 已锁定",

            ["FsrInterlockSwitchBalancedBtn"] = "切换到“均衡模式”",

            ["FsrInterlockShaderBanner"] = "已启用自定义着色器 (.slangp: {0}) - 内置 AMD FSR 已禁用",

            ["FsrInterlockResetShaderBtn"] = "重置着色器 (.slangp)",

            ["FsrInterlockActiveFsr1"] = "已启用: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "已启用: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "帧生成 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "选择 AMD FSR 1 或 AMD FSR 3 滤镜以调整锐度与质量预设",

            ["FsrInterlockRequiresFsrHint"] = "仅在选择 AMD FSR 1 或 AMD FSR 3 时可用",

            ["FsrInterlockControlsShaderDisabled"] = "已禁用: 当前正使用自定义 .slangp 着色器",

            ["FsrInterlockFrameGenLockReason"] = "在轻量（老旧电脑）配置文件中已锁定。切换到“均衡模式”即可启用 60 -> 120 FPS。",

            ["FsrInterlockFsr3LockHint"] = "轻量配置文件已锁定 AMD FSR 3（请使用 Bilinear 或 AMD FSR 1）。",

            ["FsrInterlockFsr3RejectedMsg"] = "轻量配置文件不支持 AMD FSR 3 - 已恢复为 Bilinear。",

            ["FsrInterlockLockedTag"] = "已锁定",

            ["ModFilterAll"] = "全部模组",

            ["SystemLcdFilterLabel"] = "系统 LCD 滤镜:",

            ["UpscalingAlgorithmLabel"] = "画面放大算法:",

            ["FilterNearest"] = "无 (Nearest)",

            ["FilterBilinear"] = "线性过滤",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "LCD 子像素",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "扫描线",

            ["FilterSharpBilinear"] = "锐利双线性",

            ["UnitMb"] = "MB",

            ["UnitKb"] = "KB",

            ["UnitBytes"] = "字节",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "帧",

            ["UnitPts"] = "分",

            ["CommonError"] = "错误",

            ["SizeMbFmt"] = "{0:0.1} MB",

            ["SizeKbFmt"] = "{0:0} KB",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} MB",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "就绪",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "统一 STORM N64 核心就绪",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "配置已保存",

            ["UiSelectOrDropRom"] = "从游戏库选择游戏或将 ROM 文件拖入窗口",

            ["UiLaunchFailedFmt"] = "无法启动 {0}",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3} 分)",

            ["UiUnsupportedFileFmt"] = "不支持或已损坏的文件: {0}",

            ["MainCoresVersionFmt"] = "统一 STORM N64 核心 | storm_n64_core 版本: {0}",

            ["AboutOpenSourceDesc"] = "100% 免费开源软件 (MPL-2.0)：无广告、无订阅、无遥测。",

            ["PrivacyPolicyLink"] = "隐私政策",

            ["ThirdPartyLicensesLink"] = "第三方许可协议",

            ["DialogRomFilterName"] = "N64 / 64DD / iQue / Aleck 64 ROM 文件",

            ["BentoHardwareHeader"] = "活动核心与 3D 外壳",

            ["BentoCoreNotLoaded"] = "核心未加载",

            ["BentoCoresPrefix"] = "核心:",

            ["SetSecStormCoreCompiler"] = "STORM CORE 与 STORM COMPILER",

            ["SetEnableStormCompiler"] = "启用 STORM COMPILER (VR4300/RDP 加速 + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "STORM COMPILER 模式:",

            ["StormCompilerModeBalanced"] = "均衡",

            ["StormCompilerModePerformance"] = "性能",

            ["StormCompilerModeMaximum"] = "极限 (推荐)",

            ["StormCompilerOffLabel"] = "关闭 (Scalar)",

            ["BentoCompilerPrefix"] = "编译器:",

            ["SetSecPerformanceTiming"] = "性能、时序与倒带",

            ["SetSecCoreBios"] = "主机区域与 64DD 磁碟",

            ["BentoConfigureSkinsBtn"] = "配置 3D 外壳与按键覆盖层",

            ["HeroViewFullCoverTip"] = "点击全屏查看封面",

            ["HeroEmptyTitle"] = "从库中选择游戏或拖入 ROM 文件",

            ["HeroDesc"] = "支持 Nintendo 64、Nintendo 64DD、Nintendo iQue Player、Seta Aleck 64、3D 皮肤及 IPS/UPS/BPS 补丁。",

            ["HeroLaunchGame"] = "启动游戏",

            ["HeroGameDetails"] = "游戏详情",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - 准备就绪",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = "将 .nes、.fds、.unif、.unf、.dendy、.zip 或 .7z 文件拖入窗口，或选择游戏文件夹。",

            ["HeroMetaFmt"] = "编码: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "启动次数: {0} | 点击封面可全屏放大。",

            ["HeroPlaysNoCoverFmt"] = "启动次数: {0} | 打开游戏详情以配置金手指和存档。",

            ["FilterAll"] = "全部游戏",

            ["FilterFavorites"] = "收藏",

            ["FilterWithAchievements"] = "有成就",

            ["ViewTable"] = "列表",

            ["ViewGrid"] = "网格",

            ["PickRomFolderTitle"] = "选择 N64 / 64DD / iQue / Aleck 64 游戏文件夹",

            ["FolderAddedFmt"] = "已添加文件夹: {0}",

            ["ColPlatform"] = "平台",

            ["ColGameTitle"] = "游戏名称",

            ["ColRegion"] = "地区",

            ["ColCode"] = "编码",

            ["ColSize"] = "大小",

            ["ColPlays"] = "启动次数",

            ["ColLastPlayed"] = "最近运行",

            ["InspectorTitle"] = "卡带检查器",

            ["InspectorSelectGame"] = "选择游戏",

            ["InspectorQuickSlots"] = "快速存档槽 (1..4)",

            ["InspectorSystemProfile"] = "系统配置文件",

            ["InspectorActiveCore"] = "当前核心:",

            ["InspectorSkin"] = "3D 外壳:",

            ["InspectorOverlay"] = "覆盖层:",

            ["InspectorBtnProps"] = "属性",

            ["InspectorBtnCheats"] = "金手指",

            ["InspectorBtnSaves"] = "存档",

            ["InspectorSelectInList"] = "在列表中选择游戏",

            ["SlotEmptyWord"] = "空",

            ["SlotNumberFmt"] = "槽位 {0}",

            ["SlotEmptyLabel"] = "空槽位",

            ["CmdSearchHint"] = "输入命令或游戏名称...",

            ["CmdEscHint"] = "按 ESC 关闭",

            ["CmdLaunchTitle"] = "启动所选游戏",

            ["CmdLaunchSub"] = "立即启动当前选中的 N64 / 64DD / iQue / Aleck 64 游戏",

            ["CmdSkinsTitle"] = "3D 外壳与覆盖层",

            ["CmdSkinsSub"] = "全部7个 N64 平台的70款独立3D机身皮肤",

            ["CmdSettingsTitle"] = "打开设置",

            ["CmdSettingsSub"] = "统一 STORM N64 核心、视频滤镜、混音器与输入",

            ["CmdRescanTitle"] = "重新扫描游戏文件夹",

            ["CmdRescanSub"] = "搜索 .nes、.fds、.unif、.unf、.dendy、.zip、.7z 文件",

            ["CmdCheckUpdatesTitle"] = "检查更新",

            ["CmdCheckUpdatesSub"] = "检查 GitHub 和 STORM GAMES WORLD 双镜像更新",

            ["CoverAutoLoading"] = "正在从 Libretro Thumbnails 加载封面...",

            ["CoverAutoDisabled"] = "封面自动下载已禁用，请点击“下载封面”。",

            ["CoverDownloadBtn"] = "下载封面",

            ["CoverRefreshBtn"] = "刷新封面",

            ["CoverSearching"] = "正在搜索封面...",

            ["CoverNotFoundLibretro"] = "在 Libretro Thumbnails 中未找到封面。",

            ["DropImportTitle"] = "松开鼠标以启动并导入文件",

            ["DropImportSub"] = "支持 .nes、.fds、.unif、.unf、.dendy、.zip、.7z 及游戏文件夹",

            ["RomDetailsTabInfo"] = "卡带信息",

            ["RomDetailsTabSaves"] = "存档 (10 槽位)",

            ["RomFieldTitle"] = "游戏名称:",

            ["RomFieldFile"] = "文件:",

            ["RomFieldExtension"] = "扩展名:",

            ["RomFieldPlatform"] = "平台:",

            ["RomFieldHeader"] = "ROM 头部:",

            ["RomFieldCode"] = "游戏代码:",

            ["RomFieldRegion"] = "地区:",

            ["RomFieldSize"] = "大小:",

            ["RomFieldRaHash"] = "RetroAchievements 哈希:",

            ["RomFieldSavSave"] = "卡带电池存档 (.sav):",

            ["RomFieldSavSize"] = ".sav 大小:",

            ["RomSavNotCreated"] = "尚未创建",

            ["CheatsHardcoreLocked"] = "RetroAchievements 硬核模式已激活：金手指已锁定。",

            ["CheatsNoneAdded"] = "尚未添加金手指。",

            ["CheatNamePlaceholder"] = "金手指名称",

            ["CheatCodePlaceholder"] = "代码 (GameShark / ActionReplay / GameGenie)",

            ["BtnAddCheatCode"] = "添加金手指代码",
            ["BtnAddToCheatCode"] = "添加到代码",
            ["FilterAllPlatforms"] = "全部平台",

            ["BootInitCore"] = "正在初始化核心与 3D 外壳...",

            ["BootCoreSkipHintFmt"] = "核心: {0} | 60 Hz | 点击跳过",

            ["SkinNoneUpper"] = "无外壳",

            ["SkinNoneLabel"] = "无外壳",

            ["HudSkinBtn"] = "3D 外壳",

            ["HudOverlayBtn"] = "按键覆盖层",

            ["HudRewindBtn"] = "倒带",

            ["HudFastForwardFmt"] = "快进 ({0:0.#}x)",

            ["HudFullscreenBtn"] = "全屏 (F11)",

            ["HudSaveStateBtn"] = "即时存档 (F5)",

            ["HudLoadStateBtn"] = "即时读档 (F8)",

            ["HudScreenshotBtn"] = "截图 (F12)",

            ["HudPauseBtn"] = "暂停 (Esc)",

            ["HudExitBtn"] = "退出",

            ["HudRumbleSuffix"] = " | 震动",

            ["HudRewindDone"] = "已倒带",

            ["HudScreenshotSavedFmt"] = "截图已保存: {0}",

            ["HudScreenshotErrFmt"] = "截图出错: {0}",

            ["PauseEscResume"] = "ESC - 继续游戏",

            ["PauseBtnResume"] = "继续游戏",

            ["PauseBtnRewind"] = "倒带",

            ["PauseBtnReset"] = "重置主机",

            ["PauseBtnExitLib"] = "返回游戏库",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS 硬核模式",

            ["PauseSaveBtn"] = "保存",

            ["PauseLoadBtn"] = "读取",

            ["PauseActivePlatFmt"] = "当前平台: {0}",

            ["PausePatchesTitle"] = "ROM 补丁",

            ["PauseApplyPatchBtn"] = "应用 IPS/UPS/BPS 补丁...",

            ["PausePickPatchTitle"] = "选择补丁文件 (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "金手指管理器",

            ["RamTapNewSearch"] = "点击“新建搜索”以创建内存快照",

            ["RamBtnNewSearch"] = "新建搜索",

            ["RamRegionLabel"] = "内存区域:",

            ["RamSizeLabel"] = "数值大小:",

            ["Ram8Bit"] = "8位 (1字节)",

            ["Ram16Bit"] = "16位 (2字节)",

            ["Ram32Bit"] = "32位 (4字节)",

            ["RamSearchValueHint"] = "搜索值",

            ["RamWriteValueHint"] = "写入值",

            ["RamSnapshotFmt"] = "快照已创建: {0} 个地址",

            ["RamEq"] = "等于",

            ["RamGt"] = "大于",

            ["RamLt"] = "小于",

            ["RamInc"] = "增加",

            ["RamDec"] = "减少",

            ["RamHitRowFmt"] = "{0}  |  当前值: {1} (0x{2:X})",

            ["RamBtnWrite"] = "写入",

            ["RamWroteFmt"] = "已将 {0} 写入地址 {1}",

            ["RamMatchesFmt"] = "找到匹配项: {0}",

            ["CoreConsoleReset"] = "主机已重置",

            ["CoreSlowdownHardcoreBlocked"] = "硬核模式下慢动作功能已禁用",

            ["CoreStepHardcoreBlocked"] = "硬核模式下单帧步进已禁用",

            ["CorePatchHardcoreBlocked"] = "硬核模式下游戏过程中禁止应用软补丁",

            ["CorePatchAppliedFmt"] = "已应用补丁: {0}",

            ["CoreStateSavedFmt"] = "状态已保存至槽位 {0}",

            ["CoreStateLoadedFmt"] = "已从槽位 {0} 读取状态",

            ["CoreLoadHardcoreBlocked"] = "硬核模式下禁止读取即时存档",

            ["CoreRewindHardcoreBlocked"] = "硬核模式下倒带功能已禁用",

            ["CoreLinkTimeoutFmt"] = "联机超时: {0}:{1}",

            ["CoreLinkActiveFmt"] = "联机已激活: {0}",

            ["CoreLinkErrorFmt"] = "联机错误 ({0}): {1}",

            ["CoreLinkDisconnected"] = "联机已断开",

            ["CoreRamHardcoreBlocked"] = "硬核模式下内存搜索器已禁用",

            ["CoreWriteRamHardcoreBlocked"] = "硬核模式下禁止写入内存",

            ["CoreHardcoreActivated"] = "已激活硬核模式：主机已重置，金手指与读档已禁用",

            ["CoreSwitchedCasual"] = "已切换至休闲模式（无需重置）",

            ["CoreAchFallbackFmt"] = "成就 #{0}",

            ["CoreChallengeFallbackFmt"] = "挑战 #{0}",

            ["CoreLbFallbackFmt"] = "排行榜 #{0}",

            ["CheatDefaultName"] = "作弊码",

            ["GpuBackendAuto"] = "自动 (Vulkan -> OpenGL/ANGLE -> 软件渲染，最低 OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "软件 Skia CPU (GPU 需 OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (最低 OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements：请在 设置 -> RetroAchievements 中登录",

            ["RaUiConnecting"] = "正在连接 retroachievements.org...",

            ["RaUiRefreshFailed"] = "个人资料刷新失败",

            ["RaUiTestingServer"] = "正在测试 RetroAchievements 服务器...",

            ["RaUiSyncingQueue"] = "正在同步离线队列...",

            ["RaUiSyncedQueueFmt"] = "已同步: {0} | 待上传: {1}",

            ["RaUiLibraryGamesHeader"] = "游戏库游戏 - 点击查看成就与排行榜",

            ["RaUiNoGames"] = "游戏库中暂无游戏。",

            ["RaUiPendingHash"] = "等待计算哈希",

            ["RaUiInspectBtn"] = "查看 ->",

            ["RaUiConnectedFmt"] = "已连接: {0}",

            ["RaUiNotConnected"] = "未连接（设置 -> RetroAchievements）",

            ["RaUiPointsSummaryFmt"] = "硬核: {0} 分  |  休闲: {1} 分  |  排名: #{2}  |  队列: {3}",

            ["RaUiPointsZero"] = "积分: 0 分",

            ["RaUiModeHardcoreLong"] = "模式: 硬核（读档、倒带、金手指、内存搜索、超频和慢动作已禁用）",

            ["RaUiModeCasualLong"] = "模式: 休闲（标准）",

            ["RaUiSignInFirst"] = "请先在设置中登录 RetroAchievements。",

            ["RaUiLoadingForGameFmt"] = "正在加载 {0} 的成就...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4} 分) | {5} 个排行榜",

            ["RaUiNoSetHashFmt"] = "未找到 {0}（哈希 {1}）的官方 RetroAchievements 成就集。",

            ["RaUiSelectedHeader"] = "已选游戏的成就与排行榜",

            ["RaUiSelectAnyHint"] = "选择或启动下方的游戏，查看硬核/休闲成就、易错过成就与排行榜。",

            ["RaUiNoLeaderboards"] = "此游戏暂无排行榜。",

            ["RaUiMissableTag"] = " [易错过]",

            ["RaUiChallengeTag"] = " [挑战触发]",

            ["RaBadgeLocked"] = "未解锁",

            ["RaBadgeHardcore"] = "硬核",

            ["RaBadgeCasual"] = "休闲",

            ["RaBannerHardcore"] = "RetroAchievements - 硬核",

            ["RaBannerCasual"] = "RetroAchievements - 休闲",

            ["RaTrophyUnlockedFmt"] = "成就解锁 [{0}] (+{1} 分)",

            ["RaChallengeManyFmt"] = "挑战已触发 ({0}): {1}",

            ["RaChallengeSingleFmt"] = "挑战已触发: {0}",

            ["RaLbBannerFmt"] = "排行榜: {0}",

            ["RaLbSubmittedFmt"] = "排行榜已提交: {0} ({1})",

            ["RaLbCanceledFmt"] = "排行榜已取消: {0}",

            ["RaSvcLoggedOut"] = "已退出 RetroAchievements 账号。",

            ["RaSvcCredsReq"] = "请输入 RetroAchievements 用户名和密码。",

            ["RaSvcConnectedFmt"] = "已连接: {0} | 硬核: {1} 分 | 休闲: {2} 分",

            ["RaSvcLoginError"] = "登录失败",

            ["RaSvcInvalidCreds"] = "凭据无效",

            ["RaSvcNetErrFmt"] = "RA 网络错误: {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} ms) - {1} | 硬核: {2} | 休闲: {3}",

            ["RaSvcTokenRejectedFmt"] = "令牌被拒绝 ({0} ms)",

            ["RaSvcReachableFmt"] = "服务器可达 ({0} ms) - 登录以跟踪成就",

            ["RaSvcErrFmt"] = "错误: {0}",

            ["RaSvcProfileUpdatedFmt"] = "个人资料已更新: {0} ({1} 分)",

            ["RaSvcGameFallbackFmt"] = "游戏 #{0}",

            ["RaSvcInsufficientData"] = "RetroAchievements 会话数据不足。",

            ["RaSvcHashNotFoundFmt"] = "未在 RetroAchievements 中找到哈希为 {0} 的游戏。",

            ["RaSvcRecognizedFmt"] = "已识别游戏 ({0})，正在等待 RA 服务器响应。",

            ["RaSvcCheckErrFmt"] = "RA 游戏检查错误: {0}",

            ["SgwMissingDownloadUrl"] = "缺少下载链接",

            ["SgwHtmlInsteadOfRom"] = "服务器返回了 HTML 而非 ROM 文件",

            ["SgwExtractingArchive"] = "正在解压归档...",

            ["SgwArchiveNoValidRom"] = "压缩包中不包含有效的 N64 / 64DD ROM",

            ["SgwStagedVerifyFailed"] = "已下载的 ROM 校验失败",

            ["SgwUnsafeDestName"] = "不安全的目标文件名",

            ["SgwMigratingSaves"] = "正在迁移存档...",

            ["SgwFinalVerifyFailed"] = "最终 ROM 校验失败",

            ["SgwInspectFailed"] = "无法检查已下载的 ROM",

            ["SgwUnexpectedRespFmt"] = "意外的响应类型: {0}",

            ["SgwDownloadingShort"] = "下载中...",

            ["StudioTitle"] = "分机种 3D 外壳与覆盖层工作室",

            ["StudioSubtitle"] = "为全部 7 个 N64 平台单独配置 3D 机身皮肤、按键样式与视频着色器。",

            ["StudioPickSkinFmt"] = "选择 {0} 的 3D 外壳",

            ["StudioSkinDimmingLong"] = "3D 外壳夜间调光（降低外壳与指示灯亮度）",

            ["StudioOverlayProfileFmt"] = "{0} 独立覆盖层与按键配置文件",

            ["StudioOverlayLayoutLabel"] = "覆盖层布局:",

            ["StudioBtnStyleLabel"] = "按键样式:",

            ["StudioOverlayOpacityLabel"] = "覆盖层不透明度:",

            ["StudioOverlayScaleLabel"] = "按键面板缩放:",

            ["StudioShowButtonsChk"] = "显示交互式按键面板",

            ["StudioShowShouldersChk"] = "显示平台专用按键 (64DD换面 / 麦克风 / 投币)",

            ["StudioSeparateABChk"] = "分离 A 与 B 按键",

            ["StudioAbSpacingLabel"] = "A / B 按键间距 (%):",

            ["StudioOverlayPreviewHdr"] = "覆盖层预览",

            ["StudioScreenShaderHdrFmt"] = "{0} 屏幕尺寸、位置与 RetroArch 着色器",

            ["StudioPresetInsideSkin"] = "3D 外壳内",

            ["StudioPresetMaxAspect"] = "最大（保持比例）",

            ["StudioPresetFullscreen"] = "全屏 (100%)",

            ["StudioPresetPixelPerfect"] = "点对点像素",

            ["StudioAutoHideSkinFs"] = "全屏时自动隐藏 3D 外壳",

            ["StudioCustomRectChk"] = "启用自定义屏幕尺寸和位置",

            ["StudioScreenW"] = "屏幕宽度 (%):",

            ["StudioScreenH"] = "屏幕高度 (%):",

            ["StudioScreenPosX"] = "X 位置 (中心 %):",

            ["StudioScreenPosY"] = "Y 位置 (中心 %):",

            ["StudioScreenRotLabel"] = "屏幕旋转:",

            ["StudioDeg0"] = "0 度",

            ["StudioDeg90"] = "90 度",

            ["StudioDeg180"] = "180 度",

            ["StudioDeg270"] = "270 度",

            ["StudioShaderOffBuiltin"] = "禁用（内置）",

            ["StudioShaderLabel"] = "RetroArch 着色器 (.slangp):",

            ["StudioResetGeoBtn"] = "重置屏幕几何布局",

            ["SetSearchNotFoundFmt"] = "未找到与 '{0}' 匹配的设置。",

            ["SetCpuCoresInfoFmt"] = "CPU 核心数: {0} | 64位系统: {1} | 推荐: {2}",

            ["SetHwAuto"] = "自动检测",

            ["SetSkipBios"] = "启动时跳过 BIOS 动画",

            ["SetRewindBlocked"] = "启用时间倒带（硬核模式下锁定）",

            ["SetRewindEnable"] = "倒带",

            ["SetRunAheadLabel"] = "输入提前帧 (Run-Ahead):",

            ["SetRewindBufLabel"] = "倒带缓冲区大小:",

            ["SetFastForwardLabel"] = "快进倍率:",
            ["SetRewindSpeedLabel"] = "倒带速度:",
            ["GamepadP1Label"] = "玩家 1",
            ["GamepadP2Label"] = "玩家 2",
            ["GamepadSwapPlayers"] = "互换玩家 1 / 玩家 2",
            ["GamepadConnectedFmt"] = "已连接 (手柄 #{0})",
            ["GamepadDisconnected"] = "未连接",

            ["SetSecBiosFiles"] = "64DD BIOS 文件 (可选)",

            ["SetSecVidScale"] = "内部分辨率缩放 (1x..4x)、超分算法与性能",

            ["SetVidInternalScale"] = "内部分辨率:",

            ["SetScale1xLong"] = "1x 原生 (320x240)",

            ["SetScale1xShort"] = "1x 原生",

            ["SetUpscalerNearestDesc"] = "邻近采样（无平滑）",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (对角线平滑)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (经典像素放大)",

            ["SetUpscalerMmpxDesc"] = "MMPX 锐利边缘",

            ["SetUpscalerLcdDesc"] = "LCD 子像素网格 HD",

            ["SetUpscalerCrtDesc"] = "CRT 扫描线 HD",

            ["SetCpuOverclockHardcore"] = "CPU 超频（硬核 100%）:",

            ["SetCpuOverclockLabel"] = "CPU 频率 (超频):",

            ["SetFrameSkipLabel"] = "跳帧:",

            ["SetFrameSkip0"] = "关闭 (0)",

            ["SetFrameSkip1"] = "1 帧",

            ["SetFrameSkip2"] = "2 帧",

            ["SetFrameSkip3"] = "3 帧",

            ["SetFrameSkip4"] = "4 帧",

            ["SetSecVidColor"] = "色彩校正、N64 调色板与过扫描",

            ["SetColorModesLabel"] = "色彩校正模式:",

            ["SetColorOff"] = "禁用（原始 RGB）",

            ["SetColorCurves"] = "精准曲线 (Correct Curves)",

            ["SetColorModBal"] = "现代均衡 (Modern Balanced)",

            ["SetColorModBoost"] = "现代增强 (Modern Boost)",

            ["SetColorReduce"] = "降低对比度",

            ["SetColorLow"] = "低对比度",

            ["SetColorModAcc"] = "现代精准 (Modern Accurate)",

            ["SetVideoFilterLabel"] = "过滤器:",

            ["SetAspectModeLabel"] = "屏幕缩放比例:",

            ["SetAspectKeep"] = "保持宽高比",

            ["SetAspectInt"] = "整数倍缩放（点对点）",

            ["SetAspectStretch"] = "拉伸填满视口",

            ["SetGhostingCheck"] = "LCD 矩阵残影:",

            ["SetBoot3dCheck"] = "启动游戏时显示 3D STORM 开场动画",

            ["SetDownloadingCovers"] = "正在下载缺失封面...",

            ["SetCoverCacheClearedFmt"] = "封面缓存已清除（{0} 个文件）",

            ["MpUiStatusFmt"] = "状态: {0}",

            ["MpUiActiveLineFmt"] = "模式: {0} | 玩家: {1} | 端口: {2} | 延迟: {3} ms",

            ["MpUiBannerDesc"] = "配置四人适配器、2号端口光枪、64DD自动插盘以及街机投币。",

            ["MpUiLinkModeLabel"] = "联机模式:",

            ["MpUiRoomNameLabel"] = "房间名称:",

            ["MpUiPortLabel"] = "端口 (Data / TCP):",

            ["MpUiConnectingFmt"] = "正在连接: {0}...",

            ["MpUiStartedFmt"] = "联机已启动: {0}",

            ["MpUiStartHint"] = "请先启动游戏或检查主机 IP 与端口",

            ["MpUiScanningLan"] = "正在扫描局域网 (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "发现 {0} 个局域网房间",

            ["MpUiNoRooms"] = "未发现活动局域网房间",

            ["MpUiJoinArrow"] = "加入 ->",

            ["AudSecDsp"] = "48000 Hz 音频管线、高通滤波与 6 声道混音器",

            ["AudHpLabel"] = "高通滤波器 (High-Pass):",

            ["AudHpOff"] = "禁用",

            ["AudHpAcc"] = "精准 (Accurate)",

            ["AudHpDc"] = "消除直流偏移 (Remove DC)",

            ["AudInterpLabel"] = "音频插值:",

            ["AudInterpNear"] = "邻近 (Nearest)",

            ["AudInterpLin"] = "线性插值 (Linear)",

            ["AudInterpHerm"] = "三次埃尔米特插值 (高音质)",

            ["AudDrcLabel"] = "动态速率控制 (DRC)",

            ["AudMuteLabel"] = "静音",

            ["AudMasterVolLabel"] = "主音量:",

            ["AudCh1"] = "声道 1: 主 AI 音频流 (PCM L/R)",

            ["AudCh2"] = "声道 2: RSP 语音合成",

            ["AudCh3"] = "声道 3: 音乐与音效",

            ["AudCh4"] = "声道 4: 环境与动态声场",

            ["AudCh5"] = "声道 5: DMA 采样缓冲",

            ["AudCh6"] = "声道 6: 混响与重低音",

            ["AudUiSoundsLabel"] = "STORM 界面反馈音效",
            ["AudStereoPanoramaTitle"] = "立体声全景",
            ["AudStereoPanoramaOff"] = "关闭",
            ["AudStereoPanoramaLevelFmt"] = "等级 {0} / 12",
            ["TvCalTitle"] = "电视校准",
            ["TvCalDesc"] = "模拟 CRT 雪花噪点与经典电视广播测试图集合",
            ["TvCalOpenBtn"] = "打开校准视图",
            ["TvCalBgToggle"] = "设为模拟器背景",
            ["TvCalHudHint"] = "左/右 - 切换测试图 | Enter/Space - HUD | Esc - 退出",
            ["TvModeOff"] = "关闭",
            ["TvModeWhiteSnow"] = "白雪花噪点",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "EBU 彩条",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "RCA 印第安人像",

            ["SetSecSkins"] = "分机种 3D 外壳与覆盖层",

            ["SetSkinDimLabel"] = "3D 外壳夜间调光",

            ["SetOpenStudioBtn"] = "打开带实时预览的 3D 外壳工作室",

            ["SetSecKeyboard"] = "键盘按键映射（点击按键以重新绑定）",

            ["KeyUpLabel"] = "方向键: 上",

            ["KeyDownLabel"] = "方向键: 下",

            ["KeyLeftLabel"] = "方向键: 左",

            ["KeyRightLabel"] = "方向键: 右",

            ["KeyALabel"] = "A 键",

            ["KeyBLabel"] = "B 键",

            ["KeyStartLabel"] = "Start 键",

            ["KeySelectLabel"] = "Select 键",

            ["KeyFfLabel"] = "快进",

            ["KeyRewindLabel"] = "倒带",

            ["SetPressKeyWait"] = "请按下任意键...",

            ["SetSecXinput"] = "XInput 手柄与卡带传感器",

            ["SetXinputStatusLabel"] = "XInput 状态:",

            ["SetXinputActive"] = "XInput 驱动已激活（请连接 Xbox 或兼容手柄）",

            ["SetXinputUnavail"] = "XInput 不可用",

            ["SetXinputRumble"] = "将卡带震动传递到 XInput 手柄",

            ["SetRtcSync"] = "使用电脑系统时间作为卡带实时时钟 (RTC)",

            ["SetTiltXLabel"] = "倾斜传感器 Tilt X:",

            ["SetGyroZLabel"] = "陀螺仪 Z 轴:",

            ["SetSecRaAccount"] = "RetroAchievements 账号（状态与积分）",

            ["SetRaNotLinked"] = "RetroAchievements 账号未连接",

            ["SetRaRankWord"] = "排名:",

            ["SetRaLoginDesc"] = "输入 RetroAchievements 用户名和密码以同步奖杯与积分",

            ["SetRaUserLabel"] = "用户名:",

            ["SetRaPassLabel"] = "密码（不保存）:",

            ["SetRaPassHint"] = "输入 RetroAchievements 密码",

            ["SetRaBtnSignIn"] = "登录 RetroAchievements",

            ["SetRaAuthorizing"] = "正在 retroachievements.org 进行认证...",

            ["SetRaBtnSignOut"] = "退出账号",

            ["SetRaHardcoreLong"] = "硬核模式（禁用读档、倒带、金手指、内存搜索、超频与慢动作）",

            ["SetRaConfirmTitleMsg"] = "在游戏中切换到硬核模式将完全重置主机，并禁用金手指、读档、倒带、内存搜索与超频。",

            ["SetBtnConfirmRestart"] = "确认并重启",

            ["SetRaRichPres"] = "Rich Presence 在线状态（硬核模式下始终开启）",

            ["SetRaEnableChk"] = "启用 RetroAchievements",

            ["SetRaEncoreChk"] = "重温模式 (重新触发已解锁成就)",

            ["SetRaUnofficialChk"] = "非官方成就",

            ["SetRaNotifPopupsChk"] = "游戏内解锁弹窗通知",

            ["SetRaLbEvalChk"] = "排行榜统计（硬核模式下始终开启）",

            ["SetRaLbPopupsChk"] = "显示排行榜弹窗提示",

            ["SetRaChallengeIndChk"] = "进度与挑战指示器",

            ["SetSecThemes9"] = "主题",

            ["SetSecAccents13"] = "主题强调色",

            ["SetAccentByTheme"] = "主题默认",

            ["SetSecFonts10"] = "界面字体 (10 种预设)",

            ["SetSecLangUpdater"] = "界面语言与自动更新 (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "应用语言:",

            ["SetAutoCheckUpdatesChk"] = "检查更新",

            ["SetBtnCheckUpdatesNow"] = "立即检查更新",

            ["SetSecAboutOpenSource"] = "关于与致谢",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - 100% 免费开源软件 (MPL-2.0)：无广告、无订阅、无遥测。",

            ["SetGithubSourceBtn"] = "GitHub 源代码",

            ["AboutCreditsBody"] = "模拟核心与插件: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\n界面与技术: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "着色器与滤镜库",

            ["ShaderCatAll"] = "全部",

            ["ShaderCatBuiltin"] = "内置",

            ["ShaderCatFeatured"] = "推荐",

            ["ShaderCatHandheld"] = "点阵 (LCD)",

            ["ShaderCatCrt"] = "CRT 显像管",

            ["ShaderCatPixel"] = "像素艺术",

            ["ShaderCatUpscale"] = "超分放大",

            ["ShaderCatAnalog"] = "模拟效果",

            ["ShaderCatCustom"] = "自定义",

            ["ShaderPreviewOriginal"] = "原图",

            ["ShaderPreviewAfter"] = "预览",

            ["ShaderPreviewSplit"] = "对比分割",

            ["ShaderPreviewModeAfter"] = "应用后",

            ["ShaderPreviewModeBefore"] = "应用前",

            ["ShaderSearchHint"] = "搜索着色器...",

            ["ShaderGalleryEmpty"] = "未找到匹配的着色器",

            ["BtnApply"] = "应用",

            ["UpdateModalMoveToBackground"] = "转到后台",

            ["StatsExportJson"] = "导出 JSON",

            ["StatsExportCsv"] = "导出 CSV",

            ["StatsExportedFmt"] = "统计已导出: {0}",

            ["AboutCreditsTitle"] = "致谢与开源组件",

            ["AudMuteFfLabel"] = "快进时静音",

            ["CheatValidationEmpty"] = "请输入金手指名称和代码。",

            ["CmdCycleThemeSub"] = "切换到下一个 STORM THEME（共 9 套）",

            ["CmdCycleThemeTitle"] = "切换主题",

            ["CommonDisabled"] = "已禁用",

            ["CommonEnabled"] = "已启用",

            ["DropImportSubAll"] = "支持 .nes、.fds、.unif、.unf、.dendy、.zip、.7z 及游戏文件夹",

            ["HudAudioMuted"] = "音频已静音",

            ["HudAudioUnmuted"] = "音频已恢复",

            ["HudExitFullscreenBanner"] = "退出全屏 (F11)",

            ["HudFpsOverlayOff"] = "FPS 悬浮层已隐藏",

            ["HudFpsOverlayOn"] = "FPS 悬浮层已显示",

            ["HudShakeBtn"] = "摇晃",

            ["HudSlotSelectedFmt"] = "已选择存档槽位 {0}",

            ["HudVolumeFmt"] = "音量: {0}%",

            ["KeyPowerLabel"] = "电源键",

            ["SetSkinEnable3d"] = "显示 3D 主机外壳 (默认关闭)",

            ["StudioShowTurboChk"] = "显示屏幕连发按钮 (TA / TB)",

            ["KeyTurboALabel"] = "连发 A (自动连按)",

            ["KeyTurboBLabel"] = "连发 B (自动连按)",

            ["SetTurboRateLabel"] = "连发速率:",
            ["SetAnalogDeadzoneLabel"] = "摇杆死区:",

            ["SetXinputXyTurbo"] = "将手柄 X / Y 键用作连发 A / B",

            ["SetRightStickSection"] = "手柄右摇杆映射",

            ["SetRsLeft"] = "右摇杆向左:",

            ["SetRsRight"] = "右摇杆向右:",

            ["SetRsUp"] = "右摇杆向上:",

            ["SetRsDown"] = "右摇杆向下:",

            ["RsActNone"] = "关闭",

            ["BezelSectionTitle"] = "屏幕边框与侧边艺术 (横竖屏自适应)",

            ["BezelThemeLabel"] = "边框样式:",

            ["StudioPickBezelFmt"] = "{0} 边框 (横/竖屏自适应)",

            ["BezelImportPngBtn"] = "导入 PNG 边框...",

            ["BezelDimmingSlider"] = "边框亮度:",

            ["BezelStyleNone"] = "无",

            ["BezelStyleHardwareArt"] = "硬件主机艺术",

            ["BezelStyleCartridge"] = "复古卡带",

            ["BezelStyleSuperBorder"] = "演播室相框",

            ["BezelStyleCyberArcade"] = "赛博街机",

            ["BezelStyleMuseumDark"] = "暗夜拉丝金属",

            ["BezelStyleRetroMagazine"] = "90年代复古",

            ["BezelStyleCustom"] = "自定义 PNG",

            ["StudioImportShaderBtn"] = "导入着色器 (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "命令面板 (Ctrl+K)",

            ["MenuTools"] = "工具",

            ["RomDetailsRaAccountRow"] = "账号:",

            ["RomDetailsRaLoadBtn"] = "加载成就",

            ["RomDetailsRaModeRow"] = "模式:",

            ["RomDetailsRaNoSessionHint"] = "点击“加载成就”以查看此游戏的成就列表和进度。",

            ["RomDetailsRaOpenHubBtn"] = "打开成就中心",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} 项成就 ({2}/{3} 积分)",

            ["RomDetailsTabAchievements"] = "成就",

            ["SetCloseToTrayChk"] = "关闭窗口时最小化到系统托盘",

            ["SetResetKeysDefaultBtn"] = "恢复默认按键",

            ["SetShowFpsOverlayChk"] = "显示 FPS 与帧时间悬浮层 (F3)",

            ["StatusAudioMuted"] = "静音",

            ["StatusGpuAuto"] = "GPU: 自动",

            ["StatusGpuDeviceLabel"] = "图形处理器",

            ["ThemeSubCyberpunk"] = "霓虹夜之城：亮黄与热粉",

            ["ThemeSubDark"] = "深岩赛博与青色",

            ["ThemeSubDay"] = "高对比浅色与海洋蓝",

            ["ThemeSubElemental"] = "矩阵翡翠与森林赛博",

            ["ThemeSubFantasy"] = "皇家金与深午夜蓝",

            ["ThemeSubMidnight"] = "暗紫晶与霓虹紫",

            ["ThemeSubNight"] = "纯黑 OLED 与电光青",

            ["ThemeSubStorm"] = "极光等离子与电光品红",

            ["ThemeSubWh40k"] = "帝国哥特金与暗钛",

            ["UpdateSourceAsk"] = "每次询问",

            ["ViewToggleLabel"] = "视图",

            ["NavNetplay"] = "外设",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "已发现的局域网房间",

            ["SetUpdateMirrorStatusFmt"] = "当前版本：{0}。镜像：GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "软核 (Softcore)",

            ["RaMetricHardcore2x"] = "硬核 (2倍积分)",

            ["MpTabSubtitle"] = "四人适配器、光枪、64DD磁碟及投币",

            ["SetScale2xLong"] = "2x 原生 (640x480)",

            ["SetScale3xLong"] = "3x 原生 (960x720)",

            ["SetScale4xLong"] = "4x 原生 (1280x960)",

            ["RendererApiInfoFormat"] = "设备 API: Vulkan {0} (最低 1.1) | OpenGL: {1} (最低 3.0)",

            ["RendererOpenGlDesc"] = "兼容老旧 GPU 与传统驱动 (最低 OpenGL 3.0)",

            ["RendererVulkanDesc"] = "默认高性能低开销 GPU 管线，支持自动回退 OpenGL (最低 Vulkan 1.0)",

            ["OptLiteDesc"] = "最低负载：禁用重度着色器、FSR 3 与插帧，适合老旧电脑",

            ["OptBalancedDesc"] = "兼顾 60 FPS 流畅度、回溯缓冲 (16 MB) 与清晰 LCD 画质",

            ["OptPerformanceDesc"] = "面向现代硬件的最高吞吐量，开启 1 帧 Run-Ahead 与完整 GPU 缩放",

            ["OptAccuracyDesc"] = "Hermite 音频插值与 24 MB 扩展回溯缓冲，追求最高精确度",

            ["StormCompilerModeBalancedDesc"] = "均衡的 VR4300/RDP 执行，帧步稳定且无画面伪影",

            ["StormCompilerModePerformanceDesc"] = "高速 RDP/RSP 渲染管线，在任意设备上实现高帧率",

            ["StormCompilerModeMaximumDesc"] = "完整 STORM COMPILER 管线：FastMem + SIMD + XOR 脏行与空闲优化",

            ["StormCompilerModeAuto"] = "自动 (自适应)",

            ["StormCompilerModeAutoDesc"] = "自动为此电脑和游戏选择最佳 STORM COMPILER 配置",

            ["StormCompilerModeCompatibility"] = "兼容性 (安全)",

            ["StormCompilerModeCompatibilityDesc"] = "安全的标量执行，不跳过空闲等待循环",

            ["StormCompilerModeUltra"] = "极致 (STORM COMPILER 最大)",

            ["StormCompilerModeUltraDesc"] = "全速 STORM COMPILER 管线: FastMem + SIMD SSE2 + XOR 优化",

            ["FilterNearestDesc"] = "无插值的原始锐利像素",

            ["FilterBilinearDesc"] = "柔和的线性纹理平滑",

            ["FilterLcdGridDesc"] = "经典点阵与像素网格效果",

            ["FilterRgbSubpixelDesc"] = "还原彩色 LCD 屏幕的真实 RGB 子像素排列",

            ["FilterXbrzLiteDesc"] = "轻量级像素画斜边平滑着色器",

            ["FilterCrtScanlinesDesc"] = "复古 CRT 扫描线与荧光效果",

            ["FilterSharpBilinearDesc"] = "清晰无模糊的整数对齐双线性缩放",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (EASU + RCAS 锐化)",

            ["FilterFsr3Desc"] = "AMD FSR 3 时域累积与 YCoCg + RCAS 锐化",

            ["FsrQuality0Desc"] = "完整 100% 原生分辨率时间抗锯齿，无降采样",

            ["FsrQuality1Desc"] = "80% 内部缩放 (1.25x) - 推荐的清晰度与流畅性能平衡",

            ["FsrQuality2Desc"] = "67% 内部缩放 (1.50x)，高清晰度与均衡 GPU 负载",

            ["FsrQuality3Desc"] = "59% 内部缩放 (1.70x)，兼顾锐度与稳定帧率",

            ["FsrQuality4Desc"] = "50% 内部缩放 (2.00x)，提升中端显卡帧率",

            ["FsrQuality5Desc"] = "33% 内部缩放 (3.00x)，为低配设备提供最高帧率",

            ["Depth3dMode0Desc"] = "标准 2D 画面输出，无景深视差",

            ["Depth3dMode1Desc"] = "前景与背景图层的动态视差分离",

            ["Depth3dMode2Desc"] = "红/青立体 3D 分离，适用于经典 3D 眼镜",

            ["Depth3dMode3Desc"] = "适用于 XR/VR 头显与 AR 眼镜的左右 3D 画面",

            ["SetAspectKeepDesc"] = "保持主机原始画面比例不变形",

            ["SetAspectIntDesc"] = "严格整数倍缩放，像素锐利无闪烁",

            ["SetAspectStretchDesc"] = "拉伸游戏画面以填满整个屏幕",

            ["FilterRusTranslations"] = "汉化/翻译",

            ["AboutDiagnosticsCopyBtn"] = "复制 GPU 与系统诊断信息",

            ["AboutDiagnosticsCopied"] = "诊断信息已复制到剪贴板",

            ["SetShowTouchTitle"] = "屏幕触控按键",

            ["SetHideTouchGamepadTitle"] = "连接手柄时自动隐藏触控",

            ["SetFfModeLabel"] = "快进模式",

            ["FfModeToggle"] = "开关切换 (按一次开启/关闭)",

            ["FfModeHold"] = "按住模式 (按住时持续加速)",

            ["KeyOpenMenu"] = "打开暂停菜单",

            ["KeyHoldFastForward"] = "快进 (按住)",

            ["KeyToggleTouch"] = "切换触控按键",

            ["KeyLockScreenView"] = "切换屏幕视图锁定",

            ["SetScreenViewLock"] = "锁定屏幕视图",

            ["StatsTabOverview"] = "概览",

            ["StatsTabAnalytics"] = "分析",

            ["StatsTabByGame"] = "按游戏",

            ["StatsSummaryFmt"] = "游戏数: {0} | 已游玩: {1} | 收藏: {2} | 总时长: {3}小时{4}分",

            ["StatsPlatformRowFmt"] = "{0}: {1}款 ({2}分钟)",

            ["NavStats"] = "统计",

            ["FilterRecentPlayed"] = "最近游玩",

            ["FilterUnplayed"] = "未游玩",

            ["FilterHasSaves"] = "有存档",

            ["UpdateHideBackground"] = "转入后台",

            ["StatsExportDoneFmt"] = "已导出统计: {0}",

            ["StatsTotalGames"] = "游戏总数",

            ["StatsTotalTime"] = "最近游玩",

            ["StatsTotalLaunches"] = "启动次数",

            ["StatsFavorites"] = "收藏",

            ["StatsMostPlayed"] = "最常游玩",

            ["ShaderPreviewBefore"] = "应用前",

            ["ShaderApplyBtn"] = "应用着色器",

            ["SetBiosFds"] = "64DD 磁碟机 BIOS (IPL.n64):",

            ["SetNesPalLabel"] = "Nintendo 64 色彩配置:",

            ["SetNesRegionLabel"] = "N64 制式与时序:",

            ["RegionAuto"] = "自动检测",

            ["SetRemoveSpriteLimit"] = "解除每行 8 精灵限制 (减少闪烁)",

            ["SetOverscanCrop"] = "裁剪过扫描边缘",

            ["SetShowTranslateBtnChk"] = "显示屏幕翻译按钮 (默认隐藏)",

            ["HudFdsFlipBtn"] = "磁碟翻面",

            ["HudFdsFlipDone"] = "已切换 64DD 磁碟面",

            ["HudFdsEjectBtn"] = "弹出 / 插入磁碟",

            ["HudFdsEjectDone"] = "已切换 64DD 磁碟进出状态",

            ["HudInsertCoinBtn"] = "投币",

            ["HudInsertCoinDone"] = "已投币",

            ["HudTranslateBtn"] = "翻译",

            ["HudTranslateReady"] = "屏幕翻译已就绪",

            ["KeyMicLabel"] = "麦克风 (VRU)",

            ["MpFourScoreLabel"] = "四人适配器 (Four Score):",

            ["MpFourScoreAuto"] = "自动",

            ["MpFourScoreOn"] = "开启 (4人模式)",

            ["MpFourScoreOff"] = "关闭 (2人模式)",

            ["MpZapperLabel"] = "Rumble Pak 光枪:",

            ["MpZapperAuto"] = "自动",

            ["MpZapperPort2"] = "端口 2 光枪",

            ["MpZapperOff"] = "禁用",

            ["MpFdsAutoInsert"] = "启动时自动插入 64DD A 面",

            ["MpStatusStandard"] = "标准双人手柄",

            ["MpStatusFourScore"] = "四人适配器已开启 (4人)",

            ["MpStatusZapper"] = "光枪已激活 (端口2)",

            ["SetSkinNesLabel"] = "N64 3D 机身:",

            ["SetSkinFamicomLabel"] = "Nintendo 64DD 3D 机身:",

            ["SetSkinFdsLabel"] = "Nintendo iQue Player 3D 机身:",

            ["SetSkinDendyLabel"] = "Seta Aleck 64 3D 机身:",

            ["SetSkinVsLabel"] = "Seta Aleck 64 3D 皮肤:",

            ["SetSkinPc10Label"] = "Seta Aleck 64 3D 机台:",

            ["SetSkinNmLabel"] = "N64 3D 套件:",

            ["StormCompilerModeLowLatency"] = "低延迟 (预执行)",

            ["StormCompilerModeLowLatencyDesc"] = "通过 Run-Ahead 预执行与快速 RDP 同步实现最低输入延迟",

            ["Np4HubTitle"] = "多人联机 (4种模式)",

            ["Np4ModeLocal"] = "本地",

            ["Np4ModeLan"] = "局域网",

            ["Np4ModeInternet"] = "互联网 (SGW)",

            ["Np4ModeLocalNet"] = "互联网链路隧道",

            ["Np4LocalDesc"] = "在一台设备上使用 P1/P2+ 控制器和本地外设共同游玩。",

            ["Np4LanDesc"] = "通过局域网 UDP 发现或 IP:端口创建或加入房间。",

            ["Np4InternetDesc"] = "通过 SGW 中继服务器创建或加入 6 位房间码。",

            ["Np4LocalNetDesc"] = "使用 SGW 房间码通过互联网转发本地联机数据包。",

            ["Np4RoomCodeLabel"] = "房间码",

            ["Np4RoomNameLabel"] = "房间名称",

            ["Np4PlayerNameLabel"] = "玩家昵称",

            ["Np4HostIpLabel"] = "主机 IP",

            ["Np4PortLabel"] = "端口",

            ["Np4BtnStartLocal"] = "启用本地多人",

            ["Np4BtnHostLan"] = "创建局域网",

            ["Np4BtnJoinLan"] = "连接 IP",

            ["Np4BtnScanLan"] = "扫描局域网",

            ["Np4BtnCreateRoom"] = "创建房间",

            ["Np4BtnJoinRoom"] = "输入码加入",

            ["Np4BtnListRooms"] = "刷新房间",

            ["Np4BtnDisconnect"] = "断开连接",

            ["Np4StatusIdle"] = "未连接",

            ["Np4StatusActiveFmt"] = "已连接: P{0} ({1}人, {2} ms)",

            ["Np4RoomsEmpty"] = "未找到活动房间。",

            ["Np4LanRoomsHeader"] = "已发现局域网房间",

            ["Np4SgwRoomsHeader"] = "SGW 互联网房间",

            ["Np4RoomCreatedFmt"] = "已创建房间: {0}",

            ["Np4RoomJoinedFmt"] = "已加入房间 {0} (P{1})",

            ["Np4ErrorFmt"] = "中继错误: {0}",

            ["Np4PacketsFmt"] = "发送 {0} / 接收 {1}",

            ["Np4LocalStarted"] = "本地多人已启用",

            ["SetSkinActiveLabel"] = "3D 主机外观:",

            ["SetN64RegionLabel"] = "N64 视频制式:",

            ["SetN64RdpLabel"] = "STORM CORE 图形模式:",

            ["SetN64CpuLabel"] = "CPU 核心模式:",

            ["SetN64ExpPak"] = "RDRAM 内存 (Expansion Pak):",

            ["SetN64RspLabel"] = "RSP 音频插件:",

            ["SetN64Ram4Mb"] = "4 MB (标准)",

            ["SetN64Ram8Mb"] = "8 MB (扩展卡)",

            ["SetN64FbEmulation"] = "帧缓冲模拟 (Framebuffer Emulation)",

            ["SetN64CopyColorLabel"] = "复制颜色至 RDRAM:",

            ["SetN64CopyColorOff"] = "关闭",

            ["SetN64CopyColorSync"] = "同步",

            ["SetN64CopyColorAsync"] = "异步",

            ["SetN64HwLighting"] = "硬件光照 (Hardware Lighting)",

            ["SetN64NativeResLabel"] = "原生分辨率倍率 (Native Res Factor):",

            ["SetN64NativeResOff"] = "关闭",

            ["SetN64CountPerOpLabel"] = "CountPerOp (指令周期数):",

            ["LeftHandedMode"] = "左手模式",

            ["SetBios64ddIpl"] = "64DD IPL BIOS (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "Aleck 64 BIOS (aleck64.zip):",

            ["HudDdFlipBtn"] = "翻转 64DD 磁盘面",

            ["HudDdFlipDone"] = "已切换 64DD 磁盘面",

            ["HudDdEjectBtn"] = "弹出 / 插入 64DD",

            ["HudDdEjectDone"] = "已切换 64DD 磁盘",

            ["SetDreamRegionLabel"] = "Dreamcast 区域:",

            ["SetDreamCable"] = "视频线缆模式:",

            ["SetDreamWidescreen"] = "16:9 宽屏补丁",

            ["SetDreamPerPixel"] = "逐像素 Alpha 排序",

            ["SetDreamVmuPip"] = "显示实时 VMU LCD 叠加层",

            ["SetBiosDcDir"] = "Dreamcast BIOS 文件夹:",

            ["SetBiosVmu"] = "VMU BIOS (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "切换下一张光盘",

            ["HudDiscNextDone"] = "已切换到下一张光盘",

            ["SettingsWindowTitle"] = "设置",
            ["SettingsRestoreDefaultsBtn"] = "恢复默认",
            ["ActionOk"] = "确定",
            ["RestoreDefaultsConfirmMsg"] = "已恢复默认设置",
            ["ViewModeGrid"] = "网格",
            ["ViewModeList"] = "列表",
            ["PlatformAllOption"] = "全部平台",
            ["SortByTitle"] = "按标题",
            ["SortByRecent"] = "最近游玩",
            ["SortByMostPlayed"] = "最常游玩",
            ["SortBySize"] = "按大小",
            ["StatusBarCustomize"] = "状态栏显示",
            ["StatusBarShowSpeed"] = "速度 (%)",
            ["StatusBarShowFps"] = "帧率 (FPS)",
            ["StatusBarShowFrametime"] = "帧时间 (ms)",
            ["StatusBarShowRam"] = "内存 (MB)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} 毫秒",
            ["StatusBarRamFmt"] = "{0} MB",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (性能模式)",
            ["SetN64RdpAccurate"] = "STORM CORE (周期精确)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (快速)",
            ["SetN64RspLle"] = "LLE (周期精确)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "缓存解释器",
            ["SetCpuPureInterp"] = "纯解释器",
            ["PakPortFmt"] = "控制器扩展包 (端口 {0}):",
            ["PakNone"] = "无",
            ["PakMemPak"] = "记忆卡 (Memory Pak)",
            ["PakRumble"] = "震动包 (Rumble Pak)",
            ["PakTransfer"] = "传输包 (Transfer Pak)",
            ["SkinN64Charcoal"] = "N64 炭灰版",
            ["SkinN64FuntasticGrape"] = "Funtastic 葡萄紫",
            ["SkinN64FuntasticIce"] = "Funtastic 冰蓝",
            ["SkinN64FuntasticJungle"] = "Funtastic 丛林绿",
            ["SkinN64FuntasticFire"] = "Funtastic 烈焰橙",
            ["SkinN64FuntasticWatermelon"] = "Funtastic 西瓜红",
            ["SkinN64FuntasticSmoke"] = "Funtastic 烟黑",
            ["SkinN64PikachuBlue"] = "皮卡丘 N64 蓝",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD 炭黑光驱版",
            ["SkinN64DdRandnetBlue"] = "64DD Randnet 蓝",
            ["SkinN64DdDevAmber"] = "64DD 开发机琥珀色",
            ["SkinN64DdFzeroRed"] = "64DD F-Zero 深红",
            ["SkinN64DdMarioArtist"] = "64DD 马力欧艺术家工作室",
            ["SkinN64DdBrushedTitanium"] = "64DD 拉丝钛金",
            ["SkinN64DdGoldEdition"] = "64DD 冠军金版",
            ["SkinN64DdTransparentCrystal"] = "64DD 透明水晶版",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "神游机 经典石板灰",
            ["SkinIqueGlacierWhite"] = "神游机 冰川白",
            ["SkinIqueJadeEmerald"] = "神游机 翡翠绿",
            ["SkinIqueCrimsonDragon"] = "神游机 赤龙版",
            ["SkinIqueCobaltBlue"] = "神游机 钴蓝版",
            ["SkinIqueCarbonPro"] = "神游机 碳纤维 Pro",
            ["SkinIqueGoldEdition"] = "神游机 黄金版",
            ["SkinIqueTransparentCrystal"] = "神游机 透明水晶版",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 街机红",
            ["SkinAleck64CyberNavy"] = "Aleck 64 赛博藏青",
            ["SkinAleck64NeoSteel"] = "Aleck 64 新锐钢灰",
            ["SkinAleck64AmberCrt"] = "Aleck 64 琥珀 CRT",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 翡翠街机框",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 午夜黑",
            ["SkinAleck64GoldEdition"] = "Aleck 64 黄金版",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 水晶街机框",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "云端",
            ["BtnDelete"] = "删除",
            ["ConfirmDeleteTitle"] = "从磁盘删除游戏?",
            ["ConfirmDeleteMsgFmt"] = "文件 \"{1}\" ({0}) 将从磁盘永久删除。您的存档将保留。",
            ["CtxDeleteGame"] = "删除游戏...",
            ["CtxOpenFolder"] = "打开所在文件夹",
            ["ErrDeleteCloudBlocked"] = "无法从磁盘删除 STORM GAMES WORLD 云端游戏。",
            ["OptSgwDirectPlay"] = "直接从 STORM GAMES WORLD 目录启动游戏 (无需手动下载)",
            ["SgwStreamLaunchingTitle"] = "正在从 STORM GAMES WORLD 加载游戏...",
            ["ToastGameDeletedFmt"] = "已从磁盘删除游戏: {0}",
            ["RemovableDrivesLabel"] = "可移动驱动器 (USB / microSD):",
        },

        ["ko"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "게임패드 단축키 (XInput)",
            ["KeySlotPrevLabel"] = "이전 슬롯",
            ["KeySlotNextLabel"] = "다음 슬롯",
            ["KeyVolUpLabel"] = "볼륨 높이기",
            ["KeyVolDownLabel"] = "볼륨 낮추기",
            ["SetPressGamepadWait"] = "버튼/스틱을 누르세요...",
            ["SetResetGamepadHotkeysBtn"] = "게임패드 단축키 초기화",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Nintendo 64 / Nintendo 64DD / Nintendo iQue Player / Seta Aleck 64 에뮬레이터",

            ["MenuFile"] = "파일",

            ["MenuEmulation"] = "에뮬레이션",

            ["MenuSkins"] = "스킨 및 오버레이",

            ["MenuSettings"] = "설정",

            ["MenuHelp"] = "도움말",

            ["MenuOpenRom"] = "게임 ROM 열기...",

            ["MenuScanFolder"] = "게임 폴더 추가...",

            ["MenuRescanLibrary"] = "라이브러리 다시 스캔",

            ["MenuExit"] = "종료",

            ["MenuResume"] = "계속하기",

            ["MenuPause"] = "일시정지",

            ["MenuReset"] = "콘솔 재시작",

            ["MenuQuickSave"] = "빠른 저장",

            ["MenuQuickLoad"] = "빠른 불러오기",

            ["MenuCheckUpdates"] = "업데이트 확인...",

            ["MenuAbout"] = "STORM N64 정보",

            ["LaunchGame"] = "게임 실행",

            ["ActionClose"] = "닫기",

            ["ActionCancel"] = "취소",

            ["TrayReady"] = "준비됨",

            ["TrayOpenWindow"] = "메인 창 열기",

            ["TrayContinue"] = "게임 계속하기",

            ["TrayPause"] = "에뮬레이션 일시정지",

            ["TraySettings"] = "설정",

            ["TrayExit"] = "종료",

            ["SettingsSavedMsg"] = "설정이 저장되었습니다",

            ["SearchLibraryPlaceholder"] = "라이브러리에서 게임 검색...",

            ["SearchSettingsPlaceholder"] = "설정 검색...",

            ["SaveSettingsBtn"] = "설정 저장",

            ["TabCoreOpt"] = "시스템",

            ["TabVideo"] = "비디오",

            ["TabCoversBadges"] = "라이브러리 및 커버",

            ["TabMultiplayer"] = "주변기기 (4P / 재퍼 / 64DD)",

            ["TabAudio"] = "오디오",

            ["TabSkins"] = "3D 스킨 및 오버레이",

            ["TabInput"] = "입력",

            ["TabRA"] = "RetroAchievements",

            ["TabThemes"] = "일반",

            ["SecCoversTitle"] = "표지 소스 (기본 꺼짐)",

            ["SecBadgesTitle"] = "게임 카드 배지",

            ["OptLibretroCovers"] = "Libretro 커버 이미지 표시 (N64 / FC / 64DD)",

            ["OptRaCovers"] = "RetroAchievements 배지 (ROM 해시 기준)",

            ["OptPlatformBadge"] = "플랫폼 배지 표시 (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "지역 배지 표시 (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "하드웨어 배지 표시 (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "RetroAchievements 트로피 배지 표시",

            ["BtnClearCoverCache"] = "표지 캐시 지우기",

            ["BtnFetchCoversNow"] = "누락된 표지 지금 받기",

            ["OptProfileTitle"] = "성능 모드",

            ["OptLite"] = "라이트 (구형 PC / 절전)",

            ["OptBalanced"] = "균형 (권장)",

            ["OptPerformance"] = "고성능 (최신 PC)",

            ["OptAccuracy"] = "고정밀도 (사이클 정확)",

            ["MpSectionTitle"] = "N64 주변기기 및 협동: 4P 어댑터 / 재퍼 / 64DD",

            ["MpDisconnected"] = "연결 끊김",

            ["MpModeLoopback"] = "로컬 루프백 링크",

            ["MpBtnConnect"] = "시작 / 연결",

            ["MpBtnDisconnect"] = "연결 해제",

            ["MpBtnScanLan"] = "LAN / Wi-Fi 방 검색",

            ["RaCenterTitle"] = "RETROACHIEVEMENTS 허브",

            ["RaTestConn"] = "연결 테스트",

            ["RaRefreshProfile"] = "프로필 및 포인트 새로고침",

            ["RaSyncQueue"] = "오프라인 대기열 동기화",

            ["RaAccountSettings"] = "계정 및 로그인",

            ["RaOpenWeb"] = "RetroAchievements.org에서 열기",

            ["RaFilterAll"] = "전체",

            ["RaFilterUnlocked"] = "달성",

            ["RaFilterLocked"] = "미달성",

            ["RaFilterMissable"] = "놓칠 수 있음",

            ["RaFilterLeaderboards"] = "리더보드",

            ["PauseBadge"] = "일시정지",

            ["PauseTabSlots"] = "저장 슬롯 (10)",

            ["PauseTabSkins"] = "스킨 및 오버레이",

            ["PauseTabVideo"] = "비디오 및 성능",

            ["PauseTabAudio"] = "오디오 믹서",

            ["PauseTabLink"] = "멀티 / 링크",

            ["PauseTabSensors"] = "센서 및 코어",

            ["PauseTabRam"] = "RAM 검색",

            ["PauseExitLib"] = "라이브러리로 나가기",

            ["UpdateCheckingTitle"] = "업데이트 확인 중...",

            ["UpdateCheckingSubtitle"] = "GitHub Releases API (ReiKatari/STORM_N64) 및 STORM GAMES WORLD 미러를 확인하는 중...",

            ["UpdateAvailableTitle"] = "업데이트 가능",

            ["UpdateCurrentLabel"] = "현재",

            ["UpdateNewLabel"] = "신규",

            ["UpdateWhatsNewLabel"] = "새로운 기능:",

            ["UpdateNowBtn"] = "지금 업데이트",

            ["UpdateRemindLaterBtn"] = "나중에 알림",

            ["UpdateSkipVersionBtn"] = "이 버전 건너뛰기",

            ["UpdateOpenPageBtn"] = "릴리스 페이지 열기",

            ["UpdatePreparing"] = "다운로드 준비 중...",

            ["UpdateUpToDateTitle"] = "최신 버전입니다",

            ["UpdateUpToDateMsg"] = "최신 버전 STORM N64 {0}을(를) 사용 중입니다 (출처: {1}).",

            ["UpdateErrorTitle"] = "업데이트 확인 오류",

            ["UpdateErrorDefault"] = "업데이트 정보를 가져올 수 없습니다.",

            ["UpdateErrorDownload"] = "업데이트 파일 다운로드 또는 무결성 검증에 실패했습니다.",

            ["UpdateRetryBtn"] = "다시 시도",

            ["UpdateOkBtn"] = "확인",

            ["UpdateSizeMbFmt"] = "{0:F1} MB",

            ["UpdateSpeedMbFmt"] = "{0:F1} MB/s",

            ["RomFoldersTitle"] = "ROM 폴더 (게임 라이브러리)",

            ["RomFoldersDesc"] = "기본 내장 roms 폴더와 표준 디렉터리도 자동으로 스캔됩니다.",

            ["BtnAddFolder"] = "ROM 폴더",

            ["BtnRemoveFolder"] = "제거",

            ["RomFoldersEmpty"] = "사용자 지정 ROM 폴더가 아직 추가되지 않았습니다.",

            ["BtnBrowse"] = "찾아보기",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "FSR 품질 프리셋:",

            ["FsrQuality0"] = "네이티브 AA (100%)",

            ["FsrQuality1"] = "슈퍼 품질 (80%)",

            ["FsrQuality2"] = "품질 (67%)",

            ["FsrQuality3"] = "균형 (59%)",

            ["FsrQuality4"] = "성능 (50%)",

            ["FsrQuality5"] = "울트라 성능 (33%)",

            ["FsrSharpnessLabel"] = "FSR RCAS 선명도:",

            ["Depth3dSection"] = "3D 깊이, 효과 및 색상",

            ["Depth3dModeLabel"] = "3D 깊이 모드:",

            ["Depth3dMode0"] = "끔",

            ["Depth3dMode1"] = "3D 패럴랙스 (창 깊이)",

            ["Depth3dMode2"] = "입체 3D 애너글리프 (적 / 청록)",

            ["Depth3dMode3"] = "입체 3D 사이드 바이 사이드 (XR / VR)",

            ["Depth3dStrengthLabel"] = "3D 깊이 강도:",

            ["FrameGenToggle"] = "프레임 생성 (60 -> 120 FPS)",

            ["FrameGenNote"] = "120 Hz 디스플레이용 선택형 중간 프레임 보간 (+약 16.7 ms 입력 지연). RetroAchievements Hardcore 호환.",

            ["GpuRendererLabel"] = "렌더러:",

            ["GpuMinReqLabel"] = "최소 사양: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "카탈로그",

            ["NavLibrary"] = "라이브러리",

            ["NavFavorites"] = "즐겨찾기",

            ["NavRecent"] = "최근 게임",

            ["NavSkins"] = "3D 스킨",

            ["NavAchievements"] = "도전 과제",

            ["NavSettings"] = "설정",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "공식 Nintendo 64 / Nintendo 64DD / Nintendo iQue Player / Seta Aleck 64 게임 및 번역 카탈로그",

            ["CatalogSearchPlaceholder"] = "카탈로그에서 게임 및 번역 검색...",

            ["CatalogRefreshBtn"] = "새로고침",

            ["CatalogFolderLabel"] = "다운로드 폴더:",

            ["CatalogRegionAll"] = "모든 지역",
            ["CatalogSourceInstalled"] = "설치됨",
            ["CatalogSourceOtherTeams"] = "기타 번역팀",
            ["HudRewindSpeedFmt"] = "되감기 ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "되감기",
            ["HudFfSpeedTitle"] = "배속",
            ["HudFfMaxLabel"] = "최대",
            ["HudRewindEmpty"] = "되감을 프레임이 없습니다",
            ["CatalogFilterAll"] = "전체",

            ["CatalogFilterTranslations"] = "번역",

            ["CatalogFilterUpdatesFmt"] = "업데이트 ({0})",

            ["CatalogDownloadBtn"] = "다운로드",

            ["CatalogUpdateFmt"] = "업데이트 ({0} -> {1})",

            ["CatalogUpdateBtn"] = "업데이트",

            ["CatalogTranslateBtn"] = "번역 다운로드 (RUS)",

            ["CatalogInstalledBadge"] = "설치됨",

            ["CatalogUpdateTooltip"] = "모든 세이브 (.sav), 상태 저장, .raprog, 치트 및 즐겨찾기가 자동으로 마이그레이션되고 이전 파일은 삭제됩니다.",

            ["CatalogCancelBtn"] = "취소",

            ["CatalogEmptyMsg"] = "게임을 찾을 수 없습니다. 새로고침을 누르거나 필터를 변경하세요.",

            ["CatalogLoadingMsg"] = "STORM GAMES WORLD 카탈로그 불러오는 중...",

            ["CatalogDownloadingFmt"] = "다운로드 중: {0}",

            ["CatalogDoneMsgFmt"] = "완료: {0}",

            ["BtnUpdateFromSgw"] = "STORM GAMES WORLD에서 업데이트",

            ["BadgeUpdatePrefix"] = "업뎃",

            ["UpdateSourceLabel"] = "다운로드 소스",

            ["DefaultUpdateSourceSetting"] = "기본 업데이트 소스:",

            ["AutoCheckGameUpdatesSetting"] = "백그라운드 게임 및 번역 업데이트 확인 (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "세이브 (.sav), 상태 저장, 치트 및 즐겨찾기가 자동으로 이전됩니다.",

            ["CatalogMetaTitle"] = "게임 제목:",

            ["CatalogMetaRegion"] = "지역:",

            ["CatalogMetaVersion"] = "버전:",

            ["CatalogMetaCodeName"] = "코드명:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "번역팀:",

            ["CatalogMetaTranslationVersion"] = "번역 버전:",

            ["CatalogMetaSize"] = "파일 크기:",

            ["CatalogNotesShow"] = "번역 노트 보기",

            ["CatalogNotesHide"] = "번역 노트 숨기기",

            ["CatalogHttp404Error"] = "서버에 파일이 없거나 일시적으로 사용할 수 없습니다 (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "STORM GAMES WORLD에 {0}개의 게임 업데이트가 있습니다",

            ["CatalogBannerOpenUpdates"] = "확인",

            ["CatalogReasonRusAvailable"] = "러시아어 번역 사용 가능",

            ["CatalogReasonTransUpdate"] = "번역 업데이트 사용 가능",

            ["CatalogReasonNewVersion"] = "새 ROM 버전 사용 가능",

            ["CatalogTransTypeTextAndTextures"] = "텍스트 및 텍스처",

            ["CatalogTransTypeTextOnly"] = "텍스트만",

            ["CatalogTransTypeTextAndVoice"] = "텍스트 및 음성",

            ["CatalogTransTypeFull"] = "완전 번역",

            ["CatalogTransTypeVoice"] = "음성",

            ["CatalogTransTypeSubtitles"] = "자막",

            ["FsrInterlockLiteBanner"] = "라이트(구형 PC) 프로필 활성 - AMD FSR 3 및 프레임 생성(60 -> 120 FPS)이 잠겨 있습니다",

            ["FsrInterlockSwitchBalancedBtn"] = "균형 프로필로 전환",

            ["FsrInterlockShaderBanner"] = "사용자 지정 셰이더 활성 (.slangp: {0}) - 내장 AMD FSR 비활성화됨",

            ["FsrInterlockResetShaderBtn"] = "셰이더 초기화 (.slangp)",

            ["FsrInterlockActiveFsr1"] = "활성: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "활성: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "프레임 생성 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "선명도와 품질 프리셋을 설정하려면 AMD FSR 1 또는 AMD FSR 3 필터를 선택하세요",

            ["FsrInterlockRequiresFsrHint"] = "AMD FSR 1 또는 AMD FSR 3 선택 시에만 사용 가능",

            ["FsrInterlockControlsShaderDisabled"] = "비활성화됨: 사용자 지정 .slangp 셰이더가 활성 상태입니다",

            ["FsrInterlockFrameGenLockReason"] = "라이트(구형 PC) 프로필에서 잠겨 있습니다. 60 -> 120 FPS를 사용하려면 균형으로 전환하세요.",

            ["FsrInterlockFsr3LockHint"] = "라이트 프로필에서는 AMD FSR 3이 잠겨 있습니다(Bilinear 또는 AMD FSR 1 사용).",

            ["FsrInterlockFsr3RejectedMsg"] = "라이트 프로필에서는 AMD FSR 3을 사용할 수 없어 Bilinear로 되돌렸습니다.",

            ["FsrInterlockLockedTag"] = "잠김",

            ["ModFilterAll"] = "모든 모드",

            ["SystemLcdFilterLabel"] = "시스템 LCD 필터:",

            ["UpscalingAlgorithmLabel"] = "업스케일링 알고리즘:",

            ["FilterNearest"] = "없음 (Nearest)",

            ["FilterBilinear"] = "선형",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "LCD 서브픽셀",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "스캔라인",

            ["FilterSharpBilinear"] = "선명한 이중선형",

            ["UnitMb"] = "MB",

            ["UnitKb"] = "KB",

            ["UnitBytes"] = "바이트",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "프레임",

            ["UnitPts"] = "점",

            ["CommonError"] = "오류",

            ["SizeMbFmt"] = "{0:0.1} MB",

            ["SizeKbFmt"] = "{0:0} KB",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} MB",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "준비됨",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "통합 STORM N64 코어 준비됨",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "설정이 저장되었습니다",

            ["UiSelectOrDropRom"] = "라이브러리에서 게임을 선택하거나 ROM 파일을 창에 드롭하세요",

            ["UiLaunchFailedFmt"] = "{0} 실행 실패",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3}점)",

            ["UiUnsupportedFileFmt"] = "지원되지 않거나 손상된 파일: {0}",

            ["MainCoresVersionFmt"] = "통합 STORM N64 코어 | storm_n64_core 버전: {0}",

            ["AboutOpenSourceDesc"] = "100% 무료 오픈소스 소프트웨어 (MPL-2.0): 광고, 구독, 원격 측정 없음.",

            ["PrivacyPolicyLink"] = "개인정보 처리방침",

            ["ThirdPartyLicensesLink"] = "타사 라이선스",

            ["DialogRomFilterName"] = "Nintendo 64 / Nintendo 64DD / Nintendo iQue Player / Seta Aleck 64 ROM",

            ["BentoHardwareHeader"] = "활성 코어 및 3D 스킨",

            ["BentoCoreNotLoaded"] = "코어 로드되지 않음",

            ["BentoCoresPrefix"] = "코어:",

            ["SetSecStormCoreCompiler"] = "STORM CORE & STORM COMPILER",

            ["SetEnableStormCompiler"] = "STORM COMPILER 사용 (VR4300/RDP 가속 + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "STORM COMPILER 모드:",

            ["StormCompilerModeBalanced"] = "균형",

            ["StormCompilerModePerformance"] = "성능",

            ["StormCompilerModeMaximum"] = "최대 (권장)",

            ["StormCompilerOffLabel"] = "끔 (Scalar)",

            ["BentoCompilerPrefix"] = "컴파일러:",

            ["SetSecPerformanceTiming"] = "성능, 타이밍 및 되감기",

            ["SetSecCoreBios"] = "콘솔 지역 및 64DD 디스크",

            ["BentoConfigureSkinsBtn"] = "3D 스킨 및 오버레이 설정",

            ["HeroViewFullCoverTip"] = "전체 화면으로 표지 보기",

            ["HeroEmptyTitle"] = "라이브러리에서 게임을 선택하거나 ROM을 드롭하세요",

            ["HeroDesc"] = "Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64, 3D 스킨 및 IPS/UPS/BPS 패치 지원.",

            ["HeroLaunchGame"] = "게임 실행",

            ["HeroGameDetails"] = "게임 세부정보",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - 실행 준비 완료",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = ".z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z 파일을 드롭하거나 폴더를 선택하세요.",

            ["HeroMetaFmt"] = "코드: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "실행 횟수: {0} | 표지를 클릭하여 크게 보기.",

            ["HeroPlaysNoCoverFmt"] = "실행 횟수: {0} | 치트 및 세이브 설정은 게임 세부정보에서 여세요.",

            ["FilterAll"] = "모든 게임",

            ["FilterFavorites"] = "즐겨찾기",

            ["FilterWithAchievements"] = "도전 과제",

            ["ViewTable"] = "테이블",

            ["ViewGrid"] = "그리드",

            ["PickRomFolderTitle"] = "Nintendo 64 / Nintendo 64DD / Nintendo iQue Player / Seta Aleck 64 게임 폴더 선택",

            ["FolderAddedFmt"] = "폴더 추가됨: {0}",

            ["ColPlatform"] = "플랫폼",

            ["ColGameTitle"] = "게임 제목",

            ["ColRegion"] = "지역",

            ["ColCode"] = "코드",

            ["ColSize"] = "크기",

            ["ColPlays"] = "실행 횟수",

            ["ColLastPlayed"] = "최근 실행",

            ["InspectorTitle"] = "카트리지 정보",

            ["InspectorSelectGame"] = "게임 선택",

            ["InspectorQuickSlots"] = "빠른 저장 슬롯 (1..4)",

            ["InspectorSystemProfile"] = "시스템 프로필",

            ["InspectorActiveCore"] = "활성 코어:",

            ["InspectorSkin"] = "3D 스킨:",

            ["InspectorOverlay"] = "오버레이:",

            ["InspectorBtnProps"] = "속성",

            ["InspectorBtnCheats"] = "치트",

            ["InspectorBtnSaves"] = "세이브",

            ["InspectorSelectInList"] = "목록에서 게임을 선택하세요",

            ["SlotEmptyWord"] = "비어 있음",

            ["SlotNumberFmt"] = "슬롯 {0}",

            ["SlotEmptyLabel"] = "빈 슬롯",

            ["CmdSearchHint"] = "명령어나 게임 제목 입력...",

            ["CmdEscHint"] = "ESC를 눌러 닫기",

            ["CmdLaunchTitle"] = "선택한 게임 실행",

            ["CmdLaunchSub"] = "선택한 Nintendo 64 / Nintendo 64DD / Nintendo iQue Player / Seta Aleck 64 ROM 즉시 실행",

            ["CmdSkinsTitle"] = "3D 스킨 및 오버레이",

            ["CmdSkinsSub"] = "7개 N64 플랫폼용 70종 3D 스킨 및 버튼",

            ["CmdSettingsTitle"] = "설정 열기",

            ["CmdSettingsSub"] = "통합 STORM N64 코어, 비디오 필터, 오디오 믹서 및 입력",

            ["CmdRescanTitle"] = "게임 폴더 다시 스캔",

            ["CmdRescanSub"] = ".z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z 파일 검색",

            ["CmdCheckUpdatesTitle"] = "업데이트 확인",

            ["CmdCheckUpdatesSub"] = "GitHub 및 STORM GAMES WORLD 미러 확인",

            ["CoverAutoLoading"] = "Libretro Thumbnails에서 표지 불러오는 중...",

            ["CoverAutoDisabled"] = "표지 자동 다운로드가 꺼져 있습니다. '표지 다운로드'를 누르세요.",

            ["CoverDownloadBtn"] = "표지 다운로드",

            ["CoverRefreshBtn"] = "표지 새로고침",

            ["CoverSearching"] = "표지 검색 중...",

            ["CoverNotFoundLibretro"] = "Libretro Thumbnails에서 표지를 찾을 수 없습니다.",

            ["DropImportTitle"] = "파일을 놓아 실행 및 가져오기",

            ["DropImportSub"] = ".z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z 및 게임 폴더 지원",

            ["RomDetailsTabInfo"] = "카트리지 정보",

            ["RomDetailsTabSaves"] = "저장 (10 슬롯)",

            ["RomFieldTitle"] = "게임 제목:",

            ["RomFieldFile"] = "파일:",

            ["RomFieldExtension"] = "확장자:",

            ["RomFieldPlatform"] = "플랫폼:",

            ["RomFieldHeader"] = "ROM 헤더:",

            ["RomFieldCode"] = "게임 코드:",

            ["RomFieldRegion"] = "지역:",

            ["RomFieldSize"] = "크기:",

            ["RomFieldRaHash"] = "RetroAchievements 해시:",

            ["RomFieldSavSave"] = "배터리 세이브 (.sav):",

            ["RomFieldSavSize"] = ".sav 크기:",

            ["RomSavNotCreated"] = "아직 생성되지 않음",

            ["CheatsHardcoreLocked"] = "RetroAchievements 하드코어 활성: 치트가 잠겼습니다.",

            ["CheatsNoneAdded"] = "추가된 치트가 없습니다.",

            ["CheatNamePlaceholder"] = "치트 이름",

            ["CheatCodePlaceholder"] = "코드 (GameShark / ActionReplay / GameGenie)",

            ["BtnAddCheatCode"] = "치트 코드 추가",
            ["BtnAddToCheatCode"] = "코드에 추가",
            ["FilterAllPlatforms"] = "모든 플랫폼",

            ["BootInitCore"] = "코어 및 3D 스킨 초기화 중...",

            ["BootCoreSkipHintFmt"] = "코어: {0} | 60 Hz | 클릭하여 건너뛰기",

            ["SkinNoneUpper"] = "스킨 없음",

            ["SkinNoneLabel"] = "스킨 없음",

            ["HudSkinBtn"] = "3D 스킨",

            ["HudOverlayBtn"] = "버튼 오버레이",

            ["HudRewindBtn"] = "되감기",

            ["HudFastForwardFmt"] = "빨리 감기 ({0:0.#}x)",

            ["HudFullscreenBtn"] = "전체 화면 (F11)",

            ["HudSaveStateBtn"] = "저장 (F5)",

            ["HudLoadStateBtn"] = "불러오기 (F8)",

            ["HudScreenshotBtn"] = "스크린샷 (F12)",

            ["HudPauseBtn"] = "일시정지 (Esc)",

            ["HudExitBtn"] = "종료",

            ["HudRumbleSuffix"] = " | 진동",

            ["HudRewindDone"] = "되감기 완료",

            ["HudScreenshotSavedFmt"] = "스크린샷 저장됨: {0}",

            ["HudScreenshotErrFmt"] = "스크린샷 오류: {0}",

            ["PauseEscResume"] = "ESC - 계속하기",

            ["PauseBtnResume"] = "계속하기",

            ["PauseBtnRewind"] = "되감기",

            ["PauseBtnReset"] = "재시작",

            ["PauseBtnExitLib"] = "라이브러리로 나가기",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS 하드코어",

            ["PauseSaveBtn"] = "저장",

            ["PauseLoadBtn"] = "불러오기",

            ["PauseActivePlatFmt"] = "활성 플랫폼: {0}",

            ["PausePatchesTitle"] = "ROM 패치",

            ["PauseApplyPatchBtn"] = "IPS/UPS/BPS 패치 적용...",

            ["PausePickPatchTitle"] = "패치 파일 선택 (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "치트 관리자",

            ["RamTapNewSearch"] = "'새 검색'을 클릭해 RAM 스냅샷을 만드세요",

            ["RamBtnNewSearch"] = "새 검색",

            ["RamRegionLabel"] = "메모리 영역:",

            ["RamSizeLabel"] = "값 크기:",

            ["Ram8Bit"] = "8비트 (1바이트)",

            ["Ram16Bit"] = "16비트 (2바이트)",

            ["Ram32Bit"] = "32비트 (4바이트)",

            ["RamSearchValueHint"] = "검색 값",

            ["RamWriteValueHint"] = "쓰기 값",

            ["RamSnapshotFmt"] = "스냅샷 생성: {0}개 주소",

            ["RamEq"] = "같음",

            ["RamGt"] = "큼",

            ["RamLt"] = "작음",

            ["RamInc"] = "증가",

            ["RamDec"] = "감소",

            ["RamHitRowFmt"] = "{0}  |  현재 값: {1} (0x{2:X})",

            ["RamBtnWrite"] = "쓰기",

            ["RamWroteFmt"] = "{1}에 {0} 쓰기 완료",

            ["RamMatchesFmt"] = "일치 항목: {0}",

            ["CoreConsoleReset"] = "콘솔이 재설정되었습니다",

            ["CoreSlowdownHardcoreBlocked"] = "하드코어 모드에서는 슬로우 모션이 비활성화됩니다",

            ["CoreStepHardcoreBlocked"] = "하드코어 모드에서는 프레임 단위 진행이 비활성화됩니다",

            ["CorePatchHardcoreBlocked"] = "하드코어 모드에서는 게임 중 패치 적용이 비활성화됩니다",

            ["CorePatchAppliedFmt"] = "패치 적용됨: {0}",

            ["CoreStateSavedFmt"] = "슬롯 {0}에 상태 저장됨",

            ["CoreStateLoadedFmt"] = "슬롯 {0}에서 상태 불러옴",

            ["CoreLoadHardcoreBlocked"] = "하드코어 모드에서는 상태 불러오기가 비활성화됩니다",

            ["CoreRewindHardcoreBlocked"] = "하드코어 모드에서는 되감기가 비활성화됩니다",

            ["CoreLinkTimeoutFmt"] = "링크 시간 초과: {0}:{1}",

            ["CoreLinkActiveFmt"] = "링크 활성: {0}",

            ["CoreLinkErrorFmt"] = "링크 오류 ({0}): {1}",

            ["CoreLinkDisconnected"] = "링크 연결 해제됨",

            ["CoreRamHardcoreBlocked"] = "하드코어 모드에서는 RAM 검색이 비활성화됩니다",

            ["CoreWriteRamHardcoreBlocked"] = "하드코어 모드에서는 메모리 쓰기가 비활성화됩니다",

            ["CoreHardcoreActivated"] = "하드코어 활성화: 콘솔 재설정, 치트 및 불러오기 비활성화",

            ["CoreSwitchedCasual"] = "캐주얼 모드로 전환됨 (재설정 없음)",

            ["CoreAchFallbackFmt"] = "업적 #{0}",

            ["CoreChallengeFallbackFmt"] = "챌린지 #{0}",

            ["CoreLbFallbackFmt"] = "리더보드 #{0}",

            ["CheatDefaultName"] = "치트",

            ["GpuBackendAuto"] = "자동 (Vulkan -> OpenGL/ANGLE -> 소프트웨어, 최소 OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "소프트웨어 Skia CPU (GPU는 OpenGL 3.0 / Vulkan 1.0 필요)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (최소 OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements: 설정 -> RetroAchievements에서 로그인하세요",

            ["RaUiConnecting"] = "retroachievements.org에 연결 중...",

            ["RaUiRefreshFailed"] = "프로필 새로고침 실패",

            ["RaUiTestingServer"] = "RetroAchievements 서버 테스트 중...",

            ["RaUiSyncingQueue"] = "오프라인 대기열 동기화 중...",

            ["RaUiSyncedQueueFmt"] = "동기화됨: {0} | 대기: {1}",

            ["RaUiLibraryGamesHeader"] = "라이브러리 게임 - 클릭하여 업적 및 리더보드 확인",

            ["RaUiNoGames"] = "라이브러리에 아직 게임이 없습니다.",

            ["RaUiPendingHash"] = "해시 대기 중",

            ["RaUiInspectBtn"] = "확인 ->",

            ["RaUiConnectedFmt"] = "연결됨: {0}",

            ["RaUiNotConnected"] = "연결되지 않음 (설정 -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "하드코어: {0}점  |  캐주얼: {1}점  |  순위: #{2}  |  대기열: {3}",

            ["RaUiPointsZero"] = "점수: 0점",

            ["RaUiModeHardcoreLong"] = "모드: 하드코어 (불러오기, 되감기, 치트, RAM 검색, 오버클럭 비활성화)",

            ["RaUiModeCasualLong"] = "모드: 캐주얼 (일반)",

            ["RaUiSignInFirst"] = "먼저 설정에서 RetroAchievements에 로그인하세요.",

            ["RaUiLoadingForGameFmt"] = "{0}의 업적을 불러오는 중...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4}점) | 리더보드 {5}개",

            ["RaUiNoSetHashFmt"] = "{0}(해시 {1})에 대한 공식 RetroAchievements 세트가 없습니다.",

            ["RaUiSelectedHeader"] = "선택한 게임의 업적 및 리더보드",

            ["RaUiSelectAnyHint"] = "아래 게임을 선택하거나 실행하여 업적 및 리더보드를 확인하세요.",

            ["RaUiNoLeaderboards"] = "이 게임에 사용 가능한 리더보드가 없습니다.",

            ["RaUiMissableTag"] = " [놓칠 수 있음]",

            ["RaUiChallengeTag"] = " [챌린지 활성]",

            ["RaBadgeLocked"] = "잠김",

            ["RaBadgeHardcore"] = "하드코어",

            ["RaBadgeCasual"] = "캐주얼",

            ["RaBannerHardcore"] = "RetroAchievements - 하드코어",

            ["RaBannerCasual"] = "RetroAchievements - 캐주얼",

            ["RaTrophyUnlockedFmt"] = "트로피 달성 [{0}] (+{1}점)",

            ["RaChallengeManyFmt"] = "챌린지 활성 ({0}): {1}",

            ["RaChallengeSingleFmt"] = "챌린지 활성: {0}",

            ["RaLbBannerFmt"] = "리더보드: {0}",

            ["RaLbSubmittedFmt"] = "리더보드 제출: {0} ({1})",

            ["RaLbCanceledFmt"] = "리더보드 취소됨: {0}",

            ["RaSvcLoggedOut"] = "RetroAchievements에서 로그아웃되었습니다.",

            ["RaSvcCredsReq"] = "RetroAchievements 사용자 이름과 비밀번호를 입력하세요.",

            ["RaSvcConnectedFmt"] = "연결됨: {0} | 하드코어: {1}점 | 캐주얼: {2}점",

            ["RaSvcLoginError"] = "로그인 오류",

            ["RaSvcInvalidCreds"] = "잘못된 자격 증명",

            ["RaSvcNetErrFmt"] = "RA 네트워크 오류: {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} ms) - {1} | 하드코어: {2} | 캐주얼: {3}",

            ["RaSvcTokenRejectedFmt"] = "토큰이 거부됨 ({0} ms)",

            ["RaSvcReachableFmt"] = "서버 연결 가능 ({0} ms) - 로그인하여 트로피 추적",

            ["RaSvcErrFmt"] = "오류: {0}",

            ["RaSvcProfileUpdatedFmt"] = "프로필 업데이트됨: {0} ({1}점)",

            ["RaSvcGameFallbackFmt"] = "게임 #{0}",

            ["RaSvcInsufficientData"] = "RetroAchievements 세션 데이터가 부족합니다.",

            ["RaSvcHashNotFoundFmt"] = "해시 {0} 게임을 RetroAchievements에서 찾을 수 없습니다.",

            ["RaSvcRecognizedFmt"] = "게임 인식됨({0}), RA 서버 응답 대기 중.",

            ["RaSvcCheckErrFmt"] = "RA 게임 확인 오류: {0}",

            ["SgwMissingDownloadUrl"] = "다운로드 URL 누락",

            ["SgwHtmlInsteadOfRom"] = "서버가 ROM 대신 HTML을 반환했습니다",

            ["SgwExtractingArchive"] = "압축 해제 중...",

            ["SgwArchiveNoValidRom"] = "압축 파일에 유효한 N64/64DD ROM이 없습니다",

            ["SgwStagedVerifyFailed"] = "스테이징된 ROM 검증 실패",

            ["SgwUnsafeDestName"] = "안전하지 않은 대상 파일 이름",

            ["SgwMigratingSaves"] = "세이브 데이터 마이그레이션 중...",

            ["SgwFinalVerifyFailed"] = "최종 ROM 검증 실패",

            ["SgwInspectFailed"] = "다운로드한 ROM 검사 실패",

            ["SgwUnexpectedRespFmt"] = "예기치 않은 응답 유형: {0}",

            ["SgwDownloadingShort"] = "다운로드 중...",

            ["StudioTitle"] = "시스템별 3D 스킨 및 오버레이 스튜디오",

            ["StudioSubtitle"] = "7개 N64 플랫폼별로 3D 스킨, 오버레이, 버튼 스타일, 셰이더를 개별 설정합니다.",

            ["StudioPickSkinFmt"] = "{0}용 3D 스킨 선택",

            ["StudioSkinDimmingLong"] = "3D 스킨 야간 어둡기 (외장 및 LED 밝기 감소)",

            ["StudioOverlayProfileFmt"] = "{0} 독립 오버레이 및 버튼 프로필",

            ["StudioOverlayLayoutLabel"] = "오버레이 레이아웃:",

            ["StudioBtnStyleLabel"] = "버튼 스타일:",

            ["StudioOverlayOpacityLabel"] = "오버레이 투명도:",

            ["StudioOverlayScaleLabel"] = "버튼 패널 크기:",

            ["StudioShowButtonsChk"] = "대화형 버튼 패널 표시",

            ["StudioShowShouldersChk"] = "플랫폼 전용 버튼 표시 (64DD / 마이크 / 코인)",

            ["StudioSeparateABChk"] = "A/B 버튼 분리",

            ["StudioAbSpacingLabel"] = "A / B 버튼 간격 (%):",

            ["StudioOverlayPreviewHdr"] = "오버레이 미리보기",

            ["StudioScreenShaderHdrFmt"] = "{0} 화면 크기, 위치 및 RetroArch 셰이더",

            ["StudioPresetInsideSkin"] = "3D 스킨 내부",

            ["StudioPresetMaxAspect"] = "최대 (비율 유지)",

            ["StudioPresetFullscreen"] = "전체 화면 (100%)",

            ["StudioPresetPixelPerfect"] = "픽셀 퍼펙트",

            ["StudioAutoHideSkinFs"] = "전체 화면에서 3D 스킨 자동 숨김",

            ["StudioCustomRectChk"] = "사용자 지정 화면 크기 및 위치 사용",

            ["StudioScreenW"] = "화면 너비 (%):",

            ["StudioScreenH"] = "화면 높이 (%):",

            ["StudioScreenPosX"] = "X 위치 (중앙 %):",

            ["StudioScreenPosY"] = "Y 위치 (중앙 %):",

            ["StudioScreenRotLabel"] = "화면 회전:",

            ["StudioDeg0"] = "0도",

            ["StudioDeg90"] = "90도",

            ["StudioDeg180"] = "180도",

            ["StudioDeg270"] = "270도",

            ["StudioShaderOffBuiltin"] = "끄기 (내장)",

            ["StudioShaderLabel"] = "RetroArch 셰이더 (.slangp):",

            ["StudioResetGeoBtn"] = "화면 비율/위치 초기화",

            ["SetSearchNotFoundFmt"] = "'{0}'에 대한 검색 결과가 없습니다.",

            ["SetCpuCoresInfoFmt"] = "CPU 코어: {0} | 64비트 OS: {1} | 권장: {2}",

            ["SetHwAuto"] = "자동 감지",

            ["SetSkipBios"] = "시작 시 BIOS 인트로 건너뛰기",

            ["SetRewindBlocked"] = "시간 되감기 사용 (하드코어 잠김)",

            ["SetRewindEnable"] = "되감기",

            ["SetRunAheadLabel"] = "선행 입력 프레임 (Run-Ahead):",

            ["SetRewindBufLabel"] = "되감기 버퍼 크기:",

            ["SetFastForwardLabel"] = "빨리 감기 배속:",
            ["SetRewindSpeedLabel"] = "되감기 속도:",
            ["GamepadP1Label"] = "플레이어 1",
            ["GamepadP2Label"] = "플레이어 2",
            ["GamepadSwapPlayers"] = "플레이어 1 / 2 전환",
            ["GamepadConnectedFmt"] = "연결됨 (컨트롤러 #{0})",
            ["GamepadDisconnected"] = "연결 안 됨",

            ["SetSecBiosFiles"] = "64DD BIOS 파일 (선택)",

            ["SetSecVidScale"] = "내부 해상도 배율 (1x..4x), 업스케일링 및 성능",

            ["SetVidInternalScale"] = "내부 해상도:",

            ["SetScale1xLong"] = "1x 원본 (320x240)",

            ["SetScale1xShort"] = "1x 네이티브",

            ["SetUpscalerNearestDesc"] = "Nearest (보간 없음)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (대각선 스무딩)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (클래식 픽셀 아트)",

            ["SetUpscalerMmpxDesc"] = "MMPX Sharp (선명한 외곽선)",

            ["SetUpscalerLcdDesc"] = "LCD 서브픽셀 HD",

            ["SetUpscalerCrtDesc"] = "CRT 스캔라인 HD",

            ["SetCpuOverclockHardcore"] = "CPU 오버클럭 (하드코어 100%):",

            ["SetCpuOverclockLabel"] = "CPU 주파수 (오버클럭):",

            ["SetFrameSkipLabel"] = "프레임 건너뛰기:",

            ["SetFrameSkip0"] = "끔 (0)",

            ["SetFrameSkip1"] = "1프레임",

            ["SetFrameSkip2"] = "2프레임",

            ["SetFrameSkip3"] = "3프레임",

            ["SetFrameSkip4"] = "4프레임",

            ["SetSecVidColor"] = "색상 보정, N64 팔레트 및 오버스캔",

            ["SetColorModesLabel"] = "색상 보정 모드:",

            ["SetColorOff"] = "끄기 (원본 RGB)",

            ["SetColorCurves"] = "정확한 커브 (Correct Curves)",

            ["SetColorModBal"] = "모던 밸런스 (Modern Balanced)",

            ["SetColorModBoost"] = "모던 부스트 (Modern Boost)",

            ["SetColorReduce"] = "대비 감소",

            ["SetColorLow"] = "낮은 대비",

            ["SetColorModAcc"] = "모던 정확 (Modern Accurate)",

            ["SetVideoFilterLabel"] = "필터:",

            ["SetAspectModeLabel"] = "화면 비율 조정:",

            ["SetAspectKeep"] = "화면 비율 유지",

            ["SetAspectInt"] = "정수 배율 (픽셀 퍼펙트)",

            ["SetAspectStretch"] = "화면에 꽉 채우기",

            ["SetGhostingCheck"] = "LCD 잔상 효과:",

            ["SetBoot3dCheck"] = "게임 실행 시 3D STORM 인트로 표시",

            ["SetDownloadingCovers"] = "누락된 표지 다운로드 중...",

            ["SetCoverCacheClearedFmt"] = "표지 캐시 삭제됨 ({0}개 파일)",

            ["MpUiStatusFmt"] = "상태: {0}",

            ["MpUiActiveLineFmt"] = "모드: {0} | 플레이어: {1} | 포트: {2} | 핑: {3} ms",

            ["MpUiBannerDesc"] = "4인 어댑터, 포트 2 재퍼 광선총, 64DD 자동 삽입, 아케이드 코인을 설정합니다.",

            ["MpUiLinkModeLabel"] = "링크 모드:",

            ["MpUiRoomNameLabel"] = "방 이름:",

            ["MpUiPortLabel"] = "포트 (Data / TCP):",

            ["MpUiConnectingFmt"] = "연결 중: {0}...",

            ["MpUiStartedFmt"] = "링크 시작됨: {0}",

            ["MpUiStartHint"] = "먼저 게임을 시작하거나 호스트 IP/포트를 확인하세요",

            ["MpUiScanningLan"] = "로컬 네트워크 스캔 중 (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "LAN 방 {0}개 찾음",

            ["MpUiNoRooms"] = "활성 LAN 방이 없습니다",

            ["MpUiJoinArrow"] = "참가 ->",

            ["AudSecDsp"] = "48000 Hz 오디오, 하이패스 필터 및 6채널 믹서",

            ["AudHpLabel"] = "하이패스 필터:",

            ["AudHpOff"] = "끄기",

            ["AudHpAcc"] = "정밀 (Accurate)",

            ["AudHpDc"] = "DC 오프셋 제거",

            ["AudInterpLabel"] = "오디오 보간:",

            ["AudInterpNear"] = "니어리스트",

            ["AudInterpLin"] = "리니어",

            ["AudInterpHerm"] = "3차 에르미트 (고음질)",

            ["AudDrcLabel"] = "동적 속도 제어 (DRC)",

            ["AudMuteLabel"] = "음소거",

            ["AudMasterVolLabel"] = "마스터 볼륨:",

            ["AudCh1"] = "채널 1: 메인 AI 스트림 (PCM L/R)",

            ["AudCh2"] = "채널 2: RSP 음성 합성",

            ["AudCh3"] = "채널 3: 음악 및 효과음",

            ["AudCh4"] = "채널 4: 앰비언트 및 다이내믹스",

            ["AudCh5"] = "채널 5: DMA 샘플 버퍼",

            ["AudCh6"] = "채널 6: 리버브 및 서브 베이스",

            ["AudUiSoundsLabel"] = "STORM UI 터치 사운드",
            ["AudStereoPanoramaTitle"] = "스테레오 파노라마",
            ["AudStereoPanoramaOff"] = "끔",
            ["AudStereoPanoramaLevelFmt"] = "레벨 {0} / 12",
            ["TvCalTitle"] = "TV 보정",
            ["TvCalDesc"] = "아날로그 CRT 백색 노이즈 및 클래식 방송 테스트 패턴 모음",
            ["TvCalOpenBtn"] = "보정 화면 열기",
            ["TvCalBgToggle"] = "에뮬레이터 배경으로 사용",
            ["TvCalHudHint"] = "좌/우 - 패턴 전환 | Enter/Space - HUD | Esc - 닫기",
            ["TvModeOff"] = "끔",
            ["TvModeWhiteSnow"] = "화이트 스노우",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "EBU 컬러바",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "RCA 인디언 헤드",

            ["SetSecSkins"] = "시스템별 3D 스킨 및 오버레이",

            ["SetSkinDimLabel"] = "3D 스킨 야간 어둡기",

            ["SetOpenStudioBtn"] = "미리보기가 있는 3D 스킨 스튜디오 열기",

            ["SetSecKeyboard"] = "키보드 키 설정 (변경할 키 클릭)",

            ["KeyUpLabel"] = "방향키: 위",

            ["KeyDownLabel"] = "방향키: 아래",

            ["KeyLeftLabel"] = "방향키: 왼쪽",

            ["KeyRightLabel"] = "방향키: 오른쪽",

            ["KeyALabel"] = "A 버튼",

            ["KeyBLabel"] = "B 버튼",

            ["KeyStartLabel"] = "Start 버튼",

            ["KeySelectLabel"] = "Select 버튼",

            ["KeyFfLabel"] = "빨리 감기",

            ["KeyRewindLabel"] = "되감기",

            ["SetPressKeyWait"] = "키를 누르세요...",

            ["SetSecXinput"] = "XInput 게임패드 및 카트리지 센서",

            ["SetXinputStatusLabel"] = "XInput 상태:",

            ["SetXinputActive"] = "XInput 드라이버 활성 (Xbox / 호환 컨트롤러 연결)",

            ["SetXinputUnavail"] = "XInput 사용 불가",

            ["SetXinputRumble"] = "카트리지 진동을 XInput 게임패드로 전달",

            ["SetRtcSync"] = "카트리지 실시간 시계(RTC)에 PC 시간 사용",

            ["SetTiltXLabel"] = "기울기 센서 Tilt X:",

            ["SetGyroZLabel"] = "자이로 Z축:",

            ["SetSecRaAccount"] = "RetroAchievements 계정 (상태 및 점수)",

            ["SetRaNotLinked"] = "RetroAchievements 계정이 연결되지 않음",

            ["SetRaRankWord"] = "순위:",

            ["SetRaLoginDesc"] = "트로피와 점수를 동기화하려면 RetroAchievements 계정을 입력하세요",

            ["SetRaUserLabel"] = "사용자 이름:",

            ["SetRaPassLabel"] = "비밀번호 (저장 안 됨):",

            ["SetRaPassHint"] = "RetroAchievements 비밀번호 입력",

            ["SetRaBtnSignIn"] = "RetroAchievements 로그인",

            ["SetRaAuthorizing"] = "retroachievements.org 인증 중...",

            ["SetRaBtnSignOut"] = "로그아웃",

            ["SetRaHardcoreLong"] = "하드코어 모드 (불러오기, 되감기, 치트, RAM 검색, 오버클럭 비활성화)",

            ["SetRaConfirmTitleMsg"] = "게임 중 하드코어로 전환하면 콘솔이 완전히 재설정되며 치트, 불러오기, 되감기, RAM 검색, 오버클럭이 비활성화됩니다.",

            ["SetBtnConfirmRestart"] = "확인 및 재시작",

            ["SetRaRichPres"] = "Rich Presence 활동 상태 (하드코어에서는 항상 활성)",

            ["SetRaEnableChk"] = "RetroAchievements 사용",

            ["SetRaEncoreChk"] = "앙코르 모드 (달성한 업적 다시 트리거)",

            ["SetRaUnofficialChk"] = "비공식 업적",

            ["SetRaNotifPopupsChk"] = "게임 내 알림 팝업",

            ["SetRaLbEvalChk"] = "리더보드 기록 (하드코어에서는 항상 활성)",

            ["SetRaLbPopupsChk"] = "리더보드 알림 팝업 표시",

            ["SetRaChallengeIndChk"] = "진행 및 챌린지 표시기",

            ["SetSecThemes9"] = "테마",

            ["SetSecAccents13"] = "강조 색상",

            ["SetAccentByTheme"] = "테마 기본값",

            ["SetSecFonts10"] = "인터페이스 글꼴 (10 프리셋)",

            ["SetSecLangUpdater"] = "언어 및 자동 업데이트 (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "앱 언어:",

            ["SetAutoCheckUpdatesChk"] = "자동 업데이트 확인",

            ["SetBtnCheckUpdatesNow"] = "지금 업데이트 확인",

            ["SetSecAboutOpenSource"] = "정보 및 크레딧",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - 100% 무료 오픈소스(MPL-2.0): 광고, 유료 구독, 원격 측정 없음.",

            ["SetGithubSourceBtn"] = "GitHub 소스 코드",

            ["AboutCreditsBody"] = "에뮬레이션 코어 및 플러그인: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\n아트워크 및 기술: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "셰이더 및 필터 갤러리",

            ["ShaderCatAll"] = "전체",

            ["ShaderCatBuiltin"] = "내장",

            ["ShaderCatFeatured"] = "추천",

            ["ShaderCatHandheld"] = "매트릭스 (LCD)",

            ["ShaderCatCrt"] = "CRT",

            ["ShaderCatPixel"] = "픽셀 아트",

            ["ShaderCatUpscale"] = "업스케일",

            ["ShaderCatAnalog"] = "아날로그",

            ["ShaderCatCustom"] = "사용자 지정",

            ["ShaderPreviewOriginal"] = "원본",

            ["ShaderPreviewAfter"] = "미리보기",

            ["ShaderPreviewSplit"] = "분할",

            ["ShaderPreviewModeAfter"] = "적용 후",

            ["ShaderPreviewModeBefore"] = "적용 전",

            ["ShaderSearchHint"] = "셰이더 검색...",

            ["ShaderGalleryEmpty"] = "일치하는 셰이더가 없습니다",

            ["BtnApply"] = "적용",

            ["UpdateModalMoveToBackground"] = "백그라운드로 이동",

            ["StatsExportJson"] = "JSON 내보내기",

            ["StatsExportCsv"] = "CSV 내보내기",

            ["StatsExportedFmt"] = "통계 내보내기 완료: {0}",

            ["AboutCreditsTitle"] = "크레딧 및 오픈소스 기여",

            ["AudMuteFfLabel"] = "빨리 감기 시 음소거",

            ["CheatValidationEmpty"] = "치트 이름과 코드를 모두 입력하세요.",

            ["CmdCycleThemeSub"] = "9가지 STORM THEME 중 다음 테마로 전환",

            ["CmdCycleThemeTitle"] = "테마 순환",

            ["CommonDisabled"] = "비활성화됨",

            ["CommonEnabled"] = "활성화됨",

            ["DropImportSubAll"] = ".z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z 및 게임 폴더 지원",

            ["HudAudioMuted"] = "오디오 음소거됨",

            ["HudAudioUnmuted"] = "오디오 음소거 해제됨",

            ["HudExitFullscreenBanner"] = "전체 화면 종료 (F11)",

            ["HudFpsOverlayOff"] = "FPS 오버레이 숨겨짐",

            ["HudFpsOverlayOn"] = "FPS 오버레이 표시됨",

            ["HudShakeBtn"] = "흔들기",

            ["HudSlotSelectedFmt"] = "저장 슬롯 {0} 선택됨",

            ["HudVolumeFmt"] = "볼륨: {0}%",

            ["KeyPowerLabel"] = "전원 버튼",

            ["SetSkinEnable3d"] = "3D 콘솔 셸 표시 (기본값 꺼짐)",

            ["StudioShowTurboChk"] = "화면 터보 버튼 (TA / TB) 표시",

            ["KeyTurboALabel"] = "터보 A (연사)",

            ["KeyTurboBLabel"] = "터보 B (연사)",

            ["SetTurboRateLabel"] = "터보 연사 속도:",
            ["SetAnalogDeadzoneLabel"] = "아날로그 데드존:",

            ["SetXinputXyTurbo"] = "게임패드 X / Y 버튼을 터보 A / B로 사용",

            ["SetRightStickSection"] = "오른쪽 아날로그 스틱 설정",

            ["SetRsLeft"] = "오른쪽 스틱 왼쪽:",

            ["SetRsRight"] = "오른쪽 스틱 오른쪽:",

            ["SetRsUp"] = "오른쪽 스틱 위:",

            ["SetRsDown"] = "오른쪽 스틱 아래:",

            ["RsActNone"] = "비활성",

            ["BezelSectionTitle"] = "화면 베젤 & 사이드 아트 (자동 최적화)",

            ["BezelThemeLabel"] = "베젤 스타일:",

            ["StudioPickBezelFmt"] = "{0} 베젤 (가로/세로 자동 맞춤)",

            ["BezelImportPngBtn"] = "PNG 베젤 가져오기...",

            ["BezelDimmingSlider"] = "베젤 밝기:",

            ["BezelStyleNone"] = "없음",

            ["BezelStyleHardwareArt"] = "하드웨어 아트",

            ["BezelStyleCartridge"] = "카트리지 레트로",

            ["BezelStyleSuperBorder"] = "스튜디오 프레임",

            ["BezelStyleCyberArcade"] = "사이버 아케이드",

            ["BezelStyleMuseumDark"] = "다크 메탈",

            ["BezelStyleRetroMagazine"] = "레트로 90s",

            ["BezelStyleCustom"] = "커스텀 PNG",

            ["StudioImportShaderBtn"] = "셰이더 가져오기 (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "명령 팔레트 (Ctrl+K)",

            ["MenuTools"] = "도구",

            ["RomDetailsRaAccountRow"] = "계정:",

            ["RomDetailsRaLoadBtn"] = "업적 불러오기",

            ["RomDetailsRaModeRow"] = "모드:",

            ["RomDetailsRaNoSessionHint"] = "\"업적 불러오기\"를 클릭하여 이 게임의 업적 목록과 진행 상황을 확인하세요.",

            ["RomDetailsRaOpenHubBtn"] = "업적 허브 열기",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} 업적 ({2}/{3} 포인트)",

            ["RomDetailsTabAchievements"] = "업적",

            ["SetCloseToTrayChk"] = "창을 닫을 때 시스템 트레이로 최소화",

            ["SetResetKeysDefaultBtn"] = "키 설정 기본값으로 복원",

            ["SetShowFpsOverlayChk"] = "FPS 및 프레임 시간 오버레이 표시 (F3)",

            ["StatusAudioMuted"] = "음소거",

            ["StatusGpuAuto"] = "GPU: 자동",

            ["StatusGpuDeviceLabel"] = "그래픽 장치",

            ["ThemeSubCyberpunk"] = "네온 나이트 시티: 옐로 및 핫핑크",

            ["ThemeSubDark"] = "슬레이트 사이버 및 시안",

            ["ThemeSubDay"] = "고대비 라이트 및 오션 블루",

            ["ThemeSubElemental"] = "매트릭스 에메랄드 및 포레스트 사이버",

            ["ThemeSubFantasy"] = "로열 골드 및 딥 미드나잇 블루",

            ["ThemeSubMidnight"] = "다크 애머티스트 및 네온 바이올렛",

            ["ThemeSubNight"] = "퓨어 블랙 OLED 및 일렉트릭 시안",

            ["ThemeSubStorm"] = "오로라 플라즈마 및 일렉트릭 마젠타",

            ["ThemeSubWh40k"] = "임페리얼 고딕 골드 및 다크 티타늄",

            ["UpdateSourceAsk"] = "매번 묻기",

            ["ViewToggleLabel"] = "보기",

            ["NavNetplay"] = "주변기기",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "검색된 LAN 방",

            ["SetUpdateMirrorStatusFmt"] = "현재 버전: {0}. 미러: GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "소프트코어",

            ["RaMetricHardcore2x"] = "하드코어 (2배 점수)",

            ["MpTabSubtitle"] = "4인 멀티・재퍼 광선총・64DD 디스크・코인",

            ["SetScale2xLong"] = "2x 원본 (640x480)",

            ["SetScale3xLong"] = "3x 원본 (960x720)",

            ["SetScale4xLong"] = "4x 원본 (1280x960)",

            ["RendererApiInfoFormat"] = "장치 API: Vulkan {0} (최소 1.1) | OpenGL: {1} (최소 3.0)",

            ["RendererOpenGlDesc"] = "구형 GPU 및 레거시 드라이버와의 최대 호환성 (최소 OpenGL 3.0)",

            ["RendererVulkanDesc"] = "기본 고속 저오버헤드 GPU 파이프라인 및 자동 OpenGL 폴백 (최소 Vulkan 1.0)",

            ["OptLiteDesc"] = "최소 부하: 구형 PC를 위해 무거운 셰이더, FSR 3 및 프레임 생성을 비활성화",

            ["OptBalancedDesc"] = "60 FPS 속도, 되감기(16 MB), 선명한 LCD 화질의 최적 균형",

            ["OptPerformanceDesc"] = "최신 기기용 1프레임 Run-Ahead 및 전체 GPU 업스케일링 최대 성능",

            ["OptAccuracyDesc"] = "최고 정확도를 위한 Hermite 오디오 보간 및 24 MB 확장 되감기 버퍼",

            ["StormCompilerModeBalancedDesc"] = "부드러운 프레임 페이싱과 아티팩트 없는 균형 잡힌 VR4300/RDP 실행",

            ["StormCompilerModePerformanceDesc"] = "고속 RDP/RSP 파이프라인으로 모든 기기에서 최대 프레임 속도 구현",

            ["StormCompilerModeMaximumDesc"] = "전체 STORM COMPILER 파이프라인: FastMem + SIMD + XOR 더티 행 및 유휴 최적화",

            ["StormCompilerModeAuto"] = "자동 (적응형)",

            ["StormCompilerModeAutoDesc"] = "현재 PC와 게임에 가장 적합한 STORM COMPILER 프로필을 자동으로 선택합니다",

            ["StormCompilerModeCompatibility"] = "호환성 (안전)",

            ["StormCompilerModeCompatibilityDesc"] = "대기 루프 건너뛰기 없이 안전한 스칼라 실행",

            ["StormCompilerModeUltra"] = "울트라 (STORM COMPILER 최대)",

            ["StormCompilerModeUltraDesc"] = "최대 STORM COMPILER 파이프라인: FastMem + SIMD SSE2 + XOR 최적화",

            ["FilterNearestDesc"] = "보간 없는 선명한 원본 픽셀",

            ["FilterBilinearDesc"] = "부드러운 선형 텍스처 필터링",

            ["FilterLcdGridDesc"] = "클래식 도트 매트릭스 및 픽셀 그리드",

            ["FilterRgbSubpixelDesc"] = "컬러 LCD의 실제 RGB 서브픽셀 배열 재현",

            ["FilterXbrzLiteDesc"] = "픽셀 아트용 경량 대각선 윤곽 보정",

            ["FilterCrtScanlinesDesc"] = "레트로 CRT 수평 주사선 효과",

            ["FilterSharpBilinearDesc"] = "흐림 없는 선명한 정수 기반 이중선형 스케일링",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (EASU + RCAS 선명화)",

            ["FilterFsr3Desc"] = "AMD FSR 3 시간적 누적 및 YCoCg + RCAS",

            ["FsrQuality0Desc"] = "다운스케일 없는 100% 네이티브 해상도 템포럴 안티앨리어싱",

            ["FsrQuality1Desc"] = "80% 내부 스케일 (1.25x) - 권장 선명도와 부드러운 성능",

            ["FsrQuality2Desc"] = "67% 내부 스케일 (1.50x)로 높은 선명도와 균형 잡힌 GPU 부하",

            ["FsrQuality3Desc"] = "59% 내부 스케일 (1.70x)로 선명도와 프레임 페이싱 균형 유지",

            ["FsrQuality4Desc"] = "50% 내부 스케일 (2.00x)로 중급 GPU에서 더 높은 FPS 확보",

            ["FsrQuality5Desc"] = "33% 내부 스케일 (3.00x)로 저사양 기기에서 최대 프레임 확보",

            ["Depth3dMode0Desc"] = "깊이 시차 없는 기본 2D 출력",

            ["Depth3dMode1Desc"] = "전경 및 배경 레이어의 동적 깊이 시차 분리",

            ["Depth3dMode2Desc"] = "클래식 3D 안경용 적/청 스테레오 3D 분리",

            ["Depth3dMode3Desc"] = "XR/VR 헤드셋 및 AR 안경용 좌우 스테레오 출력",

            ["SetAspectKeepDesc"] = "콘솔 원본 화면 비율을 왜곡 없이 유지합니다",

            ["SetAspectIntDesc"] = "정확한 정수 배율 스케일링으로 선명한 도트 표현",

            ["SetAspectStretchDesc"] = "게임 화면을 전체 디스플레이에 맞게 채웁니다",

            ["FilterRusTranslations"] = "번역판",

            ["AboutDiagnosticsCopyBtn"] = "GPU 및 시스템 진단 복사",

            ["AboutDiagnosticsCopied"] = "진단 정보가 클립보드에 복사되었습니다",

            ["SetShowTouchTitle"] = "화면 터치 컨트롤",

            ["SetHideTouchGamepadTitle"] = "게임패드 연결 시 터치 컨트롤 숨기기",

            ["SetFfModeLabel"] = "빨리 감기 모드",

            ["FfModeToggle"] = "토글 (한 번 눌러 켜기/끄기)",

            ["FfModeHold"] = "홀드 (누르는 동안만 가속)",

            ["KeyOpenMenu"] = "일시 정지 메뉴 열기",

            ["KeyHoldFastForward"] = "빨리 감기 (홀드)",

            ["KeyToggleTouch"] = "터치 컨트롤 전환",

            ["KeyLockScreenView"] = "화면 보기 잠금 전환",

            ["SetScreenViewLock"] = "화면 보기 고정",

            ["StatsTabOverview"] = "개요",

            ["StatsTabAnalytics"] = "분석",

            ["StatsTabByGame"] = "게임별",

            ["StatsSummaryFmt"] = "게임: {0} | 플레이함: {1} | 즐겨찾기: {2} | 총 플레이 시간: {3}시간 {4}분",

            ["StatsPlatformRowFmt"] = "{0}: {1}개 ({2}분)",

            ["NavStats"] = "통계",

            ["FilterRecentPlayed"] = "최근 플레이",

            ["FilterUnplayed"] = "미플레이",

            ["FilterHasSaves"] = "저장 데이터 있음",

            ["UpdateHideBackground"] = "백그라운드로",

            ["StatsExportDoneFmt"] = "통계 저장됨: {0}",

            ["StatsTotalGames"] = "전체 게임",

            ["StatsTotalTime"] = "최근 플레이",

            ["StatsTotalLaunches"] = "실행 횟수",

            ["StatsFavorites"] = "즐겨찾기",

            ["StatsMostPlayed"] = "최다 플레이",

            ["ShaderPreviewBefore"] = "적용 전",

            ["ShaderApplyBtn"] = "셰이더 적용",

            ["SetBiosFds"] = "64DD IPL BIOS (IPL.n64):",

            ["SetNesPalLabel"] = "Nintendo 64 색상 프로필:",

            ["SetNesRegionLabel"] = "N64 지역 및 타이밍:",

            ["RegionAuto"] = "자동 감지",

            ["SetRemoveSpriteLimit"] = "스캔라인당 8스프라이트 제한 해제 (깜빡임 감소)",

            ["SetOverscanCrop"] = "오버스캔 가장자리 자르기",

            ["SetShowTranslateBtnChk"] = "화면 번역 버튼 표시 (기본값 숨김)",

            ["HudFdsFlipBtn"] = "디스크 뒤집기",

            ["HudFdsFlipDone"] = "64DD 디스크 면 전환됨",

            ["HudFdsEjectBtn"] = "꺼내기 / 넣기",

            ["HudFdsEjectDone"] = "64DD 디스크 삽입/꺼내기 전환됨",

            ["HudInsertCoinBtn"] = "코인 투입",

            ["HudInsertCoinDone"] = "코인 투입됨",

            ["HudTranslateBtn"] = "번역",

            ["HudTranslateReady"] = "화면 번역 준비됨",

            ["KeyMicLabel"] = "마이크 (VRU)",

            ["MpFourScoreLabel"] = "4인 어댑터 (Four Score):",

            ["MpFourScoreAuto"] = "자동",

            ["MpFourScoreOn"] = "켜짐 (4인)",

            ["MpFourScoreOff"] = "꺼짐 (2인)",

            ["MpZapperLabel"] = "재퍼 광선총:",

            ["MpZapperAuto"] = "자동",

            ["MpZapperPort2"] = "포트 2 재퍼",

            ["MpZapperOff"] = "꺼짐",

            ["MpFdsAutoInsert"] = "부팅 시 64DD A면 자동 삽입",

            ["MpStatusStandard"] = "표준 컨트롤러 (2인)",

            ["MpStatusFourScore"] = "Four Score 활성화 (4인)",

            ["MpStatusZapper"] = "재퍼 광선총 활성화 (포트 2)",

            ["SetSkinNesLabel"] = "N64 3D 스킨:",

            ["SetSkinFamicomLabel"] = "Nintendo 64DD 3D 스킨:",

            ["SetSkinFdsLabel"] = "Nintendo iQue Player 3D 스킨:",

            ["SetSkinDendyLabel"] = "Seta Aleck 64 3D 스킨:",

            ["SetSkinVsLabel"] = "Seta Aleck 64 3D 스킨:",

            ["SetSkinPc10Label"] = "Seta Aleck 64 3D 스킨:",

            ["SetSkinNmLabel"] = "N64 3D 스킨:",

            ["StormCompilerModeLowLatency"] = "저지연 (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "예측 Run-Ahead 및 빠른 RDP 동기화로 최소 입력 지연 달성",

            ["Np4HubTitle"] = "멀티플레이 (4가지 모드)",

            ["Np4ModeLocal"] = "로컬",

            ["Np4ModeLan"] = "LAN 네트워크",

            ["Np4ModeInternet"] = "인터넷 (SGW)",

            ["Np4ModeLocalNet"] = "인터넷 링크 터널",

            ["Np4LocalDesc"] = "하나의 기기에서 P1/P2+ 컨트롤러와 로컬 주변기기로 함께 플레이합니다.",

            ["Np4LanDesc"] = "로컬 Wi-Fi / 이더넷에서 UDP 검색 또는 IP:포트로 방을 만들거나 참가합니다.",

            ["Np4InternetDesc"] = "SGW 릴레이 서버를 통해 방 코드를 생성하거나 참가합니다.",

            ["Np4LocalNetDesc"] = "SGW 방 코드를 사용해 로컬 링크 패킷을 인터넷으로 터널링합니다.",

            ["Np4RoomCodeLabel"] = "방 코드",

            ["Np4RoomNameLabel"] = "방 이름",

            ["Np4PlayerNameLabel"] = "플레이어 이름",

            ["Np4HostIpLabel"] = "호스트 IP",

            ["Np4PortLabel"] = "포트",

            ["Np4BtnStartLocal"] = "로컬 협동 플레이 켜기",

            ["Np4BtnHostLan"] = "LAN 호스트",

            ["Np4BtnJoinLan"] = "IP 참가",

            ["Np4BtnScanLan"] = "LAN 검색",

            ["Np4BtnCreateRoom"] = "방 만들기",

            ["Np4BtnJoinRoom"] = "코드로 참가",

            ["Np4BtnListRooms"] = "방 목록 새로고침",

            ["Np4BtnDisconnect"] = "연결 끊기",

            ["Np4StatusIdle"] = "연결 안 됨",

            ["Np4StatusActiveFmt"] = "연결됨: P{0} ({1}명, {2} ms)",

            ["Np4RoomsEmpty"] = "활성화된 방을 찾지 못했습니다.",

            ["Np4LanRoomsHeader"] = "발견된 LAN 방",

            ["Np4SgwRoomsHeader"] = "SGW 인터넷 방",

            ["Np4RoomCreatedFmt"] = "방 생성됨: {0}",

            ["Np4RoomJoinedFmt"] = "방 {0} 참가 (P{1})",

            ["Np4ErrorFmt"] = "릴레이 오류: {0}",

            ["Np4PacketsFmt"] = "송신 {0} / 수신 {1}",

            ["Np4LocalStarted"] = "로컬 멀티플레이 활성화됨",

            ["SetSkinActiveLabel"] = "3D 콘솔 스킨:",

            ["SetN64RegionLabel"] = "N64 비디오 지역:",

            ["SetN64RdpLabel"] = "STORM CORE 그래픽 모드:",

            ["SetN64CpuLabel"] = "CPU 코어 모드:",

            ["SetN64ExpPak"] = "RDRAM 메모리 (Expansion Pak):",

            ["SetN64RspLabel"] = "RSP 오디오 플러그인:",

            ["SetN64Ram4Mb"] = "4 MB (표준)",

            ["SetN64Ram8Mb"] = "8 MB (확장 팩)",

            ["SetN64FbEmulation"] = "프레임버퍼 에뮬레이션",

            ["SetN64CopyColorLabel"] = "RDRAM으로 컬러 복사:",

            ["SetN64CopyColorOff"] = "끄기",

            ["SetN64CopyColorSync"] = "동기",

            ["SetN64CopyColorAsync"] = "비동기",

            ["SetN64HwLighting"] = "하드웨어 라이팅",

            ["SetN64NativeResLabel"] = "네이티브 해상도 배율 (Native Res Factor):",

            ["SetN64NativeResOff"] = "끄기",

            ["SetN64CountPerOpLabel"] = "CountPerOp:",

            ["LeftHandedMode"] = "왼손잡이 모드",

            ["SetBios64ddIpl"] = "64DD IPL BIOS (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "Aleck 64 BIOS (aleck64.zip):",

            ["HudDdFlipBtn"] = "64DD 디스크 면 뒤집기",

            ["HudDdFlipDone"] = "64DD 디스크 면 전환됨",

            ["HudDdEjectBtn"] = "64DD 꺼내기 / 삽입",

            ["HudDdEjectDone"] = "64DD 디스크 교체됨",

            ["SetDreamRegionLabel"] = "Dreamcast 지역:",

            ["SetDreamCable"] = "비디오 케이블 모드:",

            ["SetDreamWidescreen"] = "16:9 와이드스크린 핵",

            ["SetDreamPerPixel"] = "픽셀 단위 알파 정렬",

            ["SetDreamVmuPip"] = "실시간 VMU LCD 오버레이 표시",

            ["SetBiosDcDir"] = "Dreamcast BIOS 폴더:",

            ["SetBiosVmu"] = "VMU BIOS (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "다음 디스크로 교체",

            ["HudDiscNextDone"] = "다음 디스크로 교체되었습니다",

            ["SettingsWindowTitle"] = "설정",
            ["SettingsRestoreDefaultsBtn"] = "기본값 복원",
            ["ActionOk"] = "확인",
            ["RestoreDefaultsConfirmMsg"] = "기본 설정으로 복원되었습니다",
            ["ViewModeGrid"] = "그리드",
            ["ViewModeList"] = "목록",
            ["PlatformAllOption"] = "모든 플랫폼",
            ["SortByTitle"] = "제목순",
            ["SortByRecent"] = "최근 플레이",
            ["SortByMostPlayed"] = "최다 플레이",
            ["SortBySize"] = "크기순",
            ["StatusBarCustomize"] = "상태 표시줄 설정",
            ["StatusBarShowSpeed"] = "속도 (%)",
            ["StatusBarShowFps"] = "프레임률 (FPS)",
            ["StatusBarShowFrametime"] = "프레임 시간 (ms)",
            ["StatusBarShowRam"] = "메모리 (MB)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} ms",
            ["StatusBarRamFmt"] = "{0} MB",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (성능)",
            ["SetN64RdpAccurate"] = "STORM CORE (사이클 정확)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (고속)",
            ["SetN64RspLle"] = "LLE (사이클 정확)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "캐시된 인터프리터",
            ["SetCpuPureInterp"] = "순수 인터프리터",
            ["PakPortFmt"] = "컨트롤러 팩 (포트 {0}):",
            ["PakNone"] = "없음",
            ["PakMemPak"] = "메모리 팩",
            ["PakRumble"] = "진동 팩",
            ["PakTransfer"] = "트랜스퍼 팩",
            ["SkinN64Charcoal"] = "N64 차콜 그레이",
            ["SkinN64FuntasticGrape"] = "펀타스틱 그레이프 퍼플",
            ["SkinN64FuntasticIce"] = "펀타스틱 아이스 블루",
            ["SkinN64FuntasticJungle"] = "펀타스틱 정글 그린",
            ["SkinN64FuntasticFire"] = "펀타스틱 파이어 오렌지",
            ["SkinN64FuntasticWatermelon"] = "펀타스틱 워터멜론 레드",
            ["SkinN64FuntasticSmoke"] = "펀타스틱 스모크 블랙",
            ["SkinN64PikachuBlue"] = "피카츄 N64 블루",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD 차콜 드라이브",
            ["SkinN64DdRandnetBlue"] = "64DD 랜드넷 블루",
            ["SkinN64DdDevAmber"] = "64DD 개발기 앰버",
            ["SkinN64DdFzeroRed"] = "64DD F-ZERO 크림슨",
            ["SkinN64DdMarioArtist"] = "64DD 마리오 아티스트 스튜디오",
            ["SkinN64DdBrushedTitanium"] = "64DD 브러시드 티타늄",
            ["SkinN64DdGoldEdition"] = "64DD 챔피언십 골드",
            ["SkinN64DdTransparentCrystal"] = "64DD 투명 크리스탈",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue 클래식 슬레이트",
            ["SkinIqueGlacierWhite"] = "iQue 글래시어 화이트",
            ["SkinIqueJadeEmerald"] = "iQue 제이드 에메랄드",
            ["SkinIqueCrimsonDragon"] = "iQue 크림슨 드래곤",
            ["SkinIqueCobaltBlue"] = "iQue 코발트 블루",
            ["SkinIqueCarbonPro"] = "iQue 카본 Pro",
            ["SkinIqueGoldEdition"] = "iQue 골드 에디션",
            ["SkinIqueTransparentCrystal"] = "iQue 투명 크리스탈",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 아케이드 레드",
            ["SkinAleck64CyberNavy"] = "Aleck 64 사이버 네이비",
            ["SkinAleck64NeoSteel"] = "Aleck 64 네오 스틸",
            ["SkinAleck64AmberCrt"] = "Aleck 64 앰버 CRT",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 에메랄드 캐비닛",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 미드나잇 블랙",
            ["SkinAleck64GoldEdition"] = "Aleck 64 골드 에디션",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 크리스탈 캐비닛",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "클라우드",
            ["BtnDelete"] = "삭제",
            ["ConfirmDeleteTitle"] = "디스크에서 게임을 삭제할까요?",
            ["ConfirmDeleteMsgFmt"] = "파일 \"{1}\" ({0})이(가) 디스크에서 영구 삭제됩니다. 저장 데이터는 유지됩니다.",
            ["CtxDeleteGame"] = "게임 삭제...",
            ["CtxOpenFolder"] = "폴더 열기",
            ["ErrDeleteCloudBlocked"] = "STORM GAMES WORLD 클라우드 게임은 디스크에서 삭제할 수 없습니다.",
            ["OptSgwDirectPlay"] = "STORM GAMES WORLD 카탈로그에서 게임 바로 실행 (수동 다운로드 없음)",
            ["SgwStreamLaunchingTitle"] = "STORM GAMES WORLD에서 게임 불러오는 중...",
            ["ToastGameDeletedFmt"] = "게임이 삭제되었습니다: {0}",
            ["RemovableDrivesLabel"] = "이동식 드라이브 (USB / microSD):",
        },

        ["hi"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "गेमपैड हॉटकी (XInput)",
            ["KeySlotPrevLabel"] = "पिछला स्लॉट",
            ["KeySlotNextLabel"] = "अगला स्लॉट",
            ["KeyVolUpLabel"] = "आवाज बढ़ाएं",
            ["KeyVolDownLabel"] = "आवाज घटाएं",
            ["SetPressGamepadWait"] = "बटन/स्टिक दबाएं...",
            ["SetResetGamepadHotkeysBtn"] = "गेमपैड हॉटकी रीसेट करें",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Nintendo 64, Nintendo 64DD, Nintendo iQue Player और Seta Aleck 64 एमुलेटर",

            ["MenuFile"] = "फ़ाइल",

            ["MenuEmulation"] = "एमुलेशन",

            ["MenuSkins"] = "स्किन और ओवरले",

            ["MenuSettings"] = "सेटिंग्स",

            ["MenuHelp"] = "सहायता",

            ["MenuOpenRom"] = "गेम ROM खोलें...",

            ["MenuScanFolder"] = "गेम फ़ोल्डर जोड़ें...",

            ["MenuRescanLibrary"] = "लाइब्रेरी फिर से स्कैन करें",

            ["MenuExit"] = "बाहर निकलें",

            ["MenuResume"] = "जारी रखें",

            ["MenuPause"] = "विराम",

            ["MenuReset"] = "कंसोल रीसेट करें",

            ["MenuQuickSave"] = "त्वरित सेव",

            ["MenuQuickLoad"] = "त्वरित लोड",

            ["MenuCheckUpdates"] = "अपडेट जांचें...",

            ["MenuAbout"] = "STORM N64 के बारे में",

            ["LaunchGame"] = "गेम चलाएं",

            ["ActionClose"] = "बंद करें",

            ["ActionCancel"] = "रद्द करें",

            ["TrayReady"] = "तैयार",

            ["TrayOpenWindow"] = "मुख्य विंडो खोलें",

            ["TrayContinue"] = "गेम जारी रखें",

            ["TrayPause"] = "एमुलेशन रोकें",

            ["TraySettings"] = "सेटिंग्स",

            ["TrayExit"] = "बाहर निकलें",

            ["SettingsSavedMsg"] = "कॉन्फ़िगरेशन सहेजा गया",

            ["SearchLibraryPlaceholder"] = "लाइब्रेरी में गेम खोजें...",

            ["SearchSettingsPlaceholder"] = "सेटिंग्स खोजें...",

            ["SaveSettingsBtn"] = "सेटिंग्स सहेजें",

            ["TabCoreOpt"] = "सिस्टम",

            ["TabVideo"] = "वीडियो",

            ["TabCoversBadges"] = "लाइब्रेरी और कवर",

            ["TabMultiplayer"] = "पेरिफेरल्स (4P / जैपर / 64DD)",

            ["TabAudio"] = "ऑडियो",

            ["TabSkins"] = "3D स्किन और ओवरले",

            ["TabInput"] = "इनपुट",

            ["TabRA"] = "RetroAchievements",

            ["TabThemes"] = "सामान्य",

            ["SecCoversTitle"] = "कवर आर्ट स्रोत (डिफ़ॉल्ट रूप से बंद)",

            ["SecBadgesTitle"] = "गेम कार्ड बैज",

            ["OptLibretroCovers"] = "Libretro कवर दिखाएं (N64 / 64DD)",

            ["OptRaCovers"] = "RetroAchievements बैज (ROM हैश द्वारा)",

            ["OptPlatformBadge"] = "प्लेटफ़ॉर्म बैज दिखाएं (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "क्षेत्र बैज दिखाएं (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "हार्डवेयर बैज दिखाएं (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "RetroAchievements ट्रॉफी बैज दिखाएं",

            ["BtnClearCoverCache"] = "कवर कैश साफ़ करें",

            ["BtnFetchCoversNow"] = "अभी कवर डाउनलोड करें",

            ["OptProfileTitle"] = "प्रदर्शन मोड",

            ["OptLite"] = "लाइट (पुराने PC / पावर सेविंग)",

            ["OptBalanced"] = "संतुलित (अनुशंसित)",

            ["OptPerformance"] = "परफॉर्मेंस (आधुनिक PC)",

            ["OptAccuracy"] = "उच्च सटीकता (हाई एक्यूरेसी)",

            ["MpSectionTitle"] = "N64 पेरिफेरल्स व को-ऑप: 4P Controllers, जैपर और 64DD",

            ["MpDisconnected"] = "डिस्कनेक्टेड",

            ["MpModeLoopback"] = "लोकल लूपबैक लिंक",

            ["MpBtnConnect"] = "शुरू / कनेक्ट करें",

            ["MpBtnDisconnect"] = "डिस्कनेक्ट",

            ["MpBtnScanLan"] = "LAN / Wi-Fi रूम स्कैन करें",

            ["RaCenterTitle"] = "RETROACHIEVEMENTS हब",

            ["RaTestConn"] = "कनेक्शन जांचें",

            ["RaRefreshProfile"] = "प्रोफ़ाइल और अंक रीफ़्रेश करें",

            ["RaSyncQueue"] = "ऑफ़लाइन कतार सिंक करें",

            ["RaAccountSettings"] = "खाता और लॉगिन",

            ["RaOpenWeb"] = "RetroAchievements.org पर खोलें",

            ["RaFilterAll"] = "सभी",

            ["RaFilterUnlocked"] = "अनलॉक",

            ["RaFilterLocked"] = "लॉक",

            ["RaFilterMissable"] = "मिस होने योग्य",

            ["RaFilterLeaderboards"] = "लीडरबोर्ड",

            ["PauseBadge"] = "रुका हुआ",

            ["PauseTabSlots"] = "सेव स्लॉट (10)",

            ["PauseTabSkins"] = "स्किन और ओवरले",

            ["PauseTabVideo"] = "वीडियो और पावर",

            ["PauseTabAudio"] = "ऑडियो मिक्सर",

            ["PauseTabLink"] = "लिंक / मल्टीप्लेयर",

            ["PauseTabSensors"] = "सेंसर और कोर",

            ["PauseTabRam"] = "RAM खोजक",

            ["PauseExitLib"] = "लाइब्रेरी पर जाएं",

            ["UpdateCheckingTitle"] = "अपडेट की जांच की जा रही है...",

            ["UpdateCheckingSubtitle"] = "GitHub Releases API (ReiKatari/STORM_N64) और STORM GAMES WORLD मिरर की जांच हो रही है...",

            ["UpdateAvailableTitle"] = "अपडेट उपलब्ध है",

            ["UpdateCurrentLabel"] = "वर्तमान",

            ["UpdateNewLabel"] = "नया",

            ["UpdateWhatsNewLabel"] = "नया क्या है:",

            ["UpdateNowBtn"] = "अभी अपडेट करें",

            ["UpdateRemindLaterBtn"] = "बाद में याद दिलाएं",

            ["UpdateSkipVersionBtn"] = "संस्करण छोड़ें",

            ["UpdateOpenPageBtn"] = "रिलीज़ पेज खोलें",

            ["UpdatePreparing"] = "डाउनलोड तैयार किया जा रहा है...",

            ["UpdateUpToDateTitle"] = "नवीनतम संस्करण स्थापित है",

            ["UpdateUpToDateMsg"] = "आप नवीनतम संस्करण STORM N64 {0} का उपयोग कर रहे हैं (स्रोत: {1})।",

            ["UpdateErrorTitle"] = "अपडेट जांच त्रुटि",

            ["UpdateErrorDefault"] = "अपडेट जानकारी प्राप्त नहीं की जा सकी।",

            ["UpdateErrorDownload"] = "अपडेट फ़ाइल डाउनलोड या सत्यापित करने में विफल।",

            ["UpdateRetryBtn"] = "पुनः प्रयास करें",

            ["UpdateOkBtn"] = "ठीक है",

            ["UpdateSizeMbFmt"] = "{0:F1} MB",

            ["UpdateSpeedMbFmt"] = "{0:F1} MB/s",

            ["RomFoldersTitle"] = "ROM फ़ोल्डर (गेम लाइब्रेरी)",

            ["RomFoldersDesc"] = "बिल्ट-इन roms फ़ोल्डर और मानक निर्देशिकाएं भी अपने आप स्कैन होती हैं।",

            ["BtnAddFolder"] = "ROM फ़ोल्डर",

            ["BtnRemoveFolder"] = "हटाएं",

            ["RomFoldersEmpty"] = "अभी तक कोई कस्टम ROM फ़ोल्डर नहीं जोड़ा गया है।",

            ["BtnBrowse"] = "ब्राउज़ करें",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "FSR गुणवत्ता प्रीसेट:",

            ["FsrQuality0"] = "नेटिव AA (100%)",

            ["FsrQuality1"] = "सुपर गुणवत्ता (80%)",

            ["FsrQuality2"] = "गुणवत्ता (67%)",

            ["FsrQuality3"] = "संतुलित (59%)",

            ["FsrQuality4"] = "प्रदर्शन (50%)",

            ["FsrQuality5"] = "अल्ट्रा प्रदर्शन (33%)",

            ["FsrSharpnessLabel"] = "FSR RCAS तीक्ष्णता:",

            ["Depth3dSection"] = "3D गहराई, प्रभाव और रंग",

            ["Depth3dModeLabel"] = "3D गहराई मोड:",

            ["Depth3dMode0"] = "बंद",

            ["Depth3dMode1"] = "3D पैरालैक्स (विंडो गहराई)",

            ["Depth3dMode2"] = "स्टीरियोस्कोपिक 3D एनाग्लिफ़ (लाल / सियान)",

            ["Depth3dMode3"] = "स्टीरियोस्कोपिक 3D साइड-बाय-साइड (XR / VR)",

            ["Depth3dStrengthLabel"] = "3D गहराई तीव्रता:",

            ["FrameGenToggle"] = "फ़्रेम जनरेशन (60 -> 120 FPS)",

            ["FrameGenNote"] = "120 Hz डिस्प्ले के लिए वैकल्पिक मध्य-फ़्रेम इंटरपोलेशन (+~16.7 ms इनपुट विलंब)। RetroAchievements Hardcore संगत।",

            ["GpuRendererLabel"] = "रेंडरर:",

            ["GpuMinReqLabel"] = "न्यूनतम: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "कैटलॉग",

            ["NavLibrary"] = "लाइब्रेरी",

            ["NavFavorites"] = "पसंदीदा",

            ["NavRecent"] = "हाल के",

            ["NavSkins"] = "3D स्किन",

            ["NavAchievements"] = "उपलब्धियां",

            ["NavSettings"] = "सेटिंग्स",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "आधिकारिक Nintendo 64 / 64DD / iQue / Aleck 64 गेम व अनुवाद सूची",

            ["CatalogSearchPlaceholder"] = "कैटलॉग में गेम और अनुवाद खोजें...",

            ["CatalogRefreshBtn"] = "रीफ़्रेश करें",

            ["CatalogFolderLabel"] = "डाउनलोड फ़ोल्डर:",

            ["CatalogRegionAll"] = "सभी क्षेत्र",
            ["CatalogSourceInstalled"] = "इंस्टॉल किए गए",
            ["CatalogSourceOtherTeams"] = "अन्य टीमें",
            ["HudRewindSpeedFmt"] = "रिवाइंड ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "रिवाइंड",
            ["HudFfSpeedTitle"] = "गति",
            ["HudFfMaxLabel"] = "MAX",
            ["HudRewindEmpty"] = "रिवाइंड के लिए कोई फ्रेम नहीं",
            ["CatalogFilterAll"] = "सभी",

            ["CatalogFilterTranslations"] = "अनुवाद",

            ["CatalogFilterUpdatesFmt"] = "अपडेट ({0})",

            ["CatalogDownloadBtn"] = "डाउनलोड करें",

            ["CatalogUpdateFmt"] = "अपडेट करें ({0} -> {1})",

            ["CatalogUpdateBtn"] = "अपडेट करें",

            ["CatalogTranslateBtn"] = "अनुवाद डाउनलोड करें (RUS)",

            ["CatalogInstalledBadge"] = "इंस्टॉल है",

            ["CatalogUpdateTooltip"] = "सभी सेव (.sav), सेव स्टेट, .raprog, चीट्स और पसंदीदा स्वचालित रूप से माइग्रेट हो जाते हैं और पुरानी फ़ाइल हटा दी जाती है।",

            ["CatalogCancelBtn"] = "रद्द करें",

            ["CatalogEmptyMsg"] = "कोई गेम नहीं मिला। रीफ़्रेश करें या फ़िल्टर बदलें।",

            ["CatalogLoadingMsg"] = "STORM GAMES WORLD कैटलॉग लोड हो रहा है...",

            ["CatalogDownloadingFmt"] = "डाउनलोड हो रहा है: {0}",

            ["CatalogDoneMsgFmt"] = "पूर्ण: {0}",

            ["BtnUpdateFromSgw"] = "STORM GAMES WORLD से अपडेट करें",

            ["BadgeUpdatePrefix"] = "अपडेट",

            ["UpdateSourceLabel"] = "डाउनलोड स्रोत",

            ["DefaultUpdateSourceSetting"] = "डिफ़ॉल्ट अपडेट स्रोत:",

            ["AutoCheckGameUpdatesSetting"] = "गेम और अनुवाद अपडेट की पृष्ठभूमि जांच (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "सेव (.sav), सेव स्टेट, चीट्स और पसंदीदा स्वचालित रूप से माइग्रेट होते हैं।",

            ["CatalogMetaTitle"] = "गेम का नाम:",

            ["CatalogMetaRegion"] = "क्षेत्र:",

            ["CatalogMetaVersion"] = "संस्करण:",

            ["CatalogMetaCodeName"] = "कोड नाम:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "अनुवादक:",

            ["CatalogMetaTranslationVersion"] = "अनुवाद संस्करण:",

            ["CatalogMetaSize"] = "आकार:",

            ["CatalogNotesShow"] = "अनुवाद नोट्स दिखाएं",

            ["CatalogNotesHide"] = "अनुवाद नोट्स छिपाएं",

            ["CatalogHttp404Error"] = "फ़ाइल सर्वर पर मौजूद नहीं है या अस्थायी रूप से अनुपलब्ध है (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "STORM GAMES WORLD पर {0} गेम अपडेट उपलब्ध हैं",

            ["CatalogBannerOpenUpdates"] = "देखें",

            ["CatalogReasonRusAvailable"] = "रूसी अनुवाद उपलब्ध है",

            ["CatalogReasonTransUpdate"] = "अनुवाद अपडेट उपलब्ध है",

            ["CatalogReasonNewVersion"] = "नया ROM संस्करण उपलब्ध है",

            ["CatalogTransTypeTextAndTextures"] = "टेक्स्ट और टेक्सचर",

            ["CatalogTransTypeTextOnly"] = "केवल टेक्स्ट",

            ["CatalogTransTypeTextAndVoice"] = "टेक्स्ट और आवाज़",

            ["CatalogTransTypeFull"] = "पूर्ण अनुवाद",

            ["CatalogTransTypeVoice"] = "आवाज़",

            ["CatalogTransTypeSubtitles"] = "उपशीर्षक",

            ["FsrInterlockLiteBanner"] = "लाइट (पुराने PC) प्रोफ़ाइल सक्रिय - AMD FSR 3 और फ़्रेम जनरेशन (60 -> 120 FPS) लॉक हैं",

            ["FsrInterlockSwitchBalancedBtn"] = "संतुलित पर स्विच करें",

            ["FsrInterlockShaderBanner"] = "कस्टम शेडर सक्रिय (.slangp: {0}) - अंतर्निहित AMD FSR अक्षम है",

            ["FsrInterlockResetShaderBtn"] = "शेडर रीसेट करें (.slangp)",

            ["FsrInterlockActiveFsr1"] = "सक्रिय: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "सक्रिय: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "फ़्रेम जनरेशन 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "शार्पनेस और गुणवत्ता प्रीसेट सेट करने के लिए AMD FSR 1 या AMD FSR 3 फ़िल्टर चुनें",

            ["FsrInterlockRequiresFsrHint"] = "केवल AMD FSR 1 या AMD FSR 3 चुने जाने पर उपलब्ध",

            ["FsrInterlockControlsShaderDisabled"] = "अक्षम: कस्टम .slangp शेडर सक्रिय है",

            ["FsrInterlockFrameGenLockReason"] = "लाइट (पुराने PC) प्रोफ़ाइल में लॉक है। 60 -> 120 FPS सक्षम करने के लिए संतुलित पर स्विच करें।",

            ["FsrInterlockFsr3LockHint"] = "लाइट प्रोफ़ाइल में AMD FSR 3 लॉक है (Bilinear या AMD FSR 1 का उपयोग करें)।",

            ["FsrInterlockFsr3RejectedMsg"] = "लाइट प्रोफ़ाइल में AMD FSR 3 उपलब्ध नहीं है - Bilinear पर वापस कर दिया गया।",

            ["FsrInterlockLockedTag"] = "लॉक",

            ["ModFilterAll"] = "सभी मॉड",

            ["SystemLcdFilterLabel"] = "सिस्टम LCD फ़िल्टर:",

            ["UpscalingAlgorithmLabel"] = "अपस्केलिंग एल्गोरिदम:",

            ["FilterNearest"] = "कोई नहीं (Nearest)",

            ["FilterBilinear"] = "लीनियर",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "LCD सबपिक्सेल",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "स्कैनलाइन्स",

            ["FilterSharpBilinear"] = "शार्प बाइलीनियर",

            ["UnitMb"] = "MB",

            ["UnitKb"] = "KB",

            ["UnitBytes"] = "बाइट्स",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "फ़्रेम",

            ["UnitPts"] = "अंक",

            ["CommonError"] = "त्रुटि",

            ["SizeMbFmt"] = "{0:0.1} MB",

            ["SizeKbFmt"] = "{0:0} KB",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} MB",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "तैयार",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "एकीकृत STORM N64 कोर तैयार",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "कॉन्फ़िगरेशन सहेजा गया",

            ["UiSelectOrDropRom"] = "लाइब्रेरी से गेम चुनें या विंडो में ROM फ़ाइल छोड़ें",

            ["UiLaunchFailedFmt"] = "{0} लॉन्च करने में विफल",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3} अंक)",

            ["UiUnsupportedFileFmt"] = "असमर्थित या दूषित फ़ाइल: {0}",

            ["MainCoresVersionFmt"] = "एकीकृत STORM N64 कोर | storm_n64_core संस्करण: {0}",

            ["AboutOpenSourceDesc"] = "100% निःशुल्क ओपन-सोर्स सॉफ़्टवेयर (MPL-2.0): कोई विज्ञापन, सदस्यता या टेलीमेट्री नहीं।",

            ["PrivacyPolicyLink"] = "गोपनीयता नीति",

            ["ThirdPartyLicensesLink"] = "तृतीय-पक्ष लाइसेंस",

            ["DialogRomFilterName"] = "Nintendo 64 / 64DD / iQue / Aleck 64 ROMs",

            ["BentoHardwareHeader"] = "सक्रिय कोर और 3D स्किन",

            ["BentoCoreNotLoaded"] = "कोर लोड नहीं है",

            ["BentoCoresPrefix"] = "कोर:",

            ["SetSecStormCoreCompiler"] = "STORM CORE और STORM COMPILER",

            ["SetEnableStormCompiler"] = "STORM COMPILER सक्षम करें (VR4300/RDP त्वरण + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "STORM COMPILER मोड:",

            ["StormCompilerModeBalanced"] = "संतुलित",

            ["StormCompilerModePerformance"] = "प्रदर्शन",

            ["StormCompilerModeMaximum"] = "अधिकतम (अनुशंसित)",

            ["StormCompilerOffLabel"] = "बंद (Scalar)",

            ["BentoCompilerPrefix"] = "कम्पाइलर:",

            ["SetSecPerformanceTiming"] = "प्रदर्शन, टाइमिंग और रिवाइंड",

            ["SetSecCoreBios"] = "कंसोल क्षेत्र और 64DD डिस्क",

            ["BentoConfigureSkinsBtn"] = "3D स्किन और ओवरले कॉन्फ़िगर करें",

            ["HeroViewFullCoverTip"] = "कवर को पूर्ण स्क्रीन में देखने के लिए क्लिक करें",

            ["HeroEmptyTitle"] = "लाइब्रेरी से गेम चुनें या ROM ड्रॉप करें",

            ["HeroDesc"] = "Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64, 3D स्किन और IPS/UPS/BPS पैच सपोर्ट।",

            ["HeroLaunchGame"] = "गेम शुरू करें",

            ["HeroGameDetails"] = "गेम विवरण",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - लॉन्च के लिए तैयार",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = "कोई भी .z64, .n64, .v64, .ndd, .wad, .u3, .zip या .7z फ़ाइल छोड़ें या फ़ोल्डर चुनें।",

            ["HeroMetaFmt"] = "कोड: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "प्रारंभ: {0} | पूर्ण स्क्रीन ज़ूम के लिए कवर क्लिक करें।",

            ["HeroPlaysNoCoverFmt"] = "प्रारंभ: {0} | चीट्स और सेव सेट करने के लिए गेम विवरण खोलें।",

            ["FilterAll"] = "सभी गेम",

            ["FilterFavorites"] = "पसंदीदा",

            ["FilterWithAchievements"] = "उपलब्धियों के साथ",

            ["ViewTable"] = "तालिका",

            ["ViewGrid"] = "ग्रिड",

            ["PickRomFolderTitle"] = "Nintendo 64 / 64DD / iQue / Aleck 64 गेम फ़ोल्डर चुनें",

            ["FolderAddedFmt"] = "फ़ोल्डर जोड़ा गया: {0}",

            ["ColPlatform"] = "प्लेटफ़ॉर्म",

            ["ColGameTitle"] = "गेम शीर्षक",

            ["ColRegion"] = "क्षेत्र",

            ["ColCode"] = "कोड",

            ["ColSize"] = "आकार",

            ["ColPlays"] = "प्रारंभ",

            ["ColLastPlayed"] = "अंतिम बार खेला गया",

            ["InspectorTitle"] = "कार्ट्रिज निरीक्षक",

            ["InspectorSelectGame"] = "गेम चुनें",

            ["InspectorQuickSlots"] = "त्वरित सेव स्लॉट (1..4)",

            ["InspectorSystemProfile"] = "सिस्टम प्रोफ़ाइल",

            ["InspectorActiveCore"] = "सक्रिय कोर:",

            ["InspectorSkin"] = "3D स्किन:",

            ["InspectorOverlay"] = "ओवरले:",

            ["InspectorBtnProps"] = "गुण",

            ["InspectorBtnCheats"] = "चीट्स",

            ["InspectorBtnSaves"] = "सेव",

            ["InspectorSelectInList"] = "सूची से गेम चुनें",

            ["SlotEmptyWord"] = "खाली",

            ["SlotNumberFmt"] = "स्लॉट {0}",

            ["SlotEmptyLabel"] = "खाली स्लॉट",

            ["CmdSearchHint"] = "कमांड या गेम का नाम दर्ज करें...",

            ["CmdEscHint"] = "बंद करने के लिए ESC",

            ["CmdLaunchTitle"] = "चयनित गेम शुरू करें",

            ["CmdLaunchSub"] = "सक्रिय Nintendo 64 / 64DD / iQue / Aleck 64 ROM तुरंत चलाएं",

            ["CmdSkinsTitle"] = "3D स्किन और ओवरले",

            ["CmdSkinsSub"] = "सभी 4 N64 प्लेटफ़ॉर्म के लिए 70 अनोखे 3D स्किन",

            ["CmdSettingsTitle"] = "सेटिंग्स खोलें",

            ["CmdSettingsSub"] = "एकीकृत STORM N64 कोर, वीडियो फ़िल्टर, ऑडियो मिक्सर और इनपुट",

            ["CmdRescanTitle"] = "गेम फ़ोल्डर पुनः स्कैन करें",

            ["CmdRescanSub"] = ".z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z फ़ाइलें खोजें",

            ["CmdCheckUpdatesTitle"] = "अपडेट जाँचें",

            ["CmdCheckUpdatesSub"] = "GitHub और STORM GAMES WORLD मिरर जाँच",

            ["CoverAutoLoading"] = "Libretro Thumbnails से कवर लोड हो रहा है...",

            ["CoverAutoDisabled"] = "स्वतः कवर डाउनलोड अक्षम है। 'कवर डाउनलोड करें' पर क्लिक करें।",

            ["CoverDownloadBtn"] = "कवर डाउनलोड करें",

            ["CoverRefreshBtn"] = "कवर ताज़ा करें",

            ["CoverSearching"] = "कवर खोजा जा रहा है...",

            ["CoverNotFoundLibretro"] = "Libretro Thumbnails डेटाबेस में कवर नहीं मिला।",

            ["DropImportTitle"] = "लॉन्च और आयात करने के लिए फ़ाइलें छोड़ें",

            ["DropImportSub"] = ".z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z और फ़ोल्डर समर्थित हैं",

            ["RomDetailsTabInfo"] = "कार्ट्रिज जानकारी",

            ["RomDetailsTabSaves"] = "सेव (10 स्लॉट)",

            ["RomFieldTitle"] = "गेम शीर्षक:",

            ["RomFieldFile"] = "फ़ाइल:",

            ["RomFieldExtension"] = "एक्सटेंशन:",

            ["RomFieldPlatform"] = "प्लेटफ़ॉर्म:",

            ["RomFieldHeader"] = "ROM हेडर:",

            ["RomFieldCode"] = "गेम कोड:",

            ["RomFieldRegion"] = "क्षेत्र:",

            ["RomFieldSize"] = "आकार:",

            ["RomFieldRaHash"] = "RetroAchievements हैश:",

            ["RomFieldSavSave"] = "बैटरी सेव (.sav):",

            ["RomFieldSavSize"] = ".sav आकार:",

            ["RomSavNotCreated"] = "अभी तक नहीं बना",

            ["CheatsHardcoreLocked"] = "RetroAchievements हार्डकोर मोड सक्रिय: चीट्स लॉक हैं।",

            ["CheatsNoneAdded"] = "अभी तक कोई चीट नहीं जोड़ा गया।",

            ["CheatNamePlaceholder"] = "चीट का नाम",

            ["CheatCodePlaceholder"] = "कोड (GameShark, ActionReplay या GameGenie)",

            ["BtnAddCheatCode"] = "चीट कोड जोड़ें",
            ["BtnAddToCheatCode"] = "कोड में जोड़ें",
            ["FilterAllPlatforms"] = "सभी प्लेटफ़ॉर्म",

            ["BootInitCore"] = "कोर और 3D स्किन प्रारंभ हो रहा है...",

            ["BootCoreSkipHintFmt"] = "कोर: {0} | 60 Hz | स्किप करने के लिए क्लिक करें",

            ["SkinNoneUpper"] = "कोई स्किन नहीं",

            ["SkinNoneLabel"] = "बिना स्किन",

            ["HudSkinBtn"] = "3D स्किन",

            ["HudOverlayBtn"] = "बटन ओवरले",

            ["HudRewindBtn"] = "रिवाइंड",

            ["HudFastForwardFmt"] = "तेज़ गति ({0:0.#}x)",

            ["HudFullscreenBtn"] = "पूर्ण स्क्रीन (F11)",

            ["HudSaveStateBtn"] = "सहेजें (F5)",

            ["HudLoadStateBtn"] = "लोड करें (F8)",

            ["HudScreenshotBtn"] = "स्क्रीनशॉट (F12)",

            ["HudPauseBtn"] = "पॉज़ (Esc)",

            ["HudExitBtn"] = "बाहर निकलें",

            ["HudRumbleSuffix"] = " | कंपन",

            ["HudRewindDone"] = "रिवाइंड पूरा हुआ",

            ["HudScreenshotSavedFmt"] = "स्क्रीनशॉट सहेजा गया: {0}",

            ["HudScreenshotErrFmt"] = "स्क्रीनशॉट त्रुटि: {0}",

            ["PauseEscResume"] = "ESC - जारी रखें",

            ["PauseBtnResume"] = "जारी रखें",

            ["PauseBtnRewind"] = "रिवाइंड",

            ["PauseBtnReset"] = "रीसेट करें",

            ["PauseBtnExitLib"] = "लाइब्रेरी में जाएँ",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS हार्डकोर",

            ["PauseSaveBtn"] = "सहेजें",

            ["PauseLoadBtn"] = "लोड करें",

            ["PauseActivePlatFmt"] = "सक्रिय प्लेटफ़ॉर्म: {0}",

            ["PausePatchesTitle"] = "ROM पैच",

            ["PauseApplyPatchBtn"] = "IPS/UPS/BPS पैच लागू करें...",

            ["PausePickPatchTitle"] = "पैच फ़ाइल चुनें (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "चीट प्रबंधक",

            ["RamTapNewSearch"] = "RAM स्नैपशॉट लेने के लिए 'नई खोज' दबाएँ",

            ["RamBtnNewSearch"] = "नई खोज",

            ["RamRegionLabel"] = "मेमोरी क्षेत्र:",

            ["RamSizeLabel"] = "मान आकार:",

            ["Ram8Bit"] = "8-बिट (1 बाइट)",

            ["Ram16Bit"] = "16-बिट (2 बाइट)",

            ["Ram32Bit"] = "32-बिट (4 बाइट)",

            ["RamSearchValueHint"] = "खोज मान",

            ["RamWriteValueHint"] = "लेखन मान",

            ["RamSnapshotFmt"] = "स्नैपशॉट बनाया गया: {0} पते",

            ["RamEq"] = "बराबर",

            ["RamGt"] = "अधिक",

            ["RamLt"] = "कम",

            ["RamInc"] = "बढ़ा",

            ["RamDec"] = "घटा",

            ["RamHitRowFmt"] = "{0}  |  वर्तमान: {1} (0x{2:X})",

            ["RamBtnWrite"] = "लिखें",

            ["RamWroteFmt"] = "{1} पर {0} लिखा गया",

            ["RamMatchesFmt"] = "मिलान मिले: {0}",

            ["CoreConsoleReset"] = "कंसोल रीसेट हुआ",

            ["CoreSlowdownHardcoreBlocked"] = "हार्डकोर मोड में स्लोडाउन अक्षम है",

            ["CoreStepHardcoreBlocked"] = "हार्डकोर मोड में फ़्रेम-स्टेप अक्षम है",

            ["CorePatchHardcoreBlocked"] = "हार्डकोर मोड में खेल के दौरान पैच लागू करना अक्षम है",

            ["CorePatchAppliedFmt"] = "पैच लागू हुआ: {0}",

            ["CoreStateSavedFmt"] = "स्लॉट {0} में स्टेट सहेजा गया",

            ["CoreStateLoadedFmt"] = "स्लॉट {0} से स्टेट लोड हुआ",

            ["CoreLoadHardcoreBlocked"] = "हार्डकोर मोड में स्टेट लोड करना अक्षम है",

            ["CoreRewindHardcoreBlocked"] = "हार्डकोर मोड में रिवाइंड अक्षम है",

            ["CoreLinkTimeoutFmt"] = "लिंक टाइमआउट: {0}:{1}",

            ["CoreLinkActiveFmt"] = "लिंक सक्रिय: {0}",

            ["CoreLinkErrorFmt"] = "लिंक त्रुटि ({0}): {1}",

            ["CoreLinkDisconnected"] = "लिंक डिस्कनेक्ट हुआ",

            ["CoreRamHardcoreBlocked"] = "हार्डकोर मोड में RAM खोजक अक्षम है",

            ["CoreWriteRamHardcoreBlocked"] = "हार्डकोर मोड में मेमोरी लेखन अक्षम है",

            ["CoreHardcoreActivated"] = "हार्डकोर सक्रिय: कंसोल रीसेट, चीट्स और लोडिंग अक्षम",

            ["CoreSwitchedCasual"] = "कैज़ुअल मोड पर स्विच किया गया (बिना रीसेट)",

            ["CoreAchFallbackFmt"] = "उपलब्धि #{0}",

            ["CoreChallengeFallbackFmt"] = "चुनौती #{0}",

            ["CoreLbFallbackFmt"] = "लीडरबोर्ड #{0}",

            ["CheatDefaultName"] = "चीट",

            ["GpuBackendAuto"] = "ऑटो (Vulkan -> OpenGL/ANGLE -> सॉफ़्टवेयर, न्यूनतम OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "सॉफ़्टवेयर Skia CPU (GPU हेतु न्यूनतम OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (न्यूनतम OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements: सेटिंग्स -> RetroAchievements से साइन इन करें",

            ["RaUiConnecting"] = "retroachievements.org से कनेक्ट हो रहा है...",

            ["RaUiRefreshFailed"] = "प्रोफ़ाइल रीफ़्रेश विफल",

            ["RaUiTestingServer"] = "RetroAchievements सर्वर की जाँच हो रही है...",

            ["RaUiSyncingQueue"] = "ऑफ़लाइन कतार सिंक हो रही है...",

            ["RaUiSyncedQueueFmt"] = "सिंक किया गया: {0} | लंबित: {1}",

            ["RaUiLibraryGamesHeader"] = "लाइब्रेरी गेम - उपलब्धियाँ और लीडरबोर्ड देखने के लिए क्लिक करें",

            ["RaUiNoGames"] = "लाइब्रेरी में अभी कोई गेम नहीं है।",

            ["RaUiPendingHash"] = "हैश लंबित",

            ["RaUiInspectBtn"] = "देखें ->",

            ["RaUiConnectedFmt"] = "कनेक्टेड: {0}",

            ["RaUiNotConnected"] = "कनेक्ट नहीं (सेटिंग्स -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "हार्डकोर: {0} अंक  |  कैज़ुअल: {1} अंक  |  रैंक: #{2}  |  कतार: {3}",

            ["RaUiPointsZero"] = "अंक: 0 अंक",

            ["RaUiModeHardcoreLong"] = "मोड: हार्डकोर (स्टेट लोड, रिवाइंड, चीट्स, RAM खोज, ओवरक्लॉक और स्लोडाउन अक्षम)",

            ["RaUiModeCasualLong"] = "मोड: कैज़ुअल (मानक)",

            ["RaUiSignInFirst"] = "पहले सेटिंग्स में RetroAchievements में साइन इन करें।",

            ["RaUiLoadingForGameFmt"] = "{0} की उपलब्धियाँ लोड हो रही हैं...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4} अंक) | {5} लीडरबोर्ड",

            ["RaUiNoSetHashFmt"] = "{0} (हैश {1}) के लिए कोई आधिकारिक RetroAchievements सेट नहीं मिला।",

            ["RaUiSelectedHeader"] = "चयनित गेम की उपलब्धियाँ और लीडरबोर्ड",

            ["RaUiSelectAnyHint"] = "उपलब्धियाँ और लीडरबोर्ड देखने के लिए नीचे कोई गेम चुनें या शुरू करें।",

            ["RaUiNoLeaderboards"] = "इस गेम के लिए कोई लीडरबोर्ड उपलब्ध नहीं है।",

            ["RaUiMissableTag"] = " [छूटने योग्य]",

            ["RaUiChallengeTag"] = " [चुनौती सक्रिय]",

            ["RaBadgeLocked"] = "लॉक",

            ["RaBadgeHardcore"] = "हार्डकोर",

            ["RaBadgeCasual"] = "कैज़ुअल",

            ["RaBannerHardcore"] = "RetroAchievements - हार्डकोर",

            ["RaBannerCasual"] = "RetroAchievements - कैज़ुअल",

            ["RaTrophyUnlockedFmt"] = "ट्रॉफ़ी अनलॉक [{0}] (+{1} अंक)",

            ["RaChallengeManyFmt"] = "चुनौती सक्रिय ({0}): {1}",

            ["RaChallengeSingleFmt"] = "चुनौती सक्रिय: {0}",

            ["RaLbBannerFmt"] = "लीडरबोर्ड: {0}",

            ["RaLbSubmittedFmt"] = "लीडरबोर्ड सबमिट: {0} ({1})",

            ["RaLbCanceledFmt"] = "लीडरबोर्ड रद्द: {0}",

            ["RaSvcLoggedOut"] = "RetroAchievements से साइन आउट किया गया।",

            ["RaSvcCredsReq"] = "RetroAchievements उपयोगकर्ता नाम और पासवर्ड दर्ज करें।",

            ["RaSvcConnectedFmt"] = "कनेक्टेड: {0} | हार्डकोर: {1} अंक | कैज़ुअल: {2} अंक",

            ["RaSvcLoginError"] = "लॉगिन विफल",

            ["RaSvcInvalidCreds"] = "अमान्य क्रेडेंशियल",

            ["RaSvcNetErrFmt"] = "RA नेटवर्क त्रुटि: {0}",

            ["RaSvcTestOkFmt"] = "ठीक ({0} ms) - {1} | हार्डकोर: {2} | कैज़ुअल: {3}",

            ["RaSvcTokenRejectedFmt"] = "टोकन अस्वीकृत ({0} ms)",

            ["RaSvcReachableFmt"] = "सर्वर उपलब्ध ({0} ms) - ट्रॉफ़ी के लिए साइन इन करें",

            ["RaSvcErrFmt"] = "त्रुटि: {0}",

            ["RaSvcProfileUpdatedFmt"] = "प्रोफ़ाइल अपडेट हुई: {0} ({1} अंक)",

            ["RaSvcGameFallbackFmt"] = "गेम #{0}",

            ["RaSvcInsufficientData"] = "RetroAchievements सत्र के लिए अपर्याप्त डेटा।",

            ["RaSvcHashNotFoundFmt"] = "हैश {0} वाला गेम RetroAchievements में नहीं मिला।",

            ["RaSvcRecognizedFmt"] = "गेम पहचाना गया ({0}), RA सर्वर की प्रतीक्षा में।",

            ["RaSvcCheckErrFmt"] = "RA गेम जाँच त्रुटि: {0}",

            ["SgwMissingDownloadUrl"] = "डाउनलोड URL अनुपलब्ध",

            ["SgwHtmlInsteadOfRom"] = "सर्वर ने ROM बाइनरी के बजाय HTML लौटाया",

            ["SgwExtractingArchive"] = "संग्रह निकाला जा रहा है...",

            ["SgwArchiveNoValidRom"] = "आर्काइव में वैध N64/64DD ROM नहीं है",

            ["SgwStagedVerifyFailed"] = "डाउनलोड की गई ROM सत्यापन विफल",

            ["SgwUnsafeDestName"] = "असुरक्षित गंतव्य फ़ाइल नाम",

            ["SgwMigratingSaves"] = "सेव माइग्रेट किए जा रहे हैं...",

            ["SgwFinalVerifyFailed"] = "अंतिम ROM सत्यापन विफल",

            ["SgwInspectFailed"] = "डाउनलोड की गई ROM का निरीक्षण विफल",

            ["SgwUnexpectedRespFmt"] = "अप्रत्याशित प्रतिक्रिया प्रकार: {0}",

            ["SgwDownloadingShort"] = "डाउनलोड हो रहा है...",

            ["StudioTitle"] = "प्रति-सिस्टम 3D स्किन और ओवरले स्टूडियो",

            ["StudioSubtitle"] = "सभी 4 N64 प्लेटफ़ॉर्म के लिए अलग 3D स्किन, ओवरले और शेडर चुनें।",

            ["StudioPickSkinFmt"] = "{0} के लिए 3D स्किन चयन",

            ["StudioSkinDimmingLong"] = "3D स्किन रात्रि डिमिंग (शेल और LED चमक कम करता है)",

            ["StudioOverlayProfileFmt"] = "{0} के लिए स्वतंत्र ओवरले और बटन प्रोफ़ाइल",

            ["StudioOverlayLayoutLabel"] = "ओवरले लेआउट:",

            ["StudioBtnStyleLabel"] = "बटन शैली:",

            ["StudioOverlayOpacityLabel"] = "ओवरले अपारदर्शिता:",

            ["StudioOverlayScaleLabel"] = "बटन पैनल स्केल:",

            ["StudioShowButtonsChk"] = "इंटरैक्टिव बटन पैनल दिखाएँ",

            ["StudioShowShouldersChk"] = "प्लेटफ़ॉर्म एक्शन बटन दिखाएं (64DD / माइक / कॉइन)",

            ["StudioSeparateABChk"] = "A और B बटन अलग रखें",

            ["StudioAbSpacingLabel"] = "A / B बटन दूरी (%):",

            ["StudioOverlayPreviewHdr"] = "ओवरले पूर्वावलोकन",

            ["StudioScreenShaderHdrFmt"] = "{0} स्क्रीन आकार, स्थिति और RetroArch शेडर",

            ["StudioPresetInsideSkin"] = "3D स्किन के अंदर",

            ["StudioPresetMaxAspect"] = "अधिकतम (अनुपात फ़िट)",

            ["StudioPresetFullscreen"] = "पूर्ण स्क्रीन (100%)",

            ["StudioPresetPixelPerfect"] = "पिक्सेल-परफ़ेक्ट",

            ["StudioAutoHideSkinFs"] = "पूर्ण स्क्रीन में 3D स्किन स्वतः छिपाएँ",

            ["StudioCustomRectChk"] = "कस्टम स्क्रीन आकार और स्थिति सक्षम करें",

            ["StudioScreenW"] = "स्क्रीन चौड़ाई (%):",

            ["StudioScreenH"] = "स्क्रीन ऊँचाई (%):",

            ["StudioScreenPosX"] = "X स्थिति (केंद्र %):",

            ["StudioScreenPosY"] = "Y स्थिति (केंद्र %):",

            ["StudioScreenRotLabel"] = "स्क्रीन घुमाव:",

            ["StudioDeg0"] = "0 डिग्री",

            ["StudioDeg90"] = "90 डिग्री",

            ["StudioDeg180"] = "180 डिग्री",

            ["StudioDeg270"] = "270 डिग्री",

            ["StudioShaderOffBuiltin"] = "बंद (अंतर्निर्मित)",

            ["StudioShaderLabel"] = "RetroArch शेडर (.slangp):",

            ["StudioResetGeoBtn"] = "स्क्रीन ज्यामिति रीसेट करें",

            ["SetSearchNotFoundFmt"] = "'{0}' के लिए कोई परिणाम नहीं मिला।",

            ["SetCpuCoresInfoFmt"] = "CPU कोर: {0} | 64-बिट OS: {1} | अनुशंसित: {2}",

            ["SetHwAuto"] = "स्वतः पहचान",

            ["SetSkipBios"] = "शुरू होने पर BIOS इंट्रो छोड़ें",

            ["SetRewindBlocked"] = "रिवाइंड सक्षम करें (हार्डकोर में लॉक)",

            ["SetRewindEnable"] = "रिवाइंड",

            ["SetRunAheadLabel"] = "इनपुट रन-अहेड फ़्रेम:",

            ["SetRewindBufLabel"] = "रिवाइंड बफ़र आकार:",

            ["SetFastForwardLabel"] = "तेज़ गति चाल:",
            ["SetRewindSpeedLabel"] = "रिवाइंड गति:",
            ["GamepadP1Label"] = "खिलाड़ी 1",
            ["GamepadP2Label"] = "खिलाड़ी 2",
            ["GamepadSwapPlayers"] = "खिलाड़ी 1 / खिलाड़ी 2 बदलें",
            ["GamepadConnectedFmt"] = "कनेक्ट (कंट्रोलर #{0})",
            ["GamepadDisconnected"] = "डिस्कनेक्ट",

            ["SetSecBiosFiles"] = "64DD BIOS फ़ाइलें (वैकल्पिक)",

            ["SetSecVidScale"] = "आंतरिक रिज़ॉल्यूशन (1x..4x), अपस्केलिंग और प्रदर्शन",

            ["SetVidInternalScale"] = "आंतरिक रिज़ॉल्यूशन:",

            ["SetScale1xLong"] = "1x नेटिव (320x240)",

            ["SetScale1xShort"] = "1x नेटिव",

            ["SetUpscalerNearestDesc"] = "Nearest (स्पष्ट पिक्सेल)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (विकर्ण स्मूदिंग)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (क्लासिक पिक्सेल-आर्ट)",

            ["SetUpscalerMmpxDesc"] = "MMPX शार्प (स्पष्ट किनारे)",

            ["SetUpscalerLcdDesc"] = "LCD सबपिक्सल ग्रिड HD",

            ["SetUpscalerCrtDesc"] = "CRT स्कैनलाइन HD",

            ["SetCpuOverclockHardcore"] = "CPU ओवरक्लॉक (हार्डकोर 100%):",

            ["SetCpuOverclockLabel"] = "CPU आवृत्ति (ओवरक्लॉक):",

            ["SetFrameSkipLabel"] = "फ्रेमस्किप:",

            ["SetFrameSkip0"] = "बंद (0)",

            ["SetFrameSkip1"] = "1 फ़्रेम",

            ["SetFrameSkip2"] = "2 फ़्रेम",

            ["SetFrameSkip3"] = "3 फ़्रेम",

            ["SetFrameSkip4"] = "4 फ़्रेम",

            ["SetSecVidColor"] = "रंग सुधार, N64 पैलेट और ओवरस्कैन",

            ["SetColorModesLabel"] = "रंग सुधार मोड:",

            ["SetColorOff"] = "अक्षम (कच्चा RGB)",

            ["SetColorCurves"] = "सटीक वक्र (Correct Curves)",

            ["SetColorModBal"] = "मॉडर्न बैलेंस्ड",

            ["SetColorModBoost"] = "मॉडर्न बूस्ट",

            ["SetColorReduce"] = "कंट्रास्ट कम करें",

            ["SetColorLow"] = "न्यून कंट्रास्ट",

            ["SetColorModAcc"] = "मॉडर्न एक्यूरेट",

            ["SetVideoFilterLabel"] = "फिल्टर:",

            ["SetAspectModeLabel"] = "स्क्रीन स्केलिंग:",

            ["SetAspectKeep"] = "आस्पेक्ट रेशियो बनाए रखें",

            ["SetAspectInt"] = "पूर्णांक (पिक्सेल-परफ़ेक्ट)",

            ["SetAspectStretch"] = "स्क्रीन पर फैलाएँ",

            ["SetGhostingCheck"] = "LCD मैट्रिक्स घोस्टिंग:",

            ["SetBoot3dCheck"] = "गेम शुरू होने पर 3D STORM स्प्लैश दिखाएँ",

            ["SetDownloadingCovers"] = "अनुपस्थित कवर डाउनलोड हो रहे हैं...",

            ["SetCoverCacheClearedFmt"] = "कवर कैश साफ़ किया गया ({0} फ़ाइलें)",

            ["MpUiStatusFmt"] = "स्थिति: {0}",

            ["MpUiActiveLineFmt"] = "मोड: {0} | खिलाड़ी: {1} | पोर्ट: {2} | पिंग: {3} ms",

            ["MpUiBannerDesc"] = "4-प्लेयर Four Score, पोर्ट 2 जैपर, 64DD ऑटो-इंसर्ट और कॉइन सेट करें।",

            ["MpUiLinkModeLabel"] = "लिंक मोड:",

            ["MpUiRoomNameLabel"] = "रूम का नाम:",

            ["MpUiPortLabel"] = "पोर्ट (Data / TCP):",

            ["MpUiConnectingFmt"] = "कनेक्ट हो रहा है: {0}...",

            ["MpUiStartedFmt"] = "लिंक शुरू हुआ: {0}",

            ["MpUiStartHint"] = "पहले गेम शुरू करें या होस्ट IP/पोर्ट जाँचें",

            ["MpUiScanningLan"] = "लोकल नेटवर्क स्कैन हो रहा है (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "{0} LAN रूम मिले",

            ["MpUiNoRooms"] = "कोई सक्रिय LAN रूम नहीं मिला",

            ["MpUiJoinArrow"] = "जुड़ें ->",

            ["AudSecDsp"] = "48000 Hz ऑडियो DSP, हाई-पास फ़िल्टर और 6-चैनल मिक्सर",

            ["AudHpLabel"] = "हाई-पास फ़िल्टर:",

            ["AudHpOff"] = "बंद",

            ["AudHpAcc"] = "सटीक (Accurate)",

            ["AudHpDc"] = "DC ऑफ़सेट हटाएँ",

            ["AudInterpLabel"] = "ऑडियो इंटरपोलेशन:",

            ["AudInterpNear"] = "निकटतम (Nearest)",

            ["AudInterpLin"] = "लीनियर",

            ["AudInterpHerm"] = "क्यूबिक हर्माइट (उच्च गुणवत्ता)",

            ["AudDrcLabel"] = "डायनामिक रेट कंट्रोल (DRC)",

            ["AudMuteLabel"] = "ऑडियो म्यूट करें",

            ["AudMasterVolLabel"] = "मास्टर वॉल्यूम:",

            ["AudCh1"] = "चैनल 1: मुख्य AI स्ट्रीम (PCM L/R)",

            ["AudCh2"] = "चैनल 2: RSP वॉइस सिंथेसिस",

            ["AudCh3"] = "चैनल 3: संगीत और ध्वनि प्रभाव",

            ["AudCh4"] = "चैनल 4: एम्बिएंट और डायनामिक्स",

            ["AudCh5"] = "चैनल 5: DMA सैंपल बफ़र",

            ["AudCh6"] = "चैनल 6: रीवर्ब और सब-बास",

            ["AudUiSoundsLabel"] = "STORM UI स्पर्श ध्वनि",
            ["AudStereoPanoramaTitle"] = "स्टीरियो पैनोरमा",
            ["AudStereoPanoramaOff"] = "बंद",
            ["AudStereoPanoramaLevelFmt"] = "स्तर {0} / 12",
            ["TvCalTitle"] = "टीवी कैलिब्रेशन",
            ["TvCalDesc"] = "एनालॉग CRT सफेद स्नो और क्लासिक टीवी टेस्ट चार्ट संग्रह",
            ["TvCalOpenBtn"] = "कैलिब्रेशन व्यूअर खोलें",
            ["TvCalBgToggle"] = "एमुलेटर पृष्ठभूमि में सक्षम करें",
            ["TvCalHudHint"] = "बाएं/दाएं - चार्ट बदलें | Enter/Space - HUD | Esc - बाहर निकलें",
            ["TvModeOff"] = "बंद",
            ["TvModeWhiteSnow"] = "सफेद स्नो",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "EBU कलर बार",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "RCA इंडियन हेड",

            ["SetSecSkins"] = "प्रति-सिस्टम 3D स्किन और ओवरले",

            ["SetSkinDimLabel"] = "3D स्किन रात्रि डिमिंग",

            ["SetOpenStudioBtn"] = "लाइव पूर्वावलोकन के साथ 3D स्किन स्टूडियो खोलें",

            ["SetSecKeyboard"] = "कीबोर्ड कुंजी बाइंडिंग (बदलने के लिए क्लिक करें)",

            ["KeyUpLabel"] = "डी-पैड: ऊपर",

            ["KeyDownLabel"] = "डी-पैड: नीचे",

            ["KeyLeftLabel"] = "डी-पैड: बाएँ",

            ["KeyRightLabel"] = "डी-पैड: दाएँ",

            ["KeyALabel"] = "बटन A",

            ["KeyBLabel"] = "बटन B",

            ["KeyStartLabel"] = "Start बटन",

            ["KeySelectLabel"] = "Select बटन",

            ["KeyFfLabel"] = "तेज़ गति",

            ["KeyRewindLabel"] = "रिवाइंड",

            ["SetPressKeyWait"] = "कोई कुंजी दबाएँ...",

            ["SetSecXinput"] = "XInput गेमपैड और कार्ट्रिज सेंसर",

            ["SetXinputStatusLabel"] = "XInput स्थिति:",

            ["SetXinputActive"] = "XInput ड्राइ버 सक्रिय (Xbox / संगत नियंत्रक जोड़ें)",

            ["SetXinputUnavail"] = "XInput अनुपलब्ध",

            ["SetXinputRumble"] = "XInput नियंत्रक पर कार्ट्रिज कंपन भेजें",

            ["SetRtcSync"] = "कार्ट्रिज RTC के लिए PC समय उपयोग करें",

            ["SetTiltXLabel"] = "झुकाव सेंसर Tilt X:",

            ["SetGyroZLabel"] = "जायरो Z अक्ष:",

            ["SetSecRaAccount"] = "RetroAchievements खाता (स्थिति और अंक)",

            ["SetRaNotLinked"] = "RetroAchievements खाता कनेक्ट नहीं है",

            ["SetRaRankWord"] = "रैंक:",

            ["SetRaLoginDesc"] = "ट्रॉफ़ी और अंक सिंक करने के लिए RetroAchievements लॉगिन दर्ज करें",

            ["SetRaUserLabel"] = "उपयोगकर्ता नाम:",

            ["SetRaPassLabel"] = "पासवर्ड (सहेजा नहीं जाता):",

            ["SetRaPassHint"] = "RetroAchievements पासवर्ड दर्ज करें",

            ["SetRaBtnSignIn"] = "RetroAchievements में साइन इन करें",

            ["SetRaAuthorizing"] = "retroachievements.org पर प्रमाणीकरण हो रहा है...",

            ["SetRaBtnSignOut"] = "साइन आउट",

            ["SetRaHardcoreLong"] = "हार्डकोर मोड (स्टेट लोड, रिवाइंड, चीट्स, RAM खोज, ओवरक्लॉक और स्लोडाउन अक्षम)",

            ["SetRaConfirmTitleMsg"] = "गेम के बीच में हार्डकोर पर स्विच करने से कंसोल रीसेट होगा और चीट्स, लोड, रिवाइंड व ओवरक्लॉक बंद हो जाएँगे।",

            ["SetBtnConfirmRestart"] = "पुष्टि करें और पुनः आरंभ करें",

            ["SetRaRichPres"] = "Rich Presence गतिविधि स्थिति (हार्डकोर में हमेशा सक्रिय)",

            ["SetRaEnableChk"] = "RetroAchievements सक्षम करें",

            ["SetRaEncoreChk"] = "एनकोर मोड (अनलॉक ट्रॉफ़ी फिर ट्रिगर करें)",

            ["SetRaUnofficialChk"] = "अनौपचारिक उपलब्धियाँ",

            ["SetRaNotifPopupsChk"] = "इन-गेम अनलॉक सूचनाएँ",

            ["SetRaLbEvalChk"] = "लीडरबोर्ड मूल्यांकन (हार्डकोर में हमेशा सक्रिय)",

            ["SetRaLbPopupsChk"] = "लीडरबोर्ड पॉपअप दिखाएँ",

            ["SetRaChallengeIndChk"] = "प्रगति और चुनौती संकेतक",

            ["SetSecThemes9"] = "थीम",

            ["SetSecAccents13"] = "एक्सेंट रंग",

            ["SetAccentByTheme"] = "थीम डिफ़ॉल्ट",

            ["SetSecFonts10"] = "इंटरफ़ेस फ़ॉन्ट (10 प्रीसेट)",

            ["SetSecLangUpdater"] = "इंटरफ़ेस भाषा और ऑटो-अपडेट (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "ऐप की भाषा:",

            ["SetAutoCheckUpdatesChk"] = "स्वचालित अपडेट जांच",

            ["SetBtnCheckUpdatesNow"] = "अभी अपडेट जाँचें",

            ["SetSecAboutOpenSource"] = "ऐप परिचय और श्रेय",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - 100% निःशुल्क ओपन-सोर्स सॉफ़्टवेयर (MPL-2.0): कोई विज्ञापन, सदस्यता या टेलीमेट्री नहीं।",

            ["SetGithubSourceBtn"] = "GitHub पर स्रोत कोड",

            ["AboutCreditsBody"] = "इम्यूलेशन कोर और प्लगइन्स: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\nग्राफिक्स और तकनीक: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "शेडर और फ़िल्टर गैलरी",

            ["ShaderCatAll"] = "सभी",

            ["ShaderCatBuiltin"] = "बिल्ट-इन",

            ["ShaderCatFeatured"] = "विशेष",

            ["ShaderCatHandheld"] = "मैट्रिक्स (LCD)",

            ["ShaderCatCrt"] = "CRT",

            ["ShaderCatPixel"] = "पिक्सेल आर्ट",

            ["ShaderCatUpscale"] = "अपस्केल",

            ["ShaderCatAnalog"] = "एनालॉग",

            ["ShaderCatCustom"] = "कस्टम",

            ["ShaderPreviewOriginal"] = "मूल",

            ["ShaderPreviewAfter"] = "पूर्वावलोकन",

            ["ShaderPreviewSplit"] = "स्प्लिट",

            ["ShaderPreviewModeAfter"] = "बाद में",

            ["ShaderPreviewModeBefore"] = "पहले",

            ["ShaderSearchHint"] = "शेडर खोजें...",

            ["ShaderGalleryEmpty"] = "कोई मिलान शेडर नहीं",

            ["BtnApply"] = "लागू करें",

            ["UpdateModalMoveToBackground"] = "पृष्ठभूमि में ले जाएँ",

            ["StatsExportJson"] = "JSON निर्यात",

            ["StatsExportCsv"] = "CSV निर्यात",

            ["StatsExportedFmt"] = "आँकड़े निर्यात किए गए: {0}",

            ["AboutCreditsTitle"] = "श्रेय और ओपन-सोर्स घटक",

            ["AudMuteFfLabel"] = "तेज फॉरवर्ड पर म्यूट करें",

            ["CheatValidationEmpty"] = "चीट का नाम और कोड दोनों दर्ज करें।",

            ["CmdCycleThemeSub"] = "9 STORM THEME में से अगली थीम पर स्विच करें",

            ["CmdCycleThemeTitle"] = "थीम बदलें",

            ["CommonDisabled"] = "अक्षम",

            ["CommonEnabled"] = "सक्षम",

            ["DropImportSubAll"] = ".z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z और फ़ोल्डर समर्थित हैं",

            ["HudAudioMuted"] = "ऑडियो म्यूट किया गया",

            ["HudAudioUnmuted"] = "ऑडियो अनम्यूट किया गया",

            ["HudExitFullscreenBanner"] = "फ़ुलस्क्रीन से बाहर निकलें (F11)",

            ["HudFpsOverlayOff"] = "FPS ओवरले छिपाया गया",

            ["HudFpsOverlayOn"] = "FPS ओवरले दिखाया गया",

            ["HudShakeBtn"] = "हिलाएं",

            ["HudSlotSelectedFmt"] = "सेव स्लॉट {0} चयनित",

            ["HudVolumeFmt"] = "वॉल्यूम: {0}%",

            ["KeyPowerLabel"] = "पावर बटन",

            ["SetSkinEnable3d"] = "3D कंसोल शेल दिखाएँ (डिफ़ॉल्ट बंद)",

            ["StudioShowTurboChk"] = "ऑन-स्क्रीन टर्बो बटन (TA / TB) दिखाएँ",

            ["KeyTurboALabel"] = "टर्बो A (ऑटोफायर)",

            ["KeyTurboBLabel"] = "टर्बो B (ऑटोफायर)",

            ["SetTurboRateLabel"] = "टर्बो फायर दर:",
            ["SetAnalogDeadzoneLabel"] = "एनालॉग डेडज़ोन:",

            ["SetXinputXyTurbo"] = "गेमपैड X / Y बटन को टर्बो A / B के रूप में उपयोग करें",

            ["SetRightStickSection"] = "दायाँ एनालॉग स्टिक मैपिंग",

            ["SetRsLeft"] = "दायाँ स्टिक बाएँ:",

            ["SetRsRight"] = "दायाँ स्टिक दाएँ:",

            ["SetRsUp"] = "दायाँ स्टिक ऊपर:",

            ["SetRsDown"] = "दायाँ स्टिक नीचे:",

            ["RsActNone"] = "अक्षम",

            ["BezelSectionTitle"] = "स्क्रीन बेज़ेल और साइड आर्ट (ऑटो-अडैप्ट)",

            ["BezelThemeLabel"] = "बेज़ेल शैली:",

            ["StudioPickBezelFmt"] = "{0} बेज़ेल (ऑटो लैंडस्केप/पोर्ट्रेट)",

            ["BezelImportPngBtn"] = "PNG बेज़ेल आयात करें...",

            ["BezelDimmingSlider"] = "बेज़ेल चमक:",

            ["BezelStyleNone"] = "कोई नहीं",

            ["BezelStyleHardwareArt"] = "हार्डवेयर आर्ट",

            ["BezelStyleCartridge"] = "कार्ट्रिज रेट्रो",

            ["BezelStyleSuperBorder"] = "स्टूडियो फ़्रेम",

            ["BezelStyleCyberArcade"] = "साइबर आर्केड",

            ["BezelStyleMuseumDark"] = "डार्क मेटल",

            ["BezelStyleRetroMagazine"] = "रेट्रो 90s",

            ["BezelStyleCustom"] = "कस्टम PNG",

            ["StudioImportShaderBtn"] = "शेडर आयात करें (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "कमांड पैलेट (Ctrl+K)",

            ["MenuTools"] = "उपकरण",

            ["RomDetailsRaAccountRow"] = "खाता:",

            ["RomDetailsRaLoadBtn"] = "उपलब्धियां लोड करें",

            ["RomDetailsRaModeRow"] = "मोड:",

            ["RomDetailsRaNoSessionHint"] = "इस गेम की उपलब्धियों और प्रगति को देखने के लिए \"उपलब्धियां लोड करें\" पर क्लिक करें।",

            ["RomDetailsRaOpenHubBtn"] = "उपलब्धि हब खोलें",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} उपलब्धियां ({2}/{3} अंक)",

            ["RomDetailsTabAchievements"] = "उपलब्धियां",

            ["SetCloseToTrayChk"] = "विंडो बंद करने पर सिस्टम ट्रे में मिनिमाइज़ करें",

            ["SetResetKeysDefaultBtn"] = "कुंजियां डिफ़ॉल्ट पर रीसेट करें",

            ["SetShowFpsOverlayChk"] = "FPS और फ़्रेम समय ओवरले दिखाएं (F3)",

            ["StatusAudioMuted"] = "म्यूट",

            ["StatusGpuAuto"] = "GPU: ऑटो",

            ["StatusGpuDeviceLabel"] = "ग्राफ़िक्स डिवाइस",

            ["ThemeSubCyberpunk"] = "नियॉन नाइट सिटी: पीला और हॉट पिंक",

            ["ThemeSubDark"] = "स्लेट साइबर और सियान",

            ["ThemeSubDay"] = "हाई-कंट्रास्ट लाइट और ओशन ब्लू",

            ["ThemeSubElemental"] = "मैट्रिक्स एमराल्ड और फ़ॉरेस्ट साइबर",

            ["ThemeSubFantasy"] = "रॉयल गोल्ड और डीप मिडनाइट ब्लू",

            ["ThemeSubMidnight"] = "डार्क एमेथिस्ट और नियॉन वायलेट",

            ["ThemeSubNight"] = "प्योर ब्लैक OLED और इलेक्ट्रिक सियान",

            ["ThemeSubStorm"] = "ऑरोरा प्लाज़्मा और इलेक्ट्रिक मैजेंटा",

            ["ThemeSubWh40k"] = "इम्पीरियल गोथिक गोल्ड और डार्क टाइटेनियम",

            ["UpdateSourceAsk"] = "हर बार पूछें",

            ["ViewToggleLabel"] = "दृश्य",

            ["NavNetplay"] = "पेरिफेरल्स",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "खोजे गए LAN रूम",

            ["SetUpdateMirrorStatusFmt"] = "वर्तमान संस्करण: {0}. मिरर: GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "सॉफ्टकोर",

            ["RaMetricHardcore2x"] = "हार्डकोर (2x अंक)",

            ["MpTabSubtitle"] = "4P Controllers, जैपर लाइटगन, 64DD डिस्क और कॉइन",

            ["SetScale2xLong"] = "2x नेटिव (640x480)",

            ["SetScale3xLong"] = "3x नेटिव (960x720)",

            ["SetScale4xLong"] = "4x नेटिव (1280x960)",

            ["RendererApiInfoFormat"] = "डिवाइस API: Vulkan {0} (न्यूनतम 1.1) | OpenGL: {1} (न्यूनतम 3.0)",

            ["RendererOpenGlDesc"] = "पुराने GPU और ड्राइवरों के साथ अधिकतम संगतता (न्यूनतम OpenGL 3.0)",

            ["RendererVulkanDesc"] = "स्वचालित OpenGL फ़ॉलबैक के साथ डिफ़ॉल्ट हाई-स्पीड GPU पाइपलाइन (न्यूनतम Vulkan 1.0)",

            ["OptLiteDesc"] = "न्यूनतम लोड: पुराने PC के लिए भारी शेडर, FSR 3 और फ़्रेम जनरेशन अक्षम",

            ["OptBalancedDesc"] = "60 FPS गति, रिवाइंड बफ़र (16 MB) और स्पष्ट LCD विज़ुअल्स का संतुलन",

            ["OptPerformanceDesc"] = "आधुनिक PC पर 1-फ़्रेम Run-Ahead और पूर्ण GPU अपस्केलिंग के साथ अधिकतम गति",

            ["OptAccuracyDesc"] = "अधिकतम सटीकता के लिए Hermite ऑडियो इंटरपोलेशन और 24 MB रिवाइंड बफ़र",

            ["StormCompilerModeBalancedDesc"] = "संतुलित VR4300/RDP निष्पादन और स्मूथ फ्रेम पेसिंग",

            ["StormCompilerModePerformanceDesc"] = "अधिकतम फ्रेमरेट के लिए तेज़ RDP/RSP पाइपलाइन",

            ["StormCompilerModeMaximumDesc"] = "पूर्ण STORM COMPILER पाइपलाइन: FastMem + SIMD + XOR डर्टी-रो और आइडल अनुकूलन",

            ["StormCompilerModeAuto"] = "ऑटो (अनुकूली)",

            ["StormCompilerModeAutoDesc"] = "इस पीसी और गेम के लिए सर्वोत्तम STORM COMPILER प्रोफ़ाइल स्वतः चुनता है",

            ["StormCompilerModeCompatibility"] = "संगतता (सुरक्षित)",

            ["StormCompilerModeCompatibilityDesc"] = "आइडल-लूप स्किप किए बिना सुरक्षित स्केलर निष्पादन",

            ["StormCompilerModeUltra"] = "अल्ट्रा (STORM COMPILER अधिकतम)",

            ["StormCompilerModeUltraDesc"] = "अधिकतम STORM COMPILER पाइपलाइन: FastMem + SIMD SSE2 + XOR अनुकूलन",

            ["FilterNearestDesc"] = "बिना इंटरपोलेशन के साफ़ पिक्सेल",

            ["FilterBilinearDesc"] = "स्मूद लीनियर टेक्सचर फ़िल्टरिंग",

            ["FilterLcdGridDesc"] = "क्लासिक डॉट-मैट्रिक्स और पिक्सेल ग्रिड",

            ["FilterRgbSubpixelDesc"] = "रंगीन LCD के वास्तविक RGB सबपिक्सेल लेआउट",

            ["FilterXbrzLiteDesc"] = "पिक्सेल आर्ट के लिए हल्का डायगोनल एज स्मूदिंग",

            ["FilterCrtScanlinesDesc"] = "रेट्रो CRT स्कैनलाइन और फ़ॉस्फ़र प्रभाव",

            ["FilterSharpBilinearDesc"] = "कम धुंधलापन के साथ स्पष्ट बाइलिनियर स्केलिंग",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (EASU + RCAS)",

            ["FilterFsr3Desc"] = "YCoCg और RCAS के साथ AMD FSR 3 टेम्पोरल अपस्केलिंग",

            ["FsrQuality0Desc"] = "बिना डाउनस्केल के पूर्ण 100% नेटिव रिज़ॉल्यूशन टेम्पोरल एंटी-एलियासिंग",

            ["FsrQuality1Desc"] = "80% आंतरिक स्केल (1.25x) - अनुशंसित स्पष्टता और स्मूद प्रदर्शन",

            ["FsrQuality2Desc"] = "संतुलित GPU लोड और उच्च स्पष्टता के साथ 67% आंतरिक स्केल (1.50x)",

            ["FsrQuality3Desc"] = "स्पष्टता और फ़्रेम पेसिंग को संतुलित करने वाला 59% आंतरिक स्केल (1.70x)",

            ["FsrQuality4Desc"] = "मिड-रेंज GPU पर उच्च FPS के लिए 50% आंतरिक स्केल (2.00x)",

            ["FsrQuality5Desc"] = "कम-स्पेक डिवाइस पर अधिकतम फ़्रेमरेट के लिए 33% आंतरिक स्केल (3.00x)",

            ["Depth3dMode0Desc"] = "गहराई पैरालैक्स के बिना मानक 2D आउटपुट",

            ["Depth3dMode1Desc"] = "फ़ोरग्राउंड और बैकग्राउंड परतों का डायनामिक पैरालैक्स",

            ["Depth3dMode2Desc"] = "क्लासिक 3D चश्मे के लिए लाल/सियान स्टीरियो 3D",

            ["Depth3dMode3Desc"] = "XR/VR हेडसेट और AR चश्मे के लिए साइड-बाई-साइड स्टीरियो",

            ["SetAspectKeepDesc"] = "कंसोल के मूल स्क्रीन पहलू अनुपात को बिना विकृति बनाए रखता है",

            ["SetAspectIntDesc"] = "सटीक पूर्णांक पिक्सेल स्केलिंग से बिल्कुल साफ़ पिक्सेल",

            ["SetAspectStretchDesc"] = "पूरे डिस्प्ले को भरने के लिए गेम छवि को फैलाता है",

            ["FilterRusTranslations"] = "अनुवादित",

            ["AboutDiagnosticsCopyBtn"] = "GPU और सिस्टम निदान कॉपी करें",

            ["AboutDiagnosticsCopied"] = "निदान क्लिपबोर्ड पर कॉपी हो गया",

            ["SetShowTouchTitle"] = "ऑन-स्क्रीन टच नियंत्रण",

            ["SetHideTouchGamepadTitle"] = "गेमपैड जुड़ने पर टच नियंत्रण छिपाएं",

            ["SetFfModeLabel"] = "फास्ट-फॉरवर्ड मोड",

            ["FfModeToggle"] = "टॉगल (एक बार दबाकर चालू/बंद)",

            ["FfModeHold"] = "होल्ड (दबाए रखने तक तेज गति)",

            ["KeyOpenMenu"] = "पॉज मेनू खोलें",

            ["KeyHoldFastForward"] = "फास्ट फॉरवर्ड (होल्ड)",

            ["KeyToggleTouch"] = "टच नियंत्रण टॉगल करें",

            ["KeyLockScreenView"] = "स्क्रीन दृश्य लॉक टॉगल करें",

            ["SetScreenViewLock"] = "स्क्रीन दृश्य लॉक करें",

            ["StatsTabOverview"] = "सारांश",

            ["StatsTabAnalytics"] = "विश्लेषण",

            ["StatsTabByGame"] = "गेम के अनुसार",

            ["StatsSummaryFmt"] = "गेम्स: {0} | खेले गए: {1} | पसंदीदा: {2} | कुल समय: {3}घं {4}मि",

            ["StatsPlatformRowFmt"] = "{0}: {1} गेम्स ({2} मि)",

            ["NavStats"] = "आंकड़े",

            ["FilterRecentPlayed"] = "हाल ही में खेले गए",

            ["FilterUnplayed"] = "नहीं खेले गए",

            ["FilterHasSaves"] = "सेव उपलब्ध",

            ["UpdateHideBackground"] = "बैकग्राउंड में भेजें",

            ["StatsExportDoneFmt"] = "आंकड़े सहेजे गए: {0}",

            ["StatsTotalGames"] = "कुल गेम",

            ["StatsTotalTime"] = "अंतिम बार खेला गया",

            ["StatsTotalLaunches"] = "लॉन्च",

            ["StatsFavorites"] = "पसंदीदा",

            ["StatsMostPlayed"] = "सबसे अधिक खेला गया",

            ["ShaderPreviewBefore"] = "पहले",

            ["ShaderApplyBtn"] = "शेडर लागू करें",

            ["SetBiosFds"] = "Nintendo 64DD BIOS (IPL.n64):",

            ["SetNesPalLabel"] = "Nintendo 64 रंग प्रोफाइल:",

            ["SetNesRegionLabel"] = "N64 क्षेत्र व टाइमिंग:",

            ["RegionAuto"] = "ऑटो",

            ["SetRemoveSpriteLimit"] = "8-स्प्राइट सीमा हटाएं (फ्लिकर कम करें)",

            ["SetOverscanCrop"] = "ओवरस्कैन किनारे काटें",

            ["SetShowTranslateBtnChk"] = "स्क्रीन अनुवाद बटन दिखाएं (डिफ़ॉल्ट रूप से छिपा)",

            ["HudFdsFlipBtn"] = "डिस्क पलटें",

            ["HudFdsFlipDone"] = "64DD डिस्क साइड बदली गई",

            ["HudFdsEjectBtn"] = "बाहर / अंदर",

            ["HudFdsEjectDone"] = "64DD डिस्क स्थिति बदली गई",

            ["HudInsertCoinBtn"] = "सिक्का डालें",

            ["HudInsertCoinDone"] = "सिक्का डाला गया",

            ["HudTranslateBtn"] = "अनुवाद",

            ["HudTranslateReady"] = "स्क्रीन अनुवाद तैयार है",

            ["KeyMicLabel"] = "माइक्रोफ़ोन (VRU)",

            ["MpFourScoreLabel"] = "Four Score (4-प्लेयर):",

            ["MpFourScoreAuto"] = "ऑटो",

            ["MpFourScoreOn"] = "सक्षम (4 प्लेयर)",

            ["MpFourScoreOff"] = "अक्षम (2 प्लेयर)",

            ["MpZapperLabel"] = "जैपर लाइटगन:",

            ["MpZapperAuto"] = "ऑटो",

            ["MpZapperPort2"] = "पोर्ट 2 जैपर",

            ["MpZapperOff"] = "अक्षम",

            ["MpFdsAutoInsert"] = "बूट पर 64DD साइड A स्वतः डालें",

            ["MpStatusStandard"] = "मानक नियंत्रक (2 प्लेयर)",

            ["MpStatusFourScore"] = "Four Score सक्रिय (4 प्लेयर)",

            ["MpStatusZapper"] = "जैपर लाइटगन सक्रिय (पोर्ट 2)",

            ["SetSkinNesLabel"] = "N64 3D स्किन:",

            ["SetSkinFamicomLabel"] = "Nintendo 64DD 3D स्किन:",

            ["SetSkinFdsLabel"] = "Nintendo iQue Player 3D स्किन:",

            ["SetSkinDendyLabel"] = "Seta Aleck 64 3D स्किन:",

            ["SetSkinVsLabel"] = "Seta Aleck 64 3D स्किन:",

            ["SetSkinPc10Label"] = "Seta Aleck 64 3D स्किन:",

            ["SetSkinNmLabel"] = "N64 3D स्किन:",

            ["StormCompilerModeLowLatency"] = "कम विलंबता (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "रन-अहेड और तेज़ RDP सिंक के साथ न्यूनतम इनपुट लैग",

            ["Np4HubTitle"] = "मल्टीप्लेयर (4 मोड)",

            ["Np4ModeLocal"] = "लोकल",

            ["Np4ModeLan"] = "LAN नेटवर्क",

            ["Np4ModeInternet"] = "इंटरनेट (SGW)",

            ["Np4ModeLocalNet"] = "इंटरनेट लिंक टनल",

            ["Np4LocalDesc"] = "एक डिवाइस पर P1/P2+ कंट्रोलर और लोकल पेरिफेरल्स के साथ खेलें।",

            ["Np4LanDesc"] = "लोकल Wi-Fi / Ethernet पर UDP स्कैन या IP:Port से रूम बनाएं या जुड़ें।",

            ["Np4InternetDesc"] = "SGW रिले के जरिए 6-अक्षर रूम कोड से बनाएं या जुड़ें।",

            ["Np4LocalNetDesc"] = "SGW रूम कोड का उपयोग करके इंटरनेट पर लोकल लिंक पैकेट टनल करें।",

            ["Np4RoomCodeLabel"] = "रूम कोड",

            ["Np4RoomNameLabel"] = "रूम का नाम",

            ["Np4PlayerNameLabel"] = "खिलाड़ी का नाम",

            ["Np4HostIpLabel"] = "होस्ट IP",

            ["Np4PortLabel"] = "पोर्ट",

            ["Np4BtnStartLocal"] = "लोकल को-ऑप चालू करें",

            ["Np4BtnHostLan"] = "LAN होस्ट करें",

            ["Np4BtnJoinLan"] = "IP से जुड़ें",

            ["Np4BtnScanLan"] = "LAN स्कैन करें",

            ["Np4BtnCreateRoom"] = "रूम बनाएं",

            ["Np4BtnJoinRoom"] = "कोड से जुड़ें",

            ["Np4BtnListRooms"] = "रूम रीफ्रेश करें",

            ["Np4BtnDisconnect"] = "डिस्कनेक्ट करें",

            ["Np4StatusIdle"] = "कनेक्ट नहीं है",

            ["Np4StatusActiveFmt"] = "सक्रिय: P{0} ({1}P, {2} ms)",

            ["Np4RoomsEmpty"] = "कोई सक्रिय रूम नहीं मिला।",

            ["Np4LanRoomsHeader"] = "खोजे गए LAN रूम",

            ["Np4SgwRoomsHeader"] = "SGW इंटरनेट रूम",

            ["Np4RoomCreatedFmt"] = "रूम बनाया गया: {0}",

            ["Np4RoomJoinedFmt"] = "रूम {0} में जुड़े (P{1})",

            ["Np4ErrorFmt"] = "रिले त्रुटि: {0}",

            ["Np4PacketsFmt"] = "TX {0} / RX {1}",

            ["Np4LocalStarted"] = "लोकल मल्टीप्लेयर सक्रिय है",

            ["SetSkinActiveLabel"] = "3D कंसोल स्किन:",

            ["SetN64RegionLabel"] = "N64 वीडियो क्षेत्र:",

            ["SetN64RdpLabel"] = "STORM CORE ग्राफ़िक्स मोड:",

            ["SetN64CpuLabel"] = "CPU कोर मोड:",

            ["SetN64ExpPak"] = "RDRAM मेमोरी (Expansion Pak):",

            ["SetN64RspLabel"] = "RSP ऑडियो प्लगइन:",

            ["SetN64Ram4Mb"] = "4 MB (मानक)",

            ["SetN64Ram8Mb"] = "8 MB (एक्सपेंशन पैक)",

            ["SetN64FbEmulation"] = "फ्रेमबफ़र इम्यूलेशन",

            ["SetN64CopyColorLabel"] = "RDRAM में रंग कॉपी करें:",

            ["SetN64CopyColorOff"] = "बंद",

            ["SetN64CopyColorSync"] = "सिंक",

            ["SetN64CopyColorAsync"] = "एसिंक",

            ["SetN64HwLighting"] = "हार्डवेयर लाइटिंग",

            ["SetN64NativeResLabel"] = "नेटिव रिज़ॉल्यूशन गुणक (Native Res Factor):",

            ["SetN64NativeResOff"] = "बंद",

            ["SetN64CountPerOpLabel"] = "CountPerOp:",

            ["LeftHandedMode"] = "बाएँ हाथ का मोड",

            ["SetBios64ddIpl"] = "64DD IPL BIOS (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "Aleck 64 BIOS (aleck64.zip):",

            ["HudDdFlipBtn"] = "64DD साइड पलटें",

            ["HudDdFlipDone"] = "64DD डिस्क साइड बदली गई",

            ["HudDdEjectBtn"] = "64DD निकालें / डालें",

            ["HudDdEjectDone"] = "64DD डिस्क टॉगल की गई",

            ["SetDreamRegionLabel"] = "Dreamcast क्षेत्र:",

            ["SetDreamCable"] = "वीडियो केबल मोड:",

            ["SetDreamWidescreen"] = "16:9 वाइडस्क्रीन हैक",

            ["SetDreamPerPixel"] = "प्रति-पिक्सेल अल्फा सॉर्टिंग",

            ["SetDreamVmuPip"] = "लाइव VMU LCD ओवरले दिखाएं",

            ["SetBiosDcDir"] = "Dreamcast BIOS फ़ोल्डर:",

            ["SetBiosVmu"] = "VMU BIOS (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "अगली डिस्क बदलें",

            ["HudDiscNextDone"] = "अगली डिस्क पर स्विच किया गया",

            ["SettingsWindowTitle"] = "सेटिंग्स",
            ["SettingsRestoreDefaultsBtn"] = "डिफ़ॉल्ट रीस्टोर करें",
            ["ActionOk"] = "ठीक है",
            ["RestoreDefaultsConfirmMsg"] = "सेटिंग्स डिफ़ॉल्ट पर रीस्टोर की गईं",
            ["ViewModeGrid"] = "ग्रिड",
            ["ViewModeList"] = "सूची",
            ["PlatformAllOption"] = "सभी प्लेटफ़ॉर्म",
            ["SortByTitle"] = "शीर्षक से",
            ["SortByRecent"] = "हाल ही में खेले गए",
            ["SortByMostPlayed"] = "सबसे अधिक खेले गए",
            ["SortBySize"] = "आकार से",
            ["StatusBarCustomize"] = "स्टेटस बार टेलीमेट्री",
            ["StatusBarShowSpeed"] = "गति (%)",
            ["StatusBarShowFps"] = "फ्रेम दर (FPS)",
            ["StatusBarShowFrametime"] = "फ्रेम समय (ms)",
            ["StatusBarShowRam"] = "मेमोरी (MB)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} ms",
            ["StatusBarRamFmt"] = "{0} MB",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (प्रदर्शन)",
            ["SetN64RdpAccurate"] = "STORM CORE (सटीक)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (तेज़)",
            ["SetN64RspLle"] = "LLE (चक्र-सटीक)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "कैश्ड इंटरप्रेटर",
            ["SetCpuPureInterp"] = "प्योर इंटरप्रेटर",
            ["PakPortFmt"] = "कंट्रोलर पैक (पोर्ट {0}):",
            ["PakNone"] = "कोई नहीं",
            ["PakMemPak"] = "मेमोरी पैक",
            ["PakRumble"] = "रंबल पैक",
            ["PakTransfer"] = "ट्रांसफ़र पैक",
            ["SkinN64Charcoal"] = "N64 चारकोल ग्रे",
            ["SkinN64FuntasticGrape"] = "Funtastic ग्रेप पर्पल",
            ["SkinN64FuntasticIce"] = "Funtastic आइस ब्लू",
            ["SkinN64FuntasticJungle"] = "Funtastic जंगल ग्रीन",
            ["SkinN64FuntasticFire"] = "Funtastic फ़ायर ऑरेंज",
            ["SkinN64FuntasticWatermelon"] = "Funtastic वाटरमेलन रेड",
            ["SkinN64FuntasticSmoke"] = "Funtastic स्मोक ब्लैक",
            ["SkinN64PikachuBlue"] = "पिकाचु N64 ब्लू",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD चारकोल ड्राइव",
            ["SkinN64DdRandnetBlue"] = "64DD Randnet ब्लू",
            ["SkinN64DdDevAmber"] = "64DD डेवलपमेंट एम्बर",
            ["SkinN64DdFzeroRed"] = "64DD F-Zero क्रिमसन",
            ["SkinN64DdMarioArtist"] = "64DD मारियो आर्टिस्ट स्टूडियो",
            ["SkinN64DdBrushedTitanium"] = "64DD ब्रश्ड टाइटेनियम",
            ["SkinN64DdGoldEdition"] = "64DD चैंपियनशिप गोल्ड",
            ["SkinN64DdTransparentCrystal"] = "64DD पारदर्शी क्रिस्टल",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue क्लासिक स्लेट",
            ["SkinIqueGlacierWhite"] = "iQue ग्लेशियर व्हाइट",
            ["SkinIqueJadeEmerald"] = "iQue जेड एमराल्ड",
            ["SkinIqueCrimsonDragon"] = "iQue क्रिमसन ड्रैगन",
            ["SkinIqueCobaltBlue"] = "iQue कोबाल्ट ब्लू",
            ["SkinIqueCarbonPro"] = "iQue कार्बन प्रो",
            ["SkinIqueGoldEdition"] = "iQue गोल्डन एडिशन",
            ["SkinIqueTransparentCrystal"] = "iQue पारदर्शी क्रिस्टल",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 आर्केड रेड",
            ["SkinAleck64CyberNavy"] = "Aleck 64 साइबर नेवी",
            ["SkinAleck64NeoSteel"] = "Aleck 64 नियो स्टील",
            ["SkinAleck64AmberCrt"] = "Aleck 64 एम्बर CRT",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 एमराल्ड कैबिनेट",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 मिडनाइट ब्लैक",
            ["SkinAleck64GoldEdition"] = "Aleck 64 गोल्ड एडिशन",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 क्रिस्टल कैबिनेट",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "क्लाउड",
            ["BtnDelete"] = "हटाएं",
            ["ConfirmDeleteTitle"] = "डिस्क से गेम हटाएं?",
            ["ConfirmDeleteMsgFmt"] = "फ़ाइल \"{1}\" ({0}) डिस्क से स्थायी रूप से हट जाएगी। आपके सेव सुरक्षित रहेंगे।",
            ["CtxDeleteGame"] = "गेम हटाएं...",
            ["CtxOpenFolder"] = "फ़ोल्डर खोलें",
            ["ErrDeleteCloudBlocked"] = "STORM GAMES WORLD के क्लाउड गेम डिस्क से नहीं हटाए जा सकते।",
            ["OptSgwDirectPlay"] = "STORM GAMES WORLD कैटलॉग से गेम सीधे चलाएं (मैनुअल डाउनलोड के बिना)",
            ["SgwStreamLaunchingTitle"] = "STORM GAMES WORLD से गेम लोड हो रहा है...",
            ["ToastGameDeletedFmt"] = "गेम डिस्क से हटा दिया गया: {0}",
            ["RemovableDrivesLabel"] = "रिमूवेबल ड्राइव (USB / microSD):",
        },

        ["id"] = new(StringComparer.OrdinalIgnoreCase)

        {
            ["SetSecXinputHotkeys"] = "Pintasan Gamepad (XInput)",
            ["KeySlotPrevLabel"] = "Slot Sebelumnya",
            ["KeySlotNextLabel"] = "Slot Berikutnya",
            ["KeyVolUpLabel"] = "Naikkan Volume",
            ["KeyVolDownLabel"] = "Turunkan Volume",
            ["SetPressGamepadWait"] = "Tekan tombol/stik...",
            ["SetResetGamepadHotkeysBtn"] = "Reset Pintasan Gamepad",

            ["AppTitle"] = "STORM N64",

            ["AppSubtitle"] = "Emulator Nintendo 64, Nintendo 64DD, Nintendo iQue Player, dan Seta Aleck 64",

            ["MenuFile"] = "Berkas",

            ["MenuEmulation"] = "Emulasi",

            ["MenuSkins"] = "Kulit & Hamparan",

            ["MenuSettings"] = "Pengaturan",

            ["MenuHelp"] = "Bantuan",

            ["MenuOpenRom"] = "Buka ROM...",

            ["MenuScanFolder"] = "Tambah Folder ROM...",

            ["MenuRescanLibrary"] = "Pindai Ulang Pustaka",

            ["MenuExit"] = "Keluar",

            ["MenuResume"] = "Lanjutkan",

            ["MenuPause"] = "Jeda",

            ["MenuReset"] = "Setel Ulang Konsol",

            ["MenuQuickSave"] = "Simpan Cepat",

            ["MenuQuickLoad"] = "Muat Cepat",

            ["MenuCheckUpdates"] = "Periksa Pembaruan...",

            ["MenuAbout"] = "Tentang STORM N64",

            ["LaunchGame"] = "Mulai Permainan",

            ["ActionClose"] = "Tutup",

            ["ActionCancel"] = "Batal",

            ["TrayReady"] = "Siap",

            ["TrayOpenWindow"] = "Buka jendela utama",

            ["TrayContinue"] = "Lanjutkan Game",

            ["TrayPause"] = "Jeda emulasi",

            ["TraySettings"] = "Pengaturan",

            ["TrayExit"] = "Keluar",

            ["SettingsSavedMsg"] = "Konfigurasi disimpan",

            ["SearchLibraryPlaceholder"] = "Cari game di pustaka...",

            ["SearchSettingsPlaceholder"] = "Cari pengaturan...",

            ["SaveSettingsBtn"] = "Simpan Pengaturan",

            ["TabCoreOpt"] = "Sistem",

            ["TabVideo"] = "Video & Tampilan",

            ["TabCoversBadges"] = "Pustaka & Sampul",

            ["TabMultiplayer"] = "Periferal (4P / Rumble Pak / 64DD)",

            ["TabAudio"] = "Suara",

            ["TabSkins"] = "Skin 3D & Overlay",

            ["TabInput"] = "Kontrol",

            ["TabRA"] = "RETROACHIEVEMENTS",

            ["TabThemes"] = "Umum",

            ["SecCoversTitle"] = "Sumber Sampul (Mati secara Default)",

            ["SecBadgesTitle"] = "Lencana Kartu Game",

            ["OptLibretroCovers"] = "Tampilkan sampul Libretro (indeks N64 / 64DD)",

            ["OptRaCovers"] = "Lencana RetroAchievements (berdasarkan hash ROM)",

            ["OptPlatformBadge"] = "Tampilkan Lencana Platform (Nintendo 64 / 64DD / iQue / Aleck 64)",

            ["OptRegionBadge"] = "Tampilkan Lencana Wilayah (USA / EUR / JPN / RUS)",

            ["OptHardwareBadges"] = "Tampilkan Lencana Perangkat Keras (64DD / EXPANSION PAK / RUMBLE PAK / TRANSFER PAK)",

            ["OptRaBadge"] = "Tampilkan Lencana Trofi RetroAchievements",

            ["BtnClearCoverCache"] = "Hapus Cache Sampul",

            ["BtnFetchCoversNow"] = "Ambil Sampul yang Kurang Sekarang",

            ["OptProfileTitle"] = "Mode performa",

            ["OptLite"] = "Ringan (PC Lama / Hemat Daya)",

            ["OptBalanced"] = "Seimbang (Disarankan)",

            ["OptPerformance"] = "Performa (PC Modern)",

            ["OptAccuracy"] = "Akurasi Tinggi (Akurat Siklus)",

            ["MpSectionTitle"] = "Periferal N64 & Ko-op: 4P Controllers, Rumble Pak & 64DD",

            ["MpDisconnected"] = "Terputus",

            ["MpModeLoopback"] = "Link Loopback Lokal (PC Sama)",

            ["MpBtnConnect"] = "Mulai / Hubungkan",

            ["MpBtnDisconnect"] = "Putuskan",

            ["MpBtnScanLan"] = "Pindai Ruang LAN / Wi-Fi",

            ["RaCenterTitle"] = "PUSAT RETROACHIEVEMENTS",

            ["RaTestConn"] = "Uji Koneksi",

            ["RaRefreshProfile"] = "Segarkan Profil & Poin",

            ["RaSyncQueue"] = "Sinkronkan Antrean Offline",

            ["RaAccountSettings"] = "Akun & Masuk",

            ["RaOpenWeb"] = "Buka di RetroAchievements.org",

            ["RaFilterAll"] = "Semua",

            ["RaFilterUnlocked"] = "Terbuka",

            ["RaFilterLocked"] = "Terkunci",

            ["RaFilterMissable"] = "Dapat Terlewat",

            ["RaFilterLeaderboards"] = "Papan Peringkat",

            ["PauseBadge"] = "DIJEDA",

            ["PauseTabSlots"] = "Slot Simpanan (10)",

            ["PauseTabSkins"] = "Skin & Overlay",

            ["PauseTabVideo"] = "Video & Performa",

            ["PauseTabAudio"] = "Mixer Audio",

            ["PauseTabLink"] = "Multipemain / Link",

            ["PauseTabSensors"] = "Sensor & Core",

            ["PauseTabRam"] = "Pencari RAM",

            ["PauseExitLib"] = "Keluar ke Pustaka",

            ["UpdateCheckingTitle"] = "Memeriksa pembaruan...",

            ["UpdateCheckingSubtitle"] = "Memeriksa GitHub Releases API (ReiKatari/STORM_N64) dan mirror STORM GAMES WORLD...",

            ["UpdateAvailableTitle"] = "Pembaruan tersedia",

            ["UpdateCurrentLabel"] = "Terpasang",

            ["UpdateNewLabel"] = "Versi Baru",

            ["UpdateWhatsNewLabel"] = "Yang baru:",

            ["UpdateNowBtn"] = "Perbarui sekarang",

            ["UpdateRemindLaterBtn"] = "Ingatkan nanti",

            ["UpdateSkipVersionBtn"] = "Lewati Versi",

            ["UpdateOpenPageBtn"] = "Buka halaman rilis",

            ["UpdatePreparing"] = "Mempersiapkan...",

            ["UpdateUpToDateTitle"] = "Versi terbaru sudah terpasang",

            ["UpdateUpToDateMsg"] = "Anda menggunakan versi terbaru STORM N64 {0} (sumber: {1}).",

            ["UpdateErrorTitle"] = "Kesalahan Pembaruan",

            ["UpdateErrorDefault"] = "Tidak dapat mengambil informasi pembaruan.",

            ["UpdateErrorDownload"] = "Gagal mengunduh atau memverifikasi paket pembaruan.",

            ["UpdateRetryBtn"] = "Coba lagi",

            ["UpdateOkBtn"] = "OKE",

            ["UpdateSizeMbFmt"] = "{0:F1} MB",

            ["UpdateSpeedMbFmt"] = "{0:F1} MB/s",

            ["RomFoldersTitle"] = "Folder ROM (Pustaka Game)",

            ["RomFoldersDesc"] = "Folder roms bawaan dan direktori standar juga dipindai otomatis.",

            ["BtnAddFolder"] = "Tambah Folder",

            ["BtnRemoveFolder"] = "Hapus",

            ["RomFoldersEmpty"] = "Belum ada folder ROM kustom yang ditambahkan.",

            ["BtnBrowse"] = "Telusuri",

            ["FilterFsr1"] = "AMD FSR 1 (EASU + RCAS)",

            ["FilterFsr3"] = "AMD FSR 3 (Temporal + RCAS)",

            ["FsrQualityLabel"] = "Preset kualitas FSR:",

            ["FsrQuality0"] = "AA Asli (100%)",

            ["FsrQuality1"] = "Kualitas Super (80%)",

            ["FsrQuality2"] = "Kualitas (67%)",

            ["FsrQuality3"] = "Seimbang (59%)",

            ["FsrQuality4"] = "Performa (50%)",

            ["FsrQuality5"] = "Ultra Performa (33%)",

            ["FsrSharpnessLabel"] = "Ketajaman FSR RCAS:",

            ["Depth3dSection"] = "Kedalaman 3D, Efek, dan Warna",

            ["Depth3dModeLabel"] = "Mode kedalaman 3D:",

            ["Depth3dMode0"] = "Nonaktif",

            ["Depth3dMode1"] = "Paralaks 3D (kedalaman jendela)",

            ["Depth3dMode2"] = "3D stereoskopik anaglif (merah / sian)",

            ["Depth3dMode3"] = "3D stereoskopik berdampingan (kacamata XR / VR)",

            ["Depth3dStrengthLabel"] = "Intensitas kedalaman 3D:",

            ["FrameGenToggle"] = "Generasi Frame (60 -> 120 FPS)",

            ["FrameGenNote"] = "Interpolasi titik tengah opsional untuk layar 120 Hz (+~16.7 ms latensi input). Kompatibel dengan RetroAchievements Hardcore.",

            ["GpuRendererLabel"] = "Renderer:",

            ["GpuMinReqLabel"] = "Minimum: OpenGL 3.0 / Vulkan 1.0",

            ["NavCatalog"] = "STORM GAMES WORLD",

            ["NavLibrary"] = "Pustaka",

            ["NavFavorites"] = "Favorit",

            ["NavRecent"] = "Terbaru",

            ["NavSkins"] = "Kulit 3D",

            ["NavAchievements"] = "RetroAchievements",

            ["NavSettings"] = "Pengaturan",

            ["CatalogTitle"] = "STORM GAMES WORLD",

            ["CatalogSubtitle"] = "Katalog resmi gim dan terjemahan Nintendo 64 / 64DD / iQue / Aleck 64",

            ["CatalogSearchPlaceholder"] = "Cari game dan terjemahan di katalog...",

            ["CatalogRefreshBtn"] = "Segarkan",

            ["CatalogFolderLabel"] = "Folder unduhan:",

            ["CatalogRegionAll"] = "Semua wilayah",
            ["CatalogSourceInstalled"] = "Terpasang",
            ["CatalogSourceOtherTeams"] = "Tim lainnya",
            ["HudRewindSpeedFmt"] = "Mundur ({0:0.#}x)",
            ["HudRewindSpeedTitle"] = "MUNDUR",
            ["HudFfSpeedTitle"] = "KECEPATAN",
            ["HudFfMaxLabel"] = "MAKS",
            ["HudRewindEmpty"] = "Tidak ada frame untuk mundur",
            ["CatalogFilterAll"] = "Semua",

            ["CatalogFilterTranslations"] = "Terjemahan",

            ["CatalogFilterUpdatesFmt"] = "Pembaruan ({0})",

            ["CatalogDownloadBtn"] = "Unduh",

            ["CatalogUpdateFmt"] = "Perbarui ({0} -> {1})",

            ["CatalogUpdateBtn"] = "Perbarui",

            ["CatalogTranslateBtn"] = "Unduh Terjemahan (RUS)",

            ["CatalogInstalledBadge"] = "Terpasang",

            ["CatalogUpdateTooltip"] = "Semua simpanan (.sav), save state, .raprog, cheat, dan favorit dimigrasikan otomatis dan file lama dihapus.",

            ["CatalogCancelBtn"] = "Batal",

            ["CatalogEmptyMsg"] = "Game tidak ditemukan. Klik Segarkan atau ubah filter.",

            ["CatalogLoadingMsg"] = "Memuat katalog STORM GAMES WORLD...",

            ["CatalogDownloadingFmt"] = "Mengunduh: {0}",

            ["CatalogDoneMsgFmt"] = "Selesai: {0}",

            ["BtnUpdateFromSgw"] = "Perbarui dari STORM GAMES WORLD",

            ["BadgeUpdatePrefix"] = "UPD",

            ["UpdateSourceLabel"] = "Sumber unduhan",

            ["DefaultUpdateSourceSetting"] = "Sumber pembaruan default:",

            ["AutoCheckGameUpdatesSetting"] = "Pemeriksaan latar untuk pembaruan game dan terjemahan (STORM GAMES WORLD)",

            ["SgwSaveMigrationNote"] = "Simpanan (.sav), save state, cheat, dan favorit dimigrasikan secara otomatis.",

            ["CatalogMetaTitle"] = "Judul game:",

            ["CatalogMetaRegion"] = "Wilayah:",

            ["CatalogMetaVersion"] = "Versi:",

            ["CatalogMetaCodeName"] = "Nama kode:",

            ["CatalogMetaTitleId"] = "Title ID:",

            ["CatalogMetaTranslator"] = "Penerjemah:",

            ["CatalogMetaTranslationVersion"] = "Versi terjemahan:",

            ["CatalogMetaSize"] = "Ukuran file:",

            ["CatalogNotesShow"] = "Tampilkan catatan terjemahan",

            ["CatalogNotesHide"] = "Sembunyikan catatan terjemahan",

            ["CatalogHttp404Error"] = "Berkas tidak ditemukan atau sementara tidak tersedia di server (HTTP 404)",

            ["CatalogBannerUpdatesFmt"] = "{0} pembaruan game tersedia di STORM GAMES WORLD",

            ["CatalogBannerOpenUpdates"] = "Buka",

            ["CatalogReasonRusAvailable"] = "Terjemahan bahasa Rusia tersedia",

            ["CatalogReasonTransUpdate"] = "Pembaruan terjemahan tersedia",

            ["CatalogReasonNewVersion"] = "Versi ROM lebih baru tersedia",

            ["CatalogTransTypeTextAndTextures"] = "Teks dan Tekstur",

            ["CatalogTransTypeTextOnly"] = "Teks",

            ["CatalogTransTypeTextAndVoice"] = "Teks dan Suara",

            ["CatalogTransTypeFull"] = "Terjemahan Penuh",

            ["CatalogTransTypeVoice"] = "Suara",

            ["CatalogTransTypeSubtitles"] = "Subtitel",

            ["FsrInterlockLiteBanner"] = "Profil Ringan (PC Lama) aktif - AMD FSR 3 dan Generasi Frame (60 -> 120 FPS) dikunci",

            ["FsrInterlockSwitchBalancedBtn"] = "Beralih ke Seimbang",

            ["FsrInterlockShaderBanner"] = "Shader kustom aktif (.slangp: {0}) - AMD FSR bawaan dinonaktifkan",

            ["FsrInterlockResetShaderBtn"] = "Reset shader (.slangp)",

            ["FsrInterlockActiveFsr1"] = "Aktif: AMD FSR 1 (SkiaSharp GPU SkSL)",

            ["FsrInterlockActiveFsr3"] = "Aktif: AMD FSR 3 (SkiaSharp GPU SkSL)",

            ["FsrInterlockFrameGenActive"] = "Generasi Frame 60 -> 120 FPS",

            ["FsrInterlockSelectFsrHint"] = "Pilih filter AMD FSR 1 atau AMD FSR 3 untuk mengatur ketajaman dan preset kualitas",

            ["FsrInterlockRequiresFsrHint"] = "Hanya tersedia saat AMD FSR 1 atau AMD FSR 3 dipilih",

            ["FsrInterlockControlsShaderDisabled"] = "Dinonaktifkan: override shader .slangp kustom aktif",

            ["FsrInterlockFrameGenLockReason"] = "Dikunci di profil Ringan (PC Lama). Beralih ke Seimbang untuk mengaktifkan 60 -> 120 FPS.",

            ["FsrInterlockFsr3LockHint"] = "AMD FSR 3 dikunci di profil Ringan (PC Lama) (gunakan Bilinear atau AMD FSR 1).",

            ["FsrInterlockFsr3RejectedMsg"] = "AMD FSR 3 tidak tersedia di profil Ringan (PC Lama) - dikembalikan ke Bilinear.",

            ["FsrInterlockLockedTag"] = "Terkunci",

            ["ModFilterAll"] = "Semua Mod",

            ["SystemLcdFilterLabel"] = "Filter LCD Sistem:",

            ["UpscalingAlgorithmLabel"] = "Algoritme Upscaling:",

            ["FilterNearest"] = "Tidak ada (Nearest)",

            ["FilterBilinear"] = "Filter Linear",

            ["FilterLcdGrid"] = "LCD",

            ["FilterRgbSubpixel"] = "Subpiksel LCD",

            ["FilterXbrzLite"] = "xBRZ-Lite",

            ["FilterCrtScanlines"] = "Scanlines",

            ["FilterSharpBilinear"] = "Bilinear Tajam",

            ["UnitMb"] = "MB",

            ["UnitKb"] = "KB",

            ["UnitBytes"] = "byte",

            ["UnitMs"] = "ms",

            ["UnitHz"] = "Hz",

            ["UnitKhz"] = "kHz",

            ["UnitFrames"] = "frame",

            ["UnitPts"] = "poin",

            ["CommonError"] = "Kesalahan",

            ["SizeMbFmt"] = "{0:0.1} MB",

            ["SizeKbFmt"] = "{0:0} KB",

            ["ProgressMbOfMbFmt"] = "{0:F1} / {1:F1} MB",

            ["RegionUsa"] = "USA",

            ["RegionEurope"] = "EUR",

            ["RegionJapan"] = "JPN",

            ["RegionRussia"] = "RUS",

            ["RegionWorld"] = "WW",

            ["StatusReady"] = "SIAP",

            ["StatusAudioDsp"] = "48000 Hz Hermite DSP",

            ["StatusCoresReady"] = "Core terpadu STORM N64 siap",

            ["StatusMetricsFmt"] = "{0} | {1:0.0} FPS | {2:0.1} ms",

            ["UiConfigSaved"] = "Konfigurasi disimpan",

            ["UiSelectOrDropRom"] = "Pilih game dari pustaka atau letakkan file ROM ke dalam jendela",

            ["UiLaunchFailedFmt"] = "Gagal menjalankan {0}",

            ["UiRaSummaryFmt"] = "RetroAchievements: {0} ({1}/{2} | {3} pts)",

            ["UiUnsupportedFileFmt"] = "File tidak didukung atau rusak: {0}",

            ["MainCoresVersionFmt"] = "Core Terpadu STORM N64 | versi storm_n64_core: {0}",

            ["AboutOpenSourceDesc"] = "100% perangkat lunak sumber terbuka gratis (MPL-2.0): tanpa iklan, langganan, atau telemetri.",

            ["PrivacyPolicyLink"] = "Kebijakan Privasi",

            ["ThirdPartyLicensesLink"] = "Lisensi Pihak Ketiga",

            ["DialogRomFilterName"] = "ROM Nintendo 64 / 64DD / iQue / Aleck 64",

            ["BentoHardwareHeader"] = "CORE AKTIF & SKIN 3D",

            ["BentoCoreNotLoaded"] = "Core belum dimuat",

            ["BentoCoresPrefix"] = "Core:",

            ["SetSecStormCoreCompiler"] = "STORM CORE & STORM COMPILER",

            ["SetEnableStormCompiler"] = "Aktifkan STORM COMPILER (Akselerasi VR4300/RDP + Run-Ahead)",

            ["SetStormCompilerModeLabel"] = "Mode STORM COMPILER:",

            ["StormCompilerModeBalanced"] = "Seimbang",

            ["StormCompilerModePerformance"] = "Performa",

            ["StormCompilerModeMaximum"] = "Maksimum (Disarankan)",

            ["StormCompilerOffLabel"] = "Mati (Skalar)",

            ["BentoCompilerPrefix"] = "Kompilator:",

            ["SetSecPerformanceTiming"] = "Performa, Pewaktuan & Putar Ulang",

            ["SetSecCoreBios"] = "Wilayah Konsol & Disk 64DD",

            ["BentoConfigureSkinsBtn"] = "Atur skin 3D & overlay",

            ["HeroViewFullCoverTip"] = "Klik untuk melihat sampul layar penuh",

            ["HeroEmptyTitle"] = "Pilih game dari pustaka Anda atau jatuhkan ROM",

            ["HeroDesc"] = "Mendukung Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64, skin 3D, dan patch IPS/UPS/BPS.",

            ["HeroLaunchGame"] = "Mulai Permainan",

            ["HeroGameDetails"] = "Detail Game",

            ["HeroReadyBannerFmt"] = "STORM N64 {0} - Siap dijalankan",

            ["HeroSpecLine"] = "STORM CORE + STORM COMPILER | 60 FPS | 48 kHz Hermite",

            ["HeroDropTip"] = "Jatuhkan file .z64, .n64, .v64, .ndd, .wad, .u3, .zip, atau .7z ke jendela atau pilih folder gim.",

            ["HeroMetaFmt"] = "Kode: {0} | {1} | CRC32: {2}",

            ["HeroPlaysWithCoverFmt"] = "Dimainkan: {0} | Klik sampul untuk memperbesar layar penuh.",

            ["HeroPlaysNoCoverFmt"] = "Dimainkan: {0} | Buka Detail Game untuk mengatur cheat dan simpanan.",

            ["FilterAll"] = "Semua",

            ["FilterFavorites"] = "Favorit",

            ["FilterWithAchievements"] = "Dengan Pencapaian",

            ["ViewTable"] = "Tabel",

            ["ViewGrid"] = "Kisi",

            ["PickRomFolderTitle"] = "Pilih folder gim Nintendo 64 / 64DD / iQue / Aleck 64",

            ["FolderAddedFmt"] = "Folder ditambahkan: {0}",

            ["ColPlatform"] = "Sistem Platform",

            ["ColGameTitle"] = "JUDUL GAME",

            ["ColRegion"] = "Wilayah",

            ["ColCode"] = "CODE",

            ["ColSize"] = "Ukuran",

            ["ColPlays"] = "DIMAINKAN",

            ["ColLastPlayed"] = "Terakhir dimainkan",

            ["InspectorTitle"] = "INSPEKTUR KARTRID",

            ["InspectorSelectGame"] = "Pilih game",

            ["InspectorQuickSlots"] = "SLOT SIMPAN CEPAT (1..4)",

            ["InspectorSystemProfile"] = "PROFIL SISTEM",

            ["InspectorActiveCore"] = "Core aktif:",

            ["InspectorSkin"] = "Skin 3D:",

            ["InspectorOverlay"] = "Overlay:",

            ["InspectorBtnProps"] = "Properti",

            ["InspectorBtnCheats"] = "Cheat",

            ["InspectorBtnSaves"] = "Simpanan",

            ["InspectorSelectInList"] = "Pilih game dari daftar",

            ["SlotEmptyWord"] = "Kosong",

            ["SlotNumberFmt"] = "Slot {0}",

            ["SlotEmptyLabel"] = "Slot kosong",

            ["CmdSearchHint"] = "Masukkan perintah atau judul game...",

            ["CmdEscHint"] = "ESC untuk menutup",

            ["CmdLaunchTitle"] = "Luncurkan game yang dipilih",

            ["CmdLaunchSub"] = "Jalankan ROM Nintendo 64 / 64DD / iQue / Aleck 64 aktif sekarang",

            ["CmdSkinsTitle"] = "Skin 3D & overlay",

            ["CmdSkinsSub"] = "70 skin 3D unik dan tombol untuk semua 7 platform N64",

            ["CmdSettingsTitle"] = "Buka Pengaturan",

            ["CmdSettingsSub"] = "Core terpadu STORM N64, filter video, mixer audio & input",

            ["CmdRescanTitle"] = "Pindai ulang folder game",

            ["CmdRescanSub"] = "Cari file .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z",

            ["CmdCheckUpdatesTitle"] = "Periksa Pembaruan",

            ["CmdCheckUpdatesSub"] = "Pemeriksaan cermin ganda di GitHub & STORM GAMES WORLD",

            ["CoverAutoLoading"] = "Memuat sampul dari Libretro Thumbnails...",

            ["CoverAutoDisabled"] = "Unduh sampul otomatis dinonaktifkan. Klik 'Unduh Sampul'.",

            ["CoverDownloadBtn"] = "Unduh Sampul",

            ["CoverRefreshBtn"] = "Segarkan Sampul",

            ["CoverSearching"] = "Mencari sampul...",

            ["CoverNotFoundLibretro"] = "Sampul tidak ditemukan di Libretro Thumbnails.",

            ["DropImportTitle"] = "LETAKKAN FILE UNTUK MENJALANKAN & MENGIMPOR",

            ["DropImportSub"] = "Mendukung .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z, dan folder",

            ["RomDetailsTabInfo"] = "Info Kartrid",

            ["RomDetailsTabSaves"] = "Simpanan (10 Slot)",

            ["RomFieldTitle"] = "Judul Game:",

            ["RomFieldFile"] = "Berkas:",

            ["RomFieldExtension"] = "Ekstensi:",

            ["RomFieldPlatform"] = "Platform:",

            ["RomFieldHeader"] = "Header ROM:",

            ["RomFieldCode"] = "Kode Game:",

            ["RomFieldRegion"] = "Wilayah:",

            ["RomFieldSize"] = "Ukuran:",

            ["RomFieldRaHash"] = "Hash RetroAchievements:",

            ["RomFieldSavSave"] = "Simpanan baterai (.sav):",

            ["RomFieldSavSize"] = "Ukuran .sav:",

            ["RomSavNotCreated"] = "Belum dibuat",

            ["CheatsHardcoreLocked"] = "Mode Hardcore RetroAchievements aktif: cheat dikunci.",

            ["CheatsNoneAdded"] = "Belum ada cheat yang ditambahkan.",

            ["CheatNamePlaceholder"] = "Nama cheat",

            ["CheatCodePlaceholder"] = "Kode (GameShark, ActionReplay, atau GameGenie)",

            ["BtnAddCheatCode"] = "Tambah Kode Cheat",
            ["BtnAddToCheatCode"] = "Tambah ke kode",
            ["FilterAllPlatforms"] = "Semua Platform",

            ["BootInitCore"] = "Menginisialisasi core dan skin 3D...",

            ["BootCoreSkipHintFmt"] = "Core: {0} | 60 Hz | Klik untuk lewati",

            ["SkinNoneUpper"] = "TANPA SKIN",

            ["SkinNoneLabel"] = "Tanpa Skin",

            ["HudSkinBtn"] = "Skin 3D",

            ["HudOverlayBtn"] = "Overlay Tombol",

            ["HudRewindBtn"] = "PUTAR ULANG",

            ["HudFastForwardFmt"] = "Percepat ({0:0.#}x)",

            ["HudFullscreenBtn"] = "Layar penuh (F11)",

            ["HudSaveStateBtn"] = "Simpan (F5)",

            ["HudLoadStateBtn"] = "Muat (F8)",

            ["HudScreenshotBtn"] = "Tangkapan layar (F12)",

            ["HudPauseBtn"] = "Jeda (Esc)",

            ["HudExitBtn"] = "Keluar",

            ["HudRumbleSuffix"] = " | Getar",

            ["HudRewindDone"] = "Bingkai diputar ulang",

            ["HudScreenshotSavedFmt"] = "Tangkapan layar disimpan: {0}",

            ["HudScreenshotErrFmt"] = "Kesalahan tangkapan layar: {0}",

            ["PauseEscResume"] = "ESC - Lanjutkan",

            ["PauseBtnResume"] = "Lanjutkan",

            ["PauseBtnRewind"] = "PUTAR ULANG",

            ["PauseBtnReset"] = "Reset Konsol",

            ["PauseBtnExitLib"] = "Keluar ke Pustaka",

            ["PauseHardcoreTag"] = "  |  RETROACHIEVEMENTS HARDCORE",

            ["PauseSaveBtn"] = "Simpan",

            ["PauseLoadBtn"] = "Muat",

            ["PauseActivePlatFmt"] = "Platform aktif: {0}",

            ["PausePatchesTitle"] = "Patch ROM",

            ["PauseApplyPatchBtn"] = "Terapkan Patch IPS/UPS/BPS...",

            ["PausePickPatchTitle"] = "Pilih file patch (.ips, .ups, .bps)",

            ["PauseCheatMgrBtn"] = "Manajer Cheat",

            ["RamTapNewSearch"] = "Klik 'Pencarian Baru' untuk mengambil snapshot RAM",

            ["RamBtnNewSearch"] = "Pencarian Baru",

            ["RamRegionLabel"] = "Wilayah Memori:",

            ["RamSizeLabel"] = "Ukuran Nilai:",

            ["Ram8Bit"] = "8-bit (1 byte)",

            ["Ram16Bit"] = "16-bit (2 byte)",

            ["Ram32Bit"] = "32-bit (4 byte)",

            ["RamSearchValueHint"] = "Nilai pencarian",

            ["RamWriteValueHint"] = "Tulis nilai",

            ["RamSnapshotFmt"] = "Snapshot dibuat: {0} alamat",

            ["RamEq"] = "Sama dengan",

            ["RamGt"] = "Lebih besar",

            ["RamLt"] = "Lebih kecil",

            ["RamInc"] = "Meningkat",

            ["RamDec"] = "Menurun",

            ["RamHitRowFmt"] = "{0}  |  Saat ini: {1} (0x{2:X})",

            ["RamBtnWrite"] = "Tulis",

            ["RamWroteFmt"] = "Menulis {0} ke {1}",

            ["RamMatchesFmt"] = "Kecocokan ditemukan: {0}",

            ["CoreConsoleReset"] = "Konsol direset",

            ["CoreSlowdownHardcoreBlocked"] = "Perlambatan dinonaktifkan dalam mode RetroAchievements Hardcore",

            ["CoreStepHardcoreBlocked"] = "Langkah per-frame dinonaktifkan di mode RetroAchievements Hardcore",

            ["CorePatchHardcoreBlocked"] = "Penerapan soft patch saat bermain dinonaktifkan dalam mode Hardcore",

            ["CorePatchAppliedFmt"] = "Patch diterapkan: {0}",

            ["CoreStateSavedFmt"] = "State disimpan ke slot {0}",

            ["CoreStateLoadedFmt"] = "State dimuat dari slot {0}",

            ["CoreLoadHardcoreBlocked"] = "Muat save state dinonaktifkan dalam mode RetroAchievements Hardcore",

            ["CoreRewindHardcoreBlocked"] = "Putar ulang dinonaktifkan di mode Hardcore RetroAchievements",

            ["CoreLinkTimeoutFmt"] = "Batas waktu Link habis: {0}:{1}",

            ["CoreLinkActiveFmt"] = "Link aktif: {0}",

            ["CoreLinkErrorFmt"] = "Kesalahan Link ({0}): {1}",

            ["CoreLinkDisconnected"] = "Link terputus",

            ["CoreRamHardcoreBlocked"] = "RAM Finder dinonaktifkan dalam mode RetroAchievements Hardcore",

            ["CoreWriteRamHardcoreBlocked"] = "Penulisan ke memori dinonaktifkan dalam mode RetroAchievements Hardcore",

            ["CoreHardcoreActivated"] = "Hardcore aktif: konsol direset, cheat dan muat state dinonaktifkan",

            ["CoreSwitchedCasual"] = "Beralih ke mode Kasual (tanpa reset)",

            ["CoreAchFallbackFmt"] = "Pencapaian #{0}",

            ["CoreChallengeFallbackFmt"] = "Tantangan #{0}",

            ["CoreLbFallbackFmt"] = "Papan Skor #{0}",

            ["CheatDefaultName"] = "Cheat",

            ["GpuBackendAuto"] = "Otomatis (Vulkan -> OpenGL/ANGLE -> Perangkat Lunak, min. OpenGL 3.0 / Vulkan 1.0)",

            ["GpuBackendSoftware"] = "Skia CPU Perangkat Lunak (min. OpenGL 3.0 / Vulkan 1.0 untuk GPU)",

            ["GpuBackendFmt"] = "{0} / Skia GPU (min. OpenGL 3.0 / Vulkan 1.0)",

            ["RaUiSignInHint"] = "RetroAchievements: masuk melalui Pengaturan -> RetroAchievements",

            ["RaUiConnecting"] = "Menghubungkan ke retroachievements.org...",

            ["RaUiRefreshFailed"] = "Gagal menyegarkan profil",

            ["RaUiTestingServer"] = "Menguji server RetroAchievements...",

            ["RaUiSyncingQueue"] = "Menyinkronkan antrean luring...",

            ["RaUiSyncedQueueFmt"] = "Tersinkron: {0} | Tertunda: {1}",

            ["RaUiLibraryGamesHeader"] = "GAME PUSTAKA - KLIK UNTUK MEMERIKSA PENCAPAIAN & PAPAN PERINGKAT",

            ["RaUiNoGames"] = "Belum ada game di pustaka.",

            ["RaUiPendingHash"] = "Hash tertunda",

            ["RaUiInspectBtn"] = "Periksa ->",

            ["RaUiConnectedFmt"] = "Terhubung: {0}",

            ["RaUiNotConnected"] = "Tidak terhubung (Pengaturan -> RetroAchievements)",

            ["RaUiPointsSummaryFmt"] = "Hardcore: {0} poin  |  Casual: {1} poin  |  Peringkat: #{2}  |  Antrean: {3}",

            ["RaUiPointsZero"] = "Poin: 0 poin",

            ["RaUiModeHardcoreLong"] = "Mode: Hardcore (muat save state, mundur, cheat, pencari RAM, overclock & pelambatan dinonaktifkan)",

            ["RaUiModeCasualLong"] = "Mode: Casual (standar)",

            ["RaUiSignInFirst"] = "Masuk ke RetroAchievements terlebih dahulu di Pengaturan.",

            ["RaUiLoadingForGameFmt"] = "Memuat pencapaian untuk {0}...",

            ["RaUiGameLoadedFmt"] = "{0}: {1}/{2} ({3}/{4} poin) | {5} papan peringkat",

            ["RaUiNoSetHashFmt"] = "Set RetroAchievements resmi tidak ditemukan untuk {0} (hash {1}).",

            ["RaUiSelectedHeader"] = "PENCAPAIAN & PAPAN PERINGKAT GAME TERPILIH",

            ["RaUiSelectAnyHint"] = "Pilih game di bawah atau luncurkan untuk memeriksa trofi Hardcore/Casual, penanda bisa terlewat, dan papan peringkat.",

            ["RaUiNoLeaderboards"] = "Tidak ada papan peringkat untuk game ini.",

            ["RaUiMissableTag"] = " [BISA TERLEWAT]",

            ["RaUiChallengeTag"] = " [TANTANGAN AKTIF]",

            ["RaBadgeLocked"] = "Terkunci",

            ["RaBadgeHardcore"] = "Mode Hardcore",

            ["RaBadgeCasual"] = "Kasual",

            ["RaBannerHardcore"] = "RetroAchievements - Hardcore",

            ["RaBannerCasual"] = "RetroAchievements - Casual",

            ["RaTrophyUnlockedFmt"] = "TROFI TERBUKA [{0}] (+{1} poin)",

            ["RaChallengeManyFmt"] = "Tantangan Aktif ({0}): {1}",

            ["RaChallengeSingleFmt"] = "Tantangan Aktif: {0}",

            ["RaLbBannerFmt"] = "Papan Skor: {0}",

            ["RaLbSubmittedFmt"] = "Papan Skor Terkirim: {0} ({1})",

            ["RaLbCanceledFmt"] = "Papan Skor Dibatalkan: {0}",

            ["RaSvcLoggedOut"] = "Keluar dari RetroAchievements.",

            ["RaSvcCredsReq"] = "Masukkan nama pengguna dan kata sandi RetroAchievements.",

            ["RaSvcConnectedFmt"] = "Terhubung: {0} | Hardcore: {1} poin | Kasual: {2} poin",

            ["RaSvcLoginError"] = "Login gagal",

            ["RaSvcInvalidCreds"] = "Kredensial tidak valid",

            ["RaSvcNetErrFmt"] = "Kesalahan jaringan RA: {0}",

            ["RaSvcTestOkFmt"] = "OK ({0} ms) - {1} | Hardcore: {2} | Casual: {3}",

            ["RaSvcTokenRejectedFmt"] = "Token ditolak ({0} ms)",

            ["RaSvcReachableFmt"] = "Server terjangkau ({0} ms) - Masuk untuk melacak trofi",

            ["RaSvcErrFmt"] = "Kesalahan: {0}",

            ["RaSvcProfileUpdatedFmt"] = "Profil diperbarui: {0} ({1} poin)",

            ["RaSvcGameFallbackFmt"] = "Game #{0}",

            ["RaSvcInsufficientData"] = "Data tidak cukup untuk sesi RetroAchievements.",

            ["RaSvcHashNotFoundFmt"] = "Game dengan hash {0} tidak ditemukan di RetroAchievements.",

            ["RaSvcRecognizedFmt"] = "Game dikenali ({0}), menunggu server RA.",

            ["RaSvcCheckErrFmt"] = "Kesalahan pemeriksaan game RA: {0}",

            ["SgwMissingDownloadUrl"] = "URL unduhan tidak ada",

            ["SgwHtmlInsteadOfRom"] = "Server mengembalikan HTML alih-alih biner ROM",

            ["SgwExtractingArchive"] = "Mengekstrak arsip...",

            ["SgwArchiveNoValidRom"] = "Arsip tidak berisi ROM N64 / 64DD / iQue / Aleck 64 yang valid",

            ["SgwStagedVerifyFailed"] = "Verifikasi payload ROM gagal",

            ["SgwUnsafeDestName"] = "Nama file tujuan tidak aman",

            ["SgwMigratingSaves"] = "Memigrasikan simpanan...",

            ["SgwFinalVerifyFailed"] = "Verifikasi akhir ROM gagal",

            ["SgwInspectFailed"] = "Gagal memeriksa ROM yang diunduh",

            ["SgwUnexpectedRespFmt"] = "Tipe respons tidak terduga: {0}",

            ["SgwDownloadingShort"] = "Mengunduh...",

            ["StudioTitle"] = "STUDIO SKIN 3D & OVERLAY PER SISTEM",

            ["StudioSubtitle"] = "Atur skin 3D, tata letak overlay, gaya tombol, dan shader secara terpisah untuk 7 platform N64.",

            ["StudioPickSkinFmt"] = "PEMILIHAN SKIN 3D UNTUK {0}",

            ["StudioSkinDimmingLong"] = "Peredupan malam skin 3D (mengurangi kecerahan cangkang & LED)",

            ["StudioOverlayProfileFmt"] = "PROFIL OVERLAY & TOMBOL INDEPENDEN UNTUK {0}",

            ["StudioOverlayLayoutLabel"] = "Tata letak overlay:",

            ["StudioBtnStyleLabel"] = "Gaya tombol overlay:",

            ["StudioOverlayOpacityLabel"] = "Opasitas overlay:",

            ["StudioOverlayScaleLabel"] = "Skala panel tombol:",

            ["StudioShowButtonsChk"] = "Tampilkan panel tombol interaktif",

            ["StudioShowShouldersChk"] = "Tampilkan tombol aksi platform (64DD / Mic / Koin)",

            ["StudioSeparateABChk"] = "Pisahkan tombol A dan B (tanpa tumpang tindih)",

            ["StudioAbSpacingLabel"] = "Jarak tombol A / B (%):",

            ["StudioOverlayPreviewHdr"] = "PRATINJAU OVERLAY",

            ["StudioScreenShaderHdrFmt"] = "UKURAN LAYAR, POSISI & SHADER RETROARCH UNTUK {0}",

            ["StudioPresetInsideSkin"] = "Di Dalam Skin 3D",

            ["StudioPresetMaxAspect"] = "Maksimum (Sesuai Aspek)",

            ["StudioPresetFullscreen"] = "Layar Penuh (100%)",

            ["StudioPresetPixelPerfect"] = "Sempurna Piksel",

            ["StudioAutoHideSkinFs"] = "Sembunyikan otomatis skin 3D di layar penuh",

            ["StudioCustomRectChk"] = "Aktifkan ukuran dan posisi layar kustom",

            ["StudioScreenW"] = "Lebar layar (%):",

            ["StudioScreenH"] = "Tinggi layar (%):",

            ["StudioScreenPosX"] = "Posisi X (tengah %):",

            ["StudioScreenPosY"] = "Posisi Y (tengah %):",

            ["StudioScreenRotLabel"] = "Rotasi layar:",

            ["StudioDeg0"] = "0 derajat",

            ["StudioDeg90"] = "90 derajat",

            ["StudioDeg180"] = "180 derajat",

            ["StudioDeg270"] = "270 derajat",

            ["StudioShaderOffBuiltin"] = "Dinonaktifkan (Bawaan)",

            ["StudioShaderLabel"] = "Shader RetroArch (.slangp):",

            ["StudioResetGeoBtn"] = "Atur Ulang Geometri Layar",

            ["SetSearchNotFoundFmt"] = "Tidak ada hasil untuk '{0}'.",

            ["SetCpuCoresInfoFmt"] = "Core CPU: {0} | OS 64-bit: {1} | Disarankan: {2}",

            ["SetHwAuto"] = "Otomatis",

            ["SetSkipBios"] = "Lewati intro BIOS saat mulai",

            ["SetRewindBlocked"] = "Aktifkan putar ulang waktu (terkunci di Hardcore)",

            ["SetRewindEnable"] = "Putar balik",

            ["SetRunAheadLabel"] = "Frame Run-Ahead input:",

            ["SetRewindBufLabel"] = "Ukuran buffer putar ulang:",

            ["SetFastForwardLabel"] = "Kecepatan percepatan:",
            ["SetRewindSpeedLabel"] = "Kecepatan mundur:",
            ["GamepadP1Label"] = "Pemain 1",
            ["GamepadP2Label"] = "Pemain 2",
            ["GamepadSwapPlayers"] = "Tukar Pemain 1 / Pemain 2",
            ["GamepadConnectedFmt"] = "Terhubung (Kontroler #{0})",
            ["GamepadDisconnected"] = "Terputus",

            ["SetSecBiosFiles"] = "File BIOS 64DD (opsional)",

            ["SetSecVidScale"] = "Skala internal (1x..4x), upscaling & performa",

            ["SetVidInternalScale"] = "Resolusi internal:",

            ["SetScale1xLong"] = "1x asli (320x240)",

            ["SetScale1xShort"] = "1x Asli",

            ["SetUpscalerNearestDesc"] = "Nearest (Piksel tajam)",

            ["SetUpscalerXbrzDesc"] = "xBRZ HD (Diagonal smoothing)",

            ["SetUpscalerScale2xDesc"] = "Scale2x / EPX (Classic pixel-art)",

            ["SetUpscalerMmpxDesc"] = "MMPX Sharp (Crisp edges)",

            ["SetUpscalerLcdDesc"] = "LCD Subpixel HD (Subpixel grid HD)",

            ["SetUpscalerCrtDesc"] = "CRT Scanlines HD (CRT scan HD)",

            ["SetCpuOverclockHardcore"] = "Overclock CPU (Hardcore 100%):",

            ["SetCpuOverclockLabel"] = "Frekuensi CPU (Overclock):",

            ["SetFrameSkipLabel"] = "Lewati frame:",

            ["SetFrameSkip0"] = "Mati (0)",

            ["SetFrameSkip1"] = "1 frame",

            ["SetFrameSkip2"] = "2 frame",

            ["SetFrameSkip3"] = "3 frame",

            ["SetFrameSkip4"] = "4 frame",

            ["SetSecVidColor"] = "Koreksi Warna, Palet N64 & Overscan",

            ["SetColorModesLabel"] = "Mode koreksi warna:",

            ["SetColorOff"] = "Dinonaktifkan (RGB Mentah)",

            ["SetColorCurves"] = "Kurva Tepat",

            ["SetColorModBal"] = "Seimbang Modern",

            ["SetColorModBoost"] = "Cerah Modern",

            ["SetColorReduce"] = "Kurangi Kontras",

            ["SetColorLow"] = "Kontras Rendah",

            ["SetColorModAcc"] = "Akurat Modern",

            ["SetVideoFilterLabel"] = "Filter:",

            ["SetAspectModeLabel"] = "Penskalaan aspek layar:",

            ["SetAspectKeep"] = "Pertahankan rasio aspek",

            ["SetAspectInt"] = "Integer (Pixel-Perfect)",

            ["SetAspectStretch"] = "Regangkan ke viewport",

            ["SetGhostingCheck"] = "Ghosting matriks LCD:",

            ["SetBoot3dCheck"] = "Tampilkan layar pembuka 3D STORM saat game dimulai",

            ["SetDownloadingCovers"] = "Mengunduh sampul yang kurang...",

            ["SetCoverCacheClearedFmt"] = "Cache sampul dibersihkan ({0} file)",

            ["MpUiStatusFmt"] = "Status: {0}",

            ["MpUiActiveLineFmt"] = "Mode: {0} | Pemain: {1} | Port: {2} | Ping: {3} ms",

            ["MpUiBannerDesc"] = "Atur adaptor 4-pemain Four Score, Rumble Pak Port 2, sisip otomatis 64DD, dan slot koin.",

            ["MpUiLinkModeLabel"] = "Mode Link:",

            ["MpUiRoomNameLabel"] = "Nama Ruang:",

            ["MpUiPortLabel"] = "Port (Data / TCP):",

            ["MpUiConnectingFmt"] = "Menghubungkan: {0}...",

            ["MpUiStartedFmt"] = "Link dimulai: {0}",

            ["MpUiStartHint"] = "Jalankan game terlebih dahulu atau periksa IP/port host",

            ["MpUiScanningLan"] = "Memindai jaringan lokal (UDP 54321)...",

            ["MpUiFoundRoomsFmt"] = "Ditemukan {0} ruang LAN",

            ["MpUiNoRooms"] = "Tidak ada ruang LAN aktif",

            ["MpUiJoinArrow"] = "Gabung ->",

            ["AudSecDsp"] = "DSP audio 48000 Hz, filter high-pass & mixer 6-kanal",

            ["AudHpLabel"] = "Filter High-Pass:",

            ["AudHpOff"] = "Nonaktif",

            ["AudHpAcc"] = "Akurat",

            ["AudHpDc"] = "Hapus Offset DC",

            ["AudInterpLabel"] = "Interpolasi audio:",

            ["AudInterpNear"] = "Terdekat",

            ["AudInterpLin"] = "Filter Linear",

            ["AudInterpHerm"] = "Cubic Hermite (Kualitas Tinggi)",

            ["AudDrcLabel"] = "Kontrol Laju Dinamis (DRC)",

            ["AudMuteLabel"] = "Bisukan Audio",

            ["AudMasterVolLabel"] = "Volume utama:",

            ["AudCh1"] = "Kanal 1: Aliran Utama AI (PCM L/R)",

            ["AudCh2"] = "Kanal 2: Sintesis Suara RSP",

            ["AudCh3"] = "Kanal 3: Musik & Efek Suara",

            ["AudCh4"] = "Kanal 4: Ambien & Dinamika",

            ["AudCh5"] = "Kanal 5: Buffer Sampel DMA",

            ["AudCh6"] = "Kanal 6: Reverb & Sub-Bass",

            ["AudUiSoundsLabel"] = "Suara taktil UI STORM",
            ["AudStereoPanoramaTitle"] = "Panorama Stereo",
            ["AudStereoPanoramaOff"] = "Mati",
            ["AudStereoPanoramaLevelFmt"] = "Tingkat {0} / 12",
            ["TvCalTitle"] = "Kalibrasi TV",
            ["TvCalDesc"] = "Derau salju putih analog CRT dan koleksi pola uji siaran TV klasik",
            ["TvCalOpenBtn"] = "Buka Layar Kalibrasi",
            ["TvCalBgToggle"] = "Aktifkan sebagai latar emulator",
            ["TvCalHudHint"] = "Kiri/Kanan - ganti pola | Enter/Spasi - HUD | Esc - keluar",
            ["TvModeOff"] = "Mati",
            ["TvModeWhiteSnow"] = "Salju Putih",
            ["TvModeUeit"] = "UEIT-0167",
            ["TvModeTit0249"] = "TIT-0249",
            ["TvModeSmpte"] = "SMPTE RP 219",
            ["TvModePm5544"] = "Philips PM5544",
            ["TvModeEbu"] = "Batang Warna EBU",
            ["TvModeFubk"] = "Telefunken FuBK",
            ["TvModeIndianHead"] = "RCA Indian Head",

            ["SetSecSkins"] = "Skin 3D & overlay per sistem",

            ["SetSkinDimLabel"] = "Peredupan malam skin 3D",

            ["SetOpenStudioBtn"] = "Buka Studio Skin 3D dengan Pratinjau Langsung",

            ["SetSecKeyboard"] = "Pemetaan keyboard (klik tombol untuk mengatur ulang)",

            ["KeyUpLabel"] = "D-Pad: Atas",

            ["KeyDownLabel"] = "D-Pad: Bawah",

            ["KeyLeftLabel"] = "D-Pad: Kiri",

            ["KeyRightLabel"] = "D-Pad: Kanan",

            ["KeyALabel"] = "Tombol A",

            ["KeyBLabel"] = "Tombol B",

            ["KeyStartLabel"] = "Tombol Start",

            ["KeySelectLabel"] = "Tombol Select",

            ["KeyFfLabel"] = "Percepat",

            ["KeyRewindLabel"] = "Putar balik",

            ["SetPressKeyWait"] = "Tekan tombol apa saja...",

            ["SetSecXinput"] = "Gamepad XInput & sensor kartrid",

            ["SetXinputStatusLabel"] = "Status XInput:",

            ["SetXinputActive"] = "Driver XInput aktif (hubungkan kontroler Xbox / kompatibel)",

            ["SetXinputUnavail"] = "XInput tidak tersedia",

            ["SetXinputRumble"] = "Teruskan getaran kartrid ke kontroler XInput",

            ["SetRtcSync"] = "Gunakan jam sistem PC untuk Real-Time Clock (RTC) kartrid",

            ["SetTiltXLabel"] = "Sensor kemiringan Tilt X:",

            ["SetGyroZLabel"] = "Sumbu Gyro Z:",

            ["SetSecRaAccount"] = "Akun RetroAchievements (Status & Poin)",

            ["SetRaNotLinked"] = "Akun RetroAchievements belum terhubung",

            ["SetRaRankWord"] = "Peringkat:",

            ["SetRaLoginDesc"] = "Masukkan nama pengguna & kata sandi RetroAchievements untuk menyinkronkan trofi dan poin",

            ["SetRaUserLabel"] = "Nama pengguna:",

            ["SetRaPassLabel"] = "Kata sandi (tidak disimpan):",

            ["SetRaPassHint"] = "Masukkan kata sandi RetroAchievements",

            ["SetRaBtnSignIn"] = "Masuk ke RetroAchievements",

            ["SetRaAuthorizing"] = "Mengautentikasi di retroachievements.org...",

            ["SetRaBtnSignOut"] = "Keluar",

            ["SetRaHardcoreLong"] = "Mode Hardcore (menonaktifkan muat state, mundur, cheat, RAM Finder, overclock & perlambatan)",

            ["SetRaConfirmTitleMsg"] = "Beralih dari Kasual ke Hardcore di tengah permainan akan mereset konsol sepenuhnya dan menonaktifkan cheat, muat state, mundur, RAM Finder & overclock.",

            ["SetBtnConfirmRestart"] = "Konfirmasi & Mulai Ulang",

            ["SetRaRichPres"] = "Status aktivitas Rich Presence (selalu aktif di Hardcore)",

            ["SetRaEnableChk"] = "Aktifkan RetroAchievements",

            ["SetRaEncoreChk"] = "Mode Encore (picu ulang trofi terbuka)",

            ["SetRaUnofficialChk"] = "Pencapaian Tidak Resmi",

            ["SetRaNotifPopupsChk"] = "Notifikasi Terbuka Dalam Game",

            ["SetRaLbEvalChk"] = "Evaluasi Papan Skor (selalu aktif di Hardcore)",

            ["SetRaLbPopupsChk"] = "Tampilkan Popup Papan Skor (OSD)",

            ["SetRaChallengeIndChk"] = "Indikator Progres & Tantangan",

            ["SetSecThemes9"] = "Tema",

            ["SetSecAccents13"] = "Warna aksen",

            ["SetAccentByTheme"] = "Default tema",

            ["SetSecFonts10"] = "Font Antarmuka (10 preset)",

            ["SetSecLangUpdater"] = "Bahasa Antarmuka & Pembaruan Otomatis (GitHub + STORM GAMES WORLD)",

            ["SetLangLabel"] = "Bahasa aplikasi:",

            ["SetAutoCheckUpdatesChk"] = "Periksa pembaruan otomatis",

            ["SetBtnCheckUpdatesNow"] = "Periksa pembaruan sekarang",

            ["SetSecAboutOpenSource"] = "Tentang dan kredit",

            ["SetAboutMplDescFmt"] = "STORM N64 {0} - Perangkat lunak sumber terbuka 100% gratis (MPL-2.0): tanpa iklan, langganan berbayar, atau telemetri.",

            ["SetGithubSourceBtn"] = "Kode Sumber di GitHub",

            ["AboutCreditsBody"] = "Core emulasi & plugin: Mupen64Plus (GPL-2.0), GLideN64 (GPL-2.0), ParaLLEl-RDP (MIT), Angrylion RDP Plus (Unlicense), CXD4 LLE RSP (CC0).\nGrafik & teknologi: Duimon-Mega-Bezel (GPL-3.0), rcheevos 12.5.0 (RetroAchievements.org, MIT), AMD FidelityFX FSR (MIT), Avalonia UI (MIT), SkiaSharp (MIT), Libretro Thumbnails.",

            ["ShaderGalleryTitle"] = "Galeri Shader & Filter",

            ["ShaderCatAll"] = "Semua",

            ["ShaderCatBuiltin"] = "Bawaan",

            ["ShaderCatFeatured"] = "Unggulan",

            ["ShaderCatHandheld"] = "Matriks (LCD)",

            ["ShaderCatCrt"] = "Tabung CRT",

            ["ShaderCatPixel"] = "Seni Piksel",

            ["ShaderCatUpscale"] = "Peningkatan",

            ["ShaderCatAnalog"] = "Analog",

            ["ShaderCatCustom"] = "Kustom",

            ["ShaderPreviewOriginal"] = "Asli",

            ["ShaderPreviewAfter"] = "Pratinjau",

            ["ShaderPreviewSplit"] = "Bagi",

            ["ShaderPreviewModeAfter"] = "Sesudah",

            ["ShaderPreviewModeBefore"] = "Sebelum",

            ["ShaderSearchHint"] = "Cari shader...",

            ["ShaderGalleryEmpty"] = "Tidak ada shader cocok",

            ["BtnApply"] = "Terapkan",

            ["UpdateModalMoveToBackground"] = "Pindah ke latar belakang",

            ["StatsExportJson"] = "Ekspor JSON",

            ["StatsExportCsv"] = "Ekspor CSV",

            ["StatsExportedFmt"] = "Statistik diekspor: {0}",

            ["AboutCreditsTitle"] = "Kredit & Atribusi Sumber Terbuka",

            ["AudMuteFfLabel"] = "Bisukan saat dipercepat",

            ["CheatValidationEmpty"] = "Masukkan nama cheat dan kode cheat.",

            ["CmdCycleThemeSub"] = "Beralih ke tema berikutnya dari 9 TEMA STORM",

            ["CmdCycleThemeTitle"] = "Ganti tema",

            ["CommonDisabled"] = "Nonaktif",

            ["CommonEnabled"] = "Aktif",

            ["DropImportSubAll"] = "Mendukung .z64, .n64, .v64, .ndd, .d64, .wad, .cmd, .zip, .7z, dan folder",

            ["HudAudioMuted"] = "Audio dibisukan",

            ["HudAudioUnmuted"] = "Audio dinyalakan",

            ["HudExitFullscreenBanner"] = "Keluar Layar Penuh (F11)",

            ["HudFpsOverlayOff"] = "Overlay FPS disembunyikan",

            ["HudFpsOverlayOn"] = "Overlay FPS aktif",

            ["HudShakeBtn"] = "Goyang",

            ["HudSlotSelectedFmt"] = "Slot simpanan {0} dipilih",

            ["HudVolumeFmt"] = "Volume: {0}%",

            ["KeyPowerLabel"] = "Tombol Daya",

            ["SetSkinEnable3d"] = "Tampilkan cangkang konsol 3D (mati secara default)",

            ["StudioShowTurboChk"] = "Tampilkan tombol Turbo di layar (TA / TB)",

            ["KeyTurboALabel"] = "Turbo A (tembak otomatis)",

            ["KeyTurboBLabel"] = "Turbo B (tembak otomatis)",

            ["SetTurboRateLabel"] = "Kecepatan tembak turbo:",
            ["SetAnalogDeadzoneLabel"] = "Zona mati stik analog:",

            ["SetXinputXyTurbo"] = "Gunakan tombol gamepad X / Y sebagai Turbo A / Turbo B",

            ["SetRightStickSection"] = "Pemetaan Stik Analog Kanan",

            ["SetRsLeft"] = "Stik Kanan Kiri:",

            ["SetRsRight"] = "Stik Kanan Kanan:",

            ["SetRsUp"] = "Stik Kanan Atas:",

            ["SetRsDown"] = "Stik Kanan Bawah:",

            ["RsActNone"] = "Nonaktif",

            ["BezelSectionTitle"] = "Bezel Layar & Seni Samping (Otomatis)",

            ["BezelThemeLabel"] = "Gaya bingkai:",

            ["StudioPickBezelFmt"] = "Bezel {0} (seni samping lanskap / spanduk potret)",

            ["BezelImportPngBtn"] = "Impor Bezel PNG...",

            ["BezelDimmingSlider"] = "Kecerahan bezel:",

            ["BezelStyleNone"] = "Tidak ada",

            ["BezelStyleHardwareArt"] = "Seni Perangkat Keras",

            ["BezelStyleCartridge"] = "Seni Kartrid",

            ["BezelStyleSuperBorder"] = "Bingkai Studio",

            ["BezelStyleCyberArcade"] = "Cyber Arcade",

            ["BezelStyleMuseumDark"] = "Gelap Museum",

            ["BezelStyleRetroMagazine"] = "Retro 90s",

            ["BezelStyleCustom"] = "Bezel PNG Kustom",

            ["StudioImportShaderBtn"] = "Impor Shader (.glsl / .glslp / .slang / .slangp / .zip)...",

            ["MenuCommandPalette"] = "Palet Perintah (Ctrl+K)",

            ["MenuTools"] = "Alat",

            ["RomDetailsRaAccountRow"] = "Akun:",

            ["RomDetailsRaLoadBtn"] = "Muat Pencapaian",

            ["RomDetailsRaModeRow"] = "Mode:",

            ["RomDetailsRaNoSessionHint"] = "Klik \"Muat Pencapaian\" untuk melihat daftar pencapaian dan progres untuk game ini.",

            ["RomDetailsRaOpenHubBtn"] = "Buka Hub Pencapaian",

            ["RomDetailsRaRichPresenceRow"] = "Rich Presence:",

            ["RomDetailsRaSummaryFmt"] = "{0}/{1} pencapaian ({2}/{3} poin)",

            ["RomDetailsTabAchievements"] = "Pencapaian",

            ["SetCloseToTrayChk"] = "Perkecil ke baki sistem saat menutup jendela",

            ["SetResetKeysDefaultBtn"] = "Reset Tombol ke Default",

            ["SetShowFpsOverlayChk"] = "Tampilkan overlay FPS dan waktu bingkai (F3)",

            ["StatusAudioMuted"] = "Audio dibisukan",

            ["StatusGpuAuto"] = "GPU: Otomatis",

            ["StatusGpuDeviceLabel"] = "Perangkat grafis",

            ["ThemeSubCyberpunk"] = "Neon Kota Malam: Kuning & Merah Muda",

            ["ThemeSubDark"] = "Batu Siber & Sian",

            ["ThemeSubDay"] = "Terang Kontras Tinggi & Biru Samudra",

            ["ThemeSubElemental"] = "Zamrud Matriks & Siber Hutan",

            ["ThemeSubFantasy"] = "Emas Kerajaan & Biru Tengah Malam",

            ["ThemeSubMidnight"] = "Ametis Gelap & Ungu Neon",

            ["ThemeSubNight"] = "OLED Hitam Murni & Sian Elektrik",

            ["ThemeSubStorm"] = "Aurora Plasma & Magenta Elektrik",

            ["ThemeSubWh40k"] = "Emas Gotik Imperial & Titanium Gelap",

            ["UpdateSourceAsk"] = "Tanya setiap kali",

            ["ViewToggleLabel"] = "Tampilan",

            ["NavNetplay"] = "Periferal",

            ["TitleLinkIdle"] = "Link / LAN",

            ["NetplayRoomsHeader"] = "RUANG LAN DITEMUKAN",

            ["SetUpdateMirrorStatusFmt"] = "Versi saat ini: {0}. Mirror: GitHub Releases API + STORM GAMES WORLD",

            ["RaMetricSoftcore"] = "MODE BIASA",

            ["RaMetricHardcore2x"] = "Hardcore (2x poin)",

            ["MpTabSubtitle"] = "4P Controllers, Rumble Pak, Disk 64DD, dan Koin Arkade",

            ["SetScale2xLong"] = "2x asli (640x480)",

            ["SetScale3xLong"] = "3x asli (960x720)",

            ["SetScale4xLong"] = "4x asli (1280x960)",

            ["RendererApiInfoFormat"] = "API Perangkat: Vulkan {0} (min 1.1) | OpenGL: {1} (min 3.0)",

            ["RendererOpenGlDesc"] = "Kompatibilitas maksimal dengan GPU lama dan driver lawas (min OpenGL 3.0)",

            ["RendererVulkanDesc"] = "Pipeline GPU cepat default dengan cadangan OpenGL otomatis (min Vulkan 1.0)",

            ["OptLiteDesc"] = "Beban RAM & CPU minimal: menonaktifkan shader berat, FSR 3, dan generasi frame di PC lama",

            ["OptBalancedDesc"] = "Keseimbangan optimal 60 FPS, buffer mundur (16 MB), dan tampilan LCD bersih",

            ["OptPerformanceDesc"] = "Respons maksimal dengan Run-Ahead 1-frame dan upscaling GPU penuh untuk PC modern",

            ["OptAccuracyDesc"] = "Interpolasi audio Hermite dan buffer mundur 24 MB untuk kesetiaan maksimal",

            ["StormCompilerModeBalancedDesc"] = "Eksekusi VR4300/RDP seimbang dengan frame pacing mulus tanpa artefak",

            ["StormCompilerModePerformanceDesc"] = "Pipeline RDP/RSP cepat untuk framerate maksimal di perangkat apa pun",

            ["StormCompilerModeMaximumDesc"] = "Pipeline penuh STORM COMPILER: FastMem + SIMD SSE2/NEON + optimasi dirty-row & idle",

            ["StormCompilerModeAuto"] = "Otomatis (Adaptif)",

            ["StormCompilerModeAutoDesc"] = "Memilih profil STORM COMPILER optimal secara otomatis untuk PC dan game ini",

            ["StormCompilerModeCompatibility"] = "Kompatibilitas (Aman)",

            ["StormCompilerModeCompatibilityDesc"] = "Eksekusi skalar aman tanpa melewatkan loop diam",

            ["StormCompilerModeUltra"] = "Ultra (STORM COMPILER Maks)",

            ["StormCompilerModeUltraDesc"] = "Pipeline maksimum STORM COMPILER: FastMem + SIMD SSE2 + optimasi XOR",

            ["FilterNearestDesc"] = "Kisi piksel mentah tajam tanpa interpolasi",

            ["FilterBilinearDesc"] = "Pemfilteran tekstur linear perangkat keras yang halus",

            ["FilterLcdGridDesc"] = "Matriks titik dan kisi piksel klasik",

            ["FilterRgbSubpixelDesc"] = "Tata letak triad subpiksel RGB autentik layar LCD berwarna",

            ["FilterXbrzLiteDesc"] = "Shader penghalus tepi diagonal ringan untuk pixel art",

            ["FilterCrtScanlinesDesc"] = "Efek garis pindai horizontal CRT retro dan pendar fosfor",

            ["FilterSharpBilinearDesc"] = "Penskalaan bilinear tajam berbasis integer dengan blur minimal",

            ["FilterFsr1Desc"] = "AMD FidelityFX Super Resolution 1 (EASU 12-tap + penajaman RCAS)",

            ["FilterFsr3Desc"] = "Akumulasi temporal AMD FSR 3 dengan clipping varians YCoCg dan RCAS",

            ["FsrQuality0Desc"] = "Antialiasing temporal resolusi asli 100% penuh tanpa downscale",

            ["FsrQuality1Desc"] = "Skala internal 80% (1.25x) - ketajaman tinggi yang disarankan",

            ["FsrQuality2Desc"] = "Skala internal 67% (1.50x) dengan ketajaman tinggi dan beban GPU seimbang",

            ["FsrQuality3Desc"] = "Skala internal 59% (1.70x) menyeimbangkan ketajaman dan frame pacing",

            ["FsrQuality4Desc"] = "Skala internal 50% (2.00x) untuk FPS lebih tinggi pada GPU menengah",

            ["FsrQuality5Desc"] = "Skala internal 33% (3.00x) untuk FPS maksimal pada perangkat ringan",

            ["Depth3dMode0Desc"] = "Keluaran gambar 2D standar tanpa paralaks kedalaman",

            ["Depth3dMode1Desc"] = "Pemisahan paralaks dinamis lapisan depan dan latar belakang",

            ["Depth3dMode2Desc"] = "Pemisahan 3D stereoskopik merah/sian untuk kacamata 3D klasik",

            ["Depth3dMode3Desc"] = "Pasangan stereo berdampingan setengah untuk headset XR/VR dan kacamata AR",

            ["SetAspectKeepDesc"] = "Mempertahankan rasio aspek asli konsol tanpa distorsi",

            ["SetAspectIntDesc"] = "Penskalaan piksel integer ketat (1x, 2x, 3x...) tanpa kedip dan sangat tajam",

            ["SetAspectStretchDesc"] = "Merentangkan gambar game untuk memenuhi seluruh viewport tampilan",

            ["FilterRusTranslations"] = "Terjemahan",

            ["AboutDiagnosticsCopyBtn"] = "Salin Diagnostik GPU & Sistem",

            ["AboutDiagnosticsCopied"] = "Diagnostik disalin ke papan klip",

            ["SetShowTouchTitle"] = "Kontrol sentuh di layar",

            ["SetHideTouchGamepadTitle"] = "Sembunyikan kontrol sentuh saat gamepad terhubung",

            ["SetFfModeLabel"] = "Mode percepat",

            ["FfModeToggle"] = "Alihkan (Tekan sekali hidup/mati)",

            ["FfModeHold"] = "Tahan (Percepat saat ditekan)",

            ["KeyOpenMenu"] = "Buka Menu Jeda",

            ["KeyHoldFastForward"] = "Percepat (Tahan)",

            ["KeyToggleTouch"] = "Alihkan Kontrol Sentuh",

            ["KeyLockScreenView"] = "Alihkan Kunci Tampilan Layar",

            ["SetScreenViewLock"] = "Kunci Tampilan Layar",

            ["StatsTabOverview"] = "Ringkasan",

            ["StatsTabAnalytics"] = "Analitik",

            ["StatsTabByGame"] = "Menurut Game",

            ["StatsSummaryFmt"] = "Game: {0} | Dimainkan: {1} | Favorit: {2} | Total Waktu: {3}j {4}m",

            ["StatsPlatformRowFmt"] = "{0}: {1} game ({2} mnt)",

            ["NavStats"] = "Statistik",

            ["FilterRecentPlayed"] = "Baru Dimainkan",

            ["FilterUnplayed"] = "Belum Dimainkan",

            ["FilterHasSaves"] = "Ada Simpanan",

            ["UpdateHideBackground"] = "Sembunyikan ke latar belakang",

            ["StatsExportDoneFmt"] = "Statistik diekspor: {0}",

            ["StatsTotalGames"] = "Total Game",

            ["StatsTotalTime"] = "Terakhir Dimainkan",

            ["StatsTotalLaunches"] = "Peluncuran",

            ["StatsFavorites"] = "Favorit",

            ["StatsMostPlayed"] = "Paling Sering Dimainkan",

            ["ShaderPreviewBefore"] = "SEBELUM",

            ["ShaderApplyBtn"] = "Terapkan Shader",

            ["SetBiosFds"] = "BIOS Nintendo 64DD (IPL.n64):",

            ["SetNesPalLabel"] = "Profil Warna Nintendo 64:",

            ["SetNesRegionLabel"] = "Wilayah & Timing N64:",

            ["RegionAuto"] = "Otomatis",

            ["SetRemoveSpriteLimit"] = "Hapus batas 8 sprite per baris (kurangi kedipan)",

            ["SetOverscanCrop"] = "Potong tepi Overscan",

            ["SetShowTranslateBtnChk"] = "Tampilkan tombol Terjemah Layar (tersembunyi secara bawaan)",

            ["HudFdsFlipBtn"] = "Balik Disk",

            ["HudFdsFlipDone"] = "Sisi disk 64DD diganti",

            ["HudFdsEjectBtn"] = "Keluarkan / Sisipkan",

            ["HudFdsEjectDone"] = "Status sisip disk 64DD diganti",

            ["HudInsertCoinBtn"] = "Masukkan Koin",

            ["HudInsertCoinDone"] = "Koin dimasukkan",

            ["HudTranslateBtn"] = "Terjemah",

            ["HudTranslateReady"] = "Terjemahan layar siap",

            ["KeyMicLabel"] = "Mikrofon (VRU)",

            ["MpFourScoreLabel"] = "Four Score (4 Pemain):",

            ["MpFourScoreAuto"] = "Otomatis",

            ["MpFourScoreOn"] = "Aktif (4 Pemain)",

            ["MpFourScoreOff"] = "Nonaktif (2 Pemain)",

            ["MpZapperLabel"] = "Rumble Pak:",

            ["MpZapperAuto"] = "Otomatis",

            ["MpZapperPort2"] = "Rumble Pak Port 2",

            ["MpZapperOff"] = "Nonaktif",

            ["MpFdsAutoInsert"] = "Sisipkan otomatis 64DD Sisi A saat boot",

            ["MpStatusStandard"] = "Kontroler Standar (2 Pemain)",

            ["MpStatusFourScore"] = "Four Score Aktif (4 Pemain)",

            ["MpStatusZapper"] = "Rumble Pak Aktif (Port 2)",

            ["SetSkinNesLabel"] = "Skin 3D N64:",

            ["SetSkinFamicomLabel"] = "Skin 3D Nintendo 64DD:",

            ["SetSkinFdsLabel"] = "Skin 3D Nintendo iQue Player:",

            ["SetSkinDendyLabel"] = "Skin 3D Seta Aleck 64:",

            ["SetSkinVsLabel"] = "Skin 3D Seta Aleck 64:",

            ["SetSkinPc10Label"] = "Skin 3D Seta Aleck 64:",

            ["SetSkinNmLabel"] = "Skin 3D N64:",

            ["StormCompilerModeLowLatency"] = "Latensi Rendah (Run-Ahead)",

            ["StormCompilerModeLowLatencyDesc"] = "Latensi input minimal dengan run-ahead dan sinkronisasi RDP cepat",

            ["Np4HubTitle"] = "Multipemain (4 Mode)",

            ["Np4ModeLocal"] = "Lokal",

            ["Np4ModeLan"] = "Jaringan LAN",

            ["Np4ModeInternet"] = "Relai Internet (SGW)",

            ["Np4ModeLocalNet"] = "Terowongan Link",

            ["Np4LocalDesc"] = "Main di satu perangkat dengan kontroler P1/P2+ dan perangkat lokal.",

            ["Np4LanDesc"] = "Buat atau gabung ruang di Wi-Fi / Ethernet lokal lewat UDP atau IP:Port.",

            ["Np4InternetDesc"] = "Buat atau gabung kode ruang melalui relay SGW.",

            ["Np4LocalNetDesc"] = "Terowongkan paket link lokal melalui Internet dengan kode ruang SGW.",

            ["Np4RoomCodeLabel"] = "Kode Ruang",

            ["Np4RoomNameLabel"] = "Nama Ruang",

            ["Np4PlayerNameLabel"] = "Nama Pemain",

            ["Np4HostIpLabel"] = "IP Host",

            ["Np4PortLabel"] = "Port jaringan",

            ["Np4BtnStartLocal"] = "Aktifkan Ko-op Lokal",

            ["Np4BtnHostLan"] = "Buat LAN",

            ["Np4BtnJoinLan"] = "Gabung IP",

            ["Np4BtnScanLan"] = "Pindai LAN",

            ["Np4BtnCreateRoom"] = "Buat Ruang",

            ["Np4BtnJoinRoom"] = "Gabung Kode",

            ["Np4BtnListRooms"] = "Segarkan Ruang",

            ["Np4BtnDisconnect"] = "Putuskan",

            ["Np4StatusIdle"] = "Tidak terhubung",

            ["Np4StatusActiveFmt"] = "Aktif: P{0} ({1}P, {2} ms)",

            ["Np4RoomsEmpty"] = "Tidak ada ruang aktif.",

            ["Np4LanRoomsHeader"] = "Ruang LAN Ditemukan",

            ["Np4SgwRoomsHeader"] = "Ruang Internet SGW",

            ["Np4RoomCreatedFmt"] = "Ruang dibuat: {0}",

            ["Np4RoomJoinedFmt"] = "Gabung ruang {0} (P{1})",

            ["Np4ErrorFmt"] = "Kesalahan relay: {0}",

            ["Np4PacketsFmt"] = "TX {0} / RX {1}",

            ["Np4LocalStarted"] = "Multipemain lokal aktif",

            ["SetSkinActiveLabel"] = "Skin 3D Konsol:",

            ["SetN64RegionLabel"] = "Wilayah Video N64:",

            ["SetN64RdpLabel"] = "Mode Grafis STORM CORE:",

            ["SetN64CpuLabel"] = "Mode Core CPU:",

            ["SetN64ExpPak"] = "Memori RDRAM (Expansion Pak):",

            ["SetN64RspLabel"] = "Plugin Audio RSP:",

            ["SetN64Ram4Mb"] = "4 MB (Standar)",

            ["SetN64Ram8Mb"] = "8 MB (Expansion Pak)",

            ["SetN64FbEmulation"] = "Emulasi Framebuffer",

            ["SetN64CopyColorLabel"] = "Salin Warna ke RDRAM:",

            ["SetN64CopyColorOff"] = "Mati",

            ["SetN64CopyColorSync"] = "Sinkron",

            ["SetN64CopyColorAsync"] = "Asinkron",

            ["SetN64HwLighting"] = "Pencahayaan Perangkat Keras (Hardware Lighting)",

            ["SetN64NativeResLabel"] = "Faktor Resolusi Asli (Native Res Factor):",

            ["SetN64NativeResOff"] = "Mati",

            ["SetN64CountPerOpLabel"] = "CountPerOp:",

            ["LeftHandedMode"] = "Mode Tangan Kiri",

            ["SetBios64ddIpl"] = "BIOS IPL 64DD (64DD_IPL.bin):",

            ["SetBiosAleck64"] = "BIOS Aleck 64 (aleck64.zip):",

            ["HudDdFlipBtn"] = "Balik Sisi 64DD",

            ["HudDdFlipDone"] = "Sisi disk 64DD dibalik",

            ["HudDdEjectBtn"] = "Keluarkan / Masukkan 64DD",

            ["HudDdEjectDone"] = "Disk 64DD diganti",

            ["SetDreamRegionLabel"] = "Wilayah Dreamcast:",

            ["SetDreamCable"] = "Mode Kabel Video:",

            ["SetDreamWidescreen"] = "Hack Layar Lebar 16:9",

            ["SetDreamPerPixel"] = "Pengurutan Alfa Per-Piksel",

            ["SetDreamVmuPip"] = "Tampilkan Overlay LCD VMU Langsung",

            ["SetBiosDcDir"] = "Folder BIOS Dreamcast:",

            ["SetBiosVmu"] = "BIOS VMU (vmu_bios.bin):",

            ["HudDiscNextBtn"] = "Ganti Disk Berikutnya",

            ["HudDiscNextDone"] = "Beralih ke disk berikutnya",

            ["SettingsWindowTitle"] = "Pengaturan",
            ["SettingsRestoreDefaultsBtn"] = "Kembalikan Default",
            ["ActionOk"] = "OKE",
            ["RestoreDefaultsConfirmMsg"] = "Pengaturan dikembalikan ke default",
            ["ViewModeGrid"] = "Kisi",
            ["ViewModeList"] = "Daftar",
            ["PlatformAllOption"] = "Semua Platform",
            ["SortByTitle"] = "Menurut Judul",
            ["SortByRecent"] = "Baru Dimainkan",
            ["SortByMostPlayed"] = "Paling Sering",
            ["SortBySize"] = "Menurut Ukuran",
            ["StatusBarCustomize"] = "Telemetri Bilah Status",
            ["StatusBarShowSpeed"] = "Kecepatan (%)",
            ["StatusBarShowFps"] = "Laju Frame (FPS)",
            ["StatusBarShowFrametime"] = "Waktu Frame (ms)",
            ["StatusBarShowRam"] = "Memori (MB)",
            ["StatusBarSpeedFmt"] = "{0:F0}%",
            ["StatusBarFpsFmt"] = "{0:F1} FPS",
            ["StatusBarFrametimeFmt"] = "{0:F1} ms",
            ["StatusBarRamFmt"] = "{0} MB",
            ["RendererVulkan"] = "Vulkan",
            ["RendererOpenGl"] = "OpenGL",
            ["RegionNtsc60"] = "NTSC (60 Hz)",
            ["RegionPal50"] = "PAL (50 Hz)",
            ["SetN64RdpPerf"] = "STORM CORE (Performa)",
            ["SetN64RdpAccurate"] = "STORM CORE (Akurat Siklus)",
            ["SetN64RdpVulkan"] = "STORM CORE (Vulkan Compute)",
            ["SetN64RspHle"] = "HLE (Cepat)",
            ["SetN64RspLle"] = "LLE (Akurat Siklus)",
            ["SetCpuDynarec"] = "STORM COMPILER",
            ["SetCpuCachedInterp"] = "Penerjemah Bercache",
            ["SetCpuPureInterp"] = "Penerjemah Murni",
            ["PakPortFmt"] = "Controller Pak (Port {0}):",
            ["PakNone"] = "Tidak Ada",
            ["PakMemPak"] = "Memory Pak",
            ["PakRumble"] = "Rumble Pak Port 2",
            ["PakTransfer"] = "Transfer Pak",
            ["SkinN64Charcoal"] = "N64 Abu-abu Arang",
            ["SkinN64FuntasticGrape"] = "Funtastic Ungu Anggur",
            ["SkinN64FuntasticIce"] = "Funtastic Biru Es",
            ["SkinN64FuntasticJungle"] = "Funtastic Hijau Hutan",
            ["SkinN64FuntasticFire"] = "Funtastic Oranye Api",
            ["SkinN64FuntasticWatermelon"] = "Funtastic Merah Semangka",
            ["SkinN64FuntasticSmoke"] = "Funtastic Hitam Asap",
            ["SkinN64PikachuBlue"] = "Pikachu N64 Biru",
            ["SkinN64StormAurora"] = "STORM AURORA N64",
            ["SkinN64StormStyle"] = "STORM STYLE N64",
            ["SkinN64DdCharcoal"] = "64DD Drive Arang",
            ["SkinN64DdRandnetBlue"] = "64DD Biru Randnet",
            ["SkinN64DdDevAmber"] = "64DD Amber Pengembang",
            ["SkinN64DdFzeroRed"] = "64DD F-Zero Merah Tua",
            ["SkinN64DdMarioArtist"] = "64DD Studio Mario Artist",
            ["SkinN64DdBrushedTitanium"] = "64DD Titanium Sikat",
            ["SkinN64DdGoldEdition"] = "64DD Emas Kejuaraan",
            ["SkinN64DdTransparentCrystal"] = "64DD Kristal Transparan",
            ["SkinN64DdStormAurora"] = "STORM AURORA 64DD",
            ["SkinN64DdStormStyle"] = "STORM STYLE 64DD",
            ["SkinIqueClassicSlate"] = "iQue Batu Sabak Klasik",
            ["SkinIqueGlacierWhite"] = "iQue Putih Gletser",
            ["SkinIqueJadeEmerald"] = "iQue Zamrud Giok",
            ["SkinIqueCrimsonDragon"] = "iQue Naga Merah Tua",
            ["SkinIqueCobaltBlue"] = "iQue Biru Kobalt",
            ["SkinIqueCarbonPro"] = "iQue Karbon Pro",
            ["SkinIqueGoldEdition"] = "iQue Edisi Emas",
            ["SkinIqueTransparentCrystal"] = "iQue Kristal Transparan",
            ["SkinIqueStormAurora"] = "STORM AURORA iQue",
            ["SkinIqueStormStyle"] = "STORM STYLE iQue",
            ["SkinAleck64ArcadeRed"] = "Aleck 64 Merah Arkade",
            ["SkinAleck64CyberNavy"] = "Aleck 64 Biru Dongker Siber",
            ["SkinAleck64NeoSteel"] = "Aleck 64 Baja Neo",
            ["SkinAleck64AmberCrt"] = "Aleck 64 CRT Amber",
            ["SkinAleck64EmeraldCab"] = "Aleck 64 Kabinet Zamrud",
            ["SkinAleck64MidnightBlack"] = "Aleck 64 Hitam Tengah Malam",
            ["SkinAleck64GoldEdition"] = "Aleck 64 Edisi Emas",
            ["SkinAleck64TransparentCrystal"] = "Aleck 64 Kabinet Kristal",
            ["SkinAleck64StormAurora"] = "STORM AURORA Aleck 64",
            ["SkinAleck64StormStyle"] = "STORM STYLE Aleck 64",
            ["BadgeCloud"] = "CLOUD",
            ["BtnDelete"] = "Hapus",
            ["ConfirmDeleteTitle"] = "Hapus game dari disk?",
            ["ConfirmDeleteMsgFmt"] = "File \"{1}\" ({0}) akan dihapus permanen dari disk. Data simpanan Anda tetap aman.",
            ["CtxDeleteGame"] = "Hapus Game...",
            ["CtxOpenFolder"] = "Buka Folder File",
            ["ErrDeleteCloudBlocked"] = "Game cloud dari STORM GAMES WORLD tidak dapat dihapus dari disk.",
            ["OptSgwDirectPlay"] = "Jalankan langsung game dari katalog STORM GAMES WORLD (tanpa unduh manual)",
            ["SgwStreamLaunchingTitle"] = "Memuat game dari STORM GAMES WORLD...",
            ["ToastGameDeletedFmt"] = "Game dihapus dari disk: {0}",
            ["RemovableDrivesLabel"] = "Drive lepas-pasang (USB / microSD):",
        },

    };

}

