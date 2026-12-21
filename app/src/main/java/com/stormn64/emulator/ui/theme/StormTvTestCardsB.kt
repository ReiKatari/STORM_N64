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

internal fun TvTestCardPainter.drawPm5544(canvas: AndroidCanvas, fx: Float, fy: Float, fw: Float, fh: Float) {
    val bgGray = AndroidColor.rgb(128, 128, 128)
    val white = AndroidColor.rgb(255, 255, 255)
    val black = AndroidColor.rgb(0, 0, 0)

    fillPaint.color = bgGray
    canvas.drawRect(fx, fy, fx + fw, fy + fh, fillPaint)

    // Authentic square grid matching reference 28px/500px cell pitch
    val cell = fw * (28f / 500f)
    val cx = fx + fw * 0.5f
    val cy = fy + fh * 0.5f

    strokePaint.color = white
    strokePaint.strokeWidth = max(1.2f, fw * 0.0038f)
    var gx = cx
    while (gx >= fx) {
        canvas.drawLine(gx, fy, gx, fy + fh, strokePaint)
        gx -= cell
    }
    gx = cx + cell
    while (gx <= fx + fw) {
        canvas.drawLine(gx, fy, gx, fy + fh, strokePaint)
        gx += cell
    }
    var gy = cy
    while (gy >= fy) {
        canvas.drawLine(fx, gy, fx + fw, gy, strokePaint)
        gy -= cell
    }
    gy = cy + cell
    while (gy <= fy + fh) {
        canvas.drawLine(fx, gy, fx + fw, gy, strokePaint)
        gy += cell
    }

    // B/W castellated outer border
    val bThick = cell * 0.34f
    var cIdx = 0
    var bx = cx - 9f * cell
    while (bx < fx + fw + cell) {
        fillPaint.color = if (cIdx % 2 == 0) white else black
        canvas.drawRect(bx, fy, bx + cell, fy + bThick, fillPaint)
        canvas.drawRect(bx, fy + fh - bThick, bx + cell, fy + fh, fillPaint)
        bx += cell
        cIdx++
    }
    var rIdx = 0
    var by = cy - 7f * cell
    while (by < fy + fh + cell) {
        fillPaint.color = if (rIdx % 2 == 0) white else black
        canvas.drawRect(fx, by, fx + bThick, by + cell, fillPaint)
        canvas.drawRect(fx + fw - bThick, by, fx + fw, by + cell, fillPaint)
        by += cell
        rIdx++
    }

    // Left & right PAL chroma phase side bars (exact 4-corner L-shapes from reference)
    val sideW = cell * 1.0f
    val barTopY = cy - 5.5f * cell
    val barMidY = cy
    val barBotY = cy + 5.5f * cell
    val lOutX = cx - 7.5f * cell
    val lInX = cx - 6.5f * cell
    val rInX = cx + 5.5f * cell
    val rOutX = cx + 6.5f * cell

    fillPaint.color = AndroidColor.rgb(54, 157, 122)
    canvas.drawRect(lOutX, barTopY, lOutX + sideW, barMidY, fillPaint)
    fillPaint.color = AndroidColor.rgb(81, 122, 233)
    canvas.drawRect(lInX, barTopY, lInX + sideW, barTopY + 2f * cell, fillPaint)
    fillPaint.color = AndroidColor.rgb(189, 88, 122)
    canvas.drawRect(lOutX, barMidY, lOutX + sideW, barBotY, fillPaint)
    fillPaint.color = AndroidColor.rgb(164, 122, 13)
    canvas.drawRect(lInX, barBotY - 2f * cell, lInX + sideW, barBotY, fillPaint)

    fillPaint.color = AndroidColor.rgb(81, 122, 231)
    canvas.drawRect(rInX, barTopY, rInX + sideW, barTopY + 2f * cell, fillPaint)
    fillPaint.color = AndroidColor.rgb(122, 146, 1)
    canvas.drawRect(rOutX, barTopY, rOutX + sideW, barMidY, fillPaint)
    fillPaint.color = AndroidColor.rgb(122, 99, 243)
    canvas.drawRect(rOutX, barMidY, rOutX + sideW, barBotY, fillPaint)
    fillPaint.color = AndroidColor.rgb(164, 123, 11)
    canvas.drawRect(rInX, barBotY - 2f * cell, rInX + sideW, barBotY, fillPaint)

    // Authentic central circle (radius = 6 grid cells)
    val radius = 6f * cell
    canvas.save()
    clipPath.reset()
    clipPath.addCircle(cx, cy, radius, Path.Direction.CW)
    canvas.clipPath(clipPath)

    // Solid white base inside circle
    fillPaint.color = white
    canvas.drawRect(cx - radius, cy - radius, cx + radius, cy + radius, fillPaint)

    // Top solid black ID box (zero fake text)
    fillPaint.color = black
    canvas.drawRect(cx - 2f * cell, cy - 5.5f * cell, cx + 2f * cell, cy - 4.4f * cell, fillPaint)

    // Side black shoulders flanking white center zone + thin vertical needle pulse
    fillPaint.color = black
    canvas.drawRect(cx - 6f * cell, cy - 4.5f * cell, cx - 3f * cell, cy - 3.5f * cell, fillPaint)
    canvas.drawRect(cx + 3f * cell, cy - 4.5f * cell, cx + 6f * cell, cy - 3.5f * cell, fillPaint)
    canvas.drawRect(cx - 2.5f * cell, cy - 4.3f * cell, cx - 2.4f * cell, cy - 3.4f * cell, fillPaint)

    // B/W/gray castellations row
    val castTop = cy - 3.5f * cell
    val castBot = cy - 2.5f * cell
    val castStart = cx - 6f * cell
    val castStep = cell
    for (i in 0 until 12) {
        fillPaint.color = when (i % 4) {
            0 -> AndroidColor.rgb(188, 188, 188)
            1 -> black
            2 -> white
            else -> black
        }
        canvas.drawRect(castStart + i * castStep, castTop, castStart + (i + 1) * castStep + 0.5f, castBot, fillPaint)
    }

    // 6 color bars (Yellow, Cyan, Green, Magenta, Red, Blue)
    drawColorBarStrip(canvas, cx - radius, cy - 2.5f * cell, radius * 2f, 2f * cell, TvTestCardPainter.PM5544_COLORS)

    // Black equator crosshair band with crisp white grid ticks
    fillPaint.color = black
    canvas.drawRect(cx - radius, cy - 0.5f * cell, cx + radius, cy + 0.5f * cell, fillPaint)
    strokePaint.color = white
    strokePaint.strokeWidth = max(1.1f, fw * 0.0028f)
    canvas.drawLine(cx - radius, cy, cx + radius, cy, strokePaint)
    for (k in -5..5) {
        val tx = cx + k * cell
        canvas.drawLine(tx, cy - 0.5f * cell, tx, cy + 0.5f * cell, strokePaint)
    }

    // Vertical black center bar cutting into color bars & multiburst
    fillPaint.color = black
    canvas.drawRect(cx - 0.5f * cell, cy - 1.5f * cell, cx + 0.5f * cell, cy + 1.5f * cell, fillPaint)
    strokePaint.color = white
    canvas.drawLine(cx, cy - 1.5f * cell, cx, cy + 1.5f * cell, strokePaint)
    canvas.drawLine(cx - 0.5f * cell, cy, cx + 0.5f * cell, cy, strokePaint)

    // 5-band sinusoidal multiburst row
    val mbTop = cy + 0.5f * cell
    val mbBot = cy + 2.5f * cell
    fillPaint.color = black
    canvas.drawRect(cx - radius, mbTop, cx + radius, mbBot, fillPaint)
    val bandLeft = cx - 5f * cell
    val bandW = 2f * cell
    val freqs = intArrayOf(6, 12, 18, 25, 34)
    for (i in 0 until 5) {
        val bStart = bandLeft + i * bandW
        val bWidth = if (i == 2) bandW else bandW
        drawSinusoidalGrill(canvas, bStart, mbTop, bWidth, mbBot - mbTop, freqs[i])
    }
    // Re-overlay central black vertical bar above middle multiburst
    fillPaint.color = black
    canvas.drawRect(cx - 0.5f * cell, cy + 0.5f * cell, cx + 0.5f * cell, cy + 1.5f * cell, fillPaint)
    strokePaint.color = white
    canvas.drawLine(cx, cy - 1.5f * cell, cx, cy + 1.5f * cell, strokePaint)

    // 6-step grayscale row
    val gsTop = cy + 2.5f * cell
    val gsBot = cy + 3.5f * cell
    drawGrayscaleStepsRaw(canvas, cx - 5f * cell, gsTop, 10f * cell, gsBot - gsTop, 5)

    // Bottom white band with solid black ID box + white needle pulse
    fillPaint.color = white
    canvas.drawRect(cx - radius, cy + 3.5f * cell, cx + radius, cy + 4.5f * cell, fillPaint)
    fillPaint.color = black
    canvas.drawRect(cx - 3f * cell, cy + 3.5f * cell, cx + 3f * cell, cy + 4.5f * cell, fillPaint)
    fillPaint.color = white
    canvas.drawRect(cx - 2.55f * cell, cy + 3.5f * cell, cx - 2.40f * cell, cy + 4.5f * cell, fillPaint)

    // Yellow bottom segment with centered red rectangle
    val botTop = cy + 4.5f * cell
    fillPaint.color = AndroidColor.rgb(192, 192, 0)
    canvas.drawRect(cx - radius, botTop, cx + radius, cy + radius, fillPaint)
    fillPaint.color = AndroidColor.rgb(191, 0, 0)
    canvas.drawRect(cx - 0.5f * cell, botTop, cx + 0.5f * cell, cy + radius, fillPaint)

    canvas.restore()
}

