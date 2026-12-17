package com.stormn64.emulator.ui

import android.view.KeyEvent
import android.view.MotionEvent
import com.stormn64.emulator.model.GamepadAxisBinding
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.ui.emulator.EmulatorInputBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.n64.NativeCore
import java.io.File

class GamepadHotkeyAndBackTest {

    private fun resolveRepoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(6) {
            if (File(dir, "app/build.gradle.kts").isFile) return dir
            dir = dir.parentFile ?: return@repeat
        }
        return File("""F:\STORM N64""")
    }

    @Test
    fun axisBindingDefaultsAndBaselineDeltaCaptureWorkCleanly() {
        assertEquals(GamepadAxisBinding.encode(MotionEvent.AXIS_RZ, false), PhysicalAction.C_UP.defaultKeyCode)
        assertEquals(GamepadAxisBinding.encode(MotionEvent.AXIS_RZ, true), PhysicalAction.C_DOWN.defaultKeyCode)
        assertEquals(GamepadAxisBinding.encode(MotionEvent.AXIS_Z, false), PhysicalAction.C_LEFT.defaultKeyCode)
        assertEquals(GamepadAxisBinding.encode(MotionEvent.AXIS_Z, true), PhysicalAction.C_RIGHT.defaultKeyCode)

        GamepadAxisBinding.resetCaptureBaselines()
        val resting = mapOf(
            MotionEvent.AXIS_Z to 0.0f,
            MotionEvent.AXIS_LTRIGGER to -1.0f,
        )
        assertNull(GamepadAxisBinding.detectCapturedAxis(deviceId = 3, axisValues = resting, threshold = 0.50f))

        val deflected = mapOf(
            MotionEvent.AXIS_Z to 0.55f,
            MotionEvent.AXIS_LTRIGGER to -1.0f,
        )
        assertEquals(
            GamepadAxisBinding.encode(MotionEvent.AXIS_Z, true),
            GamepadAxisBinding.detectCapturedAxis(deviceId = 3, axisValues = deflected, threshold = 0.50f),
        )
    }

    @Test
    fun n64HotkeyOnRightStickWinsOverCRightAndSupportsHoldRewind() {
        val table = EmulatorInputBridge.buildFastInputTable(slot = 0) { act ->
            when (act) {
                PhysicalAction.C_UP,
                PhysicalAction.C_DOWN,
                PhysicalAction.C_LEFT,
                PhysicalAction.C_RIGHT,
                -> act.defaultKeyCode
                PhysicalAction.REWIND -> GamepadAxisBinding.encode(MotionEvent.AXIS_Z, true)
                else -> 0
            }
        }
        val activeHotkeys = BooleanArray(PhysicalAction.entries.size)
        val events = ArrayList<Pair<PhysicalAction, Boolean>>()
        var rewindHeld = false

        val rightEval = EmulatorInputBridge.evaluateAxisBindings(
            table = table,
            slotHotkeys = activeHotkeys,
            axisValueProvider = { axis -> if (axis == MotionEvent.AXIS_Z) 0.70f else 0f },
            onHotkeyChanged = { act, pressed ->
                events.add(act to pressed)
                if (act == PhysicalAction.REWIND) rewindHeld = pressed
            },
        )
        assertTrue(rewindHeld)
        assertEquals(listOf(PhysicalAction.REWIND to true), events)
        assertEquals("C_RIGHT must be suppressed when RS-> is bound to REWIND", 0, rightEval.customKeyBits and NativeCore.KEY_C_RIGHT)
        assertEquals("Fallback C_RIGHT must also be suppressed", 0, rightEval.cButtonBits and NativeCore.KEY_C_RIGHT)

        // Holding at 0.35f keeps rewindHeld active
        events.clear()
        EmulatorInputBridge.evaluateAxisBindings(
            table = table,
            slotHotkeys = activeHotkeys,
            axisValueProvider = { axis -> if (axis == MotionEvent.AXIS_Z) 0.35f else 0f },
            onHotkeyChanged = { act, pressed ->
                events.add(act to pressed)
                if (act == PhysicalAction.REWIND) rewindHeld = pressed
            },
        )
        assertTrue(rewindHeld)
        assertTrue(events.isEmpty())

        // Opposite direction (AXIS_Z -) still triggers C_LEFT
        val leftEval = EmulatorInputBridge.evaluateAxisBindings(
            table = table,
            slotHotkeys = activeHotkeys,
            axisValueProvider = { axis -> if (axis == MotionEvent.AXIS_Z) -0.80f else 0f },
            onHotkeyChanged = { act, pressed ->
                events.add(act to pressed)
                if (act == PhysicalAction.REWIND) rewindHeld = pressed
            },
        )
        assertFalse(rewindHeld)
        assertEquals(listOf(PhysicalAction.REWIND to false), events)
        assertTrue((leftEval.customKeyBits and NativeCore.KEY_C_LEFT) != 0)
    }

    @Test
    fun multiPlayerPortTablesSupportP1ToP4Independently() {
        val p1 = EmulatorInputBridge.buildFastInputTable(slot = 0) { act ->
            when (act) {
                PhysicalAction.A -> KeyEvent.KEYCODE_BUTTON_A
                PhysicalAction.REWIND -> GamepadAxisBinding.encode(MotionEvent.AXIS_RX, true)
                else -> 0
            }
        }
        val p3 = EmulatorInputBridge.buildFastInputTable(slot = 2) { act ->
            when (act) {
                PhysicalAction.A -> KeyEvent.KEYCODE_BUTTON_B
                PhysicalAction.REWIND -> GamepadAxisBinding.encode(MotionEvent.AXIS_RX, true)
                else -> 0
            }
        }
        assertEquals(NativeCore.KEY_A, p1.keyMasks[KeyEvent.KEYCODE_BUTTON_A])
        assertEquals(NativeCore.KEY_A, p3.keyMasks[KeyEvent.KEYCODE_BUTTON_B])
        assertNull(p3.keyMasks[KeyEvent.KEYCODE_BUTTON_A])
        assertTrue(p1.axisActionOrdinals.contains(PhysicalAction.REWIND.ordinal))
        assertFalse(p3.axisActionOrdinals.contains(PhysicalAction.REWIND.ordinal))
    }

    @Test
    fun emulatorAndSettingsActivitiesEnforceBackPauseAndImmediateCacheRefresh() {
        val repoRoot = resolveRepoRoot()
        val emuKt = File(repoRoot, "app/src/main/java/com/stormn64/emulator/ui/emulator/EmulatorActivity.kt").readText(Charsets.UTF_8)
        assertTrue(emuKt.contains("onBackPressedDispatcher.addCallback("))
        assertTrue(emuKt.contains("handleSystemBackPressed()"))
        assertTrue(emuKt.contains("inputBridge.rebuildFastInputCache()"))
        assertTrue(emuKt.contains("inputBridge.onGenericMotionEvent(event)"))

        val settingsKt = File(repoRoot, "app/src/main/java/com/stormn64/emulator/ui/settings/SettingsActivity.kt").readText(Charsets.UTF_8)
        assertTrue(settingsKt.contains("GamepadAxisBinding.resetCaptureBaselines()"))
        assertTrue(settingsKt.contains("GamepadAxisBinding.detectCapturedAxis("))
    }
}
