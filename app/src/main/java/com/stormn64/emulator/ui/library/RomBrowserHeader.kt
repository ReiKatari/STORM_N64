package com.stormn64.emulator.ui.library

import com.stormn64.emulator.ui.common.StormModalDialog
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SortByAlpha
import com.stormn64.emulator.ui.common.StormDropdownEntry
import com.stormn64.emulator.ui.common.StormIconDropdown
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.TextButton
import android.os.Process
import android.app.Activity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.model.RomSortMode
import com.stormn64.emulator.model.RomViewMode
import com.stormn64.emulator.ui.common.StormPopupImmersiveEffect
import com.stormn64.emulator.ui.common.WatermelonMark
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon

@Composable
internal fun WatermelonLibraryHeader(
    searchOpen: Boolean,
    searchQuery: String,
    sgwUpdateCount: Int,
    @Suppress("UNUSED_PARAMETER") hasAppUpdate: Boolean,
    hasNearbyRooms: Boolean = false,
    onSearchOpenChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenSingleRom: () -> Unit,
    onRefresh: () -> Unit,
    onCheckUpdates: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenAppUpdateDialog: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSgwStore: (Boolean) -> Unit,
    onOpenMultiplayer: () -> Unit,
    onLaunchRandomRom: () -> Unit,
    onShowPlayerStats: () -> Unit,
    onReportProblem: () -> Unit,
    transparentBg: Boolean = false,
) {
    val colors = watermelon
    var overflowOpen by remember { mutableStateOf(false) }
    var showFullExitConfirm by remember { mutableStateOf(false) }
    val hostActivity = LocalContext.current as? Activity
    val searchFocusRequester = remember { FocusRequester() }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val compactBar = screenWidthDp < 400
    val ultraCompactBar = screenWidthDp < 350
    val barBtnSize = when {
        ultraCompactBar -> 34.dp
        compactBar -> 36.dp
        else -> 40.dp
    }
    val barOverflowBtnSize = if (compactBar) 34.dp else 36.dp
    val barIconSize = if (compactBar) 18.dp else 19.dp
    val barLogoHeight = when {
        ultraCompactBar -> 18.dp
        compactBar -> 20.dp
        else -> 22.dp
    }
    val barTitleSize = when {
        ultraCompactBar -> 14.sp
        compactBar -> 15.sp
        else -> 15.5.sp
    }

    BackHandler(enabled = searchOpen) {
        onSearchOpenChange(false)
    }

    Column(modifier = Modifier.fillMaxWidth().background(if (transparentBg) Color.Transparent else colors.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (searchOpen) {
                Box(
                    modifier = Modifier.size(34.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = colors.text2,
                        modifier = Modifier.size(19.dp),
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = colors.text, fontSize = 15.sp),
                    cursorBrush = SolidColor(colors.red),
                    decorationBox = { innerTextField ->
                        Box {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.hint_search_roms),
                                    color = colors.text3,
                                    fontSize = 15.sp,
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .focusRequester(searchFocusRequester),
                )
                LaunchedEffect(Unit) {
                    runCatching { searchFocusRequester.requestFocus() }
                }
                val searchCloseSrc = remember { MutableInteractionSource() }
                IconButton(
                    onClick = {
                        if (searchQuery.isNotEmpty()) {
                            onSearchQueryChange("")
                        } else {
                            onSearchOpenChange(false)
                        }
                    },
                    interactionSource = searchCloseSrc,
                    modifier = Modifier.size(36.dp).stormTvFocusRing(searchCloseSrc, CircleShape),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = colors.text2,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = if (compactBar) 2.dp else 4.dp),
                ) {
                    WatermelonMark(height = barLogoHeight)
                    Spacer(Modifier.width(if (compactBar) 5.dp else 7.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = colors.text, fontWeight = FontWeight.Bold)) {
                                append("STORM ")
                            }
                            withStyle(SpanStyle(color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)) {
                                append("N64")
                            }
                        },
                        fontFamily = SpaceGrotesk,
                        fontSize = barTitleSize,
                        letterSpacing = (-0.3).sp,
                        softWrap = false,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                val mpSrc = remember { MutableInteractionSource() }
                Box(modifier = Modifier.size(barBtnSize), contentAlignment = Alignment.Center) {
                    IconButton(
                        onClick = onOpenMultiplayer,
                        interactionSource = mpSrc,
                        modifier = Modifier.size(barBtnSize).stormTvFocusRing(mpSrc, CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = stringResource(R.string.set_multiplayer_title),
                            tint = if (hasNearbyRooms) colors.green else colors.text2,
                            modifier = Modifier.size(if (compactBar) 19.dp else 20.dp),
                        )
                    }
                    if (hasNearbyRooms) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 5.dp),
                        ) {
                            Pulse()
                        }
                    }
                }

                val sgwSrc = remember { MutableInteractionSource() }
                Box(modifier = Modifier.size(barBtnSize), contentAlignment = Alignment.Center) {
                    IconButton(
                        onClick = { onOpenSgwStore(sgwUpdateCount > 0) },
                        interactionSource = sgwSrc,
                        modifier = Modifier.size(barBtnSize).stormTvFocusRing(sgwSrc, CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDownload,
                            contentDescription = stringResource(R.string.sgw_store_title),
                            tint = if (sgwUpdateCount > 0) colors.green else colors.text2,
                            modifier = Modifier.size(barIconSize),
                        )
                    }
                    if (sgwUpdateCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 3.dp)
                                .clip(CircleShape)
                                .background(colors.red)
                                .padding(horizontal = 4.dp, vertical = 0.5.dp),
                        ) {
                            Text(
                                text = sgwUpdateCount.coerceAtMost(99).toString(),
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                val searchBtnSrc = remember { MutableInteractionSource() }
                IconButton(
                    onClick = { onSearchOpenChange(true) },
                    interactionSource = searchBtnSrc,
                    modifier = Modifier.size(barBtnSize).stormTvFocusRing(searchBtnSrc, CircleShape),
                ) {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = stringResource(R.string.hint_search_roms),
                        tint = colors.text2,
                        modifier = Modifier.size(barIconSize),
                    )
                }

                val overflowBtnSrc = remember { MutableInteractionSource() }
                Box {
                    IconButton(
                        onClick = { overflowOpen = true },
                        interactionSource = overflowBtnSrc,
                        modifier = Modifier.size(barOverflowBtnSize).stormTvFocusRing(overflowBtnSrc, CircleShape),
                    ) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.more_options),
                            tint = colors.text2,
                            modifier = Modifier.size(barIconSize),
                        )
                    }
                    DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                        StormPopupImmersiveEffect()
                        DropdownMenuItem(onClick = { overflowOpen = false; onOpenSingleRom() }) {
                            Text(stringResource(R.string.open_rom_file))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onLaunchRandomRom() }) {
                            Text(stringResource(R.string.menu_random_rom))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onRefresh() }) {
                            Text(stringResource(R.string.refresh_library))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onCheckUpdates() }) {
                            Text(stringResource(R.string.check_updates))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onOpenSgwStore(false) }) {
                            Text(stringResource(R.string.sgw_store_title))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onShowPlayerStats() }) {
                            Text(stringResource(R.string.menu_player_stats))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; onReportProblem() }) {
                            Text(stringResource(R.string.menu_report_problem))
                        }
                        DropdownMenuItem(onClick = { overflowOpen = false; showFullExitConfirm = true }) {
                            Text(stringResource(R.string.pause_exit), color = colors.red)
                        }
                    }
                }

                val settingsBtnSrc = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onOpenSettings,
                    interactionSource = settingsBtnSrc,
                    modifier = Modifier.size(barBtnSize).stormTvFocusRing(settingsBtnSrc, CircleShape),
                ) {
                    Icon(
                        Icons.Filled.Tune,
                        contentDescription = stringResource(R.string.settings),
                        tint = colors.text2,
                        modifier = Modifier.size(barIconSize),
                    )
                }

                val tvContext = LocalContext.current
                val isTvDevice = remember(tvContext) { com.stormn64.emulator.ui.common.StormTvMode.isTv(tvContext) }
                if (isTvDevice) {
                    val exitBtnSrc = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = { showFullExitConfirm = true },
                        interactionSource = exitBtnSrc,
                        modifier = Modifier.size(barBtnSize).stormTvFocusRing(exitBtnSrc, CircleShape),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = stringResource(R.string.pause_exit),
                            tint = colors.red,
                            modifier = Modifier.size(barIconSize),
                        )
                    }
                }
                if (showFullExitConfirm) {
                    StormModalDialog(onDismissRequest = { showFullExitConfirm = false }, maxWidth = 380.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.line, RoundedCornerShape(18.dp))
                                .padding(20.dp),
                        ) {
                            Text(stringResource(R.string.pause_exit), color = colors.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.pause_exit) + "?", color = colors.text2, fontSize = 14.sp)
                            Spacer(Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                val noSrc = remember { MutableInteractionSource() }
                                TextButton(onClick = { showFullExitConfirm = false }, interactionSource = noSrc, modifier = Modifier.stormTvFocusRing(noSrc, RoundedCornerShape(10.dp))) {
                                    Text(stringResource(R.string.cancel), color = colors.text)
                                }
                                val yesSrc = remember { MutableInteractionSource() }
                                TextButton(onClick = { showFullExitConfirm = false; hostActivity?.finishAffinity(); Process.killProcess(Process.myPid()) }, interactionSource = yesSrc, modifier = Modifier.stormTvFocusRing(yesSrc, RoundedCornerShape(10.dp))) {
                                    Text(stringResource(R.string.pause_exit), color = colors.red, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

@Composable
internal fun LibrarySectionHeader(
    title: String,
    inFolder: Boolean = false,
    onNavigateUp: () -> Unit = {},
    sortMode: RomSortMode,
    sortAscending: Boolean,
    gamesCount: Int,
    viewMode: RomViewMode,
    onToggleViewMode: () -> Unit,
    onSortSelected: (RomSortMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (inFolder) {
            val folderUpSrc = remember { MutableInteractionSource() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(max = 148.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .stormTvFocusRing(folderUpSrc, RoundedCornerShape(8.dp))
                    .clickable(interactionSource = folderUpSrc, indication = null, onClick = onNavigateUp),
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowUpward,
                    contentDescription = stringResource(R.string.rom_browser_navigate_up),
                    tint = colors.text2,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Text(
                text = stringResource(R.string.library_sort_label),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 104.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        val arrow = if (sortAscending) " ↑" else " ↓"
        val sortOptions = listOf(
            StormDropdownEntry(
                key = RomSortMode.TITLE,
                label = "A-Z" + if (sortMode == RomSortMode.TITLE) arrow else "",
                iconRes = R.drawable.ic_sort_az,
            ),
            StormDropdownEntry(
                key = RomSortMode.RECENT,
                label = stringResource(R.string.library_sort_recent_chip) + if (sortMode == RomSortMode.RECENT) arrow else "",
                iconRes = R.drawable.ic_sort_recent,
            ),
            StormDropdownEntry(
                key = RomSortMode.PLAY_TIME,
                label = stringResource(R.string.library_sort_most_played_chip) + if (sortMode == RomSortMode.PLAY_TIME) arrow else "",
                iconRes = R.drawable.ic_sort_most_played,
            ),
            StormDropdownEntry(
                key = RomSortMode.PLATFORM,
                label = stringResource(R.string.library_sort_platform_chip) + if (sortMode == RomSortMode.PLATFORM) arrow else "",
                iconRes = R.drawable.ic_sort_platform,
            ),
        )
        StormIconDropdown(
            selectedKey = sortMode,
            options = sortOptions,
            onSelect = onSortSelected,
            modifier = Modifier.weight(1f),
            accentColor = colors.green,
            pillHeight = 32.dp,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.rom_games_count, gamesCount),
            color = colors.text3,
            fontFamily = WatermelonMono,
            fontSize = 10.sp,
            maxLines = 1,
        )
        Spacer(Modifier.width(4.dp))
        val viewToggleSrc = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                .stormTvFocusRing(viewToggleSrc, RoundedCornerShape(8.dp))
                .clickable(interactionSource = viewToggleSrc, indication = null, onClick = onToggleViewMode),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (viewMode == RomViewMode.GRID) Icons.Filled.ViewList else Icons.Filled.GridView,
                contentDescription = stringResource(R.string.rom_view_toggle),
                tint = colors.green,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}
