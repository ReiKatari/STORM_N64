// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Services;
using StormN64.Core.Localization;

namespace StormN64.UI.Views.Emulation;

/// <summary>
/// Unified Rule 27 gesture controller & circular speed radial wheel for Windows HUD hotkeys:
/// - Single short tap (&lt; 260ms): Toggle ON / OFF
/// - Hold (&gt;= 260ms): Momentary active while held, OFF on release (does NOT open radial wheel)
/// - Fast Double-Tap (2nd down &lt;= 280ms after 1st short tap up): Restores pre-tap state &amp; opens Speed Radial Wheel
/// </summary>
public sealed class SpeedHotkeyGestureStateMachine
{
    public const long HoldThresholdMs = 260;
    public const long DoubleTapWindowMs = 280;

    private bool _isDown;
    private bool _holdActivated;
    private bool _isDoubleTapGesture;
    private bool _preDownActive;
    private bool _preFirstTapActive;
    private long _lastShortTapUpMs = -1;

    public bool IsHoldActive => _holdActivated;

    public enum ActionKind { None, SetActive, DoubleTapOpenRadial }

    public readonly record struct GestureOutcome(ActionKind Kind, bool Active, bool FromHold);

    public GestureOutcome OnDown(long nowMs, bool isCurrentlyActive)
    {
        if (_lastShortTapUpMs >= 0 && (nowMs - _lastShortTapUpMs) is >= 0 and <= DoubleTapWindowMs)
        {
            _isDown = true;
            _holdActivated = false;
            _isDoubleTapGesture = true;
            _lastShortTapUpMs = -1;
            return new GestureOutcome(ActionKind.DoubleTapOpenRadial, _preFirstTapActive, false);
        }

        _isDown = true;
        _holdActivated = false;
        _isDoubleTapGesture = false;
        _preDownActive = isCurrentlyActive;
        return new GestureOutcome(ActionKind.None, false, false);
    }

    public GestureOutcome OnHoldThresholdReached()
    {
        if (!_isDown || _holdActivated || _isDoubleTapGesture)
            return new GestureOutcome(ActionKind.None, false, false);

        _holdActivated = true;
        _lastShortTapUpMs = -1;
        return new GestureOutcome(ActionKind.SetActive, true, true);
    }

    public GestureOutcome OnUp(long nowMs)
    {
        if (!_isDown) return new GestureOutcome(ActionKind.None, false, false);
        _isDown = false;

        if (_isDoubleTapGesture)
        {
            _isDoubleTapGesture = false;
            _holdActivated = false;
            _lastShortTapUpMs = -1;
            return new GestureOutcome(ActionKind.None, false, false);
        }

        if (_holdActivated)
        {
            _holdActivated = false;
            _lastShortTapUpMs = -1;
            return new GestureOutcome(ActionKind.SetActive, false, true);
        }

        _preFirstTapActive = _preDownActive;
        _lastShortTapUpMs = nowMs;
        return new GestureOutcome(ActionKind.SetActive, !_preDownActive, false);
    }

    public GestureOutcome OnCancel()
    {
        bool wasHold = _holdActivated;
        _isDown = false;
        _holdActivated = false;
        _isDoubleTapGesture = false;
        _lastShortTapUpMs = -1;
        return wasHold
            ? new GestureOutcome(ActionKind.SetActive, false, true)
            : new GestureOutcome(ActionKind.None, false, false);
    }
}

public static class SpeedHotkeyGestureBinder
{
    public static void Attach(
        Control target,
        Func<bool> isActiveProvider,
        Action<bool, bool> setActive,
        Action openRadialWheel)
    {
        var machine = new SpeedHotkeyGestureStateMachine();
        DispatcherTimer? holdTimer = null;

        void StopTimer()
        {
            if (holdTimer != null)
            {
                holdTimer.Stop();
                holdTimer = null;
            }
        }

        target.PointerPressed += (_, e) =>
        {
            if (!target.IsEnabled) return;
            var pt = e.GetCurrentPoint(target);
            if (!pt.Properties.IsLeftButtonPressed) return;

            e.Handled = true;
            AuroraTactileFeedbackService.Instance.PlayClick();
            StopTimer();
            long now = Environment.TickCount64;
            var outcome = machine.OnDown(now, isActiveProvider());
            if (outcome.Kind == SpeedHotkeyGestureStateMachine.ActionKind.DoubleTapOpenRadial)
            {
                setActive(outcome.Active, false);
                openRadialWheel();
                return;
            }

            holdTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(SpeedHotkeyGestureStateMachine.HoldThresholdMs) };
            holdTimer.Tick += (_, _) =>
            {
                StopTimer();
                var holdOutcome = machine.OnHoldThresholdReached();
                if (holdOutcome.Kind == SpeedHotkeyGestureStateMachine.ActionKind.SetActive)
                {
                    setActive(holdOutcome.Active, true);
                }
            };
            holdTimer.Start();
        };

        target.PointerReleased += (_, e) =>
        {
            e.Handled = true;
            StopTimer();
            var outcome = machine.OnUp(Environment.TickCount64);
            if (outcome.Kind == SpeedHotkeyGestureStateMachine.ActionKind.SetActive)
            {
                setActive(outcome.Active, outcome.FromHold);
            }
        };

        target.PointerCaptureLost += (_, _) =>
        {
            StopTimer();
            var outcome = machine.OnCancel();
            if (outcome.Kind == SpeedHotkeyGestureStateMachine.ActionKind.SetActive)
            {
                setActive(outcome.Active, outcome.FromHold);
            }
        };
    }
}

