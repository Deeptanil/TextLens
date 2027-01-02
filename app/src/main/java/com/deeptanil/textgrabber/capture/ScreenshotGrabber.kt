package com.deeptanil.textgrabber.capture

import android.Manifest
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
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

    @Volatile
    var lastDiagnostic: String = ""
        private set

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

        val uri = clip.getItemAt(0).uri ?: return null
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val maybeImage = mime == null ||
            mime.startsWith("image/", ignoreCase = true) ||
            mime.equals("application/octet-stream", ignoreCase = true)
        if (!maybeImage) return null

        val desc = clip.description
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && desc != null) {
            val ts = desc.timestamp
            if (ts > 0L) {
                val ageMs = System.currentTimeMillis() - ts
                if (ageMs > MAX_AGE_MS) {
                    lastDiagnostic = "Clipboard image is ${ageMs / 1000L}s old (>30s)"
                    return null
                }
            }
        }

        return uri
    }

    fun grabLatestScreenshot(context: Context): GrabbedScreenshot? {
        if (!hasMediaPermission(context)) {
            lastDiagnostic = "Media permission not granted"
            return null
        }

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
        var newestAgeSeen: Long? = null
        var rowCount = 0

        runCatching {
            val cursor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val args = Bundle().apply {
                    putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
                    putStringArray(
                        ContentResolver.QUERY_ARG_SORT_COLUMNS,
                        arrayOf(MediaStore.Images.Media._ID)
                    )
                    putInt(
                        ContentResolver.QUERY_ARG_SORT_DIRECTION,
                        ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                    )
                }
                context.contentResolver.query(collection, projection, args, null)
            } else {
                context.contentResolver.query(
                    collection,
                    projection,
                    null,
                    null,
                    "${MediaStore.Images.Media._ID} DESC"
                )
            }

            cursor?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.Images.Media._ID)
                val modCol = c.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
                val addCol = c.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                val nameCol = c.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val pathCol = c.getColumnIndex(pathColumn)
                if (idCol < 0) return@use

                while (c.moveToNext() && rowCount < 15) {
                    rowCount++
                    val mod = normalizeSeconds(if (modCol >= 0) c.getLong(modCol) else 0L)
                    val add = normalizeSeconds(if (addCol >= 0) c.getLong(addCol) else 0L)
                    val ts = maxOf(mod, add)
                    if (ts > 0L) {
                        val age = nowSec - ts
                        if (newestAgeSeen == null || age < newestAgeSeen!!) {
                            newestAgeSeen = age
                        }
                        if (age > MAX_AGE_SEC) continue
                    } else {
                        continue
                    }

                    val uri = ContentUris.withAppendedId(collection, c.getLong(idCol))
                    val name = if (nameCol >= 0) c.getString(nameCol) ?: "" else ""
                    val path = if (pathCol >= 0) c.getString(pathCol) ?: "" else ""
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
        }.onFailure { err ->
            lastDiagnostic = "Gallery query error: ${err.javaClass.simpleName}"
        }

        if (recentFallbackUri != null) {
            val bmp = loadFromUri(context, recentFallbackUri!!)
            if (bmp != null) return GrabbedScreenshot(bmp, recentFallbackUri)
        }

        val fromDisk = grabFromScreenshotFolders()
        if (fromDisk != null) return fromDisk

        lastDiagnostic = when {
            rowCount == 0 -> "Gallery returned 0 images (check Photos permission)"
            newestAgeSeen != null -> "Newest gallery image is ${newestAgeSeen}s old (>30s)"
            else -> "No screenshot (<30s) in gallery"
        }
        return null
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
