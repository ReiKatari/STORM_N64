package com.stormn64.emulator.ui.library

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormn64.emulator.R
import com.stormn64.emulator.data.GbcaPrefs
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.RomModTagExtractor
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.sgw.SgwUpdateCandidate
import com.stormn64.emulator.sgw.SgwUpdateReason
import com.stormn64.emulator.sgw.SgwVersionMatcher
import com.stormn64.emulator.ui.common.StormBoxArtAspectRatio
import com.stormn64.emulator.ui.common.StormColorPill
import com.stormn64.emulator.ui.common.StormCoverModPill
import com.stormn64.emulator.ui.common.StormCoverPlatformPill
import com.stormn64.emulator.ui.common.platformCoverPillColor
import com.stormn64.emulator.ui.common.rememberStormPillPalette
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import ru.stormgames.n64.NativeCore
import java.io.File
import java.util.Locale
import kotlin.math.absoluteValue

fun platformBadgeColors(platform: Int): Pair<Color, Color> = when (platform) {
    NativeCore.PLATFORM_N64 -> Color(0xFF4F46E5) to Color.White
    NativeCore.PLATFORM_N64DD -> Color(0xFFDC2626) to Color.White
    NativeCore.PLATFORM_IQUE -> Color(0xFF059669) to Color.White
    NativeCore.PLATFORM_ALECK64 -> Color(0xFFD97706) to Color.White
    else -> Color(0xFF4F46E5) to Color.White
}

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
        "WORLD", "WLD", "WW" -> "🌐" to "WW"
        else -> "🌐" to "WW"
    }
}

fun fallbackGradient(title: String): Brush {
    val hash = title.hashCode()
    val h1 = (hash.absoluteValue % 360).toFloat()
    val h2 = ((hash / 360).absoluteValue % 360).toFloat()
    return Brush.linearGradient(listOf(Color.hsl(h1, 0.68f, 0.47f), Color.hsl(h2, 0.60f, 0.26f)))
}

fun formatPlayTime(
    seconds: Long,
    hoursUnit: String = "h",
    minutesUnit: String = "m",
): String {
    if (seconds < 60L) return ""
    val mins = seconds / 60L
    val hours = mins / 60L
    val remMins = mins % 60L
    return if (hours > 0L) "${hours}${hoursUnit} ${remMins}${minutesUnit}" else "${remMins}${minutesUnit}"
}

fun resolveRomVersionLabel(rom: RomEntry, installedMeta: SgwInstalledMeta?): String {
    val transVer = installedMeta?.translationVersion
        ?.let(SgwVersionMatcher::stripVersionPrefix)
        ?.takeIf { it.isNotBlank() }
    if (transVer != null) return transVer
    val baseVer = installedMeta?.version
        ?.let(SgwVersionMatcher::stripVersionPrefix)
        ?.takeIf { it.isNotBlank() }
    if (baseVer != null) return baseVer
    return SgwVersionMatcher.extractVersion(rom.fileName)
        ?.let(SgwVersionMatcher::stripVersionPrefix)
        ?.takeIf { it.isNotBlank() }
        ?: "1.0"
}

@Composable
fun RegionBadge(
    flag: String,
    code: String,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.40f))
            .padding(horizontal = 4.5.dp, vertical = 2.dp),
    ) {
        Text(
            text = flag,
            fontSize = 10.5.sp,
            lineHeight = 11.sp,
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = code,
            color = Color(0xFFE2E8F0),
            fontFamily = WatermelonMono,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
    }
}

