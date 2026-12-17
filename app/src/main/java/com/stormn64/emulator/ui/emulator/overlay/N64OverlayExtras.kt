package com.stormn64.emulator.ui.emulator.overlay

import com.stormn64.emulator.model.DEFAULT_HOTKEY_ORDER
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.SystemOverlayProfile

internal val ALL_HOTKEY_KEYS: List<String> = listOf(
    "MENU",
    "REWIND",
    "FAST_FORWARD",
    "QUICK_SAVE",
    "QUICK_LOAD",
    "SCREENSHOT",
    "STICK_TOGGLE",
    "SWAP_SIDES",
)

internal object N64OverlayExtras {
    fun normalizeHotkeyOrder(raw: List<String>?): List<String> {
        if (raw.isNullOrEmpty()) return DEFAULT_HOTKEY_ORDER
        val seen = LinkedHashSet<String>()
        for (k in raw) {
            if (k in ALL_HOTKEY_KEYS) seen.add(k)
        }
        for (k in DEFAULT_HOTKEY_ORDER) {
            if (k !in seen) seen.add(k)
        }
        return seen.toList()
    }

    fun effectiveHotkeyPlacement(profile: SystemOverlayProfile): String {
        if (!profile.showQuickStrip) return "minimal"
        val p = profile.effectiveHotkeyPlacement()
        if (p == "floating" && profile.layoutPreset.equals(OverlayLayoutPreset.CUSTOM.key, ignoreCase = true)) {
            return "floating"
        }
        return p
    }
}
