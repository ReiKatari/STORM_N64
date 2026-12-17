package com.stormn64.emulator.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.StormBoxArtAspectRatio
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import ru.stormgames.n64.NativeCore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

internal enum class PlayerStatsTab {
    OVERVIEW,
    ANALYTICS,
    BY_GAME,
}

@Composable
internal fun PlayerStatsDialog(
    roms: List<RomEntry>,
    boxArtMap: Map<String, String>,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val cfg = N64Prefs.coreConfigState.value
    val useHeaderTitle = cfg.romDisplayNameMode == 1
    var activeTab by remember { mutableStateOf(PlayerStatsTab.OVERVIEW) }

    val totalGames = roms.size
    val favoriteCount = roms.count { it.isFavorite }
    val playedGames = roms.count { it.totalPlaySeconds > 0L || it.lastPlayedEpochMs > 0L }
    val totalSeconds = roms.sumOf { it.totalPlaySeconds.coerceAtLeast(0L) }
    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val formattedPlayTime = formatPlayTime(totalSeconds, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
    val avgPlayedSeconds = if (playedGames > 0) totalSeconds / playedGames else 0L
    val formattedAvgTime = formatPlayTime(avgPlayedSeconds, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }

    val systemRows = listOf(
        Triple(stringResource(R.string.sgw_tab_n64), NativeCore.PLATFORM_N64, roms.filter { it.platform == NativeCore.PLATFORM_N64 }),
        Triple(stringResource(R.string.sgw_tab_n64dd), NativeCore.PLATFORM_N64DD, roms.filter { it.platform == NativeCore.PLATFORM_N64DD }),
        Triple(stringResource(R.string.sgw_tab_ique), NativeCore.PLATFORM_IQUE, roms.filter { it.platform == NativeCore.PLATFORM_IQUE }),
        Triple(stringResource(R.string.sgw_tab_aleck64), NativeCore.PLATFORM_ALECK64, roms.filter { it.platform == NativeCore.PLATFORM_ALECK64 }),
    )
    val sortedByPlayTime = remember(roms, useHeaderTitle) {
        roms.sortedWith(
            compareByDescending<RomEntry> { it.totalPlaySeconds }
                .thenByDescending { it.lastPlayedEpochMs }
                .thenBy { it.formattedTitle(useHeaderTitle).lowercase() },
        )
    }
    val topPlayedRoms = remember(sortedByPlayTime) {
        sortedByPlayTime.filter { it.totalPlaySeconds > 0L }.take(7)
    }
    val currentLocale = LocalLocale.current.platformLocale
    val dateFormat = remember(currentLocale) { SimpleDateFormat("dd.MM.yyyy HH:mm", currentLocale) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.menu_player_stats),
        subtitle = stringResource(R.string.library_games_count, totalGames),
        icon = Icons.Filled.BarChart,
        maxWidth = 840.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatsTabChip(
                label = stringResource(R.string.rom_details_overview_tab),
                selected = activeTab == PlayerStatsTab.OVERVIEW,
                onClick = { activeTab = PlayerStatsTab.OVERVIEW },
                modifier = Modifier.weight(1f),
            )
            StatsTabChip(
                label = stringResource(R.string.stats_tab_analytics),
                selected = activeTab == PlayerStatsTab.ANALYTICS,
                onClick = { activeTab = PlayerStatsTab.ANALYTICS },
                modifier = Modifier.weight(1f),
            )
            StatsTabChip(
                label = stringResource(R.string.stats_tab_by_game),
                selected = activeTab == PlayerStatsTab.BY_GAME,
                onClick = { activeTab = PlayerStatsTab.BY_GAME },
                modifier = Modifier.weight(1f),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeTab) {
                PlayerStatsTab.OVERVIEW -> PlayerStatsOverviewTab(
                    totalGames = totalGames,
                    formattedPlayTime = formattedPlayTime,
                    favoriteCount = favoriteCount,
                    playedGames = playedGames,
                    systemRows = systemRows,
                    hoursUnit = hoursUnit,
                    minutesUnit = minutesUnit,
                )
                PlayerStatsTab.ANALYTICS -> PlayerStatsAnalyticsTab(
                    roms = roms,
                    topPlayedRoms = topPlayedRoms,
                    systemRows = systemRows,
                    useHeaderTitle = useHeaderTitle,
                    hoursUnit = hoursUnit,
                    minutesUnit = minutesUnit,
                    formattedAvgTime = formattedAvgTime,
                    dateFormat = dateFormat,
                )
                PlayerStatsTab.BY_GAME -> PlayerStatsByGameTab(
                    sortedByPlayTime = sortedByPlayTime,
                    boxArtMap = boxArtMap,
                    useHeaderTitle = useHeaderTitle,
                    hoursUnit = hoursUnit,
                    minutesUnit = minutesUnit,
                    dateFormat = dateFormat,
                )
            }
        }
    }
}

