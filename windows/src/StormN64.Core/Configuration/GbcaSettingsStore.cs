// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using StormN64.Core.Native;
using StormN64.Core.Paths;

namespace StormN64.Core.Configuration;

public enum N64ConsoleSkin
{
    None = 0,
    Charcoal = 1,
    FuntasticGrape = 2,
    FuntasticIce = 3,
    FuntasticJungle = 4,
    FuntasticFire = 5,
    FuntasticWatermelon = 6,
    FuntasticSmoke = 7,
    PikachuBlue = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum N64DdConsoleSkin
{
    None = 0,
    Charcoal = 1,
    RandnetBlue = 2,
    DevAmber = 3,
    FZeroRed = 4,
    MarioArtist = 5,
    BrushedTitanium = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum IqueConsoleSkin
{
    None = 0,
    ClassicSlate = 1,
    GlacierWhite = 2,
    JadeEmerald = 3,
    CrimsonDragon = 4,
    CobaltBlue = 5,
    CarbonPro = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum Aleck64ConsoleSkin
{
    None = 0,
    ArcadeRed = 1,
    CyberNavy = 2,
    NeoSteel = 3,
    AmberCrt = 4,
    EmeraldCab = 5,
    MidnightBlack = 6,
    GoldEdition = 7,
    TransparentCrystal = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum OverlayBezelStyle
{
    None = 0,
    MinimalFrame = 1,
    ClassicBezel = 2,
    GlassDeck = 3,
    RetroPlastic = 4,
    StormNeonDeck = 5,
    CyberGrid = 6,
    ArcadeMarquee = 7,
}

public enum SystemBezelTheme
{
    None = 0,
    HardwareArt = 1,
    ClassicCartridge = 2,
    SuperBorder = 3,
    CyberArcade = 4,
    MuseumDark = 5,
    RetroMagazine = 6,
    CustomPng = 7,
}

public enum OverlayButtonStyle
{
    N64Charcoal = 0, FuntasticGrape = 1, DdRandnet = 2, FuntasticIce = 3,
    IqueJade = 4, Aleck64Arcade = 5, StormNeon = 6, MatteDark = 7,
    CrystalGlass = 8, Cyberpunk = 9, Sakura = 10, CrimsonGold = 11,
    EmeraldMint = 12, MinimalBlack = 13, SmokedGlass = 14, StudioCyan = 15,
}

public enum GbcaScaleMode
{
    AspectFit = 0,
    IntegerPixelPerfect = 1,
    StretchFill = 2,
}

public sealed class ScreenRectSettings
{
    public bool UseCustom { get; set; } = false;
    public int ScreenPreset { get; set; } = 0;
    public bool HideSkinInFullscreen { get; set; } = true;
    public float CenterX { get; set; } = 0.50f;
    public float CenterY { get; set; } = 0.46f;
    public float WidthFraction { get; set; } = 0.84f;
    public float HeightFraction { get; set; } = 0.80f;
    public int RotationDeg { get; set; } = 0;
}

public sealed class SystemOverlayProfile
{
    public OverlayBezelStyle OverlayLayout { get; set; } = OverlayBezelStyle.GlassDeck;
    public OverlayButtonStyle ButtonStyle { get; set; } = OverlayButtonStyle.StormNeon;
    public StormVideoFilter LcdFilter { get; set; } = StormVideoFilter.CrtScanlines;
    public string RetroArchShaderPath { get; set; } = string.Empty;
    public float Opacity { get; set; } = 0.88f;
    public float Scale { get; set; } = 1.0f;
    public bool ShowControlsDeck { get; set; } = true;
    public bool ShowPlatformActions { get; set; } = true;
    public bool SeparateABButtons { get; set; } = false;
    public int AbSpacingPercent { get; set; } = 128;
    public bool ShowTurboButtons { get; set; } = true;
    public SystemBezelTheme BezelTheme { get; set; } = SystemBezelTheme.None;
    public string CustomBezelPath { get; set; } = string.Empty;
    public int BezelDimmingPercent { get; set; } = 100;
    public ScreenRectSettings ScreenRect { get; set; } = new();
}

public sealed class GbcaAppSettings
{
    // Appearance & Window
    public string Theme { get; set; } = "STORM MIDNIGHT";
    public string AccentName { get; set; } = "DefaultThemeAccent";
    public string TypographyName { get; set; } = "Inter";
    public string Language { get; set; } = "ru";
    public double UiScaleFactor { get; set; } = 0.0;
    public double WindowWidth { get; set; } = 1320;
    public double WindowHeight { get; set; } = 840;
    public bool WindowMaximized { get; set; } = false;
    public bool UiTactileAudioEnabled { get; set; } = true;
    public bool MinimizeToTrayOnClose { get; set; } = true;
    public bool AutoCheckUpdates { get; set; } = true;
    public string DefaultUpdateSource { get; set; } = "ask";
    [JsonIgnore]
    public int DefaultUpdateSourceSetting
    {
        get => string.Equals(DefaultUpdateSource, "github", StringComparison.OrdinalIgnoreCase)
            ? 2
            : (string.Equals(DefaultUpdateSource, "ask", StringComparison.OrdinalIgnoreCase) ? 0 : 1);
        set => DefaultUpdateSource = value switch
        {
            0 => "ask",
            2 => "github",
            _ => "storm",
        };
    }
    public bool AutoCheckGameUpdates { get; set; } = true;
    public string SkippedUpdateVersion { get; set; } = string.Empty;
    public bool Show3DBootSplash { get; set; } = false;
    public bool AutoFetchCovers { get; set; } = false;
    public bool ShowTranslateButton { get; set; } = false; // Hidden by default

    // Badges & Covers
    public bool ShowLibretroCovers { get; set; } = true;
    public bool ShowRaCovers { get; set; } = false;
    public bool ShowPlatformBadge { get; set; } = true;
    public bool ShowRegionBadge { get; set; } = true;
    public bool ShowHardwareBadges { get; set; } = true;
    public bool ShowRaBadge { get; set; } = true;
    public int UiBadgeDefaultsVersion { get; set; } = 0;

    // Hardware Optimization & 5-Profile STORM COMPILER
    public StormOptimizationProfile OptimizationProfile { get; set; } = StormOptimizationProfile.Balanced;
    public bool EnableStormCompiler { get; set; } = true;
    public int StormCompilerMode { get; set; } = (int)StormN64.Core.Native.StormCompilerMode.Auto; // 0..5

    // N64 / 64DD / iQue Player / Aleck 64 Hardware & Peripherals
    public StormN64Region RegionMode { get; set; } = StormN64Region.Auto;
    public StormN64RdpPlugin RdpPlugin { get; set; } = StormN64RdpPlugin.Auto;
    public StormN64CpuCore CpuCore { get; set; } = StormN64CpuCore.Auto;
    public bool EnableExpansionPak { get; set; } = true;
    public StormN64ControllerPak Pak1 { get; set; } = StormN64ControllerPak.Rumble;
    public StormN64ControllerPak Pak2 { get; set; } = StormN64ControllerPak.MemPak;
    public StormN64ControllerPak Pak3 { get; set; } = StormN64ControllerPak.MemPak;
    public StormN64ControllerPak Pak4 { get; set; } = StormN64ControllerPak.MemPak;
    public bool Widescreen169 { get; set; } = false;
    public bool ThreadedRenderer { get; set; } = false;
    public string Bios64ddIplPath { get; set; } = string.Empty;
    public string BiosAleck64Path { get; set; } = string.Empty;
    public string DdDiskPath { get; set; } = string.Empty;

    public int RunAheadFrames { get; set; } = 0;
    public bool RewindEnabled { get; set; } = true;
    public int RewindBufferMb { get; set; } = 16;
    public int RewindInterval { get; set; } = 1;
    public float FastForwardMultiplier { get; set; } = 3.0f;
    public bool ShowTouchControls { get; set; } = true;
    public bool HideTouchOnGamepad { get; set; } = true;
    public string FastForwardMode { get; set; } = "toggle";
    public bool ScreenViewLocked { get; set; } = false;

    // Video & Shaders
    public int GraphicsBackend { get; set; } = 1; // 0=OpenGL, 1=Vulkan
    public StormColorCorrectionMode ColorCorrectionMode { get; set; } = StormColorCorrectionMode.Disabled;
    public StormVideoFilter VideoFilter { get; set; } = StormVideoFilter.CrtScanlines;
    public int FsrSharpness { get; set; } = 65;
    public int FsrQualityMode { get; set; } = 1;
    public bool FrameGeneration { get; set; } = false;
    public int Depth3dMode { get; set; } = 0;
    public int Depth3dStrength { get; set; } = 50;
    public GbcaScaleMode ScaleMode { get; set; } = GbcaScaleMode.AspectFit;
    public int ResolutionScale { get; set; } = 1;
    public StormUpscaleMode UpscaleMode { get; set; } = StormUpscaleMode.None;
    public int CpuOverclockPct { get; set; } = 100;
    public int FrameSkip { get; set; } = 0;
    public bool ShowFpsOverlay { get; set; } = false;

    // Audio & 6-Channel Mixer
    public StormAudioHighpassMode AudioHighpassMode { get; set; } = StormAudioHighpassMode.Accurate;
    public StormAudioInterpMode AudioInterpMode { get; set; } = StormAudioInterpMode.Hermite;
    public float MasterVolume { get; set; } = 1.0f;
    public float[] ChannelVolumes { get; set; } = [1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f];
    public bool DynamicRateControl { get; set; } = true;
    public float DrcMaxSkew { get; set; } = 0.005f;
    public bool AudioMuted { get; set; } = false;
    public bool MuteAudioOnFastForward { get; set; } = false;

    // Independent Per-System 3D Console Skins (OFF by default; 10 per platform = 70 total)
    public bool ConsoleSkinEnabled { get; set; } = false;
    public N64ConsoleSkin N64ConsoleSkin { get; set; } = N64ConsoleSkin.Charcoal;
    public N64DdConsoleSkin N64DdConsoleSkin { get; set; } = N64DdConsoleSkin.Charcoal;
    public IqueConsoleSkin IqueConsoleSkin { get; set; } = IqueConsoleSkin.ClassicSlate;
    public Aleck64ConsoleSkin Aleck64ConsoleSkin { get; set; } = Aleck64ConsoleSkin.ArcadeRed;
    public bool SkinNightDimming { get; set; } = false;

    public SystemOverlayProfile N64OverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.ClassicBezel,
        ButtonStyle = OverlayButtonStyle.N64Charcoal,
        LcdFilter = StormVideoFilter.Nearest,
    };
    public SystemOverlayProfile N64DdOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.RetroPlastic,
        ButtonStyle = OverlayButtonStyle.DdRandnet,
        LcdFilter = StormVideoFilter.Nearest,
    };
    public SystemOverlayProfile IqueOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.GlassDeck,
        ButtonStyle = OverlayButtonStyle.IqueJade,
        LcdFilter = StormVideoFilter.Nearest,
    };
    public SystemOverlayProfile Aleck64OverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.ArcadeMarquee,
        ButtonStyle = OverlayButtonStyle.Aleck64Arcade,
        LcdFilter = StormVideoFilter.Nearest,
    };
    // Peripherals, Turbo & Right Stick
    public int TurboRateHz { get; set; } = 15;
    public bool XInputXYAsTurbo { get; set; } = true;
    public string RightStickLeftAction { get; set; } = "CLeft";
    public string RightStickRightAction { get; set; } = "CRight";
    public string RightStickUpAction { get; set; } = "CUp";
    public string RightStickDownAction { get; set; } = "CDown";

