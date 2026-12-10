// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System;
using System.IO;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Media;
using Avalonia.Rendering.SceneGraph;
using Avalonia.Skia;
using Avalonia.Threading;
using SkiaSharp;

namespace StormN64.UI.Views.Emulation;

/// <summary>
/// Interactive animated Before/After split-slider live shader preview control (100% self-contained SkiaSharp).
/// Allows users to inspect filter/shader results dynamically BEFORE clicking Apply.
/// </summary>
public sealed class StormShaderPreviewControl : Control
{
    private const int SampleW = 128;
    private const int SampleH = 88;
    private readonly byte[] _pixels = new byte[SampleW * SampleH * 4];
    private DispatcherTimer? _timer;
    private float _phase;
    private float _splitFraction = 0.5f;
    private bool _dragging;

    public string PreviewModeKey { get; set; } = "crt";
    public string CustomShaderPath { get; set; } = string.Empty;
    public Color AccentColor { get; set; } = Color.Parse("#00E5FF");

    public StormShaderPreviewControl()
    {
        ClipToBounds = true;
        Cursor = new Cursor(StandardCursorType.SizeWestEast);
    }

    public void SetPreviewState(string modeKey, string? customShaderPath, Color accentColor)
    {
        PreviewModeKey = string.IsNullOrWhiteSpace(modeKey) ? ResolveModeFromPath(customShaderPath) : modeKey;
        CustomShaderPath = customShaderPath ?? string.Empty;
        AccentColor = accentColor;
        InvalidateVisual();
    }

    public static string ResolveModeFromPath(string? shaderPath, string? fallbackFilter = null)
    {
        string combined = ($"{shaderPath ?? string.Empty} {fallbackFilter ?? string.Empty}").ToLowerInvariant();
        if (string.IsNullOrWhiteSpace(combined.Trim())) return "nearest";
        if (combined.Contains("crt") || combined.Contains("scanline") || combined.Contains("lottes") || combined.Contains("geom") || combined.Contains("easymode"))
            return "crt";
        if (combined.Contains("rgb") || combined.Contains("subpixel"))
            return "rgb";
        if (combined.Contains("lcd") || combined.Contains("grid") || combined.Contains("dot"))
            return "lcd";
        if (combined.Contains("xbr") || combined.Contains("scale"))
            return "xbrz";
        if (combined.Contains("fsr") || combined.Contains("sharp") || combined.Contains("bilinear"))
            return "sharp";
        if (combined.Contains("ntsc") || combined.Contains("vhs") || combined.Contains("analog") || combined.Contains("bloom"))
            return "analog";
        if (combined.Contains("nearest") || combined.Contains("off"))
            return "nearest";
        return "custom";
    }

    protected override void OnAttachedToVisualTree(VisualTreeAttachmentEventArgs e)
    {
        base.OnAttachedToVisualTree(e);
        _timer ??= new DispatcherTimer(TimeSpan.FromMilliseconds(45), DispatcherPriority.Render, (_, _) =>
        {
            _phase += 0.14f;
            InvalidateVisual();
        });
        _timer.Start();
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _timer?.Stop();
        base.OnDetachedFromVisualTree(e);
    }

    protected override void OnPointerPressed(PointerPressedEventArgs e)
    {
        base.OnPointerPressed(e);
        _dragging = true;
        UpdateSplitFromPoint(e.GetPosition(this));
        e.Handled = true;
    }

    protected override void OnPointerMoved(PointerEventArgs e)
    {
        base.OnPointerMoved(e);
        if (_dragging)
        {
            UpdateSplitFromPoint(e.GetPosition(this));
            e.Handled = true;
        }
    }

    protected override void OnPointerReleased(PointerReleasedEventArgs e)
    {
        _dragging = false;
        base.OnPointerReleased(e);
    }

    private void UpdateSplitFromPoint(Point p)
    {
        if (Bounds.Width > 2)
        {
            _splitFraction = Math.Clamp((float)(p.X / Bounds.Width), 0.08f, 0.92f);
            InvalidateVisual();
        }
    }

