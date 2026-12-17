package com.stormn64.emulator.ui.sgw

import android.text.format.Formatter
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.stormn64.emulator.ui.common.stormTvFocusRing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import com.stormn64.emulator.R
import com.stormn64.emulator.data.RomRepository
import com.stormn64.emulator.sgw.SgwDownloadProgress
import com.stormn64.emulator.sgw.SgwEntryStatus
import com.stormn64.emulator.sgw.SgwGameEntry
import com.stormn64.emulator.sgw.SgwPlatform
import com.stormn64.emulator.sgw.SgwUpdateCandidate
import com.stormn64.emulator.sgw.SgwVersionMatcher
import com.stormn64.emulator.ui.common.StormBoxArtAspectRatio
import com.stormn64.emulator.ui.common.StormColorPill
import com.stormn64.emulator.ui.common.StormDsDialogScaffold
import com.stormn64.emulator.ui.common.StormPillPalette
import com.stormn64.emulator.ui.common.bouncingClickable
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SgwSelectedDetailsCard(
    item: SgwDisplayItem,
    isBusy: Boolean,
    downloadProgress: SgwDownloadProgress?,
    pills: StormPillPalette,
    imageLoader: ImageLoader,
    coverFile: File?,
    onResolveCover: () -> Unit,
    showCloseButton: Boolean,
    onClose: () -> Unit,
    onDownloadEntry: (SgwGameEntry) -> Unit,
    onUpdateRom: (SgwUpdateCandidate) -> Unit,
    onCancelDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = watermelon
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val entry = item.entry
    val scrollState = rememberScrollState()

    var copiedId by remember(entry.id, entry.serialId) { mutableStateOf(false) }
    LaunchedEffect(copiedId) {
        if (copiedId) {
            delay(1600L)
            copiedId = false
        }
    }

    val cleanVersion = SgwVersionMatcher.baseGameVersion(entry).ifBlank { "1.0" }
    val cleanTransVer = entry.translationVersion?.let(SgwVersionMatcher::stripVersionPrefix).orEmpty()
    val copyTarget = entry.serialId?.takeIf { it.isNotBlank() }
        ?: entry.codeName?.takeIf { it.isNotBlank() }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.5.dp, colors.green, RoundedCornerShape(12.dp))
            .verticalScroll(scrollState)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header Row: Region-Matched Cover + Title + Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .aspectRatio(StormBoxArtAspectRatio),
            ) {
                SgwEntryCoverBox(
                    entry = entry,
                    imageLoader = imageLoader,
                    coverFile = coverFile,
                    onResolveCover = onResolveCover,
                    isUpdate = item.installStatus == SgwEntryStatus.UPDATE_AVAILABLE,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = entry.title,
                        color = colors.text,
                        fontFamily = Manrope,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (showCloseButton) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = colors.text3,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onClose() },
                        )
                    }
                }

                // Badges Row 1
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StormColorPill(
                        text = "${stringResource(R.string.sgw_meta_version)}: $cleanVersion",
                        bg = pills.cyanBg,
                        textColor = pills.cyanText,
                        fontSize = 10.sp,
                    )
                    if (!entry.codeName.isNullOrBlank()) {
                        StormColorPill(
                            text = entry.codeName,
                            bg = pills.purpleBg,
                            textColor = pills.purpleText,
                            fontSize = 10.sp,
                            mono = true,
                        )
                    }
                    if (entry.fileSizeBytes > 0L) {
                        StormColorPill(
                            text = Formatter.formatShortFileSize(context, entry.fileSizeBytes),
                            bg = pills.amberBg,
                            textColor = pills.amberText,
                            fontSize = 10.sp,
                        )
                    }
                }

                // Badges Row 2
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (entry.regions.isNotEmpty()) {
                        StormColorPill(
                            text = entry.regions.map { RomRepository.localizedRegion(it) }.joinToString(", "),
                            bg = pills.blueBg,
                            textColor = pills.blueText,
                            fontSize = 10.sp,
                        )
                    }
                    if (!entry.translatorTeam.isNullOrBlank()) {
                        val trProgress = entry.translationProgress?.let { " · $it%" }.orEmpty()
                        StormColorPill(
                            text = "${entry.translatorTeam}$trProgress",
                            bg = pills.emeraldBg,
                            textColor = if (entry.isStormTeam) pills.stormTeamText else pills.emeraldText,
                            fontSize = 10.sp,
                        )
                    }
                    if (cleanTransVer.isNotBlank() || !entry.translationType.isNullOrBlank()) {
                        val typeStr = entry.translationType?.takeIf { it.isNotBlank() }?.let { formatTranslationType(it) }
                        val label = listOfNotNull(
                            cleanTransVer.takeIf { it.isNotBlank() }?.let { stringResource(R.string.sgw_translation_ver_short, it) },
                            typeStr,
                        ).joinToString(" · ")
                        if (label.isNotBlank()) {
                            StormColorPill(
                                text = label,
                                bg = pills.purpleBg,
                                textColor = pills.purpleText,
                                fontSize = 10.sp,
                            )
                        }
                    }
                }

                // Platform + Copyable Title ID
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StormColorPill(
                        text = entry.platform.label,
                        bg = if (entry.platform == SgwPlatform.ALECK64) pills.purpleBg else pills.cyanBg,
                        textColor = if (entry.platform == SgwPlatform.ALECK64) pills.purpleText else pills.cyanText,
                        fontSize = 9.5.sp,
                    )
                    if (copyTarget != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(colors.surface2)
                                .border(0.8.dp, colors.line, RoundedCornerShape(5.dp))
                                .clickable {
                                    clipboard.setText(AnnotatedString(copyTarget))
                                    copiedId = true
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "ID: $copyTarget",
                                color = pills.blueText,
                                fontFamily = WatermelonMono,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Icon(
                                imageVector = if (copiedId) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                contentDescription = stringResource(R.string.sgw_copy_id),
                                tint = if (copiedId) pills.emeraldText else colors.text3,
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = stringResource(if (copiedId) R.string.sgw_copied else R.string.sgw_copy_id),
                                color = if (copiedId) pills.emeraldText else colors.text2,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // Update Diff / Save Migration Hint
        item.updateCandidate?.let { upd ->
            val localVer = upd.localVersion?.let(SgwVersionMatcher::stripVersionPrefix)?.ifBlank { null } ?: "1.0"
            val remoteVer = SgwVersionMatcher.effectiveVersion(entry).ifBlank { "1.0" }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(pills.emeraldBg)
                    .border(0.8.dp, pills.emeraldText.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "$localVer -> $remoteVer",
                    color = pills.emeraldText,
                    fontFamily = WatermelonMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                )
                Text(
                    text = stringResource(R.string.sgw_save_preserve_hint),
                    color = colors.text2,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                )
            }
        }

        // Description / Translation Notes (STORM DS exact style)
        val notes = entry.translationNotes?.trim().orEmpty()
        if (notes.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface2)
                    .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.sgw_details_description_title),
                    color = colors.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                )
                Text(
                    text = notes,
                    color = colors.text2,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
        }

        // Action Button or Live Progress Bar for Selected Entry
        val isDownloadingThis = downloadProgress != null && downloadProgress.entryId == entry.id
        if (isDownloadingThis && downloadProgress != null) {
            SgwInlineDownloadProgress(
                downloadProgress = downloadProgress,
                onCancelDownload = onCancelDownload,
            )
        } else {
            when (item.installStatus) {
                SgwEntryStatus.UPDATE_AVAILABLE -> {
                    val updBtnSrc = remember(entry.entryKey) { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isBusy) colors.surface3 else colors.green)
                            .stormTvFocusRing(updBtnSrc, shape = RoundedCornerShape(8.dp))
                            .bouncingClickable(interactionSource = updBtnSrc, enabled = !isBusy) {
                                item.updateCandidate?.let(onUpdateRom)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.sgw_update_replace_action),
                            color = Color(0xFF07131A),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
                SgwEntryStatus.INSTALLED -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(pills.emeraldBg)
                            .border(1.dp, pills.emeraldText.copy(alpha = 0.65f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.sgw_status_installed),
                            color = pills.emeraldText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
                SgwEntryStatus.NOT_INSTALLED -> {
                    val dlBtnSrc = remember(entry.entryKey) { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isBusy) colors.surface3 else colors.red)
                            .stormTvFocusRing(dlBtnSrc, shape = RoundedCornerShape(8.dp))
                            .bouncingClickable(interactionSource = dlBtnSrc, enabled = !isBusy) {
                                onDownloadEntry(entry)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.sgw_download_action),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
}


@Composable
internal fun SgwGlobalDownloadBar(
    downloadProgress: SgwDownloadProgress,
    onCancelDownload: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val dlStr = Formatter.formatShortFileSize(context, downloadProgress.downloadedBytes)
    val totStr = if (downloadProgress.totalBytes > 0L) {
        " / ${Formatter.formatShortFileSize(context, downloadProgress.totalBytes)}"
    } else ""
    val frac = if (downloadProgress.totalBytes > 0L) {
        (downloadProgress.downloadedBytes.toFloat() / downloadProgress.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface2)
            .border(1.dp, colors.green, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${downloadProgress.statusText}: ${downloadProgress.title}",
                color = colors.text,
                fontFamily = Manrope,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(android.R.string.cancel),
                color = colors.red,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                modifier = Modifier.clickable(onClick = onCancelDownload),
            )
        }
        if (frac != null) {
            LinearProgressIndicator(
                progress = frac,
                color = colors.green,
                backgroundColor = colors.surface3,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        } else {
            LinearProgressIndicator(
                color = colors.green,
                backgroundColor = colors.surface3,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        }
        Text(
            text = "$dlStr$totStr",
            color = colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 10.5.sp,
        )
    }
}

@Composable
internal fun SgwInlineDownloadProgress(
    downloadProgress: SgwDownloadProgress,
    onCancelDownload: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val dlStr = Formatter.formatShortFileSize(context, downloadProgress.downloadedBytes)
    val totStr = if (downloadProgress.totalBytes > 0L) {
        " / ${Formatter.formatShortFileSize(context, downloadProgress.totalBytes)}"
    } else ""
    val frac = if (downloadProgress.totalBytes > 0L) {
        (downloadProgress.downloadedBytes.toFloat() / downloadProgress.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface2)
            .border(1.dp, colors.green, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${downloadProgress.statusText} ($dlStr$totStr)",
                color = colors.green,
                fontFamily = WatermelonMono,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(android.R.string.cancel),
                color = colors.red,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                modifier = Modifier.clickable(onClick = onCancelDownload),
            )
        }
        if (frac != null) {
            LinearProgressIndicator(
                progress = frac,
                color = colors.green,
                backgroundColor = colors.surface3,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        } else {
            LinearProgressIndicator(
                color = colors.green,
                backgroundColor = colors.surface3,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
            )
        }
    }
}


@Composable
internal fun SgwSortModeDialog(
    sortMode: SgwSortMode,
    onSelectSortMode: (SgwSortMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.sgw_sort_title),
        icon = Icons.Filled.FilterList,
        iconTint = colors.green,
        maxWidth = 400.dp,
        maxHeightFraction = 0.85f,
        fillHeight = false,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SgwSortMode.entries.forEach { mode ->
                val selected = mode == sortMode
                val optSrc = remember(mode) { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) colors.greenDim else colors.surface2)
                        .border(
                            1.dp,
                            if (selected) colors.green else colors.line,
                            RoundedCornerShape(12.dp),
                        )
                        .stormTvFocusRing(optSrc, shape = RoundedCornerShape(12.dp))
                        .clickable(interactionSource = optSrc, indication = LocalIndication.current) {
                            onSelectSortMode(mode)
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(mode.labelRes),
                        color = if (selected) colors.green else colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.green,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
