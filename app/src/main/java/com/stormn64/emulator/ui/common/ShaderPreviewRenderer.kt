package com.stormn64.emulator.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val N64_GLYPHS_5X7: Map<Char, IntArray> = mapOf(
    'S' to intArrayOf(0x1E, 0x21, 0x20, 0x1E, 0x01, 0x21, 0x1E),
    'T' to intArrayOf(0x3F, 0x0C, 0x0C, 0x0C, 0x0C, 0x0C, 0x0C),
    'O' to intArrayOf(0x1E, 0x21, 0x21, 0x21, 0x21, 0x21, 0x1E),
    'R' to intArrayOf(0x3E, 0x21, 0x21, 0x3E, 0x24, 0x22, 0x21),
    'M' to intArrayOf(0x21, 0x33, 0x2D, 0x21, 0x21, 0x21, 0x21),
    'N' to intArrayOf(0x21, 0x31, 0x29, 0x25, 0x23, 0x21, 0x21),
    'I' to intArrayOf(0x1E, 0x0C, 0x0C, 0x0C, 0x0C, 0x0C, 0x1E),
    'B' to intArrayOf(0x3E, 0x21, 0x21, 0x3E, 0x21, 0x21, 0x3E),
    'V' to intArrayOf(0x21, 0x21, 0x21, 0x21, 0x12, 0x12, 0x0C),
    'D' to intArrayOf(0x3C, 0x22, 0x21, 0x21, 0x21, 0x22, 0x3C),
    '0' to intArrayOf(0x1E, 0x21, 0x23, 0x25, 0x29, 0x21, 0x1E),
    '4' to intArrayOf(0x02, 0x06, 0x0A, 0x12, 0x3F, 0x02, 0x02),
    '6' to intArrayOf(0x1E, 0x20, 0x20, 0x3E, 0x21, 0x21, 0x1E),
    '-' to intArrayOf(0x00, 0x00, 0x00, 0x1E, 0x00, 0x00, 0x00),
)

private fun drawN64HudText(px: IntArray, w: Int, h: Int, text: String, startX: Int, startY: Int, color: Int) {
    var cursorX = startX
    for (ch in text) {
        val glyph = N64_GLYPHS_5X7[ch]
        if (glyph != null) {
            for (row in 0 until 7) {
                val py = startY + row
                if (py !in 0 until h) continue
                val bits = glyph[row]
                for (col in 0 until 6) {
                    val pxX = cursorX + col
                    if (pxX in 0 until w && ((bits ushr (5 - col)) and 1) != 0) {
                        px[py * w + pxX] = color
                    }
                }
            }
        }
        cursorX += 7
    }
}

/**
 * Generates an authentic 320x240 N64 3D reference scene with perspective checkerboard terrain,
 * castle battlements, Gouraud-shaded crystal prism, N64 tricolor emblem, and crisp HUD text.
 */
