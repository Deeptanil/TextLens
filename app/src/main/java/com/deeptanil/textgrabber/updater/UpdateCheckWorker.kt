package com.deeptanil.textgrabber.updater

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.deeptanil.textgrabber.data.UserPreferencesRepository

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferencesRepository(applicationContext)
        return when (AppUpdater.checkAndDownloadUpdate(applicationContext, prefs)) {
            is UpdateResult.UpToDate,
            is UpdateResult.ReadyToInstall -> Result.success()
            is UpdateResult.Cancelled -> Result.success()
            is UpdateResult.Error -> Result.retry()
        }
    }
}
