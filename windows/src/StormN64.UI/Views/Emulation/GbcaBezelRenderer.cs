// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Collections.Concurrent;
using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormN64.Core.Configuration;
using StormN64.Core.Native;
using StormN64.Core.Paths;

namespace StormN64.UI.Views.Emulation;

/// <summary>
/// Per-system multi-variant auto-adapting bezel renderer (Landscape side-art pillars / Portrait header + lower deck)
/// with custom RetroArch/Bezel Project PNG import support.
/// </summary>
public static class GbcaBezelRenderer
{
    private static readonly ConcurrentDictionary<string, SKBitmap?> s_studioBezelCache = new();

    private static string StyleKeyFor(SystemBezelTheme theme) => theme switch
    {
        SystemBezelTheme.HardwareArt => "hardware_art",
        SystemBezelTheme.ClassicCartridge => "classic_cartridge",
        SystemBezelTheme.SuperBorder => "super_border",
        SystemBezelTheme.CyberArcade => "cyber_arcade",
        SystemBezelTheme.MuseumDark => "museum_dark",
        SystemBezelTheme.RetroMagazine => "retro_magazine",
        _ => "",
    };

    private static SKBitmap? LoadStudioWebp(SystemBezelTheme theme, bool isPortrait)
    {
        string key = StyleKeyFor(theme);
        if (string.IsNullOrEmpty(key)) return null;
        string suffix = isPortrait ? "_portrait.webp" : ".webp";
        string ck = key + suffix;
        return s_studioBezelCache.GetOrAdd(ck, _ =>
        {
            string baseDir = AppContext.BaseDirectory;
            string p1 = Path.Combine(baseDir, "assets", "bezels", key + suffix);
            string p2 = Path.Combine(baseDir, "assets", "bezels", key + ".webp");
            string? path = File.Exists(p1) ? p1 : (File.Exists(p2) ? p2 : null);
            if (path == null) return null;
            try { return SKBitmap.Decode(path); } catch { return null; }
        });
    }

    private readonly record struct BezelPaletteSpec(
        string ChipCode,
        SKColor Primary,
        SKColor Secondary,
        SKColor Accent,
        SKColor ShellTint,
        SKColor StripeA,
        SKColor StripeB);

    private static BezelPaletteSpec GetSpec(StormPlatform platform) => platform switch
    {
        StormPlatform.N64DD => new("NINTENDO 64DD", SKColor.Parse("#D97706"), SKColor.Parse("#241509"), SKColor.Parse("#FACC15"), SKColor.Parse("#1F2329"), SKColor.Parse("#D97706"), SKColor.Parse("#F59E0B")),
        StormPlatform.Ique => new("IQUE PLAYER", SKColor.Parse("#059669"), SKColor.Parse("#09221A"), SKColor.Parse("#34D399"), SKColor.Parse("#1E293B"), SKColor.Parse("#10B981"), SKColor.Parse("#38BDF8")),
        StormPlatform.Aleck64 => new("SETA ALECK 64", SKColor.Parse("#7C3AED"), SKColor.Parse("#190D2E"), SKColor.Parse("#F43F5E"), SKColor.Parse("#3B0764"), SKColor.Parse("#9333EA"), SKColor.Parse("#F43F5E")),
        _ => new("NINTENDO 64", SKColor.Parse("#DC2626"), SKColor.Parse("#181A20"), SKColor.Parse("#EF4444"), SKColor.Parse("#334155"), SKColor.Parse("#DC2626"), SKColor.Parse("#2563EB")),
    };

    public static string? ImportCustomBezelPng(string sourcePath, StormPlatform platform)
    {
        if (string.IsNullOrWhiteSpace(sourcePath) || !File.Exists(sourcePath)) return null;
        try
        {
            string bezelDir = Path.Combine(StormN64Paths.RootDirectory, "bezels");
            Directory.CreateDirectory(bezelDir);
            string dst = Path.Combine(bezelDir, $"custom_{platform.ToString().ToLowerInvariant()}.png");
            File.Copy(sourcePath, dst, overwrite: true);
            return dst;
        }
        catch
        {
            return null;
        }
    }

