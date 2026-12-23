// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Interactivity;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormN64.Core.Configuration;
using StormN64.Core.Engine;
using StormN64.Core.Localization;
using StormN64.Core.Native;
using StormN64.Core.Paths;
using StormN64.Core.Subsystems;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Emulation;

/// <summary>
/// Single-screen N64 / 64DD / iQue Player / Seta Aleck 64 emulation viewport with WriteableBitmap rendering,
/// SkiaSharp 3D console skin frame, per-system interactive button overlay, Zapper lightgun, FDS disk controls,
/// keyboard + XInput + touch/pointer merging, and quick-action HUD bar.
/// </summary>
public class SingleScreenSessionView : Grid
{
    private readonly Border _hudBar;
    private readonly TextBlock _statsText;
    private readonly TextBlock _ffText;
    private readonly Border _ffBtn;
    private readonly TextBlock _skinLabel;
    private readonly Button _skinBtn;
    private readonly TextBlock _ovLabel;
    private readonly Button _ovBtn;
    private readonly TextBlock _rwLabel;
    private readonly Border _rwBtn;
    private readonly SpeedRadialWheelOverlay _speedRadialOverlay;
    private readonly TextBlock _fsLabel;
    private readonly Button _fsBtn;
    private readonly TextBlock _svLabel;
    private readonly Button _svBtn;
    private readonly TextBlock _ldLabel;
    private readonly Button _ldBtn;
    private readonly TextBlock _ssLabel;
    private readonly Button _ssBtn;
    private readonly TextBlock _psLabel;
    private readonly Button _psBtn;
    private readonly TextBlock _exLabel;
    private readonly Button _exBtn;
    private readonly TextBlock _shakeLabel;
    private readonly Button _shakeBtn;
    private readonly Button _trBtn;
    private readonly List<TextBlock> _collapsibleHudLabels = [];
    private readonly Grid _stageHost;
    private readonly Image _chassisImage;
    private readonly SkiaLcdViewportControl _lcdViewport;
    private readonly Image _overlayImage;
    private readonly Border _fpsHudOverlay;
    private readonly TextBlock _fpsHudText;
    private readonly Border _fsExitBanner;
    private readonly TextBlock _fsExitBannerLabel;
    private readonly N643DBootOverlay _bootSplash;
    private readonly EmulationPauseOverlay _pauseOverlay;
    private readonly DispatcherTimer _uiTimer;
    private readonly DispatcherTimer _shakePulseTimer;
    private bool _fgLoopActive;
    private bool _fgLoopScheduled;

    // Live RetroAchievements HUD overlays
    private readonly Border _raBannerCard;
    private readonly TextBlock _raBannerTitle;
    private readonly TextBlock _raBannerSub;
    private readonly DispatcherTimer _raBannerTimer;

    private readonly Border _raToastCard;
    private readonly TextBlock _raToastBadge;
    private readonly TextBlock _raToastTitle;
    private readonly TextBlock _raToastDesc;
    private readonly DispatcherTimer _raToastTimer;

    private readonly Border _raChallengePill;
    private readonly TextBlock _raChallengeText;
    private readonly Border _raMeasuredPill;
    private readonly TextBlock _raMeasuredText;
    private readonly DispatcherTimer _raMeasuredTimer;
    private readonly Border _raLeaderboardPill;
    private readonly TextBlock _raLeaderboardText;
    private readonly DispatcherTimer _raLeaderboardTimer;

    private int _lcdW;
    private int _lcdH;
    private Rect _lastViewportRect;

    private StormPlatform _lastSkinPlatform = StormPlatform.None;
    private string _lastSkinKey = string.Empty;
    private uint _lastOverlayMask = uint.MaxValue;
    private string _lastOverlayKey = string.Empty;
    private List<OverlayHitbox> _hitboxes = [];
    private uint _keyboardMask;
    private uint _pointerOverlayMask;
    private uint _keyboardTurboMask;
    private uint _pointerOverlayTurboMask;
    private uint _hudShakeMask;
    private int _activeSlot;
    private bool _isPointerDownOnOverlay;
    private bool _lastGpConnected;

    public SingleScreenSessionView()
    {
        Background = Brushes.Black;
        Focusable = true;
        RowDefinitions = new RowDefinitions("Auto,*");

        // Top HUD Bar (responsive WrapPanel + collapsible labels below 1060px)
        _hudBar = new Border
        {
            MinHeight = 38,
            Background = new SolidColorBrush(Color.FromArgb(230, 12, 16, 28)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(55, 255, 255, 255)),
            BorderThickness = new Thickness(0, 0, 0, 1),
            Padding = new Thickness(10, 4)
        };
        var hudGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };

        var actionsWrap = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        var skinBtn = CreateHudPill(AuroraIconKind.ShaderPrism, N64Loc.T("HudSkinBtn"), Color.Parse("#8BAC0F"), CyclePlatformSkin);
        _skinBtn = skinBtn.Btn;
        _skinLabel = skinBtn.Label;
        actionsWrap.Children.Add(skinBtn.Btn);

        var ovBtn = CreateHudPill(AuroraIconKind.DualScreenLayout, N64Loc.T("HudOverlayBtn"), Color.Parse("#7B42F6"), ToggleControlsDeck);
        _ovBtn = ovBtn.Btn;
        _ovLabel = ovBtn.Label;
        _collapsibleHudLabels.Add(ovBtn.Label);
        actionsWrap.Children.Add(ovBtn.Btn);

        var rwPair = CreateGestureHudPill(AuroraIconKind.RewindVortex, N64Loc.T("HudRewindBtn"), Color.Parse("#38BDF8"));
        _rwBtn = rwPair.Btn;
        _rwLabel = rwPair.Label;
        _collapsibleHudLabels.Add(rwPair.Label);
        actionsWrap.Children.Add(rwPair.Btn);

        var ffPair = CreateGestureHudPill(AuroraIconKind.FastForwardBolt, N64Loc.Format("HudFastForwardFmt", 1.0f), Color.Parse("#F59E0B"));
        _ffBtn = ffPair.Btn;
        _ffText = ffPair.Label;
        actionsWrap.Children.Add(ffPair.Btn);

        SpeedHotkeyGestureBinder.Attach(
            _rwBtn,
            isActiveProvider: () => StormN64UiState.Instance.Emulator.IsRewindActive,
            setActive: (enabled, fromHold) => SetHudRewindActive(enabled, fromHold),
            openRadialWheel: OpenRewindSpeedRadial);

        SpeedHotkeyGestureBinder.Attach(
            _ffBtn,
            isActiveProvider: () => StormN64UiState.Instance.Emulator.IsFastForward,
            setActive: (enabled, _) => SetHudFastForwardActive(enabled),
            openRadialWheel: OpenFastForwardSpeedRadial);

        var fdsBtn = CreateHudPill(AuroraIconKind.SaveSlotRibbon, N64Loc.T("HudDdFlipBtn"), Color.Parse("#D97706"), TriggerFdsFlipSide);
        _shakeBtn = fdsBtn.Btn;
        _shakeLabel = fdsBtn.Label;
        _shakeBtn.IsVisible = false;
        _collapsibleHudLabels.Add(fdsBtn.Label);
        actionsWrap.Children.Add(fdsBtn.Btn);

        var fsBtn = CreateHudPill(AuroraIconKind.FullScreenExpand, N64Loc.T("HudFullscreenBtn"), Color.Parse("#06B6D4"), () => StormN64UiState.Instance.RequestToggleFullscreen());
        _fsBtn = fsBtn.Btn;
        _fsLabel = fsBtn.Label;
        _collapsibleHudLabels.Add(fsBtn.Label);
        actionsWrap.Children.Add(fsBtn.Btn);

        var svBtn = CreateHudPill(AuroraIconKind.SaveSlotRibbon, N64Loc.T("HudSaveStateBtn"), Color.Parse("#10B981"), () => PerformQuickSave(_activeSlot));
        _svBtn = svBtn.Btn;
        _svLabel = svBtn.Label;
        _collapsibleHudLabels.Add(svBtn.Label);
        actionsWrap.Children.Add(svBtn.Btn);

