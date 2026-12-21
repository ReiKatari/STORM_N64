package com.stormn64.emulator.ui.library

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormn64.emulator.ui.common.isSoftwareKeyboardVisible
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.stormn64.emulator.R
import com.stormn64.emulator.data.BoxArtRepository
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.data.RomSaveFileManager
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.RomFilter
import com.stormn64.emulator.sgw.SgwCatalogRepository
import com.stormn64.emulator.sgw.SgwStreamProgress
import com.stormn64.emulator.ui.common.ProvideStormTvMode
import com.stormn64.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormn64.emulator.ui.common.StormFolderPickerDialog
import com.stormn64.emulator.ui.common.StormFolderPickerLogic
import com.stormn64.emulator.ui.common.StormPickerMode
import com.stormn64.emulator.ui.common.StormTvInputDispatcher
import com.stormn64.emulator.ui.common.StormTvMode
import com.stormn64.emulator.ui.emulator.EmulatorActivity
import com.stormn64.emulator.ui.emulator.MultiplayerHubOverlay
import com.stormn64.emulator.ui.ra.GameAchievementsDialog
import com.stormn64.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormn64.emulator.ui.romdetails.RomDetailsActivity
import com.stormn64.emulator.ui.settings.SettingsActivity
import com.stormn64.emulator.ui.sgw.SgwStoreTab
import com.stormn64.emulator.ui.sgw.StormGamesWorldActivity
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.StormWatermelonTheme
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
import com.stormn64.emulator.utils.DirectoryPickerContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import ru.stormgames.n64.NativeCore
import com.stormn64.emulator.data.StormUserStorage

class MainActivity : AppCompatActivity() {
    private val json = Json { encodeDefaults = true }
    private lateinit var libraryViewModel: LibraryViewModel

    private val latestUpdateState = mutableStateOf<DualMirrorUpdateBundle?>(null)
    private val showUpdateDialogState = mutableStateOf(false)
    private val activeProgressVersionState = mutableStateOf<String?>(null)
    private val updateInfoDialogState = mutableStateOf<Pair<StormUpdateInfoMode, String?>?>(null)
    private val showRaAccountDialogState = mutableStateOf(false)
    private val raGameDialogRomState = mutableStateOf<RomEntry?>(null)
    private val raGameSessionState = mutableStateOf<RaGameSession?>(null)
    private val raGameLoadingState = mutableStateOf(false)

    private var pendingPatchRom: RomEntry? = null
    private var pendingCoverRom: RomEntry? = null
    private var pendingImportSaveTargetRom: RomEntry? = null
    private val pendingImportSaveConfirmState = mutableStateOf<Pair<RomEntry, Uri>?>(null)
    private val showMultiplayerHubState = mutableStateOf(false)
    private val tvPickerModeState = mutableStateOf<Pair<StormPickerMode, String?>?>(null)
    private val pendingDeleteRomState = mutableStateOf<RomEntry?>(null)
    private val sgwStreamProgressState = mutableStateOf<SgwStreamProgress?>(null)
    private val sgwStreamJobState = mutableStateOf<Job?>(null)
    private var activeFocusManager: FocusManager? = null
    private var cycleFocusBlockAction: ((Int) -> Boolean)? = null

