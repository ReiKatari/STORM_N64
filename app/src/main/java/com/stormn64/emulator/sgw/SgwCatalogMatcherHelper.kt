package com.stormn64.emulator.sgw

import com.stormn64.emulator.model.RomEntry
import java.util.Locale

internal object SgwCatalogMatcherHelper {
    private val PAREN_OR_BRACKET_CAPTURE = Regex("""\(([^)]+)\)|\[([^\]]+)\]""")
    private val PRODUCT_CODE_REGION_REGEX = Regex(
        """(?:^|[^A-Za-z0-9])(?:NUS|NDD|NUD|NDJ|NK4|NA4)-[A-Za-z0-9]{2,5}(?:-(USA|EUR|JPN|AUS|WLD|CHN))?\b""",
        RegexOption.IGNORE_CASE,
    )
    private val SUFFIX_REGION_IN_CODE_REGEX = Regex(
        """-(USA|EUR|JPN|AUS|WLD|CHN)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val REGION_SPLIT_REGEX = Regex("""[,/|+;]+""")
    private val FOUR_CHAR_GAME_CODE_REGEX = Regex("""(?:^|-)\s*([A-Z0-9]{4})\s*(?:-|$)""")

    fun normalizeRegionTag(raw: String): String? {
        val u = raw.trim().uppercase(Locale.ROOT)
        if (u.isBlank()) return null
        return when {
            u == "US" || u == "USA" || u == "U" || "USA" in u -> "US"
            u == "EU" || u == "EUR" || u == "EUROPE" || u == "E" || "EUROPE" in u -> "EU"
            u == "JP" || u == "JPN" || u == "JAPAN" || u == "J" || "JAPAN" in u -> "JP"
            u == "WW" || u == "WORLD" || u == "W" || u == "WLD" || "WORLD" in u -> "WW"
            u == "BR" || u == "BRA" || u == "BRAZIL" || "BRAZIL" in u -> "BR"
            u == "KR" || u == "KOR" || u == "KOREA" || "KOREA" in u -> "KR"
            u == "AU" || u == "AUS" || u == "AUSTRALIA" || "AUSTRALIA" in u -> "AU"
            u == "RU" || u == "RUS" || u == "RUSSIA" || "RUSSIA" in u -> "RU"
            u == "CN" || u == "CHN" || u == "CHINA" || "CHINA" in u -> "CN"
            else -> null
        }
    }

    fun extractRegionsFromRom(gameCode: String?, fileName: String?, displayName: String?): List<String> {
        val out = LinkedHashSet<String>()
        for (source in listOfNotNull(fileName, displayName)) {
            if (source.isBlank()) continue
            for (match in PAREN_OR_BRACKET_CAPTURE.findAll(source)) {
                val inner = match.groupValues[1].ifBlank { match.groupValues[2] }
                for (token in inner.split(REGION_SPLIT_REGEX)) {
                    val trimmedToken = token.trim()
                    if (trimmedToken.isBlank()) continue
                    mapExplicitRegionToken(trimmedToken)?.let(out::add)
                    for (codeMatch in PRODUCT_CODE_REGION_REGEX.findAll(trimmedToken)) {
                        val grp = codeMatch.groupValues.getOrNull(1).orEmpty()
                        if (grp.isNotBlank()) mapExplicitRegionToken(grp)?.let(out::add)
                    }
                    for (suffixMatch in SUFFIX_REGION_IN_CODE_REGEX.findAll(trimmedToken)) {
                        mapExplicitRegionToken(suffixMatch.groupValues[1])?.let(out::add)
                    }
                }
            }
        }
        if (out.isEmpty()) {
            val cleanCode = gameCode?.trim()?.uppercase(Locale.ROOT).orEmpty()
            val code4 = FOUR_CHAR_GAME_CODE_REGEX.find(cleanCode)?.groupValues?.getOrNull(1)
                ?: cleanCode.takeIf { it.length == 4 }
            if (code4 != null && code4.length == 4) {
                val codeRegion = when (code4[3]) {
                    'E' -> "US"
                    'P', 'D', 'F', 'I', 'S', 'U', 'X', 'Y', 'H', 'V' -> "EU"
                    'J' -> "JP"
                    'W' -> "WW"
                    else -> null
                }
                if (codeRegion != null) out.add(codeRegion)
            }
        }
        return out.toList()
    }

        fun gatherCandidates(
        rom: RomEntry,
        platform: SgwPlatform,
        key: String,
        localCode: String,
        localMeta: SgwInstalledMeta?,
        localRegions: List<String>,
        byId: Map<Pair<SgwPlatform, Int>, List<SgwGameEntry>>,
        byTitle: Map<Pair<SgwPlatform, String>, List<SgwGameEntry>>,
        byCode: Map<Pair<SgwPlatform, String>, List<SgwGameEntry>>,
        byHash: Map<Pair<SgwPlatform, String>, List<SgwGameEntry>>,
    ): List<SgwGameEntry> {
        val raw = LinkedHashMap<String, SgwGameEntry>()
        if (localMeta != null && localMeta.gameId > 0) {
            byId[platform to localMeta.gameId].orEmpty().forEach { raw[it.entryKey] = it }
        }
        val exactTitleHits = if (key.length >= 2) byTitle[platform to key].orEmpty() else emptyList()
        exactTitleHits.forEach { raw[it.entryKey] = it }
        if (exactTitleHits.isEmpty() && localCode.length == 4) {
            val variantKeys = linkedSetOf(
                SgwVersionMatcher.normalizeTitle(rom.cleanTitleBeforeYear),
                key.replace(Regex("""\s+(?:19|20)\d{2}$"""), "").trim(),
                SgwVersionMatcher.normalizeTitle(rom.displayTitle.substringBefore(" - ")),
                SgwVersionMatcher.normalizeTitle(rom.displayTitle.substringBefore(": ")),
            )
            for (variant in variantKeys) {
                if (variant.length >= 2 && variant != key) {
                    byTitle[platform to variant].orEmpty().forEach { entry ->
                        if (entry.codeName.isNullOrBlank() || entry.codeName.contains(localCode, ignoreCase = true)) {
                            raw[entry.entryKey] = entry
                        }
                    }
                }
            }
        }
        if (localCode.length == 4) {
            byCode[platform to localCode].orEmpty().forEach { raw[it.entryKey] = it }
        }
        val localCrc = romCrcHex(rom)
        if (localCrc.isNotBlank()) {
            byHash[platform to localCrc].orEmpty().forEach { raw[it.entryKey] = it }
        }
        val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
        if (localMd5.isNotBlank()) {
            byHash[platform to localMd5].orEmpty().forEach { raw[it.entryKey] = it }
        }

        return raw.values.filter { entry ->
            val idMatch = localMeta != null && localMeta.gameId > 0 && localMeta.gameId == entry.id
            if (idMatch) true else regionsCompatibleForExactMatch(localRegions, normalizeRegions(entry.regions))
        }
    }

        fun pickBestMatchingEntry(
        candidates: List<SgwGameEntry>,
        rom: RomEntry,
        localMeta: SgwInstalledMeta?,
        localRegions: List<String>,
    ): SgwGameEntry? {
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates[0]
        val localCode = rom.gameCode.trim().uppercase(Locale.ROOT)

        return candidates.maxWithOrNull { a, b ->
            val aIdMatch = if (localMeta != null && localMeta.gameId > 0 && localMeta.gameId == a.id) 1 else 0
            val bIdMatch = if (localMeta != null && localMeta.gameId > 0 && localMeta.gameId == b.id) 1 else 0
            if (aIdMatch != bIdMatch) return@maxWithOrNull aIdMatch.compareTo(bIdMatch)

            val aHashMatch = if (matchesExactFileHash(rom, a)) 1 else 0
            val bHashMatch = if (matchesExactFileHash(rom, b)) 1 else 0
            if (aHashMatch != bHashMatch) return@maxWithOrNull aHashMatch.compareTo(bHashMatch)

            val aCodeMatch = if (localCode.length == 4 && a.codeName?.contains(localCode, ignoreCase = true) == true) 1 else 0
            val bCodeMatch = if (localCode.length == 4 && b.codeName?.contains(localCode, ignoreCase = true) == true) 1 else 0
            if (aCodeMatch != bCodeMatch) return@maxWithOrNull aCodeMatch.compareTo(bCodeMatch)

            val aRegScore = regionMatchScore(localRegions, normalizeRegions(a.regions))
            val bRegScore = regionMatchScore(localRegions, normalizeRegions(b.regions))
            if (aRegScore != bRegScore) return@maxWithOrNull aRegScore.compareTo(bRegScore)

            val aStorm = if (a.isStormTeam) 1 else 0
            val bStorm = if (b.isStormTeam) 1 else 0
            if (aStorm != bStorm) return@maxWithOrNull aStorm.compareTo(bStorm)

            SgwVersionMatcher.compareVersions(SgwVersionMatcher.effectiveVersion(a), SgwVersionMatcher.effectiveVersion(b))
        }
    }

    private fun regionMatchScore(localRegions: List<String>, entryRegions: List<String>): Int {
        if (localRegions.isNotEmpty() && entryRegions.isNotEmpty()) {
            return if (localRegions.any { it in entryRegions }) 2 else 0
        }
        return if (entryRegions.isEmpty()) 1 else 0
    }

        fun isAlreadyUpToDate(
        rom: RomEntry,
        localMeta: SgwInstalledMeta?,
        localVer: String?,
        localTranslated: Boolean,
        match: SgwGameEntry,
    ): Boolean {
        val matchTranslated = SgwVersionMatcher.isTranslatedCatalogEntry(match)
        val targetVer = SgwVersionMatcher.effectiveVersion(match)
        if (localMeta != null && localMeta.gameId == match.id && localMeta.isTranslated == matchTranslated &&
            (!matchTranslated || localMeta.releaseId <= 0 || match.translationReleaseId == null || match.translationReleaseId <= 0 || localMeta.releaseId == match.translationReleaseId)
        ) {
            val metaEffectiveVer = if (matchTranslated) {
                metaEffectiveVersion(localMeta)
            } else {
                SgwVersionMatcher.normalizeBaseGameVersion(localMeta.version)
            }
            if (!SgwVersionMatcher.isRemoteNewer(metaEffectiveVer, targetVer)) return true
        }
        if (localVer.isNullOrBlank() && (targetVer.isBlank() || SgwVersionMatcher.compareVersions("1.0", targetVer) == 0)) return true
        if (rom.romSize > 0L && match.fileSizeBytes > 0L && rom.romSize == match.fileSizeBytes &&
            SgwVersionMatcher.compareVersions(localVer ?: "1.0", targetVer.ifBlank { "1.0" }) == 0 &&
            localTranslated == matchTranslated
        ) {
            return true
        }
        if (localTranslated == matchTranslated && matchesExactFileHash(rom, match)) return true
        return false
    }

        fun matchesExactFileHash(rom: RomEntry, remote: SgwGameEntry): Boolean {
        val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
        val remoteMd5 = remote.md5?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (localMd5.isNotBlank() && remoteMd5.isNotBlank() && localMd5 == remoteMd5) return true
        val remoteCrc = remote.crc?.trim()?.lowercase(Locale.ROOT)?.padStart(8, '0').orEmpty()
        val localCrc = romCrcHex(rom)
        return localCrc.isNotBlank() && remoteCrc.isNotBlank() && remoteCrc != "00000000" && localCrc == remoteCrc
    }

        fun matchesIdentity(rom: RomEntry, entry: SgwGameEntry): Boolean {
        val localNorm = SgwVersionMatcher.normalizeTitle(rom.fileName)
            .ifBlank { SgwVersionMatcher.normalizeTitle(rom.displayTitle) }
            .ifBlank { SgwVersionMatcher.normalizeTitle(rom.internalTitle) }
        if (localNorm.isNotBlank() && localNorm == entry.normalizedTitle) return true
        val localCode = rom.gameCode.trim().uppercase(Locale.ROOT)
        if (localCode.length == 4 && entry.codeName?.contains(localCode, ignoreCase = true) == true) return true
        val localCrc = romCrcHex(rom)
        val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
        val serial = entry.serialId?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (serial.isNotBlank()) {
            if (localCrc.isNotBlank() && serial.padStart(8, '0') == localCrc) return true
            if (localMd5.isNotBlank() && serial == localMd5) return true
        }
        return matchesExactFileHash(rom, entry)
    }

        fun regionsCompatibleForExactMatch(localRegions: List<String>, entryRegions: List<String>): Boolean {
        if (entryRegions == listOf("WW") && localRegions.any { it != "WW" }) return false
        if (localRegions.isNotEmpty() && entryRegions.isNotEmpty()) return localRegions.any { it in entryRegions }
        return true
    }


        fun metaEffectiveVersion(meta: SgwInstalledMeta): String =
        SgwVersionMatcher.stripVersionPrefix(meta.translationVersion).ifBlank { SgwVersionMatcher.stripVersionPrefix(meta.version) }

        fun localVersionForRom(rom: RomEntry, meta: SgwInstalledMeta?): String? {
        val translated = SgwVersionMatcher.isRomTranslated(rom, meta)
        if (translated) {
            val fromMeta = meta?.let(::metaEffectiveVersion)?.takeIf { it.isNotBlank() }
            if (fromMeta != null) return fromMeta
            return SgwVersionMatcher.extractVersion(rom.fileName)
                ?: SgwVersionMatcher.extractVersion(rom.internalTitle)
                ?: SgwVersionMatcher.extractBaseGameVersion(rom.fileName)
                ?: SgwVersionMatcher.extractBaseGameVersion(rom.internalTitle)
        }
        val fromMeta = meta?.version?.let(SgwVersionMatcher::normalizeBaseGameVersion)?.takeIf { it.isNotBlank() }
        if (fromMeta != null) return fromMeta
        return SgwVersionMatcher.extractBaseGameVersion(rom.fileName) ?: SgwVersionMatcher.extractBaseGameVersion(rom.internalTitle)
    }

        fun resolveLocalRegions(rom: RomEntry, meta: SgwInstalledMeta?): List<String> {
        val extracted = extractRegionsFromRom(rom.gameCode, rom.fileName, rom.displayTitle)
        if (extracted.isNotEmpty()) return normalizeRegions(extracted)
        return normalizeRegions(meta?.regions.orEmpty())
    }

        fun buildMetaByFileName(installedMetaByUri: Map<String, SgwInstalledMeta>): Map<String, SgwInstalledMeta> {
        val map = HashMap<String, SgwInstalledMeta>()
        for (meta in installedMetaByUri.values) {
            val name = meta.fileName.trim().lowercase(Locale.ROOT)
            if (name.isNotBlank()) map[name] = meta
        }
        return map
    }

        fun indexByCode(entries: List<SgwGameEntry>): Map<Pair<SgwPlatform, String>, List<SgwGameEntry>> {
        val map = HashMap<Pair<SgwPlatform, String>, MutableList<SgwGameEntry>>()
        for (entry in entries) {
            val codeName = entry.codeName?.uppercase(Locale.ROOT).orEmpty()
            if (codeName.isBlank()) continue
            val m = FOUR_CHAR_GAME_CODE_REGEX.find(codeName)
            val code4 = m?.groupValues?.getOrNull(1) ?: codeName.takeIf { it.length == 4 }
            if (!code4.isNullOrBlank()) {
                map.getOrPut(entry.platform to code4) { ArrayList() }.add(entry)
            }
        }
        return map
    }

        fun indexByHash(entries: List<SgwGameEntry>): Map<Pair<SgwPlatform, String>, List<SgwGameEntry>> {
        val map = HashMap<Pair<SgwPlatform, String>, MutableList<SgwGameEntry>>()
        for (entry in entries) {
            val serial = entry.serialId?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (serial.isNotBlank()) {
                val normSerial = if (serial.length <= 8) serial.padStart(8, '0') else serial
                map.getOrPut(entry.platform to normSerial) { ArrayList() }.add(entry)
            }
            val crc = entry.crc?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (crc.isNotBlank() && crc != "00000000") {
                map.getOrPut(entry.platform to crc.padStart(8, '0')) { ArrayList() }.add(entry)
            }
            val md5 = entry.md5?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (md5.isNotBlank()) {
                map.getOrPut(entry.platform to md5) { ArrayList() }.add(entry)
            }
        }
        return map
    }

        fun romCrcHex(rom: RomEntry): String {
        if (rom.crc32 == 0L) return ""
        return rom.crc32.toString(16).lowercase(Locale.ROOT).padStart(8, '0')
    }

        fun normalizeRegions(regions: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (item in regions) {
            for (part in item.split(REGION_SPLIT_REGEX)) {
                mapExplicitRegionToken(part)?.let(out::add)
            }
        }
        return out.toList()
    }

    private fun mapExplicitRegionToken(raw: String): String? {
        return when (raw.trim().uppercase(Locale.ROOT)) {
            "US", "USA", "U" -> "US"
            "EU", "EUR", "EUROPE", "E" -> "EU"
            "JP", "JPN", "JAPAN", "J" -> "JP"
            "WW", "WORLD", "W", "WLD" -> "WW"
            "BR", "BRA", "BRAZIL" -> "BR"
            "KR", "KOR", "KOREA" -> "KR"
            "AU", "AUS", "AUSTRALIA" -> "AU"
            "RU", "RUS", "RUSSIA" -> "RU"
            "CN", "CHN", "CHINA" -> "CN"
            else -> null
        }
    }
}
