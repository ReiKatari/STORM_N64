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

class TvTestCardPainter {
    internal val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    internal val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    internal val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    internal val clipPath = Path()
    internal val scratchPath = Path()
    internal val scratchRect = RectF()
    internal val textBounds = Rect()

    fun draw(
        canvas: AndroidCanvas,
        mode: TvCalibrationMode,
        width: Float,
        height: Float,
        alpha: Float = 1f,
        snowRenderer: WhiteSnowNoiseRenderer? = null
    ) {
        if (width <= 1f || height <= 1f || mode == TvCalibrationMode.OFF) return
        if (mode == TvCalibrationMode.WHITE_SNOW) {
            snowRenderer?.draw(canvas, width, height, alpha)
            return
        }

        val clampedAlpha = alpha.coerceIn(0f, 1f)
        if (clampedAlpha <= 0.001f) return

        val saveLayerCount = if (clampedAlpha < 0.999f) {
            canvas.saveLayerAlpha(0f, 0f, width, height, (clampedAlpha * 255f).roundToInt())
        } else {
            canvas.save()
        }

        try {
            when (mode) {
                TvCalibrationMode.UEIT -> drawUeit(canvas, width, height)
                TvCalibrationMode.TIT_0249 -> drawTit0249(canvas, width, height)
                TvCalibrationMode.SMPTE -> drawSmpte(canvas, width, height)
                TvCalibrationMode.PM5544 -> drawPm5544(canvas, width, height)
                TvCalibrationMode.EBU -> drawEbu(canvas, width, height)
                TvCalibrationMode.FUBK -> drawFubk(canvas, width, height)
                TvCalibrationMode.INDIAN_HEAD -> drawIndianHead(canvas, width, height)
                TvCalibrationMode.OFF, TvCalibrationMode.WHITE_SNOW -> Unit
            }
        } finally {
            canvas.restoreToCount(saveLayerCount)
        }
    }

}

internal fun TvTestCardPainter.drawColorBarStrip(
    canvas: AndroidCanvas,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    colors: IntArray
) {
    if (colors.isEmpty()) return
    val barW = width / colors.size
    for (i in colors.indices) {
        fillPaint.color = colors[i]
        canvas.drawRect(left + i * barW, top, left + (i + 1) * barW + 0.5f, top + height, fillPaint)
    }
}

internal fun TvTestCardPainter.drawGrayscaleSteps(
    canvas: AndroidCanvas,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    steps: Int,
    reverse: Boolean
) {
    val stepW = width / steps
    for (i in 0 until steps) {
        val idx = if (reverse) (steps - 1 - i) else i
        val v = (16f + (222f * idx / max(1, steps - 1))).roundToInt().coerceIn(0, 255)
        fillPaint.color = AndroidColor.rgb(v, v, v)
        canvas.drawRect(left + i * stepW, top, left + (i + 1) * stepW + 0.5f, top + height, fillPaint)
    }
}

internal fun TvTestCardPainter.drawVerticalGrayscaleSteps(
    canvas: AndroidCanvas,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    steps: Int
) {
    val stepH = height / steps
    for (i in 0 until steps) {
        val v = (20f + (215f * i / max(1, steps - 1))).roundToInt().coerceIn(0, 255)
        fillPaint.color = AndroidColor.rgb(v, v, v)
        canvas.drawRect(left, top + i * stepH, left + width, top + (i + 1) * stepH + 0.5f, fillPaint)
    }
}

internal fun TvTestCardPainter.drawVerticalGrill(
    canvas: AndroidCanvas,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    pairs: Int,
    c1: Int,
    c2: Int
) {
    val totalStripes = max(2, pairs * 2)
    val stripeW = width / totalStripes
    for (i in 0 until totalStripes) {
        fillPaint.color = if (i % 2 == 0) c1 else c2
        canvas.drawRect(left + i * stripeW, top, left + (i + 1) * stripeW + 0.4f, top + height, fillPaint)
    }
}

internal fun TvTestCardPainter.drawSinusoidalGrill(
    canvas: AndroidCanvas,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    cycles: Int
) {
    val steps = max(16, cycles * 6)
    val dx = width / steps
    for (i in 0 until steps) {
        val phase = (i.toFloat() / steps) * cycles * 2f * PI.toFloat()
        val v = (128f + 106f * sin(phase)).roundToInt().coerceIn(0, 255)
        fillPaint.color = AndroidColor.rgb(v, v, v)
        canvas.drawRect(left + i * dx, top, left + (i + 1) * dx + 0.5f, top + height, fillPaint)
    }
}

internal fun TvTestCardPainter.drawDiagonalResolutionBox(
    canvas: AndroidCanvas,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    light: Int,
    dark: Int
) {
    canvas.save()
    scratchRect.set(left, top, left + width, top + height)
    canvas.clipRect(scratchRect)
    fillPaint.color = dark
    canvas.drawRect(scratchRect, fillPaint)
    strokePaint.color = light
    val step = max(6f, min(width, height) * 0.08f)
    strokePaint.strokeWidth = step * 0.45f
    var offset = -height
    while (offset < width + height) {
        canvas.drawLine(left + offset, top, left + offset + height, top + height, strokePaint)
        offset += step
    }
    canvas.restore()
}

