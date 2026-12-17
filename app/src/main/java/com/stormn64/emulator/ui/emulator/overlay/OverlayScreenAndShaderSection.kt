package com.stormn64.emulator.ui.emulator.overlay

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.common.StormShaderGalleryInlineContent
import com.stormn64.emulator.ui.common.WatermelonSwitch
import com.stormn64.emulator.ui.settings.InterlockInlineHint
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import ru.stormgames.n64.NativeCore

/**
 * Overlay picker section for screen display presets and RetroArch/built-in shader selection.
 */
@Composable
internal fun OverlayScreenAndShaderSection(
    activeTab: ConsoleSystem,
    profile: SystemOverlayProfile,
    librashaderReady: Boolean,
    liveFrameBitmap: Bitmap?,
    onShaderChanged: ((ConsoleSystem, String) -> Unit)?,
) {
    val colors = watermelon
    val context = LocalContext.current

    Text(
        stringResource(R.string.screen_preset_title),
        color = colors.text2,
        fontFamily = WatermelonMono,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
    val curScr = profile.portraitScreen
    val screenPresets = listOf(
        0 to R.string.screen_preset_skin,
        1 to R.string.screen_preset_max_fit,
        2 to R.string.screen_preset_fullscreen,
        3 to R.string.screen_preset_integer,
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        screenPresets.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max)) {
                pair.forEach { (presetId, labelRes) ->
                    val selected = !curScr.useCustom && curScr.screenPreset == presetId
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) colors.green else colors.surface2)
                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
                            .clickable {
                                N64Prefs.updateOverlayProfile(activeTab) { p ->
                                    val aspect = if (presetId == 2) 2 else if (presetId == 3) 1 else 0
                                    p.copy(
                                        portraitScreen = p.portraitScreen.copy(
                                            useCustom = false,
                                            screenPreset = presetId,
                                            aspectMode = aspect,
                                        ),
                                        landscapeScreen = p.landscapeScreen.copy(
                                            useCustom = false,
                                            screenPreset = presetId,
                                            aspectMode = aspect,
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
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            softWrap = true,
                        )
                    }
                }
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.screen_hide_skin_fs),
            color = colors.text,
            fontSize = 12.5.sp,
            modifier = Modifier.weight(1f),
        )
        WatermelonSwitch(
            checked = curScr.hideSkinInFullscreen,
            onCheckedChange = { c ->
                N64Prefs.updateOverlayProfile(activeTab) { p ->
                    p.copy(
                        portraitScreen = p.portraitScreen.copy(hideSkinInFullscreen = c),
                        landscapeScreen = p.landscapeScreen.copy(hideSkinInFullscreen = c),
                    )
                }
            },
        )
    }

    val isMaxPerfGallery = N64Prefs.getEffectiveOptimizationProfile() == NativeCore.OPT_PERFORMANCE ||
        N64Prefs.coreConfigState.value.optimizationProfile == NativeCore.OPT_PERFORMANCE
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
            if (librashaderReady) {
                stringResource(R.string.overlay_librashader_active)
            } else {
                stringResource(R.string.overlay_builtin_fallback)
            },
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
                        N64Prefs.updateOverlayProfile(activeTab) {
                            it.copy(shaderOverlay = stagedFilter, retroArchShaderPath = stagedSlangp)
                        }
                        if (stagedSlangp.isBlank()) {
                            N64Prefs.updateCoreConfig { it.copy(videoFilter = stagedFilter) }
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

    if (profile.retroArchShaderPath.isNotBlank()) {
        InterlockInlineHint(
            message = stringResource(R.string.video_interlock_locked_by_slangp),
            actionLabel = stringResource(R.string.video_interlock_clear_slangp),
            isWarning = true,
            onAction = {
                N64Prefs.updateOverlayProfile(activeTab) { it.copy(retroArchShaderPath = "") }
                runCatching { NativeCore.nativeSetRetroArchShader("") }
                onShaderChanged?.invoke(activeTab, "")
            },
        )
    }
}