internal fun TvTestCardPainter.drawEbu(canvas: AndroidCanvas, w: Float, h: Float) {
    // Pure full-height 8 vertical bars: White, Yellow, Cyan, Green, Magenta, Red, Blue, Black
    drawColorBarStrip(canvas, 0f, 0f, w, h, TvTestCardPainter.EBU_75_COLORS_PURE)
}

internal fun TvTestCardPainter.drawFubk(canvas: AndroidCanvas, fx: Float, fy: Float, fw: Float, fh: Float) {
    val bg = AndroidColor.rgb(62, 62, 62)
    val white = AndroidColor.rgb(255, 255, 255)
    val black = AndroidColor.rgb(0, 0, 0)
    val grayMid = AndroidColor.rgb(128, 128, 128)
    val ochre = AndroidColor.rgb(177, 128, 0)

    fillPaint.color = bg
    canvas.drawRect(fx, fy, fx + fw, fy + fh, fillPaint)

    // Square grid matching reference 26px/500px cell pitch
    val cell = fw * (26f / 500f)
    val cx = fx + fw * 0.5f
    val cy = fy + fh * 0.5f

    strokePaint.color = white
    strokePaint.strokeWidth = max(1.1f, fw * 0.0032f)
    var gx = cx
    while (gx >= fx) {
        canvas.drawLine(gx, fy, gx, fy + fh, strokePaint)
        gx -= cell
    }
    gx = cx + cell
    while (gx <= fx + fw) {
        canvas.drawLine(gx, fy, gx, fy + fh, strokePaint)
        gx += cell
    }
    var gy = cy
    while (gy >= fy) {
        canvas.drawLine(fx, gy, fx + fw, gy, strokePaint)
        gy -= cell
    }
    gy = cy + cell
    while (gy <= fy + fh) {
        canvas.drawLine(fx, gy, fx + fw, gy, strokePaint)
        gy += cell
    }

    // Inner rect: 12 cells wide x 10 cells tall centered
    val rLeft = cx - 6f * cell
    val rRight = cx + 6f * cell
    val rTop = cy - 5f * cell
    val rBot = cy + 5f * cell
    val rW = rRight - rLeft

    // Row 1 (3 cells): 8 color bars (75% light gray first bar matching reference)
    drawColorBarStrip(canvas, rLeft, rTop, rW, 3f * cell, TvTestCardPainter.UEIT_FULL_COLORS)

    // Row 2 (2 cells): 5-step grayscale split by white center line
    val gsTop = rTop + 3f * cell
    val gsH = 2f * cell
    val gsColors = intArrayOf(
        black,
        AndroidColor.rgb(62, 62, 62),
        grayMid,
        AndroidColor.rgb(191, 191, 191),
        white
    )
    val gsWidths = floatArrayOf(2.4f, 2.4f, 2.4f, 2.4f, 2.4f)
    var curX = rLeft
    for (i in gsColors.indices) {
        val bw = gsWidths[i] * cell
        fillPaint.color = gsColors[i]
        canvas.drawRect(curX, gsTop, curX + bw + 0.5f, gsTop + gsH, fillPaint)
        curX += bw
    }

    // Rows 3..5 (3 cells): white background field
    val wTop = rTop + 5f * cell
    fillPaint.color = white
    canvas.drawRect(rLeft, wTop, rRight, wTop + 3f * cell, fillPaint)

    // Twin black bars (row 3)
    fillPaint.color = black
    canvas.drawRect(cx - 3.6f * cell, wTop, cx - 0.04f * cell, wTop + cell, fillPaint)
    canvas.drawRect(cx + 0.04f * cell, wTop, cx + 3.6f * cell, wTop + cell, fillPaint)

    // Multiburst + ochre bar row (row 4)
    val mbTop = wTop + cell
    val mbBot = mbTop + cell
    fillPaint.color = grayMid
    canvas.drawRect(cx - 4.6f * cell, mbTop, rRight, mbBot, fillPaint)
    drawSinusoidalGrill(canvas, cx - 4.3f * cell, mbTop, 1.8f * cell, cell, 6)
    drawSinusoidalGrill(canvas, cx - 2.2f * cell, mbTop, 1.7f * cell, cell, 10)
    drawSinusoidalGrill(canvas, cx + 0.5f * cell, mbTop, 1.7f * cell, cell, 14)
    fillPaint.color = ochre
    canvas.drawRect(cx + 2.5f * cell, mbTop, cx + 5.5f * cell, mbBot, fillPaint)

    // Downward black triangle marker (row 5)
    scratchPath.reset()
    scratchPath.moveTo(cx - 0.2f * cell, mbBot)
    scratchPath.lineTo(cx + 0.2f * cell, mbBot)
    scratchPath.lineTo(cx - 0.2f * cell, mbBot + cell)
    scratchPath.close()
    fillPaint.color = black
    canvas.drawPath(scratchPath, fillPaint)

    // Crisp white vertical center line across grayscale & twin black bars
    strokePaint.color = white
    strokePaint.strokeWidth = max(1.2f, fw * 0.0032f)
    canvas.drawLine(cx, gsTop, cx, mbBot, strokePaint)

    // Bottom 2 cells: red-to-black & blue-to-black chroma ramps + R/G and B/Y scanlines
    val cTop = rTop + 8f * cell
    val cMid = cTop + cell
    val rampEnd = cx + 2f * cell
    val rampW = rampEnd - rLeft

    fillPaint.shader = LinearGradient(
        rLeft, cTop, rampEnd, cTop,
        AndroidColor.rgb(254, 13, 94), black,
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(rLeft, cTop, rampEnd, cMid, fillPaint)
    fillPaint.shader = LinearGradient(
        rLeft, cMid, rampEnd, cMid,
        AndroidColor.rgb(95, 64, 255), black,
        Shader.TileMode.CLAMP
    )
    canvas.drawRect(rLeft, cMid, rampEnd, rBot, fillPaint)
    fillPaint.shader = null

    val midScanX = cx + 4f * cell
    val lineH = max(1f, cell / 18f)
    var sy = cTop
    var toggle = false
    while (sy < rBot) {
        val endY = min(sy + lineH, rBot)
        fillPaint.color = if (toggle) AndroidColor.rgb(220, 20, 70) else AndroidColor.rgb(0, 180, 110)
        canvas.drawRect(rampEnd, sy, midScanX, endY, fillPaint)
        fillPaint.color = if (toggle) AndroidColor.rgb(70, 50, 255) else AndroidColor.rgb(160, 180, 0)
        canvas.drawRect(midScanX, sy, rRight, endY, fillPaint)
        toggle = !toggle
        sy += lineH
    }

    // Large thin white circle wrapping inner rect
    strokePaint.color = white
    strokePaint.strokeWidth = max(1.5f, fw * 0.0040f)
    canvas.drawCircle(cx, cy, 6.72f * cell, strokePaint)
}

internal fun TvTestCardPainter.drawIndianHead(canvas: AndroidCanvas, fx: Float, fy: Float, fw: Float, fh: Float) {
    val bmp = resolveIndianHeadBitmap()
    if (bmp != null && !bmp.isRecycled) {
        srcRect.set(0, 0, bmp.width, bmp.height)
        scratchRect.set(fx, fy, fx + fw, fy + fh)
        bitmapPaint.alpha = 255
        canvas.drawBitmap(bmp, srcRect, scratchRect, bitmapPaint)
        return
    }

    // Safe procedural monochrome fallback only if drawable asset is missing (no fake brand text)
    val bg = AndroidColor.rgb(42, 42, 42)
    val bright = AndroidColor.rgb(220, 218, 206)
    val mid = AndroidColor.rgb(138, 136, 128)
    val dark = AndroidColor.rgb(22, 22, 22)

    fillPaint.color = bg
    canvas.drawRect(fx, fy, fx + fw, fy + fh, fillPaint)

    val cx = fx + fw * 0.5f
    val cy = fy + fh * 0.5f
    val outerR = fh * 0.45f
    val innerR = fh * 0.25f

    fillPaint.color = mid
    canvas.drawCircle(cx, cy, outerR, fillPaint)
    strokePaint.color = bright
    strokePaint.strokeWidth = max(2f, fh * 0.006f)
    canvas.drawCircle(cx, cy, outerR, strokePaint)
    fillPaint.color = dark
    canvas.drawCircle(cx, cy, innerR, fillPaint)
    strokePaint.color = bright
    canvas.drawCircle(cx, cy, innerR, strokePaint)
    drawBullseyeRings(canvas, cx - fw * 0.36f, cy - fh * 0.32f, fh * 0.11f, bright, dark, 4)
    drawBullseyeRings(canvas, cx + fw * 0.36f, cy - fh * 0.32f, fh * 0.11f, bright, dark, 4)
    drawBullseyeRings(canvas, cx - fw * 0.36f, cy + fh * 0.32f, fh * 0.11f, bright, dark, 4)
    drawBullseyeRings(canvas, cx + fw * 0.36f, cy + fh * 0.32f, fh * 0.11f, bright, dark, 4)
    textPaint.color = bright
    textPaint.textSize = fh * 0.075f
    drawCenteredText(canvas, "PLEASE STAND BY", cx, cy)
}
