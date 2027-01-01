package com.deeptanil.textgrabber.updater

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.deeptanil.textgrabber.data.UserPreferencesRepository
import java.util.concurrent.TimeUnit

object UpdateScheduler {

    private const val PERIODIC_WORK_NAME = "textgrabber_daily_update_check"
    private const val ONE_TIME_WORK_NAME = "textgrabber_on_demand_update_check"
    private const val MIN_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L // 6 hours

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
}
