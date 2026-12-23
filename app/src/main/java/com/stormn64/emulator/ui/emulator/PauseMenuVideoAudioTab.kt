package com.stormn64.emulator.ui.emulator

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.stormn64.emulator.ui.emulator.skin.UnifiedSkinBezelDialog
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.LocalIsTvMode
import com.stormn64.emulator.ui.common.ShaderGalleryCategory
import com.stormn64.emulator.ui.common.StormChoiceOption
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormDsPreferenceCard
import com.stormn64.emulator.ui.common.StormDsSwitch
import com.stormn64.emulator.ui.common.StormFolderPickerDialog
import com.stormn64.emulator.ui.common.StormFolderPickerLogic
import com.stormn64.emulator.ui.common.StormHintTrigger
import com.stormn64.emulator.ui.common.StormPickerMode
import com.stormn64.emulator.ui.common.StormSettingsChoiceDialog
import com.stormn64.emulator.ui.common.StormShaderGalleryDialog
import com.stormn64.emulator.ui.common.WatermelonSwitch
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.emulator.skin.BezelPickerDialog
import com.stormn64.emulator.ui.emulator.skin.BezelRepository
import com.stormn64.emulator.ui.emulator.skin.SystemBezelStyle
import com.stormn64.emulator.ui.settings.InterlockInlineHint
import com.stormn64.emulator.ui.settings.VideoInterlockBanner
import com.stormn64.emulator.ui.settings.applyBalancedProfile
import com.stormn64.emulator.ui.settings.computeVideoInterlockState
import com.stormn64.emulator.ui.settings.readDisplayRefreshHz
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.launch
import ru.stormgames.n64.NativeCore
import kotlin.math.roundToInt

private enum class VideoChoiceKind { NONE, ASPECT_MODE, COLOR_CORRECTION, FSR_QUALITY, DEPTH3D_MODE, DEPTH3D_STRENGTH }

private val FILTER_MODES = listOf(
    NativeCore.FILTER_RGB_SUBPIXEL to R.string.filter_rgb_subpixel,
    NativeCore.FILTER_LCD_GRID to R.string.filter_lcd_grid,
    NativeCore.FILTER_SHARP_BILINEAR to R.string.filter_sharp_bilinear,
    NativeCore.FILTER_CRT_SCANLINES to R.string.filter_crt_scanlines,
    NativeCore.FILTER_XBRZ_LITE to R.string.filter_xbrz_lite,
    NativeCore.FILTER_NEAREST to R.string.filter_nearest,
    NativeCore.FILTER_BILINEAR to R.string.filter_bilinear,
    NativeCore.FILTER_FSR1 to R.string.filter_fsr1,
    NativeCore.FILTER_FSR3 to R.string.filter_fsr3,
)

private val FSR_QUALITIES = listOf(
    NativeCore.FSR_QUALITY_NATIVE to R.string.vid_fsr_q_native,
    NativeCore.FSR_QUALITY_SUPER_QUALITY to R.string.vid_fsr_q_super,
    NativeCore.FSR_QUALITY_QUALITY to R.string.vid_fsr_q_quality,
    NativeCore.FSR_QUALITY_BALANCED to R.string.vid_fsr_q_balanced,
    NativeCore.FSR_QUALITY_PERFORMANCE to R.string.vid_fsr_q_performance,
    NativeCore.FSR_QUALITY_ULTRA_PERFORMANCE to R.string.vid_fsr_q_ultra_perf,
)

private val COLOR_CORRECTIONS = listOf(
    NativeCore.CC_DISABLED to R.string.cc_off,
    NativeCore.CC_CORRECT_CURVES to R.string.cc_curves,
    NativeCore.CC_MODERN_BALANCED to R.string.cc_modern_balanced,
    NativeCore.CC_MODERN_BOOST to R.string.cc_modern_boost,
    NativeCore.CC_REDUCE_CONTRAST to R.string.cc_reduce_contrast,
    NativeCore.CC_LOW_CONTRAST to R.string.cc_low_contrast,
    NativeCore.CC_MODERN_ACCURATE to R.string.cc_modern_accurate,
)

private val DEPTH_3D_MODES = listOf(
    R.string.vid_depth3d_mode_off,
    R.string.vid_depth3d_mode_gyro,
    R.string.vid_depth3d_mode_anaglyph,
    R.string.vid_depth3d_mode_sbs,
)

