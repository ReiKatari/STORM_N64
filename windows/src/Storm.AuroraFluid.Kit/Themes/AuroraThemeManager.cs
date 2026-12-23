// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System;
using System.Collections.Generic;
using Avalonia;
using Avalonia.Media;

namespace Storm.AuroraFluid.Kit.Themes;

/// <summary>
/// Universal dynamic theme manager for STORM applications.
/// Governs all 9 canonical themes, 13 accent overrides, and 10 typography presets with live resource propagation.
/// </summary>
public sealed class AuroraThemeManager
{
    private static readonly Lazy<AuroraThemeManager> s_lazyInstance = new(() => new AuroraThemeManager());
    public static AuroraThemeManager Instance => s_lazyInstance.Value;

    public const string ThemeMidnight = "MIDNIGHT";
    public const string ThemeNight = "NIGHT";
    public const string ThemeDark = "DARK";
    public const string ThemeDay = "DAY";
    public const string ThemeFantasy = "FANTASY";
    public const string ThemeCyberpunk = "CYBERPUNK";
    public const string ThemeWarhammer40K = "WARHAMMER 40K";
    public const string ThemeElemental = "ELEMENTAL";
    public const string ThemeMatrix = "MATRIX";
    public const string ThemeGothic = "GOTHIC";
    public const string ThemeFlagship = "FLAGSHIP";
    public const string ThemeStorm = "FLAGSHIP";

    private readonly Dictionary<string, AuroraThemeDefinition> _themes = new(StringComparer.OrdinalIgnoreCase);

    public AuroraThemeDefinition CurrentTheme { get; private set; } = null!;
    public AuroraAccentKind CurrentAccentOverride { get; private set; } = AuroraAccentKind.DefaultThemeAccent;
    public AuroraTypographyPreset CurrentTypography { get; private set; } = AuroraTypographyPreset.Inter;

    public event Action<AuroraThemeDefinition>? ThemeChanged;

    private AuroraThemeManager()
    {
        RegisterCanonicalThemes();
        CurrentTheme = _themes[ThemeMidnight];
    }

