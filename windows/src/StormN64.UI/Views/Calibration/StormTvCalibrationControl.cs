// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System;
using System.IO;
using System.Linq;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform;
using Avalonia.Rendering.SceneGraph;
using Avalonia.Skia;
using Avalonia.Threading;
using SkiaSharp;
using Storm.AuroraFluid.Kit.Controls;
using StormN64.Core.Localization;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Calibration;

public enum TvCalibrationMode
{
    Off,
    WhiteSnow,
    Ueit,
    Tit0249,
    Smpte,
    Pm5544,
    Ebu,
    Fubk,
    IndianHead,
}

public static class TvCalibrationModeExtensions
{
    public static readonly TvCalibrationMode[] SelectableModes =
    [
        TvCalibrationMode.WhiteSnow,
        TvCalibrationMode.Ueit,
        TvCalibrationMode.Tit0249,
        TvCalibrationMode.Smpte,
        TvCalibrationMode.Pm5544,
        TvCalibrationMode.Ebu,
        TvCalibrationMode.Fubk,
        TvCalibrationMode.IndianHead,
    ];

    public static string ToId(this TvCalibrationMode mode) => mode switch
    {
        TvCalibrationMode.WhiteSnow => "white_snow",
        TvCalibrationMode.Ueit => "ueit",
        TvCalibrationMode.Tit0249 => "tit_0249",
        TvCalibrationMode.Smpte => "smpte",
        TvCalibrationMode.Pm5544 => "pm5544",
        TvCalibrationMode.Ebu => "ebu",
        TvCalibrationMode.Fubk => "fubk",
        TvCalibrationMode.IndianHead => "indian_head",
        _ => "off",
    };

    public static TvCalibrationMode FromId(string? id) => (id ?? string.Empty).Trim().ToLowerInvariant() switch
    {
        "white_snow" => TvCalibrationMode.WhiteSnow,
        "ueit" => TvCalibrationMode.Ueit,
        "tit_0249" => TvCalibrationMode.Tit0249,
        "smpte" => TvCalibrationMode.Smpte,
        "pm5544" => TvCalibrationMode.Pm5544,
        "ebu" => TvCalibrationMode.Ebu,
        "fubk" => TvCalibrationMode.Fubk,
        "indian_head" => TvCalibrationMode.IndianHead,
        _ => TvCalibrationMode.Off,
    };

    public static TvCalibrationMode NextPattern(TvCalibrationMode current)
    {
        int idx = Array.IndexOf(SelectableModes, current);
        return idx < 0 ? SelectableModes[0] : SelectableModes[(idx + 1) % SelectableModes.Length];
    }

    public static TvCalibrationMode PrevPattern(TvCalibrationMode current)
    {
        int idx = Array.IndexOf(SelectableModes, current);
        return idx < 0 ? SelectableModes[^1] : SelectableModes[(idx - 1 + SelectableModes.Length) % SelectableModes.Length];
    }

    public static string LocalizedLabel(TvCalibrationMode mode) => mode switch
    {
        TvCalibrationMode.Off => N64Loc.T("TvModeOff"),
        TvCalibrationMode.WhiteSnow => N64Loc.T("TvModeWhiteSnow"),
        TvCalibrationMode.Ueit => N64Loc.T("TvModeUeit"),
        TvCalibrationMode.Tit0249 => N64Loc.T("TvModeTit0249"),
        TvCalibrationMode.Smpte => N64Loc.T("TvModeSmpte"),
        TvCalibrationMode.Pm5544 => N64Loc.T("TvModePm5544"),
        TvCalibrationMode.Ebu => N64Loc.T("TvModeEbu"),
        TvCalibrationMode.Fubk => N64Loc.T("TvModeFubk"),
        TvCalibrationMode.IndianHead => N64Loc.T("TvModeIndianHead"),
        _ => N64Loc.T("TvModeOff"),
    };
}

internal sealed class TvCalibrationCardRenderer
{
    private const int NoiseW = 320;
    private const int NoiseH = 180;
    private readonly byte[] _noiseBgra = new byte[NoiseW * NoiseH * 4];
    private uint _rng = 0x5A17C391u;
    private SKImage? _indianHead;
    private bool _indianHeadLoaded;

    private static readonly SKColor[] Smpte75 =
    [
        new(191, 191, 191), new(191, 191, 0), new(0, 191, 191), new(0, 191, 0),
        new(191, 0, 191), new(191, 0, 0), new(0, 0, 191),
    ];

    private static readonly SKColor[] UeitPastel =
    [
        new(191, 191, 191), new(191, 191, 96), new(96, 191, 191), new(96, 191, 96),
        new(191, 96, 191), new(191, 96, 96), new(96, 96, 191), new(96, 96, 96),
    ];

    private static readonly SKColor[] UeitFull =
    [
        new(191, 191, 191), new(192, 192, 0), new(0, 192, 192), new(0, 192, 0),
        new(192, 0, 192), new(192, 0, 0), new(0, 0, 192), new(0, 0, 0),
    ];