@Composable
fun PlatformBadge(
    platform: Int,
    label: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 8.5.sp,
) {
    val bgColor = platformCoverPillColor(platform)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = WatermelonMono,
            fontSize = fontSize,
            lineHeight = fontSize * 1.15f,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
fun RaTrophyBadge(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 8.sp,
    iconSize: Dp = 10.dp,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xD90F172A))
            .border(0.7.dp, WatermelonColors.gold.copy(alpha = 0.70f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = "Achievements",
                tint = WatermelonColors.gold,
                modifier = Modifier.size(iconSize),
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = "RA",
                color = WatermelonColors.gold,
                fontSize = fontSize,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun CoverHardwareChip(tag: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xD90F172A))
            .border(0.7.dp, Color(0x9900E5FF), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Text(
            text = tag,
            color = Color(0xFF00E5FF),
            fontFamily = WatermelonMono,
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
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
    val cfg = GbcaPrefs.coreConfigState.value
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
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else if (focused) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "card_scale",
    )

    val (regFlag, regCode) = remember(rom.gameCode, rom.fileName, rom.region) { resolveRomRegionBadge(rom) }
    val isTranslated = remember(rom.fileName, installedMeta) {
        SgwVersionMatcher.hasTranslationMarker(rom.fileName) || installedMeta?.isRussian == true
    }
    val versionLabel = remember(rom.fileName, installedMeta) { resolveRomVersionLabel(rom, installedMeta) }
    val modLabel = remember(rom.fileName, rom.displayTitle, rom.internalTitle) {
        RomModTagExtractor.primaryModTag(rom)
    }
    val showLegacyRus = isTranslated && modLabel == null
    val batteryLabel = stringResource(R.string.hw_battery)
    val fdsLabel = stringResource(R.string.hw_fds)
    val zapperLabel = stringResource(R.string.hw_zapper)
    val expAudioLabel = stringResource(R.string.hw_exp_audio)
    val hwTags = remember(rom.hwFlags, batteryLabel, fdsLabel, zapperLabel, expAudioLabel) {
        buildList {
            if (rom.hasBattery) add(batteryLabel)
            if (rom.has64Dd) add("64DD")
            if (rom.hasExpansionPak) add("8MB")
            if (rom.hasRumblePak) add("Rumble")
            if (rom.hasRumblePak) add(expAudioLabel)
        }
    }

    var artLoaded by remember(boxArtPath) { mutableStateOf(false) }
    val bgGradient = remember(title) { fallbackGradient(title) }
    val showUpdateBadge = gameUpdate != null && gameUpdate.updateReason != SgwUpdateReason.RUSSIAN_TRANSLATION_AVAILABLE
    val topBadgeGap = if (showUpdateBadge) 21.dp else 7.dp

    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .fillMaxWidth()
            .aspectRatio(StormBoxArtAspectRatio)
            .shadow(shadowElev, shape)
            .clip(shape)
            .background(bgGradient)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongPress,
            ),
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
                onSuccess = { artLoaded = true },
                onError = { artLoaded = false },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val initials = title.split(' ', '-', ':', '_').filter { it.isNotBlank() }.take(2)
                .joinToString("") { it.take(1).uppercase() }.ifBlank { rom.platformLabel }
            Text(
                text = initials,
                color = Color.White.copy(alpha = 0.18f),
                fontFamily = SpaceGrotesk,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Subtle vertical scanline vignette matching STORM DS WatermelonRomArt
        ScanlinesOverlay()

        // 3D Box Art Spine + Top Gloss / Glassmorphism Sheen / Flat Minimal Border
        val borderColor = when (cardStyle) {
            "flat_minimal" -> colors.line
            "3d_boxart" -> Color.White.copy(alpha = 0.40f)
            else -> Color.White.copy(alpha = 0.20f)
        }
        val borderWidth = when (cardStyle) {
            "3d_boxart" -> 1.5.dp
            "flat_minimal" -> 1.dp
            else -> 1.2.dp
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(borderWidth, borderColor, shape),
        )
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
                                )
                            )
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
                                )
                            )
                        ),
                )
            }
            "glassmorphism" -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.15f), Color.Transparent)
                            )
                        ),
                )
            }
        }

        // Top-Center: Attached SGW Update Tab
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

        // Top badges row: Left (Platform + Region, then MOD/RUS & HW underneath); Right (Star, Version, RA) (1:1 STORM DS)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(start = 7.dp, end = 7.dp, top = topBadgeGap, bottom = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (cfg.showPlatformBadge || cfg.showRegionBadge) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (cfg.showPlatformBadge) {
                            StormCoverPlatformPill(
                                text = rom.platformLabel,
                                accent = platformCoverPillColor(rom.platform),
                            )
                        }
                        if (cfg.showRegionBadge) {
                            RegionBadge(flag = regFlag, code = regCode)
                        }
                    }
                }
                if (modLabel != null) {
                    StormCoverModPill(
                        text = modLabel,
                        compact = false,
                    )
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
                        hwTags.forEach { tag -> CoverHardwareChip(tag) }
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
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

        val hoursUnit = stringResource(R.string.unit_hours_short)
        val minutesUnit = stringResource(R.string.unit_minutes_short)

        // When art is loaded: keep cover unobstructed 1:1 with STORM DS.
        // When art is missing: show STORM DS gradient footer with title (3 lines max) + playtime.
        if (!artLoaded) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 8.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                val pt = formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit)
                if (pt.isNotEmpty()) {
                    Text(
                        text = pt,
                        color = Color.White.copy(alpha = 0.65f),
                        fontFamily = WatermelonMono,
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }

        if (focused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(3.dp, colors.red, shape),
            )
        }
    }
}

