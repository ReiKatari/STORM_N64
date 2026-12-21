@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.stormn64.emulator.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Usb
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.theme.SpaceGrotesk
import com.stormn64.emulator.ui.theme.WatermelonMono
import com.stormn64.emulator.ui.theme.watermelon
import com.stormn64.emulator.utils.RemovableStorageHelper
import com.stormn64.emulator.utils.StorageVolumeKind
import java.io.File
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

enum class StormPickerMode {
    FOLDER,
    FILE,
}

data class StormStorageRoot(
    val label: String,
    val dir: File,
    val kind: StorageVolumeKind,
)

object StormFolderPickerLogic {
    fun listStorageRoots(context: Context): List<StormStorageRoot> {
        val seen = HashSet<String>()
        val roots = ArrayList<StormStorageRoot>()

        fun addRoot(label: String, file: File?, kind: StorageVolumeKind) {
            if (file == null || !file.isDirectory) return
            val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
            if (seen.add(canonical)) {
                roots += StormStorageRoot(label = label, dir = file, kind = kind)
            }
        }

        val vols = runCatching { RemovableStorageHelper.listStorageVolumes(context) }.getOrDefault(emptyList())
        for (v in vols) {
            val f = v.path?.let { File(it) }
            addRoot(v.label, f, v.kind)
        }

        addRoot("Internal Storage", runCatching { Environment.getExternalStorageDirectory() }.getOrNull(), StorageVolumeKind.INTERNAL)
        addRoot("SD Card", File("/sdcard"), StorageVolumeKind.INTERNAL)
        addRoot("App ROMs", context.getExternalFilesDir(null)?.let { File(it, "roms").apply { mkdirs() } }, StorageVolumeKind.INTERNAL)

        val storageDir = File("/storage")
        storageDir.listFiles()?.forEach { entry ->
            if (entry.isDirectory && entry.name != "emulated" && entry.name != "self") {
                val lower = entry.name.lowercase()
                val kind = if (lower.contains("usb") || lower.contains("otg")) {
                    StorageVolumeKind.USB_OTG
                } else {
                    StorageVolumeKind.MICRO_SD
                }
                addRoot(entry.name, entry, kind)
            }
        }
        return roots
    }

    fun listDirectoryChildren(
        dir: File,
        mode: StormPickerMode,
        allowedExtensions: Set<String> = emptySet(),
    ): List<File> {
        val raw = runCatching { dir.listFiles() }.getOrNull() ?: return emptyList()
        val lowerExts = allowedExtensions.map { it.trimStart('.').lowercase() }.toSet()
        return raw.filter { f ->
            if (f.name.startsWith(".")) return@filter false
            if (f.isDirectory) return@filter true
            if (mode == StormPickerMode.FOLDER) return@filter false
            if (lowerExts.isEmpty()) return@filter true
            f.extension.lowercase() in lowerExts
        }.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
    }

    fun resolveParentDir(currentDir: File): File? {
        val parent = currentDir.parentFile ?: return null
        if (parent.parentFile == null || parent.absolutePath == "/") return null
        return parent
    }

    fun isSafActionAvailable(context: Context, action: String): Boolean {
        val intent = Intent(action)
        return runCatching { intent.resolveActivity(context.packageManager) != null }.getOrDefault(false)
    }

    fun <I> safeLaunchSaf(
        launcher: ActivityResultLauncher<I>,
        input: I,
        onUnavailable: () -> Unit,
    ) {
        try {
            launcher.launch(input)
        } catch (_: ActivityNotFoundException) {
            onUnavailable()
        } catch (_: Throwable) {
            onUnavailable()
        }
    }
}

