// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using System.IO.Compression;
using System.Net;
using System.Net.Http.Headers;
using System.Net.Sockets;
using System.Text;
using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using StormN64.Core.Configuration;
using StormN64.Core.Library;
using StormN64.Core.Localization;
using StormN64.Core.Native;
using StormN64.Core.Paths;

namespace StormN64.Core.Subsystems;

public enum SgwUpdateKind
{
    VersionUpdate = 0,
    TranslationAvailable = 1,
    TranslationUpdate = 2,
}

public enum SgwEntryStatus
{
    NotInstalled = 0,
    Installed = 1,
    UpdateAvailable = 2,
}

public sealed class SgwCatalogGame
{
    public int GameId { get; set; }
    public int PlatformId { get; set; }
    public StormPlatform Platform { get; set; } = StormPlatform.N64;
    public string PlatformName { get; set; } = "N64";
    public string Title { get; set; } = string.Empty;
    public string OriginalTitle { get; set; } = string.Empty;
    public string FinalTitle { get; set; } = string.Empty;
    public string Version { get; set; } = string.Empty;
    public string InternalBuild { get; set; } = string.Empty;
    public long FileSizeBytes { get; set; }
    public string SizeText { get; set; } = string.Empty;
    public bool FileExists { get; set; } = true;
    public List<string> TextLangs { get; set; } = [];
    public List<string> Regions { get; set; } = [];
    public string CodeName { get; set; } = string.Empty;
    public string SerialId { get; set; } = string.Empty;
    public string CoverUrl { get; set; } = string.Empty;
    public string Description { get; set; } = string.Empty;
    public string Changelog { get; set; } = string.Empty;
    public string Fixes { get; set; } = string.Empty;
    public bool HasRetroAchievements { get; set; }
    public int Downloads { get; set; }
    public double AverageRating { get; set; }
    public string Md5 { get; set; } = string.Empty;
    public string Crc { get; set; } = string.Empty;
    public string ChdSha1 { get; set; } = string.Empty;
    public bool IsInMainCatalog { get; set; }
    public bool IsTranslationRelease { get; set; }
    public bool HasTranslation { get; set; }
    public bool HasMods { get; set; }
    public bool IsStormTeam { get; set; }
    public int TranslationReleaseId { get; set; }
    public string TranslationAuthor { get; set; } = string.Empty;
    public string TranslatorTeam { get; set; } = string.Empty;
    public string TranslationVersion { get; set; } = string.Empty;
    public string TranslationType { get; set; } = string.Empty;
    public int? TranslationProgress { get; set; }
    public string TranslationNotes { get; set; } = string.Empty;
    public string TranslationFileName { get; set; } = string.Empty;
    public string TranslationFileUrl { get; set; } = string.Empty;
    public string DownloadUrl { get; set; } = string.Empty;
    public List<string> FallbackDownloadUrls { get; set; } = [];
    public string BaseHost { get; set; } = SgwCatalogService.PrimaryHost;
    public bool IsRussianTranslation { get; set; }
    public string CreatedAt { get; set; } = string.Empty;

    [JsonIgnore]
    public string CleanVersion => SgwCatalogService.NormalizeBaseGameVersion(Version);

    [JsonIgnore]
    public string CleanTranslationVersion => SgwCatalogService.StripVersionPrefix(TranslationVersion);

    [JsonIgnore]
    public string EffectiveTranslator => !string.IsNullOrWhiteSpace(TranslatorTeam) ? TranslatorTeam : TranslationAuthor;

    [JsonIgnore]
    public string DisplayTranslationType => SgwCatalogService.FormatTranslationType(TranslationType);

    [JsonIgnore]
    public string DisplaySize => SgwCatalogService.FormatSize(FileSizeBytes, SizeText);
}

public sealed record SgwGameUpdateInfo(
    N64RomRecord LocalRom,
    SgwCatalogGame RemoteGame,
    SgwUpdateKind Kind,
    string LocalVersion,
    string RemoteVersion,
    string Summary
);

public sealed record SgwRomUpdateCandidate(
    N64RomRecord LocalRom,
    SgwCatalogGame RemoteGame,
    SgwUpdateKind Kind,
    string LocalVersion,
    string RemoteVersion,
    string Summary
);

public sealed class SgwInstalledMeta
{
    public string FilePath { get; set; } = string.Empty;
    public string FileName { get; set; } = string.Empty;
    public int GameId { get; set; }
    public int ReleaseId { get; set; }
    public StormPlatform Platform { get; set; } = StormPlatform.N64;
    public string Version { get; set; } = string.Empty;
    public string TranslationVersion { get; set; } = string.Empty;
    public List<string> Regions { get; set; } = [];
    public bool IsTranslated { get; set; }
    public bool IsStormTeam { get; set; }
    public string TranslatorTeam { get; set; } = string.Empty;
    public string InternalBuild { get; set; } = string.Empty;
    public string Md5 { get; set; } = string.Empty;
    public string Crc32 { get; set; } = string.Empty;
    public DateTime InstalledAtUtc { get; set; } = DateTime.UtcNow;

    [JsonIgnore]
    public bool IsTranslation
    {
        get => IsTranslated;
        set => IsTranslated = value;
    }

    [JsonIgnore]
    public string Crc
    {
        get => Crc32;
        set => Crc32 = value;
    }
}

public sealed record SgwDownloadProgress(
    long DownloadedBytes,
    long TotalBytes,
    double SpeedMbPerSec,
    string StatusText
);

public sealed record SgwDownloadResult(
    bool Success,
    N64RomRecord? NewRecord,
    string FinalFilePath,
    string? ErrorMessage = null,
    int? HttpStatusCode = null
);

public sealed class SgwCatalogCacheFile
{
    public DateTime FetchedAtUtc { get; set; }
    public string BaseHost { get; set; } = SgwCatalogService.PrimaryHost;
    public List<SgwCatalogGame> Games { get; set; } = [];
}

[JsonSourceGenerationOptions(WriteIndented = true)]
[JsonSerializable(typeof(SgwCatalogCacheFile))]
[JsonSerializable(typeof(SgwCatalogGame))]
[JsonSerializable(typeof(List<SgwCatalogGame>))]
[JsonSerializable(typeof(SgwInstalledMeta))]
[JsonSerializable(typeof(Dictionary<string, SgwInstalledMeta>))]
internal partial class SgwCatalogJsonContext : JsonSerializerContext
{
}

/// <summary>
/// Fetches and caches the STORM GAMES WORLD catalog and /translations feed for all 4 N64 family platforms
/// (Nintendo 64, Nintendo 64DD, Nintendo iQue Player, Seta Aleck 64),
/// matches local ROMs for version/translation updates, and performs resilient HTTP/1.1 downloads
/// with Smart DNS failover (87.255.6.63), multi-URL fallback, Range resume, and 100% save migration.
/// </summary>
public sealed class SgwCatalogService
{
    public const string PrimaryHost = "https://stormgamesworld.ru";
    public const string SgwHostname = "stormgamesworld.ru";
    public const string SgwFallbackIp = "87.255.6.63";
    public const string UserAgentHeader = "STORM-N64/1.3.16 (Windows)";
    public const int FallbackN64PlatformId = 181;
    public const int FallbackN64DdPlatformId = 182;
    public const int FallbackIquePlatformId = 195;
    public const int FallbackAleck64PlatformId = 572;

    private static readonly TimeSpan s_cacheTtl = TimeSpan.FromMinutes(15);
    private static readonly TimeSpan s_dnsTimeout = TimeSpan.FromSeconds(4);

