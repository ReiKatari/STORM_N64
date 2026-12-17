package com.stormn64.emulator.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.RightStickMapping
import com.stormn64.emulator.ui.common.ShaderGalleryCategory
import com.stormn64.emulator.ui.common.StormChoiceOption
import com.stormn64.emulator.ui.common.StormSettingsChoiceDialog
import com.stormn64.emulator.ui.common.StormShaderGalleryDialog
import com.stormn64.emulator.ui.emulator.overlay.FAST_FORWARD_RADIAL_SPEEDS
import com.stormn64.emulator.ui.emulator.overlay.REWIND_RADIAL_SPEEDS
import com.stormn64.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormn64.emulator.ui.emulator.overlay.isUnlimitedFastForward
import ru.stormgames.n64.NativeCore

@Composable
internal fun handleVideoAndControlChoiceDialogs(
    kind: SettingsChoiceKind,
    cfg: N64CoreConfig,
    vkSupported: Boolean,
    shaderTabSystem: ConsoleSystem,
    controlsTabSystem: ConsoleSystem,
    onUpdateConfig: ((N64CoreConfig) -> N64CoreConfig) -> Unit,
    onShaderSystemChange: (ConsoleSystem) -> Unit,
    onControlsSystemChange: (ConsoleSystem) -> Unit,
    onDismiss: () -> Unit,
): Boolean {
    when (kind) {
        SettingsChoiceKind.SHADER_SYSTEM -> {
            val systems = ConsoleSystem.entries
            val selIdx = systems.indexOf(shaderTabSystem).coerceAtLeast(0)
            val opts = systems.map { StormChoiceOption(title = it.label) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.vid_shader_system),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Tune,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> systems.getOrNull(idx)?.let(onShaderSystemChange) },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.SHADER_PRESET -> {
            StormShaderGalleryDialog(
                initialSystem = shaderTabSystem,
                showSystemTabs = true,
                initialCategory = ShaderGalleryCategory.ALL,
                onApplied = { _, _, _ -> onDismiss() },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.CONTROLS_SYSTEM -> {
            val systems = ConsoleSystem.entries
            val selIdx = systems.indexOf(controlsTabSystem).coerceAtLeast(0)
            val opts = systems.map { StormChoiceOption(title = it.label) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.ctrl_select_console),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Gamepad,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> systems.getOrNull(idx)?.let(onControlsSystemChange) },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.COLOR_CORRECTION -> {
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
            val opts = ccModes.map { (_, r, d) -> StormChoiceOption(stringResource(r), stringResource(d)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.vid_color_correction_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Palette,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    onUpdateConfig { it.copy(colorCorrectionMode = ccModes.getOrElse(idx) { ccModes[0] }.first) }
                },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.RESOLUTION_SCALE -> {
            val scales = n64ResolutionScales(cfg.widescreen169)
            val selIdx = (cfg.resolutionScale - 1).coerceIn(0, scales.lastIndex)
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
                    onUpdateConfig { it.copy(resolutionScale = scales.getOrElse(idx) { scales.first() }.first) }
                },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.ASPECT_MODE -> {
            val selIdx = cfg.aspectMode.coerceIn(0, 2)
            val opts = listOf(
                StormChoiceOption(stringResource(R.string.vid_aspect_orig), stringResource(R.string.vid_aspect_orig_desc)),
                StormChoiceOption(stringResource(R.string.vid_aspect_int), stringResource(R.string.vid_aspect_int_desc)),
                StormChoiceOption(stringResource(R.string.vid_aspect_full), stringResource(R.string.vid_aspect_full_desc)),
            )
            StormSettingsChoiceDialog(
                title = stringResource(R.string.vid_aspect),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.AspectRatio,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val chosen = idx.coerceIn(0, 2)
                    onUpdateConfig { cur ->
                        if (chosen == 2) {
                            cur.copy(aspectMode = chosen, consoleSkinEnabled = false, depth3dMode = 0)
                        } else {
                            cur.copy(aspectMode = chosen)
                        }
                    }
                },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.RENDERER -> {
            val selIdx = if (cfg.graphicsBackend == 1 && vkSupported) 1 else 0
            val opts = listOf(
                StormChoiceOption("OpenGL", stringResource(R.string.renderer_opengl_desc), enabled = true),
                StormChoiceOption("Vulkan", stringResource(R.string.renderer_vulkan_desc), enabled = vkSupported),
            )
            StormSettingsChoiceDialog(
                title = stringResource(R.string.vid_renderer_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Tv,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(graphicsBackend = idx) } },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.FSR_QUALITY -> {
            val selIdx = cfg.fsrQualityMode.coerceIn(0, 5)
            val opts = listOf(
                StormChoiceOption(stringResource(R.string.vid_fsr_q_native), stringResource(R.string.vid_fsr_q_native_desc)),
                StormChoiceOption(stringResource(R.string.vid_fsr_q_super), stringResource(R.string.vid_fsr_q_super_desc)),
                StormChoiceOption(stringResource(R.string.vid_fsr_q_quality), stringResource(R.string.vid_fsr_q_quality_desc)),
                StormChoiceOption(stringResource(R.string.vid_fsr_q_balanced), stringResource(R.string.vid_fsr_q_balanced_desc)),
                StormChoiceOption(stringResource(R.string.vid_fsr_q_performance), stringResource(R.string.vid_fsr_q_performance_desc)),
                StormChoiceOption(stringResource(R.string.vid_fsr_q_ultra_perf), stringResource(R.string.vid_fsr_q_ultra_perf_desc)),
            )
            StormSettingsChoiceDialog(
                title = stringResource(R.string.vid_fsr_quality),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Tune,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(fsrQualityMode = idx) } },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.DEPTH3D_MODE -> {
            val selIdx = cfg.depth3dMode.coerceIn(0, 3)
            val opts = listOf(
                StormChoiceOption(stringResource(R.string.vid_depth3d_mode_off), stringResource(R.string.vid_depth3d_mode_off_desc)),
                StormChoiceOption(stringResource(R.string.vid_depth3d_mode_gyro), stringResource(R.string.vid_depth3d_mode_gyro_desc)),
                StormChoiceOption(stringResource(R.string.vid_depth3d_mode_anaglyph), stringResource(R.string.vid_depth3d_mode_anaglyph_desc)),
                StormChoiceOption(stringResource(R.string.vid_depth3d_mode_sbs), stringResource(R.string.vid_depth3d_mode_sbs_desc)),
            )
            StormSettingsChoiceDialog(
                title = stringResource(R.string.vid_depth3d_mode_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Tune,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    onUpdateConfig { cur ->
                        val nextDepth = idx.coerceIn(0, 3)
                        if (nextDepth != 0) {
                            cur.copy(
                                depth3dMode = nextDepth,
                                consoleSkinEnabled = false,
                                aspectMode = if (cur.aspectMode == 2) 0 else cur.aspectMode,
                            )
                        } else {
                            cur.copy(depth3dMode = 0)
                        }
                    }
                },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.DEPTH3D_STRENGTH -> {
            val strengths = listOf(25, 50, 75, 100)
            val selIdx = strengths.indexOf(cfg.depth3dStrength).let { if (it >= 0) it else 1 }
            val opts = strengths.map { StormChoiceOption(title = "$it%") }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.vid_depth3d_strength_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Tune,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx -> onUpdateConfig { it.copy(depth3dStrength = strengths.getOrElse(idx) { 50 }) } },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.UPSCALER -> {
            val upscalers = listOf(
                Triple(NativeCore.UPSCALE_NONE, R.string.upscaler_nearest, R.string.upscaler_nearest_desc),
                Triple(NativeCore.UPSCALE_XBRZ, R.string.upscaler_xbrz, R.string.upscaler_xbrz_desc),
                Triple(NativeCore.UPSCALE_SCALE_EPX, R.string.upscaler_scale2x, R.string.upscaler_scale2x_desc),
                Triple(NativeCore.UPSCALE_MMPX, R.string.upscaler_mmpx, R.string.upscaler_mmpx_desc),
                Triple(NativeCore.UPSCALE_LCD_HD, R.string.upscaler_lcd_hd, R.string.upscaler_lcd_hd_desc),
                Triple(NativeCore.UPSCALE_CRT_HD, R.string.upscaler_crt_hd, R.string.upscaler_crt_hd_desc),
            )
            val selIdx = upscalers.indexOfFirst { it.first == cfg.upscaleMode }.coerceAtLeast(0)
            val opts = upscalers.map { (_, r, d) -> StormChoiceOption(stringResource(r), stringResource(d)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.vid_upscaler),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Tune,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val id = upscalers.getOrElse(idx) { upscalers.first() }.first
                    onUpdateConfig {
                        val sc = if (id != NativeCore.UPSCALE_NONE && it.resolutionScale < 2) 2 else it.resolutionScale
                        it.copy(upscaleMode = id, resolutionScale = sc)
                    }
                },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.FAST_FORWARD_SPEED -> {
            val maxWord = stringResource(R.string.ff_speed_unlimited)
            val selIdx = FAST_FORWARD_RADIAL_SPEEDS.indexOfFirst { opt ->
                if (opt.isUnlimited) isUnlimitedFastForward(cfg.fastForwardMultiplier)
                else kotlin.math.abs(cfg.fastForwardMultiplier - opt.multiplier) < 0.08f
            }.let { if (it >= 0) it else 1 }
            val opts = FAST_FORWARD_RADIAL_SPEEDS.map { opt ->
                StormChoiceOption(if (opt.isUnlimited) maxWord else opt.label)
            }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.ff_speed_title),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Tune,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val chosen = FAST_FORWARD_RADIAL_SPEEDS.getOrElse(idx) { FAST_FORWARD_RADIAL_SPEEDS[1] }.multiplier
                    onUpdateConfig { it.copy(fastForwardMultiplier = chosen) }
                },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.REWIND_SPEED -> {
            val selIdx = REWIND_RADIAL_SPEEDS.indexOfFirst { opt ->
                kotlin.math.abs(cfg.rewindSpeedMultiplier - opt.multiplier) < 0.08f
            }.let { if (it >= 0) it else 1 }
            val opts = REWIND_RADIAL_SPEEDS.map { opt -> StormChoiceOption(opt.label) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.rewind_speed_title),
                subtitle = formatRewindSpeedLabel(cfg.rewindSpeedMultiplier),
                icon = Icons.Filled.Tune,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val chosen = REWIND_RADIAL_SPEEDS.getOrElse(idx) { REWIND_RADIAL_SPEEDS[1] }.multiplier
                    onUpdateConfig { it.copy(rewindSpeedMultiplier = chosen) }
                },
                onDismiss = onDismiss,
            )
            return true
        }
        SettingsChoiceKind.RIGHT_STICK_MAPPING -> {
            val ov = N64Prefs.getOverlayProfile(controlsTabSystem)
            val curMap = RightStickMapping.fromKey(ov.rightStickMapping)
            val mapChoices = listOf(
                RightStickMapping.C_BUTTONS to R.string.rstick_map_c_buttons,
                RightStickMapping.AB_LR to R.string.rstick_map_ab_lr,
                RightStickMapping.DPAD to R.string.rstick_map_dpad,
                RightStickMapping.TURBO_AB to R.string.rstick_map_turbo,
                RightStickMapping.HOTKEYS to R.string.rstick_map_hotkeys,
            )
            val selIdx = mapChoices.indexOfFirst { it.first == curMap }.coerceAtLeast(0)
            val opts = mapChoices.map { (_, r) -> StormChoiceOption(stringResource(r)) }
            StormSettingsChoiceDialog(
                title = stringResource(R.string.overlay_right_stick_mapping),
                subtitle = opts[selIdx].title,
                icon = Icons.Filled.Gamepad,
                options = opts,
                selectedIndex = selIdx,
                onSelect = { idx ->
                    val chosen = mapChoices.getOrElse(idx) { mapChoices.first() }.first
                    N64Prefs.updateOverlayProfile(controlsTabSystem) { it.copy(rightStickMapping = chosen.key) }
                },
                onDismiss = onDismiss,
            )
            return true
        }
        else -> return false
    }
}
