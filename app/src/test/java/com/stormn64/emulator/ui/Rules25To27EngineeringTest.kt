package com.stormn64.emulator.ui

import com.stormn64.emulator.R
import com.stormn64.emulator.data.RetroArchShaderPreset
import com.stormn64.emulator.data.ShaderRepository
import com.stormn64.emulator.ui.common.BUILTIN_DISPLAY_FILTERS
import com.stormn64.emulator.ui.common.GalleryEntry
import com.stormn64.emulator.ui.common.resolveActiveGallerySelectionKey
import com.stormn64.emulator.ui.emulator.overlay.SPEED_HOTKEY_DOUBLE_TAP_MS
import com.stormn64.emulator.ui.emulator.overlay.SPEED_HOTKEY_HOLD_MS
import com.stormn64.emulator.ui.emulator.overlay.SpeedHotkeyGestureAction
import com.stormn64.emulator.ui.emulator.overlay.SpeedHotkeyGestureMachine
import com.stormn64.emulator.ui.sgw.SgwSourceSelection
import com.stormn64.emulator.ui.sgw.sgwRegionIconRes
import com.stormn64.emulator.ui.sgw.sgwSourceIconRes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.n64.NativeCore
import java.io.File

class Rules25To27EngineeringTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/build.gradle.kts").isFile && File(cur, "windows/src/StormN64.Core/Localization/N64Loc.cs").isFile) {
                return cur
            }
            cur = cur.parentFile
        }
        return File("""F:\STORM N64""")
    }

    @Test
    fun rule25_sgwRegionAndSourceIconsDeployedAndWiredOnAndroidAndWindows() {
        val root = resolveRepoRoot()
        val expectedIcons = listOf(
            "ic_reg_all.png",
            "ic_reg_usa.png",
            "ic_reg_eur.png",
            "ic_reg_jpn.png",
            "ic_reg_ww.png",
            "ic_reg_bra.png",
            "ic_reg_kor.png",
            "ic_src_all.png",
            "ic_src_storm_team.png",
            "ic_src_installed.png",
            "ic_src_other_team.png",
            "ic_cat_translations.png",
        )
        expectedIcons.forEach { fileName ->
            assertTrue(
                "Missing Android drawable $fileName",
                File(root, "app/src/main/res/drawable-nodpi/$fileName").isFile,
            )
            assertTrue(
                "Missing Windows dropdown icon $fileName",
                File(root, "windows/src/StormN64.UI/Assets/Icons/Dropdowns/$fileName").isFile,
            )
        }

        assertEquals(R.drawable.ic_reg_all, sgwRegionIconRes(null))
        assertEquals(R.drawable.ic_reg_all, sgwRegionIconRes("ALL"))
        assertEquals(R.drawable.ic_reg_usa, sgwRegionIconRes("US"))
        assertEquals(R.drawable.ic_reg_usa, sgwRegionIconRes("USA"))
        assertEquals(R.drawable.ic_reg_eur, sgwRegionIconRes("EUR"))
        assertEquals(R.drawable.ic_reg_jpn, sgwRegionIconRes("JPN"))
        assertEquals(R.drawable.ic_reg_ww, sgwRegionIconRes("WW"))
        assertEquals(R.drawable.ic_reg_bra, sgwRegionIconRes("BRA"))
        assertEquals(R.drawable.ic_reg_kor, sgwRegionIconRes("KOR"))
        assertEquals(R.drawable.ic_reg_ww, sgwRegionIconRes("UNKNOWN"))

        assertEquals(R.drawable.ic_src_all, sgwSourceIconRes(SgwSourceSelection.All))
        assertEquals(R.drawable.ic_src_storm_team, sgwSourceIconRes(SgwSourceSelection.StormTeam))
        assertEquals(R.drawable.ic_cat_translations, sgwSourceIconRes(SgwSourceSelection.Translations))
        assertEquals(R.drawable.ic_src_installed, sgwSourceIconRes(SgwSourceSelection.Installed))
        assertEquals(R.drawable.ic_src_other_team, sgwSourceIconRes(SgwSourceSelection.OtherTeams))
        assertEquals(R.drawable.ic_src_other_team, sgwSourceIconRes(SgwSourceSelection.Team("Shedevr")))
        assertEquals(R.drawable.ic_src_storm_team, sgwSourceIconRes(SgwSourceSelection.Team("STORM TEAM")))

        val winCatalog = File(root, "windows/src/StormN64.UI/Views/Sections/CatalogView.cs").readText(Charsets.UTF_8)
        assertTrue(winCatalog.contains("_sourceDropdown"))
        assertTrue(winCatalog.contains("_regionDropdown"))
        assertTrue(winCatalog.contains("StormDropdownIcons.ResolveSgwSourceIcon"))
        assertTrue(winCatalog.contains("StormDropdownIcons.ResolveSgwRegionIcon"))
    }

    @Test
    fun rule26_shaderCatalogHasZeroDuplicatesAndStrictSingleSelection() {
        val root = resolveRepoRoot()
        val androidCatalogFile = File(root, "app/src/main/assets/shaders/shaders_catalog.json")
        val windowsCatalogFile = File(root, "windows/assets/shaders/shaders_catalog.json")
        assertEquals(
            "Android and Windows shaders_catalog.json must stay harmonized",
            androidCatalogFile.readText(Charsets.UTF_8),
            windowsCatalogFile.readText(Charsets.UTF_8),
        )

        val arr = Json.parseToJsonElement(androidCatalogFile.readText(Charsets.UTF_8)).jsonArray
        val ids = HashSet<String>()
        val paths = HashSet<String>()
        val names = HashSet<String>()
        for (el in arr) {
            val o = el.jsonObject
            val id = (o["id"]?.jsonPrimitive?.content ?: "").lowercase()
            val name = (o["name"]?.jsonPrimitive?.content ?: "").lowercase()
            val fb = o["slangpFallback"]?.jsonPrimitive?.content ?: ""
            val rel = fb.ifBlank { o["presetPath"]?.jsonPrimitive?.content ?: "" }.lowercase()
            assertTrue("Duplicate shader id $id", ids.add(id))
            assertTrue("Duplicate shader path $rel", paths.add(rel))
            assertTrue("Duplicate shader name $name", names.add(name))
        }

        assertFalse("Duplicate dot_glsl alias must be removed", ids.contains("dot_glsl"))
        assertFalse("Duplicate storm_lcd3x_sharp alias must be removed", ids.contains("storm_lcd3x_sharp"))
        assertFalse("Duplicate ds_builtin_hq4x alias must be removed", ids.contains("ds_builtin_hq4x"))
        assertFalse("Duplicate ds_builtin_lcd alias must be removed", ids.contains("ds_builtin_lcd"))
        assertFalse("Duplicate ds_builtin_scanlines alias must be removed", ids.contains("ds_builtin_scanlines"))

        // Strict single-row selection check: NEVER matches coarse legacyPresetId, only exact path/id
        val p1 = RetroArchShaderPreset(id = "ra_lcd_grid_v2", name = "LCD Grid v2", description = "", path = "/shaders/handheld/lcd-grid-v2.slangp")
        val p2 = RetroArchShaderPreset(id = "ra_crt_lottes", name = "CRT Lottes", description = "", path = "/shaders/crt/crt-lottes.slangp")
        val entries = BUILTIN_DISPLAY_FILTERS.map { GalleryEntry.BuiltinFilter(it) } +
            listOf(GalleryEntry.SlangpPreset(p1), GalleryEntry.SlangpPreset(p2))

        val selBuiltin = resolveActiveGallerySelectionKey(entries, NativeCore.FILTER_LCD_GRID, "")
        assertEquals(1, entries.count { it.stableKey == selBuiltin })
        assertTrue(selBuiltin?.startsWith("builtin_") == true)

        val selSlangp = resolveActiveGallerySelectionKey(entries, NativeCore.FILTER_LCD_GRID, "\\shaders\\handheld\\lcd-grid-v2.slangp")
        assertEquals(1, entries.count { it.stableKey == selSlangp })
        assertEquals(GalleryEntry.SlangpPreset(p1).stableKey, selSlangp)

        val deduped = ShaderRepository.deduplicatePresets(listOf(p1, p1.copy(id = "ra_lcd_grid_v2"), p2))
        assertEquals(2, deduped.size)
    }

    @Test
    fun rule27_unifiedSpeedHotkeyGestureMachineSupportsTapHoldAndDoubleTap() {
        assertEquals(260L, SPEED_HOTKEY_HOLD_MS)
        assertEquals(450L, SPEED_HOTKEY_DOUBLE_TAP_MS)

        val machine = SpeedHotkeyGestureMachine()
        var active = false
        var radialOpened = false

        // 1. Short tap (< 260ms) toggles ON
        assertEquals(SpeedHotkeyGestureAction.None, machine.onDown(1000L, active))
        val tap1Up = machine.onUp(1120L)
        assertEquals(SpeedHotkeyGestureAction.SetActive(active = true, fromHold = false), tap1Up)
        active = true

        // 2. Second short tap after > 450ms toggles OFF
        assertEquals(SpeedHotkeyGestureAction.None, machine.onDown(1700L, active))
        val tap2Up = machine.onUp(1800L)
        assertEquals(SpeedHotkeyGestureAction.SetActive(active = false, fromHold = false), tap2Up)
        active = false

        // 3. Hold (>= 260ms) activates momentarily on hold, turns OFF on release, does NOT open radial
        assertEquals(SpeedHotkeyGestureAction.None, machine.onDown(2400L, active))
        val holdStart = machine.onHoldThresholdReached()
        assertEquals(SpeedHotkeyGestureAction.SetActive(active = true, fromHold = true), holdStart)
        assertTrue(machine.isHoldActive)
        val holdEnd = machine.onUp(2850L)
        assertEquals(SpeedHotkeyGestureAction.SetActive(active = false, fromHold = true), holdEnd)
        assertFalse(machine.isHoldActive)
        assertFalse(radialOpened)

        // 4. Fast Double-Tap (2nd down <= 280ms after 1st short tap up) restores pre-tap state & opens radial
        active = true // suppose FF/Rewind was already ON before double-tap
        assertEquals(SpeedHotkeyGestureAction.None, machine.onDown(3000L, active))
        val firstTapUp = machine.onUp(3090L)
        assertEquals(SpeedHotkeyGestureAction.SetActive(active = false, fromHold = false), firstTapUp)
        active = false

        val secondDown = machine.onDown(3450L, active) // 190ms <= 280ms
        assertEquals(SpeedHotkeyGestureAction.DoubleTapOpenRadial(restoreActive = true), secondDown)
        radialOpened = true
        assertEquals(SpeedHotkeyGestureAction.None, machine.onUp(3350L))
        assertTrue(radialOpened)
    }
}
