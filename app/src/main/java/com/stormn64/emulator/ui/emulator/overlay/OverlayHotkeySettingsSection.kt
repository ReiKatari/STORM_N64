@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.ui.emulator.overlay
import androidx.compose.material.IconButton

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.common.WatermelonSwitch
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

/**
 * Hotkeys Customization Studio: live dock preview bar, placement mode, button style chips,
 * scale slider, reorderable rows with inline icon picker and visibility switch.
 */
@Composable
internal fun OverlayHotkeySettingsSection(
    activeTab: ConsoleSystem,
    profile: SystemOverlayProfile,
) {
    val colors = watermelon
    val activePlacement = N64OverlayExtras.effectiveHotkeyPlacement(profile)
    val hotkeyScale = profile.hotkeyScale
    val orderedKeys = remember(profile.hotkeyOrder) { N64OverlayExtras.normalizeHotkeyOrder(profile.hotkeyOrder) }
    val showStickToggle = profile.showStickToggleBtn
    val showSwapSides = profile.showSwapSidesBtn
    val style = remember(profile.buttonStyle, profile.customAccentColorHex) {
        OverlayCustomizationKit.applyAccentTint(ButtonThemeManager.resolve(profile.buttonStyle), profile.customAccentColorHex)
    }
    var iconPickerTargetKey by remember { mutableStateOf<String?>(null) }

    Text(
        text = n64UiStr("overlay_hotkey_preview_title", "Live Hotkey Dock Preview"),
        color = colors.text2,
        fontFamily = WatermelonMono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
    HotkeyDockPreviewBar(
        orderedKeys = orderedKeys,
        profile = profile,
        style = style,
        placement = activePlacement,
        hotkeyScale = hotkeyScale,
        showStickToggle = showStickToggle,
        showSwapSides = showSwapSides,
    )

    Text(
        text = n64UiStr("hotkey_placement_title", "Hotkey strip placement"),
        color = colors.text2,
        fontFamily = WatermelonMono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
    val placementChoices = listOf(
        Triple("pinned_bar", R.string.hotkey_placement_bar, "Top bar"),
        Triple("floating", R.string.hotkey_placement_floating, "Floating drawer"),
        Triple("minimal", R.string.hotkey_placement_minimal, "Minimal corner"),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
        placementChoices.forEach { (modeKey, labelRes, _) ->
            val selected = activePlacement == modeKey
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.green else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable {
                        N64Prefs.updateOverlayProfile(activeTab) {
                            it.copy(
                                hotkeyPlacement = modeKey,
                                hotkeyDisplayMode = if (modeKey == "floating") "floating" else "docked",
                                showQuickStrip = modeKey != "minimal",
                            )
                        }
                    }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(labelRes),
                    color = if (selected) Color(0xFF05060A) else colors.text,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    softWrap = true,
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
            val selected = profile.hotkeyStyle.equals(opt.key, ignoreCase = true)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.green else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable { N64Prefs.updateOverlayProfile(activeTab) { it.copy(hotkeyStyle = opt.key) } }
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

    if (activePlacement != "minimal") {
        val clampedScale = hotkeyScale.coerceIn(0.75f, 1.50f)
        val scalePct = (clampedScale * 100f).roundToInt()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(n64UiStr("hotkey_scale_title", "Hotkey button scale"), color = colors.text, fontSize = 13.sp)
            Text("$scalePct%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
        }
        Slider(
            value = clampedScale,
            onValueChange = { v ->
                val snapped = ((v * 20f).roundToInt() / 20f).coerceIn(0.75f, 1.50f)
                N64Prefs.updateOverlayProfile(activeTab) { it.copy(hotkeyScale = snapped) }
            },
            valueRange = 0.75f..1.50f,
            colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
        )

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.overlay_quick_strip), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
            WatermelonSwitch(checked = profile.showQuickStrip, onCheckedChange = { c -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(showQuickStrip = c) } })
        }

        Text(
            text = n64UiStr("hotkey_order_title", "Hotkey order"),
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            orderedKeys.forEachIndexed { idx, key ->
                val (label, icon, enabled) = resolveHotkeyItemMeta(activeTab, key, profile, showStickToggle, showSwapSides)
                val isIconOpen = iconPickerTargetKey == key
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .border(1.dp, if (enabled) colors.green.copy(alpha = 0.35f) else colors.line, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(
                            imageVector = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[key]) ?: icon,
                            contentDescription = null,
                            tint = if (enabled) colors.green else colors.text2,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = label,
                            color = if (enabled) colors.text else colors.text2,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (isIconOpen) colors.greenDim else colors.surface3)
                                .border(1.dp, if (isIconOpen) colors.green else colors.line, RoundedCornerShape(7.dp))
                                .clickable { iconPickerTargetKey = if (isIconOpen) null else key },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Palette, contentDescription = null, tint = if (isIconOpen) colors.green else colors.text2, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        ReorderArrowButton(Icons.Filled.KeyboardArrowUp, idx > 0) {
                            if (idx > 0) {
                                val next = orderedKeys.toMutableList()
                                val tmp = next[idx - 1]; next[idx - 1] = next[idx]; next[idx] = tmp
                                N64Prefs.updateOverlayProfile(activeTab) { it.copy(hotkeyOrder = next) }
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        ReorderArrowButton(Icons.Filled.KeyboardArrowDown, idx < orderedKeys.lastIndex) {
                            if (idx < orderedKeys.lastIndex) {
                                val next = orderedKeys.toMutableList()
                                val tmp = next[idx + 1]; next[idx + 1] = next[idx]; next[idx] = tmp
                                N64Prefs.updateOverlayProfile(activeTab) { it.copy(hotkeyOrder = next) }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        WatermelonSwitch(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                N64Prefs.updateOverlayProfile(activeTab) { p -> updateHotkeyVisibility(p, key, checked) }
                            },
                        )
                    }
                    if (isIconOpen) {
                        val activeIconKey = profile.buttonIconOverrides[key].orEmpty()
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
                            OverlayCustomizationKit.ICON_CHOICES.forEach { choice ->
                                val sel = activeIconKey == choice.key
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) colors.green else colors.surface3)
                                        .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(8.dp))
                                        .clickable {
                                            N64Prefs.updateOverlayProfile(activeTab) { p ->
                                                val next = p.buttonIconOverrides.toMutableMap()
                                                if (choice.key.isBlank()) next.remove(key) else next[key] = choice.key
                                                p.copy(buttonIconOverrides = next)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (choice.icon != null) {
                                        Icon(choice.icon, contentDescription = null, tint = if (sel) Color(0xFF05060A) else colors.text, modifier = Modifier.size(16.dp))
                                    } else {
                                        Text("Aa", color = if (sel) Color(0xFF05060A) else colors.text, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HotkeyDockPreviewBar(
    orderedKeys: List<String>,
    profile: SystemOverlayProfile,
    style: N64ButtonStyle,
    placement: String,
    hotkeyScale: Float,
    showStickToggle: Boolean,
    showSwapSides: Boolean,
) {
    val visibleItems = if (placement == "minimal") {
        listOf("MENU" to Icons.Filled.Menu)
    } else {
        orderedKeys.mapNotNull { key ->
            val enabled = when (key) {
                "MENU" -> profile.showMenuBtn || !profile.showQuickStrip
                "QUICK_SAVE" -> profile.showQuickStrip && profile.showQuickSaveBtn
                "QUICK_LOAD" -> profile.showQuickStrip && profile.showQuickLoadBtn
                "FAST_FORWARD" -> profile.showQuickStrip && profile.showFastForwardBtn
                "REWIND" -> profile.showQuickStrip && profile.showRewindBtn
                "SCREENSHOT" -> profile.showQuickStrip && profile.showScreenshotBtn
                "STICK_TOGGLE" -> profile.showQuickStrip && showStickToggle
                "SWAP_SIDES" -> profile.showQuickStrip && showSwapSides
                else -> false
            }
            if (!enabled) return@mapNotNull null
            val fallback = when (key) {
                "MENU" -> Icons.Filled.Menu
                "QUICK_SAVE" -> Icons.Filled.Save
                "QUICK_LOAD" -> Icons.Filled.Upload
                "FAST_FORWARD" -> Icons.Filled.FastForward
                "REWIND" -> Icons.Filled.History
                "SCREENSHOT" -> Icons.Filled.CameraAlt
                "STICK_TOGGLE" -> Icons.Filled.SportsEsports
                else -> Icons.Filled.SwapHoriz
            }
            key to (OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides[key]) ?: fallback)
        }
    }
    val btnDp = (32.dp * hotkeyScale).coerceIn(24.dp, 40.dp)
    val iconDp = (btnDp * 0.54f).coerceIn(13.dp, 22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(STORM_HOTKEY_DOCK_BG)
            .border(0.8.dp, STORM_HOTKEY_CRIMSON.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier,
        ) {
            visibleItems.forEach { (key, icon) ->
                val itemAccent = when (key) {
                    "MENU" -> Color.White
                    "QUICK_SAVE" -> Color(0xFF38BDF8)
                    "QUICK_LOAD", "REWIND" -> Color(0xFFA855F7)
                    "SCREENSHOT" -> Color(0xFF00E5FF)
                    else -> STORM_HOTKEY_CRIMSON
                }
                StormDrawerIconButton(
                    icon = icon,
                    accent = itemAccent,
                    borderGlow = if (key == "REWIND") STORM_HOTKEY_REWIND_RING else STORM_HOTKEY_CRIMSON,
                    active = key == "FAST_FORWARD",
                    onClick = {},
                    sizeDp = btnDp,
                    iconSizeDp = iconDp,
                    hotkeyStyle = profile.hotkeyStyle,
                )
            }
        }
    }
}

@Composable
private fun ReorderArrowButton(icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    val colors = watermelon
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(colors.surface3)
            .border(1.dp, colors.line, RoundedCornerShape(7.dp))
            .alpha(if (enabled) 1f else 0.35f)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.text, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun resolveHotkeyItemMeta(
    system: ConsoleSystem,
    key: String,
    profile: SystemOverlayProfile,
    showStickToggle: Boolean,
    showSwapSides: Boolean,
): Triple<String, ImageVector, Boolean> = when (key) {
    "MENU" -> Triple(stringResource(R.string.qbtn_menu), Icons.Filled.Menu, profile.showMenuBtn)
    "QUICK_SAVE" -> Triple(stringResource(R.string.qbtn_qsave), Icons.Filled.Save, profile.showQuickSaveBtn)
    "QUICK_LOAD" -> Triple(stringResource(R.string.qbtn_qload), Icons.Filled.Upload, profile.showQuickLoadBtn)
    "FAST_FORWARD" -> Triple(stringResource(R.string.qbtn_ff), Icons.Filled.FastForward, profile.showFastForwardBtn)
    "REWIND" -> Triple(stringResource(R.string.qbtn_rewind), Icons.Filled.History, profile.showRewindBtn)
    "SCREENSHOT" -> Triple(stringResource(R.string.qbtn_screenshot), Icons.Filled.CameraAlt, profile.showScreenshotBtn)
    "STICK_TOGGLE" -> {
        val label = if (system == ConsoleSystem.ALECK64) {
            n64UiStr("overlay_arcade_stick_toggle", "8-Way Lever / Floating Stick")
        } else {
            "${stringResource(R.string.layout_dpad)} / ${stringResource(R.string.layout_stick)}"
        }
        Triple(label, Icons.Filled.SportsEsports, showStickToggle)
    }
    else -> Triple(n64UiStr("overlay_left_handed_mode", "Left-Handed Mode"), Icons.Filled.SwapHoriz, showSwapSides)
}

private fun updateHotkeyVisibility(profile: SystemOverlayProfile, key: String, enabled: Boolean): SystemOverlayProfile = when (key) {
    "MENU" -> profile.copy(showMenuBtn = enabled)
    "QUICK_SAVE" -> profile.copy(showQuickSaveBtn = enabled)
    "QUICK_LOAD" -> profile.copy(showQuickLoadBtn = enabled)
    "FAST_FORWARD" -> profile.copy(showFastForwardBtn = enabled)
    "REWIND" -> profile.copy(showRewindBtn = enabled)
    "SCREENSHOT" -> profile.copy(showScreenshotBtn = enabled)
    "STICK_TOGGLE" -> profile.copy(showStickToggleBtn = enabled)
    "SWAP_SIDES" -> profile.copy(showSwapSidesBtn = enabled)
    else -> profile
}
