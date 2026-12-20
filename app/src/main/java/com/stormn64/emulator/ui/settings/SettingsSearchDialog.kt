package com.stormn64.emulator.ui.settings

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormn64.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.watermelon
import ru.stormgames.n64.NativeCore
import kotlin.math.roundToInt

@Composable
internal fun buildSettingsSearchIndex(
    cfg: N64CoreConfig,
    vkSupported: Boolean,
): List<SettingsSearchEntry> {
    val cModeLabel = compilerModeLabel(cfg)
    val systemLiveSub = "STORM CORE \u2022 ${if (cfg.enableStormCompiler) cModeLabel else "${cfg.cpuOverclockPct}%"}"
    val rendererShort = if (cfg.graphicsBackend == 1 && vkSupported) "Vulkan" else "OpenGL"
    val resScales = n64ResolutionScales(cfg.widescreen169)
    val activeResDim = resScales.firstOrNull { it.first == cfg.resolutionScale.coerceIn(1, 4) }?.second ?: resScales.first().second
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
    val periodicSub = if (cfg.periodicAutoSaveMin <= 0) stringResource(R.string.off_label) else stringResource(R.string.save_periodic_min_fmt, cfg.periodicAutoSaveMin)
    val folderCount = N64Prefs.romFoldersState.value.size
    val cardStyleLabel = when (AppThemeManager.cardStyleState.value) {
        "3d_boxart" -> stringResource(R.string.card_style_3d)
        "flat_minimal" -> stringResource(R.string.card_style_minimal)
        else -> stringResource(R.string.card_style_glass)
    }
    val libraryLiveSub = "${stringResource(R.string.rom_folders_count_fmt, folderCount)} \u2022 $cardStyleLabel"
    val activeThemeName = themeOptionLabel(AppThemeManager.themeState.value)
    val langTagLabel = buildLanguageDisplayOptions().firstOrNull { it.first == cfg.appLanguage }?.third
        ?: stringResource(R.string.language_system)
    val raUser = N64Prefs.getRaUsername()
    val raLiveSub = if (raUser.isNotBlank() && N64Prefs.getRaToken().isNotBlank()) {
        stringResource(R.string.ra_connected_as, "$raUser (${stringResource(R.string.unit_pts_fmt, N64Prefs.getRaPoints())})")
    } else {
        stringResource(R.string.ra_not_connected)
    }

    return listOf(
        SettingsSearchEntry(stringResource(R.string.enable_storm_compiler), stringResource(R.string.enable_storm_compiler_summary), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.storm_compiler_mode_title), cModeLabel, stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.opt_profile_title), systemLiveSub, stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_overclock), "${cfg.cpuOverclockPct}%", stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.n64_cpu_core_title), cpuCoreLabel(cfg.cpuCore), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.n64_rdp_plugin_title), rdpPluginLabel(cfg.rdpPlugin), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.n64_rsp_plugin_title), rspPluginLabel(cfg.rspPlugin), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.n64_expansion_pak_mode), stringResource(if (cfg.enableExpansionPak) R.string.n64_ram_8mb else R.string.n64_ram_4mb), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.n64_fb_emulation), stringResource(R.string.n64_fb_emulation_sub), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.n64_copy_color_rdram), stringResource(R.string.n64_copy_color_rdram_sub), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.n64_hw_lighting), stringResource(R.string.n64_hw_lighting_sub), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.n64_pak_title), pakModeLabel(cfg.pak1), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.n64_dd_mouse_mode), stringResource(R.string.n64_dd_mouse_mode_sub), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.sys_frame_skip), if (cfg.frameSkip == 0) stringResource(R.string.off_label) else "${cfg.frameSkip}", stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_run_ahead), if (cfg.runAheadFrames == 0) stringResource(R.string.off_label) else stringResource(R.string.unit_frames_short, cfg.runAheadFrames), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.sys_rewind), stringResource(R.string.sys_cat_cpu), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.rewind_speed_title), formatRewindSpeedLabel(cfg.rewindSpeedMultiplier), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.bios_manager_title), stringResource(R.string.bios_64dd_label), stringResource(R.string.set_system_title), SettingsPage.SYSTEM, Icons.Filled.Memory),
        SettingsSearchEntry(stringResource(R.string.vid_renderer_title), rendererShort, stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
        SettingsSearchEntry(stringResource(R.string.vk_mgr_title), stringResource(R.string.vid_vulkan_driver_cat), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tv),
        SettingsSearchEntry(stringResource(R.string.vid_scale), stringResource(R.string.vid_scale_native_res_fmt, cfg.resolutionScale, activeResDim), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.AspectRatio),
        SettingsSearchEntry(stringResource(R.string.vk_mgr_clear_cache), stringResource(R.string.vid_renderer_section), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.vid_upscaler), stringResource(R.string.vid_renderer_section), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.vid_aspect), stringResource(R.string.vid_renderer_section), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.AspectRatio),
        SettingsSearchEntry(stringResource(R.string.skin_bezel_unified_title), stringResource(R.string.skin_bezel_unified_desc), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.tv_calibration_title), stringResource(R.string.tv_calibration_desc), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.vid_shaders_and_filters), stringResource(R.string.vid_shader_preset), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.vid_color_correction_title), stringResource(R.string.vid_cat_color_effects), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Palette),
        SettingsSearchEntry(stringResource(R.string.n64_widescreen_169), stringResource(R.string.n64_widescreen_169_sub), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.AspectRatio),
        SettingsSearchEntry(stringResource(R.string.vid_depth3d_mode_title), stringResource(R.string.vid_depth3d_section), stringResource(R.string.set_video_title), SettingsPage.VIDEO, Icons.Filled.Tune),
        SettingsSearchEntry(stringResource(R.string.skin_title), controlsLiveSub, stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.overlay_left_handed_mode), controlsLiveSub, stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Gamepad),
        SettingsSearchEntry(stringResource(R.string.ff_speed_title), formatFastForwardLabel(cfg.fastForwardMultiplier, stringResource(R.string.ff_speed_unlimited)), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.rewind_speed_title), formatRewindSpeedLabel(cfg.rewindSpeedMultiplier), stringResource(R.string.set_controls_title), SettingsPage.CONTROLS, Icons.Filled.Speed),
        SettingsSearchEntry(stringResource(R.string.aud_enable), audioLiveSub, stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_mute_ff), stringResource(R.string.aud_cat_output), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_master), "${(cfg.masterVolume * 100).roundToInt()}%", stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.aud_latency_title), stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
        SettingsSearchEntry(stringResource(R.string.audio_stereo_panorama_title), if (cfg.audioStereoPanorama <= 0) stringResource(R.string.audio_stereo_panorama_off) else stringResource(R.string.audio_stereo_panorama_level, cfg.audioStereoPanorama.coerceIn(1, 12)), stringResource(R.string.set_audio_title), SettingsPage.AUDIO, Icons.Filled.GraphicEq),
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
}

@Composable
internal fun SettingsSearchModalDialog(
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
                Icon(imageVector = Icons.Filled.Search, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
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
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    )
                }
                if (query.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    val clearSrc = remember { MutableInteractionSource() }
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.clear),
                        tint = colors.text2,
                        modifier = Modifier
                            .size(18.dp)
                            .stormTvFocusRing(clearSrc, shape = CircleShape)
                            .clickable(interactionSource = clearSrc, indication = LocalIndication.current) { onQueryChange("") },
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
                    val rowSrc = remember(entry.title, entry.page) { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .stormTvFocusRing(rowSrc, shape = RoundedCornerShape(12.dp))
                            .clickable(interactionSource = rowSrc, indication = LocalIndication.current) { onSelectEntry(entry) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Icon(imageVector = entry.icon, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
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
