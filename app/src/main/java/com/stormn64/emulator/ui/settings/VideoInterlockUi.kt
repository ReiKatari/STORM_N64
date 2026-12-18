package com.stormn64.emulator.ui.settings

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import ru.stormgames.n64.NativeCore

private val InterlockAmber = Color(0xFFF59E0B)

data class VideoInterlockState(
    val hasActiveSlangp: Boolean,
    val activeSlangpName: String = "",
    val isMaxPerformance: Boolean,
    val effectiveFilter: Int,
    val isFsrFilter: Boolean,
    val isVulkan: Boolean,
    val displayRefreshHz: Float,
    val fsrQualityMode: Int = 1,
    val fsrSharpness: Int = 65,
    val consoleSkinEnabled: Boolean = false,
    val bezelActive: Boolean = false,
    val isStretchAspect: Boolean = false,
    val depth3dActive: Boolean = false,
    val raHardcoreActive: Boolean = false,
    val netplayActive: Boolean = false,
    val isSoftwareBackend: Boolean = false,
    val autoSkinBezelOrientation: Boolean = false,
) {
    val skinLockedByBezel: Boolean get() = (!autoSkinBezelOrientation && bezelActive) || isStretchAspect || depth3dActive
    val bezelLockedBySkin: Boolean get() = (!autoSkinBezelOrientation && consoleSkinEnabled) || isStretchAspect
    val stretchLocked: Boolean get() = consoleSkinEnabled || bezelActive || depth3dActive
    val depth3dLocked: Boolean get() = consoleSkinEnabled || isStretchAspect || isMaxPerformance || isSoftwareBackend
    val customDriverLocked: Boolean get() = !isVulkan || isSoftwareBackend
    val raHardcoreLocksGameplay: Boolean get() = raHardcoreActive || netplayActive
    val builtinFiltersLocked: Boolean get() = hasActiveSlangp
    val fsr3Locked: Boolean get() = hasActiveSlangp || isMaxPerformance
    val fsrParamsLocked: Boolean get() = hasActiveSlangp || !isFsrFilter
    val frameGenLocked: Boolean get() = isMaxPerformance
    val showVulkanLowHzWarning: Boolean get() = !isMaxPerformance && isVulkan && displayRefreshHz < 85f
}

fun computeVideoInterlockState(
    cfg: N64CoreConfig,
    activeSlangpPath: String,
    effectiveFilter: Int,
    isVulkan: Boolean,
    displayRefreshHz: Float,
    fsrQualityMode: Int = cfg.fsrQualityMode,
    fsrSharpness: Int = cfg.fsrSharpness,
    consoleSkinEnabled: Boolean = false,
    bezelActive: Boolean = false,
    isStretchAspect: Boolean = false,
    depth3dActive: Boolean = false,
    raHardcoreActive: Boolean = false,
    netplayActive: Boolean = false,
    isSoftwareBackend: Boolean = false,
    autoSkinBezelOrientation: Boolean = cfg.autoSkinBezelOrientation,
): VideoInterlockState {
    val hasSlangp = activeSlangpPath.isNotBlank()
    val slangpName = activeSlangpPath.substringAfterLast('/').substringAfterLast('\\').trim()
    val isMaxPerf = N64Prefs.getEffectiveOptimizationProfile() == NativeCore.OPT_PERFORMANCE ||
        cfg.optimizationProfile == NativeCore.OPT_PERFORMANCE
    val isFsr = effectiveFilter == NativeCore.FILTER_FSR1 || effectiveFilter == NativeCore.FILTER_FSR3
    return VideoInterlockState(
        hasActiveSlangp = hasSlangp,
        activeSlangpName = slangpName,
        isMaxPerformance = isMaxPerf,
        effectiveFilter = effectiveFilter,
        isFsrFilter = isFsr,
        isVulkan = isVulkan,
        displayRefreshHz = displayRefreshHz,
        fsrQualityMode = fsrQualityMode.coerceIn(0, 5),
        fsrSharpness = fsrSharpness.coerceIn(0, 100),
        consoleSkinEnabled = consoleSkinEnabled,
        bezelActive = bezelActive,
        isStretchAspect = isStretchAspect,
        depth3dActive = depth3dActive,
        raHardcoreActive = raHardcoreActive,
        netplayActive = netplayActive,
        isSoftwareBackend = isSoftwareBackend,
        autoSkinBezelOrientation = autoSkinBezelOrientation,
    )
}