    public Dictionary<string, string> KeyBindings { get; set; } = new()
    {
        ["Up"] = "Up",
        ["Down"] = "Down",
        ["Left"] = "Left",
        ["Right"] = "Right",
        ["A"] = "X",
        ["B"] = "Z",
        ["TurboA"] = "V",
        ["TurboB"] = "B",
        ["Start"] = "Return",
        ["Z"] = "ShiftLeft",
        ["L"] = "A",
        ["R"] = "S",
        ["CUp"] = "I",
        ["CDown"] = "K",
        ["CLeft"] = "J",
        ["CRight"] = "L",
        ["DdFlip"] = "Q",
        ["DdEject"] = "E",
        ["AleckCoin"] = "C",
        ["Power"] = "Enter",
        ["FastForward"] = "Space",
        ["HoldFastForward"] = "Tab",
        ["OpenMenu"] = "F1",
        ["ToggleTouchControls"] = "F2",
        ["LockScreenView"] = "F3",
        ["Rewind"] = "R",
        ["QuickSave"] = "F5",
        ["QuickLoad"] = "F8",
    };

    // RetroAchievements
    public string RetroAchievementsUsername { get; set; } = string.Empty;
    public string RetroAchievementsToken { get; set; } = string.Empty;
    public bool RetroAchievementsHardcoreMode { get; set; } = false;
    public bool RetroAchievementsEnabled { get; set; } = true;
    public bool RetroAchievementsRichPresence { get; set; } = true;
    public bool RetroAchievementsEncoreMode { get; set; } = false;
    public bool RetroAchievementsUnofficial { get; set; } = false;
    public bool RetroAchievementsNotifications { get; set; } = true;
    public bool RetroAchievementsLeaderboards { get; set; } = true;
    public bool RetroAchievementsShowLeaderboardPopups { get; set; } = true;
    public bool RetroAchievementsProgressIndicators { get; set; } = true;
    public bool RetroAchievementsChallengeIndicators { get; set; } = true;
    public int RetroAchievementsPoints { get; set; } = 0;
    public int RetroAchievementsSoftcorePoints { get; set; } = 0;
    public int RetroAchievementsRank { get; set; } = 0;

