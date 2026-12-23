package com.stormn64.emulator.ui

import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.ui.common.hasVisiblePreviewPixels
import com.stormn64.emulator.ui.emulator.EmulatorCoreConfigSync
import com.stormn64.emulator.ui.emulator.EmulatorInputBridge
import com.stormn64.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import com.stormn64.emulator.ui.emulator.overlay.REWIND_RADIAL_SPEEDS
import com.stormn64.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormn64.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormn64.emulator.ui.emulator.overlay.resolvePlatformLayoutMeta
import com.stormn64.emulator.ui.emulator.overlay.resolveRadialSectorIndex
import com.stormn64.emulator.ui.emulator.overlay.resolveRadialSectorOffset
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import com.stormn64.emulator.ui.settings.N64GamepadPortPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.n64.NativeCore
import java.io.File

/**
 * Verifies:
 * 1. Fractional Rewind speed accumulator (0.5x..4x) & radial wheel sector mapping.
 * 2. Player 2 slot assignment, swap (1P <-> 2P), and multi-player button/analog table routing.
 * 3. Per-platform overlay buttons across N64, N64DD, iQue Player, and Seta Aleck 64 (incl. COIN & TEST).
 * 4. Shader gallery preview non-blank check and asset extraction revision marker.
 * 5. Bottom-center back button invariants in dialogs & zero hardcoded "Rewind" UI strings.
 */
