// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormN64.Core.Localization;
using StormN64.Core.Native;
using StormN64.Core.Netplay;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Sections;

public sealed class UnifiedNetplay4ModeCard : AuroraGlassCard
{
    private readonly StormInternetRelayClient _relay = new("NES");
    private readonly TextBlock _titleBlock;
    private readonly TextBlock _statusBlock;
    private readonly TextBlock _descBlock;
    private readonly TextBlock _feedbackBlock;
    private readonly TextBlock _roomsHeader;
    private readonly ComboBox _modeCombo;
    private readonly TextBox _roomNameBox;
    private readonly TextBox _playerNameBox;
    private readonly TextBox _roomCodeBox;
    private readonly TextBox _hostIpBox;
    private readonly TextBox _portBox;
    private readonly Grid _roomNameRow;
    private readonly Grid _playerNameRow;
    private readonly Grid _roomCodeRow;
    private readonly Grid _hostIpRow;
    private readonly Grid _portRow;
    private readonly WrapPanel _actionsPanel;
    private readonly StackPanel _roomsStack;
    private readonly DispatcherTimer _statusTimer;

    private UnifiedMultiplayerMode _selectedMode = UnifiedMultiplayerMode.Local;
    private bool _localRelayConnected;
    private int _relayPlayers = 1;
    private int _relayPing;