    // Library
    public List<string> RomDirectories { get; set; } = [];
    public List<string> FavoriteRoms { get; set; } = [];
    public List<string> RecentRoms { get; set; } = [];

    public SystemOverlayProfile GetOverlayProfileForPlatform(StormPlatform platform) => platform switch
    {
        StormPlatform.N64DD => N64DdOverlayProfile,
        StormPlatform.Ique => IqueOverlayProfile,
        StormPlatform.Aleck64 => Aleck64OverlayProfile,
        _ => N64OverlayProfile,
    };

    public string GetActiveSkinName(StormPlatform platform) => platform switch
    {
        StormPlatform.N64DD => N64DdConsoleSkin.ToString(),
        StormPlatform.Ique => IqueConsoleSkin.ToString(),
        StormPlatform.Aleck64 => Aleck64ConsoleSkin.ToString(),
        _ => N64ConsoleSkin.ToString(),
    };
}

public sealed class GbcaRomRecord
{
    public string FilePath { get; set; } = string.Empty;
    public string FileName { get; set; } = string.Empty;
    public StormPlatform Platform { get; set; } = StormPlatform.N64;
    public string Title { get; set; } = string.Empty;
    public string GameCode { get; set; } = string.Empty;
    public string Maker { get; set; } = string.Empty;
    public string Region { get; set; } = "WW";
    public uint Crc32 { get; set; }
    public string Md5 { get; set; } = string.Empty;
    public uint RomSize { get; set; }
    public StormHwFlags HardwareFlags { get; set; } = StormHwFlags.None;
    public int CicChip { get; set; }
    public int SaveType { get; set; }
    public int RomFormat { get; set; }
    public string ActiveCoreHint { get; set; } = string.Empty;
    public string RaHash { get; set; } = string.Empty;
    public int RaGameId { get; set; }
    public string? CoverLocalPath { get; set; }
    public bool IsFavorite { get; set; }
    public int PlayCount { get; set; }
    public long PlayTimeSeconds { get; set; }
    public DateTime? LastPlayedUtc { get; set; }

