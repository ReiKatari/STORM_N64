using System;
using System.Collections.Generic;
using System.IO;

namespace StormN64.Core.Configuration;

public static class ArcadeTitleResolver
{
    private static readonly Dictionary<string, string> s_titles = new(StringComparer.OrdinalIgnoreCase)
    {
        ["11beat"] = "Eleven Beat",
        ["donchan"] = "Don-Chan Puzzle: Hanabi de Doon!",
        ["hipai"] = "Hi-Pai Paradise",
        ["hipai2"] = "Hi-Pai Paradise 2",
        ["kuru"] = "Kuru Kuru Fever",
        ["mayjin3"] = "Mayjinsen 3",
        ["mtetrisc"] = "Magical Tetris Challenge",
        ["srmvs"] = "Super Real Mahjong VS",
        ["starsldr"] = "Star Soldier: Vanishing Earth",
        ["twrshaft"] = "Tower & Shaft",
        ["vivdolls"] = "Vivid Dolls",
    };

    public static string? ResolveOrNull(string? fileNameOrStem)
    {
        if (string.IsNullOrWhiteSpace(fileNameOrStem)) return null;
        string stem = Path.GetFileNameWithoutExtension(fileNameOrStem).Trim();
        if (stem.Length == 0) return null;
        if (s_titles.TryGetValue(stem, out string? exact)) return exact;
        int cut = stem.IndexOfAny(['(', '[']);
        if (cut > 0)
        {
            string baseStem = stem[..cut].Trim();
            if (baseStem.Length > 0 && s_titles.TryGetValue(baseStem, out string? mapped)) return mapped;
        }
        return null;
    }
}
