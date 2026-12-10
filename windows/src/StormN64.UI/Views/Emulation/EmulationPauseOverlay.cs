// Copyright (c) 2026 STORM TEAM. All rights reserved.

// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormN64.Core.Configuration;
using StormN64.Core.Engine;
using StormN64.Core.Localization;
using StormN64.Core.Native;
using StormN64.Core.Paths;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Emulation;

/// <summary>
/// Full-featured In-Game Quick Pause & Tuning Overlay:
/// 10 Savestate Slots with Screenshot Thumbnails, Rewind, Fast-Forward 1x..8x,
/// Instant Skin/Overlay switcher, Video/Color Correction/DMG Palettes, 6-Channel Audio Mixer,
/// Cheats, Solar LUX 0..10, Gyro/Tilt/Rumble, STORM CORE Controls, IPS/UPS/BPS Patcher, Reset, Exit.
/// </summary>
public class EmulationPauseOverlay : Border
{
    private readonly StackPanel _bodyPanel;
    private readonly WrapPanel _tabBar;
    private readonly TextBlock _bannerGameTitle;
    private readonly TextBlock _bannerTelemetry;
    private readonly TextBlock _pausedBadgeLabel;
    private readonly TextBlock _resumeBtnLabel;
    private readonly List<TextBlock> _tabLabels = [];
    private readonly List<Border> _bottomPills = [];
    private readonly Border _bottomRewindBtn;
    private readonly TextBlock _bottomRewindLabel;
    private readonly TextBlock _bottomResetLabel;
    private readonly TextBlock _bottomExitLabel;
    private int _activeTab;
    private bool _pendingHardcoreConfirm;
    private bool _fsr3BlockedNotice;
    private DateTime _sessionOpenedUtc = DateTime.UtcNow;

    public event Action? ResumeRequested;
    public event Action? StopRequested;
    public event Action<int>? SaveSlotRequested;
    public event Action<int>? LoadSlotRequested;
    public event Action? RewindRequested;
    public event Action? ResetRequested;

