package com.stormn64.emulator.ui.emulator

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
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
import com.stormn64.emulator.data.RaGameSession
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormDsSwitch
import com.stormn64.emulator.ui.common.StormRequestInitialFocus
import com.stormn64.emulator.ui.common.bouncingClickable
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormn64.emulator.ui.library.formatPlayTime
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.io.File

internal data class PauseTileItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val badge: String? = null,
    val subtitle: String? = null,
    val extendedOnly: Boolean = false,
    val destructive: Boolean = false,
    val lockedInHardcore: Boolean = false,
    val onClick: () -> Unit,
)

@Composable
internal fun buildPauseTiles(
    system: ConsoleSystem,
    activeQuickSlot: Int,
    fastForwardActive: Boolean,
    fastForwardMultiplier: Float,
    linkStatus: LinkStatusInfo,
    resolutionScale: Int,
    activeSkinLabel: String,
    rewindAvailableFrames: Int,
    raSession: RaGameSession?,
    raHardcoreActive: Boolean,
    onQuickSave: (Int) -> Unit,
    onQuickLoad: (Int) -> Unit,
    onToggleFastForward: () -> Unit,
    onRewindStep: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onOpenSkinPicker: () -> Unit,
    onOpenOverlayPicker: () -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onOpenVideo: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenCheats: () -> Unit,
    onOpenRamFinder: () -> Unit,
    onApplySoftPatch: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenSettings: () -> Unit,
    onDdFlipSide: (() -> Unit)?,
    onDdEjectInsert: (() -> Unit)?,
    onIqueHome: (() -> Unit)?,
    onInsertCoin: (() -> Unit)?,
    onConfirmReset: () -> Unit,
    onConfirmExit: () -> Unit,
    onHardcoreBlocked: (String) -> Unit,
    onResume: () -> Unit,
): List<PauseTileItem> {
    val resources = LocalResources.current
    val ffBadge = if (fastForwardActive) {
        formatFastForwardLabel(fastForwardMultiplier, stringResource(R.string.ff_speed_unlimited))
    } else null
    val linkBadge = if (linkStatus.active || linkStatus.connected) "${linkStatus.playerCount.coerceAtLeast(1)}P" else null
    val raBadge = raSession?.let { "${if (raHardcoreActive) it.hardcoreUnlockedCount else it.unlockedCount}/${it.totalCount}" }
    val rwBadge = when {
        raHardcoreActive -> "HC"
        rewindAvailableFrames > 0 -> stringResource(R.string.unit_frames_short, rewindAvailableFrames)
        else -> null
    }
    fun hcOr(blockedRes: Int, action: () -> Unit): () -> Unit = {
        if (raHardcoreActive) onHardcoreBlocked(resources.getString(blockedRes)) else action()
    }

    return buildList {
        add(PauseTileItem("save_state", stringResource(R.string.pause_save_state), Icons.Filled.Download, "#$activeQuickSlot") { onQuickSave(activeQuickSlot); onResume() })
        add(PauseTileItem("load_state", stringResource(R.string.pause_load_state), Icons.Filled.Upload, if (raHardcoreActive) "HC" else "#$activeQuickSlot", lockedInHardcore = raHardcoreActive, onClick = hcOr(R.string.ra_hardcore_blocked_load_state) { onQuickLoad(activeQuickSlot); onResume() }))
        add(PauseTileItem("fast_forward", stringResource(R.string.pause_fast_forward), Icons.Filled.FastForward, ffBadge, onClick = onToggleFastForward))
        add(PauseTileItem("rewind", stringResource(R.string.pause_rewind), Icons.Filled.History, rwBadge, lockedInHardcore = raHardcoreActive, onClick = hcOr(R.string.ra_hardcore_blocked_rewind, onRewindStep)))
        add(PauseTileItem("multiplayer", stringResource(R.string.pause_multiplayer), Icons.Filled.Cable, linkBadge, onClick = onOpenMultiplayer))
        add(PauseTileItem("screenshot", stringResource(R.string.pause_screenshot), Icons.Filled.CameraAlt) { onTakeScreenshot(); onResume() })
        add(PauseTileItem("skins", stringResource(R.string.pause_skins), Icons.Filled.Devices, subtitle = activeSkinLabel, onClick = onOpenSkinPicker))
        add(PauseTileItem("overlay", stringResource(R.string.pause_overlay), Icons.Filled.Gamepad, onClick = onOpenOverlayPicker))
        add(PauseTileItem("screen", stringResource(R.string.pause_screen), Icons.Filled.AspectRatio, onClick = onOpenLayoutEditor))
        add(PauseTileItem("video", stringResource(R.string.pause_video), Icons.Filled.Palette, "${resolutionScale}x", extendedOnly = true, onClick = onOpenVideo))
        add(PauseTileItem("audio", stringResource(R.string.pause_audio), Icons.Filled.GraphicEq, extendedOnly = true, onClick = onOpenAudio))
        add(PauseTileItem("cheats", stringResource(R.string.pause_cheats), Icons.Filled.Tune, if (raHardcoreActive) "HC" else null, lockedInHardcore = raHardcoreActive, onClick = hcOr(R.string.ra_hardcore_blocked_cheats, onOpenCheats)))
        add(PauseTileItem("ram_finder", stringResource(R.string.pause_ram_finder), Icons.Filled.Search, if (raHardcoreActive) "HC" else null, extendedOnly = true, lockedInHardcore = raHardcoreActive, onClick = hcOr(R.string.ra_hardcore_blocked_ram_finder, onOpenRamFinder)))
        add(PauseTileItem("patch", stringResource(R.string.pause_patch), Icons.Filled.Build, if (raHardcoreActive) "HC" else null, extendedOnly = true, lockedInHardcore = raHardcoreActive, onClick = hcOr(R.string.ra_hardcore_blocked_patch, onApplySoftPatch)))
        if (system == ConsoleSystem.N64DD && onDdFlipSide != null && onDdEjectInsert != null) {
            add(PauseTileItem("dd_flip", stringResource(R.string.action_dd_flip), Icons.Filled.Cached) { onDdFlipSide(); onResume() })
            add(PauseTileItem("dd_eject", stringResource(R.string.action_dd_eject), Icons.Filled.Eject) { onDdEjectInsert(); onResume() })
        } else if (system == ConsoleSystem.IQUE && onIqueHome != null) {
            add(PauseTileItem("ique_home", stringResource(R.string.action_ique_home), Icons.Filled.Home) { onIqueHome(); onResume() })
        } else if (system == ConsoleSystem.ALECK64 && onInsertCoin != null) {
            add(PauseTileItem("coin", stringResource(R.string.action_coin), Icons.Filled.MonetizationOn) { onInsertCoin(); onResume() })
        }
        add(PauseTileItem("achievements", stringResource(R.string.pause_achievements), Icons.Filled.EmojiEvents, raBadge, onClick = onOpenAchievements))
        add(PauseTileItem("settings", stringResource(R.string.settings), Icons.Filled.Settings, onClick = onOpenSettings))
        add(PauseTileItem("reset", stringResource(R.string.pause_reset), Icons.Filled.RestartAlt, destructive = true, onClick = onConfirmReset))
        add(PauseTileItem("exit", stringResource(R.string.pause_exit), Icons.AutoMirrored.Filled.Logout, destructive = true, onClick = onConfirmExit))
    }
}

