@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.ui.emulator.overlay

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

private fun n64UiResId(resName: String): Int = when (resName) {
    "apply" -> R.string.apply
    "ctrl_hide_touch_gamepad_sub" -> R.string.ctrl_hide_touch_gamepad_sub
    "ctrl_hide_touch_gamepad_title" -> R.string.ctrl_hide_touch_gamepad_title
    "dpad_style_classic" -> R.string.dpad_style_classic
    "dpad_style_disc" -> R.string.dpad_style_disc
    "dpad_style_sculpted" -> R.string.dpad_style_sculpted
    "dpad_style_title" -> R.string.dpad_style_title
    "hotkey_order_title" -> R.string.hotkey_order_title
    "hotkey_placement_bar" -> R.string.hotkey_placement_bar
    "hotkey_placement_floating" -> R.string.hotkey_placement_floating
    "hotkey_placement_minimal" -> R.string.hotkey_placement_minimal
    "hotkey_placement_title" -> R.string.hotkey_placement_title
    "hotkey_scale_title" -> R.string.hotkey_scale_title
    "load" -> R.string.load
    "overlay_hotkey_circle" -> R.string.overlay_hotkey_circle
    "overlay_hotkey_minimal" -> R.string.overlay_hotkey_minimal
    "overlay_hotkey_pill" -> R.string.overlay_hotkey_pill
    "overlay_hotkey_preview_title" -> R.string.overlay_hotkey_preview_title
    "overlay_hotkey_rounded_square" -> R.string.overlay_hotkey_rounded_square
    "overlay_icon_bolt" -> R.string.overlay_icon_bolt
    "overlay_icon_bookmark" -> R.string.overlay_icon_bookmark
    "overlay_icon_camera" -> R.string.overlay_icon_camera
    "overlay_icon_ff" -> R.string.overlay_icon_ff
    "overlay_icon_flash" -> R.string.overlay_icon_flash
    "overlay_icon_gamepad" -> R.string.overlay_icon_gamepad
    "overlay_icon_heart" -> R.string.overlay_icon_heart
    "overlay_icon_history" -> R.string.overlay_icon_history
    "overlay_icon_load" -> R.string.overlay_icon_load
    "overlay_icon_menu" -> R.string.overlay_icon_menu
    "overlay_icon_play" -> R.string.overlay_icon_play
    "overlay_icon_reset" -> R.string.overlay_icon_reset
    "overlay_icon_save" -> R.string.overlay_icon_save
    "overlay_icon_shield" -> R.string.overlay_icon_shield
    "overlay_icon_star" -> R.string.overlay_icon_star
    "overlay_icon_target" -> R.string.overlay_icon_target
    "overlay_icon_text" -> R.string.overlay_icon_text
    "overlay_icon_tune" -> R.string.overlay_icon_tune
    "overlay_left_control_mode" -> R.string.overlay_left_control_mode
    "overlay_left_handed_mode" -> R.string.overlay_left_handed_mode
    "overlay_left_mode_dpad" -> R.string.overlay_left_mode_dpad
    "overlay_left_mode_floating" -> R.string.overlay_left_mode_floating
    "overlay_left_mode_stick" -> R.string.overlay_left_mode_stick
    "overlay_section_accent_color" -> R.string.overlay_section_accent_color
    "overlay_section_button_icons" -> R.string.overlay_section_button_icons
    "overlay_section_hotkeys_style" -> R.string.overlay_section_hotkeys_style
    "overlay_section_stick_style" -> R.string.overlay_section_stick_style
    "overlay_stick_arcade_octo" -> R.string.overlay_stick_arcade_octo
    "overlay_stick_classic" -> R.string.overlay_stick_classic
    "overlay_stick_minimal_dot" -> R.string.overlay_stick_minimal_dot
    "overlay_stick_neon_ring" -> R.string.overlay_stick_neon_ring
    "overlay_stick_tactile_concave" -> R.string.overlay_stick_tactile_concave
    "overlay_tab_appearance" -> R.string.overlay_tab_appearance
    "overlay_tab_controls" -> R.string.overlay_tab_controls
    "overlay_tab_hotkeys" -> R.string.overlay_tab_hotkeys
    "play" -> R.string.play
    "reset" -> R.string.reset
    "rstick_map_c_buttons" -> R.string.rstick_map_c_buttons
    "save" -> R.string.save
    "vid_aspect_orig" -> R.string.vid_aspect_orig
    else -> 0
}

internal fun n64UiString(context: Context, resName: String, fallback: String): String {
    val id = n64UiResId(resName)
    return if (id != 0) runCatching { context.getString(id) }.getOrDefault(fallback) else fallback
}

