// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text.Json;
using System.Text.Json.Serialization;
using System.Threading;
using System.Threading.Tasks;
using Microsoft.Win32.SafeHandles;

namespace Storm.AuroraFluid.Kit.Services;

public sealed class GitHubAssetInfo
{
    [JsonPropertyName("name")]
    public string Name { get; set; } = string.Empty;

    [JsonPropertyName("browser_download_url")]
    public string DownloadUrl { get; set; } = string.Empty;

    [JsonPropertyName("size")]
    public long Size { get; set; }
}

public sealed class GitHubReleaseResponse
{
    [JsonPropertyName("tag_name")]
    public string TagName { get; set; } = string.Empty;

    [JsonPropertyName("name")]
    public string Name { get; set; } = string.Empty;

    [JsonPropertyName("body")]
    public string Body { get; set; } = string.Empty;

    [JsonPropertyName("html_url")]
    public string HtmlUrl { get; set; } = string.Empty;

    [JsonPropertyName("published_at")]
    public string PublishedAt { get; set; } = string.Empty;

    [JsonPropertyName("created_at")]
    public string CreatedAt { get; set; } = string.Empty;

    [JsonPropertyName("draft")]
    public bool Draft { get; set; }

    [JsonPropertyName("prerelease")]
    public bool Prerelease { get; set; }

    [JsonPropertyName("assets")]
    public List<GitHubAssetInfo>? Assets { get; set; }
}

public sealed class StormMirrorAssetItem
{
    [JsonPropertyName("name")]
    public string Name { get; set; } = string.Empty;

    [JsonPropertyName("downloadUrl")]
    public string DownloadUrl { get; set; } = string.Empty;

    [JsonPropertyName("browser_download_url")]
    public string BrowserDownloadUrl { get; set; } = string.Empty;

    [JsonPropertyName("size")]
    public long Size { get; set; }

    [JsonPropertyName("contentType")]
    public string ContentType { get; set; } = string.Empty;
}

public sealed class StormMirrorReleaseItem
{
    [JsonPropertyName("version")]
    public string Version { get; set; } = string.Empty;

    [JsonPropertyName("title")]
    public string Title { get; set; } = string.Empty;

    [JsonPropertyName("notes")]
    public string Notes { get; set; } = string.Empty;

    [JsonPropertyName("createdAt")]
    public string CreatedAt { get; set; } = string.Empty;

    [JsonPropertyName("publishedAt")]
    public string PublishedAt { get; set; } = string.Empty;

    [JsonPropertyName("isPrerelease")]
    public bool IsPrerelease { get; set; }

    [JsonPropertyName("assets")]
    public List<StormMirrorAssetItem>? Assets { get; set; }
}

public sealed class StormMirrorRepositoryBlock
{
    [JsonPropertyName("releases")]
    public List<StormMirrorReleaseItem>? Releases { get; set; }
}

public sealed class StormMirrorReleasesResponse
{
    [JsonPropertyName("success")]
    public bool Success { get; set; }

    [JsonPropertyName("releases")]
    public List<StormMirrorReleaseItem>? Releases { get; set; }

    [JsonPropertyName("repository")]
    public JsonElement? Repository { get; set; }

    // Legacy single-release mirror payload fields
    [JsonPropertyName("version")]
    public string Version { get; set; } = string.Empty;

    [JsonPropertyName("download_url")]
    public string DownloadUrl { get; set; } = string.Empty;

    [JsonPropertyName("sha256")]
    public string Sha256 { get; set; } = string.Empty;

    [JsonPropertyName("changelog")]
    public string Changelog { get; set; } = string.Empty;
}

[JsonSerializable(typeof(GitHubReleaseResponse))]
[JsonSerializable(typeof(List<GitHubReleaseResponse>))]
[JsonSerializable(typeof(StormMirrorReleasesResponse))]
[JsonSerializable(typeof(StormMirrorRepositoryBlock))]
[JsonSerializable(typeof(StormMirrorReleaseItem))]
[JsonSerializable(typeof(List<StormMirrorReleaseItem>))]
[JsonSerializable(typeof(StormMirrorAssetItem))]
[JsonSerializable(typeof(JsonElement))]
internal partial class AuroraUpdateJsonContext : JsonSerializerContext
{
}

public sealed record AuroraDownloadProgress(
    long DownloadedBytes,
    long TotalBytes,
    double SpeedMbPerSec
);

public sealed record AuroraUpdateMirrorOption(
    string SourceKey,
    string SourceLabel,
    Version LatestVersion,
    string DownloadUrl,
    string Changelog,
    string? ExpectedSha256,
    string ReleasePageUrl,
    string AssetName,
    long AssetSizeBytes,
    DateTimeOffset? PublishedAtUtc
);

public sealed record AuroraUpdateCheckResult(
    bool IsUpdateAvailable,
    Version CurrentVersion,
    Version LatestVersion,
    string DownloadUrl,
    string Changelog,
    string? ExpectedSha256,
    string SourceMirror,
    string ReleasePageUrl = "",
    string AssetName = "",
    long AssetSizeBytes = 0,
    DateTimeOffset? PublishedAtUtc = null,
    bool CheckSucceeded = false,
    string? ErrorMessage = null,
    AuroraUpdateMirrorOption? GitHubOption = null,
    AuroraUpdateMirrorOption? StormOption = null
);

