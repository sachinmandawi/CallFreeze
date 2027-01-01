package com.callfreeze.app.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class SimSlotMode(val label: String, val slots: List<Int>) {
    SIM_1("SIM 1", listOf(0)),
    SIM_2("SIM 2", listOf(1)),
    BOTH("Both", listOf(0, 1))
}

enum class FreezeReason(val label: String) {
    MANUAL("Manual"),
    TIMER("Timer"),
    SCHEDULE("Schedule"),
    APP_RULE("App Rule"),
    DND_SYNC("DND Sync"),
    CHARGING("Charging"),
    LOW_BATTERY("Battery"),
    SCREEN_OFF("Screen Off"),
    TILE("QS Tile")
}

data class SimInfo(
    val slot: Int,
    val label: String,
    val isPresent: Boolean = true
)

data class FreezeSnapshot(
    val activeSlots: List<Int>,
    val originalMasks: Map<Int, String>,
    val savedSettings: Map<String, String>, // "namespace:key" -> original value ("__NULL__" if null)
    val disabledPackages: List<String>,
    val usedCarrierOverrideSlots: List<Int>,
    val presetId: String,
    val reason: String,
    val keep5gNr: Boolean,
    val startedAtMillis: Long,
    val bootCount: Int
) {
    fun toJson(): String {
        val obj = JSONObject()
        obj.put("activeSlots", JSONArray(activeSlots))
        val masksObj = JSONObject()
        originalMasks.forEach { (slot, mask) -> masksObj.put(slot.toString(), mask) }
        obj.put("originalMasks", masksObj)
        val settingsObj = JSONObject()
        savedSettings.forEach { (k, v) -> settingsObj.put(k, v) }
        obj.put("savedSettings", settingsObj)
        obj.put("disabledPackages", JSONArray(disabledPackages))
        obj.put("usedCarrierOverrideSlots", JSONArray(usedCarrierOverrideSlots))
        obj.put("presetId", presetId)
        obj.put("reason", reason)
        obj.put("keep5gNr", keep5gNr)
        obj.put("startedAtMillis", startedAtMillis)
        obj.put("bootCount", bootCount)
        return obj.toString()
    }

    companion object {
        const val NULL_SENTINEL = "__NULL__"

        fun fromJson(raw: String?): FreezeSnapshot? {
            if (raw.isNullOrBlank()) return null
            return try {
                val obj = JSONObject(raw)
                val slotsArr = obj.optJSONArray("activeSlots") ?: JSONArray()
                val slots = (0 until slotsArr.length()).map { slotsArr.getInt(it) }
                val masksObj = obj.optJSONObject("originalMasks") ?: JSONObject()
                val masks = mutableMapOf<Int, String>()
                masksObj.keys().forEach { key ->
                    key.toIntOrNull()?.let { slot -> masks[slot] = masksObj.getString(key) }
                }
                val settingsObj = obj.optJSONObject("savedSettings") ?: JSONObject()
                val settings = mutableMapOf<String, String>()
                settingsObj.keys().forEach { k -> settings[k] = settingsObj.getString(k) }
                val pkgsArr = obj.optJSONArray("disabledPackages") ?: JSONArray()
                val pkgs = (0 until pkgsArr.length()).map { pkgsArr.getString(it) }
                val ovArr = obj.optJSONArray("usedCarrierOverrideSlots") ?: JSONArray()
                val ovSlots = (0 until ovArr.length()).map { ovArr.getInt(it) }
                FreezeSnapshot(
                    activeSlots = slots,
                    originalMasks = masks,
                    savedSettings = settings,
                    disabledPackages = pkgs,
                    usedCarrierOverrideSlots = ovSlots,
                    presetId = obj.optString("presetId", PresetId.UNIVERSAL.name),
                    reason = obj.optString("reason", FreezeReason.MANUAL.name),
                    keep5gNr = obj.optBoolean("keep5gNr", false),
                    startedAtMillis = obj.optLong("startedAtMillis", 0L),
                    bootCount = obj.optInt("bootCount", -1)
                )
            } catch (_: Throwable) {
                null
            }
        }
    }
}

data class FreezeUiState(
    val isActive: Boolean = false,
    val isBusy: Boolean = false,
    val activeReason: FreezeReason = FreezeReason.MANUAL,
    val activeSlots: List<Int> = emptyList(),
    val keep5gNrActive: Boolean = false,
    val startedAtMillis: Long = 0L,
    val autoOffAtMillis: Long = 0L,
    val savedMaskSummary: String? = null,
    val backendLabel: String = "Checking...",
    val lastError: String? = null,
    val needsRebootRestore: Boolean = false
)

