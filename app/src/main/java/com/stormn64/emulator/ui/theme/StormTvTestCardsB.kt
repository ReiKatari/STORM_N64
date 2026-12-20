package com.stormn64.emulator.ui.theme

import com.stormn64.emulator.ui.common.StormDialogImmersiveEffect
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun TvTestCardPainter.drawPm5544(canvas: AndroidCanvas, w: Float, h: Float) {
    val bgGray = AndroidColor.rgb(88, 88, 88)
    val white = AndroidColor.rgb(235, 235, 235)
    val black = AndroidColor.rgb(16, 16, 16)

    fillPaint.color = bgGray
    canvas.drawRect(0f, 0f, w, h, fillPaint)

    // Dark gray background grid + white border castellations
    val cols = 18
    val rows = 14
    val cellW = w / cols
    val cellH = h / rows

    strokePaint.color = white
    strokePaint.strokeWidth = max(1.2f, min(w, h) * 0.0028f)
    for (c in 1 until cols) {
        canvas.drawLine(c * cellW, 0f, c * cellW, h, strokePaint)
    }
    for (r in 1 until rows) {
        canvas.drawLine(0f, r * cellH, w, r * cellH, strokePaint)
    }

    for (c in 0 until cols) {
        fillPaint.color = if (c % 2 == 0) white else black
        canvas.drawRect(c * cellW, 0f, (c + 1) * cellW, cellH * 0.42f, fillPaint)
        canvas.drawRect(c * cellW, h - cellH * 0.42f, (c + 1) * cellW, h, fillPaint)
    }
    for (r in 0 until rows) {
        fillPaint.color = if (r % 2 == 0) white else black
        canvas.drawRect(0f, r * cellH, cellW * 0.42f, (r + 1) * cellH, fillPaint)
        canvas.drawRect(w - cellW * 0.42f, r * cellH, w, (r + 1) * cellH, fillPaint)
    }

    // Corner PAL phase accent blocks
    val cornerBoxW = cellW * 1.8f
    val cornerBoxH = cellH * 1.4f
    fillPaint.color = AndroidColor.rgb(191, 191, 0)
    canvas.drawRect(cellW * 0.8f, cellH * 0.8f, cellW * 0.8f + cornerBoxW, cellH * 0.8f + cornerBoxH, fillPaint)
    fillPaint.color = AndroidColor.rgb(0, 191, 191)
    canvas.drawRect(w - cellW * 0.8f - cornerBoxW, cellH * 0.8f, w - cellW * 0.8f, cellH * 0.8f + cornerBoxH, fillPaint)
    fillPaint.color = AndroidColor.rgb(191, 0, 191)
    canvas.drawRect(cellW * 0.8f, h - cellH * 0.8f - cornerBoxH, cellW * 0.8f + cornerBoxW, h - cellH * 0.8f, fillPaint)
    fillPaint.color = AndroidColor.rgb(191, 0, 0)
    canvas.drawRect(w - cellW * 0.8f - cornerBoxW, h - cellH * 0.8f - cornerBoxH, w - cellW * 0.8f, h - cellH * 0.8f, fillPaint)

    // Big center circle
    val cx = w * 0.5f
    val cy = h * 0.5f
    val radius = min(w, h) * 0.42f

    canvas.save()
    clipPath.reset()
    clipPath.addCircle(cx, cy, radius, Path.Direction.CW)
    canvas.clipPath(clipPath)

    fillPaint.color = white
    canvas.drawRect(cx - radius, cy - radius, cx + radius, cy + radius, fillPaint)

    // Top black/white field
    fillPaint.color = white
    canvas.drawRect(cx - radius, cy - radius, cx + radius, cy - radius * 0.68f, fillPaint)
    fillPaint.color = black
    canvas.drawRect(cx - radius * 0.42f, cy - radius, cx + radius * 0.42f, cy - radius * 0.72f, fillPaint)

    // Station text box ("STORM TV")
    val idTop = cy - radius * 0.68f
    val idBot = cy - radius * 0.44f
    fillPaint.color = black
    canvas.drawRect(cx - radius * 0.68f, idTop, cx + radius * 0.68f, idBot, fillPaint)
    textPaint.color = white
    textPaint.textSize = (idBot - idTop) * 0.58f
    drawCenteredText(canvas, "STORM TV", cx, (idTop + idBot) * 0.5f)

    // 75% color bars (Yellow, Cyan, Green, Magenta, Red, Blue)
    val cbTop = cy - radius * 0.44f
    val cbBot = cy - radius * 0.14f
    drawColorBarStrip(canvas, cx - radius, cbTop, radius * 2f, cbBot - cbTop, PM5544_COLORS)

    // Center black cross band with white vertical reference ticks
    val crossTop = cy - radius * 0.14f
    val crossBot = cy + radius * 0.14f
    fillPaint.color = black
    canvas.drawRect(cx - radius, crossTop, cx + radius, crossBot, fillPaint)
    strokePaint.color = white
    strokePaint.strokeWidth = max(1.6f, radius * 0.01f)
    canvas.drawLine(cx - radius, cy, cx + radius, cy, strokePaint)
    canvas.drawLine(cx, crossTop, cx, crossBot, strokePaint)
    for (k in -4..4) {
        val tx = cx + k * (radius * 0.18f)
        canvas.drawLine(tx, cy - radius * 0.06f, tx, cy + radius * 0.06f, strokePaint)
    }

    // 6-step grayscale
    val grayTop = cy + radius * 0.14f
    val grayBot = cy + radius * 0.34f
    drawGrayscaleSteps(canvas, cx - radius, grayTop, radius * 2f, grayBot - grayTop, 6, false)

    // Multi-frequency sinusoidal grill (0.8 .. 4.8 MHz)
    val grillTop = cy + radius * 0.34f
    val grillBot = cy + radius * 0.66f
    val grillBands = 5
    val bandW = (radius * 2f) / grillBands
    val cycles = intArrayOf(6, 11, 18, 26, 36)
    for (b in 0 until grillBands) {
        drawSinusoidalGrill(
            canvas,
            cx - radius + b * bandW,
            grillTop,
            bandW,
            grillBot - grillTop,
            cycles[b]
        )
    }

    // Yellow-Red-Yellow bottom bar
    val botTop = cy + radius * 0.66f
    val botBot = cy + radius
    fillPaint.color = AndroidColor.rgb(225, 225, 0)
    canvas.drawRect(cx - radius, botTop, cx + radius, botBot, fillPaint)
    fillPaint.color = AndroidColor.rgb(210, 16, 16)
    canvas.drawRect(cx - radius * 0.28f, botTop, cx + radius * 0.28f, botBot, fillPaint)
    fillPaint.color = black
    canvas.drawRect(cx - radius * 0.05f, botTop, cx + radius * 0.05f, cy + radius * 0.86f, fillPaint)

    canvas.restore()

    strokePaint.color = white
    strokePaint.strokeWidth = max(2f, min(w, h) * 0.005f)
    canvas.drawCircle(cx, cy, radius, strokePaint)
}