private fun buildN64SampleBitmap(): Bitmap {
    val w = 320
    val h = 240
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val px = IntArray(w * h)

    val hudBg = AndroidColor.rgb(10, 14, 28)
    val hudBorder = AndroidColor.rgb(0, 229, 255)
    val hudWhite = AndroidColor.rgb(248, 248, 252)
    val hudGold = AndroidColor.rgb(252, 212, 64)
    val mtnFar = AndroidColor.rgb(52, 64, 128)
    val mtnEdge = AndroidColor.rgb(92, 114, 192)
    val stoneDark = AndroidColor.rgb(52, 58, 76)
    val stoneMid = AndroidColor.rgb(112, 122, 148)
    val stoneLight = AndroidColor.rgb(184, 196, 220)
    val cloudWhite = AndroidColor.rgb(244, 248, 255)
    val cloudShade = AndroidColor.rgb(184, 208, 244)

    for (y in 0 until h) {
        for (x in 0 until w) {
            val idx = y * w + x
            var c = when {
                y < 30 -> hudBg
                y < 146 -> {
                    val t = (y - 30) / 116f
                    val r = (20 + t * 92).toInt().coerceIn(0, 255)
                    val g = (44 + t * 132).toInt().coerceIn(0, 255)
                    val b = (128 + t * 118).toInt().coerceIn(0, 255)
                    AndroidColor.rgb(r, g, b)
                }
                else -> {
                    // 3D perspective checkerboard ground plane
                    val dy = (y - 144).coerceAtLeast(1)
                    val z = 240f / dy.toFloat()
                    val u = ((x - w / 2f) * z * 0.14f).toInt()
                    val v = (z * 4.5f).toInt()
                    val checker = ((u xor v) and 1) == 0
                    val fog = (1f - (dy / 96f)).coerceIn(0f, 0.55f)
                    val baseR = if (checker) 54 else 28
                    val baseG = if (checker) 168 else 112
                    val baseB = if (checker) 78 else 56
                    AndroidColor.rgb(
                        (baseR + fog * 70).toInt().coerceIn(0, 255),
                        (baseG + fog * 75).toInt().coerceIn(0, 255),
                        (baseB + fog * 120).toInt().coerceIn(0, 255),
                    )
                }
            }

            if (y in 38..62) {
                val dx1 = (x - 76) / 2.2f
                val dy1 = (y - 49).toFloat()
                val dx2 = (x - 244) / 2.1f
                val dy2 = (y - 47).toFloat()
                if (dx1 * dx1 + dy1 * dy1 <= 92f || dx2 * dx2 + dy2 * dy2 <= 84f) {
                    c = if (y > 53) cloudShade else cloudWhite
                }
            }

            if (y in 88..145) {
                val ridgeY = 124 - (sin(x * 0.036) * 18.0 + sin(x * 0.085) * 8.0).toInt()
                if (y >= ridgeY) {
                    c = if (y <= ridgeY + 2) mtnEdge else mtnFar
                }
            }

            // Left castle tower (diagonal & bevel edge test)
            if (x in 24..72 && y in 98..178) {
                val bx = (x - 24) and 15
                val by = (y - 98) and 15
                val battlement = y < 106 && ((x - 24) % 12 in 6..11)
                if (!battlement) {
                    c = when {
                        x == 24 || x == 72 || bx == 0 || by == 0 -> stoneDark
                        y < 110 || bx < 3 -> stoneLight
                        else -> stoneMid
                    }
                    if (x in 42..54 && y in 148..178) c = stoneDark
                }
            }

            // Shaded 3D diamond prism at center
            val cx = x - 160
            val cy = y - 116
            if (abs(cx) * 2 + abs(cy) <= 36) {
                val shade = ((1f - abs(cx) / 22f) * 80f).toInt().coerceIn(0, 80)
                c = when {
                    cx <= 0 && cy <= 0 -> AndroidColor.rgb(96 + shade, 232, 255)
                    cx > 0 && cy <= 0 -> AndroidColor.rgb(24, 168 + shade / 2, 248)
                    else -> AndroidColor.rgb(16, 108 + shade / 2, 208)
                }
            }

            // Iconic N64 tricolor 3D cube on right pedestal
            if (x in 236..284 && y in 126..174) {
                val lx = x - 236
                val ly = y - 126
                c = when {
                    lx < 16 -> AndroidColor.rgb(220, 44, 52)
                    lx < 32 -> if (ly < 24) AndroidColor.rgb(36, 196, 84) else AndroidColor.rgb(248, 204, 36)
                    else -> AndroidColor.rgb(38, 104, 240)
                }
                if (lx == 0 || lx == 48 || ly == 0 || ly == 48) c = AndroidColor.rgb(20, 24, 36)
            }

            if (y == 29 && x in 8..311) c = hudBorder
            if (y in 20..25 && x in 14..141) {
                c = when ((x - 14) / 16) {
                    0 -> AndroidColor.rgb(224, 40, 48)
                    1 -> AndroidColor.rgb(248, 144, 32)
                    2 -> AndroidColor.rgb(248, 224, 48)
                    3 -> AndroidColor.rgb(48, 208, 72)
                    4 -> AndroidColor.rgb(32, 216, 232)
                    5 -> AndroidColor.rgb(48, 104, 248)
                    6 -> AndroidColor.rgb(168, 72, 240)
                    else -> AndroidColor.rgb(248, 248, 252)
                }
            }
            px[idx] = c
        }
    }

    drawN64HudText(px, w, h, "STORM", 14, 7, hudWhite)
    drawN64HudText(px, w, h, "N64", 56, 7, hudGold)
    drawN64HudText(px, w, h, "64BIT", 104, 7, hudBorder)
    drawN64HudText(px, w, h, "VI-60", 268, 7, hudGold)
    for (y in 20..25) {
        for (x in 228..306) {
            px[y * w + x] = if (x < 284) AndroidColor.rgb(0, 229, 118) else AndroidColor.rgb(40, 48, 72)
        }
    }

    bmp.setPixels(px, 0, w, 0, 0, w, h)
    return bmp
}

private class PreviewRenderScratch {
    var srcPx = IntArray(0)
    var outPx = IntArray(0)

    fun ensureSize(srcLen: Int, dstW: Int, dstH: Int) {
        if (srcPx.size < srcLen) srcPx = IntArray(srcLen)
        val outLen = dstW * dstH
        if (outPx.size < outLen) outPx = IntArray(outLen)
    }
}

internal fun hasVisiblePreviewPixels(pixels: IntArray): Boolean {
    if (pixels.isEmpty()) return false
    val step = (pixels.size / 256).coerceAtLeast(1)
    var i = 0
    while (i < pixels.size) {
        val c = pixels[i]
        val a = (c ushr 24) and 0xFF
        val rgb = c and 0x00FFFFFF
        if (a > 0 && rgb != 0) return true
        i += step
    }
    return false
}

