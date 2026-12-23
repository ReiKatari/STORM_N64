// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Collections.Concurrent;
using System.Text.Json;
using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormN64.Core.Configuration;
using StormN64.Core.Localization;
using StormN64.Core.Native;
using StormN64.UI.Common;

namespace StormN64.UI.Views.Emulation;

public enum HardwareShellForm
{
    StandardConsole = 0,
    DiskUnit = 1,
    Handheld = 2,
    ArcadeCabinet = 3,
    Aurora = 4,
}

public sealed record ConsoleSkinPalette(
    string DisplayName,
    SKColor BodyTop,
    SKColor BodyBottom,
    SKColor BezelOuter,
    SKColor BezelInner,
    SKColor AccentColor,
    SKColor SecondaryTrim,
    SKColor TextColor,
    SKColor PowerLedColor,
    HardwareShellForm Form,
    bool IsTranslucent,
    bool IsMetallic,
    string BrandTitle
)
{
    public bool IsArcade => Form == HardwareShellForm.ArcadeCabinet;
    public bool IsNeon => Form == HardwareShellForm.Aurora;
}

public static class N64ConsoleSkinRenderer
{
    private readonly record struct Skin3DCutout(float Left, float Top, float Right, float Bottom);

    private readonly record struct Skin3DManifestEntry(
        string Platform,
        string Style,
        string PortraitAssetFile,
        string LandscapeAssetFile,
        Skin3DCutout PortraitCutout,
        Skin3DCutout LandscapeCutout);

    private static readonly ConcurrentDictionary<string, SKBitmap?> s_skin3dCache = new();
    private static readonly ConcurrentDictionary<string, Dictionary<string, Skin3DManifestEntry>> s_skin3dManifestCache = new();

    private static string PlatformKeyFor(StormPlatform platform) => platform switch
    {
        StormPlatform.N64DD => "n64dd",
        StormPlatform.Ique => "ique",
        StormPlatform.Aleck64 => "aleck64",
        _ => "n64",
    };

    private static string StyleKeyFor(ConsoleSkinPalette p)
    {
        string low = p.DisplayName.ToLowerInvariant();
        if (low.Contains("white") || low.Contains("glacier") || low.Contains("titanium") || low.Contains("steel") || low.Contains("pearl")) return "pearl_white_3d";
        if (low.Contains("blue") || low.Contains("ice") || low.Contains("cobalt") || low.Contains("navy") || low.Contains("aurora")) return "cobalt_matte_3d";
        if (low.Contains("charcoal") || low.Contains("black") || low.Contains("midnight") || low.Contains("obsidian") || low.Contains("carbon")) return "obsidian_3d";
        if (low.Contains("crystal") || low.Contains("smoke") || low.Contains("funtastic") || low.Contains("style")) return "atomic_smoke_3d";
        return "classic_3d";
    }

    private static Dictionary<string, Skin3DManifestEntry> LoadSkin3DManifest(string manifestPath)
    {
        return s_skin3dManifestCache.GetOrAdd(manifestPath, p =>
        {
            var dict = new Dictionary<string, Skin3DManifestEntry>(StringComparer.OrdinalIgnoreCase);
            if (!File.Exists(p)) return dict;
            try
            {
                using var doc = JsonDocument.Parse(File.ReadAllText(p));
                if (!doc.RootElement.TryGetProperty("skins", out var arr) || arr.ValueKind != JsonValueKind.Array)
                    return dict;
                foreach (var item in arr.EnumerateArray())
                {
                    string plat = item.TryGetProperty("platform", out var pe) ? (pe.GetString()?.Trim().ToLowerInvariant() ?? "") : "";
                    string style = item.TryGetProperty("style", out var se) ? (se.GetString()?.Trim().ToLowerInvariant() ?? "") : "";
                    if (string.IsNullOrEmpty(plat) || string.IsNullOrEmpty(style)) continue;

                    string asset = item.TryGetProperty("assetFile", out var ae) ? (ae.GetString()?.Trim() ?? "") : "";
                    string pAsset = item.TryGetProperty("portraitAssetFile", out var pae) ? (pae.GetString()?.Trim() ?? asset) : asset;
                    string lAsset = item.TryGetProperty("landscapeAssetFile", out var lae) ? (lae.GetString()?.Trim() ?? asset) :
                        (item.TryGetProperty("file", out var fe) ? (fe.GetString()?.Trim() ?? asset) : asset);

                    Skin3DCutout ReadCutout(string arrProp, string prefix, float dL, float dT, float dR, float dB)
                    {
                        if (item.TryGetProperty(arrProp, out var cArr) && cArr.ValueKind == JsonValueKind.Array && cArr.GetArrayLength() > 0)
                        {
                            var c0 = cArr[0];
                            float l = c0.TryGetProperty("left", out var le) && le.TryGetSingle(out var lv) ? lv : dL;
                            float t = c0.TryGetProperty("top", out var te) && te.TryGetSingle(out var tv) ? tv : dT;
                            float r = c0.TryGetProperty("right", out var re) && re.TryGetSingle(out var rv) ? rv : dR;
                            float b = c0.TryGetProperty("bottom", out var be) && be.TryGetSingle(out var bv) ? bv : dB;
                            return new Skin3DCutout(Math.Clamp(l, 0.01f, 0.45f), Math.Clamp(t, 0.01f, 0.45f), Math.Clamp(r, 0.55f, 0.99f), Math.Clamp(b, 0.25f, 0.98f));
                        }
                        float ReadSingle(string prop, float def) =>
                            item.TryGetProperty(prop, out var el) && el.TryGetSingle(out float v) ? v : def;
                        return new Skin3DCutout(
                            Math.Clamp(ReadSingle(prefix + "Left", dL), 0.01f, 0.45f),
                            Math.Clamp(ReadSingle(prefix + "Top", dT), 0.01f, 0.45f),
                            Math.Clamp(ReadSingle(prefix + "Right", dR), 0.55f, 0.99f),
                            Math.Clamp(ReadSingle(prefix + "Bottom", dB), 0.25f, 0.98f));
                    }

                    dict[$"{plat}/{style}"] = new Skin3DManifestEntry(
                        plat, style, pAsset, lAsset,
                        ReadCutout("cutouts", "portraitCutout", 0.0597f, 0.1125f, 0.9403f, 0.41f),
                        ReadCutout("landscapeCutouts", "cutout", 0.185f, 0.08f, 0.815f, 0.92f));
                }
            }
            catch
            {
            }
            return dict;
        });
    }

