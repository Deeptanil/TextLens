package com.deeptanil.textgrabber.updater

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.deeptanil.textgrabber.R
import com.deeptanil.textgrabber.data.UserPreferencesRepository

class ApkDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val version = inputData.getString(KEY_VERSION) ?: return Result.failure()
        val url = inputData.getString(KEY_URL) ?: return Result.failure()

        UpdateNotifier.ensureChannel(applicationContext)
        val notification = NotificationCompat.Builder(applicationContext, UpdateNotifier.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_textlens)
            .setContentTitle("Downloading TextLens v$version")
            .setContentText("Update will be cached and ready to install")
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        val foregroundInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                UpdateNotifier.DOWNLOADING_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(UpdateNotifier.DOWNLOADING_ID, notification)
        }
        runCatching { setForeground(foregroundInfo) }

        val prefs = UserPreferencesRepository(applicationContext)
        return when (AppUpdater.downloadUpdate(applicationContext, prefs, version, url, notify = true)) {
            is UpdateResult.ReadyToInstall -> Result.success()
            is UpdateResult.Cancelled -> Result.success()
            is UpdateResult.UpToDate -> Result.success()
            is UpdateResult.Error -> Result.retry()
        }
    }

    companion object {
        const val KEY_VERSION = "key_version"
        const val KEY_URL = "key_url"
    }
}
