// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using System.IO.Compression;
using System.Text;
using System.Text.Json;
using System.Text.RegularExpressions;
using SkiaSharp;
using StormN64.Core.Paths;

namespace StormN64.UI.Views.Emulation;

/// <summary>
/// Universal RetroArch (.slangp / .glslp / .slang / .glsl / .zip) shader preset loader & GPU SkSL transpiler for Windows.
/// Supports dot.glsl, LCD grid, CRT aperture, LUT textures, and multi-pass filter chains via SkiaSharp SKRuntimeEffect.
/// </summary>
public static partial class RetroArchSkslShaderEngine
{
    public sealed record ShaderPassSpec(
        string Path,
        bool FilterLinear,
        string ScaleTypeX,
        string ScaleTypeY,
        float ScaleX,
        float ScaleY,
        SKRuntimeEffect? Effect,
        Dictionary<string, float> Params,
        Dictionary<string, SKImage> Luts);

    private sealed record CachedPreset(
        DateTime LastWriteUtc,
        List<ShaderPassSpec> Passes);

    private static readonly object s_cacheLock = new();
    private static readonly Dictionary<string, CachedPreset> s_presetCache = new(StringComparer.OrdinalIgnoreCase);

    public static string CustomShadersDirectory
    {
        get
        {
            string dir = Path.Combine(StormN64Paths.RootDirectory, "shaders", "custom");
            Directory.CreateDirectory(dir);
            return dir;
        }
    }

    public sealed record DiscoveredShaderEntry(
        string Id,
        string Name,
        string Category,
        string FullPath,
        bool IsCustom);

    private static readonly HashSet<string> s_builtinFilterDuplicateStems = new(StringComparer.OrdinalIgnoreCase)
    {
        "nearest",
        "bilinear",
        "sharp-bilinear",
        "crt-scanlines",
        "fsr1-easu-rcas",
        "fsr3-temporal-rcas",
        "xbrz-smooth",
    };

    public static string NormalizeShaderPath(string? path)
    {
        if (string.IsNullOrWhiteSpace(path)) return string.Empty;
        string trimmed = path.Trim();
        try
        {
            return Path.GetFullPath(trimmed).Replace('\\', '/');
        }
        catch
        {
            return trimmed.Replace('\\', '/');
        }
    }

