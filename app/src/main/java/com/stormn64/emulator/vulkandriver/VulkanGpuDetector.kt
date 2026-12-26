package com.stormn64.emulator.vulkandriver

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application
import com.stormn64.emulator.data.N64Prefs
import ru.stormgames.n64.NativeCore
import java.io.File
import java.util.Locale

internal object VulkanGpuDetector {
    private val MALI_MODEL_REGEX = Regex("(?:mali|immortalis)?[^a-z0-9]*(t\\d{2,4}|g\\d{2,3}(?:ae)?)")
    private val ADRENO_710_TOKEN_REGEX = Regex("(^|[^a-z0-9])(a?710|a?720|a?722|adreno[_\\s-]*(710|720|722))([^a-z0-9]|$)")
    private val ADRENO_8XX_TOKEN_REGEX = Regex("(^|[^a-z0-9])(825|829|830|840|845|850|a830|a840|a8xx|gen8|8elite|sm8750|sm8850)([^a-z0-9]|$)")

    fun readGraphicsTelemetry(context: Context): GraphicsTelemetry {
        val drvPath = runCatching { N64Prefs.coreConfigState.value.customVulkanDriverPath }.getOrDefault("")
        val natDir = context.applicationInfo?.nativeLibraryDir.orEmpty()
        val tmpDir = context.cacheDir?.absolutePath.orEmpty()
        val rawVk = runCatching { NativeCore.nativeGetVulkanInfoWithDriver(drvPath, natDir, tmpDir) }
            .getOrElse { runCatching { NativeCore.nativeGetVulkanInfo() }.getOrDefault("") }
            .trim()
        val parts = rawVk.split('|')
        val gpuName = parts.getOrNull(0)?.trim().orEmpty()
        val devApi = parts.getOrNull(1)?.trim().orEmpty()
        val instApi = parts.getOrNull(2)?.trim().orEmpty()
        val driverInfo = parts.getOrNull(3)?.trim().orEmpty()
        val vkSupported = gpuName.isNotBlank() || devApi.isNotBlank()

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val amGles = am?.deviceConfigurationInfo?.glEsVersion?.trim().orEmpty()
        val nativeGles = runCatching { NativeCore.nativeGetGlesVersion() }.getOrDefault("").trim()
        val nativeVerMatch = Regex("""\b([0-9]+\.[0-9]+(?:\.[0-9]+)?)\b""").find(nativeGles)?.groupValues?.getOrNull(1).orEmpty()
        val glesVer = when {
            nativeVerMatch.isNotBlank() && nativeVerMatch.startsWith("3") -> nativeVerMatch
            amGles.isNotBlank() -> amGles
            nativeVerMatch.isNotBlank() -> nativeVerMatch
            else -> "3.0"
        }

        return GraphicsTelemetry(
            vulkanSupported = vkSupported,
            gpuName = gpuName,
            vulkanDeviceApi = devApi,
            vulkanInstanceApi = instApi,
            driverInfo = driverInfo,
            glesVersion = glesVer,
        )
    }

    private fun readSysfsGpuModel(): String {
        return listOf(
            "/sys/class/kgsl/kgsl-3d0/gpu_model",
            "/sys/class/kgsl/kgsl-3d0/gpu_model_name",
            "/sys/class/misc/mali0/device/gpuinfo",
            "/proc/gpuinfo",
        ).firstNotNullOfOrNull { path ->
            runCatching {
                File(path).takeIf { it.isFile }?.readText()?.takeIf { it.isNotBlank() }
            }.getOrNull()
        }.orEmpty().trim()
    }

