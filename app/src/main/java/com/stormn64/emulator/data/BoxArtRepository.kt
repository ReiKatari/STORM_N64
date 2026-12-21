package com.stormn64.emulator.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.sgw.SgwApiClient
import com.stormn64.emulator.sgw.SgwCatalogRepository
import com.stormn64.emulator.sgw.SgwGameEntry
import com.stormn64.emulator.sgw.SgwPlatform
import com.stormn64.emulator.sgw.SgwVersionMatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Dual-source boxart repository (STORM DS parity):
 * 1. Libretro Thumbnails via bundled offline index + direct Libretro CDN lookup
 *    (Nintendo 64 / Nintendo 64DD / iQue Player / Seta Aleck 64)
 *    with raw.githubusercontent.com + thumbnails.libretro.com + cdn.jsdelivr.net mirrors.
 * 2. RetroAchievements official boxart / title art via independent toggle.
 * 3. Custom user-selected cover image.
 */
object BoxArtRepository {

    private const val REPO_N64 = "Nintendo_-_Nintendo_64"
    private const val REPO_N64DD = "Nintendo_-_Nintendo_64DD"
    private const val REPO_MAME = "MAME"

    private val sgwDownloadSemaphore = Semaphore(6)
    private val inFlightFetches = ConcurrentHashMap<String, CompletableDeferred<String?>>()
    private val failedLibretro = ConcurrentHashMap<String, Long>()
    private val failedRa = ConcurrentHashMap<String, Long>()
    private val failedSgwFallback = ConcurrentHashMap<String, Long>()

    private fun libretroCacheDir(context: Context): File =
        File(context.filesDir, "boxart").apply { mkdirs() }

    private fun sgwCoverCacheDir(context: Context): File =
        File(context.cacheDir, "sgw_covers").apply { mkdirs() }

    private fun raCacheDir(context: Context): File =
        File(context.filesDir, "ra_boxart").apply { mkdirs() }

    private fun customDir(context: Context): File =
        File(StormUserStorage.resolveSubdir(context, "covers"), "custom").apply { mkdirs() }

    private fun coverKey(rom: RomEntry): String {
        val base = rom.md5.ifBlank { rom.crc32.toString(16) }.ifBlank { rom.fileName.hashCode().toString() }
        return "${rom.consoleSystem.name.lowercase()}_${base.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"
    }

    private fun repoNameFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.N64DD -> REPO_N64DD
        ConsoleSystem.ALECK64 -> REPO_MAME
        ConsoleSystem.N64, ConsoleSystem.IQUE -> REPO_N64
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
                    "CN", "CHN", "CHINA" -> out.add("CHINA")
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
        if (validExplicit != null) return@withContext validExplicit

        val normalizedRegions = mapRegionsToLibretro(regions)
        val candidates = BoxArtIndexAndFetcher.buildSgwTitleVariants(title, normalizedRegions)
        if (candidates.isEmpty()) return@withContext null

        for (sys in systemsWithFallback(platform)) {
            val entries = BoxArtIndexAndFetcher.ensureIndex(context, sys)
            if (entries.isEmpty()) continue
            val match = BoxArtIndexAndFetcher.findBestMatch(candidates, sys, entries, normalizedRegions)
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
        val normTitle = BoxArtIndexAndFetcher.normalize(title)
        val rawCacheKey = "${platform.name}_${normalizedRegions.joinToString("-")}_$normTitle"
        val hash = BoxArtIndexAndFetcher.sha1Hex24(rawCacheKey)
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
                if (BoxArtIndexAndFetcher.downloadImageToFile(validExplicit, outFile, httpClientOverride = SgwApiClient.imageHttpClient) != null) {
                    return@withPermit outFile
                }
            }

            val candidates = BoxArtIndexAndFetcher.buildSgwTitleVariants(title, normalizedRegions)
            if (candidates.isEmpty()) return@withPermit null

