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
import kotlin.math.atan2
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
