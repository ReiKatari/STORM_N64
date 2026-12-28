package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import kotlin.math.roundToInt

internal enum class CButtonDir { UP, DOWN, LEFT, RIGHT }

@Composable
internal fun FloatingQuickActionButton(
    icon: ImageVector,
    center: Offset,
    radiusPx: Float,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    alpha: Float,
    onBoundsChanged: (Rect) -> Unit,
    hotkeyStyle: String = "circle",
    pulseWhenActive: Boolean = false,
    gestureModifier: Modifier? = null,
    contentDescription: String? = null,
    onClick: () -> Unit,
) {
    val density = LocalDensity.current
    val diameterDp = with(density) { (radiusPx * 2f).toDp() }
    val iconDp = with(density) { (radiusPx * 1.05f).toDp() }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressAnim by animateFloatAsState(if (isPressed) 1f else 0f, spring(stiffness = 780f, dampingRatio = 0.72f), label = "quickBtnPress")
    val activeAnim by animateFloatAsState(if (active) 1f else 0f, tween(220), label = "quickBtnActive")
    val pulsePhase = if (active && pulseWhenActive) {
        val t = rememberInfiniteTransition(label = "quickPulse")
        val p by t.animateFloat(
            initialValue = 0.50f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "quickPulsePhase",
        )
        p
    } else {
        1.0f
    }
    val hkShape = remember(hotkeyStyle) { OverlayCustomizationKit.resolveHotkeyShape(hotkeyStyle) }
    val isMinimalHk = hotkeyStyle == "minimal"
    val idleTop = if (isMinimalHk) Color(0x550A0E1A) else Color(0xD81A2236)
    val bgTop by animateColorAsState(if (active) accent.copy(alpha = 0.45f) else idleTop, tween(220), label = "quickBgTop")
    val borderCol by animateColorAsState(if (active || isPressed) accent else borderGlow.copy(alpha = 0.58f), tween(220), label = "quickBorder")
    val iconTint by animateColorAsState(if (active || isPressed) accent else Color.White, tween(220), label = "quickTint")
    val bgBrush = Brush.verticalGradient(listOf(bgTop, if (isMinimalHk && !active) Color(0x550A0E1A) else Color(0xDD090C14)))
    val pressDepthPx = with(density) { 2.2.dp.toPx() }
    val clickMod = gestureModifier ?: Modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - radiusPx).roundToInt(), (center.y - radiusPx).roundToInt()) }
            .size(diameterDp)
            .semantics {
                if (!contentDescription.isNullOrBlank()) {
                    this.contentDescription = contentDescription
                }
            }
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInParent()) }
            .graphicsLayer {
                val s = (1f + 0.05f * activeAnim) * (1f - 0.08f * pressAnim)
                scaleX = s; scaleY = s; translationY = pressDepthPx * pressAnim
            }
            .drawBehind {
                if (pressAnim > 0.01f || activeAnim > 0.01f) {
                    val intensity = maxOf(0.55f * activeAnim * pulsePhase, pressAnim)
                    val ringR = radiusPx * (1.06f + 0.24f * maxOf(pressAnim, activeAnim * pulsePhase * 0.6f))
                    drawCircle(
                        brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.38f * intensity), Color.Transparent), Offset(radiusPx, radiusPx), ringR),
                        radius = ringR,
                    )
                }
            }
            .alpha(lerpFloat(alpha.coerceIn(0.45f, 0.96f), 1f, activeAnim))
            .shadow(if (isMinimalHk) 0.dp else if (active) 10.dp else 5.dp, hkShape, spotColor = if (active) accent else borderGlow)
            .clip(hkShape)
            .background(bgBrush)
            .border(if (active || isPressed) 1.8.dp else 1.1.dp, borderCol, hkShape)
            .then(clickMod),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = iconTint, modifier = Modifier.size(iconDp))
    }
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