    [JsonIgnore]
    public string Crc32Hex => $"{Crc32:X8}";

    [JsonIgnore]
    public string PlatformShortName => Platform.GetDisplayName();

    [JsonIgnore]
    public string RegionBadgeCode => (Region ?? string.Empty).Trim().ToUpperInvariant() switch
    {
        "USA" or "US" or "U" => "USA",
        "EUROPE" or "EUR" or "EU" or "E" => "EUR",
        "JAPAN" or "JPN" or "JP" or "J" => "JPN",
        "RUSSIA" or "RUS" or "RU" or "R" => "RUS",
        "KOREA" or "KOR" or "KR" => "KOR",
        "CHINA" or "CHN" or "CN" => "CHN",
        "GERMANY" or "GER" or "DE" => "GER",
        "FRANCE" or "FRA" or "FR" => "FRA",
        "ITALY" or "ITA" or "IT" => "ITA",
        "SPAIN" or "SPA" or "ES" => "SPA",
        "AUSTRALIA" or "AUS" or "AU" => "AUS",
        "TAIWAN" or "TWN" or "TW" => "TWN",
        _ => "WW",
    };

    private static readonly Regex s_yearTagRegex = new(@"\s*[\(\[]\s*(?:19|20)\d{2}\b.*", RegexOptions.Compiled);
    private static readonly Regex s_metaTagRegex = new(@"\s*[\(\[].*", RegexOptions.Compiled);

    public string GetDisplayTitle()
    {
        string? arcadeTitle = ArcadeTitleResolver.ResolveOrNull(FileName);
        if (!string.IsNullOrWhiteSpace(arcadeTitle)) return arcadeTitle;
        string fileTitle = Path.GetFileNameWithoutExtension(FileName);
        if (!string.IsNullOrWhiteSpace(fileTitle)) return fileTitle;
        return !string.IsNullOrWhiteSpace(Title) ? Title : GameCode;
    }

