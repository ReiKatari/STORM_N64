package com.stormn64.emulator.ui.emulator.overlay

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormShaderGalleryInlineContent
import com.stormn64.emulator.data.GbcaPrefs
import com.stormn64.emulator.data.RetroArchShaderPreset
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.RightStickMapping
import com.stormn64.emulator.ui.common.WatermelonSwitch
import com.stormn64.emulator.ui.emulator.skin.BezelPickerDialog
import com.stormn64.emulator.ui.emulator.skin.BezelRepository
import com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormn64.emulator.ui.settings.InterlockInlineHint
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.Theme
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore

private fun OverlayLayoutPreset.labelRes(): Int = when (this) {
    OverlayLayoutPreset.CLASSIC_HANDHELD -> R.string.preset_classic_handheld
    OverlayLayoutPreset.WIDE_GRIP -> R.string.preset_wide_grip
    OverlayLayoutPreset.COMPACT_MINIMAL -> R.string.preset_compact_minimal
    OverlayLayoutPreset.FLOATING_GLASS -> R.string.preset_floating_glass
    OverlayLayoutPreset.CUSTOM -> R.string.preset_custom
}

@Composable
fun OverlayPickerDialog(
    initialSystem: ConsoleSystem,
    liveFrameBitmap: Bitmap? = null,
    onShaderChanged: ((ConsoleSystem, String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(initialSystem) }
    var showBezelDialog by remember { mutableStateOf(false) }
    val bezelImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = BezelRepository.importCustomBezel(context, uri, activeTab)
                if (savedPath != null) {
                    GbcaPrefs.updateOverlayProfile(activeTab) {
                        it.copy(bezelStyle = SystemBezelStyle.CUSTOM.key, customBezelPath = savedPath)
                    }
                }
            }
        }
    }

    var librashaderReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        librashaderReady = withContext(Dispatchers.IO) {
            runCatching { NativeCore.nativeIsLibrashaderAvailable() }.getOrDefault(false)
        }
    }

    val profile = GbcaPrefs.overlayStateFor(activeTab).value

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.overlay_title),
        subtitle = stringResource(R.string.overlay_subtitle),
        icon = Icons.Filled.Gamepad,
        iconTint = colors.green,
        maxWidth = 760.dp,
        maxHeightFraction = 0.85f,
        showBottomBackButton = true,
    ) {
        Spacer(Modifier.height(10.dp))

        // Scrollable [GB] [GBC] [GBA] [MINI] Tabs
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
        ) {
            ConsoleSystem.entries.forEach { sys ->
                val selected = sys == activeTab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) colors.green else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .clickable { activeTab = sys }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = sys.label,
                        color = if (selected) Color(0xFF05060A) else colors.text,
                        fontFamily = WatermelonMono,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
                    // Open Interactive Screen Size + Position + Buttons Editor
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.green)
                            .clickable {
                                val intent = Intent(context, LayoutEditorActivity::class.java).apply {
                                    putExtra("system", activeTab.name)
                                }
                                context.startActivity(intent)
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.OpenWith, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.overlay_editor_btn_fmt, activeTab.label),
                                color = Color(0xFF05060A),
                                fontFamily = SpaceGrotesk,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }

                    // Per-System Auto-Adapting Bezel Picker
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                            .clickable { showBezelDialog = true }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.ctrl_bezel_fmt, activeTab.label), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            Text(stringResource(SystemBezelStyle.fromKey(profile.bezelStyle).labelRes), color = colors.green, fontSize = 11.sp)
                        }
                        Text(stringResource(R.string.bezel_choose_btn), color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // 1-Tap Screen Display Mode Presets (Fullscreen / Max Fit / 3D Skin / Integer)
                    Text(stringResource(R.string.screen_preset_title), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    val curScr = profile.portraitScreen
                    val screenPresets = listOf(
                        0 to R.string.screen_preset_skin,
                        1 to R.string.screen_preset_max_fit,
                        2 to R.string.screen_preset_fullscreen,
                        3 to R.string.screen_preset_integer,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        screenPresets.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { (presetId, labelRes) ->
                                    val selected = !curScr.useCustom && curScr.screenPreset == presetId
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) colors.green else colors.surface2)
                                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                            .clickable {
                                                GbcaPrefs.updateOverlayProfile(activeTab) { p ->
                                                    p.copy(
                                                        portraitScreen = p.portraitScreen.copy(
                                                            useCustom = false,
                                                            screenPreset = presetId,
                                                            aspectMode = if (presetId == 2) 2 else if (presetId == 3) 1 else 0,
                                                        ),
                                                        landscapeScreen = p.landscapeScreen.copy(
                                                            useCustom = false,
                                                            screenPreset = presetId,
                                                            aspectMode = if (presetId == 2) 2 else if (presetId == 3) 1 else 0,
                                                        ),
                                                    )
                                                }
                                            }
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            stringResource(labelRes),
                                            color = if (selected) Color(0xFF05060A) else colors.text,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.screen_hide_skin_fs), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                        WatermelonSwitch(
                            checked = curScr.hideSkinInFullscreen,
                            onCheckedChange = { c ->
                                GbcaPrefs.updateOverlayProfile(activeTab) { p ->
                                    p.copy(
                                        portraitScreen = p.portraitScreen.copy(hideSkinInFullscreen = c),
                                        landscapeScreen = p.landscapeScreen.copy(hideSkinInFullscreen = c),
                                    )
                                }
                            },
                        )
                    }

                    // RetroArch .slangp & Built-in Shader Gallery with Categories + Search + Live Preview
                    val isMaxPerfGallery = GbcaPrefs.getEffectiveOptimizationProfile() == NativeCore.OPT_PERFORMANCE ||
                        GbcaPrefs.coreConfigState.value.optimizationProfile == NativeCore.OPT_PERFORMANCE
                    var stagedFilter by remember(activeTab, profile.shaderOverlay) { mutableIntStateOf(profile.shaderOverlay) }
                    var stagedSlangp by remember(activeTab, profile.retroArchShaderPath) { mutableStateOf(profile.retroArchShaderPath) }
                    val hasPendingShader = stagedFilter != profile.shaderOverlay || stagedSlangp != profile.retroArchShaderPath

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(R.string.overlay_ra_shader_fmt, activeTab.label),
                            color = colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (librashaderReady) stringResource(R.string.overlay_librashader_active) else stringResource(R.string.overlay_builtin_fallback),
                            color = if (librashaderReady) Color(0xFF22C55E) else colors.text2,
                            fontSize = 10.sp,
                        )
                    }

                    StormShaderGalleryInlineContent(
                        stagedFilter = stagedFilter,
                        stagedSlangpPath = stagedSlangp,
                        isMaxPerformance = isMaxPerfGallery,
                        liveFrameBitmap = liveFrameBitmap,
                        onSelectBuiltinFilter = { mode ->
                            stagedFilter = mode
                            stagedSlangp = ""
                        },
                        onSelectSlangpPreset = { preset ->
                            stagedSlangp = preset.path
                        },
                    )

                    if (hasPendingShader) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surface2)
                                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                    .clickable {
                                        stagedFilter = profile.shaderOverlay
                                        stagedSlangp = profile.retroArchShaderPath
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(stringResource(R.string.cancel), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.green)
                                    .clickable {
                                        GbcaPrefs.updateOverlayProfile(activeTab) {
                                            it.copy(shaderOverlay = stagedFilter, retroArchShaderPath = stagedSlangp)
                                        }
                                        if (stagedSlangp.isBlank()) {
                                            GbcaPrefs.updateCoreConfig { it.copy(videoFilter = stagedFilter) }
                                        }
                                        val playable = ShaderRepository.resolvePlayableSlangpPath(context, stagedSlangp)
                                        runCatching { NativeCore.nativeSetRetroArchShader(playable) }
                                        onShaderChanged?.invoke(activeTab, playable)
                                    }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(stringResource(R.string.apply), color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Layout Presets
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
                                    .clickable {
                                        GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(layoutPreset = preset.key) }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            ) {
                                Text(stringResource(preset.labelRes()), color = if (selected) colors.green else colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Button Styles
                    Text(stringResource(R.string.overlay_button_style_fmt, activeTab.label), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ButtonThemeManager.STYLES.forEach { st ->
                            val selected = profile.buttonStyle.equals(st.key, ignoreCase = true)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.greenDim else colors.surface2)
                                    .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                    .clickable {
                                        GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(buttonStyle = st.key) }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Brush.verticalGradient(listOf(st.btnATop, st.btnABottom)))
                                            .border(1.dp, st.glow, CircleShape),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Brush.verticalGradient(listOf(st.btnBTop, st.btnBBottom)))
                                            .border(1.dp, st.glow, CircleShape),
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(st.localizedLabel(), color = if (selected) colors.green else colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Clear active .slangp quick action (built-in filters & .slangp presets live in the unified gallery above)
                    val slangpActive = profile.retroArchShaderPath.isNotBlank()
                    if (slangpActive) {
                        InterlockInlineHint(
                            message = stringResource(R.string.video_interlock_locked_by_slangp),
                            actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                            isWarning = true,
                            onAction = {
                                GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(retroArchShaderPath = "") }
                                runCatching { NativeCore.nativeSetRetroArchShader("") }
                                onShaderChanged?.invoke(activeTab, "")
                            },
                        )
                    }

                    // Flexible Controls Customization: Accent Color, Stick Style, Hotkey Style & Button Icons
                    OverlayCustomizationSection(
                        customAccentHex = profile.customAccentColorHex,
                        stickStyle = profile.stickStyle,
                        hotkeyStyle = profile.hotkeyStyle,
                        buttonIconOverrides = profile.buttonIconOverrides,
                        onAccentChanged = { hex -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(customAccentColorHex = hex) } },
                        onStickStyleChanged = { sk -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(stickStyle = sk) } },
                        onHotkeyStyleChanged = { hk -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(hotkeyStyle = hk) } },
                        onButtonIconChanged = { btnId, iconKey ->
                            GbcaPrefs.updateOverlayProfile(activeTab) { p ->
                                val next = p.buttonIconOverrides.toMutableMap()
                                if (iconKey.isBlank()) next.remove(btnId) else next[btnId] = iconKey
                                p.copy(buttonIconOverrides = next)
                            }
                        },
                    )


                    // Sliders & Toggles
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.overlay_opacity), color = colors.text, fontSize = 13.sp)
                        Text("${profile.opacityPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
                    }
                    Slider(
                        value = profile.opacityPercent.toFloat(),
                        onValueChange = { v -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(opacityPercent = v.toInt().coerceIn(20, 100)) } },
                        valueRange = 20f..100f,
                        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.overlay_scale), color = colors.text, fontSize = 13.sp)
                        Text("${profile.scalePercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
                    }
                    Slider(
                        value = profile.scalePercent.toFloat(),
                        onValueChange = { v -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(scalePercent = v.toInt().coerceIn(70, 140)) } },
                        valueRange = 70f..140f,
                        colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
                    )

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(stringResource(R.string.overlay_use_analog_stick), color = colors.text, fontSize = 13.sp)
                            Text(stringResource(R.string.overlay_use_analog_stick_sub), color = colors.text2, fontSize = 10.5.sp)
                        }
                        WatermelonSwitch(
                            checked = profile.useAnalogStick,
                            onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(useAnalogStick = c) } },
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(stringResource(R.string.overlay_show_right_stick), color = colors.text, fontSize = 13.sp)
                            Text(stringResource(R.string.overlay_show_right_stick_sub), color = colors.text2, fontSize = 10.5.sp)
                        }
                        WatermelonSwitch(
                            checked = profile.showRightStick,
                            onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(showRightStick = c) } },
                        )
                    }

                    if (profile.showRightStick) {
                        Text(stringResource(R.string.overlay_right_stick_mapping), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        val rMapChoices = listOf(
                            RightStickMapping.AB_LR to R.string.rstick_map_ab_lr,
                            RightStickMapping.DPAD to R.string.rstick_map_dpad,
                            RightStickMapping.TURBO_AB to R.string.rstick_map_turbo,
                            RightStickMapping.HOTKEYS to R.string.rstick_map_hotkeys,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            rMapChoices.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    pair.forEach { (mapMode, lblRes) ->
                                        val selected = RightStickMapping.fromKey(profile.rightStickMapping) == mapMode
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (selected) colors.green else colors.surface2)
                                                .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                                .clickable {
                                                    GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(rightStickMapping = mapMode.key) }
                                                }
                                                .padding(vertical = 8.dp, horizontal = 6.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                stringResource(lblRes),
                                                color = if (selected) Color(0xFF05060A) else colors.text,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val coreCfg = GbcaPrefs.coreConfigState.value
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(stringResource(R.string.ctrl_hide_touch_gamepad_title), color = colors.text, fontSize = 13.sp)
                            Text(stringResource(R.string.ctrl_hide_touch_gamepad_sub), color = colors.text2, fontSize = 10.5.sp)
                        }
                        WatermelonSwitch(
                            checked = coreCfg.hideTouchOnGamepad,
                            onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(hideTouchOnGamepad = c) } },
                        )
                    }
                    if (coreCfg.hideTouchOnGamepad) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(stringResource(R.string.keep_hotkeys_on_gamepad_title), color = colors.text, fontSize = 13.sp)
                                Text(stringResource(R.string.keep_hotkeys_on_gamepad_sub), color = colors.text2, fontSize = 10.5.sp)
                            }
                            WatermelonSwitch(
                                checked = coreCfg.keepHotkeysOnGamepad,
                                onCheckedChange = { c -> GbcaPrefs.updateCoreConfig { it.copy(keepHotkeysOnGamepad = c) } },
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.overlay_separate_ab), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        WatermelonSwitch(
                            checked = profile.separateABButtons,
                            onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(separateABButtons = c) } },
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(stringResource(R.string.overlay_show_turbo), color = colors.text, fontSize = 13.sp)
                            Text(stringResource(R.string.overlay_show_turbo_sub), color = colors.text2, fontSize = 10.5.sp)
                        }
                        WatermelonSwitch(
                            checked = profile.showTurboButtons,
                            onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(showTurboButtons = c) } },
                        )
                    }

                    if (!profile.separateABButtons) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.overlay_ab_spacing), color = colors.text, fontSize = 13.sp)
                            Text("${profile.abSpacingPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp)
                        }
                        Slider(
                            value = profile.abSpacingPercent.toFloat(),
                            onValueChange = { v -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(abSpacingPercent = v.toInt().coerceIn(100, 180)) } },
                            valueRange = 100f..180f,
                            colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green, inactiveTrackColor = colors.surface3),
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.overlay_haptics), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        WatermelonSwitch(
                            checked = profile.hapticsEnabled,
                            onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(hapticsEnabled = c) } },
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.overlay_shoulders), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        WatermelonSwitch(
                            checked = profile.showShoulders,
                            onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(showShoulders = c) } },
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.overlay_quick_strip), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        WatermelonSwitch(
                            checked = profile.showQuickStrip,
                            onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(showQuickStrip = c) } },
                        )
                    }

                    if (profile.showQuickStrip) {
                        Text(stringResource(R.string.quick_buttons_section), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.qbtn_menu), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                WatermelonSwitch(checked = profile.showMenuBtn, onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(showMenuBtn = c) } })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.qbtn_rewind), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                WatermelonSwitch(checked = profile.showRewindBtn, onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(showRewindBtn = c) } })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.qbtn_ff), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                WatermelonSwitch(checked = profile.showFastForwardBtn, onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(showFastForwardBtn = c) } })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.qbtn_qsave), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                WatermelonSwitch(checked = profile.showQuickSaveBtn, onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(showQuickSaveBtn = c) } })
                            }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.qbtn_qload), color = colors.text, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                WatermelonSwitch(checked = profile.showQuickLoadBtn, onCheckedChange = { c -> GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(showQuickLoadBtn = c) } })
                            }
                        }
                    }

                    // Per-System UI Theme selector (GB / GBC / GBA each have their own optional theme!)
                    Text(stringResource(R.string.overlay_system_theme_fmt, activeTab.label), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    val themeChoices = listOf("" to stringResource(R.string.theme_follow_app)) + Theme.entries.map { it.preferenceValue to it.displayName }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        themeChoices.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { (key, label) ->
                                    val selected = profile.uiThemeKey == key
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) colors.green else colors.surface2)
                                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                                            .clickable { GbcaPrefs.updateOverlayProfile(activeTab) { it.copy(uiThemeKey = key) } }
                                            .padding(vertical = 8.dp, horizontal = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) Color(0xFF05060A) else colors.text,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
        }
    }

    if (showBezelDialog) {
        BezelPickerDialog(
            initialSystem = activeTab,
            onDismiss = { showBezelDialog = false },
            onImportCustomPng = { targetSys ->
                activeTab = targetSys
                bezelImportLauncher.launch(arrayOf("image/*"))
            },
        )
    }
}
