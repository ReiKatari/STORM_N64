package com.stormn64.emulator.sgw

import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.RomModFilter
import com.stormn64.emulator.model.RomModTagExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SgwVersionMatcherAndModTagTest {

    private companion object {
        const val PLATFORM_N64 = 1
        const val PLATFORM_N64DD = 2
        const val PLATFORM_IQUE = 3
        const val PLATFORM_ALECK64 = 4
    }

    private fun makeRom(
        fileName: String,
        platform: Int = PLATFORM_N64,
        gameCode: String = "",
        region: String = "World",
        crc32: Long = 0L,
        md5: String = "",
        romSize: Long = 0L,
        internalTitle: String = "",
    ): RomEntry {
        return RomEntry(
            uriString = "file:///roms/$fileName",
            fileName = fileName,
            internalTitle = internalTitle,
            platform = platform,
            gameCode = gameCode,
            region = region,
            crc32 = crc32,
            md5 = md5,
            romSize = romSize,
            hwFlags = 0,
        )
    }

    private fun makeEntry(
        id: Int,
        title: String,
        platform: SgwPlatform = SgwPlatform.N64,
        version: String = "1.0",
        gameVersion: String? = version,
        sourceKind: SgwSourceKind = SgwSourceKind.MAIN_CATALOG,
        hasTranslation: Boolean = false,
        translatorTeam: String? = null,
        translationReleaseId: Int? = null,
        isStormTeam: Boolean = false,
        regions: List<String> = emptyList(),
        codeName: String? = null,
        translationVersion: String? = null,
        md5: String? = null,
        crc: String? = null,
        fileName: String? = null,
    ): SgwGameEntry {
        return SgwGameEntry(
            id = id,
            title = title,
            normalizedTitle = SgwVersionMatcher.normalizeTitle(title),
            platform = platform,
            version = version,
            releaseYear = 2003,
            fileSizeBytes = 16_777_216L,
            coverUrl = null,
            downloadUrl = "https://stormgamesworld.ru/api/games/$id/download",
            fallbackDownloadUrl = null,
            sourceKind = sourceKind,
            hasTranslation = hasTranslation,
            translatorTeam = translatorTeam,
            translationReleaseId = translationReleaseId,
            isStormTeam = isStormTeam,
            regions = regions,
            codeName = codeName,
            serialId = null,
            translationVersion = translationVersion,
            md5 = md5,
            crc = crc,
            fileName = fileName,
            gameVersion = gameVersion,
        )
    }

    @Test
    fun `ffta translated local rom without literal storm team in filename detects update 1_0 to 1_6`() {
        val localRom = makeRom(
            fileName = "Final Fantasy (1990) [US] [MOD - M. RUS] (1.0 - NES-FF-USA - 5645E56C) (1G+1M).z64",
            platform = PLATFORM_N64,
            gameCode = "NESFF",
            md5 = "00000000000000000000000000000001",
            romSize = 262_160L,
        )
        val entry3502 = makeEntry(
            id = 3502,
            title = "Final Fantasy",
            version = "1.0",
            hasTranslation = false,
            regions = listOf("US"),
            codeName = "NES-FF-USA",
        )
        val entry3503 = makeEntry(
            id = 3503,
            title = "Final Fantasy",
            version = "1.0",
            sourceKind = SgwSourceKind.TRANSLATION,
            hasTranslation = true,
            translatorTeam = "STORM TEAM",
            translationReleaseId = 9001,
            isStormTeam = true,
            regions = listOf("US"),
            codeName = "NES-FF-USA",
            translationVersion = "1.6",
            md5 = "1FAB205484F1A2B20493C9ED7DBCF107",
        )

        val updates = SgwVersionMatcher.findUpdates(
            localRoms = listOf(localRom),
            mainEntries = listOf(entry3502),
            translationEntries = listOf(entry3503),
        )
        assertEquals(1, updates.size)
        val cand = updates.first()
        assertEquals(3503, cand.remoteEntry.id)
        assertEquals("1.0", cand.localVersion)
        assertEquals(SgwUpdateReason.TRANSLATION_UPDATE, cand.updateReason)

        val status = SgwVersionMatcher.evaluateEntryStatus(entry3503, listOf(localRom), emptyMap(), updates)
        assertEquals(SgwEntryStatus.UPDATE_AVAILABLE, status)
    }

    @Test
    fun `ffta translated local rom with exact server md5 reports installed and no update`() {
        val localRom = makeRom(
            fileName = "Final Fantasy (1990) [US] [MOD - M. RUS] (1.0 - NES-FF-USA - 5645E56C) (1G+1M).z64",
            platform = PLATFORM_N64,
            gameCode = "NESFF",
            md5 = "1FAB205484F1A2B20493C9ED7DBCF107",
            romSize = 262_160L,
        )
        val entry3503 = makeEntry(
            id = 3503,
            title = "Final Fantasy",
            version = "1.0",
            sourceKind = SgwSourceKind.TRANSLATION,
            hasTranslation = true,
            translatorTeam = "STORM TEAM",
            translationReleaseId = 9001,
            isStormTeam = true,
            regions = listOf("US"),
            codeName = "NES-FF-USA",
            translationVersion = "1.6",
            md5 = "1FAB205484F1A2B20493C9ED7DBCF107",
        )

        val updates = SgwVersionMatcher.findUpdates(
            localRoms = listOf(localRom),
            mainEntries = emptyList(),
            translationEntries = listOf(entry3503),
        )
        assertTrue(updates.isEmpty())

        val status = SgwVersionMatcher.evaluateEntryStatus(entry3503, listOf(localRom), emptyMap(), updates)
        assertEquals(SgwEntryStatus.INSTALLED, status)
    }

    @Test
    fun `untranslated original rom stays isolated from translated entry and never offers 1_0 to 1_6`() {
        val localOriginal = makeRom(
            fileName = "Final Fantasy (USA).z64",
            platform = PLATFORM_N64,
            gameCode = "NESFF",
            md5 = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        )
        val entry3502 = makeEntry(
            id = 3502,
            title = "Final Fantasy",
            version = "1.0",
            hasTranslation = false,
            regions = listOf("US"),
            codeName = "NES-FF-USA",
        )
        val entry3503 = makeEntry(
            id = 3503,
            title = "Final Fantasy",
            version = "1.0",
            sourceKind = SgwSourceKind.TRANSLATION,
            hasTranslation = true,
            translatorTeam = "STORM TEAM",
            translationReleaseId = 9001,
            isStormTeam = true,
            regions = listOf("US"),
            codeName = "NES-FF-USA",
            translationVersion = "1.6",
        )

        val updates = SgwVersionMatcher.findUpdates(
            localRoms = listOf(localOriginal),
            mainEntries = listOf(entry3502),
            translationEntries = listOf(entry3503),
        )
        assertTrue(updates.isEmpty())

        assertEquals(
            SgwEntryStatus.INSTALLED,
            SgwVersionMatcher.evaluateEntryStatus(entry3502, listOf(localOriginal), emptyMap(), updates),
        )
        assertEquals(
            SgwEntryStatus.NOT_INSTALLED,
            SgwVersionMatcher.evaluateEntryStatus(entry3503, listOf(localOriginal), emptyMap(), updates),
        )
    }

    @Test
    fun `explicit rival team in filename or meta is rejected against storm team entry`() {
        val rivalByFile = makeRom(
            fileName = "Final Fantasy [US] [RUS Shedevr] (1.0).z64",
            platform = PLATFORM_N64,
            gameCode = "NESFF",
        )
        val rivalByMetaRom = makeRom(
            fileName = "Final Fantasy [US] [RUS] (1.0).z64",
            platform = PLATFORM_N64,
            gameCode = "NESFF",
        )
        val rivalMeta = mapOf(
            rivalByMetaRom.uriString to SgwInstalledMeta(
                uriString = rivalByMetaRom.uriString,
                gameId = 888,
                platform = SgwPlatform.N64,
                version = "1.0",
                translationVersion = "1.0",
                isRussian = true,
                isTranslated = true,
                isStormTeam = false,
                translatorTeam = "Shedevr",
                fileName = rivalByMetaRom.fileName,
            )
        )
        val stormEntry = makeEntry(
            id = 3503,
            title = "Final Fantasy",
            version = "1.0",
            sourceKind = SgwSourceKind.TRANSLATION,
            hasTranslation = true,
            translatorTeam = "STORM TEAM",
            translationReleaseId = 9001,
            isStormTeam = true,
            regions = listOf("US"),
            codeName = "NES-FF-USA",
            translationVersion = "1.6",
        )

        val updatesFile = SgwVersionMatcher.findUpdates(
            localRoms = listOf(rivalByFile),
            mainEntries = emptyList(),
            translationEntries = listOf(stormEntry),
        )
        assertTrue(updatesFile.isEmpty())
        assertEquals(
            SgwEntryStatus.NOT_INSTALLED,
            SgwVersionMatcher.evaluateEntryStatus(stormEntry, listOf(rivalByFile), emptyMap(), updatesFile),
        )

        val updatesMeta = SgwVersionMatcher.findUpdates(
            localRoms = listOf(rivalByMetaRom),
            mainEntries = emptyList(),
            translationEntries = listOf(stormEntry),
            installedMetaByUri = rivalMeta,
        )
        assertTrue(updatesMeta.isEmpty())
        assertEquals(
            SgwEntryStatus.NOT_INSTALLED,
            SgwVersionMatcher.evaluateEntryStatus(stormEntry, listOf(rivalByMetaRom), rivalMeta, updatesMeta),
        )
    }

    @Test
    fun `golden sun multi-region US EU mod rus 1_0 matches 1_1 update`() {
        val localGoldenSun = makeRom(
            fileName = "Dragon Quest (1989) [US, EU] [MOD - M. RUS] (1.0).z64",
            platform = PLATFORM_N64,
            gameCode = "NESDQ",
        )
        assertEquals(listOf("US", "EU"), SgwVersionMatcher.extractRegionsFromRom("NESDQ", localGoldenSun.fileName, localGoldenSun.displayTitle))
        assertEquals(
            listOf("US"),
            SgwVersionMatcher.extractRegionsFromRom("", "Some Game (1.0 - NES-DQ-USA - E1FB68E8).z64", null),
        )

        val entry3579 = makeEntry(
            id = 3579,
            title = "Dragon Quest",
            version = "1.0",
            sourceKind = SgwSourceKind.TRANSLATION,
            hasTranslation = true,
            translatorTeam = "STORM TEAM",
            translationReleaseId = 9002,
            isStormTeam = true,
            regions = listOf("US, EU"),
            codeName = "NES-DQ-USA",
            translationVersion = "1.1",
        )

        val updates = SgwVersionMatcher.findUpdates(
            localRoms = listOf(localGoldenSun),
            mainEntries = emptyList(),
            translationEntries = listOf(entry3579),
        )
        assertEquals(1, updates.size)
        assertEquals(3579, updates.first().remoteEntry.id)
        assertEquals(
            SgwEntryStatus.UPDATE_AVAILABLE,
            SgwVersionMatcher.evaluateEntryStatus(entry3579, listOf(localGoldenSun), emptyMap(), updates),
        )
    }

    @Test
    fun `regionless dmg gb rom matches catalog entry with US region`() {
        val localTmnt = makeRom(
            fileName = "Teenage Mutant Ninja Turtles III - The Manhattan Project.z64",
            platform = PLATFORM_N64,
            gameCode = "",
            region = "World",
        )
        val entry1909 = makeEntry(
            id = 1909,
            title = "Teenage Mutant Ninja Turtles III - The Manhattan Project",
            platform = SgwPlatform.N64,
            version = "1.0",
            hasTranslation = false,
            regions = listOf("US"),
        )

        val updates = SgwVersionMatcher.findUpdates(
            localRoms = listOf(localTmnt),
            mainEntries = listOf(entry1909),
            translationEntries = emptyList(),
        )
        assertTrue(updates.isEmpty())
        assertEquals(
            SgwEntryStatus.INSTALLED,
            SgwVersionMatcher.evaluateEntryStatus(entry1909, listOf(localTmnt), emptyMap(), updates),
        )
    }

    @Test
    fun `apostrophe and ampersand normalization matches title variants`() {
        assertEquals(
            SgwVersionMatcher.normalizeTitle("John Romeros Daikatana"),
            SgwVersionMatcher.normalizeTitle("John Romero's Daikatana"),
        )
        assertEquals(
            SgwVersionMatcher.normalizeTitle("John Romero\u2019s Game (USA).z64"),
            SgwVersionMatcher.normalizeTitle("John Romeros Game"),
        )
        assertEquals(
            SgwVersionMatcher.normalizeTitle("Mario & Luigi Superstar Saga"),
            SgwVersionMatcher.normalizeTitle("Mario and Luigi Superstar Saga"),
        )
    }

    @Test
    fun `deduplicateCatalogEntries keeps original and translated separated and drops bare stubs`() {
        val original = makeEntry(
            id = 3502,
            title = "Final Fantasy Tactics Advance",
            version = "1.0",
            hasTranslation = false,
            regions = listOf("US"),
        )
        val bareStub = makeEntry(
            id = 3500,
            title = "Final Fantasy Tactics Advance",
            version = "1.0",
            hasTranslation = true,
            translatorTeam = null,
            translationReleaseId = null,
            translationVersion = null,
            regions = listOf("US"),
        )
        val stormTrans = makeEntry(
            id = 3503,
            title = "Final Fantasy Tactics Advance",
            version = "1.0",
            sourceKind = SgwSourceKind.TRANSLATION,
            hasTranslation = true,
            translatorTeam = "STORM TEAM",
            translationReleaseId = 9001,
            isStormTeam = true,
            regions = listOf("US"),
            translationVersion = "1.6",
        )
        val duplicateStormTrans = stormTrans.copy(
            id = 3504,
            coverUrl = "https://stormgamesworld.ru/covers/ffta.jpg",
            fileSizeBytes = 0L,
        )

        val deduped = SgwCatalogRepository.deduplicateCatalogEntries(
            listOf(original, bareStub, stormTrans, duplicateStormTrans)
        )
        assertEquals(2, deduped.size)
        val origOut = deduped.firstOrNull { !SgwVersionMatcher.isTranslatedCatalogEntry(it) }
        val transOut = deduped.firstOrNull { SgwVersionMatcher.isTranslatedCatalogEntry(it) }
        assertNotNull(origOut)
        assertNotNull(transOut)
        assertEquals(3502, origOut!!.id)
        assertEquals(3503, transOut!!.id)
        assertEquals("https://stormgamesworld.ru/covers/ffta.jpg", transOut.coverUrl)
    }

    @Test
    fun `rom mod tag extractor extracts sorts prioritizes russian tags and filters`() {
        val fftaRus = makeRom("Final Fantasy (1990) [US] [MOD - M. RUS] (1.0).z64")
        val goldenRus = makeRom("Dragon Quest (MOD - RUS 1.4) [60FPS - MOD].z64")
        val fpsOnly = makeRom("Castlevania III [60FPS - MOD].z64")
        val cleanRom = makeRom("Metroid (USA).ndd", platform = PLATFORM_N64DD)

        val fftaTags = RomModTagExtractor.extractModTags(fftaRus)
        assertTrue(fftaTags.isNotEmpty())
        assertTrue(fftaTags.any { RomModTagExtractor.isRussianModTag(it) })
        assertNotNull(RomModTagExtractor.primaryModTag(fftaRus))
        assertTrue(RomModTagExtractor.isRussianModTag(RomModTagExtractor.primaryModTag(fftaRus)!!))

        val goldenTags = RomModTagExtractor.extractModTags(goldenRus)
        assertTrue(goldenTags.size >= 2)
        assertTrue(RomModTagExtractor.isRussianModTag(goldenTags.first()))
        assertTrue(goldenTags.any { it.contains("60FPS", ignoreCase = true) })

        val fpsTags = RomModTagExtractor.extractModTags(fpsOnly)
        assertEquals(1, fpsTags.size)
        assertFalse(RomModTagExtractor.isRussianModTag(fpsTags.first()))
        assertTrue(fpsTags.first().contains("60FPS", ignoreCase = true))

        assertTrue(RomModTagExtractor.extractModTags(cleanRom).isEmpty())
        assertNull(RomModTagExtractor.primaryModTag(cleanRom))

        val (options, totalMods) = RomModTagExtractor.collectAvailableModOptions(
            listOf(fftaRus, goldenRus, fpsOnly, cleanRom)
        )
        assertEquals(3, totalMods)
        assertTrue(options.isNotEmpty())
        assertTrue(RomModTagExtractor.isRussianModTag(options.first().tag))

        assertTrue(RomModTagExtractor.matchesModFilter(cleanRom, RomModFilter.NONE))
        assertTrue(RomModTagExtractor.matchesModFilter(fftaRus, RomModFilter.ANY_MOD))
        assertFalse(RomModTagExtractor.matchesModFilter(cleanRom, RomModFilter.ANY_MOD))
        val fpsOptionTag = fpsTags.first()
        assertTrue(RomModTagExtractor.matchesModFilter(fpsOnly, RomModFilter.SPECIFIC(fpsOptionTag)))
        assertTrue(RomModTagExtractor.matchesModFilter(goldenRus, RomModFilter.SPECIFIC(fpsOptionTag)))
        assertFalse(RomModTagExtractor.matchesModFilter(fftaRus, RomModFilter.SPECIFIC(fpsOptionTag)))
    }

    @Test
    fun `two duplicate local copies of AlphaBounce v1_2 against remote v1_3 produce only one update card`() {
        val copy1 = makeRom(fileName = "AlphaBounce (USA) (v1.2).z64")
            .copy(uriString = "file:///roms/dir1/AlphaBounce.z64")
        val copy2 = makeRom(fileName = "AlphaBounce (USA) (v1.2).z64")
            .copy(uriString = "file:///roms/dir2/AlphaBounce.z64")
        val remote = makeEntry(
            id = 5120,
            title = "AlphaBounce",
            version = "1.3",
            hasTranslation = false,
            regions = listOf("US"),
        )

        val updates = SgwVersionMatcher.findUpdates(
            localRoms = listOf(copy1, copy2),
            mainEntries = listOf(remote),
            translationEntries = emptyList(),
        )
        assertEquals(1, updates.size)
        assertEquals(5120, updates.first().remoteEntry.id)
        assertEquals(
            SgwEntryStatus.UPDATE_AVAILABLE,
            SgwVersionMatcher.evaluateEntryStatus(remote, listOf(copy1, copy2), emptyMap(), updates),
        )
    }

    @Test
    fun `one AlphaBounce v1_2 copy and one v1_3 copy produce zero update cards and installed status`() {
        val oldCopy = makeRom(fileName = "AlphaBounce (USA) (v1.2).z64")
            .copy(uriString = "file:///roms/dir1/AlphaBounce_v1.2.z64")
        val curCopy = makeRom(fileName = "AlphaBounce (USA) (v1.3).z64")
            .copy(uriString = "file:///roms/dir2/AlphaBounce_v1.3.z64")
        val remote = makeEntry(
            id = 5120,
            title = "AlphaBounce",
            version = "1.3",
            hasTranslation = false,
            regions = listOf("US"),
        )

        val updates = SgwVersionMatcher.findUpdates(
            localRoms = listOf(oldCopy, curCopy),
            mainEntries = listOf(remote),
            translationEntries = emptyList(),
        )
        assertTrue(updates.isEmpty())
        assertEquals(
            SgwEntryStatus.INSTALLED,
            SgwVersionMatcher.evaluateEntryStatus(remote, listOf(oldCopy, curCopy), emptyMap(), updates),
        )
    }

    @Test
    fun `removing local AlphaBounce copy transitions status to not installed`() {
        val localCopy = makeRom(fileName = "AlphaBounce (USA) (v1.3).z64")
        val remote = makeEntry(
            id = 5120,
            title = "AlphaBounce",
            version = "1.3",
            hasTranslation = false,
            regions = listOf("US"),
        )

        val beforeUpdates = SgwVersionMatcher.findUpdates(
            localRoms = listOf(localCopy),
            mainEntries = listOf(remote),
            translationEntries = emptyList(),
        )
        assertEquals(
            SgwEntryStatus.INSTALLED,
            SgwVersionMatcher.evaluateEntryStatus(remote, listOf(localCopy), emptyMap(), beforeUpdates),
        )

        val afterUpdates = SgwVersionMatcher.findUpdates(
            localRoms = emptyList(),
            mainEntries = listOf(remote),
            translationEntries = emptyList(),
        )
        assertTrue(afterUpdates.isEmpty())
        assertEquals(
            SgwEntryStatus.NOT_INSTALLED,
            SgwVersionMatcher.evaluateEntryStatus(remote, emptyList(), emptyMap(), afterUpdates),
        )
    }
}