@Composable
fun StormFolderPickerDialog(
    mode: StormPickerMode = StormPickerMode.FOLDER,
    title: String = stringResource(
        if (mode == StormPickerMode.FOLDER) R.string.tv_picker_title_folder else R.string.tv_picker_title_file,
    ),
    allowedExtensions: Set<String> = emptySet(),
    initialPath: String? = null,
    onSelectUri: (Uri) -> Unit,
    onOpenSystemPicker: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    val isTv = LocalIsTvMode.current
    val roots = remember(context) { StormFolderPickerLogic.listStorageRoots(context) }
    val startDir = remember(initialPath, roots) {
        initialPath?.let { File(it) }?.takeIf { it.isDirectory && it.canRead() }
            ?: roots.firstOrNull { it.dir.isDirectory && it.dir.canRead() }?.dir
            ?: File("/sdcard")
    }
    var currentDir by remember { mutableStateOf(startDir) }
    val children = remember(currentDir, mode, allowedExtensions) {
        StormFolderPickerLogic.listDirectoryChildren(currentDir, mode, allowedExtensions)
    }
    val parentDir = remember(currentDir) { StormFolderPickerLogic.resolveParentDir(currentDir) }
    val canRead = remember(currentDir) { currentDir.isDirectory && currentDir.canRead() }
    val safAvailable = remember(context, mode) {
        val action = if (mode == StormPickerMode.FOLDER) Intent.ACTION_OPEN_DOCUMENT_TREE else Intent.ACTION_OPEN_DOCUMENT
        StormFolderPickerLogic.isSafActionAvailable(context, action)
    }
    val firstFocusRequester = remember { FocusRequester() }
    StormRequestInitialFocus(firstFocusRequester, currentDir.absolutePath)

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = title,
        subtitle = currentDir.absolutePath,
        icon = Icons.Filled.FolderOpen,
        maxWidth = 760.dp,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (roots.isNotEmpty()) {
                FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        roots.forEach { root ->
                        val active = currentDir.absolutePath.startsWith(root.dir.absolutePath)
                        val icon = when (root.kind) {
                            StorageVolumeKind.USB_OTG -> Icons.Filled.Usb
                            StorageVolumeKind.MICRO_SD -> Icons.Filled.SdStorage
                            StorageVolumeKind.INTERNAL -> Icons.Filled.Storage
                        }
                        val src = remember { MutableInteractionSource() }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) colors.greenDim else colors.surface2)
                                .border(1.dp, if (active) colors.green else colors.line, RoundedCornerShape(10.dp))
                                .stormTvFocusRing(src, RoundedCornerShape(10.dp))
                                .clickable(interactionSource = src, indication = null) { currentDir = root.dir }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(icon, contentDescription = null, tint = if (active) colors.green else colors.text2, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = root.label,
                                color = if (active) colors.green else colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val upSrc = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                        .stormTvFocusRing(upSrc, RoundedCornerShape(10.dp))
                        .clickable(enabled = parentDir != null, interactionSource = upSrc, indication = null) {
                            parentDir?.let { currentDir = it }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        Icons.Filled.ArrowUpward,
                        contentDescription = null,
                        tint = if (parentDir != null) colors.text else colors.text3,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.tv_picker_up),
                        color = if (parentDir != null) colors.text else colors.text3,
                        fontFamily = SpaceGrotesk,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                if (mode == StormPickerMode.FOLDER) {
                    val selectSrc = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.green)
                            .focusRequester(firstFocusRequester)
                            .stormTvFocusRing(selectSrc, RoundedCornerShape(10.dp))
                            .clickable(interactionSource = selectSrc, indication = null) {
                                onSelectUri(Uri.fromFile(currentDir))
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF05060A), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.tv_picker_select_folder),
                            color = Color(0xFF05060A),
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }

                if (!isTv && onOpenSystemPicker != null && safAvailable) {
                    val sysSrc = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface2)
                            .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                            .stormTvFocusRing(sysSrc, RoundedCornerShape(10.dp))
                            .clickable(interactionSource = sysSrc, indication = null) {
                                onDismiss()
                                onOpenSystemPicker()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.tv_picker_system),
                            color = colors.text2,
                            fontFamily = SpaceGrotesk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (!canRead || children.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(
                            if (!canRead) R.string.tv_picker_permission_hint else R.string.tv_picker_empty_hint,
                        ),
                        color = colors.text2,
                        fontSize = 12.5.sp,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    items(children, key = { it.absolutePath }) { entry ->
                        val itemSrc = remember { MutableInteractionSource() }
                        val itemMod = if (mode == StormPickerMode.FILE && entry == children.first()) {
                            Modifier.focusRequester(firstFocusRequester)
                        } else {
                            Modifier
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = itemMod
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface2)
                                .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                                .stormTvFocusRing(itemSrc, RoundedCornerShape(10.dp))
                                .clickable(interactionSource = itemSrc, indication = null) {
                                    if (entry.isDirectory) {
                                        currentDir = entry
                                    } else {
                                        onSelectUri(Uri.fromFile(entry))
                                        onDismiss()
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Icon(
                                imageVector = if (entry.isDirectory) Icons.Filled.Folder else Icons.Filled.InsertDriveFile,
                                contentDescription = null,
                                tint = if (entry.isDirectory) colors.green else colors.text2,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = entry.name,
                                color = colors.text,
                                fontFamily = SpaceGrotesk,
                                fontSize = 13.sp,
                                fontWeight = if (entry.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (!entry.isDirectory) {
                                Text(
                                    text = "${(entry.length() / 1024L).coerceAtLeast(1L)} KB",
                                    color = colors.text3,
                                    fontFamily = WatermelonMono,
                                    fontSize = 10.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
