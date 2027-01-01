package com.deeptanil.textgrabber

import android.app.Application
import com.deeptanil.textgrabber.data.UserPreferencesRepository
import com.deeptanil.textgrabber.updater.AppUpdater
import com.deeptanil.textgrabber.updater.UpdateNotifier
import com.deeptanil.textgrabber.updater.UpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TextGrabberApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        UpdateNotifier.ensureChannel(this)
        UpdateScheduler.scheduleDailyCheck(this)

        appScope.launch {
            val prefs = UserPreferencesRepository(applicationContext)
            AppUpdater.cleanupObsoleteCache(applicationContext, prefs)
        }
    }
}
