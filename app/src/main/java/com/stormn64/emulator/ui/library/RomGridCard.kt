package com.stormn64.emulator.ui.library

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.RomModTagExtractor
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.sgw.SgwUpdateCandidate
import com.stormn64.emulator.sgw.SgwUpdateReason
import com.stormn64.emulator.sgw.SgwVersionMatcher
import com.stormn64.emulator.ui.common.StormBoxArtAspectRatio
import com.stormn64.emulator.ui.common.StormCoverModPill
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.io.File
import java.util.Locale

fun resolveRomRegionBadge(rom: RomEntry): Pair<String, String> {
    val regions = SgwVersionMatcher.extractRegionsFromRom(rom.gameCode, rom.fileName, rom.displayTitle)
    val candidate = regions.firstOrNull() ?: rom.region
    return mapRegionToFlagAndCode(candidate)
}

private fun mapRegionToFlagAndCode(region: String): Pair<String, String> {
    return when (region.trim().uppercase(Locale.ROOT)) {
        "US", "USA" -> "🇺🇸" to "USA"
        "EU", "EUR", "EUROPE" -> "🇪🇺" to "EUR"
        "JP", "JPN", "JAPAN" -> "🇯🇵" to "JPN"
        "RU", "RUS", "RUSSIA" -> "🇷🇺" to "RUS"
        "AU", "AUS", "AUSTRALIA" -> "🇦🇺" to "AUS"
        "KR", "KOR", "KOREA" -> "🇰🇷" to "KOR"
        "CN", "CHN", "CHINA" -> "🇨🇳" to "CHN"
        "DE", "GER", "GERMANY" -> "🇩🇪" to "GER"
        "FR", "FRA", "FRANCE" -> "🇫🇷" to "FRA"
        "IT", "ITA", "ITALY" -> "🇮🇹" to "ITA"
        "ES", "SPA", "SPAIN" -> "🇪🇸" to "SPA"
        "BR", "BRA", "BRAZIL" -> "🇧🇷" to "BRA"
        "WORLD", "WLD", "WW" -> "🌐" to "WW"
        else -> "🌐" to "WW"
    }
}

