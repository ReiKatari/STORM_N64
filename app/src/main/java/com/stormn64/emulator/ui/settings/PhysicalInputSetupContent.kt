package com.stormn64.emulator.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormn64.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormn64.emulator.ui.emulator.overlay.N64ButtonStyle
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon

internal val CONSOLE_ACTIONS = listOf(
    PhysicalAction.UP,
    PhysicalAction.DOWN,
    PhysicalAction.LEFT,
    PhysicalAction.RIGHT,
    PhysicalAction.A,
    PhysicalAction.B,
    PhysicalAction.Z,
    PhysicalAction.L,
    PhysicalAction.R,
    PhysicalAction.C_UP,
    PhysicalAction.C_DOWN,
    PhysicalAction.C_LEFT,
    PhysicalAction.C_RIGHT,
    PhysicalAction.START,
)

internal val TURBO_ACTIONS = listOf(
    PhysicalAction.TURBO_A,
    PhysicalAction.TURBO_B,
)

internal val N64_EXTRA_ACTIONS = listOf(
    PhysicalAction.DD_FLIP,
    PhysicalAction.DD_EJECT,
    PhysicalAction.ALECK_COIN,
    PhysicalAction.ALECK_TEST,
    PhysicalAction.ALECK_SERVICE,
    PhysicalAction.POWER,
)

internal val HOTKEY_ACTIONS = listOf(
    PhysicalAction.OPEN_MENU,
    PhysicalAction.FAST_FORWARD,
    PhysicalAction.HOLD_FAST_FORWARD,
    PhysicalAction.REWIND,
    PhysicalAction.SLOW_MOTION,
    PhysicalAction.FRAME_ADVANCE,
    PhysicalAction.QUICK_SAVE,
    PhysicalAction.QUICK_LOAD,
    PhysicalAction.SAVE_SLOT_PREV,
    PhysicalAction.SAVE_SLOT_NEXT,
    PhysicalAction.TAKE_SCREENSHOT,
    PhysicalAction.TOGGLE_SOFT_INPUT,
    PhysicalAction.SCREEN_VIEW_LOCK,
    PhysicalAction.LOCK_ROTATION,
    PhysicalAction.CYCLE_LAYOUT,
    PhysicalAction.RESET_ROM,
)

