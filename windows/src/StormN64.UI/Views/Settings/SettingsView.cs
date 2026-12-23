// Copyright (c) 2026 STORM TEAM. All rights reserved.

// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Diagnostics;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Input.Platform;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormN64.Core.Configuration;
using StormN64.Core.Engine;
using StormN64.Core.Input;
using StormN64.Core.Localization;
using StormN64.Core.Native;
using StormN64.Core.Paths;
using StormN64.UI.Common;
using StormN64.UI.Views.Calibration;
using StormN64.UI.Views.Emulation;

namespace StormN64.UI.Views.Settings;

/// <summary>
/// Full Settings View covering Unified Core (BIOS + ROM Folders + Run-Ahead + Rewind),
/// Video (7-mode Color Correction + 28 DMG Palettes + Pokemon Mini Palettes + SGB Borders + LCD Ghosting + Filters),
/// Audio (48kHz + High-Pass + Hermite + DRC + 6-Channel Mixer),
/// Per-System 3D Skins & Overlays, Input (Keyboard with theme-aware 3D keycaps + XInput),
/// RetroAchievements, and 9 STORM Themes / 13 Accents / 10 Fonts / 11 Languages / Dual-Mirror Updater.
/// </summary>
public class SettingsView : Grid
{
    private readonly AuroraSearchBox _searchBox;
    private readonly ScrollViewer _tabsScroll;
    private readonly StackPanel _tabsRail;
    private readonly AuroraGlassCard _glassCard;
    private readonly ContentControl _contentPresenter;
    private readonly TextBlock _savedFeedbackText;
    private readonly TextBlock _savePillLabel;
    private readonly DispatcherTimer _saveDebounceTimer;
    private readonly List<(int Index, AuroraIconKind Icon, string Title, Border Button)> _tabButtons = [];

    private int _activeTabIndex;
    private string _filterQuery = string.Empty;
    private string? _listeningActionKey;
    private string? _listeningXInputHotkeyAction;
    private DispatcherTimer? _xinputCaptureTimer;
    private GamepadPollResult _xinputCaptureBaseline;
    private UniformGrid? _xinputHotkeysGrid;
    private bool _pendingDebouncedBanner;
    private bool _isCompactLayout;
    private bool _isWideInputCols = true;
    private string _lastRefreshSignature = string.Empty;
    private UniformGrid? _inputBindingsGrid;

    private string _mpFeedback = string.Empty;
    private bool _pendingHardcoreConfirm;
    private bool _fsr3BlockedNotice;
    private int _selectedSkinsPlatformIndex;
    private int _selectedInputPortTab;
    private TextBlock? _videoRendererTitle;
    private ScrollViewer? _activeTabScroll;

    public void FocusSearchBox() => _searchBox.Focus();
    public void RefreshAllContent() => RefreshTabLabelsAndContent(force: true);

    public SettingsView()
    {
        Focusable = true;
        Margin = new Thickness(16, 8, 16, 12);
        RowDefinitions = new RowDefinitions("Auto,*");
        ColumnDefinitions = new ColumnDefinitions("268,*");

        _saveDebounceTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(250) };
        _saveDebounceTimer.Tick += (_, _) =>
        {
            _saveDebounceTimer.Stop();
            CommitSave(_pendingDebouncedBanner);
            _pendingDebouncedBanner = false;
        };

