package com.stormn64.emulator.ui.settings

import android.hardware.input.InputManager
import android.view.InputDevice
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.ui.common.StormDsPreferenceCard
import com.stormn64.emulator.ui.common.StormDsSeekBarPreferenceCard
import com.stormn64.emulator.ui.common.StormDsSwitchPreferenceCard

@Composable
internal fun PlayerPortExtraControls(
    activePlayer: Int,
    refreshTick: Int,
    onMutated: () -> Unit,
) {
    val context = LocalContext.current
    val connectedPads = remember(refreshTick, activePlayer) {
        val im = context.getSystemService(InputManager::class.java)
        im?.inputDeviceIds?.toList()?.mapNotNull { id ->
            val dev = im.getInputDevice(id) ?: return@mapNotNull null
            if (dev.isVirtual) return@mapNotNull null
            val src = dev.sources
            val isPad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (!isPad) return@mapNotNull null
            dev.descriptor.orEmpty() to (dev.name?.trim().orEmpty().ifBlank { "Gamepad #${dev.id}" })
        } ?: emptyList()
    }
    val assignedDesc = remember(refreshTick, activePlayer) {
        N64GamepadPortPrefs.getPlayerDeviceDescriptor(context, activePlayer)
    }
    val assignedLabel = remember(assignedDesc, connectedPads) {
        if (assignedDesc.isBlank()) "Auto"
        else connectedPads.firstOrNull { it.first == assignedDesc }?.second ?: assignedDesc.take(18)
    }
    StormDsPreferenceCard(
        title = "${stringResource(R.string.input_assigned_controller)} (${activePlayer + 1}P)",
        summary = assignedLabel,
        horizontalPadding = 0.dp,
        onClick = {
            val options = listOf("") + connectedPads.map { it.first }
            val idx = options.indexOf(assignedDesc).coerceAtLeast(0)
            N64GamepadPortPrefs.setPlayerDeviceDescriptor(context, activePlayer, options[(idx + 1) % options.size])
            onMutated()
        },
    )
    val vib = remember(refreshTick, activePlayer) {
        N64GamepadPortPrefs.isPlayerVibrationEnabled(context, activePlayer)
    }
    StormDsSwitchPreferenceCard(
        title = "${stringResource(R.string.overlay_haptics)} (${activePlayer + 1}P)",
        summary = stringResource(R.string.sensor_rumble),
        checked = vib,
        horizontalPadding = 0.dp,
        onCheckedChange = {
            N64GamepadPortPrefs.setPlayerVibrationEnabled(context, activePlayer, it)
            onMutated()
        },
    )
    val dzPct = remember(refreshTick, activePlayer, N64Prefs.coreConfigState.value.analogDeadzonePercent) {
        N64GamepadPortPrefs.getPlayerDeadzonePercent(context, activePlayer)
    }
    StormDsSeekBarPreferenceCard(
        title = "${stringResource(R.string.gamepad_deadzone_title)} (${activePlayer + 1}P)",
        valueText = "$dzPct%",
        value = dzPct.toFloat(),
        valueRange = 0f..35f,
        steps = 34,
        formatValue = { "${kotlin.math.round(it).toInt().coerceIn(0, 35)}%" },
        horizontalPadding = 0.dp,
        onValueChangeFinished = { v ->
            N64GamepadPortPrefs.setPlayerDeadzonePercent(context, activePlayer, kotlin.math.round(v).toInt().coerceIn(0, 35))
            onMutated()
        },
    )
}

@Composable
internal fun PlayerTurboRateCard(
    activePlayer: Int,
    refreshTick: Int,
    onMutated: () -> Unit,
) {
    val context = LocalContext.current
    val hz = remember(refreshTick, activePlayer, N64Prefs.coreConfigState.value.turboRateHz) {
        N64GamepadPortPrefs.getPlayerTurboRateHz(context, activePlayer)
    }
    StormDsSeekBarPreferenceCard(
        title = "${stringResource(R.string.ctrl_turbo_rate)} (${activePlayer + 1}P)",
        valueText = "$hz Hz",
        value = hz.toFloat(),
        valueRange = 5f..30f,
        steps = 24,
        formatValue = { "${kotlin.math.round(it).toInt().coerceIn(5, 30)} Hz" },
        horizontalPadding = 0.dp,
        onValueChangeFinished = { v ->
            N64GamepadPortPrefs.setPlayerTurboRateHz(context, activePlayer, kotlin.math.round(v).toInt().coerceIn(5, 30))
            onMutated()
        },
    )
}
