package com.stormn64.emulator.ui.emulator

import android.os.Process
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.CheatItem
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.RomEntry
import ru.stormgames.n64.NativeCore
import java.io.File
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.LockSupport
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.roundToInt

internal data class FastForwardPace(
    val isUnlimited: Boolean,
    val effectiveMult: Float,
    val stepsPerTick: Int,
)

internal data class BootLoadOutcome(
    val loadedRc: Int,
    val videoW: Int,
    val videoH: Int,
    val coreName: String,
)

/**
 * Applies [N64CoreConfig], RDP-only resolutionScale (zero double CPU upscale), Transfer Pak ROM/save,
 * 64DD disk/mouse state, audio latency/buffer tuning, compiler/ADPF tuning, and active cheats.
 */
internal object EmulatorCoreConfigSync {
    fun resolveFastForwardPace(
        ff: Boolean,
        slow: Boolean,
        rawMult: Float,
    ): FastForwardPace {
        if (!ff) {
            return FastForwardPace(
                isUnlimited = false,
                effectiveMult = if (slow) 0.5f else 1.0f,
                stepsPerTick = 1,
            )
        }
        val unlimited = rawMult <= 0f || rawMult >= 10f
        val eff = if (unlimited) 16.0f else rawMult.coerceIn(0.5f, 6.0f)
        val steps = when {
            unlimited -> 8
            eff < 1.5f -> 1
            else -> eff.roundToInt().coerceIn(2, 6)
        }
        return FastForwardPace(isUnlimited = unlimited, effectiveMult = eff, stepsPerTick = steps)
    }
    fun sleepUntilNs(targetNs: Long, isRunning: AtomicBoolean, isPaused: AtomicBoolean) {
        while (isRunning.get() && !isPaused.get()) {
            val remainingNs = targetNs - System.nanoTime()
            if (remainingNs <= 0L) break
            LockSupport.parkNanos(remainingNs)
        }
    }

    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

    fun postMain(block: () -> Unit) { mainHandler.post(block) }

    fun resolveRewindStepsForTick(
        accumulator: Float,
        speedMultiplier: Float,
        rewindInterval: Int = 1,
    ): Pair<Int, Float> {
        val m = if (speedMultiplier.isNaN() || speedMultiplier <= 0f) 1.0f else speedMultiplier.coerceIn(0.5f, 4.0f)
        val clamped = (when { m <= 0.55f -> 0.10f; m <= 1.05f -> 0.25f; m <= 1.55f -> 0.50f; m <= 2.05f -> 1.00f; m <= 3.05f -> 2.00f; else -> 3.50f }) / rewindInterval.coerceIn(1, 8).toFloat()
        val total = accumulator.coerceAtLeast(0f) + clamped
        val steps = total.toInt().coerceIn(0, 4)
        val remainder = (total - steps).coerceAtLeast(0f)
        return steps to remainder
    }

    fun stepRewindAndSyncDims(
        nativeHandle: Long,
        saveManager: EmulatorSaveStateManager,
        steps: Int = 1,
    ): Boolean {
        if (nativeHandle == 0L || steps <= 0) return false
        NativeCore.nativeFlushRewindAudio(nativeHandle)
        var anyStepped = false
        for (i in 0 until steps.coerceIn(1, 4)) {
            if (NativeCore.nativeRewindStep(nativeHandle) == 0) {
                anyStepped = true
            } else {
                break
            }
        }
        if (anyStepped) {
            val avail = NativeCore.nativeRewindAvailableFrames(nativeHandle)
            mainHandler.post { saveManager.rewindFramesState.intValue = avail }
        }
        return anyStepped
    }

    fun tickRewindAndCheckAvailable(
        coreLock: ReentrantLock,
        nativeHandle: Long,
        saveManager: EmulatorSaveStateManager,
        surfaceHost: EmulatorSurfaceHost,
        steps: Int,
    ): Boolean {
        if (nativeHandle == 0L) return false
        return coreLock.withLock {
            val availBefore = NativeCore.nativeRewindAvailableFrames(nativeHandle)
            mainHandler.post { saveManager.rewindFramesState.intValue = availBefore }
            if (availBefore <= 0) return@withLock false
            if (steps <= 0) return@withLock true
            val didRewind = stepRewindAndSyncDims(nativeHandle, saveManager, steps)
            if (didRewind) surfaceHost.requestVideoRender()
            didRewind && NativeCore.nativeRewindAvailableFrames(nativeHandle) > 0
        }
    }

