// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Diagnostics;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormN64.Core.Configuration;
using StormN64.Core.Engine;
using StormN64.Core.Library;
using StormN64.Core.Localization;
using StormN64.Core.Native;
using StormN64.UI.Common;
using StormN64.UI.Views.Emulation;

namespace StormN64.UI.Views.StatusBar;

/// <summary>
/// Grouped-capsule footer status bar (36px tall) matching STORM SWITCH Gold Parity:
/// - CornerRadius=8 capsule groups with interactive 24x24 section buttons + 26px status pills
/// - Right-aligned color-coded telemetry pills (Speed #34D399, FPS #38BDF8, Frametime #FBBF24, RAM #C084FC)
/// - Customize gear button with live telemetry visibility toggles
/// </summary>
public class StormStatusBar : Border
{
    private readonly List<Border> _groups = [];
    private readonly List<Border> _statusPills = [];
    private readonly List<TextBlock> _pillLabels = [];

    private readonly TextBlock _countText;
    private readonly TextBlock _engineText;
    private readonly TextBlock _gpuText;
    private readonly TextBlock _filterText;
    private readonly TextBlock _audioText;
    private readonly TextBlock _statusText;

    private readonly Border _speedPill;
    private readonly TextBlock _speedText;
    private readonly AuroraVectorIcon _speedIcon;

    private readonly Border _fpsPill;
    private readonly TextBlock _fpsText;
    private readonly AuroraVectorIcon _fpsIcon;

    private readonly Border _frametimePill;
    private readonly TextBlock _frametimeText;
    private readonly AuroraVectorIcon _frametimeIcon;

    private readonly Border _ramPill;
    private readonly TextBlock _ramText;
    private readonly AuroraVectorIcon _ramIcon;

    private readonly Border _customizeBtn;
    private readonly AuroraVectorIcon _customizeIcon;

    private readonly DispatcherTimer _timer;
    private long _lastMetricsPostTickMs;
    private long _notificationUntilTickMs;

    public StormStatusBar()
    {
        Height = 36;
        BorderThickness = new Thickness(0, 1, 0, 0);
        Padding = new Thickness(10, 0);

        var rootGrid = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            VerticalAlignment = VerticalAlignment.Center
        };

        var leftScroll = new ScrollViewer
        {
            HorizontalScrollBarVisibility = ScrollBarVisibility.Hidden,
            VerticalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalAlignment = VerticalAlignment.Center
        };

