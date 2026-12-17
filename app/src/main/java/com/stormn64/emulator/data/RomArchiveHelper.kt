package com.stormn64.emulator.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.stormn64.emulator.model.RomEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream

internal object RomArchiveHelper {

    fun resolveSafFileSize(context: Context, uri: Uri): Long {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        val sz = cursor.getLong(idx)
                        if (sz > 0L) return sz
                    }
                }
            }
        }
        runCatching {
            DocumentFile.fromSingleUri(context, uri)?.length()?.takeIf { it > 0L }?.let { return it }
        }
        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                if (pfd.statSize > 0L) return pfd.statSize
            }
        }
        return 0L
    }

    fun readHeaderPrefix(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream(minOf(maxBytes, 16 * 1024))
        val buf = ByteArray(8192)
        var total = 0
        while (total < maxBytes) {
            val toRead = minOf(buf.size, maxBytes - total)
            val rd = input.read(buf, 0, toRead)
            if (rd <= 0) break
            out.write(buf, 0, rd)
            total += rd
        }
        return out.toByteArray()
    }

    fun extractAllSevenZEntries(context: Context, uri: Uri, romCacheDir: File): File? {
        val tmpArchive = File.createTempFile("storm_n64_", ".7z", context.cacheDir)
        var bestFile: File? = null
        var bestPrio = -1
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmpArchive).use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
            } ?: return null
            SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val entry = sz.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val entryBase = entry.name.replace('\\', '/').substringAfterLast('/')
                    if (entryBase.isBlank()) continue
                    val safeName = sanitizeCacheFileName(entryBase)
                    val dst = File(romCacheDir, safeName)
                    FileOutputStream(dst).use { out ->
                        var remaining = entry.size
                        while (remaining > 0L) {
                            val toRead = minOf(buf.size.toLong(), remaining).toInt()
                            val rd = sz.read(buf, 0, toRead)
                            if (rd <= 0) break
                            out.write(buf, 0, rd)
                            remaining -= rd
                        }
                    }
                    val prio = romArchivePriority(entryBase)
                    if (dst.isFile && dst.length() > 0L && prio > bestPrio) {
                        bestPrio = prio
                        bestFile = dst
                    }
                }
            }
        } finally {
            tmpArchive.delete()
        }
        return bestFile
    }

    fun trimActiveRomsCache(activeRoot: File, maxBytes: Long, keepDir: File) {
        val children = activeRoot.listFiles() ?: return
        fun dirSize(f: File): Long =
            if (f.isFile) f.length() else f.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        var total = children.sumOf { dirSize(it) }
        if (total <= maxBytes) return
        val keepCanon = runCatching { keepDir.canonicalPath }.getOrDefault(keepDir.absolutePath)
        val victims = children
            .filter { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) != keepCanon }
            .sortedBy { it.lastModified() }
        for (victim in victims) {
            if (total <= maxBytes) break
            val sz = dirSize(victim)
            val deleted = if (victim.isDirectory) victim.deleteRecursively() else victim.delete()
            if (deleted) total -= sz
        }
    }

    fun romArchivePriority(entryName: String): Int {
        val base = entryName.substringAfterLast('/').lowercase(Locale.ROOT)
        val ext = base.substringAfterLast('.', "")
        if (base.contains("pifdata") || base.contains("normpnt") || base.contains("normslp") || base == "ipl.n64") return 0
        return when (ext) {
            "z64", "n64", "v64" -> 100
            "ndd", "d64" -> 95
            "wad", "cmd", "app" -> 90
            "u3", "u1" -> 80
            "rom", "bin" -> 40
            else -> 10
        }
    }

    fun extractSafHeaderBytes(
        context: Context,
        uri: Uri,
        name: String,
        ext: String,
        maxBytes: Int,
    ): Pair<ByteArray, String>? {
        if (ext == "zip") {
            var bestHeader: ByteArray? = null
            var bestName = ""
            var bestPrio = -1
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val prio = romArchivePriority(entry.name)
                        if (prio > bestPrio) {
                            val prefix = readHeaderPrefix(zis, maxBytes)
                            if (prefix.isNotEmpty()) {
                                bestPrio = prio
                                bestHeader = prefix
                                bestName = entry.name.substringAfterLast('/')
                            }
                        }
                    }
                }
            }
            val finalHeader = bestHeader
            if (finalHeader != null) return finalHeader to bestName
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val prefix = readHeaderPrefix(stream, maxBytes)
                if (prefix.isNotEmpty()) return prefix to name
            }
            return null
        }

        if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_n64_", ".7z", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmpArchive).use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
                } ?: return null
                var bestHeader: ByteArray? = null
                var bestName = ""
                var bestPrio = -1
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val prio = romArchivePriority(entry.name)
                        if (prio > bestPrio && entry.size > 0L) {
                            val toRead = minOf(entry.size, maxBytes.toLong()).toInt()
                            val bytes = ByteArray(toRead)
                            var offset = 0
                            while (offset < bytes.size) {
                                val rd = sz.read(bytes, offset, bytes.size - offset)
                                if (rd <= 0) break
                                offset += rd
                            }
                            if (offset > 0) {
                                bestPrio = prio
                                bestHeader = if (offset == bytes.size) bytes else bytes.copyOf(offset)
                                bestName = entry.name.substringAfterLast('/')
                            }
                        }
                    }
                }
                val finalHeader = bestHeader
                if (finalHeader != null) return finalHeader to bestName
            } finally {
                tmpArchive.delete()
            }
            return null
        }

        val prefix = context.contentResolver.openInputStream(uri)?.use {
            readHeaderPrefix(it, maxBytes)
        } ?: return null
        return if (prefix.isNotEmpty()) prefix to name else null
    }

    fun sanitizeCacheFileName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._ ()-]"), "_")

    fun stagePaired64DdCart(
        context: Context,
        diskUri: Uri,
        rom: RomEntry,
        romCacheDir: File,
    ) {
        val cartExts = setOf("z64", "n64", "v64")
        val alreadyStaged = romCacheDir.listFiles()?.any { f ->
            f.isFile && f.length() > 0L && f.extension.lowercase(Locale.ROOT) in cartExts
        } == true
        if (alreadyStaged) return

        val cachedRoms = N64Prefs.getCachedRoms()
        val candidateUriAndName: Pair<Uri, String>? = run {
            val pairedStr = rom.pairedCartUri.takeIf { it.isNotBlank() }
            if (pairedStr != null) {
                val pUri = Uri.parse(pairedStr)
                val knownName = cachedRoms.firstOrNull { it.uriString == pairedStr }?.fileName
                    ?: RomRepository.resolveFileName(context, pUri)
                return@run pUri to knownName
            }
            val diskParent = RomRepository.parentFolderKey(rom.uriString)
            val siblingCarts = cachedRoms.filter {
                RomRepository.parentFolderKey(it.uriString) == diskParent &&
                    it.fileName.substringAfterLast('.', "").lowercase(Locale.ROOT) in cartExts
            }
            RomRepository.findMatching64DdCart(rom, siblingCarts)?.let { best ->
                return@run Uri.parse(best.uriString) to best.fileName
            }
            if (diskUri.scheme == "content") {
                findSafSiblingCart(context, diskUri, rom, cartExts)?.let { return@run it }
            }
            null
        }
        val (cartUri, cartName) = candidateUriAndName ?: return
        val dst = File(romCacheDir, sanitizeCacheFileName(cartName))
        if (dst.isFile && dst.length() > 0L) return
        runCatching {
            context.contentResolver.openInputStream(cartUri)?.use { input ->
                FileOutputStream(dst).use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
            }
        }
        if (!dst.isFile || dst.length() == 0L) runCatching { dst.delete() }
    }

    private fun findSafSiblingCart(
        context: Context,
        diskUri: Uri,
        rom: RomEntry,
        cartExts: Set<String>,
    ): Pair<Uri, String>? {
        val diskDocId = runCatching { DocumentsContract.getDocumentId(diskUri) }.getOrNull()
        val authority = diskUri.authority ?: return null
        val parentDir = findSafParentDir(context, diskUri, authority, diskDocId) ?: return null
        val diskStem = RomRepository.normalize64DdPairStem(rom.fileName)
        if (diskStem.isBlank()) return null

        var bestPair: Pair<Uri, String>? = null
        var bestScore = 0
        val children = runCatching { parentDir.listFiles() }.getOrDefault(emptyArray())
        for (child in children) {
            if (!child.isFile) continue
            val cname = child.name ?: continue
            val cext = cname.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (cext !in cartExts) continue
            val cartStem = RomRepository.normalize64DdPairStem(cname)
            if (cartStem.isBlank()) continue
            val score = when {
                diskStem == cartStem -> 100
                diskStem.startsWith(cartStem) || cartStem.startsWith(diskStem) -> 70
                else -> 0
            }
            if (score > bestScore) {
                bestScore = score
                bestPair = child.uri to cname
            }
        }
        return bestPair
    }

    private fun findSafParentDir(
        context: Context,
        childUri: Uri,
        authority: String,
        childDocId: String?,
    ): DocumentFile? {
        val candidateTrees = buildList {
            for (folderStr in N64Prefs.getRomFolders()) {
                runCatching { Uri.parse(folderStr) }.getOrNull()?.let { add(it) }
            }
            runCatching { context.contentResolver.persistedUriPermissions }.getOrNull().orEmpty().forEach { perm ->
                if (perm.isReadPermission) add(perm.uri)
            }
        }.filter { it.scheme == "content" && it.authority == authority }.distinct()

        if (!childDocId.isNullOrBlank()) {
            val parentDocId = when {
                '/' in childDocId -> childDocId.substringBeforeLast('/')
                ':' in childDocId -> childDocId.substringBefore(':') + ":"
                else -> ""
            }
            if (parentDocId.isNotBlank()) {
                findSafDirectoryForDocId(context, candidateTrees, authority, parentDocId)?.let { return it }
            }
        }

        for (treeUri in candidateTrees) {
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: continue
            if (!rootDoc.exists() || !rootDoc.isDirectory) continue
            findParentByTraversal(rootDoc, childUri, childDocId, depth = 0)?.let { return it }
        }
        return null
    }

    private fun findParentByTraversal(
        dir: DocumentFile,
        targetUri: Uri,
        targetDocId: String?,
        depth: Int,
    ): DocumentFile? {
        if (depth > 6) return null
        val children = runCatching { dir.listFiles() }.getOrDefault(emptyArray())
        for (child in children) {
            if (child.isDirectory) {
                findParentByTraversal(child, targetUri, targetDocId, depth + 1)?.let { return it }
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

    private fun findSafDirectoryForDocId(
        context: Context,
        candidateTrees: List<Uri>,
        authority: String,
        targetDocId: String,
    ): DocumentFile? {
        for (treeUri in candidateTrees) {
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull() ?: continue
            val rootId = runCatching { DocumentsContract.getDocumentId(rootDoc.uri) }.getOrNull() ?: continue
            if (rootId == targetDocId) return rootDoc
            if (targetDocId.startsWith("$rootId/")) {
                var cur: DocumentFile = rootDoc
                val segments = targetDocId.removePrefix("$rootId/").split('/').filter { it.isNotBlank() }
                for (seg in segments) {
                    cur = runCatching { cur.findFile(seg) }.getOrNull() ?: break
                }
                val curId = runCatching { DocumentsContract.getDocumentId(cur.uri) }.getOrNull()
                if (cur.isDirectory && curId == targetDocId) return cur
            }
            val directTreeUri = runCatching { DocumentsContract.buildDocumentUriUsingTree(treeUri, targetDocId) }.getOrNull()
            val directDoc = directTreeUri?.let { runCatching { DocumentFile.fromTreeUri(context, it) }.getOrNull() }
            if (directDoc != null && directDoc.exists() && directDoc.isDirectory) {
                return directDoc
            }
        }
        return runCatching {
            val fallbackTree = DocumentsContract.buildTreeDocumentUri(authority, targetDocId)
            DocumentFile.fromTreeUri(context, fallbackTree)?.takeIf { it.isDirectory }
        }.getOrNull()
    }
}