    fun performRewindTapStep(
        coreLock: ReentrantLock,
        nativeHandle: Long,
        saveManager: EmulatorSaveStateManager,
        surfaceHost: EmulatorSurfaceHost,
        tapSteps: Int,
    ): Int {
        if (nativeHandle == 0L) return -1
        return coreLock.withLock {
            NativeCore.nativeFlushRewindAudio(nativeHandle)
            var stepped = 0
            var lastRc = 0
            for (i in 0 until tapSteps.coerceIn(1, 4)) {
                lastRc = NativeCore.nativeRewindStep(nativeHandle)
                if (lastRc == 0) stepped++ else break
            }
            when {
                lastRc == NativeCore.STORM_ERR_HARDCORE_BLOCKED && stepped == 0 -> -2
                stepped > 0 -> {
                    saveManager.rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                    surfaceHost.requestVideoRender()
                    1
                }
                else -> 0
            }
        }
    }

    fun runSingleFrameStepLocked(nativeHandle: Long, surfaceHost: EmulatorSurfaceHost) {
        if (nativeHandle == 0L) return
        NativeCore.nativeRunFrame(nativeHandle)
        val wh = IntArray(2)
        NativeCore.nativeGetVideoInfo(nativeHandle, wh)
        if (wh[0] > 0 && wh[1] > 0) {
            surfaceHost.videoWidthState.intValue = wh[0]
            surfaceHost.videoHeightState.intValue = wh[1]
        }
    }

    fun bootLoadRomLocked(
        h: Long,
        rom: RomEntry,
        cachedRom: File,
        patchFile: File?,
        activeSystem: ConsoleSystem,
        raActiveHardcore: Boolean,
        isThermalThrottled: Boolean,
        saveManager: EmulatorSaveStateManager,
        surfaceHost: EmulatorSurfaceHost,
        compilerModeResolver: (N64CoreConfig) -> Int,
        onTurboRateChanged: (Int) -> Unit,
        onCoreNameUpdated: (String) -> Unit,
        onHandleReset: () -> Unit,
        romOverrides: RuntimeRomOverrides = RuntimeRomOverrides(),
    ): BootLoadOutcome {
        applyCoreConfigLocked(
            h = h,
            activeSystem = activeSystem,
            rom = rom,
            isHardcore = raActiveHardcore,
            isThermalThrottled = isThermalThrottled,
            saveManager = saveManager,
            surfaceHost = surfaceHost,
            compilerModeResolver = compilerModeResolver,
            onTurboRateChanged = onTurboRateChanged,
            onCoreNameUpdated = onCoreNameUpdated,
            romOverrides = romOverrides,
        )
        val rc = NativeCore.nativeLoadRomFile(h, cachedRom.absolutePath)
        if (rc != 0) {
            NativeCore.nativeDestroy(h)
            onHandleReset()
            return BootLoadOutcome(rc, 320, 240, NativeCore.CORE_BRAND_NAME)
        }
        saveManager.loadSramAndPatchLocked(h, rom, patchFile)
        val wh = IntArray(2)
        surfaceHost.updateNativeTimingFromFps(NativeCore.nativeGetVideoInfo(h, wh))
        val newW = if (wh[0] > 0) wh[0] else 320
        val newH = if (wh[1] > 0) wh[1] else 240
        var resolvedCore = NativeCore.CORE_BRAND_NAME
        NativeCore.getRomInfo(h)?.let { info ->
            resolvedCore = info.activeCore.ifBlank { NativeCore.CORE_BRAND_NAME }
            RetroAchievementsClient.currentCoreName = resolvedCore
        }
        NativeCore.setHardcoreMode(h, raActiveHardcore)
        if (raActiveHardcore || !romOverrides.effectiveCheatsEnabled()) NativeCore.nativeCheatsClear(h)
        else applyCheatsLocked(h, N64Prefs.getCheatsForRom(RomRepository.getRomStorageKey(rom)))
        NativeCore.nativeAudioStart(h)
        val cfg = N64Prefs.coreConfigState.value
        runCatching { NativeCore.nativeSetAudioLatencyMs(h, romOverrides.effectiveAudioLatencyMs(cfg.audioLatencyMs)) }
        runCatching { NativeCore.nativeSetAudioStereoPanorama(h, romOverrides.effectiveStereoPanorama(cfg.audioStereoPanorama)) }
        runCatching { NativeCore.nativeSetAudioBufferLevel(h, 0.5f) }
        if (cfg.audioMuted) NativeCore.nativeAudioPause(true)
        saveManager.performAutoLoadOnStartLocked(h, rom, raActiveHardcore)
        return BootLoadOutcome(0, newW, newH, resolvedCore)
    }

