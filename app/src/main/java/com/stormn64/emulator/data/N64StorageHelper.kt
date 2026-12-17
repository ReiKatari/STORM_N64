package com.stormn64.emulator.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.stormn64.emulator.model.CheatItem
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.vulkandriver.InstalledVulkanDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal object N64StorageHelper {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val romCacheLock = Any()
    private val sgwMetaLock = Any()
    private val cheatsLock = Any()

    @Volatile
    private var cachedRomsLoaded = false

    @Volatile
    private var sgwMetaLoaded = false

    fun loadRomFolders(prefs: SharedPreferences): List<String> {
        val raw = prefs.getString("rom_folder_uris_json", null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
            if (parsed != null) {
                return parsed.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            }
        }
        val legacy = prefs.getStringSet("rom_folder_uris", null)
        if (!legacy.isNullOrEmpty()) {
            val migrated = legacy.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            saveRomFolders(prefs, migrated)
            return migrated
        }
        return emptyList()
    }

    fun saveRomFolders(prefs: SharedPreferences, list: List<String>) {
        val clean = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit()
            .putString("rom_folder_uris_json", json.encodeToString(clean))
            .putStringSet("rom_folder_uris", HashSet(clean))
            .apply()
    }

    fun getCachedRoms(prefs: SharedPreferences, flow: MutableStateFlow<List<RomEntry>>): List<RomEntry> {
        if (cachedRomsLoaded) return flow.value
        synchronized(romCacheLock) {
            if (cachedRomsLoaded) return flow.value
            val raw = prefs.getString("cached_roms_json", null)
            val list = if (!raw.isNullOrBlank()) {
                runCatching { json.decodeFromString<List<RomEntry>>(raw) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            flow.value = list
            cachedRomsLoaded = true
            return list
        }
    }

    fun saveCachedRoms(prefs: SharedPreferences, flow: MutableStateFlow<List<RomEntry>>, roms: List<RomEntry>) {
        synchronized(romCacheLock) {
            val snapshot = roms.filterNot { it.isCloudSgw }.toList()
            prefs.edit().putString("cached_roms_json", json.encodeToString(snapshot)).apply()
            cachedRomsLoaded = true
            flow.value = snapshot
        }
    }

    private fun isUriSourceAvailable(context: Context, uriStr: String): Boolean {
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        if (uri.scheme == null || uri.scheme == "file") {
            val path = uri.path ?: return false
            val f = File(path)
            return f.parentFile?.exists() == true || f.exists()
        }
        val folders = loadRomFolders(prefsOrNull(context) ?: return true)
        val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
        val matchingRoot = folders.firstOrNull { folderStr ->
            val rootUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: return@firstOrNull false
            if (rootUri.scheme == "file") return@firstOrNull false
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, rootUri) }.getOrNull()
            if (rootDoc == null || !rootDoc.exists() || !rootDoc.isDirectory) return@firstOrNull false
            val rootTreeId = runCatching { DocumentsContract.getTreeDocumentId(rootUri) }.getOrNull()
            docId == null || rootTreeId == null ||
                docId == rootTreeId ||
                docId.startsWith(rootTreeId.substringBefore(':') + ":")
        }
        if (matchingRoot == null && folders.any { it.startsWith("content://") }) {
            return false
        }
        return true
    }

    private fun prefsOrNull(context: Context): SharedPreferences? =
        runCatching { context.getSharedPreferences("storm_n64_prefs", Context.MODE_PRIVATE) }.getOrNull()

    fun pruneMissingCachedRoms(
        context: Context,
        prefs: SharedPreferences,
        romsFlow: MutableStateFlow<List<RomEntry>>,
        sgwFlow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
    ): List<RomEntry> {
        val cached = getCachedRoms(prefs, romsFlow)
        val meta = getSgwInstalledMeta(prefs, sgwFlow)
        val existingRoms = cached.filter { entry ->
            if (!isUriSourceAvailable(context, entry.uriString)) {
                true
            } else {
                doesRomExistOnDisk(context, entry.uriString)
            }
        }
        if (existingRoms.size != cached.size) {
            saveCachedRoms(prefs, romsFlow, existingRoms)
        }
        val existingUris = existingRoms.mapTo(HashSet(existingRoms.size)) { it.uriString }
        val staleMetaKeys = meta.keys.filter { key ->
            key !in existingUris && isUriSourceAvailable(context, key) && !doesRomExistOnDisk(context, key)
        }
        if (staleMetaKeys.isNotEmpty()) {
            val cleaned = meta.toMutableMap()
            staleMetaKeys.forEach { cleaned.remove(it) }
            saveSgwInstalledMetaMap(prefs, sgwFlow, cleaned)
        }
        return existingRoms
    }

    fun doesRomExistOnDisk(context: Context, uriStr: String): Boolean {
        if (uriStr.isBlank()) return false
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        val scheme = uri.scheme
        if (scheme == null || scheme == "file") {
            val path = uri.path ?: uriStr
            val f = File(path)
            return f.exists() && f.isFile && f.length() > 0L
        }
        val docExists = runCatching {
            DocumentFile.fromSingleUri(context, uri)?.let { it.exists() && it.isFile }
        }.getOrNull()
        if (docExists == true) return true
        val fdExists = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize > 0L } ?: false
        }.getOrDefault(false)
        if (fdExists) return true
        if (scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (docId != null && docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return f.exists() && f.isFile && f.length() > 0L
            }
        }
        return false
    }

    fun getCheatsForRom(prefs: SharedPreferences, romKey: String): List<CheatItem> {
        synchronized(cheatsLock) {
            val raw = prefs.getString("cheats_$romKey", null) ?: return emptyList()
            return runCatching { json.decodeFromString<List<CheatItem>>(raw) }.getOrDefault(emptyList())
        }
    }

    fun saveCheatsForRom(prefs: SharedPreferences, romKey: String, cheats: List<CheatItem>) {
        synchronized(cheatsLock) {
            prefs.edit().putString("cheats_$romKey", json.encodeToString(cheats)).apply()
        }
    }

    fun getRaPendingQueueJson(prefs: SharedPreferences): String {
        return try {
            prefs.getString("ra_pending_queue", "[]")?.takeIf { it.isNotBlank() } ?: "[]"
        } catch (_: ClassCastException) {
            val legacy = runCatching { prefs.getStringSet("ra_pending_queue", emptySet()) }.getOrNull().orEmpty()
            val arr = JSONArray()
            for (item in legacy) {
                val id = item.toIntOrNull() ?: continue
                arr.put(JSONObject().apply {
                    put("kind", "achievement")
                    put("id", id)
                    put("hardcore", false)
                    put("score", 0)
                    put("hash", "")
                    put("timestamp", System.currentTimeMillis())
                })
            }
            val migrated = arr.toString()
            prefs.edit().remove("ra_pending_queue").putString("ra_pending_queue", migrated).apply()
            migrated
        }
    }

    fun getSgwInstalledMeta(
        prefs: SharedPreferences,
        flow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
    ): Map<String, SgwInstalledMeta> {
        if (sgwMetaLoaded) return flow.value
        synchronized(sgwMetaLock) {
            if (sgwMetaLoaded) return flow.value
            val raw = prefs.getString("sgw_installed_meta_v1", null)
            val map = if (!raw.isNullOrBlank()) {
                runCatching { json.decodeFromString<Map<String, SgwInstalledMeta>>(raw) }.getOrDefault(emptyMap())
            } else {
                emptyMap()
            }
            flow.value = map
            sgwMetaLoaded = true
            return map
        }
    }

    fun saveSgwInstalledMeta(
        prefs: SharedPreferences,
        flow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
        meta: SgwInstalledMeta,
    ) {
        synchronized(sgwMetaLock) {
            val map = getSgwInstalledMeta(prefs, flow).toMutableMap()
            map[meta.uriString] = meta
            saveSgwInstalledMetaMapLocked(prefs, flow, map)
        }
    }

    fun saveSgwInstalledMetaMap(
        prefs: SharedPreferences,
        flow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
        map: Map<String, SgwInstalledMeta>,
    ) {
        synchronized(sgwMetaLock) {
            saveSgwInstalledMetaMapLocked(prefs, flow, map)
        }
    }

    private fun saveSgwInstalledMetaMapLocked(
        prefs: SharedPreferences,
        flow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
        map: Map<String, SgwInstalledMeta>,
    ) {
        val copy = map.toMap()
        prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(copy)).apply()
        sgwMetaLoaded = true
        flow.value = copy
    }

    fun removeSgwInstalledMeta(
        prefs: SharedPreferences,
        flow: MutableStateFlow<Map<String, SgwInstalledMeta>>,
        uriString: String,
    ) {
        synchronized(sgwMetaLock) {
            val map = getSgwInstalledMeta(prefs, flow).toMutableMap()
            if (map.remove(uriString) != null) {
                saveSgwInstalledMetaMapLocked(prefs, flow, map)
            }
        }
    }

    fun loadInstalledVulkanDrivers(prefs: SharedPreferences): List<InstalledVulkanDriver> {
        val raw = prefs.getString("installed_vulkan_drivers", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<InstalledVulkanDriver>>(raw) }
            .getOrDefault(emptyList())
            .filter { File(it.soPath).isFile }
    }
}