internal fun TvTestCardPainter.drawEbu(canvas: AndroidCanvas, w: Float, h: Float) {
    // Full-frame 8 vertical color bars (75% primary body + 100% top/bottom reference bands)
    drawColorBarStrip(canvas, 0f, 0f, w, h * 0.12f, EBU_100_COLORS)
    drawColorBarStrip(canvas, 0f, h * 0.12f, w, h * 0.76f, EBU_75_COLORS)
    drawColorBarStrip(canvas, 0f, h * 0.88f, w, h * 0.12f, EBU_100_COLORS)

    // Crisp broadcast edge markers
    val markerLen = min(w, h) * 0.032f
    val white = AndroidColor.rgb(245, 245, 245)
    strokePaint.color = white
    strokePaint.strokeWidth = max(1.8f, min(w, h) * 0.004f)
    val barW = w / 8f
    for (i in 1 until 8) {
        val bx = i * barW
        canvas.drawLine(bx, h * 0.12f - markerLen * 0.45f, bx, h * 0.12f + markerLen * 0.45f, strokePaint)
        canvas.drawLine(bx, h * 0.88f - markerLen * 0.45f, bx, h * 0.88f + markerLen * 0.45f, strokePaint)
    }
    canvas.drawRect(1f, 1f, w - 1f, h - 1f, strokePaint)
}

