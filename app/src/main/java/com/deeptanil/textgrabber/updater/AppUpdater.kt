package com.deeptanil.textgrabber.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.deeptanil.textgrabber.BuildConfig
import com.deeptanil.textgrabber.data.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateResult {
    data object UpToDate : UpdateResult()
    data class ReadyToInstall(val version: String, val apkFile: File) : UpdateResult()
    data class Error(val message: String) : UpdateResult()
}

sealed class UpdateCheckOutcome {
    data object UpToDate : UpdateCheckOutcome()
    data class Available(val version: String, val downloadUrl: String) : UpdateCheckOutcome()
    data class ReadyToInstall(val version: String, val apkFile: File) : UpdateCheckOutcome()
    data class Error(val message: String) : UpdateCheckOutcome()
}

private data class ReleaseAsset(
    val version: SemVer,
    val tagName: String,
    val downloadUrl: String
)

object AppUpdater {

    private const val UPDATES_DIR = "apk_updates"
    private const val TIMEOUT_MS = 15_000

    fun getUpdatesDir(context: Context): File =
        File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }

    fun getCachedApkFile(context: Context, fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val file = File(getUpdatesDir(context), fileName)
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    suspend fun cleanupObsoleteCache(
        context: Context,
        prefs: UserPreferencesRepository
    ) = withContext(Dispatchers.IO) {
        val settings = prefs.getSettings()
        val currentVer = SemVer.parseOrNull(BuildConfig.VERSION_NAME) ?: return@withContext

        val availVer = settings.availableUpdateVersion?.let { SemVer.parseOrNull(it) }
        if (settings.availableUpdateVersion != null && (availVer == null || availVer <= currentVer)) {
            prefs.setAvailableUpdate(null, null)
        }

        val cachedVerStr = settings.cachedApkVersion ?: return@withContext
        val cachedVer = SemVer.parseOrNull(cachedVerStr)
        if (cachedVer == null || cachedVer <= currentVer) {
            clearCachedApks(context)
            prefs.setCachedApk(null, null)
            UpdateNotifier.cancelAll(context)
        }
    }

    private fun clearCachedApks(context: Context) {
        getUpdatesDir(context).listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    suspend fun checkForUpdateOnly(
        context: Context,
        prefs: UserPreferencesRepository
    ): UpdateCheckOutcome = withContext(Dispatchers.IO) {
        cleanupObsoleteCache(context, prefs)

        val settings = prefs.getSettings()
        val currentVersion = SemVer.parseOrNull(BuildConfig.VERSION_NAME)
            ?: return@withContext UpdateCheckOutcome.Error("Invalid local version")

        val latest = runCatching {
            fetchLatestRelease(settings.includePrereleases)
        }.getOrElse { err ->
            return@withContext UpdateCheckOutcome.Error(err.message ?: "Failed to check GitHub releases")
        }

        prefs.setLastUpdateCheckMs(System.currentTimeMillis())

        if (latest == null || latest.version <= currentVersion) {
            prefs.setAvailableUpdate(null, null)
            return@withContext UpdateCheckOutcome.UpToDate
        }

        val remoteVerStr = latest.version.toString()
        val existingCached = getCachedApkFile(context, settings.cachedApkFileName)
        if (settings.cachedApkVersion == remoteVerStr && existingCached != null) {
            prefs.setAvailableUpdate(null, null)
            return@withContext UpdateCheckOutcome.ReadyToInstall(remoteVerStr, existingCached)
        }

        prefs.setAvailableUpdate(remoteVerStr, latest.downloadUrl)
        UpdateCheckOutcome.Available(remoteVerStr, latest.downloadUrl)
    }

    suspend fun downloadUpdate(
        context: Context,
        prefs: UserPreferencesRepository,
        version: String,
        downloadUrl: String
    ): UpdateResult = withContext(Dispatchers.IO) {
        val settings = prefs.getSettings()
        if (settings.updateNotificationsEnabled) {
            UpdateNotifier.showDownloading(context, version)
        }

        val dir = getUpdatesDir(context)
        clearCachedApks(context)

        val finalName = "TextLens-v$version.apk"
        val tempFile = File(dir, "$finalName.tmp")
        val finalFile = File(dir, finalName)

        return@withContext try {
            downloadFile(downloadUrl, tempFile)
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            prefs.setCachedApk(version, finalName)
            prefs.setAvailableUpdate(null, null)
            if (settings.updateNotificationsEnabled) {
                UpdateNotifier.showReadyToInstall(context, version)
                prefs.setLastNotifiedVersion(version)
            } else {
                UpdateNotifier.cancelDownloading(context)
            }
            UpdateResult.ReadyToInstall(version, finalFile)
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            UpdateNotifier.cancelDownloading(context)
            UpdateResult.Error(e.message ?: "APK download failed")
        }
    }

    suspend fun checkAndDownloadUpdate(
        context: Context,
        prefs: UserPreferencesRepository
    ): UpdateResult = withContext(Dispatchers.IO) {
        when (val check = checkForUpdateOnly(context, prefs)) {
            is UpdateCheckOutcome.UpToDate -> UpdateResult.UpToDate
            is UpdateCheckOutcome.ReadyToInstall -> {
                val settings = prefs.getSettings()
                if (settings.updateNotificationsEnabled && settings.lastNotifiedVersion != check.version) {
                    UpdateNotifier.showReadyToInstall(context, check.version)
                    prefs.setLastNotifiedVersion(check.version)
                }
                UpdateResult.ReadyToInstall(check.version, check.apkFile)
            }
            is UpdateCheckOutcome.Available -> downloadUpdate(context, prefs, check.version, check.downloadUrl)
            is UpdateCheckOutcome.Error -> UpdateResult.Error(check.message)
        }
    }

    private fun fetchLatestRelease(includePrereleases: Boolean): ReleaseAsset? {
        val owner = BuildConfig.GITHUB_OWNER
        val repo = BuildConfig.GITHUB_REPO
        val endpoint = if (includePrereleases) {
            "https://api.github.com/repos/$owner/$repo/releases?per_page=10"
        } else {
            "https://api.github.com/repos/$owner/$repo/releases/latest"
        }

        val body = httpGetText(endpoint)
        val candidates = if (includePrereleases) {
            val array = JSONArray(body)
            (0 until array.length()).mapNotNull { parseRelease(array.getJSONObject(it)) }
        } else {
            listOfNotNull(parseRelease(JSONObject(body)))
        }

        return candidates.maxByOrNull { it.version }
    }

    private fun parseRelease(obj: JSONObject): ReleaseAsset? {
        if (obj.optBoolean("draft", false)) return null
        val tag = obj.optString("tag_name", "")
        val version = SemVer.parseOrNull(tag) ?: return null
        val assets = obj.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            val name = asset.optString("name", "")
            val url = asset.optString("browser_download_url", "")
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                return ReleaseAsset(version = version, tagName = tag, downloadUrl = url)
            }
        }
        return null
    }

    private fun httpGetText(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "TextLens-Android/${BuildConfig.VERSION_NAME}")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("GitHub API HTTP $code")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadFile(urlStr: String, target: File) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = TIMEOUT_MS
            readTimeout = 30_000
            setRequestProperty("User-Agent", "TextLens-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download HTTP $code")
            }
            conn.inputStream.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    fun launchApkInstall(context: Context, apkFile: File) {
        if (!apkFile.exists()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }
}
