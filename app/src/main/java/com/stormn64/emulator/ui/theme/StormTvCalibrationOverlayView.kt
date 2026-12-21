package com.stormn64.emulator.ui.theme

import android.content.Context
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View

/**
 * Pure Android View drawing the exact same WHITE_SNOW + 7 TV test cards on android.graphics.Canvas
 * for Template C XML SettingsActivity / RomListActivity without requiring Compose root rewrites.
 */
class StormTvCalibrationOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var mode: TvCalibrationMode = TvCalibrationMode.OFF
        set(value) {
            if (field != value) {
                field = value
                updateAnimationState()
                invalidate()
            }
        }

    var overlayEnabled: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                updateAnimationState()
                invalidate()
            }
        }

    var overlayOpacity: Float = 0.52f
        set(value) {
            val clamped = value.coerceIn(0.05f, 1.0f)
            if (field != clamped) {
                field = clamped
                invalidate()
            }
        }

    var isDarkTheme: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var showReadabilityScrim: Boolean = true
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val snowRenderer = WhiteSnowNoiseRenderer()
    private val cardPainter = TvTestCardPainter(context.applicationContext)
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var attached = false
    private var animRunning = false
    private var lastFrameNanos = 0L

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!animRunning) return
            if (lastFrameNanos == 0L || frameTimeNanos - lastFrameNanos >= 42_000_000L) {
                lastFrameNanos = frameTimeNanos
                snowRenderer.advanceFrame()
                invalidate()
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        attached = true
        updateAnimationState()
    }

    override fun onDetachedFromWindow() {
        attached = false
        stopAnimation()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        updateAnimationState()
    }

    private fun updateAnimationState() {
        val shouldAnimate = attached &&
            visibility == VISIBLE &&
            overlayEnabled &&
            mode == TvCalibrationMode.WHITE_SNOW
        if (shouldAnimate && !animRunning) {
            animRunning = true
            lastFrameNanos = 0L
            Choreographer.getInstance().postFrameCallback(frameCallback)
        } else if (!shouldAnimate && animRunning) {
            stopAnimation()
        }
    }

    private fun stopAnimation() {
        if (animRunning) {
            animRunning = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
        }
    }

    override fun onDraw(canvas: AndroidCanvas) {
        super.onDraw(canvas)
        if (!overlayEnabled || mode == TvCalibrationMode.OFF) return

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 1f || h <= 1f) return

        cardPainter.draw(
            canvas = canvas,
            mode = mode,
            width = w,
            height = h,
            alpha = overlayOpacity,
            snowRenderer = snowRenderer
        )

        if (showReadabilityScrim) {
            scrimPaint.color = if (isDarkTheme) {
                AndroidColor.argb(56, 10, 12, 18)
            } else {
                AndroidColor.argb(77, 246, 247, 250)
            }
            canvas.drawRect(0f, 0f, w, h, scrimPaint)
        }
    }
}
