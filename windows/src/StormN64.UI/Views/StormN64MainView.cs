// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Platform;
using Storm.AuroraFluid.Kit.Services;
using StormN64.Core.Configuration;
using StormN64.Core.Library;
using StormN64.Core.Localization;
using StormN64.Core.Native;
using StormN64.Core.Subsystems;
using StormN64.UI.Common;
using StormN64.UI.Views.Bento;
using StormN64.UI.Views.Calibration;
using StormN64.UI.Views.Emulation;
using StormN64.UI.Views.Inspector;
using StormN64.UI.Views.Modals;
using StormN64.UI.Views.Navigation;
using StormN64.UI.Views.Sections;
using StormN64.UI.Views.Settings;
using StormN64.UI.Views.Skins;
using StormN64.UI.Views.StatusBar;
using StormN64.UI.Views.TitleBar;
using StormN64.UI.Windows;

namespace StormN64.UI.Views;

public class StormN64MainView : Grid
{
    private readonly Window? _hostWindow;
    private readonly CustomTitleBar? _titleBar;
    private readonly Grid _bodyHeaderGrid;
    private readonly Grid _centerGrid;
    private readonly NavRailView _navRail;
    private readonly NavDockView _navDock;
    private readonly BentoWorkspaceView _bentoWorkspace;
    private readonly CatalogView _catalogView;
    private readonly N64SkinAndOverlayViews _skinsView;
    private readonly AchievementsView _achievementsView;
    private readonly NetplayView _netplayView;
    private readonly PlayerStatsView _statsView;
    private readonly SettingsView _settingsView;
    private readonly RomInspectorPane _inspectorPane;
    private readonly SingleScreenSessionView _emulationView;
    private readonly StormStatusBar _statusBar;
    private readonly DropImportOverlay _dropOverlay;
    private readonly StormTvCalibrationBackgroundControl _tvCalibrationBg;
    private readonly AuroraModalHost _modalHost;

    private SettingsWindow? _settingsWindow;
    private AuroraSearchBox? _searchBox;
    private Button? _fileMenuBtn;
    private Button? _emuMenuBtn;
    private Button? _toolsMenuBtn;
    private Button? _skinsMenuBtn;
    private Button? _configMenuBtn;
    private Button? _helpMenuBtn;
    private TextBlock? _stormTitleText;
    private TextBlock? _gbcaTitleText;
    private TextBlock? _subTitleText;

