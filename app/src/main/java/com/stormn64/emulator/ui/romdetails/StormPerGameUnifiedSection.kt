package com.stormn64.emulator.ui.romdetails

import android.content.SharedPreferences
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.StormChoiceOption
import com.stormn64.emulator.ui.common.StormSettingsChoiceDialog
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle
import ru.stormgames.n64.NativeCore

internal data class PerGameOverridesState(
    val coreOverride: Int = -1,
    val shaderOverride: String = "",
    val resolutionOverride: Int = -1,
    val bezelOverride: String = "",
    val skinOverride: String = "",
    val audioLatencyOverride: Int = -1,
    val stereoPanoramaOverride: Int = -1,
    val overlayLayoutOverride: String = "",
    val dpadStyleOverride: String = "",
    val compilerOverride: Int = -1,
    val cheatsEnabledOverride: Int = -1, // -1=Global (On), 0=Off, 1=On
) {
    fun countActive(
        rom: RomEntry,
        filterOverride: Int,
        aspectOverride: Int,
    ): Int = listOf(
        rom.customName.isNotBlank(),
        rom.softPatchUri.isNotBlank(),
        coreOverride != -1,
        filterOverride != -1,
        aspectOverride != -1,
        shaderOverride.isNotEmpty(),
        resolutionOverride != -1,
        bezelOverride.isNotEmpty(),
        skinOverride.isNotEmpty(),
        audioLatencyOverride != -1,
        stereoPanoramaOverride != -1,
        overlayLayoutOverride.isNotEmpty(),
        dpadStyleOverride.isNotEmpty(),
        compilerOverride != -1,
        cheatsEnabledOverride != -1,
    ).count { it }
}

internal object StormPerGamePrefs {
    const val PREFS_NAME = "storm_n64_ui_prefs"
    const val DPAD_CROSS = "CROSS"
    const val DPAD_STICK = "STICK"
    const val DPAD_FLOATING = "FLOATING"

    const val KEY_CORE = "rom_override_core_"
    const val KEY_FILTER = "rom_override_filter_"
    const val KEY_ASPECT = "rom_override_aspect_"
    const val KEY_SHADER = "rom_override_shader_"
    const val KEY_RESOLUTION = "rom_override_resolution_"
    const val KEY_BEZEL = "rom_override_bezel_"
    const val KEY_SKIN = "rom_override_skin_"
    const val KEY_AUDIO_LATENCY = "rom_override_audio_latency_"
    const val KEY_STEREO_PANORAMA = "rom_override_stereo_panorama_"
    const val KEY_OVERLAY_LAYOUT = "rom_override_overlay_layout_"
    const val KEY_DPAD_STYLE = "rom_override_dpad_style_"
    const val KEY_COMPILER = "rom_override_compiler_"
    const val KEY_CHEATS_ENABLED = "rom_override_cheats_enabled_"

    fun load(
        prefs: SharedPreferences,
        romKey: String,
        fallbackCoreOverride: Int,
    ): PerGameOverridesState = PerGameOverridesState(
        coreOverride = prefs.getInt("$KEY_CORE$romKey", fallbackCoreOverride),
        shaderOverride = prefs.getString("$KEY_SHADER$romKey", "") ?: "",
        resolutionOverride = prefs.getInt("$KEY_RESOLUTION$romKey", -1),
        bezelOverride = prefs.getString("$KEY_BEZEL$romKey", "") ?: "",
        skinOverride = prefs.getString("$KEY_SKIN$romKey", "") ?: "",
        audioLatencyOverride = prefs.getInt("$KEY_AUDIO_LATENCY$romKey", -1),
        stereoPanoramaOverride = prefs.getInt("$KEY_STEREO_PANORAMA$romKey", -1),
        overlayLayoutOverride = prefs.getString("$KEY_OVERLAY_LAYOUT$romKey", "") ?: "",
        dpadStyleOverride = prefs.getString("$KEY_DPAD_STYLE$romKey", "") ?: "",
        compilerOverride = prefs.getInt("$KEY_COMPILER$romKey", -1),
        cheatsEnabledOverride = prefs.getInt("$KEY_CHEATS_ENABLED$romKey", -1),
    )