object FreezePrefs {
    private const val PREFS_NAME = "callfreeze_prefs"

    private const val KEY_SNAPSHOT = "active_snapshot_json"
    private const val KEY_SIM_MODE = "sim_mode"
    private const val KEY_KEEP_5G_NR = "keep_5g_nr"
    private const val KEY_CARRIER_OVERRIDE = "carrier_ims_override"
    private const val KEY_TIMER_MINUTES = "timer_minutes"
    private const val KEY_AUTO_OFF_AT = "auto_off_at_millis"
    private const val KEY_APP_RULES_ENABLED = "app_rules_enabled"
    private const val KEY_APP_RULES_PACKAGES = "app_rules_packages"
    private const val KEY_DND_SYNC = "dnd_sync_enabled"
    private const val KEY_CHARGING_FREEZE = "charging_freeze_enabled"
    private const val KEY_AUTO_HEAL = "auto_heal_enabled"
    private const val KEY_LOW_BATTERY_RESTORE = "low_battery_restore_enabled"
    private const val KEY_SCREEN_OFF_RESTORE = "screen_off_restore_enabled"
    private const val KEY_SCHEDULE_ENABLED = "schedule_enabled"
    private const val KEY_START_HOUR = "schedule_start_hour"
    private const val KEY_START_MINUTE = "schedule_start_minute"
    private const val KEY_END_HOUR = "schedule_end_hour"
    private const val KEY_END_MINUTE = "schedule_end_minute"
    private const val KEY_SCHEDULE_DAYS = "schedule_days"
    private const val KEY_REBOOT_REAPPLY = "reboot_reapply"
    private const val KEY_LAST_UPDATE_CHECK = "last_update_check_millis"
    private const val KEY_NOTIFIED_VERSION = "last_notified_version"
    private const val KEY_USE_ROOT_PREFERRED = "use_root_preferred"
    private const val KEY_ASKED_INITIAL_PERMS = "asked_initial_permissions"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSnapshot(context: Context): FreezeSnapshot? =
        FreezeSnapshot.fromJson(prefs(context).getString(KEY_SNAPSHOT, null))

    fun setSnapshot(context: Context, snapshot: FreezeSnapshot?) {
        prefs(context).edit().apply {
            if (snapshot == null) remove(KEY_SNAPSHOT)
            else putString(KEY_SNAPSHOT, snapshot.toJson())
        }.commit()
    }

    fun getSimSlotMode(context: Context): SimSlotMode {
        val raw = prefs(context).getString(KEY_SIM_MODE, SimSlotMode.BOTH.name)
        return runCatching { SimSlotMode.valueOf(raw ?: SimSlotMode.BOTH.name) }.getOrDefault(SimSlotMode.BOTH)
    }

    fun setSimSlotMode(context: Context, mode: SimSlotMode) {
        prefs(context).edit().putString(KEY_SIM_MODE, mode.name).apply()
    }

    // Auto-detect device handling silently in the background; ignore any legacy manual override.
    fun getEffectivePreset(context: Context): PresetId = DevicePresetDetector.detectCurrent()

    fun isKeep5gNr(context: Context): Boolean = prefs(context).getBoolean(KEY_KEEP_5G_NR, false)
    fun setKeep5gNr(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_KEEP_5G_NR, enabled).apply()

