package com.stormn64.emulator.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormn64.emulator.BuildConfig
import com.stormn64.emulator.R
import com.stormn64.emulator.data.BoxArtRepository
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.AppOrientation
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.ui.common.StormChoiceOption
import com.stormn64.emulator.ui.common.StormDsPreferenceCard
import com.stormn64.emulator.ui.common.StormDsPreferenceCategory
import com.stormn64.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormn64.emulator.ui.common.StormSettingsChoiceDialog
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.ACCENT_PRESETS
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.watermelon
import com.stormn64.emulator.utils.RemovableStorageHelper
import com.stormn64.emulator.utils.StorageVolumeKind
import com.stormn64.emulator.vulkandriver.GraphicsTelemetry
import ru.stormgames.n64.NativeCore

@Composable
internal fun SettingsSaveFilesSection(
    cfg: N64CoreConfig,
    onUpdateConfig: ((N64CoreConfig) -> N64CoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
) {
    val periodicSub = if (cfg.periodicAutoSaveMin <= 0) {
        stringResource(R.string.off_label)
    } else {
        stringResource(R.string.save_periodic_min_fmt, cfg.periodicAutoSaveMin)
    }
    StormDsPreferenceCategory(stringResource(R.string.set_save_files))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.save_auto_exit_title),
        summary = stringResource(R.string.save_auto_exit_sub),
        checked = cfg.autoSaveOnExit,
        onCheckedChange = { c -> onUpdateConfig { it.copy(autoSaveOnExit = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.save_auto_load_title),
        summary = stringResource(R.string.save_auto_load_sub),
        checked = cfg.autoLoadOnStart,
        onCheckedChange = { c -> onUpdateConfig { it.copy(autoLoadOnStart = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.save_periodic_title),
        summary = periodicSub,
        onClick = { onOpenChoice(SettingsChoiceKind.PERIODIC_SAVE) },
    )

    StormDsPreferenceCategory(stringResource(R.string.save_sram_info_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.save_sram_info_title),
        summary = stringResource(R.string.save_sram_info_sub),
    )
}

@Composable
internal fun SettingsLibrarySection(
    cfg: N64CoreConfig,
    onUpdateConfig: ((N64CoreConfig) -> N64CoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onAddRomFolder: (Uri?) -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    val romFolders = N64Prefs.romFoldersState.value
    val cardStyleLabel = when (AppThemeManager.cardStyleState.value) {
        "3d_boxart" -> stringResource(R.string.card_style_3d)
        "flat_minimal" -> stringResource(R.string.card_style_minimal)
        else -> stringResource(R.string.card_style_glass)
    }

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
                    val delSrc = remember(uriStr) { MutableInteractionSource() }
                    IconButton(
                        interactionSource = delSrc,
                        modifier = Modifier.stormTvFocusRing(delSrc, shape = RoundedCornerShape(10.dp)),
                        onClick = {
                            runCatching {
                                context.contentResolver.releasePersistableUriPermission(
                                    Uri.parse(uriStr),
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                )
                            }
                            N64Prefs.removeRomFolder(uriStr)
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
    val storageVolumes = remember(context) { RemovableStorageHelper.listStorageVolumes(context) }
    var showVolumeDialog by remember { mutableStateOf(false) }
    StormDsPreferenceCard(
        title = stringResource(R.string.storage_volumes_quick_title),
        summary = stringResource(R.string.storage_volumes_quick_summary),
        onClick = { showVolumeDialog = true },
    )
    if (showVolumeDialog) {
        val volOpts = storageVolumes.map { vol ->
            val kTitle = when (vol.kind) {
                StorageVolumeKind.INTERNAL -> stringResource(R.string.storage_volume_internal)
                StorageVolumeKind.MICRO_SD -> stringResource(R.string.storage_volume_microsd)
                StorageVolumeKind.USB_OTG -> stringResource(R.string.storage_volume_usb)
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

    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.sgw_direct_play_title),
        summary = stringResource(R.string.sgw_direct_play_sub),
        checked = cfg.sgwDirectPlayEnabled,
        onCheckedChange = { c -> onUpdateConfig { it.copy(sgwDirectPlayEnabled = c) } },
    )

    StormDsPreferenceCategory(stringResource(R.string.sec_covers))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_libretro_covers),
        summary = stringResource(R.string.toggle_libretro_covers_sub),
        checked = cfg.showLibretroCovers,
        onCheckedChange = { c -> onUpdateConfig { it.copy(showLibretroCovers = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_ra_covers),
        summary = stringResource(R.string.toggle_ra_covers_sub),
        checked = cfg.showRaCovers,
        onCheckedChange = { c -> onUpdateConfig { it.copy(showRaCovers = c) } },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.clear_cover_cache),
        summary = "Libretro + RetroAchievements",
        onClick = {
            val removed = BoxArtRepository.clearAllCachedCovers(context)
            N64Prefs.coverCacheGenState.value++
            Toast.makeText(context, resources.getString(R.string.toast_covers_cleared, removed), Toast.LENGTH_SHORT).show()
        },
    )

    StormDsPreferenceCategory(stringResource(R.string.sec_badges))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_region_badge),
        checked = cfg.showRegionBadge,
        onCheckedChange = { c -> onUpdateConfig { it.copy(showRegionBadge = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_hw_badges),
        checked = cfg.showHardwareBadges,
        onCheckedChange = { c -> onUpdateConfig { it.copy(showHardwareBadges = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.toggle_ra_badge),
        checked = cfg.showRaBadge,
        onCheckedChange = { c -> onUpdateConfig { it.copy(showRaBadge = c) } },
    )

    StormDsPreferenceCategory(stringResource(R.string.card_style_title))
    StormDsPreferenceCard(
        title = stringResource(R.string.card_style_title),
        summary = cardStyleLabel,
        onClick = { onOpenChoice(SettingsChoiceKind.CARD_STYLE) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.display_name_mode),
        summary = stringResource(if (cfg.romDisplayNameMode == 1) R.string.display_name_header else R.string.display_name_file),
        onClick = { onOpenChoice(SettingsChoiceKind.DISPLAY_NAME) },
    )
}

@Composable
internal fun SettingsGeneralSection(
    cfg: N64CoreConfig,
    onUpdateConfig: ((N64CoreConfig) -> N64CoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onExportBackup: () -> Unit,
    onRequestResetAll: () -> Unit,
) {
    val fpsPositionResList = listOf(
        R.string.fps_pos_top_left,
        R.string.fps_pos_top_right,
        R.string.fps_pos_bottom_left,
        R.string.fps_pos_bottom_right,
    )
    val langDisplayOptions = buildLanguageDisplayOptions()
    val activeLangTriple = langDisplayOptions.firstOrNull { it.first == cfg.appLanguage } ?: langDisplayOptions.first()
    val currentOrientation = AppOrientation.fromPrefValue(cfg.appOrientation)
    val orientationLabel = stringResource(
        when (currentOrientation) {
            AppOrientation.PORTRAIT -> R.string.app_orientation_portrait
            AppOrientation.LANDSCAPE -> R.string.app_orientation_landscape
            AppOrientation.AUTO -> R.string.app_orientation_auto
        },
    )
    val activeAccent = ACCENT_PRESETS.firstOrNull { it.key == AppThemeManager.accentColorState.value } ?: ACCENT_PRESETS.first()

    StormDsPreferenceCategory(stringResource(R.string.gen_cat_appearance))
    StormDsPreferenceCard(
        title = stringResource(R.string.themes_title),
        summary = themeOptionLabel(AppThemeManager.themeState.value),
        onClick = { onOpenChoice(SettingsChoiceKind.THEME) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.accents_title),
        summary = activeAccent.localizedLabel(),
        onClick = { onOpenChoice(SettingsChoiceKind.ACCENT) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.app_orientation_title),
        summary = orientationLabel,
        onClick = { onOpenChoice(SettingsChoiceKind.ORIENTATION) },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.language_title),
        summary = "${activeLangTriple.second} ${activeLangTriple.third}",
        onClick = { onOpenChoice(SettingsChoiceKind.LANGUAGE) },
    )

    StormDsPreferenceCategory(stringResource(R.string.gen_cat_pause))
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.pause_extended_menu),
        summary = stringResource(R.string.general_extended_pause_sub),
        checked = cfg.extendedPauseMenu,
        onCheckedChange = { c -> onUpdateConfig { it.copy(extendedPauseMenu = c) } },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.fps_counter_title),
        summary = stringResource(R.string.fps_counter_sub),
        checked = cfg.showFpsCounter,
        onCheckedChange = { c -> onUpdateConfig { it.copy(showFpsCounter = c) } },
    )
    if (cfg.showFpsCounter) {
        StormDsPreferenceCard(
            title = stringResource(R.string.fps_position_title),
            summary = stringResource(fpsPositionResList[cfg.fpsCounterPosition.coerceIn(0, 3)]),
            onClick = { onOpenChoice(SettingsChoiceKind.FPS_POSITION) },
        )
    }

    StormDsPreferenceCategory(stringResource(R.string.gen_cat_backup))
    StormDsPreferenceCard(
        title = stringResource(R.string.export_backup),
        summary = stringResource(R.string.export_backup_sub),
        onClick = onExportBackup,
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.reset_all_settings),
        summary = stringResource(R.string.reset_all_settings_sub),
        onClick = onRequestResetAll,
    )
}

@Composable
internal fun SettingsAboutSection(
    cfg: N64CoreConfig,
    gfxTelemetry: GraphicsTelemetry,
    librashaderReady: Boolean,
    updateStatus: String?,
    onUpdateConfig: ((N64CoreConfig) -> N64CoreConfig) -> Unit,
    onOpenChoice: (SettingsChoiceKind) -> Unit,
    onManualUpdateCheck: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val cleanAppVer = remember { BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V") }
    val cleanCoreVer = runCatching { NativeCore.nativeVersion() }
        .getOrDefault(cleanAppVer)
        .trim()
        .removePrefix("v")
        .removePrefix("V")
    val vkSupported = gfxTelemetry.vulkanSupported
    val vkGpuName = gfxTelemetry.gpuName

    StormDsPreferenceCategory(stringResource(R.string.set_about_title))
    StormDsPreferenceCard(title = "STORM N64", summary = stringResource(R.string.about_app_desc))
    StormDsPreferenceCard(
        title = stringResource(R.string.about_version_title),
        summary = "$cleanAppVer (${BuildConfig.VERSION_CODE}) | Core $cleanCoreVer",
    )
    val vkVerVal = gfxTelemetry.vulkanDeviceApi.ifBlank { gfxTelemetry.vulkanInstanceApi }.ifBlank { "1.0" }
    val vkApiDiag = if (vkSupported) stringResource(R.string.vid_min_vk_fmt, vkVerVal) else stringResource(R.string.vid_vk_not_supported)
    val glesApiDiag = stringResource(R.string.vid_min_gles_fmt, gfxTelemetry.glesVersion)
    StormDsPreferenceCard(
        title = stringResource(R.string.about_device_info_title),
        summary = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) | ${N64Prefs.detectedPrimaryAbi} | ${N64Prefs.detectedTotalRamMb} MB | $glesApiDiag | $vkApiDiag",
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.about_copy_diagnostics),
        summary = stringResource(R.string.about_copy_diagnostics_sub),
        onClick = {
            val diag = buildString {
                appendLine("App: STORM N64 $cleanAppVer (${BuildConfig.VERSION_CODE})")
                appendLine("Core: $cleanCoreVer")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
                appendLine("ABI: ${N64Prefs.detectedPrimaryAbi}, RAM: ${N64Prefs.detectedTotalRamMb} MB")
                appendLine("GPU: ${vkGpuName.ifBlank { "Unknown" }}")
                appendLine("OpenGL: ${gfxTelemetry.glesVersion} (min 3.0), Vulkan: $vkApiDiag")
                appendLine("Renderer: ${if (cfg.graphicsBackend == 1 && vkSupported) "Vulkan" else "OpenGL"}, Librashader: $librashaderReady")
            }.trim()
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("STORM N64 Diagnostics", diag))
            Toast.makeText(context, resources.getString(R.string.about_diagnostics_copied), Toast.LENGTH_SHORT).show()
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.about_github_title),
        summary = "github.com/ReiKatari/STORM_N64",
        onClick = {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ReiKatari/STORM_N64"))) }
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.about_sgw_title),
        summary = stringResource(R.string.about_sgw_sub),
        onClick = {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://stormgamesworld.ru/programs?repo=STORM_N64"))) }
        },
    )
    StormDsPreferenceCard(
        title = stringResource(R.string.about_privacy_policy),
        summary = stringResource(R.string.about_privacy_policy_sub),
        onClick = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ReiKatari/STORM_N64/blob/main/PRIVACY_POLICY.md")))
            }
        },
    )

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
        onClick = onManualUpdateCheck,
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.auto_check_updates),
        summary = stringResource(R.string.auto_check_updates_summary),
        checked = cfg.autoCheckUpdates,
        onCheckedChange = { c -> onUpdateConfig { it.copy(autoCheckUpdates = c) } },
    )
    if (cfg.autoCheckUpdates) {
        StormDsPreferenceCard(
            title = stringResource(R.string.update_channel_title),
            summary = stringResource(R.string.update_channel_stable),
            onClick = { onOpenChoice(SettingsChoiceKind.UPDATE_CHANNEL) },
        )
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.update_source_default),
        summary = updateSourceLabel,
        onClick = { onOpenChoice(SettingsChoiceKind.UPDATE_SOURCE) },
    )
    StormDsSwitchPreferenceCard(
        title = stringResource(R.string.auto_check_game_updates),
        summary = stringResource(R.string.auto_check_game_updates_sub),
        checked = cfg.autoCheckGameUpdates,
        onCheckedChange = { c -> onUpdateConfig { it.copy(autoCheckGameUpdates = c) } },
    )

    StormDsPreferenceCategory(stringResource(R.string.about_cat_credits))
    val creditsList = listOf(
        "Mupen64Plus" to "GPL-2.0 - Nintendo 64, 64DD, iQue Player & Aleck 64 core",
        "GLideN64" to "GPL-2.0 - Hardware-accelerated N64 RDP graphics plugin",
        "ParaLLEl-RDP & Angrylion" to "MIT / Public Domain - Cycle-accurate Vulkan & software RDP renderers",
        "CXD4" to "CC0 / Public Domain - Low-level N64 RSP audio & graphics co-processor",
        "Duimon-Mega-Bezel & HSM Mega Bezel" to "GPL-3.0 - 4K CRT, PVM & console hardware bezels",
        "libadrenotools & Turnip / Mesa" to "MIT - Custom Qualcomm Adreno Vulkan driver loader",
        "rcheevos" to "MIT - RetroAchievements runtime & memory evaluation",
        "Oboe" to "Apache-2.0 - Low-latency Android C++ audio engine",
        "librashader" to "MPL-2.0/GPL-3.0 - RetroArch .slangp shader runtime",
        "Coil" to "Apache-2.0 - Asynchronous box art image loading",
        "Jetpack Compose" to "Apache-2.0 - Declarative Material UI toolkit",
    )
    creditsList.forEach { (libName, desc) ->
        StormDsPreferenceCard(title = libName, summary = desc)
    }
    StormDsPreferenceCard(
        title = stringResource(R.string.about_third_party_licenses),
        summary = stringResource(R.string.about_third_party_licenses_sub),
        onClick = {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ReiKatari/STORM_N64/blob/main/THIRD_PARTY_LICENSES.md")))
            }
        },
    )
}
