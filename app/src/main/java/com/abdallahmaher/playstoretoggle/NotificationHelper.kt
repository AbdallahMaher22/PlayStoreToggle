package com.abdallahmaher.playstoretoggle

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

/**
 * إشعار دائم (Ongoing) بيوري آخر حالة معروفة، وفيه زرار "تبديل الحالة"
 * يعمل التبديل مباشرة من شريط الإشعارات من غير فتح التطبيق.
 */
object NotificationHelper {
    private const val CHANNEL_ID = "play_store_toggle_channel"
    private const val NOTIFICATION_ID = 1001
    const val ACTION_TOGGLE = "com.abdallahmaher.playstoretoggle.ACTION_NOTIFICATION_TOGGLE"

    private fun createChannelIfNeeded(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                "تبديل متجر Play",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعار دائم للتبديل السريع بين تفعيل وتعطيل متجر Play"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun show(context: Context) {
        createChannelIfNeeded(context)
        val enabled = ToggleController.isEnabled(context)

        val toggleIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_TOGGLE
        }
        val togglePendingIntent = PendingIntent.getBroadcast(
            context, 0, toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openIntent = Intent(context, MainActivity::class.java)
        val openPendingIntent = PendingIntent.getActivity(
            context, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(if (enabled) R.drawable.ic_widget_enabled else R.drawable.ic_widget_disabled)
            .setContentTitle("متجر Play")
            .setContentText(if (enabled) "الحالة: مفعّل" else "الحالة: معطّل")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, "تبديل الحالة", togglePendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)

        context.getSharedPreferences(ToggleController.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(ToggleController.KEY_NOTIFICATION_ENABLED, true).apply()
    }

    fun hide(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancel(NOTIFICATION_ID)
        context.getSharedPreferences(ToggleController.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(ToggleController.KEY_NOTIFICATION_ENABLED, false).apply()
    }

    /** يستدعى بعد أي تبديل عشان يحدّث نص/أيقونة الإشعار لو المستخدم مفعّله. */
    fun updateNotificationIfShown(context: Context) {
        val isShown = context.getSharedPreferences(ToggleController.PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(ToggleController.KEY_NOTIFICATION_ENABLED, false)
        if (isShown) show(context)
    }
}
