package com.stormn64.emulator.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import com.stormn64.emulator.BuildConfig
import com.stormn64.emulator.R
import com.stormn64.emulator.data.BoxArtRepository
import com.stormn64.emulator.data.GbcaPrefs
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.data.RetroArchShaderPreset
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.AppOrientation
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.GamepadAxisBinding
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.ui.common.ShaderGalleryCategory
import com.stormn64.emulator.ui.common.StormBottomBackBar
import com.stormn64.emulator.ui.common.StormChoiceOption
import com.stormn64.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormDsPreferenceCard
import com.stormn64.emulator.ui.common.StormDsPreferenceCategory
import com.stormn64.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormn64.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormn64.emulator.ui.common.StormSettingsChoiceDialog
import com.stormn64.emulator.ui.common.StormShaderGalleryDialog
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.emulator.MultiplayerPanelContent
import com.stormn64.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormn64.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormn64.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormn64.emulator.ui.emulator.skin.BezelPickerDialog
import com.stormn64.emulator.ui.emulator.skin.BezelRepository
import com.stormn64.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormn64.emulator.ui.emulator.skin.GbcaSkinId
import com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormn64.emulator.ui.ra.RetroAchievementsSettingsContent
import com.stormn64.emulator.ui.theme.ACCENT_PRESETS
import com.stormn64.emulator.ui.theme.AppOrientationManager
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.StormWatermelonTheme
import com.stormn64.emulator.ui.theme.Theme
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.findComponentActivity
import com.stormn64.emulator.ui.theme.watermelon
import com.stormn64.emulator.update.DualMirrorUpdateBundle
import com.stormn64.emulator.update.StormUpdateDialog
import com.stormn64.emulator.update.StormUpdateInfoDialog
import com.stormn64.emulator.update.StormUpdateInfoMode
import com.stormn64.emulator.update.StormUpdateMirrorClient
import com.stormn64.emulator.update.StormUpdateProgressDialog
import com.stormn64.emulator.update.StormUpdateSession
import com.stormn64.emulator.update.UpdateCheckResult
import com.stormn64.emulator.update.UpdateDownloadState
import com.stormn64.emulator.vulkandriver.GraphicsTelemetry
import com.stormn64.emulator.vulkandriver.VulkanDriverManager
import com.stormn64.emulator.vulkandriver.VulkanDriverManagerSheet
import com.stormn64.emulator.vulkandriver.VulkanDriverRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore
import kotlin.math.roundToInt

private enum class SettingsPage {
    HOME,
    SYSTEM,
    VIDEO,
    AUDIO,
    CONTROLS,
    GAMEPAD,
    SAVE_FILES,
    MULTIPLAYER,
    RETROACHIEVEMENTS,
    LIBRARY,
    GENERAL,
    ABOUT,
}

private data class SettingsSearchEntry(
    val title: String,
    val summary: String,
    val categoryTitle: String,
    val page: SettingsPage,
    val icon: ImageVector,
)

class SettingsActivity : AppCompatActivity() {
    private val awaitingActionState = mutableStateOf<PhysicalAction?>(null)
    private var pendingBiosTarget: String? = null
    private var pendingShaderSystem: ConsoleSystem = ConsoleSystem.N64
    private var pendingBezelSystem: ConsoleSystem = ConsoleSystem.N64
    private val shaderRefreshTick = mutableIntStateOf(0)