    private static string? ResolveSkins3DBaseDir()
    {
        string baseDir = AppContext.BaseDirectory;
        string d1 = Path.Combine(baseDir, "assets", "skins3d");
        if (Directory.Exists(d1)) return d1;
        string d2 = Path.GetFullPath(Path.Combine(baseDir, "..", "..", "..", "assets", "skins3d"));
        return Directory.Exists(d2) ? d2 : null;
    }

    private static SKBitmap? DecodeCappedBitmap(string path, int maxDimension = 2048)
    {
        try
        {
            using var stream = File.OpenRead(path);
            using var codec = SKCodec.Create(stream);
            if (codec == null) return SKBitmap.Decode(path);
            var info = codec.Info;
            if (info.Width <= 0 || info.Height <= 0) return null;
            int maxDim = Math.Max(info.Width, info.Height);
            if (maxDim > maxDimension)
            {
                var scaled = codec.GetScaledDimensions((float)maxDimension / maxDim);
                var scaledInfo = new SKImageInfo(scaled.Width, scaled.Height, SKColorType.Bgra8888, SKAlphaType.Premul);
                var scaledBmp = new SKBitmap(scaledInfo);
                var res = codec.GetPixels(scaledInfo, scaledBmp.GetPixels());
                if (res == SKCodecResult.Success || res == SKCodecResult.IncompleteInput)
                    return scaledBmp;
                scaledBmp.Dispose();
            }
            var fullInfo = new SKImageInfo(info.Width, info.Height, SKColorType.Bgra8888, SKAlphaType.Premul);
            var fullBmp = new SKBitmap(fullInfo);
            var fullRes = codec.GetPixels(fullInfo, fullBmp.GetPixels());
            if (fullRes != SKCodecResult.Success && fullRes != SKCodecResult.IncompleteInput)
            {
                fullBmp.Dispose();
                return SKBitmap.Decode(path);
            }
            if (maxDim <= maxDimension) return fullBmp;
            int tw = Math.Max(1, (int)Math.Round(info.Width * ((double)maxDimension / maxDim)));
            int th = Math.Max(1, (int)Math.Round(info.Height * ((double)maxDimension / maxDim)));
            var resized = fullBmp.Resize(new SKImageInfo(tw, th, SKColorType.Bgra8888, SKAlphaType.Premul), SKSamplingOptions.Default);
            fullBmp.Dispose();
            return resized;
        }
        catch
        {
            return null;
        }
    }

    private static (SKBitmap? Bitmap, Skin3DCutout Cutout) LoadSkin3DAsset(StormPlatform platform, ConsoleSkinPalette palette, bool isLandscape)
    {
        var defCut = isLandscape ? new Skin3DCutout(0.185f, 0.08f, 0.815f, 0.92f) : new Skin3DCutout(0.0597f, 0.1125f, 0.9403f, 0.41f);
        string? skinsDir = ResolveSkins3DBaseDir();
        if (skinsDir == null) return (null, defCut);
        string platKey = PlatformKeyFor(platform);
        string styleKey = StyleKeyFor(palette);
        var manifest = LoadSkin3DManifest(Path.Combine(skinsDir, "skins3d_manifest.json"));
        manifest.TryGetValue($"{platKey}/{styleKey}", out var entry);
        var cut = entry.Platform != null ? (isLandscape ? entry.LandscapeCutout : entry.PortraitCutout) : defCut;
        string ck = $"{platKey}/{styleKey}|{(isLandscape ? "L" : "P")}";
        var bmp = s_skin3dCache.GetOrAdd(ck, _ =>
        {
            List<string> rels = isLandscape
                ? [entry.LandscapeAssetFile, $"{platKey}/{styleKey}_landscape.webp", entry.PortraitAssetFile, $"{platKey}/{styleKey}.webp"]
                : [entry.PortraitAssetFile, $"{platKey}/{styleKey}.webp"];
            foreach (string rel in rels.Where(r => !string.IsNullOrWhiteSpace(r)).Distinct())
            {
                string full = Path.Combine(skinsDir, rel.Replace('/', Path.DirectorySeparatorChar));
                if (File.Exists(full))
                {
                    var decoded = DecodeCappedBitmap(full);
                    if (decoded != null) return decoded;
                }
            }
            return null;
        });
        return (bmp, cut);
    }

