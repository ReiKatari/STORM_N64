// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using System.Text.RegularExpressions;
using StormN64.Core.Configuration;
using StormN64.Core.Library;
using StormN64.Core.Native;
using StormN64.Core.Paths;

namespace StormN64.Core.Subsystems;

public static class SgwDirectPlayService
{
    public const long MaxStreamCacheBytes = 1024L * 1024L * 1024L;

    private static readonly Regex s_invalidFileChars = new(@"[\\/:*?""<>|]", RegexOptions.Compiled);

    public static string StreamCacheRoot => Path.Combine(StormN64Paths.CacheDirectory, "sgw_stream_cache");

    public static IReadOnlyList<N64RomRecord> MergeCatalogWithLocalRoms(
        IReadOnlyList<N64RomRecord> localRoms,
        IReadOnlyList<SgwCatalogGame> catalogGames,
        SgwCatalogService catalogService,
        N64AppSettings settings)
    {
        if (!settings.DirectSgwLaunchEnabled || catalogGames.Count == 0)
        {
            return localRoms;
        }

        var merged = new List<N64RomRecord>(localRoms.Count + catalogGames.Count);
        merged.AddRange(localRoms);

        var seenKeys = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var favSet = settings.CloudFavoriteKeys?.ToHashSet(StringComparer.OrdinalIgnoreCase) ?? [];

        foreach (var game in catalogGames)
        {
            if (game.GameId <= 0 || string.IsNullOrWhiteSpace(game.DownloadUrl)) continue;
            string dedupKey = $"{game.Platform}|{game.GameId}|{game.TranslationReleaseId}";
            if (!seenKeys.Add(dedupKey)) continue;

            var status = catalogService.EvaluateGameStatus(game, localRoms, Array.Empty<SgwGameUpdateInfo>());
            if (status != SgwEntryStatus.NotInstalled) continue;

            merged.Add(ProjectCatalogGameToRecord(game, favSet));
        }

        return merged;
    }

    public static N64RomRecord ProjectCatalogGameToRecord(
        SgwCatalogGame game,
        IReadOnlySet<string>? cloudFavoriteKeys = null)
    {
        string virtualPath = $"sgw://game/{game.Platform.ToString().ToLowerInvariant()}/{game.GameId}/{game.TranslationReleaseId}";
        string defaultExt = DefaultExtFor(game.Platform);
        string safeBase = s_invalidFileChars.Replace(game.Title ?? string.Empty, "_").Trim();
        if (string.IsNullOrWhiteSpace(safeBase)) safeBase = $"game_{game.GameId}";
        string fileName = !string.IsNullOrWhiteSpace(game.TranslationFileName)
            ? game.TranslationFileName
            : $"{safeBase}{defaultExt}";

        uint parsedCrc = 0;
        string rawCrc = (game.Crc ?? string.Empty).Trim().Replace("0x", string.Empty, StringComparison.OrdinalIgnoreCase);
        if (!string.IsNullOrWhiteSpace(rawCrc))
        {
            uint.TryParse(rawCrc, NumberStyles.HexNumber, CultureInfo.InvariantCulture, out parsedCrc);
        }

        string regionStr = game.Regions.FirstOrDefault(r => !string.IsNullOrWhiteSpace(r)) ?? "WW";
        if (game.IsRussianTranslation || game.HasTranslation || game.IsStormTeam)
        {
            regionStr = "RUS";
        }

        string ver = !string.IsNullOrWhiteSpace(game.TranslationVersion) ? game.TranslationVersion : game.Version;
        bool isFav = cloudFavoriteKeys != null && cloudFavoriteKeys.Contains(virtualPath);

        return new N64RomRecord
        {
            FilePath = virtualPath,
            FileName = fileName,
            Platform = game.Platform,
            Title = game.Title ?? string.Empty,
            GameCode = !string.IsNullOrWhiteSpace(game.SerialId) ? game.SerialId : (game.CodeName ?? string.Empty),
            Region = regionStr,
            Crc32 = parsedCrc,
            Md5 = game.Md5 ?? string.Empty,
            RomSize = (uint)Math.Clamp(game.FileSizeBytes, 0L, uint.MaxValue),
            HardwareFlags = StormHwFlags.None,
            IsFavorite = isFav,
            IsCloudSgw = true,
            SgwGameId = game.GameId,
            SgwReleaseId = game.TranslationReleaseId,
            SgwDownloadUrl = game.DownloadUrl ?? string.Empty,
            SgwFallbackUrls = game.FallbackDownloadUrls?.ToList() ?? [],
            SgwCoverUrl = game.CoverUrl ?? string.Empty,
            SgwVersion = ver ?? string.Empty,
            SgwIsStormTeam = game.IsStormTeam,
            SgwTranslator = game.EffectiveTranslator ?? string.Empty,
        };
    }

