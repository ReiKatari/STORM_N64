package com.stormn64.emulator.sgw

import com.stormn64.emulator.R
import com.stormn64.emulator.data.RomDeleteResult
import com.stormn64.emulator.data.RomDeletionHelper
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.sgw.SgwStoreTab
import com.stormn64.emulator.ui.sgw.sgwStoreTabIconRes
import com.stormn64.emulator.utils.RemovableStorageHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.n64.NativeCore
import java.io.File
import java.nio.file.Files

class SgwStorageDeleteTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate STORM N64 repository root")
    }

    private fun makeRom(
        uriString: String,
        fileName: String,
        internalTitle: String,
        platform: Int = NativeCore.PLATFORM_N64,
        md5: String = "",
        romSize: Long = 1024L,
        isCloudSgw: Boolean = false,
        sgwGameId: Int = 0,
    ) = RomEntry(
        uriString = uriString,
        fileName = fileName,
        internalTitle = internalTitle,
        platform = platform,
        gameCode = "",
        region = "USA",
        crc32 = 0L,
        md5 = md5,
        romSize = romSize,
        hwFlags = 0,
        isCloudSgw = isCloudSgw,
        sgwGameId = sgwGameId,
    )

    @Test
    fun sgwPlatformIconResolutionAndAssetsExistOnAndroidAndWindows() {
        val root = resolveRepoRoot()
        val androidDir = File(root, "app/src/main/res/drawable-nodpi")
        val winDir = File(root, "windows/src/StormN64.UI/Assets/Icons/Dropdowns")

        val expected = mapOf(
            SgwStoreTab.ALL to (R.drawable.ic_plat_all to "ic_plat_all.png"),
            SgwStoreTab.N64 to (R.drawable.ic_plat_n64 to "ic_plat_n64.png"),
            SgwStoreTab.N64DD to (R.drawable.ic_plat_n64dd to "ic_plat_n64dd.png"),
            SgwStoreTab.IQUE to (R.drawable.ic_plat_ique to "ic_plat_ique.png"),
            SgwStoreTab.ALECK64 to (R.drawable.ic_plat_aleck64 to "ic_plat_aleck64.png"),
            SgwStoreTab.TRANSLATIONS to (R.drawable.ic_cat_translations to "ic_cat_translations.png"),
        )
        expected.forEach { (tab, pair) ->
            val (expectedRes, fileName) = pair
            assertEquals("Unexpected icon res for $tab", expectedRes, sgwStoreTabIconRes(tab))
            assertTrue("Missing Android icon $fileName", File(androidDir, fileName).isFile)
            assertTrue("Missing Windows icon $fileName", File(winDir, fileName).isFile)
        }
        assertNull(sgwStoreTabIconRes(SgwStoreTab.UPDATES))

        val catalogWin = File(root, "windows/src/StormN64.UI/Views/Sections/CatalogView.cs").readText(Charsets.UTF_8)
        assertTrue(catalogWin.contains("StormDropdownIcons.Load(") || catalogWin.contains("StormDropdownIcons.ItemTemplate"))
        listOf("ic_plat_all.png", "ic_plat_n64.png", "ic_plat_n64dd.png", "ic_plat_ique.png", "ic_plat_aleck64.png")
            .forEach { icon -> assertTrue("CatalogView.cs missing $icon", catalogWin.contains(icon)) }
    }

    @Test
    fun deleteHelperDeletesLocalRomAndBlocksCloudSgw() {
        val tempDir = Files.createTempDirectory("storm_n64_del_test").toFile()
        try {
            val romFile = File(tempDir, "SuperMario64.z64").apply { writeBytes(ByteArray(2048) { 0x64 }) }
            val localRom = makeRom(
                uriString = romFile.toURI().toString(),
                fileName = romFile.name,
                internalTitle = "Super Mario 64",
            )
            val res = RomDeletionHelper.deleteLocalFileEntry(localRom)
            assertTrue("Expected Success deleting local ROM, got $res", res is RomDeleteResult.Success)
            assertFalse("Local ROM file must be removed from disk", romFile.exists())

            val cloudRom = makeRom(
                uriString = "sgw://n64/88/1",
                fileName = "OcarinaOfTime.z64",
                internalTitle = "The Legend of Zelda - Ocarina of Time",
                isCloudSgw = true,
                sgwGameId = 88,
            )
            val cloudRes = RomDeletionHelper.deleteLocalFileEntry(cloudRom)
            assertTrue("Cloud SGW entry deletion must be blocked", cloudRes is RomDeleteResult.Failed)
        } finally {
            tempDir.deleteRecursively()
        }

        val root = resolveRepoRoot()
        val cardCs = File(root, "windows/src/StormN64.UI/Views/Bento/BentoRomCard.cs").readText(Charsets.UTF_8)
        val tableCs = File(root, "windows/src/StormN64.UI/Views/Bento/CollectorTableView.cs").readText(Charsets.UTF_8)
        assertTrue(cardCs.contains("new ContextMenu()"))
        assertTrue(cardCs.contains("!rom.IsCloudSgw"))
        assertTrue(tableCs.contains("BentoRomCard.ShowRomContextMenu"))
    }

    @Test
    fun removableStorageHandlesNullUuidAndPreservesUnreachableFolders() {
        val fromMedia = RemovableStorageHelper.resolveEffectiveUuid(
            rawUuid = null,
            mediaStoreVolumeName = "usb_otg_exfat",
            description = "USB Drive",
            path = "/storage/USB1",
        )
        assertEquals("usb_otg_exfat", fromMedia)

        val fromPath = RemovableStorageHelper.resolveEffectiveUuid(
            rawUuid = null,
            mediaStoreVolumeName = null,
            description = "USB Storage",
            path = "/storage/USB_OTG_02",
        )
        assertEquals("USB_OTG_02", fromPath)

        val synthetic = RemovableStorageHelper.resolveEffectiveUuid(
            rawUuid = null,
            mediaStoreVolumeName = null,
            description = "External USB OTG",
            path = null,
        )
        assertTrue("Synthetic key must be non-blank", synthetic.startsWith("otg_"))

        val unreachableSaf = listOf("content://com.android.externalstorage.documents/tree/ABCD-5678%3AN64")
        val safChild = "content://com.android.externalstorage.documents/tree/ABCD-5678%3AN64/document/ABCD-5678%3AN64%2FMario64.z64"
        val otherSaf = "content://com.android.externalstorage.documents/tree/primary%3AN64/document/primary%3AN64%2FZelda.z64"
        assertTrue(RomRepository.belongsToUnreachableFolder(safChild, unreachableSaf))
        assertFalse(RomRepository.belongsToUnreachableFolder(otherSaf, unreachableSaf))

        val unreachableFile = listOf("file:///storage/USB1/N64")
        assertTrue(RomRepository.belongsToUnreachableFolder("file:///storage/USB1/N64/Sub/Banjo.z64", unreachableFile))
        assertFalse(RomRepository.belongsToUnreachableFolder("file:///storage/emulated/0/N64/Banjo.z64", unreachableFile))

        val root = resolveRepoRoot()
        val libCs = File(root, "windows/src/StormN64.Core/Library/N64RomLibrary.cs").readText(Charsets.UTF_8)
        assertTrue(libCs.contains("EnumerationOptions"))
        assertTrue(libCs.contains("FileAttributes.System | FileAttributes.Hidden"))
        assertTrue(libCs.contains("IsPathUnderAnyDirectory"))
    }

    @Test
    fun sgwDirectPlayMergesCloudCatalogAndEvictsLruStreamCache() {
        val localMario = makeRom(
            uriString = "file:///roms/SuperMario64.z64",
            fileName = "Super Mario 64 (USA).z64",
            internalTitle = "Super Mario 64",
            md5 = "22222222222222222222222222222222",
        )
        val installedMeta = mapOf(
            localMario.uriString to SgwInstalledMeta(
                uriString = localMario.uriString,
                gameId = 10,
                platform = SgwPlatform.N64,
                version = "1.0",
                md5 = localMario.md5,
            ),
        )
        val snapshot = SgwCatalogSnapshot(
            n64Games = listOf(
                SgwGameEntry(
                    id = 10,
                    title = "Super Mario 64",
                    normalizedTitle = "super mario 64",
                    platform = SgwPlatform.N64,
                    version = "1.0",
                    releaseYear = 1996,
                    fileSizeBytes = 8_388_608L,
                    coverUrl = "https://stormgamesworld.ru/covers/10.png",
                    downloadUrl = "https://stormgamesworld.ru/api/games/10/download",
                    fallbackDownloadUrl = null,
                    sourceKind = SgwSourceKind.MAIN_CATALOG,
                ),
            ),
            translations = listOf(
                SgwGameEntry(
                    id = 25,
                    title = "The Legend of Zelda - Majora's Mask",
                    normalizedTitle = "the legend of zelda majoras mask",
                    platform = SgwPlatform.N64,
                    version = "1.0",
                    releaseYear = 2000,
                    fileSizeBytes = 33_554_432L,
                    coverUrl = "https://stormgamesworld.ru/covers/25.png",
                    downloadUrl = "https://stormgamesworld.ru/api/games/25/download",
                    fallbackDownloadUrl = null,
                    sourceKind = SgwSourceKind.TRANSLATION,
                    hasTranslation = true,
                    translatorTeam = "STORM TEAM",
                    translationReleaseId = 9,
                    isStormTeam = true,
                    regions = listOf("RUS"),
                ),
            ),
        )

        val disabled = SgwDirectPlayManager.mergeWithCloudEntries(
            localRoms = listOf(localMario),
            snapshot = snapshot,
            installedMetaByUri = installedMeta,
            enabled = false,
        )
        assertEquals(1, disabled.size)

        val enabled = SgwDirectPlayManager.mergeWithCloudEntries(
            localRoms = listOf(localMario),
            snapshot = snapshot,
            installedMetaByUri = installedMeta,
            enabled = true,
        )
        assertEquals("Installed SGW game must deduplicate; only unmatched cloud game 25 added", 2, enabled.size)
        val cloud = enabled.firstOrNull { it.isCloudSgw }
        assertNotNull(cloud)
        assertEquals(25, cloud!!.sgwGameId)
        assertEquals(9, cloud.sgwReleaseId)
        assertTrue(cloud.sgwIsStormTeam)
        assertEquals("STORM TEAM", cloud.sgwTranslator)

        val cacheRoot = Files.createTempDirectory("storm_n64_lru_test").toFile()
        try {
            val oldDir = File(cacheRoot, "1_200_0").apply { mkdirs() }
            File(oldDir, "old.z64").writeBytes(ByteArray(600))
            oldDir.setLastModified(1_000_000L)

            val midDir = File(cacheRoot, "1_201_0").apply { mkdirs() }
            File(midDir, "mid.z64").writeBytes(ByteArray(600))
            midDir.setLastModified(2_000_000L)

            val keepDir = File(cacheRoot, "1_202_0").apply { mkdirs() }
            File(keepDir, "new.z64").writeBytes(ByteArray(600))
            keepDir.setLastModified(3_000_000L)

            SgwDirectPlayManager.evictLruIfNeeded(cacheRoot, maxBytes = 1000L, protectedDirName = keepDir.name)
            assertFalse("Oldest stream cache entry must be evicted", oldDir.exists())
            assertFalse("Second oldest stream cache entry must be evicted", midDir.exists())
            assertTrue("Protected stream cache directory must survive eviction", keepDir.exists())
        } finally {
            cacheRoot.deleteRecursively()
        }
    }
}
