package com.stormn64.emulator.ui.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.RomFilter
import com.stormn64.emulator.model.RomModFilter
import com.stormn64.emulator.model.RomViewMode
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.sgw.SgwUpdateCandidate
import com.stormn64.emulator.ui.common.StormRequestInitialFocus
import com.stormn64.emulator.ui.common.WatermelonMark
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.watermelon
import com.stormn64.emulator.utils.StorageVolumeDescriptor
import com.stormn64.emulator.utils.StorageVolumeKind

@OptIn(ExperimentalMaterialApi::class)
@Composable
internal fun LibraryItemsArea(
    roms: List<RomEntry>,
    storageVolumes: List<StorageVolumeDescriptor> = emptyList(),
    onPickStorageVolume: (StorageVolumeDescriptor) -> Unit = {},
    boxArtMap: Map<String, String>,
    installedMetaByUri: Map<String, SgwInstalledMeta>,
    confirmedRaHashes: Set<String>,
    gameUpdatesMap: Map<String, SgwUpdateCandidate>,
    filter: RomFilter,
    modFilter: RomModFilter,
    viewMode: RomViewMode,
    gridState: LazyGridState,
    listState: LazyListState,
    showAlphabetBar: Boolean,
    alphabetIndex: Map<Char, Int>,
    isScanning: Boolean,
    hasConfiguredFolders: Boolean = false,
    hasActiveSearchOrFilter: Boolean,
    onRefresh: () -> Unit,
    onLaunchRom: (RomEntry) -> Unit,
    onLongPressRom: (RomEntry) -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenDetailsRom: (RomEntry) -> Unit,
    onUpdateRomFromSgw: (SgwUpdateCandidate) -> Unit,
    onAddFolder: () -> Unit,
    onOpenSingleFile: () -> Unit,
    onOpenCatalog: (Boolean) -> Unit,
    onJumpToIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    var activeHoverChar by remember { mutableStateOf<Char?>(null) }
    val refreshState = rememberPullRefreshState(
        refreshing = isScanning,
        onRefresh = onRefresh,
    )

    Box(modifier = modifier.pullRefresh(refreshState)) {
        if (roms.isEmpty()) {
            if (hasActiveSearchOrFilter) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(color = colors.red)
                    } else {
                        val emptyMsg = when {
                            modFilter != RomModFilter.NONE -> stringResource(R.string.rom_filter_mod_empty)
                            filter == RomFilter.FAVORITES -> stringResource(R.string.rom_no_favorites)
                            filter == RomFilter.RETRO_ACHIEVEMENTS -> stringResource(R.string.rom_filter_retro_achievements_empty)
                            else -> stringResource(R.string.no_roms_found)
                        }
                        Text(
                            text = emptyMsg,
                            color = colors.text2,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else if (isScanning) {
                ScanningLibraryCard()
            } else if (hasConfiguredFolders) {
                EmptyConfiguredFolderCard(
                    onRefresh = onRefresh,
                    onAddFolder = onAddFolder,
                )
            } else if (!isScanning && !hasConfiguredFolders) {
                EmptyLibraryOnboarding(
                    isScanning = false,
                    onAddFolder = onAddFolder,
                    onOpenSingleFile = onOpenSingleFile,
                    onOpenCatalog = { onOpenCatalog(false) },
                    storageVolumes = storageVolumes,
                    onPickStorageVolume = onPickStorageVolume,
                )
            }
        } else {
            val listBottomPadding = if (filter == RomFilter.FAVORITES) 96.dp else 32.dp
            val firstCardFocus = remember { FocusRequester() }
            StormRequestInitialFocus(firstCardFocus, roms.firstOrNull()?.uriString)
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val paneCols = (((maxWidth.value - 32f + 11f) / (104f + 11f))).toInt().coerceAtLeast(1)
                val lastPaneRowStart = ((roms.size - 1) / paneCols) * paneCols
                if (lastPaneRowStart >= 0) {
            AnimatedContent(
                targetState = viewMode,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(180)) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )) togetherWith fadeOut(animationSpec = tween(130))
                },
                label = "view_mode",
            ) { mode ->
                when (mode) {
                    RomViewMode.GRID -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 104.dp),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = if (showAlphabetBar) 28.dp else 16.dp,
                                top = 0.dp,
                                bottom = listBottomPadding,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(11.dp),
                            verticalArrangement = Arrangement.spacedBy(11.dp),
                        ) {
                            itemsIndexed(roms, key = { _, rom -> rom.uriString }) { idx, rom ->
                                val upd = gameUpdatesMap[rom.uriString]
                                val cardMod = (if (idx == 0) Modifier.focusRequester(firstCardFocus) else Modifier)
                                RomGridCard(
                                    rom = rom,
                                    boxArtPath = boxArtMap[rom.uriString],
                                    installedMeta = installedMetaByUri[rom.uriString],
                                    hasRaAchievements = rom.md5.lowercase() in confirmedRaHashes,
                                    gameUpdate = upd,
                                    onSgwBadgeClick = upd?.let { cand -> { onUpdateRomFromSgw(cand) } },
                                    onClick = { onLaunchRom(rom) },
                                    onLongPress = { onLongPressRom(rom) },
                                    modifier = cardMod,
                                )
                            }
                        }
                    }
                    RomViewMode.LIST -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 0.dp,
                                end = if (showAlphabetBar) 28.dp else 0.dp,
                                top = 0.dp,
                                bottom = listBottomPadding,
                            ),
                        ) {
                            itemsIndexed(roms, key = { _, rom -> rom.uriString }) { idx, rom ->
                                val upd = gameUpdatesMap[rom.uriString]
                                val rowMod = (if (idx == 0) Modifier.focusRequester(firstCardFocus) else Modifier)
                                RomListRow(
                                    rom = rom,
                                    boxArtPath = boxArtMap[rom.uriString],
                                    installedMeta = installedMetaByUri[rom.uriString],
                                    hasRaAchievements = rom.md5.lowercase() in confirmedRaHashes,
                                    gameUpdate = upd,
                                    onSgwBadgeClick = upd?.let { cand -> { onUpdateRomFromSgw(cand) } },
                                    onClick = { onLaunchRom(rom) },
                                    onLongPress = { onLongPressRom(rom) },
                                    onOpenDetails = { onLongPressRom(rom) },
                                    modifier = rowMod,
                                )
                            }
                        }
                    }
                }
                }
            }
            }
        }

        PullRefreshIndicator(
            refreshing = isScanning,
            state = refreshState,
            modifier = Modifier.align(Alignment.TopCenter),
            backgroundColor = colors.surface,
            contentColor = colors.red,
        )

        if (showAlphabetBar) {
            val activeFirstVis by remember(viewMode) {
                derivedStateOf {
                    when (viewMode) {
                        RomViewMode.GRID -> gridState.firstVisibleItemIndex
                        RomViewMode.LIST -> listState.firstVisibleItemIndex
                    }
                }
            }
            val activeLetter by remember(alphabetIndex, viewMode) {
                derivedStateOf { letterForIndex(alphabetIndex, activeFirstVis) }
            }
            AlphabetIndexBar(
                alphabetIndex = alphabetIndex,
                activeLetter = activeLetter,
                onLetterTouched = { idx, _ -> onJumpToIndex(idx) },
                onHoverCharChanged = { activeHoverChar = it },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 8.dp, bottom = 12.dp, end = 2.dp),
            )
        }

        activeHoverChar?.let { ch ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(96.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(colors.red),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = ch.toString(),
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun ScanningLibraryCard() {
    val colors = watermelon
    Box(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface.copy(alpha = 0.88f))
                .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            CircularProgressIndicator(color = colors.green, modifier = Modifier.size(34.dp), strokeWidth = 3.dp)
            Text(
                text = stringResource(R.string.scanning_library),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun EmptyConfiguredFolderCard(
    onRefresh: () -> Unit,
    onAddFolder: () -> Unit,
) {
    val colors = watermelon
    val rescanSrc = remember { MutableInteractionSource() }
    val addSrc = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surface.copy(alpha = 0.88f))
                .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                .padding(horizontal = 22.dp, vertical = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.empty_folder_title),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.empty_folder_desc),
                color = colors.text2,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .stormTvFocusRing(rescanSrc, RoundedCornerShape(12.dp))
                        .clickable(interactionSource = rescanSrc, indication = null, onClick = onRefresh)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.refresh_library),
                        color = Color(0xFF05060A),
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .stormTvFocusRing(addSrc, RoundedCornerShape(12.dp))
                        .clickable(interactionSource = addSrc, indication = null, onClick = onAddFolder)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.add_rom_folder),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
internal fun EmptyLibraryOnboarding(
    @Suppress("UNUSED_PARAMETER") isScanning: Boolean,
    onAddFolder: () -> Unit,
    onOpenSingleFile: () -> Unit,
    onOpenCatalog: () -> Unit,
    storageVolumes: List<StorageVolumeDescriptor> = emptyList(),
    onPickStorageVolume: (StorageVolumeDescriptor) -> Unit = {},
) {
    val colors = watermelon
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface.copy(alpha = 0.88f))
                .border(1.dp, colors.line, RoundedCornerShape(22.dp))
                .padding(horizontal = 22.dp, vertical = 26.dp),
        ) {
            WatermelonMark(height = 72.dp)
            Text(
                text = stringResource(R.string.empty_library_title),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.empty_library_desc),
                color = colors.text2,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            val addBtnFocus = remember { FocusRequester() }
            StormRequestInitialFocus(addBtnFocus)
            val addSrc = remember { MutableInteractionSource() }
            val singleSrc = remember { MutableInteractionSource() }
            val catSrc = remember { MutableInteractionSource() }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .focusRequester(addBtnFocus)
                        .stormTvFocusRing(addSrc, RoundedCornerShape(12.dp))
                        .clickable(interactionSource = addSrc, indication = null, onClick = onAddFolder)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        stringResource(R.string.add_rom_folder),
                        color = Color(0xFF05060A),
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .stormTvFocusRing(singleSrc, RoundedCornerShape(12.dp))
                        .clickable(interactionSource = singleSrc, indication = null, onClick = onOpenSingleFile)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        stringResource(R.string.open_rom_file),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.green.copy(alpha = 0.14f))
                    .border(1.dp, colors.green.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .stormTvFocusRing(catSrc, RoundedCornerShape(12.dp))
                    .clickable(interactionSource = catSrc, indication = null, onClick = onOpenCatalog)
                    .padding(horizontal = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = colors.green, modifier = Modifier.size(17.dp))
                    Text(
                        stringResource(R.string.sgw_open_catalog_cta),
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (storageVolumes.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    storageVolumes.forEach { vol ->
                        val volLabel = when (vol.kind) {
                            StorageVolumeKind.INTERNAL -> stringResource(R.string.storage_volume_internal)
                            StorageVolumeKind.MICRO_SD -> stringResource(R.string.storage_volume_microsd)
                            StorageVolumeKind.USB_OTG -> stringResource(R.string.storage_volume_usb)
                        }
                        val volSrc = remember { MutableInteractionSource() }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface2)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .stormTvFocusRing(volSrc, RoundedCornerShape(10.dp))
                                .clickable(interactionSource = volSrc, indication = null) { onPickStorageVolume(vol) }
                                .padding(horizontal = 10.dp),
                        ) {
                            Text(
                                volLabel,
                                color = colors.text2,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
