package com.stormn64.emulator.ui.sgw

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import com.stormn64.emulator.ui.common.stormTvFocusRing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Update
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.sgw.SgwCatalogSnapshot
import com.stormn64.emulator.sgw.SgwDownloadProgress
import com.stormn64.emulator.sgw.SgwEntryStatus
import com.stormn64.emulator.sgw.SgwGameEntry
import com.stormn64.emulator.sgw.SgwUpdateCandidate
import com.stormn64.emulator.ui.common.StormBottomBackBar
import com.stormn64.emulator.ui.common.StormDropdownEntry
import com.stormn64.emulator.ui.common.StormIconDropdown
import com.stormn64.emulator.ui.common.StormPillPalette
import com.stormn64.emulator.ui.common.WatermelonRowSeparator
import com.stormn64.emulator.ui.common.bouncingClickable
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon

internal enum class SgwRegionFilter(val code: String?) {
    ALL(null),
    US("US"),
    EU("EU"),
    JP("JP"),
    WW("WW"),
    BR("BR"),
    KR("KR"),
}

internal enum class SgwSortMode(val labelRes: Int) {
    NAME_ASC(R.string.sgw_sort_name_asc),
    NAME_DESC(R.string.sgw_sort_name_desc),
    UPDATES_FIRST(R.string.sgw_sort_updates_first),
    INSTALLED_FIRST(R.string.sgw_sort_installed_first),
    TRANSLATIONS_FIRST(R.string.sgw_sort_translations_first),
    SIZE_DESC(R.string.sgw_sort_size_desc),
    SIZE_ASC(R.string.sgw_sort_size_asc),
}

internal data class SgwDisplayItem(
    val key: String,
    val entry: SgwGameEntry,
    val installStatus: SgwEntryStatus,
    val updateCandidate: SgwUpdateCandidate?,
)


@DrawableRes
internal fun sgwStoreTabIconRes(tab: SgwStoreTab): Int? = when (tab) {
    SgwStoreTab.ALL -> R.drawable.ic_plat_all
    SgwStoreTab.N64 -> R.drawable.ic_plat_n64
    SgwStoreTab.N64DD -> R.drawable.ic_plat_n64dd
    SgwStoreTab.IQUE -> R.drawable.ic_plat_ique
    SgwStoreTab.ALECK64 -> R.drawable.ic_plat_aleck64
    SgwStoreTab.TRANSLATIONS -> R.drawable.ic_cat_translations
    SgwStoreTab.UPDATES -> null
}

@Composable
internal fun SgwFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    @DrawableRes iconRes: Int? = null,
) {
    val colors = watermelon
    val chipSrc = remember(label) { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) colors.greenDim else colors.surface)
            .border(
                1.dp,
                if (selected) colors.green else colors.line,
                RoundedCornerShape(16.dp),
            )
            .stormTvFocusRing(chipSrc, shape = RoundedCornerShape(16.dp))
            .clickable(interactionSource = chipSrc, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)),
                )
            }
            Text(
                text = label,
                color = if (selected) colors.green else colors.text2,
                fontFamily = Manrope,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp,
                maxLines = 1,
            )
        }
    }
}


@Composable
internal fun SgwTopHeaderBar(
    snapshot: SgwCatalogSnapshot,
    totalCatalogCount: Int,
    downloadProgress: SgwDownloadProgress?,
    isLoading: Boolean,
    refreshRotation: Float,
    onRefresh: () -> Unit,
    transparentBg: Boolean = false,
) {
    val colors = watermelon
    Column(
    modifier = Modifier
        .fillMaxWidth()
        .background(if (transparentBg) Color.Transparent else colors.surface)
        .stormTopSystemBarPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudDownload,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sgw_store_title),
                    color = colors.text,
                    fontFamily = Manrope,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitleText = when {
                    downloadProgress != null -> {
                        val pct = if (downloadProgress.totalBytes > 0L) {
                            ((downloadProgress.downloadedBytes * 100L) / downloadProgress.totalBytes)
                                .toInt().coerceIn(0, 100)
                        } else null
                        if (pct != null) {
                            "${downloadProgress.statusText}: $pct% (${downloadProgress.title})"
                        } else {
                            "${downloadProgress.statusText}: ${downloadProgress.title}"
                        }
                    }
                    totalCatalogCount > 0 -> stringResource(
                        R.string.sgw_catalog_count_summary,
                        totalCatalogCount,
                        snapshot.n64Games.size,
                        snapshot.n64ddGames.size,
                        snapshot.iqueGames.size,
                        snapshot.aleck64Games.size,
                    )
                    else -> stringResource(R.string.sgw_store_subtitle)
                }
                Text(
                    text = subtitleText,
                    color = if (downloadProgress != null) colors.green else colors.text2,
                    fontFamily = Manrope,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            val refreshSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .stormTvFocusRing(refreshSrc, shape = RoundedCornerShape(10.dp))
                    .bouncingClickable(interactionSource = refreshSrc, enabled = !isLoading, onClick = onRefresh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.retry),
                    tint = if (isLoading) colors.green else colors.text,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = if (isLoading) refreshRotation else 0f },
                )
            }
        }
        WatermelonRowSeparator()
    }

}

