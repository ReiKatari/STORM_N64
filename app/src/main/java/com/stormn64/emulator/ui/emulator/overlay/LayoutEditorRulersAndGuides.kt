package com.stormn64.emulator.ui.emulator.overlay

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlin.math.roundToInt

@Composable
internal fun LayoutEditorRulersAndGridCanvas(
    safeLeftPx: Float,
    safeTopPx: Float,
    safeW: Float,
    safeH: Float,
    showRulers: Boolean,
    gridSnapMode: GridSnapMode,
    solverLayout: PlayfieldLayout,
    viewportRect: Rect,
    activeGuides: List<SnapGuideLine>,
    mirrored: Boolean,
) {
    val colors = watermelon
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (gridSnapMode != GridSnapMode.OFF && gridSnapMode.stepFraction > 0f) {
            val step = gridSnapMode.stepFraction
            var g = step
            var idx = 1
            while (g < 0.999f) {
                val isMajor = idx % 2 == 0
                val col = colors.green.copy(alpha = if (isMajor) 0.22f else 0.10f)
                val x = safeLeftPx + safeW * g
                val y = safeTopPx + safeH * g
                drawLine(col, Offset(x, safeTopPx), Offset(x, safeTopPx + safeH), strokeWidth = if (isMajor) 1.4f else 0.8f)
                drawLine(col, Offset(safeLeftPx, y), Offset(safeLeftPx + safeW, y), strokeWidth = if (isMajor) 1.4f else 0.8f)
                idx++
                g += step
            }
        }

        val dashCenter = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
        val cx = safeLeftPx + safeW * 0.5f
        val cy = safeTopPx + safeH * 0.5f
        drawLine(colors.green.copy(alpha = 0.34f), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 1.6f, pathEffect = dashCenter)
        drawLine(colors.green.copy(alpha = 0.34f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.6f, pathEffect = dashCenter)

        if (solverLayout.isLandscape && solverLayout.hasSideWings) {
            val lwCx = solverLayout.leftWingRect.center.x
            val rwCx = solverLayout.rightWingRect.center.x
            val wingDash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
            drawLine(Color(0xFF38BDF8).copy(alpha = 0.32f), Offset(lwCx, safeTopPx), Offset(lwCx, safeTopPx + safeH), strokeWidth = 1.3f, pathEffect = wingDash)
            drawLine(Color(0xFF38BDF8).copy(alpha = 0.32f), Offset(rwCx, safeTopPx), Offset(rwCx, safeTopPx + safeH), strokeWidth = 1.3f, pathEffect = wingDash)
        }

        if (viewportRect.width > 2f && viewportRect.height > 2f) {
            drawRect(
                color = Color(0xFF00E5FF).copy(alpha = 0.72f),
                topLeft = viewportRect.topLeft,
                size = Size(viewportRect.width, viewportRect.height),
                style = Stroke(width = 2.0f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)),
            )
        }

        for (guide in activeGuides) {
            val col = when (guide.kind) {
                GuideKind.MIRROR_SYMMETRY -> Color(0xFFFF2E93)
                GuideKind.CENTER_SYMMETRY -> Color(0xFF00E5FF)
                GuideKind.WING_CENTER -> Color(0xFF38BDF8)
                GuideKind.EDGE_MAGNET -> Color(0xFF00E5FF)
                GuideKind.SIBLING_ALIGN -> Color(0xFFE879F9)
            }
            if (guide.isVertical) {
                val drawFrac = if (mirrored) 1f - guide.fraction else guide.fraction
                val gx = safeLeftPx + safeW * drawFrac
                drawLine(col.copy(alpha = 0.30f), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 6f)
                drawLine(col, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 2.0f)
            } else {
                val gy = safeTopPx + safeH * guide.fraction
                drawLine(col.copy(alpha = 0.30f), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 6f)
                drawLine(col, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 2.0f)
            }
        }

        if (showRulers) {
            val rulerThickness = 18.dp.toPx()
            val bgColor = Color(0xCC070B14)
            val tickColor = Color(0xFF94A3B8)
            val majorColor = Color(0xFF00E5FF)
            drawRect(bgColor, Offset(safeLeftPx, safeTopPx), Size(safeW, rulerThickness))
            drawRect(bgColor, Offset(safeLeftPx, safeTopPx), Size(rulerThickness, safeH))
            drawLine(majorColor.copy(alpha = 0.45f), Offset(safeLeftPx, safeTopPx + rulerThickness), Offset(safeLeftPx + safeW, safeTopPx + rulerThickness), 1.2f)
            drawLine(majorColor.copy(alpha = 0.45f), Offset(safeLeftPx + rulerThickness, safeTopPx), Offset(safeLeftPx + rulerThickness, safeTopPx + safeH), 1.2f)

            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.argb(220, 203, 213, 225)
                    textSize = 8.5.sp.toPx()
                    typeface = android.graphics.Typeface.MONOSPACE
                }
                for (pct in 0..100 step 5) {
                    val frac = pct / 100f
                    val isMajor = pct % 10 == 0
                    val tickLen = if (isMajor) rulerThickness * 0.45f else rulerThickness * 0.25f
                    val x = safeLeftPx + safeW * frac
                    val y = safeTopPx + safeH * frac
                    drawLine(if (isMajor) majorColor else tickColor, Offset(x, safeTopPx), Offset(x, safeTopPx + tickLen), if (isMajor) 1.4f else 0.9f)
                    drawLine(if (isMajor) majorColor else tickColor, Offset(safeLeftPx, y), Offset(safeLeftPx + tickLen, y), if (isMajor) 1.4f else 0.9f)
                    if (isMajor && pct in 10..90) {
                        canvas.nativeCanvas.drawText("$pct", x + 2f, safeTopPx + rulerThickness - 3.5f, paint)
                        canvas.nativeCanvas.drawText("$pct", safeLeftPx + 2f, y - 2f, paint)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LayoutEditorHudPill(
    label: String,
    xFraction: Float,
    yFraction: Float,
    scale: Float,
    modifier: Modifier = Modifier,
) {
    val xStr = String.format(java.util.Locale.US, "%.1f%%", xFraction * 100f)
    val yStr = String.format(java.util.Locale.US, "%.1f%%", yFraction * 100f)
    val sPct = (scale * 100f).roundToInt()
    val text = "$label \u00B7 X: $xStr \u00B7 Y: $yStr \u00B7 $sPct%"
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xE6090E1A))
            .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.65f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(
            text = text,
            color = Color(0xFF00E5FF),
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