    public string GetCleanTitleBeforeYear()
    {
        string raw = GetDisplayTitle();
        if (string.IsNullOrWhiteSpace(raw)) return raw;
        string cleaned = s_yearTagRegex.IsMatch(raw)
            ? s_yearTagRegex.Replace(raw, string.Empty)
            : s_metaTagRegex.Replace(raw, string.Empty);
        cleaned = cleaned.Trim().TrimEnd('-', '_').Trim();
        return string.IsNullOrWhiteSpace(cleaned) ? raw : cleaned;
    }
}

public sealed class GbcaCheatEntry
{
    public string Name { get; set; } = string.Empty;
    public string Code { get; set; } = string.Empty;
    public bool Enabled { get; set; } = true;
}

public sealed class RetroAchievementsQueueItem
{
    public string ItemType { get; set; } = "achievement";
    public int AchievementId { get; set; }
    public int LeaderboardId { get; set; }
    public int Score { get; set; }
    public bool Hardcore { get; set; }
    public string GameHash { get; set; } = string.Empty;
    public string Username { get; set; } = string.Empty;
    public DateTime TimestampUtc { get; set; } = DateTime.UtcNow;
}

[JsonSourceGenerationOptions(WriteIndented = true)]
[JsonSerializable(typeof(GbcaAppSettings))]
[JsonSerializable(typeof(SystemOverlayProfile))]
[JsonSerializable(typeof(ScreenRectSettings))]
[JsonSerializable(typeof(N64ConsoleSkin))]
[JsonSerializable(typeof(N64DdConsoleSkin))]
[JsonSerializable(typeof(IqueConsoleSkin))]
[JsonSerializable(typeof(Aleck64ConsoleSkin))]
[JsonSerializable(typeof(OverlayButtonStyle))]
[JsonSerializable(typeof(List<GbcaRomRecord>))]
[JsonSerializable(typeof(List<GbcaCheatEntry>))]
[JsonSerializable(typeof(List<RetroAchievementsQueueItem>))]
internal partial class GbcaJsonContext : JsonSerializerContext
{
}

public static class GbcaSettingsStore
{
    public static GbcaAppSettings Load()
    {
        StormN64Paths.EnsureDirectories();
        string path = StormN64Paths.SettingsFilePath;
        if (File.Exists(path))
        {
            try
            {
                string json = File.ReadAllText(path);
                var loaded = JsonSerializer.Deserialize(json, GbcaJsonContext.Default.GbcaAppSettings);
                if (loaded != null)
                {
                    Normalize(loaded);
                    MigrateBadgeDefaultsIfNeeded(loaded);
                    return loaded;
                }
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine($"[GbcaSettingsStore] Notice: Failed reading settings.json: {ex.Message}");
            }
        }

        var fresh = new GbcaAppSettings();
        Normalize(fresh);
        MigrateBadgeDefaultsIfNeeded(fresh);
        return fresh;
    }

    private static void MigrateBadgeDefaultsIfNeeded(GbcaAppSettings settings)
    {
        if (settings.UiBadgeDefaultsVersion < 1)
        {
            settings.ShowPlatformBadge = true;
            settings.ShowRegionBadge = true;
            settings.ShowHardwareBadges = true;
            settings.ShowRaBadge = true;
            settings.UiBadgeDefaultsVersion = 1;
            Save(settings);
        }
    }

    public static void Save(GbcaAppSettings settings)
    {
        try
        {
            Normalize(settings);
            StormN64Paths.EnsureDirectories();
            string json = JsonSerializer.Serialize(settings, GbcaJsonContext.Default.GbcaAppSettings);
            File.WriteAllText(StormN64Paths.SettingsFilePath, json);
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[GbcaSettingsStore] Warning: Failed saving settings.json: {ex.Message}");
        }
    }

