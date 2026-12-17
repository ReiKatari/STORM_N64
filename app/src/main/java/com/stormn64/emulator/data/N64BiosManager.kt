package com.stormn64.emulator.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipInputStream

data class N64BiosEntryStatus(
    val key: String,
    val fileName: String,
    val requiredFor: String,
    val source: String, // "USER_OVERRIDE", "BUILT_IN", or "MISSING"
    val path: String,
    val sizeBytes: Long,
    val crc32Hex: String,
    val sha256Hex: String,
    val isVerified: Boolean,
)


internal object N64BiosManager {
    private val biosExtractLock = Any()

    private data class BiosCatalogEntry(
        val key: String,
        val assetRelPath: String,
        val fileName: String,
        val requiredFor: String,
        val expectedSizeBytes: Long,
        val verifiedCrc32: String,
        val verifiedSha256: String,
    )

    private val BIOS_CATALOG = listOf(
        BiosCatalogEntry(
            key = "64dd_jpn",
            assetRelPath = "64dd/64DD_IPL_JPN.bin",
            fileName = "64DD_IPL_JPN.bin",
            requiredFor = "Nintendo 64DD (Japan IPL)",
            expectedSizeBytes = 4194304L,
            verifiedCrc32 = "7f933ce2",
            verifiedSha256 = "806400ec0df94b0755de6c5b8249d6b6a9866124c5ddbdac198bde22499bfb8b",
        ),
        BiosCatalogEntry(
            key = "64dd_usa",
            assetRelPath = "64dd/64DD_IPL_USA.bin",
            fileName = "64DD_IPL_USA.bin",
            requiredFor = "Nintendo 64DD (USA IPL)",
            expectedSizeBytes = 4194304L,
            verifiedCrc32 = "d0f567ca",
            verifiedSha256 = "e9fec87a45fba02399e88064b9e2f8cf0f2106e351c58279a87f05da5bc984ad",
        ),
        BiosCatalogEntry(
            key = "pif_ntsc",
            assetRelPath = "pif/pifdata_ntsc.bin",
            fileName = "pifdata_ntsc.bin",
            requiredFor = "N64 PIF Boot ROM (NTSC)",
            expectedSizeBytes = 1984L,
            verifiedCrc32 = "0aa20b09",
            verifiedSha256 = "fa7b09795ef1e54461e59f6f2d902368133e3f1cd980e34383e6a780d74beffd",
        ),
        BiosCatalogEntry(
            key = "pif_pal",
            assetRelPath = "pif/pifdata_pal.bin",
            fileName = "pifdata_pal.bin",
            requiredFor = "N64 PIF Boot ROM (PAL)",
            expectedSizeBytes = 1984L,
            verifiedCrc32 = "d6650859",
            verifiedSha256 = "79c81fffae934b6df251da6c3a394f52c6a0eaa07115a3b9677743e3c1335f4a",
        ),
        BiosCatalogEntry(
            key = "pif_brazil",
            assetRelPath = "pif/pifdata_brazil.bin",
            fileName = "pifdata_brazil.bin",
            requiredFor = "N64 PIF Boot ROM (PAL-M Brazil)",
            expectedSizeBytes = 1984L,
            verifiedCrc32 = "d5edc21d",
            verifiedSha256 = "3a1d7f917ab310f583c1ce95b615e1497868c8e1650f11bb2b62b13ae45d2e8e",
        ),
        BiosCatalogEntry(
            key = "aleck64",
            assetRelPath = "aleck64.zip",
            fileName = "aleck64.zip",
            requiredFor = "Seta Aleck 64 Arcade BIOS",
            expectedSizeBytes = 1826L,
            verifiedCrc32 = "51015e32",
            verifiedSha256 = "9785ce8820981de663ad9114c11ed0b70f548c80c4eb699b56745ddc3d106673",
        ),
    )

    private const val MAX_BIOS_IMPORT_BYTES = 8 * 1024 * 1024


    fun bundledBiosDir(context: Context): File =
        File(context.filesDir, "bios").apply { mkdirs() }

    private fun userOverrideFile(dir: File, assetRelPath: String): File {
        val target = File(dir, assetRelPath)
        return File(target.parentFile ?: dir, "${target.name}.user")
    }

