package com.stormn64.emulator.vulkandriver

import com.stormn64.emulator.data.N64Prefs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

internal data class ParsedDriverMeta(
    val name: String? = null,
    val description: String? = null,
    val author: String? = null,
    val packageVersion: String? = null,
    val vendor: String? = null,
    val driverVersion: String? = null,
    val minApi: Int? = null,
    val libraryName: String? = null,
)

object VulkanDriverMetaHelper {
    private const val MAX_META_SIZE_BYTES = 256L * 1024L

    internal fun readMetadata(root: File): ParsedDriverMeta {
        val direct = File(root, "meta.json")
        val metaFile = if (direct.isFile) {
            direct
        } else {
            root.walkTopDown().maxDepth(2)
                .firstOrNull { it.isFile && it.name.equals("meta.json", ignoreCase = true) }
                ?: return ParsedDriverMeta()
        }
        if (metaFile.length() > MAX_META_SIZE_BYTES) return ParsedDriverMeta()
        return runCatching {
            val obj = Json.parseToJsonElement(metaFile.readText(Charsets.UTF_8)).jsonObject
            fun str(key: String): String? =
                obj[key]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            val minApiVal = obj["minApi"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }
            ParsedDriverMeta(
                name = str("name"),
                description = str("description"),
                author = str("author"),
                packageVersion = str("packageVersion"),
                vendor = str("vendor"),
                driverVersion = str("driverVersion") ?: str("version") ?: str("packageVersion"),
                minApi = minApiVal,
                libraryName = str("libraryName"),
            )
        }.getOrDefault(ParsedDriverMeta())
    }

    fun enrichDriverFromDisk(driver: InstalledVulkanDriver): InstalledVulkanDriver {
        val needsMeta = driver.driverVersion.isNullOrBlank() || driver.author.isNullOrBlank() || driver.description.isNullOrBlank()
        if (!needsMeta) return driver
        val searchDir = File(driver.driverDir).takeIf { it.isDirectory }
            ?: File(driver.soPath).parentFile?.takeIf { it.isDirectory }
            ?: return driver
        val parentDir = searchDir.parentFile
        val diskMeta = readMetadata(searchDir).let { m ->
            if (m.name == null && m.driverVersion == null && m.packageVersion == null && parentDir != null) {
                readMetadata(parentDir)
            } else m
        }
        val ver = driver.driverVersion?.takeIf { it.isNotBlank() }
            ?: diskMeta.driverVersion?.takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            ?: diskMeta.packageVersion?.takeIf { it.isNotBlank() }
        val author = driver.author?.takeIf { it.isNotBlank() } ?: diskMeta.author
        val desc = driver.description?.takeIf { it.isNotBlank() } ?: diskMeta.description
        val vendor = driver.vendor?.takeIf { it.isNotBlank() } ?: diskMeta.vendor
        val name = if (driver.displayName.isBlank() || driver.displayName == driver.soFileName) {
            diskMeta.name?.takeIf { it.isNotBlank() } ?: driver.displayName
        } else driver.displayName
        return driver.copy(displayName = name, author = author, vendor = vendor, driverVersion = ver, description = desc)
    }

    fun findInstalledDriverByPath(
        path: String,
        installedDrivers: List<InstalledVulkanDriver> = N64Prefs.getInstalledVulkanDrivers(),
    ): InstalledVulkanDriver? {
        val clean = path.trim()
        if (clean.isBlank()) return null
        val targetCanon = runCatching { File(clean).canonicalPath }.getOrDefault(clean)
        val matched = installedDrivers.firstOrNull { drv ->
            drv.soPath == clean || runCatching { File(drv.soPath).canonicalPath }.getOrDefault(drv.soPath) == targetCanon
        }
        if (matched != null) return enrichDriverFromDisk(matched)
        val soFile = File(clean)
        if (!soFile.isFile) return null
        val dir = soFile.parentFile ?: return null
        val parentDir = dir.parentFile
        val meta = readMetadata(dir).let { m ->
            if (m.name == null && m.driverVersion == null && m.packageVersion == null && parentDir != null) {
                readMetadata(parentDir)
            } else m
        }
        val ver = meta.driverVersion?.takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            ?: meta.packageVersion?.takeIf { it.isNotBlank() }
        return InstalledVulkanDriver(
            id = "disk_${soFile.name}",
            driverDir = dir.absolutePath,
            soPath = soFile.absolutePath,
            soFileName = soFile.name,
            displayName = meta.name?.takeIf { it.isNotBlank() } ?: soFile.name,
            author = meta.author,
            vendor = meta.vendor,
            driverVersion = ver,
            description = meta.description,
            minApi = meta.minApi,
        )
    }
}
