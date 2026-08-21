package com.abdallahmaher.playstoretoggle

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * يراقب شاشة "إعدادات > تفاصيل التطبيق" الخاصة بمتجر Play فقط،
 * ولما تفتح، يدور على زر Disable/Enable المناسب ويدوس عليه تلقائيًا،
 * ثم يرجع خطوة للخلف ويقفل شاشة الإعدادات.
 */
class PlayStoreToggleAccessibilityService : AccessibilityService() {

    // نصوص الزرار المحتملة بالعربي والإنجليزي (زوّد لو محتاج لغات تانية)
    private val disableLabels = listOf("Disable", "تعطيل")
    private val enableLabels = listOf("Enable", "تمكين")

    private var actionHandled = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // ما بنقيدش على اسم باكدج معيّن لتطبيق الإعدادات، لأن أجهزة زي
        // Honor (MagicOS) بتستخدم باكدج مخصص مش com.android.settings القياسي.
        // بدل كده بنعتمد على وجود "أكشن معلّق" بس، وده بيتمسح فورًا بعد التنفيذ.
        val prefs = getSharedPreferences(MainActivity.PREFS_NAME, MODE_PRIVATE)
        val pendingAction = prefs.getString(MainActivity.KEY_PENDING_ACTION, null) ?: return

        val root = rootInActiveWindow ?: return

        val targetLabels = if (pendingAction == "disable") disableLabels else enableLabels
        val buttonNode = findClickableNodeByText(root, targetLabels)

        if (buttonNode != null) {
            buttonNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            actionHandled = true

            // امسح الأكشن المعلّق عشان ميتكررش
            prefs.edit().remove(MainActivity.KEY_PENDING_ACTION).apply()

            // لو ظهر Dialog تأكيد (زي "تعطيل التطبيق؟")، دوس على زر التأكيد
            confirmDialogIfPresent()

            // ارجع لشاشة سابقة بعد لحظة بسيطة
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    private fun confirmDialogIfPresent() {
        val root = rootInActiveWindow ?: return
        val confirmLabels = listOf("OK", "موافق", "تعطيل التطبيق", "Disable app")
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