    private void BuildAnimatedSample()
    {
        int scroll = (int)(_phase * 5f);
        for (int y = 0; y < SampleH; y++)
        {
            bool stripeZone = y >= 14 && y < 34;
            bool waveZone = y >= 38 && y < 68;
            for (int x = 0; x < SampleW; x++)
            {
                byte r = 8, g = 12, b = 22;
                bool border = x < 8 || x >= SampleW - 8 || y < 8 || y >= SampleH - 8;
                if (border)
                {
                    int band = ((y + scroll / 2) / 6) & 1;
                    r = band == 0 ? (byte)0x00 : (byte)0xD7;
                    g = band == 0 ? (byte)0xD7 : (byte)0xD7;
                    b = band == 0 ? (byte)0xD7 : (byte)0x00;
                }
                else if (stripeZone)
                {
                    int diag = (x + y + scroll) / 10;
                    switch (Math.Abs(diag) % 6)
                    {
                        case 0: r = 0xD7; g = 0x00; b = 0x00; break;
                        case 1: r = 0xD7; g = 0xD7; b = 0x00; break;
                        case 2: r = 0x00; g = 0xD7; b = 0x00; break;
                        case 3: r = 0x00; g = 0xD7; b = 0xD7; break;
                        case 4: r = 0xD7; g = 0x00; b = 0xD7; break;
                        default: r = 0xD7; g = 0xD7; b = 0xD7; break;
                    }
                }
                else if (waveZone)
                {
                    float fy = 53f + MathF.Sin((x + _phase * 6f) * 0.16f) * 9f;
                    int sx = (x + scroll) % 24;
                    bool diamond = Math.Abs(sx - 12) + Math.Abs(y - 53) <= 5;
                    if (diamond)
                    {
                        r = 0xFF; g = 0xFF; b = 0x00;
                    }
                    else if (Math.Abs(y - fy) < 1.8f)
                    {
                        r = 0x00; g = 0xFF; b = 0xFF;
                    }
                    else if (((x / 4 + y / 4) & 1) == 0)
                    {
                        r = 16; g = 24; b = 40;
                    }
                }
                else
                {
                    bool checker = ((x / 8 + y / 8) & 1) == 0;
                    r = checker ? (byte)22 : (byte)12;
                    g = checker ? (byte)32 : (byte)18;
                    b = checker ? (byte)54 : (byte)30;
                }

                int idx = (y * SampleW + x) * 4;
                _pixels[idx] = b;
                _pixels[idx + 1] = g;
                _pixels[idx + 2] = r;
                _pixels[idx + 3] = 255;
            }
        }
    }

    public override void Render(DrawingContext context)
    {
        var bounds = new Rect(0, 0, Bounds.Width, Bounds.Height);
        if (bounds.Width < 4 || bounds.Height < 4) return;
        BuildAnimatedSample();
        var accent = new SKColor(AccentColor.R, AccentColor.G, AccentColor.B, AccentColor.A);
        context.Custom(new PreviewDrawOp(bounds, (byte[])_pixels.Clone(), PreviewModeKey, _splitFraction, accent));
    }