    private static void DrawNineSliceSkin(SKCanvas canvas, SKBitmap bmp, int cw, int ch, Rect screenRect, Skin3DCutout cut, bool nightDimming)
    {
        int bw = Math.Max(4, bmp.Width);
        int bh = Math.Max(4, bmp.Height);
        int srcCutL = Math.Clamp((int)Math.Round(bw * cut.Left), 4, bw / 2 - 4);
        int srcCutR = Math.Clamp((int)Math.Round(bw * cut.Right), bw / 2 + 4, bw - 4);
        int srcCutT = Math.Clamp((int)Math.Round(bh * cut.Top), 4, bh / 2 - 2);
        int srcCutB = Math.Clamp((int)Math.Round(bh * cut.Bottom), srcCutT + 4, bh - 4);

        float dstL = Math.Clamp((float)screenRect.X, 0, cw);
        float dstR = Math.Clamp((float)screenRect.Right, dstL, cw);
        float dstT = Math.Clamp((float)screenRect.Y, 0, ch);
        float dstB = Math.Clamp((float)screenRect.Bottom, dstT, ch);

        using var bgPaint = new SKPaint { Color = SKColor.Parse("#06080E") };
        canvas.DrawRect(0, 0, cw, ch, bgPaint);

        using var paint = new SKPaint { IsAntialias = true };
        if (nightDimming)
        {
            paint.Color = new SKColor(180, 180, 180, 255);
        }

        if (dstL > 0 && dstT > 0) canvas.DrawBitmap(bmp, new SKRect(0, 0, srcCutL, srcCutT), new SKRect(0, 0, dstL, dstT), paint);
        if (dstR - dstL > 0 && dstT > 0) canvas.DrawBitmap(bmp, new SKRect(srcCutL, 0, srcCutR, srcCutT), new SKRect(dstL, 0, dstR, dstT), paint);
        if (cw - dstR > 0 && dstT > 0) canvas.DrawBitmap(bmp, new SKRect(srcCutR, 0, bw, srcCutT), new SKRect(dstR, 0, cw, dstT), paint);
        if (dstL > 0 && dstB - dstT > 0) canvas.DrawBitmap(bmp, new SKRect(0, srcCutT, srcCutL, srcCutB), new SKRect(0, dstT, dstL, dstB), paint);
        if (cw - dstR > 0 && dstB - dstT > 0) canvas.DrawBitmap(bmp, new SKRect(srcCutR, srcCutT, bw, srcCutB), new SKRect(dstR, dstT, cw, dstB), paint);
        if (dstL > 0 && ch - dstB > 0) canvas.DrawBitmap(bmp, new SKRect(0, srcCutB, srcCutL, bh), new SKRect(0, dstB, dstL, ch), paint);
        if (dstR - dstL > 0 && ch - dstB > 0) canvas.DrawBitmap(bmp, new SKRect(srcCutL, srcCutB, srcCutR, bh), new SKRect(dstL, dstB, dstR, ch), paint);
        if (cw - dstR > 0 && ch - dstB > 0) canvas.DrawBitmap(bmp, new SKRect(srcCutR, srcCutB, bw, bh), new SKRect(dstR, dstB, cw, ch), paint);
    }

