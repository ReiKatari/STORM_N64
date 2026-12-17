package com.stormn64.emulator.ui.sgw

import android.text.format.Formatter
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.stormn64.emulator.ui.common.stormTvFocusRing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.Translate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stormn64.emulator.R
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.model.ConsoleSystem
import com.stormn64.emulator.sgw.SgwEntryStatus
import com.stormn64.emulator.sgw.SgwGameEntry
import com.stormn64.emulator.sgw.SgwPlatform
import com.stormn64.emulator.sgw.SgwReplaceResult
import com.stormn64.emulator.sgw.SgwUpdateCandidate
import com.stormn64.emulator.sgw.SgwUpdateReason
import com.stormn64.emulator.sgw.SgwVersionMatcher
import com.stormn64.emulator.ui.common.StormBoxArtAspectRatio
import com.stormn64.emulator.ui.common.StormColorPill
import com.stormn64.emulator.ui.common.StormPillPalette
import com.stormn64.emulator.ui.common.bouncingClickable
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.io.File
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SgwGameCard(
    entry: SgwGameEntry,
    installStatus: SgwEntryStatus,
    updateCandidate: SgwUpdateCandidate?,
    isSelected: Boolean,
    highlighted: Boolean,
    downloadingThis: Boolean,
    busy: Boolean,
    pills: StormPillPalette,
    imageLoader: ImageLoader,
    coverFile: File?,
    focusRequester: FocusRequester? = null,
    onResolveCover: () -> Unit,
    onSelect: () -> Unit,
    onActionClick: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val cardSrc = remember(entry.entryKey) { MutableInteractionSource() }

    val cleanVersion = SgwVersionMatcher.baseGameVersion(entry).ifBlank { "1.0" }
    val cleanTransVer = entry.translationVersion?.let(SgwVersionMatcher::stripVersionPrefix).orEmpty()
    val localVerClean = updateCandidate?.localVersion?.let(SgwVersionMatcher::stripVersionPrefix)?.ifBlank { null }
    val remoteVerClean = SgwVersionMatcher.effectiveVersion(entry).ifBlank { "1.0" }

    val borderWidth = if (isSelected || highlighted) 1.7.dp else 1.dp
    val borderColor = when {
        isSelected || highlighted -> colors.green
        installStatus == SgwEntryStatus.UPDATE_AVAILABLE -> colors.green.copy(alpha = 0.65f)
        else -> colors.line
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) colors.greenDim else colors.surface)
            .border(borderWidth, borderColor, RoundedCornerShape(10.dp))
            .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
            .stormTvFocusRing(cardSrc, shape = RoundedCornerShape(10.dp))
            .clickable(interactionSource = cardSrc, indication = LocalIndication.current) { onSelect() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Region-matched Box Art
        Box(
            modifier = Modifier
                .width(64.dp)
                .aspectRatio(StormBoxArtAspectRatio),
        ) {
            SgwEntryCoverBox(
                entry = entry,
                imageLoader = imageLoader,
                coverFile = coverFile,
                onResolveCover = onResolveCover,
                isUpdate = installStatus == SgwEntryStatus.UPDATE_AVAILABLE,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(Modifier.width(11.dp))

        // Middle: Title + Row 1 Color Pills + Row 2 Color Pills + Update Reason + Monospace ID
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = entry.title,
                color = colors.text,
                fontFamily = Manrope,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                lineHeight = 16.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            // Row 1: Version, Translation Version / CodeName, File Size
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val versionBadgeText = if (updateCandidate != null && !localVerClean.isNullOrBlank()) {
                    "$localVerClean -> $remoteVerClean"
                } else {
                    cleanVersion
                }
                StormColorPill(
                    text = versionBadgeText,
                    bg = pills.cyanBg,
                    textColor = pills.cyanText,
                    fontSize = 9.5.sp,
                    mono = true,
                )

                if (cleanTransVer.isNotBlank()) {
                    StormColorPill(
                        text = stringResource(R.string.sgw_translation_ver_short, cleanTransVer),
                        bg = pills.purpleBg,
                        textColor = pills.purpleText,
                        fontSize = 9.5.sp,
                    )
                } else if (!entry.codeName.isNullOrBlank()) {
                    StormColorPill(
                        text = entry.codeName,
                        bg = pills.purpleBg,
                        textColor = pills.purpleText,
                        fontSize = 9.5.sp,
                        mono = true,
                    )
                }

                if (entry.fileSizeBytes > 0L) {
                    StormColorPill(
                        text = Formatter.formatShortFileSize(context, entry.fileSizeBytes),
                        bg = pills.amberBg,
                        textColor = pills.amberText,
                        fontSize = 9.5.sp,
                    )
                }
            }

            // Row 2: Region, Translator, Translation Type & Progress
            val hasRow2 = entry.regions.isNotEmpty() ||
                !entry.translatorTeam.isNullOrBlank() ||
                !entry.translationType.isNullOrBlank() ||
                entry.translationProgress != null

            if (hasRow2) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (entry.regions.isNotEmpty()) {
                        StormColorPill(
                            text = entry.regions.map { RomRepository.localizedRegion(it) }.joinToString(", "),
                            bg = pills.blueBg,
                            textColor = pills.blueText,
                            fontSize = 9.5.sp,
                        )
                    }
                    if (!entry.translatorTeam.isNullOrBlank()) {
                        StormColorPill(
                            text = entry.translatorTeam,
                            bg = pills.emeraldBg,
                            textColor = if (entry.isStormTeam) pills.stormTeamText else pills.emeraldText,
                            fontSize = 9.5.sp,
                        )
                    }
                    val typePart = entry.translationType?.takeIf { it.isNotBlank() }?.let { formatTranslationType(it) }
                    val progPart = entry.translationProgress?.let { "$it%" }
                    val typeProgText = listOfNotNull(typePart, progPart).joinToString(" ")
                    if (typeProgText.isNotBlank()) {
                        StormColorPill(
                            text = typeProgText,
                            bg = pills.purpleBg,
                            textColor = pills.purpleText,
                            fontSize = 9.5.sp,
                        )
                    }
                }
            }

            if (updateCandidate != null) {
                val reasonText = when (updateCandidate.updateReason) {
                    SgwUpdateReason.RUSSIAN_TRANSLATION_AVAILABLE -> stringResource(R.string.sgw_reason_rus_available)
                    SgwUpdateReason.TRANSLATION_UPDATE -> stringResource(R.string.sgw_reason_trans_update)
                    SgwUpdateReason.NEWER_VERSION -> stringResource(R.string.sgw_reason_new_version)
                }
                Text(
                    text = reasonText,
                    color = pills.emeraldText,
                    fontFamily = Manrope,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val serialLine = listOfNotNull(
                entry.serialId?.takeIf { it.isNotBlank() },
                entry.codeName?.takeIf { it.isNotBlank() && it != entry.serialId },
            ).distinct().joinToString(" · ")
            if (serialLine.isNotBlank()) {
                Text(
                    text = serialLine,
                    color = colors.text3,
                    fontFamily = WatermelonMono,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // Right: Compact Action Pill (100% STORM DS style - Installed is non-clickable)
        when {
            downloadingThis -> {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 82.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(pills.amberBg)
                        .border(1.dp, pills.amberText.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sgw_downloading_short),
                        color = pills.amberText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
            installStatus == SgwEntryStatus.UPDATE_AVAILABLE -> {
                val updSrc = remember(entry.entryKey) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 82.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (busy) colors.surface3 else colors.green)
                        .stormTvFocusRing(updSrc, shape = RoundedCornerShape(8.dp))
                        .bouncingClickable(interactionSource = updSrc, enabled = !busy, onClick = onActionClick)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sgw_update_replace_action),
                        color = Color(0xFF07131A),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
            installStatus == SgwEntryStatus.INSTALLED -> {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 82.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(pills.emeraldBg)
                        .border(1.dp, pills.emeraldText.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sgw_status_installed),
                        color = pills.emeraldText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                    )
                }
            }
            else -> {
                val dlSrc = remember(entry.entryKey) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 82.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (busy) colors.surface3 else colors.red)
                        .stormTvFocusRing(dlSrc, shape = RoundedCornerShape(8.dp))
                        .bouncingClickable(interactionSource = dlSrc, enabled = !busy, onClick = onActionClick)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sgw_download_action),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}


@Composable
internal fun SgwDetailsPlaceholderCard(modifier: Modifier = Modifier) {
    val colors = watermelon
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(12.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.CloudDownload,
            contentDescription = null,
            tint = colors.green.copy(alpha = 0.7f),
            modifier = Modifier.size(34.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.sgw_select_game_hint),
            color = colors.text2,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}


@Composable
internal fun SgwEntryCoverBox(
    entry: SgwGameEntry,
    imageLoader: ImageLoader,
    coverFile: File?,
    onResolveCover: () -> Unit,
    isUpdate: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val remoteUrl = entry.coverUrl?.takeIf { it.isNotBlank() }

    LaunchedEffect(entry.entryKey, remoteUrl) {
        if (remoteUrl == null) {
            onResolveCover()
        }
    }

    val modelData: Any? = when {
        coverFile != null && coverFile.exists() && coverFile.length() > 128L -> coverFile
        remoteUrl != null -> remoteUrl
        else -> null
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (modelData != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(modelData)
                    .crossfade(true)
                    .build(),
                imageLoader = imageLoader,
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val fallbackIcon = when {
                isUpdate -> Icons.Filled.SystemUpdateAlt
                entry.hasTranslation -> Icons.Filled.Translate
                else -> Icons.Filled.CloudDownload
            }
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = if (isUpdate || entry.isStormTeam) colors.green else colors.text3,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
internal fun SgwEmptyState(
    text: String,
    actionLabel: String?,
    isDestructiveAction: Boolean = false,
    onAction: () -> Unit,
) {
    val colors = watermelon
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.CloudDownload,
            contentDescription = null,
            tint = colors.text3,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = text,
            color = colors.text2,
            fontSize = 13.5.sp,
            textAlign = TextAlign.Center,
        )
        if (!actionLabel.isNullOrBlank()) {
            Spacer(Modifier.height(14.dp))
            val btnBg = if (isDestructiveAction) colors.red else colors.greenDim
            val btnBorder = if (isDestructiveAction) colors.red else colors.green
            val btnFg = if (isDestructiveAction) Color.White else colors.green
            val ctaSrc = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(btnBg)
                    .border(1.dp, btnBorder, RoundedCornerShape(10.dp))
                    .stormTvFocusRing(ctaSrc, shape = RoundedCornerShape(10.dp))
                    .clickable(interactionSource = ctaSrc, indication = LocalIndication.current, onClick = onAction)
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(
                    text = actionLabel,
                    color = btnFg,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

internal fun consoleSystemShortBadge(system: ConsoleSystem): Pair<String, Color> = when (system) {
    ConsoleSystem.N64 -> system.label to Color(0xD94F46E5)
    ConsoleSystem.N64DD -> system.label to Color(0xD9DC2626)
    ConsoleSystem.IQUE -> system.label to Color(0xD9059669)
    ConsoleSystem.ALECK64 -> system.label to Color(0xD9D97706)
}

@Composable
internal fun formatTranslationType(raw: String): String {
    val normalized = raw.trim().uppercase(Locale.ROOT).replace('-', '_').replace(' ', '_')
    return when (normalized) {
        "TEXT_AND_TEXTURES" -> stringResource(R.string.sgw_trans_type_text_and_textures)
        "TEXT_ONLY", "TEXT" -> stringResource(R.string.sgw_trans_type_text_only)
        "TEXT_AND_VOICE" -> stringResource(R.string.sgw_trans_type_text_and_voice)
        "FULL", "TEXT_TEXTURES_VOICE" -> stringResource(R.string.sgw_trans_type_full)
        "VOICE", "VOICE_ONLY" -> stringResource(R.string.sgw_trans_type_voice)
        "SUBTITLES" -> stringResource(R.string.sgw_trans_type_subtitles)
        else -> {
            val locale = LocalLocale.current.platformLocale
            raw.trim()
                .replace('_', ' ')
                .lowercase(locale)
                .split(Regex("""\s+"""))
                .filter { it.isNotBlank() }
                .joinToString(" ") { word ->
                    word.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
                    }
                }
        }
    }
}

@Composable
internal fun SgwResultBanner(
    res: SgwReplaceResult,
    onDismissResult: () -> Unit,
) {
    val colors = watermelon
    val bgColor = if (res.success) colors.greenDim else colors.surface2
    val borderColor = if (res.success) colors.green else colors.red
    val message = if (res.success) {
        stringResource(
            R.string.sgw_operation_success,
            res.newFileName ?: "ROM",
            res.migratedSavesCount,
            res.migratedStatesCount,
        )
    } else {
        stringResource(
            R.string.sgw_operation_failed,
            res.errorMessage ?: stringResource(R.string.sgw_http_status_fmt, res.httpStatusCode ?: 0),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            color = colors.text,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = null,
            tint = colors.text2,
            modifier = Modifier
            .size(18.dp)
            .clickable(onClick = onDismissResult),
    )
}
}