@Composable
internal fun PauseTileCard(
    tile: PauseTileItem,
    compactHeight: Boolean,
    focusRequester: FocusRequester? = null,
) {
    val colors = watermelon
    val interactionSource = remember { MutableInteractionSource() }
    val iconTint = when {
        tile.lockedInHardcore -> colors.text2.copy(alpha = 0.45f)
        tile.destructive -> colors.red
        else -> colors.green
    }
    val tileSurface = when {
        tile.lockedInHardcore -> colors.surface2.copy(alpha = 0.55f)
        tile.destructive -> lerp(colors.surface2, colors.red, if (colors.isDark) 0.16f else 0.12f)
        else -> colors.surface2
    }
    val borderCol = when {
        tile.lockedInHardcore -> Color(0xFFFACC15).copy(alpha = 0.35f)
        tile.destructive -> colors.red.copy(alpha = 0.45f)
        else -> colors.line
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compactHeight) 62.dp else 72.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(tileSurface)
            .border(1.dp, borderCol, RoundedCornerShape(14.dp))
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .stormTvFocusRing(interactionSource, shape = RoundedCornerShape(14.dp))
            .bouncingClickable(interactionSource = interactionSource, onClick = tile.onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        if (!tile.badge.isNullOrBlank()) {
            val badgeBg = if (tile.lockedInHardcore) Color(0x33FACC15) else colors.greenDim
            val badgeFg = if (tile.lockedInHardcore) Color(0xFFFACC15) else colors.green
            val badgeBorder = if (tile.lockedInHardcore) Color(0x66FACC15) else colors.greenLine
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(5.dp))
                    .background(badgeBg)
                    .border(1.dp, badgeBorder, RoundedCornerShape(5.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(tile.badge, color = badgeFg, fontFamily = WatermelonMono, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val sub = tile.subtitle?.takeIf { it.isNotBlank() }
            val hasSubtitle = sub != null
            Icon(
                tile.icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(if (compactHeight) (if (hasSubtitle) 17.dp else 20.dp) else (if (hasSubtitle) 19.dp else 22.dp)),
            )
            Spacer(Modifier.height(if (hasSubtitle) 2.dp else 4.dp))
            Text(
                text = tile.label,
                color = when {
                    tile.lockedInHardcore -> colors.text2.copy(alpha = 0.55f)
                    tile.destructive -> colors.red
                    else -> colors.text
                },
                fontFamily = Manrope,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = if (hasSubtitle) 1 else 2,
                lineHeight = if (hasSubtitle) 12.sp else 13.sp,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (sub != null) {
                Text(
                    text = sub,
                    color = colors.green,
                    fontFamily = WatermelonMono,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}

@Composable
internal fun PauseTopTelemetryCard(
    rom: RomEntry,
    boxArtPath: String?,
    activeCoreName: String,
    activeBackendLabel: String,
    isLandscape: Boolean,
    horizontalEdge: Dp,
    raSession: RaGameSession?,
    raHardcoreActive: Boolean,
    raRichPresence: String,
    currentTimeStr: String,
    batteryLevel: Int?,
    formattedSession: String,
    hoursUnit: String,
    minutesUnit: String,
    onToggleHardcoreMode: (Boolean) -> Unit,
    onResume: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalEdge, vertical = if (isLandscape) 3.dp else 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(16.dp))
            .padding(horizontal = 11.dp, vertical = if (isLandscape) 6.dp else 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(if (isLandscape) 34.dp else 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (!boxArtPath.isNullOrBlank()) {
                    AsyncImage(model = ImageRequest.Builder(context).data(File(boxArtPath)).build(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Filled.VideogameAsset, contentDescription = null, tint = colors.green, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(rom.displayTitle, color = colors.text, fontFamily = SpaceGrotesk, fontSize = if (isLandscape) 13.5.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 1.dp)) {
                    Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(colors.red.copy(alpha = 0.18f)).padding(horizontal = 5.dp, vertical = 1.dp)) {
                        Text(stringResource(R.string.pause_paused_label), color = colors.red, fontFamily = SpaceGrotesk, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    }
                    if (raSession != null) {
                        Spacer(Modifier.width(5.dp))
                        val modeCol = if (raHardcoreActive) Color(0xFFFACC15) else Color(0xFF38BDF8)
                        val hcSrc = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(modeCol.copy(alpha = 0.18f))
                                .border(0.75.dp, modeCol.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                .stormTvFocusRing(hcSrc, shape = RoundedCornerShape(4.dp))
                                .clickable(interactionSource = hcSrc, indication = LocalIndication.current) { onToggleHardcoreMode(!raHardcoreActive) }
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(stringResource(if (raHardcoreActive) R.string.pause_ra_hardcore else R.string.pause_ra_casual), color = modeCol, fontFamily = WatermelonMono, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    val pt = formatPlayTime(rom.totalPlaySeconds, hoursUnit = hoursUnit, minutesUnit = minutesUnit)
                    if (pt.isNotEmpty()) Text(pt, color = colors.text2, fontSize = 9.5.sp, modifier = Modifier.padding(start = 6.dp))
                    if (isLandscape) {
                        val landInfo = buildString {
                            append(" \u2022 $currentTimeStr")
                            if (batteryLevel != null) append(" \u2022 $batteryLevel%")
                            append(" \u2022 $formattedSession")
                        }
                        Text(landInfo, color = colors.text2, fontFamily = WatermelonMono, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            val resumeSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface2)
                    .border(1.5.dp, colors.green.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                    .stormTvFocusRing(resumeSrc, shape = RoundedCornerShape(10.dp))
                    .bouncingClickable(interactionSource = resumeSrc, onClick = onResume)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.pause_resume), color = colors.green, fontFamily = SpaceGrotesk, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
        if (raRichPresence.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(raRichPresence, color = if (raHardcoreActive) Color(0xFFFACC15) else colors.green, fontFamily = WatermelonMono, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!isLandscape) {
            Spacer(Modifier.height(5.dp))
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(colors.surface2.copy(alpha = 0.78f)).padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AccessTime, contentDescription = null, tint = colors.text2, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(currentTimeStr, color = colors.text, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
                if (batteryLevel != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.BatteryStd, contentDescription = null, tint = if (batteryLevel <= 20) colors.red else colors.green, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("$batteryLevel%", color = colors.text, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = colors.text2, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("$formattedSession \u2022 $activeCoreName \u2022 $activeBackendLabel", color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun PauseCustomizerDialog(
    allTiles: List<PauseTileItem>,
    hiddenKeys: Set<String>,
    pinnedKeys: Set<String>,
    isExtended: Boolean,
    onToggleVisible: (PauseTileItem) -> Unit,
    onMoveTile: (Int, Int) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val firstFocus = remember { FocusRequester() }
    StormRequestInitialFocus(firstFocus, allTiles.size)
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.pause_customize),
        icon = Icons.Filled.DashboardCustomize,
        maxWidth = 760.dp,
    ) {
        Column(modifier = Modifier.weight(1f, fill = false).padding(16.dp)) {
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                allTiles.forEachIndexed { idx, tile ->
                    val isLockedSettings = tile.key == "settings"
                    val visible = isLockedSettings || (!hiddenKeys.contains(tile.key) && (!tile.extendedOnly || isExtended || pinnedKeys.contains(tile.key)))
                    val rowSrc = remember(tile.key) { MutableInteractionSource() }
                    val upSrc = remember(tile.key) { MutableInteractionSource() }
                    val downSrc = remember(tile.key) { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface2)
                            .let { if (idx == 0) it.focusRequester(firstFocus) else it }
                            .stormTvFocusRing(rowSrc, shape = RoundedCornerShape(10.dp))
                            .clickable(interactionSource = rowSrc, indication = LocalIndication.current, enabled = !isLockedSettings) { onToggleVisible(tile) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(colors.surface).border(1.dp, colors.line, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("#${idx + 1}", color = colors.text2, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(tile.icon, contentDescription = null, tint = if (tile.destructive) colors.red else colors.green, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tile.label, color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Icon(
                            Icons.Filled.KeyboardArrowUp,
                            contentDescription = null,
                            tint = if (idx > 0) colors.text else colors.text2.copy(alpha = 0.35f),
                            modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp))
                                .stormTvFocusRing(upSrc, shape = RoundedCornerShape(6.dp))
                                .clickable(interactionSource = upSrc, indication = LocalIndication.current, enabled = idx > 0) { onMoveTile(idx, -1) }.padding(2.dp),
                        )
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = if (idx < allTiles.lastIndex) colors.text else colors.text2.copy(alpha = 0.35f),
                            modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp))
                                .stormTvFocusRing(downSrc, shape = RoundedCornerShape(6.dp))
                                .clickable(interactionSource = downSrc, indication = LocalIndication.current, enabled = idx < allTiles.lastIndex) { onMoveTile(idx, 1) }.padding(2.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        if (isLockedSettings) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.text2, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        StormDsSwitch(checked = visible, enabled = !isLockedSettings, onCheckedChange = { if (!isLockedSettings) onToggleVisible(tile) })
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            val resetSrc = remember { MutableInteractionSource() }
            val doneSrc = remember { MutableInteractionSource() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(colors.surface2)
                        .stormTvFocusRing(resetSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = resetSrc, indication = LocalIndication.current, onClick = onResetAll).padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.reset), color = colors.text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(colors.green)
                        .stormTvFocusRing(doneSrc, shape = RoundedCornerShape(10.dp))
                        .clickable(interactionSource = doneSrc, indication = LocalIndication.current, onClick = onDismiss).padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(R.string.confirm), color = Color(0xFF05060A), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
            }
        }
    }
}