internal fun TvTestCardPainter.drawFubk(canvas: AndroidCanvas, w: Float, h: Float) {
    val bgDark = AndroidColor.rgb(90, 90, 90)
    val bgLight = AndroidColor.rgb(118, 118, 118)
    val white = AndroidColor.rgb(236, 236, 236)
    val black = AndroidColor.rgb(16, 16, 16)

    // Gray checkerboard grid
    val cols = 16
    val rows = 12
    val cellW = w / cols
    val cellH = h / rows
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            fillPaint.color = if ((r + c) % 2 == 0) bgLight else bgDark
            canvas.drawRect(c * cellW, r * cellH, (c + 1) * cellW, (r + 1) * cellH, fillPaint)
        }
    }

    // Crisp grid lines
    strokePaint.color = AndroidColor.argb(140, 235, 235, 235)
    strokePaint.strokeWidth = max(1f, min(w, h) * 0.002f)
    for (c in 1 until cols) canvas.drawLine(c * cellW, 0f, c * cellW, h, strokePaint)
    for (r in 1 until rows) canvas.drawLine(0f, r * cellH, w, r * cellH, strokePaint)

    // 45-degree diagonal resolution stripes on side panels
    val cx = w * 0.5f
    val cy = h * 0.5f
    val radius = min(w, h) * 0.41f
    drawDiagonalResolutionBox(canvas, cellW * 0.6f, cy - radius * 0.55f, max(cellW * 1.6f, cx - radius - cellW * 0.9f), radius * 1.1f, white, black)
    drawDiagonalResolutionBox(canvas, w - cellW * 0.6f - max(cellW * 1.6f, cx - radius - cellW * 0.9f), cy - radius * 0.55f, max(cellW * 1.6f, cx - radius - cellW * 0.9f), radius * 1.1f, white, black)

    // Central circle
    canvas.save()
    clipPath.reset()
    clipPath.addCircle(cx, cy, radius, Path.Direction.CW)
    canvas.clipPath(clipPath)

    fillPaint.color = AndroidColor.rgb(128, 128, 128)
    canvas.drawRect(cx - radius, cy - radius, cx + radius, cy + radius, fillPaint)

    // Upper color bars
    drawColorBarStrip(canvas, cx - radius, cy - radius * 0.86f, radius * 2f, radius * 0.36f, PM5544_COLORS)

    // Grayscale steps
    drawGrayscaleSteps(canvas, cx - radius, cy - radius * 0.50f, radius * 2f, radius * 0.24f, 6, false)

    // Mid reference field + cross
    fillPaint.color = AndroidColor.rgb(128, 128, 128)
    canvas.drawRect(cx - radius, cy - radius * 0.26f, cx + radius, cy + radius * 0.26f, fillPaint)

    // Lower complementary chroma bars
    val lowerColors = intArrayOf(
        AndroidColor.rgb(0, 191, 191),
        AndroidColor.rgb(191, 0, 191),
        AndroidColor.rgb(191, 191, 0),
        AndroidColor.rgb(0, 0, 191),
        AndroidColor.rgb(0, 191, 0),
        AndroidColor.rgb(191, 0, 0)
    )
    drawColorBarStrip(canvas, cx - radius, cy + radius * 0.26f, radius * 2f, radius * 0.34f, lowerColors)

    // Bottom resolution grill + FuBK tag
    drawVerticalGrill(canvas, cx - radius, cy + radius * 0.60f, radius * 2f, radius * 0.40f, 28, white, black)
    fillPaint.color = black
    canvas.drawRect(cx - radius * 0.35f, cy - radius * 0.99f, cx + radius * 0.35f, cy - radius * 0.78f, fillPaint)
    textPaint.color = white
    textPaint.textSize = radius * 0.14f
    drawCenteredText(canvas, "FuBK / STORM", cx, cy - radius * 0.885f)

    // Central reference cross
    strokePaint.color = white
    strokePaint.strokeWidth = max(2f, radius * 0.014f)
    canvas.drawLine(cx - radius * 0.45f, cy, cx + radius * 0.45f, cy, strokePaint)
    canvas.drawLine(cx, cy - radius * 0.45f, cx, cy + radius * 0.45f, strokePaint)

    canvas.restore()

    strokePaint.color = white
    strokePaint.strokeWidth = max(2f, min(w, h) * 0.005f)
    canvas.drawCircle(cx, cy, radius, strokePaint)
}