    public StormN64MainView(Window? hostWindow = null, bool includeTitleBar = true)
    {
        _hostWindow = hostWindow;
        ClipToBounds = true;
        Focusable = true;

        int rowOffset = includeTitleBar ? 1 : 0;
        int totalRows = includeTitleBar ? 4 : 3;
        RowDefinitions = includeTitleBar
            ? new RowDefinitions("Auto,Auto,*,Auto")
            : new RowDefinitions("Auto,*,Auto");

        _tvCalibrationBg = new StormTvCalibrationBackgroundControl { IsVisible = false };
        Children.Add(_tvCalibrationBg);
        Grid.SetRowSpan(_tvCalibrationBg, totalRows);

        if (includeTitleBar)
        {
            _titleBar = new CustomTitleBar(_hostWindow);
            Children.Add(_titleBar);
            Grid.SetRow(_titleBar, 0);
        }

        _bodyHeaderGrid = BuildTopCommandAndHeader();
        Children.Add(_bodyHeaderGrid);
        Grid.SetRow(_bodyHeaderGrid, rowOffset);

        var workspaceGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto") };

        _navRail = new NavRailView();
        workspaceGrid.Children.Add(_navRail);

        _centerGrid = new Grid();
        _bentoWorkspace = new BentoWorkspaceView();
        _catalogView = new CatalogView { IsVisible = false };
        _skinsView = new N64SkinAndOverlayViews { IsVisible = false };
        _achievementsView = new AchievementsView { IsVisible = false };
        _netplayView = new NetplayView { IsVisible = false };
        _statsView = new PlayerStatsView { IsVisible = false };
        _settingsView = new SettingsView { IsVisible = false };
        _emulationView = new SingleScreenSessionView { IsVisible = false };

        _centerGrid.Children.Add(_bentoWorkspace);
        _centerGrid.Children.Add(_catalogView);
        _centerGrid.Children.Add(_skinsView);
        _centerGrid.Children.Add(_achievementsView);
        _centerGrid.Children.Add(_netplayView);
        _centerGrid.Children.Add(_statsView);
        _centerGrid.Children.Add(_settingsView);
        _centerGrid.Children.Add(_emulationView);
        workspaceGrid.Children.Add(_centerGrid);
        Grid.SetColumn(_centerGrid, 1);

        _inspectorPane = new RomInspectorPane((rom, tab) => ShowRomModal(rom, tab));
        workspaceGrid.Children.Add(_inspectorPane);
        Grid.SetColumn(_inspectorPane, 2);

        Children.Add(workspaceGrid);
        Grid.SetRow(workspaceGrid, rowOffset + 1);

        _navDock = new NavDockView { IsVisible = false };
        Children.Add(_navDock);
        Grid.SetRow(_navDock, rowOffset + 1);

        _statusBar = new StormStatusBar();
        Children.Add(_statusBar);
        Grid.SetRow(_statusBar, rowOffset + 2);

        _dropOverlay = new DropImportOverlay { IsVisible = false };
        Children.Add(_dropOverlay);
        Grid.SetRowSpan(_dropOverlay, totalRows);

        _modalHost = new AuroraModalHost();
        _modalHost.Closed += (_, _) =>
        {
            if (_emulationView.IsVisible && StormN64UiState.Instance.IsEmulationActive)
            {
                _emulationView.Focus();
            }
        };
        Children.Add(_modalHost);
        Grid.SetRowSpan(_modalHost, totalRows);

        DragDrop.SetAllowDrop(this, true);
        AddHandler(DragDrop.DragEnterEvent, (_, _) => _dropOverlay.IsVisible = true);
        AddHandler(DragDrop.DragLeaveEvent, (_, _) => _dropOverlay.IsVisible = false);
        AddHandler(DragDrop.DropEvent, OnDrop);

        KeyDown += OnRootKeyDown;
        StormN64UiState.Instance.NavSectionChanged += OnNavSectionChanged;
        StormN64UiState.Instance.OpenSettingsWindowRequested += OpenSettingsWindow;
        StormN64UiState.Instance.SettingsTabRequested += tabIdx => OpenSettingsWindow(tabIdx);
        StormN64UiState.Instance.CatalogUpdatesRequested += () => _catalogView.OpenUpdatesTab();
        StormN64UiState.Instance.EmulationStarted += _ => SwitchToEmulation(true);
        StormN64UiState.Instance.EmulationStopped += () => SwitchToEmulation(false);
        StormN64UiState.Instance.FullscreenChanged += OnFullscreenChanged;
        StormN64UiState.Instance.UpdateCheckRequested += manual => _ = CheckAndShowUpdateModalAsync(manual);
        StormN64UiState.Instance.RomModalRequested += ShowRomModal;
        StormN64UiState.Instance.CoverViewerRequested += ShowCoverViewer;
        StormN64UiState.Instance.DeleteRomRequested += ShowDeleteConfirmModal;
        StormN64UiState.Instance.CloudLaunchRequested += ShowCloudLaunchModal;
        StormN64UiState.Instance.TvCalibrationViewerRequested += ShowTvCalibrationModal;
        StormN64UiState.Instance.TvCalibrationChanged += ApplyTvCalibrationBackground;
        ApplyTvCalibrationBackground();
        N64Loc.LanguageChanged += _ => Dispatcher.UIThread.Post(ApplyHeaderTextsAndTheme);
        StormThemeBrushes.BindTheme(this, ApplyHeaderTextsAndTheme);

        _ = ScanLibraryAndCheckGameUpdatesAsync();

        if (StormN64UiState.Instance.Settings.AutoCheckUpdates)
        {
            DispatcherTimer.RunOnce(() => _ = CheckAndShowUpdateModalAsync(manual: false), TimeSpan.FromMilliseconds(1400));
        }
    }

    private async Task ScanLibraryAndCheckGameUpdatesAsync()
    {
        try
        {
            await StormN64UiState.Instance.Library.ScanDirectoriesAsync(StormN64UiState.Instance.Settings.RomDirectories);
            if (StormN64UiState.Instance.Settings.AutoCheckGameUpdates || StormN64UiState.Instance.Settings.DirectSgwLaunchEnabled)
            {
                await StormN64UiState.Instance.RefreshCatalogAndUpdatesAsync(forceRefresh: false);
            }
        }
        catch
        {
        }
    }

    private Grid BuildTopCommandAndHeader()
    {
        var root = new Grid
        {
            RowDefinitions = new RowDefinitions("Auto,Auto"),
            Margin = new Thickness(0, 0, 0, 4)
        };

        var menuStrip = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 4, Margin = new Thickness(14, 2, 14, 2) };
        _fileMenuBtn = CreateMenuButton(N64Loc.T("MenuFile"), ShowFileMenu);
        _emuMenuBtn = CreateMenuButton(N64Loc.T("MenuEmulation"), ShowEmulationMenu);
        _toolsMenuBtn = CreateMenuButton(N64Loc.T("MenuTools"), ShowToolsMenu);
        _skinsMenuBtn = CreateMenuButton(N64Loc.T("MenuSkins"), _ => StormN64UiState.Instance.SetNavSection(NavSectionKind.SkinsAndOverlays));
        _configMenuBtn = CreateMenuButton(N64Loc.T("MenuSettings"), _ => OpenSettingsWindow(null));
        _helpMenuBtn = CreateMenuButton(N64Loc.T("MenuHelp"), ShowHelpMenu);