/// <summary>
/// Dual-mirror resilient auto-updater engine (GitHub Releases API + STORM GAMES WORLD mirror).
/// Enforces Law 9 (Assembly version compare, MZ/PK header magic verification, SHA-256 integrity, ESC cancel).
/// </summary>
public sealed class AuroraDualMirrorUpdater
{
    private const string SgwHost = "stormgamesworld.ru";
    private const string SgwFallbackIp = "87.255.6.63";
    private const int IoBufferBytes = 65536;
    private const int ParallelChunkCount = 4;
    private static readonly TimeSpan MetadataTimeout = TimeSpan.FromSeconds(15);

    private static readonly HttpClient s_httpClient = CreateResilientHttpClient();

    private static HttpClient CreateResilientHttpClient()
    {
        var handler = new SocketsHttpHandler
        {
            ConnectCallback = ConnectWithSgwFailoverAsync,
            ConnectTimeout = TimeSpan.FromSeconds(15),
            PooledConnectionLifetime = TimeSpan.FromMinutes(5),
            AllowAutoRedirect = true,
            MaxConnectionsPerServer = 8,
        };
        var client = new HttpClient(handler)
        {
            Timeout = Timeout.InfiniteTimeSpan,
            DefaultRequestVersion = HttpVersion.Version11,
            DefaultVersionPolicy = HttpVersionPolicy.RequestVersionExact,
        };
        client.DefaultRequestHeaders.UserAgent.ParseAdd("STORM_N64-AuroraFluid-Updater/1.3.16 (Windows; Android; Linux)");
        return client;
    }