@Composable
internal fun VideoSettingsDialog(
    rom: RomEntry,
    system: ConsoleSystem,
    isVulkanActive: Boolean,
    liveFrameBitmap: Bitmap? = null,
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = N64Prefs.coreConfigState.value
    val overlayProf = N64Prefs.getOverlayProfile(system)
    val uiPrefs = remember(context) { context.getSharedPreferences("storm_n64_ui_prefs", Context.MODE_PRIVATE) }
    val romKey = remember(rom) { RomRepository.getRomStorageKey(rom) }
    var romFilterOverride by remember(romKey) { mutableIntStateOf(uiPrefs.getInt("rom_override_filter_$romKey", -1)) }
    var romAspectOverride by remember(romKey) { mutableIntStateOf(uiPrefs.getInt("rom_override_aspect_$romKey", -1)) }
    val activeFilter = if (romFilterOverride >= 0) romFilterOverride else overlayProf.shaderOverlay
    val activeAspect = if (romAspectOverride >= 0) romAspectOverride else cfg.aspectMode
    val displayRefreshHz = remember { readDisplayRefreshHz(context) }
    val interlock = computeVideoInterlockState(
        cfg = cfg,
        activeSlangpPath = overlayProf.retroArchShaderPath,
        effectiveFilter = activeFilter,
        isVulkan = isVulkanActive,
        displayRefreshHz = displayRefreshHz,
        fsrQualityMode = cfg.fsrQualityMode,
        fsrSharpness = cfg.fsrSharpness,
    )
    val clearSlangp: () -> Unit = {
        N64Prefs.updateOverlayProfile(system) { it.copy(retroArchShaderPath = "") }
        runCatching { NativeCore.nativeSetRetroArchShader("") }
        onConfigApplied()
    }
    var showShaderGalleryCat by remember { mutableStateOf<ShaderGalleryCategory?>(null) }
    var activeChoice by remember { mutableStateOf(VideoChoiceKind.NONE) }
    var showBezelPicker by remember { mutableStateOf(false) }
    var showTvBezelFilePicker by remember { mutableStateOf<ConsoleSystem?>(null) }
    val bezelScope = rememberCoroutineScope()
    var pendingBezelSys by remember { mutableStateOf(system) }
    val isTv = LocalIsTvMode.current
    val importBezelFromUri: (Uri, ConsoleSystem) -> Unit = { uri, targetSys ->
        bezelScope.launch {
            BezelRepository.importCustomBezel(context, uri, targetSys)?.let { path ->
                N64Prefs.updateOverlayProfile(targetSys) {
                    it.copy(bezelStyle = SystemBezelStyle.CUSTOM.key, customBezelPath = path)
                }
                onConfigApplied()
            }
        }
    }
    val bezelImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importBezelFromUri(uri, pendingBezelSys)
    }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.set_video_title),
        icon = Icons.Filled.Tune,
        maxWidth = 760.dp,
    ) {
        Column(
            modifier = Modifier.weight(1f, fill = false).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            VideoInterlockBanner(
                state = interlock,
                compact = true,
                onClearSlangp = clearSlangp,
                onSwitchToBalanced = { applyBalancedProfile(); onConfigApplied() },
            )

            val aspectLabels = listOf(
                stringResource(R.string.vid_aspect_orig),
                stringResource(R.string.vid_aspect_int),
                stringResource(R.string.vid_aspect_full),
            )
            StormDsPreferenceCard(
                title = stringResource(R.string.vid_aspect),
                summary = aspectLabels.getOrElse(activeAspect) { aspectLabels.first() },
                horizontalPadding = 0.dp,
                hintText = stringResource(R.string.vid_aspect_orig_desc),
                onClick = { activeChoice = VideoChoiceKind.ASPECT_MODE },
            )

            val curBezelStyle = SystemBezelStyle.fromKey(N64Prefs.getOverlayProfile(system).bezelStyle)
            StormDsPreferenceCard(
                title = stringResource(R.string.skin_bezel_unified_title),
                summary = stringResource(R.string.skin_bezel_unified_desc),
                horizontalPadding = 0.dp,
                onClick = { showBezelPicker = true },
            )

            // RDP Internal Resolution Scale (1x..4x, no double CPU upscale)
            Text(stringResource(R.string.vid_scale), color = colors.text, fontFamily = WatermelonMono, fontSize = 11.5.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(1, 2, 3, 4).forEach { sc ->
                    PauseVideoChoiceChip(label = "${sc}x", selected = cfg.resolutionScale == sc, filledWhenSelected = true, modifier = Modifier.weight(1f)) {
                        N64Prefs.updateCoreConfig { it.copy(resolutionScale = sc) }
                        onConfigApplied()
                    }
                }
            }

            PauseVideoSwitchRow(
                title = stringResource(R.string.n64_widescreen_169),
                subtitle = stringResource(R.string.n64_widescreen_169_sub),
                checked = cfg.widescreen169,
                useWatermelonSwitch = true,
                hintText = stringResource(R.string.n64_widescreen_169_sub),
            ) { c ->
                N64Prefs.updateCoreConfig { it.copy(widescreen169 = c) }
                onConfigApplied()
            }

            StormDsPreferenceCard(
                title = stringResource(R.string.vid_color_correction_title),
                summary = stringResource(COLOR_CORRECTIONS.firstOrNull { it.first == cfg.colorCorrectionMode }?.second ?: R.string.cc_off),
                horizontalPadding = 0.dp,
                onClick = { activeChoice = VideoChoiceKind.COLOR_CORRECTION },
            )

            val activeSlangpLabel = remember(overlayProf.retroArchShaderPath) {
                overlayProf.retroArchShaderPath.substringAfterLast('/').substringAfterLast('\\')
            }
            Text(stringResource(R.string.vid_shader_preset), color = colors.text, fontFamily = WatermelonMono, fontSize = 11.5.sp)
            val shaderBannerSrc = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(if (interlock.hasActiveSlangp) colors.greenDim else colors.surface2)
                    .border(1.dp, if (interlock.hasActiveSlangp) colors.green else colors.line, RoundedCornerShape(10.dp))
                    .stormTvFocusRing(shaderBannerSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = shaderBannerSrc, indication = LocalIndication.current) { showShaderGalleryCat = ShaderGalleryCategory.ALL }.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(activeSlangpLabel.ifBlank { stringResource(R.string.off_label) }, color = if (interlock.hasActiveSlangp) colors.green else colors.text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.shader_gallery_title), color = colors.text2, fontSize = 10.5.sp, maxLines = 1)
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = colors.text3, modifier = Modifier.size(18.dp))
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.vid_builtin_filter), color = colors.text, fontFamily = WatermelonMono, fontSize = 11.5.sp)
                val previewBtnSrc = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(colors.greenDim).border(1.dp, colors.green.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .stormTvFocusRing(previewBtnSrc, shape = RoundedCornerShape(8.dp))
                        .clickable(interactionSource = previewBtnSrc, indication = LocalIndication.current) { showShaderGalleryCat = ShaderGalleryCategory.BUILTIN }.padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(stringResource(R.string.shader_preview_mode_after), color = colors.green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (interlock.builtinFiltersLocked) {
                InterlockInlineHint(message = stringResource(R.string.video_interlock_locked_by_slangp), actionLabel = stringResource(R.string.video_interlock_clear_slangp), isWarning = true, onAction = clearSlangp)
            }
            FILTER_MODES.forEach { (id, titleRes) ->
                val lockedByMaxPerf = id == NativeCore.FILTER_FSR3 && interlock.isMaxPerformance
                PauseVideoFilterRow(
                    title = stringResource(titleRes),
                    selected = activeFilter == id,
                    enabled = !interlock.builtinFiltersLocked && !lockedByMaxPerf,
                    showMaxPerfLock = lockedByMaxPerf && !interlock.builtinFiltersLocked,
                ) {
                    if (romFilterOverride >= 0) {
                        romFilterOverride = id
                        uiPrefs.edit().putInt("rom_override_filter_$romKey", id).apply()
                        N64Prefs.overlayStateFor(system).value = N64Prefs.overlayStateFor(system).value.copy(shaderOverlay = id, retroArchShaderPath = "")
                    } else {
                        N64Prefs.updateOverlayProfile(system) { it.copy(shaderOverlay = id, retroArchShaderPath = "") }
                        N64Prefs.updateCoreConfig { it.copy(videoFilter = id) }
                        runCatching { NativeCore.nativeSetRetroArchShader("") }
                    }
                    onConfigApplied()
                }
            }

            val fsrInfoText = when {
                interlock.hasActiveSlangp -> stringResource(R.string.video_interlock_locked_by_slangp)
                !interlock.isFsrFilter -> stringResource(R.string.fsr_interlock_requires_fsr)
                else -> stringResource(FSR_QUALITIES.getOrElse(cfg.fsrQualityMode.coerceIn(0, 5)) { FSR_QUALITIES.first() }.second)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
                    .background(colors.surface2).border(1.dp, colors.line, RoundedCornerShape(9.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                Text(fsrInfoText, color = colors.text2, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }

            StormDsPreferenceCard(
                title = stringResource(R.string.vid_fsr_quality),
                summary = stringResource(FSR_QUALITIES.getOrElse(cfg.fsrQualityMode.coerceIn(0, 5)) { FSR_QUALITIES.first() }.second),
                enabled = !interlock.fsrParamsLocked,
                horizontalPadding = 0.dp,
                onClick = { activeChoice = VideoChoiceKind.FSR_QUALITY },
            )

            var fsrSharpnessSlider by remember(cfg.fsrSharpness) { mutableFloatStateOf(cfg.fsrSharpness.toFloat()) }
            Column(modifier = Modifier.fillMaxWidth().alpha(if (interlock.fsrParamsLocked) 0.48f else 1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.vid_fsr_sharpness), color = colors.text, fontSize = 12.sp)
                    Text("${fsrSharpnessSlider.roundToInt().coerceIn(0, 100)}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp)
                }
                Slider(
                    value = fsrSharpnessSlider, onValueChange = { fsrSharpnessSlider = it },
                    onValueChangeFinished = {
                        val clamped = fsrSharpnessSlider.roundToInt().coerceIn(0, 100)
                        fsrSharpnessSlider = clamped.toFloat()
                        N64Prefs.updateCoreConfig { it.copy(fsrSharpness = clamped) }
                        onConfigApplied()
                    },
                    enabled = !interlock.fsrParamsLocked, valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                )
            }

            val frameGenEnabled = !interlock.frameGenLocked
            PauseVideoSwitchRow(
                title = stringResource(R.string.vid_frame_gen_title),
                subtitle = stringResource(if (interlock.frameGenLocked) R.string.video_interlock_frame_gen_locked_max_perf else R.string.vid_frame_gen_sub),
                subtitleColor = if (interlock.frameGenLocked) Color(0xFFF59E0B) else colors.text2,
                checked = cfg.frameGenerationEnabled && frameGenEnabled,
                enabled = frameGenEnabled,
                hintText = stringResource(R.string.vid_frame_gen_sub),
            ) { c -> N64Prefs.updateCoreConfig { it.copy(frameGenerationEnabled = c) }; onConfigApplied() }
            if (interlock.showVulkanLowHzWarning) {
                InterlockInlineHint(message = stringResource(R.string.video_interlock_frame_gen_vulkan_hz_warn), isWarning = true)
            }

            Text(stringResource(R.string.vid_depth3d_section), color = colors.text2, fontFamily = WatermelonMono, fontSize = 11.sp)
            StormDsPreferenceCard(
                title = stringResource(R.string.vid_depth3d_mode_title),
                summary = stringResource(DEPTH_3D_MODES[cfg.depth3dMode.coerceIn(0, 3)]),
                horizontalPadding = 0.dp,
                onClick = { activeChoice = VideoChoiceKind.DEPTH3D_MODE },
            )
            if (cfg.depth3dMode != 0) {
                StormDsPreferenceCard(title = stringResource(R.string.vid_depth3d_strength_title), summary = "${cfg.depth3dStrength}%", horizontalPadding = 0.dp, onClick = { activeChoice = VideoChoiceKind.DEPTH3D_STRENGTH })
            }
        }
    }

    when (activeChoice) {
        VideoChoiceKind.ASPECT_MODE -> StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_aspect), icon = Icons.Filled.AspectRatio,
            options = listOf(
                StormChoiceOption(stringResource(R.string.vid_aspect_orig)),
                StormChoiceOption(stringResource(R.string.vid_aspect_int)),
                StormChoiceOption(stringResource(R.string.vid_aspect_full)),
            ),
            selectedIndex = activeAspect.coerceIn(0, 2),
            onSelect = { idx ->
                if (romAspectOverride >= 0) {
                    romAspectOverride = idx
                    uiPrefs.edit().putInt("rom_override_aspect_$romKey", idx).apply()
                    N64Prefs.coreConfigState.value = N64Prefs.coreConfigState.value.copy(aspectMode = idx)
                } else {
                    N64Prefs.updateCoreConfig { it.copy(aspectMode = idx) }
                }
                onConfigApplied()
            },
            onDismiss = { activeChoice = VideoChoiceKind.NONE },
        )
        VideoChoiceKind.COLOR_CORRECTION -> StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_color_correction_title), icon = Icons.Filled.GridView,
            options = COLOR_CORRECTIONS.map { StormChoiceOption(stringResource(it.second)) },
            selectedIndex = COLOR_CORRECTIONS.indexOfFirst { it.first == cfg.colorCorrectionMode }.coerceAtLeast(0),
            onSelect = { idx -> N64Prefs.updateCoreConfig { it.copy(colorCorrectionMode = COLOR_CORRECTIONS[idx].first) }; onConfigApplied() },
            onDismiss = { activeChoice = VideoChoiceKind.NONE },
        )
        VideoChoiceKind.FSR_QUALITY -> StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_fsr_quality), icon = Icons.Filled.GridView,
            options = FSR_QUALITIES.map { (_, resId) -> StormChoiceOption(title = stringResource(resId)) },
            selectedIndex = cfg.fsrQualityMode.coerceIn(0, 5),
            onSelect = { idx -> N64Prefs.updateCoreConfig { it.copy(fsrQualityMode = idx) }; onConfigApplied() },
            onDismiss = { activeChoice = VideoChoiceKind.NONE },
        )
        VideoChoiceKind.DEPTH3D_MODE -> StormSettingsChoiceDialog(
            title = stringResource(R.string.vid_depth3d_mode_title), icon = Icons.Filled.GridView,
            options = DEPTH_3D_MODES.map { StormChoiceOption(title = stringResource(it)) },
            selectedIndex = cfg.depth3dMode.coerceIn(0, 3),
            onSelect = { idx -> N64Prefs.updateCoreConfig { it.copy(depth3dMode = idx) }; onConfigApplied() },
            onDismiss = { activeChoice = VideoChoiceKind.NONE },
        )
        VideoChoiceKind.DEPTH3D_STRENGTH -> {
            val strengths = listOf(25, 50, 75, 100)
            StormSettingsChoiceDialog(
                title = stringResource(R.string.vid_depth3d_strength_title), icon = Icons.Filled.GridView,
                options = strengths.map { StormChoiceOption(title = "$it%") },
                selectedIndex = strengths.indexOf(cfg.depth3dStrength).let { if (it >= 0) it else 1 },
                onSelect = { idx -> N64Prefs.updateCoreConfig { it.copy(depth3dStrength = strengths.getOrElse(idx) { 50 }) }; onConfigApplied() },
                onDismiss = { activeChoice = VideoChoiceKind.NONE },
            )
        }
        VideoChoiceKind.NONE -> {}
    }
    showShaderGalleryCat?.let { galleryCat ->
        StormShaderGalleryDialog(initialSystem = system, showSystemTabs = false, initialCategory = galleryCat, liveFrameBitmap = liveFrameBitmap, onApplied = { _, _, _ -> onConfigApplied() }, onDismiss = { showShaderGalleryCat = null })
    }
    if (showBezelPicker) {
        BezelPickerDialog(
            initialSystem = system,
            onDismiss = { showBezelPicker = false },
            onImportCustomPng = { targetSys ->
                pendingBezelSys = targetSys
                if (isTv) {
                    showTvBezelFilePicker = targetSys
                } else {
                    StormFolderPickerLogic.safeLaunchSaf(bezelImportLauncher, arrayOf("image/*")) {
                        showTvBezelFilePicker = targetSys
                    }
                }
            },
        )
    }
    showTvBezelFilePicker?.let { targetSys ->
        StormFolderPickerDialog(
            mode = StormPickerMode.FILE,
            allowedExtensions = setOf("png", "webp", "jpg", "jpeg"),
            onSelectUri = { uri -> importBezelFromUri(uri, targetSys) },
            onDismiss = { showTvBezelFilePicker = null },
        )
    }
}