            val folders = listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")
            for (sys in systemsWithFallback(platform)) {
                val entries = BoxArtIndexAndFetcher.ensureIndex(context, sys)
                if (entries.isEmpty()) continue
                val match = BoxArtIndexAndFetcher.findBestMatch(candidates, sys, entries, normalizedRegions)
                if (match != null) {
                    for (folder in folders) {
                        for (url in buildImageUrls(sys, match.fileName, folder)) {
                            if (BoxArtIndexAndFetcher.downloadImageToFile(url, outFile) != null) {
                                return@withPermit outFile
                            }
                        }
                    }
                }
            }
            val cleanBase = BoxArtIndexAndFetcher.sanitizeLibretroFileName(candidates.first())
            val probeNames = buildProbeNames(cleanBase, normalizedRegions)
            for (sys in systemsWithFallback(platform)) {
                for (name in probeNames) {
                    for (url in buildImageUrls(sys, name, "Named_Boxarts")) {
                        if (BoxArtIndexAndFetcher.downloadImageToFile(url, outFile) != null) {
                            return@withPermit outFile
                        }
                    }
                }
            }
            null
        }
    }

    private fun buildProbeNames(cleanBase: String, regions: List<String>): List<String> = buildList {
        for (r in regions) {
            when (r) {
                "USA" -> { add("$cleanBase (USA).png"); add("$cleanBase (USA, Europe).png") }
                "EUROPE" -> add("$cleanBase (Europe).png")
                "JAPAN" -> add("$cleanBase (Japan).png")
                "AUSTRALIA" -> add("$cleanBase (Australia).png")
                "WORLD" -> add("$cleanBase (World).png")
                "CHINA" -> add("$cleanBase (China).png")
            }
        }
        add("$cleanBase (USA, Europe).png")
        add("$cleanBase (USA).png")
        add("$cleanBase (Europe).png")
        add("$cleanBase (World).png")
        add("$cleanBase (Japan).png")
    }.distinct()

    private fun systemsWithFallback(platform: ConsoleSystem): List<ConsoleSystem> = when (platform) {
        ConsoleSystem.N64DD -> listOf(ConsoleSystem.N64DD, ConsoleSystem.N64)
        ConsoleSystem.IQUE -> listOf(ConsoleSystem.IQUE, ConsoleSystem.N64)
        ConsoleSystem.ALECK64 -> listOf(ConsoleSystem.ALECK64, ConsoleSystem.N64)
        ConsoleSystem.N64 -> listOf(ConsoleSystem.N64, ConsoleSystem.N64DD)
    }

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
        val dir = customDir(context)
        val outFile = File(dir, "$key.png")
        val tmpFile = File(dir, "$key.tmp_${System.nanoTime()}")
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmpFile).use { output -> input.copyTo(output) }
                }
            } else {
                var sample = 1
                val maxDim = maxOf(srcW, srcH)
                while (maxDim / sample > 1024) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOpts)
                } ?: return@runCatching null
                val scaled = if (maxOf(decoded.width, decoded.height) > 1024) {
                    val ratio = 1024f / maxOf(decoded.width, decoded.height).toFloat()
                    val tw = (decoded.width * ratio).toInt().coerceAtLeast(1)
                    val th = (decoded.height * ratio).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(decoded, tw, th, true).also {
                        if (it !== decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }
                try {
                    FileOutputStream(tmpFile).use { output ->
                        scaled.compress(Bitmap.CompressFormat.PNG, 95, output)
                    }
                } finally {
                    if (!scaled.isRecycled) scaled.recycle()
                }
            }
            if (tmpFile.isFile && tmpFile.length() > 128L) {
                if (outFile.exists()) outFile.delete()
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
                outFile.absolutePath
            } else {
                null
            }
        }.also {
            if (tmpFile.exists()) runCatching { tmpFile.delete() }
        }.getOrNull()
    }

    fun clearAllCachedCovers(context: Context): Int {
        BoxArtIndexAndFetcher.clearNegativeCache()
        failedLibretro.clear()
        failedRa.clear()
        failedSgwFallback.clear()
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

    suspend fun fetchOrGetBoxArt(
        context: Context,
        rom: RomEntry,
        useLibretro: Boolean = true,
        useRa: Boolean = false,
        forceRefresh: Boolean = false,
    ): String? = withContext(Dispatchers.IO) {
        val key = coverKey(rom)
        if (rom.isCloudSgw) {
            if (!useLibretro && !useRa) return@withContext null
            return@withContext resolveCoverFileForSgw(
                context = context,
                title = rom.internalTitle.ifBlank { rom.displayTitle },
                platform = rom.consoleSystem,
                regions = listOf(rom.region),
                explicitCoverUrl = rom.sgwCoverUrl,
            )?.absolutePath
        }
        getCustomCoverPath(context, rom)?.let { return@withContext it }

        if (!useLibretro && !useRa) return@withContext null

        val fetchKey = "${key}_${if (useLibretro) 1 else 0}_${if (useRa) 1 else 0}"
        if (forceRefresh) {
            failedLibretro.remove(key)
            failedRa.remove(key)
            failedSgwFallback.remove(key)
        } else {
            getCachedBoxArtPath(context, rom, allowLibretro = useLibretro, allowRa = useRa)?.let {
                return@withContext it
            }
        }

        val mine = CompletableDeferred<String?>()
        val existing = inFlightFetches.putIfAbsent(fetchKey, mine)
        if (existing != null) {
            return@withContext existing.await()
        }

        try {
            val resolved: String? = when {
                useLibretro -> {
                    fetchLibretroBoxArt(context, rom, key, forceRefresh)
                        ?: (if (useRa) fetchRaBoxArt(context, rom, key, forceRefresh) else null)
                        ?: fetchSgwCoverFallback(context, rom, key, forceRefresh)
                }
                useRa -> {
                    fetchRaBoxArt(context, rom, key, forceRefresh)
                        ?: fetchSgwCoverFallback(context, rom, key, forceRefresh)
                }
                else -> null
            }
            mine.complete(resolved)
            resolved
        } catch (t: Throwable) {
            mine.complete(null)
            if (t is CancellationException) throw t
            null
        } finally {
            inFlightFetches.remove(fetchKey, mine)
        }
    }

    private fun extractPreferredRegionsForRom(rom: RomEntry): List<String> {
        val extracted = SgwVersionMatcher.extractRegionsFromRom(rom.gameCode, rom.fileName, rom.displayTitle)
        val mappedExtracted = mapRegionsToLibretro(extracted)
        if (mappedExtracted.isNotEmpty()) return mappedExtracted
        return mapRegionsToLibretro(listOf(rom.region)).filter { it != "WORLD" }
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
        val candidates = BoxArtIndexAndFetcher.buildCandidates(rom, preferredRegions)
        val outFile = File(libretroCacheDir(context), "$key.png")

        val folders = listOf("Named_Boxarts", "Named_Titles", "Named_Snaps")
        for (sys in systemsToTry) {
            val entries = BoxArtIndexAndFetcher.ensureIndex(context, sys)
            if (entries.isNotEmpty()) {
                val match = BoxArtIndexAndFetcher.findBestMatch(candidates, sys, entries, preferredRegions)
                if (match != null) {
                    for (folder in folders) {
                        for (url in buildImageUrls(sys, match.fileName, folder)) {
                            val saved = BoxArtIndexAndFetcher.downloadImageToFile(url, outFile)
                            if (saved != null) return saved
                        }
                    }
                }
            }
        }

        for (sys in systemsToTry) {
            val folderList = if (sys == ConsoleSystem.ALECK64) listOf("Named_Titles", "Named_Snaps", "Named_Boxarts") else listOf("Named_Boxarts")
            for (name in BoxArtIndexAndFetcher.directProbeNames(rom, preferredRegions).take(5)) {
                val sanitized = BoxArtIndexAndFetcher.sanitizeLibretroFileName(name)
                for (folder in folderList) {
                    for (url in buildImageUrls(sys, "$sanitized.png", folder)) {
                        val saved = BoxArtIndexAndFetcher.downloadImageToFile(url, outFile)
                        if (saved != null) return saved
                    }
                }
            }
        }

        failedLibretro[key] = System.currentTimeMillis()
        return null
    }

    private suspend fun fetchSgwCoverFallback(
        context: Context,
        rom: RomEntry,
        key: String,
        forceRefresh: Boolean,
    ): String? {
        if (!forceRefresh) {
            val lastFail = failedSgwFallback[key]
            if (lastFail != null && (System.currentTimeMillis() - lastFail) < 5L * 60 * 1000) {
                return null
            }
        }
        val snapshot = SgwCatalogRepository.ensureCatalogForCoverFallback()
        val allEntries = (snapshot.allMainGames + snapshot.translations)
            .filter { !it.coverUrl.isNullOrBlank() }
        if (allEntries.isEmpty()) return null

        val meta = N64Prefs.getSgwInstalledMeta()[rom.uriString]
        val romPlatform = SgwPlatform.fromNativePlatform(rom.platform)
        val compatible = allEntries.filter { it.platform == romPlatform || it.platform.matchesPlatform(romPlatform) }
        val pool = if (compatible.isNotEmpty()) compatible else allEntries

        var bestEntry: SgwGameEntry? = null
        if (meta != null && meta.gameId > 0) {
            bestEntry = pool.firstOrNull { it.id == meta.gameId }
        }
        if (bestEntry == null) {
            val romMd5 = rom.md5.trim().lowercase(Locale.ROOT)
            val romCrc = rom.crc32.takeIf { it != 0L }?.let { "%08x".format(it) }.orEmpty()
            if (romMd5.isNotBlank() || romCrc.isNotBlank()) {
                bestEntry = pool.firstOrNull { entry ->
                    (romMd5.isNotBlank() && entry.md5?.trim()?.lowercase(Locale.ROOT) == romMd5) ||
                        (romCrc.isNotBlank() && entry.crc?.trim()?.lowercase(Locale.ROOT)?.trimStart('0')?.padStart(8, '0') == romCrc)
                }
            }
        }
        if (bestEntry == null) {
            val titleKeys = listOf(
                rom.fileName,
                rom.displayTitle,
                rom.cleanTitleBeforeYear,
                rom.internalTitle,
            ).map { SgwVersionMatcher.normalizeTitle(it) }
                .filter { it.length >= 2 }
                .distinct()
            val preferredRegs = extractPreferredRegionsForRom(rom)
            val candidates = pool.filter { entry ->
                val eNorm = entry.normalizedTitle.ifBlank { SgwVersionMatcher.normalizeTitle(entry.title) }
                eNorm.isNotBlank() && titleKeys.any { it == eNorm }
            }
            bestEntry = if (candidates.size <= 1) {
                candidates.firstOrNull()
            } else {
                candidates.maxByOrNull { entry ->
                    val entryRegs = mapRegionsToLibretro(entry.regions)
                    val regScore = when {
                        preferredRegs.isNotEmpty() && entryRegs.any { it in preferredRegs } -> 10
                        "WORLD" in entryRegs -> 4
                        else -> 0
                    }
                    regScore + (if (entry.platform == romPlatform) 5 else 0)
                }
            }
        }

        val url = bestEntry?.coverUrl?.trim()?.takeIf { it.isNotBlank() } ?: run {
            failedSgwFallback[key] = System.currentTimeMillis()
            return null
        }
        val outFile = File(libretroCacheDir(context), "$key.png")
        val saved = BoxArtIndexAndFetcher.downloadImageToFile(url, outFile, httpClientOverride = SgwApiClient.imageHttpClient)
        if (saved == null) {
            failedSgwFallback[key] = System.currentTimeMillis()
        }
        return saved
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
        val saved = BoxArtIndexAndFetcher.downloadImageToFile(artUrl, outFile)
        if (saved == null) {
            failedRa[key] = System.currentTimeMillis()
        }
        return saved
    }

}
