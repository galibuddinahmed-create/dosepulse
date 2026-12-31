package com.galib.dosepulse

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.galib.dosepulse.ui.DosePulseRoot
import com.galib.dosepulse.ui.DosePulseViewModel

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer
        get() = (application as DosePulseApp).container

    private val viewModel: DosePulseViewModel by viewModels {
        DosePulseViewModel.Factory(appContainer.repository)
    }

    private var hasNotificationPermission by mutableStateOf(true)
    private var canScheduleExactAlarms by mutableStateOf(true)
    private var canUseFullScreenIntent by mutableStateOf(true)
    private var isIgnoringBatteryOptimizations by mutableStateOf(false)
    private var hasAskedNotificationPermissionOnce = false

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            refreshSystemCapabilities()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        refreshSystemCapabilities()

        // Prompt for notification permission on Android 13+ on first launch if not granted yet.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            hasAskedNotificationPermissionOnce = true
            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            DosePulseRoot(
                viewModel = viewModel,
                hasNotificationPermission = hasNotificationPermission,
                canScheduleExactAlarms = canScheduleExactAlarms,
                canUseFullScreenIntent = canUseFullScreenIntent,
                isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                onRequestNotificationPermission = ::requestOrOpenNotificationSettings,
                onOpenExactAlarmSettings = ::openExactAlarmSettings,
                onOpenFullScreenAlarmSettings = ::openFullScreenAlarmSettings,
                onOpenBatterySettings = ::openBatteryOptimizationSettings
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSystemCapabilities()
        viewModel.onForegroundResume()
    }

    private fun refreshSystemCapabilities() {
        hasNotificationPermission = appContainer.notificationHelper.hasNotificationPermission()
        canScheduleExactAlarms = appContainer.reminderScheduler.canScheduleExactAlarms()
        canUseFullScreenIntent = appContainer.notificationHelper.canUseFullScreenIntent()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        isIgnoringBatteryOptimizations = pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun requestOrOpenNotificationSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (!hasAskedNotificationPermissionOnce ||
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
        ) {
            hasAskedNotificationPermissionOnce = true
            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        runCatching { startActivity(intent) }
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = "package:$packageName".toUri()
            }
            runCatching { startActivity(intent) }
        }
    }

    private fun openFullScreenAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = "package:$packageName".toUri()
            }
            runCatching { startActivity(intent) }.onFailure {
                val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
                runCatching { startActivity(fallback) }
            }
        }
    }

    private fun openBatteryOptimizationSettings() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        runCatching { startActivity(intent) }.onFailure {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:$packageName".toUri()
            }
            runCatching { startActivity(fallback) }
        }
    }
}
