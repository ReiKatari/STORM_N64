package com.stormn64.emulator.ui.emulator

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Translate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.stormn64.emulator.R
import com.stormn64.emulator.data.BoxArtRepository
import com.stormn64.emulator.data.GbcaPrefs
import com.stormn64.emulator.data.RaAchievementBadge
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.CheatItem
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.GamepadAxisBinding
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.stormBottomSystemBarPadding
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormn64.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormn64.emulator.ui.emulator.overlay.VirtualGamepadOverlay
import com.stormn64.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormn64.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormn64.emulator.ui.emulator.skin.GbcaSkinId
import com.stormn64.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormn64.emulator.ui.ra.RaActiveLeaderboardData
import com.stormn64.emulator.ui.ra.RaChallengeOverlayStrip
import com.stormn64.emulator.ui.ra.RaLeaderboardTrackerPill
import com.stormn64.emulator.ui.ra.RaMeasuredPill
import com.stormn64.emulator.ui.ra.RaMeasuredProgress
import com.stormn64.emulator.ui.ra.RaStartupSessionBanner
import com.stormn64.emulator.ui.ra.RaSwitchToHardcoreConfirmDialog
import com.stormn64.emulator.ui.ra.RaUnlockToastCard
import com.stormn64.emulator.ui.ra.RaUnlockToastData
import com.stormn64.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormn64.emulator.ui.settings.SettingsActivity
import com.stormn64.emulator.ui.theme.AppOrientationManager
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.StormWatermelonTheme
import com.stormn64.emulator.ui.theme.Theme
import com.stormn64.emulator.ui.theme.WatermelonMono
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.stormgames.n64.NativeCore
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.LockSupport
import java.util.concurrent.locks.ReentrantLock
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.concurrent.withLock
import kotlin.math.roundToInt
import androidx.compose.animation.core.tween

