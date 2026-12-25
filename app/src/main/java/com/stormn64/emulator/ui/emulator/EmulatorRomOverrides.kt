package com.stormn64.emulator.ui.emulator

import android.content.Context
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.romdetails.PerGameOverridesState
import com.stormn64.emulator.ui.romdetails.StormPerGamePrefs
import ru.stormgames.n64.NativeCore

/**
 * Single Source of Truth for runtime consumption of all per-game `rom_override_*` keys.
 */
internal data class RuntimeRomOverrides(
    val overrides: PerGameOverridesState = PerGameOverridesState(),
    val filterOverride: Int = -1,
    val aspectOverride: Int = -1,
) {
    fun effectiveRdpPlugin(global: Int): Int =
        if (overrides.coreOverride >= 0) overrides.coreOverride else global

    fun effectiveCompiler(cfg: N64CoreConfig, fallbackResolver: (N64CoreConfig) -> Int): Pair<Boolean, Int> =
        if (overrides.compilerOverride >= 0) {
            true to overrides.compilerOverride
        } else {
            cfg.enableStormCompiler to fallbackResolver(cfg)
        }

    fun effectiveResolutionScale(global: Int, isThermalThrottled: Boolean): Int {
        if (isThermalThrottled) return 1
        return if (overrides.resolutionOverride in 1..4) overrides.resolutionOverride else global.coerceIn(1, 4)
    }

    fun effectiveFilter(global: Int): Int =
        if (filterOverride >= 0) filterOverride else global

    fun effectiveAspect(global: Int): Int =
        if (aspectOverride in 0..2) aspectOverride else global

    fun effectiveShaderPath(global: String): String = when {
        overrides.shaderOverride == "off" -> ""
        overrides.shaderOverride.isNotEmpty() -> overrides.shaderOverride
        else -> global
    }

    fun effectiveBezelStyle(global: String, autoOrient: Boolean, isLandscape: Boolean): String = when {
        overrides.bezelOverride.isNotEmpty() -> overrides.bezelOverride
        autoOrient -> if (isLandscape) global.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) } ?: "hardware_art" else "none"
        else -> global
    }

    fun effectiveSkinKey(global: String): String =
        overrides.skinOverride.ifEmpty { global }

    fun effectiveSkinEnabled(global: Boolean, autoOrient: Boolean, isLandscape: Boolean): Boolean = when {
        overrides.skinOverride.equals("none", ignoreCase = true) -> false
        overrides.skinOverride.isNotEmpty() -> true
        autoOrient -> !isLandscape
        else -> global
    }

    fun effectiveAudioLatencyMs(global: Int): Int =
        (if (overrides.audioLatencyOverride > 0) overrides.audioLatencyOverride else global).coerceIn(6, 250)

    fun effectiveStereoPanorama(global: Int): Int =
        (if (overrides.stereoPanoramaOverride >= 0) overrides.stereoPanoramaOverride else global).coerceIn(0, 12)

    fun effectiveCheatsEnabled(): Boolean = overrides.cheatsEnabledOverride != 0

    fun applyToOverlayProfile(base: SystemOverlayProfile): SystemOverlayProfile {
        val next = base.copy(
            shaderOverlay = effectiveFilter(base.shaderOverlay),
            retroArchShaderPath = effectiveShaderPath(base.retroArchShaderPath),
            bezelStyle = overrides.bezelOverride.ifEmpty { base.bezelStyle },
            layoutPreset = overrides.overlayLayoutOverride.ifEmpty { base.layoutPreset },
        )
        return when (overrides.dpadStyleOverride) {
            StormPerGamePrefs.DPAD_CROSS -> next.copy(leftControlMode = 0, useAnalogStick = false)
            StormPerGamePrefs.DPAD_STICK -> next.copy(leftControlMode = 1, useAnalogStick = true, showLeftAnalog = true)
            StormPerGamePrefs.DPAD_FLOATING -> next.copy(leftControlMode = 2, useAnalogStick = true, showLeftAnalog = true)
            else -> next
        }
    }

    companion object {
        fun load(context: Context, rom: RomEntry?): RuntimeRomOverrides {
            if (rom == null) return RuntimeRomOverrides()
            val romKey = RomRepository.getRomStorageKey(rom)
            if (romKey.isBlank()) return RuntimeRomOverrides()
            val prefs = context.getSharedPreferences(StormPerGamePrefs.PREFS_NAME, Context.MODE_PRIVATE)
            return RuntimeRomOverrides(
                overrides = StormPerGamePrefs.load(prefs, romKey, rom.coreOverride),
                filterOverride = prefs.getInt("${StormPerGamePrefs.KEY_FILTER}$romKey", -1),
                aspectOverride = prefs.getInt("${StormPerGamePrefs.KEY_ASPECT}$romKey", -1),
            )
        }
    }
}
