package com.abdallahmaher.playstoretoggle

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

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

    /**
     * بعد إعادة تفعيل متجر Play، أندرويد بيرجّعه لدرج التطبيقات بس مش للشاشة
     * الرئيسية تلقائيًا. الدالة دي بتطلب من النظام تثبيت اختصار له على الهوم.
     * ملحوظة: أندرويد بيفرض تأكيد بسيط من المستخدم لأي طلب تثبيت أيقونة على
     * الشاشة الرئيسية (قيد أمني من النظام نفسه)، فمش هيحصل بصمت 100%.
     */
    fun requestReAddHomeScreenShortcut(context: Context) {
        try {
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return

            val pm = context.packageManager
            val launchIntent = pm.getLaunchIntentForPackage(TARGET_PACKAGE) ?: return
            launchIntent.addCategory(Intent.CATEGORY_LAUNCHER)

            val appInfo = pm.getApplicationInfo(TARGET_PACKAGE, 0)
            val label = pm.getApplicationLabel(appInfo)
            val iconBitmap = drawableToBitmap(pm.getApplicationIcon(appInfo))

            val shortcutInfo = ShortcutInfoCompat.Builder(context, "play_store_home_shortcut")
                .setIntent(launchIntent)
                .setShortLabel(label)
                .setIcon(IconCompat.createWithBitmap(iconBitmap))
                .build()

            ShortcutManagerCompat.requestPinShortcut(context, shortcutInfo, null)
        } catch (e: Exception) {
            // تجاهل بهدوء لو اللانشر مش بيدعم التثبيت التلقائي أو حصل أي خطأ آخر
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
        val width = drawable.intrinsicWidth.coerceAtLeast(1)
        val height = drawable.intrinsicHeight.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}