        var ldBtn = CreateHudPill(AuroraIconKind.LoadSlotArrow, N64Loc.T("HudLoadStateBtn"), Color.Parse("#38BDF8"), () => PerformQuickLoad(_activeSlot));
        _ldBtn = ldBtn.Btn;
        _ldLabel = ldBtn.Label;
        _collapsibleHudLabels.Add(ldBtn.Label);
        actionsWrap.Children.Add(ldBtn.Btn);

        var ssBtn = CreateHudPill(AuroraIconKind.ScreenshotCamera, N64Loc.T("HudScreenshotBtn"), Color.Parse("#EC4899"), TakeScreenshot);
        _ssBtn = ssBtn.Btn;
        _ssLabel = ssBtn.Label;
        _collapsibleHudLabels.Add(ssBtn.Label);
        actionsWrap.Children.Add(ssBtn.Btn);

        var psBtn = CreateHudPill(AuroraIconKind.PauseTwin, N64Loc.T("HudPauseBtn"), Color.Parse("#F59E0B"), TogglePauseMenu);
        _psBtn = psBtn.Btn;
        _psLabel = psBtn.Label;
        _collapsibleHudLabels.Add(psBtn.Label);
        actionsWrap.Children.Add(psBtn.Btn);

        var trBtn = CreateHudPill(AuroraIconKind.AiTranslatorSpark, N64Loc.T("HudTranslateBtn"), Color.Parse("#A855F7"), () =>
            StormN64UiState.Instance.NotifyStatus(N64Loc.T("HudTranslateReady")));
        _trBtn = trBtn.Btn;
        _trBtn.IsVisible = StormN64UiState.Instance.Settings.ShowTranslateButton;
        _collapsibleHudLabels.Add(trBtn.Label);
        actionsWrap.Children.Add(trBtn.Btn);

        var exBtn = CreateHudPill(AuroraIconKind.StopOctagon, N64Loc.T("HudExitBtn"), Color.Parse("#EF4444"), () => StormN64UiState.Instance.StopEmulation());
        _exBtn = exBtn.Btn;
        _exLabel = exBtn.Label;
        _collapsibleHudLabels.Add(exBtn.Label);
        actionsWrap.Children.Add(exBtn.Btn);

        hudGrid.Children.Add(actionsWrap);

        _statsText = new TextBlock
        {
            Text = "59.7 FPS",
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")),
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center
        };
        hudGrid.Children.Add(_statsText);
        Grid.SetColumn(_statsText, 1);

