package com.stormn64.emulator.update

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.stormn64.emulator.BuildConfig
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application
import com.stormn64.emulator.sgw.SgwSmartDns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class UpdateAsset(
    val name: String,
    val url: String,
    val sizeBytes: Long,
)

data class UpdateReleaseInfo(
    val version: String,
    val title: String,
    val changelogMd: String,
    val publishedAt: String,
    val releasePageUrl: String,
    val sourceLabel: String,
    val apkAsset: UpdateAsset?,
)

data class DualMirrorUpdateBundle(
    val primary: UpdateReleaseInfo,
    val stormRelease: UpdateReleaseInfo?,
    val githubRelease: UpdateReleaseInfo?,
)

sealed class UpdateCheckResult {
    data class Available(val bundle: DualMirrorUpdateBundle) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val bytesRead: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long,
    ) : UpdateDownloadState
    data class Ready(val apkFile: File) : UpdateDownloadState
    data class Error(val message: String) : UpdateDownloadState
}

private data class MirrorFetchOutcome(
    val succeeded: Boolean,
    val releases: List<UpdateReleaseInfo>,
    val errorMessage: String? = null,
)

object StormUpdateMirrorClient {
    private const val GITHUB_API = "https://api.github.com/repos/ReiKatari/STORM_N64/releases"
    private const val GITHUB_RELEASES_HTML = "https://github.com/ReiKatari/STORM_N64/releases"
    private const val SGW_API = "https://stormgamesworld.ru/api/programs/releases?repo=STORM_N64"
    private val USER_AGENT: String
        get() = "STORM-N64-Updater/${BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V")}"

    private val client by lazy {
        SgwSmartDns.createHttpClient()
            .newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    internal fun optCleanString(obj: JSONObject, key: String): String {
        if (!obj.has(key) || obj.isNull(key)) return ""
        val value = obj.optString(key, "").trim()
        return if (value.equals("null", ignoreCase = true)) "" else value
    }

    internal fun sanitizeSgwUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed.equals("null", ignoreCase = true)) return ""
        val fixedHost = trimmed
            .replace("https://0.0.0.0:4000", "https://stormgamesworld.ru")
            .replace("http://0.0.0.0:4000", "https://stormgamesworld.ru")
        return if (fixedHost.startsWith("/")) "https://stormgamesworld.ru$fixedHost" else fixedHost
    }

    suspend fun checkLatestUpdateDetailed(
        preferredSource: String = "auto",
        updateChannel: String = "stable",
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val includePrerelease = updateChannel.equals("beta", ignoreCase = true)
        coroutineScope {
            val ghTask = async { fetchGitHubReleasesOutcome(includePrerelease) }
            val sgwTask = async { fetchSgwReleasesOutcome(includePrerelease) }

            val ghOutcome = ghTask.await()
            val sgwOutcome = sgwTask.await()

            if (!ghOutcome.succeeded && !sgwOutcome.succeeded) {
                val err = sgwOutcome.errorMessage
                    ?: ghOutcome.errorMessage
                    ?: StormN64Application.appString(R.string.err_network_unavailable)
                return@coroutineScope UpdateCheckResult.Error(err)
            }

            val ghReleases = ghOutcome.releases.filter {
                it.apkAsset != null && compareVersions(it.version, BuildConfig.VERSION_NAME) > 0
            }
            val sgwReleases = sgwOutcome.releases.filter {
                it.apkAsset != null && compareVersions(it.version, BuildConfig.VERSION_NAME) > 0
            }

            val bestGh = ghReleases.maxWithOrNull { a, b -> compareVersions(a.version, b.version) }
            val bestSgw = sgwReleases.maxWithOrNull { a, b -> compareVersions(a.version, b.version) }
            val cleanCur = BuildConfig.VERSION_NAME.trim().removePrefix("v").removePrefix("V")
            if (bestGh == null && bestSgw == null) {
                return@coroutineScope UpdateCheckResult.UpToDate(cleanCur)
            }

            val highestVer = when {
                bestGh != null && bestSgw != null ->
                    if (compareVersions(bestSgw.version, bestGh.version) >= 0) bestSgw.version else bestGh.version
                bestSgw != null -> bestSgw.version
                bestGh != null -> bestGh.version
                else -> return@coroutineScope UpdateCheckResult.UpToDate(cleanCur)
            }

            val sgwForHighest = bestSgw?.takeIf { compareVersions(it.version, highestVer) == 0 }
            val ghForHighest = bestGh?.takeIf { compareVersions(it.version, highestVer) == 0 }

            val primary = when {
                preferredSource.equals("github", ignoreCase = true) -> ghForHighest ?: sgwForHighest
                else -> sgwForHighest ?: ghForHighest
            } ?: return@coroutineScope UpdateCheckResult.UpToDate(cleanCur)

            UpdateCheckResult.Available(
                DualMirrorUpdateBundle(
                    primary = primary,
                    stormRelease = sgwForHighest,
                    githubRelease = ghForHighest,
                )
            )
        }
    }

    suspend fun checkLatestUpdate(
        preferredSource: String = "auto",
        updateChannel: String = "stable",
    ): DualMirrorUpdateBundle? {
        return (checkLatestUpdateDetailed(preferredSource, updateChannel) as? UpdateCheckResult.Available)?.bundle
    }

    private fun fetchGitHubReleasesOutcome(includePrerelease: Boolean = false): MirrorFetchOutcome {
        return runCatching {
            val req = Request.Builder().url(GITHUB_API).header("User-Agent", USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use MirrorFetchOutcome(
                        false,
                        emptyList(),
                        "GitHub ${StormN64Application.appString(R.string.err_http_fmt, resp.code)}",
                    )
                }
                val arr = JSONArray(resp.body?.string() ?: "[]")
                val out = mutableListOf<UpdateReleaseInfo>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    if (obj.optBoolean("draft", false)) continue
                    if (!includePrerelease && obj.optBoolean("prerelease", false)) continue
                    val tag = optCleanString(obj, "tag_name").removePrefix("v").removePrefix("V")
                    if (tag.isBlank()) continue
                    val assetsArr = obj.optJSONArray("assets")
                    var apk: UpdateAsset? = null
                    if (assetsArr != null) {
                        for (j in 0 until assetsArr.length()) {
                            val a = assetsArr.optJSONObject(j) ?: continue
                            val name = optCleanString(a, "name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                val dl = optCleanString(a, "browser_download_url")
                                if (dl.isNotBlank()) {
                                    apk = UpdateAsset(
                                        name = name,
                                        url = dl,
                                        sizeBytes = a.optLong("size", 0L),
                                    )
                                    break
                                }
                            }
                        }
                    }
                    out.add(
                        UpdateReleaseInfo(
                            version = tag,
                            title = optCleanString(obj, "name").ifBlank { "STORM N64 $tag" },
                            changelogMd = optCleanString(obj, "body"),
                            publishedAt = optCleanString(obj, "published_at"),
                            releasePageUrl = optCleanString(obj, "html_url").ifBlank { GITHUB_RELEASES_HTML },
                            sourceLabel = "GitHub",
                            apkAsset = apk,
                        )
                    )
                }
                MirrorFetchOutcome(true, out)
            }
        }.getOrElse { err ->
            MirrorFetchOutcome(false, emptyList(), err.message ?: "GitHub error")
        }
    }

    private fun fetchSgwReleasesOutcome(includePrerelease: Boolean = false): MirrorFetchOutcome {
        return runCatching {
            val req = Request.Builder().url(SGW_API).header("User-Agent", USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use MirrorFetchOutcome(
                        false,
                        emptyList(),
                        "SGW ${StormN64Application.appString(R.string.err_http_fmt, resp.code)}",
                    )
                }
                val root = JSONObject(resp.body?.string() ?: "{}")
                val repoObj = root.optJSONObject("repository")
                val arr = root.optJSONArray("releases")
                    ?: repoObj?.optJSONArray("releases")
                    ?: return@use MirrorFetchOutcome(true, emptyList())
                val out = mutableListOf<UpdateReleaseInfo>()
                for (i in 0 until arr.length()) {
                    val rel = arr.optJSONObject(i) ?: continue
                    if (!includePrerelease && rel.optBoolean("isPrerelease", false)) continue
                    val ver = optCleanString(rel, "version").removePrefix("v").removePrefix("V")
                    if (ver.isBlank()) continue
                    val assetsArr = rel.optJSONArray("assets")
                    var apk: UpdateAsset? = null
                    if (assetsArr != null) {
                        for (j in 0 until assetsArr.length()) {
                            val a = assetsArr.optJSONObject(j) ?: continue
                            val name = optCleanString(a, "name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                val rawDl = optCleanString(a, "downloadUrl")
                                    .ifBlank { optCleanString(a, "browser_download_url") }
                                val dlUrl = sanitizeSgwUrl(rawDl)
                                if (dlUrl.isNotBlank()) {
                                    apk = UpdateAsset(name, dlUrl, a.optLong("size", 0L))
                                    break
                                }
                            }
                        }
                    }
                    val published = optCleanString(rel, "publishedAt")
                        .ifBlank { optCleanString(rel, "createdAt") }
                    out.add(
                        UpdateReleaseInfo(
                            version = ver,
                            title = optCleanString(rel, "title").ifBlank { "STORM N64 $ver" },
                            changelogMd = optCleanString(rel, "notes"),
                            publishedAt = published,
                            releasePageUrl = "https://stormgamesworld.ru/programs?repo=STORM_N64&tag=$ver",
                            sourceLabel = "STORM GAMES WORLD",
                            apkAsset = apk,
                        )
                    )
                }
                MirrorFetchOutcome(true, out)
            }
        }.getOrElse { err ->
            MirrorFetchOutcome(false, emptyList(), err.message ?: "SGW error")
        }
    }

    internal fun verifyApkZipHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 64L) return false
        return runCatching {
            val header = ByteArray(4)
            FileInputStream(file).use { input ->
                if (input.read(header) < 4) return false
            }
            header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }.getOrDefault(false)
    }

    suspend fun downloadApk(
        context: Context,
        release: UpdateReleaseInfo,
        fallbackUrl: String? = null,
        fallbackSourceName: String? = null,
        onCallCreated: ((Call) -> Unit)? = null,
        onProgress: (UpdateDownloadState) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val notifier = UpdateNotificationHelper(context.applicationContext)
        val asset = release.apkAsset ?: run {
            val err = StormN64Application.appString(R.string.err_apk_missing)
            notifier.showFailed(err)
            onProgress(UpdateDownloadState.Error(err))
            return@withContext
        }

        val fileName = asset.name.ifBlank { "STORM_N64_${release.version}.apk" }
        val finalFile = File(context.cacheDir, fileName)
        val tmpFile = File(context.cacheDir, "$fileName.tmp")

        val urls = buildList {
            if (asset.url.isNotBlank()) add(asset.url)
            val fb = fallbackUrl?.trim().orEmpty()
            if (fb.isNotBlank() && none { it.equals(fb, ignoreCase = true) }) {
                add(fb)
            }
        }
        if (urls.isEmpty()) {
            val err = StormN64Application.appString(R.string.err_url_missing)
            notifier.showFailed(err)
            onProgress(UpdateDownloadState.Error(err))
            return@withContext
        }

        var lastError: String? = null
        for ((index, targetUrl) in urls.withIndex()) {
            if (tmpFile.exists()) tmpFile.delete()
            val outcome = runCatching {
                val req = Request.Builder().url(targetUrl).header("User-Agent", USER_AGENT).build()
                val call = client.newCall(req)
                onCallCreated?.invoke(call)
                call.execute().use { resp ->
                    if (!resp.isSuccessful) error(StormN64Application.appString(R.string.err_http_fmt, resp.code))
                    val body = resp.body ?: error(StormN64Application.appString(R.string.err_empty_body))
                    val total = body.contentLength().takeIf { it > 0L } ?: asset.sizeBytes
                    val buf = ByteArray(32768)
                    var readTotal = 0L
                    var lastTickMs = System.currentTimeMillis()
                    var bytesSinceTick = 0L
                    var emaSpeed = 0.0

                    onProgress(UpdateDownloadState.Downloading(0L, total, 0L))
                    notifier.showDownloading(release.version, 0L, total)

                    body.byteStream().use { input ->
                        FileOutputStream(tmpFile).use { output ->
                            while (true) {
                                val r = input.read(buf)
                                if (r <= 0) break
                                output.write(buf, 0, r)
                                readTotal += r
                                bytesSinceTick += r
                                val now = System.currentTimeMillis()
                                val elapsed = now - lastTickMs
                                if (elapsed >= 250L) {
                                    val instant = (bytesSinceTick.toDouble() * 1000.0) / elapsed.coerceAtLeast(1L).toDouble()
                                    emaSpeed = if (emaSpeed <= 1.0) instant else (emaSpeed * 0.65 + instant * 0.35)
                                    lastTickMs = now
                                    bytesSinceTick = 0L
                                    notifier.showDownloading(release.version, readTotal, total)
                                    onProgress(UpdateDownloadState.Downloading(readTotal, total, emaSpeed.toLong()))
                                }
                            }
                            output.flush()
                        }
                    }

                    if (total > 0L && readTotal < total) {
                        error(StormN64Application.appString(R.string.err_incomplete_download_fmt, readTotal, total))
                    }
                    if (!verifyApkZipHeader(tmpFile)) {
                        error(StormN64Application.appString(R.string.err_invalid_apk))
                    }

                    onProgress(UpdateDownloadState.Downloading(readTotal, total.coerceAtLeast(readTotal), emaSpeed.toLong()))
                    if (finalFile.exists()) finalFile.delete()
                    if (!tmpFile.renameTo(finalFile)) {
                        tmpFile.copyTo(finalFile, overwrite = true)
                        tmpFile.delete()
                    }
                    finalFile
                }
            }

            if (outcome.isSuccess) {
                val readyFile = outcome.getOrThrow()
                notifier.showReadyToInstall(release.version, buildInstallApkIntent(context, readyFile))
                onProgress(UpdateDownloadState.Ready(readyFile))
                return@withContext
            }

            val err = outcome.exceptionOrNull()
            if (tmpFile.exists()) tmpFile.delete()
            if (err is CancellationException) {
                notifier.cancel()
                onProgress(UpdateDownloadState.Idle)
                throw err
            }
            val srcNote = if (index > 0 && !fallbackSourceName.isNullOrBlank()) "$fallbackSourceName: " else ""
            lastError = "$srcNote${err?.message ?: StormN64Application.appString(R.string.err_download_failed)}"
        }

        val finalMsg = lastError ?: StormN64Application.appString(R.string.err_download_failed)
        notifier.showFailed(finalMsg)
        onProgress(UpdateDownloadState.Error(finalMsg))
    }

    fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
        val uri = UpdateContentProvider.getUpdateFileUri(context, apkFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun installApk(context: Context, apkFile: File) {
        UpdateNotificationHelper(context.applicationContext).cancel()
        context.startActivity(buildInstallApkIntent(context, apkFile))
    }

    fun installApkWithPermissionCheck(activity: Activity, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.packageManager.canRequestPackageInstalls()) {
            StormUpdateSession.setPendingInstallFile(apkFile)
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}"),
            )
            activity.startActivity(permIntent)
            return false
        }
        StormUpdateSession.setPendingInstallFile(null)
        installApk(activity, apkFile)
        return true
    }

    fun compareVersions(a: String, b: String): Int {
        val pa = a.trim().removePrefix("v").removePrefix("V").split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val pb = b.trim().removePrefix("v").removePrefix("V").split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val max = maxOf(pa.size, pb.size)
        for (i in 0 until max) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}

