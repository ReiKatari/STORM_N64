package com.stormn64.emulator.vulkandriver

import java.io.File

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.OutlinedButton
import androidx.compose.material.RadioButton
import androidx.compose.material.RadioButtonDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.watermelon

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InstalledDriversTabContent(
    profile: GpuDeviceProfile,
    installedDrivers: List<InstalledVulkanDriver>,
    activeDriverPath: String,
    isBusy: Boolean,
    onSelectSystem: () -> Unit,
    onSelectDriver: (InstalledVulkanDriver) -> Unit,
    onDeleteDriver: (InstalledVulkanDriver) -> Unit,
    onInstallStorm: () -> Unit,
    onImportZip: () -> Unit,
    onClearCache: () -> Unit,
) {
    val colors = watermelon
    val isSystemActive = activeDriverPath.isBlank() || !java.io.File(activeDriverPath).isFile
    val isSystemRecommended = !profile.isAdrenoTurnipCapable && !profile.isMalisx2Supported
    val stormInstalled = installedDrivers.any {
        it.sourceRepo == "storm_driver" || it.displayName.contains("STORM", ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (profile.isAdrenoTurnipCapable) {
            item {
                StormQuickInstallCard(isInstalled = stormInstalled, isBusy = isBusy, onClick = onInstallStorm)
            }
        } else if (profile.isMalisx2Supported) {
            item {
                Malisx2CompatibilityCard(profile = profile)
            }
        } else {
            item {
                NonAdrenoCompatibilityCard(profile = profile)
            }
        }

        item {
            val sysCardSrc = remember { MutableInteractionSource() }
            Card(
                modifier = Modifier.fillMaxWidth()
                    .stormTvFocusRing(sysCardSrc, shape = RoundedCornerShape(12.dp))
                    .clickable(interactionSource = sysCardSrc, indication = LocalIndication.current) { onSelectSystem() },
                shape = RoundedCornerShape(12.dp),
                backgroundColor = colors.surface,
                border = BorderStroke(
                    width = if (isSystemActive) 1.5.dp else 1.dp,
                    color = when {
                        isSystemActive -> colors.green
                        isSystemRecommended -> WatermelonColors.gold
                        else -> colors.line
                    },
                ),
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = isSystemActive,
                        onClick = onSelectSystem,
                        colors = RadioButtonDefaults.colors(selectedColor = colors.green, unselectedColor = colors.text3),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.vk_mgr_system_title),
                            color = colors.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                        Text(stringResource(R.string.vk_mgr_system_sub), color = colors.text2, fontSize = 12.sp)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isSystemRecommended) {
                            TelemetryPill(
                                text = stringResource(R.string.vk_mgr_recommended_badge),
                                bg = WatermelonColors.gold.copy(alpha = 0.2f),
                                fg = WatermelonColors.gold,
                            )
                        }
                        if (isSystemActive) {
                            TelemetryPill(stringResource(R.string.vk_mgr_active_badge), colors.greenDim, colors.green)
                        }
                    }
                }
            }
        }

        if (installedDrivers.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    backgroundColor = colors.surface,
                    border = BorderStroke(1.dp, colors.line),
                ) {
                    Text(stringResource(R.string.vk_mgr_no_installed), color = colors.text3, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
                }
            }
        } else {
            items(installedDrivers, key = { it.id }) { drv ->
                val isActive = activeDriverPath.isNotBlank() && (runCatching { File(activeDriverPath).canonicalPath == File(drv.soPath).canonicalPath }.getOrDefault(activeDriverPath == drv.soPath))
                val isCompatible = VulkanDriverRepository.isDriverCompatibleWithCurrentGpu(
                    driverName = "${drv.displayName} ${drv.soFileName}",
                    description = drv.description,
                    version = drv.driverVersion,
                    sourceRepo = drv.sourceRepo ?: drv.assetFileName,
                    profile = profile,
                )
                val sizeLabel = remember(drv.id, drv.driverDir) { VulkanDriverManager.computeInstalledDriverSize(drv) }
                val drvSrc = remember(drv.id) { MutableInteractionSource() }
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .stormTvFocusRing(drvSrc, shape = RoundedCornerShape(12.dp))
                        .clickable(interactionSource = drvSrc, indication = LocalIndication.current) { onSelectDriver(drv) },
                    shape = RoundedCornerShape(12.dp),
                    backgroundColor = colors.surface,
                    border = BorderStroke(
                        if (isActive) 1.5.dp else 1.dp,
                        when {
                            isActive -> colors.green
                            !isCompatible -> WatermelonColors.gold.copy(alpha = 0.65f)
                            else -> colors.line
                        },
                    ),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(
                                selected = isActive,
                                onClick = { onSelectDriver(drv) },
                                colors = RadioButtonDefaults.colors(selectedColor = colors.green, unselectedColor = colors.text3),
                            )
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(drv.displayName, color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                drv.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                    Text(desc, color = colors.text2, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = { onDeleteDriver(drv) }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.vk_mgr_delete), tint = colors.red)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (isActive) {
                                TelemetryPill(stringResource(R.string.vk_mgr_active_badge), colors.greenDim, colors.green)
                            }
                            if (!isCompatible) {
                                TelemetryPill(stringResource(R.string.vk_mgr_incompatible_badge), colors.redGlow, colors.red)
                            }
                            TelemetryPill(drv.soFileName, colors.surface2, colors.text2)
                            sizeLabel?.let { TelemetryPill(it, colors.surface2, colors.text3) }
                            drv.driverVersion?.takeIf { it.isNotBlank() }?.let { ver ->
                                TelemetryPill(stringResource(R.string.vk_mgr_meta_version_fmt, ver), colors.surface3, colors.text2)
                            }
                            drv.author?.takeIf { it.isNotBlank() }?.let { auth ->
                                TelemetryPill(stringResource(R.string.vk_mgr_meta_author_fmt, auth), colors.surface3, colors.text3)
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onImportZip,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.line),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.FileOpen, contentDescription = null, tint = colors.green, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.vk_mgr_import_zip),
                        color = colors.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    enabled = !isBusy,
                    onClick = onClearCache,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.line),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = colors.text2, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.vk_mgr_clear_cache),
                        color = colors.text,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun RecommendedDriversTabContent(
    profile: GpuDeviceProfile,
    recommendedGroups: List<VulkanDriverRepoGroup>,
    installedDrivers: List<InstalledVulkanDriver>,
    activeDriverPath: String,
    isBusy: Boolean,
    isSyncing: Boolean,
    onSelectSystem: () -> Unit,
    onInstallStorm: () -> Unit,
    onSelectDriver: (InstalledVulkanDriver) -> Unit,
    onInstallAsset: (VulkanDriverRepoSpec, VulkanDriverRelease, VulkanDriverAsset) -> Unit,
    onImportZip: () -> Unit,
) {
    val colors = watermelon
    val buttonContentColor = if (colors.isDark) Color.Black else Color.White
    val stormInstalled = installedDrivers.any {
        it.sourceRepo == "storm_driver" || it.displayName.contains("STORM", ignoreCase = true)
    }
    val adviceRes = when (profile.adrenoSubFamily) {
        AdrenoSubFamily.ADRENO_840_PLUS -> R.string.vk_mgr_series_840
        AdrenoSubFamily.ADRENO_8XX_ELITE -> R.string.vk_mgr_series_8xx
        AdrenoSubFamily.ADRENO_710_720 -> R.string.vk_mgr_series_710
        AdrenoSubFamily.ADRENO_7XX_MODERN -> R.string.vk_mgr_series_7xx
        AdrenoSubFamily.ADRENO_6XX -> R.string.vk_mgr_series_6xx
        AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN,
        AdrenoSubFamily.NON_ADRENO,
        -> if (profile.isMalisx2Supported) R.string.vk_mgr_advice_mali else R.string.vk_mgr_advice_system
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                backgroundColor = colors.surface,
                border = BorderStroke(1.dp, colors.green),
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = WatermelonColors.gold)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(adviceRes), color = colors.text, fontSize = 13.sp)
                }
            }
        }

        if (isSyncing) {
            item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp), color = colors.green, backgroundColor = colors.surface3)
            }
        }

        if (profile.isAdrenoTurnipCapable) {
            item {
                StormQuickInstallCard(isInstalled = stormInstalled, isBusy = isBusy, onClick = onInstallStorm)
            }
        } else if (profile.isMalisx2Supported) {
            item {
                Malisx2CompatibilityCard(profile = profile)
            }
        } else {
            item {
                NonAdrenoCompatibilityCard(profile = profile, showEmptyReposNotice = true)
            }
            item {
                val isSystemActive = activeDriverPath.isBlank() || !java.io.File(activeDriverPath).isFile
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    backgroundColor = colors.surface,
                    border = BorderStroke(1.5.dp, if (isSystemActive) colors.green else WatermelonColors.gold),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.vk_mgr_system_title), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(stringResource(R.string.vk_mgr_system_sub), color = colors.text2, fontSize = 12.sp)
                        if (isSystemActive) {
                            TelemetryPill(stringResource(R.string.vk_mgr_active_badge), colors.greenDim, colors.green)
                        } else {
                            Button(
                                onClick = onSelectSystem,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(backgroundColor = colors.green, contentColor = buttonContentColor),
                            ) {
                                Text(stringResource(R.string.vk_mgr_activate), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        items(recommendedGroups, key = { "rec_${it.spec.id}" }) { group ->
            RepoGroupCard(
                group = group,
                isRecommended = true,
                expanded = true,
                searchQuery = "",
                onToggleExpand = {},
                installedDrivers = installedDrivers,
                activeDriverPath = activeDriverPath,
                isBusy = isBusy,
                maxReleasesShown = 3,
                onSelectDriver = onSelectDriver,
                onInstallAsset = { rel, asset -> onInstallAsset(group.spec, rel, asset) },
            )
        }

        item {
            OutlinedButton(
                enabled = !isBusy,
                onClick = onImportZip,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colors.line),
            ) {
                Icon(Icons.Filled.FileOpen, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.vk_mgr_import_zip), color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
internal fun StormQuickInstallCard(
    isInstalled: Boolean,
    isBusy: Boolean,
    onClick: () -> Unit,
) {
    val colors = watermelon
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = colors.surface,
        border = BorderStroke(1.5.dp, WatermelonColors.gold),
        elevation = 5.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Bolt, contentDescription = null, tint = WatermelonColors.gold)
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.vk_mgr_storm_title),
                            color = colors.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                        TelemetryPill(
                            text = stringResource(R.string.vk_mgr_recommended_badge),
                            bg = WatermelonColors.gold.copy(alpha = 0.2f),
                            fg = WatermelonColors.gold,
                        )
                    }
                    Text(stringResource(R.string.vk_mgr_storm_sub), color = colors.text2, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onClick,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(backgroundColor = WatermelonColors.gold, contentColor = Color.Black),
            ) {
                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(if (isInstalled) R.string.vk_mgr_storm_reinstall else R.string.vk_mgr_storm_install),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