    fun saveInt(prefs: SharedPreferences, prefix: String, romKey: String, value: Int) {
        val editor = prefs.edit()
        if (value == -1) editor.remove("$prefix$romKey") else editor.putInt("$prefix$romKey", value)
        editor.apply()
    }

    fun saveString(prefs: SharedPreferences, prefix: String, romKey: String, value: String) {
        val editor = prefs.edit()
        if (value.isEmpty()) editor.remove("$prefix$romKey") else editor.putString("$prefix$romKey", value)
        editor.apply()
    }

    fun clearAll(prefs: SharedPreferences, romKey: String) {
        prefs.edit()
            .remove("$KEY_CORE$romKey")
            .remove("$KEY_FILTER$romKey")
            .remove("$KEY_ASPECT$romKey")
            .remove("$KEY_SHADER$romKey")
            .remove("$KEY_RESOLUTION$romKey")
            .remove("$KEY_BEZEL$romKey")
            .remove("$KEY_SKIN$romKey")
            .remove("$KEY_AUDIO_LATENCY$romKey")
            .remove("$KEY_STEREO_PANORAMA$romKey")
            .remove("$KEY_OVERLAY_LAYOUT$romKey")
            .remove("$KEY_DPAD_STYLE$romKey")
            .remove("$KEY_COMPILER$romKey")
            .remove("$KEY_CHEATS_ENABLED$romKey")
            .apply()
    }
}

private enum class PerGameDialogKind {
    CORE,
    COMPILER,
    SHADER,
    RESOLUTION,
    BEZEL,
    SKIN,
    AUDIO_LATENCY,
    STEREO_PANORAMA,
    OVERLAY_LAYOUT,
    DPAD_STYLE,
}

@Composable
internal fun StormPerGameUnifiedCoreCompilerSection(
    cfg: N64CoreConfig,
    overrides: PerGameOverridesState,
    onOpenDialog: (String) -> Unit,
) {
    val coreSummary = if (overrides.coreOverride == -1) {
        stringResource(R.string.use_global_with_value_fmt, n64CoreLabel(cfg.rdpPlugin))
    } else {
        n64CoreLabel(overrides.coreOverride)
    }
    val compilerSummary = if (overrides.compilerOverride == -1) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(compilerModeRes(cfg.stormCompilerMode)))
    } else {
        stringResource(compilerModeRes(overrides.compilerOverride))
    }
    ConfigSection(title = stringResource(R.string.pg_section_core_compiler)) {
        ConfigRow(
            title = stringResource(R.string.pg_core_engine_title),
            value = coreSummary,
            showDivider = false,
            onClick = { onOpenDialog(PerGameDialogKind.CORE.name) },
        )
        ConfigRow(
            title = stringResource(R.string.storm_compiler_mode_title),
            value = compilerSummary,
            showDivider = true,
            onClick = { onOpenDialog(PerGameDialogKind.COMPILER.name) },
        )
    }
}

