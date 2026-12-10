package com.stormn64.emulator.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.stormn64.emulator.R
import com.stormn64.emulator.data.GbcaPrefs
import com.stormn64.emulator.data.RetroArchShaderPreset
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import com.stormn64.emulator.utils.DirectoryPickerContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.stormgames.n64.NativeCore
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ShaderGalleryCategory(@StringRes val labelRes: Int, val key: String) {
    ALL(R.string.shader_cat_all, "all"),
    BUILTIN(R.string.shader_cat_builtin, "builtin"),
    FEATURED(R.string.shader_cat_featured, "featured"),
    HANDHELD(R.string.shader_cat_handheld_short, "handheld"),
    CRT(R.string.shader_cat_crt_short, "crt"),
    PIXEL(R.string.shader_cat_pixel_short, "pixel"),
    UPSCALE(R.string.shader_cat_upscale_short, "upscale"),
    ANALOG(R.string.shader_cat_analog_short, "analog"),
    CUSTOM(R.string.shader_cat_custom_short, "custom"),
}

enum class ShaderPreviewMode(@StringRes val labelRes: Int) {
    SPLIT(R.string.shader_preview_split),
    AFTER(R.string.shader_preview_mode_after),
    BEFORE(R.string.shader_preview_mode_before),
}

data class BuiltinDisplayFilterDef(
    val mode: Int,
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val category: ShaderGalleryCategory,
    val featured: Boolean = false,
)

val BUILTIN_DISPLAY_FILTERS = listOf(
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_RGB_SUBPIXEL,
        titleRes = R.string.filter_rgb_subpixel,
        descRes = R.string.filter_rgb_subpixel_desc,
        category = ShaderGalleryCategory.HANDHELD,
        featured = true,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_LCD_GRID,
        titleRes = R.string.filter_lcd_grid,
        descRes = R.string.filter_lcd_grid_desc,
        category = ShaderGalleryCategory.HANDHELD,
        featured = true,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_SHARP_BILINEAR,
        titleRes = R.string.filter_sharp_bilinear,
        descRes = R.string.filter_sharp_bilinear_desc,
        category = ShaderGalleryCategory.PIXEL,
        featured = true,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_CRT_SCANLINES,
        titleRes = R.string.filter_crt_scanlines,
        descRes = R.string.filter_crt_scanlines_desc,
        category = ShaderGalleryCategory.CRT,
        featured = true,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_XBRZ_LITE,
        titleRes = R.string.filter_xbrz_lite,
        descRes = R.string.filter_xbrz_lite_desc,
        category = ShaderGalleryCategory.UPSCALE,
        featured = true,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_NEAREST,
        titleRes = R.string.filter_nearest,
        descRes = R.string.filter_nearest_desc,
        category = ShaderGalleryCategory.PIXEL,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_BILINEAR,
        titleRes = R.string.filter_bilinear,
        descRes = R.string.filter_bilinear_desc,
        category = ShaderGalleryCategory.PIXEL,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_FSR1,
        titleRes = R.string.filter_fsr1,
        descRes = R.string.filter_fsr1_desc,
        category = ShaderGalleryCategory.UPSCALE,
    ),
    BuiltinDisplayFilterDef(
        mode = NativeCore.FILTER_FSR3,
        titleRes = R.string.filter_fsr3,
        descRes = R.string.filter_fsr3_desc,
        category = ShaderGalleryCategory.UPSCALE,
    ),
)

private sealed interface GalleryEntry {
    val stableKey: String

    data class BuiltinFilter(val def: BuiltinDisplayFilterDef) : GalleryEntry {
        override val stableKey: String = "builtin_${def.mode}"
    }

    data class SlangpPreset(val preset: RetroArchShaderPreset) : GalleryEntry {
        override val stableKey: String = "slangp_${preset.id}_${preset.path}"
    }
}