@Composable
fun PhysicalInputSetupContent(
    awaitingAction: PhysicalAction?,
    selectedPlayer: Int = 0,
    onSelectPlayer: (Int) -> Unit = {},
    onStartBind: (PhysicalAction) -> Unit,
    onCancelBind: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    var activePlayer by remember { mutableIntStateOf(selectedPlayer.coerceIn(0, N64GamepadPortPrefs.MAX_PLAYERS - 1)) }
    LaunchedEffect(selectedPlayer) {
        activePlayer = selectedPlayer.coerceIn(0, N64GamepadPortPrefs.MAX_PLAYERS - 1)
    }
    DisposableEffect(context) {
        val unregister = N64GamepadPortPrefs.registerGamepadChangeListener(context) { refreshTick++ }
        onDispose { unregister() }
    }
    val activeStyle = remember(N64Prefs.overlayStateFor(ConsoleSystem.N64).value.buttonStyle) {
        ButtonThemeManager.resolve(N64Prefs.overlayStateFor(ConsoleSystem.N64).value.buttonStyle)
    }

    val keyMapRev = N64Prefs.keyMapRevisionState.intValue
    val playerActions = if (activePlayer == 0) PhysicalAction.entries else CONSOLE_ACTIONS + TURBO_ACTIONS
    val mappedCount = remember(refreshTick, awaitingAction, activePlayer, keyMapRev) {
        playerActions.count { N64GamepadPortPrefs.getPlayerKeyCodeForAction(context, activePlayer, action = it) != 0 }
    }
    val connectedPads = remember(refreshTick, keyMapRev) {
        N64GamepadPortPrefs.listConnectedGamepads(context)
    }
    val p1Accent = Color(0xFF00E5FF)
    val p2Accent = Color(0xFF10B981)
    val activeAccent = when (activePlayer) {
        0 -> p1Accent
        1 -> p2Accent
        else -> colors.green
    }
    val p1Pad = connectedPads.firstOrNull { it.assignedSlot == 0 }
    val p2Pad = connectedPads.firstOrNull { it.assignedSlot == 1 }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Stylized Player 1 (Cyan) & Player 2 (Emerald) Controller Port Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlayerPortCard3D(
                portLabel = stringResource(R.string.gamepad_p1_label),
                slotTag = "1P",
                accent = p1Accent,
                selected = activePlayer == 0,
                deviceName = p1Pad?.name ?: stringResource(R.string.gamepad_no_devices),
                connected = p1Pad != null,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (activePlayer != 0) {
                        activePlayer = 0
                        onSelectPlayer(0)
                        refreshTick++
                    }
                },
            )
            PlayerPortCard3D(
                portLabel = stringResource(R.string.gamepad_p2_label),
                slotTag = "2P",
                accent = p2Accent,
                selected = activePlayer == 1,
                deviceName = p2Pad?.name ?: stringResource(R.string.gamepad_p2_desc),
                connected = p2Pad != null,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (activePlayer != 1) {
                        activePlayer = 1
                        onSelectPlayer(1)
                        refreshTick++
                    }
                },
            )
        }

        // Secondary 3P/4P slots + One-tap Swap P1 <-> P2 + Connected BT/USB Devices Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (slot in 2 until N64GamepadPortPrefs.MAX_PLAYERS) {
                val isSelected = activePlayer == slot
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) colors.greenDim else colors.surface2)
                        .border(1.2.dp, if (isSelected) colors.green else colors.line, RoundedCornerShape(10.dp))
                        .clickable {
                            if (activePlayer != slot) {
                                activePlayer = slot
                                onSelectPlayer(slot)
                                refreshTick++
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${slot + 1}P",
                        color = if (isSelected) colors.green else colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.horizontalGradient(listOf(p1Accent.copy(alpha = 0.14f), p2Accent.copy(alpha = 0.14f))))
                    .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                    .clickable {
                        N64GamepadPortPrefs.swapPlayers1And2(context)
                        refreshTick++
                        Toast.makeText(context, context.getString(R.string.gamepad_swapped_toast), Toast.LENGTH_SHORT).show()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = p1Accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.gamepad_swap_players),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        ConnectedControllersCard(
            pads = connectedPads,
            p1Accent = p1Accent,
            p2Accent = p2Accent,
        )

        val coreCfgAll = N64Prefs.coreConfigState.value
        StormDsSeekBarPreferenceCard(
            title = stringResource(R.string.gamepad_deadzone_title),
            valueText = "${coreCfgAll.analogDeadzonePercent}%",
            value = coreCfgAll.analogDeadzonePercent.toFloat(),
            valueRange = 0f..35f,
            steps = 34,
            formatValue = { "${kotlin.math.round(it).toInt().coerceIn(0, 35)}%" },
            horizontalPadding = 0.dp,
            onValueChangeFinished = { v ->
                val pct = kotlin.math.round(v).toInt().coerceIn(0, 35)
                N64Prefs.updateCoreConfig { it.copy(analogDeadzonePercent = pct) }
            },
        )

        if (awaitingAction != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.greenDim)
                    .border(1.5.dp, colors.green, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                ConsoleButtonCap3D(
                    action = awaitingAction,
                    style = activeStyle,
                    size = 38.dp,
                    isHighlighted = true,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${actionLabel(awaitingAction)}: ${stringResource(R.string.input_press_any)}",
                        color = colors.green,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.input_waiting_sub),
                        color = colors.text2,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancelBind)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(stringResource(R.string.cancel), color = colors.text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        InputSummaryCard3D(
            mappedCount = mappedCount,
            totalCount = playerActions.size,
            style = activeStyle,
            onAutoMap = {
                N64GamepadPortPrefs.resetPlayerKeyMappings(context, activePlayer)
                refreshTick++
            },
            onClearAll = {
                N64GamepadPortPrefs.clearAllPlayerKeyMappings(context, activePlayer)
                refreshTick++
            },
        )

        InputSectionHeader(
            title = "${stringResource(R.string.input_group_console)} (${activePlayer + 1}P)",
            icon = Icons.Filled.SportsEsports,
            accent = activeAccent,
        )
        CONSOLE_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingAction, activePlayer, keyMapRev) {
                N64GamepadPortPrefs.getPlayerKeyCodeForAction(context, activePlayer, action)
            }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                style = activeStyle,
                isBeingConfigured = awaitingAction == action,
                onClick = { onStartBind(action) },
                onClearClick = {
                    N64GamepadPortPrefs.clearPlayerKeyCodeForAction(context, activePlayer, action)
                    refreshTick++
                },
            )
        }

        Spacer(Modifier.height(4.dp))

        InputSectionHeader(
            title = stringResource(R.string.ctrl_turbo_section),
            icon = Icons.Filled.Bolt,
            accent = Color(0xFFF59E0B),
        )
        if (activePlayer == 0) {
            val coreCfg = N64Prefs.coreConfigState.value
            StormDsSeekBarPreferenceCard(
                title = stringResource(R.string.ctrl_turbo_rate),
                valueText = "${coreCfg.turboRateHz} Hz",
                value = coreCfg.turboRateHz.toFloat(),
                valueRange = 5f..30f,
                steps = 24,
                formatValue = { "${kotlin.math.round(it).toInt().coerceIn(5, 30)} Hz" },
                horizontalPadding = 0.dp,
                onValueChangeFinished = { v ->
                    val hz = kotlin.math.round(v).toInt().coerceIn(5, 30)
                    N64Prefs.updateCoreConfig { it.copy(turboRateHz = hz) }
                },
            )
        }
        TURBO_ACTIONS.forEach { action ->
            val keyCode = remember(refreshTick, awaitingAction, activePlayer, keyMapRev) {
                N64GamepadPortPrefs.getPlayerKeyCodeForAction(context, activePlayer, action)
            }
            InputRow3D(
                action = action,
                keyCode = keyCode,
                style = activeStyle,
                isBeingConfigured = awaitingAction == action,
                onClick = { onStartBind(action) },
                onClearClick = {
                    N64GamepadPortPrefs.clearPlayerKeyCodeForAction(context, activePlayer, action)
                    refreshTick++
                },
            )
        }

        if (activePlayer == 0) {
            Spacer(Modifier.height(4.dp))

            InputSectionHeader(
                title = stringResource(R.string.input_group_n64_extras),
                icon = Icons.Filled.SportsEsports,
                accent = activeStyle.glow,
            )
            N64_EXTRA_ACTIONS.forEach { action ->
                val keyCode = remember(refreshTick, awaitingAction, activePlayer, keyMapRev) {
                    N64GamepadPortPrefs.getPlayerKeyCodeForAction(context, activePlayer, action)
                }
                InputRow3D(
                    action = action,
                    keyCode = keyCode,
                    style = activeStyle,
                    isBeingConfigured = awaitingAction == action,
                    onClick = { onStartBind(action) },
                    onClearClick = {
                        N64GamepadPortPrefs.clearPlayerKeyCodeForAction(context, activePlayer, action)
                        refreshTick++
                    },
                )
            }

            Spacer(Modifier.height(4.dp))

            InputSectionHeader(
                title = stringResource(R.string.input_group_hotkeys),
                icon = Icons.Filled.Bolt,
                accent = colors.green,
            )
            HOTKEY_ACTIONS.forEach { action ->
                val keyCode = remember(refreshTick, awaitingAction, activePlayer, keyMapRev) {
                    N64GamepadPortPrefs.getPlayerKeyCodeForAction(context, activePlayer, action)
                }
                InputRow3D(
                    action = action,
                    keyCode = keyCode,
                    style = activeStyle,
                    isBeingConfigured = awaitingAction == action,
                    onClick = { onStartBind(action) },
                    onClearClick = {
                        N64GamepadPortPrefs.clearPlayerKeyCodeForAction(context, activePlayer, action)
                        refreshTick++
                    },
                )
            }
        }
    }
}

