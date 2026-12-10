// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormN64.Core.Configuration;
using StormN64.Core.Native;

namespace StormN64.UI.Views.Emulation;

public sealed record ButtonStylePalette(
    string DisplayName,
    SKColor DeckFill,
    SKColor DpadColor,
    SKColor ButtonAFill,
    SKColor ButtonBFill,
    SKColor TriggerFill,
    SKColor StartSelectFill,
    SKColor GlyphColor,
    SKColor GlowColor
);

public readonly record struct OverlayHitbox(StormKeyMask Key, Rect Bounds, bool IsTurbo = false);

/// <summary>
/// Per-System Overlay & Interactive Button Deck renderer using SkiaSharp.
/// Renders selectable bezel/deck styles and authentic NES/Famicom/FDS/Dendy/Arcade action controls.
/// </summary>
public static class GbcaOverlayRenderer
{
    public static ButtonStylePalette GetButtonPalette(OverlayButtonStyle style) => style switch
    {
        OverlayButtonStyle.N64Charcoal => new("N64 Charcoal", new SKColor(28, 28, 36, 155), SKColor.Parse("#1F232B"), SKColor.Parse("#2563EB"), SKColor.Parse("#16A34A"), SKColor.Parse("#EAB308"), SKColor.Parse("#4B5563"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.FuntasticGrape => new("Funtastic Grape", new SKColor(59, 7, 100, 155), SKColor.Parse("#2E1065"), SKColor.Parse("#7C3AED"), SKColor.Parse("#10B981"), SKColor.Parse("#FACC15"), SKColor.Parse("#4C1D95"), SKColor.Parse("#F5F3FF"), SKColor.Parse("#A855F7")),
        OverlayButtonStyle.DdRandnet => new("64DD Randnet", new SKColor(45, 25, 10, 155), SKColor.Parse("#1C1917"), SKColor.Parse("#D97706"), SKColor.Parse("#10B981"), SKColor.Parse("#FACC15"), SKColor.Parse("#451A03"), SKColor.Parse("#FFFBEB"), SKColor.Parse("#FACC15")),
        OverlayButtonStyle.FuntasticIce => new("Funtastic Ice Blue", new SKColor(12, 74, 110, 155), SKColor.Parse("#0F172A"), SKColor.Parse("#0284C7"), SKColor.Parse("#10B981"), SKColor.Parse("#FACC15"), SKColor.Parse("#0369A1"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.IqueJade => new("iQue Jade", new SKColor(6, 78, 59, 155), SKColor.Parse("#064E3B"), SKColor.Parse("#059669"), SKColor.Parse("#10B981"), SKColor.Parse("#FACC15"), SKColor.Parse("#047857"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#34D399")),
        OverlayButtonStyle.Aleck64Arcade => new("Aleck 64 Arcade", new SKColor(76, 29, 149, 155), SKColor.Parse("#1E1B4B"), SKColor.Parse("#9333EA"), SKColor.Parse("#F43F5E"), SKColor.Parse("#FACC15"), SKColor.Parse("#3B0764"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#F43F5E")),
        OverlayButtonStyle.StormNeon => new("STORM NEON", new SKColor(14, 16, 32, 150), SKColor.Parse("#1E293B"), SKColor.Parse("#6366F1"), SKColor.Parse("#8B5CF6"), SKColor.Parse("#06B6D4"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
        OverlayButtonStyle.MatteDark => new("Matte Dark", new SKColor(18, 20, 26, 165), SKColor.Parse("#272A35"), SKColor.Parse("#323644"), SKColor.Parse("#323644"), SKColor.Parse("#272A35"), SKColor.Parse("#1F222D"), SKColor.Parse("#E2E8F0"), SKColor.Parse("#94A3B8")),
        OverlayButtonStyle.CrystalGlass => new("Crystal Glass", new SKColor(255, 255, 255, 90), new SKColor(226, 232, 240, 135), new SKColor(56, 189, 248, 150), new SKColor(168, 85, 247, 150), new SKColor(203, 213, 225, 135), new SKColor(148, 163, 184, 135), SKColor.Parse("#FFFFFF"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.Cyberpunk => new("Cyberpunk", new SKColor(16, 12, 28, 160), SKColor.Parse("#1F1A38"), SKColor.Parse("#FCEE09"), SKColor.Parse("#FF007F"), SKColor.Parse("#00F0FF"), SKColor.Parse("#312E81"), SKColor.Parse("#0B0A10"), SKColor.Parse("#FF007F")),
        OverlayButtonStyle.Sakura => new("Sakura", new SKColor(80, 28, 52, 145), SKColor.Parse("#FBCFE8"), SKColor.Parse("#F472B6"), SKColor.Parse("#EC4899"), SKColor.Parse("#F9A8D4"), SKColor.Parse("#9D174D"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#F472B6")),
        OverlayButtonStyle.CrimsonGold => new("Crimson Gold", new SKColor(85, 16, 16, 160), SKColor.Parse("#27272A"), SKColor.Parse("#D4AF37"), SKColor.Parse("#D4AF37"), SKColor.Parse("#B45309"), SKColor.Parse("#52525B"), SKColor.Parse("#18181B"), SKColor.Parse("#FACC15")),
        OverlayButtonStyle.EmeraldMint => new("Emerald Mint", new SKColor(20, 83, 45, 150), SKColor.Parse("#15803D"), SKColor.Parse("#BEF264"), SKColor.Parse("#4ADE80"), SKColor.Parse("#22C55E"), SKColor.Parse("#166534"), SKColor.Parse("#052E16"), SKColor.Parse("#84CC16")),
        OverlayButtonStyle.MinimalBlack => new("Minimal Black", new SKColor(12, 13, 18, 170), SKColor.Parse("#1F222A"), SKColor.Parse("#2D323E"), SKColor.Parse("#2D323E"), SKColor.Parse("#374151"), SKColor.Parse("#181A20"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#E2E8F0")),
        OverlayButtonStyle.SmokedGlass => new("Smoked Glass", new SKColor(31, 41, 55, 125), new SKColor(75, 85, 99, 165), new SKColor(107, 114, 128, 175), new SKColor(107, 114, 128, 175), new SKColor(55, 65, 81, 165), new SKColor(31, 41, 55, 170), SKColor.Parse("#F3F4F6"), SKColor.Parse("#9CA3AF")),
        OverlayButtonStyle.StudioCyan => new("Studio Cyan", new SKColor(15, 23, 42, 155), SKColor.Parse("#1E293B"), SKColor.Parse("#06B6D4"), SKColor.Parse("#38BDF8"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
        _ => new("STORM NEON", new SKColor(14, 16, 32, 150), SKColor.Parse("#1E293B"), SKColor.Parse("#6366F1"), SKColor.Parse("#8B5CF6"), SKColor.Parse("#06B6D4"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
    };

    public static List<OverlayHitbox> ComputeHitboxes(int width, int height, SystemOverlayProfile profile, StormPlatform platform = StormPlatform.None)
    {
        var boxes = new List<OverlayHitbox>();
        if (!profile.ShowControlsDeck || width < 120 || height < 120) return boxes;

        double s = Math.Clamp(profile.Scale, 0.5, 2.0);
        double deckH = Math.Clamp(height * 0.21 * s, 82, 170);
        double cy = height - deckH * 0.52;

        // D-Pad on left + L & Z above
        double dpadR = Math.Clamp(deckH * 0.30, 22, 46);
        double dpadCx = Math.Clamp(width * 0.080, dpadR + 14, 128);
        double arm = dpadR * 0.72;
        boxes.Add(new(StormKeyMask.Up, new Rect(dpadCx - arm * 0.5, cy - dpadR, arm, arm)));
        boxes.Add(new(StormKeyMask.Down, new Rect(dpadCx - arm * 0.5, cy + dpadR - arm, arm, arm)));
        boxes.Add(new(StormKeyMask.Left, new Rect(dpadCx - dpadR, cy - arm * 0.5, arm, arm)));
        boxes.Add(new(StormKeyMask.Right, new Rect(dpadCx + dpadR - arm, cy - arm * 0.5, arm, arm)));

        // A & B on bottom-right, 4 discrete C-buttons in diamond cleanly to the upper-left of A/B
        double btnR = Math.Clamp(deckH * 0.17, 14, 27);
        double spacingFactor = Math.Clamp(profile.AbSpacingPercent, 95, 200) / 100.0;
        double distX = btnR * (profile.SeparateABButtons ? 2.45 : 2.25) * spacingFactor;
        double abBaseX = width - Math.Clamp(width * 0.085, btnR * 2.8 + 16, 136);
        double bCx = abBaseX - distX * 0.55;
        double aCx = abBaseX + distX * 0.45;
        double bCy = cy + btnR * 0.52;
        double aCy = cy + btnR * 0.05;
        boxes.Add(new(StormKeyMask.B, new Rect(bCx - btnR, bCy - btnR, btnR * 2, btnR * 2)));
        boxes.Add(new(StormKeyMask.A, new Rect(aCx - btnR, aCy - btnR, btnR * 2, btnR * 2)));

        // 4 Discrete C-Buttons diamond cleanly left of A/B cluster
        double cR = Math.Clamp(btnR * 0.62, 10, 17);
        double cSpread = cR * 1.75;
        double cCenterX = bCx - btnR - cSpread - cR - Math.Clamp(width * 0.015, 10, 22);
        double cCenterY = cy - cR * 0.25;
        boxes.Add(new(StormKeyMask.CUp, new Rect(cCenterX - cR, cCenterY - cSpread - cR, cR * 2, cR * 2)));
        boxes.Add(new(StormKeyMask.CDown, new Rect(cCenterX - cR, cCenterY + cSpread - cR, cR * 2, cR * 2)));
        boxes.Add(new(StormKeyMask.CLeft, new Rect(cCenterX - cSpread - cR, cCenterY - cR, cR * 2, cR * 2)));
        boxes.Add(new(StormKeyMask.CRight, new Rect(cCenterX + cSpread - cR, cCenterY - cR, cR * 2, cR * 2)));

        double topRowY = Math.Min(aCy - btnR, cCenterY - cSpread - cR);
        if (profile.ShowTurboButtons)
        {
            double tR = Math.Clamp(btnR * 0.64, 11, 19);
            double gapY = btnR + tR + Math.Clamp(btnR * 0.22, 4, 8);
            double tbCy = Math.Max(8 + tR, bCy - gapY);
            double taCy = Math.Max(8 + tR, aCy - gapY);
            boxes.Add(new(StormKeyMask.B, new Rect(bCx - tR, tbCy - tR, tR * 2, tR * 2), IsTurbo: true));
            boxes.Add(new(StormKeyMask.A, new Rect(aCx - tR, taCy - tR, tR * 2, tR * 2), IsTurbo: true));
            topRowY = Math.Min(topRowY, Math.Min(tbCy, taCy) - tR);
        }

        // L, Z, Start, R triggers/pills
        double pillW = Math.Clamp(48 * s, 38, 72);
        double pillH = Math.Clamp(18 * s, 14, 24);
        double pillY = height - pillH - 8;

        double zX = Math.Max(14, dpadCx + dpadR + 14);
        double startX = Math.Min(width - pillW - 14, cCenterX - cSpread - cR - pillW - 14);
        if (startX < zX + pillW + 10) startX = zX + pillW + 10;
        boxes.Add(new(StormKeyMask.Z, new Rect(zX, pillY, pillW, pillH)));
        boxes.Add(new(StormKeyMask.Start, new Rect(startX, pillY, pillW, pillH)));

        double auxW = Math.Clamp(54 * s, 42, 82);
        double auxH = Math.Clamp(20 * s, 16, 26);
        double auxY = Math.Max(8, Math.Min(topRowY - auxH - 6, cy - dpadR - auxH - 6));

        boxes.Add(new(StormKeyMask.L, new Rect(18, auxY, auxW, auxH)));
        boxes.Add(new(StormKeyMask.R, new Rect(width - auxW - 18, auxY, auxW, auxH)));

        if (platform == StormPlatform.N64DD)
        {
            boxes.Add(new(StormKeyMask.DdFlip, new Rect(18 + auxW + 8, auxY, auxW, auxH)));
            boxes.Add(new(StormKeyMask.DdEject, new Rect(width - (auxW * 2) - 26, auxY, auxW, auxH)));
        }
        else if (platform == StormPlatform.Aleck64)
        {
            boxes.Add(new(StormKeyMask.AleckCoin, new Rect(18 + auxW + 8, auxY, auxW, auxH)));
            boxes.Add(new(StormKeyMask.AleckTest, new Rect(width - (auxW * 2) - 26, auxY, auxW, auxH)));
        }
        return boxes;
    }

    public static WriteableBitmap RenderOverlayBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        SystemOverlayProfile profile,
        uint pressedMask,
        uint pressedTurboMask = 0,
        bool hideControlsDeck = false)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        byte alpha = (byte)Math.Clamp((int)(profile.Opacity * 255f), 25, 255);
        var pal = GetButtonPalette(profile.ButtonStyle);

        // 1. Optional LCD Bezel Frame Overlay around screenRect
        DrawBezelOverlay(canvas, screenRect, profile.OverlayLayout, pal, alpha);

        // 2. Interactive / Live Status Button Deck
        if (profile.ShowControlsDeck)
        {
            var hitboxes = ComputeHitboxes(w, h, profile, platform);
            DrawButtonDeck(canvas, w, h, profile, pal, hitboxes, pressedMask, alpha, platform, pressedTurboMask);
        }

        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderPreviewBitmap(int width, int height, StormPlatform platform, SystemOverlayProfile profile)
    {
        var wb = new WriteableBitmap(new PixelSize(width, height), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var locked = wb.Lock();
        var info = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColor.Parse("#0B0D16"));

        var pal = GetButtonPalette(profile.ButtonStyle);
        var screenRect = new Rect(18, 10, width - 36, height * 0.50);
        DrawBezelOverlay(canvas, screenRect, profile.OverlayLayout, pal, 240);

        if (profile.ShowControlsDeck)
        {
            var miniProfile = new SystemOverlayProfile
            {
                OverlayLayout = profile.OverlayLayout,
                ButtonStyle = profile.ButtonStyle,
                Opacity = profile.Opacity,
                Scale = 0.72f,
                ShowControlsDeck = true,
                ShowPlatformActions = profile.ShowPlatformActions,
                SeparateABButtons = profile.SeparateABButtons,
                AbSpacingPercent = profile.AbSpacingPercent
            };
            var hitboxes = ComputeHitboxes(width, height, miniProfile, platform);
            DrawButtonDeck(canvas, width, height, miniProfile, pal, hitboxes, (uint)(StormKeyMask.A | StormKeyMask.Right), 240, platform);
        }

        canvas.Flush();
        return wb;
    }

    private static void DrawBezelOverlay(SKCanvas canvas, Rect screenRect, OverlayBezelStyle style, ButtonStylePalette pal, byte alpha)
    {
        if (style == OverlayBezelStyle.None) return;

        var r = new SKRect((float)screenRect.X - 4, (float)screenRect.Y - 4, (float)screenRect.Right + 4, (float)screenRect.Bottom + 4);
        var rr = new SKRoundRect(r, 8f, 8f);

        using var stroke = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = style is OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.CyberGrid ? 2.4f : 1.5f,
            Color = (style is OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.CyberGrid ? pal.GlowColor : SKColor.Parse("#94A3B8")).WithAlpha(alpha),
            IsAntialias = true
        };
        canvas.DrawRoundRect(rr, stroke);

        if (style == OverlayBezelStyle.StormNeonDeck)
        {
            using var glow = new SKPaint
            {
                Style = SKPaintStyle.Stroke,
                StrokeWidth = 4f,
                Color = pal.GlowColor.WithAlpha((byte)(alpha / 3)),
                MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 5f),
                IsAntialias = true
            };
            canvas.DrawRoundRect(rr, glow);
        }
        else if (style == OverlayBezelStyle.CyberGrid)
        {
            using var cornerPaint = new SKPaint { Color = pal.GlowColor.WithAlpha(alpha), StrokeWidth = 3f, IsAntialias = true };
            float cl = 14f;
            canvas.DrawLine(r.Left, r.Top, r.Left + cl, r.Top, cornerPaint);
            canvas.DrawLine(r.Left, r.Top, r.Left, r.Top + cl, cornerPaint);
            canvas.DrawLine(r.Right - cl, r.Top, r.Right, r.Top, cornerPaint);
            canvas.DrawLine(r.Right, r.Top, r.Right, r.Top + cl, cornerPaint);
            canvas.DrawLine(r.Left, r.Bottom, r.Left + cl, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Left, r.Bottom - cl, r.Left, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Right - cl, r.Bottom, r.Right, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Right, r.Bottom - cl, r.Right, r.Bottom, cornerPaint);
        }
    }

    private static void DrawButtonDeck(
        SKCanvas canvas,
        int w,
        int h,
        SystemOverlayProfile profile,
        ButtonStylePalette pal,
        List<OverlayHitbox> hitboxes,
        uint pressedMask,
        byte alpha,
        StormPlatform platform,
        uint pressedTurboMask = 0)
    {
        if (profile.OverlayLayout is OverlayBezelStyle.GlassDeck or OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.RetroPlastic)
        {
            float deckH = (float)Math.Clamp(h * 0.19 * profile.Scale, 60, 150);
            var deckRect = new SKRect(10, h - deckH - 4, w - 10, h - 4);
            var deckColor = pal.DeckFill.WithAlpha((byte)Math.Clamp((int)(pal.DeckFill.Alpha * (alpha / 255f)), 25, 210));
            using var deckPaint = new SKPaint { Color = deckColor, IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(deckRect, 14f), deckPaint);

            using var rim = new SKPaint
            {
                Style = SKPaintStyle.Stroke,
                StrokeWidth = 1.2f,
                Color = pal.GlowColor.WithAlpha((byte)(alpha * 0.45)),
                IsAntialias = true
            };
            canvas.DrawRoundRect(new SKRoundRect(deckRect, 14f), rim);
        }

        foreach (var box in hitboxes)
        {
            var r = new SKRect((float)box.Bounds.X, (float)box.Bounds.Y, (float)box.Bounds.Right, (float)box.Bounds.Bottom);
            if (box.IsTurbo)
            {
                bool tPressed = (pressedTurboMask & (uint)box.Key) != 0;
                SKColor tFill = tPressed ? pal.GlowColor : SKColor.Parse("#D97706");
                string tLabel = box.Key == StormKeyMask.A ? "TA" : "TB";
                DrawRoundButton(canvas, r.MidX, r.MidY, r.Width * 0.46f, tFill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), tLabel, tPressed, pal.GlowColor);
                continue;
            }

            bool pressed = (pressedMask & (uint)box.Key) != 0;

            if (box.Key is StormKeyMask.A or StormKeyMask.B)
            {
                SKColor fill = box.Key == StormKeyMask.A ? pal.ButtonAFill : pal.ButtonBFill;
                if (pressed) fill = pal.GlowColor;
                string label = box.Key == StormKeyMask.A ? "A" : "B";
                DrawRoundButton(canvas, r.MidX, r.MidY, r.Width * 0.46f, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else if (box.Key is StormKeyMask.CUp or StormKeyMask.CDown or StormKeyMask.CLeft or StormKeyMask.CRight)
            {
                SKColor fill = pressed ? pal.GlowColor : SKColor.Parse("#EAB308");
                string label = box.Key switch
                {
                    StormKeyMask.CUp => "^",
                    StormKeyMask.CDown => "v",
                    StormKeyMask.CLeft => "<",
                    _ => ">",
                };
                DrawRoundButton(canvas, r.MidX, r.MidY, r.Width * 0.46f, fill.WithAlpha(alpha), SKColor.Parse("#1F1602").WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else if (box.Key is StormKeyMask.Start or StormKeyMask.Power or StormKeyMask.Z or StormKeyMask.L or StormKeyMask.R)
            {
                SKColor fill = pressed ? pal.GlowColor : pal.StartSelectFill;
                string label = box.Key switch
                {
                    StormKeyMask.Power => "PWR",
                    StormKeyMask.Z => "Z",
                    StormKeyMask.L => "L",
                    StormKeyMask.R => "R",
                    _ => "START",
                };
                DrawPillButton(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else if (box.Key is StormKeyMask.DdFlip or StormKeyMask.DdEject or StormKeyMask.AleckCoin or StormKeyMask.AleckTest)
            {
                SKColor fill = pressed ? pal.GlowColor : pal.TriggerFill;
                string label = box.Key switch
                {
                    StormKeyMask.DdFlip => "64DD",
                    StormKeyMask.DdEject => "EJECT",
                    StormKeyMask.AleckTest => "TEST",
                    _ => "COIN",
                };
                DrawPillButton(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else
            {
                SKColor fill = pressed ? pal.GlowColor : pal.DpadColor;
                string arrow = box.Key switch
                {
                    StormKeyMask.Up => "^",
                    StormKeyMask.Down => "v",
                    StormKeyMask.Left => "<",
                    _ => ">",
                };
                DrawDpadSegment(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), arrow, pressed);
            }
        }
    }

    private static void DrawRoundButton(SKCanvas canvas, float cx, float cy, float radius, SKColor fill, SKColor glyphCol, string text, bool pressed, SKColor glow)
    {
        if (pressed)
        {
            using var gp = new SKPaint { Color = glow.WithAlpha(160), MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 6f), IsAntialias = true };
            canvas.DrawCircle(cx, cy, radius + 3f, gp);
        }
        using (var p = new SKPaint
        {
            Shader = SKShader.CreateRadialGradient(new SKPoint(cx - radius * 0.25f, cy - radius * 0.25f), radius * 1.3f, [fill, new SKColor((byte)(fill.Red * 0.65), (byte)(fill.Green * 0.65), (byte)(fill.Blue * 0.65), fill.Alpha)], SKShaderTileMode.Clamp),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(cx, cy, radius, p);
        }
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = 1.4f, Color = new SKColor((byte)(255), (byte)(255), (byte)(255), (byte)(140)), IsAntialias = true };
        canvas.DrawCircle(cx, cy, radius, border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Max(10f, radius * 0.92f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = cy - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(text, cx, textY, SKTextAlign.Center, font, tp);
    }

    private static void DrawPillButton(SKCanvas canvas, SKRect rect, SKColor fill, SKColor glyphCol, string text, bool pressed, SKColor glow)
    {
        if (pressed)
        {
            using var gp = new SKPaint { Color = glow.WithAlpha(150), MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 5f), IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), gp);
        }
        using var p = new SKPaint { Color = fill, IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), p);
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = 1.1f, Color = new SKColor((byte)(255), (byte)(255), (byte)(255), (byte)(130)), IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(rect.Height * 0.56f, 8.5f, 12f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = rect.MidY - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(text, rect.MidX, textY, SKTextAlign.Center, font, tp);
    }

    private static void DrawDpadSegment(SKCanvas canvas, SKRect rect, SKColor fill, SKColor glyphCol, string arrow, bool pressed)
    {
        using var p = new SKPaint { Color = fill, IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, 5f), p);
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = pressed ? 1.6f : 1.0f, Color = new SKColor((byte)(255), (byte)(255), (byte)(255), (byte)(110)), IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, 5f), border);

        using var tf = SKTypeface.FromFamilyName("Consolas", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(rect.Height * 0.56f, 9f, 13f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = rect.MidY - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(arrow, rect.MidX, textY, SKTextAlign.Center, font, tp);
    }
}
