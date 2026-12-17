package com.stormn64.emulator.ui.ra

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.key
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RaAchievementBadge
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.data.RaUserProfile
import com.stormn64.emulator.ui.theme.DarkWatermelonColors
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.delay
import java.text.NumberFormat

data class RaMeasuredProgress(
    val value: Long,
    val target: Long,
    val formatted: String = "",
)

data class RaUnlockToastData(
    val achievement: RaAchievementBadge,
    val hardcore: Boolean,
    val key: Long = System.currentTimeMillis(),
)

data class RaActiveLeaderboardData(
    val id: Int,
    val title: String,
    val scoreText: String,
)


@Composable
internal fun RetroAchievementsProfileCard(
    profile: RaUserProfile,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(15.dp)
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    val avatarData = profile.avatarUrl.ifBlank {
        "https://media.retroachievements.org/UserPic/${profile.username}.png"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface2)
            .border(1.dp, WatermelonColors.gold.copy(alpha = 0.35f), shape),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(WatermelonColors.gold.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(avatarData)
                        .crossfade(true)
                        .build(),
                    contentDescription = profile.username,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(Modifier.padding(start = 13.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = WatermelonColors.gold,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = stringResource(R.string.ra_welcome_eyebrow),
                        color = WatermelonColors.gold,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(start = 5.dp),
                    )
                }
                Text(
                    text = profile.username,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    ScorePill(
                        text = "${stringResource(R.string.ra_mode_hardcore)} ${numberFormat.format(profile.points)}",
                        accent = WatermelonColors.gold,
                    )
                    Box(Modifier.padding(start = 6.dp)) {
                        ScorePill(
                            text = "${stringResource(R.string.ra_mode_casual)} ${numberFormat.format(profile.softcorePoints)}",
                            accent = colors.green,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorePill(text: String, accent: Color) {
    Text(
        text = text,
        color = accent,
        fontFamily = Manrope,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    )
}

@Composable
internal fun ConnectionDiagnosticRow(
    label: String,
    value: String,
    statusIcon: ImageVector,
    statusColor: Color,
) {
    val colors = watermelon
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = colors.text2,
                fontFamily = SpaceGrotesk,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = value,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}


@Composable
fun RaStartupSessionBanner(
    session: RaGameSession,
    hardcore: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = if (hardcore) WatermelonColors.gold else Color(0xFF38BDF8)
    val unlocked = if (hardcore) session.hardcoreUnlockedCount else session.unlockedCount
    val modeLabel = stringResource(if (hardcore) R.string.ra_banner_hardcore else R.string.ra_banner_casual)
    val isCompact = N64Prefs.getRaNotifStyle() == "compact"

    WatermelonRaCard(
        modifier = modifier,
        iconUrl = session.gameIconUrl,
        eyebrow = modeLabel.uppercase(),
        title = session.gameTitle,
        subtitle = "$unlocked / ${session.totalCount}",
        accent = accent,
        isCompact = isCompact,
    )
}

private enum class RaPopupStage {
    SHOW_ICON,
    SHOW_TITLE,
    SHOW_DESCRIPTION,
}

@Composable
fun RaUnlockToastCard(
    toast: RaUnlockToastData,
    modifier: Modifier = Modifier,
) {
    val colors = DarkWatermelonColors
    val ach = toast.achievement
    val isCompact = N64Prefs.getRaNotifStyle() == "compact"
    val badgeUrl = if (ach.badgeName.isNotBlank()) {
        "https://media.retroachievements.org/Badge/${ach.badgeName}.png"
    } else ""

    if (isCompact) {
        Box(
            modifier = modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .shadow(8.dp, RoundedCornerShape(10.dp))
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, WatermelonColors.gold.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(colors.greenDim)
                        .border(1.dp, colors.green, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (badgeUrl.isNotBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current).data(badgeUrl).crossfade(false).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(28.dp),
                        )
                    } else {
                        Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = WatermelonColors.gold, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    text = ach.title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp).weight(1f, fill = false),
                )
                Text(
                    text = "+${ach.points}",
                    color = WatermelonColors.gold,
                    fontFamily = WatermelonMono,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp, end = 2.dp),
                )
            }
        }
        return
    }

    var popupStage by remember(toast.key) { mutableStateOf(RaPopupStage.SHOW_ICON) }
    LaunchedEffect(toast.key) {
        delay(500)
        popupStage = RaPopupStage.SHOW_TITLE
        delay(2000)
        popupStage = RaPopupStage.SHOW_DESCRIPTION
    }

    Box(
        modifier = modifier
            .padding(16.dp)
            .shadow(12.dp, RoundedCornerShape(13.dp))
            .widthIn(max = 400.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surface2)
            .border(1.dp, WatermelonColors.gold.copy(alpha = 0.35f), RoundedCornerShape(13.dp)),
    ) {
        Row(
            modifier = Modifier.padding(8.dp).height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (badgeUrl.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(badgeUrl).crossfade(false).build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(42.dp),
                    )
                } else {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = WatermelonColors.gold, modifier = Modifier.size(22.dp))
                }
            }

            AnimatedContent(
                modifier = Modifier.fillMaxHeight(),
                targetState = popupStage,
                transitionSpec = {
                    if (targetState == RaPopupStage.SHOW_TITLE) {
                        expandHorizontally(expandFrom = Alignment.Start) togetherWith fadeOut()
                    } else {
                        slideInVertically { it } + fadeIn() togetherWith slideOutVertically { -it } + fadeOut()
                    }
                },
                label = "ra_popup_stage",
            ) { stage ->
                when (stage) {
                    RaPopupStage.SHOW_ICON -> {
                        Box(Modifier.fillMaxHeight())
                    }
                    RaPopupStage.SHOW_TITLE -> {
                        Column(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = stringResource(if (toast.hardcore) R.string.ra_unlock_hardcore else R.string.ra_unlock_casual).uppercase(),
                                color = WatermelonColors.gold,
                                fontFamily = WatermelonMono,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                                maxLines = 1,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = ach.title,
                                    color = colors.text,
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = "+${ach.points}",
                                    color = WatermelonColors.gold,
                                    fontFamily = WatermelonMono,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                    RaPopupStage.SHOW_DESCRIPTION -> {
                        Text(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp),
                            text = ach.description,
                            color = colors.text2,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RaChallengeOverlayStrip(
    primed: List<RaAchievementBadge>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        primed.take(4).forEach { ach ->
            val url = if (ach.badgeName.isNotBlank()) {
                "https://media.retroachievements.org/Badge/${ach.badgeName}.png"
            } else ""
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xE00B101C))
                    .border(1.5.dp, Color(0xFFFACC15), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (url.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(url).crossfade(true).build(),
                        contentDescription = ach.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(34.dp),
                    )
                } else {
                    Icon(Icons.Filled.Bolt, contentDescription = ach.title, tint = Color(0xFFFACC15), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun RaMeasuredPill(
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xE00A0E18))
            .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(14.dp))
        Text(
            text = text,
            color = Color.White,
            fontFamily = WatermelonMono,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun RaLeaderboardTrackerPill(
    lb: RaActiveLeaderboardData,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xE00A0E18))
            .border(1.dp, Color(0xFFFACC15), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Icon(Icons.Filled.Leaderboard, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(14.dp))
        Text(
            text = "${lb.title}: ${lb.scoreText}",
            color = Color(0xFFFACC15),
            fontFamily = WatermelonMono,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