    private sealed class PreviewDrawOp(
        Rect bounds,
        byte[] bgra,
        string modeKey,
        float splitFraction,
        SKColor accentColor) : ICustomDrawOperation
    {
        public Rect Bounds { get; } = bounds;
        public bool HitTest(Point p) => Bounds.Contains(p);
        public bool Equals(ICustomDrawOperation? other) => false;
        public void Dispose() { }

        public void Render(ImmediateDrawingContext context)
        {
            var leaseFeature = context.TryGetFeature<ISkiaSharpApiLeaseFeature>();
            if (leaseFeature == null) return;
            using var lease = leaseFeature.Lease();
            var canvas = lease.SkCanvas;
            var info = new SKImageInfo(SampleW, SampleH, SKColorType.Bgra8888, SKAlphaType.Premul);
            using var img = SKImage.FromPixelCopy(info, bgra, SampleW * 4);
            if (img == null) return;

            var dstRect = SKRect.Create(0, 0, (float)Bounds.Width, (float)Bounds.Height);
            float clampedSplit = Math.Clamp(splitFraction, 0.08f, 0.92f);
            float splitX = dstRect.Left + dstRect.Width * clampedSplit;
            var nearest = new SKSamplingOptions(SKFilterMode.Nearest);
            var linear = new SKSamplingOptions(SKFilterMode.Linear);

            // BEFORE side: raw nearest pixels
            canvas.Save();
            canvas.ClipRect(SKRect.Create(dstRect.Left, dstRect.Top, splitX - dstRect.Left, dstRect.Height));
            canvas.DrawImage(img, dstRect, nearest, null);
            canvas.Restore();

            // AFTER side: visual simulation matching selected filter/shader mode
            canvas.Save();
            canvas.ClipRect(SKRect.Create(splitX, dstRect.Top, dstRect.Right - splitX, dstRect.Height));
            bool smooth = modeKey is "sharp" or "bilinear" or "xbrz" or "crt" or "analog" or "custom";
            canvas.DrawImage(img, dstRect, smooth ? linear : nearest, null);

            if (modeKey == "crt")
            {
                using var scanPaint = new SKPaint { Color = new SKColor(0, 0, 0, 95), StrokeWidth = 1.5f };
                for (float y = dstRect.Top; y < dstRect.Bottom; y += 4f)
                    canvas.DrawLine(splitX, y, dstRect.Right, y, scanPaint);
                using var bloomPaint = new SKPaint { Color = new SKColor(120, 210, 255, 22) };
                canvas.DrawRect(SKRect.Create(splitX, dstRect.Top, dstRect.Right - splitX, dstRect.Height), bloomPaint);
            }
            else if (modeKey == "lcd")
            {
                using var gridPaint = new SKPaint { Color = new SKColor(0, 0, 0, 80), StrokeWidth = 1f };
                for (float y = dstRect.Top; y < dstRect.Bottom; y += 4f)
                    canvas.DrawLine(splitX, y, dstRect.Right, y, gridPaint);
                for (float x = splitX; x < dstRect.Right; x += 4f)
                    canvas.DrawLine(x, dstRect.Top, x, dstRect.Bottom, gridPaint);
            }
            else if (modeKey == "rgb")
            {
                var rgbColors = new[] { new SKColor(255, 0, 0, 34), new SKColor(0, 255, 0, 34), new SKColor(0, 120, 255, 34) };
                int col = 0;
                for (float x = splitX; x < dstRect.Right; x += 3f)
                {
                    using var p = new SKPaint { Color = rgbColors[col++ % 3] };
                    canvas.DrawRect(SKRect.Create(x, dstRect.Top, 1.5f, dstRect.Height), p);
                }
            }
            else if (modeKey == "analog")
            {
                using var warm = new SKPaint { Color = new SKColor(255, 170, 90, 28) };
                canvas.DrawRect(SKRect.Create(splitX, dstRect.Top, dstRect.Right - splitX, dstRect.Height), warm);
                using var scan = new SKPaint { Color = new SKColor(0, 0, 0, 60), StrokeWidth = 1.2f };
                for (float y = dstRect.Top; y < dstRect.Bottom; y += 5f)
                    canvas.DrawLine(splitX, y, dstRect.Right, y, scan);
            }
            else if (modeKey == "custom")
            {
                using var tint = new SKPaint { Color = new SKColor(accentColor.Red, accentColor.Green, accentColor.Blue, 26) };
                canvas.DrawRect(SKRect.Create(splitX, dstRect.Top, dstRect.Right - splitX, dstRect.Height), tint);
                using var scan = new SKPaint { Color = new SKColor(0, 0, 0, 50), StrokeWidth = 1f };
                for (float y = dstRect.Top; y < dstRect.Bottom; y += 4f)
                    canvas.DrawLine(splitX, y, dstRect.Right, y, scan);
            }
            else if (modeKey == "xbrz" || modeKey == "sharp")
            {
                using var crisp = new SKPaint { Color = new SKColor(255, 255, 255, 16) };
                canvas.DrawRect(SKRect.Create(splitX, dstRect.Top, dstRect.Right - splitX, dstRect.Height), crisp);
            }
            canvas.Restore();

            // Split divider line and center handle
            using var linePaint = new SKPaint { Color = accentColor, StrokeWidth = 2f, IsAntialias = true };
            canvas.DrawLine(splitX, dstRect.Top, splitX, dstRect.Bottom, linePaint);
            float cy = dstRect.MidY;
            using var fillPaint = new SKPaint { Color = accentColor, IsAntialias = true, Style = SKPaintStyle.Fill };
            canvas.DrawCircle(splitX, cy, 11f, fillPaint);
            using var glyphPaint = new SKPaint
            {
                Color = new SKColor(6, 10, 18),
                StrokeWidth = 2f,
                StrokeCap = SKStrokeCap.Round,
                IsAntialias = true,
                Style = SKPaintStyle.Stroke
            };
            canvas.DrawLine(splitX - 3f, cy - 4f, splitX - 6f, cy, glyphPaint);
            canvas.DrawLine(splitX - 3f, cy + 4f, splitX - 6f, cy, glyphPaint);
            canvas.DrawLine(splitX + 3f, cy - 4f, splitX + 6f, cy, glyphPaint);
            canvas.DrawLine(splitX + 3f, cy + 4f, splitX + 6f, cy, glyphPaint);
        }
    }
}