    public static ConsoleSkinPalette GetN64Palette(N64ConsoleSkin skin) => skin switch
    {
        N64ConsoleSkin.Charcoal => new("N64 Charcoal Black", SKColor.Parse("#2B2E36"), SKColor.Parse("#14161B"), SKColor.Parse("#4B5563"), SKColor.Parse("#0E1014"), SKColor.Parse("#DC2626"), SKColor.Parse("#2563EB"), SKColor.Parse("#F1F5F9"), SKColor.Parse("#EF4444"), HardwareShellForm.StandardConsole, false, false, "NINTENDO 64"),
        N64ConsoleSkin.FuntasticGrape => new("Funtastic Grape", SKColor.Parse("#6D28D9"), SKColor.Parse("#3B0764"), SKColor.Parse("#A78BFA"), SKColor.Parse("#130924"), SKColor.Parse("#C084FC"), SKColor.Parse("#4C1D95"), SKColor.Parse("#F5F3FF"), SKColor.Parse("#A855F7"), HardwareShellForm.StandardConsole, true, false, "N64 GRAPE"),
        N64ConsoleSkin.FuntasticIce => new("Funtastic Ice Blue", SKColor.Parse("#0284C7"), SKColor.Parse("#0C4A6E"), SKColor.Parse("#38BDF8"), SKColor.Parse("#091624"), SKColor.Parse("#7DD3FC"), SKColor.Parse("#0369A1"), SKColor.Parse("#F0F9FF"), SKColor.Parse("#38BDF8"), HardwareShellForm.StandardConsole, true, false, "N64 ICE BLUE"),
        N64ConsoleSkin.FuntasticJungle => new("Funtastic Jungle", SKColor.Parse("#16A34A"), SKColor.Parse("#14532D"), SKColor.Parse("#4ADE80"), SKColor.Parse("#0A170E"), SKColor.Parse("#86EFAC"), SKColor.Parse("#15803D"), SKColor.Parse("#F0FDF4"), SKColor.Parse("#22C55E"), HardwareShellForm.StandardConsole, true, false, "N64 JUNGLE"),
        N64ConsoleSkin.FuntasticFire => new("Funtastic Fire", SKColor.Parse("#EA580C"), SKColor.Parse("#7C2D12"), SKColor.Parse("#FDBA74"), SKColor.Parse("#1F120A"), SKColor.Parse("#FB923C"), SKColor.Parse("#9A3412"), SKColor.Parse("#FFF7ED"), SKColor.Parse("#F97316"), HardwareShellForm.StandardConsole, true, false, "N64 FIRE"),
        N64ConsoleSkin.FuntasticWatermelon => new("Funtastic Watermelon", SKColor.Parse("#E11D48"), SKColor.Parse("#881337"), SKColor.Parse("#FDA4AF"), SKColor.Parse("#1E0A12"), SKColor.Parse("#FB7185"), SKColor.Parse("#9F1239"), SKColor.Parse("#FFF1F2"), SKColor.Parse("#F43F5E"), HardwareShellForm.StandardConsole, true, false, "N64 WATERMELON"),
        N64ConsoleSkin.FuntasticSmoke => new("Funtastic Smoke", SKColor.Parse("#475569"), SKColor.Parse("#1E293B"), SKColor.Parse("#94A3B8"), SKColor.Parse("#0F172A"), SKColor.Parse("#CBD5E1"), SKColor.Parse("#334155"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8"), HardwareShellForm.StandardConsole, true, false, "N64 SMOKE"),
        N64ConsoleSkin.PikachuBlue => new("N64 Pikachu Blue", SKColor.Parse("#2563EB"), SKColor.Parse("#1E3A8A"), SKColor.Parse("#FACC15"), SKColor.Parse("#0F172A"), SKColor.Parse("#FDE047"), SKColor.Parse("#1D4ED8"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#FACC15"), HardwareShellForm.StandardConsole, false, false, "N64 PIKACHU"),
        N64ConsoleSkin.StormAurora => new("STORM AURORA N64", SKColor.Parse("#0E1526"), SKColor.Parse("#050810"), SKColor.Parse("#00E5FF"), SKColor.Parse("#070A12"), SKColor.Parse("#00E5FF"), SKColor.Parse("#DC2626"), SKColor.Parse("#E0F2FE"), SKColor.Parse("#00E5FF"), HardwareShellForm.Aurora, false, false, "STORM N64 AURORA"),
        N64ConsoleSkin.StormStyle => new("STORM STYLE N64", SKColor.Parse("#1C0F18"), SKColor.Parse("#0B0509"), SKColor.Parse("#EF4444"), SKColor.Parse("#12080D"), SKColor.Parse("#F43F5E"), SKColor.Parse("#F59E0B"), SKColor.Parse("#FFE4E6"), SKColor.Parse("#F43F5E"), HardwareShellForm.Aurora, false, true, "STORM STYLE N64"),
        _ => new("None", SKColors.Transparent, SKColors.Transparent, SKColor.Parse("#11131A"), SKColor.Parse("#11131A"), SKColor.Parse("#DC2626"), SKColor.Parse("#DC2626"), SKColors.White, SKColor.Parse("#EF4444"), HardwareShellForm.StandardConsole, false, false, "NINTENDO 64"),
    };

    public static ConsoleSkinPalette GetN64DdPalette(N64DdConsoleSkin skin) => MakeFamilyPalette(skin.ToString(), "64DD", "#D97706", HardwareShellForm.DiskUnit, "NINTENDO 64DD");
    public static ConsoleSkinPalette GetIquePalette(IqueConsoleSkin skin) => MakeFamilyPalette(skin.ToString(), "iQue", "#059669", HardwareShellForm.Handheld, "IQUE PLAYER");
    public static ConsoleSkinPalette GetAleck64Palette(Aleck64ConsoleSkin skin) => MakeFamilyPalette(skin.ToString(), "Aleck 64", "#7C3AED", HardwareShellForm.ArcadeCabinet, "SETA ALECK 64");

    private static ConsoleSkinPalette MakeFamilyPalette(string name, string prefix, string hex, HardwareShellForm form, string brand)
    {
        if (name == "None") return new("None", SKColors.Transparent, SKColors.Transparent, SKColor.Parse("#11131A"), SKColor.Parse("#11131A"), SKColor.Parse(hex), SKColor.Parse(hex), SKColors.White, SKColor.Parse(hex), form, false, false, brand);
        bool isAurora = name.Contains("Aurora", StringComparison.OrdinalIgnoreCase);
        bool isStyle = name.Contains("Style", StringComparison.OrdinalIgnoreCase);
        bool isGold = name.Contains("Gold", StringComparison.OrdinalIgnoreCase);
        bool isCrystal = name.Contains("Crystal", StringComparison.OrdinalIgnoreCase);
        SKColor top = isAurora ? SKColor.Parse("#0E1526") : (isGold ? SKColor.Parse("#ECC94B") : SKColor.Parse(hex));
        SKColor bot = isAurora ? SKColor.Parse("#050810") : (isGold ? SKColor.Parse("#9A6B12") : SKColor.Parse("#1E293B"));
        return new($"{prefix} {name}", top, bot, SKColor.Parse("#334155"), SKColor.Parse("#0F172A"), SKColor.Parse(hex), SKColor.Parse("#38BDF8"), SKColors.White, SKColor.Parse("#22C55E"), isAurora || isStyle ? HardwareShellForm.Aurora : form, isCrystal, isGold || isStyle, brand);
    }

    public static bool IsSkinNone(StormPlatform platform, N64AppSettings settings)
    {
        if (!settings.ConsoleSkinEnabled) return true;
        return platform switch
        {
            StormPlatform.N64DD => settings.N64DdConsoleSkin == N64DdConsoleSkin.None,
            StormPlatform.Ique => settings.IqueConsoleSkin == IqueConsoleSkin.None,
            StormPlatform.Aleck64 => settings.Aleck64ConsoleSkin == Aleck64ConsoleSkin.None,
            _ => settings.N64ConsoleSkin == N64ConsoleSkin.None,
        };
    }

    public static bool ShouldHideSkinForScreen(StormPlatform platform, N64AppSettings settings)
    {
        if (IsSkinNone(platform, settings)) return true;
        var sr = settings.GetOverlayProfileForPlatform(platform).ScreenRect;
        if (sr == null) return false;
        if (sr.ScreenPreset == 2) return true;
        if (!sr.HideSkinInFullscreen) return false;
        if (StormN64UiState.Instance.IsFullscreen) return true;
        if (sr.UseCustom && (sr.WidthFraction >= 0.94f || sr.HeightFraction >= 0.92f)) return true;
        return false;
    }

    public static ConsoleSkinPalette ResolvePalette(StormPlatform platform, N64AppSettings settings)
    {
        if (!settings.ConsoleSkinEnabled) return GetN64Palette(N64ConsoleSkin.None);
        return platform switch
        {
            StormPlatform.N64DD => GetN64DdPalette(settings.N64DdConsoleSkin),
            StormPlatform.Ique => GetIquePalette(settings.IqueConsoleSkin),
            StormPlatform.Aleck64 => GetAleck64Palette(settings.Aleck64ConsoleSkin),
            _ => GetN64Palette(settings.N64ConsoleSkin),
        };
    }
    /// <summary>
    /// Computes exact viewport rectangle inside container (width x height), honoring all 5 ScreenPresets:
    /// 0 = Inside 3D Skin, 1 = Max Aspect Fit, 2 = Fullscreen 100% Stretch, 3 = Integer Pixel-Perfect, 4 = Free Custom.
    /// </summary>
    public static Rect ComputeScreenViewport(
        double width,
        double height,
        int nativeW,
        int nativeH,
        StormPlatform platform,
        N64AppSettings settings)
    {
        var overlay = settings.GetOverlayProfileForPlatform(platform);
        var custom = overlay.ScreenRect;
        bool rotated = custom != null && (custom.RotationDeg == 90 || custom.RotationDeg == 270);
        double srcW = Math.Max(1, rotated ? nativeH : nativeW);
        double srcH = Math.Max(1, rotated ? nativeW : nativeH);
        double baseDar = settings.Widescreen169 ? (16.0 / 9.0) : (4.0 / 3.0);
        double dar = rotated ? (1.0 / baseDar) : baseDar;
        var scaleMode = StormN64UiState.Instance.Emulator.ResolveEffectiveScaleMode(settings);
        double aspect = scaleMode == N64ScaleMode.AspectFit ? dar : (srcW / srcH);

        int preset = custom?.ScreenPreset ?? 0;

        // 1. Free Custom screen geometry
        if (custom != null && (custom.UseCustom || preset == 4))
        {
            double boxW = Math.Max(80, width * Math.Clamp(custom.WidthFraction, 0.25f, 1.0f));
            double boxH = Math.Max(64, height * Math.Clamp(custom.HeightFraction, 0.20f, 1.0f));
            double cDrawW, cDrawH;
            if (scaleMode == N64ScaleMode.StretchFill)
            {
                cDrawW = boxW;
                cDrawH = boxH;
            }
            else if (scaleMode == N64ScaleMode.IntegerPixelPerfect)
            {
                int k = Math.Max(1, (int)Math.Floor(Math.Min(boxW / srcW, boxH / srcH)));
                cDrawW = Math.Min(boxW, srcW * k);
                cDrawH = Math.Min(boxH, srcH * k);
            }
            else
            {
                if (boxW / boxH > aspect)
                {
                    cDrawH = boxH;
                    cDrawW = cDrawH * aspect;
                }
                else
                {
                    cDrawW = boxW;
                    cDrawH = cDrawW / aspect;
                }
            }
            double cx = width * Math.Clamp(custom.CenterX, 0.10f, 0.90f);
            double cy = height * Math.Clamp(custom.CenterY, 0.10f, 0.90f);
            double left = Math.Clamp(cx - cDrawW * 0.5, 0, Math.Max(0, width - cDrawW));
            double top = Math.Clamp(cy - cDrawH * 0.5, 0, Math.Max(0, height - cDrawH));
            return new Rect(Math.Round(left), Math.Round(top), Math.Round(cDrawW), Math.Round(cDrawH));
        }

        // 2. Fullscreen 100% edge-to-edge fill
        if (preset == 2)
        {
            return new Rect(0, 0, Math.Round(width), Math.Round(height));
        }

        // 3. Max Aspect Fit (edge-to-edge preserving aspect ratio)
        if (preset == 1)
        {
            double mW, mH;
            if (width / height > aspect)
            {
                mH = height;
                mW = mH * aspect;
            }
            else
            {
                mW = width;
                mH = mW / aspect;
            }
            return new Rect(Math.Round((width - mW) * 0.5), Math.Round((height - mH) * 0.5), Math.Round(mW), Math.Round(mH));
        }

        // 4. Integer Pixel-Perfect centered
        if (preset == 3)
        {
            int k = Math.Max(1, (int)Math.Floor(Math.Min(width / srcW, height / srcH)));
            double pW = Math.Min(width, srcW * k);
            double pH = Math.Min(height, srcH * k);
            return new Rect(Math.Round((width - pW) * 0.5), Math.Round((height - pH) * 0.5), Math.Round(pW), Math.Round(pH));
        }

        // 5. Default Inside 3D Skin (or Bezel / No Skin)
        bool none = IsSkinNone(platform, settings);
        bool hasBezel = overlay.BezelTheme != SystemBezelTheme.None;
        double deckReserve = overlay.ShowControlsDeck ? Math.Clamp(height * 0.25 * Math.Clamp(overlay.Scale, 0.7f, 1.4f), 104, 195) : 14;

        double padX = !none
            ? Math.Clamp(width * 0.08, 28, 120)
            : (hasBezel ? Math.Clamp(width * 0.14, 72, 220) : 0);
        double padTop = !none
            ? Math.Clamp(height * 0.055, 22, 54)
            : (hasBezel && width <= height ? Math.Clamp(height * 0.085, 36, 72) : 0);
        double padBottom = none ? (overlay.ShowControlsDeck ? deckReserve : (hasBezel ? Math.Clamp(height * 0.04, 14, 36) : 0)) : Math.Max(deckReserve, 46);

        double availW = Math.Max(80, width - padX * 2);
        double availH = Math.Max(64, height - padTop - padBottom);

        double drawW, drawH;
        if (scaleMode == N64ScaleMode.StretchFill && none)
        {
            drawW = availW;
            drawH = availH;
        }
        else if (scaleMode == N64ScaleMode.IntegerPixelPerfect)
        {
            int k = Math.Max(1, (int)Math.Floor(Math.Min(availW / srcW, availH / srcH)));
            drawW = Math.Min(availW, srcW * k);
            drawH = Math.Min(availH, srcH * k);
        }
        else
        {
            if (availW / availH > aspect)
            {
                drawH = availH;
                drawW = drawH * aspect;
            }
            else
            {
                drawW = availW;
                drawH = drawW / aspect;
            }
        }

        double x = Math.Round((width - drawW) * 0.5);
        double y = Math.Round(padTop + (availH - drawH) * 0.5);
        return new Rect(x, y, Math.Round(drawW), Math.Round(drawH));
    }

    public static WriteableBitmap RenderChassisBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        ConsoleSkinPalette palette,
        bool nightDimming)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        DrawChassis(canvas, w, h, screenRect, platform, palette, nightDimming, isPreview: false);
        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderPreviewBitmap(
        int width,
        int height,
        StormPlatform platform,
        ConsoleSkinPalette palette)
    {
        var wb = new WriteableBitmap(new PixelSize(width, height), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var locked = wb.Lock();
        var info = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColor.Parse("#0B0D16"));

        double padX = width * 0.16;
        double padY = height * 0.16;
        var screenRect = new Rect(padX, padY, width - padX * 2, height - padY * 2.25);
        DrawChassis(canvas, width, height, screenRect, platform, palette, nightDimming: false, isPreview: true);
        canvas.Flush();
        return wb;
    }

    private static void DrawChassis(
        SKCanvas canvas,
        int w,
        int h,
        Rect screenRect,
        StormPlatform platform,
        ConsoleSkinPalette p,
        bool nightDimming,
        bool isPreview)
    {
        if (p.DisplayName == "None")
        {
            if (isPreview)
            {
                using var nonePaint = new SKPaint { Color = SKColor.Parse("#334155"), Style = SKPaintStyle.Stroke, StrokeWidth = 2, IsAntialias = true };
                canvas.DrawRoundRect(new SKRoundRect(new SKRect(12, 12, w - 12, h - 12), 10), nonePaint);
                using var txtFont = new SKFont(SKTypeface.Default, 11.5f);
                using var txtPaint = new SKPaint { Color = SKColor.Parse("#E2E8F0"), IsAntialias = true };
                canvas.DrawText(N64Loc.T("SkinNoneUpper"), w * 0.5f, h * 0.54f, SKTextAlign.Center, txtFont, txtPaint);
            }
            return;
        }

        if (!isPreview)
        {
            var (skinBmp, skinCutout) = LoadSkin3DAsset(platform, p, w >= h);
            if (skinBmp != null && skinBmp.Width > 0 && skinBmp.Height > 0)
            {
                var hole = new SKRoundRect(new SKRect((float)screenRect.X, (float)screenRect.Y, (float)screenRect.Right, (float)screenRect.Bottom), 6f, 6f);
                canvas.Save();
                canvas.ClipRoundRect(hole, SKClipOperation.Difference, true);
                DrawNineSliceSkin(canvas, skinBmp, w, h, screenRect, skinCutout, nightDimming);
                canvas.Restore();
                return;
            }
        }

        float sx = (float)screenRect.X;
        float sy = (float)screenRect.Y;
        float sw = (float)screenRect.Width;
        float sh = (float)screenRect.Height;

        float margin = isPreview ? 6f : 12f;
        float bezelPadX = isPreview ? 11f : Math.Clamp(sw * 0.08f, 18f, 52f);
        float bezelPadTop = isPreview ? 9f : Math.Clamp(sh * 0.075f, 15f, 36f);
        float bezelPadBottom = isPreview ? 13f : Math.Clamp(sh * 0.11f, 22f, 44f);

        float extraSide = p.IsArcade ? (isPreview ? 14f : 40f) : (isPreview ? 10f : 32f);
        float shellLeft = Math.Max(margin, sx - bezelPadX - extraSide);
        float shellTop = Math.Max(margin, sy - bezelPadTop - (isPreview ? 6f : 18f));
        float shellRight = Math.Min(w - margin, sx + sw + bezelPadX + extraSide);
        float shellBottom = Math.Min(h - margin, sy + sh + bezelPadBottom + (isPreview ? 16f : 28f));

        float rCorner = p.Form switch
        {
            HardwareShellForm.StandardConsole => isPreview ? 10f : 18f,
            HardwareShellForm.DiskUnit => isPreview ? 12f : 20f,
            HardwareShellForm.Handheld => isPreview ? 16f : 24f,
            HardwareShellForm.ArcadeCabinet => isPreview ? 10f : 16f,
            _ => isPreview ? 14f : 22f,
        };

        var shellRect = new SKRect(shellLeft, shellTop, shellRight, shellBottom);
        var shellRr = new SKRoundRect(shellRect, rCorner, rCorner);

        using (var shadowPaint = new SKPaint
        {
            Color = new SKColor(0, 0, 0, 155),
            MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, isPreview ? 4f : 14f),
            IsAntialias = true
        })
        {
            var shRect = shellRect;
            shRect.Offset(0, isPreview ? 2.5f : 8f);
            canvas.DrawRoundRect(new SKRoundRect(shRect, rCorner, rCorner), shadowPaint);
        }

        using (var bodyPaint = new SKPaint
        {
            IsAntialias = true,
            Shader = SKShader.CreateLinearGradient(
                new SKPoint(shellLeft, shellTop),
                new SKPoint(shellRight, shellBottom),
                p.IsMetallic ? [p.BodyTop, MixColor(p.BodyTop, SKColors.White, 0.22f), p.BodyBottom] : [p.BodyTop, p.BodyBottom],
                (float[]?)null,
                SKShaderTileMode.Clamp)
        })
        {
            canvas.DrawRoundRect(shellRr, bodyPaint);
        }

        if (p.IsTranslucent)
        {
            canvas.Save();
            canvas.ClipRoundRect(shellRr, SKClipOperation.Intersect, true);
            using var pcbFill = new SKPaint { Color = new SKColor(20, 88, 60, 68), IsAntialias = true };
            canvas.DrawRect(new SKRect(shellLeft + 6, shellTop + 6, shellRight - 6, shellBottom - 6), pcbFill);
            canvas.Restore();
        }

        if (p.IsArcade)
        {
            float marqH = isPreview ? 6f : 12f;
            using var marqPaint = new SKPaint { Color = p.AccentColor.WithAlpha(180), IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(new SKRect(shellLeft + 14, shellTop + 4, shellRight - 14, shellTop + 4 + marqH), 3f), marqPaint);
        }

        // 5. Outer 3D Bevel Rim
        using (var rimPaint = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = p.IsNeon ? 2.2f : 1.5f,
            IsAntialias = true,
            Color = p.IsNeon ? p.AccentColor : new SKColor(255, 255, 255, 115)
        })
        {
            var inset = shellRect;
            inset.Inflate(-1.5f, -1.5f);
            canvas.DrawRoundRect(new SKRoundRect(inset, Math.Max(4f, rCorner - 1.5f), Math.Max(4f, rCorner - 1.5f)), rimPaint);
        }

        // 6. Recessed Screen CRT / Monitor Bezel
        var bezelRect = new SKRect(sx - bezelPadX, sy - bezelPadTop, sx + sw + bezelPadX, sy + sh + bezelPadBottom);
        var bezelRr = new SKRoundRect(bezelRect, 12f, 12f);

        using (var bezelPaint = new SKPaint { Color = p.BezelInner, IsAntialias = true })
        {
            canvas.DrawRoundRect(bezelRr, bezelPaint);
        }
        using (var bezelRim = new SKPaint
        {
            Color = p.IsNeon ? p.AccentColor : p.BezelOuter,
            Style = SKPaintStyle.Stroke,
            StrokeWidth = p.Form == HardwareShellForm.Aurora ? 2.2f : 1.5f,
            IsAntialias = true
        })
        {
            canvas.DrawRoundRect(bezelRr, bezelRim);
        }

        // 7. Power LED
        float ledX = bezelRect.Left + (isPreview ? 5.5f : 13f);
        float ledY = bezelRect.Top + bezelRect.Height * 0.34f;
        SKColor ledCol = nightDimming ? p.PowerLedColor.WithAlpha(110) : p.PowerLedColor;

        using (var glowPaint = new SKPaint
        {
            Color = ledCol.WithAlpha(nightDimming ? (byte)55 : (byte)165),
            MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, isPreview ? 2.5f : 6.5f),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(ledX, ledY, isPreview ? 3.2f : 6.5f, glowPaint);
        }
        using (var ledCore = new SKPaint { Color = ledCol, IsAntialias = true })
        {
            canvas.DrawCircle(ledX, ledY, isPreview ? 1.6f : 3.1f, ledCore);
        }

        // 8. Recessed Viewport Cutout / Preview Screen Mockup (zero text on hardware shell)
        var lcdRect = new SKRect(sx, sy, sx + sw, sy + sh);
        if (isPreview)
        {
            using var lcdFill = new SKPaint
            {
                Shader = SKShader.CreateLinearGradient(
                    new SKPoint(lcdRect.Left, lcdRect.Top),
                    new SKPoint(lcdRect.Right, lcdRect.Bottom),
                    [SKColor.Parse("#1E3A5F"), SKColor.Parse("#0F172A")],
                    null,
                    SKShaderTileMode.Clamp),
                IsAntialias = true
            };
            canvas.DrawRect(lcdRect, lcdFill);
        }
        else
        {
            using var lcdCutout = new SKPaint { Color = SKColor.Parse("#05060A"), IsAntialias = false };
            canvas.DrawRect(lcdRect, lcdCutout);
        }

        // 10. Cooling Vent Grille
        if (!isPreview)
        {
            using var spPaint = new SKPaint { Color = new SKColor(0, 0, 0, 145), StrokeWidth = 2.6f, StrokeCap = SKStrokeCap.Round, IsAntialias = true };
            float spX = shellRight - 54f;
            float spY = shellBottom - 22f;
            for (int i = 0; i < 6; i++)
            {
                float ox = i * 7.2f;
                canvas.DrawLine(spX + ox, spY, spX + ox + 5f, spY + 12f, spPaint);
            }
        }

        // 11. Optional Night Dimming Veil
        if (nightDimming && !isPreview)
        {
            using var dimPaint = new SKPaint { Color = new SKColor(4, 6, 12, 105), IsAntialias = true };
            canvas.DrawRoundRect(shellRr, dimPaint);
        }
    }

    private static SKColor MixColor(SKColor a, SKColor b, float t) => new(
        (byte)(a.Red + (b.Red - a.Red) * t),
        (byte)(a.Green + (b.Green - a.Green) * t),
        (byte)(a.Blue + (b.Blue - a.Blue) * t),
        a.Alpha);
}