    private val biosPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = pendingBiosTarget ?: return@registerForActivityResult
        pendingBiosTarget = null
        if (uri != null) {
            lifecycleScope.launch {
                val f = RomRepository.materializeUriToCache(this@SettingsActivity, uri, "bios")
                if (f != null) {
                    GbcaPrefs.updateCoreConfig { cfg ->
                        when (target) {
                            "dd64" -> cfg.copy(bios64ddIplPath = f.absolutePath)
                            "aleck64" -> cfg.copy(biosAleck64Path = f.absolutePath)
                            else -> cfg
                        }
                    }
                    Toast.makeText(this@SettingsActivity, "BIOS: ${f.name}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val shaderImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                val docName = runCatching { DocumentFile.fromSingleUri(this@SettingsActivity, uri)?.name }.getOrNull()
                val imported = ShaderRepository.importCustomShader(this@SettingsActivity, uri, docName)
                if (imported != null) {
                    GbcaPrefs.updateOverlayProfile(pendingShaderSystem) { it.copy(retroArchShaderPath = imported.path) }
                    val playable = ShaderRepository.resolvePlayableSlangpPath(this@SettingsActivity, imported.path)
                    runCatching { NativeCore.nativeSetRetroArchShader(playable) }
                    shaderRefreshTick.intValue++
                    Toast.makeText(this@SettingsActivity, "${pendingShaderSystem.label}: ${imported.name}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val bezelImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val targetSys = pendingBezelSystem
            lifecycleScope.launch {
                val savedPath = BezelRepository.importCustomBezel(this@SettingsActivity, uri, targetSys)
                if (savedPath != null) {
                    GbcaPrefs.updateOverlayProfile(targetSys) {
                        it.copy(bezelStyle = SystemBezelStyle.CUSTOM.key, customBezelPath = savedPath)
                    }
                    Toast.makeText(this@SettingsActivity, "${targetSys.label}: ${getString(R.string.bezel_style_custom)}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private val backupExportPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.openOutputStream(uri)?.use { it.write(GbcaPrefs.exportAllPrefsJson().toByteArray()) }
                Toast.makeText(this, getString(R.string.export_backup), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val romFolderPicker = registerForActivityResult(
        com.stormn64.emulator.utils.DirectoryPickerContract()
    ) { uri ->
        if (uri != null) {
            com.stormn64.emulator.utils.DirectoryPickerContract.takePersistableUriPermissionSafe(
                contentResolver,
                uri,
            )
            GbcaPrefs.addRomFolder(uri.toString())
            lifecycleScope.launch {
                RomRepository.scanFolders(this@SettingsActivity)
            }
            Toast.makeText(this, getString(R.string.add_rom_folder), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)
        AppThemeManager.applyImmersiveFullscreen(this)
        val launchedInGame = intent.getBooleanExtra("in_game", false) || intent.getBooleanExtra("extra_in_game", false)

        setContent {
            StormWatermelonTheme {
                SettingsScreen(
                    awaitingAction = awaitingActionState.value,
                    shaderTick = shaderRefreshTick.intValue,
                    launchedInGame = launchedInGame,
                    onReturnToGame = {
                        setResult(RESULT_OK, Intent().putExtra("return_direct_to_game", true))
                        finish()
                    },
                    onCloseActivity = { finish() },
                    onPickBios = { target ->
                        pendingBiosTarget = target
                        biosPicker.launch(arrayOf("*/*"))
                    },
                    onImportShader = { sys ->
                        pendingShaderSystem = sys
                        shaderImportPicker.launch(arrayOf("*/*"))
                    },
                    onImportBezel = { sys ->
                        pendingBezelSystem = sys
                        bezelImportPicker.launch(arrayOf("image/*"))
                    },
                    onOpenLayoutEditor = { sys ->
                        val intent = Intent(this@SettingsActivity, LayoutEditorActivity::class.java).apply {
                            putExtra("system", sys.name)
                        }
                        startActivity(intent)
                    },
                    onStartBindKey = { action -> awaitingActionState.value = action },
                    onCancelBindKey = { awaitingActionState.value = null },
                    onExportBackup = { backupExportPicker.launch("storm_gbca_backup.json") },
                    onAddRomFolder = { initialUri ->
                        val resolvedInitial = initialUri ?: DocumentsContract.buildDocumentUri(
                            "com.android.externalstorage.documents",
                            "primary:GAMES",
                        )
                        romFolderPicker.launch(resolvedInitial)
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        supportActionBar?.hide()
        AppThemeManager.applyImmersiveFullscreen(this)
        StormUpdateSession.retryPendingInstallIfPermitted(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val action = awaitingActionState.value
        if (action != null) {
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                awaitingActionState.value = null
                return true
            }
            GbcaPrefs.setKeyCodeForAction(action, keyCode)
            awaitingActionState.value = null
            val cleanKey = KeyEvent.keyCodeToString(keyCode).replace("KEYCODE_", "").replace("BUTTON_", "").replace("_", " ")
            Toast.makeText(this, "${getString(actionLabelRes(action))}: $cleanKey", Toast.LENGTH_SHORT).show()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val action = awaitingActionState.value
        if (action != null &&
            ((ev.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (ev.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK)
        ) {
            val triggerAxes = intArrayOf(
                MotionEvent.AXIS_LTRIGGER,
                MotionEvent.AXIS_RTRIGGER,
                MotionEvent.AXIS_BRAKE,
                MotionEvent.AXIS_GAS,
            )
            val candidateAxes = intArrayOf(
                MotionEvent.AXIS_Z,
                MotionEvent.AXIS_RZ,
                MotionEvent.AXIS_RX,
                MotionEvent.AXIS_RY,
                MotionEvent.AXIS_X,
                MotionEvent.AXIS_Y,
                MotionEvent.AXIS_HAT_X,
                MotionEvent.AXIS_HAT_Y,
                MotionEvent.AXIS_LTRIGGER,
                MotionEvent.AXIS_RTRIGGER,
                MotionEvent.AXIS_BRAKE,
                MotionEvent.AXIS_GAS,
            )
            for (axis in candidateAxes) {
                val value = ev.getAxisValue(axis)
                val isTrigger = axis in triggerAxes
                val triggered = if (isTrigger) value >= 0.55f else kotlin.math.abs(value) >= 0.55f
                if (triggered) {
                    val encoded = GamepadAxisBinding.encode(axis, isTrigger || value >= 0f)
                    GbcaPrefs.setKeyCodeForAction(action, encoded)
                    awaitingActionState.value = null
                    Toast.makeText(
                        this,
                        "${getString(actionLabelRes(action))}: ${GamepadAxisBinding.formatAxisChip(encoded)}",
                        Toast.LENGTH_SHORT,
                    ).show()
                    return true
                }
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }
}

private enum class SettingsChoiceKind {
    STORM_COMPILER_MODE,
    OPTIMIZATION_PROFILE,
    SHADER_SYSTEM,
    SHADER_PRESET,
    CONTROLS_SYSTEM,
    COLOR_CORRECTION,
    NES_PALETTE,
    NES_REGION,
    FRAME_SKIP,
    RUN_AHEAD,
    RESOLUTION_SCALE,
    ASPECT_MODE,
    AUDIO_HIGHPASS,
    RENDERER,
    FSR_QUALITY,
    DEPTH3D_MODE,
    DEPTH3D_STRENGTH,
    VIDEO_FILTER,
    UPSCALER,
    AUDIO_LATENCY,
    AUDIO_INTERP,
    RIGHT_STICK_MAPPING,
    PERIODIC_SAVE,
    CARD_STYLE,
    DISPLAY_NAME,
    THEME,
    ACCENT,
    LANGUAGE,
    ORIENTATION,
    FPS_POSITION,
    UPDATE_CHANNEL,
    UPDATE_SOURCE,
}

@Composable
private fun SettingsScreen(
    awaitingAction: PhysicalAction?,
    shaderTick: Int,
    launchedInGame: Boolean = false,
    onReturnToGame: () -> Unit = {},
    onCloseActivity: () -> Unit,
    onPickBios: (String) -> Unit,
    onImportShader: (ConsoleSystem) -> Unit,
    onImportBezel: (ConsoleSystem) -> Unit,
    onOpenLayoutEditor: (ConsoleSystem) -> Unit,
    onStartBindKey: (PhysicalAction) -> Unit,
    onCancelBindKey: () -> Unit,
    onExportBackup: () -> Unit,
    onAddRomFolder: (Uri?) -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isTabletTwoCol = configuration.screenWidthDp >= 600
    val scope = rememberCoroutineScope()
    val cfg = GbcaPrefs.coreConfigState.value
    val displayRefreshHz = remember { readDisplayRefreshHz(context) }

    var currentPageName by rememberSaveable { mutableStateOf(SettingsPage.HOME.name) }
    val currentPage = remember(currentPageName) {
        runCatching { SettingsPage.valueOf(currentPageName) }.getOrDefault(SettingsPage.HOME)
    }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var skinDialogSystem by remember { mutableStateOf<ConsoleSystem?>(null) }
    var bezelDialogSystem by remember { mutableStateOf<ConsoleSystem?>(null) }
    var overlayDialogSystem by remember { mutableStateOf<ConsoleSystem?>(null) }
    var shaderTabSystem by remember { mutableStateOf(ConsoleSystem.N64) }
    var controlsTabSystemName by rememberSaveable { mutableStateOf(ConsoleSystem.N64.name) }
    val controlsTabSystem = remember(controlsTabSystemName) {
        ConsoleSystem.entries.firstOrNull { it.name == controlsTabSystemName } ?: ConsoleSystem.N64
    }
    var showVulkanDriverSheet by remember { mutableStateOf(false) }
    var activeChoiceDialog by remember { mutableStateOf<SettingsChoiceKind?>(null) }
    var showResetAllConfirm by remember { mutableStateOf(false) }
    var foundUpdate by remember { mutableStateOf<DualMirrorUpdateBundle?>(null) }
    var activeProgressVersion by remember { mutableStateOf<String?>(null) }
    var updateInfoDialog by remember { mutableStateOf<Pair<StormUpdateInfoMode, String?>?>(null) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    val sessionDownloadState by StormUpdateSession.state.collectAsState()
    val sessionBackgrounded by StormUpdateSession.isBackgrounded.collectAsState()
    val cleanAppVer = remember { BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V") }
    val runManualUpdateCheck: () -> Unit = {
        updateStatus = context.getString(R.string.update_checking)
        scope.launch {
            when (
                val res = StormUpdateMirrorClient.checkLatestUpdateDetailed(
                    preferredSource = GbcaPrefs.coreConfigState.value.updateSourcePref,
                    updateChannel = GbcaPrefs.coreConfigState.value.updateChannel,
                )
            ) {
                is UpdateCheckResult.Available -> {
                    foundUpdate = res.bundle
                    val cleanRelVer = res.bundle.primary.version.trim().removePrefix("v").removePrefix("V")
                    updateStatus = context.getString(R.string.update_available_fmt, cleanRelVer)
                }
                is UpdateCheckResult.UpToDate -> {
                    updateStatus = context.getString(R.string.update_latest, cleanAppVer)
                    updateInfoDialog = StormUpdateInfoMode.UP_TO_DATE to null
                }
                is UpdateCheckResult.Error -> {
                    updateStatus = context.getString(R.string.update_error_title)
                    updateInfoDialog = StormUpdateInfoMode.ERROR to res.message
                }
            }
        }
    }

    var gfxTelemetry by remember {
        mutableStateOf(
            GraphicsTelemetry(
                vulkanSupported = false,
                gpuName = "",
                vulkanDeviceApi = "",
                vulkanInstanceApi = "",
                glesVersion = "3.0",
            )
        )
    }
    var librashaderReady by remember { mutableStateOf(false) }
    var shaderPresets by remember { mutableStateOf<List<RetroArchShaderPreset>>(emptyList()) }

    LaunchedEffect(Unit) {
        val (tel, libra) = withContext(Dispatchers.IO) {
            VulkanDriverRepository.readGraphicsTelemetry(context) to
                runCatching { NativeCore.nativeIsLibrashaderAvailable() }.getOrDefault(false)
        }
        gfxTelemetry = tel
        librashaderReady = libra
    }

    LaunchedEffect(shaderTick) {
        shaderPresets = withContext(Dispatchers.IO) {
            ShaderRepository.listPresets(context)
        }
    }

    val vkSupported = gfxTelemetry.vulkanSupported
    val vkGpuName = gfxTelemetry.gpuName

    val handleBack: () -> Unit = {
        if (awaitingAction != null) {
            onCancelBindKey()
        } else if (searchOpen) {
            searchOpen = false
            searchQuery = ""
        } else if (currentPage == SettingsPage.GAMEPAD) {
            currentPageName = SettingsPage.CONTROLS.name
        } else if (currentPage == SettingsPage.HOME) {
            onCloseActivity()
        } else {
            currentPageName = SettingsPage.HOME.name
        }
    }

    BackHandler(onBack = handleBack)

    val pageTitle = when (currentPage) {
        SettingsPage.HOME -> stringResource(R.string.settings)
        SettingsPage.SYSTEM -> stringResource(R.string.set_system_title)
        SettingsPage.VIDEO -> stringResource(R.string.set_video_title)
        SettingsPage.AUDIO -> stringResource(R.string.set_audio_title)
        SettingsPage.CONTROLS -> stringResource(R.string.set_controls_title)
        SettingsPage.GAMEPAD -> stringResource(R.string.ctrl_gamepad)
        SettingsPage.SAVE_FILES -> stringResource(R.string.set_save_files)
        SettingsPage.MULTIPLAYER -> stringResource(R.string.set_multiplayer_title)
        SettingsPage.RETROACHIEVEMENTS -> stringResource(R.string.set_ra_title)
        SettingsPage.LIBRARY -> stringResource(R.string.set_library_title)
        SettingsPage.GENERAL -> stringResource(R.string.set_general_title)
        SettingsPage.ABOUT -> stringResource(R.string.set_about_title)
    }
    val pageSubtitle = when (currentPage) {
        SettingsPage.HOME -> stringResource(R.string.settings_sub_home)
        SettingsPage.SYSTEM -> stringResource(R.string.settings_sub_system)
        SettingsPage.VIDEO -> stringResource(R.string.settings_sub_video)
        SettingsPage.AUDIO -> stringResource(R.string.settings_sub_audio)
        SettingsPage.CONTROLS -> stringResource(R.string.settings_sub_controls)
        SettingsPage.GAMEPAD -> stringResource(R.string.settings_sub_gamepad)
        SettingsPage.SAVE_FILES -> stringResource(R.string.settings_sub_save_files)
        SettingsPage.MULTIPLAYER -> stringResource(R.string.settings_sub_multiplayer)
        SettingsPage.RETROACHIEVEMENTS -> stringResource(R.string.settings_sub_ra)
        SettingsPage.LIBRARY -> stringResource(R.string.settings_sub_library)
        SettingsPage.GENERAL -> stringResource(R.string.settings_sub_general)
        SettingsPage.ABOUT -> stringResource(R.string.settings_sub_about)
    }
    val pageIcon = when (currentPage) {
        SettingsPage.HOME -> Icons.Filled.Settings
        SettingsPage.SYSTEM -> Icons.Filled.Memory
        SettingsPage.VIDEO -> Icons.Filled.Videocam
        SettingsPage.AUDIO -> Icons.Filled.GraphicEq
        SettingsPage.CONTROLS, SettingsPage.GAMEPAD -> Icons.Filled.Gamepad
        SettingsPage.SAVE_FILES -> Icons.Filled.Description
        SettingsPage.MULTIPLAYER -> Icons.Filled.Cable
        SettingsPage.RETROACHIEVEMENTS -> Icons.Filled.EmojiEvents
        SettingsPage.LIBRARY -> Icons.Filled.Folder
        SettingsPage.GENERAL -> Icons.Filled.Settings
        SettingsPage.ABOUT -> Icons.Filled.Info
    }

    // Dynamic live summaries for Home cards
    val compilerModeLabel = stringResource(
        when (if (cfg.enableStormCompiler) cfg.stormCompilerMode.coerceIn(0, 5) else NativeCore.COMPILER_ACCURACY) {
            NativeCore.COMPILER_LOW_LATENCY -> R.string.storm_compiler_mode_low_latency
            NativeCore.COMPILER_BALANCED -> R.string.storm_compiler_mode_balanced
            NativeCore.COMPILER_PERFORMANCE -> R.string.storm_compiler_mode_performance
            NativeCore.COMPILER_MAXIMUM -> R.string.storm_compiler_mode_maximum
            NativeCore.COMPILER_ACCURACY -> R.string.storm_compiler_mode_accuracy
            else -> R.string.storm_compiler_mode_auto
        },
    )
    val systemLiveSub = "STORM CORE \u2022 ${if (cfg.enableStormCompiler) compilerModeLabel else "${cfg.cpuOverclockPct}%"}"
    val rendererShort = if (cfg.graphicsBackend == 1 && vkSupported) "Vulkan" else "OpenGL"
    val resDimsMap = mapOf(1 to "256x240", 2 to "512x480", 3 to "768x720", 4 to "1024x960")
    val activeResDim = resDimsMap[cfg.resolutionScale.coerceIn(1, 4)] ?: "256x240"
    val videoLiveSub = "$rendererShort \u2022 ${stringResource(R.string.vid_scale_native_res_fmt, cfg.resolutionScale, activeResDim)}"
    val audioInterpShort = stringResource(
        when (cfg.audioInterpMode) {
            NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest
            NativeCore.INTERP_HERMITE -> R.string.aud_interp_hermite
            else -> R.string.aud_interp_linear
        },
    )
    val audioStateLabel = if (cfg.audioMuted) stringResource(R.string.off_label) else stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs)
    val audioLiveSub = "$audioStateLabel \u2022 $audioInterpShort"
    val controlsLiveSub = "${stringResource(R.string.ctrl_gamepad)} \u2022 ${stringResource(R.string.skin_title)}"
    val periodicSub = if (cfg.periodicAutoSaveMin <= 0) {
        stringResource(R.string.off_label)
    } else {
        stringResource(R.string.save_periodic_min_fmt, cfg.periodicAutoSaveMin)
    }
    val saveFilesLiveSub = "${if (cfg.autoSaveOnExit) stringResource(R.string.save_auto_exit_title) else stringResource(R.string.off_label)} \u2022 $periodicSub"
    val folderCount = GbcaPrefs.romFoldersState.value.size
    val cardStyleLabel = when (AppThemeManager.cardStyleState.value) {
        "3d_boxart" -> stringResource(R.string.card_style_3d)
        "flat_minimal" -> stringResource(R.string.card_style_minimal)
        else -> stringResource(R.string.card_style_glass)
    }
    val libraryLiveSub = "${stringResource(R.string.rom_folders_count_fmt, folderCount)} \u2022 $cardStyleLabel"
    val activeThemeName = themeOptionLabel(AppThemeManager.themeState.value)
    val langTagLabel = when (cfg.appLanguage) {
        "system", "" -> stringResource(R.string.language_system)
        else -> cfg.appLanguage
    }
    val generalLiveSub = "$activeThemeName \u2022 $langTagLabel"
    val channelLabel = stringResource(if (cfg.updateChannel == "beta") R.string.update_channel_beta else R.string.update_channel_stable)
    val aboutLiveSub = "STORM N64 $cleanAppVer \u2022 $channelLabel"
    val raUser = GbcaPrefs.getRaUsername()
    val raLiveSub = if (raUser.isNotBlank() && GbcaPrefs.getRaToken().isNotBlank()) {
        stringResource(R.string.ra_connected_as, "$raUser (${stringResource(R.string.unit_pts_fmt, GbcaPrefs.getRaPoints())})")
    } else {
        stringResource(R.string.ra_not_connected)
    }

    val searchIndex = listOf(
        SettingsSearchEntry(stringResource(R.string.enable_storm_compiler), stringResource(R.string.enable_storm_compiler_summary), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.storm_compiler_mode_title), compilerModeLabel, stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.opt_profile_title), systemLiveSub, stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_overclock), "${cfg.cpuOverclockPct}%", stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.sys_frame_skip), if (cfg.frameSkip == 0) stringResource(R.string.off_label) else "${cfg.frameSkip}", stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_run_ahead), if (cfg.runAheadFrames == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, cfg.runAheadFrames), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_rewind), stringResource(R.string.sys_cat_cpu), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.bios_64dd_label), stringResource(R.string.sys_cat_bios), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.nes_region_title), stringResource(R.string.sys_cat_cpu), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.vid_renderer_title), rendererShort, stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
        SettingsSearchEntry(stringResource(R.string.vk_mgr_title), stringResource(R.string.vid_vulkan_driver_cat), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
        SettingsSearchEntry(stringResource(R.string.vid_scale), stringResource(R.string.vid_scale_native_res_fmt, cfg.resolutionScale, activeResDim), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.AspectRatio),
        SettingsSearchEntry(stringResource(R.string.vid_upscaler), stringResource(R.string.vid_renderer_section), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.vid_aspect), stringResource(R.string.vid_renderer_section), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.AspectRatio),
        SettingsSearchEntry(stringResource(R.string.vid_builtin_filter), stringResource(R.string.vid_fsr_section), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.vid_color_correction_title), stringResource(R.string.vid_cat_color_effects), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.nes_palette_title), stringResource(R.string.vid_cat_color_effects), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.nes_remove_sprite_limit), stringResource(R.string.vid_cat_color_effects), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.nes_overscan_crop), stringResource(R.string.vid_cat_color_effects), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.AspectRatio),
        SettingsSearchEntry(stringResource(R.string.vid_shaders), stringResource(R.string.vid_shader_preset), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.vid_depth3d_mode_title), stringResource(R.string.vid_depth3d_section), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.skin_title), controlsLiveSub, stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Devices),
        SettingsSearchEntry(stringResource(R.string.aud_enable), audioLiveSub, stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_mute_ff), stringResource(R.string.aud_cat_output), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_master), "${(cfg.masterVolume * 100).roundToInt()}%", stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_latency_title), stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_interp_title), audioInterpShort, stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_highpass), stringResource(R.string.aud_cat_output), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.ctrl_gamepad), stringResource(R.string.ctrl_gamepad_sub), stringResource(R.string.set_controls_title), SettingsPage.GAMEPAD, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.save_auto_exit_title), stringResource(R.string.save_auto_exit_sub), stringResource(R.string.set_save_files), SettingsPage.SAVE_FILES, Icons.Filled.Save),
        SettingsSearchEntry(stringResource(R.string.save_auto_load_title), stringResource(R.string.save_auto_load_sub), stringResource(R.string.set_save_files), SettingsPage.SAVE_FILES, Icons.Filled.Save),
        SettingsSearchEntry(stringResource(R.string.save_periodic_title), periodicSub, stringResource(R.string.set_save_files), SettingsPage.SAVE_FILES, Icons.Filled.Save),
        SettingsSearchEntry(stringResource(R.string.set_multiplayer_title), stringResource(R.string.set_multiplayer_summary), stringResource(R.string.cat_features_tools), SettingsPage.MULTIPLAYER, Icons.Filled.Cable),
        SettingsSearchEntry(stringResource(R.string.set_ra_title), raLiveSub, stringResource(R.string.cat_features_tools), SettingsPage.RETROACHIEVEMENTS, Icons.Filled.EmojiEvents),
        SettingsSearchEntry(stringResource(R.string.rom_folders_section), libraryLiveSub, stringResource(R.string.set_library_title), SettingsPage.LIBRARY, Icons.Filled.Folder),
        SettingsSearchEntry(stringResource(R.string.card_style_title), cardStyleLabel, stringResource(R.string.set_library_title), SettingsPage.LIBRARY, Icons.Filled.Folder),
        SettingsSearchEntry(stringResource(R.string.display_name_mode), stringResource(R.string.set_library_title), stringResource(R.string.set_library_title), SettingsPage.LIBRARY, Icons.Filled.Folder),
        SettingsSearchEntry(stringResource(R.string.themes_title), activeThemeName, stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.accents_title), stringResource(R.string.gen_cat_appearance), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.language_title), langTagLabel, stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Language),
        SettingsSearchEntry(stringResource(R.string.app_orientation_title), stringResource(R.string.gen_cat_appearance), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.pause_extended_menu), stringResource(R.string.general_extended_pause_sub), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.fps_counter_title), stringResource(R.string.fps_counter_sub), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.export_backup), stringResource(R.string.export_backup_sub), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.Restore),
        SettingsSearchEntry(stringResource(R.string.reset_all_settings), stringResource(R.string.reset_all_settings_sub), stringResource(R.string.set_general_title), SettingsPage.GENERAL, Icons.Filled.RestartAlt),
        SettingsSearchEntry(stringResource(R.string.check_updates), stringResource(R.string.check_updates_summary), stringResource(R.string.set_about_title), SettingsPage.ABOUT, Icons.Filled.SystemUpdate),
        SettingsSearchEntry(stringResource(R.string.about_copy_diagnostics), stringResource(R.string.about_copy_diagnostics_sub), stringResource(R.string.set_about_title), SettingsPage.ABOUT, Icons.Filled.ContentCopy),
        SettingsSearchEntry(stringResource(R.string.about_credits_title), stringResource(R.string.set_about_title), stringResource(R.string.set_about_title), SettingsPage.ABOUT, Icons.Filled.Info),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        // 1:1 STORM DS Header (minHeight 64.dp, bg color, 24.dp green icon, 16.sp bold title, 11.sp text2 subtitle, Return to game pill, Search on HOME, 1.dp divider)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.bg)
                .stormTopSystemBarPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .stormHorizontalSafePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = pageIcon,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = pageTitle,
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pageSubtitle,
                        color = colors.text2,
                        fontSize = 11.sp,
                    )
                }
                if (launchedInGame) {
                    Spacer(Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green, RoundedCornerShape(8.dp))
                            .clickable(onClick = onReturnToGame)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.settings_return_to_game),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
                if (currentPage == SettingsPage.HOME) {
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = { searchOpen = true },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.settings_search_hint),
                            tint = colors.text2,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        }

        // Scrollable vertical body (1:1 STORM DS standalone preference cards)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            when (currentPage) {
                SettingsPage.HOME -> {
                    val renderCategory: @Composable (
                        title: String,
                        items: List<Triple<ImageVector, String, Pair<String, () -> Unit>>>,
                    ) -> Unit = { catTitle, items ->
                        StormDsPreferenceCategory(catTitle)
                        if (isTabletTwoCol) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                items.chunked(2).forEach { pair ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        pair.forEach { (icon, title, subAndClick) ->
                                            Box(modifier = Modifier.weight(1f)) {
                                                StormDsPreferenceCard(
                                                    title = title,
                                                    summary = subAndClick.first,
                                                    icon = icon,
                                                    horizontalPadding = 0.dp,
                                                    onClick = subAndClick.second,
                                                )
                                            }
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items.forEach { (icon, title, subAndClick) ->
                                StormDsPreferenceCard(
                                    title = title,
                                    summary = subAndClick.first,
                                    icon = icon,
                                    onClick = subAndClick.second,
                                )
                            }
                        }
                    }

                    renderCategory(
                        stringResource(R.string.cat_emulation_hardware),
                        listOf(
                            Triple(Icons.Filled.Memory, stringResource(R.string.set_system_title), systemLiveSub to { currentPageName = SettingsPage.SYSTEM.name }),
                            Triple(Icons.Filled.Videocam, stringResource(R.string.set_video_title), videoLiveSub to { currentPageName = SettingsPage.VIDEO.name }),
                            Triple(Icons.Filled.GraphicEq, stringResource(R.string.set_audio_title), audioLiveSub to { currentPageName = SettingsPage.AUDIO.name }),
                            Triple(Icons.Filled.Gamepad, stringResource(R.string.set_controls_title), controlsLiveSub to { currentPageName = SettingsPage.CONTROLS.name }),
                        ),
                    )
                    renderCategory(
                        stringResource(R.string.cat_features_tools),
                        listOf(
                            Triple(Icons.Filled.EmojiEvents, stringResource(R.string.set_ra_title), raLiveSub to { currentPageName = SettingsPage.RETROACHIEVEMENTS.name }),
                            Triple(Icons.Filled.Cable, stringResource(R.string.set_multiplayer_title), stringResource(R.string.set_multiplayer_summary) to { currentPageName = SettingsPage.MULTIPLAYER.name }),
                        ),
                    )
                    renderCategory(
                        stringResource(R.string.cat_library_saves),
                        listOf(
                            Triple(Icons.Filled.Folder, stringResource(R.string.set_library_title), libraryLiveSub to { currentPageName = SettingsPage.LIBRARY.name }),
                            Triple(Icons.Filled.Description, stringResource(R.string.set_save_files), saveFilesLiveSub to { currentPageName = SettingsPage.SAVE_FILES.name }),
                        ),
                    )
                    renderCategory(
                        stringResource(R.string.cat_interface_info),
                        listOf(
                            Triple(Icons.Filled.Settings, stringResource(R.string.set_general_title), generalLiveSub to { currentPageName = SettingsPage.GENERAL.name }),
                            Triple(Icons.Filled.Info, stringResource(R.string.set_about_title), aboutLiveSub to { currentPageName = SettingsPage.ABOUT.name }),
                        ),
                    )
                }

                SettingsPage.SYSTEM -> {
                    val compilerCaps = remember {
                        Triple(
                            NativeCore.CORE_BRAND_NAME,
                            NativeCore.COMPILER_BRAND_NAME,
                            GbcaPrefs.detectedPrimaryAbi,
                        )
                    }

                    StormDsPreferenceCategory(stringResource(R.string.pref_cat_core_compiler))
                    StormDsPreferenceCard(
                        title = "${compilerCaps.first} \u2022 ${compilerCaps.second}",
                        summary = stringResource(R.string.storm_core_status_fmt, compilerCaps.third, GbcaPrefs.detectedTotalRamMb),
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.enable_storm_compiler),
                        summary = stringResource(R.string.enable_storm_compiler_summary),
                        checked = cfg.enableStormCompiler,
                        onCheckedChange = { enabled ->
                            GbcaPrefs.updateCoreConfig { cur ->
                                val nextMode = if (enabled) {
                                    cur.stormCompilerMode.coerceIn(NativeCore.COMPILER_LOW_LATENCY, NativeCore.COMPILER_AUTO)
                                } else {
                                    NativeCore.COMPILER_ACCURACY
                                }
                                cur.copy(enableStormCompiler = enabled, stormCompilerMode = nextMode)
                            }
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.storm_compiler_mode_title),
                        summary = compilerModeLabel,
                        enabled = cfg.enableStormCompiler,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.STORM_COMPILER_MODE },
                    )

                    val activeOpt = GbcaPrefs.getEffectiveOptimizationProfile()
                    val activeOptLabel = stringResource(
                        when (activeOpt) {
                            NativeCore.OPT_LITE -> R.string.opt_lite
                            NativeCore.OPT_PERFORMANCE -> R.string.opt_performance
                            NativeCore.OPT_HIGH_ACCURACY -> R.string.opt_accuracy
                            else -> R.string.opt_balanced
                        },
                    )
                    val recLabel = if (GbcaPrefs.isLowEndDevice) stringResource(R.string.opt_lite) else stringResource(R.string.opt_balanced)
                    val deviceInfo = stringResource(R.string.opt_device_info_fmt, GbcaPrefs.detectedPrimaryAbi, GbcaPrefs.detectedTotalRamMb, recLabel)
                    StormDsPreferenceCategory(stringResource(R.string.opt_profile_title))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.opt_profile_title),
                        summary = "$activeOptLabel \u2022 $deviceInfo",
                        onClick = { activeChoiceDialog = SettingsChoiceKind.OPTIMIZATION_PROFILE },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.sys_cat_cpu))

                    val raHardcoreLocked = RetroAchievementsClient.isLoggedIn() && RetroAchievementsClient.isHardcore()
                    if (raHardcoreLocked) {
                        StormDsPreferenceCard(
                            title = stringResource(R.string.sys_overclock),
                            summary = "${stringResource(R.string.set_overclock_hardcore)} - ${stringResource(R.string.ra_hardcore_blocked_overclock)}",
                            enabled = false,
                        )
                    } else {
                        StormDsSeekBarPreferenceCard(
                            title = stringResource(R.string.sys_overclock),
                            valueText = "${cfg.cpuOverclockPct}%",
                            value = cfg.cpuOverclockPct.toFloat(),
                            valueRange = 50f..400f,
                            steps = 13,
                            formatValue = { v -> "${((v / 25f).roundToInt() * 25).coerceIn(50, 400)}%" },
                            onValueChangeFinished = { v ->
                                val snapped = ((v / 25f).roundToInt() * 25).coerceIn(50, 400)
                                GbcaPrefs.updateCoreConfig { it.copy(cpuOverclockPct = snapped) }
                            },
                        )
                    }

                    StormDsPreferenceCard(
                        title = stringResource(R.string.sys_frame_skip),
                        summary = if (cfg.frameSkip == 0) stringResource(R.string.off_label) else "${cfg.frameSkip}",
                        onClick = { activeChoiceDialog = SettingsChoiceKind.FRAME_SKIP },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.sys_run_ahead),
                        summary = if (cfg.runAheadFrames == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, cfg.runAheadFrames),
                        onClick = { activeChoiceDialog = SettingsChoiceKind.RUN_AHEAD },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.sys_rewind),
                        checked = cfg.rewindEnabled,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(rewindEnabled = c) } },
                    )
                    val regionRes = when (cfg.regionMode) {
                        NativeCore.REGION_NTSC -> R.string.nes_region_ntsc
                        NativeCore.REGION_PAL -> R.string.nes_region_pal
                                                else -> R.string.auto
                    }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.nes_region_title),
                        summary = stringResource(regionRes),
                        onClick = { activeChoiceDialog = SettingsChoiceKind.NES_REGION },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.sys_cat_bios))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.n64_expansion_pak),
                        summary = stringResource(R.string.n64_expansion_pak_sub),
                        checked = cfg.enableExpansionPak,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(enableExpansionPak = c) } },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.bios_64dd_label),
                        summary = if (cfg.bios64ddIplPath.isNotBlank()) {
                            java.io.File(cfg.bios64ddIplPath).name
                        } else {
                            stringResource(R.string.bios_fds_optional)
                        },
                        onClick = { onPickBios("dd64") },
                        trailing = if (cfg.bios64ddIplPath.isNotBlank()) {
                            {
                                IconButton(onClick = { GbcaPrefs.updateCoreConfig { it.copy(bios64ddIplPath = "") } }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.reset),
                                        tint = colors.red,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        } else null,
                    )
                }

                SettingsPage.VIDEO -> {
                    val rendererOptions = listOf(
                        StormChoiceOption(title = "OpenGL", enabled = true),
                        StormChoiceOption(title = "Vulkan", enabled = vkSupported),
                    )
                    val effectiveRendererIdx = if (cfg.graphicsBackend == 1 && vkSupported) 1 else 0
                    val activeRendererSummary = rendererOptions[effectiveRendererIdx].title

                    StormDsPreferenceCategory(stringResource(R.string.vid_renderer_section))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_renderer_title),
                        summary = activeRendererSummary,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.RENDERER },
                    )

                    val vkVer = gfxTelemetry.vulkanDeviceApi.ifBlank { gfxTelemetry.vulkanInstanceApi }.ifBlank { "1.1" }
                    val glesSummary = stringResource(R.string.vid_min_gles_fmt, gfxTelemetry.glesVersion)
                    val vkSummary = if (vkSupported) {
                        stringResource(R.string.vid_min_vk_fmt, vkVer)
                    } else {
                        stringResource(R.string.vid_vk_not_supported)
                    }
                    StormDsPreferenceCard(
                        title = vkGpuName.ifBlank { stringResource(R.string.vid_gpu_info_title) },
                        summary = "$glesSummary \u2022 $vkSummary",
                    )

                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_scale),
                        summary = stringResource(R.string.vid_scale_native_res_fmt, cfg.resolutionScale, activeResDim),
                        onClick = { activeChoiceDialog = SettingsChoiceKind.RESOLUTION_SCALE },
                    )

                    if (vkSupported || cfg.graphicsBackend == 1) {
                        StormDsPreferenceCategory(stringResource(R.string.vid_vulkan_driver_cat))
                        val installedDrivers = GbcaPrefs.installedVulkanDriversState.value
                        val activeDriverObj = cfg.customVulkanDriverPath.takeIf { it.isNotBlank() }?.let { path ->
                            installedDrivers.firstOrNull { it.soPath == path }
                        }
                        val activeDriverSub = if (cfg.customVulkanDriverPath.isBlank()) {
                            stringResource(R.string.vid_driver_active_system)
                        } else {
                            val name = activeDriverObj?.displayName ?: java.io.File(cfg.customVulkanDriverPath).name
                            stringResource(R.string.vid_driver_active_custom_fmt, name)
                        }
                        StormDsPreferenceCard(
                            title = stringResource(R.string.vk_mgr_title),
                            summary = activeDriverSub,
                            onClick = { showVulkanDriverSheet = true },
                            trailing = if (cfg.customVulkanDriverPath.isNotBlank()) {
                                {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.red.copy(alpha = 0.2f))
                                            .clickable { VulkanDriverManager.setSystemDriver() }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    ) {
                                        Text(stringResource(R.string.reset), color = colors.red, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }

                    val upscalers = listOf(
                        NativeCore.UPSCALE_NONE to stringResource(R.string.upscaler_nearest),
                        NativeCore.UPSCALE_XBRZ to stringResource(R.string.upscaler_xbrz),
                        NativeCore.UPSCALE_SCALE_EPX to stringResource(R.string.upscaler_scale2x),
                        NativeCore.UPSCALE_MMPX to stringResource(R.string.upscaler_mmpx),
                        NativeCore.UPSCALE_LCD_HD to stringResource(R.string.upscaler_lcd_hd),
                        NativeCore.UPSCALE_CRT_HD to stringResource(R.string.upscaler_crt_hd),
                    )
                    val activeUpscalerLabel = upscalers.firstOrNull { it.first == cfg.upscaleMode }?.second
                        ?: upscalers.first().second
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_upscaler),
                        summary = activeUpscalerLabel,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.UPSCALER },
                    )

                    val aspectLabel = stringResource(
                        when (cfg.aspectMode) {
                            1 -> R.string.vid_aspect_int
                            2 -> R.string.vid_aspect_full
                            else -> R.string.vid_aspect_orig
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_aspect),
                        summary = aspectLabel,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.ASPECT_MODE },
                    )

                    // AMD FSR 1/3, RCAS Sharpness & Frame Generation
                    val activeTabSlangp = GbcaPrefs.getOverlayProfile(shaderTabSystem).retroArchShaderPath
                    val anySlangpPath = activeTabSlangp.ifBlank {
                        ConsoleSystem.entries
                            .map { GbcaPrefs.getOverlayProfile(it).retroArchShaderPath }
                            .firstOrNull { it.isNotBlank() }
                            .orEmpty()
                    }
                    val clearAllSlangp: () -> Unit = {
                        ConsoleSystem.entries.forEach { sys ->
                            GbcaPrefs.updateOverlayProfile(sys) { it.copy(retroArchShaderPath = "") }
                        }
                        runCatching { NativeCore.nativeSetRetroArchShader("") }
                    }
                    val interlock = computeVideoInterlockState(
                        cfg = cfg,
                        activeSlangpPath = anySlangpPath,
                        effectiveFilter = cfg.videoFilter,
                        isVulkan = cfg.graphicsBackend == 1,
                        displayRefreshHz = displayRefreshHz,
                        fsrQualityMode = cfg.fsrQualityMode,
                        fsrSharpness = cfg.fsrSharpness,
                    )

                    StormDsPreferenceCategory(stringResource(R.string.vid_fsr_section))
                    if (interlock.hasActiveSlangp || interlock.isMaxPerformance || (interlock.isFsrFilter && interlock.isVulkan) || interlock.builtinFiltersLocked) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            VideoInterlockBanner(
                                state = interlock,
                                onClearSlangp = clearAllSlangp,
                                onSwitchToBalanced = { applyBalancedProfile() },
                            )
                            if (interlock.builtinFiltersLocked) {
                                InterlockInlineHint(
                                    message = stringResource(R.string.video_interlock_locked_by_slangp),
                                    actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                                    isWarning = true,
                                    onAction = clearAllSlangp,
                                )
                            }
                        }
                    }

                    val builtinFilters = listOf(
                        NativeCore.FILTER_RGB_SUBPIXEL to R.string.filter_rgb_subpixel,
                        NativeCore.FILTER_LCD_GRID to R.string.filter_lcd_grid,
                        NativeCore.FILTER_SHARP_BILINEAR to R.string.filter_sharp_bilinear,
                        NativeCore.FILTER_CRT_SCANLINES to R.string.filter_crt_scanlines,
                        NativeCore.FILTER_XBRZ_LITE to R.string.filter_xbrz_lite,
                        NativeCore.FILTER_NEAREST to R.string.filter_nearest,
                        NativeCore.FILTER_BILINEAR to R.string.filter_bilinear,
                        NativeCore.FILTER_FSR1 to R.string.filter_fsr1,
                        NativeCore.FILTER_FSR3 to R.string.filter_fsr3,
                    )
                    val activeFilterRes = builtinFilters.firstOrNull { it.first == cfg.videoFilter }?.second
                        ?: builtinFilters.first().second
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_builtin_filter),
                        summary = stringResource(activeFilterRes),
                        enabled = !interlock.builtinFiltersLocked,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.VIDEO_FILTER },
                    )

                    val fsrQualities = listOf(
                        NativeCore.FSR_QUALITY_NATIVE to R.string.vid_fsr_q_native,
                        NativeCore.FSR_QUALITY_SUPER_QUALITY to R.string.vid_fsr_q_super,
                        NativeCore.FSR_QUALITY_QUALITY to R.string.vid_fsr_q_quality,
                        NativeCore.FSR_QUALITY_BALANCED to R.string.vid_fsr_q_balanced,
                        NativeCore.FSR_QUALITY_PERFORMANCE to R.string.vid_fsr_q_performance,
                        NativeCore.FSR_QUALITY_ULTRA_PERFORMANCE to R.string.vid_fsr_q_ultra_perf,
                    )
                    val activeFsrQualityLabel = stringResource(
                        fsrQualities.getOrElse(cfg.fsrQualityMode.coerceIn(0, 5)) { fsrQualities.first() }.second,
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_fsr_quality),
                        summary = if (interlock.fsrParamsLocked && !interlock.isFsrFilter) {
                            "$activeFsrQualityLabel (${stringResource(R.string.fsr_interlock_requires_fsr)})"
                        } else {
                            activeFsrQualityLabel
                        },
                        enabled = !interlock.fsrParamsLocked,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.FSR_QUALITY },
                    )

                    StormDsSeekBarPreferenceCard(
                        title = stringResource(R.string.vid_fsr_sharpness),
                        valueText = "${cfg.fsrSharpness.coerceIn(0, 100)}%",
                        value = cfg.fsrSharpness.toFloat(),
                        valueRange = 0f..100f,
                        formatValue = { "${it.roundToInt().coerceIn(0, 100)}%" },
                        enabled = !interlock.fsrParamsLocked,
                        onValueChangeFinished = { v ->
                            GbcaPrefs.updateCoreConfig { it.copy(fsrSharpness = v.roundToInt().coerceIn(0, 100)) }
                        },
                    )

                    val frameGenEnabled = !interlock.frameGenLocked
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.vid_frame_gen_title),
                        summary = stringResource(
                            if (interlock.frameGenLocked) R.string.video_interlock_frame_gen_locked_max_perf
                            else R.string.vid_frame_gen_sub,
                        ),
                        checked = cfg.frameGenerationEnabled && frameGenEnabled,
                        enabled = frameGenEnabled,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(frameGenerationEnabled = c) } },
                    )
                    if (interlock.showVulkanLowHzWarning) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            InterlockInlineHint(
                                message = stringResource(R.string.video_interlock_frame_gen_vulkan_hz_warn),
                                isWarning = true,
                            )
                        }
                    }

                    // 3D Depth, Effects and Color
                    val depthModeResList = listOf(
                        R.string.vid_depth3d_mode_off,
                        R.string.vid_depth3d_mode_gyro,
                        R.string.vid_depth3d_mode_anaglyph,
                        R.string.vid_depth3d_mode_sbs,
                    )
                    StormDsPreferenceCategory(stringResource(R.string.vid_depth3d_section))
                    val depthLocked = cfg.consoleSkinEnabled || cfg.aspectMode == 2 || interlock.isMaxPerformance
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_depth3d_mode_title),
                        summary = if (depthLocked) stringResource(R.string.video_interlock_locked_by_skin) else stringResource(depthModeResList[cfg.depth3dMode.coerceIn(0, 3)]),
                        enabled = !depthLocked,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.DEPTH3D_MODE },
                    )
                    if (cfg.depth3dMode != 0) {
                        StormDsPreferenceCard(
                            title = stringResource(R.string.vid_depth3d_strength_title),
                            summary = "${cfg.depth3dStrength}%",
                            onClick = { activeChoiceDialog = SettingsChoiceKind.DEPTH3D_STRENGTH },
                        )
                    }

                    StormDsPreferenceCategory(stringResource(R.string.vid_cat_color_effects))
                    val ccModes = listOf(
                        NativeCore.CC_DISABLED to R.string.cc_off,
                        NativeCore.CC_CORRECT_CURVES to R.string.cc_curves,
                        NativeCore.CC_MODERN_BALANCED to R.string.cc_modern_balanced,
                        NativeCore.CC_MODERN_BOOST to R.string.cc_modern_boost,
                        NativeCore.CC_REDUCE_CONTRAST to R.string.cc_reduce_contrast,
                        NativeCore.CC_LOW_CONTRAST to R.string.cc_low_contrast,
                        NativeCore.CC_MODERN_ACCURATE to R.string.cc_modern_accurate,
                    )
                    val activeCcRes = ccModes.firstOrNull { it.first == cfg.colorCorrectionMode }?.second
                        ?: R.string.cc_off
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_color_correction_title),
                        summary = stringResource(activeCcRes),
                        onClick = { activeChoiceDialog = SettingsChoiceKind.COLOR_CORRECTION },
                    )

                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.n64_widescreen_169),
                        summary = stringResource(R.string.n64_widescreen_169_sub),
                        checked = cfg.widescreen169,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(widescreen169 = c) } },
                    )

                    // RetroArch Shaders (clean STORM DS list cards)
                    StormDsPreferenceCategory(stringResource(R.string.vid_shaders))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_shaders),
                        summary = stringResource(if (librashaderReady) R.string.set_librashader_active else R.string.set_librashader_fallback),
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_shader_system),
                        summary = shaderTabSystem.label,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.SHADER_SYSTEM },
                    )
                    val activeShaderPath = GbcaPrefs.getOverlayProfile(shaderTabSystem).retroArchShaderPath
                    val matchedPreset = shaderPresets.firstOrNull { it.path == activeShaderPath }
                    val activeShaderPresetLabel = when {
                        matchedPreset != null && matchedPreset.displayNameRes != 0 -> stringResource(matchedPreset.displayNameRes)
                        matchedPreset != null -> matchedPreset.displayName
                        activeShaderPath.isNotBlank() -> java.io.File(activeShaderPath).nameWithoutExtension
                        else -> stringResource(R.string.off_label)
                    }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_shader_preset),
                        summary = activeShaderPresetLabel,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.SHADER_PRESET },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.vid_import_shader),
                        summary = if (activeShaderPath.isNotBlank()) java.io.File(activeShaderPath).name else ".slangp",
                        onClick = { onImportShader(shaderTabSystem) },
                    )
                }

                SettingsPage.AUDIO -> {
                    StormDsPreferenceCategory(stringResource(R.string.aud_cat_output))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.aud_enable),
                        checked = !cfg.audioMuted,
                        onCheckedChange = { enabled -> GbcaPrefs.updateCoreConfig { it.copy(audioMuted = !enabled) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.aud_mute_ff),
                        checked = cfg.muteAudioOnFastForward,
                        onCheckedChange = { m -> GbcaPrefs.updateCoreConfig { it.copy(muteAudioOnFastForward = m) } },
                    )
                    StormDsSeekBarPreferenceCard(
                        title = stringResource(R.string.aud_master),
                        valueText = "${(cfg.masterVolume * 100).roundToInt()}%",
                        value = cfg.masterVolume * 100f,
                        valueRange = 0f..150f,
                        formatValue = { "${it.roundToInt()}%" },
                        onValueChangeFinished = { v ->
                            GbcaPrefs.updateCoreConfig { it.copy(masterVolume = (v / 100f).coerceIn(0f, 1.5f)) }
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.aud_latency_title),
                        summary = stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs),
                        onClick = { activeChoiceDialog = SettingsChoiceKind.AUDIO_LATENCY },
                    )
                    val interpLabel = stringResource(
                        when (cfg.audioInterpMode) {
                            NativeCore.INTERP_NEAREST -> R.string.aud_interp_nearest
                            NativeCore.INTERP_HERMITE -> R.string.aud_interp_hermite
                            else -> R.string.aud_interp_linear
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.aud_interp_title),
                        summary = interpLabel,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.AUDIO_INTERP },
                    )
                    val hpLabel = stringResource(
                        when (cfg.audioHighpassMode) {
                            NativeCore.HIGHPASS_ACCURATE -> R.string.aud_hp_accurate
                            NativeCore.HIGHPASS_REMOVE_DC -> R.string.aud_hp_dc
                            else -> R.string.off_label
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.aud_highpass),
                        summary = hpLabel,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.AUDIO_HIGHPASS },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.aud_drc),
                        checked = cfg.dynamicRateControl,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(dynamicRateControl = c) } },
                    )
                }

                SettingsPage.CONTROLS -> {
                    val selectedSys = controlsTabSystem
                    val ov = GbcaPrefs.getOverlayProfile(selectedSys)
                    val sectionTitleRes = when (selectedSys) {
                        ConsoleSystem.N64 -> R.string.ctrl_section_n64
                        ConsoleSystem.N64DD -> R.string.ctrl_section_n64dd
                        ConsoleSystem.IQUE -> R.string.ctrl_section_ique
                        ConsoleSystem.ALECK64 -> R.string.ctrl_section_aleck64
                    }
                    StormDsPreferenceCategory(stringResource(R.string.ctrl_select_console))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.ctrl_select_console),
                        summary = selectedSys.label,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.CONTROLS_SYSTEM },
                    )

                    StormDsPreferenceCategory(stringResource(sectionTitleRes))
                    val bezelIsActive = !ov.bezelStyle.equals("none", ignoreCase = true)
                    val skinLocked = bezelIsActive || cfg.aspectMode == 2 || cfg.depth3dMode != 0
                    val bezelLocked = cfg.consoleSkinEnabled || cfg.aspectMode == 2
                    if (bezelIsActive) {
                        InterlockInlineHint(
                            message = stringResource(R.string.video_interlock_locked_by_bezel),
                            actionLabel = stringResource(R.string.video_interlock_disable_bezel),
                            isWarning = true,
                            onAction = { GbcaPrefs.updateOverlayProfile(selectedSys) { it.copy(bezelStyle = "none") } },
                        )
                    } else if (cfg.consoleSkinEnabled) {
                        InterlockInlineHint(
                            message = stringResource(R.string.video_interlock_locked_by_skin),
                            actionLabel = stringResource(R.string.video_interlock_disable_skin),
                            isWarning = false,
                            onAction = { GbcaPrefs.setConsoleSkinEnabled(false) },
                        )
                    }
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ctrl_skin_enabled),
                        summary = if (skinLocked) stringResource(R.string.video_interlock_locked_by_bezel) else stringResource(R.string.ctrl_skin_enabled_sub),
                        checked = cfg.consoleSkinEnabled && !bezelIsActive,
                        enabled = !skinLocked,
                        onCheckedChange = { c ->
                            GbcaPrefs.setConsoleSkinEnabled(c)
                            if (c) {
                                GbcaPrefs.updateOverlayProfile(selectedSys) { it.copy(bezelStyle = "none") }
                                if (cfg.aspectMode == 2 || cfg.depth3dMode != 0) {
                                    GbcaPrefs.updateCoreConfig { it.copy(aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode, depth3dMode = 0) }
                                }
                            }
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.ctrl_screen_fmt, selectedSys.label),
                        summary = if (ov.portraitScreen.useCustom || ov.landscapeScreen.useCustom) stringResource(R.string.screen_preset_custom) else stringResource(R.string.auto),
                        onClick = { onOpenLayoutEditor(selectedSys) },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.ctrl_skin_fmt, selectedSys.label),
                        summary = if (skinLocked) {
                            stringResource(R.string.video_interlock_locked_by_bezel)
                        } else if (!cfg.consoleSkinEnabled) {
                            stringResource(R.string.disabled)
                        } else {
                            "${GbcaSkinId.fromKey(GbcaPrefs.getSkinKey(selectedSys), selectedSys).localizedLabel()} (${GbcaPrefs.getSkinDimming(selectedSys)}%)"
                        },
                        enabled = !skinLocked,
                        onClick = { skinDialogSystem = selectedSys },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.ctrl_bezel_fmt, selectedSys.label),
                        summary = if (bezelLocked) {
                            stringResource(R.string.video_interlock_locked_by_skin)
                        } else {
                            stringResource(SystemBezelStyle.fromKey(ov.bezelStyle).labelRes)
                        },
                        enabled = !bezelLocked,
                        onClick = { bezelDialogSystem = selectedSys },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.ctrl_overlay_fmt, selectedSys.label),
                        summary = ButtonThemeManager.resolve(ov.buttonStyle).localizedLabel(),
                        onClick = { overlayDialogSystem = selectedSys },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.overlay_use_analog_stick),
                        summary = stringResource(R.string.overlay_use_analog_stick_sub),
                        checked = ov.useAnalogStick,
                        onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(selectedSys) { it.copy(useAnalogStick = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.overlay_show_right_stick),
                        summary = stringResource(R.string.overlay_show_right_stick_sub),
                        checked = ov.showRightStick,
                        onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(selectedSys) { it.copy(showRightStick = c) } },
                    )
                    if (ov.showRightStick) {
                        val rMapLabel = when (com.stormn64.emulator.model.RightStickMapping.fromKey(ov.rightStickMapping)) {
                            com.stormn64.emulator.model.RightStickMapping.C_BUTTONS -> R.string.rstick_map_ab_lr
                            com.stormn64.emulator.model.RightStickMapping.DPAD -> R.string.rstick_map_dpad
                            com.stormn64.emulator.model.RightStickMapping.AB_LR -> R.string.rstick_map_ab_lr
                            com.stormn64.emulator.model.RightStickMapping.TURBO_AB -> R.string.rstick_map_turbo
                            com.stormn64.emulator.model.RightStickMapping.HOTKEYS -> R.string.rstick_map_hotkeys
                        }
                        StormDsPreferenceCard(
                            title = stringResource(R.string.overlay_right_stick_mapping),
                            summary = stringResource(rMapLabel),
                            onClick = { activeChoiceDialog = SettingsChoiceKind.RIGHT_STICK_MAPPING },
                        )
                    }

                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ctrl_show_touch_title),
                        summary = stringResource(R.string.ctrl_show_touch_sub),
                        checked = cfg.showTouchControls,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(showTouchControls = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ctrl_show_translate_title),
                        summary = stringResource(R.string.ctrl_show_translate_sub),
                        checked = cfg.showTranslateButton,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(showTranslateButton = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ctrl_hide_touch_gamepad_title),
                        summary = stringResource(R.string.ctrl_hide_touch_gamepad_sub),
                        checked = cfg.hideTouchOnGamepad,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(hideTouchOnGamepad = c) } },
                    )
                    if (cfg.hideTouchOnGamepad) {
                        StormDsSwitchPreferenceCard(
                            title = stringResource(R.string.keep_hotkeys_on_gamepad_title),
                            summary = stringResource(R.string.keep_hotkeys_on_gamepad_sub),
                            checked = cfg.keepHotkeysOnGamepad,
                            onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(keepHotkeysOnGamepad = c) } },
                        )
                    }
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.screen_view_lock_title),
                        summary = stringResource(R.string.screen_view_lock_summary),
                        checked = cfg.screenViewLocked,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(screenViewLocked = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.ff_mode_hold_title),
                        summary = stringResource(R.string.ff_mode_hold_sub),
                        checked = cfg.fastForwardMode == com.stormn64.emulator.model.FastForwardMode.HOLD.prefValue,
                        onCheckedChange = { hold ->
                            GbcaPrefs.updateCoreConfig {
                                it.copy(fastForwardMode = if (hold) com.stormn64.emulator.model.FastForwardMode.HOLD.prefValue else com.stormn64.emulator.model.FastForwardMode.TOGGLE.prefValue)
                            }
                        },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.ctrl_gamepad))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.ctrl_gamepad),
                        summary = stringResource(R.string.ctrl_gamepad_sub),
                        onClick = { currentPageName = SettingsPage.GAMEPAD.name },
                    )
                }

                SettingsPage.GAMEPAD -> {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        PhysicalInputSetupContent(
                            awaitingAction = awaitingAction,
                            onStartBind = onStartBindKey,
                            onCancelBind = onCancelBindKey,
                        )
                    }
                }

                SettingsPage.SAVE_FILES -> {
                    StormDsPreferenceCategory(stringResource(R.string.set_save_files))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.save_auto_exit_title),
                        summary = stringResource(R.string.save_auto_exit_sub),
                        checked = cfg.autoSaveOnExit,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(autoSaveOnExit = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.save_auto_load_title),
                        summary = stringResource(R.string.save_auto_load_sub),
                        checked = cfg.autoLoadOnStart,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(autoLoadOnStart = c) } },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.save_periodic_title),
                        summary = periodicSub,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.PERIODIC_SAVE },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.save_sram_info_title))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.save_sram_info_title),
                        summary = stringResource(R.string.save_sram_info_sub),
                    )
                }

                SettingsPage.MULTIPLAYER -> {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        MultiplayerPanelContent(nativeHandle = 0L)
                    }
                }

                SettingsPage.RETROACHIEVEMENTS -> {
                    RetroAchievementsSettingsContent()
                }

                SettingsPage.LIBRARY -> {
                    val romFolders = GbcaPrefs.romFoldersState.value
                    StormDsPreferenceCategory(stringResource(R.string.rom_folders_section))
                    if (romFolders.isNotEmpty()) {
                        val internalStorageLabel = stringResource(R.string.set_storage_internal)
                        val sdStorageLabel = stringResource(R.string.set_storage_sd)
                        romFolders.forEach { uriStr ->
                            val (folderTitle, folderSubtitle) = remember(uriStr, internalStorageLabel, sdStorageLabel) {
                                formatSafFolderLabel(uriStr, internalStorageLabel, sdStorageLabel)
                            }
                            StormDsPreferenceCard(
                                title = folderTitle,
                                summary = folderSubtitle,
                                trailing = {
                                    IconButton(
                                        onClick = {
                                            runCatching {
                                                context.contentResolver.releasePersistableUriPermission(
                                                    Uri.parse(uriStr),
                                                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                                )
                                            }
                                            GbcaPrefs.removeRomFolder(uriStr)
                                        },
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = stringResource(R.string.remove_rom_folder),
                                            tint = colors.red,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.add_rom_folder),
                        summary = if (romFolders.isEmpty()) stringResource(R.string.rom_folders_empty) else stringResource(R.string.rom_folders_count_fmt, romFolders.size),
                        onClick = { onAddRomFolder(null) },
                    )
                    val storageVolumes = remember(context) {
                        com.stormn64.emulator.utils.RemovableStorageHelper.listStorageVolumes(context)
                    }
                    var showVolumeDialog by remember { mutableStateOf(false) }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.storage_volumes_quick_title),
                        summary = stringResource(R.string.storage_volumes_quick_summary),
                        onClick = { showVolumeDialog = true },
                    )
                    if (showVolumeDialog) {
                        val volOpts = storageVolumes.map { vol ->
                            val kTitle = when (vol.kind) {
                                com.stormn64.emulator.utils.StorageVolumeKind.INTERNAL -> stringResource(R.string.storage_volume_internal)
                                com.stormn64.emulator.utils.StorageVolumeKind.MICRO_SD -> stringResource(R.string.storage_volume_microsd)
                                com.stormn64.emulator.utils.StorageVolumeKind.USB_OTG -> stringResource(R.string.storage_volume_usb)
                            }
                            StormChoiceOption(title = kTitle, subtitle = vol.path)
                        }
                        StormSettingsChoiceDialog(
                            title = stringResource(R.string.storage_volumes_quick_title),
                            subtitle = stringResource(R.string.storage_volumes_quick_summary),
                            icon = Icons.Filled.Folder,
                            options = volOpts,
                            selectedIndex = -1,
                            onSelect = { idx ->
                                showVolumeDialog = false
                                storageVolumes.getOrNull(idx)?.let { onAddRomFolder(it.rootTreeUri) }
                            },
                            onDismiss = { showVolumeDialog = false },
                        )
                    }

                    StormDsPreferenceCategory(stringResource(R.string.sec_covers))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_libretro_covers),
                        summary = stringResource(R.string.toggle_libretro_covers_sub),
                        checked = cfg.showLibretroCovers,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(showLibretroCovers = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_ra_covers),
                        summary = stringResource(R.string.toggle_ra_covers_sub),
                        checked = cfg.showRaCovers,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(showRaCovers = c) } },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.clear_cover_cache),
                        summary = "Libretro + RetroAchievements",
                        onClick = {
                            val removed = BoxArtRepository.clearAllCachedCovers(context)
                            GbcaPrefs.coverCacheGenState.value++
                            Toast.makeText(context, context.getString(R.string.toast_covers_cleared, removed), Toast.LENGTH_SHORT).show()
                        },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.sec_badges))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_platform_badge),
                        checked = cfg.showPlatformBadge,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(showPlatformBadge = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_region_badge),
                        checked = cfg.showRegionBadge,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(showRegionBadge = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_hw_badges),
                        checked = cfg.showHardwareBadges,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(showHardwareBadges = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.toggle_ra_badge),
                        checked = cfg.showRaBadge,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(showRaBadge = c) } },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.card_style_title))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.card_style_title),
                        summary = cardStyleLabel,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.CARD_STYLE },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.display_name_mode),
                        summary = stringResource(if (cfg.romDisplayNameMode == 1) R.string.display_name_header else R.string.display_name_file),
                        onClick = { activeChoiceDialog = SettingsChoiceKind.DISPLAY_NAME },
                    )
                }

                SettingsPage.GENERAL -> {
                    val fpsPositionResList = listOf(
                        R.string.fps_pos_top_left,
                        R.string.fps_pos_top_right,
                        R.string.fps_pos_bottom_left,
                        R.string.fps_pos_bottom_right,
                    )
                    val langDisplayOptions = listOf(
                        Triple("system", "\uD83C\uDF10", stringResource(R.string.language_system)),
                        Triple("en", "\uD83C\uDDFA\uD83C\uDDF8", "English"),
                        Triple("ru", "\uD83C\uDDF7\uD83C\uDDFA", "Русский"),
                        Triple("de", "\uD83C\uDDE9\uD83C\uDDEA", "Deutsch"),
                        Triple("fr", "\uD83C\uDDEB\uD83C\uDDF7", "Français"),
                        Triple("es", "\uD83C\uDDEA\uD83C\uDDF8", "Español"),
                        Triple("it", "\uD83C\uDDEE\uD83C\uDDF9", "Italiano"),
                        Triple("pt-BR", "\uD83C\uDDE7\uD83C\uDDF7", "Português (BR)"),
                        Triple("id", "\uD83C\uDDEE\uD83C\uDDE9", "Bahasa Indonesia"),
                        Triple("ja", "\uD83C\uDDEF\uD83C\uDDF5", "日本語"),
                        Triple("zh-Hans", "\uD83C\uDDE8\uD83C\uDDF3", "简体中文"),
                        Triple("ko", "\uD83C\uDDF0\uD83C\uDDF7", "한국어"),
                        Triple("hi", "\uD83C\uDDEE\uD83C\uDDF3", "हिन्दी"),
                    )
                    val activeLangTriple = langDisplayOptions.firstOrNull { it.first == cfg.appLanguage }
                        ?: langDisplayOptions.first()
                    val currentOrientation = AppOrientation.fromPrefValue(cfg.appOrientation)
                    val orientationLabel = stringResource(
                        when (currentOrientation) {
                            AppOrientation.PORTRAIT -> R.string.app_orientation_portrait
                            AppOrientation.LANDSCAPE -> R.string.app_orientation_landscape
                            AppOrientation.AUTO -> R.string.app_orientation_auto
                        },
                    )

                    val activeAccent = ACCENT_PRESETS.firstOrNull { it.key == AppThemeManager.accentColorState.value }
                        ?: ACCENT_PRESETS.first()
                    StormDsPreferenceCategory(stringResource(R.string.gen_cat_appearance))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.themes_title),
                        summary = themeOptionLabel(AppThemeManager.themeState.value),
                        onClick = { activeChoiceDialog = SettingsChoiceKind.THEME },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.accents_title),
                        summary = activeAccent.localizedLabel(),
                        onClick = { activeChoiceDialog = SettingsChoiceKind.ACCENT },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.app_orientation_title),
                        summary = orientationLabel,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.ORIENTATION },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.language_title),
                        summary = "${activeLangTriple.second} ${activeLangTriple.third}",
                        onClick = { activeChoiceDialog = SettingsChoiceKind.LANGUAGE },
                    )

                    StormDsPreferenceCategory(stringResource(R.string.gen_cat_pause))
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.pause_extended_menu),
                        summary = stringResource(R.string.general_extended_pause_sub),
                        checked = cfg.extendedPauseMenu,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(extendedPauseMenu = c) } },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.fps_counter_title),
                        summary = stringResource(R.string.fps_counter_sub),
                        checked = cfg.showFpsCounter,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(showFpsCounter = c) } },
                    )
                    if (cfg.showFpsCounter) {
                        StormDsPreferenceCard(
                            title = stringResource(R.string.fps_position_title),
                            summary = stringResource(fpsPositionResList[cfg.fpsCounterPosition.coerceIn(0, 3)]),
                            onClick = { activeChoiceDialog = SettingsChoiceKind.FPS_POSITION },
                        )
                    }

                    StormDsPreferenceCategory(stringResource(R.string.gen_cat_backup))
                    StormDsPreferenceCard(
                        title = stringResource(R.string.export_backup),
                        summary = stringResource(R.string.export_backup_sub),
                        onClick = { onExportBackup() },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.reset_all_settings),
                        summary = stringResource(R.string.reset_all_settings_sub),
                        onClick = { showResetAllConfirm = true },
                    )
                }

                SettingsPage.ABOUT -> {
                    val cleanCoreVer = runCatching { NativeCore.nativeVersion() }
                        .getOrDefault(cleanAppVer)
                        .trim()
                        .removePrefix("v")
                        .removePrefix("V")

                    // 1. ABOUT section (matching pref_about.xml)
                    StormDsPreferenceCategory(stringResource(R.string.set_about_title))
                    StormDsPreferenceCard(
                        title = "STORM N64",
                        summary = stringResource(R.string.about_app_desc),
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_version_title),
                        summary = "$cleanAppVer (${BuildConfig.VERSION_CODE}) | Core $cleanCoreVer",
                    )
                    val vkVerVal = gfxTelemetry.vulkanDeviceApi.ifBlank { gfxTelemetry.vulkanInstanceApi }.ifBlank { "1.1" }
                    val vkApiDiag = if (vkSupported) {
                        stringResource(R.string.vid_min_vk_fmt, vkVerVal)
                    } else {
                        stringResource(R.string.vid_vk_not_supported)
                    }
                    val glesApiDiag = stringResource(R.string.vid_min_gles_fmt, gfxTelemetry.glesVersion)
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_device_info_title),
                        summary = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) | ${GbcaPrefs.detectedPrimaryAbi} | ${GbcaPrefs.detectedTotalRamMb} MB | $glesApiDiag | $vkApiDiag",
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_copy_diagnostics),
                        summary = stringResource(R.string.about_copy_diagnostics_sub),
                        onClick = {
                            val diag = buildString {
                                appendLine("App: STORM N64 $cleanAppVer (${BuildConfig.VERSION_CODE})")
                                appendLine("Core: $cleanCoreVer")
                                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
                                appendLine("ABI: ${GbcaPrefs.detectedPrimaryAbi}, RAM: ${GbcaPrefs.detectedTotalRamMb} MB")
                                appendLine("GPU: ${vkGpuName.ifBlank { "Unknown" }}")
                                appendLine("OpenGL: ${gfxTelemetry.glesVersion} (min 3.0), Vulkan: $vkApiDiag")
                                appendLine("Renderer: ${if (cfg.graphicsBackend == 1 && vkSupported) "Vulkan" else "OpenGL"}, Librashader: $librashaderReady")
                            }.trim()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("STORM N64 Diagnostics", diag))
                            Toast.makeText(context, context.getString(R.string.about_diagnostics_copied), Toast.LENGTH_SHORT).show()
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_github_title),
                        summary = "github.com/ReiKatari/STORM_N64",
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ReiKatari/STORM_N64")))
                            }
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_sgw_title),
                        summary = stringResource(R.string.about_sgw_sub),
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://stormgamesworld.ru/programs?repo=STORM_N64")))
                            }
                        },
                    )
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_privacy_policy),
                        summary = stringResource(R.string.about_privacy_policy_sub),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/ReiKatari/STORM_N64/blob/main/PRIVACY_POLICY.md"),
                                    ),
                                )
                            }
                        },
                    )

                    // 2. UPDATES section (matching pref_about.xml category_updates)
                    StormDsPreferenceCategory(stringResource(R.string.pref_cat_updates))
                    val updateSourceLabel = when (cfg.updateSourcePref) {
                        "storm" -> "STORM GAMES WORLD"
                        "github" -> stringResource(R.string.update_source_github)
                        else -> stringResource(R.string.update_source_auto)
                    }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.check_updates),
                        summary = updateStatus ?: stringResource(R.string.check_updates_summary),
                        icon = Icons.Filled.Refresh,
                        onClick = { runManualUpdateCheck() },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.auto_check_updates),
                        summary = stringResource(R.string.auto_check_updates_summary),
                        checked = cfg.autoCheckUpdates,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(autoCheckUpdates = c) } },
                    )
                    if (cfg.autoCheckUpdates) {
                        StormDsPreferenceCard(
                            title = stringResource(R.string.update_channel_title),
                            summary = stringResource(if (cfg.updateChannel == "beta") R.string.update_channel_beta else R.string.update_channel_stable),
                            onClick = { activeChoiceDialog = SettingsChoiceKind.UPDATE_CHANNEL },
                        )
                    }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.update_source_default),
                        summary = updateSourceLabel,
                        onClick = { activeChoiceDialog = SettingsChoiceKind.UPDATE_SOURCE },
                    )
                    StormDsSwitchPreferenceCard(
                        title = stringResource(R.string.auto_check_game_updates),
                        summary = stringResource(R.string.auto_check_game_updates_sub),
                        checked = cfg.autoCheckGameUpdates,
                        onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(autoCheckGameUpdates = c) } },
                    )

                    // 3. CREDITS section (matching pref_about.xml credits category)
                    StormDsPreferenceCategory(stringResource(R.string.about_cat_credits))
                    val creditsList = listOf(
                        "STORM CORE" to "MPL-2.0 / MIT / GPL-2.0+ - Unified NES, Famicom, FDS, Dendy, Vs. System, PlayChoice-10 & NESmaker core",
                        "rcheevos" to "MIT - RetroAchievements runtime & memory evaluation",
                        "Oboe" to "Apache-2.0 - Low-latency Android C++ audio engine",
                        "librashader" to "MPL-2.0/GPL-3.0 - RetroArch .slangp shader runtime",
                        "Coil" to "Apache-2.0 - Asynchronous box art image loading",
                        "Jetpack Compose" to "Apache-2.0 - Declarative Material UI toolkit",
                    )
                    creditsList.forEach { (libName, desc) ->
                        StormDsPreferenceCard(
                            title = libName,
                            summary = desc,
                        )
                    }
                    StormDsPreferenceCard(
                        title = stringResource(R.string.about_third_party_licenses),
                        summary = stringResource(R.string.about_third_party_licenses_sub),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://github.com/ReiKatari/STORM_N64/blob/main/THIRD_PARTY_LICENSES.md"),
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }

        // STORM DS Identical Bottom-Centered Circular Back Button Footer (NO divider above it)
        StormBottomBackBar(
            onBack = handleBack,
            backgroundColor = colors.bg,
            showDivider = false,
            applyNavigationBarPadding = true,
        )
    }

    if (searchOpen) {
        SettingsSearchModalDialog(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            entries = searchIndex,
            onSelectEntry = { entry ->
                currentPageName = entry.page.name
                searchOpen = false
                searchQuery = ""
            },
            onDismiss = {
                searchOpen = false
                searchQuery = ""
            },
        )
    }

    skinDialogSystem?.let { sys ->
        ConsoleSkinPickerDialog(initialSystem = sys, onDismiss = { skinDialogSystem = null })
    }

    bezelDialogSystem?.let { sys ->
        BezelPickerDialog(
            initialSystem = sys,
            onDismiss = { bezelDialogSystem = null },
            onImportCustomPng = onImportBezel,
        )
    }

    overlayDialogSystem?.let { sys ->
        OverlayPickerDialog(initialSystem = sys, onDismiss = { overlayDialogSystem = null })
    }

    if (showVulkanDriverSheet) {
        VulkanDriverManagerSheet(onDismiss = { showVulkanDriverSheet = false })
    }

    activeChoiceDialog?.let { kind ->
        SettingsChoiceDialogHost(
            kind = kind,
            cfg = cfg,
            vkSupported = vkSupported,
            shaderTabSystem = shaderTabSystem,
            shaderPresets = shaderPresets,
            controlsTabSystem = controlsTabSystem,
            onShaderSystemChange = { shaderTabSystem = it },
            onControlsSystemChange = { controlsTabSystemName = it.name },
            onDismiss = { activeChoiceDialog = null },
        )
    }

    if (showResetAllConfirm) {
        StormDsCompactConfirmDialog(
            onDismiss = { showResetAllConfirm = false },
            onConfirm = {
                GbcaPrefs.resetAllSettings()
                showResetAllConfirm = false
                Toast.makeText(context, context.getString(R.string.reset_all_done), Toast.LENGTH_SHORT).show()
            },
            title = stringResource(R.string.reset_all_settings),
            message = stringResource(R.string.reset_all_settings_confirm),
            icon = Icons.Filled.RestartAlt,
            iconTint = colors.red,
            cancelLabel = stringResource(R.string.cancel),
            confirmLabel = stringResource(R.string.confirm),
            confirmColor = colors.red,
        )
    }

    val hostActivity = remember(context) { context.findComponentActivity() }
    val showProgModal = activeProgressVersion != null &&
        !sessionBackgrounded &&
        sessionDownloadState !is UpdateDownloadState.Idle

    if (showProgModal) {
        StormUpdateProgressDialog(
            version = activeProgressVersion ?: foundUpdate?.primary?.version.orEmpty(),
            downloadState = sessionDownloadState,
            onMoveToBackground = { StormUpdateSession.moveToBackground() },
            onCancelDownload = {
                StormUpdateSession.cancelDownload()
                activeProgressVersion = null
            },
            onInstallApk = { apk ->
                val act = hostActivity
                if (act != null) {
                    StormUpdateMirrorClient.installApkWithPermissionCheck(act, apk)
                } else {
                    StormUpdateMirrorClient.installApk(context, apk)
                }
            },
        )
    } else {
        foundUpdate?.let { res ->
            StormUpdateDialog(
                release = res.primary,
                stormRelease = res.stormRelease,
                githubRelease = res.githubRelease,
                preferredSource = cfg.updateSourcePref,
                downloadState = sessionDownloadState,
                onStartDownload = { selectedRel ->
                    activeProgressVersion = selectedRel.version
                    foundUpdate = null
                    StormUpdateSession.startDownload(context, res, selectedRel)
                },
                onInstallApk = { apk ->
                    val act = hostActivity
                    if (act != null) {
                        StormUpdateMirrorClient.installApkWithPermissionCheck(act, apk)
                    } else {
                        StormUpdateMirrorClient.installApk(context, apk)
                    }
                },
                onSkipVersion = {
                    GbcaPrefs.setSkippedUpdateVersion(res.primary.version)
                    foundUpdate = null
                },
                onDismiss = { foundUpdate = null },
            )
        }
    }

    updateInfoDialog?.let { (infoMode, infoMsg) ->
        StormUpdateInfoDialog(
            mode = infoMode,
            message = infoMsg,
            onRetry = if (infoMode == StormUpdateInfoMode.ERROR) runManualUpdateCheck else null,
            onDismiss = { updateInfoDialog = null },
        )
    }
}

