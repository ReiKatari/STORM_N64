package com.stormn64.emulator.ui.emulator.skin

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntSize
import com.stormn64.emulator.R
import com.stormn64.emulator.model.ConsoleSystem
import kotlin.math.roundToInt

object Skin3DRepository {
    val STYLES_3D: List<String> = listOf(
        "classic_3d",
        "pearl_white_3d",
        "cobalt_matte_3d",
        "obsidian_3d",
        "atomic_smoke_3d",
    )

    data class Skin3DCutout(
        val left: Float = 0.0597f,
        val top: Float = 0.1125f,
        val right: Float = 0.9403f,
        val bottom: Float = 0.41f,
    )

    data class Skin3DManifestEntry(
        val id: String,
        val platform: String,
        val style: String,
        val assetFile: String,
        val cutout: Skin3DCutout,
    )

    private val bitmapCache = object : android.util.LruCache<String, ImageBitmap>(14 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = (value.width * value.height * 4).coerceAtLeast(1)
    }

    @Volatile
    private var manifestCache: Map<String, Skin3DManifestEntry>? = null

    fun getManifestMap(context: Context): Map<String, Skin3DManifestEntry> {
        manifestCache?.let { return it }
        synchronized(this) {
            manifestCache?.let { return it }
            val parsed = runCatching {
                val raw = context.assets.open("skins3d/skins3d_manifest.json").bufferedReader().use { it.readText() }
                val root = org.json.JSONObject(raw)
                val arr = root.optJSONArray("skins") ?: return@runCatching emptyMap()
                val map = LinkedHashMap<String, Skin3DManifestEntry>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val platform = obj.optString("platform").trim().lowercase()
                    val style = obj.optString("style").trim().lowercase()
                    if (id.isEmpty() || platform.isEmpty() || style.isEmpty()) continue
                    val cuts = obj.optJSONArray("cutouts")
                    val c0 = if (cuts != null && cuts.length() > 0) cuts.optJSONObject(0) else null
                    val cutout = Skin3DCutout(
                        left = (c0?.optDouble("left", 0.0597) ?: 0.0597).toFloat().coerceIn(0.01f, 0.35f),
                        top = (c0?.optDouble("top", 0.1125) ?: 0.1125).toFloat().coerceIn(0.01f, 0.45f),
                        right = (c0?.optDouble("right", 0.9403) ?: 0.9403).toFloat().coerceIn(0.65f, 0.99f),
                        bottom = (c0?.optDouble("bottom", 0.41) ?: 0.41).toFloat().coerceIn(0.25f, 0.85f),
                    )
                    val assetFile = obj.optString("assetFile", "$platform/$style.webp").trim()
                    map["${platform}__${style}"] = Skin3DManifestEntry(id, platform, style, assetFile, cutout)
                }
                map.toMap()
            }.getOrDefault(emptyMap())
            manifestCache = parsed
            return parsed
        }
    }

    fun resolveStyleForSkin(skinId: N64SkinId): String? {
        val sys = skinId.system ?: return null
        if (skinId == N64SkinId.NONE) return null
        val sysSkins = N64SkinId.entries.filter { it.system == sys }
        val idx = sysSkins.indexOf(skinId).coerceAtLeast(0)
        return STYLES_3D[idx % STYLES_3D.size]
    }

    @StringRes
    fun labelResForStyle(styleKey: String?): Int = when (styleKey?.lowercase()) {
        "pearl_white_3d" -> R.string.skin_3d_pearl_white
        "cobalt_matte_3d" -> R.string.skin_3d_cobalt_matte
        "obsidian_3d" -> R.string.skin_3d_obsidian
        "atomic_smoke_3d" -> R.string.skin_3d_atomic_smoke
        else -> R.string.skin_3d_classic
    }

    @StringRes
    fun labelResForSkin(skinId: N64SkinId): Int =
        labelResForStyle(resolveStyleForSkin(skinId))

    fun getCutout(context: Context, system: ConsoleSystem, styleKey: String): Skin3DCutout {
        val key = "${system.name.lowercase()}__${styleKey.lowercase()}"
        return getManifestMap(context)[key]?.cutout ?: Skin3DCutout()
    }

    private fun cacheKey(system: ConsoleSystem, styleKey: String, maxW: Int, maxH: Int): String {
        val bucket = maxOf(maxW, maxH).coerceIn(256, 2400)
        return "${system.name.lowercase()}_${styleKey.lowercase()}_$bucket"
    }

    fun getCachedBitmap(system: ConsoleSystem, styleKey: String, maxW: Int, maxH: Int): ImageBitmap? =
        bitmapCache.get(cacheKey(system, styleKey, maxW, maxH))

    fun loadSkin3DBitmap(
        context: Context,
        system: ConsoleSystem,
        styleKey: String,
        maxW: Int,
        maxH: Int,
    ): ImageBitmap? {
        val sysKey = system.name.lowercase()
        val styleLower = styleKey.lowercase()
        val cKey = cacheKey(system, styleLower, maxW, maxH)
        bitmapCache.get(cKey)?.let { return it }

        val entry = getManifestMap(context)["${sysKey}__${styleLower}"]
        val candidates = listOfNotNull(
            "skins3d/$sysKey/$styleLower.webp",
            entry?.assetFile?.let { "skins3d/$it" },
        ).distinct()

        for (rel in candidates) {
            val bmp = runCatching {
                context.assets.open(rel).use { stream ->
                    val bytes = stream.readBytes()
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val targetMax = maxOf(maxW, maxH).coerceIn(256, 2400)
                    var sample = 1
                    while ((bounds.outWidth / sample) > targetMax || (bounds.outHeight / sample) > targetMax) {
                        sample *= 2
                    }
                    val opts = android.graphics.BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                    }
                    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
                }
            }.getOrNull()
            if (bmp != null) {
                bitmapCache.put(cKey, bmp)
                return bmp
            }
        }
        return null
    }
}

