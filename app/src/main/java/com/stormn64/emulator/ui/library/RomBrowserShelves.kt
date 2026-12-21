@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.ui.library

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.preference.PreferenceManager
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.RomModTagExtractor
import com.stormn64.emulator.ui.common.StormBoxArtAspectRatio
import com.stormn64.emulator.ui.common.StormCoverModPill
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.AppThemeManager
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

@Composable
internal fun ContinuePlayingShelf(
    roms: List<RomEntry>,
    boxArtMap: Map<String, String>,
    quickResumeHasSave: Boolean = false,
    quickResumeSaveTimestampMs: Long? = null,
    onRomClicked: (RomEntry) -> Unit,
    onRomLongPressed: (RomEntry) -> Unit,
    horizontalPadding: Dp = 16.dp,
) {
    if (roms.isEmpty()) return
    val colors = watermelon
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    var isCollapsed by remember { mutableStateOf(prefs.getBoolean("continue_playing_shelf_collapsed", false)) }

    Column(modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)) {
        val headerSrc = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .stormTvFocusRing(headerSrc, RoundedCornerShape(8.dp), focusScale = 1.01f)
                .clickable(interactionSource = headerSrc, indication = null) {
                    val next = !isCollapsed
                    isCollapsed = next
                    prefs.edit().putBoolean("continue_playing_shelf_collapsed", next).apply()
                }
                .padding(start = horizontalPadding, end = horizontalPadding, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.library_continue_playing),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = roms.size.toString(),
                        color = colors.text3,
                        fontSize = 11.sp,
                        fontFamily = WatermelonMono,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isCollapsed) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                    contentDescription = stringResource(if (isCollapsed) R.string.v870_action_expand else R.string.v870_action_collapse),
                    tint = colors.text2,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = !isCollapsed,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val topRom = roms.firstOrNull()
                if (topRom != null) {
                    QuickResumeBannerCard(
                        rom = topRom,
                        boxArtPath = boxArtMap[topRom.uriString],
                        hasQuickSave = quickResumeHasSave,
                        quickSaveTimestampMs = quickResumeSaveTimestampMs,
                        onQuickResume = { onRomClicked(topRom) },
                        onLongPress = { onRomLongPressed(topRom) },
                        modifier = Modifier.padding(horizontal = horizontalPadding),
                    )
                }
                FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        roms.take(6).forEach { rom ->
                        ContinuePlayingCard(
                            rom = rom,
                            boxArtPath = boxArtMap[rom.uriString],
                            onClick = { onRomClicked(rom) },
                            onLongPress = { onRomLongPressed(rom) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun QuickResumeBannerCard(
    rom: RomEntry,
    boxArtPath: String?,
    hasQuickSave: Boolean = false,
    quickSaveTimestampMs: Long? = null,
    onQuickResume: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = N64Prefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    val accentColor = Color(AppThemeManager.getAccentColor())
    val onAccentColor = if (accentColor.red * 0.299f + accentColor.green * 0.587f + accentColor.blue * 0.114f > 0.55f) {
        Color.Black
    } else {
        Color.White
    }
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else if (isFocused) 1.02f else 1f,
        label = "quick_resume_press",
    )
    val currentLocale = LocalLocale.current.platformLocale
    val saveDateFormat = remember(currentLocale) { SimpleDateFormat("dd.MM.yyyy HH:mm", currentLocale) }

    val subtitleText = if (hasQuickSave) {
        if (quickSaveTimestampMs != null && quickSaveTimestampMs > 0L) {
            stringResource(R.string.feature_quick_resume_from_save, saveDateFormat.format(Date(quickSaveTimestampMs)))
        } else {
            stringResource(R.string.feature_quick_resume_from_save_ready)
        }
    } else {
        val lastPlayedLabel = if (rom.lastPlayedEpochMs > 0L) {
            DateUtils.getRelativeTimeSpanString(
                rom.lastPlayedEpochMs,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
            ).toString()
        } else {
            null
        }
        if (lastPlayedLabel != null) {
            stringResource(R.string.feature_quick_resume_last_played, lastPlayedLabel)
        } else {
            stringResource(R.string.feature_quick_resume_no_save_hint)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(colors.surface2, colors.surface)))
            .border(
                width = when {
                    isFocused -> 2.5.dp
                    isHovered -> 1.5.dp
                    else -> 1.dp
                },
                color = when {
                    isFocused -> Color(0xFF00E5FF)
                    isHovered -> Color(0x6600E5FF)
                    else -> accentColor.copy(alpha = 0.45f)
                },
                shape = shape,
            )
            .hoverable(interactionSource = interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onQuickResume,
                onLongClick = onLongPress,
            )
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .aspectRatio(StormBoxArtAspectRatio)
                .clip(RoundedCornerShape(8.dp))
                .background(remember(title) { fallbackGradient(title) }),
            contentAlignment = Alignment.Center,
        ) {
            if (!boxArtPath.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(File(boxArtPath)).size(200, 200).allowRgb565(true).build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                val monogram = remember(title) {
                    title.split(' ', '-', ':', '_').filter { it.isNotBlank() }.take(2)
                        .joinToString("") { it.take(1).uppercase() }
                        .ifBlank { title.take(2).uppercase().ifBlank { "N64" } }
                }
                Text(monogram, color = Color.White.copy(alpha = 0.78f), fontFamily = SpaceGrotesk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.feature_quick_resume_continue),
                color = accentColor,
                fontFamily = WatermelonMono,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = title,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitleText,
                color = if (hasQuickSave) colors.green else colors.text3,
                fontFamily = WatermelonMono,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(accentColor)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = onAccentColor,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.feature_quick_resume_continue),
                color = onAccentColor,
                fontFamily = SpaceGrotesk,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ContinuePlayingCard(
    rom: RomEntry,
    boxArtPath: String?,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = N64Prefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    val shape = RoundedCornerShape(8.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else if (isFocused) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "press",
    )

    Column(
        modifier = Modifier
            .width(116.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .hoverable(interactionSource = interactionSource)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongPress,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(StormBoxArtAspectRatio)
                .shadow(6.dp, shape)
                .clip(shape)
                .background(remember(title) { fallbackGradient(title) })
                .then(
                    when {
                        isFocused -> Modifier.border(2.5.dp, Color(0xFF00E5FF), shape)
                        isHovered -> Modifier.border(1.5.dp, Color(0x6600E5FF), shape)
                        else -> Modifier
                    },
                ),
        ) {
            if (!boxArtPath.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(File(boxArtPath))
                        .size(220, 220)
                        .allowRgb565(true)
                        .build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            val continueModLabel = remember(rom.fileName, rom.displayTitle, rom.internalTitle) {
                RomModTagExtractor.primaryModTag(rom)
            }
            if (continueModLabel != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 6.dp, top = 6.dp, end = 6.dp),
                ) {
                    StormCoverModPill(
                        text = continueModLabel,
                        compact = false,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                    .padding(start = 8.dp, end = 28.dp, top = 9.dp, bottom = 7.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 7.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.4f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
        if (rom.lastPlayedEpochMs > 0L) {
            val rel = DateUtils.getRelativeTimeSpanString(
                rom.lastPlayedEpochMs,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
            ).toString()
            Text(
                text = stringResource(R.string.rom_last_played_format, rel),
                color = colors.text3,
                fontFamily = WatermelonMono,
                fontSize = 9.sp,
                lineHeight = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 1.dp, top = 5.dp),
            )
        }
    }
}
