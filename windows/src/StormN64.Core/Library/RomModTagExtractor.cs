// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Globalization;
using System.Text.RegularExpressions;
using StormN64.Core.Configuration;

namespace StormN64.Core.Library;

public static partial class RomModTagExtractor
{
    public const string AnyModSentinel = "__ANY_MOD__";

    [GeneratedRegex(@"\.(?:z64|n64|v64|ndd|d64|wad|cmd|zip|7z|rar)$", RegexOptions.IgnoreCase)]
    private static partial Regex ExtensionRegex();

    [GeneratedRegex(@"\[([^\]]+)\]|\(([^)]+)\)")]
    private static partial Regex BracketGroupRegex();

    [GeneratedRegex(@"[\u2010-\u2015\u2212]")]
    private static partial Regex UnicodeDashRegex();

    [GeneratedRegex(@"\s+")]
    private static partial Regex WhitespaceRegex();

    [GeneratedRegex(@"^MOD(?:\s*[-:_/]\s*(.+)|\s+(.+))?$", RegexOptions.IgnoreCase)]
    private static partial Regex ModPrefixRegex();

    [GeneratedRegex(@"^(.+?)\s*[-:_/]\s*MOD$", RegexOptions.IgnoreCase)]
    private static partial Regex ModSuffixRegex();

    [GeneratedRegex(@"(?:\s+(?:v|ver|rev)\.?\s*\d+(?:\.\d+)*|\s+\d+\.\d+(?:\.\d+)*)$", RegexOptions.IgnoreCase)]
    private static partial Regex TrailingVersionRegex();

    [GeneratedRegex(@"\bM\.([A-Za-z\u0400-\u04FF])", RegexOptions.IgnoreCase)]
    private static partial Regex MSpacingRegex();

    [GeneratedRegex(@"(?:^|[\s.\-_/])(?:RUS|RU|RUSSIAN)(?:$|[\s.\-_/])", RegexOptions.IgnoreCase)]
    private static partial Regex RussianModRegex();

    public static IReadOnlyList<string> ExtractModTags(params string?[] sources)
    {
        var deduped = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
        var ordered = new List<string>();

        foreach (var rawSource in sources)
        {
            if (string.IsNullOrWhiteSpace(rawSource)) continue;
            var withoutExt = ExtensionRegex().Replace(rawSource.Trim(), string.Empty);

            foreach (Match match in BracketGroupRegex().Matches(withoutExt))
            {
                string rawInner = match.Groups[1].Success ? match.Groups[1].Value : match.Groups[2].Value;
                string inner = UnicodeDashRegex().Replace(rawInner, "-");
                inner = WhitespaceRegex().Replace(inner, " ").Trim();
                if (string.IsNullOrEmpty(inner)) continue;

                string? tag = ParseGroupToModTag(inner);
                if (tag == null) continue;

                if (deduped.TryAdd(tag, tag))
                {
                    ordered.Add(tag);
                }
            }
        }

        return ordered;
    }

    private static string? ParseGroupToModTag(string inner)
    {
        string? rawPart = null;
        var prefixMatch = ModPrefixRegex().Match(inner);
        if (prefixMatch.Success)
        {
            rawPart = (prefixMatch.Groups[1].Success ? prefixMatch.Groups[1].Value : prefixMatch.Groups[2].Value).Trim();
            if (string.IsNullOrEmpty(rawPart))
            {
                return "MOD";
            }
        }
        else
        {
            var suffixMatch = ModSuffixRegex().Match(inner);
            if (!suffixMatch.Success) return null;
            rawPart = suffixMatch.Groups[1].Value.Trim();
        }

        if (string.IsNullOrWhiteSpace(rawPart)) return "MOD";

        string withoutVersion = TrailingVersionRegex().Replace(rawPart, string.Empty)
            .Trim()
            .Trim('-', ':', '_', '/', '.')
            .Trim();

        if (string.IsNullOrEmpty(withoutVersion)) return "MOD";

        string mSpaced = MSpacingRegex().Replace(withoutVersion, m => $"M. {m.Groups[1].Value}");
        string normalized = NormalizeCasePreservingMixed(mSpaced);
        return string.IsNullOrEmpty(normalized) ? "MOD" : $"MOD - {normalized}";
    }

