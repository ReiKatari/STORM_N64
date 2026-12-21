@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.ui.ra

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormn64.emulator.R
import com.stormn64.emulator.data.RaAchievementBadge
import com.stormn64.emulator.ui.common.GamepadHint
import com.stormn64.emulator.ui.common.GamepadHintsFooter
import com.stormn64.emulator.ui.theme.DarkWatermelonColors
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import androidx.compose.foundation.LocalIndication
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

internal enum class RaTypeFilter(val labelRes: Int) {
    ALL(R.string.ra_tab_all),
    CORE(R.string.ra_filter_core),
    LEADERBOARDS(R.string.ra_tab_leaderboards),
    UNOFFICIAL(R.string.rom_ra_type_unofficial),
}

internal enum class RaStateFilter(val labelRes: Int) {
    ALL(R.string.ra_tab_all),
    UNLOCKED(R.string.ra_tab_unlocked),
    LOCKED(R.string.ra_tab_locked),
}


@Composable
internal fun BucketLabel(text: String) {
    val colors = watermelon
    Text(
        text = text.uppercase(),
        color = colors.text3,
        fontFamily = WatermelonMono,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, top = 15.dp, bottom = 8.dp),
    )
}

@Composable
internal fun <T> ConsoleChipRow(
    options: List<T>,
    selected: T,
    onSelected: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Text(
                text = label(option),
                color = if (isSelected) Color.White else colors.text3,
                fontFamily = WatermelonMono,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (isSelected) colors.red else colors.surface2)
                    .let { m -> val s = remember(option) { MutableInteractionSource() }; m.stormTvFocusRing(s, RoundedCornerShape(7.dp)).clickable(interactionSource = s, indication = LocalIndication.current) { onSelected(option) } }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
internal fun MissableToggleChip(active: Boolean, onToggle: () -> Unit) {
    val colors = watermelon
    val gold = Color(0xFFFACC15)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (active) gold else colors.surface2)
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = if (active) Color.Black else gold,
            modifier = Modifier.size(11.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.ra_tab_missable),
            color = if (active) Color.Black else colors.text3,
            fontFamily = WatermelonMono,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun WatermelonAchievementCard(
    achievement: RaAchievementBadge,
    measured: RaMeasuredProgress? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val unlocked = achievement.unlocked || achievement.unlockedCasual || achievement.unlockedHardcore
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(13.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(if (isFocused) colors.surface3 else colors.surface2)
            .let { if (isFocused) it.border(2.dp, colors.red, shape) else it }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
    ) {
        AchievementBadgeBox(
            badgeUrl = achievement.badgeUrl,
            unlocked = unlocked,
            size = 42.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = achievement.title,
                    color = if (unlocked) colors.text else colors.text2,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (achievement.isUnofficial) {
                    Spacer(Modifier.width(8.dp))
                    UnofficialBadge()
                }
                if (achievement.type.equals("missable", ignoreCase = true)) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = stringResource(R.string.ra_tab_missable),
                        tint = WatermelonColors.gold,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Text(
                text = achievement.description,
                color = colors.text3,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (!unlocked && measured != null && measured.target > 0L) {
                val frac = (measured.value.toFloat() / measured.target.toFloat()).coerceIn(0f, 1f)
                val progressText = measured.formatted.ifBlank { "${measured.value}/${measured.target}" }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.surface3),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(colors.green),
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = progressText,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = achievement.points.toString(),
            color = WatermelonColors.gold,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun UnofficialBadge() {
    Text(
        text = stringResource(R.string.ra_unofficial_short).uppercase(),
        color = WatermelonColors.gold,
        fontFamily = WatermelonMono,
        fontSize = 7.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        modifier = Modifier
            .border(1.dp, WatermelonColors.gold, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun AchievementBadgeBox(
    badgeUrl: String,
    unlocked: Boolean,
    size: Dp,
) {
    val colors = watermelon
    val shape = RoundedCornerShape((size.value * 0.24f).dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(colors.surface3)
            .border(1.dp, colors.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (badgeUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(badgeUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = if (unlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                contentDescription = null,
                tint = if (unlocked) WatermelonColors.gold else colors.text3,
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

@Composable
fun AchievementDetailOverlay(
    achievement: RaAchievementBadge,
    measured: RaMeasuredProgress? = null,
    onClose: () -> Unit,
) {
    val colors = watermelon
    val unlocked = achievement.unlocked || achievement.unlockedCasual || achievement.unlockedHardcore

    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6080709))
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && (event.key == Key.ButtonB || event.key == Key.Back)) {
                    onClose()
                    true
                } else {
                    false
                }
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 400.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(18.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 22.dp, vertical = 22.dp),
        ) {
            AchievementBadgeBox(
                badgeUrl = achievement.badgeUrl,
                unlocked = unlocked,
                size = 84.dp,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = achievement.title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (achievement.isUnofficial) {
                    Spacer(Modifier.width(8.dp))
                    UnofficialBadge()
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val statusText = stringResource(if (unlocked) R.string.ra_tab_unlocked else R.string.ra_tab_locked)
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (unlocked) colors.green else colors.text3),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = statusText.uppercase(),
                    color = if (unlocked) colors.green else colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "- ${achievement.points}",
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.ra_points).uppercase(),
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 8.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = achievement.description,
                color = colors.text2,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                textAlign = TextAlign.Center,
            )
            if (!unlocked && measured != null && measured.target > 0L) {
                val frac = (measured.value.toFloat() / measured.target.toFloat()).coerceIn(0f, 1f)
                val progressText = measured.formatted.ifBlank { "${measured.value}/${measured.target}" }
                Spacer(Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.surface2),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.green),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = progressText,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                    )
                }
            }
            if (achievement.type.equals("missable", ignoreCase = true)) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = WatermelonColors.gold,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ra_tab_missable),
                        color = colors.text3,
                        fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            GamepadHintsFooter(
                hints = listOf(GamepadHint("B", stringResource(R.string.back))),
                showTopBorder = false,
            )
        }
    }
}


@Composable
fun WatermelonRaCard(
    modifier: Modifier = Modifier,
    iconUrl: String?,
    iconShape: Shape = RoundedCornerShape(10.dp),
    eyebrowIcon: ImageVector = Icons.Filled.EmojiEvents,
    eyebrow: String,
    title: String,
    subtitle: String = "",
    subtitleMaxLines: Int = 1,
    accent: Color = WatermelonColors.gold,
    isCompact: Boolean = false,
) {
    val colors = DarkWatermelonColors
    if (isCompact) {
        val compactShape = RoundedCornerShape(10.dp)
        Box(
            modifier = modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = 320.dp)
                .shadow(8.dp, compactShape)
                .clip(compactShape)
                .background(colors.surface2)
                .border(1.dp, accent.copy(alpha = 0.35f), compactShape),
        ) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (iconUrl.isNullOrBlank()) {
                    Box(
                        modifier = Modifier.size(30.dp).clip(iconShape).background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(eyebrowIcon, null, tint = accent, modifier = Modifier.size(17.dp))
                    }
                } else {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(iconUrl)
                            .crossfade(false)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(30.dp).clip(iconShape),
                    )
                }

                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp, end = 4.dp),
                )
            }
        }
        return
    }
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = modifier
            .padding(12.dp)
            .widthIn(max = 400.dp)
            .shadow(10.dp, shape)
            .clip(shape)
            .background(colors.surface2)
            .border(1.dp, accent.copy(alpha = 0.35f), shape),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (iconUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier.size(48.dp).clip(iconShape).background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(eyebrowIcon, null, tint = accent, modifier = Modifier.size(26.dp))
                }
            } else {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(iconUrl)
                        .crossfade(false)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(iconShape),
                )
            }

            Column(Modifier.padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(eyebrowIcon, null, tint = accent, modifier = Modifier.size(12.dp))
                    Text(
                        text = eyebrow,
                        color = accent,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(start = 5.dp),
                    )
                }
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.text2,
                        fontFamily = Manrope,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        maxLines = subtitleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