    private static async ValueTask<Stream> ConnectWithSgwFailoverAsync(
        SocketsHttpConnectionContext context,
        CancellationToken ct)
    {
        string host = context.DnsEndPoint.Host;
        int port = context.DnsEndPoint.Port;
        bool isSgw = host.Equals(SgwHost, StringComparison.OrdinalIgnoreCase) ||
                     host.EndsWith("." + SgwHost, StringComparison.OrdinalIgnoreCase);
        var candidates = new List<IPAddress>();

        try
        {
            using var dnsCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
            dnsCts.CancelAfter(TimeSpan.FromSeconds(4));
            var resolved = await Dns.GetHostAddressesAsync(host, dnsCts.Token).ConfigureAwait(false);
            foreach (var ip in resolved)
            {
                if (IPAddress.IsLoopback(ip) || ip.Equals(IPAddress.Any) || ip.Equals(IPAddress.IPv6Any)) continue;
                if (!candidates.Contains(ip)) candidates.Add(ip);
            }
        }
        catch (OperationCanceledException) when (ct.IsCancellationRequested)
        {
            throw;
        }
        catch
        {
        }

        if (isSgw)
        {
            var fb = IPAddress.Parse(SgwFallbackIp);
            if (!candidates.Contains(fb)) candidates.Add(fb);
        }

        if (candidates.Count == 0) throw new SocketException((int)SocketError.HostNotFound);

        Exception? lastEx = null;
        foreach (var ip in candidates)
        {
            ct.ThrowIfCancellationRequested();
            var socket = new Socket(ip.AddressFamily, SocketType.Stream, ProtocolType.Tcp) { NoDelay = true };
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

    public const string DefaultGitHubOwner = "ReiKatari";
    public const string DefaultGitHubRepo = "STORM_N64";
    public const string DefaultSgwRepo = "STORM_N64";

    private static string ResolveSgwRepoSlug(string githubRepo)
        => string.Equals(githubRepo, DefaultGitHubRepo, StringComparison.OrdinalIgnoreCase)
            ? DefaultSgwRepo
            : githubRepo;

    public Task<AuroraUpdateCheckResult> CheckStormUpdateAsync(Version currentVersion, CancellationToken cancellationToken = default)
        => CheckForUpdateAsync(DefaultGitHubOwner, DefaultGitHubRepo, currentVersion, "storm", cancellationToken);

    public Task<AuroraUpdateCheckResult> CheckStormUpdateAsync(Version currentVersion, string preferredSource, CancellationToken cancellationToken = default)
        => CheckForUpdateAsync(DefaultGitHubOwner, DefaultGitHubRepo, currentVersion, preferredSource, cancellationToken);

    public static bool TryParseSemanticVersion(string? raw, out Version version)
    {
        version = new Version(0, 0, 0);
        if (string.IsNullOrWhiteSpace(raw)) return false;

        string clean = raw.Trim().TrimStart('v', 'V').Trim();
        int dashIdx = clean.IndexOf('-');
        if (dashIdx > 0) clean = clean[..dashIdx];
        int plusIdx = clean.IndexOf('+');
        if (plusIdx > 0) clean = clean[..plusIdx];

        if (clean.Count(c => c == '.') == 1)
        {
            clean += ".0";
        }

        return Version.TryParse(clean, out version!);
    }

    public static GitHubAssetInfo? SelectBestWindowsAsset(IReadOnlyList<GitHubAssetInfo>? assets)
    {
        if (assets == null || assets.Count == 0) return null;

        var windowsAssets = assets
            .Where(a => !string.IsNullOrWhiteSpace(a.Name) &&
                        !string.IsNullOrWhiteSpace(a.DownloadUrl) &&
                        !a.Name.EndsWith(".apk", StringComparison.OrdinalIgnoreCase))
            .ToList();

        if (windowsAssets.Count == 0) return null;

        return windowsAssets.FirstOrDefault(a =>
                   a.Name.Contains("setup", StringComparison.OrdinalIgnoreCase) &&
                   a.Name.EndsWith(".exe", StringComparison.OrdinalIgnoreCase))
               ?? windowsAssets.FirstOrDefault(a =>
                   a.Name.Contains("windows", StringComparison.OrdinalIgnoreCase) &&
                   a.Name.EndsWith(".zip", StringComparison.OrdinalIgnoreCase))
               ?? windowsAssets.FirstOrDefault(a => a.Name.EndsWith(".exe", StringComparison.OrdinalIgnoreCase))
               ?? windowsAssets.FirstOrDefault(a => a.Name.EndsWith(".zip", StringComparison.OrdinalIgnoreCase));
    }

    /// <summary>
    /// Checks GitHub Releases API and STORM GAMES WORLD mirrors in parallel and selects the newest Windows release.
    /// </summary>
    public Task<AuroraUpdateCheckResult> CheckForUpdateAsync(
        string githubOwner,
        string githubRepo,
        Version currentVersion,
        CancellationToken cancellationToken = default)
        => CheckForUpdateAsync(githubOwner, githubRepo, currentVersion, "storm", cancellationToken);

    /// <summary>
    /// Checks GitHub Releases API and STORM GAMES WORLD mirrors in parallel, respecting preferred default source when both match.
    /// </summary>
    public async Task<AuroraUpdateCheckResult> CheckForUpdateAsync(
        string githubOwner,
        string githubRepo,
        Version currentVersion,
        string preferredSource,
        CancellationToken cancellationToken = default)
    {
        var ghTask = TryCheckGitHubAsync(githubOwner, githubRepo, currentVersion, cancellationToken);
        var mirrorTask = TryCheckStormMirrorAsync(githubRepo, currentVersion, cancellationToken);

        await Task.WhenAll(ghTask, mirrorTask).ConfigureAwait(false);

        var (ghOk, ghBest) = await ghTask.ConfigureAwait(false);
        var (mirrorOk, mirrorBest) = await mirrorTask.ConfigureAwait(false);

        bool anySucceeded = ghOk || mirrorOk;

        AuroraUpdateMirrorOption? ghOpt = ghBest != null
            ? new AuroraUpdateMirrorOption(
                SourceKey: "github",
                SourceLabel: "GitHub",
                LatestVersion: ghBest.LatestVersion,
                DownloadUrl: ghBest.DownloadUrl,
                Changelog: ghBest.Changelog,
                ExpectedSha256: ghBest.ExpectedSha256,
                ReleasePageUrl: ghBest.ReleasePageUrl,
                AssetName: ghBest.AssetName,
                AssetSizeBytes: ghBest.AssetSizeBytes,
                PublishedAtUtc: ghBest.PublishedAtUtc)
            : null;

        AuroraUpdateMirrorOption? stormOpt = mirrorBest != null
            ? new AuroraUpdateMirrorOption(
                SourceKey: "storm",
                SourceLabel: "STORM GAMES WORLD",
                LatestVersion: mirrorBest.LatestVersion,
                DownloadUrl: mirrorBest.DownloadUrl,
                Changelog: mirrorBest.Changelog,
                ExpectedSha256: mirrorBest.ExpectedSha256,
                ReleasePageUrl: mirrorBest.ReleasePageUrl,
                AssetName: mirrorBest.AssetName,
                AssetSizeBytes: mirrorBest.AssetSizeBytes,
                PublishedAtUtc: mirrorBest.PublishedAtUtc)
            : null;

        bool preferGitHub = string.Equals(preferredSource, "github", StringComparison.OrdinalIgnoreCase);
        AuroraUpdateCheckResult? bestCandidate = null;
        if (ghBest != null && mirrorBest != null)
        {
            if (ghBest.LatestVersion == mirrorBest.LatestVersion)
            {
                bestCandidate = preferGitHub ? ghBest : mirrorBest;
            }
            else
            {
                bestCandidate = mirrorBest.LatestVersion > ghBest.LatestVersion ? mirrorBest : ghBest;
            }
        }
        else
        {
            bestCandidate = ghBest ?? mirrorBest;
        }

        if (bestCandidate != null && bestCandidate.LatestVersion > currentVersion)
        {
            return bestCandidate with
            {
                CheckSucceeded = true,
                GitHubOption = ghOpt,
                StormOption = stormOpt
            };
        }

        if (!anySucceeded)
        {
            return new AuroraUpdateCheckResult(
                IsUpdateAvailable: false,
                CurrentVersion: currentVersion,
                LatestVersion: currentVersion,
                DownloadUrl: string.Empty,
                Changelog: string.Empty,
                ExpectedSha256: null,
                SourceMirror: "None",
                CheckSucceeded: false,
                ErrorMessage: AuroraLocalizationService.Instance.GetString("UpdaterBothMirrorsFailed")
            );
        }

        string sourceLabel = preferGitHub
            ? (ghOk ? "GitHub" : "STORM GAMES WORLD")
            : (mirrorOk ? "STORM GAMES WORLD" : "GitHub");
        return new AuroraUpdateCheckResult(
            IsUpdateAvailable: false,
            CurrentVersion: currentVersion,
            LatestVersion: currentVersion,
            DownloadUrl: string.Empty,
            Changelog: string.Empty,
            ExpectedSha256: null,
            SourceMirror: sourceLabel,
            ReleasePageUrl: $"https://github.com/{githubOwner}/{githubRepo}/releases",
            CheckSucceeded: true,
            GitHubOption: ghOpt,
            StormOption: stormOpt
        );
    }

    private static async Task<(bool Succeeded, AuroraUpdateCheckResult? Best)> TryCheckGitHubAsync(
        string githubOwner,
        string githubRepo,
        Version currentVersion,
        CancellationToken ct)
    {
        bool ok = false;
        var candidates = new List<AuroraUpdateCheckResult>();

        try
        {
            var listUrl = $"https://api.github.com/repos/{githubOwner}/{githubRepo}/releases?per_page=10";
            using var metaCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
            metaCts.CancelAfter(MetadataTimeout);
            using var req = new HttpRequestMessage(HttpMethod.Get, listUrl);
            using var resp = await s_httpClient.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, metaCts.Token).ConfigureAwait(false);

            if (resp.IsSuccessStatusCode)
            {
                ok = true;
                await using var stream = await resp.Content.ReadAsStreamAsync(metaCts.Token).ConfigureAwait(false);
                var releases = await JsonSerializer.DeserializeAsync(stream, AuroraUpdateJsonContext.Default.ListGitHubReleaseResponse, metaCts.Token).ConfigureAwait(false);
                if (releases != null)
                {
                    foreach (var rel in releases.Where(r => !r.Draft && !r.Prerelease))
                    {
                        var mapped = MapGitHubRelease(rel, githubOwner, githubRepo, currentVersion);
                        if (mapped != null) candidates.Add(mapped);
                    }
                }
            }
        }
        catch (OperationCanceledException) when (ct.IsCancellationRequested)
        {
            throw;
        }
        catch
        {
            // Fallback to /releases/latest
        }

        if (candidates.Count == 0)
        {
            try
            {
                var latestUrl = $"https://api.github.com/repos/{githubOwner}/{githubRepo}/releases/latest";
                using var metaCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
                metaCts.CancelAfter(MetadataTimeout);
                using var req = new HttpRequestMessage(HttpMethod.Get, latestUrl);
                using var resp = await s_httpClient.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, metaCts.Token).ConfigureAwait(false);
                if (resp.IsSuccessStatusCode)
                {
                    ok = true;
                    await using var stream = await resp.Content.ReadAsStreamAsync(metaCts.Token).ConfigureAwait(false);
                    var rel = await JsonSerializer.DeserializeAsync(stream, AuroraUpdateJsonContext.Default.GitHubReleaseResponse, metaCts.Token).ConfigureAwait(false);
                    if (rel != null && !rel.Draft && !rel.Prerelease)
                    {
                        var mapped = MapGitHubRelease(rel, githubOwner, githubRepo, currentVersion);
                        if (mapped != null) candidates.Add(mapped);
                    }
                }
            }
            catch (OperationCanceledException) when (ct.IsCancellationRequested)
            {
                throw;
            }
            catch
            {
                // Ignore and rely on mirror
            }
        }

        var best = candidates.OrderByDescending(c => c.LatestVersion).FirstOrDefault();
        return (ok, best);
    }

