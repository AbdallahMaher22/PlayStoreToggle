package com.abdallahmaher.playstoretoggle

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * يراقب شاشة "إعدادات > تفاصيل التطبيق" الخاصة بمتجر Play فقط،
 * ولما تفتح، يدور على زر Disable/Enable المناسب ويدوس عليه تلقائيًا،
 * ثم يرجع خطوة للخلف ويقفل شاشة الإعدادات.
 *
 * لو الزرار مالقيناهوش خلال مهلة معقولة (مثلاً تغيّر شكل الواجهة)،
 * بنرجّع الحالة القديمة تلقائيًا بدل ما نسيب التطبيق في حالة غير متسقة.
 */
class PlayStoreToggleAccessibilityService : AccessibilityService() {

    private val disableLabels = listOf("Disable", "تعطيل")
    private val enableLabels = listOf("Enable", "تمكين")
    private val confirmLabels = listOf("OK", "موافق", "تعطيل التطبيق", "Disable app")

    private val handler = Handler(Looper.getMainLooper())
    private var timeoutRunnable: Runnable? = null
    private var watchingForAction = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val prefs = getSharedPreferences(ToggleController.PREFS_NAME, MODE_PRIVATE)
        val pendingAction = prefs.getString(ToggleController.KEY_PENDING_ACTION, null) ?: return

        if (!watchingForAction) {
            watchingForAction = true
            scheduleTimeout()
        }

        val root = rootInActiveWindow ?: return
        val targetLabels = if (pendingAction == "disable") disableLabels else enableLabels
        val buttonNode = findClickableNodeByText(root, targetLabels) ?: return

        buttonNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        onActionSucceeded()
        confirmDialogIfPresent()
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private fun scheduleTimeout() {
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            // فشل: مالقيناش الزرار خلال المهلة، رجّع الحالة القديمة وسيب المستخدم يعرف
            watchingForAction = false
            ToggleController.revertLastToggle(this)
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
        timeoutRunnable = runnable
        handler.postDelayed(runnable, 4000)
    }

    private fun onActionSucceeded() {
        watchingForAction = false
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        ToggleController.clearPendingAction(this)
        ToggleController.refreshAllSurfaces(this)
    }

    private fun confirmDialogIfPresent() {
        val root = rootInActiveWindow ?: return
        val confirmNode = findClickableNodeByText(root, confirmLabels)
        confirmNode?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun findClickableNodeByText(
        root: AccessibilityNodeInfo,
        labels: List<String>
    ): AccessibilityNodeInfo? {
        for (label in labels) {
            val matches = root.findAccessibilityNodeInfosByText(label)
            for (node in matches) {
                val clickable = findNearestClickableAncestorOrSelf(node)
                if (clickable != null) return clickable
            }
        }
        return null
    }

    private fun findNearestClickableAncestorOrSelf(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        while (current != null) {
            if (current.isClickable) return current
            current = current.parent
        }
        return null
    }

    override fun onInterrupt() {}
}
