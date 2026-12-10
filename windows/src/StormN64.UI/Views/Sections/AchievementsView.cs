// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Diagnostics;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Controls.Templates;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormN64.Core.Configuration;
using StormN64.Core.Library;
using StormN64.Core.Localization;
using StormN64.Core.Subsystems;
using StormN64.UI.Common;
using StormN64.UI.Views.Bento;

namespace StormN64.UI.Views.Sections;

public class AchievementsView : ScrollViewer
{
    private readonly TextBlock _titleBlock;
    private readonly TextBlock _accountStatusText;
    private readonly TextBlock _pointsSummaryText;
    private readonly TextBlock _hardcoreStatusText;
    private readonly TextBlock _actionResultText;
    private readonly TextBlock _subHeaderText;
    private readonly StackPanel _selectedGameStack;
    private readonly ItemsControl _gamesItemsControl;
    private readonly TextBlock _emptyGamesText;
    private readonly List<TextBlock> _actionBtnLabels = [];
    private static readonly string[] ActionBtnKeys = ["RaRefreshProfile", "RaTestConn", "RaSyncQueue", "RaAccountSettings"];
    private RaGameSessionInfo? _displayedSession;
    private bool _needsRefresh;
    private int _activeFilter; // 0=All, 1=Unlocked, 2=Locked, 3=Missable, 4=Leaderboards

    private static Color GetAmberColor() =>
        StormThemeBrushes.IsDark ? Color.Parse("#FACC15") : Color.Parse("#B45309");