    public static List<DiscoveredShaderEntry> DiscoverCatalogShaders()
    {
        var dirs = new[]
        {
            Path.Combine(AppContext.BaseDirectory, "shaders"),
            Path.Combine(AppContext.BaseDirectory, "assets", "shaders"),
            @"F:\STORM N64\windows\assets\shaders",
        };
        var results = new List<DiscoveredShaderEntry>();
        var seenIds = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var seenPaths = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var seenStems = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

        string? shaderBase = dirs.FirstOrDefault(Directory.Exists);
        if (shaderBase != null)
        {
            string catPath = Path.Combine(shaderBase, "shaders_catalog.json");
            if (File.Exists(catPath))
            {
                try
                {
                    using var doc = JsonDocument.Parse(File.ReadAllText(catPath));
                    if (doc.RootElement.ValueKind == JsonValueKind.Array)
                    {
                        foreach (var el in doc.RootElement.EnumerateArray())
                        {
                            string id = el.TryGetProperty("id", out var idEl) ? (idEl.GetString() ?? string.Empty) : string.Empty;
                            string name = el.TryGetProperty("name", out var nmEl) ? (nmEl.GetString() ?? string.Empty) : string.Empty;
                            string group = el.TryGetProperty("group", out var grEl) ? (grEl.GetString() ?? "pixel")
                                : (el.TryGetProperty("category", out var ctEl) ? (ctEl.GetString() ?? "pixel") : "pixel");
                            string fallback = el.TryGetProperty("slangpFallback", out var fbEl) ? (fbEl.GetString() ?? string.Empty) : string.Empty;
                            string preset = el.TryGetProperty("presetPath", out var prEl) ? (prEl.GetString() ?? string.Empty) : string.Empty;
                            string rel = !string.IsNullOrWhiteSpace(fallback) ? fallback : preset;
                            if (string.IsNullOrWhiteSpace(rel)) continue;

                            string full = Path.GetFullPath(Path.Combine(shaderBase, rel.Replace('/', Path.DirectorySeparatorChar)));
                            if (!File.Exists(full)) continue;
                            string normPath = NormalizeShaderPath(full);
                            string stem = Path.GetFileNameWithoutExtension(full);
                            if (s_builtinFilterDuplicateStems.Contains(stem)) continue;
                            if (string.IsNullOrWhiteSpace(id)) id = rel;
                            if (!seenIds.Add(id) || !seenPaths.Add(normPath) || !seenStems.Add(stem)) continue;

                            string mappedCat = group.ToLowerInvariant() switch
                            {
                                var g when g.Contains("handheld") || g.Contains("lcd") => "handheld",
                                var g when g.Contains("crt") => "crt",
                                var g when g.Contains("upscale") || g.Contains("fsr") || g.Contains("aa") => "upscale",
                                var g when g.Contains("analog") || g.Contains("color") || g.Contains("fx") => "analog",
                                _ => "pixel",
                            };
                            results.Add(new DiscoveredShaderEntry(id, string.IsNullOrWhiteSpace(name) ? stem : name, mappedCat, full, false));
                        }
                    }
                }
                catch
                {
                }
            }
        }

        if (Directory.Exists(CustomShadersDirectory))
        {
            foreach (var ext in new[] { "*.slangp", "*.glslp", "*.glsl" })
            {
                foreach (var f in Directory.EnumerateFiles(CustomShadersDirectory, ext, SearchOption.AllDirectories).OrderBy(p => p, StringComparer.OrdinalIgnoreCase))
                {
                    string normPath = NormalizeShaderPath(f);
                    if (!seenPaths.Add(normPath)) continue;
                    string relId = "custom:" + Path.GetRelativePath(CustomShadersDirectory, f).Replace('\\', '/');
                    if (!seenIds.Add(relId)) continue;
                    results.Add(new DiscoveredShaderEntry(relId, Path.GetFileNameWithoutExtension(f), "custom", f, true));
                }
            }
        }

        return results;
    }

    public static List<string> DiscoverAllShaders()
    {
        var dirs = new[]
        {
            Path.Combine(AppContext.BaseDirectory, "shaders"),
            Path.Combine(AppContext.BaseDirectory, "assets", "shaders"),
            @"F:\STORM N64\windows\assets\shaders",
            CustomShadersDirectory,
        };

        var found = new List<string>();
        var seenStems = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var seenPaths = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

        foreach (var d in dirs)
        {
            if (!Directory.Exists(d)) continue;
            bool isCustom = string.Equals(d, CustomShadersDirectory, StringComparison.OrdinalIgnoreCase);
            var opt = SearchOption.AllDirectories;
            foreach (var ext in new[] { "*.slangp", "*.glslp" })
            {
                foreach (var f in Directory.EnumerateFiles(d, ext, opt).OrderBy(p => p, StringComparer.OrdinalIgnoreCase))
                {
                    string normPath = NormalizeShaderPath(f);
                    string stem = Path.GetFileNameWithoutExtension(f);
                    if (!seenPaths.Add(normPath)) continue;
                    if (!isCustom && (s_builtinFilterDuplicateStems.Contains(stem) || !seenStems.Add(stem))) continue;
                    found.Add(f);
                }
            }
            foreach (var f in Directory.EnumerateFiles(d, "*.glsl", opt).OrderBy(p => p, StringComparer.OrdinalIgnoreCase))
            {
                string normPath = NormalizeShaderPath(f);
                string stem = Path.GetFileNameWithoutExtension(f);
                if (!seenPaths.Add(normPath)) continue;
                if (!isCustom && (s_builtinFilterDuplicateStems.Contains(stem) || !seenStems.Add(stem))) continue;
                found.Add(f);
            }
        }
        return found;
    }