class RewindSpeedAndPlayer2AuditTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate STORM N64 repository root")
    }

    @Test
    fun rewindSpeedAccumulatorAndRadialWheelOperateAccurately() {
        assertEquals(1.0f, N64CoreConfig().rewindSpeedMultiplier, 0.001f)
        assertEquals(6, REWIND_RADIAL_SPEEDS.size)
        assertEquals(
            listOf("0.5x", "1x", "1.5x", "2x", "3x", "4x"),
            REWIND_RADIAL_SPEEDS.map { it.label },
        )
        assertEquals("0.5x", formatRewindSpeedLabel(0.5f))
        assertEquals("1x", formatRewindSpeedLabel(1.0f))
        assertEquals("1.5x", formatRewindSpeedLabel(1.5f))
        assertEquals("4x", formatRewindSpeedLabel(4.0f))

        // 0.5x true slow-motion (0.10 frames/tick = 6 game fps) accumulates 1 step across 10 ticks
        var acc = 0f
        var stepsHalf = 0
        repeat(10) {
            val (steps, rem) = EmulatorCoreConfigSync.resolveRewindStepsForTick(acc, 0.5f)
            stepsHalf += steps
            acc = rem
        }
        assertEquals(1, stepsHalf)
        assertEquals(0f, acc, 0.001f)

        // 1.5x (0.50 frames/tick) accumulates 5 steps across 10 ticks
        acc = 0f
        var stepsOneAndHalf = 0
        repeat(10) {
            val (steps, rem) = EmulatorCoreConfigSync.resolveRewindStepsForTick(acc, 1.5f)
            stepsOneAndHalf += steps
            acc = rem
        }
        assertEquals(5, stepsOneAndHalf)
        assertEquals(0f, acc, 0.001f)

        // Clamping lower and upper bounds (4x = 3.50 frames/tick -> 3 steps; 0.1f -> 0.10f)
        assertEquals(3, EmulatorCoreConfigSync.resolveRewindStepsForTick(0f, 9.0f).first)
        val (sZero, remLow) = EmulatorCoreConfigSync.resolveRewindStepsForTick(0f, 0.1f)
        assertEquals(0, sZero)
        assertEquals(0.10f, remLow, 0.001f)

        // Radial sector geometry maps every speed index deterministically
        val center = Offset(500f, 500f)
        for (idx in REWIND_RADIAL_SPEEDS.indices) {
            val pt = resolveRadialSectorOffset(center, 180f, idx, REWIND_RADIAL_SPEEDS.size)
            assertEquals(
                idx,
                resolveRadialSectorIndex(pt - center, deadRadiusPx = 40f, sectorCount = REWIND_RADIAL_SPEEDS.size),
            )
        }
    }

    @Test
    fun player2GamepadSlotAssignmentSwapAndFastTableWorkSimultaneously() {
        val dev1 = Triple(101, "Xbox Wireless Controller", 1)
        val dev2 = Triple(202, "8BitDo Pro 2", 2)
        val assigned = N64GamepadPortPrefs.assignDeviceSlots(listOf(dev1, dev2), swap12 = false)
        assertEquals(0, assigned[0].assignedSlot)
        assertEquals(1, assigned[1].assignedSlot)

        // Single-device controllerNumber=0 fallback defaults to slot 0, swaps cleanly to slot 1
        val devZero = Triple(303, "Generic Bluetooth Pad", 0)
        val singleNormal = N64GamepadPortPrefs.assignDeviceSlots(listOf(devZero), swap12 = false)
        assertEquals(0, singleNormal.single().assignedSlot)
        val singleSwapped = N64GamepadPortPrefs.assignDeviceSlots(listOf(devZero), swap12 = true)
        assertEquals(1, singleSwapped.single().assignedSlot)

        // Swapping P1 <-> P2 reassigns physical controllers without disconnecting either
        val swapped = N64GamepadPortPrefs.assignDeviceSlots(listOf(dev1, dev2), swap12 = true)
        assertEquals(1, swapped[0].assignedSlot)
        assertEquals(0, swapped[1].assignedSlot)

        // Player 2 fast input table maps gameplay buttons (A, B, Z, Start, C-buttons) while skipping P1-only hotkeys
        val p2Table = EmulatorInputBridge.buildFastInputTable(slot = 1) { action ->
            when (action) {
                PhysicalAction.A -> KeyEvent.KEYCODE_BUTTON_B
                PhysicalAction.B -> KeyEvent.KEYCODE_BUTTON_A
                PhysicalAction.Z -> KeyEvent.KEYCODE_BUTTON_L2
                PhysicalAction.START -> KeyEvent.KEYCODE_BUTTON_START
                PhysicalAction.TURBO_A -> KeyEvent.KEYCODE_BUTTON_X
                PhysicalAction.REWIND -> KeyEvent.KEYCODE_BUTTON_SELECT
                else -> 0
            }
        }
        assertEquals(NativeCore.KEY_A, p2Table.keyMasks[KeyEvent.KEYCODE_BUTTON_B])
        assertEquals(NativeCore.KEY_B, p2Table.keyMasks[KeyEvent.KEYCODE_BUTTON_A])
        assertEquals(NativeCore.KEY_Z, p2Table.keyMasks[KeyEvent.KEYCODE_BUTTON_L2])
        assertEquals(NativeCore.KEY_START, p2Table.keyMasks[KeyEvent.KEYCODE_BUTTON_START])
        assertEquals(NativeCore.KEY_A, p2Table.turboMasks[KeyEvent.KEYCODE_BUTTON_X])
        assertFalse("P2 table must not trigger global hotkeys", p2Table.hotkeyActions.containsKey(KeyEvent.KEYCODE_BUTTON_SELECT))
    }

    @Test
    fun allPlatformsHaveExpectedCoreButtonsAndAleck64IncludesArcadeCoinAndTest() {
        val portrait = 1080f to 2400f
        val landscape = 2400f to 1080f

        for (sys in listOf(ConsoleSystem.N64, ConsoleSystem.N64DD, ConsoleSystem.IQUE, ConsoleSystem.ALECK64)) {
            val profile = N64Prefs.defaultOverlayFor(sys)
            val meta = resolvePlatformLayoutMeta(sys, profile)
            assertEquals(sys == ConsoleSystem.ALECK64, meta.isArcadeSystem)
            assertEquals(
                when (sys) {
                    ConsoleSystem.ALECK64 -> "COIN"
                    ConsoleSystem.N64DD -> "64DD"
                    ConsoleSystem.IQUE -> "HOME"
                    else -> ""
                },
                meta.platActionLabel,
            )
            for ((w, h) in listOf(portrait, landscape)) {
                val playfield = PlayfieldLayoutSolver.solve(
                    containerW = w.toInt(),
                    containerH = h.toInt(),
                    nativeW = 320,
                    nativeH = 240,
                    skinId = N64SkinId.NONE,
                    aspectMode = 0,
                    densityPx = 2.625f,
                )
                val r = computeOverlayControlRects(
                    width = w,
                    height = h,
                    system = sys,
                    profile = profile,
                    densityPx = 2.625f,
                    playfieldLayout = playfield,
                )
                assertTrue("$sys analog stick radius must be > 0", r.analogRadius > 1f)
                assertTrue("$sys A/B radii must be > 0", r.btnARadius > 1f && r.btnBRadius > 1f)
                assertTrue("$sys C-button radius must be > 0", r.cButtonRadius > 1f)
                assertTrue("$sys L/R/Z/START must be > 0", r.shoulderLW > 1f && r.shoulderRW > 1f && r.selectW > 1f && r.startW > 1f)
                if (sys == ConsoleSystem.ALECK64) {
                    assertTrue("Aleck 64 COIN pill must be visible", r.platActionW > 1f && r.platActionH > 1f)
                    assertTrue("Aleck 64 TEST pill must be visible", r.aleckTestW > 1f && r.aleckTestH > 1f)
                    assertTrue("Aleck 64 TEST mask wired", NativeCore.KEY_ALECK_TEST != 0)
                    assertTrue("Aleck 64 COIN mask wired", NativeCore.KEY_ALECK_COIN != 0)
                } else {
                    assertTrue("$sys D-Pad must be visible", r.dpadRadius > 1f)
                }
            }
        }
    }

    @Test
    fun shaderPreviewSanityCheckAndBottomCenterBackAndDropdownInvariantsHold() {
        assertFalse(hasVisiblePreviewPixels(IntArray(64)))
        assertFalse(hasVisiblePreviewPixels(IntArray(64) { 0xFF000000.toInt() }))
        assertTrue(hasVisiblePreviewPixels(IntArray(64) { idx -> if (idx == 10) 0xFF38BDF8.toInt() else 0xFF000000.toInt() }))
        assertTrue("ShaderRepository asset revision must be bumped >= 2", ShaderRepository.SHADER_ASSET_REVISION >= 2)

        val root = resolveRepoRoot()
        val wmDialogs = File(root, "app/src/main/java/com/stormn64/emulator/ui/common/WatermelonDialogs.kt").readText(Charsets.UTF_8)
        assertTrue(
            "StormDsDialogScaffold must anchor UnifiedBackButton at Alignment.BottomCenter",
            wmDialogs.contains("Alignment.BottomCenter") && wmDialogs.contains("UnifiedBackButton(onClick = onDismiss)"),
        )
        val shaderDlg = File(root, "app/src/main/java/com/stormn64/emulator/ui/common/StormShaderGalleryDialog.kt").readText(Charsets.UTF_8)
        assertFalse("Shader gallery must not show top-right close X button", shaderDlg.contains("showCloseButton = true"))
        assertTrue("Shader gallery must render bottom-center UnifiedBackButton", shaderDlg.contains("UnifiedBackButton(onClick = onDismiss)"))

        val dockBar = File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/overlay/GamepadDockBar.kt").readText(Charsets.UTF_8)
        assertFalse("GamepadDockBar must not contain hardcoded Rewind string", dockBar.contains("\"Rewind\""))
    }

    @Test
    fun rules21To24ContractsHoldAcrossAndroidWindowsAndCore() {
        val root = resolveRepoRoot()

        // Rule 21: Landscape full-height dialogs + compact bottom-center back bar
        val pauseKt = File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/PauseMenuOverlay.kt").readText(Charsets.UTF_8)
        assertFalse("PauseMenuOverlay landscape must not clip grid to 260.dp", pauseKt.contains("260.dp"))
        assertFalse("PauseMenuOverlay must remove 1P/2P VirtualPortSelectorBar", pauseKt.contains("VirtualPortSelectorBar"))

        val hwTabKt = File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/PauseMenuHardwareTab.kt").readText(Charsets.UTF_8)
        assertFalse("PauseMenuHardwareTab must remove VirtualPortSelectorBar", hwTabKt.contains("VirtualPortSelectorBar"))

        // Rule 22: ALECK64 left-control switches strictly between 8-Way Lever (1) and Floating Stick (2), never D-Pad (0)
        val rawAleck = com.stormn64.emulator.model.SystemOverlayProfile(leftControlMode = 0, showDpad = true, useAnalogStick = false)
        assertEquals(1, rawAleck.effectiveLeftControlMode(ConsoleSystem.ALECK64))
        val normAleck = com.stormn64.emulator.data.N64ConfigDefaults.normalizeOverlayProfile(ConsoleSystem.ALECK64, rawAleck)
        assertEquals(1, normAleck.leftControlMode)
        assertFalse(normAleck.showDpad)
        assertTrue(normAleck.useAnalogStick)
        val normFloat = com.stormn64.emulator.data.N64ConfigDefaults.normalizeOverlayProfile(
            ConsoleSystem.ALECK64,
            rawAleck.copy(leftControlMode = 2),
        )
        assertEquals(2, normFloat.leftControlMode)
        assertTrue(dockBarHasArcadeToggle(root))

        // Rule 23 & 24: Single-player touch overlay ONLY, auto-hide ON by default, 2P + Netplay stick & relay wiring
        val defaultCfg = N64CoreConfig()
        assertTrue("hideTouchOnGamepad must default to true", defaultCfg.hideTouchOnGamepad)
        assertEquals(15, defaultCfg.analogDeadzonePercent)

        val bridgeKt = File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/EmulatorInputBridge.kt").readText(Charsets.UTF_8)
        assertFalse("EmulatorInputBridge must lock touch to P1 (no activeVirtualPort)", bridgeKt.contains("activeVirtualPort"))
        assertTrue("EmulatorInputBridge must clearTouchInput on hide", bridgeKt.contains("fun clearTouchInput()"))

        val transportCpp = File(root, "core/src/storm_netplay_transport.cpp").readText(Charsets.UTF_8)
        assertTrue("Netplay transport must queue outbound packets when relay callback is null", transportCpp.contains("tx_queue_"))
        val coreCpp = File(root, "core/src/storm_n64_core.cpp").readText(Charsets.UTF_8)
        assertTrue("Native core must transmit sticks & isolate remote_keys", coreCpp.contains("remote_keys[rslot]"))

        val winStore = File(root, "windows/src/StormN64.Core/Configuration/N64SettingsStore.cs").readText(Charsets.UTF_8)
        assertTrue(winStore.contains("public bool HideTouchOnGamepad { get; set; } = true;"))
        assertTrue(winStore.contains("public int AnalogDeadzonePercent { get; set; } = 15;"))

        val winSessionView = File(root, "windows/src/StormN64.UI/Views/Emulation/SingleScreenSessionView.cs").readText(Charsets.UTF_8)
        assertTrue("Windows session view must honor HideTouchOnGamepad", winSessionView.contains("settings.HideTouchOnGamepad"))
    }

    private fun dockBarHasArcadeToggle(root: File): Boolean {
        val dockBar = File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/overlay/GamepadDockBar.kt").readText(Charsets.UTF_8)
        return dockBar.contains("isArcadeSystem") && dockBar.contains("STICK_TOGGLE")
    }
}