public sealed class SpeedRadialWheelOverlay : Grid
{
    public sealed record SpeedChoice(float Multiplier, string Label, bool IsUnlimited = false);

    public static readonly SpeedChoice[] FastForwardChoices =
    [
        new(1.5f, "1.5x"),
        new(2.0f, "2x"),
        new(3.0f, "3x"),
        new(4.0f, "4x"),
        new(6.0f, "6x"),
        new(8.0f, "8x"),
    ];

    public static readonly SpeedChoice[] RewindChoices =
    [
        new(0.5f, "0.5x"),
        new(1.0f, "1x"),
        new(1.5f, "1.5x"),
        new(2.0f, "2x"),
        new(3.0f, "3x"),
        new(4.0f, "4x"),
    ];

    private readonly Canvas _wheelCanvas;
    private Action<float>? _onSelectSpeed;

    public SpeedRadialWheelOverlay()
    {
        IsVisible = false;
        Background = new SolidColorBrush(Color.FromArgb(145, 4, 7, 14));
        _wheelCanvas = new Canvas
        {
            Width = 250,
            Height = 250,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        Children.Add(_wheelCanvas);
        PointerPressed += (_, e) =>
        {
            if (e.Source == this)
            {
                IsVisible = false;
                e.Handled = true;
            }
        };
    }

    public void ShowWheel(bool isRewind, float currentMultiplier, Action<float> onSelectSpeed)
    {
        _onSelectSpeed = onSelectSpeed;
        _wheelCanvas.Children.Clear();

        Color accent = isRewind ? Color.Parse("#38BDF8") : Color.Parse("#F59E0B");
        var choices = isRewind ? RewindChoices : FastForwardChoices;
        string title = isRewind ? N64Loc.T("HudRewindSpeedTitle") : N64Loc.T("HudFfSpeedTitle");
        string curText = $"{currentMultiplier:0.#}x";

        const double cx = 125;
        const double cy = 125;
        const double ringR = 88;
        const double hubR = 36;
        const double chipR = 24;

        var ringBg = new Border
        {
            Width = 236,
            Height = 236,
            CornerRadius = new CornerRadius(118),
            Background = new SolidColorBrush(Color.FromArgb(238, 11, 16, 30)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(95, accent.R, accent.G, accent.B)),
            BorderThickness = new Thickness(1.5)
        };
        Canvas.SetLeft(ringBg, cx - 118);
        Canvas.SetTop(ringBg, cy - 118);
        _wheelCanvas.Children.Add(ringBg);

        var hub = new Border
        {
            Width = hubR * 2,
            Height = hubR * 2,
            CornerRadius = new CornerRadius(hubR),
            Background = new SolidColorBrush(Color.FromArgb(245, 17, 24, 39)),
            BorderBrush = new SolidColorBrush(accent),
            BorderThickness = new Thickness(1.5),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = new StackPanel
            {
                VerticalAlignment = VerticalAlignment.Center,
                HorizontalAlignment = HorizontalAlignment.Center,
                Spacing = 1,
                Children =
                {
                    new TextBlock { Text = curText, FontSize = 12, FontWeight = FontWeight.ExtraBold, Foreground = new SolidColorBrush(accent), HorizontalAlignment = HorizontalAlignment.Center },
                    new TextBlock { Text = title, FontSize = 8, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(Color.Parse("#94A3B8")), HorizontalAlignment = HorizontalAlignment.Center },
                }
            }
        };
        hub.PointerPressed += (_, e) => { IsVisible = false; e.Handled = true; };
        Canvas.SetLeft(hub, cx - hubR);
        Canvas.SetTop(hub, cy - hubR);
        _wheelCanvas.Children.Add(hub);

        for (int i = 0; i < choices.Length; i++)
        {
            var opt = choices[i];
            double rad = (-90.0 + i * (360.0 / choices.Length)) * Math.PI / 180.0;
            double x = cx + Math.Cos(rad) * ringR - chipR;
            double y = cy + Math.Sin(rad) * ringR - chipR;
            bool selected = Math.Abs(currentMultiplier - opt.Multiplier) < 0.08f;

            var chip = new Border
            {
                Width = chipR * 2,
                Height = chipR * 2,
                CornerRadius = new CornerRadius(chipR),
                Background = new SolidColorBrush(selected ? Color.FromArgb(75, accent.R, accent.G, accent.B) : Color.FromArgb(235, 21, 29, 46)),
                BorderBrush = new SolidColorBrush(selected ? accent : Color.FromArgb(120, accent.R, accent.G, accent.B)),
                BorderThickness = new Thickness(selected ? 2 : 1.2),
                Cursor = new Cursor(StandardCursorType.Hand),
                Child = new TextBlock
                {
                    Text = opt.Label,
                    FontSize = 11.5,
                    FontWeight = FontWeight.ExtraBold,
                    Foreground = selected ? new SolidColorBrush(accent) : Brushes.White,
                    HorizontalAlignment = HorizontalAlignment.Center,
                    VerticalAlignment = VerticalAlignment.Center
                }
            };
            float chosenMult = opt.Multiplier;
            chip.PointerPressed += (_, e) =>
            {
                e.Handled = true;
                AuroraTactileFeedbackService.Instance.PlayClick();
                IsVisible = false;
                _onSelectSpeed?.Invoke(chosenMult);
            };
            Canvas.SetLeft(chip, x);
            Canvas.SetTop(chip, y);
            _wheelCanvas.Children.Add(chip);
        }

        IsVisible = true;
    }
}
