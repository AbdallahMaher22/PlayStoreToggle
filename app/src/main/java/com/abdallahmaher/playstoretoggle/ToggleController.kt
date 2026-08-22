package com.abdallahmaher.playstoretoggle

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * منطق التبديل المشترك بين الواجهة، الويدجت، الإشعار الدائم، وQuick Settings Tile،
 * عشان كل نقطة دخول تستخدم نفس السلوك والحالة بالظبط.
 */
object ToggleController {
    const val TARGET_PACKAGE = "com.android.vending"
    const val PREFS_NAME = "play_store_toggle_prefs"
    const val KEY_PENDING_ACTION = "pending_action"
    const val KEY_LAST_KNOWN_ENABLED = "last_known_enabled"
    const val KEY_NOTIFICATION_ENABLED = "notification_enabled"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LAST_KNOWN_ENABLED, true)

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val expected = "${context.packageName}/${PlayStoreToggleAccessibilityService::class.java.canonicalName}"
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(expected)
    }

    /** يحدد الأكشن المطلوب (عكس آخر حالة)، يخزّنه، ويفتح شاشة تفاصيل متجر Play. */
    fun performToggle(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastKnownEnabled = prefs.getBoolean(KEY_LAST_KNOWN_ENABLED, true)
        val nextAction = if (lastKnownEnabled) "disable" else "enable"

        prefs.edit()
            .putString(KEY_PENDING_ACTION, nextAction)
            .putBoolean(KEY_LAST_KNOWN_ENABLED, !lastKnownEnabled)
            .apply()

        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        intent.data = Uri.parse("package:$TARGET_PACKAGE")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)

        refreshAllSurfaces(context)
    }

    /** يُستخدم لما Accessibility Service تفشل تلاقي الزرار خلال المهلة، فبنرجّع الحالة القديمة. */
    fun revertLastToggle(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getBoolean(KEY_LAST_KNOWN_ENABLED, true)
        prefs.edit()
            .putBoolean(KEY_LAST_KNOWN_ENABLED, !current)
            .remove(KEY_PENDING_ACTION)
            .apply()
        refreshAllSurfaces(context)
    }

    fun clearPendingAction(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().remove(KEY_PENDING_ACTION).apply()
    }

    /** يحدّث الويدجت، الإشعار الدائم (لو ظاهر)، وQuick Settings Tile كلهم مع بعض. */
    fun refreshAllSurfaces(context: Context) {
        ToggleWidgetProvider.updateAllWidgets(context)
        NotificationHelper.updateNotificationIfShown(context)
        QuickToggleTileService.requestTileUpdate(context)
    }
}
