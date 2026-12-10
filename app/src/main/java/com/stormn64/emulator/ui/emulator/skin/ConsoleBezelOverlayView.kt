package com.stormn64.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import com.stormn64.emulator.R
import com.stormn64.emulator.data.GbcaPrefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

enum class SystemBezelStyle(
    val key: String,
    @StringRes val labelRes: Int,
    @StringRes val descRes: Int,
) {
    NONE("none", R.string.bezel_style_none, R.string.bezel_style_none_desc),
    HARDWARE_ART("hardware_art", R.string.bezel_style_hardware_art, R.string.bezel_style_hardware_art_desc),
    CLASSIC_CARTRIDGE("classic_cartridge", R.string.bezel_style_cartridge, R.string.bezel_style_cartridge_desc),
    SUPER_BORDER("super_border", R.string.bezel_style_super_border, R.string.bezel_style_super_border_desc),
    CYBER_ARCADE("cyber_arcade", R.string.bezel_style_cyber_arcade, R.string.bezel_style_cyber_arcade_desc),
    MUSEUM_DARK("museum_dark", R.string.bezel_style_museum_dark, R.string.bezel_style_museum_dark_desc),
    RETRO_MAGAZINE("retro_magazine", R.string.bezel_style_retro_magazine, R.string.bezel_style_retro_magazine_desc),
    CUSTOM("custom", R.string.bezel_style_custom, R.string.bezel_style_custom_desc);

    companion object {
        fun fromKey(key: String?): SystemBezelStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NONE
    }
}

object BezelRepository {
    fun bezelsDir(context: Context): File = File(context.filesDir, "bezels").apply { mkdirs() }

    private val studioCache = object : LruCache<String, ImageBitmap>(14 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = (value.width * value.height * 4).coerceAtLeast(1)
    }

    fun loadStudioBezelBitmap(
        context: Context,
        styleKey: String,
        isPortrait: Boolean,
        maxW: Int,
        maxH: Int,
    ): ImageBitmap? {
        if (styleKey.isBlank() || styleKey == "none" || styleKey == "custom") return null
        val suffix = if (isPortrait) "_portrait.webp" else ".webp"
        val cacheKey = "${styleKey}${suffix}_${maxW.coerceAtLeast(64)}x${maxH.coerceAtLeast(64)}"
        studioCache.get(cacheKey)?.let { return it }

        val candidates = if (isPortrait) listOf("bezels/${styleKey}_portrait.webp", "bezels/${styleKey}.webp") else listOf("bezels/${styleKey}.webp")
        for (rel in candidates) {
            val bmp = runCatching {
                context.assets.open(rel).use { stream ->
                    val bytes = stream.readBytes()
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val targetMax = maxOf(maxW, maxH).coerceIn(256, 2400)
                    var sample = 1
                    while ((bounds.outWidth / sample) > targetMax || (bounds.outHeight / sample) > targetMax) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                }
            }.getOrNull()
            if (bmp != null) {
                studioCache.put(cacheKey, bmp)
                return bmp
            }
        }
        return null
    }

    suspend fun importCustomBezel(
        context: Context,
        uri: Uri,
        system: ConsoleSystem,
    ): String? = withContext(Dispatchers.IO) {
        val dst = File(bezelsDir(context), "custom_${system.name.lowercase()}.png")
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return@runCatching null
            FileOutputStream(dst).use { it.write(bytes) }
            dst.absolutePath
        }.getOrNull()
    }

    fun loadScaledBitmap(path: String, maxW: Int, maxH: Int): ImageBitmap? {
        if (path.isBlank()) return null
        val f = File(path)
        if (!f.isFile) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            val targetMax = maxOf(maxW, maxH).coerceIn(256, 2048)
            var sample = 1
            while ((bounds.outWidth / sample) > targetMax || (bounds.outHeight / sample) > targetMax) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
        }.getOrNull()
    }
}

private data class BezelSystemThemeColors(
    val title: String,
    @StringRes val subtitleRes: Int,
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val shellTint: Color,
    val stripeA: Color,
    val stripeB: Color,
    @StringRes val chipCodeRes: Int,
)

