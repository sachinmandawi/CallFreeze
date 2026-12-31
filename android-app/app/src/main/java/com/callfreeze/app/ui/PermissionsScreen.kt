package com.callfreeze.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.callfreeze.app.service.FreezeMonitorService
import com.callfreeze.app.shizuku.ShizukuManager
import com.callfreeze.app.shizuku.ShizukuPermissionRequestResult
import com.sachinmandawi.themes.AppThemePalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun canScheduleExactAlarmsCompat(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
    return am?.canScheduleExactAlarms() ?: false
}

internal fun isIgnoringBatteryOptimizationsCompat(context: Context): Boolean = runCatching {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
}.getOrDefault(false)

internal fun areNotificationsEnabledCompat(context: Context): Boolean = runCatching {
    NotificationManagerCompat.from(context).areNotificationsEnabled()
}.getOrDefault(false)

internal fun countGrantedPermissions(context: Context, shizukuOrRootGranted: Boolean): Pair<Int, Int> {
    var granted = 0
    if (shizukuOrRootGranted) granted++
    if (isIgnoringBatteryOptimizationsCompat(context)) granted++
    if (areNotificationsEnabledCompat(context)) granted++
    if (canScheduleExactAlarmsCompat(context)) granted++
    return granted to 4
}

/** Reused directly from CleanBar v1.15.0 PermissionsScreen with mint toggles on every row. */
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
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val c = AppThemePalette

    val latestRefresh by rememberUpdatedState(onRefreshStatus)
    val latestLeftSeq by rememberUpdatedState(shizukuActivityLeftSeq)
    val latestResultSeq by rememberUpdatedState(shizukuResultSeq)

    var batteryAllowed by remember { mutableStateOf(isIgnoringBatteryOptimizationsCompat(context)) }
    var notifAllowed by remember { mutableStateOf(areNotificationsEnabledCompat(context)) }
    var exactAlarmAllowed by remember { mutableStateOf(canScheduleExactAlarmsCompat(context)) }
    var shizukuInstalled by remember { mutableStateOf(ShizukuManager.isShizukuInstalled(context)) }

    var toastMessage by remember { mutableStateOf<String?>(null) }
    var toastJob by remember { mutableStateOf<Job?>(null) }
    var lastClickAtMs by remember { mutableLongStateOf(0L) }
    var pendingWatchId by remember { mutableIntStateOf(0) }
    var leftSeqAtRequest by remember { mutableIntStateOf(0) }
    var resultSeqAtRequest by remember { mutableIntStateOf(0) }
    var popupFallbackReason by remember { mutableStateOf<String?>(null) }
    var notifRequestStartedAt by remember { mutableLongStateOf(0L) }

    fun showToast(msg: String) {
        toastJob?.cancel()
        toastMessage = msg
        toastJob = coroutineScope.launch {
            delay(2300L)
            toastMessage = null
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifAllowed = areNotificationsEnabledCompat(context)
        if (notifAllowed) {
            FreezeMonitorService.stopIfNotNeeded(context)
        }
        val elapsed = SystemClock.elapsedRealtime() - notifRequestStartedAt
        if (!granted && !notifAllowed && elapsed < 350L) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                showToast("Enable notifications in settings")
            } catch (_: Exception) {
                showToast("Could not open notification settings")
            }
        }
    }

    LaunchedEffect(pendingWatchId) {
        if (pendingWatchId == 0) return@LaunchedEffect
        delay(2200L)
        val leftScreen = latestLeftSeq != leftSeqAtRequest
        val gotResult = latestResultSeq != resultSeqAtRequest
        if (!leftScreen && !gotResult && !ShizukuManager.hasPermission()) {
            popupFallbackReason = "Popup didn't appear. Enable pop-up windows for Shizuku or allow CallFreeze inside Shizuku."
        }
        pendingWatchId = 0
    }

    LaunchedEffect(shizukuGranted) {
        if (shizukuGranted) {
            pendingWatchId = 0
            popupFallbackReason = null
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val hadNotif = notifAllowed
                batteryAllowed = isIgnoringBatteryOptimizationsCompat(context)
                notifAllowed = areNotificationsEnabledCompat(context)
                if (!hadNotif && notifAllowed) {
                    FreezeMonitorService.stopIfNotNeeded(context)
                }
                exactAlarmAllowed = canScheduleExactAlarmsCompat(context)
                shizukuInstalled = ShizukuManager.isShizukuInstalled(context)
                latestRefresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val fallbackReason = popupFallbackReason
    if (fallbackReason != null) {
        Dialog(
            onDismissRequest = {
                pendingWatchId = 0
                popupFallbackReason = null
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 310.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(c.surface)
                    .border(1.dp, c.line, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(iconTintBg(c.amber, c.isDark)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Terminal, null, tint = c.amber, modifier = Modifier.size(20.dp))
                }
                Text("Allow CallFreeze in Shizuku", color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(fallbackReason, color = c.muted, fontSize = 12.5.sp, lineHeight = 17.5.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            pendingWatchId = 0
                            popupFallbackReason = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.surface2, contentColor = c.text),
                        border = BorderStroke(1.dp, c.line),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Close", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            pendingWatchId = 0
                            popupFallbackReason = null
                            if (!ShizukuManager.openShizuku(context)) {
                                showToast("Could not open Shizuku")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.weight(1.3f).height(38.dp)
                    ) {
                        Text("Open Shizuku", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    val shizukuSubtitle = when {
        shizukuGranted -> "Ready"
        !shizukuInstalled && !shizukuRunning -> "Not installed"
        !shizukuRunning -> "Not running"
        else -> "Tap to allow"
    }

    CallFreezeSubpageScaffold(title = "Permissions", onBack = onBack, toastMessage = toastMessage) {
        CallFreezeGroupCard {
            val shizukuColor = if (shizukuGranted) c.mint else c.amber
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Terminal,
                iconBg = iconTintBg(shizukuColor, c.isDark),
                iconTint = shizukuColor,
                title = "Shizuku Permission",
                subtitle = shizukuSubtitle,
                checked = shizukuGranted,
                activeTrackColor = c.mint,
                onCheckedChange = {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastClickAtMs < 600L) return@CallFreezeSwitchRow
                    lastClickAtMs = now
                    doVibrate(context)
                    val activeNow = ShizukuManager.isShizukuAvailable()
                    val grantedNow = ShizukuManager.hasPermission()
                    shizukuInstalled = ShizukuManager.isShizukuInstalled(context)
                    onRefreshStatus()
                    if (!activeNow) {
                        if (shizukuInstalled) {
                            if (ShizukuManager.openShizuku(context)) {
                                showToast("Please start Shizuku service. Opening Shizuku...")
                            } else {
                                showToast("Could not open Shizuku. Please launch it manually.")
                            }
                        } else {
                            showToast("Shizuku app not found. Opening Play Store...")
                            ShizukuManager.openShizukuPlayStore(context)
                        }
                    } else if (!grantedNow) {
                        leftSeqAtRequest = latestLeftSeq
                        resultSeqAtRequest = latestResultSeq
                        when (val result = onRequestShizuku()) {
                            is ShizukuPermissionRequestResult.AlreadyGranted -> {
                                onRefreshStatus()
                                showToast("Shizuku permission granted")
                            }
                            is ShizukuPermissionRequestResult.Requested -> {
                                if (result.rationaleShown) {
                                    pendingWatchId = 0
                                    popupFallbackReason = "CallFreeze was previously denied. Allow it in the popup, or enable CallFreeze in Shizuku → Authorized applications."
                                } else {
                                    pendingWatchId++
                                    showToast("Opening Shizuku permission popup...")
                                }
                            }
                            is ShizukuPermissionRequestResult.PreV11 -> {
                                popupFallbackReason = "Your Shizuku version is outdated. Update Shizuku and try again."
                            }
                            is ShizukuPermissionRequestResult.Unavailable -> {
                                popupFallbackReason = "Shizuku service disconnected. Open Shizuku and start the service first."
                            }
                            is ShizukuPermissionRequestResult.Error -> {
                                popupFallbackReason = "Could not open Shizuku prompt (${result.throwable.message ?: result.throwable.javaClass.simpleName}). Authorize CallFreeze in Shizuku → Authorized applications."
                            }
                        }
                    } else {
                        if (ShizukuManager.openShizuku(context)) {
                            showToast("To revoke, toggle CallFreeze off in Shizuku")
                        } else {
                            showToast("Could not open Shizuku to revoke permission")
                        }
                    }
                }
            )

            CallFreezeGroupDivider()

            val batteryColor = if (batteryAllowed) c.mint else c.amber
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Bolt,
                iconBg = iconTintBg(batteryColor, c.isDark),
                iconTint = batteryColor,
                title = "Battery Optimization",
                subtitle = "Background alive",
                checked = batteryAllowed,
                activeTrackColor = c.mint,
                onCheckedChange = { wantAllowed ->
                    doVibrate(context)
                    try {
                        if (wantAllowed && !isIgnoringBatteryOptimizationsCompat(context)) {
                            try {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            } catch (_: Exception) {
                                context.startActivity(
                                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                            if (!wantAllowed) showToast("Change battery mode in system settings")
                        }
                    } catch (_: Exception) {
                        showToast("Could not open battery settings")
                    }
                }
            )

            CallFreezeGroupDivider()

            val notifColor = if (notifAllowed) c.mint else c.amber
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Notifications,
                iconBg = iconTintBg(notifColor, c.isDark),
                iconTint = notifColor,
                title = "Notifications",
                subtitle = "Status & restore",
                checked = notifAllowed,
                activeTrackColor = c.mint,
                onCheckedChange = { wantAllowed ->
                    doVibrate(context)
                    if (wantAllowed && !notifAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifRequestStartedAt = SystemClock.elapsedRealtime()
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        } catch (_: Exception) {
                            showToast("Could not open notification settings")
                        }
                    }
                }
            )

            CallFreezeGroupDivider()

            val alarmColor = if (exactAlarmAllowed) c.mint else c.amber
            CallFreezeSwitchRow(
                icon = Icons.Rounded.Timer,
                iconBg = iconTintBg(alarmColor, c.isDark),
                iconTint = alarmColor,
                title = "Exact Alarms",
                subtitle = "Timers & schedules",
                checked = exactAlarmAllowed,
                activeTrackColor = c.mint,
                onCheckedChange = {
                    doVibrate(context)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        } catch (_: Exception) {
                            showToast("Could not open alarm settings")
                        }
                    } else {
                        showToast("Exact alarms are automatically allowed")
                    }
                }
            )
        }

        if (rootAvailable) {
            Spacer(Modifier.height(12.dp))
            CallFreezeGroupCard {
                CallFreezeActionRow(
                    icon = Icons.Rounded.Terminal,
                    iconBg = iconTintBg(c.mint, c.isDark),
                    iconTint = c.mint,
                    title = "Root Access",
                    subtitle = "Backup available",
                    badgeText = "Ready",
                    badgeTint = c.mint,
                    onClick = { showToast("Enable Prefer Root in Settings.") }
                )
            }
        }
    }
}