        var leftGroups = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 6,
            VerticalAlignment = VerticalAlignment.Center
        };

        _countText = CreatePillText(N64Loc.FormatGamesCount(0));
        _engineText = CreatePillText("STORM CORE");
        var g1 = CreateCapsuleGroup(
            CreateSectionButton(AuroraIconKind.LibraryGrid, () => StormN64UiState.Instance.SetNavSection(NavSectionKind.Library)),
            CreateStatusPill(_countText, () => StormN64UiState.Instance.SetNavSection(NavSectionKind.Library)),
            CreateStatusPill(_engineText, () => StormN64UiState.Instance.RequestOpenSettingsWindow(4)));
        leftGroups.Children.Add(g1);

        _gpuText = CreatePillText(FormatGpuPillText());
        _filterText = CreatePillText(FormatFilterPillText());
        var g2 = CreateCapsuleGroup(
            CreateSectionButton(AuroraIconKind.VulkanFlame, () => StormN64UiState.Instance.RequestOpenSettingsWindow(0)),
            CreateStatusPill(_gpuText, () => StormN64UiState.Instance.RequestOpenSettingsWindow(0)),
            CreateStatusPill(_filterText, () => StormN64UiState.Instance.RequestOpenSettingsWindow(0)));
        leftGroups.Children.Add(g2);

        _audioText = CreatePillText(FormatAudioText(null));
        var g3 = CreateCapsuleGroup(
            CreateSectionButton(AuroraIconKind.AudioWaveDsp, ToggleAudioMute),
            CreateStatusPill(_audioText, () => StormN64UiState.Instance.RequestOpenSettingsWindow(1)));
        leftGroups.Children.Add(g3);

        _statusText = CreatePillText(N64Loc.T("StatusReady"));
        var g4 = CreateCapsuleGroup(
            CreateSectionButton(AuroraIconKind.ShieldVerified, () => StormN64UiState.Instance.RequestOpenSettingsWindow(6)),
            CreateStatusPill(_statusText, () => StormN64UiState.Instance.RequestOpenSettingsWindow(7)));
        leftGroups.Children.Add(g4);

        leftScroll.Content = leftGroups;
        rootGrid.Children.Add(leftScroll);

        var rightStack = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 6,
            Margin = new Thickness(8, 0, 0, 0),
            VerticalAlignment = VerticalAlignment.Center
        };

        (_speedPill, _speedIcon, _speedText) = CreateTelemetryPill(AuroraIconKind.SpeedGauge, "100%");
        (_fpsPill, _fpsIcon, _fpsText) = CreateTelemetryPill(AuroraIconKind.PlayPrism, "-- FPS");
        (_frametimePill, _frametimeIcon, _frametimeText) = CreateTelemetryPill(AuroraIconKind.FrameTimeClock, "-- " + N64Loc.T("UnitMs"));
        (_ramPill, _ramIcon, _ramText) = CreateTelemetryPill(AuroraIconKind.MemoryRam, FormatRamText());

        rightStack.Children.Add(_speedPill);
        rightStack.Children.Add(_fpsPill);
        rightStack.Children.Add(_frametimePill);
        rightStack.Children.Add(_ramPill);

        _customizeIcon = new AuroraVectorIcon
        {
            Kind = AuroraIconKind.SettingsCore,
            Size = 14,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        _customizeBtn = new Border
        {
            Width = 26,
            Height = 26,
            CornerRadius = new CornerRadius(7),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            VerticalAlignment = VerticalAlignment.Center,
            Child = _customizeIcon
        };
        _customizeBtn.PointerPressed += (_, e) =>
        {
            e.Handled = true;
            AuroraTactileFeedbackService.Instance.PlayClick();
            ShowCustomizeFlyout();
        };
        rightStack.Children.Add(_customizeBtn);

        rootGrid.Children.Add(rightStack);
        Grid.SetColumn(rightStack, 1);
        Child = rootGrid;

        _timer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(500) };
        _timer.Tick += (_, _) => UpdatePeriodicTelemetry();
        _timer.Start();

        StormN64UiState.Instance.Library.LibraryChanged += UpdateCount;
        StormN64UiState.Instance.FilterChanged += UpdateCount;
        StormN64UiState.Instance.SettingsSaved += RefreshLiveIndicators;
        StormN64UiState.Instance.StatusNotification += msg =>
        {
            if (!string.IsNullOrWhiteSpace(msg))
            {
                Dispatcher.UIThread.Post(() =>
                {
                    _notificationUntilTickMs = Environment.TickCount64 + 4000;
                    _statusText.Text = msg;
                    DispatcherTimer.RunOnce(() =>
                    {
                        if (Environment.TickCount64 >= _notificationUntilTickMs) ResetIdleStatusText();
                    }, TimeSpan.FromSeconds(4));
                });
            }
        };

        AttachedToVisualTree += (_, _) =>
        {
            N64Loc.LanguageChanged -= OnLanguageChanged;
            N64Loc.LanguageChanged += OnLanguageChanged;
            SkiaLcdViewportControl.RendererInfoDetected -= OnRendererInfoDetected;
            SkiaLcdViewportControl.RendererInfoDetected += OnRendererInfoDetected;
            StormN64UiState.Instance.Emulator.FrameCompleted -= OnFrameCompleted;
            StormN64UiState.Instance.Emulator.FrameCompleted += OnFrameCompleted;
            StormN64UiState.Instance.EmulationStarted -= OnEmulationStarted;
            StormN64UiState.Instance.EmulationStarted += OnEmulationStarted;
            StormN64UiState.Instance.EmulationStopped -= OnEmulationStopped;
            StormN64UiState.Instance.EmulationStopped += OnEmulationStopped;
            ApplyLocalization();
            RefreshTelemetryVisibility();
        };

        DetachedFromVisualTree += (_, _) =>
        {
            N64Loc.LanguageChanged -= OnLanguageChanged;
            SkiaLcdViewportControl.RendererInfoDetected -= OnRendererInfoDetected;
            StormN64UiState.Instance.Emulator.FrameCompleted -= OnFrameCompleted;
            StormN64UiState.Instance.EmulationStarted -= OnEmulationStarted;
            StormN64UiState.Instance.EmulationStopped -= OnEmulationStopped;
        };

        StormThemeBrushes.BindTheme(this, ApplyThemeVisuals);

        UpdateCount();
        RefreshTelemetryVisibility();
    }

    private Border CreateCapsuleGroup(params Control[] items)
    {
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4, VerticalAlignment = VerticalAlignment.Center };
        foreach (var item in items) row.Children.Add(item);
        var grp = new Border
        {
            Height = 30,
            CornerRadius = new CornerRadius(8),
            BorderThickness = new Thickness(1),
            Padding = new Thickness(4, 1),
            VerticalAlignment = VerticalAlignment.Center,
            Child = row
        };
        _groups.Add(grp);
        return grp;
    }

    private Border CreateSectionButton(AuroraIconKind iconKind, Action onClick)
    {
        var icon = new AuroraVectorIcon
        {
            Kind = iconKind,
            Size = 15,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        var btn = new Border
        {
            Width = 24,
            Height = 24,
            CornerRadius = new CornerRadius(6),
            BorderThickness = new Thickness(1),
            BorderBrush = Brushes.Transparent,
            Background = Brushes.Transparent,
            Cursor = new Cursor(StandardCursorType.Hand),
            VerticalAlignment = VerticalAlignment.Center,
            Child = icon
        };
        btn.PointerEntered += (_, _) =>
        {
            var acc = StormThemeBrushes.AccentPrimaryColor;
            btn.Background = new SolidColorBrush(Color.FromArgb(40, acc.R, acc.G, acc.B));
            btn.BorderBrush = new SolidColorBrush(Color.FromArgb(130, acc.R, acc.G, acc.B));
        };
        btn.PointerExited += (_, _) =>
        {
            btn.Background = Brushes.Transparent;
            btn.BorderBrush = Brushes.Transparent;
        };
        btn.PointerPressed += (_, e) =>
        {
            e.Handled = true;
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return btn;
    }

    private Border CreateStatusPill(TextBlock textBlock, Action onClick)
    {
        var pill = new Border
        {
            Height = 24,
            CornerRadius = new CornerRadius(6),
            BorderThickness = new Thickness(1),
            Padding = new Thickness(8, 0),
            Cursor = new Cursor(StandardCursorType.Hand),
            VerticalAlignment = VerticalAlignment.Center,
            Child = textBlock
        };
        pill.PointerEntered += (_, _) =>
        {
            var acc = StormThemeBrushes.AccentPrimaryColor;
            pill.BorderBrush = new SolidColorBrush(acc);
            pill.Background = new SolidColorBrush(Color.FromArgb(StormThemeBrushes.IsDark ? (byte)42 : (byte)26, acc.R, acc.G, acc.B));
        };
        pill.PointerExited += (_, _) =>
        {
            var theme = AuroraThemeManager.Instance.CurrentTheme;
            pill.BorderBrush = theme.BorderBrush;
            pill.Background = theme.HeaderBrush;
        };
        pill.PointerPressed += (_, e) =>
        {
            e.Handled = true;
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        _statusPills.Add(pill);
        return pill;
    }

    private TextBlock CreatePillText(string text)
    {
        var tb = new TextBlock
        {
            Text = text,
            FontSize = 10.5,
            FontWeight = FontWeight.SemiBold,
            VerticalAlignment = VerticalAlignment.Center
        };
        _pillLabels.Add(tb);
        return tb;
    }

    private static (Border Pill, AuroraVectorIcon Icon, TextBlock Text) CreateTelemetryPill(AuroraIconKind kind, string initialText)
    {
        var icon = new AuroraVectorIcon { Kind = kind, Size = 12, VerticalAlignment = VerticalAlignment.Center };
        var tb = new TextBlock { Text = initialText, FontSize = 10.5, FontWeight = FontWeight.Bold, VerticalAlignment = VerticalAlignment.Center };
        var sp = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center, Children = { icon, tb } };
        var pill = new Border
        {
            Height = 26,
            CornerRadius = new CornerRadius(7),
            BorderThickness = new Thickness(1),
            Padding = new Thickness(8, 0),
            VerticalAlignment = VerticalAlignment.Center,
            Child = sp
        };
        return (pill, icon, tb);
    }

    private void ApplyThemeVisuals()
    {
        var theme = AuroraThemeManager.Instance.CurrentTheme;
        bool isLight = !theme.IsDark;
        Background = StormThemeBrushes.ChromeSurface;
        BorderBrush = theme.BorderBrush;

        var groupBg = new SolidColorBrush(Color.FromArgb(isLight ? (byte)235 : (byte)205, theme.CardColor.R, theme.CardColor.G, theme.CardColor.B));
        foreach (var grp in _groups)
        {
            grp.Background = groupBg;
            grp.BorderBrush = theme.BorderBrush;
        }
        foreach (var pill in _statusPills)
        {
            pill.Background = theme.HeaderBrush;
            pill.BorderBrush = theme.BorderBrush;
        }
        foreach (var tb in _pillLabels) tb.Foreground = theme.TextPrimaryBrush;

        StyleTelemetryPill(_speedPill, _speedIcon, _speedText, isLight ? Color.Parse("#059669") : Color.Parse("#34D399"), isLight);
        StyleTelemetryPill(_fpsPill, _fpsIcon, _fpsText, isLight ? Color.Parse("#0284C7") : Color.Parse("#38BDF8"), isLight);
        StyleTelemetryPill(_frametimePill, _frametimeIcon, _frametimeText, isLight ? Color.Parse("#D97706") : Color.Parse("#FBBF24"), isLight);
        StyleTelemetryPill(_ramPill, _ramIcon, _ramText, isLight ? Color.Parse("#7C3AED") : Color.Parse("#C084FC"), isLight);

        _customizeBtn.Background = groupBg;
        _customizeBtn.BorderBrush = theme.BorderBrush;
        _customizeIcon.CustomColorOverride = theme.TextSecondaryBrush;
    }

    private static void StyleTelemetryPill(Border pill, AuroraVectorIcon icon, TextBlock text, Color tint, bool isLight)
    {
        pill.Background = new SolidColorBrush(Color.FromArgb(isLight ? (byte)26 : (byte)32, tint.R, tint.G, tint.B));
        pill.BorderBrush = new SolidColorBrush(Color.FromArgb(isLight ? (byte)115 : (byte)96, tint.R, tint.G, tint.B));
        var fg = new SolidColorBrush(tint);
        icon.CustomColorOverride = fg;
        text.Foreground = fg;
    }

    private void ToggleAudioMute()
    {
        var s = StormN64UiState.Instance.Settings;
        s.AudioMuted = !s.AudioMuted;
        StormN64UiState.Instance.SaveSettings(notify: false);
        _audioText.Text = FormatAudioText(StormN64UiState.Instance.IsEmulationActive ? StormN64UiState.Instance.LastMetrics : null);
    }

    private void ShowCustomizeFlyout()
    {
        var s = StormN64UiState.Instance.Settings;
        var panel = new StackPanel { Spacing = 8, Margin = new Thickness(4) };
        panel.Children.Add(new TextBlock
        {
            Text = N64Loc.T("StatusBarCustomize"),
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            Margin = new Thickness(0, 0, 0, 2)
        });

        void AddToggle(string locKey, bool initial, Action<bool> setter)
        {
            var cb = new AuroraNeonCheckBox { Label = N64Loc.T(locKey), IsChecked = initial };
            cb.IsCheckedChanged += (_, v) =>
            {
                setter(v);
                StormN64UiState.Instance.SaveSettings(notify: false);
                RefreshTelemetryVisibility();
            };
            panel.Children.Add(cb);
        }

        AddToggle("StatusBarShowSpeed", s.ShowStatusBarSpeed, v => s.ShowStatusBarSpeed = v);
        AddToggle("StatusBarShowFps", s.ShowStatusBarFps, v => s.ShowStatusBarFps = v);
        AddToggle("StatusBarShowFrametime", s.ShowStatusBarFrametime, v => s.ShowStatusBarFrametime = v);
        AddToggle("StatusBarShowRam", s.ShowStatusBarRam, v => s.ShowStatusBarRam = v);

        var flyout = new Flyout { Content = panel, Placement = PlacementMode.TopEdgeAlignedRight };
        flyout.ShowAt(_customizeBtn);
    }

    private void RefreshTelemetryVisibility()
    {
        var s = StormN64UiState.Instance.Settings;
        _speedPill.IsVisible = s.ShowStatusBarSpeed;
        _fpsPill.IsVisible = s.ShowStatusBarFps;
        _frametimePill.IsVisible = s.ShowStatusBarFrametime;
        _ramPill.IsVisible = s.ShowStatusBarRam;
    }

    private void UpdatePeriodicTelemetry()
    {
        _ramText.Text = FormatRamText();
        if (!StormN64UiState.Instance.IsEmulationActive)
        {
            _speedText.Text = "100%";
            _fpsText.Text = "-- FPS";
            _frametimeText.Text = "-- " + N64Loc.T("UnitMs");
        }
        _audioText.Text = FormatAudioText(StormN64UiState.Instance.IsEmulationActive ? StormN64UiState.Instance.LastMetrics : null);
    }

    private static string FormatRamText()
    {
        long mb = Math.Max(1, Process.GetCurrentProcess().WorkingSet64 / (1024L * 1024L));
        return N64Loc.Format("StatusBarRamFmt", mb);
    }

    private static string FormatFilterPillText()
    {
        var f = StormN64UiState.Instance.Settings.VideoFilter;
        return f.ToString();
    }

    private void OnRendererInfoDetected(string _)
    {
        Dispatcher.UIThread.Post(() => _gpuText.Text = FormatGpuPillText());
    }

    private void RefreshLiveIndicators()
    {
        Dispatcher.UIThread.Post(() =>
        {
            _gpuText.Text = FormatGpuPillText();
            _filterText.Text = FormatFilterPillText();
            _audioText.Text = FormatAudioText(StormN64UiState.Instance.IsEmulationActive ? StormN64UiState.Instance.LastMetrics : null);
            RefreshTelemetryVisibility();
        });
    }

    private static string FormatGpuPillText()
    {
        string raw = SkiaLcdViewportControl.ActiveRendererInfo;
        if (string.IsNullOrWhiteSpace(raw) || raw.Contains("Auto", StringComparison.OrdinalIgnoreCase))
        {
            return StormN64UiState.Instance.Settings.GraphicsBackend == 1
                ? N64Loc.T("RendererVulkan")
                : N64Loc.T("RendererOpenGl");
        }
        int paren = raw.IndexOf(" (");
        return paren > 0 ? raw[..paren] : raw;
    }

    private static string FormatAudioText(N64FrameMetrics? metrics)
    {
        var s = StormN64UiState.Instance.Settings;
        if (s.AudioMuted) return N64Loc.T("StatusAudioMuted");
        if (metrics.HasValue && metrics.Value.FrameTimeMs > 0.05)
        {
            return $"48 {N64Loc.T("UnitKhz")} {s.AudioInterpMode}";
        }
        return N64Loc.T("StatusAudioDsp");
    }

    private void OnEmulationStarted(N64RomRecord? _)
    {
        Dispatcher.UIThread.Post(() => { RefreshLiveIndicators(); ResetIdleStatusText(); });
    }

    private void OnEmulationStopped()
    {
        Dispatcher.UIThread.Post(() => { RefreshLiveIndicators(); ResetIdleStatusText(); UpdatePeriodicTelemetry(); });
    }

    private void OnFrameCompleted(N64FrameMetrics metrics)
    {
        long now = Environment.TickCount64;
        long prev = Interlocked.Read(ref _lastMetricsPostTickMs);
        if (now - prev < 240) return;
        if (Interlocked.CompareExchange(ref _lastMetricsPostTickMs, now, prev) != prev) return;

        Dispatcher.UIThread.Post(() =>
        {
            if (!StormN64UiState.Instance.IsEmulationActive) return;
            double pct = metrics.TargetFps > 1.0 ? (metrics.MeasuredFps / metrics.TargetFps) * 100.0 : 100.0;
            _speedText.Text = N64Loc.Format("StatusBarSpeedFmt", pct);
            _fpsText.Text = N64Loc.Format("StatusBarFpsFmt", metrics.MeasuredFps);
            _frametimeText.Text = N64Loc.Format("StatusBarFrametimeFmt", metrics.FrameTimeMs);
            _ramText.Text = FormatRamText();
            _audioText.Text = FormatAudioText(metrics);
            if (Environment.TickCount64 >= _notificationUntilTickMs)
            {
                _statusText.Text = string.IsNullOrWhiteSpace(metrics.ActiveCore) ? "STORM CORE" : metrics.ActiveCore;
            }
        });
    }

    private void OnLanguageChanged(string _) => ApplyLocalization();

    private void ApplyLocalization()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(ApplyLocalization);
            return;
        }
        UpdateCount();
        _gpuText.Text = FormatGpuPillText();
        _filterText.Text = FormatFilterPillText();
        _audioText.Text = FormatAudioText(StormN64UiState.Instance.IsEmulationActive ? StormN64UiState.Instance.LastMetrics : null);
        _ramText.Text = FormatRamText();
        if (Environment.TickCount64 >= _notificationUntilTickMs) ResetIdleStatusText();
    }

    private void ResetIdleStatusText()
    {
        if (StormN64UiState.Instance.IsEmulationActive)
        {
            var m = StormN64UiState.Instance.LastMetrics;
            if (!string.IsNullOrWhiteSpace(m.ActiveCore))
            {
                _statusText.Text = m.ActiveCore;
                return;
            }
        }
        _statusText.Text = N64Loc.T("StatusReady");
    }

    private void UpdateCount()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(UpdateCount);
            return;
        }
        int count = StormN64UiState.Instance.GetFilteredRoms().Count;
        _countText.Text = N64Loc.FormatGamesCount(count);
    }
}