private fun bezelThemeFor(system: ConsoleSystem): BezelSystemThemeColors = when (system) {
    ConsoleSystem.N64 -> BezelSystemThemeColors(
        title = "NINTENDO 64",
        subtitleRes = R.string.bezel_sub_n64,
        primary = Color(0xFF333642),
        secondary = Color(0xFF181A22),
        accent = Color(0xFF4F46E5),
        shellTint = Color(0xFF6366F1),
        stripeA = Color(0xFFE11D48),
        stripeB = Color(0xFF2563EB),
        chipCodeRes = R.string.bezel_chip_n64,
    )
    ConsoleSystem.N64DD -> BezelSystemThemeColors(
        title = "NINTENDO 64DD",
        subtitleRes = R.string.bezel_sub_n64dd,
        primary = Color(0xFF2B2E38),
        secondary = Color(0xFF14161D),
        accent = Color(0xFFEF4444),
        shellTint = Color(0xFFDC2626),
        stripeA = Color(0xFFEF4444),
        stripeB = Color(0xFFFACC15),
        chipCodeRes = R.string.bezel_chip_n64dd,
    )
    ConsoleSystem.IQUE -> BezelSystemThemeColors(
        title = "NINTENDO IQUE PLAYER",
        subtitleRes = R.string.bezel_sub_ique,
        primary = Color(0xFF1E3A34),
        secondary = Color(0xFF0B1917),
        accent = Color(0xFF10B981),
        shellTint = Color(0xFF059669),
        stripeA = Color(0xFF10B981),
        stripeB = Color(0xFF38BDF8),
        chipCodeRes = R.string.bezel_chip_ique,
    )
    ConsoleSystem.ALECK64 -> BezelSystemThemeColors(
        title = "SETA ALECK 64",
        subtitleRes = R.string.bezel_sub_aleck64,
        primary = Color(0xFF7F1D1D),
        secondary = Color(0xFF1E1B24),
        accent = Color(0xFFF59E0B),
        shellTint = Color(0xFFD97706),
        stripeA = Color(0xFFF59E0B),
        stripeB = Color(0xFFDC2626),
        chipCodeRes = R.string.bezel_chip_aleck64,
    )
}

@Composable
fun ConsoleBezelOverlayView(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    screenRect: Rect,
    modifier: Modifier = Modifier,
) {
    val style = SystemBezelStyle.fromKey(profile.bezelStyle)
    if (style == SystemBezelStyle.NONE) return
    val context = LocalContext.current
    val dimFactor = (profile.bezelDimmingPercent.coerceIn(30, 100) / 100f)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth
        val hInt = constraints.maxHeight
        if (wInt <= 1 || hInt <= 1) return@BoxWithConstraints

        val isPortraitLayout = hInt > wInt
        val studioBmp = remember(style, isPortraitLayout, profile.customBezelPath, wInt, hInt) {
            if (style == SystemBezelStyle.CUSTOM) {
                BezelRepository.loadScaledBitmap(profile.customBezelPath, wInt, hInt)
                    ?: BezelRepository.loadStudioBezelBitmap(context, SystemBezelStyle.HARDWARE_ART.key, isPortraitLayout, wInt, hInt)
            } else {
                BezelRepository.loadStudioBezelBitmap(context, style.key, isPortraitLayout, wInt, hInt)
            }
        }

        var cachedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        var renderedW by remember { mutableIntStateOf(0) }
        var renderedH by remember { mutableIntStateOf(0) }

        LaunchedEffect(wInt, hInt, system, style, studioBmp, screenRect, dimFactor) {
            if (renderedW != 0 && (renderedW != wInt || renderedH != hInt)) {
                kotlinx.coroutines.delay(45L)
            }
            val built = kotlinx.coroutines.withContext(Dispatchers.Default) {
                val imageBitmap = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
                val offscreenCanvas = ComposeCanvas(imageBitmap)
                val drawScope = CanvasDrawScope()
                drawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = offscreenCanvas,
                    size = Size(wInt.toFloat(), hInt.toFloat()),
                ) {
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                    }
                    clipPath(holePath, clipOp = ClipOp.Difference) {
                        if (studioBmp != null) {
                            drawStudioImageBezelFrame(studioBmp, wInt, hInt, screenRect, dimFactor)
                        } else {
                            val effectiveStyle = if (style == SystemBezelStyle.CUSTOM) SystemBezelStyle.HARDWARE_ART else style
                            drawProceduralBezelArtwork(size.width, size.height, screenRect, system, effectiveStyle, dimFactor)
                        }
                    }
                    drawBezelInnerFrame(screenRect, bezelThemeFor(system), dimFactor)
                }
                imageBitmap.prepareToDraw()
                imageBitmap
            }
            cachedBitmap = built
            renderedW = wInt
            renderedH = hInt
        }

        val activeBmp = cachedBitmap
        if (activeBmp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dw = size.width.roundToInt().coerceAtLeast(1)
                val dh = size.height.roundToInt().coerceAtLeast(1)
                if (activeBmp.width == dw && activeBmp.height == dh) {
                    drawImage(activeBmp)
                } else {
                    drawImage(activeBmp, dstSize = IntSize(dw, dh))
                }
            }
        }
    }
}


