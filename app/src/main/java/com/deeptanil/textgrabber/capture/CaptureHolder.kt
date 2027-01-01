package com.deeptanil.textgrabber.capture

import android.graphics.Bitmap

object CaptureHolder {
    @Volatile
    var bitmap: Bitmap? = null
        private set

    fun set(captured: Bitmap) {
        bitmap = captured
    }

    fun clear() {
        bitmap = null
    }
}
