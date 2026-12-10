// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Buffers.Binary;
using System.Collections.Concurrent;
using System.Diagnostics;
using System.Net.Http;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.Json;
using StormN64.Core.Native;

namespace StormN64.Core.Netplay;

public enum UnifiedMultiplayerMode
{
    Local = 0,
    Lan = 1,
    Internet = 2,
    LocalOverInternet = 3,
}

public readonly record struct SgwRoomInfo(
    string Code,
    string Emulator,
    string Platform,
    string Mode,
    string GameTitle,
    string HostName,
    int PlayerCount,
    string Status);

public readonly record struct SgwRoomSessionResult(
    string RoomCode,
    string PeerId,
    int PlayerSlot,
    string Mode,
    string GameTitle,
    string HostName,
    long LatestSeq);

public readonly record struct RelayPacketData(
    uint Frame,
    ushort Channel,
    byte PlayerSlot,
    byte Flags,
    byte[] Payload);

public sealed class StormInternetRelayClient : IDisposable
{
    public const string SgwNetplayApiUrl = "https://stormgamesworld.ru/api/emulator/netplay";
    public const int PacketHeaderBytes = 8;

    private readonly HttpClient _http;
    private readonly string _defaultEmulator;
    private readonly ConcurrentQueue<(string Channel, string PayloadBase64)> _outboundQueue = new();
    private CancellationTokenSource? _loopCts;
    private Task? _loopTask;

    public string ActiveRoomCode { get; private set; } = string.Empty;
    public string ActivePeerId { get; private set; } = $"peer-{Guid.NewGuid():N}"[..13];
    public int ActivePlayerSlot { get; private set; }
    public string ActiveMode { get; private set; } = "internet";
    public long LastSeq { get; private set; }
    public int LastPingMs { get; private set; }
    public int LastPlayerCount { get; private set; } = 1;

    public StormInternetRelayClient(string defaultEmulator = "N64", HttpClient? httpClient = null)
    {
        _defaultEmulator = defaultEmulator;
        _http = httpClient ?? new HttpClient { Timeout = TimeSpan.FromSeconds(8) };
    }

    public static string EncodePacketBase64(uint frame, ushort channel, byte playerSlot, byte flags, ReadOnlySpan<byte> payload)
    {
        byte[] buf = new byte[PacketHeaderBytes + payload.Length];
        BinaryPrimitives.WriteUInt32BigEndian(buf.AsSpan(0, 4), frame);
        BinaryPrimitives.WriteUInt16BigEndian(buf.AsSpan(4, 2), channel);
        buf[6] = playerSlot;
        buf[7] = flags;
        if (!payload.IsEmpty)
        {
            payload.CopyTo(buf.AsSpan(PacketHeaderBytes));
        }
        return Convert.ToBase64String(buf);
    }

    public static bool TryDecodePacketBase64(string base64, out RelayPacketData packet)
    {
        packet = default;
        if (string.IsNullOrWhiteSpace(base64)) return false;
        byte[] raw;
        try { raw = Convert.FromBase64String(base64.Trim()); }
        catch (FormatException) { return false; }
        if (raw.Length < PacketHeaderBytes) return false;

        uint frame = BinaryPrimitives.ReadUInt32BigEndian(raw.AsSpan(0, 4));
        ushort channel = BinaryPrimitives.ReadUInt16BigEndian(raw.AsSpan(4, 2));
        byte slot = raw[6];
        byte flags = raw[7];
        byte[] payload = raw.Length > PacketHeaderBytes ? raw[PacketHeaderBytes..] : [];
        packet = new RelayPacketData(frame, channel, slot, flags, payload);
        return true;
    }

    public unsafe StormNetplayRelaySendCallback CreateNativeSendCallback()
    {
        return (roomCodeUtf8, frame, channel, playerSlot, flags, payload, payloadLen, _) =>
        {
            byte[] data = payload != null && payloadLen > 0
                ? new ReadOnlySpan<byte>(payload, payloadLen).ToArray()
                : [];
            EnqueueOutboundPacket(frame, channel, playerSlot, flags, data);
            return 0;
        };
    }