internal fun n64UiStr(resName: String, fallback: String): String {
    val ctx = runCatching { StormN64Application.localizedContext() }.getOrNull() ?: return fallback
    return n64UiString(ctx, resName, fallback)
}

object OverlayCustomizationKit {

    data class ColorSwatch(val hex: String, val label: String, val color: Color)
    data class StyleOption(val key: String, val resName: String, val fallbackEn: String)
    data class IconChoice(val key: String, val resName: String, val fallbackEn: String, val icon: ImageVector?)

    val ACCENT_SWATCHES = listOf(
        ColorSwatch("", "Auto", Color(0xFF00E5FF)),
        ColorSwatch("#00E5FF", "Cyan", Color(0xFF00E5FF)),
        ColorSwatch("#22C55E", "Emerald", Color(0xFF22C55E)),
        ColorSwatch("#3B82F6", "Cobalt", Color(0xFF3B82F6)),
        ColorSwatch("#A855F7", "Violet", Color(0xFFA855F7)),
        ColorSwatch("#FF2E93", "Neon Pink", Color(0xFFFF2E93)),
        ColorSwatch("#EF4444", "Crimson", Color(0xFFEF4444)),
        ColorSwatch("#F59E0B", "Amber", Color(0xFFF59E0B)),
        ColorSwatch("#FACC15", "Gold", Color(0xFFFACC15)),
        ColorSwatch("#F8FAFC", "Pearl", Color(0xFFF8FAFC)),
    )

    val STICK_STYLES = listOf(
        StyleOption("classic", "overlay_stick_classic", "Classic 3D"),
        StyleOption("neon_ring", "overlay_stick_neon_ring", "Neon Ring"),
        StyleOption("arcade_octo", "overlay_stick_arcade_octo", "Octagonal Gate"),
        StyleOption("tactile_concave", "overlay_stick_tactile_concave", "Concave Grip"),
        StyleOption("minimal_dot", "overlay_stick_minimal_dot", "Minimal Dot"),
    )

    val HOTKEY_STYLES = listOf(
        StyleOption("circle", "overlay_hotkey_circle", "Circle"),
        StyleOption("rounded_square", "overlay_hotkey_rounded_square", "Rounded Square"),
        StyleOption("pill", "overlay_hotkey_pill", "Compact Pill"),
        StyleOption("minimal", "overlay_hotkey_minimal", "Minimal"),
    )

    val ICON_CHOICES = listOf(
        IconChoice("", "overlay_icon_text", "Text", null),
        IconChoice("bolt", "overlay_icon_bolt", "Bolt", Icons.Filled.Bolt),
        IconChoice("star", "overlay_icon_star", "Star", Icons.Filled.Star),
        IconChoice("shield", "overlay_icon_shield", "Shield", Icons.Filled.Security),
        IconChoice("heart", "overlay_icon_heart", "Heart", Icons.Filled.Favorite),
        IconChoice("target", "overlay_icon_target", "Target", Icons.Filled.GpsFixed),
        IconChoice("gamepad", "overlay_icon_gamepad", "Gamepad", Icons.Filled.Gamepad),
        IconChoice("play", "overlay_icon_play", "Play", Icons.Filled.PlayArrow),
        IconChoice("flash", "overlay_icon_flash", "Turbo", Icons.Filled.FlashOn),
        IconChoice("history", "qbtn_rewind", "Rewind", Icons.Filled.History),
        IconChoice("ff", "overlay_icon_ff", "Fast Forward", Icons.Filled.FastForward),
        IconChoice("save", "overlay_icon_save", "Save", Icons.Filled.Save),
        IconChoice("load", "overlay_icon_load", "Load", Icons.Filled.Upload),
        IconChoice("camera", "overlay_icon_camera", "Screenshot", Icons.Filled.CameraAlt),
        IconChoice("menu", "overlay_icon_menu", "Menu", Icons.Filled.Menu),
        IconChoice("reset", "overlay_icon_reset", "Reset", Icons.Filled.Refresh),
        IconChoice("bookmark", "overlay_icon_bookmark", "Slot", Icons.Filled.Bookmark),
        IconChoice("tune", "overlay_icon_tune", "Settings", Icons.Filled.Tune),
    )

    val TARGET_BUTTONS = listOf(
        "A" to "A",
        "B" to "B",
        "Z" to "Z",
        "L" to "L",
        "R" to "R",
        "START" to "START",
        "REWIND" to "qbtn_rewind",
        "FAST_FORWARD" to "qbtn_ff",
        "QUICK_SAVE" to "qbtn_qsave",
        "QUICK_LOAD" to "qbtn_qload",
        "SCREENSHOT" to "qbtn_screenshot",
        "MENU" to "qbtn_menu",
    )

