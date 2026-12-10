// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormN64.Core.Localization;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Navigation;

public class NavRailView : Border
{
    private readonly List<(NavSectionKind Kind, Border Container, TextBlock Label)> _items = [];
    private Border? _catalogBadge;
    private TextBlock? _catalogBadgeText;

    public NavRailView()
    {
        Width = 72;
        HorizontalAlignment = HorizontalAlignment.Left;
        VerticalAlignment = VerticalAlignment.Stretch;
        BorderThickness = new Thickness(0, 0, 1, 0);

        var rootGrid = new Grid { RowDefinitions = new RowDefinitions("*,Auto") };
        var topStack = new StackPanel { Spacing = 6, Margin = new Thickness(0, 12, 0, 0) };

        AddItem(topStack, NavSectionKind.Library, AuroraIconKind.LibraryGrid, GbcaLoc.T("NavLibrary"));
        AddItem(topStack, NavSectionKind.Favorites, AuroraIconKind.StarFavorite, GbcaLoc.T("NavFavorites"));
        AddItem(topStack, NavSectionKind.Recent, AuroraIconKind.RecentClock, GbcaLoc.T("NavRecent"));
        AddItem(topStack, NavSectionKind.Achievements, AuroraIconKind.TrophyCrown, GbcaLoc.T("NavAchievements"));
        AddItem(topStack, NavSectionKind.Netplay, AuroraIconKind.WifiGlobe, GbcaLoc.T("NavNetplay"));
        AddItem(topStack, NavSectionKind.Stats, AuroraIconKind.SpeedGauge, GbcaLoc.T("NavStats"));
        AddItem(topStack, NavSectionKind.Catalog, AuroraIconKind.ImportBox, GbcaLoc.T("NavCatalog"));
        AddItem(topStack, NavSectionKind.SkinsAndOverlays, AuroraIconKind.ShaderPrism, GbcaLoc.T("NavSkins"));

        rootGrid.Children.Add(topStack);

        var bottomStack = new StackPanel { Margin = new Thickness(0, 0, 0, 14) };
        AddItem(bottomStack, NavSectionKind.Settings, AuroraIconKind.SettingsCore, GbcaLoc.T("NavSettings"));
        rootGrid.Children.Add(bottomStack);
        Grid.SetRow(bottomStack, 1);

        Child = rootGrid;

        StormN64UiState.Instance.NavSectionChanged += _ => UpdateActiveStyles();
        StormN64UiState.Instance.RomUpdatesChanged += () => Dispatcher.UIThread.Post(UpdateCatalogBadge);
        GbcaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(ApplyLocalization);
        StormThemeBrushes.BindTheme(this, () =>
        {
            Background = StormThemeBrushes.GlassPanel;
            BorderBrush = StormThemeBrushes.SubtleBorder;
            UpdateActiveStyles();
        });
        UpdateActiveStyles();
        UpdateCatalogBadge();
    }

