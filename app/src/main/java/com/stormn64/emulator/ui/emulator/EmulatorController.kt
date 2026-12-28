package com.stormn64.emulator.ui.emulator

import android.app.Activity
import android.content.Context
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.os.Build
import android.os.Process
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Choreographer
import android.widget.Toast
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.model.CheatItem
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.RomEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.roundToInt

/**
 * Coordinates the native N64 emulation thread, Choreographer VSync lock, Condition.await()
 * pause synchronization, haptic rumble polling, and safe lifecycle teardown.
 */
internal class EmulatorController(
    private val activity: Activity,
    private val activityScope: CoroutineScope,
    private val compilerModeResolver: (N64CoreConfig) -> Int,
) {
    val coreLock = ReentrantLock()
    val pauseLock = ReentrantLock()
    val pauseCondition = pauseLock.newCondition()
    val vsyncLock = ReentrantLock()
    val vsyncCondition = vsyncLock.newCondition()

    @Volatile var nativeHandle: Long = 0L
    var romEntry: RomEntry? = null
    var activeSystem: ConsoleSystem = ConsoleSystem.N64
    @Volatile var romOverrides: RuntimeRomOverrides = RuntimeRomOverrides()
    val romOverridesState = mutableStateOf(RuntimeRomOverrides())
    fun refreshRomOverrides(rom: RomEntry? = romEntry) {
        val loaded = RuntimeRomOverrides.load(activity, rom)
        romOverrides = loaded; romOverridesState.value = loaded
    }

    val isDestroying = AtomicBoolean(false)
    val isRunning = AtomicBoolean(false)
    val isPaused = AtomicBoolean(false)
    private val ffAccumulator = FastForwardStepAccumulator()
    val fastForward = AtomicBoolean(false)
    val fastForwardState = mutableStateOf(false)
    val slowMotion = AtomicBoolean(false)
    val rewindHeld = AtomicBoolean(false)
    val rewindHeldState = mutableStateOf(false)
    val isThermalThrottled = AtomicBoolean(false)
    val isBootCompleted = AtomicBoolean(false)

    val fpsValueState = mutableIntStateOf(60)
    val activeCoreLabelState = mutableStateOf(NativeCore.CORE_BRAND_NAME)
    val showPauseMenuState = mutableStateOf(false)
    val statusToastState = mutableStateOf<String?>(null)
    var sessionStartMs = 0L

    @Volatile var turboRateHz: Int = 15
    @Volatile var isActivityResumed = false
    @Volatile var emuThread: Thread? = null

    private val vsyncSeq = AtomicLong(0L)
    private val lastVsyncNs = AtomicLong(0L)
    @Volatile private var choreographerActive = false
    private val vsyncCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            lastVsyncNs.set(frameTimeNanos)
            vsyncSeq.incrementAndGet()
            vsyncLock.withLock { vsyncCondition.signalAll() }
            if (choreographerActive && isRunning.get() && !isPaused.get() && !isDestroying.get()) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                choreographerActive = false
            }
        }
    }

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (activity.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        activity.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    private var lastRumbleTriggerMs = 0L
    private var rumbleActive = false

    private lateinit var motionAndThermal: EmulatorMotionAndThermal
    lateinit var surfaceHost: EmulatorSurfaceHost
    lateinit var inputBridge: EmulatorInputBridge
    lateinit var saveManager: EmulatorSaveStateManager
    lateinit var netplayBridge: EmulatorNetplayBridge
    lateinit var raBridge: EmulatorRaBridge

    fun activeHandle(): Long = if (isDestroying.get()) 0L else nativeHandle

    fun attachSubsystems(
        sensorListener: SensorEventListener,
        surfaceHost: EmulatorSurfaceHost,
        inputBridge: EmulatorInputBridge,
        saveManager: EmulatorSaveStateManager,
        netplayBridge: EmulatorNetplayBridge,
        raBridge: EmulatorRaBridge,
    ) {
        this.surfaceHost = surfaceHost
        this.inputBridge = inputBridge
        this.saveManager = saveManager
        this.netplayBridge = netplayBridge
        this.raBridge = raBridge
        motionAndThermal = EmulatorMotionAndThermal(activity, sensorListener, isThermalThrottled) { applyCoreConfig() }
    }

    fun showToast(msg: String) {
        if (isDestroying.get()) return
        activityScope.launch(Dispatchers.Main) {
            statusToastState.value = msg
            delay(1800)
            if (statusToastState.value == msg) statusToastState.value = null
        }
    }

    fun ensureChoreographerRunning() {
        if (choreographerActive || !isActivityResumed || !isRunning.get() || isPaused.get() || isDestroying.get()) return
        activity.runOnUiThread {
            if (!choreographerActive && isActivityResumed && isRunning.get() && !isPaused.get() && !isDestroying.get()) {
                choreographerActive = true
                Choreographer.getInstance().postFrameCallback(vsyncCallback)
            }
        }
    }

    fun stopChoreographer() {
        choreographerActive = false
        activity.runOnUiThread { runCatching { Choreographer.getInstance().removeFrameCallback(vsyncCallback) } }
    }

    private fun awaitNextChoreographerVsync(prevSeq: Long) {
        ensureChoreographerRunning()
        vsyncLock.withLock {
            val deadlineNs = System.nanoTime() + 22_000_000L
            while (isRunning.get() && !isPaused.get() && !isDestroying.get() && vsyncSeq.get() == prevSeq) {
                val rem = deadlineNs - System.nanoTime()
                if (rem <= 0L) break
                runCatching { vsyncCondition.await(rem, TimeUnit.NANOSECONDS) }
            }
        }
    }

    fun bootNativeCore(rom: RomEntry) {
        romEntry = rom; activeSystem = rom.consoleSystem; isBootCompleted.set(false)
        refreshRomOverrides(rom)
        raBridge.seedBootHardcoreState()
        activityScope.launch(Dispatchers.IO) {
            if (isDestroying.get()) return@launch
            val patchFile = saveManager.materializePatchToCache(rom)
            val cachedRom = saveManager.materializeRomToCache(rom)
            if (cachedRom == null || isDestroying.get()) {
                withContext(Dispatchers.Main) {
                    if (!isDestroying.get()) {
                        Toast.makeText(activity, activity.getString(R.string.toast_rom_read_error), Toast.LENGTH_LONG).show()
                        activity.finish()
                    }
                }
                return@launch
            }
            val h = NativeCore.nativeCreate()
            if (h == 0L || isDestroying.get()) {
                if (h != 0L) NativeCore.nativeDestroy(h)
                withContext(Dispatchers.Main) {
                    if (!isDestroying.get()) {
                        Toast.makeText(activity, activity.getString(R.string.toast_core_start_fail), Toast.LENGTH_LONG).show()
                        activity.finish()
                    }
                }
                return@launch
            }

            val raActiveHardcore = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
            raBridge.raHardcoreActive.set(raActiveHardcore)
            val outcome = coreLock.withLock {
                if (isDestroying.get()) {
                    NativeCore.nativeDestroy(h)
                    return@withLock BootLoadOutcome(-1, 320, 240, NativeCore.CORE_BRAND_NAME)
                }
                nativeHandle = h
                EmulatorCoreConfigSync.bootLoadRomLocked(
                    h = h, rom = rom, cachedRom = cachedRom, patchFile = patchFile,
                    activeSystem = activeSystem, raActiveHardcore = raActiveHardcore,
                    isThermalThrottled = isThermalThrottled.get(), saveManager = saveManager,
                    surfaceHost = surfaceHost, compilerModeResolver = compilerModeResolver,
                    onTurboRateChanged = { turboRateHz = it },
                    onCoreNameUpdated = { activeCoreLabelState.value = it },
                    onHandleReset = { nativeHandle = 0L },
                    romOverrides = romOverrides,
                )
            }
            if (outcome.loadedRc != 0 || isDestroying.get()) {
                withContext(Dispatchers.Main) {
                    if (!isDestroying.get()) {
                        Toast.makeText(activity, activity.getString(R.string.toast_core_start_fail), Toast.LENGTH_LONG).show()
                        activity.finish()
                    }
                }
                return@launch
            }
            withContext(Dispatchers.Main) {
                raBridge.raHardcoreActiveState.value = raActiveHardcore
                surfaceHost.videoWidthState.intValue = outcome.videoW
                surfaceHost.videoHeightState.intValue = outcome.videoH
                activeCoreLabelState.value = outcome.coreName; isBootCompleted.set(true)
            }
            sessionStartMs = System.currentTimeMillis()
            surfaceHost.syncPostProcessConfig()
            startEmulationLoop()
            raBridge.initSessionOnBoot(rom, cachedRom)
        }
    }

    private fun awaitPausedIfNeeded(): Boolean {
        if (!isPaused.get() && nativeHandle != 0L) return false
        if (nativeHandle != 0L && !isDestroying.get() &&
            surfaceHost.useVulkanState.value && surfaceHost.pendingVkRender.compareAndSet(true, false)
        ) {
            surfaceHost.renderVulkanFrame()
        }
        pauseLock.withLock {
            if (isRunning.get() && !isDestroying.get() && (isPaused.get() || nativeHandle == 0L) &&
                !(surfaceHost.useVulkanState.value && surfaceHost.pendingVkRender.get())
            ) {
                runCatching { pauseCondition.await() }
            }
        }
        return true
    }

    private fun updateRumbleHaptics(strength: Float) {
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        if (strength <= 0.05f) {
            if (rumbleActive) { rumbleActive = false; runCatching { vib.cancel() } }
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastRumbleTriggerMs < 40L) return
        lastRumbleTriggerMs = now; rumbleActive = true
        val amp = (strength.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(1, 255)
        runCatching { vib.vibrate(VibrationEffect.createOneShot(48L, amp)) }
    }

    private var consecutiveSlowFrames = 0
    private var realtimeSkipNextFrame = false
    private val is32BitRuntime: Boolean by lazy { !runCatching { Process.is64Bit() }.getOrDefault(true) }

    fun startEmulationLoop() {
        isRunning.set(true)
        ensureChoreographerRunning()
        emuThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY)
            val opt = N64Prefs.getEffectiveOptimizationProfile()
            runCatching { NativeCore.nativeSetEmulationThreadTuning(opt != NativeCore.OPT_LITE, true) }
            var nextTickNs = System.nanoTime()
            var frameCounter = 0
            var fpsCount = 0
            var fpsLastMs = System.currentTimeMillis()
            var wasRewinding = false
            var rewindStepAccum = 0f
            var lastSpeedMult = 1.0f
            val whBuf = IntArray(2)
            var lastVideoW = surfaceHost.videoWidthState.intValue
            var lastVideoH = surfaceHost.videoHeightState.intValue
            consecutiveSlowFrames = 0
            realtimeSkipNextFrame = false

            while (isRunning.get() && !isDestroying.get()) {
                if (awaitPausedIfNeeded()) {
                    nextTickNs = System.nanoTime()
                    consecutiveSlowFrames = 0
                    realtimeSkipNextFrame = false
                    continue
                }
                val frameWorkStartNs = System.nanoTime()
                val ff = fastForward.get()
                val slow = slowMotion.get() && !ff
                val cfg = N64Prefs.coreConfigState.value
                val ffPace = EmulatorCoreConfigSync.resolveFastForwardPace(ff, slow, cfg.fastForwardMultiplier)
                val isUnlimitedFf = ffPace.isUnlimited
                val effSpeedMult = ffPace.effectiveMult
                val stepsPerTick = if (ff) ffAccumulator.nextSteps(effSpeedMult, isUnlimitedFf) else { ffAccumulator.reset(); 1 }

                if (rewindHeld.get() && !raBridge.raHardcoreActive.get()) {
                    if (!wasRewinding) {
                        wasRewinding = true
                        rewindStepAccum = 0f
                        val h = activeHandle()
                        if (h != 0L) NativeCore.nativeSetRewindActive(h, true)
                        NativeCore.nativeAudioPause(shouldMuteAudio())
                    }
                    val (rwSteps, nextAccum) = EmulatorCoreConfigSync.resolveRewindStepsForTick(rewindStepAccum, cfg.rewindSpeedMultiplier, cfg.rewindInterval)
                    rewindStepAccum = nextAccum
                    if (!EmulatorCoreConfigSync.tickRewindAndCheckAvailable(coreLock, activeHandle(), saveManager, surfaceHost, rwSteps)) {
                        rewindHeld.set(false); wasRewinding = false; rewindStepAccum = 0f
                        activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeSetRewindActive(it, false) }
                        NativeCore.nativeAudioPause(shouldMuteAudio())
                        activityScope.launch(Dispatchers.Main) {
                            rewindHeldState.value = false
                            showToast(activity.getString(R.string.toast_rewind_empty))
                        }
                        continue
                    }
                    frameCounter++
                    val stepNs = surfaceHost.targetFrameDurationNs
                    val targetNs = nextTickNs + stepNs; val nowNs = System.nanoTime()
                    if (targetNs > nowNs) EmulatorCoreConfigSync.sleepUntilNs(targetNs.coerceAtMost(nowNs + stepNs), isRunning, isPaused)
                    nextTickNs = System.nanoTime()
                    continue
                }
                if (wasRewinding) {
                    wasRewinding = false
                    rewindStepAccum = 0f
                    val h = activeHandle()
                    if (h != 0L) NativeCore.nativeSetRewindActive(h, false)
                    NativeCore.nativeAudioPause(shouldMuteAudio())
                }

                if (effSpeedMult != lastSpeedMult) {
                    lastSpeedMult = effSpeedMult
                    coreLock.withLock {
                        val h = activeHandle()
                        if (h != 0L) NativeCore.nativeSetFastForward(h, effSpeedMult)
                    }
                }

                val halfPeriod = (30 / turboRateHz.coerceIn(5, 30)).coerceAtLeast(1)
                val turboPulse = ((frameCounter / halfPeriod) % 2) == 0
                val p1Combined = inputBridge.computeFrameP1Mask(turboPulse)
                val frameVsyncSeq = vsyncSeq.get()
                var dimChangedW = 0
                var dimChangedH = 0
                var rumbleStrength = 0f

                coreLock.withLock {
                    val h = activeHandle()
                    if (h != 0L) {
                        NativeCore.nativeSetKeys(h, p1Combined)
                        for (port in 1 until EmulatorInputBridge.MAX_PLAYERS) {
                            NativeCore.nativeSetPlayerKeys(h, port, inputBridge.computeFrameSlotMask(port, turboPulse))
                        }
                        for (i in 0 until stepsPerTick) NativeCore.nativeRunFrame(h)
                        val fpsReported = NativeCore.nativeGetVideoInfo(h, whBuf)
                        if (whBuf[0] > 0 && whBuf[1] > 0 && (whBuf[0] != lastVideoW || whBuf[1] != lastVideoH)) {
                            lastVideoW = whBuf[0]
                            lastVideoH = whBuf[1]
                            dimChangedW = whBuf[0]
                            dimChangedH = whBuf[1]
                        }
                        if (frameCounter % 60 == 0 && fpsReported > 0f) {
                            surfaceHost.updateNativeTimingFromFps(fpsReported)
                        }
                        if (!ff && frameCounter % 2 == 0) {
                            rumbleStrength = NativeCore.nativeGetRumbleStrength(h, 0)
                        }
                    }
                }
                if (!ff && frameCounter % 2 == 0) updateRumbleHaptics(rumbleStrength)

                if (dimChangedW > 0 && dimChangedH > 0) {
                    activityScope.launch(Dispatchers.Main) {
                        surfaceHost.videoWidthState.intValue = dimChangedW
                        surfaceHost.videoHeightState.intValue = dimChangedH
                    }
                }

                val skip = cfg.frameSkip.coerceIn(0, 4)
                val thermal = isThermalThrottled.get()
                val skipForRealtime = realtimeSkipNextFrame && !ff && !slow && skip == 0
                if (skipForRealtime) realtimeSkipNextFrame = false
                val shouldRender = !skipForRealtime && (skip == 0 || (frameCounter % (skip + 1)) == 0)
                val frameGenActive = cfg.frameGenerationEnabled && surfaceHost.displayRefreshHz >= 85f && !ff && !slow && !thermal && skip == 0 && !skipForRealtime
                if (shouldRender) {
                    surfaceHost.pendingVkRender.set(false)
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    surfaceHost.requestVideoRender()
                } else if (!skipForRealtime && surfaceHost.useVulkanState.value && surfaceHost.pendingVkRender.compareAndSet(true, false)) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    surfaceHost.renderVulkanFrame()
                } else if (!frameGenActive) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                }

                val stepNs = surfaceHost.targetFrameDurationNs
                val frameWorkNs = System.nanoTime() - frameWorkStartNs
                val slowDeviceEligible = is32BitRuntime || opt == NativeCore.OPT_LITE || thermal
                if (!ff && !slow && skip == 0 && !skipForRealtime && slowDeviceEligible && frameWorkNs > (stepNs * 135L) / 100L) {
                    if (++consecutiveSlowFrames >= 2) {
                        realtimeSkipNextFrame = true
                        consecutiveSlowFrames = 0
                    }
                } else {
                    consecutiveSlowFrames = 0
                }

                frameCounter++
                fpsCount++
                val nowMs = System.currentTimeMillis()
                val elapsedMs = nowMs - fpsLastMs
                if (elapsedMs >= 500L) {
                    val fpsNow = ((fpsCount * 1000L) / elapsedMs).toInt().coerceAtLeast(0); EmulatorCoreConfigSync.postMain { fpsValueState.intValue = fpsNow }
                    fpsCount = 0
                    fpsLastMs = nowMs
                }
                if (frameCounter % 30 == 0) netplayBridge.refreshStatusThrottled(activeHandle())
                if (frameCounter % 300 == 0) {
                    saveManager.flushSramIfDirty()
                    saveManager.performAutoSaveIfConfigured(force = false)
                }
                nextTickNs = paceNextFrame(nextTickNs, ff, isUnlimitedFf, effSpeedMult, stepsPerTick, slow, thermal, frameGenActive, frameVsyncSeq)
            }

            // Owning emulation thread stops audio, flushes SRAM, and unloads/destroys core cleanly before surfaces tear down
            updateRumbleHaptics(0f); runCatching { NativeCore.nativeAudioStop() }
            coreLock.withLock {
                val h = nativeHandle
                if (h != 0L) {
                    romEntry?.let { rom -> runCatching { NativeCore.nativeSaveSramFile(h, com.stormn64.emulator.data.RomRepository.getSramFile(activity, rom).absolutePath) } }
                    nativeHandle = 0L; runCatching { NativeCore.nativeUnloadRom(h) }; runCatching { NativeCore.nativeDestroy(h) }
                }
            }
        }, "StormN64EmuThread").apply { start() }
    }

    private fun paceNextFrame(
        prevTickNs: Long, ff: Boolean, isUnlimitedFf: Boolean, effSpeedMult: Float, stepsPerTick: Int,
        slow: Boolean, thermalThrottle: Boolean, frameGenActive: Boolean, frameVsyncSeq: Long,
    ): Long {
        if (ff && isUnlimitedFf) { NativeCore.nativeSetFrameGenAlpha(0.0f); return System.nanoTime() }
        val baseStepNs = surfaceHost.targetFrameDurationNs
        if (ff) {
            NativeCore.nativeSetFrameGenAlpha(0.0f)
            val ffStepNs = if (effSpeedMult < 0.75f) baseStepNs * 2L else baseStepNs
            val nowNs = System.nanoTime()
            val nextTickNs = (prevTickNs + ffStepNs).coerceIn(nowNs - ffStepNs * 2L, nowNs + ffStepNs * 2L)
            if (nextTickNs > nowNs) EmulatorCoreConfigSync.sleepUntilNs(nextTickNs, isRunning, isPaused)
            return nextTickNs
        }
        val stepNs = if (slow) baseStepNs * 2L else baseStepNs
        if (!surfaceHost.useVulkanState.value && !slow && !thermalThrottle && !frameGenActive && surfaceHost.displayRefreshHz in 58f..62f &&
            stepNs in 16_000_000L..17_500_000L && isActivityResumed
        ) {
            awaitNextChoreographerVsync(frameVsyncSeq)
            val vblankNs = lastVsyncNs.get()
            return if (vblankNs > 0L) vblankNs else System.nanoTime()
        }
        val nowNs = System.nanoTime()
        var nextTickNs = (prevTickNs + stepNs).coerceIn(nowNs - stepNs * 2L, nowNs + stepNs * 2L)
        val vblankNs = lastVsyncNs.get()
        if (isActivityResumed && vblankNs > 0L && stepNs > 0L) {
            val phaseDiff = (nextTickNs - vblankNs) % stepNs
            if (phaseDiff in 1L..(stepNs / 6L)) nextTickNs -= phaseDiff / 2L
        }
        if (nextTickNs > System.nanoTime()) {
            if (frameGenActive) {
                EmulatorCoreConfigSync.sleepUntilNs(nextTickNs - (stepNs / 2L), isRunning, isPaused)
                if (isRunning.get() && !isPaused.get() && !fastForward.get() && !isDestroying.get()) {
                    NativeCore.nativeSetFrameGenAlpha(0.5f); surfaceHost.requestVideoRender()
                }
            }
            EmulatorCoreConfigSync.sleepUntilNs(nextTickNs, isRunning, isPaused)
        }
        return nextTickNs
    }

    fun applyCoreConfig() {
        val rom = romEntry ?: return
        refreshRomOverrides(rom)
        coreLock.withLock {
            val h = activeHandle()
            if (h != 0L) applyCoreConfigLocked(h, rom)
        }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        surfaceHost.syncPostProcessConfig()
        surfaceHost.requestVideoRender()
    }

    fun applyCoreConfigLocked(h: Long, rom: RomEntry) =
        EmulatorCoreConfigSync.applyCoreConfigLocked(
            h, activeSystem, rom, raBridge.raHardcoreActive.get(), isThermalThrottled.get(),
            saveManager, surfaceHost, compilerModeResolver, { turboRateHz = it }, { lbl -> EmulatorCoreConfigSync.postMain { activeCoreLabelState.value = lbl } },
            romOverrides,
        )

    fun applyCheats(cheats: List<CheatItem>) {
        if (raBridge.raHardcoreActive.get()) {
            coreLock.withLock { activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeCheatsClear(it) } }
            showToast(activity.getString(R.string.ra_hardcore_blocked_cheats))
            return
        }
        coreLock.withLock { activeHandle().takeIf { it != 0L }?.let { applyCheatsLocked(it, cheats) } }
    }

    fun applyCheatsLocked(h: Long, cheats: List<CheatItem>) {
        if (!romOverrides.effectiveCheatsEnabled()) NativeCore.nativeCheatsClear(h)
        else EmulatorCoreConfigSync.applyCheatsLocked(h, cheats)
    }

    fun performRewindStep() {
        if (raBridge.raHardcoreActive.get()) { showToast(activity.getString(R.string.ra_hardcore_blocked_rewind)); return }
        val tapSteps = N64Prefs.coreConfigState.value.rewindSpeedMultiplier.roundToInt().coerceIn(1, 4)
        when (EmulatorCoreConfigSync.performRewindTapStep(coreLock, activeHandle(), saveManager, surfaceHost, tapSteps)) {
            -2 -> showToast(activity.getString(R.string.ra_hardcore_blocked_rewind))
            0 -> showToast(activity.getString(R.string.toast_rewind_empty))
        }
    }

    fun frameAdvanceStep() {
        if (!isPaused.get()) setPaused(true)
        coreLock.withLock { EmulatorCoreConfigSync.runSingleFrameStepLocked(activeHandle(), surfaceHost) }
        saveManager.livePauseFrameState.value = saveManager.captureLiveFrameBitmap()
        surfaceHost.requestVideoRender()
    }

    fun resetRomLocked() {
        coreLock.withLock {
            val h = activeHandle()
            if (h != 0L) {
                NativeCore.nativeReset(h)
                NativeCore.raReset(h)
            }
        }
        raBridge.resetRaOnCoreReset(clearInCore = false)
        surfaceHost.requestVideoRender()
    }

    fun shouldMuteAudio(): Boolean = N64Prefs.coreConfigState.value.let { cfg ->
        isPaused.get() || cfg.audioMuted || rewindHeld.get() || (fastForward.get() && cfg.muteAudioOnFastForward)
    }

    fun applyFastForwardState(enabled: Boolean): Float {
        fastForward.set(enabled)
        fastForwardState.value = enabled
        if (enabled) {
            slowMotion.set(false)
            if (rewindHeld.compareAndSet(true, false)) {
                rewindHeldState.value = false
                activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeSetRewindActive(it, false) }
            }
        }
        val cfg = N64Prefs.coreConfigState.value
        val raw = cfg.fastForwardMultiplier
        val mult = if (enabled) {
            when {
                raw <= 0f || raw >= 10f -> 16.0f
                else -> raw.coerceIn(0.5f, 6.0f)
            }
        } else 1.0f
        coreLock.withLock { activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeSetFastForward(it, mult) } }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        return mult
    }

    fun toggleSlowMotion() {
        val next = !slowMotion.get()
        slowMotion.set(next)
        if (next) { fastForward.set(false); fastForwardState.value = false }
        val mult = if (next) 0.5f else 1.0f
        coreLock.withLock { activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeSetFastForward(it, mult) } }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        showToast(if (next) "0.5x" else "1.0x")
    }

    fun togglePauseMenu() = setPaused(!showPauseMenuState.value)

    fun setPaused(paused: Boolean, keepOverlayBitmap: Boolean = false) {
        if (isDestroying.get()) return
        isPaused.set(paused)
        showPauseMenuState.value = paused
        NativeCore.nativeAudioPause(shouldMuteAudio())
        if (paused) {
            if (rewindHeld.compareAndSet(true, false)) {
                rewindHeldState.value = false
                activeHandle().takeIf { it != 0L }?.let { NativeCore.nativeSetRewindActive(it, false) }
            }
            updateRumbleHaptics(0f)
            stopChoreographer()
            coreLock.withLock {
                val h = activeHandle()
                if (h != 0L) saveManager.rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(h)
            }
            saveManager.livePauseFrameState.value = saveManager.captureLiveFrameBitmap()
            saveManager.flushSramIfDirty()
        } else {
            inputBridge.rebuildFastInputCache()
            if (!keepOverlayBitmap) saveManager.livePauseFrameState.value = null
            pauseLock.withLock { pauseCondition.signalAll() }
            ensureChoreographerRunning()
        }
    }

    fun onDepthModeChanged(dMode: Int) = motionAndThermal.onDepthModeChanged(dMode, isActivityResumed)
    fun onSensorChanged(event: SensorEvent?) = motionAndThermal.onSensorChanged(event, activeHandle())

    fun onResume() {
        isActivityResumed = true
        refreshRomOverrides()
        inputBridge.rebuildFastInputCache()
        surfaceHost.onResume()
        motionAndThermal.registerThermal()
        raBridge.onResumeSync()
        applyCoreConfig()
        surfaceHost.requestVideoRender()
        if (!showPauseMenuState.value) {
            isPaused.set(false)
            pauseLock.withLock { pauseCondition.signalAll() }
            ensureChoreographerRunning()
            NativeCore.nativeAudioPause(shouldMuteAudio())
        }
        motionAndThermal.registerMotionSensorsIfNeeded()
    }

    fun onPause() {
        isActivityResumed = false; isPaused.set(true)
        if (rewindHeld.compareAndSet(true, false)) rewindHeldState.value = false
        updateRumbleHaptics(0f); stopChoreographer(); inputBridge.clearAllOnPause()
        NativeCore.nativeAudioPause(true)
        if (activity.isFinishing) saveManager.performAutoSaveIfConfigured(force = true)
        saveManager.flushSram()
        motionAndThermal.unregisterMotionSensors(); motionAndThermal.unregisterThermal()
        surfaceHost.onPause()
    }

    fun onStop() = saveManager.flushSram()

    fun onDestroy() {
        saveManager.performAutoSaveIfConfigured(force = true)
        isDestroying.set(true); stopChoreographer(); updateRumbleHaptics(0f)
        isRunning.set(false); isPaused.set(false); surfaceHost.pendingVkRender.set(false)
        pauseLock.withLock { pauseCondition.signalAll() }; vsyncLock.withLock { vsyncCondition.signalAll() }
        val thread = emuThread; emuThread = null; thread?.interrupt()
        RetroAchievementsClient.currentCoreName = null; raBridge.dispose(); inputBridge.dispose()
        Thread({
            runCatching { thread?.join(5000L) }
            coreLock.withLock {
                val h = nativeHandle
                if (h != 0L) {
                    nativeHandle = 0L
                    runCatching { NativeCore.nativeAudioStop() }
                    runCatching { NativeCore.nativeUnloadRom(h) }
                    runCatching { NativeCore.nativeDestroy(h) }
                }
            }
            surfaceHost.onDestroy(); saveManager.recycle()
        }, "StormN64Teardown").start()
    }
}