@Composable
internal fun AudioMixerDialog(
    onConfigApplied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val cfg = N64Prefs.coreConfigState.value

    StormDsDialogScaffold(onDismiss = onDismiss, title = stringResource(R.string.set_audio_title), icon = Icons.Filled.GraphicEq, maxWidth = 480.dp, fillHeight = false) {
        Column(modifier = Modifier.weight(1f, fill = false).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.aud_enable), color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                StormHintTrigger(
                    title = stringResource(R.string.aud_enable),
                    hint = stringResource(R.string.aud_cat_output),
                )
                Spacer(Modifier.width(6.dp))
                StormDsSwitch(checked = !cfg.audioMuted, onCheckedChange = { enabled ->
                    val muted = !enabled
                    N64Prefs.updateCoreConfig { it.copy(audioMuted = muted) }
                    NativeCore.nativeAudioPause(muted)
                })
            }
            PauseAudioSlider(label = stringResource(R.string.aud_master), value = cfg.masterVolume, valueRange = 0f..2.0f, labelColor = colors.text, fontSizeSp = 12.5f) { nextVol ->
                N64Prefs.updateCoreConfig { it.copy(masterVolume = nextVol) }; onConfigApplied()
            }
            listOf("L", "R").forEachIndexed { idx, chLabel ->
                PauseAudioSlider(label = "RSP Audio $chLabel", value = cfg.channelVolumes.getOrElse(idx) { 1f }, labelColor = colors.text2, fontSizeSp = 12f) { nextVol ->
                    val next = N64Prefs.coreConfigState.value.channelVolumes.toMutableList()
                    while (next.size < 2) next.add(1f)
                    next[idx] = nextVol
                    N64Prefs.updateCoreConfig { it.copy(channelVolumes = next) }; onConfigApplied()
                }
            }
        }
    }
}