@Composable
internal fun StormPerGameUnifiedVideoExtraRows(
    cfg: N64CoreConfig,
    rom: RomEntry,
    overrides: PerGameOverridesState,
    onOpenDialog: (String) -> Unit,
) {
    val context = LocalContext.current
    val overlayProfile = N64Prefs.getOverlayProfile(rom.consoleSystem)
    val shaderPresets = remember(context) { runCatching { ShaderRepository.listPresets(context) }.getOrDefault(emptyList()) }
    val globalShaderLabel = if (overlayProfile.retroArchShaderPath.isBlank()) {
        stringResource(R.string.shader_off_name)
    } else {
        shaderPresets.firstOrNull { it.path == overlayProfile.retroArchShaderPath || it.id == overlayProfile.retroArchShaderPath }
            ?.localizedName() ?: overlayProfile.retroArchShaderPath.substringAfterLast('/')
    }
    val shaderSummary = when {
        overrides.shaderOverride.isEmpty() -> stringResource(R.string.use_global_with_value_fmt, globalShaderLabel)
        overrides.shaderOverride == "off" -> stringResource(R.string.shader_off_name)
        else -> shaderPresets.firstOrNull { it.path == overrides.shaderOverride || it.id == overrides.shaderOverride }
            ?.localizedName() ?: overrides.shaderOverride.substringAfterLast('/')
    }
    val resSummary = if (overrides.resolutionOverride == -1) {
        stringResource(
            R.string.use_global_with_value_fmt,
            stringResource(R.string.vid_scale_native_fmt, cfg.resolutionScale.coerceIn(1, 4)),
        )
    } else {
        stringResource(R.string.vid_scale_native_fmt, overrides.resolutionOverride.coerceIn(1, 4))
    }
    ConfigRow(
        title = stringResource(R.string.pg_shader_override_title),
        value = shaderSummary,
        showDivider = true,
        onClick = { onOpenDialog(PerGameDialogKind.SHADER.name) },
    )
    ConfigRow(
        title = stringResource(R.string.pg_resolution_override_title),
        value = resSummary,
        showDivider = true,
        onClick = { onOpenDialog(PerGameDialogKind.RESOLUTION.name) },
    )
}

@Composable
internal fun StormPerGameUnifiedBezelSkinRows(
    rom: RomEntry,
    overrides: PerGameOverridesState,
    onOpenDialog: (String) -> Unit,
) {
    val globalBezel = SystemBezelStyle.fromKey(N64Prefs.getOverlayProfile(rom.consoleSystem).bezelStyle)
    val bezelSummary = if (overrides.bezelOverride.isEmpty()) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(globalBezel.labelRes))
    } else {
        stringResource(SystemBezelStyle.fromKey(overrides.bezelOverride).labelRes)
    }
    val globalSkin = N64SkinId.fromKey(N64Prefs.getSkinKey(rom.consoleSystem), rom.consoleSystem)
    val skinSummary = if (overrides.skinOverride.isEmpty()) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(globalSkin.labelRes))
    } else {
        stringResource(N64SkinId.fromKey(overrides.skinOverride, rom.consoleSystem).labelRes)
    }
    ConfigRow(
        title = stringResource(R.string.pg_bezel_override_title),
        value = bezelSummary,
        showDivider = true,
        onClick = { onOpenDialog(PerGameDialogKind.BEZEL.name) },
    )
    ConfigRow(
        title = stringResource(R.string.pg_skin_override_title),
        value = skinSummary,
        showDivider = true,
        onClick = { onOpenDialog(PerGameDialogKind.SKIN.name) },
    )
}

