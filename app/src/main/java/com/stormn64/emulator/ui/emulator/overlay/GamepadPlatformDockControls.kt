package com.stormn64.emulator.ui.emulator.overlay
import androidx.compose.material.IconButton

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eject
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import com.stormn64.emulator.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import ru.stormgames.n64.NativeCore

internal fun hasSystemExtraControls(
    system: ConsoleSystem,
    ddMouseActive: Boolean = false,
): Boolean = ddMouseActive || system == ConsoleSystem.N64DD

private data class SystemToggleSpec(
    val icon: ImageVector,
    val tag: String,
    val accent: Color,
)

private fun resolveSystemToggleSpec(
    system: ConsoleSystem,
    ddMouseActive: Boolean,
): SystemToggleSpec = when (system) {
    ConsoleSystem.N64DD -> SystemToggleSpec(
        icon = if (ddMouseActive) Icons.Filled.Mouse else Icons.Filled.Album,
        tag = "64DD",
        accent = if (ddMouseActive) Color(0xFF00E5FF) else Color(0xFFF43F5E),
    )
    ConsoleSystem.IQUE -> SystemToggleSpec(Icons.Filled.Home, "iQue", Color(0xFF2DD4BF))
    ConsoleSystem.ALECK64 -> SystemToggleSpec(Icons.Filled.VideogameAsset, "ALECK", Color(0xFFFACC15))
    else -> SystemToggleSpec(Icons.Filled.VideogameAsset, "N64", Color(0xFF38BDF8))
}

@Composable
internal fun DockCompactBadge(text: String, color: Color, maxWidthDp: Dp = 76.dp) {
    Box(
        modifier = Modifier
            .widthIn(max = maxWidthDp)
            .clip(RoundedCornerShape(7.dp))
            .background(Color(0xBB111827))
            .border(0.8.dp, color.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontFamily = WatermelonMono, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun DockChipButton(
    label: String,
    accent: Color,
    active: Boolean = false,
    icon: ImageVector? = null,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) accent.copy(alpha = 0.25f) else Color(0xCC111827))
            .border(0.9.dp, if (active) accent else accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = if (compact) 3.5.dp else 4.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(if (compact) 11.dp else 12.dp))
        Text(label, color = if (active) accent else Color.White, fontFamily = WatermelonMono, fontSize = if (compact) 8.5.sp else 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
internal fun StormDrawerIconButton(
    icon: ImageVector,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    onClick: () -> Unit,
    sizeDp: Dp = 40.dp,
    iconSizeDp: Dp = 20.dp,
    hotkeyStyle: String = "circle",
    pulseWhenActive: Boolean = false,
    gestureModifier: Modifier? = null,
    contentDescription: String? = null,
) {
    val shape = remember(hotkeyStyle) { OverlayCustomizationKit.resolveHotkeyShape(hotkeyStyle) }
    val isMinimal = hotkeyStyle.equals("minimal", ignoreCase = true)
    val activeAccent = if (pulseWhenActive && accent == Color(0xFFA855F7)) Color(0xFF00E5FF) else lerp(borderGlow, accent, 0.35f)

    val glowAlpha by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyGlowAlpha",
    )
    val scaleAnim by animateFloatAsState(
        targetValue = if (active) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyScale",
    )
    val idleBg = if (isMinimal) Color(0x55111827) else Color(0xCC111827)
    val bgColor by animateColorAsState(
        targetValue = if (active) lerp(idleBg, activeAccent, 0.30f) else idleBg,
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) activeAccent else borderGlow.copy(alpha = 0.44f),
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyBorder",
    )
    val tintColor by animateColorAsState(
        targetValue = if (active) lerp(activeAccent, Color.White, 0.25f) else accent,
        animationSpec = tween(durationMillis = 220),
        label = "hotkeyTint",
    )

    val pulseAlpha = if (active && pulseWhenActive) {
        val transition = rememberInfiniteTransition(label = "hotkeyPulse")
        val p by transition.animateFloat(
            initialValue = 0.48f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "hotkeyPulsePhase",
        )
        p
    } else {
        1.0f
    }

    val clickMod = gestureModifier ?: Modifier.clickable(onClick = onClick)
    Box(
        modifier = Modifier
            .size(sizeDp)
            .semantics {
                if (!contentDescription.isNullOrBlank()) {
                    this.contentDescription = contentDescription
                }
            }
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .drawBehind {
                if (glowAlpha > 0.01f) {
                    val haloR = size.minDimension * (0.68f + 0.14f * pulseAlpha)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeAccent.copy(alpha = 0.42f * glowAlpha * pulseAlpha), Color.Transparent),
                            center = center,
                            radius = haloR,
                        ),
                        radius = haloR,
                        center = center,
                    )
                }
            }
            .clip(shape)
            .background(bgColor)
            .border(if (active) 1.6.dp else 1.0.dp, borderColor, shape)
            .then(clickMod),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tintColor, modifier = Modifier.size(iconSizeDp))
    }
}

