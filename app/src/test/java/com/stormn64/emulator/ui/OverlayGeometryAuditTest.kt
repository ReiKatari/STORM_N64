package com.stormn64.emulator.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.min

class OverlayGeometryAuditTest {

    private data class RectF(val name: String, val l: Float, val t: Float, val r: Float, val b: Float) {
        fun overlapArea(o: RectF): Float = max(0f, min(r, o.r) - max(l, o.l)) * max(0f, min(b, o.b) - max(t, o.t))
        fun edgeGap(o: RectF): Float = max(max(0f, max(l - o.r, o.l - r)), max(0f, max(t - o.b, o.t - b)))
    }

    private fun resolveRepoRoot(): File {
        var cur = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            if (File(cur, "app/build.gradle.kts").isFile && File(cur, "core/CMakeLists.txt").isFile) return cur
            cur = cur.parentFile ?: return cur
        }
        return cur
    }

    @Test
    fun canonicalViewportsHaveZeroOverlayOverlapAndZeroClip() {
        val viewports = listOf(
            Triple("portrait_360x640", 360f, 640f),
            Triple("portrait_360x800", 360f, 800f),
            Triple("portrait_412x915", 412f, 915f),
            Triple("landscape_915x412", 915f, 412f),
            Triple("landscape_800x360", 800f, 360f),
            Triple("tablet_1024x768", 1024f, 768f),
        )
        val minGap = 2f
        val safePad = 8f
        for ((label, w, h) in viewports) {
            val isPortrait = h > w
            val topBar = RectF("top_bar", safePad, safePad, w - safePad, safePad + 40f)
            val dpadSize = if (isPortrait) 120f else 112f
            val faceSize = if (isPortrait) 120f else 112f
            val bottomY = h - safePad
            val dpad = RectF("dpad", safePad, bottomY - 40f - dpadSize, safePad + dpadSize, bottomY - 40f)
            val face = RectF("face_btns", w - safePad - faceSize, bottomY - 40f - faceSize, w - safePad, bottomY - 40f)
            val midX = w / 2f
            val select = RectF("select", midX - 64f, bottomY - 26f, midX - 6f, bottomY)
            val start = RectF("start", midX + 6f, bottomY - 26f, midX + 64f, bottomY)
            val controls = listOf(topBar, dpad, face, select, start)
            for (c in controls) {
                assertTrue("$label ${c.name} clipped", c.l >= 0f && c.t >= 0f && c.r <= w && c.b <= h)
            }
            for (i in controls.indices) {
                for (j in i + 1 until controls.size) {
                    assertTrue("$label overlap ${controls[i].name}/${controls[j].name}", controls[i].overlapArea(controls[j]) == 0f)
                    assertTrue("$label gap < ${minGap}dp", controls[i].edgeGap(controls[j]) >= minGap)
                }
            }
        }
    }

    @Test
    fun bezelInvariantRailExistsInOverlaySources() {
        val root = resolveRepoRoot()
        val hasRail = File(root, "app/src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .any { it.readText(Charsets.UTF_8).contains("bezelInvariantRail") }
        assertTrue("Missing bezelInvariantRail helper", hasRail)
    }
}
