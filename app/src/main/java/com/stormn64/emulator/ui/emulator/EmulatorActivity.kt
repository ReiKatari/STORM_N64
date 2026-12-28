package com.stormn64.emulator.ui.emulator
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.net.Uri
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormn64.emulator.ui.common.isSoftwareKeyboardVisible
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.stormn64.emulator.netplay.StormNetplayUiSync
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import com.stormn64.emulator.R
import com.stormn64.emulator.data.BoxArtRepository
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.GamepadAxisBinding
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.LocalIsTvMode
import com.stormn64.emulator.ui.common.ProvideStormTvMode
import com.stormn64.emulator.ui.common.StormFolderPickerLogic
import com.stormn64.emulator.ui.common.StormTvInputDispatcher
import com.stormn64.emulator.ui.common.StormTvMode
import com.stormn64.emulator.ui.emulator.overlay.BezelCutoutSpec
import com.stormn64.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormn64.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import com.stormn64.emulator.ui.emulator.overlay.VirtualGamepadOverlay
import com.stormn64.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormn64.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormn64.emulator.ui.emulator.skin.BezelRepository
import com.stormn64.emulator.ui.emulator.skin.ConsoleBezelOverlayView
import com.stormn64.emulator.ui.emulator.skin.ConsoleSkinOverlayView
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormn64.emulator.ui.settings.SettingsActivity
import com.stormn64.emulator.ui.theme.AppOrientationManager
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.StormWatermelonTheme
import com.stormn64.emulator.ui.theme.Theme
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.stormgames.n64.NativeCore
import kotlin.math.roundToInt
class EmulatorActivity : AppCompatActivity(), SensorEventListener {
    companion object {
        const val EXTRA_ROM_JSON = "extra_rom_json"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val activityScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, _ -> }
    )

    private lateinit var controller: EmulatorController
    private lateinit var surfaceHost: EmulatorSurfaceHost
    private lateinit var inputBridge: EmulatorInputBridge
    private lateinit var saveManager: EmulatorSaveStateManager
    private lateinit var netplayBridge: EmulatorNetplayBridge
    private lateinit var raBridge: EmulatorRaBridge

    private val showSkinPickerState = mutableStateOf(false)
    private val showOverlayPickerState = mutableStateOf(false)
    private val showRamFinderState = mutableStateOf(false)
    private val showMultiplayerState = mutableStateOf(false)
    private val showRaAccountState = mutableStateOf(false)
    private val tvFilePickerPurposeState = mutableStateOf<TvFilePickerPurpose?>(null)
    private val surfaceMountReadyState = mutableStateOf(false)
    private var activeFocusManager: FocusManager? = null
    private var prevGameplayRightMouseDown = false

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        isGameplayPassthrough = {
            !::controller.isInitialized || (
                !controller.showPauseMenuState.value &&
                    !showSkinPickerState.value &&
                    !showOverlayPickerState.value &&
                    !showRamFinderState.value &&
                    !showMultiplayerState.value &&
                    !showRaAccountState.value &&
                    tvFilePickerPurposeState.value == null &&
                    !raBridge.showSwitchToHardcoreDialogState.value
                )
        },
        onBack = {
            onBackPressedDispatcher.onBackPressed()
            true
        },
        onMenu = {
            if (::controller.isInitialized &&
                controller.showPauseMenuState.value &&
                !showSkinPickerState.value &&
                !showOverlayPickerState.value &&
                !showRamFinderState.value &&
                !showMultiplayerState.value &&
                !showRaAccountState.value &&
                tvFilePickerPurposeState.value == null &&
                !raBridge.showSwitchToHardcoreDialogState.value
            ) {
                inputBridge.rebuildFastInputCache()
                controller.setPaused(false, keepOverlayBitmap = showOverlayPickerState.value)
                true
            } else {
                false
            }
        },
    )

    private fun hasOpenModalOverlay(): Boolean =
        tvFilePickerPurposeState.value != null ||
            showSkinPickerState.value ||
            showOverlayPickerState.value ||
            showRamFinderState.value ||
            showMultiplayerState.value ||
            showRaAccountState.value ||
            (::raBridge.isInitialized && raBridge.showSwitchToHardcoreDialogState.value)

    private fun dismissTopModalOverlay(): Boolean {
        return when {
            tvFilePickerPurposeState.value != null -> { tvFilePickerPurposeState.value = null; true }
            showSkinPickerState.value -> { showSkinPickerState.value = false; true }
            showOverlayPickerState.value -> { showOverlayPickerState.value = false; true }
            showRamFinderState.value -> { showRamFinderState.value = false; true }
            showMultiplayerState.value -> { showMultiplayerState.value = false; true }
            showRaAccountState.value -> { showRaAccountState.value = false; true }
            ::raBridge.isInitialized && raBridge.showSwitchToHardcoreDialogState.value -> {
                raBridge.showSwitchToHardcoreDialogState.value = false
                N64Prefs.setRaHardcore(false)
                true
            }
            else -> false
        }
    }

    private fun handleSystemBackPressed() {
        if (dismissTopModalOverlay()) return
        if (!::controller.isInitialized) return
        if (controller.showPauseMenuState.value) {
            inputBridge.rebuildFastInputCache()
            controller.setPaused(false, keepOverlayBitmap = showOverlayPickerState.value)
        } else {
            controller.setPaused(true)
        }
    }

    private fun applyTransferPakRomUri(uri: Uri) =
        EmulatorActivityPlatformHelper.applyTransferPakRomUri(this, controller, uri)

    private fun applyTransferPakSaveUri(uri: Uri) =
        EmulatorActivityPlatformHelper.applyTransferPakSaveUri(this, controller, uri)

    private fun applyDdDiskUri(uri: Uri) =
        EmulatorActivityPlatformHelper.applyDdDiskUri(this, controller, uri)

    private fun launchFilePicker(
        purpose: TvFilePickerPurpose,
        launcher: ActivityResultLauncher<Array<String>>,
    ) {
        if (StormTvMode.isTv(this)) {
            tvFilePickerPurposeState.value = purpose
        } else {
            StormFolderPickerLogic.safeLaunchSaf(launcher, arrayOf("*/*")) {
                tvFilePickerPurposeState.value = purpose
            }
        }
    }

    private val patchPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) saveManager.applySoftPatchFromUri(uri, keepOverlayBitmap = showOverlayPickerState.value)
    }

    private val tpakRomPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) applyTransferPakRomUri(uri)
    }

    private val tpakSavePickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) applyTransferPakSaveUri(uri)
    }

    private val ddDiskPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) applyDdDiskUri(uri)
    }

    private fun setRewindHeldState(pressed: Boolean) =
        EmulatorActivityPlatformHelper.setRewindHeldState(this, controller, raBridge, pressed)

    private fun toggleOrientationLock() =
        EmulatorActivityPlatformHelper.toggleOrientationLock(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) AppOrientationManager.applyToActivity(this)
        AppThemeManager.applyEdgeToEdgeTheme(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        AppThemeManager.applyImmersiveFullscreen(this)
        val rom = intent.getStringExtra(EXTRA_ROM_JSON)
            ?.let { runCatching { json.decodeFromString<RomEntry>(it) }.getOrNull() }
            ?: run {
                Toast.makeText(this, getString(R.string.toast_open_rom_fail), Toast.LENGTH_SHORT).show()
                finish()
                return
            }
        controller = EmulatorController(this, activityScope, EmulatorActivityPlatformHelper::resolveCompilerMode).apply {
            romEntry = rom
            activeSystem = rom.consoleSystem
            refreshRomOverrides(rom)
        }
        netplayBridge = EmulatorNetplayBridge()
        surfaceHost = EmulatorSurfaceHost(this, activityScope, controller)
        raBridge = EmulatorRaBridge(this, activityScope, controller)
        saveManager = EmulatorSaveStateManager(this, controller)
        inputBridge = EmulatorInputBridge(this, activityScope, controller, ::setRewindHeldState, ::toggleOrientationLock) {
            GamepadAxisBinding.isAxis(it)
        }
        controller.attachSubsystems(this, surfaceHost, inputBridge, saveManager, netplayBridge, raBridge)
        inputBridge.registerDeviceListener()
        inputBridge.rebuildFastInputCache()
        surfaceHost.initBackend()
        surfaceMountReadyState.value = surfaceHost.useVulkanState.value
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleSystemBackPressed()
                }
            },
        )
        setContent {
            ProvideStormTvMode {
                EmulatorScreenContent(rom)
            }
        }
        controller.bootNativeCore(rom)
    }

    @Composable
    private fun EmulatorScreenContent(rom: RomEntry) {
        val activeSystem = controller.activeSystem
        val initOverlayForTheme = N64Prefs.overlayStateFor(activeSystem).value
        val systemThemeOverride = remember(initOverlayForTheme.uiThemeKey) {
            initOverlayForTheme.uiThemeKey.takeIf { it.isNotBlank() }?.let { Theme.fromPreference(it) }
        }
        StormWatermelonTheme(themeOverride = systemThemeOverride) {
            val fm = LocalFocusManager.current
            SideEffect { activeFocusManager = fm }
            val isTv = LocalIsTvMode.current
            val romOv = controller.romOverridesState.value
            val skinKey = romOv.effectiveSkinKey(N64Prefs.skinStateFor(activeSystem).value)
            val skinDim = N64Prefs.skinDimmingStateFor(activeSystem).intValue
            val rawOverlayProfile = N64Prefs.overlayStateFor(activeSystem).value
            val overlayProfile = remember(rawOverlayProfile, romOv) { romOv.applyToOverlayProfile(rawOverlayProfile) }
            val coreCfg = N64Prefs.coreConfigState.value
            val effAspectMode = romOv.effectiveAspect(coreCfg.aspectMode)
            val baseSkinEnabled = coreCfg.consoleSkinEnabled
            LaunchedEffect(overlayProfile.retroArchShaderPath) {
                val playable = ShaderRepository.resolvePlayableSlangpPath(this@EmulatorActivity, overlayProfile.retroArchShaderPath)
                NativeCore.nativeSetRetroArchShader(playable)
                surfaceHost.requestVideoRender()
            }
            LaunchedEffect(overlayProfile.shaderOverlay, coreCfg.fsrSharpness, coreCfg.fsrQualityMode, coreCfg.frameGenerationEnabled) {
                surfaceHost.syncPostProcessConfig()
                surfaceHost.requestVideoRender()
            }
            LaunchedEffect(coreCfg.turboRateHz) { controller.turboRateHz = coreCfg.turboRateHz.coerceIn(5, 30) }
            BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                val density = LocalDensity.current
                val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(1)
                val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(1)
                val isLandscape = wPx > hPx
                val effectiveAutoSkinEnabled = romOv.effectiveSkinEnabled(baseSkinEnabled, coreCfg.autoSkinBezelOrientation, isLandscape)
                val effectiveBezelStyle = romOv.effectiveBezelStyle(overlayProfile.bezelStyle, coreCfg.autoSkinBezelOrientation, isLandscape)
                val skinId = remember(skinKey, activeSystem, effectiveAutoSkinEnabled) {
                    if (effectiveAutoSkinEnabled) N64SkinId.fromKey(skinKey, activeSystem) else N64SkinId.NONE
                }
                val effectiveOverlayProfile = remember(overlayProfile, effectiveBezelStyle) {
                    if (overlayProfile.bezelStyle == effectiveBezelStyle) overlayProfile else overlayProfile.copy(bezelStyle = effectiveBezelStyle)
                }
                val activeScreenCfg = if (isLandscape) effectiveOverlayProfile.landscapeScreen else effectiveOverlayProfile.portraitScreen
                LaunchedEffect(activeScreenCfg.rotationDeg) {
                    surfaceHost.activeRotationDeg = activeScreenCfg.rotationDeg
                    NativeCore.nativeGlesSetRotation(activeScreenCfg.rotationDeg)
                    surfaceHost.requestVideoRender()
                }

                val vpLayoutDir = LocalLayoutDirection.current
                val vpSafeInsets = WindowInsets.safeDrawing
                val safeL = vpSafeInsets.getLeft(density, vpLayoutDir).toFloat()
                val safeT = vpSafeInsets.getTop(density).toFloat()
                val safeR = vpSafeInsets.getRight(density, vpLayoutDir).toFloat()
                val safeB = vpSafeInsets.getBottom(density).toFloat()

                val activeBezelCutout by produceState<BezelCutoutSpec?>(null, effectiveBezelStyle, skinId) {
                    value = if (skinId == N64SkinId.NONE && SystemBezelStyle.fromKey(effectiveBezelStyle) != SystemBezelStyle.NONE) {
                        withContext(Dispatchers.IO) {
                            BezelRepository.getCutoutSpec(this@EmulatorActivity, effectiveBezelStyle)?.let {
                                BezelCutoutSpec(it.left, it.top, it.right, it.bottom, it.portraitLeft, it.portraitTop, it.portraitRight, it.portraitBottom)
                            }
                        }
                    } else null
                }

                val playfieldLayout = remember(
                    wPx, hPx, activeSystem, skinId, effAspectMode, coreCfg.widescreen169,
                    surfaceHost.videoWidthState.intValue, surfaceHost.videoHeightState.intValue,
                    activeScreenCfg, density.density, activeBezelCutout, safeL, safeT, safeR, safeB,
                ) {
                    PlayfieldLayoutSolver.solve(
                        containerW = wPx, containerH = hPx,
                        nativeW = surfaceHost.videoWidthState.intValue, nativeH = surfaceHost.videoHeightState.intValue,
                        skinId = skinId, aspectMode = effAspectMode, customScreen = activeScreenCfg,
                        safeLeftPx = safeL, safeTopPx = safeT, safeRightPx = safeR, safeBottomPx = safeB,
                        densityPx = density.density, bezelCutout = activeBezelCutout,
                        widescreen169 = coreCfg.widescreen169,
                    )
                }
                val screenRect = playfieldLayout.gameRect
                SideEffect {
                    surfaceHost.updateSafeInsets(safeL, safeT, safeR, safeB)
                    surfaceHost.updateViewportFromRect(screenRect, hPx)
                }

                LaunchedEffect(surfaceMountReadyState.value) {
                    if (!surfaceMountReadyState.value) {
                        delay(1200L)
                        surfaceMountReadyState.value = true
                    }
                }
                val activeSurface = if (surfaceHost.useVulkanState.value) surfaceHost.vkView else surfaceHost.glView
                if (activeSurface != null && surfaceMountReadyState.value) {
                    key(surfaceHost.useVulkanState.value) {
                        AndroidView(factory = { activeSurface }, modifier = Modifier.fillMaxSize())
                    }
                }

                val isFullscreenMode = activeScreenCfg.screenPreset == 1 || activeScreenCfg.screenPreset == 2 ||
                    (activeScreenCfg.useCustom && activeScreenCfg.widthFraction >= 0.96f && activeScreenCfg.heightFraction >= 0.88f)
                val effectiveSkinId = if (isFullscreenMode && activeScreenCfg.hideSkinInFullscreen) N64SkinId.NONE else skinId

                ConsoleSkinOverlayView(effectiveSkinId, screenRect, dimmingPercent = skinDim, modifier = Modifier.fillMaxSize())
                if (effectiveSkinId == N64SkinId.NONE && SystemBezelStyle.fromKey(effectiveBezelStyle) != SystemBezelStyle.NONE &&
                    (!isFullscreenMode || !activeScreenCfg.hideSkinInFullscreen)
                ) {
                    ConsoleBezelOverlayView(activeSystem, effectiveOverlayProfile, screenRect, Modifier.fillMaxSize())
                }

                val platformCbs = remember(activeSystem) {
                    EmulatorActivityPlatformHelper.buildPlatformCallbacks(this@EmulatorActivity, activeSystem, controller, inputBridge)
                }
                val hideGameplayForGamepad = coreCfg.hideTouchOnGamepad && (inputBridge.isGamepadConnectedState.value || isTv)
                val showOverlayRoot = coreCfg.showTouchControls && (!hideGameplayForGamepad || coreCfg.keepHotkeysOnGamepad)
                LaunchedEffect(hideGameplayForGamepad, showOverlayRoot) {
                    if (hideGameplayForGamepad || !showOverlayRoot) {
                        inputBridge.clearTouchInput()
                    }
                }

                AnimatedVisibility(visible = showOverlayRoot, enter = fadeIn(tween(200)), exit = fadeOut(tween(200)), modifier = Modifier.fillMaxSize()) {
                    VirtualGamepadOverlay(
                        system = activeSystem,
                        profile = overlayProfile,
                        fastForwardActive = controller.fastForwardState.value,
                        fastForwardMultiplier = coreCfg.fastForwardMultiplier,
                        rewindActive = controller.rewindHeldState.value,
                        rewindSpeedMultiplier = coreCfg.rewindSpeedMultiplier,
                        onKeyMaskChanged = { mask -> inputBridge.setTouchKeyMask(mask) },
                        onAnalogStickChanged = { ax, ay -> inputBridge.onVirtualAnalogChanged(ax, ay) },
                        onQuickSave = { saveManager.saveStateSlot(N64Prefs.getActiveQuickSlot()) },
                        onQuickLoad = { saveManager.loadStateSlot(N64Prefs.getActiveQuickSlot()) },
                        onToggleFastForward = {
                            val next = !controller.fastForward.get()
                            val mult = controller.applyFastForwardState(next)
                            val label = formatFastForwardLabel(mult, getString(R.string.ff_speed_unlimited))
                            controller.showToast(if (next) getString(R.string.toast_ff_on_label_fmt, label) else getString(R.string.toast_ff_off))
                        },
                        onSelectFastForwardSpeed = { selectedMult ->
                            N64Prefs.updateCoreConfig { it.copy(fastForwardMultiplier = selectedMult) }
                            val applied = controller.applyFastForwardState(true)
                            val label = formatFastForwardLabel(applied, getString(R.string.ff_speed_unlimited))
                            controller.showToast(getString(R.string.toast_ff_on_label_fmt, label))
                        },
                        onRewindTap = { setRewindHeldState(!controller.rewindHeld.get()) },
                        onSelectRewindSpeed = { selectedMult ->
                            N64Prefs.updateCoreConfig { it.copy(rewindSpeedMultiplier = selectedMult) }
                            val label = formatRewindSpeedLabel(selectedMult)
                            controller.showToast(getString(R.string.toast_rewind_speed_fmt, label))
                        },
                        onSetFastForwardActive = { enabled, fromHold ->
                            EmulatorActivityPlatformHelper.setFastForwardActive(this@EmulatorActivity, controller, enabled, fromHold)
                        },
                        onSetRewindActive = { enabled, _ -> setRewindHeldState(enabled) },
                        onOpenMenu = { controller.togglePauseMenu() },
                        onTakeScreenshot = { saveManager.captureScreenshot() },
                        onTurboMaskChanged = { inputBridge.setTouchTurboMask(it) },
                        hideGameplayControls = hideGameplayForGamepad,
                        playfieldLayout = playfieldLayout,
                        ddMouseActive = coreCfg.ddMouseEnabled && activeSystem == ConsoleSystem.N64DD,
                        onDdFlipSide = platformCbs.onDdFlipSide,
                        onDdEjectInsert = platformCbs.onDdEjectInsert,
                        onToggleDdMouseMode = platformCbs.onToggleDdMouseMode,
                        onIqueHome = platformCbs.onIqueHome,
                        onAleckCoin = platformCbs.onAleckCoin,
                        onAleckTest = platformCbs.onAleckTest,
                        onAleckService = platformCbs.onAleckService,
                        onAleckStart2p = platformCbs.onAleckStart2p,
                        onPulseCoreKey = { keyBit -> inputBridge.pulseCoreKey(0, keyBit) },
                        onShowToast = { controller.showToast(it) },
                    )
                }

                EmulatorToastsAndBanners(
                    coreCfg = coreCfg,
                    showFloatingFps = coreCfg.showFpsCounter,
                    gameRect = screenRect,
                    fpsState = controller.fpsValueState,
                    raBridge = raBridge,
                    statusToast = controller.statusToastState.value,
                )
                EmulatorPauseAndDialogs(rom, platformCbs)
            }
        }
    }

    @Composable
    private fun EmulatorPauseAndDialogs(rom: RomEntry, platformCbs: PlatformOverlayCallbacks) {
        val activeSystem = controller.activeSystem

                    // Wave 2: Floating In-Game SGW Walkthrough Overlay (never pauses gameplay)
                    StormWalkthroughHudHost(
                        gameTitle = rom.displayTitle,
                        platformName = "Nintendo 64",
                        sgwPlatformId = 181,
                        isRaHardcore = raBridge.raHardcoreActiveState.value,
                        onApplyCheat = { chTitle, chCode ->
                            if (raBridge.raHardcoreActive.get()) false
                            else {
                                val rKey = com.stormn64.emulator.data.RomRepository.getRomStorageKey(rom)
                                val list = com.stormn64.emulator.data.N64Prefs.getCheatsForRom(rKey).toMutableList()
                                val existingIdx = list.indexOfFirst { it.code.trim().equals(chCode.trim(), ignoreCase = true) }
                                if (existingIdx >= 0) {
                                    list[existingIdx] = list[existingIdx].copy(enabled = true)
                                } else {
                                    list.add(com.stormn64.emulator.model.CheatItem(id = "wt_${System.currentTimeMillis()}", name = chTitle, code = chCode.trim(), enabled = true))
                                }
                                com.stormn64.emulator.data.N64Prefs.saveCheatsForRom(rKey, list)
                                controller.applyCheats(list)
                                true
                            }
                        },
                    )
        if (controller.showPauseMenuState.value) {
            val coverPath = remember(rom) {
                BoxArtRepository.getCachedBoxArtPath(this@EmulatorActivity, rom, allowLibretro = true, allowRa = true)
            }
            LaunchedEffect(StormNetplayUiSync.statusVersion.intValue) { netplayBridge.refreshLinkStatus(controller.nativeHandle) }
            PauseMenuOverlay(
                rom = rom,
                system = activeSystem,
                boxArtPath = coverPath,
                sessionStartMs = controller.sessionStartMs,
                activeCoreName = controller.activeCoreLabelState.value.ifBlank { NativeCore.CORE_BRAND_NAME },
                activeBackendLabel = surfaceHost.activeBackendLabelState.value,
                fastForwardActive = controller.fastForwardState.value,
                rewindAvailableFrames = saveManager.rewindFramesState.intValue,
                raSession = raBridge.raSessionState.value,
                raHardcoreActive = raBridge.raHardcoreActiveState.value,
                raRichPresence = raBridge.raRichPresenceState.value,
                raPrimedIds = raBridge.raPrimedMapState.value.keys,
                raMeasuredMap = raBridge.raMeasuredMapState.value,
                linkStatus = netplayBridge.linkStatusState.value,
                nativeHandle = controller.activeHandle(),
                onResume = { controller.setPaused(false, keepOverlayBitmap = showOverlayPickerState.value) },
                onQuickSave = { saveManager.saveStateSlot(it) },
                onQuickLoad = { saveManager.loadStateSlot(it) },
                onSaveSlot = { saveManager.saveStateSlot(it) },
                onLoadSlot = { saveManager.loadStateSlot(it) },
                onDeleteSlot = { saveManager.deleteStateSlot(it) },
                onRewindStep = { controller.performRewindStep() },
                onToggleFastForward = { controller.applyFastForwardState(!controller.fastForward.get()) },
                onToggleHardcoreMode = { raBridge.requestRaModeSwitch(it) },
                onHardcoreBlocked = { controller.showToast(it) },
                onOpenSkinPicker = { showSkinPickerState.value = true },
                onOpenOverlayPicker = { showOverlayPickerState.value = true },
                onOpenLayoutEditor = {
                    startActivity(Intent(this@EmulatorActivity, LayoutEditorActivity::class.java).putExtra("system", activeSystem.name))
                },
                onOpenRamFinder = {
                    if (raBridge.raHardcoreActive.get()) controller.showToast(getString(R.string.ra_hardcore_blocked_ram_finder))
                    else showRamFinderState.value = true
                },
                onOpenMultiplayer = { showMultiplayerState.value = true },
                onOpenRaAccount = { showRaAccountState.value = true },
                onDdFlipSide = platformCbs.onDdFlipSide,
                onDdEjectInsert = platformCbs.onDdEjectInsert,
                onPickDdDisk = if (activeSystem == ConsoleSystem.N64DD) {
                    { launchFilePicker(TvFilePickerPurpose.DD_DISK, ddDiskPickerLauncher) }
                } else null,
                onPickTransferPakRom = { launchFilePicker(TvFilePickerPurpose.TPAK_ROM, tpakRomPickerLauncher) },
                onPickTransferPakSave = { launchFilePicker(TvFilePickerPurpose.TPAK_SAVE, tpakSavePickerLauncher) },
                onInsertCoin = platformCbs.onAleckCoin,
                onAleckTest = platformCbs.onAleckTest,
                onAleckService = platformCbs.onAleckService,
                onIqueHome = platformCbs.onIqueHome,
                onConfigApplied = { controller.applyCoreConfig() },
                onCheatsUpdated = { controller.applyCheats(it) },
                onApplySoftPatch = {
                    if (raBridge.raHardcoreActive.get()) controller.showToast(getString(R.string.ra_hardcore_blocked_patch))
                    else launchFilePicker(TvFilePickerPurpose.PATCH, patchPickerLauncher)
                },
                onTakeScreenshot = { saveManager.captureScreenshot() },
                onOpenSettings = { startActivity(Intent(this@EmulatorActivity, SettingsActivity::class.java).putExtra("in_game", true)) },
                onReset = { controller.resetRomLocked(); controller.setPaused(false) },
                onExit = {
                    saveManager.performAutoSaveIfConfigured(force = true)
                    saveManager.flushSram()
                    finish()
                },
                liveFrameBitmap = saveManager.livePauseFrameState.value,
            )
        }
        EmulatorAuxDialogs(
            rom = rom,
            activeSystem = activeSystem,
            controller = controller,
            surfaceHost = surfaceHost,
            saveManager = saveManager,
            netplayBridge = netplayBridge,
            raBridge = raBridge,
            showMultiplayerState = showMultiplayerState,
            showSkinPickerState = showSkinPickerState,
            showOverlayPickerState = showOverlayPickerState,
            showRamFinderState = showRamFinderState,
            showRaAccountState = showRaAccountState,
            tvFilePickerPurposeState = tvFilePickerPurposeState,
            safLaunchers = mapOf(
                TvFilePickerPurpose.PATCH to patchPickerLauncher,
                TvFilePickerPurpose.TPAK_ROM to tpakRomPickerLauncher,
                TvFilePickerPurpose.TPAK_SAVE to tpakSavePickerLauncher,
                TvFilePickerPurpose.DD_DISK to ddDiskPickerLauncher,
            ),
            onTvFileSelected = { purpose, uri ->
                when (purpose) {
                    TvFilePickerPurpose.PATCH -> saveManager.applySoftPatchFromUri(uri, keepOverlayBitmap = showOverlayPickerState.value)
                    TvFilePickerPurpose.TPAK_ROM -> applyTransferPakRomUri(uri)
                    TvFilePickerPurpose.TPAK_SAVE -> applyTransferPakSaveUri(uri)
                    TvFilePickerPurpose.DD_DISK -> applyDdDiskUri(uri)
                }
            },
        )
        BackHandler(enabled = hasOpenModalOverlay()) {
            dismissTopModalOverlay()
        }
    }

    override fun onResume() {
        super.onResume()
        supportActionBar?.hide()
        if (AppOrientationManager.isLocked()) AppOrientationManager.applyToActivity(this)
        AppThemeManager.applyImmersiveFullscreen(this)
        if (::inputBridge.isInitialized) {
            inputBridge.refreshConnectedGamepadState()
            inputBridge.rebuildFastInputCache()
        }
        if (::controller.isInitialized) controller.onResume()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
            surfaceMountReadyState.value = true
        }
    }

    override fun onPause() { super.onPause(); if (::controller.isInitialized) controller.onPause() }
    override fun onStop() { super.onStop(); if (::controller.isInitialized) controller.onStop() }
    override fun onDestroy() {
        val h = if (::controller.isInitialized) controller.activeHandle() else 0L
        if (::netplayBridge.isInitialized) netplayBridge.dispose(h)
        if (::controller.isInitialized) controller.onDestroy()
        activityScope.cancel()
        super.onDestroy()
    }

    override fun onSensorChanged(event: SensorEvent?) { if (::controller.isInitialized) controller.onSensorChanged(event) }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    private fun isGameplayInputActive(): Boolean =
        ::controller.isInitialized && !controller.showPauseMenuState.value && !hasOpenModalOverlay()

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView) && event.keyCode != KeyEvent.KEYCODE_BUTTON_B) {
            return super.dispatchKeyEvent(event)
        }
        if (isGameplayInputActive() && ::inputBridge.isInitialized && event.keyCode != KeyEvent.KEYCODE_BACK) {
            val handled = when (event.action) {
                KeyEvent.ACTION_DOWN -> inputBridge.onKeyDown(event.keyCode, event)
                KeyEvent.ACTION_UP -> inputBridge.onKeyUp(event.keyCode, event)
                else -> null
            }
            if (handled == true) return true
        }
        return tvInputDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView)) {
            return super.dispatchGenericMotionEvent(event)
        }
        val activeGameplay = isGameplayInputActive()
        val isMouse = (event.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE ||
            (event.source and InputDevice.SOURCE_TOUCHPAD) == InputDevice.SOURCE_TOUCHPAD
        if (isMouse && activeGameplay) {
            val secMask = MotionEvent.BUTTON_SECONDARY or MotionEvent.BUTTON_BACK
            val secNow = (event.buttonState and secMask) != 0
            val pressed = (event.actionMasked == MotionEvent.ACTION_BUTTON_PRESS &&
                (event.actionButton == MotionEvent.BUTTON_SECONDARY || event.actionButton == MotionEvent.BUTTON_BACK)) ||
                (event.actionMasked == MotionEvent.ACTION_DOWN && secNow && !prevGameplayRightMouseDown)
            prevGameplayRightMouseDown = secNow
            if (pressed) {
                controller.togglePauseMenu()
                return true
            }
        }
        if (activeGameplay) {
            val isPadMotion = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
                (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
            if (isPadMotion && ::inputBridge.isInitialized && inputBridge.onGenericMotionEvent(event)) {
                return true
            }
        }
        return tvInputDispatcher.dispatchGenericMotionEvent(event) { super.dispatchGenericMotionEvent(it) }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean =
        (if (::inputBridge.isInitialized) inputBridge.onKeyDown(keyCode, event) else null) ?: super.onKeyDown(keyCode, event)
    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean =
        (if (::inputBridge.isInitialized) inputBridge.onKeyUp(keyCode, event) else null) ?: super.onKeyUp(keyCode, event)
    override fun onGenericMotionEvent(event: MotionEvent?): Boolean =
        (::inputBridge.isInitialized && inputBridge.onGenericMotionEvent(event)) || super.onGenericMotionEvent(event)
}
