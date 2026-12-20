package com.stormn64.emulator.ui.romdetails

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormn64.emulator.ui.common.isSoftwareKeyboardVisible
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.stormn64.emulator.R
import com.stormn64.emulator.data.BoxArtRepository
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.data.RomSaveFileManager
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.ProvideStormTvMode
import com.stormn64.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormFolderPickerDialog
import com.stormn64.emulator.ui.common.StormFolderPickerLogic
import com.stormn64.emulator.ui.common.StormPickerMode
import com.stormn64.emulator.ui.common.StormTvInputDispatcher
import com.stormn64.emulator.ui.common.StormTvMode
import com.stormn64.emulator.sgw.SgwStreamProgress
import com.stormn64.emulator.ui.emulator.EmulatorActivity
import com.stormn64.emulator.ui.library.SgwDirectPlayStreamOverlay
import com.stormn64.emulator.ui.library.launchOrStreamRom
import com.stormn64.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormn64.emulator.utils.DirectoryPickerContract
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.StormWatermelonTheme
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ru.stormgames.n64.NativeCore

private enum class RomDetailsTvPickerTarget { NONE, PATCH, COVER, SAVE_IMPORT }

class RomDetailsActivity : AppCompatActivity() {
    companion object {
        const val EXTRA_ROM_JSON = "extra_rom_json"
        const val EXTRA_INITIAL_TAB = "extra_initial_tab"

        fun createIntent(
            context: Context,
            rom: RomEntry,
            initialTab: RomDetailsTab = RomDetailsTab.OVERVIEW,
        ): Intent {
            val serializer = Json { encodeDefaults = true; ignoreUnknownKeys = true }
            return Intent(context, RomDetailsActivity::class.java).apply {
                putExtra(EXTRA_ROM_JSON, serializer.encodeToString(rom))
                putExtra(EXTRA_INITIAL_TAB, initialTab.name)
            }
        }
    }

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    private val romState = mutableStateOf<RomEntry?>(null)
    private val boxArtPathState = mutableStateOf<String?>(null)
    private val hasCustomCoverState = mutableStateOf(false)
    private val hasSaveFileState = mutableStateOf(false)
    private val raSessionState = mutableStateOf<RaGameSession?>(null)
    private val raLoadingState = mutableStateOf(false)
    private val showFullCoverState = mutableStateOf(false)
    private val sgwStreamProgressState = mutableStateOf<SgwStreamProgress?>(null)
    private val sgwStreamJobState = mutableStateOf<Job?>(null)
    private val showRaLoginState = mutableStateOf(false)
    private val pendingImportSaveUriState = mutableStateOf<Uri?>(null)
    private val tvPickerTargetState = mutableStateOf(RomDetailsTvPickerTarget.NONE)
    private var activeFocusManager: FocusManager? = null

