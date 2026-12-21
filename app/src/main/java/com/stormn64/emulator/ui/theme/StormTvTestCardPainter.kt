package com.stormn64.emulator.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

class TvTestCardPainter(internal val appContext: Context? = null) {
    internal val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    internal val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    internal val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    internal val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    internal val clipPath = Path()
    internal val scratchPath = Path()
    internal val scratchRect = RectF()
    internal val srcRect = Rect()
    internal val textBounds = Rect()
    internal var indianHeadBitmap: Bitmap? = null
    internal var indianHeadLookupDone: Boolean = false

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
                TvCalibrationMode.UEIT -> drawIn4x3(canvas, width, height, AndroidColor.rgb(64, 64, 64)) { fx, fy, fw, fh ->
                    drawUeit(canvas, fx, fy, fw, fh)
                }
                TvCalibrationMode.TIT_0249 -> drawIn4x3(canvas, width, height, AndroidColor.rgb(42, 42, 42)) { fx, fy, fw, fh ->
                    drawTit0249(canvas, fx, fy, fw, fh)
                }
                TvCalibrationMode.SMPTE -> drawSmpte(canvas, width, height)
                TvCalibrationMode.PM5544 -> drawIn4x3(canvas, width, height, AndroidColor.rgb(64, 64, 64)) { fx, fy, fw, fh ->
                    drawPm5544(canvas, fx, fy, fw, fh)
                }
                TvCalibrationMode.EBU -> drawEbu(canvas, width, height)
                TvCalibrationMode.FUBK -> drawIn4x3(canvas, width, height, AndroidColor.rgb(62, 62, 62)) { fx, fy, fw, fh ->
                    drawFubk(canvas, fx, fy, fw, fh)
                }
                TvCalibrationMode.INDIAN_HEAD -> drawIn4x3(canvas, width, height, AndroidColor.rgb(18, 18, 18)) { fx, fy, fw, fh ->
                    drawIndianHead(canvas, fx, fy, fw, fh)
                }
                TvCalibrationMode.OFF, TvCalibrationMode.WHITE_SNOW -> Unit
            }
        } finally {
            canvas.restoreToCount(saveLayerCount)
        }
    }

    internal inline fun drawIn4x3(
        canvas: AndroidCanvas,
        w: Float,
        h: Float,
        letterboxColor: Int,
        drawCard: (fx: Float, fy: Float, fw: Float, fh: Float) -> Unit
    ) {
        fillPaint.color = letterboxColor
        canvas.drawRect(0f, 0f, w, h, fillPaint)
        val targetAspect = 4f / 3f
        val fw: Float
        val fh: Float
        if (w / h > targetAspect) {
            fh = h
            fw = fh * targetAspect
        } else {
            fw = w
            fh = fw / targetAspect
        }
        val fx = (w - fw) * 0.5f
        val fy = (h - fh) * 0.5f
        canvas.save()
        canvas.clipRect(fx, fy, fx + fw, fy + fh)
        drawCard(fx, fy, fw, fh)
        canvas.restore()
    }

    internal fun resolveIndianHeadBitmap(): Bitmap? {
        if (indianHeadLookupDone) return indianHeadBitmap
        indianHeadLookupDone = true
        val ctx = appContext ?: return null
        val resId = runCatching {
            ctx.resources.getIdentifier("tv_card_indian_head", "drawable", ctx.packageName)
        }.getOrDefault(0)
        if (resId != 0) {
            indianHeadBitmap = runCatching {
                BitmapFactory.decodeResource(ctx.resources, resId)
            }.getOrNull()
        }
        return indianHeadBitmap
    }

    internal fun drawColorBarStrip(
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

    internal fun drawGrayscaleStepsRaw(
        canvas: AndroidCanvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        steps: Int
    ) {
        val stepW = width / steps
        for (i in 0 until steps) {
            val v = (255f * i / max(1, steps - 1)).roundToInt().coerceIn(0, 255)
            fillPaint.color = AndroidColor.rgb(v, v, v)
            canvas.drawRect(left + i * stepW, top, left + (i + 1) * stepW + 0.5f, top + height, fillPaint)
        }
    }

    internal fun drawVerticalGrill(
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

    internal fun drawSinusoidalGrill(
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
            val v = (128f + 124f * sin(phase)).roundToInt().coerceIn(0, 255)
            fillPaint.color = AndroidColor.rgb(v, v, v)
            canvas.drawRect(left + i * dx, top, left + (i + 1) * dx + 0.5f, top + height, fillPaint)
        }
    }

    internal fun drawBullseyeRings(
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

    internal fun drawCenteredText(canvas: AndroidCanvas, text: String, cx: Float, cy: Float) {
        textPaint.getTextBounds(text, 0, text.length, textBounds)
        val y = cy - textBounds.exactCenterY()
        canvas.drawText(text, cx, y, textPaint)
    }

    companion object {
        internal val SMPTE_75_COLORS = intArrayOf(
            AndroidColor.rgb(191, 191, 191),
            AndroidColor.rgb(191, 191, 0),
            AndroidColor.rgb(0, 191, 191),
            AndroidColor.rgb(0, 191, 0),
            AndroidColor.rgb(191, 0, 191),
            AndroidColor.rgb(191, 0, 0),
            AndroidColor.rgb(0, 0, 191)
        )

        internal val UEIT_PASTEL_COLORS = intArrayOf(
            AndroidColor.rgb(191, 191, 191),
            AndroidColor.rgb(191, 191, 96),
            AndroidColor.rgb(96, 191, 191),
            AndroidColor.rgb(96, 191, 96),
            AndroidColor.rgb(191, 96, 191),
            AndroidColor.rgb(191, 96, 96),
            AndroidColor.rgb(96, 96, 191),
            AndroidColor.rgb(96, 96, 96)
        )

        internal val PM5544_COLORS = intArrayOf(
            AndroidColor.rgb(191, 191, 0),
            AndroidColor.rgb(0, 191, 191),
            AndroidColor.rgb(0, 191, 0),
            AndroidColor.rgb(191, 0, 191),
            AndroidColor.rgb(191, 0, 0),
            AndroidColor.rgb(0, 0, 191)
        )

        internal val UEIT_FULL_COLORS = intArrayOf(
            AndroidColor.rgb(191, 191, 191),
            AndroidColor.rgb(192, 192, 0),
            AndroidColor.rgb(0, 192, 192),
            AndroidColor.rgb(0, 192, 0),
            AndroidColor.rgb(192, 0, 192),
            AndroidColor.rgb(192, 0, 0),
            AndroidColor.rgb(0, 0, 192),
            AndroidColor.rgb(0, 0, 0)
        )

        internal val EBU_75_COLORS_PURE = intArrayOf(
            AndroidColor.rgb(255, 255, 255),
            AndroidColor.rgb(192, 192, 0),
            AndroidColor.rgb(0, 192, 192),
            AndroidColor.rgb(0, 192, 0),
            AndroidColor.rgb(192, 0, 192),
            AndroidColor.rgb(192, 0, 0),
            AndroidColor.rgb(0, 0, 192),
            AndroidColor.rgb(0, 0, 0)
        )
    }
}