    private static readonly SKColor[] Pm5544Bars =
    [
        new(191, 191, 0), new(0, 191, 191), new(0, 191, 0),
        new(191, 0, 191), new(191, 0, 0), new(0, 0, 191),
    ];

    private static readonly SKColor[] EbuBars =
    [
        new(255, 255, 255), new(192, 192, 0), new(0, 192, 192), new(0, 192, 0),
        new(192, 0, 192), new(192, 0, 0), new(0, 0, 192), new(0, 0, 0),
    ];

    public void AdvanceSnow()
    {
        uint x = _rng == 0 ? 0x6D2B79F5u : _rng;
        int idx = 0;
        for (int y = 0; y < NoiseH; y++)
        {
            float scan = (y & 1) == 0 ? 0.91f : 1.04f;
            for (int px = 0; px < NoiseW; px++)
            {
                x ^= x << 13;
                x ^= x >> 17;
                x ^= x << 5;
                int a = (int)(x & 0xFF);
                int b = (int)((x >> 8) & 0xFF);
                float luma = 18f + ((a + b) >> 1) * 0.88f * scan;
                byte r = (byte)Math.Clamp((int)(luma * 1.019f), 0, 255);
                byte g = (byte)Math.Clamp((int)(luma * 1.005f), 0, 255);
                byte bl = (byte)Math.Clamp((int)(luma * 0.983f), 0, 255);
                _noiseBgra[idx++] = bl;
                _noiseBgra[idx++] = g;
                _noiseBgra[idx++] = r;
                _noiseBgra[idx++] = 255;
            }
        }
        _rng = x;
    }

    public byte[] SnapshotSnow() => (byte[])_noiseBgra.Clone();

    private SKImage? GetIndianHeadImage()
    {
        if (_indianHeadLoaded) return _indianHead;
        _indianHeadLoaded = true;
        try
        {
            var uri = new Uri("avares://StormN64.UI/Assets/Calibration/tv_card_indian_head.png");
            using Stream s = AssetLoader.Open(uri);
            using var ms = new MemoryStream();
            s.CopyTo(ms);
            _indianHead = SKImage.FromEncodedData(ms.ToArray());
        }
        catch
        {
            _indianHead = null;
        }
        return _indianHead;
    }

    public void Draw(SKCanvas canvas, TvCalibrationMode mode, float w, float h, float alpha, byte[]? snowBytes)
    {
        if (w <= 1f || h <= 1f || mode == TvCalibrationMode.Off) return;
        float clampedAlpha = Math.Clamp(alpha, 0.05f, 1.0f);
        byte layerAlpha = (byte)MathF.Round(clampedAlpha * 255f);

        int save = layerAlpha < 255
            ? canvas.SaveLayer(new SKRect(0, 0, w, h), new SKPaint { Color = new SKColor(255, 255, 255, layerAlpha) })
            : canvas.Save();
        try
        {
            switch (mode)
            {
                case TvCalibrationMode.WhiteSnow:
                    DrawWhiteSnow(canvas, w, h, snowBytes ?? _noiseBgra);
                    break;
                case TvCalibrationMode.Ueit:
                    DrawIn4x3(canvas, w, h, new SKColor(64, 64, 64), (fx, fy, fw, fh) => DrawUeit(canvas, fx, fy, fw, fh));
                    break;
                case TvCalibrationMode.Tit0249:
                    DrawIn4x3(canvas, w, h, new SKColor(42, 42, 42), (fx, fy, fw, fh) => DrawTit0249(canvas, fx, fy, fw, fh));
                    break;
                case TvCalibrationMode.Smpte:
                    DrawSmpte(canvas, w, h);
                    break;
                case TvCalibrationMode.Pm5544:
                    DrawIn4x3(canvas, w, h, new SKColor(64, 64, 64), (fx, fy, fw, fh) => DrawPm5544(canvas, fx, fy, fw, fh));
                    break;
                case TvCalibrationMode.Ebu:
                    DrawBars(canvas, 0, 0, w, h, EbuBars);
                    break;
                case TvCalibrationMode.Fubk:
                    DrawIn4x3(canvas, w, h, new SKColor(62, 62, 62), (fx, fy, fw, fh) => DrawFubk(canvas, fx, fy, fw, fh));
                    break;
                case TvCalibrationMode.IndianHead:
                    DrawIn4x3(canvas, w, h, new SKColor(18, 18, 18), (fx, fy, fw, fh) => DrawIndianHead(canvas, fx, fy, fw, fh));
                    break;
            }
        }
        finally
        {
            canvas.RestoreToCount(save);
        }
    }

