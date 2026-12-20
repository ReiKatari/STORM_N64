package com.stormn64.emulator.data

import android.app.ActivityManager
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager
import com.stormn64.emulator.model.AppOrientation
import com.stormn64.emulator.model.CheatItem
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.N64CoreConfig
import com.stormn64.emulator.model.OrientationControlsLayout
import com.stormn64.emulator.model.OverlayLayoutPreset
import com.stormn64.emulator.model.PhysicalAction
import com.stormn64.emulator.model.RightStickMapping
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.model.RomFilter
import com.stormn64.emulator.model.RomSortMode
import com.stormn64.emulator.model.RomViewMode
import com.stormn64.emulator.model.SystemOverlayProfile
import com.stormn64.emulator.sgw.SgwInstalledMeta
import com.stormn64.emulator.ui.settings.N64GamepadPortPrefs
import com.stormn64.emulator.vulkandriver.InstalledVulkanDriver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.json.JSONArray
import ru.stormgames.n64.NativeCore
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
object N64Prefs {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private lateinit var prefs: SharedPreferences
    private lateinit var appCtxRef: Context
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val coreConfigLock = Any()
    private val warmupStarted = AtomicBoolean(false)
    private val warmupBarrier = CompletableDeferred<Unit>()
    private val _cachedRomsFlow = MutableStateFlow<List<RomEntry>>(emptyList())
    val cachedRomsFlow: StateFlow<List<RomEntry>> = _cachedRomsFlow.asStateFlow()
    private val _sgwInstalledMetaFlow = MutableStateFlow<Map<String, SgwInstalledMeta>>(emptyMap())
    val sgwInstalledMetaFlow: StateFlow<Map<String, SgwInstalledMeta>> = _sgwInstalledMetaFlow.asStateFlow()
    val coreConfigState = mutableStateOf(N64CoreConfig())
    private val _coreConfigFlow = MutableStateFlow(coreConfigState.value)
    val coreConfigFlow: StateFlow<N64CoreConfig> = _coreConfigFlow.asStateFlow()
    private val skinStates = ConsoleSystem.entries.associateWith {
        mutableStateOf(defaultSkinFor(it))
    }
    private val skinDimmingStates = ConsoleSystem.entries.associateWith {
        mutableIntStateOf(100)
    }
    private val overlayStates = ConsoleSystem.entries.associateWith {
        mutableStateOf(defaultOverlayFor(it))
    }
    val romFoldersState = mutableStateOf<List<String>>(emptyList())
    val raHardcoreState = mutableStateOf(false)
    val installedVulkanDriversState = mutableStateOf<List<InstalledVulkanDriver>>(emptyList())
    val coverCacheGenState = mutableStateOf(0)
    val hiddenPauseTilesState = mutableStateOf<Set<String>>(emptySet())
    val pinnedPauseTilesState = mutableStateOf<Set<String>>(emptySet())
    val pauseTileOrderState = mutableStateOf<List<String>>(emptyList())
    val activeQuickSlotState = mutableIntStateOf(1)
    val keyMapRevisionState = mutableIntStateOf(0)
    val raStateRevision = mutableIntStateOf(0)
    @Volatile
    private var romFoldersDirty: Boolean = false
    fun consumeRomFoldersDirty(): Boolean {
        val d = romFoldersDirty
        romFoldersDirty = false
        return d
    }
    var detectedTotalRamMb: Long = 4096L
        private set
    var detectedPrimaryAbi: String = "arm64-v8a"
        private set
    var isLowEndDevice: Boolean = false
        private set
    fun defaultSkinFor(system: ConsoleSystem): String = N64ConfigDefaults.defaultSkinFor(system)
    fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile = N64ConfigDefaults.defaultOverlayFor(system)
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        val appCtx = context.applicationContext
        appCtxRef = appCtx
        prefs = PreferenceManager.getDefaultSharedPreferences(appCtx)
        detectedPrimaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        isLowEndDevice = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        var loaded = loadCoreConfig()
        var dirty = false
        val badgeVer = prefs.getInt("ui_badge_defaults_version", 0)
        val coverVer = prefs.getInt("ui_cover_defaults_version", 0)
        if (badgeVer < 2) {
            loaded = loaded.copy(
                showPlatformBadge = false,
                showRegionBadge = true,
                showHardwareBadges = true,
                showRaBadge = true,
            )
            dirty = true
        }
        if (coverVer < 1) {
            loaded = loaded.copy(showLibretroCovers = true)
            dirty = true
        }
        if (dirty) {
            val sanitized = sanitizeCoreConfig(loaded)
            loaded = sanitized
            prefs.edit()
                .putString("core_config_json", json.encodeToString(sanitized))
                .putInt("ui_badge_defaults_version", 2)
                .putInt("ui_cover_defaults_version", 1)
                .apply()
        }
        coreConfigState.value = loaded
        _coreConfigFlow.value = loaded
        applyAppLanguage(loaded.appLanguage)
        ConsoleSystem.entries.forEach { sys ->
            skinStates.getValue(sys).value =
                prefs.getString("skin_${sys.name.lowercase()}", defaultSkinFor(sys)) ?: defaultSkinFor(sys)
            skinDimmingStates.getValue(sys).intValue =
                prefs.getInt("skin_dimming_${sys.name.lowercase()}", 100).coerceIn(30, 100)
            overlayStates.getValue(sys).value = loadOverlayProfile(sys)
        }
        romFoldersState.value = loadRomFolders()
        installedVulkanDriversState.value = loadInstalledVulkanDrivers()
        raHardcoreState.value = prefs.getBoolean("ra_hardcore", false)
        hiddenPauseTilesState.value = prefs.getStringSet("pause_menu_hidden_tiles", emptySet())?.toSet() ?: emptySet()
        pinnedPauseTilesState.value = prefs.getStringSet("pause_menu_pinned_tiles", emptySet())?.toSet() ?: emptySet()
        pauseTileOrderState.value = loadPauseTileOrder(appCtx)
        activeQuickSlotState.intValue = prefs.getInt("active_quick_slot", 1).coerceIn(1, 10)
        warmupAsync(appCtx)
    }
    suspend fun awaitWarmup() {
        warmupBarrier.await()
    }
    internal fun isInitialized(): Boolean = ::prefs.isInitialized
    fun warmupAsync(context: Context) {
        val appCtx = context.applicationContext
        if (!warmupStarted.compareAndSet(false, true)) return
        ioScope.launch {
            try {
                ensureBundledBiosExtracted(appCtx)
                detectDeviceCapabilities(appCtx)
                synchronized(coreConfigLock) {
                    var current = coreConfigState.value
                    var configDirty = false
                    val edit = prefs.edit()
                    var prefsDirty = false
                    if (current.optimizationProfile < 0) {
                        val autoProfile = if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
                        current = if (autoProfile == NativeCore.OPT_LITE) {
                            current.copy(
                                optimizationProfile = NativeCore.OPT_LITE,
                                rewindBufferMb = 4,
                                rewindInterval = 2,
                                audioInterpMode = NativeCore.INTERP_NEAREST,
                                runAheadFrames = 0,
                                resolutionScale = 1,
                            )
                        } else {
                            current.copy(optimizationProfile = NativeCore.OPT_BALANCED)
                        }
                        configDirty = true
                    }
                    val biosDir = N64BiosManager.bundledBiosDir(appCtx)
                    val ddIpl = File(biosDir, "64DD_IPL.bin")
                    val mupenIpl = File(biosDir, "Mupen64plus/IPL.n64")
                    val aleckZip = File(biosDir, "aleck64.zip")
                    if (!prefs.getBoolean("bios_n64_seeded_v3", false) ||
                        current.bios64ddIplPath.isBlank() || !File(current.bios64ddIplPath).isFile ||
                        current.biosAleck64Path.isBlank() || !File(current.biosAleck64Path).isFile
                    ) {
                        val nextDdPath = when {
                            current.bios64ddIplPath.isNotBlank() && File(current.bios64ddIplPath).isFile -> current.bios64ddIplPath
                            ddIpl.isFile -> ddIpl.absolutePath
                            mupenIpl.isFile -> mupenIpl.absolutePath
                            else -> current.bios64ddIplPath
                        }
                        val nextAleckPath = when {
                            current.biosAleck64Path.isNotBlank() && File(current.biosAleck64Path).isFile -> current.biosAleck64Path
                            aleckZip.isFile -> aleckZip.absolutePath
                            else -> current.biosAleck64Path
                        }
                        val nextPak1 = if (!prefs.getBoolean("bios_n64_seeded_v3", false) && current.pak1 == NativeCore.PAK_RUMBLE) {
                            NativeCore.PAK_MEMPAK
                        } else {
                            current.pak1
                        }
                        current = current.copy(
                            bios64ddIplPath = nextDdPath,
                            biosAleck64Path = nextAleckPath,
                            pak1 = nextPak1,
                            threadedRenderer = false,
                        )
                        edit.putBoolean("bios_n64_seeded_v1", true)
                            .putBoolean("bios_n64_seeded_v2", true)
                            .putBoolean("bios_n64_seeded_v3", true)
                        prefsDirty = true
                        configDirty = true
                    }
                    if (!current.updateChannel.equals("stable", ignoreCase = true)) {
                        current = current.copy(updateChannel = "stable")
                        configDirty = true
                    }
                    if (configDirty) {
                        val sanitized = sanitizeCoreConfig(current)
                        coreConfigState.value = sanitized
                        _coreConfigFlow.value = sanitized
                        edit.putString("core_config_json", json.encodeToString(sanitized))
                        prefsDirty = true
                    }
                    if (prefsDirty) {
                        edit.apply()
                    }
                }
                installedVulkanDriversState.value = loadInstalledVulkanDrivers()
                _cachedRomsFlow.value = getCachedRoms()
                _sgwInstalledMetaFlow.value = getSgwInstalledMeta()
            } finally {
                warmupBarrier.complete(Unit)
            }
        }
    }
    fun ensureBundledBiosExtracted(context: Context) = N64BiosManager.ensureBundledBiosExtracted(context)
    fun getBiosStatuses(context: Context): List<N64BiosEntryStatus> = N64BiosManager.getBiosStatuses(context)
    fun importCustomBios(context: Context, key: String, uri: Uri): Result<N64BiosEntryStatus> =
        N64BiosManager.importCustomBios(context, key, uri)
    fun resetBiosToBuiltIn(context: Context, key: String): N64BiosEntryStatus =
        N64BiosManager.resetBiosToBuiltIn(context, key)
    private fun detectDeviceCapabilities(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        if (am != null) {
            am.getMemoryInfo(mi)
            detectedTotalRamMb = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        }
        detectedPrimaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val profile = runCatching {
            com.stormn64.emulator.impl.DevicePerformanceProfiler.inspectDevice(context)
        }.getOrNull()
        val is32BitOnly = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        isLowEndDevice = profile?.recommendsLiteMode ?: (is32BitOnly || detectedTotalRamMb < 3200L || (am?.isLowRamDevice == true))
    }
    fun applyAppLanguage(tag: String) {
        val locales = if (tag.isBlank() || tag == "system") {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        if (AppCompatDelegate.getApplicationLocales() != locales) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
    fun getAppOrientation(): AppOrientation {
        if (!::prefs.isInitialized) return AppOrientation.AUTO
        return AppOrientation.fromPrefValue(coreConfigState.value.appOrientation)
    }
    fun setAppOrientation(orientation: AppOrientation) {
        if (!::prefs.isInitialized) return
        updateCoreConfig { it.copy(appOrientation = orientation.prefValue) }
    }
    fun getEffectiveOptimizationProfile(): Int {
        val p = coreConfigState.value.optimizationProfile
        return if (p in 0..3) p else if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
    }
    private fun sanitizeCoreConfig(cfg: N64CoreConfig): N64CoreConfig = N64ConfigDefaults.sanitizeCoreConfig(cfg)
    fun setConsoleSkinEnabled(enabled: Boolean) {
        if (enabled) {
            if (!coreConfigState.value.autoSkinBezelOrientation) {
                ConsoleSystem.entries.forEach { sys ->
                    val cur = getOverlayProfile(sys)
                    if (!cur.bezelStyle.equals("none", ignoreCase = true)) {
                        saveOverlayProfile(sys, cur.copy(bezelStyle = "none"))
                    }
                }
            }
            updateCoreConfig {
                it.copy(
                    consoleSkinEnabled = true,
                    aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                    depth3dMode = 0,
                )
            }
        } else {
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
        }
    }

    fun setAutoSkinBezelOrientation(enabled: Boolean, activeSystem: ConsoleSystem? = null) {
        if (enabled) {
            val targets = activeSystem?.let { listOf(it) } ?: ConsoleSystem.entries
            targets.forEach { sys ->
                val cur = getOverlayProfile(sys)
                if (cur.bezelStyle.isBlank() || cur.bezelStyle.equals("none", ignoreCase = true)) {
                    saveOverlayProfile(sys, cur.copy(bezelStyle = "hardware_art"))
                }
            }
            updateCoreConfig {
                it.copy(
                    autoSkinBezelOrientation = true,
                    consoleSkinEnabled = true,
                    aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                    depth3dMode = 0,
                )
            }
        } else {
            val bezelEnabled = false
            ConsoleSystem.entries.forEach { sys ->
                val cur = getOverlayProfile(sys)
                if (!cur.bezelStyle.equals("none", ignoreCase = true)) {
                    saveOverlayProfile(sys, cur.copy(bezelStyle = if (bezelEnabled) cur.bezelStyle else "none"))
                }
            }
            updateCoreConfig {
                it.copy(
                    autoSkinBezelOrientation = false,
                    consoleSkinEnabled = false,
                )
            }
        }
    }

    private fun loadCoreConfig(): N64CoreConfig {
        val raw = prefs.getString("core_config_json", null)
        if (!raw.isNullOrBlank()) {
            runCatching {
                val decoded = sanitizeCoreConfig(json.decodeFromString<N64CoreConfig>(raw))
                val directFlag = if (prefs.contains("sgw_direct_play_enabled")) {
                    prefs.getBoolean("sgw_direct_play_enabled", decoded.sgwDirectPlayEnabled)
                } else {
                    decoded.sgwDirectPlayEnabled
                }
                val autoSkinBezelFlag = if (prefs.contains("auto_skin_bezel_orientation")) {
                    prefs.getBoolean("auto_skin_bezel_orientation", decoded.autoSkinBezelOrientation)
                } else {
                    decoded.autoSkinBezelOrientation
                }
                return decoded.copy(sgwDirectPlayEnabled = directFlag, autoSkinBezelOrientation = autoSkinBezelFlag)
            }
        }
        return N64CoreConfig(
            sgwDirectPlayEnabled = prefs.getBoolean("sgw_direct_play_enabled", false),
            autoSkinBezelOrientation = prefs.getBoolean("auto_skin_bezel_orientation", false),
        )
    }

    fun updateCoreConfig(transform: (N64CoreConfig) -> N64CoreConfig) {
        synchronized(coreConfigLock) {
            val next = sanitizeCoreConfig(transform(coreConfigState.value))
            coreConfigState.value = next
            _coreConfigFlow.value = next
            prefs.edit()
                .putString("core_config_json", json.encodeToString(next))
                .putBoolean("sgw_direct_play_enabled", next.sgwDirectPlayEnabled)
                .putBoolean("auto_skin_bezel_orientation", next.autoSkinBezelOrientation)
                .apply()
        }
    }

    fun skinStateFor(system: ConsoleSystem) = skinStates.getValue(system)
    fun skinDimmingStateFor(system: ConsoleSystem) = skinDimmingStates.getValue(system)
    fun overlayStateFor(system: ConsoleSystem) = overlayStates.getValue(system)
    fun getSkinKey(system: ConsoleSystem): String = skinStates.getValue(system).value
    fun setSkinKey(system: ConsoleSystem, key: String) {
        skinStates.getValue(system).value = key
        prefs.edit().putString("skin_${system.name.lowercase()}", key).apply()
    }

    fun getSkinDimming(system: ConsoleSystem): Int = skinDimmingStates.getValue(system).intValue
    fun setSkinDimming(system: ConsoleSystem, percent: Int) {
        val clamped = percent.coerceIn(30, 100)
        skinDimmingStates.getValue(system).intValue = clamped
        prefs.edit().putInt("skin_dimming_${system.name.lowercase()}", clamped).apply()
    }

    private fun overlayPrefKey(system: ConsoleSystem): String =
        "n64_overlay_profile_v1_${system.name.lowercase()}"

    fun loadOverlayProfile(system: ConsoleSystem): SystemOverlayProfile {
        val raw = prefs.getString(overlayPrefKey(system), null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<SystemOverlayProfile>(raw) }.getOrNull()
            if (decoded != null) {
                if (decoded.layoutVersion < 14) {
                    val isCustom = decoded.layoutPreset.equals(OverlayLayoutPreset.CUSTOM.key, ignoreCase = true)
                    val migrated = decoded.copy(
                        layoutVersion = 14,
                        leftControlMode = decoded.effectiveLeftControlMode(),
                        portraitControls = if (isCustom) decoded.portraitControls else OrientationControlsLayout.defaultPortrait(system),
                        landscapeControls = if (isCustom) decoded.landscapeControls else OrientationControlsLayout.defaultLandscape(system),
                    )
                    prefs.edit().putString(overlayPrefKey(system), json.encodeToString(migrated)).apply()
                    return N64ConfigDefaults.normalizeOverlayProfile(system, migrated)
                }
                return N64ConfigDefaults.normalizeOverlayProfile(system, decoded)
            }
        }
        return defaultOverlayFor(system)
    }

    fun getOverlayProfile(system: ConsoleSystem): SystemOverlayProfile = overlayStates.getValue(system).value
    fun saveOverlayProfile(system: ConsoleSystem, profile: SystemOverlayProfile) {
        val normalized = N64ConfigDefaults.normalizeOverlayProfile(system, profile)
        overlayStates.getValue(system).value = normalized
        prefs.edit().putString(overlayPrefKey(system), json.encodeToString(normalized)).apply()
    }

    fun updateOverlayProfile(system: ConsoleSystem, transform: (SystemOverlayProfile) -> SystemOverlayProfile) {
        val next = transform(getOverlayProfile(system))
        if (!next.bezelStyle.equals("none", ignoreCase = true) && coreConfigState.value.consoleSkinEnabled && !coreConfigState.value.autoSkinBezelOrientation) {
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
        }
        saveOverlayProfile(system, next)
    }

    fun resetAllSettings() {
        val defaultCfg = sanitizeCoreConfig(
            N64CoreConfig(
                optimizationProfile = if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED,
            ),
        )
        synchronized(coreConfigLock) {
            coreConfigState.value = defaultCfg
            _coreConfigFlow.value = defaultCfg
            prefs.edit().putString("core_config_json", json.encodeToString(defaultCfg)).apply()
        }

        ConsoleSystem.entries.forEach { sys ->
            setSkinKey(sys, defaultSkinFor(sys))
            setSkinDimming(sys, 100)
            saveOverlayProfile(sys, defaultOverlayFor(sys))
        }
        resetKeyMappings()
        setHiddenPauseTiles(emptySet())
        setPinnedPauseTiles(emptySet())
        setPauseTileOrder(appCtxRef, emptyList())
        setActiveQuickSlot(1)
        applyAppLanguage(defaultCfg.appLanguage)
    }

    private fun loadRomFolders(): List<String> = N64StorageHelper.loadRomFolders(prefs)
    private fun saveRomFolders(list: List<String>) = N64StorageHelper.saveRomFolders(prefs, list)
    fun getRomFolders(): Set<String> = romFoldersState.value.toSet()
    fun getRomFoldersList(): List<String> = romFoldersState.value
    fun addRomFolder(uriString: String) {
        val trimmed = uriString.trim()
        if (trimmed.isBlank()) return
        val current = romFoldersState.value
        if (trimmed in current) return
        val next = current + trimmed
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun removeRomFolder(uriString: String) {
        val current = romFoldersState.value
        if (uriString !in current) return
        val next = current.filterNot { it == uriString }
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun getCloudSgwFavorites(): Set<String> {
        if (!::prefs.isInitialized) return emptySet()
        return prefs.getStringSet("sgw_cloud_favorites", null)?.toSet() ?: emptySet()
    }

    fun toggleCloudSgwFavorite(uriString: String): Boolean {
        if (!::prefs.isInitialized || uriString.isBlank()) return false
        val next = getCloudSgwFavorites().toMutableSet()
        val added = if (uriString in next) {
            next.remove(uriString)
            false
        } else {
            next.add(uriString)
            true
        }
        prefs.edit().putStringSet("sgw_cloud_favorites", next).apply()
        return added
    }

    fun getCachedRoms(): List<RomEntry> =
        if (!::prefs.isInitialized) emptyList() else N64StorageHelper.getCachedRoms(prefs, _cachedRomsFlow)
    fun saveCachedRoms(roms: List<RomEntry>) {
        if (::prefs.isInitialized) N64StorageHelper.saveCachedRoms(prefs, _cachedRomsFlow, roms)
    }
    fun pruneMissingCachedRoms(context: Context): List<RomEntry> =
        if (!::prefs.isInitialized) emptyList()
        else N64StorageHelper.pruneMissingCachedRoms(context, prefs, _cachedRomsFlow, _sgwInstalledMetaFlow)
    fun getCachedRaGameIds(): MutableMap<String, Int> {
        val raw = prefs.getString("ra_hash_gameid_cache_v1", null) ?: return mutableMapOf()
        return runCatching { json.decodeFromString<Map<String, Int>>(raw).toMutableMap() }.getOrDefault(mutableMapOf())
    }
    fun saveCachedRaGameIds(map: Map<String, Int>) {
        prefs.edit().putString("ra_hash_gameid_cache_v1", json.encodeToString(map)).apply()
    }
    fun getCheatsForRom(romKey: String): List<CheatItem> =
        if (!::prefs.isInitialized) emptyList() else N64StorageHelper.getCheatsForRom(prefs, romKey)
    fun saveCheatsForRom(romKey: String, cheats: List<CheatItem>) {
        if (::prefs.isInitialized) N64StorageHelper.saveCheatsForRom(prefs, romKey, cheats)
    }

    fun getRomFilter(): RomFilter {
        val name = prefs.getString("rom_filter", RomFilter.ALL.name) ?: RomFilter.ALL.name
        return runCatching { RomFilter.valueOf(name) }.getOrDefault(RomFilter.ALL)
    }

    fun setRomFilter(filter: RomFilter) {
        prefs.edit().putString("rom_filter", filter.name).apply()
    }

    fun getRomSortMode(): RomSortMode {
        val name = prefs.getString("rom_sort_mode", RomSortMode.TITLE.name) ?: RomSortMode.TITLE.name
        return runCatching { RomSortMode.valueOf(name) }.getOrDefault(RomSortMode.TITLE)
    }

    fun setRomSortMode(mode: RomSortMode) {
        prefs.edit().putString("rom_sort_mode", mode.name).apply()
    }

    fun getRomViewMode(): RomViewMode {
        val name = prefs.getString("rom_view_mode", RomViewMode.LIST.name) ?: RomViewMode.LIST.name
        return runCatching { RomViewMode.valueOf(name) }.getOrDefault(RomViewMode.LIST)
    }

    fun setRomViewMode(mode: RomViewMode) {
        prefs.edit().putString("rom_view_mode", mode.name).apply()
    }

    fun getKeyCodeForAction(action: PhysicalAction): Int {
        keyMapRevisionState.intValue
        return prefs.getInt("key_map_${action.name}", action.defaultKeyCode)
    }

    fun setKeyCodeForAction(action: PhysicalAction, keyCode: Int) {
        prefs.edit().putInt("key_map_${action.name}", keyCode).apply()
        keyMapRevisionState.intValue++
    }

    fun clearKeyCodeForAction(action: PhysicalAction) {
        prefs.edit().putInt("key_map_${action.name}", 0).apply()
        keyMapRevisionState.intValue++
    }

    fun clearAllKeyMappings() { prefs.edit().apply { PhysicalAction.entries.forEach { putInt("key_map_${it.name}", 0) } }.apply(); keyMapRevisionState.intValue++ }
    fun resetKeyMappings() { prefs.edit().apply { PhysicalAction.entries.forEach { remove("key_map_${it.name}") } }.apply(); keyMapRevisionState.intValue++ }
    fun getPlayerKeyCodeForAction(playerIndex: Int, action: PhysicalAction): Int {
        if (!::prefs.isInitialized) return action.defaultKeyCode
        return N64GamepadPortPrefs.getPlayerKeyCodeForAction(appCtxRef, playerIndex, action)
    }

    fun buildFastKeyMap(playerIndex: Int): Map<Int, PhysicalAction> {
        val map = HashMap<Int, PhysicalAction>(PhysicalAction.entries.size)
        for (action in PhysicalAction.entries) {
            val code = getPlayerKeyCodeForAction(playerIndex, action)
            if (code != 0) map[code] = action
        }
        return map
    }

    private fun setPauseStringSet(state: MutableState<Set<String>>, key: String, keys: Set<String>) {
        val copy = keys.toSet()
        state.value = copy
        if (::prefs.isInitialized) prefs.edit().putStringSet(key, copy).apply()
    }
    fun getHiddenPauseTiles(): Set<String> = if (::prefs.isInitialized) hiddenPauseTilesState.value else emptySet()
    fun setHiddenPauseTiles(keys: Set<String>) = setPauseStringSet(hiddenPauseTilesState, "pause_menu_hidden_tiles", keys)
    fun getPinnedPauseTiles(): Set<String> = if (::prefs.isInitialized) pinnedPauseTilesState.value else emptySet()
    fun setPinnedPauseTiles(keys: Set<String>) = setPauseStringSet(pinnedPauseTilesState, "pause_menu_pinned_tiles", keys)
    private fun loadPauseTileOrder(context: Context): List<String> {
        val raw = context.getSharedPreferences("storm_n64_ui_prefs", Context.MODE_PRIVATE).getString("pause_tile_order", "") ?: ""
        return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }
    fun setPauseTileOrder(context: Context, order: List<String>) {
        val copy = order.toList()
        pauseTileOrderState.value = copy
        val ed = context.getSharedPreferences("storm_n64_ui_prefs", Context.MODE_PRIVATE).edit()
        if (copy.isEmpty()) ed.remove("pause_tile_order") else ed.putString("pause_tile_order", copy.joinToString(","))
        ed.apply()
    }
    fun getActiveQuickSlot(): Int = if (::prefs.isInitialized) activeQuickSlotState.intValue else 1
    fun setActiveQuickSlot(slot: Int) {
        val clamped = slot.coerceIn(1, 10)
        activeQuickSlotState.intValue = clamped
        if (::prefs.isInitialized) prefs.edit().putInt("active_quick_slot", clamped).apply()
    }

    fun getRaUsername(): String { raStateRevision.intValue; return prefs.getString("ra_username", "") ?: "" }
    fun getRaToken(): String { raStateRevision.intValue; return prefs.getString("ra_token", "") ?: "" }
    fun isRaEnabled(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_enabled", true) }
    fun isRaHardcore(): Boolean = raHardcoreState.value
    fun isRaRichPresence(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_rich_presence", true) }
    fun isRaEncore(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_encore", false) }
    fun isRaUnofficial(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_unofficial", false) }
    fun isRaNotifications(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_notifications", true) }
    fun isRaOfflineSoftcore(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_offline_softcore", true) }
    fun isRaChallengeIndicators(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_challenge_indicators", true) }
    fun isRaProgressIndicators(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_progress_indicators", true) }
    fun isRaLeaderboardIndicators(): Boolean { raStateRevision.intValue; return prefs.getBoolean("ra_leaderboard_indicators", true) }
    fun isLeaderboardPopupsEnabled(): Boolean = isRaLeaderboardIndicators()
    fun getRaNotifPosition(): String { raStateRevision.intValue; return prefs.getString("ra_notif_position", "top") ?: "top" }
    fun getRaNotifStyle(): String { raStateRevision.intValue; return prefs.getString("ra_notif_style", "detailed") ?: "detailed" }
    fun getRaNotifSound(): String { raStateRevision.intValue; return prefs.getString("ra_notif_sound", "chime") ?: "chime" }
    fun getRaPendingQueueCount(): Int = runCatching { JSONArray(getRaPendingQueueJson()).length() }.getOrDefault(0)
    fun getRaPoints(): Int { raStateRevision.intValue; return prefs.getInt("ra_points", 0) }
    fun getRaSoftcorePoints(): Int { raStateRevision.intValue; return prefs.getInt("ra_softcore_points", 0) }
    fun getRaRank(): Int { raStateRevision.intValue; return prefs.getInt("ra_rank", 0) }
    fun getRaMotto(): String { raStateRevision.intValue; return prefs.getString("ra_motto", "") ?: "" }
    fun setRaCredentials(username: String, token: String) { prefs.edit().putString("ra_username", username).putString("ra_token", token).apply(); raStateRevision.intValue++ }
    fun setRaProfileStats(points: Int, softcorePoints: Int, rank: Int, motto: String) { prefs.edit().putInt("ra_points", points).putInt("ra_softcore_points", softcorePoints).putInt("ra_rank", rank).putString("ra_motto", motto).apply(); raStateRevision.intValue++ }
    fun setRaEnabled(v: Boolean) { prefs.edit().putBoolean("ra_enabled", v).apply(); raStateRevision.intValue++ }
    fun setRaHardcore(v: Boolean) { raHardcoreState.value = v; prefs.edit().putBoolean("ra_hardcore", v).apply(); raStateRevision.intValue++ }
    fun setRaRichPresence(v: Boolean) { prefs.edit().putBoolean("ra_rich_presence", v).apply(); raStateRevision.intValue++ }
    fun setRaEncore(v: Boolean) { prefs.edit().putBoolean("ra_encore", v).apply(); raStateRevision.intValue++ }
    fun setRaUnofficial(v: Boolean) { prefs.edit().putBoolean("ra_unofficial", v).apply(); raStateRevision.intValue++ }
    fun setRaNotifications(v: Boolean) { prefs.edit().putBoolean("ra_notifications", v).apply(); raStateRevision.intValue++ }
    fun setRaOfflineSoftcore(v: Boolean) { prefs.edit().putBoolean("ra_offline_softcore", v).apply(); raStateRevision.intValue++ }
    fun setRaChallengeIndicators(v: Boolean) { prefs.edit().putBoolean("ra_challenge_indicators", v).apply(); raStateRevision.intValue++ }
    fun setRaProgressIndicators(v: Boolean) { prefs.edit().putBoolean("ra_progress_indicators", v).apply(); raStateRevision.intValue++ }
    fun setRaLeaderboardIndicators(v: Boolean) { prefs.edit().putBoolean("ra_leaderboard_indicators", v).apply(); raStateRevision.intValue++ }
    fun setLeaderboardPopupsEnabled(v: Boolean) = setRaLeaderboardIndicators(v)
    fun setRaNotifPosition(v: String) { prefs.edit().putString("ra_notif_position", v).apply(); raStateRevision.intValue++ }
    fun setRaNotifStyle(v: String) { prefs.edit().putString("ra_notif_style", v).apply(); raStateRevision.intValue++ }
    fun setRaNotifSound(v: String) { prefs.edit().putString("ra_notif_sound", v).apply(); raStateRevision.intValue++ }
    fun getRaPendingQueueJson(): String { raStateRevision.intValue; return N64StorageHelper.getRaPendingQueueJson(prefs) }
    fun saveRaPendingQueueJson(jsonArrayStr: String) { prefs.edit().putString("ra_pending_queue", jsonArrayStr).apply(); raStateRevision.intValue++ }
    fun clearRaPendingQueue() { prefs.edit().remove("ra_pending_queue").apply(); raStateRevision.intValue++ }
    fun clearRaAccount() { prefs.edit().remove("ra_username").remove("ra_token").remove("ra_points").remove("ra_softcore_points").remove("ra_rank").remove("ra_motto").apply(); raStateRevision.intValue++ }
    fun getSkippedUpdateVersion(): String = prefs.getString("skipped_update_version", "") ?: ""
    fun setSkippedUpdateVersion(ver: String) { prefs.edit().putString("skipped_update_version", ver).apply() }
    fun getSgwInstalledMeta(): Map<String, SgwInstalledMeta> = if (!::prefs.isInitialized) emptyMap() else N64StorageHelper.getSgwInstalledMeta(prefs, _sgwInstalledMetaFlow)
    fun putSgwInstalledMeta(meta: SgwInstalledMeta) = saveSgwInstalledMeta(meta)
    fun saveSgwInstalledMeta(meta: SgwInstalledMeta) { if (::prefs.isInitialized) N64StorageHelper.saveSgwInstalledMeta(prefs, _sgwInstalledMetaFlow, meta) }
    fun saveSgwInstalledMetaMap(map: Map<String, SgwInstalledMeta>) { if (::prefs.isInitialized) N64StorageHelper.saveSgwInstalledMetaMap(prefs, _sgwInstalledMetaFlow, map) }
    fun removeSgwInstalledMeta(uriString: String) { if (::prefs.isInitialized) N64StorageHelper.removeSgwInstalledMeta(prefs, _sgwInstalledMetaFlow, uriString) }
    private fun loadInstalledVulkanDrivers(): List<InstalledVulkanDriver> = N64StorageHelper.loadInstalledVulkanDrivers(prefs)
    fun getInstalledVulkanDrivers(): List<InstalledVulkanDriver> = if (!::prefs.isInitialized) emptyList() else installedVulkanDriversState.value
    fun saveInstalledVulkanDrivers(drivers: List<InstalledVulkanDriver>) { installedVulkanDriversState.value = drivers; prefs.edit().putString("installed_vulkan_drivers", json.encodeToString(drivers)).commit() }
    fun getFsrSharpness(): Int = coreConfigState.value.fsrSharpness.coerceIn(0, 100)
    fun getFsrQualityMode(): Int = coreConfigState.value.fsrQualityMode.coerceIn(0, 5)
    fun isFrameGenerationEnabled(): Boolean = coreConfigState.value.frameGenerationEnabled
    fun exportAllPrefsJson(): String = buildString {
        appendLine("{")
        ConsoleSystem.entries.forEach { sys -> appendLine("  \"skin_${sys.name.lowercase()}\": \"${getSkinKey(sys)}\",") }
        appendLine("  \"coreConfig\": ${json.encodeToString(coreConfigState.value)}")
        append("}")
    }
}
