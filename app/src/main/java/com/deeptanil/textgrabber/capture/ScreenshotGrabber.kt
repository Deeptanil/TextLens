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
import android.provider.MediaStore
import androidx.core.content.ContextCompat

data class GrabbedScreenshot(
    val bitmap: Bitmap,
    val mediaUri: Uri?
)

object ScreenshotGrabber {

    private const val MAX_AGE_SEC = 180L // 3 minutes
    private const val MAX_AGE_MS = 180_000L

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
            MediaStore.Images.Media.DATE_ADDED
        )

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val minTs = (System.currentTimeMillis() / 1000L) - MAX_AGE_SEC
        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"

        // 1. Recent screenshots (last 3 minutes) in Screenshots folder or filename
        val selection = "(${MediaStore.Images.Media.DATE_MODIFIED} >= ? OR ${MediaStore.Images.Media.DATE_ADDED} >= ?) AND " +
            "(${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} LIKE ? OR $pathColumn LIKE ? OR ${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?)"
        val args = arrayOf(minTs.toString(), minTs.toString(), "%Screenshot%", "%Screenshot%", "%Screenshot%")

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                args,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Images.Media._ID)
                if (idCol >= 0) {
                    var tries = 0
                    while (cursor.moveToNext() && tries < 5) {
                        tries++
                        val uri = ContentUris.withAppendedId(collection, cursor.getLong(idCol))
                        val bmp = loadFromUri(context, uri)
                        if (bmp != null) return GrabbedScreenshot(bmp, uri)
                    }
                }
            }
        }

        // 2. Fallback: newest image saved in the last 3 minutes (for localized screenshot folders)
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Images.Media.DATE_MODIFIED} >= ? OR ${MediaStore.Images.Media.DATE_ADDED} >= ?",
                arrayOf(minTs.toString(), minTs.toString()),
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Images.Media._ID)
                if (idCol >= 0 && cursor.moveToFirst()) {
                    val uri = ContentUris.withAppendedId(collection, cursor.getLong(idCol))
                    val bmp = loadFromUri(context, uri)
                    if (bmp != null) return GrabbedScreenshot(bmp, uri)
                }
            }
        }

        return null
    }

    fun loadFromUri(context: Context, uri: Uri): Bitmap? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }.getOrNull()
}