    private static void DrawIn4x3(SKCanvas canvas, float w, float h, SKColor letterbox, Action<float, float, float, float> draw)
    {
        using var bg = new SKPaint { Color = letterbox, Style = SKPaintStyle.Fill };
        canvas.DrawRect(0, 0, w, h, bg);
        const float target = 4f / 3f;
        float fw, fh;
        if (w / h > target)
        {
            fh = h;
            fw = fh * target;
        }
        else
        {
            fw = w;
            fh = fw / target;
        }
        float fx = (w - fw) * 0.5f;
        float fy = (h - fh) * 0.5f;
        canvas.Save();
        canvas.ClipRect(new SKRect(fx, fy, fx + fw, fy + fh));
        draw(fx, fy, fw, fh);
        canvas.Restore();
    }

    private static void DrawWhiteSnow(SKCanvas canvas, float w, float h, byte[] bgra)
    {
        var info = new SKImageInfo(NoiseW, NoiseH, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var img = SKImage.FromPixelCopy(info, bgra, NoiseW * 4);
        if (img != null)
        {
            canvas.DrawImage(img, new SKRect(0, 0, w, h), new SKSamplingOptions(SKFilterMode.Linear));
        }
        using var scan = new SKPaint { Color = new SKColor(0, 0, 0, 38), Style = SKPaintStyle.Fill };
        float step = MathF.Max(3f, h / 140f);
        for (float y = 0; y < h; y += step)
        {
            canvas.DrawRect(0, y, w, step * 0.38f, scan);
        }
    }

    private static void DrawBars(SKCanvas canvas, float left, float top, float width, float height, SKColor[] colors)
    {
        float bw = width / colors.Length;
        using var p = new SKPaint { Style = SKPaintStyle.Fill };
        for (int i = 0; i < colors.Length; i++)
        {
            p.Color = colors[i];
            canvas.DrawRect(left + i * bw, top, bw + 0.5f, height, p);
        }
    }

    private static void DrawGraySteps(SKCanvas canvas, float left, float top, float width, float height, int steps)
    {
        float sw = width / steps;
        using var p = new SKPaint { Style = SKPaintStyle.Fill };
        for (int i = 0; i < steps; i++)
        {
            byte v = (byte)Math.Clamp((int)MathF.Round(255f * i / Math.Max(1, steps - 1)), 0, 255);
            p.Color = new SKColor(v, v, v);
            canvas.DrawRect(left + i * sw, top, sw + 0.5f, height, p);
        }
    }

    private static void DrawGrill(SKCanvas canvas, float left, float top, float width, float height, int pairs, SKColor c1, SKColor c2)
    {
        int total = Math.Max(2, pairs * 2);
        float sw = width / total;
        using var p = new SKPaint { Style = SKPaintStyle.Fill };
        for (int i = 0; i < total; i++)
        {
            p.Color = (i & 1) == 0 ? c1 : c2;
            canvas.DrawRect(left + i * sw, top, sw + 0.4f, height, p);
        }
    }

    private static void DrawBullseye(SKCanvas canvas, float cx, float cy, float maxR, SKColor light, SKColor dark, int rings)
    {
        using var p = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Fill };
        for (int i = rings; i >= 1; i--)
        {
            p.Color = (i & 1) == 0 ? light : dark;
            canvas.DrawCircle(cx, cy, maxR * (i / (float)rings), p);
        }
    }

    private static void DrawCenteredLabel(SKCanvas canvas, string text, float cx, float cy, float size, SKColor color)
    {
        using var font = new SKFont(SKTypeface.FromFamilyName(null, SKFontStyle.Bold), size);
        using var p = new SKPaint { IsAntialias = true, Color = color };
        var fm = font.Metrics;
        float y = cy - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(text, cx, y, SKTextAlign.Center, font, p);
    }

