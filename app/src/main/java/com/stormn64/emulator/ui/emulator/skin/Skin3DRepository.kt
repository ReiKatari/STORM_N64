package com.stormn64.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.stormn64.emulator.R
import com.stormn64.emulator.model.ConsoleSystem
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

object Skin3DRepository {
    private const val CACHE_BYTES = 16 * 1024 * 1024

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
        val portraitAssetFile: String,
        val landscapeAssetFile: String,
        val cutout: Skin3DCutout,
        val landscapeCutout: Skin3DCutout,
    )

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

    private val bitmapCache = object : android.util.LruCache<String, RefCountedBitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: RefCountedBitmap): Int =
            value.bitmap.allocationByteCount.coerceAtLeast(1)

        override fun entryRemoved(
            evicted: Boolean,
            key: String,
            oldValue: RefCountedBitmap,
            newValue: RefCountedBitmap?,
        ) {
            oldValue.release()
        }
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
                    val cutsP = obj.optJSONArray("cutouts")
                    val cP = if (cutsP != null && cutsP.length() > 0) cutsP.optJSONObject(0) else null
                    val cutout = Skin3DCutout(
                        left = (cP?.optDouble("left", obj.optDouble("portraitCutoutLeft", 0.0597))
                            ?: obj.optDouble("portraitCutoutLeft", 0.0597)).toFloat().coerceIn(0.01f, 0.45f),
                        top = (cP?.optDouble("top", obj.optDouble("portraitCutoutTop", 0.1125))
                            ?: obj.optDouble("portraitCutoutTop", 0.1125)).toFloat().coerceIn(0.01f, 0.45f),
                        right = (cP?.optDouble("right", obj.optDouble("portraitCutoutRight", 0.9403))
                            ?: obj.optDouble("portraitCutoutRight", 0.9403)).toFloat().coerceIn(0.55f, 0.99f),
                        bottom = (cP?.optDouble("bottom", obj.optDouble("portraitCutoutBottom", 0.41))
                            ?: obj.optDouble("portraitCutoutBottom", 0.41)).toFloat().coerceIn(0.25f, 0.95f),
                    )
                    val cutsL = obj.optJSONArray("landscapeCutouts")
                    val cL = if (cutsL != null && cutsL.length() > 0) cutsL.optJSONObject(0) else null
                    val landscapeCutout = Skin3DCutout(
                        left = (cL?.optDouble("left", obj.optDouble("cutoutLeft", 0.185))
                            ?: obj.optDouble("cutoutLeft", 0.185)).toFloat().coerceIn(0.01f, 0.45f),
                        top = (cL?.optDouble("top", obj.optDouble("cutoutTop", 0.08))
                            ?: obj.optDouble("cutoutTop", 0.08)).toFloat().coerceIn(0.01f, 0.45f),
                        right = (cL?.optDouble("right", obj.optDouble("cutoutRight", 0.815))
                            ?: obj.optDouble("cutoutRight", 0.815)).toFloat().coerceIn(0.55f, 0.99f),
                        bottom = (cL?.optDouble("bottom", obj.optDouble("cutoutBottom", 0.92))
                            ?: obj.optDouble("cutoutBottom", 0.92)).toFloat().coerceIn(0.25f, 0.98f),
                    )
                    val assetFile = obj.optString("assetFile", "$platform/$style.webp").trim()
                    val portraitAsset = obj.optString(
                        "portraitAssetFile",
                        obj.optString("portraitFile", assetFile),
                    ).trim()
                    val landscapeAsset = obj.optString(
                        "landscapeAssetFile",
                        obj.optString("file", "${platform}/${style}_landscape.webp"),
                    ).trim()
                    map["${platform}__${style}"] = Skin3DManifestEntry(
                        id = id,
                        platform = platform,
                        style = style,
                        assetFile = assetFile,
                        portraitAssetFile = portraitAsset,
                        landscapeAssetFile = landscapeAsset,
                        cutout = cutout,
                        landscapeCutout = landscapeCutout,
                    )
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

    fun getCutout(
        context: Context,
        system: ConsoleSystem,
        styleKey: String,
        isLandscape: Boolean = false,
    ): Skin3DCutout {
        val key = "${system.name.lowercase()}__${styleKey.lowercase()}"
        val entry = getManifestMap(context)[key]
        return if (entry != null) {
            if (isLandscape) entry.landscapeCutout else entry.cutout
        } else {
            if (isLandscape) Skin3DCutout(0.185f, 0.08f, 0.815f, 0.92f) else Skin3DCutout()
        }
    }

    private fun cacheKey(
        system: ConsoleSystem,
        styleKey: String,
        maxW: Int,
        maxH: Int,
        isLandscape: Boolean,
    ): String {
        val bucket = maxOf(maxW, maxH).coerceIn(256, 2400)
        val orient = if (isLandscape) "L" else "P"
        return "${system.name.lowercase()}_${styleKey.lowercase()}_${orient}_$bucket"
    }

    fun getCachedBitmap(
        system: ConsoleSystem,
        styleKey: String,
        maxW: Int,
        maxH: Int,
        isLandscape: Boolean = false,
    ): ImageBitmap? {
        val entry = bitmapCache.get(cacheKey(system, styleKey, maxW, maxH, isLandscape)) ?: return null
        return if (!entry.bitmap.isRecycled) entry.bitmap.asImageBitmap() else null
    }

    internal fun acquireSkin3DBitmapLease(
        context: Context,
        system: ConsoleSystem,
        styleKey: String,
        maxW: Int,
        maxH: Int,
        isLandscape: Boolean = false,
    ): BitmapLease? {
        val sysKey = system.name.lowercase()
        val styleLower = styleKey.lowercase()
        val cKey = cacheKey(system, styleLower, maxW, maxH, isLandscape)
        bitmapCache.get(cKey)?.let { existing ->
            if (existing.tryAcquire()) return BitmapLease(existing.bitmap.asImageBitmap(), existing)
        }

        val entry = getManifestMap(context)["${sysKey}__${styleLower}"]
        val candidates = if (isLandscape) {
            listOfNotNull(
                entry?.landscapeAssetFile?.takeIf { it.isNotBlank() }?.let { "skins3d/$it" },
                "skins3d/$sysKey/${styleLower}_landscape.webp",
                entry?.portraitAssetFile?.takeIf { it.isNotBlank() }?.let { "skins3d/$it" },
                "skins3d/$sysKey/$styleLower.webp",
            ).distinct()
        } else {
            listOfNotNull(
                entry?.portraitAssetFile?.takeIf { it.isNotBlank() }?.let { "skins3d/$it" },
                "skins3d/$sysKey/$styleLower.webp",
                entry?.assetFile?.takeIf { it.isNotBlank() }?.let { "skins3d/$it" },
            ).distinct()
        }

        for (rel in candidates) {
            val bmp = runCatching {
                val targetMax = maxOf(maxW, maxH).coerceIn(256, 2400)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open(rel).use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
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
                    bitmapCache.put(cKey, rc)
                    return BitmapLease(bmp.asImageBitmap(), rc)
                }
                rc.release()
            }
        }
        return null
    }

    fun loadSkin3DBitmap(
        context: Context,
        system: ConsoleSystem,
        styleKey: String,
        maxW: Int,
        maxH: Int,
        isLandscape: Boolean = false,
    ): ImageBitmap? = acquireSkin3DBitmapLease(context, system, styleKey, maxW, maxH, isLandscape)?.imageBitmap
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
    val cutL = cutout.left.coerceIn(0.01f, 0.45f)
    val cutR = cutout.right.coerceIn(0.55f, 0.99f)
    val cutT = cutout.top.coerceIn(0.01f, 0.45f)
    val cutB = cutout.bottom.coerceIn(0.25f, 0.98f)

    val srcCutLeft = (bw * cutL).roundToInt().coerceIn(4, bw / 2 - 4)
    val srcCutRight = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 4)
    val srcCutTop = (bh * cutT).roundToInt().coerceIn(4, bh / 2 - 2)
    val srcCutBot = (bh * cutB).roundToInt().coerceIn(srcCutTop + 4, bh - 4)

    val dstTopH = screenRect.top.roundToInt().coerceIn(0, ch)
    val dstBotY = screenRect.bottom.roundToInt().coerceIn(dstTopH, ch)
    val dstBotH = (ch - dstBotY).coerceAtLeast(0)
    val dstLeftW = screenRect.left.roundToInt().coerceIn(0, cw)
    val dstRightX = screenRect.right.roundToInt().coerceIn(dstLeftW, cw)
    val dstRightW = (cw - dstRightX).coerceAtLeast(0)
    val midDstH = (dstBotY - dstTopH).coerceAtLeast(0)
    val midSrcH = (srcCutBot - srcCutTop).coerceAtLeast(1)
    val midDstW = (dstRightX - dstLeftW).coerceAtLeast(0)
    val midSrcW = (srcCutRight - srcCutLeft).coerceAtLeast(1)

    drawRect(color = Color(0xFF06080E), size = Size(cw.toFloat(), ch.toFloat()))
    if (dstLeftW > 0 && dstTopH > 0) {
        drawImage(bmp, IntOffset.Zero, IntSize(srcCutLeft, srcCutTop), IntOffset.Zero, IntSize(dstLeftW, dstTopH))
    }
    if (midDstW > 0 && dstTopH > 0) {
        drawImage(bmp, IntOffset(srcCutLeft, 0), IntSize(midSrcW, srcCutTop), IntOffset(dstLeftW, 0), IntSize(midDstW, dstTopH))
    }
    if (dstRightW > 0 && dstTopH > 0) {
        drawImage(bmp, IntOffset(srcCutRight, 0), IntSize((bw - srcCutRight).coerceAtLeast(1), srcCutTop), IntOffset(dstRightX, 0), IntSize(dstRightW, dstTopH))
    }
    if (dstLeftW > 0 && midDstH > 0) {
        drawImage(bmp, IntOffset(0, srcCutTop), IntSize(srcCutLeft, midSrcH), IntOffset(0, dstTopH), IntSize(dstLeftW, midDstH))
    }
    if (dstRightW > 0 && midDstH > 0) {
        drawImage(bmp, IntOffset(srcCutRight, srcCutTop), IntSize((bw - srcCutRight).coerceAtLeast(1), midSrcH), IntOffset(dstRightX, dstTopH), IntSize(dstRightW, midDstH))
    }
    if (dstLeftW > 0 && dstBotH > 0) {
        drawImage(bmp, IntOffset(0, srcCutBot), IntSize(srcCutLeft, (bh - srcCutBot).coerceAtLeast(1)), IntOffset(0, dstBotY), IntSize(dstLeftW, dstBotH))
    }
    if (midDstW > 0 && dstBotH > 0) {
        drawImage(bmp, IntOffset(srcCutLeft, srcCutBot), IntSize(midSrcW, (bh - srcCutBot).coerceAtLeast(1)), IntOffset(dstLeftW, dstBotY), IntSize(midDstW, dstBotH))
    }
    if (dstRightW > 0 && dstBotH > 0) {
        drawImage(bmp, IntOffset(srcCutRight, srcCutBot), IntSize((bw - srcCutRight).coerceAtLeast(1), (bh - srcCutBot).coerceAtLeast(1)), IntOffset(dstRightX, dstBotY), IntSize(dstRightW, dstBotH))
    }
}

