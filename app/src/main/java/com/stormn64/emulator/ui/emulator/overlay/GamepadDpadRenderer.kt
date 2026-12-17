package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import ru.stormgames.n64.NativeCore
import kotlin.math.roundToInt

@Composable
internal fun Modern3DDpad(
    center: Offset,
    radius: Float,
    style: N64ButtonStyle,
    touchMaskProvider: () -> Int,
    dpadStyle: String = "sculpted",
) {
    val density = LocalDensity.current
    val upPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_UP) != 0 } }
    val downPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_DOWN) != 0 } }
    val leftPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_LEFT) != 0 } }
    val rightPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_RIGHT) != 0 } }

    val dpadSpring = remember { spring<Float>(stiffness = 780f, dampingRatio = 0.72f) }
    val upAnim by animateFloatAsState(if (upPressed) 1f else 0f, dpadSpring, label = "dpadUp")
    val downAnim by animateFloatAsState(if (downPressed) 1f else 0f, dpadSpring, label = "dpadDown")
    val leftAnim by animateFloatAsState(if (leftPressed) 1f else 0f, dpadSpring, label = "dpadLeft")
    val rightAnim by animateFloatAsState(if (rightPressed) 1f else 0f, dpadSpring, label = "dpadRight")

    val resolvedStyle = remember(dpadStyle) {
        when (dpadStyle.lowercase()) {
            "classic" -> "classic"
            "disc" -> "disc"
            else -> "sculpted"
        }
    }

    val wellR = radius * 1.04f
    val skirtDepthPx = with(density) { 5.2.dp.toPx() }
    val armWidth = radius * 0.56f
    val armLen = radius * 1.80f
    val outerCornerR = armWidth * 0.21f
    val innerFilletR = armWidth * 0.16f
    val bevelInsetPx = with(density) { 2.6.dp.toPx() }
    val boxHalf = radius * 1.18f
    val boxDp = with(density) { (boxHalf * 2f).toDp() }
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.3.dp.toPx() }

    val wellBrush = remember(center, wellR, style) {
        Brush.radialGradient(
            colors = listOf(
                Color(0xDD030509),
                lerp(style.dpadBgBottom, Color.Black, 0.55f).copy(alpha = 0.85f),
                style.dpadBgBottom.copy(alpha = 0.45f),
            ),
            center = center,
            radius = wellR,
        )
    }
    val crossPathLocal = remember(boxHalf, armWidth, armLen, outerCornerR, innerFilletR) {
        buildUnifiedCrossPath(boxHalf, boxHalf, armWidth, armLen, outerCornerR, innerFilletR)
    }
    val innerCrossPathLocal = remember(boxHalf, armWidth, armLen, outerCornerR, innerFilletR, bevelInsetPx) {
        buildUnifiedCrossPath(
            cx = boxHalf,
            cy = boxHalf,
            armWidth = (armWidth - bevelInsetPx * 2f).coerceAtLeast(8f),
            armLen = (armLen - bevelInsetPx * 2f).coerceAtLeast(16f),
            outerCornerRadius = (outerCornerR - bevelInsetPx * 0.4f).coerceAtLeast(1f),
            innerFilletRadius = (innerFilletR + bevelInsetPx * 0.3f).coerceAtLeast(1f),
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val tiltX = rightAnim - leftAnim
        val tiltY = downAnim - upAnim
        val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)

        if (resolvedStyle == "disc") {
            drawDpadSocketHousing(center, wellR, wellBrush, style, press, showMicroGrooves = true)
        } else {
            drawCrossSocketHousing(center, armWidth, armLen, outerCornerR, innerFilletR, style, press)
        }

        if (resolvedStyle == "classic") {
            val shadowPath = buildUnifiedCrossPath(
                center.x - tiltX * 2f,
                center.y + 3.2f * (1f - 0.4f * press) - tiltY * 1.5f,
                armWidth, armLen, outerCornerR, innerFilletR,
            )
            drawPath(shadowPath, Color.Black.copy(alpha = 0.52f))
        } else {
            val capAnchor = Offset(
                center.x + tiltX * skirtDepthPx * 0.14f,
                center.y + press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f,
            )
            val skirtBase = Offset(
                center.x - tiltX * skirtDepthPx * 0.24f,
                center.y + skirtDepthPx * (1f - 0.30f * downAnim + 0.22f * upAnim),
            )
            val skirtDark = lerp(style.dpadBgBottom, Color.Black, 0.62f)
            val skirtMid = lerp(style.dpadBgBottom, Color.Black, 0.38f)

            if (resolvedStyle == "disc") {
                val discR = radius * 0.90f
                drawCircle(Color.Black.copy(alpha = 0.56f), discR * 1.02f, Offset(skirtBase.x, skirtBase.y + 3f))
                for (step in 5 downTo 1) {
                    val t = step / 5f
                    val lx = skirtBase.x + (capAnchor.x - skirtBase.x) * (1f - t)
                    val ly = skirtBase.y + (capAnchor.y - skirtBase.y) * (1f - t)
                    drawCircle(lerp(skirtMid, skirtDark, t), discR, Offset(lx, ly))
                }
            } else {
                drawPath(buildUnifiedCrossPath(skirtBase.x, skirtBase.y + 3f, armWidth, armLen, outerCornerR, innerFilletR), Color.Black.copy(alpha = 0.56f))
                for (step in 5 downTo 1) {
                    val t = step / 5f
                    val lx = skirtBase.x + (capAnchor.x - skirtBase.x) * (1f - t)
                    val ly = skirtBase.y + (capAnchor.y - skirtBase.y) * (1f - t)
                    drawPath(buildUnifiedCrossPath(lx, ly, armWidth, armLen, outerCornerR, innerFilletR), lerp(skirtMid, skirtDark, t))
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxHalf).roundToInt(), (center.y - boxHalf).roundToInt()) }
            .size(boxDp)
            .graphicsLayer {
                val tiltX = rightAnim - leftAnim
                val tiltY = downAnim - upAnim
                val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
                if (resolvedStyle == "classic") {
                    val s = 1f - 0.020f * press
                    scaleX = s; scaleY = s; translationY = 2.0f * press
                } else {
                    rotationX = -tiltY * 8.5f
                    rotationY = tiltX * 8.5f
                    cameraDistance = 28f * density.density
                    scaleX = 1f - 0.015f * press
                    scaleY = 1f - 0.015f * press
                    translationX = tiltX * skirtDepthPx * 0.14f
                    translationY = press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(boxHalf, boxHalf)
            val tiltX = rightAnim - leftAnim
            val tiltY = downAnim - upAnim
            val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
            val strokeW = normalStrokePx + (pressedStrokePx - normalStrokePx) * press
            when (resolvedStyle) {
                "disc" -> drawConcaveDiscCap(c, radius * 0.90f, style, upAnim, downAnim, leftAnim, rightAnim, tiltX, tiltY, press, strokeW)
                "classic" -> drawClassicCrossCap(c, crossPathLocal, armWidth, armLen, style, upAnim, downAnim, leftAnim, rightAnim, press, strokeW)
                else -> drawSculptedCrossCap(c, crossPathLocal, innerCrossPathLocal, armWidth, armLen, style, upAnim, downAnim, leftAnim, rightAnim, tiltX, tiltY, press, strokeW)
            }
        }
    }
}
