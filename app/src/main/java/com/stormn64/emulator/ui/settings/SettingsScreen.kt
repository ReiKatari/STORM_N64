package com.stormn64.emulator.ui.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.runtime.Composable
import com.stormn64.emulator.ui.theme.stormBlockFocusCycle
import com.stormn64.emulator.ui.theme.rememberStormBlockFocusCycle
import com.stormn64.emulator.ui.theme.TvCalibrationMode
import com.stormn64.emulator.ui.theme.StormTvCalibrationBackgroundLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.Box
import com.stormn64.emulator.ui.common.hasConnectedPhysicalGamepad
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormn64.emulator.BuildConfig
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64BiosEntryStatus
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RetroArchShaderPreset
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.ui.common.LocalIsTvMode
import com.stormn64.emulator.ui.common.StormBottomBackBar
import com.stormn64.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormn64.emulator.ui.common.StormRequestInitialFocus
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.tvOverscanPadding
import com.stormn64.emulator.ui.emulator.overlay.OverlayPickerDialog
import com.stormn64.emulator.ui.emulator.skin.BezelPickerDialog
import com.stormn64.emulator.ui.emulator.skin.ConsoleSkinPickerDialog
import com.stormn64.emulator.ui.emulator.skin.UnifiedSkinBezelDialog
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
import com.stormn64.emulator.vulkandriver.VulkanDriverManagerSheet
import com.stormn64.emulator.vulkandriver.VulkanDriverRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore

@Composable
internal fun SettingsScreen(
    cfg: N64CoreConfig,
    biosStatuses: List<N64BiosEntryStatus>,
    onUpdateConfig: ((N64CoreConfig) -> N64CoreConfig) -> Unit,
    onSyncConfig: () -> Unit,
    onPickBios: (String) -> Unit,
    onResetBios: (String) -> Unit,
    onPickTransferPakRom: () -> Unit,
    onPickTransferPakSave: () -> Unit,
    onClearShaderCache: () -> Unit,
    awaitingAction: PhysicalAction?,
    selectedInputPlayer: Int = 0,
    onSelectInputPlayer: (Int) -> Unit = {},
    shaderTick: Int,
    launchedInGame: Boolean = false,
    onRegisterTabCycler: (((Int) -> Unit) -> Unit)? = null,
    onReturnToGame: () -> Unit = {},
    onCloseActivity: () -> Unit,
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
    val resources = LocalResources.current
    val configuration = LocalConfiguration.current
    val isTabletTwoCol = configuration.screenWidthDp >= 600
    val scope = rememberCoroutineScope()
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
        updateStatus = resources.getString(R.string.update_checking)
        scope.launch {
            when (
                val res = StormUpdateMirrorClient.checkLatestUpdateDetailed(
                    preferredSource = N64Prefs.coreConfigState.value.updateSourcePref,
                    updateChannel = "stable",
                )
            ) {
                is UpdateCheckResult.Available -> {
                    foundUpdate = res.bundle
                    val cleanRelVer = res.bundle.primary.version.trim().removePrefix("v").removePrefix("V")
                    updateStatus = resources.getString(R.string.update_available_fmt, cleanRelVer)
                }
                is UpdateCheckResult.UpToDate -> {
                    updateStatus = resources.getString(R.string.update_latest, cleanAppVer)
                    updateInfoDialog = StormUpdateInfoMode.UP_TO_DATE to null
                }
                is UpdateCheckResult.Error -> {
                    updateStatus = resources.getString(R.string.update_error_title)
                    updateInfoDialog = StormUpdateInfoMode.ERROR to res.message
                }
            }
        }
    }

    var gfxTelemetry by remember {
        mutableStateOf(GraphicsTelemetry(vulkanSupported = false, gpuName = "", vulkanDeviceApi = "", vulkanInstanceApi = "", glesVersion = "3.0"))
    }
    var librashaderReady by remember { mutableStateOf(false) }
    var shaderPresets by remember { mutableStateOf<List<RetroArchShaderPreset>>(emptyList()) }

    LaunchedEffect(Unit) {
        librashaderReady = withContext(Dispatchers.IO) {
            runCatching { NativeCore.nativeIsLibrashaderAvailable() }.getOrDefault(false)
        }
    }
    LaunchedEffect(cfg.customVulkanDriverPath) {
        gfxTelemetry = withContext(Dispatchers.IO) {
            VulkanDriverRepository.readGraphicsTelemetry(context)
        }
    }
    LaunchedEffect(shaderTick) {
        shaderPresets = withContext(Dispatchers.IO) { ShaderRepository.listPresets(context) }
    }

    val handleBack: () -> Unit = {
        when {
            awaitingAction != null -> onCancelBindKey()
            searchOpen -> {
                searchOpen = false
                searchQuery = ""
            }
            currentPage == SettingsPage.GAMEPAD -> currentPageName = SettingsPage.CONTROLS.name
            currentPage == SettingsPage.HOME -> onCloseActivity()
            else -> currentPageName = SettingsPage.HOME.name
        }
    }
    BackHandler(onBack = handleBack)

    val searchIndex = buildSettingsSearchIndex(cfg = cfg, vkSupported = gfxTelemetry.vulkanSupported)
    val isTv = LocalIsTvMode.current
    val homeFirstFocus = remember { FocusRequester() }
    val pageContentFocus = remember { FocusRequester() }
    val pageScrollState = rememberScrollState()
    val settingsFocusCycle = rememberStormBlockFocusCycle(2)
    var lastFocusedSettingKey by rememberSaveable { mutableStateOf<String?>(null) }
    val scrollPosByPage = remember { mutableStateMapOf<String, Int>() }
    LaunchedEffect(currentPageName, pageScrollState.value) {
        if (!searchOpen && activeChoiceDialog == null) {
            scrollPosByPage[currentPageName] = pageScrollState.value
        }
    }
    val settingsView = LocalView.current
    val settingsCtx = LocalContext.current
    val cyclablePages = remember {
        listOf(
            SettingsPage.SYSTEM, SettingsPage.VIDEO, SettingsPage.AUDIO, SettingsPage.CONTROLS,
            SettingsPage.GAMEPAD, SettingsPage.SAVE_FILES, SettingsPage.MULTIPLAYER,
            SettingsPage.RETROACHIEVEMENTS, SettingsPage.LIBRARY, SettingsPage.GENERAL, SettingsPage.ABOUT,
        )
    }
    SideEffect {
        onRegisterTabCycler?.invoke { delta ->
            val idx = cyclablePages.indexOf(currentPage)
            if (idx < 0) {
                currentPageName = cyclablePages.first().name
            } else {
                currentPageName = cyclablePages[(idx + delta + cyclablePages.size) % cyclablePages.size].name
            }
        }
    }
    LaunchedEffect(currentPageName, searchOpen, activeChoiceDialog == null, isTv) {
        if (searchOpen || activeChoiceDialog != null) return@LaunchedEffect
        val savedScroll = scrollPosByPage[currentPageName] ?: 0
        runCatching { pageScrollState.scrollTo(savedScroll) }
        val wantFocus = isTv || !settingsView.isInTouchMode || hasConnectedPhysicalGamepad(settingsCtx)
        if (!wantFocus) return@LaunchedEffect
        val target = if (currentPage == SettingsPage.HOME) homeFirstFocus else pageContentFocus
        for (attempt in 0 until 6) {
            withFrameNanos { }
            val ok = runCatching { target.requestFocus(); true }.getOrDefault(false)
            if (ok) break
            kotlinx.coroutines.delay(30L)
        }
    }

    val tvBgMode = TvCalibrationMode.fromId(cfg.tvCalibrationMode)
    val tvBgActive = cfg.tvCalibrationAsBackground && tvBgMode != TvCalibrationMode.OFF
    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        StormTvCalibrationBackgroundLayer(
            mode = tvBgMode,
            enabled = cfg.tvCalibrationAsBackground,
            isDarkTheme = colors.isDark,
        )
        Column(modifier = Modifier.fillMaxSize().background(if (tvBgActive) Color.Transparent else colors.bg).tvOverscanPadding(isTv)) {
        SettingsHeaderBar(
            currentPage = currentPage,
            launchedInGame = launchedInGame,
            onReturnToGame = onReturnToGame,
            onOpenSearch = { searchOpen = true },
            transparentBg = tvBgActive,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .focusRequester(pageContentFocus).focusGroup().verticalScroll(pageScrollState)
                .padding(bottom = 16.dp),
        ) {
            when (currentPage) {
                SettingsPage.HOME -> SettingsHomeContent(
                    cfg = cfg,
                    vkSupported = gfxTelemetry.vulkanSupported,
                    isTabletTwoCol = isTabletTwoCol,
                    firstCardFocusRequester = homeFirstFocus,
                    onNavigatePage = { scrollPosByPage[currentPageName] = pageScrollState.value; lastFocusedSettingKey = it.name; currentPageName = it.name },
                )
                SettingsPage.SYSTEM -> SettingsCoreBiosSection(
                    cfg = cfg,
                    biosStatuses = biosStatuses,
                    onUpdateConfig = onUpdateConfig,
                    onOpenChoice = { scrollPosByPage[currentPageName] = pageScrollState.value; lastFocusedSettingKey = it.name; activeChoiceDialog = it },
                    onPickBios = onPickBios,
                    onResetBios = onResetBios,
                    onPickTransferPakRom = onPickTransferPakRom,
                    onPickTransferPakSave = onPickTransferPakSave,
                )
                SettingsPage.VIDEO -> SettingsVideoSection(
                    cfg = cfg,
                    gfxTelemetry = gfxTelemetry,
                    librashaderReady = librashaderReady,
                    shaderTabSystem = shaderTabSystem,
                    onShaderSystemChange = { shaderTabSystem = it },
                    shaderPresets = shaderPresets,
                    displayRefreshHz = displayRefreshHz,
                    onUpdateConfig = onUpdateConfig,
                    onOpenChoice = { scrollPosByPage[currentPageName] = pageScrollState.value; lastFocusedSettingKey = it.name; activeChoiceDialog = it },
                    onOpenVulkanDriverSheet = { showVulkanDriverSheet = true },
                    onImportShader = onImportShader,
                    onClearShaderCache = onClearShaderCache,
                )
                SettingsPage.AUDIO -> SettingsAudioSection(
                    cfg = cfg,
                    onUpdateConfig = onUpdateConfig,
                    onOpenChoice = { scrollPosByPage[currentPageName] = pageScrollState.value; lastFocusedSettingKey = it.name; activeChoiceDialog = it },
                )
                SettingsPage.CONTROLS -> SettingsOverlaySection(
                    cfg = cfg,
                    controlsTabSystem = controlsTabSystem,
                    onControlsSystemChange = { controlsTabSystemName = it.name },
                    onUpdateConfig = onUpdateConfig,
                    onOpenChoice = { scrollPosByPage[currentPageName] = pageScrollState.value; lastFocusedSettingKey = it.name; activeChoiceDialog = it },
                    onOpenLayoutEditor = onOpenLayoutEditor,
                    onOpenSkinDialog = { skinDialogSystem = it },
                    onOpenBezelDialog = { bezelDialogSystem = it },
                    onOpenOverlayDialog = { overlayDialogSystem = it },
                    onOpenGamepadPage = { slot -> onSelectInputPlayer(slot); currentPageName = SettingsPage.GAMEPAD.name },
                )
                SettingsPage.GAMEPAD -> SettingsInputSection(
                    awaitingAction = awaitingAction,
                    selectedInputPlayer = selectedInputPlayer,
                    onSelectInputPlayer = onSelectInputPlayer,
                    onStartBindKey = onStartBindKey,
                    onCancelBindKey = onCancelBindKey,
                )
                SettingsPage.SAVE_FILES -> SettingsSaveFilesSection(
                    cfg = cfg,
                    onUpdateConfig = onUpdateConfig,
                    onOpenChoice = { scrollPosByPage[currentPageName] = pageScrollState.value; lastFocusedSettingKey = it.name; activeChoiceDialog = it },
                )
                SettingsPage.MULTIPLAYER -> SettingsMultiplayerSection()
                SettingsPage.RETROACHIEVEMENTS -> SettingsRaSection()
                SettingsPage.LIBRARY -> SettingsLibrarySection(
                    cfg = cfg,
                    onUpdateConfig = onUpdateConfig,
                    onOpenChoice = { scrollPosByPage[currentPageName] = pageScrollState.value; lastFocusedSettingKey = it.name; activeChoiceDialog = it },
                    onAddRomFolder = onAddRomFolder,
                )
                SettingsPage.GENERAL -> SettingsGeneralSection(
                    cfg = cfg,
                    onUpdateConfig = onUpdateConfig,
                    onOpenChoice = { scrollPosByPage[currentPageName] = pageScrollState.value; lastFocusedSettingKey = it.name; activeChoiceDialog = it },
                    onExportBackup = onExportBackup,
                    onRequestResetAll = { showResetAllConfirm = true },
                )
                SettingsPage.ABOUT -> SettingsAboutSection(
                    cfg = cfg,
                    gfxTelemetry = gfxTelemetry,
                    librashaderReady = librashaderReady,
                    updateStatus = updateStatus,
                    onUpdateConfig = onUpdateConfig,
                    onOpenChoice = { scrollPosByPage[currentPageName] = pageScrollState.value; lastFocusedSettingKey = it.name; activeChoiceDialog = it },
                    onManualUpdateCheck = runManualUpdateCheck,
                )
            }
        }

        StormBottomBackBar(
            onBack = handleBack,
            backgroundColor = if (tvBgActive) Color.Transparent else colors.bg,
            showDivider = false,
            applyNavigationBarPadding = true,
        )
    }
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
        UnifiedSkinBezelDialog(initialSystem = sys, initialTab = 0, onDismiss = { skinDialogSystem = null }, onImportCustomPng = onImportBezel)
    }
    bezelDialogSystem?.let { sys ->
        UnifiedSkinBezelDialog(initialSystem = sys, initialTab = 1, onDismiss = { bezelDialogSystem = null }, onImportCustomPng = onImportBezel)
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
            vkSupported = gfxTelemetry.vulkanSupported,
            shaderTabSystem = shaderTabSystem,
            controlsTabSystem = controlsTabSystem,
            onUpdateConfig = onUpdateConfig,
            onSyncConfig = onSyncConfig,
            onShaderSystemChange = { shaderTabSystem = it },
            onControlsSystemChange = { controlsTabSystemName = it.name },
            onDismiss = { activeChoiceDialog = null },
        )
    }

    if (showResetAllConfirm) {
        StormDsCompactConfirmDialog(
            onDismiss = { showResetAllConfirm = false },
            onConfirm = {
                N64Prefs.resetAllSettings()
                onSyncConfig()
                showResetAllConfirm = false
                Toast.makeText(context, resources.getString(R.string.reset_all_done), Toast.LENGTH_SHORT).show()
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
    val showProgModal = activeProgressVersion != null && !sessionBackgrounded && sessionDownloadState !is UpdateDownloadState.Idle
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
                if (act != null) StormUpdateMirrorClient.installApkWithPermissionCheck(act, apk)
                else StormUpdateMirrorClient.installApk(context, apk)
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
                    if (act != null) StormUpdateMirrorClient.installApkWithPermissionCheck(act, apk)
                    else StormUpdateMirrorClient.installApk(context, apk)
                },
                onSkipVersion = {
                    N64Prefs.setSkippedUpdateVersion(res.primary.version)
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