class EmulatorActivity : AppCompatActivity(), SensorEventListener {
    companion object {
        const val EXTRA_ROM_JSON = "extra_rom_json"
        private const val FRAME_DURATION_NS = 16_639_267L // 60.0988 Hz exact NTSC NES refresh
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val coreLock = ReentrantLock()
    private val vkLock = ReentrantLock()

    private var nativeHandle: Long = 0L
    private var romEntry: RomEntry? = null
    private var activeSystem: ConsoleSystem = ConsoleSystem.N64
    private var glView: GLSurfaceView? = null
    private var vkView: SurfaceView? = null
    private var shaderSource: String = ""

    private val useVulkanState = androidx.compose.runtime.mutableStateOf(false)
    private val vulkanReady = AtomicBoolean(false)
    private val pendingVkRender = AtomicBoolean(false)
    private val vkRenderFailures = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile private var displayRefreshHz: Float = 60f
    @Volatile private var targetFrameDurationNs: Long = FRAME_DURATION_NS
    @Volatile private var activeGraphicsBackend: Int = 0
    @Volatile private var activeCustomDriverPath: String = ""

    private val isPaused = AtomicBoolean(false)
    private val isGamepadConnectedState = androidx.compose.runtime.mutableStateOf(false)
    private var inputManagerRef: android.hardware.input.InputManager? = null
    private var inputDeviceListener: android.hardware.input.InputManager.InputDeviceListener? = null

    private fun refreshConnectedGamepadState() {
        val im = inputManagerRef ?: getSystemService(android.hardware.input.InputManager::class.java) ?: return
        var connected = false
        for (id in im.inputDeviceIds) {
            val dev = im.getInputDevice(id) ?: continue
            if (dev.isVirtual) continue
            val src = dev.sources
            val isPad = (src and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD ||
                (src and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK
            val hasButton = dev.hasKeys(
                android.view.KeyEvent.KEYCODE_BUTTON_A,
                android.view.KeyEvent.KEYCODE_BUTTON_B,
                android.view.KeyEvent.KEYCODE_BUTTON_X,
                android.view.KeyEvent.KEYCODE_BUTTON_Y,
                android.view.KeyEvent.KEYCODE_BUTTON_START,
                android.view.KeyEvent.KEYCODE_DPAD_CENTER,
            ).any { it } || (src and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD
            if (isPad && hasButton) {
                connected = true
                break
            }
        }
        isGamepadConnectedState.value = connected
    }
    private val isRunning = AtomicBoolean(false)
    private val fastForward = AtomicBoolean(false)
    private val touchKeyMask = AtomicInteger(0)
    private val touchTurboMask = AtomicInteger(0)
    private val physicalKeyMask = AtomicInteger(0)
    private val physicalTurboMask = AtomicInteger(0)
    private val axisKeyMask = AtomicInteger(0)
    private val axisTurboMask = AtomicInteger(0)
    private val sensorKeyMask = AtomicInteger(0)
    private val rewindHeld = AtomicBoolean(false)
    private val activeAxisActions = HashSet<PhysicalAction>()

    private var emuThread: Thread? = null
    private var sensorManager: SensorManager? = null
    private var powerManager: PowerManager? = null
    private var thermalListenerObj: Any? = null
    private var vibrator: Vibrator? = null
    private var lastRumbleTimeMs = 0L
    @Volatile private var lastShakeTriggerMs = 0L
    private var shakeReleaseJob: Job? = null
    private var sessionStartMs = 0L
    private val isThermalThrottled = AtomicBoolean(false)
    @Volatile private var romSupportsTilt = false
    @Volatile private var romSupportsGyro = false
    @Volatile private var isActivityResumed = false
    @Volatile private var activeDepth3dMode = 0
    @Volatile private var depthUsesRotationVector = false
    @Volatile private var hasDepthBaseline = false
    @Volatile private var baseDepthPitch = 0f
    @Volatile private var baseDepthRoll = 0f
    @Volatile private var smoothDepthTiltX = 0f
    @Volatile private var smoothDepthTiltY = 0f
    private val depthRotMatrix = FloatArray(9)
    private val depthRemappedMatrix = FloatArray(9)
    private val depthOrientAngles = FloatArray(3)

    private val showPauseMenuState = androidx.compose.runtime.mutableStateOf(false)
    private val showSkinPickerState = androidx.compose.runtime.mutableStateOf(false)
    private val showOverlayPickerState = androidx.compose.runtime.mutableStateOf(false)
    private val livePauseFrameState = androidx.compose.runtime.mutableStateOf<Bitmap?>(null)
    private val showRamFinderState = androidx.compose.runtime.mutableStateOf(false)
    private val showMultiplayerState = androidx.compose.runtime.mutableStateOf(false)
    private val showRaAccountState = androidx.compose.runtime.mutableStateOf(false)
    private val linkStatusState = androidx.compose.runtime.mutableStateOf(LinkStatusInfo())
    private val activeCoreLabelState = androidx.compose.runtime.mutableStateOf(NativeCore.CORE_BRAND_NAME)
    private val activeBackendLabelState = androidx.compose.runtime.mutableStateOf("GLES")
    private val rewindFramesState = androidx.compose.runtime.mutableIntStateOf(0)
    private val statusToastState = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val raSessionState = androidx.compose.runtime.mutableStateOf<RaGameSession?>(null)
    private val raHardcoreActive = AtomicBoolean(false)
    private val raHardcoreActiveState = androidx.compose.runtime.mutableStateOf(false)
    private val showSwitchToHardcoreDialogState = androidx.compose.runtime.mutableStateOf(false)
    private val raStartupBannerState = androidx.compose.runtime.mutableStateOf<Pair<RaGameSession, Boolean>?>(null)
    private val raUnlockToastState = androidx.compose.runtime.mutableStateOf<RaUnlockToastData?>(null)
    private val raMeasuredPillState = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val raActiveLeaderboardState = androidx.compose.runtime.mutableStateOf<RaActiveLeaderboardData?>(null)
    private val raPrimedMapState = androidx.compose.runtime.mutableStateOf<Map<Int, RaAchievementBadge>>(emptyMap())
    private val raMeasuredMapState = androidx.compose.runtime.mutableStateOf<Map<Int, RaMeasuredProgress>>(emptyMap())
    private val raRichPresenceState = androidx.compose.runtime.mutableStateOf("")
    @Volatile private var activeRaHash: String = ""
    @Volatile private var lastRaLoggedInState = false
    private var raPollJob: Job? = null
    private var raPingJob: Job? = null
    private var raBannerJob: Job? = null
    private var raUnlockToastJob: Job? = null
    private var raMeasuredPillJob: Job? = null
    private val videoWidthState = androidx.compose.runtime.mutableIntStateOf(256)
    private val videoHeightState = androidx.compose.runtime.mutableIntStateOf(240)
    private val fpsValueState = androidx.compose.runtime.mutableIntStateOf(60)

    private val patchPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) applySoftPatchFromUri(uri)
    }

    @Volatile private var glVpX = 0
    @Volatile private var glVpY = 0
    @Volatile private var vkVpY = 0
    @Volatile private var glVpW = 1
    @Volatile private var glVpH = 1
    @Volatile private var glSurfaceW = 1
    @Volatile private var glSurfaceH = 1
    @Volatile private var activeRotationDeg = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyEdgeToEdgeTheme(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        inputManagerRef = getSystemService(android.hardware.input.InputManager::class.java)
        refreshConnectedGamepadState()
        val devListener = object : android.hardware.input.InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedGamepadState()
            override fun onInputDeviceRemoved(deviceId: Int) = refreshConnectedGamepadState()
            override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedGamepadState()
        }
        inputDeviceListener = devListener
        inputManagerRef?.registerInputDeviceListener(devListener, android.os.Handler(android.os.Looper.getMainLooper()))
        AppThemeManager.applyImmersiveFullscreen(this)

        val rawJson = intent.getStringExtra(EXTRA_ROM_JSON)
        romEntry = rawJson?.let { runCatching { json.decodeFromString<RomEntry>(it) }.getOrNull() }
        val rom = romEntry ?: run {
            Toast.makeText(this, getString(R.string.toast_open_rom_fail), Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        activeSystem = rom.consoleSystem
        videoWidthState.intValue = 256
        videoHeightState.intValue = 240

        ShaderRepository.ensureExtracted(this)
        shaderSource = runCatching {
            assets.open("storm_gbca_lcd.glsl").bufferedReader().use { it.readText() }
        }.getOrDefault("")

        // Apply active per-system RetroArch .slangp shader immediately before renderer creation
        val initOverlay = GbcaPrefs.getOverlayProfile(activeSystem)
        NativeCore.nativeSetRetroArchShader(
            ShaderRepository.resolvePlayableSlangpPath(this, initOverlay.retroArchShaderPath),
        )

        refreshDisplayHz()
        val initCfg = GbcaPrefs.coreConfigState.value
        val vkSupported = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
            java.io.File("/system/lib64/libvulkan.so").exists() ||
            java.io.File("/system/lib/libvulkan.so").exists() ||
            java.io.File("/vendor/lib64/libvulkan.so").exists()
        activeGraphicsBackend = initCfg.graphicsBackend
        activeCustomDriverPath = initCfg.customVulkanDriverPath
        val wantVulkan = initCfg.graphicsBackend == 1 && vkSupported
        useVulkanState.value = wantVulkan
        activeBackendLabelState.value = if (wantVulkan) "Vulkan" else "OpenGL"
        refreshTelemetryAsync(wantVulkan)

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        romSupportsTilt = false
        romSupportsGyro = false
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        val glSurface = createGlSurfaceView()
        glView = glSurface

        val vkSurface = createVulkanSurfaceView()
        vkView = vkSurface

        setContent {
            val initOverlayForTheme = GbcaPrefs.overlayStateFor(activeSystem).value
            val systemThemeOverride = remember(initOverlayForTheme.uiThemeKey) {
                initOverlayForTheme.uiThemeKey.takeIf { it.isNotBlank() }?.let { Theme.fromPreference(it) }
            }
            StormWatermelonTheme(themeOverride = systemThemeOverride) {
                val skinKey = GbcaPrefs.skinStateFor(activeSystem).value
                val skinDim = GbcaPrefs.skinDimmingStateFor(activeSystem).intValue
                val overlayProfile = GbcaPrefs.overlayStateFor(activeSystem).value
                val coreCfg = GbcaPrefs.coreConfigState.value
                val skinId = remember(skinKey, activeSystem, coreCfg.consoleSkinEnabled) {
                    if (coreCfg.consoleSkinEnabled) GbcaSkinId.fromKey(skinKey, activeSystem) else GbcaSkinId.NONE
                }
                val aspectMode = coreCfg.aspectMode
                val isVulkanActive = useVulkanState.value

                LaunchedEffect(overlayProfile.retroArchShaderPath) {
                    val playable = com.stormn64.emulator.data.ShaderRepository.resolvePlayableSlangpPath(
                        this@EmulatorActivity,
                        overlayProfile.retroArchShaderPath,
                    )
                    NativeCore.nativeSetRetroArchShader(playable)
                    requestVideoRender()
                }

                LaunchedEffect(
                    overlayProfile.shaderOverlay,
                    coreCfg.fsrSharpness,
                    coreCfg.fsrQualityMode,
                    coreCfg.frameGenerationEnabled,
                ) {
                    syncPostProcessConfig()
                    requestVideoRender()
                }

                BackHandler {
                    togglePauseMenu()
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                ) {
                    val density = LocalDensity.current
                    val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(1)
                    val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(1)
                    val isLandscape = wPx > hPx
                    val activeScreenCfg = if (isLandscape) overlayProfile.landscapeScreen else overlayProfile.portraitScreen

                    LaunchedEffect(activeScreenCfg.rotationDeg) {
                        activeRotationDeg = activeScreenCfg.rotationDeg
                        NativeCore.nativeGlesSetRotation(activeScreenCfg.rotationDeg)
                        requestVideoRender()
                    }

                    val vpDensity = androidx.compose.ui.platform.LocalDensity.current
                    val vpLayoutDir = androidx.compose.ui.platform.LocalLayoutDirection.current
                    val vpSafeInsets = WindowInsets.safeDrawing
                    val vpSafeL = vpSafeInsets.getLeft(vpDensity, vpLayoutDir).toFloat()
                    val vpSafeT = vpSafeInsets.getTop(vpDensity).toFloat()
                    val vpSafeR = vpSafeInsets.getRight(vpDensity, vpLayoutDir).toFloat()
                    val vpSafeB = vpSafeInsets.getBottom(vpDensity).toFloat()
                    val screenRect = remember(
                        wPx, hPx, activeSystem, skinId, aspectMode,
                        videoWidthState.intValue, videoHeightState.intValue, activeScreenCfg,
                        vpSafeL, vpSafeT, vpSafeR, vpSafeB,
                    ) {
                        computeGameViewportRect(
                            containerW = wPx,
                            containerH = hPx,
                            skinId = skinId,
                            aspectMode = aspectMode,
                            nativeW = videoWidthState.intValue,
                            nativeH = videoHeightState.intValue,
                            customScreen = activeScreenCfg,
                            safeLeftPx = vpSafeL,
                            safeTopPx = vpSafeT,
                            safeRightPx = vpSafeR,
                            safeBottomPx = vpSafeB,
                        )
                    }

                    SideEffect {
                        glVpX = screenRect.left.roundToInt()
                        glVpY = (hPx - screenRect.bottom).roundToInt().coerceAtLeast(0)
                        vkVpY = screenRect.top.roundToInt().coerceAtLeast(0)
                        glVpW = screenRect.width.roundToInt().coerceAtLeast(1)
                        glVpH = screenRect.height.roundToInt().coerceAtLeast(1)
                    }

                    val videoMod = Modifier.fillMaxSize()
                    if (isVulkanActive) {
                        AndroidView(
                            factory = { vkSurface },
                            modifier = videoMod,
                        )
                    } else {
                        AndroidView(
                            factory = { glSurface },
                            modifier = videoMod,
                        )
                    }

                    val effectiveSkinId = remember(skinId, activeScreenCfg, screenRect, wPx, hPx) {
                        val isFullscreenMode = activeScreenCfg.screenPreset == 1 ||
                            activeScreenCfg.screenPreset == 2 ||
                            (activeScreenCfg.useCustom && activeScreenCfg.widthFraction >= 0.96f && activeScreenCfg.heightFraction >= 0.88f)
                        if (isFullscreenMode && activeScreenCfg.hideSkinInFullscreen) GbcaSkinId.NONE else skinId
                    }

                    ConsoleSkinOverlayView(
                        skinId = effectiveSkinId,
                        screenRect = screenRect,
                        dimmingPercent = skinDim,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (effectiveSkinId == GbcaSkinId.NONE &&
                        com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle.fromKey(overlayProfile.bezelStyle) !=
                        com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle.NONE
                    ) {
                        val isFullscreenMode = activeScreenCfg.screenPreset == 1 ||
                            activeScreenCfg.screenPreset == 2 ||
                            (activeScreenCfg.useCustom && activeScreenCfg.widthFraction >= 0.96f && activeScreenCfg.heightFraction >= 0.88f)
                        if (!isFullscreenMode || !activeScreenCfg.hideSkinInFullscreen) {
                            com.stormn64.emulator.ui.emulator.skin.ConsoleBezelOverlayView(
                                system = activeSystem,
                                profile = overlayProfile,
                                screenRect = screenRect,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    val isGamepadConn = isGamepadConnectedState.value
                    val hideGameplayForGamepad = coreCfg.hideTouchOnGamepad && isGamepadConn
                    androidx.compose.animation.AnimatedVisibility(
                        visible = coreCfg.showTouchControls && (!hideGameplayForGamepad || coreCfg.keepHotkeysOnGamepad),
                        enter = androidx.compose.animation.fadeIn(tween(200)),
                        exit = androidx.compose.animation.fadeOut(tween(200)),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                    VirtualGamepadOverlay(
                        system = activeSystem,
                        profile = overlayProfile,
                        fastForwardActive = fastForward.get(),
                        onKeyMaskChanged = { mask ->
                            touchKeyMask.set(mask)
                            pushCombinedKeys()
                        },
                        onAnalogStickChanged = { ax, ay ->
                            if (nativeHandle != 0L) {
                                NativeCore.nativeSetPlayerAnalog(
                                    nativeHandle,
                                    0,
                                    (ax * 32767f).toInt().coerceIn(-32767, 32767),
                                    (ay * 32767f).toInt().coerceIn(-32767, 32767),
                                )
                            }
                        },
                        onQuickSave = { saveStateSlot(0) },
                        onQuickLoad = { loadStateSlot(0) },
                        onToggleFastForward = {
                            val next = !fastForward.get()
                            val mult = applyFastForwardState(next)
                            showToast(if (next) getString(R.string.toast_ff_on_fmt, mult.toInt()) else getString(R.string.toast_ff_off))
                        },
                        onRewindTap = { performRewindStep() },
                        onOpenMenu = { togglePauseMenu() },
                        onTakeScreenshot = { captureScreenshot() },
                        onTurboMaskChanged = { mask ->
                            touchTurboMask.set(mask)
                        },
                        hideGameplayControls = hideGameplayForGamepad,
                    )
                    }

                    if (coreCfg.showTranslateButton) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .stormTopSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(top = 50.dp, end = 12.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC0A0D16))
                                .border(1.dp, Color(0x8800E5FF), CircleShape)
                                .clickable { showToast(getString(R.string.ctrl_show_translate_title)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = stringResource(R.string.ctrl_show_translate_title),
                                tint = Color(0xFF00E5FF),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (coreCfg.showFpsCounter) {
                        val fpsAlign = when (coreCfg.fpsCounterPosition) {
                            1 -> Alignment.TopEnd
                            2 -> Alignment.BottomStart
                            3 -> Alignment.BottomEnd
                            else -> Alignment.TopStart
                        }
                        val isTop = coreCfg.fpsCounterPosition == 0 || coreCfg.fpsCounterPosition == 1
                        EmulatorFpsBadge(
                            fpsState = fpsValueState,
                            modifier = Modifier
                                .align(fpsAlign)
                                .then(if (isTop) Modifier.stormTopSystemBarPadding() else Modifier.stormBottomSystemBarPadding())
                                .stormHorizontalSafePadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }

                    // RetroAchievements Section E Startup Mode Banner
                    AnimatedVisibility(
                        visible = raStartupBannerState.value != null,
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .stormTopSystemBarPadding()
                            .stormHorizontalSafePadding()
                            .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                    ) {
                        raStartupBannerState.value?.let { (sess, hc) ->
                            RaStartupSessionBanner(session = sess, hardcore = hc)
                        }
                    }

                    // RetroAchievements Achievement Unlocked Toast
                    val notifAlign = if (GbcaPrefs.getRaNotifPosition() == "bottom") Alignment.BottomCenter else Alignment.TopCenter
                    AnimatedVisibility(
                        visible = raUnlockToastState.value != null,
                        enter = fadeIn() + slideInVertically { if (notifAlign == Alignment.TopCenter) -it else it },
                        exit = fadeOut() + slideOutVertically { if (notifAlign == Alignment.TopCenter) -it else it },
                        modifier = Modifier
                            .align(notifAlign)
                            .then(
                                if (notifAlign == Alignment.TopCenter) Modifier.stormTopSystemBarPadding()
                                else Modifier.stormBottomSystemBarPadding()
                            )
                            .stormHorizontalSafePadding()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                    ) {
                        raUnlockToastState.value?.let { toast ->
                            RaUnlockToastCard(toast = toast)
                        }
                    }

                    // RetroAchievements Primed Challenge Indicators
                    if (GbcaPrefs.isRaChallengeIndicators() && raPrimedMapState.value.isNotEmpty()) {
                        RaChallengeOverlayStrip(
                            primed = raPrimedMapState.value.values.toList(),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .stormTopSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(top = 12.dp, end = 12.dp),
                        )
                    }

                    // RetroAchievements Measured Progress Pill
                    if (GbcaPrefs.isRaProgressIndicators()) {
                        raMeasuredPillState.value?.let { pillText ->
                            RaMeasuredPill(
                                text = pillText,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .stormTopSystemBarPadding()
                                    .stormHorizontalSafePadding()
                                    .padding(top = 12.dp, start = 12.dp),
                            )
                        }
                    }

                    // RetroAchievements Active Leaderboard Tracker Pill
                    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                        raActiveLeaderboardState.value?.let { lbData ->
                            RaLeaderboardTrackerPill(
                                lb = lbData,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .stormBottomSystemBarPadding()
                                    .stormHorizontalSafePadding()
                                    .padding(end = 12.dp, bottom = 14.dp),
                            )
                        }
                    }

                    statusToastState.value?.let { msg ->
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .stormBottomSystemBarPadding()
                                .stormHorizontalSafePadding()
                                .padding(bottom = 24.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xD90A0D16))
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(msg, color = Color(0xFF00E5FF), fontFamily = WatermelonMono, fontSize = 12.sp)
                        }
                    }

                    if (showPauseMenuState.value) {
                        val coverPath = remember(rom) {
                            BoxArtRepository.getCachedBoxArtPath(this@EmulatorActivity, rom, allowLibretro = true, allowRa = true)
                        }
                        PauseMenuOverlay(
                            rom = rom,
                            system = activeSystem,
                            boxArtPath = coverPath,
                            sessionStartMs = sessionStartMs,
                            activeCoreName = activeCoreLabelState.value,
                            activeBackendLabel = activeBackendLabelState.value,
                            fastForwardActive = fastForward.get(),
                            rewindAvailableFrames = rewindFramesState.intValue,
                            raSession = raSessionState.value,
                            raHardcoreActive = raHardcoreActiveState.value,
                            raRichPresence = raRichPresenceState.value,
                            raPrimedIds = raPrimedMapState.value.keys,
                            raMeasuredMap = raMeasuredMapState.value,
                            linkStatus = linkStatusState.value,
                            onResume = { setPaused(false) },
                            onQuickSave = { slot -> saveStateSlot(slot) },
                            onQuickLoad = { slot -> loadStateSlot(slot) },
                            onSaveSlot = { slot -> saveStateSlot(slot) },
                            onLoadSlot = { slot -> loadStateSlot(slot) },
                            onRewindStep = { performRewindStep() },
                            onToggleFastForward = {
                                val next = !fastForward.get()
                                applyFastForwardState(next)
                            },
                            onToggleHardcoreMode = { targetHc -> requestRaModeSwitch(targetHc) },
                            onHardcoreBlocked = { msg -> showToast(msg) },
                            onOpenSkinPicker = { showSkinPickerState.value = true },
                            onOpenOverlayPicker = { showOverlayPickerState.value = true },
                            onOpenLayoutEditor = {
                                val intent = Intent(this@EmulatorActivity, LayoutEditorActivity::class.java).apply {
                                    putExtra("system", activeSystem.name)
                                }
                                startActivity(intent)
                            },
                            onOpenRamFinder = {
                                if (raHardcoreActive.get()) {
                                    showToast(getString(R.string.ra_hardcore_blocked_ram_finder))
                                } else {
                                    showRamFinderState.value = true
                                }
                            },
                            onOpenMultiplayer = { showMultiplayerState.value = true },
                            onOpenRaAccount = { showRaAccountState.value = true },
                            onFdsFlipSide = if (activeSystem == ConsoleSystem.N64DD) {
                                {
                                    coreLock.withLock {
                                        if (nativeHandle != 0L) NativeCore.nativeDdFlipSide(nativeHandle)
                                    }
                                    showToast(getString(R.string.action_dd_flip))
                                    setPaused(false)
                                }
                            } else null,
                            onFdsEjectInsert = if (activeSystem == ConsoleSystem.N64DD) {
                                {
                                    coreLock.withLock {
                                        if (nativeHandle != 0L) NativeCore.nativeDdEjectInsert(nativeHandle)
                                    }
                                    showToast(getString(R.string.action_dd_eject))
                                    setPaused(false)
                                }
                            } else null,
                            onInsertCoin = if (activeSystem == ConsoleSystem.ALECK64) {
                                {
                                    coreLock.withLock {
                                        if (nativeHandle != 0L) NativeCore.nativeInsertCoin(nativeHandle, 0)
                                    }
                                    showToast(getString(R.string.action_coin))
                                    setPaused(false)
                                }
                            } else null,
                            onMicPulse = null,
                            onConfigApplied = { applyCoreConfig() },
                            onCheatsUpdated = { list -> applyCheats(list) },
                            onApplySoftPatch = {
                                if (raHardcoreActive.get()) {
                                    showToast(getString(R.string.ra_hardcore_blocked_patch))
                                } else {
                                    patchPickerLauncher.launch(arrayOf("*/*"))
                                }
                            },
                            onTakeScreenshot = { captureScreenshot() },
                            onOpenSettings = {
                                startActivity(
                                    Intent(this@EmulatorActivity, SettingsActivity::class.java).apply {
                                        putExtra("in_game", true)
                                    }
                                )
                            },
                            onReset = {
                                coreLock.withLock {
                                    if (nativeHandle != 0L) {
                                        NativeCore.nativeReset(nativeHandle)
                                        NativeCore.raReset(nativeHandle)
                                    }
                                }
                                raPrimedMapState.value = emptyMap()
                                raMeasuredMapState.value = emptyMap()
                                raActiveLeaderboardState.value = null
                                setPaused(false)
                            },
                            onExit = {
                                flushSram()
                                finish()
                            },
                            liveFrameBitmap = livePauseFrameState.value,
                        )
                    }

                    if (showMultiplayerState.value) {
                        MultiplayerDialog(
                            nativeHandle = nativeHandle,
                            romTitle = rom.displayTitle,
                            onConfigChanged = { applyCoreConfig() },
                            onDismiss = { showMultiplayerState.value = false },
                        )
                    }

                    if (showSkinPickerState.value) {
                        ConsoleSkinPickerDialog(
                            initialSystem = activeSystem,
                            onDismiss = { showSkinPickerState.value = false },
                        )
                    }

                    if (showOverlayPickerState.value) {
                        OverlayPickerDialog(
                            initialSystem = activeSystem,
                            liveFrameBitmap = livePauseFrameState.value,
                            onShaderChanged = { sys, path ->
                                if (sys == activeSystem) {
                                    NativeCore.nativeSetRetroArchShader(path)
                                    requestVideoRender()
                                }
                            },
                            onDismiss = { showOverlayPickerState.value = false },
                        )
                    }

                    if (showRamFinderState.value) {
                        val romKey = remember(rom) { RomRepository.getRomStorageKey(rom) }
                        RamCheatFinderDialog(
                            system = activeSystem,
                            onResetSearch = { region, size ->
                                coreLock.withLock {
                                    if (nativeHandle != 0L) NativeCore.nativeMemSearchReset(nativeHandle, region, size) else 0
                                }
                            },
                            onFilterSearch = { op, target ->
                                coreLock.withLock {
                                    if (nativeHandle != 0L) NativeCore.nativeMemSearchFilter(nativeHandle, op, target) else 0
                                }
                            },
                            onFetchResults = {
                                coreLock.withLock {
                                    if (nativeHandle == 0L) emptyList() else {
                                        val addrs = IntArray(64)
                                        val vals = IntArray(64)
                                        val n = NativeCore.nativeMemSearchGetResults(nativeHandle, addrs, vals)
                                        (0 until n).map { idx -> RamSearchHit(addrs[idx], vals[idx]) }
                                    }
                                }
                            },
                            onWriteValue = { region, offset, value, size ->
                                coreLock.withLock {
                                    nativeHandle != 0L && NativeCore.nativeWriteMemory(nativeHandle, region, offset, value, size) == 0
                                }
                            },
                            onAddAsCheat = { name, code ->
                                val cur = GbcaPrefs.getCheatsForRom(romKey)
                                val next = cur + CheatItem(UUID.randomUUID().toString(), name, code, true)
                                GbcaPrefs.saveCheatsForRom(romKey, next)
                                applyCheats(next)
                            },
                            onDismiss = { showRamFinderState.value = false },
                        )
                    }

                    if (showRaAccountState.value) {
                        RetroAchievementsAccountDialog(
                            onHardcoreChanged = { wantsHardcore ->
                                if (raSessionState.value != null || RetroAchievementsClient.isLoggedIn()) {
                                    requestRaModeSwitch(wantsHardcore)
                                } else {
                                    GbcaPrefs.setRaHardcore(wantsHardcore)
                                    if (wantsHardcore) GbcaPrefs.setRaRichPresence(true)
                                }
                            },
                            onDismiss = {
                                showRaAccountState.value = false
                                refreshRaSessionAsync()
                            },
                        )
                    }

                    if (showSwitchToHardcoreDialogState.value) {
                        RaSwitchToHardcoreConfirmDialog(
                            onConfirm = {
                                showSwitchToHardcoreDialogState.value = false
                                executeSwitchToHardcore()
                            },
                            onDismiss = {
                                showSwitchToHardcoreDialogState.value = false
                                GbcaPrefs.setRaHardcore(false)
                            },
                        )
                    }
                }
            }
        }

        bootNativeCore(rom)
    }

    private fun createGlSurfaceView(): GLSurfaceView = GLSurfaceView(this).apply {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(object : GLSurfaceView.Renderer {
            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                NativeCore.nativeGlesInit(shaderSource)
                val playable = ShaderRepository.resolvePlayableSlangpPath(
                    this@EmulatorActivity,
                    GbcaPrefs.getOverlayProfile(activeSystem).retroArchShaderPath,
                )
                NativeCore.nativeSetRetroArchShader(playable)
                syncPostProcessConfig()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                glSurfaceW = width.coerceAtLeast(1)
                glSurfaceH = height.coerceAtLeast(1)
                syncViewportForSurface(glSurfaceW, glSurfaceH)
                NativeCore.nativeGlesResize(glSurfaceW, glSurfaceH)
                updateSurfaceFrameRateHint(GbcaPrefs.coreConfigState.value.frameGenerationEnabled)
            }

            override fun onDrawFrame(gl: GL10?) {
                val h = nativeHandle
                if (h == 0L) return
                val cfg = GbcaPrefs.coreConfigState.value
                val overlayProf = GbcaPrefs.getOverlayProfile(activeSystem)
                val displayMode = overlayProf.shaderOverlay
                val ghosting = 0f
                val ccStrength = if (cfg.colorCorrectionMode == NativeCore.CC_DISABLED) 0f else 1f
                val isGray = false
                val intScale = cfg.aspectMode == 1
                coreLock.withLock {
                    NativeCore.nativeGlesRender(
                        h, glVpX, glVpY, glVpW, glVpH,
                        displayMode, ghosting, ccStrength, isGray, intScale,
                    )
                }
            }
        })
        renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
    }

    private fun createVulkanSurfaceView(): SurfaceView = SurfaceView(this).apply {
        holder.addCallback(object : SurfaceHolder.Callback {
            private fun tryInitVulkanSurface(holder: SurfaceHolder, fallbackOnFail: Boolean) {
                val driverPath = GbcaPrefs.coreConfigState.value.customVulkanDriverPath
                val ok = vkLock.withLock {
                    NativeCore.nativeVkInit(
                        holder.surface,
                        driverPath,
                        applicationInfo.nativeLibraryDir,
                        cacheDir.absolutePath,
                    )
                }
                if (ok) {
                    vkRenderFailures.set(0)
                    vulkanReady.set(true)
                    activeBackendLabelState.value = "Vulkan"
                    val playable = ShaderRepository.resolvePlayableSlangpPath(
                        this@EmulatorActivity,
                        GbcaPrefs.getOverlayProfile(activeSystem).retroArchShaderPath,
                    )
                    NativeCore.nativeSetRetroArchShader(playable)
                    syncPostProcessConfig()
                    pendingVkRender.set(true)
                    refreshTelemetryAsync(true)
                } else if (fallbackOnFail) {
                    vkRenderFailures.set(0)
                    vulkanReady.set(false)
                    useVulkanState.value = false
                    activeBackendLabelState.value = "GLES"
                    glView?.onResume()
                    showToast(getString(R.string.toast_vulkan_fallback))
                    refreshTelemetryAsync(false)
                }
            }

            override fun surfaceCreated(holder: SurfaceHolder) {
                val frame = holder.surfaceFrame
                if (frame != null && frame.width() > 0 && frame.height() > 0) {
                    tryInitVulkanSurface(holder, fallbackOnFail = false)
                }
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                glSurfaceW = width.coerceAtLeast(1)
                glSurfaceH = height.coerceAtLeast(1)
                syncViewportForSurface(glSurfaceW, glSurfaceH)
                refreshDisplayHz()
                if (!vulkanReady.get() && useVulkanState.value && width > 0 && height > 0) {
                    tryInitVulkanSurface(holder, fallbackOnFail = true)
                }
                if (vulkanReady.get()) {
                    vkLock.withLock { NativeCore.nativeVkResize(glSurfaceW, glSurfaceH) }
                    updateSurfaceFrameRateHint(GbcaPrefs.coreConfigState.value.frameGenerationEnabled)
                    pendingVkRender.set(true)
                }
            }

            override fun surfaceDestroyed(holder: SurfaceHolder) {
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
            }
        })
    }


    private fun syncViewportForSurface(width: Int, height: Int) {
        val cw = width.coerceAtLeast(1)
        val ch = height.coerceAtLeast(1)
        val isLand = cw > ch
        val cfg = GbcaPrefs.coreConfigState.value
        val ov = GbcaPrefs.getOverlayProfile(activeSystem)
        val activeScreen = if (isLand) ov.landscapeScreen else ov.portraitScreen
        val skinKey = GbcaPrefs.getSkinKey(activeSystem)
        val skinId = if (cfg.consoleSkinEnabled) com.stormn64.emulator.ui.emulator.skin.GbcaSkinId.fromKey(skinKey, activeSystem) else com.stormn64.emulator.ui.emulator.skin.GbcaSkinId.NONE
        val rect = com.stormn64.emulator.ui.emulator.skin.computeGameViewportRect(
            containerW = cw,
            containerH = ch,
            skinId = skinId,
            aspectMode = cfg.aspectMode,
            nativeW = videoWidthState.intValue,
            nativeH = videoHeightState.intValue,
            customScreen = activeScreen,
        )
        glVpX = kotlin.math.round(rect.left).toInt()
        glVpY = kotlin.math.round(ch - rect.bottom).toInt().coerceAtLeast(0)
        vkVpY = kotlin.math.round(rect.top).toInt().coerceAtLeast(0)
        glVpW = kotlin.math.round(rect.width).toInt().coerceAtLeast(1)
        glVpH = kotlin.math.round(rect.height).toInt().coerceAtLeast(1)
    }

    private fun refreshDisplayHz(): Float {
        val hz = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display?.refreshRate ?: 60f
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay?.refreshRate ?: 60f
            }
        }.getOrDefault(60f)
        displayRefreshHz = hz
        return hz
    }

    private fun refreshTelemetryAsync(@Suppress("UNUSED_PARAMETER") expectVulkan: Boolean) {
        activityScope.launch(Dispatchers.IO) {
            val tel = com.stormn64.emulator.vulkandriver.VulkanDriverRepository.readGraphicsTelemetry(this@EmulatorActivity)
            val vkLabel = tel.vulkanDeviceApi.ifBlank { tel.vulkanInstanceApi }.let { ver ->
                if (ver.isNotBlank()) "Vulkan $ver" else "Vulkan"
            }
            val glesLabel = if (tel.glesVersion.isNotBlank()) "GLES ${tel.glesVersion}" else "GLES"
            withContext(Dispatchers.Main) {
                activeBackendLabelState.value = if (useVulkanState.value) vkLabel else glesLabel
            }
        }
    }

    private fun fallbackToOpenGlFromVulkan() {
        vulkanReady.set(false)
        vkRenderFailures.set(0)
        vkLock.withLock { NativeCore.nativeVkDestroy() }
        runOnUiThread {
            if (useVulkanState.value) {
                useVulkanState.value = false
                activeBackendLabelState.value = "GLES"
                glView?.onResume()
                showToast(getString(R.string.toast_vulkan_fallback))
                refreshTelemetryAsync(false)
            }
        }
    }

    private fun renderVulkanFrame() {
        if (!vulkanReady.get() || nativeHandle == 0L) return
        val cfg = GbcaPrefs.coreConfigState.value
        val overlayProf = GbcaPrefs.getOverlayProfile(activeSystem)
        val displayMode = overlayProf.shaderOverlay
        val ghosting = 0f
        val ccStrength = if (cfg.colorCorrectionMode == NativeCore.CC_DISABLED) 0f else 1f
        val isGray = false
        val intScale = cfg.aspectMode == 1
        var rendered = true
        vkLock.withLock {
            if (vulkanReady.get()) {
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        rendered = NativeCore.nativeVkRender(
                            nativeHandle,
                            glVpX,
                            vkVpY,
                            glVpW,
                            glVpH,
                            displayMode,
                            activeRotationDeg,
                            ghosting,
                            ccStrength,
                            isGray,
                            intScale,
                        )
                    }
                }
            }
        }
        if (rendered) {
            vkRenderFailures.set(0)
        } else if (vkRenderFailures.incrementAndGet() >= 20) {
            fallbackToOpenGlFromVulkan()
        }
    }

    private fun requestVideoRender() {
        if (useVulkanState.value) {
            if (Thread.currentThread() === emuThread) {
                renderVulkanFrame()
            } else {
                pendingVkRender.set(true)
            }
        } else {
            glView?.requestRender()
        }
    }

    private fun bootNativeCore(rom: RomEntry) {
        activityScope.launch(Dispatchers.IO) {
            val cachedRom = RomRepository.materializeRomToCache(this@EmulatorActivity, rom)
            if (cachedRom == null) {
                activityScope.launch(Dispatchers.Main) {
                    Toast.makeText(this@EmulatorActivity, getString(R.string.toast_rom_read_error), Toast.LENGTH_LONG).show()
                    finish()
                }
                return@launch
            }

            val patchFile = if (rom.softPatchUri.isNotBlank()) {
                RomRepository.materializeUriToCache(
                    this@EmulatorActivity,
                    Uri.parse(rom.softPatchUri),
                    "patches",
                )
            } else null

            val h = NativeCore.nativeCreate()
            if (h == 0L) {
                activityScope.launch(Dispatchers.Main) { finish() }
                return@launch
            }

            val raActiveHardcore = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
            raHardcoreActive.set(raActiveHardcore)
            raHardcoreActiveState.value = raActiveHardcore

            coreLock.withLock {
                nativeHandle = h
                applyCoreConfigLocked(h, rom)
                val rc = NativeCore.nativeLoadRomFile(h, cachedRom.absolutePath)
                if (rc != 0) {
                    NativeCore.nativeDestroy(h)
                    nativeHandle = 0L
                    activityScope.launch(Dispatchers.Main) {
                        Toast.makeText(this@EmulatorActivity, getString(R.string.toast_core_start_fail), Toast.LENGTH_LONG).show()
                        finish()
                    }
                    return@launch
                }

                if (patchFile != null) {
                    NativeCore.nativeApplyPatchFile(h, patchFile.absolutePath)
                }

                val sramFile = RomRepository.getSramFile(this@EmulatorActivity, rom)
                if (sramFile.exists() && sramFile.length() > 0L) {
                    NativeCore.nativeLoadSramFile(h, sramFile.absolutePath)
                }

                val wh = IntArray(2)
                val nativeFps = NativeCore.nativeGetVideoInfo(h, wh)
                if (wh[0] > 0 && wh[1] > 0) {
                    videoWidthState.intValue = wh[0]
                    videoHeightState.intValue = wh[1]
                }
                if (nativeFps in 30f..120f) {
                    targetFrameDurationNs = (1_000_000_000.0 / nativeFps.toDouble()).toLong()
                } else {
                    targetFrameDurationNs = FRAME_DURATION_NS
                }

                NativeCore.getRomInfo(h)?.let { info ->
                    val coreName = info.activeCore.ifBlank { NativeCore.CORE_BRAND_NAME }
                    activeCoreLabelState.value = coreName
                    RetroAchievementsClient.currentCoreName = coreName
                }

                // Sync Hardcore gatekeeper BEFORE running any frames (never load save states or cheats in Hardcore)
                NativeCore.setHardcoreMode(h, raActiveHardcore)
                if (raActiveHardcore) {
                    NativeCore.nativeCheatsClear(h)
                } else {
                    val cheats = GbcaPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom))
                    applyCheatsLocked(h, cheats)
                }

                NativeCore.nativeAudioStart(h)
                if (GbcaPrefs.coreConfigState.value.audioMuted) {
                    NativeCore.nativeAudioPause(true)
                }
            }

            sessionStartMs = System.currentTimeMillis()
            syncPostProcessConfig()
            startEmulationLoop()

            // Lookup RetroAchievements & activate live rcheevos runtime if signed in
            lastRaLoggedInState = RetroAchievementsClient.isLoggedIn()
            if (lastRaLoggedInState) {
                val loadedHash = coreLock.withLock {
                    if (nativeHandle != 0L) NativeCore.raGetLoadedRomHash(nativeHandle) else null
                }
                val raHash = loadedHash?.takeIf { it.isNotBlank() }
                    ?: NativeCore.nativeComputeRaHash(cachedRom.absolutePath, rom.platform)
                if (!raHash.isNullOrBlank()) {
                    activeRaHash = raHash
                    val session = RetroAchievementsClient.lookupGameSession(raHash)
                    if (session != null) {
                        raSessionState.value = session
                        val activeHc = raHardcoreActive.get()
                        RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
                        coreLock.withLock {
                            if (nativeHandle != 0L) {
                                activateRaRuntimeLocked(nativeHandle, session, activeHc)
                            }
                        }
                        showRaStartupBanner(session, activeHc)
                        startRaLoops()
                    }
                }
            }
        }
    }

    private fun refreshRaSessionAsync() {
        val rom = romEntry ?: return
        if (!RetroAchievementsClient.isLoggedIn()) {
            raPollJob?.cancel()
            raPingJob?.cancel()
            raSessionState.value = null
            if (raHardcoreActive.get()) {
                raHardcoreActive.set(false)
                raHardcoreActiveState.value = false
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.setHardcoreMode(nativeHandle, false)
                        NativeCore.raClearAll(nativeHandle)
                    }
                }
            }
            return
        }
        activityScope.launch(Dispatchers.IO) {
            val loadedHash = coreLock.withLock {
                if (nativeHandle != 0L) NativeCore.raGetLoadedRomHash(nativeHandle) else null
            }
            val raHash = loadedHash?.takeIf { it.isNotBlank() }
                ?: RomRepository.materializeRomToCache(this@EmulatorActivity, rom)?.let { cachedRom ->
                    NativeCore.nativeComputeRaHash(cachedRom.absolutePath, rom.platform)
                }
                ?: return@launch
            activeRaHash = raHash
            val session = RetroAchievementsClient.lookupGameSession(raHash) ?: return@launch
            val wasNull = raSessionState.value == null
            raSessionState.value = session
            if (wasNull) {
                val activeHc = RetroAchievementsClient.isHardcore()
                raHardcoreActive.set(activeHc)
                raHardcoreActiveState.value = activeHc
                RetroAchievementsClient.startSession(session.gameId, raHash, activeHc)
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.setHardcoreMode(nativeHandle, activeHc)
                        applyCoreConfigLocked(nativeHandle, rom)
                        if (activeHc) NativeCore.nativeCheatsClear(nativeHandle)
                        activateRaRuntimeLocked(nativeHandle, session, activeHc)
                    }
                }
                showRaStartupBanner(session, activeHc)
                startRaLoops()
            }
        }
    }

    private fun sleepUntilNs(targetNs: Long, thermalThrottle: Boolean) {
        var remainingNs = targetNs - System.nanoTime()
        if (remainingNs <= 0L) return
        if (thermalThrottle) {
            LockSupport.parkNanos(remainingNs)
            return
        }
        if (remainingNs > 2_000_000L) {
            LockSupport.parkNanos(remainingNs - 1_500_000L)
        }
        while (isRunning.get() && !isPaused.get()) {
            remainingNs = targetNs - System.nanoTime()
            if (remainingNs <= 0L) break
            if (remainingNs > 400_000L) {
                Thread.yield()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Thread.onSpinWait()
            } else {
                Thread.yield()
            }
        }
    }

    @Volatile private var lastHintedFrameRate: Float = -1f

    private fun updateSurfaceFrameRateHint(frameGenEnabled: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val targetRate = if (frameGenEnabled) 120f else 60f
        if (lastHintedFrameRate == targetRate) return
        runOnUiThread {
            val activeSurface = if (useVulkanState.value) {
                vkView?.holder?.surface
            } else {
                glView?.holder?.surface
            }
            if (activeSurface != null && activeSurface.isValid) {
                runCatching {
                    activeSurface.setFrameRate(targetRate, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                    lastHintedFrameRate = targetRate
                }
            }
        }
    }

    private fun syncPostProcessConfig() {
        val cfg = GbcaPrefs.coreConfigState.value
        val overlayProf = GbcaPrefs.getOverlayProfile(activeSystem)
        val effectiveFilter = overlayProf.shaderOverlay
        val fsrMode = when (effectiveFilter) {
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
        if (!cfg.frameGenerationEnabled) {
            runCatching { NativeCore.nativeSetFrameGenAlpha(0.0f) }
        }
        val dMode = cfg.depth3dMode.coerceIn(0, 3)
        val dStrength = cfg.depth3dStrength.coerceIn(25, 100) / 100f
        runCatching { NativeCore.nativeSetDepth3d(dMode, dStrength) }
        if (dMode != NativeCore.DEPTH_3D_GYRO_PARALLAX) {
            smoothDepthTiltX = 0f
            smoothDepthTiltY = 0f
            hasDepthBaseline = false
            runCatching { NativeCore.nativeSetDepth3dTilt(0f, 0f) }
        }
        if (dMode != activeDepth3dMode) {
            activeDepth3dMode = dMode
            if (isActivityResumed) {
                registerMotionSensorsIfNeeded()
            }
        }
        updateSurfaceFrameRateHint(cfg.frameGenerationEnabled)
    }

    private fun startEmulationLoop() {
        isRunning.set(true)
        emuThread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY)
            var nextTickNs = System.nanoTime()
            var frameCounter = 0
            var fpsFrameCount = 0
            var fpsLastMs = System.currentTimeMillis()
            var wasRewinding = false
            var lastFastForwardMult = 1.0f

            while (isRunning.get()) {
                if (isPaused.get() || nativeHandle == 0L) {
                    if (nativeHandle != 0L && useVulkanState.value && pendingVkRender.compareAndSet(true, false)) {
                        renderVulkanFrame()
                    }
                    try {
                        Thread.sleep(16)
                    } catch (_: InterruptedException) {
                        break
                    }
                    nextTickNs = System.nanoTime()
                    continue
                }

                val ff = fastForward.get()
                val cfg = GbcaPrefs.coreConfigState.value
                val mult = if (ff) cfg.fastForwardMultiplier.roundToInt().coerceIn(2, 8) else 1
                var rumble = 0f
                val isRewindingHeld = rewindHeld.get() && !raHardcoreActive.get()

                if (isRewindingHeld) {
                    if (!wasRewinding) {
                        wasRewinding = true
                        NativeCore.nativeSetRewindActive(nativeHandle, true)
                        NativeCore.nativeAudioPause(shouldMuteAudio())
                    }
                    if (frameCounter % 2 == 0) {
                        var didRewind = false
                        coreLock.withLock {
                            if (nativeHandle != 0L) {
                                val rc = NativeCore.nativeRewindStep(nativeHandle)
                                if (rc == 0) {
                                    didRewind = true
                                    rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                                }
                            }
                        }
                        if (didRewind) {
                            requestVideoRender()
                        }
                    }
                    frameCounter++
                    val remainingNs = nextTickNs + targetFrameDurationNs - System.nanoTime()
                    nextTickNs = System.nanoTime()
                    if (remainingNs > 0L) {
                        sleepUntilNs(System.nanoTime() + remainingNs.coerceAtMost(targetFrameDurationNs), isThermalThrottled.get())
                    }
                    continue
                }
                if (wasRewinding) {
                    wasRewinding = false
                    NativeCore.nativeSetRewindActive(nativeHandle, false)
                    NativeCore.nativeAudioPause(shouldMuteAudio())
                }

                val effFfMult = if (ff) mult.toFloat() else 1.0f
                if (effFfMult != lastFastForwardMult) {
                    lastFastForwardMult = effFfMult
                    coreLock.withLock {
                        if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, effFfMult)
                    }
                }

                val turboHz = cfg.turboRateHz.coerceIn(5, 30)
                val halfPeriod = (30 / turboHz).coerceAtLeast(1)
                val turboPulse = ((frameCounter / halfPeriod) % 2) == 0
                val activeTurboBits = if (turboPulse) {
                    touchTurboMask.get() or physicalTurboMask.get() or axisTurboMask.get()
                } else {
                    0
                }
                val combinedKeys = touchKeyMask.get() or physicalKeyMask.get() or sensorKeyMask.get() or axisKeyMask.get() or activeTurboBits

                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        NativeCore.nativeSetKeys(nativeHandle, combinedKeys)
                        for (i in 0 until mult) {
                            NativeCore.nativeRunFrame(nativeHandle)
                        }
                        if ((frameCounter % 30) == 0) {
                            val whCheck = IntArray(2)
                            NativeCore.nativeGetVideoInfo(nativeHandle, whCheck)
                            if (whCheck[0] > 0 && whCheck[1] > 0 &&
                                (whCheck[0] != videoWidthState.intValue || whCheck[1] != videoHeightState.intValue)
                            ) {
                                videoWidthState.intValue = whCheck[0]
                                videoHeightState.intValue = whCheck[1]
                                syncViewportForSurface(glSurfaceW, glSurfaceH)
                            }
                        }
                    }
                }

                val skip = cfg.frameSkip.coerceIn(0, 4)
                val thermalThrottle = isThermalThrottled.get()
                val shouldRender = skip == 0 || (frameCounter % (skip + 1)) == 0
                val canHalfFrameGen = !useVulkanState.value || displayRefreshHz >= 85f
                val frameGenActive = cfg.frameGenerationEnabled && canHalfFrameGen && !ff && !thermalThrottle && skip == 0

                if (shouldRender) {
                    pendingVkRender.set(false)
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    requestVideoRender()
                } else if (useVulkanState.value && pendingVkRender.compareAndSet(true, false)) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    renderVulkanFrame()
                } else if (!frameGenActive) {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                }

                frameCounter++
                fpsFrameCount++
                val nowFpsMs = System.currentTimeMillis()
                val elapsedFpsMs = nowFpsMs - fpsLastMs
                if (elapsedFpsMs >= 500L) {
                    val measured = ((fpsFrameCount * 1000L) / elapsedFpsMs).toInt().coerceAtLeast(0)
                    fpsValueState.intValue = measured
                    fpsFrameCount = 0
                    fpsLastMs = nowFpsMs
                }
                if (frameCounter % 300 == 0) {
                    flushSramIfDirty()
                }

                val stepDurationNs = targetFrameDurationNs
                if (!ff) {
                    nextTickNs += stepDurationNs
                    val remainingBefore = nextTickNs - System.nanoTime()
                    if (remainingBefore < -stepDurationNs * 4) {
                        nextTickNs = System.nanoTime()
                    } else if (remainingBefore > 0L) {
                        if (frameGenActive) {
                            val midTickNs = nextTickNs - (stepDurationNs / 2L)
                            sleepUntilNs(midTickNs, thermalThrottle)
                            if (isRunning.get() && !isPaused.get() && !fastForward.get()) {
                                NativeCore.nativeSetFrameGenAlpha(0.5f)
                                requestVideoRender()
                            }
                        }
                        sleepUntilNs(nextTickNs, thermalThrottle)
                    }
                } else {
                    NativeCore.nativeSetFrameGenAlpha(0.0f)
                    nextTickNs = System.nanoTime()
                }
            }
        }, "StormN64EmuThread").apply { start() }
    }

    private fun applyCoreConfig() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle != 0L) applyCoreConfigLocked(nativeHandle, rom)
        }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        syncPostProcessConfig()
        requestVideoRender()
    }

    private fun applyCoreConfigLocked(h: Long, @Suppress("UNUSED_PARAMETER") rom: RomEntry) {
        val cfg = GbcaPrefs.coreConfigState.value
        val overlayProf = GbcaPrefs.getOverlayProfile(activeSystem)
        val effFilter = overlayProf.shaderOverlay
        val hc = raHardcoreActive.get()
        val thermalThrottle = isThermalThrottled.get()
        val effRunAhead = if (thermalThrottle) 0 else cfg.runAheadFrames
        val effRewindEnabled = if (hc) false else cfg.rewindEnabled
                val effCompilerMode = if (cfg.enableStormCompiler) cfg.stormCompilerMode else NativeCore.COMPILER_ACCURACY

        NativeCore.nativeSetConfig(
            h,
            effCompilerMode,
            cfg.regionMode,
            cfg.rdpPlugin,
            cfg.cpuCore,
            cfg.resolutionScale.coerceIn(1, 8),
            cfg.enableExpansionPak,
            cfg.pak1,
            cfg.pak2,
            cfg.pak3,
            cfg.pak4,
            cfg.widescreen169,
            false,
            if (effFilter == NativeCore.FILTER_FSR3) 2 else if (effFilter == NativeCore.FILTER_FSR1) 1 else 0,
            cfg.fsrQualityMode,
            cfg.bios64ddIplPath,
            cfg.biosAleck64Path,
            cfg.ddDiskPath,
            cfg.colorCorrectionMode,
            effFilter,
            cfg.audioHighpassMode,
            cfg.audioInterpMode,
            cfg.channelVolumes.toFloatArray(),
            cfg.masterVolume,
            effRunAhead,
            effRewindEnabled,
            cfg.rewindBufferMb,
            cfg.rewindInterval,
            cfg.dynamicRateControl,
            cfg.drcMaxSkew,
            GbcaPrefs.getEffectiveOptimizationProfile(),
        )
        NativeCore.nativeSetUpscale(
            h,
            if (thermalThrottle) 1 else cfg.resolutionScale,
            if (thermalThrottle) NativeCore.UPSCALE_NONE else cfg.upscaleMode,
        )
        NativeCore.nativeSetPerformance(h, if (hc) 100 else cfg.cpuOverclockPct, cfg.frameSkip)
        val wh = IntArray(2)
        val nativeFps = NativeCore.nativeGetVideoInfo(h, wh)
        if (nativeFps in 30f..120f) {
            targetFrameDurationNs = (1_000_000_000.0 / nativeFps.toDouble()).toLong()
        }
        NativeCore.getRomInfo(h)?.let { info ->
            val coreName = info.activeCore.ifBlank { NativeCore.CORE_BRAND_NAME }
            activeCoreLabelState.value = coreName
            RetroAchievementsClient.currentCoreName = coreName
        }
    }

    private fun refreshLinkStatus(): LinkStatusInfo {
        val st = LinkStatusInfo()
        linkStatusState.value = st
        return st
    }

    private fun applyCheats(cheats: List<CheatItem>) {
        if (raHardcoreActive.get()) {
            coreLock.withLock {
                if (nativeHandle != 0L) NativeCore.nativeCheatsClear(nativeHandle)
            }
            showToast(getString(R.string.ra_hardcore_blocked_cheats))
            return
        }
        coreLock.withLock {
            if (nativeHandle != 0L) applyCheatsLocked(nativeHandle, cheats)
        }
    }

    private fun applyCheatsLocked(h: Long, cheats: List<CheatItem>) {
        NativeCore.nativeCheatsClear(h)
        cheats.forEach { c ->
            if (c.enabled) {
                NativeCore.nativeCheatAdd(h, c.name, c.code, true)
            }
        }
    }

    private fun saveStateSlot(slot: Int) {
        val rom = romEntry ?: return
        val file = RomRepository.getStateFile(this, rom, slot)
        val thumbFile = RomRepository.getStateThumbFile(this, rom, slot)
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val rc = NativeCore.nativeSaveStateFile(nativeHandle, file.absolutePath)
            if (rc == 0) {
                val progFile = java.io.File("${file.absolutePath}.raprog")
                if (raSessionState.value != null) {
                    val progBytes = NativeCore.raSerializeProgress(nativeHandle)
                    if (progBytes != null && progBytes.isNotEmpty()) {
                        runCatching { progFile.writeBytes(progBytes) }
                    } else if (progFile.exists()) {
                        progFile.delete()
                    }
                }
                val wh = IntArray(2)
                NativeCore.nativeGetVideoInfo(nativeHandle, wh)
                val w = wh[0].coerceAtLeast(160)
                val h = wh[1].coerceAtLeast(144)
                val px = IntArray(w * h)
                if (NativeCore.nativeCopyFrame(nativeHandle, px, w, NativeCore.PIXEL_FORMAT_RGBA8888) == 0) {
                    for (i in px.indices) {
                        val v = px[i]
                        val r = v and 0xFF
                        val g = (v ushr 8) and 0xFF
                        val b = (v ushr 16) and 0xFF
                        px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.setPixels(px, 0, w, 0, 0, w, h)
                    runCatching {
                        FileOutputStream(thumbFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                    }
                    bmp.recycle()
                }
                showToast(if (slot == 0) getString(R.string.toast_quicksave_ok) else getString(R.string.toast_slot_saved_fmt, slot))
            }
        }
    }

    private fun captureLiveFrameBitmap(): Bitmap? {
        return coreLock.withLock {
            if (nativeHandle == 0L) return@withLock null
            val wh = IntArray(2)
            NativeCore.nativeGetVideoInfo(nativeHandle, wh)
            val w = wh[0].coerceAtLeast(160)
            val h = wh[1].coerceAtLeast(144)
            val px = IntArray(w * h)
            if (NativeCore.nativeCopyFrame(nativeHandle, px, w, NativeCore.PIXEL_FORMAT_RGBA8888) != 0) {
                return@withLock null
            }
            for (i in px.indices) {
                val v = px[i]
                val r = v and 0xFF
                val g = (v ushr 8) and 0xFF
                val b = (v ushr 16) and 0xFF
                px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
            runCatching {
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                    setPixels(px, 0, w, 0, 0, w, h)
                }
            }.getOrNull()
        }
    }

    private fun captureScreenshot() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val wh = IntArray(2)
            NativeCore.nativeGetVideoInfo(nativeHandle, wh)
            val w = wh[0].coerceAtLeast(160)
            val h = wh[1].coerceAtLeast(144)
            val px = IntArray(w * h)
            if (NativeCore.nativeCopyFrame(nativeHandle, px, w, NativeCore.PIXEL_FORMAT_RGBA8888) == 0) {
                for (i in px.indices) {
                    val v = px[i]
                    val r = v and 0xFF
                    val g = (v ushr 8) and 0xFF
                    val b = (v ushr 16) and 0xFF
                    px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.setPixels(px, 0, w, 0, 0, w, h)
                val dir = java.io.File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "STORM_N64").apply { mkdirs() }
                val safeTitle = rom.displayTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "shot" }
                val outFile = java.io.File(dir, "${safeTitle}_${System.currentTimeMillis()}.png")
                val saved = runCatching {
                    FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    true
                }.getOrDefault(false)
                bmp.recycle()
                showToast(if (saved) getString(R.string.toast_screenshot_saved_fmt, outFile.name) else getString(R.string.toast_screenshot_fail))
            }
        }
    }

    private fun applySoftPatchFromUri(uri: Uri) {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_patch))
            return
        }
        val cachePatch = java.io.File(cacheDir, "active_soft_patch_${System.currentTimeMillis()}.patch")
        val copied = runCatching {
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(cachePatch).use { output -> input.copyTo(output) }
            }
            cachePatch.exists() && cachePatch.length() > 4L
        }.getOrDefault(false)
        if (!copied) {
            cachePatch.delete()
            showToast(getString(R.string.toast_patch_read_fail))
            return
        }
        val rc = coreLock.withLock {
            if (nativeHandle == 0L) -1 else NativeCore.nativeApplyPatchFile(nativeHandle, cachePatch.absolutePath)
        }
        cachePatch.delete()
        if (rc == 0) {
            setPaused(false)
            showToast(getString(R.string.toast_patch_applied))
        } else {
            showToast(getString(R.string.toast_patch_incompatible))
        }
    }

    private fun loadStateSlot(slot: Int) {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_load_state))
            return
        }
        val rom = romEntry ?: return
        val file = RomRepository.getStateFile(this, rom, slot)
        if (!file.exists()) {
            showToast(getString(R.string.toast_slot_empty_fmt, slot))
            return
        }
        coreLock.withLock {
            if (nativeHandle == 0L) return
            val rc = NativeCore.nativeLoadStateFile(nativeHandle, file.absolutePath)
            if (rc == NativeCore.STORM_ERR_HARDCORE_BLOCKED) {
                showToast(getString(R.string.ra_hardcore_blocked_load_state))
            } else if (rc == 0) {
                val progFile = java.io.File("${file.absolutePath}.raprog")
                if (progFile.exists() && raSessionState.value != null) {
                    runCatching {
                        val bytes = progFile.readBytes()
                        if (bytes.isNotEmpty()) {
                            NativeCore.raDeserializeProgress(nativeHandle, bytes)
                        }
                    }
                }
                requestVideoRender()
                showToast(if (slot == 0) getString(R.string.toast_quickload_ok) else getString(R.string.toast_slot_loaded_fmt, slot))
            }
        }
    }

    private fun performRewindStep() {
        if (raHardcoreActive.get()) {
            showToast(getString(R.string.ra_hardcore_blocked_rewind))
            return
        }
        coreLock.withLock {
            if (nativeHandle == 0L) return
            NativeCore.nativeFlushRewindAudio(nativeHandle)
            val rc = NativeCore.nativeRewindStep(nativeHandle)
            if (rc == NativeCore.STORM_ERR_HARDCORE_BLOCKED) {
                showToast(getString(R.string.ra_hardcore_blocked_rewind))
            } else if (rc == 0) {
                rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                requestVideoRender()
            } else {
                showToast(getString(R.string.toast_rewind_empty))
            }
        }
    }

    private fun shouldMuteAudio(): Boolean {
        val cfg = GbcaPrefs.coreConfigState.value
        return isPaused.get() || cfg.audioMuted || rewindHeld.get() || (fastForward.get() && cfg.muteAudioOnFastForward)
    }

    private fun applyFastForwardState(enabled: Boolean): Float {
        fastForward.set(enabled)
        val cfg = GbcaPrefs.coreConfigState.value
        val rawMult = if (enabled) cfg.fastForwardMultiplier else 1.0f
        val mult = if (raHardcoreActive.get()) rawMult.coerceAtLeast(1.0f) else rawMult
        val nativeMult = if (enabled) mult.roundToInt().coerceIn(2, 8).toFloat() else 1.0f
        coreLock.withLock {
            if (nativeHandle != 0L) NativeCore.nativeSetFastForward(nativeHandle, nativeMult)
        }
        NativeCore.nativeAudioPause(shouldMuteAudio())
        return mult
    }

    private fun togglePauseMenu() {
        setPaused(!showPauseMenuState.value)
    }

    private fun setPaused(paused: Boolean) {
        isPaused.set(paused)
        showPauseMenuState.value = paused
        NativeCore.nativeAudioPause(shouldMuteAudio())
        if (paused) {
            coreLock.withLock {
                if (nativeHandle != 0L) {
                    rewindFramesState.intValue = NativeCore.nativeRewindAvailableFrames(nativeHandle)
                }
            }
            livePauseFrameState.value = captureLiveFrameBitmap()
            flushSramIfDirty()
        } else if (!showOverlayPickerState.value) {
            livePauseFrameState.value = null
        }
    }

    private fun pushCombinedKeys() {
        val combined = touchKeyMask.get() or physicalKeyMask.get() or sensorKeyMask.get() or axisKeyMask.get()
        if (nativeHandle != 0L) {
            NativeCore.nativeSetKeys(nativeHandle, combined)
        }
    }

    private fun flushSramIfDirty() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle != 0L && NativeCore.nativeIsSramDirty(nativeHandle)) {
                val sramFile = RomRepository.getSramFile(this, rom)
                NativeCore.nativeSaveSramFile(nativeHandle, sramFile.absolutePath)
            }
        }
    }

    private fun flushSram() {
        val rom = romEntry ?: return
        coreLock.withLock {
            if (nativeHandle != 0L) {
                val sramFile = RomRepository.getSramFile(this, rom)
                NativeCore.nativeSaveSramFile(nativeHandle, sramFile.absolutePath)
            }
        }
        if (sessionStartMs > 0L) {
            val deltaSec = ((System.currentTimeMillis() - sessionStartMs) / 1000L).coerceAtLeast(0L)
            sessionStartMs = System.currentTimeMillis()
            val list = GbcaPrefs.getCachedRoms().map {
                if (it.uriString == rom.uriString) {
                    it.copy(
                        lastPlayedEpochMs = System.currentTimeMillis(),
                        totalPlaySeconds = it.totalPlaySeconds + deltaSec,
                    )
                } else it
            }
            GbcaPrefs.saveCachedRoms(list)
        }
    }

    private fun showToast(msg: String) {
        activityScope.launch(Dispatchers.Main) {
            statusToastState.value = msg
            kotlinx.coroutines.delay(1800)
            if (statusToastState.value == msg) statusToastState.value = null
        }
    }

    private fun registerMotionSensorsIfNeeded() {
        val mgr = sensorManager ?: return
        mgr.unregisterListener(this)
        depthUsesRotationVector = false
        hasDepthBaseline = false
        smoothDepthTiltX = 0f
        smoothDepthTiltY = 0f
        val wantDepthParallax = GbcaPrefs.coreConfigState.value.depth3dMode == NativeCore.DEPTH_3D_GYRO_PARALLAX

        val rotSensor = if (wantDepthParallax) {
            mgr.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
                ?: mgr.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        } else null
        if (rotSensor != null) {
            depthUsesRotationVector = true
            mgr.registerListener(this, rotSensor, SensorManager.SENSOR_DELAY_GAME)
        }

        if (wantDepthParallax && !depthUsesRotationVector) {
            mgr.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
                mgr.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun registerThermalListenerApi29() {
        val pm = powerManager ?: return
        val initialThrottled = pm.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        if (isThermalThrottled.getAndSet(initialThrottled) != initialThrottled) {
            applyCoreConfig()
        }
        val listener = (thermalListenerObj as? PowerManager.OnThermalStatusChangedListener)
            ?: PowerManager.OnThermalStatusChangedListener { status ->
                val throttle = status >= PowerManager.THERMAL_STATUS_MODERATE
                if (isThermalThrottled.getAndSet(throttle) != throttle) {
                    applyCoreConfig()
                }
            }.also { thermalListenerObj = it }
        runCatching { pm.addThermalStatusListener(listener) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun unregisterThermalListenerApi29() {
        val pm = powerManager ?: return
        val listener = thermalListenerObj as? PowerManager.OnThermalStatusChangedListener ?: return
        runCatching { pm.removeThermalStatusListener(listener) }
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) {
            AppOrientationManager.applyToActivity(this)
        }
        AppThemeManager.applyImmersiveFullscreen(this)
        refreshDisplayHz()
        val resumeCfg = GbcaPrefs.coreConfigState.value
        val vkSupported = packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_VERSION) ||
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL) ||
            java.io.File("/system/lib64/libvulkan.so").exists() ||
            java.io.File("/system/lib/libvulkan.so").exists() ||
            java.io.File("/vendor/lib64/libvulkan.so").exists()
        val wantVulkanResume = resumeCfg.graphicsBackend == 1 && vkSupported
        val backendChanged = resumeCfg.graphicsBackend != activeGraphicsBackend
        val driverChanged = resumeCfg.customVulkanDriverPath != activeCustomDriverPath
        if (backendChanged || driverChanged) {
            activeGraphicsBackend = resumeCfg.graphicsBackend
            activeCustomDriverPath = resumeCfg.customVulkanDriverPath
            if (wantVulkanResume) {
                if (!useVulkanState.value) {
                    glView?.onPause()
                    useVulkanState.value = true
                    activeBackendLabelState.value = "Vulkan"
                    refreshTelemetryAsync(true)
                } else if (driverChanged) {
                    val surface = vkView?.holder?.surface
                    if (surface != null && surface.isValid) {
                        val ok = vkLock.withLock {
                            NativeCore.nativeVkDestroy()
                            NativeCore.nativeVkInit(
                                surface,
                                resumeCfg.customVulkanDriverPath,
                                applicationInfo.nativeLibraryDir,
                                cacheDir.absolutePath,
                            )
                        }
                        vkRenderFailures.set(0)
                        vulkanReady.set(ok)
                        if (ok) {
                            vkLock.withLock { NativeCore.nativeVkResize(glSurfaceW, glSurfaceH) }
                            pendingVkRender.set(true)
                            refreshTelemetryAsync(true)
                        } else {
                            useVulkanState.value = false
                            activeBackendLabelState.value = "GLES"
                            showToast(getString(R.string.toast_vulkan_fallback))
                            refreshTelemetryAsync(false)
                        }
                    } else {
                        showToast(getString(R.string.toast_vulkan_fallback))
                    }
                }
            } else if (useVulkanState.value) {
                vulkanReady.set(false)
                vkLock.withLock { NativeCore.nativeVkDestroy() }
                useVulkanState.value = false
                activeBackendLabelState.value = "GLES"
                refreshTelemetryAsync(false)
            }
        }
        if (!useVulkanState.value) glView?.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            registerThermalListenerApi29()
        }
        val isLoggedInNow = RetroAchievementsClient.isLoggedIn()
        val wantHardcore = isLoggedInNow && GbcaPrefs.isRaHardcore()
        val wasHardcore = raHardcoreActive.get()
        if (wantHardcore && !wasHardcore) {
            executeSwitchToHardcore()
        } else if (!wantHardcore && wasHardcore) {
            performSwitchToCasual(persistPref = false)
        } else if (!isLoggedInNow && raSessionState.value != null) {
            refreshRaSessionAsync()
        } else if (isLoggedInNow && !lastRaLoggedInState && raSessionState.value == null) {
            refreshRaSessionAsync()
        }
        lastRaLoggedInState = isLoggedInNow
        val playableResumeShader = ShaderRepository.resolvePlayableSlangpPath(
            this,
            GbcaPrefs.getOverlayProfile(activeSystem).retroArchShaderPath,
        )
        NativeCore.nativeSetRetroArchShader(playableResumeShader)
        applyCoreConfig()
        requestVideoRender()
        if (!showPauseMenuState.value) {
            isPaused.set(false)
            NativeCore.nativeAudioPause(shouldMuteAudio())
        }
        registerMotionSensorsIfNeeded()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
        isPaused.set(true)
        shakeReleaseJob?.cancel()
        sensorKeyMask.set(0)
        pushCombinedKeys()
        NativeCore.nativeAudioPause(true)
        flushSram()
        sensorManager?.unregisterListener(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            unregisterThermalListenerApi29()
        }
        if (!useVulkanState.value) glView?.onPause()
    }

    override fun onStop() {
        super.onStop()
        flushSram()
    }

    override fun onDestroy() {
        shakeReleaseJob?.cancel()
        sensorKeyMask.set(0)
        isRunning.set(false)
        isPaused.set(false)
        pendingVkRender.set(false)
        val thread = emuThread
        emuThread = null
        thread?.interrupt()
        val handleToDestroy = nativeHandle
        nativeHandle = 0L
        // Perform thread join + SRAM flush + EGL/libretro nativeDestroy on a dedicated worker thread
        // (NEVER call eglMakeCurrent/libretro deinit on Android's Main UI thread — prevents exit crash/ANR!)
        Thread({
            runCatching { thread?.join(6000L) }
            runCatching { flushSram() }
            coreLock.withLock {
                if (handleToDestroy != 0L) {
                    runCatching { NativeCore.nativeDestroy(handleToDestroy) }
                }
            }
        }, "StormCoreTeardown").start()
        vulkanReady.set(false)
        vkLock.withLock { NativeCore.nativeVkDestroy() }
        glView?.queueEvent { NativeCore.nativeGlesDestroy() }
        RetroAchievementsClient.currentCoreName = null
        activityScope.cancel()
        inputDeviceListener?.let { l -> inputManagerRef?.unregisterInputDeviceListener(l) }
        super.onDestroy()
    }

    private fun updateDepthParallaxTilt(rawRoll: Float, rawPitch: Float) {
        if (!hasDepthBaseline) {
            baseDepthRoll = rawRoll
            baseDepthPitch = rawPitch
            hasDepthBaseline = true
            return
        }
        val targetX = ((rawRoll - baseDepthRoll) / 0.42f).coerceIn(-1f, 1f)
        val targetY = ((rawPitch - baseDepthPitch) / 0.42f).coerceIn(-1f, 1f)
        smoothDepthTiltX += (targetX - smoothDepthTiltX) * 0.18f
        smoothDepthTiltY += (targetY - smoothDepthTiltY) * 0.18f
        NativeCore.nativeSetDepth3dTilt(
            smoothDepthTiltX.coerceIn(-1f, 1f),
            smoothDepthTiltY.coerceIn(-1f, 1f),
        )
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || nativeHandle == 0L) return
        val cfg = GbcaPrefs.coreConfigState.value
        val wantDepthParallax = cfg.depth3dMode == NativeCore.DEPTH_3D_GYRO_PARALLAX
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> if (wantDepthParallax) {
                SensorManager.getRotationMatrixFromVector(depthRotMatrix, event.values)
                val dispRot = @Suppress("DEPRECATION") windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                val (axisX, axisY) = when (dispRot) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(depthRotMatrix, axisX, axisY, depthRemappedMatrix)
                SensorManager.getOrientation(depthRemappedMatrix, depthOrientAngles)
                updateDepthParallaxTilt(depthOrientAngles[2], depthOrientAngles[1])
            }
            Sensor.TYPE_ACCELEROMETER -> {
                if (wantDepthParallax && !depthUsesRotationVector) {
                    val dispRot = @Suppress("DEPRECATION") windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                    val ax = event.values[0] / 9.81f
                    val ay = event.values[1] / 9.81f
                    val (rx, ry) = when (dispRot) {
                        Surface.ROTATION_90 -> -ay to ax
                        Surface.ROTATION_180 -> -ax to -ay
                        Surface.ROTATION_270 -> ay to -ax
                        else -> ax to ay
                    }
                    updateDepthParallaxTilt(rx.coerceIn(-1f, 1f), ry.coerceIn(-1f, 1f))
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return super.onKeyDown(keyCode, event)
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
            togglePauseMenu()
            return true
        }
        val matches = PhysicalAction.entries.filter {
            val mapped = GbcaPrefs.getKeyCodeForAction(it)
            mapped != 0 && !GamepadAxisBinding.isAxis(mapped) && mapped == keyCode
        }
        if (matches.isNotEmpty()) {
            var updatedMask = false
            matches.forEach { matched ->
                if (matched.isTurbo && matched.coreKeyMask != 0) {
                    physicalTurboMask.updateAndGet { it or matched.coreKeyMask }
                    updatedMask = true
                } else if (matched.coreKeyMask != 0) {
                    physicalKeyMask.updateAndGet { it or matched.coreKeyMask }
                    updatedMask = true
                } else if (event?.repeatCount == 0) {
                    handleHotkey(matched, pressed = true)
                }
            }
            if (updatedMask) pushCombinedKeys()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return super.onKeyUp(keyCode, event)
        val matches = PhysicalAction.entries.filter {
            val mapped = GbcaPrefs.getKeyCodeForAction(it)
            mapped != 0 && !GamepadAxisBinding.isAxis(mapped) && mapped == keyCode
        }
        if (matches.isNotEmpty()) {
            var updatedMask = false
            matches.forEach { matched ->
                if (matched.isTurbo && matched.coreKeyMask != 0) {
                    physicalTurboMask.updateAndGet { it and matched.coreKeyMask.inv() }
                    updatedMask = true
                } else if (matched.coreKeyMask != 0) {
                    physicalKeyMask.updateAndGet { it and matched.coreKeyMask.inv() }
                    updatedMask = true
                } else {
                    handleHotkey(matched, pressed = false)
                }
            }
            if (updatedMask) pushCombinedKeys()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event != null &&
            ((event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
             (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD)
        ) {
            var customKeyBits = 0
            var customTurboBits = 0
            val boundAxes = HashSet<Int>()

            PhysicalAction.entries.forEach { action ->
                val mapped = GbcaPrefs.getKeyCodeForAction(action)
                if (!GamepadAxisBinding.isAxis(mapped)) return@forEach
                val axis = GamepadAxisBinding.axisCode(mapped)
                val positive = GamepadAxisBinding.isPositive(mapped)
                boundAxes.add(axis)

                val value = event.getAxisValue(axis)
                val pressed = if (positive) value > 0.45f else value < -0.45f
                if (action.isTurbo && action.coreKeyMask != 0) {
                    if (pressed) customTurboBits = customTurboBits or action.coreKeyMask
                } else if (action.coreKeyMask != 0) {
                    if (pressed) customKeyBits = customKeyBits or action.coreKeyMask
                } else {
                    val wasPressed = action in activeAxisActions
                    if (pressed && !wasPressed) {
                        activeAxisActions.add(action)
                        handleHotkey(action, pressed = true)
                    } else if (!pressed && wasPressed) {
                        activeAxisActions.remove(action)
                        handleHotkey(action, pressed = false)
                    }
                }
            }
            axisKeyMask.set(customKeyBits)
            axisTurboMask.set(customTurboBits)

            val hatX = if (MotionEvent.AXIS_HAT_X in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hatY = if (MotionEvent.AXIS_HAT_Y in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            val stickX = if (MotionEvent.AXIS_X in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_X)
            val stickY = if (MotionEvent.AXIS_Y in boundAxes) 0f else event.getAxisValue(MotionEvent.AXIS_Y)
            val deadStick = 0.08f
            val cleanStickX = if (kotlin.math.abs(stickX) > deadStick) stickX else 0f
            val cleanStickY = if (kotlin.math.abs(stickY) > deadStick) stickY else 0f
            if (nativeHandle != 0L) {
                NativeCore.nativeSetPlayerAnalog(
                    nativeHandle,
                    0,
                    (cleanStickX * 32767f).toInt().coerceIn(-32767, 32767),
                    (cleanStickY * 32767f).toInt().coerceIn(-32767, 32767),
                )
            }

            var maskBits = 0
            if (hatX < -0.45f) maskBits = maskBits or NativeCore.KEY_LEFT
            if (hatX > 0.45f) maskBits = maskBits or NativeCore.KEY_RIGHT
            if (hatY < -0.45f) maskBits = maskBits or NativeCore.KEY_UP
            if (hatY > 0.45f) maskBits = maskBits or NativeCore.KEY_DOWN

            val axisControlled = NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT or
                NativeCore.KEY_UP or NativeCore.KEY_DOWN
            physicalKeyMask.updateAndGet { (it and axisControlled.inv()) or maskBits }
            pushCombinedKeys()
            return true
        }
        return super.onGenericMotionEvent(event)
    }

    private fun handleHotkey(action: PhysicalAction, pressed: Boolean) {
        val cfg = GbcaPrefs.coreConfigState.value
        when (action) {
            PhysicalAction.FAST_FORWARD -> {
                if (cfg.fastForwardMode == com.stormn64.emulator.model.FastForwardMode.HOLD.prefValue) {
                    applyFastForwardState(pressed)
                } else if (pressed) {
                    val next = !fastForward.get()
                    val mult = applyFastForwardState(next)
                    showToast(if (next) getString(R.string.toast_ff_on_fmt, mult.toInt()) else getString(R.string.toast_ff_off))
                }
            }
            PhysicalAction.HOLD_FAST_FORWARD -> applyFastForwardState(pressed)
            PhysicalAction.OPEN_MENU, PhysicalAction.PAUSE_TOGGLE -> if (pressed) togglePauseMenu()
            PhysicalAction.TOGGLE_SOFT_INPUT -> if (pressed) {
                GbcaPrefs.updateCoreConfig { it.copy(showTouchControls = !it.showTouchControls) }
            }
            PhysicalAction.SCREEN_VIEW_LOCK -> if (pressed) {
                GbcaPrefs.updateCoreConfig { it.copy(screenViewLocked = !it.screenViewLocked) }
                showToast(getString(if (GbcaPrefs.coreConfigState.value.screenViewLocked) R.string.screen_view_locked_toast else R.string.screen_view_unlocked_toast))
            }
            PhysicalAction.TAKE_SCREENSHOT -> if (pressed) captureScreenshot()
            PhysicalAction.RESET_ROM -> if (pressed) {
                val h = nativeHandle
                if (h != 0L) NativeCore.nativeReset(h)
            }
            PhysicalAction.REWIND -> {
                rewindHeld.set(pressed)
                if (nativeHandle != 0L) {
                    NativeCore.nativeSetRewindActive(nativeHandle, pressed)
                }
                NativeCore.nativeAudioPause(shouldMuteAudio())
                if (pressed) performRewindStep()
            }
            PhysicalAction.QUICK_SAVE -> if (pressed) saveStateSlot(0)
            PhysicalAction.QUICK_LOAD -> if (pressed) loadStateSlot(0)
            else -> {}
        }
    }

    private fun activateRaRuntimeLocked(h: Long, session: RaGameSession, hardcore: Boolean) {
        NativeCore.raClearAll(h)
        for (ach in session.achievements) {
            val alreadyUnlocked = if (hardcore) ach.unlockedHardcore else ach.unlocked
            if (ach.flags == 3 && ach.memAddr.isNotBlank() && !alreadyUnlocked) {
                NativeCore.raActivateAchievement(h, ach.id, ach.memAddr)
            }
        }
        for (lb in session.leaderboards) {
            if (!lb.hidden && lb.mem.isNotBlank()) {
                NativeCore.raActivateLeaderboard(h, lb.id, lb.mem, lb.format)
            }
        }
        if (session.richPresencePatch.isNotBlank() && (hardcore || GbcaPrefs.isRaRichPresence())) {
            NativeCore.raActivateRichPresence(h, session.richPresencePatch)
        }
    }

    private fun showRaStartupBanner(session: RaGameSession, hardcore: Boolean) {
        raBannerJob?.cancel()
        raBannerJob = activityScope.launch(Dispatchers.Main) {
            raStartupBannerState.value = session to hardcore
            delay(4000L)
            raStartupBannerState.value = null
        }
    }

    private fun showRaUnlockToast(ach: RaAchievementBadge, hardcore: Boolean) {
        if (!GbcaPrefs.isRaNotifications()) return
        raUnlockToastJob?.cancel()
        raUnlockToastJob = activityScope.launch(Dispatchers.Main) {
            raUnlockToastState.value = RaUnlockToastData(ach, hardcore)
            delay(5000L)
            raUnlockToastState.value = null
        }
    }

    private fun showRaMeasuredPill(text: String) {
        if (!GbcaPrefs.isRaProgressIndicators()) return
        raMeasuredPillJob?.cancel()
        raMeasuredPillJob = activityScope.launch(Dispatchers.Main) {
            raMeasuredPillState.value = text
            delay(2800L)
            raMeasuredPillState.value = null
        }
    }

    private fun startRaLoops() {
        raPollJob?.cancel()
        raPingJob?.cancel()

        raPollJob = activityScope.launch(Dispatchers.Default) {
            while (isActive && isRunning.get()) {
                delay(100L)
                if (isPaused.get() || nativeHandle == 0L) continue
                val events = mutableListOf<String>()
                var rpText = ""
                coreLock.withLock {
                    if (nativeHandle != 0L) {
                        while (true) {
                            val ev = NativeCore.raPollEvent(nativeHandle) ?: break
                            events.add(ev)
                        }
                        rpText = NativeCore.raGetRichPresence(nativeHandle).orEmpty()
                    }
                }
                if (rpText.isNotBlank() || events.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        if (rpText.isNotBlank()) {
                            raRichPresenceState.value = rpText
                        }
                        for (ev in events) {
                            handleRaEvent(ev)
                        }
                    }
                }
            }
        }

        raPingJob = activityScope.launch(Dispatchers.IO) {
            delay(5_000L)
            while (isActive && isRunning.get()) {
                val sess = raSessionState.value
                val hash = activeRaHash
                if (sess != null && hash.isNotBlank() && nativeHandle != 0L) {
                    val rp = coreLock.withLock {
                        if (nativeHandle != 0L) NativeCore.raGetRichPresence(nativeHandle).orEmpty() else ""
                    }
                    if (rp.isNotBlank()) {
                        raRichPresenceState.value = rp
                    }
                    RetroAchievementsClient.sendPing(sess.gameId, hash, rp, raHardcoreActive.get())
                }
                delay(120_000L)
            }
        }
    }

    private fun handleRaEvent(rawEvent: String) {
        val parts = rawEvent.split('|', limit = 5)
        val type = parts.getOrNull(0)?.toIntOrNull() ?: return
        val id = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val value = parts.getOrNull(2)?.toLongOrNull() ?: 0L
        val target = parts.getOrNull(3)?.toLongOrNull() ?: 0L
        val formatted = parts.getOrNull(4) ?: ""
        val sess = raSessionState.value ?: return
        val isHc = raHardcoreActive.get()

        when (type) {
            NativeCore.RA_EVT_ACH_TRIGGERED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                val updatedList = sess.achievements.map {
                    if (it.id == id) {
                        it.copy(
                            unlocked = true,
                            unlockedCasual = true,
                            unlockedHardcore = it.unlockedHardcore || isHc,
                        )
                    } else it
                }
                raSessionState.value = sess.copy(achievements = updatedList)
                raPrimedMapState.value = raPrimedMapState.value - id
                raMeasuredMapState.value = raMeasuredMapState.value - id
                coreLock.withLock {
                    if (nativeHandle != 0L) NativeCore.raDeactivateAchievement(nativeHandle, id)
                }
                showRaUnlockToast(ach, isHc)
                val hash = activeRaHash.ifBlank { sess.gameHash }
                activityScope.launch(Dispatchers.IO) {
                    RetroAchievementsClient.awardAchievement(id, isHc, hash)
                }
            }
            NativeCore.RA_EVT_ACH_PRIMED -> {
                val ach = sess.achievements.firstOrNull { it.id == id } ?: return
                raPrimedMapState.value = raPrimedMapState.value + (id to ach)
            }
            NativeCore.RA_EVT_ACH_UNPRIMED, NativeCore.RA_EVT_ACH_RESET -> {
                raPrimedMapState.value = raPrimedMapState.value - id
            }
            NativeCore.RA_EVT_ACH_MEASURED -> {
                val ach = sess.achievements.firstOrNull { it.id == id }
                raMeasuredMapState.value = raMeasuredMapState.value + (id to RaMeasuredProgress(value, target, formatted))
                val label = formatted.ifBlank { "$value/$target" }
                showRaMeasuredPill(if (ach != null) "${ach.title}: $label" else label)
            }
            NativeCore.RA_EVT_LBOARD_STARTED, NativeCore.RA_EVT_LBOARD_UPDATED -> {
                if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                    val lb = sess.leaderboards.firstOrNull { it.id == id }
                    val scoreLabel = formatted.ifBlank { value.toString() }
                    raActiveLeaderboardState.value = RaActiveLeaderboardData(
                        id = id,
                        title = lb?.title ?: getString(R.string.ra_leaderboard_fallback_fmt, id),
                        scoreText = scoreLabel,
                    )
                }
            }
            NativeCore.RA_EVT_LBOARD_CANCELED -> {
                if (raActiveLeaderboardState.value?.id == id) {
                    raActiveLeaderboardState.value = null
                }
            }
            NativeCore.RA_EVT_LBOARD_TRIGGERED -> {
                if (raActiveLeaderboardState.value?.id == id) {
                    raActiveLeaderboardState.value = null
                }
                val lb = sess.leaderboards.firstOrNull { it.id == id }
                val scoreLabel = formatted.ifBlank { value.toString() }
                if (isHc) {
                    val hash = activeRaHash.ifBlank { sess.gameHash }
                    activityScope.launch(Dispatchers.IO) {
                        RetroAchievementsClient.submitLeaderboard(id, value.toInt(), hash, true)
                    }
                    if (RetroAchievementsClient.isLeaderboardPopupsEnabled()) {
                        showToast(getString(R.string.ra_lb_submitted_fmt, lb?.title ?: getString(R.string.ra_leaderboard_fallback_fmt, id), scoreLabel))
                    }
                }
            }
        }
    }

    private fun requestRaModeSwitch(targetHardcore: Boolean) {
        if (targetHardcore == raHardcoreActive.get()) {
            GbcaPrefs.setRaHardcore(targetHardcore)
            return
        }
        if (!targetHardcore) {
            // Hardcore -> Casual allowed immediately without console reset
            performSwitchToCasual(persistPref = true)
        } else {
            // Casual -> Hardcore MUST confirm full console reset
            showSwitchToHardcoreDialogState.value = true
        }
    }

    private fun performSwitchToCasual(persistPref: Boolean = true) {
        if (persistPref) {
            GbcaPrefs.setRaHardcore(false)
        }
        raHardcoreActive.set(false)
        raHardcoreActiveState.value = false
        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.setHardcoreMode(nativeHandle, false)
                romEntry?.let { rom ->
                    applyCoreConfigLocked(nativeHandle, rom)
                    val cheats = GbcaPrefs.getCheatsForRom(RomRepository.getRomStorageKey(rom))
                    applyCheatsLocked(nativeHandle, cheats)
                }
                raSessionState.value?.let { activateRaRuntimeLocked(nativeHandle, it, false) }
            }
        }
        showToast(getString(R.string.ra_switched_casual_toast))
        val sess = raSessionState.value
        if (RetroAchievementsClient.isLoggedIn()) {
            if (sess != null) {
                showRaStartupBanner(sess, false)
                val hash = activeRaHash.ifBlank { sess.gameHash }
                if (hash.isNotBlank()) {
                    activityScope.launch(Dispatchers.IO) {
                        RetroAchievementsClient.startSession(sess.gameId, hash, false)
                    }
                }
            } else {
                refreshRaSessionAsync()
            }
        } else {
            refreshRaSessionAsync()
        }
    }

    private fun executeSwitchToHardcore() {
        GbcaPrefs.setRaHardcore(true)
        GbcaPrefs.setRaRichPresence(true)
        raHardcoreActive.set(true)
        raHardcoreActiveState.value = true
        raPrimedMapState.value = emptyMap()
        raMeasuredMapState.value = emptyMap()
        raActiveLeaderboardState.value = null

        coreLock.withLock {
            if (nativeHandle != 0L) {
                NativeCore.nativeCheatsClear(nativeHandle)
                if (fastForward.get()) {
                    val clamped = GbcaPrefs.coreConfigState.value.fastForwardMultiplier.coerceAtLeast(1.0f)
                    NativeCore.nativeSetFastForward(nativeHandle, clamped)
                }
                romEntry?.let { applyCoreConfigLocked(nativeHandle, it) }
                NativeCore.setHardcoreMode(nativeHandle, true)
                NativeCore.nativeReset(nativeHandle)
                NativeCore.raReset(nativeHandle)
                raSessionState.value?.let { activateRaRuntimeLocked(nativeHandle, it, true) }
            }
        }

        refreshLinkStatus()
        requestVideoRender()
        showToast(getString(R.string.ra_switched_hardcore_toast))
        val sess = raSessionState.value
        if (sess != null) {
            showRaStartupBanner(sess, true)
            val hash = activeRaHash.ifBlank { sess.gameHash }
            if (hash.isNotBlank()) {
                activityScope.launch(Dispatchers.IO) {
                    RetroAchievementsClient.startSession(sess.gameId, hash, true)
                }
            }
            startRaLoops()
        } else if (RetroAchievementsClient.isLoggedIn()) {
            refreshRaSessionAsync()
        }
    }
}

@Composable
private fun EmulatorFpsBadge(
    fpsState: androidx.compose.runtime.IntState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xAA05070E))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = "${fpsState.intValue} FPS",
            color = Color(0xFF00E5FF),
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
        )
    }
}
