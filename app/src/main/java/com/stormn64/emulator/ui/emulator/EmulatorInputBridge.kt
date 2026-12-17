package com.stormn64.emulator.ui.emulator

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.util.SparseIntArray
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.ui.settings.N64GamepadPortPrefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.FastForwardMode
import com.stormn64.emulator.model.GamepadAxisBinding
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.ui.emulator.overlay.formatFastForwardLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.stormgames.n64.NativeCore
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicIntegerArray
import kotlin.math.abs
import kotlin.math.roundToInt

internal class FastPlayerInputTable(
    val keyMasks: Map<Int, Int>,
    val turboMasks: Map<Int, Int>,
    val hotkeyActions: Map<Int, IntArray>,
    val axisCodes: IntArray,
    val axisPositive: BooleanArray,
    val axisCoreMasks: IntArray,
    val axisIsTurbo: BooleanArray,
    val axisActionOrdinals: IntArray,
    val boundAxisDirMasks: Map<Int, Int>,
    val hotkeyAxisDirMasks: Map<Int, Int>,
)

internal data class AxisMotionEvalResult(
    val customKeyBits: Int,
    val customTurboBits: Int,
    val cButtonBits: Int,
)

/**
 * Handles physical gamepad/keyboard mapping across 1P-4P N64 ports,
 * right stick (AXIS_Z/AXIS_RZ) -> C-Buttons, left stick -> analog stick,
 * 64DD touch-mouse delta/click forwarding, and all emulator hotkeys.
 */
