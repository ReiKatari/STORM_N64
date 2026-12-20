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

internal fun TvTestCardPainter.drawUeit(canvas: AndroidCanvas, w: Float, h: Float) {
    val bg = AndroidColor.rgb(22, 22, 22)
    val white = AndroidColor.rgb(235, 235, 235)
    val gray = AndroidColor.rgb(122, 122, 122)
    val black = AndroidColor.rgb(14, 14, 14)

    fillPaint.color = bg
    canvas.drawRect(0f, 0f, w, h, fillPaint)

    // Outer alternating black/white grid border (castellations)
    val cols = 20
    val rows = 14
    val cellW = w / cols
    val cellH = h / rows
    for (c in 0 until cols) {
        fillPaint.color = if (c % 2 == 0) white else black
        canvas.drawRect(c * cellW, 0f, (c + 1) * cellW, cellH * 0.45f, fillPaint)
        canvas.drawRect(c * cellW, h - cellH * 0.45f, (c + 1) * cellW, h, fillPaint)
    }
    for (r in 0 until rows) {
        fillPaint.color = if (r % 2 == 0) white else black
        canvas.drawRect(0f, r * cellH, cellW * 0.45f, (r + 1) * cellH, fillPaint)
        canvas.drawRect(w - cellW * 0.45f, r * cellH, w, (r + 1) * cellH, fillPaint)
    }

    // Full alignment grid
    strokePaint.color = AndroidColor.argb(190, 220, 220, 220)
    strokePaint.strokeWidth = max(1f, min(w, h) * 0.0022f)
    for (c in 1 until cols) {
        val x = c * cellW
        canvas.drawLine(x, cellH * 0.45f, x, h - cellH * 0.45f, strokePaint)
    }
    for (r in 1 until rows) {
        val y = r * cellH
        canvas.drawLine(cellW * 0.45f, y, w - cellW * 0.45f, y, strokePaint)
    }

    // Diagonal alignment markers in corners
    val diagLen = min(w, h) * 0.14f
    strokePaint.color = white
    strokePaint.strokeWidth = max(1.5f, min(w, h) * 0.0035f)
    canvas.drawLine(cellW * 0.6f, cellH * 0.6f, cellW * 0.6f + diagLen, cellH * 0.6f + diagLen, strokePaint)
    canvas.drawLine(w - cellW * 0.6f, cellH * 0.6f, w - cellW * 0.6f - diagLen, cellH * 0.6f + diagLen, strokePaint)
    canvas.drawLine(cellW * 0.6f, h - cellH * 0.6f, cellW * 0.6f + diagLen, h - cellH * 0.6f - diagLen, strokePaint)
    canvas.drawLine(w - cellW * 0.6f, h - cellH * 0.6f, w - cellW * 0.6f - diagLen, h - cellH * 0.6f - diagLen, strokePaint)

    // Aspect-correct center circle
    val cx = w * 0.5f
    val cy = h * 0.5f
    val radius = min(w, h) * 0.41f

    canvas.save()
    clipPath.reset()
    clipPath.addCircle(cx, cy, radius, Path.Direction.CW)
    canvas.clipPath(clipPath)

    fillPaint.color = gray
    canvas.drawRect(cx - radius, cy - radius, cx + radius, cy + radius, fillPaint)

    // Header box (UEIT / STORM)
    val headerTop = cy - radius * 0.84f
    val headerBot = cy - radius * 0.56f
    fillPaint.color = black
    canvas.drawRect(cx - radius * 0.58f, headerTop, cx + radius * 0.58f, headerBot, fillPaint)
    textPaint.color = white
    textPaint.textSize = (headerBot - headerTop) * 0.54f
    drawCenteredText(canvas, "\u0423\u042d\u0418\u0422 / STORM", cx, (headerTop + headerBot) * 0.5f)

    // Top grayscale wedge (8 steps)
    val topGrayTop = cy - radius * 0.54f
    val topGrayBot = cy - radius * 0.36f
    drawGrayscaleSteps(canvas, cx - radius * 0.88f, topGrayTop, radius * 1.76f, topGrayBot - topGrayTop, 8, false)

    // 75% SMPTE/SECAM color bar band
    val colorTop = cy - radius * 0.33f
    val colorBot = cy + radius * 0.03f
    drawColorBarStrip(canvas, cx - radius * 0.94f, colorTop, radius * 1.88f, colorBot - colorTop, SMPTE_75_COLORS)

    // 4-frequency vertical resolution bars (200/300/400/500 TVL)
    val resTop = cy + radius * 0.06f
    val resBot = cy + radius * 0.48f
    val bandLeft = cx - radius * 0.86f
    val bandW = radius * 1.72f / 4f
    val tvlFrequencies = intArrayOf(12, 18, 26, 36)
    val tvlLabels = arrayOf("200", "300", "400", "500")
    for (i in 0 until 4) {
        val bx = bandLeft + i * bandW
        drawVerticalGrill(canvas, bx, resTop, bandW, resBot - resTop, tvlFrequencies[i], white, black)
        fillPaint.color = black
        canvas.drawRect(bx + bandW * 0.2f, resBot - (resBot - resTop) * 0.26f, bx + bandW * 0.8f, resBot - 2f, fillPaint)
        textPaint.color = white
        textPaint.textSize = (resBot - resTop) * 0.17f
        drawCenteredText(canvas, tvlLabels[i], bx + bandW * 0.5f, resBot - (resBot - resTop) * 0.13f)
    }

    // Bottom grayscale wedge (reversed)
    val botGrayTop = cy + radius * 0.51f
    val botGrayBot = cy + radius * 0.72f
    drawGrayscaleSteps(canvas, cx - radius * 0.82f, botGrayTop, radius * 1.64f, botGrayBot - botGrayTop, 8, true)

    // Bottom solid black pulse box
    fillPaint.color = black
    canvas.drawRect(cx - radius * 0.45f, cy + radius * 0.74f, cx + radius * 0.45f, cy + radius * 0.96f, fillPaint)
    fillPaint.color = white
    canvas.drawRect(cx - radius * 0.08f, cy + radius * 0.76f, cx + radius * 0.08f, cy + radius * 0.94f, fillPaint)

    // Center crosshair
    strokePaint.color = white
    strokePaint.strokeWidth = max(1.5f, radius * 0.009f)
    canvas.drawLine(cx - radius * 0.22f, cy, cx + radius * 0.22f, cy, strokePaint)
    canvas.drawLine(cx, cy - radius * 0.22f, cx, cy + radius * 0.22f, strokePaint)

    canvas.restore()

    // Crisp circle rim
    strokePaint.color = white
    strokePaint.strokeWidth = max(2f, min(w, h) * 0.005f)
    canvas.drawCircle(cx, cy, radius, strokePaint)
}

