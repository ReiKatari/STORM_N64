package com.stormn64.emulator.ui.settings

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.model.GamepadAxisBinding
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.ui.emulator.overlay.N64ButtonStyle
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.watermelon

@Composable
internal fun Mini3DCap(
    letter: String,
    capColors: Pair<Color, Color>,
    borderGlow: Color,
) {
    val labelColor = if (capColors.first.luminance() > 0.62f) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    Box(
        modifier = Modifier
            .size(25.dp)
            .clip(CircleShape)
            .background(capColors.second.copy(alpha = 0.78f))
            .padding(bottom = 1.5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(capColors.first, capColors.second)))
                .border(1.2.dp, borderGlow.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.75f)
                    .fillMaxHeight(0.42f)
                    .padding(top = 1.5.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.Transparent))),
            )
            Text(
                text = letter,
                color = labelColor,
                fontFamily = SpaceGrotesk,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
internal fun InputSectionHeader(
    title: String,
    icon: ImageVector,
    accent: Color,
) {
    val colors = watermelon
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        }
        Text(
            text = title,
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.45f), Color.Transparent))),
        )
    }
}

private data class CapSpec(
    val colors: Pair<Color, Color>,
    val shape: Shape,
    val textLabel: String?,
    val icon: ImageVector?,
    val isFace: Boolean = false,
)

