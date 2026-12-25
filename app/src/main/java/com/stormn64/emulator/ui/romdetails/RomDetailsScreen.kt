@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.ui.romdetails

import android.view.KeyEvent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.ui.common.StormBottomBackBar
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

enum class RomDetailsTab(val tabIndex: Int) {
    OVERVIEW(0),
    CONFIG(1),
    CHEATS(2),
    RETRO_ACHIEVEMENTS(3),
    OFFLINE_ACHIEVEMENTS(4),
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RomDetailsScreen(
    rom: RomEntry,
    boxArtPath: String?,
    hasCustomCover: Boolean,
    hasSaveFile: Boolean,
    installedMeta: SgwInstalledMeta?,
    initialTab: RomDetailsTab = RomDetailsTab.OVERVIEW,
    isRaLoggedIn: Boolean,
    raSession: RaGameSession?,
    raLoading: Boolean,
    onNavigateBack: () -> Unit,
    onLaunchRom: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSetCustomName: (String) -> Unit,
    onSetCoreOverride: (Int) -> Unit,
    onPickSoftPatch: () -> Unit,
    onClearSoftPatch: () -> Unit,
    onPickCustomCover: () -> Unit,
    onRefreshAutoCover: () -> Unit,
    onResetCustomCover: () -> Unit,
    onOpenFullScreenCover: () -> Unit,
    onSendSaveFile: () -> Unit,
    onImportSaveFile: () -> Unit,
    onResetPlayStats: () -> Unit,
    onOpenRaLogin: () -> Unit,
    onRetryRaLoad: () -> Unit,
) {
    val colors = watermelon
    val pagerState = rememberPagerState(
        initialPage = initialTab.tabIndex,
        pageCount = { RomDetailsTab.entries.size },
    )
    val focusRequester = remember { FocusRequester() }
    val pageFocusRequesters = remember { List(RomDetailsTab.entries.size) { FocusRequester() } }
    val coroutineScope = rememberCoroutineScope()

    val navigateToTab = remember(coroutineScope, pagerState) {
        { tab: RomDetailsTab ->
            coroutineScope.launch {
                pagerState.animateScrollToPage(tab.tabIndex)
                runCatching { pageFocusRequesters[tab.tabIndex].requestFocus() }
            }
            Unit
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp

    val keyHandlingModifier = Modifier.onPreviewKeyEvent {
        if (it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
            when (it.key) {
                Key.ButtonL1 -> {
                    if (pagerState.currentPage > 0) {
                        navigateToTab(RomDetailsTab.entries[pagerState.currentPage - 1])
                        return@onPreviewKeyEvent true
                    }
                }
                Key.ButtonR1 -> {
                    if (pagerState.currentPage < RomDetailsTab.entries.lastIndex) {
                        navigateToTab(RomDetailsTab.entries[pagerState.currentPage + 1])
                        return@onPreviewKeyEvent true
                    }
                }
                Key.ButtonStart -> {
                    onLaunchRom()
                    return@onPreviewKeyEvent true
                }
            }
        }
        false
    }

    val currentTab = RomDetailsTab.entries[pagerState.currentPage]

    Surface(color = colors.bg, modifier = Modifier.fillMaxSize().then(keyHandlingModifier)) {
        Column(modifier = Modifier.fillMaxSize()) {
            RomDetailsCompactTopBar(
                rom = rom,
                boxArtPath = boxArtPath,
                showQuickLaunch = currentTab != RomDetailsTab.OVERVIEW,
                isFavorite = rom.isFavorite,
                onToggleFavorite = onToggleFavorite,
                onLaunchRom = onLaunchRom,
                onOpenCover = onOpenFullScreenCover,
            )

            RomDetailsTabRow(
                currentTab = currentTab,
                onTabClicked = navigateToTab,
                modifier = Modifier.stormHorizontalSafePadding(),
            )

            HorizontalPager(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .stormHorizontalSafePadding(),
                state = pagerState,
                userScrollEnabled = false,
            ) { pageIndex ->
                val pageFocusRequester = pageFocusRequesters[pageIndex]
                when (pageIndex) {
                    RomDetailsTab.OVERVIEW.tabIndex -> RomOverviewTab(
                        rom = rom,
                        boxArtPath = boxArtPath,
                        installedMeta = installedMeta,
                        hasSaveFile = hasSaveFile,
                        isLandscape = isLandscape,
                        initialFocusRequester = focusRequester,
                        onLaunchRom = onLaunchRom,
                        onToggleFavorite = onToggleFavorite,
                        onSendSaveFile = onSendSaveFile,
                        onImportSaveFile = onImportSaveFile,
                        onOpenCover = onOpenFullScreenCover,
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(pageFocusRequester),
                    )
                    RomDetailsTab.CONFIG.tabIndex -> RomConfigTab(
                        rom = rom,
                        hasCustomCover = hasCustomCover,
                        hasSaveFile = hasSaveFile,
                        onToggleFavorite = onToggleFavorite,
                        onSetCustomName = onSetCustomName,
                        onSetCoreOverride = onSetCoreOverride,
                        onPickSoftPatch = onPickSoftPatch,
                        onClearSoftPatch = onClearSoftPatch,
                        onPickCustomCover = onPickCustomCover,
                        onRefreshAutoCover = onRefreshAutoCover,
                        onResetCustomCover = onResetCustomCover,
                        onSendSaveFile = onSendSaveFile,
                        onImportSaveFile = onImportSaveFile,
                        onResetPlayStats = onResetPlayStats,
                        onOpenCheatsTab = { navigateToTab(RomDetailsTab.CHEATS) },
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(pageFocusRequester),
                    )
                    RomDetailsTab.CHEATS.tabIndex -> RomCheatsTab(
                        rom = rom,
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(pageFocusRequester),
                    )
                    RomDetailsTab.RETRO_ACHIEVEMENTS.tabIndex -> RomRetroAchievementsTab(
                        isLoggedIn = isRaLoggedIn,
                        isLoading = raLoading,
                        session = raSession,
                        onOpenLogin = onOpenRaLogin,
                        onRetry = onRetryRaLoad,
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(pageFocusRequester),
                    )
                    RomDetailsTab.OFFLINE_ACHIEVEMENTS.tabIndex -> RomOfflineAchievementsTab(
                        isRaLoggedIn = isRaLoggedIn,
                        hasCachedAchievements = raSession != null && raSession.achievements.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(pageFocusRequester),
                    )
                }
            }

            StormBottomBackBar(onBack = onNavigateBack, showDivider = true)
        }

        LaunchedEffect(focusRequester) {
            runCatching { focusRequester.requestFocus() }
        }
    }
}

@Composable
private fun RomDetailsTabRow(
    currentTab: RomDetailsTab,
    onTabClicked: (RomDetailsTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val tabs: List<Triple<RomDetailsTab, ImageVector, Int>> = listOf(
        Triple(RomDetailsTab.OVERVIEW, Icons.Filled.Info, R.string.rom_details_overview_tab),
        Triple(RomDetailsTab.CONFIG, Icons.Filled.Tune, R.string.rom_details_configuration_tab),
        Triple(RomDetailsTab.CHEATS, Icons.Filled.SportsEsports, R.string.rom_details_cheats_tab),
        Triple(RomDetailsTab.RETRO_ACHIEVEMENTS, Icons.Filled.EmojiEvents, R.string.rom_details_ra_tab),
        Triple(RomDetailsTab.OFFLINE_ACHIEVEMENTS, Icons.Filled.Star, R.string.rom_details_offline_achievements_tab),
    )

    Column(modifier = modifier.fillMaxWidth().background(colors.bg)) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEach { (tab, icon, labelRes) ->
                val selected = tab == currentTab
                val tabInteraction = remember(tab) { MutableInteractionSource() }
                val isFocused by tabInteraction.collectIsFocusedAsState()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when {
                                selected -> colors.green.copy(alpha = 0.22f)
                                isFocused -> colors.surface2
                                else -> colors.surface.copy(alpha = 0.7f)
                            },
                        )
                        .border(
                            width = if (selected || isFocused) 1.dp else 0.5.dp,
                            color = when {
                                selected -> colors.green
                                isFocused -> colors.green.copy(alpha = 0.5f)
                                else -> colors.line
                            },
                            shape = RoundedCornerShape(10.dp),
                        )
                        .focusable(interactionSource = tabInteraction)
                        .clickable(interactionSource = tabInteraction, indication = null) { onTabClicked(tab) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) colors.green else if (isFocused) colors.text else colors.text3,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(labelRes),
                        color = if (selected) colors.green else if (isFocused) colors.text else colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}
