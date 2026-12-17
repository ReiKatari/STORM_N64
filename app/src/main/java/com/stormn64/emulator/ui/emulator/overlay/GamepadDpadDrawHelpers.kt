package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal fun buildUnifiedCrossPath(
    cx: Float,
    cy: Float,
    armWidth: Float,
    armLen: Float,
    outerCornerRadius: Float,
    innerFilletRadius: Float,
): Path {
    val hw = armWidth * 0.5f
    val hl = armLen * 0.5f
    val maxCorner = (hl - hw) * 0.45f
    val rOut = outerCornerRadius.coerceIn(1f, minOf(hw * 0.85f, maxCorner))
    val rIn = innerFilletRadius.coerceIn(1f, (hl - hw - rOut).coerceAtLeast(1f))

    val x0 = cx - hl; val x1 = cx - hw; val x2 = cx + hw; val x3 = cx + hl
    val y0 = cy - hl; val y1 = cy - hw; val y2 = cy + hw; val y3 = cy + hl

    return Path().apply {
        moveTo(x1 + rOut, y0)
        lineTo(x2 - rOut, y0); quadraticTo(x2, y0, x2, y0 + rOut)
        lineTo(x2, y1 - rIn); quadraticTo(x2, y1, x2 + rIn, y1)
        lineTo(x3 - rOut, y1); quadraticTo(x3, y1, x3, y1 + rOut)
        lineTo(x3, y2 - rOut); quadraticTo(x3, y2, x3 - rOut, y2)
        lineTo(x2 + rIn, y2); quadraticTo(x2, y2, x2, y2 + rIn)
        lineTo(x2, y3 - rOut); quadraticTo(x2, y3, x2 - rOut, y3)
        lineTo(x1 + rOut, y3); quadraticTo(x1, y3, x1, y3 - rOut)
        lineTo(x1, y2 + rIn); quadraticTo(x1, y2, x1 - rIn, y2)
        lineTo(x0 + rOut, y2); quadraticTo(x0, y2, x0, y2 - rOut)
        lineTo(x0, y1 + rOut); quadraticTo(x0, y1, x0 + rOut, y1)
        lineTo(x1 - rIn, y1); quadraticTo(x1, y1, x1, y1 - rIn)
        lineTo(x1, y0 + rOut); quadraticTo(x1, y0, x1 + rOut, y0)
        close()
    }
}

private fun buildDirectionalWedgePath(armCenter: Offset, dirX: Float, dirY: Float, width: Float, depth: Float): Path {
    val px = -dirY
    val py = dirX
    val tip = Offset(armCenter.x + dirX * depth * 0.72f, armCenter.y + dirY * depth * 0.72f)
    val baseL = Offset(armCenter.x - dirX * depth * 0.48f + px * width * 0.5f, armCenter.y - dirY * depth * 0.48f + py * width * 0.5f)
    val baseR = Offset(armCenter.x - dirX * depth * 0.48f - px * width * 0.5f, armCenter.y - dirY * depth * 0.48f - py * width * 0.5f)
    return Path().apply { moveTo(tip.x, tip.y); lineTo(baseL.x, baseL.y); lineTo(baseR.x, baseR.y); close() }
}

internal fun DrawScope.drawCrossSocketHousing(
    center: Offset,
    armWidth: Float,
    armLen: Float,
    outerCornerR: Float,
    innerFilletR: Float,
    style: N64ButtonStyle,
    press: Float,
) {
    val pad = (armWidth * 0.14f).coerceIn(4f, 11f)
    val sockPath = buildUnifiedCrossPath(
        cx = center.x,
        cy = center.y + 1.5f,
        armWidth = armWidth + pad * 2f,
        armLen = armLen + pad * 2f,
        outerCornerRadius = outerCornerR + pad * 0.35f,
        innerFilletRadius = (innerFilletR - pad * 0.15f).coerceAtLeast(1.5f),
    )
    drawPath(sockPath, Color(0xD805070B))
    drawPath(
        path = sockPath,
        color = Color.Black.copy(alpha = 0.72f),
        style = Stroke(width = 2.4f),
    )
    drawPath(
        path = sockPath,
        color = lerp(style.dpadBorder.copy(alpha = 0.38f), style.glow.copy(alpha = 0.70f), press * 0.50f),
        style = Stroke(width = 1.5f),
    )
}

