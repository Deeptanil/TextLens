package com.deeptanil.textgrabber.util

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.core.content.FileProvider
import com.deeptanil.textgrabber.BuildConfig
import com.deeptanil.textgrabber.capture.ScreenshotGrabber
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppLogger {

    private const val LOG_DIR = "logs"
    private const val LOG_FILE = "textlens.log"
    private const val SHARED_LOGS_DIR = "shared_logs"
    private const val MAX_LOG_BYTES = 128 * 1024L

    private val lock = Any()
    private val timeFormat = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)

    fun log(context: Context, tag: String, message: String) {
        val line = "${timeFormat.format(Date())} [$tag] $message\n"
        synchronized(lock) {
            runCatching {
                val dir = File(context.cacheDir, LOG_DIR).apply { mkdirs() }
                val file = File(dir, LOG_FILE)
                if (file.exists() && file.length() > MAX_LOG_BYTES) {
                    val tail = file.readLines().takeLast(250).joinToString("\n", postfix = "\n")
                    file.writeText(tail)
                }
                file.appendText(line)
            }
        }
    }

    fun readRecentLines(context: Context, maxLines: Int = 40): List<String> = synchronized(lock) {
        runCatching {
            val file = File(File(context.cacheDir, LOG_DIR), LOG_FILE)
            if (!file.exists()) return emptyList()
            file.readLines().takeLast(maxLines)
        }.getOrDefault(emptyList())
    }

    fun buildEnvironmentSummary(context: Context): String {
        val assistant = runCatching {
            Settings.Secure.getString(context.contentResolver, "assistant") ?: ""
        }.getOrDefault("")
        val isAssistant = assistant.contains(context.packageName)

        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
        val adbMode = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps?.unsafeCheckOpNoThrow("android:project_media", Process.myUid(), context.packageName)
            } else {
                @Suppress("DEPRECATION")
                appOps?.checkOpNoThrow("android:project_media", Process.myUid(), context.packageName)
            }
        }.getOrDefault(AppOpsManager.MODE_ERRORED)
        val hasAdb = adbMode == AppOpsManager.MODE_ALLOWED

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryUnrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        return buildString {
            appendLine("App: TextLens v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("Default Assistant: $isAssistant")
            appendLine("ADB PROJECT_MEDIA: $hasAdb")
            appendLine("Media Permission: full=${ScreenshotGrabber.hasFullMediaPermission(context)}, limited=${ScreenshotGrabber.hasLimitedMediaPermission(context)}")
            appendLine("Battery Unrestricted: $batteryUnrestricted")
        }.trim()
    }

    fun shareLogs(context: Context) {
        val summary = buildEnvironmentSummary(context)
        val lines = readRecentLines(context, 200)
        val content = buildString {
            appendLine("=== TEXTLENS DIAGNOSTICS ===")
            appendLine(summary)
            appendLine()
            appendLine("=== RECENT LOGS ===")
            if (lines.isEmpty()) {
                appendLine("(No log entries recorded yet)")
            } else {
                lines.forEach { appendLine(it) }
            }
        }

        val dir = File(context.cacheDir, SHARED_LOGS_DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { runCatching { it.delete() } }
        val outFile = File(dir, "textlens-logs.txt")
        outFile.writeText(content)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "TextLens Diagnostic Logs (v${BuildConfig.VERSION_NAME})")
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, summary)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share TextLens Logs"))
    }

    fun openGitHubIssue(context: Context) {
        val summary = buildEnvironmentSummary(context)
        val recent = readRecentLines(context, 20).joinToString("\n").ifBlank { "(none)" }
        val body = buildString {
            appendLine("### Describe the bug")
            appendLine("<!-- Describe what happened and what you expected -->")
            appendLine()
            appendLine("### Device & Environment")
            appendLine("```")
            appendLine(summary)
            appendLine("```")
            appendLine()
            appendLine("### Recent Logs")
            appendLine("```")
            appendLine(recent)
            appendLine("```")
        }

        val url = "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/issues/new" +
            "?template=bug_report.yml" +
            "&title=${Uri.encode("[Bug] ")}" +
            "&environment=${Uri.encode(summary)}" +
            "&logs=${Uri.encode(recent)}" +
            "&body=${Uri.encode(body)}"

        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }
}