    private void AddItem(StackPanel panel, NavSectionKind kind, AuroraIconKind icon, string label)
    {
        var container = new Border
        {
            Width = 56,
            Height = 56,
            CornerRadius = new CornerRadius(12),
            Background = Brushes.Transparent,
            Cursor = new Cursor(StandardCursorType.Hand),
            HorizontalAlignment = HorizontalAlignment.Center
        };

        var stack = new StackPanel
        {
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Spacing = 3
        };
        stack.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 22, HorizontalAlignment = HorizontalAlignment.Center });
        var tb = new TextBlock
        {
            Text = label,
            FontSize = 9.5,
            FontWeight = FontWeight.Medium,
            Foreground = StormThemeBrushes.SecondaryText,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        stack.Children.Add(tb);

        if (kind == NavSectionKind.Catalog)
        {
            var wrapper = new Grid();
            wrapper.Children.Add(stack);
            _catalogBadgeText = new TextBlock
            {
                Text = "0",
                FontSize = 9,
                FontWeight = FontWeight.Bold,
                Foreground = Brushes.White,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            };
            _catalogBadge = new Border
            {
                IsVisible = false,
                MinWidth = 17,
                Height = 17,
                Padding = new Thickness(4, 0),
                CornerRadius = new CornerRadius(9),
                Background = new SolidColorBrush(Color.Parse("#10B981")),
                HorizontalAlignment = HorizontalAlignment.Right,
                VerticalAlignment = VerticalAlignment.Top,
                Margin = new Thickness(0, 4, 4, 0),
                Child = _catalogBadgeText
            };
            wrapper.Children.Add(_catalogBadge);
            container.Child = wrapper;
        }
        else
        {
            container.Child = stack;
        }

        container.PointerEntered += (_, _) =>
        {
            if (StormN64UiState.Instance.ActiveNavSection != kind)
            {
                container.Background = StormThemeBrushes.HoverSurface;
                AuroraTactileFeedbackService.Instance.PlayHoverTick();
            }
        };
        container.PointerExited += (_, _) =>
        {
            if (StormN64UiState.Instance.ActiveNavSection != kind)
            {
                container.Background = Brushes.Transparent;
            }
        };
        container.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormN64UiState.Instance.SetNavSection(kind);
        };

        panel.Children.Add(container);
        _items.Add((kind, container, tb));
    }

    private void UpdateActiveStyles()
    {
        var active = StormN64UiState.Instance.ActiveNavSection;
        var theme = AuroraThemeManager.Instance.CurrentTheme;
        var (primary, sec) = AuroraThemeManager.ResolveAccentColors(theme, AuroraThemeManager.Instance.CurrentAccentOverride);

        foreach (var item in _items)
        {
            bool isSel = item.Kind == active;
            if (isSel)
            {
                item.Container.Background = new LinearGradientBrush
                {
                    StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                    EndPoint = new RelativePoint(1, 1, RelativeUnit.Relative),
                    GradientStops =
                    {
                        new GradientStop(Color.FromArgb(theme.IsDark ? (byte)70 : (byte)45, primary.R, primary.G, primary.B), 0.0),
                        new GradientStop(Color.FromArgb(theme.IsDark ? (byte)30 : (byte)22, sec.R, sec.G, sec.B), 1.0)
                    }
                };
                item.Container.BorderBrush = new SolidColorBrush(Color.FromArgb(140, primary.R, primary.G, primary.B));
                item.Container.BorderThickness = new Thickness(1);
                item.Label.Foreground = StormThemeBrushes.PrimaryText;
            }
            else
            {
                item.Container.Background = Brushes.Transparent;
                item.Container.BorderBrush = Brushes.Transparent;
                item.Container.BorderThickness = new Thickness(0);
                item.Label.Foreground = StormThemeBrushes.SecondaryText;
            }
        }
    }

    private void ApplyLocalization()
    {
        foreach (var item in _items)
        {
            item.Label.Text = item.Kind switch
            {
                NavSectionKind.Library => GbcaLoc.T("NavLibrary"),
                NavSectionKind.Favorites => GbcaLoc.T("NavFavorites"),
                NavSectionKind.Recent => GbcaLoc.T("NavRecent"),
                NavSectionKind.Achievements => GbcaLoc.T("NavAchievements"),
                NavSectionKind.Netplay => GbcaLoc.T("NavNetplay"),
        NavSectionKind.Stats => GbcaLoc.T("NavStats"),
                NavSectionKind.Catalog => GbcaLoc.T("NavCatalog"),
                NavSectionKind.SkinsAndOverlays => GbcaLoc.T("NavSkins"),
                NavSectionKind.Settings => GbcaLoc.T("NavSettings"),
                _ => item.Label.Text
            };
        }
    }

    private void UpdateCatalogBadge()
    {
        if (_catalogBadge == null || _catalogBadgeText == null) return;
        int count = StormN64UiState.Instance.AvailableRomUpdates.Count;
        _catalogBadge.IsVisible = count > 0;
        _catalogBadgeText.Text = count > 99 ? "99+" : count.ToString();
    }
}

public class NavDockView : Border
{
    private readonly List<(NavSectionKind Kind, Border Container, TextBlock LabelText)> _items = [];

    public NavDockView()
    {
        Height = 64;
        HorizontalAlignment = HorizontalAlignment.Center;
        VerticalAlignment = VerticalAlignment.Bottom;
        Margin = new Thickness(12, 0, 12, 10);
        Padding = new Thickness(8, 4);
        CornerRadius = new CornerRadius(20);
        BorderThickness = new Thickness(1);

        var row = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Spacing = 4
        };
        AddDockBtn(row, NavSectionKind.Library, AuroraIconKind.LibraryGrid, GbcaLoc.T("NavLibrary"));
        AddDockBtn(row, NavSectionKind.Favorites, AuroraIconKind.StarFavorite, GbcaLoc.T("NavFavorites"));
        AddDockBtn(row, NavSectionKind.Recent, AuroraIconKind.RecentClock, GbcaLoc.T("NavRecent"));
        AddDockBtn(row, NavSectionKind.Achievements, AuroraIconKind.TrophyCrown, GbcaLoc.T("NavAchievements"));
        AddDockBtn(row, NavSectionKind.Netplay, AuroraIconKind.WifiGlobe, GbcaLoc.T("NavNetplay"));
        AddDockBtn(row, NavSectionKind.Catalog, AuroraIconKind.ImportBox, GbcaLoc.T("NavCatalog"));
        AddDockBtn(row, NavSectionKind.SkinsAndOverlays, AuroraIconKind.ShaderPrism, GbcaLoc.T("NavSkins"));
        AddDockBtn(row, NavSectionKind.Settings, AuroraIconKind.SettingsCore, GbcaLoc.T("NavSettings"));
        Child = row;