internal fun DrawScope.drawDpadSocketHousing(
    center: Offset,
    wellR: Float,
    wellBrush: Brush,
    style: N64ButtonStyle,
    press: Float,
    showMicroGrooves: Boolean,
) {
    drawCircle(brush = wellBrush, radius = wellR, center = center)
    if (showMicroGrooves) {
        for (i in 0 until 8) {
            val rad = i * (PI / 4.0)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            drawLine(
                color = Color.White.copy(alpha = if (i % 2 == 0) 0.11f else 0.06f),
                start = Offset(center.x + cosA * wellR * 0.85f, center.y + sinA * wellR * 0.85f),
                end = Offset(center.x + cosA * wellR * 0.96f, center.y + sinA * wellR * 0.96f),
                strokeWidth = if (i % 2 == 0) 2.2f else 1.4f,
                cap = StrokeCap.Round,
            )
        }
    }
    drawCircle(color = Color.Black.copy(alpha = 0.65f), radius = wellR - 2.6f, center = center, style = Stroke(width = 3.2f))
    drawCircle(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent, Color.Black.copy(alpha = 0.35f)),
            startY = center.y - wellR,
            endY = center.y + wellR,
        ),
        radius = wellR,
        center = center,
        style = Stroke(width = 2.6f),
    )
    drawCircle(
        color = lerp(style.dpadBorder.copy(alpha = 0.44f), style.glow.copy(alpha = 0.78f), press * 0.55f),
        radius = wellR + 1.2f,
        center = center,
        style = Stroke(width = 1.8f),
    )
}

internal fun DrawScope.drawSculptedCrossCap(
    c: Offset,
    outerPath: Path,
    innerPath: Path,
    armWidth: Float,
    armLen: Float,
    style: N64ButtonStyle,
    upAnim: Float,
    downAnim: Float,
    leftAnim: Float,
    rightAnim: Float,
    tiltX: Float,
    tiltY: Float,
    press: Float,
    strokeW: Float,
) {
    val halfArmL = armLen * 0.5f
    val armDist = armLen * 0.33f
    val lightTop = lerp(style.dpadBgTop, Color.White, 0.14f)
    val darkBot = lerp(style.dpadBgBottom, Color.Black, 0.20f)
    val lx = (-tiltX).coerceIn(-1f, 1f)
    val ly = (-1f - tiltY * 0.6f).coerceIn(-1.4f, 0.6f)

    clipPath(outerPath) {
        drawPath(
            path = outerPath,
            brush = Brush.linearGradient(
                colors = listOf(lightTop, style.dpadBgTop, darkBot),
                start = Offset(c.x + lx * halfArmL, c.y + ly * halfArmL),
                end = Offset(c.x - lx * halfArmL, c.y - ly * halfArmL),
            ),
        )
        if (press > 0.01f) {
            val glowCenter = Offset(c.x + tiltX * halfArmL * 0.62f, c.y + tiltY * halfArmL * 0.62f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(style.glow.copy(alpha = 0.50f * press), Color.Transparent),
                    center = glowCenter,
                    radius = armLen * 0.50f,
                ),
                radius = armLen * 0.50f,
                center = glowCenter,
            )
        }
    }

    val satinTop = lerp(style.dpadBgTop, style.dpadBgBottom, 0.25f)
    val satinBot = lerp(style.dpadBgBottom, Color.Black, 0.12f)
    clipPath(innerPath) {
        drawPath(
            path = innerPath,
            brush = Brush.linearGradient(
                colors = listOf(satinTop, satinBot),
                start = Offset(c.x - tiltX * halfArmL * 0.4f, c.y - halfArmL * 0.85f - tiltY * 14f),
                end = Offset(c.x + tiltX * halfArmL * 0.4f, c.y + halfArmL * 0.85f + tiltY * 14f),
            ),
        )
    }
    drawPath(innerPath, color = Color.White.copy(alpha = 0.10f), style = Stroke(width = 1.2f, join = StrokeJoin.Round))
    drawPath(outerPath, color = lerp(style.dpadBorder.copy(alpha = 0.68f), style.glow, press), style = Stroke(width = strokeW, join = StrokeJoin.Round))

    drawEmbossedWedge(c, armDist, armWidth, 0f, -1f, upAnim, style)
    drawEmbossedWedge(c, armDist, armWidth, 0f, 1f, downAnim, style)
    drawEmbossedWedge(c, armDist, armWidth, -1f, 0f, leftAnim, style)
    drawEmbossedWedge(c, armDist, armWidth, 1f, 0f, rightAnim, style)
    drawCenterThumbCradle(c, armWidth * 0.35f, tiltX, tiltY, press, style)
}

