package com.stormn64.emulator.update

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.common.StormDialogImmersiveEffect
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonColors
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import java.io.File
import java.util.Locale

@Composable
fun StormUpdateProgressDialog(
    version: String,
    downloadState: UpdateDownloadState,
    onMoveToBackground: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: (File) -> Unit,
) {
    val colors = watermelon
    val cleanVer = version.trim().removePrefix("v").removePrefix("V")
    var autoTriggeredPath by remember(cleanVer) { mutableStateOf<String?>(null) }

    LaunchedEffect(downloadState) {
        if (downloadState is UpdateDownloadState.Ready) {
            val path = downloadState.apkFile.absolutePath
            if (autoTriggeredPath != path) {
                autoTriggeredPath = path
                onInstallApk(downloadState.apkFile)
            }
        }
    }

    StormUpdateDialogCardShell(
        onDismiss = onMoveToBackground,
        title = stringResource(R.string.update_progress_title),
        subtitle = "STORM N64 $cleanVer",
        icon = Icons.Filled.SystemUpdate,
        iconTint = colors.green,
        maxWidth = 520.dp,
        colors = colors,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {

                when (downloadState) {
                    is UpdateDownloadState.Downloading -> {
                        val hasTotal = downloadState.totalBytes > 0L
                        val progress = if (hasTotal) {
                            (downloadState.bytesRead.toFloat() / downloadState.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val dlMb = downloadState.bytesRead / (1024.0 * 1024.0)
                        val totMb = downloadState.totalBytes / (1024.0 * 1024.0)
                        val speedMb = downloadState.speedBytesPerSec / (1024.0 * 1024.0)

                        if (hasTotal) {
                            LinearProgressIndicator(
                                progress = progress,
                                color = colors.green,
                                backgroundColor = colors.surface3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                        } else {
                            LinearProgressIndicator(
                                color = colors.green,
                                backgroundColor = colors.surface3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (hasTotal) {
                                    String.format(
                                        Locale.US,
                                        "%.1f / %.1f %s",
                                        dlMb,
                                        totMb,
                                        stringResource(R.string.update_dialog_unit_mb),
                                    )
                                } else {
                                    stringResource(R.string.update_dialog_preparing)
                                },
                                color = colors.text2,
                                fontFamily = WatermelonMono,
                                fontSize = 11.5.sp,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (speedMb > 0.05) {
                                    Text(
                                        text = stringResource(R.string.update_dialog_speed_fmt, speedMb),
                                        color = colors.text2,
                                        fontFamily = WatermelonMono,
                                        fontSize = 11.5.sp,
                                    )
                                }
                                if (hasTotal) {
                                    Text(
                                        text = "${(progress * 100f).toInt()}%",
                                        color = colors.green,
                                        fontFamily = WatermelonMono,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SecondaryActionButton(
                                text = stringResource(R.string.update_move_to_background),
                                colors = colors,
                                modifier = Modifier.weight(1.3f),
                                onClick = onMoveToBackground,
                            )
                            SecondaryActionButton(
                                text = stringResource(R.string.cancel),
                                colors = colors,
                                modifier = Modifier.weight(0.7f),
                                onClick = onCancelDownload,
                            )
                        }
                    }

                    is UpdateDownloadState.Ready -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(colors.green)
                                .clickable { onInstallApk(downloadState.apkFile) }
                                .padding(vertical = 13.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.update_install),
                                color = Color(0xFF07131A),
                                fontFamily = SpaceGrotesk,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    is UpdateDownloadState.Error -> {
                        Text(
                            text = stringResource(R.string.update_error_fmt, downloadState.message),
                            color = colors.red,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                        )
                        SecondaryActionButton(
                            text = stringResource(R.string.ok),
                            colors = colors,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onCancelDownload,
                        )
                    }

                    UpdateDownloadState.Idle -> {}
                }
            }
        }
}


@Composable
internal fun StormUpdateDialogCardShell(
    onDismiss: () -> Unit,
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    iconTint: Color,
    maxWidth: Dp,
    colors: WatermelonColors,
    showHeaderClose: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = maxWidth)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .border(1.2.dp, colors.line, RoundedCornerShape(20.dp)),
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconTint.copy(alpha = 0.14f))
                        .border(1.dp, iconTint.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = colors.text2,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                        )
                    }
                }
                if (showHeaderClose) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(9.dp))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = colors.text2,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            content()
            }
        }
    }
}

@Composable
internal fun VersionBadgeColumn(
    label: String,
    version: String,
    accent: Boolean,
    colors: WatermelonColors,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (accent) colors.green.copy(alpha = 0.14f) else colors.bg)
            .border(
                1.dp,
                if (accent) colors.green.copy(alpha = 0.48f) else colors.line,
                RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = colors.text2,
            fontFamily = SpaceGrotesk,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = version,
            color = if (accent) colors.green else colors.text,
            fontFamily = WatermelonMono,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun MetadataChip(
    icon: ImageVector,
    label: String,
    colors: WatermelonColors,
    highlighted: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (highlighted) colors.green.copy(alpha = 0.12f) else colors.surface2)
            .border(
                1.dp,
                if (highlighted) colors.green.copy(alpha = 0.40f) else colors.line,
                RoundedCornerShape(9.dp),
            )
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) colors.green else colors.text2,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            color = if (highlighted) colors.text else colors.text2,
            fontFamily = WatermelonMono,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
internal fun UpdateSourcePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    colors: WatermelonColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    !enabled -> colors.surface2.copy(alpha = 0.45f)
                    selected -> colors.green.copy(alpha = 0.16f)
                    else -> colors.surface2
                }
            )
            .border(
                1.dp,
                when {
                    !enabled -> colors.line.copy(alpha = 0.45f)
                    selected -> colors.green
                    else -> colors.line
                },
                RoundedCornerShape(11.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> colors.text3
                selected -> colors.green
                else -> colors.text
            },
            fontFamily = SpaceGrotesk,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun SecondaryActionButton(
    text: String,
    colors: WatermelonColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(colors.surface2)
            .border(1.dp, colors.line, RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = colors.text,
            fontFamily = SpaceGrotesk,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
