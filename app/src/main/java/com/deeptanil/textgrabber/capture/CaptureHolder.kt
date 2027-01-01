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

    fun set(captured: Bitmap, mediaUri: Uri? = null) {
        bitmap = captured
        sourceMediaUri = mediaUri
    }

    fun clear() {
        bitmap = null
        sourceMediaUri = null
    }
}