@Composable
internal fun ConsoleButtonCap3D(
    action: PhysicalAction,
    style: N64ButtonStyle,
    size: Dp,
    isHighlighted: Boolean = false,
) {
    val colors = watermelon
    val neutralTop = if (colors.isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
    val neutralBot = if (colors.isDark) Color(0xFF1E293B) else Color(0xFFCBD5E1)
    val shoulderTop = style.shoulderTop
    val shoulderBot = style.shoulderBottom

    val spec = when (action) {
        PhysicalAction.A -> CapSpec(style.btnATop to style.btnABottom, CircleShape, "A", null, isFace = true)
        PhysicalAction.B -> CapSpec(style.btnBTop to style.btnBBottom, CircleShape, "B", null, isFace = true)
        PhysicalAction.Z -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(11.dp), "Z", null, isFace = true)
        PhysicalAction.L -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(11.dp), "L", null)
        PhysicalAction.R -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(11.dp), "R", null)
        PhysicalAction.C_UP -> CapSpec(Color(0xFFFACC15) to Color(0xFFCA8A04), CircleShape, "CU", null, isFace = true)
        PhysicalAction.C_DOWN -> CapSpec(Color(0xFFFACC15) to Color(0xFFCA8A04), CircleShape, "CD", null, isFace = true)
        PhysicalAction.C_LEFT -> CapSpec(Color(0xFFFACC15) to Color(0xFFCA8A04), CircleShape, "CL", null, isFace = true)
        PhysicalAction.C_RIGHT -> CapSpec(Color(0xFFFACC15) to Color(0xFFCA8A04), CircleShape, "CR", null, isFace = true)
        PhysicalAction.TURBO_A -> CapSpec(style.btnATop to style.btnABottom, CircleShape, "TA", null, isFace = true)
        PhysicalAction.TURBO_B -> CapSpec(style.btnBTop to style.btnBBottom, CircleShape, "TB", null, isFace = true)
        PhysicalAction.UP -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowUp)
        PhysicalAction.DOWN -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowDown)
        PhysicalAction.LEFT -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowLeft)
        PhysicalAction.RIGHT -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.KeyboardArrowRight)
        PhysicalAction.START -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), "ST", null)
        PhysicalAction.DD_FLIP -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), null, Icons.Filled.Cached)
        PhysicalAction.DD_EJECT -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), null, Icons.Filled.Eject)
        PhysicalAction.ALECK_COIN -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), null, Icons.Filled.MonetizationOn)
        PhysicalAction.ALECK_TEST -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), "TST", null)
        PhysicalAction.ALECK_SERVICE -> CapSpec(shoulderTop to shoulderBot, RoundedCornerShape(10.dp), "SRV", null)
        PhysicalAction.POWER -> CapSpec(neutralTop to neutralBot, RoundedCornerShape(10.dp), null, Icons.Filled.PowerSettingsNew)
        PhysicalAction.FAST_FORWARD, PhysicalAction.HOLD_FAST_FORWARD -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.FastForward)
        PhysicalAction.REWIND -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.FastRewind)
        PhysicalAction.QUICK_SAVE -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.Save)
        PhysicalAction.QUICK_LOAD -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.FolderOpen)
        else -> CapSpec(colors.surface3 to colors.surface2, RoundedCornerShape(11.dp), null, Icons.Filled.Gamepad)
    }

    val isConsole = action in CONSOLE_ACTIONS || action in N64_EXTRA_ACTIONS
    val rimColor = when {
        isHighlighted -> colors.green
        spec.isFace -> style.glow.copy(alpha = 0.88f)
        isConsole -> style.glow.copy(alpha = 0.50f)
        else -> colors.green.copy(alpha = 0.45f)
    }
    val fgColor = when {
        spec.isFace || isConsole -> if (spec.colors.first.luminance() > 0.62f) Color(0xFF0F172A) else Color(0xFFF8FAFC)
        else -> colors.green
    }

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        if (spec.isFace || isHighlighted) {
            val glowColor = if (isHighlighted) colors.green else style.glow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.radialGradient(listOf(glowColor.copy(alpha = 0.34f), Color.Transparent)), spec.shape),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .clip(spec.shape)
                .background(spec.colors.second.copy(alpha = 0.85f))
                .padding(bottom = 2.5.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(spec.shape)
                    .background(Brush.verticalGradient(listOf(spec.colors.first, spec.colors.second)))
                    .border(if (isHighlighted) 1.8.dp else 1.2.dp, rimColor, spec.shape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(0.78f)
                        .fillMaxHeight(0.45f)
                        .padding(top = 2.dp)
                        .clip(spec.shape)
                        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.Transparent))),
                )
                if (spec.textLabel != null) {
                    Text(
                        text = spec.textLabel,
                        color = fgColor,
                        fontFamily = SpaceGrotesk,
                        fontSize = if (spec.textLabel.length > 1) 11.5.sp else 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                } else if (spec.icon != null) {
                    Icon(spec.icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
internal fun InputRow3D(
    action: PhysicalAction,
    keyCode: Int,
    style: N64ButtonStyle,
    isBeingConfigured: Boolean,
    onClick: () -> Unit,
    onClearClick: () -> Unit,
) {
    val colors = watermelon
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.38f else 0.10f))
            .padding(bottom = 2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        if (isBeingConfigured) listOf(colors.surface3, colors.surface2) else listOf(colors.surface2, colors.surface),
                    ),
                )
                .border(
                    width = if (isBeingConfigured) 2.dp else 1.dp,
                    color = if (isBeingConfigured) colors.green else colors.line,
                    shape = shape,
                )
                .clickable(onClick = onClick)
                .padding(start = 12.dp, top = 10.dp, end = 10.dp, bottom = 10.dp),
        ) {
            ConsoleButtonCap3D(
                action = action,
                style = style,
                size = 42.dp,
                isHighlighted = isBeingConfigured,
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = actionLabel(action),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isBeingConfigured) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.greenDim)
                            .border(1.dp, colors.green, RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.input_press_any),
                            color = colors.green,
                            fontFamily = SpaceGrotesk,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                } else if (keyCode == 0) {
                    UnmappedDashedChip(stringResource(R.string.input_not_set))
                } else {
                    PhysicalKeycapChip3D(keyCode = keyCode)
                }
            }

            if (keyCode != 0 && !isBeingConfigured) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.surface3.copy(alpha = 0.72f))
                        .border(1.dp, colors.line, CircleShape)
                        .clickable(onClick = onClearClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = null,
                        tint = colors.text,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun UnmappedDashedChip(text: String) {
    val colors = watermelon
    val dashColor = colors.text2.copy(alpha = 0.55f)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(colors.surface.copy(alpha = 0.45f))
            .drawBehind {
                drawRoundRect(
                    color = dashColor,
                    cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                    ),
                )
            }
            .padding(horizontal = 9.dp, vertical = 3.5.dp),
    ) {
        Text(text = text, color = colors.text2, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun PhysicalKeycapChip3D(keyCode: Int) {
    val colors = watermelon
    val chipShape = RoundedCornerShape(7.dp)
    val (icon, label) = remember(keyCode) { formatKeyCodeChip(keyCode) }

    Box(
        modifier = Modifier
            .clip(chipShape)
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.55f else 0.16f))
            .padding(bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(chipShape)
                .background(Brush.verticalGradient(listOf(colors.surface3, colors.surface2)))
                .border(1.dp, colors.green.copy(alpha = 0.42f), chipShape)
                .padding(horizontal = 8.dp, vertical = 3.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = null, tint = colors.green, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                color = colors.text,
                fontFamily = SpaceGrotesk,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatKeyCodeChip(keyCode: Int): Pair<ImageVector, String> {
    if (GamepadAxisBinding.isAxis(keyCode)) {
        return Icons.Filled.SportsEsports to GamepadAxisBinding.formatAxisChip(keyCode)
    }
    if (keyCode == KeyEvent.KEYCODE_BUTTON_THUMBL) return Icons.Filled.Gamepad to "L3"
    if (keyCode == KeyEvent.KEYCODE_BUTTON_THUMBR) return Icons.Filled.Gamepad to "R3"
    val raw = KeyEvent.keyCodeToString(keyCode)
    val isGamepad = raw.contains("BUTTON_") || raw.contains("DPAD_")
    val clean = raw
        .replace("KEYCODE_", "")
        .replace("BUTTON_", "")
        .replace("_", " ")
        .trim()
        .ifBlank { "#$keyCode" }
    val icon = if (isGamepad) Icons.Filled.Gamepad else Icons.Filled.Keyboard
    return icon to clean
}

@Composable
internal fun actionLabel(action: PhysicalAction): String = when (action) {
    PhysicalAction.Z -> "Z"
    PhysicalAction.L -> "L"
    PhysicalAction.R -> "R"
    PhysicalAction.C_UP -> "C-Up"
    PhysicalAction.C_DOWN -> "C-Down"
    PhysicalAction.C_LEFT -> "C-Left"
    PhysicalAction.C_RIGHT -> "C-Right"
    else -> stringResource(actionLabelRes(action))
}
