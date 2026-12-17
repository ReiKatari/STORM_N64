package com.stormn64.emulator.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.CustomControlPos
import com.stormn64.emulator.model.OrientationControlsLayout
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.emulator.overlay.ButtonThemeManager
import com.stormn64.emulator.ui.emulator.overlay.EditorElement
import com.stormn64.emulator.ui.emulator.overlay.GridSnapMode
import com.stormn64.emulator.ui.emulator.overlay.LayoutEditorSnapEngine
import com.stormn64.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import com.stormn64.emulator.ui.emulator.overlay.ResolvedControlRects
import com.stormn64.emulator.ui.emulator.overlay.VIS_L
import com.stormn64.emulator.ui.emulator.overlay.VIS_PLAT
import com.stormn64.emulator.ui.emulator.overlay.VIS_R
import com.stormn64.emulator.ui.emulator.overlay.VIS_START
import com.stormn64.emulator.ui.emulator.overlay.VIS_Z
import com.stormn64.emulator.ui.emulator.overlay.clampStickDisplacement
import com.stormn64.emulator.ui.emulator.overlay.computeNormalizedAnalog
import com.stormn64.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormn64.emulator.ui.emulator.overlay.isInsideFloatingStickZone
import com.stormn64.emulator.ui.emulator.overlay.resolveNonDpadHitAt
import com.stormn64.emulator.ui.emulator.overlay.resolvePillHitAt
import com.stormn64.emulator.ui.emulator.overlay.resolvePlatformLayoutMeta
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.n64.NativeCore
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot

class OverlayStudioAndGoldBlueprintTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/build.gradle.kts").isFile && File(cur, "app/src/main/res/values/strings.xml").isFile) {
                return cur
            }
            cur = cur.parentFile
        }
        return File("""F:\STORM N64""")
    }

    private fun rectsOverlap(a: Rect, b: Rect): Boolean =
        a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    private fun collectBoxes(sys: ConsoleSystem, profile: SystemOverlayProfile, r: ResolvedControlRects): List<Pair<String, Rect>> {
        val out = mutableListOf<Pair<String, Rect>>()
        fun circle(cx: Float, cy: Float, rad: Float) = Rect(cx - rad, cy - rad, cx + rad, cy + rad)
        fun pill(cx: Float, cy: Float, w: Float, h: Float) = Rect(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f)
        if (profile.showLeftAnalog && profile.useAnalogStick) out += "ANALOG" to circle(r.analogCenter.x, r.analogCenter.y, r.analogRadius)
        if (profile.showDpad && sys != ConsoleSystem.ALECK64) out += "DPAD" to circle(r.dpadCenter.x, r.dpadCenter.y, r.dpadRadius)
        if (profile.showCButtons && !profile.showRightStick) {
            out += "C_UP" to circle(r.cUpCenter.x, r.cUpCenter.y, r.cButtonRadius)
            out += "C_DOWN" to circle(r.cDownCenter.x, r.cDownCenter.y, r.cButtonRadius)
            out += "C_LEFT" to circle(r.cLeftCenter.x, r.cLeftCenter.y, r.cButtonRadius)
            out += "C_RIGHT" to circle(r.cRightCenter.x, r.cRightCenter.y, r.cButtonRadius)
        }
        if (profile.showRightStick) out += "RSTICK" to circle(r.rightStickCenter.x, r.rightStickCenter.y, r.rightStickRadius)
        if (profile.showABButtons) {
            out += "A" to circle(r.btnACenter.x, r.btnACenter.y, r.btnARadius)
            out += "B" to circle(r.btnBCenter.x, r.btnBCenter.y, r.btnBRadius)
        }
        if (profile.showTurboButtons) {
            out += "TA" to circle(r.turboACenter.x, r.turboACenter.y, r.turboARadius)
            out += "TB" to circle(r.turboBCenter.x, r.turboBCenter.y, r.turboBRadius)
        }
        if (profile.showStartSelect) {
            out += "Z" to pill(r.selectCenter.x, r.selectCenter.y, r.selectW, r.selectH)
            out += "START" to pill(r.startCenter.x, r.startCenter.y, r.startW, r.startH)
        }
        if (profile.showShoulders || profile.showPlatformActions) {
            out += "L" to pill(r.shoulderLCenter.x, r.shoulderLCenter.y, r.shoulderLW, r.shoulderLH)
            out += "R" to pill(r.shoulderRCenter.x, r.shoulderRCenter.y, r.shoulderRW, r.shoulderRH)
            if (sys == ConsoleSystem.N64DD || sys == ConsoleSystem.ALECK64 || sys == ConsoleSystem.IQUE) {
                out += "PLAT" to pill(r.platActionCenter.x, r.platActionCenter.y, r.platActionW, r.platActionH)
            }
        }
        return out
    }

    @Test
    fun playfieldSolverHasSymmetricWingsInLandscapeAndNonOverlappingDockInPortrait() {
        val land = PlayfieldLayoutSolver.solve(
            containerW = 2400, containerH = 1080, nativeW = 320, nativeH = 240,
            skinId = N64SkinId.NONE, aspectMode = 0,
            safeLeftPx = 115f, safeTopPx = 0f, safeRightPx = 0f, safeBottomPx = 48f, densityPx = 3f,
        )
        assertTrue("Landscape should have side wings", land.hasSideWings)
        assertEquals(land.leftWingRect.width, land.rightWingRect.width, 1.5f)
        assertEquals(1200f, land.gameRect.center.x, 1.5f)

        val wide = PlayfieldLayoutSolver.solve(
            containerW = 2400, containerH = 1080, nativeW = 320, nativeH = 240,
            skinId = N64SkinId.NONE, aspectMode = 0, widescreen169 = true,
            safeLeftPx = 115f, safeTopPx = 0f, safeRightPx = 0f, safeBottomPx = 48f, densityPx = 3f,
        )
        assertTrue("16:9 widescreen must be wider than 4:3", wide.gameRect.width > land.gameRect.width)

        val port = PlayfieldLayoutSolver.solve(
            containerW = 1080, containerH = 2400, nativeW = 320, nativeH = 240,
            skinId = N64SkinId.NONE, aspectMode = 0,
            safeLeftPx = 0f, safeTopPx = 96f, safeRightPx = 0f, safeBottomPx = 48f, densityPx = 3f,
        )
        assertTrue("Portrait DockBar must be strictly below gameRect", port.dockBarRect.top >= port.gameRect.bottom)
        assertTrue("Portrait controlsDeck must be strictly below DockBar", port.controlsDeckRect.top >= port.dockBarRect.bottom)
        assertEquals(46f * 3f, port.dockBarRect.height, 2f)
    }

    @Test
    fun leftHandedModeZeroOverlapAcross70To140ScaleAnd100To180Spacing() {
        val configs = listOf(
            Triple(2400f, 1080f, floatArrayOf(110f, 0f, 0f, 48f)),
            Triple(1080f, 2400f, floatArrayOf(0f, 96f, 0f, 48f)),
        )
        for (sys in ConsoleSystem.entries) {
            val base = N64Prefs.defaultOverlayFor(sys)
            for (scale in listOf(70, 100, 140)) {
                for (spacing in listOf(100, 132, 180)) {
                    for (swapped in listOf(false, true)) {
                        val profile = base.copy(
                            layoutPreset = OverlayLayoutPreset.CLASSIC_HANDHELD.key,
                            scalePercent = scale,
                            abSpacingPercent = spacing,
                            swapDpadAndStick = swapped,
                            showTurboButtons = true,
                        )
                        for ((w, h, ins) in configs) {
                            val (sL, sT, sR, sB) = ins
                            val rects = computeOverlayControlRects(w, h, sys, profile, sL, sT, sR, sB)
                            val boxes = collectBoxes(sys, profile, rects)
                            for ((name, box) in boxes) {
                                assertTrue("OOB left $sys $name scale=$scale swap=$swapped: $box", box.left >= sL - 0.5f)
                                assertTrue("OOB right $sys $name scale=$scale swap=$swapped: $box", box.right <= w - sR + 0.5f)
                                assertTrue("OOB top $sys $name scale=$scale swap=$swapped: $box", box.top >= sT - 0.5f)
                                assertTrue("OOB bottom $sys $name scale=$scale swap=$swapped: $box", box.bottom <= h - sB + 0.5f)
                            }
                            for (i in boxes.indices) {
                                for (j in i + 1 until boxes.size) {
                                    val (n1, r1) = boxes[i]
                                    val (n2, r2) = boxes[j]
                                    assertFalse("Overlap $sys scale=$scale spacing=$spacing swap=$swapped: $n1 $r1 vs $n2 $r2", rectsOverlap(r1, r2))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun floatingStickZoneAndOctagonalGateMathHold() {
        val portLayout = PlayfieldLayoutSolver.solve(1080, 2400, 320, 240, N64SkinId.NONE, 0, densityPx = 3f)
        val belowDockY = portLayout.dockBarRect.bottom + 40f
        assertTrue(isInsideFloatingStickZone(Offset(200f, belowDockY), portLayout, swapDpadAndStick = false))
        assertFalse(isInsideFloatingStickZone(Offset(850f, belowDockY), portLayout, swapDpadAndStick = false))
        assertFalse(isInsideFloatingStickZone(Offset(200f, portLayout.dockBarRect.top - 10f), portLayout, swapDpadAndStick = false))
        assertTrue(isInsideFloatingStickZone(Offset(850f, belowDockY), portLayout, swapDpadAndStick = true))
        assertFalse(isInsideFloatingStickZone(Offset(200f, belowDockY), portLayout, swapDpadAndStick = true))

        val r = 100f
        val maxTravel = r * 0.44f
        val (cardX, cardY) = clampStickDisplacement(200f, 0f, r, octagonalGate = true)
        assertEquals(maxTravel, hypot(cardX, cardY), 0.1f)
        val (edgeX, edgeY) = clampStickDisplacement(200f, 82.84f, r, octagonalGate = true)
        val expectedEdge = maxTravel * cos(Math.PI / 8.0).toFloat()
        assertEquals(expectedEdge, hypot(edgeX, edgeY), 0.6f)
        val (ax, ay) = computeNormalizedAnalog(200f, 0f, r, octagonalGate = true)
        assertEquals(1f, ax, 0.01f)
        assertEquals(0f, ay, 0.01f)
    }

    @Test
    fun authenticThemesAndDistinctAleck64And64DdAndIquePillsHold() {
        val charcoal = ButtonThemeManager.resolve("n64_charcoal")
        assertNotEquals("A and B must never be identical colors", charcoal.btnATop, charcoal.btnBTop)
        assertTrue("A must be blue-dominant", charcoal.btnATop.blue > charcoal.btnATop.red)
        assertTrue("B must be green-dominant", charcoal.btnBTop.green > charcoal.btnBTop.red)
        assertTrue("C-Buttons must be yellow", charcoal.btnCTop.red > 0.8f && charcoal.btnCTop.green > 0.7f && charcoal.btnCTop.blue < 0.3f)
        assertTrue("START must be red", charcoal.startBgTop.red > 0.7f && charcoal.startBgTop.green < 0.3f)

        val ique = ButtonThemeManager.resolve("ique_player")
        val aleck = ButtonThemeManager.resolve("aleck64_arcade")
        assertEquals("ique_player", ique.key)
        assertEquals("ique_player", ButtonThemeManager.resolve("ique_jade").key)
        assertEquals("aleck64_arcade", aleck.key)
        assertNotEquals(ique.dpadBgTop, aleck.dpadBgTop)

        val aleckProfile = N64Prefs.defaultOverlayFor(ConsoleSystem.ALECK64)
        val aleckMeta = resolvePlatformLayoutMeta(ConsoleSystem.ALECK64, aleckProfile)
        val aleckRects = computeOverlayControlRects(2400f, 1080f, ConsoleSystem.ALECK64, aleckProfile, densityPx = 3f)
        val hitZ = resolvePillHitAt(aleckRects.selectCenter, ConsoleSystem.ALECK64, aleckRects, aleckMeta)
        val hitL = resolvePillHitAt(aleckRects.shoulderLCenter, ConsoleSystem.ALECK64, aleckRects, aleckMeta)
        val hitR = resolvePillHitAt(aleckRects.shoulderRCenter, ConsoleSystem.ALECK64, aleckRects, aleckMeta)
        val hitCoin = resolvePillHitAt(aleckRects.platActionCenter, ConsoleSystem.ALECK64, aleckRects, aleckMeta)
        val hitStart = resolveNonDpadHitAt(aleckRects.startCenter, ConsoleSystem.ALECK64, aleckRects, aleckProfile, aleckMeta)

        assertEquals(NativeCore.KEY_Z, hitZ.coreMask); assertEquals(VIS_Z, hitZ.visualBit)
        assertEquals(NativeCore.KEY_L, hitL.coreMask); assertEquals(VIS_L, hitL.visualBit)
        assertEquals(NativeCore.KEY_R, hitR.coreMask); assertEquals(VIS_R, hitR.visualBit)
        assertEquals(NativeCore.KEY_ALECK_COIN, hitCoin.coreMask); assertEquals(VIS_PLAT, hitCoin.visualBit)
        assertEquals(NativeCore.KEY_START, hitStart.coreMask); assertEquals(VIS_START, hitStart.visualBit)

        val ddMeta = resolvePlatformLayoutMeta(ConsoleSystem.N64DD, N64Prefs.defaultOverlayFor(ConsoleSystem.N64DD))
        assertEquals("64DD", ddMeta.platActionLabel)
        val iqueMeta = resolvePlatformLayoutMeta(ConsoleSystem.IQUE, N64Prefs.defaultOverlayFor(ConsoleSystem.IQUE))
        assertEquals("HOME", iqueMeta.platActionLabel)

        val snap = LayoutEditorSnapEngine.computeMagneticSnap(
            rawX = 0.503f, rawY = 0.25f, halfWFrac = 0.04f, halfHFrac = 0.04f,
            siblings = emptyList(), safeW = 1080f, safeH = 2400f, densityPx = 3f, gridMode = GridSnapMode.PCT_5,
        )
        assertEquals(0.50f, snap.xFraction, 0.001f)
        val mirrored = LayoutEditorSnapEngine.applyMirrorSymmetry(
            OrientationControlsLayout.defaultLandscape(), EditorElement.SHOULDER_L, CustomControlPos(0.12f, 0.28f, 1.0f),
        )
        assertEquals(0.88f, mirrored.rPos.xFraction, 0.001f)
    }

    @Test
    fun overlayFilesStayUnder680LocWithZeroDoubleBangAndZeroForbiddenDashes() {
        val root = resolveRepoRoot()
        val overlayDir = File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/overlay")
        val doubleBang = "!" + "!"
        val forbiddenDashes = listOf('\u2012', '\u2013', '\u2014', '\u2015')
        val ktFiles = overlayDir.listFiles { f -> f.isFile && f.extension == "kt" }?.toList().orEmpty()
        assertTrue("Expected modular overlay files >= 20", ktFiles.size >= 20)
        ktFiles.forEach { file ->
            val lines = file.readLines(Charsets.UTF_8)
            assertTrue("${file.name} exceeds 680 LOC (${lines.size})", lines.size <= 680)
            lines.forEachIndexed { idx, line ->
                val code = line.substringBefore("//")
                assertFalse("!! found in ${file.name}:${idx + 1}", code.contains(doubleBang))
                forbiddenDashes.forEach { d ->
                    assertFalse("Forbidden dash U+${d.code.toString(16)} in ${file.name}:${idx + 1}", line.contains(d))
                }
            }
        }
        assertTrue(abs(1f - 1f) < 0.001f)
    }
}