@Composable
private fun formatFsrActiveSummary(state: VideoInterlockState): String {
    val modeLabel = stringResource(
        if (state.effectiveFilter == NativeCore.FILTER_FSR3) R.string.filter_fsr3 else R.string.filter_fsr1,
    )
    val qualityRes = when (state.fsrQualityMode.coerceIn(0, 5)) {
        0 -> R.string.vid_fsr_q_native
        1 -> R.string.vid_fsr_q_super
        2 -> R.string.vid_fsr_q_quality
        3 -> R.string.vid_fsr_q_balanced
        4 -> R.string.vid_fsr_q_performance
        else -> R.string.vid_fsr_q_ultra_perf
    }
    val qualityLabel = stringResource(qualityRes)
    val sharpness = state.fsrSharpness.coerceIn(0, 100)
    return "$modeLabel - $qualityLabel, $sharpness%"
}

fun readDisplayRefreshHz(context: Context): Float = runCatching {
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    dm?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f
}.getOrDefault(60f)

/**
 * Applies Performance (MAX_PERFORMANCE) profile rules: disables Frame Generation and
 * falls back AMD FSR 3 to Bilinear across core config and per-system overlay profiles.
 */
fun applyMaxPerformanceProfile() {
    N64Prefs.updateCoreConfig { c ->
        c.copy(
            optimizationProfile = NativeCore.OPT_PERFORMANCE,
            rewindBufferMb = 16,
            rewindInterval = 1,
            runAheadFrames = 0,
            audioInterpMode = NativeCore.INTERP_LINEAR,
            frameGenerationEnabled = false,
            videoFilter = if (c.videoFilter == NativeCore.FILTER_FSR3) NativeCore.FILTER_NEAREST else c.videoFilter,
        )
    }
    ConsoleSystem.entries.forEach { sys ->
        val prof = N64Prefs.getOverlayProfile(sys)
        if (prof.shaderOverlay == NativeCore.FILTER_FSR3) {
            N64Prefs.updateOverlayProfile(sys) { it.copy(shaderOverlay = NativeCore.FILTER_NEAREST) }
        }
    }
}

fun applyBalancedProfile() {
    N64Prefs.updateCoreConfig { c ->
        c.copy(
            optimizationProfile = NativeCore.OPT_BALANCED,
            rewindBufferMb = 16,
            rewindInterval = 1,
            audioInterpMode = NativeCore.INTERP_LINEAR,
        )
    }
}