private fun DrawScope.drawStudioImageBezelFrame(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    dim: Float,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val isLandscape = cw >= ch
    if (isLandscape && bw >= bh) {
        // Align 1920x1080 studio bezel cleanly so its left/right wings frame the centered viewport
        drawRect(color = Color(0xFF06080E).copy(alpha = dim), size = Size(cw.toFloat(), ch.toFloat()))
        // Standard studio cutout is centered (~0.19..0.81 X, ~0.045..0.955 Y)
        val srcCutLeft = (bw * 0.19f).roundToInt().coerceIn(8, bw / 2 - 4)
        val srcCutRight = (bw * 0.81f).roundToInt().coerceIn(bw / 2 + 4, bw - 8)
        val leftPillarDstW = screenRect.left.roundToInt().coerceAtLeast(0)
        val rightPillarDstX = screenRect.right.roundToInt().coerceAtMost(cw)
        val rightPillarDstW = (cw - rightPillarDstX).coerceAtLeast(0)
        // Draw full background cover first so top/bottom & center rims align nicely, then sharp side wings
        drawImage(
            image = bmp,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(cw, ch),
            alpha = dim,
        )
        if (leftPillarDstW > 8) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(srcCutLeft, bh),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(leftPillarDstW, ch),
                alpha = dim,
            )
        }
        if (rightPillarDstW > 8) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(srcCutRight, 0),
                srcSize = IntSize((bw - srcCutRight).coerceAtLeast(1), bh),
                dstOffset = IntOffset(rightPillarDstX, 0),
                dstSize = IntSize(rightPillarDstW, ch),
                alpha = dim,
            )
        }
    } else if (!isLandscape && bh >= bw) {
        // Dedicated 1080x2400 portrait studio bezel: marquee top + deck bottom aligned tightly to screenRect
        drawImage(
            image = bmp,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(cw, ch),
            alpha = dim,
        )
        val srcCutTop = (bh * 0.17f).roundToInt().coerceIn(8, bh / 2)
        val srcCutBot = (bh * 0.54f).roundToInt().coerceIn(bh / 2, bh - 8)
        val dstTopH = screenRect.top.roundToInt().coerceAtLeast(0)
        val dstBotY = screenRect.bottom.roundToInt().coerceIn(dstTopH, ch)
        val dstBotH = (ch - dstBotY).coerceAtLeast(0)
        if (dstTopH > 4) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bw, srcCutTop),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(cw, dstTopH),
                alpha = dim,
            )
        }
        if (dstBotH > 4) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(0, srcCutBot),
                srcSize = IntSize(bw, (bh - srcCutBot).coerceAtLeast(1)),
                dstOffset = IntOffset(0, dstBotY),
                dstSize = IntSize(cw, dstBotH),
                alpha = dim,
            )
        }
    } else {
        drawAdaptiveCustomPngBezel(bmp, cw, ch, screenRect, dim)
    }
}

