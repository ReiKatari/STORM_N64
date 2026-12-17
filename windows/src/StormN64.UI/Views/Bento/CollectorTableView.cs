// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Services;
using StormN64.Core.Library;
using StormN64.Core.Localization;
using StormN64.Core.Configuration;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Bento;

public class CollectorTableView : Border
{
    private const string WideColumns = "82,*,84,78,80,88,74,116";
    private const string NarrowColumns = "78,*,76,0,74,0,0,108";

    private readonly Grid _header;
    private readonly StackPanel _rowsStack;
    private readonly List<Border> _headerCells = [];
    private readonly List<TextBlock> _headerTexts = [];
    private readonly List<(N64RomRecord Rom, Grid Row, List<Border> AllCells, List<TextBlock> BodyTexts, List<Control> SecondaryCols)> _rows = [];
    private bool _isNarrow;

    public Func<IReadOnlyList<N64RomRecord>>? CustomRomProvider { get; set; }

    public CollectorTableView()
    {
        BorderThickness = new Thickness(1);
        CornerRadius = new CornerRadius(12);
        ClipToBounds = true;

        var mainGrid = new Grid { RowDefinitions = new RowDefinitions("Auto,*") };
        _header = new Grid
        {
            Height = 36,
            Margin = new Thickness(0, 0, 8, 0),
            ColumnDefinitions = new ColumnDefinitions(WideColumns)
        };

        _header.Children.Add(CreateHeaderCell(N64Loc.T("ColPlatform"), 0));
        _header.Children.Add(CreateHeaderCell(N64Loc.T("ColGameTitle"), 1));
        _header.Children.Add(CreateHeaderCell(N64Loc.T("ColRegion"), 2));
        _header.Children.Add(CreateHeaderCell(N64Loc.T("ColCode"), 3));
        _header.Children.Add(CreateHeaderCell(N64Loc.T("ColSize"), 4));
        _header.Children.Add(CreateHeaderCell("CRC32", 5));
        _header.Children.Add(CreateHeaderCell(N64Loc.T("ColPlays"), 6));
        _header.Children.Add(CreateHeaderCell(N64Loc.T("ColLastPlayed"), 7));
        mainGrid.Children.Add(_header);

        _rowsStack = new StackPanel();
        var scroll = new ScrollViewer
        {
            Content = _rowsStack,
            Padding = new Thickness(0, 0, 8, 0),
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto
        };
        mainGrid.Children.Add(scroll);
        Grid.SetRow(scroll, 1);
        Child = mainGrid;

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                bool narrow = Bounds.Width < 820;
                if (narrow != _isNarrow)
                {
                    _isNarrow = narrow;
                    ApplyColumnResponsiveness();
                }
            }
        };

        void OnLanguageChanged(string _) => ApplyLocalization();
        AttachedToVisualTree += (_, _) =>
        {
            N64Loc.LanguageChanged -= OnLanguageChanged;
            N64Loc.LanguageChanged += OnLanguageChanged;
            ApplyLocalization();
        };
        DetachedFromVisualTree += (_, _) => N64Loc.LanguageChanged -= OnLanguageChanged;

        StormN64UiState.Instance.Library.LibraryChanged += () => Dispatcher.UIThread.Post(RefreshRows);
        StormN64UiState.Instance.FilterChanged += RefreshRows;
        StormN64UiState.Instance.SettingsSaved += RefreshRows;
        StormN64UiState.Instance.EmulationStopped += RefreshRows;
        StormN64UiState.Instance.StateChanged += RefreshRows;
        StormN64UiState.Instance.RomSelected += UpdateSelectionVisual;
        StormThemeBrushes.BindTheme(this, () =>
        {
            Background = StormThemeBrushes.GlassPanel;
            BorderBrush = StormThemeBrushes.SubtleBorder;
            _header.Background = StormThemeBrushes.CardSurface;
            var subtle = StormThemeBrushes.SubtleBorder;
            var sec = StormThemeBrushes.SecondaryText;
            foreach (var cell in _headerCells) cell.BorderBrush = subtle;
            foreach (var tb in _headerTexts) tb.Foreground = sec;
            RefreshRows();
        });
        RefreshRows();
    }

    private Border CreateHeaderCell(string title, int col)
    {
        var border = new Border
        {
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(col > 0 ? 1 : 0, 0, 0, 1),
            Padding = new Thickness(8, 0),
            VerticalAlignment = VerticalAlignment.Stretch
        };
        var tb = new TextBlock
        {
            Text = title,
            FontSize = 10,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.SecondaryText,
            VerticalAlignment = VerticalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        border.Child = tb;
        Grid.SetColumn(border, col);
        _headerCells.Add(border);
        _headerTexts.Add(tb);
        return border;
    }

    private void ApplyColumnResponsiveness()
    {
        string cols = _isNarrow ? NarrowColumns : WideColumns;
        _header.ColumnDefinitions = new ColumnDefinitions(cols);
        for (int i = 0; i < _headerCells.Count; i++)
        {
            if (i is 3 or 5 or 6) _headerCells[i].IsVisible = !_isNarrow;
        }
        foreach (var item in _rows)
        {
            item.Row.ColumnDefinitions = new ColumnDefinitions(cols);
            foreach (var c in item.SecondaryCols) c.IsVisible = !_isNarrow;
        }
    }

    public void UpdateSelectionVisual(N64RomRecord? selected)
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(() => UpdateSelectionVisual(selected));
            return;
        }
        var selBrush = new SolidColorBrush(Color.FromArgb(60, 56, 189, 248));
        foreach (var item in _rows)
        {
            bool isSel = selected != null && string.Equals(selected.FilePath, item.Rom.FilePath, StringComparison.OrdinalIgnoreCase);
            item.Row.Background = isSel ? selBrush : Brushes.Transparent;
        }
    }

    public void ApplyLocalization()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(ApplyLocalization);
            return;
        }
        if (_headerTexts.Count >= 8)
        {
            _headerTexts[0].Text = N64Loc.T("ColPlatform");
            _headerTexts[1].Text = N64Loc.T("ColGameTitle");
            _headerTexts[2].Text = N64Loc.T("ColRegion");
            _headerTexts[3].Text = N64Loc.T("ColCode");
            _headerTexts[4].Text = N64Loc.T("ColSize");
            _headerTexts[5].Text = "CRC32";
            _headerTexts[6].Text = N64Loc.T("ColPlays");
            _headerTexts[7].Text = N64Loc.T("ColLastPlayed");
        }
        RefreshRows();
    }

    public void RefreshRows()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(RefreshRows);
            return;
        }
        _rowsStack.Children.Clear();
        _rows.Clear();
        var roms = CustomRomProvider != null ? CustomRomProvider() : StormN64UiState.Instance.GetFilteredRoms();
        var selected = StormN64UiState.Instance.SelectedRom;
        string cols = _isNarrow ? NarrowColumns : WideColumns;
        var subtle = StormThemeBrushes.SubtleBorder;
        var bodyText = StormThemeBrushes.BodyText;
        var selBrush = new SolidColorBrush(Color.FromArgb(60, 56, 189, 248));

        foreach (var rom in roms)
        {
            bool isSel = string.Equals(selected?.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase);
            Color platColor = BentoRomCard.GetPlatformBadgeColor(rom.Platform);

            var row = new Grid
            {
                Height = 48,
                Background = isSel ? selBrush : Brushes.Transparent,
                Cursor = new Cursor(StandardCursorType.Hand),
                ColumnDefinitions = new ColumnDefinitions(cols)
            };

            var allCells = new List<Border>();
            var bodyTexts = new List<TextBlock>();
            var secCols = new List<Control>();

            var platCell = new Border
            {
                BorderBrush = subtle,
                BorderThickness = new Thickness(0, 0, 0, 1),
                Padding = new Thickness(8, 0),
                Child = new Border
                {
                    HorizontalAlignment = HorizontalAlignment.Center,
                    VerticalAlignment = VerticalAlignment.Center,
                    Child = BentoRomCard.CreateTagBadge(rom.PlatformShortName, platColor, true)
                }
            };
            allCells.Add(platCell);
            row.Children.Add(platCell);

            row.Children.Add(CreateDataCell(rom.GetDisplayTitle(), 1, subtle, bodyText, allCells, bodyTexts, bold: true));
            row.Children.Add(CreateDataCell(N64Loc.LocalizeRegion(rom.RegionBadgeCode), 2, subtle, bodyText, allCells, bodyTexts, hexColor: "#38BDF8"));

            var codeCell = CreateDataCell(string.IsNullOrWhiteSpace(rom.GameCode) ? "-" : rom.GameCode, 3, subtle, bodyText, allCells, bodyTexts);
            codeCell.IsVisible = !_isNarrow;
            secCols.Add(codeCell);
            row.Children.Add(codeCell);

            row.Children.Add(CreateDataCell(BentoRomCard.FormatRomSize(rom.RomSize), 4, subtle, bodyText, allCells, bodyTexts));

            var crcCell = CreateDataCell(rom.Crc32Hex, 5, subtle, bodyText, allCells, bodyTexts, hexColor: "#A855F7");
            crcCell.IsVisible = !_isNarrow;
            secCols.Add(crcCell);
            row.Children.Add(crcCell);

            var playCell = CreateDataCell(rom.PlayCount.ToString(), 6, subtle, bodyText, allCells, bodyTexts);
            playCell.IsVisible = !_isNarrow;
            secCols.Add(playCell);
            row.Children.Add(playCell);

            row.Children.Add(CreateDataCell(rom.LastPlayedUtc.HasValue ? $"{rom.LastPlayedUtc.Value.ToLocalTime():dd.MM.yyyy HH:mm}" : "-", 7, subtle, bodyText, allCells, bodyTexts));

            row.PointerEntered += (_, _) =>
            {
                if (!string.Equals(StormN64UiState.Instance.SelectedRom?.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase))
                {
                    row.Background = StormThemeBrushes.HoverSurface;
                }
            };
            row.PointerExited += (_, _) =>
            {
                if (!string.Equals(StormN64UiState.Instance.SelectedRom?.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase))
                {
                    row.Background = Brushes.Transparent;
                }
            };
            row.PointerPressed += (_, e) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                StormN64UiState.Instance.SelectRom(rom);
                if (e.GetCurrentPoint(row).Properties.IsRightButtonPressed)
                {
                    e.Handled = true;
                    BentoRomCard.ShowRomContextMenu(row, rom);
                }
            };
            row.DoubleTapped += (_, _) => StormN64UiState.Instance.StartEmulation(rom);

            _rows.Add((rom, row, allCells, bodyTexts, secCols));
            _rowsStack.Children.Add(row);
        }
    }

    private static Border CreateDataCell(
        string text,
        int col,
        IBrush borderBrush,
        IBrush defaultTextBrush,
        List<Border> allCells,
        List<TextBlock> bodyTexts,
        bool bold = false,
        string? hexColor = null)
    {
        var border = new Border
        {
            BorderBrush = borderBrush,
            BorderThickness = new Thickness(col > 0 ? 1 : 0, 0, 0, 1),
            Padding = new Thickness(8, 0),
            VerticalAlignment = VerticalAlignment.Stretch
        };
        var tb = new TextBlock
        {
            Text = text,
            FontSize = 11.5,
            FontWeight = bold ? FontWeight.Bold : FontWeight.Normal,
            Foreground = hexColor != null ? new SolidColorBrush(Color.Parse(hexColor)) : defaultTextBrush,
            VerticalAlignment = VerticalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        border.Child = tb;
        Grid.SetColumn(border, col);
        allCells.Add(border);
        if (hexColor == null) bodyTexts.Add(tb);
        return border;
    }
}
