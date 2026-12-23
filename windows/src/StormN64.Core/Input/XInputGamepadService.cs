// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Runtime.InteropServices;
using StormN64.Core.Native;

namespace StormN64.Core.Input;

public readonly record struct GamepadPollResult(
    uint ButtonMask,
    uint TurboMask,
    float LeftThumbX,
    float LeftThumbY,
    float RightThumbX,
    float RightThumbY,
    ushort RawButtons = 0,
    byte LeftTrigger = 0,
    byte RightTrigger = 0);

/// <summary>
/// NativeAOT-compatible XInput gamepad reader and force-feedback driver mapping Xbox / XInput
/// controller 0 to STORM N64 button masks and cartridge rumble motors.
/// </summary>
public sealed unsafe class XInputGamepadService
{
    public int DeadzonePercent { get; set; } = 15;

    private const ushort XINPUT_GAMEPAD_DPAD_UP = 0x0001;
    private const ushort XINPUT_GAMEPAD_DPAD_DOWN = 0x0002;
    private const ushort XINPUT_GAMEPAD_DPAD_LEFT = 0x0004;
    private const ushort XINPUT_GAMEPAD_DPAD_RIGHT = 0x0008;
    private const ushort XINPUT_GAMEPAD_START = 0x0010;
    private const ushort XINPUT_GAMEPAD_BACK = 0x0020;
    private const ushort XINPUT_GAMEPAD_LEFT_THUMB = 0x0040;
    private const ushort XINPUT_GAMEPAD_RIGHT_THUMB = 0x0080;
    private const ushort XINPUT_GAMEPAD_LEFT_SHOULDER = 0x0100;
    private const ushort XINPUT_GAMEPAD_RIGHT_SHOULDER = 0x0200;
    private const ushort XINPUT_GAMEPAD_A = 0x1000;
    private const ushort XINPUT_GAMEPAD_B = 0x2000;
    private const ushort XINPUT_GAMEPAD_X = 0x4000;
    private const ushort XINPUT_GAMEPAD_Y = 0x8000;

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_GAMEPAD
    {
        public ushort wButtons;
        public byte bLeftTrigger;
        public byte bRightTrigger;
        public short sThumbLX;
        public short sThumbLY;
        public short sThumbRX;
        public short sThumbRY;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_STATE
    {
        public uint dwPacketNumber;
        public XINPUT_GAMEPAD Gamepad;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_VIBRATION
    {
        public ushort wLeftMotorSpeed;
        public ushort wRightMotorSpeed;
    }

    private readonly delegate* unmanaged[Stdcall]<uint, XINPUT_STATE*, uint> _xInputGetState;
    private readonly delegate* unmanaged[Stdcall]<uint, XINPUT_VIBRATION*, uint> _xInputSetState;
    private readonly ushort[] _lastMotor = new ushort[4];
    private readonly bool[] _connected = new bool[4];

    public bool IsSupported => _xInputGetState != null;
    public bool IsConnected => _connected[0] || _connected[1] || _connected[2] || _connected[3];
    public bool IsPlayerConnected(uint playerIndex) => playerIndex < 4 && _connected[playerIndex];
    public StormPlatform CurrentPlatform { get; set; } = StormPlatform.None;

    public XInputGamepadService()
    {
        if (!OperatingSystem.IsWindows()) return;

        nint lib = nint.Zero;
        if (!NativeLibrary.TryLoad("xinput1_4.dll", out lib) &&
            !NativeLibrary.TryLoad("xinput9_1_0.dll", out lib) &&
            !NativeLibrary.TryLoad("xinput1_3.dll", out lib))
        {
            return;
        }

        if (NativeLibrary.TryGetExport(lib, "XInputGetState", out nint getProc))
        {
            _xInputGetState = (delegate* unmanaged[Stdcall]<uint, XINPUT_STATE*, uint>)getProc;
        }

        if (NativeLibrary.TryGetExport(lib, "XInputSetState", out nint setProc))
        {
            _xInputSetState = (delegate* unmanaged[Stdcall]<uint, XINPUT_VIBRATION*, uint>)setProc;
        }
    }

    /// <summary>
    /// Reads XInput player 0 full state including turbo buttons and both analog sticks.
    /// </summary>
    public GamepadPollResult PollFullState(bool xyAsTurbo, IReadOnlySet<string>? suppressedTokens = null) =>
        PollFullState(0u, xyAsTurbo, suppressedTokens);

    /// <summary>
    /// Reads XInput controller state for player index 0..3 including turbo buttons and both analog sticks.
    /// </summary>
    public GamepadPollResult PollFullState(uint playerIndex, bool xyAsTurbo, IReadOnlySet<string>? suppressedTokens = null)
    {
        if (playerIndex >= 4) return default;
        if (_xInputGetState == null)
        {
            _connected[playerIndex] = false;
            return default;
        }

        XINPUT_STATE state = default;
        if (_xInputGetState(playerIndex, &state) != 0)
        {
            _connected[playerIndex] = false;
            return default;
        }

        _connected[playerIndex] = true;
        float lx = Math.Clamp(state.Gamepad.sThumbLX / 32767f, -1f, 1f);
        float ly = Math.Clamp(state.Gamepad.sThumbLY / 32767f, -1f, 1f);
        float rx = Math.Clamp(state.Gamepad.sThumbRX / 32767f, -1f, 1f);
        float ry = Math.Clamp(state.Gamepad.sThumbRY / 32767f, -1f, 1f);

        bool Suppressed(string tok) => suppressedTokens != null && suppressedTokens.Contains(tok);

        ushort b = state.Gamepad.wButtons;
        uint mask = 0;
        uint turboMask = 0;

        // Nintendo layout: Xbox B -> A, Xbox A -> B; X/Y -> Turbo A/B (or alt A/B if xyAsTurbo == false)
        if ((b & XINPUT_GAMEPAD_B) != 0 && !Suppressed("B")) mask |= (uint)StormKeyMask.A;
        if ((b & XINPUT_GAMEPAD_A) != 0 && !Suppressed("A")) mask |= (uint)StormKeyMask.B;
        if ((b & XINPUT_GAMEPAD_X) != 0 && !Suppressed("X"))
        {
            if (xyAsTurbo) turboMask |= (uint)StormKeyMask.A;
            else mask |= (uint)StormKeyMask.A;
        }
        if ((b & XINPUT_GAMEPAD_Y) != 0 && !Suppressed("Y"))
        {
            if (xyAsTurbo) turboMask |= (uint)StormKeyMask.B;
            else mask |= (uint)StormKeyMask.B;
        }
        if ((b & XINPUT_GAMEPAD_BACK) != 0 && !Suppressed("BACK")) mask |= (uint)StormKeyMask.Z;

        if ((b & XINPUT_GAMEPAD_DPAD_RIGHT) != 0 && !Suppressed("DPAD_RIGHT")) mask |= (uint)StormKeyMask.Right;
        if ((b & XINPUT_GAMEPAD_DPAD_LEFT) != 0 && !Suppressed("DPAD_LEFT")) mask |= (uint)StormKeyMask.Left;
        if ((b & XINPUT_GAMEPAD_DPAD_UP) != 0 && !Suppressed("DPAD_UP")) mask |= (uint)StormKeyMask.Up;
        if ((b & XINPUT_GAMEPAD_DPAD_DOWN) != 0 && !Suppressed("DPAD_DOWN")) mask |= (uint)StormKeyMask.Down;

        if ((b & XINPUT_GAMEPAD_START) != 0 && !Suppressed("START")) mask |= (uint)StormKeyMask.Start;
        if ((b & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0 && !Suppressed("LB")) mask |= (uint)StormKeyMask.L;
        if ((b & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0 && !Suppressed("RB")) mask |= (uint)StormKeyMask.R;
        if (state.Gamepad.bLeftTrigger > 80 && !Suppressed("LT")) mask |= (uint)StormKeyMask.Z;
        if (CurrentPlatform == StormPlatform.N64DD && state.Gamepad.bRightTrigger > 80 && !Suppressed("RT")) mask |= (uint)StormKeyMask.DdFlip;
        if (CurrentPlatform == StormPlatform.Aleck64 && state.Gamepad.bRightTrigger > 80 && !Suppressed("RT")) mask |= (uint)StormKeyMask.AleckCoin;

        int dz = (int)Math.Round(32767.0 * Math.Clamp(DeadzonePercent, 0, 35) / 100.0);
        return new GamepadPollResult(
            mask,
            turboMask,
            Math.Abs(state.Gamepad.sThumbLX) > dz ? lx : 0f,
            Math.Abs(state.Gamepad.sThumbLY) > dz ? ly : 0f,
            Math.Abs(state.Gamepad.sThumbRX) > dz ? rx : 0f,
            Math.Abs(state.Gamepad.sThumbRY) > dz ? ry : 0f,
            b,
            state.Gamepad.bLeftTrigger,
            state.Gamepad.bRightTrigger);
    }
    public static readonly string[] AllHotkeyTokens =
    [
        "A", "B", "X", "Y", "LB", "RB", "LT", "RT", "L3", "R3", "BACK", "START",
        "DPAD_UP", "DPAD_DOWN", "DPAD_LEFT", "DPAD_RIGHT",
        "LS_LEFT", "LS_RIGHT", "LS_UP", "LS_DOWN",
        "RS_LEFT", "RS_RIGHT", "RS_UP", "RS_DOWN"
    ];

    public static bool IsTokenActive(string? token, GamepadPollResult gp, bool wasActive)
    {
        if (string.IsNullOrWhiteSpace(token)) return false;
        float stickActivate = 0.45f;
        float stickRelease = 0.30f;
        float stickThresh = wasActive ? stickRelease : stickActivate;
        byte trigThresh = wasActive ? (byte)76 : (byte)115;

        return token.Trim().ToUpperInvariant() switch
        {
            "A" => (gp.RawButtons & XINPUT_GAMEPAD_A) != 0,
            "B" => (gp.RawButtons & XINPUT_GAMEPAD_B) != 0,
            "X" => (gp.RawButtons & XINPUT_GAMEPAD_X) != 0,
            "Y" => (gp.RawButtons & XINPUT_GAMEPAD_Y) != 0,
            "LB" => (gp.RawButtons & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0,
            "RB" => (gp.RawButtons & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0,
            "L3" => (gp.RawButtons & XINPUT_GAMEPAD_LEFT_THUMB) != 0,
            "R3" => (gp.RawButtons & XINPUT_GAMEPAD_RIGHT_THUMB) != 0,
            "BACK" => (gp.RawButtons & XINPUT_GAMEPAD_BACK) != 0,
            "START" => (gp.RawButtons & XINPUT_GAMEPAD_START) != 0,
            "DPAD_UP" => (gp.RawButtons & XINPUT_GAMEPAD_DPAD_UP) != 0,
            "DPAD_DOWN" => (gp.RawButtons & XINPUT_GAMEPAD_DPAD_DOWN) != 0,
            "DPAD_LEFT" => (gp.RawButtons & XINPUT_GAMEPAD_DPAD_LEFT) != 0,
            "DPAD_RIGHT" => (gp.RawButtons & XINPUT_GAMEPAD_DPAD_RIGHT) != 0,
            "LT" => gp.LeftTrigger >= trigThresh,
            "RT" => gp.RightTrigger >= trigThresh,
            "LS_LEFT" => gp.LeftThumbX <= -stickThresh,
            "LS_RIGHT" => gp.LeftThumbX >= stickThresh,
            "LS_UP" => gp.LeftThumbY >= stickThresh,
            "LS_DOWN" => gp.LeftThumbY <= -stickThresh,
            "RS_LEFT" => gp.RightThumbX <= -stickThresh,
            "RS_RIGHT" => gp.RightThumbX >= stickThresh,
            "RS_UP" => gp.RightThumbY >= stickThresh,
            "RS_DOWN" => gp.RightThumbY <= -stickThresh,
            _ => false,
        };
    }

    public static bool TryDetectCapturedToken(GamepadPollResult gp, GamepadPollResult baseline, out string token)
    {
        ushort newBtns = (ushort)(gp.RawButtons & ~baseline.RawButtons);
        if ((newBtns & XINPUT_GAMEPAD_A) != 0) { token = "A"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_B) != 0) { token = "B"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_X) != 0) { token = "X"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_Y) != 0) { token = "Y"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0) { token = "LB"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0) { token = "RB"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_LEFT_THUMB) != 0) { token = "L3"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_RIGHT_THUMB) != 0) { token = "R3"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_BACK) != 0) { token = "BACK"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_START) != 0) { token = "START"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_DPAD_UP) != 0) { token = "DPAD_UP"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_DPAD_DOWN) != 0) { token = "DPAD_DOWN"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_DPAD_LEFT) != 0) { token = "DPAD_LEFT"; return true; }
        if ((newBtns & XINPUT_GAMEPAD_DPAD_RIGHT) != 0) { token = "DPAD_RIGHT"; return true; }

        if (gp.LeftTrigger >= 140 && baseline.LeftTrigger < 100) { token = "LT"; return true; }
        if (gp.RightTrigger >= 140 && baseline.RightTrigger < 100) { token = "RT"; return true; }

        if (gp.RightThumbX <= -0.55f && baseline.RightThumbX > -0.35f) { token = "RS_LEFT"; return true; }
        if (gp.RightThumbX >= 0.55f && baseline.RightThumbX < 0.35f) { token = "RS_RIGHT"; return true; }
        if (gp.RightThumbY >= 0.55f && baseline.RightThumbY < 0.35f) { token = "RS_UP"; return true; }
        if (gp.RightThumbY <= -0.55f && baseline.RightThumbY > -0.35f) { token = "RS_DOWN"; return true; }

        if (gp.LeftThumbX <= -0.55f && baseline.LeftThumbX > -0.35f) { token = "LS_LEFT"; return true; }
        if (gp.LeftThumbX >= 0.55f && baseline.LeftThumbX < 0.35f) { token = "LS_RIGHT"; return true; }
        if (gp.LeftThumbY >= 0.55f && baseline.LeftThumbY < 0.35f) { token = "LS_UP"; return true; }
        if (gp.LeftThumbY <= -0.55f && baseline.LeftThumbY > -0.35f) { token = "LS_DOWN"; return true; }

        token = string.Empty;
        return false;
    }

    public static string FormatTokenDisplay(string? token) => string.IsNullOrWhiteSpace(token)
        ? "-"
        : token.Trim().ToUpperInvariant() switch
        {
            "RS_LEFT" => "RS <-",
            "RS_RIGHT" => "RS ->",
            "RS_UP" => "RS ^",
            "RS_DOWN" => "RS v",
            "LS_LEFT" => "LS <-",
            "LS_RIGHT" => "LS ->",
            "LS_UP" => "LS ^",
            "LS_DOWN" => "LS v",
            "DPAD_LEFT" => "DPAD <-",
            "DPAD_RIGHT" => "DPAD ->",
            "DPAD_UP" => "DPAD ^",
            "DPAD_DOWN" => "DPAD v",
            _ => token.Trim().ToUpperInvariant(),
        };


    /// <summary>
    /// Reads XInput player 0 state and returns active-high STORM_KEY_* button bits.
    /// </summary>
    public uint PollButtonMask(out float thumbX, out float thumbY)
    {
        var full = PollFullState(xyAsTurbo: false);
        thumbX = full.LeftThumbX;
        thumbY = full.LeftThumbY;
        return full.ButtonMask;
    }

    public void SetRumble(float intensity0To1, uint playerIndex = 0)
    {
        if (_xInputSetState == null || playerIndex >= 4) return;
        ushort motor = (ushort)Math.Clamp((int)(Math.Clamp(intensity0To1, 0f, 1f) * 65535f), 0, 65535);
        if (motor == _lastMotor[playerIndex]) return;
        _lastMotor[playerIndex] = motor;

        var vib = new XINPUT_VIBRATION
        {
            wLeftMotorSpeed = motor,
            wRightMotorSpeed = (ushort)(motor * 3 / 4)
        };
        _xInputSetState(playerIndex, &vib);
    }

    public void StopRumble()
    {
        for (uint i = 0; i < 4; i++) SetRumble(0f, i);
    }
}