internal fun TvTestCardPainter.drawTit0249(canvas: AndroidCanvas, w: Float, h: Float) {
    val bg = AndroidColor.rgb(26, 26, 26)
    val light = AndroidColor.rgb(232, 232, 232)
    val mid = AndroidColor.rgb(128, 128, 128)
    val dark = AndroidColor.rgb(18, 18, 18)

    fillPaint.color = bg
    canvas.drawRect(0f, 0f, w, h, fillPaint)

    val cx = w * 0.5f
    val cy = h * 0.5f
    val minDim = min(w, h)

    // Outer border frame + calibration scales
    val pad = minDim * 0.05f
    strokePaint.color = light
    strokePaint.strokeWidth = max(1.8f, minDim * 0.004f)
    canvas.drawRect(pad, pad, w - pad, h - pad, strokePaint)

    // Crisp diagonal axes
    strokePaint.color = AndroidColor.rgb(175, 175, 175)
    strokePaint.strokeWidth = max(1.2f, minDim * 0.0025f)
    canvas.drawLine(pad, pad, w - pad, h - pad, strokePaint)
    canvas.drawLine(w - pad, pad, pad, h - pad, strokePaint)

    // Horizontal and vertical calibration scale ticks
    val hSteps = 24
    val vSteps = 16
    for (i in 1 until hSteps) {
        val x = pad + (w - 2f * pad) * (i.toFloat() / hSteps)
        val tick = if (i % 4 == 0) minDim * 0.032f else minDim * 0.016f
        canvas.drawLine(x, pad, x, pad + tick, strokePaint)
        canvas.drawLine(x, h - pad - tick, x, h - pad, strokePaint)
    }
    for (i in 1 until vSteps) {
        val y = pad + (h - 2f * pad) * (i.toFloat() / vSteps)
        val tick = if (i % 4 == 0) minDim * 0.032f else minDim * 0.016f
        canvas.drawLine(pad, y, pad + tick, y, strokePaint)
        canvas.drawLine(w - pad - tick, y, w - pad, y, strokePaint)
    }

    // 4 corner resolution circles
    val cornerR = minDim * 0.135f
    val cornerOffsetX = w * 0.34f
    val cornerOffsetY = h * 0.30f
    drawBullseye(canvas, cx - cornerOffsetX, cy - cornerOffsetY, cornerR, light, dark, 5)
    drawBullseye(canvas, cx + cornerOffsetX, cy - cornerOffsetY, cornerR, light, dark, 5)
    drawBullseye(canvas, cx - cornerOffsetX, cy + cornerOffsetY, cornerR, light, dark, 5)
    drawBullseye(canvas, cx + cornerOffsetX, cy + cornerOffsetY, cornerR, light, dark, 5)

    // 4 converging optical resolution wedges (top, bottom, left, right)
    val wedgeOuter = minDim * 0.43f
    val wedgeInner = minDim * 0.15f
    drawResolutionWedge(canvas, cx, cy, -90f, wedgeInner, wedgeOuter, 17, 13, light, dark)
    drawResolutionWedge(canvas, cx, cy, 90f, wedgeInner, wedgeOuter, 17, 13, light, dark)
    drawResolutionWedge(canvas, cx, cy, 180f, wedgeInner, wedgeOuter, 17, 13, light, dark)
    drawResolutionWedge(canvas, cx, cy, 0f, wedgeInner, wedgeOuter, 17, 13, light, dark)

    // Central large bullseye
    val centerR = minDim * 0.19f
    fillPaint.color = mid
    canvas.drawCircle(cx, cy, centerR, fillPaint)
    drawBullseye(canvas, cx, cy, centerR * 0.94f, light, dark, 7)

    // 10-step contrast grayscale bar across lower third
    val barW = minDim * 0.72f
    val barH = minDim * 0.068f
    val barLeft = cx - barW * 0.5f
    val barTop = h - pad - barH * 1.65f
    drawGrayscaleSteps(canvas, barLeft, barTop, barW, barH, 10, false)
    strokePaint.color = light
    strokePaint.strokeWidth = max(1.2f, minDim * 0.0025f)
    canvas.drawRect(barLeft, barTop, barLeft + barW, barTop + barH, strokePaint)

    // Crisp chart badge
    fillPaint.color = dark
    val labelW = minDim * 0.24f
    val labelH = minDim * 0.055f
    canvas.drawRect(cx - labelW * 0.5f, pad + minDim * 0.025f, cx + labelW * 0.5f, pad + minDim * 0.025f + labelH, fillPaint)
    textPaint.color = light
    textPaint.textSize = labelH * 0.62f
    drawCenteredText(canvas, "\u0422\u0418\u0422-0249", cx, pad + minDim * 0.025f + labelH * 0.5f)
}