@Composable
internal fun StatsTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val onAccent = if (colors.green.luminance() > 0.5f) Color(0xFF0A0A0F) else Color.White
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.green else colors.surface2)
            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) onAccent else colors.text2,
            fontFamily = SpaceGrotesk,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun StatsKpiTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    Column(
        modifier = modifier
            .height(86.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                color = colors.text3,
                fontFamily = WatermelonMono,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value,
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun PlayerStatsByGameTab(
    sortedByPlayTime: List<RomEntry>,
    boxArtMap: Map<String, String>,
    useHeaderTitle: Boolean,
    hoursUnit: String,
    minutesUnit: String,
    dateFormat: SimpleDateFormat,
) {
    val colors = watermelon
    val context = LocalContext.current
    if (sortedByPlayTime.isEmpty()) {
        Text(
            text = stringResource(R.string.no_roms_found),
            color = colors.text2,
            fontSize = 13.sp,
            modifier = Modifier.padding(12.dp),
        )
        return
    }
    val maxSec = sortedByPlayTime.maxOfOrNull { it.totalPlaySeconds.coerceAtLeast(0L) }?.coerceAtLeast(1L) ?: 1L
    sortedByPlayTime.forEachIndexed { index, rom ->
        val title = rom.formattedTitle(useHeaderTitle)
        val sec = rom.totalPlaySeconds.coerceAtLeast(0L)
        val pt = formatPlayTime(sec, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
        val shareFrac = if (sec > 0L) (sec.toFloat() / maxSec.toFloat()).coerceIn(0.04f, 1f) else 0f
        val rank = index + 1
        val rankColor = when (rank) {
            1 -> WatermelonColors.gold
            2 -> colors.green
            3 -> colors.red
            else -> colors.text3
        }
        val boxArtPath = boxArtMap[rom.uriString]
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(colors.surface2)
                .border(1.dp, colors.line, RoundedCornerShape(13.dp))
                .padding(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(rankColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "#$rank",
                    color = rankColor,
                    fontFamily = WatermelonMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .aspectRatio(StormBoxArtAspectRatio)
                    .clip(RoundedCornerShape(6.dp))
                    .background(remember(title) { fallbackGradient(title) }),
                contentAlignment = Alignment.Center,
            ) {
                if (!boxArtPath.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(File(boxArtPath)).size(160, 160).allowRgb565(true).build(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = rom.platformLabel,
                        color = Color.White,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = title,
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    PlatformBadge(platform = rom.platform, label = rom.platformLabel, fontSize = 8.sp)
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.5.dp)
                        .clip(RoundedCornerShape(2.5.dp))
                        .background(colors.surface3),
                ) {
                    if (shareFrac > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(shareFrac)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.5.dp))
                                .background(colors.green),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = pt,
                        color = colors.green,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (rom.lastPlayedEpochMs > 0L) dateFormat.format(Date(rom.lastPlayedEpochMs)) else stringResource(R.string.rom_info_never_played),
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                    )
                }
            }
        }
    }
}