    private static void Normalize(GbcaAppSettings s)
    {
        s.ThreadedRenderer = false;
        string biosBase = Path.Combine(AppContext.BaseDirectory, "assets", "bios");
        string ddDefault = Path.Combine(biosBase, "64DD_IPL.bin");
        if (string.IsNullOrWhiteSpace(s.Bios64ddIplPath) && File.Exists(ddDefault)) s.Bios64ddIplPath = ddDefault;
        string mupenIpl = Path.Combine(biosBase, "Mupen64plus", "IPL.n64");
        if (!File.Exists(mupenIpl) && File.Exists(ddDefault))
        {
            try
            {
                Directory.CreateDirectory(Path.GetDirectoryName(mupenIpl)!);
                File.Copy(ddDefault, mupenIpl, overwrite: false);
            }
            catch { }
        }
        string aleckDefault = Path.Combine(biosBase, "aleck64.zip");
        if (string.IsNullOrWhiteSpace(s.BiosAleck64Path) && File.Exists(aleckDefault)) s.BiosAleck64Path = aleckDefault;
        if (File.Exists(aleckDefault))
        {
            try
            {
                using var archive = System.IO.Compression.ZipFile.OpenRead(aleckDefault);
                foreach (var entry in archive.Entries)
                {
                    if (string.IsNullOrEmpty(entry.Name)) continue;
                    string dst = Path.Combine(biosBase, Path.GetFileName(entry.Name));
                    if (!File.Exists(dst))
                    {
                        using var src = entry.Open();
                        using var fs = File.Create(dst);
                        src.CopyTo(fs);
                    }
                }
            }
            catch { }
        }
        if (s.ChannelVolumes == null || s.ChannelVolumes.Length != 6)
        {
            s.ChannelVolumes = [1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f];
        }
                s.N64OverlayProfile ??= new SystemOverlayProfile();
        s.N64DdOverlayProfile ??= new SystemOverlayProfile();
        s.IqueOverlayProfile ??= new SystemOverlayProfile();
        s.Aleck64OverlayProfile ??= new SystemOverlayProfile();
        foreach (var plat in new[] { StormPlatform.N64, StormPlatform.N64DD, StormPlatform.Ique, StormPlatform.Aleck64 })
        {
            s.GetOverlayProfileForPlatform(plat).ScreenRect ??= new ScreenRectSettings();
        }
        s.GraphicsBackend = Math.Clamp(s.GraphicsBackend, 0, 1);
        s.ResolutionScale = Math.Clamp(s.ResolutionScale, 1, 8);
        s.FsrSharpness = Math.Clamp(s.FsrSharpness, 0, 100);
        s.FsrQualityMode = Math.Clamp(s.FsrQualityMode, 0, 3);
        s.Depth3dMode = Math.Clamp(s.Depth3dMode, 0, 3);
        s.Depth3dStrength = s.Depth3dStrength <= 37 ? 25 : s.Depth3dStrength <= 62 ? 50 : s.Depth3dStrength <= 87 ? 75 : 100;
        s.CpuOverclockPct = Math.Clamp(s.CpuOverclockPct, 50, 400);
        s.FrameSkip = Math.Clamp(s.FrameSkip, 0, 4);
        s.StormCompilerMode = s.EnableStormCompiler ? Math.Clamp(s.StormCompilerMode, 0, 5) : (int)StormCompilerMode.Accuracy;
        s.KeyBindings ??= new Dictionary<string, string>();
        s.KeyBindings.TryAdd("L", "A");
        s.KeyBindings.TryAdd("R", "S");
        s.KeyBindings.TryAdd("Z", "ShiftLeft");
        s.KeyBindings.TryAdd("CUp", "I");
        s.KeyBindings.TryAdd("CDown", "K");
        s.KeyBindings.TryAdd("CLeft", "J");
        s.KeyBindings.TryAdd("CRight", "L");
        s.KeyBindings.TryAdd("AleckCoin", "C");
        s.KeyBindings.TryAdd("Power", "Enter");
        s.KeyBindings.TryAdd("TurboA", "V");
        s.KeyBindings.TryAdd("TurboB", "B");
        s.TurboRateHz = Math.Clamp(s.TurboRateHz, 5, 30);
        if (string.IsNullOrWhiteSpace(s.RightStickLeftAction)) s.RightStickLeftAction = "CLeft";
        if (string.IsNullOrWhiteSpace(s.RightStickRightAction)) s.RightStickRightAction = "CRight";
        if (string.IsNullOrWhiteSpace(s.RightStickUpAction)) s.RightStickUpAction = "CUp";
        if (string.IsNullOrWhiteSpace(s.RightStickDownAction)) s.RightStickDownAction = "CDown";
        s.RomDirectories ??= [];
        s.FavoriteRoms ??= [];
        s.RecentRoms ??= [];
        s.DefaultUpdateSource = string.Equals(s.DefaultUpdateSource, "github", StringComparison.OrdinalIgnoreCase)
            ? "github"
            : (string.Equals(s.DefaultUpdateSource, "ask", StringComparison.OrdinalIgnoreCase) ? "ask" : "storm");
    }
}