    public static WriteableBitmap RenderBezelBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        SystemOverlayProfile profile)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        float dim = Math.Clamp(profile.BezelDimmingPercent, 30, 100) / 100f;
        var theme = profile.BezelTheme;
        if (theme == SystemBezelTheme.None) return wb;

        var spec = GetSpec(platform);
        var hole = new SKRoundRect(new SKRect((float)screenRect.X, (float)screenRect.Y, (float)screenRect.Right, (float)screenRect.Bottom), 6f, 6f);

        canvas.Save();
        canvas.ClipRoundRect(hole, SKClipOperation.Difference, true);

        if (theme == SystemBezelTheme.CustomPng && !string.IsNullOrWhiteSpace(profile.CustomBezelPath) && File.Exists(profile.CustomBezelPath))
        {
            using var skBmp = SKBitmap.Decode(profile.CustomBezelPath);
            if (skBmp != null && skBmp.Width > 0 && skBmp.Height > 0)
            {
                DrawAdaptiveCustomPng(canvas, skBmp, w, h, screenRect, dim);
            }
            else
            {
                DrawProceduralBezel(canvas, w, h, screenRect, SystemBezelTheme.HardwareArt, spec, dim);
            }
        }
        else
        {
            var effective = theme == SystemBezelTheme.CustomPng ? SystemBezelTheme.HardwareArt : theme;
            var studioBmp = LoadStudioWebp(effective, h > w);
            if (studioBmp != null && studioBmp.Width > 0 && studioBmp.Height > 0)
            {
                using var paint = new SKPaint { IsAntialias = true };
                if (dim < 0.999f)
                {
                    paint.Color = new SKColor(255, 255, 255, (byte)Math.Clamp((int)(dim * 255f), 20, 255));
                }
                canvas.DrawBitmap(studioBmp, new SKRect(0, 0, w, h), paint);
            }
            else
            {
                DrawProceduralBezel(canvas, w, h, screenRect, effective, spec, dim);
            }
        }

        canvas.Restore();

        // Dark bezel rim + subtle inner accent border
        using var outerRim = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = 6f,
            Color = ApplyDim(SKColor.Parse("#07090F"), 0.94f * dim),
            IsAntialias = true,
        };
        var rimRect = new SKRect((float)screenRect.X - 3, (float)screenRect.Y - 3, (float)screenRect.Right + 3, (float)screenRect.Bottom + 3);
        canvas.DrawRoundRect(new SKRoundRect(rimRect, 8f, 8f), outerRim);

        using var accentRim = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = 1.5f,
            Color = ApplyDim(spec.Accent, 0.35f * dim),
            IsAntialias = true,
        };
        canvas.DrawRoundRect(new SKRoundRect(new SKRect((float)screenRect.X - 1, (float)screenRect.Y - 1, (float)screenRect.Right + 1, (float)screenRect.Bottom + 1), 5f, 5f), accentRim);

        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderPreviewBitmap(int width, int height, StormPlatform platform, SystemBezelTheme theme, string customPath)
    {
        var tempProf = new SystemOverlayProfile
        {
            BezelTheme = theme,
            CustomBezelPath = customPath,
            BezelDimmingPercent = 100,
        };
        var vp = new Rect(width * 0.21, height * 0.08, width * 0.58, height * 0.84);
        return RenderBezelBitmap(width, height, vp, platform, tempProf);
    }

    private static void DrawAdaptiveCustomPng(SKCanvas canvas, SKBitmap bmp, int cw, int ch, Rect screenRect, float dim)
    {
        using var paint = new SKPaint { IsAntialias = true };
        if (dim < 0.999f)
        {
            paint.Color = new SKColor(255, 255, 255, (byte)Math.Clamp((int)(dim * 255f), 20, 255));
        }

        bool isLandscape = cw >= ch;
        if (isLandscape || bmp.Height >= bmp.Width)
        {
            canvas.DrawBitmap(bmp, new SKRect(0, 0, cw, ch), paint);
        }
        else
        {
            canvas.Clear(ApplyDim(SKColor.Parse("#0A0D16"), dim));
            int stripW = Math.Clamp((int)(bmp.Width * 0.22f), 32, bmp.Width / 2);
            float topH = (float)Math.Max(24, screenRect.Y);
            float botY = (float)Math.Clamp(screenRect.Bottom, topH, ch);
            canvas.DrawBitmap(bmp, new SKRect(0, 0, stripW, bmp.Height), new SKRect(0, 0, cw, topH), paint);
            canvas.DrawBitmap(bmp, new SKRect(bmp.Width - stripW, 0, bmp.Width, bmp.Height), new SKRect(0, botY, cw, ch), paint);
        }
    }

    private static void DrawProceduralBezel(
        SKCanvas canvas,
        int w,
        int h,
        Rect screenRect,
        SystemBezelTheme theme,
        BezelPaletteSpec spec,
        float dim)
    {
        SKColor topCol = theme switch
        {
            SystemBezelTheme.MuseumDark => SKColor.Parse("#11141C"),
            SystemBezelTheme.CyberArcade => SKColor.Parse("#060916"),
            SystemBezelTheme.RetroMagazine => ApplyDim(spec.Secondary, 0.95f * dim),
            _ => SKColor.Parse("#0B0E17"),
        };
        SKColor botCol = theme switch
        {
            SystemBezelTheme.MuseumDark => SKColor.Parse("#191E28"),
            SystemBezelTheme.CyberArcade => SKColor.Parse("#100A26"),
            _ => spec.Secondary,
        };

        using var bgPaint = new SKPaint
        {
            Shader = SKShader.CreateLinearGradient(
                new SKPoint(0, 0),
                new SKPoint(0, h),
                [ApplyDim(topCol, dim), ApplyDim(botCol, dim)],
                SKShaderTileMode.Clamp),
        };
        canvas.DrawRect(0, 0, w, h, bgPaint);

        if (w >= h)
        {
            float leftW = (float)Math.Max(0, screenRect.X);
            float rightX = (float)Math.Min(w, screenRect.Right);
            float rightW = Math.Max(0, w - rightX);

            if (leftW > 10)
            {
                DrawPillar(canvas, 0, leftW, h, isLeft: true, theme, spec, dim);
                using var sh = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(
                        new SKPoint(Math.Max(0, leftW - 18), 0),
                        new SKPoint(leftW, 0),
                        [SKColors.Transparent, ApplyDim(SKColors.Black, 0.7f * dim)],
                        SKShaderTileMode.Clamp),
                };
                canvas.DrawRect(Math.Max(0, leftW - 18), 0, Math.Min(18, leftW), h, sh);
            }
            if (rightW > 10)
            {
                DrawPillar(canvas, rightX, rightW, h, isLeft: false, theme, spec, dim);
                using var sh = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(
                        new SKPoint(rightX, 0),
                        new SKPoint(Math.Min(w, rightX + 18), 0),
                        [ApplyDim(SKColors.Black, 0.7f * dim), SKColors.Transparent],
                        SKShaderTileMode.Clamp),
                };
                canvas.DrawRect(rightX, 0, Math.Min(18, rightW), h, sh);
            }
        }
        else
        {
            float topH = (float)Math.Max(0, screenRect.Y);
            float botY = (float)Math.Min(h, screenRect.Bottom);
            if (topH > 20)
            {
                using var topStripe = new SKPaint { Color = ApplyDim(spec.Accent, dim) };
                canvas.DrawRect(0, topH - 4, w, 4, topStripe);
            }
            if (h - botY > 20)
            {
                using var decPaint = new SKPaint { Color = ApplyDim(spec.ShellTint, 0.45f * dim) };
                canvas.DrawRect(0, botY, w, h - botY, decPaint);
            }
        }
    }

    private static void DrawPillar(
        SKCanvas canvas,
        float px,
        float pw,
        float ph,
        bool isLeft,
        SystemBezelTheme theme,
        BezelPaletteSpec spec,
        float dim)
    {
        switch (theme)
        {
            case SystemBezelTheme.HardwareArt:
            {
                using var baseP = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(
                        new SKPoint(px, 0), new SKPoint(px + pw, ph),
                        [ApplyDim(spec.ShellTint, 0.92f * dim), ApplyDim(spec.Secondary, 0.98f * dim)],
                        SKShaderTileMode.Clamp),
                };
                canvas.DrawRect(px, 0, pw, ph, baseP);

                float artCx = px + pw * (isLeft ? 0.34f : 0.66f);
                float artCy = ph * 0.54f;
                float cardW = pw * 0.82f;
                float cardH = ph * 0.66f;
                canvas.Save();
                canvas.RotateDegrees(isLeft ? -15f : 14f, artCx, artCy);
                var cardRect = new SKRect(artCx - cardW * 0.5f, artCy - cardH * 0.5f, artCx + cardW * 0.5f, artCy + cardH * 0.5f);
                using var cardPaint = new SKPaint { Color = ApplyDim(spec.Primary, 0.90f * dim), IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(cardRect, 20f, 20f), cardPaint);

                if (isLeft)
                {
                    float dSz = Math.Min(cardW, cardH) * 0.35f;
                    float dCy = artCy - cardH * 0.14f;
                    using var dark = new SKPaint { Color = ApplyDim(SKColor.Parse("#151822"), dim), IsAntialias = true };
                    canvas.DrawRoundRect(new SKRoundRect(new SKRect(artCx - dSz * 0.5f, dCy - dSz * 0.16f, artCx + dSz * 0.5f, dCy + dSz * 0.16f), 4f), dark);
                    canvas.DrawRoundRect(new SKRoundRect(new SKRect(artCx - dSz * 0.16f, dCy - dSz * 0.5f, artCx + dSz * 0.16f, dCy + dSz * 0.5f), 4f), dark);
                    using var ab = new SKPaint { Color = ApplyDim(spec.Accent, dim), IsAntialias = true };
                    float br = dSz * 0.24f;
                    canvas.DrawCircle(artCx + cardW * 0.14f, artCy + cardH * 0.16f, br, ab);
                    canvas.DrawCircle(artCx - cardW * 0.12f, artCy + cardH * 0.22f, br, ab);
                }
                else
                {
                    using var rib = new SKPaint { Color = ApplyDim(SKColor.Parse("#0A0D14"), 0.78f * dim), IsAntialias = true };
                    for (int i = 0; i < 6; i++)
                    {
                        float ry = artCy - cardH * 0.30f + i * 16f;
                        canvas.DrawRoundRect(new SKRoundRect(new SKRect(artCx - cardW * 0.34f, ry, artCx + cardW * 0.34f, ry + 7f), 3f), rib);
                    }
                    using var led = new SKPaint { Color = ApplyDim(SKColor.Parse("#22C55E"), dim), IsAntialias = true };
                    canvas.DrawCircle(artCx - cardW * 0.26f, artCy + cardH * 0.18f, 6.5f, led);
                }
                canvas.Restore();

                float stripW = Math.Clamp(pw * 0.26f, 20f, 50f);
                float stripX = isLeft ? px + pw - stripW : px;
                using var stripPaint = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(
                        new SKPoint(stripX, 0), new SKPoint(stripX, ph),
                        [ApplyDim(SKColor.Parse("#E5E7EB"), 0.94f * dim), ApplyDim(SKColor.Parse("#9CA3AF"), 0.88f * dim)],
                        SKShaderTileMode.Clamp),
                };
                canvas.DrawRect(stripX, 0, stripW, ph, stripPaint);

                float pillW = stripW * 0.56f;
                float pillH = Math.Clamp(ph * 0.36f, 64f, 165f);
                using var pillStroke = new SKPaint { Color = ApplyDim(spec.Accent, dim), Style = SKPaintStyle.Stroke, StrokeWidth = 2.8f, IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(stripX + (stripW - pillW) * 0.5f, ph * 0.14f, stripX + (stripW + pillW) * 0.5f, ph * 0.14f + pillH), pillW * 0.5f), pillStroke);
                break;
            }
            case SystemBezelTheme.ClassicCartridge:
            {
                float cw = pw * 0.64f;
                float ch = cw * 1.18f;
                float cx = px + (pw - cw) * 0.5f;
                float cy = ph * 0.26f;
                using var body = new SKPaint { Color = ApplyDim(spec.Primary, 0.90f * dim), IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(cx, cy, cx + cw, cy + ch), 12f), body);
                using var art = new SKPaint
                {
                    Shader = SKShader.CreateLinearGradient(new SKPoint(cx, cy), new SKPoint(cx + cw, cy + ch), [ApplyDim(spec.StripeA, dim), ApplyDim(spec.StripeB, dim)], SKShaderTileMode.Clamp),
                    IsAntialias = true,
                };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(cx + cw * 0.12f, cy + ch * 0.34f, cx + cw * 0.88f, cy + ch * 0.84f), 8f), art);
                break;
            }
            case SystemBezelTheme.SuperBorder:
            {
                using var fill = new SKPaint { Color = ApplyDim(spec.ShellTint, 0.92f * dim) };
                canvas.DrawRect(px, 0, pw, ph, fill);
                float pad = pw * 0.14f;
                using var border = new SKPaint { Color = ApplyDim(spec.Secondary, 0.65f * dim), Style = SKPaintStyle.Stroke, StrokeWidth = 3f, IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(px + pad, ph * 0.08f, px + pw - pad, ph * 0.92f), 14f), border);
                break;
            }
            case SystemBezelTheme.CyberArcade:
            {
                float beamX = isLeft ? px + pw - 10f : px + 10f;
                using var b1 = new SKPaint { Color = ApplyDim(spec.StripeA, 0.95f * dim), StrokeWidth = 5f, IsAntialias = true };
                using var b2 = new SKPaint { Color = ApplyDim(spec.StripeB, 0.85f * dim), StrokeWidth = 2.5f, IsAntialias = true };
                canvas.DrawLine(beamX, 0, beamX, ph, b1);
                float bx2 = beamX + (isLeft ? -14f : 14f);
                canvas.DrawLine(bx2, 0, bx2, ph, b2);
                break;
            }
            case SystemBezelTheme.RetroMagazine:
            {
                using var s1 = new SKPaint { Color = ApplyDim(spec.StripeA, 0.25f * dim) };
                using var s2 = new SKPaint { Color = ApplyDim(spec.StripeB, 0.28f * dim) };
                canvas.DrawRect(px, ph * 0.14f, pw, ph * 0.16f, s1);
                canvas.DrawRect(px, ph * 0.68f, pw, ph * 0.16f, s2);
                using var ring = new SKPaint { Color = ApplyDim(spec.Accent, 0.85f * dim), Style = SKPaintStyle.Stroke, StrokeWidth = 6f, IsAntialias = true };
                canvas.DrawCircle(px + pw * 0.5f, ph * 0.48f, Math.Min(pw, ph) * 0.22f, ring);
                break;
            }
            default:
            {
                float lx = isLeft ? px + pw - 16f : px + 16f;
                using var lineP = new SKPaint { Color = ApplyDim(spec.Accent, 0.28f * dim), StrokeWidth = 2f };
                canvas.DrawLine(lx, ph * 0.15f, lx, ph * 0.85f, lineP);
                break;
            }
        }
    }

    private static SKColor ApplyDim(SKColor c, float factor) =>
        new((byte)(c.Red * factor), (byte)(c.Green * factor), (byte)(c.Blue * factor), c.Alpha);
}
