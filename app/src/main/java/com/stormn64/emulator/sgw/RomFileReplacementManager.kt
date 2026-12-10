package com.stormn64.emulator.sgw

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application
import com.stormn64.emulator.data.BoxArtRepository
import com.stormn64.emulator.data.GbcaPrefs
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

object RomFileReplacementManager {
    private const val TAG = "RomFileReplacement"
    private const val MIN_VALID_ROM_BYTES = 512L
    private val romExtensions = setOf("z64", "n64", "v64", "ndd", "d64", "wad", "cmd")

    suspend fun downloadNewRom(
        context: Context,
        entry: SgwGameEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult = withContext(Dispatchers.IO) {
        val targetDirDoc = resolveInstallDirectoryDoc(context)
            ?: return@withContext SgwReplaceResult(
                success = false,
                errorMessage = StormN64Application.appString(R.string.err_no_writable_rom_dir),
            )

        val workDir = File(context.cacheDir, "sgw_stage").apply { mkdirs() }
        val partFile = File(workDir, "entry_${entry.id}_${entry.translationReleaseId ?: 0}.part")
        var extractedTempFile: File? = null

        try {
            val outcome = SgwApiClient.downloadWithResume(entry, partFile, onProgress, isCancelled)
            if (!outcome.success) {
                return@withContext SgwReplaceResult(
                    success = false,
                    httpStatusCode = outcome.httpStatusCode,
                    errorMessage = if (outcome.httpStatusCode == 404) {
                        StormN64Application.appString(R.string.sgw_err_file_missing_on_server)
                    } else {
                        outcome.errorMessage ?: StormN64Application.appString(R.string.err_download_failed)
                    },
                )
            }

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormN64Application.appString(R.string.err_cancelled),
                )
            }

            val (romPayload, cleanTargetName) = prepareRomPayload(partFile, outcome.suggestedFileName, entry)
            extractedTempFile = if (romPayload.absolutePath != partFile.absolutePath) romPayload else null
            verifyRomPayload(romPayload)

            val inspectedPayload = RomRepository.inspectUri(context, Uri.fromFile(romPayload), cleanTargetName)
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormN64Application.appString(R.string.err_invalid_rom),
                )

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormN64Application.appString(R.string.err_cancelled),
                )
            }

            deleteMatchingFilesIgnoreCase(context, targetDirDoc, cleanTargetName)

            val writtenDoc = writeVerifiedFileDirectly(context, targetDirDoc, romPayload, cleanTargetName)
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormN64Application.appString(R.string.err_write_rom_failed),
                )

            val resolvedName = writtenDoc.name ?: cleanTargetName
            val inspected = (RomRepository.inspectUri(context, writtenDoc.uri, resolvedName) ?: inspectedPayload).copy(
                uriString = writtenDoc.uri.toString(),
                fileName = resolvedName,
            )

            val updatedCached = GbcaPrefs.getCachedRoms().toMutableList()
            val existingIdx = updatedCached.indexOfFirst { it.uriString == inspected.uriString }
            if (existingIdx >= 0) updatedCached[existingIdx] = inspected else updatedCached.add(inspected)
            GbcaPrefs.saveCachedRoms(updatedCached.distinctBy { it.uriString })

            saveInstalledMetaForEntry(inspected, resolvedName, entry)

            partFile.delete()
            extractedTempFile?.delete()
            RomRepository.scanFolders(context, forceRescan = true)

            SgwReplaceResult(
                success = true,
                newRomUri = writtenDoc.uri,
                newFileName = resolvedName,
            )
        } catch (t: Throwable) {
            SgwReplaceResult(success = false, errorMessage = t.message ?: t::class.java.simpleName)
        } finally {
            extractedTempFile?.takeIf { it.exists() }?.delete()
        }
    }

    suspend fun downloadAndReplaceRom(
        context: Context,
        oldRom: RomEntry,
        entry: SgwGameEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult = withContext(Dispatchers.IO) {
        val oldUri = runCatching { Uri.parse(oldRom.uriString) }.getOrNull()
        val parentDirDoc = resolveParentDirectoryForRom(context, oldUri)
            ?: return@withContext SgwReplaceResult(
                success = false,
                errorMessage = StormN64Application.appString(R.string.err_rom_dir_readonly),
            )

        val workDir = File(context.cacheDir, "sgw_stage").apply { mkdirs() }
        val partFile = File(workDir, "replace_${entry.id}_${entry.translationReleaseId ?: 0}.part")
        var extractedTempFile: File? = null

        try {
            // 1. Download to cacheDir/sgw_stage/...part with Range resume
            val outcome = SgwApiClient.downloadWithResume(entry, partFile, onProgress, isCancelled)
            if (!outcome.success) {
                return@withContext SgwReplaceResult(
                    success = false,
                    httpStatusCode = outcome.httpStatusCode,
                    errorMessage = if (outcome.httpStatusCode == 404) {
                        StormN64Application.appString(R.string.sgw_err_file_missing_on_server)
                    } else {
                        outcome.errorMessage ?: StormN64Application.appString(R.string.err_download_failed)
                    },
                )
            }

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormN64Application.appString(R.string.err_cancelled),
                )
            }

            // 2. Extract archive (ZIP/7z/RAR) into cache staging file with exact clean server/archive filename
            val (romPayload, cleanTargetName) = prepareRomPayload(partFile, outcome.suggestedFileName, entry)
            extractedTempFile = if (romPayload.absolutePath != partFile.absolutePath) romPayload else null

            // 3. Verify payload (>= 512 bytes, valid NES/FDS/UNIF ROM, not HTML/JSON/archive)
            verifyRomPayload(romPayload)
            val inspectedPayload = RomRepository.inspectUri(context, Uri.fromFile(romPayload), cleanTargetName)
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormN64Application.appString(R.string.err_invalid_replacement_rom),
                )

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormN64Application.appString(R.string.err_cancelled),
                )
            }

            // 4. BEFORE deleting oldRom, migrate saves (.sav/.srm/.rtc), save states, cheats, covers, play stats
            val stagedRom = inspectedPayload.copy(
                fileName = cleanTargetName,
                isFavorite = oldRom.isFavorite,
                coreOverride = oldRom.coreOverride,
                softPatchUri = if (entry.hasTranslation) "" else oldRom.softPatchUri,
                lastPlayedEpochMs = oldRom.lastPlayedEpochMs,
                totalPlaySeconds = oldRom.totalPlaySeconds,
            )
            val (migratedSaves, migratedStates) = migrateRomData(context, oldRom, stagedRom, parentDirDoc)

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormN64Application.appString(R.string.err_cancelled),
                )
            }

            // 5. Delete oldRom AND any pre-existing file matching cleanTargetName BEFORE calling createFile
            var oldDeleted = true
            if (oldUri != null) {
                oldDeleted = deleteDocumentSafely(context, oldUri)
                if (!oldDeleted && oldRom.fileName.equals(cleanTargetName, ignoreCase = true)) {
                    Log.w(TAG, "Primary delete failed for ${oldRom.uriString}, retrying via deleteMatchingFilesIgnoreCase")
                    deleteMatchingFilesIgnoreCase(context, parentDirDoc, cleanTargetName)
                    oldDeleted = parentDirDoc.listFiles().none {
                        !it.isDirectory && it.name?.equals(cleanTargetName, ignoreCase = true) == true
                    }
                }
                if (!oldDeleted) {
                    oldDeleted = tryDirectFileDeleteFallback(oldUri, parentDirDoc, oldRom.fileName)
                }
                if (!oldDeleted) {
                    Log.w(TAG, "Failed to delete old ROM before replacement: ${oldRom.uriString}")
                }
            }
            deleteMatchingFilesIgnoreCase(context, parentDirDoc, cleanTargetName)

            // 6. Write verified payload directly into cleanTargetName and verify length == payload.length()
            val finalDoc = writeVerifiedFileDirectly(context, parentDirDoc, romPayload, cleanTargetName)
                ?: return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormN64Application.appString(R.string.err_write_replacement_failed),
                )

            val resolvedNewName = finalDoc.name ?: cleanTargetName
            val finalRom = (RomRepository.inspectUri(context, finalDoc.uri, resolvedNewName) ?: inspectedPayload).copy(
                fileName = resolvedNewName,
                uriString = finalDoc.uri.toString(),
                isFavorite = oldRom.isFavorite,
                coreOverride = oldRom.coreOverride,
                softPatchUri = if (entry.hasTranslation) "" else oldRom.softPatchUri,
                lastPlayedEpochMs = oldRom.lastPlayedEpochMs,
                totalPlaySeconds = oldRom.totalPlaySeconds,
            )
            if (RomRepository.getRomStorageKey(finalRom) != RomRepository.getRomStorageKey(stagedRom)) {
                migrateRomData(context, stagedRom, finalRom, parentDirDoc)
            }

            // 7. Migrate URI-keyed metadata, update GbcaPrefs SgwInstalledMeta, remove oldUri, rescan
            val existingCached = GbcaPrefs.getCachedRoms().toMutableList()
            existingCached.removeAll { it.uriString == oldRom.uriString }
            val existingNewIdx = existingCached.indexOfFirst { it.uriString == finalRom.uriString }
            if (existingNewIdx >= 0) {
                existingCached[existingNewIdx] = finalRom
            } else {
                existingCached.add(finalRom)
            }
            GbcaPrefs.saveCachedRoms(existingCached.distinctBy { it.uriString })
            GbcaPrefs.removeSgwInstalledMeta(oldRom.uriString)
            saveInstalledMetaForEntry(finalRom, resolvedNewName, entry)

            partFile.delete()
            extractedTempFile?.delete()
            val rescanned = RomRepository.scanFolders(context, forceRescan = true)
            if (!oldDeleted) {
                val cleaned = rescanned.filterNot { candidate ->
                    candidate.uriString == oldRom.uriString ||
                        (oldRom.fileName != resolvedNewName &&
                            candidate.uriString != finalRom.uriString &&
                            candidate.fileName == oldRom.fileName &&
                            candidate.md5 == oldRom.md5 &&
                            candidate.platform == oldRom.platform)
                }
                if (cleaned.size != rescanned.size) {
                    GbcaPrefs.saveCachedRoms(cleaned)
                }
            }

            SgwReplaceResult(
                success = true,
                newRomUri = finalDoc.uri,
                newFileName = resolvedNewName,
                migratedSavesCount = migratedSaves,
                migratedStatesCount = migratedStates,
            )
        } catch (t: Throwable) {
            SgwReplaceResult(success = false, errorMessage = t.message ?: t::class.java.simpleName)
        } finally {
            extractedTempFile?.takeIf { it.exists() }?.delete()
        }
    }

    private fun saveInstalledMetaForEntry(rom: RomEntry, fileName: String, entry: SgwGameEntry) {
        val baseVer = SgwVersionMatcher.stripVersionPrefix(entry.version)
        val transVer = entry.translationVersion
            ?.let(SgwVersionMatcher::stripVersionPrefix)
            ?.takeIf { it.isNotBlank() }
        val crcHex = if (rom.crc32 != 0L) {
            rom.crc32.toString(16).lowercase(Locale.ROOT).padStart(8, '0')
        } else {
            entry.crc?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        }
        val isTranslated = SgwVersionMatcher.isTranslatedCatalogEntry(entry)
        GbcaPrefs.saveSgwInstalledMeta(
            SgwInstalledMeta(
                uriString = rom.uriString,
                gameId = entry.id,
                releaseId = entry.translationReleaseId ?: 0,
                platform = entry.platform,
                version = baseVer,
                translationVersion = transVer,
                internalBuild = 0,
                md5 = rom.md5.ifBlank { entry.md5.orEmpty() }.takeIf { it.isNotBlank() },
                crc32 = crcHex,
                isRussian = isTranslated,
                isTranslated = isTranslated,
                isStormTeam = entry.isStormTeam,
                translatorTeam = entry.translatorTeam?.takeIf { it.isNotBlank() },
                fileName = fileName,
                regions = entry.regions,
                installedAtEpochMs = System.currentTimeMillis(),
            )
        )
    }

    private fun prepareRomPayload(partFile: File, suggestedName: String?, entry: SgwGameEntry): Pair<File, String> {
        val isZip = isZipFile(partFile) || (suggestedName?.endsWith(".zip", ignoreCase = true) == true)
        if (isZip) {
            ZipInputStream(FileInputStream(partFile).buffered()).use { zis ->
                var zipEntry = zis.nextEntry
                while (zipEntry != null) {
                    if (!zipEntry.isDirectory) {
                        val cleanName = sanitizeArchiveRomEntryName(zipEntry.name.orEmpty())
                        if (cleanName != null) {
                            val ext = cleanName.substringAfterLast('.').lowercase(Locale.ROOT)
                            val outTemp = File(partFile.parentFile, "extracted_${entry.id}_${entry.translationReleaseId ?: 0}.$ext")
                            FileOutputStream(outTemp, false).use { out ->
                                zis.copyTo(out)
                                out.flush()
                            }
                            if (outTemp.length() > 0L) {
                                return outTemp to cleanName
                            }
                        }
                    }
                    zipEntry = zis.nextEntry
                }
            }
            throw IllegalStateException(StormN64Application.appString(R.string.err_zip_no_rom))
        }

        val is7z = isSevenZFile(partFile) || (suggestedName?.endsWith(".7z", ignoreCase = true) == true)
        if (is7z) {
            SevenZFile.builder().setFile(partFile).get().use { sevenZ ->
                var sevenZEntry = sevenZ.nextEntry
                while (sevenZEntry != null) {
                    if (!sevenZEntry.isDirectory) {
                        val cleanName = sanitizeArchiveRomEntryName(sevenZEntry.name.orEmpty())
                        if (cleanName != null) {
                            val ext = cleanName.substringAfterLast('.').lowercase(Locale.ROOT)
                            val outTemp = File(partFile.parentFile, "extracted_${entry.id}_${entry.translationReleaseId ?: 0}.$ext")
                            sevenZ.getInputStream(sevenZEntry).use { input ->
                                FileOutputStream(outTemp, false).use { out ->
                                    input.copyTo(out)
                                    out.flush()
                                }
                            }
                            if (outTemp.length() > 0L) {
                                return outTemp to cleanName
                            }
                        }
                    }
                    sevenZEntry = sevenZ.nextEntry
                }
            }
            throw IllegalStateException(StormN64Application.appString(R.string.err_7z_no_rom))
        }

        val isRar = isRarFile(partFile) || (suggestedName?.endsWith(".rar", ignoreCase = true) == true)
        if (isRar) {
            extractRarPayloadIfSupported(partFile, entry)?.let { return it }
            throw IllegalStateException(StormN64Application.appString(R.string.err_rar_unsupported))
        }

        val defaultExt = defaultExtFor(entry.platform)
        val rawCandidate = suggestedName?.trim()?.takeIf { it.isNotBlank() }
            ?: entry.fileName?.trim()?.takeIf { it.isNotBlank() }
            ?: "${entry.title}.$defaultExt"
        val cleanTargetName = normalizeRomFilename(rawCandidate, defaultExt)
        return partFile to cleanTargetName
    }

    private fun extractRarPayloadIfSupported(partFile: File, entry: SgwGameEntry): Pair<File, String>? {
        return runCatching {
            val archiveClass = Class.forName("com.github.junrar.Archive")
            val archive = archiveClass.getConstructor(File::class.java).newInstance(partFile)
            try {
                val nextMethod = archiveClass.getMethod("nextFileHeader")
                val extractMethod = archiveClass.getMethod(
                    "extractFile",
                    Class.forName("com.github.junrar.rarfile.FileHeader"),
                    java.io.OutputStream::class.java,
                )
                while (true) {
                    val header = nextMethod.invoke(archive) ?: break
                    val isDir = header.javaClass.getMethod("isDirectory").invoke(header) as? Boolean ?: false
                    if (isDir) continue
                    val rawName = (header.javaClass.getMethod("getFileName").invoke(header) as? String).orEmpty()
                    val cleanName = sanitizeArchiveRomEntryName(rawName) ?: continue
                    val ext = cleanName.substringAfterLast('.').lowercase(Locale.ROOT)
                    val outTemp = File(partFile.parentFile, "extracted_${entry.id}_${entry.translationReleaseId ?: 0}.$ext")
                    FileOutputStream(outTemp, false).use { out ->
                        extractMethod.invoke(archive, header, out)
                        out.flush()
                    }
                    if (outTemp.length() > 0L) {
                        return@runCatching outTemp to cleanName
                    }
                }
                null
            } finally {
                runCatching { archiveClass.getMethod("close").invoke(archive) }
            }
        }.getOrNull()
    }

    private fun defaultExtFor(platform: SgwPlatform): String = when (platform) {
        SgwPlatform.N64DD -> "ndd"
        else -> "z64"
    }

    private fun sanitizeArchiveRomEntryName(rawEntryName: String): String? {
        val normalized = rawEntryName.replace('\\', '/')
        val segments = normalized.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty() || segments.any { it == ".." || it == "." }) {
            return null
        }
        val base = segments.last().replace(Regex("""[\\/:*?"<>|]"""), "_").trim()
        if (base.isBlank()) return null
        val ext = base.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return if (ext in romExtensions) base else null
    }

    private fun verifyRomPayload(payload: File) {
        if (!payload.isFile || payload.length() < MIN_VALID_ROM_BYTES) {
            throw IllegalStateException(StormN64Application.appString(R.string.err_rom_too_small_fmt, MIN_VALID_ROM_BYTES))
        }
        if (isZipFile(payload) || isSevenZFile(payload) || isRarFile(payload)) {
            throw IllegalStateException(StormN64Application.appString(R.string.err_rom_still_archive))
        }
        val head = ByteArray(128)
        val read = FileInputStream(payload).use { it.read(head) }
        if (read > 0) {
            val headText = String(head, 0, read, Charsets.UTF_8).trimStart().lowercase(Locale.ROOT)
            if (
                headText.startsWith("<html") ||
                headText.startsWith("<!doc") ||
                headText.startsWith("<?xml") ||
                headText.startsWith("<head") ||
                headText.startsWith("<body") ||
                headText.startsWith("<script") ||
                headText.startsWith("{\"") ||
                headText.startsWith("[{")
            ) {
                throw IllegalStateException(StormN64Application.appString(R.string.err_html_instead_of_rom))
            }
        }
    }

    private fun isZipFile(file: File): Boolean {
        if (!file.isFile || file.length() < 4L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val sig = ByteArray(4)
                fis.read(sig) == 4 && sig[0] == 0x50.toByte() && sig[1] == 0x4B.toByte()
            }
        }.getOrDefault(false)
    }

    private fun isSevenZFile(file: File): Boolean {
        if (!file.isFile || file.length() < 6L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val sig = ByteArray(6)
                fis.read(sig) == 6 &&
                    sig[0] == 0x37.toByte() &&
                    sig[1] == 0x7A.toByte() &&
                    sig[2] == 0xBC.toByte() &&
                    sig[3] == 0xAF.toByte() &&
                    sig[4] == 0x27.toByte() &&
                    sig[5] == 0x1C.toByte()
            }
        }.getOrDefault(false)
    }

    private fun isRarFile(file: File): Boolean {
        if (!file.isFile || file.length() < 6L) return false
        return runCatching {
            FileInputStream(file).use { fis ->
                val sig = ByteArray(6)
                fis.read(sig) == 6 &&
                    sig[0] == 0x52.toByte() &&
                    sig[1] == 0x61.toByte() &&
                    sig[2] == 0x72.toByte() &&
                    sig[3] == 0x21.toByte() &&
                    sig[4] == 0x1A.toByte() &&
                    sig[5] == 0x07.toByte()
            }
        }.getOrDefault(false)
    }

    private fun normalizeRomFilename(rawName: String, fallbackExt: String): String {
        val clean = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("..", "_")
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .trim()
        val ext = clean.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val base = clean.substringBeforeLast('.').trim()
        return if (ext in romExtensions && base.isNotBlank()) clean else "${base.ifBlank { "game" }}.$fallbackExt"
    }

    private fun deleteMatchingFilesIgnoreCase(context: Context, dirDoc: DocumentFile, fileName: String) {
        if (dirDoc.uri.scheme == "file" && !dirDoc.uri.path.isNullOrBlank()) {
            val dir = File(dirDoc.uri.path!!)
            dir.listFiles()
                ?.filter { !it.isDirectory && it.name.equals(fileName, ignoreCase = true) }
                ?.forEach { file ->
                    if (!file.delete()) {
                        Log.w(TAG, "Failed to delete pre-existing local file: ${file.absolutePath}")
                    }
                }
            return
        }
        runCatching {
            dirDoc.listFiles()
                .filter { !it.isDirectory && it.name?.equals(fileName, ignoreCase = true) == true }
                .forEach { existing ->
                    if (!existing.delete()) {
                        deleteDocumentSafely(context, existing.uri)
                    }
                }
        }
    }

    private fun writeVerifiedFileDirectly(
        context: Context,
        dirDoc: DocumentFile,
        source: File,
        fileName: String,
    ): DocumentFile? {
        val expectedLength = source.length()
        if (expectedLength < MIN_VALID_ROM_BYTES) return null

        if (dirDoc.uri.scheme == "file" && !dirDoc.uri.path.isNullOrBlank()) {
            val dest = File(dirDoc.uri.path!!, fileName)
            source.inputStream().use { input ->
                FileOutputStream(dest, false).use { output ->
                    val copied = input.copyTo(output)
                    output.flush()
                    if (copied != expectedLength) {
                        runCatching { dest.delete() }
                        return null
                    }
                }
            }
            if (!dest.isFile || dest.length() != expectedLength) {
                runCatching { dest.delete() }
                return null
            }
            return DocumentFile.fromFile(dest)
        }

        val created = dirDoc.createFile("application/octet-stream", fileName) ?: return null
        val outStream = runCatching { context.contentResolver.openOutputStream(created.uri, "wt") }.getOrNull()
            ?: runCatching { context.contentResolver.openOutputStream(created.uri, "w") }.getOrNull()
            ?: runCatching { context.contentResolver.openOutputStream(created.uri, "rwt") }.getOrNull()

        if (outStream == null) {
            runCatching { created.delete() }
            return null
        }

        val writtenBytes = outStream.use { out ->
            source.inputStream().use { input ->
                val copied = input.copyTo(out)
                out.flush()
                copied
            }
        }
        if (writtenBytes != expectedLength) {
            runCatching { created.delete() }
            return null
        }

        val reportedLength = created.length().takeIf { it > 0L }
            ?: runCatching {
                context.contentResolver.openAssetFileDescriptor(created.uri, "r")?.use { it.length }
            }.getOrNull()?.takeIf { it > 0L }
        if (reportedLength != null && reportedLength != expectedLength) {
            runCatching { created.delete() }
            return null
        }
        return created
    }

    private fun resolveInstallDirectoryDoc(context: Context): DocumentFile? {
        for (folderStr in GbcaPrefs.getRomFoldersList()) {
            val dirUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            val doc = resolveDirectoryDocumentAccurately(context, dirUri)
            if (doc != null && doc.exists() && doc.canWrite()) return doc
        }
        val fallbackDir = RomRepository.getDefaultFallbackRomsDir(context)
        if (fallbackDir.isDirectory && fallbackDir.canWrite()) {
            return DocumentFile.fromFile(fallbackDir)
        }
        val internalFallback = File(context.filesDir, "roms").apply { mkdirs() }
        return if (internalFallback.isDirectory && internalFallback.canWrite()) {
            DocumentFile.fromFile(internalFallback)
        } else {
            null
        }
    }

    private fun resolveParentDirectoryForRom(context: Context, oldUri: Uri?): DocumentFile? {
        if (oldUri != null) {
            if (oldUri.scheme == "file") {
                val parent = oldUri.path?.let(::File)?.parentFile
                if (parent != null && parent.isDirectory && parent.canWrite()) {
                    return DocumentFile.fromFile(parent)
                }
            } else if (oldUri.scheme == "content") {
                val safParent = findSafParentDirectory(context, oldUri)
                if (safParent != null && safParent.exists() && safParent.canWrite()) {
                    return safParent
                }
            }
        }
        return resolveInstallDirectoryDoc(context)
    }

    private fun resolveDirectoryDocumentAccurately(context: Context, uri: Uri): DocumentFile? {
        if (uri.scheme == "file" || uri.scheme == null) {
            val dir = uri.path?.let(::File)
            return if (dir != null && dir.isDirectory) DocumentFile.fromFile(dir) else null
        }
        val treeRoot = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        val docId = if (DocumentsContract.isDocumentUri(context, uri)) {
            runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        } else {
            null
        }
        if (treeRoot != null && treeDocId != null && docId != null && docId != treeDocId && docId.startsWith(treeDocId)) {
            val rel = docId.removePrefix(treeDocId).trimStart('/', ':')
            var current: DocumentFile? = treeRoot
            for (segment in rel.split('/').filter { it.isNotEmpty() }) {
                current = current?.findFile(segment)?.takeIf { it.isDirectory }
                if (current == null) break
            }
            if (current != null && current.exists()) {
                return current
            }
        }
        return treeRoot
    }

    private fun findSafParentDirectory(context: Context, childUri: Uri): DocumentFile? {
        val childId = runCatching { DocumentsContract.getDocumentId(childUri) }.getOrNull()
        for (folderStr in GbcaPrefs.getRomFoldersList()) {
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            if (treeUri.scheme == "file") continue
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: continue
            if (!rootDoc.exists() || !rootDoc.isDirectory) continue
            val found = findParentInTree(rootDoc, childUri, childId, depth = 0)
            if (found != null) return found
        }
        return null
    }

    private fun findParentInTree(
        dir: DocumentFile,
        targetUri: Uri,
        targetDocId: String?,
        depth: Int,
    ): DocumentFile? {
        if (depth > 8) return null
        for (child in dir.listFiles()) {
            if (child.isDirectory) {
                findParentInTree(child, targetUri, targetDocId, depth + 1)?.let { return it }
            } else {
                if (child.uri == targetUri) return dir
                if (targetDocId != null) {
                    val cId = runCatching { DocumentsContract.getDocumentId(child.uri) }.getOrNull()
                    if (cId == targetDocId) return dir
                }
            }
        }
        return null
    }

    private fun migrateRomData(
        context: Context,
        oldRom: RomEntry,
        newRom: RomEntry,
        parentDirDoc: DocumentFile? = null,
    ): Pair<Int, Int> {
        var migratedSaves = 0
        var migratedStates = 0
        val oldKey = RomRepository.getRomStorageKey(oldRom)
        val newKey = RomRepository.getRomStorageKey(newRom)

        if (oldKey != newKey) {
            val saveDir = RomRepository.getSaveDir(context)
            for (ext in listOf("sav", "srm", "rtc", "sav.rtc")) {
                val oldSave = File(saveDir, "$oldKey.$ext")
                val newSave = File(saveDir, "$newKey.$ext")
                if (oldSave.isFile && oldSave.length() > 0L) {
                    if (runCatching { oldSave.copyTo(newSave, overwrite = true) }.isSuccess) {
                        if (ext == "sav" || ext == "srm") migratedSaves++
                    }
                }
            }

            val stateDir = RomRepository.getStateDir(context)
            for (slot in 0..10) {
                val oldSs = File(stateDir, "${oldKey}_slot$slot.ss")
                val newSs = File(stateDir, "${newKey}_slot$slot.ss")
                if (oldSs.isFile && oldSs.length() > 0L) {
                    if (runCatching { oldSs.copyTo(newSs, overwrite = true) }.isSuccess) {
                        migratedStates++
                    }
                }
                val oldPng = File(stateDir, "${oldKey}_slot$slot.png")
                val newPng = File(stateDir, "${newKey}_slot$slot.png")
                if (oldPng.isFile) {
                    runCatching { oldPng.copyTo(newPng, overwrite = true) }
                }
                val oldRaProg = File(stateDir, "${oldKey}_slot$slot.ss.raprog")
                val newRaProg = File(stateDir, "${newKey}_slot$slot.ss.raprog")
                if (oldRaProg.isFile) {
                    runCatching { oldRaProg.copyTo(newRaProg, overwrite = true) }
                }
            }

            val oldCheats = GbcaPrefs.getCheatsForRom(oldKey)
            if (oldCheats.isNotEmpty()) {
                GbcaPrefs.saveCheatsForRom(newKey, oldCheats)
            }

            val oldCover = BoxArtRepository.getCustomCoverFile(context, oldRom)
            val newCover = BoxArtRepository.getCustomCoverFile(context, newRom)
            if (oldCover.isFile && oldCover.length() > 128L && oldCover.absolutePath != newCover.absolutePath) {
                runCatching { oldCover.copyTo(newCover, overwrite = true) }
            }
        }

        // Migrate sidecar save files in ROM folder (local file:// or SAF content://) if basename changed
        val oldBase = oldRom.fileName.substringBeforeLast('.').trim()
        val newBase = newRom.fileName.substringBeforeLast('.').trim()
        if (oldBase.isNotBlank() && newBase.isNotBlank() && oldBase != newBase && parentDirDoc != null) {
            if (parentDirDoc.uri.scheme == "file" && !parentDirDoc.uri.path.isNullOrBlank()) {
                val dir = File(parentDirDoc.uri.path!!)
                for (ext in listOf("sav", "srm", "rtc")) {
                    val oldSidecar = File(dir, "$oldBase.$ext")
                    val newSidecar = File(dir, "$newBase.$ext")
                    if (oldSidecar.isFile && oldSidecar.length() > 0L && oldSidecar.absolutePath != newSidecar.absolutePath) {
                        if (runCatching { oldSidecar.copyTo(newSidecar, overwrite = true) }.isSuccess) {
                            if (ext == "sav" || ext == "srm") migratedSaves++
                        }
                    }
                }
            } else {
                val children = runCatching { parentDirDoc.listFiles().toList() }.getOrDefault(emptyList())
                for (ext in listOf("sav", "srm", "rtc")) {
                    val oldName = "$oldBase.$ext"
                    val newName = "$newBase.$ext"
                    val oldSidecar = children.firstOrNull {
                        !it.isDirectory && it.name?.equals(oldName, ignoreCase = true) == true
                    } ?: continue
                    val bytes = runCatching {
                        context.contentResolver.openInputStream(oldSidecar.uri)?.use { it.readBytes() }
                    }.getOrNull() ?: continue
                    if (bytes.isEmpty()) continue
                    deleteMatchingFilesIgnoreCase(context, parentDirDoc, newName)
                    val newSidecar = parentDirDoc.createFile("application/octet-stream", newName) ?: continue
                    val out = runCatching { context.contentResolver.openOutputStream(newSidecar.uri, "wt") }.getOrNull()
                        ?: runCatching { context.contentResolver.openOutputStream(newSidecar.uri, "w") }.getOrNull()
                        ?: runCatching { context.contentResolver.openOutputStream(newSidecar.uri, "rwt") }.getOrNull()
                    val copied = out?.use { stream ->
                        runCatching {
                            stream.write(bytes)
                            stream.flush()
                            true
                        }.getOrDefault(false)
                    } ?: false
                    if (copied) {
                        if (ext == "sav" || ext == "srm") migratedSaves++
                    } else {
                        runCatching { newSidecar.delete() }
                    }
                }
            }
        }

        return migratedSaves to migratedStates
    }

    private fun resolveLocalFileFromUri(uri: Uri?): File? {
        if (uri == null) return null
        if (uri.scheme == "file") {
            return uri.path?.let(::File)
        }
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
                ?: runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
            if (docId != null && docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                return File("/storage/emulated/0", rel)
            }
        }
        return null
    }

    private fun tryDirectFileDeleteFallback(oldUri: Uri, parentDirDoc: DocumentFile, oldFileName: String): Boolean {
        return runCatching {
            val directFile = resolveLocalFileFromUri(oldUri)
            if (directFile != null && (!directFile.exists() || directFile.delete())) {
                return@runCatching true
            }
            val parentDir = resolveLocalFileFromUri(parentDirDoc.uri)
            if (parentDir != null && parentDir.isDirectory && oldFileName.isNotBlank()) {
                val sibling = File(parentDir, oldFileName)
                if (!sibling.exists() || sibling.delete()) {
                    return@runCatching true
                }
            }
            false
        }.getOrDefault(false)
    }

    private fun deleteDocumentSafely(context: Context, uri: Uri): Boolean {
        return runCatching {
            if (uri.scheme == "file") {
                val f = uri.path?.let(::File) ?: return false
                return !f.exists() || f.delete()
            }
            val singleDoc = DocumentFile.fromSingleUri(context, uri)
            if (singleDoc?.delete() == true) return true
            if (runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)) {
                return true
            }
            val parent = findSafParentDirectory(context, uri)
            val targetId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            val matchedChild = parent?.listFiles()?.firstOrNull { c ->
                c.uri == uri || (targetId != null && runCatching { DocumentsContract.getDocumentId(c.uri) }.getOrNull() == targetId)
            }
            if (matchedChild?.delete() == true) return true
            val localFile = resolveLocalFileFromUri(uri)
            if (localFile != null && (!localFile.exists() || localFile.delete())) return true
            DocumentFile.fromSingleUri(context, uri)?.exists() != true
        }.getOrDefault(false)
    }
}
