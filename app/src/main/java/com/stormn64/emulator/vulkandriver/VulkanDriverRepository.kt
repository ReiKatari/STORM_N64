package com.stormn64.emulator.vulkandriver

import android.content.Context
import com.stormn64.emulator.BuildConfig
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object VulkanDriverRepository {
    private const val CACHE_TTL_MS = 30L * 60L * 1000L
    private const val RELEASES_PER_PAGE = 12
    private const val MAX_CONCURRENT_REQUESTS = 4
    val USER_AGENT: String
        get() = "STORM-N64/${BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V")} (Android)"

    const val LATEST_STORM_DRIVER_VERSION = "13.0.0"
    private const val LATEST_STORM_DRIVER_DATE = "2026-12-01"
    private const val LATEST_STORM_DRIVER_SIZE_BYTES = 10453646L

    fun stormDriverMirrorsFor(tagName: String, assetName: String): List<String> {
        val cleanTag = tagName.trim().removePrefix("v").removePrefix("V").ifBlank { LATEST_STORM_DRIVER_VERSION }
        val cleanAsset = assetName.trim().ifBlank { "STORM_DRIVER_${cleanTag}.zip" }
        return listOf(
            "https://stormgamesworld.ru/uploads/programs/STORM_DRIVER/$cleanAsset",
            "https://github.com/ReiKatari/STORM_DRIVER/releases/download/$cleanTag/$cleanAsset",
            "https://media.githubusercontent.com/media/ReiKatari/STORM_GAMES_WORLD/main/Files/$cleanAsset",
            "https://github.com/ReiKatari/STORM_GAMES_WORLD/raw/main/Files/$cleanAsset",
        ).distinct()
    }

    val STORM_DRIVER_MIRRORS: List<String> = stormDriverMirrorsFor(
        LATEST_STORM_DRIVER_VERSION,
        "STORM_DRIVER_${LATEST_STORM_DRIVER_VERSION}.zip",
    )

    val ALL_REPOSITORIES: List<VulkanDriverRepoSpec> = listOf(
        VulkanDriverRepoSpec(
            id = "storm_driver",
            displayName = "STORM DRIVER",
            repoPath = "ReiKatari/STORM_DRIVER",
            category = DriverRepoCategory.STORM,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "kimchi",
            displayName = "KIMCHI Turnip Drivers",
            repoPath = "K11MCH1/AdrenoToolsDrivers",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "balemuni",
            displayName = "Balemuni Turnip (Apex)",
            repoPath = "Balemuni/Balemunis-Aurora",
            category = DriverRepoCategory.TURNIP,
            useTagName = false,
            sortByPublishTime = false,
        ),
        VulkanDriverRepoSpec(
            id = "mrpurple",
            displayName = "Mr. Purple Turnip",
            repoPath = "MrPurple666/purple-turnip",
            category = DriverRepoCategory.TURNIP,
            useTagName = false,
            sortByPublishTime = false,
        ),
        VulkanDriverRepoSpec(
            id = "weabchan",
            displayName = "Weab-Chan Freedreno CI",
            repoPath = "Weab-chan/freedreno_turnip-CI",
            category = DriverRepoCategory.TURNIP,
            useTagName = false,
            sortByPublishTime = false,
        ),
        VulkanDriverRepoSpec(
            id = "whitebelyash",
            displayName = "Whitebelyash Turnip Hub",
            repoPath = "whitebelyash/freedreno_turnip-CI",
            category = DriverRepoCategory.TURNIP,
            useTagName = false,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "crueter_8elite",
            displayName = "GameHub Adreno 8xx",
            repoPath = "crueter/GameHub-8Elite-Drivers",
            category = DriverRepoCategory.QUALCOMM_8XX,
            useTagName = false,
            sortByPublishTime = false,
        ),
        VulkanDriverRepoSpec(
            id = "amaral",
            displayName = "Amaral Adreno Tools",
            repoPath = "rickamaral94/Amaral-Adreno-Tools",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "winnative",
            displayName = "WinNative Drivers",
            repoPath = "WinNative-Emu/Drivers",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "ak_turnip",
            displayName = "AK-Turnip (Mesa Unified)",
            repoPath = "aydar-kamaltdinov/mesa-unified",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "stevenmx_ci",
            displayName = "StevenMX Turnip CI",
            repoPath = "StevenMXZ/freedreno_turnip-CI",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "the412banner",
            displayName = "The412Banner Nightly Turnip",
            repoPath = "The412Banner/Banners-Turnip",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "vauzi_710",
            displayName = "Vauzi-17 Adreno 710 / 720 / 722 Turnip",
            repoPath = "Vauzi-17/710",
            category = DriverRepoCategory.ADRENO_710,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "stevenmx_tools",
            displayName = "StevenMXZ Adreno Tools",
            repoPath = "StevenMXZ/Adreno-Tools-Drivers",
            category = DriverRepoCategory.TURNIP,
            useTagName = true,
            sortByPublishTime = true,
        ),
        VulkanDriverRepoSpec(
            id = "malisx2",
            displayName = "malisx2 (Arm Mali PanVK)",
            repoPath = "bmdhacks/malisx2",
            category = DriverRepoCategory.ALL,
            useTagName = true,
            sortByPublishTime = true,
        ),
    )

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(40, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun readGraphicsTelemetry(context: Context): GraphicsTelemetry =
        VulkanGpuDetector.readGraphicsTelemetry(context)

    fun detectGpuProfile(context: Context): GpuDeviceProfile =
        VulkanGpuDetector.detectGpuProfile(context)

    fun getRecommendedDriverDisplayTitle(
        subFamily: AdrenoSubFamily,
        malisx2Supported: Boolean = false,
    ): String? = VulkanGpuDetector.getRecommendedDriverDisplayTitle(subFamily, malisx2Supported)

    fun getRecommendedRepoIds(profile: GpuDeviceProfile): List<String> =
        VulkanGpuDetector.getRecommendedRepoIds(profile)

    fun isRepoSupportedOnDevice(repoId: String, profile: GpuDeviceProfile): Boolean =
        VulkanGpuDetector.isRepoSupportedOnDevice(repoId, profile)

    fun isAssetSupportedOnDevice(
        repoId: String,
        releaseTitle: String,
        tagName: String,
        assetName: String,
        profile: GpuDeviceProfile,
    ): Boolean = VulkanGpuDetector.isAssetSupportedOnDevice(repoId, releaseTitle, tagName, assetName, profile)

    fun isDriverCompatibleWithCurrentGpu(
        driverName: String,
        description: String? = null,
        version: String? = null,
        sourceRepo: String? = null,
        profile: GpuDeviceProfile,
    ): Boolean = VulkanGpuDetector.isDriverCompatibleWithCurrentGpu(driverName, description, version, sourceRepo, profile)

    fun isDriverPotentiallyIncompatibleWithAdreno8xx(
        driverName: String,
        description: String? = null,
        version: String? = null,
        subFamily: AdrenoSubFamily,
    ): Boolean = VulkanGpuDetector.isDriverPotentiallyIncompatibleWithAdreno8xx(driverName, description, version, subFamily)

    fun filterRecommendedGroups(groups: List<VulkanDriverRepoGroup>, profile: GpuDeviceProfile): List<VulkanDriverRepoGroup> =
        VulkanGpuDetector.filterRecommendedGroups(groups, profile)

    private fun cacheRoot(context: Context): File =
        File(context.cacheDir, "vulkan_driver_repos").apply { mkdirs() }

    private fun cacheJsonFile(context: Context, repoId: String): File =
        File(cacheRoot(context), "$repoId.json")

    private fun cacheEtagFile(context: Context, repoId: String): File =
        File(cacheRoot(context), "$repoId.etag")

    private fun invalidateStaleStormCacheIfNeeded(context: Context, spec: VulkanDriverRepoSpec, jsonFile: File): Boolean {
        if (spec.id != "storm_driver" || !jsonFile.isFile) return false
        val raw = runCatching { jsonFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (!raw.contains(LATEST_STORM_DRIVER_VERSION)) {
            runCatching { jsonFile.delete() }
            runCatching { cacheEtagFile(context, spec.id).delete() }
            return true
        }
        return false
    }

    fun getCachedAllRepositories(context: Context): List<VulkanDriverRepoGroup> {
        return ALL_REPOSITORIES.map { spec ->
            val file = cacheJsonFile(context, spec.id)
            val invalidated = invalidateStaleStormCacheIfNeeded(context, spec, file)
            if (!invalidated && file.isFile && file.length() >= 2L) {
                val parsed = runCatching {
                    parseReleasesJson(spec, file.readText(Charsets.UTF_8), isOfflineFallback = false)
                }.getOrNull()
                if (parsed != null) {
                    return@map VulkanDriverRepoGroup(
                        spec = spec,
                        releases = parsed.ifEmpty { getOfflineFallbackForRepo(spec) },
                        isLoading = false,
                        fromCache = true,
                    )
                }
            }
            VulkanDriverRepoGroup(
                spec = spec,
                releases = getOfflineFallbackForRepo(spec),
                isLoading = true,
                fromCache = false,
            )
        }
    }

    suspend fun fetchAllRepositories(context: Context, forceRefresh: Boolean = false): List<VulkanDriverRepoGroup> =
        withContext(Dispatchers.IO) {
            val semaphore = Semaphore(MAX_CONCURRENT_REQUESTS)
            coroutineScope {
                ALL_REPOSITORIES.map { spec ->
                    async {
                        semaphore.withPermit {
                            fetchSingleRepository(context, spec, forceRefresh)
                        }
                    }
                }.awaitAll()
            }
        }

    suspend fun fetchSingleRepository(
        context: Context,
        spec: VulkanDriverRepoSpec,
        forceRefresh: Boolean = false,
    ): VulkanDriverRepoGroup = withContext(Dispatchers.IO) {
        val jsonFile = cacheJsonFile(context, spec.id)
        val etagFile = cacheEtagFile(context, spec.id)
        val now = System.currentTimeMillis()
        invalidateStaleStormCacheIfNeeded(context, spec, jsonFile)

        if (!forceRefresh && jsonFile.isFile && (now - jsonFile.lastModified() < CACHE_TTL_MS)) {
            val cached = runCatching {
                parseReleasesJson(spec, jsonFile.readText(Charsets.UTF_8), isOfflineFallback = false)
            }.getOrNull()
            if (cached != null) {
                return@withContext VulkanDriverRepoGroup(
                    spec = spec,
                    releases = cached.ifEmpty { getOfflineFallbackForRepo(spec) },
                    isLoading = false,
                    fromCache = true,
                )
            }
        }

        val apiUrl = "https://api.github.com/repos/${spec.repoPath}/releases?per_page=$RELEASES_PER_PAGE"
        val requestBuilder = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github.v3+json")
            .header("User-Agent", USER_AGENT)

        if (!forceRefresh && etagFile.isFile && jsonFile.isFile) {
            val etag = etagFile.readText(Charsets.UTF_8).trim()
            if (etag.isNotEmpty()) {
                requestBuilder.header("If-None-Match", etag)
            }
        }

        val networkAttempt = runCatching {
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == 304 && jsonFile.isFile) {
                    jsonFile.setLastModified(now)
                    val cached = parseReleasesJson(spec, jsonFile.readText(Charsets.UTF_8), isOfflineFallback = false)
                    return@use VulkanDriverRepoGroup(
                        spec = spec,
                        releases = if (cached.isNotEmpty()) cached else getOfflineFallbackForRepo(spec),
                        isLoading = false,
                        fromCache = true,
                    )
                }

                if (!response.isSuccessful) {
                    throw IllegalStateException(StormN64Application.appString(R.string.err_http_fmt, response.code))
                }

                val bodyText = response.body?.string().orEmpty()
                if (bodyText.isBlank()) {
                    throw IllegalStateException(StormN64Application.appString(R.string.err_empty_body))
                }

                val parsed = parseReleasesJson(spec, bodyText, isOfflineFallback = false)
                jsonFile.writeText(bodyText, Charsets.UTF_8)
                response.header("ETag")?.takeIf { it.isNotBlank() }?.let { etag ->
                    etagFile.writeText(etag, Charsets.UTF_8)
                }
                VulkanDriverRepoGroup(
                    spec = spec,
                    releases = parsed.ifEmpty { getOfflineFallbackForRepo(spec) },
                    isLoading = false,
                    fromCache = false,
                )
            }
        }

        networkAttempt.getOrElse { err ->
            val staleCached = if (jsonFile.isFile) {
                runCatching {
                    parseReleasesJson(spec, jsonFile.readText(Charsets.UTF_8), isOfflineFallback = false)
                }.getOrNull()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
            val fallback = staleCached ?: getOfflineFallbackForRepo(spec)
            VulkanDriverRepoGroup(
                spec = spec,
                releases = fallback,
                isLoading = false,
                fromCache = staleCached != null,
                error = if (fallback.isEmpty()) err.message else null,
            )
        }
    }

    private fun parseSemverScore(raw: String): Long {
        val m = Regex("""(\d+)\.(\d+)(?:\.(\d+))?""").find(raw) ?: return 0L
        val major = m.groupValues[1].toLongOrNull() ?: 0L
        val minor = m.groupValues[2].toLongOrNull() ?: 0L
        val patch = m.groupValues[3].toLongOrNull() ?: 0L
        return (major shl 32) or (minor shl 16) or patch
    }

    internal fun parseReleasesJson(
        spec: VulkanDriverRepoSpec,
        jsonText: String,
        isOfflineFallback: Boolean,
    ): List<VulkanDriverRelease> {
        fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()
        fun JsonObject.bool(key: String, default: Boolean = false): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull ?: default
        fun JsonObject.lng(key: String, default: Long = 0L): Long = (this[key] as? JsonPrimitive)?.longOrNull ?: default

        val array = Json.parseToJsonElement(jsonText).jsonArray
        val rawList = mutableListOf<Pair<Long, VulkanDriverRelease>>()

        for (i in 0 until array.size) {
            val obj = array[i] as? JsonObject ?: continue
            if (obj.bool("draft", false)) continue

            val tagName = obj.str("tag_name").trim()
            val releaseName = obj.str("name").trim()
            val title = if (spec.useTagName) {
                tagName.ifEmpty { releaseName }
            } else {
                releaseName.ifEmpty { tagName }
            }.ifEmpty { spec.displayName }

            val publishedRaw = obj.str("published_at").trim()
            val publishedEpoch = parseIsoDateEpoch(publishedRaw)
            val publishedDate = publishedRaw.take(10)
            val notes = obj.str("body").trim()

            val assetsJson = obj["assets"] as? JsonArray ?: continue
            val assets = mutableListOf<VulkanDriverAsset>()
            for (j in 0 until assetsJson.size) {
                val assetObj = assetsJson[j] as? JsonObject ?: continue
                val assetName = assetObj.str("name").trim()
                val downloadUrl = assetObj.str("browser_download_url").trim()
                val sizeBytes = assetObj.lng("size", 0L)
                if (assetName.isEmpty() || downloadUrl.isEmpty()) continue
                if (!isSupportedDriverArchiveName(assetName, spec.id)) continue

                val extraMirrors = if (spec.id == "storm_driver") {
                    stormDriverMirrorsFor(tagName.ifBlank { title }, assetName)
                } else {
                    emptyList()
                }
                assets.add(
                    VulkanDriverAsset(
                        name = assetName,
                        downloadUrl = downloadUrl,
                        sizeBytes = sizeBytes,
                        mirrorUrls = extraMirrors,
                    )
                )
            }
            if (assets.isEmpty()) continue

            rawList.add(
                publishedEpoch to VulkanDriverRelease(
                    id = "${spec.id}:${obj.lng("id", i.toLong())}",
                    repoId = spec.id,
                    repoDisplayName = spec.displayName,
                    title = title,
                    tagName = tagName,
                    publishedAt = publishedDate,
                    releaseNotes = notes,
                    assets = assets,
                    isFromOfflineFallback = isOfflineFallback,
                )
            )
        }

        return when {
            spec.id == "storm_driver" -> rawList
                .sortedWith(
                    compareByDescending<Pair<Long, VulkanDriverRelease>> { (_, rel) ->
                        parseSemverScore(rel.tagName.ifBlank { rel.title })
                    }.thenByDescending { it.first },
                )
                .map { it.second }
            spec.sortByPublishTime -> rawList.sortedByDescending { it.first }.map { it.second }
            else -> rawList.map { it.second }
        }
    }

    private fun isSupportedDriverArchiveName(name: String, repoId: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        if (repoId == "malisx2") {
            return lower.startsWith("malisx2-") &&
                lower.endsWith(".zip") &&
                !lower.endsWith(".sha256.zip") &&
                !lower.contains("source")
        }
        if (!lower.endsWith(".zip") && !lower.endsWith(".adpkg.zip") && !lower.endsWith(".adpkg")) {
            return false
        }
        return !lower.endsWith(".sha256.zip") && !lower.contains("source")
    }

    private fun parseIsoDateEpoch(isoDate: String): Long {
        if (isoDate.isBlank()) return 0L
        return runCatching {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            fmt.parse(isoDate)?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun getOfflineFallbackForRepo(spec: VulkanDriverRepoSpec): List<VulkanDriverRelease> {
        return when (spec.id) {
            "storm_driver" -> listOf(
                VulkanDriverRelease(
                    id = "offline:storm_driver:$LATEST_STORM_DRIVER_VERSION",
                    repoId = spec.id,
                    repoDisplayName = spec.displayName,
                    title = "STORM DRIVER $LATEST_STORM_DRIVER_VERSION",
                    tagName = LATEST_STORM_DRIVER_VERSION,
                    publishedAt = LATEST_STORM_DRIVER_DATE,
                    releaseNotes = StormN64Application.appString(R.string.vk_storm_driver_desc),
                    assets = listOf(
                        VulkanDriverAsset(
                            name = "STORM_DRIVER_${LATEST_STORM_DRIVER_VERSION}.zip",
                            downloadUrl = STORM_DRIVER_MIRRORS.first(),
                            sizeBytes = LATEST_STORM_DRIVER_SIZE_BYTES,
                            mirrorUrls = STORM_DRIVER_MIRRORS.drop(1),
                        )
                    ),
                    isFromOfflineFallback = true,
                )
            )
            "malisx2" -> listOf(
                VulkanDriverRelease(
                    id = "offline:malisx2:v0.7.0",
                    repoId = spec.id,
                    repoDisplayName = spec.displayName,
                    title = "malisx2 0.7.0 (Arm Mali PanVK)",
                    tagName = "v0.7.0",
                    publishedAt = "2026-04-06",
                    releaseNotes = "Open-source Mesa PanVK Vulkan driver for Arm Mali Bifrost v7, Valhall v9-v11, and 5th Gen v12/v13 GPUs (bmdhacks/malisx2).",
                    assets = listOf(
                        VulkanDriverAsset(
                            name = "malisx2-0.7.0-7ff78affed.zip",
                            downloadUrl = "https://github.com/bmdhacks/malisx2/releases/download/v0.7.0/malisx2-0.7.0-7ff78affed.zip",
                            sizeBytes = 4249412L,
                        )
                    ),
                    isFromOfflineFallback = true,
                )
            )
            else -> emptyList()
        }
    }
}
