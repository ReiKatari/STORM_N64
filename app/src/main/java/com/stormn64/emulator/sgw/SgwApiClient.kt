package com.stormn64.emulator.sgw

import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

object SgwApiClient {
    const val BASE_URL = "https://stormgamesworld.ru"
    private const val USER_AGENT = "STORM-N64/1.0.1 (Android)"

    private val REGION_TAG_REGEX = Regex("""\[(US|EU|JP|WW|AU|RU)\]""", RegexOption.IGNORE_CASE)
    private val COVER_BRACKET_GROUP_REGEX = Regex("""\[([^\]]+)\]""")
    private val EM_EN_DASH_REGEX = Regex("""[\u2012\u2013\u2014\u2015]""")
    private val MOD_DIRECT_VERSION_REGEX = Regex("""(?i)^\s*(?:[vV]+\.?|ver\.?|rev\.?)?\s*(\d+(?:\.\d+)*(?:[a-zA-Z]{1,2})?)\s*$""")
    private val FULL_PAREN_META_REGEX = Regex(
        """\([^()]*?\s-\s((?:DMG|CGB|AGB|SGB|NTR|TWL|USG)-[A-Za-z0-9]{3,5}(?:-[A-Za-z0-9]{2,4})?)\s-\s([0-9A-Fa-f]{4,16})\)""",
        RegexOption.IGNORE_CASE,
    )
    private val CODE_NAME_REGEX = Regex(
        """\b((?:DMG|CGB|AGB|SGB|NTR|TWL|USG)-[A-Za-z0-9]{3,5}(?:-[A-Za-z0-9]{2,4})?)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val PAREN_SERIAL_HEX_REGEX = Regex(
        """\([^()]*-\s*([0-9A-Fa-f]{6,16})\s*\)""",
        RegexOption.IGNORE_CASE,
    )
    private val LEADING_TRANSLATION_PREFIX_REGEX = Regex("""(?i)^\s*(?:Перевод|Озвучка)\s*:\s*""")
    private val DATE_DD_MM_YYYY_REGEX = Regex("""\b\d{2}\.\d{2}\.\d{4}\b""")
    private val HTML_LINE_BREAK_REGEX = Regex("""(?i)<\s*(?:br\s*/?|/p|/div|/li)\s*>""")
    private val HTML_LIST_ITEM_REGEX = Regex("""(?i)<\s*li(?:\s[^>]*)?>""")
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val NUMERIC_ENTITY_DEC_REGEX = Regex("""&#(\d+);""")
    private val NUMERIC_ENTITY_HEX_REGEX = Regex("""&#[xX]([0-9A-Fa-f]+);""")

    internal data class ParsedModTranslation(
        val translator: String?,
        val version: String?,
        val rawInfo: String?,
    )

    internal data class ModEntryRaw(
        val name: String = "",
        val description: String = "",
        val type: String = "",
        val lang: String = "",
    )

    internal fun stripVersionPrefix(raw: String): String {
        return SgwVersionMatcher.stripVersionPrefix(raw)
    }

    internal fun isCoverConflictingWithRegions(coverUrl: String, regions: List<String>): Boolean {
        if (coverUrl.isBlank() || regions.isEmpty()) return false
        val entryRegions = normalizeRegionSet(regions)
        if (entryRegions.isEmpty() || "WW" in entryRegions || "RU" in entryRegions) return false

        val rawTail = coverUrl.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val fileName = runCatching { URLDecoder.decode(rawTail, "UTF-8") }.getOrDefault(rawTail)
        val coverRegions = LinkedHashSet<String>()
        for (match in COVER_BRACKET_GROUP_REGEX.findAll(fileName)) {
            val tokens = match.groupValues[1].split(Regex("""[,/|]+"""))
            for (tok in tokens) {
                mapExplicitBracketRegionToken(tok)?.let(coverRegions::add)
            }
        }
        if (coverRegions.isEmpty() || "WW" in coverRegions) return false
        if (("US" in coverRegions || "EU" in coverRegions) && ("RU" in entryRegions || "WW" in entryRegions)) {
            return false
        }
        return coverRegions.none { it in entryRegions }
    }

    private fun normalizeRegionSet(regions: List<String>): Set<String> {
        val out = LinkedHashSet<String>()
        for (r in regions) {
            for (part in r.split(Regex("""[,/|]+"""))) {
                mapExplicitBracketRegionToken(part)?.let(out::add)
            }
        }
        return out
    }

    private fun mapExplicitBracketRegionToken(raw: String): String? {
        return when (raw.trim().uppercase(Locale.ROOT)) {
            "US", "USA", "U" -> "US"
            "EU", "EUR", "EUROPE", "E" -> "EU"
            "JP", "JPN", "JAPAN", "J" -> "JP"
            "WW", "WORLD", "W" -> "WW"
            "AU", "AUS", "AUSTRALIA" -> "AU"
            "RU", "RUSSIA" -> "RU"
            else -> null
        }
    }

    internal fun stripHtmlTagsAndEntities(raw: String): String {
        if (raw.isBlank()) return ""
        var text = HTML_LINE_BREAK_REGEX.replace(raw, "\n")
        text = HTML_LIST_ITEM_REGEX.replace(text, "- ")
        text = HTML_TAG_REGEX.replace(text, "")
        text = text
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&apos;", "'", ignoreCase = true)
            .replace("&#39;", "'")
            .replace("&ndash;", "-", ignoreCase = true)
            .replace("&mdash;", "-", ignoreCase = true)
        text = NUMERIC_ENTITY_DEC_REGEX.replace(text) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0x10FFFF) {
                if (code in 0x2012..0x2015) "-" else String(Character.toChars(code))
            } else {
                match.value
            }
        }
        text = NUMERIC_ENTITY_HEX_REGEX.replace(text) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0x10FFFF) {
                if (code in 0x2012..0x2015) "-" else String(Character.toChars(code))
            } else {
                match.value
            }
        }
        return text
            .replace(Regex("""[\u2012\u2013\u2014\u2015]"""), "-")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    internal fun extractCodeNameAndSerialId(finalTitle: String): Pair<String?, String?> {
        if (finalTitle.isBlank()) return null to null
        val fullMatch = FULL_PAREN_META_REGEX.find(finalTitle)
        if (fullMatch != null) {
            val code = fullMatch.groupValues[1].trim().uppercase()
            val hex = fullMatch.groupValues[2].trim().uppercase()
            return code to hex
        }
        val code = CODE_NAME_REGEX.find(finalTitle)?.groupValues?.getOrNull(1)?.trim()?.uppercase()
        val serial = PAREN_SERIAL_HEX_REGEX.find(finalTitle)?.groupValues?.getOrNull(1)?.trim()?.uppercase()
        return code to serial
    }

    internal fun parseModsTranslationInfo(modsArray: JSONArray?): ParsedModTranslation {
        if (modsArray == null || modsArray.length() == 0) {
            return ParsedModTranslation(null, null, null)
        }
        val entries = ArrayList<ModEntryRaw>(modsArray.length())
        for (i in 0 until modsArray.length()) {
            val modObj = modsArray.optJSONObject(i) ?: continue
            entries.add(
                ModEntryRaw(
                    name = optCleanStringStatic(modObj, "name"),
                    description = optCleanStringStatic(modObj, "description"),
                    type = optCleanStringStatic(modObj, "type"),
                    lang = optCleanStringStatic(modObj, "lang"),
                )
            )
        }
        return parseModsTranslationInfo(entries)
    }

    internal fun parseModsTranslationInfo(entries: List<ModEntryRaw>): ParsedModTranslation {
        if (entries.isEmpty()) {
            return ParsedModTranslation(null, null, null)
        }

        var legacyStubInfo: String? = null

        for (entry in entries) {
            val name = entry.name.trim()
            val desc = EM_EN_DASH_REGEX.replace(entry.description, "-").trim()
            val type = entry.type.trim()
            val lang = entry.lang.trim()

            val nameRelevant = name.contains("RUS", ignoreCase = true) ||
                name.contains("MOD", ignoreCase = true) ||
                name.contains("Перевод", ignoreCase = true) ||
                name.contains("Озвучка", ignoreCase = true)
            val isLegacyRusStub = lang.equals("RUS", ignoreCase = true) ||
                lang.equals("RU", ignoreCase = true)

            if (!nameRelevant && desc.isBlank() && !isLegacyRusStub) {
                continue
            }

            if (desc.isBlank()) {
                if (isLegacyRusStub || nameRelevant) {
                    val stubLabel = name.ifBlank {
                        listOf(type, lang).filter { it.isNotBlank() }.joinToString(" ")
                    }
                    if (legacyStubInfo == null && stubLabel.isNotBlank()) {
                        legacyStubInfo = stubLabel
                    }
                }
                continue
            }

            val cleaned = LEADING_TRANSLATION_PREFIX_REGEX.replace(desc, "").trim()
            if (cleaned.isBlank()) continue

            val sep = when {
                cleaned.contains(" - ") -> " - "
                cleaned.contains("-") -> "-"
                else -> null
            }

            if (sep != null) {
                val sepIdx = cleaned.indexOf(sep)
                val translator = cleaned.substring(0, sepIdx).trim().takeIf { it.isNotBlank() }
                val afterSep = cleaned.substring(sepIdx + sep.length).trim()
                val openParenIdx = afterSep.indexOf('(')
                val middleText = (if (openParenIdx >= 0) afterSep.substring(0, openParenIdx) else afterSep).trim()
                val parenText = if (openParenIdx >= 0) {
                    afterSep.substring(openParenIdx + 1).substringBefore(')').trim()
                } else {
                    ""
                }

                val version = when {
                    DATE_DD_MM_YYYY_REGEX.containsMatchIn(middleText) -> {
                        extractModVersionToken(parenText)
                    }
                    middleText.isNotBlank() -> {
                        extractModVersionToken(middleText) ?: extractModVersionToken(parenText)
                    }
                    else -> {
                        extractModVersionToken(parenText)
                    }
                }
                return ParsedModTranslation(
                    translator = translator,
                    version = version,
                    rawInfo = desc,
                )
            }

            val openParenIdx = cleaned.indexOf('(')
            if (openParenIdx >= 0) {
                val translator = cleaned.substring(0, openParenIdx).trim().takeIf { it.isNotBlank() }
                val parenText = cleaned.substring(openParenIdx + 1).substringBefore(')').trim()
                val version = extractModVersionToken(parenText)
                return ParsedModTranslation(
                    translator = translator,
                    version = version,
                    rawInfo = desc,
                )
            }

            return ParsedModTranslation(
                translator = cleaned,
                version = null,
                rawInfo = desc,
            )
        }

        if (legacyStubInfo != null) {
            return ParsedModTranslation(
                translator = null,
                version = null,
                rawInfo = legacyStubInfo,
            )
        }

        return ParsedModTranslation(null, null, null)
    }

    private fun extractModVersionToken(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || DATE_DD_MM_YYYY_REGEX.containsMatchIn(trimmed)) return null
        val direct = MOD_DIRECT_VERSION_REGEX.matchEntire(trimmed)
        if (direct != null) {
            return stripVersionPrefix(direct.groupValues[1]).takeIf { it.isNotBlank() }
        }
        return SgwVersionMatcher.extractVersion(trimmed)?.let(::stripVersionPrefix)?.takeIf { it.isNotBlank() }
    }

    private fun optCleanStringStatic(obj: JSONObject, key: String, fallback: String = ""): String {
        if (!obj.has(key) || obj.isNull(key)) return fallback
        val value = EM_EN_DASH_REGEX.replace(obj.optString(key, ""), "-").trim()
        return if (value.isEmpty() || value.equals("null", ignoreCase = true)) fallback else value
    }

    private val jsonClient: OkHttpClient by lazy {
        SgwSmartDns.createHttpClient()
            .newBuilder()
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    val downloadClient: OkHttpClient by lazy { SgwSmartDns.createHttpClient() }

    val imageHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(SgwSmartDns)
            .protocols(listOf(Protocol.HTTP_1_1))
            .retryOnConnectionFailure(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }


    private val resolvedPlatformIds = java.util.concurrent.ConcurrentHashMap<SgwPlatform, Int>()
    private val resolvedIdToPlatform = java.util.concurrent.ConcurrentHashMap<Int, SgwPlatform>()
    @Volatile
    private var platformsResolved = false
    private val platformsMutex = kotlinx.coroutines.sync.Mutex()

    internal fun effectivePlatformId(platform: SgwPlatform): Int =
        resolvedPlatformIds[platform] ?: platform.platformId

    private fun resolvePlatformFromId(id: Int): SgwPlatform? =
        resolvedIdToPlatform[id] ?: SgwPlatform.fromPlatformId(id)

    private suspend fun ensurePlatformsResolved() {
        if (platformsResolved) return
        platformsMutex.lock()
        try {
            if (platformsResolved) return
            runCatching {
                val body = executeGetString("$BASE_URL/api/platforms?all=1")
                val arr = extractArray(body, "platforms", "data")
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optInt("id", 0)
                    val name = obj.optCleanString("name")
                    if (id <= 0 || name.isBlank()) continue
                    when (name) {
                        "Nintendo 64" -> { resolvedPlatformIds[SgwPlatform.N64] = id; resolvedIdToPlatform[id] = SgwPlatform.N64 }
                        "Nintendo 64DD" -> { resolvedPlatformIds[SgwPlatform.N64DD] = id; resolvedIdToPlatform[id] = SgwPlatform.N64DD }
                        "Nintendo iQue Player" -> { resolvedPlatformIds[SgwPlatform.IQUE] = id; resolvedIdToPlatform[id] = SgwPlatform.IQUE }
                        "Seta Aleck 64" -> { resolvedPlatformIds[SgwPlatform.ALECK64] = id; resolvedIdToPlatform[id] = SgwPlatform.ALECK64 }
                    }
                }
            }
            platformsResolved = true
        } finally {
            platformsMutex.unlock()
        }
    }

    private data class ParsedTranslationRelease(
        val release: SgwTranslationRelease,
        val isCurrent: Boolean,
        val internalBuild: Int,
    )

    suspend fun fetchGames(platform: SgwPlatform): Result<List<SgwGameEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            ensurePlatformsResolved()
            val pid = effectivePlatformId(platform)
            if (pid <= 0) return@runCatching emptyList<SgwGameEntry>()
            val collected = ArrayList<SgwGameEntry>()
            var cursor: String? = null
            val seenCursors = HashSet<String>()
            for (page in 0 until 25) {
                val url = buildString {
                    append("$BASE_URL/api/games?platformId=$pid")
                    if (!cursor.isNullOrBlank()) {
                        append("&cursor=")
                        append(URLEncoder.encode(cursor, "UTF-8"))
                    }
                }
                val body = executeGetString(url)
                val (pageEntries, nextCursor) = parseGamesPageResponse(body, platform, SgwSourceKind.MAIN_CATALOG)
                collected.addAll(pageEntries)
                if (nextCursor.isNullOrBlank() || !seenCursors.add(nextCursor)) {
                    break
                }
                cursor = nextCursor
            }
            collected
        }
    }

    suspend fun fetchTranslatedGames(platform: SgwPlatform): Result<List<SgwGameEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            ensurePlatformsResolved()
            val pid = effectivePlatformId(platform)
            if (pid <= 0) return@runCatching emptyList<SgwGameEntry>()
            val url = "$BASE_URL/api/translations?mode=games&platformId=$pid&onlyTranslated=true"
            val body = executeGetString(url)
            val arr = extractArray(body, "games", "items", "data")
            parseTranslatedArray(arr, forcedPlatform = platform)
        }
    }

    suspend fun fetchTranslationsOverview(): Result<List<SgwGameEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$BASE_URL/api/translations?mode=overview"
            val body = executeGetString(url)
            val arr = extractArray(body, "translatedGames", "games", "items", "data")
            parseTranslatedArray(arr, forcedPlatform = null)
        }
    }

    private fun parseTranslatedArray(arr: JSONArray, forcedPlatform: SgwPlatform?): List<SgwGameEntry> {
        val out = ArrayList<SgwGameEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val platform = forcedPlatform ?: resolvePlatformFromId(o.optInt("platformId", 0)) ?: continue
            val baseGame = parseGameObject(o, platform, SgwSourceKind.TRANSLATION) ?: continue
            val best = pickBestTranslationRelease(o.optJSONArray("translationReleases"), baseGame.id)
            val resolvedEntry = if (best != null) {
                val orderedUrls = listOfNotNull(
                    best.fileUrl.takeIf { it.isNotBlank() }?.let(::resolveUrl),
                    best.id.takeIf { it > 0 }?.let { "$BASE_URL/dl/$it" },
                    "$BASE_URL/dl/game/${baseGame.id}",
                    "$BASE_URL/api/games/${baseGame.id}/download",
                ).distinct()
                val primaryDl = orderedUrls.first()
                val combinedFallbacks = (orderedUrls.drop(1) + baseGame.fallbackDownloadUrls)
                    .filter { it.isNotBlank() && it != primaryDl }
                    .distinct()
                val bestVersion = stripVersionPrefix(best.version)
                val resolvedTranslator = best.translatorTeam.ifBlank { baseGame.translatorTeam.orEmpty() }
                    .takeIf { it.isNotBlank() }
                val preservedGameVersion = baseGame.gameVersion?.takeIf { it.isNotBlank() }
                    ?: baseGame.version.takeIf { it.isNotBlank() }
                baseGame.copy(
                    version = preservedGameVersion ?: baseGame.version,
                    gameVersion = preservedGameVersion,
                    fileSizeBytes = if (best.fileSizeBytes > 0L) best.fileSizeBytes else baseGame.fileSizeBytes,
                    downloadUrl = primaryDl,
                    fallbackDownloadUrl = combinedFallbacks.firstOrNull(),
                    fallbackDownloadUrls = combinedFallbacks,
                    hasTranslation = true,
                    translatorTeam = resolvedTranslator,
                    translationReleaseId = best.id.takeIf { it > 0 } ?: baseGame.translationReleaseId,
                    isStormTeam = (resolvedTranslator?.contains("STORM", ignoreCase = true) == true) || baseGame.isStormTeam,
                    translationVersion = bestVersion.ifBlank { baseGame.translationVersion.orEmpty() }
                        .takeIf { it.isNotBlank() },
                    translationType = best.translationType?.takeIf { it.isNotBlank() } ?: baseGame.translationType,
                    translationProgress = best.progress ?: baseGame.translationProgress,
                    translationNotes = best.notes.takeIf { it.isNotBlank() } ?: baseGame.translationNotes,
                    fileName = best.fileName?.takeIf { it.isNotBlank() } ?: baseGame.fileName,
                )
            } else {
                baseGame
            }
            out.add(resolvedEntry)
        }
        return out
    }

    private fun pickBestTranslationRelease(arr: JSONArray?, gameId: Int): SgwTranslationRelease? {
        if (arr == null || arr.length() == 0) return null
        val candidates = ArrayList<ParsedTranslationRelease>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optBoolean("isDeleted", false) || o.optCleanString("deletedAt").isNotBlank()) {
                continue
            }
            val id = o.optInt("id", 0)
            val fileUrl = o.optCleanString("fileUrl").ifBlank { o.optCleanString("url") }
            if (fileUrl.isBlank() && id <= 0) continue

            val version = stripVersionPrefix(o.optCleanString("version"))
            val author = o.optCleanString("author")
                .ifBlank { o.optCleanString("translator") }
                .ifBlank { o.optCleanString("team") }
            val translationType = o.optCleanString("translationType")
                .ifBlank { o.optCleanString("type") }
                .takeIf { it.isNotBlank() }
            val progress = parseProgressPercent(o)
            val fileName = o.optCleanString("fileName")
                .ifBlank { o.optCleanString("filename") }
                .takeIf { it.isNotBlank() }

            val changelog = stripHtmlTagsAndEntities(o.optCleanString("changelog"))
            val fixes = stripHtmlTagsAndEntities(o.optCleanString("fixes"))
            val combinedChangelogAndFixes = listOf(changelog, fixes)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("\n")
            val notes = combinedChangelogAndFixes.ifBlank {
                listOf(
                    stripHtmlTagsAndEntities(o.optCleanString("notes")),
                    stripHtmlTagsAndEntities(o.optCleanString("description")),
                ).firstOrNull { it.isNotBlank() }.orEmpty()
            }

            val sizeBytes = o.optLong("fileSizeBytes", 0L).takeIf { it > 0L }
                ?: o.optLong("fileSize", 0L).takeIf { it > 0L }
                ?: o.optLong("sizeBytes", 0L)
            val updatedAt = o.optCleanString("updatedAt").ifBlank { o.optCleanString("createdAt") }
            val isCurrent = o.optBoolean("isCurrent", false)
            val internalBuild = o.optInt("internalBuild", 0)

            candidates.add(
                ParsedTranslationRelease(
                    release = SgwTranslationRelease(
                        id = id,
                        gameId = o.optInt("gameId", gameId),
                        version = version,
                        translatorTeam = author,
                        notes = notes,
                        fileUrl = fileUrl,
                        fileSizeBytes = sizeBytes,
                        updatedAt = updatedAt,
                        translationType = translationType,
                        progress = progress,
                        fileName = fileName,
                    ),
                    isCurrent = isCurrent,
                    internalBuild = internalBuild,
                )
            )
        }
        return candidates.maxWithOrNull { a, b ->
            val currentCmp = a.isCurrent.compareTo(b.isCurrent)
            if (currentCmp != 0) return@maxWithOrNull currentCmp
            val verCmp = SgwVersionMatcher.compareVersions(a.release.version, b.release.version)
            if (verCmp != 0) return@maxWithOrNull verCmp
            val buildCmp = a.internalBuild.compareTo(b.internalBuild)
            if (buildCmp != 0) return@maxWithOrNull buildCmp
            a.release.id.compareTo(b.release.id)
        }?.release
    }

    private fun parseProgressPercent(o: JSONObject): Int? {
        if (!o.has("progress") || o.isNull("progress")) return null
        val raw = o.opt("progress")
        return when (raw) {
            is Number -> raw.toInt().takeIf { it in 0..100 }
            is String -> raw.trim().removeSuffix("%").trim().toIntOrNull()?.takeIf { it in 0..100 }
            else -> null
        }
    }

    data class DownloadOutcome(
        val success: Boolean,
        val file: File? = null,
        val suggestedFileName: String? = null,
        val httpStatusCode: Int? = null,
        val errorMessage: String? = null,
    )

    suspend fun downloadWithResume(
        entry: SgwGameEntry,
        partFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): DownloadOutcome = withContext(Dispatchers.IO) {
        val urls = (
            listOf(entry.downloadUrl) +
                entry.fallbackDownloadUrls +
                listOfNotNull(entry.fallbackDownloadUrl)
            )
            .filter { it.isNotBlank() }
            .distinct()
        if (urls.isEmpty()) {
            return@withContext DownloadOutcome(
                success = false,
                errorMessage = StormN64Application.appString(R.string.err_url_missing),
            )
        }

        var lastError = StormN64Application.appString(R.string.err_download_failed)
        var lastStatus: Int? = null
        var all404 = true
        val activeCall = AtomicReference<Call?>(null)
        val completionHandle = currentCoroutineContext()[Job]?.invokeOnCompletion {
            activeCall.get()?.cancel()
        }

        try {
            for ((urlIndex, targetUrl) in urls.withIndex()) {
                if (urlIndex > 0) {
                    partFile.delete()
                }
                var useRange = true
                for (attempt in 0..1) {
                    if (isCancelled() || !currentCoroutineContext().isActive) {
                        activeCall.get()?.cancel()
                        return@withContext DownloadOutcome(
                            success = false,
                            errorMessage = StormN64Application.appString(R.string.err_cancelled),
                        )
                    }

                    var existingBytes = if (useRange && partFile.exists()) partFile.length() else 0L
                    val reqBuilder = Request.Builder()
                        .url(targetUrl)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "*/*")
                        .header("Accept-Encoding", "identity")
                    if (existingBytes > 0L) {
                        reqBuilder.header("Range", "bytes=$existingBytes-")
                    }

                    val call = downloadClient.newCall(reqBuilder.build())
                    activeCall.set(call)
                    if (isCancelled() || !currentCoroutineContext().isActive) {
                        call.cancel()
                        return@withContext DownloadOutcome(
                            success = false,
                            errorMessage = StormN64Application.appString(R.string.err_cancelled),
                        )
                    }

                    var retryWithoutRange = false
                    try {
                        call.execute().use { response ->
                            lastStatus = response.code
                            if (response.code != 404) {
                                all404 = false
                            }
                            if (response.code == 416) {
                                partFile.delete()
                                existingBytes = 0L
                                if (useRange) {
                                    useRange = false
                                    retryWithoutRange = true
                                    return@use
                                }
                                lastError = StormN64Application.appString(R.string.err_http_fmt, 416)
                                return@use
                            }
                            if (!response.isSuccessful && response.code != 206) {
                                lastError = StormN64Application.appString(R.string.err_http_fmt, response.code)
                                return@use
                            }

                            val body = response.body ?: run {
                                lastError = StormN64Application.appString(R.string.err_empty_body)
                                return@use
                            }

                            val contentType = (response.header("Content-Type") ?: body.contentType()?.toString())
                                .orEmpty()
                                .lowercase()
                            if (contentType.contains("text/html") || contentType.contains("application/json")) {
                                partFile.delete()
                                lastError = StormN64Application.appString(R.string.err_unexpected_content_type_fmt, contentType)
                                return@use
                            }

                            val appendMode = response.code == 206 && existingBytes > 0L
                            if (!appendMode && existingBytes > 0L) {
                                partFile.delete()
                                existingBytes = 0L
                            }

                            val contentLength = body.contentLength()
                            val totalBytes = if (contentLength > 0L) existingBytes + contentLength else entry.fileSizeBytes
                            val dispName = parseFileNameFromHeaders(
                                response.header("X-Filename"),
                                response.header("Content-Disposition"),
                            ) ?: inferFilenameFromUrl(response.request.url.toString(), entry)

                            partFile.parentFile?.mkdirs()
                            body.byteStream().use { input ->
                                FileOutputStream(partFile, appendMode).use { output ->
                                    val buf = ByteArray(64 * 1024)
                                    var copied = existingBytes
                                    onProgress(copied, totalBytes)
                                    while (true) {
                                        if (isCancelled() || !currentCoroutineContext().isActive) {
                                            call.cancel()
                                            throw CancellationException(StormN64Application.appString(R.string.err_cancelled))
                                        }
                                        val read = input.read(buf)
                                        if (read < 0) break
                                        output.write(buf, 0, read)
                                        copied += read
                                        onProgress(copied, totalBytes)
                                    }
                                    output.flush()
                                }
                            }

                            if (partFile.length() <= 0L) {
                                lastError = StormN64Application.appString(R.string.err_empty_download)
                                return@use
                            }

                            return@withContext DownloadOutcome(
                                success = true,
                                file = partFile,
                                suggestedFileName = dispName,
                                httpStatusCode = response.code,
                            )
                        }
                    } catch (_: CancellationException) {
                        call.cancel()
                        return@withContext DownloadOutcome(
                            success = false,
                            errorMessage = StormN64Application.appString(R.string.err_cancelled),
                        )
                    } catch (t: Throwable) {
                        all404 = false
                        lastError = t.message ?: t::class.java.simpleName
                        if (isCancelled() || !currentCoroutineContext().isActive) {
                            call.cancel()
                            return@withContext DownloadOutcome(
                                success = false,
                                errorMessage = StormN64Application.appString(R.string.err_cancelled),
                            )
                        }
                    } finally {
                        activeCall.compareAndSet(call, null)
                    }

                    if (!retryWithoutRange) {
                        break
                    }
                }
            }
        } finally {
            completionHandle?.dispose()
        }

        if (all404) {
            return@withContext DownloadOutcome(
                success = false,
                httpStatusCode = 404,
                errorMessage = StormN64Application.appString(R.string.err_file_404),
            )
        }

        DownloadOutcome(
            success = false,
            httpStatusCode = lastStatus,
            errorMessage = lastError,
        )
    }

    private suspend fun executeGetString(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        val call = jsonClient.newCall(request)
        val completionHandle = currentCoroutineContext()[Job]?.invokeOnCompletion {
            call.cancel()
        }
        return try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("${StormN64Application.appString(R.string.err_http_fmt, response.code)} ($url)")
                }
                response.body?.string().orEmpty()
            }
        } finally {
            completionHandle?.dispose()
        }
    }

    private fun parseGamesPageResponse(
        raw: String,
        platform: SgwPlatform,
        sourceKind: SgwSourceKind,
    ): Pair<List<SgwGameEntry>, String?> {
        val trimmed = raw.trim()
        val arr: JSONArray
        var nextCursor: String? = null
        if (trimmed.startsWith("[")) {
            arr = JSONArray(trimmed)
        } else if (trimmed.startsWith("{")) {
            val obj = JSONObject(trimmed)
            arr = extractArrayFromObject(obj, "games", "items", "data")
            nextCursor = obj.optCleanString("nextCursor")
                .ifBlank { obj.optJSONObject("pagination")?.optCleanString("nextCursor").orEmpty() }
                .takeIf { it.isNotBlank() }
        } else {
            throw IOException(StormN64Application.appString(R.string.err_unexpected_sgw_json))
        }
        val out = ArrayList<SgwGameEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            parseGameObject(o, platform, sourceKind)?.let(out::add)
        }
        return out to nextCursor
    }

    private fun parseGameObject(o: JSONObject, platform: SgwPlatform, sourceKind: SgwSourceKind): SgwGameEntry? {
        if (sourceKind == SgwSourceKind.MAIN_CATALOG && o.has("fileExists") && !o.optBoolean("fileExists", true)) {
            return null
        }
        val id = o.optInt("id", 0)
        val title = o.optCleanString("title")
            .ifBlank { o.optCleanString("correctTitle") }
            .ifBlank { o.optCleanString("correctTitle2") }
            .ifBlank { o.optCleanString("name") }
            .ifBlank { o.optCleanString("finalTitle") }
        if (id <= 0 || title.isBlank()) return null

        val finalTitle = o.optCleanString("finalTitle").ifBlank { title }
        val regions = extractRegions(o, finalTitle)
        val (parsedCodeName, parsedSerialId) = extractCodeNameAndSerialId(finalTitle)
        val codeName = o.optCleanString("codeName").ifBlank { parsedCodeName.orEmpty() }.takeIf { it.isNotBlank() }
        val serialId = o.optCleanString("serialId").ifBlank { parsedSerialId.orEmpty() }.takeIf { it.isNotBlank() }

        val rawCover = o.optCleanString("cover")
            .ifBlank { o.optCleanString("coverUrl") }
            .ifBlank { o.optCleanString("boxArtUrl") }
        val coverUrl = rawCover
            .takeIf { it.isNotBlank() }
            ?.let(::resolveUrl)

        val version = stripVersionPrefix(o.optCleanString("version"))
        val gameVersion = stripVersionPrefix(o.optCleanString("gameVersion"))
            .ifBlank { version }
            .takeIf { it.isNotBlank() }

        val size = o.optLong("fileSize", 0L).takeIf { it > 0L }
            ?: o.optLong("sizeBytes", 0L).takeIf { it > 0L }
            ?: o.optLong("fileSizeBytes", 0L)

        val modsArray = o.optJSONArray("mods")
        val hasMods = modsArray != null && modsArray.length() > 0
        val modTranslation = parseModsTranslationInfo(modsArray)

        val apiTranslator = o.optCleanString("translator")
            .ifBlank { o.optCleanString("team") }
            .ifBlank { o.optCleanString("author") }
            .takeIf { it.isNotBlank() }
        val translator = apiTranslator ?: modTranslation.translator

        val translationVersion = stripVersionPrefix(o.optCleanString("translationVersion"))
            .ifBlank { stripVersionPrefix(o.optCleanString("rusVersion")) }
            .takeIf { it.isNotBlank() }
            ?: modTranslation.version

        val hasRusTextLang = hasRussianTextLang(o.optJSONArray("textLangs"))
        val hasModTranslation = modTranslation.translator != null ||
            modTranslation.version != null ||
            !modTranslation.rawInfo.isNullOrBlank()
        val hasTrans = o.optBoolean("hasTranslation", false) ||
            sourceKind == SgwSourceKind.TRANSLATION ||
            translator != null ||
            hasModTranslation ||
            hasRusTextLang

        val releaseId = o.optInt("latestReleaseId", o.optInt("releaseId", 0)).takeIf { it > 0 }
        val fallbackStatic = o.optCleanString("fileUrl")
            .ifBlank { o.optCleanString("url") }
            .takeIf { it.isNotBlank() }
            ?.let(::resolveUrl)

        val primaryDl: String
        val fallbackUrls: List<String>
        if (sourceKind == SgwSourceKind.MAIN_CATALOG) {
            primaryDl = "$BASE_URL/api/games/$id/download"
            fallbackUrls = listOfNotNull(
                fallbackStatic,
                if (hasTrans || hasMods) "$BASE_URL/dl/game/$id" else null,
            ).filter { it.isNotBlank() && it != primaryDl }.distinct()
        } else {
            primaryDl = if (releaseId != null) {
                "$BASE_URL/dl/$releaseId"
            } else {
                "$BASE_URL/dl/game/$id"
            }
            fallbackUrls = listOfNotNull(
                fallbackStatic,
                "$BASE_URL/dl/game/$id",
                "$BASE_URL/api/games/$id/download",
            ).filter { it.isNotBlank() && it != primaryDl }.distinct()
        }

        val md5 = o.optCleanString("md5").takeIf { it.isNotBlank() }
        val crc = o.optCleanString("crc").takeIf { it.isNotBlank() }
        val fileName = o.optCleanString("fileName")
            .ifBlank { o.optCleanString("filename") }
            .takeIf { it.isNotBlank() }

        return SgwGameEntry(
            id = id,
            title = title,
            normalizedTitle = SgwVersionMatcher.normalizeTitle(title),
            platform = platform,
            version = version,
            releaseYear = extractReleaseYear(o, finalTitle),
            fileSizeBytes = size,
            coverUrl = coverUrl,
            downloadUrl = primaryDl,
            fallbackDownloadUrl = fallbackUrls.firstOrNull(),
            sourceKind = sourceKind,
            hasTranslation = hasTrans,
            translatorTeam = translator,
            translationReleaseId = releaseId,
            isStormTeam = translator?.contains("STORM", ignoreCase = true) == true,
            regions = regions,
            codeName = codeName,
            serialId = serialId,
            translationVersion = translationVersion,
            fallbackDownloadUrls = fallbackUrls,
            md5 = md5,
            crc = crc,
            fileName = fileName,
            gameVersion = gameVersion,
        )
    }

    private fun extractRegions(o: JSONObject, finalTitle: String): List<String> {
        val arr = o.optJSONArray("regions")
        if (arr != null && arr.length() > 0) {
            val fromArray = ArrayList<String>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotEmpty() && !item.equals("null", ignoreCase = true)) {
                    item.split(Regex("""[,/|]+"""))
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                        .forEach { fromArray.add(it) }
                }
            }
            if (fromArray.isNotEmpty()) return fromArray.distinct()
        }
        val regionLabel = o.optCleanString("regionLabel")
        if (regionLabel.isNotBlank()) {
            val split = regionLabel.split(Regex("""[,/|]+"""))
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
                .distinct()
            if (split.isNotEmpty()) return split
        }
        if (finalTitle.isNotBlank()) {
            val tags = REGION_TAG_REGEX.findAll(finalTitle)
                .map { it.groupValues[1].uppercase() }
                .distinct()
                .toList()
            if (tags.isNotEmpty()) return tags
        }
        return emptyList()
    }

    private fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
        return optCleanStringStatic(this, key, fallback)
    }

    private fun resolveUrl(raw: String): String {
        val trimmed = raw.trim().replace(" ", "%20")
        return if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "$BASE_URL${if (trimmed.startsWith("/")) trimmed else "/$trimmed"}"
        }
    }

    private fun hasRussianTextLang(arr: JSONArray?): Boolean {
        if (arr == null || arr.length() == 0) return false
        for (i in 0 until arr.length()) {
            val lang = arr.optString(i, "").trim().uppercase(Locale.ROOT)
            if (lang == "RUS" || lang == "RU" || lang == "RUSSIAN") {
                return true
            }
        }
        return false
    }

    private fun extractReleaseYear(o: JSONObject, finalTitle: String): Int? {
        val directYear = o.optInt("year", 0)
        if (directYear in 1985..2099) return directYear

        val releaseDate = o.optCleanString("releaseDate")
        if (releaseDate.isNotBlank()) {
            val m = Regex("""\b((?:19|20)\d{2})\b""").find(releaseDate)
            val parsed = m?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (parsed != null && parsed in 1985..2099) return parsed
        }

        if (finalTitle.isNotBlank()) {
            val m = Regex("""\(((?:19|20)\d{2})\)""").find(finalTitle)
                ?: Regex("""\[((?:19|20)\d{2})\]""").find(finalTitle)
            val parsed = m?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (parsed != null && parsed in 1985..2099) return parsed
        }
        return null
    }

    private fun extractArrayFromObject(obj: JSONObject, vararg keys: String): JSONArray {
        for (k in keys) {
            val arr = obj.optJSONArray(k)
            if (arr != null) return arr
        }
        for (nestedKey in arrayOf("data", "result")) {
            val nested = obj.optJSONObject(nestedKey) ?: continue
            for (k in keys) {
                val arr = nested.optJSONArray(k)
                if (arr != null) return arr
            }
        }
        return JSONArray()
    }

    private fun extractArray(raw: String, vararg keys: String): JSONArray {
        val trimmed = raw.trim()
        if (trimmed.startsWith("[")) return JSONArray(trimmed)
        if (trimmed.startsWith("{")) {
            val obj = JSONObject(trimmed)
            return extractArrayFromObject(obj, *keys)
        }
        throw IOException(StormN64Application.appString(R.string.err_unexpected_sgw_json))
    }

    private fun parseFileNameFromHeaders(xFilename: String?, contentDisposition: String?): String? {
        if (!xFilename.isNullOrBlank()) {
            val decoded = runCatching { URLDecoder.decode(xFilename.trim(), "UTF-8") }.getOrDefault(xFilename.trim())
            if (decoded.isNotBlank()) return decoded.substringAfterLast('/').substringAfterLast('\\')
        }
        if (contentDisposition.isNullOrBlank()) return null
        val utf8Match = Regex("""filename\*\s*=\s*(?:UTF-8''|utf-8'')([^;\r\n]+)""").find(contentDisposition)
        if (utf8Match != null) {
            val decoded = runCatching { URLDecoder.decode(utf8Match.groupValues[1].trim().trim('"'), "UTF-8") }.getOrNull()
            if (!decoded.isNullOrBlank()) return decoded.substringAfterLast('/').substringAfterLast('\\')
        }
        val match = Regex("""filename\*?=(?:UTF-8'')?"?([^";\r\n]+)"?""", RegexOption.IGNORE_CASE).find(contentDisposition)
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun inferFilenameFromUrl(url: String, entry: SgwGameEntry): String {
        val tail = url.substringBefore('?').substringAfterLast('/').trim()
        if (
            tail.endsWith(".z64", true) || tail.endsWith(".n64", true) || tail.endsWith(".v64", true) ||
            tail.endsWith(".ndd", true) || tail.endsWith(".d64", true) || tail.endsWith(".wad", true) ||
            tail.endsWith(".cmd", true) || tail.endsWith(".chd", true) || tail.endsWith(".cdi", true) ||
            tail.endsWith(".gdi", true) || tail.endsWith(".cue", true) || tail.endsWith(".vms", true) ||
            tail.endsWith(".vmu", true) || tail.endsWith(".lst", true) || tail.endsWith(".zip", true) ||
            tail.endsWith(".7z", true)
        ) {
            return tail
        }
        entry.fileName?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
            val clean = raw.substringAfterLast('/').substringAfterLast('\\').trim()
            if (clean.isNotBlank()) return clean
        }
        val safeBase = entry.title.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "game_${entry.id}" }
        val ext = when (entry.platform) {
            SgwPlatform.N64DD -> "ndd"
            SgwPlatform.ALECK64 -> "zip"
            else -> "z64"
        }
        return "$safeBase.$ext"
    }
}