internal fun TvTestCardPainter.drawIndianHead(canvas: AndroidCanvas, w: Float, h: Float) {
    // 1940s-70s RCA Monoscope monochrome aesthetic
    val bg = AndroidColor.rgb(42, 42, 42)
    val bright = AndroidColor.rgb(228, 224, 212)
    val mid = AndroidColor.rgb(138, 136, 128)
    val dark = AndroidColor.rgb(20, 20, 20)

    fillPaint.color = bg
    canvas.drawRect(0f, 0f, w, h, fillPaint)

    val cx = w * 0.5f
    val cy = h * 0.5f
    val minDim = min(w, h)

    // Outer concentric calibration rings
    val outerR = minDim * 0.46f
    val midR = minDim * 0.39f
    val innerR = minDim * 0.27f

    fillPaint.color = mid
    canvas.drawCircle(cx, cy, outerR, fillPaint)
    strokePaint.color = bright
    strokePaint.strokeWidth = max(2f, minDim * 0.005f)
    canvas.drawCircle(cx, cy, outerR, strokePaint)
    canvas.drawCircle(cx, cy, midR, strokePaint)

    fillPaint.color = dark
    canvas.drawCircle(cx, cy, innerR, fillPaint)
    strokePaint.color = bright
    canvas.drawCircle(cx, cy, innerR, strokePaint)

    // Four directional frequency resolution wedges
    drawResolutionWedge(canvas, cx, cy, -90f, innerR * 0.96f, outerR * 0.98f, 15, 11, bright, dark)
    drawResolutionWedge(canvas, cx, cy, 90f, innerR * 0.96f, outerR * 0.98f, 15, 11, bright, dark)
    drawResolutionWedge(canvas, cx, cy, 180f, innerR * 0.96f, outerR * 0.98f, 15, 11, bright, dark)
    drawResolutionWedge(canvas, cx, cy, 0f, innerR * 0.96f, outerR * 0.98f, 15, 11, bright, dark)

    // Contrast step strips left & right of inner ring
    val stripW = minDim * 0.055f
    val stripH = innerR * 1.15f
    drawVerticalGrayscaleSteps(canvas, cx - innerR * 1.32f, cy - stripH * 0.5f, stripW, stripH, 6)
    drawVerticalGrayscaleSteps(canvas, cx + innerR * 1.32f - stripW, cy - stripH * 0.5f, stripW, stripH, 6)

    // Numbered corner resolution circles (200, 300, 400, 500)
    val cR = minDim * 0.11f
    val cDx = w * 0.36f
    val cDy = h * 0.32f
    drawNumberedCornerCircle(canvas, cx - cDx, cy - cDy, cR, "200", bright, dark)
    drawNumberedCornerCircle(canvas, cx + cDx, cy - cDy, cR, "300", bright, dark)
    drawNumberedCornerCircle(canvas, cx - cDx, cy + cDy, cR, "400", bright, dark)
    drawNumberedCornerCircle(canvas, cx + cDx, cy + cDy, cR, "500", bright, dark)

    // Stylized monochrome geometric broadcast crest in upper-center
    val crestCy = cy - innerR * 0.10f
    val crestR = innerR * 0.52f
    strokePaint.color = bright
    strokePaint.strokeWidth = max(1.8f, minDim * 0.004f)
    canvas.drawCircle(cx, crestCy, crestR, strokePaint)

    // Feathered geometric crown arcs
    fillPaint.color = bright
    for (i in -4..4) {
        val angleDeg = -90f + i * 16f
        val rad = angleDeg * (PI.toFloat() / 180f)
        val x1 = cx + cos(rad) * (crestR * 0.52f)
        val y1 = crestCy + sin(rad) * (crestR * 0.52f)
        val x2 = cx + cos(rad) * (crestR * 0.94f)
        val y2 = crestCy + sin(rad) * (crestR * 0.94f)
        strokePaint.strokeWidth = max(2.2f, crestR * 0.09f)
        canvas.drawLine(x1, y1, x2, y2, strokePaint)
    }

    // Geometric profile medallion silhouette
    scratchPath.reset()
    scratchPath.moveTo(cx - crestR * 0.24f, crestCy + crestR * 0.44f)
    scratchPath.lineTo(cx - crestR * 0.26f, crestCy - crestR * 0.05f)
    scratchPath.lineTo(cx - crestR * 0.04f, crestCy - crestR * 0.30f)
    scratchPath.lineTo(cx + crestR * 0.22f, crestCy - crestR * 0.12f)
    scratchPath.lineTo(cx + crestR * 0.28f, crestCy + crestR * 0.08f)
    scratchPath.lineTo(cx + crestR * 0.18f, crestCy + crestR * 0.22f)
    scratchPath.lineTo(cx + crestR * 0.20f, crestCy + crestR * 0.44f)
    scratchPath.close()
    fillPaint.color = bright
    canvas.drawPath(scratchPath, fillPaint)

    fillPaint.color = dark
    canvas.drawCircle(cx + crestR * 0.06f, crestCy - crestR * 0.04f, crestR * 0.065f, fillPaint)

    // Monoscope label banner
    textPaint.color = bright
    textPaint.textSize = innerR * 0.19f
    drawCenteredText(canvas, "RCA STORM", cx, cy + innerR * 0.64f)
}

