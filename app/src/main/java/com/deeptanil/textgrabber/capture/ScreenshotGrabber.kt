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

    fun requiredPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasMediaPermission(context: Context): Boolean {
        val full = ContextCompat.checkSelfPermission(context, requiredPermission()) ==
            PackageManager.PERMISSION_GRANTED
        if (full) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED
        }
        return false
    }

    fun grabFromClipboard(context: Context): GrabbedScreenshot? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount <= 0) return null

        val item = clip.getItemAt(0)
        val uri = item.uri ?: return null
        val mime = context.contentResolver.getType(uri)
        val isImage = mime == null || mime.startsWith("image/", ignoreCase = true)
        if (!isImage) return null

        val bmp = loadFromUri(context, uri) ?: return null
        return GrabbedScreenshot(bmp, mediaUri = null)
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
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            pathColumn
        )

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"
        val nowSec = System.currentTimeMillis() / 1000L
        var recentFallbackUri: Uri? = null

        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val modCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val addCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val pathCol = cursor.getColumnIndexOrThrow(pathColumn)

            var inspected = 0
            while (cursor.moveToNext() && inspected < 30) {
                inspected++
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, id)

                val name = cursor.getString(nameCol) ?: ""
                val bucket = cursor.getString(bucketCol) ?: ""
                val path = cursor.getString(pathCol) ?: ""
                val isScreenshot = bucket.contains("screenshot", ignoreCase = true) ||
                    path.contains("screenshot", ignoreCase = true) ||
                    name.contains("screenshot", ignoreCase = true)

                if (isScreenshot) {
                    val bmp = loadFromUri(context, uri)
                    if (bmp != null) return GrabbedScreenshot(bmp, uri)
                }

                if (recentFallbackUri == null) {
                    val ts = maxOf(cursor.getLong(modCol), cursor.getLong(addCol))
                    if (nowSec - ts <= 60L) {
                        recentFallbackUri = uri
                    }
                }
            }
        }

        val fallback = recentFallbackUri ?: return null
        val bmp = loadFromUri(context, fallback) ?: return null
        return GrabbedScreenshot(bmp, fallback)
    }

    fun loadFromUri(context: Context, uri: Uri): Bitmap? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }.getOrNull()
}
