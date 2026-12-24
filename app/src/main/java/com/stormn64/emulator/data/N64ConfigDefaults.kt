package com.stormn64.emulator.data

import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.OrientationControlsLayout
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.RightStickMapping
import com.stormn64.emulator.model.SystemOverlayProfile
import ru.stormgames.n64.NativeCore

internal object N64ConfigDefaults {

    fun defaultSkinFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.N64 -> "n64_charcoal"
        ConsoleSystem.N64DD -> "n64dd_charcoal"
        ConsoleSystem.IQUE -> "ique_classic_slate"
        ConsoleSystem.ALECK64 -> "aleck64_arcade_red"
    }

    fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile = when (system) {
        ConsoleSystem.N64 -> SystemOverlayProfile(
            layoutVersion = 16,
            buttonStyle = "n64_charcoal",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            useAnalogStick = true,
            leftControlMode = 1,
            showLeftAnalog = true,
            showCButtons = true,
            showRightStick = false,
            rightStickMapping = RightStickMapping.C_BUTTONS.key,
            showPlatformActions = true,
            showTurboButtons = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
        ConsoleSystem.N64DD -> SystemOverlayProfile(
            layoutVersion = 16,
            buttonStyle = "dd_randnet",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            useAnalogStick = true,
            leftControlMode = 1,
            showLeftAnalog = true,
            showCButtons = true,
            showRightStick = false,
            rightStickMapping = RightStickMapping.C_BUTTONS.key,
            showPlatformActions = true,
            showTurboButtons = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
        ConsoleSystem.IQUE -> SystemOverlayProfile(
            layoutVersion = 16,
            buttonStyle = "ique_jade",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            useAnalogStick = true,
            leftControlMode = 1,
            showLeftAnalog = true,
            showCButtons = true,
            showRightStick = false,
            rightStickMapping = RightStickMapping.C_BUTTONS.key,
            showPlatformActions = true,
            showTurboButtons = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
        ConsoleSystem.ALECK64 -> SystemOverlayProfile(
            layoutVersion = 16,
            buttonStyle = "aleck64_arcade",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            useAnalogStick = true,
            leftControlMode = 1,
            showLeftAnalog = true,
            showCButtons = true,
            showRightStick = false,
            rightStickMapping = RightStickMapping.C_BUTTONS.key,
            showPlatformActions = true,
            showTurboButtons = false,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
    }

    fun migrateOverlayProfile(
        system: ConsoleSystem,
        decoded: SystemOverlayProfile,
    ): Pair<SystemOverlayProfile, Boolean> {
        var current = decoded
        var dirty = false
        if (current.layoutVersion < 14) {
            val isCustom = current.layoutPreset.equals(OverlayLayoutPreset.CUSTOM.key, ignoreCase = true)
            current = current.copy(
                layoutVersion = 14,
                leftControlMode = current.effectiveLeftControlMode(),
                portraitControls = if (isCustom) current.portraitControls else OrientationControlsLayout.defaultPortrait(system),
                landscapeControls = if (isCustom) current.landscapeControls else OrientationControlsLayout.defaultLandscape(system),
            )
            dirty = true
        }
        if (current.layoutVersion < 16) {
            current = current.copy(
                layoutVersion = 16,
                showTurboButtons = false,
            )
            dirty = true
        }
        return normalizeOverlayProfile(system, current) to dirty
    }

    fun sanitizeCoreConfig(cfg: N64CoreConfig): N64CoreConfig {
        val allowedStrength = when {
            cfg.depth3dStrength <= 37 -> 25
            cfg.depth3dStrength <= 62 -> 50
            cfg.depth3dStrength <= 87 -> 75
            else -> 100
        }
        val effFfMult = if (cfg.fastForwardMultiplier <= 0f || cfg.fastForwardMultiplier >= 10f) {
            16.0f
        } else {
            cfg.fastForwardMultiplier.coerceIn(1.5f, 8.0f)
        }
        val effRwMult = cfg.rewindSpeedMultiplier.let { if (it.isNaN() || it <= 0f) 1.0f else it.coerceIn(0.5f, 4.0f) }
        return cfg.copy(
            resolutionScale = cfg.resolutionScale.coerceIn(1, 4),
            rdpPlugin = cfg.rdpPlugin.coerceIn(0, 3),
            rspPlugin = cfg.rspPlugin.coerceIn(0, 2),
            copyColorToRdram = cfg.copyColorToRdram.coerceIn(0, 2),
            nativeResFactor = cfg.nativeResFactor.coerceIn(0, 4),
            countPerOp = cfg.countPerOp.coerceIn(0, 3),
            pak1 = cfg.pak1.coerceIn(0, 3),
            pak2 = cfg.pak2.coerceIn(0, 3),
            pak3 = cfg.pak3.coerceIn(0, 3),
            pak4 = cfg.pak4.coerceIn(0, 3),
            leftControlMode = cfg.leftControlMode.coerceIn(0, 2),
            analogDeadzonePercent = cfg.analogDeadzonePercent.coerceIn(0, 35),
            fsrQualityMode = cfg.fsrQualityMode.coerceIn(0, 5),
            depth3dMode = cfg.depth3dMode.coerceIn(0, 3),
            depth3dStrength = allowedStrength,
            turboRateHz = cfg.turboRateHz.coerceIn(5, 30),
            audioLatencyMs = cfg.audioLatencyMs.coerceIn(6, 250),
            audioStereoPanorama = cfg.audioStereoPanorama.coerceIn(0, 12),
            fastForwardMultiplier = effFfMult,
            rewindSpeedMultiplier = effRwMult,
            updateChannel = "stable",
            stormCompilerMode = if (cfg.enableStormCompiler) {
                cfg.stormCompilerMode.coerceIn(NativeCore.COMPILER_LOW_LATENCY, NativeCore.COMPILER_AUTO)
            } else {
                NativeCore.COMPILER_LOW_LATENCY
            },
        )
    }

    fun normalizeOverlayProfile(system: ConsoleSystem, profile: SystemOverlayProfile): SystemOverlayProfile {
        if (system != ConsoleSystem.ALECK64) return profile
        val arcadeMode = if (profile.leftControlMode == 2) 2 else 1
        return profile.copy(
            leftControlMode = arcadeMode,
            useAnalogStick = true,
            showLeftAnalog = true,
            showDpad = false,
        )
    }

}
