package com.stormn64.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.stormn64.emulator.R
import com.stormn64.emulator.model.ConsoleSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import com.stormn64.emulator.data.StormUserStorage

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
    data class BezelCutoutSpec(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val portraitLeft: Float,
        val portraitTop: Float,
        val portraitRight: Float,
        val portraitBottom: Float,
    )

    data class BezelManifestEntry(
        val id: String,
        val assetFile: String,
        val portraitAssetFile: String,
        val cutout: BezelCutoutSpec,
    )

    fun bezelsDir(context: Context): File = StormUserStorage.resolveSubdir(context, "bezels")

    internal class RefCountedBitmap(val bitmap: Bitmap) {
        private val refs = AtomicInteger(1)

        fun tryAcquire(): Boolean {
            while (true) {
                val cur = refs.get()
                if (cur <= 0 || bitmap.isRecycled) return false
                if (refs.compareAndSet(cur, cur + 1)) return true
            }
        }

        fun release() {
            if (refs.decrementAndGet() == 0 && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    internal class BitmapLease(
        val imageBitmap: ImageBitmap,
        private val entry: RefCountedBitmap,
    ) : AutoCloseable {
        @Volatile private var closed = false
        override fun close() {
            if (!closed) {
                closed = true
                entry.release()
            }
        }
    }

    private val studioCache = object : LruCache<String, RefCountedBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: RefCountedBitmap): Int = value.bitmap.allocationByteCount.coerceAtLeast(1)
        override fun entryRemoved(evicted: Boolean, key: String, oldValue: RefCountedBitmap, newValue: RefCountedBitmap?) {
            oldValue.release()
        }
    }

    private val customCache = object : LruCache<String, RefCountedBitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: RefCountedBitmap): Int = value.bitmap.allocationByteCount.coerceAtLeast(1)
        override fun entryRemoved(evicted: Boolean, key: String, oldValue: RefCountedBitmap, newValue: RefCountedBitmap?) {
            oldValue.release()
        }
    }

    @Volatile
    private var manifestCache: Map<String, BezelManifestEntry>? = null

    fun getManifestMap(context: Context): Map<String, BezelManifestEntry> {
        manifestCache?.let { return it }
        synchronized(this) {
            manifestCache?.let { return it }
            val parsed = runCatching {
                val raw = context.assets.open("bezels/bezel_manifest.json").bufferedReader().use { it.readText() }
                val root = JSONObject(raw)
                val arr = root.optJSONArray("bezels") ?: return@runCatching emptyMap()
                val map = LinkedHashMap<String, BezelManifestEntry>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isEmpty()) continue
                    val entry = BezelManifestEntry(
                        id = id,
                        assetFile = obj.optString("assetFile", "${id}.webp"),
                        portraitAssetFile = obj.optString("portraitAssetFile", "${id}_portrait.webp"),
                        cutout = BezelCutoutSpec(
                            left = obj.optDouble("cutoutLeft", obj.optDouble("screenLeft", 0.1719)).toFloat().coerceIn(0.02f, 0.45f),
                            top = obj.optDouble("cutoutTop", obj.optDouble("screenTop", 0.0625)).toFloat().coerceIn(0.0f, 0.30f),
                            right = obj.optDouble("cutoutRight", obj.optDouble("screenRight", 0.8281)).toFloat().coerceIn(0.55f, 0.98f),
                            bottom = obj.optDouble("cutoutBottom", obj.optDouble("screenBottom", 0.9375)).toFloat().coerceIn(0.70f, 1.0f),
                            portraitLeft = obj.optDouble("portraitCutoutLeft", obj.optDouble("portraitScreenLeft", 0.0593)).toFloat().coerceIn(0.01f, 0.30f),
                            portraitTop = obj.optDouble("portraitCutoutTop", obj.optDouble("portraitScreenTop", 0.17)).toFloat().coerceIn(0.02f, 0.45f),
                            portraitRight = obj.optDouble("portraitCutoutRight", obj.optDouble("portraitScreenRight", 0.9407)).toFloat().coerceIn(0.70f, 0.99f),
                            portraitBottom = obj.optDouble("portraitCutoutBottom", obj.optDouble("portraitScreenBottom", 0.4675)).toFloat().coerceIn(0.35f, 0.85f),
                        ),
                    )
                    map[id.lowercase()] = entry
                }
                map.toMap()
            }.getOrDefault(emptyMap())
            manifestCache = parsed
            return parsed
        }
    }

    fun getCutoutSpec(context: Context, styleKey: String, system: ConsoleSystem? = null): BezelCutoutSpec? {
        if (styleKey.isBlank() || styleKey == "none" || styleKey == "custom") return null
        val map = getManifestMap(context)
        if (system != null) {
            map["${system.name.lowercase()}__${styleKey.lowercase()}"]?.let { return it.cutout }
        }
        return map[styleKey.lowercase()]?.cutout
    }

    internal fun acquireStudioBezelLease(
        context: Context,
        system: ConsoleSystem,
        styleKey: String,
        isPortrait: Boolean,
        maxW: Int,
        maxH: Int,
    ): BitmapLease? {
        if (styleKey.isBlank() || styleKey == "none" || styleKey == "custom") return null
        val systemKey = system.name.lowercase()
        val manifest = getManifestMap(context)
        val entry = manifest["${systemKey}__${styleKey.lowercase()}"] ?: manifest[styleKey.lowercase()]
        val suffix = if (isPortrait) "_portrait.webp" else "_landscape.webp"
        val cacheKey = "${systemKey}_${styleKey}${suffix}_${maxW.coerceAtLeast(64)}x${maxH.coerceAtLeast(64)}"
        studioCache.get(cacheKey)?.let { existing ->
            if (existing.tryAcquire()) return BitmapLease(existing.bitmap.asImageBitmap(), existing)
        }

        val candidates = if (isPortrait) {
            listOfNotNull(
                "bezels/${systemKey}/${styleKey}_portrait.webp",
                "bezels/${systemKey}/${styleKey}.webp",
                entry?.portraitAssetFile?.let { "bezels/$it" },
                "bezels/${styleKey}_portrait.webp",
                entry?.assetFile?.let { "bezels/$it" },
                "bezels/${styleKey}.webp",
            ).distinct()
        } else {
            listOfNotNull(
                "bezels/${systemKey}/${styleKey}_landscape.webp",
                "bezels/${systemKey}/${styleKey}.webp",
                entry?.assetFile?.let { "bezels/$it" },
                "bezels/${styleKey}_landscape.webp",
                "bezels/${styleKey}.webp",
            ).distinct()
        }
        for (rel in candidates) {
            val bmp = runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open(rel).use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                val targetMax = maxOf(maxW, maxH).coerceIn(256, 2400)
                var sample = 1
                while ((bounds.outWidth / sample) > targetMax || (bounds.outHeight / sample) > targetMax) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.assets.open(rel).use { BitmapFactory.decodeStream(it, null, opts) }
            }.getOrNull()
            if (bmp != null) {
                val rc = RefCountedBitmap(bmp)
                if (rc.tryAcquire()) {
                    studioCache.put(cacheKey, rc)
                    return BitmapLease(bmp.asImageBitmap(), rc)
                }
                rc.release()
            }
        }
        return null
    }

    fun loadStudioBezelBitmap(
        context: Context,
        system: ConsoleSystem,
        styleKey: String,
        isPortrait: Boolean,
        maxW: Int,
        maxH: Int,
    ): ImageBitmap? = acquireStudioBezelLease(context, system, styleKey, isPortrait, maxW, maxH)?.imageBitmap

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
            customCache.evictAll()
            dst.absolutePath
        }.getOrNull()
    }

    internal fun acquireScaledLease(path: String, maxW: Int, maxH: Int): BitmapLease? {
        if (path.isBlank()) return null
        val f = File(path)
        if (!f.isFile) return null
        val key = "${f.absolutePath}_${f.lastModified()}_${maxW.coerceAtLeast(64)}x${maxH.coerceAtLeast(64)}"
        customCache.get(key)?.let { existing ->
            if (existing.tryAcquire()) return BitmapLease(existing.bitmap.asImageBitmap(), existing)
        }
        val bmp = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val targetMax = maxOf(maxW, maxH).coerceIn(256, 2048)
            var sample = 1
            while ((bounds.outWidth / sample) > targetMax || (bounds.outHeight / sample) > targetMax) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(f.absolutePath, opts)
        }.getOrNull() ?: return null
        val rc = RefCountedBitmap(bmp)
        if (rc.tryAcquire()) {
            customCache.put(key, rc)
            return BitmapLease(bmp.asImageBitmap(), rc)
        }
        rc.release()
        return null
    }

    fun loadScaledBitmap(path: String, maxW: Int, maxH: Int): ImageBitmap? =
        acquireScaledLease(path, maxW, maxH)?.imageBitmap
}

