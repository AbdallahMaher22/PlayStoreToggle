package com.abdallahmaher.playstoretoggle

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    companion object {
        const val TARGET_PACKAGE = "com.android.vending"
        const val PREFS_NAME = "play_store_toggle_prefs"
        const val KEY_PENDING_ACTION = "pending_action" // "disable" or "enable"
    }

    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        val toggleButton = findViewById<Button>(R.id.toggleButton)
        val enableAccessibilityButton = findViewById<Button>(R.id.enableAccessibilityButton)

        updateStatusText()

        toggleButton.setOnClickListener {
            if (!isAccessibilityServiceEnabled()) {
                statusText.text = "لازم تفعّل صلاحية Accessibility الأول"
                return@setOnClickListener
            }
            triggerToggle()
        }

        enableAccessibilityButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatusText()
    }

    /**
     * يحدد الحالة المطلوب الوصول لها (عكس آخر حالة معروفة)،
     * يخزنها عشان الـ AccessibilityService يقرأها، ثم يفتح شاشة تفاصيل التطبيق.
     */
    private fun triggerToggle() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val lastKnownEnabled = prefs.getBoolean("last_known_enabled", true)
        val nextAction = if (lastKnownEnabled) "disable" else "enable"

        prefs.edit()
            .putString(KEY_PENDING_ACTION, nextAction)
            .putBoolean("last_known_enabled", !lastKnownEnabled)
            .apply()

        statusText.text = if (nextAction == "disable") "جارٍ التعطيل..." else "جارٍ التفعيل..."

        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        intent.data = Uri.parse("package:$TARGET_PACKAGE")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }

    private fun updateStatusText() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val enabled = prefs.getBoolean("last_known_enabled", true)
        statusText.text = "آخر حالة معروفة: " + if (enabled) "مفعّل" else "معطّل"
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponentName = "$packageName/${PlayStoreToggleAccessibilityService::class.java.canonicalName}"
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(expectedComponentName)
    }
}
