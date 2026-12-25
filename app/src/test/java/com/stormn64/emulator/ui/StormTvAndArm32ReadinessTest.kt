package com.stormn64.emulator.ui

import android.content.res.Configuration
import androidx.compose.ui.geometry.Rect
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.StormAtomicFile
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.common.StormFolderPickerLogic
import com.stormn64.emulator.ui.common.StormPickerMode
import com.stormn64.emulator.ui.common.StormTvMode
import com.stormn64.emulator.ui.emulator.overlay.ResolvedControlRects
import com.stormn64.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormn64.emulator.ui.emulator.overlay.resolvePlatformLayoutMeta
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.math.abs

class StormTvAndArm32ReadinessTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/build.gradle.kts").isFile && File(cur, "app/src/main/AndroidManifest.xml").isFile) {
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
    fun tvModeDetectionAndFolderPickerLogicHold() {
        assertTrue(StormTvMode.evaluate(Configuration.UI_MODE_TYPE_TELEVISION, hasLeanback = false, hasTouchscreen = true))
        assertTrue(StormTvMode.evaluate(Configuration.UI_MODE_TYPE_NORMAL, hasLeanback = true, hasTouchscreen = true))
        assertTrue(StormTvMode.evaluate(Configuration.UI_MODE_TYPE_NORMAL, hasLeanback = false, hasTouchscreen = false))
        assertFalse(StormTvMode.evaluate(Configuration.UI_MODE_TYPE_NORMAL, hasLeanback = false, hasTouchscreen = true))

        val tmpDir = Files.createTempDirectory("storm_n64_picker_test").toFile()
        try {
            val subDir = File(tmpDir, "N64Games").apply { mkdirs() }
            File(tmpDir, "mario.z64").writeText("rom")
            File(tmpDir, "notes.txt").writeText("txt")
            File(tmpDir, ".hidden").writeText("hid")

            val foldersOnly = StormFolderPickerLogic.listDirectoryChildren(tmpDir, StormPickerMode.FOLDER)
            assertEquals(listOf("N64Games"), foldersOnly.map { it.name })

            val romFiles = StormFolderPickerLogic.listDirectoryChildren(tmpDir, StormPickerMode.FILE, setOf("z64", "n64"))
            assertEquals(listOf("N64Games", "mario.z64"), romFiles.map { it.name })

            assertEquals(tmpDir.canonicalPath, StormFolderPickerLogic.resolveParentDir(subDir)?.canonicalPath)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun authenticControllerGeometryAndZeroOverlapAcross70To140ScaleAndLeftHandedHold() {
        val n64P = computeOverlayControlRects(1080f, 2400f, ConsoleSystem.N64, N64Prefs.defaultOverlayFor(ConsoleSystem.N64))
        assertEquals("N64 START must be round (startW == startH)", n64P.startW, n64P.startH, 0.5f)
        assertEquals("N64 START must be dead center X", 540f, n64P.startCenter.x, 1.5f)
        assertEquals("N64 Analog must be dead center X", 540f, n64P.analogCenter.x, 1.5f)
        assertTrue("N64 START must be above Analog Stick", n64P.startCenter.y < n64P.analogCenter.y)
        assertTrue("N64 D-Pad must be higher than Analog Stick", n64P.dpadCenter.y < n64P.analogCenter.y)
        assertTrue("N64 B must be upper-left of A", n64P.btnBCenter.x < n64P.btnACenter.x && n64P.btnBCenter.y < n64P.btnACenter.y)
        assertTrue("N64 C-Cluster must sit upper-right of B", n64P.cButtonsCenter.x > n64P.btnBCenter.x && n64P.cButtonsCenter.y < n64P.btnACenter.y)

        val iqueP = computeOverlayControlRects(1080f, 2400f, ConsoleSystem.IQUE, N64Prefs.defaultOverlayFor(ConsoleSystem.IQUE))
        assertTrue("iQue Analog Stick must sit upper-left above D-Pad", iqueP.analogCenter.y < iqueP.dpadCenter.y)
        assertTrue("iQue D-Pad must sit directly below Analog Stick", abs(iqueP.analogCenter.x - iqueP.dpadCenter.x) < 2f)
        assertTrue("iQue HOME must sit above Round START", iqueP.platActionCenter.y < iqueP.startCenter.y)
        assertEquals("iQue START must be round", iqueP.startW, iqueP.startH, 0.5f)

        val aleckP = computeOverlayControlRects(1080f, 2400f, ConsoleSystem.ALECK64, N64Prefs.defaultOverlayFor(ConsoleSystem.ALECK64))
        val aleckMeta = resolvePlatformLayoutMeta(ConsoleSystem.ALECK64, N64Prefs.defaultOverlayFor(ConsoleSystem.ALECK64))
        assertTrue("Aleck 64 must be arcade system", aleckMeta.isArcadeSystem)
        assertTrue("Aleck 64 1P START must be horizontal arcade pill", aleckP.startW > aleckP.startH * 1.2f)
        assertTrue("Aleck 64 Row 1 C-Up must curve above C-Left", aleckP.cUpCenter.y < aleckP.cLeftCenter.y)
        assertTrue("Aleck 64 Row 2 B must sit below Row 1 C-Left", aleckP.btnBCenter.y > aleckP.cLeftCenter.y)
        assertTrue("Aleck 64 Row 2 A must curve slightly above B", aleckP.btnACenter.y < aleckP.btnBCenter.y)

        for (sys in ConsoleSystem.entries) {
            val base = N64Prefs.defaultOverlayFor(sys)
            for (scale in listOf(70, 100, 140)) {
                for (swapped in listOf(false, true)) {
                    val profile = base.copy(
                        layoutPreset = OverlayLayoutPreset.CLASSIC_HANDHELD.key,
                        scalePercent = scale,
                        swapDpadAndStick = swapped,
                    )
                    for ((w, h) in listOf(1080f to 2400f, 2400f to 1080f)) {
                        val rects = computeOverlayControlRects(w, h, sys, profile)
                        val boxes = collectBoxes(sys, profile, rects)
                        for (i in boxes.indices) {
                            for (j in i + 1 until boxes.size) {
                                assertFalse(
                                    "Overlap $sys ${w.toInt()}x${h.toInt()} scale=$scale swap=$swapped: ${boxes[i].first} vs ${boxes[j].first}",
                                    rectsOverlap(boxes[i].second, boxes[j].second),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun fpsCounterDefaultsOffOnAndroidAndWindows() {
        assertFalse("Android showFpsCounter must default to false", N64CoreConfig().showFpsCounter)
        val root = resolveRepoRoot()
        val winModels = File(root, "windows/src/models.rs").readText(Charsets.UTF_8)
        assertTrue("Windows skin3d_enabled must default to false", winModels.contains("skin3d_enabled: false"))
        assertTrue("Windows overlay_visible must default to false", winModels.contains("overlay_visible: false"))
    }

    @Test
    fun stormAtomicFileWriteAndCrc32VerificationHold() {
        val tmpDir = Files.createTempDirectory("storm_n64_atomic_test").toFile()
        try {
            val f = File(tmpDir, "slot0.raprog")
            val payload = "STORM_N64_ATOMIC_TEST_PAYLOAD".toByteArray(Charsets.UTF_8)
            assertTrue(StormAtomicFile.writeBytesWithCrc32(f, payload))
            val readBack = StormAtomicFile.readBytesVerifyCrc32(f)
            assertNotNull(readBack)
            assertArrayEquals(payload, readBack)

            // Corrupt first byte and verify CRC32 detects corruption
            val raw = f.readBytes()
            raw[0] = (raw[0].toInt() xor 0xFF).toByte()
            f.writeBytes(raw)
            assertNull("Corrupted file must fail CRC32 check", StormAtomicFile.readBytesVerifyCrc32(f))
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun manifestTvBannerGles2FallbackAndScopedStorageComplianceHold() {
        val root = resolveRepoRoot()
        val manifest = File(root, "app/src/main/AndroidManifest.xml").readText(Charsets.UTF_8)
        assertTrue("Manifest must declare android:banner=\"@drawable/tv_banner\"", manifest.contains("android:banner=\"@drawable/tv_banner\""))
        assertTrue(File(root, "app/src/main/res/drawable/tv_banner.xml").isFile)
        assertTrue(manifest.contains("android:glEsVersion=\"0x00030000\" android:required=\"false\""))
        assertTrue(manifest.contains("android:glEsVersion=\"0x00020000\" android:required=\"true\""))
        assertTrue(manifest.contains("android.software.leanback"))
        assertTrue(manifest.contains("android.intent.category.LEANBACK_LAUNCHER"))
        assertTrue("E317 unified internal storage requires MANAGE_EXTERNAL_STORAGE", manifest.contains("MANAGE_EXTERNAL_STORAGE"))
    }

    @Test
    fun allMainKotlinFilesStayUnder680LocWithZeroDoubleBangAndZeroForbiddenDashes() {
        val root = resolveRepoRoot()
        val doubleBang = "!" + "!"
        val forbiddenDashes = listOf('\u2012', '\u2013', '\u2014', '\u2015')
        File(root, "app/src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
            val lines = f.readLines(Charsets.UTF_8)
            assertTrue("${f.name} exceeds 680 LOC (${lines.size})", lines.size <= 680)
            lines.forEachIndexed { idx, line ->
                val code = line.substringBefore("//")
                assertFalse("!! found in ${f.name}:${idx + 1}", code.contains(doubleBang))
                forbiddenDashes.forEach { d ->
                    assertFalse("Forbidden dash in ${f.name}:${idx + 1}", line.contains(d))
                }
            }
        }
    }
}