internal data class BezelSystemThemeColors(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val shellTint: Color,
    val stripeA: Color,
    val stripeB: Color,
)

internal fun bezelThemeFor(system: ConsoleSystem): BezelSystemThemeColors = when (system) {
    ConsoleSystem.N64 -> BezelSystemThemeColors(
        primary = Color(0xFF333642),
        secondary = Color(0xFF181A22),
        accent = Color(0xFF4F46E5),
        shellTint = Color(0xFF6366F1),
        stripeA = Color(0xFFE11D48),
        stripeB = Color(0xFF2563EB),
    )
    ConsoleSystem.N64DD -> BezelSystemThemeColors(
        primary = Color(0xFF2B2E38),
        secondary = Color(0xFF14161D),
        accent = Color(0xFFEF4444),
        shellTint = Color(0xFFDC2626),
        stripeA = Color(0xFFEF4444),
        stripeB = Color(0xFFFACC15),
    )
    ConsoleSystem.IQUE -> BezelSystemThemeColors(
        primary = Color(0xFF1E3A34),
        secondary = Color(0xFF0B1917),
        accent = Color(0xFF10B981),
        shellTint = Color(0xFF059669),
        stripeA = Color(0xFF10B981),
        stripeB = Color(0xFF38BDF8),
    )
    ConsoleSystem.ALECK64 -> BezelSystemThemeColors(
        primary = Color(0xFF7F1D1D),
        secondary = Color(0xFF1E1B24),
        accent = Color(0xFFF59E0B),
        shellTint = Color(0xFFD97706),
        stripeA = Color(0xFFF59E0B),
        stripeB = Color(0xFFDC2626),
    )
}