internal fun DrawScope.drawSkin3DWebpFrame(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    cutout: Skin3DRepository.Skin3DCutout,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val cutL = cutout.left.coerceIn(0.01f, 0.35f)
    val cutR = cutout.right.coerceIn(0.65f, 0.99f)
    val cutT = cutout.top.coerceIn(0.01f, 0.45f)
    val cutB = cutout.bottom.coerceIn(0.25f, 0.85f)

    val srcCutLeft = (bw * cutL).roundToInt().coerceIn(4, bw / 2 - 4)
    val srcCutRight = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 4)
    val srcCutTop = (bh * cutT).roundToInt().coerceIn(4, bh / 2)
    val srcCutBot = (bh * cutB).roundToInt().coerceIn(srcCutTop + 4, bh - 4)

    val dstTopH = screenRect.top.roundToInt().coerceIn(0, ch)
    val dstBotY = screenRect.bottom.roundToInt().coerceIn(dstTopH, ch)
    val dstBotH = (ch - dstBotY).coerceAtLeast(0)
    val dstLeftW = screenRect.left.roundToInt().coerceIn(0, cw)
    val dstRightX = screenRect.right.roundToInt().coerceIn(dstLeftW, cw)
    val dstRightW = (cw - dstRightX).coerceAtLeast(0)
    val midDstH = (dstBotY - dstTopH).coerceAtLeast(0)
    val midSrcH = (srcCutBot - srcCutTop).coerceAtLeast(1)

    drawRect(color = Color(0xFF06080E), size = Size(cw.toFloat(), ch.toFloat()))
    if (dstTopH > 0) {
        drawImage(
            image = bmp,
            srcOffset = androidx.compose.ui.unit.IntOffset.Zero,
            srcSize = IntSize(bw, srcCutTop),
            dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
            dstSize = IntSize(cw, dstTopH),
        )
    }
    if (dstBotH > 0) {
        drawImage(
            image = bmp,
            srcOffset = androidx.compose.ui.unit.IntOffset(0, srcCutBot),
            srcSize = IntSize(bw, (bh - srcCutBot).coerceAtLeast(1)),
            dstOffset = androidx.compose.ui.unit.IntOffset(0, dstBotY),
            dstSize = IntSize(cw, dstBotH),
        )
    }
    if (midDstH > 0 && dstLeftW > 0) {
        drawImage(
            image = bmp,
            srcOffset = androidx.compose.ui.unit.IntOffset(0, srcCutTop),
            srcSize = IntSize(srcCutLeft, midSrcH),
            dstOffset = androidx.compose.ui.unit.IntOffset(0, dstTopH),
            dstSize = IntSize(dstLeftW, midDstH),
        )
    }
    if (midDstH > 0 && dstRightW > 0) {
        drawImage(
            image = bmp,
            srcOffset = androidx.compose.ui.unit.IntOffset(srcCutRight, srcCutTop),
            srcSize = IntSize((bw - srcCutRight).coerceAtLeast(1), midSrcH),
            dstOffset = androidx.compose.ui.unit.IntOffset(dstRightX, dstTopH),
            dstSize = IntSize(dstRightW, midDstH),
        )
    }
}