    private static void DrawUeit(SKCanvas canvas, float fx, float fy, float fw, float fh)
    {
        using var fill = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Fill };
        using var stroke = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Stroke, Color = new SKColor(198, 198, 198), StrokeWidth = MathF.Max(1.1f, fw * 0.0024f) };
        fill.Color = new SKColor(112, 112, 112);
        canvas.DrawRect(fx, fy, fw, fh, fill);

        float bx = fw * 0.03f, by = fh * 0.032f;
        float iw = fw - 2f * bx, ih = fh - 2f * by;
        float cw = iw / 16f, ch = ih / 12f;
        for (int c = 0; c <= 16; c++) canvas.DrawLine(fx + bx + c * cw, fy + by, fx + bx + c * cw, fy + by + ih, stroke);
        for (int r = 0; r <= 12; r++) canvas.DrawLine(fx + bx, fy + by + r * ch, fx + bx + iw, fy + by + r * ch, stroke);

        float cx = fx + fw * 0.5f, cy = fy + fh * 0.5f, mainR = fh * 0.415f;
        fill.Color = new SKColor(180, 180, 180);
        canvas.DrawCircle(cx, cy, mainR, fill);

        DrawBars(canvas, fx + bx, fy + fh * 0.242f, iw, fh * 0.098f, UeitPastel);
        fill.Color = SKColors.Black;
        canvas.DrawRect(fx + bx, fy + fh * 0.340f, iw, fh * 0.058f, fill);
        DrawGraySteps(canvas, fx + fw * 0.148f, fy + fh * 0.340f, fw * 0.704f, fh * 0.058f, 9);

        using (var grad = new SKPaint { Shader = SKShader.CreateLinearGradient(new SKPoint(fx + fw * 0.18f, 0), new SKPoint(fx + fw * 0.82f, 0), [new SKColor(0, 232, 0), new SKColor(255, 0, 255)], SKShaderTileMode.Clamp) })
        {
            canvas.DrawRect(fx + fw * 0.18f, fy + fh * 0.552f, fw * 0.64f, fh * 0.053f, grad);
        }
        int[] segs = [12, 18, 26, 36, 26, 18, 12, 10];
        float sw = iw / segs.Length;
        for (int i = 0; i < segs.Length; i++)
        {
            DrawGrill(canvas, fx + bx + i * sw, fy + fh * 0.605f, sw, fh * 0.055f, segs[i], new SKColor(188, 188, 188), new SKColor(48, 48, 48));
        }
        DrawBars(canvas, fx + bx, fy + fh * 0.660f, iw, fh * 0.100f, UeitFull);

        fill.Color = new SKColor(180, 180, 180);
        float cr = fh * 0.102f;
        foreach (var (ox, oy) in new[] { (0.15f, 0.14f), (0.85f, 0.14f), (0.15f, 0.86f), (0.85f, 0.86f) })
        {
            canvas.DrawCircle(fx + fw * ox, fy + fh * oy, cr, fill);
        }
    }

    private static void DrawTit0249(SKCanvas canvas, float fx, float fy, float fw, float fh)
    {
        var white = new SKColor(248, 248, 248);
        var gray = new SKColor(112, 112, 112);
        var black = new SKColor(10, 10, 10);
        using var fill = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Fill, Color = white };
        using var stroke = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Stroke, Color = black, StrokeWidth = MathF.Max(1.6f, fw * 0.0052f) };

        canvas.DrawRect(fx, fy, fw, fh, fill);
        float colW = fw / 8f, rowH = fh / 6f;
        fill.Color = gray;
        canvas.DrawRect(fx, fy, fw, rowH, fill);
        canvas.DrawRect(fx, fy + fh - rowH, fw, rowH, fill);
        canvas.DrawRect(fx, fy + rowH, colW, fh - 2f * rowH, fill);
        canvas.DrawRect(fx + fw - colW, fy + rowH, colW, fh - 2f * rowH, fill);
        fill.Color = white;
        canvas.DrawRect(fx + colW, fy + rowH, fw - 2f * colW, fh - 2f * rowH, fill);

        for (int r = 0; r <= 6; r++) canvas.DrawLine(fx, fy + r * rowH, fx + fw, fy + r * rowH, stroke);
        for (int c = 0; c <= 8; c++)
        {
            float x = fx + c * colW;
            if (c is 0 or 8) canvas.DrawLine(x, fy, x, fy + fh, stroke);
            else if (c is 1 or 7) canvas.DrawLine(x, fy + rowH, x, fy + fh - rowH, stroke);
            else { canvas.DrawLine(x, fy, x, fy + rowH, stroke); canvas.DrawLine(x, fy + fh - rowH, x, fy + fh, stroke); }
        }

        float cx = fx + fw * 0.5f, cy = fy + fh * 0.5f, mainR = fh * 0.345f;
        fill.Color = white;
        canvas.DrawCircle(cx, cy, mainR, fill);
        stroke.StrokeWidth = MathF.Max(2.2f, fh * 0.0085f);
        canvas.DrawCircle(cx, cy, mainR, stroke);

        float cr = fh * 0.118f;
        foreach (var (ox, oy) in new[] { (0.140f, 0.152f), (0.860f, 0.152f), (0.140f, 0.848f), (0.860f, 0.848f) })
        {
            fill.Color = white;
            canvas.DrawCircle(fx + fw * ox, fy + fh * oy, cr, fill);
            canvas.DrawCircle(fx + fw * ox, fy + fh * oy, cr, stroke);
        }

        for (int i = 0; i < 6; i++)
        {
            float baseX = fx + (i + 1.5f) * colW;
            float tx = i == 0 ? baseX + colW * 0.24f : (i == 5 ? baseX - colW * 0.24f : baseX);
            DrawCenteredLabel(canvas, (i + 2).ToString(), tx, fy + rowH * 0.34f, fh * 0.052f, black);
            DrawCenteredLabel(canvas, (i + 2).ToString(), tx, fy + fh - rowH * 0.28f, fh * 0.052f, black);
        }
        string[] sides = ["\u0411", "\u0412", "\u0413", "\u0414"];
        for (int i = 0; i < 4; i++)
        {
            float ty = fy + (i + 1.5f) * rowH;
            DrawCenteredLabel(canvas, sides[i], fx + colW * 0.28f, ty, fh * 0.052f, black);
            DrawCenteredLabel(canvas, sides[i], fx + fw - colW * 0.28f, ty, fh * 0.052f, black);
        }
        DrawBullseye(canvas, cx, cy, fh * 0.030f, white, black, 4);
        DrawGraySteps(canvas, cx - fw * 0.105f, cy - fh * 0.258f, fw * 0.23f, fh * 0.055f, 6);
        DrawGraySteps(canvas, cx - fw * 0.105f, cy + fh * 0.215f, fw * 0.23f, fh * 0.055f, 6);
        DrawCenteredLabel(canvas, "\u0422\u0430\u0431\u043B\u0438\u0446\u0430", cx - fw * 0.095f, cy - fh * 0.125f, fh * 0.036f, black);
        DrawCenteredLabel(canvas, "0249 \u0431\u0438\u0441", cx - fw * 0.088f, cy - fh * 0.074f, fh * 0.032f, black);
    }

    private static void DrawSmpte(SKCanvas canvas, float w, float h)
    {
        float topH = h * 0.67f, midH = h * 0.75f;
        DrawBars(canvas, 0, 0, w, topH, Smpte75);
        DrawBars(canvas, 0, topH, w, midH - topH,
        [
            new(0, 0, 191), new(16, 16, 16), new(191, 0, 191), new(16, 16, 16),
            new(0, 191, 191), new(16, 16, 16), new(191, 191, 191),
        ]);
        float u = w / 28f, x = 0;
        using var p = new SKPaint { Style = SKPaintStyle.Fill };
        void RectBar(float width, SKColor c) { p.Color = c; canvas.DrawRect(x, midH, width, h - midH, p); x += width; }
        RectBar(u * 5f, new(0, 33, 76));
        RectBar(u * 5f, SKColors.White);
        RectBar(u * 5f, new(50, 0, 106));
        RectBar(u * 5f, new(16, 16, 16));
        RectBar(u * (4f / 3f), new(6, 6, 6));
        RectBar(u * (4f / 3f), new(16, 16, 16));
        RectBar(u * (4f / 3f), new(28, 28, 28));
        RectBar(w - x, new(16, 16, 16));
    }

    private static void DrawPm5544(SKCanvas canvas, float fx, float fy, float fw, float fh)
    {
        var white = SKColors.White;
        var black = SKColors.Black;
        using var fill = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Fill, Color = new SKColor(128, 128, 128) };
        using var stroke = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Stroke, Color = white, StrokeWidth = MathF.Max(1.2f, fw * 0.0038f) };
        canvas.DrawRect(fx, fy, fw, fh, fill);
        float cell = fw * (28f / 500f), cx = fx + fw * 0.5f, cy = fy + fh * 0.5f;
        for (float gx = cx; gx >= fx; gx -= cell) canvas.DrawLine(gx, fy, gx, fy + fh, stroke);
        for (float gx = cx + cell; gx <= fx + fw; gx += cell) canvas.DrawLine(gx, fy, gx, fy + fh, stroke);
        for (float gy = cy; gy >= fy; gy -= cell) canvas.DrawLine(fx, gy, fx + fw, gy, stroke);
        for (float gy = cy + cell; gy <= fy + fh; gy += cell) canvas.DrawLine(fx, gy, fx + fw, gy, stroke);

        float r = 6f * cell;
        using var clip = new SKPath();
        clip.AddCircle(cx, cy, r);
        canvas.Save();
        canvas.ClipPath(clip);
        fill.Color = white;
        canvas.DrawRect(cx - r, cy - r, r * 2f, r * 2f, fill);
        fill.Color = black;
        canvas.DrawRect(cx - 2f * cell, cy - 5.5f * cell, 4f * cell, 1.1f * cell, fill);
        DrawBars(canvas, cx - r, cy - 2.5f * cell, r * 2f, 2f * cell, Pm5544Bars);
        fill.Color = black;
        canvas.DrawRect(cx - r, cy - 0.5f * cell, r * 2f, cell, fill);
        canvas.DrawLine(cx - r, cy, cx + r, cy, stroke);
        canvas.DrawLine(cx, cy - 1.5f * cell, cx, cy + 1.5f * cell, stroke);
        DrawGrill(canvas, cx - 5f * cell, cy + 0.5f * cell, 10f * cell, 2f * cell, 18, white, black);
        DrawGraySteps(canvas, cx - 5f * cell, cy + 2.5f * cell, 10f * cell, cell, 6);
        fill.Color = new SKColor(192, 192, 0);
        canvas.DrawRect(cx - r, cy + 4.5f * cell, r * 2f, r - 4.5f * cell, fill);
        fill.Color = new SKColor(191, 0, 0);
        canvas.DrawRect(cx - 0.5f * cell, cy + 4.5f * cell, cell, r - 4.5f * cell, fill);
        canvas.Restore();
    }

    private static void DrawFubk(SKCanvas canvas, float fx, float fy, float fw, float fh)
    {
        var white = SKColors.White;
        var black = SKColors.Black;
        using var fill = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Fill, Color = new SKColor(62, 62, 62) };
        using var stroke = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Stroke, Color = white, StrokeWidth = MathF.Max(1.1f, fw * 0.0032f) };
        canvas.DrawRect(fx, fy, fw, fh, fill);
        float cell = fw * (26f / 500f), cx = fx + fw * 0.5f, cy = fy + fh * 0.5f;
        for (float gx = cx; gx >= fx; gx -= cell) canvas.DrawLine(gx, fy, gx, fy + fh, stroke);
        for (float gx = cx + cell; gx <= fx + fw; gx += cell) canvas.DrawLine(gx, fy, gx, fy + fh, stroke);
        for (float gy = cy; gy >= fy; gy -= cell) canvas.DrawLine(fx, gy, fx + fw, gy, stroke);
        for (float gy = cy + cell; gy <= fy + fh; gy += cell) canvas.DrawLine(fx, gy, fx + fw, gy, stroke);

        float rL = cx - 6f * cell, rT = cy - 5f * cell, rW = 12f * cell;
        DrawBars(canvas, rL, rT, rW, 3f * cell, UeitFull);
        DrawGraySteps(canvas, rL, rT + 3f * cell, rW, 2f * cell, 5);
        fill.Color = white;
        canvas.DrawRect(rL, rT + 5f * cell, rW, 3f * cell, fill);
        fill.Color = black;
        canvas.DrawRect(cx - 3.6f * cell, rT + 5f * cell, 3.5f * cell, cell, fill);
        canvas.DrawRect(cx + 0.1f * cell, rT + 5f * cell, 3.5f * cell, cell, fill);
        canvas.DrawLine(cx, rT + 3f * cell, cx, rT + 7f * cell, stroke);
        using (var rGrad = new SKPaint { Shader = SKShader.CreateLinearGradient(new SKPoint(rL, 0), new SKPoint(cx + 2f * cell, 0), [new SKColor(254, 13, 94), black], SKShaderTileMode.Clamp) })
            canvas.DrawRect(rL, rT + 8f * cell, 8f * cell, cell, rGrad);
        using (var bGrad = new SKPaint { Shader = SKShader.CreateLinearGradient(new SKPoint(rL, 0), new SKPoint(cx + 2f * cell, 0), [new SKColor(95, 64, 255), black], SKShaderTileMode.Clamp) })
            canvas.DrawRect(rL, rT + 9f * cell, 8f * cell, cell, bGrad);
        canvas.DrawCircle(cx, cy, 6.72f * cell, stroke);
    }

    private void DrawIndianHead(SKCanvas canvas, float fx, float fy, float fw, float fh)
    {
        var img = GetIndianHeadImage();
        if (img != null)
        {
            canvas.DrawImage(img, new SKRect(fx, fy, fx + fw, fy + fh), new SKSamplingOptions(SKFilterMode.Linear));
            return;
        }
        using var fill = new SKPaint { IsAntialias = true, Style = SKPaintStyle.Fill, Color = new SKColor(42, 42, 42) };
        canvas.DrawRect(fx, fy, fw, fh, fill);
        DrawBullseye(canvas, fx + fw * 0.5f, fy + fh * 0.5f, fh * 0.42f, new SKColor(220, 218, 206), new SKColor(22, 22, 22), 4);
        DrawCenteredLabel(canvas, "PLEASE STAND BY", fx + fw * 0.5f, fy + fh * 0.5f, fh * 0.065f, new SKColor(220, 218, 206));
    }
}

