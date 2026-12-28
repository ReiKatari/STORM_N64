package com.stormn64.emulator.ui.emulator

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.data.StormAtomicFile
import com.stormn64.emulator.model.RomEntry
import ru.stormgames.n64.NativeCore
import java.io.File
import java.io.FileOutputStream
import kotlin.concurrent.withLock

/**
 * Manages save/load/delete state slots, RA progress snapshots, reusable zero-alloc BGRA->ARGB
 * pause thumbnails, screenshots, soft patching, Transfer Pak/64DD URI materialization, and SRAM.
 */
internal class EmulatorSaveStateManager(
    private val context: Context,
    private val controller: EmulatorController,
) {
    val rewindFramesState = mutableIntStateOf(0)
    val livePauseFrameState = mutableStateOf<Bitmap?>(null)

    private var reusablePauseBitmap: Bitmap? = null
    private var reusablePausePixels: IntArray? = null
    private var reusableCapturePixels: IntArray? = null
    private val materializedUriCache = HashMap<String, String>()
    @Volatile private var lastPeriodicSaveMs: Long = 0L
    private val autoSavedOnExit = java.util.concurrent.atomic.AtomicBoolean(false)

    fun performAutoLoadOnStartLocked(h: Long, rom: RomEntry, isHardcore: Boolean) {
        lastPeriodicSaveMs = System.currentTimeMillis()
        autoSavedOnExit.set(false)
        val cfg = N64Prefs.coreConfigState.value
        if (!cfg.autoLoadOnStart || isHardcore || h == 0L) return
        val file = RomRepository.getStateFile(context, rom, 0)
        if (!file.exists() || file.length() <= 0L) return
        if (NativeCore.nativeLoadStateFile(h, file.absolutePath) == 0) {
            controller.surfaceHost.requestVideoRender()
        }
    }

    fun performAutoSaveIfConfigured(force: Boolean) {
        val rom = controller.romEntry ?: return
        if (controller.raBridge.raHardcoreActive.get()) return
        val cfg = N64Prefs.coreConfigState.value
        val now = System.currentTimeMillis()
        val shouldSave = if (force) {
            cfg.autoSaveOnExit && autoSavedOnExit.compareAndSet(false, true)
        } else {
            val min = cfg.periodicAutoSaveMin
            min > 0 && (now - lastPeriodicSaveMs) >= min * 60_000L
        }
        if (!shouldSave) return
        val file = RomRepository.getStateFile(context, rom, 0)
        file.parentFile?.mkdirs()
        controller.coreLock.withLock {
            val h = controller.nativeHandle
            if (h != 0L) {
                NativeCore.nativeSaveStateFile(h, file.absolutePath)
                lastPeriodicSaveMs = now
            }
        }
    }

    fun saveStateSlot(slot: Int) {
        val rom = controller.romEntry ?: return
        val file = RomRepository.getStateFile(context, rom, slot)
        val thumbFile = RomRepository.getStateThumbFile(context, rom, slot)
        file.parentFile?.mkdirs()
        val tmpFile = File(file.parentFile, "${file.name}.tmp")
        controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h == 0L) return
            if (NativeCore.nativeSaveStateFile(h, tmpFile.absolutePath) == 0 && tmpFile.isFile) {
                val stateBytes = runCatching { tmpFile.readBytes() }.getOrNull()
                val committed = if (stateBytes != null && stateBytes.isNotEmpty()) {
                    runCatching { FileOutputStream(tmpFile, true).use { it.fd.sync() } }
                    val moved = tmpFile.renameTo(file) || StormAtomicFile.writeBytesAtomic(file, stateBytes)
                    tmpFile.delete()
                    if (moved) {
                        val crcBytes = ByteArray(8)
                        val crc = StormAtomicFile.crc32(stateBytes)
                        val len = stateBytes.size.toLong()
                        for (b in 0..3) {
                            crcBytes[b] = ((len ushr (b * 8)) and 0xFFL).toByte()
                            crcBytes[b + 4] = ((crc ushr (b * 8)) and 0xFFL).toByte()
                        }
                        StormAtomicFile.writeBytesAtomic(File("${file.absolutePath}.crc32"), crcBytes)
                    }
                    moved
                } else {
                    tmpFile.delete()
                    false
                }
                if (!committed) return
                val progFile = File("${file.absolutePath}.raprog")
                if (controller.raBridge.raSessionState.value != null) {
                    val progBytes = NativeCore.raSerializeProgress(h)
                    if (progBytes != null && progBytes.isNotEmpty()) {
                        StormAtomicFile.writeBytesWithCrc32(progFile, progBytes)
                    } else if (progFile.exists()) {
                        progFile.delete()
                    }
                }
                captureFrameIntoBitmap(h)?.let { bmp ->
                    StormAtomicFile.writeAtomic(thumbFile) { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                    bmp.recycle()
                }
                controller.showToast(
                    if (slot == 0) context.getString(R.string.toast_quicksave_ok)
                    else context.getString(R.string.toast_slot_saved_fmt, slot),
                )
            } else {
                tmpFile.delete()
            }
        }
    }

    fun loadStateSlot(slot: Int) {
        if (controller.raBridge.raHardcoreActive.get()) {
            controller.showToast(context.getString(R.string.ra_hardcore_blocked_load_state))
            return
        }
        val rom = controller.romEntry ?: return
        val file = RomRepository.getStateFile(context, rom, slot)
        if (!file.exists()) {
            controller.showToast(context.getString(R.string.toast_slot_empty_fmt, slot))
            return
        }
        val crcFile = File("${file.absolutePath}.crc32")
        if (crcFile.isFile && crcFile.length() == 8L) {
            val ok = runCatching {
                val meta = crcFile.readBytes()
                val raw = file.readBytes()
                val expLen = (0..3).fold(0L) { acc, i -> acc or ((meta[i].toLong() and 0xFFL) shl (i * 8)) }
                val expCrc = (0..3).fold(0L) { acc, i -> acc or ((meta[i + 4].toLong() and 0xFFL) shl (i * 8)) }
                raw.size.toLong() == expLen && StormAtomicFile.crc32(raw) == expCrc
            }.getOrDefault(false)
            if (!ok) {
                controller.showToast(context.getString(R.string.toast_slot_empty_fmt, slot))
                return
            }
        }
        controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h == 0L) return
            val rc = NativeCore.nativeLoadStateFile(h, file.absolutePath)
            if (rc == NativeCore.STORM_ERR_HARDCORE_BLOCKED) {
                controller.showToast(context.getString(R.string.ra_hardcore_blocked_load_state))
            } else if (rc == 0) {
                val progFile = File("${file.absolutePath}.raprog")
                if (progFile.exists() && controller.raBridge.raSessionState.value != null) {
                    runCatching {
                        val bytes = StormAtomicFile.readBytesVerifyCrc32(progFile)
                        if (bytes != null && bytes.isNotEmpty()) NativeCore.raDeserializeProgress(h, bytes)
                    }
                }
                controller.surfaceHost.requestVideoRender()
                controller.showToast(
                    if (slot == 0) context.getString(R.string.toast_quickload_ok)
                    else context.getString(R.string.toast_slot_loaded_fmt, slot),
                )
            }
        }
    }

    fun deleteStateSlot(slot: Int) {
        val rom = controller.romEntry ?: return
        val file = RomRepository.getStateFile(context, rom, slot)
        val thumbFile = RomRepository.getStateThumbFile(context, rom, slot)
        val progFile = File("${file.absolutePath}.raprog")
        val crcFile = File("${file.absolutePath}.crc32")
        runCatching { if (file.exists()) file.delete() }
        runCatching { if (thumbFile.exists()) thumbFile.delete() }
        runCatching { if (progFile.exists()) progFile.delete() }
        runCatching { if (crcFile.exists()) crcFile.delete() }
    }

    fun captureLiveFrameBitmap(): Bitmap? {
        return controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h == 0L) return@withLock null
            val wh = IntArray(2)
            NativeCore.nativeGetVideoInfo(h, wh)
            val w = wh[0].coerceAtLeast(160)
            val height = wh[1].coerceAtLeast(144)
            val needed = w * height
            val px = reusablePausePixels?.takeIf { it.size == needed }
                ?: IntArray(needed).also { reusablePausePixels = it }
            if (NativeCore.nativeCopyFrame(h, px, w, NativeCore.PIXEL_FORMAT_BGRA8888) != 0) {
                return@withLock null
            }
            runCatching {
                val existing = reusablePauseBitmap
                val bmp = if (existing != null && !existing.isRecycled && existing.width == w && existing.height == height) {
                    existing
                } else {
                    existing?.let { if (!it.isRecycled) it.recycle() }
                    Bitmap.createBitmap(w, height, Bitmap.Config.ARGB_8888).also { reusablePauseBitmap = it }
                }
                bmp.setPixels(px, 0, w, 0, 0, w, height)
                bmp
            }.getOrNull()
        }
    }

    fun captureScreenshot() {
        val rom = controller.romEntry ?: return
        controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h == 0L) return
            val bmp = captureFrameIntoBitmap(h) ?: return
            val dir = com.stormn64.emulator.data.StormUserStorage.resolveSubdir(context, "screenshots")
            val safeTitle = rom.displayTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "shot" }
            val outFile = File(dir, "${safeTitle}_${System.currentTimeMillis()}.png")
            val saved = StormAtomicFile.writeAtomic(outFile) { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            controller.showToast(
                if (saved) context.getString(R.string.toast_screenshot_saved_fmt, outFile.name)
                else context.getString(R.string.toast_screenshot_fail),
            )
        }
    }

    fun applySoftPatchFromUri(uri: Uri, keepOverlayBitmap: Boolean = false) {
        if (controller.raBridge.raHardcoreActive.get()) {
            controller.showToast(context.getString(R.string.ra_hardcore_blocked_patch))
            return
        }
        val cachePatch = File(context.cacheDir, "active_soft_patch_${System.currentTimeMillis()}.patch")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(cachePatch).use { output -> input.copyTo(output) }
            }
            cachePatch.exists() && cachePatch.length() > 4L
        }.getOrDefault(false)
        if (!copied) {
            cachePatch.delete()
            controller.showToast(context.getString(R.string.toast_patch_read_fail))
            return
        }
        val rc = controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h == 0L) -1 else NativeCore.nativeApplyPatchFile(h, cachePatch.absolutePath)
        }
        cachePatch.delete()
        if (rc == 0) {
            controller.setPaused(false, keepOverlayBitmap)
            controller.showToast(context.getString(R.string.toast_patch_applied))
        } else {
            controller.showToast(context.getString(R.string.toast_patch_incompatible))
        }
    }

    fun resolvePathOrMaterializeSync(rawPathOrUri: String, subdir: String = "n64_aux", fallbackName: String = "aux.bin"): String {
        if (rawPathOrUri.isBlank()) return ""
        if (!rawPathOrUri.startsWith("content://")) return rawPathOrUri
        val cached = materializedUriCache[rawPathOrUri]
        if (!cached.isNullOrBlank() && File(cached).isFile) return cached
        val safeName = rawPathOrUri.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { fallbackName }
        val dst = File(File(context.cacheDir, subdir).apply { mkdirs() }, "${rawPathOrUri.hashCode().toUInt()}_$safeName")
        val ok = runCatching {
            context.contentResolver.openInputStream(Uri.parse(rawPathOrUri))?.use { input ->
                FileOutputStream(dst).use { output -> input.copyTo(output) }
            }
            dst.isFile && dst.length() > 0L
        }.getOrDefault(false)
        return if (ok) {
            materializedUriCache[rawPathOrUri] = dst.absolutePath
            dst.absolutePath
        } else ""
    }

    fun loadSramLocked(h: Long, rom: RomEntry) {
        val sramFile = RomRepository.getSramFile(context, rom)
        if (sramFile.exists() && sramFile.length() > 0L) {
            NativeCore.nativeLoadSramFile(h, sramFile.absolutePath)
        }
    }

    fun loadSramAndPatchLocked(h: Long, rom: RomEntry, patchFile: File?) {
        if (patchFile != null) NativeCore.nativeApplyPatchFile(h, patchFile.absolutePath)
        loadSramLocked(h, rom)
    }

    suspend fun materializeRomToCache(rom: RomEntry): File? = RomRepository.materializeRomToCache(context, rom)

    suspend fun materializePatchToCache(rom: RomEntry): File? = rom.softPatchUri.takeIf { it.isNotBlank() }?.let {
        RomRepository.materializeUriToCache(context, Uri.parse(it), "patches")
    }

    fun flushSramIfDirty() {
        val rom = controller.romEntry ?: return
        controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h != 0L && NativeCore.nativeIsSramDirty(h)) {
                NativeCore.nativeSaveSramFile(h, RomRepository.getSramFile(context, rom).absolutePath)
            }
        }
    }

    fun flushSram() {
        val rom = controller.romEntry ?: return
        controller.coreLock.withLock {
            val h = controller.activeHandle()
            if (h != 0L) {
                NativeCore.nativeSaveSramFile(h, RomRepository.getSramFile(context, rom).absolutePath)
            }
        }
        val startMs = controller.sessionStartMs
        if (startMs > 0L) {
            val nowMs = System.currentTimeMillis()
            val deltaSec = ((nowMs - startMs) / 1000L).coerceAtLeast(0L)
            controller.sessionStartMs = nowMs
            val list = N64Prefs.getCachedRoms().map {
                if (it.uriString == rom.uriString) {
                    it.copy(lastPlayedEpochMs = nowMs, totalPlaySeconds = it.totalPlaySeconds + deltaSec)
                } else it
            }
            N64Prefs.saveCachedRoms(list)
        }
    }

    fun recycle() {
        livePauseFrameState.value = null
        reusablePauseBitmap?.let { if (!it.isRecycled) it.recycle() }
        reusablePauseBitmap = null
        reusablePausePixels = null
        reusableCapturePixels = null
    }

    private fun captureFrameIntoBitmap(h: Long): Bitmap? {
        val wh = IntArray(2)
        NativeCore.nativeGetVideoInfo(h, wh)
        val w = wh[0].coerceAtLeast(160)
        val height = wh[1].coerceAtLeast(144)
        val needed = w * height
        val px = reusableCapturePixels?.takeIf { it.size == needed }
            ?: IntArray(needed).also { reusableCapturePixels = it }
        if (NativeCore.nativeCopyFrame(h, px, w, NativeCore.PIXEL_FORMAT_BGRA8888) != 0) return null
        return Bitmap.createBitmap(w, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(px, 0, w, 0, 0, w, height)
        }
    }
}