    private void RegisterCanonicalThemes()
    {
        _themes[ThemeMidnight] = new AuroraThemeDefinition(
            Id: ThemeMidnight,
            DisplayName: "STORM MIDNIGHT",
            BackgroundColor: Color.Parse("#0D0B18"),
            HeaderColor: Color.Parse("#130F24"),
            CardColor: Color.Parse("#1A1630"),
            BorderColor: Color.Parse("#2E2850"),
            DefaultAccentColor: Color.Parse("#8B5CF6"),
            DefaultAccentSecondaryColor: Color.Parse("#A78BFA"),
            TextPrimaryColor: Color.Parse("#FFFFFF"),
            TextSecondaryColor: Color.Parse("#94A3B8"),
            GlowColor: Color.Parse("#8B5CF6"),
            IsDark: true
        );

        _themes[ThemeDay] = new AuroraThemeDefinition(
            Id: ThemeDay,
            DisplayName: "STORM DAY",
            BackgroundColor: Color.Parse("#F8FAFC"),
            HeaderColor: Color.Parse("#FFFFFF"),
            CardColor: Color.Parse("#F1F5F9"),
            BorderColor: Color.Parse("#CBD5E1"),
            DefaultAccentColor: Color.Parse("#0284C7"),
            DefaultAccentSecondaryColor: Color.Parse("#0369A1"),
            TextPrimaryColor: Color.Parse("#0F172A"),
            TextSecondaryColor: Color.Parse("#475569"),
            GlowColor: Color.Parse("#0284C7"),
            IsDark: false
        );

        _themes[ThemeDark] = new AuroraThemeDefinition(
            Id: ThemeDark,
            DisplayName: "STORM DARK",
            BackgroundColor: Color.Parse("#111318"),
            HeaderColor: Color.Parse("#161A22"),
            CardColor: Color.Parse("#1D222E"),
            BorderColor: Color.Parse("#2C3446"),
            DefaultAccentColor: Color.Parse("#38BDF8"),
            DefaultAccentSecondaryColor: Color.Parse("#7DD3FC"),
            TextPrimaryColor: Color.Parse("#F0F6FC"),
            TextSecondaryColor: Color.Parse("#8B949E"),
            GlowColor: Color.Parse("#38BDF8"),
            IsDark: true
        );

        _themes[ThemeNight] = new AuroraThemeDefinition(
            Id: ThemeNight,
            DisplayName: "STORM NIGHT",
            BackgroundColor: Color.Parse("#080E1A"),
            HeaderColor: Color.Parse("#0F1A2E"),
            CardColor: Color.Parse("#172745"),
            BorderColor: Color.Parse("#243D6B"),
            DefaultAccentColor: Color.Parse("#3B82F6"),
            DefaultAccentSecondaryColor: Color.Parse("#60A5FA"),
            TextPrimaryColor: Color.Parse("#EFF6FF"),
            TextSecondaryColor: Color.Parse("#93C5FD"),
            GlowColor: Color.Parse("#3B82F6"),
            IsDark: true
        );

        _themes[ThemeFantasy] = new AuroraThemeDefinition(
            Id: ThemeFantasy,
            DisplayName: "STORM FANTASY",
            BackgroundColor: Color.Parse("#130A1F"),
            HeaderColor: Color.Parse("#1E1030"),
            CardColor: Color.Parse("#2D1847"),
            BorderColor: Color.Parse("#46256E"),
            DefaultAccentColor: Color.Parse("#A855F7"),
            DefaultAccentSecondaryColor: Color.Parse("#C084FC"),
            TextPrimaryColor: Color.Parse("#FAF5FF"),
            TextSecondaryColor: Color.Parse("#D8B4FE"),
            GlowColor: Color.Parse("#A855F7"),
            IsDark: true
        );

        _themes[ThemeCyberpunk] = new AuroraThemeDefinition(
            Id: ThemeCyberpunk,
            DisplayName: "STORM CYBERPUNK",
            BackgroundColor: Color.Parse("#0D081E"),
            HeaderColor: Color.Parse("#170F33"),
            CardColor: Color.Parse("#22164A"),
            BorderColor: Color.Parse("#3D2485"),
            DefaultAccentColor: Color.Parse("#00F0FF"),
            DefaultAccentSecondaryColor: Color.Parse("#38BDF8"),
            TextPrimaryColor: Color.Parse("#FDF2F8"),
            TextSecondaryColor: Color.Parse("#F472B6"),
            GlowColor: Color.Parse("#00F0FF"),
            IsDark: true
        );

        _themes[ThemeWarhammer40K] = new AuroraThemeDefinition(
            Id: ThemeWarhammer40K,
            DisplayName: "STORM WARHAMMER 40K",
            BackgroundColor: Color.Parse("#120808"),
            HeaderColor: Color.Parse("#1F0E0E"),
            CardColor: Color.Parse("#2E1515"),
            BorderColor: Color.Parse("#4D2121"),
            DefaultAccentColor: Color.Parse("#EF4444"),
            DefaultAccentSecondaryColor: Color.Parse("#F87171"),
            TextPrimaryColor: Color.Parse("#FEF2F2"),
            TextSecondaryColor: Color.Parse("#FCA5A5"),
            GlowColor: Color.Parse("#EF4444"),
            IsDark: true
        );

        _themes[ThemeElemental] = new AuroraThemeDefinition(
            Id: ThemeElemental,
            DisplayName: "STORM ELEMENTAL",
            BackgroundColor: Color.Parse("#0A131A"),
            HeaderColor: Color.Parse("#12202B"),
            CardColor: Color.Parse("#1B2F3E"),
            BorderColor: Color.Parse("#2A475E"),
            DefaultAccentColor: Color.Parse("#06B6D4"),
            DefaultAccentSecondaryColor: Color.Parse("#22D3EE"),
            TextPrimaryColor: Color.Parse("#ECFEFF"),
            TextSecondaryColor: Color.Parse("#67E8F9"),
            GlowColor: Color.Parse("#06B6D4"),
            IsDark: true
        );

        _themes[ThemeMatrix] = new AuroraThemeDefinition(
            Id: ThemeMatrix,
            DisplayName: "STORM MATRIX",
            BackgroundColor: Color.Parse("#061009"),
            HeaderColor: Color.Parse("#0C1F12"),
            CardColor: Color.Parse("#132E1B"),
            BorderColor: Color.Parse("#1E472A"),
            DefaultAccentColor: Color.Parse("#10B981"),
            DefaultAccentSecondaryColor: Color.Parse("#34D399"),
            TextPrimaryColor: Color.Parse("#ECFDF5"),
            TextSecondaryColor: Color.Parse("#6EE7B7"),
            GlowColor: Color.Parse("#10B981"),
            IsDark: true
        );

        _themes[ThemeGothic] = new AuroraThemeDefinition(
            Id: ThemeGothic,
            DisplayName: "STORM GOTHIC",
            BackgroundColor: Color.Parse("#0A0A0E"),
            HeaderColor: Color.Parse("#14141C"),
            CardColor: Color.Parse("#1E1E2A"),
            BorderColor: Color.Parse("#333347"),
            DefaultAccentColor: Color.Parse("#DC2626"),
            DefaultAccentSecondaryColor: Color.Parse("#EF4444"),
            TextPrimaryColor: Color.Parse("#F8FAFC"),
            TextSecondaryColor: Color.Parse("#94A3B8"),
            GlowColor: Color.Parse("#DC2626"),
            IsDark: true
        );

        _themes[ThemeFlagship] = new AuroraThemeDefinition(
            Id: ThemeFlagship,
            DisplayName: "STORM FLAGSHIP",
            BackgroundColor: Color.Parse("#0F1221"),
            HeaderColor: Color.Parse("#181D33"),
            CardColor: Color.Parse("#222947"),
            BorderColor: Color.Parse("#343E6B"),
            DefaultAccentColor: Color.Parse("#6366F1"),
            DefaultAccentSecondaryColor: Color.Parse("#818CF8"),
            TextPrimaryColor: Color.Parse("#EEF2FF"),
            TextSecondaryColor: Color.Parse("#A5B4FC"),
            GlowColor: Color.Parse("#6366F1"),
            IsDark: true
        );
    }