    private val libraryFilterOrder = listOf(
        RomFilter.ALL, RomFilter.FAVORITES, RomFilter.RECENTLY_PLAYED, RomFilter.UNPLAYED,
        RomFilter.HAS_SAVES, RomFilter.N64, RomFilter.N64DD, RomFilter.IQUE,
        RomFilter.ALECK64, RomFilter.RUS_TRANSLATIONS, RomFilter.RETRO_ACHIEVEMENTS,
    )

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        onBack = {
            when {
                sgwStreamProgressState.value != null -> { sgwStreamJobState.value?.cancel(); sgwStreamJobState.value = null; sgwStreamProgressState.value = null; true }
                pendingDeleteRomState.value != null -> { pendingDeleteRomState.value = null; true }
                tvPickerModeState.value != null -> { tvPickerModeState.value = null; true }
                showMultiplayerHubState.value -> { showMultiplayerHubState.value = false; true }
                pendingImportSaveConfirmState.value != null -> { pendingImportSaveConfirmState.value = null; true }
                showRaAccountDialogState.value -> { showRaAccountDialogState.value = false; true }
                raGameDialogRomState.value != null -> { raGameDialogRomState.value = null; true }
                showUpdateDialogState.value -> { showUpdateDialogState.value = false; true }
                updateInfoDialogState.value != null -> { updateInfoDialogState.value = null; true }
                else -> false
            }
        },
        onMenu = {
            startActivity(Intent(this, SettingsActivity::class.java))
            true
        },
        onPrevTab = { cycleFocusBlockAction?.invoke(-1) ?: run { cycleLibraryFilter(-1); true } },
        onNextTab = { cycleFocusBlockAction?.invoke(1) ?: run { cycleLibraryFilter(1); true } },
    )

    private fun cycleLibraryFilter(delta: Int) {
        val cur = libraryViewModel.uiState.value.filter
        val idx = libraryFilterOrder.indexOf(cur).let { if (it < 0) 0 else it }
        val next = libraryFilterOrder[(idx + delta + libraryFilterOrder.size) % libraryFilterOrder.size]
        libraryViewModel.setFilter(next)
    }

    private fun launchFolderPickerSafe(initialUri: Uri?, initialPath: String? = null, openTreeIntent: Intent? = null) {
        if (StormTvMode.isTv(this)) {
            tvPickerModeState.value = StormPickerMode.FOLDER to initialPath
            return
        }
        if (openTreeIntent != null && runCatching { directTreePicker.launch(openTreeIntent) }.isSuccess) return
        StormFolderPickerLogic.safeLaunchSaf(folderPicker, initialUri) {
            tvPickerModeState.value = StormPickerMode.FOLDER to initialPath
        }
    }

    private fun launchSingleRomPickerSafe() {
        if (StormTvMode.isTv(this)) {
            tvPickerModeState.value = StormPickerMode.FILE to null
            return
        }
        StormFolderPickerLogic.safeLaunchSaf(singleFilePicker, arrayOf("*/*")) {
            tvPickerModeState.value = StormPickerMode.FILE to null
        }
    }

    private val folderPicker = registerForActivityResult(DirectoryPickerContract()) { uri ->
        if (uri != null) {
            DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
            N64Prefs.addRomFolder(uri.toString())
            libraryViewModel.rescanLibrary(this, forceRescan = true)
        }
    }

    private val directTreePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data ?: return@registerForActivityResult
        DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
        N64Prefs.addRomFolder(uri.toString())
        libraryViewModel.rescanLibrary(this, forceRescan = true)
    }

    private val singleFilePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) openRomFromUri(uri)
    }

    private val patchPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingPatchRom ?: return@registerForActivityResult
        pendingPatchRom = null
        if (uri != null) {
            DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
            libraryViewModel.linkSoftPatch(rom, uri)
            Toast.makeText(this, getString(R.string.toast_patch_linked), Toast.LENGTH_SHORT).show()
        }
    }

    private val coverPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingCoverRom ?: return@registerForActivityResult
        pendingCoverRom = null
        if (uri != null) {
            libraryViewModel.saveCustomCover(this, rom, uri) { success ->
                val msg = if (success) R.string.custom_cover_updated else R.string.custom_cover_error
                Toast.makeText(this, getString(msg), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val saveImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = pendingImportSaveTargetRom ?: return@registerForActivityResult
        pendingImportSaveTargetRom = null
        if (uri != null) pendingImportSaveConfirmState.value = rom to uri
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppThemeManager.init(this)
        setTheme(AppThemeManager.themeState.value.getThemeResId())
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)

        libraryViewModel = ViewModelProvider(this)[LibraryViewModel::class.java]
        libraryViewModel.initialize(this)

        checkAndRequestStoragePermission()
        lifecycleScope.launch(Dispatchers.IO) {
            ShaderRepository.ensureExtractedAsync(this@MainActivity)
        }

        setContent {
            ProvideStormTvMode {
                StormWatermelonTheme {
                    val fm = LocalFocusManager.current
                    SideEffect { activeFocusManager = fm }
                    val uiState by libraryViewModel.uiState.collectAsState()
                    val coreCfg by N64Prefs.coreConfigFlow.collectAsState()
                    var showMultiplayerHub by showMultiplayerHubState

                val sgwSnapshot by SgwCatalogRepository.snapshot.collectAsState()
                val sgwUpdatesMap = remember(sgwSnapshot.updates, coreCfg.autoCheckGameUpdates) {
                    if (coreCfg.autoCheckGameUpdates) {
                        sgwSnapshot.updates.associateBy { it.localRom.uriString }
                    } else {
                        emptyMap()
                    }
                }

                LaunchedEffect(coreCfg.romDisplayNameMode) {
                    libraryViewModel.refreshDerivedForDisplayMode()
                }

                val coverCacheGen = N64Prefs.coverCacheGenState.value
                LaunchedEffect(uiState.roms, coreCfg.showLibretroCovers, coreCfg.showRaCovers, coverCacheGen) {
                    libraryViewModel.refreshCovers(
                        context = this@MainActivity,
                        useLibretro = coreCfg.showLibretroCovers,
                        useRa = coreCfg.showRaCovers,
                        coverCacheGen = coverCacheGen,
                    )
                }

                LaunchedEffect(uiState.roms, uiState.continuePlayingRoms) {
                    libraryViewModel.refreshSavesIndex(this@MainActivity)
                }

                LaunchedEffect(uiState.roms, coreCfg.showRaBadge, uiState.filter) {
                    libraryViewModel.verifyRaBadgesIfNeeded(coreCfg.showRaBadge)
                }

                RomBrowserScreen(
                    onRegisterFocusBlockCycler = { cycleFocusBlockAction = it },
                    roms = uiState.filteredRoms,
                    continuePlayingRoms = uiState.continuePlayingRoms,
                    quickResumeHasSave = uiState.quickResumeHasSave,
                    quickResumeSaveTimestampMs = uiState.quickResumeSaveTimestampMs,
                    boxArtMap = uiState.boxArtMap,
                    installedMetaByUri = uiState.installedMetaByUri,
                    confirmedRaHashes = uiState.confirmedRaHashes,
                    gameUpdatesMap = sgwUpdatesMap,
                    filter = uiState.filter,
                    modFilter = uiState.modFilter,
                    availableModOptions = uiState.availableModOptions,
                    totalModRomsCount = uiState.totalModRomsCount,
                    sortMode = uiState.sortMode,
                    sortAscending = uiState.sortAscending,
                    viewMode = uiState.viewMode,
                    searchQuery = uiState.searchQuery,
                    isScanning = uiState.isScanning,
                    hasConfiguredFolders = uiState.hasConfiguredFolders,
                    hasUpdateAvailable = latestUpdateState.value != null,
                    onSearchQueryChange = libraryViewModel::setSearchQuery,
                    onFilterChange = libraryViewModel::setFilter,
                    onModFilterChange = libraryViewModel::toggleModFilter,
                    onSortChange = libraryViewModel::toggleSort,
                    onToggleViewMode = libraryViewModel::toggleViewMode,
                    onOpenCatalog = { openUpdates -> openStormGamesWorld(openUpdates = openUpdates) },
                    onUpdateRomFromSgw = { cand ->
                        openStormGamesWorld(openUpdates = true, highlightRomUri = cand.localRom.uriString)
                    },
                    onAddFolder = { launchFolderPickerSafe(null) },
                    storageVolumes = uiState.storageVolumes,
                    onPickStorageVolume = { vol -> launchFolderPickerSafe(vol.rootTreeUri, vol.path, vol.openTreeIntent) },
                    onOpenSingleFile = { launchSingleRomPickerSafe() },
                    onRefresh = { libraryViewModel.rescanLibrary(this@MainActivity, forceRescan = true) },
                    onCheckUpdates = { runManualUpdateCheck() },
                    onOpenSettings = { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) },
                    onOpenUpdateDialog = {
                        val st = StormUpdateSession.state.value
                        if (st is UpdateDownloadState.Downloading || st is UpdateDownloadState.Ready) {
                            StormUpdateSession.showForeground()
                        } else {
                            showUpdateDialogState.value = true
                        }
                    },
                    onLaunchRom = { launchRom(it) },
                    onOpenRomDetails = { rom -> startActivity(RomDetailsActivity.createIntent(this@MainActivity, rom)) },
                    onToggleFavorite = libraryViewModel::toggleFavorite,
                    onDeleteRom = { rom -> if (!rom.isCloudSgw) pendingDeleteRomState.value = rom },
                    onSendSaveFile = { rom -> RomSaveFileManager.shareSaveFile(this@MainActivity, rom) },
                    onImportSaveFile = { rom ->
                        pendingImportSaveTargetRom = rom
                        StormFolderPickerLogic.safeLaunchSaf(saveImportPicker, arrayOf("*/*")) {
                            Toast.makeText(this@MainActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                        }
                    },
                    onPickCustomCover = { rom ->
                        if (!rom.isCloudSgw) {
                            pendingCoverRom = rom
                            StormFolderPickerLogic.safeLaunchSaf(coverPicker, arrayOf("image/*")) {
                                Toast.makeText(this@MainActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onClearCustomCover = { rom ->
                        if (!rom.isCloudSgw) {
                            libraryViewModel.clearCustomCover(this@MainActivity, rom) { removed ->
                                if (removed) Toast.makeText(this@MainActivity, getString(R.string.custom_cover_removed), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    hasCustomCover = { rom -> BoxArtRepository.hasCustomCover(this@MainActivity, rom) },
                    onOpenMultiplayer = { showMultiplayerHub = true },
                    hasNearbyRooms = uiState.hasNearbyRooms,
                )

                if (showMultiplayerHub) {
                    MultiplayerHubOverlay(onDismiss = { showMultiplayerHub = false })
                }
                pendingDeleteRomState.value?.let { targetRom ->
                    RomDeleteConfirmDialog(
                        rom = targetRom,
                        onDismiss = { pendingDeleteRomState.value = null },
                        onConfirm = {
                            pendingDeleteRomState.value = null
                            libraryViewModel.deleteRom(this@MainActivity, targetRom) { res -> showDeleteRomResultToast(this@MainActivity, targetRom, res) }
                        },
                    )
                }
                sgwStreamProgressState.value?.let { progress ->
                    SgwDirectPlayStreamOverlay(progress = progress, onCancel = { sgwStreamJobState.value?.cancel(); sgwStreamJobState.value = null; sgwStreamProgressState.value = null })
                }

                pendingImportSaveConfirmState.value?.let { (targetRom, importUri) ->
                    val colors = watermelon
                    val title = targetRom.formattedTitle(coreCfg.romDisplayNameMode == 1)
                    StormDsCompactConfirmDialog(
                        onDismiss = { pendingImportSaveConfirmState.value = null },
                        onConfirm = {
                            pendingImportSaveConfirmState.value = null
                            lifecycleScope.launch {
                                val res = RomSaveFileManager.validateAndImportSaveFile(this@MainActivity, targetRom, importUri)
                                val msgRes = when (res) {
                                    RomSaveFileManager.ImportResult.SUCCESS -> {
                                        libraryViewModel.markRomHasSave(targetRom.uriString)
                                        R.string.rom_save_file_import_success
                                    }
                                    RomSaveFileManager.ImportResult.INVALID_FILE -> R.string.rom_save_file_import_invalid
                                    RomSaveFileManager.ImportResult.FAILED -> R.string.rom_save_file_import_failed
                                }
                                Toast.makeText(this@MainActivity, getString(msgRes), Toast.LENGTH_SHORT).show()
                            }
                        },
                        title = stringResource(R.string.rom_save_file_import_title),
                        subtitle = title,
                        message = stringResource(R.string.rom_save_file_import_message, title),
                        icon = Icons.Filled.Save,
                        iconTint = colors.red,
                        cancelLabel = stringResource(R.string.cancel),
                        confirmLabel = stringResource(R.string.ok),
                        confirmColor = colors.red,
                    )
                }

                if (showRaAccountDialogState.value) {
                    RetroAchievementsAccountDialog(onDismiss = { showRaAccountDialogState.value = false })
                }

                raGameDialogRomState.value?.let { rom ->
                    GameAchievementsDialog(
                        gameTitleFallback = rom.displayTitle,
                        session = raGameSessionState.value,
                        isLoading = raGameLoadingState.value,
                        onOpenLogin = {
                            raGameDialogRomState.value = null
                            showRaAccountDialogState.value = true
                        },
                        onDismiss = { raGameDialogRomState.value = null },
                    )
                }

                val sessionDownloadState by StormUpdateSession.state.collectAsState()
                val sessionBackgrounded by StormUpdateSession.isBackgrounded.collectAsState()
                val updateRes = latestUpdateState.value
                val showProgModal = activeProgressVersionState.value != null &&
                    !sessionBackgrounded &&
                    sessionDownloadState !is UpdateDownloadState.Idle

                if (showProgModal) {
                    StormUpdateProgressDialog(
                        version = activeProgressVersionState.value ?: updateRes?.primary?.version.orEmpty(),
                        downloadState = sessionDownloadState,
                        onMoveToBackground = { StormUpdateSession.moveToBackground() },
                        onCancelDownload = {
                            StormUpdateSession.cancelDownload()
                            activeProgressVersionState.value = null
                        },
                        onInstallApk = { apk ->
                            StormUpdateMirrorClient.installApkWithPermissionCheck(this@MainActivity, apk)
                        },
                    )
                } else if (showUpdateDialogState.value && updateRes != null) {
                    StormUpdateDialog(
                        release = updateRes.primary,
                        stormRelease = updateRes.stormRelease,
                        githubRelease = updateRes.githubRelease,
                        preferredSource = coreCfg.updateSourcePref,
                        downloadState = sessionDownloadState,
                        onStartDownload = { selectedRel ->
                            activeProgressVersionState.value = selectedRel.version
                            showUpdateDialogState.value = false
                            StormUpdateSession.startDownload(this@MainActivity, updateRes, selectedRel)
                        },
                        onInstallApk = { apk ->
                            StormUpdateMirrorClient.installApkWithPermissionCheck(this@MainActivity, apk)
                        },
                        onSkipVersion = {
                            N64Prefs.setSkippedUpdateVersion(updateRes.primary.version)
                            showUpdateDialogState.value = false
                        },
                        onDismiss = { showUpdateDialogState.value = false },
                    )
                }

                updateInfoDialogState.value?.let { (infoMode, infoMsg) ->
                    StormUpdateInfoDialog(
                        mode = infoMode,
                        message = infoMsg,
                        onRetry = if (infoMode == StormUpdateInfoMode.ERROR) {
                            { runManualUpdateCheck() }
                        } else null,
                        onDismiss = { updateInfoDialogState.value = null },
                    )
                }

                tvPickerModeState.value?.let { (pickerMode, initialPath) ->
                    val isFolder = pickerMode == StormPickerMode.FOLDER
                    StormFolderPickerDialog(
                        mode = pickerMode,
                        allowedExtensions = if (isFolder) emptySet() else setOf(
                            "z64", "n64", "v64", "ndd", "d64", "wad", "cmd", "app", "u3", "u1", "zip", "7z",
                        ),
                        initialPath = initialPath,
                        onSelectUri = { uri ->
                            if (isFolder) {
                                N64Prefs.addRomFolder(uri.toString())
                                libraryViewModel.rescanLibrary(this@MainActivity, forceRescan = true)
                            } else {
                                openRomFromUri(uri)
                            }
                        },
                        onOpenSystemPicker = {
                            if (isFolder) {
                                StormFolderPickerLogic.safeLaunchSaf(folderPicker, null) {
                                    Toast.makeText(this@MainActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(singleFilePicker, arrayOf("*/*")) {
                                    Toast.makeText(this@MainActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onDismiss = { tvPickerModeState.value = null },
                    )
                }
            }
            }
        }

        val viewData = intent?.data
        if (intent?.action == Intent.ACTION_VIEW && viewData != null) {
            openRomFromUri(viewData)
        } else {
            libraryViewModel.rescanLibrary(this)
            checkUpdatesOnLaunch()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return tvInputDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView)) {
            return super.dispatchGenericMotionEvent(event)
        }
        return tvInputDispatcher.dispatchGenericMotionEvent(event) { super.dispatchGenericMotionEvent(it) }
    }

    override fun onResume() {
        super.onResume()
        StormUserStorage.ensureAndMigrateAsync(this, force = true)
        supportActionBar?.hide()
        window?.decorView?.post { AppThemeManager.applyImmersiveFullscreen(this) }
        StormUpdateSession.retryPendingInstallIfPermitted(this)
        libraryViewModel.refreshStorageVolumes(this)
        libraryViewModel.onResumeRefresh(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window?.decorView?.post {
                if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
            }
        }
    }

    private fun checkAndRequestStoragePermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()) return
        val prefs = getSharedPreferences("storm_storage_prefs", MODE_PRIVATE)
        if (prefs.getBoolean("storage_all_files_prompted", false)) return
        window?.decorView?.post {
            if (isFinishing || isDestroyed) return@post
            if (prefs.getBoolean("storage_all_files_prompted", false)) return@post
            prefs.edit().putBoolean("storage_all_files_prompted", true).commit()
            runCatching {
                androidx.appcompat.app.AlertDialog.Builder(this, R.style.Theme_StormDarkDialog)
                    .setTitle(R.string.storage_all_files_title)
                    .setMessage(R.string.storage_all_files_message)
                    .setCancelable(true)
                    .setNegativeButton(R.string.storage_all_files_later, null)
                    .setPositiveButton(R.string.storage_all_files_allow) { _, _ ->
                        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                            data = Uri.parse("package:$packageName")
                            addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                        }
                        try {
                            startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            try {
                                startActivity(
                                    Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                                    },
                                )
                            } catch (_: Exception) {
                            }
                        } catch (_: Exception) {
                        }
                    }
                    .show()
            }
        }
    }

    private fun openRomAchievements(rom: RomEntry) {
        raGameDialogRomState.value = rom
        raGameSessionState.value = null
        if (N64Prefs.getRaUsername().isBlank() || N64Prefs.getRaToken().isBlank()) {
            raGameLoadingState.value = false
            return
        }
        raGameLoadingState.value = true
        lifecycleScope.launch {
            val hash = withContext(Dispatchers.IO) {
                val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull() ?: return@withContext rom.md5
                val f = RomRepository.materializeUriToCache(this@MainActivity, uri, "ra_lookup")
                val computed = f?.let { NativeCore.nativeComputeRaHash(it.absolutePath, rom.platform) }
                f?.delete()
                computed ?: rom.md5
            }
            raGameSessionState.value = RetroAchievementsClient.lookupGameSession(hash)
            raGameLoadingState.value = false
        }
    }

    private fun openStormGamesWorld(openUpdates: Boolean = false, highlightRomUri: String? = null) {
        val intent = Intent(this, StormGamesWorldActivity::class.java).apply {
            if (openUpdates) putExtra(StormGamesWorldActivity.EXTRA_INITIAL_TAB, SgwStoreTab.UPDATES.name)
            if (!highlightRomUri.isNullOrBlank()) putExtra(StormGamesWorldActivity.EXTRA_HIGHLIGHT_ROM_URI, highlightRomUri)
        }
        startActivity(intent)
    }

    private fun openRomFromUri(uri: Uri) {
        DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
        lifecycleScope.launch {
            val entry = withContext(Dispatchers.IO) { RomRepository.inspectUri(this@MainActivity, uri) }
            if (entry != null) {
                launchRom(entry)
            } else {
                Toast.makeText(this@MainActivity, getString(R.string.toast_unsupported_rom), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun launchRom(rom: RomEntry) {
        launchOrStreamRom(this, lifecycleScope, rom, sgwStreamProgressState, sgwStreamJobState) { readyRom ->
            val intent = Intent(this, EmulatorActivity::class.java).apply {
                putExtra(EmulatorActivity.EXTRA_ROM_JSON, json.encodeToString(readyRom))
            }
            startActivity(intent)
        }
    }

    private fun runManualUpdateCheck() {
        lifecycleScope.launch {
            val cfg = N64Prefs.coreConfigState.value
            when (
                val res = StormUpdateMirrorClient.checkLatestUpdateDetailed(
                    preferredSource = cfg.updateSourcePref,
                    updateChannel = "stable",
                )
            ) {
                is UpdateCheckResult.Available -> {
                    latestUpdateState.value = res.bundle
                    showUpdateDialogState.value = true
                }
                is UpdateCheckResult.UpToDate -> {
                    updateInfoDialogState.value = StormUpdateInfoMode.UP_TO_DATE to null
                }
                is UpdateCheckResult.Error -> {
                    updateInfoDialogState.value = StormUpdateInfoMode.ERROR to res.message
                }
            }
        }
    }

    private fun checkUpdatesOnLaunch() {
        val cfg = N64Prefs.coreConfigState.value
        if (!cfg.autoCheckUpdates) return
        lifecycleScope.launch {
            val res = StormUpdateMirrorClient.checkLatestUpdate(
                preferredSource = cfg.updateSourcePref,
                updateChannel = "stable",
            )
            if (res != null && res.primary.version != N64Prefs.getSkippedUpdateVersion()) {
                latestUpdateState.value = res
                showUpdateDialogState.value = true
            }
        }
    }
}
