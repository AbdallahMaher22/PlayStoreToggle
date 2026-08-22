package com.abdallahmaher.playstoretoggle

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * يراقب شاشة "إعدادات > تفاصيل التطبيق" الخاصة بمتجر Play فقط،
 * ولما تفتح، يدور على زر Disable/Enable المناسب ويدوس عليه تلقائيًا.
 *
 * بعد الضغط على "تعطيل" بعض الأجهزة (زي Honor/MagicOS) بتظهر نافذة تأكيد إضافية
 * ("إذا قمت بتعطيل أحد تطبيقات النظام...")، فبننتظر شوية قبل ما ندور عليها ونأكدها،
 * وبعدين ننتظر شوية تانية قبل الرجوع، عشان أمر "رجوع" ميقفلش النافذة من غير تأكيد.
 *
 * وبعد "تمكين" ناجح، بنطلب من النظام يثبت اختصار على الشاشة الرئيسية، وده بيظهرله
 * نافذة تأكيد "إضافة إلى الشاشة الرئيسية"، فبنراقبها هنا كمان ونأكدها تلقائيًا.
 *
 * لو الزرار مالقيناهوش خلال مهلة معقولة، بنرجّع الحالة القديمة تلقائيًا.
 */
class PlayStoreToggleAccessibilityService : AccessibilityService() {

    private enum class Stage { WAITING_FOR_BUTTON, WAITING_FOR_CONFIRM_FLOW }

    private val disableLabels = listOf("Disable", "تعطيل")
    private val enableLabels = listOf("Enable", "تمكين")
    private val confirmLabels = listOf("OK", "موافق", "تعطيل التطبيق", "Disable app")
    private val addToHomeLabels = listOf("إضافة", "Add")

    private val handler = Handler(Looper.getMainLooper())
    private var timeoutRunnable: Runnable? = null
    private var watchingForAction = false
    private var stage = Stage.WAITING_FOR_BUTTON

    private var awaitingPinConfirm = false
    private var pinConfirmTimeoutRunnable: Runnable? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        handlePinConfirmationIfNeeded()

        val prefs = getSharedPreferences(ToggleController.PREFS_NAME, MODE_PRIVATE)
        val pendingAction = prefs.getString(ToggleController.KEY_PENDING_ACTION, null) ?: return

        if (!watchingForAction) {
            watchingForAction = true
            stage = Stage.WAITING_FOR_BUTTON
            scheduleTimeout()
        }

        // لو إحنا مستنيين نافذة التأكيد/الرجوع بعد الضغطة الأولى، متعملش حاجة تانية
        // دلوقتي؛ الـ Handler المؤجل هو اللي هيكمل الخطوات.
        if (stage != Stage.WAITING_FOR_BUTTON) return

        val root = rootInActiveWindow ?: return
        val targetLabels = if (pendingAction == "disable") disableLabels else enableLabels
        val buttonNode = findClickableNodeByText(root, targetLabels) ?: return

        buttonNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        stage = Stage.WAITING_FOR_CONFIRM_FLOW

        // امنح الواجهة وقت كافي عشان نافذة التأكيد (لو هتظهر) تترسم فعليًا
        handler.postDelayed({
            confirmDialogIfPresent()
            // ومهلة صغيرة كمان قبل ما نرجع، عشان ماناخدش أمر "رجوع" قبل ما نافذة
            // التأكيد تتقفل من تأثير الضغطة نفسها
            handler.postDelayed({ finishIfStillPending() }, 350)
        }, 450)
    }

    private fun finishIfStillPending() {
        val prefs = getSharedPreferences(ToggleController.PREFS_NAME, MODE_PRIVATE)
        // نلتقط نوع الأكشن اللي كان شغال قبل ما نمسحه، عشان لو كان "تمكين"
        // نطلب من النظام يرجّع اختصار متجر Play على الشاشة الرئيسية
        val actionThatRan = prefs.getString(ToggleController.KEY_PENDING_ACTION, null)
        if (actionThatRan != null) {
            onActionSucceeded()
            if (actionThatRan == "enable") {
                ToggleController.requestReAddHomeScreenShortcut(this)
                startWatchingForPinConfirm()
            }
        }
        performGlobalAction(GLOBAL_ACTION_BACK)
        stage = Stage.WAITING_FOR_BUTTON
    }

    /** يبدأ مراقبة نافذة "إضافة إلى الشاشة الرئيسية" عشان نأكدها تلقائيًا. */
    private fun startWatchingForPinConfirm() {
        awaitingPinConfirm = true
        pinConfirmTimeoutRunnable?.let { handler.removeCallbacks(it) }
        val runnable = Runnable { awaitingPinConfirm = false }
        pinConfirmTimeoutRunnable = runnable
        handler.postDelayed(runnable, 6000)
    }

    private fun handlePinConfirmationIfNeeded() {
        if (!awaitingPinConfirm) return
        val root = rootInActiveWindow ?: return
        val addNode = findClickableNodeByText(root, addToHomeLabels) ?: return
        addNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        awaitingPinConfirm = false
        pinConfirmTimeoutRunnable?.let { handler.removeCallbacks(it) }
    }

    private fun scheduleTimeout() {
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            // فشل: مالقيناش الزرار (أو ماخلصناش الخطوات) خلال المهلة، رجّع الحالة القديمة
            watchingForAction = false
            stage = Stage.WAITING_FOR_BUTTON
            ToggleController.revertLastToggle(this)
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
        timeoutRunnable = runnable
        handler.postDelayed(runnable, 6000)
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