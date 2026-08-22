package com.abdallahmaher.playstoretoggle

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * ويدجت 1x1 على الشاشة الرئيسية: ضغطة واحدة عليه تعمل تبديل حالة متجر Play
 * من غير ما تفتح واجهة التطبيق خالص.
 */
class ToggleWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE = "com.abdallahmaher.playstoretoggle.ACTION_WIDGET_TOGGLE"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ToggleWidgetProvider::class.java))
            for (id in ids) updateWidget(context, manager, id)
        }

        private fun updateWidget(context: Context, appWidgetManager: AppWidgetManager, widgetId: Int) {
            val enabled = ToggleController.isEnabled(context)

            val views = RemoteViews(context.packageName, R.layout.widget_toggle)
            views.setImageViewResource(
                R.id.widgetIcon,
                if (enabled) R.drawable.ic_widget_enabled else R.drawable.ic_widget_disabled
            )

            val toggleIntent = Intent(context, ToggleWidgetProvider::class.java).apply {
                action = ACTION_TOGGLE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                widgetId,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widgetIcon, pendingIntent)

            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) updateWidget(context, appWidgetManager, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE) {
            ToggleController.performToggle(context)
        }
    }
}