    public void EnqueueOutboundPacket(uint frame, ushort channel, byte playerSlot, byte flags, ReadOnlySpan<byte> payload, string? channelName = null)
    {
        string ch = channelName ?? (ActiveMode == "local_over_internet" ? "link" : "input");
        string b64 = EncodePacketBase64(frame, channel, playerSlot, flags, payload);
        _outboundQueue.Enqueue((ch, b64));
    }

    private async Task<(bool Ok, string Body, string? Error)> PostJsonAsync(object payloadObj, CancellationToken ct)
    {
        try
        {
            string json = JsonSerializer.Serialize(payloadObj);
            using var content = new StringContent(json, Encoding.UTF8, "application/json");
            using var resp = await _http.PostAsync(SgwNetplayApiUrl, content, ct).ConfigureAwait(false);
            string body = await resp.Content.ReadAsStringAsync(ct).ConfigureAwait(false);
            if (!resp.IsSuccessStatusCode)
            {
                string err = TryReadError(body) ?? $"HTTP {(int)resp.StatusCode}";
                return (false, body, err);
            }
            return (true, body, null);
        }
        catch (Exception ex)
        {
            return (false, string.Empty, ex.Message);
        }
    }

    private static string? TryReadError(string json)
    {
        if (string.IsNullOrWhiteSpace(json)) return null;
        try
        {
            using var doc = JsonDocument.Parse(json);
            if (doc.RootElement.TryGetProperty("error", out var el) && el.ValueKind == JsonValueKind.String)
                return el.GetString();
        }
        catch { }
        return null;
    }

    public async Task<(bool Ok, SgwRoomSessionResult Session, string? Error)> CreateRoomAsync(
        string gameTitle,
        string hostName,
        bool localOverInternet,
        string? platform = null,
        string? customRoomCode = null,
        CancellationToken ct = default)
    {
        string mode = localOverInternet ? "local_over_internet" : "internet";
        string peerId = $"host-{Guid.NewGuid():N}"[..13];
        var req = new Dictionary<string, object?>
        {
            ["action"] = "CREATE_ROOM",
            ["emulator"] = _defaultEmulator,
            ["platform"] = string.IsNullOrWhiteSpace(platform) ? _defaultEmulator : platform,
            ["mode"] = mode,
            ["gameTitle"] = string.IsNullOrWhiteSpace(gameTitle) ? $"{_defaultEmulator} Session" : gameTitle,
            ["hostName"] = string.IsNullOrWhiteSpace(hostName) ? "Player 1" : hostName,
            ["peerId"] = peerId,
        };
        if (!string.IsNullOrWhiteSpace(customRoomCode))
        {
            req["roomCode"] = customRoomCode.Trim().ToUpperInvariant();
        }

        var (ok, body, err) = await PostJsonAsync(req, ct).ConfigureAwait(false);
        if (!ok) return (false, default, err);

        using var doc = JsonDocument.Parse(body);
        var root = doc.RootElement;
        if (!root.TryGetProperty("success", out var succ) || succ.ValueKind != JsonValueKind.True)
            return (false, default, TryReadError(body) ?? "CREATE_ROOM failed");

        string code = root.GetProperty("roomCode").GetString() ?? string.Empty;
        string pId = root.TryGetProperty("peerId", out var pEl) ? (pEl.GetString() ?? peerId) : peerId;
        int slot = root.TryGetProperty("playerSlot", out var sEl) ? sEl.GetInt32() : 0;

        ActiveRoomCode = code;
        ActivePeerId = pId;
        ActivePlayerSlot = slot;
        ActiveMode = mode;
        LastSeq = 0;
        LastPlayerCount = 1;

        return (true, new SgwRoomSessionResult(code, pId, slot, mode, gameTitle, hostName, 0), null);
    }