    public UnifiedNetplay4ModeCard()
    {
        Padding = new Thickness(18);
        SpotlightEnabled = true;

        var stack = new StackPanel { Spacing = 10 };

        var titleRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        titleRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.WifiGlobe, Size = 20, VerticalAlignment = VerticalAlignment.Center });
        _titleBlock = new TextBlock { FontSize = 15, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent };
        titleRow.Children.Add(_titleBlock);
        stack.Children.Add(titleRow);

        _statusBlock = new TextBlock { FontSize = 12, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, TextWrapping = TextWrapping.Wrap };
        _descBlock = new TextBlock { FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        _feedbackBlock = new TextBlock { FontSize = 11.5, Foreground = StormThemeBrushes.Accent, TextWrapping = TextWrapping.Wrap };
        stack.Children.Add(_statusBlock);

        _modeCombo = new ComboBox { HorizontalAlignment = HorizontalAlignment.Stretch };
        _modeCombo.SelectionChanged += (_, _) =>
        {
            if (_modeCombo.SelectedIndex is >= 0 and <= 3)
            {
                _selectedMode = (UnifiedMultiplayerMode)_modeCombo.SelectedIndex;
                UpdateModeVisibility();
            }
        };
        stack.Children.Add(_modeCombo);
        stack.Children.Add(_descBlock);

        _roomNameBox = new TextBox { Text = "STORM-NES", Width = 280, HorizontalAlignment = HorizontalAlignment.Right };
        _playerNameBox = new TextBox { Text = "Player 1", Width = 280, HorizontalAlignment = HorizontalAlignment.Right };
        _roomCodeBox = new TextBox { Text = string.Empty, Width = 280, HorizontalAlignment = HorizontalAlignment.Right };
        _hostIpBox = new TextBox { Text = "192.168.1.100", Width = 280, HorizontalAlignment = HorizontalAlignment.Right };
        _portBox = new TextBox { Text = "55435", Width = 280, HorizontalAlignment = HorizontalAlignment.Right };

        _roomNameRow = MakeFieldRow(string.Empty, _roomNameBox);
        _playerNameRow = MakeFieldRow(string.Empty, _playerNameBox);
        _roomCodeRow = MakeFieldRow(string.Empty, _roomCodeBox);
        _hostIpRow = MakeFieldRow(string.Empty, _hostIpBox);
        _portRow = MakeFieldRow(string.Empty, _portBox);

        stack.Children.Add(_roomNameRow);
        stack.Children.Add(_playerNameRow);
        stack.Children.Add(_roomCodeRow);
        stack.Children.Add(_hostIpRow);
        stack.Children.Add(_portRow);

        _actionsPanel = new WrapPanel { Orientation = Orientation.Horizontal };
        stack.Children.Add(_actionsPanel);
        stack.Children.Add(_feedbackBlock);

        _roomsHeader = new TextBlock { FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.SecondaryText };
        _roomsStack = new StackPanel { Spacing = 5 };
        stack.Children.Add(_roomsHeader);
        stack.Children.Add(_roomsStack);

        Content = stack;

        _statusTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(1) };
        _statusTimer.Tick += (_, _) => RefreshStatusText();
        AttachedToVisualTree += (_, _) => _statusTimer.Start();
        DetachedFromVisualTree += (_, _) =>
        {
            _statusTimer.Stop();
            _relay.StopRelayLoop();
        };

        GbcaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(ApplyLocalization);
        StormThemeBrushes.BindTheme(this, ApplyLocalization);
        ApplyLocalization();
        UpdateModeVisibility();
    }

    private static nint GetNativeCtx() => StormN64UiState.Instance.Emulator.NativeContext;
    private static string GetGameTitle()
    {
        string key = StormN64UiState.Instance.Emulator.ActiveRomKey;
        return string.IsNullOrWhiteSpace(key) ? "NES Session" : Path.GetFileNameWithoutExtension(key);
    }

    private void ApplyLocalization()
    {
        _titleBlock.Text = GbcaLoc.T("Np4HubTitle");
        int prev = _modeCombo.SelectedIndex;
        _modeCombo.ItemsSource = new[]
        {
            GbcaLoc.T("Np4ModeLocal"),
            GbcaLoc.T("Np4ModeLan"),
            GbcaLoc.T("Np4ModeInternet"),
            GbcaLoc.T("Np4ModeLocalNet"),
        };
        _modeCombo.SelectedIndex = prev >= 0 ? prev : 0;

        SetRowLabel(_roomNameRow, GbcaLoc.T("Np4RoomNameLabel"));
        SetRowLabel(_playerNameRow, GbcaLoc.T("Np4PlayerNameLabel"));
        SetRowLabel(_roomCodeRow, GbcaLoc.T("Np4RoomCodeLabel"));
        SetRowLabel(_hostIpRow, GbcaLoc.T("Np4HostIpLabel"));
        SetRowLabel(_portRow, GbcaLoc.T("Np4PortLabel"));
        UpdateModeVisibility();
        RefreshStatusText();
    }

    private void UpdateModeVisibility()
    {
        _roomNameRow.IsVisible = _selectedMode == UnifiedMultiplayerMode.Lan;
        _hostIpRow.IsVisible = _selectedMode == UnifiedMultiplayerMode.Lan;
        _portRow.IsVisible = _selectedMode == UnifiedMultiplayerMode.Lan;
        _playerNameRow.IsVisible = _selectedMode is UnifiedMultiplayerMode.Internet or UnifiedMultiplayerMode.LocalOverInternet;
        _roomCodeRow.IsVisible = _selectedMode is UnifiedMultiplayerMode.Internet or UnifiedMultiplayerMode.LocalOverInternet;
        _roomsHeader.IsVisible = _selectedMode != UnifiedMultiplayerMode.Local;
        _roomsStack.IsVisible = _selectedMode != UnifiedMultiplayerMode.Local;

        _descBlock.Text = _selectedMode switch
        {
            UnifiedMultiplayerMode.Local => GbcaLoc.T("Np4LocalDesc"),
            UnifiedMultiplayerMode.Lan => GbcaLoc.T("Np4LanDesc"),
            UnifiedMultiplayerMode.Internet => GbcaLoc.T("Np4InternetDesc"),
            _ => GbcaLoc.T("Np4LocalNetDesc"),
        };
        _roomsHeader.Text = _selectedMode == UnifiedMultiplayerMode.Lan
            ? GbcaLoc.T("Np4LanRoomsHeader")
            : GbcaLoc.T("Np4SgwRoomsHeader");

        RebuildActionButtons();
    }

    private void RebuildActionButtons()
    {
        _actionsPanel.Children.Clear();
        switch (_selectedMode)
        {
            case UnifiedMultiplayerMode.Local:
                _actionsPanel.Children.Add(MakeButton(AuroraIconKind.GamepadController, GbcaLoc.T("Np4BtnStartLocal"), true, StartLocal));
                break;
            case UnifiedMultiplayerMode.Lan:
                _actionsPanel.Children.Add(MakeButton(AuroraIconKind.LanMesh, GbcaLoc.T("Np4BtnHostLan"), true, HostLan));
                _actionsPanel.Children.Add(MakeButton(AuroraIconKind.WifiGlobe, GbcaLoc.T("Np4BtnJoinLan"), false, JoinLan));
                _actionsPanel.Children.Add(MakeButton(AuroraIconKind.ResetCycle, GbcaLoc.T("Np4BtnScanLan"), false, ScanLanAsync));
                break;
            case UnifiedMultiplayerMode.Internet:
            case UnifiedMultiplayerMode.LocalOverInternet:
                _actionsPanel.Children.Add(MakeButton(AuroraIconKind.WifiGlobe, GbcaLoc.T("Np4BtnCreateRoom"), true, CreateInternetRoomAsync));
                _actionsPanel.Children.Add(MakeButton(AuroraIconKind.LanMesh, GbcaLoc.T("Np4BtnJoinRoom"), false, JoinInternetRoomAsync));
                _actionsPanel.Children.Add(MakeButton(AuroraIconKind.ResetCycle, GbcaLoc.T("Np4BtnListRooms"), false, RefreshInternetRoomsAsync));
                break;
        }
        _actionsPanel.Children.Add(MakeButton(AuroraIconKind.StopOctagon, GbcaLoc.T("Np4BtnDisconnect"), false, DisconnectAsync));
    }

    private void StartLocal()
    {
        _relay.StopRelayLoop();
        nint ctx = GetNativeCtx();
        if (ctx != nint.Zero) NativeCoreBindings.NetplayStartLocal(ctx, GetGameTitle());
        _localRelayConnected = true;
        _feedbackBlock.Text = GbcaLoc.T("Np4LocalStarted");
        RefreshStatusText();
    }

    private void HostLan()
    {
        _relay.StopRelayLoop();
        ushort port = ushort.TryParse(_portBox.Text, out ushort p) ? p : (ushort)55435;
        string room = string.IsNullOrWhiteSpace(_roomNameBox.Text) ? "STORM-NES" : _roomNameBox.Text.Trim();
        nint ctx = GetNativeCtx();
        if (ctx != nint.Zero) NativeCoreBindings.NetplayStartLanHost(ctx, GetGameTitle(), room, port);
        _localRelayConnected = true;
        _feedbackBlock.Text = GbcaLoc.Format("Np4RoomCreatedFmt", $"{room}:{port}");
        RefreshStatusText();
    }

    private void JoinLan()
    {
        _relay.StopRelayLoop();
        ushort port = ushort.TryParse(_portBox.Text, out ushort p) ? p : (ushort)55435;
        string ip = string.IsNullOrWhiteSpace(_hostIpBox.Text) ? "127.0.0.1" : _hostIpBox.Text.Trim();
        nint ctx = GetNativeCtx();
        if (ctx != nint.Zero) NativeCoreBindings.NetplayStartLanClient(ctx, ip, port);
        _localRelayConnected = true;
        _feedbackBlock.Text = GbcaLoc.Format("Np4RoomJoinedFmt", $"{ip}:{port}", 2);
        RefreshStatusText();
    }

    private async void ScanLanAsync()
    {
        var rooms = await Task.Run(() => NativeCoreBindings.NetplayDiscoverLan(900));
        await Dispatcher.UIThread.InvokeAsync(() =>
        {
            _roomsStack.Children.Clear();
            if (rooms.Count == 0)
            {
                _roomsStack.Children.Add(new TextBlock { Text = GbcaLoc.T("Np4RoomsEmpty"), FontSize = 11, Foreground = StormThemeBrushes.SecondaryText });
                return;
            }
            foreach (var r in rooms)
            {
                var btn = MakeButton(AuroraIconKind.LanMesh, $"{r.RoomName} ({r.HostIp}:{r.Port}) - {r.PlayerCount}P", false, () =>
                {
                    _hostIpBox.Text = r.HostIp;
                    _portBox.Text = r.Port.ToString();
                    JoinLan();
                });
                _roomsStack.Children.Add(btn);
            }
        });
    }

    private async void CreateInternetRoomAsync()
    {
        bool localTunnel = _selectedMode == UnifiedMultiplayerMode.LocalOverInternet;
        string gameTitle = GetGameTitle();
        string hostName = string.IsNullOrWhiteSpace(_playerNameBox.Text) ? "Player 1" : _playerNameBox.Text.Trim();
        string? customCode = string.IsNullOrWhiteSpace(_roomCodeBox.Text) ? null : _roomCodeBox.Text.Trim();

        var (ok, session, err) = await _relay.CreateRoomAsync(gameTitle, hostName, localTunnel, "NES", customCode);
        await Dispatcher.UIThread.InvokeAsync(() =>
        {
            if (!ok)
            {
                _feedbackBlock.Text = GbcaLoc.Format("Np4ErrorFmt", err ?? "error");
                return;
            }
            _roomCodeBox.Text = session.RoomCode;
            nint ctx = GetNativeCtx();
            var mode = localTunnel ? StormNetplayMode.LocalNetHost : StormNetplayMode.InternetHost;
            if (ctx != nint.Zero)
            {
                NativeCoreBindings.NetplayStartInternet(ctx, mode, session.RoomCode, session.PlayerSlot, gameTitle, _relay.CreateNativeSendCallback());
            }
            _relay.StartRelayLoop(ctx, (players, ping) =>
            {
                _relayPlayers = players;
                _relayPing = ping;
                Dispatcher.UIThread.Post(RefreshStatusText);
            });
            _localRelayConnected = true;
            _feedbackBlock.Text = GbcaLoc.Format("Np4RoomCreatedFmt", session.RoomCode);
            RefreshStatusText();
        });
    }

    private async void JoinInternetRoomAsync()
    {
        string code = _roomCodeBox.Text?.Trim() ?? string.Empty;
        if (string.IsNullOrEmpty(code)) return;
        bool localTunnel = _selectedMode == UnifiedMultiplayerMode.LocalOverInternet;
        string peerName = string.IsNullOrWhiteSpace(_playerNameBox.Text) ? "Player 2" : _playerNameBox.Text.Trim();

        var (ok, session, err) = await _relay.JoinRoomAsync(code, peerName);
        await Dispatcher.UIThread.InvokeAsync(() =>
        {
            if (!ok)
            {
                _feedbackBlock.Text = GbcaLoc.Format("Np4ErrorFmt", err ?? "error");
                return;
            }
            _roomCodeBox.Text = session.RoomCode;
            nint ctx = GetNativeCtx();
            var mode = localTunnel ? StormNetplayMode.LocalNetClient : StormNetplayMode.InternetClient;
            if (ctx != nint.Zero)
            {
                NativeCoreBindings.NetplayStartInternet(ctx, mode, session.RoomCode, session.PlayerSlot, string.IsNullOrWhiteSpace(session.GameTitle) ? GetGameTitle() : session.GameTitle, _relay.CreateNativeSendCallback());
            }
            _relay.StartRelayLoop(ctx, (players, ping) =>
            {
                _relayPlayers = players;
                _relayPing = ping;
                Dispatcher.UIThread.Post(RefreshStatusText);
            });
            _localRelayConnected = true;
            _feedbackBlock.Text = GbcaLoc.Format("Np4RoomJoinedFmt", session.RoomCode, session.PlayerSlot + 1);
            RefreshStatusText();
        });
    }

    private async void RefreshInternetRoomsAsync()
    {
        var (ok, rooms, err) = await _relay.ListRoomsAsync("NES");
        await Dispatcher.UIThread.InvokeAsync(() =>
        {
            _roomsStack.Children.Clear();
            if (!ok)
            {
                _feedbackBlock.Text = GbcaLoc.Format("Np4ErrorFmt", err ?? "error");
                return;
            }
            if (rooms.Count == 0)
            {
                _roomsStack.Children.Add(new TextBlock { Text = GbcaLoc.T("Np4RoomsEmpty"), FontSize = 11, Foreground = StormThemeBrushes.SecondaryText });
                return;
            }
            foreach (var r in rooms)
            {
                var btn = MakeButton(AuroraIconKind.WifiGlobe, $"{r.Code} | {r.GameTitle} ({r.Mode}) - {r.PlayerCount}P", false, () =>
                {
                    _roomCodeBox.Text = r.Code;
                    if (r.Mode == "local_over_internet") _modeCombo.SelectedIndex = 3;
                    else _modeCombo.SelectedIndex = 2;
                });
                _roomsStack.Children.Add(btn);
            }
        });
    }

    private async void DisconnectAsync()
    {
        bool wasHost = _relay.ActivePlayerSlot == 0 && !string.IsNullOrWhiteSpace(_relay.ActiveRoomCode);
        _relay.StopRelayLoop();
        if (wasHost) await _relay.CloseRoomAsync();
        nint ctx = GetNativeCtx();
        if (ctx != nint.Zero) NativeCoreBindings.NetplayStop(ctx);
        _localRelayConnected = false;
        _feedbackBlock.Text = GbcaLoc.T("Np4StatusIdle");
        RefreshStatusText();
    }

    private void RefreshStatusText()
    {
        nint ctx = GetNativeCtx();
        bool hasNative = NativeCoreBindings.NetplayGetStatus(ctx, out var st) && st.Active;
        bool active = hasNative || _localRelayConnected;
        if (!active)
        {
            _statusBlock.Text = GbcaLoc.T("Np4StatusIdle");
            _statusBlock.Foreground = StormThemeBrushes.PrimaryText;
            return;
        }
        int slot = (hasNative ? st.PlayerSlot : _relay.ActivePlayerSlot) + 1;
        int players = hasNative ? st.PlayerCount : _relayPlayers;
        int ping = hasNative && st.PingMs > 0 ? st.PingMs : _relayPing;
        string codePart = !string.IsNullOrWhiteSpace(_relay.ActiveRoomCode) ? $" [{_relay.ActiveRoomCode}]" : string.Empty;
        string pktPart = hasNative ? $" | " + GbcaLoc.Format("Np4PacketsFmt", st.TxPackets, st.RxPackets) : string.Empty;
        _statusBlock.Text = GbcaLoc.Format("Np4StatusActiveFmt", slot, players, ping) + codePart + pktPart;
        _statusBlock.Foreground = StormThemeBrushes.Accent;
    }

    private static Grid MakeFieldRow(string labelText, Control input)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
        var lbl = new TextBlock { Text = labelText, FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, VerticalAlignment = VerticalAlignment.Center };
        g.Children.Add(lbl);
        g.Children.Add(input);
        Grid.SetColumn(input, 1);
        return g;
    }

    private static void SetRowLabel(Grid g, string text)
    {
        if (g.Children.Count > 0 && g.Children[0] is TextBlock tb) tb.Text = text;
    }

    private static AuroraVolumetricButton MakeButton(AuroraIconKind icon, string text, bool isHero, Action onClick)
    {
        var btn = new AuroraVolumetricButton
        {
            IsHero = isHero,
            Height = 32,
            Padding = new Thickness(12, 2),
            Margin = new Thickness(0, 0, 8, 6),
        };
        var sp = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        sp.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        sp.Children.Add(new TextBlock
        {
            Text = text,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = isHero ? Brushes.White : StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center,
        });
        btn.Content = sp;
        btn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onClick();
        };
        return btn;
    }
}
