package com.stormn64.emulator.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.platformCoverPillColor
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.text.SimpleDateFormat
import java.util.Date

@Composable
internal fun PlayerStatsOverviewTab(
    totalGames: Int,
    formattedPlayTime: String,
    favoriteCount: Int,
    playedGames: Int,
    systemRows: List<Triple<String, Int, List<RomEntry>>>,
    hoursUnit: String,
    minutesUnit: String,
) {
    val colors = watermelon
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatsKpiTile(
            icon = Icons.Filled.SportsEsports,
            label = stringResource(R.string.stats_total_games),
            value = totalGames.toString(),
            accent = colors.green,
            modifier = Modifier.weight(1f),
        )
        StatsKpiTile(
            icon = Icons.Filled.Schedule,
            label = stringResource(R.string.stats_total_playtime),
            value = formattedPlayTime,
            accent = colors.red,
            modifier = Modifier.weight(1f),
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatsKpiTile(
            icon = Icons.Filled.Star,
            label = stringResource(R.string.stats_favorites),
            value = favoriteCount.toString(),
            accent = WatermelonColors.favoriteStar,
            modifier = Modifier.weight(1f),
        )
        StatsKpiTile(
            icon = Icons.Filled.PlayArrow,
            label = stringResource(R.string.stats_played_games),
            value = "$playedGames / $totalGames",
            accent = colors.green,
            modifier = Modifier.weight(1f),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.stats_systems),
            color = colors.green,
            fontFamily = SpaceGrotesk,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
        )
        val maxCount = systemRows.maxOfOrNull { it.third.size }?.coerceAtLeast(1) ?: 1
        systemRows.forEach { (label, platform, list) ->
            val pillColor = platformCoverPillColor(platform)
            val sysSec = list.sumOf { it.totalPlaySeconds.coerceAtLeast(0L) }
            val sysPt = formatPlayTime(sysSec, hoursUnit, minutesUnit)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = label,
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (sysPt.isNotBlank()) "${list.size} · $sysPt" else "${list.size}",
                        color = colors.text2,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.surface3),
                ) {
                    val frac = if (list.isEmpty()) 0f else (list.size.toFloat() / maxCount.toFloat()).coerceIn(0.05f, 1f)
                    if (frac > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(pillColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlayerStatsAnalyticsTab(
    roms: List<RomEntry>,
    topPlayedRoms: List<RomEntry>,
    systemRows: List<Triple<String, Int, List<RomEntry>>>,
    useHeaderTitle: Boolean,
    hoursUnit: String,
    minutesUnit: String,
    formattedAvgTime: String,
    dateFormat: SimpleDateFormat,
) {
    val colors = watermelon
    val chartItems = if (topPlayedRoms.isNotEmpty()) {
        topPlayedRoms.map { rom ->
            rom.formattedTitle(useHeaderTitle) to rom.totalPlaySeconds.coerceAtLeast(0L)
        }
    } else {
        systemRows.map { (label, _, list) ->
            label to list.size.toLong()
        }
    }
    val chartIsPlaytime = topPlayedRoms.isNotEmpty()
    val maxBarVal = (chartItems.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
    var selectedBarIdx by remember(chartItems) { mutableIntStateOf(-1) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.BarChart,
                contentDescription = null,
                tint = colors.green,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(if (chartIsPlaytime) R.string.stats_most_played else R.string.stats_systems),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        if (selectedBarIdx in chartItems.indices) {
            Spacer(Modifier.height(8.dp))
            val (selName, selVal) = chartItems[selectedBarIdx]
            val selFormatted = if (chartIsPlaytime) {
                formatPlayTime(selVal, hoursUnit, minutesUnit).ifBlank { "0$minutesUnit" }
            } else {
                stringResource(R.string.library_games_count, selVal.toInt())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selName,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = selFormatted,
                    color = colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        val barColor = colors.green
        val gridLineColor = colors.line.copy(alpha = 0.45f)
        val emptyBarColor = colors.surface3
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .pointerInput(chartItems) {
                    detectTapGestures { offset ->
                        if (chartItems.isNotEmpty()) {
                            val stepX = size.width.toFloat() / chartItems.size.toFloat()
                            val idx = (offset.x / stepX).toInt().coerceIn(0, chartItems.size - 1)
                            selectedBarIdx = if (selectedBarIdx == idx) -1 else idx
                        }
                    }
                },
        ) {
            val topPad = 8.dp.toPx()
            val bottomPad = 8.dp.toPx()
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            for (step in 0..3) {
                val y = topPad + (chartH * step / 3f)
                drawLine(
                    color = gridLineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            if (chartItems.isEmpty()) return@Canvas
            val stepX = size.width / chartItems.size.toFloat()
            val barW = (stepX * 0.58f).coerceIn(8.dp.toPx(), 30.dp.toPx())
            chartItems.forEachIndexed { i, (_, rawVal) ->
                val cx = (i + 0.5f) * stepX
                val ratio = (rawVal.toFloat() / maxBarVal.toFloat()).coerceIn(0.05f, 1f)
                val barH = ratio * chartH
                val top = size.height - bottomPad - barH
                val isSel = i == selectedBarIdx
                val brush = if (rawVal > 0L) {
                    Brush.verticalGradient(
                        listOf(barColor, barColor.copy(alpha = if (isSel) 0.95f else 0.45f)),
                        startY = top,
                        endY = size.height - bottomPad,
                    )
                } else {
                    Brush.verticalGradient(listOf(emptyBarColor, emptyBarColor))
                }
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(cx - barW / 2f, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
                if (isSel) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(cx - barW / 2f - 1.dp.toPx(), top - 1.dp.toPx()),
                        size = Size(barW + 2.dp.toPx(), barH + 2.dp.toPx()),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            chartItems.forEach { (label, _) ->
                Text(
                    text = label.take(6),
                    color = colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 8.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    val topRom = topPlayedRoms.firstOrNull()
    val recentRom = roms.filter { it.lastPlayedEpochMs > 0L }.maxByOrNull { it.lastPlayedEpochMs }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TechInfoRow(
            label = stringResource(R.string.stats_most_played),
            value = if (topRom != null) {
                "${topRom.formattedTitle(useHeaderTitle)} (${formatPlayTime(topRom.totalPlaySeconds, hoursUnit, minutesUnit)})"
            } else {
                stringResource(R.string.stats_no_playtime_yet)
            },
        )
        TechInfoRow(
            label = stringResource(R.string.stats_recently_played),
            value = if (recentRom != null) {
                "${recentRom.formattedTitle(useHeaderTitle)} (${dateFormat.format(Date(recentRom.lastPlayedEpochMs))})"
            } else {
                stringResource(R.string.rom_info_never_played)
            },
        )
        TechInfoRow(
            label = stringResource(R.string.stats_avg_playtime),
            value = formattedAvgTime,
            isMono = true,
        )
    }
}