    private static AuroraUpdateCheckResult? MapGitHubRelease(
        GitHubReleaseResponse rel,
        string owner,
        string repo,
        Version currentVersion)
    {
        if (!TryParseSemanticVersion(rel.TagName, out var remoteVersion) || remoteVersion <= currentVersion)
        {
            return null;
        }

        var asset = SelectBestWindowsAsset(rel.Assets);
        if (asset == null) return null;

        DateTimeOffset? published = DateTimeOffset.TryParse(
            !string.IsNullOrWhiteSpace(rel.PublishedAt) ? rel.PublishedAt : rel.CreatedAt,
            out var dto)
            ? dto
            : null;

        string pageUrl = !string.IsNullOrWhiteSpace(rel.HtmlUrl)
            ? rel.HtmlUrl
            : $"https://github.com/{owner}/{repo}/releases/tag/{rel.TagName}";

        return new AuroraUpdateCheckResult(
            IsUpdateAvailable: true,
            CurrentVersion: currentVersion,
            LatestVersion: remoteVersion,
            DownloadUrl: asset.DownloadUrl,
            Changelog: rel.Body ?? string.Empty,
            ExpectedSha256: null,
            SourceMirror: "GitHub",
            ReleasePageUrl: pageUrl,
            AssetName: asset.Name,
            AssetSizeBytes: asset.Size,
            PublishedAtUtc: published,
            CheckSucceeded: true
        );
    }

