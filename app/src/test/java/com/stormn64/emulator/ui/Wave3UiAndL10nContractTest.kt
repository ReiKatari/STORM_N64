package com.stormn64.emulator.ui

import com.stormn64.emulator.ui.emulator.EmulatorCoreConfigSync
import com.stormn64.emulator.ui.emulator.overlay.FAST_FORWARD_RADIAL_SPEEDS
import com.stormn64.emulator.ui.emulator.overlay.formatFastForwardLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Wave3UiAndL10nContractTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(6) {
            if (cur != null && File(cur, "app/build.gradle.kts").isFile) return cur!!
            cur = cur?.parentFile
        }
        return File("""F:\STORM N64""")
    }

    @Test
    fun eightSpeedPresetsAndSlowMotionPaceAreSupported() {
        assertEquals(8, FAST_FORWARD_RADIAL_SPEEDS.size)
        assertEquals(listOf("0.5x", "1x", "2x", "3x", "4x", "5x", "6x", "MAX"), FAST_FORWARD_RADIAL_SPEEDS.map { it.label })
        assertEquals("0.5x", formatFastForwardLabel(0.5f, "MAX"))
        assertEquals("MAX", formatFastForwardLabel(16.0f, "MAX"))

        val slowPace = EmulatorCoreConfigSync.resolveFastForwardPace(ff = true, slow = false, rawMult = 0.5f)
        assertFalse(slowPace.isUnlimited)
        assertEquals(0.5f, slowPace.effectiveMult, 0.01f)
        assertEquals(1, slowPace.stepsPerTick)

        val x6Pace = EmulatorCoreConfigSync.resolveFastForwardPace(ff = true, slow = false, rawMult = 6.0f)
        assertFalse(x6Pace.isUnlimited)
        assertEquals(6.0f, x6Pace.effectiveMult, 0.01f)
        assertEquals(6, x6Pace.stepsPerTick)

        val maxPace = EmulatorCoreConfigSync.resolveFastForwardPace(ff = true, slow = false, rawMult = 16.0f)
        assertTrue(maxPace.isUnlimited)
    }

    @Test
    fun portraitEightCircleCapWalkthroughVideoOptionsAndAsyncTeardownArePresent() {
        val root = resolveRepoRoot()
        val dock = File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/overlay/GamepadDockBar.kt").readText(Charsets.UTF_8)
        assertTrue(dock.contains(".take(8)"))
        assertTrue(dock.contains("a11y_hotkey_menu"))
        assertTrue(dock.contains("drawBehind"))

        val walkthrough = File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/StormWalkthroughOverlay.kt").readText(Charsets.UTF_8)
        assertTrue(walkthrough.contains("Alignment.TopCenter"))
        assertTrue(walkthrough.contains("BackHandler"))
        assertTrue(walkthrough.contains("UnifiedBackButton"))

        val syncKt = File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/EmulatorCoreConfigSync.kt").readText(Charsets.UTF_8)
        assertTrue(syncKt.contains("nativeSetExtraVideoOptions"))
        assertTrue(syncKt.contains("upscaleMode"))
        assertTrue(syncKt.contains("performAutoLoadOnStartLocked"))

        val ctrlKt = File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/EmulatorController.kt").readText(Charsets.UTF_8)
        assertTrue(ctrlKt.contains("StormN64Teardown"))
    }
}