@Composable
fun ScanlinesOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.12f),
                    ),
                ),
            ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RomListRow(
    rom: RomEntry,
    boxArtPath: String?,
    installedMeta: SgwInstalledMeta? = null,
    hasRaAchievements: Boolean = false,
    gameUpdate: SgwUpdateCandidate? = null,
    onSgwBadgeClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onOpenDetails: () -> Unit = onLongPress,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val pills = rememberStormPillPalette()
    val context = LocalContext.current
    val cfg = GbcaPrefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    val (regFlag, regCode) = remember(rom.gameCode, rom.fileName, rom.region) { resolveRomRegionBadge(rom) }
    val isTranslated = remember(rom.fileName, installedMeta) {
        SgwVersionMatcher.hasTranslationMarker(rom.fileName) || installedMeta?.isRussian == true
    }
    val versionLabel = remember(rom.fileName, installedMeta) { resolveRomVersionLabel(rom, installedMeta) }
    val modLabel = remember(rom.fileName, rom.displayTitle, rom.internalTitle) {
        RomModTagExtractor.primaryModTag(rom)
    }
    val batteryLabel = stringResource(R.string.hw_battery)
    val fdsLabel = stringResource(R.string.hw_fds)
    val zapperLabel = stringResource(R.string.hw_zapper)
    val expAudioLabel = stringResource(R.string.hw_exp_audio)
    val hwTags = remember(rom.hwFlags, batteryLabel, fdsLabel, zapperLabel, expAudioLabel) {
        buildList {
            if (rom.hasBattery) add(batteryLabel)
            if (rom.has64Dd) add("64DD")
            if (rom.hasExpansionPak) add("8MB")
            if (rom.hasRumblePak) add("Rumble")
            if (rom.hasRumblePak) add(expAudioLabel)
        }
    }

    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val playTime = remember(rom.totalPlaySeconds, hoursUnit, minutesUnit) {
        formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit)
    }
    val showUpdateBadge = gameUpdate != null && gameUpdate.updateReason != SgwUpdateReason.RUSSIAN_TRANSLATION_AVAILABLE
    val subtitle = remember(rom.gameCode, installedMeta?.translatorTeam, hwTags, cfg.showHardwareBadges) {
        listOfNotNull(
            rom.gameCode.takeIf { it.isNotBlank() },
            installedMeta?.translatorTeam?.takeIf { it.isNotBlank() },
            hwTags.takeIf { cfg.showHardwareBadges && it.isNotEmpty() }?.joinToString(" · "),
        ).joinToString(" · ")
    }

    val cardStyle by AppThemeManager.cardStyleState
    val cardCorner = when (cardStyle) {
        "3d_boxart" -> 4.dp
        "flat_minimal" -> 0.dp
        else -> 8.dp
    }
    val shape = RoundedCornerShape(cardCorner)
    val cardBorderWidth = when (cardStyle) {
        "3d_boxart" -> 1.2.dp
        "flat_minimal" -> 0.5.dp
        else -> 0.75.dp
    }
    val cardBorderColor = if (cardStyle == "3d_boxart") Color.White.copy(alpha = 0.22f) else colors.line
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "list_row_press",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .padding(horizontal = 10.dp, vertical = 2.5.dp)
            .clip(shape)
            .background(colors.surface)
            .border(cardBorderWidth, cardBorderColor, shape)
            .then(if (focused) Modifier.border(2.5.dp, colors.red, shape) else Modifier)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongPress,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 10.dp,
                    end = 10.dp,
                    top = if (showUpdateBadge) 15.dp else 7.dp,
                    bottom = 7.dp,
                ),
        ) {
            // 1. Box Art with Platform Pill, Favorite Star & MOD Pill (1:1 STORM DS RomListRow)
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .aspectRatio(StormBoxArtAspectRatio)
                    .clip(RoundedCornerShape(7.dp))
                    .background(remember(title) { fallbackGradient(title) }),
                contentAlignment = Alignment.Center,
            ) {
                if (!boxArtPath.isNullOrBlank()) {
                    val imageRequest = remember(boxArtPath) {
                        ImageRequest.Builder(context)
                            .data(File(boxArtPath))
                            .size(240, 240)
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
                        .joinToString("") { it.take(1).uppercase() }.ifBlank { rom.platformLabel.take(2) }
                    Text(
                        text = initials,
                        color = Color.White.copy(alpha = 0.22f),
                        fontFamily = SpaceGrotesk,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                ScanlinesOverlay()

                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(3.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (cfg.showPlatformBadge) {
                        StormCoverPlatformPill(
                            text = rom.platformLabel,
                            accent = platformCoverPillColor(rom.platform),
                        )
                    }
                }

                if (rom.isFavorite) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = WatermelonColors.favoriteStar,
                            modifier = Modifier.size(10.dp),
                        )
                    }
                }

                if (modLabel != null) {
                    StormCoverModPill(
                        text = modLabel,
                        compact = true,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 2.dp, end = 2.dp, bottom = 2.dp),
                    )
                } else if (isTranslated) {
                    val rusShape = RoundedCornerShape(4.dp)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 2.dp, end = 2.dp, bottom = 2.dp)
                            .clip(rusShape)
                            .background(Color(0xE6047857))
                            .border(0.6.dp, Color(0xB334D399), rusShape)
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.sgw_badge_rus),
                            color = Color.White,
                            fontFamily = Manrope,
                            fontSize = 6.5.sp,
                            lineHeight = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.width(10.dp))

            // 2. Title & Subtitle (3-line title, 1-line subtitle)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.5.sp,
                    lineHeight = 17.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.text3,
                        fontFamily = Manrope,
                        fontSize = 11.5.sp,
                        lineHeight = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.5.dp),
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            // 3. Right Badges stacked: RA + Cyan Version -> Blue Region -> Mono Playtime (1:1 STORM DS)
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if ((cfg.showRaBadge && hasRaAchievements) || versionLabel.isNotBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (cfg.showRaBadge && hasRaAchievements) {
                            RaTrophyBadge(fontSize = 7.5.sp, iconSize = 9.dp)
                        }
                        if (versionLabel.isNotBlank()) {
                            StormColorPill(
                                text = versionLabel,
                                bg = pills.cyanBg,
                                textColor = pills.cyanText,
                                fontSize = 9.sp,
                                mono = true,
                                horizontalPadding = 5.dp,
                                verticalPadding = 1.5.dp,
                            )
                        }
                    }
                }
                if (cfg.showRegionBadge) {
                    StormColorPill(
                        text = "$regFlag $regCode",
                        bg = pills.blueBg,
                        textColor = pills.blueText,
                        fontSize = 8.5.sp,
                        horizontalPadding = 5.dp,
                        verticalPadding = 1.5.dp,
                    )
                }
                if (playTime.isNotBlank()) {
                    Text(
                        text = playTime,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
            }

            // 4. MoreVert -> opens RomContextMenu (1:1 STORM DS)
            IconButton(
                onClick = onOpenDetails,
                modifier = Modifier
                    .size(34.dp)
                    .padding(start = 2.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.more_options),
                    tint = colors.text3,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        // Top-Center Attached Update Tab
        if (showUpdateBadge) {
            val badgeShape = RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .clip(badgeShape)
                    .background(colors.surface2.copy(alpha = 0.94f))
                    .background(colors.green.copy(alpha = 0.16f))
                    .border(0.85.dp, colors.green.copy(alpha = 0.70f), badgeShape)
                    .let { m -> if (onSgwBadgeClick != null) m.clickable(onClick = onSgwBadgeClick) else m }
                    .padding(horizontal = 8.dp, vertical = 1.5.dp),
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
                        color = colors.green,
                        fontFamily = Manrope,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.5.sp,
                        lineHeight = 10.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