@Composable
internal fun StormPerGameUnifiedAudioControlsCheatsSections(
    cfg: N64CoreConfig,
    rom: RomEntry,
    romKey: String,
    romUiPrefs: SharedPreferences,
    overrides: PerGameOverridesState,
    onUpdateOverrides: (PerGameOverridesState) -> Unit,
    onOpenDialog: (String) -> Unit,
    onOpenCheatsTab: () -> Unit,
) {
    val latencySummary = if (overrides.audioLatencyOverride == -1) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs))
    } else {
        stringResource(R.string.aud_latency_ms_fmt, overrides.audioLatencyOverride)
    }
    val globalPano = cfg.audioStereoPanorama.coerceIn(0, 12)
    val globalPanoText = if (globalPano <= 0) {
        stringResource(R.string.audio_stereo_panorama_off)
    } else {
        stringResource(R.string.audio_stereo_panorama_level, globalPano)
    }
    val panoSummary = when {
        overrides.stereoPanoramaOverride == -1 -> stringResource(R.string.use_global_with_value_fmt, globalPanoText)
        overrides.stereoPanoramaOverride <= 0 -> stringResource(R.string.audio_stereo_panorama_off)
        else -> stringResource(R.string.audio_stereo_panorama_level, overrides.stereoPanoramaOverride.coerceIn(1, 12))
    }
    ConfigSection(title = stringResource(R.string.set_audio_title)) {
        ConfigRow(
            title = stringResource(R.string.aud_latency_title),
            value = latencySummary,
            showDivider = false,
            onClick = { onOpenDialog(PerGameDialogKind.AUDIO_LATENCY.name) },
        )
        ConfigRow(
            title = stringResource(R.string.audio_stereo_panorama_title),
            value = panoSummary,
            showDivider = true,
            onClick = { onOpenDialog(PerGameDialogKind.STEREO_PANORAMA.name) },
        )
    }

    val overlayProfile = N64Prefs.getOverlayProfile(rom.consoleSystem)
    val globalLayout = OverlayLayoutPreset.fromKey(overlayProfile.layoutPreset)
    val layoutSummary = if (overrides.overlayLayoutOverride.isEmpty()) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(overlayPresetRes(globalLayout)))
    } else {
        stringResource(overlayPresetRes(OverlayLayoutPreset.fromKey(overrides.overlayLayoutOverride)))
    }
    val globalDpad = when (cfg.leftControlMode) {
        1 -> StormPerGamePrefs.DPAD_STICK
        2 -> StormPerGamePrefs.DPAD_FLOATING
        else -> StormPerGamePrefs.DPAD_CROSS
    }
    val dpadSummary = if (overrides.dpadStyleOverride.isEmpty()) {
        stringResource(R.string.use_global_with_value_fmt, stringResource(dpadStyleRes(globalDpad)))
    } else {
        stringResource(dpadStyleRes(overrides.dpadStyleOverride))
    }
    ConfigSection(title = stringResource(R.string.pg_section_controls)) {
        ConfigRow(
            title = stringResource(R.string.pg_overlay_layout_title),
            value = layoutSummary,
            showDivider = false,
            onClick = { onOpenDialog(PerGameDialogKind.OVERLAY_LAYOUT.name) },
        )
        ConfigRow(
            title = stringResource(R.string.pg_dpad_style_title),
            value = dpadSummary,
            showDivider = true,
            onClick = { onOpenDialog(PerGameDialogKind.DPAD_STYLE.name) },
        )
    }

    val cheatsList = remember(romKey) { runCatching { N64Prefs.getCheatsForRom(romKey) }.getOrDefault(emptyList()) }
    val enabledCount = cheatsList.count { it.enabled }
    val cheatsOn = overrides.cheatsEnabledOverride != 0
    ConfigSection(title = stringResource(R.string.pg_section_cheats)) {
        ConfigToggleRow(
            title = stringResource(R.string.pg_cheats_enabled_title),
            subtitle = stringResource(R.string.pg_cheats_enabled_sub),
            isOn = cheatsOn,
            showDivider = false,
            onToggle = { checked ->
                val stored = if (checked) 1 else 0
                StormPerGamePrefs.saveInt(romUiPrefs, StormPerGamePrefs.KEY_CHEATS_ENABLED, romKey, stored)
                onUpdateOverrides(overrides.copy(cheatsEnabledOverride = stored))
            },
        )
        ConfigRow(
            title = stringResource(R.string.pg_cheats_manage_title),
            value = stringResource(R.string.rom_cheats_count_fmt, enabledCount, cheatsList.size),
            showDivider = true,
            onClick = onOpenCheatsTab,
        )
    }
}

