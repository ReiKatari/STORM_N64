package com.stormn64.emulator.sgw

import android.content.Context
import android.net.Uri
import android.util.Log
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object RomFileReplacementManager {
    private const val TAG = "RomFileReplacement"

    suspend fun downloadNewRom(
        context: Context,
        entry: SgwGameEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean,
    ): SgwReplaceResult = withContext(Dispatchers.IO) {
        val targetDirDoc = RomReplacementStorageHelper.resolveInstallDirectoryDoc(context)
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

            val (romPayload, cleanTargetName) = RomReplacementStorageHelper.prepareRomPayload(
                partFile,
                outcome.suggestedFileName,
                entry,
            )
            extractedTempFile = if (romPayload.absolutePath != partFile.absolutePath) romPayload else null
            RomReplacementStorageHelper.verifyRomPayload(
                romPayload,
                allowZipPayload = entry.platform == SgwPlatform.ALECK64,
            )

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

            RomReplacementStorageHelper.deleteMatchingFilesIgnoreCase(context, targetDirDoc, cleanTargetName)

            val writtenDoc = RomReplacementStorageHelper.writeVerifiedFileDirectly(
                context,
                targetDirDoc,
                romPayload,
                cleanTargetName,
            ) ?: return@withContext SgwReplaceResult(
                success = false,
                errorMessage = StormN64Application.appString(R.string.err_write_rom_failed),
            )

            val resolvedName = writtenDoc.name ?: cleanTargetName
            val inspected = (RomRepository.inspectUri(context, writtenDoc.uri, resolvedName) ?: inspectedPayload).copy(
                uriString = writtenDoc.uri.toString(),
                fileName = resolvedName,
            )

            val updatedCached = N64Prefs.getCachedRoms().toMutableList()
            val existingIdx = updatedCached.indexOfFirst { it.uriString == inspected.uriString }
            if (existingIdx >= 0) updatedCached[existingIdx] = inspected else updatedCached.add(inspected)
            N64Prefs.saveCachedRoms(updatedCached.distinctBy { it.uriString })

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
        val parentDirDoc = RomReplacementStorageHelper.resolveParentDirectoryForRom(context, oldUri)
            ?: return@withContext SgwReplaceResult(
                success = false,
                errorMessage = StormN64Application.appString(R.string.err_rom_dir_readonly),
            )

        val workDir = File(context.cacheDir, "sgw_stage").apply { mkdirs() }
        val partFile = File(workDir, "replace_${entry.id}_${entry.translationReleaseId ?: 0}.part")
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

            val (romPayload, cleanTargetName) = RomReplacementStorageHelper.prepareRomPayload(
                partFile,
                outcome.suggestedFileName,
                entry,
            )
            extractedTempFile = if (romPayload.absolutePath != partFile.absolutePath) romPayload else null

            RomReplacementStorageHelper.verifyRomPayload(
                romPayload,
                allowZipPayload = entry.platform == SgwPlatform.ALECK64,
            )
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

            val stagedRom = inspectedPayload.copy(
                fileName = cleanTargetName,
                isFavorite = oldRom.isFavorite,
                coreOverride = oldRom.coreOverride,
                softPatchUri = if (entry.hasTranslation) "" else oldRom.softPatchUri,
                lastPlayedEpochMs = oldRom.lastPlayedEpochMs,
                totalPlaySeconds = oldRom.totalPlaySeconds,
            )
            val (migratedSaves, migratedStates) = RomReplacementStorageHelper.migrateRomData(
                context,
                oldRom,
                stagedRom,
                parentDirDoc,
            )

            if (isCancelled() || !currentCoroutineContext().isActive) {
                return@withContext SgwReplaceResult(
                    success = false,
                    errorMessage = StormN64Application.appString(R.string.err_cancelled),
                )
            }

            var oldDeleted = true
            if (oldUri != null) {
                oldDeleted = RomReplacementStorageHelper.deleteDocumentSafely(context, oldUri)
                if (!oldDeleted && oldRom.fileName.equals(cleanTargetName, ignoreCase = true)) {
                    Log.w(TAG, "Primary delete failed for ${oldRom.uriString}, retrying deleteMatchingFilesIgnoreCase")
                    RomReplacementStorageHelper.deleteMatchingFilesIgnoreCase(context, parentDirDoc, cleanTargetName)
                    oldDeleted = parentDirDoc.listFiles().none {
                        !it.isDirectory && it.name?.equals(cleanTargetName, ignoreCase = true) == true
                    }
                }
                if (!oldDeleted) {
                    oldDeleted = RomReplacementStorageHelper.tryDirectFileDeleteFallback(
                        oldUri,
                        parentDirDoc,
                        oldRom.fileName,
                    )
                }
                if (!oldDeleted) {
                    Log.w(TAG, "Failed to delete old ROM before replacement: ${oldRom.uriString}")
                }
            }
            RomReplacementStorageHelper.deleteMatchingFilesIgnoreCase(context, parentDirDoc, cleanTargetName)

            val finalDoc = RomReplacementStorageHelper.writeVerifiedFileDirectly(
                context,
                parentDirDoc,
                romPayload,
                cleanTargetName,
            ) ?: return@withContext SgwReplaceResult(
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
                RomReplacementStorageHelper.migrateRomData(context, stagedRom, finalRom, parentDirDoc)
            }

            val existingCached = N64Prefs.getCachedRoms().toMutableList()
            existingCached.removeAll { it.uriString == oldRom.uriString }
            val existingNewIdx = existingCached.indexOfFirst { it.uriString == finalRom.uriString }
            if (existingNewIdx >= 0) {
                existingCached[existingNewIdx] = finalRom
            } else {
                existingCached.add(finalRom)
            }
            N64Prefs.saveCachedRoms(existingCached.distinctBy { it.uriString })
            N64Prefs.removeSgwInstalledMeta(oldRom.uriString)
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
                    N64Prefs.saveCachedRoms(cleaned)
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
        N64Prefs.saveSgwInstalledMeta(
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
}