internal fun TvTestCardPainter.drawSmpte(canvas: AndroidCanvas, w: Float, h: Float) {
    val topH = h * 0.67f
    val midH = h * 0.75f

    // Top 67%: 75%-intensity bars
    drawColorBarStrip(canvas, 0f, 0f, w, topH, SMPTE_75_COLORS)

    // Middle 8%: reverse castellations
    val midColors = intArrayOf(
        AndroidColor.rgb(0, 0, 191),
        AndroidColor.rgb(16, 16, 16),
        AndroidColor.rgb(191, 0, 191),
        AndroidColor.rgb(16, 16, 16),
        AndroidColor.rgb(0, 191, 191),
        AndroidColor.rgb(16, 16, 16),
        AndroidColor.rgb(191, 191, 191)
    )
    drawColorBarStrip(canvas, 0f, topH, w, midH - topH, midColors)

    // Bottom 25%: -I, White 100%, +Q, Black, PLUGE (-4%/0%/+4%), Black
    val unit = w / 28f
    var x = 0f

    fillPaint.color = AndroidColor.rgb(0, 33, 76) // -I
    canvas.drawRect(x, midH, x + unit * 5f, h, fillPaint)
    x += unit * 5f

    fillPaint.color = AndroidColor.rgb(255, 255, 255) // White 100%
    canvas.drawRect(x, midH, x + unit * 5f, h, fillPaint)
    x += unit * 5f

    fillPaint.color = AndroidColor.rgb(50, 0, 106) // +Q
    canvas.drawRect(x, midH, x + unit * 5f, h, fillPaint)
    x += unit * 5f

    fillPaint.color = AndroidColor.rgb(16, 16, 16) // Black
    canvas.drawRect(x, midH, x + unit * 5f, h, fillPaint)
    x += unit * 5f

    // PLUGE (-4%, 0%, +4%)
    val plugeW = unit * (4f / 3f)
    fillPaint.color = AndroidColor.rgb(6, 6, 6)
    canvas.drawRect(x, midH, x + plugeW, h, fillPaint)
    fillPaint.color = AndroidColor.rgb(16, 16, 16)
    canvas.drawRect(x + plugeW, midH, x + plugeW * 2f, h, fillPaint)
    fillPaint.color = AndroidColor.rgb(28, 28, 28)
    canvas.drawRect(x + plugeW * 2f, midH, x + unit * 4f, h, fillPaint)
    x += unit * 4f

    fillPaint.color = AndroidColor.rgb(16, 16, 16) // Trailing Black
    canvas.drawRect(x, midH, w, h, fillPaint)
}

