package com.deeptanil.textgrabber.capture

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.deeptanil.textgrabber.MainActivity
import com.deeptanil.textgrabber.data.TileCaptureMode
import com.deeptanil.textgrabber.data.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScreenCaptureActivity : ComponentActivity() {

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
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
                if (!ScreenshotGrabber.hasMediaPermission(this@ScreenCaptureActivity)) {
                    Toast.makeText(
                        this@ScreenCaptureActivity,
                        "Allow Photos/Media access in TextLens to read screenshots",
                        Toast.LENGTH_LONG
                    ).show()
                    startActivity(
                        Intent(this@ScreenCaptureActivity, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    finish()
                    return@launch
                }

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
                } else {
                    Toast.makeText(
                        this@ScreenCaptureActivity,
                        "No recent screenshot found — take a screenshot first or switch to Capture mode",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                    return@launch
                }
            }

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
    }

    companion object {
        const val EXTRA_FORCE_CAPTURE = "extra_force_capture"
        const val EXTRA_CAPTURE_TARGET = "extra_capture_target"
        const val TARGET_FULL_SCREEN = "full_screen"
        const val TARGET_PICK_APP = "pick_app"
    }
}