@Composable
internal fun SgwSearchAndFilterSection(
    snapshot: SgwCatalogSnapshot,
    allCatalogCount: Int,
    selectedTab: SgwStoreTab,
    searchQuery: String,
    sourceSelection: SgwSourceSelection,
    otherTranslationTeams: List<String>,
    regionFilter: SgwRegionFilter,
    pills: StormPillPalette,
    onSearchChange: (String) -> Unit,
    onSelectTab: (SgwStoreTab) -> Unit,
    onSelectSource: (SgwSourceSelection) -> Unit,
    onSelectRegion: (SgwRegionFilter) -> Unit,
) {
    val colors = watermelon
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = colors.green,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (searchQuery.isEmpty()) {
                Text(
                    text = stringResource(R.string.sgw_search_hint),
                    color = colors.text3,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                textStyle = TextStyle(color = colors.text, fontSize = 13.sp),
                cursorBrush = SolidColor(colors.green),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (searchQuery.isNotEmpty()) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = null,
                tint = colors.text3,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onSearchChange("") },
            )
        }
    }

    // Platform & Section Dropdown with bespoke ic_plat_*.png icons & Live Counts ("All" always first & default)
    val tabOptions = listOf(
        StormDropdownEntry(SgwStoreTab.ALL, stringResource(R.string.sgw_filter_all), iconRes = R.drawable.ic_plat_all, countBadge = allCatalogCount.toString()),
        StormDropdownEntry(SgwStoreTab.N64, stringResource(R.string.sgw_tab_n64), iconRes = R.drawable.ic_plat_n64, countBadge = snapshot.n64Games.size.toString()),
        StormDropdownEntry(SgwStoreTab.N64DD, stringResource(R.string.sgw_tab_n64dd), iconRes = R.drawable.ic_plat_n64dd, countBadge = snapshot.n64ddGames.size.toString()),
        StormDropdownEntry(SgwStoreTab.IQUE, stringResource(R.string.sgw_tab_ique), iconRes = R.drawable.ic_plat_ique, countBadge = snapshot.iqueGames.size.toString()),
        StormDropdownEntry(SgwStoreTab.ALECK64, stringResource(R.string.sgw_tab_aleck64), iconRes = R.drawable.ic_plat_aleck64, countBadge = snapshot.aleck64Games.size.toString()),
        StormDropdownEntry(SgwStoreTab.TRANSLATIONS, stringResource(R.string.sgw_tab_translations), iconRes = R.drawable.ic_cat_translations, countBadge = snapshot.translations.size.toString()),
        StormDropdownEntry(SgwStoreTab.UPDATES, stringResource(R.string.sgw_tab_updates, snapshot.updates.size), vectorIcon = Icons.Filled.Update, countBadge = snapshot.updates.size.toString()),
    )
    StormIconDropdown(
        selectedKey = selectedTab,
        options = tabOptions,
        onSelect = onSelectTab,
        highlighted = selectedTab != SgwStoreTab.ALL,
        accentColor = if (selectedTab == SgwStoreTab.N64) pills.purpleText else colors.green,
        pillHeight = 38.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
    )

    // Unified Source/Team & Region Filter Dropdowns with bespoke Rule 25 icons (zero horizontal scrolling strips)
    val baseSources = listOf(
        StormDropdownEntry<SgwSourceSelection>(
            key = SgwSourceSelection.All,
            label = stringResource(R.string.sgw_filter_all),
            iconRes = sgwSourceIconRes(SgwSourceSelection.All),
        ),
        StormDropdownEntry<SgwSourceSelection>(
            key = SgwSourceSelection.StormTeam,
            label = "STORM TEAM",
            iconRes = sgwSourceIconRes(SgwSourceSelection.StormTeam),
        ),
        StormDropdownEntry<SgwSourceSelection>(
            key = SgwSourceSelection.Translations,
            label = stringResource(R.string.sgw_filter_translations),
            iconRes = sgwSourceIconRes(SgwSourceSelection.Translations),
        ),
        StormDropdownEntry<SgwSourceSelection>(
            key = SgwSourceSelection.Installed,
            label = stringResource(R.string.sgw_filter_installed),
            iconRes = sgwSourceIconRes(SgwSourceSelection.Installed),
        ),
        StormDropdownEntry<SgwSourceSelection>(
            key = SgwSourceSelection.OtherTeams,
            label = stringResource(R.string.sgw_filter_other_teams),
            iconRes = sgwSourceIconRes(SgwSourceSelection.OtherTeams),
        ),
    )
    val teamSources = otherTranslationTeams.map { teamName ->
        val sel = SgwSourceSelection.Team(teamName)
        StormDropdownEntry<SgwSourceSelection>(
            key = sel,
            label = teamName,
            iconRes = sgwSourceIconRes(sel),
        )
    }
    val statusOptions = baseSources + teamSources
    val regionOptions = SgwRegionFilter.entries.map { reg ->
        val lbl = when (reg) {
            SgwRegionFilter.ALL -> stringResource(R.string.sgw_filter_region_all)
            SgwRegionFilter.US -> stringResource(R.string.region_usa)
            SgwRegionFilter.EU -> stringResource(R.string.region_europe)
            SgwRegionFilter.JP -> stringResource(R.string.region_japan)
            SgwRegionFilter.WW -> stringResource(R.string.region_world)
            SgwRegionFilter.BR -> "BRA"
            SgwRegionFilter.KR -> "KOR"
        }
        StormDropdownEntry(
            key = reg,
            label = lbl,
            iconRes = sgwRegionIconRes(reg.code),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StormIconDropdown(
            selectedKey = sourceSelection,
            options = statusOptions,
            onSelect = onSelectSource,
            highlighted = sourceSelection != SgwSourceSelection.All,
            pillHeight = 36.dp,
            modifier = Modifier.weight(1f),
        )
        StormIconDropdown(
            selectedKey = regionFilter,
            options = regionOptions,
            onSelect = onSelectRegion,
            highlighted = regionFilter != SgwRegionFilter.ALL,
            pillHeight = 36.dp,
            modifier = Modifier.weight(1f),
        )
    }

}

