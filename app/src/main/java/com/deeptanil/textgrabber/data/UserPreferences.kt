package com.deeptanil.textgrabber.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.deeptanil.textgrabber.assistant.SelectionGranularity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "text_grabber_prefs")

enum class ExtractionMode(val label: String, val description: String) {
    MERGE("Merge Both", "Combines ML Kit OCR + native view text"),
    OCR_ONLY("Prefer OCR", "Uses offline ML Kit OCR (best for images/WebViews)"),
    ASSIST_ONLY("Prefer AssistStructure", "Uses native UI text nodes first (fastest)")
}

enum class TileCaptureMode {
    CAPTURE,
    SCREENSHOT
}

data class AppSettings(
    val autoStartSelectText: Boolean = true,
    val autoDismissAfterCopy: Boolean = true,
    val extractionMode: ExtractionMode = ExtractionMode.MERGE,
    val tileMode: TileCaptureMode = TileCaptureMode.CAPTURE,
    val deleteScreenshotAfterGrab: Boolean = true,
    val selectionGranularity: SelectionGranularity = SelectionGranularity.PARAGRAPH,
    val includePrereleases: Boolean = false,
    val updateNotificationsEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val availableUpdateVersion: String? = null,
    val availableUpdateUrl: String? = null,
    val cachedApkVersion: String? = null,
    val cachedApkFileName: String? = null,
    val lastUpdateCheckMs: Long = 0L,
    val lastNotifiedVersion: String? = null
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val AUTO_START_SELECT_TEXT = booleanPreferencesKey("auto_start_select_text")
        val AUTO_DISMISS_AFTER_COPY = booleanPreferencesKey("auto_dismiss_after_copy")
        val EXTRACTION_MODE = stringPreferencesKey("extraction_mode")
        val TILE_MODE = stringPreferencesKey("tile_mode")
        val DELETE_SCREENSHOT_AFTER_GRAB = booleanPreferencesKey("delete_screenshot_after_grab")
        val SELECTION_GRANULARITY = stringPreferencesKey("selection_granularity")
        val INCLUDE_PRERELEASES = booleanPreferencesKey("include_prereleases")
        val UPDATE_NOTIFICATIONS = booleanPreferencesKey("update_notifications_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val AVAILABLE_UPDATE_VERSION = stringPreferencesKey("available_update_version")
        val AVAILABLE_UPDATE_URL = stringPreferencesKey("available_update_url")
        val CACHED_APK_VERSION = stringPreferencesKey("cached_apk_version")
        val CACHED_APK_FILE_NAME = stringPreferencesKey("cached_apk_file_name")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val LAST_NOTIFIED_VERSION = stringPreferencesKey("last_notified_version")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val modeName = prefs[Keys.EXTRACTION_MODE]
        val mode = ExtractionMode.entries.firstOrNull { it.name == modeName } ?: ExtractionMode.MERGE
        val tileModeName = prefs[Keys.TILE_MODE]
        val tileMode = TileCaptureMode.entries.firstOrNull { it.name == tileModeName } ?: TileCaptureMode.CAPTURE
        val granularityName = prefs[Keys.SELECTION_GRANULARITY]
        val granularity = SelectionGranularity.entries.firstOrNull { it.name == granularityName }
            ?: SelectionGranularity.PARAGRAPH

        AppSettings(
            autoStartSelectText = prefs[Keys.AUTO_START_SELECT_TEXT] ?: true,
            autoDismissAfterCopy = prefs[Keys.AUTO_DISMISS_AFTER_COPY] ?: true,
            extractionMode = mode,
            tileMode = tileMode,
            deleteScreenshotAfterGrab = prefs[Keys.DELETE_SCREENSHOT_AFTER_GRAB] ?: true,
            selectionGranularity = granularity,
            includePrereleases = prefs[Keys.INCLUDE_PRERELEASES] ?: false,
            updateNotificationsEnabled = prefs[Keys.UPDATE_NOTIFICATIONS] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            availableUpdateVersion = prefs[Keys.AVAILABLE_UPDATE_VERSION],
            availableUpdateUrl = prefs[Keys.AVAILABLE_UPDATE_URL],
            cachedApkVersion = prefs[Keys.CACHED_APK_VERSION],
            cachedApkFileName = prefs[Keys.CACHED_APK_FILE_NAME],
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            lastNotifiedVersion = prefs[Keys.LAST_NOTIFIED_VERSION]
        )
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun setAutoStartSelectText(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_START_SELECT_TEXT] = enabled }
    }

    suspend fun setAutoDismissAfterCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DISMISS_AFTER_COPY] = enabled }
    }

    suspend fun setExtractionMode(mode: ExtractionMode) {
        context.dataStore.edit { it[Keys.EXTRACTION_MODE] = mode.name }
    }

    suspend fun setTileMode(mode: TileCaptureMode) {
        context.dataStore.edit { it[Keys.TILE_MODE] = mode.name }
    }

    suspend fun setDeleteScreenshotAfterGrab(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DELETE_SCREENSHOT_AFTER_GRAB] = enabled }
    }

    suspend fun setSelectionGranularity(granularity: SelectionGranularity) {
        context.dataStore.edit { it[Keys.SELECTION_GRANULARITY] = granularity.name }
    }

    suspend fun setIncludePrereleases(enabled: Boolean) {
        context.dataStore.edit { it[Keys.INCLUDE_PRERELEASES] = enabled }
    }

    suspend fun setUpdateNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.UPDATE_NOTIFICATIONS] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setAvailableUpdate(version: String?, url: String?) {
        context.dataStore.edit {
            if (version != null && url != null) {
                it[Keys.AVAILABLE_UPDATE_VERSION] = version
                it[Keys.AVAILABLE_UPDATE_URL] = url
            } else {
                it.remove(Keys.AVAILABLE_UPDATE_VERSION)
                it.remove(Keys.AVAILABLE_UPDATE_URL)
            }
        }
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK_MS] = timestampMs }
    }

    suspend fun setCachedApk(version: String?, fileName: String?) {
        context.dataStore.edit {
            if (version != null && fileName != null) {
                it[Keys.CACHED_APK_VERSION] = version
                it[Keys.CACHED_APK_FILE_NAME] = fileName
            } else {
                it.remove(Keys.CACHED_APK_VERSION)
                it.remove(Keys.CACHED_APK_FILE_NAME)
            }
        }
    }

    suspend fun setLastNotifiedVersion(version: String?) {
        context.dataStore.edit {
            if (version != null) {
                it[Keys.LAST_NOTIFIED_VERSION] = version
            } else {
                it.remove(Keys.LAST_NOTIFIED_VERSION)
            }
        }
    }
}