@Composable
internal fun SystemControlsToggleButton(
    system: ConsoleSystem,
    ddMouseActive: Boolean,
    borderGlow: Color,
    expanded: Boolean,
    hotkeyStyle: String,
    onClick: () -> Unit,
    pillMode: Boolean = false,
    sizeDp: Dp = 34.dp,
    iconSizeDp: Dp = 18.dp,
) {
    val spec = remember(system, ddMouseActive) { resolveSystemToggleSpec(system, ddMouseActive) }
    if (pillMode) {
        val pillShape = RoundedCornerShape(9.dp)
        Row(
            modifier = Modifier
                .height(28.dp)
                .clip(pillShape)
                .background(if (expanded) borderGlow.copy(alpha = 0.28f) else Color(0xCC111827))
                .border(if (expanded) 1.4.dp else 1.0.dp, if (expanded) borderGlow else spec.accent.copy(alpha = 0.58f), pillShape)
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(spec.icon, contentDescription = spec.tag, tint = if (expanded) borderGlow else spec.accent, modifier = Modifier.size(13.dp))
            Text(spec.tag, color = if (expanded) borderGlow else Color.White, fontFamily = WatermelonMono, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = spec.tag, tint = if (expanded) borderGlow else spec.accent, modifier = Modifier.size(12.dp))
        }
        return
    }
    val shape = remember(hotkeyStyle) { OverlayCustomizationKit.resolveHotkeyShape(hotkeyStyle) }
    val isMinimal = hotkeyStyle.equals("minimal", ignoreCase = true)
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(shape)
            .background(if (expanded) borderGlow.copy(alpha = 0.28f) else if (isMinimal) Color(0x55111827) else Color(0xCC111827))
            .border(if (expanded) 1.5.dp else 1.0.dp, if (expanded) borderGlow else spec.accent.copy(alpha = 0.58f), shape)
            .clickable(onClick = onClick),
    ) {
        Icon(spec.icon, contentDescription = spec.tag, tint = if (expanded) borderGlow else spec.accent, modifier = Modifier.align(Alignment.Center).size(iconSizeDp))
        Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = spec.tag, tint = if (expanded) borderGlow else spec.accent, modifier = Modifier.align(Alignment.BottomEnd).padding(2.dp).size(9.dp))
    }
}

@Composable
internal fun PlatformControlsPopupCard(
    system: ConsoleSystem,
    ddMouseActive: Boolean,
    glow: Color,
    actions: DockActionCallbacks,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xEB0B101D))
            .border(1.dp, glow.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(system.label, color = Color.White, fontFamily = SpaceGrotesk, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp).clickable(onClick = onDismiss))
        }

        if (system == ConsoleSystem.N64DD) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DockChipButton("EJECT", Color(0xFFF43F5E), icon = Icons.Filled.Eject, compact = true) {
                    actions.onDdEjectInsert?.invoke() ?: actions.onPulseCoreKey?.invoke(NativeCore.KEY_DD_EJECT)
                }
                DockChipButton("FLIP", Color(0xFF38BDF8), icon = Icons.Filled.Cached, compact = true) {
                    actions.onDdFlipSide?.invoke() ?: actions.onPulseCoreKey?.invoke(NativeCore.KEY_DD_FLIP)
                }
                DockChipButton("MOUSE", Color(0xFF00E5FF), active = ddMouseActive, icon = Icons.Filled.Mouse, compact = true) {
                    actions.onToggleDdMouseMode?.invoke()
                }
            }
        }

        if (system == ConsoleSystem.IQUE) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DockChipButton("HOME", Color(0xFF2DD4BF), icon = Icons.Filled.Home) {
                    actions.onIqueHome?.invoke() ?: actions.onPulseCoreKey?.invoke(NativeCore.KEY_POWER)
                }
            }
        }

        if (system == ConsoleSystem.ALECK64) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DockChipButton("COIN", Color(0xFFFACC15), icon = Icons.Filled.MonetizationOn, compact = true) {
                    actions.onAleckCoin?.invoke() ?: actions.onPulseCoreKey?.invoke(NativeCore.KEY_ALECK_COIN)
                }
                DockChipButton("2P", Color(0xFF10B981), icon = Icons.Filled.PlayArrow, compact = true) {
                    actions.onAleckStart2p?.invoke()
                }
                DockChipButton("TEST", Color(0xFF38BDF8), icon = Icons.Filled.Build, compact = true) {
                    actions.onAleckTest?.invoke() ?: actions.onPulseCoreKey?.invoke(NativeCore.KEY_ALECK_TEST)
                }
                DockChipButton("SERVICE", Color(0xFFA855F7), icon = Icons.Filled.Tune, compact = true) {
                    actions.onAleckService?.invoke() ?: actions.onPulseCoreKey?.invoke(NativeCore.KEY_ALECK_SERVICE)
                }
            }
        }
    }
}