    public static string? ImportCustomShader(string sourcePath)
    {
        if (string.IsNullOrWhiteSpace(sourcePath) || !File.Exists(sourcePath)) return null;
        try
        {
            string ext = Path.GetExtension(sourcePath).ToLowerInvariant();
            if (ext == ".zip")
            {
                string baseName = Path.GetFileNameWithoutExtension(sourcePath);
                string packDir = Path.Combine(CustomShadersDirectory, StormN64Paths.SanitizeFileKey(baseName));
                Directory.CreateDirectory(packDir);
                ZipFile.ExtractToDirectory(sourcePath, packDir, overwriteFiles: true);
                return Directory.EnumerateFiles(packDir, "*.slangp", SearchOption.AllDirectories)
                    .Concat(Directory.EnumerateFiles(packDir, "*.glslp", SearchOption.AllDirectories))
                    .Concat(Directory.EnumerateFiles(packDir, "*.slang", SearchOption.AllDirectories))
                    .Concat(Directory.EnumerateFiles(packDir, "*.glsl", SearchOption.AllDirectories))
                    .FirstOrDefault();
            }

            string dst = Path.Combine(CustomShadersDirectory, Path.GetFileName(sourcePath));
            File.Copy(sourcePath, dst, overwrite: true);
            return dst;
        }
        catch
        {
            return null;
        }
    }

    public static bool TryRenderPreset(
        SKCanvas targetCanvas,
        GRContext? gr,
        SKImage sourceImage,
        int origW,
        int origH,
        int outW,
        int outH,
        SKRect dstRect,
        long frameCount,
        string? shaderPath)
    {
        if (string.IsNullOrWhiteSpace(shaderPath) || !File.Exists(shaderPath)) return false;

        var preset = GetOrCompilePreset(shaderPath);
        if (preset == null || preset.Passes.Count == 0) return false;
        if (preset.Passes.Any(p => p.Effect == null)) return false;

        SKImage curr = sourceImage;
        var ownedImages = new List<SKImage>();

        try
        {
            for (int i = 0; i < preset.Passes.Count; i++)
            {
                var pass = preset.Passes[i];
                bool isLast = i == preset.Passes.Count - 1;
                int passOutW = isLast ? outW : ComputePassDim(curr.Width, origW, outW, pass.ScaleTypeX, pass.ScaleX);
                int passOutH = isLast ? outH : ComputePassDim(curr.Height, origH, outH, pass.ScaleTypeY, pass.ScaleY);

                var sampling = pass.FilterLinear ? new SKSamplingOptions(SKFilterMode.Linear) : new SKSamplingOptions(SKFilterMode.Nearest);
                using var srcShader = curr.ToShader(SKShaderTileMode.Clamp, SKShaderTileMode.Clamp, sampling);
                using var origShader = sourceImage.ToShader(SKShaderTileMode.Clamp, SKShaderTileMode.Clamp, sampling);

                var uniforms = new SKRuntimeEffectUniforms(pass.Effect!)
                {
                    ["SourceSize"] = new float[] { curr.Width, curr.Height, 1f / Math.Max(1, curr.Width), 1f / Math.Max(1, curr.Height) },
                    ["OriginalSize"] = new float[] { origW, origH, 1f / Math.Max(1, origW), 1f / Math.Max(1, origH) },
                    ["OutputSize"] = new float[]
                    {
                        isLast ? dstRect.Width : passOutW,
                        isLast ? dstRect.Height : passOutH,
                        1f / Math.Max(1f, isLast ? dstRect.Width : passOutW),
                        1f / Math.Max(1f, isLast ? dstRect.Height : passOutH)
                    },
                    ["FrameCount"] = (float)(frameCount & 0xFFFFF),
                };

                var children = new SKRuntimeEffectChildren(pass.Effect!)
                {
                    ["uSource"] = srcShader,
                    ["uOriginal"] = origShader,
                };
                var lutShaders = new List<SKShader>();
                try
                {
                    foreach (var kv in pass.Luts)
                    {
                        var ls = kv.Value.ToShader(SKShaderTileMode.Clamp, SKShaderTileMode.Clamp, new SKSamplingOptions(SKFilterMode.Linear));
                        lutShaders.Add(ls);
                        children[kv.Key] = ls;
                    }

                    using var effShader = pass.Effect!.ToShader(uniforms, children);
                    if (effShader == null) return false;

                    if (isLast)
                    {
                        using var paint = new SKPaint { Shader = effShader };
                        targetCanvas.Save();
                        targetCanvas.Translate(dstRect.Left, dstRect.Top);
                        targetCanvas.DrawRect(SKRect.Create(0, 0, dstRect.Width, dstRect.Height), paint);
                        targetCanvas.Restore();
                        return true;
                    }
                    else
                    {
                        var info = new SKImageInfo(Math.Max(1, passOutW), Math.Max(1, passOutH), SKColorType.Bgra8888, SKAlphaType.Premul);
                        using var surf = gr != null ? SKSurface.Create(gr, false, info) : SKSurface.Create(info);
                        if (surf == null) return false;
                        using var paint = new SKPaint { Shader = effShader };
                        surf.Canvas.Clear(SKColors.Black);
                        surf.Canvas.DrawRect(SKRect.Create(0, 0, passOutW, passOutH), paint);
                        var snap = surf.Snapshot();
                        if (snap == null) return false;
                        ownedImages.Add(snap);
                        curr = snap;
                    }
                }
                finally
                {
                    foreach (var ls in lutShaders) ls.Dispose();
                    children.Dispose();
                    uniforms.Dispose();
                }
            }
            return false;
        }
        finally
        {
            foreach (var img in ownedImages) img.Dispose();
        }
    }