public sealed class StormTvCalibrationBackgroundControl : Control
{
    private readonly TvCalibrationCardRenderer _renderer = new();
    private DispatcherTimer? _snowTimer;

    public TvCalibrationMode Mode { get; set; } = TvCalibrationMode.Off;
    public bool EnabledLayer { get; set; }
    public bool IsDarkTheme { get; set; } = true;
    public float OpacityOverride { get; set; } = -1f;

    public StormTvCalibrationBackgroundControl()
    {
        IsHitTestVisible = false;
        ClipToBounds = true;
        _renderer.AdvanceSnow();
    }

    public void UpdateState(TvCalibrationMode mode, bool enabled, bool isDarkTheme)
    {
        Mode = mode;
        EnabledLayer = enabled && mode != TvCalibrationMode.Off;
        IsDarkTheme = isDarkTheme;
        IsVisible = EnabledLayer;
        SyncTimer();
        InvalidateVisual();
    }

    protected override void OnAttachedToVisualTree(VisualTreeAttachmentEventArgs e)
    {
        base.OnAttachedToVisualTree(e);
        SyncTimer();
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _snowTimer?.Stop();
        base.OnDetachedFromVisualTree(e);
    }

    private void SyncTimer()
    {
        if (EnabledLayer && Mode == TvCalibrationMode.WhiteSnow)
        {
            _snowTimer ??= new DispatcherTimer(TimeSpan.FromMilliseconds(42), DispatcherPriority.Render, (_, _) =>
            {
                _renderer.AdvanceSnow();
                InvalidateVisual();
            });
            if (!_snowTimer.IsEnabled) _snowTimer.Start();
        }
        else
        {
            _snowTimer?.Stop();
        }
    }