    public IReadOnlyCollection<AuroraThemeDefinition> GetAvailableThemes() => _themes.Values;

    public void ApplyTheme(string themeId, AuroraAccentKind? accentOverride = null, AuroraTypographyPreset? typography = null)
    {
        if (!string.IsNullOrWhiteSpace(themeId))
        {
            string normalized = themeId.Trim();
            if (normalized.StartsWith("STORM_", StringComparison.OrdinalIgnoreCase))
            {
                normalized = normalized[6..].Trim();
            }
            else if (normalized.StartsWith("STORM ", StringComparison.OrdinalIgnoreCase))
            {
                normalized = normalized[6..].Trim();
            }
            if (string.Equals(normalized, "AURORA", StringComparison.OrdinalIgnoreCase) ||
                string.Equals(normalized, "STORM", StringComparison.OrdinalIgnoreCase))
            {
                normalized = ThemeFlagship;
            }
            if (string.Equals(normalized, "WARHAMMER40K", StringComparison.OrdinalIgnoreCase))
            {
                normalized = ThemeWarhammer40K;
            }
            if (_themes.TryGetValue(normalized, out var foundTheme))
            {
                CurrentTheme = foundTheme;
            }
        }

        if (accentOverride.HasValue)
        {
            CurrentAccentOverride = accentOverride.Value;
        }

        if (typography.HasValue)
        {
            CurrentTypography = typography.Value;
        }

        UpdateApplicationResources();
        ThemeChanged?.Invoke(CurrentTheme);
    }

    public static Color ContrastTextForColor(Color bg)
    {
        double luma = 0.299 * bg.R + 0.587 * bg.G + 0.114 * bg.B;
        return luma > 165.0 ? Color.Parse("#0F172A") : Colors.White;
    }

    public static IBrush ContrastTextBrushForColor(Color bg)
        => new SolidColorBrush(ContrastTextForColor(bg));

    public static (Color Primary, Color Secondary) ResolveAccentColors(AuroraThemeDefinition theme, AuroraAccentKind overrideKind)
    {
        return overrideKind switch
        {
            AuroraAccentKind.Violet => (Color.Parse("#8B5CF6"), Color.Parse("#A78BFA")),
            AuroraAccentKind.Cyan => (Color.Parse("#06B6D4"), Color.Parse("#22D3EE")),
            AuroraAccentKind.ElectricBlue => (Color.Parse("#00F0FF"), Color.Parse("#38BDF8")),
            AuroraAccentKind.RoyalIndigo => (Color.Parse("#6366F1"), Color.Parse("#818CF8")),
            AuroraAccentKind.TealMint => (Color.Parse("#14B8A6"), Color.Parse("#2DD4BF")),
            AuroraAccentKind.EmeraldGreen => (Color.Parse("#10B981"), Color.Parse("#34D399")),
            AuroraAccentKind.NeonLime => (Color.Parse("#84CC16"), Color.Parse("#A3E635")),
            AuroraAccentKind.AmberGold => (Color.Parse("#F59E0B"), Color.Parse("#FBBF24")),
            AuroraAccentKind.SolarOrange => (Color.Parse("#F97316"), Color.Parse("#FB923C")),
            AuroraAccentKind.CrimsonRed => (Color.Parse("#EF4444"), Color.Parse("#F87171")),
            AuroraAccentKind.RosePink => (Color.Parse("#F43F5E"), Color.Parse("#FB7185")),
            AuroraAccentKind.MagentaFuchsia => (Color.Parse("#D946EF"), Color.Parse("#E879F9")),
            AuroraAccentKind.PlatinumSilver => (Color.Parse("#94A3B8"), Color.Parse("#CBD5E1")),
            _ => (theme.DefaultAccentColor, theme.DefaultAccentSecondaryColor)
        };
    }

