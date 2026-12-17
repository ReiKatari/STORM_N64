package com.stormn64.emulator.sgw

import android.content.Context
import com.stormn64.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore
import java.io.File
import java.util.Locale

data class SgwStreamProgress(
    val title: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
)

object SgwDirectPlayManager {
    const val MAX_STREAM_CACHE_BYTES: Long = 1024L * 1024L * 1024L
    private const val STREAM_CACHE_DIR = "sgw_stream_cache"

    private fun SgwPlatform.toNativePlatform(): Int = when (this) {
        SgwPlatform.N64 -> NativeCore.PLATFORM_N64
        SgwPlatform.N64DD -> NativeCore.PLATFORM_N64DD
        SgwPlatform.IQUE -> NativeCore.PLATFORM_IQUE
        SgwPlatform.ALECK64 -> NativeCore.PLATFORM_ALECK64
    }

    private fun defaultExtensionFor(platform: SgwPlatform): String = when (platform) {
        SgwPlatform.N64DD -> "ndd"
        else -> "z64"
    }

    private fun buildCloudFileName(entry: SgwGameEntry): String {
        val explicit = entry.fileName?.trim()?.takeIf { it.isNotBlank() }
        if (explicit != null) {
            val ext = explicit.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext in setOf("z64", "n64", "v64", "ndd", "d64", "wad", "cmd")) {
                return explicit
            }
        }
        val safeTitle = entry.title.replace(Regex("""[\\/:*?"<>|]"""), " ").replace(Regex("""\s+"""), " ").trim()
            .ifBlank { "game_${entry.id}" }
        val regTag = entry.regions.firstOrNull()?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val transTag = if (SgwVersionMatcher.isTranslatedCatalogEntry(entry)) " [T-Rus]" else ""
        return "$safeTitle$regTag$transTag.${defaultExtensionFor(entry.platform)}"
    }

    private fun parseHexCrc(raw: String?): Long {
        val clean = raw?.trim()?.removePrefix("0x")?.removePrefix("0X").orEmpty()
        if (clean.isBlank()) return 0L
        return clean.toLongOrNull(16) ?: 0L
    }

    fun mergeWithCloudEntries(
        localRoms: List<RomEntry>,
        snapshot: SgwCatalogSnapshot,
        installedMetaByUri: Map<String, SgwInstalledMeta>,
        enabled: Boolean,
    ): List<RomEntry> {
        val cleanLocal = localRoms.filterNot { it.isCloudSgw }
        if (!enabled) return cleanLocal

        val combined = (snapshot.allMainGames + snapshot.translations)
            .filter { it.downloadUrl.isNotBlank() }
            .distinctBy { entry ->
                val tr = SgwVersionMatcher.isTranslatedCatalogEntry(entry)
                Triple(entry.platform, if (entry.id > 0) entry.id else entry.normalizedTitle, if (tr) (entry.translationReleaseId ?: -1) else 0)
            }
        if (combined.isEmpty()) return cleanLocal

        val projected = ArrayList<RomEntry>(combined.size)
        for (entry in combined) {
            val status = SgwVersionMatcher.evaluateEntryStatus(entry, cleanLocal, installedMetaByUri, snapshot.updates)
            if (status != SgwEntryStatus.NOT_INSTALLED) continue

            val relId = entry.translationReleaseId ?: 0
            val nativePlat = entry.platform.toNativePlatform()
            val uriStr = "sgw://${entry.platform.name.lowercase(Locale.ROOT)}/${entry.id}/$relId"
            val fName = buildCloudFileName(entry)
            val region = entry.regions.firstOrNull()?.takeIf { it.isNotBlank() } ?: "WW"
            val versionStr = entry.translationVersion?.takeIf { it.isNotBlank() } ?: entry.version
            val hwFlags = when (entry.platform) {
                SgwPlatform.N64DD -> NativeCore.HW_64DD
                SgwPlatform.IQUE -> NativeCore.HW_IQUE
                SgwPlatform.ALECK64 -> NativeCore.HW_ALECK64
                else -> 0
            }
            projected.add(
                RomEntry(
                    uriString = uriStr,
                    fileName = fName,
                    internalTitle = entry.title,
                    platform = nativePlat,
                    gameCode = entry.serialId?.takeIf { it.isNotBlank() } ?: entry.codeName.orEmpty(),
                    region = region,
                    crc32 = parseHexCrc(entry.crc),
                    md5 = entry.md5?.trim()?.lowercase(Locale.ROOT).orEmpty(),
                    romSize = entry.fileSizeBytes,
                    hwFlags = hwFlags,
                    isCloudSgw = true,
                    sgwGameId = entry.id,
                    sgwReleaseId = relId,
                    sgwDownloadUrl = entry.downloadUrl,
                    sgwFallbackUrls = (entry.fallbackDownloadUrls + listOfNotNull(entry.fallbackDownloadUrl)).distinct(),
                    sgwCoverUrl = entry.coverUrl,
                    sgwIsStormTeam = entry.isStormTeam,
                    sgwTranslator = entry.translatorTeam.orEmpty(),
                    sgwVersion = versionStr,
                ),
            )
        }
        return cleanLocal + projected
    }

    fun streamCacheRoot(context: Context): File =
        File(context.cacheDir, STREAM_CACHE_DIR).apply { mkdirs() }

    private fun gameSubdirName(rom: RomEntry): String =
        "${rom.platform}_${rom.sgwGameId}_${rom.sgwReleaseId}"

    fun getCachedPlayableFile(context: Context, rom: RomEntry): File? {
        if (!rom.isCloudSgw) return null
        val dir = File(streamCacheRoot(context), gameSubdirName(rom))
        if (!dir.isDirectory) return null
        val match = dir.listFiles()?.firstOrNull { f ->
            f.isFile && f.length() > 0L && !f.name.endsWith(".part", ignoreCase = true) && !f.name.startsWith(".")
        } ?: return null
        val now = System.currentTimeMillis()
        runCatching {
            match.setLastModified(now)
            dir.setLastModified(now)
        }
        return match
    }

    internal fun evictLruIfNeeded(
        cacheRoot: File,
        maxBytes: Long = MAX_STREAM_CACHE_BYTES,
        protectedDirName: String? = null,
    ) {
        if (!cacheRoot.isDirectory) return
        val subdirs = cacheRoot.listFiles()?.filter { it.isDirectory }.orEmpty()
        fun dirSize(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

        var totalBytes = subdirs.sumOf { dirSize(it) }
        if (totalBytes <= maxBytes) return

        val ordered = subdirs
            .filter { it.name != protectedDirName }
            .sortedBy { it.lastModified() }

        for (dir in ordered) {
            if (totalBytes <= maxBytes) break
            val sz = dirSize(dir)
            if (runCatching { dir.deleteRecursively() }.getOrDefault(false)) {
                totalBytes -= sz
            }
        }
    }

    suspend fun streamToLruCache(
        context: Context,
        rom: RomEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): File? = withContext(Dispatchers.IO) {
        if (!rom.isCloudSgw || rom.sgwDownloadUrl.isBlank()) return@withContext null
        getCachedPlayableFile(context, rom)?.let { cached ->
            onProgress(cached.length(), cached.length())
            return@withContext cached
        }

        val root = streamCacheRoot(context)
        val subName = gameSubdirName(rom)
        evictLruIfNeeded(root, MAX_STREAM_CACHE_BYTES, protectedDirName = subName)

        val gameDir = File(root, subName).apply { mkdirs() }
        val partFile = File(gameDir, "stream_download.part")
        val platform = SgwPlatform.fromNativePlatform(rom.platform)
        val entry = SgwGameEntry(
            id = rom.sgwGameId,
            title = rom.internalTitle.ifBlank { rom.displayTitle },
            normalizedTitle = SgwVersionMatcher.normalizeTitle(rom.displayTitle),
            platform = platform,
            version = rom.sgwVersion.ifBlank { "1.0" },
            releaseYear = null,
            fileSizeBytes = rom.romSize,
            coverUrl = rom.sgwCoverUrl,
            downloadUrl = rom.sgwDownloadUrl,
            fallbackDownloadUrl = rom.sgwFallbackUrls.firstOrNull(),
            sourceKind = if (rom.sgwReleaseId > 0) SgwSourceKind.TRANSLATION else SgwSourceKind.MAIN_CATALOG,
            hasTranslation = rom.sgwTranslator.isNotBlank() || rom.sgwReleaseId > 0,
            translatorTeam = rom.sgwTranslator.takeIf { it.isNotBlank() },
            translationReleaseId = rom.sgwReleaseId.takeIf { it > 0 },
            isStormTeam = rom.sgwIsStormTeam,
            regions = listOf(rom.region),
            fallbackDownloadUrls = rom.sgwFallbackUrls,
            fileName = rom.fileName,
        )

        val outcome = SgwApiClient.downloadWithResume(
            entry = entry,
            partFile = partFile,
            onProgress = onProgress,
            isCancelled = isCancelled,
        )
        if (!outcome.success || !partFile.isFile || partFile.length() <= 0L) {
            runCatching { partFile.delete() }
            return@withContext null
        }

        val prepared = runCatching {
            RomReplacementStorageHelper.prepareRomPayload(
                partFile = partFile,
                suggestedName = outcome.suggestedFileName ?: rom.fileName,
                entry = entry,
            )
        }.getOrNull() ?: return@withContext null

        val payloadFile = prepared.first
        val targetName = prepared.second.ifBlank { rom.fileName }.replace(Regex("""[\\/:*?"<>|]"""), "_")
        val finalFile = File(gameDir, targetName)
        val moved = if (payloadFile.absolutePath == partFile.absolutePath) {
            partFile.renameTo(finalFile) || run {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
                true
            }
        } else {
            val copied = runCatching { payloadFile.copyTo(finalFile, overwrite = true); true }.getOrDefault(false)
            runCatching { payloadFile.delete() }
            runCatching { partFile.delete() }
            copied
        }

        if (!moved || !finalFile.isFile || finalFile.length() <= 0L) {
            runCatching { finalFile.delete() }
            return@withContext null
        }

        val now = System.currentTimeMillis()
        runCatching {
            finalFile.setLastModified(now)
            gameDir.setLastModified(now)
        }
        evictLruIfNeeded(root, MAX_STREAM_CACHE_BYTES, protectedDirName = subName)
        finalFile
    }
}
