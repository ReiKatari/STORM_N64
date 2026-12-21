package com.stormn64.emulator.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.documentfile.provider.DocumentFile
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.sgw.SgwDirectPlayManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object RomRepository {
    private const val HEADER_INSPECT_MAX_BYTES = 64 * 1024
    private const val DD_HEADER_INSPECT_MAX_BYTES = 288 * 1024
    private const val ACTIVE_ROMS_MAX_BYTES = 512L * 1024L * 1024L

    private val storageKeyCache = ConcurrentHashMap<String, String>()
    private val archiveFingerprints = ConcurrentHashMap<String, Long>()

    private val ROM_EXTENSIONS = setOf("z64", "n64", "v64", "ndd", "d64", "wad", "cmd", "app", "u3", "u1")
    private val CART_ROM_EXTENSIONS = setOf("z64", "n64", "v64")
    private val DD_DISK_EXTENSIONS = setOf("ndd", "d64")
    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")
    private val AUTO_DISCOVERY_SUBDIRS = listOf(
        "CONSOLES/Nintendo 64",
        "CONSOLES/Nintendo 64DD",
        "CONSOLES/Nintendo iQue Player",
        "ARCADES/Seta Aleck 64",
        "CONSOLES/Seta Aleck 64",
        "N64",
        "64DD",
        "iQue",
        "Aleck64",
    )
    private val VALID_PLATFORMS = setOf(
        NativeCore.PLATFORM_N64,
        NativeCore.PLATFORM_N64DD,
        NativeCore.PLATFORM_IQUE,
        NativeCore.PLATFORM_ALECK64,
    )

    fun getDefaultFallbackRomsDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "roms").apply { mkdirs() }

    fun hasLocalFallbackRoms(context: Context): Boolean {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (!dir.isDirectory) return false
        return dir.listFiles()?.any { f ->
            f.isFile && f.extension.lowercase(Locale.ROOT) in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS)
        } == true
    }

    fun getAutoDiscoveredDirs(): List<File> {
        val gamesRoots = buildList {
            add(File("/storage/emulated/0/GAMES"))
            runCatching { Environment.getExternalStorageDirectory() }.getOrNull()?.let { ext ->
                add(File(ext, "GAMES"))
            }
        }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

        val out = mutableListOf<File>()
        val seenPaths = HashSet<String>()
        for (root in gamesRoots) {
            if (!root.isDirectory || !root.canRead()) continue
            for (rel in AUTO_DISCOVERY_SUBDIRS) {
                val dir = File(root, rel)
                if (dir.isDirectory && dir.canRead()) {
                    val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                    if (seenPaths.add(key)) {
                        out.add(dir)
                    }
                }
            }
        }
        return out
    }

    fun hasAnyScanSource(context: Context): Boolean =
        N64Prefs.getRomFolders().isNotEmpty() ||
            hasLocalFallbackRoms(context) ||
            getAutoDiscoveredDirs().isNotEmpty()

    internal fun extractVolumePrefix(uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme == "file") {
            return uri.path
        }
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val treeOrDoc = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
                ?: runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
                ?: return null
            return treeOrDoc.substringBefore(':')
        }
        return uri.authority
    }

    internal fun belongsToUnreachableFolder(entryUriStr: String, unreachableFolders: List<String>): Boolean {
        for (folderStr in unreachableFolders) {
            if (folderStr.isBlank()) continue
            if (entryUriStr.startsWith("file:", ignoreCase = true) && folderStr.startsWith("file:", ignoreCase = true)) {
                val ePath = runCatching { File(java.net.URI(entryUriStr)).path }.getOrElse { entryUriStr.removePrefix("file://") }
                val fPath = runCatching { File(java.net.URI(folderStr)).path }.getOrElse { folderStr.removePrefix("file://") }
                val eNorm = ePath.replace('\\', '/')
                val fNorm = fPath.replace('\\', '/').trimEnd('/')
                if (eNorm == fNorm || eNorm.startsWith("$fNorm/")) return true
                continue
            }
            if (entryUriStr.startsWith("content://", ignoreCase = true) && folderStr.startsWith("content://", ignoreCase = true)) {
                if (entryUriStr.startsWith(folderStr)) return true
            }
        }
        val entryUri = runCatching { Uri.parse(entryUriStr) }.getOrNull() ?: return false
        for (folderStr in unreachableFolders) {
            val folderUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            if (entryUri.scheme == "file" && folderUri.scheme == "file") {
                val ePath = entryUri.path ?: continue
                val fPath = folderUri.path ?: continue
                if (ePath.startsWith(fPath.trimEnd('/') + "/") || ePath == fPath) return true
            } else if (entryUri.scheme == "content" && folderUri.scheme == "content") {
                if (entryUriStr.startsWith(folderStr)) return true
                if (entryUri.authority == folderUri.authority) {
                    val fTreeId = runCatching { DocumentsContract.getTreeDocumentId(folderUri) }.getOrNull()
                    val eDocId = runCatching { DocumentsContract.getDocumentId(entryUri) }.getOrNull()
                    if (fTreeId != null && eDocId != null) {
                        val fPrefix = fTreeId.trimEnd('/', ':')
                        if (eDocId == fTreeId || eDocId.startsWith("$fPrefix/") || eDocId.startsWith("$fPrefix:")) {
                            return true
                        }
                    } else {
                        val fVol = extractVolumePrefix(folderStr)
                        val eVol = extractVolumePrefix(entryUriStr)
                        if (fVol != null && eVol != null && fVol.equals(eVol, ignoreCase = true)) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }

    suspend fun scanFolders(context: Context, forceRescan: Boolean = false): List<RomEntry> = withContext(Dispatchers.IO) {
        val existingCached = N64Prefs.getCachedRoms()
        val existingByUri = existingCached.associateBy { it.uriString }
        val existingByStorageKey = existingCached.associateBy { getRomStorageKey(it) }
        val result = mutableListOf<RomEntry>()
        val folders = N64Prefs.getRomFolders()
        val scannedLocalDirKeys = HashSet<String>()
        val unreachableFolders = ArrayList<String>()

        for (folderStr in folders) {
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull()
            if (treeUri == null) {
                unreachableFolders.add(folderStr)
                continue
            }
            if (treeUri.scheme == "file") {
                val dir = treeUri.path?.let { File(it) }
                if (dir != null && dir.isDirectory && dir.canRead()) {
                    val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                    if (scannedLocalDirKeys.add(canonical)) {
                        scanLocalDir(context, dir, existingByUri, existingByStorageKey, result, depth = 0, forceRescan = forceRescan)
                    }
                } else {
                    unreachableFolders.add(folderStr)
                }
                continue
            }
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            if (rootDoc == null || !rootDoc.exists() || !rootDoc.isDirectory) {
                unreachableFolders.add(folderStr)
                continue
            }
            scanDocumentDir(
                context = context,
                dir = rootDoc,
                existingByUri = existingByUri,
                existingByStorageKey = existingByStorageKey,
                out = result,
                depth = 0,
                forceRescan = forceRescan,
            )
        }

        val fallbackDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (fallbackDir.isDirectory && fallbackDir.canRead()) {
            val canonical = runCatching { fallbackDir.canonicalPath }.getOrDefault(fallbackDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, fallbackDir, existingByUri, existingByStorageKey, result, depth = 0, forceRescan = forceRescan)
            }
        }

        for (autoDir in getAutoDiscoveredDirs()) {
            val canonical = runCatching { autoDir.canonicalPath }.getOrDefault(autoDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, autoDir, existingByUri, existingByStorageKey, result, depth = 0, forceRescan = forceRescan)
            }
        }

        if (unreachableFolders.isNotEmpty()) {
            val alreadyScannedUris = result.mapTo(HashSet(result.size)) { it.uriString }
            for (cached in existingCached) {
                if (cached.uriString !in alreadyScannedUris && belongsToUnreachableFolder(cached.uriString, unreachableFolders)) {
                    result.add(cached)
                }
            }
        }

        val seenUris = HashSet<String>(result.size)
        val seenPhysicalKeys = HashSet<String>(result.size)
        val deduped = ArrayList<RomEntry>(result.size)
        for (entry in result) {
            if (!seenUris.add(entry.uriString)) continue
            val physicalKey = resolvePhysicalPathKey(entry.uriString)
            if (physicalKey != null && !seenPhysicalKeys.add(physicalKey)) continue
            deduped.add(entry)
        }
        val paired = pair64DdDisksWithCarts(deduped)
        N64Prefs.saveCachedRoms(paired)
        paired
    }

    private fun pair64DdDisksWithCarts(entries: List<RomEntry>): List<RomEntry> {
        if (entries.none { it.platform == NativeCore.PLATFORM_N64DD }) return entries
        val cartsByParent = entries
            .filter {
                it.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT) in CART_ROM_EXTENSIONS
            }
            .groupBy { parentFolderKey(it.uriString) }

        return entries.map { entry ->
            if (entry.platform != NativeCore.PLATFORM_N64DD) {
                entry
            } else {
                val ext = entry.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (ext !in DD_DISK_EXTENSIONS) {
                    entry
                } else {
                    val siblingCarts = cartsByParent[parentFolderKey(entry.uriString)].orEmpty()
                    val bestCart = findMatching64DdCart(entry, siblingCarts)
                    if (bestCart != null && bestCart.uriString != entry.pairedCartUri) {
                        entry.copy(pairedCartUri = bestCart.uriString)
                    } else {
                        entry
                    }
                }
            }
        }
    }

    internal fun parentFolderKey(uriString: String): String {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
        if (uri != null && uri.scheme == "content") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            val treeId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
            val auth = uri.authority.orEmpty()
            if (!docId.isNullOrBlank()) {
                val parentPart = when {
                    '/' in docId -> docId.substringBeforeLast('/')
                    ':' in docId -> docId.substringBefore(':') + ":"
                    else -> treeId ?: docId
                }
                return "saf://$auth/$parentPart"
            }
            if (!treeId.isNullOrBlank()) return "saf://$auth/$treeId"
        }
        val decoded = Uri.decode(uriString)
        return decoded.substringBeforeLast('/', "")
    }

    internal fun findMatching64DdCart(disk: RomEntry, siblingCarts: List<RomEntry>): RomEntry? {
        if (siblingCarts.isEmpty()) return null
        val diskClean = normalize64DdPairStem(disk.fileName)
        if (diskClean.isBlank()) return null
        var bestCart: RomEntry? = null
        var bestScore = 0
        for (cart in siblingCarts) {
            val cartClean = normalize64DdPairStem(cart.fileName)
            if (cartClean.isBlank()) continue
            var score = when {
                diskClean == cartClean -> 100
                diskClean.startsWith(cartClean) || cartClean.startsWith(diskClean) -> 70
                else -> 0
            }
            if (score == 0) continue
            if (disk.region.equals(cart.region, ignoreCase = true)) score += 20
            if (score > bestScore) {
                bestScore = score
                bestCart = cart
            }
        }
        return bestCart
    }

    internal fun normalize64DdPairStem(fileName: String): String {
        return fileName.substringBeforeLast('.')
            .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
            .replace(Regex("""(?i)\b(expansion\s*kit|64dd|dd|disk|disc)\b"""), " ")
            .replace(Regex("""[^A-Za-z0-9]+"""), " ")
            .trim()
            .lowercase(Locale.ROOT)
    }

    private fun resolvePhysicalPathKey(uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme == "file") {
            val p = uri.path ?: return null
            return runCatching { File(p).canonicalPath }.getOrDefault(p)
        }
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
            if (docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
            }
        }
        return null
    }

    private fun mergeUserMetadata(fresh: RomEntry, prev: RomEntry?): RomEntry {
        if (prev == null) return fresh
        return fresh.copy(
            isFavorite = prev.isFavorite,
            coreOverride = prev.coreOverride,
            softPatchUri = prev.softPatchUri,
            customName = prev.customName,
            lastPlayedEpochMs = prev.lastPlayedEpochMs,
            totalPlaySeconds = prev.totalPlaySeconds,
            pairedCartUri = prev.pairedCartUri.ifBlank { fresh.pairedCartUri },
        )
    }

    private fun scanLocalDir(
        context: Context,
        dir: File,
        existingByUri: Map<String, RomEntry>,
        existingByStorageKey: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ) {
        if (depth > 8) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                scanLocalDir(context, child, existingByUri, existingByStorageKey, out, depth + 1, forceRescan)
                continue
            }
            val name = child.name
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            val uri = Uri.fromFile(child)
            val uriStr = uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val fingerprint = childSize xor (child.lastModified() shl 20)
            val prev = existingByUri[uriStr]
            val cacheHit = !forceRescan && prev != null && prev.platform in VALID_PLATFORMS &&
                if (isArchive) archiveFingerprints[uriStr] == fingerprint else (childSize <= 0L || prev.romSize == childSize)

            if (cacheHit && prev != null) {
                out.add(prev)
                continue
            }
            val inspected = inspectUri(context, uri, name)?.let { fresh ->
                val metaPrev = prev ?: existingByStorageKey[getRomStorageKey(fresh)]
                mergeUserMetadata(fresh, metaPrev)
            }
            if (inspected != null) {
                if (isArchive) archiveFingerprints[uriStr] = fingerprint
                out.add(inspected)
            }
        }
    }

    private fun scanDocumentDir(
        context: Context,
        dir: DocumentFile,
        existingByUri: Map<String, RomEntry>,
        existingByStorageKey: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ) {
        if (depth > 8) return
        val children = runCatching { dir.listFiles() }.getOrDefault(emptyArray())
        for (child in children) {
            val childName = child.name ?: continue
            if (child.isDirectory) {
                scanDocumentDir(context, child, existingByUri, existingByStorageKey, out, depth + 1, forceRescan)
                continue
            }
            val ext = childName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue

            val uriStr = child.uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val fingerprint = childSize xor (child.lastModified() shl 20)
            val prev = existingByUri[uriStr]
            val cacheHit = !forceRescan && prev != null && prev.platform in VALID_PLATFORMS &&
                if (isArchive) archiveFingerprints[uriStr] == fingerprint else (childSize <= 0L || prev.romSize == childSize)

            if (cacheHit && prev != null) {
                out.add(prev)
                continue
            }

            val inspected = inspectUri(context, child.uri, childName)?.let { fresh ->
                val metaPrev = prev ?: existingByStorageKey[getRomStorageKey(fresh)]
                mergeUserMetadata(fresh, metaPrev)
            }
            if (inspected != null) {
                if (isArchive) archiveFingerprints[uriStr] = fingerprint
                out.add(inspected)
            }
        }
    }

    fun inspectUri(
        context: Context,
        uri: Uri,
        fileNameHint: String? = null,
    ): RomEntry? {
        val name = fileNameHint ?: resolveFileName(context, uri)
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) return null

        val localPath = uri.path
        val info: ru.stormgames.n64.RomInfo?
        val actualFileSize: Long

        if (uri.scheme == "file" && !localPath.isNullOrBlank()) {
            info = NativeCore.inspectRomFile(localPath)
            actualFileSize = File(localPath).length()
        } else {
            val inspectLimit = if (ext in DD_DISK_EXTENSIONS) DD_HEADER_INSPECT_MAX_BYTES else HEADER_INSPECT_MAX_BYTES
            val headerPair = runCatching { RomArchiveHelper.extractSafHeaderBytes(context, uri, name, ext, inspectLimit) }.getOrNull() ?: return null
            val (headerBytes, innerName) = headerPair
            info = NativeCore.inspectRomBuffer(headerBytes, "${localPath ?: ""}/$innerName")
            actualFileSize = RomArchiveHelper.resolveSafFileSize(context, uri)
        }
        if (info == null || info.platform == NativeCore.PLATFORM_NONE) return null

        val resolvedSize = if (ext !in ARCHIVE_EXTENSIONS && actualFileSize > info.romSize) {
            actualFileSize
        } else {
            info.romSize
        }

        return RomEntry(
            uriString = uri.toString(),
            fileName = name,
            internalTitle = info.title.ifBlank { name.substringBeforeLast('.') },
            platform = info.platform,
            gameCode = info.gameCode,
            region = resolveNormalizedRomRegion(info.region, name),
            crc32 = info.crc32,
            md5 = info.md5,
            romSize = resolvedSize,
            hwFlags = info.hwFlags,
            cicChip = info.cicChip,
            saveType = info.saveType,
            romFormat = info.romFormat,
        )
    }

    fun resolveFileName(context: Context, uri: Uri): String {
        if (uri.scheme == "file") {
            uri.path?.let { File(it).name }?.takeIf { it.isNotBlank() }?.let { return it }
        }
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)?.trim()
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        DocumentFile.fromSingleUri(context, uri)?.name?.takeIf { it.isNotBlank() }?.let { return it }
        return uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.takeIf { it.isNotBlank() } ?: "game.z64"
    }

    suspend fun materializeRomToCache(context: Context, rom: RomEntry): File? = withContext(Dispatchers.IO) {
        if (rom.isCloudSgw) {
            return@withContext SgwDirectPlayManager.getCachedPlayableFile(context, rom)
        }
        val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull() ?: return@withContext null
        val localPath = uri.path
        if (uri.scheme == "file" && !localPath.isNullOrBlank()) {
            val localFile = File(localPath)
            if (localFile.isFile && localFile.canRead()) return@withContext localFile
        }

        val ext = rom.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext !in ARCHIVE_EXTENSIONS) {
            resolvePhysicalPathKey(rom.uriString)?.let { physPath ->
                val physFile = File(physPath)
                if (physFile.isFile && physFile.canRead()) return@withContext physFile
            }
        }
        val key = getRomStorageKey(rom)
        val activeRoot = File(context.cacheDir, "active_roms").apply { mkdirs() }
        val romCacheDir = File(activeRoot, key).apply { mkdirs() }

        val srcSize = if (uri.scheme == "content") RomArchiveHelper.resolveSafFileSize(context, uri) else 0L
        val srcMod = if (uri.scheme == "content") {
            runCatching { DocumentFile.fromSingleUri(context, uri)?.lastModified() ?: 0L }.getOrDefault(0L)
        } else 0L
        val stampFile = File(romCacheDir, ".cache_meta")
        val expectedStamp = "$srcSize:$srcMod:${rom.fileName}"

        val safeBase = RomArchiveHelper.sanitizeCacheFileName(rom.fileName)
        if (stampFile.isFile && runCatching { stampFile.readText() }.getOrNull() == expectedStamp) {
            val files = romCacheDir.listFiles()?.filter { it.isFile && !it.name.startsWith(".") && it.length() > 0L }.orEmpty()
            val cached = files.firstOrNull { it.name == safeBase }
                ?: files.firstOrNull { f ->
                    val fext = f.extension.lowercase(Locale.ROOT)
                    (ext in DD_DISK_EXTENSIONS && fext in DD_DISK_EXTENSIONS) ||
                        (ext !in DD_DISK_EXTENSIONS && (fext in ROM_EXTENSIONS || fext == "zip"))
                }
            if (cached != null) {
                if (ext in DD_DISK_EXTENSIONS) {
                    RomArchiveHelper.stagePaired64DdCart(context, uri, rom, romCacheDir)
                }
                runCatching { cached.setLastModified(System.currentTimeMillis()) }
                RomArchiveHelper.trimActiveRomsCache(activeRoot, ACTIVE_ROMS_MAX_BYTES, romCacheDir)
                return@withContext cached
            }
        }

        // Clean stale staged files before materializing fresh copy
        romCacheDir.listFiles()?.forEach { runCatching { if (it.isDirectory) it.deleteRecursively() else it.delete() } }

        val resultFile: File? = when {
            ext == "zip" -> {
                // Preserve full .zip for nativeLoadRomFile (handles Aleck 64 multi-file sets like vivdolls.zip)
                val zipTarget = File(romCacheDir, safeBase)
                val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(zipTarget).use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
                    true
                } ?: false
                if (copied && zipTarget.isFile && zipTarget.length() > 0L) zipTarget else null
            }
            ext == "7z" -> RomArchiveHelper.extractAllSevenZEntries(context, uri, romCacheDir)
            else -> {
                val outFile = File(romCacheDir, safeBase)
                val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
                    true
                } ?: false
                if (copied && outFile.isFile && outFile.length() > 0L) outFile else null
            }
        }

        if (resultFile != null) {
            if (ext in DD_DISK_EXTENSIONS) {
                RomArchiveHelper.stagePaired64DdCart(context, uri, rom, romCacheDir)
            }
            runCatching { stampFile.writeText(expectedStamp) }
            runCatching { resultFile.setLastModified(System.currentTimeMillis()) }
            RomArchiveHelper.trimActiveRomsCache(activeRoot, ACTIVE_ROMS_MAX_BYTES, romCacheDir)
        }
        resultFile
    }

    suspend fun materializeUriToCache(context: Context, uri: Uri, prefix: String): File? = withContext(Dispatchers.IO) {
        val name = resolveFileName(context, uri).replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = File(context.cacheDir, prefix).apply { mkdirs() }
        val outFile = File(dir, name)
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
            } ?: return@withContext null
            outFile
        }.getOrNull()
    }

    fun readChdV5HeaderSha1(file: File): String? {
        if (!file.isFile || !file.canRead() || file.length() < 124L) return null
        return runCatching {
            java.io.RandomAccessFile(file, "r").use { raf ->
                val hdr = ByteArray(124)
                raf.readFully(hdr)
                val magic = String(hdr, 0, 8, Charsets.US_ASCII)
                if (magic != "MComprHD") return@use null
                val headerLen = ((hdr[8].toInt() and 0xFF) shl 24) or
                    ((hdr[9].toInt() and 0xFF) shl 16) or
                    ((hdr[10].toInt() and 0xFF) shl 8) or
                    (hdr[11].toInt() and 0xFF)
                val version = ((hdr[12].toInt() and 0xFF) shl 24) or
                    ((hdr[13].toInt() and 0xFF) shl 16) or
                    ((hdr[14].toInt() and 0xFF) shl 8) or
                    (hdr[15].toInt() and 0xFF)
                if (headerLen < 124 || version != 5) return@use null
                val sb = StringBuilder(40)
                for (i in 84 until 104) {
                    sb.append("%02x".format(hdr[i].toInt() and 0xFF))
                }
                sb.toString().takeIf { it.any { ch -> ch != '0' } }
            }
        }.getOrNull()
    }

    fun getRomStorageKey(rom: RomEntry): String {
        rom.cachedStorageKey?.takeIf { it.isNotBlank() }?.let { return it }
        val seed = when {
            rom.isCloudSgw -> "sgw:${rom.platform}:${rom.sgwGameId}"
            rom.md5.isNotBlank() -> rom.md5
            else -> rom.uriString
        }
        val cached = storageKeyCache[seed]
        if (cached != null) {
            rom.cachedStorageKey = cached
            return cached
        }
        val md = MessageDigest.getInstance("SHA-1").digest(seed.toByteArray())
        val computed = md.take(12).joinToString("") { "%02x".format(it) }
        storageKeyCache[seed] = computed
        rom.cachedStorageKey = computed
        return computed
    }

    fun getSaveDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "saves").apply { mkdirs() }

    fun getStateDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "states").apply { mkdirs() }

    fun getSramFile(context: Context, rom: RomEntry): File =
        File(getSaveDir(context), "${getRomStorageKey(rom)}.sav")

    fun getStateFile(context: Context, rom: RomEntry, slot: Int): File =
        File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.ss")

    fun getStateThumbFile(context: Context, rom: RomEntry, slot: Int): File =
        File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.png")

    fun updateRomInCache(uriString: String, transform: (RomEntry) -> RomEntry): List<RomEntry> {
        val current = N64Prefs.getCachedRoms()
        val updated = current.map { entry ->
            if (entry.uriString == uriString) transform(entry) else entry
        }
        N64Prefs.saveCachedRoms(updated)
        return updated
    }

    @StringRes
    fun regionRes(rawRegion: String): Int? = RomRegionHelper.regionRes(rawRegion)
    fun localizeRegion(rawRegion: String): String = RomRegionHelper.localizeRegion(rawRegion)
    @Composable
    fun localizedRegion(rawRegion: String): String {
        val resId = regionRes(rawRegion)
        return if (resId != null) stringResource(resId) else RomRegionHelper.canonicalRegionCode(rawRegion)
    }
    internal fun resolveNormalizedRomRegion(headerRegion: String, fileName: String): String =
        RomRegionHelper.resolveNormalizedRomRegion(headerRegion, fileName)
}
