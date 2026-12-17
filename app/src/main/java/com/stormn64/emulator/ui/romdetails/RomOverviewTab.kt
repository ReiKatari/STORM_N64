package com.stormn64.emulator.ui.romdetails

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import com.stormn64.emulator.ui.common.LocalIsTvMode
import com.stormn64.emulator.ui.common.StormRequestInitialFocus
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.common.tvOverscanPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.ui.common.StormBoxArtAspectRatio
import com.stormn64.emulator.ui.common.StormColorPill
import com.stormn64.emulator.ui.common.StormPopupImmersiveEffect
import com.stormn64.emulator.ui.common.bouncingClickable
import com.stormn64.emulator.ui.common.rememberStormPillPalette
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.emulator.MultiplayerDialog
import com.stormn64.emulator.ui.library.RegionBadge
import com.stormn64.emulator.ui.library.fallbackGradient
import com.stormn64.emulator.ui.library.formatPlayTime
import com.stormn64.emulator.ui.library.resolveRomRegionBadge
import com.stormn64.emulator.ui.library.resolveRomVersionLabel
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.io.File

@Composable
fun RomDetailsCompactTopBar(
    rom: RomEntry,
    boxArtPath: String?,
    showQuickLaunch: Boolean,
    isFavorite: Boolean = rom.isFavorite,
    onToggleFavorite: (() -> Unit)? = null,
    onLaunchRom: () -> Unit,
    onOpenCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cfg = N64Prefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bg)
            .stormTopSystemBarPadding()
            .stormHorizontalSafePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(remember(title) { fallbackGradient(title) })
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenCover),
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
                            .ifBlank { title.take(2).uppercase().ifBlank { "64" } }
                    }
                    Text(
                        text = monogram,
                        color = Color.White,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = remember(rom.gameCode, rom.fileExtension) {
                    listOfNotNull(
                        rom.gameCode.takeIf { it.isNotBlank() && !it.equals("N64DD", ignoreCase = true) },
                        rom.fileExtension.takeIf { it != "-" },
                    ).joinToString(" - ").ifBlank { rom.fileName }
                }
                Text(
                    text = subtitle,
                    color = colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (onToggleFavorite != null) {
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = stringResource(R.string.filter_favorites),
                        tint = if (isFavorite) WatermelonColors.favoriteStar else colors.text2,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (showQuickLaunch) {
                Spacer(Modifier.width(6.dp))
                val quickSrc = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .shadow(6.dp, RoundedCornerShape(10.dp), spotColor = colors.redGlow)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.red)
                        .stormTvFocusRing(quickSrc, shape = RoundedCornerShape(10.dp))
                        .bouncingClickable(interactionSource = quickSrc, onClick = onLaunchRom),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.play),
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun RomOverviewTab(
    rom: RomEntry,
    boxArtPath: String?,
    installedMeta: SgwInstalledMeta?,
    hasSaveFile: Boolean,
    isLandscape: Boolean,
    initialFocusRequester: FocusRequester,
    onLaunchRom: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onToggleFavorite: () -> Unit,
    onSendSaveFile: () -> Unit,
    onImportSaveFile: () -> Unit,
    onOpenCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTv = LocalIsTvMode.current
    StormRequestInitialFocus(initialFocusRequester, rom.uriString)
    if (isLandscape) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .tvOverscanPadding(isTv)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HeroShowcaseCard(
                    rom = rom,
                    boxArtPath = boxArtPath,
                    installedMeta = installedMeta,
                    coverWidth = 104.dp,
                    onOpenCover = onOpenCover,
                )
                OverviewActionDeck(
                    rom = rom,
                    initialFocusRequester = initialFocusRequester,
                    onLaunchRom = onLaunchRom,
                    onSendSaveFile = onSendSaveFile,
                    onImportSaveFile = onImportSaveFile,
                    onOpenCover = onOpenCover,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1.05f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RomTechPassportCard(
                    rom = rom,
                    hasSaveFile = hasSaveFile,
                    onOpenCover = onOpenCover,
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .tvOverscanPadding(isTv)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HeroShowcaseCard(
                rom = rom,
                boxArtPath = boxArtPath,
                installedMeta = installedMeta,
                coverWidth = 118.dp,
                onOpenCover = onOpenCover,
            )
            OverviewActionDeck(
                rom = rom,
                initialFocusRequester = initialFocusRequester,
                onLaunchRom = onLaunchRom,
                onSendSaveFile = onSendSaveFile,
                onImportSaveFile = onImportSaveFile,
                onOpenCover = onOpenCover,
            )
            RomTechPassportCard(
                rom = rom,
                hasSaveFile = hasSaveFile,
                onOpenCover = onOpenCover,
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun ScanlinesOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.12f)),
                ),
            ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroShowcaseCard(
    rom: RomEntry,
    boxArtPath: String?,
    installedMeta: SgwInstalledMeta?,
    coverWidth: Dp,
    onOpenCover: () -> Unit,
) {
    val colors = watermelon
    val pills = rememberStormPillPalette()
    val context = LocalContext.current
    val cfg = N64Prefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    val (regFlag, regCode) = remember(rom.gameCode, rom.fileName, rom.region) { resolveRomRegionBadge(rom) }
    val versionLabel = remember(rom.fileName, installedMeta) { resolveRomVersionLabel(rom, installedMeta) }
    val hoursUnit = stringResource(R.string.unit_hours_short)
    val minutesUnit = stringResource(R.string.unit_minutes_short)
    val playTime = remember(rom.totalPlaySeconds, hoursUnit, minutesUnit) {
        formatPlayTime(rom.totalPlaySeconds, hoursUnit, minutesUnit)
    }

    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, colors.line, shape),
    ) {
        Box(modifier = Modifier.matchParentSize()) {
            if (!boxArtPath.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(File(boxArtPath)).size(480, 480).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.78f,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(remember(title) { fallbackGradient(title) }),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x66090C12), Color(0xCC090C12), Color(0xEE090C12)),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .width(coverWidth)
                    .aspectRatio(StormBoxArtAspectRatio)
                    .shadow(12.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(remember(title) { fallbackGradient(title) })
                    .clickable(onClick = onOpenCover),
                contentAlignment = Alignment.Center,
            ) {
                if (!boxArtPath.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context).data(File(boxArtPath)).size(480, 480).build(),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val monogram = remember(title) {
                        title.split(' ', '-', ':', '_').filter { it.isNotBlank() }.take(2)
                            .joinToString("") { it.take(1).uppercase() }
                            .ifBlank { title.take(2).uppercase().ifBlank { "64" } }
                    }
                    Text(
                        text = monogram,
                        color = Color.White.copy(alpha = 0.72f),
                        fontFamily = SpaceGrotesk,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                ScanlinesOverlay()
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = title,
                color = Color.White,
                fontFamily = SpaceGrotesk,
                fontSize = 19.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(0.95f),
            )

            Spacer(Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                RegionBadge(flag = regFlag, code = regCode)
                if (versionLabel.isNotBlank()) {
                    StormColorPill(
                        text = versionLabel,
                        bg = pills.cyanBg,
                        textColor = pills.cyanText,
                        fontSize = 9.5.sp,
                        mono = true,
                    )
                }
                if (installedMeta?.isRussian == true) {
                    StormColorPill(
                        text = stringResource(R.string.sgw_badge_rus),
                        bg = pills.emeraldBg,
                        textColor = pills.emeraldText,
                        fontSize = 9.5.sp,
                    )
                }
                if (playTime.isNotEmpty()) {
                    Text(
                        text = "${stringResource(R.string.rom_info_play_time_label)}: $playTime",
                        color = Color.White.copy(alpha = 0.88f),
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                    )
                }
            }

            installedMeta?.translatorTeam?.takeIf { it.isNotBlank() }?.let { team ->
                Text(
                    text = team,
                    color = pills.emeraldText,
                    fontFamily = Manrope,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun OverviewActionDeck(
    rom: RomEntry,
    initialFocusRequester: FocusRequester,
    onLaunchRom: () -> Unit,
    onSendSaveFile: () -> Unit,
    onImportSaveFile: () -> Unit,
    onOpenCover: () -> Unit,
) {
    val colors = watermelon
    val cfg = N64Prefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    var savesExpanded by remember { mutableStateOf(false) }
    var netplayOpen by remember { mutableStateOf(false) }

    if (netplayOpen) {
        MultiplayerDialog(
            nativeHandle = 0L,
            romTitle = title,
            onDismiss = { netplayOpen = false },
        )
    }

    val playFocus = remember { MutableInteractionSource() }
    val isPlayFocused by playFocus.collectIsFocusedAsState()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .focusRequester(initialFocusRequester)
                .shadow(10.dp, RoundedCornerShape(14.dp), spotColor = colors.redGlow)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.horizontalGradient(listOf(colors.red, colors.red.copy(alpha = 0.85f))))
                .border(
                    width = if (isPlayFocused) 2.dp else 1.dp,
                    color = if (isPlayFocused) colors.green else Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                )
                .stormTvFocusRing(playFocus, shape = RoundedCornerShape(14.dp), elevateOnFocus = false)
                .bouncingClickable(interactionSource = playFocus, onClick = onLaunchRom)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.play),
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                QuickActionTile(
                    icon = Icons.Filled.Save,
                    iconTint = colors.green,
                    label = stringResource(R.string.v870_rom_header_saves_label),
                    trailingIcon = if (savesExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    onClick = { savesExpanded = !savesExpanded },
                    modifier = Modifier.fillMaxWidth(),
                )
                DropdownMenu(
                    expanded = savesExpanded,
                    onDismissRequest = { savesExpanded = false },
                    modifier = Modifier.background(colors.surface2),
                ) {
                    StormPopupImmersiveEffect()
                    DropdownMenuItem(onClick = { savesExpanded = false; onSendSaveFile() }) {
                        Icon(Icons.Filled.Share, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.rom_action_send_save_file), color = colors.text, fontSize = 13.5.sp)
                    }
                    DropdownMenuItem(onClick = { savesExpanded = false; onImportSaveFile() }) {
                        Icon(Icons.Filled.Download, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.rom_action_import_save_file), color = colors.text, fontSize = 13.5.sp)
                    }
                }
            }
            QuickActionTile(
                icon = Icons.Filled.Wifi,
                iconTint = colors.accent,
                label = stringResource(R.string.mp_title),
                onClick = { netplayOpen = true },
                modifier = Modifier.weight(1f),
            )
            QuickActionTile(
                icon = Icons.Filled.Image,
                iconTint = colors.text2,
                label = stringResource(R.string.v870_rom_header_cover_label),
                onClick = onOpenCover,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun QuickActionTile(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    trailingIcon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(colors.surface)
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = if (isFocused) colors.green else colors.line,
                shape = shape,
            )
            .stormTvFocusRing(interactionSource, shape = shape)
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(3.dp))
            Icon(trailingIcon, contentDescription = null, tint = colors.text3, modifier = Modifier.size(14.dp))
        }
    }
}