@Composable
private fun PauseVideoSwitchRow(
    title: String,
    checked: Boolean,
    subtitle: String? = null,
    enabled: Boolean = true,
    subtitleColor: Color? = null,
    useWatermelonSwitch: Boolean = false,
    hintText: String? = null,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = watermelon
    val src = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.48f)
            .clip(RoundedCornerShape(10.dp))
            .stormTvFocusRing(src, shape = RoundedCornerShape(10.dp))
            .clickable(interactionSource = src, indication = LocalIndication.current, enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = if (enabled || subtitle != null) colors.text else colors.text2, fontSize = 13.sp, fontWeight = if (subtitle != null) FontWeight.SemiBold else FontWeight.Normal)
            if (subtitle != null) Text(subtitle, color = subtitleColor ?: colors.text2, fontSize = 10.5.sp)
        }
        if (!hintText.isNullOrBlank()) {
            StormHintTrigger(title = title, hint = hintText)
            Spacer(Modifier.width(6.dp))
        }
        if (useWatermelonSwitch) WatermelonSwitch(checked = checked, onCheckedChange = onCheckedChange)
        else StormDsSwitch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PauseVideoChoiceChip(label: String, selected: Boolean, filledWhenSelected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = watermelon
    val src = remember { MutableInteractionSource() }
    val bg = if (selected) (if (filledWhenSelected) colors.green else colors.greenDim) else colors.surface2
    val fg = if (selected) (if (filledWhenSelected) Color(0xFF05060A) else colors.green) else colors.text
    Box(
        modifier = modifier.clip(RoundedCornerShape(9.dp)).background(bg).border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(9.dp))
            .stormTvFocusRing(src, shape = RoundedCornerShape(9.dp))
            .clickable(interactionSource = src, indication = LocalIndication.current, onClick = onClick).padding(vertical = 8.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = fg, fontFamily = if (filledWhenSelected) WatermelonMono else null, fontWeight = FontWeight.Bold, fontSize = if (filledWhenSelected) 12.sp else 11.5.sp, maxLines = 1) }
}

