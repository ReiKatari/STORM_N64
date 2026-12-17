package com.stormn64.emulator.ui.romdetails

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.stormn64.emulator.R
import com.stormn64.emulator.data.BoxArtRepository
import com.stormn64.emulator.data.N64Prefs
import com.stormn64.emulator.model.RomEntry
import com.stormn64.emulator.ui.common.StormDialogImmersiveEffect
import com.stormn64.emulator.ui.common.stormBottomSystemBarPadding
import com.stormn64.emulator.ui.common.stormHorizontalSafePadding
import com.stormn64.emulator.ui.common.stormTopSystemBarPadding
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

@Composable
fun FullScreenCoverDialog(
    rom: RomEntry,
    boxArtPath: String?,
    hasCustomCover: Boolean,
    onPickCustomCover: () -> Unit,
    onResetCustomCover: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val colors = watermelon
    val cfg = N64Prefs.coreConfigState.value
    val title = rom.formattedTitle(cfg.romDisplayNameMode == 1)

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(0.8f, 5f)
        scale = nextScale
        offset = if (nextScale <= 1.02f) Offset.Zero else offset + offsetChange
    }

    var showFormatSelector by remember { mutableStateOf(false) }

    fun saveImage(format: Bitmap.CompressFormat, extension: String, mimeType: String) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val activePath = BoxArtRepository.getCustomCoverPath(context, rom) ?: boxArtPath
                if (activePath.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, resources.getString(R.string.v870_cover_load_failed), Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }
                val request = ImageRequest.Builder(context)
                    .data(File(activePath))
                    .allowHardware(false)
                    .build()
                val result = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
                val bitmap = (result as? BitmapDrawable)?.bitmap
                if (bitmap == null) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, resources.getString(R.string.v870_cover_load_failed), Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                val safeTitle = title.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "game" }
                val filename = "STORM_N64_${safeTitle}_cover.$extension"

                var outputStream: OutputStream? = null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val contentValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/STORM_N64")
                    }
                    val uri: Uri? = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                    if (uri != null) {
                        outputStream = context.contentResolver.openOutputStream(uri)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val imagesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES).toString() + "/STORM_N64"
                    val fileDir = File(imagesDir).apply { if (!exists()) mkdirs() }
                    outputStream = FileOutputStream(File(fileDir, filename))
                }

                if (outputStream == null) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, resources.getString(R.string.v870_cover_open_file_failed), Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                val compressed = outputStream.use { out ->
                    bitmap.compress(format, 100, out)
                }
                if (!compressed) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, resources.getString(R.string.v870_cover_save_failed), Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                withContext(Dispatchers.Main) {
                    Toast.makeText(context, resources.getString(R.string.v870_cover_saved_toast, filename), Toast.LENGTH_SHORT).show()
                    showFormatSelector = false
                }
            } catch (e: Throwable) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, resources.getString(R.string.v870_cover_save_error_detail, e.message ?: ""), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        StormDialogImmersiveEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.4f
                            }
                        },
                        onTap = {
                            if (showFormatSelector) showFormatSelector = false
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    )
                    .transformable(state = transformState),
                contentAlignment = Alignment.Center,
            ) {
                if (!boxArtPath.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(boxArtPath))
                            .crossfade(false)
                            .build(),
                        contentDescription = title,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                } else {
                    Text(
                        text = title,
                        color = Color.White.copy(alpha = 0.7f),
                        fontFamily = SpaceGrotesk,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Top Floating Title Bar (with top system bar & cutout insets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .stormTopSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontFamily = SpaceGrotesk,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.15f)),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = Color.White,
                    )
                }
            }

            // Bottom Actions Bar (1:1 STORM DS FullScreenCoverDialog)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .stormBottomSystemBarPadding()
                    .stormHorizontalSafePadding()
                    .padding(bottom = 36.dp, start = 16.dp, end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (showFormatSelector) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 12.dp),
                    ) {
                        FormatChip("PNG") { saveImage(Bitmap.CompressFormat.PNG, "png", "image/png") }
                        FormatChip("JPG") { saveImage(Bitmap.CompressFormat.JPEG, "jpg", "image/jpeg") }
                        FormatChip("WEBP") {
                            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                Bitmap.CompressFormat.WEBP_LOSSLESS
                            } else {
                                @Suppress("DEPRECATION")
                                Bitmap.CompressFormat.WEBP
                            }
                            saveImage(format, "webp", "image/webp")
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!boxArtPath.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .background(colors.red)
                                .clickable { showFormatSelector = !showFormatSelector }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.save).uppercase(),
                                color = Color.White,
                                fontFamily = WatermelonMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White.copy(alpha = 0.2f))
                            .clickable(onClick = onPickCustomCover)
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        Text(
                            text = stringResource(R.string.custom_cover_pick).uppercase(),
                            color = Color.White,
                            fontFamily = WatermelonMono,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                        )
                    }

                    if (hasCustomCover) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.Red.copy(alpha = 0.45f))
                                .clickable(onClick = onResetCustomCover)
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.custom_cover_reset).uppercase(),
                                color = Color.White,
                                fontFamily = WatermelonMono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.22f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = Color.White,
            fontFamily = WatermelonMono,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
