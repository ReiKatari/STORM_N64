package com.stormn64.emulator.ui.emulator

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.opengl.GLSurfaceView
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.ui.emulator.overlay.BezelCutoutSpec
import com.stormn64.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import com.stormn64.emulator.ui.emulator.skin.BezelRepository
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormn64.emulator.vulkandriver.VulkanDriverRepository
import com.stormn64.emulator.vulkandriver.VulkanDriverSafeProbe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.ReentrantLock
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10
import kotlin.concurrent.withLock
import kotlin.math.roundToInt

internal class SafeN64GlSurfaceView(
    context: Context,
    private val onDestroyGlesOnGlThread: () -> Unit,
) : GLSurfaceView(context) {
    override fun surfaceDestroyed(holder: SurfaceHolder) {
        queueEvent { onDestroyGlesOnGlThread() }
        super.surfaceDestroyed(holder)
    }
}

/**
 * Owns GLES3 and Vulkan surface views, safe-inset-aware viewport geometry, post-processing
 * shader setup, real N64 NTSC (59.94 Hz) / PAL (50.0 Hz) timing, and Vulkan->GLES fallback.
 */
internal class EmulatorSurfaceHost(
    private val activity: Activity,
    private val activityScope: CoroutineScope,
    private val controller: EmulatorController,
) {
    companion object {
        // Real N64 timing: 59.94 Hz NTSC / 50.0 Hz PAL
        const val NTSC_FPS = 59.94f
        const val PAL_FPS = 50.0f
        const val FRAME_DURATION_NS = 16_683_350L
        const val PAL_FRAME_DURATION_NS = 20_000_000L
    }

    private val vkLock = ReentrantLock()
    private val vkRenderFailures = AtomicInteger(0)

    var glView: GLSurfaceView? = null
        private set
    var vkView: SurfaceView? = null
        private set

    val useVulkanState = mutableStateOf(false)
    val activeBackendLabelState = mutableStateOf("GLES")
    val videoWidthState = mutableIntStateOf(320)
    val videoHeightState = mutableIntStateOf(240)
    val vulkanReady = AtomicBoolean(false)
    val pendingVkRender = AtomicBoolean(false)

    @Volatile private var shaderSource: String = ""
    @Volatile private var glesInitialized = false
    @Volatile var displayRefreshHz: Float = 60f
    @Volatile var baseNativeFps: Float = NTSC_FPS
    @Volatile var targetFrameDurationNs: Long = FRAME_DURATION_NS
    @Volatile private var activeGraphicsBackend: Int = 0
    @Volatile private var activeCustomDriverPath: String = ""
    @Volatile var activeRotationDeg: Int = 0
    @Volatile private var lastHintedFrameRate: Float = -1f

    @Volatile private var safeLeftPx: Float = 0f
    @Volatile private var safeTopPx: Float = 0f
    @Volatile private var safeRightPx: Float = 0f
    @Volatile private var safeBottomPx: Float = 0f

    @Volatile private var glVpX = 0
    @Volatile private var glVpY = 0
    @Volatile private var vkVpY = 0
    @Volatile private var glVpW = 1
    @Volatile private var glVpH = 1
    @Volatile private var glSurfaceW = 1
    @Volatile private var glSurfaceH = 1

    fun initBackend() {
        videoWidthState.intValue = 320
        videoHeightState.intValue = 240
        NativeCore.nativeSetCacheDir(File(activity.cacheDir, "shader_cache").apply { mkdirs() }.absolutePath)

        val initOverlay = N64Prefs.getOverlayProfile(controller.activeSystem)
        activityScope.launch(Dispatchers.IO) {
            ShaderRepository.ensureExtracted(activity)
            shaderSource = runCatching {
                activity.assets.open("storm_n64_post.glsl").bufferedReader().use { it.readText() }
            }.getOrDefault("")
            val playable = ShaderRepository.resolvePlayableSlangpPath(
                activity,
                controller.romOverrides.effectiveShaderPath(initOverlay.retroArchShaderPath),
            )
            NativeCore.nativeSetRetroArchShader(playable)
            requestVideoRender()
        }

        refreshDisplayHz()
        val initCfg = N64Prefs.coreConfigState.value
        activeGraphicsBackend = initCfg.graphicsBackend
        activeCustomDriverPath = initCfg.customVulkanDriverPath
        val wantVulkan = initCfg.graphicsBackend == 1 && isVulkanDeviceSupported()
        useVulkanState.value = wantVulkan
        activeBackendLabelState.value = if (wantVulkan) "Vulkan" else "OpenGL"
        refreshTelemetryAsync(wantVulkan)

        if (wantVulkan) ensureVkView() else ensureGlView()
    }

    private fun ensureGlView(): GLSurfaceView =
        glView ?: createGlSurfaceView().also { glView = it }

    private fun ensureVkView(): SurfaceView =
        vkView ?: createVulkanSurfaceView().also { vkView = it }

    fun updateSafeInsets(left: Float, top: Float, right: Float, bottom: Float) {
        safeLeftPx = left
        safeTopPx = top
        safeRightPx = right
        safeBottomPx = bottom
    }

    fun updateViewportFromRect(screenRect: Rect, containerH: Int) {
        glVpX = screenRect.left.roundToInt()
        glVpY = (containerH - screenRect.bottom).roundToInt().coerceAtLeast(0)
        vkVpY = screenRect.top.roundToInt().coerceAtLeast(0)
        glVpW = screenRect.width.roundToInt().coerceAtLeast(1)
        glVpH = screenRect.height.roundToInt().coerceAtLeast(1)
    }

    fun syncViewportForSurface(width: Int = glSurfaceW, height: Int = glSurfaceH) {
        val cw = width.coerceAtLeast(1)
        val ch = height.coerceAtLeast(1)
        val sys = controller.activeSystem
        val cfg = N64Prefs.coreConfigState.value
        val ov = N64Prefs.getOverlayProfile(sys)
        val isLandscape = cw > ch
        val romOv = controller.romOverrides
        val activeScreen = if (isLandscape) ov.landscapeScreen else ov.portraitScreen
        val effectiveSkinEnabled = romOv.effectiveSkinEnabled(cfg.consoleSkinEnabled, cfg.autoSkinBezelOrientation, isLandscape)
        val effectiveBezelStyle = romOv.effectiveBezelStyle(ov.bezelStyle, cfg.autoSkinBezelOrientation, isLandscape)
        val skinId = if (effectiveSkinEnabled) N64SkinId.fromKey(romOv.effectiveSkinKey(N64Prefs.getSkinKey(sys)), sys) else N64SkinId.NONE
        val cutout = if (skinId == N64SkinId.NONE && SystemBezelStyle.fromKey(effectiveBezelStyle) != SystemBezelStyle.NONE) {
            BezelRepository.getCutoutSpec(activity, effectiveBezelStyle)?.let {
                BezelCutoutSpec(it.left, it.top, it.right, it.bottom, it.portraitLeft, it.portraitTop, it.portraitRight, it.portraitBottom)
            }
        } else null
        val rect = PlayfieldLayoutSolver.solve(
            containerW = cw,
            containerH = ch,
            nativeW = videoWidthState.intValue,
            nativeH = videoHeightState.intValue,
            skinId = skinId,
            aspectMode = romOv.effectiveAspect(cfg.aspectMode),
            customScreen = activeScreen,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
            densityPx = activity.resources.displayMetrics.density,
            bezelCutout = cutout,
            widescreen169 = cfg.widescreen169,
        ).gameRect
        updateViewportFromRect(rect, ch)
    }

    fun refreshDisplayHz(): Float {
        val hz = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.display?.refreshRate ?: 60f
            else @Suppress("DEPRECATION") (activity.windowManager.defaultDisplay?.refreshRate ?: 60f)
        }.getOrDefault(60f)
        displayRefreshHz = hz
        return hz
    }

    fun updateNativeTimingFromFps(nativeFps: Float) {
        if (nativeFps in 48f..52f) {
            baseNativeFps = PAL_FPS
            targetFrameDurationNs = PAL_FRAME_DURATION_NS
        } else if (nativeFps in 30f..120f) {
            baseNativeFps = if (nativeFps in 59.5f..60.5f) NTSC_FPS else nativeFps
            targetFrameDurationNs = (1_000_000_000.0 / baseNativeFps.toDouble()).toLong()
        } else {
            baseNativeFps = NTSC_FPS
            targetFrameDurationNs = FRAME_DURATION_NS
        }
    }

    fun refreshTelemetryAsync(@Suppress("UNUSED_PARAMETER") expectVulkan: Boolean) {
        activityScope.launch(Dispatchers.IO) {
            val tel = VulkanDriverRepository.readGraphicsTelemetry(activity)
            val vkLabel = tel.vulkanDeviceApi.ifBlank { tel.vulkanInstanceApi }.let { ver ->
                if (ver.isNotBlank()) "Vulkan $ver" else "Vulkan"
            }
            val glesLabel = if (tel.glesVersion.isNotBlank()) "GLES ${tel.glesVersion}" else "GLES"
            withContext(Dispatchers.Main) {
                activeBackendLabelState.value = if (useVulkanState.value) vkLabel else glesLabel
            }
        }
    }

    fun fallbackToOpenGlFromVulkan() {
        vulkanReady.set(false)
        vkRenderFailures.set(0)
        vkLock.withLock { NativeCore.nativeVkDestroy() }
        activity.runOnUiThread {
            if (useVulkanState.value && !controller.isDestroying.get()) {
                val gl = ensureGlView()
                useVulkanState.value = false
                activeBackendLabelState.value = "GLES"
                gl.post { runCatching { gl.onResume() }; runCatching { gl.requestRender() } }
                controller.showToast(activity.getString(R.string.toast_vulkan_fallback))
                refreshTelemetryAsync(false)
            }
        }
    }

    fun renderVulkanFrame() {
        if (controller.isDestroying.get() || !vulkanReady.get()) return
        val h = controller.activeHandle()
        if (h == 0L) return
        val cfg = N64Prefs.coreConfigState.value
        val romOv = controller.romOverrides
        val displayMode = romOv.effectiveFilter(N64Prefs.getOverlayProfile(controller.activeSystem).shaderOverlay)
        val ccStrength = if (cfg.colorCorrectionMode == NativeCore.CC_DISABLED) 0f else 1f
        val intScale = romOv.effectiveAspect(cfg.aspectMode) == 1
        var rendered = true
        vkLock.withLock {
            if (vulkanReady.get() && !controller.isDestroying.get()) {
                if (controller.coreLock.tryLock(8L, TimeUnit.MILLISECONDS)) {
                    try {
                        val cur = controller.activeHandle()
                        if (cur != 0L) {
                            rendered = NativeCore.nativeVkRender(
                                cur, glVpX, vkVpY, glVpW, glVpH,
                                displayMode, activeRotationDeg, 0f, ccStrength, false, intScale,
                            )
                        }
                    } finally {
                        controller.coreLock.unlock()
                    }
                }
            }
        }
        if (rendered) vkRenderFailures.set(0)
        else if (vkRenderFailures.incrementAndGet() >= 45) fallbackToOpenGlFromVulkan()
    }

    fun requestVideoRender() {
        if (controller.isDestroying.get()) return
        if (useVulkanState.value) {
            if (Thread.currentThread() === controller.emuThread) {
                renderVulkanFrame()
            } else {
                pendingVkRender.set(true)
                if (controller.isPaused.get()) {
                    controller.pauseLock.withLock { controller.pauseCondition.signalAll() }
                }
            }
        } else {
            glView?.requestRender()
        }
    }

    fun updateSurfaceFrameRateHint(frameGenEnabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || displayRefreshHz < 75f) return
        val canDouble = frameGenEnabled && displayRefreshHz >= 85f
        val targetRate = if (canDouble) baseNativeFps * 2f else baseNativeFps
        if (lastHintedFrameRate == targetRate) return
        activity.runOnUiThread {
            val activeSurface = if (useVulkanState.value) vkView?.holder?.surface else glView?.holder?.surface
            if (activeSurface != null && activeSurface.isValid) {
                runCatching {
                    activeSurface.setFrameRate(targetRate, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
                    lastHintedFrameRate = targetRate
                }
            }
        }
    }

    fun syncPostProcessConfig() {
        val cfg = N64Prefs.coreConfigState.value
        val overlayProf = N64Prefs.getOverlayProfile(controller.activeSystem)
        val effFilter = controller.romOverrides.effectiveFilter(overlayProf.shaderOverlay)
        val fsrMode = when (effFilter) {
            NativeCore.FILTER_FSR1 -> 1
            NativeCore.FILTER_FSR3 -> 2
            else -> 0
        }
        runCatching {
            NativeCore.nativeSetPostProcess(
                fsrMode,
                cfg.fsrSharpness.coerceIn(0, 100) / 100f,
                cfg.fsrQualityMode.coerceIn(0, 5),
                cfg.frameGenerationEnabled,
            )
        }
        if (!cfg.frameGenerationEnabled) runCatching { NativeCore.nativeSetFrameGenAlpha(0.0f) }
        val dMode = cfg.depth3dMode.coerceIn(0, 3)
        val dStrength = cfg.depth3dStrength.coerceIn(25, 100) / 100f
        runCatching { NativeCore.nativeSetDepth3d(dMode, dStrength) }
        controller.onDepthModeChanged(dMode)
        updateSurfaceFrameRateHint(cfg.frameGenerationEnabled)
    }

    fun onResume() {
        refreshDisplayHz()
        val resumeCfg = N64Prefs.coreConfigState.value
        val wantVulkanResume = resumeCfg.graphicsBackend == 1 && isVulkanDeviceSupported()
        val backendChanged = resumeCfg.graphicsBackend != activeGraphicsBackend
        val driverChanged = resumeCfg.customVulkanDriverPath != activeCustomDriverPath
        if (backendChanged || driverChanged) {
            activeGraphicsBackend = resumeCfg.graphicsBackend
            activeCustomDriverPath = resumeCfg.customVulkanDriverPath
            if (wantVulkanResume) {
                if (!useVulkanState.value) {
                    glView?.onPause()
                    ensureVkView()
                    useVulkanState.value = true
                    activeBackendLabelState.value = "Vulkan"
                    refreshTelemetryAsync(true)
                } else if (driverChanged) {
                    reinitVulkanDriver(resumeCfg.customVulkanDriverPath)
                }
            } else if (useVulkanState.value) {
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
                ensureGlView()
                useVulkanState.value = false
                activeBackendLabelState.value = "GLES"
                refreshTelemetryAsync(false)
            }
        }
        if (!useVulkanState.value) {
            ensureGlView().onResume()
            glView?.requestRender()
        }
        val playableResumeShader = ShaderRepository.resolvePlayableSlangpPath(
            activity,
            controller.romOverrides.effectiveShaderPath(N64Prefs.getOverlayProfile(controller.activeSystem).retroArchShaderPath),
        )
        NativeCore.nativeSetRetroArchShader(playableResumeShader)
    }

    private fun reinitVulkanDriver(driverPath: String) {
        val surface = vkView?.holder?.surface
        if (surface != null && surface.isValid) {
            val ok = vkLock.withLock {
                NativeCore.nativeVkDestroy()
                VulkanDriverSafeProbe.guardCustomDriver(
                    context = activity,
                    driverPath = driverPath,
                    onCrashReverted = {
                        N64Prefs.updateCoreConfig { it.copy(customVulkanDriverPath = "") }
                        controller.showToast(activity.getString(R.string.toast_vulkan_fallback))
                    },
                ) { effDriver ->
                    NativeCore.nativeVkInit(surface, effDriver, activity.applicationInfo.nativeLibraryDir, activity.cacheDir.absolutePath)
                }
            }
            vkRenderFailures.set(0)
            vulkanReady.set(ok)
            if (ok) {
                vkLock.withLock { NativeCore.nativeVkResize(glSurfaceW, glSurfaceH) }
                pendingVkRender.set(true)
                refreshTelemetryAsync(true)
            } else {
                fallbackToOpenGlFromVulkan()
            }
        } else {
            fallbackToOpenGlFromVulkan()
        }
    }

    fun onPause() {
        if (!useVulkanState.value) glView?.onPause()
    }

    fun onDestroy() {
        pendingVkRender.set(false)
        vulkanReady.set(false)
        vkLock.withLock { NativeCore.nativeVkDestroy() }
        if (glesInitialized) {
            glesInitialized = false
            glView?.queueEvent { runCatching { NativeCore.nativeGlesDestroy() } }
        }
    }

    private fun isVulkanDeviceSupported(): Boolean {
        val pm = activity.packageManager
        val hasSysFeature = pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
            pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
            File("/system/lib64/libvulkan.so").exists() ||
            File("/system/lib/libvulkan.so").exists() ||
            File("/vendor/lib64/libvulkan.so").exists()
        if (!hasSysFeature) return false
        return runCatching { NativeCore.nativeIsVulkanSupported() }.getOrDefault(false)
    }

    private fun createGlSurfaceView(): GLSurfaceView = SafeN64GlSurfaceView(activity) {
        if (glesInitialized) {
            glesInitialized = false
            runCatching { NativeCore.nativeGlesDestroy() }
        }
    }.apply {
        val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val reqGlEs = am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0x20000
        val preferGles3 = reqGlEs >= 0x30000
        setEGLContextClientVersion(if (preferGles3) 3 else 2)
        setEGLContextFactory(object : GLSurfaceView.EGLContextFactory {
            private val eglContextClientVersion = 0x3098

            override fun createContext(egl: EGL10, display: EGLDisplay, eglConfig: EGLConfig): EGLContext {
                if (preferGles3) {
                    val ctx3 = egl.eglCreateContext(
                        display, eglConfig, EGL10.EGL_NO_CONTEXT,
                        intArrayOf(eglContextClientVersion, 3, EGL10.EGL_NONE),
                    )
                    if (ctx3 != null && ctx3 != EGL10.EGL_NO_CONTEXT) return ctx3
                }
                val ctx2 = egl.eglCreateContext(
                    display, eglConfig, EGL10.EGL_NO_CONTEXT,
                    intArrayOf(eglContextClientVersion, 2, EGL10.EGL_NONE),
                )
                return ctx2 ?: EGL10.EGL_NO_CONTEXT
            }

            override fun destroyContext(egl: EGL10, display: EGLDisplay, context: EGLContext) {
                egl.eglDestroyContext(display, context)
            }
        })
        preserveEGLContextOnPause = true
        setRenderer(object : GLSurfaceView.Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                val src = shaderSource.ifEmpty {
                    runCatching { activity.assets.open("storm_n64_post.glsl").bufferedReader().use { it.readText() } }
                        .getOrDefault("").also { shaderSource = it }
                }
                glesInitialized = NativeCore.nativeGlesInit(src)
                val playable = ShaderRepository.resolvePlayableSlangpPath(
                    activity,
                    controller.romOverrides.effectiveShaderPath(N64Prefs.getOverlayProfile(controller.activeSystem).retroArchShaderPath),
                )
                NativeCore.nativeSetRetroArchShader(playable)
                syncPostProcessConfig()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                glSurfaceW = width.coerceAtLeast(1)
                glSurfaceH = height.coerceAtLeast(1)
                syncViewportForSurface(glSurfaceW, glSurfaceH)
                NativeCore.nativeGlesResize(glSurfaceW, glSurfaceH)
                updateSurfaceFrameRateHint(N64Prefs.coreConfigState.value.frameGenerationEnabled)
                requestRender()
            }

            override fun onDrawFrame(gl: GL10?) {
                if (controller.isDestroying.get()) return
                val h = controller.activeHandle()
                if (h == 0L) return
                val cfg = N64Prefs.coreConfigState.value
                val romOv = controller.romOverrides
                val overlayProf = N64Prefs.getOverlayProfile(controller.activeSystem)
                val ccStrength = if (cfg.colorCorrectionMode == NativeCore.CC_DISABLED) 0f else 1f
                if (controller.coreLock.tryLock(8L, TimeUnit.MILLISECONDS)) {
                    try {
                        val cur = controller.activeHandle()
                        if (cur != 0L) {
                            NativeCore.nativeGlesRender(
                                cur, glVpX, glVpY, glVpW, glVpH,
                                romOv.effectiveFilter(overlayProf.shaderOverlay), 0f, ccStrength, false, romOv.effectiveAspect(cfg.aspectMode) == 1,
                            )
                        }
                    } finally {
                        controller.coreLock.unlock()
                    }
                }
            }
        })
        renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
    }

    private fun createVulkanSurfaceView(): SurfaceView = SurfaceView(activity).apply {
        keepScreenOn = true
        holder.addCallback(object : SurfaceHolder.Callback {
            private fun tryInitVulkanSurface(holder: SurfaceHolder, fallbackOnFail: Boolean) {
                if (controller.isDestroying.get()) return
                val driverPath = N64Prefs.coreConfigState.value.customVulkanDriverPath
                val ok = vkLock.withLock {
                    VulkanDriverSafeProbe.guardCustomDriver(
                        context = activity,
                        driverPath = driverPath,
                        onCrashReverted = {
                            N64Prefs.updateCoreConfig { it.copy(customVulkanDriverPath = "") }
                            controller.showToast(activity.getString(R.string.toast_vulkan_fallback))
                        },
                    ) { effDriver ->
                        NativeCore.nativeVkInit(
                            holder.surface, effDriver, activity.applicationInfo.nativeLibraryDir, activity.cacheDir.absolutePath,
                        )
                    }
                }
                if (ok) {
                    vkRenderFailures.set(0)
                    vulkanReady.set(true)
                    activeBackendLabelState.value = "Vulkan"
                    val playable = ShaderRepository.resolvePlayableSlangpPath(
                        activity,
                        controller.romOverrides.effectiveShaderPath(N64Prefs.getOverlayProfile(controller.activeSystem).retroArchShaderPath),
                    )
                    NativeCore.nativeSetRetroArchShader(playable)
                    syncPostProcessConfig()
                    pendingVkRender.set(true)
                    refreshTelemetryAsync(true)
                } else if (fallbackOnFail) {
                    fallbackToOpenGlFromVulkan()
                }
            }

            override fun surfaceCreated(holder: SurfaceHolder) {
                val frame = holder.surfaceFrame
                if (frame != null && frame.width() > 0 && frame.height() > 0) tryInitVulkanSurface(holder, false)
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                glSurfaceW = width.coerceAtLeast(1)
                glSurfaceH = height.coerceAtLeast(1)
                syncViewportForSurface(glSurfaceW, glSurfaceH)
                refreshDisplayHz()
                if (!vulkanReady.get() && useVulkanState.value && width > 0 && height > 0) tryInitVulkanSurface(holder, true)
                if (vulkanReady.get()) {
                    vkLock.withLock { NativeCore.nativeVkResize(glSurfaceW, glSurfaceH) }
                    updateSurfaceFrameRateHint(N64Prefs.coreConfigState.value.frameGenerationEnabled)
                    pendingVkRender.set(true)
                }
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
            }
        })
    }
}
