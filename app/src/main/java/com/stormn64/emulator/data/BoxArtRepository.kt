package com.stormn64.emulator.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.sgw.SgwApiClient
import com.stormn64.emulator.sgw.SgwSmartDns
import com.stormn64.emulator.sgw.SgwVersionMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Dual-source boxart repository (STORM DS parity):
 * 1. Libretro Thumbnails via bundled 9,132-title offline index (GB / GBC / GBA)
 *    with raw.githubusercontent.com primary + cdn.jsdelivr.net mirror fallback.
 * 2. RetroAchievements official boxart / title art via independent toggle.
 * 3. Custom user-selected cover image.
 *
 * All automatic cover sources default to OFF in GbcaCoreConfig (matching STORM DS).
 */
object BoxArtRepository {
    private const val TAG = "BoxArtRepository"
    private const val USER_AGENT = "STORM-N64/1.0.1 (Android)"
    private const val FUZZY_MATCH_THRESHOLD = 0.58

    private const val REPO_N64 = "Nintendo_-_Nintendo_64"
    private const val REPO_N64DD = "Nintendo_-_Nintendo_64DD"

    private data class IndexEntry(
        val fileName: String,
        val normalized: String,
        val tokens: Set<String>,
        val regionScore: Int,
        val regionTags: Set<String>,
        val isSecondaryRelease: Boolean,
    )

    private val client = OkHttpClient.Builder()
        .dns(SgwSmartDns)
        .protocols(listOf(Protocol.HTTP_1_1))
        .retryOnConnectionFailure(true)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val sgwDownloadSemaphore = Semaphore(6)

    private val indexMutexes = ConsoleSystem.entries.associateWith { Mutex() }
    private val indexCache = ConcurrentHashMap<ConsoleSystem, List<IndexEntry>>()
    private val exactIndexMultiMap = ConcurrentHashMap<ConsoleSystem, Map<String, MutableList<IndexEntry>>>()
    private val failedLibretro = ConcurrentHashMap<String, Long>()
    private val failedRa = ConcurrentHashMap<String, Long>()

    private fun libretroCacheDir(context: Context): File =
        File(context.filesDir, "boxart").apply { mkdirs() }

    private fun sgwCoverCacheDir(context: Context): File =
        File(context.cacheDir, "sgw_covers").apply { mkdirs() }

    private fun raCacheDir(context: Context): File =
        File(context.filesDir, "ra_boxart").apply { mkdirs() }

    private fun customDir(context: Context): File =
        File(context.filesDir, "custom_covers").apply { mkdirs() }

    private fun downloadedIndexFile(context: Context, system: ConsoleSystem): File =
        File(libretroCacheDir(context), "gh_index_${system.name.lowercase()}_v3.txt")

    private fun coverKey(rom: RomEntry): String {
        val base = rom.md5.ifBlank { rom.crc32.toString(16) }.ifBlank { rom.fileName.hashCode().toString() }
        return "${rom.consoleSystem.name.lowercase()}_${base.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"
    }

