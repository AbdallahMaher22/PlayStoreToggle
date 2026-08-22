package com.abdallahmaher.playstoretoggle

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** يستقبل ضغطة زرار "تبديل الحالة" من الإشعار الدائم وينفذ التبديل. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == NotificationHelper.ACTION_TOGGLE) {
            ToggleController.performToggle(context)
        }
    }
}
