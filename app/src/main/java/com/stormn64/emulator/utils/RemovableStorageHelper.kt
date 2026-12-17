package com.stormn64.emulator.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class StorageVolumeKind {
    INTERNAL,
    MICRO_SD,
    USB_OTG,
}

data class StorageVolumeDescriptor(
    val kind: StorageVolumeKind,
    val label: String,
    val path: String?,
    val uuid: String?,
    val rootTreeUri: Uri?,
    val openTreeIntent: Intent? = null,
)

object RemovableStorageHelper {
    private const val VOLUME_CACHE_TTL_MS = 10_000L
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    private val pathCache = ConcurrentHashMap<String, String>()
    private val scanLock = Any()

    @Volatile
    private var lastScanElapsedMs: Long = 0L

    fun invalidateCache() {
        lastScanElapsedMs = 0L
        pathCache.clear()
    }

    internal fun resolveEffectiveUuid(
        rawUuid: String?,
        mediaStoreVolumeName: String?,
        description: String?,
        path: String?,
    ): String {
        rawUuid?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        mediaStoreVolumeName?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        path?.trim()?.trimEnd('/')?.let { cleanPath ->
            val lastSeg = cleanPath.substringAfterLast('/')
            if (cleanPath.startsWith("/storage/") && lastSeg.isNotBlank() &&
                !lastSeg.equals("emulated", ignoreCase = true) && !lastSeg.equals("self", ignoreCase = true)
            ) {
                return lastSeg
            }
        }
        val seed = listOfNotNull(description?.trim()?.takeIf { it.isNotBlank() }, path?.trim()?.takeIf { it.isNotBlank() })
            .joinToString("|")
            .ifBlank { "removable" }
        return "otg_${seed.hashCode().toUInt()}"
    }

    internal fun buildTreeFallbackUri(uuid: String?, isPrimary: Boolean): Uri? {
        val docUuid = if (isPrimary) "primary" else uuid?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            DocumentsContract.buildRootUri(EXTERNAL_STORAGE_AUTHORITY, docUuid)
        }.getOrNull() ?: runCatching {
            DocumentsContract.buildTreeDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "$docUuid:")
        }.getOrNull()
    }

    private fun ensureVolumesFresh(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (lastScanElapsedMs > 0L && (now - lastScanElapsedMs) < VOLUME_CACHE_TTL_MS) {
            return
        }
        synchronized(scanLock) {
            val recheck = SystemClock.elapsedRealtime()
            if (lastScanElapsedMs > 0L && (recheck - lastScanElapsedMs) < VOLUME_CACHE_TTL_MS) {
                return
            }
            val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            if (storageManager != null) {
                val fresh = HashMap<String, String>()
                for (volume in storageManager.storageVolumes) {
                    if (!volume.isRemovable) continue
                    val state = volume.state
                    if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                        continue
                    }
                    val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        volume.directory
                    } else {
                        runCatching {
                            val m = volume.javaClass.getMethod("getPathFile")
                            m.invoke(volume) as? File
                        }.getOrNull()
                    }
                    val mediaName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        runCatching { volume.mediaStoreVolumeName }.getOrNull()
                    } else null
                    val key = resolveEffectiveUuid(
                        rawUuid = volume.uuid,
                        mediaStoreVolumeName = mediaName,
                        description = runCatching { volume.getDescription(context) }.getOrNull(),
                        path = dir?.absolutePath,
                    )
                    if (dir != null) {
                        fresh[key.uppercase()] = dir.absolutePath
                    }
                }
                pathCache.clear()
                pathCache.putAll(fresh)
            }
            lastScanElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    fun getRemovableStoragePath(context: Context, idString: String): String? {
        val key = idString.uppercase()
        ensureVolumesFresh(context)
        return pathCache[key]
    }

    fun listStorageVolumes(context: Context): List<StorageVolumeDescriptor> {
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val result = mutableListOf<StorageVolumeDescriptor>()
        val internalDir = Environment.getExternalStorageDirectory()
        val primaryOsIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { storageManager?.primaryStorageVolume?.createOpenDocumentTreeIntent() }.getOrNull()
        } else null
        val primaryInitialExtra: Uri? = primaryOsIntent?.let { intent ->
            @Suppress("DEPRECATION")
            runCatching { intent.getParcelableExtra<Uri>(DocumentsContract.EXTRA_INITIAL_URI) }.getOrNull()
        }
        val primaryUri: Uri? = primaryInitialExtra ?: buildTreeFallbackUri("primary", isPrimary = true)
        result += StorageVolumeDescriptor(
            kind = StorageVolumeKind.INTERNAL,
            label = StormN64Application.appString(R.string.set_storage_internal),
            path = internalDir?.absolutePath,
            uuid = "primary",
            rootTreeUri = primaryUri,
            openTreeIntent = primaryOsIntent?.apply {
                addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
                )
            },
        )

        if (storageManager != null) {
            for (volume in storageManager.storageVolumes) {
                if (!volume.isRemovable) continue
                val state = volume.state
                if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                    continue
                }
                val dir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    volume.directory
                } else {
                    runCatching {
                        val m = volume.javaClass.getMethod("getPathFile")
                        m.invoke(volume) as? File
                    }.getOrNull()
                }
                val desc = runCatching { volume.getDescription(context) }.getOrNull().orEmpty()
                val mediaName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching { volume.mediaStoreVolumeName }.getOrNull()
                } else null
                val rawUuid = volume.uuid?.takeIf { it.isNotBlank() }
                val effectiveUuid = resolveEffectiveUuid(rawUuid, mediaName, desc, dir?.absolutePath)
                if (dir != null) {
                    pathCache[effectiveUuid.uppercase()] = dir.absolutePath
                }
                val lower = "$desc ${dir?.absolutePath.orEmpty()}".lowercase()
                val kind = if (lower.contains("usb") || lower.contains("otg") || rawUuid == null) {
                    StorageVolumeKind.USB_OTG
                } else {
                    StorageVolumeKind.MICRO_SD
                }
                val osIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching { volume.createOpenDocumentTreeIntent() }.getOrNull()?.apply {
                        addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
                        )
                    }
                } else null
                val extraUri: Uri? = osIntent?.let { intent ->
                    @Suppress("DEPRECATION")
                    runCatching { intent.getParcelableExtra<Uri>(DocumentsContract.EXTRA_INITIAL_URI) }.getOrNull()
                }
                val treeUri: Uri? = extraUri ?: buildTreeFallbackUri(rawUuid ?: mediaName, isPrimary = false)
                result += StorageVolumeDescriptor(
                    kind = kind,
                    label = desc.ifBlank {
                        if (kind == StorageVolumeKind.USB_OTG) "USB OTG" else StormN64Application.appString(R.string.set_storage_sd)
                    },
                    path = dir?.absolutePath,
                    uuid = effectiveUuid,
                    rootTreeUri = treeUri,
                    openTreeIntent = osIntent,
                )
            }
            lastScanElapsedMs = SystemClock.elapsedRealtime()
        }
        return result
    }
}
