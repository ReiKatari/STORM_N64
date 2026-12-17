package com.stormn64.emulator.ui.settings

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.PhysicalAction

data class ConnectedGamepadInfo(
    val deviceId: Int,
    val name: String,
    val controllerNumber: Int,
    val assignedSlot: Int,
    val isExternal: Boolean,
)

internal object N64GamepadPortPrefs {
    private const val PREFS_NAME = "storm_n64_gamepad_ports"
    private const val KEY_SWAP_12 = "swap_players_1_2"
    const val MAX_PLAYERS = 4

    private fun portPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isPlayers12Swapped(context: Context): Boolean {
        N64Prefs.keyMapRevisionState.intValue
        return portPrefs(context).getBoolean(KEY_SWAP_12, false)
    }

    fun setPlayers12Swapped(context: Context, swapped: Boolean) {
        portPrefs(context).edit().putBoolean(KEY_SWAP_12, swapped).apply()
        N64Prefs.keyMapRevisionState.intValue++
    }

    fun swapPlayers1And2(context: Context) {
        val nextSwap = !portPrefs(context).getBoolean(KEY_SWAP_12, false)
        val edit = portPrefs(context).edit().putBoolean(KEY_SWAP_12, nextSwap)
        for (act in PhysicalAction.entries) {
            if (act.coreKeyMask == 0) continue
            val p1Code = N64Prefs.getKeyCodeForAction(act)
            val p2Key = "key_map_p2_${act.name}"
            val p2Code = portPrefs(context).getInt(p2Key, act.defaultKeyCode)
            N64Prefs.setKeyCodeForAction(act, p2Code)
            edit.putInt(p2Key, p1Code)
        }
        edit.apply()
        N64Prefs.keyMapRevisionState.intValue++
    }

    fun assignDeviceSlots(
        devices: List<Triple<Int, String, Int>>,
        swap12: Boolean,
    ): List<ConnectedGamepadInfo> {
        val used = BooleanArray(MAX_PLAYERS)
        val prelim = MutableList(devices.size) { -1 }
        devices.forEachIndexed { idx, (_, _, cn) ->
            if (cn in 1..MAX_PLAYERS && !used[cn - 1]) {
                used[cn - 1] = true
                prelim[idx] = cn - 1
            }
        }
        devices.forEachIndexed { idx, _ ->
            if (prelim[idx] < 0) {
                val free = used.indexOfFirst { !it }
                val slot = if (free >= 0) {
                    used[free] = true
                    free
                } else 0
                prelim[idx] = slot
            }
        }
        return devices.mapIndexed { idx, (id, name, cn) ->
            val rawSlot = prelim[idx]
            val finalSlot = if (swap12 && (rawSlot == 0 || rawSlot == 1)) 1 - rawSlot else rawSlot
            ConnectedGamepadInfo(
                deviceId = id,
                name = name,
                controllerNumber = cn,
                assignedSlot = finalSlot,
                isExternal = true,
            )
        }
    }

    fun registerGamepadChangeListener(context: Context, onChanged: () -> Unit): () -> Unit {
        val im = context.getSystemService(InputManager::class.java) ?: return {}
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = onChanged()
            override fun onInputDeviceRemoved(deviceId: Int) = onChanged()
            override fun onInputDeviceChanged(deviceId: Int) = onChanged()
        }
        im.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        return { runCatching { im.unregisterInputDeviceListener(listener) } }
    }

    fun listConnectedGamepads(context: Context): List<ConnectedGamepadInfo> {
        val im = context.getSystemService(InputManager::class.java) ?: return emptyList()
        val raw = ArrayList<Triple<Int, String, Int>>()
        for (id in im.inputDeviceIds) {
            val dev = im.getInputDevice(id) ?: continue
            if (dev.isVirtual) continue
            val src = dev.sources
            val isGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
            val isJoystick = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (!isGamepad && !isJoystick) continue
            val hasButton = dev.hasKeys(
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X,
                KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT,
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_1,
                KeyEvent.KEYCODE_DPAD_CENTER,
            ).any { it }
            val isAlphaOnlyKeyboard = !isGamepad && dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC && !hasButton
            if ((isGamepad || hasButton) && !isAlphaOnlyKeyboard) {
                val devName = dev.name?.takeIf { it.isNotBlank() } ?: "Controller #${raw.size + 1}"
                raw.add(Triple(dev.id, devName, dev.controllerNumber))
            }
        }
        return assignDeviceSlots(raw, isPlayers12Swapped(context))
    }

    fun getPlayerKeyCodeForAction(context: Context, playerIndex: Int, action: PhysicalAction): Int {
        N64Prefs.keyMapRevisionState.intValue
        val slot = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        if (slot == 0) return N64Prefs.getKeyCodeForAction(action)
        val key = "key_map_p${slot + 1}_${action.name}"
        return portPrefs(context).getInt(key, action.defaultKeyCode)
    }

    fun setPlayerKeyCodeForAction(context: Context, playerIndex: Int, action: PhysicalAction, keyCode: Int) {
        val slot = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        if (slot == 0) {
            N64Prefs.setKeyCodeForAction(action, keyCode)
            return
        }
        val key = "key_map_p${slot + 1}_${action.name}"
        portPrefs(context).edit().putInt(key, keyCode).apply()
        N64Prefs.keyMapRevisionState.intValue++
    }

    fun clearPlayerKeyCodeForAction(context: Context, playerIndex: Int, action: PhysicalAction) {
        val slot = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        if (slot == 0) {
            N64Prefs.clearKeyCodeForAction(action)
            return
        }
        val key = "key_map_p${slot + 1}_${action.name}"
        portPrefs(context).edit().putInt(key, 0).apply()
        N64Prefs.keyMapRevisionState.intValue++
    }

    fun clearAllPlayerKeyMappings(context: Context, playerIndex: Int) {
        val slot = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        if (slot == 0) {
            N64Prefs.clearAllKeyMappings()
            return
        }
        val edit = portPrefs(context).edit()
        PhysicalAction.entries.forEach { edit.putInt("key_map_p${slot + 1}_${it.name}", 0) }
        edit.apply()
        N64Prefs.keyMapRevisionState.intValue++
    }

    fun resetPlayerKeyMappings(context: Context, playerIndex: Int) {
        val slot = playerIndex.coerceIn(0, MAX_PLAYERS - 1)
        if (slot == 0) {
            N64Prefs.resetKeyMappings()
            return
        }
        val edit = portPrefs(context).edit()
        PhysicalAction.entries.forEach { edit.remove("key_map_p${slot + 1}_${it.name}") }
        edit.apply()
        N64Prefs.keyMapRevisionState.intValue++
    }
}