@Composable
internal fun StormPerGameUnifiedDialogsHost(
    activeDialogName: String?,
    cfg: N64CoreConfig,
    rom: RomEntry,
    romKey: String,
    romUiPrefs: SharedPreferences,
    overrides: PerGameOverridesState,
    onUpdateOverrides: (PerGameOverridesState) -> Unit,
    onSetCoreOverride: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val kind = activeDialogName?.let { name -> PerGameDialogKind.entries.firstOrNull { it.name == name } } ?: return
    val context = LocalContext.current
    val useGlobalLabel = stringResource(R.string.use_global_setting)

    when (kind) {
        PerGameDialogKind.CORE -> {
            val opts = listOf(-1, NativeCore.RDP_AUTO, NativeCore.RDP_GLIDEN64, NativeCore.RDP_PARALLEL, NativeCore.RDP_ANGRYLION)
            val sel = opts.indexOf(overrides.coreOverride).coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.pg_core_engine_title),
                icon = Icons.Filled.Memory,
                options = opts.map { id ->
                    StormChoiceOption(if (id == -1) stringResource(R.string.use_global_with_value_fmt, n64CoreLabel(cfg.rdpPlugin)) else n64CoreLabel(id))
                },
                selectedIndex = sel,
                onSelect = { idx ->
                    val chosen = opts.getOrElse(idx) { -1 }
                    StormPerGamePrefs.saveInt(romUiPrefs, StormPerGamePrefs.KEY_CORE, romKey, chosen)
                    onSetCoreOverride(chosen)
                    onUpdateOverrides(overrides.copy(coreOverride = chosen))
                },
                onDismiss = onDismiss,
            )
        }
        PerGameDialogKind.COMPILER -> {
            val opts = listOf(
                -1,
                NativeCore.COMPILER_AUTO,
                NativeCore.COMPILER_LOW_LATENCY,
                NativeCore.COMPILER_BALANCED,
                NativeCore.COMPILER_PERFORMANCE,
                NativeCore.COMPILER_MAXIMUM,
                NativeCore.COMPILER_ACCURACY,
            )
            val sel = opts.indexOf(overrides.compilerOverride).coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.storm_compiler_mode_title),
                icon = Icons.Filled.Bolt,
                options = opts.map { id ->
                    val lbl = if (id == -1) {
                        stringResource(R.string.use_global_with_value_fmt, stringResource(compilerModeRes(cfg.stormCompilerMode)))
                    } else {
                        stringResource(compilerModeRes(id))
                    }
                    StormChoiceOption(lbl)
                },
                selectedIndex = sel,
                onSelect = { idx ->
                    val chosen = opts.getOrElse(idx) { -1 }
                    StormPerGamePrefs.saveInt(romUiPrefs, StormPerGamePrefs.KEY_COMPILER, romKey, chosen)
                    onUpdateOverrides(overrides.copy(compilerOverride = chosen))
                },
                onDismiss = onDismiss,
            )
        }
        PerGameDialogKind.SHADER -> {
            val presets = remember(context) { runCatching { ShaderRepository.listPresets(context) }.getOrDefault(emptyList()) }
            val values = listOf("", "off") + presets.map { it.path.ifBlank { it.id } }
            val labels = listOf(useGlobalLabel, stringResource(R.string.shader_off_name)) + presets.map { it.localizedName() }
            val sel = values.indexOf(overrides.shaderOverride).coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.pg_shader_override_title),
                icon = Icons.Filled.Palette,
                options = labels.map { StormChoiceOption(it) },
                selectedIndex = sel,
                onSelect = { idx ->
                    val chosen = values.getOrElse(idx) { "" }
                    StormPerGamePrefs.saveString(romUiPrefs, StormPerGamePrefs.KEY_SHADER, romKey, chosen)
                    onUpdateOverrides(overrides.copy(shaderOverride = chosen))
                },
                onDismiss = onDismiss,
            )
        }
        PerGameDialogKind.RESOLUTION -> {
            val opts = listOf(-1, 1, 2, 3, 4)
            val sel = opts.indexOf(overrides.resolutionOverride).coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.pg_resolution_override_title),
                icon = Icons.Filled.Settings,
                options = opts.map { sc ->
                    val lbl = if (sc == -1) {
                        stringResource(R.string.use_global_with_value_fmt, stringResource(R.string.vid_scale_native_fmt, cfg.resolutionScale.coerceIn(1, 4)))
                    } else {
                        stringResource(R.string.vid_scale_native_fmt, sc)
                    }
                    StormChoiceOption(lbl)
                },
                selectedIndex = sel,
                onSelect = { idx ->
                    val chosen = opts.getOrElse(idx) { -1 }
                    StormPerGamePrefs.saveInt(romUiPrefs, StormPerGamePrefs.KEY_RESOLUTION, romKey, chosen)
                    onUpdateOverrides(overrides.copy(resolutionOverride = chosen))
                },
                onDismiss = onDismiss,
            )
        }
        PerGameDialogKind.BEZEL -> {
            val styles = SystemBezelStyle.entries
            val values = listOf("") + styles.map { it.key }
            val sel = values.indexOf(overrides.bezelOverride).coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.pg_bezel_override_title),
                icon = Icons.Filled.Image,
                options = listOf(StormChoiceOption(useGlobalLabel)) + styles.map { StormChoiceOption(stringResource(it.labelRes)) },
                selectedIndex = sel,
                onSelect = { idx ->
                    val chosen = values.getOrElse(idx) { "" }
                    StormPerGamePrefs.saveString(romUiPrefs, StormPerGamePrefs.KEY_BEZEL, romKey, chosen)
                    onUpdateOverrides(overrides.copy(bezelOverride = chosen))
                },
                onDismiss = onDismiss,
            )
        }
        PerGameDialogKind.SKIN -> {
            val skins = N64SkinId.forSystem(rom.consoleSystem)
            val values = listOf("") + skins.map { it.key }
            val sel = values.indexOf(overrides.skinOverride).coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.pg_skin_override_title),
                icon = Icons.Filled.Image,
                options = listOf(StormChoiceOption(useGlobalLabel)) + skins.map { StormChoiceOption(stringResource(it.labelRes)) },
                selectedIndex = sel,
                onSelect = { idx ->
                    val chosen = values.getOrElse(idx) { "" }
                    StormPerGamePrefs.saveString(romUiPrefs, StormPerGamePrefs.KEY_SKIN, romKey, chosen)
                    onUpdateOverrides(overrides.copy(skinOverride = chosen))
                },
                onDismiss = onDismiss,
            )
        }
        PerGameDialogKind.AUDIO_LATENCY -> {
            val opts = listOf(-1, 16, 24, 32, 48, 64, 96, 128)
            val sel = opts.indexOf(overrides.audioLatencyOverride).coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.aud_latency_title),
                icon = Icons.Filled.Speed,
                options = opts.map { ms ->
                    val lbl = if (ms == -1) {
                        stringResource(R.string.use_global_with_value_fmt, stringResource(R.string.aud_latency_ms_fmt, cfg.audioLatencyMs))
                    } else {
                        stringResource(R.string.aud_latency_ms_fmt, ms)
                    }
                    StormChoiceOption(lbl)
                },
                selectedIndex = sel,
                onSelect = { idx ->
                    val chosen = opts.getOrElse(idx) { -1 }
                    StormPerGamePrefs.saveInt(romUiPrefs, StormPerGamePrefs.KEY_AUDIO_LATENCY, romKey, chosen)
                    onUpdateOverrides(overrides.copy(audioLatencyOverride = chosen))
                },
                onDismiss = onDismiss,
            )
        }
        PerGameDialogKind.STEREO_PANORAMA -> {
            val opts = listOf(-1) + (0..12).toList()
            val sel = opts.indexOf(overrides.stereoPanoramaOverride).coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.audio_stereo_panorama_title),
                icon = Icons.Filled.GraphicEq,
                options = opts.map { lv ->
                    val lbl = when {
                        lv == -1 -> useGlobalLabel
                        lv == 0 -> stringResource(R.string.audio_stereo_panorama_off)
                        else -> stringResource(R.string.audio_stereo_panorama_level, lv)
                    }
                    StormChoiceOption(lbl)
                },
                selectedIndex = sel,
                onSelect = { idx ->
                    val chosen = opts.getOrElse(idx) { -1 }
                    StormPerGamePrefs.saveInt(romUiPrefs, StormPerGamePrefs.KEY_STEREO_PANORAMA, romKey, chosen)
                    onUpdateOverrides(overrides.copy(stereoPanoramaOverride = chosen))
                },
                onDismiss = onDismiss,
            )
        }
        PerGameDialogKind.OVERLAY_LAYOUT -> {
            val presets = OverlayLayoutPreset.entries
            val values = listOf("") + presets.map { it.key }
            val sel = values.indexOf(overrides.overlayLayoutOverride).coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.pg_overlay_layout_title),
                icon = Icons.Filled.Tune,
                options = listOf(StormChoiceOption(useGlobalLabel)) + presets.map { StormChoiceOption(stringResource(overlayPresetRes(it))) },
                selectedIndex = sel,
                onSelect = { idx ->
                    val chosen = values.getOrElse(idx) { "" }
                    StormPerGamePrefs.saveString(romUiPrefs, StormPerGamePrefs.KEY_OVERLAY_LAYOUT, romKey, chosen)
                    onUpdateOverrides(overrides.copy(overlayLayoutOverride = chosen))
                },
                onDismiss = onDismiss,
            )
        }
        PerGameDialogKind.DPAD_STYLE -> {
            val values = listOf("", StormPerGamePrefs.DPAD_CROSS, StormPerGamePrefs.DPAD_STICK, StormPerGamePrefs.DPAD_FLOATING)
            val sel = values.indexOf(overrides.dpadStyleOverride).coerceAtLeast(0)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.pg_dpad_style_title),
                icon = Icons.Filled.Gamepad,
                options = values.map { code ->
                    StormChoiceOption(if (code.isEmpty()) useGlobalLabel else stringResource(dpadStyleRes(code)))
                },
                selectedIndex = sel,
                onSelect = { idx ->
                    val chosen = values.getOrElse(idx) { "" }
                    StormPerGamePrefs.saveString(romUiPrefs, StormPerGamePrefs.KEY_DPAD_STYLE, romKey, chosen)
                    onUpdateOverrides(overrides.copy(dpadStyleOverride = chosen))
                },
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun n64CoreLabel(id: Int): String = when (id) {
    NativeCore.RDP_GLIDEN64 -> stringResource(R.string.n64_rdp_gliden64)
    NativeCore.RDP_PARALLEL -> stringResource(R.string.n64_rdp_parallel)
    NativeCore.RDP_ANGRYLION -> stringResource(R.string.n64_rdp_angrylion)
    else -> stringResource(R.string.pg_core_auto)
}