        StormN64UiState.Instance.NavSectionChanged += _ => UpdateActiveStyles();
        GbcaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(ApplyLocalization);
        StormThemeBrushes.BindTheme(this, () =>
        {
            Background = StormThemeBrushes.GlassPanel;
            BorderBrush = StormThemeBrushes.StrongBorder;
            UpdateActiveStyles();
        });
        UpdateActiveStyles();
    }

    private void ApplyLocalization()
    {
        foreach (var (kind, container, labelText) in _items)
        {
            string tip = kind switch
            {
                NavSectionKind.Library => GbcaLoc.T("NavLibrary"),
                NavSectionKind.Favorites => GbcaLoc.T("NavFavorites"),
                NavSectionKind.Recent => GbcaLoc.T("NavRecent"),
                NavSectionKind.Achievements => GbcaLoc.T("NavAchievements"),
                NavSectionKind.Netplay => GbcaLoc.T("NavNetplay"),
        NavSectionKind.Stats => GbcaLoc.T("NavStats"),
                NavSectionKind.Catalog => GbcaLoc.T("NavCatalog"),
                NavSectionKind.SkinsAndOverlays => GbcaLoc.T("NavSkins"),
                NavSectionKind.Settings => GbcaLoc.T("NavSettings"),
                _ => string.Empty
            };
            if (!string.IsNullOrEmpty(tip))
            {
                labelText.Text = tip;
                ToolTip.SetTip(container, tip);
            }
        }
    }

    private void AddDockBtn(StackPanel row, NavSectionKind kind, AuroraIconKind icon, string label)
    {
        var btn = new Border
        {
            Width = 44,
            Height = 48,
            CornerRadius = new CornerRadius(12),
            Background = Brushes.Transparent,
            Cursor = new Cursor(StandardCursorType.Hand),
            HorizontalAlignment = HorizontalAlignment.Center
        };
        var stack = new StackPanel
        {
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Spacing = 2
        };
        stack.Children.Add(new AuroraVectorIcon
        {
            Kind = icon,
            Size = 20,
            HorizontalAlignment = HorizontalAlignment.Center
        });
        var labelText = new TextBlock
        {
            Text = label,
            FontSize = 8.5,
            FontWeight = FontWeight.Medium,
            Foreground = StormThemeBrushes.SecondaryText,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        stack.Children.Add(labelText);
        btn.Child = stack;

        ToolTip.SetTip(btn, label);
        btn.PointerEntered += (_, _) =>
        {
            if (StormN64UiState.Instance.ActiveNavSection != kind)
            {
                btn.Background = StormThemeBrushes.HoverSurface;
                AuroraTactileFeedbackService.Instance.PlayHoverTick();
            }
        };
        btn.PointerExited += (_, _) =>
        {
            if (StormN64UiState.Instance.ActiveNavSection != kind)
            {
                btn.Background = Brushes.Transparent;
            }
        };
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            StormN64UiState.Instance.SetNavSection(kind);
        };
        row.Children.Add(btn);
        _items.Add((kind, btn, labelText));
    }

    private void UpdateActiveStyles()
    {
        var active = StormN64UiState.Instance.ActiveNavSection;
        var theme = AuroraThemeManager.Instance.CurrentTheme;
        var (primary, sec) = AuroraThemeManager.ResolveAccentColors(theme, AuroraThemeManager.Instance.CurrentAccentOverride);

        foreach (var (kind, container, labelText) in _items)
        {
            bool isSel = kind == active;
            labelText.Foreground = isSel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText;
            if (isSel)
            {
                container.Background = new LinearGradientBrush
                {
                    StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                    EndPoint = new RelativePoint(1, 1, RelativeUnit.Relative),
                    GradientStops =
                    {
                        new GradientStop(Color.FromArgb(theme.IsDark ? (byte)80 : (byte)45, primary.R, primary.G, primary.B), 0.0),
                        new GradientStop(Color.FromArgb(theme.IsDark ? (byte)40 : (byte)22, sec.R, sec.G, sec.B), 1.0)
                    }
                };
                container.BorderBrush = new SolidColorBrush(Color.FromArgb(140, primary.R, primary.G, primary.B));
                container.BorderThickness = new Thickness(1);
            }
            else
            {
                container.Background = Brushes.Transparent;
                container.BorderBrush = Brushes.Transparent;
                container.BorderThickness = new Thickness(0);
            }
        }
    }
}