    @Composable
    fun localizedTargetLabel(key: String, rawLabel: String): String = when (key) {
        "REWIND", "FAST_FORWARD", "QUICK_SAVE", "QUICK_LOAD", "SCREENSHOT", "MENU" -> n64UiStr(rawLabel, rawLabel)
        else -> rawLabel
    }

    fun parseColorOrNull(hex: String): Color? {
        if (hex.isBlank()) return null
        return runCatching { Color(android.graphics.Color.parseColor(hex.trim())) }.getOrNull()
    }

    fun resolveIcon(key: String?): ImageVector? {
        if (key.isNullOrBlank()) return null
        return ICON_CHOICES.firstOrNull { it.key == key }?.icon
    }

    fun resolveHotkeyShape(styleKey: String): Shape = when (styleKey.lowercase()) {
        "rounded_square" -> RoundedCornerShape(10.dp)
        "pill" -> RoundedCornerShape(16.dp)
        "minimal" -> CircleShape
        else -> CircleShape
    }

    fun applyAccentTint(base: N64ButtonStyle, customAccentHex: String): N64ButtonStyle {
        val custom = parseColorOrNull(customAccentHex) ?: return base
        return base.copy(
            glow = custom,
            dpadBorder = lerp(base.dpadBorder, custom, 0.55f),
            btnATop = lerp(base.btnATop, custom, 0.38f),
            btnABottom = lerp(base.btnABottom, custom, 0.25f),
        )
    }
}

@Composable
fun OverlayCustomizationSection(
    customAccentHex: String,
    stickStyle: String,
    hotkeyStyle: String,
    buttonIconOverrides: Map<String, String>,
    onAccentChanged: (String) -> Unit,
    onStickStyleChanged: (String) -> Unit,
    onHotkeyStyleChanged: (String) -> Unit,
    onButtonIconChanged: (buttonId: String, iconKey: String) -> Unit,
) {
    val colors = watermelon
    var selectedBtnTarget by remember { mutableStateOf("A") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = n64UiStr("overlay_section_accent_color", "CONTROLS ACCENT COLOR"),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OverlayCustomizationKit.ACCENT_SWATCHES.forEach { sw ->
                val selected = customAccentHex.equals(sw.hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (sw.hex.isBlank()) colors.surface2 else sw.color)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color.White else colors.line,
                            shape = CircleShape,
                        )
                        .clickable { onAccentChanged(sw.hex) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (sw.hex.isBlank()) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Auto",
                            tint = colors.text2,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        Text(
            text = n64UiStr("overlay_section_stick_style", "ANALOG STICK STYLE"),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OverlayCustomizationKit.STICK_STYLES.forEach { opt ->
                val selected = stickStyle.equals(opt.key, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .clickable { onStickStyleChanged(opt.key) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = n64UiStr(opt.resName, opt.fallbackEn),
                        color = if (selected) Color(0xFF05060A) else colors.text,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        Text(
            text = n64UiStr("overlay_section_hotkeys_style", "HOTKEYS STYLE"),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OverlayCustomizationKit.HOTKEY_STYLES.forEach { opt ->
                val selected = hotkeyStyle.equals(opt.key, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .clickable { onHotkeyStyleChanged(opt.key) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = n64UiStr(opt.resName, opt.fallbackEn),
                        color = if (selected) Color(0xFF05060A) else colors.text,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        Text(
            text = n64UiStr("overlay_section_button_icons", "BUTTON & HOTKEY ICONS"),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OverlayCustomizationKit.TARGET_BUTTONS.forEach { (btnKey, btnRaw) ->
                val btnLbl = OverlayCustomizationKit.localizedTargetLabel(btnKey, btnRaw)
                val selected = selectedBtnTarget == btnKey
                val hasCustom = !buttonIconOverrides[btnKey].isNullOrBlank()
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(
                            width = 1.dp,
                            color = if (selected) colors.green else if (hasCustom) colors.green.copy(alpha = 0.5f) else colors.line,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .clickable { selectedBtnTarget = btnKey }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (hasCustom) "$btnLbl *" else btnLbl,
                        color = if (selected) colors.green else colors.text,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        val activeIconKey = buttonIconOverrides[selectedBtnTarget].orEmpty()
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OverlayCustomizationKit.ICON_CHOICES.forEach { choice ->
                val selected = activeIconKey == choice.key
                val desc = n64UiStr(choice.resName, choice.fallbackEn)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(9.dp))
                        .clickable { onButtonIconChanged(selectedBtnTarget, choice.key) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (choice.icon != null) {
                        Icon(
                            imageVector = choice.icon,
                            contentDescription = desc,
                            tint = if (selected) Color(0xFF05060A) else colors.text,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            text = "Aa",
                            color = if (selected) Color(0xFF05060A) else colors.text,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