    public async Task<(bool Ok, List<SgwRoomInfo> Rooms, string? Error)> ListRoomsAsync(string? emulator = null, CancellationToken ct = default)
    {
        var req = new
        {
            action = "LIST_ROOMS",
            emulator = string.IsNullOrWhiteSpace(emulator) ? _defaultEmulator : emulator,
        };
        var (ok, body, err) = await PostJsonAsync(req, ct).ConfigureAwait(false);
        if (!ok) return (false, [], err);

        var list = new List<SgwRoomInfo>();
        using var doc = JsonDocument.Parse(body);
        if (doc.RootElement.TryGetProperty("rooms", out var arr) && arr.ValueKind == JsonValueKind.Array)
        {
            foreach (var item in arr.EnumerateArray())
            {
                string code = item.TryGetProperty("code", out var c) ? (c.GetString() ?? string.Empty) : string.Empty;
                if (string.IsNullOrEmpty(code)) continue;
                list.Add(new SgwRoomInfo(
                    code,
                    item.TryGetProperty("emulator", out var e) ? (e.GetString() ?? string.Empty) : string.Empty,
                    item.TryGetProperty("platform", out var pl) ? (pl.GetString() ?? string.Empty) : string.Empty,
                    item.TryGetProperty("mode", out var m) ? (m.GetString() ?? "internet") : "internet",
                    item.TryGetProperty("gameTitle", out var gt) ? (gt.GetString() ?? string.Empty) : string.Empty,
                    item.TryGetProperty("hostName", out var hn) ? (hn.GetString() ?? string.Empty) : string.Empty,
                    item.TryGetProperty("playerCount", out var pc) ? pc.GetInt32() : 1,
                    item.TryGetProperty("status", out var st) ? (st.GetString() ?? "waiting") : "waiting"));
            }
        }
        return (true, list, null);
    }

    public async Task<(bool Ok, SgwRoomSessionResult Session, string? Error)> JoinRoomAsync(string roomCode, string peerName = "Player 2", CancellationToken ct = default)
    {
        string peerId = $"guest-{Guid.NewGuid():N}"[..14];
        var req = new
        {
            action = "JOIN_ROOM",
            roomCode = roomCode.Trim().ToUpperInvariant(),
            peerId,
            peerName = string.IsNullOrWhiteSpace(peerName) ? "Player 2" : peerName,
        };
        var (ok, body, err) = await PostJsonAsync(req, ct).ConfigureAwait(false);
        if (!ok) return (false, default, err);

        using var doc = JsonDocument.Parse(body);
        var root = doc.RootElement;
        if (!root.TryGetProperty("success", out var succ) || succ.ValueKind != JsonValueKind.True)
            return (false, default, TryReadError(body) ?? "JOIN_ROOM failed");

        string code = root.GetProperty("roomCode").GetString() ?? roomCode.Trim().ToUpperInvariant();
        string pId = root.TryGetProperty("peerId", out var pEl) ? (pEl.GetString() ?? peerId) : peerId;
        int slot = root.TryGetProperty("playerSlot", out var sEl) ? sEl.GetInt32() : 1;
        string mode = root.TryGetProperty("mode", out var mEl) ? (mEl.GetString() ?? "internet") : "internet";
        string gameTitle = root.TryGetProperty("gameTitle", out var gtEl) ? (gtEl.GetString() ?? string.Empty) : string.Empty;
        string hostName = root.TryGetProperty("hostName", out var hnEl) ? (hnEl.GetString() ?? string.Empty) : string.Empty;
        long latestSeq = root.TryGetProperty("latestSeq", out var seqEl) ? seqEl.GetInt64() : 0L;

        ActiveRoomCode = code;
        ActivePeerId = pId;
        ActivePlayerSlot = slot;
        ActiveMode = mode;
        LastSeq = latestSeq;
        LastPlayerCount = Math.Max(2, slot + 1);

        return (true, new SgwRoomSessionResult(code, pId, slot, mode, gameTitle, hostName, latestSeq), null);
    }

    public async Task<bool> HeartbeatAsync(nint nativeCtx, CancellationToken ct = default)
    {
        if (string.IsNullOrWhiteSpace(ActiveRoomCode)) return false;
        var sw = Stopwatch.StartNew();
        var req = new { action = "HEARTBEAT", roomCode = ActiveRoomCode, peerId = ActivePeerId };
        var (ok, body, _) = await PostJsonAsync(req, ct).ConfigureAwait(false);
        if (!ok) return false;
        LastPingMs = Math.Max(1, (int)sw.ElapsedMilliseconds);
        using var doc = JsonDocument.Parse(body);
        if (doc.RootElement.TryGetProperty("playerCount", out var pc)) LastPlayerCount = pc.GetInt32();
        if (nativeCtx != nint.Zero)
        {
            NativeCoreBindings.NetplaySetRelayInfo(nativeCtx, LastPlayerCount, LastPingMs);
        }
        return true;
    }

