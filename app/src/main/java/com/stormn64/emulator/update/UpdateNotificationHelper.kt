package com.stormn64.emulator.update

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.text.format.Formatter
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.stormn64.emulator.R
import com.stormn64.emulator.StormN64Application

/**
 * Android OS notification helper for STORM NES application updates.
 * Matches STORM DS / STORM 3DS UpdateNotificationHelper behavior.
 */
class UpdateNotificationHelper(private val context: Context) {
    companion object {
        private const val NOTIFICATION_ID_UPDATE = 2003
        private const val PROGRESS_THROTTLE_MS = 400L
    }

    private var lastProgressNotifyMs = 0L

    private fun canPostNotifications(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun postNotificationSafe(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_UPDATE, notification)
        } catch (_: SecurityException) {
        }
    }

    fun showDownloading(version: String, bytesRead: Long, totalBytes: Long) {
        if (!canPostNotifications()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastProgressNotifyMs < PROGRESS_THROTTLE_MS && bytesRead < totalBytes) return
        lastProgressNotifyMs = now

        val cleanVer = version.trim().removePrefix("v").removePrefix("V")
        val indeterminate = totalBytes <= 0L
        val pct = if (totalBytes > 0L) ((bytesRead * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
        val progressText = if (totalBytes > 0L) {
            "${Formatter.formatShortFileSize(context, bytesRead)} / ${Formatter.formatShortFileSize(context, totalBytes)} ($pct%)"
        } else {
            Formatter.formatShortFileSize(context, bytesRead)
        }

        val notification = NotificationCompat.Builder(
            context,
            StormN64Application.NOTIFICATION_CHANNEL_ID_APP_UPDATES,
        )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.update_notif_downloading, cleanVer))
            .setContentText(progressText)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, pct, indeterminate)
            .build()

        postNotificationSafe(notification)
    }

    fun showReadyToInstall(version: String, installIntent: Intent) {
        if (!canPostNotifications()) return
        val cleanVer = version.trim().removePrefix("v").removePrefix("V")
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val pendingIntent = PendingIntent.getActivity(context, NOTIFICATION_ID_UPDATE, installIntent, flags)

        val notification = NotificationCompat.Builder(
            context,
            StormN64Application.NOTIFICATION_CHANNEL_ID_APP_UPDATES,
        )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.update_notif_ready_title, cleanVer))
            .setContentText(context.getString(R.string.update_notif_ready_text))
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()

        postNotificationSafe(notification)
    }

    fun showFailed(errorMessage: String?) {
        if (!canPostNotifications()) return
        val detail = errorMessage?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.update_notif_failed_text)
        val notification = NotificationCompat.Builder(
            context,
            StormN64Application.NOTIFICATION_CHANNEL_ID_APP_UPDATES,
        )
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.update_notif_failed_title))
            .setContentText(detail)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        postNotificationSafe(notification)
    }

    fun cancel() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_UPDATE)
        }
    }
}
