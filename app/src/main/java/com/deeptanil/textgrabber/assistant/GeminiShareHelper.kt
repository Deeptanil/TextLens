package com.deeptanil.textgrabber.assistant

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object GeminiShareHelper {

    private const val GEMINI_PACKAGE = "com.google.android.apps.bard"
    private const val CAPTURES_DIR = "shared_captures"

    suspend fun askGemini(
        context: Context,
        screenshot: Bitmap?,
        selectedText: String
    ) {
        val imageUri = if (screenshot != null && !screenshot.isRecycled) {
            withContext(Dispatchers.IO) {
                writeTempCaptureUri(context, screenshot)
            }
        } else {
            null
        }

        val launched = when {
            imageUri != null -> {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, imageUri)
                    if (selectedText.isNotBlank()) {
                        putExtra(Intent.EXTRA_TEXT, selectedText)
                    }
                    clipData = ClipData.newRawUri("Captured screen", imageUri)
                    setPackage(GEMINI_PACKAGE)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
            }

            selectedText.isNotBlank() -> {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, selectedText)
                    setPackage(GEMINI_PACKAGE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
            }

            else -> false
        }

        if (!launched) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(GEMINI_PACKAGE)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val openedApp = launchIntent?.let {
                runCatching {
                    context.startActivity(it)
                    true
                }.getOrDefault(false)
            } ?: false

            if (!openedApp) {
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://gemini.google.com/")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(webIntent) }
            }
        }
    }

    private fun writeTempCaptureUri(context: Context, bitmap: Bitmap): Uri? = runCatching {
        val dir = File(context.cacheDir, CAPTURES_DIR).apply { mkdirs() }
        dir.listFiles()?.forEach { old -> runCatching { old.delete() } }

        val outFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, stream)
        }
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
    }.getOrNull()
}