private fun DrawScope.drawAdaptiveCustomPngBezel(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    dim: Float,
) {
    val isLandscape = cw >= ch
    if (isLandscape || bmp.height >= bmp.width) {
        drawImage(
            image = bmp,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bmp.width, bmp.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(cw, ch),
            alpha = dim,
        )
    } else {
        // Auto-adapt wide 16:9 RetroArch bezel PNG into Portrait top + bottom decorative banners!
        val stripW = (bmp.width * 0.22f).roundToInt().coerceIn(32, bmp.width / 2)
        val topH = screenRect.top.roundToInt().coerceAtLeast(32)
        val botY = screenRect.bottom.roundToInt().coerceIn(topH, ch)
        val botH = (ch - botY).coerceAtLeast(32)

        drawRect(Color(0xFF0A0D16), size = Size(cw.toFloat(), ch.toFloat()), alpha = dim)
        drawImage(
            image = bmp,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(stripW, bmp.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(cw, topH),
            alpha = dim,
        )
        drawImage(
            image = bmp,
            srcOffset = IntOffset(bmp.width - stripW, 0),
            srcSize = IntSize(stripW, bmp.height),
            dstOffset = IntOffset(0, botY),
            dstSize = IntSize(cw, botH),
            alpha = dim,
        )
    }
}

private fun DrawScope.drawBezelInnerFrame(
    screenRect: Rect,
    theme: BezelSystemThemeColors,
    dim: Float,
) {
    // Dark inner bezel trim (resembling classic RetroArch handheld overlay cutout border)
    val rimPad = 6f
    val outer = Rect(
        left = (screenRect.left - rimPad).coerceAtLeast(0f),
        top = (screenRect.top - rimPad).coerceAtLeast(0f),
        right = (screenRect.right + rimPad).coerceAtMost(size.width),
        bottom = (screenRect.bottom + rimPad).coerceAtMost(size.height),
    )
    drawRoundRect(
        color = Color(0xFF07090F).copy(alpha = 0.94f * dim),
        topLeft = Offset(outer.left, outer.top),
        size = Size(outer.width, outer.height),
        cornerRadius = CornerRadius(9f, 9f),
        style = Stroke(width = 7f),
    )
    drawRoundRect(
        color = theme.accent.copy(alpha = 0.35f * dim),
        topLeft = Offset(screenRect.left - 1f, screenRect.top - 1f),
        size = Size(screenRect.width + 2f, screenRect.height + 2f),
        cornerRadius = CornerRadius(5f, 5f),
        style = Stroke(width = 1.6f),
    )
}

private fun DrawScope.drawProceduralBezelArtwork(
    w: Float,
    h: Float,
    screenRect: Rect,
    system: ConsoleSystem,
    style: SystemBezelStyle,
    dim: Float,
) {
    val theme = bezelThemeFor(system)
    val isLandscape = w >= h

    fun Color.d(a: Float = 1f): Color = copy(alpha = (alpha * a * dim).coerceIn(0f, 1f))

    // Base studio backdrop
    val bgTop = when (style) {
        SystemBezelStyle.MUSEUM_DARK -> Color(0xFF11141C)
        SystemBezelStyle.CYBER_ARCADE -> Color(0xFF060916)
        SystemBezelStyle.RETRO_MAGAZINE -> theme.secondary.copy(alpha = 0.95f)
        else -> Color(0xFF0B0E17)
    }
    val bgBot = when (style) {
        SystemBezelStyle.MUSEUM_DARK -> Color(0xFF191E28)
        SystemBezelStyle.CYBER_ARCADE -> Color(0xFF100A26)
        else -> theme.secondary
    }
    drawRect(
        brush = Brush.verticalGradient(listOf(bgTop.d(), bgBot.d())),
        size = Size(w, h),
    )

    if (isLandscape) {
        val leftW = screenRect.left.coerceAtLeast(0f)
        val rightX = screenRect.right.coerceAtMost(w)
        val rightW = (w - rightX).coerceAtLeast(0f)

        // Subtle pillar separation glow + inner shadow edge
        if (leftW > 8f) {
            drawPillarDecor(Offset.Zero, Size(leftW, h), isLeft = true, theme = theme, style = style, dim = dim)
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color.Black.d(0.70f)),
                    startX = (leftW - 18f).coerceAtLeast(0f),
                    endX = leftW,
                ),
                topLeft = Offset((leftW - 18f).coerceAtLeast(0f), 0f),
                size = Size(minOf(18f, leftW), h),
            )
        }
        if (rightW > 8f) {
            drawPillarDecor(Offset(rightX, 0f), Size(rightW, h), isLeft = false, theme = theme, style = style, dim = dim)
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color.Black.d(0.70f), Color.Transparent),
                    startX = rightX,
                    endX = (rightX + 18f).coerceAtMost(w),
                ),
                topLeft = Offset(rightX, 0f),
                size = Size(minOf(18f, rightW), h),
            )
        }
    } else {
        // Portrait auto-adapted top header marquee + lower console console surface
        val topH = screenRect.top.coerceAtLeast(0f)
        val botY = screenRect.bottom.coerceAtMost(h)
        val botH = (h - botY).coerceAtLeast(0f)
        drawPortraitBezelDecor(w, h, topH, botY, botH, theme, style, dim)
    }
}

