// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using StormN64.Core.Configuration;
using StormN64.Core.Native;
using StormN64.Core.Localization;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Sections;

public class NetplayView : ScrollViewer
{
    private readonly TextBlock _titleBlock;
    private readonly TextBlock _linkStatusText;
    private readonly TextBlock _modeSummaryText;
    private readonly TextBlock _actionNoteText;
    private readonly ComboBox _pak1Combo;
    private readonly AuroraNeonCheckBox _expPakCheck;

    public NetplayView()
    {
        Margin = new Thickness(16, 8, 16, 8);
        Padding = new Thickness(0, 0, 14, 0);

        var rootStack = new StackPanel { Spacing = 14 };
        rootStack.Children.Add(new UnifiedNetplay4ModeCard());

        var card = new AuroraGlassCard { Padding = new Thickness(18), SpotlightEnabled = true };
        var stack = new StackPanel { Spacing = 10 };

        var titleRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        titleRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.GamepadController, Size = 22, VerticalAlignment = VerticalAlignment.Center });
        _titleBlock = new TextBlock { Text = GbcaLoc.T("MpSectionTitle"), FontSize = 15, FontWeight = FontWeight.Bold, TextWrapping = TextWrapping.Wrap };
        titleRow.Children.Add(_titleBlock);
        stack.Children.Add(titleRow);

        _linkStatusText = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.SemiBold, TextWrapping = TextWrapping.Wrap };
        _modeSummaryText = new TextBlock { Text = GbcaLoc.T("MpUiBannerDesc"), FontSize = 11.5, TextWrapping = TextWrapping.Wrap };
        _actionNoteText = new TextBlock { FontSize = 11.5, TextWrapping = TextWrapping.Wrap };
        stack.Children.Add(_linkStatusText);
        stack.Children.Add(_modeSummaryText);

        var s = StormN64UiState.Instance.Settings;
        _pak1Combo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 220,
            MaxWidth = 340,
            Width = 300,
            ItemsSource = new[] { "Controller Pak", "Rumble Pak", "Transfer Pak", "None" },
            SelectedIndex = Math.Clamp((int)s.Pak1, 0, 3)
        };
        _pak1Combo.SelectionChanged += (_, _) =>
        {
            if (_pak1Combo.SelectedIndex < 0) return;
            StormN64UiState.Instance.Settings.Pak1 = (StormN64ControllerPak)Math.Clamp(_pak1Combo.SelectedIndex, 0, 3);
            StormN64UiState.Instance.Emulator.ApplySettings(StormN64UiState.Instance.Settings);
            StormN64UiState.Instance.SaveSettings();
            RefreshData();
        };
        stack.Children.Add(CreateInputRow("Port 1 Pak:", _pak1Combo));

        _expPakCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("SetN64ExpPak"), IsChecked = s.EnableExpansionPak };
        _expPakCheck.IsCheckedChanged += (_, v) =>
        {
            StormN64UiState.Instance.Settings.EnableExpansionPak = v;
            StormN64UiState.Instance.Emulator.ApplySettings(StormN64UiState.Instance.Settings);
            StormN64UiState.Instance.SaveSettings();
            RefreshData();
        };
        stack.Children.Add(_expPakCheck);

        var btnRow = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 0) };
        btnRow.Children.Add(CreateBtn(AuroraIconKind.SaveSlotRibbon, GbcaLoc.T("HudDdFlipBtn"), () =>
        {
            StormN64UiState.Instance.Emulator.Flip64ddDiskSide();
            _actionNoteText.Text = GbcaLoc.T("HudDdFlipDone");
        }, isHero: true));
        btnRow.Children.Add(CreateBtn(AuroraIconKind.LoadSlotArrow, GbcaLoc.T("HudDdEjectBtn"), () =>
        {
            StormN64UiState.Instance.Emulator.EjectInsert64ddDisk();
            _actionNoteText.Text = GbcaLoc.T("HudDdEjectDone");
        }));
        btnRow.Children.Add(CreateBtn(AuroraIconKind.SpeedGauge, GbcaLoc.T("HudInsertCoinBtn"), () =>
        {
            StormN64UiState.Instance.Emulator.InsertCoin(0);
            _actionNoteText.Text = GbcaLoc.T("HudInsertCoinDone");
        }));
        btnRow.Children.Add(CreateBtn(AuroraIconKind.SettingsCore, GbcaLoc.T("NavSettings"), () =>
            StormN64UiState.Instance.SetNavSection(NavSectionKind.Settings)));
        stack.Children.Add(btnRow);
        stack.Children.Add(_actionNoteText);

        card.Content = stack;
        rootStack.Children.Add(card);
        Content = rootStack;

        StormThemeBrushes.BindTheme(this, RefreshData);
        GbcaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshData);
        RefreshData();
    }

    public void RefreshData()
    {
        if (!Dispatcher.UIThread.CheckAccess()) { Dispatcher.UIThread.Post(RefreshData); return; }
        var s = StormN64UiState.Instance.Settings;
        _titleBlock.Text = GbcaLoc.T("MpSectionTitle");
        _modeSummaryText.Text = GbcaLoc.T("MpUiBannerDesc");
        _linkStatusText.Text = s.EnableExpansionPak ? "8MB Expansion Pak Active | 4 Players" : "4MB Standard RAM | 4 Players";
        _linkStatusText.Foreground = StormThemeBrushes.Accent;
    }

    private static Grid CreateInputRow(string labelText, Control inputCtrl)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12 };
        g.Children.Add(new TextBlock { Text = labelText, FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, VerticalAlignment = VerticalAlignment.Center, TextWrapping = TextWrapping.Wrap });
        g.Children.Add(inputCtrl);
        Grid.SetColumn(inputCtrl, 1);
        return g;
    }

    private AuroraVolumetricButton CreateBtn(AuroraIconKind icon, string text, Action onClick, bool isHero = false)
    {
        var btn = new AuroraVolumetricButton { IsHero = isHero, Height = 32, Padding = new Thickness(12, 2), Margin = new Thickness(0, 0, 8, 6) };
        var sp = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        sp.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        sp.Children.Add(new TextBlock { Text = text, FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = isHero ? Brushes.White : StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center });
        btn.Content = sp;
        btn.Click += (_, _) => onClick();
        return btn;
    }
}