    private static async Task<(bool Succeeded, AuroraUpdateCheckResult? Best)> TryCheckStormMirrorAsync(
        string githubRepo,
        Version currentVersion,
        CancellationToken ct)
    {
        string sgwRepo = ResolveSgwRepoSlug(githubRepo);
        string[] mirrorUrls =
        {
            $"https://stormgamesworld.ru/api/programs/releases?repo={sgwRepo}",
            $"https://stormgamesworld.ru/api/programs?repo={sgwRepo}"
        };

        bool anyOk = false;
        var candidates = new List<AuroraUpdateCheckResult>();

        foreach (var mirrorUrl in mirrorUrls)
        {
            try
            {
                const string host = "https://stormgamesworld.ru";
                using var metaCts = CancellationTokenSource.CreateLinkedTokenSource(ct);
                metaCts.CancelAfter(MetadataTimeout);

                using var req = new HttpRequestMessage(HttpMethod.Get, mirrorUrl);
                using var resp = await s_httpClient.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, metaCts.Token).ConfigureAwait(false);
                if (!resp.IsSuccessStatusCode) continue;

                anyOk = true;
                await using var stream = await resp.Content.ReadAsStreamAsync(metaCts.Token).ConfigureAwait(false);
                var data = await JsonSerializer.DeserializeAsync(stream, AuroraUpdateJsonContext.Default.StormMirrorReleasesResponse, metaCts.Token).ConfigureAwait(false);
                if (data == null) continue;

                List<StormMirrorReleaseItem>? list = data.Releases;
                if ((list == null || list.Count == 0) &&
                    data.Repository is JsonElement repoEl &&
                    repoEl.ValueKind == JsonValueKind.Object &&
                    repoEl.TryGetProperty("releases", out var relsProp))
                {
                    list = JsonSerializer.Deserialize(relsProp.GetRawText(), AuroraUpdateJsonContext.Default.ListStormMirrorReleaseItem);
                }
                if (list != null && list.Count > 0)
                {
                    foreach (var item in list.Where(r => !r.IsPrerelease))
                    {
                        if (!TryParseSemanticVersion(item.Version, out var remoteVer) || remoteVer <= currentVersion) continue;

                        var mappedAssets = (item.Assets ?? []).Select(a => new GitHubAssetInfo
                        {
                            Name = a.Name,
                            DownloadUrl = NormalizeMirrorDownloadUrl(
                                !string.IsNullOrWhiteSpace(a.DownloadUrl) ? a.DownloadUrl : a.BrowserDownloadUrl,
                                a.Name,
                                host,
                                githubRepo),
                            Size = a.Size
                        }).ToList();

                        var asset = SelectBestWindowsAsset(mappedAssets);
                        if (asset == null)
                        {
                            string verStr = remoteVer.ToString();
                            string setupName = $"{githubRepo}_{verStr}_Setup.exe";
                            string repoFolder = githubRepo.ToLowerInvariant();
                            asset = new GitHubAssetInfo
                            {
                                Name = setupName,
                                DownloadUrl = $"{host}/uploads/programs/{repoFolder}/{setupName}",
                                Size = 0
                            };
                        }

                        DateTimeOffset? published = DateTimeOffset.TryParse(
                            !string.IsNullOrWhiteSpace(item.PublishedAt) ? item.PublishedAt : item.CreatedAt,
                            out var dto)
                            ? dto
                            : null;

                        candidates.Add(new AuroraUpdateCheckResult(
                            IsUpdateAvailable: true,
                            CurrentVersion: currentVersion,
                            LatestVersion: remoteVer,
                            DownloadUrl: asset.DownloadUrl,
                            Changelog: item.Notes ?? string.Empty,
                            ExpectedSha256: null,
                            SourceMirror: "STORM GAMES WORLD",
                            ReleasePageUrl: $"{host}/programs?repo={githubRepo}&tag={item.Version}",
                            AssetName: asset.Name,
                            AssetSizeBytes: asset.Size,
                            PublishedAtUtc: published,
                            CheckSucceeded: true
                        ));
                    }
                }
                else if (TryParseSemanticVersion(data.Version, out var singleVer) && singleVer > currentVersion && !string.IsNullOrWhiteSpace(data.DownloadUrl))
                {
                    string normUrl = NormalizeMirrorDownloadUrl(data.DownloadUrl, Path.GetFileName(data.DownloadUrl), host, githubRepo);
                    if (!normUrl.EndsWith(".apk", StringComparison.OrdinalIgnoreCase))
                    {
                        candidates.Add(new AuroraUpdateCheckResult(
                            IsUpdateAvailable: true,
                            CurrentVersion: currentVersion,
                            LatestVersion: singleVer,
                            DownloadUrl: normUrl,
                            Changelog: data.Changelog ?? string.Empty,
                            ExpectedSha256: string.IsNullOrWhiteSpace(data.Sha256) ? null : data.Sha256,
                            SourceMirror: "STORM GAMES WORLD",
                            ReleasePageUrl: $"{host}/programs?repo={githubRepo}",
                            AssetName: Path.GetFileName(normUrl),
                            AssetSizeBytes: 0,
                            PublishedAtUtc: null,
                            CheckSucceeded: true
                        ));
                    }
                }

                if (candidates.Count > 0) break;
            }
            catch (OperationCanceledException) when (ct.IsCancellationRequested)
            {
                throw;
            }
            catch
            {
                // Try next mirror URL
            }
        }

