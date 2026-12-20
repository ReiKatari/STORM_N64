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

/**
 * Block 22 TV calibration modes: analog CRT white snow + 7 classic broadcast test cards.
 */
enum class TvCalibrationMode(val id: String) {
    OFF("off"),
    WHITE_SNOW("white_snow"),
    UEIT("ueit"),
    TIT_0249("tit_0249"),
    SMPTE("smpte"),
    PM5544("pm5544"),
    EBU("ebu"),
    FUBK("fubk"),
    INDIAN_HEAD("indian_head");

    companion object {
        fun fromId(id: String?): TvCalibrationMode {
            return values().firstOrNull { it.id == id } ?: OFF
        }

        val selectableModes: List<TvCalibrationMode>
            get() = values().filter { it != OFF }

        fun nextPattern(current: TvCalibrationMode): TvCalibrationMode {
            val list = selectableModes
            val idx = list.indexOf(current)
            return if (idx < 0) list.first() else list[(idx + 1) % list.size]
        }

        fun prevPattern(current: TvCalibrationMode): TvCalibrationMode {
            val list = selectableModes
            val idx = list.indexOf(current)
            return if (idx < 0) list.last() else list[(idx - 1 + list.size) % list.size]
        }
    }
}

/**
 * Zero-allocation-per-frame analog CRT white snow (Analog White Snow) generator using xorshift32.
 */