    public async Task FlushOutboundAsync(CancellationToken ct = default)
    {
        if (string.IsNullOrWhiteSpace(ActiveRoomCode) || _outboundQueue.IsEmpty) return;
        var batch = new List<object>(16);
        while (batch.Count < 16 && _outboundQueue.TryDequeue(out var item))
        {
            batch.Add(new { channel = item.Channel, payload = item.PayloadBase64 });
        }
        if (batch.Count == 0) return;
        var req = new { action = "RELAY_PUSH", roomCode = ActiveRoomCode, peerId = ActivePeerId, packets = batch };
        await PostJsonAsync(req, ct).ConfigureAwait(false);
    }

    public async Task PullPacketsAsync(nint nativeCtx, CancellationToken ct = default)
    {
        if (string.IsNullOrWhiteSpace(ActiveRoomCode)) return;
        var sw = Stopwatch.StartNew();
        var req = new { action = "RELAY_PULL", roomCode = ActiveRoomCode, peerId = ActivePeerId, afterSeq = LastSeq };
        var (ok, body, _) = await PostJsonAsync(req, ct).ConfigureAwait(false);
        if (!ok) return;
        LastPingMs = Math.Max(1, (int)sw.ElapsedMilliseconds);

        using var doc = JsonDocument.Parse(body);
        var root = doc.RootElement;
        if (root.TryGetProperty("latestSeq", out var ls) && ls.GetInt64() > LastSeq) LastSeq = ls.GetInt64();
        if (root.TryGetProperty("playerCount", out var pc)) LastPlayerCount = pc.GetInt32();

        if (root.TryGetProperty("packets", out var arr) && arr.ValueKind == JsonValueKind.Array)
        {
            foreach (var pkt in arr.EnumerateArray())
            {
                long seq = pkt.TryGetProperty("seq", out var sq) ? sq.GetInt64() : 0L;
                if (seq > LastSeq) LastSeq = seq;
                string? b64 = pkt.TryGetProperty("payload", out var pl) ? pl.GetString() : null;
                if (!string.IsNullOrEmpty(b64) && TryDecodePacketBase64(b64, out var decoded) && nativeCtx != nint.Zero)
                {
                    NativeCoreBindings.NetplayPushRelayPacket(nativeCtx, decoded.Frame, decoded.Channel, decoded.PlayerSlot, decoded.Flags, decoded.Payload);
                }
            }
        }

        if (nativeCtx != nint.Zero)
        {
            NativeCoreBindings.NetplaySetRelayInfo(nativeCtx, LastPlayerCount, LastPingMs);
        }
    }

    public async Task CloseRoomAsync(CancellationToken ct = default)
    {
        if (string.IsNullOrWhiteSpace(ActiveRoomCode)) return;
        string code = ActiveRoomCode;
        ActiveRoomCode = string.Empty;
        while (_outboundQueue.TryDequeue(out _)) { }
        await PostJsonAsync(new { action = "CLOSE_ROOM", roomCode = code }, ct).ConfigureAwait(false);
    }

    public void StartRelayLoop(nint nativeCtx, Action<int, int>? onTelemetry = null)
    {
        StopRelayLoop();
        _loopCts = new CancellationTokenSource();
        var ct = _loopCts.Token;
        _loopTask = Task.Run(async () =>
        {
            int tick = 0;
            while (!ct.IsCancellationRequested && !string.IsNullOrWhiteSpace(ActiveRoomCode))
            {
                try
                {
                    await FlushOutboundAsync(ct).ConfigureAwait(false);
                    await PullPacketsAsync(nativeCtx, ct).ConfigureAwait(false);
                    if (tick % 40 == 0)
                    {
                        await HeartbeatAsync(nativeCtx, ct).ConfigureAwait(false);
                    }
                    onTelemetry?.Invoke(LastPlayerCount, LastPingMs);
                    tick++;
                    await Task.Delay(50, ct).ConfigureAwait(false);
                }
                catch (OperationCanceledException) { break; }
                catch { await Task.Delay(150, ct).ConfigureAwait(false); }
            }
        }, ct);
    }

    public void StopRelayLoop()
    {
        try { _loopCts?.Cancel(); } catch { }
        _loopCts?.Dispose();
        _loopCts = null;
        _loopTask = null;
        while (_outboundQueue.TryDequeue(out _)) { }
    }

    public void Dispose() => StopRelayLoop();
}
