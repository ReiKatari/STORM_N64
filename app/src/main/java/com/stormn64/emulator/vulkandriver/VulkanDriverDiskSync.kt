package com.stormn64.emulator.vulkandriver

import android.content.Context
import com.stormn64.emulator.data.N64Prefs
import java.io.File
import java.util.UUID

internal object VulkanDriverDiskSync {

    internal data class DiskSyncResult(
        val drivers: List<InstalledVulkanDriver>,
        val activePath: String,
        val changed: Boolean,
    )

    internal fun reconcileInstalledDriversFromDisk(
        driversRootDir: File,
        existingList: List<InstalledVulkanDriver>,
        activePath: String,
    ): DiskSyncResult {
        val kept = existingList.filter { File(it.soPath).isFile }.toMutableList()
        val knownPaths = kept.map { runCatching { File(it.soPath).canonicalPath }.getOrDefault(it.soPath) }.toMutableSet()
        var changed = kept.size != existingList.size
        if (driversRootDir.isDirectory) {
            val dirs = driversRootDir.listFiles { f -> f.isDirectory && f.name.startsWith("driver-") }.orEmpty()
            for (pkgDir in dirs) {
                val soFiles = pkgDir.walkTopDown().filter { it.isFile && it.extension.equals("so", ignoreCase = true) }.toList()
                val chosenSo = soFiles.firstOrNull { it.name.startsWith("libvulkan", ignoreCase = true) || it.name.startsWith("vulkan.", ignoreCase = true) }
                    ?: soFiles.firstOrNull()
                    ?: continue
                val canon = runCatching { chosenSo.canonicalPath }.getOrDefault(chosenSo.absolutePath)
                if (canon in knownPaths) continue
                val meta = VulkanDriverManager.readDriverMetadata(chosenSo.parentFile ?: pkgDir).let { m ->
                    if (m.name == null && m.driverVersion == null && m.packageVersion == null) VulkanDriverManager.readDriverMetadata(pkgDir) else m
                }
                val ver = meta.driverVersion?.takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                    ?: meta.packageVersion?.takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                val rawId = pkgDir.name.removePrefix("driver-").ifBlank { UUID.randomUUID().toString() }
                val disp = when {
                    !meta.name.isNullOrBlank() && ver != null && !meta.name.contains(ver, ignoreCase = true) -> "${meta.name} ($ver)"
                    !meta.name.isNullOrBlank() -> meta.name
                    else -> chosenSo.name
                }
                kept.add(
                    InstalledVulkanDriver(
                        id = rawId,
                        driverDir = (chosenSo.parentFile ?: pkgDir).absolutePath,
                        soPath = chosenSo.absolutePath,
                        soFileName = chosenSo.name,
                        displayName = disp,
                        author = meta.author,
                        vendor = meta.vendor,
                        driverVersion = ver,
                        description = meta.description ?: meta.packageVersion,
                        minApi = meta.minApi,
                        sourceRepo = "disk_recovery",
                        assetFileName = chosenSo.name,
                        installedAtEpochMs = chosenSo.lastModified(),
                    )
                )
                knownPaths.add(canon)
                changed = true
            }
        }
        val nextActivePath = if (activePath.isNotBlank() && !File(activePath).isFile) {
            changed = true
            ""
        } else {
            activePath
        }
        return DiskSyncResult(drivers = kept, activePath = nextActivePath, changed = changed)
    }

    fun syncInstalledDriversFromDisk(context: Context): List<InstalledVulkanDriver> {
        val root = VulkanDriverManager.driversRoot(context)
        val existing = N64Prefs.getInstalledVulkanDrivers()
        val activePath = N64Prefs.coreConfigState.value.customVulkanDriverPath
        val res = reconcileInstalledDriversFromDisk(root, existing, activePath)
        if (res.changed || res.drivers != existing) {
            N64Prefs.saveInstalledVulkanDrivers(res.drivers)
        }
        if (res.activePath != activePath) {
            N64Prefs.updateCoreConfig { it.copy(customVulkanDriverPath = res.activePath) }
        }
        return res.drivers
    }
}
