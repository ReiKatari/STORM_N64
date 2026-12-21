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
    private val TRAILING_MULTI_ZERO_MINOR_REGEX = Regex("""^(\d+)\.00+$""")
    private val ROM_EXT_STRIP_REGEX = Regex("""(?i)\.(z64|n64|v64|ndd|d64|wad|cmd|app|u1|u3|zip|7z|rar)$""")
    private val PAREN_CAPTURE_REGEX = Regex("""\(([^)]+)\)""")
    private val CANONICAL_TUPLE_VER_REGEX = Regex("""^(?i)(?:(?:v|ver\.?)\s*)?\d+(?:\.\d+)+[a-zA-Z]?$""")
    private val REV_TAG_REGEX = Regex("""(?i)(?:^|[\s,])rev\.?\s*(\d+(?:\.\d+)*|[A-Z])(?=$|[\s,])""")
    private val STANDALONE_DOTTED_VER_REGEX = Regex("""^(?i)(?:(?:v|ver\.?)\s*(\d+(?:\.\d+)*[a-zA-Z]?)|(\d+\.\d+(?:\.\d+)*[a-zA-Z]?))$""")
    private val MOD_TRANS_GROUP_MARKER_REGEX = Regex(
        """(?i)(?:^|[\s._\-,/+])(?:mod|rus|ru|russian|rusub|trans(?:lation)?|перевод\S*|русификатор\S*|storm|patch|hack|fix|trainer)(?:$|[\s._\-,/+0-9])|(?:^|[\s._\-,/+])t[+-]"""
    )
    private val EXPLICIT_VERSION_REGEX = Regex("""(?i)(?:^|[\s._\-\[\(])(?:v|ver\.?|rev\.?|build)[\s._-]*\d+(?:\.\d+)*""")
    private val EXTRACT_TRANS_VERSION_REGEX = Regex(
        """(?i)(?:^|[\s._\-\(\[+])(?:rus|ru|russian|перевод|русификатор|storm[\s._-]*team)[^)\]]{0,24}?(?:v|ver\.?|rev\.?)?[\s._-]*(\d+\.\d+(?:\.\d+)?)(?=$|[\s._\-\]\)\+,a-zA-Z])"""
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
        """(?i)(?:^|[\s._\-\[\(\{+,/])(?:rus|ru|russian|rusub|перевод|русификатор|storm[\s._-]*team)(?:$|[\s._\-\]\)\}+,/0-9])"""
    )
    private val MOD_RUS_TAG_REGEX = Regex(
        """(?i)[\[\(]\s*MOD\s*-\s*(?:M\.\s*)?RUS\b"""
    )
    private val STORM_TEAM_TAG_REGEX = Regex(
        """(?i)(?:^|[\s._\-\[\(\{+,/])storm[\s._-]*team(?:$|[\s._\-\]\)\}+,/])"""
    )
    private val CYRILLIC_REGEX = Regex("""[\u0400-\u04FF]""")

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

    fun normalizeBaseGameVersion(raw: String?): String {
        val clean = stripVersionPrefix(raw)
        if (clean.isBlank()) return ""
        return TRAILING_MULTI_ZERO_MINOR_REGEX.replace(clean, "$1.0")
    }

    private fun isTranslationOrModMarkerGroup(inner: String): Boolean {
        if (MOD_TRANS_GROUP_MARKER_REGEX.containsMatchIn(inner)) return true
        val bracketed = "[$inner]"
        return KNOWN_THIRD_PARTY_TEAMS.any { (regex, _) -> regex.containsMatchIn(bracketed) }
    }

    fun extractBaseGameVersion(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val noExt = ROM_EXT_STRIP_REGEX.replace(raw.trim(), "")
        val sanitized = EM_EN_DASH_REGEX.replace(noExt, "-")
            .let { DATE_DD_MM_YYYY_REGEX.replace(it, " ") }
            .let { DATE_YYYY_MM_DD_REGEX.replace(it, " ") }

        // Step 1: STORM/SGW canonical metadata paren tuples like "(1.0 - NUS-XX-USA - ABCD1234)"
        for (m in PAREN_CAPTURE_REGEX.findAll(sanitized)) {
            val inner = m.groupValues[1].trim()
            if (!inner.contains(" - ") || isTranslationOrModMarkerGroup(inner)) continue
            val firstSeg = inner.substringBefore(" - ").trim()
            val revMatch = REV_TAG_REGEX.find(firstSeg)
            if (revMatch != null && firstSeg.equals(revMatch.value.trim(), ignoreCase = true)) {
                val tok = revMatch.groupValues[1].trim()
                val normTok = if (tok.length == 1 && tok[0].isLetter()) tok.uppercase(Locale.ROOT) else tok
                return "Rev $normTok"
            }
            if (CANONICAL_TUPLE_VER_REGEX.matches(firstSeg) && !YEAR_4_DIGITS_REGEX.matches(firstSeg)) {
                val norm = normalizeBaseGameVersion(firstSeg)
                if (norm.isNotBlank()) return norm
            }
        }

        // Step 2: Strip ALL bracket/paren groups containing translation/mod/patch/team markers
        var firstStrippedPos = Int.MAX_VALUE
        val remainingGroups = ArrayList<Pair<Int, String>>()
        for (m in PAREN_OR_BRACKET_CAPTURE.findAll(sanitized)) {
            val inner = m.groupValues[1].ifBlank { m.groupValues[2] }.trim()
            if (inner.isBlank()) continue
            if (isTranslationOrModMarkerGroup(inner)) {
                if (m.range.first < firstStrippedPos) {
                    firstStrippedPos = m.range.first
                }
            } else {
                remainingGroups.add(m.range.first to inner)
            }
        }

        // Step 3a: Explicit ROM revision tags like (Rev 1), (Rev A), (Rev 1.1)
        for ((_, inner) in remainingGroups) {
            val revMatch = REV_TAG_REGEX.find(inner)
            if (revMatch != null) {
                val tok = revMatch.groupValues[1].trim()
                val normTok = if (tok.length == 1 && tok[0].isLetter()) tok.uppercase(Locale.ROOT) else tok
                return "Rev $normTok"
            }
        }

        // Step 3b: Standalone (v1.1) / (ver 1.1) / (1.1) before any stripped mod/translation position
        for ((pos, inner) in remainingGroups) {
            if (pos > firstStrippedPos) continue
            val verMatch = STANDALONE_DOTTED_VER_REGEX.matchEntire(inner) ?: continue
            val candidate = verMatch.groupValues[1].ifBlank { verMatch.groupValues[2] }.trim()
            if (candidate.isNotBlank() && !YEAR_4_DIGITS_REGEX.matches(candidate)) {
                val norm = normalizeBaseGameVersion(candidate)
                if (norm.isNotBlank()) return norm
            }
        }

        return null
    }

    fun resolveRomVersionLabel(rom: RomEntry, installedMeta: SgwInstalledMeta?): String {
        val fromFileName = extractBaseGameVersion(rom.fileName)
        if (fromFileName != null) return fromFileName

        val metaBase = installedMeta?.version
            ?.let(::normalizeBaseGameVersion)
            ?.takeIf { it.isNotBlank() }
        val metaTrans = installedMeta?.translationVersion
            ?.let(::stripVersionPrefix)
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

    fun normalizeTitle(rawTitle: String): String {
        val withoutExt = ROM_EXT_STRIP_REGEX.replace(rawTitle, "")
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
        val baseTupleRegex = Regex("""\(\s*(?:[vV]|ver\.?)?\s*\d+(?:\.\d+)+[a-zA-Z]?\s+-\s+[A-Za-z0-9-]+\s+-\s+[0-9A-Fa-f]{4,16}\s*\)""")
        val sanitized = EM_EN_DASH_REGEX.replace(raw, "-")
            .let { baseTupleRegex.replace(it, " ") }
            .let { DATE_DD_MM_YYYY_REGEX.replace(it, " ") }
            .let { DATE_YYYY_MM_DD_REGEX.replace(it, " ") }

        for (match in EXTRACT_TRANS_VERSION_REGEX.findAll(sanitized)) {
            val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (candidate.isNotBlank() && !YEAR_4_DIGITS_REGEX.matches(candidate)) {
                return candidate
            }
        }
        EXTRACT_BRACKETED_VERSION_REGEX.findAll(sanitized)
            .mapNotNull { it.groupValues.getOrNull(1)?.trim()?.takeIf { v -> v.isNotBlank() && !YEAR_4_DIGITS_REGEX.matches(v) } }
            .lastOrNull()
            ?.let { return it }

        for (match in EXTRACT_EXPLICIT_VERSION_REGEX.findAll(sanitized)) {
            val candidate = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (candidate.isNotBlank() && !YEAR_4_DIGITS_REGEX.matches(candidate)) {
                return candidate
            }
        }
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
        return normalizeBaseGameVersion(entry.gameVersion)
            .ifBlank { normalizeBaseGameVersion(entry.version) }
    }

    fun effectiveVersion(entry: SgwGameEntry): String {
        return if (isTranslatedCatalogEntry(entry)) {
            stripVersionPrefix(entry.translationVersion)
                .ifBlank { stripVersionPrefix(entry.version) }
        } else {
            baseGameVersion(entry)
        }
    }

    internal fun normalizeRegionTag(raw: String): String? = SgwCatalogMatcherHelper.normalizeRegionTag(raw)

    fun extractRegionsFromRom(gameCode: String?, fileName: String?, displayName: String?): List<String> =
        SgwCatalogMatcherHelper.extractRegionsFromRom(gameCode, fileName, displayName)

    internal fun normalizeRegions(regions: List<String>): List<String> = SgwCatalogMatcherHelper.normalizeRegions(regions)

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
        if (localVer.isNullOrBlank()) return compareVersions("1.0", remoteVer) < 0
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
            if (remote.platform != entry.platform || remote.id != entry.id) return@firstOrNull false
            if (isTranslatedCatalogEntry(remote) != entryTranslated) return@firstOrNull false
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
        val metaByFileName = SgwCatalogMatcherHelper.buildMetaByFileName(installedMetaByUri)
        val remoteMd5 = entry.md5?.trim()?.lowercase(Locale.ROOT).orEmpty()

        for (rom in localRoms) {
            val romPlatform = SgwPlatform.fromNativePlatform(rom.platform)
            if (romPlatform != entry.platform) continue

            val localMd5 = rom.md5.trim().lowercase(Locale.ROOT)
            if (localMd5.isNotBlank() && remoteMd5.isNotBlank() && localMd5 == remoteMd5) {
                return rom
            }

            val exactMeta = installedMetaByUri[rom.uriString]
            val meta = (exactMeta ?: metaByFileName[rom.fileName.lowercase(Locale.ROOT)])
                ?.takeIf { it.platform == null || it.platform == entry.platform }

            if (meta != null && meta.gameId > 0) {
                if (meta.gameId == entry.id && meta.isTranslated == isTranslatedEntry) {
                    val sameRelease = !isTranslatedEntry ||
                        meta.releaseId <= 0 ||
                        entry.translationReleaseId == null ||
                        entry.translationReleaseId <= 0 ||
                        meta.releaseId == entry.translationReleaseId
                    if (sameRelease) {
                        val metaEffectiveVer = if (isTranslatedEntry) {
                            SgwCatalogMatcherHelper.metaEffectiveVersion(meta)
                        } else {
                            normalizeBaseGameVersion(meta.version)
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

            val localTranslated = isRomTranslated(rom, meta)
            if (localTranslated != isTranslatedEntry) continue
            if (localTranslated && !translatorsCompatible(rom, meta, entry)) continue

            if (SgwCatalogMatcherHelper.matchesExactFileHash(rom, entry)) return rom
            if (!SgwCatalogMatcherHelper.matchesIdentity(rom, entry)) continue

            val localRegions = SgwCatalogMatcherHelper.resolveLocalRegions(rom, meta)
            if (!SgwCatalogMatcherHelper.regionsCompatibleForExactMatch(localRegions, entryRegions)) continue

            val localVer = SgwCatalogMatcherHelper.localVersionForRom(rom, meta)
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
        val metaByFileName = SgwCatalogMatcherHelper.buildMetaByFileName(installedMetaByUri)

        if (targetFileName.isNotBlank()) {
            for (rom in localRoms) {
                if (SgwPlatform.fromNativePlatform(rom.platform) != entry.platform) continue
                if (rom.fileName.equals(targetFileName, ignoreCase = true)) return rom
            }
        }

        for (rom in localRoms) {
            if (SgwPlatform.fromNativePlatform(rom.platform) != entry.platform) continue
            val exactMeta = installedMetaByUri[rom.uriString]
            val meta = (exactMeta ?: metaByFileName[rom.fileName.lowercase(Locale.ROOT)])
                ?.takeIf { it.platform == null || it.platform == entry.platform }
            val sameGameId = meta != null && meta.gameId > 0 && meta.gameId == entry.id
            if (!sameGameId && !SgwCatalogMatcherHelper.matchesIdentity(rom, entry)) continue

            val localRegions = SgwCatalogMatcherHelper.resolveLocalRegions(rom, meta)
            if (!SgwCatalogMatcherHelper.regionsCompatibleForExactMatch(localRegions, entryRegions)) continue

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
        if (findMatchingUpdate(entry, updates) != null) return SgwEntryStatus.UPDATE_AVAILABLE
        if (findInstalledRomForEntry(entry, localRoms, installedMetaByUri) != null) return SgwEntryStatus.INSTALLED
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
        val mainByPlatformCode = SgwCatalogMatcherHelper.indexByCode(mainEntries)
        val mainByPlatformHash = SgwCatalogMatcherHelper.indexByHash(mainEntries)

        val transByPlatformId = allTransPool.groupBy { it.platform to it.id }
        val transByPlatformTitle = allTransPool.groupBy { it.platform to it.normalizedTitle }
        val transByPlatformCode = SgwCatalogMatcherHelper.indexByCode(allTransPool)
        val transByPlatformHash = SgwCatalogMatcherHelper.indexByHash(allTransPool)

        val metaByFileName = SgwCatalogMatcherHelper.buildMetaByFileName(installedMetaByUri)
        val observationsByTarget = LinkedHashMap<RemoteTargetKey, MutableList<UpdateObservation>>()

        for (rom in localRoms) {
            val platform = SgwPlatform.fromNativePlatform(rom.platform)
            val exactMeta = installedMetaByUri[rom.uriString]
            val localMeta = (exactMeta ?: metaByFileName[rom.fileName.lowercase(Locale.ROOT)])
                ?.takeIf { it.platform == null || it.platform == platform }

            val localVer = SgwCatalogMatcherHelper.localVersionForRom(rom, localMeta)
            val localTranslated = isRomTranslated(rom, localMeta)
            val localRegions = SgwCatalogMatcherHelper.resolveLocalRegions(rom, localMeta)
            val localCode = rom.gameCode.trim().uppercase(Locale.ROOT)
            val key = normalizeTitle(rom.fileName)
                .ifBlank { normalizeTitle(rom.displayTitle) }
                .ifBlank { normalizeTitle(rom.internalTitle) }

            val hasMetaId = localMeta != null && localMeta.gameId > 0
            if (key.length < 2 && localCode.length != 4 && !hasMetaId) continue

            val transCandidates = if (localTranslated) {
                SgwCatalogMatcherHelper.gatherCandidates(
                    rom, platform, key, localCode, localMeta, localRegions,
                    transByPlatformId, transByPlatformTitle, transByPlatformCode, transByPlatformHash,
                ).filter { entry -> isTranslatedCatalogEntry(entry) && translatorsCompatible(rom, localMeta, entry) }
            } else emptyList()

            val mainCandidates = if (!localTranslated) {
                SgwCatalogMatcherHelper.gatherCandidates(
                    rom, platform, key, localCode, localMeta, localRegions,
                    mainByPlatformId, mainByPlatformTitle, mainByPlatformCode, mainByPlatformHash,
                ).filter { entry -> !isTranslatedCatalogEntry(entry) }
            } else emptyList()

            val transMatch = SgwCatalogMatcherHelper.pickBestMatchingEntry(transCandidates, rom, localMeta, localRegions)
            val mainMatch = SgwCatalogMatcherHelper.pickBestMatchingEntry(mainCandidates, rom, localMeta, localRegions)

            val observation = evaluateUpdateObservation(rom, localMeta, localVer, localTranslated, mainMatch, transMatch)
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
                val upToDate = SgwCatalogMatcherHelper.isAlreadyUpToDate(rom, localMeta, localVer, true, transMatch) ||
                    !isRemoteNewer(localVer, remoteVer)
                val cand = if (!upToDate) {
                    SgwUpdateCandidate(rom, localVer, transMatch, SgwUpdateReason.TRANSLATION_UPDATE)
                } else null
                return UpdateObservation(rom, localMeta, localVer, transMatch, upToDate, cand)
            }
            return null
        }

        if (mainMatch != null && !isTranslatedCatalogEntry(mainMatch)) {
            val remoteVer = effectiveVersion(mainMatch)
            val upToDate = SgwCatalogMatcherHelper.isAlreadyUpToDate(rom, localMeta, localVer, false, mainMatch) ||
                !isRemoteNewer(localVer, remoteVer)
            val cand = if (!upToDate) {
                SgwUpdateCandidate(rom, localVer, mainMatch, SgwUpdateReason.NEWER_VERSION)
            } else null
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

    internal fun isRomTranslated(rom: RomEntry, meta: SgwInstalledMeta?): Boolean {
        return (meta?.isTranslated == true) ||
            (meta?.isRussian == true) ||
            (meta?.isStormTeam == true) ||
            rom.region.equals("Russia", ignoreCase = true) ||
            hasTranslationMarker(rom.fileName) ||
            hasTranslationMarker(rom.displayTitle) ||
            hasTranslationMarker(rom.internalTitle) ||
            rom.softPatchUri.isNotBlank()
    }

    private fun mentionsStormTeam(vararg sources: String?): Boolean =
        sources.any { !it.isNullOrBlank() && STORM_TEAM_TAG_REGEX.containsMatchIn(it) }

    private fun extractKnownThirdPartyTeam(vararg sources: String?): String? {
        for (source in sources) {
            if (source.isNullOrBlank()) continue
            for ((regex, canonical) in KNOWN_THIRD_PARTY_TEAMS) {
                if (regex.containsMatchIn(source)) return canonical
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

}
