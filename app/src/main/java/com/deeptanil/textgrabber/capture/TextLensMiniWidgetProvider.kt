package com.deeptanil.textgrabber.capture

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.deeptanil.textgrabber.R

class TextLensMiniWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val launchIntent = Intent(context, ScreenCaptureActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(ScreenCaptureActivity.EXTRA_FORCE_CAPTURE, true)
            putExtra(ScreenCaptureActivity.EXTRA_CAPTURE_TARGET, ScreenCaptureActivity.TARGET_PICK_APP)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            MINI_WIDGET_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_textlens_mini).apply {
                setOnClickPendingIntent(R.id.widget_mini_root, pendingIntent)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    companion object {
        private const val MINI_WIDGET_REQUEST_CODE = 3002
    }
}