    private val tvInputDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { activeFocusManager },
        onBack = {
            when {
                tvPickerTargetState.value != RomDetailsTvPickerTarget.NONE -> {
                    tvPickerTargetState.value = RomDetailsTvPickerTarget.NONE
                    true
                }
                pendingImportSaveUriState.value != null -> {
                    pendingImportSaveUriState.value = null
                    true
                }
                showRaLoginState.value -> {
                    showRaLoginState.value = false
                    true
                }
                showFullCoverState.value -> {
                    showFullCoverState.value = false
                    true
                }
                else -> {
                    onBackPressedDispatcher.onBackPressed()
                    true
                }
            }
        },
    )

    private fun handlePatchUri(uri: Uri) {
        if (romState.value == null) return
        DirectoryPickerContract.takePersistableUriPermissionSafe(contentResolver, uri)
        updateCurrentRom { it.copy(softPatchUri = uri.toString()) }
        Toast.makeText(this, getString(R.string.toast_patch_linked), Toast.LENGTH_SHORT).show()
    }

    private fun handleCoverUri(uri: Uri) {
        val rom = romState.value ?: return
        lifecycleScope.launch {
            val saved = BoxArtRepository.saveCustomCover(this@RomDetailsActivity, rom, uri)
            if (saved != null) {
                boxArtPathState.value = saved
                hasCustomCoverState.value = true
                Toast.makeText(this@RomDetailsActivity, getString(R.string.custom_cover_updated), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@RomDetailsActivity, getString(R.string.custom_cover_error), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun launchFilePicker(
        launcher: ActivityResultLauncher<Array<String>>,
        mimeTypes: Array<String>,
        tvTarget: RomDetailsTvPickerTarget,
    ) {
        if (StormTvMode.isTv(this)) {
            tvPickerTargetState.value = tvTarget
        } else {
            StormFolderPickerLogic.safeLaunchSaf(launcher, mimeTypes) {
                tvPickerTargetState.value = tvTarget
            }
        }
    }

    private val patchPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handlePatchUri(uri)
    }

    private val coverPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handleCoverUri(uri)
    }

    private val saveImportPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingImportSaveUriState.value = uri
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        AppThemeManager.applyEdgeToEdgeTheme(this)

        val parsed = intent.getStringExtra(EXTRA_ROM_JSON)?.let { raw ->
            runCatching { json.decodeFromString<RomEntry>(raw) }.getOrNull()
        }
        if (parsed == null) {
            finish()
            return
        }

        // Pull latest cached copy in case it was updated elsewhere
        val latest = N64Prefs.getCachedRoms().firstOrNull { it.uriString == parsed.uriString } ?: parsed
        romState.value = latest

        val initialTab = intent.getStringExtra(EXTRA_INITIAL_TAB)?.let { name ->
            runCatching { RomDetailsTab.valueOf(name) }.getOrNull()
        } ?: RomDetailsTab.OVERVIEW

        refreshArtAndSaveState(latest)
        loadRaSession(latest)

        setContent {
            ProvideStormTvMode {
                StormWatermelonTheme {
                    val fm = LocalFocusManager.current
                    SideEffect { activeFocusManager = fm }
                    val rom = romState.value ?: return@StormWatermelonTheme
                    val installedMeta = remember(rom.uriString) {
                        N64Prefs.getSgwInstalledMeta()[rom.uriString]
                    }
                    val isRaLoggedIn = N64Prefs.getRaUsername().isNotBlank() && N64Prefs.getRaToken().isNotBlank()

                    RomDetailsScreen(
                        rom = rom,
                        boxArtPath = boxArtPathState.value,
                        hasCustomCover = hasCustomCoverState.value,
                        hasSaveFile = hasSaveFileState.value,
                        installedMeta = installedMeta,
                        initialTab = initialTab,
                        isRaLoggedIn = isRaLoggedIn,
                        raSession = raSessionState.value,
                        raLoading = raLoadingState.value,
                        onNavigateBack = { finish() },
                        onLaunchRom = { launchRom(rom) },
                        onToggleFavorite = { updateCurrentRom { it.copy(isFavorite = !it.isFavorite) } },
                        onSetCustomName = { name -> updateCurrentRom { it.copy(customName = name) } },
                        onSetCoreOverride = { ov -> updateCurrentRom { it.copy(coreOverride = ov) } },
                        onPickSoftPatch = {
                            launchFilePicker(patchPicker, arrayOf("*/*"), RomDetailsTvPickerTarget.PATCH)
                        },
                        onClearSoftPatch = { updateCurrentRom { it.copy(softPatchUri = "") } },
                        onPickCustomCover = {
                            launchFilePicker(coverPicker, arrayOf("image/*"), RomDetailsTvPickerTarget.COVER)
                        },
                        onRefreshAutoCover = { refreshAutoCover(rom) },
                        onResetCustomCover = { resetCustomCover(rom) },
                        onOpenFullScreenCover = { showFullCoverState.value = true },
                        onSendSaveFile = { RomSaveFileManager.shareSaveFile(this, rom) },
                        onImportSaveFile = {
                            launchFilePicker(saveImportPicker, arrayOf("*/*"), RomDetailsTvPickerTarget.SAVE_IMPORT)
                        },
                        onResetPlayStats = {
                            updateCurrentRom { it.copy(lastPlayedEpochMs = 0L, totalPlaySeconds = 0L) }
                        },
                        onOpenRaLogin = { showRaLoginState.value = true },
                        onRetryRaLoad = { loadRaSession(rom) },
                    )

                    sgwStreamProgressState.value?.let { progress ->
                        SgwDirectPlayStreamOverlay(progress = progress, onCancel = { sgwStreamJobState.value?.cancel(); sgwStreamJobState.value = null; sgwStreamProgressState.value = null })
                    }

                    if (showFullCoverState.value) {
                        FullScreenCoverDialog(
                            rom = rom,
                            boxArtPath = boxArtPathState.value,
                            hasCustomCover = hasCustomCoverState.value,
                            onPickCustomCover = {
                                launchFilePicker(coverPicker, arrayOf("image/*"), RomDetailsTvPickerTarget.COVER)
                            },
                            onResetCustomCover = { resetCustomCover(rom) },
                            onDismiss = { showFullCoverState.value = false },
                        )
                    }

                    if (showRaLoginState.value) {
                        RetroAchievementsAccountDialog(
                            onDismiss = {
                                showRaLoginState.value = false
                                romState.value?.let { loadRaSession(it) }
                            },
                        )
                    }

                    pendingImportSaveUriState.value?.let { importUri ->
                        val colors = watermelon
                        val title = rom.formattedTitle(N64Prefs.coreConfigState.value.romDisplayNameMode == 1)
                        StormDsCompactConfirmDialog(
                            onDismiss = { pendingImportSaveUriState.value = null },
                            onConfirm = {
                                pendingImportSaveUriState.value = null
                                lifecycleScope.launch {
                                    val res = RomSaveFileManager.validateAndImportSaveFile(this@RomDetailsActivity, rom, importUri)
                                    val msgRes = when (res) {
                                        RomSaveFileManager.ImportResult.SUCCESS -> {
                                            hasSaveFileState.value = true
                                            R.string.rom_save_file_import_success
                                        }
                                        RomSaveFileManager.ImportResult.INVALID_FILE -> R.string.rom_save_file_import_invalid
                                        RomSaveFileManager.ImportResult.FAILED -> R.string.rom_save_file_import_failed
                                    }
                                    Toast.makeText(this@RomDetailsActivity, getString(msgRes), Toast.LENGTH_SHORT).show()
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

                    when (tvPickerTargetState.value) {
                        RomDetailsTvPickerTarget.PATCH -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("ips", "ups", "bps"),
                            onSelectUri = ::handlePatchUri,
                            onDismiss = { tvPickerTargetState.value = RomDetailsTvPickerTarget.NONE },
                        )
                        RomDetailsTvPickerTarget.COVER -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("png", "webp", "jpg", "jpeg"),
                            onSelectUri = ::handleCoverUri,
                            onDismiss = { tvPickerTargetState.value = RomDetailsTvPickerTarget.NONE },
                        )
                        RomDetailsTvPickerTarget.SAVE_IMPORT -> StormFolderPickerDialog(
                            mode = StormPickerMode.FILE,
                            allowedExtensions = setOf("sav", "srm", "eep", "sra", "fla", "mpk", "bin"),
                            onSelectUri = { uri -> pendingImportSaveUriState.value = uri },
                            onDismiss = { tvPickerTargetState.value = RomDetailsTvPickerTarget.NONE },
                        )
                        RomDetailsTvPickerTarget.NONE -> {}
                    }
                }
            }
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
        supportActionBar?.hide()
        AppThemeManager.applyImmersiveFullscreen(this)
        romState.value?.let { cur ->
            val refreshed = N64Prefs.getCachedRoms().firstOrNull { it.uriString == cur.uriString } ?: cur
            romState.value = refreshed
            refreshArtAndSaveState(refreshed)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    private fun updateCurrentRom(transform: (RomEntry) -> RomEntry) {
        val current = romState.value ?: return
        val updatedEntry = transform(current)
        if (current.isCloudSgw || current.uriString.startsWith("sgw://")) {
            if (updatedEntry.isFavorite != current.isFavorite) {
                N64Prefs.toggleCloudSgwFavorite(current.uriString)
                romState.value = current.copy(isFavorite = updatedEntry.isFavorite)
            }
            return
        }
        romState.value = updatedEntry
        RomRepository.updateRomInCache(current.uriString, transform)
    }

    private fun refreshArtAndSaveState(rom: RomEntry) {
        val cfg = N64Prefs.coreConfigState.value
        lifecycleScope.launch(Dispatchers.IO) {
            val custom = BoxArtRepository.hasCustomCover(this@RomDetailsActivity, rom)
            val saveExists = RomSaveFileManager.hasSaveFile(this@RomDetailsActivity, rom)
            val cached = BoxArtRepository.getCachedBoxArtPath(
                this@RomDetailsActivity,
                rom,
                allowLibretro = cfg.showLibretroCovers,
                allowRa = cfg.showRaCovers,
            )
            withContext(Dispatchers.Main) {
                hasCustomCoverState.value = custom
                hasSaveFileState.value = saveExists
                boxArtPathState.value = cached
            }
        }
    }

    private fun refreshAutoCover(rom: RomEntry) {
        lifecycleScope.launch {
            val path = BoxArtRepository.fetchOrGetBoxArt(
                this@RomDetailsActivity,
                rom,
                useLibretro = true,
                useRa = N64Prefs.coreConfigState.value.showRaCovers,
                forceRefresh = true,
            )
            if (path != null) {
                boxArtPathState.value = path
                Toast.makeText(this@RomDetailsActivity, getString(R.string.toast_cover_updated), Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@RomDetailsActivity, getString(R.string.toast_cover_not_found), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun resetCustomCover(rom: RomEntry) {
        lifecycleScope.launch(Dispatchers.IO) {
            val removed = BoxArtRepository.clearCustomCover(this@RomDetailsActivity, rom)
            val cfg = N64Prefs.coreConfigState.value
            val fallback = BoxArtRepository.getCachedBoxArtPath(
                this@RomDetailsActivity,
                rom,
                allowLibretro = cfg.showLibretroCovers,
                allowRa = cfg.showRaCovers,
            )
            withContext(Dispatchers.Main) {
                hasCustomCoverState.value = false
                boxArtPathState.value = fallback
                if (removed) {
                    Toast.makeText(this@RomDetailsActivity, getString(R.string.custom_cover_removed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun loadRaSession(rom: RomEntry) {
        if (N64Prefs.getRaUsername().isBlank() || N64Prefs.getRaToken().isBlank()) {
            raSessionState.value = null
            raLoadingState.value = false
            return
        }
        raLoadingState.value = true
        lifecycleScope.launch {
            val hash = withContext(Dispatchers.IO) {
                if (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) return@withContext rom.md5
                val uri = runCatching { Uri.parse(rom.uriString) }.getOrNull() ?: return@withContext rom.md5
                val f = RomRepository.materializeUriToCache(this@RomDetailsActivity, uri, "ra_details")
                val computed = f?.let { NativeCore.nativeComputeRaHash(it.absolutePath, rom.platform) }
                f?.delete()
                computed ?: rom.md5
            }
            raSessionState.value = RetroAchievementsClient.lookupGameSession(hash)
            raLoadingState.value = false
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
}
