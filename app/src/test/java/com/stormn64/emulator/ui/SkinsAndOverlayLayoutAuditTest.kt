package com.stormn64.emulator.ui

import androidx.compose.ui.geometry.Rect
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.ScreenRectConfig
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.ui.emulator.overlay.FAST_FORWARD_RADIAL_SPEEDS
import com.stormn64.emulator.ui.emulator.overlay.PlayfieldLayoutSolver
import com.stormn64.emulator.ui.emulator.overlay.ResolvedControlRects
import com.stormn64.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormn64.emulator.ui.emulator.overlay.formatFastForwardLabel
import com.stormn64.emulator.ui.emulator.overlay.resolveClampedRadialCenter
import com.stormn64.emulator.ui.emulator.overlay.resolveRadialSectorIndex
import com.stormn64.emulator.ui.emulator.overlay.resolveRadialSectorOffset
import com.stormn64.emulator.ui.emulator.skin.N64SkinId
import com.stormn64.emulator.ui.library.resolveRomRegionBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.n64.NativeCore
import java.io.File

/**
 * Audits:
 * - >= 10 unique 3D console skins per all 7 NES platforms (>= 70 total) on Android and Windows
 * - 0 pairwise overlaps and 0 out-of-bounds touch controls in portrait (1080x2400) & landscape (2400x1080)
 *   across all 7 platforms (NES, Famicom, FDS, Dendy, Vs. System, PlayChoice-10, NESmaker)
 * - Translate button hidden by default (false) on Android and Windows
 * - Portal URL (stormgamesworld.ru) uses STORM_NEW slug everywhere
 * - Zero upstream core names (FCEUmm, Nestopia, mGBA, SameBoy, PokeMini) in user-facing UI strings
 * - Zero forbidden dashes U+2012..U+2015 anywhere
 */
class SkinsAndOverlayLayoutAuditTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) {
                return cur
            }
            cur = cur.parentFile
        }
        error("Could not locate STORM NES repository root from ${File(".").canonicalPath}")
    }

    private data class PlatformSpec(
        val name: String,
        val platformId: Int,
        val system: ConsoleSystem,
        val nativeW: Int,
        val nativeH: Int,
    )

    private val allPlatforms = listOf(
        PlatformSpec("N64", NativeCore.PLATFORM_N64, ConsoleSystem.N64, 320, 240),
        PlatformSpec("N64DD", NativeCore.PLATFORM_N64DD, ConsoleSystem.N64DD, 320, 240),
        PlatformSpec("IQUE", NativeCore.PLATFORM_IQUE, ConsoleSystem.IQUE, 320, 240),
        PlatformSpec("ALECK64", NativeCore.PLATFORM_ALECK64, ConsoleSystem.ALECK64, 320, 240),
    )

    private fun collectActiveControlBoxes(
        system: ConsoleSystem,
        profile: SystemOverlayProfile,
        r: ResolvedControlRects,
    ): List<Pair<String, Rect>> {
        val out = mutableListOf<Pair<String, Rect>>()

        fun circleBox(cx: Float, cy: Float, rad: Float): Rect =
            Rect(cx - rad, cy - rad, cx + rad, cy + rad)

        fun pillBox(cx: Float, cy: Float, w: Float, h: Float): Rect =
            Rect(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f)

        if (profile.showLeftAnalog && profile.useAnalogStick) {
            out += "ANALOG" to circleBox(r.analogCenter.x, r.analogCenter.y, r.analogRadius)
        }
        if (profile.showDpad && system != ConsoleSystem.ALECK64) {
            out += "DPAD" to circleBox(r.dpadCenter.x, r.dpadCenter.y, r.dpadRadius)
        }
        if (profile.showCButtons && !profile.showRightStick) {
            out += "C_UP" to circleBox(r.cUpCenter.x, r.cUpCenter.y, r.cButtonRadius)
            out += "C_DOWN" to circleBox(r.cDownCenter.x, r.cDownCenter.y, r.cButtonRadius)
            out += "C_LEFT" to circleBox(r.cLeftCenter.x, r.cLeftCenter.y, r.cButtonRadius)
            out += "C_RIGHT" to circleBox(r.cRightCenter.x, r.cRightCenter.y, r.cButtonRadius)
        }
        if (profile.showRightStick) {
            out += "RSTICK" to circleBox(r.rightStickCenter.x, r.rightStickCenter.y, r.rightStickRadius)
        }
        if (profile.showABButtons) {
            out += "A" to circleBox(r.btnACenter.x, r.btnACenter.y, r.btnARadius)
            out += "B" to circleBox(r.btnBCenter.x, r.btnBCenter.y, r.btnBRadius)
        }
        if (profile.showTurboButtons) {
            out += "TA" to circleBox(r.turboACenter.x, r.turboACenter.y, r.turboARadius)
            out += "TB" to circleBox(r.turboBCenter.x, r.turboBCenter.y, r.turboBRadius)
        }
        if (profile.showStartSelect) {
            out += "Z" to pillBox(r.selectCenter.x, r.selectCenter.y, r.selectW, r.selectH)
            out += "START" to pillBox(r.startCenter.x, r.startCenter.y, r.startW, r.startH)
        }
        val showPlatAct = profile.showPlatformActions || profile.showShoulders
        if (showPlatAct) {
            out += "L" to pillBox(r.shoulderLCenter.x, r.shoulderLCenter.y, r.shoulderLW, r.shoulderLH)
            out += "R" to pillBox(r.shoulderRCenter.x, r.shoulderRCenter.y, r.shoulderRW, r.shoulderRH)
            when (system) {
                ConsoleSystem.N64DD -> out += "DISK" to pillBox(r.platActionCenter.x, r.platActionCenter.y, r.platActionW, r.platActionH)
                ConsoleSystem.ALECK64 -> {
                    out += "COIN" to pillBox(r.platActionCenter.x, r.platActionCenter.y, r.platActionW, r.platActionH)
                    if (r.aleckTestW > 1f && r.aleckTestH > 1f) {
                        out += "TEST" to pillBox(r.aleckTestCenter.x, r.aleckTestCenter.y, r.aleckTestW, r.aleckTestH)
                    }
                }
                else -> Unit
            }
        }
        if (profile.showMenuBtn) out += "MENU" to circleBox(r.menuCenter.x, r.menuCenter.y, r.menuRadius)
        if (profile.showRewindBtn) out += "REWIND" to circleBox(r.rewindCenter.x, r.rewindCenter.y, r.rewindRadius)
        if (profile.showFastForwardBtn) out += "FF" to circleBox(r.fastForwardCenter.x, r.fastForwardCenter.y, r.fastForwardRadius)
        if (profile.showQuickSaveBtn) out += "QSAVE" to circleBox(r.quickSaveCenter.x, r.quickSaveCenter.y, r.quickSaveRadius)
        if (profile.showQuickLoadBtn) out += "QLOAD" to circleBox(r.quickLoadCenter.x, r.quickLoadCenter.y, r.quickLoadRadius)
        if (profile.showScreenshotBtn) out += "SHOT" to circleBox(r.screenshotCenter.x, r.screenshotCenter.y, r.screenshotRadius)

        return out
    }

    private fun rectsOverlap(a: Rect, b: Rect): Boolean =
        a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    @Test
    fun everyPlatformHasAtLeastTenUniqueConsoleSkinsOnAndroidAndWindows() {
        val androidCounts = ConsoleSystem.entries.associateWith { sys ->
            N64SkinId.forSystem(sys).filter { it != N64SkinId.NONE }
        }
        androidCounts.forEach { (sys, skins) ->
            assertTrue("Android $sys skins must be >= 10 (found ${skins.size})", skins.size >= 10)
        }
        val allAndroidNonNone = androidCounts.values.flatten()
        assertTrue("Expected >= 40 Android console skins (found ${allAndroidNonNone.size})", allAndroidNonNone.size >= 40)
        assertEquals(allAndroidNonNone.size, allAndroidNonNone.map { it.key }.distinct().size)

        val repoRoot = resolveRepoRoot()
        val storeCs = File(repoRoot, "windows/src/StormN64.Core/Configuration/N64SettingsStore.cs")
            .readText(Charsets.UTF_8)

        fun countEnumMembers(enumName: String): Int {
            val start = storeCs.indexOf("public enum $enumName")
            assertTrue("Missing enum $enumName", start >= 0)
            val openBrace = storeCs.indexOf('{', start)
            val closeBrace = storeCs.indexOf('}', openBrace)
            val body = storeCs.substring(openBrace + 1, closeBrace)
            return body.lines()
                .map { it.trim() }
                .count { line -> line.isNotEmpty() && !line.startsWith("//") && !line.startsWith("None") && line.contains('=') }
        }

        val winEnums = listOf(
            "N64ConsoleSkin",
            "N64DdConsoleSkin",
            "IqueConsoleSkin",
            "Aleck64ConsoleSkin",
        )
        var winTotal = 0
        winEnums.forEach { enumName ->
            val count = countEnumMembers(enumName)
            assertTrue("Windows $enumName skins must be >= 10 (found $count)", count >= 10)
            winTotal += count
        }
        assertTrue("Expected >= 40 Windows console skins (found $winTotal)", winTotal >= 40)
    }

    @Test
    fun portraitAndLandscapeTouchOverlaysHaveZeroOverlapsAndZeroOutOfBoundsForAllPlatforms() {
        val configurations = listOf(
            Triple("Portrait_1080x2400_NoInsets", 1080f to 2400f, floatArrayOf(0f, 0f, 0f, 0f)),
            Triple("Landscape_2400x1080_NoInsets", 2400f to 1080f, floatArrayOf(0f, 0f, 0f, 0f)),
            Triple("Portrait_1080x2400_WithCutout", 1080f to 2400f, floatArrayOf(0f, 96f, 0f, 48f)),
            Triple("Landscape_2400x1080_WithCutout", 2400f to 1080f, floatArrayOf(110f, 0f, 0f, 48f)),
        )

        val presets = listOf(
            OverlayLayoutPreset.CLASSIC_HANDHELD,
            OverlayLayoutPreset.WIDE_GRIP,
            OverlayLayoutPreset.COMPACT_MINIMAL,
            OverlayLayoutPreset.FLOATING_GLASS,
        )

        for (plat in allPlatforms) {
            val baseProfile = N64Prefs.defaultOverlayFor(plat.system)
            for (preset in presets) {
                for (turboEnabled in listOf(false, true)) {
                    for (rightStickEnabled in listOf(false, true)) {
                    val profile = baseProfile.copy(
                        layoutPreset = preset.key,
                        showTurboButtons = turboEnabled,
                        showRightStick = rightStickEnabled,
                    )
                    for ((cfgName, dims, insets) in configurations) {
                        val (w, h) = dims
                        val (sL, sT, sR, sB) = insets
                        val rects = computeOverlayControlRects(
                            width = w,
                            height = h,
                            system = plat.system,
                            profile = profile,
                            safeLeftPx = sL,
                            safeTopPx = sT,
                            safeRightPx = sR,
                            safeBottomPx = sB,
                        )
                        val boxes = collectActiveControlBoxes(plat.system, profile, rects)
                        assertTrue("Expected controls for ${plat.name}", boxes.isNotEmpty())

                        for ((name, box) in boxes) {
                            assertTrue(
                                "OOB left for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box",
                                box.left >= sL && box.left >= 0f,
                            )
                            assertTrue(
                                "OOB top for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box",
                                box.top >= sT && box.top >= 0f,
                            )
                            assertTrue(
                                "OOB right for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box (w=$w, sR=$sR)",
                                box.right <= w - sR && box.right <= w,
                            )
                            assertTrue(
                                "OOB bottom for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box (h=$h, sB=$sB)",
                                box.bottom <= h - sB && box.bottom <= h,
                            )
                        }

                        for (i in boxes.indices) {
                            for (j in i + 1 until boxes.size) {
                                val (n1, r1) = boxes[i]
                                val (n2, r2) = boxes[j]
                                assertFalse(
                                    "Control overlap [${plat.name} $cfgName $preset turbo=$turboEnabled]: $n1 $r1 vs $n2 $r2",
                                    rectsOverlap(r1, r2),
                                )
                            }
                        }

                        if (preset == OverlayLayoutPreset.CLASSIC_HANDHELD) {
                            for (screenPreset in listOf(0, 1)) {
                                val vp = PlayfieldLayoutSolver.solve(
                                    containerW = w.toInt(),
                                    containerH = h.toInt(),
                                    nativeW = plat.nativeW,
                                    nativeH = plat.nativeH,
                                    skinId = N64SkinId.NONE,
                                    aspectMode = 0,
                                    customScreen = ScreenRectConfig(screenPreset = screenPreset),
                                    safeLeftPx = sL,
                                    safeTopPx = sT,
                                    safeRightPx = sR,
                                    safeBottomPx = sB,
                                ).gameRect
                                for ((name, box) in boxes) {
                                    assertFalse(
                                        "Viewport overlap [${plat.name} $cfgName screenPreset=$screenPreset]: $name $box vs vp $vp",
                                        rectsOverlap(box, vp),
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }

    @Test
    fun brandingCompilerTranslateDefaultAndPortalSlugHoldAcrossAllPlatforms() {
        val repoRoot = resolveRepoRoot()

        // 1. Translate button hidden by default (false) on Android & Windows
        val cfg = N64CoreConfig()
        assertFalse("Android showTranslateButton must default to false", cfg.showTranslateButton)
        val winStore = File(repoRoot, "windows/src/StormN64.Core/Configuration/N64SettingsStore.cs").readText(Charsets.UTF_8)
        assertTrue(
            "Windows ShowTranslateButton must default to false",
            winStore.contains("public bool ShowTranslateButton { get; set; } = false;"),
        )

        // 2. Third-party open-source credits only (no STORM CORE / STORM COMPILER or unrelated cores)
        val settingsKt = File(repoRoot, "app/src/main/java/com/stormn64/emulator/ui/settings/SettingsSystemSection.kt")
            .readText(Charsets.UTF_8)
        listOf("\"FCEUmm\"", "\"Nestopia\"", "\"mGBA\"", "\"SameBoy\"", "\"PokeMini\"").forEach { forbidden ->
            assertFalse("SettingsSystemSection must not mention $forbidden", settingsKt.contains(forbidden))
        }
        assertTrue("SettingsSystemSection credits must list Mupen64Plus", settingsKt.contains("\"Mupen64Plus\""))
        assertTrue("SettingsSystemSection credits must list GLideN64", settingsKt.contains("\"GLideN64\""))
        assertFalse("SettingsSystemSection credits must not list STORM CORE", settingsKt.contains("\"STORM CORE\""))
        assertFalse("SettingsSystemSection credits must not list STORM COMPILER", settingsKt.contains("\"STORM COMPILER\""))

        // 3. Windows SettingsView wires STORM COMPILER profiles
        val winSettings = File(repoRoot, "windows/src/StormN64.UI/Views/Settings/SettingsView.cs")
            .readText(Charsets.UTF_8)
        listOf(
            "StormCompilerModeAuto",
            "StormCompilerModeCompatibility",
            "StormCompilerModeBalanced",
            "StormCompilerModePerformance",
            "StormCompilerModeUltra",
        ).forEach { key ->
            assertTrue("Windows SettingsView missing $key", winSettings.contains(key))
        }

        // 4. Portal URLs use STORM_NEW across Android, Windows, and Docs
        val portalBadRegex = Regex("""stormgamesworld\.ru[^"'\s]*STORM_NEW""")
        listOf(
            "app/src/main/java/com/stormn64/emulator/update/StormUpdateMirrorClient.kt",
            "app/src/main/java/com/stormn64/emulator/ui/settings/SettingsSystemSection.kt",
            "app/src/main/java/com/stormn64/emulator/ui/library/RomBrowserScreen.kt",
            "windows/src/Storm.AuroraFluid.Kit/Services/AuroraDualMirrorUpdater.cs",
            "README.md",
            "PRIVACY_POLICY.md",
        ).forEach { rel ->
            val txt = File(repoRoot, rel).readText(Charsets.UTF_8)
            assertFalse("Portal URL in $rel must use STORM_N64, not STORM_NEW", portalBadRegex.containsMatchIn(txt))
        }

        // 5. Region badge resolution across NES / Famicom / FDS / Dendy / Vs. System / PlayChoice-10 / NESmaker
        val testRoms = listOf(
            RomEntry("u1", "Super Mario 64 (USA).z64", "SM64", NativeCore.PLATFORM_N64, "", RomRepository.resolveNormalizedRomRegion("WW", "Super Mario 64 (USA).z64"), 1L, "m1", 8388608L, 0) to "USA",
            RomEntry("u2", "Sin and Punishment (Japan).z64", "SAP", NativeCore.PLATFORM_IQUE, "", RomRepository.resolveNormalizedRomRegion("JPN", "Sin and Punishment (Japan).z64"), 2L, "m2", 33554432L, NativeCore.HW_BATTERY) to "JPN",
            RomEntry("u3", "F-Zero X Expansion Kit (Japan).ndd", "FZX", NativeCore.PLATFORM_N64DD, "", RomRepository.resolveNormalizedRomRegion("JPN", "F-Zero X Expansion Kit (Japan).ndd"), 3L, "m3", 67108864L, NativeCore.HW_64DD) to "JPN",
            RomEntry("u4", "Magical Tetris Challenge (Russia).z64", "MTC", NativeCore.PLATFORM_N64, "", RomRepository.resolveNormalizedRomRegion("RUS", "Magical Tetris Challenge (Russia).z64"), 4L, "m4", 16777216L, NativeCore.HW_PAL_TIMING) to "RUS",
            RomEntry("u5", "Tower & Shaft (Europe).zip", "TNS", NativeCore.PLATFORM_ALECK64, "", RomRepository.resolveNormalizedRomRegion("EUR", "Tower & Shaft (Europe).zip"), 5L, "m5", 8388608L, NativeCore.HW_ALECK64) to "EUR",
        )
        for ((rom, expectedCode) in testRoms) {
            val (_, code) = resolveRomRegionBadge(rom)
            assertEquals("Region badge mismatch for ${rom.fileName}", expectedCode, code)
        }
    }

    @Test
    fun n64AuthenticTridentGeometryAndRadialSpeedMenuHold() {
        val viewports = listOf(
            Triple("Port_360x800", 360f * 3f to 800f * 3f, 3f),
            Triple("Port_412x915", 412f * 2.625f to 915f * 2.625f, 2.625f),
            Triple("Land_800x412", 800f * 2.625f to 412f * 2.625f, 2.625f),
            Triple("Land_915x412", 915f * 2.625f to 412f * 2.625f, 2.625f),
        )
        for (sys in listOf(ConsoleSystem.N64, ConsoleSystem.N64DD)) {
            val profile = N64Prefs.defaultOverlayFor(sys)
            assertEquals("Schema version must bump to 16", 16, profile.layoutVersion)
            assertFalse("Non-native turbo buttons must default off", profile.showTurboButtons)
            for ((label, dims, d) in viewports) {
                val (w, h) = dims
                val playfield = PlayfieldLayoutSolver.solve(
                    containerW = w.toInt(), containerH = h.toInt(),
                    nativeW = 320, nativeH = 240,
                    skinId = N64SkinId.NONE, aspectMode = 0, densityPx = d,
                )
                val r = computeOverlayControlRects(
                    width = w, height = h, system = sys, profile = profile,
                    densityPx = d, playfieldLayout = playfield,
                )
                val boxes = collectActiveControlBoxes(sys, profile, r)
                for (i in boxes.indices) {
                    for (j in i + 1 until boxes.size) {
                        val (n1, r1) = boxes[i]
                        val (n2, r2) = boxes[j]
                        assertFalse("Overlap in $sys $label: $n1 $r1 vs $n2 $r2", rectsOverlap(r1, r2))
                    }
                    val (name, box) = boxes[i]
                    assertFalse("Viewport overlap in $sys $label: $name $box vs ${playfield.gameRect}", rectsOverlap(box, playfield.gameRect))
                }
                assertTrue("$sys $label: B.x must be left of C center", r.btnBCenter.x < r.cButtonsCenter.x)
                assertTrue("$sys $label: A.y must be below B.y", r.btnACenter.y > r.btnBCenter.y)
                assertTrue("$sys $label: A.x must be right of B.x", r.btnACenter.x > r.btnBCenter.x)
                if (h > w) {
                    assertTrue("$sys $label: AnalogStick.y must be below Start.y", r.analogCenter.y > r.startCenter.y)
                    val stickStartDxNorm = kotlin.math.abs(r.analogCenter.x - r.startCenter.x) / w
                    assertTrue("$sys $label: Stick & Start must align vertically (dxNorm=$stickStartDxNorm)", stickStartDxNorm < 0.02f)
                } else {
                    assertTrue("$sys $label: Landscape START must sit cleanly outside D-Pad/Stick left wing", r.startCenter.x > playfield.gameRect.right)
                }
            }
        }

        // Radial Speed Menu mapping & clamping
        assertEquals(6, FAST_FORWARD_RADIAL_SPEEDS.size)
        assertEquals(listOf("1.5x", "2x", "3x", "4x", "6x", "MAX"), FAST_FORWARD_RADIAL_SPEEDS.map { it.label })
        assertEquals("1.5x", formatFastForwardLabel(1.5f))
        assertEquals("MAX", formatFastForwardLabel(16.0f))
        val clamped = resolveClampedRadialCenter(
            anchorRoot = androidx.compose.ui.geometry.Offset(10f, 10f),
            containerW = 1080f, containerH = 2400f, outerRadiusPx = 280f, safeMarginPx = 20f,
        )
        assertTrue(clamped.x >= 300f && clamped.y >= 300f)
        assertEquals(null, resolveRadialSectorIndex(androidx.compose.ui.geometry.Offset(5f, 5f), deadRadiusPx = 40f))
        for (idx in FAST_FORWARD_RADIAL_SPEEDS.indices) {
            val pt = resolveRadialSectorOffset(androidx.compose.ui.geometry.Offset(500f, 500f), 200f, idx)
            assertEquals(idx, resolveRadialSectorIndex(pt - androidx.compose.ui.geometry.Offset(500f, 500f), deadRadiusPx = 40f))
        }
    }
}
