package com.stormn64.emulator.sgw

import com.stormn64.emulator.model.RomEntry
import java.util.Locale

object SgwVersionMatcher {
    private val PAREN_OR_BRACKET = Regex("""\([^)]*\)|\[[^\]]*]""")
    private val PAREN_OR_BRACKET_CAPTURE = Regex("""\(([^)]+)\)|\[([^\]]+)\]""")
    private val EM_EN_DASH_REGEX = Regex("""[\u2012\u2013\u2014\u2015]""")
    private val APOSTROPHE_REGEX = Regex("""['\u2018\u2019`]""")
    private val LEADING_V_PREFIX_REGEX = Regex("""^[vV]+(?:\s+|\.(?=\d)|(?=\d))""")
    private val DATE_DD_MM_YYYY_REGEX = Regex("""\b\d{1,2}\.\d{1,2}\.\d{4}\b""")
    private val DATE_YYYY_MM_DD_REGEX = Regex("""\b\d{4}\.\d{2}\.\d{2}\b""")
    private val YEAR_4_DIGITS_REGEX = Regex("""^(?:19|20)\d{2}$""")
    private val EXPLICIT_VERSION_REGEX = Regex("""(?i)(?:^|[\s._\-\[\(])(?:v|ver\.?|rev\.?|build)[\s._-]*\d+(?:\.\d+)*""")
    private val EXTRACT_TRANS_VERSION_REGEX = Regex(
        """(?i)(?:^|[\s._\-\(\[])(?:rus|ru|russian|перевод|русификатор|storm[\s._-]*team)[^)\]]{0,24}?(?:v|ver\.?|rev\.?)?[\s._-]*(\d+\.\d+(?:\.\d+)?)(?=$|[\s._\-\]\)\+,a-zA-Z])"""
    )
    private val EXTRACT_BRACKETED_VERSION_REGEX = Regex(
        """(?i)[\(\[]\s*(?:v|ver\.?)?\s*(\d+\.\d+(?:\.\d+)?)\s*[\)\]]"""
    )
    private val EXTRACT_EXPLICIT_VERSION_REGEX = Regex(
        """(?i)(?:^|[\s._\-\(\[])(?:v|ver\.?|rev\.?|build)[\s._-]*(\d+(?:\.\d+)*)(?=$|[\s._\-\]\)\+,a-zA-Z])"""
    )
    private val EXTRACT_DOTTED_VERSION_REGEX = Regex(
        """(?:^|[\s._\-\(\[])(\d+\.\d+(?:\.\d+)*)(?=$|[\s._\-\]\)\+,])"""
    )
    private val TRANSLATION_TAG_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[\(\{+,/])(?:rus|ru|russian|rusub|перевод|русификатор|storm[\s._-]*team)(?:$|[\s._\-\]\)\}+,/])"""
    )
    private val MOD_RUS_TAG_REGEX = Regex(
        """(?i)[\[\(]\s*MOD\s*-\s*(?:M\.\s*)?RUS\b"""
    )
    private val STORM_TEAM_TAG_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[\(\{+,/])storm[\s._-]*team(?:$|[\s._\-\]\)\}+,/])"""
    )
    private val PRODUCT_CODE_REGION_REGEX = Regex(
        """(?:^|[^A-Za-z0-9])(?:DMG|CGB|AGB|SGB|NTR|TWL|USG)-[A-Za-z0-9]{3,5}-(USA|EUR|JPN|AUS|WLD)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val SUFFIX_REGION_IN_CODE_REGEX = Regex(
        """-(USA|EUR|JPN|AUS|WLD)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val REGION_SPLIT_REGEX = Regex("""[,/|+;]+""")
    private val CYRILLIC_REGEX = Regex("""[\u0400-\u04FF]""")
    private val FOUR_CHAR_GAME_CODE_REGEX = Regex("""(?:^|-)\s*([A-Z0-9]{4})\s*(?:-|$)""")

    private val KNOWN_THIRD_PARTY_TEAMS: List<Pair<Regex, String>> = listOf(
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])shedevr(?:$|[\s._\-\]\)\}+,/])""") to "Shedevr",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])chief[\s._-]*net(?:$|[\s._\-\]\)\}+,/])""") to "Chief-NET",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])magic[\s._-]*team(?:$|[\s._\-\]\)\}+,/])""") to "Magic Team",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])kudos(?:$|[\s._\-\]\)\}+,/])""") to "Kudos",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])vector(?:$|[\s._\-\]\)\}+,/])""") to "Vector",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])paradox(?:$|[\s._\-\]\)\}+,/])""") to "Paradox",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])rgr(?:$|[\s._\-\]\)\}+,/])""") to "RGR",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])lupus(?:$|[\s._\-\]\)\}+,/])""") to "Lupus",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])griever(?:$|[\s._\-\]\)\}+,/])""") to "Griever",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])golden[\s._-]*leon(?:$|[\s._\-\]\)\}+,/])""") to "Golden Leon",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])new[\s._-]*game(?:$|[\s._\-\]\)\}+,/])""") to "NewGame",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])russian[\s._-]*studio(?:$|[\s._\-\]\)\}+,/])""") to "Russian Studio",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])pilgrim(?:$|[\s._\-\]\)\}+,/])""") to "Pilgrim",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])siberian(?:$|[\s._\-\]\)\}+,/])""") to "Siberian",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])guyver(?:$|[\s._\-\]\)\}+,/])""") to "Guyver",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])gbatemp(?:$|[\s._\-\]\)\}+,/])""") to "GBAtemp",
        Regex("""(?i)(?:^|[\s._\-\[\(\{+,/])exclusive(?:$|[\s._\-\]\)\}+,/])""") to "Exclusive",
    )

    fun stripVersionPrefix(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val noDash = EM_EN_DASH_REGEX.replace(raw, "-")
        return noDash.trim().replaceFirst(LEADING_V_PREFIX_REGEX, "").trim()
    }

    fun normalizeTitle(rawTitle: String): String {
        val withoutExt = rawTitle.replace(Regex("""(?i)\.(z64|n64|v64|ndd|wad|z64|n64|v64|ndd|wad|z64|n64|v64|ndd|wad|z64|n64|v64|ndd|wad|z64|n64|v64|ndd|wad|zip|7z|rar)$"""), "")
        val strippedMeta = PAREN_OR_BRACKET.replace(withoutExt, " ")
        val withoutVer = EXPLICIT_VERSION_REGEX.replace(strippedMeta, " ")
        val withoutApostrophes = APOSTROPHE_REGEX.replace(withoutVer, "")
        val normalizedAmp = withoutApostrophes.replace("&", " and ")
        return normalizedAmp
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
            .trim()
    }

    fun extractVersion(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val sanitized = EM_EN_DASH_REGEX.replace(raw, "-")
            .let { DATE_DD_MM_YYYY_REGEX.replace(it, " ") }
            .let { DATE_YYYY_MM_DD_REGEX.replace(it, " ") }

        // 1) Explicit translation version tag
        for (match in EXTRACT_TRANS_VERSION_REGEX.findAll(sanitized)) {
            val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (candidate.isNotBlank() && !YEAR_4_DIGITS_REGEX.matches(candidate)) {
                return candidate
            }
        }
        // 2) Standalone parenthesized/bracketed version (last match wins, e.g. "(1.0 - AGB-...) (1.4)")
        EXTRACT_BRACKETED_VERSION_REGEX.findAll(sanitized)
            .mapNotNull { it.groupValues.getOrNull(1)?.trim()?.takeIf { v -> v.isNotBlank() && !YEAR_4_DIGITS_REGEX.matches(v) } }
            .lastOrNull()
            ?.let { return it }

        // 3) Explicit v/ver/rev tags
        for (match in EXTRACT_EXPLICIT_VERSION_REGEX.findAll(sanitized)) {
            val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (candidate.isNotBlank() && !YEAR_4_DIGITS_REGEX.matches(candidate)) {
                return candidate
            }
        }
        // 4) Fallback dotted version
        for (match in EXTRACT_DOTTED_VERSION_REGEX.findAll(sanitized)) {
            val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (candidate.isNotBlank()) {
                return candidate
            }
        }
        return null
    }

    fun hasTranslationMarker(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return MOD_RUS_TAG_REGEX.containsMatchIn(raw) ||
            TRANSLATION_TAG_REGEX.containsMatchIn(raw) ||
            CYRILLIC_REGEX.containsMatchIn(raw)
    }

    fun isTranslatedCatalogEntry(entry: SgwGameEntry): Boolean {
        return entry.hasTranslation ||
            entry.sourceKind == SgwSourceKind.TRANSLATION ||
            !entry.translationVersion.isNullOrBlank() ||
            !entry.translatorTeam.isNullOrBlank()
    }

    fun baseGameVersion(entry: SgwGameEntry): String {
        return stripVersionPrefix(entry.gameVersion)
            .ifBlank { stripVersionPrefix(entry.version) }
    }

    fun effectiveVersion(entry: SgwGameEntry): String {
        return if (isTranslatedCatalogEntry(entry)) {
            stripVersionPrefix(entry.translationVersion)
                .ifBlank { stripVersionPrefix(entry.version) }
        } else {
            baseGameVersion(entry)
        }
    }

    internal fun normalizeRegionTag(raw: String): String? {
        val u = raw.trim().uppercase(Locale.ROOT)
        if (u.isBlank()) return null
        return when {
            u == "US" || u == "USA" || u == "U" || "USA" in u -> "US"
            u == "EU" || u == "EUR" || u == "EUROPE" || u == "E" || "EUROPE" in u -> "EU"
            u == "JP" || u == "JPN" || u == "JAPAN" || u == "J" || "JAPAN" in u -> "JP"
            u == "WW" || u == "WORLD" || u == "W" || u == "WLD" || "WORLD" in u -> "WW"
            u == "AU" || u == "AUS" || u == "AUSTRALIA" || "AUSTRALIA" in u -> "AU"
            u == "RU" || u == "RUS" || u == "RUSSIA" || "RUSSIA" in u -> "RU"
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
                        mapExplicitRegionToken(codeMatch.groupValues[1])?.let(out::add)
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
                if (codeRegion != null) {
                    out.add(codeRegion)
                }
            }
        }
        return out.toList()
    }

    fun compareVersions(a: String?, b: String?): Int {
        val aParts = parseVersionParts(a)
        val bParts = parseVersionParts(b)
        if (aParts.isEmpty() && bParts.isEmpty()) return 0
        if (aParts.isEmpty()) return -1
        if (bParts.isEmpty()) return 1

        val len = maxOf(aParts.size, bParts.size)
        for (i in 0 until len) {
            val av = aParts.getOrElse(i) { 0 }
            val bv = bParts.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun isRemoteNewer(localVer: String?, remoteVer: String?): Boolean {
        if (parseVersionParts(remoteVer).isEmpty()) return false
        if (localVer.isNullOrBlank()) {
            return compareVersions("1.0", remoteVer) < 0
        }
        return compareVersions(localVer, remoteVer) < 0
    }

    private fun parseVersionParts(ver: String?): List<Int> {
        if (ver.isNullOrBlank()) return emptyList()
        val clean = stripVersionPrefix(ver)
        return Regex("""\d+""").findAll(clean).mapNotNull { it.value.toIntOrNull() }.toList()
    }

    fun findMatchingUpdate(entry: SgwGameEntry, updates: List<SgwUpdateCandidate>): SgwUpdateCandidate? {
        val entryTranslated = isTranslatedCatalogEntry(entry)
        return updates.firstOrNull { candidate ->
            val remote = candidate.remoteEntry
            if (remote.platform != entry.platform || remote.id != entry.id) {
                return@firstOrNull false
            }
            if (isTranslatedCatalogEntry(remote) != entryTranslated) {
                return@firstOrNull false
            }
            if (entryTranslated &&
                entry.translationReleaseId != null &&
                remote.translationReleaseId != null &&
                remote.translationReleaseId != entry.translationReleaseId
            ) {
                return@firstOrNull false
            }
            true
        }
    }

    fun findInstalledRomForEntry(
        entry: SgwGameEntry,
        localRoms: List<RomEntry>,
        installedMetaByUri: Map<String, SgwInstalledMeta>,
    ): RomEntry? {
        if (localRoms.isEmpty()) return null

        val isTranslatedEntry = isTranslatedCatalogEntry(entry)
        val entryTargetVer = effectiveVersion(entry)
        val entryRegions = normalizeRegions(entry.regions)
        val metaByFileName = buildMetaByFileName(installedMetaByUri)
        val remoteMd5 = entry.md5?.trim()?.lowercase(Locale.ROOT).orEmpty()

        for (rom in localRoms) {
            val romPlatform = SgwPlatform.fromNativePlatform(rom.platform)
            if (romPlatform != entry.platform) continue

            // Exact MD5 match proves identical ROM payload
            val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
            if (localMd5.isNotBlank() && remoteMd5.isNotBlank() && localMd5 == remoteMd5) {
                return rom
            }

            val exactMeta = installedMetaByUri[rom.uriString]
            val meta = (exactMeta ?: metaByFileName[rom.fileName.lowercase(Locale.ROOT)])
                ?.takeIf { it.platform == null || it.platform == entry.platform }

            // Check A: recorded SgwInstalledMeta
            if (meta != null && meta.gameId > 0) {
                if (meta.gameId == entry.id && meta.isTranslated == isTranslatedEntry) {
                    val sameRelease = !isTranslatedEntry ||
                        meta.releaseId <= 0 ||
                        entry.translationReleaseId == null ||
                        entry.translationReleaseId <= 0 ||
                        meta.releaseId == entry.translationReleaseId
                    if (sameRelease) {
                        val metaEffectiveVer = if (isTranslatedEntry) {
                            metaEffectiveVersion(meta)
                        } else {
                            stripVersionPrefix(meta.version)
                        }
                        if (!isRemoteNewer(metaEffectiveVer, entryTargetVer)) {
                            return rom
                        }
                    }
                }
                if (exactMeta != null && exactMeta.gameId > 0 && exactMeta.gameId != entry.id) {
                    continue
                }
            }

            // Check B: pre-existing local ROM without matching SGW meta
            val localTranslated = isRomTranslated(rom, meta)
            if (localTranslated != isTranslatedEntry) continue
            if (localTranslated && !translatorsCompatible(rom, meta, entry)) continue

            // Exact downloadable file hash match (md5 or crc, never serialId)
            if (matchesExactFileHash(rom, entry)) {
                return rom
            }

            // Otherwise require strict identity + compatible region + exact version match
            if (!matchesIdentity(rom, entry)) continue

            val localRegions = resolveLocalRegions(rom, meta)
            if (!regionsCompatibleForExactMatch(localRegions, entryRegions)) continue

            val localVer = localVersionForRom(rom, meta)
            if (isRemoteNewer(localVer, entryTargetVer)) continue
            if (compareVersions(localVer ?: "1.0", entryTargetVer.ifBlank { "1.0" }) != 0) continue

            return rom
        }
        return null
    }

    fun findExistingRomForReplacement(
        entry: SgwGameEntry,
        localRoms: List<RomEntry>,
        installedMetaByUri: Map<String, SgwInstalledMeta>,
        updates: List<SgwUpdateCandidate> = emptyList(),
    ): RomEntry? {
        findMatchingUpdate(entry, updates)?.localRom?.let { return it }
        findInstalledRomForEntry(entry, localRoms, installedMetaByUri)?.let { return it }
        if (localRoms.isEmpty()) return null

        val isTranslatedEntry = isTranslatedCatalogEntry(entry)
        val entryRegions = normalizeRegions(entry.regions)
        val targetFileName = entry.fileName?.trim().orEmpty()
        val metaByFileName = buildMetaByFileName(installedMetaByUri)

        if (targetFileName.isNotBlank()) {
            for (rom in localRoms) {
                if (SgwPlatform.fromNativePlatform(rom.platform) != entry.platform) continue
                if (rom.fileName.equals(targetFileName, ignoreCase = true)) {
                    return rom
                }
            }
        }

        for (rom in localRoms) {
            if (SgwPlatform.fromNativePlatform(rom.platform) != entry.platform) continue
            val exactMeta = installedMetaByUri[rom.uriString]
            val meta = (exactMeta ?: metaByFileName[rom.fileName.lowercase(Locale.ROOT)])
                ?.takeIf { it.platform == null || it.platform == entry.platform }
            val sameGameId = meta != null && meta.gameId > 0 && meta.gameId == entry.id
            if (!sameGameId && !matchesIdentity(rom, entry)) continue

            val localRegions = resolveLocalRegions(rom, meta)
            if (!regionsCompatibleForExactMatch(localRegions, entryRegions)) continue

            val localTranslated = isRomTranslated(rom, meta)
            if (localTranslated != isTranslatedEntry) continue
            if (localTranslated && !translatorsCompatible(rom, meta, entry)) continue
            return rom
        }
        return null
    }

    fun evaluateEntryStatus(
        entry: SgwGameEntry,
        localRoms: List<RomEntry>,
        installedMetaByUri: Map<String, SgwInstalledMeta>,
        updates: List<SgwUpdateCandidate>,
    ): SgwEntryStatus {
        if (findMatchingUpdate(entry, updates) != null) {
            return SgwEntryStatus.UPDATE_AVAILABLE
        }
        if (findInstalledRomForEntry(entry, localRoms, installedMetaByUri) != null) {
            return SgwEntryStatus.INSTALLED
        }
        return SgwEntryStatus.NOT_INSTALLED
    }

    private data class RemoteTargetKey(
        val platform: SgwPlatform,
        val targetIdKey: String,
        val isTranslated: Boolean,
        val translationReleaseId: Int,
    )

    private data class UpdateObservation(
        val rom: RomEntry,
        val localMeta: SgwInstalledMeta?,
        val localVer: String?,
        val remoteEntry: SgwGameEntry,
        val isAlreadyUpToDate: Boolean,
        val candidate: SgwUpdateCandidate?,
    )

    private fun remoteTargetKey(entry: SgwGameEntry): RemoteTargetKey {
        val translated = isTranslatedCatalogEntry(entry)
        val targetIdKey = if (entry.id > 0) {
            "id:${entry.id}"
        } else {
            "title:${entry.normalizedTitle.ifBlank { normalizeTitle(entry.title) }}"
        }
        return RemoteTargetKey(
            platform = entry.platform,
            targetIdKey = targetIdKey,
            isTranslated = translated,
            translationReleaseId = if (translated) (entry.translationReleaseId ?: 0) else 0,
        )
    }

    fun findUpdates(
        localRoms: List<RomEntry>,
        mainEntries: List<SgwGameEntry>,
        translationEntries: List<SgwGameEntry>,
        installedMetaByUri: Map<String, SgwInstalledMeta> = emptyMap(),
    ): List<SgwUpdateCandidate> {
        if (localRoms.isEmpty()) return emptyList()

        val allTransPool = (translationEntries + mainEntries.filter(::isTranslatedCatalogEntry))
            .distinctBy { it.entryKey }

        val mainByPlatformId = mainEntries.groupBy { it.platform to it.id }
        val mainByPlatformTitle = mainEntries.groupBy { it.platform to it.normalizedTitle }
        val mainByPlatformCode = indexByCode(mainEntries)
        val mainByPlatformHash = indexByHash(mainEntries)

        val transByPlatformId = allTransPool.groupBy { it.platform to it.id }
        val transByPlatformTitle = allTransPool.groupBy { it.platform to it.normalizedTitle }
        val transByPlatformCode = indexByCode(allTransPool)
        val transByPlatformHash = indexByHash(allTransPool)

        val metaByFileName = buildMetaByFileName(installedMetaByUri)
        val observationsByTarget = LinkedHashMap<RemoteTargetKey, MutableList<UpdateObservation>>()

        for (rom in localRoms) {
            val platform = SgwPlatform.fromNativePlatform(rom.platform)
            val exactMeta = installedMetaByUri[rom.uriString]
            val localMeta = (exactMeta ?: metaByFileName[rom.fileName.lowercase(Locale.ROOT)])
                ?.takeIf { it.platform == null || it.platform == platform }

            val localVer = localVersionForRom(rom, localMeta)
            val localTranslated = isRomTranslated(rom, localMeta)
            val localRegions = resolveLocalRegions(rom, localMeta)
            val localCode = rom.gameCode.trim().uppercase(Locale.ROOT)
            val key = normalizeTitle(rom.fileName)
                .ifBlank { normalizeTitle(rom.displayTitle) }
                .ifBlank { normalizeTitle(rom.internalTitle) }

            val hasMetaId = localMeta != null && localMeta.gameId > 0
            if (key.length < 2 && localCode.length != 4 && !hasMetaId) continue

            val transCandidates = if (localTranslated) {
                gatherCandidates(
                    rom = rom,
                    platform = platform,
                    key = key,
                    localCode = localCode,
                    localMeta = localMeta,
                    localRegions = localRegions,
                    byId = transByPlatformId,
                    byTitle = transByPlatformTitle,
                    byCode = transByPlatformCode,
                    byHash = transByPlatformHash,
                ).filter { entry ->
                    isTranslatedCatalogEntry(entry) && translatorsCompatible(rom, localMeta, entry)
                }
            } else {
                emptyList()
            }
            val mainCandidates = if (!localTranslated) {
                gatherCandidates(
                    rom = rom,
                    platform = platform,
                    key = key,
                    localCode = localCode,
                    localMeta = localMeta,
                    localRegions = localRegions,
                    byId = mainByPlatformId,
                    byTitle = mainByPlatformTitle,
                    byCode = mainByPlatformCode,
                    byHash = mainByPlatformHash,
                ).filter { entry -> !isTranslatedCatalogEntry(entry) }
            } else {
                emptyList()
            }

            val transMatch = pickBestMatchingEntry(transCandidates, rom, localMeta, localRegions)
            val mainMatch = pickBestMatchingEntry(mainCandidates, rom, localMeta, localRegions)

            val observation = evaluateUpdateObservation(
                rom = rom,
                localMeta = localMeta,
                localVer = localVer,
                localTranslated = localTranslated,
                mainMatch = mainMatch,
                transMatch = transMatch,
            )
            if (observation != null) {
                val targetKey = remoteTargetKey(observation.remoteEntry)
                observationsByTarget.getOrPut(targetKey) { ArrayList(2) }.add(observation)
            }
        }

        val updates = ArrayList<SgwUpdateCandidate>(observationsByTarget.size)
        for (group in observationsByTarget.values) {
            if (group.any { it.isAlreadyUpToDate }) continue
            pickBestUpdateObservation(group)?.let(updates::add)
        }
        return updates
    }

    private fun evaluateUpdateObservation(
        rom: RomEntry,
        localMeta: SgwInstalledMeta?,
        localVer: String?,
        localTranslated: Boolean,
        mainMatch: SgwGameEntry?,
        transMatch: SgwGameEntry?,
    ): UpdateObservation? {
        if (localTranslated) {
            if (transMatch != null &&
                isTranslatedCatalogEntry(transMatch) &&
                translatorsCompatible(rom, localMeta, transMatch)
            ) {
                val remoteVer = effectiveVersion(transMatch)
                val upToDate = isAlreadyUpToDate(rom, localMeta, localVer, true, transMatch) ||
                    !isRemoteNewer(localVer, remoteVer)
                val cand = if (!upToDate) {
                    SgwUpdateCandidate(rom, localVer, transMatch, SgwUpdateReason.TRANSLATION_UPDATE)
                } else {
                    null
                }
                return UpdateObservation(rom, localMeta, localVer, transMatch, upToDate, cand)
            }
            return null
        }

        if (mainMatch != null && !isTranslatedCatalogEntry(mainMatch)) {
            val remoteVer = effectiveVersion(mainMatch)
            val upToDate = isAlreadyUpToDate(rom, localMeta, localVer, false, mainMatch) ||
                !isRemoteNewer(localVer, remoteVer)
            val cand = if (!upToDate) {
                SgwUpdateCandidate(rom, localVer, mainMatch, SgwUpdateReason.NEWER_VERSION)
            } else {
                null
            }
            return UpdateObservation(rom, localMeta, localVer, mainMatch, upToDate, cand)
        }
        return null
    }

    private fun pickBestUpdateObservation(observations: List<UpdateObservation>): SgwUpdateCandidate? {
        val candidates = observations.mapNotNull { obs -> obs.candidate?.let { obs to it } }
        if (candidates.isEmpty()) return null
        if (candidates.size == 1) return candidates[0].second
        return candidates.maxWithOrNull { (obsA, candA), (obsB, candB) ->
            val metaIdA = if (obsA.localMeta?.gameId == candA.remoteEntry.id && candA.remoteEntry.id > 0) 1 else 0
            val metaIdB = if (obsB.localMeta?.gameId == candB.remoteEntry.id && candB.remoteEntry.id > 0) 1 else 0
            if (metaIdA != metaIdB) return@maxWithOrNull metaIdA.compareTo(metaIdB)

            val platA = if (SgwPlatform.fromNativePlatform(obsA.rom.platform) == candA.remoteEntry.platform) 1 else 0
            val platB = if (SgwPlatform.fromNativePlatform(obsB.rom.platform) == candB.remoteEntry.platform) 1 else 0
            if (platA != platB) return@maxWithOrNull platA.compareTo(platB)

            val verCmp = compareVersions(obsA.localVer ?: "1.0", obsB.localVer ?: "1.0")
            if (verCmp != 0) return@maxWithOrNull verCmp

            val hasMetaA = if (obsA.localMeta != null) 1 else 0
            val hasMetaB = if (obsB.localMeta != null) 1 else 0
            hasMetaA.compareTo(hasMetaB)
        }?.second
    }

    private fun gatherCandidates(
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
                normalizeTitle(rom.cleanTitleBeforeYear),
                key.replace(Regex("""\s+(?:19|20)\d{2}$"""), "").trim(),
                normalizeTitle(rom.displayTitle.substringBefore(" - ")),
                normalizeTitle(rom.displayTitle.substringBefore(": ")),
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
            if (idMatch) {
                true
            } else {
                val entryRegions = normalizeRegions(entry.regions)
                regionsCompatibleForExactMatch(localRegions, entryRegions)
            }
        }
    }

    private fun pickBestMatchingEntry(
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

            val aRegs = normalizeRegions(a.regions)
            val bRegs = normalizeRegions(b.regions)
            val aRegScore = regionMatchScore(localRegions, aRegs)
            val bRegScore = regionMatchScore(localRegions, bRegs)
            if (aRegScore != bRegScore) return@maxWithOrNull aRegScore.compareTo(bRegScore)

            val aStorm = if (a.isStormTeam) 1 else 0
            val bStorm = if (b.isStormTeam) 1 else 0
            if (aStorm != bStorm) return@maxWithOrNull aStorm.compareTo(bStorm)

            compareVersions(effectiveVersion(a), effectiveVersion(b))
        }
    }

    private fun regionMatchScore(localRegions: List<String>, entryRegions: List<String>): Int {
        if (localRegions.isNotEmpty() && entryRegions.isNotEmpty()) {
            if (localRegions.any { it in entryRegions }) return 2
            return 0
        }
        return if (entryRegions.isEmpty()) 1 else 0
    }

    private fun isAlreadyUpToDate(
        rom: RomEntry,
        localMeta: SgwInstalledMeta?,
        localVer: String?,
        localTranslated: Boolean,
        match: SgwGameEntry,
    ): Boolean {
        val matchTranslated = isTranslatedCatalogEntry(match)
        val targetVer = effectiveVersion(match)
        if (localMeta != null && localMeta.gameId == match.id && localMeta.isTranslated == matchTranslated &&
            (!matchTranslated || localMeta.releaseId <= 0 || match.translationReleaseId == null || match.translationReleaseId <= 0 || localMeta.releaseId == match.translationReleaseId)
        ) {
            val metaEffectiveVer = if (matchTranslated) {
                metaEffectiveVersion(localMeta)
            } else {
                stripVersionPrefix(localMeta.version)
            }
            if (!isRemoteNewer(metaEffectiveVer, targetVer)) {
                return true
            }
        }
        if (localVer.isNullOrBlank() && (targetVer.isBlank() || compareVersions("1.0", targetVer) == 0)) {
            return true
        }
        if (rom.romSize > 0L && match.fileSizeBytes > 0L && rom.romSize == match.fileSizeBytes &&
            compareVersions(localVer ?: "1.0", targetVer.ifBlank { "1.0" }) == 0 &&
            localTranslated == matchTranslated
        ) {
            return true
        }
        if (localTranslated == matchTranslated && matchesExactFileHash(rom, match)) {
            return true
        }
        return false
    }

    private fun matchesExactFileHash(rom: RomEntry, remote: SgwGameEntry): Boolean {
        val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
        val remoteMd5 = remote.md5?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (localMd5.isNotBlank() && remoteMd5.isNotBlank() && localMd5 == remoteMd5) {
            return true
        }
        val remoteCrc = remote.crc?.trim()?.lowercase(Locale.ROOT)?.padStart(8, '0').orEmpty()
        val localCrc = romCrcHex(rom)
        if (localCrc.isNotBlank() && remoteCrc.isNotBlank() && remoteCrc != "00000000" && localCrc == remoteCrc) {
            return true
        }
        return false
    }

    private fun matchesIdentity(rom: RomEntry, entry: SgwGameEntry): Boolean {
        val localNorm = normalizeTitle(rom.fileName)
            .ifBlank { normalizeTitle(rom.displayTitle) }
            .ifBlank { normalizeTitle(rom.internalTitle) }
        if (localNorm.isNotBlank() && localNorm == entry.normalizedTitle) {
            return true
        }
        val localCode = rom.gameCode.trim().uppercase(Locale.ROOT)
        if (localCode.length == 4 && entry.codeName?.contains(localCode, ignoreCase = true) == true) {
            return true
        }
        val localCrc = romCrcHex(rom)
        val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
        val serial = entry.serialId?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (serial.isNotBlank()) {
            if (localCrc.isNotBlank() && serial.padStart(8, '0') == localCrc) return true
            if (localMd5.isNotBlank() && serial == localMd5) return true
        }
        return matchesExactFileHash(rom, entry)
    }

    private fun regionsCompatibleForExactMatch(localRegions: List<String>, entryRegions: List<String>): Boolean {
        if (entryRegions == listOf("WW") && localRegions.any { it != "WW" }) {
            return false
        }
        if (localRegions.isNotEmpty() && entryRegions.isNotEmpty()) {
            return localRegions.any { it in entryRegions }
        }
        return true
    }

    private fun isRomTranslated(rom: RomEntry, meta: SgwInstalledMeta?): Boolean {
        return (meta?.isTranslated == true) ||
            (meta?.isRussian == true) ||
            (meta?.isStormTeam == true) ||
            rom.region.equals("Russia", ignoreCase = true) ||
            hasTranslationMarker(rom.fileName) ||
            hasTranslationMarker(rom.displayTitle) ||
            hasTranslationMarker(rom.internalTitle) ||
            rom.softPatchUri.isNotBlank()
    }

    private fun mentionsStormTeam(vararg sources: String?): Boolean {
        return sources.any { !it.isNullOrBlank() && STORM_TEAM_TAG_REGEX.containsMatchIn(it) }
    }

    private fun extractKnownThirdPartyTeam(vararg sources: String?): String? {
        for (source in sources) {
            if (source.isNullOrBlank()) continue
            for ((regex, canonical) in KNOWN_THIRD_PARTY_TEAMS) {
                if (regex.containsMatchIn(source)) {
                    return canonical
                }
            }
        }
        return null
    }

    private fun translatorsCompatible(rom: RomEntry, meta: SgwInstalledMeta?, entry: SgwGameEntry): Boolean {
        if (!isTranslatedCatalogEntry(entry)) return false

        if (meta != null && (meta.isStormTeam || !meta.translatorTeam.isNullOrBlank())) {
            val localStorm = meta.isStormTeam || meta.translatorTeam?.contains("STORM", ignoreCase = true) == true
            if (localStorm != entry.isStormTeam) return false
            if (!localStorm && !meta.translatorTeam.isNullOrBlank() && !entry.translatorTeam.isNullOrBlank()) {
                return meta.translatorTeam.trim().equals(entry.translatorTeam.trim(), ignoreCase = true)
            }
            return true
        }

        if (mentionsStormTeam(rom.fileName, rom.displayTitle, rom.internalTitle)) {
            return entry.isStormTeam || entry.translatorTeam.isNullOrBlank()
        }

        val rivalTeam = extractKnownThirdPartyTeam(rom.fileName, rom.displayTitle, rom.internalTitle)
        if (rivalTeam != null) {
            if (entry.isStormTeam) return false
            val remoteTeam = entry.translatorTeam?.trim().orEmpty()
            if (remoteTeam.isNotBlank()) {
                return remoteTeam.contains(rivalTeam, ignoreCase = true) ||
                    rivalTeam.contains(remoteTeam, ignoreCase = true)
            }
            return true
        }

        return true
    }

    private fun metaEffectiveVersion(meta: SgwInstalledMeta): String {
        return stripVersionPrefix(meta.translationVersion)
            .ifBlank { stripVersionPrefix(meta.version) }
    }

    private fun localVersionForRom(rom: RomEntry, meta: SgwInstalledMeta?): String? {
        val fromMeta = meta?.let(::metaEffectiveVersion)?.takeIf { it.isNotBlank() }
        if (fromMeta != null) return fromMeta
        return extractVersion(rom.fileName) ?: extractVersion(rom.internalTitle)
    }

    private fun resolveLocalRegions(rom: RomEntry, meta: SgwInstalledMeta?): List<String> {
        val extracted = extractRegionsFromRom(rom.gameCode, rom.fileName, rom.displayTitle)
        if (extracted.isNotEmpty()) return normalizeRegions(extracted)
        return normalizeRegions(meta?.regions.orEmpty())
    }

    private fun buildMetaByFileName(installedMetaByUri: Map<String, SgwInstalledMeta>): Map<String, SgwInstalledMeta> {
        val map = HashMap<String, SgwInstalledMeta>()
        for (meta in installedMetaByUri.values) {
            val name = meta.fileName.trim().lowercase(Locale.ROOT)
            if (name.isNotBlank()) {
                map[name] = meta
            }
        }
        return map
    }

    private fun indexByCode(entries: List<SgwGameEntry>): Map<Pair<SgwPlatform, String>, List<SgwGameEntry>> {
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

    private fun indexByHash(entries: List<SgwGameEntry>): Map<Pair<SgwPlatform, String>, List<SgwGameEntry>> {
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

    private fun romCrcHex(rom: RomEntry): String {
        if (rom.crc32 == 0L) return ""
        return rom.crc32.toString(16).lowercase(Locale.ROOT).padStart(8, '0')
    }

    internal fun normalizeRegions(regions: List<String>): List<String> {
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
            "AU", "AUS", "AUSTRALIA" -> "AU"
            "RU", "RUS", "RUSSIA" -> "RU"
            else -> null
        }
    }
}
