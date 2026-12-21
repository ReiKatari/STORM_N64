package com.stormn64.emulator.ui.settings

import android.content.Context
import android.net.Uri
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.BuildConfig
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.ui.common.StormDsPreferenceCard
import com.stormn64.emulator.ui.common.StormDsPreferenceCategory
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.Theme
import com.stormn64.emulator.ui.theme.watermelon
import ru.stormgames.n64.NativeCore

internal enum class SettingsPage {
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

internal data class SettingsSearchEntry(
    val title: String,
    val summary: String,
    val categoryTitle: String,
    val page: SettingsPage,
    val icon: ImageVector,
)

internal enum class SettingsChoiceKind {
    STORM_COMPILER_MODE,
    OPTIMIZATION_PROFILE,
    CPU_CORE,
    RDP_PLUGIN,
    RSP_PLUGIN,
    EXPANSION_PAK_MODE,
    NATIVE_RES_FACTOR,
    COUNT_PER_OP,
    PAK_PORT_1,
    PAK_PORT_2,
    PAK_PORT_3,
    PAK_PORT_4,
    REGION_OVERRIDE,
    SHADER_SYSTEM,
    SHADER_PRESET,
    CONTROLS_SYSTEM,
    COLOR_CORRECTION,
    FRAME_SKIP,
    RUN_AHEAD,
    RESOLUTION_SCALE,
    ASPECT_MODE,
    AUDIO_HIGHPASS,
    RENDERER,
    FSR_QUALITY,
    DEPTH3D_MODE,
    DEPTH3D_STRENGTH,
    UPSCALER,
    AUDIO_LATENCY,
    AUDIO_STEREO_PANORAMA,
    AUDIO_INTERP,
    RIGHT_STICK_MAPPING,
    FAST_FORWARD_SPEED,
    REWIND_SPEED,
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

internal val N64_RESOLUTION_SCALES_4_3 = listOf(
    1 to "320x240",
    2 to "640x480",
    3 to "1280x960",
    4 to "2560x1920",
)

internal val N64_RESOLUTION_SCALES_16_9 = listOf(
    1 to "640x360",
    2 to "960x540",
    3 to "1280x720",
    4 to "1920x1080",
)

internal fun n64ResolutionScales(widescreen169: Boolean): List<Pair<Int, String>> =
    if (widescreen169) N64_RESOLUTION_SCALES_16_9 else N64_RESOLUTION_SCALES_4_3

@Composable
internal fun buildLanguageDisplayOptions(): List<Triple<String, String, String>> = listOf(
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

@Composable
internal fun compilerModeLabel(cfg: N64CoreConfig): String = stringResource(
    when (if (cfg.enableStormCompiler) cfg.stormCompilerMode.coerceIn(0, 5) else NativeCore.COMPILER_ACCURACY) {
        NativeCore.COMPILER_LOW_LATENCY -> R.string.storm_compiler_mode_low_latency
        NativeCore.COMPILER_BALANCED -> R.string.storm_compiler_mode_balanced
        NativeCore.COMPILER_PERFORMANCE -> R.string.storm_compiler_mode_performance
        NativeCore.COMPILER_MAXIMUM -> R.string.storm_compiler_mode_maximum
        NativeCore.COMPILER_ACCURACY -> R.string.storm_compiler_mode_accuracy
        else -> R.string.storm_compiler_mode_auto
    },
)

@Composable
internal fun rdpPluginLabel(plugin: Int): String = when (plugin) {
    NativeCore.RDP_GLIDEN64 -> "${NativeCore.CORE_BRAND_NAME} (${stringResource(R.string.n64_rdp_gliden64)})"
    NativeCore.RDP_PARALLEL -> "${NativeCore.CORE_BRAND_NAME} (${stringResource(R.string.n64_rdp_parallel)})"
    NativeCore.RDP_ANGRYLION -> "${NativeCore.CORE_BRAND_NAME} (${stringResource(R.string.n64_rdp_angrylion)})"
    else -> stringResource(R.string.auto)
}

@Composable
internal fun rspPluginLabel(plugin: Int): String = when (plugin) {
    1 -> stringResource(R.string.n64_rsp_hle)
    2 -> stringResource(R.string.n64_rsp_cxd4)
    else -> stringResource(R.string.auto)
}

@Composable
internal fun cpuCoreLabel(cpuCore: Int): String = when (cpuCore) {
    NativeCore.CPU_DYNAREC -> NativeCore.COMPILER_BRAND_NAME
    NativeCore.CPU_CACHED_INTERP -> stringResource(R.string.n64_cpu_cached_interp)
    NativeCore.CPU_PURE_INTERP -> stringResource(R.string.n64_cpu_pure_interp)
    else -> stringResource(R.string.auto)
}

@Composable
internal fun pakModeLabel(pakMode: Int): String = stringResource(
    when (pakMode) {
        NativeCore.PAK_NONE -> R.string.n64_pak_none
        NativeCore.PAK_RUMBLE -> R.string.n64_pak_rumble
        NativeCore.PAK_TRANSFER -> R.string.n64_pak_transfer
        else -> R.string.n64_pak_mempak
    },
)

@Composable
internal fun themeOptionLabel(theme: Theme): String = stringResource(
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
internal fun SettingsHeaderBar(
    currentPage: SettingsPage,
    launchedInGame: Boolean,
    onReturnToGame: () -> Unit,
    onOpenSearch: () -> Unit,
    transparentBg: Boolean = false,
) {
    val colors = watermelon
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (transparentBg) Color.Transparent else colors.bg)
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
                val returnSrc = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.greenDim)
                        .border(1.dp, colors.green, RoundedCornerShape(8.dp))
                        .stormTvFocusRing(returnSrc, shape = RoundedCornerShape(8.dp))
                        .clickable(interactionSource = returnSrc, indication = LocalIndication.current, onClick = onReturnToGame)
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
                val searchSrc = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onOpenSearch,
                    interactionSource = searchSrc,
                    modifier = Modifier.size(36.dp).stormTvFocusRing(searchSrc, shape = RoundedCornerShape(10.dp)),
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
}

@Composable
internal fun SettingsHomeContent(
    cfg: N64CoreConfig,
    vkSupported: Boolean,
    isTabletTwoCol: Boolean,
    firstCardFocusRequester: FocusRequester? = null,
    onNavigatePage: (SettingsPage) -> Unit,
) {
    val cleanAppVer = BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V")
    val cModeLabel = compilerModeLabel(cfg)
    val systemLiveSub = "STORM CORE \u2022 ${if (cfg.enableStormCompiler) cModeLabel else "${cfg.cpuOverclockPct}%"}"
    val rendererShort = if (cfg.graphicsBackend == 1 && vkSupported) "Vulkan" else "OpenGL"
    val resScales = n64ResolutionScales(cfg.widescreen169)
    val activeResDim = resScales.firstOrNull { it.first == cfg.resolutionScale.coerceIn(1, 4) }?.second ?: resScales.first().second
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
    val folderCount = N64Prefs.romFoldersState.value.size
    val cardStyleLabel = when (AppThemeManager.cardStyleState.value) {
        "3d_boxart" -> stringResource(R.string.card_style_3d)
        "flat_minimal" -> stringResource(R.string.card_style_minimal)
        else -> stringResource(R.string.card_style_glass)
    }
    val libraryLiveSub = "${stringResource(R.string.rom_folders_count_fmt, folderCount)} \u2022 $cardStyleLabel"
    val activeThemeName = themeOptionLabel(AppThemeManager.themeState.value)
    val langOptions = buildLanguageDisplayOptions()
    val langTagLabel = langOptions.firstOrNull { it.first == cfg.appLanguage }?.third
        ?: stringResource(R.string.language_system)
    val generalLiveSub = "$activeThemeName \u2022 $langTagLabel"
    val channelLabel = stringResource(R.string.update_channel_stable)
    val aboutLiveSub = "STORM N64 $cleanAppVer \u2022 $channelLabel"
    val raUser = N64Prefs.getRaUsername()
    val raLiveSub = if (raUser.isNotBlank() && N64Prefs.getRaToken().isNotBlank()) {
        stringResource(R.string.ra_connected_as, "$raUser (${stringResource(R.string.unit_pts_fmt, N64Prefs.getRaPoints())})")
    } else {
        stringResource(R.string.ra_not_connected)
    }

    val renderCategory: @Composable (
        title: String,
        items: List<Triple<ImageVector, String, Pair<String, () -> Unit>>>,
        focusFirst: Boolean,
    ) -> Unit = { catTitle, items, focusFirst ->
        StormDsPreferenceCategory(catTitle)
        if (isTabletTwoCol) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                items.chunked(2).forEachIndexed { rIdx, pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEachIndexed { cIdx, (icon, title, subAndClick) ->
                            val reqMod = if (focusFirst && rIdx == 0 && cIdx == 0 && firstCardFocusRequester != null) {
                                Modifier.weight(1f).focusRequester(firstCardFocusRequester)
                            } else {
                                Modifier.weight(1f)
                            }
                            Box(modifier = reqMod) {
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
            items.forEachIndexed { idx, (icon, title, subAndClick) ->
                val reqMod = if (focusFirst && idx == 0 && firstCardFocusRequester != null) {
                    Modifier.focusRequester(firstCardFocusRequester)
                } else {
                    Modifier
                }
                Box(modifier = reqMod) {
                    StormDsPreferenceCard(title = title, summary = subAndClick.first, icon = icon, onClick = subAndClick.second)
                }
            }
        }
    }

    renderCategory(
        stringResource(R.string.cat_emulation_hardware),
        listOf(
            Triple(Icons.Filled.Memory, stringResource(R.string.set_system_title), systemLiveSub to { onNavigatePage(SettingsPage.SYSTEM) }),
            Triple(Icons.Filled.Videocam, stringResource(R.string.set_video_title), videoLiveSub to { onNavigatePage(SettingsPage.VIDEO) }),
            Triple(Icons.Filled.GraphicEq, stringResource(R.string.set_audio_title), audioLiveSub to { onNavigatePage(SettingsPage.AUDIO) }),
            Triple(Icons.Filled.Gamepad, stringResource(R.string.set_controls_title), controlsLiveSub to { onNavigatePage(SettingsPage.CONTROLS) }),
        ),
        true,
    )
    renderCategory(
        stringResource(R.string.cat_features_tools),
        listOf(
            Triple(Icons.Filled.EmojiEvents, stringResource(R.string.set_ra_title), raLiveSub to { onNavigatePage(SettingsPage.RETROACHIEVEMENTS) }),
            Triple(Icons.Filled.Cable, stringResource(R.string.set_multiplayer_title), stringResource(R.string.set_multiplayer_summary) to { onNavigatePage(SettingsPage.MULTIPLAYER) }),
        ),
        false,
    )
    renderCategory(
        stringResource(R.string.cat_library_saves),
        listOf(
            Triple(Icons.Filled.Folder, stringResource(R.string.set_library_title), libraryLiveSub to { onNavigatePage(SettingsPage.LIBRARY) }),
            Triple(Icons.Filled.Description, stringResource(R.string.set_save_files), saveFilesLiveSub to { onNavigatePage(SettingsPage.SAVE_FILES) }),
        ),
        false,
    )
    renderCategory(
        stringResource(R.string.cat_interface_info),
        listOf(
            Triple(Icons.Filled.Settings, stringResource(R.string.set_general_title), generalLiveSub to { onNavigatePage(SettingsPage.GENERAL) }),
            Triple(Icons.Filled.Info, stringResource(R.string.set_about_title), aboutLiveSub to { onNavigatePage(SettingsPage.ABOUT) }),
        ),
        false,
    )
}

internal fun actionLabelRes(action: PhysicalAction): Int = when (action) {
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

internal fun actionDisplayName(context: Context, action: PhysicalAction): String = when (action) {
    PhysicalAction.Z -> "Z"
    PhysicalAction.L -> "L"
    PhysicalAction.R -> "R"
    PhysicalAction.C_UP -> "C-Up"
    PhysicalAction.C_DOWN -> "C-Down"
    PhysicalAction.C_LEFT -> "C-Left"
    PhysicalAction.C_RIGHT -> "C-Right"
    else -> context.getString(actionLabelRes(action))
}

internal fun formatSafFolderLabel(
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