    private static int ComputePassDim(int srcDim, int origDim, int outDim, string scaleType, float scale)
    {
        return scaleType.ToLowerInvariant() switch
        {
            "viewport" => Math.Clamp((int)Math.Round(outDim * scale), 1, 3840),
            "absolute" => Math.Clamp((int)Math.Round(scale), 1, 3840),
            "original" => Math.Clamp((int)Math.Round(origDim * scale), 1, 3840),
            _ => Math.Clamp((int)Math.Round(srcDim * scale), 1, 3840),
        };
    }

    private static CachedPreset? GetOrCompilePreset(string shaderPath)
    {
        DateTime mtime = File.GetLastWriteTimeUtc(shaderPath);
        lock (s_cacheLock)
        {
            if (s_presetCache.TryGetValue(shaderPath, out var cached) && cached.LastWriteUtc == mtime)
            {
                return cached;
            }
        }

        var compiled = LoadAndCompilePreset(shaderPath, mtime);
        lock (s_cacheLock)
        {
            if (compiled != null)
            {
                s_presetCache[shaderPath] = compiled;
            }
        }
        return compiled;
    }

    private static CachedPreset? LoadAndCompilePreset(string shaderPath, DateTime mtime)
    {
        try
        {
            string ext = Path.GetExtension(shaderPath).ToLowerInvariant();
            string baseDir = Path.GetDirectoryName(shaderPath) ?? AppContext.BaseDirectory;
            var passes = new List<ShaderPassSpec>();

            if (ext is ".slang" or ".glsl")
            {
                var eff = CompileFragmentToSksl(File.ReadAllText(shaderPath), new Dictionary<string, float>(), new Dictionary<string, SKImage>(), out _);
                passes.Add(new ShaderPassSpec(shaderPath, false, "viewport", "viewport", 1f, 1f, eff, [], []));
                return new CachedPreset(mtime, passes);
            }

            var kv = ParsePresetIni(File.ReadAllLines(shaderPath));
            if (!kv.TryGetValue("shaders", out string? countStr) || !int.TryParse(countStr, out int count) || count <= 0)
            {
                return null;
            }

            var presetParams = new Dictionary<string, float>(StringComparer.Ordinal);
            foreach (var pair in kv)
            {
                if (float.TryParse(pair.Value, NumberStyles.Float, CultureInfo.InvariantCulture, out float fv))
                {
                    presetParams[pair.Key] = fv;
                }
            }

            var luts = new Dictionary<string, SKImage>(StringComparer.Ordinal);
            if (kv.TryGetValue("textures", out string? texList))
            {
                foreach (string texName in texList.Split(';', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
                {
                    if (kv.TryGetValue(texName, out string? relTex))
                    {
                        string lutPath = Path.GetFullPath(Path.Combine(baseDir, relTex.Replace('/', Path.DirectorySeparatorChar)));
                        if (File.Exists(lutPath))
                        {
                            using var bmp = SKBitmap.Decode(lutPath);
                            if (bmp != null)
                            {
                                var img = SKImage.FromBitmap(bmp);
                                if (img != null) luts[texName] = img;
                            }
                        }
                    }
                }
            }

            for (int i = 0; i < count; i++)
            {
                if (!kv.TryGetValue($"shader{i}", out string? relPass)) return null;
                string passPath = Path.GetFullPath(Path.Combine(baseDir, relPass.Replace('/', Path.DirectorySeparatorChar)));
                if (!File.Exists(passPath)) return null;

                bool lin = kv.TryGetValue($"filter_linear{i}", out string? ls) && ls.Equals("true", StringComparison.OrdinalIgnoreCase);
                string st = kv.TryGetValue($"scale_type{i}", out string? stv) ? stv : "source";
                string stx = kv.TryGetValue($"scale_type_x{i}", out string? stxv) ? stxv : st;
                string sty = kv.TryGetValue($"scale_type_y{i}", out string? styv) ? styv : st;
                float sx = kv.TryGetValue($"scale_x{i}", out string? sxv) && float.TryParse(sxv, NumberStyles.Float, CultureInfo.InvariantCulture, out float px) ? px
                         : (kv.TryGetValue($"scale{i}", out string? sv) && float.TryParse(sv, NumberStyles.Float, CultureInfo.InvariantCulture, out float ps) ? ps : 1f);
                float sy = kv.TryGetValue($"scale_y{i}", out string? syv) && float.TryParse(syv, NumberStyles.Float, CultureInfo.InvariantCulture, out float py) ? py
                         : (kv.TryGetValue($"scale{i}", out string? sv2) && float.TryParse(sv2, NumberStyles.Float, CultureInfo.InvariantCulture, out float ps2) ? ps2 : 1f);

                var eff = CompileFragmentToSksl(File.ReadAllText(passPath), presetParams, luts, out _);
                passes.Add(new ShaderPassSpec(passPath, lin, stx, sty, sx, sy, eff, presetParams, luts));
            }

            return new CachedPreset(mtime, passes);
        }
        catch
        {
            return null;
        }
    }

    private static Dictionary<string, string> ParsePresetIni(string[] lines)
    {
        var map = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
        foreach (string raw in lines)
        {
            string line = raw.Trim();
            if (line.Length == 0 || line.StartsWith('#') || line.StartsWith("//")) continue;
            int eq = line.IndexOf('=');
            if (eq <= 0) continue;
            string k = line[..eq].Trim();
            string v = line[(eq + 1)..].Trim();
            int hash = v.IndexOf('#');
            if (hash >= 0 && !v.StartsWith('"')) v = v[..hash].Trim();
            v = v.Trim().Trim('"');
            map[k] = v;
        }
        return map;
    }

    public static SKRuntimeEffect? CompileFragmentToSksl(
        string rawSource,
        Dictionary<string, float> overrides,
        Dictionary<string, SKImage> luts,
        out string errorMsg)
    {
        errorMsg = string.Empty;
        string normalized = rawSource.Replace("\r\n", "\n");

        // Collect #pragma parameter defaults
        var paramDefaults = new Dictionary<string, string>(StringComparer.Ordinal);
        foreach (Match m in PragmaParamRegex().Matches(normalized))
        {
            string pName = m.Groups[1].Value;
            string defVal = overrides.TryGetValue(pName, out float ov)
                ? ov.ToString("0.0#####", CultureInfo.InvariantCulture)
                : EnsureFloatLiteral(m.Groups[2].Value);
            paramDefaults[pName] = defVal;
        }

        // Extract fragment block (supports both Slang '#pragma stage fragment' and GLSL '#if VERTEX ... #elif FRAGMENT ...')
        string fragBlock = ExtractFragmentSection(normalized);

        // Strip GLSL/Slang declarations not used directly in SkSL
        var cleanLines = new List<string>();
        int paramDepth = 0;
        bool skipElse = false;
        foreach (string rawLine in fragBlock.Split('\n'))
        {
            string t = rawLine.Trim();
            if (t.StartsWith("#version") ||
                t.StartsWith("#extension") ||
                t.StartsWith("#pragma") ||
                t.StartsWith("precision ") ||
                t.StartsWith("layout(") ||
                t.StartsWith("attribute ") ||
                t.StartsWith("varying ") ||
                t.StartsWith("COMPAT_VARYING ") ||
                t.StartsWith("uniform ") ||
                t.StartsWith("#define COMPAT_") ||
                t.StartsWith("#define texture"))
            {
                continue;
            }
            if (t == "#ifdef PARAMETER_UNIFORM")
            {
                paramDepth++;
                skipElse = false;
                continue;
            }
            if (paramDepth > 0 && t == "#else")
            {
                skipElse = true;
                continue;
            }
            if (paramDepth > 0 && t == "#endif")
            {
                paramDepth--;
                skipElse = false;
                continue;
            }
            if (skipElse) continue;
            if (t.StartsWith("#if") || t.StartsWith("#else") || t.StartsWith("#endif") || t.StartsWith("#define MVPMatrix") || t.StartsWith("#define Frame") || t.StartsWith("#define OutputSize") || t.StartsWith("#define TextureSize") || t.StartsWith("#define InputSize"))
            {
                continue;
            }
            cleanLines.Add(rawLine);
        }

        string code = string.Join("\n", cleanLines);

        // Replace #pragma parameter tokens with their concrete float constants (or overrides)
        foreach (var p in paramDefaults)
        {
            code = Regex.Replace(code, $@"\bparams\.{Regex.Escape(p.Key)}\b", p.Value);
            code = Regex.Replace(code, $@"\b{Regex.Escape(p.Key)}\b", p.Value);
        }

        code = code
            .Replace("params.SourceSize", "SourceSize")
            .Replace("params.OriginalSize", "OriginalSize")
            .Replace("params.OutputSize", "OutputSize")
            .Replace("params.FrameCount", "FrameCount")
            .Replace("TextureSize", "SourceSize.xy")
            .Replace("InputSize", "SourceSize.xy")
            .Replace("OrigTextureSize", "OriginalSize.xy")
            .Replace("gl_FragCoord", "float4(fragCoord, 0.0, 1.0)")
            .Replace("COMPAT_PRECISION", "");

        // Vector & matrix type translations GLSL -> SkSL
        code = Regex.Replace(code, @"\bvec([234])\b", "float$1");
        code = Regex.Replace(code, @"\bivec([234])\b", "int$1");
        code = Regex.Replace(code, @"\buvec([234])\b", "int$1");
        code = Regex.Replace(code, @"\buint\b", "float");
        code = Regex.Replace(code, @"\bmat2\b", "float2x2");
        code = Regex.Replace(code, @"\bmat3\b", "float3x3");
        code = Regex.Replace(code, @"\bmat4\b", "float4x4");

        // Replace texture()/texture2D()/COMPAT_TEXTURE() with balanced paren parsing -> uSource.eval(...)
        code = RewriteTextureCalls(code, luts);

        // Convert void main() -> half4 main(float2 fragCoord) with vTexCoord / TEX0 / pixel_no initialized
        code = Regex.Replace(
            code,
            @"void\s+main\s*\(\s*(?:void)?\s*\)\s*\{",
            "half4 main(float2 fragCoord) {\n    float2 vTexCoord = fragCoord * OutputSize.zw;\n    float2 TEX0 = vTexCoord;\n    float2 pixel_no = vTexCoord * SourceSize.xy;\n");

        // Replace 'FragColor = <expr>;' and 'gl_FragColor = <expr>;' -> 'return half4(<expr>);'
        code = Regex.Replace(code, @"\b(?:FragColor|gl_FragColor)\s*=\s*([^;]+);\s*return;", "return half4($1);");
        code = Regex.Replace(code, @"\b(?:FragColor|gl_FragColor)\s*=\s*([^;]+);", "return half4($1);");

        var header = new StringBuilder();
        header.AppendLine("uniform shader uSource;");
        header.AppendLine("uniform shader uOriginal;");
        foreach (var lut in luts)
        {
            header.AppendLine($"uniform shader {lut.Key};");
        }
        header.AppendLine("uniform float4 SourceSize;");
        header.AppendLine("uniform float4 OriginalSize;");
        header.AppendLine("uniform float4 OutputSize;");
        header.AppendLine("uniform float FrameCount;");
        header.AppendLine();
        header.Append(code);

        return SKRuntimeEffect.CreateShader(header.ToString(), out errorMsg);
    }

    private static string ExtractFragmentSection(string src)
    {
        int slangFrag = src.IndexOf("#pragma stage fragment", StringComparison.Ordinal);
        if (slangFrag >= 0)
        {
            return src[(slangFrag + "#pragma stage fragment".Length)..];
        }

        // GLSL #if defined(VERTEX) ... #elif defined(FRAGMENT) ... #endif
        var sb = new StringBuilder();
        int sec = 0; // 0=common, 1=vertex, 2=frag
        int secDepth = -1;
        int depth = 0;
        foreach (string line in src.Split('\n'))
        {
            string t = line.Trim();
            if (t.StartsWith("#if"))
            {
                if (sec == 0 && (t.Contains("defined(VERTEX)") || t == "#ifdef VERTEX")) { sec = 1; secDepth = depth++; continue; }
                if (sec == 0 && (t.Contains("defined(FRAGMENT)") || t == "#ifdef FRAGMENT")) { sec = 2; secDepth = depth++; continue; }
                depth++;
            }
            else if (t.StartsWith("#elif") && depth - 1 == secDepth)
            {
                if (t.Contains("FRAGMENT")) { sec = 2; continue; }
                if (t.Contains("VERTEX")) { sec = 1; continue; }
            }
            else if (t.StartsWith("#else") && depth - 1 == secDepth && sec != 0)
            {
                sec = sec == 1 ? 2 : 1;
                continue;
            }
            else if (t.StartsWith("#endif"))
            {
                depth = Math.Max(0, depth - 1);
                if (sec != 0 && depth == secDepth) { sec = 0; secDepth = -1; continue; }
            }

            if (sec != 1) sb.AppendLine(line);
        }
        return sb.ToString();
    }

    private static string RewriteTextureCalls(string code, Dictionary<string, SKImage> luts)
    {
        var callPattern = TextureCallRegex();
        var sb = new StringBuilder(code.Length);
        int cursor = 0;

        while (cursor < code.Length)
        {
            var m = callPattern.Match(code, cursor);
            if (!m.Success)
            {
                sb.Append(code, cursor, code.Length - cursor);
                break;
            }

            sb.Append(code, cursor, m.Index - cursor);
            int argStart = m.Index + m.Length;
            int depth = 1;
            int commaIdx = -1;
            int endIdx = argStart;
            while (endIdx < code.Length && depth > 0)
            {
                char ch = code[endIdx];
                if (ch == '(') depth++;
                else if (ch == ')') depth--;
                else if (ch == ',' && depth == 1 && commaIdx < 0) commaIdx = endIdx;
                endIdx++;
            }

            if (depth != 0 || commaIdx < 0)
            {
                sb.Append(code, m.Index, m.Length);
                cursor = argStart;
                continue;
            }

            string sampler = code[argStart..commaIdx].Trim();
            string uvExpr = code[(commaIdx + 1)..(endIdx - 1)].Trim();

            string mapped = sampler switch
            {
                "Original" or "OrigTexture" => $"uOriginal.eval(({uvExpr}) * OriginalSize.xy)",
                _ when luts.TryGetValue(sampler, out var lutImg) =>
                    $"{sampler}.eval(({uvExpr}) * float2({lutImg.Width}.0, {lutImg.Height}.0))",
                _ => $"uSource.eval(({uvExpr}) * SourceSize.xy)",
            };

            sb.Append(mapped);
            cursor = endIdx;
        }
        return sb.ToString();
    }

    private static string EnsureFloatLiteral(string raw)
    {
        string s = raw.Trim();
        return s.Contains('.') ? s : $"{s}.0";
    }

    [GeneratedRegex(@"^\s*#pragma\s+parameter\s+([A-Za-z_][A-Za-z0-9_]*)\s+""[^""]*""\s+([^\s]+)", RegexOptions.Multiline)]
    private static partial Regex PragmaParamRegex();

    [GeneratedRegex(@"\b(?:COMPAT_TEXTURE|texture2D|texture)\s*\(")]
    private static partial Regex TextureCallRegex();
}
