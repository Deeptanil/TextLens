package com.deeptanil.textgrabber.capture

import android.Manifest
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.File

data class GrabbedScreenshot(
    val bitmap: Bitmap,
    val mediaUri: Uri?
)

object ScreenshotGrabber {

    private const val MAX_AGE_SEC = 30L
    private const val MAX_AGE_MS = 30_000L

    fun requiredPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasFullMediaPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, requiredPermission()) ==
            PackageManager.PERMISSION_GRANTED

    fun hasLimitedMediaPermission(context: Context): Boolean {
        if (hasFullMediaPermission(context)) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
    }

    fun hasMediaPermission(context: Context): Boolean =
        hasFullMediaPermission(context) || hasLimitedMediaPermission(context)

    /**
     * Must be called on the Main thread after the Activity has window focus.
     * Ignores clipboard images older than [MAX_AGE_MS].
     */
    fun peekRecentClipboardImageUri(context: Context): Uri? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount <= 0) return null

        val desc = clip.description
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && desc != null) {
            val ts = desc.timestamp
            if (ts > 0L && System.currentTimeMillis() - ts > MAX_AGE_MS) {
                return null
            }
        }

        val uri = clip.getItemAt(0).uri ?: return null
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val maybeImage = mime == null ||
            mime.startsWith("image/", ignoreCase = true) ||
            mime.equals("application/octet-stream", ignoreCase = true)
        return if (maybeImage) uri else null
    }

    fun grabLatestScreenshot(context: Context): GrabbedScreenshot? {
        if (!hasMediaPermission(context)) return null

        val pathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.RELATIVE_PATH
        } else {
            MediaStore.Images.Media.DATA
        }

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DISPLAY_NAME,
            pathColumn
        )

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val nowSec = System.currentTimeMillis() / 1000L
        var recentFallbackUri: Uri? = null

        // Query newest inserted rows by _ID DESC (avoids OEM SQL LIKE / timestamp quirks)
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Images.Media._ID} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Images.Media._ID)
                val modCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
                val addCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                val nameCol = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val pathCol = cursor.getColumnIndex(pathColumn)
                if (idCol < 0) return@use

                var inspected = 0
                while (cursor.moveToNext() && inspected < 15) {
                    inspected++
                    val mod = normalizeSeconds(if (modCol >= 0) cursor.getLong(modCol) else 0L)
                    val add = normalizeSeconds(if (addCol >= 0) cursor.getLong(addCol) else 0L)
                    val ts = maxOf(mod, add)
                    if (ts <= 0L || nowSec - ts > MAX_AGE_SEC) continue

                    val uri = ContentUris.withAppendedId(collection, cursor.getLong(idCol))
                    val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                    val path = if (pathCol >= 0) cursor.getString(pathCol) ?: "" else ""
                    val isScreenshot = path.contains("screenshot", ignoreCase = true) ||
                        name.contains("screenshot", ignoreCase = true)

                    if (isScreenshot) {
                        val bmp = loadFromUri(context, uri)
                        if (bmp != null) return GrabbedScreenshot(bmp, uri)
                    } else if (recentFallbackUri == null) {
                        recentFallbackUri = uri
                    }
                }
            }
        }

        if (recentFallbackUri != null) {
            val bmp = loadFromUri(context, recentFallbackUri!!)
            if (bmp != null) return GrabbedScreenshot(bmp, recentFallbackUri)
        }

        // Direct filesystem fallback for common screenshot folders
        return grabFromScreenshotFolders()
    }

    private fun normalizeSeconds(raw: Long): Long =
        if (raw > 10_000_000_000L) raw / 1000L else raw

    private fun grabFromScreenshotFolders(): GrabbedScreenshot? {
        val nowMs = System.currentTimeMillis()
        val extRoot = Environment.getExternalStorageDirectory()
        val candidates = listOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Screenshots"),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), "Screenshots"),
            File(extRoot, "Screenshots")
        )

        val newest = candidates
            .asSequence()
            .filter { it.exists() && it.isDirectory }
            .flatMap { dir -> dir.listFiles()?.asSequence() ?: emptySequence() }
            .filter { file ->
                file.isFile &&
                    !file.name.startsWith(".") &&
                    nowMs - file.lastModified() in 0..MAX_AGE_MS &&
                    (file.extension.equals("png", true) ||
                        file.extension.equals("jpg", true) ||
                        file.extension.equals("jpeg", true) ||
                        file.extension.equals("webp", true))
            }
            .maxByOrNull { it.lastModified() }
            ?: return null

        val bmp = runCatching { BitmapFactory.decodeFile(newest.absolutePath) }.getOrNull()
            ?: return null
        return GrabbedScreenshot(bmp, mediaUri = null)
    }

    fun loadFromUri(context: Context, uri: Uri): Bitmap? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }.getOrNull()
}