    public override void Render(DrawingContext context)
    {
        if (!EnabledLayer || Mode == TvCalibrationMode.Off) return;
        var bounds = new Rect(0, 0, Bounds.Width, Bounds.Height);
        if (bounds.Width <= 1 || bounds.Height <= 1) return;
        float alpha = OpacityOverride >= 0f ? Math.Clamp(OpacityOverride, 0.05f, 0.90f) : (IsDarkTheme ? 0.52f : 0.38f);
        byte[]? snow = Mode == TvCalibrationMode.WhiteSnow ? _renderer.SnapshotSnow() : null;
        context.Custom(new DrawOp(bounds, _renderer, Mode, alpha, IsDarkTheme, showScrim: true, snow));
    }

    internal sealed class DrawOp(
        Rect bounds,
        TvCalibrationCardRenderer renderer,
        TvCalibrationMode mode,
        float alpha,
        bool isDark,
        bool showScrim,
        byte[]? snow) : ICustomDrawOperation
    {
        public Rect Bounds { get; } = bounds;
        public bool HitTest(Point p) => false;
        public bool Equals(ICustomDrawOperation? other) => false;
        public void Dispose() { }

        public void Render(ImmediateDrawingContext context)
        {
            var leaseFeature = context.TryGetFeature<ISkiaSharpApiLeaseFeature>();
            if (leaseFeature == null) return;
            using var lease = leaseFeature.Lease();
            var canvas = lease.SkCanvas;
            float w = (float)Bounds.Width, h = (float)Bounds.Height;
            renderer.Draw(canvas, mode, w, h, alpha, snow);
            if (showScrim)
            {
                using var scrim = new SKPaint
                {
                    Style = SKPaintStyle.Fill,
                    Color = isDark ? new SKColor(10, 12, 18, 56) : new SKColor(246, 247, 250, 77),
                };
                canvas.DrawRect(0, 0, w, h, scrim);
            }
        }
    }
}

