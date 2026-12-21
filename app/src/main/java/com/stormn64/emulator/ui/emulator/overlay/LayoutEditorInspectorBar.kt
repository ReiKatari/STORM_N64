@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.ui.emulator.overlay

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.CustomControlPos
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

private const val NUDGE_STEP_FRACTION = 0.005f

@Composable
internal fun editorElementLabel(el: EditorElement, system: ConsoleSystem): String = when (el) {
    EditorElement.ANALOG -> stringResource(R.string.layout_stick)
    EditorElement.DPAD -> stringResource(R.string.layout_dpad)
    EditorElement.C_BUTTONS -> "C-Pad"
    EditorElement.RIGHT_STICK -> stringResource(R.string.layout_rstick)
    EditorElement.AB_CLUSTER -> "A / B"
    EditorElement.BTN_A -> "A"
    EditorElement.BTN_B -> "B"
    EditorElement.TURBO_A -> "TA"
    EditorElement.TURBO_B -> "TB"
    EditorElement.SELECT -> "Z"
    EditorElement.START -> "START"
    EditorElement.SHOULDER_L -> "L"
    EditorElement.SHOULDER_R -> "R"
    EditorElement.PLAT_ACTION -> when (system) {
        ConsoleSystem.N64DD -> "64DD"
        ConsoleSystem.ALECK64 -> "COIN"
        ConsoleSystem.IQUE -> "HOME"
        else -> "EXT"
    }
    EditorElement.REWIND -> stringResource(R.string.qbtn_rewind)
    EditorElement.FAST_FORWARD -> stringResource(R.string.qbtn_ff)
    EditorElement.QUICK_SAVE -> stringResource(R.string.qbtn_qsave)
    EditorElement.QUICK_LOAD -> stringResource(R.string.qbtn_qload)
    EditorElement.SCREENSHOT -> stringResource(R.string.qbtn_screenshot)
    EditorElement.MENU -> stringResource(R.string.qbtn_menu)
}

internal fun hideEditorElement(profile: SystemOverlayProfile, el: EditorElement): SystemOverlayProfile = when (el) {
    EditorElement.ANALOG -> profile.copy(showLeftAnalog = false)
    EditorElement.DPAD -> profile.copy(showDpad = false)
    EditorElement.C_BUTTONS -> profile.copy(showCButtons = false)
    EditorElement.RIGHT_STICK -> profile.copy(showRightStick = false)
    EditorElement.AB_CLUSTER, EditorElement.BTN_A, EditorElement.BTN_B -> profile.copy(showABButtons = false)
    EditorElement.TURBO_A, EditorElement.TURBO_B -> profile.copy(showTurboButtons = false)
    EditorElement.SELECT, EditorElement.START -> profile.copy(showStartSelect = false)
    EditorElement.SHOULDER_L, EditorElement.SHOULDER_R -> profile.copy(showShoulders = false)
    EditorElement.PLAT_ACTION -> profile.copy(showPlatformActions = false)
    EditorElement.REWIND -> profile.copy(showRewindBtn = false)
    EditorElement.FAST_FORWARD -> profile.copy(showFastForwardBtn = false)
    EditorElement.QUICK_SAVE -> profile.copy(showQuickSaveBtn = false)
    EditorElement.QUICK_LOAD -> profile.copy(showQuickLoadBtn = false)
    EditorElement.SCREENSHOT -> profile.copy(showScreenshotBtn = false)
    EditorElement.MENU -> profile.copy(showMenuBtn = false)
}

@Composable
internal fun LayoutEditorInspectorBar(
    elementLabel: String,
    pos: CustomControlPos,
    opacityPercent: Int,
    onNudge: (dxFrac: Float, dyFrac: Float) -> Unit,
    onScaleChange: (Float) -> Unit,
    onOpacityChange: (Int) -> Unit,
    onHide: () -> Unit,
    onResetSelected: () -> Unit,
    onDone: () -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface.copy(alpha = 0.96f))
            .stormHorizontalSafePadding()
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = elementLabel,
                color = colors.green,
                fontFamily = WatermelonMono,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                maxLines = 1,
            )
            NudgeArrowBtn(Icons.AutoMirrored.Filled.KeyboardArrowLeft) { onNudge(-NUDGE_STEP_FRACTION, 0f) }
            NudgeArrowBtn(Icons.Filled.KeyboardArrowUp) { onNudge(0f, -NUDGE_STEP_FRACTION) }
            NudgeArrowBtn(Icons.Filled.KeyboardArrowDown) { onNudge(0f, NUDGE_STEP_FRACTION) }
            NudgeArrowBtn(Icons.AutoMirrored.Filled.KeyboardArrowRight) { onNudge(NUDGE_STEP_FRACTION, 0f) }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(7.dp))
                    .clickable(onClick = onResetSelected)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(stringResource(R.string.layout_reset_selected), color = colors.text, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.red.copy(alpha = 0.18f))
                    .border(1.dp, colors.red.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
                    .clickable(onClick = onHide)
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = colors.red, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(stringResource(R.string.layout_hide), color = colors.red, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.green)
                    .clickable(onClick = onDone)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(stringResource(R.string.layout_done), color = Color(0xFF05060A), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.layout_size_fmt, (pos.scale * 100f).roundToInt()),
                color = colors.text,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
            Slider(
                value = pos.scale.coerceIn(0.60f, 1.60f),
                onValueChange = { onScaleChange(it.coerceIn(0.60f, 1.60f)) },
                valueRange = 0.60f..1.60f,
                colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                modifier = Modifier.weight(1f).height(26.dp),
            )
            Text(
                "${stringResource(R.string.overlay_opacity)}: $opacityPercent%",
                color = colors.text,
                fontFamily = WatermelonMono,
                fontSize = 10.5.sp,
                maxLines = 1,
            )
            Slider(
                value = opacityPercent.toFloat().coerceIn(20f, 100f),
                onValueChange = { onOpacityChange(it.roundToInt().coerceIn(20, 100)) },
                valueRange = 20f..100f,
                colors = SliderDefaults.colors(thumbColor = Color(0xFF00E5FF), activeTrackColor = Color(0xFF00E5FF)),
                modifier = Modifier.weight(0.9f).height(26.dp),
            )
        }
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.green.copy(alpha = 0.35f)))
}

@Composable
private fun NudgeArrowBtn(icon: ImageVector, onClick: () -> Unit) {
    val colors = watermelon
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = colors.text, modifier = Modifier.size(16.dp))
    }
}