internal fun DrawScope.drawStudioImageBezelFrame(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    dim: Float,
    cutout: BezelRepository.BezelCutoutSpec? = null,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val isLandscape = cw >= ch
    if (isLandscape && bw >= bh) {
        drawRect(color = Color(0xFF06080E).copy(alpha = dim), size = Size(cw.toFloat(), ch.toFloat()))
        val cutL = (cutout?.left ?: 0.1719f).coerceIn(0.02f, 0.45f)
        val cutR = (cutout?.right ?: 0.8281f).coerceIn(0.55f, 0.98f)
        val cutT = (cutout?.top ?: 0.0625f).coerceIn(0.0f, 0.30f)
        val cutB = (cutout?.bottom ?: 0.9375f).coerceIn(0.70f, 1.0f)

        val srcCutLeft = (bw * cutL).roundToInt().coerceIn(8, bw / 2 - 4)
        val srcCutRight = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 8)
        val srcCutTop = (bh * cutT).roundToInt().coerceIn(0, bh / 2 - 4)
        val srcCutBot = (bh * cutB).roundToInt().coerceIn(bh / 2 + 4, bh)

        val dstLeftW = screenRect.left.roundToInt().coerceIn(0, cw)
        val dstRightX = screenRect.right.roundToInt().coerceIn(dstLeftW, cw)
        val dstRightW = (cw - dstRightX).coerceAtLeast(0)
        val dstTopH = screenRect.top.roundToInt().coerceIn(0, ch)
        val dstBotY = screenRect.bottom.roundToInt().coerceIn(dstTopH, ch)
        val dstBotH = (ch - dstBotY).coerceAtLeast(0)
        val midDstW = (dstRightX - dstLeftW).coerceAtLeast(0)
        val midSrcW = (srcCutRight - srcCutLeft).coerceAtLeast(1)

        if (dstLeftW > 0) drawImage(bmp, IntOffset.Zero, IntSize(srcCutLeft, bh), IntOffset.Zero, IntSize(dstLeftW, ch), alpha = dim)
        if (dstRightW > 0) drawImage(bmp, IntOffset(srcCutRight, 0), IntSize((bw - srcCutRight).coerceAtLeast(1), bh), IntOffset(dstRightX, 0), IntSize(dstRightW, ch), alpha = dim)
        if (midDstW > 0 && dstTopH > 0 && srcCutTop > 0) drawImage(bmp, IntOffset(srcCutLeft, 0), IntSize(midSrcW, srcCutTop), IntOffset(dstLeftW, 0), IntSize(midDstW, dstTopH), alpha = dim)
        if (midDstW > 0 && dstBotH > 0 && bh - srcCutBot > 0) drawImage(bmp, IntOffset(srcCutLeft, srcCutBot), IntSize(midSrcW, (bh - srcCutBot).coerceAtLeast(1)), IntOffset(dstLeftW, dstBotY), IntSize(midDstW, dstBotH), alpha = dim)
    } else if (!isLandscape && bh >= bw) {
        val cutL = (cutout?.portraitLeft ?: 0.0593f).coerceIn(0.01f, 0.30f)
        val cutR = (cutout?.portraitRight ?: 0.9407f).coerceIn(0.70f, 0.99f)
        val cutT = (cutout?.portraitTop ?: 0.17f).coerceIn(0.02f, 0.45f)
        val cutB = (cutout?.portraitBottom ?: 0.4675f).coerceIn(0.35f, 0.85f)

        val srcCutLeft = (bw * cutL).roundToInt().coerceIn(4, bw / 2 - 4)
        val srcCutRight = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 4)
        val srcCutTop = (bh * cutT).roundToInt().coerceIn(8, bh / 2)
        val srcCutBot = (bh * cutB).roundToInt().coerceIn(srcCutTop + 4, bh - 8)

        val dstTopH = screenRect.top.roundToInt().coerceIn(0, ch)
        val dstBotY = screenRect.bottom.roundToInt().coerceIn(dstTopH, ch)
        val dstBotH = (ch - dstBotY).coerceAtLeast(0)
        val dstLeftW = screenRect.left.roundToInt().coerceIn(0, cw)
        val dstRightX = screenRect.right.roundToInt().coerceIn(dstLeftW, cw)
        val dstRightW = (cw - dstRightX).coerceAtLeast(0)
        val midDstH = (dstBotY - dstTopH).coerceAtLeast(0)
        val midSrcH = (srcCutBot - srcCutTop).coerceAtLeast(1)

        if (dstTopH > 0) drawImage(bmp, IntOffset.Zero, IntSize(bw, srcCutTop), IntOffset.Zero, IntSize(cw, dstTopH), alpha = dim)
        if (dstBotH > 0) drawImage(bmp, IntOffset(0, srcCutBot), IntSize(bw, (bh - srcCutBot).coerceAtLeast(1)), IntOffset(0, dstBotY), IntSize(cw, dstBotH), alpha = dim)
        if (midDstH > 0 && dstLeftW > 0) drawImage(bmp, IntOffset(0, srcCutTop), IntSize(srcCutLeft, midSrcH), IntOffset(0, dstTopH), IntSize(dstLeftW, midDstH), alpha = dim)
        if (midDstH > 0 && dstRightW > 0) drawImage(bmp, IntOffset(srcCutRight, srcCutTop), IntSize((bw - srcCutRight).coerceAtLeast(1), midSrcH), IntOffset(dstRightX, dstTopH), IntSize(dstRightW, midDstH), alpha = dim)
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
        drawImage(image = bmp, srcOffset = IntOffset.Zero, srcSize = IntSize(bmp.width, bmp.height), dstOffset = IntOffset.Zero, dstSize = IntSize(cw, ch), alpha = dim)
    } else {
        val stripW = (bmp.width * 0.22f).roundToInt().coerceIn(32, bmp.width / 2)
        val topH = screenRect.top.roundToInt().coerceAtLeast(32)
        val botY = screenRect.bottom.roundToInt().coerceIn(topH, ch)
        val botH = (ch - botY).coerceAtLeast(32)

        drawRect(Color(0xFF0A0D16), size = Size(cw.toFloat(), ch.toFloat()), alpha = dim)
        drawImage(image = bmp, srcOffset = IntOffset.Zero, srcSize = IntSize(stripW, bmp.height), dstOffset = IntOffset.Zero, dstSize = IntSize(cw, topH), alpha = dim)
        drawImage(image = bmp, srcOffset = IntOffset(bmp.width - stripW, 0), srcSize = IntSize(stripW, bmp.height), dstOffset = IntOffset(0, botY), dstSize = IntSize(cw, botH), alpha = dim)
    }
}

