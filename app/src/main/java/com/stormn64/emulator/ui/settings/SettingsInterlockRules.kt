package com.stormn64.emulator.ui.settings

/**
 * Pure deterministic evaluator for all 8 conflicting setting groups.
 * Drives both Android UI locks, Prefs mutual-exclusion setters, Windows UI locks, and JVM unit tests.
 */
data class FullInterlockSnapshot(
    val consoleSkinEnabled: Boolean = false,
    val bezelActive: Boolean = false,
    val hasActiveSlangp: Boolean = false,
    val isMaxPerformance: Boolean = false,
    val isFsrFilter: Boolean = false,
    val isStretchAspect: Boolean = false,
    val integerScale: Boolean = false,
    val raHardcoreActive: Boolean = false,
    val netplayActive: Boolean = false,
    val backendKind: Int = 0, // 0=GLES, 1=Vulkan, 2=Software
    val depth3dEnabled: Boolean = false,
    val autoSkinBezelOrientation: Boolean = false,
) {
    val skinLockedByBezel: Boolean get() = (!autoSkinBezelOrientation && bezelActive) || isStretchAspect || depth3dEnabled
    val bezelLockedBySkin: Boolean get() = (!autoSkinBezelOrientation && consoleSkinEnabled) || isStretchAspect
    val builtinFiltersLocked: Boolean get() = hasActiveSlangp || backendKind == 2
    val fsr3Locked: Boolean get() = hasActiveSlangp || isMaxPerformance || backendKind == 2
    val fsrParamsLocked: Boolean get() = hasActiveSlangp || !isFsrFilter || backendKind == 2
    val frameGenLocked: Boolean get() = isMaxPerformance || backendKind == 2
    val slangpLocked: Boolean get() = backendKind == 2
    val customDriverLocked: Boolean get() = backendKind != 1
    val stretchLocked: Boolean get() = consoleSkinEnabled || bezelActive || integerScale || depth3dEnabled
    val integerScaleLocked: Boolean get() = isStretchAspect
    val depth3dLocked: Boolean get() = consoleSkinEnabled || isStretchAspect || isMaxPerformance || backendKind == 2

    // Locked by RetroAchievements Hardcore or active Multiplayer Netplay
    val cheatsLocked: Boolean get() = raHardcoreActive || netplayActive
    val rewindLocked: Boolean get() = raHardcoreActive || netplayActive
    val fastForwardLocked: Boolean get() = raHardcoreActive || netplayActive
    val saveStateLoadLocked: Boolean get() = raHardcoreActive || netplayActive
    val runAheadLocked: Boolean get() = netplayActive
    val overclockLocked: Boolean get() = raHardcoreActive
    val netplayStartLocked: Boolean get() = raHardcoreActive
}

object SettingsInterlockRules {
    fun onEnableConsoleSkin(bezelStyle: String): Pair<Boolean, String> =
        true to "none"

    fun onSelectBezel(bezelStyle: String): Pair<Boolean, String> =
        if (bezelStyle.isNotBlank() && !bezelStyle.equals("none", ignoreCase = true)) {
            false to bezelStyle
        } else {
            false to "none"
        }

    fun enforceCoreConflicts(snap: FullInterlockSnapshot): FullInterlockSnapshot {
        var s = snap
        if (s.consoleSkinEnabled) {
            s = s.copy(
                bezelActive = if (s.autoSkinBezelOrientation) s.bezelActive else false,
                depth3dEnabled = false,
            )
            if (s.isStretchAspect) s = s.copy(isStretchAspect = false)
        } else if (s.bezelActive && s.isStretchAspect) {
            s = s.copy(isStretchAspect = false)
        }
        if (s.raHardcoreActive) {
            s = s.copy(netplayActive = false)
        }
        if (s.isMaxPerformance) {
            s = s.copy(depth3dEnabled = false, isFsrFilter = false)
        }
        return s
    }
}
