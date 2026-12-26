package com.stormn64.emulator.vulkandriver

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Card
import androidx.compose.material.Icon
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.RadioButton
import androidx.compose.material.RadioButtonDefaults
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GpuTelemetryHeader(
    profile: GpuDeviceProfile,
    installedDrivers: List<InstalledVulkanDriver>,
    activeDriverPath: String,
) {
    val colors = watermelon
    val tel = profile.telemetry
    val isCustomActive = activeDriverPath.isNotBlank() && java.io.File(activeDriverPath).isFile
    val activeCustom = activeDriverPath.takeIf { isCustomActive }?.let { path ->
        VulkanDriverMetaHelper.findInstalledDriverByPath(path, installedDrivers)
    }
    val activeLabel = activeCustom?.formattedDetailedLabel()
        ?: activeDriverPath.takeIf { isCustomActive }?.let { File(it).name }
        ?: stringResource(R.string.vk_mgr_system_title)

    val vkVerText = if (tel.vulkanSupported) {
        val ver = tel.vulkanDeviceApi.ifBlank { tel.vulkanInstanceApi }.ifBlank { "1.0" }
        stringResource(R.string.vk_api_fmt, ver)
    } else {
        stringResource(R.string.vid_vk_not_supported)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = colors.surface,
        border = BorderStroke(1.dp, if (profile.supportsCustomDrivers) colors.line else colors.redGlow),
        elevation = 4.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Memory,
                    contentDescription = null,
                    tint = if (profile.supportsCustomDrivers) colors.green else colors.red,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = profile.gpuDescription.ifBlank { profile.vendorFamily.localizedName() },
                    color = colors.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TelemetryPill(
                    text = vkVerText,
                    bg = colors.surface2,
                    fg = colors.text2,
                )
                TelemetryPill(
                    text = activeLabel,
                    bg = if (isCustomActive) colors.greenDim else colors.surface2,
                    fg = if (isCustomActive) colors.green else colors.text2,
                )
                TelemetryPill(
                    text = stringResource(if (isCustomActive) R.string.vk_mgr_mode_custom else R.string.vk_mgr_mode_system),
                    bg = colors.surface3,
                    fg = colors.text3,
                )
                val recommendedTitle = profile.recommendedDriverTitle
                if (profile.supportsCustomDrivers) {
                    val recText = if (!recommendedTitle.isNullOrBlank()) {
                        stringResource(R.string.vk_mgr_recommended_pill_fmt, recommendedTitle)
                    } else {
                        stringResource(R.string.vk_mgr_recommended_pill_fmt, stringResource(R.string.vk_mgr_system_title))
                    }
                    TelemetryPill(
                        text = recText,
                        bg = WatermelonColors.gold.copy(alpha = 0.18f),
                        fg = WatermelonColors.gold,
                    )
                }
            }
            if (profile.driverInfo.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = profile.driverInfo,
                    color = colors.text3,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun BlockedDeviceContent(
    profile: GpuDeviceProfile,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                backgroundColor = colors.surface,
                border = BorderStroke(1.5.dp, colors.red),
                elevation = 4.dp,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.redGlow,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.red)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.vk_mgr_blocked_title), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = profile.blockReason?.takeIf { it.isNotBlank() } ?: stringResource(R.string.vk_mgr_blocked_desc),
                        color = colors.text2,
                        fontSize = 13.sp,
                    )
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                backgroundColor = colors.surface,
                border = BorderStroke(1.5.dp, colors.green),
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = true,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = colors.green),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.vk_mgr_system_title), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(stringResource(R.string.vk_mgr_system_sub), color = colors.text2, fontSize = 12.sp)
                    }
                    TelemetryPill(stringResource(R.string.vk_mgr_active_badge), colors.greenDim, colors.green)
                }
            }
        }
    }
}

@Composable
internal fun TelemetryPill(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun ActiveDriverDownloadBanner(
    state: DriverDownloadState.Downloading,
    onCancel: () -> Unit,
) {
    val colors = watermelon
    val mbUnit = stringResource(R.string.update_dialog_unit_mb)
    val sizeText = when {
        state.totalBytes > 0L -> String.format(
            LocalLocale.current.platformLocale,
            "%.1f / %.1f %s",
            state.bytesRead / (1024.0 * 1024.0),
            state.totalBytes / (1024.0 * 1024.0),
            mbUnit,
        )
        state.bytesRead > 0L -> stringResource(R.string.update_dialog_size_mb_fmt, state.bytesRead / (1024.0 * 1024.0))
        else -> "..."
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(10.dp),
        color = colors.surface2,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.vk_mgr_downloading_fmt, state.displayName, sizeText),
                    color = colors.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (state.percent in 0..100) {
                    Spacer(Modifier.width(6.dp))
                    Text("${state.percent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.cancel),
                    color = colors.red,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onCancel).padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            if (state.percent in 0..100) {
                LinearProgressIndicator(
                    progress = state.percent / 100f,
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = colors.green,
                    backgroundColor = colors.surface3,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = colors.green,
                    backgroundColor = colors.surface3,
                )
            }
        }
    }
}

@Composable
internal fun Malisx2CompatibilityCard(profile: GpuDeviceProfile) {
    val colors = watermelon
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = colors.surface,
        border = BorderStroke(1.5.dp, colors.green.copy(alpha = 0.75f)),
        elevation = 4.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.vk_mgr_malisx2_title, profile.maliArchFamily.localizedName()),
                    color = colors.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.vk_mgr_malisx2_desc),
                color = colors.text2,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        }
    }
}

@Composable
internal fun NonAdrenoCompatibilityCard(
    profile: GpuDeviceProfile,
    showEmptyReposNotice: Boolean = false,
) {
    val colors = watermelon
    val gpuLabel = profile.gpuDescription.ifBlank { profile.vendorFamily.localizedName() }
    val baseDescription = if (profile.vendorFamily == GpuVendorFamily.ARM_MALI) {
        stringResource(R.string.vk_mgr_non_adreno_mali_desc)
    } else {
        stringResource(R.string.vk_mgr_non_adreno_other_desc_fmt, gpuLabel)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = colors.surface,
        border = BorderStroke(1.dp, WatermelonColors.gold.copy(alpha = 0.65f)),
        elevation = 3.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = WatermelonColors.gold, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.vk_mgr_non_adreno_title_fmt, profile.vendorFamily.localizedName()),
                    color = colors.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(text = baseDescription, color = colors.text2, fontSize = 12.sp, lineHeight = 17.sp)
            if (profile.hasPanfrostKernel) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.vk_mgr_non_adreno_panfrost),
                    color = colors.green,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (showEmptyReposNotice) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.vk_mgr_non_adreno_no_repos),
                    color = colors.text3,
                    fontSize = 12.sp,
                )
            }
        }
    }
}
