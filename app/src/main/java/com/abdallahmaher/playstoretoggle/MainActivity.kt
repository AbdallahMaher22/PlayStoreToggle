package com.abdallahmaher.playstoretoggle

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.abdallahmaher.playstoretoggle.ui.theme.PlayStoreToggleTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            PlayStoreToggleTheme {
                var enabled by remember { mutableStateOf(ToggleController.isEnabled(this)) }
                var accessibilityOn by remember {
                    mutableStateOf(ToggleController.isAccessibilityServiceEnabled(this))
                }
                var notificationOn by remember { mutableStateOf(isNotificationShown()) }

                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        NotificationHelper.show(this)
                        notificationOn = true
                    }
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            enabled = ToggleController.isEnabled(this@MainActivity)
                            accessibilityOn = ToggleController.isAccessibilityServiceEnabled(this@MainActivity)
                            notificationOn = isNotificationShown()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                HomeScreen(
                    enabled = enabled,
                    accessibilityOn = accessibilityOn,
                    notificationOn = notificationOn,
                    onToggleClick = {
                        if (accessibilityOn) {
                            ToggleController.performToggle(this)
                            enabled = !enabled
                        }
                    },
                    onEnableAccessibilityClick = {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onNotificationToggle = { turnOn ->
                        if (turnOn) {
                            val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    this, Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED

                            if (needsPermission) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                NotificationHelper.show(this)
                                notificationOn = true
                            }
                        } else {
                            NotificationHelper.hide(this)
                            notificationOn = false
                        }
                    }
                )
            }
        }
    }

    private fun isNotificationShown(): Boolean =
        getSharedPreferences(ToggleController.PREFS_NAME, MODE_PRIVATE)
            .getBoolean(ToggleController.KEY_NOTIFICATION_ENABLED, false)
}