    fun isCarrierOverrideEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_CARRIER_OVERRIDE, false)
    fun setCarrierOverrideEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_CARRIER_OVERRIDE, enabled).apply()

    fun getTimerMinutes(context: Context): Int = prefs(context).getInt(KEY_TIMER_MINUTES, 0)
    fun setTimerMinutes(context: Context, minutes: Int) = prefs(context).edit().putInt(KEY_TIMER_MINUTES, minutes.coerceAtLeast(0)).apply()

    fun getAutoOffAtMillis(context: Context): Long = prefs(context).getLong(KEY_AUTO_OFF_AT, 0L)
    fun setAutoOffAtMillis(context: Context, millis: Long) = prefs(context).edit().putLong(KEY_AUTO_OFF_AT, millis).apply()

    fun isAppRulesEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_APP_RULES_ENABLED, false)
    fun setAppRulesEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_APP_RULES_ENABLED, enabled).apply()

    fun getAppRulesPackages(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_APP_RULES_PACKAGES, emptySet())?.toSet().orEmpty()

    fun setAppRulesPackages(context: Context, packages: Set<String>) =
        prefs(context).edit().putStringSet(KEY_APP_RULES_PACKAGES, packages.toSet()).apply()

    fun isDndSyncEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_DND_SYNC, false)
    fun setDndSyncEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_DND_SYNC, enabled).apply()

    fun isChargingFreezeEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_CHARGING_FREEZE, false)
    fun setChargingFreezeEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_CHARGING_FREEZE, enabled).apply()

    fun isAutoHealEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_HEAL, false)
    fun setAutoHealEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_AUTO_HEAL, enabled).apply()

    fun isLowBatteryRestoreEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_LOW_BATTERY_RESTORE, false)
    fun setLowBatteryRestoreEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_LOW_BATTERY_RESTORE, enabled).apply()

    fun isScreenOffRestoreEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_SCREEN_OFF_RESTORE, false)
    fun setScreenOffRestoreEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_SCREEN_OFF_RESTORE, enabled).apply()

    const val AUTO_HEAL_INTERVAL_MS = 3L * 60L * 1000L
    const val LOW_BATTERY_THRESHOLD_PCT = 15
    const val SCREEN_OFF_RESTORE_DELAY_MS = 15L * 60L * 1000L

    fun isScheduleEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_SCHEDULE_ENABLED, false)
    fun setScheduleEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_SCHEDULE_ENABLED, enabled).apply()

    fun getStartHour(context: Context): Int = prefs(context).getInt(KEY_START_HOUR, 23)
    fun getStartMinute(context: Context): Int = prefs(context).getInt(KEY_START_MINUTE, 0)
    fun getEndHour(context: Context): Int = prefs(context).getInt(KEY_END_HOUR, 7)
    fun getEndMinute(context: Context): Int = prefs(context).getInt(KEY_END_MINUTE, 0)

    fun setScheduleTimes(context: Context, startHour: Int, startMin: Int, endHour: Int, endMin: Int) {
        prefs(context).edit()
            .putInt(KEY_START_HOUR, startHour.coerceIn(0, 23))
            .putInt(KEY_START_MINUTE, startMin.coerceIn(0, 59))
            .putInt(KEY_END_HOUR, endHour.coerceIn(0, 23))
            .putInt(KEY_END_MINUTE, endMin.coerceIn(0, 59))
            .apply()
    }

    fun getScheduleDays(context: Context): Set<Int> {
        val raw = prefs(context).getStringSet(KEY_SCHEDULE_DAYS, null)
        return raw?.mapNotNull { it.toIntOrNull() }?.filter { it in 1..7 }?.toSet()
            ?.ifEmpty { (1..7).toSet() } ?: (1..7).toSet()
    }

    fun setScheduleDays(context: Context, days: Set<Int>) {
        prefs(context).edit().putStringSet(KEY_SCHEDULE_DAYS, days.map { it.toString() }.toSet()).apply()
    }

    fun isRebootReapplyEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_REBOOT_REAPPLY, true)
    fun setRebootReapplyEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_REBOOT_REAPPLY, enabled).apply()

    fun isPreferRoot(context: Context): Boolean = prefs(context).getBoolean(KEY_USE_ROOT_PREFERRED, false)
    fun setPreferRoot(context: Context, prefer: Boolean) = prefs(context).edit().putBoolean(KEY_USE_ROOT_PREFERRED, prefer).apply()

    fun getLastUpdateCheckMillis(context: Context): Long = prefs(context).getLong(KEY_LAST_UPDATE_CHECK, 0L)
    fun setLastUpdateCheckMillis(context: Context, millis: Long) = prefs(context).edit().putLong(KEY_LAST_UPDATE_CHECK, millis).apply()

    fun getLastNotifiedVersion(context: Context): String? = prefs(context).getString(KEY_NOTIFIED_VERSION, null)
    fun setLastNotifiedVersion(context: Context, version: String?) =
        prefs(context).edit().putString(KEY_NOTIFIED_VERSION, version).apply()

    fun hasAskedInitialPermissions(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ASKED_INITIAL_PERMS, false)
    fun setAskedInitialPermissions(context: Context, asked: Boolean) =
        prefs(context).edit().putBoolean(KEY_ASKED_INITIAL_PERMS, asked).apply()
}
