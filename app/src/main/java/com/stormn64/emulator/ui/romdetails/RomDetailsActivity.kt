package com.stormn64.emulator.ui.romdetails

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.stormn64.emulator.R
import com.stormn64.emulator.data.BoxArtRepository
import com.stormn64.emulator.data.GbcaPrefs
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.data.RetroAchievementsClient
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.data.RomSaveFileManager
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.emulator.EmulatorActivity
import com.stormn64.emulator.ui.ra.RetroAchievementsAccountDialog
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.StormWatermelonTheme
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ru.stormgames.n64.NativeCore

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
    private val showRaLoginState = mutableStateOf(false)
    private val pendingImportSaveUriState = mutableStateOf<Uri?>(null)

    private val patchPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = romState.value ?: return@registerForActivityResult
        if (uri != null) {
            runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            updateCurrentRom { it.copy(softPatchUri = uri.toString()) }
            Toast.makeText(this, getString(R.string.toast_patch_linked), Toast.LENGTH_SHORT).show()
        }
    }

    private val coverPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val rom = romState.value ?: return@registerForActivityResult
        if (uri != null) {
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
        val latest = GbcaPrefs.getCachedRoms().firstOrNull { it.uriString == parsed.uriString } ?: parsed
        romState.value = latest

        val initialTab = intent.getStringExtra(EXTRA_INITIAL_TAB)?.let { name ->
            runCatching { RomDetailsTab.valueOf(name) }.getOrNull()
        } ?: RomDetailsTab.OVERVIEW

        refreshArtAndSaveState(latest)
        loadRaSession(latest)

        setContent {
            StormWatermelonTheme {
                val rom = romState.value ?: return@StormWatermelonTheme
                val installedMeta = remember(rom.uriString) {
                    GbcaPrefs.getSgwInstalledMeta()[rom.uriString]
                }
                val isRaLoggedIn = GbcaPrefs.getRaUsername().isNotBlank() && GbcaPrefs.getRaToken().isNotBlank()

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
                    onPickSoftPatch = { patchPicker.launch(arrayOf("*/*")) },
                    onClearSoftPatch = { updateCurrentRom { it.copy(softPatchUri = "") } },
                    onPickCustomCover = { coverPicker.launch(arrayOf("image/*")) },
                    onRefreshAutoCover = { refreshAutoCover(rom) },
                    onResetCustomCover = { resetCustomCover(rom) },
                    onOpenFullScreenCover = { showFullCoverState.value = true },
                    onSendSaveFile = { RomSaveFileManager.shareSaveFile(this, rom) },
                    onImportSaveFile = { saveImportPicker.launch(arrayOf("*/*")) },
                    onResetPlayStats = {
                        updateCurrentRom { it.copy(lastPlayedEpochMs = 0L, totalPlaySeconds = 0L) }
                    },
                    onOpenRaLogin = { showRaLoginState.value = true },
                    onRetryRaLoad = { loadRaSession(rom) },
                )

                if (showFullCoverState.value) {
                    FullScreenCoverDialog(
                        rom = rom,
                        boxArtPath = boxArtPathState.value,
                        hasCustomCover = hasCustomCoverState.value,
                        onPickCustomCover = { coverPicker.launch(arrayOf("image/*")) },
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
                    val title = rom.formattedTitle(GbcaPrefs.coreConfigState.value.romDisplayNameMode == 1)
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
            }
        }
    }

    override fun onResume() {
        super.onResume()
        supportActionBar?.hide()
        AppThemeManager.applyImmersiveFullscreen(this)
        romState.value?.let { cur ->
            val refreshed = GbcaPrefs.getCachedRoms().firstOrNull { it.uriString == cur.uriString } ?: cur
            romState.value = refreshed
            refreshArtAndSaveState(refreshed)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            AppThemeManager.applyImmersiveFullscreen(this)
        }
    }

    private fun updateCurrentRom(transform: (RomEntry) -> RomEntry) {
        val current = romState.value ?: return
        val updatedEntry = transform(current)
        romState.value = updatedEntry
        RomRepository.updateRomInCache(current.uriString, transform)
    }

    private fun refreshArtAndSaveState(rom: RomEntry) {
        val cfg = GbcaPrefs.coreConfigState.value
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
                useRa = GbcaPrefs.coreConfigState.value.showRaCovers,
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
            val cfg = GbcaPrefs.coreConfigState.value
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
        if (GbcaPrefs.getRaUsername().isBlank() || GbcaPrefs.getRaToken().isBlank()) {
            raSessionState.value = null
            raLoadingState.value = false
            return
        }
        raLoadingState.value = true
        lifecycleScope.launch {
            val hash = withContext(Dispatchers.IO) {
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
        val intent = Intent(this, EmulatorActivity::class.java).apply {
            putExtra(EmulatorActivity.EXTRA_ROM_JSON, json.encodeToString(rom))
        }
        startActivity(intent)
    }
}