private fun resolveFallbackPreviewFilterMode(filterMode: Int, slangpPath: String): Int {
    if (slangpPath.isBlank()) return filterMode
    val name = slangpPath.substringAfterLast('/').substringAfterLast('\\').lowercase()
    return when {
        name.contains("crt") || name.contains("lottes") || name.contains("scanline") -> NativeCore.FILTER_CRT_SCANLINES
        name.contains("lcd") || name.contains("dot") -> NativeCore.FILTER_LCD_GRID
        name.contains("fsr3") -> NativeCore.FILTER_FSR3
        name.contains("fsr") -> NativeCore.FILTER_FSR1
        name.contains("xbr") || name.contains("sabr") || name.contains("hq") ||
            name.contains("scalefx") || name.contains("scale2x") -> NativeCore.FILTER_XBRZ_LITE
        name.contains("sharp") || name.contains("pixellate") -> NativeCore.FILTER_SHARP_BILINEAR
        name.contains("bilinear") -> NativeCore.FILTER_BILINEAR
        name.contains("nearest") -> NativeCore.FILTER_NEAREST
        else -> filterMode
    }
}

private fun renderShaderPreviewBitmap(
    context: Context,
    source: Bitmap,
    filterMode: Int,
    slangpPath: String,
    ccMode: Int,
    scratch: PreviewRenderScratch,
): Bitmap {
    val sw = source.width.coerceAtLeast(1)
    val sh = source.height.coerceAtLeast(1)
    var scaledTemp: Bitmap? = null
    val normSrc = if (sw > 320 || sh > 240) {
        Bitmap.createScaledBitmap(source, 320, 240, false).also { scaledTemp = it }
    } else {
        source
    }
    val nw = normSrc.width
    val nh = normSrc.height
    val dw = nw * 2
    val dh = nh * 2

    scratch.ensureSize(nw * nh, dw, dh)
    val srcPx = scratch.srcPx
    val out = scratch.outPx
    normSrc.getPixels(srcPx, 0, nw, 0, 0, nw, nh)

    val playablePath = if (slangpPath.isNotBlank()) {
        runCatching { ShaderRepository.resolvePlayableSlangpPath(context, slangpPath) }.getOrDefault(slangpPath)
    } else {
        ""
    }
    val slangRendered = if (playablePath.isNotBlank()) {
        runCatching {
            NativeCore.nativeRenderSlangPresetPreview(
                srcPx, nw, nh, playablePath, out, dw, dh, ccMode,
            )
        }.getOrDefault(false)
    } else {
        false
    }

    if (slangRendered && hasVisiblePreviewPixels(out)) {
        scaledTemp?.let { if (!it.isRecycled) it.recycle() }
        val freshBitmap = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888)
        freshBitmap.setPixels(out, 0, dw, 0, 0, dw, dh)
        return freshBitmap
    }

    val fallbackMode = resolveFallbackPreviewFilterMode(filterMode, slangpPath)
    val rc = runCatching {
        NativeCore.nativeRenderPostProcessPreview(srcPx, nw, nh, fallbackMode, ccMode, out, dw, dh)
    }.getOrDefault(-1)

    if (rc == 0 && hasVisiblePreviewPixels(out)) {
        scaledTemp?.let { if (!it.isRecycled) it.recycle() }
        val freshBitmap = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888)
        freshBitmap.setPixels(out, 0, dw, 0, 0, dw, dh)
        return freshBitmap
    }

    val freshBitmap = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888)
    AndroidCanvas(freshBitmap).drawBitmap(
        normSrc,
        Rect(0, 0, nw, nh),
        Rect(0, 0, dw, dh),
        Paint().apply { isFilterBitmap = false },
    )
    scaledTemp?.let { if (!it.isRecycled) it.recycle() }
    return freshBitmap
}

