package com.stormn64.emulator.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.utils.RemovableStorageHelper
import java.io.File

sealed class RomDeleteResult {
    data object Success : RomDeleteResult()
    data object WritePermissionMissing : RomDeleteResult()
    data class Failed(val reason: String) : RomDeleteResult()
}

object RomDeletionHelper {

    fun deleteLocalRom(context: Context, rom: RomEntry): RomDeleteResult {
        if (rom.isCloudSgw) {
            return RomDeleteResult.Failed("Cloud SGW entry cannot be deleted from disk")
        }
        val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull()
            ?: return RomDeleteResult.Failed("Invalid ROM URI")

        val deletedFromStorage = when (uri.scheme) {
            null, "file" -> deletePhysicalFile(uri.path ?: rom.uriString)
            "content" -> deleteSafDocument(context, uri)
            else -> return RomDeleteResult.Failed("Unsupported URI scheme")
        }

        if (deletedFromStorage is RomDeleteResult.WritePermissionMissing) {
            return deletedFromStorage
        }
        if (deletedFromStorage is RomDeleteResult.Failed) {
            return deletedFromStorage
        }

        cleanupCachesAndMetadata(context, rom)
        return RomDeleteResult.Success
    }

    internal fun deleteLocalFileEntry(rom: RomEntry): RomDeleteResult {
        if (rom.isCloudSgw || rom.uriString.startsWith("sgw://", ignoreCase = true)) {
            return RomDeleteResult.Failed("Cloud SGW entry cannot be deleted from disk")
        }
        val raw = rom.uriString.trim()
        if (raw.startsWith("content://", ignoreCase = true)) {
            return RomDeleteResult.Failed("SAF content URI requires Context")
        }
        val path = if (raw.startsWith("file:", ignoreCase = true)) {
            runCatching { File(java.net.URI(raw)).path }.getOrElse { raw.removePrefix("file://") }
        } else {
            raw
        }
        return deletePhysicalFile(path)
    }

    private fun deletePhysicalFile(path: String): RomDeleteResult {
        val file = File(path)
        if (!file.exists()) {
            return RomDeleteResult.Success
        }
        val deleted = runCatching { file.delete() }.getOrDefault(false)
        return if (deleted || !file.exists()) {
            RomDeleteResult.Success
        } else {
            RomDeleteResult.Failed("Unable to delete local file")
        }
    }

    private fun deleteSafDocument(context: Context, uri: Uri): RomDeleteResult {
        val resolver = context.contentResolver
        val hasAnyWriteGrant = runCatching {
            resolver.persistedUriPermissions.any { it.isWritePermission }
        }.getOrDefault(false)

        if (runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrDefault(false)) {
            return RomDeleteResult.Success
        }

        val singleDoc = runCatching { DocumentFile.fromSingleUri(context, uri) }.getOrNull()
        if (singleDoc != null) {
            if (!singleDoc.exists()) return RomDeleteResult.Success
            if (runCatching { singleDoc.delete() }.getOrDefault(false)) {
                return RomDeleteResult.Success
            }
        }

        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        if (uri.authority == "com.android.externalstorage.documents" && !docId.isNullOrBlank()) {
            val matchingTree = runCatching {
                resolver.persistedUriPermissions.firstOrNull { perm ->
                    val treeId = runCatching { DocumentsContract.getTreeDocumentId(perm.uri) }.getOrNull()
                    treeId != null && docId.startsWith(treeId.substringBefore(':') + ":")
                }
            }.getOrNull()
            if (matchingTree != null && !matchingTree.isWritePermission) {
                return RomDeleteResult.WritePermissionMissing
            }
            if (matchingTree != null) {
                val docInTree = runCatching {
                    val built = DocumentsContract.buildDocumentUriUsingTree(matchingTree.uri, docId)
                    DocumentFile.fromSingleUri(context, built)
                }.getOrNull()
                if (docInTree != null && runCatching { docInTree.delete() }.getOrDefault(false)) {
                    return RomDeleteResult.Success
                }
            }
            val colonIdx = docId.indexOf(':')
            if (colonIdx > 0) {
                val vol = docId.substring(0, colonIdx)
                val rel = docId.substring(colonIdx + 1).trimStart('/')
                val rootPath = if (vol.equals("primary", ignoreCase = true)) {
                    Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"
                } else {
                    RemovableStorageHelper.getRemovableStoragePath(context, vol)
                }
                if (!rootPath.isNullOrBlank()) {
                    val f = if (rel.isEmpty()) File(rootPath) else File(rootPath, rel)
                    if (f.exists() && runCatching { f.delete() }.getOrDefault(false)) {
                        return RomDeleteResult.Success
                    }
                }
            }
        }

        return if (!hasAnyWriteGrant) {
            RomDeleteResult.WritePermissionMissing
        } else {
            RomDeleteResult.Failed("SAF provider refused delete")
        }
    }

    private fun cleanupCachesAndMetadata(context: Context, rom: RomEntry) {
        val storageKey = RomRepository.getRomStorageKey(rom)
        runCatching {
            File(File(context.cacheDir, "active_roms"), storageKey).deleteRecursively()
        }
        val remaining = N64Prefs.getCachedRoms().filterNot { it.uriString == rom.uriString }
        N64Prefs.saveCachedRoms(remaining)
        N64Prefs.removeSgwInstalledMeta(rom.uriString)
    }
}
