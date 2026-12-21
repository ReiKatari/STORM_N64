package com.stormn64.emulator.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object StormUserStorage {
    const val ROOT_FOLDER_NAME = "STORM N64"
    val STANDARD_SUBDIRS = listOf(
        "bios",
        "saves",
        "states",
        "cheats",
        "covers",
        "screenshots",
        "shaders",
        "bezels",
        "roms",
        "logs",
        "settings",
        "drivers",
        "cache",
    )

    private const val DEBOUNCE_MS = 15_000L
    private val ioScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val migrationRunning = AtomicBoolean(false)
    @Volatile
    private var lastEnsureElapsedMs: Long = 0L

    fun hasStoragePermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun isDirectoryWritable(dir: File): Boolean {
        return runCatching {
            if (!dir.exists() && !dir.mkdirs()) return@runCatching false
            if (!dir.isDirectory) return@runCatching false
            val probe = File(dir, ".storm_write_probe")
            if (probe.createNewFile() || probe.exists()) {
                probe.delete()
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun resolveRootDir(context: Context): File {
        if (hasStoragePermission(context)) {
            val extRoot = runCatching {
                File(Environment.getExternalStorageDirectory(), ROOT_FOLDER_NAME)
            }.getOrNull()
            if (extRoot != null && isDirectoryWritable(extRoot)) {
                return extRoot
            }
        }
        return (context.getExternalFilesDir(null) ?: context.filesDir).apply { mkdirs() }
    }

    fun resolveSubdir(context: Context, subdir: String): File {
        val root = resolveRootDir(context)
        return File(root, subdir).apply { mkdirs() }
    }

    fun ensureAndMigrateAsync(context: Context, force: Boolean = false) {
        val appCtx = context.applicationContext ?: context
        val now = SystemClock.elapsedRealtime()
        if (!force && lastEnsureElapsedMs > 0L && (now - lastEnsureElapsedMs) < DEBOUNCE_MS) {
            return
        }
        if (!migrationRunning.compareAndSet(false, true)) return
        ioScope.launch {
            try {
                val root = resolveRootDir(appCtx)
                STANDARD_SUBDIRS.forEach { sub ->
                    runCatching { File(root, sub).mkdirs() }
                }
                val coversCustom = File(File(root, "covers"), "custom").apply { mkdirs() }
                val externalLegacy = appCtx.getExternalFilesDir(null)
                val internalLegacy = appCtx.filesDir

                val directSubdirs = listOf("saves", "states", "bios", "shaders", "bezels", "screenshots")
                for (sub in directSubdirs) {
                    val dst = File(root, sub)
                    if (externalLegacy != null) copyTreeIfMissingOrNewer(File(externalLegacy, sub), dst)
                    copyTreeIfMissingOrNewer(File(internalLegacy, sub), dst)
                }
                if (externalLegacy != null) {
                    copyTreeIfMissingOrNewer(File(externalLegacy, "custom_covers"), coversCustom)
                }
                copyTreeIfMissingOrNewer(File(internalLegacy, "custom_covers"), coversCustom)
                lastEnsureElapsedMs = SystemClock.elapsedRealtime()
            } catch (_: Throwable) {
            } finally {
                migrationRunning.set(false)
            }
        }
    }

    private fun copyTreeIfMissingOrNewer(src: File, dst: File) {
        if (!src.isDirectory) return
        val srcCanon = runCatching { src.canonicalPath }.getOrNull()
        val dstCanon = runCatching { dst.canonicalPath }.getOrNull()
        if (srcCanon != null && srcCanon == dstCanon) return
        if (!dst.exists() && !dst.mkdirs()) return
        val children = src.listFiles() ?: return
        for (child in children) {
            val target = File(dst, child.name)
            if (child.isDirectory) {
                copyTreeIfMissingOrNewer(child, target)
            } else if (child.isFile) {
                val shouldCopy = !target.exists() ||
                    child.lastModified() > target.lastModified() ||
                    (child.length() > 0L && target.length() == 0L)
                if (shouldCopy) {
                    runCatching {
                        target.parentFile?.mkdirs()
                        child.copyTo(target, overwrite = true)
                        target.setLastModified(child.lastModified())
                    }
                }
            }
        }
    }
}
