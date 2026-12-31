package com.callfreeze.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.callfreeze.app.shizuku.ShizukuManager
import com.callfreeze.app.shizuku.ShizukuPermissionRequestResult
import com.sachinmandawi.themes.AppThemePalette
import kotlinx.coroutines.delay

@SuppressLint("BatteryLife")
@Composable
fun PermissionsScreen(
    shizukuRunning: Boolean,
    shizukuGranted: Boolean,
    rootAvailable: Boolean,
    shizukuResultSeq: Int,
    shizukuActivityLeftSeq: Int,
    onRefreshStatus: () -> Unit,
    onRequestShizuku: () -> ShizukuPermissionRequestResult,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val c = AppThemePalette

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var pendingWatchId by remember { mutableIntStateOf(0) }
    var showShizukuFallbackDialog by remember { mutableStateOf(false) }

    val latestLeftSeq by rememberUpdatedState(shizukuActivityLeftSeq)
    val latestResultSeq by rememberUpdatedState(shizukuResultSeq)

    fun readBatteryExempt(): Boolean =
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.isIgnoringBatteryOptimizations(context.packageName) ?: false

    fun readNotifEnabled(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun readExactAlarms(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.canScheduleExactAlarms() ?: false
    } else true

    var batteryExempt by remember { mutableStateOf(readBatteryExempt()) }
    var notifEnabled by remember { mutableStateOf(readNotifEnabled()) }
    var exactAlarms by remember { mutableStateOf(readExactAlarms()) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifEnabled = readNotifEnabled()
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2500)
            toastMessage = null
        }
    }

    LaunchedEffect(pendingWatchId) {
        if (pendingWatchId == 0) return@LaunchedEffect
        val startLeft = latestLeftSeq
        val startResult = latestResultSeq
        delay(2200L)
        if (!ShizukuManager.hasPermission() && latestLeftSeq == startLeft && latestResultSeq == startResult) {
            showShizukuFallbackDialog = true
        }
        pendingWatchId = 0
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                batteryExempt = readBatteryExempt()
                notifEnabled = readNotifEnabled()
                exactAlarms = readExactAlarms()
                onRefreshStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CallFreezeSubpageScaffold(title = "Permissions", onBack = onBack, toastMessage = toastMessage) {
        CallFreezeSectionTitle("Privileged Access")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.Security,
                iconBg = iconTintBg(if (shizukuGranted) c.mint else c.accent, c.isDark),
                iconTint = if (shizukuGranted) c.mint else c.accent,
                title = "Shizuku Permission",
                subtitle = when {
                    shizukuGranted -> "Authorized and ready"
                    shizukuRunning -> "Tap to request Shizuku popup"
                    ShizukuManager.isShizukuInstalled(context) -> "Shizuku installed · Tap to start service"
                    else -> "Not installed · Tap to open Play Store"
                },
                badgeText = if (shizukuGranted) "Granted" else if (shizukuRunning) "Allow" else "Start",
                badgeTint = if (shizukuGranted) c.mint else c.amber,
                onClick = {
                    doVibrate(context)
                    onRefreshStatus()
                    if (!ShizukuManager.isShizukuAvailable()) {
                        if (ShizukuManager.isShizukuInstalled(context)) {
                            ShizukuManager.openShizuku(context)
                            toastMessage = "Start Shizuku service, then return here"
                        } else {
                            ShizukuManager.openShizukuPlayStore(context)
                        }
                        return@CallFreezeActionRow
                    }
                    when (val res = onRequestShizuku()) {
                        is ShizukuPermissionRequestResult.AlreadyGranted -> {
                            toastMessage = "Shizuku already granted!"
                        }
                        is ShizukuPermissionRequestResult.Requested -> {
                            if (res.rationaleShown) {
                                showShizukuFallbackDialog = true
                            } else {
                                pendingWatchId++
                                toastMessage = "Please allow Shizuku permission"
                            }
                        }
                        else -> {
                            showShizukuFallbackDialog = true
                        }
                    }
                }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Terminal,
                iconBg = iconTintBg(if (rootAvailable) c.mint else c.muted, c.isDark),
                iconTint = if (rootAvailable) c.mint else c.muted,
                title = "Root Access (Optional)",
                subtitle = if (rootAvailable) "su detected — works even without Shizuku" else "Not detected (Shizuku works without root)",
                badgeText = if (rootAvailable) "Ready" else "Optional",
                badgeTint = if (rootAvailable) c.mint else c.muted,
                onClick = {
                    onRefreshStatus()
                    toastMessage = if (rootAvailable) "Root ready!" else "Use Shizuku on non-root phones"
                }
            )
        }

        Spacer(Modifier.height(14.dp))
        CallFreezeSectionTitle("Background Reliability")
        CallFreezeGroupCard {
            CallFreezeActionRow(
                icon = Icons.Rounded.BatteryChargingFull,
                iconBg = iconTintBg(if (batteryExempt) c.mint else c.amber, c.isDark),
                iconTint = if (batteryExempt) c.mint else c.amber,
                title = "Battery Optimization",
                subtitle = if (batteryExempt) "Unrestricted background activity" else "Recommended for App Rules & DND Sync",
                badgeText = if (batteryExempt) "OK" else "Fix",
                badgeTint = if (batteryExempt) c.mint else c.amber,
                onClick = {
                    try {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    } catch (_: Throwable) {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Notifications,
                iconBg = iconTintBg(if (notifEnabled) c.mint else c.amber, c.isDark),
                iconTint = if (notifEnabled) c.mint else c.amber,
                title = "Notifications",
                subtitle = "Active freeze indicator, quick Restore button & updates",
                badgeText = if (notifEnabled) "OK" else "Allow",
                badgeTint = if (notifEnabled) c.mint else c.amber,
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        })
                    }
                }
            )
            CallFreezeGroupDivider()
            CallFreezeActionRow(
                icon = Icons.Rounded.Alarm,
                iconBg = iconTintBg(if (exactAlarms) c.mint else c.amber, c.isDark),
                iconTint = if (exactAlarms) c.mint else c.amber,
                title = "Exact Alarms",
                subtitle = "Accurate auto-off timers & daily schedules",
                badgeText = if (exactAlarms) "OK" else "Allow",
                badgeTint = if (exactAlarms) c.mint else c.amber,
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        try {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                data = Uri.parse("package:${context.packageName}")
                            })
                        } catch (_: Throwable) {}
                    }
                }
            )
        }
    }

    if (showShizukuFallbackDialog) {
        AlertDialog(
            onDismissRequest = { showShizukuFallbackDialog = false },
            title = { Text("Allow CallFreeze in Shizuku") },
            text = {
                Text("If the permission popup did not appear, open Shizuku → Authorized applications and enable CallFreeze manually.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showShizukuFallbackDialog = false
                    ShizukuManager.openShizuku(context)
                }) { Text("Open Shizuku") }
            },
            dismissButton = {
                TextButton(onClick = { showShizukuFallbackDialog = false }) { Text("Close") }
            }
        )
    }
}
