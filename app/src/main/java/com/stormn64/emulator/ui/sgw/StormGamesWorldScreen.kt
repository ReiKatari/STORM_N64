package com.stormn64.emulator.ui.sgw

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.focus.FocusRequester
import com.stormn64.emulator.ui.common.LocalIsTvMode
import com.stormn64.emulator.ui.common.StormRequestInitialFocus
import com.stormn64.emulator.ui.common.tvOverscanPadding
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.runtime.Composable
import com.stormn64.emulator.ui.theme.TvCalibrationMode
import com.stormn64.emulator.ui.theme.StormTvCalibrationBackgroundLayer
import com.stormn64.emulator.data.N64Prefs
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import com.stormn64.emulator.R
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.sgw.SgwApiClient
import com.stormn64.emulator.sgw.SgwCatalogSnapshot
import com.stormn64.emulator.sgw.SgwDownloadProgress
import com.stormn64.emulator.sgw.SgwEntryStatus
import com.stormn64.emulator.sgw.SgwGameEntry
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.sgw.SgwReplaceResult
import com.stormn64.emulator.sgw.SgwUpdateCandidate
import com.stormn64.emulator.sgw.SgwVersionMatcher
import com.stormn64.emulator.ui.common.StormPillPalette
import com.stormn64.emulator.ui.common.rememberStormPillPalette
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.theme.watermelon
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StormGamesWorldScreen(
    snapshot: SgwCatalogSnapshot,
    isLoading: Boolean,
    selectedTab: SgwStoreTab,
    searchQuery: String,
    downloadProgress: SgwDownloadProgress?,
    isBusy: Boolean = downloadProgress != null,
    highlightedRomUri: String? = null,
    lastReplaceResult: SgwReplaceResult?,
    installedRoms: List<RomEntry> = emptyList(),
    installedMetaByUri: Map<String, SgwInstalledMeta> = emptyMap(),
    coverFilesByKey: Map<String, File?> = emptyMap(),
    onResolveCover: (SgwGameEntry) -> Unit = {},
    onBack: () -> Unit,
    onSelectTab: (SgwStoreTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onDownloadEntry: (SgwGameEntry) -> Unit,
    onUpdateRom: (SgwUpdateCandidate) -> Unit,
    onCancelDownload: () -> Unit,
    onDismissResult: () -> Unit,
) {
    val colors = watermelon
    val pills = rememberStormPillPalette()
    val context = LocalContext.current
    val sgwImageLoader = remember(context) {
        ImageLoader.Builder(context)
            .okHttpClient(SgwApiClient.imageHttpClient)
            .crossfade(true)
            .build()
    }

    var sourceSelection by remember { mutableStateOf<SgwSourceSelection>(SgwSourceSelection.All) }
    var regionFilter by remember { mutableStateOf(SgwRegionFilter.ALL) }
    var sortMode by remember { mutableStateOf(SgwSortMode.NAME_ASC) }
    var showSortDialog by remember { mutableStateOf(false) }
    var selectedItemKey by remember { mutableStateOf<String?>(null) }

    val refreshRotation by if (isLoading) {
        rememberInfiniteTransition(label = "sgw_refresh_spin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "sgw_refresh_rot",
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    val allCatalogGames = remember(snapshot) {
        (snapshot.allMainGames + snapshot.translations).distinctBy { entry ->
            val translated = SgwVersionMatcher.isTranslatedCatalogEntry(entry)
            Triple(
                entry.platform,
                if (entry.id > 0) entry.id else entry.normalizedTitle,
                if (translated) (entry.translationReleaseId ?: -1) else 0,
            )
        }
    }
    val totalCatalogCount = allCatalogGames.size
    val otherTranslationTeams = remember(allCatalogGames) {
        allCatalogGames
            .mapNotNull { entry ->
                val team = entry.translatorTeam?.trim().orEmpty()
                if (!entry.isStormTeam && team.isNotBlank() && !team.contains("storm", ignoreCase = true)) {
                    team
                } else {
                    null
                }
            }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedBy { it.lowercase(Locale.ROOT) }
    }
    val q = searchQuery.trim().lowercase(Locale.ROOT)

    val rawItemsForTab = remember(snapshot, allCatalogGames, selectedTab, installedRoms, installedMetaByUri) {
        when (selectedTab) {
            SgwStoreTab.UPDATES -> snapshot.updates
                .distinctBy { upd ->
                    val r = upd.remoteEntry
                    val tr = SgwVersionMatcher.isTranslatedCatalogEntry(r)
                    "${r.platform.name}|${if (r.id > 0) r.id else r.normalizedTitle}|$tr|${if (tr) r.translationReleaseId ?: 0 else 0}"
                }
                .map { upd ->
                    SgwDisplayItem(
                        key = "upd_${upd.remoteEntry.entryKey}",
                        entry = upd.remoteEntry,
                        installStatus = SgwEntryStatus.UPDATE_AVAILABLE,
                        updateCandidate = upd,
                    )
                }
            else -> {
                val list = when (selectedTab) {
                    SgwStoreTab.ALL -> allCatalogGames
                    SgwStoreTab.N64 -> snapshot.n64Games
                    SgwStoreTab.N64DD -> snapshot.n64ddGames
                    SgwStoreTab.IQUE -> snapshot.iqueGames
                    SgwStoreTab.ALECK64 -> snapshot.aleck64Games
                    SgwStoreTab.TRANSLATIONS -> snapshot.translations
                    SgwStoreTab.UPDATES -> emptyList()
                }
                list.map { entry ->
                    val upd = SgwVersionMatcher.findMatchingUpdate(entry, snapshot.updates)
                    val st = SgwVersionMatcher.evaluateEntryStatus(entry, installedRoms, installedMetaByUri, snapshot.updates)
                    SgwDisplayItem(
                        key = entry.entryKey,
                        entry = entry,
                        installStatus = st,
                        updateCandidate = upd,
                    )
                }
            }
        }
    }

    val filteredAndSortedItems = remember(rawItemsForTab, q, sourceSelection, regionFilter, sortMode, selectedTab) {
        val filtered = rawItemsForTab.filter { item ->
            val e = item.entry
            val queryOk = q.isBlank() ||
                e.title.lowercase(Locale.ROOT).contains(q) ||
                (e.translatorTeam?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                (e.codeName?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                (e.serialId?.lowercase(Locale.ROOT)?.contains(q) == true) ||
                e.regions.any { it.lowercase(Locale.ROOT).contains(q) }
            if (!queryOk) return@filter false

            val statusOk = when (val sel = sourceSelection) {
                SgwSourceSelection.All -> true
                SgwSourceSelection.StormTeam -> e.isStormTeam
                SgwSourceSelection.Translations -> e.hasTranslation
                SgwSourceSelection.Installed -> item.installStatus == SgwEntryStatus.INSTALLED ||
                    item.installStatus == SgwEntryStatus.UPDATE_AVAILABLE
                SgwSourceSelection.OtherTeams -> e.hasTranslation && !e.isStormTeam
                is SgwSourceSelection.Team -> !e.isStormTeam &&
                    e.translatorTeam?.trim().equals(sel.teamName, ignoreCase = true)
            }
            if (!statusOk) return@filter false

            val regionOk = when (val targetReg = regionFilter.code) {
                null -> true
                else -> SgwVersionMatcher.normalizeRegions(e.regions).any { it.equals(targetReg, ignoreCase = true) }
            }
            regionOk
        }

        when (sortMode) {
            SgwSortMode.NAME_ASC -> filtered.sortedBy { it.entry.title.lowercase(Locale.ROOT) }
            SgwSortMode.NAME_DESC -> filtered.sortedByDescending { it.entry.title.lowercase(Locale.ROOT) }
            SgwSortMode.UPDATES_FIRST -> filtered.sortedWith(
                compareByDescending<SgwDisplayItem> { it.installStatus == SgwEntryStatus.UPDATE_AVAILABLE }
                    .thenByDescending { it.installStatus == SgwEntryStatus.INSTALLED }
                    .thenBy { it.entry.title.lowercase(Locale.ROOT) }
            )
            SgwSortMode.INSTALLED_FIRST -> filtered.sortedWith(
                compareBy<SgwDisplayItem> {
                    when (it.installStatus) {
                        SgwEntryStatus.UPDATE_AVAILABLE -> 0
                        SgwEntryStatus.INSTALLED -> 1
                        SgwEntryStatus.NOT_INSTALLED -> 2
                    }
                }.thenBy { it.entry.title.lowercase(Locale.ROOT) }
            )
            SgwSortMode.TRANSLATIONS_FIRST -> filtered.sortedWith(
                compareByDescending<SgwDisplayItem> { it.entry.isStormTeam }
                    .thenByDescending { it.entry.hasTranslation }
                    .thenBy { it.entry.title.lowercase(Locale.ROOT) }
            )
            SgwSortMode.SIZE_DESC -> filtered.sortedWith(
                compareByDescending<SgwDisplayItem> { it.entry.fileSizeBytes }
                    .thenBy { it.entry.title.lowercase(Locale.ROOT) }
            )
            SgwSortMode.SIZE_ASC -> filtered.sortedWith(
                compareBy<SgwDisplayItem> {
                    if (it.entry.fileSizeBytes > 0L) it.entry.fileSizeBytes else Long.MAX_VALUE
                }.thenBy { it.entry.title.lowercase(Locale.ROOT) }
            )
        }
    }

    val selectedItem = remember(filteredAndSortedItems, selectedItemKey) {
        filteredAndSortedItems.firstOrNull { it.key == selectedItemKey }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(selectedTab, highlightedRomUri, filteredAndSortedItems) {
        if (selectedTab == SgwStoreTab.UPDATES && !highlightedRomUri.isNullOrBlank()) {
            val idx = filteredAndSortedItems.indexOfFirst { it.updateCandidate?.localRom?.uriString == highlightedRomUri }
            if (idx >= 0) {
                selectedItemKey = filteredAndSortedItems[idx].key
                listState.animateScrollToItem(idx)
            }
        }
    }

    val hasActiveFilter = sourceSelection != SgwSourceSelection.All ||
        regionFilter != SgwRegionFilter.ALL ||
        searchQuery.isNotBlank() ||
        sortMode != SgwSortMode.NAME_ASC

    val onResetFilters: () -> Unit = {
        sourceSelection = SgwSourceSelection.All
        regionFilter = SgwRegionFilter.ALL
        sortMode = SgwSortMode.NAME_ASC
        onSearchChange("")
    }

    val firstCardFocus = remember { FocusRequester() }
    val isTv = LocalIsTvMode.current
    if (!showSortDialog && filteredAndSortedItems.isNotEmpty()) {
        StormRequestInitialFocus(firstCardFocus, selectedTab to filteredAndSortedItems.size)
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        val tvBgCfg by N64Prefs.coreConfigFlow.collectAsState()
        val tvBgMode = TvCalibrationMode.fromId(tvBgCfg.tvCalibrationMode)
        val tvBgActive = tvBgCfg.tvCalibrationAsBackground && tvBgMode != TvCalibrationMode.OFF
        StormTvCalibrationBackgroundLayer(
            mode = tvBgMode,
            enabled = tvBgCfg.tvCalibrationAsBackground,
            isDarkTheme = colors.isDark,
        )
        Column(
        modifier = Modifier
            .fillMaxSize()
            
            .tvOverscanPadding(isTv),
    ) {
        SgwTopHeaderBar(
            snapshot = snapshot,
            totalCatalogCount = totalCatalogCount,
            downloadProgress = downloadProgress,
            isLoading = isLoading,
            refreshRotation = refreshRotation,
            onRefresh = onRefresh,
            transparentBg = tvBgActive,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .stormHorizontalSafePadding(),
        ) {
            SgwSearchAndFilterSection(
                snapshot = snapshot,
                allCatalogCount = allCatalogGames.size,
                selectedTab = selectedTab,
                searchQuery = searchQuery,
                sourceSelection = sourceSelection,
                otherTranslationTeams = otherTranslationTeams,
                regionFilter = regionFilter,
                pills = pills,
                onSearchChange = onSearchChange,
                onSelectTab = { tab ->
                    selectedItemKey = null
                    onSelectTab(tab)
                },
                onSelectSource = { sourceSelection = it },
                onSelectRegion = { regionFilter = it },
            )

            val dlAlreadyShownInDetails = downloadProgress != null && selectedItem?.entry?.id == downloadProgress.entryId
            AnimatedVisibility(visible = downloadProgress != null && !dlAlreadyShownInDetails) {
                downloadProgress?.let { dl ->
                    SgwGlobalDownloadBar(
                        downloadProgress = dl,
                        onCancelDownload = onCancelDownload,
                    )
                }
            }

            AnimatedVisibility(visible = lastReplaceResult != null) {
                lastReplaceResult?.let { res ->
                    SgwResultBanner(res = res, onDismissResult = onDismissResult)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    isLoading && totalCatalogCount == 0 && snapshot.translations.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colors.green)
                        }
                    }
                    !snapshot.errorMessage.isNullOrBlank() && totalCatalogCount == 0 && snapshot.translations.isEmpty() -> {
                        SgwEmptyState(
                            text = snapshot.errorMessage,
                            actionLabel = stringResource(R.string.retry),
                            onAction = onRefresh,
                        )
                    }
                    filteredAndSortedItems.isEmpty() -> {
                        when {
                            hasActiveFilter -> SgwEmptyState(
                                text = stringResource(R.string.no_roms_found),
                                actionLabel = stringResource(R.string.sgw_reset_filters),
                                isDestructiveAction = true,
                                onAction = onResetFilters,
                            )
                            selectedTab == SgwStoreTab.UPDATES -> SgwEmptyState(
                                text = stringResource(R.string.sgw_no_updates_found),
                                actionLabel = null,
                                onAction = onRefresh,
                            )
                            else -> SgwEmptyState(
                                text = stringResource(R.string.sgw_empty_catalog),
                                actionLabel = stringResource(R.string.retry),
                                onAction = onRefresh,
                            )
                        }
                    }
                    else -> {
                        SgwMasterDetailContent(
                            filteredAndSortedItems = filteredAndSortedItems,
                            selectedItem = selectedItem,
                            selectedItemKey = selectedItemKey,
                            highlightedRomUri = highlightedRomUri,
                            downloadProgress = downloadProgress,
                            isBusy = isBusy,
                            pills = pills,
                            imageLoader = sgwImageLoader,
                            coverFilesByKey = coverFilesByKey,
                            listState = listState,
                            firstCardFocus = firstCardFocus,
                            onResolveCover = onResolveCover,
                            onSelectItem = { key -> selectedItemKey = key },
                            onDownloadEntry = onDownloadEntry,
                            onUpdateRom = onUpdateRom,
                            onCancelDownload = onCancelDownload,
                        )
                    }
                }
            }
        }

        SgwBottomSortBar(
            sortMode = sortMode,
            hasActiveFilter = hasActiveFilter,
            shownCount = filteredAndSortedItems.size,
            totalCount = rawItemsForTab.size,
            onOpenSortDialog = { showSortDialog = true },
            onResetFilters = onResetFilters,
            onBack = onBack,
        )
    }
    }

    if (showSortDialog) {
        SgwSortModeDialog(
            sortMode = sortMode,
            onSelectSortMode = { sortMode = it },
            onDismiss = { showSortDialog = false },
        )
    }
}

@Composable
internal fun SgwMasterDetailContent(
    filteredAndSortedItems: List<SgwDisplayItem>,
    selectedItem: SgwDisplayItem?,
    selectedItemKey: String?,
    highlightedRomUri: String?,
    downloadProgress: SgwDownloadProgress?,
    isBusy: Boolean,
    pills: StormPillPalette,
    imageLoader: ImageLoader,
    coverFilesByKey: Map<String, File?>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    firstCardFocus: FocusRequester? = null,
    onResolveCover: (SgwGameEntry) -> Unit,
    onSelectItem: (String?) -> Unit,
    onDownloadEntry: (SgwGameEntry) -> Unit,
    onUpdateRom: (SgwUpdateCandidate) -> Unit,
    onCancelDownload: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isSplitLandscape = maxWidth >= 680.dp
        if (isSplitLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(filteredAndSortedItems, key = { _, item -> item.key }) { idx, item ->
                        val isHighlighted = !highlightedRomUri.isNullOrBlank() &&
                            item.updateCandidate?.localRom?.uriString == highlightedRomUri
                        SgwGameCard(
                            entry = item.entry,
                            installStatus = item.installStatus,
                            updateCandidate = item.updateCandidate,
                            isSelected = selectedItemKey == item.key,
                            highlighted = isHighlighted,
                            downloadingThis = downloadProgress?.entryId == item.entry.id,
                            busy = isBusy,
                            pills = pills,
                            imageLoader = imageLoader,
                            coverFile = coverFilesByKey[item.entry.entryKey],
                            focusRequester = if (idx == 0) firstCardFocus else null,
                            onResolveCover = { onResolveCover(item.entry) },
                            onSelect = { onSelectItem(item.key) },
                            onActionClick = {
                                if (item.installStatus == SgwEntryStatus.UPDATE_AVAILABLE) {
                                    item.updateCandidate?.let(onUpdateRom)
                                } else if (item.installStatus == SgwEntryStatus.NOT_INSTALLED) {
                                    onDownloadEntry(item.entry)
                                }
                            },
                        )
                    }
                }

                if (selectedItem != null) {
                    SgwSelectedDetailsCard(
                        item = selectedItem,
                        isBusy = isBusy,
                        downloadProgress = downloadProgress,
                        pills = pills,
                        imageLoader = imageLoader,
                        coverFile = coverFilesByKey[selectedItem.entry.entryKey],
                        onResolveCover = { onResolveCover(selectedItem.entry) },
                        showCloseButton = false,
                        onClose = { onSelectItem(null) },
                        onDownloadEntry = onDownloadEntry,
                        onUpdateRom = onUpdateRom,
                        onCancelDownload = onCancelDownload,
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .padding(bottom = 10.dp),
                    )
                } else {
                    SgwDetailsPlaceholderCard(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .padding(bottom = 10.dp),
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = selectedItem != null) {
                    selectedItem?.let { sel ->
                        SgwSelectedDetailsCard(
                            item = sel,
                            isBusy = isBusy,
                            downloadProgress = downloadProgress,
                            pills = pills,
                            imageLoader = imageLoader,
                            coverFile = coverFilesByKey[sel.entry.entryKey],
                            onResolveCover = { onResolveCover(sel.entry) },
                            showCloseButton = true,
                            onClose = { onSelectItem(null) },
                            onDownloadEntry = onDownloadEntry,
                            onUpdateRom = onUpdateRom,
                            onCancelDownload = onCancelDownload,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .heightIn(max = 290.dp),
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(filteredAndSortedItems, key = { _, item -> item.key }) { idx, item ->
                        val isHighlighted = !highlightedRomUri.isNullOrBlank() &&
                            item.updateCandidate?.localRom?.uriString == highlightedRomUri
                        SgwGameCard(
                            entry = item.entry,
                            installStatus = item.installStatus,
                            updateCandidate = item.updateCandidate,
                            isSelected = selectedItemKey == item.key,
                            highlighted = isHighlighted,
                            downloadingThis = downloadProgress?.entryId == item.entry.id,
                            busy = isBusy,
                            pills = pills,
                            imageLoader = imageLoader,
                            coverFile = coverFilesByKey[item.entry.entryKey],
                            focusRequester = if (idx == 0) firstCardFocus else null,
                            onResolveCover = { onResolveCover(item.entry) },
                            onSelect = {
                                onSelectItem(if (selectedItemKey == item.key) null else item.key)
                            },
                            onActionClick = {
                                if (item.installStatus == SgwEntryStatus.UPDATE_AVAILABLE) {
                                    item.updateCandidate?.let(onUpdateRom)
                                } else if (item.installStatus == SgwEntryStatus.NOT_INSTALLED) {
                                    onDownloadEntry(item.entry)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