private fun DrawScope.drawPillarDecor(
    origin: Offset,
    area: Size,
    isLeft: Boolean,
    theme: BezelSystemThemeColors,
    style: SystemBezelStyle,
    dim: Float,
) {
    fun Color.d(a: Float = 1f): Color = copy(alpha = (alpha * a * dim).coerceIn(0f, 1f))
    val px = origin.x
    val pw = area.width
    val ph = area.height

    when (style) {
        SystemBezelStyle.HARDWARE_ART -> {
            // Screenshot-1 inspired: metallic console body graphic + vertical silver strip badge near screen edge
            drawRect(
                brush = Brush.linearGradient(
                    listOf(theme.shellTint.d(0.92f), theme.secondary.d(0.98f)),
                    start = Offset(px, 0f),
                    end = Offset(px + pw, ph),
                ),
                topLeft = origin,
                size = area,
            )

            // Angled stylized handheld shell artwork in background of pillar
            val artCx = px + pw * (if (isLeft) 0.34f else 0.66f)
            val artCy = ph * 0.54f
            val cardW = pw * 0.85f
            val cardH = ph * 0.68f
            rotate(degrees = if (isLeft) -16f else 14f, pivot = Offset(artCx, artCy)) {
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(theme.primary.d(0.95f), theme.shellTint.d(0.85f))),
                    topLeft = Offset(artCx - cardW / 2f, artCy - cardH / 2f),
                    size = Size(cardW, cardH),
                    cornerRadius = CornerRadius(24f, 24f),
                )
                drawRoundRect(
                    color = Color.White.d(0.22f),
                    topLeft = Offset(artCx - cardW / 2f, artCy - cardH / 2f),
                    size = Size(cardW, cardH),
                    cornerRadius = CornerRadius(24f, 24f),
                    style = Stroke(width = 2.5f),
                )
                if (isLeft) {
                    // Stylized Cross D-Pad + Start/Select + speaker/stripe accents
                    val dpadSz = minOf(cardW, cardH) * 0.36f
                    val dCx = artCx
                    val dCy = artCy - cardH * 0.14f
                    drawRoundRect(
                        color = Color(0xFF151822).d(),
                        topLeft = Offset(dCx - dpadSz * 0.5f, dCy - dpadSz * 0.16f),
                        size = Size(dpadSz, dpadSz * 0.32f),
                        cornerRadius = CornerRadius(5f, 5f),
                    )
                    drawRoundRect(
                        color = Color(0xFF151822).d(),
                        topLeft = Offset(dCx - dpadSz * 0.16f, dCy - dpadSz * 0.5f),
                        size = Size(dpadSz * 0.32f, dpadSz),
                        cornerRadius = CornerRadius(5f, 5f),
                    )
                    // Twin pill buttons
                    val btnR = dpadSz * 0.24f
                    drawCircle(theme.accent.d(), radius = btnR, center = Offset(artCx + cardW * 0.14f, artCy + cardH * 0.16f))
                    drawCircle(theme.accent.d(), radius = btnR, center = Offset(artCx - cardW * 0.12f, artCy + cardH * 0.23f))
                } else {
                    // Right pillar: Stylized cartridge slot ribs, LCD grille, LED power dot
                    for (i in 0..5) {
                        val ry = artCy - cardH * 0.32f + i * 16f
                        drawRoundRect(
                            color = Color(0xFF0A0D14).d(0.75f),
                            topLeft = Offset(artCx - cardW * 0.34f, ry),
                            size = Size(cardW * 0.68f, 7f),
                            cornerRadius = CornerRadius(3f, 3f),
                        )
                    }
                    drawCircle(Color(0xFF22C55E).d(), radius = 7f, center = Offset(artCx - cardW * 0.26f, artCy + cardH * 0.18f))
                    drawRoundRect(
                        color = Color(0xFF0F172A).d(0.85f),
                        topLeft = Offset(artCx - cardW * 0.32f, artCy + cardH * 0.04f),
                        size = Size(cardW * 0.64f, cardH * 0.32f),
                        cornerRadius = CornerRadius(12f, 12f),
                    )
                }
            }

            // Signature vertical plaque column hugging the LCD screen edge (like Screenshot 1!)
            val stripW = (pw * 0.28f).coerceIn(22f, 54f)
            val stripX = if (isLeft) px + pw - stripW else px
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFE5E7EB).d(0.95f), Color(0xFF9CA3AF).d(0.90f))),
                topLeft = Offset(stripX, 0f),
                size = Size(stripW, ph),
            )
            // Vertical colored console pill crest inside the silver strip
            val pillW = stripW * 0.56f
            val pillH = (ph * 0.36f).coerceIn(72f, 175f)
            drawRoundRect(
                color = theme.accent.d(0.96f),
                topLeft = Offset(stripX + (stripW - pillW) / 2f, ph * 0.14f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillW / 2f, pillW / 2f),
                style = Stroke(width = 3f),
            )
            drawRoundRect(
                color = theme.stripeB.d(0.85f),
                topLeft = Offset(stripX + (stripW - pillW * 0.4f) / 2f, ph * 0.55f),
                size = Size(pillW * 0.4f, ph * 0.24f),
                cornerRadius = CornerRadius(4f, 4f),
            )
        }

        SystemBezelStyle.CLASSIC_CARTRIDGE -> {
            // Retro diagonal scan grid + cartridge art
            val step = 28f
            var y = 0f
            while (y < ph) {
                drawLine(theme.accent.d(0.08f), Offset(px, y), Offset(px + pw, y), strokeWidth = 1f)
                y += step
            }
            val cartW = pw * 0.66f
            val cartH = cartW * 1.18f
            val cartX = px + (pw - cartW) / 2f
            val cartY = ph * 0.28f
            drawRoundRect(
                color = theme.primary.d(0.90f),
                topLeft = Offset(cartX, cartY),
                size = Size(cartW, cartH),
                cornerRadius = CornerRadius(12f, 12f),
            )
            // Cartridge notch & grip ribs
            for (r in 0..3) {
                drawRect(
                    color = theme.secondary.d(0.55f),
                    topLeft = Offset(cartX + 8f, cartY + 12f + r * 9f),
                    size = Size(cartW - 16f, 4f),
                )
            }
            // Inner artwork label
            drawRoundRect(
                brush = Brush.linearGradient(listOf(theme.stripeA.d(), theme.stripeB.d())),
                topLeft = Offset(cartX + cartW * 0.12f, cartY + cartH * 0.34f),
                size = Size(cartW * 0.76f, cartH * 0.50f),
                cornerRadius = CornerRadius(8f, 8f),
            )
        }

        SystemBezelStyle.SUPER_BORDER -> {
            // Super Game Boy / Game Boy Player studio gallery frame
            drawRect(color = theme.shellTint.d(0.92f), topLeft = origin, size = area)
            val pad = pw * 0.14f
            drawRoundRect(
                color = theme.secondary.d(0.65f),
                topLeft = Offset(px + pad, ph * 0.08f),
                size = Size((pw - pad * 2f).coerceAtLeast(8f), ph * 0.84f),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 3f),
            )
            // Classic corner screws/rivets
            listOf(0.11f, 0.89f).forEach { yf ->
                drawCircle(theme.accent.d(0.7f), radius = 5f, center = Offset(px + pw * 0.5f, ph * yf))
            }
        }

        SystemBezelStyle.CYBER_ARCADE -> {
            // Neon vertical light beams + synth perspective lines
            val beamX = if (isLeft) px + pw - 10f else px + 10f
            drawLine(theme.stripeA.d(0.95f), Offset(beamX, 0f), Offset(beamX, ph), strokeWidth = 5f)
            drawLine(theme.stripeB.d(0.85f), Offset(beamX + (if (isLeft) -14f else 14f), 0f), Offset(beamX + (if (isLeft) -14f else 14f), ph), strokeWidth = 2.5f)
            for (i in 0..8) {
                val yy = ph * (0.1f + i * 0.1f)
                drawLine(theme.accent.d(0.20f), Offset(px, yy), Offset(px + pw, yy + (if (isLeft) 28f else -28f)), strokeWidth = 1.5f)
            }
        }

        SystemBezelStyle.MUSEUM_DARK -> {
            // Minimalist brushed anodized aluminum lines
            for (i in 0..16) {
                val yy = ph * (i / 16f)
                drawLine(Color.White.d(0.03f), Offset(px, yy), Offset(px + pw, yy), strokeWidth = 1f)
            }
            val lineX = if (isLeft) px + pw - 16f else px + 16f
            drawLine(theme.accent.d(0.28f), Offset(lineX, ph * 0.15f), Offset(lineX, ph * 0.85f), strokeWidth = 2f)
        }

        SystemBezelStyle.RETRO_MAGAZINE -> {
            // Bold 90s geometric blocks & stripes
            drawRect(color = theme.stripeA.d(0.22f), topLeft = Offset(px, ph * 0.14f), size = Size(pw, ph * 0.16f))
            drawRect(color = theme.stripeB.d(0.28f), topLeft = Offset(px, ph * 0.68f), size = Size(pw, ph * 0.16f))
            drawCircle(theme.accent.d(0.85f), radius = minOf(pw, ph) * 0.24f, center = Offset(px + pw * 0.5f, ph * 0.48f), style = Stroke(width = 6f))
            drawCircle(theme.primary.d(0.75f), radius = minOf(pw, ph) * 0.12f, center = Offset(px + pw * 0.5f, ph * 0.48f))
        }

        SystemBezelStyle.NONE, SystemBezelStyle.CUSTOM -> Unit
    }
}

