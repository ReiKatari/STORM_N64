package com.stormn64.emulator.ui.library

import android.text.format.DateUtils
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.StormBoxArtAspectRatio
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ContinuePlayingLandscapeColumn(
    roms: List<RomEntry>,
    boxArtMap: Map<String, String>,
    quickResumeHasSave: Boolean = false,
    quickResumeSaveTimestampMs: Long? = null,
    onRomClicked: (RomEntry) -> Unit,
    onRomLongPressed: (RomEntry) -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = N64Prefs.coreConfigState.value

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = colors.red,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.library_continue_playing),
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (roms.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface2)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = roms.size.toString(),
                        color = WatermelonColors.gold,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        if (roms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.no_roms_found),
                    color = colors.text2,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            roms.firstOrNull()?.let { topRom ->
                QuickResumeBannerCard(
                    rom = topRom,
                    boxArtPath = boxArtMap[topRom.uriString],
                    hasQuickSave = quickResumeHasSave,
                    quickSaveTimestampMs = quickResumeSaveTimestampMs,
                    onQuickResume = { onRomClicked(topRom) },
                    onLongPress = { onRomLongPressed(topRom) },
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                items(roms, key = { it.uriString }) { rom ->
                    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
                    val boxArtPath = boxArtMap[rom.uriString]
                    val rowSrc = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                            .stormTvFocusRing(rowSrc, RoundedCornerShape(10.dp))
                            .combinedClickable(
                                interactionSource = rowSrc,
                                indication = null,
                                onClick = { onRomClicked(rom) },
                                onLongClick = { onRomLongPressed(rom) },
                            )
                            .padding(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .aspectRatio(StormBoxArtAspectRatio)
                                .clip(RoundedCornerShape(6.dp))
                                .background(remember(title) { fallbackGradient(title) }),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!boxArtPath.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context).data(File(boxArtPath)).size(160, 160).build(),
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
                                Text(
                                    text = monogram,
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontFamily = SpaceGrotesk,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = title,
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (rom.lastPlayedEpochMs > 0L) {
                                val rel = DateUtils.getRelativeTimeSpanString(
                                    rom.lastPlayedEpochMs,
                                    System.currentTimeMillis(),
                                    DateUtils.MINUTE_IN_MILLIS,
                                ).toString()
                                Text(
                                    text = rel,
                                    color = colors.text3,
                                    fontFamily = WatermelonMono,
                                    fontSize = 8.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AlphabetIndexBar(
    alphabetIndex: Map<Char, Int>,
    activeLetter: Char?,
    onLetterTouched: (entriesIdx: Int, letter: Char) -> Unit,
    onHoverCharChanged: (Char?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (alphabetIndex.isEmpty()) return
    val colors = watermelon
    val letters = remember(alphabetIndex) { alphabetIndex.keys.toList() }
    val totalItems = letters.size

    var hoverChar by remember { mutableStateOf<Char?>(null) }
    var isTouching by remember { mutableStateOf(false) }
    var barHeightPx by remember { mutableIntStateOf(0) }

    fun updateHover(ch: Char?) {
        if (hoverChar != ch) {
            hoverChar = ch
            onHoverCharChanged(ch)
        }
    }

    fun handleDrag(yPx: Float) {
        if (barHeightPx <= 0 || totalItems == 0) return
        val itemHeight = barHeightPx.toFloat() / totalItems
        val rawIndex = (yPx / itemHeight).toInt()
        val clamped = rawIndex.coerceIn(0, totalItems - 1)
        val ch = letters.getOrNull(clamped) ?: return
        if (ch != hoverChar) {
            updateHover(ch)
            alphabetIndex[ch]?.let { idx -> onLetterTouched(idx, ch) }
        }
    }

    Box(
        modifier = modifier
            .width(28.dp)
            .fillMaxHeight()
            .focusProperties { canFocus = false }
            .onSizeChanged { barHeightPx = it.height }
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isTouching = true
                    handleDrag(down.position.y)
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        handleDrag(change.position.y)
                        change.consume()
                    }
                    isTouching = false
                    updateHover(null)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { ch ->
                val isHovered = hoverChar == ch
                val highlighted = isHovered || (hoverChar == null && !isTouching && activeLetter == ch)
                val scale by animateFloatAsState(
                    targetValue = if (isHovered) 1.7f else if (highlighted) 1.15f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "letter_scale",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .focusProperties { canFocus = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ch.toString(),
                        modifier = Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        },
                        fontFamily = WatermelonMono,
                        fontSize = 8.5.sp,
                        lineHeight = 11.sp,
                        color = if (highlighted) colors.green else colors.text3,
                        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