internal fun DrawScope.drawBezelInnerFrame(
    screenRect: Rect,
    theme: BezelSystemThemeColors,
    dim: Float,
) {
    val rimPad = 6f
    val outer = Rect(
        left = (screenRect.left - rimPad).coerceAtLeast(0f),
        top = (screenRect.top - rimPad).coerceAtLeast(0f),
        right = (screenRect.right + rimPad).coerceAtMost(size.width),
        bottom = (screenRect.bottom + rimPad).coerceAtMost(size.height),
    )
    drawRoundRect(color = Color(0xFF07090F).copy(alpha = 0.94f * dim), topLeft = Offset(outer.left, outer.top), size = Size(outer.width, outer.height), cornerRadius = CornerRadius(9f, 9f), style = Stroke(width = 7f))
    drawRoundRect(color = theme.accent.copy(alpha = 0.35f * dim), topLeft = Offset(screenRect.left - 1f, screenRect.top - 1f), size = Size(screenRect.width + 2f, screenRect.height + 2f), cornerRadius = CornerRadius(5f, 5f), style = Stroke(width = 1.6f))
}

internal fun DrawScope.drawProceduralBezelArtwork(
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
    drawRect(brush = Brush.verticalGradient(listOf(bgTop.d(), bgBot.d())), size = Size(w, h))

    if (isLandscape) {
        val leftW = screenRect.left.coerceAtLeast(0f)
        val rightX = screenRect.right.coerceAtMost(w)
        val rightW = (w - rightX).coerceAtLeast(0f)
        if (leftW > 8f) {
            drawPillarDecor(Offset.Zero, Size(leftW, h), isLeft = true, theme = theme, style = style, dim = dim)
            drawRect(brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.d(0.70f)), startX = (leftW - 18f).coerceAtLeast(0f), endX = leftW), topLeft = Offset((leftW - 18f).coerceAtLeast(0f), 0f), size = Size(minOf(18f, leftW), h))
        }
        if (rightW > 8f) {
            drawPillarDecor(Offset(rightX, 0f), Size(rightW, h), isLeft = false, theme = theme, style = style, dim = dim)
            drawRect(brush = Brush.horizontalGradient(listOf(Color.Black.d(0.70f), Color.Transparent), startX = rightX, endX = (rightX + 18f).coerceAtMost(w)), topLeft = Offset(rightX, 0f), size = Size(minOf(18f, rightW), h))
        }
    } else {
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
            drawRect(brush = Brush.linearGradient(listOf(theme.shellTint.d(0.92f), theme.secondary.d(0.98f)), start = Offset(px, 0f), end = Offset(px + pw, ph)), topLeft = origin, size = area)
            val artCx = px + pw * (if (isLeft) 0.34f else 0.66f)
            val artCy = ph * 0.54f
            val cardW = pw * 0.85f
            val cardH = ph * 0.68f
            rotate(degrees = if (isLeft) -16f else 14f, pivot = Offset(artCx, artCy)) {
                drawRoundRect(brush = Brush.verticalGradient(listOf(theme.primary.d(0.95f), theme.shellTint.d(0.85f))), topLeft = Offset(artCx - cardW / 2f, artCy - cardH / 2f), size = Size(cardW, cardH), cornerRadius = CornerRadius(24f, 24f))
                drawRoundRect(color = Color.White.d(0.22f), topLeft = Offset(artCx - cardW / 2f, artCy - cardH / 2f), size = Size(cardW, cardH), cornerRadius = CornerRadius(24f, 24f), style = Stroke(width = 2.5f))
                if (isLeft) {
                    val dpadSz = minOf(cardW, cardH) * 0.36f
                    val dCy = artCy - cardH * 0.14f
                    drawRoundRect(color = Color(0xFF151822).d(), topLeft = Offset(artCx - dpadSz * 0.5f, dCy - dpadSz * 0.16f), size = Size(dpadSz, dpadSz * 0.32f), cornerRadius = CornerRadius(5f, 5f))
                    drawRoundRect(color = Color(0xFF151822).d(), topLeft = Offset(artCx - dpadSz * 0.16f, dCy - dpadSz * 0.5f), size = Size(dpadSz * 0.32f, dpadSz), cornerRadius = CornerRadius(5f, 5f))
                    val btnR = dpadSz * 0.24f
                    drawCircle(theme.accent.d(), radius = btnR, center = Offset(artCx + cardW * 0.14f, artCy + cardH * 0.16f))
                    drawCircle(theme.accent.d(), radius = btnR, center = Offset(artCx - cardW * 0.12f, artCy + cardH * 0.23f))
                } else {
                    for (i in 0..5) {
                        val ry = artCy - cardH * 0.32f + i * 16f
                        drawRoundRect(color = Color(0xFF0A0D14).d(0.75f), topLeft = Offset(artCx - cardW * 0.34f, ry), size = Size(cardW * 0.68f, 7f), cornerRadius = CornerRadius(3f, 3f))
                    }
                    drawCircle(Color(0xFF22C55E).d(), radius = 7f, center = Offset(artCx - cardW * 0.26f, artCy + cardH * 0.18f))
                    drawRoundRect(color = Color(0xFF0F172A).d(0.85f), topLeft = Offset(artCx - cardW * 0.32f, artCy + cardH * 0.04f), size = Size(cardW * 0.64f, cardH * 0.32f), cornerRadius = CornerRadius(12f, 12f))
                }
            }
            val stripW = (pw * 0.28f).coerceIn(22f, 54f)
            val stripX = if (isLeft) px + pw - stripW else px
            drawRect(brush = Brush.verticalGradient(listOf(Color(0xFFE5E7EB).d(0.95f), Color(0xFF9CA3AF).d(0.90f))), topLeft = Offset(stripX, 0f), size = Size(stripW, ph))
            val pillW = stripW * 0.56f
            val pillH = (ph * 0.36f).coerceIn(72f, 175f)
            drawRoundRect(color = theme.accent.d(0.96f), topLeft = Offset(stripX + (stripW - pillW) / 2f, ph * 0.14f), size = Size(pillW, pillH), cornerRadius = CornerRadius(pillW / 2f, pillW / 2f), style = Stroke(width = 3f))
            drawRoundRect(color = theme.stripeB.d(0.85f), topLeft = Offset(stripX + (stripW - pillW * 0.4f) / 2f, ph * 0.55f), size = Size(pillW * 0.4f, ph * 0.24f), cornerRadius = CornerRadius(4f, 4f))
        }
        SystemBezelStyle.CLASSIC_CARTRIDGE -> {
            var y = 0f
            while (y < ph) { drawLine(theme.accent.d(0.08f), Offset(px, y), Offset(px + pw, y), strokeWidth = 1f); y += 28f }
            val cartW = pw * 0.66f
            val cartH = cartW * 1.18f
            val cartX = px + (pw - cartW) / 2f
            val cartY = ph * 0.28f
            drawRoundRect(color = theme.primary.d(0.90f), topLeft = Offset(cartX, cartY), size = Size(cartW, cartH), cornerRadius = CornerRadius(12f, 12f))
            for (r in 0..3) drawRect(color = theme.secondary.d(0.55f), topLeft = Offset(cartX + 8f, cartY + 12f + r * 9f), size = Size(cartW - 16f, 4f))
            drawRoundRect(brush = Brush.linearGradient(listOf(theme.stripeA.d(), theme.stripeB.d())), topLeft = Offset(cartX + cartW * 0.12f, cartY + cartH * 0.34f), size = Size(cartW * 0.76f, cartH * 0.50f), cornerRadius = CornerRadius(8f, 8f))
        }
        SystemBezelStyle.SUPER_BORDER -> {
            drawRect(color = theme.shellTint.d(0.92f), topLeft = origin, size = area)
            val pad = pw * 0.14f
            drawRoundRect(color = theme.secondary.d(0.65f), topLeft = Offset(px + pad, ph * 0.08f), size = Size((pw - pad * 2f).coerceAtLeast(8f), ph * 0.84f), cornerRadius = CornerRadius(14f, 14f), style = Stroke(width = 3f))
            listOf(0.11f, 0.89f).forEach { yf -> drawCircle(theme.accent.d(0.7f), radius = 5f, center = Offset(px + pw * 0.5f, ph * yf)) }
        }
        SystemBezelStyle.CYBER_ARCADE -> {
            val beamX = if (isLeft) px + pw - 10f else px + 10f
            drawLine(theme.stripeA.d(0.95f), Offset(beamX, 0f), Offset(beamX, ph), strokeWidth = 5f)
            drawLine(theme.stripeB.d(0.85f), Offset(beamX + (if (isLeft) -14f else 14f), 0f), Offset(beamX + (if (isLeft) -14f else 14f), ph), strokeWidth = 2.5f)
            for (i in 0..8) {
                val yy = ph * (0.1f + i * 0.1f)
                drawLine(theme.accent.d(0.20f), Offset(px, yy), Offset(px + pw, yy + (if (isLeft) 28f else -28f)), strokeWidth = 1.5f)
            }
        }
        SystemBezelStyle.MUSEUM_DARK -> {
            for (i in 0..16) { val yy = ph * (i / 16f); drawLine(Color.White.d(0.03f), Offset(px, yy), Offset(px + pw, yy), strokeWidth = 1f) }
            val lineX = if (isLeft) px + pw - 16f else px + 16f
            drawLine(theme.accent.d(0.28f), Offset(lineX, ph * 0.15f), Offset(lineX, ph * 0.85f), strokeWidth = 2f)
        }
        SystemBezelStyle.RETRO_MAGAZINE -> {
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
    if (topH > 20f) {
        drawRect(brush = Brush.horizontalGradient(listOf(theme.secondary.d(), theme.shellTint.d(0.85f), theme.secondary.d())), topLeft = Offset.Zero, size = Size(w, topH))
        drawRect(brush = Brush.horizontalGradient(listOf(theme.stripeA.d(), theme.accent.d(), theme.stripeB.d())), topLeft = Offset(0f, (topH - 5f).coerceAtLeast(0f)), size = Size(w, 5f))
    }
    if (botH > 24f) {
        drawRect(brush = Brush.verticalGradient(listOf(theme.secondary.d(0.95f), Color(0xFF06080F).d())), topLeft = Offset(0f, botY), size = Size(w, botH))
        if (style == SystemBezelStyle.CYBER_ARCADE || style == SystemBezelStyle.RETRO_MAGAZINE) {
            drawLine(theme.accent.d(0.35f), Offset(0f, botY + 12f), Offset(w, botY + 12f), strokeWidth = 2f)
        } else {
            for (i in 0..4) {
                val sx = w * 0.44f + i * 14f
                drawLine(Color.Black.d(0.45f), Offset(sx, h - 28f), Offset(sx + 5f, h - 14f), strokeWidth = 3f)
            }
        }
    }
}