private fun DrawScope.drawPortraitBezelDecor(
    w: Float,
    h: Float,
    topH: Float,
    botY: Float,
    botH: Float,
    theme: BezelSystemThemeColors,
    style: SystemBezelStyle,
    dim: Float,
) {
    fun Color.d(a: Float = 1f): Color = copy(alpha = (alpha * a * dim).coerceIn(0f, 1f))

    // Top console header banner auto-adapted for portrait mode
    if (topH > 20f) {
        drawRect(
            brush = Brush.horizontalGradient(listOf(theme.secondary.d(), theme.shellTint.d(0.85f), theme.secondary.d())),
            topLeft = Offset.Zero,
            size = Size(w, topH),
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(theme.stripeA.d(), theme.accent.d(), theme.stripeB.d())),
            topLeft = Offset(0f, (topH - 5f).coerceAtLeast(0f)),
            size = Size(w, 5f),
        )
    }

    // Bottom textured console deck under portrait viewport
    if (botH > 24f) {
        drawRect(
            brush = Brush.verticalGradient(listOf(theme.secondary.d(0.95f), Color(0xFF06080F).d())),
            topLeft = Offset(0f, botY),
            size = Size(w, botH),
        )
        if (style == SystemBezelStyle.CYBER_ARCADE || style == SystemBezelStyle.RETRO_MAGAZINE) {
            drawLine(theme.accent.d(0.35f), Offset(0f, botY + 12f), Offset(w, botY + 12f), strokeWidth = 2f)
        } else {
            // Subtle speaker vents bottom corner
            for (i in 0..4) {
                val sx = w * 0.44f + i * 14f
                drawLine(Color.Black.d(0.45f), Offset(sx, h - 28f), Offset(sx + 5f, h - 14f), strokeWidth = 3f)
            }
        }
    }
}

