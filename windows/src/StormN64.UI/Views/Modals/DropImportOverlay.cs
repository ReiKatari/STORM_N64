// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using StormN64.Core.Library;
using StormN64.Core.Localization;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Modals;

public class DropImportOverlay : Border
{
    public static bool IsSupportedImportFile(string path) => GbcaRomLibrary.IsSupportedRomExtension(path);

    public DropImportOverlay()
    {
        HorizontalAlignment = HorizontalAlignment.Stretch;
        VerticalAlignment = VerticalAlignment.Stretch;
        Padding = new Thickness(24);
        IsHitTestVisible = false;

        var centerBorder = new Border
        {
            MaxWidth = 460,
            MinHeight = 200,
            Padding = new Thickness(24),
            CornerRadius = new CornerRadius(16),
            BorderThickness = new Thickness(2),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };

        var stack = new StackPanel
        {
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center,
            Spacing = 10
        };

        stack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.ImportBox, Size = 48, HorizontalAlignment = HorizontalAlignment.Center });
        var titleText = new TextBlock
        {
            Text = GbcaLoc.T("DropImportTitle"),
            FontSize = 13.5,
            FontWeight = FontWeight.Bold,
            TextWrapping = TextWrapping.Wrap,
            TextAlignment = TextAlignment.Center,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        var subText = new TextBlock
        {
            Text = GbcaLoc.T("DropImportSubAll"),
            FontSize = 11.5,
            TextWrapping = TextWrapping.Wrap,
            TextAlignment = TextAlignment.Center,
            HorizontalAlignment = HorizontalAlignment.Center
        };
        stack.Children.Add(titleText);
        stack.Children.Add(subText);

        centerBorder.Child = stack;
        Child = centerBorder;

        GbcaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() =>
        {
            titleText.Text = GbcaLoc.T("DropImportTitle");
            subText.Text = GbcaLoc.T("DropImportSubAll");
        });

        StormThemeBrushes.BindTheme(this, () =>
        {
            Background = new SolidColorBrush(StormThemeBrushes.IsDark
                ? Color.FromArgb(200, 10, 15, 25)
                : Color.FromArgb(190, 226, 232, 240));
            centerBorder.Background = StormThemeBrushes.GlassPanel;
            centerBorder.BorderBrush = StormThemeBrushes.Accent;
            titleText.Foreground = StormThemeBrushes.PrimaryText;
            subText.Foreground = StormThemeBrushes.SecondaryText;
        });
    }
}