public sealed class StormTvCalibrationFullscreenModal : Grid
{
    private readonly TvCalibrationCardRenderer _renderer = new();
    private readonly DispatcherTimer _snowTimer;
    private readonly PatternCanvas _canvas;
    private readonly Border _topHud;
    private readonly Border _bottomHud;
    private readonly TextBlock _titleText;
    private readonly AuroraNeonCheckBox _bgToggle;
    private readonly WrapPanel _chipRow;

    private TvCalibrationMode _currentMode;
    private bool _hudVisible = true;

    public event Action? CloseRequested;

    public StormTvCalibrationFullscreenModal()
    {
        var s = StormN64UiState.Instance.Settings;
        var initial = TvCalibrationModeExtensions.FromId(s.TvCalibrationMode);
        _currentMode = initial == TvCalibrationMode.Off ? TvCalibrationMode.WhiteSnow : initial;
        Focusable = true;
        Background = Brushes.Black;
        _renderer.AdvanceSnow();

        _canvas = new PatternCanvas(_renderer, () => _currentMode);
        _canvas.PointerPressed += (_, _) => ToggleHud();
        Children.Add(_canvas);

        _snowTimer = new DispatcherTimer(TimeSpan.FromMilliseconds(42), DispatcherPriority.Render, (_, _) =>
        {
            if (_currentMode == TvCalibrationMode.WhiteSnow)
            {
                _renderer.AdvanceSnow();
                _canvas.InvalidateVisual();
            }
        });

        _titleText = new TextBlock
        {
            FontSize = 15,
            FontWeight = FontWeight.Bold,
            Foreground = Brushes.White,
        };
        var hintText = new TextBlock
        {
            Text = N64Loc.T("TvCalHudHint"),
            FontSize = 11,
            Foreground = new SolidColorBrush(Color.Parse("#B8C4D9")),
        };
        var closeBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0) };
        closeBtn.Content = new TextBlock { Text = N64Loc.T("ActionClose"), Foreground = Brushes.White, FontWeight = FontWeight.SemiBold, VerticalAlignment = VerticalAlignment.Center };
        closeBtn.Click += (_, _) => CloseRequested?.Invoke();

        _topHud = new Border
        {
            Margin = new Thickness(16),
            Padding = new Thickness(16, 10),
            CornerRadius = new CornerRadius(14),
            Background = new SolidColorBrush(Color.FromArgb(208, 17, 22, 34)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(110, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Child = new StackPanel
            {
                Orientation = Orientation.Horizontal,
                Spacing = 14,
                VerticalAlignment = VerticalAlignment.Center,
                Children =
                {
                    new StackPanel { Spacing = 2, Children = { _titleText, hintText } },
                    closeBtn,
                },
            },
        };
        Children.Add(_topHud);

        _chipRow = new WrapPanel { Orientation = Orientation.Horizontal };
        _bgToggle = new AuroraNeonCheckBox
        {
            Label = N64Loc.T("TvCalBgToggle"),
            IsChecked = s.TvCalibrationAsBackground,
        };
        _bgToggle.IsCheckedChanged += (_, checkedVal) =>
        {
            var cfg = StormN64UiState.Instance.Settings;
            cfg.TvCalibrationAsBackground = checkedVal;
            if (checkedVal)
            {
                cfg.TvCalibrationMode = _currentMode.ToId();
            }
            StormN64UiState.Instance.SaveSettings();
            StormN64UiState.Instance.NotifyTvCalibrationChanged();
        };

        _bottomHud = new Border
        {
            Padding = new Thickness(16, 12),
            CornerRadius = new CornerRadius(18, 18, 0, 0),
            Background = new SolidColorBrush(Color.FromArgb(218, 17, 22, 34)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(90, 56, 189, 248)),
            BorderThickness = new Thickness(1, 1, 1, 0),
            HorizontalAlignment = HorizontalAlignment.Stretch,
            VerticalAlignment = VerticalAlignment.Bottom,
            Child = new StackPanel
            {
                Spacing = 10,
                Children =
                {
                    new ScrollViewer
                    {
                        MaxHeight = 96,
                        HorizontalScrollBarVisibility = Avalonia.Controls.Primitives.ScrollBarVisibility.Disabled,
                        VerticalScrollBarVisibility = Avalonia.Controls.Primitives.ScrollBarVisibility.Auto,
                        Content = _chipRow,
                    },
                    _bgToggle,
                },
            },
        };
        Children.Add(_bottomHud);

        KeyDown += OnKey;
        RebuildChipsAndTitle();
        SyncSnowTimer();
    }

    protected override void OnAttachedToVisualTree(VisualTreeAttachmentEventArgs e)
    {
        base.OnAttachedToVisualTree(e);
        Focus();
        SyncSnowTimer();
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _snowTimer.Stop();
        base.OnDetachedFromVisualTree(e);
    }

    private void SyncSnowTimer()
    {
        if (_currentMode == TvCalibrationMode.WhiteSnow) _snowTimer.Start();
        else _snowTimer.Stop();
    }

    private void ToggleHud()
    {
        _hudVisible = !_hudVisible;
        _topHud.IsVisible = _hudVisible;
        _bottomHud.IsVisible = _hudVisible;
    }

    private void SelectMode(TvCalibrationMode mode)
    {
        _currentMode = mode;
        var cfg = StormN64UiState.Instance.Settings;
        cfg.TvCalibrationMode = mode.ToId();
        StormN64UiState.Instance.SaveSettings();
        StormN64UiState.Instance.NotifyTvCalibrationChanged();
        RebuildChipsAndTitle();
        SyncSnowTimer();
        _canvas.InvalidateVisual();
    }

    private void RebuildChipsAndTitle()
    {
        _titleText.Text = $"{N64Loc.T("TvCalTitle")} - {TvCalibrationModeExtensions.LocalizedLabel(_currentMode)}";
        _chipRow.Children.Clear();
        foreach (var mode in TvCalibrationModeExtensions.SelectableModes)
        {
            bool selected = mode == _currentMode;
            var btn = new Button
            {
                Padding = new Thickness(12, 7),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.Parse(selected ? "#00B4D8" : "#232B3D")),
                BorderBrush = new SolidColorBrush(Color.Parse(selected ? "#FFFFFF" : "#3A4660")),
                BorderThickness = new Thickness(1),
                Content = new TextBlock
                {
                    Text = TvCalibrationModeExtensions.LocalizedLabel(mode),
                    Foreground = Brushes.White,
                    FontSize = 12,
                    FontWeight = selected ? FontWeight.Bold : FontWeight.Medium,
                },
            };
            btn.Click += (_, _) => SelectMode(mode);
            _chipRow.Children.Add(btn);
        }
    }

    private void OnKey(object? sender, KeyEventArgs e)
    {
        switch (e.Key)
        {
            case Key.Left:
                SelectMode(TvCalibrationModeExtensions.PrevPattern(_currentMode));
                e.Handled = true;
                break;
            case Key.Right:
                SelectMode(TvCalibrationModeExtensions.NextPattern(_currentMode));
                e.Handled = true;
                break;
            case Key.Enter:
            case Key.Space:
                ToggleHud();
                e.Handled = true;
                break;
            case Key.Escape:
                CloseRequested?.Invoke();
                e.Handled = true;
                break;
        }
    }

    private sealed class PatternCanvas(TvCalibrationCardRenderer renderer, Func<TvCalibrationMode> getMode) : Control
    {
        public override void Render(DrawingContext context)
        {
            var bounds = new Rect(0, 0, Bounds.Width, Bounds.Height);
            if (bounds.Width <= 1 || bounds.Height <= 1) return;
            var mode = getMode();
            byte[]? snow = mode == TvCalibrationMode.WhiteSnow ? renderer.SnapshotSnow() : null;
            context.Custom(new StormTvCalibrationBackgroundControl.DrawOp(bounds, renderer, mode, 1.0f, true, showScrim: false, snow));
        }
    }
}