@Composable
internal fun N64FaceCircleButton(
    label: String,
    center: Offset,
    radius: Float,
    topColor: Color,
    bottomColor: Color,
    borderGlow: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 6.dp.toPx() }
    val boxR = radius + padPx
    val boxDp = with(density) { (boxR * 2f).toDp() }
    val skirtDepthPx = with(density) { 4.8.dp.toPx() }.coerceAtMost(radius * 0.20f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = 780f, dampingRatio = 0.72f), label = "faceBtn_$label")
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.5.dp.toPx() }
    val skirtDark = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.60f) }
    val skirtMid = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxR).roundToInt(), (center.y - boxR).roundToInt()) }
            .size(boxDp)
            .drawBehind {
                val c = Offset(boxR, boxR)
                val capY = c.y + skirtDepthPx * 0.80f * pressAnim
                val capR = radius * (1f - 0.032f * pressAnim)

                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xD8030509), Color(0x90070B12), Color.Transparent), Offset(c.x, c.y + skirtDepthPx * 0.45f), radius + padPx * 0.88f),
                    radius = radius + padPx * 0.88f,
                    center = Offset(c.x, c.y + skirtDepthPx * 0.45f),
                )
                drawCircle(lerp(Color.White.copy(alpha = 0.16f), borderGlow.copy(alpha = 0.60f), pressAnim), radius + 1.8f, Offset(c.x, c.y + skirtDepthPx * 0.35f), style = Stroke(width = 1.7f))

                if (pressAnim > 0.01f) {
                    val glowR = radius * (1.18f + 0.14f * pressAnim)
                    drawCircle(Brush.radialGradient(listOf(borderGlow.copy(alpha = 0.48f * pressAnim), Color.Transparent), Offset(c.x, capY), glowR), glowR, Offset(c.x, capY))
                }

                val baseSkirtY = c.y + skirtDepthPx * (1f - 0.12f * pressAnim)
                drawCircle(Color.Black.copy(alpha = 0.58f), capR * 1.01f, Offset(c.x, baseSkirtY + 2f))
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawCircle(lerp(skirtMid, skirtDark, t), capR, Offset(c.x, capY + (baseSkirtY - capY) * t))
                }

                val capCenter = Offset(c.x, capY)
                drawCircle(Brush.verticalGradient(listOf(lerp(topColor, Color.White, 0.24f), lerp(bottomColor, Color.Black, 0.12f)), capY - capR, capY + capR), capR, capCenter)
                val innerR = capR * 0.78f
                val domeHi = Offset(c.x - capR * 0.25f, capY - capR * 0.29f)
                drawCircle(Brush.radialGradient(listOf(lerp(topColor, Color.White, 0.42f), topColor, bottomColor), domeHi, innerR * 1.42f), innerR, capCenter)
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.36f), Color.Transparent), domeHi, capR * 0.44f), capR * 0.44f, domeHi)
                drawCircle(lerp(Color.White.copy(alpha = 0.14f), borderGlow.copy(alpha = 0.44f), pressAnim), innerR, capCenter, style = Stroke(width = 1.2f))
                drawArc(
                    color = lerp(Color.White.copy(alpha = 0.34f), borderGlow.copy(alpha = 0.80f), pressAnim),
                    startAngle = 205f, sweepAngle = 130f, useCenter = false,
                    topLeft = Offset(c.x - capR + 2.4f, capY - capR + 2.4f), size = Size((capR - 2.4f) * 2f, (capR - 2.4f) * 2f),
                    style = Stroke(width = 2.1f, cap = StrokeCap.Round),
                )
                drawCircle(lerp(borderGlow.copy(alpha = 0.72f), borderGlow, pressAnim), capR - 0.8f, capCenter, style = Stroke(width = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim))
            },
        contentAlignment = Alignment.Center,
    ) {
        val labelFontSp = remember(radius, label) {
            val baseSp = (radius / density.density * 0.56f).coerceIn(13f, 22f)
            if (label.length >= 2) (baseSp * 0.78f).sp else baseSp.sp
        }
        Box(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.032f * pressAnim
                scaleX = s; scaleY = s; translationY = skirtDepthPx * 0.80f * pressAnim
            },
            contentAlignment = Alignment.Center,
        ) {
            if (overrideIcon != null) {
                Icon(overrideIcon, contentDescription = label, tint = textColor, modifier = Modifier.size(with(density) { (radius * 0.90f).toDp() }))
            } else {
                Text(label, color = textColor, fontFamily = SpaceGrotesk, fontSize = labelFontSp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * Glossy sculpted matte yellow N64 C-Button drawn with crisp geometric vector triangles
 * (zero distorted Unicode arrow strings).
 */
@Composable
internal fun N64CButton(
    dir: CButtonDir,
    center: Offset,
    radius: Float,
    topColor: Color,
    bottomColor: Color,
    borderGlow: Color,
    arrowColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 5.dp.toPx() }
    val boxR = radius + padPx
    val boxDp = with(density) { (boxR * 2f).toDp() }
    val skirtDepthPx = with(density) { 3.8.dp.toPx() }.coerceAtMost(radius * 0.20f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = 780f, dampingRatio = 0.72f), label = "cBtn_$dir")
    val normalStrokePx = with(density) { 1.2.dp.toPx() }
    val pressedStrokePx = with(density) { 2.2.dp.toPx() }
    val skirtDark = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.60f) }
    val skirtMid = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.34f) }

    Canvas(
        modifier = Modifier
            .offset { IntOffset((center.x - boxR).roundToInt(), (center.y - boxR).roundToInt()) }
            .size(boxDp),
    ) {
        val c = Offset(boxR, boxR)
        val capY = c.y + skirtDepthPx * 0.80f * pressAnim
        val capR = radius * (1f - 0.035f * pressAnim)
        val capCenter = Offset(c.x, capY)

        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xCC030509), Color(0x80070B12), Color.Transparent), Offset(c.x, c.y + skirtDepthPx * 0.45f), radius + padPx * 0.85f),
            radius = radius + padPx * 0.85f,
            center = Offset(c.x, c.y + skirtDepthPx * 0.45f),
        )
        if (pressAnim > 0.01f) {
            val glowR = radius * (1.20f + 0.14f * pressAnim)
            drawCircle(Brush.radialGradient(listOf(topColor.copy(alpha = 0.46f * pressAnim), Color.Transparent), capCenter, glowR), glowR, capCenter)
        }
        val baseSkirtY = c.y + skirtDepthPx * (1f - 0.12f * pressAnim)
        drawCircle(Color.Black.copy(alpha = 0.56f), capR * 1.02f, Offset(c.x, baseSkirtY + 1.5f))
        for (step in 3 downTo 1) {
            val t = step / 3f
            drawCircle(lerp(skirtMid, skirtDark, t), capR, Offset(c.x, capY + (baseSkirtY - capY) * t))
        }

        val domeHi = Offset(c.x - capR * 0.24f, capY - capR * 0.28f)
        drawCircle(Brush.radialGradient(colors = listOf(lerp(topColor, Color.White, 0.36f), topColor, bottomColor), center = domeHi, radius = capR * 1.4f), capR, capCenter)
        drawCircle(Brush.radialGradient(colors = listOf(Color.White.copy(alpha = 0.32f), Color.Transparent), center = domeHi, radius = capR * 0.44f), capR * 0.44f, domeHi)
        drawArc(
            color = lerp(Color.White.copy(alpha = 0.30f), borderGlow.copy(alpha = 0.78f), pressAnim),
            startAngle = 205f, sweepAngle = 130f, useCenter = false,
            topLeft = Offset(c.x - capR + 2.0f, capY - capR + 2.0f), size = Size((capR - 2.0f) * 2f, (capR - 2.0f) * 2f),
            style = Stroke(width = 1.7f, cap = StrokeCap.Round),
        )
        drawCircle(color = lerp(Color.White.copy(alpha = 0.36f), borderGlow, pressAnim), radius = capR - 0.7f, center = capCenter, style = Stroke(width = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim))

        // Geometric vector triangle centered mathematically inside cap
        val triR = capR * 0.40f
        val triPath = Path().apply {
            when (dir) {
                CButtonDir.UP -> {
                    moveTo(c.x, capY - triR * 0.92f)
                    lineTo(c.x + triR * 0.88f, capY + triR * 0.68f)
                    lineTo(c.x - triR * 0.88f, capY + triR * 0.68f)
                }
                CButtonDir.DOWN -> {
                    moveTo(c.x, capY + triR * 0.92f)
                    lineTo(c.x + triR * 0.88f, capY - triR * 0.68f)
                    lineTo(c.x - triR * 0.88f, capY - triR * 0.68f)
                }
                CButtonDir.LEFT -> {
                    moveTo(c.x - triR * 0.92f, capY)
                    lineTo(c.x + triR * 0.68f, capY - triR * 0.88f)
                    lineTo(c.x + triR * 0.68f, capY + triR * 0.88f)
                }
                CButtonDir.RIGHT -> {
                    moveTo(c.x + triR * 0.92f, capY)
                    lineTo(c.x - triR * 0.68f, capY - triR * 0.88f)
                    lineTo(c.x - triR * 0.68f, capY + triR * 0.88f)
                }
            }
            close()
        }
        drawPath(triPath, color = arrowColor.copy(alpha = 0.92f))
        drawPath(triPath, color = Color.Black.copy(alpha = 0.24f), style = Stroke(width = 1.0f, join = StrokeJoin.Round))
    }
}