        menuStrip.Children.Add(_fileMenuBtn);
        menuStrip.Children.Add(_emuMenuBtn);
        menuStrip.Children.Add(_toolsMenuBtn);
        menuStrip.Children.Add(_skinsMenuBtn);
        menuStrip.Children.Add(_configMenuBtn);
        menuStrip.Children.Add(_helpMenuBtn);
        root.Children.Add(menuStrip);

        var headerBar = new Grid
        {
            Margin = new Thickness(16, 6, 16, 6),
            ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto")
        };
        var brandStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        _stormTitleText = new TextBlock { Text = "STORM", FontSize = 18, FontWeight = FontWeight.Black, Foreground = StormThemeBrushes.Accent, VerticalAlignment = VerticalAlignment.Center };
        _gbcaTitleText = new TextBlock { Text = "N64", FontSize = 18, FontWeight = FontWeight.Black, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        _subTitleText = new TextBlock { Text = "- " + N64Loc.T("AppSubtitle"), FontSize = 12, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(4, 0, 0, 0) };
        brandStack.Children.Add(_stormTitleText);
        brandStack.Children.Add(_gbcaTitleText);
        brandStack.Children.Add(_subTitleText);
        headerBar.Children.Add(brandStack);

        _searchBox = new AuroraSearchBox
        {
            PlaceholderText = N64Loc.T("SearchLibraryPlaceholder"),
            HotkeyHint = "Ctrl+K",
            MinWidth = 200,
            MaxWidth = 320,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center
        };
        _searchBox.TextChanged += (_, _) => StormN64UiState.Instance.SetSearchQuery(_searchBox.Text ?? string.Empty);
        headerBar.Children.Add(_searchBox);
        Grid.SetColumn(_searchBox, 2);

        headerBar.PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && headerBar.Bounds.Width > 0)
            {
                double hw = headerBar.Bounds.Width;
                _subTitleText.IsVisible = hw >= 880;
                if (_searchBox != null)
                {
                    _searchBox.Width = hw >= 980 ? 320 : Math.Max(200, hw * 0.34);
                }
            }
        };

        root.Children.Add(headerBar);
        Grid.SetRow(headerBar, 1);
        return root;
    }

    private void ApplyTvCalibrationBackground()
    {
        var cfg = StormN64UiState.Instance.Settings;
        var mode = TvCalibrationModeExtensions.FromId(cfg.TvCalibrationMode);
        bool active = cfg.TvCalibrationAsBackground && mode != TvCalibrationMode.Off;
        _tvCalibrationBg.UpdateState(mode, cfg.TvCalibrationAsBackground, StormThemeBrushes.IsDark);
        _bodyHeaderGrid.Background = active ? Brushes.Transparent : StormThemeBrushes.ChromeSurface;
    }

    private void ShowTvCalibrationModal()
    {
        var modal = new StormTvCalibrationFullscreenModal();
        modal.CloseRequested += () => _modalHost.Dismiss();
        _modalHost.Show(modal);
    }

    private void ApplyHeaderTextsAndTheme()
    {
        ApplyTvCalibrationBackground();
        if (_stormTitleText != null) _stormTitleText.Foreground = StormThemeBrushes.Accent;
        if (_gbcaTitleText != null) _gbcaTitleText.Foreground = StormThemeBrushes.PrimaryText;
        if (_subTitleText != null)
        {
            _subTitleText.Foreground = StormThemeBrushes.SecondaryText;
            _subTitleText.Text = "- " + N64Loc.T("AppSubtitle");
        }
        if (_searchBox != null)
        {
            _searchBox.PlaceholderText = N64Loc.T("SearchLibraryPlaceholder");
        }
        SetMenuText(_fileMenuBtn, N64Loc.T("MenuFile"));
        SetMenuText(_emuMenuBtn, N64Loc.T("MenuEmulation"));
        SetMenuText(_toolsMenuBtn, N64Loc.T("MenuTools"));
        SetMenuText(_skinsMenuBtn, N64Loc.T("MenuSkins"));
        SetMenuText(_configMenuBtn, N64Loc.T("MenuSettings"));
        SetMenuText(_helpMenuBtn, N64Loc.T("MenuHelp"));
    }

    private static void SetMenuText(Button? btn, string text)
    {
        if (btn == null) return;
        btn.Resources["ButtonBackgroundPointerOver"] = StormThemeBrushes.HoverSurface;
        btn.Resources["ButtonBackgroundPressed"] = StormThemeBrushes.RowSurface;
        if (btn.Content is TextBlock tb)
        {
            tb.Text = text;
            tb.Foreground = StormThemeBrushes.BodyText;
        }
    }

    private static Button CreateMenuButton(string text, Action<Button> onClick)
    {
        var btn = new Button
        {
            Padding = new Thickness(8, 4),
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            CornerRadius = new CornerRadius(6),
            Cursor = new Cursor(StandardCursorType.Hand),
            Content = new TextBlock { Text = text, FontSize = 11.5, FontWeight = FontWeight.Medium, Foreground = StormThemeBrushes.BodyText }
        };
        btn.Resources["ButtonBackground"] = Brushes.Transparent;
        btn.Resources["ButtonBackgroundPointerOver"] = StormThemeBrushes.HoverSurface;
        btn.Resources["ButtonBackgroundPressed"] = StormThemeBrushes.RowSurface;
        btn.PointerEntered += (_, _) => btn.Background = StormThemeBrushes.HoverSurface;
        btn.PointerExited += (_, _) => btn.Background = Brushes.Transparent;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick(btn);
        };
        return btn;
    }

    private static MenuItem CreateMenuItem(string header, Action action, bool enabled = true)
    {
        var item = new MenuItem { Header = header, IsEnabled = enabled };
        item.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            action();
        };
        return item;
    }

    private void ShowFileMenu(Button anchor)
    {
        var flyout = new MenuFlyout();
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuOpenRom"), () => _ = PickAndOpenRomAsync()));
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuScanFolder"), () => _ = PickAndScanFolderAsync()));
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuRescanLibrary"), () => _ = StormN64UiState.Instance.Library.ScanDirectoriesAsync(StormN64UiState.Instance.Settings.RomDirectories)));
        flyout.Items.Add(new Separator());
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuExit"), () => AuroraTrayManager.Instance.RequestExit()));
        flyout.ShowAt(anchor, true);
    }

    private void ShowEmulationMenu(Button anchor)
    {
        bool active = StormN64UiState.Instance.IsEmulationActive;
        bool paused = StormN64UiState.Instance.IsPaused;
        var flyout = new MenuFlyout();
        flyout.Items.Add(CreateMenuItem(active ? (paused ? N64Loc.T("MenuResume") : N64Loc.T("MenuPause")) : N64Loc.T("LaunchGame"), () =>
        {
            if (active) StormN64UiState.Instance.TogglePause();
            else StormN64UiState.Instance.StartEmulation();
        }));
        flyout.Items.Add(new Separator());
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuReset"), () => StormN64UiState.Instance.Emulator.Reset(), active));
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuQuickSave"), () => StormN64UiState.Instance.Emulator.SaveState(0), active));
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuQuickLoad"), () =>
        {
            if (StormN64UiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("loadstate"))
            {
                StormN64UiState.Instance.Emulator.LoadState(0);
            }
        }, active));
        flyout.ShowAt(anchor, true);
    }

    private void ShowToolsMenu(Button anchor)
    {
        var flyout = new MenuFlyout();
        flyout.Items.Add(CreateMenuItem(N64Loc.T("NavAchievements"), () => StormN64UiState.Instance.SetNavSection(NavSectionKind.Achievements)));
        flyout.Items.Add(CreateMenuItem(N64Loc.T("NavNetplay"), () => StormN64UiState.Instance.SetNavSection(NavSectionKind.Netplay)));
        flyout.Items.Add(CreateMenuItem(N64Loc.T("NavCatalog"), () => StormN64UiState.Instance.SetNavSection(NavSectionKind.Catalog)));
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuSkins"), () => StormN64UiState.Instance.SetNavSection(NavSectionKind.SkinsAndOverlays)));
        flyout.Items.Add(new Separator());
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuCommandPalette"), ShowCommandPalette));
        flyout.ShowAt(anchor, true);
    }

    private void ShowHelpMenu(Button anchor)
    {
        var flyout = new MenuFlyout();
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuCheckUpdates"), () => StormN64UiState.Instance.RequestUpdateCheck(true)));
        flyout.Items.Add(CreateMenuItem(N64Loc.T("MenuAbout"), ShowAboutModal));
        flyout.ShowAt(anchor, true);
    }

    private void ShowAboutModal()
    {
        var card = new AuroraGlassCard { Width = 520, Padding = new Thickness(22), SpotlightEnabled = true };
        var sp = new StackPanel { Spacing = 10 };
        sp.Children.Add(new TextBlock { Text = $"STORM N64 {N64Loc.AppVersion}", FontSize = 18, FontWeight = FontWeight.Black, Foreground = StormThemeBrushes.Accent });
        sp.Children.Add(new TextBlock { Text = N64Loc.T("AppSubtitle"), FontSize = 12.5, Foreground = StormThemeBrushes.PrimaryText, TextWrapping = TextWrapping.Wrap });
        sp.Children.Add(new TextBlock { Text = N64Loc.Format("MainCoresVersionFmt", NativeCoreBindings.GetVersionString()), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });
        sp.Children.Add(new TextBlock { Text = $"{N64Loc.T("StatusGpuDeviceLabel")}: {SkiaLcdViewportControl.ActiveRendererInfo}", FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });
        sp.Children.Add(new TextBlock { Text = N64Loc.T("AboutOpenSourceDesc"), FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, TextWrapping = TextWrapping.Wrap });

        sp.Children.Add(new TextBlock
        {
            Text = N64Loc.T("AboutCreditsTitle"),
            FontSize = 13,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            Margin = new Thickness(0, 4, 0, 0)
        });
        var creditsScroll = new ScrollViewer
        {
            MaxHeight = 160,
            Content = new TextBlock
            {
                Text = N64Loc.T("AboutCreditsBody"),
                FontSize = 11,
                LineHeight = 16,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            }
        };
        sp.Children.Add(creditsScroll);

        var linkRow = new WrapPanel { Orientation = Orientation.Horizontal };
        void AddLink(string title, string url)
        {
            var lb = new AuroraVolumetricButton { Height = 28, Padding = new Thickness(10, 0), Margin = new Thickness(0, 0, 8, 4) };
            lb.Content = new TextBlock { Text = title, FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.Accent, VerticalAlignment = VerticalAlignment.Center };
            lb.Click += (_, _) => { try { System.Diagnostics.Process.Start(new System.Diagnostics.ProcessStartInfo(url) { UseShellExecute = true }); } catch { } };
            linkRow.Children.Add(lb);
        }
        AddLink(N64Loc.T("PrivacyPolicyLink"), "https://github.com/ReiKatari/STORM_N64/blob/main/PRIVACY_POLICY.md");
        AddLink(N64Loc.T("ThirdPartyLicensesLink"), "https://github.com/ReiKatari/STORM_N64/blob/main/THIRD_PARTY_LICENSES.md");
        sp.Children.Add(linkRow);

        var closeBtn = new AuroraVolumetricButton { Height = 32, Width = 140, HorizontalAlignment = HorizontalAlignment.Right };
        closeBtn.Content = new TextBlock { Text = N64Loc.T("ActionClose"), FontWeight = FontWeight.SemiBold, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        closeBtn.Click += (_, _) => _modalHost.Dismiss();
        sp.Children.Add(closeBtn);
        card.Content = sp;
        _modalHost.Show(card);
    }

    private async Task PickAndOpenRomAsync()
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;
        var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
        {
            Title = N64Loc.T("MenuOpenRom"),
            AllowMultiple = false,
            FileTypeFilter =
            [
                new FilePickerFileType(N64Loc.T("DialogRomFilterName")) { Patterns = ["*.z64", "*.n64", "*.v64", "*.ndd", "*.d64", "*.wad", "*.cmd", "*.u3", "*.u1", "*.zip", "*.7z"] },
                FilePickerFileTypes.All
            ]
        });
        string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
        if (!string.IsNullOrWhiteSpace(path) && File.Exists(path))
        {
            StormN64UiState.Instance.StartRomFromPath(path);
        }
    }

    private async Task PickAndScanFolderAsync()
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;
        var folders = await top.StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions { Title = N64Loc.T("MenuScanFolder"), AllowMultiple = false });
        string? folder = folders.Count > 0 ? folders[0].TryGetLocalPath() : null;
        if (!string.IsNullOrWhiteSpace(folder) && Directory.Exists(folder))
        {
            if (!StormN64UiState.Instance.Settings.RomDirectories.Contains(folder, StringComparer.OrdinalIgnoreCase))
            {
                StormN64UiState.Instance.Settings.RomDirectories.Add(folder);
                StormN64UiState.Instance.SaveSettings();
            }
            await StormN64UiState.Instance.Library.ScanDirectoriesAsync(StormN64UiState.Instance.Settings.RomDirectories);
        }
    }

    private async Task CheckAndShowUpdateModalAsync(bool manual)
    {
        StormUpdateModal? modal = null;
        if (manual)
        {
            modal = new StormUpdateModal(StormUpdateModal.UpdateModalMode.Checking, onRetry: () => _ = CheckAndShowUpdateModalAsync(true));
            modal.CloseRequested += () => _modalHost.Dismiss();
            _modalHost.Show(modal);
        }

        try
        {
            var curVer = AuroraDualMirrorUpdater.TryParseSemanticVersion(N64Loc.AppVersion, out var parsed) ? parsed : new Version(1, 3, 3);
            var updater = new AuroraDualMirrorUpdater();
            var res = await updater.CheckStormUpdateAsync(curVer, StormN64UiState.Instance.Settings.DefaultUpdateSource);

            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (res.IsUpdateAvailable)
                {
                    string cleanNew = res.LatestVersion.ToString().TrimStart('v', 'V');
                    if (!manual && string.Equals(StormN64UiState.Instance.Settings.SkippedUpdateVersion, cleanNew, StringComparison.OrdinalIgnoreCase))
                    {
                        return;
                    }
                    if (modal == null)
                    {
                        modal = new StormUpdateModal(StormUpdateModal.UpdateModalMode.UpdateAvailable, res, onRetry: () => _ = CheckAndShowUpdateModalAsync(true));
                        modal.CloseRequested += () => _modalHost.Dismiss();
                        _modalHost.Show(modal);
                    }
                    else
                    {
                        modal.UpdateState(StormUpdateModal.UpdateModalMode.UpdateAvailable, res);
                    }
                }
                else if (manual && modal != null)
                {
                    modal.UpdateState(res.CheckSucceeded ? StormUpdateModal.UpdateModalMode.UpToDate : StormUpdateModal.UpdateModalMode.Error, res);
                }
            });
        }
        catch (Exception ex)
        {
            if (manual && modal != null)
            {
                var curVer = new Version(1, 3, 3);
                await Dispatcher.UIThread.InvokeAsync(() =>
                {
                    modal.UpdateState(StormUpdateModal.UpdateModalMode.Error, new AuroraUpdateCheckResult(false, curVer, curVer, string.Empty, string.Empty, null, "None", CheckSucceeded: false, ErrorMessage: ex.Message));
                });
            }
        }
    }

    private void ShowCommandPalette()
    {
        var palette = new CommandPaletteModal();
        palette.CloseRequested += () => _modalHost.Dismiss();
        _modalHost.Show(palette);
    }

    private void ShowRomModal(N64RomRecord rom, int tabIdx)
    {
        var modal = new RomDetailsModal(rom, tabIdx);
        modal.CloseRequested += () => _modalHost.Dismiss();
        _modalHost.Show(modal);
    }

    private void ShowCoverViewer(N64RomRecord rom)
    {
        var viewer = new CoverViewerModal(rom);
        viewer.CloseRequested += () => _modalHost.Dismiss();
        _modalHost.Show(viewer);
    }

    private void ShowDeleteConfirmModal(N64RomRecord rom)
    {
        if (rom.IsCloudSgw || rom.FilePath.StartsWith("sgw://", StringComparison.OrdinalIgnoreCase)) return;
        var card = new AuroraGlassCard { Width = 440, Padding = new Thickness(22), SpotlightEnabled = true };
        var sp = new StackPanel { Spacing = 12 };
        sp.Children.Add(new TextBlock
        {
            Text = N64Loc.T("ConfirmDeleteTitle"),
            FontSize = 16,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap
        });
        sp.Children.Add(new TextBlock
        {
            Text = N64Loc.Format("ConfirmDeleteMsgFmt", rom.GetDisplayTitle(), rom.FileName),
            FontSize = 12.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });

        var btnRow = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 10,
            HorizontalAlignment = HorizontalAlignment.Right,
            Margin = new Thickness(0, 4, 0, 0)
        };
        var cancelBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(16, 0) };
        cancelBtn.Content = new TextBlock
        {
            Text = N64Loc.T("CatalogCancelBtn"),
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        cancelBtn.Click += (_, _) => _modalHost.Dismiss();
        btnRow.Children.Add(cancelBtn);

        var deleteBtn = new AuroraVolumetricButton
        {
            Height = 34,
            Padding = new Thickness(16, 0),
            Background = new SolidColorBrush(Color.Parse("#EF4444")),
            BorderBrush = new SolidColorBrush(Color.Parse("#DC2626"))
        };
        deleteBtn.Content = new TextBlock
        {
            Text = N64Loc.T("BtnDelete"),
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        deleteBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            _modalHost.Dismiss();
            StormN64UiState.Instance.DeleteLocalRom(rom);
        };
        btnRow.Children.Add(deleteBtn);
        sp.Children.Add(btnRow);
        card.Content = sp;
        _modalHost.Show(card);
    }

    private void ShowCloudLaunchModal(N64RomRecord cloudRom)
    {
        var cts = new CancellationTokenSource();
        var card = new AuroraGlassCard { Width = 440, Padding = new Thickness(22), SpotlightEnabled = true };
        var sp = new StackPanel { Spacing = 10 };
        sp.Children.Add(new TextBlock
        {
            Text = N64Loc.T("SgwStreamLaunchingTitle"),
            FontSize = 15,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });
        sp.Children.Add(new TextBlock
        {
            Text = cloudRom.GetDisplayTitle(),
            FontSize = 13,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap
        });
        var bar = new ProgressBar { Minimum = 0, Maximum = 100, IsIndeterminate = true, Height = 8 };
        sp.Children.Add(bar);
        var statsText = new TextBlock
        {
            Text = N64Loc.T("CatalogLoadingMsg"),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        };
        sp.Children.Add(statsText);

        var cancelBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Padding = new Thickness(16, 0),
            HorizontalAlignment = HorizontalAlignment.Right
        };
        cancelBtn.Content = new TextBlock
        {
            Text = N64Loc.T("CatalogCancelBtn"),
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        cancelBtn.Click += (_, _) =>
        {
            cts.Cancel();
            _modalHost.Dismiss();
        };
        sp.Children.Add(cancelBtn);
        card.Content = sp;
        _modalHost.Show(card);

        var progress = new Progress<SgwDownloadProgress>(p =>
        {
            Dispatcher.UIThread.Post(() =>
            {
                if (p.TotalBytes > 0)
                {
                    bar.IsIndeterminate = false;
                    bar.Value = Math.Clamp(p.DownloadedBytes * 100.0 / p.TotalBytes, 0.0, 100.0);
                    double dlMb = p.DownloadedBytes / (1024.0 * 1024.0);
                    double totMb = p.TotalBytes / (1024.0 * 1024.0);
                    statsText.Text = $"{dlMb:0.1} / {totMb:0.1} MB ({bar.Value:0}%)";
                }
                else if (!string.IsNullOrWhiteSpace(p.StatusText))
                {
                    statsText.Text = p.StatusText;
                }
            });
        });

        _ = Task.Run(async () =>
        {
            var res = await SgwDirectPlayService.StreamAndMaterializeCloudRomAsync(
                cloudRom,
                StormN64UiState.Instance.CatalogService,
                StormN64UiState.Instance.Library,
                progress,
                cts.Token).ConfigureAwait(false);
            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (cts.IsCancellationRequested) return;
                _modalHost.Dismiss();
                if (res.Success && !string.IsNullOrWhiteSpace(res.FinalFilePath))
                {
                    StormN64UiState.Instance.StartStreamedEmulation(cloudRom, res.FinalFilePath);
                }
                else if (!string.IsNullOrWhiteSpace(res.ErrorMessage))
                {
                    StormN64UiState.Instance.NotifyStatus(res.ErrorMessage);
                }
            });
        });
    }

    private void OnNavSectionChanged(NavSectionKind section)
    {
        if (StormN64UiState.Instance.IsEmulationActive) return;
        _bentoWorkspace.IsVisible = section is NavSectionKind.Library or NavSectionKind.Favorites or NavSectionKind.Recent;
        _catalogView.IsVisible = section == NavSectionKind.Catalog;
        _skinsView.IsVisible = section == NavSectionKind.SkinsAndOverlays;
        _achievementsView.IsVisible = section == NavSectionKind.Achievements;
        _netplayView.IsVisible = section == NavSectionKind.Netplay;
        _statsView.IsVisible = section == NavSectionKind.Stats;
        _settingsView.IsVisible = section == NavSectionKind.Settings;
        if (_catalogView.IsVisible) _ = _catalogView.EnsureLoadedAsync();
        if (_skinsView.IsVisible) _skinsView.RefreshBody();
        if (_achievementsView.IsVisible) _achievementsView.RefreshData();
        if (_netplayView.IsVisible) _netplayView.RefreshData();
        if (_statsView.IsVisible) _statsView.Refresh();
        UpdateResponsiveChrome();
    }

    private void SwitchToEmulation(bool active)
    {
        var sec = StormN64UiState.Instance.ActiveNavSection;
        _emulationView.IsVisible = active;
        _bodyHeaderGrid.IsVisible = !active;
        _bentoWorkspace.IsVisible = !active && sec is NavSectionKind.Library or NavSectionKind.Favorites or NavSectionKind.Recent;
        _catalogView.IsVisible = !active && sec == NavSectionKind.Catalog;
        _skinsView.IsVisible = !active && sec == NavSectionKind.SkinsAndOverlays;
        _achievementsView.IsVisible = !active && sec == NavSectionKind.Achievements;
        _netplayView.IsVisible = !active && sec == NavSectionKind.Netplay;
        _statsView.IsVisible = !active && sec == NavSectionKind.Stats;
        _settingsView.IsVisible = !active && sec == NavSectionKind.Settings;
        UpdateResponsiveChrome();
        if (active) _emulationView.Focus();
    }

    private void OnFullscreenChanged(bool isFullscreen)
    {
        if (_titleBar != null) _titleBar.IsVisible = !isFullscreen;
        _statusBar.IsVisible = !isFullscreen;
        if (!isFullscreen)
        {
            _bodyHeaderGrid.IsVisible = !StormN64UiState.Instance.IsEmulationActive;
            UpdateResponsiveChrome();
        }
    }

    private void UpdateResponsiveChrome()
    {
        double w = Bounds.Width;
        if (w <= 0) return;
        bool emulating = StormN64UiState.Instance.IsEmulationActive;
        bool isDesktop = w >= 840;
        _navRail.IsVisible = !emulating && isDesktop;
        _navDock.IsVisible = !emulating && !isDesktop;
        bool isLibrarySection = StormN64UiState.Instance.ActiveNavSection is NavSectionKind.Library or NavSectionKind.Favorites or NavSectionKind.Recent;
        _inspectorPane.IsVisible = !emulating && isDesktop && isLibrarySection && w >= 1120;
        _centerGrid.Margin = _navDock.IsVisible ? new Thickness(0, 0, 0, 76) : new Thickness(0);
    }

    private void OpenSettingsWindow(int? tabIndex)
    {
        if (_settingsWindow != null)
        {
            if (tabIndex.HasValue) _settingsWindow.OpenTab(tabIndex.Value);
            _settingsWindow.Activate();
            return;
        }
        var win = new SettingsWindow(tabIndex ?? 0);
        _settingsWindow = win;
        win.Closed += (_, _) => { if (ReferenceEquals(_settingsWindow, win)) _settingsWindow = null; };
        var owner = _hostWindow ?? TopLevel.GetTopLevel(this) as Window;
        if (owner != null) win.Show(owner);
        else win.Show();
    }

    public bool TryDismissOpenModal()
    {
        if (!_modalHost.IsOpen) return false;
        if (_modalHost.Content is StormUpdateModal upd) upd.RequestSafeClose();
        else _modalHost.Dismiss();
        return true;
    }

    protected override void OnPropertyChanged(AvaloniaPropertyChangedEventArgs change)
    {
        base.OnPropertyChanged(change);
        if (change.Property == BoundsProperty) UpdateResponsiveChrome();
    }

    private void OnRootKeyDown(object? sender, KeyEventArgs e)
    {
        if (e.Key == Key.OemComma && (e.KeyModifiers & KeyModifiers.Control) != 0)
        {
            OpenSettingsWindow(null);
            e.Handled = true;
            return;
        }
        if (e.Key == Key.K && (e.KeyModifiers & KeyModifiers.Control) != 0)
        {
            ShowCommandPalette();
            e.Handled = true;
            return;
        }
        if (e.Key == Key.F && (e.KeyModifiers & KeyModifiers.Control) != 0)
        {
            if (_settingsView.IsVisible)
            {
                _settingsView.FocusSearchBox();
            }
            else
            {
                _searchBox?.Focus();
            }
            e.Handled = true;
            return;
        }
        if (e.Key == Key.Escape && TryDismissOpenModal())
        {
            e.Handled = true;
        }
    }

    private void OnDrop(object? sender, DragEventArgs e)
    {
        _dropOverlay.IsVisible = false;
        var files = e.DataTransfer?.TryGetFiles();
        if (files == null) return;

        foreach (var item in files)
        {
            string? path = item.TryGetLocalPath();
            if (string.IsNullOrWhiteSpace(path)) continue;
            if (Directory.Exists(path))
            {
                if (!StormN64UiState.Instance.Settings.RomDirectories.Contains(path, StringComparer.OrdinalIgnoreCase))
                {
                    StormN64UiState.Instance.Settings.RomDirectories.Add(path);
                    StormN64UiState.Instance.SaveSettings();
                }
                _ = StormN64UiState.Instance.Library.ScanDirectoriesAsync([path]);
                AuroraTactileFeedbackService.Instance.PlayAchievementChime();
            }
            else if (File.Exists(path) && N64RomLibrary.IsSupportedRomExtension(path))
            {
                StormN64UiState.Instance.StartRomFromPath(path);
                AuroraTactileFeedbackService.Instance.PlayLaunchChord();
                break;
            }
        }
    }
}