    fun applyCoreConfigLocked(
        h: Long,
        activeSystem: ConsoleSystem,
        rom: RomEntry?,
        isHardcore: Boolean,
        isThermalThrottled: Boolean,
        saveManager: EmulatorSaveStateManager,
        surfaceHost: EmulatorSurfaceHost,
        compilerModeResolver: (N64CoreConfig) -> Int,
        onTurboRateChanged: (Int) -> Unit,
        onCoreNameUpdated: (String) -> Unit,
        romOverrides: RuntimeRomOverrides = RuntimeRomOverrides(),
    ) {
        val cfg = N64Prefs.coreConfigState.value
        onTurboRateChanged(cfg.turboRateHz.coerceIn(5, 30))

        val effRunAhead = if (isThermalThrottled) 0 else cfg.runAheadFrames
        val effRewind = if (isHardcore) false else (cfg.rewindEnabled || N64Prefs.getKeyCodeForAction(PhysicalAction.REWIND) != 0)
        val is32BitRuntime = !runCatching { Process.is64Bit() }.getOrDefault(true)
        val effRewindMb = if (is32BitRuntime) cfg.rewindBufferMb.coerceIn(1, 16) else cfg.rewindBufferMb
        val effScale = romOverrides.effectiveResolutionScale(cfg.resolutionScale, isThermalThrottled)
        val effFilter = romOverrides.effectiveFilter(N64Prefs.overlayStateFor(activeSystem).value.shaderOverlay)
        val effRdpPlugin = romOverrides.effectiveRdpPlugin(cfg.rdpPlugin)
        val (effEnableCompiler, effCompilerMode) = romOverrides.effectiveCompiler(cfg, compilerModeResolver)

        val resolvedDdDisk = cfg.ddDiskPath.takeIf { it.isNotBlank() }?.let {
            saveManager.resolvePathOrMaterializeSync(it, "n64dd_disks", "disk.ndd")
        }.orEmpty()
        val resolvedIpl = saveManager.resolvePathOrMaterializeSync(cfg.bios64ddIplPath, "bios", "64dd_ipl.bin")
        val resolvedAleck = saveManager.resolvePathOrMaterializeSync(cfg.biosAleck64Path, "bios", "aleck64.zip")
        val fsrMode = when (effFilter) {
            NativeCore.FILTER_FSR3 -> 2
            NativeCore.FILTER_FSR1 -> 1
            else -> 0
        }
        val effUpscaledFilter = when {
            effFilter != NativeCore.FILTER_NEAREST -> effFilter
            cfg.upscaleMode == NativeCore.UPSCALE_XBRZ -> NativeCore.FILTER_XBRZ_LITE
            cfg.upscaleMode == NativeCore.UPSCALE_LCD_HD -> NativeCore.FILTER_LCD_GRID
            cfg.upscaleMode == NativeCore.UPSCALE_CRT_HD -> NativeCore.FILTER_CRT_SCANLINES
            cfg.upscaleMode != NativeCore.UPSCALE_NONE -> NativeCore.FILTER_SHARP_BILINEAR
            else -> effFilter
        }
        val effScaleResolved = if (cfg.upscaleMode != NativeCore.UPSCALE_NONE && !isThermalThrottled) {
            effScale.coerceAtLeast(2)
        } else {
            effScale
        }
        val opt = N64Prefs.getEffectiveOptimizationProfile()

        NativeCore.nativeSetConfig(
            h,
            effCompilerMode,
            cfg.regionMode,
            effRdpPlugin,
            cfg.cpuCore,
            effScaleResolved,
            cfg.enableExpansionPak,
            cfg.pak1,
            cfg.pak2,
            cfg.pak3,
            cfg.pak4,
            cfg.widescreen169,
            cfg.threadedRenderer,
            fsrMode,
            cfg.fsrQualityMode,
            resolvedIpl,
            resolvedAleck,
            resolvedDdDisk,
            cfg.colorCorrectionMode,
            effUpscaledFilter,
            cfg.audioHighpassMode,
            cfg.audioInterpMode,
            cfg.channelVolumes.toFloatArray(),
            cfg.masterVolume,
            effRunAhead,
            effRewind,
            effRewindMb,
            cfg.rewindInterval,
            cfg.dynamicRateControl,
            cfg.drcMaxSkew,
            opt,
        )
        runCatching { NativeCore.nativeSetExtraVideoOptions(h, cfg.enableFbEmulation, cfg.enableHwLighting) }
        // N64-015: resolutionScale is handled exclusively by RDP in nativeSetConfig; never double-upscale on CPU
        NativeCore.nativeSetPerformance(h, if (isHardcore) 100 else cfg.cpuOverclockPct, cfg.frameSkip)
        NativeCore.nativeSetOptimizationProfile(h, opt)
        NativeCore.nativeSetCompilerConfig(h, effEnableCompiler, effCompilerMode)
        runCatching { NativeCore.nativeSetEmulationThreadTuning(opt != NativeCore.OPT_LITE, true) }
        runCatching { NativeCore.nativeSetAudioLatencyMs(h, romOverrides.effectiveAudioLatencyMs(cfg.audioLatencyMs)) }
        runCatching { NativeCore.nativeSetAudioStereoPanorama(h, romOverrides.effectiveStereoPanorama(cfg.audioStereoPanorama)) }

        val tpakRom = saveManager.resolvePathOrMaterializeSync(cfg.transferPakGbRomPath, "tpak", "cart.gb")
        val tpakSave = saveManager.resolvePathOrMaterializeSync(cfg.transferPakGbSavePath, "tpak", "cart.sav")
        runCatching { NativeCore.nativeSetTransferPakRom(h, 0, tpakRom, tpakSave) }
        runCatching {
            if (tpakRom.isNullOrBlank() || cfg.pak1 != NativeCore.PAK_TRANSFER) {
                NativeCore.nativeSetPlayerPak(h, 0, cfg.pak1)
            }
            NativeCore.nativeSetPlayerPak(h, 1, cfg.pak2)
            NativeCore.nativeSetPlayerPak(h, 2, cfg.pak3)
            NativeCore.nativeSetPlayerPak(h, 3, cfg.pak4)
        }

        val mouseEnabled = cfg.ddMouseEnabled && activeSystem == ConsoleSystem.N64DD
        runCatching { NativeCore.nativeSetMouseState(h, 0, 0, 0, false, false, mouseEnabled) }

        if (activeSystem == ConsoleSystem.N64DD && resolvedDdDisk.isNotBlank() && rom != null) {
            runCatching { NativeCore.nativeDdMountDisk(h, resolvedDdDisk) }
        }

        val wh = IntArray(2)
        surfaceHost.updateNativeTimingFromFps(NativeCore.nativeGetVideoInfo(h, wh))
        if (wh[0] > 0 && wh[1] > 0) {
            surfaceHost.videoWidthState.intValue = wh[0]
            surfaceHost.videoHeightState.intValue = wh[1]
        }
        NativeCore.getRomInfo(h)?.let { info ->
            val coreName = info.activeCore.ifBlank { NativeCore.CORE_BRAND_NAME }
            onCoreNameUpdated(coreName)
            RetroAchievementsClient.currentCoreName = coreName
        }
    }

    fun applyCheatsLocked(h: Long, cheats: List<CheatItem>) {
        NativeCore.nativeCheatsClear(h)
        cheats.forEach { if (it.enabled) NativeCore.nativeCheatAdd(h, it.name, it.code, true) }
    }
}

internal class FastForwardStepAccumulator {
    private var accum = 0f

    fun nextSteps(multiplier: Float, isUnlimited: Boolean): Int {
        if (isUnlimited) return 8
        val m = if (multiplier.isFinite()) multiplier.coerceIn(0.5f, 6.0f) else 2.0f
        if (m < 0.75f) return 1
        accum += m
        val steps = accum.toInt().coerceIn(1, 6)
        accum -= steps.toFloat()
        return steps
    }

    fun reset() {
        accum = 0f
    }
}
