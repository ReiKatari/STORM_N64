package com.stormn64.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.RectF
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

object Skin3DTouchAlignmentMapper {
    private const val DEFAULT_MANIFEST_ASSET = "skins3d/skins3d_manifest.json"

    private data class NormalizedRegion(
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
    )

    private data class ParsedSkinEntry(
        val id: String,
        val platform: String,
        val style: String,
        val assetFile: String,
        val portraitAssetFile: String,
        val landscapeAssetFile: String,
        val width: Float,
        val height: Float,
        val portraitWidth: Float,
        val portraitHeight: Float,
        val portraitRegions: Map<String, NormalizedRegion>,
        val landscapeRegions: Map<String, NormalizedRegion>,
    )

    private val manifestCache = ConcurrentHashMap<String, List<ParsedSkinEntry>>()

    fun clearCache() {
        manifestCache.clear()
    }

    fun resolveRegions(
        context: Context,
        skinAssetPathOrId: String?,
        isLandscape: Boolean,
        containerWidth: Float,
        containerHeight: Float,
        manifestAssetPath: String = DEFAULT_MANIFEST_ASSET,
    ): Map<String, RectF> {
        val rawQuery = skinAssetPathOrId?.trim().orEmpty()
        if (rawQuery.isEmpty() || containerWidth <= 1f || containerHeight <= 1f) return emptyMap()

        val entries = getOrLoadManifest(context, manifestAssetPath)
        if (entries.isEmpty()) return emptyMap()

        val entry = findMatchingEntry(entries, rawQuery) ?: return emptyMap()
        val regions = if (isLandscape && entry.landscapeRegions.isNotEmpty()) {
            entry.landscapeRegions
        } else if (!isLandscape && entry.portraitRegions.isNotEmpty()) {
            entry.portraitRegions
        } else {
            entry.landscapeRegions.ifEmpty { entry.portraitRegions }
        }
        if (regions.isEmpty()) return emptyMap()

        val imgW = if (isLandscape) entry.width else entry.portraitWidth
        val imgH = if (isLandscape) entry.height else entry.portraitHeight
        val fittedW: Float
        val fittedH: Float
        val offsetX: Float
        val offsetY: Float
        if (imgW > 0f && imgH > 0f) {
            val scale = minOf(containerWidth / imgW, containerHeight / imgH)
            fittedW = imgW * scale
            fittedH = imgH * scale
            offsetX = (containerWidth - fittedW) * 0.5f
            offsetY = (containerHeight - fittedH) * 0.5f
        } else {
            fittedW = containerWidth
            fittedH = containerHeight
            offsetX = 0f
            offsetY = 0f
        }

        val out = LinkedHashMap<String, RectF>(regions.size)
        for ((key, reg) in regions) {
            val left = offsetX + reg.x * fittedW
            val top = offsetY + reg.y * fittedH
            val right = left + reg.w * fittedW
            val bottom = top + reg.h * fittedH
            out[key] = RectF(left, top, right, bottom)
        }
        return out
    }

    private fun getOrLoadManifest(context: Context, manifestAssetPath: String): List<ParsedSkinEntry> {
        manifestCache[manifestAssetPath]?.let { return it }
        val loaded = runCatching {
            val raw = context.assets.open(manifestAssetPath).bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            val arr = root.optJSONArray("skins") ?: return@runCatching emptyList()
            val list = ArrayList<ParsedSkinEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val platform = obj.optString("platform").trim()
                val style = obj.optString("style").trim()
                val assetFile = obj.optString("assetFile").trim()
                val portraitAsset = obj.optString("portraitAssetFile", obj.optString("portraitFile", assetFile)).trim()
                val landscapeAsset = obj.optString("landscapeAssetFile", obj.optString("file", assetFile)).trim()
                val entry = ParsedSkinEntry(
                    id = id,
                    platform = platform,
                    style = style,
                    assetFile = assetFile,
                    portraitAssetFile = portraitAsset,
                    landscapeAssetFile = landscapeAsset,
                    width = obj.optDouble("width", 0.0).toFloat(),
                    height = obj.optDouble("height", 0.0).toFloat(),
                    portraitWidth = obj.optDouble("portraitWidth", 0.0).toFloat(),
                    portraitHeight = obj.optDouble("portraitHeight", 0.0).toFloat(),
                    portraitRegions = parseRegionMap(obj.optJSONObject("touchRegions")),
                    landscapeRegions = parseRegionMap(obj.optJSONObject("landscapeTouchRegions")),
                )
                list.add(entry)
            }
            list
        }.getOrDefault(emptyList())
        if (loaded.isNotEmpty()) {
            manifestCache[manifestAssetPath] = loaded
        }
        return loaded
    }

    private fun parseRegionMap(obj: JSONObject?): Map<String, NormalizedRegion> {
        if (obj == null) return emptyMap()
        val out = LinkedHashMap<String, NormalizedRegion>()
        val iter = obj.keys()
        while (iter.hasNext()) {
            val key = iter.next()
            val r = obj.optJSONObject(key) ?: continue
            val w = r.optDouble("w", 0.0).toFloat()
            val h = r.optDouble("h", 0.0).toFloat()
            if (w <= 0f || h <= 0f) continue
            out[key] = NormalizedRegion(
                x = r.optDouble("x", 0.0).toFloat(),
                y = r.optDouble("y", 0.0).toFloat(),
                w = w,
                h = h,
            )
        }
        return out
    }

    private fun findMatchingEntry(entries: List<ParsedSkinEntry>, rawQuery: String): ParsedSkinEntry? {
        val q = rawQuery.replace('\\', '/').removePrefix("skins3d/").lowercase()
        val qStem = q.removeSuffix(".webp").removeSuffix("_landscape")
        return entries.firstOrNull { e ->
            e.id.equals(q, ignoreCase = true) ||
                e.assetFile.equals(q, ignoreCase = true) ||
                e.portraitAssetFile.equals(q, ignoreCase = true) ||
                e.landscapeAssetFile.equals(q, ignoreCase = true) ||
                "${e.platform}/${e.style}".equals(qStem, ignoreCase = true) ||
                "${e.platform}__${e.style}".equals(qStem, ignoreCase = true)
        } ?: entries.firstOrNull { e ->
            e.style.equals(q, ignoreCase = true) || e.style.equals(qStem, ignoreCase = true)
        }
    }
}