@Composable
fun BezelMiniPreview(
    system: ConsoleSystem,
    style: SystemBezelStyle,
    customPath: String = "",
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val ctx = LocalContext.current
    val theme = bezelThemeFor(system)

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF060810)),
    ) {
        val wPx = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(80)
        val hPx = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(45)

        val previewBitmap = remember(wPx, hPx, system, style, customPath) {
            val bmp = ImageBitmap(wPx, hPx, ImageBitmapConfig.Argb8888)
            val canvas = ComposeCanvas(bmp)
            val scope = CanvasDrawScope()
            scope.draw(density, layoutDirection, canvas, Size(wPx.toFloat(), hPx.toFloat())) {
                val rect = Rect(wPx * 0.21f, hPx * 0.08f, wPx * 0.79f, hPx * 0.92f)
                if (style == SystemBezelStyle.NONE) {
                    drawRect(Color(0xFF0A0D16), size = size)
                } else {
                    val previewBmp = if (style == SystemBezelStyle.CUSTOM) {
                        BezelRepository.loadScaledBitmap(customPath, wPx, hPx)
                            ?: BezelRepository.loadStudioBezelBitmap(ctx, SystemBezelStyle.HARDWARE_ART.key, false, wPx, hPx)
                    } else {
                        BezelRepository.loadStudioBezelBitmap(ctx, style.key, false, wPx, hPx)
                    }
                    val hole = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(4f, 4f))) }
                    clipPath(hole, ClipOp.Difference) {
                        if (previewBmp != null) {
                            drawStudioImageBezelFrame(previewBmp, wPx, hPx, rect, 1f)
                        } else {
                            drawProceduralBezelArtwork(size.width, size.height, rect, system, if (style == SystemBezelStyle.CUSTOM) SystemBezelStyle.HARDWARE_ART else style, 1f)
                        }
                    }
                    drawBezelInnerFrame(rect, theme, 1f)
                }
                // Mini LCD sample frame inside cutout
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                )
            }
            bmp
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(previewBitmap)
        }
        Text(
            text = stringResource(theme.chipCodeRes),
            color = Color.White.copy(alpha = 0.75f),
            fontFamily = WatermelonMono,
            fontSize = 8.sp,
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

@Composable
fun BezelPickerDialog(
    initialSystem: ConsoleSystem,
    onDismiss: () -> Unit,
    onImportCustomPng: (ConsoleSystem) -> Unit,
) {
    val colors = watermelon
    var activeTab by remember { mutableStateOf(initialSystem) }
    val profile = GbcaPrefs.overlayStateFor(activeTab).value
    val activeStyle = SystemBezelStyle.fromKey(profile.bezelStyle)

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.bezel_picker_title),
        icon = Icons.Filled.Wallpaper,
        maxWidth = 560.dp,
        maxHeightFraction = 0.88f,
        fillHeight = true,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.bezel_auto_adapt_hint),
                color = colors.text2,
                fontSize = 11.5.sp,
            )

            // Per-system tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ConsoleSystem.entries.forEach { sys ->
                    val sel = sys == activeTab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (sel) colors.green else colors.surface2)
                            .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                            .clickable { activeTab = sys }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = sys.label,
                            color = if (sel) Color(0xFF05060A) else colors.text,
                            fontFamily = SpaceGrotesk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        )
                    }
                }
            }

            // Custom PNG Bezel Import + Opacity Dimming Slider
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable { onImportCustomPng(activeTab) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bezel_import_png),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                    )
                    Text(
                        text = stringResource(R.string.bezel_import_png_sub),
                        color = colors.text2,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.bezel_dimming_title), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("${profile.bezelDimmingPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = profile.bezelDimmingPercent.toFloat(),
                    onValueChange = { v ->
                        GbcaPrefs.updateOverlayProfile(activeTab) {
                            it.copy(bezelDimmingPercent = v.roundToInt().coerceIn(30, 100))
                        }
                    },
                    valueRange = 30f..100f,
                    colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                    modifier = Modifier.height(32.dp),
                )
            }

            // 2-column grid of per-system Bezel variants
            val rows = remember(profile.customBezelPath) {
                val base = SystemBezelStyle.entries.filter { it != SystemBezelStyle.CUSTOM || profile.customBezelPath.isNotBlank() }
                base.chunked(2)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { style ->
                            val selected = style == activeStyle
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) colors.greenDim else colors.surface2)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) colors.green else colors.line,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable {
                                        if (style != SystemBezelStyle.NONE) {
                                            GbcaPrefs.setConsoleSkinEnabled(false)
                                        }
                                        GbcaPrefs.updateOverlayProfile(activeTab) {
                                            it.copy(bezelStyle = style.key)
                                        }
                                    }
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    BezelMiniPreview(
                                        system = activeTab,
                                        style = style,
                                        customPath = profile.customBezelPath,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f),
                                    )
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(colors.green),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = stringResource(style.labelRes),
                                    color = if (selected) colors.green else colors.text,
                                    fontFamily = Manrope,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(style.descRes),
                                    color = colors.text2,
                                    fontSize = 10.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
