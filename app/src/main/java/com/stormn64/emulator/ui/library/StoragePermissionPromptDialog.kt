package com.stormn64.emulator.ui.library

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormn64.emulator.R
import com.stormn64.emulator.ui.common.StormModalDialog
import com.stormn64.emulator.ui.theme.watermelon

@Composable
fun StoragePermissionPromptDialog(
    onAllow: () -> Unit,
    onLater: () -> Unit,
) {
    val colors = watermelon
    StormModalDialog(onDismissRequest = onLater, maxWidth = 440.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .border(1.dp, colors.line, RoundedCornerShape(16.dp))
                .padding(20.dp),
        ) {
            Text(
                text = stringResource(R.string.storage_permission_dialog_title),
                color = colors.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.storage_permission_dialog_body),
                color = colors.text2,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surface2)
                        .border(1.dp, colors.line, RoundedCornerShape(10.dp))
                        .clickable(onClick = onLater)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.storage_permission_later),
                        color = colors.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.green)
                        .clickable(onClick = onAllow)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.storage_permission_allow),
                        color = colors.bg,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

internal const val REQUEST_CODE_LEGACY_STORAGE = 4201
private const val STORAGE_PREFS_NAME = "storm_storage_prefs"
private const val KEY_STORAGE_PROMPTED = "storage_all_files_prompted"

internal fun requestStoragePromptIfNeeded(
    activity: androidx.activity.ComponentActivity,
    showDialogState: androidx.compose.runtime.MutableState<Boolean>,
) {
    if (com.stormn64.emulator.data.StormUserStorage.hasStoragePermission(activity)) return
    val prefs = activity.getSharedPreferences(STORAGE_PREFS_NAME, android.content.Context.MODE_PRIVATE)
    if (!prefs.getBoolean(KEY_STORAGE_PROMPTED, false)) {
        activity.window?.decorView?.post {
            if (!activity.isFinishing && !activity.isDestroyed && !com.stormn64.emulator.data.StormUserStorage.hasStoragePermission(activity)) {
                showDialogState.value = true
            }
        }
    }
}

internal fun syncStorageOnResume(
    activity: androidx.activity.ComponentActivity,
    hadPermissionBefore: Boolean,
    onNewlyGranted: () -> Unit,
): Boolean {
    val hasPerm = com.stormn64.emulator.data.StormUserStorage.hasStoragePermission(activity)
    com.stormn64.emulator.data.StormUserStorage.ensureAndMigrateAsync(activity, force = true)
    if (hasPerm && !hadPermissionBefore) onNewlyGranted()
    return hasPerm
}

internal fun handleLegacyStoragePermissionResult(
    activity: androidx.activity.ComponentActivity,
    requestCode: Int,
    onGranted: () -> Unit,
): Boolean {
    if (requestCode == REQUEST_CODE_LEGACY_STORAGE && com.stormn64.emulator.data.StormUserStorage.hasStoragePermission(activity)) {
        com.stormn64.emulator.data.StormUserStorage.ensureAndMigrateAsync(activity, force = true)
        onGranted()
        return true
    }
    return false
}

internal fun launchStoragePermissionRequest(activity: androidx.activity.ComponentActivity) {
    activity.getSharedPreferences(STORAGE_PREFS_NAME, android.content.Context.MODE_PRIVATE)
        .edit().putBoolean(KEY_STORAGE_PROMPTED, true).commit()
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
        val intent = android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = android.net.Uri.parse("package:${activity.packageName}")
            addFlags(android.content.Intent.FLAG_ACTIVITY_NO_HISTORY)
        }
        try {
            activity.startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            runCatching {
                activity.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NO_HISTORY)
                    },
                )
            }
        } catch (_: Exception) {
            runCatching {
                activity.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NO_HISTORY)
                    },
                )
            }
        }
    } else if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
        androidx.core.app.ActivityCompat.requestPermissions(
            activity,
            arrayOf(
                android.Manifest.permission.READ_EXTERNAL_STORAGE,
                android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ),
            REQUEST_CODE_LEGACY_STORAGE,
        )
    }
}

@androidx.compose.runtime.Composable
internal fun StoragePermissionPromptHost(
    activity: androidx.activity.ComponentActivity,
    showDialogState: androidx.compose.runtime.MutableState<Boolean>,
) {
    if (showDialogState.value) {
        StoragePermissionPromptDialog(
            onAllow = {
                showDialogState.value = false
                launchStoragePermissionRequest(activity)
            },
            onLater = {
                activity.getSharedPreferences(STORAGE_PREFS_NAME, android.content.Context.MODE_PRIVATE)
                    .edit().putBoolean(KEY_STORAGE_PROMPTED, true).commit()
                showDialogState.value = false
            },
        )
    }
}
