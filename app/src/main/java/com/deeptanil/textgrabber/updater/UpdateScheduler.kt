package com.deeptanil.textgrabber.updater

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.deeptanil.textgrabber.data.UserPreferencesRepository
import java.util.concurrent.TimeUnit

object UpdateScheduler {

    private const val PERIODIC_WORK_NAME = "textgrabber_daily_update_check"
    private const val ONE_TIME_WORK_NAME = "textgrabber_on_demand_update_check"
    private const val MIN_CHECK_INTERVAL_MS = 15L * 60L * 1000L // 15 minutes

    private val networkConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun scheduleDailyCheck(context: Context) {
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
            .setConstraints(networkConstraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    suspend fun triggerIfDue(context: Context) {
        val prefs = UserPreferencesRepository(context)
        val settings = prefs.getSettings()
        val now = System.currentTimeMillis()
        if (now - settings.lastUpdateCheckMs >= MIN_CHECK_INTERVAL_MS) {
            triggerNow(context)
        }
    }

    fun triggerNow(context: Context) {
        val request = OneTimeWorkRequestBuilder<UpdateCheckWorker>()
            .setConstraints(networkConstraints)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun enqueueDownload(context: Context, version: String, downloadUrl: String) {
        val request = OneTimeWorkRequestBuilder<ApkDownloadWorker>()
            .setConstraints(networkConstraints)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .setInputData(
                workDataOf(
                    ApkDownloadWorker.KEY_VERSION to version,
                    ApkDownloadWorker.KEY_URL to downloadUrl
                )
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "textlens_apk_download_$version",
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
