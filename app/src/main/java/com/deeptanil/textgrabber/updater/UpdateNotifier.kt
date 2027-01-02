package com.deeptanil.textgrabber.updater

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.deeptanil.textgrabber.MainActivity
import com.deeptanil.textgrabber.R

object UpdateNotifier {

    const val CHANNEL_ID = "app_updates"
    const val DOWNLOADING_ID = 1001
    const val READY_ID = 1002
    const val EXTRA_INSTALL_APK = "extra_install_apk"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "App Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications for TextLens updates and ready-to-install APKs"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showDownloading(context: Context, version: String) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_textlens)
            .setContentTitle("Downloading TextLens v$version")
            .setContentText("Update will be cached and ready to install")
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        NotificationManagerCompat.from(context).notify(DOWNLOADING_ID, notification)
    }

    fun cancelDownloading(context: Context) {
        NotificationManagerCompat.from(context).cancel(DOWNLOADING_ID)
    }

    fun showReadyToInstall(context: Context, version: String, apkFile: java.io.File? = null) {
        // Dismiss the downloading notification before posting the ready notification
        cancelDownloading(context)
        if (!canPostNotifications(context)) return
        ensureChannel(context)

        val resolvedApk = apkFile?.takeIf { it.exists() }
            ?: AppUpdater.getCachedApkFile(context, "TextLens-v$version.apk")

        val intent = if (resolvedApk != null) {
            AppUpdater.buildInstallIntent(context, resolvedApk)
        } else {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_INSTALL_APK, true)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            READY_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_textlens)
            .setContentTitle("TextLens v$version ready to install")
            .setContentText("Tap to install the cached update")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        NotificationManagerCompat.from(context).notify(READY_ID, notification)
    }

    fun cancelAll(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(DOWNLOADING_ID)
        manager.cancel(READY_ID)
    }
}
