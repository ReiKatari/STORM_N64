@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.vulkandriver

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GetApp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.watermelon
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

@Composable
internal fun CatalogDriversTabContent(
    profile: GpuDeviceProfile,
    repoGroups: List<VulkanDriverRepoGroup>,
    recommendedRepoIds: List<String>,
    installedDrivers: List<InstalledVulkanDriver>,
    activeDriverPath: String,
    searchQuery: String,
    selectedCategory: DriverRepoCategory,
    isSyncing: Boolean,
    isBusy: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onCategorySelect: (DriverRepoCategory) -> Unit,
    onSelectDriver: (InstalledVulkanDriver) -> Unit,
    onInstallAsset: (VulkanDriverRepoSpec, VulkanDriverRelease, VulkanDriverAsset) -> Unit,
    onImportZip: () -> Unit,
) {
    val colors = watermelon
    val buttonContentColor = if (colors.isDark) Color.Black else Color.White
    val query = searchQuery.trim()
    val expandedMap = remember { mutableStateMapOf("storm_driver" to true) }

    val availableCategories = remember(repoGroups) {
        val cats = repoGroups.map { it.spec.category }.toSet()
        buildList {
            add(DriverRepoCategory.ALL)
            if (DriverRepoCategory.STORM in cats) add(DriverRepoCategory.STORM)
            if (DriverRepoCategory.TURNIP in cats) add(DriverRepoCategory.TURNIP)
            if (DriverRepoCategory.QUALCOMM_8XX in cats) add(DriverRepoCategory.QUALCOMM_8XX)
            if (DriverRepoCategory.ADRENO_710 in cats) add(DriverRepoCategory.ADRENO_710)
        }
    }
    val effectiveCategory = if (selectedCategory in availableCategories) selectedCategory else DriverRepoCategory.ALL

    val filtered = remember(repoGroups, query, effectiveCategory) {
        repoGroups.filter { group ->
            val catOk = effectiveCategory == DriverRepoCategory.ALL || group.spec.category == effectiveCategory
            if (!catOk) return@filter false
            if (query.isBlank()) return@filter true
            group.spec.displayName.contains(query, ignoreCase = true) ||
                group.spec.repoPath.contains(query, ignoreCase = true) ||
                group.releases.any { rel ->
                    rel.title.contains(query, ignoreCase = true) ||
                        rel.tagName.contains(query, ignoreCase = true) ||
                        rel.assets.any { it.name.contains(query, ignoreCase = true) }
                }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.vk_mgr_search_hint), color = colors.text3, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = colors.text2) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear), tint = colors.text2)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = TextFieldDefaults.outlinedTextFieldColors(
                textColor = colors.text,
                cursorColor = colors.green,
                focusedBorderColor = colors.green,
                unfocusedBorderColor = colors.line,
                backgroundColor = colors.surface,
            ),
        )

        if (availableCategories.size > 1) {
            FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        availableCategories.forEach { cat ->
                    val label = when (cat) {
                        DriverRepoCategory.ALL -> stringResource(R.string.vk_mgr_cat_all, repoGroups.size)
                        DriverRepoCategory.STORM -> stringResource(R.string.vk_mgr_cat_storm)
                        DriverRepoCategory.TURNIP -> stringResource(R.string.vk_mgr_cat_turnip)
                        DriverRepoCategory.QUALCOMM_8XX -> stringResource(R.string.vk_mgr_cat_8xx)
                        DriverRepoCategory.ADRENO_710 -> stringResource(R.string.vk_mgr_cat_710)
                    }
                    val sel = effectiveCategory == cat
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (sel) colors.green else colors.surface,
                        border = BorderStroke(1.dp, if (sel) colors.green else colors.line),
                        modifier = Modifier.clickable { onCategorySelect(cat) },
                    ) {
                        Text(
                            text = label,
                            color = if (sel) buttonContentColor else colors.text,
                            fontSize = 12.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        if (isSyncing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp).height(3.dp),
                color = colors.green,
                backgroundColor = colors.surface3,
            )
            Text(
                text = stringResource(R.string.vk_mgr_loading),
                color = colors.text2,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (filtered.isEmpty() && !isSyncing) {
                if (repoGroups.isEmpty() && !profile.isAdrenoTurnipCapable && !profile.isMalisx2Supported) {
                    item {
                        NonAdrenoCompatibilityCard(profile = profile, showEmptyReposNotice = true)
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
                } else {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), backgroundColor = colors.surface) {
                            Text(stringResource(R.string.vk_mgr_no_matches), color = colors.text2, modifier = Modifier.padding(16.dp))
                        }
                    }
                }
            } else {
                items(filtered, key = { it.spec.id }) { group ->
                    val expanded = if (query.isNotBlank()) true else (expandedMap[group.spec.id] == true)
                    RepoGroupCard(
                        group = group,
                        isRecommended = group.spec.id in recommendedRepoIds,
                        expanded = expanded,
                        searchQuery = query,
                        onToggleExpand = { expandedMap[group.spec.id] = !expanded },
                        installedDrivers = installedDrivers,
                        activeDriverPath = activeDriverPath,
                        isBusy = isBusy,
                        maxReleasesShown = 8,
                        onSelectDriver = onSelectDriver,
                        onInstallAsset = { rel, asset -> onInstallAsset(group.spec, rel, asset) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun RepoGroupCard(
    group: VulkanDriverRepoGroup,
    isRecommended: Boolean,
    expanded: Boolean,
    searchQuery: String,
    onToggleExpand: () -> Unit,
    installedDrivers: List<InstalledVulkanDriver>,
    activeDriverPath: String,
    isBusy: Boolean,
    maxReleasesShown: Int,
    onSelectDriver: (InstalledVulkanDriver) -> Unit,
    onInstallAsset: (VulkanDriverRelease, VulkanDriverAsset) -> Unit,
) {
    val colors = watermelon
    val buttonContentColor = if (colors.isDark) Color.Black else Color.White
    val visibleReleases = remember(group.releases, searchQuery, maxReleasesShown) {
        val q = searchQuery.trim()
        val matched = if (q.isBlank() ||
            group.spec.displayName.contains(q, ignoreCase = true) ||
            group.spec.repoPath.contains(q, ignoreCase = true)
        ) {
            group.releases
        } else {
            group.releases.filter { rel ->
                rel.title.contains(q, ignoreCase = true) ||
                    rel.tagName.contains(q, ignoreCase = true) ||
                    rel.assets.any { it.name.contains(q, ignoreCase = true) }
            }.ifEmpty { group.releases }
        }
        matched.take(maxReleasesShown)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        backgroundColor = colors.surface,
        border = BorderStroke(
            width = if (group.spec.id == "storm_driver") 1.5.dp else 1.dp,
            color = if (group.spec.id == "storm_driver") WatermelonColors.gold else colors.line,
        ),
        elevation = 3.dp,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (group.spec.id == "storm_driver") Icons.Filled.Bolt else Icons.Filled.Storage,
                    contentDescription = null,
                    tint = if (group.spec.id == "storm_driver") WatermelonColors.gold else colors.green,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = group.spec.displayName,
                            color = colors.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isRecommended) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Filled.Star, contentDescription = null, tint = WatermelonColors.gold, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            TelemetryPill(
                                text = stringResource(R.string.vk_mgr_recommended_badge),
                                bg = WatermelonColors.gold.copy(alpha = 0.2f),
                                fg = WatermelonColors.gold,
                            )
                        }
                    }
                    Text(group.spec.repoPath, color = colors.text3, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (group.releases.isNotEmpty()) {
                    TelemetryPill(stringResource(R.string.vk_mgr_releases_fmt, group.releases.size), colors.surface2, colors.text2)
                }
                Spacer(Modifier.width(4.dp))
                Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = colors.text2)
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    if (group.error != null && visibleReleases.isEmpty()) {
                        Text(group.error, color = colors.red, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
                    }
                    visibleReleases.forEach { release ->
                        var showNotes by remember(release.id) { mutableStateOf(false) }
                        Divider(color = colors.line, thickness = 1.dp)
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(release.title, color = colors.text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            if (release.publishedAt.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Text(release.publishedAt, color = colors.text3, fontSize = 11.sp)
                            }
                        }
                        if (release.isFromOfflineFallback || group.fromCache || release.releaseNotes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (release.isFromOfflineFallback) {
                                    TelemetryPill(
                                        text = stringResource(R.string.vk_mgr_offline_mirror),
                                        bg = WatermelonColors.gold.copy(alpha = 0.16f),
                                        fg = WatermelonColors.gold,
                                    )
                                } else if (group.fromCache) {
                                    TelemetryPill(
                                        text = stringResource(R.string.vk_mgr_cached_badge),
                                        bg = colors.surface2,
                                        fg = colors.text3,
                                    )
                                }
                                if (release.releaseNotes.isNotBlank()) {
                                    Text(
                                        text = stringResource(if (showNotes) R.string.vk_mgr_hide_notes else R.string.vk_mgr_show_notes),
                                        color = colors.green,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { showNotes = !showNotes }.padding(vertical = 2.dp),
                                    )
                                }
                            }
                        }
                        if (showNotes && release.releaseNotes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                color = colors.surface2,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            ) {
                                Text(
                                    text = release.releaseNotes.take(700),
                                    color = colors.text2,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        release.assets.forEach { asset ->
                            val matching = installedDrivers.firstOrNull { inst ->
                                (inst.sourceRepo == group.spec.id && inst.assetFileName == asset.name) ||
                                    (release.assets.size == 1 && inst.displayName.equals(release.title, ignoreCase = true))
                            }
                            val isActive = matching != null && matching.soPath == activeDriverPath
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = colors.surface2,
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(asset.name, color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        if (asset.sizeBytes > 0L) {
                                            Text(stringResource(R.string.update_dialog_size_mb_fmt, asset.sizeBytes / (1024.0 * 1024.0)), color = colors.text3, fontSize = 11.sp)
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    when {
                                        isActive -> TelemetryPill(stringResource(R.string.vk_mgr_active_badge), colors.greenDim, colors.green)
                                        matching != null -> OutlinedButton(
                                            onClick = { onSelectDriver(matching) },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, colors.green),
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.vk_mgr_activate), color = colors.green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        else -> Button(
                                            onClick = { onInstallAsset(release, asset) },
                                            enabled = !isBusy,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(backgroundColor = colors.green, contentColor = buttonContentColor),
                                        ) {
                                            Icon(Icons.Filled.GetApp, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(stringResource(R.string.vk_mgr_install), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

internal fun mapDriverErrorMessage(context: Context, t: Throwable): String {
    val ex = t as? VulkanDriverManager.DriverException
    return when (ex?.reason) {
        VulkanDriverManager.DriverException.Reason.InvalidArchive,
        VulkanDriverManager.DriverException.Reason.InvalidZip,
        VulkanDriverManager.DriverException.Reason.NotZip,
        -> context.getString(R.string.vk_mgr_err_invalid_archive)
        VulkanDriverManager.DriverException.Reason.NoDriver,
        VulkanDriverManager.DriverException.Reason.AmbiguousDriver,
        -> context.getString(R.string.vk_mgr_err_no_driver)
        VulkanDriverManager.DriverException.Reason.ApiTooLow ->
            context.getString(R.string.vk_mgr_err_api_low_fmt, ex.detailInt)
        VulkanDriverManager.DriverException.Reason.UnsupportedDevice ->
            context.getString(R.string.vk_mgr_blocked_desc)
        VulkanDriverManager.DriverException.Reason.Cancelled ->
            context.getString(R.string.cancel)
        null ->
            context.getString(R.string.vk_mgr_err_download_fmt, t.localizedMessage ?: t.message ?: context.getString(R.string.err_generic))
    }
}

@Composable
internal fun VulkanDriverConfirmationDialogs(
    pendingDelete: InstalledVulkanDriver?,
    pending8xxWarn: PendingDriverInstall?,
    onDismissDelete: () -> Unit,
    onConfirmDelete: (InstalledVulkanDriver) -> Unit,
    onDismiss8xxWarn: () -> Unit,
    onConfirm8xxWarn: (PendingDriverInstall) -> Unit,
) {
    val colors = watermelon
    pendingDelete?.let { target ->
        StormDsCompactConfirmDialog(
            onDismiss = onDismissDelete,
            onConfirm = { onConfirmDelete(target) },
            title = stringResource(R.string.vk_mgr_delete_title),
            subtitle = target.displayName,
            message = stringResource(R.string.vk_mgr_delete_msg_fmt, target.displayName),
            icon = Icons.Filled.Delete,
            iconTint = colors.red,
            cancelLabel = stringResource(R.string.cancel),
            confirmLabel = stringResource(R.string.vk_mgr_delete),
            confirmColor = colors.red,
        )
    }

    pending8xxWarn?.let { pending ->
        StormDsCompactConfirmDialog(
            onDismiss = onDismiss8xxWarn,
            onConfirm = { onConfirm8xxWarn(pending) },
            title = stringResource(R.string.vk_mgr_warn_8xx_title),
            subtitle = pending.displayName,
            message = stringResource(R.string.vk_mgr_warn_8xx_msg_fmt, pending.displayName),
            icon = Icons.Filled.Warning,
            iconTint = WatermelonColors.gold,
            cancelLabel = stringResource(R.string.cancel),
            confirmLabel = stringResource(R.string.vk_mgr_install_anyway),
            confirmColor = WatermelonColors.gold,
            confirmTextColor = Color.Black,
        )
    }
}