internal fun DrawScope.drawConcaveDiscCap(
    c: Offset,
    discR: Float,
    style: N64ButtonStyle,
    upAnim: Float,
    downAnim: Float,
    leftAnim: Float,
    rightAnim: Float,
    tiltX: Float,
    tiltY: Float,
    press: Float,
    strokeW: Float,
) {
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(lerp(style.dpadBgTop, Color.White, 0.18f), style.dpadBgBottom),
            start = Offset(c.x - discR * 0.7f - tiltX * 14f, c.y - discR * 0.8f - tiltY * 14f),
            end = Offset(c.x + discR * 0.7f + tiltX * 14f, c.y + discR * 0.8f + tiltY * 14f),
        ),
        radius = discR,
        center = c,
    )
    val dishR = discR * 0.88f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(lerp(style.dpadBgBottom, Color.Black, 0.38f), lerp(style.dpadBgBottom, style.dpadBgTop, 0.45f), style.dpadBgTop),
            center = Offset(c.x - tiltX * 4f, c.y - tiltY * 4f),
            radius = dishR,
        ),
        radius = dishR,
        center = c,
    )
    for (i in 0 until 4) {
        val a = Math.toRadians(45.0 + i * 90.0)
        val cosA = cos(a).toFloat()
        val sinA = sin(a).toFloat()
        drawLine(
            color = Color.White.copy(alpha = 0.12f),
            start = Offset(c.x + cosA * dishR * 0.46f, c.y + sinA * dishR * 0.46f),
            end = Offset(c.x + cosA * dishR * 0.82f, c.y + sinA * dishR * 0.82f),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round,
        )
    }
    val ridgeW = discR * 0.34f
    val ridgeLen = discR * 1.62f
    val ridgePath = buildUnifiedCrossPath(c.x, c.y, ridgeW, ridgeLen, ridgeW * 0.32f, ridgeW * 0.22f)
    drawPath(
        path = ridgePath,
        brush = Brush.verticalGradient(
            colors = listOf(lerp(style.dpadBgTop, Color.White, 0.10f), style.dpadBgBottom),
            startY = c.y - ridgeLen * 0.5f,
            endY = c.y + ridgeLen * 0.5f,
        ),
    )
    drawPath(ridgePath, color = Color.White.copy(alpha = 0.14f), style = Stroke(width = 1.2f, join = StrokeJoin.Round))
    if (press > 0.01f && hypot(tiltX, tiltY) > 0.05f) {
        val deg = Math.toDegrees(atan2(tiltY.toDouble(), tiltX.toDouble())).toFloat()
        drawArc(
            color = style.glow.copy(alpha = 0.90f * press),
            startAngle = deg - 42f,
            sweepAngle = 84f,
            useCenter = false,
            topLeft = Offset(c.x - discR, c.y - discR),
            size = Size(discR * 2f, discR * 2f),
            style = Stroke(width = strokeW * 1.45f, cap = StrokeCap.Round),
        )
    }
    drawCircle(color = lerp(style.dpadBorder.copy(alpha = 0.65f), style.glow, press * 0.65f), radius = discR, center = c, style = Stroke(width = strokeW))
    val wedgeDist = discR * 0.60f
    drawEmbossedWedge(c, wedgeDist, ridgeW * 0.95f, 0f, -1f, upAnim, style)
    drawEmbossedWedge(c, wedgeDist, ridgeW * 0.95f, 0f, 1f, downAnim, style)
    drawEmbossedWedge(c, wedgeDist, ridgeW * 0.95f, -1f, 0f, leftAnim, style)
    drawEmbossedWedge(c, wedgeDist, ridgeW * 0.95f, 1f, 0f, rightAnim, style)
    drawCenterThumbCradle(c, ridgeW * 0.42f, tiltX, tiltY, press, style)
}

