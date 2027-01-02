package com.deeptanil.textgrabber.capture

import android.graphics.Bitmap
import android.net.Uri

object CaptureHolder {
    @Volatile
    var bitmap: Bitmap? = null
        private set

    @Volatile
    var sourceMediaUri: Uri? = null
        private set

    @Volatile
    private var consecutiveFailures: Int = 0

    fun set(captured: Bitmap, mediaUri: Uri? = null) {
        bitmap = captured
        sourceMediaUri = mediaUri
        consecutiveFailures = 0
    }

    fun clear() {
        bitmap = null
        sourceMediaUri = null
    }

    fun recordFailure(): Int {
        consecutiveFailures += 1
        return consecutiveFailures
    }

    fun resetFailures() {
        consecutiveFailures = 0
    }
}
