package com.callfreeze.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.callfreeze.app.MainActivity
import com.callfreeze.app.R
import com.callfreeze.app.core.CallFreezeController
import com.callfreeze.app.core.FreezePrefs
import com.callfreeze.app.core.FreezeReason
import com.callfreeze.app.core.ShellBackend
import com.callfreeze.app.util.AppLogger
import com.callfreeze.app.util.ScheduleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Persistent foreground monitor service for:
 * - Active CallFreeze status notification with 1-tap Restore (immediate on Android 12+,
 *   silent visible channel on HyperOS, auto-repost if swiped while calls are frozen)
 * - Per-App Auto Freeze (polls foreground package while screen is ON)
 * - DND Sync (reacts to ACTION_INTERRUPTION_FILTER_CHANGED)
 */
class FreezeMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var appRuleJob: Job? = null
    private var autoHealJob: Job? = null
    private var receiversRegistered = false
    private var lastStartId: Int = 0
    private var lastSeenAppPackage: String? = null
    private var notInRuleSinceMs: Long = 0L
    private var lowBatteryLastTryMs: Long = 0L
    private var restoreFailed = false

    private val resumedRegex = Regex("(?:topResumedActivity|mResumedActivity)[^{]*\\{[^\\s]+\\s+[^\\s]+\\s+([^/\\s]+)/")
    private val transientOverlayPackages = setOf(
        "com.android.systemui",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller"
    )

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> {
                    ScheduleHelper.cancelScreenOffRestore(applicationContext)
                    ensureAppRulePolling()
                    ensureAutoHealWatchdog()
                }
                Intent.ACTION_SCREEN_OFF -> {
                    stopAppRulePolling()
                    if (FreezePrefs.isScreenOffRestoreEnabled(applicationContext) &&
                        FreezePrefs.getSnapshot(applicationContext) != null
                    ) {
                        ScheduleHelper.scheduleScreenOffRestore(applicationContext)
                    }
                }
            }
        }
    }

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_CONNECTED -> handlePowerChanged(connected = true)
                Intent.ACTION_POWER_DISCONNECTED -> handlePowerChanged(connected = false)
                Intent.ACTION_BATTERY_CHANGED -> handleBatteryChanged(intent)
            }
        }
    }

    private val dndReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED) {
                handleDndChanged()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        registerReceivers()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        ensureChannel(this)
        if (intent?.action != ACTION_RESTORE_NOW) {
            restoreFailed = false
        }
        startForegroundCompat(buildNotification())

        when (intent?.action) {
            ACTION_RESTORE_NOW -> {
                scope.launch {
                    val res = CallFreezeController.restore(applicationContext, reason = FreezeReason.MANUAL)
                    restoreFailed = res.isFailure
                    if (res.isSuccess) {
                        stopAutoHealWatchdog()
                        updateNotification()
                        stopIfNotNeededInternal(startId)
                    } else {
                        AppLogger.w("MonitorService", "Notification restore failed: ${res.exceptionOrNull()?.message}")
                        updateNotification()
                    }
                }
                return START_STICKY
            }
            ACTION_REFRESH, ACTION_REPOST -> {
                updateNotification()
            }
        }

        if (!shouldStayAlive(applicationContext)) {
            stopIfNotNeededInternal(startId)
            return START_NOT_STICKY
        }

        ensureAppRulePolling()
        ensureAutoHealWatchdog()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (shouldStayAlive(applicationContext)) {
            ensureChannel(applicationContext)
            updateNotification()
            start(applicationContext, ACTION_REPOST)
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun registerReceivers() {
        if (receiversRegistered) return
        receiversRegistered = true
        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(this, screenReceiver, screenFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        val dndFilter = IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        ContextCompat.registerReceiver(this, dndReceiver, dndFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        val powerFilter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(this, powerReceiver, powerFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private fun unregisterReceivers() {
        if (!receiversRegistered) return
        receiversRegistered = false
        runCatching { unregisterReceiver(screenReceiver) }
        runCatching { unregisterReceiver(dndReceiver) }
        runCatching { unregisterReceiver(powerReceiver) }
    }

    private fun handlePowerChanged(connected: Boolean) {
        if (!FreezePrefs.isChargingFreezeEnabled(applicationContext)) return
        scope.launch {
            val snap = FreezePrefs.getSnapshot(applicationContext)
            if (connected && snap == null) {
                AppLogger.i("Charging", "Charger connected -> auto-freezing calls")
                val res = CallFreezeController.freeze(applicationContext, reason = FreezeReason.CHARGING)
                if (res.isSuccess) {
                    restoreFailed = false
                    ensureAutoHealWatchdog()
                    updateNotification()
                }
            } else if (!connected && snap?.reason == FreezeReason.CHARGING.name) {
                AppLogger.i("Charging", "Charger unplugged -> restoring calls")
                val res = CallFreezeController.restore(applicationContext, reason = FreezeReason.CHARGING)
                if (res.isSuccess) {
                    restoreFailed = false
                    stopAutoHealWatchdog()
                    updateNotification()
                    stopIfNotNeededInternal(lastStartId)
                }
            }
        }
    }

    private fun handleBatteryChanged(intent: Intent) {
        if (!FreezePrefs.isLowBatteryRestoreEnabled(applicationContext)) return
        if (FreezePrefs.getSnapshot(applicationContext) == null) return
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        if (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        if (level < 0) return
        val pct = (level * 100) / scale
        if (pct > FreezePrefs.LOW_BATTERY_THRESHOLD_PCT) return
        val now = SystemClock.elapsedRealtime()
        if (now - lowBatteryLastTryMs < 60_000L) return
        lowBatteryLastTryMs = now
        scope.launch {
            if (FreezePrefs.getSnapshot(applicationContext) == null) return@launch
            AppLogger.i("BatteryGuard", "Low battery ($pct%) -> auto-restoring calls")
            val res = CallFreezeController.restore(applicationContext, reason = FreezeReason.LOW_BATTERY)
            if (res.isSuccess) {
                restoreFailed = false
                stopAutoHealWatchdog()
                postSafetyAlert(applicationContext, "Low Battery ($pct%)", "Calls restored automatically")
                updateNotification()
                stopIfNotNeededInternal(lastStartId)
            }
        }
    }

    private fun handleDndChanged() {
        if (!FreezePrefs.isDndSyncEnabled(applicationContext)) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val isDndOn = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        scope.launch {
            val snap = FreezePrefs.getSnapshot(applicationContext)
            if (isDndOn && snap == null) {
                val res = CallFreezeController.freeze(applicationContext, reason = FreezeReason.DND_SYNC)
                if (res.isSuccess) {
                    restoreFailed = false
                    ensureAutoHealWatchdog()
                    updateNotification()
                }
            } else if (!isDndOn && snap?.reason == FreezeReason.DND_SYNC.name) {
                val res = CallFreezeController.restore(applicationContext, reason = FreezeReason.DND_SYNC)
                if (res.isSuccess) {
                    restoreFailed = false
                    stopAutoHealWatchdog()
                    updateNotification()
                    stopIfNotNeededInternal(lastStartId)
                }
            }
        }
    }

    private fun ensureAppRulePolling() {
        if (!FreezePrefs.isAppRulesEnabled(applicationContext) || FreezePrefs.getAppRulesPackages(applicationContext).isEmpty()) {
            stopAppRulePolling()
            return
        }
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null && !pm.isInteractive) {
            stopAppRulePolling()
            return
        }
        if (appRuleJob?.isActive == true) return
        appRuleJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                if (!FreezePrefs.isAppRulesEnabled(applicationContext)) break
                val targets = FreezePrefs.getAppRulesPackages(applicationContext)
                if (targets.isEmpty()) break
                val res = ShellBackend.execute(
                    applicationContext,
                    "dumpsys activity activities | grep -m 2 -E \"topResumedActivity|mResumedActivity\"",
                    timeoutSeconds = 4L,
                    logCommand = false
                ).getOrNull().orEmpty()
                val fgPkg = resumedRegex.find(res)?.groupValues?.getOrNull(1)
                if (!fgPkg.isNullOrBlank() && fgPkg !in transientOverlayPackages && fgPkg != packageName) {
                    val shouldFreeze = fgPkg in targets
                    val snap = FreezePrefs.getSnapshot(applicationContext)
                    if (shouldFreeze) {
                        notInRuleSinceMs = 0L
                        if (snap == null) {
                            AppLogger.i("AppRules", "Entered $fgPkg -> auto-freezing calls")
                            val freezeRes = CallFreezeController.freeze(applicationContext, reason = FreezeReason.APP_RULE)
                            if (freezeRes.isSuccess) {
                                lastSeenAppPackage = fgPkg
                                restoreFailed = false
                                ensureAutoHealWatchdog()
                                updateNotification()
                            }
                        } else {
                            lastSeenAppPackage = fgPkg
                        }
                    } else if (snap?.reason == FreezeReason.APP_RULE.name) {
                        val now = SystemClock.elapsedRealtime()
                        if (notInRuleSinceMs == 0L) {
                            notInRuleSinceMs = now
                        } else if (now - notInRuleSinceMs >= APP_RULE_EXIT_GRACE_MS) {
                            AppLogger.i("AppRules", "Left rule app (now $fgPkg) -> restoring exact state")
                            val restoreRes = CallFreezeController.restore(applicationContext, reason = FreezeReason.APP_RULE)
                            if (restoreRes.isSuccess) {
                                notInRuleSinceMs = 0L
                                lastSeenAppPackage = fgPkg
                                restoreFailed = false
                                stopAutoHealWatchdog()
                                updateNotification()
                            }
                        }
                    } else {
                        notInRuleSinceMs = 0L
                        lastSeenAppPackage = fgPkg
                    }
                }
                delay(2200L)
            }
        }
    }

    private fun stopAppRulePolling() {
        appRuleJob?.cancel()
        appRuleJob = null
        lastSeenAppPackage = null
        notInRuleSinceMs = 0L
    }

    private fun ensureAutoHealWatchdog() {
        if (!FreezePrefs.isAutoHealEnabled(applicationContext) || FreezePrefs.getSnapshot(applicationContext) == null) {
            stopAutoHealWatchdog()
            return
        }
        if (autoHealJob?.isActive == true) return
        autoHealJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(FreezePrefs.AUTO_HEAL_INTERVAL_MS)
                if (!FreezePrefs.isAutoHealEnabled(applicationContext) || FreezePrefs.getSnapshot(applicationContext) == null) {
                    break
                }
                val healed = CallFreezeController.healIfDrifted(applicationContext)
                if (healed) {
                    updateNotification()
                }
            }
        }
    }

    private fun stopAutoHealWatchdog() {
        autoHealJob?.cancel()
        autoHealJob = null
    }

    private fun stopIfNotNeededInternal(startId: Int) {
        if (!shouldStayAlive(applicationContext)) {
            stopAppRulePolling()
            stopAutoHealWatchdog()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelfResult(startId)
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (t: Throwable) {
            AppLogger.w("MonitorService", "startForeground failed", t)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        try {
            nm.notify(NOTIF_ID, buildNotification())
        } catch (_: SecurityException) {}
    }

    private fun buildNotification(): Notification {
        val snap = FreezePrefs.getSnapshot(applicationContext)
        val openIntent = PendingIntent.getActivity(
            this,
            301,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_callfreeze_logo_mono)
            .setColor(BRAND_COLOR)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        // Auto-repost if swiped away on Android 14/15/HyperOS while CallFreeze is active or monitoring.
        if (shouldStayAlive(applicationContext)) {
            val repostIntent = Intent(this, FreezeMonitorService::class.java).apply { action = ACTION_REPOST }
            val repostPi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    this, 303, repostIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getService(
                    this, 303, repostIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            builder.setDeleteIntent(repostPi)
        }

        if (snap != null) {
            val slotsLabel = snap.activeSlots.joinToString(" & ") { "SIM ${it + 1}" }.ifBlank { "SIM" }
            val modeLabel = if (snap.keep5gNr) "5G + LTE" else "LTE+"
            if (restoreFailed) {
                builder
                    .setContentTitle("Restore failed · $slotsLabel")
                    .setContentText("Tap to open CallFreeze")
            } else {
                builder
                    .setContentTitle("Calls Frozen · $slotsLabel")
                    .setContentText("Data ON ($modeLabel)")
            }

            val restoreIntent = Intent(this, FreezeMonitorService::class.java).apply { action = ACTION_RESTORE_NOW }
            val restorePi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    this, 302, restoreIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getService(
                    this, 302, restoreIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            builder.addAction(
                R.drawable.ic_callfreeze_logo_mono,
                if (restoreFailed) "Retry" else "Restore",
                restorePi
            )
        } else {
            val reasons = buildList {
                if (FreezePrefs.isAppRulesEnabled(applicationContext) && FreezePrefs.getAppRulesPackages(applicationContext).isNotEmpty()) {
                    add("Apps")
                }
                if (FreezePrefs.isDndSyncEnabled(applicationContext)) add("DND")
                if (FreezePrefs.isChargingFreezeEnabled(applicationContext)) add("Charging")
                if (FreezePrefs.isLowBatteryRestoreEnabled(applicationContext)) add("Battery")
                if (FreezePrefs.isScreenOffRestoreEnabled(applicationContext)) add("Screen-Off")
            }.joinToString(" · ").ifEmpty { "Ready" }
            builder
                .setContentTitle("Auto-Freeze Active")
                .setContentText(reasons)
        }
        return builder.build()
    }

    override fun onDestroy() {
        stopAppRulePolling()
        stopAutoHealWatchdog()
        unregisterReceivers()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "callfreeze_status_v2"
        const val ALERTS_CHANNEL_ID = "callfreeze_alerts"
        private const val LEGACY_CHANNEL_ID = "callfreeze_monitor"
        private const val BRAND_COLOR = 0xFF0EA5E9.toInt()
        private const val APP_RULE_EXIT_GRACE_MS = 10_000L
        const val NOTIF_ID = 3001
        const val ACTION_RESTORE_NOW = "com.callfreeze.app.action.RESTORE_NOW"
        const val ACTION_REFRESH = "com.callfreeze.app.action.REFRESH_MONITOR"
        const val ACTION_REPOST = "com.callfreeze.app.action.REPOST_MONITOR"

        fun shouldStayAlive(context: Context): Boolean =
            FreezePrefs.getSnapshot(context) != null ||
                (FreezePrefs.isAppRulesEnabled(context) && FreezePrefs.getAppRulesPackages(context).isNotEmpty()) ||
                FreezePrefs.isDndSyncEnabled(context) ||
                FreezePrefs.isChargingFreezeEnabled(context) ||
                FreezePrefs.isLowBatteryRestoreEnabled(context) ||
                FreezePrefs.isScreenOffRestoreEnabled(context)

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            runCatching { nm.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "CallFreeze Status", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "Active CallFreeze status & quick Restore button"
                        setSound(null, null)
                        enableVibration(false)
                        setShowBadge(false)
                        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    }
                )
            }
            if (nm.getNotificationChannel(ALERTS_CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(ALERTS_CHANNEL_ID, "CallFreeze Alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "Reboot restore alerts"
                        setShowBadge(true)
                        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    }
                )
            }
        }

        fun start(context: Context, action: String = ACTION_REFRESH) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, FreezeMonitorService::class.java).apply { this.action = action }
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (t: Throwable) {
                AppLogger.w("MonitorService", "Failed to start service", t)
            }
        }

        fun postSafetyAlert(context: Context, title: String, body: String) {
            val appCtx = context.applicationContext
            ensureChannel(appCtx)
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val pi = PendingIntent.getActivity(
                appCtx,
                308,
                Intent(appCtx, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(appCtx, ALERTS_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_callfreeze_logo_mono)
                .setColor(BRAND_COLOR)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi)
                .build()
            try { nm.notify(3008, notif) } catch (_: SecurityException) {}
        }

        fun stopIfNotNeeded(context: Context) {
            val appCtx = context.applicationContext
            if (!shouldStayAlive(appCtx)) {
                appCtx.stopService(Intent(appCtx, FreezeMonitorService::class.java))
            } else {
                start(appCtx, ACTION_REFRESH)
            }
        }
    }
}