@Composable
fun VideoInterlockBanner(
    state: VideoInterlockState,
    compact: Boolean = false,
    onClearSlangp: () -> Unit,
    onSwitchToBalanced: () -> Unit,
) {
    val colors = watermelon
    val fsrSummary = formatFsrActiveSummary(state)
    val (accent, icon, message, actionLabel, onAction) = when {
        state.hasActiveSlangp -> {
            val baseMsg = stringResource(R.string.video_interlock_banner_slangp)
            val msgWithFile = if (state.activeSlangpName.isNotBlank()) {
                "$baseMsg (${state.activeSlangpName})"
            } else {
                baseMsg
            }
            BannerSpec(
                accent = InterlockAmber,
                icon = Icons.Filled.Lock,
                message = msgWithFile,
                actionLabel = stringResource(R.string.video_interlock_clear_slangp),
                onAction = onClearSlangp,
            )
        }
        state.isMaxPerformance -> BannerSpec(
            accent = InterlockAmber,
            icon = Icons.Filled.Lock,
            message = stringResource(R.string.video_interlock_banner_max_perf),
            actionLabel = stringResource(R.string.video_interlock_switch_balanced),
            onAction = onSwitchToBalanced,
        )
        state.isFsrFilter && state.isVulkan -> BannerSpec(
            accent = InterlockAmber,
            icon = Icons.Filled.Warning,
            message = stringResource(R.string.video_interlock_banner_fsr_vulkan_fmt, fsrSummary),
            actionLabel = null,
            onAction = null,
        )
        state.isFsrFilter -> BannerSpec(
            accent = colors.green,
            icon = Icons.Filled.CheckCircle,
            message = stringResource(R.string.video_interlock_banner_fsr_gles_fmt, fsrSummary),
            actionLabel = null,
            onAction = null,
        )
        else -> BannerSpec(
            accent = colors.text2,
            icon = Icons.Filled.Info,
            message = stringResource(R.string.video_interlock_banner_builtin),
            actionLabel = null,
            onAction = null,
        )
    }

    val isNeutral = !state.hasActiveSlangp && !state.isMaxPerformance && !state.isFsrFilter
    val bgColor = if (isNeutral) colors.surface2 else accent.copy(alpha = 0.13f)
    val borderColor = if (isNeutral) colors.line else accent.copy(alpha = 0.55f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .padding(horizontal = if (compact) 10.dp else 12.dp, vertical = if (compact) 8.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(if (compact) 14.dp else 16.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = message,
                color = if (isNeutral) colors.text2 else colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = if (compact) 11.sp else 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
        }
        if (actionLabel != null && onAction != null) {
            val actionSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.2f))
                    .border(1.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                    .stormTvFocusRing(actionSrc, shape = RoundedCornerShape(8.dp))
                    .clickable(interactionSource = actionSrc, indication = LocalIndication.current, onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = actionLabel,
                    color = accent,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
fun VideoInterlockCompactLine(
    state: VideoInterlockState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val fsrSummary = formatFsrActiveSummary(state)
    val (accent, icon, text) = when {
        state.hasActiveSlangp -> {
            val baseMsg = stringResource(R.string.video_interlock_banner_slangp)
            val msgWithFile = if (state.activeSlangpName.isNotBlank()) {
                "$baseMsg (${state.activeSlangpName})"
            } else {
                baseMsg
            }
            Triple(
                InterlockAmber,
                Icons.Filled.Lock,
                msgWithFile,
            )
        }
        state.isMaxPerformance -> Triple(
            InterlockAmber,
            Icons.Filled.Lock,
            stringResource(R.string.video_interlock_banner_max_perf),
        )
        state.isFsrFilter && state.isVulkan -> Triple(
            InterlockAmber,
            Icons.Filled.Warning,
            stringResource(R.string.video_interlock_banner_fsr_vulkan_fmt, fsrSummary),
        )
        state.isFsrFilter -> Triple(
            colors.green,
            Icons.Filled.CheckCircle,
            stringResource(R.string.video_interlock_banner_fsr_gles_fmt, fsrSummary),
        )
        else -> Triple(
            colors.text2,
            Icons.Filled.Info,
            stringResource(R.string.video_interlock_banner_builtin),
        )
    }
    val isNeutral = !state.hasActiveSlangp && !state.isMaxPerformance && !state.isFsrFilter

    val lineSrc = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isNeutral) colors.surface2 else accent.copy(alpha = 0.13f))
            .border(1.dp, if (isNeutral) colors.line else accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .stormTvFocusRing(lineSrc, shape = RoundedCornerShape(10.dp))
            .clickable(interactionSource = lineSrc, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = if (isNeutral) colors.text2 else colors.text,
            fontFamily = WatermelonMono,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun InterlockInlineHint(
    message: String,
    actionLabel: String? = null,
    isWarning: Boolean = false,
    onAction: (() -> Unit)? = null,
) {
    val colors = watermelon
    val tint = if (isWarning) InterlockAmber else colors.text2
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isWarning) InterlockAmber.copy(alpha = 0.12f) else colors.surface2)
            .border(1.dp, if (isWarning) InterlockAmber.copy(alpha = 0.5f) else colors.line, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Icon(
            imageVector = if (isWarning) Icons.Filled.Lock else Icons.Filled.Info,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = message,
            color = if (isWarning) colors.text else colors.text2,
            fontSize = 11.sp,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            val inlineSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(InterlockAmber.copy(alpha = 0.2f))
                    .border(1.dp, InterlockAmber.copy(alpha = 0.8f), RoundedCornerShape(7.dp))
                    .stormTvFocusRing(inlineSrc, shape = RoundedCornerShape(7.dp))
                    .clickable(interactionSource = inlineSrc, indication = LocalIndication.current, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = actionLabel,
                    color = InterlockAmber,
                    fontFamily = SpaceGrotesk,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private data class BannerSpec(
    val accent: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val message: String,
    val actionLabel: String?,
    val onAction: (() -> Unit)?,
)
