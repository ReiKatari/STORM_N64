package com.stormn64.emulator.ui.library

import android.content.Context
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.RomFilter
import com.stormn64.emulator.model.RomModFilter
import com.stormn64.emulator.model.RomModTagExtractor
import com.stormn64.emulator.model.RomSortMode
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.sgw.SgwVersionMatcher
import ru.stormgames.n64.NativeCore
import java.text.Normalizer
import kotlin.math.absoluteValue

internal fun filterAndSortRoms(
    roms: List<RomEntry>,
    filter: RomFilter,
    modFilter: RomModFilter,
    sortMode: RomSortMode,
    sortAscending: Boolean,
    searchQuery: String,
    confirmedRaHashes: Set<String>,
    romsWithSaves: Set<String>,
    installedMetaByUri: Map<String, SgwInstalledMeta>,
    useHeaderTitle: Boolean,
): List<RomEntry> {
    val q = searchQuery.trim().lowercase()
    return roms
        .filter { rom ->
            val matchesFilter = when (filter) {
                RomFilter.ALL -> true
                RomFilter.FAVORITES -> rom.isFavorite
                RomFilter.RECENTLY_PLAYED -> rom.lastPlayedEpochMs > 0L
                RomFilter.UNPLAYED -> rom.lastPlayedEpochMs == 0L && rom.totalPlaySeconds == 0L
                RomFilter.HAS_SAVES -> rom.uriString in romsWithSaves
                RomFilter.RUS_TRANSLATIONS -> SgwVersionMatcher.hasTranslationMarker(rom.fileName) ||
                    installedMetaByUri[rom.uriString]?.isRussian == true
                RomFilter.RETRO_ACHIEVEMENTS -> rom.md5.lowercase() in confirmedRaHashes
                else -> filter.matchesPlatform(rom.platform)
            }
            val matchesMod = RomModTagExtractor.matchesModFilter(rom, modFilter)
            val matchesQuery = q.isEmpty() ||
                rom.displayTitle.lowercase().contains(q) ||
                rom.internalTitle.lowercase().contains(q) ||
                rom.gameCode.lowercase().contains(q)
            matchesFilter && matchesMod && matchesQuery
        }
        .let { list ->
            val sorted = when (sortMode) {
                RomSortMode.TITLE -> list.sortedBy { it.formattedTitle(useHeaderTitle).lowercase() }
                RomSortMode.RECENT -> list.sortedBy { it.lastPlayedEpochMs }
                RomSortMode.PLATFORM -> list.sortedWith(
                    compareBy({ it.platform }, { it.formattedTitle(useHeaderTitle).lowercase() }),
                )
                RomSortMode.PLAY_TIME -> list.sortedBy { it.totalPlaySeconds }
            }
            if (sortAscending) sorted else sorted.asReversed()
        }
}

internal fun indexRomSaves(
    context: Context,
    roms: List<RomEntry>,
    continuePlayingRoms: List<RomEntry>,
): Triple<Set<String>, Boolean, Long?> {
    val savedSet = roms.filter { rom ->
        RomRepository.getSramFile(context, rom).exists() ||
            (0..10).any { slot -> RomRepository.getStateFile(context, rom, slot).exists() }
    }.mapTo(HashSet()) { it.uriString }

    val topRom = continuePlayingRoms.firstOrNull()
    var hasQuickSave = false
    var quickTs: Long? = null
    if (topRom != null) {
        val activeSlot = N64Prefs.getActiveQuickSlot()
        val candidateFiles = listOf(
            RomRepository.getStateFile(context, topRom, 0),
            RomRepository.getStateFile(context, topRom, activeSlot),
        ).filter { it.isFile && it.length() > 0L }
        val newest = candidateFiles.maxByOrNull { it.lastModified() }
        if (newest != null) {
            hasQuickSave = true
            quickTs = newest.lastModified()
        } else {
            val sram = RomRepository.getSramFile(context, topRom)
            if (sram.isFile && sram.length() > 0L) {
                hasQuickSave = true
                quickTs = sram.lastModified()
            }
        }
    }
    return Triple(savedSet, hasQuickSave, quickTs)
}

