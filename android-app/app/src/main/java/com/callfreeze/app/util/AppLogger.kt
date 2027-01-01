package com.callfreeze.app.util

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import com.callfreeze.app.BuildConfig
import com.callfreeze.app.core.CallFreezeController
import com.callfreeze.app.core.FreezePrefs
import com.callfreeze.app.core.ShellBackend
import com.callfreeze.app.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

object AppLogger {
    private const val MAX_LOGS = 200
    private const val MAX_CRASH_BYTES = 32 * 1024
    private const val CRASH_FILE = "last_crash.txt"
    private val crashCaptureInstalled = AtomicBoolean(false)
    private val logQueue = ArrayDeque<LogEntry>()
    private val lock = Any()

    private val _logsFlow = MutableStateFlow<List<LogEntry>>(emptyList())
    val logsFlow: StateFlow<List<LogEntry>> = _logsFlow.asStateFlow()

    data class LogEntry(
        val timestamp: Long,
        val level: String,
        val tag: String,
        val message: String
    )

    fun d(tag: String, message: String) = log("DEBUG", tag, message)
    fun i(tag: String, message: String) = log("INFO", tag, message)
    fun w(tag: String, message: String, throwable: Throwable? = null) {
        val extra = throwable?.let { " [${it.javaClass.simpleName}: ${it.message}]" } ?: ""
        log("WARN", tag, message + extra)
    }
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val stack = throwable?.let { "\n${android.util.Log.getStackTraceString(it)}" } ?: ""
        log("ERROR", tag, message + stack)
    }

    private fun log(level: String, tag: String, message: String) {
        synchronized(lock) {
            if (logQueue.size >= MAX_LOGS) logQueue.pollFirst()
            logQueue.addLast(LogEntry(System.currentTimeMillis(), level, tag, message))
            _logsFlow.value = logQueue.toList()
        }
        when (level) {
            "DEBUG" -> android.util.Log.d(tag, message)
            "INFO" -> android.util.Log.i(tag, message)
            "WARN" -> android.util.Log.w(tag, message)
            "ERROR" -> android.util.Log.e(tag, message)
        }
    }

    fun getLogs(): List<LogEntry> = synchronized(lock) { logQueue.toList() }

    fun clearLogs() {
        synchronized(lock) { logQueue.clear() }
        _logsFlow.value = emptyList()
    }

    fun installCrashCapture(context: Context) {
        if (!crashCaptureInstalled.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        Thread({
            try {
                val file = File(appContext.filesDir, CRASH_FILE)
                if (file.exists() && file.length() > 0L) {
                    log("ERROR", "CrashCapture", "Previous crash saved on disk (check diagnostic report)")
                }
            } catch (_: Throwable) {}
        }, "callfreeze-crash-probe").apply { isDaemon = true; start() }

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val report = buildString {
                    append("Time: ").append(Date(System.currentTimeMillis())).append("\n")
                    append("Thread: ").append(thread.name).append("\n")
                    append(android.util.Log.getStackTraceString(throwable))
                    append("\n--- Recent logs ---\n")
                    getLogs().takeLast(50).forEach { e ->
                        append("[${e.level}] [${e.tag}] ${e.message}\n")
                    }
                }
                File(appContext.filesDir, CRASH_FILE).writeText(report)
            } catch (_: Throwable) {
            } finally {
                previous?.uncaughtException(thread, throwable)
            }
        }
    }

    fun wipePersistedCrash(context: Context) {
        try { File(context.applicationContext.filesDir, CRASH_FILE).delete() } catch (_: Throwable) {}
    }

    private fun readCappedUtf8(file: File, maxBytes: Int): String {
        val len = file.length()
        if (len <= 0L) return ""
        val toRead = minOf(len, maxBytes.toLong()).toInt()
        val buf = ByteArray(toRead)
        var offset = 0
        FileInputStream(file).use { input ->
            while (offset < toRead) {
                val r = input.read(buf, offset, toRead - offset)
                if (r <= 0) break
                offset += r
            }
        }
        val text = String(buf, 0, offset, Charsets.UTF_8)
        return if (len > maxBytes) "$text\n... (truncated, $len bytes total)" else text
    }

    suspend fun getFormattedDiagnosticReport(context: Context): String = withContext(Dispatchers.IO) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isBatteryExempt = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
        val notiEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val canExactAlarms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager
            am?.canScheduleExactAlarms() ?: false
        } else true
        val backend = ShellBackend.resolveBackend(context)
        val snap = FreezePrefs.getSnapshot(context)

        val sb = StringBuilder()
        sb.append("### CallFreeze Diagnostic Report\n```yaml\n")
        sb.append("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n")
        sb.append("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})\n")
        sb.append("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n")
        sb.append("Backend: ${backend.label}\n")
        sb.append("Shizuku Installed: ${ShizukuManager.isShizukuInstalled(context)}\n")
        sb.append("Shizuku Running: ${ShizukuManager.isShizukuAvailable()}\n")
        sb.append("Shizuku Permission: ${ShizukuManager.hasPermission()}\n")
        sb.append("Shizuku Last Event: ${ShizukuManager.lastPermissionEvent}\n")
        sb.append("Preset: ${FreezePrefs.getEffectivePreset(context).name}\n")
        sb.append("Active Freeze: ${snap != null}\n")
        if (snap != null) {
            sb.append("Active Slots: ${snap.activeSlots}\n")
            sb.append("Active Reason: ${snap.reason}\n")
            sb.append("Keep 5G NR: ${snap.keep5gNr}\n")
        }
        sb.append("SIM Mode: ${FreezePrefs.getSimSlotMode(context).name}\n")
        sb.append("App Rules: enabled=${FreezePrefs.isAppRulesEnabled(context)}, count=${FreezePrefs.getAppRulesPackages(context).size}\n")
        sb.append("DND Sync: ${FreezePrefs.isDndSyncEnabled(context)}\n")
        sb.append("Charging Freeze: ${FreezePrefs.isChargingFreezeEnabled(context)}\n")
        sb.append("Auto-Heal: ${FreezePrefs.isAutoHealEnabled(context)}\n")
        sb.append("Low-Battery Restore: ${FreezePrefs.isLowBatteryRestoreEnabled(context)}\n")
        sb.append("Screen-Off Restore: ${FreezePrefs.isScreenOffRestoreEnabled(context)}\n")
        sb.append("Schedule Enabled: ${FreezePrefs.isScheduleEnabled(context)}\n")
        sb.append("Battery Exempt: $isBatteryExempt\n")
        sb.append("Notifications: $notiEnabled\n")
        sb.append("Exact Alarms: $canExactAlarms\n")
        sb.append("```\n\n#### Recent Logs:\n```text\n")
        val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
        getLogs().takeLast(60).forEach { entry ->
            sb.append("[${fmt.format(Date(entry.timestamp))}] [${entry.level}] [${entry.tag}] ${entry.message}\n")
        }
        sb.append("```\n")
        try {
            val crash = File(context.applicationContext.filesDir, CRASH_FILE)
            if (crash.exists()) {
                val txt = readCappedUtf8(crash, MAX_CRASH_BYTES)
                if (txt.isNotBlank()) {
                    sb.append("\n#### Last Crash\n```text\n$txt\n```\n")
                }
            }
        } catch (_: Throwable) {}
        sb.toString()
    }
}