@Composable
internal fun InputSummaryCard3D(
    mappedCount: Int,
    totalCount: Int,
    style: N64ButtonStyle,
    onAutoMap: () -> Unit,
    onClearAll: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.14f))
            .padding(bottom = 3.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(colors.surface2, colors.surface)))
                .border(1.2.dp, style.glow.copy(alpha = 0.45f), shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Mini3DCap("A", style.btnATop to style.btnABottom, style.glow)
                    Mini3DCap("B", style.btnBTop to style.btnBBottom, style.glow)
                    Mini3DCap("Z", style.shoulderTop to style.shoulderBottom, style.glow)
                    Mini3DCap("C", Color(0xFFFACC15) to Color(0xFFCA8A04), style.glow)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ctrl_gamepad),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green.copy(alpha = 0.40f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.input_mapped_count_fmt, mappedCount, totalCount),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Elevated3DActionButton(
                    label = stringResource(R.string.input_auto_map),
                    icon = Icons.Filled.AutoFixHigh,
                    accent = colors.green,
                    onClick = onAutoMap,
                    modifier = Modifier.weight(1f),
                )
                Elevated3DActionButton(
                    label = stringResource(R.string.input_clear_all),
                    icon = Icons.Filled.DeleteOutline,
                    accent = colors.red,
                    onClick = onClearAll,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun Elevated3DActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = if (colors.isDark) 0.25f else 0.16f))
            .padding(bottom = 2.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.18f), colors.surface2)))
                .border(1.1.dp, accent.copy(alpha = 0.55f), shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlayerPortCard3D(
    portLabel: String,
    slotTag: String,
    accent: Color,
    selected: Boolean,
    deviceName: String,
    connected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.22f) else colors.surface2)
            .padding(bottom = 2.5.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    if (selected) Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), colors.surface2))
                    else Brush.verticalGradient(listOf(colors.surface2, colors.surface)),
                )
                .border(if (selected) 1.6.dp else 1.dp, if (selected) accent else colors.line, shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (connected) accent else colors.text3.copy(alpha = 0.45f)),
                    )
                    Text(
                        text = portLabel,
                        color = if (selected) accent else colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accent.copy(alpha = if (selected) 0.22f else 0.10f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 1.5.dp),
                ) {
                    Text(
                        text = slotTag,
                        color = accent,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            Text(
                text = deviceName,
                color = if (connected) colors.text2 else colors.text3,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
