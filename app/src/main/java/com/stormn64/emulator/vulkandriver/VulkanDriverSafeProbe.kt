package com.stormn64.emulator.vulkandriver

import android.content.Context
import com.stormn64.emulator.data.StormAtomicFile
import java.io.File

/**
 * One-shot crash-marker guard before loading a custom Vulkan driver.
 * If a previous probe/init crashed inside dlopen or ICD initialization, the lock
 * file remains on disk and the next run automatically reverts to the system driver.
 */
object VulkanDriverSafeProbe {
    private const val LOCK_FILE_NAME = "vk_driver_probe.lock"

    fun lockFile(context: Context): File = File(context.filesDir, LOCK_FILE_NAME)

    fun beginProbe(context: Context, driverPath: String): Boolean {
        if (driverPath.isBlank()) return true
        val lock = lockFile(context)
        if (lock.isFile) {
            val prevPath = runCatching { lock.readText(Charsets.UTF_8).trim() }.getOrDefault("")
            lock.delete()
            if (prevPath == driverPath.trim()) {
                return false
            }
        }
        StormAtomicFile.writeBytesAtomic(lock, driverPath.trim().toByteArray(Charsets.UTF_8))
        return true
    }

    fun endProbe(context: Context) {
        runCatching { lockFile(context).delete() }
    }

    inline fun <T> guardCustomDriver(
        context: Context,
        driverPath: String,
        onCrashReverted: () -> Unit,
        block: (effectiveDriverPath: String) -> T,
    ): T {
        if (driverPath.isBlank()) {
            return block("")
        }
        val safeToTry = beginProbe(context, driverPath)
        if (!safeToTry) {
            onCrashReverted()
            return block("")
        }
        return try {
            block(driverPath)
        } finally {
            endProbe(context)
        }
    }
}
