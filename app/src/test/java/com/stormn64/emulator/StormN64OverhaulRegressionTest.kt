package com.stormn64.emulator

import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.ArcadeTitleResolver
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.sgw.SgwGameEntry
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.sgw.SgwPlatform
import com.stormn64.emulator.sgw.SgwSourceKind
import com.stormn64.emulator.sgw.SgwVersionMatcher
import com.stormn64.emulator.vulkandriver.VulkanDriverRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.n64.NativeCore
import java.io.File

class StormN64OverhaulRegressionTest {

    private fun resolveRepoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(6) {
            if (File(dir, "app/build.gradle.kts").isFile && File(dir, "app/src/main/res/values/strings.xml").isFile) {
                return dir
            }
            dir = dir.parentFile ?: return@repeat
        }
        return File("""F:\STORM N64""")
    }

    @Test
    fun n64_buildGradleProGuardManifestAndBaselineProfileContracts() {
        val repoRoot = resolveRepoRoot()
        val gradle = File(repoRoot, "app/build.gradle.kts").readText(Charsets.UTF_8)
        assertTrue(gradle.contains("versionName = \"1.3.21\""))
        assertTrue(gradle.contains("versionCode = 151"))
        val cargoTxt = File(repoRoot, "windows/Cargo.toml").readText(Charsets.UTF_8)
        assertTrue(cargoTxt.contains("version = \"1.3.21\""))
        assertTrue(gradle.contains("useLegacyPackaging = false"))
        assertTrue(gradle.contains("abortOnError = true"))
        assertTrue(gradle.contains("checkReleaseBuilds = true"))
        assertTrue(gradle.contains("profileinstaller"))

        val baselineProf = File(repoRoot, "app/src/main/baseline-prof.txt")
        assertTrue("baseline-prof.txt must exist", baselineProf.isFile && baselineProf.length() > 0L)
        val bpTxt = baselineProf.readText(Charsets.UTF_8)
        assertTrue(bpTxt.contains("com/stormn64/emulator/"))
        assertTrue(bpTxt.contains("ru/stormgames/n64/"))

        val proguard = File(repoRoot, "app/proguard-rules.pro").readText(Charsets.UTF_8)
        assertTrue(proguard.contains("com.stormn64.emulator.netplay.**"))
        assertTrue(proguard.contains("ru.stormgames.n64.**"))

        val manifest = File(repoRoot, "app/src/main/AndroidManifest.xml").readText(Charsets.UTF_8)
        assertTrue("E317 unified internal storage requires MANAGE_EXTERNAL_STORAGE", manifest.contains("MANAGE_EXTERNAL_STORAGE"))
        assertTrue("E317 unified internal storage requires requestLegacyExternalStorage", manifest.contains("requestLegacyExternalStorage"))
    }

    @Test
    fun n64_zeroN64IdentifiersZeroGbaResolutionsZeroDoubleBangZeroForbiddenDashes() {
        val repoRoot = resolveRepoRoot()
        val javaDir = File(repoRoot, "app/src/main/java")
        val forbiddenRegex = Regex("""(Gbca|240x160|480x320|720x480|960x640|256x224|256x240|AGS-101|AGS101|toggle_platform_badge)""")
        val doubleBang = "!" + "!"
        val forbiddenDashes = listOf('\u2012', '\u2013', '\u2014', '\u2015')

        javaDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
            val rel = f.relativeTo(repoRoot).invariantSeparatorsPath
            val txt = f.readText(Charsets.UTF_8)
            assertFalse("Forbidden GBA/legacy token in $rel", forbiddenRegex.containsMatchIn(txt))
            forbiddenDashes.forEach { d ->
                assertFalse("Forbidden dash U+${d.code.toString(16)} in $rel", txt.contains(d))
            }
            f.readLines(Charsets.UTF_8).forEachIndexed { idx, line ->
                val codePart = line.substringBefore("//")
                assertFalse("Kotlin !! found in $rel:${idx + 1}", codePart.contains(doubleBang))
            }
        }
    }

    @Test
    fun n64_refactoredUiModulesStayUnder680Loc() {
        val repoRoot = resolveRepoRoot()
        val modularDirs = listOf(
            "app/src/main/java/com/stormn64/emulator/ui/library",
            "app/src/main/java/com/stormn64/emulator/ui/sgw",
            "app/src/main/java/com/stormn64/emulator/ui/ra",
            "app/src/main/java/com/stormn64/emulator/ui/romdetails",
            "app/src/main/java/com/stormn64/emulator/ui/settings",
            "app/src/main/java/com/stormn64/emulator/vulkandriver",
            "app/src/main/java/com/stormn64/emulator/update",
        )
        modularDirs.forEach { relDir ->
            val dir = File(repoRoot, relDir)
            assertTrue("Missing modular dir $relDir", dir.isDirectory)
            dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
                val loc = f.readLines(Charsets.UTF_8).size
                assertTrue("${f.name} exceeds 680 LOC ($loc)", loc <= 680)
            }
        }
        listOf(
            "app/src/main/java/com/stormn64/emulator/ui/common/WatermelonComponents.kt",
            "app/src/main/java/com/stormn64/emulator/ui/common/WatermelonDialogs.kt",
            "app/src/main/java/com/stormn64/emulator/ui/common/WatermelonBadgesAndPills.kt",
        ).forEach { rel ->
            val f = File(repoRoot, rel)
            val loc = f.readLines(Charsets.UTF_8).size
            assertTrue("${f.name} exceeds 680 LOC ($loc)", loc <= 680)
        }
    }

    @Test
    fun n64_arcadeTitleResolverMapsAll13Aleck64ShortNames() {
        val expected = mapOf(
            "vivdolls.zip" to "Vivid Dolls",
            "srmvs.zip" to "Super Real Mahjong VS",
            "mtetrisc.zip" to "Magical Tetris Challenge",
            "twrshaft.zip" to "Tower & Shaft",
            "11beat.zip" to "Eleven Beat",
            "kuru2.zip" to "Kuru Kuru Fever",
            "mayjinsn.zip" to "Mayjinsen 3",
            "hipai.zip" to "Hi Pai Paradise",
            "hipai2.zip" to "Hi Pai Paradise 2",
            "twcup98.zip" to "Tecmo World Cup '98",
            "starsldr.zip" to "Star Soldier: Vanishing Earth",
            "kurikint.zip" to "Kuri Kinton",
            "donchan.zip" to "Don-Chan Puzzle Hanabi de Doon",
        )
        expected.forEach { (file, title) ->
            assertEquals("Failed to resolve $file", title, ArcadeTitleResolver.resolveOrNull(file))
        }
        assertNull(ArcadeTitleResolver.resolveOrNull("Super Mario 64 (USA).z64"))
    }

    @Test
    fun n64_vulkanDriver13CoreConfigFlowUnifiedShadersAndRealResolutionsHold() {
        assertEquals("13.0.0", VulkanDriverRepository.LATEST_STORM_DRIVER_VERSION)
        assertTrue(VulkanDriverRepository.STORM_DRIVER_MIRRORS.any { it.contains("STORM_DRIVER_13.0.0.zip") })
        val customMirrors = VulkanDriverRepository.stormDriverMirrorsFor("v13.1.0", "STORM_DRIVER_13.1.0.zip")
        assertTrue(customMirrors.any { it.contains("releases/download/13.1.0/STORM_DRIVER_13.1.0.zip") })

        val stormSpec = VulkanDriverRepository.ALL_REPOSITORIES.first { it.id == "storm_driver" }
        val json = """
            [
              {"id": 1, "tag_name": "12.0.0", "name": "STORM DRIVER 12.0.0", "published_at": "2026-10-01T00:00:00Z", "body": "old", "assets": [{"name": "STORM_DRIVER_12.0.0.zip", "browser_download_url": "https://example.com/12.zip", "size": 100}]},
              {"id": 2, "tag_name": "13.0.0", "name": "STORM DRIVER 13.0.0", "published_at": "2026-09-01T00:00:00Z", "body": "new", "assets": [{"name": "STORM_DRIVER_13.0.0.zip", "browser_download_url": "https://example.com/13.zip", "size": 200}]}
            ]
        """.trimIndent()
        val parsed = VulkanDriverRepository.parseReleasesJson(stormSpec, json, isOfflineFallback = false)
        assertEquals(2, parsed.size)
        assertEquals("13.0.0", parsed[0].tagName)

        val repoRoot = resolveRepoRoot()
        val vmTxt = File(repoRoot, "app/src/main/java/com/stormn64/emulator/ui/settings/SettingsViewModel.kt").readText(Charsets.UTF_8)
        assertTrue(vmTxt.contains("N64Prefs.coreConfigFlow"))
        assertNotNull(N64Prefs.coreConfigFlow.value)

        val videoKt = File(repoRoot, "app/src/main/java/com/stormn64/emulator/ui/settings/SettingsVideoSection.kt").readText(Charsets.UTF_8)
        val searchKt = File(repoRoot, "app/src/main/java/com/stormn64/emulator/ui/settings/SettingsSearchDialog.kt").readText(Charsets.UTF_8)
        assertFalse("SettingsVideoSection must not duplicate vid_builtin_filter", videoKt.contains("vid_builtin_filter"))
        assertFalse("SettingsSearchDialog must not duplicate vid_builtin_filter", searchKt.contains("vid_builtin_filter"))
        assertTrue(videoKt.contains("vid_shaders_and_filters"))

        val compsKt = File(repoRoot, "app/src/main/java/com/stormn64/emulator/ui/settings/SettingsComponents.kt").readText(Charsets.UTF_8)
        listOf("320x240", "640x480", "1280x960", "2560x1920", "640x360", "1920x1080").forEach { res ->
            assertTrue("Missing real N64 resolution $res", compsKt.contains(res))
        }
    }

    @Test
    fun n64_noPlatformPillsOnCardsFullNamesInSgwAndCreditsPolicy() {
        val repoRoot = resolveRepoRoot()
        listOf(
            "app/src/main/java/com/stormn64/emulator/ui/library/RomGridCard.kt",
            "app/src/main/java/com/stormn64/emulator/ui/library/RomBrowserCards.kt",
            "app/src/main/java/com/stormn64/emulator/ui/library/RomBrowserLandscape.kt",
            "app/src/main/java/com/stormn64/emulator/ui/sgw/SgwGameCards.kt",
        ).forEach { rel ->
            val txt = File(repoRoot, rel).readText(Charsets.UTF_8)
            assertFalse("Game cards must not show StormCoverPlatformPill in $rel", txt.contains("StormCoverPlatformPill("))
            assertFalse("Game cards must not render rom.platformLabel in $rel", txt.contains("rom.platformLabel"))
        }

        val landTxt = File(repoRoot, "app/src/main/java/com/stormn64/emulator/ui/library/RomBrowserLandscape.kt").readText(Charsets.UTF_8)
        assertTrue("Landscape left column must keep library_continue_playing", landTxt.contains("R.string.library_continue_playing"))

        assertEquals(ConsoleSystem.N64.fullName, "Nintendo 64")
        assertEquals(ConsoleSystem.N64DD.fullName, "Nintendo 64DD")
        assertEquals(ConsoleSystem.IQUE.fullName, "Nintendo iQue Player")
        assertEquals(ConsoleSystem.ALECK64.fullName, "Seta Aleck 64")

        val sysSec = File(repoRoot, "app/src/main/java/com/stormn64/emulator/ui/settings/SettingsSystemSection.kt").readText(Charsets.UTF_8)
        val creditsStart = sysSec.indexOf("val creditsList = listOf(")
        assertTrue(creditsStart >= 0)
        val creditsEnd = sysSec.indexOf("creditsList.forEach", creditsStart)
        val creditsBlock = sysSec.substring(creditsStart, creditsEnd)
        assertFalse(creditsBlock.contains("STORM CORE"))
        assertFalse(creditsBlock.contains("STORM COMPILER"))
        assertTrue(creditsBlock.contains("\"Mupen64Plus\""))
        assertTrue(creditsBlock.contains("\"GLideN64\""))
        assertTrue(creditsBlock.contains("\"ParaLLEl-RDP & Angrylion\""))
        assertTrue(creditsBlock.contains("\"CXD4\""))
        assertFalse(sysSec.contains("update_channel_beta"))
    }

    @Test
    fun n64_sgwVersionMatcherSeparatesBaseGameVersionFromTranslationVersion() {
        assertEquals("1.0", SgwVersionMatcher.normalizeBaseGameVersion("v1.0"))
        assertEquals("1.0", SgwVersionMatcher.normalizeBaseGameVersion("v1.00"))
        assertEquals("Rev 1", SgwVersionMatcher.extractBaseGameVersion("Super Mario 64 (USA) (Rev 1).z64"))
        assertEquals("1.2", SgwVersionMatcher.extractBaseGameVersion("Super Mario 64 (USA) (v1.2) [T-Rus v2.00].z64"))

        val rom = RomEntry(
            uriString = "file:///roms/mario64_rus.z64",
            fileName = "Super Mario 64 (USA) [T-Rus v1.00].z64",
            internalTitle = "SUPER MARIO 64",
            platform = NativeCore.PLATFORM_N64,
            gameCode = "NSME",
            region = "USA",
            crc32 = 0x635A2BFFL,
            md5 = "20b854b239203baf6c961b850a4a51a2",
            romSize = 8 * 1024 * 1024L,
            hwFlags = 0,
        )
        val meta = SgwInstalledMeta(
            uriString = rom.uriString,
            gameId = 1,
            platform = SgwPlatform.N64,
            version = "2.50",
            translationVersion = "2.50",
            isTranslated = true,
        )
        assertEquals("1.0", SgwVersionMatcher.resolveRomVersionLabel(rom, meta))
        val entry = SgwGameEntry(
            id = 1,
            title = "Super Mario 64",
            normalizedTitle = "super mario 64",
            platform = SgwPlatform.N64,
            version = "2.1",
            releaseYear = 1996,
            fileSizeBytes = 8 * 1024 * 1024L,
            coverUrl = null,
            downloadUrl = "https://example.com/sm64.z64",
            fallbackDownloadUrl = null,
            sourceKind = SgwSourceKind.MAIN_CATALOG,
            gameVersion = "v1.00",
        )
        assertEquals("1.0", SgwVersionMatcher.baseGameVersion(entry))
        assertEquals("Rev 0", SgwVersionMatcher.baseGameVersion(entry.copy(gameVersion = "Rev 0")))
    }

    @Test
    fun n64_romRepositoryStreaming64KbHeaderAnd64DdPairingContracts() {
        val repoRoot = resolveRepoRoot()
        val romRepo = File(repoRoot, "app/src/main/java/com/stormn64/emulator/data/RomRepository.kt").readText(Charsets.UTF_8)
        assertTrue("RomRepository must bound header inspection to 64 KB", romRepo.contains("HEADER_INSPECT_MAX_BYTES = 64 * 1024"))
        assertTrue(romRepo.contains("pair64DdDisksWithCarts"))
        assertTrue(romRepo.contains("\"app\"") && romRepo.contains("\"u1\"") && romRepo.contains("\"u3\""))

        val boxArt = File(repoRoot, "app/src/main/java/com/stormn64/emulator/data/BoxArtRepository.kt").readText(Charsets.UTF_8)
        assertFalse("BoxArtRepository must not call api.github.com", boxArt.contains("api.github.com"))

        val cfg = N64CoreConfig()
        assertFalse(cfg.showPlatformBadge)
        assertTrue(cfg.enableExpansionPak)
        assertTrue(cfg.enableFbEmulation)
        assertEquals(1, SystemOverlayProfile(useAnalogStick = true, leftControlMode = 0).effectiveLeftControlMode())
        assertEquals(0, SystemOverlayProfile(useAnalogStick = false, leftControlMode = 0).effectiveLeftControlMode())
    }
}
