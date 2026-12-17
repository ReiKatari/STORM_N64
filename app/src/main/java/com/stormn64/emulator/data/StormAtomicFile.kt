package com.stormn64.emulator.data

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.CRC32

/**
 * Crash-safe atomic file writer using temporary file + fd.sync() + atomic rename,
 * plus optional 12-byte CRC32 integrity trailer ("STMC" + payloadSize + crc32).
 */
object StormAtomicFile {
    private val MAGIC = byteArrayOf('S'.code.toByte(), 'T'.code.toByte(), 'M'.code.toByte(), 'C'.code.toByte())
    private const val TRAILER_BYTES = 12

    fun writeAtomic(dest: File, writer: (OutputStream) -> Unit): Boolean {
        val parent = dest.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val tmp = File(parent, "${dest.name}.tmp")
        return runCatching {
            FileOutputStream(tmp).use { fos ->
                writer(fos)
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (!tmp.renameTo(dest)) {
                FileOutputStream(dest).use { out ->
                    tmp.inputStream().use { input -> input.copyTo(out) }
                    out.flush()
                    runCatching { out.fd.sync() }
                }
                tmp.delete()
            }
            true
        }.getOrElse {
            tmp.delete()
            false
        }
    }

    fun writeBytesAtomic(dest: File, bytes: ByteArray): Boolean =
        writeAtomic(dest) { it.write(bytes) }

    fun crc32(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Long {
        val crc = CRC32()
        crc.update(data, offset, length)
        return crc.value
    }

    fun appendCrc32Trailer(payload: ByteArray): ByteArray {
        val out = ByteArray(payload.size + TRAILER_BYTES)
        System.arraycopy(payload, 0, out, 0, payload.size)
        val n = payload.size
        out[n + 0] = MAGIC[0]
        out[n + 1] = MAGIC[1]
        out[n + 2] = MAGIC[2]
        out[n + 3] = MAGIC[3]
        writeLe32(out, n + 4, n.toLong())
        writeLe32(out, n + 8, crc32(payload))
        return out
    }

    fun writeBytesWithCrc32(dest: File, payload: ByteArray): Boolean =
        writeBytesAtomic(dest, appendCrc32Trailer(payload))

    fun readBytesVerifyCrc32(src: File): ByteArray? {
        if (!src.isFile || src.length() <= 0L) return null
        val raw = runCatching { src.readBytes() }.getOrNull() ?: return null
        if (raw.size > TRAILER_BYTES) {
            val t = raw.size - TRAILER_BYTES
            val hasMagic = raw[t + 0] == MAGIC[0] &&
                raw[t + 1] == MAGIC[1] &&
                raw[t + 2] == MAGIC[2] &&
                raw[t + 3] == MAGIC[3]
            if (hasMagic) {
                val storedSize = readLe32(raw, t + 4)
                val storedCrc = readLe32(raw, t + 8)
                if (storedSize != t.toLong()) return null
                if (crc32(raw, 0, t) != storedCrc) return null
                return raw.copyOf(t)
            }
        }
        return raw
    }

    private fun writeLe32(dst: ByteArray, offset: Int, value: Long) {
        dst[offset + 0] = (value and 0xFFL).toByte()
        dst[offset + 1] = ((value ushr 8) and 0xFFL).toByte()
        dst[offset + 2] = ((value ushr 16) and 0xFFL).toByte()
        dst[offset + 3] = ((value ushr 24) and 0xFFL).toByte()
    }

    private fun readLe32(src: ByteArray, offset: Int): Long {
        return (src[offset + 0].toLong() and 0xFFL) or
            ((src[offset + 1].toLong() and 0xFFL) shl 8) or
            ((src[offset + 2].toLong() and 0xFFL) shl 16) or
            ((src[offset + 3].toLong() and 0xFFL) shl 24)
    }
}