    public AchievementsView()
    {
        Margin = new Thickness(16, 8, 16, 8);
        Padding = new Thickness(0, 0, 14, 0);

        var rootStack = new StackPanel { Spacing = 14 };

        var headerCard = new AuroraGlassCard { Padding = new Thickness(18), SpotlightEnabled = true };
        var hStack = new StackPanel { Spacing = 10 };

        var titleRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        titleRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.TrophyCrown, Size = 22, VerticalAlignment = VerticalAlignment.Center });
        _titleBlock = new TextBlock { Text = GbcaLoc.T("RaCenterTitle"), FontSize = 15, FontWeight = FontWeight.Bold, TextWrapping = TextWrapping.Wrap };
        titleRow.Children.Add(_titleBlock);
        hStack.Children.Add(titleRow);

        _accountStatusText = new TextBlock { FontSize = 13.5, FontWeight = FontWeight.Bold, TextWrapping = TextWrapping.Wrap };
        _pointsSummaryText = new TextBlock { FontSize = 12, Foreground = new SolidColorBrush(GetAmberColor()), FontWeight = FontWeight.SemiBold, TextWrapping = TextWrapping.Wrap };
        _hardcoreStatusText = new TextBlock { FontSize = 12, TextWrapping = TextWrapping.Wrap };
        _actionResultText = new TextBlock { FontSize = 11.5, TextWrapping = TextWrapping.Wrap };
        hStack.Children.Add(_accountStatusText);
        hStack.Children.Add(_pointsSummaryText);
        hStack.Children.Add(_hardcoreStatusText);

        var actionsRow = new WrapPanel { Orientation = Orientation.Horizontal };
        actionsRow.Children.Add(CreateBtn(AuroraIconKind.SyncDevices, GbcaLoc.T("RaRefreshProfile"), async () =>
        {
            var ra = StormN64UiState.Instance.RetroAchievements;
            if (!ra.IsLoggedIn)
            {
                _actionResultText.Text = GbcaLoc.T("RaUiSignInHint");
                return;
            }
            _actionResultText.Text = GbcaLoc.T("RaUiConnecting");
            bool ok = await ra.RefreshProfileAsync();
            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (ok)
                {
                    var s = StormN64UiState.Instance.Settings;
                    s.RetroAchievementsPoints = ra.Points;
                    s.RetroAchievementsSoftcorePoints = ra.SoftcorePoints;
                    s.RetroAchievementsRank = ra.Rank;
                    StormN64UiState.Instance.SaveSettings();
                }
                _actionResultText.Text = ok ? ra.LastStatusMessage : GbcaLoc.T("RaUiRefreshFailed");
                RefreshData();
            });
        }));
        actionsRow.Children.Add(CreateBtn(AuroraIconKind.CheckSuccess, GbcaLoc.T("RaTestConn"), async () =>
        {
            _actionResultText.Text = GbcaLoc.T("RaUiTestingServer");
            var (ok, _, details) = await StormN64UiState.Instance.RetroAchievements.TestConnectionAsync();
            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                _actionResultText.Text = (ok ? "[OK] " : "[FAIL] ") + details;
                RefreshData();
            });
        }));
        actionsRow.Children.Add(CreateBtn(AuroraIconKind.TrophyCrown, GbcaLoc.T("RaSyncQueue"), async () =>
        {
            _actionResultText.Text = GbcaLoc.T("RaUiSyncingQueue");
            int sent = await StormN64UiState.Instance.RetroAchievements.FlushOfflineQueueAsync();
            await Dispatcher.UIThread.InvokeAsync(() =>
                _actionResultText.Text = GbcaLoc.Format("RaUiSyncedQueueFmt", sent, StormN64UiState.Instance.RetroAchievements.PendingOfflineCount));
        }));
        actionsRow.Children.Add(CreateBtn(AuroraIconKind.SettingsCore, GbcaLoc.T("RaAccountSettings"), () =>
        {
            StormN64UiState.Instance.RequestSettingsTab(6);
        }));
        hStack.Children.Add(actionsRow);
        hStack.Children.Add(_actionResultText);

        headerCard.Content = hStack;
        rootStack.Children.Add(headerCard);

        var detailCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        _selectedGameStack = new StackPanel { Spacing = 8 };
        detailCard.Content = _selectedGameStack;
        rootStack.Children.Add(detailCard);

        var listCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var listRoot = new StackPanel { Spacing = 10 };
        _subHeaderText = new TextBlock { Text = GbcaLoc.T("RaUiLibraryGamesHeader"), FontSize = 11, FontWeight = FontWeight.Bold, TextWrapping = TextWrapping.Wrap };
        listRoot.Children.Add(_subHeaderText);

        _emptyGamesText = new TextBlock { Text = GbcaLoc.T("RaUiNoGames"), FontSize = 12, Foreground = StormThemeBrushes.SecondaryText, IsVisible = false };
        listRoot.Children.Add(_emptyGamesText);

        _gamesItemsControl = new ItemsControl
        {
            ItemsPanel = new FuncTemplate<Panel?>(() => new VirtualizingStackPanel()),
            ItemTemplate = new FuncDataTemplate<GbcaRomRecord>((rom, _) => BuildGameRow(rom), supportsRecycling: true)
        };
        var gamesScroll = new ScrollViewer
        {
            MaxHeight = 460,
            Padding = new Thickness(0, 0, 8, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto,
            Content = _gamesItemsControl
        };
        listRoot.Children.Add(gamesScroll);
        listCard.Content = listRoot;
        rootStack.Children.Add(listCard);

        Content = rootStack;

        StormThemeBrushes.BindTheme(this, () =>
        {
            _titleBlock.Foreground = StormThemeBrushes.Accent;
            _accountStatusText.Foreground = StormThemeBrushes.PrimaryText;
            _pointsSummaryText.Foreground = new SolidColorBrush(GetAmberColor());
            _hardcoreStatusText.Foreground = StormThemeBrushes.SecondaryText;
            _actionResultText.Foreground = StormThemeBrushes.AccentSecondary;
            _subHeaderText.Foreground = StormThemeBrushes.SecondaryText;
            _emptyGamesText.Foreground = StormThemeBrushes.SecondaryText;
            foreach (var lbl in _actionBtnLabels) lbl.Foreground = StormThemeBrushes.PrimaryText;
            RefreshData();
        });
        GbcaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() =>
        {
            ApplyLocalization();
            _needsRefresh = true;
            RefreshDataInternal(force: true);
        });
        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == IsVisibleProperty && IsVisible && _needsRefresh)
            {
                RefreshDataInternal(force: true);
            }
        };
        StormN64UiState.Instance.Library.LibraryChanged += () => Dispatcher.UIThread.Post(RefreshData);
        StormN64UiState.Instance.StateChanged += RefreshData;
        StormN64UiState.Instance.SettingsSaved += RefreshData;
        ApplyLocalization();
        RefreshData();
    }

    private void ApplyLocalization()
    {
        _titleBlock.Text = GbcaLoc.T("RaCenterTitle");
        _subHeaderText.Text = GbcaLoc.T("RaUiLibraryGamesHeader");
        _emptyGamesText.Text = GbcaLoc.T("RaUiNoGames");
        for (int i = 0; i < _actionBtnLabels.Count && i < ActionBtnKeys.Length; i++)
        {
            _actionBtnLabels[i].Text = GbcaLoc.T(ActionBtnKeys[i]);
        }
    }

    private Border BuildGameRow(GbcaRomRecord rom)
    {
        var row = new Border
        {
            Margin = new Thickness(0, 0, 0, 6),
            Padding = new Thickness(12, 8),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto") };
        g.Children.Add(BentoRomCard.CreateTagBadge(rom.PlatformShortName, BentoRomCard.GetPlatformBadgeColor(rom.Platform), true));

        var info = new StackPanel { Spacing = 2, Margin = new Thickness(10, 0), VerticalAlignment = VerticalAlignment.Center };
        info.Children.Add(new TextBlock { Text = rom.GetDisplayTitle(), FontSize = 12.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, TextWrapping = TextWrapping.Wrap });
        string hashStr = string.IsNullOrWhiteSpace(rom.RaHash) ? GbcaLoc.T("RaUiPendingHash") : rom.RaHash;
        info.Children.Add(new TextBlock { Text = $"CRC32: {rom.Crc32Hex} | RA Hash: {hashStr}", FontSize = 10.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });
        g.Children.Add(info);
        Grid.SetColumn(info, 1);

        var openLbl = new TextBlock { Text = GbcaLoc.T("RaUiInspectBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.Accent, VerticalAlignment = VerticalAlignment.Center };
        g.Children.Add(openLbl);
        Grid.SetColumn(openLbl, 2);

        row.Child = g;
        row.PointerEntered += (_, _) =>
        {
            row.Background = StormThemeBrushes.HoverSurface;
            AuroraTactileFeedbackService.Instance.PlayHoverTick();
        };
        row.PointerExited += (_, _) => row.Background = StormThemeBrushes.RowSurface;
        row.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            _ = LoadRomAchievementsAsync(rom);
        };
        return row;
    }

    public void RefreshData() => RefreshDataInternal(force: false);

    private void RefreshDataInternal(bool force)
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(() => RefreshDataInternal(force));
            return;
        }
        if (!IsVisible && !force)
        {
            _needsRefresh = true;
            return;
        }
        _needsRefresh = !IsVisible;

        var ra = StormN64UiState.Instance.RetroAchievements;
        _accountStatusText.Text = ra.IsLoggedIn
            ? GbcaLoc.Format("RaUiConnectedFmt", ra.Username)
            : GbcaLoc.T("RaUiNotConnected");
        _pointsSummaryText.Text = ra.IsLoggedIn
            ? GbcaLoc.Format("RaUiPointsSummaryFmt", ra.Points, ra.SoftcorePoints, ra.Rank > 0 ? ra.Rank.ToString() : "-", ra.PendingOfflineCount)
            : GbcaLoc.T("RaUiPointsZero");
        _hardcoreStatusText.Text = ra.IsHardcoreMode
            ? GbcaLoc.T("RaUiModeHardcoreLong")
            : GbcaLoc.T("RaUiModeCasualLong");

        RenderSessionDetails(ra.ActiveSession ?? _displayedSession);

        var roms = StormN64UiState.Instance.Library.AllRoms.ToList();
        _emptyGamesText.IsVisible = roms.Count == 0;
        if (force)
        {
            _gamesItemsControl.ItemsSource = null;
        }
        _gamesItemsControl.ItemsSource = roms;
    }

    private async Task LoadRomAchievementsAsync(GbcaRomRecord rom)
    {
        var ra = StormN64UiState.Instance.RetroAchievements;
        if (!ra.IsLoggedIn)
        {
            _actionResultText.Text = GbcaLoc.T("RaUiSignInFirst");
            return;
        }

        _actionResultText.Text = GbcaLoc.Format("RaUiLoadingForGameFmt", rom.GetDisplayTitle());
        if (string.IsNullOrWhiteSpace(rom.RaHash))
        {
            rom.RaHash = await Task.Run(() => ra.ComputeRomHash(rom.FilePath, rom.Platform));
        }

        var session = await ra.FetchGameSessionAsync(rom.RaHash);
        await Dispatcher.UIThread.InvokeAsync(() =>
        {
            if (session != null)
            {
                _displayedSession = session;
                _actionResultText.Text = GbcaLoc.Format("RaUiGameLoadedFmt", session.GameTitle, session.UnlockedCount, session.TotalCount, session.EarnedPoints, session.TotalPoints, session.Leaderboards.Count);
                RenderSessionDetails(session);
            }
            else
            {
                _actionResultText.Text = GbcaLoc.Format("RaUiNoSetHashFmt", rom.GetDisplayTitle(), rom.RaHash);
            }
        });
    }

    private void RenderSessionDetails(RaGameSessionInfo? session)
    {
        _selectedGameStack.Children.Clear();
        if (session == null)
        {
            _selectedGameStack.Children.Add(new TextBlock
            {
                Text = GbcaLoc.T("RaUiSelectedHeader"),
                FontSize = 11,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.SecondaryText
            });
            _selectedGameStack.Children.Add(new TextBlock
            {
                Text = GbcaLoc.T("RaUiSelectAnyHint"),
                FontSize = 12,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
            return;
        }

        var topRow = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
        topRow.Children.Add(new TextBlock
        {
            Text = $"{session.GameTitle}  |  {session.UnlockedCount}/{session.TotalCount} ({session.CompletionPercent}%)  |  {session.EarnedPoints}/{session.TotalPoints} {GbcaLoc.T("UnitPts")}",
            FontSize = 13,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap,
            VerticalAlignment = VerticalAlignment.Center
        });
        var webBtn = CreateBtn(AuroraIconKind.TrophyCrown, GbcaLoc.T("RaOpenWeb"), () =>
        {
            try
            {
                Process.Start(new ProcessStartInfo($"https://retroachievements.org/game/{session.GameId}") { UseShellExecute = true });
            }
            catch { }
        }, registerThemeLabel: false);
        topRow.Children.Add(webBtn);
        Grid.SetColumn(webBtn, 1);
        _selectedGameStack.Children.Add(topRow);

        // Dual Softcore (#38BDF8) and Hardcore 2x (#FBBF24) metric cards
        int softUnlocked = session.Achievements.Count(a => a.Unlocked || a.UnlockedHardcore);
        int softPoints = session.Achievements.Where(a => a.Unlocked || a.UnlockedHardcore).Sum(a => a.Points);
        int hardUnlocked = session.Achievements.Count(a => a.UnlockedHardcore);
        int hardPoints2x = session.Achievements.Where(a => a.UnlockedHardcore).Sum(a => a.Points) * 2;
        int totalPoints2x = session.TotalPoints * 2;

        var metricsGrid = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,*"),
            ColumnSpacing = 10,
            Margin = new Thickness(0, 2, 0, 2)
        };
        metricsGrid.Children.Add(CreateDualMetricCard(
            GbcaLoc.T("RaMetricSoftcore"),
            $"{softUnlocked}/{session.TotalCount} | {softPoints}/{session.TotalPoints} {GbcaLoc.T("UnitPts")}",
            Color.Parse("#38BDF8")));
        var hardCard = CreateDualMetricCard(
            GbcaLoc.T("RaMetricHardcore2x"),
            $"{hardUnlocked}/{session.TotalCount} | {hardPoints2x}/{totalPoints2x} {GbcaLoc.T("UnitPts")}",
            Color.Parse("#FBBF24"));
        Grid.SetColumn(hardCard, 1);
        metricsGrid.Children.Add(hardCard);
        _selectedGameStack.Children.Add(metricsGrid);

        _selectedGameStack.Children.Add(new ProgressBar
        {
            Minimum = 0,
            Maximum = Math.Max(1, session.TotalCount),
            Value = session.UnlockedCount,
            Height = 8,
            CornerRadius = new CornerRadius(4)
        });

        // Filter Bar (All / Unlocked / Locked / Missable / Leaderboards)
        var filterWrap = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 4, 0, 2) };
        string[] tabs =
        [
            $"{GbcaLoc.T("RaFilterAll")} ({session.TotalCount})",
            $"{GbcaLoc.T("RaFilterUnlocked")} ({session.UnlockedCount})",
            $"{GbcaLoc.T("RaFilterLocked")} ({session.TotalCount - session.UnlockedCount})",
            $"{GbcaLoc.T("RaFilterMissable")} ({session.Achievements.Count(a => a.Type.Equals("missable", StringComparison.OrdinalIgnoreCase))})",
            $"{GbcaLoc.T("RaFilterLeaderboards")} ({session.Leaderboards.Count})"
        ];
        for (int i = 0; i < tabs.Length; i++)
        {
            int idx = i;
            bool sel = _activeFilter == idx;
            var pill = new Border
            {
                Margin = new Thickness(0, 0, 6, 4),
                Padding = new Thickness(10, 4),
                CornerRadius = new CornerRadius(8),
                Background = sel ? StormThemeBrushes.HoverSurface : StormThemeBrushes.RowSurface,
                BorderBrush = sel ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand),
                Child = new TextBlock { Text = tabs[idx], FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText }
            };
            pill.PointerPressed += (_, _) =>
            {
                _activeFilter = idx;
                RenderSessionDetails(session);
            };
            filterWrap.Children.Add(pill);
        }
        _selectedGameStack.Children.Add(filterWrap);

        if (_activeFilter == 4)
        {
            if (session.Leaderboards.Count == 0)
            {
                _selectedGameStack.Children.Add(new TextBlock { Text = GbcaLoc.T("RaUiNoLeaderboards"), FontSize = 12, Foreground = StormThemeBrushes.SecondaryText });
                return;
            }
            foreach (var lb in session.Leaderboards.Take(40))
            {
                var card = new Border
                {
                    Padding = new Thickness(10, 7),
                    CornerRadius = new CornerRadius(8),
                    Background = StormThemeBrushes.RowSurface,
                    BorderBrush = StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1)
                };
                var col = new StackPanel { Spacing = 2 };
                col.Children.Add(new TextBlock { Text = $"#{lb.Id}  {lb.Title} ({lb.Format})", FontSize = 12, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText });
                col.Children.Add(new TextBlock { Text = lb.Description, FontSize = 11, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });
                card.Child = col;
                card.PointerEntered += (_, _) => card.Background = StormThemeBrushes.HoverSurface;
                card.PointerExited += (_, _) => card.Background = StormThemeBrushes.RowSurface;
                _selectedGameStack.Children.Add(card);
            }
            return;
        }

        IEnumerable<RaAchievementInfo> filtered = _activeFilter switch
        {
            1 => session.Achievements.Where(a => a.Unlocked || a.UnlockedHardcore),
            2 => session.Achievements.Where(a => !a.Unlocked && !a.UnlockedHardcore),
            3 => session.Achievements.Where(a => a.Type.Equals("missable", StringComparison.OrdinalIgnoreCase)),
            _ => session.Achievements,
        };

        Color amber = GetAmberColor();
        foreach (var ach in filtered)
        {
            bool earned = ach.Unlocked || ach.UnlockedHardcore;
            Color accent = ach.UnlockedHardcore ? amber : (ach.Unlocked ? Color.Parse("#10B981") : Color.Parse("#38BDF8"));
            var card = new Border
            {
                Padding = new Thickness(12, 8),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = earned
                    ? new SolidColorBrush(Color.FromArgb(145, accent.R, accent.G, accent.B))
                    : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
            var col = new StackPanel { Spacing = 2 };
            string missTag = ach.Type.Equals("missable", StringComparison.OrdinalIgnoreCase) ? GbcaLoc.T("RaUiMissableTag") : "";
            col.Children.Add(new TextBlock { Text = ach.Title + missTag, FontSize = 12, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, TextWrapping = TextWrapping.Wrap });
            col.Children.Add(new TextBlock { Text = ach.Description, FontSize = 11, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });
            g.Children.Add(col);

            var right = new StackPanel { Spacing = 2, HorizontalAlignment = HorizontalAlignment.Right, VerticalAlignment = VerticalAlignment.Center };
            right.Children.Add(new TextBlock { Text = $"{ach.Points} {GbcaLoc.T("UnitPts")}", FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(amber), HorizontalAlignment = HorizontalAlignment.Right });
            right.Children.Add(new TextBlock { Text = ach.UnlockedHardcore ? GbcaLoc.T("RaBadgeHardcore") : (ach.Unlocked ? GbcaLoc.T("RaBadgeCasual") : GbcaLoc.T("RaBadgeLocked")), FontSize = 9.5, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(accent), HorizontalAlignment = HorizontalAlignment.Right });
            g.Children.Add(right);
            Grid.SetColumn(right, 1);

            card.Child = g;
            card.PointerEntered += (_, _) =>
            {
                card.Background = StormThemeBrushes.HoverSurface;
                AuroraTactileFeedbackService.Instance.PlayHoverTick();
            };
            card.PointerExited += (_, _) => card.Background = StormThemeBrushes.RowSurface;
            int capturedAchId = ach.Id;
            int capturedGameId = session.GameId;
            card.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                string url = capturedAchId > 0
                    ? $"https://retroachievements.org/achievement/{capturedAchId}"
                    : $"https://retroachievements.org/game/{capturedGameId}";
                try { Process.Start(new ProcessStartInfo(url) { UseShellExecute = true }); } catch { }
            };
            _selectedGameStack.Children.Add(card);
        }
    }

    private static Border CreateDualMetricCard(string label, string value, Color accent)
    {
        var sp = new StackPanel { Spacing = 2 };
        sp.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 10,
            FontWeight = FontWeight.Bold,
            Foreground = new SolidColorBrush(accent)
        });
        sp.Children.Add(new TextBlock
        {
            Text = value,
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        return new Border
        {
            Padding = new Thickness(12, 8),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.BadgeFill(accent),
            BorderBrush = StormThemeBrushes.BadgeBorder(accent),
            BorderThickness = new Thickness(1),
            Child = sp
        };
    }

    private AuroraVolumetricButton CreateBtn(AuroraIconKind icon, string text, Action onClick, bool registerThemeLabel = true)
    {
        var btn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(12, 2), Margin = new Thickness(0, 0, 8, 6) };
        var sp = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        sp.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock { Text = text, FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        if (registerThemeLabel) _actionBtnLabels.Add(tb);
        sp.Children.Add(tb);
        btn.Content = sp;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return btn;
    }
}
