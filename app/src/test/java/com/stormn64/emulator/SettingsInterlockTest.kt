package com.stormn64.emulator

import com.stormn64.emulator.ui.settings.FullInterlockSnapshot
import com.stormn64.emulator.ui.settings.SettingsInterlockRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsInterlockTest {

    @Test
    fun skinAndBezelAreMutuallyExclusive() {
        val (skinOn, bezOff) = SettingsInterlockRules.onEnableConsoleSkin("hardware_art")
        assertTrue(skinOn)
        assertTrue(bezOff == "none")

        val snapWithSkin = FullInterlockSnapshot(consoleSkinEnabled = true, bezelActive = false)
        assertTrue(snapWithSkin.bezelLockedBySkin)
        assertFalse(snapWithSkin.skinLockedByBezel)

        val (skinOff, bezOn) = SettingsInterlockRules.onSelectBezel("cyber_arcade")
        assertFalse(skinOff)
        assertTrue(bezOn == "cyber_arcade")

        val snapWithBezel = FullInterlockSnapshot(consoleSkinEnabled = false, bezelActive = true)
        assertTrue(snapWithBezel.skinLockedByBezel)
        assertFalse(snapWithBezel.bezelLockedBySkin)
    }

    @Test
    fun slangpAndMaxPerfLockFsrAndFilters() {
        val slangpSnap = FullInterlockSnapshot(hasActiveSlangp = true, isFsrFilter = true)
        assertTrue(slangpSnap.builtinFiltersLocked)
        assertTrue(slangpSnap.fsr3Locked)
        assertTrue(slangpSnap.fsrParamsLocked)

        val maxPerfSnap = FullInterlockSnapshot(isMaxPerformance = true, isFsrFilter = true)
        assertTrue(maxPerfSnap.fsr3Locked)
        assertTrue(maxPerfSnap.frameGenLocked)
        assertTrue(maxPerfSnap.depth3dLocked)
    }

    @Test
    fun stretchLocksSkinBezelAndDepth3d() {
        val stretchSnap = FullInterlockSnapshot(isStretchAspect = true)
        assertTrue(stretchSnap.skinLockedByBezel)
        assertTrue(stretchSnap.bezelLockedBySkin)
        assertTrue(stretchSnap.integerScaleLocked)
        assertTrue(stretchSnap.depth3dLocked)
    }

    @Test
    fun raHardcoreAndNetplayLockCheatsRewindSaveLoad() {
        val raSnap = FullInterlockSnapshot(raHardcoreActive = true)
        assertTrue(raSnap.cheatsLocked)
        assertTrue(raSnap.rewindLocked)
        assertTrue(raSnap.fastForwardLocked)
        assertTrue(raSnap.saveStateLoadLocked)
        assertTrue(raSnap.overclockLocked)
        assertTrue(raSnap.netplayStartLocked)

        val netSnap = FullInterlockSnapshot(netplayActive = true)
        assertTrue(netSnap.cheatsLocked)
        assertTrue(netSnap.rewindLocked)
        assertTrue(netSnap.runAheadLocked)
    }

    @Test
    fun softwareAndGlesLockVulkanDriversAndShaders() {
        val gles = FullInterlockSnapshot(backendKind = 0)
        assertTrue(gles.customDriverLocked)
        val vulkan = FullInterlockSnapshot(backendKind = 1)
        assertFalse(vulkan.customDriverLocked)
        val soft = FullInterlockSnapshot(backendKind = 2)
        assertTrue(soft.customDriverLocked)
        assertTrue(soft.slangpLocked)
        assertTrue(soft.fsr3Locked)
    }
}