@Composable
internal fun SgwBottomSortBar(
    sortMode: SgwSortMode,
    hasActiveFilter: Boolean,
    shownCount: Int,
    totalCount: Int,
    onOpenSortDialog: () -> Unit,
    onResetFilters: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface),
    ) {
        WatermelonRowSeparator()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .stormHorizontalSafePadding()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val sortSrc = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .stormTvFocusRing(sortSrc, shape = RoundedCornerShape(8.dp))
                    .clickable(interactionSource = sortSrc, indication = LocalIndication.current) { onOpenSortDialog() }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.FilterList,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = stringResource(sortMode.labelRes),
                    color = colors.green,
                    fontFamily = Manrope,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }

            if (hasActiveFilter) {
                val resetSrc = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .stormTvFocusRing(resetSrc, shape = RoundedCornerShape(8.dp))
                        .clickable(interactionSource = resetSrc, indication = LocalIndication.current, onClick = onResetFilters)
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sgw_reset_filters),
                        color = colors.text2,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = stringResource(
                    R.string.sgw_shown_count_fmt,
                    shownCount,
                    totalCount,
                ),
                color = colors.text2,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        StormBottomBackBar(
            onBack = onBack,
            backgroundColor = colors.bg,
            showDivider = true,
            applyNavigationBarPadding = true,
        )
    }

}