        var topHeader = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            ColumnSpacing = 14,
            Margin = new Thickness(0, 0, 0, 10)
        };

        _searchBox = new AuroraSearchBox
        {
            PlaceholderText = N64Loc.T("SearchSettingsPlaceholder"),
            HotkeyHint = "Ctrl+F",
            Height = 36,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        _searchBox.TextChanged += (_, _) =>
        {
            _filterQuery = _searchBox.Text ?? string.Empty;
            LoadTab(_activeTabIndex);
        };
        topHeader.Children.Add(_searchBox);

        var topRight = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 12,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center
        };
        _savedFeedbackText = new TextBlock
        {
            Text = string.Empty,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = GetSuccessTextBrush(),
            VerticalAlignment = VerticalAlignment.Center,
            IsVisible = false
        };
        topRight.Children.Add(_savedFeedbackText);

        var savePill = new Border
        {
            Height = 36,
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(40, 16, 185, 129)),
            BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
            BorderThickness = new Thickness(1),
            Padding = new Thickness(14, 0),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var spStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        spStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.CheckSuccess, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        _savePillLabel = new TextBlock
        {
            Text = N64Loc.T("SaveSettingsBtn"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = GetSuccessTextBrush(),
            VerticalAlignment = VerticalAlignment.Center
        };
        spStack.Children.Add(_savePillLabel);
        savePill.Child = spStack;
        savePill.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
            CommitSave(showBanner: true);
        };
        topRight.Children.Add(savePill);
        topHeader.Children.Add(topRight);
        Grid.SetColumn(topRight, 1);

        Children.Add(topHeader);

        Grid.SetColumnSpan(topHeader, 2);

        _tabsScroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 10, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto
        };
        _tabsRail = new StackPanel { Spacing = 4, Orientation = Orientation.Vertical };
        AddTabHeader(0, AuroraIconKind.VulkanFlame, "TabVideo");
        AddTabHeader(1, AuroraIconKind.AudioWaveDsp, "TabAudio");
        AddTabHeader(2, AuroraIconKind.GamepadController, "TabInput");
        AddTabHeader(3, AuroraIconKind.DualScreenLayout, "TabSkins");
        AddTabHeader(4, AuroraIconKind.SettingsCore, "TabCoreOpt");
        AddTabHeader(5, AuroraIconKind.LanMesh, "TabMultiplayer");
        AddTabHeader(6, AuroraIconKind.TrophyCrown, "TabRA");
        AddTabHeader(7, AuroraIconKind.ThemePalette, "TabThemes");
        _tabsScroll.Content = _tabsRail;
        Children.Add(_tabsScroll);
        Grid.SetRow(_tabsScroll, 1);

        _glassCard = new AuroraGlassCard { SpotlightEnabled = true, Margin = new Thickness(6, 0, 0, 0) };
        _contentPresenter = new ContentControl();
        _glassCard.Content = _contentPresenter;
        Children.Add(_glassCard);
        Grid.SetRow(_glassCard, 1);
        Grid.SetColumn(_glassCard, 1);

        KeyDown += OnKeyCaptureKeyDown;
        SizeChanged += (_, e) => UpdateResponsiveLayout(e.NewSize.Width);
        N64Loc.LanguageChanged += _ => Dispatcher.UIThread.Post(() => RefreshTabLabelsAndContent(force: false));
        StormThemeBrushes.BindTheme(this, () => RefreshTabLabelsAndContent(force: false));
        SkiaLcdViewportControl.RendererInfoDetected += info =>
        {
            if (_videoRendererTitle != null)
            {
                _videoRendererTitle.Text = $"{N64Loc.T("GpuRendererLabel")} {info}";
            }
        };
    }

    private static IBrush GetSuccessTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#34D399") : Color.Parse("#047857"));

    private static IBrush GetDangerTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#F87171") : Color.Parse("#DC2626"));

    private static IBrush GetWarningTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309"));

    private void UpdateResponsiveLayout(double width)
    {
        if (width <= 0) return;

        bool compact = width < 640;
        string railCols = width < 780 ? "230,*" : "268,*";
        if (compact != _isCompactLayout)
        {
            _isCompactLayout = compact;
            if (compact)
            {
                RowDefinitions = new RowDefinitions("Auto,Auto,*");
                ColumnDefinitions = new ColumnDefinitions("*,Auto");
                _tabsRail.Orientation = Orientation.Vertical;
                _tabsRail.Spacing = 4;
                _tabsScroll.Padding = new Thickness(0, 0, 0, 8);
                _tabsScroll.MaxHeight = 160;
                _tabsScroll.HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled;
                _tabsScroll.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;
                Grid.SetRow(_tabsScroll, 1);
                Grid.SetColumn(_tabsScroll, 0);
                Grid.SetColumnSpan(_tabsScroll, 2);

                _glassCard.Margin = new Thickness(0, 4, 0, 0);
                Grid.SetRow(_glassCard, 2);
                Grid.SetColumn(_glassCard, 0);
                Grid.SetColumnSpan(_glassCard, 2);
            }
            else
            {
                RowDefinitions = new RowDefinitions("Auto,*");
                ColumnDefinitions = new ColumnDefinitions(railCols);
                _tabsRail.Orientation = Orientation.Vertical;
                _tabsRail.Spacing = 4;
                _tabsScroll.MaxHeight = double.PositiveInfinity;
                _tabsScroll.Padding = new Thickness(0, 0, 10, 0);
                _tabsScroll.HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled;
                _tabsScroll.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;
                Grid.SetRow(_tabsScroll, 1);
                Grid.SetColumn(_tabsScroll, 0);
                Grid.SetColumnSpan(_tabsScroll, 1);

                _glassCard.Margin = new Thickness(6, 0, 0, 0);
                Grid.SetRow(_glassCard, 1);
                Grid.SetColumn(_glassCard, 1);
                Grid.SetColumnSpan(_glassCard, 1);
            }
        }
        else if (!compact)
        {
            ColumnDefinitions = new ColumnDefinitions(railCols);
        }

        bool wideInput = width >= 900;
        if (wideInput != _isWideInputCols)
        {
            _isWideInputCols = wideInput;
            if (_inputBindingsGrid != null)
            {
                _inputBindingsGrid.Columns = wideInput ? 2 : 1;
            }
            if (_xinputHotkeysGrid != null)
            {
                _xinputHotkeysGrid.Columns = wideInput ? 2 : 1;
            }
        }
    }

    private void CommitSave(bool showBanner = false)
    {
        _saveDebounceTimer.Stop();
        _pendingDebouncedBanner = false;
        StormN64UiState.Instance.SaveSettings(showBanner);
        _savedFeedbackText.Foreground = GetSuccessTextBrush();
        _savedFeedbackText.Text = N64Loc.T("SettingsSavedMsg");
        _savedFeedbackText.IsVisible = true;
        DispatcherTimer.RunOnce(() => _savedFeedbackText.IsVisible = false, TimeSpan.FromSeconds(2));
    }

    private void ScheduleDebouncedSave(bool showBanner = false)
    {
        _pendingDebouncedBanner = _pendingDebouncedBanner || showBanner;
        _saveDebounceTimer.Stop();
        _saveDebounceTimer.Start();
    }

    private void RefreshTabLabelsAndContent(bool force)
    {
        var theme = AuroraThemeManager.Instance.CurrentTheme;
        string signature = $"{theme.Id}|{AuroraThemeManager.Instance.CurrentAccentOverride}|{AuroraThemeManager.Instance.CurrentTypography}|{N64Loc.CurrentLanguage}";
        if (!force && string.Equals(_lastRefreshSignature, signature, StringComparison.Ordinal))
        {
            return;
        }
        _lastRefreshSignature = signature;

        _searchBox.PlaceholderText = N64Loc.T("SearchSettingsPlaceholder");
        _savePillLabel.Text = N64Loc.T("SaveSettingsBtn");
        _savePillLabel.Foreground = GetSuccessTextBrush();
        _savedFeedbackText.Foreground = GetSuccessTextBrush();

        foreach (var item in _tabButtons)
        {
            if (item.Button.Child is Grid g && g.Children.Count > 1 && g.Children[1] is TextBlock tb)
            {
                tb.Text = N64Loc.T(item.Title);
            }
        }
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    public void OpenTab(int index)
    {
        if (index is < 0 or > 7) return;
        _fsr3BlockedNotice = false;
        LoadTab(index, preserveScroll: false);
    }

    private void ReloadActiveTabPreservingScroll()
    {
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    private void AddTabHeader(int idx, AuroraIconKind icon, string title)
    {
        var btn = new Border
        {
            Height = 44,
            CornerRadius = new CornerRadius(10),
            Padding = new Thickness(10, 0),
            Background = Brushes.Transparent,
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var row = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*") };
        row.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 18, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 10, 0) });
        var tb = new TextBlock { Text = N64Loc.T(title), FontSize = 12, FontWeight = FontWeight.Medium, VerticalAlignment = VerticalAlignment.Center };
        row.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        btn.Child = row;
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            if (_saveDebounceTimer.IsEnabled)
            {
                CommitSave(false);
            }
            LoadTab(idx);
        };
        _tabsRail.Children.Add(btn);
        _tabButtons.Add((idx, icon, title, btn));
    }

    private void LoadTab(int index, bool preserveScroll = false)
    {
        Vector savedOffset = preserveScroll && _activeTabScroll != null ? _activeTabScroll.Offset : default;
        _activeTabIndex = index;
        _inputBindingsGrid = null;
        _xinputHotkeysGrid = null;
        StopXInputCapture();
        var primary = StormThemeBrushes.AccentPrimaryColor;

        foreach (var item in _tabButtons)
        {
            bool sel = item.Index == index;
            item.Button.Background = sel ? new SolidColorBrush(Color.FromArgb(50, primary.R, primary.G, primary.B)) : Brushes.Transparent;
            item.Button.BorderBrush = sel ? new SolidColorBrush(primary) : Brushes.Transparent;
            item.Button.BorderThickness = new Thickness(sel ? 1 : 0);
            if (item.Button.Child is Grid g && g.Children.Count > 1 && g.Children[1] is TextBlock tb)
            {
                tb.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText;
            }
        }

        var scroll = new ScrollViewer { Padding = new Thickness(18, 16, 22, 16), HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
        _activeTabScroll = scroll;
        var container = new StackPanel { Spacing = 12 };
        string q = _filterQuery.Trim();

        if (q.Length >= 2)
        {
            var all = new StackPanel { Spacing = 12 };
            BuildVideoTab(all);
            BuildAudioTab(all);
            BuildInputTab(all);
            BuildSkinsSummaryTab(all);
            BuildCoreTab(all);
            BuildCoversBadgesTab(all);
            BuildMultiplayerTab(all);
            BuildRaTab(all);
            BuildThemesTab(all);
            foreach (var c in all.Children.ToList())
            {
                if (ControlContainsText(c, q))
                {
                    all.Children.Remove(c);
                    container.Children.Add(c);
                }
            }
            if (container.Children.Count == 0)
            {
                container.Children.Add(new TextBlock { Text = N64Loc.Format("SetSearchNotFoundFmt", q), FontSize = 12, Foreground = StormThemeBrushes.SecondaryText });
            }
        }
        else
        {
            switch (index)
            {
                case 0: BuildVideoTab(container); break;
                case 1: BuildAudioTab(container); break;
                case 2: BuildInputTab(container); break;
                case 3: BuildSkinsSummaryTab(container); break;
                case 4:
                    BuildCoreTab(container);
                    BuildCoversBadgesTab(container);
                    break;
                case 5: BuildMultiplayerTab(container); break;
                case 6: BuildRaTab(container); break;
                case 7: BuildThemesTab(container); break;
            }
        }

        scroll.Content = container;
        _contentPresenter.Content = scroll;
        if (preserveScroll && savedOffset != default)
        {
            Dispatcher.UIThread.Post(() =>
            {
                if (_activeTabScroll == scroll)
                {
                    scroll.Offset = savedOffset;
                }
            }, DispatcherPriority.Loaded);
        }
    }

    private static bool ControlContainsText(Control control, string query)
    {
        if (control is TextBlock tb && tb.Text?.Contains(query, StringComparison.OrdinalIgnoreCase) == true) return true;
        if (control is AuroraNeonCheckBox cb && cb.Label?.Contains(query, StringComparison.OrdinalIgnoreCase) == true) return true;
        if (control is Panel p) return p.Children.Any(c => ControlContainsText(c, query));
        if (control is Border b && b.Child is Control bc) return ControlContainsText(bc, query);
        if (control is ContentControl cc && cc.Content is Control c2) return ControlContainsText(c2, query);
        return false;
    }

    private void BuildCoreTab(StackPanel p)
    {
        var s = StormN64UiState.Instance.Settings;
        var caps = NativeCoreBindings.GetCompilerStats(StormN64UiState.Instance.Emulator.NativeContext);
        string coreBrand = string.IsNullOrWhiteSpace(caps.GetCoreName()) ? "STORM CORE" : caps.GetCoreName();
        string compBrand = string.IsNullOrWhiteSpace(caps.GetCompilerName()) ? "STORM COMPILER" : caps.GetCompilerName();
        string simdBackend = string.IsNullOrWhiteSpace(caps.GetSimdBackend()) ? "SSE2" : caps.GetSimdBackend();

        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecStormCoreCompiler")));
        var coreStatusCard = new Border
        {
            Padding = new Thickness(12, 9),
            Margin = new Thickness(0, 0, 0, 8),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var coreStatusStack = new StackPanel { Spacing = 3 };
        coreStatusStack.Children.Add(new TextBlock
        {
            Text = $"{coreBrand} | {compBrand} ({simdBackend})",
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });
        coreStatusStack.Children.Add(new TextBlock
        {
            Text = caps.fastmem_hits > 0
                ? $"FastMem: {caps.fastmem_hits} | Zero-Copy: {caps.zero_copy_frames} | Frame: {caps.avg_frame_time_us:0.1} us"
                : N64Loc.Format("SetCpuCoresInfoFmt", Environment.ProcessorCount, Environment.Is64BitOperatingSystem, Environment.ProcessorCount <= 4 ? N64Loc.T("OptLite") : N64Loc.T("OptBalanced")),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        coreStatusCard.Child = coreStatusStack;
        p.Children.Add(coreStatusCard);

        Grid? compilerCombo = null;
        p.Children.Add(CreateCheck(N64Loc.T("SetEnableStormCompiler"), s.EnableStormCompiler, v =>
        {
            s.EnableStormCompiler = v;
            if (v && s.StormCompilerMode == 0) s.StormCompilerMode = 5;
            if (compilerCombo != null)
            {
                compilerCombo.IsEnabled = v;
                compilerCombo.Opacity = v ? 1.0 : 0.5;
            }
        }));
        int[] compilerProfileValues = [5, 4, 1, 2, 3, 0];
        int initialCompilerIdx = !s.EnableStormCompiler
            ? 1
            : Array.IndexOf(compilerProfileValues, Math.Clamp(s.StormCompilerMode, 0, 5));
        if (initialCompilerIdx < 0) initialCompilerIdx = 0;
        compilerCombo = CreateComboWithDesc(
            N64Loc.T("SetStormCompilerModeLabel"),
            [
                N64Loc.T("StormCompilerModeAuto"),
                N64Loc.T("StormCompilerModeCompatibility"),
                N64Loc.T("StormCompilerModeBalanced"),
                N64Loc.T("StormCompilerModePerformance"),
                N64Loc.T("StormCompilerModeUltra"),
                N64Loc.T("StormCompilerModeLowLatency")
            ],
            [
                N64Loc.T("StormCompilerModeAutoDesc"),
                N64Loc.T("StormCompilerModeCompatibilityDesc"),
                N64Loc.T("StormCompilerModeBalancedDesc"),
                N64Loc.T("StormCompilerModePerformanceDesc"),
                N64Loc.T("StormCompilerModeUltraDesc"),
                N64Loc.T("StormCompilerModeLowLatencyDesc")
            ],
            initialCompilerIdx,
            i =>
            {
                int chosen = compilerProfileValues[Math.Clamp(i, 0, compilerProfileValues.Length - 1)];
                s.EnableStormCompiler = chosen != 4 || s.EnableStormCompiler;
                s.StormCompilerMode = chosen;
            });
        compilerCombo.IsEnabled = s.EnableStormCompiler;
        compilerCombo.Opacity = s.EnableStormCompiler ? 1.0 : 0.5;
        p.Children.Add(compilerCombo);

        p.Children.Add(CreateSectionTitle(N64Loc.T("OptProfileTitle")));
        p.Children.Add(CreateComboWithDesc(N64Loc.T("OptProfileTitle") + ":",
        [
            N64Loc.T("OptLite"),
            N64Loc.T("OptBalanced"),
            N64Loc.T("OptPerformance"),
            N64Loc.T("OptAccuracy")
        ],
        [
            N64Loc.T("OptLiteDesc"),
            N64Loc.T("OptBalancedDesc"),
            N64Loc.T("OptPerformanceDesc"),
            N64Loc.T("OptAccuracyDesc")
        ],
        (int)s.OptimizationProfile, i =>
        {
            s.OptimizationProfile = (StormOptimizationProfile)i;
            if (s.OptimizationProfile != StormOptimizationProfile.Lite) _fsr3BlockedNotice = false;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.ResolutionScale = 1;
                s.UpscaleMode = StormUpscaleMode.None;
                s.RewindEnabled = false;
                s.RunAheadFrames = 0;
                s.FrameGeneration = false;
                if (s.VideoFilter == StormVideoFilter.Fsr3) s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var ov in new[] { s.N64OverlayProfile, s.N64DdOverlayProfile, s.IqueOverlayProfile, s.Aleck64OverlayProfile })
                    if (ov.LcdFilter == StormVideoFilter.Fsr3) ov.LcdFilter = StormVideoFilter.Bilinear;
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.Balanced)
            {
                s.RewindEnabled = true;
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.Performance)
            {
                s.RewindEnabled = true;
                s.RunAheadFrames = Math.Max(s.RunAheadFrames, 1);
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.HighAccuracy)
            {
                s.AudioInterpMode = StormAudioInterpMode.Hermite;
                s.AudioHighpassMode = StormAudioHighpassMode.Accurate;
                s.RewindBufferMb = Math.Max(s.RewindBufferMb, 24);
            }
        }, reloadAfter: true));

        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecPerformanceTiming")));
        bool hcCore = StormN64UiState.Instance.IsEmulationActive && StormN64UiState.Instance.Emulator.IsHardcoreMode;
        var ocSlider = CreateSlider(hcCore ? N64Loc.T("SetCpuOverclockHardcore") : N64Loc.T("SetCpuOverclockLabel"), 50, 400, hcCore ? 100 : s.CpuOverclockPct, "%", v =>
        {
            if (!hcCore) s.CpuOverclockPct = Math.Clamp((int)v, 50, 400);
        }, v => Math.Clamp(Math.Round(v / 25.0) * 25.0, 50, 400));
        if (hcCore)
        {
            ocSlider.IsEnabled = false;
            ocSlider.Opacity = 0.5;
        }
        p.Children.Add(ocSlider);
        p.Children.Add(CreateCombo(N64Loc.T("SetFrameSkipLabel"), [N64Loc.T("SetFrameSkip0"), N64Loc.T("SetFrameSkip1"), N64Loc.T("SetFrameSkip2"), N64Loc.T("SetFrameSkip3"), N64Loc.T("SetFrameSkip4")], Math.Clamp(s.FrameSkip, 0, 4), i => s.FrameSkip = i));
        p.Children.Add(CreateSlider(N64Loc.T("SetRunAheadLabel"), 0, 2, s.RunAheadFrames, N64Loc.T("UnitFrames"), v => s.RunAheadFrames = (int)v));
        var rwCheck = CreateCheck(hcCore ? N64Loc.T("SetRewindBlocked") : N64Loc.T("SetRewindEnable"), hcCore ? false : s.RewindEnabled, v => { if (!hcCore) s.RewindEnabled = v; });
        if (hcCore)
        {
            rwCheck.IsEnabled = false;
            rwCheck.Opacity = 0.5;
        }
        p.Children.Add(rwCheck);
        p.Children.Add(CreateSlider(N64Loc.T("SetRewindBufLabel"), 8, 64, s.RewindBufferMb, N64Loc.T("UnitMb"), v => s.RewindBufferMb = (int)v));
        p.Children.Add(CreateCheck(N64Loc.T("SetShowTouchTitle"), s.ShowTouchControls, v => { s.ShowTouchControls = v; StormN64UiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(N64Loc.T("SetHideTouchGamepadTitle"), s.HideTouchOnGamepad, v => { s.HideTouchOnGamepad = v; StormN64UiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(N64Loc.T("KeyLockScreenView"), s.ScreenViewLocked, v => { s.ScreenViewLocked = v; StormN64UiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecCoreBios")));
        p.Children.Add(CreateCombo(N64Loc.T("SetN64RegionLabel"), [N64Loc.T("RegionAuto"), N64Loc.T("RegionNtsc60"), N64Loc.T("RegionPal50")], Math.Clamp((int)s.RegionMode, 0, 2), i => s.RegionMode = (StormN64Region)i));
        p.Children.Add(CreateCombo(N64Loc.T("SetN64RdpLabel"), [N64Loc.T("SetHwAuto"), N64Loc.T("SetN64RdpPerf"), N64Loc.T("SetN64RdpAccurate"), N64Loc.T("SetN64RdpVulkan")], Math.Clamp((int)s.RdpPlugin, 0, 3), i => s.RdpPlugin = (StormN64RdpPlugin)i));
        p.Children.Add(CreateCombo(N64Loc.T("SetN64RspLabel"), [N64Loc.T("SetHwAuto"), N64Loc.T("SetN64RspHle"), N64Loc.T("SetN64RspLle")], Math.Clamp((int)s.RspPlugin, 0, 2), i => s.RspPlugin = (StormN64RspPlugin)i));
        p.Children.Add(CreateCombo(N64Loc.T("SetN64CpuLabel"), [N64Loc.T("SetHwAuto"), N64Loc.T("SetCpuDynarec"), N64Loc.T("SetCpuCachedInterp"), N64Loc.T("SetCpuPureInterp")], Math.Clamp((int)s.CpuCore, 0, 3), i => s.CpuCore = (StormN64CpuCore)i));
        p.Children.Add(CreateCombo(N64Loc.T("SetN64ExpPak"), [N64Loc.T("SetN64Ram4Mb"), N64Loc.T("SetN64Ram8Mb")], s.EnableExpansionPak ? 1 : 0, i => s.EnableExpansionPak = i == 1));
        p.Children.Add(CreateCheck(N64Loc.T("SetN64FbEmulation"), s.FramebufferEmulation, v => s.FramebufferEmulation = v));
        p.Children.Add(CreateCombo(N64Loc.T("SetN64CopyColorLabel"), [N64Loc.T("SetN64CopyColorOff"), N64Loc.T("SetN64CopyColorSync"), N64Loc.T("SetN64CopyColorAsync")], Math.Clamp(s.CopyColorToRdram, 0, 2), i => s.CopyColorToRdram = Math.Clamp(i, 0, 2)));
        p.Children.Add(CreateCheck(N64Loc.T("SetN64HwLighting"), s.HardwareLighting, v => s.HardwareLighting = v));
        p.Children.Add(CreateCombo(N64Loc.T("SetN64NativeResLabel"), [N64Loc.T("SetN64NativeResOff"), "1x", "2x", "3x", "4x", "5x", "6x", "7x", "8x"], Math.Clamp(s.NativeResFactor, 0, 8), i => s.NativeResFactor = Math.Clamp(i, 0, 8)));
        p.Children.Add(CreateCombo(N64Loc.T("SetN64CountPerOpLabel"), [N64Loc.T("SetHwAuto"), "1", "2", "3"], Math.Clamp(s.CountPerOp, 0, 3), i => s.CountPerOp = Math.Clamp(i, 0, 3)));
        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecBiosFiles")));
        p.Children.Add(CreatePathRow(N64Loc.T("SetBios64ddIpl"), s.Bios64ddIplPath, ["*.bin", "*.rom"], t => { s.Bios64ddIplPath = t; ScheduleDebouncedSave(); }, tImmediate => { s.Bios64ddIplPath = tImmediate; CommitSave(); }));
        p.Children.Add(CreatePathRow(N64Loc.T("SetBiosAleck64"), s.BiosAleck64Path, ["*.zip", "*.bin"], t => { s.BiosAleck64Path = t; ScheduleDebouncedSave(); }, tImmediate => { s.BiosAleck64Path = tImmediate; CommitSave(); }));
    }

    private Border BuildRomFoldersCard(N64AppSettings s)
    {
        var card = new Border
        {
            Padding = new Thickness(12, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.CardSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var col = new StackPanel { Spacing = 8 };
        col.Children.Add(new TextBlock
        {
            Text = $"{N64Loc.T("RomFoldersDesc")} ({StormN64Paths.RomsDirectory})",
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });

        if (s.RomDirectories.Count == 0)
        {
            col.Children.Add(new TextBlock
            {
                Text = N64Loc.T("RomFoldersEmpty"),
                FontSize = 11.5,
                Foreground = StormThemeBrushes.SecondaryText
            });
        }
        else
        {
            foreach (string dir in s.RomDirectories.ToList())
            {
                string captured = dir;
                var row = new Border
                {
                    Padding = new Thickness(10, 6),
                    CornerRadius = new CornerRadius(8),
                    Background = StormThemeBrushes.RowSurface,
                    BorderBrush = StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1)
                };
                var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
                rg.Children.Add(new TextBlock
                {
                    Text = captured,
                    FontSize = 11.5,
                    Foreground = StormThemeBrushes.PrimaryText,
                    VerticalAlignment = VerticalAlignment.Center,
                    TextTrimming = TextTrimming.CharacterEllipsis,
                    Margin = new Thickness(0, 0, 10, 0)
                });
                var removeBtn = new AuroraVolumetricButton
                {
                    Height = 28,
                    Padding = new Thickness(10, 0)
                };
                removeBtn.Content = new TextBlock
                {
                    Text = N64Loc.T("BtnRemoveFolder"),
                    FontSize = 11,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.PrimaryText,
                    VerticalAlignment = VerticalAlignment.Center
                };
                removeBtn.Click += (_, _) =>
                {
                    s.RomDirectories.RemoveAll(d => string.Equals(d, captured, StringComparison.OrdinalIgnoreCase));
                    CommitSave();
                    _ = StormN64UiState.Instance.Library.RescanAsync(s.RomDirectories);
                    LoadTab(_activeTabIndex);
                };
                rg.Children.Add(removeBtn);
                Grid.SetColumn(removeBtn, 1);
                row.Child = rg;
                col.Children.Add(row);
            }
        }

        var actions = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 2, 0, 0) };
        var addBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Padding = new Thickness(12, 0),
            Margin = new Thickness(0, 0, 8, 4)
        };
        addBtn.Content = new TextBlock
        {
            Text = N64Loc.T("BtnAddFolder"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        addBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var folders = await top.StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions
            {
                Title = N64Loc.T("MenuScanFolder"),
                AllowMultiple = false
            });
            string? folder = folders.Count > 0 ? folders[0].TryGetLocalPath() : null;
            if (!string.IsNullOrWhiteSpace(folder) && Directory.Exists(folder))
            {
                if (!s.RomDirectories.Contains(folder, StringComparer.OrdinalIgnoreCase))
                {
                    s.RomDirectories.Add(folder);
                    CommitSave();
                    _ = StormN64UiState.Instance.Library.RescanAsync(s.RomDirectories);
                    LoadTab(_activeTabIndex);
                }
            }
        };
        actions.Children.Add(addBtn);

        var rescanBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Padding = new Thickness(12, 0),
            Margin = new Thickness(0, 0, 0, 4)
        };
        rescanBtn.Content = new TextBlock
        {
            Text = N64Loc.T("MenuRescanLibrary"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        rescanBtn.Click += (_, _) =>
        {
            _ = StormN64UiState.Instance.Library.RescanAsync(s.RomDirectories);
            StormN64UiState.Instance.NotifyStatus(N64Loc.T("MenuRescanLibrary"));
        };
        actions.Children.Add(rescanBtn);
        col.Children.Add(actions);
        try
        {
            var removableDrives = DriveInfo.GetDrives()
                .Where(dr => dr.IsReady && dr.DriveType == DriveType.Removable)
                .ToList();
            if (removableDrives.Count > 0)
            {
                col.Children.Add(new TextBlock
                {
                    Text = N64Loc.T("RemovableDrivesLabel"),
                    FontSize = 11,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.SecondaryText,
                    Margin = new Thickness(0, 4, 0, 0)
                });
                var remRow = new WrapPanel { Orientation = Orientation.Horizontal };
                foreach (var drv in removableDrives)
                {
                    string rootPath = drv.RootDirectory.FullName;
                    string volLabel = string.IsNullOrWhiteSpace(drv.VolumeLabel) ? drv.Name : $"{drv.Name} ({drv.VolumeLabel})";
                    var drvBtn = new AuroraVolumetricButton { Height = 28, Padding = new Thickness(10, 0), Margin = new Thickness(0, 0, 6, 4) };
                    drvBtn.Content = new TextBlock { Text = "+ " + volLabel, FontSize = 11, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
                    drvBtn.Click += (_, _) =>
                    {
                        if (!s.RomDirectories.Contains(rootPath, StringComparer.OrdinalIgnoreCase))
                        {
                            s.RomDirectories.Add(rootPath);
                            CommitSave();
                            _ = StormN64UiState.Instance.Library.RescanAsync(s.RomDirectories);
                            LoadTab(_activeTabIndex);
                        }
                    };
                    remRow.Children.Add(drvBtn);
                }
                col.Children.Add(remRow);
            }
        }
        catch { }
        card.Child = col;
        return card;
    }

    private void BuildVideoTab(StackPanel p)
    {
        var s = StormN64UiState.Instance.Settings;

        var gpuCard = new Border
        {
            Padding = new Thickness(12, 9),
            Margin = new Thickness(0, 0, 0, 8),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var gpuRow = new StackPanel { Spacing = 3 };
        var rendererTitle = new TextBlock
        {
            Text = $"{N64Loc.T("GpuRendererLabel")} {SkiaLcdViewportControl.ActiveRendererInfo}",
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        };
        _videoRendererTitle = rendererTitle;
        var (vkVer, glVer) = SkiaLcdViewportControl.ProbeGraphicsApiVersions();
        var probe = new SkiaRendererProbeControl();
        gpuRow.Children.Add(rendererTitle);
        gpuRow.Children.Add(new TextBlock
        {
            Text = string.Format(N64Loc.T("RendererApiInfoFormat"), vkVer, glVer),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        gpuRow.Children.Add(probe);
        gpuCard.Child = gpuRow;
        p.Children.Add(gpuCard);

        p.Children.Add(CreateComboWithDesc(
            N64Loc.T("GpuRendererLabel"),
            ["OpenGL", "Vulkan"],
            [N64Loc.T("RendererOpenGlDesc"), N64Loc.T("RendererVulkanDesc")],
            Math.Clamp(s.GraphicsBackend, 0, 1),
            i => s.GraphicsBackend = Math.Clamp(i, 0, 1)));

        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecVidScale")));
        p.Children.Add(CreateCombo(N64Loc.T("SetVidInternalScale"),
        [
            N64Loc.T("SetScale1xLong"),
            N64Loc.T("SetScale2xLong"),
            N64Loc.T("SetScale3xLong"),
            N64Loc.T("SetScale4xLong")
        ], Math.Clamp(s.ResolutionScale - 1, 0, 3), i =>
        {
            s.ResolutionScale = i + 1;
            if (s.ResolutionScale > 1 && s.UpscaleMode == StormUpscaleMode.None)
            {
                s.UpscaleMode = StormUpscaleMode.Xbrz;
            }
        }, reloadAfter: true));

        p.Children.Add(CreateCombo(N64Loc.T("UpscalingAlgorithmLabel"),
        [
            N64Loc.T("SetUpscalerNearestDesc"),
            N64Loc.T("SetUpscalerXbrzDesc"),
            N64Loc.T("SetUpscalerScale2xDesc"),
            N64Loc.T("SetUpscalerMmpxDesc"),
            N64Loc.T("SetUpscalerLcdDesc"),
            N64Loc.T("SetUpscalerCrtDesc")
        ], (int)s.UpscaleMode, i =>
        {
            s.UpscaleMode = (StormUpscaleMode)i;
            if (s.UpscaleMode == StormUpscaleMode.None)
            {
                s.ResolutionScale = 1;
            }
            else if (s.ResolutionScale < 2)
            {
                s.ResolutionScale = 2;
            }
        }, reloadAfter: true));
        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecVidColor")));
        p.Children.Add(CreateCombo(N64Loc.T("SetColorModesLabel"),
        [
            N64Loc.T("SetColorOff"),
            N64Loc.T("SetColorCurves"),
            N64Loc.T("SetColorModBal"),
            N64Loc.T("SetColorModBoost"),
            N64Loc.T("SetColorReduce"),
            N64Loc.T("SetColorLow"),
            N64Loc.T("SetColorModAcc")
        ], Math.Clamp((int)s.ColorCorrectionMode, 0, 6), i => s.ColorCorrectionMode = (StormColorCorrectionMode)i));

bool isLiteProfile = s.OptimizationProfile == StormOptimizationProfile.Lite;
        if (isLiteProfile)
        {
            s.FrameGeneration = false;
            if (s.VideoFilter == StormVideoFilter.Fsr3)
            {
                s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var ov in new[] { s.N64OverlayProfile, s.N64DdOverlayProfile, s.IqueOverlayProfile, s.Aleck64OverlayProfile })
                    ov.LcdFilter = StormVideoFilter.Bilinear;
            }
        }
        string activeShaderPath = GetActiveRetroArchShaderPath(s);
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath);
        bool isFsrFilter = s.VideoFilter is StormVideoFilter.Fsr1 or StormVideoFilter.Fsr3;
        bool canTuneFsr = isFsrFilter && !hasCustomShader;

        p.Children.Add(BuildVideoInterlockBanner(s, isLiteProfile, activeShaderPath, canTuneFsr, out var interlockBannerText));

        string fsr3OptionLabel = isLiteProfile
            ? $"{N64Loc.T("FilterFsr3")} [{N64Loc.T("FsrInterlockLockedTag")}]"
            : N64Loc.T("FilterFsr3");

        p.Children.Add(CreateComboWithDesc(N64Loc.T("SetVideoFilterLabel"),
        [
            N64Loc.T("FilterNearest"),
            N64Loc.T("FilterBilinear"),
            N64Loc.T("FilterLcdGrid"),
            N64Loc.T("FilterRgbSubpixel"),
            N64Loc.T("FilterXbrzLite"),
            N64Loc.T("FilterCrtScanlines"),
            N64Loc.T("FilterSharpBilinear"),
            N64Loc.T("FilterFsr1"),
            fsr3OptionLabel
        ],
        [
            N64Loc.T("FilterNearestDesc"),
            N64Loc.T("FilterBilinearDesc"),
            N64Loc.T("FilterLcdGridDesc"),
            N64Loc.T("FilterRgbSubpixelDesc"),
            N64Loc.T("FilterXbrzLiteDesc"),
            N64Loc.T("FilterCrtScanlinesDesc"),
            N64Loc.T("FilterSharpBilinearDesc"),
            N64Loc.T("FilterFsr1Desc"),
            N64Loc.T("FilterFsr3Desc")
        ],
        (int)s.VideoFilter, i =>
        {
            var filter = (StormVideoFilter)i;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite && filter == StormVideoFilter.Fsr3)
            {
                filter = StormVideoFilter.Bilinear;
                _fsr3BlockedNotice = true;
            }
            else
            {
                _fsr3BlockedNotice = false;
            }
            s.VideoFilter = filter;
            foreach (var ov in new[] { s.N64OverlayProfile, s.N64DdOverlayProfile, s.IqueOverlayProfile, s.Aleck64OverlayProfile })
                ov.LcdFilter = filter;
            StormN64UiState.Instance.NotifySkinOrOverlayChanged();
        }, reloadAfter: true));

        if (isLiteProfile)
        {
            p.Children.Add(new TextBlock
            {
                Text = _fsr3BlockedNotice ? N64Loc.T("FsrInterlockFsr3RejectedMsg") : N64Loc.T("FsrInterlockFsr3LockHint"),
                FontSize = 10.5,
                FontWeight = _fsr3BlockedNotice ? FontWeight.SemiBold : FontWeight.Normal,
                Foreground = GetWarningTextBrush(),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, 0, 0, 4)
            });
        }

        var fsrQualityRow = CreateComboWithDesc(N64Loc.T("FsrQualityLabel"),
        [
            N64Loc.T("FsrQuality0"),
            N64Loc.T("FsrQuality1"),
            N64Loc.T("FsrQuality2"),
            N64Loc.T("FsrQuality3"),
            N64Loc.T("FsrQuality4"),
            N64Loc.T("FsrQuality5")
        ],
        [
            N64Loc.T("FsrQuality0Desc"),
            N64Loc.T("FsrQuality1Desc"),
            N64Loc.T("FsrQuality2Desc"),
            N64Loc.T("FsrQuality3Desc"),
            N64Loc.T("FsrQuality4Desc"),
            N64Loc.T("FsrQuality5Desc")
        ],
        Math.Clamp(s.FsrQualityMode, 0, 5), i =>
        {
            s.FsrQualityMode = i;
            if (canTuneFsr && interlockBannerText != null)
            {
                interlockBannerText.Text = FormatActiveFsrBanner(s);
            }
        });
        fsrQualityRow.IsEnabled = canTuneFsr;
        fsrQualityRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        p.Children.Add(fsrQualityRow);

        var fsrSharpnessRow = CreateSlider(N64Loc.T("FsrSharpnessLabel"), 0, 100, s.FsrSharpness, "%", v =>
        {
            s.FsrSharpness = Math.Clamp((int)Math.Round(v), 0, 100);
            if (canTuneFsr && interlockBannerText != null)
            {
                interlockBannerText.Text = FormatActiveFsrBanner(s);
            }
        });
        fsrSharpnessRow.IsEnabled = canTuneFsr;
        fsrSharpnessRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        p.Children.Add(fsrSharpnessRow);

        if (!canTuneFsr)
        {
            p.Children.Add(new TextBlock
            {
                Text = hasCustomShader ? N64Loc.T("FsrInterlockControlsShaderDisabled") : N64Loc.T("FsrInterlockRequiresFsrHint"),
                FontSize = 10.5,
                Foreground = hasCustomShader ? GetWarningTextBrush() : StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, 0, 0, 4)
            });
        }

        var fgCheck = CreateCheck(N64Loc.T("FrameGenToggle"), !isLiteProfile && s.FrameGeneration, v =>
        {
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.FrameGeneration = false;
                return;
            }
            s.FrameGeneration = v;
            StormN64UiState.Instance.NotifySkinOrOverlayChanged();
            Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
        });
        fgCheck.IsEnabled = !isLiteProfile;
        fgCheck.Opacity = isLiteProfile ? 0.5 : 1.0;
        p.Children.Add(fgCheck);
        if (isLiteProfile)
        {
            p.Children.Add(new TextBlock
            {
                Text = N64Loc.T("FsrInterlockFrameGenLockReason"),
                FontSize = 10.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = GetWarningTextBrush(),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(24, 0, 0, 2)
            });
        }
        p.Children.Add(new TextBlock
        {
            Text = N64Loc.T("FrameGenNote"),
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(24, 0, 0, 6)
        });
        p.Children.Add(CreateSectionTitle(N64Loc.T("Depth3dSection")));
        p.Children.Add(CreateComboWithDesc(
            N64Loc.T("Depth3dModeLabel"),
            [
                N64Loc.T("Depth3dMode0"),
                N64Loc.T("Depth3dMode1"),
                N64Loc.T("Depth3dMode2"),
                N64Loc.T("Depth3dMode3")
            ],
            [
                N64Loc.T("Depth3dMode0Desc"),
                N64Loc.T("Depth3dMode1Desc"),
                N64Loc.T("Depth3dMode2Desc"),
                N64Loc.T("Depth3dMode3Desc")
            ],
            Math.Clamp(s.Depth3dMode, 0, 3),
            i =>
            {
                s.Depth3dMode = Math.Clamp(i, 0, 3);
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            },
            reloadAfter: true));

        var depthStrengthValues = new[] { 25, 50, 75, 100 };
        int curDepthStrengthIdx = Array.IndexOf(depthStrengthValues, s.Depth3dStrength);
        if (curDepthStrengthIdx < 0) curDepthStrengthIdx = 1;
        var depthStrengthRow = CreateCombo(
            N64Loc.T("Depth3dStrengthLabel"),
            ["25%", "50%", "75%", "100%"],
            curDepthStrengthIdx,
            i =>
            {
                s.Depth3dStrength = depthStrengthValues[Math.Clamp(i, 0, 3)];
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            });
        depthStrengthRow.IsEnabled = s.Depth3dMode != 0;
        depthStrengthRow.Opacity = s.Depth3dMode != 0 ? 1.0 : 0.48;
        p.Children.Add(depthStrengthRow);

        p.Children.Add(CreateComboWithDesc(
            N64Loc.T("SetAspectModeLabel"),
            [N64Loc.T("SetAspectKeep"), N64Loc.T("SetAspectInt"), N64Loc.T("SetAspectStretch")],
            [N64Loc.T("SetAspectKeepDesc"), N64Loc.T("SetAspectIntDesc"), N64Loc.T("SetAspectStretchDesc")],
            (int)s.ScaleMode,
            i =>
            {
                s.ScaleMode = (N64ScaleMode)i;
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
            }));

        p.Children.Add(CreateCheck(N64Loc.T("SetBoot3dCheck"), s.Show3DBootSplash, v => s.Show3DBootSplash = v));
        p.Children.Add(CreateCheck(N64Loc.T("SetShowFpsOverlayChk"), s.ShowFpsOverlay, v =>
        {
            s.ShowFpsOverlay = v;
            StormN64UiState.Instance.NotifySkinOrOverlayChanged();
        }));

        // Block 23 TV Calibration viewer + live background toggle
        p.Children.Add(CreateSectionTitle(N64Loc.T("TvCalTitle")));
        var tvOpenBtn = new AuroraVolumetricButton { Height = 36, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left };
        tvOpenBtn.Content = new TextBlock
        {
            Text = $"{N64Loc.T("TvCalOpenBtn")} - {TvCalibrationModeExtensions.LocalizedLabel(TvCalibrationModeExtensions.FromId(s.TvCalibrationMode))}",
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center,
        };
        tvOpenBtn.Click += (_, _) => StormN64UiState.Instance.RequestTvCalibrationViewer();
        p.Children.Add(tvOpenBtn);
        p.Children.Add(CreateCheck(N64Loc.T("TvCalBgToggle"), s.TvCalibrationAsBackground, v =>
        {
            s.TvCalibrationAsBackground = v;
            if (v && TvCalibrationModeExtensions.FromId(s.TvCalibrationMode) == TvCalibrationMode.Off)
            {
                s.TvCalibrationMode = TvCalibrationMode.WhiteSnow.ToId();
            }
            StormN64UiState.Instance.SaveSettings();
            StormN64UiState.Instance.NotifyTvCalibrationChanged();
        }));

        // Interactive Shader Gallery + Categories + Search + Before/After Live Skia Preview + Apply/Cancel
        p.Children.Add(CreateSectionTitle(N64Loc.T("ShaderGalleryTitle")));
        var shaderPanel = new StackPanel { Spacing = 8 };
        var shaderAccent = StormThemeBrushes.AccentPrimaryColor;
        StormVideoFilter stagedFilter = s.VideoFilter;
        string stagedCustomShader = activeShaderPath;
        string activeCategory = "all";
        string shaderQuery = string.Empty;

        var previewControl = new StormShaderPreviewControl
        {
            Height = 165,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        var previewOverlayGrid = new Grid { Height = 165, HorizontalAlignment = HorizontalAlignment.Stretch };
        previewOverlayGrid.Children.Add(previewControl);
        static Border BuildPreviewTag(string text, HorizontalAlignment align) => new()
        {
            HorizontalAlignment = align,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(8),
            Padding = new Thickness(7, 3),
            CornerRadius = new CornerRadius(6),
            IsHitTestVisible = false,
            Background = new SolidColorBrush(Color.FromArgb(195, 7, 10, 18)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(90, 255, 255, 255)),
            BorderThickness = new Thickness(1),
            Child = new TextBlock { Text = text, FontSize = 10, FontWeight = FontWeight.Bold, Foreground = Brushes.White }
        };
        previewOverlayGrid.Children.Add(BuildPreviewTag(N64Loc.T("ShaderPreviewBefore"), HorizontalAlignment.Left));
        previewOverlayGrid.Children.Add(BuildPreviewTag(N64Loc.T("ShaderPreviewAfter"), HorizontalAlignment.Right));
        var previewBox = new Border
        {
            CornerRadius = new CornerRadius(12),
            ClipToBounds = true,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Background = Brushes.Black,
            Child = previewOverlayGrid
        };

        var activeShaderLabel = new TextBlock { FontSize = 11, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        var applyShaderBtn = new AuroraVolumetricButton { IsHero = true, Height = 32, Padding = new Thickness(14, 0) };
        applyShaderBtn.Content = new TextBlock { Text = N64Loc.T("ShaderApplyBtn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        var cancelShaderBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0) };
        cancelShaderBtn.Content = new TextBlock { Text = N64Loc.T("ActionCancel"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };

        var catRow = new WrapPanel { Orientation = Orientation.Horizontal };
        var shaderSearchBox = new AuroraSearchBox { PlaceholderText = N64Loc.T("ShaderSearchHint"), HorizontalAlignment = HorizontalAlignment.Stretch };
        var shaderCardsHost = new StackPanel { Spacing = 4 };
        var shaderScroll = new ScrollViewer { MaxHeight = 160, Content = shaderCardsHost };

        var catalogEntries = new List<(string Id, string Category, string Title, string Desc, StormVideoFilter Filter, string CustomPath)>
        {
            ("nearest", "pixel", N64Loc.T("FilterNearest"), N64Loc.T("FilterNearestDesc"), StormVideoFilter.Nearest, string.Empty),
            ("bilinear", "upscale", N64Loc.T("FilterBilinear"), N64Loc.T("FilterBilinearDesc"), StormVideoFilter.Bilinear, string.Empty),
            ("lcd_grid", "handheld", N64Loc.T("FilterLcdGrid"), N64Loc.T("FilterLcdGridDesc"), StormVideoFilter.LcdGrid, string.Empty),
            ("rgb_subpixel", "handheld", N64Loc.T("FilterRgbSubpixel"), N64Loc.T("FilterRgbSubpixelDesc"), StormVideoFilter.RgbSubpixel, string.Empty),
            ("xbrz_lite", "upscale", N64Loc.T("FilterXbrzLite"), N64Loc.T("FilterXbrzLiteDesc"), StormVideoFilter.XbrzLite, string.Empty),
            ("crt_scanlines", "crt", N64Loc.T("FilterCrtScanlines"), N64Loc.T("FilterCrtScanlinesDesc"), StormVideoFilter.CrtScanlines, string.Empty),
            ("sharp_bilinear", "pixel", N64Loc.T("FilterSharpBilinear"), N64Loc.T("FilterSharpBilinearDesc"), StormVideoFilter.SharpBilinear, string.Empty),
            ("fsr1", "upscale", N64Loc.T("FilterFsr1"), N64Loc.T("FilterFsr1Desc"), StormVideoFilter.Fsr1, string.Empty),
            ("fsr3", "upscale", N64Loc.T("FilterFsr3"), N64Loc.T("FilterFsr3Desc"), StormVideoFilter.Fsr3, string.Empty),
        };
        foreach (var sh in RetroArchSkslShaderEngine.DiscoverCatalogShaders())
        {
            if (catalogEntries.Any(e =>
                string.Equals(e.Id, sh.Id, StringComparison.OrdinalIgnoreCase) ||
                (!string.IsNullOrEmpty(e.CustomPath) && string.Equals(
                    RetroArchSkslShaderEngine.NormalizeShaderPath(e.CustomPath),
                    RetroArchSkslShaderEngine.NormalizeShaderPath(sh.FullPath),
                    StringComparison.OrdinalIgnoreCase))))
            {
                continue;
            }
            catalogEntries.Add((
                sh.Id,
                sh.Category,
                sh.Name,
                Path.GetFileName(sh.FullPath),
                StormVideoFilter.Nearest,
                sh.FullPath));
        }

        string? ResolveActiveShaderSelectionId()
        {
            string normStaged = RetroArchSkslShaderEngine.NormalizeShaderPath(stagedCustomShader);
            if (!string.IsNullOrWhiteSpace(normStaged))
            {
                var pathMatch = catalogEntries.FirstOrDefault(e =>
                    !string.IsNullOrWhiteSpace(e.CustomPath) &&
                    string.Equals(RetroArchSkslShaderEngine.NormalizeShaderPath(e.CustomPath), normStaged, StringComparison.OrdinalIgnoreCase));
                if (!string.IsNullOrEmpty(pathMatch.Id)) return pathMatch.Id;
                var idMatch = catalogEntries.FirstOrDefault(e =>
                    !string.IsNullOrWhiteSpace(e.CustomPath) &&
                    string.Equals(e.Id, stagedCustomShader.Trim(), StringComparison.OrdinalIgnoreCase));
                return string.IsNullOrEmpty(idMatch.Id) ? null : idMatch.Id;
            }
            var builtinMatch = catalogEntries.FirstOrDefault(e =>
                string.IsNullOrWhiteSpace(e.CustomPath) && e.Filter == stagedFilter);
            return string.IsNullOrEmpty(builtinMatch.Id) ? null : builtinMatch.Id;
        }

        void RefreshShaderGalleryUi()
        {
            string modeKey = StormShaderPreviewControl.ResolveModeFromPath(stagedCustomShader, stagedFilter.ToString());
            previewControl.SetPreviewState(modeKey, stagedCustomShader, shaderAccent);
            bool hasPending = stagedFilter != s.VideoFilter ||
                !string.Equals(RetroArchSkslShaderEngine.NormalizeShaderPath(stagedCustomShader), RetroArchSkslShaderEngine.NormalizeShaderPath(activeShaderPath), StringComparison.OrdinalIgnoreCase);
            applyShaderBtn.IsEnabled = hasPending;
            applyShaderBtn.Opacity = hasPending ? 1.0 : 0.48;
            cancelShaderBtn.IsEnabled = hasPending;
            cancelShaderBtn.Opacity = hasPending ? 1.0 : 0.48;

            string? activeEntryId = ResolveActiveShaderSelectionId();
            string stagedName = !string.IsNullOrEmpty(activeEntryId)
                ? (catalogEntries.FirstOrDefault(e => e.Id == activeEntryId).Title ?? stagedFilter.ToString())
                : (!string.IsNullOrWhiteSpace(stagedCustomShader) ? Path.GetFileName(stagedCustomShader) : stagedFilter.ToString());
            activeShaderLabel.Text = $"{N64Loc.T("SetVideoFilterLabel")} {stagedName}";

            catRow.Children.Clear();
            (string Key, string Label)[] cats =
            [
                ("all", N64Loc.T("ShaderCatAll")),
                ("handheld", N64Loc.T("ShaderCatHandheld")),
                ("crt", N64Loc.T("ShaderCatCrt")),
                ("pixel", N64Loc.T("ShaderCatPixel")),
                ("upscale", N64Loc.T("ShaderCatUpscale")),
                ("analog", N64Loc.T("ShaderCatAnalog")),
                ("custom", N64Loc.T("ShaderCatCustom")),
            ];
            foreach (var (catKey, catLabel) in cats)
            {
                bool sel = string.Equals(activeCategory, catKey, StringComparison.Ordinal);
                var pill = new Border
                {
                    Margin = new Thickness(0, 0, 6, 6),
                    Padding = new Thickness(10, 4),
                    CornerRadius = new CornerRadius(14),
                    Cursor = new Cursor(StandardCursorType.Hand),
                    Background = sel ? new SolidColorBrush(Color.FromArgb(48, shaderAccent.R, shaderAccent.G, shaderAccent.B)) : StormThemeBrushes.RowSurface,
                    BorderBrush = sel ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1),
                    Child = new TextBlock { Text = catLabel, FontSize = 11, FontWeight = sel ? FontWeight.Bold : FontWeight.Medium, Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText }
                };
                pill.PointerPressed += (_, _) => { activeCategory = catKey; RefreshShaderGalleryUi(); };
                catRow.Children.Add(pill);
            }

            shaderCardsHost.Children.Clear();
            string q = shaderQuery.Trim();
            foreach (var entry in catalogEntries)
            {
                if (activeCategory != "all" && !string.Equals(entry.Category, activeCategory, StringComparison.Ordinal)) continue;
                if (!string.IsNullOrEmpty(q) && !entry.Title.Contains(q, StringComparison.OrdinalIgnoreCase) && !entry.Desc.Contains(q, StringComparison.OrdinalIgnoreCase)) continue;
                bool selected = string.Equals(entry.Id, activeEntryId, StringComparison.Ordinal);
                var card = new Border
                {
                    Padding = new Thickness(10, 6),
                    CornerRadius = new CornerRadius(8),
                    Cursor = new Cursor(StandardCursorType.Hand),
                    Background = selected ? new SolidColorBrush(Color.FromArgb(36, shaderAccent.R, shaderAccent.G, shaderAccent.B)) : StormThemeBrushes.RowSurface,
                    BorderBrush = selected ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1),
                    Child = new StackPanel
                    {
                        Spacing = 2,
                        Children =
                        {
                            new TextBlock { Text = entry.Title, FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = selected ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.PrimaryText },
                            new TextBlock { Text = entry.Desc, FontSize = 10.5, Foreground = StormThemeBrushes.SecondaryText, TextTrimming = TextTrimming.CharacterEllipsis }
                        }
                    }
                };
                card.PointerPressed += (_, _) =>
                {
                    stagedCustomShader = entry.CustomPath;
                    stagedFilter = entry.Filter;
                    RefreshShaderGalleryUi();
                };
                shaderCardsHost.Children.Add(card);
            }
        }

        applyShaderBtn.Click += (_, _) =>
        {
            if (!applyShaderBtn.IsEnabled) return;
            var filterToApply = stagedFilter;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite && filterToApply == StormVideoFilter.Fsr3)
            {
                filterToApply = StormVideoFilter.Bilinear;
                _fsr3BlockedNotice = true;
            }
            else
            {
                _fsr3BlockedNotice = false;
            }
            s.VideoFilter = filterToApply;
            foreach (var ov in new[] { s.N64OverlayProfile, s.N64DdOverlayProfile, s.IqueOverlayProfile, s.Aleck64OverlayProfile })
            {
                ov.LcdFilter = filterToApply;
                ov.RetroArchShaderPath = stagedCustomShader;
            }
            StormN64UiState.Instance.NotifySkinOrOverlayChanged();
            CommitSave();
            Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
        };
        cancelShaderBtn.Click += (_, _) =>
        {
            if (!cancelShaderBtn.IsEnabled) return;
            stagedFilter = s.VideoFilter;
            stagedCustomShader = activeShaderPath;
            RefreshShaderGalleryUi();
        };
        shaderSearchBox.TextChanged += (_, _) =>
        {
            shaderQuery = shaderSearchBox.Text ?? string.Empty;
            RefreshShaderGalleryUi();
        };

        var applyRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
        applyRow.Children.Add(applyShaderBtn);
        applyRow.Children.Add(cancelShaderBtn);
        shaderPanel.Children.Add(catRow);
        shaderPanel.Children.Add(shaderSearchBox);
        shaderPanel.Children.Add(shaderScroll);
        shaderPanel.Children.Add(previewBox);
        shaderPanel.Children.Add(activeShaderLabel);
        shaderPanel.Children.Add(applyRow);
        RefreshShaderGalleryUi();
        p.Children.Add(shaderPanel);
    }

    private static string GetActiveRetroArchShaderPath(N64AppSettings s)
    {
        if (StormN64UiState.Instance.IsEmulationActive)
        {
            return s.GetOverlayProfileForPlatform(StormN64UiState.Instance.Emulator.ActivePlatform).RetroArchShaderPath ?? string.Empty;
        }
        foreach (var ov in new[] { s.N64OverlayProfile, s.N64DdOverlayProfile, s.IqueOverlayProfile, s.Aleck64OverlayProfile })
        {
            if (!string.IsNullOrWhiteSpace(ov.RetroArchShaderPath)) return ov.RetroArchShaderPath;
        }
        return string.Empty;
    }

    private static string FormatActiveFsrBanner(N64AppSettings s)
    {
        string baseText = s.VideoFilter == StormVideoFilter.Fsr3
            ? N64Loc.T("FsrInterlockActiveFsr3")
            : N64Loc.T("FsrInterlockActiveFsr1");
        string qualityLabel = N64Loc.T($"FsrQuality{Math.Clamp(s.FsrQualityMode, 0, 5)}");
        string summary = $"{baseText} | {qualityLabel} | {s.FsrSharpness}%";
        return s.FrameGeneration
            ? $"{summary} + {N64Loc.T("FsrInterlockFrameGenActive")}"
            : summary;
    }

    private Border BuildVideoInterlockBanner(N64AppSettings s, bool isLiteProfile, string activeShaderPath, bool canTuneFsr, out TextBlock? bannerText)
    {
        bannerText = null;
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath);
        Color borderColor;
        Color bgColor;
        IBrush textBrush;
        string message;
        string? actionLabel = null;
        Action? actionCallback = null;

        if (isLiteProfile)
        {
            borderColor = Color.Parse("#F59E0B");
            bgColor = Color.FromArgb(42, 245, 158, 11);
            textBrush = GetWarningTextBrush();
            message = N64Loc.T("FsrInterlockLiteBanner");
            actionLabel = N64Loc.T("FsrInterlockSwitchBalancedBtn");
            actionCallback = () =>
            {
                s.OptimizationProfile = StormOptimizationProfile.Balanced;
                s.RewindEnabled = true;
                _fsr3BlockedNotice = false;
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
            };
        }
        else if (hasCustomShader)
        {
            borderColor = Color.Parse("#F59E0B");
            bgColor = Color.FromArgb(42, 245, 158, 11);
            textBrush = GetWarningTextBrush();
            message = string.Format(N64Loc.T("FsrInterlockShaderBanner"), Path.GetFileName(activeShaderPath));
            actionLabel = N64Loc.T("FsrInterlockResetShaderBtn");
            actionCallback = () =>
            {
                if (StormN64UiState.Instance.IsEmulationActive)
                {
                    s.GetOverlayProfileForPlatform(StormN64UiState.Instance.Emulator.ActivePlatform).RetroArchShaderPath = string.Empty;
                }
                else
                {
                    foreach (var ov in new[] { s.N64OverlayProfile, s.N64DdOverlayProfile, s.IqueOverlayProfile, s.Aleck64OverlayProfile })
                        ov.RetroArchShaderPath = string.Empty;
                }
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
            };
        }
        else if (canTuneFsr)
        {
            borderColor = Color.Parse("#10B981");
            bgColor = Color.FromArgb(40, 16, 185, 129);
            textBrush = GetSuccessTextBrush();
            message = FormatActiveFsrBanner(s);
        }
        else
        {
            return new Border
            {
                Padding = new Thickness(12, 8),
                Margin = new Thickness(0, 2, 0, 4),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = N64Loc.T("FsrInterlockSelectFsrHint"),
                    FontSize = 11,
                    Foreground = StormThemeBrushes.SecondaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            };
        }

        var rowPanel = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12 };
        bannerText = new TextBlock
        {
            Text = message,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = textBrush,
            TextWrapping = TextWrapping.Wrap,
            VerticalAlignment = VerticalAlignment.Center
        };
        rowPanel.Children.Add(bannerText);
        if (!string.IsNullOrEmpty(actionLabel) && actionCallback != null)
        {
            var btn = new AuroraVolumetricButton
            {
                Height = 30,
                Padding = new Thickness(12, 0),
                VerticalAlignment = VerticalAlignment.Center
            };
            btn.Content = new TextBlock
            {
                Text = actionLabel,
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            };
            btn.Click += (_, _) => actionCallback();
            rowPanel.Children.Add(btn);
            Grid.SetColumn(btn, 1);
        }

        return new Border
        {
            Padding = new Thickness(12, 8),
            Margin = new Thickness(0, 2, 0, 4),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(bgColor),
            BorderBrush = new SolidColorBrush(borderColor),
            BorderThickness = new Thickness(1),
            Child = rowPanel
        };
    }

    private void BuildCoversBadgesTab(StackPanel p)
    {
        var s = StormN64UiState.Instance.Settings;
        var lib = StormN64UiState.Instance.Library;
        p.Children.Add(CreateSectionTitle(N64Loc.T("RomFoldersTitle")));
        p.Children.Add(BuildRomFoldersCard(s));
        p.Children.Add(CreateCheck(N64Loc.T("OptSgwDirectPlay"), s.DirectSgwLaunchEnabled, v => StormN64UiState.Instance.SetDirectSgwLaunchEnabled(v)));
        p.Children.Add(CreateSectionTitle(N64Loc.T("SecCoversTitle")));
        p.Children.Add(CreateCheck(N64Loc.T("OptLibretroCovers"), s.ShowLibretroCovers, v =>
        {
            s.ShowLibretroCovers = v;
            s.AutoFetchCovers = v;
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            if (v) _ = lib.PreloadAllMissingCoversAsync(s);
        }));
        p.Children.Add(CreateCheck(N64Loc.T("OptRaCovers"), s.ShowRaCovers, v =>
        {
            s.ShowRaCovers = v;
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            if (v) _ = lib.PreloadAllMissingCoversAsync(s);
        }));

        var covActions = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 4) };
        var fetchBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 10, 4) };
        fetchBtn.Content = new TextBlock { Text = N64Loc.T("BtnFetchCoversNow"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        fetchBtn.Click += (_, _) =>
        {
            if (!s.ShowLibretroCovers && !s.ShowRaCovers)
            {
                s.ShowLibretroCovers = true;
                s.AutoFetchCovers = true;
            }
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            CommitSave();
            _ = lib.PreloadAllMissingCoversAsync(s);
            StormN64UiState.Instance.NotifyStatus(N64Loc.T("SetDownloadingCovers"));
            LoadTab(_activeTabIndex);
        };
        covActions.Children.Add(fetchBtn);

        var clearBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 0, 4) };
        clearBtn.Content = new TextBlock { Text = N64Loc.T("BtnClearCoverCache"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        clearBtn.Click += (_, _) =>
        {
            int removed = lib.ClearCoverCache();
            StormN64UiState.Instance.NotifyStatus(N64Loc.Format("SetCoverCacheClearedFmt", removed));
            CommitSave();
        };
        covActions.Children.Add(clearBtn);
        p.Children.Add(covActions);

        p.Children.Add(CreateSectionTitle(N64Loc.T("SecBadgesTitle")));
        p.Children.Add(CreateCheck(N64Loc.T("OptRegionBadge"), s.ShowRegionBadge, v => s.ShowRegionBadge = v));
        p.Children.Add(CreateCheck(N64Loc.T("OptHardwareBadges"), s.ShowHardwareBadges, v => s.ShowHardwareBadges = v));
        p.Children.Add(CreateCheck(N64Loc.T("OptRaBadge"), s.ShowRaBadge, v => s.ShowRaBadge = v));
    }

    private void BuildMultiplayerTab(StackPanel p)
    {
        var s = StormN64UiState.Instance.Settings;
        var emu = StormN64UiState.Instance.Emulator;

        p.Children.Add(CreateSectionTitle(N64Loc.T("MpSectionTitle")));
        p.Children.Add(new TextBlock { Text = N64Loc.T("MpUiBannerDesc"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });
        string[] pakOptions = [N64Loc.T("PakNone"), N64Loc.T("PakMemPak"), N64Loc.T("PakRumble"), N64Loc.T("PakTransfer")];
        p.Children.Add(CreateCombo(N64Loc.Format("PakPortFmt", 1), pakOptions, Math.Clamp((int)s.Pak1, 0, 3), i => { s.Pak1 = (StormN64ControllerPak)i; emu.ApplySettings(s); }));
        p.Children.Add(CreateCombo(N64Loc.Format("PakPortFmt", 2), pakOptions, Math.Clamp((int)s.Pak2, 0, 3), i => { s.Pak2 = (StormN64ControllerPak)i; emu.ApplySettings(s); }));
        p.Children.Add(CreateCombo(N64Loc.Format("PakPortFmt", 3), pakOptions, Math.Clamp((int)s.Pak3, 0, 3), i => { s.Pak3 = (StormN64ControllerPak)i; emu.ApplySettings(s); }));
        p.Children.Add(CreateCombo(N64Loc.Format("PakPortFmt", 4), pakOptions, Math.Clamp((int)s.Pak4, 0, 3), i => { s.Pak4 = (StormN64ControllerPak)i; emu.ApplySettings(s); }));
        p.Children.Add(CreateCombo(N64Loc.T("SetN64ExpPak"), [N64Loc.T("SetN64Ram4Mb"), N64Loc.T("SetN64Ram8Mb")], s.EnableExpansionPak ? 1 : 0, i => { s.EnableExpansionPak = i == 1; emu.ApplySettings(s); }));

        var btnWrap = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 2) };
        var flipBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 8, 6) };
        flipBtn.Content = new TextBlock { Text = N64Loc.T("HudDdFlipBtn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        flipBtn.Click += (_, _) => { emu.Flip64ddDiskSide(); _mpFeedback = N64Loc.T("HudDdFlipDone"); LoadTab(_activeTabIndex); };
        btnWrap.Children.Add(flipBtn);

        var coinBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 0, 6) };
        coinBtn.Content = new TextBlock { Text = N64Loc.T("HudInsertCoinBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        coinBtn.Click += (_, _) => { emu.InsertCoin(0); _mpFeedback = N64Loc.T("HudInsertCoinDone"); LoadTab(_activeTabIndex); };
        btnWrap.Children.Add(coinBtn);
        p.Children.Add(btnWrap);

        if (!string.IsNullOrWhiteSpace(_mpFeedback))
        {
            p.Children.Add(new TextBlock { Text = _mpFeedback, FontSize = 11.5, Foreground = StormThemeBrushes.AccentSecondary, TextWrapping = TextWrapping.Wrap });
        }
    }

    private void BuildAudioTab(StackPanel p)
    {
        var s = StormN64UiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(N64Loc.T("AudSecDsp")));
        p.Children.Add(CreateCombo(N64Loc.T("AudHpLabel"), [N64Loc.T("AudHpOff"), N64Loc.T("AudHpAcc"), N64Loc.T("AudHpDc")], (int)s.AudioHighpassMode, i => s.AudioHighpassMode = (StormAudioHighpassMode)i));
        p.Children.Add(CreateCombo(N64Loc.T("AudInterpLabel"), [N64Loc.T("AudInterpNear"), N64Loc.T("AudInterpLin"), N64Loc.T("AudInterpHerm")], (int)s.AudioInterpMode, i => s.AudioInterpMode = (StormAudioInterpMode)i));
        p.Children.Add(CreateCheck(N64Loc.T("AudDrcLabel"), s.DynamicRateControl, v => s.DynamicRateControl = v));
        p.Children.Add(CreateCheck(N64Loc.T("AudMuteLabel"), s.AudioMuted, v => s.AudioMuted = v));
        p.Children.Add(CreateCheck(N64Loc.T("AudMuteFfLabel"), s.MuteAudioOnFastForward, v => s.MuteAudioOnFastForward = v));
        p.Children.Add(CreateSlider(N64Loc.T("AudMasterVolLabel"), 0.0, 2.0, s.MasterVolume, "x", v => s.MasterVolume = (float)v));

        var panoHeader = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 6, 0, 2) };
        var panoTitle = new TextBlock { Text = N64Loc.T("AudStereoPanoramaTitle"), FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, VerticalAlignment = VerticalAlignment.Center };
        var panoValue = new TextBlock
        {
            Text = s.AudioStereoPanorama <= 0 ? N64Loc.T("AudStereoPanoramaOff") : string.Format(N64Loc.T("AudStereoPanoramaLevelFmt"), s.AudioStereoPanorama),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center,
        };
        panoHeader.Children.Add(panoTitle);
        panoHeader.Children.Add(panoValue);
        Grid.SetColumn(panoValue, 1);
        var panoSlider = new AuroraVolumetricSlider
        {
            Minimum = 0,
            Maximum = 12,
            Height = 24,
            Value = Math.Clamp(s.AudioStereoPanorama, 0, 12),
            HorizontalAlignment = HorizontalAlignment.Stretch,
        };
        panoSlider.ValueChanged += (_, val) =>
        {
            int lvl = Math.Clamp((int)Math.Round(val), 0, 12);
            s.AudioStereoPanorama = lvl;
            panoValue.Text = lvl <= 0 ? N64Loc.T("AudStereoPanoramaOff") : string.Format(N64Loc.T("AudStereoPanoramaLevelFmt"), lvl);
            StormN64UiState.Instance.Emulator.SetStereoPanoramaLevel(lvl);
            ScheduleDebouncedSave();
        };
        p.Children.Add(new StackPanel { Spacing = 2, Children = { panoHeader, panoSlider } });

        string[] chLabels = [N64Loc.T("AudCh1"), N64Loc.T("AudCh2"), N64Loc.T("AudCh3"), N64Loc.T("AudCh4"), N64Loc.T("AudCh5"), N64Loc.T("AudCh6")];
        for (int i = 0; i < 6; i++)
        {
            int idx = i;
            p.Children.Add(CreateSlider(chLabels[idx], 0.0, 1.5, s.ChannelVolumes[idx], "x", v => s.ChannelVolumes[idx] = (float)v));
        }

        p.Children.Add(CreateCheck(N64Loc.T("AudUiSoundsLabel"), s.UiTactileAudioEnabled, v =>
        {
            s.UiTactileAudioEnabled = v;
            AuroraTactileFeedbackService.Instance.Enabled = v;
        }));
    }

    private void BuildSkinsSummaryTab(StackPanel p)
    {
        var s = StormN64UiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecSkins")));
        p.Children.Add(CreateCheck(N64Loc.T("SetSkinEnable3d"), s.ConsoleSkinEnabled, v => { s.ConsoleSkinEnabled = v; if (v) { s.GetOverlayProfileForPlatform(StormPlatform.None).BezelTheme = SystemBezelTheme.None; } StormN64UiState.Instance.NotifySkinOrOverlayChanged(); }));
        var platSelGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        platSelGrid.Children.Add(new TextBlock
        {
            Text = N64Loc.T("SetSecSkins"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center
        });
        var skinPlatCombo = new ComboBox
        {
            ItemTemplate = StormDropdownIcons.ItemTemplate,
            MinWidth = 230,
            Height = 34,
            CornerRadius = new CornerRadius(9),
            ItemsSource = new DropdownOptionItem[]
            {
                new("Nintendo 64", "ic_plat_n64.png"),
                new("Nintendo 64DD", "ic_plat_n64dd.png"),
                new("Nintendo iQue Player", "ic_plat_ique.png"),
                new("Seta Aleck 64", "ic_plat_aleck64.png")
            },
            SelectedIndex = Math.Clamp(_selectedSkinsPlatformIndex, 0, 3)
        };
        skinPlatCombo.SelectionChanged += (_, _) =>
        {
            if (skinPlatCombo.SelectedIndex < 0) return;
            _selectedSkinsPlatformIndex = Math.Clamp(skinPlatCombo.SelectedIndex, 0, 3);
            LoadTab(_activeTabIndex);
        };
        platSelGrid.Children.Add(skinPlatCombo);
        Grid.SetColumn(skinPlatCombo, 1);
        p.Children.Add(platSelGrid);

        if (_selectedSkinsPlatformIndex == 0)
        {
            p.Children.Add(CreateCombo("Nintendo 64:", Enum.GetValues<N64ConsoleSkin>().Select(k => k switch
            {
                N64ConsoleSkin.Charcoal => N64Loc.T("SkinN64Charcoal"),
                N64ConsoleSkin.FuntasticGrape => N64Loc.T("SkinN64FuntasticGrape"),
                N64ConsoleSkin.FuntasticIce => N64Loc.T("SkinN64FuntasticIce"),
                N64ConsoleSkin.FuntasticJungle => N64Loc.T("SkinN64FuntasticJungle"),
                N64ConsoleSkin.FuntasticFire => N64Loc.T("SkinN64FuntasticFire"),
                N64ConsoleSkin.FuntasticWatermelon => N64Loc.T("SkinN64FuntasticWatermelon"),
                N64ConsoleSkin.FuntasticSmoke => N64Loc.T("SkinN64FuntasticSmoke"),
                N64ConsoleSkin.PikachuBlue => N64Loc.T("SkinN64PikachuBlue"),
                N64ConsoleSkin.StormAurora => N64Loc.T("SkinN64StormAurora"),
                N64ConsoleSkin.StormStyle => N64Loc.T("SkinN64StormStyle"),
                _ => N64Loc.T("SkinNoneLabel"),
            }).ToArray(), (int)s.N64ConsoleSkin, i => { s.N64ConsoleSkin = (N64ConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormN64UiState.Instance.NotifySkinOrOverlayChanged(); }));
        }
        else if (_selectedSkinsPlatformIndex == 1)
        {
            p.Children.Add(CreateCombo("Nintendo 64DD:", Enum.GetValues<N64DdConsoleSkin>().Select(k => k switch
            {
                N64DdConsoleSkin.Charcoal => N64Loc.T("SkinN64DdCharcoal"),
                N64DdConsoleSkin.RandnetBlue => N64Loc.T("SkinN64DdRandnetBlue"),
                N64DdConsoleSkin.DevAmber => N64Loc.T("SkinN64DdDevAmber"),
                N64DdConsoleSkin.FZeroRed => N64Loc.T("SkinN64DdFzeroRed"),
                N64DdConsoleSkin.MarioArtist => N64Loc.T("SkinN64DdMarioArtist"),
                N64DdConsoleSkin.BrushedTitanium => N64Loc.T("SkinN64DdBrushedTitanium"),
                N64DdConsoleSkin.GoldEdition => N64Loc.T("SkinN64DdGoldEdition"),
                N64DdConsoleSkin.TransparentCrystal => N64Loc.T("SkinN64DdTransparentCrystal"),
                N64DdConsoleSkin.StormAurora => N64Loc.T("SkinN64DdStormAurora"),
                N64DdConsoleSkin.StormStyle => N64Loc.T("SkinN64DdStormStyle"),
                _ => N64Loc.T("SkinNoneLabel"),
            }).ToArray(), (int)s.N64DdConsoleSkin, i => { s.N64DdConsoleSkin = (N64DdConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormN64UiState.Instance.NotifySkinOrOverlayChanged(); }));
        }
        else if (_selectedSkinsPlatformIndex == 2)
        {
            p.Children.Add(CreateCombo("Nintendo iQue Player:", Enum.GetValues<IqueConsoleSkin>().Select(k => k switch
            {
                IqueConsoleSkin.ClassicSlate => N64Loc.T("SkinIqueClassicSlate"),
                IqueConsoleSkin.GlacierWhite => N64Loc.T("SkinIqueGlacierWhite"),
                IqueConsoleSkin.JadeEmerald => N64Loc.T("SkinIqueJadeEmerald"),
                IqueConsoleSkin.CrimsonDragon => N64Loc.T("SkinIqueCrimsonDragon"),
                IqueConsoleSkin.CobaltBlue => N64Loc.T("SkinIqueCobaltBlue"),
                IqueConsoleSkin.CarbonPro => N64Loc.T("SkinIqueCarbonPro"),
                IqueConsoleSkin.GoldEdition => N64Loc.T("SkinIqueGoldEdition"),
                IqueConsoleSkin.TransparentCrystal => N64Loc.T("SkinIqueTransparentCrystal"),
                IqueConsoleSkin.StormAurora => N64Loc.T("SkinIqueStormAurora"),
                IqueConsoleSkin.StormStyle => N64Loc.T("SkinIqueStormStyle"),
                _ => N64Loc.T("SkinNoneLabel"),
            }).ToArray(), (int)s.IqueConsoleSkin, i => { s.IqueConsoleSkin = (IqueConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormN64UiState.Instance.NotifySkinOrOverlayChanged(); }));
        }
        else
        {
            p.Children.Add(CreateCombo("Seta Aleck 64:", Enum.GetValues<Aleck64ConsoleSkin>().Select(k => k switch
            {
                Aleck64ConsoleSkin.ArcadeRed => N64Loc.T("SkinAleck64ArcadeRed"),
                Aleck64ConsoleSkin.CyberNavy => N64Loc.T("SkinAleck64CyberNavy"),
                Aleck64ConsoleSkin.NeoSteel => N64Loc.T("SkinAleck64NeoSteel"),
                Aleck64ConsoleSkin.AmberCrt => N64Loc.T("SkinAleck64AmberCrt"),
                Aleck64ConsoleSkin.EmeraldCab => N64Loc.T("SkinAleck64EmeraldCab"),
                Aleck64ConsoleSkin.MidnightBlack => N64Loc.T("SkinAleck64MidnightBlack"),
                Aleck64ConsoleSkin.GoldEdition => N64Loc.T("SkinAleck64GoldEdition"),
                Aleck64ConsoleSkin.TransparentCrystal => N64Loc.T("SkinAleck64TransparentCrystal"),
                Aleck64ConsoleSkin.StormAurora => N64Loc.T("SkinAleck64StormAurora"),
                Aleck64ConsoleSkin.StormStyle => N64Loc.T("SkinAleck64StormStyle"),
                _ => N64Loc.T("SkinNoneLabel"),
            }).ToArray(), (int)s.Aleck64ConsoleSkin, i => { s.Aleck64ConsoleSkin = (Aleck64ConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormN64UiState.Instance.NotifySkinOrOverlayChanged(); }));
        }
        p.Children.Add(CreateCheck(N64Loc.T("SetSkinDimLabel"), s.SkinNightDimming, v => { s.SkinNightDimming = v; StormN64UiState.Instance.NotifySkinOrOverlayChanged(); }));

        p.Children.Add(CreateSectionTitle(N64Loc.T("BezelSectionTitle")));
        string[] bezelNames =
        [
            N64Loc.T("BezelStyleNone"),
            N64Loc.T("BezelStyleHardwareArt"),
            N64Loc.T("BezelStyleCartridge"),
            N64Loc.T("BezelStyleSuperBorder"),
            N64Loc.T("BezelStyleCyberArcade"),
            N64Loc.T("BezelStyleMuseumDark"),
            N64Loc.T("BezelStyleRetroMagazine"),
            N64Loc.T("BezelStyleCustom")
        ];
        var activeProf = s.GetOverlayProfileForPlatform(StormN64UiState.Instance.Emulator.ActivePlatform == StormPlatform.None ? StormPlatform.N64 : StormN64UiState.Instance.Emulator.ActivePlatform);
        p.Children.Add(CreateCombo(N64Loc.T("BezelThemeLabel"), bezelNames, (int)activeProf.BezelTheme, i =>
        {
            var theme = (SystemBezelTheme)i;
            if (theme != SystemBezelTheme.None) { s.ConsoleSkinEnabled = false; }
            foreach (var plat in new[] { StormPlatform.N64, StormPlatform.N64DD, StormPlatform.Ique, StormPlatform.Aleck64 })
            {
                s.GetOverlayProfileForPlatform(plat).BezelTheme = theme;
            }
            StormN64UiState.Instance.NotifySkinOrOverlayChanged();
        }));

        var openStudioBtn = new AuroraVolumetricButton { IsHero = true, Height = 38, Padding = new Thickness(18, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 0) };
        openStudioBtn.Content = new TextBlock { Text = N64Loc.T("SetOpenStudioBtn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        openStudioBtn.Click += (_, _) => StormN64UiState.Instance.SetNavSection(NavSectionKind.SkinsAndOverlays);
        p.Children.Add(openStudioBtn);
    }

    private void BuildInputTab(StackPanel p)
    {
        var s = StormN64UiState.Instance.Settings;
        float[] rwSpeeds = [0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f];
        string[] rwLabels = ["0.5x", "1x", "1.5x", "2x", "3x", "4x"];
        int rwSelIdx = Array.FindIndex(rwSpeeds, x => Math.Abs(x - s.RewindSpeedMultiplier) < 0.08f);
        if (rwSelIdx < 0) rwSelIdx = 1;
        p.Children.Add(CreateCombo(N64Loc.T("SetRewindSpeedLabel"), rwLabels, rwSelIdx, i =>
        {
            s.RewindSpeedMultiplier = rwSpeeds[Math.Clamp(i, 0, rwSpeeds.Length - 1)];
            StormN64UiState.Instance.Emulator.ApplySettings(s);
        }));
        p.Children.Add(CreateSlider(N64Loc.T("SetFastForwardLabel"), 1, 8, s.FastForwardMultiplier, "x", v => s.FastForwardMultiplier = (float)v));
        p.Children.Add(CreateCombo(N64Loc.T("SetFfModeLabel"), [N64Loc.T("FfModeToggle"), N64Loc.T("FfModeHold")], string.Equals(s.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase) ? 1 : 0, i => s.FastForwardMode = i == 1 ? "hold" : "toggle"));
        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecKeyboard")));

        var grid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        _inputBindingsGrid = grid;
        (string Key, string Label)[] bindings =
        [
            ("Up", N64Loc.T("KeyUpLabel")),
            ("Down", N64Loc.T("KeyDownLabel")),
            ("Left", N64Loc.T("KeyLeftLabel")),
            ("Right", N64Loc.T("KeyRightLabel")),
            ("A", N64Loc.T("KeyALabel")),
            ("B", N64Loc.T("KeyBLabel")),
            ("Start", N64Loc.T("KeyStartLabel")),
            ("Z", "Z"),
            ("TurboA", N64Loc.T("KeyTurboALabel")),
            ("TurboB", N64Loc.T("KeyTurboBLabel")),
            ("DdFlip", N64Loc.T("HudDdFlipBtn")),
            ("DdEject", N64Loc.T("HudDdEjectBtn")),
            ("L", "L"),
            ("R", "R"),
            ("AleckCoin", N64Loc.T("HudInsertCoinBtn")),
            ("Power", N64Loc.T("KeyPowerLabel")),
            ("OpenMenu", N64Loc.T("KeyOpenMenu")),
            ("FastForward", N64Loc.T("KeyFfLabel")),
            ("HoldFastForward", N64Loc.T("KeyHoldFastForward")),
            ("ToggleTouchControls", N64Loc.T("KeyToggleTouch")),
            ("LockScreenView", N64Loc.T("KeyLockScreenView")),
            ("Rewind", N64Loc.T("KeyRewindLabel")),
            ("QuickSave", N64Loc.T("MenuQuickSave")),
            ("QuickLoad", N64Loc.T("MenuQuickLoad"))
        ];

        foreach (var b in bindings)
        {
            string currentKey = s.KeyBindings.TryGetValue(b.Key, out string? k) ? k : "-";
            bool listening = _listeningActionKey == b.Key;

            var row = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listening ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            rg.Children.Add(new TextBlock
            {
                Text = b.Label,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 8, 0)
            });

            var keyCap = Create3DPhysicalKeyBadge(listening ? N64Loc.T("SetPressKeyWait") : currentKey, listening);
            rg.Children.Add(keyCap);
            Grid.SetColumn(keyCap, 1);

            row.Child = rg;
            row.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _listeningActionKey = b.Key;
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            grid.Children.Add(row);
        }
        p.Children.Add(grid);

        var resetKeysBtn = new AuroraVolumetricButton { Height = 32, Width = 240, HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 4) };
        resetKeysBtn.Content = new TextBlock { Text = N64Loc.T("SetResetKeysDefaultBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetKeysBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            var defaults = new N64AppSettings().KeyBindings;
            s.KeyBindings.Clear();
            foreach (var kv in defaults) s.KeyBindings[kv.Key] = kv.Value;
            _listeningActionKey = null;
            CommitSave(showBanner: true);
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(resetKeysBtn);

        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecXinput")));
        var gpSvc = StormN64UiState.Instance.Emulator.Gamepad;
        gpSvc.PollFullState(0u, s.XInputXYAsTurbo);
        gpSvc.PollFullState(1u, s.XInputXYAsTurbo);
        uint p1Idx = s.SwapPlayers12 ? 1u : 0u;
        uint p2Idx = s.SwapPlayers12 ? 0u : 1u;
        bool p1Conn = gpSvc.IsPlayerConnected(p1Idx);
        bool p2Conn = gpSvc.IsPlayerConnected(p2Idx);

        var portsGrid = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,8,*"),
            Margin = new Thickness(0, 4, 0, 6)
        };
        Border BuildPortStatusCard(int portSlot, string title, uint devIdx, bool connected, Color accent)
        {
            bool sel = _selectedInputPortTab == portSlot;
            var card = new Border
            {
                Padding = new Thickness(12, 9),
                CornerRadius = new CornerRadius(11),
                Background = sel ? new SolidColorBrush(Color.FromArgb(42, accent.R, accent.G, accent.B)) : StormThemeBrushes.RowSurface,
                BorderBrush = sel ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(sel ? 1.5 : 1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var st = new StackPanel { Spacing = 3 };
            var hdr = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            hdr.Children.Add(new TextBlock
            {
                Text = title,
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = sel ? new SolidColorBrush(accent) : StormThemeBrushes.PrimaryText
            });
            var tag = new Border
            {
                Padding = new Thickness(6, 1),
                CornerRadius = new CornerRadius(5),
                Background = new SolidColorBrush(Color.FromArgb(45, accent.R, accent.G, accent.B)),
                Child = new TextBlock { Text = $"{portSlot + 1}P", FontSize = 10, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(accent) }
            };
            hdr.Children.Add(tag);
            Grid.SetColumn(tag, 1);
            st.Children.Add(hdr);
            st.Children.Add(new TextBlock
            {
                Text = connected ? N64Loc.Format("GamepadConnectedFmt", devIdx + 1) : N64Loc.T("GamepadDisconnected"),
                FontSize = 10.5,
                Foreground = connected ? new SolidColorBrush(accent) : StormThemeBrushes.SecondaryText
            });
            card.Child = st;
            card.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _selectedInputPortTab = portSlot;
                ReloadActiveTabPreservingScroll();
            };
            return card;
        }
        var p1Card = BuildPortStatusCard(0, N64Loc.T("GamepadP1Label"), p1Idx, p1Conn, Color.Parse("#00E5FF"));
        var p2Card = BuildPortStatusCard(1, N64Loc.T("GamepadP2Label"), p2Idx, p2Conn, Color.Parse("#10B981"));
        portsGrid.Children.Add(p1Card);
        portsGrid.Children.Add(p2Card);
        Grid.SetColumn(p2Card, 2);
        p.Children.Add(portsGrid);

        var swapBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 0, 0, 6) };
        swapBtn.Content = new TextBlock { Text = N64Loc.T("GamepadSwapPlayers"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        swapBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            s.SwapPlayers12 = !s.SwapPlayers12;
            StormN64UiState.Instance.Emulator.ApplySettings(s);
            CommitSave(showBanner: true);
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(swapBtn);

        p.Children.Add(new TextBlock
        {
            Text = $"{N64Loc.T("SetXinputStatusLabel")} {(gpSvc.IsSupported ? N64Loc.T("SetXinputActive") : N64Loc.T("SetXinputUnavail"))}",
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        p.Children.Add(CreateCheck(N64Loc.T("SetXinputXyTurbo"), s.XInputXYAsTurbo, v => { s.XInputXYAsTurbo = v; StormN64UiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateSlider(N64Loc.T("SetTurboRateLabel"), 5, 30, s.TurboRateHz, "Hz", v => { s.TurboRateHz = (int)Math.Round(v); StormN64UiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateSlider(N64Loc.T("SetAnalogDeadzoneLabel"), 0, 35, s.AnalogDeadzonePercent, "%", v => { s.AnalogDeadzonePercent = Math.Clamp((int)Math.Round(v), 0, 35); StormN64UiState.Instance.Emulator.ApplySettings(s); }));

        p.Children.Add(CreateSectionTitle(N64Loc.T("SetRightStickSection")));
        string[] rsActionKeys = ["None", "Rewind", "FastForward", "QuickSave", "QuickLoad", "TurboA", "TurboB", "A", "B", "DiskFlip", "Coin"];
        string[] rsActionLabels =
        [
            N64Loc.T("RsActNone"),
            N64Loc.T("KeyRewindLabel"),
            N64Loc.T("KeyFfLabel"),
            N64Loc.T("MenuQuickSave"),
            N64Loc.T("MenuQuickLoad"),
            N64Loc.T("KeyTurboALabel"),
            N64Loc.T("KeyTurboBLabel"),
            N64Loc.T("KeyALabel"),
            N64Loc.T("KeyBLabel"),
            N64Loc.T("HudFdsFlipBtn"),
            N64Loc.T("HudInsertCoinBtn")
        ];
        p.Children.Add(CreateCombo(N64Loc.T("SetRsLeft"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickLeftAction)), i => { s.RightStickLeftAction = rsActionKeys[i]; N64SettingsStore.SyncRightStickDirectionToXInputHotkeys(s, "RS_LEFT", rsActionKeys[i]); StormN64UiState.Instance.Emulator.ApplySettings(s); Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll); }));
        p.Children.Add(CreateCombo(N64Loc.T("SetRsRight"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickRightAction)), i => { s.RightStickRightAction = rsActionKeys[i]; N64SettingsStore.SyncRightStickDirectionToXInputHotkeys(s, "RS_RIGHT", rsActionKeys[i]); StormN64UiState.Instance.Emulator.ApplySettings(s); Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll); }));
        p.Children.Add(CreateCombo(N64Loc.T("SetRsUp"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickUpAction)), i => { s.RightStickUpAction = rsActionKeys[i]; N64SettingsStore.SyncRightStickDirectionToXInputHotkeys(s, "RS_UP", rsActionKeys[i]); StormN64UiState.Instance.Emulator.ApplySettings(s); Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll); }));
        p.Children.Add(CreateCombo(N64Loc.T("SetRsDown"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickDownAction)), i => { s.RightStickDownAction = rsActionKeys[i]; N64SettingsStore.SyncRightStickDirectionToXInputHotkeys(s, "RS_DOWN", rsActionKeys[i]); StormN64UiState.Instance.Emulator.ApplySettings(s); Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll); }));

        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecXinputHotkeys")));
        s.XInputHotkeyBindings ??= N64SettingsStore.CreateDefaultXInputHotkeyBindings(seedSnesRightStickDefaults: false);
        var xGrid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        _xinputHotkeysGrid = xGrid;
        (string Key, string Label)[] gpHotkeys =
        [
            ("OpenMenu", N64Loc.T("KeyOpenMenu")),
            ("FastForward", N64Loc.T("KeyFfLabel")),
            ("HoldFastForward", N64Loc.T("KeyHoldFastForward")),
            ("Rewind", N64Loc.T("KeyRewindLabel")),
            ("QuickSave", N64Loc.T("MenuQuickSave")),
            ("QuickLoad", N64Loc.T("MenuQuickLoad")),
            ("SlotPrev", N64Loc.T("KeySlotPrevLabel")),
            ("SlotNext", N64Loc.T("KeySlotNextLabel")),
            ("Screenshot", N64Loc.T("HudScreenshotBtn")),
            ("Reset", N64Loc.T("MenuReset")),
            ("ToggleTouchControls", N64Loc.T("KeyToggleTouch")),
            ("LockScreenView", N64Loc.T("KeyLockScreenView")),
            ("ShowFps", N64Loc.T("SetShowFpsOverlayChk")),
            ("Mute", N64Loc.T("AudMuteLabel")),
            ("VolumeUp", N64Loc.T("KeyVolUpLabel")),
            ("VolumeDown", N64Loc.T("KeyVolDownLabel"))
        ];

        foreach (var hk in gpHotkeys)
        {
            string currentTok = s.XInputHotkeyBindings.TryGetValue(hk.Key, out string? tok) ? tok : string.Empty;
            bool listening = _listeningXInputHotkeyAction == hk.Key;

            var row = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listening ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            rg.Children.Add(new TextBlock
            {
                Text = hk.Label,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 8, 0)
            });

            var cap = Create3DPhysicalKeyBadge(
                listening ? N64Loc.T("SetPressGamepadWait") : XInputGamepadService.FormatTokenDisplay(currentTok),
                listening);
            rg.Children.Add(cap);
            Grid.SetColumn(cap, 1);

            row.Child = rg;
            row.PointerPressed += (_, ev) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                if (ev.GetCurrentPoint(row).Properties.IsRightButtonPressed)
                {
                    StopXInputCapture();
                    s.XInputHotkeyBindings[hk.Key] = string.Empty;
                    N64SettingsStore.SyncXInputTokenToRightStick(s, hk.Key, string.Empty, "None");
                    CommitSave(showBanner: true);
                    ReloadActiveTabPreservingScroll();
                    return;
                }
                _listeningActionKey = null;
                StartXInputCapture(hk.Key);
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            xGrid.Children.Add(row);
        }
        p.Children.Add(xGrid);

        var resetGpHotkeysBtn = new AuroraVolumetricButton { Height = 32, Width = 260, HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 4) };
        resetGpHotkeysBtn.Content = new TextBlock { Text = N64Loc.T("SetResetGamepadHotkeysBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetGpHotkeysBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StopXInputCapture();
            s.XInputHotkeyBindings = N64SettingsStore.CreateDefaultXInputHotkeyBindings(seedSnesRightStickDefaults: false);
            s.RightStickLeftAction = "CLeft";
            s.RightStickRightAction = "CRight";
            s.RightStickUpAction = "CUp";
            s.RightStickDownAction = "CDown";
            CommitSave(showBanner: true);
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(resetGpHotkeysBtn);
    }

    private static Border Create3DPhysicalKeyBadge(string keyName, bool highlighted)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        bool isDark = StormThemeBrushes.IsDark;

        Color topColor = highlighted
            ? accent
            : (isDark ? Color.Parse("#334155") : Color.Parse("#F8FAFC"));
        Color bottomColor = highlighted
            ? Color.FromArgb(200, accent.R, accent.G, accent.B)
            : (isDark ? Color.Parse("#1E293B") : Color.Parse("#E2E8F0"));
        IBrush borderBrush = highlighted
            ? new SolidColorBrush(Colors.White)
            : (isDark
                ? new SolidColorBrush(Color.FromArgb(140, 255, 255, 255))
                : new SolidColorBrush(Color.Parse("#94A3B8")));
        IBrush textBrush = (highlighted || isDark)
            ? Brushes.White
            : new SolidColorBrush(Color.Parse("#0F172A"));
        Color shadowColor = isDark
            ? Color.FromArgb(120, 0, 0, 0)
            : Color.FromArgb(45, 15, 23, 42);

        return new Border
        {
            MinWidth = 68,
            Height = 28,
            Padding = new Thickness(10, 2),
            CornerRadius = new CornerRadius(7),
            Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(0, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(topColor, 0.0),
                    new GradientStop(bottomColor, 1.0)
                }
            },
            BorderBrush = borderBrush,
            BorderThickness = new Thickness(1, 1, 1, 3),
            BoxShadow = new BoxShadows(new BoxShadow { OffsetX = 0, OffsetY = 2, Blur = 5, Color = shadowColor }),
            Child = new TextBlock
            {
                Text = keyName,
                FontSize = 11,
                FontWeight = FontWeight.Bold,
                FontFamily = new FontFamily("Consolas, Cascadia Mono, monospace"),
                Foreground = textBrush,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        };
    }

    private void StartXInputCapture(string actionKey)
    {
        StopXInputCapture();
        _listeningXInputHotkeyAction = actionKey;
        var gpSvc = StormN64UiState.Instance.Emulator.Gamepad;
        _xinputCaptureBaseline = gpSvc.PollFullState(false);
        _xinputCaptureTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(30) };
        _xinputCaptureTimer.Tick += (_, _) =>
        {
            if (string.IsNullOrWhiteSpace(_listeningXInputHotkeyAction))
            {
                StopXInputCapture();
                return;
            }
            var cur = gpSvc.PollFullState(false);
            if (!gpSvc.IsConnected) return;
            if (XInputGamepadService.TryDetectCapturedToken(cur, _xinputCaptureBaseline, out string tok))
            {
                string targetAct = _listeningXInputHotkeyAction;
                StopXInputCapture();
                var settings = StormN64UiState.Instance.Settings;
                settings.XInputHotkeyBindings ??= N64SettingsStore.CreateDefaultXInputHotkeyBindings(seedSnesRightStickDefaults: false);
                settings.XInputHotkeyBindings[targetAct] = tok;
                N64SettingsStore.SyncXInputTokenToRightStick(settings, targetAct, tok, "None");
                CommitSave(showBanner: true);
                LoadTab(_activeTabIndex, preserveScroll: true);
            }
        };
        _xinputCaptureTimer.Start();
    }

    private void StopXInputCapture()
    {
        _listeningXInputHotkeyAction = null;
        if (_xinputCaptureTimer != null)
        {
            _xinputCaptureTimer.Stop();
            _xinputCaptureTimer = null;
        }
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        StopXInputCapture();
        base.OnDetachedFromVisualTree(e);
    }

    private void OnKeyCaptureKeyDown(object? sender, KeyEventArgs e)
    {
        if (!string.IsNullOrWhiteSpace(_listeningXInputHotkeyAction) && e.Key == Key.Escape)
        {
            StopXInputCapture();
            e.Handled = true;
            LoadTab(_activeTabIndex, preserveScroll: true);
            return;
        }
        if (string.IsNullOrWhiteSpace(_listeningActionKey)) return;
        if (e.Key != Key.Escape)
        {
            StormN64UiState.Instance.Settings.KeyBindings[_listeningActionKey] = e.Key.ToString();
            CommitSave();
        }
        _listeningActionKey = null;
        e.Handled = true;
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    private void BuildRaTab(StackPanel p)
    {
        var s = StormN64UiState.Instance.Settings;
        var ra = StormN64UiState.Instance.RetroAchievements;
        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecRaAccount")));

        var statusBanner = new Border
        {
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(10),
            Background = ra.IsLoggedIn
                ? new SolidColorBrush(Color.FromArgb(40, 16, 185, 129))
                : StormThemeBrushes.RowSurface,
            BorderBrush = ra.IsLoggedIn ? new SolidColorBrush(Color.Parse("#10B981")) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var statusCol = new StackPanel { Spacing = 4 };
        var statusTitle = new TextBlock
        {
            Text = ra.IsLoggedIn ? N64Loc.Format("RaUiConnectedFmt", ra.Username) : N64Loc.T("SetRaNotLinked"),
            FontSize = 13.5,
            FontWeight = FontWeight.Bold,
            Foreground = ra.IsLoggedIn ? GetSuccessTextBrush() : StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap
        };
        var statusSub = new TextBlock
        {
            Text = ra.IsLoggedIn
                ? $"Hardcore: {ra.Points} {N64Loc.T("UnitPts")}  |  Casual: {ra.SoftcorePoints} {N64Loc.T("UnitPts")}{(ra.Rank > 0 ? $"  |  {N64Loc.T("SetRaRankWord")} #{ra.Rank}" : "")}"
                : N64Loc.T("SetRaLoginDesc"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        };
        statusCol.Children.Add(statusTitle);
        statusCol.Children.Add(statusSub);
        statusBanner.Child = statusCol;
        p.Children.Add(statusBanner);

        p.Children.Add(CreateTextRow(N64Loc.T("SetRaUserLabel"), s.RetroAchievementsUsername, t => s.RetroAchievementsUsername = t));

        var passGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,210"), Margin = new Thickness(0, 4) };
        passGrid.Children.Add(new TextBlock
        {
            Text = N64Loc.T("SetRaPassLabel"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var passBox = new TextBox { PlaceholderText = N64Loc.T("SetRaPassHint"), PasswordChar = '*', Height = 32, MinWidth = 0 };
        passGrid.Children.Add(passBox);
        Grid.SetColumn(passBox, 1);
        p.Children.Add(passGrid);

        var statusTxt = new TextBlock { Text = ra.LastStatusMessage, FontSize = 11.5, Foreground = StormThemeBrushes.AccentSecondary, TextWrapping = TextWrapping.Wrap };

        var btnRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10, Margin = new Thickness(0, 4) };

        var loginBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(16, 0) };
        loginBtn.Content = new TextBlock { Text = N64Loc.T("SetRaBtnSignIn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        loginBtn.Click += async (_, _) =>
        {
            statusTxt.Text = N64Loc.T("SetRaAuthorizing");
            var res = await ra.LoginAsync(s.RetroAchievementsUsername, passBox.Text ?? string.Empty);
            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (res.Success)
                {
                    s.RetroAchievementsUsername = ra.Username;
                    s.RetroAchievementsToken = ra.Token;
                    s.RetroAchievementsPoints = ra.Points;
                    s.RetroAchievementsSoftcorePoints = ra.SoftcorePoints;
                    s.RetroAchievementsRank = ra.Rank;
                    StormN64UiState.Instance.Library.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
                    CommitSave(true);
                    LoadTab(_activeTabIndex);
                }
                else
                {
                    statusTxt.Text = res.Message;
                }
            });
        };
        btnRow.Children.Add(loginBtn);

        if (ra.IsLoggedIn)
        {
            var logoutBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0) };
            logoutBtn.Content = new TextBlock { Text = N64Loc.T("SetRaBtnSignOut"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = GetDangerTextBrush(), HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
            logoutBtn.Click += (_, _) =>
            {
                ra.Logout();
                s.RetroAchievementsUsername = string.Empty;
                s.RetroAchievementsToken = string.Empty;
                s.RetroAchievementsPoints = 0;
                s.RetroAchievementsSoftcorePoints = 0;
                s.RetroAchievementsRank = 0;
                StormN64UiState.Instance.Library.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, string.Empty, string.Empty);
                CommitSave(true);
                LoadTab(_activeTabIndex);
            };
            btnRow.Children.Add(logoutBtn);
        }

        p.Children.Add(btnRow);

        p.Children.Add(statusTxt);

        var hcCheck = new AuroraNeonCheckBox
        {
            Label = N64Loc.T("SetRaHardcoreLong"),
            IsChecked = s.RetroAchievementsHardcoreMode,
            Margin = new Thickness(0, 2)
        };
        hcCheck.IsCheckedChanged += (_, v) =>
        {
            if (StormN64UiState.Instance.IsEmulationActive && v && !StormN64UiState.Instance.Emulator.IsHardcoreMode)
            {
                _pendingHardcoreConfirm = true;
                LoadTab(_activeTabIndex);
                return;
            }
            _pendingHardcoreConfirm = false;
            StormN64UiState.Instance.SetHardcoreModeFromUi(v);
            LoadTab(_activeTabIndex);
        };
        p.Children.Add(hcCheck);

        if (_pendingHardcoreConfirm && StormN64UiState.Instance.IsEmulationActive)
        {
            var confirmCard = new Border
            {
                Padding = new Thickness(12, 9),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.FromArgb(45, 245, 158, 11)),
                BorderBrush = new SolidColorBrush(Color.Parse("#F59E0B")),
                BorderThickness = new Thickness(1)
            };
            var cCol = new StackPanel { Spacing = 8 };
            cCol.Children.Add(new TextBlock
            {
                Text = N64Loc.T("SetRaConfirmTitleMsg"),
                FontSize = 11.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap
            });
            var cBtns = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
            var okBtn = new AuroraVolumetricButton { IsHero = true, Height = 30, Padding = new Thickness(12, 0) };
            okBtn.Content = new TextBlock { Text = N64Loc.T("SetBtnConfirmRestart"), FontSize = 11, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
            okBtn.Click += (_, _) =>
            {
                _pendingHardcoreConfirm = false;
                StormN64UiState.Instance.SetHardcoreModeFromUi(true);
                LoadTab(_activeTabIndex);
            };
            var cancelBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0) };
            cancelBtn.Content = new TextBlock { Text = N64Loc.T("ActionCancel"), FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
            cancelBtn.Click += (_, _) =>
            {
                _pendingHardcoreConfirm = false;
                LoadTab(_activeTabIndex);
            };
            cBtns.Children.Add(okBtn);
            cBtns.Children.Add(cancelBtn);
            cCol.Children.Add(cBtns);
            confirmCard.Child = cCol;
            p.Children.Add(confirmCard);
        }

        bool isHardcore = s.RetroAchievementsHardcoreMode;
        var rpCheck = CreateCheck(N64Loc.T("SetRaRichPres"), isHardcore || s.RetroAchievementsRichPresence, v => s.RetroAchievementsRichPresence = v);
        rpCheck.IsEnabled = !isHardcore;
        rpCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(rpCheck);
        p.Children.Add(CreateCheck(N64Loc.T("SetRaEnableChk"), s.RetroAchievementsEnabled, v => s.RetroAchievementsEnabled = v));
        p.Children.Add(CreateCheck(N64Loc.T("SetRaEncoreChk"), s.RetroAchievementsEncoreMode, v => s.RetroAchievementsEncoreMode = v));
        var unoffCheck = CreateCheck(N64Loc.T("SetRaUnofficialChk"), !isHardcore && s.RetroAchievementsUnofficial, v => s.RetroAchievementsUnofficial = v);
        unoffCheck.IsEnabled = !isHardcore;
        unoffCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(unoffCheck);
        p.Children.Add(CreateCheck(N64Loc.T("SetRaNotifPopupsChk"), s.RetroAchievementsNotifications, v => s.RetroAchievementsNotifications = v));
        var lbCheck = CreateCheck(N64Loc.T("SetRaLbEvalChk"), isHardcore || s.RetroAchievementsLeaderboards, v => s.RetroAchievementsLeaderboards = v);
        lbCheck.IsEnabled = !isHardcore;
        lbCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(lbCheck);
        p.Children.Add(CreateCheck(N64Loc.T("SetRaLbPopupsChk"), s.RetroAchievementsShowLeaderboardPopups, v => s.RetroAchievementsShowLeaderboardPopups = v));
        p.Children.Add(CreateCheck(N64Loc.T("SetRaChallengeIndChk"), s.RetroAchievementsProgressIndicators, v => { s.RetroAchievementsProgressIndicators = v; s.RetroAchievementsChallengeIndicators = v; }));

        var testBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 0) };
        testBtn.Content = new TextBlock { Text = N64Loc.T("RaTestConn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        testBtn.Click += async (_, _) =>
        {
            statusTxt.Text = N64Loc.T("RaUiTestingServer");
            var (ok, _, details) = await ra.TestConnectionAsync();
            await Dispatcher.UIThread.InvokeAsync(() => statusTxt.Text = (ok ? "[OK] " : "[FAIL] ") + details);
        };
        p.Children.Add(testBtn);
    }

    private void BuildThemesTab(StackPanel p)
    {
        var s = StormN64UiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecThemes9")));

        (string Id, string Title, string Sub)[] themes =
        [
            ("MIDNIGHT", "STORM MIDNIGHT", N64Loc.T("ThemeSubMidnight")),
            ("NIGHT", "STORM NIGHT", N64Loc.T("ThemeSubNight")),
            ("DARK", "STORM DARK", N64Loc.T("ThemeSubDark")),
            ("DAY", "STORM DAY", N64Loc.T("ThemeSubDay")),
            ("FANTASY", "STORM FANTASY", N64Loc.T("ThemeSubFantasy")),
            ("CYBERPUNK", "STORM CYBERPUNK", N64Loc.T("ThemeSubCyberpunk")),
            ("WARHAMMER 40K", "STORM WARHAMMER 40K", N64Loc.T("ThemeSubWh40k")),
            ("ELEMENTAL", "STORM ELEMENTAL", N64Loc.T("ThemeSubElemental")),
            ("STORM", "STORM AURORA", N64Loc.T("ThemeSubStorm"))
        ];

        var themesGrid = new UniformGrid { Columns = 3 };
        foreach (var t in themes)
        {
            bool sel = string.Equals(AuroraThemeManager.Instance.CurrentTheme.Id, t.Id, StringComparison.OrdinalIgnoreCase);
            var btn = new Button
            {
                Margin = new Thickness(4),
                Padding = new Thickness(8, 6),
                Background = sel ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = sel ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(8),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center
            };
            var st = new StackPanel { Spacing = 2, HorizontalAlignment = HorizontalAlignment.Center };
            st.Children.Add(new TextBlock { Text = t.Title, FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis });
            st.Children.Add(new TextBlock { Text = t.Sub, FontSize = 9.5, Foreground = StormThemeBrushes.SecondaryText, HorizontalAlignment = HorizontalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis });
            btn.Content = st;
            btn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.Theme = t.Id;
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(t.Id);
            };
            themesGrid.Children.Add(btn);
        }
        p.Children.Add(themesGrid);

        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecAccents13")));
        var accentsWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        foreach (var kind in Enum.GetValues<AuroraAccentKind>())
        {
            var (swatchColor, _) = AuroraThemeManager.ResolveAccentColors(AuroraThemeManager.Instance.CurrentTheme, kind);
            bool activeAccent = AuroraThemeManager.Instance.CurrentAccentOverride == kind;
            var swatchBtn = new Button
            {
                Margin = new Thickness(0, 0, 6, 6),
                Padding = new Thickness(8, 5),
                CornerRadius = new CornerRadius(8),
                Background = activeAccent ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeAccent ? new SolidColorBrush(swatchColor) : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
            row.Children.Add(new Border { Width = 12, Height = 12, CornerRadius = new CornerRadius(6), Background = new SolidColorBrush(swatchColor) });
            row.Children.Add(new TextBlock { Text = kind == AuroraAccentKind.DefaultThemeAccent ? N64Loc.T("SetAccentByTheme") : kind.ToString(), FontSize = 10.5, Foreground = StormThemeBrushes.PrimaryText });
            swatchBtn.Content = row;
            swatchBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.AccentName = kind.ToString();
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(AuroraThemeManager.Instance.CurrentTheme.Id, kind);
            };
            accentsWrap.Children.Add(swatchBtn);
        }
        p.Children.Add(accentsWrap);

        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecFonts10")));
        var fontsGrid = new UniformGrid { Columns = 2 };
        foreach (var preset in Enum.GetValues<AuroraTypographyPreset>())
        {
            bool activeFont = AuroraThemeManager.Instance.CurrentTypography == preset;
            var fBtn = new Button
            {
                Margin = new Thickness(3),
                Padding = new Thickness(8, 5),
                CornerRadius = new CornerRadius(6),
                Background = activeFont ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeFont ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center,
                Content = new TextBlock { Text = preset.ToString(), FontSize = 11, FontFamily = AuroraThemeManager.ResolveFontFamily(preset), Foreground = StormThemeBrushes.PrimaryText }
            };
            fBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.TypographyName = preset.ToString();
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(AuroraThemeManager.Instance.CurrentTheme.Id, null, preset);
            };
            fontsGrid.Children.Add(fBtn);
        }
        p.Children.Add(fontsGrid);

        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecLangUpdater")));
        var langGrid = new UniformGrid { Columns = 4 };
        foreach (var l in N64Loc.SupportedLanguages)
        {
            bool activeLang = string.Equals(N64Loc.CurrentLanguage, l.Code, StringComparison.OrdinalIgnoreCase);
            var lBtn = new Button
            {
                Margin = new Thickness(3),
                Padding = new Thickness(6, 5),
                Background = activeLang ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeLang ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(6),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center
            };
            lBtn.Content = new TextBlock
            {
                Text = l.NativeName,
                FontSize = 11,
                FontWeight = activeLang ? FontWeight.Bold : FontWeight.Medium,
                HorizontalAlignment = HorizontalAlignment.Center,
                Foreground = StormThemeBrushes.PrimaryText
            };
            lBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                N64Loc.CurrentLanguage = l.Code;
                s.Language = l.Code;
                CommitSave();
                LoadTab(_activeTabIndex);
            };
            langGrid.Children.Add(lBtn);
        }
        p.Children.Add(langGrid);

        var updateCard = new Border
        {
            Padding = new Thickness(14, 12),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var uStack = new StackPanel { Spacing = 8 };
        uStack.Children.Add(new TextBlock
        {
            Text = N64Loc.Format("SetUpdateMirrorStatusFmt", N64Loc.AppVersion),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            TextWrapping = TextWrapping.Wrap
        });
        uStack.Children.Add(CreateCheck(N64Loc.T("SetAutoCheckUpdatesChk"), s.AutoCheckUpdates, v => s.AutoCheckUpdates = v));
        uStack.Children.Add(CreateCombo(
            N64Loc.T("DefaultUpdateSourceSetting"),
            [N64Loc.T("UpdateSourceAsk"), "STORM GAMES WORLD", "GitHub"],
            Math.Clamp(s.DefaultUpdateSourceSetting, 0, 2),
            idx => s.DefaultUpdateSourceSetting = Math.Clamp(idx, 0, 2)));
        uStack.Children.Add(CreateCheck(N64Loc.T("AutoCheckGameUpdatesSetting"), s.AutoCheckGameUpdates, v =>
        {
            s.AutoCheckGameUpdates = v;
            if (v) _ = StormN64UiState.Instance.RefreshCatalogAndUpdatesAsync(forceRefresh: false);
        }));
        uStack.Children.Add(CreateCheck(N64Loc.T("SetCloseToTrayChk"), s.MinimizeToTrayOnClose, v => s.MinimizeToTrayOnClose = v));
        uStack.Children.Add(CreateCheck(N64Loc.T("SetShowTranslateBtnChk"), s.ShowTranslateButton, v => { s.ShowTranslateButton = v; StormN64UiState.Instance.NotifySkinOrOverlayChanged(); }));

        var updBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left };
        var updStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        updStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.UpdateRocket, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        updStack.Children.Add(new TextBlock { Text = N64Loc.T("SetBtnCheckUpdatesNow"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center });
        updBtn.Content = updStack;
        updBtn.Click += (_, _) => StormN64UiState.Instance.RequestUpdateCheck(true);
        uStack.Children.Add(updBtn);
        updateCard.Child = uStack;
        p.Children.Add(updateCard);

        p.Children.Add(CreateSectionTitle(N64Loc.T("SetSecAboutOpenSource")));
        var aboutCard = new Border
        {
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var aboutCol = new StackPanel { Spacing = 8 };
        aboutCol.Children.Add(new TextBlock
        {
            Text = N64Loc.Format("SetAboutMplDescFmt", N64Loc.AppVersion),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            TextWrapping = TextWrapping.Wrap
        });
        var (aboutVkVer, aboutGlVer) = SkiaLcdViewportControl.ProbeGraphicsApiVersions();
        aboutCol.Children.Add(new TextBlock
        {
            Text = $"{SkiaLcdViewportControl.ActiveRendererInfo} | {string.Format(N64Loc.T("RendererApiInfoFormat"), aboutVkVer, aboutGlVer)}",
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        var copyDiagBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0), HorizontalAlignment = HorizontalAlignment.Left };
        var copyDiagLbl = new TextBlock
        {
            Text = N64Loc.T("AboutDiagnosticsCopyBtn"),
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        copyDiagBtn.Content = copyDiagLbl;
        copyDiagBtn.Click += async (_, _) =>
        {
            string diag = string.Join("\n",
                $"App: STORM N64 {N64Loc.AppVersion}",
                $"OS: {Environment.OSVersion}",
                $"CPU Cores: {Environment.ProcessorCount} (64-bit: {Environment.Is64BitOperatingSystem})",
                $"Active Backend: {SkiaLcdViewportControl.ActiveRendererInfo}",
                $"Preferred Renderer: {(s.GraphicsBackend == 1 ? "Vulkan" : "OpenGL")}",
                $"Vulkan: {aboutVkVer} (min 1.1)",
                $"OpenGL: {aboutGlVer} (min 3.0)");
            var clip = TopLevel.GetTopLevel(this)?.Clipboard;
            if (clip != null)
            {
                await clip.SetTextAsync(diag);
                StormN64UiState.Instance.NotifyStatus(N64Loc.T("AboutDiagnosticsCopied"));
            }
        };
        aboutCol.Children.Add(copyDiagBtn);
        var linksWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        linksWrap.Children.Add(CreateExternalLinkBtn($"{N64Loc.T("PrivacyPolicyLink")} (PRIVACY_POLICY.md)", "https://github.com/ReiKatari/STORM_N64/blob/main/PRIVACY_POLICY.md"));
        linksWrap.Children.Add(CreateExternalLinkBtn($"{N64Loc.T("ThirdPartyLicensesLink")} (THIRD_PARTY_LICENSES.md)", "https://github.com/ReiKatari/STORM_N64/blob/main/THIRD_PARTY_LICENSES.md"));
        linksWrap.Children.Add(CreateExternalLinkBtn(N64Loc.T("SetGithubSourceBtn"), "https://github.com/ReiKatari/STORM_N64"));
        linksWrap.Children.Add(CreateExternalLinkBtn("STORM GAMES WORLD", "https://stormgamesworld.ru/programs?repo=STORM_N64"));
        aboutCol.Children.Add(linksWrap);
        aboutCard.Child = aboutCol;
        p.Children.Add(aboutCard);
    }

    private static AuroraVolumetricButton CreateExternalLinkBtn(string label, string url)
    {
        var btn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0), Margin = new Thickness(0, 0, 8, 6) };
        btn.Content = new TextBlock
        {
            Text = label,
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center
        };
        btn.Click += (_, _) =>
        {
            try
            {
                Process.Start(new ProcessStartInfo(url) { UseShellExecute = true });
            }
            catch { }
        };
        return btn;
    }

    private static TextBlock CreateSectionTitle(string title) => new()
    {
        Text = title.ToUpperInvariant(),
        FontSize = 11,
        FontWeight = FontWeight.Bold,
        Foreground = StormThemeBrushes.Accent,
        Margin = new Thickness(0, 6, 0, 2),
        TextWrapping = TextWrapping.Wrap
    };

    private Control CreateCheck(string label, bool initial, Action<bool> onChange, string? tooltip = null)
    {
        var cb = new AuroraNeonCheckBox { Label = label, IsChecked = initial, Margin = new Thickness(0, 2) };
        cb.IsCheckedChanged += (_, chk) =>
        {
            onChange(chk);
            CommitSave();
        };
        return StormTooltipHelper.Apply(cb, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
    }

    private static string FormatSliderLabel(string label, double value, string unit) =>
        unit == "%" ? $"{label} {value:0.##}%" : (string.IsNullOrEmpty(unit) ? $"{label} {value:0.##}" : $"{label} {value:0.##} {unit}");

    private Grid CreateSlider(string label, double min, double max, double initial, string unit, Action<double> onChange, Func<double, double>? quantize = null, string? tooltip = null)
    {
        double initVal = quantize != null ? quantize(initial) : initial;
        var g = new Grid { Margin = new Thickness(0, 4), RowDefinitions = new RowDefinitions("Auto,Auto") };
        var lbl = new TextBlock { Text = FormatSliderLabel(label, initVal, unit), FontSize = 11, Foreground = StormThemeBrushes.BodyText, TextWrapping = TextWrapping.Wrap };
        g.Children.Add(lbl);
        var slider = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(initVal, min, max), Height = 24 };
        slider.ValueChanged += (_, val) =>
        {
            double qv = quantize != null ? quantize(val) : val;
            lbl.Text = FormatSliderLabel(label, qv, unit);
            onChange(qv);
            ScheduleDebouncedSave();
        };
        StormTooltipHelper.Apply(slider, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        g.Children.Add(slider);
        Grid.SetRow(slider, 1);
        return StormTooltipHelper.Apply(g, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip);
    }

    private Grid CreateComboWithDesc(string label, string[] options, string[] descriptions, int selectedIndex, Action<int> onSelect, bool reloadAfter = false)
    {
        int clamped = Math.Clamp(selectedIndex, 0, Math.Max(0, options.Length - 1));
        var g = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            RowDefinitions = new RowDefinitions("Auto,Auto"),
            Margin = new Thickness(0, 4)
        };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var descText = new TextBlock
        {
            Text = clamped < descriptions.Length ? descriptions[clamped] : string.Empty,
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 2, 12, 2)
        };
        g.Children.Add(descText);
        Grid.SetRow(descText, 1);
        Grid.SetColumnSpan(descText, 2);

        var combo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 200,
            MaxWidth = 260,
            Width = 240,
            ItemsSource = options,
            SelectedIndex = clamped
        };
        string initTip = clamped < descriptions.Length && !string.IsNullOrWhiteSpace(descriptions[clamped]) ? descriptions[clamped] : label;
        StormTooltipHelper.Apply(combo, initTip, revealOnFocus: true);
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0)
            {
                int idx = combo.SelectedIndex;
                string nextDesc = idx < descriptions.Length ? descriptions[idx] : string.Empty;
                descText.Text = nextDesc;
                StormTooltipHelper.Apply(combo, !string.IsNullOrWhiteSpace(nextDesc) ? nextDesc : label);
                onSelect(idx);
                CommitSave();
                if (reloadAfter)
                {
                    Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
                }
            }
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private Grid CreateCombo(string label, string[] options, int selectedIndex, Action<int> onSelect, bool reloadAfter = false, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var combo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 200,
            MaxWidth = 260,
            Width = 240,
            ItemsSource = options,
            SelectedIndex = Math.Clamp(selectedIndex, 0, Math.Max(0, options.Length - 1))
        };
        StormTooltipHelper.Apply(combo, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0)
            {
                onSelect(combo.SelectedIndex);
                CommitSave();
                if (reloadAfter)
                {
                    Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
                }
            }
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return StormTooltipHelper.Apply(g, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip);
    }

    private Grid CreateTextRow(string label, string initial, Action<string> onChange, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var tb = new TextBox { Text = initial, HorizontalAlignment = HorizontalAlignment.Right, MinWidth = 200, MaxWidth = 260, Width = 240, Height = 30 };
        StormTooltipHelper.Apply(tb, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        tb.TextChanged += (_, _) =>
        {
            onChange(tb.Text ?? string.Empty);
            ScheduleDebouncedSave();
        };
        g.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        return g;
    }

    private Grid CreatePathRow(string label, string initial, string[] patterns, Action<string> onTextChange, Action<string> onPicked, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,210,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var tb = new TextBox { Text = initial, Height = 30, MinWidth = 0 };
        StormTooltipHelper.Apply(tb, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        tb.TextChanged += (_, _) => onTextChange(tb.Text ?? string.Empty);
        g.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        var btn = new Button
        {
            Content = "...",
            Foreground = StormThemeBrushes.PrimaryText,
            Width = 34,
            Height = 30,
            Margin = new Thickness(6, 0, 0, 0),
            Cursor = new Cursor(StandardCursorType.Hand),
            HorizontalContentAlignment = HorizontalAlignment.Center,
            VerticalContentAlignment = VerticalAlignment.Center
        };
        StormTooltipHelper.Apply(btn, label, revealOnFocus: true);
        btn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                Title = label,
                AllowMultiple = false,
                FileTypeFilter = [new FilePickerFileType(label) { Patterns = patterns }, FilePickerFileTypes.All]
            });
            string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
            if (!string.IsNullOrWhiteSpace(path))
            {
                tb.Text = path;
                onPicked(path);
            }
        };
        g.Children.Add(btn);
        Grid.SetColumn(btn, 2);
        return g;
    }
}