    private static readonly Regex s_bracketTagRegex = new(@"\s*[\(\[][^\)\]]*[\)\]]", RegexOptions.Compiled);
    private static readonly Regex s_translationRusVersionRegex = new(
        @"(?:^|[\s._\-\(\[\{+,/])(?:rus|ru|russian|rusub)\s*[._\-]?\s*(?:v|ver|rev)?\s*[._\-]?\s*(\d+(?:\.\d+){1,3}(?:[a-zA-Z]+)?)(?:$|[\s._\-\)\]\}+,/])",
        RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_translationKeywordVersionRegex = new(
        @"(?:перевод|русификатор)[^\r\n]*?(?:\(\s*(?:v|ver|rev)?\s*(\d+(?:\.\d+){1,3}(?:[a-zA-Z]+)?)\s*\)|\[\s*(?:v|ver|rev)?\s*(\d+(?:\.\d+){1,3}(?:[a-zA-Z]+)?)\s*\])",
        RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_standaloneBracketVersionRegex = new(
        @"\(\s*(?:v|ver|rev)?\s*(\d+\.\d+(?:\.\d+)?(?:[a-zA-Z]+)?)\s*\)|\[\s*(?:v|ver|rev)?\s*(\d+\.\d+(?:\.\d+)?(?:[a-zA-Z]+)?)\s*\]",
        RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_explicitVersionRegex = new(@"(?:^|[\s._\-\(\[])(?:v|ver|rev)\s*[._-]?\s*(\d+(?:\.\d+)*(?:[a-zA-Z]+)?)(?:$|[\s._\-\)\]])", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_versionTagRegex = new(@"(?:^|[\s._\-\(\[])v?(\d+(?:\.\d+){1,3}(?:[a-zA-Z]+)?)(?:$|[\s._\-\)\]])", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_translationMarkerRegex = new(@"(?:^|[\s._\-\[\(\{+,/])(?:rus|ru|russian|rusub|перевод|русификатор|storm[\s._-]*team)(?:$|[\s._\-\]\)\}+,/])", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_cyrillicRegex = new(@"[\u0400-\u04FF]", RegexOptions.Compiled);
    private static readonly Regex s_nonAlnumRegex = new(@"[^a-z0-9\u0400-\u04ff]+", RegexOptions.Compiled);
    private static readonly Regex s_regionTagRegex = new(@"\[(US|EU|JP|AU|WW|BR|BRA|KR|KOR)\]", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_coverRegionParenRegex = new(@"\((USA|Europe|Japan|Australia|World)\)", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_fullParenMetaRegex = new(
        @"\([^()]*?\s-\s((?:DMG|CGB|AGB|SGB|NTR|TWL|USG)-[A-Za-z0-9]{3,5}(?:-[A-Za-z0-9]{2,4})?)\s-\s([0-9A-Fa-f]{4,16})\)",
        RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_codeNameRegex = new(
        @"\b((?:DMG|CGB|AGB|SGB|NTR|TWL|USG)-[A-Za-z0-9]{3,5}(?:-[A-Za-z0-9]{2,4})?)\b",
        RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_parenSerialHexRegex = new(
        @"\([^()]*-\s*([0-9A-Fa-f]{6,16})\s*\)",
        RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_leadingModPrefixRegex = new(@"^\s*(?:Перевод|Озвучка)\s*:\s*", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_dateDdMmYyyyRegex = new(@"\b\d{2}\.\d{2}\.\d{4}\b", RegexOptions.Compiled);
    private static readonly Regex s_htmlLineBreakRegex = new(@"<\s*(?:br\s*/?|/p|/div|/li)\s*>", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_htmlListItemRegex = new(@"<\s*li(?:\s[^>]*)?>", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_htmlTagRegex = new(@"<[^>]+>", RegexOptions.Compiled);
    private static readonly Regex s_numericEntityDecRegex = new(@"&#(\d+);", RegexOptions.Compiled);
    private static readonly Regex s_numericEntityHexRegex = new(@"&#[xX]([0-9A-Fa-f]+);", RegexOptions.Compiled);
    private static readonly Regex s_dashNormalizeRegex = new(@"[\u2012\u2013\u2014\u2015]", RegexOptions.Compiled);
    private static readonly Regex s_trailingMultiZeroMinorRegex = new(@"^(\d+)\.00+$", RegexOptions.Compiled);
    private static readonly Regex s_romExtStripRegex = new(@"\.(z64|n64|v64|ndd|d64|wad|cmd|u3|u1|zip|7z|rar)$", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_year4DigitsRegex = new(@"^(?:19|20)\d{2}$", RegexOptions.Compiled);
    private static readonly Regex s_dateYyyyMmDdRegex = new(@"\b\d{4}\.\d{2}\.\d{2}\b", RegexOptions.Compiled);
    private static readonly Regex s_parenCaptureRegex = new(@"\(([^)]+)\)", RegexOptions.Compiled);
    private static readonly Regex s_canonicalTupleVerRegex = new(@"^(?:(?:v|ver\.?)\s*)?\d+(?:\.\d+)+[a-zA-Z]?$", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_revTagRegex = new(@"(?:^|[\s,])rev\.?\s*(\d+(?:\.\d+)*|[A-Z])(?=$|[\s,])", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_standaloneDottedVerRegex = new(@"^(?:(?:v|ver\.?)\s*(\d+(?:\.\d+)*[a-zA-Z]?)|(\d+\.\d+(?:\.\d+)*[a-zA-Z]?))$", RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_modTransGroupMarkerRegex = new(
        @"(?:^|[\s._\-,/+])(?:mod|rus|ru|russian|rusub|trans(?:lation)?|перевод\S*|русификатор\S*|storm|patch|hack|fix|trainer)(?:$|[\s._\-,/+0-9])|(?:^|[\s._\-,/+])t[+-]",
        RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_thirdPartyTeamRegex = new(
        @"\b(Shedevr|Chief-NET|Magic Team|Kudos|Vector|Paradox|RGR|Lupus|Griever|Golden Leon|NewGame|Russian Studio|Pilgrim|Siberian|Guyver|GBAtemp|Exclusive)\b",
        RegexOptions.IgnoreCase | RegexOptions.Compiled);
    private static readonly Regex s_bracketGroupRegex = new(@"\[([^\]]+)\]|\(([^)]+)\)", RegexOptions.Compiled);
    private static readonly Regex s_productRegionSuffixRegex = new(@"-(USA|EUR|JPN|AUS|WLD)\b", RegexOptions.IgnoreCase | RegexOptions.Compiled);

    private readonly HttpClient _jsonHttp;
    private readonly HttpClient _dlHttp;
    private readonly SemaphoreSlim _fetchLock = new(1, 1);
    private readonly object _metaLock = new();
    private readonly Lazy<N64RomLibrary> _boxartResolver = new(() => new N64RomLibrary());
    private Dictionary<string, SgwInstalledMeta>? _installedCache;

    public string? LastCatalogError { get; private set; }

    public static string CatalogCachePath => Path.Combine(StormN64Paths.CacheDirectory, "sgw_catalog.json");
    public static string InstalledMetaPath => Path.Combine(StormN64Paths.RootDirectory, "sgw_installed_meta.json");
    private static string LegacyInstalledMetaPath => Path.Combine(StormN64Paths.CacheDirectory, "sgw_installed.json");
    public static string CatalogCoversDirectory => Path.Combine(StormN64Paths.CacheDirectory, "sgw_covers");

    private sealed record ParsedModTranslation(string? Translator, string? Version, string? RawInfo);

    private sealed record ParsedTranslationRelease(
        int Id,
        int GameId,
        string Version,
        string Author,
        string TranslationType,
        int? Progress,
        string Changelog,
        string Fixes,
        string Notes,
        string FileName,
        string FileUrl,
        long FileSizeBytes,
        string InternalBuild,
        string CreatedAt,
        int Downloads,
        bool IsCurrent
    );

    public SgwCatalogService()
    {
        _jsonHttp = CreateHttpClient(TimeSpan.FromSeconds(30), DecompressionMethods.All);
        _dlHttp = CreateHttpClient(Timeout.InfiniteTimeSpan, DecompressionMethods.None);
    }

    public static HttpClient CreateSgwHttpClient(TimeSpan timeout, DecompressionMethods decompression)
        => CreateHttpClient(timeout, decompression);

    private static HttpClient CreateHttpClient(TimeSpan timeout, DecompressionMethods decompression)
    {
        var handler = new SocketsHttpHandler
        {
            ConnectCallback = ConnectWithSgwDnsFailoverAsync,
            ConnectTimeout = TimeSpan.FromSeconds(15),
            PooledConnectionLifetime = TimeSpan.FromMinutes(5),
            AllowAutoRedirect = true,
            MaxAutomaticRedirections = 10,
            AutomaticDecompression = decompression,
        };
        var client = new HttpClient(handler)
        {
            Timeout = timeout,
            DefaultRequestVersion = HttpVersion.Version11,
            DefaultVersionPolicy = HttpVersionPolicy.RequestVersionExact,
        };
        client.DefaultRequestHeaders.UserAgent.ParseAdd(UserAgentHeader);
        return client;
    }

    private static bool IsSgwHost(string host)
    {
        if (string.IsNullOrWhiteSpace(host)) return false;
        return host.Equals(SgwHostname, StringComparison.OrdinalIgnoreCase) ||
               host.EndsWith("." + SgwHostname, StringComparison.OrdinalIgnoreCase);
    }

    private static async ValueTask<Stream> ConnectWithSgwDnsFailoverAsync(
        SocketsHttpConnectionContext context,
        CancellationToken ct)
    {
        string host = context.DnsEndPoint.Host;
        int port = context.DnsEndPoint.Port;
        bool sgwHost = IsSgwHost(host);
        var candidates = new List<IPAddress>();

        try
        {
            using var dnsCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
            dnsCts.CancelAfter(s_dnsTimeout);
            IPAddress[] resolved = await Dns.GetHostAddressesAsync(host, dnsCts.Token).ConfigureAwait(false);
            foreach (var ip in resolved)
            {
                if (IPAddress.IsLoopback(ip) || ip.Equals(IPAddress.Any) || ip.Equals(IPAddress.IPv6Any))
                {
                    continue;
                }
                if (!candidates.Contains(ip))
                {
                    candidates.Add(ip);
                }
            }
        }
        catch (OperationCanceledException) when (ct.IsCancellationRequested)
        {
            throw;
        }
        catch
        {
            // DNS timed out or failed; fall back below for stormgamesworld.ru
        }

        if (sgwHost)
        {
            var fallbackIp = IPAddress.Parse(SgwFallbackIp);
            if (!candidates.Contains(fallbackIp))
            {
                candidates.Add(fallbackIp);
            }
        }

        if (candidates.Count == 0)
        {
            throw new SocketException((int)SocketError.HostNotFound);
        }

        Exception? lastEx = null;
        foreach (var ip in candidates)
        {
            ct.ThrowIfCancellationRequested();
            var socket = new Socket(ip.AddressFamily, SocketType.Stream, ProtocolType.Tcp)
            {
                NoDelay = true,
            };
            try
            {
                await socket.ConnectAsync(new IPEndPoint(ip, port), ct).ConfigureAwait(false);
                return new NetworkStream(socket, ownsSocket: true);
            }
            catch (OperationCanceledException)
            {
                socket.Dispose();
                throw;
            }
            catch (Exception ex)
            {
                socket.Dispose();
                lastEx = ex;
            }
        }

        throw lastEx ?? new SocketException((int)SocketError.ConnectionRefused);
    }

    public async Task<IReadOnlyList<SgwCatalogGame>> GetCatalogAsync(bool forceRefresh = false, CancellationToken ct = default)
    {
        await _fetchLock.WaitAsync(ct).ConfigureAwait(false);
        try
        {
            LastCatalogError = null;
            if (!forceRefresh)
            {
                var cached = TryReadCatalogCache(allowExpired: false);
                if (cached != null && cached.Count > 0)
                {
                    return cached;
                }
            }

            try
            {
                var live = await FetchFromHostAsync(PrimaryHost, ct).ConfigureAwait(false);
                if (live.Count > 0)
                {
                    SaveCatalogCache(PrimaryHost, live);
                    return live;
                }
            }
            catch (OperationCanceledException)
            {
                throw;
            }
            catch (Exception ex)
            {
                LastCatalogError = ex.Message;
            }

            return TryReadCatalogCache(allowExpired: true) ?? [];
        }
        finally
        {
            _fetchLock.Release();
        }
    }

    private readonly record struct ResolvedSgwPlatformIds(int N64Id, int N64DdId, int IqueId, int Aleck64Id);

    private async Task<List<SgwCatalogGame>> FetchFromHostAsync(string host, CancellationToken ct)
    {
        var ids = await ResolvePlatformIdsAsync(host, ct).ConfigureAwait(false);

        var targets = new (int Id, StormPlatform Platform, string Label)[]
        {
            (ids.N64Id, StormPlatform.N64, "Nintendo 64"),
            (ids.N64DdId, StormPlatform.N64DD, "Nintendo 64DD"),
            (ids.IqueId, StormPlatform.Ique, "Nintendo iQue Player"),
            (ids.Aleck64Id, StormPlatform.Aleck64, "Seta Aleck 64"),
        };

        var mainTasks = targets.Select(t => FetchGamesForPlatformAsync(host, t.Id, t.Platform, t.Label, ct)).ToArray();
        var transTasks = targets.Select(t => FetchTranslatedGamesForPlatformAsync(host, t.Id, t.Platform, t.Label, ct)).ToArray();

        await Task.WhenAll(mainTasks.Concat(transTasks)).ConfigureAwait(false);

        var rawMain = mainTasks
            .SelectMany(t => t.Result)
            .Where(g => g.GameId > 0)
            .GroupBy(g => (g.Platform, g.GameId))
            .Select(grp => grp.First())
            .ToList();

        var perPlatformTranslations = transTasks
            .SelectMany(t => t.Result)
            .Where(g => g.GameId > 0)
            .ToList();
        var overviewTranslations = await FetchTranslationsOverviewAsync(host, ids, ct).ConfigureAwait(false);
        var rawTranslations = MergeTranslationFeeds(perPlatformTranslations, overviewTranslations);

        var transByPlatId = rawTranslations.ToDictionary(t => (t.Platform, t.GameId));
        var transById = rawTranslations.GroupBy(t => t.GameId).ToDictionary(g => g.Key, g => g.First());
        var mainByPlatId = rawMain.ToDictionary(m => (m.Platform, m.GameId));
        var mainById = rawMain.GroupBy(m => m.GameId).ToDictionary(g => g.Key, g => g.First());

        var merged = new Dictionary<int, SgwCatalogGame>();

        foreach (var main in rawMain)
        {
            transByPlatId.TryGetValue((main.Platform, main.GameId), out var trans);
            if (trans == null) transById.TryGetValue(main.GameId, out trans);
            var enriched = EnrichMainWithTranslation(main, trans, host);
            merged[enriched.GameId] = enriched;
        }

        foreach (var trans in rawTranslations)
        {
            mainByPlatId.TryGetValue((trans.Platform, trans.GameId), out var main);
            if (main == null) mainById.TryGetValue(trans.GameId, out main);
            var enriched = EnrichTranslationWithMain(trans, main, host);
            if (merged.TryGetValue(enriched.GameId, out var existingMain))
            {
                // Preserve main catalog membership and game metadata while ensuring translation fields are complete
                existingMain.IsTranslationRelease = true;
                existingMain.HasTranslation = true;
                existingMain.IsRussianTranslation = true;
                if (string.IsNullOrWhiteSpace(existingMain.CodeName)) existingMain.CodeName = enriched.CodeName;
                if (string.IsNullOrWhiteSpace(existingMain.SerialId)) existingMain.SerialId = enriched.SerialId;
                if (existingMain.Regions.Count == 0 && enriched.Regions.Count > 0) existingMain.Regions = enriched.Regions;
            }
            else
            {
                merged[enriched.GameId] = enriched;
            }
        }

        return merged.Values
            .OrderByDescending(g => g.IsStormTeam)
            .ThenByDescending(g => g.IsTranslationRelease)
            .ThenByDescending(g => g.Downloads)
            .ThenBy(g => g.Title, StringComparer.OrdinalIgnoreCase)
            .ToList();
    }

    private static List<SgwCatalogGame> MergeTranslationFeeds(List<SgwCatalogGame> perPlatform, List<SgwCatalogGame> overview)
    {
        var map = new Dictionary<(StormPlatform, int), SgwCatalogGame>();
        foreach (var item in perPlatform.Concat(overview))
        {
            if (item.GameId <= 0) continue;
            var key = (item.Platform, item.GameId);
            if (!map.TryGetValue(key, out var existing))
            {
                map[key] = item;
                continue;
            }
            if (string.IsNullOrWhiteSpace(existing.Md5) && !string.IsNullOrWhiteSpace(item.Md5)) existing.Md5 = item.Md5;
            if (string.IsNullOrWhiteSpace(existing.Crc) && !string.IsNullOrWhiteSpace(item.Crc)) existing.Crc = item.Crc;
            if (string.IsNullOrWhiteSpace(existing.ChdSha1) && !string.IsNullOrWhiteSpace(item.ChdSha1)) existing.ChdSha1 = item.ChdSha1;
            if (existing.FileSizeBytes <= 0 && item.FileSizeBytes > 0)
            {
                existing.FileSizeBytes = item.FileSizeBytes;
                existing.SizeText = FirstNonEmpty(existing.SizeText, item.SizeText);
            }
            if (existing.TranslationReleaseId <= 0 && item.TranslationReleaseId > 0) existing.TranslationReleaseId = item.TranslationReleaseId;
            if (string.IsNullOrWhiteSpace(existing.TranslationVersion) && !string.IsNullOrWhiteSpace(item.TranslationVersion)) existing.TranslationVersion = item.TranslationVersion;
            if (string.IsNullOrWhiteSpace(existing.TranslationFileUrl) && !string.IsNullOrWhiteSpace(item.TranslationFileUrl)) existing.TranslationFileUrl = item.TranslationFileUrl;
            if (string.IsNullOrWhiteSpace(existing.TranslationFileName) && !string.IsNullOrWhiteSpace(item.TranslationFileName)) existing.TranslationFileName = item.TranslationFileName;
            if (existing.Regions.Count == 0 && item.Regions.Count > 0) existing.Regions = item.Regions;
            if (string.IsNullOrWhiteSpace(existing.CodeName)) existing.CodeName = item.CodeName;
            if (string.IsNullOrWhiteSpace(existing.SerialId)) existing.SerialId = item.SerialId;
            foreach (var u in new[] { item.DownloadUrl }.Concat(item.FallbackDownloadUrls))
            {
                if (!string.IsNullOrWhiteSpace(u) && !existing.FallbackDownloadUrls.Contains(u, StringComparer.OrdinalIgnoreCase) && !string.Equals(existing.DownloadUrl, u, StringComparison.OrdinalIgnoreCase))
                {
                    existing.FallbackDownloadUrls.Add(u);
                }
            }
        }
        return map.Values.ToList();
    }

    public static string ReadChdV5HeaderSha1(string filePath)
    {
        try
        {
            using var fs = File.OpenRead(filePath);
            if (fs.Length < 124) return string.Empty;
            Span<byte> hdr = stackalloc byte[124];
            if (fs.Read(hdr) != 124) return string.Empty;
            if (System.Text.Encoding.ASCII.GetString(hdr[..8]) != "MComprHD") return string.Empty;
            uint headerLen = System.Buffers.Binary.BinaryPrimitives.ReadUInt32BigEndian(hdr.Slice(8, 4));
            uint version = System.Buffers.Binary.BinaryPrimitives.ReadUInt32BigEndian(hdr.Slice(12, 4));
            if (headerLen < 124 || version != 5) return string.Empty;
            string hex = Convert.ToHexString(hdr.Slice(84, 20)).ToLowerInvariant();
            return hex.All(c => c == '0') ? string.Empty : hex;
        }
        catch
        {
            return string.Empty;
        }
    }

    private static SgwCatalogGame EnrichMainWithTranslation(SgwCatalogGame main, SgwCatalogGame? trans, string host)
    {
        if (trans == null) return main;

        var combinedUrls = new List<string>();
        void AddUnique(string? u)
        {
            if (!string.IsNullOrWhiteSpace(u) && !combinedUrls.Contains(u, StringComparer.OrdinalIgnoreCase))
            {
                combinedUrls.Add(u);
            }
        }

        if (trans.TranslationReleaseId > 0) AddUnique($"{host}/dl/{trans.TranslationReleaseId}");
        if (!string.IsNullOrWhiteSpace(trans.TranslationFileUrl)) AddUnique(ResolveHostUrl(host, trans.TranslationFileUrl));
        AddUnique(trans.DownloadUrl);
        foreach (var u in trans.FallbackDownloadUrls) AddUnique(u);
        AddUnique(main.DownloadUrl);
        foreach (var u in main.FallbackDownloadUrls) AddUnique(u);
        AddUnique($"{host}/dl/game/{main.GameId}");
        AddUnique($"{host}/api/games/{main.GameId}/download");

        string primaryUrl = combinedUrls.Count > 0 ? combinedUrls[0] : main.DownloadUrl;
        var fallbacks = combinedUrls.Skip(1).ToList();

        string translator = FirstNonEmpty(trans.TranslatorTeam, trans.TranslationAuthor, main.TranslatorTeam, main.TranslationAuthor);
        string transVer = FirstNonEmpty(trans.CleanTranslationVersion, main.CleanTranslationVersion);
        string notes = FirstNonEmpty(trans.TranslationNotes, main.TranslationNotes);

        main.DownloadUrl = primaryUrl;
        main.FallbackDownloadUrls = fallbacks;
        main.HasTranslation = true;
        main.IsTranslationRelease = true;
        main.IsRussianTranslation = true;
        main.TranslationReleaseId = trans.TranslationReleaseId > 0 ? trans.TranslationReleaseId : main.TranslationReleaseId;
        main.TranslationAuthor = translator;
        main.TranslatorTeam = translator;
        main.TranslationVersion = transVer;
        main.TranslationType = FirstNonEmpty(trans.TranslationType, main.TranslationType);
        main.TranslationProgress = trans.TranslationProgress ?? main.TranslationProgress;
        main.Changelog = FirstNonEmpty(trans.Changelog, main.Changelog);
        main.Fixes = FirstNonEmpty(trans.Fixes, main.Fixes);
        main.TranslationNotes = notes;
        main.TranslationFileName = FirstNonEmpty(trans.TranslationFileName, main.TranslationFileName);
        main.TranslationFileUrl = FirstNonEmpty(trans.TranslationFileUrl, main.TranslationFileUrl);
        main.InternalBuild = FirstNonEmpty(trans.InternalBuild, main.InternalBuild);
        main.IsStormTeam = trans.IsStormTeam || main.IsStormTeam || translator.Contains("STORM", StringComparison.OrdinalIgnoreCase);
        if (main.FileSizeBytes <= 0 && trans.FileSizeBytes > 0)
        {
            main.FileSizeBytes = trans.FileSizeBytes;
            main.SizeText = trans.SizeText;
        }
        if (main.Regions.Count == 0 && trans.Regions.Count > 0) main.Regions = trans.Regions;
        if (string.IsNullOrWhiteSpace(main.CodeName)) main.CodeName = trans.CodeName;
        if (string.IsNullOrWhiteSpace(main.SerialId)) main.SerialId = trans.SerialId;
        if (string.IsNullOrWhiteSpace(main.Md5)) main.Md5 = trans.Md5;
        if (string.IsNullOrWhiteSpace(main.Crc)) main.Crc = trans.Crc;
        if (string.IsNullOrWhiteSpace(main.ChdSha1)) main.ChdSha1 = trans.ChdSha1;
        if (string.IsNullOrWhiteSpace(main.Description)) main.Description = notes;
        if (!main.TextLangs.Any(l => l.Contains("ru", StringComparison.OrdinalIgnoreCase)))
        {
            main.TextLangs.Add("ru");
        }
        return main;
    }

    private static SgwCatalogGame EnrichTranslationWithMain(SgwCatalogGame trans, SgwCatalogGame? main, string host)
    {
        if (main == null) return trans;

        var combinedUrls = new List<string>();
        void AddUnique(string? u)
        {
            if (!string.IsNullOrWhiteSpace(u) && !combinedUrls.Contains(u, StringComparer.OrdinalIgnoreCase))
            {
                combinedUrls.Add(u);
            }
        }

        AddUnique(trans.DownloadUrl);
        foreach (var u in trans.FallbackDownloadUrls) AddUnique(u);
        AddUnique(main.DownloadUrl);
        foreach (var u in main.FallbackDownloadUrls) AddUnique(u);
        if (trans.TranslationReleaseId > 0) AddUnique($"{host}/dl/{trans.TranslationReleaseId}");
        AddUnique($"{host}/dl/game/{trans.GameId}");
        AddUnique($"{host}/api/games/{trans.GameId}/download");

        trans.DownloadUrl = combinedUrls.Count > 0 ? combinedUrls[0] : trans.DownloadUrl;
        trans.FallbackDownloadUrls = combinedUrls.Skip(1).ToList();
        trans.IsInMainCatalog = main.IsInMainCatalog;

        if (string.IsNullOrWhiteSpace(trans.CodeName)) trans.CodeName = main.CodeName;
        if (string.IsNullOrWhiteSpace(trans.SerialId)) trans.SerialId = main.SerialId;
        if (trans.Regions.Count == 0 && main.Regions.Count > 0) trans.Regions = main.Regions;
        if (string.IsNullOrWhiteSpace(trans.Version) || string.Equals(trans.Version, "1.0", StringComparison.Ordinal))
        {
            if (!string.IsNullOrWhiteSpace(main.Version))
            {
                trans.Version = NormalizeBaseGameVersion(main.Version);
            }
        }
        else if (!string.IsNullOrWhiteSpace(main.Version))
        {
            trans.Version = NormalizeBaseGameVersion(main.Version);
        }
        if (trans.FileSizeBytes <= 0 && main.FileSizeBytes > 0)
        {
            trans.FileSizeBytes = main.FileSizeBytes;
            trans.SizeText = main.SizeText;
        }
        if (string.IsNullOrWhiteSpace(trans.CoverUrl)) trans.CoverUrl = main.CoverUrl;
        if (string.IsNullOrWhiteSpace(trans.Md5)) trans.Md5 = main.Md5;
        if (string.IsNullOrWhiteSpace(trans.Crc)) trans.Crc = main.Crc;
        trans.HasRetroAchievements = trans.HasRetroAchievements || main.HasRetroAchievements;
        if (trans.Downloads <= 0) trans.Downloads = main.Downloads;
        if (trans.AverageRating <= 0) trans.AverageRating = main.AverageRating;
        return trans;
    }

    private async Task<ResolvedSgwPlatformIds> ResolvePlatformIdsAsync(string host, CancellationToken ct)
    {
        int n64Id = FallbackN64PlatformId;
        int ddId = FallbackN64DdPlatformId;
        int iqueId = FallbackIquePlatformId;
        int aleckId = FallbackAleck64PlatformId;
        try
        {
            using var req = CreateJsonRequest($"{host}/api/platforms?all=1");
            using var resp = await _jsonHttp.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct).ConfigureAwait(false);
            if (!resp.IsSuccessStatusCode) return new(n64Id, ddId, iqueId, aleckId);
            await using var stream = await resp.Content.ReadAsStreamAsync(ct).ConfigureAwait(false);
            using var doc = await JsonDocument.ParseAsync(stream, cancellationToken: ct).ConfigureAwait(false);
            JsonElement arr = UnwrapArray(doc.RootElement, "platforms", "data");
            if (arr.ValueKind != JsonValueKind.Array) return new(n64Id, ddId, iqueId, aleckId);
            foreach (var item in arr.EnumerateArray())
            {
                int id = GetInt(item, "id");
                string name = GetString(item, "name");
                if (id <= 0 || string.IsNullOrWhiteSpace(name)) continue;
                if (string.Equals(name, "Nintendo 64", StringComparison.OrdinalIgnoreCase)) n64Id = id;
                else if (string.Equals(name, "Nintendo 64DD", StringComparison.OrdinalIgnoreCase)) ddId = id;
                else if (string.Equals(name, "Nintendo iQue Player", StringComparison.OrdinalIgnoreCase)) iqueId = id;
                else if (string.Equals(name, "Seta Aleck 64", StringComparison.OrdinalIgnoreCase)) aleckId = id;
            }
        }
        catch (OperationCanceledException) { throw; }
        catch { }
        return new(n64Id, ddId, iqueId, aleckId);
    }

    private async Task<List<SgwCatalogGame>> FetchGamesForPlatformAsync(
        string host,
        int platformId,
        StormPlatform platform,
        string platformName,
        CancellationToken ct)
    {
        var list = new List<SgwCatalogGame>();
        try
        {
            using var req = CreateJsonRequest($"{host}/api/games?platformId={platformId}");
            using var resp = await _jsonHttp.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct).ConfigureAwait(false);
            if (!resp.IsSuccessStatusCode) return list;

            await using var stream = await resp.Content.ReadAsStreamAsync(ct).ConfigureAwait(false);
            using var doc = await JsonDocument.ParseAsync(stream, cancellationToken: ct).ConfigureAwait(false);

            JsonElement arr = UnwrapArray(doc.RootElement, "games", "items", "data");
            if (arr.ValueKind != JsonValueKind.Array) return list;

            foreach (var item in arr.EnumerateArray())
            {
                var parsed = ParseGameObject(item, host, platformId, platform, platformName, isTranslationSource: false);
                if (parsed != null)
                {
                    list.Add(parsed);
                }
            }
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            LastCatalogError ??= ex.Message;
        }
        return list;
    }

    private async Task<List<SgwCatalogGame>> FetchTranslatedGamesForPlatformAsync(
        string host,
        int platformId,
        StormPlatform platform,
        string platformName,
        CancellationToken ct)
    {
        var list = new List<SgwCatalogGame>();
        try
        {
            using var req = CreateJsonRequest($"{host}/api/translations?mode=games&platformId={platformId}&onlyTranslated=true");
            using var resp = await _jsonHttp.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct).ConfigureAwait(false);
            if (!resp.IsSuccessStatusCode) return list;

            await using var stream = await resp.Content.ReadAsStreamAsync(ct).ConfigureAwait(false);
            using var doc = await JsonDocument.ParseAsync(stream, cancellationToken: ct).ConfigureAwait(false);

            JsonElement arr = UnwrapArray(doc.RootElement, "games", "translatedGames", "items", "data");
            if (arr.ValueKind != JsonValueKind.Array) return list;

            foreach (var item in arr.EnumerateArray())
            {
                var baseGame = ParseGameObject(item, host, platformId, platform, platformName, isTranslationSource: true);
                if (baseGame == null) continue;

                var best = PickBestTranslationRelease(item, baseGame.GameId);
                if (best != null)
                {
                    ApplyTranslationReleaseToGame(baseGame, best, host);
                }
                list.Add(baseGame);
            }
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            LastCatalogError ??= ex.Message;
        }
        return list;
    }

    private async Task<List<SgwCatalogGame>> FetchTranslationsOverviewAsync(
        string host,
        ResolvedSgwPlatformIds ids,
        CancellationToken ct)
    {
        var list = new List<SgwCatalogGame>();
        try
        {
            using var req = CreateJsonRequest($"{host}/api/translations?mode=overview");
            using var resp = await _jsonHttp.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct).ConfigureAwait(false);
            if (!resp.IsSuccessStatusCode) return list;

            await using var stream = await resp.Content.ReadAsStreamAsync(ct).ConfigureAwait(false);
            using var doc = await JsonDocument.ParseAsync(stream, cancellationToken: ct).ConfigureAwait(false);

            JsonElement arr = UnwrapArray(doc.RootElement, "translatedGames", "games", "items", "data");
            if (arr.ValueKind != JsonValueKind.Array) return list;

            foreach (var item in arr.EnumerateArray())
            {
                int platId = GetInt(item, "platformId");
                StormPlatform platform;
                string platformName;
                if (platId == ids.N64Id) { platform = StormPlatform.N64; platformName = "Nintendo 64"; }
                else if (platId == ids.N64DdId) { platform = StormPlatform.N64DD; platformName = "Nintendo 64DD"; }
                else if (platId == ids.IqueId) { platform = StormPlatform.Ique; platformName = "Nintendo iQue Player"; }
                else if (platId == ids.Aleck64Id) { platform = StormPlatform.Aleck64; platformName = "Seta Aleck 64"; }
                else continue;

                var baseGame = ParseGameObject(item, host, platId, platform, platformName, isTranslationSource: true);
                if (baseGame == null) continue;

                var best = PickBestTranslationRelease(item, baseGame.GameId);
                if (best == null) continue;

                ApplyTranslationReleaseToGame(baseGame, best, host);
                list.Add(baseGame);
            }
        }
        catch (OperationCanceledException)
        {
            throw;
        }
        catch (Exception ex)
        {
            LastCatalogError ??= ex.Message;
        }
        return list;
    }

    private static SgwCatalogGame? ParseGameObject(
        JsonElement item,
        string host,
        int platformId,
        StormPlatform platform,
        string platformName,
        bool isTranslationSource)
    {
        if (!isTranslationSource && item.TryGetProperty("fileExists", out _) && !GetBool(item, "fileExists", true))
        {
            return null;
        }

        int id = GetInt(item, "id");
        // NEVER show raw noisy finalTitle as the card title when clean title/correctTitle/correctTitle2/name exists
        string title = FirstNonEmpty(
            GetString(item, "title"),
            GetString(item, "correctTitle"),
            GetString(item, "correctTitle2"),
            GetString(item, "name"),
            GetString(item, "finalTitle"));
        if (id <= 0 || string.IsNullOrWhiteSpace(title)) return null;

        string finalTitle = FirstNonEmpty(GetString(item, "finalTitle"), title);
        var regions = ExtractRegions(item, finalTitle);
        var (parsedCodeName, parsedSerialId) = ExtractCodeNameAndSerialId(finalTitle);
        string codeName = FirstNonEmpty(GetString(item, "codeName"), parsedCodeName).ToUpperInvariant();
        string serialId = FirstNonEmpty(GetString(item, "serialId"), parsedSerialId).ToUpperInvariant();

        string rawCover = FirstNonEmpty(GetString(item, "cover"), GetString(item, "coverUrl"), GetString(item, "boxArtUrl"));
        string coverUrl = ResolveHostUrl(host, rawCover);

        bool hasMods = item.TryGetProperty("mods", out var modsEl) && modsEl.ValueKind == JsonValueKind.Array && modsEl.GetArrayLength() > 0;
        var modTranslation = hasMods ? ParseModsTranslationInfo(modsEl) : new ParsedModTranslation(null, null, null);

        string apiTranslator = FirstNonEmpty(GetString(item, "translator"), GetString(item, "team"), GetString(item, "author"));
        string translator = FirstNonEmpty(apiTranslator, modTranslation.Translator);

        string translationVersion = FirstNonEmpty(
            StripVersionPrefix(GetString(item, "translationVersion")),
            StripVersionPrefix(GetString(item, "rusVersion")),
            modTranslation.Version);

        string rawApiVer = StripVersionPrefix(GetString(item, "version"));
        string normApiVer = NormalizeBaseGameVersion(rawApiVer);
        string explicitGameVer = NormalizeBaseGameVersion(GetString(item, "gameVersion"));
        string version;
        if (isTranslationSource && string.IsNullOrWhiteSpace(explicitGameVer))
        {
            string? fromTitle = ExtractBaseGameVersion(finalTitle);
            if (!string.IsNullOrWhiteSpace(fromTitle))
            {
                version = fromTitle;
            }
            else if (!string.IsNullOrWhiteSpace(normApiVer) &&
                     (string.IsNullOrWhiteSpace(translationVersion) || !string.Equals(rawApiVer, translationVersion, StringComparison.OrdinalIgnoreCase)))
            {
                version = normApiVer;
            }
            else
            {
                version = "1.0";
            }
        }
        else
        {
            version = FirstNonEmpty(explicitGameVer, normApiVer, ExtractBaseGameVersion(finalTitle));
        }

        long size = GetLong(item, "fileSizeBytes");
        if (size <= 0) size = GetLong(item, "fileSize");
        if (size <= 0) size = GetLong(item, "sizeBytes");

        bool hasModTranslation = !string.IsNullOrWhiteSpace(modTranslation.Translator) ||
                                 !string.IsNullOrWhiteSpace(modTranslation.Version) ||
                                 !string.IsNullOrWhiteSpace(modTranslation.RawInfo);

        var langs = GetStringList(item, "textLangs");
        bool hasTrans = GetBool(item, "hasTranslation", false) ||
                        isTranslationSource ||
                        !string.IsNullOrWhiteSpace(translator) ||
                        hasModTranslation ||
                        IsRussianCatalogMetadata(title, finalTitle, langs, regions);

        int releaseId = GetInt(item, "latestReleaseId");
        if (releaseId <= 0) releaseId = GetInt(item, "releaseId");

        string staticFileUrl = ResolveHostUrl(host, FirstNonEmpty(GetString(item, "fileUrl"), GetString(item, "url")));

        var urls = new List<string>();
        void AddUrl(string? u)
        {
            if (!string.IsNullOrWhiteSpace(u) && !urls.Contains(u, StringComparer.OrdinalIgnoreCase))
            {
                urls.Add(u);
            }
        }

        if (!isTranslationSource)
        {
            AddUrl($"{host}/api/games/{id}/download");
            AddUrl(staticFileUrl);
            if (hasTrans || hasMods) AddUrl($"{host}/dl/game/{id}");
        }
        else
        {
            if (releaseId > 0) AddUrl($"{host}/dl/{releaseId}");
            AddUrl(staticFileUrl);
            AddUrl($"{host}/dl/game/{id}");
            AddUrl($"{host}/api/games/{id}/download");
        }

        string primaryDl = urls.Count > 0 ? urls[0] : $"{host}/api/games/{id}/download";
        var fallbacks = urls.Skip(1).ToList();

        return new SgwCatalogGame
        {
            GameId = id,
            PlatformId = platformId,
            Platform = platform,
            PlatformName = platformName,
            Title = title,
            OriginalTitle = GetString(item, "title"),
            FinalTitle = finalTitle,
            Version = version,
            FileSizeBytes = size,
            SizeText = GetString(item, "size"),
            FileExists = GetBool(item, "fileExists", true),
            TextLangs = langs,
            Regions = regions,
            CodeName = codeName,
            SerialId = serialId,
            CoverUrl = coverUrl,
            Description = StripHtmlTagsAndEntities(GetString(item, "description")),
            HasRetroAchievements = HasRaFlag(item),
            Downloads = GetInt(item, "downloads"),
            AverageRating = GetDouble(item, "averageRating"),
            Md5 = GetString(item, "md5"),
            Crc = GetString(item, "crc"),
            ChdSha1 = FirstNonEmpty(GetString(item, "chdSha1"), GetString(item, "sha1")),
            IsInMainCatalog = !isTranslationSource,
            IsTranslationRelease = isTranslationSource,
            HasTranslation = hasTrans,
            HasMods = hasMods,
            IsStormTeam = translator.Contains("STORM", StringComparison.OrdinalIgnoreCase),
            TranslationReleaseId = releaseId,
            TranslationAuthor = translator,
            TranslatorTeam = translator,
            TranslationVersion = translationVersion,
            TranslationFileUrl = staticFileUrl,
            DownloadUrl = primaryDl,
            FallbackDownloadUrls = fallbacks,
            BaseHost = host,
            IsRussianTranslation = hasTrans,
        };
    }

    private static ParsedTranslationRelease? PickBestTranslationRelease(JsonElement gameObj, int gameId)
    {
        if (!gameObj.TryGetProperty("translationReleases", out var relArr) || relArr.ValueKind != JsonValueKind.Array || relArr.GetArrayLength() == 0)
        {
            return null;
        }

        var candidates = new List<ParsedTranslationRelease>();
        foreach (var o in relArr.EnumerateArray())
        {
            if (GetBool(o, "isDeleted", false) || !string.IsNullOrWhiteSpace(GetString(o, "deletedAt")))
            {
                continue;
            }
            int id = GetInt(o, "id");
            string fileUrl = FirstNonEmpty(GetString(o, "fileUrl"), GetString(o, "url"));
            if (string.IsNullOrWhiteSpace(fileUrl) && id <= 0) continue;

            string version = StripVersionPrefix(GetString(o, "version"));
            string author = FirstNonEmpty(GetString(o, "author"), GetString(o, "translator"), GetString(o, "team"));
            string translationType = FirstNonEmpty(GetString(o, "translationType"), GetString(o, "type"));
            int? progress = ParseProgressPercent(o);
            string fileName = FirstNonEmpty(GetString(o, "fileName"), GetString(o, "filename"));

            string changelog = StripHtmlTagsAndEntities(GetString(o, "changelog"));
            string fixes = StripHtmlTagsAndEntities(GetString(o, "fixes"));
            var noteParts = new List<string>();
            if (!string.IsNullOrWhiteSpace(changelog)) noteParts.Add(changelog);
            if (!string.IsNullOrWhiteSpace(fixes) && !string.Equals(changelog, fixes, StringComparison.Ordinal))
            {
                noteParts.Add(fixes);
            }
            string notes = noteParts.Count > 0
                ? string.Join("\n", noteParts)
                : FirstNonEmpty(StripHtmlTagsAndEntities(GetString(o, "notes")), StripHtmlTagsAndEntities(GetString(o, "description")));

            long sizeBytes = GetLong(o, "fileSizeBytes");
            if (sizeBytes <= 0) sizeBytes = GetLong(o, "fileSize");
            if (sizeBytes <= 0) sizeBytes = GetLong(o, "sizeBytes");

            string createdAt = FirstNonEmpty(GetString(o, "updatedAt"), GetString(o, "createdAt"));
            string internalBuild = GetString(o, "internalBuild");
            int relGameId = GetInt(o, "gameId");
            if (relGameId <= 0) relGameId = gameId;

            candidates.Add(new ParsedTranslationRelease(
                Id: id,
                GameId: relGameId,
                Version: version,
                Author: author,
                TranslationType: translationType,
                Progress: progress,
                Changelog: changelog,
                Fixes: fixes,
                Notes: notes,
                FileName: fileName,
                FileUrl: fileUrl,
                FileSizeBytes: sizeBytes,
                InternalBuild: internalBuild,
                CreatedAt: createdAt,
                Downloads: GetInt(o, "downloads"),
                IsCurrent: GetBool(o, "isCurrent", false)));
        }

        if (candidates.Count == 0) return null;

        candidates.Sort((a, b) =>
        {
            int cur = b.IsCurrent.CompareTo(a.IsCurrent);
            if (cur != 0) return cur;
            if (TryCompareVersions(b.Version, a.Version, out int verCmp) && verCmp != 0) return verCmp;
            int.TryParse(a.InternalBuild, NumberStyles.Integer, CultureInfo.InvariantCulture, out int aBuild);
            int.TryParse(b.InternalBuild, NumberStyles.Integer, CultureInfo.InvariantCulture, out int bBuild);
            int buildCmp = bBuild.CompareTo(aBuild);
            if (buildCmp != 0) return buildCmp;
            return b.Id.CompareTo(a.Id);
        });

        return candidates[0];
    }

    private static void ApplyTranslationReleaseToGame(SgwCatalogGame game, ParsedTranslationRelease best, string host)
    {
        var orderedUrls = new List<string>();
        void AddUrl(string? u)
        {
            if (!string.IsNullOrWhiteSpace(u) && !orderedUrls.Contains(u, StringComparer.OrdinalIgnoreCase))
            {
                orderedUrls.Add(u);
            }
        }

        if (best.Id > 0) AddUrl($"{host}/dl/{best.Id}");
        if (!string.IsNullOrWhiteSpace(best.FileUrl)) AddUrl(ResolveHostUrl(host, best.FileUrl));
        AddUrl($"{host}/dl/game/{game.GameId}");
        AddUrl($"{host}/api/games/{game.GameId}/download");
        AddUrl(game.DownloadUrl);
        foreach (var u in game.FallbackDownloadUrls) AddUrl(u);

        string bestVer = StripVersionPrefix(best.Version);
        string resolvedTranslator = FirstNonEmpty(best.Author, game.TranslatorTeam, game.TranslationAuthor);

        game.DownloadUrl = orderedUrls.Count > 0 ? orderedUrls[0] : game.DownloadUrl;
        game.FallbackDownloadUrls = orderedUrls.Skip(1).ToList();
        if (best.FileSizeBytes > 0)
        {
            game.FileSizeBytes = best.FileSizeBytes;
            game.SizeText = FormatSize(best.FileSizeBytes, game.SizeText);
        }
        if (string.IsNullOrWhiteSpace(game.Version))
        {
            game.Version = "1.0";
        }
        game.InternalBuild = FirstNonEmpty(best.InternalBuild, game.InternalBuild);
        game.HasTranslation = true;
        game.IsTranslationRelease = true;
        game.IsRussianTranslation = true;
        game.TranslationReleaseId = best.Id > 0 ? best.Id : game.TranslationReleaseId;
        game.TranslationAuthor = resolvedTranslator;
        game.TranslatorTeam = resolvedTranslator;
        game.IsStormTeam = game.IsStormTeam || resolvedTranslator.Contains("STORM", StringComparison.OrdinalIgnoreCase);
        game.TranslationVersion = FirstNonEmpty(bestVer, game.TranslationVersion);
        game.TranslationType = FirstNonEmpty(best.TranslationType, game.TranslationType);
        game.TranslationProgress = best.Progress ?? game.TranslationProgress;
        game.Changelog = FirstNonEmpty(best.Changelog, game.Changelog);
        game.Fixes = FirstNonEmpty(best.Fixes, game.Fixes);
        game.TranslationNotes = FirstNonEmpty(best.Notes, game.TranslationNotes);
        game.TranslationFileName = FirstNonEmpty(best.FileName, game.TranslationFileName);
        game.TranslationFileUrl = FirstNonEmpty(ResolveHostUrl(host, best.FileUrl), game.TranslationFileUrl);
        game.CreatedAt = FirstNonEmpty(best.CreatedAt, game.CreatedAt);
        if (best.Downloads > 0 && game.Downloads <= 0) game.Downloads = best.Downloads;
        if (string.IsNullOrWhiteSpace(game.Description)) game.Description = game.TranslationNotes;
        if (!game.TextLangs.Any(l => l.Contains("ru", StringComparison.OrdinalIgnoreCase)))
        {
            game.TextLangs.Add("ru");
        }
    }

    private static (string? CodeName, string? SerialId) ExtractCodeNameAndSerialId(string finalTitle)
    {
        if (string.IsNullOrWhiteSpace(finalTitle)) return (null, null);
        var fullMatch = s_fullParenMetaRegex.Match(finalTitle);
        if (fullMatch.Success)
        {
            return (fullMatch.Groups[1].Value.Trim().ToUpperInvariant(),
                    fullMatch.Groups[2].Value.Trim().ToUpperInvariant());
        }
        var codeMatch = s_codeNameRegex.Match(finalTitle);
        var serialMatch = s_parenSerialHexRegex.Match(finalTitle);
        return (codeMatch.Success ? codeMatch.Groups[1].Value.Trim().ToUpperInvariant() : null,
                serialMatch.Success ? serialMatch.Groups[1].Value.Trim().ToUpperInvariant() : null);
    }

    public static List<string> SplitRegionStrings(IEnumerable<string>? rawRegions)
    {
        var result = new List<string>();
        if (rawRegions == null) return result;
        foreach (string item in rawRegions)
        {
            if (string.IsNullOrWhiteSpace(item)) continue;
            foreach (string part in item.Split([',', '/', '|'], StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
            {
                if (!string.IsNullOrWhiteSpace(part) && !result.Contains(part, StringComparer.OrdinalIgnoreCase))
                {
                    result.Add(part);
                }
            }
        }
        return result;
    }

    private static List<string> ExtractRegions(JsonElement o, string finalTitle)
    {
        var fromJson = SplitRegionStrings(GetStringList(o, "regions"));
        if (fromJson.Count > 0)
        {
            return fromJson;
        }
        string regionsStr = GetString(o, "regions");
        if (!string.IsNullOrWhiteSpace(regionsStr))
        {
            var split = SplitRegionStrings([regionsStr]);
            if (split.Count > 0) return split;
        }
        string regionLabel = FirstNonEmpty(GetString(o, "regionLabel"), GetString(o, "region"));
        if (!string.IsNullOrWhiteSpace(regionLabel))
        {
            var split = SplitRegionStrings([regionLabel]);
            if (split.Count > 0) return split;
        }
        if (!string.IsNullOrWhiteSpace(finalTitle))
        {
            var tags = s_regionTagRegex.Matches(finalTitle)
                .Select(m => m.Groups[1].Value.ToUpperInvariant())
                .Distinct(StringComparer.OrdinalIgnoreCase)
                .ToList();
            if (tags.Count > 0) return tags;
        }
        return [];
    }

    private static ParsedModTranslation ParseModsTranslationInfo(JsonElement modsArray)
    {
        if (modsArray.ValueKind != JsonValueKind.Array || modsArray.GetArrayLength() == 0)
        {
            return new ParsedModTranslation(null, null, null);
        }

        string? legacyStubInfo = null;

        foreach (var modObj in modsArray.EnumerateArray())
        {
            if (modObj.ValueKind != JsonValueKind.Object) continue;
            string name = GetString(modObj, "name").Trim();
            string desc = GetString(modObj, "description").Trim();
            string type = GetString(modObj, "type").Trim();
            string lang = GetString(modObj, "lang").Trim();

            bool nameRelevant = name.Contains("RUS", StringComparison.OrdinalIgnoreCase) ||
                                name.Contains("MOD", StringComparison.OrdinalIgnoreCase) ||
                                name.Contains("Перевод", StringComparison.OrdinalIgnoreCase) ||
                                name.Contains("Озвучка", StringComparison.OrdinalIgnoreCase);
            bool isLegacyRusStub = lang.Equals("RUS", StringComparison.OrdinalIgnoreCase) ||
                                   lang.Equals("RU", StringComparison.OrdinalIgnoreCase);

            if (!nameRelevant && string.IsNullOrWhiteSpace(desc) && !isLegacyRusStub)
            {
                continue;
            }

            if (string.IsNullOrWhiteSpace(desc))
            {
                if (isLegacyRusStub || nameRelevant)
                {
                    string stubLabel = !string.IsNullOrWhiteSpace(name)
                        ? name
                        : string.Join(" ", new[] { type, lang }.Where(s => !string.IsNullOrWhiteSpace(s)));
                    if (legacyStubInfo == null && !string.IsNullOrWhiteSpace(stubLabel))
                    {
                        legacyStubInfo = stubLabel;
                    }
                }
                continue;
            }

            string cleaned = s_leadingModPrefixRegex.Replace(desc, "").Trim();
            if (string.IsNullOrWhiteSpace(cleaned)) continue;

            string? sep = cleaned.Contains(" - ", StringComparison.Ordinal) ? " - "
                        : (cleaned.Contains('-', StringComparison.Ordinal) ? "-" : null);

            if (sep != null)
            {
                int sepIdx = cleaned.IndexOf(sep, StringComparison.Ordinal);
                string? translator = cleaned[..sepIdx].Trim();
                if (string.IsNullOrWhiteSpace(translator)) translator = null;
                string afterSep = cleaned[(sepIdx + sep.Length)..].Trim();
                int openParenIdx = afterSep.IndexOf('(');
                string middleText = (openParenIdx >= 0 ? afterSep[..openParenIdx] : afterSep).Trim();
                string parenText = string.Empty;
                if (openParenIdx >= 0)
                {
                    string tail = afterSep[(openParenIdx + 1)..];
                    int closeIdx = tail.IndexOf(')');
                    parenText = (closeIdx >= 0 ? tail[..closeIdx] : tail).Trim();
                }

                string? version;
                if (s_dateDdMmYyyyRegex.IsMatch(middleText))
                {
                    string v = StripVersionPrefix(parenText);
                    version = string.IsNullOrWhiteSpace(v) ? null : v;
                }
                else if (!string.IsNullOrWhiteSpace(middleText))
                {
                    string v = StripVersionPrefix(middleText);
                    version = string.IsNullOrWhiteSpace(v) ? null : v;
                }
                else
                {
                    string v = StripVersionPrefix(parenText);
                    version = string.IsNullOrWhiteSpace(v) ? null : v;
                }

                return new ParsedModTranslation(translator, version, desc);
            }

            int parenOpen = cleaned.IndexOf('(');
            if (parenOpen >= 0)
            {
                string? translator = cleaned[..parenOpen].Trim();
                if (string.IsNullOrWhiteSpace(translator)) translator = null;
                string tail = cleaned[(parenOpen + 1)..];
                int parenClose = tail.IndexOf(')');
                string parenText = (parenClose >= 0 ? tail[..parenClose] : tail).Trim();
                string v = StripVersionPrefix(parenText);
                return new ParsedModTranslation(translator, string.IsNullOrWhiteSpace(v) ? null : v, desc);
            }

            return new ParsedModTranslation(cleaned, null, desc);
        }

        if (legacyStubInfo != null)
        {
            return new ParsedModTranslation(null, null, legacyStubInfo);
        }

        return new ParsedModTranslation(null, null, null);
    }

    public static string StripVersionPrefix(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        string s = s_dashNormalizeRegex.Replace(raw, "-").Trim();
        while (s.Length > 0 && (s[0] == 'v' || s[0] == 'V'))
        {
            s = s[1..].TrimStart();
        }
        return s.Trim();
    }

    public static string NormalizeBaseGameVersion(string? raw)
    {
        string clean = StripVersionPrefix(raw);
        if (string.IsNullOrWhiteSpace(clean)) return string.Empty;
        return s_trailingMultiZeroMinorRegex.Replace(clean, "$1.0");
    }

    private static bool IsTranslationOrModMarkerGroup(string inner)
    {
        return s_modTransGroupMarkerRegex.IsMatch(inner) || s_thirdPartyTeamRegex.IsMatch(inner);
    }

    public static string? ExtractBaseGameVersion(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return null;
        string noExt = s_romExtStripRegex.Replace(raw.Trim(), string.Empty);
        string sanitized = s_dashNormalizeRegex.Replace(noExt, "-");
        sanitized = s_dateDdMmYyyyRegex.Replace(sanitized, " ");
        sanitized = s_dateYyyyMmDdRegex.Replace(sanitized, " ");

        foreach (Match m in s_parenCaptureRegex.Matches(sanitized))
        {
            string inner = m.Groups[1].Value.Trim();
            int sepIdx = inner.IndexOf(" - ", StringComparison.Ordinal);
            if (sepIdx <= 0 || IsTranslationOrModMarkerGroup(inner)) continue;
            string firstSeg = inner[..sepIdx].Trim();
            var revMatch = s_revTagRegex.Match(firstSeg);
            if (revMatch.Success && string.Equals(firstSeg, revMatch.Value.Trim(), StringComparison.OrdinalIgnoreCase))
            {
                string tok = revMatch.Groups[1].Value.Trim();
                string normTok = tok.Length == 1 && char.IsLetter(tok[0]) ? tok.ToUpperInvariant() : tok;
                return $"Rev {normTok}";
            }
            if (s_canonicalTupleVerRegex.IsMatch(firstSeg) && !s_year4DigitsRegex.IsMatch(firstSeg))
            {
                string norm = NormalizeBaseGameVersion(firstSeg);
                if (!string.IsNullOrWhiteSpace(norm)) return norm;
            }
        }

        int firstStrippedPos = int.MaxValue;
        var remaining = new List<(int Pos, string Inner)>();
        foreach (Match m in s_bracketGroupRegex.Matches(sanitized))
        {
            string inner = (m.Groups[1].Success ? m.Groups[1].Value : m.Groups[2].Value).Trim();
            if (string.IsNullOrWhiteSpace(inner)) continue;
            if (IsTranslationOrModMarkerGroup(inner))
            {
                if (m.Index < firstStrippedPos) firstStrippedPos = m.Index;
            }
            else
            {
                remaining.Add((m.Index, inner));
            }
        }

        foreach (var (_, inner) in remaining)
        {
            var revMatch = s_revTagRegex.Match(inner);
            if (revMatch.Success)
            {
                string tok = revMatch.Groups[1].Value.Trim();
                string normTok = tok.Length == 1 && char.IsLetter(tok[0]) ? tok.ToUpperInvariant() : tok;
                return $"Rev {normTok}";
            }
        }

        foreach (var (pos, inner) in remaining)
        {
            if (pos > firstStrippedPos) continue;
            var vm = s_standaloneDottedVerRegex.Match(inner);
            if (!vm.Success) continue;
            string cand = (vm.Groups[1].Success ? vm.Groups[1].Value : vm.Groups[2].Value).Trim();
            if (!string.IsNullOrWhiteSpace(cand) && !s_year4DigitsRegex.IsMatch(cand))
            {
                string norm = NormalizeBaseGameVersion(cand);
                if (!string.IsNullOrWhiteSpace(norm)) return norm;
            }
        }

        return null;
    }

    public static string StripHtmlTagsAndEntities(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        string text = s_htmlLineBreakRegex.Replace(raw, "\n");
        text = s_htmlListItemRegex.Replace(text, "- ");
        text = s_htmlTagRegex.Replace(text, string.Empty);
        text = text
            .Replace("&nbsp;", " ", StringComparison.OrdinalIgnoreCase)
            .Replace("&amp;", "&", StringComparison.OrdinalIgnoreCase)
            .Replace("&lt;", "<", StringComparison.OrdinalIgnoreCase)
            .Replace("&gt;", ">", StringComparison.OrdinalIgnoreCase)
            .Replace("&quot;", "\"", StringComparison.OrdinalIgnoreCase)
            .Replace("&apos;", "'", StringComparison.OrdinalIgnoreCase)
            .Replace("&#39;", "'", StringComparison.Ordinal)
            .Replace("&ndash;", "-", StringComparison.OrdinalIgnoreCase)
            .Replace("&mdash;", "-", StringComparison.OrdinalIgnoreCase);

        text = s_numericEntityDecRegex.Replace(text, m =>
        {
            if (int.TryParse(m.Groups[1].Value, NumberStyles.Integer, CultureInfo.InvariantCulture, out int code) &&
                code is >= 1 and <= 0x10FFFF)
            {
                return code is >= 0x2012 and <= 0x2015 ? "-" : char.ConvertFromUtf32(code);
            }
            return m.Value;
        });

        text = s_numericEntityHexRegex.Replace(text, m =>
        {
            if (int.TryParse(m.Groups[1].Value, NumberStyles.HexNumber, CultureInfo.InvariantCulture, out int code) &&
                code is >= 1 and <= 0x10FFFF)
            {
                return code is >= 0x2012 and <= 0x2015 ? "-" : char.ConvertFromUtf32(code);
            }
            return m.Value;
        });

        text = s_dashNormalizeRegex.Replace(text, "-");
        var lines = text.Split(['\r', '\n'], StringSplitOptions.RemoveEmptyEntries)
            .Select(l => l.Trim())
            .Where(l => l.Length > 0);
        return string.Join("\n", lines);
    }

    private static string BuildRemoteTargetKey(SgwCatalogGame game)
    {
        bool isTrans = game.IsTranslationRelease || game.HasTranslation || game.IsRussianTranslation;
        string idKey = game.GameId > 0
            ? $"id:{game.GameId}"
            : $"title:{NormalizeTitle(game.Title)}";
        int relId = isTrans ? game.TranslationReleaseId : 0;
        return $"{game.Platform}|{idKey}|{isTrans}|{relId}";
    }

    public IReadOnlyDictionary<string, SgwGameUpdateInfo> FindUpdatesForLibrary(
        IReadOnlyList<N64RomRecord> library,
        IReadOnlyList<SgwCatalogGame> catalog)
    {
        var result = new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
        if (library.Count == 0 || catalog.Count == 0) return result;

        var metaMap = LoadInstalledMetaMap();
        var translationEntries = catalog
            .Where(g => g.IsTranslationRelease || g.HasTranslation || g.IsRussianTranslation)
            .ToList();
        var mainEntries = catalog
            .Where(g => !g.IsTranslationRelease && !g.HasTranslation && !g.IsRussianTranslation)
            .ToList();

        var upToDateTargets = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var pendingByTarget = new Dictionary<string, List<(SgwGameUpdateInfo Info, SgwInstalledMeta? Meta)>>(StringComparer.OrdinalIgnoreCase);

        foreach (var rom in library)
        {
            if (string.IsNullOrWhiteSpace(rom.FilePath)) continue;

            var meta = ResolveInstalledMeta(rom, metaMap);
            var localRegions = ExtractLocalRegions(rom, meta);
            string localVer = ExtractLocalVersion(rom, meta);
            bool localTranslated = HasRussianTranslationMarker(rom, meta);
            bool localStormTeam = IsRomStormTeam(rom, meta);

            if (localTranslated)
            {
                var compatibleTrans = translationEntries
                    .Where(g => TranslatorsCompatible(rom, meta, localStormTeam, g))
                    .ToList();
                SgwCatalogGame? transMatch = FindBestEditionMatch(rom, meta, localRegions, compatibleTrans, preferMetaId: meta?.IsTranslated == true);
                if (transMatch != null)
                {
                    string targetKey = BuildRemoteTargetKey(transMatch);
                    string remoteEffectiveVer = FirstNonEmpty(transMatch.CleanTranslationVersion, transMatch.CleanVersion);
                    bool exactHash = IsExactRomHashMatch(rom, transMatch);
                    bool metaUpToDate = IsMetaUpToDateForGame(meta, transMatch, remoteEffectiveVer);
                    bool newer = IsRemoteVersionOrBuildNewer(localVer, remoteEffectiveVer, meta, transMatch);
                    if (exactHash || metaUpToDate || !newer)
                    {
                        upToDateTargets.Add(targetKey);
                    }
                    else if (transMatch.FileExists && !string.IsNullOrWhiteSpace(transMatch.DownloadUrl))
                    {
                        string curVer = string.IsNullOrWhiteSpace(localVer) ? "1.0" : localVer;
                        var info = new SgwGameUpdateInfo(
                            LocalRom: rom,
                            RemoteGame: transMatch,
                            Kind: SgwUpdateKind.TranslationUpdate,
                            LocalVersion: curVer,
                            RemoteVersion: remoteEffectiveVer,
                            Summary: !string.IsNullOrWhiteSpace(transMatch.Changelog) ? transMatch.Changelog : $"{curVer} -> {remoteEffectiveVer}"
                        );
                        if (!pendingByTarget.TryGetValue(targetKey, out var list))
                        {
                            list = new List<(SgwGameUpdateInfo, SgwInstalledMeta?)>(2);
                            pendingByTarget[targetKey] = list;
                        }
                        list.Add((info, meta));
                    }
                }
                continue;
            }

            SgwCatalogGame? mainMatch = FindBestEditionMatch(rom, meta, localRegions, mainEntries, preferMetaId: meta != null && !meta.IsTranslated);
            if (mainMatch != null)
            {
                string targetKey = BuildRemoteTargetKey(mainMatch);
                string remoteEffectiveVer = mainMatch.CleanVersion;
                bool exactHash = IsExactRomHashMatch(rom, mainMatch);
                bool metaUpToDate = IsMetaUpToDateForGame(meta, mainMatch, remoteEffectiveVer);
                bool newer = IsRemoteVersionOrBuildNewer(localVer, remoteEffectiveVer, meta, mainMatch);
                if (exactHash || metaUpToDate || !newer)
                {
                    upToDateTargets.Add(targetKey);
                }
                else if (mainMatch.FileExists && !string.IsNullOrWhiteSpace(mainMatch.DownloadUrl))
                {
                    string curVer = string.IsNullOrWhiteSpace(localVer) ? "1.0" : localVer;
                    var info = new SgwGameUpdateInfo(
                        LocalRom: rom,
                        RemoteGame: mainMatch,
                        Kind: SgwUpdateKind.VersionUpdate,
                        LocalVersion: curVer,
                        RemoteVersion: remoteEffectiveVer,
                        Summary: !string.IsNullOrWhiteSpace(mainMatch.Changelog) ? mainMatch.Changelog : $"{curVer} -> {remoteEffectiveVer}"
                    );
                    if (!pendingByTarget.TryGetValue(targetKey, out var list))
                    {
                        list = new List<(SgwGameUpdateInfo, SgwInstalledMeta?)>(2);
                        pendingByTarget[targetKey] = list;
                    }
                    list.Add((info, meta));
                }
            }
        }

        foreach (var kv in pendingByTarget)
        {
            if (upToDateTargets.Contains(kv.Key) || kv.Value.Count == 0) continue;
            var chosen = kv.Value[0];
            for (int i = 1; i < kv.Value.Count; i++)
            {
                var cand = kv.Value[i];
                int chosenMetaId = chosen.Meta?.GameId == chosen.Info.RemoteGame.GameId && chosen.Info.RemoteGame.GameId > 0 ? 1 : 0;
                int candMetaId = cand.Meta?.GameId == cand.Info.RemoteGame.GameId && cand.Info.RemoteGame.GameId > 0 ? 1 : 0;
                if (candMetaId != chosenMetaId)
                {
                    if (candMetaId > chosenMetaId) chosen = cand;
                    continue;
                }
                if (TryCompareVersions(cand.Info.LocalVersion, chosen.Info.LocalVersion, out int verCmp) && verCmp > 0)
                {
                    chosen = cand;
                }
            }
            result[chosen.Info.LocalRom.FilePath] = chosen.Info;
        }

        return result;
    }

    public SgwEntryStatus EvaluateGameStatus(
        SgwCatalogGame game,
        IReadOnlyList<N64RomRecord> library,
        IReadOnlyDictionary<string, SgwGameUpdateInfo> updates)
        => EvaluateGameStatus(game, library, updates.Values.ToList());

    public SgwEntryStatus EvaluateGameStatus(
        SgwCatalogGame game,
        IReadOnlyList<N64RomRecord> library,
        IReadOnlyList<SgwRomUpdateCandidate> updates)
        => EvaluateGameStatus(
            game,
            library,
            updates.Select(u => new SgwGameUpdateInfo(u.LocalRom, u.RemoteGame, u.Kind, u.LocalVersion, u.RemoteVersion, u.Summary)).ToList());

    public SgwEntryStatus EvaluateGameStatus(
        SgwCatalogGame game,
        IReadOnlyList<N64RomRecord> library,
        IReadOnlyList<SgwGameUpdateInfo> updates)
    {
        foreach (var upd in updates)
        {
            if (DoesUpdateMatchCatalogGame(upd, game))
            {
                return SgwEntryStatus.UpdateAvailable;
            }
        }

        var metaMap = LoadInstalledMetaMap();
        bool gameIsTranslated = game.IsTranslationRelease || game.HasTranslation || game.IsRussianTranslation;
        string remoteVer = gameIsTranslated
            ? FirstNonEmpty(game.CleanTranslationVersion, game.CleanVersion)
            : game.CleanVersion;
        var remoteRegions = SplitRegionStrings(game.Regions);

        foreach (var rom in library)
        {
            if (!IsPlatformCompatible(rom.Platform, game.Platform)) continue;

            if (!string.IsNullOrWhiteSpace(rom.Md5) && !string.IsNullOrWhiteSpace(game.Md5) &&
                string.Equals(rom.Md5.Trim(), game.Md5.Trim(), StringComparison.OrdinalIgnoreCase))
            {
                return SgwEntryStatus.Installed;
            }

            var meta = ResolveInstalledMeta(rom, metaMap);
            bool localTranslated = HasRussianTranslationMarker(rom, meta);
            if (localTranslated == gameIsTranslated &&
                (!localTranslated || TranslatorsCompatible(rom, meta, IsRomStormTeam(rom, meta), game)) &&
                IsExactRomHashMatch(rom, game))
            {
                return SgwEntryStatus.Installed;
            }

            if (meta != null && meta.GameId > 0)
            {
                if (meta.GameId == game.GameId)
                {
                    bool sameRelease = game.TranslationReleaseId <= 0 || meta.ReleaseId <= 0 || meta.ReleaseId == game.TranslationReleaseId;
                    bool sameEdition = meta.IsTranslated == gameIsTranslated;
                    string metaVer = FirstNonEmpty(meta.TranslationVersion, meta.Version);
                    if (sameRelease && sameEdition && !IsRemoteNewer(metaVer, remoteVer))
                    {
                        return SgwEntryStatus.Installed;
                    }
                }
                continue;
            }

            // Pre-existing local ROM (no sgw_installed_meta.json entry): strict 1-to-1 edition match
            if (!TitlesMatch(rom, game) && !CodesAndTitleOverlap(rom, game)) continue;

            if (localTranslated != gameIsTranslated) continue;
            if (localTranslated && !TranslatorsCompatible(rom, null, IsRomStormTeam(rom, null), game)) continue;

            var localRegions = ExtractLocalRegions(rom, null);
            if (!RegionsIntersect(localRegions, remoteRegions)) continue;

            string localVer = ExtractLocalVersion(rom, null);
            if (VersionsEqualForStatus(localVer, remoteVer))
            {
                return SgwEntryStatus.Installed;
            }
        }

        return SgwEntryStatus.NotInstalled;
    }

    public bool IsCatalogGameInstalled(SgwCatalogGame game, IReadOnlyList<N64RomRecord> library)
        => EvaluateGameStatus(game, library, Array.Empty<SgwGameUpdateInfo>()) == SgwEntryStatus.Installed;

    public bool IsInstalledAsTranslated(string filePath, string? md5 = null)
    {
        if (string.IsNullOrWhiteSpace(filePath)) return false;
        var metaMap = LoadInstalledMetaMap();
        if (metaMap.TryGetValue(filePath, out var meta))
        {
            return meta.IsTranslated;
        }
        if (!string.IsNullOrWhiteSpace(md5))
        {
            var byMd5 = metaMap.Values.FirstOrDefault(m => !string.IsNullOrWhiteSpace(m.Md5) && string.Equals(m.Md5, md5, StringComparison.OrdinalIgnoreCase));
            if (byMd5 != null) return byMd5.IsTranslated;
        }
        return false;
    }

    public static bool HasRussianTranslationMarker(N64RomRecord rom, SgwInstalledMeta? meta = null)
    {
        if (meta is { IsTranslated: true } || meta is { IsStormTeam: true }) return true;
        if (string.Equals(rom.Region, "Russia", StringComparison.OrdinalIgnoreCase)) return true;
        string name = rom.FileName ?? string.Empty;
        string title = rom.Title ?? string.Empty;
        string upper = s_dashNormalizeRegex.Replace(name, "-").ToUpperInvariant();
        string upperTitle = s_dashNormalizeRegex.Replace(title, "-").ToUpperInvariant();
        if (upper.Contains("[RUS]") || upper.Contains("[M. RUS]") || upper.Contains("(RU)") || upper.Contains("[RU]") || upper.Contains("(RUS)") ||
            upper.Contains("MOD - M. RUS") || upper.Contains("MOD - RUS") || upper.Contains("MOD-RUS") ||
            upperTitle.Contains("MOD - M. RUS") || upperTitle.Contains("MOD - RUS") || upperTitle.Contains("MOD-RUS"))
        {
            return true;
        }
        return s_translationMarkerRegex.IsMatch(name) ||
               s_cyrillicRegex.IsMatch(name) ||
               s_translationMarkerRegex.IsMatch(title) ||
               s_cyrillicRegex.IsMatch(title);
    }

    public static bool IsRomStormTeam(N64RomRecord rom, SgwInstalledMeta? meta = null)
    {
        if (meta != null)
        {
            if (meta.IsStormTeam) return true;
            if (!string.IsNullOrWhiteSpace(meta.TranslatorTeam))
            {
                return meta.TranslatorTeam.Contains("STORM", StringComparison.OrdinalIgnoreCase);
            }
        }
        string name = rom.FileName ?? string.Empty;
        string title = rom.Title ?? string.Empty;
        return name.Contains("STORM TEAM", StringComparison.OrdinalIgnoreCase) ||
               name.Contains("STORM_TEAM", StringComparison.OrdinalIgnoreCase) ||
               title.Contains("STORM TEAM", StringComparison.OrdinalIgnoreCase);
    }

    private static bool TranslatorsCompatible(N64RomRecord rom, SgwInstalledMeta? meta, bool localStormTeam, SgwCatalogGame game)
    {
        bool gameIsTranslated = game.IsTranslationRelease || game.HasTranslation || game.IsRussianTranslation;
        if (!gameIsTranslated) return false;
        if (localStormTeam) return game.IsStormTeam;

        string remoteTeam = game.EffectiveTranslator?.Trim() ?? string.Empty;
        if (meta != null && !string.IsNullOrWhiteSpace(meta.TranslatorTeam))
        {
            if (game.IsStormTeam) return false;
            if (!string.IsNullOrWhiteSpace(remoteTeam))
            {
                return string.Equals(meta.TranslatorTeam.Trim(), remoteTeam, StringComparison.OrdinalIgnoreCase);
            }
            return true;
        }

        string nameAndTitle = $"{rom.FileName} {rom.Title}";
        Match thirdPartyMatch = s_thirdPartyTeamRegex.Match(nameAndTitle);
        if (thirdPartyMatch.Success)
        {
            if (game.IsStormTeam) return false;
            if (!string.IsNullOrWhiteSpace(remoteTeam))
            {
                return remoteTeam.Contains(thirdPartyMatch.Groups[1].Value, StringComparison.OrdinalIgnoreCase);
            }
            return true;
        }

        // Pre-existing [MOD - M. RUS] / [RUS] / (RUS) ROM without explicit team tag can match STORM TEAM translations
        return true;
    }

    public Task<SgwDownloadResult> DownloadToCacheDirectoryAsync(
        SgwCatalogGame game,
        string targetDir,
        N64RomLibrary library,
        IProgress<SgwDownloadProgress>? progress = null,
        CancellationToken ct = default)
        => DownloadCoreAsync(game, null, library, targetDir, isCacheOnly: true, progress, ct);

    public Task<SgwDownloadResult> DownloadOrUpdateRomAsync(
        SgwCatalogGame game,
        N64AppSettings settings,
        N64RomLibrary library,
        N64RomRecord? replacingRom = null,
        IProgress<SgwDownloadProgress>? progress = null,
        CancellationToken ct = default)
        => DownloadCoreAsync(game, settings, library, ResolveTargetDirectory(settings, replacingRom), isCacheOnly: false, progress, ct, replacingRom);

    private async Task<SgwDownloadResult> DownloadCoreAsync(
        SgwCatalogGame game,
        N64AppSettings? settings,
        N64RomLibrary library,
        string targetDir,
        bool isCacheOnly,
        IProgress<SgwDownloadProgress>? progress = null,
        CancellationToken ct = default,
        N64RomRecord? replacingRom = null)
    {
        var candidates = BuildDownloadCandidates(game);
        if (candidates.Count == 0)
        {
            return new SgwDownloadResult(false, null, string.Empty, N64Loc.T("SgwMissingDownloadUrl"));
        }

        if ((game.IsTranslationRelease || game.HasTranslation) && game.TranslationReleaseId > 0)
        {
            _ = PingTranslationDownloadCountAsync(game.BaseHost, game.TranslationReleaseId);
        }

        string downloadsCacheDir = Path.Combine(StormN64Paths.CacheDirectory, "downloads");
        Directory.CreateDirectory(downloadsCacheDir);
        string tempRawPath = Path.Combine(downloadsCacheDir, $"sgw_{game.GameId}_{game.TranslationReleaseId}_{Guid.NewGuid():N}.part");
        string? stagedRomPath = null;

        try
        {
            string? headerFileName = null;
            bool downloaded = false;
            string? lastError = null;
            int? lastStatus = null;
            bool all404 = true;

            for (int urlIdx = 0; urlIdx < candidates.Count; urlIdx++)
            {
                string url = candidates[urlIdx];
                ct.ThrowIfCancellationRequested();

                if (urlIdx > 0 && File.Exists(tempRawPath))
                {
                    try { File.Delete(tempRawPath); } catch { }
                }

                bool useRange = true;
                for (int attempt = 0; attempt < 2; attempt++)
                {
                    ct.ThrowIfCancellationRequested();
                    bool retryWithoutRange = false;
                    try
                    {
                        var outcome = await StreamDownloadWithResumeAsync(
                            url,
                            tempRawPath,
                            useRange,
                            game.FileSizeBytes,
                            progress,
                            ct).ConfigureAwait(false);

                        if (outcome.StatusCode != 404)
                        {
                            all404 = false;
                        }
                        lastStatus = outcome.StatusCode;

                        if (outcome.StatusCode == 416)
                        {
                            if (File.Exists(tempRawPath)) File.Delete(tempRawPath);
                            if (useRange)
                            {
                                useRange = false;
                                retryWithoutRange = true;
                            }
                            else
                            {
                                lastError = "HTTP 416";
                            }
                        }
                        else if (outcome.Success)
                        {
                            headerFileName = outcome.FileName;
                            downloaded = true;
                            break;
                        }
                        else
                        {
                            lastError = outcome.ErrorMessage ?? $"HTTP {outcome.StatusCode}";
                        }
                    }
                    catch (OperationCanceledException)
                    {
                        throw;
                    }
                    catch (Exception ex)
                    {
                        all404 = false;
                        lastError = ex.Message;
                    }

                    if (!retryWithoutRange) break;
                }

                if (downloaded) break;
            }

            if (downloaded && File.Exists(tempRawPath) && game.FileSizeBytes > 0 && new FileInfo(tempRawPath).Length != game.FileSizeBytes)
        {
            try { File.Delete(tempRawPath); } catch { }
            return new SgwDownloadResult(false, null, string.Empty, $"Incomplete download: expected {game.FileSizeBytes} bytes");
        }
        if (!downloaded || !File.Exists(tempRawPath) || new FileInfo(tempRawPath).Length == 0)
            {
                if (all404)
                {
                    return new SgwDownloadResult(false, null, string.Empty, N64Loc.T("CatalogHttp404Error"), 404);
                }
                return new SgwDownloadResult(false, null, string.Empty, lastError ?? N64Loc.T("CommonError"), lastStatus);
            }

            if (LooksLikeHtmlResponse(tempRawPath))
            {
                return new SgwDownloadResult(false, null, string.Empty, N64Loc.T("SgwHtmlInsteadOfRom"));
            }

            Directory.CreateDirectory(targetDir);

            string preferredExt = DefaultExtensionForPlatform(game.Platform);
            string baseFileName = FirstNonEmpty(
                headerFileName,
                game.TranslationFileName,
                SanitizeFileName(game.Title) + preferredExt);

            string finalRomFileName;
            stagedRomPath = Path.Combine(targetDir, $".sgw_stage_{Guid.NewGuid():N}.tmp");

            if (IsZipArchiveMagic(tempRawPath))
            {
                progress?.Report(new SgwDownloadProgress(1, 1, 0, N64Loc.T("SgwExtractingArchive")));
                if (!ExtractFirstRomEntrySafe(tempRawPath, stagedRomPath, targetDir, out string extractedEntryName))
                {
                    return new SgwDownloadResult(false, null, string.Empty, N64Loc.T("SgwArchiveNoValidRom"));
                }
                finalRomFileName = SanitizeFileName(extractedEntryName);
            }
            else if (IsSevenZMagic(tempRawPath) || IsRarMagic(tempRawPath) ||
                     baseFileName.EndsWith(".7z", StringComparison.OrdinalIgnoreCase) ||
                     baseFileName.EndsWith(".rar", StringComparison.OrdinalIgnoreCase))
            {
                progress?.Report(new SgwDownloadProgress(1, 1, 0, N64Loc.T("SgwExtractingArchive")));
                if (!ExtractFirstRomFromExternalArchive(tempRawPath, stagedRomPath, targetDir, downloadsCacheDir, out string extractedEntryName))
                {
                    return new SgwDownloadResult(false, null, string.Empty, N64Loc.T("SgwArchiveNoValidRom"));
                }
                finalRomFileName = SanitizeFileName(extractedEntryName);
            }
            else
            {
                finalRomFileName = SanitizeFileName(baseFileName);
                string ext = Path.GetExtension(finalRomFileName).ToLowerInvariant();
                if (ext is not (".z64" or ".n64" or ".v64" or ".ndd" or ".d64" or ".wad" or ".cmd" or ".u3" or ".u1"))
                {
                    finalRomFileName = Path.GetFileNameWithoutExtension(finalRomFileName) + preferredExt;
                }
                File.Move(tempRawPath, stagedRomPath, overwrite: true);
            }

            if (!File.Exists(stagedRomPath) || new FileInfo(stagedRomPath).Length < 512 ||
                LooksLikeHtmlResponse(stagedRomPath) ||
                !library.VerifyRomPayload(stagedRomPath, finalRomFileName))
            {
                return new SgwDownloadResult(false, null, string.Empty, N64Loc.T("SgwStagedVerifyFailed"));
            }

            string targetPath = Path.GetFullPath(Path.Combine(targetDir, finalRomFileName));
            string fullTargetDir = Path.GetFullPath(targetDir).TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar) + Path.DirectorySeparatorChar;
            if (!targetPath.StartsWith(fullTargetDir, StringComparison.OrdinalIgnoreCase))
            {
                return new SgwDownloadResult(false, null, string.Empty, N64Loc.T("SgwUnsafeDestName"));
            }

            // Migrate saves/states/cheats/covers/metadata BEFORE deleting old ROM
            if (!isCacheOnly && replacingRom != null && settings != null)
            {
                progress?.Report(new SgwDownloadProgress(1, 1, 0, N64Loc.T("SgwMigratingSaves")));
                MigrateAllRomUserData(replacingRom, targetPath, settings);

                if (!string.IsNullOrWhiteSpace(replacingRom.FilePath) && File.Exists(replacingRom.FilePath))
                {
                    File.Delete(replacingRom.FilePath);
                }
            }

            // Clean replacement at exact clean targetPath (never _updated, never renaming old file)
            if (File.Exists(targetPath))
            {
                File.Delete(targetPath);
            }

            File.Move(stagedRomPath, targetPath, overwrite: true);
            stagedRomPath = null;

            if (!File.Exists(targetPath) || new FileInfo(targetPath).Length == 0)
            {
                return new SgwDownloadResult(false, null, string.Empty, N64Loc.T("SgwFinalVerifyFailed"));
            }

            if (isCacheOnly)
            {
                return new SgwDownloadResult(true, null, targetPath, null, 200);
            }

            N64RomRecord? newRecord = replacingRom != null
                ? library.ReplaceRomRecord(replacingRom.FilePath, targetPath)
                : library.ImportSingleFile(targetPath);

            if (newRecord == null)
            {
                return new SgwDownloadResult(false, null, targetPath, N64Loc.T("SgwInspectFailed"));
            }

            if (replacingRom != null)
            {
                MigrateCoverIfNeeded(replacingRom, newRecord, library);
            }

            RecordInstalledMeta(targetPath, newRecord, game, replacingRom?.FilePath);
            if (settings != null) N64SettingsStore.Save(settings);

            return new SgwDownloadResult(true, newRecord, targetPath, null, 200);
        }
        finally
        {
            try { if (File.Exists(tempRawPath)) File.Delete(tempRawPath); } catch { }
            try { if (!string.IsNullOrEmpty(stagedRomPath) && File.Exists(stagedRomPath)) File.Delete(stagedRomPath); } catch { }
        }
    }

    public Task<string?> EnsureCatalogCoverCachedAsync(SgwCatalogGame game, CancellationToken ct = default)
        => GetOrDownloadCoverPathAsync(game, ct);

    public async Task<string?> GetOrDownloadCoverPathAsync(SgwCatalogGame game, CancellationToken ct = default)
    {
        if (game.GameId <= 0) return null;

        Directory.CreateDirectory(CatalogCoversDirectory);
        var regions = SplitRegionStrings(game.Regions);
        string regionKey = BuildRegionCacheKey(regions);
        string localPath = Path.Combine(CatalogCoversDirectory, $"sgw_{game.GameId}_{regionKey}.img");
        if (File.Exists(localPath) && new FileInfo(localPath).Length > 256)
        {
            return localPath;
        }

        bool coverConflicts = !string.IsNullOrWhiteSpace(game.CoverUrl) && HasConflictingCoverRegion(game.CoverUrl, regions);
        if (!string.IsNullOrWhiteSpace(game.CoverUrl) && !coverConflicts)
        {
            if (await TryDownloadCatalogCoverAsync(game.CoverUrl, localPath, ct).ConfigureAwait(false))
            {
                return localPath;
            }
        }

        var libretroUrls = await _boxartResolver.Value.ResolveRegionalLibretroBoxartUrlsAsync(
            game.Platform,
            [game.Title, game.OriginalTitle],
            regions,
            ct).ConfigureAwait(false);

        foreach (string url in libretroUrls)
        {
            if (ct.IsCancellationRequested) break;
            if (await TryDownloadCatalogCoverAsync(url, localPath, ct).ConfigureAwait(false))
            {
                return localPath;
            }
        }

        return null;
    }

    private async Task<bool> TryDownloadCatalogCoverAsync(string url, string localPath, CancellationToken ct)
    {
        string tmpPath = $"{localPath}.{Guid.NewGuid():N}.tmp";
        try
        {
            using var req = new HttpRequestMessage(HttpMethod.Get, url)
            {
                Version = HttpVersion.Version11,
                VersionPolicy = HttpVersionPolicy.RequestVersionExact,
            };
            using var resp = await _jsonHttp.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct).ConfigureAwait(false);
            if (!resp.IsSuccessStatusCode) return false;

            byte[] bytes = await resp.Content.ReadAsByteArrayAsync(ct).ConfigureAwait(false);
            if (bytes.Length < 128) return false;
            if (bytes[0] == '<') return false;

            await File.WriteAllBytesAsync(tmpPath, bytes, ct).ConfigureAwait(false);
            File.Move(tmpPath, localPath, overwrite: true);
            return true;
        }
        catch
        {
            try { if (File.Exists(tmpPath)) File.Delete(tmpPath); } catch { }
            return false;
        }
    }

    public static string ResolveTargetDirectory(N64AppSettings settings, N64RomRecord? replacingRom = null)
    {
        if (replacingRom != null && !string.IsNullOrWhiteSpace(replacingRom.FilePath))
        {
            string? parent = Path.GetDirectoryName(replacingRom.FilePath);
            if (!string.IsNullOrWhiteSpace(parent)) return parent;
        }

        string? configured = settings.RomDirectories.FirstOrDefault(d => !string.IsNullOrWhiteSpace(d) && Directory.Exists(d));
        return !string.IsNullOrWhiteSpace(configured) ? configured : StormN64Paths.RomsDirectory;
    }

    private static HttpRequestMessage CreateJsonRequest(string url)
    {
        var req = new HttpRequestMessage(HttpMethod.Get, url)
        {
            Version = HttpVersion.Version11,
            VersionPolicy = HttpVersionPolicy.RequestVersionExact,
        };
        req.Headers.Accept.Add(new MediaTypeWithQualityHeaderValue("application/json"));
        return req;
    }

    private sealed record StreamStepOutcome(
        bool Success,
        int StatusCode,
        string? FileName,
        string? ErrorMessage
    );

    private async Task<StreamStepOutcome> StreamDownloadWithResumeAsync(
        string url,
        string destPath,
        bool useRange,
        long fallbackTotalBytes,
        IProgress<SgwDownloadProgress>? progress,
        CancellationToken ct)
    {
        long existingBytes = useRange && File.Exists(destPath) ? new FileInfo(destPath).Length : 0L;

        using var req = new HttpRequestMessage(HttpMethod.Get, url)
        {
            Version = HttpVersion.Version11,
            VersionPolicy = HttpVersionPolicy.RequestVersionExact,
        };
        req.Headers.Accept.Add(new MediaTypeWithQualityHeaderValue("*/*"));
        req.Headers.AcceptEncoding.ParseAdd("identity");
        if (existingBytes > 0)
        {
            req.Headers.Range = new RangeHeaderValue(existingBytes, null);
        }

        using var resp = await _dlHttp.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct).ConfigureAwait(false);
        int statusCode = (int)resp.StatusCode;

        if (statusCode == 416)
        {
            return new StreamStepOutcome(false, 416, null, "HTTP 416");
        }

        if (!resp.IsSuccessStatusCode && statusCode != 206)
        {
            return new StreamStepOutcome(false, statusCode, null, $"HTTP {statusCode}");
        }

        string mediaType = resp.Content.Headers.ContentType?.MediaType?.ToLowerInvariant() ?? string.Empty;
        if (mediaType.Contains("text/html", StringComparison.Ordinal) ||
            mediaType.Contains("application/json", StringComparison.Ordinal))
        {
            if (File.Exists(destPath)) File.Delete(destPath);
            return new StreamStepOutcome(false, statusCode, null, N64Loc.Format("SgwUnexpectedRespFmt", mediaType));
        }

        bool appendMode = statusCode == 206 && existingBytes > 0;
        if (!appendMode && existingBytes > 0)
        {
            if (File.Exists(destPath)) File.Delete(destPath);
            existingBytes = 0;
        }

        string? fileName = ExtractResponseFileName(resp);
        long? contentLen = resp.Content.Headers.ContentLength;
        long totalBytes = contentLen.HasValue && contentLen.Value > 0
            ? existingBytes + contentLen.Value
            : fallbackTotalBytes;

        await using var inStream = await resp.Content.ReadAsStreamAsync(ct).ConfigureAwait(false);
        await using var outStream = new FileStream(
            destPath,
            appendMode ? FileMode.Append : FileMode.Create,
            FileAccess.Write,
            FileShare.None,
            65536,
            useAsync: true);

        byte[] buffer = new byte[65536];
        long totalRead = existingBytes;
        long lastSampleBytes = existingBytes;
        long lastTicks = Environment.TickCount64;
        double emaSpeed = 0.0;

        progress?.Report(new SgwDownloadProgress(totalRead, totalBytes, 0.0, N64Loc.T("SgwDownloadingShort")));

        int read;
        while ((read = await inStream.ReadAsync(buffer, ct).ConfigureAwait(false)) > 0)
        {
            await outStream.WriteAsync(buffer.AsMemory(0, read), ct).ConfigureAwait(false);
            totalRead += read;

            long nowTicks = Environment.TickCount64;
            long dtMs = nowTicks - lastTicks;
            if (dtMs >= 220 || (totalBytes > 0 && totalRead >= totalBytes))
            {
                if (dtMs > 0)
                {
                    double instant = ((totalRead - lastSampleBytes) / (1024.0 * 1024.0)) / (dtMs / 1000.0);
                    emaSpeed = emaSpeed <= 0.01 ? instant : (emaSpeed * 0.65 + instant * 0.35);
                    lastTicks = nowTicks;
                    lastSampleBytes = totalRead;
                }
                progress?.Report(new SgwDownloadProgress(totalRead, totalBytes, emaSpeed, N64Loc.T("SgwDownloadingShort")));
            }
        }

        await outStream.FlushAsync(ct).ConfigureAwait(false);
        return new StreamStepOutcome(true, statusCode, fileName, null);
    }

    private static List<string> BuildDownloadCandidates(SgwCatalogGame game)
    {
        var list = new List<string>();
        void Add(string? u)
        {
            if (!string.IsNullOrWhiteSpace(u) && !list.Contains(u, StringComparer.OrdinalIgnoreCase))
            {
                list.Add(u.Trim());
            }
        }

        string host = PrimaryHost;
        if (game.IsTranslationRelease || game.HasTranslation || game.IsStormTeam)
        {
            if (game.TranslationReleaseId > 0) Add($"{host}/dl/{game.TranslationReleaseId}");
            if (!string.IsNullOrWhiteSpace(game.TranslationFileUrl)) Add(ResolveHostUrl(host, game.TranslationFileUrl));
            Add(game.DownloadUrl);
            foreach (var u in game.FallbackDownloadUrls) Add(u);
            if (game.GameId > 0)
            {
                Add($"{host}/dl/game/{game.GameId}");
                Add($"{host}/api/games/{game.GameId}/download");
            }
        }
        else
        {
            if (game.GameId > 0) Add($"{host}/api/games/{game.GameId}/download");
            Add(game.DownloadUrl);
            foreach (var u in game.FallbackDownloadUrls) Add(u);
            if (!string.IsNullOrWhiteSpace(game.TranslationFileUrl)) Add(ResolveHostUrl(host, game.TranslationFileUrl));
            if (game.GameId > 0 && (game.HasTranslation || game.HasMods))
            {
                Add($"{host}/dl/game/{game.GameId}");
            }
        }
        return list;
    }

    private async Task PingTranslationDownloadCountAsync(string baseHost, int releaseId)
    {
        try
        {
            string host = PrimaryHost;
            using var req = new HttpRequestMessage(HttpMethod.Get, $"{host}/api/translations/releases?action=download&id={releaseId}")
            {
                Version = HttpVersion.Version11,
                VersionPolicy = HttpVersionPolicy.RequestVersionExact,
            };
            using var resp = await _jsonHttp.SendAsync(req, HttpCompletionOption.ResponseHeadersRead).ConfigureAwait(false);
        }
        catch
        {
        }
    }

    private static void MigrateAllRomUserData(
        N64RomRecord oldRom,
        string newRomPath,
        N64AppSettings settings)
    {
        StormN64Paths.EnsureDirectories();

        string oldKey = !string.IsNullOrWhiteSpace(oldRom.FileName) ? oldRom.FileName : oldRom.GameCode;
        string newKey = Path.GetFileName(newRomPath);

        if (!string.IsNullOrWhiteSpace(oldKey) && !string.IsNullOrWhiteSpace(newKey) &&
            !string.Equals(oldKey, newKey, StringComparison.OrdinalIgnoreCase))
        {
            MoveOrCopyIfExists(
                StormN64Paths.GetSaveFilePath(oldKey),
                StormN64Paths.GetSaveFilePath(newKey));

            for (int slot = 0; slot <= 10; slot++)
            {
                string oldState = StormN64Paths.GetSaveStateFilePath(oldKey, slot);
                string newState = StormN64Paths.GetSaveStateFilePath(newKey, slot);
                MoveOrCopyIfExists(oldState, newState);

                MoveOrCopyIfExists(
                    StormN64Paths.GetSaveStateThumbnailPath(oldKey, slot),
                    StormN64Paths.GetSaveStateThumbnailPath(newKey, slot));

                MoveOrCopyIfExists(
                    oldState + ".raprog",
                    newState + ".raprog");
            }

            MoveOrCopyIfExists(
                StormN64Paths.GetCheatsFilePath(oldKey),
                StormN64Paths.GetCheatsFilePath(newKey));
        }

        ReplacePathInList(settings.FavoriteRoms, oldRom.FilePath, newRomPath);
        ReplacePathInList(settings.RecentRoms, oldRom.FilePath, newRomPath);
    }

    private static void MigrateCoverIfNeeded(N64RomRecord oldRom, N64RomRecord newRecord, N64RomLibrary library)
    {
        if (string.IsNullOrWhiteSpace(oldRom.CoverLocalPath) || !File.Exists(oldRom.CoverLocalPath)) return;
        string newCoverPath = library.GetExpectedCoverCachePath(newRecord);
        if (!string.Equals(oldRom.CoverLocalPath, newCoverPath, StringComparison.OrdinalIgnoreCase) &&
            !File.Exists(newCoverPath))
        {
            try
            {
                Directory.CreateDirectory(StormN64Paths.CoversDirectory);
                File.Copy(oldRom.CoverLocalPath, newCoverPath, overwrite: false);
                newRecord.CoverLocalPath = newCoverPath;
            }
            catch { }
        }
    }

    private static void MoveOrCopyIfExists(string src, string dst)
    {
        if (string.IsNullOrWhiteSpace(src) || string.IsNullOrWhiteSpace(dst)) return;
        if (string.Equals(src, dst, StringComparison.OrdinalIgnoreCase)) return;
        if (!File.Exists(src)) return;

        string? dir = Path.GetDirectoryName(dst);
        if (!string.IsNullOrWhiteSpace(dir)) Directory.CreateDirectory(dir);
        File.Copy(src, dst, overwrite: true);
        try { File.Delete(src); } catch { }
    }

    private static void ReplacePathInList(List<string> list, string oldPath, string newPath)
    {
        bool found = false;
        for (int i = 0; i < list.Count; i++)
        {
            if (string.Equals(list[i], oldPath, StringComparison.OrdinalIgnoreCase))
            {
                list[i] = newPath;
                found = true;
            }
        }
        if (found)
        {
            var dedup = list.Distinct(StringComparer.OrdinalIgnoreCase).ToList();
            list.Clear();
            list.AddRange(dedup);
        }
    }

    private static string? ExtractResponseFileName(HttpResponseMessage resp)
    {
        if (resp.Headers.TryGetValues("X-Filename", out var xNames))
        {
            string? raw = xNames.FirstOrDefault();
            if (!string.IsNullOrWhiteSpace(raw))
            {
                return Path.GetFileName(Uri.UnescapeDataString(raw.Trim()));
            }
        }

        ContentDispositionHeaderValue? cd = resp.Content.Headers.ContentDisposition;
        string? cdName = cd?.FileNameStar ?? cd?.FileName;
        if (!string.IsNullOrWhiteSpace(cdName))
        {
            return Path.GetFileName(Uri.UnescapeDataString(cdName.Trim().Trim('"')));
        }
        return null;
    }

    private static bool LooksLikeHtmlResponse(string filePath)
    {
        try
        {
            using var fs = File.OpenRead(filePath);
            byte[] buf = new byte[Math.Min(512, fs.Length)];
            int read = fs.Read(buf, 0, buf.Length);
            if (read == 0) return true;
            string head = Encoding.UTF8.GetString(buf, 0, read).TrimStart();
            return head.StartsWith("<!doctype", StringComparison.OrdinalIgnoreCase)
                || head.StartsWith("<html", StringComparison.OrdinalIgnoreCase)
                || head.StartsWith("<head", StringComparison.OrdinalIgnoreCase);
        }
        catch
        {
            return true;
        }
    }

    private static bool IsZipArchiveMagic(string filePath)
    {
        try
        {
            using var fs = File.OpenRead(filePath);
            byte[] h = new byte[4];
            return fs.Read(h, 0, 4) == 4 && h[0] == 0x50 && h[1] == 0x4B && h[2] == 0x03 && h[3] == 0x04;
        }
        catch
        {
            return false;
        }
    }

    private static bool IsSevenZMagic(string filePath)
    {
        try
        {
            using var fs = File.OpenRead(filePath);
            byte[] h = new byte[6];
            return fs.Read(h, 0, 6) == 6 &&
                   h[0] == 0x37 && h[1] == 0x7A && h[2] == 0xBC && h[3] == 0xAF && h[4] == 0x27 && h[5] == 0x1C;
        }
        catch
        {
            return false;
        }
    }

    private static bool IsRarMagic(string filePath)
    {
        try
        {
            using var fs = File.OpenRead(filePath);
            byte[] h = new byte[7];
            return fs.Read(h, 0, 6) >= 6 &&
                   h[0] == 0x52 && h[1] == 0x61 && h[2] == 0x72 && h[3] == 0x21 && h[4] == 0x1A && h[5] == 0x07;
        }
        catch
        {
            return false;
        }
    }

    private static bool ExtractFirstRomFromExternalArchive(
        string archivePath,
        string stagedOutputPath,
        string targetDir,
        string workCacheDir,
        out string entryFileName)
    {
        entryFileName = string.Empty;
        string tempExtractDir = Path.Combine(workCacheDir, $"ext_{Guid.NewGuid():N}");
        Directory.CreateDirectory(tempExtractDir);
        try
        {
            string[] toolCandidates =
            [
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "7-Zip", "7z.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "7-Zip", "7z.exe"),
                "7z",
                "tar",
            ];

            foreach (string tool in toolCandidates)
            {
                if (Path.IsPathRooted(tool) && !File.Exists(tool)) continue;

                try
                {
                    bool isTar = Path.GetFileNameWithoutExtension(tool).Equals("tar", StringComparison.OrdinalIgnoreCase);
                    if (isTar && IsRarMagic(archivePath)) continue;

                    var psi = new System.Diagnostics.ProcessStartInfo
                    {
                        FileName = tool,
                        UseShellExecute = false,
                        CreateNoWindow = true,
                        RedirectStandardOutput = true,
                        RedirectStandardError = true,
                    };
                    if (isTar)
                    {
                        psi.ArgumentList.Add("-xf");
                        psi.ArgumentList.Add(archivePath);
                        psi.ArgumentList.Add("-C");
                        psi.ArgumentList.Add(tempExtractDir);
                    }
                    else
                    {
                        psi.ArgumentList.Add("e");
                        psi.ArgumentList.Add("-y");
                        psi.ArgumentList.Add($"-o{tempExtractDir}");
                        psi.ArgumentList.Add(archivePath);
                    }

                    using var proc = System.Diagnostics.Process.Start(psi);
                    if (proc == null) continue;
                    proc.WaitForExit(45000);
                    if (proc.ExitCode != 0) continue;

                    string? foundRom = Directory.EnumerateFiles(tempExtractDir, "*.*", SearchOption.AllDirectories)
                        .FirstOrDefault(f =>
                        {
                            string ext = Path.GetExtension(f).ToLowerInvariant();
                            return ext is ".z64" or ".n64" or ".v64" or ".ndd" or ".d64" or ".wad" or ".cmd" or ".u3" or ".u1" && new FileInfo(f).Length > 512;
                        });
                    if (!string.IsNullOrWhiteSpace(foundRom))
                    {
                        string leaf = Path.GetFileName(foundRom);
                        string fullTargetDir = Path.GetFullPath(targetDir).TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar) + Path.DirectorySeparatorChar;
                        string candidateDest = Path.GetFullPath(Path.Combine(targetDir, leaf));
                        if (!candidateDest.StartsWith(fullTargetDir, StringComparison.OrdinalIgnoreCase))
                        {
                            return false;
                        }
                        File.Move(foundRom, stagedOutputPath, overwrite: true);
                        entryFileName = leaf;
                        return true;
                    }
                }
                catch
                {
                }
            }
            return false;
        }
        finally
        {
            try { if (Directory.Exists(tempExtractDir)) Directory.Delete(tempExtractDir, recursive: true); } catch { }
        }
    }

    private static bool ExtractFirstRomEntrySafe(string zipPath, string stagedOutputPath, string targetDir, out string entryFileName)
    {
        entryFileName = string.Empty;
        const long maxRomBytes = 128L * 1024 * 1024;
        string fullTargetDir = Path.GetFullPath(targetDir).TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar) + Path.DirectorySeparatorChar;

        using var archive = ZipFile.OpenRead(zipPath);
        ZipArchiveEntry? match = null;
        foreach (var entry in archive.Entries)
        {
            if (string.IsNullOrWhiteSpace(entry.Name) || entry.Length <= 0 || entry.Length > maxRomBytes) continue;
            string ext = Path.GetExtension(entry.Name).ToLowerInvariant();
            if (ext is ".z64" or ".n64" or ".v64" or ".ndd" or ".d64" or ".wad" or ".cmd" or ".u3" or ".u1")
            {
                match = entry;
                break;
            }
        }

        if (match == null) return false;

        string leaf = Path.GetFileName(match.FullName.Replace('\\', '/'));
        if (string.IsNullOrWhiteSpace(leaf) || leaf.Contains("..", StringComparison.Ordinal))
        {
            return false;
        }

        string candidateDest = Path.GetFullPath(Path.Combine(targetDir, leaf));
        if (!candidateDest.StartsWith(fullTargetDir, StringComparison.OrdinalIgnoreCase))
        {
            return false;
        }

        using var inStream = match.Open();
        using var outStream = new FileStream(stagedOutputPath, FileMode.Create, FileAccess.Write, FileShare.None, 81920);
        byte[] buf = new byte[81920];
        long total = 0;
        int read;
        while ((read = inStream.Read(buf, 0, buf.Length)) > 0)
        {
            total += read;
            if (total > maxRomBytes) return false;
            outStream.Write(buf, 0, read);
        }

        entryFileName = leaf;
        return total > 0;
    }

    private static SgwInstalledMeta? ResolveInstalledMeta(N64RomRecord rom, Dictionary<string, SgwInstalledMeta> metaMap)
    {
        if (!string.IsNullOrWhiteSpace(rom.FilePath) && metaMap.TryGetValue(rom.FilePath, out var byPath))
        {
            return byPath;
        }
        if (!string.IsNullOrWhiteSpace(rom.Md5))
        {
            return metaMap.Values.FirstOrDefault(m =>
                !string.IsNullOrWhiteSpace(m.Md5) &&
                string.Equals(m.Md5, rom.Md5, StringComparison.OrdinalIgnoreCase));
        }
        return null;
    }

    private static bool DoesUpdateMatchCatalogGame(SgwGameUpdateInfo upd, SgwCatalogGame game)
    {
        if (upd.RemoteGame.Platform != game.Platform || upd.RemoteGame.GameId != game.GameId)
        {
            return false;
        }
        if (upd.RemoteGame.IsTranslationRelease != game.IsTranslationRelease)
        {
            return false;
        }
        if (game.TranslationReleaseId > 0 && upd.RemoteGame.TranslationReleaseId > 0 &&
            upd.RemoteGame.TranslationReleaseId != game.TranslationReleaseId)
        {
            return false;
        }
        return true;
    }

    private static bool IsMetaUpToDateForGame(SgwInstalledMeta? meta, SgwCatalogGame game, string remoteEffectiveVer)
    {
        if (meta == null || meta.GameId != game.GameId || game.GameId <= 0) return false;
        bool gameIsTranslated = game.IsTranslationRelease || game.HasTranslation || game.IsRussianTranslation;
        if (meta.IsTranslated != gameIsTranslated) return false;

        bool sameReleaseId = !game.IsTranslationRelease || game.TranslationReleaseId <= 0 || meta.ReleaseId == game.TranslationReleaseId;
        string metaVer = FirstNonEmpty(meta.TranslationVersion, meta.Version);
        bool notNewer = !IsRemoteNewer(metaVer, remoteEffectiveVer);
        bool sameBuild = string.IsNullOrWhiteSpace(game.InternalBuild) ||
                         string.Equals(meta.InternalBuild, game.InternalBuild, StringComparison.OrdinalIgnoreCase);
        return sameReleaseId && notNewer && sameBuild;
    }

    private static bool IsRemoteVersionOrBuildNewer(
        string? localVer,
        string? remoteVer,
        SgwInstalledMeta? meta,
        SgwCatalogGame game)
    {
        if (IsRemoteNewer(localVer, remoteVer)) return true;

        if (meta != null && meta.GameId == game.GameId && !IsRemoteNewer(remoteVer, localVer))
        {
            if (game.TranslationReleaseId > 0 && meta.ReleaseId > 0 && game.TranslationReleaseId > meta.ReleaseId)
            {
                return true;
            }
            if (!string.IsNullOrWhiteSpace(game.InternalBuild) &&
                !string.Equals(meta.InternalBuild, game.InternalBuild, StringComparison.OrdinalIgnoreCase))
            {
                return true;
            }
        }
        return false;
    }

    private static SgwCatalogGame? FindBestEditionMatch(
        N64RomRecord rom,
        SgwInstalledMeta? meta,
        IReadOnlyList<string> localRegions,
        IReadOnlyList<SgwCatalogGame> candidates,
        bool preferMetaId)
    {
        if (candidates.Count == 0) return null;

        if (preferMetaId && meta != null && meta.GameId > 0)
        {
            var byId = candidates.FirstOrDefault(g =>
                g.GameId == meta.GameId &&
                IsPlatformCompatible(rom.Platform, g.Platform));
            if (byId != null) return byId;
        }

        foreach (var g in candidates)
        {
            if (IsPlatformCompatible(rom.Platform, g.Platform) && IsExactRomHashMatch(rom, g))
            {
                return g;
            }
        }

        string localCode = (rom.GameCode ?? string.Empty).Trim().ToUpperInvariant();
        SgwCatalogGame? best = null;
        int bestScore = -1;

        foreach (var g in candidates)
        {
            if (!IsPlatformCompatible(rom.Platform, g.Platform)) continue;

            bool titleMatch = TitlesMatch(rom, g);
            bool codeMatch = CodesAndTitleOverlap(rom, g);
            if (!titleMatch && !codeMatch) continue;

            var remoteRegions = SplitRegionStrings(g.Regions);
            if (!RegionsIntersect(localRegions, remoteRegions)) continue;

            int score = 0;
            if (titleMatch) score += 100;
            if (!string.IsNullOrWhiteSpace(localCode) && localCode.Length >= 3 &&
                !string.IsNullOrWhiteSpace(g.CodeName) &&
                g.CodeName.Contains(localCode, StringComparison.OrdinalIgnoreCase))
            {
                score += 40;
            }
            if (g.IsStormTeam) score += 10;
            if (g.FileExists) score += 5;

            if (score > bestScore)
            {
                bestScore = score;
                best = g;
            }
            else if (score == bestScore && best != null)
            {
                string gVer = FirstNonEmpty(g.CleanTranslationVersion, g.CleanVersion);
                string bVer = FirstNonEmpty(best.CleanTranslationVersion, best.CleanVersion);
                if (TryCompareVersions(gVer, bVer, out int verCmp) && verCmp > 0)
                {
                    best = g;
                }
            }
        }

        return best;
    }

    private static bool TitlesMatch(N64RomRecord rom, SgwCatalogGame game)
    {
        string a = NormalizeTitle(rom.GetCleanTitleBeforeYear());
        string b = NormalizeTitle(rom.Title);
        string g1 = NormalizeTitle(game.Title);
        string g2 = NormalizeTitle(game.OriginalTitle);
        if (!string.IsNullOrEmpty(a) && (g1 == a || g2 == a)) return true;
        if (!string.IsNullOrEmpty(b) && (g1 == b || g2 == b)) return true;
        return false;
    }

    private static bool CodesAndTitleOverlap(N64RomRecord rom, SgwCatalogGame game)
    {
        string localCode = (rom.GameCode ?? string.Empty).Trim().ToUpperInvariant();
        if (localCode.Length < 4 || string.IsNullOrWhiteSpace(game.CodeName)) return false;
        if (!game.CodeName.Contains(localCode, StringComparison.OrdinalIgnoreCase)) return false;
        if (localCode.Length == 4) return true;

        string localNorm = NormalizeTitle(rom.GetCleanTitleBeforeYear());
        string gameNorm = NormalizeTitle(FirstNonEmpty(game.Title, game.OriginalTitle));
        if (string.IsNullOrEmpty(localNorm) || string.IsNullOrEmpty(gameNorm)) return true;

        var lt = localNorm.Split(' ', StringSplitOptions.RemoveEmptyEntries);
        var gt = gameNorm.Split(' ', StringSplitOptions.RemoveEmptyEntries);
        return lt.Any(t => t.Length >= 3 && gt.Contains(t, StringComparer.Ordinal));
    }

    private static bool IsPlatformCompatible(StormPlatform local, StormPlatform remote)
    {
        if (local == remote) return true;
        return local is not StormPlatform.N64DD && remote is not StormPlatform.N64DD;
    }

    private static bool IsExactRomHashMatch(N64RomRecord rom, SgwCatalogGame game)
    {
        if (!string.IsNullOrWhiteSpace(rom.Md5) && !string.IsNullOrWhiteSpace(game.Md5) &&
            string.Equals(rom.Md5.Trim(), game.Md5.Trim(), StringComparison.OrdinalIgnoreCase))
        {
            return true;
        }
        if (rom.Crc32 != 0 && !string.IsNullOrWhiteSpace(game.Crc))
        {
            string normRemoteCrc = game.Crc.Trim().TrimStart('0', 'x', 'X').PadLeft(8, '0');
            if (normRemoteCrc.Length == 8 && normRemoteCrc != "00000000" &&
                string.Equals(rom.Crc32Hex, normRemoteCrc, StringComparison.OrdinalIgnoreCase))
            {
                return true;
            }
        }
        return false;
    }

    private static bool IsRussianCatalogMetadata(string title, string origTitle, List<string> langs, List<string> regions)
    {
        if (langs.Any(l => l.Equals("ru", StringComparison.OrdinalIgnoreCase) || l.Equals("rus", StringComparison.OrdinalIgnoreCase) || l.Contains("рус", StringComparison.OrdinalIgnoreCase)))
            return true;
        if (regions.Any(r => r.Equals("RU", StringComparison.OrdinalIgnoreCase) || r.Equals("RUS", StringComparison.OrdinalIgnoreCase) || r.Equals("Russia", StringComparison.OrdinalIgnoreCase)))
            return true;
        string combined = $"{title} {origTitle}".ToUpperInvariant();
        return combined.Contains("[RUS]") || combined.Contains("[M. RUS]") || combined.Contains("(RU)");
    }

    private static List<string> ExtractLocalRegions(N64RomRecord rom, SgwInstalledMeta? meta)
    {
        var regs = new List<string>();
        void Add(string r)
        {
            string norm = NormalizeRegionTag(r);
            if (!string.IsNullOrEmpty(norm) && norm != "RU" && !regs.Contains(norm, StringComparer.OrdinalIgnoreCase))
            {
                regs.Add(norm);
            }
        }

        if (meta?.Regions != null)
        {
            foreach (string mr in SplitRegionStrings(meta.Regions))
            {
                Add(mr);
            }
        }

        string fileName = rom.FileName ?? string.Empty;
        foreach (Match m in s_bracketGroupRegex.Matches(fileName))
        {
            string inner = m.Groups[1].Success ? m.Groups[1].Value : m.Groups[2].Value;
            foreach (string rawTok in inner.Split([',', '/', '|', '+', ';'], StringSplitOptions.RemoveEmptyEntries))
            {
                string tok = rawTok.Trim();
                if (tok.Length == 0) continue;
                string norm = NormalizeRegionTag(tok);
                if (norm is "US" or "EU" or "JP" or "AU" or "WW")
                {
                    Add(norm);
                }
            }
            foreach (Match pm in s_productRegionSuffixRegex.Matches(inner))
            {
                Add(pm.Groups[1].Value);
            }
        }

        string romReg = NormalizeRegionTag(rom.Region);
        if (!string.IsNullOrEmpty(romReg) && romReg != "WW" && romReg != "RU") Add(romReg);

        string code = (rom.GameCode ?? string.Empty).Trim().ToUpperInvariant();
        if (code.Length == 4)
        {
            switch (code[3])
            {
                case 'E': Add("US"); break;
                case 'P':
                case 'D':
                case 'F':
                case 'I':
                case 'S': Add("EU"); break;
                case 'J': Add("JP"); break;
                case 'U': Add("AU"); break;
            }
        }

        if (regs.Count == 0 && romReg == "WW") Add("WW");
        return regs;
    }

    private static bool RegionsIntersect(IReadOnlyList<string> localRegions, IReadOnlyList<string> remoteRegions)
    {
        var localSpecific = localRegions
            .Select(NormalizeRegionTag)
            .Where(r => !string.IsNullOrEmpty(r) && r != "WW" && r != "RU")
            .ToHashSet(StringComparer.OrdinalIgnoreCase);
        var remoteSpecific = remoteRegions
            .Select(NormalizeRegionTag)
            .Where(r => !string.IsNullOrEmpty(r) && r != "WW" && r != "RU")
            .ToHashSet(StringComparer.OrdinalIgnoreCase);

        if (localSpecific.Count > 0 && remoteSpecific.Count > 0)
        {
            return localSpecific.Overlaps(remoteSpecific);
        }
        if (localSpecific.Count > 0 && remoteSpecific.Count == 0)
        {
            // Never allow [WW] / unspecified remote entry to falsely match a local specific-region ROM
            return false;
        }
        if (localSpecific.Count == 0 && remoteSpecific.Count > 0)
        {
            return true;
        }
        return true;
    }

    private static string BuildRegionCacheKey(IReadOnlyList<string> regions)
    {
        var norm = regions
            .Select(NormalizeRegionTag)
            .Where(r => !string.IsNullOrEmpty(r) && r != "RU")
            .Distinct(StringComparer.OrdinalIgnoreCase)
            .ToList();
        return norm.Count > 0 ? string.Join("_", norm) : "WW";
    }

    private static bool HasConflictingCoverRegion(string coverUrl, IReadOnlyList<string> gameRegions)
    {
        var normGame = gameRegions
            .Select(NormalizeRegionTag)
            .Where(r => !string.IsNullOrEmpty(r) && r != "WW" && r != "RU")
            .ToHashSet(StringComparer.OrdinalIgnoreCase);
        if (normGame.Count == 0) return false;

        var coverRegions = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        foreach (Match m in s_regionTagRegex.Matches(coverUrl))
        {
            string tag = NormalizeRegionTag(m.Groups[1].Value);
            if (!string.IsNullOrEmpty(tag) && tag != "WW" && tag != "RU") coverRegions.Add(tag);
        }
        foreach (Match m in s_coverRegionParenRegex.Matches(coverUrl))
        {
            string tag = NormalizeRegionTag(m.Groups[1].Value);
            if (!string.IsNullOrEmpty(tag) && tag != "WW" && tag != "RU") coverRegions.Add(tag);
        }

        return coverRegions.Count > 0 && !coverRegions.Overlaps(normGame);
    }

    public static string ExtractVersion(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        string noDates = s_dateDdMmYyyyRegex.Replace(raw, " ");

        var rusMatch = s_translationRusVersionRegex.Match(noDates);
        if (rusMatch.Success) return CleanVersionString(rusMatch.Groups[1].Value);

        var kwMatches = s_translationKeywordVersionRegex.Matches(noDates);
        if (kwMatches.Count > 0)
        {
            var lastKw = kwMatches[^1];
            string kwVal = !string.IsNullOrEmpty(lastKw.Groups[1].Value) ? lastKw.Groups[1].Value : lastKw.Groups[2].Value;
            return CleanVersionString(kwVal);
        }

        var bracketMatches = s_standaloneBracketVersionRegex.Matches(noDates);
        if (bracketMatches.Count > 0)
        {
            var lastBracket = bracketMatches[^1];
            string bVal = !string.IsNullOrEmpty(lastBracket.Groups[1].Value) ? lastBracket.Groups[1].Value : lastBracket.Groups[2].Value;
            return CleanVersionString(bVal);
        }

        var explicitMatches = s_explicitVersionRegex.Matches(noDates);
        if (explicitMatches.Count > 0)
        {
            return CleanVersionString(explicitMatches[^1].Groups[1].Value);
        }

        var fallbackMatch = s_versionTagRegex.Match(noDates);
        if (fallbackMatch.Success) return CleanVersionString(fallbackMatch.Groups[1].Value);

        return string.Empty;
    }

    private static string ExtractLocalVersion(N64RomRecord rom, SgwInstalledMeta? meta)
    {
        bool translated = HasRussianTranslationMarker(rom, meta);
        if (translated)
        {
            if (meta != null)
            {
                string metaVer = FirstNonEmpty(meta.TranslationVersion, meta.Version);
                if (!string.IsNullOrWhiteSpace(metaVer))
                {
                    return CleanVersionString(metaVer);
                }
            }
            foreach (string raw in new[] { rom.FileName, rom.Title })
            {
                string extracted = ExtractVersion(raw);
                if (!string.IsNullOrEmpty(extracted)) return extracted;
            }
            return string.Empty;
        }

        if (meta != null && !string.IsNullOrWhiteSpace(meta.Version))
        {
            return NormalizeBaseGameVersion(meta.Version);
        }

        foreach (string raw in new[] { rom.FileName, rom.Title })
        {
            string? extracted = ExtractBaseGameVersion(raw);
            if (!string.IsNullOrEmpty(extracted)) return extracted;
        }

        return string.Empty;
    }

    private static List<(int Num, string Alpha)> ParseVersionSegments(string? raw)
    {
        string clean = CleanVersionString(raw);
        if (string.IsNullOrWhiteSpace(clean)) return [];

        var parts = new List<(int Num, string Alpha)>();
        foreach (string seg in clean.Split('.', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
        {
            int splitIdx = 0;
            while (splitIdx < seg.Length && char.IsDigit(seg[splitIdx])) splitIdx++;
            if (splitIdx == 0) break;
            if (!int.TryParse(seg[..splitIdx], NumberStyles.Integer, CultureInfo.InvariantCulture, out int num)) break;
            string alpha = splitIdx < seg.Length ? seg[splitIdx..].Trim() : string.Empty;
            parts.Add((num, alpha));
        }
        return parts;
    }

    private static bool TryCompareVersions(string? remoteRaw, string? localRaw, out int comparison)
    {
        comparison = 0;
        var rParts = ParseVersionSegments(remoteRaw);
        var lParts = ParseVersionSegments(localRaw);
        if (rParts.Count == 0 || lParts.Count == 0) return false;

        int maxLen = Math.Max(rParts.Count, lParts.Count);
        for (int i = 0; i < maxLen; i++)
        {
            var (rn, ra) = i < rParts.Count ? rParts[i] : (0, string.Empty);
            var (ln, la) = i < lParts.Count ? lParts[i] : (0, string.Empty);
            int numCmp = rn.CompareTo(ln);
            if (numCmp != 0)
            {
                comparison = numCmp;
                return true;
            }
            int alphaCmp = string.Compare(ra, la, StringComparison.OrdinalIgnoreCase);
            if (alphaCmp != 0)
            {
                comparison = alphaCmp;
                return true;
            }
        }
        comparison = 0;
        return true;
    }

    private static bool IsRemoteNewer(string? localRaw, string? remoteRaw)
    {
        if (ParseVersionSegments(remoteRaw).Count == 0) return false;
        string effectiveLocal = string.IsNullOrWhiteSpace(localRaw) ? "1.0" : localRaw;
        return TryCompareVersions(remoteRaw, effectiveLocal, out int cmp) && cmp > 0;
    }

    private static bool VersionsEqualForStatus(string? localRaw, string? remoteRaw)
    {
        var rParts = ParseVersionSegments(remoteRaw);
        var lParts = ParseVersionSegments(localRaw);
        if (rParts.Count == 0 && lParts.Count == 0) return true;
        if (lParts.Count == 0)
        {
            return TryCompareVersions(remoteRaw, "1.0", out int cmpDefault) && cmpDefault == 0;
        }
        if (rParts.Count == 0) return false;
        return TryCompareVersions(remoteRaw, localRaw, out int cmp) && cmp == 0;
    }

    public static string CleanVersionString(string? raw)
    {
        string s = StripVersionPrefix(raw);
        if (string.IsNullOrWhiteSpace(s)) return string.Empty;
        s = s_dateDdMmYyyyRegex.Replace(s, " ").Trim();
        int dash = s.IndexOf('-');
        if (dash > 0) s = s[..dash].Trim();
        int space = s.IndexOf(' ');
        if (space > 0) s = s[..space].Trim();
        return StripVersionPrefix(s);
    }

    private static string NormalizeTitle(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        string stripped = s_bracketTagRegex.Replace(raw, " ");
        stripped = s_explicitVersionRegex.Replace(stripped, " ");
        stripped = s_versionTagRegex.Replace(stripped, " ");
        string norm = stripped.Normalize(NormalizationForm.FormD);
        var sb = new StringBuilder(norm.Length);
        foreach (char c in norm)
        {
            if (CharUnicodeInfo.GetUnicodeCategory(c) != UnicodeCategory.NonSpacingMark)
                sb.Append(c);
        }
        string s = sb.ToString()
            .Replace("'", string.Empty, StringComparison.Ordinal)
            .Replace("\u2019", string.Empty, StringComparison.Ordinal)
            .Replace("`", string.Empty, StringComparison.Ordinal)
            .ToLowerInvariant()
            .Replace("&", " and ");
        s = s_nonAlnumRegex.Replace(s, " ").Trim();
        return s;
    }

    private static string NormalizeRegionTag(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        string u = raw.Trim().ToUpperInvariant();
        if (u is "USA" or "US" or "U") return "US";
        if (u is "EUROPE" or "EU" or "EUR" or "E") return "EU";
        if (u is "JAPAN" or "JP" or "JPN" or "J") return "JP";
        if (u is "AUSTRALIA" or "AU" or "AUS") return "AU";
        if (u is "WORLD" or "WW" or "WLD" or "W") return "WW";
        if (u is "RUSSIA" or "RU" or "RUS" or "R") return "RU";
        return u;
    }

    private static string DefaultExtensionForPlatform(StormPlatform platform) => platform switch
    {
        StormPlatform.N64DD => ".ndd",
        StormPlatform.Aleck64 => ".zip",
        _ => ".z64",
    };

    private static string SanitizeFileName(string raw)
    {
        string leaf = Path.GetFileName((raw ?? "game").Trim());
        if (string.IsNullOrWhiteSpace(leaf)) leaf = "game";
        char[] invalid = Path.GetInvalidFileNameChars();
        var chars = leaf.ToCharArray();
        for (int i = 0; i < chars.Length; i++)
        {
            if (Array.IndexOf(invalid, chars[i]) >= 0) chars[i] = '_';
        }
        return new string(chars);
    }

    public static string FormatSize(long bytes, string fallback)
    {
        if (bytes > 0)
        {
            if (bytes >= 1024 * 1024) return N64Loc.Format("SizeMbFmt", bytes / (1024.0 * 1024.0));
            return N64Loc.Format("SizeKbFmt", Math.Max(1.0, bytes / 1024.0));
        }
        return string.IsNullOrWhiteSpace(fallback) ? "-" : fallback;
    }

    public static string FormatTranslationType(string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        string trimmed = raw.Trim();
        string norm = trimmed.ToUpperInvariant().Replace('-', '_').Replace(' ', '_');
        return norm switch
        {
            "TEXT_AND_TEXTURES" => N64Loc.T("CatalogTransTypeTextAndTextures"),
            "TEXT_ONLY" or "TEXT" => N64Loc.T("CatalogTransTypeTextOnly"),
            "TEXT_AND_VOICE" => N64Loc.T("CatalogTransTypeTextAndVoice"),
            "FULL" or "TEXT_TEXTURES_VOICE" => N64Loc.T("CatalogTransTypeFull"),
            "VOICE" or "VOICE_ONLY" => N64Loc.T("CatalogTransTypeVoice"),
            "SUBTITLES" => N64Loc.T("CatalogTransTypeSubtitles"),
            _ => CultureInfo.CurrentCulture.TextInfo.ToTitleCase(trimmed.Replace('_', ' ').ToLowerInvariant())
        };
    }

    private List<SgwCatalogGame>? TryReadCatalogCache(bool allowExpired)
    {
        try
        {
            if (!File.Exists(CatalogCachePath)) return null;
            string json = File.ReadAllText(CatalogCachePath);
            var payload = JsonSerializer.Deserialize(json, SgwCatalogJsonContext.Default.SgwCatalogCacheFile);
            if (payload?.Games == null || payload.Games.Count == 0) return null;
            if (!allowExpired && (DateTime.UtcNow - payload.FetchedAtUtc) > s_cacheTtl) return null;
            return payload.Games;
        }
        catch
        {
            return null;
        }
    }

    private static void SaveCatalogCache(string host, List<SgwCatalogGame> games)
    {
        try
        {
            Directory.CreateDirectory(StormN64Paths.CacheDirectory);
            var payload = new SgwCatalogCacheFile
            {
                FetchedAtUtc = DateTime.UtcNow,
                BaseHost = host,
                Games = games
            };
            string json = JsonSerializer.Serialize(payload, SgwCatalogJsonContext.Default.SgwCatalogCacheFile);
            File.WriteAllText(CatalogCachePath, json);
        }
        catch
        {
        }
    }

    private Dictionary<string, SgwInstalledMeta> LoadInstalledMetaMap()
    {
        lock (_metaLock)
        {
            if (_installedCache != null) return new Dictionary<string, SgwInstalledMeta>(_installedCache, StringComparer.OrdinalIgnoreCase);

            var map = new Dictionary<string, SgwInstalledMeta>(StringComparer.OrdinalIgnoreCase);
            try
            {
                string sourcePath = File.Exists(InstalledMetaPath)
                    ? InstalledMetaPath
                    : (File.Exists(LegacyInstalledMetaPath) ? LegacyInstalledMetaPath : string.Empty);

                if (!string.IsNullOrEmpty(sourcePath))
                {
                    string json = File.ReadAllText(sourcePath);
                    var loaded = JsonSerializer.Deserialize(json, SgwCatalogJsonContext.Default.DictionaryStringSgwInstalledMeta);
                    if (loaded != null)
                    {
                        foreach (var kv in loaded)
                        {
                            map[kv.Key] = kv.Value;
                        }
                    }
                }
            }
            catch
            {
            }

            _installedCache = map;
            return new Dictionary<string, SgwInstalledMeta>(map, StringComparer.OrdinalIgnoreCase);
        }
    }

    private void RecordInstalledMeta(string newFilePath, N64RomRecord newRecord, SgwCatalogGame game, string? oldFilePath)
    {
        lock (_metaLock)
        {
            var map = LoadInstalledMetaMap();
            if (!string.IsNullOrWhiteSpace(oldFilePath) && !string.Equals(oldFilePath, newFilePath, StringComparison.OrdinalIgnoreCase))
            {
                map.Remove(oldFilePath);
            }

            bool isTranslated = game.IsTranslationRelease || game.HasTranslation || game.IsRussianTranslation;
            map[newFilePath] = new SgwInstalledMeta
            {
                FilePath = newFilePath,
                FileName = Path.GetFileName(newFilePath),
                GameId = game.GameId,
                ReleaseId = game.TranslationReleaseId,
                Platform = game.Platform,
                Version = string.IsNullOrWhiteSpace(game.CleanVersion) ? "1.0" : game.CleanVersion,
                TranslationVersion = game.CleanTranslationVersion,
                Regions = SplitRegionStrings(game.Regions),
                IsTranslated = isTranslated,
                IsStormTeam = game.IsStormTeam,
                TranslatorTeam = game.EffectiveTranslator ?? string.Empty,
                InternalBuild = game.InternalBuild,
                Md5 = newRecord.Md5,
                Crc32 = newRecord.Crc32Hex,
                InstalledAtUtc = DateTime.UtcNow
            };
            _installedCache = map;

            try
            {
                StormN64Paths.EnsureDirectories();
                string json = JsonSerializer.Serialize(map, SgwCatalogJsonContext.Default.DictionaryStringSgwInstalledMeta);
                File.WriteAllText(InstalledMetaPath, json);
            }
            catch
            {
            }
        }
    }

    private static JsonElement UnwrapArray(JsonElement root, params string[] wrapperKeys)
    {
        if (root.ValueKind == JsonValueKind.Array) return root;
        if (root.ValueKind == JsonValueKind.Object)
        {
            foreach (string k in wrapperKeys)
            {
                if (root.TryGetProperty(k, out var sub) && sub.ValueKind == JsonValueKind.Array) return sub;
            }
        }
        return default;
    }

    private static string ResolveHostUrl(string host, string? raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return string.Empty;
        string s = raw.Trim();
        if (s.StartsWith("http://", StringComparison.OrdinalIgnoreCase) ||
            s.StartsWith("https://", StringComparison.OrdinalIgnoreCase))
        {
            return s;
        }
        return s.StartsWith('/') ? host + s : $"{host}/{s}";
    }

    private static string FirstNonEmpty(params string?[] vals)
    {
        foreach (var v in vals)
        {
            if (!string.IsNullOrWhiteSpace(v))
            {
                string trimmed = v.Trim();
                if (!trimmed.Equals("null", StringComparison.OrdinalIgnoreCase))
                {
                    return trimmed;
                }
            }
        }
        return string.Empty;
    }

    private static int? ParseProgressPercent(JsonElement obj)
    {
        if (obj.ValueKind != JsonValueKind.Object || !obj.TryGetProperty("progress", out var el)) return null;
        if (el.ValueKind == JsonValueKind.Number && el.TryGetInt32(out int num))
        {
            return num is >= 0 and <= 100 ? num : null;
        }
        if (el.ValueKind == JsonValueKind.String)
        {
            string s = (el.GetString() ?? string.Empty).Trim().TrimEnd('%').Trim();
            if (int.TryParse(s, NumberStyles.Integer, CultureInfo.InvariantCulture, out int parsed))
            {
                return parsed is >= 0 and <= 100 ? parsed : null;
            }
        }
        return null;
    }

    private static string GetString(JsonElement obj, string prop)
    {
        if (obj.ValueKind != JsonValueKind.Object || !obj.TryGetProperty(prop, out var el)) return string.Empty;
        string val = el.ValueKind switch
        {
            JsonValueKind.String => el.GetString() ?? string.Empty,
            JsonValueKind.Number => el.GetRawText(),
            _ => string.Empty
        };
        string trimmed = val.Trim();
        return trimmed.Equals("null", StringComparison.OrdinalIgnoreCase) ? string.Empty : trimmed;
    }

    private static int GetInt(JsonElement obj, string prop)
    {
        if (obj.ValueKind != JsonValueKind.Object || !obj.TryGetProperty(prop, out var el)) return 0;
        if (el.ValueKind == JsonValueKind.Number && el.TryGetInt32(out int v)) return v;
        if (el.ValueKind == JsonValueKind.String && int.TryParse(el.GetString(), NumberStyles.Integer, CultureInfo.InvariantCulture, out int sv)) return sv;
        return 0;
    }

    private static long GetLong(JsonElement obj, string prop)
    {
        if (obj.ValueKind != JsonValueKind.Object || !obj.TryGetProperty(prop, out var el)) return 0;
        if (el.ValueKind == JsonValueKind.Number && el.TryGetInt64(out long v)) return v;
        if (el.ValueKind == JsonValueKind.String && long.TryParse(el.GetString(), NumberStyles.Integer, CultureInfo.InvariantCulture, out long sv)) return sv;
        return 0;
    }

    private static double GetDouble(JsonElement obj, string prop)
    {
        if (obj.ValueKind != JsonValueKind.Object || !obj.TryGetProperty(prop, out var el)) return 0;
        if (el.ValueKind == JsonValueKind.Number && el.TryGetDouble(out double v)) return v;
        if (el.ValueKind == JsonValueKind.String && double.TryParse(el.GetString(), NumberStyles.Float, CultureInfo.InvariantCulture, out double sv)) return sv;
        return 0;
    }

    private static bool GetBool(JsonElement obj, string prop, bool defaultValue)
    {
        if (obj.ValueKind != JsonValueKind.Object || !obj.TryGetProperty(prop, out var el)) return defaultValue;
        return el.ValueKind switch
        {
            JsonValueKind.True => true,
            JsonValueKind.False => false,
            JsonValueKind.Number => el.TryGetInt32(out int iv) && iv != 0,
            JsonValueKind.String => string.Equals(el.GetString(), "true", StringComparison.OrdinalIgnoreCase) || el.GetString() == "1",
            _ => defaultValue
        };
    }

    private static bool HasRaFlag(JsonElement obj)
    {
        if (obj.ValueKind != JsonValueKind.Object || !obj.TryGetProperty("retroachievements", out var el)) return false;
        return el.ValueKind switch
        {
            JsonValueKind.True => true,
            JsonValueKind.Number => el.TryGetInt32(out int iv) && iv > 0,
            JsonValueKind.String => !string.IsNullOrWhiteSpace(el.GetString()) && el.GetString() != "0" && !string.Equals(el.GetString(), "false", StringComparison.OrdinalIgnoreCase),
            JsonValueKind.Object => true,
            JsonValueKind.Array => el.GetArrayLength() > 0,
            _ => false
        };
    }

    private static List<string> GetStringList(JsonElement obj, string prop)
    {
        var list = new List<string>();
        if (obj.ValueKind != JsonValueKind.Object || !obj.TryGetProperty(prop, out var el)) return list;
        if (el.ValueKind == JsonValueKind.Array)
        {
            foreach (var item in el.EnumerateArray())
            {
                string? s = item.ValueKind == JsonValueKind.String ? item.GetString() : item.GetRawText();
                if (!string.IsNullOrWhiteSpace(s) && !s.Trim().Equals("null", StringComparison.OrdinalIgnoreCase))
                {
                    list.Add(s.Trim());
                }
            }
        }
        else if (el.ValueKind == JsonValueKind.String)
        {
            string? raw = el.GetString();
            if (!string.IsNullOrWhiteSpace(raw) && !raw.Trim().Equals("null", StringComparison.OrdinalIgnoreCase))
            {
                foreach (var part in raw.Split(',', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
                {
                    if (!string.IsNullOrWhiteSpace(part) && !part.Equals("null", StringComparison.OrdinalIgnoreCase))
                    {
                        list.Add(part);
                    }
                }
            }
        }
        return list;
    }
}