    public static FontFamily ResolveFontFamily(AuroraTypographyPreset preset)
    {
        return preset switch
        {
            AuroraTypographyPreset.Inter => new FontFamily("Inter, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif"),
            AuroraTypographyPreset.PlusJakartaSans => new FontFamily("'Plus Jakarta Sans', Inter, 'Segoe UI', sans-serif"),
            AuroraTypographyPreset.GeistSans => new FontFamily("'Geist Sans', Inter, 'Segoe UI', sans-serif"),
            AuroraTypographyPreset.Manrope => new FontFamily("Manrope, Inter, 'Segoe UI', sans-serif"),
            AuroraTypographyPreset.Outfit => new FontFamily("Outfit, Inter, 'Segoe UI', sans-serif"),
            AuroraTypographyPreset.Montserrat => new FontFamily("Montserrat, Inter, 'Segoe UI', sans-serif"),
            AuroraTypographyPreset.Rubik => new FontFamily("Rubik, Inter, 'Segoe UI', sans-serif"),
            AuroraTypographyPreset.Orbitron => new FontFamily("Orbitron, Inter, 'Segoe UI', sans-serif"),
            AuroraTypographyPreset.JetBrainsMono => new FontFamily("'JetBrains Mono', 'Cascadia Code', Consolas, monospace"),
            AuroraTypographyPreset.CascadiaCode => new FontFamily("'Cascadia Code', 'JetBrains Mono', Consolas, monospace"),
            _ => new FontFamily("Inter, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif")
        };
    }

