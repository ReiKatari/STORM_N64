package com.stormn64.emulator.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun TvTestCardPainter.drawUeit(canvas: AndroidCanvas, fx: Float, fy: Float, fw: Float, fh: Float) {
    val gridBg = AndroidColor.rgb(112, 112, 112)
    val gridLine = AndroidColor.rgb(198, 198, 198)
    val circleBg = AndroidColor.rgb(180, 180, 180)
    val darkBlock = AndroidColor.rgb(102, 102, 102)
    val white = AndroidColor.rgb(255, 255, 255)
    val black = AndroidColor.rgb(0, 0, 0)

    fillPaint.color = gridBg
    canvas.drawRect(fx, fy, fx + fw, fy + fh, fillPaint)

    // Authentic medium-dark gray alignment grid
    val cols = 16
    val rows = 12
    val bx = fw * 0.03f
    val by = fh * 0.032f
    val iw = fw - 2f * bx
    val ih = fh - 2f * by
    val cellW = iw / cols
    val cellH = ih / rows

    strokePaint.color = gridLine
    strokePaint.strokeWidth = max(1.1f, fw * 0.0024f)
    for (c in 0..cols) {
        val x = fx + bx + c * cellW
        canvas.drawLine(x, fy + by, x, fy + by + ih, strokePaint)
    }
    for (r in 0..rows) {
        val y = fy + by + r * cellH
        canvas.drawLine(fx + bx, y, fx + bx + iw, y, strokePaint)
    }

    // B/W castellated outer border matching reference ticks
    for (c in 0 until cols) {
        val x = fx + bx + c * cellW
        val x2 = x + cellW
        fillPaint.color = if (c % 2 == 0) white else black
        canvas.drawRect(x, fy, x2, fy + by * 0.55f, fillPaint)
        canvas.drawRect(x, fy + fh - by * 0.55f, x2, fy + fh, fillPaint)
        fillPaint.color = if (c % 2 == 0) black else white
        canvas.drawRect(x, fy + by * 0.55f, x2, fy + by, fillPaint)
        canvas.drawRect(x, fy + fh - by, x2, fy + fh - by * 0.55f, fillPaint)
    }
    for (r in 0 until rows) {
        val y = fy + by + r * cellH
        val y2 = y + cellH
        fillPaint.color = if (r % 2 == 0) white else black
        canvas.drawRect(fx, y, fx + bx * 0.55f, y2, fillPaint)
        canvas.drawRect(fx + fw - bx * 0.55f, y, fx + fw, y2, fillPaint)
        fillPaint.color = if (r % 2 == 0) black else white
        canvas.drawRect(fx + bx * 0.55f, y, fx + bx, y2, fillPaint)
        canvas.drawRect(fx + fw - bx, y, fx + fw - bx * 0.55f, y2, fillPaint)
    }
    // Solid white corner caps
    fillPaint.color = white
    canvas.drawRect(fx, fy, fx + bx, fy + by, fillPaint)
    canvas.drawRect(fx + fw - bx, fy, fx + fw, fy + by, fillPaint)
    canvas.drawRect(fx, fy + fh - by, fx + bx, fy + fh, fillPaint)
    canvas.drawRect(fx + fw - bx, fy + fh - by, fx + fw, fy + fh, fillPaint)

    // Large central light-gray circle
    val cx = fx + fw * 0.5f
    val cy = fy + fh * 0.5f
    val mainR = fh * 0.415f
    fillPaint.color = circleBg
    canvas.drawCircle(cx, cy, mainR, fillPaint)

    // Top and bottom dark tile blocks inside center circle
    val topTileY = fy + fh * 0.112f
    val botTileY = fy + fh * 0.838f
    val tileH = fh * 0.024f
    val tileGap = fw * 0.004f
    for (rowIdx in 0..1) {
        val ryTop = topTileY + rowIdx * (tileH + tileGap)
        val ryBot = botTileY + rowIdx * (tileH + tileGap)
        val totalW = fw * 0.156f
        val tw = (totalW - tileGap * 2f) / 3f
        fillPaint.color = darkBlock
        for (k in 0..2) {
            val tx = cx - totalW * 0.5f + k * (tw + tileGap)
            canvas.drawRect(tx, ryTop, tx + tw, ryTop + tileH, fillPaint)
            canvas.drawRect(tx, ryBot, tx + tw, ryBot + tileH, fillPaint)
        }
    }
    // Wider row of 10 dark squares just above pastel bars
    val sqY = fy + fh * 0.192f
    val sqH = fh * 0.042f
    val sqW = fw * 0.036f
    val sqGap = fw * 0.005f
    val totalSqW = 10f * sqW + 9f * sqGap
    fillPaint.color = darkBlock
    for (k in 0 until 10) {
        val sx = cx - totalSqW * 0.5f + k * (sqW + sqGap)
        canvas.drawRect(sx, sqY, sx + sqW, sqY + sqH, fillPaint)
    }

    // Row 1: Pastel 6 color bars + flanking light/dark gray blocks
    val pastelTop = fy + fh * 0.242f
    val pastelBot = fy + fh * 0.340f
    drawColorBarStrip(canvas, fx + bx, pastelTop, iw, pastelBot - pastelTop, TvTestCardPainter.UEIT_PASTEL_COLORS)

    // Row 2: 10-step grayscale row (black to white + flanking black caps)
    val grayTop = fy + fh * 0.340f
    val grayBot = fy + fh * 0.398f
    fillPaint.color = black
    canvas.drawRect(fx + bx, grayTop, fx + bx + iw, grayBot, fillPaint)
    val gsLeft = fx + fw * 0.148f
    val gsWidth = fw * 0.704f
    drawGrayscaleStepsRaw(canvas, gsLeft, grayTop, gsWidth, grayBot - grayTop, 9)

    // Row 3: Chroma alternating strips (clipped cleanly inside circle width)
    canvas.save()
    clipPath.reset()
    clipPath.addCircle(cx, cy, mainR, Path.Direction.CW)
    canvas.clipPath(clipPath)

    val chromaTop = fy + fh * 0.398f
    val chromaBot = fy + fh * 0.448f
    val chromaLeft = fx + fw * 0.188f
    val chromaRight = fx + fw * 0.812f
    val chromaW = chromaRight - chromaLeft
    val stripCount = 30
    val stripW = chromaW / stripCount
    val sec1 = intArrayOf(AndroidColor.rgb(96, 191, 96), AndroidColor.rgb(191, 96, 191))
    val sec2 = intArrayOf(AndroidColor.rgb(191, 191, 96), AndroidColor.rgb(96, 96, 191))
    val sec3 = intArrayOf(AndroidColor.rgb(191, 96, 96), AndroidColor.rgb(96, 191, 191))
    for (i in 0 until stripCount) {
        val sx = chromaLeft + i * stripW
        fillPaint.color = when {
            i < 10 -> sec1[i % 2]
            i < 20 -> sec2[(i - 10) % 2]
            else -> sec3[(i - 20) % 2]
        }
        canvas.drawRect(sx, chromaTop, sx + stripW + 0.5f, chromaBot, fillPaint)
    }

    // Row 4: Center linearity ramps + 4 dark gray square blocks
    val linTop = fy + fh * 0.450f
    val linBot = fy + fh * 0.552f
    val linMidY = (linTop + linBot) * 0.5f
    val leftZoneR = fx + fw * 0.386f
    val rightZoneL = fx + fw * 0.614f
    // Left upper light-gray, lower black with white diagonal ramp
    fillPaint.color = AndroidColor.rgb(191, 191, 191)
    canvas.drawRect(fx + fw * 0.18f, linTop, leftZoneR, linMidY, fillPaint)
    fillPaint.color = black
    canvas.drawRect(fx + fw * 0.18f, linMidY, leftZoneR, linBot, fillPaint)
    strokePaint.color = white
    strokePaint.strokeWidth = max(1.2f, fh * 0.004f)
    canvas.drawLine(fx + fw * 0.21f, linBot - 1f, leftZoneR - fw * 0.02f, linMidY + 1f, strokePaint)
    // Small vertical reference tick on far left
    fillPaint.color = black
    canvas.drawRect(fx + fw * 0.203f, linTop, fx + fw * 0.209f, linMidY, fillPaint)
    // Right upper black with white diagonal ramp, lower light-gray
    fillPaint.color = black
    canvas.drawRect(rightZoneL, linTop, fx + fw * 0.82f, linMidY, fillPaint)
    fillPaint.color = AndroidColor.rgb(191, 191, 191)
    canvas.drawRect(rightZoneL, linMidY, fx + fw * 0.82f, linBot, fillPaint)
    strokePaint.color = white
    canvas.drawLine(rightZoneL + fw * 0.02f, linMidY - 1f, fx + fw * 0.79f, linTop + 1f, strokePaint)
    // Central 2 solid dark blocks with thin white cross inside middle
    fillPaint.color = darkBlock
    val blockW = fw * 0.072f
    canvas.drawRect(leftZoneR, linTop, leftZoneR + blockW, linBot, fillPaint)
    canvas.drawRect(rightZoneL - blockW, linTop, rightZoneL, linBot, fillPaint)
    strokePaint.color = white
    strokePaint.strokeWidth = max(1f, fw * 0.002f)
    canvas.drawLine(cx - fw * 0.045f, linMidY, cx + fw * 0.045f, linMidY, strokePaint)
    canvas.drawLine(cx, linTop, cx, linBot, strokePaint)
    // Tiny white dots inside dark blocks
    fillPaint.color = white
    canvas.drawRect(leftZoneR + blockW * 0.48f, linMidY - 1f, leftZoneR + blockW * 0.52f, linMidY + 1f, fillPaint)
    canvas.drawRect(rightZoneL - blockW * 0.52f, linMidY - 1f, rightZoneL - blockW * 0.48f, linMidY + 1f, fillPaint)

    // Row 5: Smooth green-to-magenta gradient
    val gradTop = fy + fh * 0.552f
    val gradBot = fy + fh * 0.605f
    fillPaint.shader = LinearGradient(
        fx + fw * 0.18f, gradTop, fx + fw * 0.82f, gradTop,
        AndroidColor.rgb(0, 232, 0), AndroidColor.rgb(255, 0, 255),
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(fx + fw * 0.18f, gradTop, fx + fw * 0.82f, gradBot, fillPaint)
    fillPaint.shader = null

    canvas.restore()

    // Row 6: Full-width multiburst band labeled "2 3 4 5 4 3 2"
    val mbTop = fy + fh * 0.605f
    val mbBot = fy + fh * 0.660f
    val mbLeft = fx + bx
    val mbSegs = intArrayOf(12, 18, 26, 36, 26, 18, 12, 10)
    val mbLabels = arrayOf("2", "3", "4", "5", "4", "3", "2", "")
    val mbSegW = iw / mbSegs.size
    for (i in mbSegs.indices) {
        val sx = mbLeft + i * mbSegW
        drawVerticalGrill(
            canvas, sx, mbTop, mbSegW, mbBot - mbTop, mbSegs[i],
            AndroidColor.rgb(188, 188, 188), AndroidColor.rgb(48, 48, 48)
        )
        if (mbLabels[i].isNotEmpty()) {
            fillPaint.color = AndroidColor.rgb(112, 112, 112)
            canvas.drawRect(sx + mbSegW * 0.02f, mbTop + (mbBot - mbTop) * 0.16f, sx + mbSegW * 0.18f, mbBot - (mbBot - mbTop) * 0.14f, fillPaint)
            textPaint.color = white
            textPaint.textSize = (mbBot - mbTop) * 0.60f
            drawCenteredText(canvas, mbLabels[i], sx + mbSegW * 0.10f, (mbTop + mbBot) * 0.5f)
        }
    }

    // Row 7: Full 75% color bars (75% Gray/Yellow/Cyan/Green/Magenta/Red/Blue/Black)
    val fullTop = fy + fh * 0.660f
    val fullBot = fy + fh * 0.760f
    drawColorBarStrip(canvas, fx + bx, fullTop, iw, fullBot - fullTop, TvTestCardPainter.UEIT_FULL_COLORS)

    // Row 8: Bottom alternating black / light-gray squares
    val sqBotTop = fy + fh * 0.760f
    val sqBotBot = fy + fh * 0.812f
    val botCount = 15
    val botStepW = iw / botCount
    fillPaint.color = AndroidColor.rgb(198, 198, 198)
    canvas.drawRect(fx + bx, sqBotTop, fx + bx + iw, sqBotBot, fillPaint)
    fillPaint.color = black
    for (i in 0 until botCount) {
        if (i % 2 == 1) {
            val sx = fx + bx + i * botStepW
            canvas.drawRect(sx + botStepW * 0.1f, sqBotTop + 1f, sx + botStepW * 0.9f, sqBotBot - 1f, fillPaint)
        }
    }

    // 4 corner light-gray circles with "3" / "4" multiburst blocks
    val cR = fh * 0.102f
    drawUeitCornerCircle(canvas, fx + fw * 0.150f, fy + fh * 0.140f, cR, "3", "4", circleBg, darkBlock, black)
    drawUeitCornerCircle(canvas, fx + fw * 0.850f, fy + fh * 0.140f, cR, "3", "4", circleBg, darkBlock, black)
    drawUeitCornerCircle(canvas, fx + fw * 0.150f, fy + fh * 0.860f, cR, "4", "3", circleBg, darkBlock, black)
    drawUeitCornerCircle(canvas, fx + fw * 0.850f, fy + fh * 0.860f, cR, "4", "3", circleBg, darkBlock, black)
}

internal fun TvTestCardPainter.drawUeitCornerCircle(
    canvas: AndroidCanvas,
    cx: Float,
    cy: Float,
    r: Float,
    topLabel: String,
    botLabel: String,
    circleBg: Int,
    darkBlock: Int,
    black: Int
) {
    fillPaint.color = circleBg
    canvas.drawCircle(cx, cy, r, fillPaint)

    val bx = cx - r * 0.34f
    val bw = r * 0.82f
    val bh = r * 0.34f
    val topY = cy - r * 0.48f
    val botY = cy + r * 0.14f

    // Top and bottom fine multiburst grills
    drawVerticalGrill(canvas, bx, topY, bw, bh, 14, AndroidColor.rgb(210, 210, 210), AndroidColor.rgb(42, 42, 42))
    drawVerticalGrill(canvas, bx, botY, bw, bh, 14, AndroidColor.rgb(210, 210, 210), AndroidColor.rgb(42, 42, 42))
    // Solid gray midline inside each corner grill
    fillPaint.color = darkBlock
    canvas.drawRect(bx, topY + bh * 0.62f, bx + bw * 0.46f, topY + bh, fillPaint)
    canvas.drawRect(bx + bw * 0.54f, topY + bh * 0.62f, bx + bw, topY + bh, fillPaint)
    canvas.drawRect(bx, botY, bx + bw * 0.46f, botY + bh * 0.38f, fillPaint)
    canvas.drawRect(bx + bw * 0.54f, botY, bx + bw, botY + bh * 0.38f, fillPaint)

    textPaint.color = black
    textPaint.textSize = r * 0.32f
    drawCenteredText(canvas, topLabel, cx - r * 0.52f, topY + bh * 0.5f)
    drawCenteredText(canvas, botLabel, cx - r * 0.52f, botY + bh * 0.5f)
}

internal fun TvTestCardPainter.drawTit0249(canvas: AndroidCanvas, fx: Float, fy: Float, fw: Float, fh: Float) {
    val white = AndroidColor.rgb(248, 248, 248)
    val gray = AndroidColor.rgb(112, 112, 112)
    val black = AndroidColor.rgb(10, 10, 10)

    fillPaint.color = white
    canvas.drawRect(fx, fy, fx + fw, fy + fh, fillPaint)

    val colW = fw / 8f
    val rowH = fh / 6f

    // Gray outer border blocks
    fillPaint.color = gray
    canvas.drawRect(fx, fy, fx + fw, fy + rowH, fillPaint)
    canvas.drawRect(fx, fy + fh - rowH, fx + fw, fy + fh, fillPaint)
    canvas.drawRect(fx, fy + rowH, fx + colW, fy + fh - rowH, fillPaint)
    canvas.drawRect(fx + fw - colW, fy + rowH, fx + fw, fy + fh - rowH, fillPaint)

    // Corner extended gray blocks (2x1.8 area around corner circles)
    canvas.drawRect(fx, fy, fx + colW * 2f, fy + rowH * 1.82f, fillPaint)
    canvas.drawRect(fx + fw - colW * 2f, fy, fx + fw, fy + rowH * 1.82f, fillPaint)
    canvas.drawRect(fx, fy + fh - rowH * 1.82f, fx + colW * 2f, fy + fh, fillPaint)
    canvas.drawRect(fx + fw - colW * 2f, fy + fh - rowH * 1.82f, fx + fw, fy + fh, fillPaint)

    // Crisp inner white grid cells
    fillPaint.color = white
    canvas.drawRect(fx + colW, fy + rowH, fx + fw - colW, fy + fh - rowH, fillPaint)
    // Re-fill gray corner blocks inside 1..2 cols
    fillPaint.color = gray
    canvas.drawRect(fx + colW, fy + rowH, fx + colW * 2f, fy + rowH * 1.82f, fillPaint)
    canvas.drawRect(fx + fw - colW * 2f, fy + rowH, fx + fw - colW, fy + rowH * 1.82f, fillPaint)
    canvas.drawRect(fx + colW, fy + fh - rowH * 1.82f, fx + colW * 2f, fy + fh - rowH, fillPaint)
    canvas.drawRect(fx + fw - colW * 2f, fy + fh - rowH * 1.82f, fx + fw - colW, fy + fh - rowH, fillPaint)

    // Black frame grid lines
    strokePaint.color = black
    strokePaint.strokeWidth = max(1.6f, fw * 0.0052f)
    for (c in 0..8) {
        val x = fx + c * colW
        if (c == 0 || c == 8) {
            canvas.drawLine(x, fy, x, fy + fh, strokePaint)
        } else if (c == 1 || c == 7) {
            canvas.drawLine(x, fy + rowH, x, fy + fh - rowH, strokePaint)
        } else {
            canvas.drawLine(x, fy, x, fy + rowH, strokePaint)
            canvas.drawLine(x, fy + fh - rowH, x, fy + fh, strokePaint)
        }
    }
    for (r in 0..6) {
        val y = fy + r * rowH
        canvas.drawLine(fx, y, fx + fw, y, strokePaint)
    }
    // Extra inner square borders separating the side resolution boxes
    canvas.drawLine(fx + colW * 2f, fy + rowH, fx + colW * 2f, fy + fh - rowH, strokePaint)
    canvas.drawLine(fx + fw - colW * 2f, fy + rowH, fx + fw - colW * 2f, fy + fh - rowH, strokePaint)
    // Diagonal corner cross lines
    canvas.drawLine(fx + colW * 2f, fy + rowH, fx + colW * 3.1f, fy + rowH * 2.1f, strokePaint)
    canvas.drawLine(fx + fw - colW * 2f, fy + rowH, fx + fw - colW * 3.1f, fy + rowH * 2.1f, strokePaint)
    canvas.drawLine(fx + colW * 2f, fy + fh - rowH, fx + colW * 3.1f, fy + fh - rowH * 2.1f, strokePaint)
    canvas.drawLine(fx + fw - colW * 2f, fy + fh - rowH, fx + fw - colW * 3.1f, fy + fh - rowH * 2.1f, strokePaint)

    // Side label glyphs kept for post-circle foreground pass
    val sideLabels = arrayOf("\u0411", "\u0412", "\u0413", "\u0414")

    // Small side resolution bar boxes (200/300, 350/400, 450/500, 550/600)
    drawTitSideResBox(canvas, fx + colW * 1.5f, fy + rowH * 2.5f, colW * 0.8f, rowH * 0.8f, "200", "300", 3, black)
    drawTitSideResBox(canvas, fx + colW * 1.5f, fy + rowH * 3.5f, colW * 0.8f, rowH * 0.8f, "350", "400", 5, black)
    drawTitSideResBox(canvas, fx + fw - colW * 1.5f, fy + rowH * 2.5f, colW * 0.8f, rowH * 0.8f, "450", "500", 6, black)
    drawTitSideResBox(canvas, fx + fw - colW * 1.5f, fy + rowH * 3.5f, colW * 0.8f, rowH * 0.8f, "550", "600", 7, black)

    // Main central white circle with thick black outline
    val cx = fx + fw * 0.5f
    val cy = fy + fh * 0.5f
    val mainR = fh * 0.345f
    fillPaint.color = white
    canvas.drawCircle(cx, cy, mainR, fillPaint)
    strokePaint.color = black
    strokePaint.strokeWidth = max(2.2f, fh * 0.0085f)
    canvas.drawCircle(cx, cy, mainR, strokePaint)

    // 4 corner small concentric bullseyes
    val br = fh * 0.028f
    drawBullseyeRings(canvas, fx + colW * 1.76f, fy + rowH * 1.72f, br, white, black, 4)
    drawBullseyeRings(canvas, fx + fw - colW * 1.76f, fy + rowH * 1.72f, br, white, black, 4)
    drawBullseyeRings(canvas, fx + colW * 1.76f, fy + fh - rowH * 1.72f, br, white, black, 4)
    drawBullseyeRings(canvas, fx + fw - colW * 1.76f, fy + fh - rowH * 1.72f, br, white, black, 4)

    // 4 corner white circles with "3 4 5 6" wedges (sized so border labels 2, 7, B, D remain 100% visible)
    val cr = fh * 0.118f
    drawTitCornerCircle(canvas, fx + fw * 0.140f, fy + fh * 0.152f, cr, 0f, white, black)
    drawTitCornerCircle(canvas, fx + fw * 0.860f, fy + fh * 0.152f, cr, 90f, white, black)
    drawTitCornerCircle(canvas, fx + fw * 0.140f, fy + fh * 0.848f, cr, -90f, white, black)
    drawTitCornerCircle(canvas, fx + fw * 0.860f, fy + fh * 0.848f, cr, 180f, white, black)

    // Draw border labels and triangle markers above corner circles so 2, 7, B, D are never obscured
    textPaint.color = black
    textPaint.textSize = fh * 0.052f
    for (i in 0 until 6) {
        val baseX = fx + (i + 1.5f) * colW
        val tx = when (i) {
            0 -> baseX + colW * 0.24f
            5 -> baseX - colW * 0.24f
            else -> baseX
        }
        val lbl = (i + 2).toString()
        drawCenteredText(canvas, lbl, tx, fy + rowH * 0.34f)
        drawCenteredText(canvas, lbl, tx, fy + fh - rowH * 0.28f)
    }
    for (i in 0 until 4) {
        val ty = fy + (i + 1.5f) * rowH
        drawCenteredText(canvas, sideLabels[i], fx + colW * 0.28f, ty)
        drawCenteredText(canvas, sideLabels[i], fx + fw - colW * 0.28f, ty)
    }
    drawTriangleMarker(canvas, fx + colW * 1.48f, fy + rowH * 0.06f, fh * 0.022f, -90f, white, black)
    drawTriangleMarker(canvas, fx + fw - colW * 1.48f, fy + rowH * 0.06f, fh * 0.022f, -90f, white, black)
    drawTriangleMarker(canvas, fx + colW * 1.48f, fy + fh - rowH * 0.06f, fh * 0.022f, 90f, white, black)
    drawTriangleMarker(canvas, fx + fw - colW * 1.48f, fy + fh - rowH * 0.06f, fh * 0.022f, 90f, white, black)
    drawTriangleMarker(canvas, fx + colW * 0.06f, fy + rowH * 1.5f, fh * 0.022f, 180f, white, black)
    drawTriangleMarker(canvas, fx + fw - colW * 0.06f, fy + rowH * 1.5f, fh * 0.022f, 0f, white, black)
    drawTriangleMarker(canvas, fx + colW * 0.06f, fy + rowH * 4.5f, fh * 0.022f, 180f, white, black)
    drawTriangleMarker(canvas, fx + fw - colW * 0.06f, fy + rowH * 4.5f, fh * 0.022f, 0f, white, black)

    // Center interior: 4 grayscale scales labeled 3..8
    val topGsW = fw * 0.23f
    val topGsH = fh * 0.055f
    drawTitGrayscaleH(canvas, cx - fw * 0.105f, cy - fh * 0.258f, topGsW, topGsH, black)
    drawTitGrayscaleH(canvas, cx - fw * 0.105f, cy + fh * 0.215f, topGsW, topGsH, black)
    drawTitGrayscaleV(canvas, cx - fw * 0.195f, cy - fh * 0.130f, fw * 0.036f, fh * 0.295f, true, black)
    drawTitGrayscaleV(canvas, cx + fw * 0.159f, cy - fh * 0.130f, fw * 0.036f, fh * 0.295f, false, black)

    // "Таблица 0249 бис" text inside upper-left quadrant with crisp margins
    textPaint.color = black
    textPaint.textSize = fh * 0.036f
    drawCenteredText(canvas, "\u0422\u0430\u0431\u043b\u0438\u0446\u0430", cx - fw * 0.095f, cy - fh * 0.125f)
    drawCenteredText(canvas, "0249", cx - fw * 0.105f, cy - fh * 0.074f)
    textPaint.textSize = fh * 0.022f
    drawCenteredText(canvas, "\u0431\u0438\u0441", cx - fw * 0.050f, cy - fh * 0.090f)

    // Central bullseye
    drawBullseyeRings(canvas, cx, cy, fh * 0.028f, white, black, 4)

    // Central vertical wedge (300..600) + left/right horizontal wedges
    drawTitLinearWedgeV(canvas, cx, cy - fh * 0.185f, cy - fh * 0.036f, fw * 0.056f, fw * 0.020f, black)
    textPaint.color = black
    textPaint.textSize = fh * 0.028f
    drawCenteredText(canvas, "300", cx + fw * 0.058f, cy - fh * 0.175f)
    drawCenteredText(canvas, "400", cx + fw * 0.058f, cy - fh * 0.122f)
    drawCenteredText(canvas, "500", cx + fw * 0.058f, cy - fh * 0.072f)
    drawCenteredText(canvas, "600", cx + fw * 0.058f, cy - fh * 0.040f)

    drawTitLinearWedgeH(canvas, cx - fw * 0.152f, cx - fw * 0.028f, cy, fh * 0.064f, fh * 0.020f, black)
    drawTitLinearWedgeH(canvas, cx + fw * 0.152f, cx + fw * 0.028f, cy, fh * 0.064f, fh * 0.020f, black)

    // Center black horizontal bar with end caps
    val barTop = cy + fh * 0.072f
    val barH = fh * 0.032f
    fillPaint.color = black
    canvas.drawRect(cx - fw * 0.060f, barTop, cx + fw * 0.060f, barTop + barH, fillPaint)
    canvas.drawRect(cx - fw * 0.062f, barTop - fh * 0.008f, cx - fw * 0.055f, barTop + barH + fh * 0.008f, fillPaint)
    canvas.drawRect(cx + fw * 0.055f, barTop - fh * 0.008f, cx + fw * 0.062f, barTop + barH + fh * 0.008f, fillPaint)

    // Bottom multiburst 450 500 550 600
    val mbW = fw * 0.244f
    val mbSegW = mbW / 4f
    val mbTop = cy + fh * 0.174f
    val mbH = fh * 0.026f
    val mbLeft = cx - mbW * 0.5f
    val mbFreqs = intArrayOf(6, 9, 12, 16)
    val mbNames = arrayOf("450", "500", "550", "600")
    textPaint.textSize = fh * 0.030f
    for (i in 0 until 4) {
        val sx = mbLeft + i * mbSegW
        drawVerticalGrill(canvas, sx + 1f, mbTop, mbSegW - 2f, mbH, mbFreqs[i], white, black)
        drawCenteredText(canvas, mbNames[i], sx + mbSegW * 0.5f, mbTop - fh * 0.020f)
    }
}

internal fun TvTestCardPainter.drawTitCornerCircle(
    canvas: AndroidCanvas,
    cx: Float,
    cy: Float,
    r: Float,
    rotDeg: Float,
    white: Int,
    black: Int
) {
    fillPaint.color = white
    canvas.drawCircle(cx, cy, r, fillPaint)
    strokePaint.color = black
    strokePaint.strokeWidth = max(1.5f, r * 0.04f)
    canvas.drawCircle(cx, cy, r, strokePaint)

    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(rotDeg)
    // Tapered optical resolution wedge
    strokePaint.color = black
    strokePaint.strokeWidth = max(0.8f, r * 0.018f)
    val x0 = -r * 0.68f
    val x1 = r * 0.62f
    for (i in 0 until 8) {
        val t = (i / 7f) - 0.5f
        canvas.drawLine(x0, t * r * 0.52f, x1, t * r * 0.20f, strokePaint)
    }
    // Ticks below wedge
    for (k in 0..4) {
        val tx = x0 + k * (x1 - x0) / 4f
        canvas.drawLine(tx, r * 0.26f, tx, r * 0.52f, strokePaint)
    }
    canvas.restore()

    // Number labels 3 4 5 6
    textPaint.color = black
    textPaint.textSize = r * 0.24f
    val lbls = arrayOf("3", "4", "5", "6")
    for (k in 0..3) {
        val ox = (k - 1.5f) * r * 0.34f
        when (rotDeg.roundToInt()) {
            0 -> drawCenteredText(canvas, lbls[k], cx + ox, cy - r * 0.42f)
            90 -> drawCenteredText(canvas, lbls[k], cx + r * 0.42f, cy + ox)
            -90 -> drawCenteredText(canvas, lbls[k], cx - r * 0.42f, cy - ox)
            else -> drawCenteredText(canvas, lbls[k], cx - ox, cy + r * 0.42f)
        }
    }
}

internal fun TvTestCardPainter.drawTitSideResBox(
    canvas: AndroidCanvas,
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    topLabel: String,
    botLabel: String,
    bars: Int,
    black: Int
) {
    textPaint.color = black
    textPaint.textSize = h * 0.24f
    drawCenteredText(canvas, topLabel, cx, cy - h * 0.32f)
    drawCenteredText(canvas, botLabel, cx, cy + h * 0.14f)
    val bw = w * 0.42f
    val bh = h * 0.24f
    drawVerticalGrill(canvas, cx - bw * 0.5f, cy - h * 0.20f, bw, bh, bars, black, AndroidColor.WHITE)
    drawVerticalGrill(canvas, cx - bw * 0.5f, cy + h * 0.26f, bw, bh, bars + 1, black, AndroidColor.WHITE)
}

internal fun TvTestCardPainter.drawTitGrayscaleH(canvas: AndroidCanvas, x: Float, y: Float, w: Float, h: Float, black: Int) {
    val steps = 6
    val sw = w / steps
    textPaint.color = black
    textPaint.textSize = h * 0.72f
    for (i in 0 until steps) {
        val v = (232f * (steps - 1 - i) / (steps - 1)).roundToInt()
        fillPaint.color = AndroidColor.rgb(v, v, v)
        canvas.drawRect(x + i * sw, y, x + (i + 1) * sw + 0.5f, y + h, fillPaint)
        drawCenteredText(canvas, (i + 3).toString(), x + (i + 0.5f) * sw, y - h * 0.48f)
    }
}

internal fun TvTestCardPainter.drawTitGrayscaleV(
    canvas: AndroidCanvas,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    labelOnLeft: Boolean,
    black: Int
) {
    val steps = 6
    val sh = h / steps
    textPaint.color = black
    textPaint.textSize = w * 0.90f
    for (i in 0 until steps) {
        val v = (232f * (steps - 1 - i) / (steps - 1)).roundToInt()
        fillPaint.color = AndroidColor.rgb(v, v, v)
        canvas.drawRect(x, y + i * sh, x + w, y + (i + 1) * sh + 0.5f, fillPaint)
        val lx = if (labelOnLeft) x - w * 0.52f else x + w * 1.52f
        drawCenteredText(canvas, (i + 3).toString(), lx, y + (i + 0.5f) * sh)
    }
}

internal fun TvTestCardPainter.drawTitLinearWedgeV(canvas: AndroidCanvas, cx: Float, y0: Float, y1: Float, w0: Float, w1: Float, black: Int) {
    strokePaint.color = black
    strokePaint.strokeWidth = max(0.8f, absFloat(w0) * 0.045f)
    for (i in 0 until 9) {
        val t = (i / 8f) - 0.5f
        canvas.drawLine(cx + t * w0, y0, cx + t * w1, y1, strokePaint)
    }
}

internal fun TvTestCardPainter.drawTitLinearWedgeH(canvas: AndroidCanvas, x0: Float, x1: Float, cy: Float, h0: Float, h1: Float, black: Int) {
    strokePaint.color = black
    strokePaint.strokeWidth = max(0.8f, absFloat(h0) * 0.045f)
    for (i in 0 until 9) {
        val t = (i / 8f) - 0.5f
        canvas.drawLine(x0, cy + t * h0, x1, cy + t * h1, strokePaint)
    }
}

internal fun TvTestCardPainter.absFloat(v: Float): Float = if (v < 0f) -v else v

internal fun TvTestCardPainter.drawTriangleMarker(
    canvas: AndroidCanvas,
    cx: Float,
    cy: Float,
    size: Float,
    dirDeg: Float,
    fill: Int,
    stroke: Int
) {
    canvas.save()
    canvas.translate(cx, cy)
    canvas.rotate(dirDeg)
    scratchPath.reset()
    scratchPath.moveTo(size, 0f)
    scratchPath.lineTo(-size * 0.7f, -size * 0.75f)
    scratchPath.lineTo(-size * 0.7f, size * 0.75f)
    scratchPath.close()
    fillPaint.color = fill
    canvas.drawPath(scratchPath, fillPaint)
    strokePaint.color = stroke
    strokePaint.strokeWidth = max(1f, size * 0.16f)
    canvas.drawPath(scratchPath, strokePaint)
    canvas.restore()
}

internal fun TvTestCardPainter.drawSmpte(canvas: AndroidCanvas, w: Float, h: Float) {
    val topH = h * 0.67f
    val midH = h * 0.75f

    drawColorBarStrip(canvas, 0f, 0f, w, topH, TvTestCardPainter.SMPTE_75_COLORS)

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

    val unit = w / 28f
    var x = 0f

    fillPaint.color = AndroidColor.rgb(0, 33, 76)
    canvas.drawRect(x, midH, x + unit * 5f, h, fillPaint)
    x += unit * 5f

    fillPaint.color = AndroidColor.rgb(255, 255, 255)
    canvas.drawRect(x, midH, x + unit * 5f, h, fillPaint)
    x += unit * 5f

    fillPaint.color = AndroidColor.rgb(50, 0, 106)
    canvas.drawRect(x, midH, x + unit * 5f, h, fillPaint)
    x += unit * 5f

    fillPaint.color = AndroidColor.rgb(16, 16, 16)
    canvas.drawRect(x, midH, x + unit * 5f, h, fillPaint)
    x += unit * 5f

    val plugeW = unit * (4f / 3f)
    fillPaint.color = AndroidColor.rgb(6, 6, 6)
    canvas.drawRect(x, midH, x + plugeW, h, fillPaint)
    fillPaint.color = AndroidColor.rgb(16, 16, 16)
    canvas.drawRect(x + plugeW, midH, x + plugeW * 2f, h, fillPaint)
    fillPaint.color = AndroidColor.rgb(28, 28, 28)
    canvas.drawRect(x + plugeW * 2f, midH, x + unit * 4f, h, fillPaint)
    x += unit * 4f

    fillPaint.color = AndroidColor.rgb(16, 16, 16)
    canvas.drawRect(x, midH, w, h, fillPaint)
}