    private fun repoNameFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.N64DD -> REPO_N64DD
        else -> REPO_N64
    }
    private fun assetNameFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.N64DD -> "boxart_index/n64dd.txt"
        else -> "boxart_index/n64.txt"
    }

    private fun buildImageUrls(system: ConsoleSystem, fileName: String, folder: String = "Named_Boxarts"): List<String> {
        val repo = repoNameFor(system)
        val libretroDir = encodePathSegment(repo.replace('_', ' '))
        val encoded = encodePathSegment(fileName)
        return listOf(
            "https://raw.githubusercontent.com/libretro-thumbnails/$repo/master/$folder/$encoded",
            "https://thumbnails.libretro.com/$libretroDir/$folder/$encoded",
            "https://cdn.jsdelivr.net/gh/libretro-thumbnails/$repo@master/$folder/$encoded",
            "https://fastly.jsdelivr.net/gh/libretro-thumbnails/$repo@master/$folder/$encoded",
        )
    }

    private fun encodePathSegment(segment: String): String {
        return URLEncoder.encode(segment, "UTF-8")
            .replace("+", "%20")
            .replace("%28", "(")
            .replace("%29", ")")
            .replace("%2C", ",")
            .replace("%27", "'")
    }

    /**
     * Maps SGW / No-Intro region tokens (including comma/slash-separated strings like "US, EU")
     * to canonical Libretro region tags: USA, EUROPE, JAPAN, AUSTRALIA, WORLD, RUSSIA.
     */
    internal fun mapRegionsToLibretro(regions: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        for (raw in regions) {
            for (part in raw.split(Regex("[,/|]+"))) {
                when (part.trim().uppercase(Locale.ROOT)) {
                    "US", "USA", "U" -> out.add("USA")
                    "EU", "EUR", "EUROPE", "E",
                    "FRANCE", "GERMANY", "SPAIN", "ITALY", "NETHERLANDS", "SWEDEN", "UK" -> out.add("EUROPE")
                    "JP", "JPN", "JAPAN", "J" -> out.add("JAPAN")
                    "AU", "AUS", "AUSTRALIA" -> out.add("AUSTRALIA")
                    "WW", "WORLD", "W" -> out.add("WORLD")
                    "RU", "RUS", "RUSSIA" -> out.add("RUSSIA")
                }
            }
        }
        return out.toList()
    }

    suspend fun resolveCoverUrlForSgw(
        context: Context,
        title: String,
        platform: ConsoleSystem,
        regions: List<String>,
        explicitCoverUrl: String? = null,
    ): String? = withContext(Dispatchers.IO) {
        val validExplicit = explicitCoverUrl?.trim()?.takeIf { it.isNotBlank() }
        if (validExplicit != null) {
            return@withContext validExplicit
        }

        val normalizedRegions = mapRegionsToLibretro(regions)
        val candidates = buildSgwTitleVariants(title, normalizedRegions)
        if (candidates.isEmpty()) return@withContext null

        for (sys in systemsWithFallback(platform)) {
            val entries = ensureIndex(context, sys, forceRefresh = false)
            if (entries.isEmpty()) continue
            val match = findBestMatch(candidates, sys, entries, normalizedRegions)
            if (match != null) {
                return@withContext buildImageUrls(sys, match.fileName, "Named_Boxarts").first()
            }
        }
        null
    }

    suspend fun resolveCoverFileForSgw(
        context: Context,
        title: String,
        platform: ConsoleSystem,
        regions: List<String>,
        explicitCoverUrl: String? = null,
    ): File? = withContext(Dispatchers.IO) {
        val normalizedRegions = mapRegionsToLibretro(regions)
        val normTitle = normalize(title)
        val rawCacheKey = "${platform.name}_${normalizedRegions.joinToString("-")}_$normTitle"
        val hash = sha1Hex24(rawCacheKey)
        val outFile = File(sgwCoverCacheDir(context), "$hash.img")
        if (outFile.isFile && outFile.length() > 128L) {
            return@withContext outFile
        }

        sgwDownloadSemaphore.withPermit {
            if (outFile.isFile && outFile.length() > 128L) {
                return@withPermit outFile
            }

            val validExplicit = explicitCoverUrl?.trim()?.takeIf { it.isNotBlank() }
            if (validExplicit != null) {
                if (downloadImageToFile(validExplicit, outFile, httpClientOverride = SgwApiClient.imageHttpClient) != null) {
                    return@withPermit outFile
                }
            }

            val candidates = buildSgwTitleVariants(title, normalizedRegions)
            if (candidates.isEmpty()) return@withPermit null

            val folders = listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")
            for (sys in systemsWithFallback(platform)) {
                val entries = ensureIndex(context, sys, forceRefresh = false)
                if (entries.isEmpty()) continue
                val match = findBestMatch(candidates, sys, entries, normalizedRegions)
                if (match != null) {
                    for (folder in folders) {
                        for (url in buildImageUrls(sys, match.fileName, folder)) {
                            if (downloadImageToFile(url, outFile) != null) {
                                return@withPermit outFile
                            }
                        }
                    }
                }
            }
            val cleanBase = sanitizeLibretroFileName(candidates.first())
            val probeNames = buildList {
                for (r in normalizedRegions) {
                    when (r) {
                        "USA" -> { add("$cleanBase (USA).png"); add("$cleanBase (USA, Europe).png") }
                        "EUROPE" -> add("$cleanBase (Europe).png")
                        "JAPAN" -> add("$cleanBase (Japan).png")
                        "AUSTRALIA" -> add("$cleanBase (Australia).png")
                        "WORLD" -> add("$cleanBase (World).png")
                    }
                }
                add("$cleanBase (USA, Europe).png")
                add("$cleanBase (USA).png")
                add("$cleanBase (Europe).png")
                add("$cleanBase (World).png")
                add("$cleanBase (Japan).png")
            }.distinct()
            for (sys in systemsWithFallback(platform)) {
                for (name in probeNames) {
                    for (url in buildImageUrls(sys, name, "Named_Boxarts")) {
                        if (downloadImageToFile(url, outFile) != null) {
                            return@withPermit outFile
                        }
                    }
                }
            }
            null
        }
    }

    private fun systemsWithFallback(platform: ConsoleSystem): List<ConsoleSystem> = when (platform) {
        ConsoleSystem.N64DD -> listOf(ConsoleSystem.N64DD, ConsoleSystem.N64)
        else -> listOf(ConsoleSystem.N64, ConsoleSystem.N64DD)
    }

    /**
     * Returns the best available cached cover respecting user toggles:
     * Custom cover (if set) -> Libretro cover (if enabled) -> RA cover (if enabled).
     */
    fun getCachedBoxArtPath(
        context: Context,
        rom: RomEntry,
        allowLibretro: Boolean = true,
        allowRa: Boolean = false,
    ): String? {
        val key = coverKey(rom)
        val custom = File(customDir(context), "$key.png")
        if (custom.isFile && custom.length() > 128L) return custom.absolutePath

        if (allowLibretro) {
            val cached = File(libretroCacheDir(context), "$key.png")
            if (cached.isFile && cached.length() > 128L) return cached.absolutePath
        }
        if (allowRa) {
            val raCached = File(raCacheDir(context), "$key.png")
            if (raCached.isFile && raCached.length() > 128L) return raCached.absolutePath
            val fallbackCached = File(libretroCacheDir(context), "$key.png")
            if (fallbackCached.isFile && fallbackCached.length() > 128L) return fallbackCached.absolutePath
        }
        return null
    }

    fun getCustomCoverFile(context: Context, rom: RomEntry): File =
        File(customDir(context), "${coverKey(rom)}.png")

    fun hasCustomCover(context: Context, rom: RomEntry): Boolean {
        val custom = getCustomCoverFile(context, rom)
        return custom.isFile && custom.length() > 128L
    }

    fun getCustomCoverPath(context: Context, rom: RomEntry): String? {
        val custom = getCustomCoverFile(context, rom)
        return if (custom.isFile && custom.length() > 128L) custom.absolutePath else null
    }

    fun clearCustomCover(context: Context, rom: RomEntry): Boolean {
        val custom = getCustomCoverFile(context, rom)
        return custom.exists() && custom.delete()
    }

    suspend fun saveCustomCover(context: Context, rom: RomEntry, uri: Uri): String? = withContext(Dispatchers.IO) {
        val key = coverKey(rom)
        val outFile = File(customDir(context), "$key.png")
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            }
            if (outFile.length() > 128L) outFile.absolutePath else null
        }.getOrNull()
    }

    fun clearAllCachedCovers(context: Context): Int {
        failedLibretro.clear()
        failedRa.clear()
        var removed = 0
        libretroCacheDir(context).listFiles()?.forEach { f ->
            if (f.name.endsWith(".png") && f.delete()) removed++
        }
        raCacheDir(context).listFiles()?.forEach { f ->
            if (f.name.endsWith(".png") && f.delete()) removed++
        }
        sgwCoverCacheDir(context).listFiles()?.forEach { f ->
            if (f.delete()) removed++
        }
        return removed
    }

    /**
     * Fetches cover art according to enabled sources (Libretro BoxArt and/or RetroAchievements BoxArt).
     */
    suspend fun fetchOrGetBoxArt(
        context: Context,
        rom: RomEntry,
        useLibretro: Boolean = true,
        useRa: Boolean = false,
        forceRefresh: Boolean = false,
    ): String? = withContext(Dispatchers.IO) {
        val key = coverKey(rom)
        getCustomCoverPath(context, rom)?.let { return@withContext it }

        if (!useLibretro && !useRa) return@withContext null

        if (!forceRefresh) {
            getCachedBoxArtPath(context, rom, allowLibretro = useLibretro, allowRa = useRa)?.let {
                return@withContext it
            }
        } else {
            failedLibretro.remove(key)
            failedRa.remove(key)
        }

        if (useLibretro) {
            fetchLibretroBoxArt(context, rom, key, forceRefresh)?.let { return@withContext it }
        }
        if (useRa) {
            fetchRaBoxArt(context, rom, key, forceRefresh)?.let { return@withContext it }
            fetchLibretroBoxArt(context, rom, key, forceRefresh)?.let { return@withContext it }
        }
        null
    }

    private fun extractPreferredRegionsForRom(rom: RomEntry): List<String> {
        val extracted = SgwVersionMatcher.extractRegionsFromRom(rom.gameCode, rom.fileName, rom.displayTitle)
        val mappedExtracted = mapRegionsToLibretro(extracted)
        if (mappedExtracted.isNotEmpty()) {
            return mappedExtracted
        }
        val fromRomField = mapRegionsToLibretro(listOf(rom.region))
        return fromRomField.filter { it != "WORLD" }
    }

    private suspend fun fetchLibretroBoxArt(
        context: Context,
        rom: RomEntry,
        key: String,
        forceRefresh: Boolean,
    ): String? {
        if (!forceRefresh) {
            val lastFail = failedLibretro[key]
            if (lastFail != null && (System.currentTimeMillis() - lastFail) < 2L * 60 * 1000) {
                return null
            }
        }

        val systemsToTry = systemsWithFallback(rom.consoleSystem)
        val preferredRegions = extractPreferredRegionsForRom(rom)
        val candidates = buildCandidates(rom, preferredRegions)
        val outFile = File(libretroCacheDir(context), "$key.png")

        for (sys in systemsToTry) {
            val entries = ensureIndex(context, sys, forceRefresh)
            if (entries.isNotEmpty()) {
                val match = findBestMatch(candidates, sys, entries, preferredRegions)
                if (match != null) {
                    for (folder in listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")) {
                        for (url in buildImageUrls(sys, match.fileName, folder)) {
                            val saved = downloadImageToFile(url, outFile)
                            if (saved != null) return saved
                        }
                    }
                }
            }
        }

        for (sys in systemsToTry) {
            for (folder in listOf("Named_Boxarts", "Named_Titles")) {
                for (name in directProbeNames(rom, preferredRegions)) {
                    val sanitized = sanitizeLibretroFileName(name)
                    for (url in buildImageUrls(sys, "$sanitized.png", folder)) {
                        val saved = downloadImageToFile(url, outFile)
                        if (saved != null) return saved
                    }
                }
            }
        }

        failedLibretro[key] = System.currentTimeMillis()
        return null
    }

    private suspend fun fetchRaBoxArt(
        context: Context,
        rom: RomEntry,
        key: String,
        forceRefresh: Boolean,
    ): String? {
        if (!forceRefresh) {
            val lastFail = failedRa[key]
            if (lastFail != null && (System.currentTimeMillis() - lastFail) < 5L * 60 * 1000) {
                return null
            }
        }
        val hash = rom.md5.trim().lowercase(Locale.ROOT)
        if (hash.length != 32) return null

        val outFile = File(raCacheDir(context), "$key.png")
        val artUrl = RetroAchievementsClient.resolveGameBoxArtUrl(context, hash) ?: run {
            failedRa[key] = System.currentTimeMillis()
            return null
        }
        val saved = downloadImageToFile(artUrl, outFile)
        if (saved == null) {
            failedRa[key] = System.currentTimeMillis()
        }
        return saved
    }

    private suspend fun ensureIndex(
        context: Context,
        system: ConsoleSystem,
        forceRefresh: Boolean,
    ): List<IndexEntry> {
        if (!forceRefresh) {
            indexCache[system]?.let { if (it.isNotEmpty()) return it }
        }
        val mutex = indexMutexes[system] ?: return emptyList()
        return mutex.withLock {
            if (!forceRefresh) {
                indexCache[system]?.let { if (it.isNotEmpty()) return@withLock it }
            }

            val liveFile = downloadedIndexFile(context, system)
            if (forceRefresh) {
                fetchGithubTreeIndex(system)?.let { txt ->
                    runCatching { liveFile.writeText(txt) }
                    return@withLock parseIndex(system, txt)
                }
            }

            val assetText = runCatching {
                context.assets.open(assetNameFor(system)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.onFailure { Log.w(TAG, "Bundled index missing for $system: ${it.message}") }.getOrNull()

            val liveText = if (liveFile.isFile && liveFile.length() > 1024L) {
                runCatching { liveFile.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
            } else null

            if (!assetText.isNullOrBlank() && (liveText == null || assetText.length >= liveText.length)) {
                return@withLock parseIndex(system, assetText)
            }
            if (!liveText.isNullOrBlank()) {
                return@withLock parseIndex(system, liveText)
            }

            fetchGithubTreeIndex(system)?.let { txt ->
                runCatching { liveFile.writeText(txt) }
                return@withLock parseIndex(system, txt)
            }

            emptyList()
        }
    }

    private fun fetchGithubTreeIndex(system: ConsoleSystem): String? {
        val repo = repoNameFor(system)
        val url = "https://api.github.com/repos/libretro-thumbnails/$repo/git/trees/master?recursive=1"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                val arr = JSONObject(body).optJSONArray("tree") ?: return@use null
                val names = ArrayList<String>(arr.length() / 2)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val p = obj.optString("path")
                    if (p.startsWith("Named_Boxarts/") && p.endsWith(".png")) {
                        names.add(p.removePrefix("Named_Boxarts/"))
                    }
                }
                val minCount = 1
                if (names.size < minCount) null else names.sorted().joinToString("\n")
            }
        }.onFailure { Log.w(TAG, "GitHub tree fetch failed for $system: ${it.message}") }.getOrNull()
    }

    private fun parseIndex(system: ConsoleSystem, raw: String): List<IndexEntry> {
        val exactMulti = HashMap<String, MutableList<IndexEntry>>(4096)
        val entries = ArrayList<IndexEntry>(4096)
        val parenGroupRegex = Regex("""\(([^)]+)\)""")

        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            val fileName = if (trimmed.endsWith(".png", ignoreCase = true)) trimmed else "$trimmed.png"

            val regionTags = LinkedHashSet<String>()
            for (m in parenGroupRegex.findAll(fileName)) {
                val inner = m.groupValues[1]
                for (token in inner.split(Regex("""[,/]+"""))) {
                    when (token.trim().uppercase(Locale.ROOT)) {
                        "USA" -> regionTags.add("USA")
                        "EUROPE" -> regionTags.add("EUROPE")
                        "JAPAN" -> regionTags.add("JAPAN")
                        "AUSTRALIA" -> regionTags.add("AUSTRALIA")
                        "WORLD" -> regionTags.add("WORLD")
                    }
                }
            }

            val regionScore = when {
                fileName.contains("(USA, Europe", ignoreCase = true) -> 5
                "USA" in regionTags -> 4
                "WORLD" in regionTags -> 3
                "EUROPE" in regionTags -> 2
                "AUSTRALIA" in regionTags -> 2
                "JAPAN" in regionTags -> 1
                else -> 0
            }
            val isSecondary = fileName.contains("(Virtual Console", ignoreCase = true) ||
                fileName.contains("(Beta", ignoreCase = true) ||
                fileName.contains("(Proto", ignoreCase = true) ||
                fileName.contains("(Sample", ignoreCase = true) ||
                fileName.contains("(Demo", ignoreCase = true)

            val clean = fileName.removeSuffix(".png").substringBefore(" (").substringBefore(" [")
            val norm = normalize(clean)
            if (norm.isNotEmpty()) {
                val toks = norm.split(' ').filter { it.isNotEmpty() }.toSet()
                val entry = IndexEntry(
                    fileName = fileName,
                    normalized = norm,
                    tokens = toks,
                    regionScore = regionScore,
                    regionTags = regionTags,
                    isSecondaryRelease = isSecondary,
                )
                entries.add(entry)
                exactMulti.getOrPut(norm) { ArrayList(2) }.add(entry)
            }
        }

        exactIndexMultiMap[system] = exactMulti
        indexCache[system] = entries
        return entries
    }

    private fun regionMatchRank(entry: IndexEntry, preferredRegions: List<String>): Int {
        if (preferredRegions.isEmpty()) return 0
        if ("RUSSIA" in preferredRegions &&
            preferredRegions.none { it == "USA" || it == "EUROPE" || it == "JAPAN" || it == "AUSTRALIA" }
        ) {
            return when {
                "USA" in entry.regionTags -> 3
                "EUROPE" in entry.regionTags -> 2
                "WORLD" in entry.regionTags -> 1
                else -> 0
            }
        }
        val primary = preferredRegions.first()
        return when {
            entry.regionTags.size == 1 && entry.regionTags.first() == primary -> 5
            preferredRegions.all { it in entry.regionTags } -> 4
            entry.regionTags.any { it in preferredRegions } -> 3
            "WORLD" in entry.regionTags -> 2
            "WORLD" in preferredRegions -> 1
            else -> 0
        }
    }

    private fun compareEntriesByRegion(a: IndexEntry, b: IndexEntry, preferredRegions: List<String>): Int {
        val rankCmp = regionMatchRank(a, preferredRegions).compareTo(regionMatchRank(b, preferredRegions))
        if (rankCmp != 0) return rankCmp
        val primaryReleaseCmp = (!a.isSecondaryRelease).compareTo(!b.isSecondaryRelease)
        if (primaryReleaseCmp != 0) return primaryReleaseCmp
        return a.regionScore.compareTo(b.regionScore)
    }

    private fun findBestMatch(
        candidates: List<String>,
        system: ConsoleSystem,
        entries: List<IndexEntry>,
        preferredRegions: List<String> = emptyList(),
    ): IndexEntry? {
        val exactMap = exactIndexMultiMap[system] ?: emptyMap()

        // Pass 1: O(1) exact normalized title lookup ranking strictly by regionMatchRank first, then regionScore
        for (c in candidates) {
            val norm = normalize(c)
            if (norm.isEmpty()) continue
            val variants = exactMap[norm]
            if (!variants.isNullOrEmpty()) {
                return variants.maxWithOrNull { a, b -> compareEntriesByRegion(a, b, preferredRegions) }
            }
        }

        // Pass 2: Token Jaccard + containment fuzzy scoring (threshold >= 0.58)
        var best: IndexEntry? = null
        var bestComposite = 0.0
        var bestTitleScore = 0.0
        for (c in candidates) {
            val norm = normalize(c)
            if (norm.length < 2) continue
            val tokens = norm.split(' ').filter { it.isNotEmpty() }.toSet()
            if (tokens.isEmpty()) continue
            for (e in entries) {
                if (e.tokens.isEmpty()) continue
                val inter = tokens.intersect(e.tokens).size.toDouble()
                if (inter == 0.0) continue
                val union = tokens.union(e.tokens).size.toDouble()
                val jaccard = inter / union
                val contain = inter / minOf(tokens.size, e.tokens.size).toDouble()
                var titleScore = jaccard * 0.72 + contain * 0.28
                if (e.normalized.startsWith(norm) || norm.startsWith(e.normalized)) {
                    titleScore += 0.08
                }
                val regRank = regionMatchRank(e, preferredRegions)
                val composite = titleScore +
                    regRank * 0.05 +
                    (if (!e.isSecondaryRelease) 0.01 else 0.0) +
                    e.regionScore * 0.002

                if (composite > bestComposite) {
                    bestComposite = composite
                    bestTitleScore = titleScore
                    best = e
                }
            }
        }
        return if (bestTitleScore >= FUZZY_MATCH_THRESHOLD) best else null
    }

    private suspend fun downloadImageToFile(
        url: String,
        outFile: File,
        httpClientOverride: OkHttpClient? = null,
    ): String? {
        val parent = outFile.parentFile ?: return null
        parent.mkdirs()
        val host = runCatching { URI(url).host.orEmpty().lowercase(Locale.ROOT) }.getOrDefault("")
        val ua = if (host == "retroachievements.org" || host.endsWith(".retroachievements.org")) {
            RetroAchievementsClient.buildUserAgent()
        } else {
            USER_AGENT
        }
        val activeClient = httpClientOverride ?: if (
            host == "stormgamesworld.ru" || host.endsWith(".stormgamesworld.ru")
        ) {
            SgwApiClient.imageHttpClient
        } else {
            client
        }

        for (attempt in 0 until 3) {
            if (attempt > 0) {
                delay(150L * attempt)
            }
            val tmpFile = File(parent, "${outFile.name}.tmp_${System.nanoTime()}")
            var shouldRetry = false
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", ua)
                    .build()
                activeClient.newCall(req).execute().use { resp ->
                    val code = resp.code
                    if (!resp.isSuccessful) {
                        shouldRetry = code == 408 || code == 429 || code in 500..599
                        return@use
                    }
                    val bytes = resp.body?.bytes() ?: return@use
                    if (!isValidImageBytes(bytes)) return@use
                    FileOutputStream(tmpFile, false).use {
                        it.write(bytes)
                        it.flush()
                    }
                    if (outFile.exists() && !outFile.delete()) {
                        return@use
                    }
                    if (!tmpFile.renameTo(outFile)) {
                        tmpFile.copyTo(outFile, overwrite = true)
                    }
                    if (outFile.isFile && outFile.length() > 128L) {
                        return outFile.absolutePath
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                shouldRetry = true
            } finally {
                if (tmpFile.exists()) {
                    runCatching { tmpFile.delete() }
                }
            }
            if (!shouldRetry) {
                break
            }
        }
        return null
    }

    private fun isValidImageBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 256) return false
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val isWebp = bytes[0] == 0x52.toByte() && bytes[1] == 0x49.toByte() &&
            bytes[2] == 0x46.toByte() && bytes[3] == 0x46.toByte()
        return isPng || isJpg || isWebp
    }

    private val arcadeShortNameAliases: Map<String, String> = mapOf(
        "vivdolls" to "Vivid Dolls",
        "twcup98" to "Tecmo World Cup '98",
        "mtetrisc" to "Magical Tetris Challenge",
        "starsldr" to "Star Soldier",
    )

    private val japanRomajiAliases: Map<String, List<String>> = mapOf(
        "golden sun" to listOf("ougon no taiyou hirakareshi fuuin"),
        "golden sun the lost age" to listOf("ougon no taiyou ushinawareshi toki"),
        "final fantasy tactics advance" to listOf("final fantasy tactics advance"),
        "fire emblem" to listOf("fire emblem rekka no ken"),
        "fire emblem the blazing blade" to listOf("fire emblem rekka no ken"),
        "fire emblem the binding blade" to listOf("fire emblem fuuin no tsurugi"),
        "fire emblem the sacred stones" to listOf("fire emblem seima no kouseki"),
        "the legend of zelda the minish cap" to listOf("zelda no densetsu fushigi no boushi"),
        "legend of zelda the the minish cap" to listOf("zelda no densetsu fushigi no boushi"),
        "the legend of zelda links awakening dx" to listOf("zelda no densetsu yume o miru shima dx"),
        "legend of zelda the links awakening dx" to listOf("zelda no densetsu yume o miru shima dx"),
        "the legend of zelda oracle of seasons" to listOf("zelda no densetsu fushigi no ki no mi daichi no shou"),
        "the legend of zelda oracle of ages" to listOf("zelda no densetsu fushigi no ki no mi jikuu no shou"),
        "castlevania aria of sorrow" to listOf("castlevania akatsuki no minuet"),
        "castlevania harmony of dissonance" to listOf("castlevania byakuya no concerto"),
        "castlevania circle of the moon" to listOf("akumajou dracula circle of the moon"),
        "advance wars" to listOf("game boy wars advance 1 2"),
        "advance wars 2 black hole rising" to listOf("game boy wars advance 1 2"),
        "mario and luigi superstar saga" to listOf("mario and luigi rpg"),
        "mario kart super circuit" to listOf("mario kart advance"),
        "kirby nightmare in dream land" to listOf("hoshi no kirby yume no izumi deluxe"),
        "kirby and the amazing mirror" to listOf("hoshi no kirby kagami no daimeikyuu"),
        "tactics ogre the knight of lodis" to listOf("tactics ogre gaiden the knight of lodis"),
        "mega man battle network" to listOf("battle network rockman exe"),
        "mega man zero" to listOf("rockman zero"),
        "mega man zero 2" to listOf("rockman zero 2"),
        "mega man zero 3" to listOf("rockman zero 3"),
        "mega man zero 4" to listOf("rockman zero 4"),
        "pokemon red" to listOf("pocket monsters aka"),
        "pokemon blue" to listOf("pocket monsters ao"),
        "pokemon yellow" to listOf("pocket monsters pikachu"),
        "pokemon gold" to listOf("pocket monsters kin"),
        "pokemon silver" to listOf("pocket monsters gin"),
    )

    private fun buildSgwTitleVariants(
        title: String,
        preferredRegions: List<String> = emptyList(),
    ): List<String> {
        val raw = title.trim()
        if (raw.isEmpty()) return emptyList()
        val stripped = raw
            .replace(Regex("""\[[^\]]*\]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace("_", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val res = LinkedHashSet<String>()
        if ("JAPAN" in preferredRegions) {
            val lookupKeys = listOf(normalize(stripped), normalize(raw)).filter { it.isNotBlank() }.distinct()
            for (key in lookupKeys) {
                japanRomajiAliases[key]?.forEach(res::add)
            }
        }
        if (stripped.isNotBlank()) {
            res.add(stripped)
            if (stripped.startsWith("The ", ignoreCase = true)) {
                val tail = stripped.drop(4)
                val colonIdx = tail.indexOf(':')
                if (colonIdx > 0) {
                    val mainPart = tail.substring(0, colonIdx).trim()
                    val subPart = tail.substring(colonIdx + 1).trim()
                    res.add("$mainPart, The - $subPart")
                }
                res.add("$tail, The")
            }
            if (stripped.contains(":")) {
                res.add(stripped.replace(": ", " - ").replace(":", " -"))
            }
            if (stripped.contains(" - ")) {
                res.add(stripped.substringBefore(" - ").trim())
            }
            val noVer = stripped.replace(
                Regex("""\b(v\d[\d.]*|rev\s*\d+|rus|eng|mod|m\.\s*rus|hack|patched|nes|fds|famicom|dendy)\b""", RegexOption.IGNORE_CASE),
                " ",
            ).replace(Regex("""\s+"""), " ").trim()
            if (noVer.isNotBlank()) res.add(noVer)
        }
        res.add(raw)
        if (raw.contains(":")) {
            res.add(raw.replace(": ", " - ").replace(":", " -"))
        }
        return res.filter { it.isNotBlank() }
    }

    private fun buildCandidates(
        rom: RomEntry,
        preferredRegions: List<String> = emptyList(),
    ): List<String> {
        val raw = rom.fileName.substringBeforeLast('.')
        val res = LinkedHashSet<String>()
        arcadeShortNameAliases[raw.trim().lowercase(Locale.ROOT)]?.let { alias ->
            res.addAll(buildSgwTitleVariants(alias, preferredRegions))
        }
        res.addAll(buildSgwTitleVariants(raw, preferredRegions))
        if (rom.internalTitle.isNotBlank() && rom.internalTitle.length >= 3) {
            res.add(rom.internalTitle.trim())
        }
        return res.toList()
    }

    private fun directProbeNames(rom: RomEntry, preferredRegions: List<String>): List<String> {
        val raw = rom.fileName.substringBeforeLast('.').trim()
        val clean = raw.replace(Regex("""\[[^\]]*\]"""), " ")
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .replace(":", " -")
        val out = LinkedHashSet<String>()
        out.add(raw)
        for (reg in preferredRegions) {
            when (reg) {
                "USA" -> {
                    out.add("$clean (USA)")
                    out.add("$clean (USA, Europe)")
                }
                "EUROPE" -> out.add("$clean (Europe)")
                "JAPAN" -> out.add("$clean (Japan)")
                "AUSTRALIA" -> out.add("$clean (Australia)")
                "WORLD" -> out.add("$clean (World)")
            }
        }
        out.add("$clean (USA, Europe)")
        out.add("$clean (USA)")
        out.add("$clean (Europe)")
        out.add("$clean (World)")
        out.add("$clean (Japan)")
        return out.filter { it.isNotBlank() }
    }

    private fun sanitizeLibretroFileName(name: String): String {
        val sb = StringBuilder(name.length)
        for (c in name) {
            sb.append(if (c in "&*/:`<>?\\|") '_' else c)
        }
        return sb.toString().trim()
    }

    private fun sha1Hex24(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("""\p{M}+"""), "")
            .lowercase(Locale.ROOT)
            .replace("&", " and ")
            .replace("'", "")
            .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
            .replace(Regex("""\b(19\d\d|20\d\d)\b"""), " ")
            .replace(Regex("""\biii\b"""), "3")
            .replace(Regex("""\bii\b"""), "2")
            .replace(Regex("""\biv\b"""), "4")
            .replace(Regex("""\bvi\b"""), "6")
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
            .replace(Regex("""\s+"""), " ")
    }
}