        var best = candidates.OrderByDescending(c => c.LatestVersion).FirstOrDefault();
        return (anyOk, best);
    }

    private sealed record MirrorProbeResult(string Url, bool Succeeded, int HttpCode, bool SupportsRange, long TotalBytes, long ElapsedMs);

    private static string NormalizeMirrorDownloadUrl(string rawUrl, string fileName, string host, string repo)
    {
        string trimmed = (rawUrl ?? string.Empty).Trim();
        string repoLower = repo.ToLowerInvariant();
        if (string.IsNullOrEmpty(trimmed))
        {
            return $"{host}/uploads/programs/{repoLower}/{fileName}";
        }
        trimmed = trimmed
            .Replace("https://0.0.0.0:4000", host, StringComparison.OrdinalIgnoreCase)
            .Replace("http://0.0.0.0:4000", host, StringComparison.OrdinalIgnoreCase);
        if (trimmed.StartsWith("http://", StringComparison.OrdinalIgnoreCase) ||
            trimmed.StartsWith("https://", StringComparison.OrdinalIgnoreCase))
        {
            return trimmed;
        }
        if (trimmed.StartsWith('/'))
        {
            return $"{host}{trimmed}";
        }
        return trimmed.Contains('/')
            ? $"{host}/{trimmed}"
            : $"{host}/uploads/programs/{repoLower}/{trimmed}";
    }

    /// <summary>
    /// Simple overload retaining 0..1 normalized progress callbacks.
    /// </summary>
    public Task<bool> DownloadAndVerifyAsync(
        string downloadUrl,
        string destinationFilePath,
        string? expectedSha256 = null,
        IProgress<double>? progress = null,
        CancellationToken cancellationToken = default)
    {
        IProgress<AuroraDownloadProgress>? detailed = progress == null
            ? null
            : new Progress<AuroraDownloadProgress>(p =>
            {
                if (p.TotalBytes > 0)
                {
                    progress.Report((double)p.DownloadedBytes / p.TotalBytes);
                }
            });

        return DownloadAndVerifyAsync(downloadUrl, destinationFilePath, expectedSha256, detailed, cancellationToken);
    }

    /// <summary>
    /// Downloads the update package with 4-chunk parallel Range acceleration (single-stream fallback),
    /// live EMA MB/s progress, magic binary verification, and SHA-256 check.
    /// </summary>
    public async Task<bool> DownloadAndVerifyAsync(
        string downloadUrl,
        string destinationFilePath,
        string? expectedSha256,
        IProgress<AuroraDownloadProgress>? detailedProgress,
        CancellationToken cancellationToken = default,
        string? githubRepo = null)
    {
        if (string.IsNullOrWhiteSpace(downloadUrl)) return false;

        Directory.CreateDirectory(Path.GetDirectoryName(destinationFilePath) ?? Path.GetTempPath());
        var candidateUrls = new List<string> { downloadUrl };
        string fileName = Path.GetFileName(destinationFilePath);
        if (!string.IsNullOrWhiteSpace(githubRepo) && !string.IsNullOrWhiteSpace(fileName))
        {
            string sgwRepo = ResolveSgwRepoSlug(githubRepo);
            string sgwLower = $"https://stormgamesworld.ru/uploads/programs/{sgwRepo.ToLowerInvariant()}/{fileName}";
            if (!candidateUrls.Any(u => string.Equals(u, sgwLower, StringComparison.OrdinalIgnoreCase))) candidateUrls.Add(sgwLower);
            string sgwOrig = $"https://stormgamesworld.ru/uploads/programs/{sgwRepo}/{fileName}";
            if (!candidateUrls.Any(u => string.Equals(u, sgwOrig, StringComparison.OrdinalIgnoreCase))) candidateUrls.Add(sgwOrig);
        }

        var tempPath = destinationFilePath + ".tmp";
        var (rankedUrls, probeMap) = await ProbeCandidateUrlsAsync(candidateUrls, cancellationToken).ConfigureAwait(false);

        foreach (var url in rankedUrls)
        {
            try
            {
                if (File.Exists(tempPath)) File.Delete(tempPath);

                bool downloaded = false;
                if (probeMap.TryGetValue(url, out var probe) &&
                    probe.Succeeded &&
                    probe.SupportsRange &&
                    probe.TotalBytes >= 4L * 1024 * 1024)
                {
                    downloaded = await TryDownloadParallelRangeAsync(url, tempPath, probe.TotalBytes, detailedProgress, cancellationToken).ConfigureAwait(false);
                }

                if (!downloaded)
                {
                    downloaded = await DownloadSingleStreamAsync(url, tempPath, detailedProgress, cancellationToken).ConfigureAwait(false);
                }

                if (!downloaded)
                {
                    if (File.Exists(tempPath)) File.Delete(tempPath);
                    continue;
                }

                if (!VerifyBinaryMagicHeader(tempPath))
                {
                    File.Delete(tempPath);
                    continue;
                }

                if (!string.IsNullOrEmpty(expectedSha256))
                {
                    using var sha = SHA256.Create();
                    await using var verifyStream = File.OpenRead(tempPath);
                    var hashBytes = await sha.ComputeHashAsync(verifyStream, cancellationToken).ConfigureAwait(false);
                    var computedHash = Convert.ToHexString(hashBytes);

                    if (!string.Equals(computedHash, expectedSha256, StringComparison.OrdinalIgnoreCase))
                    {
                        File.Delete(tempPath);
                        continue;
                    }
                }

                if (File.Exists(destinationFilePath))
                {
                    File.Delete(destinationFilePath);
                }
                File.Move(tempPath, destinationFilePath);
                return true;
            }
            catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
            {
                if (File.Exists(tempPath))
                {
                    try { File.Delete(tempPath); } catch { }
                }
                throw;
            }
            catch
            {
                if (File.Exists(tempPath))
                {
                    try { File.Delete(tempPath); } catch { }
                }
            }
        }

        return false;
    }

    private static async Task<(List<string> RankedUrls, Dictionary<string, MirrorProbeResult> Probes)> ProbeCandidateUrlsAsync(
        IReadOnlyList<string> candidateUrls,
        CancellationToken cancellationToken)
    {
        using var probeCts = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
        probeCts.CancelAfter(TimeSpan.FromSeconds(5));
        var tasks = candidateUrls.Select(u => ProbeDownloadMirrorAsync(u, probeCts.Token)).ToArray();
        try
        {
            await Task.WhenAll(tasks).ConfigureAwait(false);
        }
        catch
        {
            // Collect whichever probes completed within the window
        }

        var map = new Dictionary<string, MirrorProbeResult>(StringComparer.OrdinalIgnoreCase);
        foreach (var t in tasks)
        {
            if (t.IsCompletedSuccessfully)
            {
                map[t.Result.Url] = t.Result;
            }
        }

        var healthy = candidateUrls
            .Where(u => map.TryGetValue(u, out var r) && r.Succeeded)
            .OrderBy(u => map[u].ElapsedMs)
            .ToList();
        var rest = candidateUrls
            .Where(u => !map.TryGetValue(u, out var r) || (!r.Succeeded && r.HttpCode != 404))
            .ToList();
        var notFound = candidateUrls
            .Where(u => map.TryGetValue(u, out var r) && r.HttpCode == 404)
            .ToList();

        var ranked = healthy.Concat(rest).Concat(notFound).Distinct(StringComparer.OrdinalIgnoreCase).ToList();
        return (ranked, map);
    }

    private static async Task<MirrorProbeResult> ProbeDownloadMirrorAsync(string url, CancellationToken ct)
    {
        var sw = Stopwatch.StartNew();
        try
        {
            using var req = new HttpRequestMessage(HttpMethod.Get, url);
            req.Headers.Range = new RangeHeaderValue(0, 0);
            using var resp = await s_httpClient.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, ct).ConfigureAwait(false);
            int code = (int)resp.StatusCode;
            if (!resp.IsSuccessStatusCode)
            {
                return new MirrorProbeResult(url, false, code, false, -1L, sw.ElapsedMilliseconds);
            }

            long total = -1L;
            bool supportsRange = false;
            var contentRange = resp.Content.Headers.ContentRange;
            if (code == 206 && contentRange?.Length is > 0)
            {
                total = contentRange.Length.Value;
                supportsRange = true;
            }
            else if (resp.Content.Headers.ContentLength is > 0)
            {
                total = resp.Content.Headers.ContentLength.Value;
                supportsRange = resp.Headers.AcceptRanges.Any(a => string.Equals(a, "bytes", StringComparison.OrdinalIgnoreCase));
            }

            return new MirrorProbeResult(url, true, code, supportsRange, total, Math.Max(1L, sw.ElapsedMilliseconds));
        }
        catch (OperationCanceledException) when (ct.IsCancellationRequested)
        {
            throw;
        }
        catch
        {
            return new MirrorProbeResult(url, false, 0, false, -1L, Math.Max(1L, sw.ElapsedMilliseconds));
        }
    }

    private static async Task<bool> DownloadSingleStreamAsync(
        string url,
        string tempPath,
        IProgress<AuroraDownloadProgress>? detailedProgress,
        CancellationToken cancellationToken)
    {
        using var resp = await s_httpClient.GetAsync(url, HttpCompletionOption.ResponseHeadersRead, cancellationToken).ConfigureAwait(false);
        if (!resp.IsSuccessStatusCode) return false;

        long totalBytes = resp.Content.Headers.ContentLength ?? -1L;
        await using var inStream = await resp.Content.ReadAsStreamAsync(cancellationToken).ConfigureAwait(false);
        await using (var outStream = new FileStream(tempPath, FileMode.Create, FileAccess.Write, FileShare.None, IoBufferBytes, FileOptions.Asynchronous | FileOptions.SequentialScan))
        {
            var buffer = new byte[IoBufferBytes];
            long bytesReadTotal = 0;
            long lastSampleBytes = 0;
            long lastSampleTicks = Environment.TickCount64;
            double emaSpeed = 0.0;

            detailedProgress?.Report(new AuroraDownloadProgress(0, totalBytes, 0.0));

            int read;
            while ((read = await inStream.ReadAsync(buffer, cancellationToken).ConfigureAwait(false)) > 0)
            {
                await outStream.WriteAsync(buffer.AsMemory(0, read), cancellationToken).ConfigureAwait(false);
                bytesReadTotal += read;

                long nowTicks = Environment.TickCount64;
                long dtMs = nowTicks - lastSampleTicks;
                if (dtMs >= 250 || (totalBytes > 0 && bytesReadTotal >= totalBytes))
                {
                    if (dtMs > 0)
                    {
                        double instant = ((bytesReadTotal - lastSampleBytes) / (1024.0 * 1024.0)) / (dtMs / 1000.0);
                        emaSpeed = emaSpeed <= 0.01 ? instant : (emaSpeed * 0.65 + instant * 0.35);
                        lastSampleTicks = nowTicks;
                        lastSampleBytes = bytesReadTotal;
                    }
                    detailedProgress?.Report(new AuroraDownloadProgress(bytesReadTotal, totalBytes, emaSpeed));
                }
            }

            await outStream.FlushAsync(cancellationToken).ConfigureAwait(false);
        }

        return File.Exists(tempPath) && new FileInfo(tempPath).Length > 0;
    }

    private static async Task<bool> TryDownloadParallelRangeAsync(
        string url,
        string tempPath,
        long totalBytes,
        IProgress<AuroraDownloadProgress>? detailedProgress,
        CancellationToken cancellationToken)
    {
        var parPath = tempPath + ".par";
        try
        {
            if (File.Exists(parPath)) File.Delete(parPath);
            using (var prealloc = new FileStream(parPath, FileMode.Create, FileAccess.Write, FileShare.ReadWrite))
            {
                prealloc.SetLength(totalBytes);
            }

            int maxBySize = (int)Math.Max(1L, totalBytes / (2L * 1024 * 1024));
            int chunkCount = Math.Min(ParallelChunkCount, maxBySize);
            if (chunkCount <= 1)
            {
                File.Delete(parPath);
                return false;
            }

            long baseChunkSize = totalBytes / chunkCount;
            long remainder = totalBytes % chunkCount;
            var ranges = new List<(long Start, long End)>(chunkCount);
            long offset = 0;
            for (int i = 0; i < chunkCount; i++)
            {
                long size = baseChunkSize + (i < remainder ? 1L : 0L);
                long end = offset + size - 1L;
                ranges.Add((offset, end));
                offset = end + 1L;
            }

            long totalDownloaded = 0;
            long lastSampleBytes = 0;
            long lastSampleTicks = Environment.TickCount64;
            double emaSpeed = 0.0;
            object progressGate = new();

            void Report(bool force = false)
            {
                long dl = Math.Min(Interlocked.Read(ref totalDownloaded), totalBytes);
                long nowTicks = Environment.TickCount64;
                if (!force && (nowTicks - Volatile.Read(ref lastSampleTicks)) < 250 && dl < totalBytes)
                {
                    return;
                }
                lock (progressGate)
                {
                    long innerDl = Math.Min(Interlocked.Read(ref totalDownloaded), totalBytes);
                    long innerNow = Environment.TickCount64;
                    long dtMs = innerNow - lastSampleTicks;
                    if (!force && dtMs < 250 && innerDl < totalBytes) return;
                    if (dtMs > 0)
                    {
                        double instant = ((innerDl - lastSampleBytes) / (1024.0 * 1024.0)) / (dtMs / 1000.0);
                        emaSpeed = emaSpeed <= 0.01 ? instant : (emaSpeed * 0.65 + instant * 0.35);
                        lastSampleTicks = innerNow;
                        lastSampleBytes = innerDl;
                    }
                    detailedProgress?.Report(new AuroraDownloadProgress(innerDl, totalBytes, emaSpeed));
                }
            }

            Report(force: true);

            using var parallelCts = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
            using SafeFileHandle handle = File.OpenHandle(parPath, FileMode.Open, FileAccess.ReadWrite, FileShare.ReadWrite, FileOptions.Asynchronous);

            var chunkTasks = ranges.Select(r => Task.Run(async () =>
            {
                long expected = (r.End - r.Start) + 1L;
                long written = 0;
                var buffer = new byte[IoBufferBytes];

                for (int attempt = 0; attempt < 3 && written < expected; attempt++)
                {
                    parallelCts.Token.ThrowIfCancellationRequested();
                    long reqStart = r.Start + written;
                    using var req = new HttpRequestMessage(HttpMethod.Get, url);
                    req.Headers.Range = new RangeHeaderValue(reqStart, r.End);
                    using var resp = await s_httpClient.SendAsync(req, HttpCompletionOption.ResponseHeadersRead, parallelCts.Token).ConfigureAwait(false);
                    if (resp.StatusCode != HttpStatusCode.PartialContent)
                    {
                        throw new HttpRequestException($"Expected 206 Partial Content for range {reqStart}-{r.End}, got {(int)resp.StatusCode}");
                    }

                    await using var stream = await resp.Content.ReadAsStreamAsync(parallelCts.Token).ConfigureAwait(false);
                    while (written < expected)
                    {
                        int toRead = (int)Math.Min(buffer.Length, expected - written);
                        int read = await stream.ReadAsync(buffer.AsMemory(0, toRead), parallelCts.Token).ConfigureAwait(false);
                        if (read <= 0) break;
                        await RandomAccess.WriteAsync(handle, buffer.AsMemory(0, read), r.Start + written, parallelCts.Token).ConfigureAwait(false);
                        written += read;
                        long curTotal = Interlocked.Add(ref totalDownloaded, read);
                        Report(force: curTotal >= totalBytes);
                    }
                }

                if (written != expected)
                {
                    throw new IOException($"Incomplete range slice {r.Start}-{r.End}: {written}/{expected}");
                }
            }, parallelCts.Token)).ToArray();

            try
            {
                await Task.WhenAll(chunkTasks).ConfigureAwait(false);
            }
            catch
            {
                parallelCts.Cancel();
                throw;
            }

            if (Interlocked.Read(ref totalDownloaded) != totalBytes)
            {
                File.Delete(parPath);
                return false;
            }

            Report(force: true);
            handle.Dispose();
            if (File.Exists(tempPath)) File.Delete(tempPath);
            File.Move(parPath, tempPath);
            return File.Exists(tempPath) && new FileInfo(tempPath).Length == totalBytes;
        }
        catch (OperationCanceledException) when (cancellationToken.IsCancellationRequested)
        {
            if (File.Exists(parPath)) { try { File.Delete(parPath); } catch { } }
            throw;
        }
        catch
        {
            if (File.Exists(parPath)) { try { File.Delete(parPath); } catch { } }
            return false;
        }
    }

    /// <summary>
    /// Verifies PE 'MZ' magic header for Windows binaries or 'PK' header for ZIP/APK packages.
    /// </summary>
    public static bool VerifyBinaryMagicHeader(string filePath)
    {
        try
        {
            using var fs = File.OpenRead(filePath);
            var header = new byte[4];
            int read = fs.Read(header, 0, 4);
            if (read < 2) return false;

            if (header[0] == 0x4D && header[1] == 0x5A)
            {
                return true;
            }

            if (read >= 4 && header[0] == 0x50 && header[1] == 0x4B && header[2] == 0x03 && header[3] == 0x04)
            {
                return true;
            }

            return false;
        }
        catch
        {
            return false;
        }
    }
}
