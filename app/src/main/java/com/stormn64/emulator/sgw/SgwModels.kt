package com.stormn64.emulator.sgw

import android.net.Uri
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.model.RomEntry
import kotlinx.serialization.Serializable
import ru.stormgames.n64.NativeCore

enum class SgwPlatform(val platformId: Int, val label: String, val linkedGroup: String) {
    N64(181, "Nintendo 64", "n64_family"),
    N64DD(182, "Nintendo 64DD", "n64dd"),
    IQUE(195, "Nintendo iQue Player", "n64_family"),
    ALECK64(572, "Seta Aleck 64", "aleck64");

    fun matchesFilter(entry: SgwGameEntry): Boolean =
        entry.platform == this || entry.platform.linkedGroup == linkedGroup

    fun matchesPlatform(other: SgwPlatform): Boolean =
        other == this || other.linkedGroup == linkedGroup

    fun toConsoleSystem(): ConsoleSystem = when (this) {
        N64 -> ConsoleSystem.N64
        N64DD -> ConsoleSystem.N64DD
        IQUE -> ConsoleSystem.IQUE
        ALECK64 -> ConsoleSystem.ALECK64
    }

    companion object {
        fun matchesFilter(filterPlatform: SgwPlatform?, entry: SgwGameEntry): Boolean =
            filterPlatform == null || filterPlatform.matchesFilter(entry)

        fun fromPlatformId(id: Int): SgwPlatform? = entries.firstOrNull { it.platformId == id }

        fun fromConsoleSystem(system: ConsoleSystem): SgwPlatform = when (system) {
            ConsoleSystem.N64 -> N64
            ConsoleSystem.N64DD -> N64DD
            ConsoleSystem.IQUE -> IQUE
            ConsoleSystem.ALECK64 -> ALECK64
        }

        fun fromNativePlatform(platform: Int): SgwPlatform = when (platform) {
            NativeCore.PLATFORM_N64DD -> N64DD
            NativeCore.PLATFORM_IQUE -> IQUE
            NativeCore.PLATFORM_ALECK64 -> ALECK64
            else -> N64
        }
    }
}

enum class SgwSourceKind {
    MAIN_CATALOG,
    TRANSLATION,
}

enum class SgwEntryStatus {
    NOT_INSTALLED,
    INSTALLED,
    UPDATE_AVAILABLE,
}

data class SgwTranslationRelease(
    val id: Int,
    val gameId: Int,
    val version: String,
    val translatorTeam: String,
    val notes: String,
    val fileUrl: String,
    val fileSizeBytes: Long,
    val updatedAt: String,
    val translationType: String? = null,
    val progress: Int? = null,
    val fileName: String? = null,
)

data class SgwGameEntry(
    val id: Int,
    val title: String,
    val normalizedTitle: String,
    val platform: SgwPlatform,
    val version: String,
    val releaseYear: Int?,
    val fileSizeBytes: Long,
    val coverUrl: String?,
    val downloadUrl: String,
    val fallbackDownloadUrl: String?,
    val sourceKind: SgwSourceKind,
    val hasTranslation: Boolean = false,
    val translatorTeam: String? = null,
    val translationReleaseId: Int? = null,
    val isStormTeam: Boolean = false,
    val regions: List<String> = emptyList(),
    val codeName: String? = null,
    val serialId: String? = null,
    val translationVersion: String? = null,
    val translationType: String? = null,
    val translationProgress: Int? = null,
    val translationNotes: String? = null,
    val fallbackDownloadUrls: List<String> = emptyList(),
    val md5: String? = null,
    val crc: String? = null,
    val chdSha1: String? = null,
    val fileName: String? = null,
    val gameVersion: String? = null,
) {
    val entryKey: String
        get() = "${platform.name}_${sourceKind.name}_${id}_${translationReleaseId ?: 0}"
}

data class SgwUpdateCandidate(
    val localRom: RomEntry,
    val localVersion: String?,
    val remoteEntry: SgwGameEntry,
    val updateReason: SgwUpdateReason,
)

enum class SgwUpdateReason {
    NEWER_VERSION,
    RUSSIAN_TRANSLATION_AVAILABLE,
    TRANSLATION_UPDATE,
}

data class SgwCatalogSnapshot(
    val n64Games: List<SgwGameEntry> = emptyList(),
    val n64ddGames: List<SgwGameEntry> = emptyList(),
    val iqueGames: List<SgwGameEntry> = emptyList(),
    val aleck64Games: List<SgwGameEntry> = emptyList(),
    val translations: List<SgwGameEntry> = emptyList(),
    val updates: List<SgwUpdateCandidate> = emptyList(),
    val fetchedAtEpochMs: Long = 0L,
    val errorMessage: String? = null,
) {
    val allMainGames: List<SgwGameEntry>
        get() = n64Games + n64ddGames + iqueGames + aleck64Games
}

data class SgwDownloadProgress(
    val entryId: Int,
    val title: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val statusText: String,
    val isCompleted: Boolean = false,
    val isError: Boolean = false,
)

data class SgwReplaceResult(
    val success: Boolean,
    val newRomUri: Uri? = null,
    val newFileName: String? = null,
    val migratedSavesCount: Int = 0,
    val migratedStatesCount: Int = 0,
    val errorMessage: String? = null,
    val httpStatusCode: Int? = null,
)

@Serializable
data class SgwInstalledMeta(
    val uriString: String = "",
    val gameId: Int = 0,
    val releaseId: Int = 0,
    val platform: SgwPlatform? = null,
    val version: String = "",
    val translationVersion: String? = null,
    val internalBuild: Int = 0,
    val md5: String? = null,
    val crc32: String? = null,
    val isRussian: Boolean = false,
    val isTranslated: Boolean = false,
    val isStormTeam: Boolean = false,
    val translatorTeam: String? = null,
    val fileName: String = "",
    val regions: List<String> = emptyList(),
    val installedAtEpochMs: Long = 0L,
)