    public static int TrimStreamCache(string cacheRoot, long maxBytes = MaxStreamCacheBytes, string? keepDir = null)
    {
        if (!Directory.Exists(cacheRoot)) return 0;

        static long DirSize(string dir)
        {
            try
            {
                return Directory.EnumerateFiles(dir, "*", SearchOption.AllDirectories)
                    .Sum(f => new FileInfo(f).Length);
            }
            catch { return 0L; }
        }

        var entries = Directory.GetDirectories(cacheRoot)
            .Select(d => new { Path = d, Size = DirSize(d), Modified = Directory.GetLastWriteTimeUtc(d) })
            .ToList();

        long total = entries.Sum(e => e.Size);
        if (total <= maxBytes) return 0;

        string? keepFull = string.IsNullOrWhiteSpace(keepDir) ? null : Path.GetFullPath(keepDir);
        int deleted = 0;
        foreach (var victim in entries.OrderBy(e => e.Modified))
        {
            if (total <= maxBytes) break;
            if (keepFull != null && string.Equals(Path.GetFullPath(victim.Path), keepFull, StringComparison.OrdinalIgnoreCase))
            {
                continue;
            }
            try
            {
                Directory.Delete(victim.Path, recursive: true);
                total -= victim.Size;
                deleted++;
            }
            catch { }
        }
        return deleted;
    }

    public static async Task<SgwDownloadResult> StreamAndMaterializeCloudRomAsync(
        N64RomRecord cloudRom,
        SgwCatalogService catalogService,
        N64RomLibrary library,
        IProgress<SgwDownloadProgress>? progress = null,
        CancellationToken ct = default)
    {
        string root = StreamCacheRoot;
        Directory.CreateDirectory(root);
        string gameDir = Path.Combine(root, $"{(int)cloudRom.Platform}_{cloudRom.SgwGameId}_{cloudRom.SgwReleaseId}");
        Directory.CreateDirectory(gameDir);

        string? existing = Directory.EnumerateFiles(gameDir)
            .FirstOrDefault(f => !f.EndsWith(".tmp", StringComparison.OrdinalIgnoreCase) &&
                                 !f.EndsWith(".part", StringComparison.OrdinalIgnoreCase) &&
                                 N64RomLibrary.IsSupportedRomExtension(f) &&
                                 new FileInfo(f).Length >= 512);
        if (existing != null)
        {
            try
            {
                File.SetLastWriteTimeUtc(existing, DateTime.UtcNow);
                Directory.SetLastWriteTimeUtc(gameDir, DateTime.UtcNow);
            }
            catch { }
            return new SgwDownloadResult(true, cloudRom, existing, null, 200);
        }

        var game = new SgwCatalogGame
        {
            GameId = cloudRom.SgwGameId,
            Platform = cloudRom.Platform,
            Title = cloudRom.GetDisplayTitle(),
            Version = cloudRom.SgwVersion,
            FileSizeBytes = cloudRom.RomSize,
            CoverUrl = cloudRom.SgwCoverUrl,
            DownloadUrl = cloudRom.SgwDownloadUrl,
            FallbackDownloadUrls = cloudRom.SgwFallbackUrls.ToList(),
            TranslationReleaseId = cloudRom.SgwReleaseId,
            TranslationFileName = cloudRom.FileName,
            IsStormTeam = cloudRom.SgwIsStormTeam,
            TranslatorTeam = cloudRom.SgwTranslator,
            IsTranslationRelease = cloudRom.SgwReleaseId > 0 || !string.IsNullOrWhiteSpace(cloudRom.SgwTranslator),
            HasTranslation = cloudRom.SgwReleaseId > 0 || !string.IsNullOrWhiteSpace(cloudRom.SgwTranslator),
        };

        var res = await catalogService.DownloadToCacheDirectoryAsync(game, gameDir, library, progress, ct).ConfigureAwait(false);
        if (res.Success)
        {
            try { Directory.SetLastWriteTimeUtc(gameDir, DateTime.UtcNow); } catch { }
            TrimStreamCache(root, MaxStreamCacheBytes, gameDir);
        }
        return res;
    }

    private static string DefaultExtFor(StormPlatform platform) => platform switch
    {
        StormPlatform.N64DD => ".ndd",
        StormPlatform.Ique => ".z64",
        StormPlatform.Aleck64 => ".z64",
        _ => ".z64",
    };
}
