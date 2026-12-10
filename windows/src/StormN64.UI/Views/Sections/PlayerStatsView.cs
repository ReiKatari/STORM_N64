// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Text;
using System.Threading.Tasks;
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
using Storm.AuroraFluid.Kit.Themes;
using StormN64.Core.Localization;
using StormN64.Core.Configuration;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Sections;

/// <summary>
/// 3-Tab Player Statistics View aligned with STORM DS / STORM SPECTRUM (Overview, Analytics Bar Chart, By Game)
/// with JSON and CSV export support.
/// </summary>
public sealed class PlayerStatsView : Grid
{
    private readonly StackPanel _tabRow;
    private readonly ScrollViewer _contentScroll;
    private readonly TextBlock _headerTitle;
    private readonly TextBlock _exportJsonLabel;
    private readonly TextBlock _exportCsvLabel;
    private readonly List<(int Index, Border Btn, TextBlock Label)> _tabButtons = [];
    private int _activeTab;

    public PlayerStatsView()
    {
        Margin = new Thickness(16, 8, 16, 8);
        RowDefinitions = new RowDefinitions("Auto,Auto,*");

        var headerGrid = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            Margin = new Thickness(0, 0, 0, 10)
        };

        var headerStack = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 10,
            VerticalAlignment = VerticalAlignment.Center
        };
        headerStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.TimelineFilm, Size = 22, VerticalAlignment = VerticalAlignment.Center });
        _headerTitle = new TextBlock
        {
            Text = GbcaLoc.T("NavStats"),
            FontSize = 18,
            FontWeight = FontWeight.Bold,
            VerticalAlignment = VerticalAlignment.Center
        };
        headerStack.Children.Add(_headerTitle);
        headerGrid.Children.Add(headerStack);

        var exportRow = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 8,
            VerticalAlignment = VerticalAlignment.Center
        };
        var exportJsonBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0) };
        _exportJsonLabel = new TextBlock
        {
            Text = GbcaLoc.T("StatsExportJson"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        exportJsonBtn.Content = _exportJsonLabel;
        exportJsonBtn.Click += async (_, _) => await ExportStatsAsync(isJson: true);
        exportRow.Children.Add(exportJsonBtn);

        var exportCsvBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0) };
        _exportCsvLabel = new TextBlock
        {
            Text = GbcaLoc.T("StatsExportCsv"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        exportCsvBtn.Content = _exportCsvLabel;
        exportCsvBtn.Click += async (_, _) => await ExportStatsAsync(isJson: false);
        exportRow.Children.Add(exportCsvBtn);

        headerGrid.Children.Add(exportRow);
        Grid.SetColumn(exportRow, 1);
        Children.Add(headerGrid);

        _tabRow = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 6,
            Margin = new Thickness(0, 0, 0, 10)
        };
        AddTab(0, GbcaLoc.T("StatsTabOverview"));
        AddTab(1, GbcaLoc.T("StatsTabAnalytics"));
        AddTab(2, GbcaLoc.T("StatsTabByGame"));
        Children.Add(_tabRow);
        Grid.SetRow(_tabRow, 1);

        _contentScroll = new ScrollViewer();
        Children.Add(_contentScroll);
        Grid.SetRow(_contentScroll, 2);

        StormN64UiState.Instance.Library.LibraryChanged += () => Dispatcher.UIThread.Post(Refresh);
        StormN64UiState.Instance.EmulationStopped += () => Dispatcher.UIThread.Post(Refresh);
        StormN64UiState.Instance.SettingsSaved += () => Dispatcher.UIThread.Post(Refresh);

        Refresh();
    }

    private void AddTab(int index, string text)
    {
        var lbl = new TextBlock
        {
            Text = text,
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText
        };
        var b = new Border
        {
            Padding = new Thickness(14, 7),
            CornerRadius = new CornerRadius(9),
            Background = StormThemeBrushes.CardSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = lbl
        };
        b.PointerPressed += (_, _) =>
        {
            _activeTab = index;
            Refresh();
        };
        _tabButtons.Add((index, b, lbl));
        _tabRow.Children.Add(b);
    }

    public void Refresh()
    {
        if (!Dispatcher.UIThread.CheckAccess())
        {
            Dispatcher.UIThread.Post(Refresh);
            return;
        }

        _headerTitle.Text = GbcaLoc.T("NavStats");
        _exportJsonLabel.Text = GbcaLoc.T("StatsExportJson");
        _exportCsvLabel.Text = GbcaLoc.T("StatsExportCsv");
        string[] tabKeys = ["StatsTabOverview", "StatsTabAnalytics", "StatsTabByGame"];
        for (int i = 0; i < _tabButtons.Count && i < tabKeys.Length; i++)
        {
            _tabButtons[i].Label.Text = GbcaLoc.T(tabKeys[i]);
        }

        var primary = StormThemeBrushes.AccentPrimaryColor;
        foreach (var (idx, btn, tb) in _tabButtons)
        {
            bool sel = idx == _activeTab;
            btn.Background = sel
                ? new SolidColorBrush(Color.FromArgb(40, primary.R, primary.G, primary.B))
                : StormThemeBrushes.CardSurface;
            btn.BorderBrush = sel ? new SolidColorBrush(primary) : StormThemeBrushes.SubtleBorder;
            tb.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText;
        }

        var roms = StormN64UiState.Instance.Library.AllRoms;
        var panel = new StackPanel { Spacing = 14 };

        switch (_activeTab)
        {
            case 0:
                BuildOverview(panel, roms);
                break;
            case 1:
                BuildAnalytics(panel, roms);
                break;
            default:
                BuildByGame(panel, roms);
                break;
        }

        _contentScroll.Content = panel;
    }

    private static void BuildOverview(StackPanel panel, IReadOnlyList<GbcaRomRecord> roms)
    {
        int totalLaunches = roms.Sum(r => r.PlayCount);
        int favorites = roms.Count(r => r.IsFavorite);
        var lastPlayed = roms
            .Where(r => r.LastPlayedUtc.HasValue)
            .OrderByDescending(r => r.LastPlayedUtc!.Value)
            .Select(r => r.LastPlayedUtc!.Value.ToLocalTime().ToString("dd.MM HH:mm", CultureInfo.InvariantCulture))
            .FirstOrDefault() ?? "-";
        var topGame = roms
            .OrderByDescending(r => r.PlayCount)
            .ThenByDescending(r => r.LastPlayedUtc ?? DateTime.MinValue)
            .FirstOrDefault(r => r.PlayCount > 0 || r.LastPlayedUtc.HasValue);

        var cardsGrid = new UniformGrid { Columns = 4, Margin = new Thickness(0, 0, 0, 4) };
        cardsGrid.Children.Add(BuildStatCard(GbcaLoc.T("StatsTotalGames"), roms.Count.ToString(CultureInfo.InvariantCulture), Color.Parse("#38BDF8")));
        cardsGrid.Children.Add(BuildStatCard(GbcaLoc.T("StatsTotalTime"), lastPlayed, Color.Parse("#10B981")));
        cardsGrid.Children.Add(BuildStatCard(GbcaLoc.T("StatsTotalLaunches"), totalLaunches.ToString(CultureInfo.InvariantCulture), Color.Parse("#A855F7")));
        cardsGrid.Children.Add(BuildStatCard(GbcaLoc.T("StatsFavorites"), favorites.ToString(CultureInfo.InvariantCulture), Color.Parse("#EF4444")));
        panel.Children.Add(cardsGrid);

        if (topGame != null)
        {
            var topCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
            var ts = new StackPanel { Spacing = 4 };
            ts.Children.Add(new TextBlock
            {
                Text = GbcaLoc.T("StatsMostPlayed").ToUpperInvariant(),
                FontSize = 10.5,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.Accent
            });
            ts.Children.Add(new TextBlock
            {
                Text = topGame.GetDisplayTitle(),
                FontSize = 16,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.PrimaryText
            });
            ts.Children.Add(new TextBlock
            {
                Text = $"{topGame.PlatformShortName} | {topGame.PlayCount}x | {topGame.Crc32Hex}",
                FontSize = 12,
                Foreground = StormThemeBrushes.SecondaryText
            });
            topCard.Content = ts;
            panel.Children.Add(topCard);
        }
    }

    private static void BuildAnalytics(StackPanel panel, IReadOnlyList<GbcaRomRecord> roms)
    {
        var played = roms.Where(r => r.PlayCount > 0 || r.LastPlayedUtc.HasValue)
            .OrderByDescending(r => r.PlayCount)
            .ThenByDescending(r => r.LastPlayedUtc ?? DateTime.MinValue)
            .Take(10)
            .ToList();

        var card = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var stack = new StackPanel { Spacing = 10 };
        stack.Children.Add(new TextBlock
        {
            Text = GbcaLoc.T("StatsTabAnalytics").ToUpperInvariant(),
            FontSize = 11,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        if (played.Count == 0)
        {
            stack.Children.Add(new TextBlock
            {
                Text = "-",
                FontSize = 12,
                Foreground = StormThemeBrushes.SecondaryText
            });
        }
        else
        {
            double maxVal = Math.Max(1.0, played.Max(r => (double)Math.Max(1, r.PlayCount)));
            var accent = StormThemeBrushes.AccentPrimaryColor;

            foreach (var rom in played)
            {
                double val = Math.Max(1, rom.PlayCount);
                double ratio = Math.Clamp(val / maxVal, 0.04, 1.0);
                var row = new Grid { ColumnDefinitions = new ColumnDefinitions("190,*,52"), ColumnSpacing = 10 };
                row.Children.Add(new TextBlock
                {
                    Text = rom.GetDisplayTitle(),
                    FontSize = 11.5,
                    Foreground = StormThemeBrushes.PrimaryText,
                    TextTrimming = TextTrimming.CharacterEllipsis,
                    VerticalAlignment = VerticalAlignment.Center
                });
                var track = new Grid
                {
                    Height = 10,
                    VerticalAlignment = VerticalAlignment.Center,
                    ClipToBounds = true
                };
                track.Children.Add(new Border { Background = StormThemeBrushes.RowSurface, CornerRadius = new CornerRadius(5) });
                track.Children.Add(new Border
                {
                    Background = new SolidColorBrush(accent),
                    CornerRadius = new CornerRadius(5),
                    HorizontalAlignment = HorizontalAlignment.Left,
                    Width = ratio * 320.0
                });
                row.Children.Add(track);
                Grid.SetColumn(track, 1);

                var valText = new TextBlock
                {
                    Text = $"{rom.PlayCount}x",
                    FontSize = 11,
                    FontWeight = FontWeight.Bold,
                    Foreground = StormThemeBrushes.Accent,
                    HorizontalAlignment = HorizontalAlignment.Right,
                    VerticalAlignment = VerticalAlignment.Center
                };
                row.Children.Add(valText);
                Grid.SetColumn(valText, 2);
                stack.Children.Add(row);
            }
        }
        card.Content = stack;
        panel.Children.Add(card);

        var platformCard = new AuroraGlassCard { Padding = new Thickness(16) };
        var pStack = new StackPanel { Spacing = 8 };
        foreach (var grp in roms.GroupBy(g => g.PlatformShortName).OrderByDescending(g => g.Sum(x => x.PlayCount)))
        {
            int cnt = grp.Count();
            int plays = grp.Sum(g => g.PlayCount);
            pStack.Children.Add(new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(9),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = $"{grp.Key}  -  {cnt} | {plays}x",
                    FontSize = 12,
                    Foreground = StormThemeBrushes.PrimaryText
                }
            });
        }
        platformCard.Content = pStack;
        panel.Children.Add(platformCard);
    }

    private static void BuildByGame(StackPanel panel, IReadOnlyList<GbcaRomRecord> roms)
    {
        var sorted = roms
            .OrderByDescending(r => r.PlayCount)
            .ThenByDescending(r => r.LastPlayedUtc ?? DateTime.MinValue)
            .ThenBy(r => r.GetDisplayTitle(), StringComparer.OrdinalIgnoreCase)
            .ToList();

        foreach (var rom in sorted)
        {
            var row = new Border
            {
                Padding = new Thickness(12, 8),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.CardSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto,Auto"), ColumnSpacing = 12 };
            var left = new StackPanel { Spacing = 2 };
            left.Children.Add(new TextBlock
            {
                Text = rom.GetDisplayTitle(),
                FontSize = 12.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextTrimming = TextTrimming.CharacterEllipsis
            });
            left.Children.Add(new TextBlock
            {
                Text = $"{rom.PlatformShortName} | {rom.Crc32Hex}",
                FontSize = 10.5,
                Foreground = StormThemeBrushes.SecondaryText
            });
            g.Children.Add(left);

            var lastText = new TextBlock
            {
                Text = rom.LastPlayedUtc?.ToLocalTime().ToString("dd.MM.yyyy", CultureInfo.InvariantCulture) ?? "-",
                FontSize = 11.5,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.Accent,
                VerticalAlignment = VerticalAlignment.Center
            };
            g.Children.Add(lastText);
            Grid.SetColumn(lastText, 1);

            var launchText = new TextBlock
            {
                Text = $"{rom.PlayCount}x",
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                VerticalAlignment = VerticalAlignment.Center
            };
            g.Children.Add(launchText);
            Grid.SetColumn(launchText, 2);

            row.Child = g;
            row.PointerPressed += (_, _) =>
            {
                StormN64UiState.Instance.SelectRom(rom);
                StormN64UiState.Instance.StartEmulation(rom);
            };
            panel.Children.Add(row);
        }
    }

    private async Task ExportStatsAsync(bool isJson)
    {
        var top = TopLevel.GetTopLevel(this);
        if (top?.StorageProvider == null) return;

        string ext = isJson ? "json" : "csv";
        var file = await top.StorageProvider.SaveFilePickerAsync(new FilePickerSaveOptions
        {
            Title = GbcaLoc.T(isJson ? "StatsExportJson" : "StatsExportCsv"),
            SuggestedFileName = $"storm_n64_stats_{DateTime.Now:yyyyMMdd_HHmm}.{ext}",
            DefaultExtension = ext
        });
        string? path = file?.TryGetLocalPath();
        if (string.IsNullOrWhiteSpace(path)) return;

        var roms = StormN64UiState.Instance.Library.AllRoms;
        string content = isJson ? BuildJsonExport(roms) : BuildCsvExport(roms);
        await File.WriteAllTextAsync(path, content, new UTF8Encoding(encoderShouldEmitUTF8Identifier: !isJson));
        StormN64UiState.Instance.NotifyStatus(GbcaLoc.Format("StatsExportDoneFmt", Path.GetFileName(path)));
    }

    private static string BuildJsonExport(IReadOnlyList<GbcaRomRecord> roms)
    {
        var sb = new StringBuilder();
        sb.AppendLine("{");
        sb.AppendLine($"  \"exportedAtUtc\": \"{DateTime.UtcNow:O}\",");
        sb.AppendLine($"  \"totalGames\": {roms.Count},");
        sb.AppendLine($"  \"totalLaunches\": {roms.Sum(r => r.PlayCount)},");
        sb.AppendLine($"  \"favorites\": {roms.Count(r => r.IsFavorite)},");
        sb.AppendLine("  \"games\": [");
        for (int i = 0; i < roms.Count; i++)
        {
            var r = roms[i];
            string comma = i + 1 < roms.Count ? "," : string.Empty;
            string lastUtc = r.LastPlayedUtc.HasValue ? $"\"{r.LastPlayedUtc.Value:O}\"" : "null";
            sb.AppendLine($"    {{\"title\": {EscapeJson(r.GetDisplayTitle())}, \"system\": {EscapeJson(r.PlatformShortName)}, \"crc32\": {EscapeJson(r.Crc32Hex)}, \"playCount\": {r.PlayCount}, \"favorite\": {(r.IsFavorite ? "true" : "false")}, \"lastPlayedUtc\": {lastUtc}}}{comma}");
        }
        sb.AppendLine("  ]");
        sb.AppendLine("}");
        return sb.ToString();
    }

    private static string BuildCsvExport(IReadOnlyList<GbcaRomRecord> roms)
    {
        var sb = new StringBuilder();
        sb.AppendLine("Title,System,CRC32,PlayCount,Favorite,LastPlayedUtc");
        foreach (var r in roms)
        {
            string last = r.LastPlayedUtc?.ToString("O", CultureInfo.InvariantCulture) ?? string.Empty;
            sb.AppendLine($"{EscapeCsv(r.GetDisplayTitle())},{EscapeCsv(r.PlatformShortName)},{EscapeCsv(r.Crc32Hex)},{r.PlayCount},{(r.IsFavorite ? "1" : "0")},{EscapeCsv(last)}");
        }
        return sb.ToString();
    }

    private static string EscapeJson(string s) =>
        "\"" + s.Replace("\\", "\\\\").Replace("\"", "\\\"").Replace("\r", "\\r").Replace("\n", "\\n") + "\"";

    private static string EscapeCsv(string s) =>
        s.IndexOfAny([',', '"', '\r', '\n']) >= 0 ? $"\"{s.Replace("\"", "\"\"")}\"" : s;

    private static AuroraGlassCard BuildStatCard(string title, string value, Color accent)
    {
        var card = new AuroraGlassCard
        {
            Margin = new Thickness(0, 0, 8, 8),
            Padding = new Thickness(14, 12),
            SpotlightEnabled = true
        };
        var s = new StackPanel { Spacing = 4 };
        s.Children.Add(new TextBlock
        {
            Text = title,
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        s.Children.Add(new TextBlock
        {
            Text = value,
            FontSize = 20,
            FontWeight = FontWeight.Bold,
            Foreground = new SolidColorBrush(accent)
        });
        card.Content = s;
        return card;
    }
}