internal fun TvTestCardPainter.drawBullseye(
    canvas: AndroidCanvas,
    cx: Float,
    cy: Float,
    maxR: Float,
    light: Int,
    dark: Int,
    rings: Int
) {
    for (i in rings downTo 1) {
        val r = maxR * (i.toFloat() / rings)
        fillPaint.color = if (i % 2 == 0) light else dark
        canvas.drawCircle(cx, cy, r, fillPaint)
    }
}

internal fun TvTestCardPainter.drawNumberedCornerCircle(
    canvas: AndroidCanvas,
    cx: Float,
    cy: Float,
    r: Float,
    label: String,
    light: Int,
    dark: Int
) {
    drawBullseye(canvas, cx, cy, r, light, dark, 4)
    fillPaint.color = dark
    canvas.drawRect(cx - r * 0.55f, cy - r * 0.28f, cx + r * 0.55f, cy + r * 0.28f, fillPaint)
    textPaint.color = light
    textPaint.textSize = r * 0.42f
    drawCenteredText(canvas, label, cx, cy)
}

internal fun TvTestCardPainter.drawResolutionWedge(
    canvas: AndroidCanvas,
    cx: Float,
    cy: Float,
    centerAngleDeg: Float,
    innerR: Float,
    outerR: Float,
    spreadDeg: Int,
    lines: Int,
    light: Int,
    dark: Int
) {
    val halfSpread = spreadDeg.toFloat()
    val aStart = (centerAngleDeg - halfSpread) * (PI.toFloat() / 180f)
    val aEnd = (centerAngleDeg + halfSpread) * (PI.toFloat() / 180f)

    scratchPath.reset()
    scratchPath.moveTo(cx + cos(aStart) * innerR, cy + sin(aStart) * innerR)
    scratchPath.lineTo(cx + cos(aStart) * outerR, cy + sin(aStart) * outerR)
    scratchPath.lineTo(cx + cos(aEnd) * outerR, cy + sin(aEnd) * outerR)
    scratchPath.lineTo(cx + cos(aEnd) * innerR, cy + sin(aEnd) * innerR)
    scratchPath.close()
    fillPaint.color = dark
    canvas.drawPath(scratchPath, fillPaint)

    strokePaint.color = light
    strokePaint.strokeWidth = max(1.2f, (outerR - innerR) * 0.012f)
    for (i in 0 until lines) {
        val t = i.toFloat() / max(1, lines - 1)
        val angle = (centerAngleDeg - halfSpread + t * 2f * halfSpread) * (PI.toFloat() / 180f)
        canvas.drawLine(
            cx + cos(angle) * innerR,
            cy + sin(angle) * innerR,
            cx + cos(angle) * outerR,
            cy + sin(angle) * outerR,
            strokePaint
        )
    }
}

internal fun TvTestCardPainter.drawCenteredText(canvas: AndroidCanvas, text: String, cx: Float, cy: Float) {
    textPaint.getTextBounds(text, 0, text.length, textBounds)
    val y = cy - textBounds.exactCenterY()
    canvas.drawText(text, cx, y, textPaint)
}

internal val SMPTE_75_COLORS = intArrayOf(
    AndroidColor.rgb(191, 191, 191),
    AndroidColor.rgb(191, 191, 0),
    AndroidColor.rgb(0, 191, 191),
    AndroidColor.rgb(0, 191, 0),
    AndroidColor.rgb(191, 0, 191),
    AndroidColor.rgb(191, 0, 0),
    AndroidColor.rgb(0, 0, 191)
)

internal val PM5544_COLORS = intArrayOf(
    AndroidColor.rgb(191, 191, 0),
    AndroidColor.rgb(0, 191, 191),
    AndroidColor.rgb(0, 191, 0),
    AndroidColor.rgb(191, 0, 191),
    AndroidColor.rgb(191, 0, 0),
    AndroidColor.rgb(0, 0, 191)
)

internal val EBU_75_COLORS = intArrayOf(
    AndroidColor.rgb(191, 191, 191),
    AndroidColor.rgb(191, 191, 0),
    AndroidColor.rgb(0, 191, 191),
    AndroidColor.rgb(0, 191, 0),
    AndroidColor.rgb(191, 0, 191),
    AndroidColor.rgb(191, 0, 0),
    AndroidColor.rgb(0, 0, 191),
    AndroidColor.rgb(16, 16, 16)
)

internal val EBU_100_COLORS = intArrayOf(
    AndroidColor.rgb(255, 255, 255),
    AndroidColor.rgb(255, 255, 0),
    AndroidColor.rgb(0, 255, 255),
    AndroidColor.rgb(0, 255, 0),
    AndroidColor.rgb(255, 0, 255),
    AndroidColor.rgb(255, 0, 0),
    AndroidColor.rgb(0, 0, 255),
    AndroidColor.rgb(0, 0, 0)
)