    private fun writeBytesAtomically(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile ?: target, "${target.name}.tmp")
        try {
            tmp.writeBytes(bytes)
            if (target.exists()) runCatching { target.delete() }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } finally {
            if (tmp.exists()) runCatching { tmp.delete() }
        }
    }

    fun ensureBundledBiosExtracted(context: Context) {
        synchronized(biosExtractLock) {
            val dir = bundledBiosDir(context)
            for (entry in BIOS_CATALOG) {
                val overrideFile = userOverrideFile(dir, entry.assetRelPath)
                val activeFile = File(dir, entry.assetRelPath)
                if (overrideFile.isFile && overrideFile.length() > 0L && (!activeFile.isFile || activeFile.length() == 0L)) {
                    runCatching { writeBytesAtomically(activeFile, overrideFile.readBytes()) }
                }
            }

            fun walk(assetRel: String) {
                val children = runCatching { context.assets.list(assetRel) }.getOrNull() ?: return
                if (children.isEmpty()) {
                    val rel = assetRel.removePrefix("bios/").trimStart('/')
                    if (rel.isEmpty()) return
                    val overrideFile = userOverrideFile(dir, rel)
                    if (overrideFile.isFile && overrideFile.length() > 0L) return
                    val dst = File(dir, rel)
                    if (dst.isFile && dst.length() > 0L) return
                    dst.parentFile?.mkdirs()
                    runCatching {
                        val bytes = context.assets.open(assetRel).use { it.readBytes() }
                        if (bytes.isNotEmpty()) {
                            writeBytesAtomically(dst, bytes)
                        }
                    }
                    return
                }
                for (child in children) {
                    walk("$assetRel/$child")
                }
            }
            walk("bios")

            val aliasJson = runCatching {
                context.assets.open("bios/bios_aliases.json").bufferedReader().use { it.readText() }
            }.getOrNull()
            if (!aliasJson.isNullOrBlank()) {
                runCatching {
                    val root = JSONObject(aliasJson)
                    val arr = root.optJSONArray("uniqueAssets")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val srcRel = item.optString("assetPath").trim()
                            if (srcRel.isEmpty()) continue
                            val srcFile = File(dir, srcRel)
                            if (!srcFile.isFile || srcFile.length() == 0L) continue
                            val targets = item.optJSONArray("targetPaths") ?: continue
                            for (j in 0 until targets.length()) {
                                val dstRel = targets.optString(j).trim()
                                if (dstRel.isEmpty() || dstRel == srcRel) continue
                                val dstFile = File(dir, dstRel)
                                if (!dstFile.isFile || dstFile.length() == 0L) {
                                    dstFile.parentFile?.mkdirs()
                                    runCatching { srcFile.copyTo(dstFile, overwrite = false) }
                                }
                            }
                        }
                    }
                }
            }

            val jpnCanonical = File(dir, "64dd/64DD_IPL_JPN.bin")
            val ddIpl = File(dir, "64DD_IPL.bin")
            if ((!ddIpl.isFile || ddIpl.length() == 0L) && jpnCanonical.isFile && jpnCanonical.length() >= 4096L) {
                runCatching { jpnCanonical.copyTo(ddIpl, overwrite = false) }
            }
            val mupenIpl = File(dir, "Mupen64plus/IPL.n64")
            if ((!mupenIpl.isFile || mupenIpl.length() == 0L) && ddIpl.isFile && ddIpl.length() >= 4096L) {
                mupenIpl.parentFile?.mkdirs()
                runCatching { ddIpl.copyTo(mupenIpl, overwrite = false) }
            }
            val aleckZip = File(dir, "aleck64.zip")
            if (aleckZip.isFile) {
                extractAleck64ZipEntries(aleckZip, dir)
            }
        }
    }

    private fun extractAleck64ZipEntries(aleckZip: File, dir: File) {
        runCatching {
            ZipInputStream(aleckZip.inputStream()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val base = entry.name.substringAfterLast('/')
                    if (base.isBlank()) continue
                    val outFile = File(dir, base)
                    if (!outFile.isFile || outFile.length() == 0L) {
                        outFile.outputStream().use { zis.copyTo(it) }
                    }
                }
            }
        }
    }

    private fun resolveBiosCatalogEntry(key: String): BiosCatalogEntry {
        val norm = key.trim().lowercase(Locale.ROOT)
        return BIOS_CATALOG.firstOrNull {
            it.key == norm || it.fileName.equals(key.trim(), ignoreCase = true)
        } ?: throw IllegalArgumentException("Unknown BIOS key: $key")
    }

    private fun buildBiosEntryStatus(context: Context, catalog: BiosCatalogEntry): N64BiosEntryStatus {
        val dir = bundledBiosDir(context)
        val overrideFile = userOverrideFile(dir, catalog.assetRelPath)
        val activeFile = File(dir, catalog.assetRelPath)
        if (!activeFile.isFile || activeFile.length() == 0L) {
            ensureBundledBiosExtracted(context)
        }
        val source = when {
            overrideFile.isFile && overrideFile.length() > 0L -> "USER_OVERRIDE"
            activeFile.isFile && activeFile.length() > 0L -> "BUILT_IN"
            else -> "MISSING"
        }
        if (source == "MISSING" || !activeFile.isFile) {
            return N64BiosEntryStatus(
                key = catalog.key,
                fileName = catalog.fileName,
                requiredFor = catalog.requiredFor,
                source = "MISSING",
                path = activeFile.absolutePath,
                sizeBytes = 0L,
                crc32Hex = "",
                sha256Hex = "",
                isVerified = false,
            )
        }
        val bytes = runCatching { activeFile.readBytes() }.getOrNull() ?: ByteArray(0)
        if (bytes.isEmpty()) {
            return N64BiosEntryStatus(
                key = catalog.key,
                fileName = catalog.fileName,
                requiredFor = catalog.requiredFor,
                source = "MISSING",
                path = activeFile.absolutePath,
                sizeBytes = 0L,
                crc32Hex = "",
                sha256Hex = "",
                isVerified = false,
            )
        }
        val sizeBytes = bytes.size.toLong()
        val crc = CRC32().apply { update(bytes) }.value
        val crc32Hex = String.format(Locale.US, "%08x", crc)
        val sha256Bytes = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sha256Hex = sha256Bytes.joinToString("") { String.format(Locale.US, "%02x", it.toInt() and 0xFF) }
        val isVerified = sizeBytes == catalog.expectedSizeBytes && (
            crc32Hex.equals(catalog.verifiedCrc32, ignoreCase = true) ||
                sha256Hex.equals(catalog.verifiedSha256, ignoreCase = true)
            )
        return N64BiosEntryStatus(
            key = catalog.key,
            fileName = catalog.fileName,
            requiredFor = catalog.requiredFor,
            source = source,
            path = activeFile.absolutePath,
            sizeBytes = sizeBytes,
            crc32Hex = crc32Hex,
            sha256Hex = sha256Hex,
            isVerified = isVerified,
        )
    }

    fun getBiosStatuses(context: Context): List<N64BiosEntryStatus> =
        BIOS_CATALOG.map { buildBiosEntryStatus(context, it) }

    fun importCustomBios(context: Context, key: String, uri: Uri): Result<N64BiosEntryStatus> = runCatching {
        val catalog = resolveBiosCatalogEntry(key)
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (total <= MAX_BIOS_IMPORT_BYTES) {
                val toRead = minOf(buf.size, MAX_BIOS_IMPORT_BYTES + 1 - total)
                val rd = input.read(buf, 0, toRead)
                if (rd <= 0) break
                out.write(buf, 0, rd)
                total += rd
            }
            out.toByteArray()
        } ?: error("Unable to read BIOS file")

        if (bytes.isEmpty() || bytes.size > MAX_BIOS_IMPORT_BYTES) {
            throw IllegalArgumentException("Invalid BIOS size: ${bytes.size} bytes")
        }

        val dir = bundledBiosDir(context)
        val overrideFile = userOverrideFile(dir, catalog.assetRelPath)
        val activeFile = File(dir, catalog.assetRelPath)
        synchronized(biosExtractLock) {
            writeBytesAtomically(overrideFile, bytes)
            writeBytesAtomically(activeFile, bytes)
            if (catalog.key == "64dd_jpn") {
                writeBytesAtomically(File(dir, "64DD_IPL.bin"), bytes)
                writeBytesAtomically(File(dir, "Mupen64plus/IPL.n64"), bytes)
            } else if (catalog.key == "aleck64") {
                extractAleck64ZipEntries(activeFile, dir)
            }
        }
        if (N64Prefs.isInitialized()) {
            when (catalog.key) {
                "64dd_jpn", "64dd_usa" -> N64Prefs.updateCoreConfig { it.copy(bios64ddIplPath = activeFile.absolutePath) }
                "aleck64" -> N64Prefs.updateCoreConfig { it.copy(biosAleck64Path = activeFile.absolutePath) }
            }
        }
        buildBiosEntryStatus(context, catalog)
    }

    fun resetBiosToBuiltIn(context: Context, key: String): N64BiosEntryStatus {
        val catalog = resolveBiosCatalogEntry(key)
        val dir = bundledBiosDir(context)
        val overrideFile = userOverrideFile(dir, catalog.assetRelPath)
        val activeFile = File(dir, catalog.assetRelPath)
        synchronized(biosExtractLock) {
            if (overrideFile.exists()) runCatching { overrideFile.delete() }
            val builtInBytes = runCatching {
                context.assets.open("bios/${catalog.assetRelPath}").use { it.readBytes() }
            }.getOrNull()
            if (builtInBytes != null && builtInBytes.isNotEmpty()) {
                writeBytesAtomically(activeFile, builtInBytes)
                if (catalog.key == "64dd_jpn") {
                    writeBytesAtomically(File(dir, "64DD_IPL.bin"), builtInBytes)
                    writeBytesAtomically(File(dir, "Mupen64plus/IPL.n64"), builtInBytes)
                } else if (catalog.key == "aleck64") {
                    extractAleck64ZipEntries(activeFile, dir)
                }
            } else if (activeFile.exists()) {
                runCatching { activeFile.delete() }
            }
        }
        if (N64Prefs.isInitialized()) {
            val resolvedPath = if (activeFile.isFile) activeFile.absolutePath else ""
            when (catalog.key) {
                "64dd_jpn" -> N64Prefs.updateCoreConfig { it.copy(bios64ddIplPath = resolvedPath) }
                "aleck64" -> N64Prefs.updateCoreConfig { it.copy(biosAleck64Path = resolvedPath) }
            }
        }
        return buildBiosEntryStatus(context, catalog)
    }


}