internal fun DrawScope.drawClassicCrossCap(
    c: Offset,
    crossPath: Path,
    armWidth: Float,
    armLen: Float,
    style: N64ButtonStyle,
    upAnim: Float,
    downAnim: Float,
    leftAnim: Float,
    rightAnim: Float,
    press: Float,
    strokeW: Float,
) {
    drawPath(
        path = crossPath,
        brush = Brush.verticalGradient(listOf(style.dpadBgTop, style.dpadBgBottom), startY = c.y - armLen * 0.5f, endY = c.y + armLen * 0.5f),
    )
    drawPath(crossPath, color = lerp(style.dpadBorder.copy(alpha = 0.65f), style.glow, press), style = Stroke(width = strokeW, join = StrokeJoin.Round))
    val armDist = armLen * 0.33f
    drawEmbossedWedge(c, armDist, armWidth, 0f, -1f, upAnim, style)
    drawEmbossedWedge(c, armDist, armWidth, 0f, 1f, downAnim, style)
    drawEmbossedWedge(c, armDist, armWidth, -1f, 0f, leftAnim, style)
    drawEmbossedWedge(c, armDist, armWidth, 1f, 0f, rightAnim, style)
    drawCenterThumbCradle(c, armWidth * 0.32f, 0f, 0f, press, style)
}

private fun DrawScope.drawEmbossedWedge(
    c: Offset,
    armDist: Float,
    armWidth: Float,
    dirX: Float,
    dirY: Float,
    anim: Float,
    style: N64ButtonStyle,
) {
    val armCenter = Offset(c.x + dirX * armDist, c.y + dirY * armDist)
    val w = armWidth * 0.34f
    val d = armWidth * 0.21f
    drawPath(buildDirectionalWedgePath(Offset(armCenter.x, armCenter.y + 1.2f), dirX, dirY, w, d), Color.Black.copy(alpha = 0.52f))
    val wedge = buildDirectionalWedgePath(armCenter, dirX, dirY, w, d)
    val activeFill = lerp(lerp(style.dpadBgBottom, style.labelColor, 0.24f), style.glow, anim)
    drawPath(wedge, color = activeFill)
    if (anim > 0.01f) {
        drawPath(wedge, color = style.glow.copy(alpha = 0.85f * anim), style = Stroke(width = 1.6f, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawCenterThumbCradle(
    c: Offset,
    cradleR: Float,
    tiltX: Float,
    tiltY: Float,
    press: Float,
    style: N64ButtonStyle,
) {
    val focus = Offset(c.x - tiltX * cradleR * 0.24f, c.y + 1.4f - tiltY * cradleR * 0.24f)
    drawCircle(
        brush = Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.54f), style.dpadBgBottom.copy(alpha = 0.82f)), center = focus, radius = cradleR),
        radius = cradleR,
        center = c,
    )
    val crescentAngle = if (hypot(tiltX, tiltY) > 0.05f) {
        Math.toDegrees(atan2((-tiltY).toDouble(), (-tiltX).toDouble())).toFloat() - 55f
    } else 205f
    drawArc(
        color = lerp(Color.White.copy(alpha = 0.18f), style.glow.copy(alpha = 0.45f), press * 0.5f),
        startAngle = crescentAngle,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(c.x - cradleR, c.y - cradleR),
        size = Size(cradleR * 2f, cradleR * 2f),
        style = Stroke(width = 1.5f, cap = StrokeCap.Round),
    )
}