/**
 * Subtle central "C" emblem inside the 4-button yellow C-cluster diamond, matching real N64 hardware.
 */
@Composable
internal fun N64CClusterCenterIndicator(
    center: Offset,
    cButtonRadius: Float,
    color: Color,
) {
    val density = LocalDensity.current
    val boxR = (cButtonRadius * 0.72f).coerceAtLeast(with(density) { 8.dp.toPx() })
    val boxDp = with(density) { (boxR * 2f).toDp() }
    val fontSp = remember(cButtonRadius) { (cButtonRadius / density.density * 0.72f).coerceIn(9f, 14f).sp }
    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxR).roundToInt(), (center.y - boxR).roundToInt()) }
            .size(boxDp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "C",
            color = color.copy(alpha = 0.62f),
            fontFamily = SpaceGrotesk,
            fontSize = fontSp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/**
 * Authentic raised circular red N64 START button with glossy bevel & crisp label.
 */
@Composable
internal fun N64StartCircleButton(
    center: Offset,
    radius: Float,
    topColor: Color,
    bottomColor: Color,
    borderGlow: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 5.dp.toPx() }
    val boxR = radius + padPx
    val boxDp = with(density) { (boxR * 2f).toDp() }
    val skirtDepthPx = with(density) { 4.6.dp.toPx() }.coerceAtMost(radius * 0.22f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = 780f, dampingRatio = 0.72f), label = "startCirclePress")
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.4.dp.toPx() }
    val skirtDark = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.60f) }
    val skirtMid = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxR).roundToInt(), (center.y - boxR).roundToInt()) }
            .size(boxDp)
            .drawBehind {
                val c = Offset(boxR, boxR)
                val capY = c.y + skirtDepthPx * 0.80f * pressAnim
                val capR = radius * (1f - 0.035f * pressAnim)
                val capCenter = Offset(c.x, capY)

                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xD4030509), Color(0x8C070B12), Color.Transparent), Offset(c.x, c.y + skirtDepthPx * 0.45f), radius + padPx * 0.88f),
                    radius = radius + padPx * 0.88f,
                    center = Offset(c.x, c.y + skirtDepthPx * 0.45f),
                )
                drawCircle(lerp(Color.White.copy(alpha = 0.14f), borderGlow.copy(alpha = 0.56f), pressAnim), radius + 1.6f, Offset(c.x, c.y + skirtDepthPx * 0.35f), style = Stroke(width = 1.5f))
                if (pressAnim > 0.01f) {
                    val glowR = radius * (1.18f + 0.14f * pressAnim)
                    drawCircle(Brush.radialGradient(listOf(topColor.copy(alpha = 0.48f * pressAnim), Color.Transparent), capCenter, glowR), glowR, capCenter)
                }

                val baseSkirtY = c.y + skirtDepthPx * (1f - 0.12f * pressAnim)
                drawCircle(Color.Black.copy(alpha = 0.58f), capR * 1.01f, Offset(c.x, baseSkirtY + 1.8f))
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawCircle(lerp(skirtMid, skirtDark, t), capR, Offset(c.x, capY + (baseSkirtY - capY) * t))
                }

                val domeHi = Offset(c.x - capR * 0.26f, capY - capR * 0.30f)
                drawCircle(Brush.radialGradient(colors = listOf(lerp(topColor, Color.White, 0.40f), topColor, bottomColor), center = domeHi, radius = capR * 1.45f), capR, capCenter)
                drawCircle(Brush.radialGradient(colors = listOf(Color.White.copy(alpha = 0.36f), Color.Transparent), center = domeHi, radius = capR * 0.46f), capR * 0.46f, domeHi)
                drawCircle(lerp(Color.White.copy(alpha = 0.12f), borderGlow.copy(alpha = 0.42f), pressAnim), capR * 0.78f, capCenter, style = Stroke(width = 1.1f))
                drawArc(
                    color = lerp(Color.White.copy(alpha = 0.34f), borderGlow.copy(alpha = 0.80f), pressAnim),
                    startAngle = 205f, sweepAngle = 130f, useCenter = false,
                    topLeft = Offset(c.x - capR + 2.2f, capY - capR + 2.2f),
                    size = Size((capR - 2.2f) * 2f, (capR - 2.2f) * 2f),
                    style = Stroke(width = 1.9f, cap = StrokeCap.Round),
                )
                drawCircle(color = lerp(Color.White.copy(alpha = 0.30f), borderGlow, pressAnim), radius = capR - 0.7f, center = capCenter, style = Stroke(width = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim))
            },
        contentAlignment = Alignment.Center,
    ) {
        val labelFontSp = remember(radius) { (radius / density.density * 0.38f).coerceIn(7.5f, 11.5f).sp }
        Box(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.035f * pressAnim
                scaleX = s; scaleY = s; translationY = skirtDepthPx * 0.80f * pressAnim
            },
            contentAlignment = Alignment.Center,
        ) {
            if (overrideIcon != null) {
                Icon(overrideIcon, contentDescription = "START", tint = textColor, modifier = Modifier.size(with(density) { (radius * 0.88f).toDp() }))
            } else {
                Text("START", color = textColor, fontFamily = SpaceGrotesk, fontSize = labelFontSp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.2.sp, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun PillButton(
    label: String,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    bgColor: Color,
    borderColor: Color,
    glowColor: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val wDp = with(density) { widthPx.toDp() }
    val hDp = with(density) { heightPx.toDp() }
    val skirtPx = with(density) { 3.0.dp.toPx() }.coerceAtMost(heightPx * 0.22f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = 780f, dampingRatio = 0.72f), label = "pillPress_$label")
    val corner = remember(heightPx) { CornerRadius(heightPx / 2f, heightPx / 2f) }
    val normalStroke = with(density) { 1.2.dp.toPx() }
    val pressedStroke = with(density) { 2.2.dp.toPx() }
    val skirtDark = remember(bgColor) { lerp(bgColor, Color.Black, 0.62f) }
    val skirtMid = remember(bgColor) { lerp(bgColor, Color.Black, 0.36f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - widthPx / 2f).roundToInt(), (center.y - heightPx / 2f).roundToInt()) }
            .size(wDp, hDp)
            .drawBehind {
                val baseSkirtY = skirtPx * (1f - 0.14f * pressAnim)
                val capOffsetY = skirtPx * 0.78f * pressAnim
                drawRoundRect(Color(0xC0030509), Offset(-1.5f, baseSkirtY + 1.5f), Size(widthPx + 3f, heightPx + 1.5f), corner)
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawRoundRect(lerp(skirtMid, skirtDark, t), Offset(0f, capOffsetY + (baseSkirtY - capOffsetY) * t), Size(widthPx, heightPx), corner)
                }
                if (pressAnim > 0.01f) {
                    val glowR = widthPx * 0.64f
                    drawCircle(Brush.radialGradient(listOf(glowColor.copy(alpha = 0.42f * pressAnim), Color.Transparent), Offset(widthPx * 0.5f, heightPx * 0.5f), glowR), glowR)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f - 0.045f * pressAnim
                    scaleX = s; scaleY = s; translationY = skirtPx * 0.78f * pressAnim
                }
                .drawBehind {
                    drawRoundRect(Brush.verticalGradient(listOf(lerp(bgColor, Color.White, 0.18f * (1f - pressAnim * 0.6f)), lerp(bgColor, glowColor.copy(alpha = 0.48f), pressAnim))), cornerRadius = corner)
                    drawLine(
                        color = lerp(Color.White.copy(alpha = 0.26f), glowColor.copy(alpha = 0.72f), pressAnim),
                        start = Offset(heightPx * 0.45f, 1.4f),
                        end = Offset(widthPx - heightPx * 0.45f, 1.4f),
                        strokeWidth = 1.5f,
                        cap = StrokeCap.Round,
                    )
                    drawRoundRect(lerp(borderColor.copy(alpha = 0.85f), glowColor, pressAnim), cornerRadius = corner, style = Stroke(width = normalStroke + (pressedStroke - normalStroke) * pressAnim))
                },
            contentAlignment = Alignment.Center,
        ) {
            if (overrideIcon != null) {
                Icon(overrideIcon, contentDescription = label, tint = textColor, modifier = Modifier.size(with(density) { (minOf(widthPx, heightPx) * 0.65f).toDp() }))
            } else {
                Text(label, color = textColor, fontFamily = SpaceGrotesk, fontSize = remember(heightPx) { (heightPx / density.density * 0.40f).coerceIn(9.5f, 11.5f).sp }, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
internal fun ShoulderButton(
    label: String,
    isLeft: Boolean,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    topColor: Color,
    bottomColor: Color,
    borderGlow: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val wDp = with(density) { widthPx.toDp() }
    val hDp = with(density) { heightPx.toDp() }
    val skirtPx = with(density) { 3.8.dp.toPx() }.coerceAtMost(heightPx * 0.25f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = 780f, dampingRatio = 0.72f), label = "shoulderPress_$label")
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.4.dp.toPx() }
    val skirtDark = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.60f) }

    val bumperPath = remember(isLeft, widthPx, heightPx) {
        val outerTopR = heightPx * 0.72f
        val innerTopR = heightPx * 0.28f
        val bottomR = heightPx * 0.26f
        val tl = if (isLeft) outerTopR else innerTopR
        val tr = if (isLeft) innerTopR else outerTopR
        Path().apply {
            addRoundRect(RoundRect(Rect(0f, 0f, widthPx, heightPx), CornerRadius(tl, tl), CornerRadius(tr, tr), CornerRadius(bottomR, bottomR), CornerRadius(bottomR, bottomR)))
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - widthPx / 2f).roundToInt(), (center.y - heightPx / 2f).roundToInt()) }
            .size(wDp, hDp)
            .drawBehind {
                val skirtOffY = skirtPx * (1f - 0.72f * pressAnim)
                drawRoundRect(Color(0xB8030509), Offset(0f, skirtOffY + 1.8f), Size(widthPx, heightPx), CornerRadius(heightPx * 0.30f, heightPx * 0.30f))
                drawRoundRect(skirtDark, Offset(0f, skirtOffY), Size(widthPx, heightPx), CornerRadius(heightPx * 0.30f, heightPx * 0.30f))
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f - 0.05f * pressAnim
                    scaleX = s; scaleY = s; translationY = skirtPx * 0.82f * pressAnim
                }
                .drawBehind {
                    if (pressAnim > 0.01f) {
                        val glowR = widthPx * 0.62f
                        drawCircle(Brush.radialGradient(listOf(borderGlow.copy(alpha = 0.40f * pressAnim), Color.Transparent), Offset(widthPx * 0.5f, heightPx * 0.5f), glowR), glowR)
                    }
                    drawPath(bumperPath, Brush.verticalGradient(listOf(lerp(topColor, Color.White, 0.16f * (1f - pressAnim)), lerp(bottomColor, borderGlow.copy(alpha = 0.45f), pressAnim * 0.40f)), 0f, heightPx))
                    drawPath(bumperPath, lerp(borderGlow.copy(alpha = 0.75f), borderGlow, pressAnim), style = Stroke(width = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim, join = StrokeJoin.Round))
                },
            contentAlignment = Alignment.Center,
        ) {
            if (overrideIcon != null) {
                Icon(overrideIcon, contentDescription = label, tint = textColor, modifier = Modifier.size(with(density) { (minOf(widthPx, heightPx) * 0.65f).toDp() }))
            } else {
                Text(label, color = textColor, fontFamily = SpaceGrotesk, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            }
        }
    }
}