@Composable
private fun PauseVideoFilterRow(title: String, selected: Boolean, enabled: Boolean, showMaxPerfLock: Boolean, onClick: () -> Unit) {
    val colors = watermelon
    val src = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.48f).clip(RoundedCornerShape(9.dp)).background(if (selected) colors.greenDim else colors.surface2).border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(9.dp))
            .stormTvFocusRing(src, shape = RoundedCornerShape(9.dp))
            .clickable(interactionSource = src, indication = LocalIndication.current, enabled = enabled, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(title, color = if (selected) colors.green else colors.text, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (showMaxPerfLock) {
            Row(
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xFFF59E0B).copy(alpha = 0.2f)).padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(10.dp))
                Text(stringResource(R.string.video_interlock_locked_by_max_perf_tag), color = Color(0xFFF59E0B), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun PauseAudioSlider(label: String, value: Float, valueRange: ClosedFloatingPointRange<Float> = 0f..1.5f, labelColor: Color, fontSizeSp: Float, onValueChangeFinished: (Float) -> Unit) {
    val colors = watermelon
    var sliderVal by remember(value) { mutableFloatStateOf(value) }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = labelColor, fontSize = fontSizeSp.sp)
        Text("${(sliderVal * 100).roundToInt()}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 11.sp)
    }
    Slider(value = sliderVal, onValueChange = { sliderVal = it }, onValueChangeFinished = { onValueChangeFinished(sliderVal) }, valueRange = valueRange, colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green))
}