@Composable
fun ShaderBeforeAfterPreviewCard(
    filterMode: Int,
    slangpPath: String,
    activeLabel: String,
    liveFrameBitmap: Bitmap? = null,
    modifier: Modifier = Modifier,
    previewHeight: Dp? = 180.dp,
    fillPreviewHeight: Boolean = false,
    compactHeader: Boolean = false,
) {
    val colors = watermelon
    val context = LocalContext.current
    var previewMode by remember { mutableStateOf(ShaderPreviewMode.SPLIT) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    val ccMode = N64Prefs.coreConfigState.value.colorCorrectionMode

    val ownedSampleBitmap = remember { buildN64SampleBitmap() }
    val scratch = remember { PreviewRenderScratch() }
    val sourceBitmap = remember(liveFrameBitmap, ownedSampleBitmap) {
        if (liveFrameBitmap != null && !liveFrameBitmap.isRecycled) liveFrameBitmap else ownedSampleBitmap
    }
    val isNearestPreview = remember(filterMode, slangpPath) {
        slangpPath.isBlank() && filterMode == NativeCore.FILTER_NEAREST
    }

    var beforeImg by remember(sourceBitmap) { mutableStateOf<ImageBitmap?>(null) }
    var afterImg by remember(sourceBitmap, filterMode, slangpPath) { mutableStateOf<ImageBitmap?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            if (!ownedSampleBitmap.isRecycled) ownedSampleBitmap.recycle()
            runCatching { NativeCore.nativeReleaseSlangPreviewer() }
        }
    }

    LaunchedEffect(sourceBitmap, filterMode, slangpPath, ccMode) {
        val (origBmp, procBmp) = withContext(Dispatchers.Default) {
            sourceBitmap.asImageBitmap() to renderShaderPreviewBitmap(
                context = context,
                source = sourceBitmap,
                filterMode = filterMode,
                slangpPath = slangpPath,
                ccMode = ccMode,
                scratch = scratch,
            ).asImageBitmap()
        }
        beforeImg = origBmp
        afterImg = procBmp
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .padding(if (compactHeader) 8.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (compactHeader) 6.dp else 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().then(if (compactHeader) Modifier.height(28.dp) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Visibility, contentDescription = null, tint = colors.green, modifier = Modifier.size(14.dp))
                Text(activeLabel, color = colors.text, fontFamily = SpaceGrotesk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ShaderPreviewMode.entries.forEach { mode ->
                    val selected = previewMode == mode
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(7.dp))
                            .background(if (selected) colors.greenDim else colors.surface2)
                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(7.dp))
                            .clickable { previewMode = mode }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(stringResource(mode.labelRes), color = if (selected) colors.green else colors.text2, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        val previewSizeModifier = when {
            fillPreviewHeight -> Modifier.fillMaxWidth().weight(1f)
            previewHeight != null -> Modifier.fillMaxWidth().height(previewHeight)
            else -> Modifier.fillMaxWidth().height(180.dp)
        }
        Box(
            modifier = previewSizeModifier
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                .pointerInput(previewMode) {
                    detectTapGestures { offset ->
                        if (previewMode == ShaderPreviewMode.SPLIT && size.width > 0) {
                            splitFraction = (offset.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                        }
                    }
                }
                .pointerInput(previewMode) {
                    detectHorizontalDragGestures { change, _ ->
                        if (previewMode == ShaderPreviewMode.SPLIT && size.width > 0) {
                            change.consume()
                            splitFraction = (change.position.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                        }
                    }
                },
        ) {
            val orig = beforeImg
            val proc = afterImg
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cw = size.width.roundToInt().coerceAtLeast(1)
                val ch = size.height.roundToInt().coerceAtLeast(1)
                val dstSize = IntSize(cw, ch)
                when (previewMode) {
                    ShaderPreviewMode.BEFORE -> if (orig != null) drawImage(orig, dstOffset = IntOffset.Zero, dstSize = dstSize, filterQuality = FilterQuality.None)
                    ShaderPreviewMode.AFTER -> if (proc != null) drawImage(proc, dstOffset = IntOffset.Zero, dstSize = dstSize, filterQuality = if (isNearestPreview) FilterQuality.None else FilterQuality.Low)
                    ShaderPreviewMode.SPLIT -> {
                        val splitX = size.width * splitFraction
                        if (orig != null) {
                            clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                                drawImage(orig, dstOffset = IntOffset.Zero, dstSize = dstSize, filterQuality = FilterQuality.None)
                            }
                        }
                        if (proc != null) {
                            clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                                drawImage(proc, dstOffset = IntOffset.Zero, dstSize = dstSize, filterQuality = if (isNearestPreview) FilterQuality.None else FilterQuality.Low)
                            }
                        }
                        drawLine(colors.green, Offset(splitX, 0f), Offset(splitX, size.height), strokeWidth = 3f)
                        drawCircle(colors.surface, radius = 16f, center = Offset(splitX, size.height * 0.5f))
                        drawCircle(colors.green, radius = 16f, center = Offset(splitX, size.height * 0.5f), style = Stroke(width = 3f))
                    }
                }
            }
            if (previewMode != ShaderPreviewMode.AFTER) {
                Box(modifier = Modifier.align(Alignment.TopStart).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.72f)).padding(horizontal = 7.dp, vertical = 3.dp)) {
                    Text(stringResource(R.string.shader_preview_original), color = Color.White, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (previewMode != ShaderPreviewMode.BEFORE) {
                Box(modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.72f)).border(1.dp, colors.green.copy(alpha = 0.7f), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 3.dp)) {
                    Text(stringResource(R.string.shader_preview_after), color = colors.green, fontFamily = WatermelonMono, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