    public EmulationPauseOverlay()
    {
        Background = new SolidColorBrush(Color.FromArgb(215, 8, 10, 18));
        HorizontalAlignment = HorizontalAlignment.Stretch;
        VerticalAlignment = VerticalAlignment.Stretch;
        Padding = new Thickness(24, 16);

        var card = new AuroraGlassCard
        {
            MaxWidth = 760,
            HorizontalAlignment = HorizontalAlignment.Stretch,
            VerticalAlignment = VerticalAlignment.Center,
            Padding = new Thickness(20, 16),
            SpotlightEnabled = true
        };

        var root = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto,*,Auto") };

        // STORM DS-Style Top Game Banner with PAUSED Badge + Live Telemetry
        var header = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12, Margin = new Thickness(0, 0, 0, 10) };
        var titleStack = new StackPanel { Spacing = 4 };
        var titleRow = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        _bannerGameTitle = new TextBlock { Text = "STORM N64", FontSize = 16, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 8, 2), TextWrapping = TextWrapping.Wrap };
        _pausedBadgeLabel = new TextBlock { Text = GbcaLoc.T("PauseBadge"), FontSize = 10, FontWeight = FontWeight.Black, Foreground = Brushes.White };
        var pausedBadge = new Border
        {
            CornerRadius = new CornerRadius(6),
            Background = new SolidColorBrush(Color.Parse("#EF4444")),
            Padding = new Thickness(8, 2),
            VerticalAlignment = VerticalAlignment.Center,
            Child = _pausedBadgeLabel
        };
        titleRow.Children.Add(_bannerGameTitle);
        titleRow.Children.Add(pausedBadge);
        titleStack.Children.Add(titleRow);
        _bannerTelemetry = new TextBlock { Text = GbcaLoc.T("PauseEscResume"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        titleStack.Children.Add(_bannerTelemetry);
        header.Children.Add(titleStack);

        var resumeBtn = new AuroraVolumetricButton { IsHero = true, Height = 36, MinWidth = 136, Padding = new Thickness(14, 0) };
        _resumeBtnLabel = new TextBlock { Text = GbcaLoc.T("PauseBtnResume"), FontSize = 12.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resumeBtn.Content = _resumeBtnLabel;
        resumeBtn.Click += (_, _) => ResumeRequested?.Invoke();
        header.Children.Add(resumeBtn);
        Grid.SetColumn(resumeBtn, 1);
        root.Children.Add(header);

        // Tabs (WrapPanel: ZERO horizontal scrolling!)
        _tabBar = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 0, 0, 10) };
        AddTab(0, GbcaLoc.T("PauseTabSlots"));
        AddTab(1, GbcaLoc.T("PauseTabSkins"));
        AddTab(2, GbcaLoc.T("PauseTabVideo"));
        AddTab(3, GbcaLoc.T("PauseTabAudio"));
        AddTab(4, GbcaLoc.T("PauseTabLink"));
        AddTab(5, GbcaLoc.T("PauseTabSensors"));
        AddTab(6, GbcaLoc.T("PauseTabRam"));
        AddTab(7, "RetroAchievements");
        root.Children.Add(_tabBar);
        Grid.SetRow(_tabBar, 1);

        var scroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 10, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto
        };
        _bodyPanel = new StackPanel { Spacing = 10 };
        scroll.Content = _bodyPanel;
        root.Children.Add(scroll);
        Grid.SetRow(scroll, 2);

        // Bottom bar (WrapPanel-safe)
        var bottom = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 12, 0, 0), ColumnSpacing = 8 };
        var leftBottom = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        var rwBtn = CreateActionPill(GbcaLoc.T("PauseBtnRewind"), Color.Parse("#38BDF8"), () =>
        {
            if (StormN64UiState.Instance.Emulator.IsHardcoreMode) return;
            RewindRequested?.Invoke();
        });
        _bottomRewindBtn = rwBtn;
        _bottomRewindLabel = (TextBlock)rwBtn.Child!;
        rwBtn.Margin = new Thickness(0, 0, 8, 4);
        var rstBtn = CreateActionPill(GbcaLoc.T("PauseBtnReset"), Color.Parse("#F59E0B"), () => ResetRequested?.Invoke());
        _bottomResetLabel = (TextBlock)rstBtn.Child!;
        rstBtn.Margin = new Thickness(0, 0, 8, 4);
        leftBottom.Children.Add(rwBtn);
        leftBottom.Children.Add(rstBtn);
        bottom.Children.Add(leftBottom);

        var exitBtn = CreateActionPill(GbcaLoc.T("PauseBtnExitLib"), Color.Parse("#EF4444"), () => StopRequested?.Invoke());
        _bottomExitLabel = (TextBlock)exitBtn.Child!;
        exitBtn.Margin = new Thickness(0, 0, 0, 4);
        bottom.Children.Add(exitBtn);
        Grid.SetColumn(exitBtn, 1);

        _bottomPills.Add(rwBtn);
        _bottomPills.Add(rstBtn);
        _bottomPills.Add(exitBtn);

        root.Children.Add(bottom);

        Grid.SetRow(bottom, 3);

        card.Content = root;

        Child = card;

        GbcaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshLanguage);
        StormThemeBrushes.BindTheme(this, () =>
        {
            _bannerGameTitle.Foreground = StormThemeBrushes.PrimaryText;
            _bannerTelemetry.Foreground = StormThemeBrushes.SecondaryText;
            foreach (var p in _bottomPills)
            {
                if (p.Child is TextBlock tb) tb.Foreground = StormThemeBrushes.PrimaryText;
            }
            RefreshTab();
        });
        RefreshTab();
    }

    private void RefreshLanguage()
    {
        _pausedBadgeLabel.Text = GbcaLoc.T("PauseBadge");
        _resumeBtnLabel.Text = GbcaLoc.T("PauseBtnResume");
        if (_tabLabels.Count >= 7)
        {
            _tabLabels[0].Text = GbcaLoc.T("PauseTabSlots");
            _tabLabels[1].Text = GbcaLoc.T("PauseTabSkins");
            _tabLabels[2].Text = GbcaLoc.T("PauseTabVideo");
            _tabLabels[3].Text = GbcaLoc.T("PauseTabAudio");
            _tabLabels[4].Text = GbcaLoc.T("PauseTabLink");
            _tabLabels[5].Text = GbcaLoc.T("PauseTabSensors");
            _tabLabels[6].Text = GbcaLoc.T("PauseTabRam");
        }
        _bottomRewindLabel.Text = GbcaLoc.T("PauseBtnRewind");
        _bottomResetLabel.Text = GbcaLoc.T("PauseBtnReset");
        _bottomExitLabel.Text = GbcaLoc.T("PauseBtnExitLib");
        UpdateBannerTelemetry();
        RefreshTab();
    }

    private void UpdateBannerTelemetry()
    {
        var s = StormN64UiState.Instance.Settings;
        string periTag = StormN64UiState.Instance.Emulator.ActivePlatform.ToString();
        string hcTag = StormN64UiState.Instance.Emulator.IsHardcoreMode ? GbcaLoc.T("PauseHardcoreTag") : "";
        _bannerTelemetry.Text = $"{DateTime.Now:HH:mm}  |  {StormN64UiState.Instance.Emulator.ActivePlatform}  |  {GbcaLoc.T("PauseEscResume")}{hcTag}{periTag}";
    }

    public void RefreshOnOpen()
    {
        _pendingHardcoreConfirm = false;
        _fsr3BlockedNotice = false;
        var rom = StormN64UiState.Instance.SelectedRom;
        _bannerGameTitle.Text = rom?.GetDisplayTitle() ?? "STORM N64";
        UpdateBannerTelemetry();
        RefreshTab();
    }

    private void AddTab(int idx, string title)
    {
        var tabLabel = new TextBlock { Text = title, FontSize = 11, FontWeight = FontWeight.SemiBold, VerticalAlignment = VerticalAlignment.Center };
        _tabLabels.Add(tabLabel);
        var b = new Border
        {
            Height = 30,
            Margin = new Thickness(0, 0, 6, 6),
            Padding = new Thickness(10, 4),
            CornerRadius = new CornerRadius(8),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = tabLabel
        };
        b.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            _activeTab = idx;
            RefreshTab();
        };
        _tabBar.Children.Add(b);
    }

    private void RefreshTab()
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        for (int i = 0; i < _tabBar.Children.Count; i++)
        {
            if (_tabBar.Children[i] is Border b)
            {
                bool sel = i == _activeTab;
                b.Background = sel ? StormThemeBrushes.HoverSurface : StormThemeBrushes.RowSurface;
                b.BorderBrush = sel ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder;
                if (b.Child is TextBlock tb) tb.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.BodyText;
            }
        }

        bool hc = StormN64UiState.Instance.Emulator.IsHardcoreMode;
        _bottomRewindBtn.IsEnabled = !hc;
        _bottomRewindBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_bottomRewindBtn, hc ? GbcaLoc.T("CoreRewindHardcoreBlocked") : null);

        _bodyPanel.Children.Clear();
        switch (_activeTab)
        {
            case 0: BuildSlotsTab(); break;
            case 1: BuildSkinOverlayTab(); break;
            case 2: BuildVideoTab(); break;
            case 3: BuildAudioMixerTab(); break;
            case 4: BuildLinkTab(); break;
            case 5: BuildSensorsCoreTab(); break;
            case 6: BuildRamFinderTab(); break;
            case 7: BuildRetroAchievementsTab(); break;
        }
    }

    private void BuildSlotsTab()
    {
        bool hc = StormN64UiState.Instance.Emulator.IsHardcoreMode;
        if (hc)
        {
            _bodyPanel.Children.Add(new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(8),
                Background = new SolidColorBrush(Color.FromArgb(40, 250, 204, 21)),
                BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = GbcaLoc.T("CoreLoadHardcoreBlocked"),
                    FontSize = 11.5,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.PrimaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            });
        }

        string romKey = StormN64UiState.Instance.Emulator.ActiveRomKey;

        var grid = new UniformGrid { Columns = 2 };

        for (int i = 0; i < 10; i++)
        {
            int slot = i;
            string stPath = StormN64Paths.GetSaveStateFilePath(romKey, slot);
            string thumbPath = StormN64Paths.GetSaveStateThumbnailPath(romKey, slot);
            bool exists = File.Exists(stPath);

            var card = new Border
            {
                Margin = new Thickness(4),
                Padding = new Thickness(8),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1)
            };

            var row = new Grid { ColumnDefinitions = new ColumnDefinitions("76,*,Auto") };
            var thumb = new Border
            {
                Width = 68,
                Height = 46,
                CornerRadius = new CornerRadius(6),
                Background = new SolidColorBrush(Color.FromArgb(140, 0, 0, 0)),
                ClipToBounds = true,
                Child = new Image
                {
                    Stretch = Stretch.Uniform,
                    Source = BitmapHelper.LoadBitmapCached(thumbPath)
                }
            };
            row.Children.Add(thumb);

            var info = new StackPanel { VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(8, 0), Spacing = 2 };
            info.Children.Add(new TextBlock { Text = GbcaLoc.Format("SlotNumberFmt", slot + 1), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText });
            info.Children.Add(new TextBlock
            {
                Text = exists ? $"{File.GetLastWriteTime(stPath):dd.MM.yyyy HH:mm}" : GbcaLoc.T("SlotEmptyLabel"),
                FontSize = 10,
                Foreground = StormThemeBrushes.SecondaryText
            });
            row.Children.Add(info);
            Grid.SetColumn(info, 1);

            var btns = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4, VerticalAlignment = VerticalAlignment.Center };
            btns.Children.Add(CreateMiniBtn(GbcaLoc.T("PauseSaveBtn"), Color.Parse("#10B981"), () =>
            {
                SaveSlotRequested?.Invoke(slot);
                RefreshTab();
            }));
            var loadBtn = CreateMiniBtn(GbcaLoc.T("PauseLoadBtn"), Color.Parse("#38BDF8"), () =>
            {
                if (!hc)
                {
                    LoadSlotRequested?.Invoke(slot);
                    ResumeRequested?.Invoke();
                }
            });
            if (hc)
            {
                loadBtn.IsEnabled = false;
                loadBtn.Opacity = 0.42;
                ToolTip.SetTip(loadBtn, GbcaLoc.T("CoreLoadHardcoreBlocked"));
            }
            btns.Children.Add(loadBtn);
            row.Children.Add(btns);
            Grid.SetColumn(btns, 2);

            card.Child = row;
            grid.Children.Add(card);
        }
        _bodyPanel.Children.Add(grid);
    }

    private static string[] LocalizeSkinNames(string[] names)
        => names.Select(n => n == "None" ? GbcaLoc.T("SkinNoneLabel") : n).ToArray();
    private void BuildSkinOverlayTab()
    {
        var s = StormN64UiState.Instance.Settings;
        var plat = StormN64UiState.Instance.Emulator.ActivePlatform;
        var prof = s.GetOverlayProfileForPlatform(plat);

        _bodyPanel.Children.Add(new TextBlock { Text = GbcaLoc.Format("PauseActivePlatFmt", plat), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent });

        var enableSkinCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("SetSkinEnable3d"), IsChecked = s.ConsoleSkinEnabled };
        enableSkinCheck.IsCheckedChanged += (_, v) =>
        {
            s.ConsoleSkinEnabled = v;
            StormN64UiState.Instance.NotifySkinOrOverlayChanged();
        };
        _bodyPanel.Children.Add(enableSkinCheck);

        if (plat == StormPlatform.N64)
        {
            _bodyPanel.Children.Add(CreateCombo(GbcaLoc.T("SetSkinActiveLabel"), LocalizeSkinNames(Enum.GetNames<N64ConsoleSkin>()), (int)s.N64ConsoleSkin, idx =>
            {
                s.N64ConsoleSkin = (N64ConsoleSkin)idx;
                if (idx != 0) s.ConsoleSkinEnabled = true;
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
            }));
        }
        else if (plat == StormPlatform.N64DD)
        {
            _bodyPanel.Children.Add(CreateCombo(GbcaLoc.T("SetSkinActiveLabel"), LocalizeSkinNames(Enum.GetNames<N64DdConsoleSkin>()), (int)s.N64DdConsoleSkin, idx =>
            {
                s.N64DdConsoleSkin = (N64DdConsoleSkin)idx;
                if (idx != 0) s.ConsoleSkinEnabled = true;
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
            }));
        }
        else if (plat == StormPlatform.Ique)
        {
            _bodyPanel.Children.Add(CreateCombo(GbcaLoc.T("SetSkinActiveLabel"), LocalizeSkinNames(Enum.GetNames<IqueConsoleSkin>()), (int)s.IqueConsoleSkin, idx =>
            {
                s.IqueConsoleSkin = (IqueConsoleSkin)idx;
                if (idx != 0) s.ConsoleSkinEnabled = true;
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
            }));
        }
        else
        {
            _bodyPanel.Children.Add(CreateCombo(GbcaLoc.T("SetSkinActiveLabel"), LocalizeSkinNames(Enum.GetNames<Aleck64ConsoleSkin>()), (int)s.Aleck64ConsoleSkin, idx =>
            {
                s.Aleck64ConsoleSkin = (Aleck64ConsoleSkin)idx;
                if (idx != 0) s.ConsoleSkinEnabled = true;
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
            }));
        }
    }

    private void BuildVideoTab()
    {
        var s = StormN64UiState.Instance.Settings;
        bool isLiteProfile = s.OptimizationProfile == StormOptimizationProfile.Lite;
        var activePlat = StormN64UiState.Instance.Emulator.ActivePlatform;
        var activeProf = s.GetOverlayProfileForPlatform(activePlat);
        string activeShaderPath = activeProf.RetroArchShaderPath ?? string.Empty;
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath);
        bool isFsrFilter = s.VideoFilter is StormVideoFilter.Fsr1 or StormVideoFilter.Fsr3;
        bool canTuneFsr = isFsrFilter && !hasCustomShader;

        _bodyPanel.Children.Add(BuildVideoInterlockNote(s, activeProf, isLiteProfile, activeShaderPath, canTuneFsr, out var interlockSummaryText));

        string fsr3OptionLabel = isLiteProfile
            ? $"{GbcaLoc.T("FilterFsr3")} [{GbcaLoc.T("FsrInterlockLockedTag")}]"
            : GbcaLoc.T("FilterFsr3");

        _bodyPanel.Children.Add(CreateCombo(GbcaLoc.T("SetVideoFilterLabel"),
        [
            GbcaLoc.T("FilterNearest"),
            GbcaLoc.T("FilterBilinear"),
            GbcaLoc.T("FilterLcdGrid"),
            GbcaLoc.T("FilterRgbSubpixel"),
            GbcaLoc.T("FilterXbrzLite"),
            GbcaLoc.T("FilterCrtScanlines"),
            GbcaLoc.T("FilterSharpBilinear"),
            GbcaLoc.T("FilterFsr1"),
            fsr3OptionLabel
        ], (int)s.VideoFilter, idx =>
        {
            var filter = (StormVideoFilter)idx;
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
            foreach (var p in new[] { s.N64OverlayProfile, s.N64DdOverlayProfile, s.IqueOverlayProfile, s.Aleck64OverlayProfile })
                p.LcdFilter = filter;
            StormN64UiState.Instance.NotifySkinOrOverlayChanged();
            StormN64UiState.Instance.SaveSettings();
            Dispatcher.UIThread.Post(RefreshTab);
        }));
        if (isLiteProfile)
        {
            _bodyPanel.Children.Add(new TextBlock
            {
                Text = _fsr3BlockedNotice ? GbcaLoc.T("FsrInterlockFsr3RejectedMsg") : GbcaLoc.T("FsrInterlockFsr3LockHint"),
                FontSize = 10.5,
                FontWeight = _fsr3BlockedNotice ? FontWeight.SemiBold : FontWeight.Normal,
                Foreground = new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309")),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, -2, 0, 2)
            });
        }
        var fsrQualityRow = CreateCombo(GbcaLoc.T("FsrQualityLabel"),
        [
            GbcaLoc.T("FsrQuality0"),
            GbcaLoc.T("FsrQuality1"),
            GbcaLoc.T("FsrQuality2"),
            GbcaLoc.T("FsrQuality3")
        ], Math.Clamp(s.FsrQualityMode, 0, 3), idx =>
        {
            s.FsrQualityMode = idx;
            StormN64UiState.Instance.SaveSettings();
            if (canTuneFsr && interlockSummaryText != null)
            {
                interlockSummaryText.Text = FormatActiveFsrSummary(s);
            }
        });
        fsrQualityRow.IsEnabled = canTuneFsr;
        fsrQualityRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        _bodyPanel.Children.Add(fsrQualityRow);

        var fsrSharpnessRow = CreateSlider(GbcaLoc.T("FsrSharpnessLabel"), 0, 100, s.FsrSharpness, "%", v =>
        {
            s.FsrSharpness = Math.Clamp((int)Math.Round(v), 0, 100);
            StormN64UiState.Instance.SaveSettings();
            if (canTuneFsr && interlockSummaryText != null)
            {
                interlockSummaryText.Text = FormatActiveFsrSummary(s);
            }
        });
        fsrSharpnessRow.IsEnabled = canTuneFsr;
        fsrSharpnessRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        _bodyPanel.Children.Add(fsrSharpnessRow);

        if (!canTuneFsr)
        {
            _bodyPanel.Children.Add(new TextBlock
            {
                Text = hasCustomShader ? GbcaLoc.T("FsrInterlockControlsShaderDisabled") : GbcaLoc.T("FsrInterlockRequiresFsrHint"),
                FontSize = 10.5,
                Foreground = hasCustomShader
                    ? new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309"))
                    : StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, -2, 0, 2)
            });
        }

        var fgCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("FrameGenToggle"), IsChecked = !isLiteProfile && s.FrameGeneration };
        fgCheck.IsEnabled = !isLiteProfile;
        fgCheck.Opacity = isLiteProfile ? 0.5 : 1.0;
        fgCheck.IsCheckedChanged += (_, v) =>
        {
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.FrameGeneration = false;
                return;
            }
            s.FrameGeneration = v;
            StormN64UiState.Instance.NotifySkinOrOverlayChanged();
            StormN64UiState.Instance.SaveSettings();
            Dispatcher.UIThread.Post(RefreshTab);
        };
        _bodyPanel.Children.Add(fgCheck);
        if (isLiteProfile)
        {
            _bodyPanel.Children.Add(new TextBlock
            {
                Text = GbcaLoc.T("FsrInterlockFrameGenLockReason"),
                FontSize = 10.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309")),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(24, -4, 0, 2)
            });
        }
        _bodyPanel.Children.Add(new TextBlock
        {
            Text = GbcaLoc.T("FrameGenNote"),
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(24, -4, 0, 4)
        });
        _bodyPanel.Children.Add(new TextBlock
        {
            Text = GbcaLoc.T("Depth3dSection"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            Margin = new Thickness(0, 6, 0, 2)
        });

        _bodyPanel.Children.Add(CreateCombo(
            GbcaLoc.T("Depth3dModeLabel"),
            [
                GbcaLoc.T("Depth3dMode0"),
                GbcaLoc.T("Depth3dMode1"),
                GbcaLoc.T("Depth3dMode2"),
                GbcaLoc.T("Depth3dMode3")
            ],
            Math.Clamp(s.Depth3dMode, 0, 3),
            idx =>
            {
                s.Depth3dMode = Math.Clamp(idx, 0, 3);
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
                StormN64UiState.Instance.SaveSettings();
                Dispatcher.UIThread.Post(RefreshTab);
            }));

        var pauseDepthValues = new[] { 25, 50, 75, 100 };
        int pauseDepthIdx = Array.IndexOf(pauseDepthValues, s.Depth3dStrength);
        if (pauseDepthIdx < 0) pauseDepthIdx = 1;
        var pauseDepthStrengthRow = CreateCombo(
            GbcaLoc.T("Depth3dStrengthLabel"),
            ["25%", "50%", "75%", "100%"],
            pauseDepthIdx,
            idx =>
            {
                s.Depth3dStrength = pauseDepthValues[Math.Clamp(idx, 0, 3)];
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
                StormN64UiState.Instance.SaveSettings();
            });
        pauseDepthStrengthRow.IsEnabled = s.Depth3dMode != 0;
        pauseDepthStrengthRow.Opacity = s.Depth3dMode != 0 ? 1.0 : 0.48;
        _bodyPanel.Children.Add(pauseDepthStrengthRow);

        _bodyPanel.Children.Add(CreateSlider(GbcaLoc.T("SetFastForwardLabel"), 1, 8, s.FastForwardMultiplier, "x", v =>
        {
            s.FastForwardMultiplier = (float)v;
            StormN64UiState.Instance.SaveSettings();
        }));
    }

    private static string FormatActiveFsrSummary(GbcaAppSettings s)
    {
        string baseText = s.VideoFilter == StormVideoFilter.Fsr3
            ? GbcaLoc.T("FsrInterlockActiveFsr3")
            : GbcaLoc.T("FsrInterlockActiveFsr1");
        string qualityLabel = GbcaLoc.T($"FsrQuality{Math.Clamp(s.FsrQualityMode, 0, 3)}");
        string summary = $"{baseText} | {qualityLabel} | {s.FsrSharpness}%";
        return s.FrameGeneration
            ? $"{summary} + {GbcaLoc.T("FsrInterlockFrameGenActive")}"
            : summary;
    }

    private Border BuildVideoInterlockNote(GbcaAppSettings s, SystemOverlayProfile activeProf, bool isLiteProfile, string activeShaderPath, bool canTuneFsr, out TextBlock? summaryText)
    {
        summaryText = null;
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
            bgColor = Color.FromArgb(40, 245, 158, 11);
            textBrush = new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309"));
            message = GbcaLoc.T("FsrInterlockLiteBanner");
            actionLabel = GbcaLoc.T("FsrInterlockSwitchBalancedBtn");
            actionCallback = () =>
            {
                s.OptimizationProfile = StormOptimizationProfile.Balanced;
                s.RewindEnabled = true;
                _fsr3BlockedNotice = false;
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
                StormN64UiState.Instance.SaveSettings();
                Dispatcher.UIThread.Post(RefreshTab);
            };
        }
        else if (hasCustomShader)
        {
            borderColor = Color.Parse("#F59E0B");
            bgColor = Color.FromArgb(40, 245, 158, 11);
            textBrush = new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309"));
            message = string.Format(GbcaLoc.T("FsrInterlockShaderBanner"), Path.GetFileName(activeShaderPath));
            actionLabel = GbcaLoc.T("FsrInterlockResetShaderBtn");
            actionCallback = () =>
            {
                activeProf.RetroArchShaderPath = string.Empty;
                StormN64UiState.Instance.NotifySkinOrOverlayChanged();
                StormN64UiState.Instance.SaveSettings();
                Dispatcher.UIThread.Post(RefreshTab);
            };
        }
        else if (canTuneFsr)
        {
            borderColor = Color.Parse("#10B981");
            bgColor = Color.FromArgb(38, 16, 185, 129);
            textBrush = new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#34D399") : Color.Parse("#047857"));
            message = FormatActiveFsrSummary(s);
        }
        else
        {
            return new Border
            {
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = GbcaLoc.T("FsrInterlockSelectFsrHint"),
                    FontSize = 10.5,
                    Foreground = StormThemeBrushes.SecondaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            };
        }

        var rowPanel = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
        summaryText = new TextBlock
        {
            Text = message,
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = textBrush,
            TextWrapping = TextWrapping.Wrap,
            VerticalAlignment = VerticalAlignment.Center
        };
        rowPanel.Children.Add(summaryText);
        if (!string.IsNullOrEmpty(actionLabel) && actionCallback != null)
        {
            var btn = CreateMiniBtn(actionLabel, borderColor, actionCallback);
            rowPanel.Children.Add(btn);
            Grid.SetColumn(btn, 1);
        }

        return new Border
        {
            Padding = new Thickness(10, 6),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(bgColor),
            BorderBrush = new SolidColorBrush(borderColor),
            BorderThickness = new Thickness(1),
            Child = rowPanel
        };
    }

    private void BuildAudioMixerTab()
    {
        var s = StormN64UiState.Instance.Settings;
        _bodyPanel.Children.Add(CreateSlider(GbcaLoc.T("AudMasterVolLabel"), 0.0, 2.0, s.MasterVolume, "x", v =>
        {
            s.MasterVolume = (float)v;
            StormN64UiState.Instance.SaveSettings();
        }));
        string[] chNames =
        [
            GbcaLoc.T("AudCh1"),
            GbcaLoc.T("AudCh2"),
            GbcaLoc.T("AudCh3"),
            GbcaLoc.T("AudCh4"),
            GbcaLoc.T("AudCh5"),
            GbcaLoc.T("AudCh6")
        ];
        for (int i = 0; i < 6; i++)
        {
            int ch = i;
            _bodyPanel.Children.Add(CreateSlider(chNames[ch], 0.0, 1.5, s.ChannelVolumes[ch], "x", v =>
            {
                s.ChannelVolumes[ch] = (float)v;
                StormN64UiState.Instance.SaveSettings();
            }));
        }
    }

    private void BuildLinkTab()
    {
        var s = StormN64UiState.Instance.Settings;
        var emu = StormN64UiState.Instance.Emulator;

        _bodyPanel.Children.Add(CreateCombo("Port 1 Pak:", ["None", "Controller Pak", "Rumble Pak", "Transfer Pak"], Math.Clamp((int)s.Pak1, 0, 3), idx =>
        {
            s.Pak1 = (StormN64ControllerPak)idx;
            emu.ApplySettings(s);
            StormN64UiState.Instance.SaveSettings();
        }));
        var expChk = new AuroraNeonCheckBox { Label = GbcaLoc.T("SetN64ExpPak"), IsChecked = s.EnableExpansionPak };
        expChk.IsCheckedChanged += (_, v) => { s.EnableExpansionPak = v; emu.ApplySettings(s); StormN64UiState.Instance.SaveSettings(); };
        _bodyPanel.Children.Add(expChk);

        var quickWrap = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 0) };
        void AddQuick(string label, Color col, Action act)
        {
            var p = CreateActionPill(label, col, act);
            p.Margin = new Thickness(0, 0, 8, 8);
            quickWrap.Children.Add(p);
        }
        AddQuick(GbcaLoc.T("HudDdFlipBtn"), Color.Parse("#D97706"), () => emu.Flip64ddDiskSide());
        AddQuick(GbcaLoc.T("HudDdEjectBtn"), Color.Parse("#F59E0B"), () => emu.EjectInsert64ddDisk());
        AddQuick(GbcaLoc.T("HudInsertCoinBtn"), Color.Parse("#7C3AED"), () => emu.InsertCoin(0));
        _bodyPanel.Children.Add(quickWrap);
    }

    private void BuildSensorsCoreTab()
    {
        var s = StormN64UiState.Instance.Settings;
        var emu = StormN64UiState.Instance.Emulator;

        _bodyPanel.Children.Add(CreateCombo(GbcaLoc.T("SetN64RegionLabel"), [GbcaLoc.T("RegionAuto"), "NTSC-U", "NTSC-J", "PAL"], Math.Clamp((int)s.RegionMode, 0, 3), idx =>
        {
            s.RegionMode = (StormN64Region)idx;
            emu.ApplySettings(s);
            StormN64UiState.Instance.SaveSettings();
        }));

        bool hc = StormN64UiState.Instance.Emulator.IsHardcoreMode;
        var row = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 0) };
        var patchPill = CreateActionPill(GbcaLoc.T("PauseApplyPatchBtn"), Color.Parse("#8B5CF6"), async () =>
        {
            if (hc) return;
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                Title = GbcaLoc.T("PausePickPatchTitle"),
                AllowMultiple = false,
                FileTypeFilter = [new FilePickerFileType(GbcaLoc.T("PausePatchesTitle")) { Patterns = ["*.ips", "*.ups", "*.bps"] }]
            });
            string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
            if (!string.IsNullOrWhiteSpace(path)) emu.ApplyPatchFile(path);
        });
        patchPill.Margin = new Thickness(0, 0, 8, 6);
        if (hc)
        {
            patchPill.IsEnabled = false;
            patchPill.Opacity = 0.42;
            ToolTip.SetTip(patchPill, GbcaLoc.T("CorePatchHardcoreBlocked"));
        }
        row.Children.Add(patchPill);

        var cheatPill = CreateActionPill(GbcaLoc.T("PauseCheatMgrBtn"), Color.Parse("#10B981"), () =>
        {
            if (hc) return;
            var rom = StormN64UiState.Instance.SelectedRom;
            if (rom != null) StormN64UiState.Instance.RequestRomModal(rom, 1);
        });
        cheatPill.Margin = new Thickness(0, 0, 8, 6);
        if (hc)
        {
            cheatPill.IsEnabled = false;
            cheatPill.Opacity = 0.42;
            ToolTip.SetTip(cheatPill, GbcaLoc.T("CheatsHardcoreLocked"));
        }
        row.Children.Add(cheatPill);
        _bodyPanel.Children.Add(row);
    }

    private StormMemoryRegion _ramRegion = StormMemoryRegion.SystemRam;
    private int _ramValSize = 1;
    private string _ramSearchInput = "0";
    private string _ramWriteInput = "99";
    private Func<string> _ramStatusProvider = () => GbcaLoc.T("RamTapNewSearch");
    private List<(uint Offset, uint Value)> _ramHits = [];

    private void BuildRamFinderTab()
    {
        var emu = StormN64UiState.Instance.Emulator;
        if (emu.IsHardcoreMode)
        {
            _bodyPanel.Children.Add(new Border
            {
                Padding = new Thickness(12, 10),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.FromArgb(40, 250, 204, 21)),
                BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = GbcaLoc.T("CoreRamHardcoreBlocked"),
                    FontSize = 12,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.PrimaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            });
            return;
        }
        StormMemoryRegion[] regions = [StormMemoryRegion.SystemRam, StormMemoryRegion.SaveRam, StormMemoryRegion.CartRom];
        string unitKb = GbcaLoc.T("UnitKb");
        string[] regionNames = [$"RAM (2 {unitKb})", "SRAM", "PRG-ROM"];
        int regIdx = Array.IndexOf(regions, _ramRegion);
        if (regIdx < 0) { regIdx = 0; _ramRegion = regions[0]; }

        _bodyPanel.Children.Add(new TextBlock { Text = _ramStatusProvider(), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.Accent });

        _bodyPanel.Children.Add(CreateCombo(GbcaLoc.T("RamRegionLabel"), regionNames, regIdx, idx => _ramRegion = regions[idx]));
        int szIdx = _ramValSize == 4 ? 2 : (_ramValSize == 2 ? 1 : 0);
        _bodyPanel.Children.Add(CreateCombo(GbcaLoc.T("RamSizeLabel"), [GbcaLoc.T("Ram8Bit"), GbcaLoc.T("Ram16Bit"), GbcaLoc.T("Ram32Bit")], szIdx, idx => _ramValSize = idx == 2 ? 4 : (idx == 1 ? 2 : 1)));

        var inputs = new Grid { ColumnDefinitions = new ColumnDefinitions("*,*"), ColumnSpacing = 10 };
        var searchBox = new TextBox { Text = _ramSearchInput, PlaceholderText = GbcaLoc.T("RamSearchValueHint"), Height = 30 };
        searchBox.TextChanged += (_, _) => _ramSearchInput = searchBox.Text ?? "0";
        var writeBox = new TextBox { Text = _ramWriteInput, PlaceholderText = GbcaLoc.T("RamWriteValueHint"), Height = 30 };
        writeBox.TextChanged += (_, _) => _ramWriteInput = writeBox.Text ?? "99";
        inputs.Children.Add(searchBox);
        inputs.Children.Add(writeBox);
        Grid.SetColumn(writeBox, 1);
        _bodyPanel.Children.Add(inputs);

        var row1 = new WrapPanel { Orientation = Orientation.Horizontal };
        void AddSearchPill(string text, Color col, Action act)
        {
            var p = CreateActionPill(text, col, act);
            p.Margin = new Thickness(0, 0, 6, 6);
            row1.Children.Add(p);
        }
        AddSearchPill(GbcaLoc.T("RamBtnNewSearch"), Color.Parse("#10B981"), () =>
        {
            int n = emu.MemSearchReset(_ramRegion, _ramValSize);
            _ramHits = n <= 64 ? emu.MemSearchGetResults(48) : [];
            _ramStatusProvider = () => GbcaLoc.Format("RamSnapshotFmt", n);
            RefreshTab();
        });
        AddSearchPill(GbcaLoc.T("RamEq"), Color.Parse("#38BDF8"), () => RunRamFilter(StormSearchCmp.Eq));
        AddSearchPill(GbcaLoc.T("RamGt"), Color.Parse("#38BDF8"), () => RunRamFilter(StormSearchCmp.Gt));
        AddSearchPill(GbcaLoc.T("RamLt"), Color.Parse("#38BDF8"), () => RunRamFilter(StormSearchCmp.Lt));
        AddSearchPill(GbcaLoc.T("RamInc"), Color.Parse("#A855F7"), () => RunRamFilter(StormSearchCmp.Increased));
        AddSearchPill(GbcaLoc.T("RamDec"), Color.Parse("#F59E0B"), () => RunRamFilter(StormSearchCmp.Decreased));
        _bodyPanel.Children.Add(row1);

        foreach (var hit in _ramHits.Take(24))
        {
            uint baseAddr = _ramRegion switch
            {
                StormMemoryRegion.SaveRam => 0x6000u,
                StormMemoryRegion.CartRom => 0x8000u,
                _ => 0x0000u,
            };
            uint fullAddr = baseAddr + hit.Offset;
            string hexAddr = $"0x{fullAddr:X4}";

            var rCard = new Border
            {
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1)
            };
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            g.Children.Add(new TextBlock
            {
                Text = GbcaLoc.Format("RamHitRowFmt", hexAddr, hit.Value, hit.Value),
                FontSize = 11.5,
                FontFamily = new FontFamily("Consolas, monospace"),
                Foreground = StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            });
            var wBtn = CreateMiniBtn(GbcaLoc.T("RamBtnWrite"), Color.Parse("#10B981"), () =>
            {
                uint wv = uint.TryParse(_ramWriteInput.Trim(), out uint parsed) ? parsed : 0;
                if (emu.WriteMemoryValue(_ramRegion, hit.Offset, wv, _ramValSize))
                {
                    _ramStatusProvider = () => GbcaLoc.Format("RamWroteFmt", wv, hexAddr);
                    _ramHits = emu.MemSearchGetResults(48);
                    RefreshTab();
                }
            });
            g.Children.Add(wBtn);
            Grid.SetColumn(wBtn, 1);
            rCard.Child = g;
            _bodyPanel.Children.Add(rCard);
        }
    }

    private void RunRamFilter(StormSearchCmp op)
    {
        uint val = uint.TryParse(_ramSearchInput.Trim(), out uint parsed) ? parsed : 0;
        int n = StormN64UiState.Instance.Emulator.MemSearchFilter(op, val);
        _ramHits = StormN64UiState.Instance.Emulator.MemSearchGetResults(48);
        _ramStatusProvider = () => GbcaLoc.Format("RamMatchesFmt", n);
        RefreshTab();
    }

    private void BuildRetroAchievementsTab()
    {
        var emu = StormN64UiState.Instance.Emulator;
        var ra = StormN64UiState.Instance.RetroAchievements;
        bool hc = emu.IsHardcoreMode;

        Color modeColor = hc ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        var modeBanner = new Border
        {
            Padding = new Thickness(12, 9),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.FromArgb(35, modeColor.R, modeColor.G, modeColor.B)),
            BorderBrush = new SolidColorBrush(modeColor),
            BorderThickness = new Thickness(1)
        };
        var modeGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
        var modeCol = new StackPanel { Spacing = 2 };
        modeCol.Children.Add(new TextBlock
        {
            Text = hc ? GbcaLoc.T("RaBannerHardcore") : GbcaLoc.T("RaBannerCasual"),
            FontSize = 13,
            FontWeight = FontWeight.Bold,
            Foreground = new SolidColorBrush(modeColor)
        });
        modeCol.Children.Add(new TextBlock
        {
            Text = hc
                ? GbcaLoc.T("RaUiModeHardcoreLong")
                : GbcaLoc.T("RaUiModeCasualLong"),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        modeGrid.Children.Add(modeCol);

        var toggleBtn = CreateActionPill(
            hc ? GbcaLoc.T("RaBadgeCasual") : GbcaLoc.T("RaBadgeHardcore"),
            hc ? Color.Parse("#38BDF8") : Color.Parse("#FACC15"),
            () =>
            {
                if (hc)
                {
                    StormN64UiState.Instance.SetHardcoreModeFromUi(false);
                    _pendingHardcoreConfirm = false;
                    RefreshOnOpen();
                }
                else
                {
                    _pendingHardcoreConfirm = true;
                    RefreshTab();
                }
            });
        modeGrid.Children.Add(toggleBtn);
        Grid.SetColumn(toggleBtn, 1);
        modeBanner.Child = modeGrid;
        _bodyPanel.Children.Add(modeBanner);

        if (_pendingHardcoreConfirm && !hc)
        {
            var confirmCard = new Border
            {
                Padding = new Thickness(12, 9),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.FromArgb(45, 245, 158, 11)),
                BorderBrush = new SolidColorBrush(Color.Parse("#F59E0B")),
                BorderThickness = new Thickness(1)
            };
            var cStack = new StackPanel { Spacing = 8 };
            cStack.Children.Add(new TextBlock
            {
                Text = GbcaLoc.T("SetRaConfirmTitleMsg"),
                FontSize = 11.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap
            });
            var cBtns = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
            cBtns.Children.Add(CreateActionPill(GbcaLoc.T("SetBtnConfirmRestart"), Color.Parse("#FACC15"), () =>
            {
                _pendingHardcoreConfirm = false;
                StormN64UiState.Instance.SetHardcoreModeFromUi(true);
                RefreshOnOpen();
            }));
            cBtns.Children.Add(CreateActionPill(GbcaLoc.T("ActionCancel"), Color.Parse("#64748B"), () =>
            {
                _pendingHardcoreConfirm = false;
                RefreshTab();
            }));
            cStack.Children.Add(cBtns);
            confirmCard.Child = cStack;
            _bodyPanel.Children.Add(confirmCard);
        }

        if (!string.IsNullOrWhiteSpace(emu.CurrentRichPresence))
        {
            _bodyPanel.Children.Add(new TextBlock
            {
                Text = $"Rich Presence: {emu.CurrentRichPresence}",
                FontSize = 11.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.AccentSecondary,
                TextWrapping = TextWrapping.Wrap
            });
        }

        var session = ra.ActiveSession;
        if (session == null)
        {
            _bodyPanel.Children.Add(new TextBlock
            {
                Text = ra.IsLoggedIn
                    ? GbcaLoc.T("RaUiSelectAnyHint")
                    : GbcaLoc.T("RaUiSignInFirst"),
                FontSize = 12,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
            return;
        }

        _bodyPanel.Children.Add(new TextBlock
        {
            Text = $"{session.GameTitle}  |  {session.UnlockedCount}/{session.TotalCount} ({session.CompletionPercent}%)  |  {session.EarnedPoints}/{session.TotalPoints} {GbcaLoc.T("UnitPts")}",
            FontSize = 12.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });

        var measured = emu.GetMeasuredProgressSnapshot();

        var primed = emu.GetPrimedAchievementsSnapshot();

        foreach (var ach in session.Achievements)
        {
            bool earned = ach.Unlocked || ach.UnlockedHardcore;
            bool isPrimed = primed.Contains((uint)ach.Id);
            bool hasMeasured = measured.TryGetValue((uint)ach.Id, out var mInfo);

            Color accent = ach.UnlockedHardcore
                ? Color.Parse("#FACC15")
                : (ach.Unlocked ? Color.Parse("#10B981") : (isPrimed ? Color.Parse("#F59E0B") : Color.Parse("#38BDF8")));

            var card = new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = new SolidColorBrush(Color.FromArgb(earned || isPrimed ? (byte)185 : (byte)65, accent.R, accent.G, accent.B)),
                BorderThickness = new Thickness(1)
            };
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
            var col = new StackPanel { Spacing = 2 };
            string extraTag = isPrimed ? GbcaLoc.T("RaUiChallengeTag") : (hasMeasured ? $" [{(!string.IsNullOrWhiteSpace(mInfo.Formatted) ? mInfo.Formatted : $"{mInfo.Value}/{mInfo.Target}")}]" : string.Empty);
            col.Children.Add(new TextBlock
            {
                Text = ach.Title + extraTag,
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap
            });
            col.Children.Add(new TextBlock
            {
                Text = ach.Description,
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
            g.Children.Add(col);

            var right = new StackPanel { Spacing = 2, VerticalAlignment = VerticalAlignment.Center };
            right.Children.Add(new TextBlock
            {
                Text = $"{ach.Points} {GbcaLoc.T("UnitPts")}",
                FontSize = 11,
                FontWeight = FontWeight.Bold,
                Foreground = new SolidColorBrush(Color.Parse("#FACC15")),
                HorizontalAlignment = HorizontalAlignment.Right
            });
            right.Children.Add(new TextBlock
            {
                Text = ach.UnlockedHardcore ? GbcaLoc.T("RaBadgeHardcore") : (ach.Unlocked ? GbcaLoc.T("RaBadgeCasual") : GbcaLoc.T("RaBadgeLocked")),
                FontSize = 9.5,
                FontWeight = FontWeight.Bold,
                Foreground = new SolidColorBrush(accent),
                HorizontalAlignment = HorizontalAlignment.Right
            });
            g.Children.Add(right);
            Grid.SetColumn(right, 1);

            card.Child = g;
            _bodyPanel.Children.Add(card);
        }
    }

    private static Border CreateMiniBtn(string text, Color accent, Action onClick)
    {
        var b = new Border
        {
            Height = 26,
            Padding = new Thickness(8, 2),
            CornerRadius = new CornerRadius(6),
            Background = new SolidColorBrush(Color.FromArgb(StormThemeBrushes.IsDark ? (byte)45 : (byte)32, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(accent),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = new TextBlock { Text = text, FontSize = 10, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center }
        };
        b.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return b;
    }

    private static Border CreateActionPill(string text, Color accent, Action onClick)
    {
        var b = new Border
        {
            Height = 32,
            Padding = new Thickness(12, 4),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(StormThemeBrushes.IsDark ? (byte)45 : (byte)32, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(accent),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = new TextBlock { Text = text, FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center }
        };
        b.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return b;
    }

    private static Grid CreateCombo(string label, string[] options, int selectedIdx, Action<int> onChanged)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,230"), Margin = new Thickness(0, 2) };
        g.Children.Add(new TextBlock { Text = label, FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, VerticalAlignment = VerticalAlignment.Center });
        var combo = new ComboBox { ItemsSource = options, SelectedIndex = Math.Clamp(selectedIdx, 0, Math.Max(0, options.Length - 1)), HorizontalAlignment = HorizontalAlignment.Stretch };
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0) onChanged(combo.SelectedIndex);
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private static Grid CreateSlider(string label, double min, double max, double val, string unit, Action<double> onChanged, Func<double, double>? quantize = null)
    {
        double init = quantize != null ? quantize(val) : val;
        var g = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto"), Margin = new Thickness(0, 2) };
        var lbl = new TextBlock { Text = $"{label} {init:0.##} {unit}", FontSize = 11, Foreground = StormThemeBrushes.BodyText };
        g.Children.Add(lbl);
        var sld = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(init, min, max), Height = 22 };
        sld.ValueChanged += (_, v) =>
        {
            double qv = quantize != null ? quantize(v) : v;
            lbl.Text = $"{label} {qv:0.##} {unit}";
            onChanged(qv);
        };
        g.Children.Add(sld);
        Grid.SetRow(sld, 1);
        return g;
    }
}