private fun presetMatchesCategory(preset: RetroArchShaderPreset, cat: ShaderGalleryCategory): Boolean {
    if (cat == ShaderGalleryCategory.ALL) return true
    if (cat == ShaderGalleryCategory.BUILTIN) return false
    if (cat == ShaderGalleryCategory.FEATURED) return preset.featured
    if (cat == ShaderGalleryCategory.CUSTOM) return !preset.isBuiltIn || preset.category.equals("custom", ignoreCase = true)
    val c = preset.category.lowercase()
    return when (cat) {
        ShaderGalleryCategory.HANDHELD -> c.contains("handheld") || c.contains("lcd")
        ShaderGalleryCategory.CRT -> c.contains("crt")
        ShaderGalleryCategory.PIXEL -> c.contains("pixel") || c.contains("sharp")
        ShaderGalleryCategory.UPSCALE -> c.contains("upscale") || c.contains("fsr") || c.contains("aa")
        ShaderGalleryCategory.ANALOG -> c.contains("analog") || c.contains("color") || c.contains("fx")
        else -> true
    }
}

private enum class PreviewEffectKind {
    NEAREST,
    BILINEAR,
    SHARP_BILINEAR,
    LCD_GRID,
    RGB_SUBPIXEL,
    CRT_SCANLINES,
    XBRZ_SMOOTH,
    FSR_SHARP,
    DMG_OLIVE,
    POCKET_GRAY,
    VIBRANT_AGS,
}

private fun resolvePreviewEffect(filterMode: Int, slangpPath: String): PreviewEffectKind {
    if (slangpPath.isNotBlank()) {
        val name = slangpPath.substringAfterLast('/').substringAfterLast('\\').lowercase()
        return when {
            name.contains("dmg") -> PreviewEffectKind.DMG_OLIVE
            name.contains("pocket") || name.contains("grayscale") -> PreviewEffectKind.POCKET_GRAY
            name.contains("ags101") || name.contains("vibrant") || name.contains("gbc-color") -> PreviewEffectKind.VIBRANT_AGS
            name.contains("lcd") || name.contains("dot") -> PreviewEffectKind.LCD_GRID
            name.contains("crt") -> PreviewEffectKind.CRT_SCANLINES
            name.contains("xbrz") || name.contains("sabr") -> PreviewEffectKind.XBRZ_SMOOTH
            name.contains("fsr") -> PreviewEffectKind.FSR_SHARP
            name.contains("sharp") || name.contains("pixellate") -> PreviewEffectKind.SHARP_BILINEAR
            else -> PreviewEffectKind.RGB_SUBPIXEL
        }
    }
    return when (filterMode) {
        NativeCore.FILTER_NEAREST -> PreviewEffectKind.NEAREST
        NativeCore.FILTER_BILINEAR -> PreviewEffectKind.BILINEAR
        NativeCore.FILTER_LCD_GRID -> PreviewEffectKind.LCD_GRID
        NativeCore.FILTER_RGB_SUBPIXEL -> PreviewEffectKind.RGB_SUBPIXEL
        NativeCore.FILTER_XBRZ_LITE -> PreviewEffectKind.XBRZ_SMOOTH
        NativeCore.FILTER_CRT_SCANLINES -> PreviewEffectKind.CRT_SCANLINES
        NativeCore.FILTER_SHARP_BILINEAR -> PreviewEffectKind.SHARP_BILINEAR
        NativeCore.FILTER_FSR1, NativeCore.FILTER_FSR3 -> PreviewEffectKind.FSR_SHARP
        else -> PreviewEffectKind.NEAREST
    }
}

