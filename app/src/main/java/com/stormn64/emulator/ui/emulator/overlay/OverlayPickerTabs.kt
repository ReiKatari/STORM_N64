package com.stormn64.emulator.ui.emulator.overlay

import android.content.Intent
import android.graphics.Bitmap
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.RightStickMapping
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.common.WatermelonSwitch
import com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormn64.emulator.ui.settings.themeOptionLabel
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.Theme
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon

private fun OverlayLayoutPreset.labelRes(): Int = when (this) {
    OverlayLayoutPreset.CLASSIC_HANDHELD -> R.string.preset_classic_handheld
    OverlayLayoutPreset.WIDE_GRIP -> R.string.preset_wide_grip
    OverlayLayoutPreset.COMPACT_MINIMAL -> R.string.preset_compact_minimal
    OverlayLayoutPreset.FLOATING_GLASS -> R.string.preset_floating_glass
    OverlayLayoutPreset.CUSTOM -> R.string.preset_custom
}

@Composable
internal fun OverlayPickerAppearanceTab(
    activeTab: ConsoleSystem,
    profile: SystemOverlayProfile,
    onOpenBezelDialog: () -> Unit,
) {
    val colors = watermelon

    Text(stringResource(R.string.overlay_button_style_fmt, activeTab.label), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ButtonThemeManager.STYLES.forEach { st ->
            val selected = ButtonThemeManager.resolve(profile.buttonStyle).key.equals(st.key, ignoreCase = true)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.greenDim else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable { N64Prefs.updateOverlayProfile(activeTab) { it.copy(buttonStyle = st.key) } }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(st.btnATop, st.btnABottom))).border(1.dp, st.glow, CircleShape))
                    Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(st.btnBTop, st.btnBBottom))).border(1.dp, st.glow, CircleShape))
                    Box(modifier = Modifier.size(18.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(st.btnCTop, st.btnCBottom))).border(1.dp, st.glow, CircleShape))
                }
                Spacer(Modifier.width(10.dp))
                Text(st.localizedLabel(), color = if (selected) colors.green else colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
            }
        }
    }

    OverlayCustomizationSection(
        customAccentHex = profile.customAccentColorHex,
        stickStyle = profile.stickStyle,
        hotkeyStyle = profile.hotkeyStyle,
        buttonIconOverrides = profile.buttonIconOverrides,
        onAccentChanged = { hex -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(customAccentColorHex = hex) } },
        onStickStyleChanged = { sk -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(stickStyle = sk) } },
        onHotkeyStyleChanged = { hk -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(hotkeyStyle = hk) } },
        onButtonIconChanged = { btnId, iconKey ->
            N64Prefs.updateOverlayProfile(activeTab) { p ->
                val next = p.buttonIconOverrides.toMutableMap()
                if (iconKey.isBlank()) next.remove(btnId) else next[btnId] = iconKey
                p.copy(buttonIconOverrides = next)
            }
        },
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.overlay_opacity), color = colors.text, fontSize = 13.sp)
        Text("${profile.opacityPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
    }
    Slider(
        value = profile.opacityPercent.toFloat(),
        onValueChange = { v -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(opacityPercent = v.toInt().coerceIn(20, 100)) } },
        valueRange = 20f..100f,
        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.overlay_scale), color = colors.text, fontSize = 13.sp)
        Text("${profile.scalePercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
    }
    Slider(
        value = profile.scalePercent.toFloat(),
        onValueChange = { v -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(scalePercent = v.toInt().coerceIn(70, 140)) } },
        valueRange = 70f..140f,
        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenBezelDialog)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.ctrl_bezel_fmt, activeTab.label), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            Text(stringResource(SystemBezelStyle.fromKey(profile.bezelStyle).labelRes), color = colors.green, fontSize = 11.sp)
        }
        Text(stringResource(R.string.bezel_choose_btn), color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }

    Text(stringResource(R.string.overlay_system_theme_fmt, activeTab.label), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    val themeChoices = listOf("" to stringResource(R.string.theme_follow_app)) + Theme.entries.map { it.preferenceValue to themeOptionLabel(it) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        themeChoices.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                pair.forEach { (key, label) ->
                    val selected = profile.uiThemeKey == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.green else colors.surface2)
                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                            .clickable { N64Prefs.updateOverlayProfile(activeTab) { it.copy(uiThemeKey = key) } }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = if (selected) Color(0xFF05060A) else colors.text, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, softWrap = true)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun OverlayPickerControlsTab(
    activeTab: ConsoleSystem,
    profile: SystemOverlayProfile,
    librashaderReady: Boolean,
    liveFrameBitmap: Bitmap?,
    onShaderChanged: ((ConsoleSystem, String) -> Unit)?,
) {
    val colors = watermelon
    val context = LocalContext.current
    val isArcade = activeTab == ConsoleSystem.ALECK64
    val leftMode = profile.effectiveLeftControlMode(activeTab)
    val activeDpadStyle = profile.dpadStyle

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.green)
            .clickable {
                context.startActivity(Intent(context, LayoutEditorActivity::class.java).apply { putExtra("system", activeTab.name) })
            }
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.OpenWith, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.overlay_editor_btn_fmt, activeTab.label), color = Color(0xFF05060A), fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }

    Text(stringResource(R.string.overlay_left_control_mode), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    val leftCards = if (isArcade) {
        listOf(
            Triple(1, Icons.Filled.SportsEsports, R.string.overlay_left_mode_arcade_lever),
            Triple(2, Icons.Filled.TouchApp, R.string.overlay_left_mode_arcade_floating),
        )
    } else {
        listOf(
            Triple(0, Icons.Filled.Gamepad, R.string.overlay_left_mode_dpad),
            Triple(1, Icons.Filled.SportsEsports, R.string.overlay_left_mode_stick),
            Triple(2, Icons.Filled.TouchApp, R.string.overlay_left_mode_floating),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
        leftCards.forEach { (idx, icon, labelRes) ->
            val sel = leftMode == idx
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) colors.greenDim else colors.surface2)
                    .border(1.5.dp, if (sel) colors.green else colors.line, RoundedCornerShape(12.dp))
                    .clickable {
                        N64Prefs.updateOverlayProfile(activeTab) { it.copy(leftControlMode = idx, useAnalogStick = idx != 0 || isArcade, showLeftAnalog = idx != 0 || isArcade) }
                        N64Prefs.updateCoreConfig { it.copy(leftControlMode = idx) }
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(icon, contentDescription = null, tint = if (sel) colors.green else colors.text2, modifier = Modifier.size(20.dp))
                Spacer(Modifier.height(4.dp))
                Text(stringResource(labelRes), color = if (sel) colors.green else colors.text, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, softWrap = true)
            }
        }
    }

    if (!isArcade) {
        Text(stringResource(R.string.dpad_style_title), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        val dpadChoices = listOf(
            "sculpted" to R.string.dpad_style_sculpted,
            "classic" to R.string.dpad_style_classic,
            "disc" to R.string.dpad_style_disc,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
            dpadChoices.forEach { (key, labelRes) ->
                val selected = activeDpadStyle.equals(key, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .clickable { N64Prefs.updateOverlayProfile(activeTab) { it.copy(dpadStyle = key) } }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(labelRes), color = if (selected) Color(0xFF05060A) else colors.text, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, softWrap = true)
                }
            }
        }
    }

    Text(stringResource(R.string.overlay_layout_presets), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OverlayLayoutPreset.entries.forEach { preset ->
            val selected = profile.layoutPreset.equals(preset.key, ignoreCase = true)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.greenDim else colors.surface2)
                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .clickable { N64Prefs.updateOverlayProfile(activeTab) { it.copy(layoutPreset = preset.key) } }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(stringResource(preset.labelRes()), color = if (selected) colors.green else colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_left_handed_mode), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        WatermelonSwitch(checked = profile.swapDpadAndStick, onCheckedChange = { c ->
            N64Prefs.updateOverlayProfile(activeTab) { it.copy(swapDpadAndStick = c) }
            N64Prefs.updateCoreConfig { it.copy(leftHandedMode = c) }
        })
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(stringResource(R.string.overlay_show_right_stick), color = colors.text, fontSize = 13.sp)
            Text(stringResource(R.string.overlay_show_right_stick_sub), color = colors.text2, fontSize = 10.5.sp)
        }
        WatermelonSwitch(checked = profile.showRightStick, onCheckedChange = { c -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(showRightStick = c) } })
    }

    if (profile.showRightStick) {
        Text(stringResource(R.string.overlay_right_stick_mapping), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        val rMapChoices = listOf(
            RightStickMapping.C_BUTTONS to stringResource(R.string.rstick_map_c_buttons),
            RightStickMapping.AB_LR to stringResource(R.string.rstick_map_ab_lr),
            RightStickMapping.DPAD to stringResource(R.string.rstick_map_dpad),
            RightStickMapping.TURBO_AB to stringResource(R.string.rstick_map_turbo),
            RightStickMapping.HOTKEYS to stringResource(R.string.rstick_map_hotkeys),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rMapChoices.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                    pair.forEach { (mapMode, lblText) ->
                        val selected = RightStickMapping.fromKey(profile.rightStickMapping) == mapMode
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.green else colors.surface2)
                                .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                .clickable { N64Prefs.updateOverlayProfile(activeTab) { it.copy(rightStickMapping = mapMode.key) } }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(lblText, color = if (selected) Color(0xFF05060A) else colors.text, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, softWrap = true)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    val coreCfg = N64Prefs.coreConfigState.value
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(stringResource(R.string.ctrl_hide_touch_gamepad_title), color = colors.text, fontSize = 13.sp)
            Text(stringResource(R.string.ctrl_hide_touch_gamepad_sub), color = colors.text2, fontSize = 10.5.sp)
        }
        WatermelonSwitch(checked = coreCfg.hideTouchOnGamepad, onCheckedChange = { c -> N64Prefs.updateCoreConfig { it.copy(hideTouchOnGamepad = c) } })
    }
    if (coreCfg.hideTouchOnGamepad) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(stringResource(R.string.keep_hotkeys_on_gamepad_title), color = colors.text, fontSize = 13.sp)
                Text(stringResource(R.string.keep_hotkeys_on_gamepad_sub), color = colors.text2, fontSize = 10.5.sp)
            }
            WatermelonSwitch(checked = coreCfg.keepHotkeysOnGamepad, onCheckedChange = { c -> N64Prefs.updateCoreConfig { it.copy(keepHotkeysOnGamepad = c) } })
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_separate_ab), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        WatermelonSwitch(checked = profile.separateABButtons, onCheckedChange = { c -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(separateABButtons = c) } })
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(stringResource(R.string.overlay_show_turbo), color = colors.text, fontSize = 13.sp)
            Text(stringResource(R.string.overlay_show_turbo_sub), color = colors.text2, fontSize = 10.5.sp)
        }
        WatermelonSwitch(checked = profile.showTurboButtons, onCheckedChange = { c -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(showTurboButtons = c) } })
    }
    if (!profile.separateABButtons) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.overlay_ab_spacing), color = colors.text, fontSize = 13.sp)
            Text("${profile.abSpacingPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
        }
        Slider(
            value = profile.abSpacingPercent.toFloat(),
            onValueChange = { v -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(abSpacingPercent = v.toInt().coerceIn(100, 180)) } },
            valueRange = 100f..180f,
            colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_haptics), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        WatermelonSwitch(checked = profile.hapticsEnabled, onCheckedChange = { c -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(hapticsEnabled = c) } })
    }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.overlay_shoulders), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        WatermelonSwitch(checked = profile.showShoulders, onCheckedChange = { c -> N64Prefs.updateOverlayProfile(activeTab) { it.copy(showShoulders = c, showPlatformActions = c) } })
    }

    OverlayScreenAndShaderSection(
        activeTab = activeTab,
        profile = profile,
        librashaderReady = librashaderReady,
        liveFrameBitmap = liveFrameBitmap,
        onShaderChanged = onShaderChanged,
    )
}
