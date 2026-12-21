package com.stormn64.emulator.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormn64.emulator.ui.common.isSoftwareKeyboardVisible
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.GamepadAxisBinding
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.ui.common.ProvideStormTvMode
import com.stormn64.emulator.ui.common.StormFolderPickerDialog
import com.stormn64.emulator.ui.common.StormFolderPickerLogic
import com.stormn64.emulator.ui.common.StormPickerMode
import com.stormn64.emulator.ui.common.StormTvInputDispatcher
import com.stormn64.emulator.ui.common.StormTvMode
import com.stormn64.emulator.ui.emulator.overlay.LayoutEditorActivity
import com.stormn64.emulator.ui.emulator.skin.BezelRepository
import com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.StormWatermelonTheme
import com.stormn64.emulator.update.StormUpdateSession
import com.stormn64.emulator.utils.DirectoryPickerContract
import kotlinx.coroutines.launch
import ru.stormgames.n64.NativeCore
import java.io.File

private enum class SettingsTvPickerTarget { NONE, ROM_FOLDER, BIOS_FILE, TPAK_ROM, TPAK_SAVE, SHADER_FILE, BEZEL_FILE }

class SettingsActivity : AppCompatActivity() {
    private lateinit var settingsViewModel: SettingsViewModel
    private val awaitingActionState = mutableStateOf<PhysicalAction?>(null)
    private val selectedInputPlayerState = mutableIntStateOf(0)
    private var pendingBiosKey: String? = null
    private var pendingShaderSystem: ConsoleSystem = ConsoleSystem.N64
    private var pendingBezelSystem: ConsoleSystem = ConsoleSystem.N64
    private val shaderRefreshTick = mutableIntStateOf(0)
    private val tvPickerTargetState = mutableStateOf(SettingsTvPickerTarget.NONE)
    private var activeFocusManager: FocusManager? = null
    private var cycleTabAction: ((Int) -> Unit)? = null

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        isGameplayPassthrough = { awaitingActionState.value != null },
        onBack = {
            if (tvPickerTargetState.value != SettingsTvPickerTarget.NONE) {
                tvPickerTargetState.value = SettingsTvPickerTarget.NONE
                true
            } else {
                onBackPressedDispatcher.onBackPressed()
                true
            }
        },
        onPrevTab = { cycleTabAction?.invoke(-1); true },
        onNextTab = { cycleTabAction?.invoke(1); true },
    )

    private fun handleBiosImportUri(uri: Uri) {
        val key = pendingBiosKey ?: return
        pendingBiosKey = null
        settingsViewModel.importBios(this, key, uri) { result ->
            result.onSuccess {
                Toast.makeText(
                    this@SettingsActivity,
                    getString(R.string.bios_import_success),
                    Toast.LENGTH_SHORT,
                ).show()
            }.onFailure { err ->
                val message = if (err is IllegalArgumentException) {
                    getString(R.string.bios_invalid_size)
                } else {
                    err.message?.takeIf { it.isNotBlank() } ?: getString(R.string.bios_invalid_size)
                }
                Toast.makeText(this@SettingsActivity, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun handleTransferPakRomUri(uri: Uri) {
        lifecycleScope.launch {
            val f = RomRepository.materializeUriToCache(this@SettingsActivity, uri, "tpak_rom")
            if (f != null) {
                settingsViewModel.updateConfig { it.copy(transferPakGbRomPath = f.absolutePath) }
                Toast.makeText(this@SettingsActivity, f.name, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleTransferPakSaveUri(uri: Uri) {
        lifecycleScope.launch {
            val f = RomRepository.materializeUriToCache(this@SettingsActivity, uri, "tpak_save")
            if (f != null) {
                settingsViewModel.updateConfig { it.copy(transferPakGbSavePath = f.absolutePath) }
                Toast.makeText(this@SettingsActivity, f.name, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleShaderImportUri(uri: Uri) {
        lifecycleScope.launch {
            val docName = runCatching { DocumentFile.fromSingleUri(this@SettingsActivity, uri)?.name }.getOrNull()
                ?: uri.lastPathSegment
            val imported = ShaderRepository.importCustomShader(this@SettingsActivity, uri, docName)
            if (imported != null) {
                N64Prefs.updateOverlayProfile(pendingShaderSystem) { it.copy(retroArchShaderPath = imported.path) }
                val playable = ShaderRepository.resolvePlayableSlangpPath(this@SettingsActivity, imported.path)
                runCatching { NativeCore.nativeSetRetroArchShader(playable) }
                shaderRefreshTick.intValue++
                Toast.makeText(this@SettingsActivity, "${pendingShaderSystem.label}: ${imported.name}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleBezelImportUri(uri: Uri) {
        val targetSys = pendingBezelSystem
        lifecycleScope.launch {
            val savedPath = BezelRepository.importCustomBezel(this@SettingsActivity, uri, targetSys)
            if (savedPath != null) {
                N64Prefs.updateOverlayProfile(targetSys) {
                    it.copy(bezelStyle = SystemBezelStyle.CUSTOM.key, customBezelPath = savedPath)
                }
                Toast.makeText(this@SettingsActivity, "${targetSys.label}: ${getString(R.string.bezel_style_custom)}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleAddRomFolderUri(uri: Uri) {
        DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
        N64Prefs.addRomFolder(uri.toString())
        lifecycleScope.launch { RomRepository.scanFolders(this@SettingsActivity) }
        Toast.makeText(this, getString(R.string.add_rom_folder), Toast.LENGTH_SHORT).show()
    }

    private fun exportBackupFallbackLocally() {
        runCatching {
            val outDir = getExternalFilesDir(null) ?: filesDir
            val outFile = File(outDir, "storm_n64_backup.json")
            outFile.writeText(N64Prefs.exportAllPrefsJson())
            Toast.makeText(this, "${getString(R.string.export_backup)}: ${outFile.absolutePath}", Toast.LENGTH_LONG).show()
        }.onFailure {
            Toast.makeText(this, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
        }
    }

    private val biosImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            handleBiosImportUri(uri)
        } else {
            pendingBiosKey = null
        }
    }

    private val transferPakRomPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleTransferPakRomUri(uri)
    }

    private val transferPakSavePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleTransferPakSaveUri(uri)
    }

    private val shaderImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleShaderImportUri(uri)
    }

    private val bezelImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleBezelImportUri(uri)
    }

    private val backupExportPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.openOutputStream(uri)?.use { it.write(N64Prefs.exportAllPrefsJson().toByteArray()) }
                Toast.makeText(this, getString(R.string.export_backup), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val romFolderPicker = registerForActivityResult(DirectoryPickerContract()) { uri ->
        if (uri != null) handleAddRomFolderUri(uri)
    }
    private val treeIntentPicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.data?.let(::handleAddRomFolderUri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppThemeManager.init(this)
        setTheme(AppThemeManager.themeState.value.getThemeResId())
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)
        window?.decorView?.post { AppThemeManager.applyImmersiveFullscreen(this) }

        settingsViewModel = ViewModelProvider(this)[SettingsViewModel::class.java]
        settingsViewModel.syncConfigFromPrefs()
        settingsViewModel.refreshBiosStatuses(this)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (awaitingActionState.value != null) {
                        GamepadAxisBinding.resetCaptureBaselines()
                        awaitingActionState.value = null
                    } else {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            },
        )

        val launchedInGame = intent.getBooleanExtra("in_game", false) || intent.getBooleanExtra("extra_in_game", false)

        setContent {
            ProvideStormTvMode {
                StormWatermelonTheme {
                    val fm = LocalFocusManager.current
                    SideEffect { activeFocusManager = fm }
                    val cfg by settingsViewModel.config.collectAsState()
                    val biosStatuses by settingsViewModel.biosStatuses.collectAsState()

                    SettingsScreen(
                        cfg = cfg,
                        biosStatuses = biosStatuses,
                        onUpdateConfig = settingsViewModel::updateConfig,
                        onSyncConfig = settingsViewModel::syncConfigFromPrefs,
                        onPickBios = { key ->
                            pendingBiosKey = key
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.BIOS_FILE
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(biosImportPicker, arrayOf("*/*")) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.BIOS_FILE
                                }
                            }
                        },
                        onResetBios = { key ->
                            settingsViewModel.resetBios(this@SettingsActivity, key) {
                                Toast.makeText(this@SettingsActivity, getString(R.string.bios_reset_success), Toast.LENGTH_SHORT).show()
                            }
                        },
                        onPickTransferPakRom = {
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.TPAK_ROM
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(transferPakRomPicker, arrayOf("*/*")) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.TPAK_ROM
                                }
                            }
                        },
                        onPickTransferPakSave = {
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.TPAK_SAVE
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(transferPakSavePicker, arrayOf("*/*")) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.TPAK_SAVE
                                }
                            }
                        },
                        onClearShaderCache = {
                            settingsViewModel.clearShaderCache(this@SettingsActivity) { removed ->
                                Toast.makeText(
                                    this@SettingsActivity,
                                    getString(R.string.vk_mgr_caches_cleared_fmt, removed),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                        awaitingAction = awaitingActionState.value,
                        selectedInputPlayer = selectedInputPlayerState.intValue,
                        onSelectInputPlayer = { player ->
                            selectedInputPlayerState.intValue = player.coerceIn(0, N64GamepadPortPrefs.MAX_PLAYERS - 1)
                        },
                        shaderTick = shaderRefreshTick.intValue,
                        launchedInGame = launchedInGame,
                        onRegisterTabCycler = { cycler -> cycleTabAction = cycler },
                        onReturnToGame = {
                            setResult(RESULT_OK, Intent().putExtra("return_direct_to_game", true))
                            finish()
                        },
                        onCloseActivity = { finish() },
                        onImportShader = { sys ->
                            pendingShaderSystem = sys
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.SHADER_FILE
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(shaderImportPicker, arrayOf("*/*")) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.SHADER_FILE
                                }
                            }
                        },
                        onImportBezel = { sys ->
                            pendingBezelSystem = sys
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.BEZEL_FILE
                            } else {
                                StormFolderPickerLogic.safeLaunchSaf(bezelImportPicker, arrayOf("image/*")) {
                                    tvPickerTargetState.value = SettingsTvPickerTarget.BEZEL_FILE
                                }
                            }
                        },
                        onOpenLayoutEditor = { sys ->
                            startActivity(Intent(this@SettingsActivity, LayoutEditorActivity::class.java).apply { putExtra("system", sys.name) })
                        },
                        onStartBindKey = { action ->
                            GamepadAxisBinding.resetCaptureBaselines()
                            awaitingActionState.value = action
                        },
                        onCancelBindKey = {
                            GamepadAxisBinding.resetCaptureBaselines()
                            awaitingActionState.value = null
                        },
                        onExportBackup = {
                            StormFolderPickerLogic.safeLaunchSaf(backupExportPicker, "storm_n64_backup.json") {
                                exportBackupFallbackLocally()
                            }
                        },
                        onAddRomFolder = { initialUri ->
                            if (StormTvMode.isTv(this@SettingsActivity)) {
                                tvPickerTargetState.value = SettingsTvPickerTarget.ROM_FOLDER
                            } else {
                                val matchingVol = if (initialUri == null) null else com.stormn64.emulator.utils.RemovableStorageHelper.listStorageVolumes(this@SettingsActivity).firstOrNull { it.rootTreeUri == initialUri }
                                val osTreeIntent = matchingVol?.openTreeIntent
                                if (osTreeIntent != null && runCatching { treeIntentPicker.launch(osTreeIntent) }.isSuccess) {
                                    // launched OS volume tree intent directly
                                } else {
                                    val resolvedInitial = initialUri ?: DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:GAMES")
                                    StormFolderPickerLogic.safeLaunchSaf(romFolderPicker, resolvedInitial) {
                                        tvPickerTargetState.value = SettingsTvPickerTarget.ROM_FOLDER
                                    }
                                }
                            }
                        },
                    )

                    when (tvPickerTargetState.value) {
                        SettingsTvPickerTarget.ROM_FOLDER -> StormFolderPickerDialog(
                            mode = StormPickerMode.FOLDER,
                            onSelectUri = ::handleAddRomFolderUri,
                            onOpenSystemPicker = {
                                val initialUri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:GAMES")
                                StormFolderPickerLogic.safeLaunchSaf(romFolderPicker, initialUri) {
                                    Toast.makeText(this@SettingsActivity, getString(R.string.tv_picker_no_saf), Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.BIOS_FILE -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("rom", "bin", "z64", "n64", "v64", "zip"),
                            onSelectUri = ::handleBiosImportUri,
                            onDismiss = {
                                pendingBiosKey = null
                                tvPickerTargetState.value = SettingsTvPickerTarget.NONE
                            },
                        )
                        SettingsTvPickerTarget.TPAK_ROM -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("gb", "gbc", "rom", "bin", "zip"),
                            onSelectUri = ::handleTransferPakRomUri,
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.TPAK_SAVE -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("sav", "srm", "ram", "eep", "bin"),
                            onSelectUri = ::handleTransferPakSaveUri,
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.SHADER_FILE -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("slangp", "slang", "glslp", "glsl", "zip"),
                            onSelectUri = ::handleShaderImportUri,
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.BEZEL_FILE -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("png", "webp", "jpg", "jpeg"),
                            onSelectUri = ::handleBezelImportUri,
                            onDismiss = { tvPickerTargetState.value = SettingsTvPickerTarget.NONE },
                        )
                        SettingsTvPickerTarget.NONE -> {}
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        supportActionBar?.hide()
        window?.decorView?.post { AppThemeManager.applyImmersiveFullscreen(this) }
        StormUpdateSession.retryPendingInstallIfPermitted(this)
        settingsViewModel.syncConfigFromPrefs()
        settingsViewModel.refreshBiosStatuses(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window?.decorView?.post { if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this) }
    }

    private fun capturePhysicalKey(keyCode: Int): Boolean {
        val action = awaitingActionState.value ?: return false
        val player = selectedInputPlayerState.intValue
        N64GamepadPortPrefs.setPlayerKeyCodeForAction(this, player, action, keyCode)
        GamepadAxisBinding.resetCaptureBaselines()
        awaitingActionState.value = null
        val cleanKey = KeyEvent.keyCodeToString(keyCode).replace("KEYCODE_", "").replace("BUTTON_", "").replace("_", " ")
        Toast.makeText(this, "${player + 1}P ${actionDisplayName(this, action)}: $cleanKey", Toast.LENGTH_SHORT).show()
        return true
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView) && event.keyCode != KeyEvent.KEYCODE_BUTTON_B) {
            return super.dispatchKeyEvent(event)
        }
        if (awaitingActionState.value != null &&
            event.keyCode != KeyEvent.KEYCODE_BACK &&
            !event.isSystem
        ) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                return capturePhysicalKey(event.keyCode)
            }
            if (event.action == KeyEvent.ACTION_UP) {
                return true
            }
        }
        return tvInputDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (awaitingActionState.value == null || event?.isSystem == true) {
            return super.onKeyDown(keyCode, event)
        }
        return capturePhysicalKey(keyCode)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView)) {
            return super.dispatchGenericMotionEvent(ev)
        }
        val action = awaitingActionState.value
        if (action != null &&
            ((ev.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (ev.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK)
        ) {
            if (ev.actionMasked == MotionEvent.ACTION_MOVE) {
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
                val axisValues = LinkedHashMap<Int, Float>(candidateAxes.size)
                for (axis in candidateAxes) {
                    axisValues[axis] = ev.getAxisValue(axis)
                }
                val encoded = GamepadAxisBinding.detectCapturedAxis(ev.deviceId, axisValues, threshold = 0.50f)
                if (encoded != null) {
                    val player = selectedInputPlayerState.intValue
                    N64GamepadPortPrefs.setPlayerKeyCodeForAction(this, player, action, encoded)
                    GamepadAxisBinding.resetCaptureBaselines()
                    awaitingActionState.value = null
                    Toast.makeText(
                        this,
                        "${player + 1}P ${actionDisplayName(this, action)}: ${GamepadAxisBinding.formatAxisChip(encoded)}",
                        Toast.LENGTH_SHORT,
                    ).show()
                    return true
                }
            }
            return true
        }
        return tvInputDispatcher.dispatchGenericMotionEvent(ev) { super.dispatchGenericMotionEvent(it) }
    }
}
