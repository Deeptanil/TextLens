package com.deeptanil.textgrabber.capture

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.deeptanil.textgrabber.R

class TextLensWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, javaClass))
            if (ids.isNotEmpty()) {
                onUpdate(context, mgr, ids)
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            appWidgetManager.updateAppWidget(appWidgetId, buildResponsiveViews(context, options))
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        appWidgetManager.updateAppWidget(appWidgetId, buildResponsiveViews(context, newOptions))
    }

    companion object {
        private const val WIDGET_REQUEST_CODE = 3001
        private const val COMPACT_WIDTH_DP = 110

        internal fun buildResponsiveViews(
            context: Context,
            options: Bundle,
            expandedLayoutId: Int = R.layout.widget_textlens,
            compactLayoutId: Int = R.layout.widget_textlens_mini,
            captureTarget: String = ScreenCaptureActivity.TARGET_PICK_APP,
            requestCode: Int = WIDGET_REQUEST_CODE
        ): RemoteViews {
            val launchIntent = Intent(context, ScreenCaptureActivity::class.java).apply {
                action = "com.deeptanil.textgrabber.WIDGET_$captureTarget"
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(ScreenCaptureActivity.EXTRA_FORCE_CAPTURE, true)
                putExtra(ScreenCaptureActivity.EXTRA_CAPTURE_TARGET, captureTarget)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                requestCode,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val minWidthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, COMPACT_WIDTH_DP)
            val layoutId = if (minWidthDp in 1 until COMPACT_WIDTH_DP) compactLayoutId else expandedLayoutId
            return RemoteViews(context.packageName, layoutId).apply {
                setOnClickPendingIntent(R.id.widget_root, pendingIntent)
            }
        }
    }
}