internal fun normalizeIndexBucketChar(title: String): Char {
    val trimmed = title.trimStart()
    if (trimmed.isEmpty()) return '#'
    val firstChar = trimmed[0]
    if (firstChar in '0'..'9') return firstChar
    if (firstChar == 'Ё' || firstChar == 'ё') return 'Е'
    if (firstChar in 'А'..'Я' || firstChar in 'а'..'я') return firstChar.uppercaseChar()

    val decomposed = Normalizer.normalize(firstChar.toString(), Normalizer.Form.NFKD)
        .replace(Regex("""\p{M}+"""), "")
    val base = decomposed.firstOrNull()?.uppercaseChar() ?: return '#'
    return when {
        base in '0'..'9' -> base
        base in 'A'..'Z' -> base
        base == 'Ё' -> 'Е'
        base in 'А'..'Я' -> base
        base.isLetter() -> base
        else -> '#'
    }
}

internal fun bucketOrderKey(ch: Char): Int = when {
    ch == '#' -> 0
    ch in '0'..'9' -> 100 + (ch - '0')
    ch in 'A'..'Z' -> 200 + (ch - 'A')
    ch in 'А'..'Я' -> 300 + (ch - 'А')
    else -> 400 + ch.code
}

internal fun buildAlphabetIndex(titles: List<String>, ascending: Boolean = true): LinkedHashMap<Char, Int> {
    val firstIndexByChar = HashMap<Char, Int>()
    titles.forEachIndexed { idx, title ->
        val ch = normalizeIndexBucketChar(title)
        if (!firstIndexByChar.containsKey(ch)) {
            firstIndexByChar[ch] = idx
        }
    }
    val sortedKeys = firstIndexByChar.keys.sortedBy(::bucketOrderKey).let {
        if (ascending) it else it.reversed()
    }
    val ordered = LinkedHashMap<Char, Int>(sortedKeys.size)
    sortedKeys.forEach { ch -> ordered[ch] = firstIndexByChar.getValue(ch) }
    return ordered
}

internal fun letterForIndex(alphabetIndex: Map<Char, Int>, currentIndex: Int): Char? {
    if (alphabetIndex.isEmpty()) return null
    val firstLetter = alphabetIndex.keys.firstOrNull() ?: '#'
    val firstIndex = alphabetIndex.values.firstOrNull() ?: 0
    if (currentIndex <= firstIndex) return firstLetter

    var match: Char? = null
    var matchIndex = -1
    alphabetIndex.forEach { (letter, startIndex) ->
        if (startIndex <= currentIndex && startIndex > matchIndex) {
            match = letter
            matchIndex = startIndex
        }
    }
    return match ?: firstLetter
}

fun platformBadgeColors(platform: Int): Pair<Color, Color> = when (platform) {
    NativeCore.PLATFORM_N64DD -> Color(0xFFDC2626) to Color.White
    NativeCore.PLATFORM_IQUE -> Color(0xFF059669) to Color.White
    NativeCore.PLATFORM_ALECK64 -> Color(0xFFD97706) to Color.White
    else -> Color(0xFF4F46E5) to Color.White
}

fun fallbackGradient(title: String): Brush {
    val hash = title.hashCode()
    val h1 = (hash.absoluteValue % 360).toFloat()
    val h2 = ((hash / 360).absoluteValue % 360).toFloat()
    return Brush.linearGradient(listOf(Color.hsl(h1, 0.68f, 0.47f), Color.hsl(h2, 0.60f, 0.26f)))
}

fun formatPlayTime(
    seconds: Long,
    hoursUnit: String = "h",
    minutesUnit: String = "m",
): String {
    if (seconds < 60L) return ""
    val mins = seconds / 60L
    val hours = mins / 60L
    val remMins = mins % 60L
    return if (hours > 0L) "${hours}${hoursUnit} ${remMins}${minutesUnit}" else "${remMins}${minutesUnit}"
}

fun resolveRomVersionLabel(rom: RomEntry, installedMeta: SgwInstalledMeta?): String {
    val fromFileName = SgwVersionMatcher.extractBaseGameVersion(rom.fileName)
    if (fromFileName != null) return fromFileName

    val metaBase = installedMeta?.version
        ?.let(SgwVersionMatcher::normalizeBaseGameVersion)
        ?.takeIf { it.isNotBlank() }
    val metaTrans = installedMeta?.translationVersion
        ?.let(SgwVersionMatcher::stripVersionPrefix)
        ?.takeIf { it.isNotBlank() }

    if (metaBase != null &&
        !(installedMeta.isTranslated &&
            metaTrans != null &&
            installedMeta.version.trim().equals(metaTrans, ignoreCase = true) &&
            !metaBase.equals("1.0", ignoreCase = true))
    ) {
        return metaBase
    }
    return "1.0"
}
