package com.stormn64.emulator

import com.stormn64.emulator.ui.emulator.EmulatorCoreConfigSync
import com.stormn64.emulator.ui.emulator.overlay.SPEED_HOTKEY_DOUBLE_TAP_MS
import com.stormn64.emulator.vulkandriver.InstalledVulkanDriver
import com.stormn64.emulator.vulkandriver.VulkanDriverMetaHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class StormN64TesterFixesTest {

    @Test
    fun rewindSpeedScalesByRewindIntervalAndWindowIsGenerous() {
        var accum = 0f
        var stepsAt1xInt2 = 0
        repeat(60) {
            val (s, next) = EmulatorCoreConfigSync.resolveRewindStepsForTick(accum, 1.0f, rewindInterval = 2)
            stepsAt1xInt2 += s
            accum = next
        }
        assertEquals(15, stepsAt1xInt2)
        assertTrue(SPEED_HOTKEY_DOUBLE_TAP_MS >= 420L)
    }

    @Test
    fun customVulkanDriverMetadataSurvivesRestart() {
        val tmpDir = Files.createTempDirectory("n64_vk_meta_test").toFile()
        try {
            val soFile = File(tmpDir, "libvulkan_mali.so").apply { writeBytes(ByteArray(32)) }
            File(tmpDir, "meta.json").writeText(
                """{"name":"MaliSX2 Driver","driverVersion":"2.4.1","author":"K11MCH1","description":"Mali Vulkan driver"}""",
                Charsets.UTF_8,
            )
            val resolved = VulkanDriverMetaHelper.findInstalledDriverByPath(soFile.absolutePath, emptyList())
            assertNotNull(resolved)
            val label = resolved?.formattedDetailedLabel().orEmpty()
            assertTrue("Expected version in $label", label.contains("2.4.1"))
            assertTrue("Expected author in $label", label.contains("K11MCH1"))

            val bare = InstalledVulkanDriver(
                id = "mali1", driverDir = tmpDir.absolutePath, soPath = soFile.absolutePath,
                soFileName = soFile.name, displayName = "MaliSX2", driverVersion = null, author = null,
            )
            assertEquals("2.4.1", VulkanDriverMetaHelper.enrichDriverFromDisk(bare).driverVersion)
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun staticGuardsForBugT1ThroughT7() {
        val root = File(System.getProperty("user.dir") ?: ".").let { if (File(it, "app/src/main").isDirectory) it else it.parentFile }
        assertTrue(File(root, "core/jni/storm_adpf.cpp").readText().contains("tl_report_div"))
        assertTrue(File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/EmulatorRaBridge.kt").readText().contains("isBootCompleted.get()"))
        assertTrue(File(root, "app/src/main/java/com/stormn64/emulator/ui/emulator/EmulatorMotionAndThermal.kt").readText().contains("mainHandler.post"))
        assertTrue(File(root, "app/src/main/java/com/stormn64/emulator/ui/common/StormTvNavigation.kt").readText().contains("fun Modifier.stormGamepadTextField"))
    }
}