object StormUpdateSession {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val state: StateFlow<UpdateDownloadState> = _state.asStateFlow()

    private val _isBackgrounded = MutableStateFlow(false)
    val isBackgrounded: StateFlow<Boolean> = _isBackgrounded.asStateFlow()

    private var activeJob: Job? = null
    private var activeCall: Call? = null

    @Volatile
    private var pendingInstallFile: File? = null

    fun setPendingInstallFile(file: File?) {
        pendingInstallFile = file
    }

    fun retryPendingInstallIfPermitted(activity: Activity) {
        val pending = pendingInstallFile ?: return
        if (!pending.exists()) {
            pendingInstallFile = null
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || activity.packageManager.canRequestPackageInstalls()) {
            pendingInstallFile = null
            StormUpdateMirrorClient.installApk(activity, pending)
        }
    }

    fun startDownload(
        context: Context,
        bundle: DualMirrorUpdateBundle,
        selectedRelease: UpdateReleaseInfo,
    ) {
        val appCtx = context.applicationContext
        val fallbackRelease = when {
            selectedRelease.sourceLabel.equals("GitHub", ignoreCase = true) -> bundle.stormRelease
            else -> bundle.githubRelease
        }
        activeCall?.cancel()
        activeJob?.cancel()
        _isBackgrounded.value = false
        _state.value = UpdateDownloadState.Downloading(
            bytesRead = 0L,
            totalBytes = selectedRelease.apkAsset?.sizeBytes ?: 0L,
            speedBytesPerSec = 0L,
        )
        activeJob = appScope.launch {
            StormUpdateMirrorClient.downloadApk(
                context = appCtx,
                release = selectedRelease,
                fallbackUrl = fallbackRelease?.apkAsset?.url,
                fallbackSourceName = fallbackRelease?.sourceLabel,
                onCallCreated = { call -> activeCall = call },
                onProgress = { st -> _state.value = st },
            )
        }
    }

    fun moveToBackground() {
        _isBackgrounded.value = true
    }

    fun showForeground() {
        _isBackgrounded.value = false
    }

    fun cancelDownload() {
        activeCall?.cancel()
        activeCall = null
        activeJob?.cancel()
        activeJob = null
        _isBackgrounded.value = false
        _state.value = UpdateDownloadState.Idle
    }

    fun resetState() {
        if (activeJob?.isActive == true) return
        _isBackgrounded.value = false
        _state.value = UpdateDownloadState.Idle
    }
}