class WhiteSnowNoiseRenderer(
    private val noiseWidth: Int = 320,
    private val noiseHeight: Int = 180,
    warmTone: Float = 0.24f
) {
    private val pixelCount: Int = noiseWidth * noiseHeight
    private val pixels = IntArray(pixelCount)
    private val bitmap: Bitmap = Bitmap.createBitmap(noiseWidth, noiseHeight, Bitmap.Config.ARGB_8888)
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val scanlinePaint = Paint().apply {
        style = Paint.Style.FILL
        color = AndroidColor.argb(38, 0, 0, 0)
    }
    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val dstRect = RectF()
    private val srcRect = Rect(0, 0, noiseWidth, noiseHeight)

    private var rngState: Int = 0x5A17C391
    private var cachedWidth: Float = -1f
    private var cachedHeight: Float = -1f
    private var tone: Float = warmTone.coerceIn(-1f, 1f)

    init {
        advanceFrame()
    }

    fun setTone(warmTone: Float) {
        tone = warmTone.coerceIn(-1f, 1f)
    }

    /**
     * Advances the noise buffer by one frame with zero heap allocations.
     */
    fun advanceFrame() {
        var x = rngState
        if (x == 0) {
            x = 0x6D2B79F5
        }
        val rScale = 1.0f + tone * 0.08f
        val gScale = 1.0f + tone * 0.02f
        val bScale = 1.0f - tone * 0.07f

        var rowOffset = 0
        for (y in 0 until noiseHeight) {
            val scanFactor = if ((y and 1) == 0) 0.91f else 1.04f
            for (px in 0 until noiseWidth) {
                x = x xor (x shl 13)
                x = x xor (x ushr 17)
                x = x xor (x shl 5)

                // Triangular soft phosphor distribution from two independent 8-bit taps
                val a = x and 0xFF
                val b = (x ushr 8) and 0xFF
                val softLuma = ((a + b) ushr 1)
                // Gentle lift above deep black to keep CRT phosphor glow natural
                val luma = 18f + softLuma * 0.88f * scanFactor

                val r = (luma * rScale).toInt().coerceIn(0, 255)
                val g = (luma * gScale).toInt().coerceIn(0, 255)
                val bl = (luma * bScale).toInt().coerceIn(0, 255)
                pixels[rowOffset + px] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
            }
            rowOffset += noiseWidth
        }
        rngState = x
        bitmap.setPixels(pixels, 0, noiseWidth, 0, 0, noiseWidth, noiseHeight)
    }

    fun draw(canvas: AndroidCanvas, width: Float, height: Float, alpha: Float = 1f) {
        if (width <= 1f || height <= 1f) return
        val clampedAlpha = alpha.coerceIn(0f, 1f)
        if (clampedAlpha <= 0.001f) return

        dstRect.set(0f, 0f, width, height)
        bitmapPaint.alpha = (clampedAlpha * 255f).roundToInt()
        canvas.drawBitmap(bitmap, srcRect, dstRect, bitmapPaint)

        // Gentle horizontal CRT scanlines
        val lineAlpha = (38f * clampedAlpha).roundToInt()
        if (lineAlpha > 0) {
            scanlinePaint.alpha = lineAlpha
            val step = max(3f, height / 140f)
            var y = 0f
            while (y < height) {
                canvas.drawRect(0f, y, width, y + step * 0.38f, scanlinePaint)
                y += step
            }
        }

        // Subtle CRT curvature vignette cached by dimensions
        if (cachedWidth != width || cachedHeight != height) {
            cachedWidth = width
            cachedHeight = height
            val cx = width * 0.5f
            val cy = height * 0.5f
            val radius = max(width, height) * 0.72f
            vignettePaint.shader = RadialGradient(
                cx,
                cy,
                radius,
                intArrayOf(
                    AndroidColor.argb(0, 0, 0, 0),
                    AndroidColor.argb(24, 0, 0, 0),
                    AndroidColor.argb(135, 0, 0, 0)
                ),
                floatArrayOf(0.55f, 0.82f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        vignettePaint.alpha = (clampedAlpha * 255f).roundToInt()
        canvas.drawRect(dstRect, vignettePaint)
    }
}

/**
 * Shared android.graphics.Canvas renderer for all 7 classic TV test cards.
 * Used identically by Compose Canvas and StormTvCalibrationOverlayView.
 */
@Composable
fun StormTvCalibrationBackgroundLayer(
    mode: TvCalibrationMode,
    enabled: Boolean,
    opacity: Float = 0.24f,
    isDarkTheme: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (!enabled || mode == TvCalibrationMode.OFF) return

    val snowRenderer = remember { WhiteSnowNoiseRenderer() }
    val cardPainter = remember { TvTestCardPainter() }
    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(mode, enabled) {
        if (enabled && mode == TvCalibrationMode.WHITE_SNOW) {
            var lastStepNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastStepNanos == 0L || frameNanos - lastStepNanos >= 42_000_000L) {
                        lastStepNanos = frameNanos
                        snowRenderer.advanceFrame()
                        frameTick++
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read frameTick inside draw scope for invalidation on ~24fps snow frames
            val tickSnapshot = frameTick
            if (tickSnapshot >= 0) {
                drawIntoCanvas { canvas ->
                    cardPainter.draw(
                        canvas = canvas.nativeCanvas,
                        mode = mode,
                        width = size.width,
                        height = size.height,
                        alpha = opacity.coerceIn(0.05f, 0.85f),
                        snowRenderer = snowRenderer
                    )
                }
            }
        }

        // Readability scrim to guarantee 100% foreground UI legibility
        val scrimColor = if (isDarkTheme) {
            Color(0xFF0A0C12).copy(alpha = 0.42f)
        } else {
            Color(0xFFF6F7FA).copy(alpha = 0.56f)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimColor)
        )
    }
}

/**
 * Fullscreen interactive TV calibration screen (TV Calibration) supporting touch and gamepad.
 */
@Composable
fun StormTvCalibrationFullscreenDialog(
    initialMode: TvCalibrationMode,
    backgroundEnabled: Boolean,
    onSelectMode: (TvCalibrationMode) -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modeLabel: (TvCalibrationMode) -> String = { defaultTvModeLabel(it) },
    titleText: String = "TV Calibration",
    backgroundToggleLabel: String = "Use as App Background",
    hudHintText: String = "L1/R1 or Left/Right - change pattern | A/OK - hide HUD | B/Back - exit",
    closeLabel: String = "Close"
) {
    val startMode = if (initialMode == TvCalibrationMode.OFF) {
        TvCalibrationMode.WHITE_SNOW
    } else {
        initialMode
    }

    var currentMode by remember(startMode) { mutableStateOf(startMode) }
    var bgActive by remember(backgroundEnabled) { mutableStateOf(backgroundEnabled) }
    var hudVisible by remember { mutableStateOf(true) }
    var frameTick by remember { mutableIntStateOf(0) }

    val snowRenderer = remember { WhiteSnowNoiseRenderer() }
    val cardPainter = remember { TvTestCardPainter() }
    val rootFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { rootFocusRequester.requestFocus() }
    }

    LaunchedEffect(currentMode) {
        if (currentMode == TvCalibrationMode.WHITE_SNOW) {
            var lastStepNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastStepNanos == 0L || frameNanos - lastStepNanos >= 42_000_000L) {
                        lastStepNanos = frameNanos
                        snowRenderer.advanceFrame()
                        frameTick++
                    }
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .focusRequester(rootFocusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionLeft, Key.ButtonL1 -> {
                            val prev = TvCalibrationMode.prevPattern(currentMode)
                            currentMode = prev
                            onSelectMode(prev)
                            true
                        }
                        Key.DirectionRight, Key.ButtonR1 -> {
                            val next = TvCalibrationMode.nextPattern(currentMode)
                            currentMode = next
                            onSelectMode(next)
                            true
                        }
                        Key.DirectionCenter, Key.ButtonA, Key.Enter, Key.Spacebar -> {
                            hudVisible = !hudVisible
                            true
                        }
                        Key.Back, Key.ButtonB, Key.Escape -> {
                            onDismiss()
                            true
                        }
                        else -> false
                    }
                }
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null
                ) {
                    hudVisible = !hudVisible
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val tickSnapshot = frameTick
                if (tickSnapshot >= 0) {
                    drawIntoCanvas { canvas ->
                        cardPainter.draw(
                            canvas = canvas.nativeCanvas,
                            mode = currentMode,
                            width = size.width,
                            height = size.height,
                            alpha = 1f,
                            snowRenderer = snowRenderer
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = hudVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xCC111622))
                        .border(1.dp, Color(0x5538BDF8), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            BasicText(
                                text = "$titleText - ${modeLabel(currentMode)}",
                                style = TextStyle(
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            BasicText(
                                text = hudHintText,
                                style = TextStyle(
                                    color = Color(0xFFB8C4D9),
                                    fontSize = 11.sp
                                )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF2B354B))
                                .border(1.dp, Color(0x6638BDF8), RoundedCornerShape(10.dp))
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText(
                                text = closeLabel,
                                style = TextStyle(
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = hudVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .background(Color(0xD8111622))
                        .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TvCalibrationMode.selectableModes.forEach { item ->
                                val selected = item == currentMode
                                val bgColor = if (selected) {
                                    Color(0xFF00B4D8)
                                } else {
                                    Color(0xFF232B3D)
                                }
                                val borderColor = if (selected) {
                                    Color.White
                                } else {
                                    Color(0xFF3A4660)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bgColor)
                                        .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                        .clickable {
                                            currentMode = item
                                            onSelectMode(item)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    BasicText(
                                        text = modeLabel(item),
                                        style = TextStyle(
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val checked = !bgActive
                                    bgActive = checked
                                    onToggleBackground(checked)
                                    if (checked) {
                                        onSelectMode(currentMode)
                                    }
                                }
                                .padding(vertical = 4.dp)
                        ) {
                            BasicText(
                                text = backgroundToggleLabel,
                                style = TextStyle(
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .width(46.dp)
                                    .height(26.dp)
                                    .clip(CircleShape)
                                    .background(if (bgActive) Color(0xFF00D4FF) else Color(0xFF334155))
                                    .border(1.dp, if (bgActive) Color.White else Color(0xFF64748B), CircleShape)
                                    .padding(3.dp),
                                contentAlignment = if (bgActive) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun defaultTvModeLabel(mode: TvCalibrationMode): String {
    return when (mode) {
        TvCalibrationMode.OFF -> "Off"
        TvCalibrationMode.WHITE_SNOW -> "White Snow"
        TvCalibrationMode.UEIT -> "UEIT-0167"
        TvCalibrationMode.TIT_0249 -> "TIT-0249"
        TvCalibrationMode.SMPTE -> "SMPTE"
        TvCalibrationMode.PM5544 -> "Philips PM5544"
        TvCalibrationMode.EBU -> "EBU"
        TvCalibrationMode.FUBK -> "Telefunken FuBK"
        TvCalibrationMode.INDIAN_HEAD -> "RCA Indian Head"
    }
}

/**
 * Pure Android View drawing the exact same WHITE_SNOW + 7 TV test cards on android.graphics.Canvas
 * for Template C XML SettingsActivity / RomListActivity without requiring Compose root rewrites.
 */