@Composable
private fun SettingsChoiceDialogHost(
    kind: SettingsChoiceKind,
    cfg: com.stormn64.emulator.model.GbcaCoreConfig,
    vkSupported: Boolean,
    shaderTabSystem: ConsoleSystem,
    shaderPresets: List<RetroArchShaderPreset>,
    controlsTabSystem: ConsoleSystem,
    onShaderSystemChange: (ConsoleSystem) -> Unit,
    onControlsSystemChange: (ConsoleSystem) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    if (kind == SettingsChoiceKind.OPTIMIZATION_PROFILE) {
        val activeOpt = GbcaPrefs.getEffectiveOptimizationProfile()
        val optChoices = listOf(
            Triple(NativeCore.OPT_LITE, R.string.opt_lite, R.string.opt_lite_desc),
            Triple(NativeCore.OPT_BALANCED, R.string.opt_balanced, R.string.opt_balanced_desc),
            Triple(NativeCore.OPT_PERFORMANCE, R.string.opt_performance, R.string.opt_performance_desc),
            Triple(NativeCore.OPT_HIGH_ACCURACY, R.string.opt_accuracy, R.string.opt_accuracy_desc),
        )
        val selIdx = optChoices.indexOfFirst { it.first == activeOpt }.coerceAtLeast(1)
        val opts = optChoices.map { (_, labelRes, descRes) ->
            StormChoiceOption(
                title = stringResource(labelRes),
                subtitle = stringResource(descRes),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.opt_profile_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Memory,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = optChoices.getOrElse(idx) { optChoices[1] }.first
                if (chosen == NativeCore.OPT_PERFORMANCE) {
                    applyMaxPerformanceProfile()
                } else {
                    GbcaPrefs.updateCoreConfig { c ->
                        when (chosen) {
                            NativeCore.OPT_LITE -> c.copy(
                                optimizationProfile = chosen,
                                rewindBufferMb = 4,
                                rewindInterval = 2,
                                runAheadFrames = 0,
                                audioInterpMode = NativeCore.INTERP_NEAREST,
                                resolutionScale = 1,
                            )
                            NativeCore.OPT_BALANCED -> c.copy(
                                optimizationProfile = chosen,
                                rewindBufferMb = 16,
                                rewindInterval = 1,
                                audioInterpMode = NativeCore.INTERP_LINEAR,
                            )
                            else -> c.copy(
                                optimizationProfile = chosen,
                                rewindBufferMb = 24,
                                rewindInterval = 1,
                                audioInterpMode = NativeCore.INTERP_HERMITE,
                            )
                        }
                    }
                }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.SHADER_SYSTEM) {
        val systems = ConsoleSystem.entries
        val selIdx = systems.indexOf(shaderTabSystem).coerceAtLeast(0)
        val opts = systems.map { sys -> StormChoiceOption(title = sys.label) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_shader_system),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> systems.getOrNull(idx)?.let(onShaderSystemChange) },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.SHADER_PRESET) {
        StormShaderGalleryDialog(
            initialSystem = shaderTabSystem,
            showSystemTabs = true,
            initialCategory = ShaderGalleryCategory.ALL,
            onApplied = { _, _, _ -> onDismiss() },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.CONTROLS_SYSTEM) {
        val systems = ConsoleSystem.entries
        val selIdx = systems.indexOf(controlsTabSystem).coerceAtLeast(0)
        val opts = systems.map { sys -> StormChoiceOption(title = sys.label) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.ctrl_select_console),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Gamepad,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> systems.getOrNull(idx)?.let(onControlsSystemChange) },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.STORM_COMPILER_MODE) {
        val modes = listOf(
            Triple(NativeCore.COMPILER_AUTO, R.string.storm_compiler_mode_auto, R.string.storm_compiler_mode_auto_desc),
            Triple(NativeCore.COMPILER_LOW_LATENCY, R.string.storm_compiler_mode_low_latency, R.string.storm_compiler_mode_low_latency_desc),
            Triple(NativeCore.COMPILER_BALANCED, R.string.storm_compiler_mode_balanced, R.string.storm_compiler_mode_balanced_desc),
            Triple(NativeCore.COMPILER_PERFORMANCE, R.string.storm_compiler_mode_performance, R.string.storm_compiler_mode_performance_desc),
            Triple(NativeCore.COMPILER_MAXIMUM, R.string.storm_compiler_mode_maximum, R.string.storm_compiler_mode_maximum_desc),
            Triple(NativeCore.COMPILER_ACCURACY, R.string.storm_compiler_mode_accuracy, R.string.storm_compiler_mode_accuracy_desc),
        )
        val selIdx = modes.indexOfFirst { it.first == cfg.stormCompilerMode }.let { if (it >= 0) it else 0 }
        val opts = modes.map { (_, resId, descRes) ->
            StormChoiceOption(
                title = stringResource(resId),
                subtitle = stringResource(descRes),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.storm_compiler_mode_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = modes.getOrElse(idx) { modes[0] }.first
                GbcaPrefs.updateCoreConfig {
                    it.copy(
                        enableStormCompiler = true,
                        stormCompilerMode = chosen,
                    )
                }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.COLOR_CORRECTION) {
        val ccModes = listOf(
            Triple(NativeCore.CC_DISABLED, R.string.cc_off, R.string.cc_off_desc),
            Triple(NativeCore.CC_CORRECT_CURVES, R.string.cc_curves, R.string.cc_curves_desc),
            Triple(NativeCore.CC_MODERN_BALANCED, R.string.cc_modern_balanced, R.string.cc_modern_balanced_desc),
            Triple(NativeCore.CC_MODERN_BOOST, R.string.cc_modern_boost, R.string.cc_modern_boost_desc),
            Triple(NativeCore.CC_REDUCE_CONTRAST, R.string.cc_reduce_contrast, R.string.cc_reduce_contrast_desc),
            Triple(NativeCore.CC_LOW_CONTRAST, R.string.cc_low_contrast, R.string.cc_low_contrast_desc),
            Triple(NativeCore.CC_MODERN_ACCURATE, R.string.cc_modern_accurate, R.string.cc_modern_accurate_desc),
        )
        val selIdx = ccModes.indexOfFirst { it.first == cfg.colorCorrectionMode }.coerceAtLeast(0)
        val opts = ccModes.map { (_, resId, descRes) ->
            StormChoiceOption(
                title = stringResource(resId),
                subtitle = stringResource(descRes),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_color_correction_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Palette,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = ccModes.getOrElse(idx) { ccModes[0] }.first
                GbcaPrefs.updateCoreConfig { it.copy(colorCorrectionMode = chosen) }
            },
            onDismiss = onDismiss,
        )
    }



    if (kind == SettingsChoiceKind.NES_REGION) {
        val regions = listOf(
            NativeCore.REGION_AUTO to R.string.auto,
            NativeCore.REGION_NTSC to R.string.nes_region_ntsc,
            NativeCore.REGION_PAL to R.string.nes_region_pal,
        )
        val selIdx = regions.indexOfFirst { it.first == cfg.regionMode }.coerceAtLeast(0)
        val opts = regions.map { (_, resId) -> StormChoiceOption(title = stringResource(resId)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.nes_region_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Memory,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = regions.getOrElse(idx) { regions[0] }.first
                GbcaPrefs.updateCoreConfig { it.copy(regionMode = chosen) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.FRAME_SKIP) {
        val values = listOf(0, 1, 2, 3, 4)
        val selIdx = cfg.frameSkip.coerceIn(0, 4)
        val opts = values.map { fs ->
            StormChoiceOption(title = if (fs == 0) stringResource(R.string.off_label) else "$fs")
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_frame_skip),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GbcaPrefs.updateCoreConfig { it.copy(frameSkip = values.getOrElse(idx) { 0 }) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.RUN_AHEAD) {
        val values = listOf(0, 1, 2)
        val selIdx = cfg.runAheadFrames.coerceIn(0, 2)
        val opts = values.map { ra ->
            StormChoiceOption(
                title = if (ra == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, ra),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.sys_run_ahead),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GbcaPrefs.updateCoreConfig { it.copy(runAheadFrames = values.getOrElse(idx) { 0 }) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.RESOLUTION_SCALE) {
        val scales = listOf(
            1 to "240x160",
            2 to "480x320",
            3 to "720x480",
            4 to "960x640",
        )
        val selIdx = (cfg.resolutionScale - 1).coerceIn(0, 3)
        val opts = scales.map { (s, dims) ->
            StormChoiceOption(title = stringResource(R.string.vid_scale_native_res_fmt, s, dims))
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_scale),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.AspectRatio,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GbcaPrefs.updateCoreConfig { it.copy(resolutionScale = scales.getOrElse(idx) { 1 to "240x160" }.first) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.ASPECT_MODE) {
        val selIdx = cfg.aspectMode.coerceIn(0, 2)
        val opts = listOf(
            StormChoiceOption(
                title = stringResource(R.string.vid_aspect_orig),
                subtitle = stringResource(R.string.vid_aspect_orig_desc),
            ),
            StormChoiceOption(
                title = stringResource(R.string.vid_aspect_int),
                subtitle = stringResource(R.string.vid_aspect_int_desc),
            ),
            StormChoiceOption(
                title = stringResource(R.string.vid_aspect_full),
                subtitle = stringResource(R.string.vid_aspect_full_desc),
            ),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_aspect),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.AspectRatio,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                GbcaPrefs.updateCoreConfig { it.copy(aspectMode = idx.coerceIn(0, 2)) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.AUDIO_HIGHPASS) {
        val hpModes = listOf(
            Triple(NativeCore.HIGHPASS_OFF, R.string.off_label, R.string.aud_hp_off_desc),
            Triple(NativeCore.HIGHPASS_ACCURATE, R.string.aud_hp_accurate, R.string.aud_hp_accurate_desc),
            Triple(NativeCore.HIGHPASS_REMOVE_DC, R.string.aud_hp_dc, R.string.aud_hp_dc_desc),
        )
        val selIdx = hpModes.indexOfFirst { it.first == cfg.audioHighpassMode }.let { if (it >= 0) it else 0 }
        val opts = hpModes.map { (_, resId, descRes) ->
            StormChoiceOption(
                title = stringResource(resId),
                subtitle = stringResource(descRes),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.aud_highpass),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GraphicEq,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = hpModes.getOrElse(idx) { hpModes.first() }.first
                GbcaPrefs.updateCoreConfig { it.copy(audioHighpassMode = chosen) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.RENDERER) {
        val selIdx = if (cfg.graphicsBackend == 1 && vkSupported) 1 else 0
        val opts = listOf(
            StormChoiceOption(
                title = "OpenGL",
                subtitle = stringResource(R.string.renderer_opengl_desc),
                enabled = true,
            ),
            StormChoiceOption(
                title = "Vulkan",
                subtitle = stringResource(R.string.renderer_vulkan_desc),
                enabled = vkSupported,
            ),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_renderer_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tv,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GbcaPrefs.updateCoreConfig { it.copy(graphicsBackend = idx) } },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.FSR_QUALITY) {
        val selIdx = cfg.fsrQualityMode.coerceIn(0, 5)
        val opts = listOf(
            StormChoiceOption(
                title = stringResource(R.string.vid_fsr_q_native),
                subtitle = stringResource(R.string.vid_fsr_q_native_desc),
            ),
            StormChoiceOption(
                title = stringResource(R.string.vid_fsr_q_super),
                subtitle = stringResource(R.string.vid_fsr_q_super_desc),
            ),
            StormChoiceOption(
                title = stringResource(R.string.vid_fsr_q_quality),
                subtitle = stringResource(R.string.vid_fsr_q_quality_desc),
            ),
            StormChoiceOption(
                title = stringResource(R.string.vid_fsr_q_balanced),
                subtitle = stringResource(R.string.vid_fsr_q_balanced_desc),
            ),
            StormChoiceOption(
                title = stringResource(R.string.vid_fsr_q_performance),
                subtitle = stringResource(R.string.vid_fsr_q_performance_desc),
            ),
            StormChoiceOption(
                title = stringResource(R.string.vid_fsr_q_ultra_perf),
                subtitle = stringResource(R.string.vid_fsr_q_ultra_perf_desc),
            ),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_fsr_quality),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GbcaPrefs.updateCoreConfig { it.copy(fsrQualityMode = idx) } },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.DEPTH3D_MODE) {
        val selIdx = cfg.depth3dMode.coerceIn(0, 3)
        val opts = listOf(
            StormChoiceOption(
                title = stringResource(R.string.vid_depth3d_mode_off),
                subtitle = stringResource(R.string.vid_depth3d_mode_off_desc),
            ),
            StormChoiceOption(
                title = stringResource(R.string.vid_depth3d_mode_gyro),
                subtitle = stringResource(R.string.vid_depth3d_mode_gyro_desc),
            ),
            StormChoiceOption(
                title = stringResource(R.string.vid_depth3d_mode_anaglyph),
                subtitle = stringResource(R.string.vid_depth3d_mode_anaglyph_desc),
            ),
            StormChoiceOption(
                title = stringResource(R.string.vid_depth3d_mode_sbs),
                subtitle = stringResource(R.string.vid_depth3d_mode_sbs_desc),
            ),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_mode_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GbcaPrefs.updateCoreConfig { it.copy(depth3dMode = idx) } },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.DEPTH3D_STRENGTH) {
        val strengths = listOf(25, 50, 75, 100)
        val selIdx = strengths.indexOf(cfg.depth3dStrength).let { if (it >= 0) it else 1 }
        val opts = strengths.map { pct -> StormChoiceOption(title = "$pct%") }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_strength_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = strengths.getOrElse(idx) { 50 }
                GbcaPrefs.updateCoreConfig { it.copy(depth3dStrength = chosen) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.VIDEO_FILTER) {
        StormShaderGalleryDialog(
            initialSystem = shaderTabSystem,
            showSystemTabs = true,
            initialCategory = ShaderGalleryCategory.BUILTIN,
            onApplied = { _, filterId, slangpPath ->
                if (slangpPath.isBlank()) {
                    GbcaPrefs.updateCoreConfig { it.copy(videoFilter = filterId) }
                    ConsoleSystem.entries.forEach { sys ->
                        GbcaPrefs.updateOverlayProfile(sys) { it.copy(shaderOverlay = filterId, retroArchShaderPath = "") }
                    }
                    runCatching { NativeCore.nativeSetRetroArchShader("") }
                }
                onDismiss()
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.UPSCALER) {
        val upscalers = listOf(
            Triple(NativeCore.UPSCALE_NONE, R.string.upscaler_nearest, R.string.upscaler_nearest_desc),
            Triple(NativeCore.UPSCALE_XBRZ, R.string.upscaler_xbrz, R.string.upscaler_xbrz_desc),
            Triple(NativeCore.UPSCALE_SCALE_EPX, R.string.upscaler_scale2x, R.string.upscaler_scale2x_desc),
            Triple(NativeCore.UPSCALE_MMPX, R.string.upscaler_mmpx, R.string.upscaler_mmpx_desc),
            Triple(NativeCore.UPSCALE_LCD_HD, R.string.upscaler_lcd_hd, R.string.upscaler_lcd_hd_desc),
            Triple(NativeCore.UPSCALE_CRT_HD, R.string.upscaler_crt_hd, R.string.upscaler_crt_hd_desc),
        )
        val selIdx = upscalers.indexOfFirst { it.first == cfg.upscaleMode }.coerceAtLeast(0)
        val opts = upscalers.map { (_, resId, descRes) ->
            StormChoiceOption(
                title = stringResource(resId),
                subtitle = stringResource(descRes),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_upscaler),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val id = upscalers.getOrElse(idx) { upscalers.first() }.first
                GbcaPrefs.updateCoreConfig {
                    val sc = if (id != NativeCore.UPSCALE_NONE && it.resolutionScale < 2) 2 else it.resolutionScale
                    it.copy(upscaleMode = id, resolutionScale = sc)
                }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.AUDIO_LATENCY) {
        val latencies = listOf(24, 48, 64, 96)
        val selIdx = latencies.indexOf(cfg.audioLatencyMs).let { if (it >= 0) it else 1 }
        val opts = latencies.map { ms -> StormChoiceOption(title = stringResource(R.string.aud_latency_ms_fmt, ms)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.aud_latency_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.GraphicEq,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = latencies.getOrElse(idx) { 48 }
                GbcaPrefs.updateCoreConfig { it.copy(audioLatencyMs = chosen) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.AUDIO_INTERP) {
        val interps = listOf(
            Triple(NativeCore.INTERP_NEAREST, R.string.aud_interp_nearest, R.string.aud_interp_nearest_desc),
            Triple(NativeCore.INTERP_LINEAR, R.string.aud_interp_linear, R.string.aud_interp_linear_desc),
            Triple(NativeCore.INTERP_HERMITE, R.string.aud_interp_hermite, R.string.aud_interp_hermite_desc),
        )
        val selIdx = interps.indexOfFirst { it.first == cfg.audioInterpMode }.coerceAtLeast(1)
        val opts = interps.map { (_, resId, descRes) ->
            StormChoiceOption(
                title = stringResource(resId),
                subtitle = stringResource(descRes),
            )
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.aud_interp_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Tune,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = interps.getOrElse(idx) { interps[1] }.first
                GbcaPrefs.updateCoreConfig { it.copy(audioInterpMode = chosen) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.RIGHT_STICK_MAPPING) {
        val ov = GbcaPrefs.getOverlayProfile(controlsTabSystem)
        val curMap = com.stormn64.emulator.model.RightStickMapping.fromKey(ov.rightStickMapping)
        val mapChoices = listOf(
            com.stormn64.emulator.model.RightStickMapping.AB_LR to R.string.rstick_map_ab_lr,
            com.stormn64.emulator.model.RightStickMapping.DPAD to R.string.rstick_map_dpad,
            com.stormn64.emulator.model.RightStickMapping.TURBO_AB to R.string.rstick_map_turbo,
            com.stormn64.emulator.model.RightStickMapping.HOTKEYS to R.string.rstick_map_hotkeys,
        )
        val selIdx = mapChoices.indexOfFirst { it.first == curMap }.coerceAtLeast(0)
        val opts = mapChoices.map { (_, resId) -> StormChoiceOption(title = stringResource(resId)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.overlay_right_stick_mapping),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Gamepad,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = mapChoices.getOrElse(idx) { mapChoices.first() }.first
                GbcaPrefs.updateOverlayProfile(controlsTabSystem) { it.copy(rightStickMapping = chosen.key) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.PERIODIC_SAVE) {
        val intervals = listOf(0, 1, 5, 10)
        val selIdx = intervals.indexOf(cfg.periodicAutoSaveMin).coerceAtLeast(0)
        val opts = intervals.map { m ->
            val label = if (m == 0) stringResource(R.string.off_label) else stringResource(R.string.save_periodic_min_fmt, m)
            StormChoiceOption(title = label)
        }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.save_periodic_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Save,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = intervals.getOrElse(idx) { 0 }
                GbcaPrefs.updateCoreConfig { it.copy(periodicAutoSaveMin = chosen) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.CARD_STYLE) {
        val styles = listOf(
            "3d_boxart" to R.string.card_style_3d,
            "glassmorphism" to R.string.card_style_glass,
            "flat_minimal" to R.string.card_style_minimal,
        )
        val selIdx = styles.indexOfFirst { it.first == AppThemeManager.cardStyleState.value }.coerceAtLeast(1)
        val opts = styles.map { (_, resId) -> StormChoiceOption(title = stringResource(resId)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.card_style_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Palette,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = styles.getOrElse(idx) { styles[1] }.first
                AppThemeManager.updateCardStyle(context, chosen)
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.DISPLAY_NAME) {
        val selIdx = cfg.romDisplayNameMode.coerceIn(0, 1)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.display_name_file)),
            StormChoiceOption(title = stringResource(R.string.display_name_header)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.display_name_mode),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Folder,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GbcaPrefs.updateCoreConfig { it.copy(romDisplayNameMode = idx) } },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.THEME) {
        val themes = Theme.entries
        val selIdx = themes.indexOf(AppThemeManager.themeState.value).coerceAtLeast(0)
        val opts = themes.map { t -> StormChoiceOption(title = themeOptionLabel(t)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.themes_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Palette,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                themes.getOrNull(idx)?.let { AppThemeManager.updateTheme(context, it) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.ACCENT) {
        val selIdx = ACCENT_PRESETS.indexOfFirst { it.key == AppThemeManager.accentColorState.value }.coerceAtLeast(0)
        StormSettingsChoiceDialog(
            title = stringResource(R.string.accents_title),
            subtitle = ACCENT_PRESETS[selIdx].localizedLabel(),
            icon = Icons.Filled.Palette,
            options = ACCENT_PRESETS.map { preset ->
                StormChoiceOption(
                    title = preset.localizedLabel(),
                    swatchColor = preset.previewColor,
                )
            },
            selectedIndex = selIdx,
            onSelect = { idx ->
                ACCENT_PRESETS.getOrNull(idx)?.let { AppThemeManager.updateAccent(context, it.key) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.LANGUAGE) {
        val langs = listOf(
            "system" to "\uD83C\uDF10 ${stringResource(R.string.language_system)}",
            "en" to "\uD83C\uDDFA\uD83C\uDDF8 English",
            "ru" to "\uD83C\uDDF7\uD83C\uDDFA Русский",
            "de" to "\uD83C\uDDE9\uD83C\uDDEA Deutsch",
            "fr" to "\uD83C\uDDEB\uD83C\uDDF7 Français",
            "es" to "\uD83C\uDDEA\uD83C\uDDF8 Español",
            "it" to "\uD83C\uDDEE\uD83C\uDDF9 Italiano",
            "pt-BR" to "\uD83C\uDDE7\uD83C\uDDF7 Português (BR)",
            "id" to "\uD83C\uDDEE\uD83C\uDDE9 Bahasa Indonesia",
            "ja" to "\uD83C\uDDEF\uD83C\uDDF5 日本語",
            "zh-Hans" to "\uD83C\uDDE8\uD83C\uDDF3 简体中文",
            "ko" to "\uD83C\uDDF0\uD83C\uDDF7 한국어",
            "hi" to "\uD83C\uDDEE\uD83C\uDDF3 हिन्दी",
        )
        val selIdx = langs.indexOfFirst { it.first == cfg.appLanguage }.coerceAtLeast(0)
        val opts = langs.map { (_, label) -> StormChoiceOption(title = label) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.language_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Language,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val tag = langs.getOrElse(idx) { langs.first() }.first
                GbcaPrefs.updateCoreConfig { it.copy(appLanguage = tag) }
                GbcaPrefs.applyAppLanguage(tag)
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.ORIENTATION) {
        val optsList = listOf(
            AppOrientation.AUTO to R.string.app_orientation_auto,
            AppOrientation.PORTRAIT to R.string.app_orientation_portrait,
            AppOrientation.LANDSCAPE to R.string.app_orientation_landscape,
        )
        val cur = AppOrientation.fromPrefValue(cfg.appOrientation)
        val selIdx = optsList.indexOfFirst { it.first == cur }.coerceAtLeast(0)
        val opts = optsList.map { (_, resId) -> StormChoiceOption(title = stringResource(resId)) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.app_orientation_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.AspectRatio,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                optsList.getOrNull(idx)?.first?.let { AppOrientationManager.applyAll(it) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.FPS_POSITION) {
        val selIdx = cfg.fpsCounterPosition.coerceIn(0, 3)
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.fps_pos_top_left)),
            StormChoiceOption(title = stringResource(R.string.fps_pos_top_right)),
            StormChoiceOption(title = stringResource(R.string.fps_pos_bottom_left)),
            StormChoiceOption(title = stringResource(R.string.fps_pos_bottom_right)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.fps_position_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.Speed,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx -> GbcaPrefs.updateCoreConfig { it.copy(fpsCounterPosition = idx) } },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.UPDATE_CHANNEL) {
        val selIdx = if (cfg.updateChannel == "beta") 1 else 0
        val opts = listOf(
            StormChoiceOption(title = stringResource(R.string.update_channel_stable)),
            StormChoiceOption(title = stringResource(R.string.update_channel_beta)),
        )
        StormSettingsChoiceDialog(
            title = stringResource(R.string.update_channel_title),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.SystemUpdate,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val ch = if (idx == 1) "beta" else "stable"
                GbcaPrefs.updateCoreConfig { it.copy(updateChannel = ch) }
            },
            onDismiss = onDismiss,
        )
    }

    if (kind == SettingsChoiceKind.UPDATE_SOURCE) {
        val sources = listOf(
            "auto" to stringResource(R.string.update_source_auto),
            "storm" to "STORM GAMES WORLD",
            "github" to stringResource(R.string.update_source_github),
        )
        val selIdx = sources.indexOfFirst { it.first == cfg.updateSourcePref }.coerceAtLeast(0)
        val opts = sources.map { (_, label) -> StormChoiceOption(title = label) }
        StormSettingsChoiceDialog(
            title = stringResource(R.string.update_source_default),
            subtitle = opts[selIdx].title,
            icon = Icons.Filled.SystemUpdate,
            options = opts,
            selectedIndex = selIdx,
            onSelect = { idx ->
                val chosen = sources.getOrElse(idx) { sources.first() }.first
                GbcaPrefs.updateCoreConfig { it.copy(updateSourcePref = chosen) }
            },
            onDismiss = onDismiss,
        )
    }

}

@Composable
private fun themeOptionLabel(theme: Theme): String = stringResource(
    when (theme) {
        Theme.STORM_NIGHT -> R.string.theme_opt_night
        Theme.STORM_DAY -> R.string.theme_opt_day
        Theme.MIDNIGHT -> R.string.theme_opt_midnight
        Theme.CYBERPUNK -> R.string.theme_opt_cyberpunk
        Theme.GOTHIC -> R.string.theme_opt_gothic
        Theme.MATRIX -> R.string.theme_opt_matrix
        Theme.SOLAR -> R.string.theme_opt_solar
        Theme.SAKURA -> R.string.theme_opt_sakura
        Theme.CLASSIC_OLED -> R.string.theme_opt_classic_oled
        Theme.SYSTEM -> R.string.theme_sub_system
    },
)

@Composable
private fun SettingsSearchModalDialog(
    query: String,
    onQueryChange: (String) -> Unit,
    entries: List<SettingsSearchEntry>,
    onSelectEntry: (SettingsSearchEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val focusRequester = remember { FocusRequester() }
    val trimmed = query.trim()
    val filtered = remember(trimmed, entries) {
        if (trimmed.isEmpty()) {
            entries
        } else {
            entries.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.summary.contains(trimmed, ignoreCase = true) ||
                    it.categoryTitle.contains(trimmed, ignoreCase = true)
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.settings_search_title),
        subtitle = stringResource(R.string.settings_search_results_count, filtered.size),
        icon = Icons.Filled.Search,
        maxWidth = 760.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_search_title),
                            color = colors.text3,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.sp,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(colors.green),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }
                if (query.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear),
                        tint = colors.text2,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onQueryChange("") },
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                filtered.forEach { entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable { onSelectEntry(entry) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (entry.summary.isNotBlank()) "${entry.categoryTitle} \u2022 ${entry.summary}" else entry.categoryTitle,
                                color = colors.text2,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun actionLabelRes(action: PhysicalAction): Int = when (action) {
    PhysicalAction.UP -> R.string.key_up
    PhysicalAction.DOWN -> R.string.key_down
    PhysicalAction.LEFT -> R.string.key_left
    PhysicalAction.RIGHT -> R.string.key_right
    PhysicalAction.A -> R.string.key_a
    PhysicalAction.B -> R.string.key_b
    PhysicalAction.START -> R.string.key_start
    PhysicalAction.Z, PhysicalAction.L, PhysicalAction.R,
    PhysicalAction.C_UP, PhysicalAction.C_DOWN, PhysicalAction.C_LEFT, PhysicalAction.C_RIGHT -> R.string.ctrl_gamepad
    PhysicalAction.TURBO_A -> R.string.action_turbo_a
    PhysicalAction.TURBO_B -> R.string.action_turbo_b
    PhysicalAction.DD_FLIP -> R.string.action_dd_flip
    PhysicalAction.DD_EJECT -> R.string.action_dd_eject
    PhysicalAction.ALECK_COIN -> R.string.action_coin
    PhysicalAction.ALECK_TEST -> R.string.action_aleck_test
    PhysicalAction.ALECK_SERVICE -> R.string.action_aleck_service
    PhysicalAction.FAST_FORWARD -> R.string.key_ff
    PhysicalAction.REWIND -> R.string.key_rewind
    PhysicalAction.QUICK_SAVE -> R.string.key_qsave
    PhysicalAction.QUICK_LOAD -> R.string.key_qload
    PhysicalAction.POWER -> R.string.key_power
    PhysicalAction.HOLD_FAST_FORWARD -> R.string.hotkey_hold_fast_forward
    PhysicalAction.SLOW_MOTION -> R.string.hotkey_slow_motion
    PhysicalAction.FRAME_ADVANCE -> R.string.hotkey_frame_advance
    PhysicalAction.SAVE_SLOT_PREV -> R.string.hotkey_slot_prev
    PhysicalAction.SAVE_SLOT_NEXT -> R.string.hotkey_slot_next
    PhysicalAction.TAKE_SCREENSHOT -> R.string.hotkey_screenshot
    PhysicalAction.OPEN_MENU, PhysicalAction.PAUSE_TOGGLE -> R.string.hotkey_open_menu
    PhysicalAction.TOGGLE_SOFT_INPUT -> R.string.hotkey_toggle_touch
    PhysicalAction.SCREEN_VIEW_LOCK -> R.string.input_lock_screen_view
    PhysicalAction.LOCK_ROTATION -> R.string.hotkey_lock_rotation
    PhysicalAction.CYCLE_LAYOUT -> R.string.hotkey_cycle_layout
    PhysicalAction.RESET_ROM -> R.string.hotkey_reset_rom
}

private fun formatSafFolderLabel(
    uriString: String,
    internalLabel: String,
    sdLabel: String,
): Pair<String, String> {
    val decoded = Uri.decode(uriString)
    val afterTree = decoded.substringAfter("/tree/", decoded).substringBefore("/document/")
    val colonIdx = afterTree.indexOf(':')
    if (colonIdx >= 0) {
        val volume = afterTree.substring(0, colonIdx)
        val relPath = afterTree.substring(colonIdx + 1).trim('/')
        val storageLabel = if (volume.equals("primary", ignoreCase = true)) internalLabel else sdLabel
        if (relPath.isEmpty()) {
            return storageLabel to storageLabel
        }
        val segments = relPath.split('/').filter { it.isNotBlank() }
        val title = segments.lastOrNull() ?: storageLabel
        val fullPath = (listOf(storageLabel) + segments).joinToString(" / ")
        return title to fullPath
    }
    val fallback = afterTree.substringAfterLast('/').ifBlank { decoded }
    return fallback to afterTree
}