internal class EmulatorInputBridge(
    private val context: Context,
    private val activityScope: CoroutineScope,
    private val controller: EmulatorController,
    private val onSetRewindHeld: (Boolean) -> Unit,
    private val onToggleOrientationLock: () -> Unit = {},
    private val isAxisBinding: (Int) -> Boolean = { code -> GamepadAxisBinding.isAxis(code) },
) {
    companion object {
        const val MAX_PLAYERS = 4
        const val DIR_POS = 1
        const val DIR_NEG = 2

        internal fun buildFastInputTable(
            slot: Int,
            isAxisBinding: (Int) -> Boolean = { code -> GamepadAxisBinding.isAxis(code) },
            keyCodeProvider: (PhysicalAction) -> Int,
        ): FastPlayerInputTable {
            val grouped = LinkedHashMap<Int, MutableList<PhysicalAction>>()
            for (act in PhysicalAction.entries) {
                if (slot > 0 && act.coreKeyMask == 0) continue
                val code = runCatching { keyCodeProvider(act) }.getOrDefault(0)
                if (code != 0) grouped.getOrPut(code) { ArrayList(2) }.add(act)
            }

            val keyMasks = HashMap<Int, Int>()
            val turboMasks = HashMap<Int, Int>()
            val hotkeyMap = HashMap<Int, IntArray>()
            val axCodes = ArrayList<Int>()
            val axPos = ArrayList<Boolean>()
            val axMasks = ArrayList<Int>()
            val axTurbo = ArrayList<Boolean>()
            val axOrds = ArrayList<Int>()
            val boundAxisDirMasks = HashMap<Int, Int>()
            val hotkeyAxisDirMasks = HashMap<Int, Int>()

            for ((code, actions) in grouped) {
                val hasHotkey = actions.any { it.coreKeyMask == 0 }
                if (isAxisBinding(code)) {
                    val axis = GamepadAxisBinding.axisCode(code)
                    val pos = GamepadAxisBinding.isPositive(code)
                    val dirBit = if (pos) DIR_POS else DIR_NEG
                    boundAxisDirMasks[axis] = (boundAxisDirMasks[axis] ?: 0) or dirBit
                    if (hasHotkey) {
                        hotkeyAxisDirMasks[axis] = (hotkeyAxisDirMasks[axis] ?: 0) or dirBit
                    }
                    for (act in actions) {
                        if (hasHotkey && act.coreKeyMask != 0) continue
                        axCodes.add(axis)
                        axPos.add(pos)
                        axMasks.add(act.coreKeyMask)
                        axTurbo.add(act.isTurbo)
                        axOrds.add(if (act.coreKeyMask == 0) act.ordinal else -1)
                    }
                } else {
                    var kMask = 0
                    var tMask = 0
                    var hkCount = 0
                    for (act in actions) {
                        if (act.coreKeyMask == 0) {
                            hkCount++
                        } else if (!hasHotkey) {
                            if (act.isTurbo) tMask = tMask or act.coreKeyMask else kMask = kMask or act.coreKeyMask
                        }
                    }
                    if (kMask != 0) keyMasks[code] = kMask
                    if (tMask != 0) turboMasks[code] = tMask
                    if (hkCount > 0) {
                        val arr = IntArray(hkCount)
                        var idx = 0
                        for (act in actions) if (act.coreKeyMask == 0) arr[idx++] = act.ordinal
                        hotkeyMap[code] = arr
                    }
                }
            }

            return FastPlayerInputTable(
                keyMasks = keyMasks,
                turboMasks = turboMasks,
                hotkeyActions = hotkeyMap,
                axisCodes = axCodes.toIntArray(),
                axisPositive = axPos.toBooleanArray(),
                axisCoreMasks = axMasks.toIntArray(),
                axisIsTurbo = axTurbo.toBooleanArray(),
                axisActionOrdinals = axOrds.toIntArray(),
                boundAxisDirMasks = boundAxisDirMasks,
                hotkeyAxisDirMasks = hotkeyAxisDirMasks,
            )
        }

        internal fun filterUnboundAxisDirection(
            table: FastPlayerInputTable?,
            axis: Int,
            rawValue: Float,
        ): Float {
            val mask = table?.boundAxisDirMasks?.get(axis) ?: 0
            if (mask == 0) return rawValue
            if (rawValue > 0f && (mask and DIR_POS) != 0) return 0f
            if (rawValue < 0f && (mask and DIR_NEG) != 0) return 0f
            return rawValue
        }

        internal fun evaluateAxisBindings(
            table: FastPlayerInputTable,
            slotHotkeys: BooleanArray,
            axisValueProvider: (Int) -> Float,
            onHotkeyChanged: (PhysicalAction, Boolean) -> Unit,
        ): AxisMotionEvalResult {
            val allActions = PhysicalAction.entries
            var customKeyBits = 0
            var customTurboBits = 0
            for (i in table.axisCodes.indices) {
                val value = axisValueProvider(table.axisCodes[i])
                val cMask = table.axisCoreMasks[i]
                if (cMask != 0) {
                    val pressed = GamepadAxisBinding.evaluateAxisWithHysteresis(
                        normalizedValue = value,
                        positive = table.axisPositive[i],
                        wasPressed = false,
                    )
                    if (pressed) {
                        if (table.axisIsTurbo[i]) customTurboBits = customTurboBits or cMask
                        else customKeyBits = customKeyBits or cMask
                    }
                } else {
                    val actOrd = table.axisActionOrdinals[i]
                    if (actOrd in slotHotkeys.indices && actOrd in allActions.indices) {
                        val wasPressed = slotHotkeys[actOrd]
                        val pressed = GamepadAxisBinding.evaluateAxisWithHysteresis(
                            normalizedValue = value,
                            positive = table.axisPositive[i],
                            wasPressed = wasPressed,
                        )
                        if (pressed != wasPressed) {
                            slotHotkeys[actOrd] = pressed
                            onHotkeyChanged(allActions[actOrd], pressed)
                        }
                    }
                }
            }
            val rzX = filterUnboundAxisDirection(table, MotionEvent.AXIS_Z, axisValueProvider(MotionEvent.AXIS_Z))
            val rzY = filterUnboundAxisDirection(table, MotionEvent.AXIS_RZ, axisValueProvider(MotionEvent.AXIS_RZ))
            var cBits = 0
            val hotkeyZ = table.hotkeyAxisDirMasks[MotionEvent.AXIS_Z] ?: 0
            val hotkeyRx = table.hotkeyAxisDirMasks[MotionEvent.AXIS_RX] ?: 0
            val hotkeyRz = table.hotkeyAxisDirMasks[MotionEvent.AXIS_RZ] ?: 0
            val hotkeyRy = table.hotkeyAxisDirMasks[MotionEvent.AXIS_RY] ?: 0
            if (rzX < -0.45f && ((hotkeyZ or hotkeyRx) and DIR_NEG) == 0) cBits = cBits or NativeCore.KEY_C_LEFT
            if (rzX > 0.45f && ((hotkeyZ or hotkeyRx) and DIR_POS) == 0) cBits = cBits or NativeCore.KEY_C_RIGHT
            if (rzY < -0.45f && ((hotkeyRz or hotkeyRy) and DIR_NEG) == 0) cBits = cBits or NativeCore.KEY_C_UP
            if (rzY > 0.45f && ((hotkeyRz or hotkeyRy) and DIR_POS) == 0) cBits = cBits or NativeCore.KEY_C_DOWN
            return AxisMotionEvalResult(customKeyBits, customTurboBits, cBits)
        }
    }

    val isGamepadConnectedState = mutableStateOf(false)
    val connectedPlayersCountState = mutableIntStateOf(0)
    val touchKeyMask = AtomicInteger(0)
    val touchTurboMask = AtomicInteger(0)
    val playerKeyMasks = AtomicIntegerArray(MAX_PLAYERS)
    val playerTurboMasks = AtomicIntegerArray(MAX_PLAYERS)
    val playerAxisKeyMasks = AtomicIntegerArray(MAX_PLAYERS)
    val playerAxisTurboMasks = AtomicIntegerArray(MAX_PLAYERS)
    val playerAxisDpadMasks = AtomicIntegerArray(MAX_PLAYERS)
    val playerRightStickCMasks = AtomicIntegerArray(MAX_PLAYERS)
    val playerAnalogX = AtomicIntegerArray(MAX_PLAYERS)
    val playerAnalogY = AtomicIntegerArray(MAX_PLAYERS)
    val sensorKeyMask = AtomicInteger(0)

    @Volatile private var touchAnalogX = 0
    @Volatile private var touchAnalogY = 0

    private var inputManagerRef: InputManager? = null
    private var inputDeviceListener: InputManager.InputDeviceListener? = null

    @Volatile private var deviceIdToPlayerSlot = SparseIntArray()
    @Volatile private var fastInputTables: Array<FastPlayerInputTable?> = arrayOfNulls(MAX_PLAYERS)
    private val activeAxisHotkeys = Array(MAX_PLAYERS) { BooleanArray(PhysicalAction.entries.size) }

    fun registerDeviceListener() {
        val im = context.getSystemService(InputManager::class.java) ?: return
        inputManagerRef = im
        refreshConnectedGamepadState()
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = refreshConnectedGamepadState()
            override fun onInputDeviceRemoved(deviceId: Int) = refreshConnectedGamepadState()
            override fun onInputDeviceChanged(deviceId: Int) = refreshConnectedGamepadState()
        }
        inputDeviceListener = listener
        im.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
    }

    fun unregisterDeviceListener() {
        inputDeviceListener?.let { l -> inputManagerRef?.unregisterInputDeviceListener(l) }
        inputDeviceListener = null
    }

    fun rebuildFastInputCache() {
        val tables = arrayOfNulls<FastPlayerInputTable>(MAX_PLAYERS)
        for (slot in 0 until MAX_PLAYERS) {
            activeAxisHotkeys[slot].fill(false)
            tables[slot] = buildFastInputTable(slot, isAxisBinding) { act ->
                if (slot == 0) N64Prefs.getKeyCodeForAction(act)
                else N64GamepadPortPrefs.getPlayerKeyCodeForAction(context, slot, act)
            }
        }
        fastInputTables = tables
    }

    fun refreshConnectedGamepadState() {
        val pads = N64GamepadPortPrefs.listConnectedGamepads(context)
        val slotMap = SparseIntArray()
        for (pad in pads) {
            slotMap.put(pad.deviceId, pad.assignedSlot)
        }
        deviceIdToPlayerSlot = slotMap
        isGamepadConnectedState.value = pads.isNotEmpty()
        connectedPlayersCountState.intValue = pads.size
    }

    fun clearTouchInput() {
        touchKeyMask.set(0)
        touchTurboMask.set(0)
        touchAnalogX = 0
        touchAnalogY = 0
        val h = controller.activeHandle()
        if (h != 0L) {
            NativeCore.nativeSetPlayerAnalog(h, 0, playerAnalogX.get(0), playerAnalogY.get(0))
        }
        pushCombinedKeys()
    }

    fun setTouchKeyMask(mask: Int) {
        touchKeyMask.set(mask)
        pushCombinedKeys()
    }

    fun setTouchTurboMask(mask: Int) {
        touchTurboMask.set(mask)
    }

    inline fun updateAtomicSlotMask(arr: AtomicIntegerArray, slot: Int, transform: (Int) -> Int) {
        while (true) {
            val prev = arr.get(slot)
            val next = transform(prev)
            if (prev == next || arr.compareAndSet(slot, prev, next)) break
        }
    }

    fun computeFrameP1Mask(turboPulse: Boolean): Int = computeFrameSlotMask(0, turboPulse)

    fun computeFrameSlotMask(slot: Int, turboPulse: Boolean): Int {
        val s = slot.coerceIn(0, MAX_PLAYERS - 1)
        // Touch overlay drives Player 1 (Port 0) strictly in single-player mode.
        val vTouch = if (s == 0) touchKeyMask.get() else 0
        val vTouchTurbo = if (s == 0) touchTurboMask.get() else 0
        val sensors = if (s == 0) sensorKeyMask.get() else 0
        val slotTurbo = if (turboPulse) (vTouchTurbo or playerTurboMasks.get(s) or playerAxisTurboMasks.get(s)) else 0
        return vTouch or sensors or playerKeyMasks.get(s) or playerAxisKeyMasks.get(s) or
            playerAxisDpadMasks.get(s) or playerRightStickCMasks.get(s) or slotTurbo
    }

    fun pushCombinedKeys() {
        val h = controller.activeHandle()
        if (h == 0L) return
        val p0 = computeFrameSlotMask(0, turboPulse = false)
        NativeCore.nativeSetKeys(h, p0)
        for (port in 1 until MAX_PLAYERS) {
            val slotMask = computeFrameSlotMask(port, turboPulse = false)
            NativeCore.nativeSetPlayerKeys(h, port, slotMask)
        }
    }

    fun onVirtualAnalogChanged(ax: Float, ay: Float) {
        val h = controller.activeHandle()
        if (h == 0L) return
        val cfg = N64Prefs.coreConfigState.value
        if (cfg.ddMouseEnabled && controller.activeSystem == ConsoleSystem.N64DD) {
            val dx = (ax * 18f).roundToInt().coerceIn(-127, 127)
            val dy = (-ay * 18f).roundToInt().coerceIn(-127, 127)
            NativeCore.nativeSetMouseState(h, 0, dx, dy, false, false, true)
            return
        }
        touchAnalogX = (ax * 32767f).toInt().coerceIn(-32767, 32767)
        touchAnalogY = (ay * 32767f).toInt().coerceIn(-32767, 32767)
        val sx = if (touchAnalogX != 0) touchAnalogX else playerAnalogX.get(0)
        val sy = if (touchAnalogY != 0) touchAnalogY else playerAnalogY.get(0)
        NativeCore.nativeSetPlayerAnalog(h, 0, sx, sy)
    }

    fun pulseCoreKey(playerSlot: Int, keyBit: Int) {
        if (keyBit == 0) return
        val slot = playerSlot.coerceIn(0, MAX_PLAYERS - 1)
        val cfg = N64Prefs.coreConfigState.value
        val isDdMouseTap = cfg.ddMouseEnabled && controller.activeSystem == ConsoleSystem.N64DD &&
            (keyBit == NativeCore.KEY_A || keyBit == NativeCore.KEY_B)
        if (isDdMouseTap) {
            val h = controller.activeHandle()
            if (h != 0L) {
                NativeCore.nativeSetMouseState(
                    h, 0, 0, 0,
                    leftBtn = keyBit == NativeCore.KEY_A,
                    rightBtn = keyBit == NativeCore.KEY_B,
                    enabled = true,
                )
            }
            activityScope.launch(Dispatchers.Main) {
                delay(100L)
                val cur = controller.activeHandle()
                if (cur != 0L) {
                    val stillMouse = N64Prefs.coreConfigState.value.ddMouseEnabled &&
                        controller.activeSystem == ConsoleSystem.N64DD
                    NativeCore.nativeSetMouseState(cur, 0, 0, 0, false, false, stillMouse)
                }
            }
            return
        }
        updateAtomicSlotMask(playerKeyMasks, slot) { it or keyBit }
        pushCombinedKeys()
        activityScope.launch(Dispatchers.Main) {
            delay(120L)
            updateAtomicSlotMask(playerKeyMasks, slot) { it and keyBit.inv() }
            pushCombinedKeys()
        }
    }

    fun resolvePlayerSlot(deviceId: Int): Int {
        if (deviceId < 0) return 0
        val idx = deviceIdToPlayerSlot.indexOfKey(deviceId)
        return if (idx >= 0) deviceIdToPlayerSlot.valueAt(idx).coerceIn(0, MAX_PLAYERS - 1) else 0
    }

    fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean? = handleKeyEvent(keyCode, event, pressed = true)

    fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean? = handleKeyEvent(keyCode, event, pressed = false)

    private fun handleKeyEvent(keyCode: Int, event: KeyEvent?, pressed: Boolean): Boolean? {
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN) return null
        if (pressed && (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_BUTTON_MODE)) {
            if (event == null || event.repeatCount == 0) controller.togglePauseMenu()
            return true
        }
        val slot = resolvePlayerSlot(event?.deviceId ?: -1)
        val table = fastInputTables[slot] ?: fastInputTables[0] ?: return null
        val kMask = table.keyMasks[keyCode] ?: 0
        val tMask = table.turboMasks[keyCode] ?: 0
        val hkOrds = table.hotkeyActions[keyCode]
        if (kMask == 0 && tMask == 0 && hkOrds == null) return null

        var updatedMask = false
        if (tMask != 0) {
            updateAtomicSlotMask(playerTurboMasks, slot) { if (pressed) it or tMask else it and tMask.inv() }
            updatedMask = true
        }
        if (kMask != 0) {
            updateAtomicSlotMask(playerKeyMasks, slot) { if (pressed) it or kMask else it and kMask.inv() }
            updatedMask = true
        }
        if (hkOrds != null && (!pressed || event == null || event.repeatCount == 0)) {
            val allActions = PhysicalAction.entries
            for (i in hkOrds.indices) {
                val ord = hkOrds[i]
                if (ord in allActions.indices) handleHotkey(allActions[ord], pressed)
            }
        }
        if (updatedMask) pushCombinedKeys()
        return true
    }

    fun onGenericMotionEvent(event: MotionEvent?): Boolean {
        if (event == null) return false
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        val isGamepad = (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystick && !isGamepad) return false

        val slot = resolvePlayerSlot(event.deviceId)
        val table = fastInputTables[slot] ?: fastInputTables[0]
        val dev = event.device
        fun readNormalizedAxis(axis: Int): Float {
            val raw = event.getAxisValue(axis)
            val range = dev?.getMotionRange(axis, event.source) ?: dev?.getMotionRange(axis)
            return if (range != null) {
                GamepadAxisBinding.normalizeAxisValue(axis, raw, range.min, range.max)
            } else {
                GamepadAxisBinding.normalizeAxisValue(axis, raw)
            }
        }
        val eval = if (table != null) {
            evaluateAxisBindings(table, activeAxisHotkeys[slot], ::readNormalizedAxis) { act, pressed ->
                handleHotkey(act, pressed)
            }
        } else {
            AxisMotionEvalResult(0, 0, 0)
        }
        playerAxisKeyMasks.set(slot, eval.customKeyBits)
        playerAxisTurboMasks.set(slot, eval.customTurboBits)

        val hatX = filterUnboundAxisDirection(table, MotionEvent.AXIS_HAT_X, event.getAxisValue(MotionEvent.AXIS_HAT_X))
        val hatY = filterUnboundAxisDirection(table, MotionEvent.AXIS_HAT_Y, event.getAxisValue(MotionEvent.AXIS_HAT_Y))
        var dpadBits = 0
        if (hatX < -0.45f) dpadBits = dpadBits or NativeCore.KEY_LEFT
        if (hatX > 0.45f) dpadBits = dpadBits or NativeCore.KEY_RIGHT
        if (hatY < -0.45f) dpadBits = dpadBits or NativeCore.KEY_UP
        if (hatY > 0.45f) dpadBits = dpadBits or NativeCore.KEY_DOWN
        playerAxisDpadMasks.set(slot, dpadBits)

        // Left stick -> N64 analog stick
        val stickX = filterUnboundAxisDirection(table, MotionEvent.AXIS_X, event.getAxisValue(MotionEvent.AXIS_X))
        val stickY = filterUnboundAxisDirection(table, MotionEvent.AXIS_Y, event.getAxisValue(MotionEvent.AXIS_Y))
        val deadStick = N64Prefs.coreConfigState.value.analogDeadzonePercent.coerceIn(0, 35) / 100f
        val ax = ((if (abs(stickX) > deadStick) stickX else 0f) * 32767f).toInt().coerceIn(-32767, 32767)
        val ay = ((if (abs(stickY) > deadStick) stickY else 0f) * 32767f).toInt().coerceIn(-32767, 32767)
        playerAnalogX.set(slot, ax)
        playerAnalogY.set(slot, ay)
        val h = controller.activeHandle()
        if (h != 0L) {
            val outX = if (slot == 0 && touchAnalogX != 0 && ax == 0) touchAnalogX else ax
            val outY = if (slot == 0 && touchAnalogY != 0 && ay == 0) touchAnalogY else ay
            NativeCore.nativeSetPlayerAnalog(h, slot, outX, outY)
        }

        // Right stick (AXIS_Z / AXIS_RZ) -> N64 C-buttons (hotkey wins over C-button on same direction)
        playerRightStickCMasks.set(slot, eval.cButtonBits)

        pushCombinedKeys()
        return true
    }

    fun handleHotkey(action: PhysicalAction, pressed: Boolean) {
        val cfg = N64Prefs.coreConfigState.value
        when (action) {
            PhysicalAction.FAST_FORWARD -> {
                if (cfg.fastForwardMode == FastForwardMode.HOLD.prefValue) {
                    controller.applyFastForwardState(pressed)
                } else if (pressed) {
                    val next = !controller.fastForward.get()
                    val mult = controller.applyFastForwardState(next)
                    val label = formatFastForwardLabel(mult, context.getString(R.string.ff_speed_unlimited))
                    controller.showToast(
                        if (next) context.getString(R.string.toast_ff_on_label_fmt, label)
                        else context.getString(R.string.toast_ff_off),
                    )
                }
            }
            PhysicalAction.HOLD_FAST_FORWARD -> controller.applyFastForwardState(pressed)
            PhysicalAction.OPEN_MENU, PhysicalAction.PAUSE_TOGGLE -> if (pressed) controller.togglePauseMenu()
            PhysicalAction.TOGGLE_SOFT_INPUT -> if (pressed) {
                N64Prefs.updateCoreConfig { it.copy(showTouchControls = !it.showTouchControls) }
            }
            PhysicalAction.SCREEN_VIEW_LOCK -> if (pressed) {
                N64Prefs.updateCoreConfig { it.copy(screenViewLocked = !it.screenViewLocked) }
                val locked = N64Prefs.coreConfigState.value.screenViewLocked
                controller.showToast(
                    context.getString(if (locked) R.string.screen_view_locked_toast else R.string.screen_view_unlocked_toast),
                )
            }
            PhysicalAction.TAKE_SCREENSHOT -> if (pressed) controller.saveManager.captureScreenshot()
            PhysicalAction.RESET_ROM -> if (pressed) controller.resetRomLocked()
            PhysicalAction.REWIND -> onSetRewindHeld(pressed)
            PhysicalAction.SLOW_MOTION -> if (pressed) controller.toggleSlowMotion()
            PhysicalAction.FRAME_ADVANCE -> if (pressed) controller.frameAdvanceStep()
            PhysicalAction.QUICK_SAVE -> if (pressed) controller.saveManager.saveStateSlot(N64Prefs.getActiveQuickSlot())
            PhysicalAction.QUICK_LOAD -> if (pressed) controller.saveManager.loadStateSlot(N64Prefs.getActiveQuickSlot())
            PhysicalAction.SAVE_SLOT_PREV -> if (pressed) {
                val next = if (N64Prefs.getActiveQuickSlot() <= 1) 10 else N64Prefs.getActiveQuickSlot() - 1
                N64Prefs.setActiveQuickSlot(next)
                controller.showToast(context.getString(R.string.pause_quick_slot_fmt, next))
            }
            PhysicalAction.SAVE_SLOT_NEXT -> if (pressed) {
                val next = if (N64Prefs.getActiveQuickSlot() >= 10) 1 else N64Prefs.getActiveQuickSlot() + 1
                N64Prefs.setActiveQuickSlot(next)
                controller.showToast(context.getString(R.string.pause_quick_slot_fmt, next))
            }
            PhysicalAction.LOCK_ROTATION -> if (pressed) onToggleOrientationLock()
            PhysicalAction.CYCLE_LAYOUT -> if (pressed) {
                val presets = listOf(
                    OverlayLayoutPreset.CLASSIC_HANDHELD,
                    OverlayLayoutPreset.WIDE_GRIP,
                    OverlayLayoutPreset.COMPACT_MINIMAL,
                    OverlayLayoutPreset.FLOATING_GLASS,
                )
                val sys = controller.activeSystem
                val cur = OverlayLayoutPreset.fromKey(N64Prefs.overlayStateFor(sys).value.layoutPreset)
                val next = presets[(presets.indexOf(cur) + 1) % presets.size]
                N64Prefs.updateOverlayProfile(sys) { it.copy(layoutPreset = next.key) }
                controller.showToast(next.name.replace('_', ' '))
            }
            else -> {}
        }
    }

    fun clearAllOnPause() {
        sensorKeyMask.set(0)
        if (controller.rewindHeld.get()) onSetRewindHeld(false)
        touchAnalogX = 0
        touchAnalogY = 0
        for (slot in 0 until MAX_PLAYERS) {
            activeAxisHotkeys[slot].fill(false)
            playerKeyMasks.set(slot, 0)
            playerTurboMasks.set(slot, 0)
            playerAxisKeyMasks.set(slot, 0)
            playerAxisTurboMasks.set(slot, 0)
            playerAxisDpadMasks.set(slot, 0)
            playerRightStickCMasks.set(slot, 0)
            playerAnalogX.set(slot, 0)
            playerAnalogY.set(slot, 0)
        }
        val h = controller.activeHandle()
        if (h != 0L) {
            for (slot in 0 until MAX_PLAYERS) NativeCore.nativeSetPlayerAnalog(h, slot, 0, 0)
        }
        pushCombinedKeys()
    }

    fun dispose() {
        sensorKeyMask.set(0)
        unregisterDeviceListener()
    }
}