    private static string NormalizeCasePreservingMixed(string value)
    {
        bool hasAsciiLetters = false;
        bool hasLower = false;
        bool hasUpper = false;
        foreach (char c in value)
        {
            if (char.IsAsciiLetter(c)) hasAsciiLetters = true;
            if (char.IsLetter(c))
            {
                if (char.IsLower(c)) hasLower = true;
                else if (char.IsUpper(c)) hasUpper = true;
            }
        }
        if (!hasAsciiLetters) return value;
        return (hasLower && hasUpper) ? value : value.ToUpper(CultureInfo.InvariantCulture);
    }

    public static IReadOnlyList<string> ExtractModTags(GbcaRomRecord rom)
    {
        return ExtractModTags(rom.FileName, rom.Title);
    }

    public static string? PrimaryModTag(params string?[] sources)
    {
        var tags = ExtractModTags(sources);
        if (tags.Count == 0) return null;
        return tags.FirstOrDefault(IsRussianModTag) ?? tags[0];
    }

    public static string? PrimaryModTag(GbcaRomRecord rom)
    {
        return PrimaryModTag(rom.FileName, rom.Title);
    }

    public static bool IsRussianModTag(string tag)
    {
        return RussianModRegex().IsMatch(tag);
    }

    public static (int TotalModCount, List<(string Tag, int Count)> Options) CollectAvailableModOptions(IEnumerable<GbcaRomRecord> roms)
    {
        int totalModCount = 0;
        var counts = new Dictionary<string, int>(StringComparer.OrdinalIgnoreCase);

        foreach (var rom in roms)
        {
            var tags = ExtractModTags(rom);
            if (tags.Count == 0) continue;
            totalModCount++;
            foreach (var tag in tags)
            {
                counts[tag] = counts.TryGetValue(tag, out int c) ? c + 1 : 1;
            }
        }

        var sorted = counts
            .Where(kv => !string.IsNullOrWhiteSpace(kv.Key) && kv.Value > 0)
            .Select(kv => (Tag: kv.Key, Count: kv.Value))
            .OrderBy(item => ModPriority(item.Tag))
            .ThenByDescending(item => item.Count)
            .ThenBy(item => item.Tag, StringComparer.OrdinalIgnoreCase)
            .ToList();

        return (totalModCount, sorted);
    }

    private static int ModPriority(string tag)
    {
        string upper = tag.ToUpper(CultureInfo.InvariantCulture);
        if (upper == "MOD - M. RUS") return 0;
        if (upper == "MOD - RUS") return 1;
        if (IsRussianModTag(tag)) return 2;
        return 3;
    }

    public static bool MatchesFilter(IReadOnlyList<string> tags, string? modFilter)
    {
        if (string.IsNullOrWhiteSpace(modFilter)) return true;
        if (string.Equals(modFilter, AnyModSentinel, StringComparison.Ordinal))
        {
            return tags.Count > 0;
        }
        return tags.Any(t => string.Equals(t, modFilter, StringComparison.OrdinalIgnoreCase));
    }

    public static bool MatchesFilter(string? fileName, string? title, string? modFilter)
    {
        if (string.IsNullOrWhiteSpace(modFilter)) return true;
        return MatchesFilter(ExtractModTags(fileName, title), modFilter);
    }

    public static bool MatchesFilter(GbcaRomRecord rom, string? modFilter)
    {
        if (string.IsNullOrWhiteSpace(modFilter)) return true;
        return MatchesFilter(ExtractModTags(rom), modFilter);
    }
}
