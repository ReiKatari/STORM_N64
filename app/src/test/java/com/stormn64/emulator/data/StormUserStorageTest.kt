package com.stormn64.emulator.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StormUserStorageTest {

    @Test
    fun rootFolderNameMatchesUppercaseStandard() {
        assertEquals("STORM N64", StormUserStorage.ROOT_FOLDER_NAME)
        assertTrue(StormUserStorage.ROOT_FOLDER_NAME.startsWith("STORM "))
        assertEquals(StormUserStorage.ROOT_FOLDER_NAME, StormUserStorage.ROOT_FOLDER_NAME.uppercase())
    }

    @Test
    fun standardSubdirsContainAllRequiredFolders() {
        val expected = listOf(
            "bios",
            "saves",
            "states",
            "cheats",
            "covers",
            "screenshots",
            "shaders",
            "bezels",
            "roms",
            "logs",
            "settings",
            "drivers",
            "cache",
        )
        assertEquals(expected, StormUserStorage.STANDARD_SUBDIRS)
    }
}