    private fun readSocModel(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty()
        } else {
            ""
        }
    }

    private fun hasMaliKbaseKernel(): Boolean =
        File("/dev/mali0").exists() || File("/sys/class/misc/mali0").exists()

    private fun detectPanfrostKernel(): Boolean = runCatching {
        if (File("/dev/panfrost").exists() || File("/dev/panthor").exists() ||
            File("/sys/module/panfrost").exists() || File("/sys/module/panthor").exists()
        ) {
            return@runCatching true
        }
        val dri = File("/sys/class/drm")
        if (!dri.isDirectory) return@runCatching false
        dri.listFiles().orEmpty().any { card ->
            val drv = File(card, "device/driver").canonicalPath.lowercase(Locale.ROOT)
            drv.contains("panfrost") || drv.contains("panthor")
        }
    }.getOrDefault(false)

    private fun is64BitArmProcess(): Boolean {
        val is64 = runCatching { Process.is64Bit() }.getOrDefault(false)
        return is64 && Build.SUPPORTED_64_BIT_ABIS.orEmpty().any { it.equals("arm64-v8a", ignoreCase = true) }
    }

    private fun isKnownNonAdrenoName(nameLower: String): Boolean {
        if (nameLower.isBlank()) return false
        return nameLower.contains("mali") ||
            nameLower.contains("immortalis") ||
            nameLower.contains("xclipse") ||
            nameLower.contains("powervr") ||
            nameLower.contains("rogue") ||
            nameLower.contains("b-series") ||
            nameLower.contains("maleoon") ||
            nameLower.contains("swiftshader") ||
            nameLower.contains("llvmpipe") ||
            nameLower.contains("virgl") ||
            nameLower.contains("tegra") ||
            nameLower.contains("nvidia") ||
            nameLower.contains("radeon") ||
            nameLower.contains("intel")
    }

    private fun isAdrenoDevice(vkName: String): Boolean {
        val vkLower = vkName.lowercase(Locale.ROOT)
        if (isKnownNonAdrenoName(vkLower)) return false
        if (vkLower.contains("adreno")) return true

        val sysfsModel = readSysfsGpuModel().lowercase(Locale.ROOT)
        if (isKnownNonAdrenoName(sysfsModel)) return false
        if (sysfsModel.contains("adreno")) return true

        val hardware = Build.HARDWARE.orEmpty().lowercase(Locale.ROOT)
        val soc = readSocModel().lowercase(Locale.ROOT)
        if (hardware.startsWith("mt") ||
            hardware.contains("exynos") ||
            hardware.contains("samsung") ||
            hardware.contains("kirin") ||
            hardware.contains("s5e") ||
            hardware.contains("tensor") ||
            hardware.contains("ranchu") ||
            hardware.contains("goldfish") ||
            soc.startsWith("mt") ||
            soc.contains("dimensity") ||
            soc.contains("exynos") ||
            soc.contains("tensor") ||
            soc.contains("kirin") ||
            hasMaliKbaseKernel()
        ) {
            return false
        }

        if (File("/sys/class/kgsl/kgsl-3d0").exists()) return true

        return hardware == "qcom" ||
            hardware.contains("qualcomm") ||
            soc.startsWith("sm") ||
            soc.startsWith("sdm") ||
            soc.startsWith("qcm") ||
            soc.startsWith("qcs")
    }

    private fun detectAdrenoSubFamily(vkName: String): AdrenoSubFamily {
        if (!isAdrenoDevice(vkName)) return AdrenoSubFamily.NON_ADRENO

        val vkDevice = vkName.lowercase(Locale.ROOT)
        val sysfs = readSysfsGpuModel().lowercase(Locale.ROOT)
        val combinedModel = "$vkDevice $sysfs".trim()
        val soc = readSocModel().lowercase(Locale.ROOT)
        val hardware = Build.HARDWARE.orEmpty().lowercase(Locale.ROOT)
        val board = Build.BOARD.orEmpty().lowercase(Locale.ROOT)

        if (soc.contains("7635") || hardware.contains("volcano") || board.contains("volcano") || combinedModel.contains("810")) {
            return AdrenoSubFamily.ADRENO_710_720
        }

        if (soc.contains("8850") ||
            soc.contains("8845") ||
            soc.contains("8835") ||
            hardware.contains("canoe") ||
            board.contains("canoe") ||
            combinedModel.contains("840") ||
            combinedModel.contains("845") ||
            combinedModel.contains("850") ||
            combinedModel.contains("adreno (tm) 84") ||
            combinedModel.contains("adreno 84") ||
            combinedModel.contains("adreno (tm) 9") ||
            combinedModel.contains("adreno 9")
        ) {
            return AdrenoSubFamily.ADRENO_840_PLUS
        }

        if (soc.contains("8750") ||
            soc.contains("8735") ||
            combinedModel.contains("830") ||
            combinedModel.contains("829") ||
            combinedModel.contains("825") ||
            combinedModel.contains("adreno 8") ||
            combinedModel.contains("adreno8") ||
            combinedModel.contains("adreno (tm) 8") ||
            combinedModel.contains("adreno x1")
        ) {
            return AdrenoSubFamily.ADRENO_8XX_ELITE
        }

        if (combinedModel.contains("710") || combinedModel.contains("720") || combinedModel.contains("722")) {
            return AdrenoSubFamily.ADRENO_710_720
        }

        if (combinedModel.contains("750") ||
            combinedModel.contains("740") ||
            combinedModel.contains("735") ||
            combinedModel.contains("732") ||
            combinedModel.contains("730") ||
            combinedModel.contains("725") ||
            combinedModel.contains("702") ||
            combinedModel.contains("adreno 7") ||
            combinedModel.contains("adreno7") ||
            combinedModel.contains("adreno (tm) 7")
        ) {
            return AdrenoSubFamily.ADRENO_7XX_MODERN
        }

        if (combinedModel.contains("adreno 6") ||
            combinedModel.contains("adreno6") ||
            combinedModel.contains("adreno (tm) 6") ||
            Regex("\\b6[0-9]{2}\\b").containsMatchIn(combinedModel)
        ) {
            return AdrenoSubFamily.ADRENO_6XX
        }

        val modelNumber = Regex("adreno[^0-9]*([0-9]{3})").find(combinedModel)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (modelNumber != null && modelNumber < 600) {
            return AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN
        }

        return AdrenoSubFamily.ADRENO_7XX_MODERN
    }

    private fun classifyMaliArchFamily(gpuModelText: String?): MaliArchFamily {
        val text = gpuModelText.orEmpty().trim().lowercase(Locale.ROOT)
        if (text.isBlank()) return MaliArchFamily.NON_MALI
        if (text.contains("adreno") || text.contains("xclipse") || text.contains("powervr") ||
            text.contains("rogue") || text.contains("maleoon") || text.contains("nvidia") ||
            text.contains("tegra") || text.contains("swiftshader")
        ) {
            return MaliArchFamily.NON_MALI
        }

        val tokens = MALI_MODEL_REGEX.findAll(text).mapNotNull { it.groupValues.getOrNull(1) }.toList()
        for (token in tokens) {
            when (token) {
                "g31", "g51", "g52", "g76" -> return MaliArchFamily.V7_BIFROST
                "g57", "g68", "g77", "g78", "g78ae" -> return MaliArchFamily.V9_VALHALL
                "g310", "g510", "g610", "g710" -> return MaliArchFamily.V10_VALHALL
                "g615", "g715" -> return MaliArchFamily.V11_VALHALL
                "g620", "g720" -> return MaliArchFamily.V12_FIFTH_GEN
                "g71", "g72" -> return MaliArchFamily.UNSUPPORTED_MIDGARD_OR_V6
                "g725", "g925" -> return MaliArchFamily.V13_FIFTH_GEN
            }
            if (token.startsWith("t") && token.drop(1).all { it.isDigit() }) {
                return MaliArchFamily.UNSUPPORTED_MIDGARD_OR_V6
            }
        }
        if (text.contains("mali") || text.contains("immortalis")) {
            return MaliArchFamily.UNKNOWN_MALI
        }
        return MaliArchFamily.NON_MALI
    }

    fun detectGpuProfile(context: Context): GpuDeviceProfile {
        val telemetry = readGraphicsTelemetry(context)
        val adrenoSub = detectAdrenoSubFamily(telemetry.gpuName)
        val sysfs = readSysfsGpuModel()
        val soc = readSocModel()
        val hardware = Build.HARDWARE.orEmpty()
        val combined = "${telemetry.gpuName} $sysfs $soc $hardware".lowercase(Locale.ROOT)

        val hardwareLower = hardware.lowercase(Locale.ROOT)
        val socLower = soc.lowercase(Locale.ROOT)
        val hasPanfrost = detectPanfrostKernel()
        val hasMaliKernel = hasMaliKbaseKernel() || hasPanfrost
        val isExplicitMaliGpu = combined.contains("mali") ||
            combined.contains("immortalis") ||
            hasMaliKernel ||
            hardwareLower.startsWith("mt") ||
            socLower.startsWith("mt") ||
            combined.contains("dimensity")
        val vendorFamily = when {
            adrenoSub != AdrenoSubFamily.NON_ADRENO -> GpuVendorFamily.ADRENO
            combined.contains("xclipse") -> GpuVendorFamily.SAMSUNG_XCLIPSE
            isExplicitMaliGpu -> GpuVendorFamily.ARM_MALI
            combined.contains("powervr") || combined.contains("rogue") || combined.contains("b-series") -> GpuVendorFamily.POWERVR
            combined.contains("s5e") || combined.contains("exynos") -> GpuVendorFamily.SAMSUNG_XCLIPSE
            else -> GpuVendorFamily.OTHER
        }

        val maliArch = if (vendorFamily == GpuVendorFamily.ARM_MALI) {
            val classified = classifyMaliArchFamily("${telemetry.gpuName} $sysfs $soc $hardware")
            if (classified != MaliArchFamily.NON_MALI) classified else MaliArchFamily.UNKNOWN_MALI
        } else {
            MaliArchFamily.NON_MALI
        }

        val isArm64Android9Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && is64BitArmProcess()
        val malisx2Supported = maliArch.isSupportedByMalisx2() &&
            isArm64Android9Plus

        val turnipCapable = adrenoSub != AdrenoSubFamily.NON_ADRENO &&
            adrenoSub != AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN

        val supportsCustom = isArm64Android9Plus
        val blockReason = when {
            !isArm64Android9Plus -> StormN64Application.appString(R.string.vk_req_arm64)
            !supportsCustom && vendorFamily == GpuVendorFamily.ARM_MALI ->
                StormN64Application.appString(R.string.vk_mgr_non_adreno_mali_desc)
            !supportsCustom ->
                StormN64Application.appString(
                    R.string.vk_mgr_non_adreno_other_desc_fmt,
                    vendorFamily.localizedName(context),
                )
            else -> null
        }

        val bestName = telemetry.gpuName.ifBlank { sysfs }
        val desc = when {
            bestName.isNotBlank() && soc.isNotBlank() && !bestName.contains(soc, ignoreCase = true) -> "$bestName ($soc)"
            bestName.isNotBlank() -> bestName
            vendorFamily == GpuVendorFamily.ADRENO -> "Qualcomm Adreno ($soc)"
            else -> "${vendorFamily.localizedName(context)} (${soc.ifBlank { hardware }})"
        }

        val recommendedTitle = getRecommendedDriverDisplayTitle(adrenoSub, malisx2Supported)
        val drvInfo = buildString {
            if (telemetry.vulkanDeviceApi.isNotBlank()) {
                append(StormN64Application.appString(R.string.vk_device_api_fmt, telemetry.vulkanDeviceApi))
            }
            if (telemetry.vulkanInstanceApi.isNotBlank()) {
                if (isNotEmpty()) append(" | ")
                append(StormN64Application.appString(R.string.vk_instance_api_fmt, telemetry.vulkanInstanceApi))
            }
            if (telemetry.driverInfo.isNotBlank()) {
                if (isNotEmpty()) append(" | ")
                append(telemetry.driverInfo)
            }
        }

        return GpuDeviceProfile(
            telemetry = telemetry,
            gpuDescription = desc,
            vendorFamily = vendorFamily,
            adrenoSubFamily = adrenoSub,
            maliArchFamily = maliArch,
            isAdrenoTurnipCapable = turnipCapable,
            isMalisx2Supported = malisx2Supported,
            hasPanfrostKernel = hasPanfrost,
            driverInfo = drvInfo,
            recommendedDriverTitle = recommendedTitle,
            supportsCustomDrivers = supportsCustom,
            blockReason = blockReason,
        )
    }

    fun getRecommendedDriverDisplayTitle(
        subFamily: AdrenoSubFamily,
        malisx2Supported: Boolean = false,
    ): String? {
        if (subFamily == AdrenoSubFamily.NON_ADRENO && malisx2Supported) {
            return "malisx2 (Arm Mali PanVK)"
        }
        val latest = VulkanDriverRepository.LATEST_STORM_DRIVER_VERSION
        return when (subFamily) {
            AdrenoSubFamily.ADRENO_840_PLUS -> "STORM DRIVER $latest / GameHub 8xx"
            AdrenoSubFamily.ADRENO_8XX_ELITE -> "STORM DRIVER $latest / GameHub 8xx"
            AdrenoSubFamily.ADRENO_710_720 -> "STORM DRIVER $latest / Vauzi-17 Turnip"
            AdrenoSubFamily.ADRENO_7XX_MODERN,
            AdrenoSubFamily.ADRENO_6XX,
            -> "STORM DRIVER $latest / KIMCHI Turnip"
            AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN,
            AdrenoSubFamily.NON_ADRENO,
            -> null
        }
    }

    fun getRecommendedRepoIds(profile: GpuDeviceProfile): List<String> {
        if (profile.adrenoSubFamily == AdrenoSubFamily.NON_ADRENO && profile.isMalisx2Supported) {
            return listOf("malisx2")
        }
        return when (profile.adrenoSubFamily) {
            AdrenoSubFamily.ADRENO_840_PLUS -> listOf("storm_driver", "crueter_8elite", "balemuni")
            AdrenoSubFamily.ADRENO_8XX_ELITE -> listOf("storm_driver", "crueter_8elite", "balemuni", "kimchi")
            AdrenoSubFamily.ADRENO_710_720 -> listOf("storm_driver", "vauzi_710", "kimchi", "mrpurple")
            AdrenoSubFamily.ADRENO_7XX_MODERN -> listOf("storm_driver", "kimchi", "mrpurple", "ak_turnip", "weabchan", "whitebelyash")
            AdrenoSubFamily.ADRENO_6XX -> listOf("storm_driver", "kimchi", "mrpurple", "stevenmx_tools", "weabchan")
            AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN, AdrenoSubFamily.NON_ADRENO -> emptyList()
        }
    }

    fun isRepoSupportedOnDevice(repoId: String, profile: GpuDeviceProfile): Boolean {
        if (repoId == "malisx2") {
            return profile.isMalisx2Supported && profile.adrenoSubFamily == AdrenoSubFamily.NON_ADRENO
        }
        return when (profile.adrenoSubFamily) {
            AdrenoSubFamily.NON_ADRENO,
            AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN,
            -> false
            AdrenoSubFamily.ADRENO_840_PLUS,
            AdrenoSubFamily.ADRENO_8XX_ELITE,
            -> repoId != "vauzi_710"
            AdrenoSubFamily.ADRENO_710_720 -> repoId != "crueter_8elite"
            AdrenoSubFamily.ADRENO_7XX_MODERN,
            AdrenoSubFamily.ADRENO_6XX,
            -> repoId != "crueter_8elite" && repoId != "vauzi_710"
        }
    }

    fun isAssetSupportedOnDevice(
        repoId: String,
        releaseTitle: String,
        tagName: String,
        assetName: String,
        profile: GpuDeviceProfile,
    ): Boolean {
        if (!isRepoSupportedOnDevice(repoId, profile)) return false
        if (repoId == "malisx2") {
            val lower = assetName.lowercase(Locale.ROOT)
            return lower.startsWith("malisx2-") && lower.endsWith(".zip") && !lower.endsWith(".sha256.zip")
        }
        if (repoId == "storm_driver") return true

        val text = "$releaseTitle $tagName $assetName".lowercase(Locale.ROOT)
        val hasUnifiedTag = text.contains("a6xx") || text.contains("a7xx") ||
            text.contains("6xx") || text.contains("7xx") ||
            text.contains("unified") || text.contains("all adreno")
        val has710OnlyTag = ADRENO_710_TOKEN_REGEX.containsMatchIn(text) &&
            !text.contains("a7xx") && !text.contains("6xx")

        return when (profile.adrenoSubFamily) {
            AdrenoSubFamily.NON_ADRENO,
            AdrenoSubFamily.ADRENO_LEGACY_OR_UNKNOWN,
            -> false
            AdrenoSubFamily.ADRENO_840_PLUS -> {
                if (has710OnlyTag) return false
                if (repoId == "crueter_8elite") return !text.contains("a7xx") && !text.contains("a6xx")
                text.contains("840") || text.contains("8850") || text.contains("gen 5") ||
                    text.contains("gen5") || text.contains("a840") || text.contains("gamehub") ||
                    text.contains("adreno 8") || text.contains("adreno8") || text.contains("8 elite") ||
                    text.contains("a8xx") || text.contains("849.") || text.contains("842.")
            }
            AdrenoSubFamily.ADRENO_8XX_ELITE -> {
                if (has710OnlyTag) return false
                if (repoId == "crueter_8elite") return !text.contains("a7xx") && !text.contains("a6xx")
                ADRENO_8XX_TOKEN_REGEX.containsMatchIn(text) ||
                    text.contains("adreno 8") || text.contains("adreno8") ||
                    text.contains("8 elite") || text.contains("gamehub") ||
                    text.contains("842.8") || text.contains("849.")
            }
            AdrenoSubFamily.ADRENO_710_720 -> {
                val is8xxOnly = (ADRENO_8XX_TOKEN_REGEX.containsMatchIn(text) ||
                    text.contains("adreno 8") || text.contains("adreno8") ||
                    text.contains("8 elite") || text.contains("849.") || text.contains("842.")) && !hasUnifiedTag
                !is8xxOnly
            }
            AdrenoSubFamily.ADRENO_7XX_MODERN,
            AdrenoSubFamily.ADRENO_6XX,
            -> {
                if (has710OnlyTag) return false
                val is8xxOnly = (ADRENO_8XX_TOKEN_REGEX.containsMatchIn(text) ||
                    text.contains("adreno 8") || text.contains("adreno8") ||
                    text.contains("8 elite") || text.contains("849.") || text.contains("842.")) && !hasUnifiedTag
                !is8xxOnly
            }
        }
    }

    fun isDriverCompatibleWithCurrentGpu(
        driverName: String,
        description: String? = null,
        version: String? = null,
        sourceRepo: String? = null,
        profile: GpuDeviceProfile,
    ): Boolean {
        val combined = listOfNotNull(driverName, description, version, sourceRepo).joinToString(" ").lowercase(Locale.ROOT)
        val isPanvk = combined.contains("malisx2") || combined.contains("panvk") ||
            combined.contains("panfrost") || combined.contains("panthor") || combined.contains("libvulkan_panfrost")
        val isAdrenoPkg = combined.contains("turnip") || combined.contains("freedreno") ||
            combined.contains("adreno") || combined.contains("kimchi") ||
            combined.contains("storm_driver") || combined.contains("storm driver") ||
            combined.contains("mrpurple") || combined.contains("weab") ||
            combined.contains("whitebelyash") || combined.contains("gamehub") ||
            combined.contains("crueter") || combined.contains("gen8") ||
            combined.contains("a7xx") || combined.contains("a6xx")

        if (profile.isAdrenoTurnipCapable) {
            if (isPanvk || combined.contains("mali") || combined.contains("xclipse") || combined.contains("powervr")) {
                return false
            }
            if (profile.adrenoSubFamily == AdrenoSubFamily.ADRENO_840_PLUS ||
                profile.adrenoSubFamily == AdrenoSubFamily.ADRENO_8XX_ELITE
            ) {
                if (sourceRepo in setOf("storm_driver", "crueter_8elite")) return true
                return !isDriverPotentiallyIncompatibleWithAdreno8xx(driverName, description, version, profile.adrenoSubFamily)
            }
            return true
        }
        if (isAdrenoPkg) return false
        if (profile.vendorFamily == GpuVendorFamily.ARM_MALI) {
            if (isPanvk) return profile.isMalisx2Supported
            return combined.contains("mali") || (!combined.contains("xclipse") && !combined.contains("powervr"))
        }
        return !isPanvk && !combined.contains("mali")
    }

    fun isDriverPotentiallyIncompatibleWithAdreno8xx(
        driverName: String,
        description: String? = null,
        version: String? = null,
        subFamily: AdrenoSubFamily,
    ): Boolean {
        if (subFamily != AdrenoSubFamily.ADRENO_8XX_ELITE && subFamily != AdrenoSubFamily.ADRENO_840_PLUS) {
            return false
        }
        val combined = listOfNotNull(driverName, description, version).joinToString(" ").lowercase(Locale.ROOT)
        if (subFamily == AdrenoSubFamily.ADRENO_840_PLUS) {
            val ok = combined.contains("840") || combined.contains("8850") ||
                combined.contains("gen 5") || combined.contains("gen5") ||
                combined.contains("a840") || combined.contains("storm") ||
                combined.contains("gamehub") || combined.contains("elite gen")
            return !ok
        }
        val ok = combined.contains("830") || combined.contains("829") || combined.contains("825") ||
            combined.contains("adreno 8") || combined.contains("adreno8") ||
            combined.contains("8 elite") || combined.contains("gen8") ||
            combined.contains("gamehub") || combined.contains("842.8") ||
            combined.contains("849.") || combined.contains("storm")
        return !ok
    }

    fun filterRecommendedGroups(groups: List<VulkanDriverRepoGroup>, profile: GpuDeviceProfile): List<VulkanDriverRepoGroup> {
        val recommendedIds = getRecommendedRepoIds(profile)
        return groups.mapNotNull { group ->
            if (!isRepoSupportedOnDevice(group.spec.id, profile)) return@mapNotNull null
            if (group.releases.isEmpty()) return@mapNotNull if (group.isLoading) group else null
            val filteredReleases = group.releases.mapNotNull { release ->
                val compatAssets = release.assets.filter { asset ->
                    isAssetSupportedOnDevice(group.spec.id, release.title, release.tagName, asset.name, profile)
                }
                if (compatAssets.isEmpty()) null else release.copy(assets = compatAssets)
            }
            if (filteredReleases.isEmpty() && !group.isLoading) null else group.copy(releases = filteredReleases)
        }.sortedWith(
            compareBy { group ->
                val idx = recommendedIds.indexOf(group.spec.id)
                if (idx >= 0) idx else Int.MAX_VALUE
            },
        )
    }
}