    public void UpdateApplicationResources()
    {
        var app = Application.Current;
        if (app == null) return;

        var res = app.Resources;
        var theme = CurrentTheme;
        var (accentPrimary, accentSecondary) = ResolveAccentColors(theme, CurrentAccentOverride);

        app.RequestedThemeVariant = theme.IsDark ? Avalonia.Styling.ThemeVariant.Dark : Avalonia.Styling.ThemeVariant.Light;

        res["StormBgBrush"] = theme.BackgroundBrush;
        res["StormHeaderBrush"] = theme.HeaderBrush;
        res["StormGlassBrush"] = theme.GlassBrush;
        res["StormCardBrush"] = theme.CardBrush;
        res["StormBorderBrush"] = theme.BorderBrush;

        res["StormAccentBrush"] = new SolidColorBrush(accentPrimary);
        res["StormAccentSecondaryBrush"] = new SolidColorBrush(accentSecondary);
        res["StormAccentGlowColor"] = accentPrimary;
        res["StormAccentGlowBrush"] = new SolidColorBrush(Color.FromArgb(90, accentPrimary.R, accentPrimary.G, accentPrimary.B));

        var primaryText = theme.IsDark
            ? (theme.TextPrimaryColor.R < 180 && theme.TextPrimaryColor.G < 180 && theme.TextPrimaryColor.B < 180 ? Color.Parse("#F8FAFC") : theme.TextPrimaryColor)
            : Color.Parse("#0F172A");
        var secondaryText = theme.IsDark
            ? (theme.TextSecondaryColor.R < 120 && theme.TextSecondaryColor.G < 120 && theme.TextSecondaryColor.B < 120 ? Color.Parse("#94A3B8") : theme.TextSecondaryColor)
            : Color.Parse("#334155");

        res["StormTextPrimaryBrush"] = new SolidColorBrush(primaryText);
        res["StormTextSecondaryBrush"] = new SolidColorBrush(secondaryText);

        var controlBorderColor = theme.IsDark ? theme.BorderColor : Color.Parse("#CBD5E1");
        var inputBgColor = theme.IsDark ? Color.FromArgb(245, theme.HeaderColor.R, theme.HeaderColor.G, theme.HeaderColor.B) : Color.Parse("#FFFFFF");
        var inputHoverColor = theme.IsDark ? theme.CardColor : Color.Parse("#F1F5F9");
        var inputFocusedColor = theme.IsDark ? theme.CardColor : Color.Parse("#FFFFFF");
        var popupBgColor = theme.IsDark ? theme.CardColor : Color.Parse("#FFFFFF");
        var hoverBgColor = theme.IsDark ? Color.FromArgb(40, 255, 255, 255) : Color.FromArgb(20, 0, 0, 0);

        res["ComboBoxBackground"] = new SolidColorBrush(inputBgColor);
        res["ComboBoxBackgroundPointerOver"] = new SolidColorBrush(inputHoverColor);
        res["ComboBoxBackgroundPressed"] = new SolidColorBrush(theme.IsDark ? theme.CardColor : Color.Parse("#E2E8F0"));
        res["ComboBoxForeground"] = new SolidColorBrush(primaryText);
        res["ComboBoxBorderBrush"] = new SolidColorBrush(controlBorderColor);
        res["ComboBoxDropDownBackground"] = new SolidColorBrush(popupBgColor);
        res["ComboBoxDropDownBorderBrush"] = new SolidColorBrush(controlBorderColor);
        res["ComboBoxItemForeground"] = new SolidColorBrush(primaryText);
        res["ComboBoxItemBackgroundPointerOver"] = new SolidColorBrush(hoverBgColor);

        res["TextControlBackground"] = new SolidColorBrush(inputBgColor);
        res["TextControlBackgroundPointerOver"] = new SolidColorBrush(inputHoverColor);
        res["TextControlBackgroundFocused"] = new SolidColorBrush(inputFocusedColor);
        res["TextControlForeground"] = new SolidColorBrush(primaryText);
        res["TextControlForegroundFocused"] = new SolidColorBrush(primaryText);
        res["TextControlPlaceholderForeground"] = new SolidColorBrush(secondaryText);
        res["TextControlBorderBrush"] = new SolidColorBrush(controlBorderColor);
        res["TextControlBorderBrushFocused"] = new SolidColorBrush(accentPrimary);

        res["MenuFlyoutPresenterBackground"] = new SolidColorBrush(popupBgColor);
        res["MenuFlyoutPresenterBorderBrush"] = new SolidColorBrush(controlBorderColor);
        res["MenuFlyoutItemForeground"] = new SolidColorBrush(primaryText);
        res["MenuFlyoutItemForegroundPointerOver"] = new SolidColorBrush(primaryText);
        res["MenuFlyoutItemBackgroundPointerOver"] = new SolidColorBrush(hoverBgColor);

        res["ToolTipBackground"] = new SolidColorBrush(popupBgColor);
        res["ToolTipForeground"] = new SolidColorBrush(primaryText);
        res["ToolTipBorderBrush"] = new SolidColorBrush(controlBorderColor);

        res["SystemControlForegroundBaseHighBrush"] = new SolidColorBrush(primaryText);
        res["SystemControlForegroundBaseMediumBrush"] = new SolidColorBrush(secondaryText);
        res["SystemControlBackgroundChromeMediumLowBrush"] = new SolidColorBrush(popupBgColor);

        var heroGradient = new LinearGradientBrush
        {
            StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
            EndPoint = new RelativePoint(1, 1, RelativeUnit.Relative),
            GradientStops =
            {
                new GradientStop(accentPrimary, 0.0),
                new GradientStop(accentSecondary, 1.0)
            }
        };
        res["StormHeroGradientBrush"] = heroGradient;

        var plasmaGradient = new LinearGradientBrush
        {
            StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
            EndPoint = new RelativePoint(1, 1, RelativeUnit.Relative),
            GradientStops =
            {
                new GradientStop(Color.FromArgb(220, accentPrimary.R, accentPrimary.G, accentPrimary.B), 0.0),
                new GradientStop(Color.FromArgb(180, accentSecondary.R, accentSecondary.G, accentSecondary.B), 0.5),
                new GradientStop(Color.FromArgb(230, theme.CardColor.R, theme.CardColor.G, theme.CardColor.B), 1.0)
            }
        };
        res["StormPlasmaBrush"] = plasmaGradient;

        res["StormFontFamily"] = ResolveFontFamily(CurrentTypography);
        res["StormThemeId"] = theme.Id;
        res["StormIsDarkTheme"] = theme.IsDark;
    }
}