private fun buildGbaSampleBitmap(): Bitmap {
    val w = 120
    val h = 80
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val px = IntArray(w * h)
    for (y in 0 until h) {
        for (x in 0 until w) {
            val idx = y * w + x
            var r: Int
            var g: Int
            var b: Int
            when {
                y < 46 -> {
                    val t = y / 45f
                    r = (28 + t * 68).toInt()
                    g = (88 + t * 92).toInt()
                    b = (195 + t * 50).toInt()
                    // Distant mountain ridge silhouette
                    val ridge = 34 + (kotlin.math.sin(x * 0.14) * 5.0 + kotlin.math.cos(x * 0.07) * 4.0).toInt()
                    if (y >= ridge) {
                        r = 66
                        g = 76
                        b = 118
                    }
                }
                y < 52 -> {
                    r = 62
                    g = 186
                    b = 88
                }
                else -> {
                    val checker = ((x / 4) + (y / 4)) and 1
                    r = if (checker == 0) 44 else 38
                    g = if (checker == 0) 146 else 128
                    b = if (checker == 0) 64 else 54
                }
            }
            // Retro pixel sun / clouds
            val dxSun = x - 94
            val dySun = y - 16
            if (dxSun * dxSun + dySun * dySun <= 36) {
                r = 255
                g = 224
                b = 88
            }
            // Pixel castle tower on left
            if (x in 14..32 && y in 24..50) {
                val brick = ((x / 3) + (y / 3)) and 1
                r = if (brick == 0) 172 else 148
                g = if (brick == 0) 176 else 152
                b = if (brick == 0) 196 else 174
                if (y == 24 && (x % 4 < 2)) {
                    r = 42; g = 92; b = 184
                }
                if (x in 21..25 && y in 39..50) {
                    r = 92; g = 52; b = 30
                }
            }
            // Hero character sprite (cap, tunic, boots)
            if (x in 48..57 && y in 36..51) {
                r = 44; g = 188; b = 82
                if (y in 40..44 && x in 50..55) {
                    r = 252; g = 210; b = 164
                }
                if (y in 36..39) {
                    r = 36; g = 160; b = 68
                }
                if (y >= 49) {
                    r = 128; g = 74; b = 36
                }
            }
            // Golden coin pickup
            val dxCoin = x - 69
            val dyCoin = y - 42
            if (dxCoin * dxCoin + dyCoin * dyCoin <= 10) {
                r = 255; g = 208; b = 36
            }
            // Slime creature on right
            val dxSlime = x - 86
            val dySlime = y - 46
            if (dxSlime * dxSlime + dySlime * dySlime <= 20 && y <= 50) {
                r = 236; g = 62; b = 104
                if ((x == 84 || x == 88) && y == 45) {
                    r = 255; g = 255; b = 255
                }
            }
            // Crisp GBA HUD bar at bottom
            if (y in 60..76 && x in 6..113) {
                if (y == 60 || y == 76 || x == 6 || x == 113) {
                    r = 232; g = 240; b = 255
                } else {
                    r = 14; g = 20; b = 38
                    if (y in 65..70 && x in 14..52) {
                        r = 250; g = 68; b = 96
                    }
                    if (y in 65..70 && x in 60..104 && ((x - 60) % 4 != 3)) {
                        r = 64; g = 228; b = 255
                    }
                }
            }
            px[idx] = AndroidColor.argb(255, r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
        }
    }
    bmp.setPixels(px, 0, w, 0, 0, w, h)
    return bmp
}

private fun buildProcessedPreviewBitmap(source: Bitmap, effect: PreviewEffectKind): Bitmap {
    val sw = source.width.coerceAtLeast(1)
    val sh = source.height.coerceAtLeast(1)
    // Scale down large live frames first so pixel grid / CRT scanlines stay unmistakably crisp at 180.dp
    val normSrc = if (sw > 180 || sh > 120) {
        Bitmap.createScaledBitmap(source, 120, 80, false)
    } else {
        source
    }
    val nw = normSrc.width
    val nh = normSrc.height
    val srcPx = IntArray(nw * nh)
    normSrc.getPixels(srcPx, 0, nw, 0, 0, nw, nh)

    val scale = 3
    val dw = nw * scale
    val dh = nh * scale
    val out = IntArray(dw * dh)

    fun sampleNearest(fx: Float, fy: Float): Int {
        val ix = fx.toInt().coerceIn(0, nw - 1)
        val iy = fy.toInt().coerceIn(0, nh - 1)
        return srcPx[iy * nw + ix]
    }

    fun sampleBilinear(fx: Float, fy: Float, sharpness: Float): Int {
        val x0 = fx.toInt().coerceIn(0, nw - 1)
        val y0 = fy.toInt().coerceIn(0, nh - 1)
        val x1 = (x0 + 1).coerceAtMost(nw - 1)
        val y1 = (y0 + 1).coerceAtMost(nh - 1)
        var tx = (fx - x0).coerceIn(0f, 1f)
        var ty = (fy - y0).coerceIn(0f, 1f)
        if (sharpness > 1f) {
            tx = ((tx - 0.5f) * sharpness + 0.5f).coerceIn(0f, 1f)
            ty = ((ty - 0.5f) * sharpness + 0.5f).coerceIn(0f, 1f)
        }
        val c00 = srcPx[y0 * nw + x0]
        val c10 = srcPx[y0 * nw + x1]
        val c01 = srcPx[y1 * nw + x0]
        val c11 = srcPx[y1 * nw + x1]
        fun lerp(a: Int, b: Int, c: Int, d: Int): Int {
            val top = a + (b - a) * tx
            val bot = c + (d - c) * tx
            return (top + (bot - top) * ty).roundToInt().coerceIn(0, 255)
        }
        val r = lerp(AndroidColor.red(c00), AndroidColor.red(c10), AndroidColor.red(c01), AndroidColor.red(c11))
        val g = lerp(AndroidColor.green(c00), AndroidColor.green(c10), AndroidColor.green(c01), AndroidColor.green(c11))
        val b = lerp(AndroidColor.blue(c00), AndroidColor.blue(c10), AndroidColor.blue(c01), AndroidColor.blue(c11))
        return AndroidColor.argb(255, r, g, b)
    }

    fun lumaDiff(c1: Int, c2: Int): Int {
        val dr = abs(AndroidColor.red(c1) - AndroidColor.red(c2))
        val dg = abs(AndroidColor.green(c1) - AndroidColor.green(c2))
        val db = abs(AndroidColor.blue(c1) - AndroidColor.blue(c2))
        return dr + dg + db
    }

    for (dy in 0 until dh) {
        val sxBase = dy / scale
        val sySub = dy % scale
        val fy = (dy + 0.5f) / scale - 0.5f
        for (dx in 0 until dw) {
            val sx = dx / scale
            val sxSub = dx % scale
            val fx = (dx + 0.5f) / scale - 0.5f

            val base = when (effect) {
                PreviewEffectKind.BILINEAR -> sampleBilinear(fx, fy, 1f)
                PreviewEffectKind.SHARP_BILINEAR -> sampleBilinear(fx, fy, 2.8f)
                PreviewEffectKind.XBRZ_SMOOTH -> {
                    val center = srcPx[sxBase * nw + sx]
                    val left = srcPx[sxBase * nw + max(0, sx - 1)]
                    val right = srcPx[sxBase * nw + min(nw - 1, sx + 1)]
                    val up = srcPx[max(0, sxBase - 1) * nw + sx]
                    val down = srcPx[min(nh - 1, sxBase + 1) * nw + sx]
                    if (lumaDiff(left, up) < 40 && lumaDiff(center, left) > 65 && sxSub == 0 && sySub == 0) {
                        left
                    } else if (lumaDiff(right, down) < 40 && lumaDiff(center, right) > 65 && sxSub == scale - 1 && sySub == scale - 1) {
                        right
                    } else {
                        sampleBilinear(fx, fy, 2.2f)
                    }
                }
                else -> sampleNearest(sx.toFloat(), sxBase.toFloat())
            }

            var r = AndroidColor.red(base)
            var g = AndroidColor.green(base)
            var b = AndroidColor.blue(base)

            when (effect) {
                PreviewEffectKind.LCD_GRID -> {
                    val seam = (sxSub == scale - 1 || sySub == scale - 1)
                    val mult = if (seam) 0.58f else 1.06f
                    r = (r * mult).roundToInt()
                    g = (g * mult).roundToInt()
                    b = (b * mult).roundToInt()
                }
                PreviewEffectKind.RGB_SUBPIXEL -> {
                    val vGain = if (sySub == scale - 1) 0.72f else 1.08f
                    when (sxSub) {
                        0 -> {
                            r = (r * 1.18f * vGain).roundToInt()
                            g = (g * 0.72f * vGain).roundToInt()
                            b = (b * 0.72f * vGain).roundToInt()
                        }
                        1 -> {
                            r = (r * 0.72f * vGain).roundToInt()
                            g = (g * 1.18f * vGain).roundToInt()
                            b = (b * 0.72f * vGain).roundToInt()
                        }
                        else -> {
                            r = (r * 0.72f * vGain).roundToInt()
                            g = (g * 0.72f * vGain).roundToInt()
                            b = (b * 1.18f * vGain).roundToInt()
                        }
                    }
                }
                PreviewEffectKind.CRT_SCANLINES -> {
                    val scan = when (sySub) {
                        0 -> 1.12f
                        1 -> 0.96f
                        else -> 0.42f
                    }
                    val nx = (dx / dw.toFloat() - 0.5f) * 2f
                    val ny = (dy / dh.toFloat() - 0.5f) * 2f
                    val vig = (1f - 0.22f * (nx * nx + ny * ny)).coerceIn(0.6f, 1f)
                    r = (r * scan * vig * 1.04f).roundToInt()
                    g = (g * scan * vig).roundToInt()
                    b = (b * scan * vig * 0.96f).roundToInt()
                }
                PreviewEffectKind.FSR_SHARP -> {
                    val c = srcPx[sxBase * nw + sx]
                    val l = srcPx[sxBase * nw + max(0, sx - 1)]
                    val rNb = srcPx[sxBase * nw + min(nw - 1, sx + 1)]
                    val dr = (AndroidColor.red(c) * 2 - AndroidColor.red(l) - AndroidColor.red(rNb)) * 0.25f
                    val dg = (AndroidColor.green(c) * 2 - AndroidColor.green(l) - AndroidColor.green(rNb)) * 0.25f
                    val db = (AndroidColor.blue(c) * 2 - AndroidColor.blue(l) - AndroidColor.blue(rNb)) * 0.25f
                    val smooth = sampleBilinear(fx, fy, 2.4f)
                    r = (AndroidColor.red(smooth) + dr).roundToInt()
                    g = (AndroidColor.green(smooth) + dg).roundToInt()
                    b = (AndroidColor.blue(smooth) + db).roundToInt()
                }
                PreviewEffectKind.DMG_OLIVE -> {
                    val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                    val seam = if (sxSub == scale - 1 || sySub == scale - 1) 0.85f else 1f
                    r = ((15 + lum * 140) * seam).roundToInt()
                    g = ((56 + lum * 132) * seam).roundToInt()
                    b = ((15 + lum * 45) * seam).roundToInt()
                }
                PreviewEffectKind.POCKET_GRAY -> {
                    val lum = (0.299f * r + 0.587f * g + 0.114f * b)
                    val seam = if (sxSub == scale - 1 || sySub == scale - 1) 0.84f else 1f
                    r = (lum * 0.95f * seam).roundToInt()
                    g = (lum * 0.98f * seam).roundToInt()
                    b = (lum * 0.92f * seam).roundToInt()
                }
                PreviewEffectKind.VIBRANT_AGS -> {
                    val lum = 0.299f * r + 0.587f * g + 0.114f * b
                    val seam = if (sxSub == scale - 1 || sySub == scale - 1) 0.88f else 1.04f
                    r = ((lum + (r - lum) * 1.28f) * seam).roundToInt()
                    g = ((lum + (g - lum) * 1.24f) * seam).roundToInt()
                    b = ((lum + (b - lum) * 1.22f) * seam).roundToInt()
                }
                else -> Unit
            }

            out[dy * dw + dx] = AndroidColor.argb(255, r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
        }
    }
    return Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888).apply {
        setPixels(out, 0, dw, 0, 0, dw, dh)
    }
}

@Composable
fun ShaderBeforeAfterPreviewCard(
    filterMode: Int,
    slangpPath: String,
    activeLabel: String,
    liveFrameBitmap: Bitmap? = null,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    var previewMode by remember { mutableStateOf(ShaderPreviewMode.SPLIT) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }

    val sourceBitmap = remember(liveFrameBitmap) {
        if (liveFrameBitmap != null && !liveFrameBitmap.isRecycled) liveFrameBitmap else buildGbaSampleBitmap()
    }
    val effect = remember(filterMode, slangpPath) { resolvePreviewEffect(filterMode, slangpPath) }

    var beforeImg by remember(sourceBitmap) { mutableStateOf<ImageBitmap?>(null) }
    var afterImg by remember(sourceBitmap, effect) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(sourceBitmap, effect) {
        val (origBmp, procBmp) = withContext(Dispatchers.Default) {
            sourceBitmap.asImageBitmap() to buildProcessedPreviewBitmap(sourceBitmap, effect).asImageBitmap()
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
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = activeLabel,
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ShaderPreviewMode.entries.forEach { mode ->
                    val selected = previewMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (selected) colors.greenDim else colors.surface2)
                            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(7.dp))
                            .clickable { previewMode = mode }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(mode.labelRes),
                            color = if (selected) colors.green else colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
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
                    ShaderPreviewMode.BEFORE -> {
                        if (orig != null) {
                            drawImage(
                                image = orig,
                                dstOffset = IntOffset.Zero,
                                dstSize = dstSize,
                                filterQuality = FilterQuality.None,
                            )
                        }
                    }
                    ShaderPreviewMode.AFTER -> {
                        if (proc != null) {
                            drawImage(
                                image = proc,
                                dstOffset = IntOffset.Zero,
                                dstSize = dstSize,
                                filterQuality = if (effect == PreviewEffectKind.NEAREST) FilterQuality.None else FilterQuality.Low,
                            )
                        }
                    }
                    ShaderPreviewMode.SPLIT -> {
                        val splitX = size.width * splitFraction
                        if (orig != null) {
                            clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                                drawImage(
                                    image = orig,
                                    dstOffset = IntOffset.Zero,
                                    dstSize = dstSize,
                                    filterQuality = FilterQuality.None,
                                )
                            }
                        }
                        if (proc != null) {
                            clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                                drawImage(
                                    image = proc,
                                    dstOffset = IntOffset.Zero,
                                    dstSize = dstSize,
                                    filterQuality = if (effect == PreviewEffectKind.NEAREST) FilterQuality.None else FilterQuality.Low,
                                )
                            }
                        }
                        drawLine(
                            color = colors.green,
                            start = Offset(splitX, 0f),
                            end = Offset(splitX, size.height),
                            strokeWidth = 3f,
                        )
                        drawCircle(
                            color = colors.surface,
                            radius = 16f,
                            center = Offset(splitX, size.height * 0.5f),
                        )
                        drawCircle(
                            color = colors.green,
                            radius = 16f,
                            center = Offset(splitX, size.height * 0.5f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f),
                        )
                    }
                }
            }

            if (previewMode != ShaderPreviewMode.AFTER) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.shader_preview_original),
                        color = Color.White,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (previewMode != ShaderPreviewMode.BEFORE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, colors.green.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.shader_preview_after),
                        color = colors.green,
                        fontFamily = WatermelonMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun StormShaderGalleryInlineContent(
    stagedFilter: Int,
    stagedSlangpPath: String,
    isMaxPerformance: Boolean,
    liveFrameBitmap: Bitmap? = null,
    initialCategory: ShaderGalleryCategory = ShaderGalleryCategory.ALL,
    onSelectBuiltinFilter: (Int) -> Unit,
    onSelectSlangpPreset: (RetroArchShaderPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var searchQuery by remember { mutableStateOf("") }
    var refreshTick by remember { mutableIntStateOf(0) }
    var raPresets by remember { mutableStateOf<List<RetroArchShaderPreset>>(emptyList()) }

    LaunchedEffect(refreshTick) {
        raPresets = withContext(Dispatchers.IO) {
            ShaderRepository.listPresets(context)
        }
    }

    val fileImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val docName = runCatching { DocumentFile.fromSingleUri(context, uri)?.name }.getOrNull()
                val imported = ShaderRepository.importCustomShader(context, uri, docName)
                if (imported != null) {
                    refreshTick++
                    activeCategory = ShaderGalleryCategory.CUSTOM
                    onSelectSlangpPreset(imported)
                    Toast.makeText(context, context.getString(R.string.overlay_shader_added_fmt, imported.name), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.overlay_shader_import_fail), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val folderImportLauncher = rememberLauncherForActivityResult(DirectoryPickerContract()) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = ShaderRepository.importCustomShaderFolder(context, uri)
                if (imported.isNotEmpty()) {
                    refreshTick++
                    activeCategory = ShaderGalleryCategory.CUSTOM
                    onSelectSlangpPreset(imported.first())
                    Toast.makeText(context, context.getString(R.string.overlay_shader_added_fmt, "${imported.size} .slangp"), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.overlay_shader_import_fail), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val activeLabel = remember(stagedFilter, stagedSlangpPath, raPresets) {
        if (stagedSlangpPath.isNotBlank()) {
            raPresets.firstOrNull { it.path == stagedSlangpPath }?.displayName
                ?: stagedSlangpPath.substringAfterLast('/').substringAfterLast('\\')
        } else {
            val def = BUILTIN_DISPLAY_FILTERS.firstOrNull { it.mode == stagedFilter }
            if (def != null) context.getString(def.titleRes) else context.getString(R.string.filter_nearest)
        }
    }

    val queryLower = searchQuery.trim().lowercase()
    val filteredEntries = remember(activeCategory, queryLower, raPresets, isMaxPerformance) {
        val list = ArrayList<GalleryEntry>()
        for (def in BUILTIN_DISPLAY_FILTERS) {
            val catMatch = when (activeCategory) {
                ShaderGalleryCategory.ALL, ShaderGalleryCategory.BUILTIN -> true
                ShaderGalleryCategory.FEATURED -> def.featured
                else -> def.category == activeCategory
            }
            if (!catMatch) continue
            val name = context.getString(def.titleRes)
            val desc = context.getString(def.descRes)
            if (queryLower.isBlank() || name.lowercase().contains(queryLower) || desc.lowercase().contains(queryLower)) {
                list.add(GalleryEntry.BuiltinFilter(def))
            }
        }
        for (preset in raPresets) {
            if (preset.path.isBlank()) continue // Handled by built-in display filters
            if (!presetMatchesCategory(preset, activeCategory)) continue
            val name = preset.localizedName(context)
            val desc = if (preset.descriptionRes != 0) context.getString(preset.descriptionRes) else preset.description
            if (queryLower.isBlank() || name.lowercase().contains(queryLower) || desc.lowercase().contains(queryLower) || preset.id.lowercase().contains(queryLower)) {
                list.add(GalleryEntry.SlangpPreset(preset))
            }
        }
        list
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShaderBeforeAfterPreviewCard(
            filterMode = stagedFilter,
            slangpPath = stagedSlangpPath,
            activeLabel = activeLabel,
            liveFrameBitmap = liveFrameBitmap,
        )

        // Search box + Import File / Import Folder row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bg)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = colors.text3,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.shader_search_hint),
                            color = colors.text3,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.sp,
                        ),
                        cursorBrush = SolidColor(colors.green),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = colors.text3,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { searchQuery = "" },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .clickable { fileImportLauncher.launch(arrayOf("*/*")) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                    Text(
                        text = ".slangp",
                        color = colors.text,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                    .clickable { folderImportLauncher.launch(null) }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = colors.green, modifier = Modifier.size(15.dp))
                    Text(
                        text = stringResource(R.string.shader_import_folder),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }

        // Category chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ShaderGalleryCategory.entries.forEach { cat ->
                val selected = activeCategory == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(9.dp))
                        .clickable { activeCategory = cat }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = stringResource(cat.labelRes),
                        color = if (selected) colors.green else colors.text2,
                        fontFamily = SpaceGrotesk,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }

        // Shader & filter list
        if (filteredEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bg)
                    .border(1.dp, colors.line, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.shader_gallery_empty),
                    color = colors.text3,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filteredEntries, key = { it.stableKey }) { entry ->
                    when (entry) {
                        is GalleryEntry.BuiltinFilter -> {
                            val def = entry.def
                            val locked = def.mode == NativeCore.FILTER_FSR3 && isMaxPerformance
                            val selected = stagedSlangpPath.isBlank() && stagedFilter == def.mode
                            ShaderGalleryItemRow(
                                title = stringResource(def.titleRes),
                                subtitle = stringResource(def.descRes),
                                badge = stringResource(R.string.shader_cat_builtin),
                                selected = selected,
                                locked = locked,
                                onClick = {
                                    if (!locked) {
                                        onSelectBuiltinFilter(def.mode)
                                    }
                                },
                            )
                        }
                        is GalleryEntry.SlangpPreset -> {
                            val p = entry.preset
                            val selected = stagedSlangpPath == p.path
                            val badgeText = if (p.isBuiltIn) ".slangp" else stringResource(R.string.shader_cat_custom_short)
                            ShaderGalleryItemRow(
                                title = p.localizedName(),
                                subtitle = p.localizedDescription(),
                                badge = badgeText,
                                selected = selected,
                                locked = false,
                                onClick = { onSelectSlangpPreset(p) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShaderGalleryItemRow(
    title: String,
    subtitle: String,
    badge: String,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
) {
    val colors = watermelon
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.greenDim else colors.surface2)
            .border(1.dp, if (selected) colors.green else colors.line, RoundedCornerShape(12.dp))
            .clickable(enabled = !locked, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    color = when {
                        locked -> colors.text3
                        selected -> colors.green
                        else -> colors.text
                    },
                    fontFamily = SpaceGrotesk,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(colors.bg)
                        .border(1.dp, colors.line, RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = badge,
                        color = colors.text3,
                        fontFamily = WatermelonMono,
                        fontSize = 9.sp,
                    )
                }
            }
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.text2,
                    fontFamily = SpaceGrotesk,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        when {
            locked -> Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.text3, modifier = Modifier.size(16.dp))
            selected -> Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(colors.green),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
fun StormShaderGalleryDialog(
    initialSystem: ConsoleSystem = ConsoleSystem.N64,
    showSystemTabs: Boolean = false,
    initialCategory: ShaderGalleryCategory = ShaderGalleryCategory.ALL,
    liveFrameBitmap: Bitmap? = null,
    onApplied: ((ConsoleSystem, Int, String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current

    var activeSystem by remember(initialSystem) { mutableStateOf(initialSystem) }
    val coreCfg = GbcaPrefs.coreConfigState.value
    val isMaxPerf = GbcaPrefs.getEffectiveOptimizationProfile() == NativeCore.OPT_PERFORMANCE ||
        coreCfg.optimizationProfile == NativeCore.OPT_PERFORMANCE

    val initialProfile = remember(activeSystem) { GbcaPrefs.getOverlayProfile(activeSystem) }
    var stagedFilter by remember(activeSystem) {
        mutableIntStateOf(
            if (initialProfile.retroArchShaderPath.isBlank()) coreCfg.videoFilter else initialProfile.shaderOverlay,
        )
    }
    var stagedSlangpPath by remember(activeSystem) { mutableStateOf(initialProfile.retroArchShaderPath) }

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.shader_gallery_title),
        subtitle = activeSystem.label,
        icon = Icons.Filled.AutoFixHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showSystemTabs) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConsoleSystem.entries.forEach { sys ->
                        val sel = activeSystem == sys
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (sel) colors.greenDim else colors.surface2)
                                .border(1.dp, if (sel) colors.green else colors.line, RoundedCornerShape(9.dp))
                                .clickable { activeSystem = sys }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = sys.label,
                                color = if (sel) colors.green else colors.text2,
                                fontFamily = SpaceGrotesk,
                                fontSize = 11.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f, fill = false)) {
                StormShaderGalleryInlineContent(
                    stagedFilter = stagedFilter,
                    stagedSlangpPath = stagedSlangpPath,
                    isMaxPerformance = isMaxPerf,
                    liveFrameBitmap = liveFrameBitmap,
                    initialCategory = initialCategory,
                    onSelectBuiltinFilter = { mode ->
                        stagedFilter = mode
                        stagedSlangpPath = ""
                    },
                    onSelectSlangpPreset = { preset ->
                        stagedSlangpPath = preset.path
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.green)
                        .clickable {
                            GbcaPrefs.updateOverlayProfile(activeSystem) {
                                it.copy(
                                    shaderOverlay = stagedFilter,
                                    retroArchShaderPath = stagedSlangpPath,
                                )
                            }
                            if (stagedSlangpPath.isBlank()) {
                                GbcaPrefs.updateCoreConfig { it.copy(videoFilter = stagedFilter) }
                            }
                            val playable = ShaderRepository.resolvePlayableSlangpPath(context, stagedSlangpPath)
                            runCatching { NativeCore.nativeSetRetroArchShader(playable) }
                            onApplied?.invoke(activeSystem, stagedFilter, stagedSlangpPath)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.apply),
                        color = Color.Black,
                        fontFamily = SpaceGrotesk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