        _hudBar.Child = hudGrid;
        Children.Add(_hudBar);

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                bool compact = Bounds.Width < 1060;
                foreach (var lbl in _collapsibleHudLabels) lbl.IsVisible = !compact;
            }
        };

        // Stage Viewport
        _stageHost = new Grid { ClipToBounds = true, Background = new SolidColorBrush(Color.Parse("#070911")) };
        _chassisImage = new Image { Stretch = Stretch.Fill, IsHitTestVisible = false };
        _lcdViewport = new SkiaLcdViewportControl
        {
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
            IsHitTestVisible = false
        };
        _overlayImage = new Image { Stretch = Stretch.Fill, Cursor = new Cursor(StandardCursorType.Hand) };

        _overlayImage.PointerPressed += OnOverlayPointerPressed;
        _overlayImage.PointerMoved += OnOverlayPointerMoved;
        _overlayImage.PointerReleased += OnOverlayPointerReleased;
        _overlayImage.PointerCaptureLost += (_, _) => ReleaseOverlayButtons();

        _stageHost.Children.Add(_chassisImage);
        _stageHost.Children.Add(_lcdViewport);
        _stageHost.Children.Add(_overlayImage);

        // Toggleable FPS / Frame-Time HUD Overlay (F3 + Settings.ShowFpsOverlay)
        _fpsHudText = new TextBlock
        {
            Text = "59.7 FPS  |  16.7 ms",
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            FontFamily = new FontFamily("Consolas, Cascadia Mono, monospace"),
            Foreground = new SolidColorBrush(Color.Parse("#38BDF8"))
        };
        _fpsHudOverlay = new Border
        {
            IsVisible = StormN64UiState.Instance.Settings.ShowFpsOverlay,
            IsHitTestVisible = false,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(14, 14, 0, 0),
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(205, 10, 14, 24)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(95, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            Child = _fpsHudText
        };
        _stageHost.Children.Add(_fpsHudOverlay);

        // Fullscreen Top-Center Hover-Reveal Exit Banner (STORM DS Parity #15)
        _fsExitBannerLabel = new TextBlock
        {
            Text = N64Loc.T("HudExitFullscreenBanner"),
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        var fsExitRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        fsExitRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.FullScreenExpand, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        fsExitRow.Children.Add(_fsExitBannerLabel);
        _fsExitBanner = new Border
        {
            IsVisible = false,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(0, 12, 0, 0),
            Padding = new Thickness(16, 8),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.FromArgb(232, 12, 16, 28)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(140, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = fsExitRow
        };
        _fsExitBanner.PointerPressed += (_, e) =>
        {
            e.Handled = true;
            AuroraTactileFeedbackService.Instance.PlayClick();
            _fsExitBanner.IsVisible = false;
            StormN64UiState.Instance.RequestToggleFullscreen();
        };
        _stageHost.Children.Add(_fsExitBanner);

        _stageHost.AddHandler(PointerMovedEvent, OnStagePointerMoved, RoutingStrategies.Tunnel);
        _stageHost.PointerExited += (_, _) => _fsExitBanner.IsVisible = false;

        _speedRadialOverlay = new SpeedRadialWheelOverlay();
        _stageHost.Children.Add(_speedRadialOverlay);

        // Live RetroAchievements HUD Layer
        var raHudLayer = new Grid { IsHitTestVisible = false, Margin = new Thickness(14) };

        _raBannerTitle = new TextBlock { FontSize = 13, FontWeight = FontWeight.Black, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center };
        _raBannerSub = new TextBlock { FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#E2E8F0")), HorizontalAlignment = HorizontalAlignment.Center };
        _raBannerCard = new Border
        {
            IsVisible = false,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(18, 9),
            CornerRadius = new CornerRadius(12),
            Background = new SolidColorBrush(Color.FromArgb(230, 11, 15, 25)),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 2,
                Children = { _raBannerTitle, _raBannerSub }
            }
        };
        raHudLayer.Children.Add(_raBannerCard);

        _raToastBadge = new TextBlock { FontSize = 10, FontWeight = FontWeight.Black };
        _raToastTitle = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, TextWrapping = TextWrapping.Wrap };
        _raToastDesc = new TextBlock { FontSize = 11, Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")), TextWrapping = TextWrapping.Wrap };
        _raToastCard = new Border
        {
            IsVisible = false,
            MaxWidth = 340,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(12),
            Background = new SolidColorBrush(Color.FromArgb(236, 15, 23, 42)),
            BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 3,
                Children =
                {
                    new StackPanel
                    {
                        Orientation = Orientation.Horizontal,
                        Spacing = 6,
                        Children =
                        {
                            new AuroraVectorIcon { Kind = AuroraIconKind.TrophyCrown, Size = 15, VerticalAlignment = VerticalAlignment.Center },
                            _raToastBadge
                        }
                    },
                    _raToastTitle,
                    _raToastDesc
                }
            }
        };
        raHudLayer.Children.Add(_raToastCard);

        var statusBottomStack = new StackPanel
        {
            Spacing = 6,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Bottom
        };

        _raChallengeText = new TextBlock { FontSize = 11, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(Color.Parse("#FDE047")) };
        _raChallengePill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 30, 27, 15)),
            BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
            BorderThickness = new Thickness(1),
            Child = _raChallengeText
        };
        statusBottomStack.Children.Add(_raChallengePill);

        _raMeasuredText = new TextBlock { FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#BAE6FD")) };
        _raMeasuredPill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 12, 24, 38)),
            BorderBrush = new SolidColorBrush(Color.Parse("#38BDF8")),
            BorderThickness = new Thickness(1),
            Child = _raMeasuredText
        };
        statusBottomStack.Children.Add(_raMeasuredPill);

        _raLeaderboardText = new TextBlock { FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#DDD6FE")) };
        _raLeaderboardPill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 24, 16, 42)),
            BorderBrush = new SolidColorBrush(Color.Parse("#A855F7")),
            BorderThickness = new Thickness(1),
            Child = _raLeaderboardText
        };
        statusBottomStack.Children.Add(_raLeaderboardPill);

        raHudLayer.Children.Add(statusBottomStack);
        _stageHost.Children.Add(raHudLayer);

        _raBannerTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raBannerTimer.Tick += (_, _) => { _raBannerTimer.Stop(); _raBannerCard.IsVisible = false; };

        _raToastTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4.5) };
        _raToastTimer.Tick += (_, _) => { _raToastTimer.Stop(); _raToastCard.IsVisible = false; };

        _raMeasuredTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raMeasuredTimer.Tick += (_, _) => { _raMeasuredTimer.Stop(); _raMeasuredPill.IsVisible = false; };

        _raLeaderboardTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raLeaderboardTimer.Tick += (_, _) => { _raLeaderboardTimer.Stop(); _raLeaderboardPill.IsVisible = false; };

        _stageHost.PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty) InvalidateStageVisuals(force: true);
        };
        Children.Add(_stageHost);
        Grid.SetRow(_stageHost, 1);

        // 3D Boot Splash
        _bootSplash = new N643DBootOverlay();
        Children.Add(_bootSplash);
        Grid.SetRowSpan(_bootSplash, 2);

        // Pause Overlay
        _pauseOverlay = new EmulationPauseOverlay { IsVisible = false };
        _pauseOverlay.ResumeRequested += () => SetPauseOverlay(false);
        _pauseOverlay.StopRequested += () => StormN64UiState.Instance.StopEmulation();
        _pauseOverlay.SaveSlotRequested += PerformQuickSave;
        _pauseOverlay.LoadSlotRequested += PerformQuickLoad;
        _pauseOverlay.RewindRequested += PerformRewind;
        _pauseOverlay.ResetRequested += () =>
        {
            StormN64UiState.Instance.Emulator.Reset();
            SetPauseOverlay(false);
        };
        Children.Add(_pauseOverlay);
        Grid.SetRowSpan(_pauseOverlay, 2);

        _uiTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(16) };
        _uiTimer.Tick += OnUiTick;

        _shakePulseTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(220) };
        _shakePulseTimer.Tick += (_, _) =>
        {
            _shakePulseTimer.Stop();
            _hudShakeMask = 0;
            PushMasks();
        };

        StormN64UiState.Instance.EmulationStarted += OnEmulationStarted;
        StormN64UiState.Instance.EmulationStopped += OnEmulationStopped;
        N64Loc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshLocalization);
        StormN64UiState.Instance.SettingsSaved += () => Dispatcher.UIThread.Post(() =>
        {
            _fpsHudOverlay.IsVisible = StormN64UiState.Instance.Settings.ShowFpsOverlay;
            _trBtn.IsVisible = StormN64UiState.Instance.Settings.ShowTranslateButton;
            UpdateHardcoreHudButtons();
            EnsureFrameGenLoop();
        });
        StormN64UiState.Instance.SkinOrOverlayChanged += () =>
        {
            _trBtn.IsVisible = StormN64UiState.Instance.Settings.ShowTranslateButton;
            InvalidateStageVisuals(force: true);
            EnsureFrameGenLoop();
        };
        StormN64UiState.Instance.FullscreenChanged += fs =>
        {
            _hudBar.IsVisible = !fs;
            if (!fs) _fsExitBanner.IsVisible = false;
            InvalidateStageVisuals(force: true);
        };

        var emu = StormN64UiState.Instance.Emulator;
        emu.HotkeyTriggered += act => Dispatcher.UIThread.Post(() => HandleGamepadHotkey(act));
        emu.RewindStateChanged += _ => Dispatcher.UIThread.Post(UpdateRewindButtonVisual);
        emu.RaSessionActivated += (session, hardcore) => Dispatcher.UIThread.Post(() =>
        {
            UpdateHardcoreHudButtons();
            ShowStartupBanner(session, hardcore);
        });
        emu.RaAchievementUnlocked += (ach, hardcore) => Dispatcher.UIThread.Post(() => ShowUnlockToast(ach, hardcore));
        emu.RaChallengePrimedChanged += (_, title, isPrimed) => Dispatcher.UIThread.Post(() => UpdateChallengePill(title, isPrimed));
        emu.RaMeasuredProgressUpdated += (_, title, val, target, fmt) => Dispatcher.UIThread.Post(() => ShowMeasuredPill(title, val, target, fmt));
        emu.RaLeaderboardUpdated += (_, title, score, fmt, type) => Dispatcher.UIThread.Post(() => UpdateLeaderboardPill(title, score, fmt, type));

        KeyDown += OnViewKeyDown;
        KeyUp += OnViewKeyUp;
        LostFocus += (_, _) =>
        {
            _keyboardMask = 0;
            StormN64UiState.Instance.Emulator.SetKeyboardRewindHeld(false);
            _pointerOverlayMask = 0;
            _hudShakeMask = 0;
            _shakePulseTimer.Stop();
            PushMasks();
        };
    }

    private void OnEmulationStarted(N64RomRecord rom)
    {
        _pauseOverlay.IsVisible = false;
        _keyboardMask = 0;
        _pointerOverlayMask = 0;
        _hudShakeMask = 0;
        _shakePulseTimer.Stop();
        _shakeBtn.IsVisible = rom.Platform == StormPlatform.N64DD;
        _trBtn.IsVisible = StormN64UiState.Instance.Settings.ShowTranslateButton;
        _fpsHudOverlay.IsVisible = StormN64UiState.Instance.Settings.ShowFpsOverlay;
        _fsExitBanner.IsVisible = false;
        UpdateFastForwardLabel();
        UpdateRewindButtonVisual();
        _raBannerCard.IsVisible = false;
        _raToastCard.IsVisible = false;
        _raChallengePill.IsVisible = false;
        _raMeasuredPill.IsVisible = false;
        _raLeaderboardPill.IsVisible = false;
        UpdateHardcoreHudButtons();
        InvalidateStageVisuals(force: true);
        if (StormN64UiState.Instance.Settings.Show3DBootSplash)
        {
            _bootSplash.PlayForPlatform(rom.Platform, "STORM CORE");
        }
        if (!_uiTimer.IsEnabled) _uiTimer.Start();
        EnsureFrameGenLoop();
        Focus();
    }

    private void OnEmulationStopped()
    {
        _fgLoopActive = false;
        _fgLoopScheduled = false;
        _uiTimer.Stop();
        _shakePulseTimer.Stop();
        _hudShakeMask = 0;
        StormN64UiState.Instance.Emulator.SetKeyboardRewindHeld(false);
        _fsExitBanner.IsVisible = false;
        _fpsHudOverlay.IsVisible = false;
        _lcdViewport.ResetHistory();
        _raBannerTimer.Stop();
        _raToastTimer.Stop();
        _raMeasuredTimer.Stop();
        _raLeaderboardTimer.Stop();
        _raBannerCard.IsVisible = false;
        _raToastCard.IsVisible = false;
        _raChallengePill.IsVisible = false;
        _raMeasuredPill.IsVisible = false;
        _raLeaderboardPill.IsVisible = false;
        _bootSplash.Dismiss();
        _pauseOverlay.IsVisible = false;
    }

    private void RefreshLocalization()
    {
        ToolTip.SetTip(_skinBtn, N64Loc.T("HudSkinBtn"));
        if (!StormN64UiState.Instance.IsEmulationActive)
        {
            _skinLabel.Text = N64Loc.T("HudSkinBtn");
        }
        else
        {
            var plat = StormN64UiState.Instance.Emulator.ActivePlatform;
            if (plat == StormPlatform.None) plat = StormPlatform.N64;
            var palette = N64ConsoleSkinRenderer.ResolvePalette(plat, StormN64UiState.Instance.Settings);
            _skinLabel.Text = palette.DisplayName == "None" ? N64Loc.T("SkinNoneLabel") : palette.DisplayName;
        }

        _ovLabel.Text = N64Loc.T("HudOverlayBtn");
        ToolTip.SetTip(_ovBtn, _ovLabel.Text);
        _rwLabel.Text = N64Loc.T("HudRewindBtn");
        UpdateFastForwardLabel();
        _fsLabel.Text = N64Loc.T("HudFullscreenBtn");
        ToolTip.SetTip(_fsBtn, _fsLabel.Text);
        _svLabel.Text = N64Loc.T("HudSaveStateBtn");
        ToolTip.SetTip(_svBtn, _svLabel.Text);
        _ldLabel.Text = N64Loc.T("HudLoadStateBtn");
        _ssLabel.Text = N64Loc.T("HudScreenshotBtn");
        ToolTip.SetTip(_ssBtn, _ssLabel.Text);
        _psLabel.Text = N64Loc.T("HudPauseBtn");
        ToolTip.SetTip(_psBtn, _psLabel.Text);
        _exLabel.Text = N64Loc.T("HudExitBtn");
        ToolTip.SetTip(_exBtn, _exLabel.Text);
        _shakeLabel.Text = N64Loc.T("HudFdsFlipBtn");
        ToolTip.SetTip(_shakeBtn, _shakeLabel.Text);
        _fsExitBannerLabel.Text = N64Loc.T("HudExitFullscreenBanner");
        UpdateHardcoreHudButtons();
    }

    private void UpdateFastForwardLabel()
    {
        var emu = StormN64UiState.Instance.Emulator;
        bool active = emu.IsFastForward;
        string txt = N64Loc.Format("HudFastForwardFmt", active ? emu.FastForwardMultiplier : 1.0f);
        _ffText.Text = txt;
        Color accent = Color.Parse("#F59E0B");
        _ffBtn.Background = new SolidColorBrush(Color.FromArgb(active ? (byte)115 : (byte)40, accent.R, accent.G, accent.B));
        _ffBtn.BorderBrush = new SolidColorBrush(Color.FromArgb(active ? (byte)255 : (byte)100, accent.R, accent.G, accent.B));
        ToolTip.SetTip(_ffBtn, txt);
    }

    private void UpdateRewindButtonVisual()
    {
        var emu = StormN64UiState.Instance.Emulator;
        bool active = emu.IsRewindActive;
        Color accent = Color.Parse("#38BDF8");
        _rwBtn.Background = new SolidColorBrush(Color.FromArgb(active ? (byte)115 : (byte)40, accent.R, accent.G, accent.B));
        _rwBtn.BorderBrush = new SolidColorBrush(Color.FromArgb(active ? (byte)255 : (byte)100, accent.R, accent.G, accent.B));
        _rwLabel.Text = active
            ? N64Loc.Format("HudRewindSpeedFmt", emu.RewindSpeedMultiplier)
            : N64Loc.T("HudRewindBtn");
    }

    private void UpdateHardcoreHudButtons()
    {
        bool hc = StormN64UiState.Instance.Emulator.IsHardcoreMode;
        _rwBtn.IsEnabled = !hc;
        _rwBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_rwBtn, hc ? N64Loc.T("CoreRewindHardcoreBlocked") : N64Loc.T("HudRewindBtn"));

        _ldBtn.IsEnabled = !hc;
        _ldBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_ldBtn, hc ? N64Loc.T("CoreLoadHardcoreBlocked") : N64Loc.T("HudLoadStateBtn"));
    }

    private void ShowStartupBanner(RaGameSessionInfo session, bool hardcore)
    {
        Color accent = hardcore ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        _raBannerCard.BorderBrush = new SolidColorBrush(accent);
        _raBannerTitle.Foreground = new SolidColorBrush(accent);
        _raBannerTitle.Text = hardcore ? N64Loc.T("RaBannerHardcore") : N64Loc.T("RaBannerCasual");
        _raBannerSub.Text = $"{session.GameTitle}  |  {session.UnlockedCount} / {session.TotalCount}";
        _raBannerCard.IsVisible = true;
        _raBannerTimer.Stop();
        _raBannerTimer.Start();
    }

    private void ShowUnlockToast(RaAchievementInfo ach, bool hardcore)
    {
        if (!StormN64UiState.Instance.Settings.RetroAchievementsNotifications) return;
        Color accent = hardcore ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        _raToastCard.BorderBrush = new SolidColorBrush(accent);
        _raToastBadge.Foreground = new SolidColorBrush(accent);
        string modeTag = hardcore ? N64Loc.T("RaBadgeHardcore") : N64Loc.T("RaBadgeCasual");
        _raToastBadge.Text = N64Loc.Format("RaTrophyUnlockedFmt", modeTag, ach.Points);
        _raToastTitle.Text = ach.Title;
        _raToastDesc.Text = ach.Description;
        _raToastCard.IsVisible = true;
        _raToastTimer.Stop();
        _raToastTimer.Start();
        AuroraTactileFeedbackService.Instance.PlayAchievementChime();
    }

    private void UpdateChallengePill(string title, bool isPrimed)
    {
        if (!StormN64UiState.Instance.Settings.RetroAchievementsChallengeIndicators)
        {
            _raChallengePill.IsVisible = false;
            return;
        }
        var primed = StormN64UiState.Instance.Emulator.GetPrimedAchievementsSnapshot();
        if (primed.Count == 0 && !isPrimed)
        {
            _raChallengePill.IsVisible = false;
            return;
        }
        _raChallengeText.Text = primed.Count > 1
            ? N64Loc.Format("RaChallengeManyFmt", primed.Count, title)
            : N64Loc.Format("RaChallengeSingleFmt", title);
        _raChallengePill.IsVisible = true;
    }

    private void ShowMeasuredPill(string title, int val, int target, string fmt)
    {
        if (!StormN64UiState.Instance.Settings.RetroAchievementsProgressIndicators) return;
        string progress = !string.IsNullOrWhiteSpace(fmt) ? fmt : $"{val}/{target}";
        _raMeasuredText.Text = $"{title}: {progress}";
        _raMeasuredPill.IsVisible = true;
        _raMeasuredTimer.Stop();
        _raMeasuredTimer.Start();
    }

    private void UpdateLeaderboardPill(string title, int score, string fmt, StormRaEventType type)
    {
        if (!StormN64UiState.Instance.Settings.RetroAchievementsShowLeaderboardPopups) return;
        string valText = !string.IsNullOrWhiteSpace(fmt) ? fmt : score.ToString();
        _raLeaderboardText.Text = type switch
        {
            StormRaEventType.LeaderboardStarted => N64Loc.Format("RaLbBannerFmt", title),
            StormRaEventType.LeaderboardUpdated => $"{title}: {valText}",
            StormRaEventType.LeaderboardTriggered => N64Loc.Format("RaLbSubmittedFmt", title, valText),
            StormRaEventType.LeaderboardCanceled => N64Loc.Format("RaLbCanceledFmt", title),
            _ => $"{title}: {valText}",
        };
        _raLeaderboardPill.IsVisible = true;
        _raLeaderboardTimer.Stop();
        if (type is StormRaEventType.LeaderboardTriggered or StormRaEventType.LeaderboardCanceled)
        {
            _raLeaderboardTimer.Start();
        }
    }

    private void OnUiTick(object? sender, EventArgs e)
    {
        if (!StormN64UiState.Instance.IsEmulationActive || StormN64UiState.Instance.IsPaused) return;

        var emu = StormN64UiState.Instance.Emulator;
        emu.PollRaEvents();

        if (ShouldRunFgLoop())
        {
            EnsureFrameGenLoop();
        }
        else
        {
            _fgLoopActive = false;
        }

        if (!_fgLoopActive && !_fgLoopScheduled)
        {
            PushFrameToViewport();
        }

        uint gpMask = emu.Gamepad.PollButtonMask(out _, out _);
        bool gpConnected = emu.Gamepad.IsConnected;
        bool gpChanged = gpConnected != _lastGpConnected;
        if (gpChanged)
        {
            _lastGpConnected = gpConnected;
            if (gpConnected && StormN64UiState.Instance.Settings.HideTouchOnGamepad)
            {
                ReleaseOverlayButtons();
            }
        }
        uint visualMask = _keyboardMask | _pointerOverlayMask | _hudShakeMask | gpMask;
        if (visualMask != _lastOverlayMask || gpChanged)
        {
            _lastOverlayMask = visualMask;
            RefreshOverlayBitmapOnly(visualMask);
        }

        UpdateFastForwardLabel();
        var metrics = StormN64UiState.Instance.LastMetrics;
        if (metrics.Width > 0)
        {
            string rumbleTxt = metrics.RumbleIntensity > 0.05f ? N64Loc.T("HudRumbleSuffix") : string.Empty;
            string fgTxt = StormN64UiState.Instance.Settings.FrameGeneration ? " | FG 120" : string.Empty;
            _statsText.Text = $"{metrics.MeasuredFps:0.0} FPS{fgTxt} | {metrics.ActiveCore} ({metrics.Width}x{metrics.Height}){rumbleTxt}";
            if (_fpsHudOverlay.IsVisible)
            {
                _fpsHudText.Text = $"{metrics.MeasuredFps:0.0} FPS{fgTxt}  |  {metrics.FrameTimeMs:0.0} ms  |  {metrics.ActiveCore}";
            }
        }
    }

    private static bool ShouldRunFgLoop()
    {
        var st = StormN64UiState.Instance;
        return st.Settings.FrameGeneration &&
               st.IsEmulationActive &&
               !st.IsPaused &&
               st.Emulator.IsRunning &&
               !st.Emulator.IsPaused;
    }

    private void EnsureFrameGenLoop()
    {
        if (!ShouldRunFgLoop())
        {
            _fgLoopActive = false;
            return;
        }

        if (_fgLoopScheduled) return;
        if (TopLevel.GetTopLevel(this) == null) return;

        _fgLoopActive = true;
        ScheduleNextFgFrame();
    }

    private void ScheduleNextFgFrame()
    {
        if (_fgLoopScheduled) return;
        if (!ShouldRunFgLoop())
        {
            _fgLoopActive = false;
            return;
        }

        var top = TopLevel.GetTopLevel(this);
        if (top == null)
        {
            _fgLoopActive = false;
            return;
        }

        _fgLoopScheduled = true;
        top.RequestAnimationFrame(_ =>
        {
            _fgLoopScheduled = false;
            if (!ShouldRunFgLoop())
            {
                _fgLoopActive = false;
                return;
            }

            _fgLoopActive = true;
            PushFrameToViewport();
            ScheduleNextFgFrame();
        });
    }

    private void PushFrameToViewport()
    {
        var emu = StormN64UiState.Instance.Emulator;
        var settings = StormN64UiState.Instance.Settings;
        var effectiveFilter = emu.ResolveEffectiveVideoFilter(settings);

        var plat = emu.ActivePlatform == StormPlatform.None ? StormPlatform.N64 : emu.ActivePlatform;
        var activeProf = settings.GetOverlayProfileForPlatform(plat);
        _lcdViewport.UpdateFromSession(
            emu,
            effectiveFilter,
            settings.FsrSharpness,
            settings.FsrQualityMode,
            settings.FrameGeneration,
            settings.Depth3dMode,
            settings.Depth3dStrength,
            activeProf.RetroArchShaderPath);

        if (_lcdViewport.SourceWidth > 0 && _lcdViewport.SourceHeight > 0 &&
            (_lcdW != _lcdViewport.SourceWidth || _lcdH != _lcdViewport.SourceHeight))
        {
            _lcdW = _lcdViewport.SourceWidth;
            _lcdH = _lcdViewport.SourceHeight;
            InvalidateStageVisuals(force: true);
        }
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _fgLoopActive = false;
        _fgLoopScheduled = false;
        base.OnDetachedFromVisualTree(e);
    }

    private void InvalidateStageVisuals(bool force)
    {
        int w = (int)Math.Round(_stageHost.Bounds.Width);
        int h = (int)Math.Round(_stageHost.Bounds.Height);
        if (w < 64 || h < 64) return;

        var settings = StormN64UiState.Instance.Settings;
        var plat = StormN64UiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.N64;
        _shakeBtn.IsVisible = plat == StormPlatform.N64DD;

        int natW = _lcdW > 0 ? _lcdW : 256;
        int natH = _lcdH > 0 ? _lcdH : 240;

        var palette = N64ConsoleSkinRenderer.ResolvePalette(plat, settings);
        _skinLabel.Text = palette.DisplayName == "None" ? N64Loc.T("SkinNoneLabel") : palette.DisplayName;

        var vp = N64ConsoleSkinRenderer.ComputeScreenViewport(w, h, natW, natH, plat, settings);
        _lastViewportRect = vp;
        var activeProf = settings.GetOverlayProfileForPlatform(plat);
        int rot = activeProf.ScreenRect?.RotationDeg ?? 0;
        bool rotSwap = rot == 90 || rot == 270;
        double imgW = rotSwap ? vp.Height : vp.Width;
        double imgH = rotSwap ? vp.Width : vp.Height;
        double imgX = vp.X + (vp.Width - imgW) * 0.5;
        double imgY = vp.Y + (vp.Height - imgH) * 0.5;

        _lcdViewport.Width = imgW;
        _lcdViewport.Height = imgH;
        _lcdViewport.Margin = new Thickness(imgX, imgY, 0, 0);
        _lcdViewport.RenderTransformOrigin = new RelativePoint(0.5, 0.5, RelativeUnit.Relative);
        _lcdViewport.RenderTransform = rot != 0 ? new RotateTransform(rot) : null;
        _lcdViewport.InvalidateVisual();

        var prof = settings.GetOverlayProfileForPlatform(plat);
        bool hideSkin = N64ConsoleSkinRenderer.ShouldHideSkinForScreen(plat, settings);
        bool showBezel = hideSkin &&
                         prof.BezelTheme != SystemBezelTheme.None &&
                         (prof.ScreenRect?.ScreenPreset ?? 0) != 2 &&
                         !(StormN64UiState.Instance.IsFullscreen && (prof.ScreenRect?.HideSkinInFullscreen ?? true));

        _chassisImage.IsVisible = !hideSkin || showBezel;
        string skinKey = $"{w}x{h}|{plat}|{settings.ConsoleSkinEnabled}|{palette.DisplayName}|{settings.SkinNightDimming}|{hideSkin}|{showBezel}|{prof.BezelTheme}|{prof.CustomBezelPath}|{prof.BezelDimmingPercent}|{vp.X},{vp.Y},{vp.Width},{vp.Height}";
        if ((!hideSkin || showBezel) && (force || skinKey != _lastSkinKey || _lastSkinPlatform != plat))
        {
            _lastSkinKey = skinKey;
            _lastSkinPlatform = plat;
            _chassisImage.Source = !hideSkin
                ? N64ConsoleSkinRenderer.RenderChassisBitmap(w, h, vp, plat, palette, settings.SkinNightDimming)
                : N64BezelRenderer.RenderBezelBitmap(w, h, vp, plat, prof);
        }

        string ovKey = $"{w}x{h}|{plat}|{prof.OverlayLayout}|{prof.ButtonStyle}|{prof.Opacity:0.00}|{prof.Scale:0.00}|{prof.ShowControlsDeck}|{prof.ShowPlatformActions}|{prof.ShowTurboButtons}|{prof.SeparateABButtons}|{prof.AbSpacingPercent}|{prof.BezelTheme}|{vp.X},{vp.Y}";
        if (force || ovKey != _lastOverlayKey)
        {
            _lastOverlayKey = ovKey;
            _hitboxes = N64OverlayRenderer.ComputeHitboxes(w, h, prof, plat);
            RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
        }
    }

    private void RefreshOverlayBitmapOnly(uint pressedMask)
    {
        int w = (int)Math.Round(_stageHost.Bounds.Width);
        int h = (int)Math.Round(_stageHost.Bounds.Height);
        if (w < 64 || h < 64) return;

        var settings = StormN64UiState.Instance.Settings;
        var plat = StormN64UiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.N64;
        var prof = settings.GetOverlayProfileForPlatform(plat);
        var vp = _lastViewportRect.Width > 0
            ? _lastViewportRect
            : new Rect(_lcdViewport.Margin.Left, _lcdViewport.Margin.Top, _lcdViewport.Width, _lcdViewport.Height);
        bool hideDeck = !settings.ShowTouchControls ||
            (settings.HideTouchOnGamepad && StormN64UiState.Instance.Emulator.Gamepad.IsConnected);
        _overlayImage.Source = N64OverlayRenderer.RenderOverlayBitmap(w, h, vp, plat, prof, pressedMask, _pointerOverlayTurboMask, hideControlsDeck: hideDeck);
    }

    private void OnOverlayPointerPressed(object? sender, PointerPressedEventArgs e)
    {
        Focus();
        var s = StormN64UiState.Instance.Settings;
        if (!s.ShowTouchControls || (s.HideTouchOnGamepad && StormN64UiState.Instance.Emulator.Gamepad.IsConnected))
        {
            return;
        }
        _isPointerDownOnOverlay = true;
        e.Pointer.Capture(_overlayImage);
        Point pos = e.GetPosition(_overlayImage);
        UpdatePointerHit(pos);
        UpdateZapperPointer(pos, pressed: true);
    }

    private void OnOverlayPointerMoved(object? sender, PointerEventArgs e)
    {
        if (_isPointerDownOnOverlay)
        {
            Point pos = e.GetPosition(_overlayImage);
            UpdatePointerHit(pos);
            UpdateZapperPointer(pos, pressed: true);
        }
    }

    private void OnOverlayPointerReleased(object? sender, PointerReleasedEventArgs e)
    {
        if (e.Pointer.Captured == _overlayImage)
        {
            e.Pointer.Capture(null);
        }
        UpdateZapperPointer(e.GetPosition(_overlayImage), pressed: false);
        ReleaseOverlayButtons();
    }

    private void UpdateZapperPointer(Point p, bool pressed) { }

    private void ReleaseOverlayButtons()
    {
        _isPointerDownOnOverlay = false;
        _pointerOverlayMask = 0;
        _pointerOverlayTurboMask = 0;
        PushMasks();
        RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
    }

    private void UpdatePointerHit(Point p)
    {
        uint mask = 0;
        uint turboMask = 0;
        foreach (var hb in _hitboxes)
        {
            if (hb.Bounds.Contains(p))
            {
                if (hb.IsTurbo) turboMask |= (uint)hb.Key;
                else mask |= (uint)hb.Key;
            }
        }
        if (mask != _pointerOverlayMask || turboMask != _pointerOverlayTurboMask)
        {
            _pointerOverlayMask = mask;
            _pointerOverlayTurboMask = turboMask;
            PushMasks();
            RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
        }
    }

    private void OnStagePointerMoved(object? sender, PointerEventArgs e)
    {
        if (!StormN64UiState.Instance.IsFullscreen)
        {
            if (_fsExitBanner.IsVisible) _fsExitBanner.IsVisible = false;
            return;
        }

        Point pos = e.GetPosition(_stageHost);
        if (pos.Y <= 54)
        {
            if (!_fsExitBanner.IsVisible) _fsExitBanner.IsVisible = true;
        }
        else if (pos.Y > 74 && _fsExitBanner.IsVisible)
        {
            _fsExitBanner.IsVisible = false;
        }
    }

    private void PushMasks()
    {
        var emu = StormN64UiState.Instance.Emulator;
        emu.SetKeyboardMask(_keyboardMask);
        emu.SetOverlayMask(_pointerOverlayMask | _hudShakeMask);
        emu.SetKeyboardTurboMask(_keyboardTurboMask);
        emu.SetOverlayTurboMask(_pointerOverlayTurboMask);
    }

    private void TriggerFdsFlipSide()
    {
        StormN64UiState.Instance.Emulator.Flip64ddDiskSide();
        StormN64UiState.Instance.NotifyStatus(N64Loc.T("HudDdFlipDone"));
        Focus();
    }

    private void OnViewKeyDown(object? sender, KeyEventArgs e)
    {
        if (e.Source is TextBox || TopLevel.GetTopLevel(this)?.FocusManager?.GetFocusedElement() is TextBox)
        {
            return;
        }

        var settings = StormN64UiState.Instance.Settings;
        if (e.Key == Key.Escape || MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Pause", Key.P))
        {
            TogglePauseMenu();
            e.Handled = true;
            return;
        }
        if (_pauseOverlay.IsVisible)
        {
            return;
        }

        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "ShowFps", Key.F3))
        {
            settings.ShowFpsOverlay = !settings.ShowFpsOverlay;
            _fpsHudOverlay.IsVisible = settings.ShowFpsOverlay;
            StormN64UiState.Instance.SaveSettings();
            StormN64UiState.Instance.NotifyStatus(N64Loc.T(settings.ShowFpsOverlay ? "HudFpsOverlayOn" : "HudFpsOverlayOff"));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "QuickSave", Key.F5))
        {
            PerformQuickSave(_activeSlot);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "SlotPrev", Key.F6))
        {
            _activeSlot = (_activeSlot + N64EmulatorSession.SavestateSlotCount - 1) % N64EmulatorSession.SavestateSlotCount;
            StormN64UiState.Instance.NotifyStatus(N64Loc.Format("HudSlotSelectedFmt", _activeSlot + 1));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "SlotNext", Key.F7))
        {
            _activeSlot = (_activeSlot + 1) % N64EmulatorSession.SavestateSlotCount;
            StormN64UiState.Instance.NotifyStatus(N64Loc.Format("HudSlotSelectedFmt", _activeSlot + 1));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "QuickLoad", Key.F8))
        {
            PerformQuickLoad(_activeSlot);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Reset", Key.F9))
        {
            StormN64UiState.Instance.Emulator.Reset();
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Screenshot", Key.F12))
        {
            TakeScreenshot();
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Mute", Key.M))
        {
            settings.AudioMuted = !settings.AudioMuted;
            StormN64UiState.Instance.SaveSettings();
            StormN64UiState.Instance.NotifyStatus(N64Loc.T(settings.AudioMuted ? "HudAudioMuted" : "HudAudioUnmuted"));
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "VolumeUp") ||
            ((e.KeyModifiers & KeyModifiers.Control) == 0 && e.Key is Key.VolumeUp or Key.OemPlus or Key.Add))
        {
            settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume + 0.1f, 2), 0.0f, 2.0f);
            settings.AudioMuted = false;
            StormN64UiState.Instance.SaveSettings();
            StormN64UiState.Instance.NotifyStatus(N64Loc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "VolumeDown") ||
            ((e.KeyModifiers & KeyModifiers.Control) == 0 && e.Key is Key.VolumeDown or Key.OemMinus or Key.Subtract))
        {
            settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume - 0.1f, 2), 0.0f, 2.0f);
            StormN64UiState.Instance.SaveSettings();
            StormN64UiState.Instance.NotifyStatus(N64Loc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
            e.Handled = true;
            return;
        }

        if (MatchesBinding(e.Key, settings.KeyBindings, "OpenMenu"))
        {
            TogglePauseMenu();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "ToggleTouchControls"))
        {
            settings.ShowTouchControls = !settings.ShowTouchControls;
            RefreshOverlayBitmapOnly(0);
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "LockScreenView"))
        {
            settings.ScreenViewLocked = !settings.ScreenViewLocked;
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "HoldFastForward"))
        {
            var emu = StormN64UiState.Instance.Emulator;
            if (!emu.IsFastForward) { emu.SetFastForward(true, settings.FastForwardMultiplier); UpdateFastForwardLabel(); }
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "FastForward"))
        {
            var emu = StormN64UiState.Instance.Emulator;
            if (string.Equals(settings.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase))
            {
                if (!emu.IsFastForward) { emu.SetFastForward(true, settings.FastForwardMultiplier); UpdateFastForwardLabel(); }
            }
            else
            {
                ToggleFastForward();
            }
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "Rewind"))
        {
            var emu = StormN64UiState.Instance.Emulator;
            if (emu.IsHardcoreMode || !StormN64UiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("rewind"))
            {
                StormN64UiState.Instance.NotifyStatus(N64Loc.T("CoreRewindHardcoreBlocked"));
            }
            else
            {
                emu.SetKeyboardRewindHeld(true);
            }
            e.Handled = true;
            return;
        }

        uint bit = MapKeyToMask(e.Key, settings.KeyBindings);
        uint turboBit = MapKeyToTurboMask(e.Key, settings.KeyBindings);
        if (bit != 0 || turboBit != 0)
        {
            _keyboardMask |= bit;
            _keyboardTurboMask |= turboBit;
            PushMasks();
            e.Handled = true;
        }
    }

    private void OnViewKeyUp(object? sender, KeyEventArgs e)
    {
        if (_pauseOverlay.IsVisible || e.Source is TextBox || TopLevel.GetTopLevel(this)?.FocusManager?.GetFocusedElement() is TextBox)
        {
            return;
        }
        var settings = StormN64UiState.Instance.Settings;
        if (MatchesBinding(e.Key, settings.KeyBindings, "HoldFastForward"))
        {
            StormN64UiState.Instance.Emulator.SetFastForward(false, 1.0f);
            UpdateFastForwardLabel();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "Rewind"))
        {
            StormN64UiState.Instance.Emulator.SetKeyboardRewindHeld(false);
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "FastForward") &&
            string.Equals(settings.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase))
        {
            StormN64UiState.Instance.Emulator.SetFastForward(false, 1.0f);
            UpdateFastForwardLabel();
            e.Handled = true;
            return;
        }

        uint bit = MapKeyToMask(e.Key, settings.KeyBindings);
        uint turboBit = MapKeyToTurboMask(e.Key, settings.KeyBindings);
        if (bit != 0 || turboBit != 0)
        {
            _keyboardMask &= ~bit;
            _keyboardTurboMask &= ~turboBit;
            PushMasks();
            e.Handled = true;
        }
    }

    private static uint MapKeyToTurboMask(Key key, Dictionary<string, string> map)
    {
        if (MatchesBinding(key, map, "TurboA")) return (uint)StormKeyMask.A;
        if (MatchesBinding(key, map, "TurboB")) return (uint)StormKeyMask.B;
        return 0;
    }

    private static bool MatchesBinding(Key key, Dictionary<string, string> map, string action)
    {
        return map.TryGetValue(action, out string? name) &&
               Enum.TryParse<Key>(name, true, out var parsed) &&
               parsed == key;
    }

    private static bool MatchesBindingOrDefault(Key key, Dictionary<string, string> map, string action, Key fallback)
    {
        if (map.TryGetValue(action, out string? name) && Enum.TryParse<Key>(name, true, out var parsed))
        {
            return parsed == key;
        }
        return key == fallback;
    }

    private static uint MapKeyToMask(Key key, Dictionary<string, string> map)
    {
        if (MatchesBinding(key, map, "Up")) return (uint)StormKeyMask.Up;
        if (MatchesBinding(key, map, "Down")) return (uint)StormKeyMask.Down;
        if (MatchesBinding(key, map, "Left")) return (uint)StormKeyMask.Left;
        if (MatchesBinding(key, map, "Right")) return (uint)StormKeyMask.Right;
        if (MatchesBinding(key, map, "A")) return (uint)StormKeyMask.A;
        if (MatchesBinding(key, map, "B")) return (uint)StormKeyMask.B;
        if (MatchesBinding(key, map, "Z")) return (uint)StormKeyMask.Z;
        if (MatchesBinding(key, map, "L")) return (uint)StormKeyMask.L;
        if (MatchesBinding(key, map, "R")) return (uint)StormKeyMask.R;
        if (MatchesBinding(key, map, "Start")) return (uint)StormKeyMask.Start;
        if (MatchesBinding(key, map, "DdFlip")) return (uint)StormKeyMask.DdFlip;
        if (MatchesBinding(key, map, "DdEject")) return (uint)StormKeyMask.DdEject;
        if (MatchesBinding(key, map, "AleckCoin") || MatchesBinding(key, map, "Coin")) return (uint)StormKeyMask.AleckCoin;
        if (MatchesBinding(key, map, "Power")) return (uint)StormKeyMask.Power;
        return 0;
    }

    private void CyclePlatformSkin()
    {
        var s = StormN64UiState.Instance.Settings;
        var plat = StormN64UiState.Instance.Emulator.ActivePlatform;
        if (!s.ConsoleSkinEnabled)
        {
            s.ConsoleSkinEnabled = true;
            if (plat == StormPlatform.N64DD && s.N64DdConsoleSkin == N64DdConsoleSkin.None) s.N64DdConsoleSkin = N64DdConsoleSkin.Charcoal;
            else if (plat == StormPlatform.Ique && s.IqueConsoleSkin == IqueConsoleSkin.None) s.IqueConsoleSkin = IqueConsoleSkin.ClassicSlate;
            else if (plat == StormPlatform.Aleck64 && s.Aleck64ConsoleSkin == Aleck64ConsoleSkin.None) s.Aleck64ConsoleSkin = Aleck64ConsoleSkin.ArcadeRed;
            else if (s.N64ConsoleSkin == N64ConsoleSkin.None) s.N64ConsoleSkin = N64ConsoleSkin.Charcoal;
            StormN64UiState.Instance.NotifySkinOrOverlayChanged();
            Focus();
            return;
        }

        bool turnedOff = false;
        switch (plat)
        {
            case StormPlatform.N64DD:
                s.N64DdConsoleSkin = (N64DdConsoleSkin)(((int)s.N64DdConsoleSkin + 1) % Enum.GetValues<N64DdConsoleSkin>().Length);
                turnedOff = s.N64DdConsoleSkin == N64DdConsoleSkin.None;
                break;
            case StormPlatform.Ique:
                s.IqueConsoleSkin = (IqueConsoleSkin)(((int)s.IqueConsoleSkin + 1) % Enum.GetValues<IqueConsoleSkin>().Length);
                turnedOff = s.IqueConsoleSkin == IqueConsoleSkin.None;
                break;
            case StormPlatform.Aleck64:
                s.Aleck64ConsoleSkin = (Aleck64ConsoleSkin)(((int)s.Aleck64ConsoleSkin + 1) % Enum.GetValues<Aleck64ConsoleSkin>().Length);
                turnedOff = s.Aleck64ConsoleSkin == Aleck64ConsoleSkin.None;
                break;
            default:
                s.N64ConsoleSkin = (N64ConsoleSkin)(((int)s.N64ConsoleSkin + 1) % Enum.GetValues<N64ConsoleSkin>().Length);
                turnedOff = s.N64ConsoleSkin == N64ConsoleSkin.None;
                break;
        }
        if (turnedOff) s.ConsoleSkinEnabled = false;
        StormN64UiState.Instance.NotifySkinOrOverlayChanged();
        Focus();
    }

    private void ToggleControlsDeck()
    {
        var plat = StormN64UiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.N64;
        var prof = StormN64UiState.Instance.Settings.GetOverlayProfileForPlatform(plat);
        prof.ShowControlsDeck = !prof.ShowControlsDeck;
        StormN64UiState.Instance.NotifySkinOrOverlayChanged();
        Focus();
    }

    private void ToggleFastForward() => SetHudFastForwardActive(!StormN64UiState.Instance.Emulator.IsFastForward);

    private void SetHudFastForwardActive(bool enabled)
    {
        var emu = StormN64UiState.Instance.Emulator;
        float mult = StormN64UiState.Instance.Settings.FastForwardMultiplier;
        emu.SetFastForward(enabled, mult);
        UpdateFastForwardLabel();
        UpdateRewindButtonVisual();
        Focus();
    }

    private void SetHudRewindActive(bool enabled, bool fromHold)
    {
        var emu = StormN64UiState.Instance.Emulator;
        emu.SetRewindActive(enabled, momentaryHold: fromHold);
        UpdateRewindButtonVisual();
        UpdateFastForwardLabel();
        Focus();
    }

    private void OpenFastForwardSpeedRadial()
    {
        var settings = StormN64UiState.Instance.Settings;
        _speedRadialOverlay.ShowWheel(
            isRewind: false,
            currentMultiplier: settings.FastForwardMultiplier,
            onSelectSpeed: mult =>
            {
                settings.FastForwardMultiplier = mult;
                StormN64UiState.Instance.SaveSettings();
                SetHudFastForwardActive(true);
            });
    }

    private void OpenRewindSpeedRadial()
    {
        var settings = StormN64UiState.Instance.Settings;
        _speedRadialOverlay.ShowWheel(
            isRewind: true,
            currentMultiplier: settings.RewindSpeedMultiplier,
            onSelectSpeed: mult =>
            {
                settings.RewindSpeedMultiplier = mult;
                StormN64UiState.Instance.Emulator.SetRewindSpeed(mult);
                StormN64UiState.Instance.SaveSettings();
                UpdateRewindButtonVisual();
            });
    }

    private void TogglePauseMenu() => SetPauseOverlay(!_pauseOverlay.IsVisible);

    private void SetPauseOverlay(bool open)
    {
        _pauseOverlay.IsVisible = open;
        if (open)
        {
            _keyboardMask = 0;
            StormN64UiState.Instance.Emulator.SetKeyboardRewindHeld(false);
            _pointerOverlayMask = 0;
            PushMasks();
        }
        StormN64UiState.Instance.SetPaused(open);
        if (open)
        {
            _fgLoopActive = false;
            _pauseOverlay.RefreshOnOpen();
        }
        else
        {
            EnsureFrameGenLoop();
            Focus();
        }
    }

    private void PerformQuickSave(int slot)
    {
        _activeSlot = slot;
        var emu = StormN64UiState.Instance.Emulator;
        if (emu.SaveState(slot))
        {
            byte[] snap = [];
            emu.CopyCurrentFrameBgra(ref snap, out int w, out int h);
            if (snap.Length > 0)
            {
                string thumbPath = StormN64Paths.GetSaveStateThumbnailPath(emu.ActiveRomKey, slot);
                BitmapHelper.SaveBgraPng(snap, w, h, thumbPath);
            }
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
        }
    }

    private void PerformQuickLoad(int slot)
    {
        if (StormN64UiState.Instance.Emulator.IsHardcoreMode ||
            !StormN64UiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("loadstate"))
        {
            StormN64UiState.Instance.NotifyStatus(N64Loc.T("CoreLoadHardcoreBlocked"));
            return;
        }
        _activeSlot = slot;
        if (StormN64UiState.Instance.Emulator.LoadState(slot))
        {
            PushFrameToViewport();
            if (_pauseOverlay.IsVisible)
            {
                SetPauseOverlay(false);
            }
            AuroraTactileFeedbackService.Instance.PlayClick();
        }
    }

    private void HandleGamepadHotkey(string action)
    {
        if (!StormN64UiState.Instance.IsEmulationActive) return;
        var settings = StormN64UiState.Instance.Settings;
        if (_pauseOverlay.IsVisible)
        {
            if (string.Equals(action, "OpenMenu", StringComparison.OrdinalIgnoreCase) ||
                string.Equals(action, "Pause", StringComparison.OrdinalIgnoreCase))
            {
                SetPauseOverlay(false);
            }
            return;
        }
        switch (action)
        {
            case "OpenMenu":
            case "Pause":
                TogglePauseMenu();
                break;
            case "QuickSave":
                PerformQuickSave(_activeSlot);
                break;
            case "QuickLoad":
                PerformQuickLoad(_activeSlot);
                break;
            case "SlotPrev":
                _activeSlot = (_activeSlot + N64EmulatorSession.SavestateSlotCount - 1) % N64EmulatorSession.SavestateSlotCount;
                StormN64UiState.Instance.NotifyStatus(N64Loc.Format("HudSlotSelectedFmt", _activeSlot + 1));
                break;
            case "SlotNext":
                _activeSlot = (_activeSlot + 1) % N64EmulatorSession.SavestateSlotCount;
                StormN64UiState.Instance.NotifyStatus(N64Loc.Format("HudSlotSelectedFmt", _activeSlot + 1));
                break;
            case "Screenshot":
                TakeScreenshot();
                break;
            case "ToggleTouchControls":
                settings.ShowTouchControls = !settings.ShowTouchControls;
                RefreshOverlayBitmapOnly(0);
                break;
            case "LockScreenView":
                settings.ScreenViewLocked = !settings.ScreenViewLocked;
                break;
            case "ShowFps":
                settings.ShowFpsOverlay = !settings.ShowFpsOverlay;
                _fpsHudOverlay.IsVisible = settings.ShowFpsOverlay;
                StormN64UiState.Instance.SaveSettings();
                StormN64UiState.Instance.NotifyStatus(N64Loc.T(settings.ShowFpsOverlay ? "HudFpsOverlayOn" : "HudFpsOverlayOff"));
                break;
            case "Mute":
                settings.AudioMuted = !settings.AudioMuted;
                StormN64UiState.Instance.SaveSettings();
                StormN64UiState.Instance.NotifyStatus(N64Loc.T(settings.AudioMuted ? "HudAudioMuted" : "HudAudioUnmuted"));
                break;
            case "VolumeUp":
                settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume + 0.1f, 2), 0.0f, 2.0f);
                settings.AudioMuted = false;
                StormN64UiState.Instance.SaveSettings();
                StormN64UiState.Instance.NotifyStatus(N64Loc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
                break;
            case "VolumeDown":
                settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume - 0.1f, 2), 0.0f, 2.0f);
                StormN64UiState.Instance.SaveSettings();
                StormN64UiState.Instance.NotifyStatus(N64Loc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
                break;
        }
    }

    private void PerformRewind()
    {
        if (StormN64UiState.Instance.Emulator.IsHardcoreMode ||
            !StormN64UiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("rewind"))
        {
            StormN64UiState.Instance.NotifyStatus(N64Loc.T("CoreRewindHardcoreBlocked"));
            return;
        }
        if (StormN64UiState.Instance.Emulator.RewindStep())
        {
            PushFrameToViewport();
            StormN64UiState.Instance.NotifyStatus(N64Loc.T("HudRewindDone"));
        }
    }

    private void TakeScreenshot()
    {
        try
        {
            byte[] snap = [];
            int bytes = StormN64UiState.Instance.Emulator.CopyCurrentFrameBgra(ref snap, out int w, out int h);
            if (bytes <= 0) return;
            string key = StormN64Paths.SanitizeFileKey(StormN64UiState.Instance.Emulator.ActiveRomKey);
            string file = Path.Combine(StormN64Paths.ScreenshotsDirectory, $"{key}_{DateTime.Now:yyyyMMdd_HHmmss}.png");
            BitmapHelper.SaveBgraPng(snap, w, h, file);
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
            StormN64UiState.Instance.NotifyStatus(N64Loc.Format("HudScreenshotSavedFmt", Path.GetFileName(file)));
        }
        catch (Exception ex)
        {
            StormN64UiState.Instance.NotifyStatus(N64Loc.Format("HudScreenshotErrFmt", ex.Message));
        }
    }

    private static (TextBlock Label, Border Btn) CreateGestureHudPill(AuroraIconKind icon, string text, Color accent)
    {
        var btn = new Border
        {
            Height = 28,
            Margin = new Thickness(0, 2, 6, 2),
            Padding = new Thickness(8, 2),
            Background = new SolidColorBrush(Color.FromArgb(40, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(100, accent.R, accent.G, accent.B)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(7),
            Cursor = new Cursor(StandardCursorType.Hand),
            VerticalAlignment = VerticalAlignment.Center
        };
        ToolTip.SetTip(btn, text);
        var s = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock { Text = text, FontSize = 11, FontWeight = FontWeight.Medium, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(tb);
        btn.Child = s;
        return (tb, btn);
    }

    private static (TextBlock Label, Button Btn) CreateHudPill(AuroraIconKind icon, string text, Color accent, Action onClick)
    {
        var btn = new Button
        {
            Height = 28,
            Margin = new Thickness(0, 2, 6, 2),
            Padding = new Thickness(8, 2),
            Background = new SolidColorBrush(Color.FromArgb(40, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(100, accent.R, accent.G, accent.B)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(7),
            Cursor = new Cursor(StandardCursorType.Hand),
            VerticalAlignment = VerticalAlignment.Center
        };
        ToolTip.SetTip(btn, text);
        var s = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock { Text = text, FontSize = 11, FontWeight = FontWeight.Medium, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(tb);
        btn.Content = s;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return (tb, btn);
    }
}