private fun compilerModeRes(mode: Int): Int = when (mode) {
    NativeCore.COMPILER_LOW_LATENCY -> R.string.storm_compiler_mode_low_latency
    NativeCore.COMPILER_BALANCED -> R.string.storm_compiler_mode_balanced
    NativeCore.COMPILER_PERFORMANCE -> R.string.storm_compiler_mode_performance
    NativeCore.COMPILER_MAXIMUM -> R.string.storm_compiler_mode_maximum
    NativeCore.COMPILER_ACCURACY -> R.string.storm_compiler_mode_accuracy
    else -> R.string.storm_compiler_mode_auto
}

private fun overlayPresetRes(preset: OverlayLayoutPreset): Int = when (preset) {
    OverlayLayoutPreset.CLASSIC_HANDHELD -> R.string.preset_classic_handheld
    OverlayLayoutPreset.WIDE_GRIP -> R.string.preset_wide_grip
    OverlayLayoutPreset.COMPACT_MINIMAL -> R.string.preset_compact_minimal
    OverlayLayoutPreset.FLOATING_GLASS -> R.string.preset_floating_glass
    OverlayLayoutPreset.CUSTOM -> R.string.preset_custom
}

private fun dpadStyleRes(code: String): Int = when (code) {
    StormPerGamePrefs.DPAD_STICK -> R.string.pg_dpad_stick
    StormPerGamePrefs.DPAD_FLOATING -> R.string.pg_dpad_floating
    else -> R.string.pg_dpad_cross
}
