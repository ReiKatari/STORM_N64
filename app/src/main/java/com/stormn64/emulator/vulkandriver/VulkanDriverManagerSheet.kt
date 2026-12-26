package com.stormn64.emulator.vulkandriver

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Surface
import androidx.compose.material.Tab
import androidx.compose.material.TabRow
import androidx.compose.material.TabRowDefaults
import androidx.compose.material.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.ui.common.LocalIsTvMode
import com.stormn64.emulator.ui.common.StormBottomBackBar
import com.stormn64.emulator.ui.common.StormDialogImmersiveEffect
import com.stormn64.emulator.ui.common.StormFolderPickerDialog
import com.stormn64.emulator.ui.common.StormFolderPickerLogic
import com.stormn64.emulator.ui.common.StormPickerMode
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.common.stormTvFocusRing
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class PendingDriverInstall(
    val downloadKey: String,
    val displayName: String,
    val urls: List<String>,
    val sourceRepo: String,
    val assetFileName: String,
    val releaseVersion: String? = null,
)

@Composable
fun VulkanDriverManagerSheet(
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    var gpuProfile by remember {
        mutableStateOf(
            GpuDeviceProfile(
                telemetry = GraphicsTelemetry(
                    vulkanSupported = false,
                    gpuName = "",
                    vulkanDeviceApi = "",
                    vulkanInstanceApi = "",
                    glesVersion = "3.0",
                ),
                gpuDescription = "",
                vendorFamily = GpuVendorFamily.OTHER,
                adrenoSubFamily = AdrenoSubFamily.NON_ADRENO,
                maliArchFamily = MaliArchFamily.NON_MALI,
                isAdrenoTurnipCapable = false,
                isMalisx2Supported = false,
                hasPanfrostKernel = false,
                driverInfo = "",
                recommendedDriverTitle = null,
                supportsCustomDrivers = false,
                blockReason = null,
            )
        )
    }
    val installedDrivers = N64Prefs.installedVulkanDriversState.value
    val coreConfig by N64Prefs.coreConfigFlow.collectAsState()
    val activeDriverPath = coreConfig.customVulkanDriverPath

    var selectedTab by remember { mutableIntStateOf(0) }
    var repoGroups by remember { mutableStateOf<List<VulkanDriverRepoGroup>>(emptyList()) }
    var isSyncingRepos by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(DriverRepoCategory.ALL) }
    var downloadState by remember { mutableStateOf<DriverDownloadState>(DriverDownloadState.Idle) }
    var activeDownloadJob by remember { mutableStateOf<Job?>(null) }
    var isImportingLocal by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var pendingDelete by remember { mutableStateOf<InstalledVulkanDriver?>(null) }
    var pending8xxWarn by remember { mutableStateOf<PendingDriverInstall?>(null) }

    val recommendedRepoIds = remember(gpuProfile) { VulkanDriverRepository.getRecommendedRepoIds(gpuProfile) }
    val supportedCatalogGroups = remember(repoGroups, gpuProfile) {
        if (!gpuProfile.supportsCustomDrivers) {
            emptyList()
        } else if (gpuProfile.isAdrenoTurnipCapable || gpuProfile.isMalisx2Supported) {
            repoGroups.filter { VulkanDriverRepository.isRepoSupportedOnDevice(it.spec.id, gpuProfile) }
        } else {
            emptyList()
        }
    }
    val recommendedGroups = remember(repoGroups, gpuProfile) {
        VulkanDriverRepository.filterRecommendedGroups(repoGroups, gpuProfile)
    }

    fun syncRepos(force: Boolean) {
        scope.launch {
            isSyncingRepos = true
            repoGroups = VulkanDriverRepository.fetchAllRepositories(context, forceRefresh = force)
            isSyncingRepos = false
        }
    }

    LaunchedEffect(activeDriverPath) {
        gpuProfile = withContext(Dispatchers.IO) {
            VulkanDriverRepository.detectGpuProfile(context)
        }
    }
    LaunchedEffect(Unit) {
        repoGroups = withContext(Dispatchers.IO) {
            VulkanDriverManager.syncInstalledDriversFromDisk(context)
            VulkanDriverRepository.getCachedAllRepositories(context)
        }
        syncRepos(force = false)
    }

    fun startInstall(req: PendingDriverInstall) {
        if (downloadState is DriverDownloadState.Downloading || isImportingLocal) return
        activeDownloadJob?.cancel()
        activeDownloadJob = scope.launch {
            downloadState = DriverDownloadState.Downloading(
                key = req.downloadKey,
                displayName = req.displayName,
                bytesRead = 0L,
                totalBytes = -1L,
                percent = -1,
            )
            val result = VulkanDriverManager.downloadAndInstall(
                context = context,
                urls = req.urls,
                fallbackDisplayName = req.displayName,
                sourceRepo = req.sourceRepo,
                assetFileName = req.assetFileName,
                fallbackVersion = req.releaseVersion,
            ) { bytes, total, pct ->
                downloadState = DriverDownloadState.Downloading(
                    key = req.downloadKey,
                    displayName = req.displayName,
                    bytesRead = bytes,
                    totalBytes = total,
                    percent = pct,
                )
            }
            result.onSuccess { drv ->
                downloadState = DriverDownloadState.Idle
                statusBanner = resources.getString(R.string.vk_mgr_installed_ok_fmt, drv.displayName) to false
            }.onFailure { err ->
                downloadState = DriverDownloadState.Idle
                statusBanner = mapDriverErrorMessage(context, err) to true
            }
        }
    }

    fun requestInstallAsset(repo: VulkanDriverRepoSpec, release: VulkanDriverRelease, asset: VulkanDriverAsset) {
        val cleanAsset = asset.name
            .removeSuffix(".adpkg.zip")
            .removeSuffix(".zip")
            .removeSuffix(".adpkg")
        val displayName = if (release.assets.size > 1) "${release.title} - $cleanAsset" else release.title
        val req = PendingDriverInstall(
            downloadKey = asset.downloadUrl,
            displayName = displayName,
            urls = asset.allUrls(),
            sourceRepo = repo.id,
            assetFileName = asset.name,
            releaseVersion = release.tagName.takeIf { it.isNotBlank() },
        )
        val warn8xx = gpuProfile.isAdrenoTurnipCapable &&
            VulkanDriverRepository.isDriverPotentiallyIncompatibleWithAdreno8xx(
                driverName = "$displayName ${asset.name}",
                description = "${repo.displayName} ${release.releaseNotes}",
                version = release.tagName,
                subFamily = gpuProfile.adrenoSubFamily,
            )
        if (warn8xx) {
            pending8xxWarn = req
        } else {
            startInstall(req)
        }
    }

    fun installStormQuick() {
        val liveRelease = repoGroups.firstOrNull { it.spec.id == "storm_driver" }?.releases?.firstOrNull()
        val liveAsset = liveRelease?.assets?.firstOrNull()
        val latestVer = VulkanDriverRepository.LATEST_STORM_DRIVER_VERSION
        val urls = if (liveAsset != null && liveRelease != null) {
            (liveAsset.allUrls() + VulkanDriverRepository.stormDriverMirrorsFor(liveRelease.tagName, liveAsset.name)).distinct()
        } else {
            VulkanDriverRepository.STORM_DRIVER_MIRRORS
        }
        startInstall(
            PendingDriverInstall(
                downloadKey = "storm_quick",
                displayName = liveRelease?.title ?: "STORM DRIVER $latestVer",
                urls = urls,
                sourceRepo = "storm_driver",
                assetFileName = liveAsset?.name ?: "STORM_DRIVER_${latestVer}.zip",
                releaseVersion = liveRelease?.tagName ?: latestVer,
            )
        )
    }

    val isTv = LocalIsTvMode.current
    var showTvZipPicker by remember { mutableStateOf(false) }
    val importZipUri: (Uri) -> Unit = { uri ->
        if (!isImportingLocal && downloadState !is DriverDownloadState.Downloading) {
            scope.launch {
                isImportingLocal = true
                val res = VulkanDriverManager.importFromUri(context, uri)
                isImportingLocal = false
                res.onSuccess { drv ->
                    statusBanner = resources.getString(R.string.vk_mgr_installed_ok_fmt, drv.displayName) to false
                }.onFailure { err ->
                    statusBanner = mapDriverErrorMessage(context, err) to true
                }
            }
        }
    }
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) importZipUri(uri)
    }

    fun launchZipPicker() {
        if (isTv) {
            showTvZipPicker = true
            return
        }
        StormFolderPickerLogic.safeLaunchSaf(
            zipPicker,
            arrayOf(
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream",
                "application/x-compressed",
                "*/*",
            ),
        ) {
            showTvZipPicker = true
        }
    }

    fun clearShaderCache() {
        scope.launch {
            val count = withContext(Dispatchers.IO) { VulkanDriverManager.clearShaderCache(context) }
            statusBanner = resources.getString(R.string.vk_mgr_caches_cleared_fmt, count) to false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        StormDialogImmersiveEffect()
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.bg,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = colors.surface,
                    elevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .stormTopSystemBarPadding()
                            .stormHorizontalSafePadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.vk_mgr_title),
                            color = colors.text,
                            fontFamily = SpaceGrotesk,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (gpuProfile.supportsCustomDrivers) {
                            val busy = downloadState is DriverDownloadState.Downloading || isImportingLocal
                            val zipSrc = remember { MutableInteractionSource() }
                            val refreshSrc = remember { MutableInteractionSource() }
                            IconButton(
                                enabled = !busy,
                                onClick = { launchZipPicker() },
                                interactionSource = zipSrc,
                                modifier = Modifier.stormTvFocusRing(zipSrc, shape = CircleShape),
                            ) {
                                Icon(
                                    Icons.Filled.FileOpen,
                                    contentDescription = stringResource(R.string.vk_mgr_import_zip),
                                    tint = colors.text,
                                )
                            }
                            IconButton(
                                onClick = { syncRepos(force = true) },
                                interactionSource = refreshSrc,
                                modifier = Modifier.stormTvFocusRing(refreshSrc, shape = CircleShape),
                            ) {
                                Icon(
                                    Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.vk_mgr_refresh),
                                    tint = colors.text,
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .stormHorizontalSafePadding(),
                ) {
                    GpuTelemetryHeader(
                        profile = gpuProfile,
                        installedDrivers = installedDrivers,
                        activeDriverPath = activeDriverPath,
                    )

                    statusBanner?.let { (msg, isErr) ->
                        val bAccent = if (isErr) colors.red else colors.green
                        val bBg = if (isErr) colors.red.copy(alpha = 0.14f) else colors.greenDim
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bBg)
                                .border(1.dp, bAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(msg, color = bAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            val closeBannerSrc = remember { MutableInteractionSource() }
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = null,
                                tint = bAccent,
                                modifier = Modifier
                                    .size(16.dp)
                                    .stormTvFocusRing(closeBannerSrc, shape = CircleShape)
                                    .clickable(interactionSource = closeBannerSrc, indication = LocalIndication.current) { statusBanner = null },
                            )
                        }
                    }

                    val dl = downloadState as? DriverDownloadState.Downloading
                    if (dl != null) {
                        ActiveDriverDownloadBanner(
                            state = dl,
                            onCancel = {
                                VulkanDriverManager.cancelActiveDownload()
                                activeDownloadJob?.cancel()
                                downloadState = DriverDownloadState.Idle
                            },
                        )
                    }

                    if (!gpuProfile.supportsCustomDrivers) {
                        BlockedDeviceContent(
                            profile = gpuProfile,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        TabRow(
                            selectedTabIndex = selectedTab,
                            backgroundColor = colors.surface,
                            contentColor = colors.green,
                            indicator = { tabPositions ->
                                if (selectedTab < tabPositions.size) {
                                    TabRowDefaults.Indicator(
                                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                        color = colors.green,
                                        height = 3.dp,
                                    )
                                }
                            },
                        ) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.vk_mgr_tab_installed, installedDrivers.size + 1),
                                        color = if (selectedTab == 0) colors.green else colors.text2,
                                        fontSize = 11.5.sp,
                                        lineHeight = 13.5.sp,
                                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.vk_mgr_tab_catalog, supportedCatalogGroups.size),
                                        color = if (selectedTab == 1) colors.green else colors.text2,
                                        fontSize = 11.5.sp,
                                        lineHeight = 13.5.sp,
                                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Tab(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.vk_mgr_tab_recommended),
                                        color = if (selectedTab == 2) colors.green else colors.text2,
                                        fontSize = 11.5.sp,
                                        lineHeight = 13.5.sp,
                                        fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (selectedTab) {
                                0 -> InstalledDriversTabContent(
                                    profile = gpuProfile,
                                    installedDrivers = installedDrivers,
                                    activeDriverPath = activeDriverPath,
                                    isBusy = dl != null || isImportingLocal,
                                    onSelectSystem = { VulkanDriverSafeProbe.clearDriverState(context); scope.launch { VulkanDriverManager.setSystemDriverAsync() } },
                                    onSelectDriver = { drv -> VulkanDriverSafeProbe.clearDriverState(context, drv.soPath); scope.launch { VulkanDriverManager.selectDriverAsync(drv) } },
                                    onDeleteDriver = { pendingDelete = it },
                                    onInstallStorm = { installStormQuick() },
                                    onImportZip = { launchZipPicker() },
                                    onClearCache = { clearShaderCache() },
                                )
                                1 -> CatalogDriversTabContent(
                                    profile = gpuProfile,
                                    repoGroups = supportedCatalogGroups,
                                    recommendedRepoIds = recommendedRepoIds,
                                    installedDrivers = installedDrivers,
                                    activeDriverPath = activeDriverPath,
                                    searchQuery = searchQuery,
                                    selectedCategory = selectedCategory,
                                    isSyncing = isSyncingRepos,
                                    isBusy = dl != null || isImportingLocal,
                                    onSearchQueryChange = { searchQuery = it },
                                    onCategorySelect = { selectedCategory = it },
                                    onSelectDriver = { drv -> VulkanDriverSafeProbe.clearDriverState(context, drv.soPath); scope.launch { VulkanDriverManager.selectDriverAsync(drv) } },
                                    onInstallAsset = { repo, rel, asset -> requestInstallAsset(repo, rel, asset) },
                                    onImportZip = { launchZipPicker() },
                                )
                                else -> RecommendedDriversTabContent(
                                    profile = gpuProfile,
                                    recommendedGroups = recommendedGroups,
                                    installedDrivers = installedDrivers,
                                    activeDriverPath = activeDriverPath,
                                    isBusy = dl != null || isImportingLocal,
                                    isSyncing = isSyncingRepos,
                                    onSelectSystem = { VulkanDriverSafeProbe.clearDriverState(context); scope.launch { VulkanDriverManager.setSystemDriverAsync() } },
                                    onInstallStorm = { installStormQuick() },
                                    onSelectDriver = { drv -> VulkanDriverSafeProbe.clearDriverState(context, drv.soPath); scope.launch { VulkanDriverManager.selectDriverAsync(drv) } },
                                    onInstallAsset = { repo, rel, asset -> requestInstallAsset(repo, rel, asset) },
                                    onImportZip = { launchZipPicker() },
                                )
                            }
                        }
                    }
                }

                StormBottomBackBar(
                    onBack = onDismiss,
                    backgroundColor = colors.surface,
                    showDivider = false,
                    applyNavigationBarPadding = true,
                )
            }
        }
    }

    VulkanDriverConfirmationDialogs(
        pendingDelete = pendingDelete,
        pending8xxWarn = pending8xxWarn,
        onDismissDelete = { pendingDelete = null },
        onConfirmDelete = { target ->
            pendingDelete = null
            scope.launch {
                withContext(Dispatchers.IO) { VulkanDriverManager.deleteDriver(context, target.id) }
                statusBanner = resources.getString(R.string.vk_mgr_removed_fmt, target.displayName) to false
            }
        },
        onDismiss8xxWarn = { pending8xxWarn = null },
        onConfirm8xxWarn = { pending ->
            pending8xxWarn = null
            startInstall(pending)
        },
    )
    if (showTvZipPicker) {
        StormFolderPickerDialog(
            mode = StormPickerMode.FILE,
            allowedExtensions = setOf("zip"),
            onSelectUri = importZipUri,
            onDismiss = { showTvZipPicker = false },
        )
    }
}
