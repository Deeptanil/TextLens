package com.deeptanil.textgrabber.capture

import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.deeptanil.textgrabber.MainActivity
import com.deeptanil.textgrabber.data.TileCaptureMode
import com.deeptanil.textgrabber.data.UserPreferencesRepository
import com.deeptanil.textgrabber.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScreenCaptureActivity : ComponentActivity() {

    private var handled = false
    private var waitingForFocusInScreenshotMode = false

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            AppLogger.log(this, "Capture", "MediaProjection granted")
            CaptureHolder.resetFailures()
            val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val forceCapture = intent.getBooleanExtra(EXTRA_FORCE_CAPTURE, false)
        val captureTarget = intent.getStringExtra(EXTRA_CAPTURE_TARGET) ?: TARGET_FULL_SCREEN

        lifecycleScope.launch {
            val settings = UserPreferencesRepository(applicationContext).getSettings()
            if (!forceCapture && settings.tileMode == TileCaptureMode.SCREENSHOT) {
                waitingForFocusInScreenshotMode = true
                if (hasWindowFocus()) {
                    runScreenshotGrab(captureTarget)
                }
                return@launch
            }

            launchMediaProjection(captureTarget)
        }
    }

    private fun launchMediaProjection(captureTarget: String) {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val captureIntent = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            captureTarget == TARGET_FULL_SCREEN
        ) {
            manager.createScreenCaptureIntent(
                MediaProjectionConfig.createConfigForDefaultDisplay()
            )
        } else {
            manager.createScreenCaptureIntent()
        }
        projectionLauncher.launch(captureIntent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && waitingForFocusInScreenshotMode && !handled) {
            val target = intent.getStringExtra(EXTRA_CAPTURE_TARGET) ?: TARGET_FULL_SCREEN
            runScreenshotGrab(target)
        }
    }

    private fun runScreenshotGrab(captureTarget: String) {
        if (handled) return
        handled = true

        lifecycleScope.launch {
            // 1. Check MediaStore gallery for a recent screenshot (<3 min) first
            if (ScreenshotGrabber.hasMediaPermission(this@ScreenCaptureActivity)) {
                val grabbed = withContext(Dispatchers.IO) {
                    ScreenshotGrabber.grabLatestScreenshot(this@ScreenCaptureActivity)
                }
                if (grabbed != null) {
                    CaptureHolder.set(grabbed.bitmap, grabbed.mediaUri)
                    startActivity(
                        Intent(this@ScreenCaptureActivity, TextOverlayActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    )
                    finish()
                    return@launch
                }
            }

            // 2. Fallback to clipboard for a recent image (<3 min, e.g. SnapFade)
            var clipUri = ScreenshotGrabber.peekRecentClipboardImageUri(this@ScreenCaptureActivity)
            if (clipUri == null) {
                delay(220L)
                clipUri = ScreenshotGrabber.peekRecentClipboardImageUri(this@ScreenCaptureActivity)
            }
            if (clipUri != null) {
                val bmp = withContext(Dispatchers.IO) {
                    ScreenshotGrabber.loadFromUri(this@ScreenCaptureActivity, clipUri)
                }
                if (bmp != null) {
                    CaptureHolder.set(bmp, mediaUri = null)
                    startActivity(
                        Intent(this@ScreenCaptureActivity, TextOverlayActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    )
                    finish()
                    return@launch
                }
            }

            // If ADB PROJECT_MEDIA is granted, silently fall back to instant MediaProjection capture
            if (hasInstantCapturePermission()) {
                launchMediaProjection(captureTarget)
                return@launch
            }

            val msg = when {
                !ScreenshotGrabber.hasMediaPermission(this@ScreenCaptureActivity) ->
                    "Allow Photos access or copy a recent screenshot (<30s)."
                ScreenshotGrabber.hasLimitedMediaPermission(this@ScreenCaptureActivity) ->
                    "Photos access is limited. Set Photos to Allow All in Settings."
                else ->
                    ScreenshotGrabber.lastDiagnostic.ifBlank {
                        "No recent screenshot (<30s) found in gallery or clipboard."
                    }
            }
            handleFailure(msg)
        }
    }

    private fun hasInstantCapturePermission(): Boolean {
        val appOps = getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow("android:project_media", Process.myUid(), packageName)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow("android:project_media", Process.myUid(), packageName)
            }
        }.getOrDefault(AppOpsManager.MODE_ERRORED)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun handleFailure(message: String) {
        AppLogger.log(this, "ScreenshotGrab", "Failed: $message (diag=${ScreenshotGrabber.lastDiagnostic})")
        val failures = CaptureHolder.recordFailure()
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        if (failures >= 2) {
            CaptureHolder.resetFailures()
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        finish()
    }

    companion object {
        const val EXTRA_FORCE_CAPTURE = "extra_force_capture"
        const val EXTRA_CAPTURE_TARGET = "extra_capture_target"
        const val TARGET_FULL_SCREEN = "full_screen"
        const val TARGET_PICK_APP = "pick_app"
    }
}
