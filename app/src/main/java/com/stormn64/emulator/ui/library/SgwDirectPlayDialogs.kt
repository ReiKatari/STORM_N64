package com.stormn64.emulator.ui.library

import android.content.Context
import android.view.Gravity
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.data.RomDeleteResult
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.sgw.SgwDirectPlayManager
import com.stormn64.emulator.sgw.SgwStreamProgress
import com.stormn64.emulator.ui.common.StormDsCompactConfirmDialog
import com.stormn64.emulator.ui.theme.Manrope
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

internal fun showTopCenterToast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).apply {
        setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL, 0, 96)
        show()
    }
}

internal fun showDeleteRomResultToast(context: Context, rom: RomEntry, res: RomDeleteResult) {
    val title = rom.formattedTitle(N64Prefs.coreConfigState.value.romDisplayNameMode == 1)
    val msg = when (res) {
        RomDeleteResult.Success -> context.getString(R.string.delete_game_success, title)
        RomDeleteResult.WritePermissionMissing -> context.getString(R.string.delete_game_no_write_perm)
        is RomDeleteResult.Failed -> context.getString(R.string.delete_game_failed)
    }
    showTopCenterToast(context, msg)
}

internal fun launchOrStreamRom(
    context: Context,
    scope: CoroutineScope,
    rom: RomEntry,
    streamProgressState: MutableState<SgwStreamProgress?>,
    streamJobRef: MutableState<Job?>,
    onBootReady: (RomEntry) -> Unit,
) {
    if (!rom.isCloudSgw) {
        onBootReady(rom)
        return
    }
    val cached = SgwDirectPlayManager.getCachedPlayableFile(context, rom)
    if (cached != null) {
        onBootReady(rom)
        return
    }
    streamJobRef.value?.cancel()
    val title = rom.formattedTitle(N64Prefs.coreConfigState.value.romDisplayNameMode == 1)
    streamProgressState.value = SgwStreamProgress(title = title, downloadedBytes = 0L, totalBytes = rom.romSize)
    var cancelled = false
    val job = scope.launch {
        try {
            val file = SgwDirectPlayManager.streamToLruCache(
                context = context,
                rom = rom,
                onProgress = { dl, total ->
                    streamProgressState.value = SgwStreamProgress(
                        title = title,
                        downloadedBytes = dl,
                        totalBytes = if (total > 0L) total else rom.romSize,
                    )
                },
                isCancelled = { cancelled },
            )
            streamProgressState.value = null
            streamJobRef.value = null
            if (file != null && !cancelled) {
                onBootReady(rom)
            } else if (!cancelled) {
                showTopCenterToast(context, context.getString(R.string.sgw_stream_failed))
            }
        } catch (t: Throwable) {
            streamProgressState.value = null
            streamJobRef.value = null
            if (t !is CancellationException && !cancelled) {
                showTopCenterToast(context, context.getString(R.string.sgw_stream_failed))
            }
        }
    }
    job.invokeOnCompletion { err ->
        if (err is CancellationException) {
            cancelled = true
            streamProgressState.value = null
        }
    }
    streamJobRef.value = job
}

@Composable
internal fun RomDeleteConfirmDialog(
    rom: RomEntry,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val cfg = N64Prefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)
    StormDsCompactConfirmDialog(
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        title = stringResource(R.string.delete_game_confirm_title),
        subtitle = rom.fileName,
        message = stringResource(R.string.delete_game_confirm_msg, title, rom.fileName),
        icon = Icons.Filled.Delete,
        iconTint = colors.red,
        cancelLabel = stringResource(R.string.cancel),
        confirmLabel = stringResource(R.string.delete_game_action),
        confirmColor = colors.red,
    )
}

@Composable
internal fun SgwDirectPlayStreamOverlay(
    progress: SgwStreamProgress,
    onCancel: () -> Unit,
) {
    val colors = watermelon
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(enabled = true, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            elevation = 20.dp,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .border(1.dp, colors.line, RoundedCornerShape(16.dp)),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = null,
                        tint = colors.green,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.sgw_stream_loading_title),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = progress.title,
                    color = colors.text2,
                    fontFamily = Manrope,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (progress.totalBytes > 0L) {
                    val frac = (progress.downloadedBytes.toFloat() / progress.totalBytes.toFloat()).coerceIn(0f, 1f)
                    val pct = (frac * 100f).toInt()
                    LinearProgressIndicator(
                        progress = frac,
                        color = colors.green,
                        backgroundColor = colors.surface2,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    )
                    val dlMb = String.format(Locale.US, "%.2f", progress.downloadedBytes / (1024.0 * 1024.0))
                    val totMb = String.format(Locale.US, "%.2f", progress.totalBytes / (1024.0 * 1024.0))
                    Text(
                        text = "$pct% ($dlMb MB / $totMb MB)",
                        color = colors.green,
                        fontFamily = WatermelonMono,
                        fontSize = 11.sp,
                    )
                } else {
                    LinearProgressIndicator(
                        color = colors.green,
                        backgroundColor = colors.surface2,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancel)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = colors.text,
                        fontFamily = Manrope,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
