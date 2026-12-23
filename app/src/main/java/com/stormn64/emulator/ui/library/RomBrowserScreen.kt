package com.stormn64.emulator.ui.library

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import com.stormn64.emulator.ui.theme.stormBlockFocusCycle
import com.stormn64.emulator.ui.theme.rememberStormBlockFocusCycle
import com.stormn64.emulator.ui.theme.TvCalibrationMode
import com.stormn64.emulator.ui.theme.StormTvCalibrationBackgroundLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.RomFilter
import com.stormn64.emulator.model.RomModFilter
import com.stormn64.emulator.model.RomModFilterOption
import com.stormn64.emulator.model.RomSortMode
import com.stormn64.emulator.model.RomViewMode
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.sgw.SgwUpdateCandidate
import com.stormn64.emulator.ui.common.LocalIsTvMode
import com.stormn64.emulator.ui.common.stormBottomSystemBarPadding
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.common.tvOverscanPadding
import com.stormn64.emulator.ui.emulator.MultiplayerDialog
import com.stormn64.emulator.ui.romdetails.FullScreenCoverDialog
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import com.stormn64.emulator.utils.StorageVolumeDescriptor
import kotlinx.coroutines.launch

@Composable
fun RomBrowserScreen(
    roms: List<RomEntry>,
    continuePlayingRoms: List<RomEntry> = emptyList(),
    quickResumeHasSave: Boolean = false,
    quickResumeSaveTimestampMs: Long? = null,
    boxArtMap: Map<String, String>,
    installedMetaByUri: Map<String, SgwInstalledMeta> = emptyMap(),
    confirmedRaHashes: Set<String> = emptySet(),
    gameUpdatesMap: Map<String, SgwUpdateCandidate> = emptyMap(),
    filter: RomFilter,
    modFilter: RomModFilter = RomModFilter.NONE,
    availableModOptions: List<RomModFilterOption> = emptyList(),
    totalModRomsCount: Int = 0,
    sortMode: RomSortMode,
    sortAscending: Boolean = true,
    viewMode: RomViewMode,
    searchQuery: String,
    isScanning: Boolean,
    hasConfiguredFolders: Boolean = false,
    hasUpdateAvailable: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (RomFilter) -> Unit,
    onModFilterChange: (RomModFilter) -> Unit = {},
    onSortChange: (RomSortMode) -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenCatalog: (openUpdates: Boolean) -> Unit = {},
    onUpdateRomFromSgw: (SgwUpdateCandidate) -> Unit = {},
    onAddFolder: () -> Unit,
    storageVolumes: List<StorageVolumeDescriptor> = emptyList(),
    onPickStorageVolume: (StorageVolumeDescriptor) -> Unit = {},
    onOpenSingleFile: () -> Unit,
    onRefresh: () -> Unit,
    onCheckUpdates: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onRegisterFocusBlockCycler: (((Int) -> Boolean) -> Unit)? = null,
    onLaunchRom: (RomEntry) -> Unit,
    onOpenRomDetails: (RomEntry) -> Unit = {},
    onToggleFavorite: (RomEntry) -> Unit,
    onDeleteRom: (RomEntry) -> Unit = {},
    onSendSaveFile: (RomEntry) -> Unit = {},
    onImportSaveFile: (RomEntry) -> Unit = {},
    onPickCustomCover: (RomEntry) -> Unit,
    onClearCustomCover: (RomEntry) -> Unit = {},
    hasCustomCover: (RomEntry) -> Boolean = { false },
    onOpenMultiplayer: (() -> Unit)? = null,
    hasNearbyRooms: Boolean = false,
    onReportProblem: (() -> Unit)? = null,
    inFolder: Boolean = false,
    folderTitle: String? = null,
    onNavigateUp: () -> Unit = {},
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    val cfg by N64Prefs.coreConfigFlow.collectAsState()
    val tvBgMode = TvCalibrationMode.fromId(cfg.tvCalibrationMode)
    val tvBgActive = cfg.tvCalibrationAsBackground && tvBgMode != TvCalibrationMode.OFF
    val useHeaderTitle = cfg.romDisplayNameMode == 1
    var searchOpen by remember { mutableStateOf(false) }
    var contextRom by remember { mutableStateOf<RomEntry?>(null) }
    var fullscreenCoverRom by remember { mutableStateOf<RomEntry?>(null) }
    var infoRom by remember { mutableStateOf<RomEntry?>(null) }
    var showMultiplayerDialog by remember { mutableStateOf(false) }
    var showPlayerStatsDialog by remember { mutableStateOf(false) }
    var showReportProblemDialog by remember { mutableStateOf(false) }

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val focusCycle = rememberStormBlockFocusCycle(4)

    val alphabetIndex = remember(roms, sortMode, sortAscending, useHeaderTitle) {
        if (sortMode == RomSortMode.TITLE && roms.isNotEmpty()) {
            buildAlphabetIndex(
                titles = roms.map { it.formattedTitle(useHeaderTitle) },
                ascending = sortAscending,
            )
        } else {
            emptyMap()
        }
    }
    val showAlphabetBar = sortMode == RomSortMode.TITLE && roms.isNotEmpty() && alphabetIndex.isNotEmpty()

    LaunchedEffect(filter, modFilter, sortMode, sortAscending, searchQuery) {
        gridState.scrollToItem(0)
        listState.scrollToItem(0)
    }

    val showContinueShelf = !searchOpen && searchQuery.isBlank() && filter == RomFilter.ALL &&
        modFilter == RomModFilter.NONE && continuePlayingRoms.isNotEmpty()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val hasActiveSearchOrFilter = searchQuery.isNotBlank() || filter != RomFilter.ALL || modFilter != RomModFilter.NONE
    val sectionTitle = folderTitle?.takeIf { inFolder && it.isNotBlank() } ?: stringResource(R.string.library_all_games)
    val jumpToIndex: (Int) -> Unit = { targetIdx ->
        coroutineScope.launch {
            when (viewMode) {
                RomViewMode.GRID -> gridState.scrollToItem(targetIdx)
                RomViewMode.LIST -> listState.scrollToItem(targetIdx)
            }
        }
    }

    val isTv = LocalIsTvMode.current
    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        StormTvCalibrationBackgroundLayer(
            mode = tvBgMode,
            enabled = cfg.tvCalibrationAsBackground,
            isDarkTheme = colors.isDark,
        )
        Surface(color = if (tvBgActive) Color.Transparent else colors.bg, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().stormTopSystemBarPadding().stormHorizontalSafePadding().stormBottomSystemBarPadding().tvOverscanPadding(isTv).stormBlockFocusCycle(focusCycle)) {
            Box(modifier = Modifier.fillMaxWidth().focusRequester(focusCycle.blocks[0]).onFocusChanged { if (it.hasFocus) focusCycle.syncActiveBlock(0) }.focusGroup()) {
            WatermelonLibraryHeader(
                searchOpen = searchOpen,
                searchQuery = searchQuery,
                sgwUpdateCount = gameUpdatesMap.size,
                hasAppUpdate = hasUpdateAvailable,
                hasNearbyRooms = hasNearbyRooms,
                onSearchOpenChange = { open ->
                    searchOpen = open
                    if (!open) onSearchQueryChange("")
                },
                onSearchQueryChange = onSearchQueryChange,
                onOpenSingleRom = onOpenSingleFile,
                onRefresh = onRefresh,
                onCheckUpdates = onCheckUpdates,
                onOpenAppUpdateDialog = onOpenUpdateDialog,
                onOpenSettings = onOpenSettings,
                onOpenSgwStore = onOpenCatalog,
                onOpenMultiplayer = {
                    if (onOpenMultiplayer != null) onOpenMultiplayer() else showMultiplayerDialog = true
                },
                onLaunchRandomRom = {
                    val picked = roms.randomOrNull()
                    if (picked != null) {
                        onLaunchRom(picked)
                    } else {
                        Toast.makeText(context, resources.getString(R.string.no_roms_found), Toast.LENGTH_SHORT).show()
                    }
                },
                onShowPlayerStats = { showPlayerStatsDialog = true },
                onReportProblem = {
                    if (onReportProblem != null) onReportProblem() else showReportProblemDialog = true
                },
                transparentBg = tvBgActive,
            )
            }

            if (searchQuery.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.rom_browser_search_results),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "(${roms.size})",
                        color = colors.text2,
                        fontFamily = WatermelonMono,
                        fontSize = 12.sp,
                    )
                }
            }

            if (isScanning) {
                LinearProgressIndicator(
                    color = colors.green,
                    backgroundColor = colors.surface2,
                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                )
            }

            if (!searchOpen && gameUpdatesMap.isNotEmpty()) {
                SgwUpdatesAvailableBanner(
                    updatesCount = gameUpdatesMap.size,
                    onOpenUpdates = { onOpenCatalog(true) },
                )
            }

            if (!searchOpen && hasNearbyRooms) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MultiplayerInvitePill(
                        onJoin = {
                            if (onOpenMultiplayer != null) onOpenMultiplayer() else showMultiplayerDialog = true
                        },
                    )
                }
            }

            if (isLandscape) {
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.38f)
                            .fillMaxHeight()
                            .padding(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxSize().focusRequester(focusCycle.blocks[1]).onFocusChanged { if (it.hasFocus) focusCycle.syncActiveBlock(1) }.focusGroup()) {
                        ContinuePlayingLandscapeColumn(
                            roms = continuePlayingRoms,
                            boxArtMap = boxArtMap,
                            quickResumeHasSave = quickResumeHasSave,
                            quickResumeSaveTimestampMs = quickResumeSaveTimestampMs,
                            onRomClicked = onLaunchRom,
                            onRomLongPressed = { contextRom = it },
                        )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .padding(vertical = 8.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        colors.line.copy(alpha = 0.6f),
                                        colors.red.copy(alpha = 0.5f),
                                        colors.line.copy(alpha = 0.6f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )

                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 10.dp, end = 8.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().focusRequester(focusCycle.blocks[2]).onFocusChanged { if (it.hasFocus) focusCycle.syncActiveBlock(2) }.focusGroup()) {
                    FilterChipsRow(
                            selected = filter,
                            onFilterSelected = onFilterChange,
                            hasActiveModFilter = modFilter != RomModFilter.NONE,
                            selectedModFilter = modFilter,
                            totalModCount = totalModRomsCount,
                            modOptions = availableModOptions,
                            onModFilterSelected = onModFilterChange,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                        if (!searchOpen) {
                            LibrarySectionHeader(
                                title = sectionTitle,
                                inFolder = inFolder,
                                onNavigateUp = onNavigateUp,
                                sortMode = sortMode,
                                sortAscending = sortAscending,
                                gamesCount = roms.size,
                                viewMode = viewMode,
                                onToggleViewMode = onToggleViewMode,
                                onSortSelected = onSortChange,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth().weight(1f).focusRequester(focusCycle.blocks[3]).onFocusChanged { if (it.hasFocus) focusCycle.syncActiveBlock(3) }.focusGroup()) {
LibraryItemsArea(
                            roms = roms,
                            storageVolumes = storageVolumes,
                            onPickStorageVolume = onPickStorageVolume,
                            boxArtMap = boxArtMap,
                            installedMetaByUri = installedMetaByUri,
                            confirmedRaHashes = confirmedRaHashes,
                            gameUpdatesMap = gameUpdatesMap,
                            filter = filter,
                            modFilter = modFilter,
                            viewMode = viewMode,
                            gridState = gridState,
                            listState = listState,
                            showAlphabetBar = showAlphabetBar,
                            alphabetIndex = alphabetIndex,
                            isScanning = isScanning,
                            hasConfiguredFolders = hasConfiguredFolders,
                            hasActiveSearchOrFilter = hasActiveSearchOrFilter,
                            onRefresh = onRefresh,
                            onLaunchRom = onLaunchRom,
                            onLongPressRom = { contextRom = it },
                            onOpenDetailsRom = onOpenRomDetails,
                            onUpdateRomFromSgw = onUpdateRomFromSgw,
                            onAddFolder = onAddFolder,
                            onOpenSingleFile = onOpenSingleFile,
                            onOpenCatalog = onOpenCatalog,
                            onJumpToIndex = jumpToIndex,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth().focusRequester(focusCycle.blocks[2]).onFocusChanged { if (it.hasFocus) focusCycle.syncActiveBlock(2) }.focusGroup()) {
                    FilterChipsRow(
                    selected = filter,
                    onFilterSelected = onFilterChange,
                    hasActiveModFilter = modFilter != RomModFilter.NONE,
                    selectedModFilter = modFilter,
                    totalModCount = totalModRomsCount,
                    modOptions = availableModOptions,
                    onModFilterSelected = onModFilterChange,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                )
                    }
                if (showContinueShelf) {
                    Box(modifier = Modifier.fillMaxWidth().focusRequester(focusCycle.blocks[1]).onFocusChanged { if (it.hasFocus) focusCycle.syncActiveBlock(1) }.focusGroup()) {
                    ContinuePlayingShelf(
                        roms = continuePlayingRoms,
                        boxArtMap = boxArtMap,
                        quickResumeHasSave = quickResumeHasSave,
                        quickResumeSaveTimestampMs = quickResumeSaveTimestampMs,
                        onRomClicked = onLaunchRom,
                        onRomLongPressed = { contextRom = it },
                        horizontalPadding = 16.dp,
                    )
                    }
                }
                if (!searchOpen) {
                    LibrarySectionHeader(
                        title = sectionTitle,
                        inFolder = inFolder,
                        onNavigateUp = onNavigateUp,
                        sortMode = sortMode,
                        sortAscending = sortAscending,
                        gamesCount = roms.size,
                        viewMode = viewMode,
                        onToggleViewMode = onToggleViewMode,
                        onSortSelected = onSortChange,
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().weight(1f).focusRequester(focusCycle.blocks[3]).onFocusChanged { if (it.hasFocus) focusCycle.syncActiveBlock(3) }.focusGroup()) {
LibraryItemsArea(
                    roms = roms,
                    storageVolumes = storageVolumes,
                    onPickStorageVolume = onPickStorageVolume,
                    boxArtMap = boxArtMap,
                    installedMetaByUri = installedMetaByUri,
                    confirmedRaHashes = confirmedRaHashes,
                    gameUpdatesMap = gameUpdatesMap,
                    filter = filter,
                    modFilter = modFilter,
                    viewMode = viewMode,
                    gridState = gridState,
                    listState = listState,
                    showAlphabetBar = showAlphabetBar,
                    alphabetIndex = alphabetIndex,
                    isScanning = isScanning,
                    hasConfiguredFolders = hasConfiguredFolders,
                    hasActiveSearchOrFilter = hasActiveSearchOrFilter,
                    onRefresh = onRefresh,
                    onLaunchRom = onLaunchRom,
                    onLongPressRom = { contextRom = it },
                    onOpenDetailsRom = onOpenRomDetails,
                    onUpdateRomFromSgw = onUpdateRomFromSgw,
                    onAddFolder = onAddFolder,
                    onOpenSingleFile = onOpenSingleFile,
                    onOpenCatalog = onOpenCatalog,
                    onJumpToIndex = jumpToIndex,
                    modifier = Modifier.fillMaxSize(),
                )
                    }
            }
        }
    }
    }

    contextRom?.let { rom ->
        val ctxUpdate = gameUpdatesMap[rom.uriString]
        RomContextDialog(
            rom = rom,
            boxArtPath = boxArtMap[rom.uriString],
            hasCustomCover = hasCustomCover(rom),
            gameUpdate = ctxUpdate,
            onDismiss = { contextRom = null },
            onLaunch = { contextRom = null; onLaunchRom(rom) },
            onUpdateFromSgw = {
                contextRom = null
                if (ctxUpdate != null) onUpdateRomFromSgw(ctxUpdate)
            },
            onToggleFavorite = { onToggleFavorite(rom); contextRom = null },
            onOpenDetails = { contextRom = null; onOpenRomDetails(rom) },
            onSendSaveFile = { contextRom = null; onSendSaveFile(rom) },
            onImportSaveFile = { contextRom = null; onImportSaveFile(rom) },
            onPickCustomCover = { onPickCustomCover(rom); contextRom = null },
            onClearCustomCover = { onClearCustomCover(rom); contextRom = null },
            onViewCover = { contextRom = null; fullscreenCoverRom = rom },
            onShowInfo = { contextRom = null; infoRom = rom },
            onDeleteGame = { contextRom = null; onDeleteRom(rom) },
        )
    }

    fullscreenCoverRom?.let { rom ->
        FullScreenCoverDialog(
            rom = rom,
            boxArtPath = boxArtMap[rom.uriString],
            hasCustomCover = hasCustomCover(rom),
            onPickCustomCover = {
                fullscreenCoverRom = null
                onPickCustomCover(rom)
            },
            onResetCustomCover = { onClearCustomCover(rom) },
            onDismiss = { fullscreenCoverRom = null },
        )
    }

    infoRom?.let { rom ->
        RomTechnicalInfoDialog(rom = rom, onDismiss = { infoRom = null })
    }

    if (showMultiplayerDialog) {
        MultiplayerDialog(nativeHandle = 0L, onDismiss = { showMultiplayerDialog = false })
    }

    if (showPlayerStatsDialog) {
        PlayerStatsDialog(roms = roms, boxArtMap = boxArtMap, onDismiss = { showPlayerStatsDialog = false })
    }

    if (showReportProblemDialog) {
        ReportProblemDialog(romsCount = roms.size, onDismiss = { showReportProblemDialog = false })
    }
}