internal fun collectN64HardwareTags(rom: RomEntry): List<String> = buildList {
    if (rom.hasExpansionPak) add("Exp Pak")
    if (rom.hasRumblePak) add("Rumble")
    if (rom.hasTransferPak) add("Transfer")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RomGridCard(
    rom: RomEntry,
    boxArtPath: String?,
    installedMeta: SgwInstalledMeta? = null,
    hasRaAchievements: Boolean = false,
    gameUpdate: SgwUpdateCandidate? = null,
    onSgwBadgeClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = N64Prefs.coreConfigState.value
    val cardStyle = AppThemeManager.cardStyleState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)

    val corner = when (cardStyle) {
        "3d_boxart" -> 5.dp
        "flat_minimal" -> 2.dp
        else -> 14.dp
    }
    val shape = RoundedCornerShape(corner)
    val shadowElev = when (cardStyle) {
        "3d_boxart" -> 12.dp
        "flat_minimal" -> 0.dp
        else -> 6.dp
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else if (focused) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "card_scale",
    )

    val (regFlag, regCode) = remember(rom.gameCode, rom.fileName, rom.region) { resolveRomRegionBadge(rom) }
    val isTranslated = remember(rom.fileName, installedMeta, rom.isCloudSgw, rom.sgwTranslator, rom.sgwIsStormTeam) {
        SgwVersionMatcher.hasTranslationMarker(rom.fileName) || installedMeta?.isRussian == true ||
            (rom.isCloudSgw && (rom.sgwTranslator.isNotBlank() || rom.sgwIsStormTeam))
    }
    val versionLabel = remember(rom.fileName, installedMeta, rom.isCloudSgw, rom.sgwVersion) {
        if (rom.isCloudSgw && rom.sgwVersion.isNotBlank()) rom.sgwVersion.trim() else resolveRomVersionLabel(rom, installedMeta)
    }
    val modLabel = remember(rom.fileName, rom.displayTitle, rom.internalTitle) {
        RomModTagExtractor.primaryModTag(rom)
    }
    val showLegacyRus = isTranslated && modLabel == null
    val hwTags = remember(rom.hwFlags) { collectN64HardwareTags(rom) }

    val bgGradient = remember(title) { fallbackGradient(title) }
    val showUpdateBadge = gameUpdate != null && gameUpdate.updateReason != SgwUpdateReason.RUSSIAN_TRANSLATION_AVAILABLE
    val topBadgeGap = if (showUpdateBadge) 21.dp else 7.dp
    val borderColor = when {
        focused -> Color(0xFF00E5FF)
        hovered -> Color(0x6600E5FF)
        cardStyle == "flat_minimal" -> colors.line
        cardStyle == "3d_boxart" -> Color.White.copy(alpha = 0.40f)
        else -> Color.White.copy(alpha = 0.20f)
    }
    val borderWidth = when {
        focused -> 2.5.dp
        hovered -> 1.5.dp
        cardStyle == "3d_boxart" -> 1.5.dp
        cardStyle == "flat_minimal" -> 1.dp
        else -> 1.2.dp
    }

    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .fillMaxWidth()
            .shadow(shadowElev, shape)
            .clip(shape)
            .background(if (focused) Color(0x1A00E5FF) else colors.surface)
            .border(borderWidth, borderColor, shape)
            .hoverable(interactionSource = interaction)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongPress,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(StormBoxArtAspectRatio)
                .background(bgGradient),
        ) {
            if (!boxArtPath.isNullOrBlank()) {
                val imageRequest = remember(boxArtPath) {
                    ImageRequest.Builder(context)
                        .data(File(boxArtPath))
                        .size(400, 400)
                        .allowRgb565(true)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = imageRequest,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val initials = title.split(' ', '-', ':', '_').filter { it.isNotBlank() }.take(2)
                    .joinToString("") { it.take(1).uppercase() }.ifBlank { title.take(2).uppercase().ifBlank { "N64" } }
                Text(
                    text = initials,
                    color = Color.White.copy(alpha = 0.18f),
                    fontFamily = SpaceGrotesk,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            ScanlinesOverlay()

            when (cardStyle) {
                "3d_boxart" -> {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(10.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.65f),
                                        Color.Black.copy(alpha = 0.40f),
                                        Color.White.copy(alpha = 0.35f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.30f),
                                        Color.White.copy(alpha = 0.05f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                }
                "glassmorphism" -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.15f), Color.Transparent))),
                    )
                }
            }

            if (showUpdateBadge) {
                val badgeShape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .clip(badgeShape)
                        .background(Color(0xD90A101C))
                        .border(0.85.dp, colors.green.copy(alpha = 0.85f), badgeShape)
                        .let { m -> if (onSgwBadgeClick != null) m.clickable(onClick = onSgwBadgeClick) else m }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdateAlt,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(9.dp),
                        )
                        Text(
                            text = stringResource(R.string.sgw_badge_update),
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 8.5.sp,
                            lineHeight = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(start = 7.dp, end = 7.dp, top = topBadgeGap, bottom = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (cfg.showRegionBadge) {
                        RegionBadge(flag = regFlag, code = regCode)
                    }
                    if (modLabel != null) {
                        StormCoverModPill(text = modLabel, compact = false)
                    } else if (showLegacyRus) {
                        val rusShape = RoundedCornerShape(5.dp)
                        Box(
                            modifier = Modifier
                                .clip(rusShape)
                                .background(Color(0xE6047857))
                                .border(0.7.dp, Color(0xB334D399), rusShape)
                                .padding(horizontal = 4.5.dp, vertical = 1.5.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.sgw_badge_rus),
                                color = Color.White,
                                fontFamily = Manrope,
                                fontSize = 7.5.sp,
                                lineHeight = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                            )
                        }
                    }
                    if (cfg.showHardwareBadges && hwTags.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            hwTags.take(2).forEach { tag -> CoverHardwareChip(tag) }
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (rom.isCloudSgw) {
                    Icon(imageVector = Icons.Filled.Cloud, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(13.dp))
                }
                if (rom.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = WatermelonColors.favoriteStar,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xD90F172A))
                            .border(0.7.dp, Color(0x9900E5FF), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = versionLabel,
                            color = Color(0xFF00E5FF),
                            fontFamily = WatermelonMono,
                            fontSize = 8.5.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    if (cfg.showRaBadge && hasRaAchievements) {
                        RaTrophyBadge()
                    }
                }
            }
        }

        val hoursUnit = stringResource(R.string.unit_hours_short)
        val minutesUnit = stringResource(R.string.unit_minutes_short)
        val pt = formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (pt.isNotEmpty()) {
                Text(
                    text = pt,
                    color = colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun ScanlinesOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.12f)))),
    )
}
